package com.diajarkoding.backupverifier.feature.scan

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.data.db.ScanDao
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.model.Format
import com.diajarkoding.backupverifier.core.model.ScanSessionState
import com.diajarkoding.backupverifier.core.work.ScanController
import com.diajarkoding.backupverifier.core.work.ScanStatusHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.SharingStarted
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
)

@OptIn(FlowPreview::class)
@HiltViewModel
class ScanViewModel @Inject constructor(
    private val controller: ScanController,
    dao: ScanDao,
    live: ScanStatusHolder,
) : ViewModel() {

    val state: StateFlow<ScanUi> = combine(live.state, dao.observeLatestSession(), dao.observeStatusSummary()) { l, s, sum ->
        val st = when {
            l.running -> "Memindai…"
            s == null -> "Belum pernah dipindai"
            s.state == ScanSessionState.FINISHED -> "Selesai"
            s.state == ScanSessionState.PAUSED || s.state == ScanSessionState.RUNNING -> "Dijeda (bisa dilanjutkan)"
            else -> "Gagal"
        }
        val files = if (l.running) l.filesSeen else s?.filesSeen ?: l.filesSeen
        val bytes = if (l.running) l.bytesRead else s?.bytesRead ?: l.bytesRead
        ScanUi(
            stateText = st, canStart = !l.running, running = l.running,
            filesText = "${Format.count(files)} file", bytesText = "${Format.bytes(bytes)} dibaca",
            speedText = if (l.running) Format.speed(l.mbps) else "-", thermalText = l.thermal,
            pauseReason = l.pauseReason, currentDir = l.currentDir, error = l.error,
            rows = sum.sortedBy { it.status.ordinal }.map { StatusRow(label(it.status), Format.count(it.n), Format.bytes(it.bytes)) },
        )
    }.sample(250).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScanUi())

    fun start() = controller.start()
    fun pause() = controller.pause()

    private fun label(s: FileStatus) = when (s) {
        FileStatus.VERIFIED -> "VERIFIED (file kecil, cocok penuh)"
        FileStatus.PROBABLE_MATCH -> "PROBABLE_MATCH (kemungkinan cocok)"
        FileStatus.NOT_IN_MANIFEST -> "NOT_IN_MANIFEST (belum ada di backup)"
        FileStatus.SIZE_MATCH -> "SIZE_MATCH"
        FileStatus.MISMATCH -> "MISMATCH"
        FileStatus.CHANGED_SINCE_HASH -> "CHANGED_SINCE_HASH (ditunda/berubah)"
        FileStatus.UNREADABLE -> "UNREADABLE (tidak terbaca)"
        FileStatus.EXCLUDED -> "EXCLUDED (0 byte)"
    }
}
