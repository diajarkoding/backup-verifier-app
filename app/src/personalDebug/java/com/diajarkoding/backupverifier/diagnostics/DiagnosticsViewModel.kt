package com.diajarkoding.backupverifier.diagnostics

import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "BVDiag"

data class DiagnosticsState(
    val env: String = "",
    val cpuFeatures: String = "",
    val sha: String = "belum dijalankan",
    val read: String = "belum dijalankan",
    val busy: Boolean = false,
)

class DiagnosticsViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(DiagnosticsState())
    val state: StateFlow<DiagnosticsState> = _state.asStateFlow()

    private val testDir = File(Environment.getExternalStorageDirectory(), "BVTest")

    init {
        refreshEnv()
    }

    fun hasStorageAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= 30) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                getApplication(), android.Manifest.permission.READ_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }

    fun refreshEnv() {
        val legacy = Environment.isExternalStorageLegacy()
        val env = buildString {
            appendLine("Perangkat      : ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Build.VERSION.SDK_INT : ${Build.VERSION.SDK_INT} (Android ${Build.VERSION.RELEASE})")
            appendLine("isExternalStorageLegacy() : $legacy" + if (!legacy && Build.VERSION.SDK_INT == 29) "  <-- PERINGATAN: scan tidak boleh lanjut" else "")
            if (Build.VERSION.SDK_INT >= 30) appendLine("isExternalStorageManager() : ${Environment.isExternalStorageManager()}")
            appendLine("Akses baca storage : ${hasStorageAccess()}")
            appendLine("ABI            : ${Build.SUPPORTED_ABIS.joinToString()}")
            append("Folder uji     : $testDir (ada=${testDir.isDirectory})")
        }
        _state.update { it.copy(env = env, cpuFeatures = readCpuFeatures()) }
        Log.i(TAG, "ENV\n$env")
    }

    /** Hanya ditampilkan; tidak dipakai untuk logika (prompt F0). */
    private fun readCpuFeatures(): String = try {
        val lines = File("/proc/cpuinfo").readLines().filter { it.startsWith("Features") }
        val grouped = lines.groupingBy { it.substringAfter(':').trim() }.eachCount()
        if (grouped.isEmpty()) "(tidak ada baris Features)" else grouped.entries.joinToString("\n\n") { (f, n) ->
            "$n core: $f\n-> flag sha2 ${if (" sha2" in " $f ") "ADA" else "tidak tampak"} (informasi saja)"
        }
    } catch (e: Exception) {
        "gagal membaca /proc/cpuinfo: ${e.message}"
    }

    fun runSha() = launchBusy {
        _state.update { it.copy(sha = "berjalan… (buffer 64 MB, 1 pemanasan + 5 ulangan per konfigurasi)") }
        val text = withContext(Dispatchers.Default) {
            val buf = Sha256Bench.makeBuffer()
            val r1 = Sha256Bench.run(buf, threads = 1)
            val r2 = Sha256Bench.run(buf, threads = 2)
            buildString {
                appendLine("Provider: ${r1.provider}  (1 MB = 1.000.000 byte; potongan 256 KiB)")
                for (r in listOf(r1, r2)) {
                    appendLine("${r.label}: median ${fmt(r.medianMbps)} MB/s total  | ulangan: ${r.runsMbps.joinToString { fmt(it) }}")
                }
                append("Skala 2 thread vs 1: ${fmt(r2.medianMbps / r1.medianMbps)}x")
            }
        }
        Log.i(TAG, "SHA256\n$text")
        _state.update { it.copy(sha = text) }
    }

    fun runRead() = launchBusy {
        if (!hasStorageAccess()) {
            _state.update { it.copy(read = "Izin storage belum diberikan. Tekan 'Minta izin storage'.") }
            return@launchBusy
        }
        val file = SeqReadBench.pickFile(testDir)
        if (file == null) {
            _state.update {
                it.copy(
                    read = "Tidak ada file >= 256 MiB di $testDir.\nBuat dengan:\n" +
                        "adb shell dd if=/dev/urandom of=/sdcard/BVTest/bench_1gb.bin bs=1048576 count=1024",
                )
            }
            return@launchBusy
        }
        _state.update { it.copy(read = "membaca ${file.name} (${file.length() / 1_000_000} MB)…") }
        val text = withContext(Dispatchers.IO) {
            val runs = SeqReadBench.run(file)
            buildString {
                appendLine("File: ${file.name}, ${file.length()} byte")
                runs.forEach {
                    appendLine("${it.label}: ${fmt(it.mbps)} MB/s (${it.bytes} byte, ${it.millis} ms)")
                }
                append("BELUM DIVERIFIKASI: apakah jalan 1 dingin (reboot dulu agar dingin). Jalan 2 jauh lebih cepat = cache RAM.")
            }
        }
        Log.i(TAG, "SEQREAD\n$text")
        _state.update { it.copy(read = text) }
    }

    private fun launchBusy(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                Log.e(TAG, "benchmark gagal", e)
                _state.update { it.copy(read = "GAGAL: ${e::class.simpleName}: ${e.message}") }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)
}
