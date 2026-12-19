package com.diajarkoding.backupverifier.core.data

import android.content.Context
import androidx.room.Room
import com.diajarkoding.backupverifier.core.data.db.AppDb
import com.diajarkoding.backupverifier.core.data.db.ManifestDao
import com.diajarkoding.backupverifier.core.data.db.ScanDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton
    fun settingsStore(@ApplicationContext ctx: Context): androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> =
        androidx.datastore.preferences.core.PreferenceDataStoreFactory.create { java.io.File(ctx.filesDir, "datastore/settings.preferences_pb") }

    @Provides @Singleton
    fun db(@ApplicationContext ctx: Context): AppDb = Room.databaseBuilder(ctx, AppDb::class.java, "backup_verifier.db").addMigrations(com.diajarkoding.backupverifier.core.data.db.MIGRATION_1_2, com.diajarkoding.backupverifier.core.data.db.MIGRATION_2_3, com.diajarkoding.backupverifier.core.data.db.MIGRATION_3_4).build()

    @Provides fun manifestDao(db: AppDb): ManifestDao = db.manifestDao()
    @Provides fun resultsDao(db: AppDb): com.diajarkoding.backupverifier.core.data.db.ResultsDao = db.resultsDao()
    @Provides fun deleteDao(db: AppDb): com.diajarkoding.backupverifier.core.data.db.DeleteDao = db.deleteDao()
    @Provides fun scanDao(db: AppDb): ScanDao = db.scanDao()
}
