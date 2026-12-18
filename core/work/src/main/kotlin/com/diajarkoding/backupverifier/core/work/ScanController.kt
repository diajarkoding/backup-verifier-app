package com.diajarkoding.backupverifier.core.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScanController @Inject constructor(@ApplicationContext private val ctx: Context, private val runner: ScanRunner) {
    private val wm get() = WorkManager.getInstance(ctx)

    fun precondition(): ScanErrorKind? = runner.precondition()
    fun legacyBlocked(): Boolean = runner.legacyBlocked()

    /** Mulai atau lanjutkan. Unique work KEEP: tidak pernah dua scan bersamaan. */
    fun start() {
        val req = OneTimeWorkRequestBuilder<ScanWorker>()
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build()) // tanpa setRequiresCharging
            .build()
        wm.enqueueUniqueWork(ScanWorker.UNIQUE, ExistingWorkPolicy.KEEP, req)
    }

    /** Jeda: batalkan worker; checkpoint tersimpan, lanjut dengan [start]. */
    fun pause() { wm.cancelUniqueWork(ScanWorker.UNIQUE) }
}
