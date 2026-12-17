package com.diajarkoding.backupverifier.core.data.delete

import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import com.diajarkoding.backupverifier.core.data.db.DeletionLogEntity
import com.diajarkoding.backupverifier.core.data.db.VerificationEntity
import com.diajarkoding.backupverifier.core.model.DeleteMethod
import com.diajarkoding.backupverifier.core.model.DeleteOutcome
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

enum class Step { AFTER_PENDING_LOGGED, AFTER_ACTION }

data class RunResult(
    val batchId: String,
    val ok: Int = 0,
    val failed: Int = 0,
    val skippedChanged: Int = 0,
    /** Alasan seluruh proses ditolak sebelum menyentuh file apa pun; null bila berjalan. */
    val refused: String? = null,
)

/**
 * Penghapusan. Berjalan di ViewModel saat app terbuka (bukan di worker). Aturan 4.9 ditegakkan DI SINI per file oleh
 * [DeletionGate], bukan oleh UI. Urutan per file (langkah 1-4 tak bisa dibatalkan di tengah):
 *  1. tulis baris log PENDING (rencana jalur sampah, sha256, manifest);
 *  2. gerbang 4.9 dengan stat baru; berubah -> SKIPPED_CHANGED, lainnya -> FAILED, file tidak disentuh;
 *  3. pindah ke sampah (tidak menimpa target) atau hapus permanen;
 *  4. log -> OK;
 *  5. beri tahu media scanner dan buang baris local_file.
 * Proses mati di antara 1 dan 4 meninggalkan PENDING yang diselesaikan [Reconciler] (hanya membaca).
 */
class DeleteExecutor(
    private val dao: DeleteDao,
    private val paths: StoragePaths,
    private val notifier: MediaNotifier,
    private val lock: OperationLock,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Hook uji: dipanggil pada titik-titik kritis (mis. melempar untuk mensimulasikan proses mati). */
    var hook: (suspend (Step, String) -> Unit)? = null

    /**
     * @param permanent non-null WAJIB untuk hapus permanen (hanya bisa dibuat dari teks "HAPUS"); null = pindah ke sampah.
     */
    suspend fun executeSession(
        sessionId: String,
        access: ManifestAccess,
        permanent: PermanentConfirmation?,
        includeRecent: Boolean,
        recentCutoff: Long,
        onProgress: (done: Int) -> Unit = {},
    ): RunResult {
        val batchId = "b" + clock() + "-" + UUID.randomUUID().toString().take(8)
        if (clock() - access.createdAt > DeletionGate.MANIFEST_MAX_AGE_MS) return RunResult(batchId, refused = DeletionGate.Block.MANIFEST_TOO_OLD.text)
        if (!lock.tryAcquire(Operation.DELETE)) return RunResult(batchId, refused = "operasi lain sedang berjalan: ${lock.current.value?.label}")
        try {
            Reconciler(dao, clock).run()
            val method = if (permanent != null) DeleteMethod.DELETE_PERMANENT else DeleteMethod.TRASH
            var ok = 0; var failed = 0; var skipped = 0; var done = 0
            var after = ""
            while (true) {
                val batch = dao.verifiedBatch(sessionId, after, if (includeRecent) 1 else 0, recentCutoff, BATCH)
                if (batch.isEmpty()) break
                for (rec in batch) {
                    when (deleteOne(batchId, rec, access, method)) {
                        DeleteOutcome.OK -> ok++
                        DeleteOutcome.SKIPPED_CHANGED -> skipped++
                        else -> failed++
                    }
                    onProgress(++done)
                }
                after = batch.last().path
            }
            return RunResult(batchId, ok, failed, skipped)
        } finally { lock.release(Operation.DELETE) }
    }

    internal suspend fun deleteOne(batchId: String, rec: VerificationEntity, access: ManifestAccess, method: DeleteMethod): DeleteOutcome =
        withContext(NonCancellable) {
            val path = rec.path
            val rel = runCatching { paths.scanRoot.toPath().normalize().relativize(File(path).toPath().normalize()).toString() }.getOrDefault(path)
            val trashPath = if (method == DeleteMethod.TRASH) File(paths.trashRoot, "$batchId/$rel").path else null
            val logId = dao.insertLog(
                DeletionLogEntity(
                    batchId = batchId, originalPath = path, trashPath = trashPath, size = rec.size, sha256 = rec.sha256, manifestId = rec.manifestId,
                    manifestRelPath = rec.manifestRelPath, method = method, requestedAt = clock(), completedAt = null, outcome = DeleteOutcome.PENDING, error = null,
                ),
            )
            hook?.invoke(Step.AFTER_PENDING_LOGGED, path)

            val stat = Fs.stat(path)
            val block = DeletionGate.check(
                DeletionGate.Input(
                    path = path, scanRoot = paths.scanRoot, trashRoot = paths.trashRoot, stat = stat,
                    symlinkInPath = Fs.symlinkInPath(paths.scanRoot, path), record = dao.verification(rec.sessionId, path),
                    activeManifestId = access.manifestId, manifestCreatedAt = access.createdAt,
                    manifestHasIdentity = access.hasIdentity(rec.size, rec.sha256), now = clock(),
                ),
            )
            if (block != null) {
                val outcome = if (block.changed) DeleteOutcome.SKIPPED_CHANGED else DeleteOutcome.FAILED
                dao.finishLog(logId, outcome, clock(), "ditolak gerbang 4.9: ${block.text}")
                return@withContext outcome
            }
            try {
                if (method == DeleteMethod.TRASH) moveToTrash(File(path), File(trashPath!!)) else deletePermanent(File(path))
            } catch (e: IOException) {
                dao.finishLog(logId, DeleteOutcome.FAILED, clock(), e.message ?: e.javaClass.simpleName)
                return@withContext DeleteOutcome.FAILED
            }
            hook?.invoke(Step.AFTER_ACTION, path)
            dao.finishLog(logId, DeleteOutcome.OK, clock(), null)
            notifier.changed(path)
            dao.deleteLocalByPath(path)
            DeleteOutcome.OK
        }

    private fun moveToTrash(src: File, dst: File) {
        if (Fs.existsNoFollow(dst.path)) throw IOException("target di sampah sudah ada: tidak menimpa")
        val parent = dst.parentFile ?: throw IOException("jalur sampah tidak valid")
        if (!parent.isDirectory && !parent.mkdirs()) throw IOException("gagal membuat folder sampah")
        val nomedia = File(paths.trashRoot, ".nomedia")
        if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        if (!src.renameTo(dst)) throw IOException("renameTo gagal (file tidak dipindah)")
    }

    private fun deletePermanent(f: File) {
        if (!f.delete()) throw IOException("File.delete() gagal")
    }

    companion object { const val BATCH = 500 }
}
