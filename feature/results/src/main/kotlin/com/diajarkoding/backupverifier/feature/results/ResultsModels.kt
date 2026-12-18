package com.diajarkoding.backupverifier.feature.results

import androidx.compose.runtime.Immutable
import com.diajarkoding.backupverifier.core.data.db.FolderRow
import com.diajarkoding.backupverifier.core.data.db.StatusAgeCount
import com.diajarkoding.backupverifier.core.model.Format
import com.diajarkoding.backupverifier.core.model.ResultCategory
import com.diajarkoding.backupverifier.core.model.ResultRules
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

enum class Tone { GREEN, YELLOW, NEUTRAL, RED }

@Immutable data class CardUi(val category: ResultCategory, val title: String, val filesText: String, val bytesText: String, val note: String, val tone: Tone)

@Immutable data class SummaryUi(
    val cards: ImmutableList<CardUi> = persistentListOf(),
    val excludedText: String? = null,
    val newFileDays: Int = ResultRules.DEFAULT_NEW_FILE_DAYS,
    val banner: String? = null,
    /** Ringkasan manifest/scan untuk header (diisi ResultsViewModel; buildSummary tidak tahu manifest). */
    val manifestLabel: String? = null,
    val manifestAgeDays: Long = 0,
    val manifestBlocked: Boolean = false,
    val scanText: String? = null,
    val noScanYet: Boolean = false,
    val readyBytes: Long = 0,
    val totalBytes: Long = 0,
    /** Kandidat tahap 3 (siap + kemungkinan cocok) untuk label tombol verifikasi. */
    val verifyCount: Long = 0,
)

@Immutable data class ChipUi(val text: String, val tone: Tone)
@Immutable data class FolderUi(val key: String, val title: String, val totalText: String, val chips: ImmutableList<ChipUi>)
@Immutable data class UnsafeItemUi(val id: Long, val path: String, val detail: String, val flag: String?)

/** Total per kategori. Satu-satunya tempat status -> kategori adalah ResultRules.categoryOf. */
data class CategoryTotal(val files: Long = 0, val bytes: Long = 0)

fun totalsByCategory(rows: List<StatusAgeCount>, cutoff: Long): Map<ResultCategory, CategoryTotal> {
    val m = HashMap<ResultCategory, CategoryTotal>()
    for (r in rows) {
        val mtime = if (r.isRecent == 1) cutoff else cutoff - 1 // cukup untuk menentukan sisi batas
        val c = ResultRules.categoryOf(r.status, mtime, cutoff)
        val t = m[c] ?: CategoryTotal()
        m[c] = CategoryTotal(t.files + r.n, t.bytes + r.bytes)
    }
    return m
}

fun buildSummary(rows: List<StatusAgeCount>, cutoff: Long, days: Int, banner: String?): SummaryUi {
    val t = totalsByCategory(rows, cutoff)
    fun card(c: ResultCategory, title: String, note: String, tone: Tone): CardUi {
        val x = t[c] ?: CategoryTotal()
        return CardUi(c, title, "${Format.count(x.files)} file", Format.bytes(x.bytes), note, tone)
    }
    val ex = t[ResultCategory.EXCLUDED]?.files ?: 0
    return SummaryUi(
        cards = persistentListOf(
            card(ResultCategory.READY, "Siap dihapus", "Hash penuh cocok dengan backup dan file sudah lebih lama dari $days hari.", Tone.GREEN),
            card(ResultCategory.RECENT, "Sudah terbackup, masih baru (< $days hari)", "Hash penuh cocok, tapi file masih baru. Ditampilkan terpisah.", Tone.YELLOW),
            card(ResultCategory.PROBABLE, "Kemungkinan cocok, belum diverifikasi penuh", "BELUM aman dihapus. Perlu verifikasi penuh (tahap 3) lebih dulu.", Tone.NEUTRAL),
            card(ResultCategory.UNSAFE, "Belum aman", "Tidak ada di backup, isi berbeda, berubah, atau tidak terbaca.", Tone.RED),
        ),
        readyBytes = t[ResultCategory.READY]?.bytes ?: 0,
        totalBytes = t.filterKeys { it != ResultCategory.EXCLUDED }.values.sumOf { it.bytes },
        verifyCount = (t[ResultCategory.READY]?.files ?: 0) + (t[ResultCategory.PROBABLE]?.files ?: 0),
        excludedText = if (ex > 0) "${Format.count(ex)} file 0 byte diabaikan." else null,
        newFileDays = days,
        banner = banner,
    )
}

fun folderUi(r: FolderRow): FolderUi {
    val chips = buildList {
        if (r.readyFiles > 0) add(ChipUi("Siap ${Format.count(r.readyFiles)} · ${Format.bytes(r.readyBytes)}", Tone.GREEN))
        if (r.recentFiles > 0) add(ChipUi("Baru ${Format.count(r.recentFiles)} · ${Format.bytes(r.recentBytes)}", Tone.YELLOW))
        if (r.probableFiles > 0) add(ChipUi("Kemungkinan ${Format.count(r.probableFiles)} · ${Format.bytes(r.probableBytes)}", Tone.NEUTRAL))
        if (r.unsafeFiles > 0) add(ChipUi("Belum aman ${Format.count(r.unsafeFiles)} · ${Format.bytes(r.unsafeBytes)}", Tone.RED))
    }
    return FolderUi(
        key = r.folder,
        title = r.folder.ifEmpty { "(root penyimpanan)" },
        totalText = "${Format.count(r.totalFiles)} file · ${Format.bytes(r.totalBytes)}",
        chips = chips.toImmutableList(),
    )
}

private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("id-ID")).withZone(ZoneId.systemDefault())

fun unsafeItemUi(id: Long, relPath: String, size: Long, lastModified: Long, flag: String?) = UnsafeItemUi(
    id = id, path = relPath.ifEmpty { "(root penyimpanan)" },
    detail = if (lastModified > 0) "${Format.bytes(size)} · diubah ${DATE.format(Instant.ofEpochMilli(lastModified))}" else Format.bytes(size),
    flag = flag,
)
