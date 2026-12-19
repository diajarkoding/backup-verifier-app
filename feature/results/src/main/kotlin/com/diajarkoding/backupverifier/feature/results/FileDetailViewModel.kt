package com.diajarkoding.backupverifier.feature.results

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.asUiText
import com.diajarkoding.backupverifier.core.designsystem.uiFiles
import com.diajarkoding.backupverifier.core.designsystem.uiPlural
import com.diajarkoding.backupverifier.core.designsystem.uiText
import com.diajarkoding.backupverifier.core.data.db.LocalFileEntity
import com.diajarkoding.backupverifier.core.data.db.ResultsDao
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.model.Format
import com.diajarkoding.backupverifier.core.model.ReasonCode
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class StepState { DONE, PENDING, FAILED }

@Immutable data class EvidenceStep(val title: UiText, val state: StepState, val stateText: UiText, val detail: String?)

@Immutable
data class FileDetailUi(
    val name: String, val sizeText: String, val statusText: UiText, val tone: Tone,
    val phonePath: String, val backupPath: String?, val modifiedText: String,
    val steps: List<EvidenceStep>, val hash: String?, val hashedAtText: String?,
    /** Penjelasan status (alasan atau catatan); null bila tidak ada. */
    val note: UiText? = null, val noteTone: Tone = Tone.NEUTRAL,
    /** Jumlah salinan identik di backup (dihitung malas); null = belum/tidak diketahui. */
    val copiesText: UiText? = null,
    /** Path absolut di HP (untuk pratinjau dan buka dengan app lain). */
    val absPath: String = "",
)

sealed interface DetailState {
    data object Loading : DetailState
    data object NotFound : DetailState
    data class Ready(val ui: FileDetailUi) : DetailState
}

private fun whenFmt() = DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", Locale.getDefault()).withZone(ZoneId.systemDefault())
private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
/** Hash dikelompokkan per 4 karakter agar mudah dibandingkan mata. */
fun ByteArray.groupedHex(): String = hex().chunked(4).joinToString(" ")

fun fileDetailUi(f: LocalFileEntity): FileDetailUi {
    val (statusText, tone) = when (f.status) {
        FileStatus.VERIFIED -> uiText(R.string.results_st_verified) to Tone.GREEN
        FileStatus.PROBABLE_MATCH, FileStatus.SIZE_MATCH -> uiText(R.string.results_st_probable) to Tone.NEUTRAL
        FileStatus.NOT_IN_MANIFEST -> uiText(R.string.results_reason_not_in_manifest) to Tone.RED
        FileStatus.MISMATCH -> uiText(R.string.results_reason_mismatch) to Tone.RED
        FileStatus.CHANGED_SINCE_HASH -> uiText(R.string.results_reason_changed) to Tone.RED
        FileStatus.UNREADABLE -> uiText(R.string.results_reason_unreadable) to Tone.RED
        FileStatus.EXCLUDED -> uiText(R.string.results_st_excluded) to Tone.NEUTRAL
    }
    val reason = ReasonCode.parse(f.error)
    val code = reason?.first
    val failed = f.status in setOf(FileStatus.MISMATCH, FileStatus.CHANGED_SINCE_HASH, FileStatus.UNREADABLE)
    val pfDone = f.partialHash != null
    val fullDone = f.fullHash != null
    // Tahap 1 lolos bila ukuran ada di backup: semua status selain NOT_IN_MANIFEST, atau NOT_IN_MANIFEST yang sudah sampai tahap 2.
    val sizeMatched = f.status != FileStatus.NOT_IN_MANIFEST || pfDone
    val step2Failed = code == ReasonCode.SAME_SIZE_DIFF_PARTIAL
    val step3Failed = fullDone && f.status != FileStatus.VERIFIED
    val probable = f.status == FileStatus.PROBABLE_MATCH
    val steps = listOf(
        EvidenceStep(uiText(R.string.results_step1), if (sizeMatched) StepState.DONE else StepState.FAILED, uiText(if (sizeMatched) R.string.results_step1_ok else R.string.results_step1_fail), "${Format.bytes(f.size)} (${Format.count(f.size)} byte)"),
        EvidenceStep(
            uiText(R.string.results_step2),
            when { step2Failed -> StepState.FAILED; pfDone -> StepState.DONE; else -> StepState.PENDING },
            uiText(when { step2Failed -> R.string.results_step2_fail; probable -> R.string.results_step2_probable; pfDone -> R.string.results_step2_done; else -> R.string.results_step_not_yet }),
            f.partialHash?.groupedHex(),
        ),
        EvidenceStep(
            uiText(R.string.results_step3),
            when { fullDone && f.status == FileStatus.VERIFIED -> StepState.DONE; step3Failed || (failed && fullDone) -> StepState.FAILED; else -> StepState.PENDING },
            uiText(when { f.status == FileStatus.VERIFIED -> R.string.results_step3_ok; step3Failed -> R.string.results_step3_fail; else -> R.string.results_step_not_yet }),
            null,
        ),
    )
    val (note, noteTone) = when {
        code != null -> reasonText(code, reason.second) to (if (code == ReasonCode.DEFERRED_RECENT) Tone.NEUTRAL else Tone.RED)
        probable -> uiText(R.string.results_note_probable) to Tone.NEUTRAL
        !f.error.isNullOrBlank() -> f.error!!.asUiText() to Tone.RED // teks lama (sebelum kode alasan)
        else -> null to Tone.NEUTRAL
    }
    return FileDetailUi(
        name = f.relPath.substringAfterLast('/').ifEmpty { f.relPath }, sizeText = Format.bytes(f.size), statusText = statusText, tone = tone,
        phonePath = f.relPath, backupPath = f.matchedRelPath,
        modifiedText = if (f.lastModified > 0) whenFmt().format(Instant.ofEpochMilli(f.lastModified)) else "-",
        steps = steps, hash = f.fullHash?.groupedHex(),
        hashedAtText = f.fullHashedAt?.let { whenFmt().format(Instant.ofEpochMilli(it)) }, note = note, noteTone = noteTone, absPath = f.path,
    )
}

@HiltViewModel
class FileDetailViewModel @Inject constructor(dao: ResultsDao, manifests: ManifestRepository, saved: SavedStateHandle) : ViewModel() {
    private val _state = MutableStateFlow<DetailState>(DetailState.Loading)
    val state: StateFlow<DetailState> = _state

    private val _preview = MutableStateFlow<PreviewState>(PreviewState.Loading)
    val preview: StateFlow<PreviewState> = _preview
    private var previewFile: java.io.File? = null
    private var previewKind = PreviewKind.NONE

    private fun startPreview(path: String) {
        val file = java.io.File(path)
        previewFile = file
        previewKind = PreviewRules.kindOf(path)
        if (previewKind == PreviewKind.NONE || !file.isFile) { _preview.value = PreviewState.Unavailable; return }
        loadPreview(0)
    }

    private fun loadPreview(page: Int) {
        val file = previewFile ?: return
        viewModelScope.launch { _preview.value = withContext(Dispatchers.IO) { PreviewLoader.load(file, previewKind, page) } }
    }

    /** Halaman PDF sebelumnya/berikutnya. */
    fun pdfStep(delta: Int) { (_preview.value as? PreviewState.Pdf)?.let { loadPreview(it.page + delta) } }

    init {
        val id = saved.get<Long>("id") ?: -1L
        viewModelScope.launch {
            val f = dao.fileById(id)
            if (f == null) { _state.value = DetailState.NotFound; return@launch }
            val ui = fileDetailUi(f)
            _state.value = DetailState.Ready(ui)
            startPreview(f.path)
            // Jumlah salinan di backup dihitung malas (satu kueri berindeks); gagal buka manifest = tidak ditampilkan.
            val n = withContext(Dispatchers.IO) {
                runCatching {
                    if (f.matchedRelPath == null) null else manifests.openActiveReader()?.use { r ->
                        when {
                            f.fullHash != null && f.status == FileStatus.VERIFIED -> r.countByFull(f.size, f.fullHash!!)
                            f.partialHash != null -> r.countByPartial(f.size, f.partialHash!!)
                            else -> null
                        }
                    }
                }.getOrNull()
            }
            if (n != null && n > 0) _state.value = DetailState.Ready(ui.copy(copiesText = if (n == 1) uiText(R.string.results_detail_copies_one) else uiText(R.string.results_detail_copies, n)))
        }
    }
}

fun reasonText(code: ReasonCode, detail: String?): UiText = when (code) {
    ReasonCode.NO_SIZE -> uiText(R.string.results_why_no_size)
    ReasonCode.SAME_SIZE_DIFF_PARTIAL -> uiText(R.string.results_why_same_size_diff_partial)
    ReasonCode.SAME_SIZE_DIFF_HASH -> uiText(R.string.results_why_same_size_diff_hash)
    ReasonCode.FULL_HASH_NOT_FOUND -> uiText(R.string.results_why_full_hash_not_found)
    ReasonCode.DEFERRED_RECENT -> uiText(R.string.results_why_deferred_recent)
    ReasonCode.CHANGED_WHILE_READING -> uiText(R.string.results_why_changed_while_reading)
    ReasonCode.ZERO_BYTE -> uiText(R.string.results_why_zero_byte)
    ReasonCode.NOT_REGULAR_FILE -> uiText(R.string.results_why_not_regular_file)
    ReasonCode.READ_ERROR -> uiText(R.string.results_why_read_error, detail ?: "-")
    ReasonCode.DIR_UNREADABLE -> uiText(R.string.results_why_dir_unreadable, detail ?: "-")
    ReasonCode.SPEC_UNKNOWN -> uiText(R.string.results_why_spec_unknown)
}
