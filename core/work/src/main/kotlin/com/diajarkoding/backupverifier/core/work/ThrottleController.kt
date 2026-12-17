package com.diajarkoding.backupverifier.core.work

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Adaptasi termal dan baterai (prompt 4.6):
 * MODERATE -> paralelisme 1 + jeda 50 ms tiap 64 MB; SEVERE atau lebih -> jeda total;
 * baterai < 15% atau suhu baterai >= 42 C -> jeda.
 */
class ThrottleController(private val ctx: Context) {
    private val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile private var thermal: Int = PowerManager.THERMAL_STATUS_NONE
    private val listener = PowerManager.OnThermalStatusChangedListener { thermal = it }
    private val moderateLock = Mutex()
    private val sinceLastPause = AtomicLong()

    fun start() {
        thermal = pm.currentThermalStatus
        pm.addThermalStatusListener(executor, listener)
    }

    fun stop() {
        pm.removeThermalStatusListener(listener)
        executor.shutdown()
    }

    val thermalLabel: String
        get() = when (thermal) {
            PowerManager.THERMAL_STATUS_NONE -> "normal"
            PowerManager.THERMAL_STATUS_LIGHT -> "ringan"
            PowerManager.THERMAL_STATUS_MODERATE -> "sedang (dibatasi)"
            PowerManager.THERMAL_STATUS_SEVERE -> "berat (jeda)"
            PowerManager.THERMAL_STATUS_CRITICAL -> "kritis (jeda)"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "darurat (jeda)"
            else -> "mati total (jeda)"
        }

    private val moderate get() = thermal == PowerManager.THERMAL_STATUS_MODERATE

    /** Alasan jeda, atau null bila boleh jalan. */
    fun pauseReason(): String? {
        if (thermal >= PowerManager.THERMAL_STATUS_SEVERE) return "Perangkat terlalu panas ($thermalLabel)"
        val b: Intent? = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (b != null) {
            val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val tempC = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0
            if (level >= 0 && level * 100 / scale < 15) return "Baterai di bawah 15%"
            if (tempC >= 42.0) return "Suhu baterai ${tempC}°C (>= 42°C)"
        }
        return null
    }

    /** Tunggu sampai boleh jalan; [onPause] dipanggil tiap detik selama jeda. */
    suspend fun gate(onPause: (String?) -> Unit) {
        var paused = false
        while (true) {
            val r = pauseReason() ?: break
            paused = true; onPause(r); delay(1000)
        }
        if (paused) onPause(null)
    }

    /** Pada MODERATE hanya satu pekerja aktif. */
    suspend fun <T> guarded(block: suspend () -> T): T = if (moderate) moderateLock.withLock { block() } else block()

    suspend fun accountBytes(n: Long) {
        if (moderate && sinceLastPause.addAndGet(n) >= 64L * 1024 * 1024) {
            sinceLastPause.set(0); delay(50)
        }
    }
}
