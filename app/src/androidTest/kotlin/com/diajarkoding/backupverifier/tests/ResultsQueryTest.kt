package com.diajarkoding.backupverifier.tests

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.diajarkoding.backupverifier.core.data.UnsafeCsvExporter
import com.diajarkoding.backupverifier.core.data.db.AppDb
import com.diajarkoding.backupverifier.core.data.db.LocalFileEntity
import com.diajarkoding.backupverifier.core.data.db.MIGRATION_1_2
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.model.ResultCategory
import com.diajarkoding.backupverifier.core.model.ResultRules
import com.diajarkoding.backupverifier.core.model.UnsafeReason
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ResultsQueryTest {
    private lateinit var db: AppDb
    private val now = 1_800_000_000_000L
    private val cut = ResultRules.cutoff(now, 30)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDb::class.java).build()
    }

    @After fun close() = db.close()

    private fun row(path: String, st: FileStatus, size: Long, mtime: Long) = LocalFileEntity(
        path = "/storage/emulated/0/$path", relPath = path, parentDir = path.substringBeforeLast('/', ""), size = size, lastModified = mtime,
        partialHash = null, fullHash = null, fullHashedAt = null, status = st, matchedManifestId = null, matchedRelPath = null, scanGen = 1, error = null,
    )

    private fun <T> run(b: suspend () -> T): T = runBlocking { b() }

    @Test fun kartu_sql_sama_dengan_ResultRules_dan_folder_menjumlah_ke_kartu() = run {
        val rows = seedSuspend()
        val dao = db.resultsDao()
        // oracle: agregasi Kotlin murni dari baris yang sama
        val expect = rows.groupBy { ResultRules.categoryOf(it.status, it.lastModified, cut) }
        val sql = cardTotals(dao.observeStatusAge(cut).first(), cut)
        for (c in ResultCategory.entries) {
            assertEquals("files $c", (expect[c]?.size ?: 0).toLong(), sql[c]?.first ?: 0L)
            assertEquals("bytes $c", expect[c]?.sumOf { it.size } ?: 0L, sql[c]?.second ?: 0L)
        }
        assertEquals(rows.size.toLong(), sql.values.sumOf { it.first })

        // daftar folder: semua halaman, jumlahnya harus sama dengan kartu (kecuali EXCLUDED)
        val folders = mutableListOf<com.diajarkoding.backupverifier.core.data.db.FolderRow>()
        val src = dao.folders(cut)
        var page = src.load(PagingSource.LoadParams.Refresh(null, 3, false)) as PagingSource.LoadResult.Page
        folders += page.data
        while (page.nextKey != null) {
            page = src.load(PagingSource.LoadParams.Append(page.nextKey!!, 3, false)) as PagingSource.LoadResult.Page
            folders += page.data
        }
        assertEquals(folders.map { it.folder }.toSet().size, folders.size) // satu baris per folder
        assertEquals(folders.map { it.totalBytes }, folders.map { it.totalBytes }.sortedDescending()) // urut GB terbesar
        fun cat(c: ResultCategory) = sql[c]?.first ?: 0L
        assertEquals(cat(ResultCategory.READY), folders.sumOf { it.readyFiles })
        assertEquals(cat(ResultCategory.RECENT), folders.sumOf { it.recentFiles })
        assertEquals(cat(ResultCategory.PROBABLE), folders.sumOf { it.probableFiles })
        assertEquals(cat(ResultCategory.UNSAFE), folders.sumOf { it.unsafeFiles })
        assertEquals(sql[ResultCategory.READY]?.second ?: 0L, folders.sumOf { it.readyBytes })
        assertEquals(rows.count { it.status != FileStatus.EXCLUDED }.toLong(), folders.sumOf { it.totalFiles })
        // batas tepat: VERIFIED pada cutoff-1 = siap (2 salinan), pada cutoff atau sesudahnya = baru (4 baris)
        assertEquals(2L, cat(ResultCategory.READY))
        assertEquals(4L, cat(ResultCategory.RECENT))
    }

    private suspend fun seedSuspend(): List<LocalFileEntity> {
        val rows = mutableListOf<LocalFileEntity>(); var i = 0
        for (st in FileStatus.entries) for (m in listOf(cut - 1, cut, now)) for (k in 1..2) {
            i++
            val dir = listOf("DCIM/Camera", "WhatsApp/Media", "", "Download/a,b \"c\"")[i % 4]
            val name = if (i % 7 == 0) "f$i, \"x\"\n.jpg" else "f$i.bin"
            rows += row(if (dir.isEmpty()) name else "$dir/$name", st, (i * 1000L) + k, m)
        }
        db.scanDao().upsertFiles(rows)
        return rows
    }

    private suspend fun <K : Any, V : Any> loadAll(src: PagingSource<K, V>, first: K?): List<V> {
        val out = mutableListOf<V>()
        var page = src.load(PagingSource.LoadParams.Refresh(first, 3, false)) as PagingSource.LoadResult.Page
        out += page.data
        while (page.nextKey != null) {
            page = src.load(PagingSource.LoadParams.Append(page.nextKey!!, 3, false)) as PagingSource.LoadResult.Page
            out += page.data
        }
        return out
    }

    @Test fun folder_per_kategori_menjumlah_ke_kartu_dan_urut_terbesar() = run {
        val rows = seedSuspend()
        val dao = db.resultsDao()
        for (c in listOf(ResultCategory.READY, ResultCategory.RECENT, ResultCategory.PROBABLE, ResultCategory.UNSAFE)) {
            val f = ResultRules.filterFor(c, cut)
            val got = loadAll(dao.categoryFolders(f.statuses, f.minMtime, f.maxMtime), null)
            val want = rows.filter { ResultRules.categoryOf(it.status, it.lastModified, cut) == c }
            assertEquals("files $c", want.size.toLong(), got.sumOf { it.n })
            assertEquals("bytes $c", want.sumOf { it.size }, got.sumOf { it.bytes })
            assertEquals("urut $c", got.map { it.bytes }, got.map { it.bytes }.sortedDescending())
            assertEquals("satu baris per folder $c", got.map { it.folder }.toSet().size, got.size)
        }
    }

    @Test fun belum_aman_per_alasan_folder_lalu_file() = run {
        val rows = seedSuspend()
        val dao = db.resultsDao()
        for (r in UnsafeReason.entries) {
            val folders = loadAll(dao.unsafeFolders(r.status), null)
            val want = rows.filter { it.status == r.status }
            assertEquals(want.size.toLong(), folders.sumOf { it.n })
            for (fo in folders) {
                val files = loadAll(dao.unsafeInFolder(r.status, fo.folder), null)
                assertEquals(fo.n, files.size.toLong())
                assertTrue(files.all { it.status == r.status })
            }
        }
    }

    @Test fun csv_jumlah_baris_sama_dengan_belum_aman_dan_escape_benar() = run {
        val rows = seedSuspend()
        val out = ByteArrayOutputStream()
        val n = UnsafeCsvExporter(db.resultsDao()).export(out, pageSize = 5) // halaman kecil memaksa keyset berulang
        val unsafe = rows.filter { ResultRules.categoryOf(it.status, it.lastModified, cut) == ResultCategory.UNSAFE }
        assertEquals(unsafe.size, n)
        val parsed = parseCsv(String(out.toByteArray(), Charsets.UTF_8))
        assertEquals(listOf("path_relatif", "ukuran_byte", "alasan"), parsed.first())
        assertEquals(unsafe.size, parsed.size - 1)
        val got = parsed.drop(1).map { Triple(it[0], it[1].toLong(), it[2]) }.toSet()
        val want = unsafe.map { Triple(it.relPath, it.size, UnsafeReason.of(it.status)!!.csvCode) }.toSet()
        assertEquals(want, got) // path dengan koma, kutip, dan newline kembali persis sama
        assertTrue(unsafe.any { it.relPath.contains('"') && it.relPath.contains('\n') })
        assertTrue(parsed.drop(1).none { it[0].startsWith("/") }) // relatif, bukan absolut
    }

    /**
     * Membangun DB v1 dari skema hasil ekspor Room (assets/.../1.json), mengisinya, lalu membukanya lewat Room dengan
     * MIGRATION_1_2. Room memvalidasi skema hasil migrasi terhadap v2 saat dibuka; salah kolom/indeks = exception.
     */
    @Test fun migrasi_1_ke_2_menambah_parentDir_dan_mengosongkan_data_scan() = run {
        val inst = InstrumentationRegistry.getInstrumentation()
        val name = "mig-test.db"
        val file = inst.targetContext.getDatabasePath(name).also { it.parentFile?.mkdirs(); it.delete() }
        val json = org.json.JSONObject(inst.context.assets.open("com.diajarkoding.backupverifier.core.data.db.AppDb/1.json").bufferedReader().readText()).getJSONObject("database")
        val raw = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null)
        val ents = json.getJSONArray("entities")
        for (i in 0 until ents.length()) {
            val e = ents.getJSONObject(i); val t = e.getString("tableName")
            raw.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", t))
            val ix = e.optJSONArray("indices")
            if (ix != null) for (j in 0 until ix.length()) raw.execSQL(ix.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", t))
        }
        val setup = json.getJSONArray("setupQueries"); for (i in 0 until setup.length()) raw.execSQL(setup.getString(i))
        raw.execSQL("INSERT INTO local_file (path, relPath, size, lastModified, status, scanGen) VALUES ('/a/b.jpg','b.jpg',1,1,'VERIFIED',1)")
        raw.execSQL("INSERT INTO dir_state (scanGen, path, state) VALUES (1,'/a','DONE')")
        raw.version = 1
        raw.close()

        val room = Room.databaseBuilder(inst.targetContext, AppDb::class.java, name).addMigrations(MIGRATION_1_2, com.diajarkoding.backupverifier.core.data.db.MIGRATION_2_3, com.diajarkoding.backupverifier.core.data.db.MIGRATION_3_4).build()
        try {
            assertEquals(0, room.scanDao().allFiles().size)
            assertEquals(0, room.scanDao().doneDirs(1).size)
            room.scanDao().upsertFiles(listOf(LocalFileEntity(path = "/x", relPath = "x", size = 1, lastModified = 1, partialHash = null, fullHash = null, fullHashedAt = null, status = FileStatus.VERIFIED, matchedManifestId = null, matchedRelPath = null, scanGen = 1, error = null)))
            assertEquals("", room.scanDao().allFiles().single().parentDir)
            // v3: tabel verification dan indeks trashPath ada dan bisa dipakai
            assertEquals(0, room.deleteDao().verifiedBatch("s", "", 1, 0, 10).size)
            assertEquals(0, room.deleteDao().trashBatch(0, 10).size)
        } finally { room.close(); inst.targetContext.deleteDatabase(name) }
    }
}


class ManifestRelPathTest {
    @Test fun hasRelPath_untuk_label_versi_berbeda() {
        val ctx = InstrumentationRegistry.getInstrumentation().context
        val f = java.io.File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "ok.bvm")
        ctx.assets.open("manifests/ok.bvm").use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        val known = android.database.sqlite.SQLiteDatabase.openDatabase(f.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY).use { d ->
            d.rawQuery("SELECT rel_path FROM entry LIMIT 1", null).use { it.moveToFirst(); it.getString(0) }
        }
        com.diajarkoding.backupverifier.core.data.manifest.ManifestReader(f, "BVP1").use { r ->
            assertTrue(r.hasRelPath(known))
            assertTrue(!r.hasRelPath("tidak/ada/di/manifest.jpg"))
        }
        f.delete()
    }
}

/** Parser CSV RFC 4180 sederhana, ditulis terpisah dari Csv.kt agar bukan menguji dirinya sendiri. */
internal fun parseCsv(s: String): List<List<String>> {
    val rows = mutableListOf<List<String>>(); var f = StringBuilder(); var row = mutableListOf<String>(); var q = false; var i = 0
    while (i < s.length) {
        val c = s[i]
        when {
            q && c == '"' && i + 1 < s.length && s[i + 1] == '"' -> { f.append('"'); i++ }
            q && c == '"' -> q = false
            q -> f.append(c)
            c == '"' -> q = true
            c == ',' -> { row.add(f.toString()); f = StringBuilder() }
            c == '\r' -> {}
            c == '\n' -> { row.add(f.toString()); f = StringBuilder(); rows.add(row); row = mutableListOf() }
            else -> f.append(c)
        }
        i++
    }
    if (f.isNotEmpty() || row.isNotEmpty()) { row.add(f.toString()); rows.add(row) }
    return rows
}

internal fun cardTotals(r: List<com.diajarkoding.backupverifier.core.data.db.StatusAgeCount>, cut: Long): Map<ResultCategory, Pair<Long, Long>> {
    val m = HashMap<ResultCategory, Pair<Long, Long>>()
    for (x in r) {
        val c = ResultRules.categoryOf(x.status, if (x.isRecent == 1) cut else cut - 1, cut)
        val o = m[c] ?: (0L to 0L); m[c] = (o.first + x.n) to (o.second + x.bytes)
    }
    return m
}
