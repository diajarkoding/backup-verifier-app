package com.diajarkoding.backupverifier.core.model

/** Kartu ringkasan (prompt 4.11 layar 4) + EXCLUDED yang tidak ditampilkan sebagai kartu. Nama harus sama dengan CASE di ScanDao. */
enum class ResultCategory { READY, RECENT, PROBABLE, UNSAFE, EXCLUDED }

/** Alasan di layar "Belum aman" (FR-26). */
enum class UnsafeReason(val status: FileStatus, val csvCode: String) {
    NOT_IN_MANIFEST(FileStatus.NOT_IN_MANIFEST, "tidak_ada_di_backup"),
    MISMATCH(FileStatus.MISMATCH, "isi_berbeda"),
    CHANGED(FileStatus.CHANGED_SINCE_HASH, "berubah_setelah_hash"),
    UNREADABLE(FileStatus.UNREADABLE, "tidak_terbaca");

    companion object {
        fun of(status: FileStatus): UnsafeReason? = entries.firstOrNull { it.status == status }
    }
}

/** Filter baris untuk satu kategori. [minMtime] inklusif, [maxMtime] eksklusif. */
class CategoryFilter(val statuses: List<String>, val minMtime: Long, val maxMtime: Long)

object ResultRules {
    const val DAY_MS = 86_400_000L
    const val MAX_NEW_FILE_DAYS = 90
    const val DEFAULT_NEW_FILE_DAYS = 30

    fun cutoff(nowMs: Long, newFileDays: Int): Long = nowMs - newFileDays.coerceIn(0, MAX_NEW_FILE_DAYS) * DAY_MS

    /**
     * Kategori satu file. `VERIFIED` dengan lastModified < cutoff = READY; >= cutoff = RECENT (masih baru, boleh dihapus
     * tapi dipisah). Hanya VERIFIED yang bisa READY/RECENT: PROBABLE_MATCH tidak pernah dianggap siap hapus.
     */
    fun categoryOf(status: FileStatus, lastModified: Long, cutoff: Long): ResultCategory = when (status) {
        FileStatus.VERIFIED -> if (lastModified < cutoff) ResultCategory.READY else ResultCategory.RECENT
        FileStatus.PROBABLE_MATCH, FileStatus.SIZE_MATCH -> ResultCategory.PROBABLE
        FileStatus.NOT_IN_MANIFEST, FileStatus.MISMATCH, FileStatus.CHANGED_SINCE_HASH, FileStatus.UNREADABLE -> ResultCategory.UNSAFE
        FileStatus.EXCLUDED -> ResultCategory.EXCLUDED
    }

    fun filterFor(cat: ResultCategory, cutoff: Long): CategoryFilter = when (cat) {
        ResultCategory.READY -> CategoryFilter(listOf("VERIFIED"), Long.MIN_VALUE, cutoff)
        ResultCategory.RECENT -> CategoryFilter(listOf("VERIFIED"), cutoff, Long.MAX_VALUE)
        ResultCategory.PROBABLE -> CategoryFilter(listOf("PROBABLE_MATCH", "SIZE_MATCH"), Long.MIN_VALUE, Long.MAX_VALUE)
        ResultCategory.UNSAFE -> CategoryFilter(listOf("NOT_IN_MANIFEST", "MISMATCH", "CHANGED_SINCE_HASH", "UNREADABLE"), Long.MIN_VALUE, Long.MAX_VALUE)
        ResultCategory.EXCLUDED -> CategoryFilter(listOf("EXCLUDED"), Long.MIN_VALUE, Long.MAX_VALUE)
    }
}

object Csv {
    /** RFC 4180: kutip bila ada koma, kutip, atau baris baru; kutip digandakan. */
    fun field(s: String?): String {
        val v = s ?: ""
        return if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    fun row(vararg f: String?): String = f.joinToString(",") { field(it) } + "\r\n"
}
