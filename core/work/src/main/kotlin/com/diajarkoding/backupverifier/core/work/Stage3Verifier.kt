package com.diajarkoding.backupverifier.core.work

import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import com.diajarkoding.backupverifier.core.data.db.Stage3Candidate
import com.diajarkoding.backupverifier.core.data.db.VerificationEntity
import com.diajarkoding.backupverifier.core.data.delete.FileStat
import com.diajarkoding.backupverifier.core.data.delete.Operation
import com.diajarkoding.backupverifier.core.data.delete.OperationLock
import com.diajarkoding.backupverifier.core.data.delete.ReaderManifestAccess
import com.diajarkoding.backupverifier.core.hashing.Bvp1Hasher
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.model.ReasonCode
import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class Stage3Scope(val includeRecent: Boolean, val recentCutoff: Long, val folder: String? = null,
    /** Bila tidak null: hanya id ini yang diverifikasi (pilihan eksplisit pengguna). Selalu irisan dengan filter status/umur. */
    val ids: Set<Long>? = null,
)
data class Stage3Progress(val done: Int, val total: Long, val verified: Int, val mismatch: Int = 0, val changed: Int = 0, val bytesDone: Long = 0)
data class Stage3Result(
    val sessionId: String,
    val verified: Int = 0,
    val mismatch: Int = 0,
    val changed: Int = 0,
    val unreadable: Int = 0,
    val refused: String? = null,
)

/**
 * Tahap 3: SHA-256 penuh hanya untuk himpunan yang dipilih (PROBABLE_MATCH dan VERIFIED tahap 2, tanpa yang "masih baru"
 * kecuali diminta). Hasil yang cocok `(size, sha256)` di manifest ditulis sebagai bukti verifikasi SESI INI (tabel verification).
 * Paralel 2; file >= 256 MB diproses sendirian. (size, mtime) di-stat sebelum dan sesudah hash; berubah -> CHANGED_SINCE_HASH.
 */
class Stage3Verifier(
    private val dao: DeleteDao,
    private val access: ReaderManifestAccess,
    private val lock: OperationLock,
    private val throttle: ThrottleController? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val hashers = ArrayBlockingQueue<Bvp1Hasher>(2).apply { repeat(2) { add(Bvp1Hasher()) } }
    private val permits = Semaphore(2)
    private val admission = Mutex()

    suspend fun run(sessionId: String, scope: Stage3Scope, onProgress: (Stage3Progress) -> Unit = {}): Stage3Result {
        if (!lock.tryAcquire(Operation.VERIFY)) return Stage3Result(sessionId, refused = "operasi lain sedang berjalan: ${lock.current.value?.label}")
        throttle?.start()
        try {
            dao.dropOtherSessions(sessionId)
            // Dengan ids: hitung hanya id yang MASIH kandidat (id basi/terfilter tidak pernah diproses, jadi tidak boleh masuk total).
            val total = if (scope.ids == null) dao.stage3Scope(if (scope.includeRecent) 1 else 0, scope.recentCutoff, scope.folder).n else countSelected(scope)
            val verified = AtomicInteger(); val mismatch = AtomicInteger(); val changed = AtomicInteger(); val unreadable = AtomicInteger(); val done = AtomicInteger(); val bytesDone = java.util.concurrent.atomic.AtomicLong()
            var after = 0L
            while (true) {
                val batch = dao.stage3Batch(after, if (scope.includeRecent) 1 else 0, scope.recentCutoff, scope.folder, 200)
                if (batch.isEmpty()) break
                val work = if (scope.ids == null) batch else batch.filter { it.id in scope.ids }
                coroutineScope {
                    work.map { c ->
                        async(Dispatchers.IO) {
                            when (verifyOne(sessionId, c)) {
                                FileStatus.VERIFIED -> verified.incrementAndGet()
                                FileStatus.MISMATCH -> mismatch.incrementAndGet()
                                FileStatus.CHANGED_SINCE_HASH -> changed.incrementAndGet()
                                else -> unreadable.incrementAndGet()
                            }
                            onProgress(Stage3Progress(done.incrementAndGet(), total, verified.get(), mismatch.get(), changed.get(), bytesDone.addAndGet(c.size)))
                        }
                    }.awaitAll()
                }
                after = batch.last().id
            }
            return Stage3Result(sessionId, verified.get(), mismatch.get(), changed.get(), unreadable.get())
        } finally { throttle?.stop(); lock.release(Operation.VERIFY) }
    }

    private suspend fun countSelected(scope: Stage3Scope): Long {
        var n = 0L; var after = 0L
        while (true) {
            val b = dao.stage3Batch(after, if (scope.includeRecent) 1 else 0, scope.recentCutoff, scope.folder, 200)
            if (b.isEmpty()) return n
            n += b.count { it.id in scope.ids!! }
            after = b.last().id
        }
    }

    private fun stat(path: String): FileStat? = try {
        val a = Files.readAttributes(File(path).toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        FileStat(a.size(), a.lastModifiedTime().toMillis(), a.isRegularFile)
    } catch (_: IOException) { null }

    private suspend fun mark(c: Stage3Candidate, st: FileStatus, err: String?, full: ByteArray? = null) {
        dao.updateStage3(c.path, st, full, if (full != null) clock() else null, null, null, err)
    }

    private suspend fun verifyOne(sessionId: String, c: Stage3Candidate): FileStatus {
        throttle?.gate { }
        val before = stat(c.path)
        if (before == null || !before.isRegular) { mark(c, FileStatus.UNREADABLE, ReasonCode.NOT_REGULAR_FILE.name); return FileStatus.UNREADABLE }
        if (before.size == 0L) { mark(c, FileStatus.EXCLUDED, ReasonCode.ZERO_BYTE.name); return FileStatus.UNREADABLE }
        if (clock() - before.lastModified < 2 * 60_000) { mark(c, FileStatus.CHANGED_SINCE_HASH, ReasonCode.DEFERRED_RECENT.name); return FileStatus.CHANGED_SINCE_HASH }

        val big = before.size >= BIG
        admission.withLock { permits.acquire(); if (big) permits.acquire() }
        try {
            val h = withContext(NonCancellable) { hashers.take() }
            val sha: ByteArray
            try {
                sha = try {
                    FileChannel.open(File(c.path).toPath(), StandardOpenOption.READ).use { ch ->
                        if (ch.size() != before.size) null else traced("verify.full") { h.full(ch, before.size) }
                    }
                } catch (e: IOException) {
                    mark(c, FileStatus.UNREADABLE, ReasonCode.encode(ReasonCode.READ_ERROR, "${e::class.simpleName}: ${e.message}")); return FileStatus.UNREADABLE
                } ?: run { mark(c, FileStatus.CHANGED_SINCE_HASH, ReasonCode.CHANGED_WHILE_READING.name); return FileStatus.CHANGED_SINCE_HASH }
            } finally { hashers.put(h) }
            throttle?.accountBytes(before.size)

            val after = stat(c.path)
            if (after == null || after.size != before.size || after.lastModified != before.lastModified) {
                mark(c, FileStatus.CHANGED_SINCE_HASH, ReasonCode.CHANGED_WHILE_READING.name); return FileStatus.CHANGED_SINCE_HASH
            }
            val rel = access.findByFull(before.size, sha)
            return if (rel != null) {
                dao.upsertVerification(VerificationEntity(sessionId, c.path, before.size, before.lastModified, sha, access.manifestId, rel, clock()))
                dao.updateStage3(c.path, FileStatus.VERIFIED, sha, clock(), rel, access.manifestId, null)
                FileStatus.VERIFIED
            } else {
                dao.updateStage3(c.path, FileStatus.MISMATCH, sha, clock(), null, null, ReasonCode.FULL_HASH_NOT_FOUND.name)
                FileStatus.MISMATCH
            }
        } finally {
            permits.release(); if (big) permits.release()
        }
    }

    companion object { const val BIG = 256L * 1024 * 1024 }
}
