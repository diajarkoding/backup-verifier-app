package com.diajarkoding.backupverifier.core.hashing

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Implementasi referensi independen (array penuh di memori), langsung dari spesifikasi 4.4. */
internal object RefImpl {
    fun partial(data: ByteArray): ByteArray {
        val size = data.size.toLong()
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.update("BVP1".toByteArray()); md.update(java.nio.ByteBuffer.allocate(8).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(size).array())
        if (size <= 3L * 16384) md.update(data) else {
            val mid = ((size / 2 / 4096) * 4096).toInt()
            md.update(data, 0, 16384); md.update(data, mid, 16384); md.update(data, (size - 16384).toInt(), 16384)
        }
        return md.digest().copyOf(16)
    }
    fun full(data: ByteArray): ByteArray = java.security.MessageDigest.getInstance("SHA-256").digest(data)
    fun pattern(n: Int) = ByteArray(n) { (it % 251).toByte() }
}

class Bvp1VectorTest {
    @get:Rule val tmp = TemporaryFolder()

    private val vectors = listOf(
        Triple(1, "f4322d7049fc3506c0a85d098e268986", "6e340b9cffb37a989ca544e6bb780a2c78901d3fb33738768511a30617afa01d"),
        Triple(16383, "5645ebd335113639933d816a5186f645", "e08c7d58e58b9318263144a618d6f2b6f6825974decd9e6f9371567354b6f566"),
        Triple(16384, "3c1f3765830eac68831aa4027bbff718", "4348e3b98e8a327b34ced39c1da9e67cdb4cd5e48e4d7960607a3ae403d35f0c"),
        Triple(49152, "42052185a3895160b39749b45ec88585", "664d1e34fe80e8713fefa2b9c30df7d7877bbffd850411ffda14f54bd1ce847c"),
        Triple(49153, "912429e49a32e7b06d97d8fec9e12643", "20c61a40632e315a836a16167d41e646abdd4b2392625515df571dcd43284c02"),
        Triple(5000000, "eb68480351dc41d0cc740a277748265b", "d9b380b7e7b4216832cfebb75dbef64d95d592bcad101548204a03d9e0ddce70"),
    )

    @Test fun `vektor wajib prompt 4_4`() {
        val h = Bvp1Hasher()
        for ((size, pf, sha) in vectors) {
            val f = tmp.newFile("v$size"); f.writeBytes(RefImpl.pattern(size))
            val p = h.partial(f)
            assertEquals("PF $size", pf, p.partial.toHex())
            assertEquals("SHA $size", sha, (p.full ?: h.full(f)).toHex())
            assertEquals("SHA streaming $size", sha, h.full(f).toHex())
            assertEquals("file kecil: full terisi hanya jika <= 3C", size <= 49152, p.full != null)
        }
    }

    @Test fun `batas 3C-1, 3C, 3C+1 dan sekitar C cocok dengan implementasi referensi`() {
        val h = Bvp1Hasher()
        for (size in listOf(1, 2, 16383, 16384, 16385, 49151, 49152, 49153, 49154, 8192 * 7 + 1, 65536, 100_001)) {
            val data = RefImpl.pattern(size).also { for (i in it.indices step 97) it[i] = (it[i] + i / 7).toByte() }
            val f = tmp.newFile("b$size"); f.writeBytes(data)
            assertEquals("PF $size", RefImpl.partial(data).toHex(), h.partial(f).partial.toHex())
            assertEquals("SHA $size", RefImpl.full(data).toHex(), h.full(f).toHex())
        }
    }

    @Test fun `offset mid kelipatan 4096 dan semua potongan berada di dalam file`() {
        for (size in listOf(49153L, 49154L, 70000L, 5_000_000L, (1L shl 31) + 123)) {
            val (h, m, t) = Bvp1.offsets(size).toList()
            assertEquals(0L, h); assertEquals(0L, m % 4096); assertEquals(size - 16384, t)
            // Catatan: untuk size sedikit di atas 3C potongan mid dan tail boleh tumpang tindih (sesuai spesifikasi, tetap deterministik).
            assert(m >= 0 && m + 16384 <= size && t >= 0) { "potongan keluar file di size=$size: mid=$m tail=$t" }
        }
    }

    @Test fun `file sparse di atas 2 pangkat 31 memakai offset Long`() {
        val size = (1L shl 31) + 3 * 4096 + 17
        val f = tmp.newFile("sparse")
        java.io.RandomAccessFile(f, "rw").use { raf ->
            raf.setLength(size)
            for ((i, off) in Bvp1.offsets(size).withIndex()) {
                raf.seek(off); raf.write(byteArrayOf((i + 1).toByte(), 9, 8, 7))
            }
            assertEquals(size, raf.length())
        }
        // Referensi independen: baca potongan lewat RandomAccessFile, hash penuh lewat FileInputStream.
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.update("BVP1".toByteArray()); md.update(Bvp1.le64(size))
        java.io.RandomAccessFile(f, "r").use { raf ->
            for (off in Bvp1.offsets(size)) { val b = ByteArray(16384); raf.seek(off); raf.readFully(b); md.update(b) }
        }
        val h = Bvp1Hasher()
        assertEquals(md.digest().copyOf(16).toHex(), h.partial(f).partial.toHex())
        val ref = java.security.MessageDigest.getInstance("SHA-256")
        java.io.FileInputStream(f).use { ins -> val b = ByteArray(1 shl 20); while (true) { val n = ins.read(b); if (n < 0) break; ref.update(b, 0, n) } }
        assertEquals(ref.digest().toHex(), h.full(f).toHex())
        Files.deleteIfExists(f.toPath())
    }

    @Test(expected = java.io.IOException::class)
    fun `file terpotong setelah ukuran dicatat jadi IOException bukan hash palsu`() {
        val f = tmp.newFile("short"); f.writeBytes(ByteArray(1000))
        java.nio.channels.FileChannel.open(f.toPath()).use { Bvp1Hasher().partial(it, 100_000) }
    }
}
