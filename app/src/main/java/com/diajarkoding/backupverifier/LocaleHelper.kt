package com.diajarkoding.backupverifier

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Bahasa app: "" = ikut sistem, "id", atau "en". Tanpa AppCompat.
 * API 33+: LocaleManager (tersimpan sistem, tampil di Setelan > Bahasa app, activity dibuat ulang otomatis).
 * API 29-32: pilihan disimpan SINKRON di SharedPreferences (harus diketahui sebelum frame pertama), dipasang lewat
 * attachBaseContext di Application dan Activity, lalu recreate().
 */
object LocaleHelper {
    const val SYSTEM = ""
    const val ID = "id"
    const val EN = "en"
    private const val PREFS = "bv_locale"
    private const val KEY = "tag"

    /** Tag valid -> Locale; "" atau tak dikenal -> null (ikut sistem). */
    fun localeOf(tag: String): Locale? = when (tag) {
        ID, EN -> Locale.forLanguageTag(tag)
        else -> null
    }

    fun current(ctx: Context): String =
        if (Build.VERSION.SDK_INT >= 33) {
            val l = ctx.getSystemService(android.app.LocaleManager::class.java).applicationLocales
            if (l.isEmpty) SYSTEM else l[0].language.let { if (it == "in") ID else it }.takeIf { it == ID || it == EN } ?: SYSTEM
        } else ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, SYSTEM).orEmpty()

    /** Dipakai di attachBaseContext (hanya API < 33; di 33+ sistem yang mengurus). */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val loc = localeOf(current(base)) ?: return base
        Locale.setDefault(loc) // Format (angka) membaca Locale.getDefault()
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocales(LocaleList(loc))
        return base.createConfigurationContext(cfg)
    }

    fun apply(activity: Activity, tag: String) {
        if (Build.VERSION.SDK_INT >= 33) {
            val lm = activity.getSystemService(android.app.LocaleManager::class.java)
            lm.applicationLocales = localeOf(tag)?.let { LocaleList(it) } ?: LocaleList.getEmptyLocaleList()
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()
            if (tag == SYSTEM) Locale.setDefault(android.content.res.Resources.getSystem().configuration.locales[0]) // kembali ke bahasa perangkat
            activity.recreate()
        }
    }

    fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
