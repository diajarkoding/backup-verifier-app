package com.diajarkoding.backupverifier.core.work

import android.content.Context
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import com.diajarkoding.backupverifier.core.data.db.ScanDao
import com.diajarkoding.backupverifier.core.data.manifest.ManifestReader
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScanRunner @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val manifests: ManifestRepository,
    private val dao: ScanDao,
    private val status: ScanStatusHolder,
    private val lock: com.diajarkoding.backupverifier.core.data.delete.OperationLock,
    private val settings: com.diajarkoding.backupverifier.core.data.SettingsRepository,
) {
    /** API 29 tanpa mode storage legacy: layar blokir terminal (mockup 02). */
    fun legacyBlocked(): Boolean = Build.VERSION.SDK_INT == 29 && !Environment.isExternalStorageLegacy()

    /** Prasyarat keselamatan (prompt 4.2). Mengembalikan pesan kesalahan atau null bila siap. */
    fun precondition(): String? {
        if (Build.VERSION.SDK_INT == 29 && !Environment.isExternalStorageLegacy()) {
            return "Mode storage legacy tidak aktif di perangkat ini (isExternalStorageLegacy=false). Pemindaian dihentikan; cadangan via SAF belum tersedia di MVP."
        }
        val ok = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED
        return if (ok) null else "Izin akses storage belum diberikan."
    }

    /** @return true bila selesai, false bila dijeda. Melempar bila tidak bisa mulai. */
    suspend fun run(beforeDir: (suspend (String) -> Unit)? = null): Boolean {
        precondition()?.let { msg -> status.update { it.copy(error = msg, running = false) }; throw IllegalStateException(msg) }
        val m = manifests.active() ?: "Belum ada manifest. Impor manifest dulu.".let { msg -> status.update { it.copy(error = msg) }; throw IllegalStateException(msg) }
        if (!lock.tryAcquire(com.diajarkoding.backupverifier.core.data.delete.Operation.SCAN)) {
            val msg = "Tidak bisa memindai: ${lock.current.value?.label ?: "operasi lain"} sedang berjalan."
            status.update { it.copy(error = msg, running = false) }
            throw IllegalStateException(msg)
        }
        val reader = ManifestReader(manifests.fileOf(m), m.partialSpec)
        try {
            val engine = ScanEngine(dao, reader, m.id, Environment.getExternalStorageDirectory(), ThrottleController(ctx), status, extraExcluded = settings.excludedFolders.first())
            engine.beforeDir = beforeDir
            return engine.run()
        } finally { reader.close(); lock.release(com.diajarkoding.backupverifier.core.data.delete.Operation.SCAN) }
    }
}
