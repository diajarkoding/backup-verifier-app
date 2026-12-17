package com.diajarkoding.backupverifier.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ManifestEntity::class, LocalFileEntity::class, DeletionLogEntity::class, ScanSessionEntity::class, DirStateEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun manifestDao(): ManifestDao
    abstract fun scanDao(): ScanDao
    abstract fun resultsDao(): ResultsDao
}

/**
 * v1 -> v2: kolom parentDir untuk daftar per folder. Hasil scan adalah data turunan, jadi tabel scan dikosongkan
 * dan pengguna harus memindai ulang (lebih aman daripada menebak parentDir lewat SQL). Manifest dan deletion_log tidak disentuh.
 */
val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("DELETE FROM local_file")
        db.execSQL("DELETE FROM dir_state")
        db.execSQL("DELETE FROM scan_session")
        db.execSQL("ALTER TABLE local_file ADD COLUMN parentDir TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_local_file_parentDir ON local_file (parentDir)")
    }
}
