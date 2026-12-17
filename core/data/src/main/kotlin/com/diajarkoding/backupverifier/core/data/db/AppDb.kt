package com.diajarkoding.backupverifier.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ManifestEntity::class, LocalFileEntity::class, DeletionLogEntity::class, ScanSessionEntity::class, DirStateEntity::class, VerificationEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun manifestDao(): ManifestDao
    abstract fun scanDao(): ScanDao
    abstract fun resultsDao(): ResultsDao
    abstract fun deleteDao(): DeleteDao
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

/** v2 -> v3: tabel verification (bukti hash penuh per sesi hapus) dan indeks deletion_log.trashPath. Tidak ada data yang dihapus. */
val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `verification` (`sessionId` TEXT NOT NULL, `path` TEXT NOT NULL, `size` INTEGER NOT NULL, " +
                "`lastModified` INTEGER NOT NULL, `sha256` BLOB NOT NULL, `manifestId` INTEGER NOT NULL, `manifestRelPath` TEXT NOT NULL, " +
                "`hashedAt` INTEGER NOT NULL, PRIMARY KEY(`sessionId`, `path`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_deletion_log_trashPath` ON `deletion_log` (`trashPath`)")
    }
}
