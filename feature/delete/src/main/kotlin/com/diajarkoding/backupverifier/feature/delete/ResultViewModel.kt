package com.diajarkoding.backupverifier.feature.delete

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.asUiText
import com.diajarkoding.backupverifier.core.designsystem.uiFiles
import com.diajarkoding.backupverifier.core.designsystem.uiPlural
import com.diajarkoding.backupverifier.core.designsystem.uiText
import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import com.diajarkoding.backupverifier.core.data.delete.TrashRepository
import com.diajarkoding.backupverifier.core.model.DeleteMethod
import com.diajarkoding.backupverifier.core.model.DeleteOutcome
import com.diajarkoding.backupverifier.core.model.Format
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ResultUi(
    val loading: Boolean = true, val batchId: String = "", val permanent: Boolean = false,
    val ok: Long = 0, val okBytes: Long = 0, val skipped: Long = 0, val failed: Long = 0, val pending: Long = 0,
    val undoing: Boolean = false, val undone: Boolean = false, val message: UiText? = null,
    /** Sisa file batch ini yang masih di Sampah; -1 = belum dihitung ulang. */
    val inTrash: Long = -1,
) {
    val okBytesText: String get() = Format.bytes(okBytes)
    val canUndo: Boolean get() = !permanent && ok > 0 && !undone && !undoing && inTrash != 0L
}

fun summarize(batchId: String, method: DeleteMethod?, rows: List<com.diajarkoding.backupverifier.core.data.db.OutcomeAgg>): ResultUi {
    fun n(o: DeleteOutcome) = rows.firstOrNull { it.outcome == o }?.n ?: 0
    return ResultUi(
        loading = false, batchId = batchId, permanent = method == DeleteMethod.DELETE_PERMANENT,
        ok = n(DeleteOutcome.OK), okBytes = rows.firstOrNull { it.outcome == DeleteOutcome.OK }?.bytes ?: 0,
        skipped = n(DeleteOutcome.SKIPPED_CHANGED), failed = n(DeleteOutcome.FAILED), pending = n(DeleteOutcome.PENDING),
    )
}

/** Hasil URUNGKAN dihitung dari sisa isi Sampah, bukan dari angka hasil pemulihan saja (pemulihan parsial tetap bisa diulang). */
fun ResultUi.afterUndo(remaining: Long, ok: Int, failed: Int, refused: String?): ResultUi = copy(
    undoing = false, inTrash = remaining, undone = refused == null && failed == 0 && remaining == 0L,
    message = refused?.let { uiText(R.string.delete_refused, it) }
        ?: uiText(R.string.delete_restored, ok, failed, if (remaining > 0) uiText(R.string.delete_restored_remaining, uiFiles(remaining)) else uiText(R.string.delete_restored_see_log)),
)

@HiltViewModel
class ResultViewModel @Inject constructor(private val dao: DeleteDao, private val trash: TrashRepository, saved: SavedStateHandle) : ViewModel() {
    private val batch = saved.get<String>("batch").orEmpty()
    private val _state = MutableStateFlow(ResultUi(batchId = batch))
    val state: StateFlow<ResultUi> = _state

    init { viewModelScope.launch { _state.value = summarize(batch, dao.batchMethod(batch), dao.batchSummary(batch)) } }

    /** URUNGKAN: pulihkan semua file batch ini yang masih ada di Sampah ke path asalnya. */
    fun undo() {
        if (!_state.value.canUndo) return
        _state.update { it.copy(undoing = true, message = null) }
        viewModelScope.launch {
            val r = trash.restore(dao.batchTrashRows(batch))
            val remaining = dao.batchTrashRows(batch).size.toLong()
            _state.update { it.afterUndo(remaining, r.ok, r.failed, r.refused) }
        }
    }
}
