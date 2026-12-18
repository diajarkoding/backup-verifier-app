package com.diajarkoding.backupverifier.core.work

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ThermalLevel { NORMAL, LIGHT, MODERATE, SEVERE, CRITICAL, EMERGENCY, SHUTDOWN }

/** Alasan jeda otomatis sebagai kode (teksnya diterjemahkan di UI). */
sealed interface PauseReason {
    data class Hot(val level: ThermalLevel) : PauseReason
    data object BatteryLow : PauseReason
    data class BatteryHot(val tempC: Double) : PauseReason
}

enum class ScanErrorKind { LEGACY_OFF, NO_PERMISSION, NO_MANIFEST, BUSY }

/** Galat mulai pindai sebagai kode; [busyOp] terisi bila [kind] = BUSY. */
data class ScanError(val kind: ScanErrorKind, val busyOp: com.diajarkoding.backupverifier.core.data.delete.Operation? = null)

/** Status sesaat pemindaian untuk UI (hanya hidup selama proses; data permanen ada di Room). */
data class ScanLive(
    val running: Boolean = false,
    val filesSeen: Long = 0,
    val bytesRead: Long = 0,
    val mbps: Double = 0.0,
    /** File yang diperiksa per detik (dihaluskan). Naik terus walau data yang dibaca kecil, karena sebagian besar file hanya di-stat. */
    val filesPerSec: Double = 0.0,
    /** null = belum diketahui (belum berjalan). */
    val thermal: ThermalLevel? = null,
    val pauseReason: PauseReason? = null,
    val currentDir: String? = null,
    val error: ScanError? = null,
    /** Verifikasi penuh otomatis setelah pindai sedang berjalan ([AutoVerifier]). */
    val verifying: Boolean = false,
    val verifyDone: Long = 0,
    val verifyTotal: Long = 0,
)

@Singleton
class ScanStatusHolder @Inject constructor() {
    private val _state = MutableStateFlow(ScanLive())
    val state: StateFlow<ScanLive> = _state.asStateFlow()
    fun update(f: (ScanLive) -> ScanLive) = _state.update(f)
}
