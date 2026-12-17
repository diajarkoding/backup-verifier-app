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
    fun db(@ApplicationContext ctx: Context): AppDb = Room.databaseBuilder(ctx, AppDb::class.java, "backup_verifier.db").build()

    @Provides fun manifestDao(db: AppDb): ManifestDao = db.manifestDao()
    @Provides fun scanDao(db: AppDb): ScanDao = db.scanDao()
}
