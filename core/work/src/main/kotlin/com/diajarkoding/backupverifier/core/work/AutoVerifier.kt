package com.diajarkoding.backupverifier.core.work

import android.content.Context
import com.diajarkoding.backupverifier.core.data.SettingsRepository
import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import com.diajarkoding.backupverifier.core.data.delete.OperationLock
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Verifikasi penuh otomatis setelah pindai selesai: SHA-256 penuh untuk semua file yang baru cocok lewat ukuran + sidik jari
 * (PROBABLE_MATCH), memakai [Stage3Verifier] yang sama dengan alur hapus (throttle suhu/baterai, kunci operasi, deteksi perubahan).
 * Hasilnya hanya memperjelas status (VERIFIED atau MISMATCH); aturan hapus tidak berubah: alur hapus tetap memverifikasi ulang
 * dalam sesinya sendiri sebelum menghapus.
 */
@Singleton
class AutoVerifier @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val manifests: ManifestRepository,
    private val dao: DeleteDao,
    private val lock: OperationLock,
    private val settings: SettingsRepository,
    private val status: ScanStatusHolder,
) {
    /** @return hasil, atau null bila dimatikan di Pengaturan / tidak ada manifest. Pembatalan (CancellationException) dilempar ulang; hasil parsial sudah tersimpan per file. */
    suspend fun runIfEnabled(): Stage3Result? {
        if (!settings.autoFullVerify.first()) return null
        val access = manifests.openAccess() ?: return null
        status.update { it.copy(verifying = true, verifyDone = 0, verifyTotal = 0) }
        try {
            // includeRecent = true: file baru pun diperjelas statusnya (kategori "baru" tetap dipisah oleh ResultRules).
            return Stage3Verifier(dao, access, lock, ThrottleController(ctx))
                .run(UUID.randomUUID().toString(), Stage3Scope(includeRecent = true, recentCutoff = 0)) { p ->
                    status.update { it.copy(verifyDone = p.done.toLong(), verifyTotal = p.total) }
                }
        } finally {
            status.update { it.copy(verifying = false) }
            access.close()
        }
    }
}
