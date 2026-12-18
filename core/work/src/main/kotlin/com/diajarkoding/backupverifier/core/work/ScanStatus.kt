package com.diajarkoding.backupverifier.core.work

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Status sesaat pemindaian untuk UI (hanya hidup selama proses; data permanen ada di Room). */
data class ScanLive(
    val running: Boolean = false,
    val filesSeen: Long = 0,
    val bytesRead: Long = 0,
    val mbps: Double = 0.0,
    /** File yang diperiksa per detik (dihaluskan). Naik terus walau data yang dibaca kecil, karena sebagian besar file hanya di-stat. */
    val filesPerSec: Double = 0.0,
    val thermal: String = "-",
    val pauseReason: String? = null,
    val currentDir: String? = null,
    val error: String? = null,
)

@Singleton
class ScanStatusHolder @Inject constructor() {
    private val _state = MutableStateFlow(ScanLive())
    val state: StateFlow<ScanLive> = _state.asStateFlow()
    fun update(f: (ScanLive) -> ScanLive) = _state.update(f)
}
