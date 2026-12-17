package com.diajarkoding.backupverifier.tests

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.diajarkoding.backupverifier.core.data.db.AppDb
import com.diajarkoding.backupverifier.core.data.manifest.ManifestReader
import com.diajarkoding.backupverifier.core.data.manifest.ManifestValidator
import com.diajarkoding.backupverifier.core.work.ScanEngine
import com.diajarkoding.backupverifier.core.work.ScanStatusHolder
import com.diajarkoding.backupverifier.core.work.ThrottleController
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresi race di klaim direktori: dua worker tidak boleh memproses direktori yang sama dua kali
 * (dulu: B membaca D PENDING, A menandai D DONE dan melepas inFlight, B lalu berhasil mengklaim D lagi).
 * Banyak direktori kecil + banyak putaran memperbesar peluang; asersinya deterministik (jumlah klaim per direktori).
 */
class ScanRaceTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext

    @Test fun setiap_direktori_diproses_tepat_sekali() {
        val root = File(ctx.getExternalFilesDir(null), "race").also { it.deleteRecursively(); it.mkdirs() }
        val dirs = 600
        for (i in 0 until dirs) File(root, "d${i / 20}/s$i").also { it.mkdirs() }.let { d -> File(d, "f.bin").writeBytes(ByteArray(10) { (i + it).toByte() }) }
        val mf = File(ctx.cacheDir, "scenario.bvm")
        inst.context.assets.open("scenario.bvm").use { i -> mf.outputStream().use { i.copyTo(it) } }
        val reader = ManifestReader(mf, ManifestValidator.validate(mf).partialSpec)
        val totalDirs = 1 + dirs / 20 + dirs
        try {
            repeat(8) { round ->
                val db = Room.inMemoryDatabaseBuilder(ctx, AppDb::class.java).build()
                try {
                    val calls = ConcurrentHashMap<String, AtomicInteger>()
                    val status = ScanStatusHolder()
                    val eng = ScanEngine(db.scanDao(), reader, 1L, root, ThrottleController(ctx), status, commitChunk = 3)
                    eng.beforeDir = { calls.computeIfAbsent(it) { AtomicInteger() }.incrementAndGet() }
                    runBlocking {
                        assertTrue(eng.run())
                        val twice = calls.filter { it.value.get() != 1 }.keys
                        assertEquals("putaran $round: direktori diproses != 1 kali: ${twice.take(5)}", emptySet<String>(), twice)
                        assertEquals(totalDirs, calls.size)
                        val rows = db.scanDao().allFiles().size
                        assertEquals(dirs, rows)
                        assertEquals("filesSeen harus sama dengan jumlah baris", rows.toLong(), db.scanDao().latestSession()!!.filesSeen)
                    }
                } finally { db.close() }
            }
        } finally { reader.close(); root.deleteRecursively() }
    }
}
