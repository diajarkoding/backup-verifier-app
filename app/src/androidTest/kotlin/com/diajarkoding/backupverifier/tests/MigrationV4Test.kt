package com.diajarkoding.backupverifier.tests

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.diajarkoding.backupverifier.core.data.db.AppDb
import com.diajarkoding.backupverifier.core.data.db.DeletionLogEntity
import com.diajarkoding.backupverifier.core.data.db.MIGRATION_1_2
import com.diajarkoding.backupverifier.core.data.db.MIGRATION_2_3
import com.diajarkoding.backupverifier.core.data.db.MIGRATION_3_4
import com.diajarkoding.backupverifier.core.model.DeleteKind
import com.diajarkoding.backupverifier.core.model.DeleteMethod
import com.diajarkoding.backupverifier.core.model.DeleteOutcome
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v3 -> v4: riwayat hapus lama harus utuh (id, hash, manifest) dan bertanda VERIFIED; baris manual (tanpa hash) bisa ditulis sesudahnya. */
class MigrationV4Test {
    private val inst = InstrumentationRegistry.getInstrumentation()

    @Test fun v3_ke_v4_mempertahankan_semua_baris_dan_mengizinkan_hapus_manual() = runBlocking {
        val name = "mig-v4-test.db"
        val file = inst.targetContext.getDatabasePath(name).also { it.parentFile?.mkdirs(); it.delete() }
        val json = org.json.JSONObject(inst.context.assets.open("com.diajarkoding.backupverifier.core.data.db.AppDb/3.json").bufferedReader().readText()).getJSONObject("database")
        val raw = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null)
        val ents = json.getJSONArray("entities")
        for (i in 0 until ents.length()) {
            val e = ents.getJSONObject(i); val t = e.getString("tableName")
            raw.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", t))
            val ix = e.optJSONArray("indices")
            if (ix != null) for (j in 0 until ix.length()) raw.execSQL(ix.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", t))
        }
        val setup = json.getJSONArray("setupQueries"); for (i in 0 until setup.length()) raw.execSQL(setup.getString(i))
        val sha = ByteArray(32) { (it + 1).toByte() }
        val cv = android.content.ContentValues().apply {
            put("id", 41); put("batchId", "b1"); put("originalPath", "/storage/emulated/0/DCIM/a.jpg"); put("trashPath", "/storage/emulated/0/.BackupVerifier-Sampah/b1/DCIM/a.jpg")
            put("size", 1234L); put("sha256", sha); put("manifestId", 7L); put("manifestRelPath", "backup/a.jpg"); put("method", "TRASH")
            put("requestedAt", 1000L); put("completedAt", 1001L); put("outcome", "OK")
        }
        raw.insert("deletion_log", null, cv)
        raw.version = 3
        raw.close()

        val room = Room.databaseBuilder(inst.targetContext, AppDb::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
        try {
            val dao = room.deleteDao()
            val old = dao.log(41)!!
            assertEquals(DeleteKind.VERIFIED, old.kind)
            assertArrayEquals(sha, old.sha256); assertEquals(7L, old.manifestId); assertEquals("backup/a.jpg", old.manifestRelPath)
            assertEquals(1234L, old.size); assertEquals(DeleteOutcome.OK, old.outcome); assertEquals(DeleteMethod.TRASH, old.method)
            // indeks trashPath tetap dipakai kueri sampah
            assertEquals(1, dao.trashBatch(0, 10).size)
            // baris manual: tanpa hash/manifest
            val id = dao.insertLog(DeletionLogEntity(batchId = "m1", originalPath = "/x", trashPath = null, size = 1, sha256 = null, manifestId = null, manifestRelPath = null,
                method = DeleteMethod.DELETE_PERMANENT, requestedAt = 1, completedAt = null, outcome = DeleteOutcome.PENDING, error = null, kind = DeleteKind.MANUAL_UNVERIFIED))
            assertEquals(42L, id) // autoincrement melanjutkan dari id lama
            val m = dao.log(id)!!
            assertNull(m.sha256); assertNull(m.manifestId); assertEquals(DeleteKind.MANUAL_UNVERIFIED, m.kind)
        } finally { room.close(); inst.targetContext.deleteDatabase(name) }
    }
}
