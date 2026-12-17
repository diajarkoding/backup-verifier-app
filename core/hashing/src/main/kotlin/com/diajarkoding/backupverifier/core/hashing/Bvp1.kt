package com.diajarkoding.backupverifier.core.hashing

import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.security.MessageDigest

/** Spesifikasi sidik jari BVP1 (PRD B8.3; harus identik dengan tools/bv_ref.py). */
object Bvp1 {
    const val C: Int = 16384
    const val SMALL_LIMIT: Long = 3L * C
    const val PARTIAL_BYTES: Int = 16
    const val BUFFER_BYTES: Int = 256 * 1024
    private val PREFIX = "BVP1".toByteArray(Charsets.US_ASCII)

    /** Offset baca tahap 2 untuk file > 3C: head, mid (kelipatan 4096), tail. Semua Long. */
    fun offsets(size: Long): LongArray = longArrayOf(0L, (size / 2 / 4096) * 4096, size - C)

    internal fun le64(v: Long): ByteArray = ByteArray(8) { ((v ushr (8 * it)) and 0xFF).toByte() }
    internal fun prefix(size: Long): Pair<ByteArray, ByteArray> = PREFIX to le64(size)
}

/**
 * Hasil tahap 2. [full] hanya terisi untuk file <= 3C (dihitung dari bacaan yang sama);
 * untuk file lebih besar null dan SHA-256 penuh dihitung terpisah lewat [Bvp1Hasher.full].
 */
class PartialResult(val partial: ByteArray, val full: ByteArray?)

/**
 * Satu instance per worker (tidak thread-safe): buffer direct 256 KiB dan MessageDigest dipakai ulang.
 */
class Bvp1Hasher {
    private val buf: ByteBuffer = ByteBuffer.allocateDirect(Bvp1.BUFFER_BYTES)
    private val sha = MessageDigest.getInstance("SHA-256")
    private val pf = MessageDigest.getInstance("SHA-256")

    /** Tahap 2. [size] harus ukuran file saat ini; file lebih pendek dari [size] -> IOException. */
    fun partial(ch: FileChannel, size: Long): PartialResult {
        require(size > 0) { "size harus > 0" }
        val (tag, le) = Bvp1.prefix(size)
        pf.reset(); pf.update(tag); pf.update(le)
        if (size <= Bvp1.SMALL_LIMIT) {
            sha.reset()
            readFully(ch, 0L, size.toInt()) { chunk ->
                pf.update(chunk.duplicate()); sha.update(chunk)
            }
            return PartialResult(pf.digest().copyOf(Bvp1.PARTIAL_BYTES), sha.digest())
        }
        for (off in Bvp1.offsets(size)) {
            readFully(ch, off, Bvp1.C) { pf.update(it) }
        }
        return PartialResult(pf.digest().copyOf(Bvp1.PARTIAL_BYTES), null)
    }

    /** Tahap 3: SHA-256 penuh, streaming. */
    fun full(ch: FileChannel, size: Long): ByteArray {
        sha.reset()
        var pos = 0L
        while (pos < size) {
            val n = minOf(buf.capacity().toLong(), size - pos).toInt()
            readFully(ch, pos, n) { sha.update(it) }
            pos += n
        }
        return sha.digest()
    }

    fun partial(file: File): PartialResult = open(file) { ch, size -> partial(ch, size) }
    fun full(file: File): ByteArray = open(file) { ch, size -> full(ch, size) }

    private inline fun <T> open(file: File, block: (FileChannel, Long) -> T): T =
        FileChannel.open(file.toPath(), StandardOpenOption.READ).use { block(it, it.size()) }

    /** Baca tepat [len] byte mulai [position] (posisional), serahkan ke [sink] per potongan. */
    private inline fun readFully(ch: FileChannel, position: Long, len: Int, sink: (ByteBuffer) -> Unit) {
        var done = 0
        while (done < len) {
            buf.clear()
            buf.limit(minOf(buf.capacity(), len - done))
            val n = ch.read(buf, position + done)
            if (n < 0) throw IOException("file lebih pendek dari ukuran yang dicatat (posisi ${position + done})")
            buf.flip()
            sink(buf)
            done += n
        }
    }
}

fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
