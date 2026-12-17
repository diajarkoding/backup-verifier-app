package com.diajarkoding.backupverifier.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ManifestEntity::class, LocalFileEntity::class, DeletionLogEntity::class, ScanSessionEntity::class, DirStateEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun manifestDao(): ManifestDao
    abstract fun scanDao(): ScanDao
}
