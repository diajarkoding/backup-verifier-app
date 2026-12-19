package com.diajarkoding.backupverifier

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltAndroidApp
class BackupVerifierApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var deleteDao: com.diajarkoding.backupverifier.core.data.db.DeleteDao

    override fun attachBaseContext(base: android.content.Context) = super.attachBaseContext(LocaleHelper.wrap(base))

    override fun onCreate() {
        super.onCreate()
        // Rekonsiliasi baris deletion_log PENDING saat startup (hanya membaca keadaan file dan menulis log; tidak menyentuh file).
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { com.diajarkoding.backupverifier.core.data.delete.Reconciler(deleteDao).run() }
        }
        // Hanya build debug: ColorOS menyaring log aplikasi, jadi stack crash ditulis ke berkas internal (dibaca lewat run-as).
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            val prev = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { t, e ->
                runCatching { java.io.File(filesDir, "last_crash.txt").writeText("thread=${t.name}\n" + e.stackTraceToString()) }
                prev?.uncaughtException(t, e)
            }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
