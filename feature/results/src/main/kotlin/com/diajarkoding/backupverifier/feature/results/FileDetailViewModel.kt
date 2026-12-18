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
import dagger.hilt.android.lifecycle.HiltViewModel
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
    val steps: List<EvidenceStep>, val hash: String?, val hashedAtText: String?, val error: String?,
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
    val failed = f.status in setOf(FileStatus.MISMATCH, FileStatus.CHANGED_SINCE_HASH, FileStatus.UNREADABLE)
    val sizeMatched = f.status != FileStatus.NOT_IN_MANIFEST
    val pfDone = f.partialHash != null
    val fullDone = f.fullHash != null
    val steps = listOf(
        EvidenceStep(uiText(R.string.results_step1), if (sizeMatched) StepState.DONE else StepState.FAILED, uiText(if (sizeMatched) R.string.results_step1_ok else R.string.results_step1_fail), "${Format.bytes(f.size)} (${Format.count(f.size)} byte)"),
        EvidenceStep(uiText(R.string.results_step2), if (pfDone) StepState.DONE else StepState.PENDING, uiText(if (pfDone) R.string.results_step2_done else R.string.results_step_not_yet), f.partialHash?.groupedHex()),
        EvidenceStep(
            uiText(R.string.results_step3),
            when { fullDone && f.status == FileStatus.VERIFIED -> StepState.DONE; failed && fullDone -> StepState.FAILED; else -> StepState.PENDING },
            uiText(when { f.status == FileStatus.VERIFIED -> R.string.results_step3_ok; failed && fullDone -> R.string.results_step3_fail; else -> R.string.results_step_not_yet }),
            null,
        ),
    )
    return FileDetailUi(
        name = f.relPath.substringAfterLast('/').ifEmpty { f.relPath }, sizeText = Format.bytes(f.size), statusText = statusText, tone = tone,
        phonePath = f.relPath, backupPath = f.matchedRelPath,
        modifiedText = if (f.lastModified > 0) whenFmt().format(Instant.ofEpochMilli(f.lastModified)) else "-",
        steps = steps, hash = f.fullHash?.groupedHex(),
        hashedAtText = f.fullHashedAt?.let { whenFmt().format(Instant.ofEpochMilli(it)) }, error = f.error,
    )
}

@HiltViewModel
class FileDetailViewModel @Inject constructor(dao: ResultsDao, saved: SavedStateHandle) : ViewModel() {
    private val _state = MutableStateFlow<DetailState>(DetailState.Loading)
    val state: StateFlow<DetailState> = _state

    init {
        val id = saved.get<Long>("id") ?: -1L
        viewModelScope.launch {
            val f = dao.fileById(id)
            _state.value = if (f == null) DetailState.NotFound else DetailState.Ready(fileDetailUi(f))
        }
    }
}
