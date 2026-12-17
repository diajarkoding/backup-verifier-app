package com.diajarkoding.backupverifier.core.data.delete

import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DeleteModule {
    @Provides @Singleton fun paths(d: DefaultStoragePaths): StoragePaths = d.paths
    @Provides fun notifier(n: AndroidMediaNotifier): MediaNotifier = n

    @Provides @Singleton
    fun executor(dao: DeleteDao, paths: StoragePaths, n: MediaNotifier, lock: OperationLock) = DeleteExecutor(dao, paths, n, lock)

    @Provides @Singleton
    fun trash(dao: DeleteDao, paths: StoragePaths, n: MediaNotifier, lock: OperationLock) = TrashRepository(dao, paths, n, lock)
}
