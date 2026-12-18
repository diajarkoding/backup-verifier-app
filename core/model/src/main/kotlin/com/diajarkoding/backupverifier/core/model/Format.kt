package com.diajarkoding.backupverifier.core.model

import java.util.Locale

/** Format angka untuk UI. Dipanggil dari mapper/ViewModel, bukan dari composable. Satuan desimal: 1 MB = 10^6 byte. */
object Format {
    /** Mengikuti locale perangkat (id: "5,0 MB", en: "5.0 MB"). Dibaca tiap panggilan agar ikut perubahan bahasa. */
    private val ID: Locale get() = Locale.getDefault()

    fun bytes(b: Long): String = when {
        b >= 1_000_000_000L -> String.format(ID, "%.2f GB", b / 1e9)
        b >= 1_000_000L -> String.format(ID, "%.1f MB", b / 1e6)
        b >= 1_000L -> String.format(ID, "%.0f KB", b / 1e3)
        else -> "$b B"
    }

    fun count(n: Long): String = String.format(ID, "%,d", n)
    fun speed(mbps: Double): String = String.format(ID, "%.1f MB/s", mbps)
    /** Angka saja; satuan ("file/dtk", "files/s") ada di resource modul pemakai. */
    fun rate(perSec: Double): String = String.format(ID, "%,.0f", perSec)
}
