package com.diajarkoding.backupverifier.feature.results

import androidx.compose.runtime.Immutable
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.asUiText
import com.diajarkoding.backupverifier.core.designsystem.uiFiles
import com.diajarkoding.backupverifier.core.designsystem.uiPlural
import com.diajarkoding.backupverifier.core.designsystem.uiText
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

@Immutable data class CardUi(val category: ResultCategory, val title: UiText, val filesText: UiText, val bytesText: String, val note: UiText, val tone: Tone)

@Immutable data class SummaryUi(
    val cards: ImmutableList<CardUi> = persistentListOf(),
    val excludedText: UiText? = null,
    val newFileDays: Int = ResultRules.DEFAULT_NEW_FILE_DAYS,
    val banner: UiText? = null,
    /** Ringkasan manifest/scan untuk header (diisi ResultsViewModel; buildSummary tidak tahu manifest). */
    val manifestLabel: String? = null,
    val manifestAgeDays: Long = 0,
    val manifestBlocked: Boolean = false,
    val scanText: UiText? = null,
    val noScanYet: Boolean = false,
    val readyBytes: Long = 0,
    val totalBytes: Long = 0,
    /** Kandidat tahap 3 (siap + kemungkinan cocok) untuk label tombol verifikasi. */
    val verifyCount: Long = 0,
)

@Immutable data class ChipUi(val text: UiText, val tone: Tone)
@Immutable data class FolderUi(val key: String, val title: UiText, val totalText: UiText, val chips: ImmutableList<ChipUi>)
@Immutable data class CatFolderUi(val key: String, val title: UiText, val detail: UiText)
@Immutable data class UnsafeItemUi(val id: Long, val path: UiText, val detail: UiText, val flag: UiText?)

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

fun buildSummary(rows: List<StatusAgeCount>, cutoff: Long, days: Int, banner: UiText?): SummaryUi {
    val t = totalsByCategory(rows, cutoff)
    fun card(c: ResultCategory, title: UiText, note: UiText, tone: Tone): CardUi {
        val x = t[c] ?: CategoryTotal()
        return CardUi(c, title, uiFiles(x.files), Format.bytes(x.bytes), note, tone)
    }
    val ex = t[ResultCategory.EXCLUDED]?.files ?: 0
    return SummaryUi(
        cards = persistentListOf(
            card(ResultCategory.READY, uiText(R.string.results_card_ready), uiPlural(R.plurals.results_card_ready_note, days, days), Tone.GREEN),
            card(ResultCategory.RECENT, uiPlural(R.plurals.results_card_recent, days, days), uiText(R.string.results_card_recent_note), Tone.YELLOW),
            card(ResultCategory.PROBABLE, uiText(R.string.results_card_probable), uiText(R.string.results_card_probable_note), Tone.NEUTRAL),
            card(ResultCategory.UNSAFE, uiText(R.string.results_card_unsafe), uiText(R.string.results_card_unsafe_note), Tone.RED),
        ),
        readyBytes = t[ResultCategory.READY]?.bytes ?: 0,
        totalBytes = t.filterKeys { it != ResultCategory.EXCLUDED }.values.sumOf { it.bytes },
        verifyCount = (t[ResultCategory.READY]?.files ?: 0) + (t[ResultCategory.PROBABLE]?.files ?: 0),
        excludedText = if (ex > 0) uiPlural(R.plurals.results_excluded, ex.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(), Format.count(ex)) else null,
        newFileDays = days,
        banner = banner,
    )
}

fun folderUi(r: FolderRow): FolderUi {
    val chips = buildList {
        if (r.readyFiles > 0) add(ChipUi(uiText(R.string.results_chip_ready, Format.count(r.readyFiles), Format.bytes(r.readyBytes)), Tone.GREEN))
        if (r.recentFiles > 0) add(ChipUi(uiText(R.string.results_chip_recent, Format.count(r.recentFiles), Format.bytes(r.recentBytes)), Tone.YELLOW))
        if (r.probableFiles > 0) add(ChipUi(uiText(R.string.results_chip_probable, Format.count(r.probableFiles), Format.bytes(r.probableBytes)), Tone.NEUTRAL))
        if (r.unsafeFiles > 0) add(ChipUi(uiText(R.string.results_chip_unsafe, Format.count(r.unsafeFiles), Format.bytes(r.unsafeBytes)), Tone.RED))
    }
    return FolderUi(
        key = r.folder,
        title = if (r.folder.isEmpty()) uiText(R.string.results_root) else r.folder.asUiText(),
        totalText = uiText(R.string.results_folder_total, uiFiles(r.totalFiles), Format.bytes(r.totalBytes)),
        chips = chips.toImmutableList(),
    )
}

private fun dateFmt() = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()).withZone(ZoneId.systemDefault())

fun unsafeItemUi(id: Long, relPath: String, size: Long, lastModified: Long, flag: UiText?) = UnsafeItemUi(
    id = id, path = if (relPath.isEmpty()) uiText(R.string.results_root) else relPath.asUiText(),
    detail = if (lastModified > 0) uiText(R.string.results_unsafe_detail, Format.bytes(size), dateFmt().format(Instant.ofEpochMilli(lastModified))) else Format.bytes(size).asUiText(),
    flag = flag,
)

fun catFolderUi(r: com.diajarkoding.backupverifier.core.data.db.CategoryFolderRow) = CatFolderUi(
    key = r.folder,
    title = if (r.folder.isEmpty()) uiText(R.string.results_root) else r.folder.asUiText(),
    detail = uiText(R.string.results_folder_total, uiFiles(r.n), Format.bytes(r.bytes)),
)
