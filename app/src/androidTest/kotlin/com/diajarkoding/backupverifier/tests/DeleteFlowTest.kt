package com.diajarkoding.backupverifier.tests

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.diajarkoding.backupverifier.core.data.db.AppDb
import com.diajarkoding.backupverifier.core.data.db.DeletionLogEntity
import com.diajarkoding.backupverifier.core.data.db.LocalFileEntity
import com.diajarkoding.backupverifier.core.data.db.VerificationEntity
import com.diajarkoding.backupverifier.core.data.delete.DeleteExecutor
import com.diajarkoding.backupverifier.core.data.delete.ManifestAccess
import com.diajarkoding.backupverifier.core.data.delete.Operation
import com.diajarkoding.backupverifier.core.data.delete.OperationLock
import com.diajarkoding.backupverifier.core.data.delete.PermanentConfirmation
import com.diajarkoding.backupverifier.core.data.delete.Reconciler
import com.diajarkoding.backupverifier.core.data.delete.ReaderManifestAccess
import com.diajarkoding.backupverifier.core.data.delete.StoragePaths
import com.diajarkoding.backupverifier.core.data.delete.Step
import com.diajarkoding.backupverifier.core.data.delete.TrashRepository
import com.diajarkoding.backupverifier.core.data.manifest.ManifestReader
import com.diajarkoding.backupverifier.core.model.DeleteMethod
import com.diajarkoding.backupverifier.core.model.DeleteOutcome
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.work.Stage3Scope
import com.diajarkoding.backupverifier.core.work.Stage3Verifier
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Random
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class SimKill : RuntimeException("simulasi proses mati")

/**
 * F5: aturan 4.9, sampah, pemulihan, rekonsiliasi. SEMUA data dan folder sampah ada di folder milik app (getExternalFilesDir);
 * tidak ada yang menyentuh storage bersama.
 */
class DeleteFlowTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private val now = System.currentTimeMillis()
    private val old = now - 10L * 86_400_000L
    private lateinit var root: File
    private lateinit var paths: StoragePaths
    private lateinit var db: AppDb
    private lateinit var lock: OperationLock
    private val notified = mutableListOf<String>()
    private val opened = mutableListOf<AutoCloseable>()
    private val contents = mutableMapOf<String, ByteArray>()

    @Before fun setUp() {
        root = File(ctx.getExternalFilesDir(null), "f5-" + UUID.randomUUID().toString().take(8)).also { it.mkdirs() }
        paths = StoragePaths(root)
        db = Room.inMemoryDatabaseBuilder(ctx, AppDb::class.java).build()
        lock = OperationLock()
    }

    @After fun tearDown() { opened.forEach { runCatching { it.close() } }; db.close(); root.deleteRecursively() }

    // ---------- alat bantu
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b)
    private fun shaFile(f: File): ByteArray {
        val md = MessageDigest.getInstance("SHA-256"); f.inputStream().use { i -> val buf = ByteArray(1 shl 16); while (true) { val n = i.read(buf); if (n < 0) break; md.update(buf, 0, n) } }; return md.digest()
    }
    private fun makeFile(rel: String, size: Int, seed: Int = rel.hashCode(), mtime: Long = old): File {
        val f = File(root, rel).also { it.parentFile!!.mkdirs() }
        val b = ByteArray(size).also { Random(seed.toLong()).nextBytes(it) }
        f.writeBytes(b); f.setLastModified(mtime); contents[f.path] = b
        return f
    }
    private suspend fun register(f: File, status: FileStatus = FileStatus.PROBABLE_MATCH) {
        val rel = f.relativeTo(root).path
        db.scanDao().upsertFiles(listOf(LocalFileEntity(path = f.path, relPath = rel, parentDir = rel.substringBeforeLast('/', ""), size = f.length(), lastModified = f.lastModified(),
            partialHash = ByteArray(16), fullHash = null, fullHashedAt = null, status = status, matchedManifestId = null, matchedRelPath = null, scanGen = 1, error = null)))
    }
    private fun manifestOf(vararg files: File, createdAt: Long = now - 86_400_000L): ReaderManifestAccess {
        val mf = File(ctx.cacheDir, "m-" + UUID.randomUUID() + ".db")
        val d = SQLiteDatabase.openOrCreateDatabase(mf, null)
        d.execSQL("CREATE TABLE entry(id INTEGER PRIMARY KEY, size INTEGER NOT NULL, sha256 BLOB NOT NULL, partial BLOB NOT NULL, rel_path TEXT NOT NULL, mtime_ms INTEGER, mime TEXT)")
        files.forEachIndexed { i, f ->
            val cv = android.content.ContentValues().apply { put("id", i); put("size", f.length()); put("sha256", shaFile(f)); put("partial", ByteArray(16)); put("rel_path", "backup/" + f.name) }
            d.insert("entry", null, cv)
        }
        d.close()
        val acc = ReaderManifestAccess(1L, createdAt, ManifestReader(mf, "BVP1")); opened += acc; return acc
    }
    private fun executor() = DeleteExecutor(db.deleteDao(), paths, { notified += it }, lock)
    private fun trash() = TrashRepository(db.deleteDao(), paths, { notified += it }, lock)
    private suspend fun stage3(acc: ReaderManifestAccess, session: String) = Stage3Verifier(db.deleteDao(), acc, lock).run(session, Stage3Scope(includeRecent = true, recentCutoff = 0))
    private suspend fun logs(): List<DeletionLogEntity> = db.deleteDao().historyBatch(0, 1000)
    private suspend fun trashItems() = db.deleteDao().trashBatch(0, 1000)
    private fun run(b: suspend () -> Unit) = runBlocking { b() }

    // ---------- pilihan eksplisit (Stage3Scope.ids): hanya file terpilih yang diverifikasi dan dihapus
    @Test fun ids_hanya_file_terpilih_yang_diverifikasi_dan_dihapus() = run {
        val a = makeFile("DCIM/a.bin", 5000); val b = makeFile("DCIM/b.bin", 5000); val c = makeFile("DCIM/c.bin", 5000)
        listOf(a, b, c).forEach { register(it) }
        val acc = manifestOf(a, b, c); val s = "s-ids"
        val idOfB = db.scanDao().allFiles().first { it.path == b.path }.id
        val res = Stage3Verifier(db.deleteDao(), acc, lock).run(s, Stage3Scope(includeRecent = true, recentCutoff = 0, ids = setOf(idOfB)))
        assertEquals(1, res.verified)
        val r = executor().executeSession(s, acc, null, true, 0)
        assertEquals(1, r.ok)
        assertTrue("a tidak dipilih, harus utuh", a.exists()); assertFalse("b dipilih, dipindah", b.exists()); assertTrue("c tidak dipilih, harus utuh", c.exists())
    }

    @Test fun ids_basi_tidak_masuk_total_progres() = run {
        val a = makeFile("DCIM/a.bin", 5000); val b = makeFile("DCIM/b.bin", 5000)
        listOf(a, b).forEach { register(it) }
        val acc = manifestOf(a, b)
        val all = db.scanDao().allFiles()
        val ids = setOf(all.first { it.path == a.path }.id, all.first { it.path == b.path }.id, 999_999L) // 999999 = id basi
        var last: com.diajarkoding.backupverifier.core.work.Stage3Progress? = null
        Stage3Verifier(db.deleteDao(), acc, lock).run("s-stale", Stage3Scope(includeRecent = true, recentCutoff = 0, ids = ids)) { last = it }
        assertEquals("total hanya id yang masih kandidat", 2L, last!!.total)
        assertEquals(last!!.total, last!!.done.toLong())
    }

    // ---------- hapus manual file Belum aman (jalur terpisah, tanpa bukti backup)
    private suspend fun registerUnsafe(f: File, status: FileStatus = FileStatus.NOT_IN_MANIFEST) = register(f, status)
    private fun folderScope(rel: String, reason: com.diajarkoding.backupverifier.core.model.UnsafeReason = com.diajarkoding.backupverifier.core.model.UnsafeReason.NOT_IN_MANIFEST) =
        com.diajarkoding.backupverifier.core.data.delete.ManualScope.Folder(reason, rel)

    @Test fun manual_folder_memindahkan_hanya_file_belum_aman_di_folder_itu_ke_sampah_dan_log_bertanda() = run {
        val u1 = makeFile("Docs/u1.bin", 3000); val u2 = makeFile("Docs/u2.bin", 3000)
        val verified = makeFile("Docs/v.bin", 3000); val other = makeFile("Other/u3.bin", 3000); val sub = makeFile("Docs/sub/u4.bin", 3000)
        registerUnsafe(u1); registerUnsafe(u2); register(verified, FileStatus.VERIFIED); registerUnsafe(other); registerUnsafe(sub)
        val r = executor().executeManual(folderScope("Docs"), null)
        assertEquals(2, r.ok)
        assertFalse(u1.exists()); assertFalse(u2.exists())
        assertTrue("file VERIFIED di folder yang sama tidak boleh tersentuh", verified.exists())
        assertTrue("folder lain tidak boleh tersentuh", other.exists())
        assertTrue("subfolder bukan bagian dari folder (tanpa rekursi)", sub.exists())
        val rows = logs().filter { it.batchId == r.batchId }
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.kind == com.diajarkoding.backupverifier.core.model.DeleteKind.MANUAL_UNVERIFIED && it.sha256 == null && it.manifestId == null && it.method == DeleteMethod.TRASH && it.outcome == DeleteOutcome.OK })
        // bisa dipulihkan lewat sampah yang sama
        val items = trashItems(); assertEquals(2, items.size)
        assertEquals(2, trash().restoreAll().ok)
        assertTrue(u1.exists() && u2.exists())
        assertArrayEquals(contents[u1.path], u1.readBytes())
    }

    @Test fun manual_file_berubah_sejak_pindai_dilewati_dan_tetap_utuh() = run {
        val a = makeFile("Docs/a.bin", 3000); val b = makeFile("Docs/b.bin", 3000)
        registerUnsafe(a); registerUnsafe(b)
        val ex = executor()
        ex.hook = { step, path -> if (step == Step.AFTER_PENDING_LOGGED && path == a.path) a.appendBytes(byteArrayOf(1)) }
        val r = ex.executeManual(folderScope("Docs"), null)
        assertEquals(1, r.ok); assertEquals(1, r.skippedChanged)
        assertTrue(a.exists()); assertFalse(b.exists())
        assertEquals(DeleteOutcome.SKIPPED_CHANGED, logs().first { it.originalPath == a.path }.outcome)
    }

    @Test fun manual_menolak_file_yang_sudah_tidak_belum_aman_sejak_pindai_ulang() = run {
        val a = makeFile("Docs/a.bin", 3000)
        registerUnsafe(a)
        val ex = executor()
        // pindai ulang di tengah jalan mengubah status menjadi VERIFIED sebelum gerbang
        ex.hook = { step, path -> if (step == Step.AFTER_PENDING_LOGGED && path == a.path) register(a, FileStatus.VERIFIED) }
        val r = ex.executeManual(folderScope("Docs"), null)
        assertEquals(0, r.ok); assertEquals(1, r.failed)
        assertTrue(a.exists())
    }

    @Test fun manual_ids_hanya_file_terpilih_dan_permanen_menghapus() = run {
        val a = makeFile("Docs/a.bin", 3000); val b = makeFile("Docs/b.bin", 3000)
        registerUnsafe(a); registerUnsafe(b)
        val idA = db.scanDao().allFiles().first { it.path == a.path }.id
        val r = executor().executeManual(com.diajarkoding.backupverifier.core.data.delete.ManualScope.Files(setOf(idA)), PermanentConfirmation.parse("HAPUS"))
        assertEquals(1, r.ok)
        assertFalse(a.exists()); assertTrue(b.exists())
        assertEquals(0, trashItems().size)
        assertEquals(DeleteMethod.DELETE_PERMANENT, logs().single { it.batchId == r.batchId }.method)
    }

    @Test fun manual_tidak_menyentuh_file_di_folder_sampah_atau_luar_root() = run {
        val inTrash = File(paths.trashRoot, "bx/z.bin").also { it.parentFile!!.mkdirs(); it.writeBytes(ByteArray(10) { 1 }); it.setLastModified(old) }
        db.scanDao().upsertFiles(listOf(LocalFileEntity(path = inTrash.path, relPath = ".BackupVerifier-Sampah/bx/z.bin", parentDir = ".BackupVerifier-Sampah/bx", size = 10, lastModified = inTrash.lastModified(),
            partialHash = null, fullHash = null, fullHashedAt = null, status = FileStatus.NOT_IN_MANIFEST, matchedManifestId = null, matchedRelPath = null, scanGen = 1, error = null)))
        val r = executor().executeManual(folderScope(".BackupVerifier-Sampah/bx"), null)
        assertEquals(0, r.ok); assertEquals(1, r.failed)
        assertTrue(inTrash.exists())
    }

    @Test fun manual_mati_di_tengah_direkonsiliasi_tanpa_menyentuh_file() = run {
        val a = makeFile("Docs/a.bin", 3000)
        registerUnsafe(a)
        val ex = executor()
        ex.hook = { step, _ -> if (step == Step.AFTER_PENDING_LOGGED) throw SimKill() }
        runCatching { ex.executeManual(folderScope("Docs"), null) }
        assertTrue(a.exists())
        assertEquals(1, db.deleteDao().pendingLogs().size)
        Reconciler(db.deleteDao()).run()
        assertEquals(0, db.deleteDao().pendingLogs().size)
        assertTrue(a.exists())
        assertEquals(com.diajarkoding.backupverifier.core.model.DeleteKind.MANUAL_UNVERIFIED, logs().single().kind)
    }

    // ---------- tes wajib 1
    @Test fun wajib1_berubah_antara_tahap3_dan_aksi_SKIPPED_CHANGED_file_tetap_utuh() = run {
        val a = makeFile("DCIM/a.bin", 5000); val b = makeFile("DCIM/b.bin", 5000); val c = makeFile("DCIM/c.bin", 5000)
        listOf(a, b, c).forEach { register(it) }
        val acc = manifestOf(a, b, c); val s = "s1"
        assertEquals(3, stage3(acc, s).verified)
        val aOriginal = contents[a.path]!!.copyOf(); val bOriginal = contents[b.path]!!.copyOf()
        val ex = executor()
        ex.hook = { step, path ->
            if (step == Step.AFTER_PENDING_LOGGED && path == a.path) a.appendBytes(byteArrayOf(1))            // ukuran berubah
            if (step == Step.AFTER_PENDING_LOGGED && path == b.path) b.setLastModified(old + 5000)           // ukuran sama, mtime berubah
        }
        val r = ex.executeSession(s, acc, null, true, 0)
        assertEquals(r.toString(), 2, r.skippedChanged); assertEquals(1, r.ok); assertEquals(0, r.failed)
        assertTrue(a.exists() && b.exists()); assertFalse(c.exists())
        assertArrayEquals(aOriginal + byteArrayOf(1), a.readBytes()); assertArrayEquals(bOriginal, b.readBytes())
        val byPath = logs().associateBy { it.originalPath }
        assertEquals(DeleteOutcome.SKIPPED_CHANGED, byPath[a.path]!!.outcome); assertEquals(DeleteOutcome.SKIPPED_CHANGED, byPath[b.path]!!.outcome)
        assertEquals(DeleteOutcome.OK, byPath[c.path]!!.outcome)
        assertFalse("tidak ada file a/b di sampah", File(paths.trashRoot, "").walkTopDown().any { it.isFile && (it.name == "a.bin" || it.name == "b.bin") })
    }

    // ---------- tes wajib 2
    @Test fun wajib2_manifest_31_hari_ditolak_di_eksekutor_bukan_hanya_tombol() = run {
        val a = makeFile("x/a.bin", 3000); register(a)
        val fresh = manifestOf(a); stage3(fresh, "s1")
        val tooOld = manifestOf(a, createdAt = now - 31L * 86_400_000L)
        val r = executor().executeSession("s1", tooOld, null, true, 0)
        assertNotNull(r.refused); assertEquals(0, r.ok); assertTrue(a.exists()); assertTrue(logs().isEmpty())
        // gerbang per file juga menegakkannya: manifest tampak segar saat awal, lalu umurnya 31 hari ketika file diperiksa
        var calls = 0
        val flipping = object : ManifestAccess {
            override val manifestId = 1L
            override val createdAt: Long get() = if (calls++ == 0) now - 86_400_000L else now - 31L * 86_400_000L
            override fun hasIdentity(size: Long, sha256: ByteArray) = true
        }
        val r2 = executor().executeSession("s1", flipping, null, true, 0)
        assertEquals(r2.toString(), 1, r2.failed); assertEquals(0, r2.ok); assertTrue(a.exists())
        assertTrue(logs().single().error!!.contains("30 hari"))
    }

    // ---------- tes wajib 3
    @Test fun wajib3_pindah_ke_sampah_lalu_pulihkan_sha256_sama_dan_tidak_menimpa() = run {
        val a = makeFile("Pictures/a.bin", 70_000); register(a)
        val acc = manifestOf(a); stage3(acc, "s1")
        val originalSha = sha(contents[a.path]!!)
        val r = executor().executeSession("s1", acc, null, true, 0)
        assertEquals(1, r.ok); assertFalse(a.exists())
        assertTrue(File(paths.trashRoot, ".nomedia").exists())
        assertTrue("baris scan dibuang agar kartu berubah", db.scanDao().allFiles().isEmpty())
        assertTrue(notified.contains(a.path))
        val item = trashItems().single()
        assertTrue(File(item.trashPath!!).exists()); assertArrayEquals(originalSha, item.sha256)

        val rr = trash().restore(listOf(item))
        assertEquals(rr.toString(), 1, rr.ok); assertTrue(a.exists())
        assertArrayEquals("SHA-256 setelah pulih = SHA-256 tercatat", item.sha256, shaFile(a))
        assertTrue(trashItems().isEmpty())
        assertEquals(DeleteMethod.RESTORE, logs().last().method); assertEquals(DeleteOutcome.OK, logs().last().outcome)

        // pulihkan ke jalur yang sudah ditempati file baru pengguna: harus ditolak, file baru tidak boleh tertimpa
        register(a); stage3(acc, "s2"); assertEquals(1, executor().executeSession("s2", acc, null, true, 0).ok)
        val mine = "file baru milik pengguna".toByteArray(); a.writeBytes(mine)
        val item2 = trashItems().single()
        val bad = trash().restore(listOf(item2))
        assertEquals(1, bad.failed); assertArrayEquals(mine, a.readBytes()); assertTrue(File(item2.trashPath!!).exists())
        assertEquals(DeleteOutcome.FAILED, logs().last().outcome)
    }

    // ---------- tes wajib 4
    private suspend fun killScenario(killAt: Step): Triple<List<File>, DeleteExecutor, ReaderManifestAccess> {
        val fs = (1..5).map { makeFile("K/f$it.bin", 4000 + it) }; fs.forEach { register(it) }
        val acc = manifestOf(*fs.toTypedArray()); stage3(acc, "s1")
        val ex = executor()
        ex.hook = { step, path -> if (step == killAt && path == fs[2].path) throw SimKill() }
        try { ex.executeSession("s1", acc, null, true, 0); org.junit.Assert.fail("harus terhenti") } catch (_: SimKill) { }
        assertNull("kunci operasi harus dilepas walau proses 'mati'", lock.current.value)
        return Triple(fs, ex, acc)
    }

    @Test fun wajib4a_mati_setelah_PENDING_sebelum_aksi_direkonsiliasi_FAILED_file_utuh() = run {
        val (fs, _, acc) = killScenario(Step.AFTER_PENDING_LOGGED)
        assertEquals(1, logs().count { it.outcome == DeleteOutcome.PENDING })
        assertTrue(fs[2].exists())
        val rep = Reconciler(db.deleteDao()).run(); assertEquals(0, rep.resolvedOk); assertEquals(1, rep.resolvedFailed)
        val row = logs().first { it.originalPath == fs[2].path }
        assertEquals(DeleteOutcome.FAILED, row.outcome); assertTrue(row.error!!.contains("belum terjadi"))
        assertTrue(fs[2].exists()); assertFalse(fs[0].exists()); assertFalse(fs[1].exists()); assertTrue(fs[3].exists() && fs[4].exists())
        // lanjutkan sesi yang sama: sisa file diproses; file ke-3 yang masih utuh ikut dipindah (gerbang masih lolos)
        val r = executor().executeSession("s1", acc, null, true, 0)
        assertEquals(r.toString(), 3, r.ok)  // f3, f4, f5; f1/f2 sudah pergi dan ditolak MISSING
        assertEquals(2, r.failed)
    }

    @Test fun wajib4b_mati_setelah_rename_sebelum_OK_direkonsiliasi_OK() = run {
        val (fs, _, _) = killScenario(Step.AFTER_ACTION)
        assertEquals(1, logs().count { it.outcome == DeleteOutcome.PENDING })
        assertFalse("file sudah dipindah sebelum 'proses mati'", fs[2].exists())
        val rep = Reconciler(db.deleteDao()).run(); assertEquals(1, rep.resolvedOk); assertEquals(0, rep.resolvedFailed)
        val row = logs().first { it.originalPath == fs[2].path }
        assertEquals(DeleteOutcome.OK, row.outcome); assertTrue(File(row.trashPath!!).exists())
        assertTrue("baris scan basi dibuang oleh rekonsiliasi", db.scanDao().allFiles().none { it.path == fs[2].path })
        assertEquals(0, db.deleteDao().pendingLogs().size)
    }

    @Test fun rekonsiliasi_kasus_ganjil_tidak_menghapus_apa_pun() = run {
        val orig = makeFile("R/o.bin", 100); val tr = File(paths.trashRoot, "bX/R/o.bin").also { it.parentFile!!.mkdirs(); it.writeBytes(ByteArray(100)) }
        fun row(m: DeleteMethod, o: String, t: String?) = DeletionLogEntity(batchId = "bX", originalPath = o, trashPath = t, size = 100, sha256 = ByteArray(32), manifestId = 1, manifestRelPath = "x",
            method = m, requestedAt = now, completedAt = null, outcome = DeleteOutcome.PENDING, error = null)
        val both = db.deleteDao().insertLog(row(DeleteMethod.TRASH, orig.path, tr.path))
        val none = db.deleteDao().insertLog(row(DeleteMethod.TRASH, File(root, "R/ghost").path, File(paths.trashRoot, "bX/ghost").path))
        val permPresent = db.deleteDao().insertLog(row(DeleteMethod.DELETE_PERMANENT, orig.path, null))
        val permGone = db.deleteDao().insertLog(row(DeleteMethod.DELETE_PERMANENT, File(root, "R/gone").path, null))
        Reconciler(db.deleteDao()).run()
        assertEquals(DeleteOutcome.FAILED, db.deleteDao().log(both)!!.outcome); assertTrue(db.deleteDao().log(both)!!.error!!.contains("DITANDAI"))
        assertEquals(DeleteOutcome.FAILED, db.deleteDao().log(none)!!.outcome); assertTrue(db.deleteDao().log(none)!!.error!!.contains("HILANG"))
        assertEquals(DeleteOutcome.FAILED, db.deleteDao().log(permPresent)!!.outcome)
        assertEquals(DeleteOutcome.OK, db.deleteDao().log(permGone)!!.outcome)
        assertTrue("rekonsiliasi tidak pernah menghapus", orig.exists() && tr.exists())
    }

    // ---------- tes wajib 5
    @Test fun wajib5_hapus_permanen_tidak_bisa_tanpa_HAPUS() = run {
        for (bad in listOf("", "hapus", "Hapus", "HAPUS ", " HAPUS")) assertNull(bad, PermanentConfirmation.parse(bad))
        val a = makeFile("P/a.bin", 3000); val b = makeFile("P/b.bin", 3000); register(a); register(b)
        val acc = manifestOf(a, b); stage3(acc, "s1")
        // tanpa konfirmasi = sampah (bukan permanen)
        assertEquals(2, executor().executeSession("s1", acc, null, true, 0).ok)
        assertEquals(DeleteMethod.TRASH, logs().first().method); assertEquals(2, trashItems().size)
        // kosongkan sampah hanya dengan HAPUS
        val r = trash().emptyTrash(PermanentConfirmation.parse("HAPUS")!!)
        assertEquals(2, r.ok); assertTrue(trashItems().isEmpty())
        assertEquals(2, logs().count { it.method == DeleteMethod.DELETE_PERMANENT && it.outcome == DeleteOutcome.OK })
        assertFalse("folder batch kosong dipangkas", paths.trashRoot.walkTopDown().any { it.isFile && it.name.endsWith(".bin") })
        // hapus permanen langsung, dengan konfirmasi sah
        val c = makeFile("P/c.bin", 3000); register(c); val acc2 = manifestOf(c); stage3(acc2, "s2")
        val rp = executor().executeSession("s2", acc2, PermanentConfirmation.parse("HAPUS")!!, true, 0)
        assertEquals(1, rp.ok); assertFalse(c.exists())
        assertEquals(DeleteMethod.DELETE_PERMANENT, logs().last().method); assertNull(logs().last().trashPath)
    }

    // ---------- gerbang di eksekutor, di luar jalur UI
    @Test fun bukti_sesi_wajib_hash_scan_tidak_cukup() = run {
        val a = makeFile("S/a.bin", 3000); register(a, FileStatus.VERIFIED) // seperti hasil scan tahap 2: VERIFIED + fullHash, tanpa verifikasi sesi hapus
        val acc = manifestOf(a)
        val r = executor().executeSession("tidak-ada", acc, null, true, 0)
        assertEquals(0, r.ok + r.failed + r.skippedChanged); assertTrue(a.exists())
    }

    @Test fun jalur_terlarang_ditolak_walau_catatan_verifikasi_dipalsukan() = run {
        val android = makeFile("Android/data/app/x.db", 3000); val dot = makeFile(".hidden/y.bin", 3000)
        val acc = manifestOf(android, dot)
        for (f in listOf(android, dot)) db.deleteDao().upsertVerification(VerificationEntity("sx", f.path, f.length(), f.lastModified(), shaFile(f), 1, "backup/${f.name}", now))
        val r = executor().executeSession("sx", acc, null, true, 0)
        assertEquals(r.toString(), 2, r.failed); assertEquals(0, r.ok); assertTrue(android.exists() && dot.exists())
        assertTrue(logs().all { it.outcome == DeleteOutcome.FAILED && it.error!!.contains("4.9") })
        assertFalse("tidak ada folder sampah dibuat", File(paths.trashRoot, ".nomedia").exists())
    }

    @Test fun operasi_lain_berjalan_menolak_hapus_dan_verifikasi() = run {
        val a = makeFile("L/a.bin", 3000); register(a); val acc = manifestOf(a); stage3(acc, "s1")
        assertTrue(lock.tryAcquire(Operation.SCAN))
        assertNotNull(executor().executeSession("s1", acc, null, true, 0).refused)
        assertNotNull(stage3(acc, "s2").refused)
        assertNotNull(trash().restoreAll().refused)
        assertTrue(a.exists()); lock.release(Operation.SCAN)
        assertEquals(1, executor().executeSession("s1", acc, null, true, 0).ok)
    }

    // ---------- tahap 3
    @Test fun tahap3_cocok_mismatch_baru_diubah_dan_file_besar() = run {
        val same = makeFile("T/same.bin", 100_000); val diff = makeFile("T/diff.bin", 100_000, seed = 1)
        val recent = makeFile("T/recent.bin", 50_000, mtime = System.currentTimeMillis())
        val big = File(root, "T/big.bin").also { it.parentFile!!.mkdirs(); RandomAccessFile(it, "rw").use { r -> r.setLength(257L * 1024 * 1024); r.seek(1000); r.write(42) } }; big.setLastModified(old)
        listOf(same, diff, recent, big).forEach { register(it) }
        // manifest: same & big identik; diff: manifest berisi isi lain dengan ukuran sama
        val other = File(ctx.cacheDir, "other.bin").also { it.writeBytes(ByteArray(100_000).also { b -> Random(99).nextBytes(b) }) }
        val acc = manifestOf(same, other, recent, big)
        val res = stage3(acc, "s1")
        assertEquals(res.toString(), 2, res.verified); assertEquals(1, res.mismatch); assertEquals(1, res.changed)
        val rows = db.scanDao().allFiles().associateBy { it.relPath }
        assertEquals(FileStatus.VERIFIED, rows["T/same.bin"]!!.status); assertArrayEquals(sha(contents[same.path]!!), rows["T/same.bin"]!!.fullHash)
        assertEquals(FileStatus.MISMATCH, rows["T/diff.bin"]!!.status)
        assertEquals(FileStatus.CHANGED_SINCE_HASH, rows["T/recent.bin"]!!.status)
        assertEquals(FileStatus.VERIFIED, rows["T/big.bin"]!!.status); assertArrayEquals(shaFile(big), rows["T/big.bin"]!!.fullHash)
        assertNotNull(db.deleteDao().verification("s1", same.path)); assertNull(db.deleteDao().verification("s1", diff.path)); assertNull(db.deleteDao().verification("s1", recent.path))
        // mismatch/berubah tidak bisa dihapus: sesi ini tidak punya catatan untuknya
        val r = executor().executeSession("s1", acc, null, true, 0)
        assertEquals(2, r.ok); assertTrue(diff.exists() && recent.exists()); other.delete()
    }

    @Test fun riwayat_csv_baris_sama_dengan_log_dan_path_aneh_selamat() = run {
        val a = makeFile("H/a, \"b\".bin", 3000); val b = makeFile("H/c.bin", 3000); register(a); register(b)
        val acc = manifestOf(a, b); stage3(acc, "s1"); executor().executeSession("s1", acc, null, true, 0)
        trash().restoreAll()
        val out = java.io.ByteArrayOutputStream()
        val n = com.diajarkoding.backupverifier.core.data.HistoryCsvExporter(db.deleteDao()).export(out, pageSize = 2)
        val all = logs()
        assertEquals(all.size, n); assertEquals(4, n) // 2 TRASH + 2 RESTORE
        val rows = parseCsv(String(out.toByteArray(), Charsets.UTF_8))
        assertEquals(all.size + 1, rows.size)
        assertEquals("waktu_utc", rows[0][0])
        assertEquals(all.map { it.originalPath }.toSet(), rows.drop(1).map { it[3] }.toSet())
        assertTrue(rows.drop(1).any { it[3].contains("a, \"b\"") })
        assertEquals(all.map { it.sha256!!.joinToString("") { x -> "%02x".format(x) } }.toSet(), rows.drop(1).map { it[6] }.toSet())
    }
}
