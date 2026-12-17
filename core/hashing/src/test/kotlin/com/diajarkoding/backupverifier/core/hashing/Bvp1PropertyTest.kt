package com.diajarkoding.backupverifier.core.hashing

import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Bvp1PropertyTest {
    @get:Rule val tmp = TemporaryFolder()
    private val iterations = (System.getProperty("bv.iterations") ?: "10000").toInt()
    private val hasher = Bvp1Hasher()

    private fun write(name: String, data: ByteArray): File = File(tmp.root, name).also { it.writeBytes(data) }
    private fun fullOf(f: File, p: PartialResult) = p.full ?: hasher.full(f)

    @Test fun `ubah 1 byte di posisi acak tidak pernah menghasilkan SHA-256 penuh yang sama`() = runBlocking<Unit> {
        val ctx = checkAll(iterations, Arb.int(1..120_000), Arb.long()) { size, seed ->
            val rnd = Random(seed)
            val data = rnd.nextBytes(size)
            val a = write("a", data)
            val pos = rnd.nextInt(size)
            val mutated = data.copyOf().also { it[pos] = (it[pos] + 1 + rnd.nextInt(255)).toByte() }
            val b = write("b", mutated)
            val fa = fullOf(a, hasher.partial(a)); val fb = fullOf(b, hasher.partial(b))
            assertFalse("size=$size pos=$pos", fa.contentEquals(fb))
        }
        assertEquals(iterations, ctx.attempts())
    }

    @Test fun `salin atau rename selalu menghasilkan PF dan hash yang sama`() = runBlocking<Unit> {
        val ctx = checkAll(iterations, Arb.int(1..120_000), Arb.long()) { size, seed ->
            val data = Random(seed).nextBytes(size)
            val a = write("orig.bin", data)
            val moved = File(tmp.newFolder(), "nama_baru.dat")
            a.copyTo(moved)
            val renamed = File(tmp.root, "renamed.jpg").also { a.renameTo(it) }
            val p1 = hasher.partial(moved); val p2 = hasher.partial(renamed)
            assertArrayEquals(p1.partial, p2.partial)
            assertArrayEquals(fullOf(moved, p1), fullOf(renamed, p2))
            assertArrayEquals(RefImpl.partial(data), p1.partial)
            renamed.delete(); moved.delete()
        }
        assertEquals(iterations, ctx.attempts())
    }
}
