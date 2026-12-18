package com.diajarkoding.backupverifier.core.work

import com.diajarkoding.backupverifier.core.data.db.DirStateEntity
import com.diajarkoding.backupverifier.core.data.db.ExistingFile
import com.diajarkoding.backupverifier.core.data.db.LocalFileEntity
import com.diajarkoding.backupverifier.core.data.db.ScanDao
import com.diajarkoding.backupverifier.core.data.db.ScanSessionEntity
import com.diajarkoding.backupverifier.core.data.manifest.ManifestReader
import com.diajarkoding.backupverifier.core.hashing.Bvp1
import com.diajarkoding.backupverifier.core.hashing.Bvp1Hasher
import com.diajarkoding.backupverifier.core.model.DirState
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.model.ReasonCode
import com.diajarkoding.backupverifier.core.model.ScanSessionState
import com.diajarkoding.backupverifier.core.storage.DirEntry
import com.diajarkoding.backupverifier.core.storage.DirectoryEnumerator
import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Pemindai tahap 1 + 2 (prompt 4.6/4.7): enumerasi per direktori dengan checkpoint (dir_state), tahap 1 (ukuran),
 * tahap 2 (sidik jari BVP1), `scanGen`. Tidak pernah menghapus atau mengubah file apa pun di storage.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScanEngine(
    private val dao: ScanDao,
    private val manifest: ManifestReader,
    private val manifestId: Long,
    private val root: File,
    private val throttle: ThrottleController,
    private val status: ScanStatusHolder,
    private val now: () -> Long = System::currentTimeMillis,
    private val enumDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(2),
    private val hashDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(4),
    private val commitChunk: Int = 500,
    private val recentMs: Long = 2 * 60_000L,
    extraExcluded: Set<String> = emptySet(),
) {
    private val enumerator = DirectoryEnumerator(root, extraExcluded)
    private val hashers = ArrayBlockingQueue<Bvp1Hasher>(4).apply { repeat(4) { add(Bvp1Hasher()) } }
    private val filesSeen = AtomicLong()
    private val bytesRead = AtomicLong()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val claimLock = Mutex()
    /** Hook uji: dipanggil sebelum tiap direktori diproses (mis. untuk menghentikan proses di tengah). */
    var beforeDir: (suspend (String) -> Unit)? = null

    /** @return true bila scan selesai; false bila dijeda/dibatalkan (state PAUSED tersimpan). */
    suspend fun run(): Boolean {
        val existingSession = dao.latestSession()?.takeIf { it.manifestId == manifestId && (it.state == ScanSessionState.RUNNING || it.state == ScanSessionState.PAUSED) }
        val session: ScanSessionEntity = existingSession ?: run {
            val gen = dao.maxGen() + 1
            val s = ScanSessionEntity(scanGen = gen, manifestId = manifestId, startedAt = now(), finishedAt = null, state = ScanSessionState.RUNNING, filesSeen = 0, bytesRead = 0)
            val id = dao.insertSession(s)
            dao.insertDirs(listOf(DirStateEntity(gen, root.path, DirState.PENDING)))
            s.copy(id = id)
        }
        filesSeen.set(session.filesSeen); bytesRead.set(session.bytesRead)
        dao.updateSession(session.id, ScanSessionState.RUNNING, filesSeen.get(), bytesRead.get())
        throttle.start()
        status.update { it.copy(running = true, error = null, filesSeen = filesSeen.get(), bytesRead = bytesRead.get()) }
        var finished = false
        try {
            coroutineScope {
                val reporter = launch { report(session.id) }
                try {
                    val workers = List(2) { launch { workerLoop(session.scanGen) } }
                    workers.forEach { it.join() }
                } finally { reporter.cancel() }
            }
            finished = true
            dao.finish(session, now(), filesSeen.get(), bytesRead.get())
            return true
        } finally {
            withContext(NonCancellable) {
                if (!finished) dao.updateSession(session.id, ScanSessionState.PAUSED, filesSeen.get(), bytesRead.get())
                status.update { it.copy(running = false, filesSeen = filesSeen.get(), bytesRead = bytesRead.get(), pauseReason = null, currentDir = null) }
                throttle.stop()
            }
        }
    }

    private suspend fun report(sessionId: Long) {
        var lastBytes = bytesRead.get(); var lastFiles = filesSeen.get(); var lastT = System.nanoTime(); var ticks = 0
        var fps = 0.0
        while (true) {
            delay(250)
            val b = bytesRead.get(); val f = filesSeen.get(); val t = System.nanoTime()
            val dt = (t - lastT) / 1e9
            val mbps = (b - lastBytes) / 1e6 / dt
            // Rata-rata bergerak eksponensial: file dihitung per potongan, jadi laju mentah bergerigi.
            fps = if (ticks == 0) (f - lastFiles) / dt else 0.6 * fps + 0.4 * ((f - lastFiles) / dt)
            lastBytes = b; lastFiles = f; lastT = t
            status.update { it.copy(filesSeen = f, bytesRead = b, mbps = mbps, filesPerSec = fps, thermal = throttle.thermalLevel) }
            // simpan progres tiap ~2 dtk agar tetap benar setelah proses mati
            if (++ticks % 8 == 0) dao.updateSession(sessionId, ScanSessionState.RUNNING, filesSeen.get(), b)
        }
    }

    private suspend fun workerLoop(gen: Int) {
        while (true) {
            currentCoroutineContext().ensureActive()
            val dir = claim(gen)
            if (dir == null) {
                if (inFlight.isEmpty() && dao.countPending(gen) == 0) return
                delay(25); continue
            }
            try {
                beforeDir?.invoke(dir)
                processDir(gen, dir)
            } finally { inFlight.remove(dir) }
        }
    }

    /**
     * Klaim satu direktori PENDING. Daftar PENDING dibaca sebelum `inFlight.add`, padahal worker lain bisa menandai direktori
     * itu DONE dan melepas `inFlight` di antara keduanya (commit DONE selalu mendahului `inFlight.remove`). Karena itu setelah
     * `add` berhasil, status dibaca ulang: bila sudah bukan PENDING, klaim dilepas dan dilewati.
     */
    private suspend fun claim(gen: Int): String? = claimLock.withLock {
        for (d in dao.pendingDirs(gen, 32)) {
            if (!inFlight.add(d)) continue
            if (dao.isPending(gen, d) > 0) return@withLock d
            inFlight.remove(d)
        }
        null
    }

    private suspend fun processDir(gen: Int, dirPath: String) {
        status.update { it.copy(currentDir = dirPath) }
        val listing = withContext(enumDispatcher) { traced("scan.enumerate") { enumerator.list(File(dirPath)) } }
        val subdirs = listing.entries.filter { it.isDir && !enumerator.skipDir(it) }.map { DirStateEntity(gen, it.path, DirState.PENDING) }
        val files = listing.entries.filter { !it.isDir }
        val dirRows = ArrayList<LocalFileEntity>()
        listing.error?.let { dirRows += unreadable(gen, dirPath, it) }

        if (files.isEmpty()) {
            dao.commit(gen, dirRows, subdirs, doneDir = dirPath); return
        }
        val chunks = files.chunked(commitChunk)
        chunks.forEachIndexed { i, chunk ->
            val existing = dao.existing(chunk.map { it.path }).associateBy { it.path }
            val rows = coroutineScope {
                chunk.map { e -> async(hashDispatcher) { throttle.gate { r -> status.update { s -> s.copy(pauseReason = r) } }; evaluate(gen, e, existing[e.path]) } }.awaitAll()
            }
            val last = i == chunks.lastIndex
            dao.commit(gen, if (i == 0) dirRows + rows else rows, if (i == 0) subdirs else emptyList(), doneDir = if (last) dirPath else null)
            filesSeen.addAndGet(chunk.size.toLong())
        }
    }

    private fun relPath(path: String) = path.removePrefix(root.path).trimStart('/')

    private fun unreadable(gen: Int, path: String, msg: String) = LocalFileEntity(
        path = path, relPath = relPath(path), parentDir = relPath(path), size = 0, lastModified = 0, partialHash = null, fullHash = null, fullHashedAt = null,
        status = FileStatus.UNREADABLE, matchedManifestId = null, matchedRelPath = null, scanGen = gen, error = ReasonCode.encode(ReasonCode.DIR_UNREADABLE, msg),
    )

    private fun row(gen: Int, e: DirEntry, st: FileStatus, partial: ByteArray? = null, full: ByteArray? = null, fullAt: Long? = null, matched: String? = null, err: String? = null) =
        LocalFileEntity(
            path = e.path, relPath = relPath(e.path), parentDir = relPath(e.path).substringBeforeLast('/', ""), size = e.size, lastModified = e.lastModified, partialHash = partial, fullHash = full, fullHashedAt = fullAt,
            status = st, matchedManifestId = if (matched != null) manifestId else null, matchedRelPath = matched, scanGen = gen, error = err,
        )

    private fun stat(path: String): Pair<Long, Long>? = try {
        val a = Files.readAttributes(File(path).toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        a.size() to a.lastModifiedTime().toMillis()
    } catch (_: IOException) { null }

    private suspend fun evaluate(gen: Int, e: DirEntry, old: ExistingFile?): LocalFileEntity {
        if (e.size == 0L) return row(gen, e, FileStatus.EXCLUDED, err = ReasonCode.ZERO_BYTE.name)
        if (now() - e.lastModified < recentMs) return row(gen, e, FileStatus.CHANGED_SINCE_HASH, err = ReasonCode.DEFERRED_RECENT.name)
        if (old != null && old.size == e.size && old.lastModified == e.lastModified &&
            old.status in setOf(FileStatus.NOT_IN_MANIFEST, FileStatus.PROBABLE_MATCH, FileStatus.VERIFIED, FileStatus.SIZE_MATCH)
        ) {
            return row(gen, e, old.status, old.partialHash, old.fullHash, old.fullHashedAt, old.matchedRelPath, old.error) // pemindaian ulang inkremental
        }
        // Tahap 1
        if (!manifest.hasSize(e.size)) return row(gen, e, FileStatus.NOT_IN_MANIFEST, err = ReasonCode.NO_SIZE.name)
        if (!manifest.supportsBvp1) return row(gen, e, FileStatus.SIZE_MATCH, err = ReasonCode.SPEC_UNKNOWN.name)
        // Tahap 2
        return throttle.guarded {
            val h = withContext(NonCancellable) { hashers.take() }
            try {
                try {
                    FileChannel.open(File(e.path).toPath(), StandardOpenOption.READ).use { ch ->
                        val p = traced("scan.partial") { h.partial(ch, e.size) }
                        val big = e.size > Bvp1.SMALL_LIMIT
                        val readBytes = if (big) 3L * Bvp1.C else e.size
                        bytesRead.addAndGet(readBytes)
                        // File berubah selama dibaca? (ukuran/mtime berubah, atau saluran lebih besar dari catatan untuk file kecil)
                        val after = stat(e.path)
                        if (after == null || after.first != e.size || after.second != e.lastModified || (!big && ch.size() != e.size)) {
                            return@use row(gen, e, FileStatus.CHANGED_SINCE_HASH, err = ReasonCode.CHANGED_WHILE_READING.name)
                        }
                        if (!big) {
                            val full = p.full!!
                            val rel = manifest.findByFull(e.size, full)
                            check(rel == null || e.size <= Bvp1.SMALL_LIMIT) // invarian: VERIFIED hanya untuk <= 48 KiB di tahap ini
                            if (rel != null) row(gen, e, FileStatus.VERIFIED, p.partial, full, now(), rel) else row(gen, e, FileStatus.NOT_IN_MANIFEST, p.partial, full, now(), err = ReasonCode.SAME_SIZE_DIFF_HASH.name)
                        } else {
                            val rel = manifest.findByPartial(e.size, p.partial)
                            if (rel != null) row(gen, e, FileStatus.PROBABLE_MATCH, p.partial, matched = rel) else row(gen, e, FileStatus.NOT_IN_MANIFEST, p.partial, err = ReasonCode.SAME_SIZE_DIFF_PARTIAL.name)
                        }
                    }
                } catch (ex: IOException) {
                    row(gen, e, FileStatus.UNREADABLE, err = ReasonCode.encode(ReasonCode.READ_ERROR, "${ex::class.simpleName}: ${ex.message}"))
                } catch (ex: SecurityException) {
                    row(gen, e, FileStatus.UNREADABLE, err = ReasonCode.encode(ReasonCode.READ_ERROR, "SecurityException: ${ex.message}"))
                }
            } finally { hashers.put(h) }
        }.also { throttle.accountBytes(minOf(e.size, 3L * Bvp1.C)) }
    }
}
