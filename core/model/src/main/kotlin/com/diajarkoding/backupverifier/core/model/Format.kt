package com.diajarkoding.backupverifier.core.model

import java.util.Locale

/** Format angka untuk UI. Dipanggil dari mapper/ViewModel, bukan dari composable. Satuan desimal: 1 MB = 10^6 byte. */
object Format {
    private val ID = Locale.forLanguageTag("id-ID")

    fun bytes(b: Long): String = when {
        b >= 1_000_000_000L -> String.format(ID, "%.2f GB", b / 1e9)
        b >= 1_000_000L -> String.format(ID, "%.1f MB", b / 1e6)
        b >= 1_000L -> String.format(ID, "%.0f KB", b / 1e3)
        else -> "$b B"
    }

    fun count(n: Long): String = String.format(ID, "%,d", n)
    fun speed(mbps: Double): String = String.format(ID, "%.1f MB/s", mbps)
    fun fileRate(perSec: Double): String = String.format(ID, "%,.0f file/dtk", perSec)
}
