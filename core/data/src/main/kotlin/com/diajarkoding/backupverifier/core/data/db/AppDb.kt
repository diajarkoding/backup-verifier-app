package com.diajarkoding.backupverifier.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ManifestEntity::class, LocalFileEntity::class, DeletionLogEntity::class, ScanSessionEntity::class, DirStateEntity::class, VerificationEntity::class],
    version = 4,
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

/**
 * v3 -> v4: deletion_log mendukung hapus manual. `sha256`, `manifestId`, `manifestRelPath` boleh null (tidak ada bukti backup)
 * dan kolom `kind` baru (default 'VERIFIED'). SQLite tidak bisa melonggarkan NOT NULL, jadi tabel dibangun ulang dan SEMUA baris
 * disalin dengan id yang sama (riwayat tidak boleh hilang). DDL sama persis dengan schemas/4.json.
 */
val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `deletion_log_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `batchId` TEXT NOT NULL, `originalPath` TEXT NOT NULL, " +
                "`trashPath` TEXT, `size` INTEGER NOT NULL, `sha256` BLOB, `manifestId` INTEGER, `manifestRelPath` TEXT, `method` TEXT NOT NULL, " +
                "`requestedAt` INTEGER NOT NULL, `completedAt` INTEGER, `outcome` TEXT NOT NULL, `error` TEXT, `kind` TEXT NOT NULL DEFAULT 'VERIFIED')",
        )
        db.execSQL(
            "INSERT INTO `deletion_log_new` (id, batchId, originalPath, trashPath, size, sha256, manifestId, manifestRelPath, method, requestedAt, completedAt, outcome, error, kind) " +
                "SELECT id, batchId, originalPath, trashPath, size, sha256, manifestId, manifestRelPath, method, requestedAt, completedAt, outcome, error, 'VERIFIED' FROM `deletion_log`",
        )
        db.execSQL("DROP TABLE `deletion_log`")
        db.execSQL("ALTER TABLE `deletion_log_new` RENAME TO `deletion_log`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_deletion_log_batchId` ON `deletion_log` (`batchId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_deletion_log_trashPath` ON `deletion_log` (`trashPath`)")
    }
}
