package com.diajarkoding.backupverifier.core.model

/**
 * Alasan terstruktur di balik status file, disimpan apa adanya di kolom `local_file.error` (tanpa migrasi).
 * Teks tampilan ada di resource UI (EN + ID), bukan di sini. Nilai kolom lama berupa teks bebas tetap tampil apa adanya.
 */
enum class ReasonCode {
    /** Tahap 1: tidak ada file seukuran di backup. */
    NO_SIZE,
    /** Tahap 2: ada file seukuran di backup, tetapi sidik jari parsial berbeda. */
    SAME_SIZE_DIFF_PARTIAL,
    /** File kecil (<= 48 KiB): SHA-256 penuh dihitung dan tidak ada di backup meski ukuran sama. */
    SAME_SIZE_DIFF_HASH,
    /** Tahap 3: SHA-256 penuh tidak ada di manifest (lolos sidik jari, isi berbeda). */
    FULL_HASH_NOT_FOUND,
    /** Diubah kurang dari 2 menit lalu; ditunda, bukan kegagalan. */
    DEFERRED_RECENT,
    /** Ukuran/waktu ubah berubah selama dibaca; hasil dibuang. */
    CHANGED_WHILE_READING,
    ZERO_BYTE,
    /** Berkas tidak ada/bukan file biasa saat diverifikasi. */
    NOT_REGULAR_FILE,
    /** Galat baca (IO/izin). */
    READ_ERROR,
    DIR_UNREADABLE,
    /** Manifest memakai partial_spec yang tidak dikenal; butuh SHA-256 penuh. */
    SPEC_UNKNOWN;

    companion object {
        /** Kolom `error`: "KODE" atau "KODE: detail teknis". null bila bukan kode (teks lama). */
        fun parse(raw: String?): Pair<ReasonCode, String?>? {
            if (raw == null) return null
            val head = raw.substringBefore(':').trim()
            val code = entries.firstOrNull { it.name == head } ?: return null
            return code to raw.substringAfter(':', "").trim().ifEmpty { null }
        }

        fun encode(code: ReasonCode, detail: String? = null): String = if (detail.isNullOrBlank()) code.name else "${code.name}: $detail"
    }
}
