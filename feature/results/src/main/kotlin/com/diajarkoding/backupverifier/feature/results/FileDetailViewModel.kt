package com.diajarkoding.backupverifier.feature.results

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

@Immutable data class EvidenceStep(val title: String, val state: StepState, val stateText: String, val detail: String?)

@Immutable
data class FileDetailUi(
    val name: String, val sizeText: String, val statusText: String, val tone: Tone,
    val phonePath: String, val backupPath: String?, val modifiedText: String,
    val steps: List<EvidenceStep>, val hash: String?, val hashedAtText: String?, val error: String?,
)

sealed interface DetailState {
    data object Loading : DetailState
    data object NotFound : DetailState
    data class Ready(val ui: FileDetailUi) : DetailState
}

private val WHEN = DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", Locale.forLanguageTag("id-ID")).withZone(ZoneId.systemDefault())
private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
/** Hash dikelompokkan per 4 karakter agar mudah dibandingkan mata. */
fun ByteArray.groupedHex(): String = hex().chunked(4).joinToString(" ")

fun fileDetailUi(f: LocalFileEntity): FileDetailUi {
    val (statusText, tone) = when (f.status) {
        FileStatus.VERIFIED -> "Terverifikasi" to Tone.GREEN
        FileStatus.PROBABLE_MATCH, FileStatus.SIZE_MATCH -> "Kemungkinan cocok" to Tone.NEUTRAL
        FileStatus.NOT_IN_MANIFEST -> "Tidak ada di backup" to Tone.RED
        FileStatus.MISMATCH -> "Isi berbeda" to Tone.RED
        FileStatus.CHANGED_SINCE_HASH -> "Berubah setelah hash" to Tone.RED
        FileStatus.UNREADABLE -> "Tidak terbaca" to Tone.RED
        FileStatus.EXCLUDED -> "Dikecualikan" to Tone.NEUTRAL
    }
    val failed = f.status in setOf(FileStatus.MISMATCH, FileStatus.CHANGED_SINCE_HASH, FileStatus.UNREADABLE)
    val sizeMatched = f.status != FileStatus.NOT_IN_MANIFEST
    val pfDone = f.partialHash != null
    val fullDone = f.fullHash != null
    val steps = listOf(
        EvidenceStep("Tahap 1 · Ukuran", if (sizeMatched) StepState.DONE else StepState.FAILED, if (sizeMatched) "Cocok" else "Tidak ada ukuran sama di backup", "${Format.bytes(f.size)} (${Format.count(f.size)} byte)"),
        EvidenceStep("Tahap 2 · Sidik jari parsial", if (pfDone) StepState.DONE else StepState.PENDING, if (pfDone) "Dihitung" else "Belum", f.partialHash?.groupedHex()),
        EvidenceStep(
            "Tahap 3 · SHA-256 penuh",
            when { fullDone && f.status == FileStatus.VERIFIED -> StepState.DONE; failed && fullDone -> StepState.FAILED; else -> StepState.PENDING },
            when { f.status == FileStatus.VERIFIED -> "Cocok dengan backup"; failed && fullDone -> "Tidak cocok / berubah"; else -> "Belum" },
            null,
        ),
    )
    return FileDetailUi(
        name = f.relPath.substringAfterLast('/').ifEmpty { f.relPath }, sizeText = Format.bytes(f.size), statusText = statusText, tone = tone,
        phonePath = f.relPath, backupPath = f.matchedRelPath,
        modifiedText = if (f.lastModified > 0) WHEN.format(Instant.ofEpochMilli(f.lastModified)) else "-",
        steps = steps, hash = f.fullHash?.groupedHex(),
        hashedAtText = f.fullHashedAt?.let { WHEN.format(Instant.ofEpochMilli(it)) }, error = f.error,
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
