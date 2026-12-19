package com.diajarkoding.backupverifier.core.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.cancellation.CancellationException

@HiltWorker
class ScanWorker @AssistedInject constructor(
    @Assisted private val ctx: Context,
    @Assisted params: WorkerParameters,
    private val runner: ScanRunner,
    private val autoVerifier: AutoVerifier,
) : CoroutineWorker(ctx, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo = info()

    /**
     * Context Application dibungkus bahasa sekali saat proses mulai; kalau pengguna mengganti bahasa saat proses hidup (API < 33),
     * teks notifikasi tertinggal. Baca pilihan terbaru dari prefs "bv_locale" (ditulis LocaleHelper) setiap membuat notifikasi.
     */
    private fun localized(): Context {
        if (android.os.Build.VERSION.SDK_INT >= 33) return ctx
        val tag = ctx.getSharedPreferences("bv_locale", Context.MODE_PRIVATE).getString("tag", "").orEmpty()
        if (tag != "id" && tag != "en") return ctx
        val cfg = android.content.res.Configuration(ctx.resources.configuration)
        cfg.setLocales(android.os.LocaleList(java.util.Locale.forLanguageTag(tag)))
        return ctx.createConfigurationContext(cfg)
    }

    private fun info(): ForegroundInfo {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val lc = localized()
        nm.createNotificationChannel(NotificationChannel(CHANNEL, lc.getString(R.string.work_channel_scan), NotificationManager.IMPORTANCE_LOW))
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(lc.getString(R.string.work_notif_title))
            .setContentText(lc.getString(R.string.work_notif_text))
            .setOngoing(true).setOnlyAlertOnce(true).build()
        return ForegroundInfo(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    override suspend fun doWork(): Result {
        return try {
            setForeground(info())
            if (runner.run()) autoVerifier.runIfEnabled()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            Result.failure() // prasyarat tidak terpenuhi; pesan sudah di ScanStatusHolder
        }
    }

    companion object { const val CHANNEL = "scan"; const val NOTIF_ID = 1001; const val UNIQUE = "scan" }
}
