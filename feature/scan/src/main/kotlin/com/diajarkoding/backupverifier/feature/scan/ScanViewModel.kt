package com.diajarkoding.backupverifier.feature.scan

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.data.db.ScanDao
import com.diajarkoding.backupverifier.core.data.db.StatusCount
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.labelRes
import com.diajarkoding.backupverifier.core.designsystem.uiFiles
import com.diajarkoding.backupverifier.core.designsystem.uiPlural
import com.diajarkoding.backupverifier.core.designsystem.uiText
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.work.PauseReason
import com.diajarkoding.backupverifier.core.work.ScanError
import com.diajarkoding.backupverifier.core.work.ThermalLevel
import com.diajarkoding.backupverifier.core.model.Format
import com.diajarkoding.backupverifier.core.model.ScanSessionState
import com.diajarkoding.backupverifier.core.work.ScanController
import com.diajarkoding.backupverifier.core.work.ScanStatusHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.stateIn

@Immutable data class StatusRow(@androidx.annotation.StringRes val labelRes: Int, val value: UiText)

@Immutable
data class ScanUi(
    val stateText: UiText = UiText.Res(R.string.scan_state_never),
    val canStart: Boolean = true,
    val running: Boolean = false,
    val filesText: UiText = UiText.Plain("0"),
    val bytesText: String = "0 B",
    val speedText: UiText = UiText.Plain("-"),
    val thermal: ThermalLevel? = null,
    val pauseReason: PauseReason? = null,
    val currentDir: String? = null,
    val error: ScanError? = null,
    val rows: List<StatusRow> = emptyList(),
    /** null = belum diketahui (indeterminate). Perkiraan: jumlah folder bertambah selama pemindaian. */
    val fraction: Float? = null,
    val dirsText: UiText? = null,
    val etaText: UiText? = null,
    val thermalWarn: Boolean = false,
    /** Folder masih ditemukan (total bertambah): persentase belum bermakna, tampilkan bar indeterminate. */
    val discovering: Boolean = false,
    val bytesSubText: UiText? = null,
    val speedSubText: UiText? = null,
)

@OptIn(FlowPreview::class)
@HiltViewModel
class ScanViewModel @Inject constructor(
    private val controller: ScanController,
    dao: ScanDao,
    live: ScanStatusHolder,
) : ViewModel() {

    /** (scanGen, selesai, total). Membawa gen supaya pasangan basi milik sesi sebelumnya tidak dipakai untuk sesi baru. */
    private val dirs: Flow<Triple<Int, Int, Int>> = dao.observeLatestSession().flatMapLatest { s ->
        if (s == null) flowOf(Triple(-1, 0, 0)) else combine(dao.observeDirsDone(s.scanGen), dao.observeDirsTotal(s.scanGen)) { d, t -> Triple(s.scanGen, d, t) }
    }

    private val monotonic = MonotonicFraction()
    private val discovery = DiscoveryTracker()

    private val bytesSeen: Flow<Long> = dao.observeLatestSession().flatMapLatest { s ->
        if (s == null) flowOf(0L) else dao.observeBytesSeen(s.scanGen)
    }

    private val summary: Flow<List<StatusCount>> = dao.observeLatestSession().flatMapLatest { s ->
        if (s == null) flowOf(emptyList()) else dao.observeStatusSummary(s.scanGen)
    }

    val state: StateFlow<ScanUi> = combine(live.state, dao.observeLatestSession(), summary, dirs, bytesSeen) { l, s, sum, (dGen, dDone0, dTotal0), seenBytes ->
        // Pasangan folder dari sesi lain (sesaat setelah sesi baru dimulai) dianggap belum ada.
        val fresh = s != null && dGen == s.scanGen
        val dDone = if (fresh) dDone0 else 0
        val dTotal = if (fresh) dTotal0 else 0
        val st = when {
            l.verifying -> uiText(R.string.scan_state_verifying, Format.count(l.verifyDone), Format.count(l.verifyTotal))
            l.running -> uiText(R.string.scan_state_running)
            s == null -> uiText(R.string.scan_state_never)
            s.state == ScanSessionState.FINISHED -> uiText(R.string.scan_state_done)
            s.state == ScanSessionState.PAUSED || s.state == ScanSessionState.RUNNING -> uiText(R.string.scan_state_paused)
            else -> uiText(R.string.scan_state_failed)
        }
        val files = if (l.running) l.filesSeen else s?.filesSeen ?: l.filesSeen
        val bytes = if (l.running) l.bytesRead else s?.bytesRead ?: l.bytesRead
        val raw = if (dTotal > 0 && (l.running || s?.state == ScanSessionState.FINISHED)) (dDone.toFloat() / dTotal).coerceIn(0f, 1f) else null
        // Total folder bertambah selama folder baru ditemukan, jadi rasio mentah bisa mundur; tampilkan yang tidak pernah turun.
        val discovering = discovery.update(s?.scanGen, dTotal, System.currentTimeMillis()) && l.running
        // Nilai hanya masuk pelacak "tidak turun" setelah folder selesai ditemukan; lonjakan sesaat di awal (mis. 1/1) tidak boleh menempel.
        val frac = if (l.verifying) (if (l.verifyTotal > 0) (l.verifyDone.toFloat() / l.verifyTotal).coerceIn(0f, 1f) else null) else if (discovering) null else monotonic.next(s?.scanGen, raw)
        val eta = if (l.running && frac != null && frac > 0.02f && s != null) {
            val elapsed = System.currentTimeMillis() - s.startedAt
            val remainMin = (elapsed * (1 - frac) / frac / 60_000).toLong()
            if (remainMin < 1) uiText(R.string.scan_eta_lt1) else uiPlural(R.plurals.scan_eta_min, remainMin.toInt(), remainMin)
        } else null
        ScanUi(
            fraction = frac, discovering = discovering && !l.verifying, dirsText = if (dTotal > 0 && !l.verifying) uiText(R.string.scan_dirs, Format.count(dDone.toLong()), Format.count(dTotal.toLong())) else null, etaText = eta,
            thermalWarn = l.thermal != null && l.thermal != ThermalLevel.NORMAL,
            stateText = st, canStart = !l.running && !l.verifying, running = l.running || l.verifying,
            filesText = uiFiles(files), bytesText = Format.bytes(bytes),
            bytesSubText = seenBytes.takeIf { it > 0 }?.let { uiText(R.string.scan_seen, Format.bytes(it)) },
            speedText = if (l.running) uiText(R.string.scan_speed, Format.rate(l.filesPerSec)) else UiText.Plain("-"),
            speedSubText = if (l.running) uiText(R.string.scan_speed_sub, Format.speed(l.mbps)) else null, thermal = l.thermal,
            pauseReason = l.pauseReason, currentDir = l.currentDir, error = l.error,
            rows = sum.sortedBy { it.status.ordinal }.map { StatusRow(it.status.labelRes(), uiText(R.string.scan_row, uiFiles(it.n), Format.bytes(it.bytes))) },
        )
    }.sample(250).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScanUi())

    fun start() = controller.start()
    fun pause() = controller.pause()
}

/**
 * Progres pindai tidak boleh mundur di layar. Dalam satu sesi (kunci = scanGen) nilai yang ditampilkan adalah
 * maksimum nilai mentah sejauh ini; sesi baru memulai dari nol. Nilai null (belum ada data) tidak menghapus riwayat.
 */
internal class MonotonicFraction {
    private var key: Int? = null
    private var best = 0f

    fun next(sessionKey: Int?, raw: Float?): Float? {
        if (sessionKey != key) { key = sessionKey; best = 0f }
        if (raw == null) return null
        if (raw > best) best = raw
        return best
    }
}

/**
 * Menentukan apakah folder masih ditemukan. Total folder (`dir_state`) bertambah selama penemuan, jadi persentase
 * baru bermakna setelah total berhenti naik [settleMs]. Setelah stabil, pertumbuhan kecil tidak membalik status;
 * baru bila total naik lebih dari [regrowFraction] dari total saat stabil (subpohon besar ditemukan).
 */
internal class DiscoveryTracker(private val settleMs: Long = 3_000, private val regrowFraction: Double = 0.05) {
    private var key: Int? = null
    private var lastTotal = 0
    private var lastGrowthAt = 0L
    private var discovering = true
    private var settledTotal = 0

    fun update(sessionKey: Int?, total: Int, now: Long): Boolean {
        if (sessionKey != key) { key = sessionKey; lastTotal = total; lastGrowthAt = now; discovering = true; settledTotal = 0 }
        if (total > lastTotal) {
            lastTotal = total; lastGrowthAt = now
            if (!discovering && total > settledTotal * (1 + regrowFraction)) discovering = true
        }
        if (discovering && now - lastGrowthAt >= settleMs) { discovering = false; settledTotal = lastTotal }
        return discovering
    }
}
