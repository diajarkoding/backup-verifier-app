package com.diajarkoding.backupverifier.core.data.delete

import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import com.diajarkoding.backupverifier.core.data.db.DeletionLogEntity
import com.diajarkoding.backupverifier.core.model.DeleteMethod
import com.diajarkoding.backupverifier.core.model.DeleteOutcome
import java.io.File
import java.io.IOException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

data class TrashResult(val ok: Int = 0, val failed: Int = 0, val refused: String? = null)

/**
 * Sampah app: pulihkan ke path asal dan kosongkan (manual saja, tidak ada pengosongan otomatis). Isi sampah diturunkan dari
 * `deletion_log` (baris TRASH yang OK dan belum diikuti RESTORE/DELETE_PERMANENT OK untuk trashPath yang sama).
 */
class TrashRepository(
    private val dao: DeleteDao,
    private val paths: StoragePaths,
    private val notifier: MediaNotifier,
    private val lock: OperationLock,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    var hook: (suspend (Step, String) -> Unit)? = null

    suspend fun restore(rows: List<DeletionLogEntity>): TrashResult {
        if (!lock.tryAcquire(Operation.DELETE)) return TrashResult(refused = "operasi lain sedang berjalan: ${lock.current.value?.label}")
        try {
            Reconciler(dao, clock).run()
            var ok = 0; var failed = 0
            for (r in rows) if (restoreOne(r) == DeleteOutcome.OK) ok++ else failed++
            return TrashResult(ok, failed)
        } finally { lock.release(Operation.DELETE) }
    }

    suspend fun restoreAll(): TrashResult {
        if (!lock.tryAcquire(Operation.DELETE)) return TrashResult(refused = "operasi lain sedang berjalan: ${lock.current.value?.label}")
        try {
            Reconciler(dao, clock).run()
            var ok = 0; var failed = 0; var after = 0L
            while (true) {
                val b = dao.trashBatch(after, 200)
                if (b.isEmpty()) break
                for (r in b) if (restoreOne(r) == DeleteOutcome.OK) ok++ else failed++
                after = b.last().id
            }
            return TrashResult(ok, failed)
        } finally { lock.release(Operation.DELETE) }
    }

    /** Kosongkan sampah: permanen, jadi butuh [PermanentConfirmation]. Setiap file dicatat di log. */
    suspend fun emptyTrash(confirmation: PermanentConfirmation, onProgress: (Int) -> Unit = {}): TrashResult {
        check(confirmation.text == PermanentConfirmation.REQUIRED)
        if (!lock.tryAcquire(Operation.DELETE)) return TrashResult(refused = "operasi lain sedang berjalan: ${lock.current.value?.label}")
        try {
            Reconciler(dao, clock).run()
            var ok = 0; var failed = 0; var after = 0L; var n = 0
            while (true) {
                val b = dao.trashBatch(after, 200)
                if (b.isEmpty()) break
                for (r in b) { if (purgeOne(r) == DeleteOutcome.OK) ok++ else failed++; onProgress(++n) }
                after = b.last().id
            }
            return TrashResult(ok, failed)
        } finally { lock.release(Operation.DELETE) }
    }

    private suspend fun logRow(src: DeletionLogEntity, method: DeleteMethod) = dao.insertLog(
        DeletionLogEntity(
            batchId = src.batchId, originalPath = src.originalPath, trashPath = src.trashPath, size = src.size, sha256 = src.sha256,
            manifestId = src.manifestId, manifestRelPath = src.manifestRelPath, method = method, requestedAt = clock(),
            completedAt = null, outcome = DeleteOutcome.PENDING, error = null, kind = src.kind,
        ),
    )

    internal suspend fun restoreOne(src: DeletionLogEntity): DeleteOutcome = withContext(NonCancellable) {
        val logId = logRow(src, DeleteMethod.RESTORE)
        hook?.invoke(Step.AFTER_PENDING_LOGGED, src.originalPath)
        val trash = src.trashPath ?: return@withContext fail(logId, "tidak ada jalur sampah")
        DeletionGate.pathBlock(src.originalPath, paths.scanRoot, paths.trashRoot)?.let { return@withContext fail(logId, "jalur asal ditolak: ${it.text}") }
        if (!File(trash).toPath().normalize().startsWith(paths.trashRoot.toPath().normalize())) return@withContext fail(logId, "file bukan di folder sampah")
        val st = Fs.stat(trash) ?: return@withContext fail(logId, "file tidak ada di sampah")
        if (!st.isRegular || st.size != src.size) return@withContext fail(logId, "ukuran file di sampah (${st.size}) berbeda dari yang tercatat (${src.size})")
        // renameTo menimpa target di Linux: jalur asal tidak boleh sudah terisi (mungkin file baru milik pengguna).
        if (Fs.existsNoFollow(src.originalPath)) return@withContext fail(logId, "jalur asal sudah terisi; pemulihan ditolak agar tidak menimpa")
        if (Fs.symlinkInPath(paths.scanRoot, src.originalPath)) return@withContext fail(logId, "jalur asal melalui symlink")
        val dst = File(src.originalPath)
        val parent = dst.parentFile
        if (parent != null && !parent.isDirectory && !parent.mkdirs()) return@withContext fail(logId, "gagal membuat folder asal")
        if (!File(trash).renameTo(dst)) return@withContext fail(logId, "renameTo gagal")
        hook?.invoke(Step.AFTER_ACTION, src.originalPath)
        dao.finishLog(logId, DeleteOutcome.OK, clock(), null)
        notifier.changed(src.originalPath)
        Fs.pruneEmptyDirs(File(trash).parentFile, paths.trashRoot)
        DeleteOutcome.OK
    }

    internal suspend fun purgeOne(src: DeletionLogEntity): DeleteOutcome = withContext(NonCancellable) {
        val logId = logRow(src, DeleteMethod.DELETE_PERMANENT)
        hook?.invoke(Step.AFTER_PENDING_LOGGED, src.trashPath ?: src.originalPath)
        val trash = src.trashPath ?: return@withContext fail(logId, "tidak ada jalur sampah")
        // Pengaman: hanya file DI DALAM folder sampah yang boleh dihapus permanen lewat jalur ini.
        if (!File(trash).toPath().normalize().startsWith(paths.trashRoot.toPath().normalize())) return@withContext fail(logId, "file bukan di folder sampah")
        if (Fs.symlinkInPath(paths.trashRoot, trash)) return@withContext fail(logId, "melalui symlink")
        if (!Fs.existsNoFollow(trash)) {
            dao.finishLog(logId, DeleteOutcome.OK, clock(), "file sudah tidak ada di sampah")
            return@withContext DeleteOutcome.OK
        }
        try {
            if (!File(trash).delete()) throw IOException("File.delete() gagal")
        } catch (e: IOException) { return@withContext fail(logId, e.message ?: "gagal") }
        hook?.invoke(Step.AFTER_ACTION, trash)
        dao.finishLog(logId, DeleteOutcome.OK, clock(), null)
        Fs.pruneEmptyDirs(File(trash).parentFile, paths.trashRoot)
        DeleteOutcome.OK
    }

    private suspend fun fail(logId: Long, msg: String): DeleteOutcome {
        dao.finishLog(logId, DeleteOutcome.FAILED, clock(), msg)
        return DeleteOutcome.FAILED
    }
}
