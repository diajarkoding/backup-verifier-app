package com.diajarkoding.backupverifier.feature.scan

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.data.db.ScanDao
import com.diajarkoding.backupverifier.core.data.db.StatusCount
import com.diajarkoding.backupverifier.core.model.FileStatus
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

@Immutable data class StatusRow(val label: String, val countText: String, val sizeText: String)

@Immutable
data class ScanUi(
    val stateText: String = "Belum pernah dipindai",
    val canStart: Boolean = true,
    val running: Boolean = false,
    val filesText: String = "0 file",
    val bytesText: String = "0 B",
    val speedText: String = "-",
    val thermalText: String = "-",
    val pauseReason: String? = null,
    val currentDir: String? = null,
    val error: String? = null,
    val rows: List<StatusRow> = emptyList(),
    /** null = belum diketahui (indeterminate). Perkiraan: jumlah folder bertambah selama pemindaian. */
    val fraction: Float? = null,
    val dirsText: String? = null,
    val etaText: String? = null,
    val thermalWarn: Boolean = false,
    /** Folder masih ditemukan (total bertambah): persentase belum bermakna, tampilkan bar indeterminate. */
    val discovering: Boolean = false,
    val bytesSubText: String? = null,
    val speedSubText: String? = null,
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
            l.running -> "Memindai…"
            s == null -> "Belum pernah dipindai"
            s.state == ScanSessionState.FINISHED -> "Selesai"
            s.state == ScanSessionState.PAUSED || s.state == ScanSessionState.RUNNING -> "Dijeda (bisa dilanjutkan)"
            else -> "Gagal"
        }
        val files = if (l.running) l.filesSeen else s?.filesSeen ?: l.filesSeen
        val bytes = if (l.running) l.bytesRead else s?.bytesRead ?: l.bytesRead
        val raw = if (dTotal > 0 && (l.running || s?.state == ScanSessionState.FINISHED)) (dDone.toFloat() / dTotal).coerceIn(0f, 1f) else null
        // Total folder bertambah selama folder baru ditemukan, jadi rasio mentah bisa mundur; tampilkan yang tidak pernah turun.
        val discovering = discovery.update(s?.scanGen, dTotal, System.currentTimeMillis()) && l.running
        // Nilai hanya masuk pelacak "tidak turun" setelah folder selesai ditemukan; lonjakan sesaat di awal (mis. 1/1) tidak boleh menempel.
        val frac = if (discovering) null else monotonic.next(s?.scanGen, raw)
        val eta = if (l.running && frac != null && frac > 0.02f && s != null) {
            val elapsed = System.currentTimeMillis() - s.startedAt
            val remainMin = (elapsed * (1 - frac) / frac / 60_000).toLong()
            if (remainMin < 1) "kurang dari 1 menit lagi" else "sekitar $remainMin menit lagi"
        } else null
        ScanUi(
            fraction = frac, discovering = discovering, dirsText = if (dTotal > 0) "Folder ${Format.count(dDone.toLong())} / ${Format.count(dTotal.toLong())}" else null, etaText = eta,
            thermalWarn = l.thermal != "normal" && l.thermal != "-",
            stateText = st, canStart = !l.running, running = l.running,
            filesText = "${Format.count(files)} file", bytesText = "${Format.bytes(bytes)} dibaca",
            bytesSubText = seenBytes.takeIf { it > 0 }?.let { "dari ${Format.bytes(it)} terlihat" },
            speedText = if (l.running) Format.fileRate(l.filesPerSec) else "-",
            speedSubText = if (l.running) "${Format.speed(l.mbps)} dibaca" else null, thermalText = l.thermal,
            pauseReason = l.pauseReason, currentDir = l.currentDir, error = l.error,
            rows = sum.sortedBy { it.status.ordinal }.map { StatusRow(label(it.status), Format.count(it.n), Format.bytes(it.bytes)) },
        )
    }.sample(250).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScanUi())

    fun start() = controller.start()
    fun pause() = controller.pause()

    private fun label(s: FileStatus) = when (s) {
        FileStatus.VERIFIED -> "Cocok penuh (file kecil)"
        FileStatus.PROBABLE_MATCH -> "Kemungkinan cocok"
        FileStatus.NOT_IN_MANIFEST -> "Belum ada di backup"
        FileStatus.SIZE_MATCH -> "Ukuran sama saja"
        FileStatus.MISMATCH -> "Isi berbeda"
        FileStatus.CHANGED_SINCE_HASH -> "Ditunda / berubah"
        FileStatus.UNREADABLE -> "Tidak terbaca"
        FileStatus.EXCLUDED -> "Dikecualikan (0 byte)"
    }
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
