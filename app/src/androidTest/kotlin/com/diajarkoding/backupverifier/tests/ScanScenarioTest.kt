package com.diajarkoding.backupverifier.tests

import android.os.Environment
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.diajarkoding.backupverifier.core.data.db.AppDb
import com.diajarkoding.backupverifier.core.data.manifest.ManifestReader
import com.diajarkoding.backupverifier.core.data.manifest.ManifestValidator
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.work.ScanEngine
import com.diajarkoding.backupverifier.core.work.ScanStatusHolder
import com.diajarkoding.backupverifier.core.work.ThrottleController
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Skenario F3. Dataset sisi HP dibuat di folder milik app (getExternalFilesDir) dari assets/dataset.json; manifest sisi laptop
 * (assets/scenario.bvm) dibuat oleh tools/bv_ref.py. Engine hanya membaca; tidak menyentuh storage lain.
 */
private class SimulatedKill : RuntimeException("simulasi proses dimatikan")

class ScanScenarioTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private val root = File(ctx.getExternalFilesDir(null), "ds") // folder milik app: tidak butuh izin storage
    private lateinit var db: AppDb
    private lateinit var reader: ManifestReader
    private lateinit var expected: Map<String, String>

    @Before fun setUp() {
        DatasetFactory.build(inst.context.assets.open("dataset.json").bufferedReader().readText(), root)
        val mf = File(ctx.cacheDir, "scenario.bvm")
        inst.context.assets.open("scenario.bvm").use { i -> mf.outputStream().use { i.copyTo(it) } }
        val meta = ManifestValidator.validate(mf)
        reader = ManifestReader(mf, meta.partialSpec)
        val js = JSONObject(inst.context.assets.open("expected.json").bufferedReader().readText())
        expected = js.keys().asSequence().associateWith { js.getString(it) }
        db = Room.inMemoryDatabaseBuilder(ctx, AppDb::class.java).build()
        // mtime lama untuk semua file kecuali recent.bin (adb push tidak menjamin mtime)
        root.walkTopDown().filter { it.isFile }.forEach { it.setLastModified(if (it.name == "recent.bin") System.currentTimeMillis() else 1_600_000_000_000L) }
    }

    @After fun tearDown() { reader.close(); db.close() }

    private fun engine(beforeDir: (suspend (String) -> Unit)? = null) =
        ScanEngine(db.scanDao(), reader, 1L, root, ThrottleController(ctx), ScanStatusHolder(), commitChunk = 3).also { it.beforeDir = beforeDir }

    private suspend fun assertMatchesExpected() {
        val rows = db.scanDao().allFiles().associateBy { it.relPath }
        val problems = mutableListOf<String>()
        for ((rel, st) in expected) {
            val r = rows[rel]
            if (st == "ABSENT") { if (r != null) problems += "$rel seharusnya tidak dipindai tapi ada (${r.status})" }
            else if (r == null) problems += "$rel tidak ada di hasil (harus $st)"
            else if (r.status.name != st) problems += "$rel: ${r.status} (harus $st) ${r.error ?: ""}"
        }
        val extra = rows.keys - expected.keys
        if (extra.isNotEmpty()) problems += "baris tak terduga: $extra"
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
        // invarian keselamatan: VERIFIED hanya untuk file <= 48 KiB; PF/hash tersimpan wajar
        assertEquals(0, db.scanDao().countVerifiedAboveSmallLimit())
        rows.values.filter { it.status == FileStatus.VERIFIED }.forEach { assertTrue(it.size <= 49152 && it.fullHash?.size == 32 && it.matchedRelPath != null) }
        rows.values.filter { it.status == FileStatus.PROBABLE_MATCH }.forEach { assertTrue(it.size > 49152 && it.partialHash?.size == 16 && it.fullHash == null) }
        // Alasan terstruktur: setiap NOT_IN_MANIFEST punya kode, dan kodenya membedakan "ukuran tidak ada" dari "ukuran ada, isi beda".
        val codes = mapOf("not_in_backup.bin" to "NO_SIZE", "truncated.bin" to "NO_SIZE", "edit_head.bin" to "SAME_SIZE_DIFF_PARTIAL", "small_edited.bin" to "SAME_SIZE_DIFF_HASH")
        for ((rel, code) in codes) rows.entries.first { it.key.endsWith(rel) }.value.let { assertEquals("alasan $rel", code, it.error) }
        rows.values.filter { it.status == FileStatus.NOT_IN_MANIFEST }.forEach { assertTrue("NOT_IN_MANIFEST tanpa kode: ${it.path}", com.diajarkoding.backupverifier.core.model.ReasonCode.parse(it.error) != null) }
    }

    @Test fun skenario_lengkap() = runBlocking {
        assertTrue(engine().run())
        assertMatchesExpected()
    }

    @Test fun checkpoint_lanjut_tanpa_mengulang_direktori_selesai() = runBlocking {
        try {
            // root selesai (DONE) lebih dulu, lalu "proses dimatikan" begitu subdirektori pertama akan diproses
            engine { dir ->
                if (dir != root.path) {
                    val gen = db.scanDao().latestSession()!!.scanGen
                    while (root.path !in db.scanDao().doneDirs(gen)) kotlinx.coroutines.delay(10)
                    throw SimulatedKill()
                }
            }.run()
            org.junit.Assert.fail("scan seharusnya terhenti")
        } catch (_: SimulatedKill) { }
        val session = db.scanDao().latestSession()!!
        assertEquals("PAUSED", session.state.name)
        val done = db.scanDao().doneDirs(session.scanGen).toSet()
        assertTrue("harus ada direktori selesai sebelum dimatikan", done.isNotEmpty())
        assertTrue("dan masih ada yang tersisa", db.scanDao().countPending(session.scanGen) > 0)

        val reprocessed = mutableListOf<String>()
        assertTrue(engine { reprocessed += it }.run())
        assertEquals("direktori DONE tidak boleh diproses ulang", emptySet<String>(), reprocessed.toSet() intersect done)
        assertFalse(db.scanDao().latestSession()!!.state.name != "FINISHED")
        assertMatchesExpected()
    }

    @Test fun scan_ulang_inkremental_hasil_sama() = runBlocking {
        assertTrue(engine().run()); assertMatchesExpected()
        assertTrue(engine().run()); assertMatchesExpected()
    }
}
