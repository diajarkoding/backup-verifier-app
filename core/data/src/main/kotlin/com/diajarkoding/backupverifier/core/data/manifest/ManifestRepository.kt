package com.diajarkoding.backupverifier.core.data.manifest

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.diajarkoding.backupverifier.core.data.db.AppDb
import com.diajarkoding.backupverifier.core.data.db.ManifestEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

@Singleton
class ManifestRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val db: AppDb,
) {
    private val dir get() = File(ctx.filesDir, "manifests").also { it.mkdirs() }

    fun observeActive(): Flow<ManifestEntity?> = db.manifestDao().observeActive()
    suspend fun active(): ManifestEntity? = db.manifestDao().active()

    fun fileOf(m: ManifestEntity): File = File(dir, m.dbFileName)

    /** Akses manifest aktif untuk sesi verifikasi/hapus. null bila belum ada manifest. Wajib ditutup pemanggil. */
    suspend fun openAccess(): com.diajarkoding.backupverifier.core.data.delete.ReaderManifestAccess? {
        val m = db.manifestDao().active() ?: return null
        return com.diajarkoding.backupverifier.core.data.delete.ReaderManifestAccess(m.id, m.createdAt, ManifestReader(fileOf(m), m.partialSpec))
    }

    /** Pembaca read-only manifest aktif (untuk label FR-28). null bila belum ada manifest. Penutup tanggung jawab pemanggil. */
    suspend fun openActiveReader(): ManifestReader? {
        val m = db.manifestDao().active() ?: return null
        return ManifestReader(fileOf(m), m.partialSpec)
    }

    /**
     * Satu-satunya jalur impor (picker, VIEW, SEND): salin stream ke file sementara internal sambil menghitung byte
     * (batal bila > 200 MB), validasi, lalu pindahkan. Manifest baru menggantikan yang lama dan menghapus hasil scan lama
     * (status lama tidak berlaku untuk manifest lain).
     */
    suspend fun import(uri: Uri): ManifestEntity = withContext(Dispatchers.IO) {
        val tmp = File(dir, "import-${System.nanoTime()}.tmp")
        try {
            val md = MessageDigest.getInstance("SHA-256")
            var total = 0L
            val input = ctx.contentResolver.openInputStream(uri) ?: throw ManifestRejectedException("File tidak bisa dibuka.")
            input.use { ins ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > ManifestValidator.MAX_BYTES) throw ManifestRejectedException("Ukuran file melebihi batas 200 MB.")
                        md.update(buf, 0, n); out.write(buf, 0, n)
                    }
                }
            }
            val meta = ManifestValidator.validate(tmp, fallbackLabel = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "manifest")
            val name = "manifest-${System.currentTimeMillis()}.bvm"
            if (!tmp.renameTo(File(dir, name))) throw IOException("Gagal memindahkan manifest ke penyimpanan internal.")
            val old = db.manifestDao().active()
            val entity = ManifestEntity(
                label = meta.label, formatVersion = meta.formatVersion, hashAlgo = meta.hashAlgo, partialSpec = meta.partialSpec,
                createdAt = meta.createdAtMs, importedAt = System.currentTimeMillis(), entryCount = meta.entryCount,
                fileSha256 = md.digest(), dbFileName = name,
            )
            val id = db.withTransaction {
                db.scanDao().clearAll()
                db.manifestDao().deleteAll()
                db.manifestDao().insert(entity)
            }
            old?.let { File(dir, it.dbFileName).delete() }
            entity.copy(id = id)
        } finally {
            tmp.delete()
        }
    }
}
