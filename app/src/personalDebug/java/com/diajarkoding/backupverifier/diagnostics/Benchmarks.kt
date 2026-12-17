package com.diajarkoding.backupverifier.diagnostics

import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Random
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

/** Satuan: 1 MB = 1.000.000 byte (bukan MiB). */
private const val MB = 1_000_000.0
private const val CHUNK = 256 * 1024

data class ShaResult(val label: String, val runsMbps: List<Double>, val provider: String) {
    val medianMbps: Double get() = runsMbps.sorted().let { it[it.size / 2] }
}

data class ReadRun(val label: String, val bytes: Long, val millis: Long) {
    val mbps: Double get() = bytes / MB / (millis / 1000.0)
}

object Sha256Bench {
    const val BUFFER_BYTES = 64 * 1024 * 1024

    fun makeBuffer(): ByteArray = ByteArray(BUFFER_BYTES).also { Random(42).nextBytes(it) }

    /** Hash seluruh buffer dalam potongan 256 KiB (mirip pipeline asli). */
    private fun hashAll(buf: ByteArray, md: MessageDigest) {
        md.reset()
        var off = 0
        while (off < buf.size) {
            val n = minOf(CHUNK, buf.size - off)
            md.update(buf, off, n)
            off += n
        }
        md.digest()
    }

    /** [threads] thread, masing-masing meng-hash seluruh buffer (read-only, dibagi) dengan MessageDigest sendiri. */
    fun run(buf: ByteArray, threads: Int, runs: Int = 5): ShaResult {
        val provider = MessageDigest.getInstance("SHA-256").provider.name
        val pool = Executors.newFixedThreadPool(threads)
        try {
            fun once(): Double {
                val start = CountDownLatch(1)
                val done = CountDownLatch(threads)
                repeat(threads) {
                    pool.execute {
                        val md = MessageDigest.getInstance("SHA-256")
                        start.await()
                        hashAll(buf, md)
                        done.countDown()
                    }
                }
                val t0 = System.nanoTime()
                start.countDown()
                done.await()
                val sec = (System.nanoTime() - t0) / 1e9
                return threads * buf.size / MB / sec
            }
            once() // pemanasan, tidak dihitung
            val results = List(runs) { once() }
            return ShaResult("$threads thread", results, provider)
        } finally {
            pool.shutdown()
        }
    }
}

object SeqReadBench {
    /** File uji: bench_1gb.bin bila ada, kalau tidak file terbesar >= 256 MiB di folder. */
    fun pickFile(dir: File): File? {
        val files = dir.listFiles()?.filter { it.isFile } ?: return null
        return files.firstOrNull { it.name == "bench_1gb.bin" }
            ?: files.filter { it.length() >= 256L * 1024 * 1024 }.maxByOrNull { it.length() }
    }

    /**
     * Baca berurutan sampai EOF, dua kali. API publik Android tidak punya posix_fadvise, jadi cache
     * tidak bisa dibuang dari app: untuk angka dingin, reboot HP sebelum jalan 1. Jalan 2 jauh lebih
     * cepat dari jalan 1 = cache RAM menggelembungkan angka.
     */
    fun run(file: File): List<ReadRun> {
        val buf = ByteBuffer.allocateDirect(CHUNK)
        fun once(label: String): ReadRun {
            FileInputStream(file).use { fis ->
                val ch = fis.channel
                var total = 0L
                val t0 = System.nanoTime()
                while (true) {
                    buf.clear()
                    val n = ch.read(buf)
                    if (n < 0) break
                    total += n
                }
                return ReadRun(label, total, (System.nanoTime() - t0) / 1_000_000)
            }
        }
        return listOf(once("jalan 1"), once("jalan 2 (kemungkinan hangat)"))
    }
}
