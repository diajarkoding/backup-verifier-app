package com.diajarkoding.backupverifier.feature.delete

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    val undoing: Boolean = false, val undone: Boolean = false, val message: String? = null,
) {
    val okBytesText: String get() = Format.bytes(okBytes)
    val canUndo: Boolean get() = !permanent && ok > 0 && !undone && !undoing
}

fun summarize(batchId: String, method: DeleteMethod?, rows: List<com.diajarkoding.backupverifier.core.data.db.OutcomeAgg>): ResultUi {
    fun n(o: DeleteOutcome) = rows.firstOrNull { it.outcome == o }?.n ?: 0
    return ResultUi(
        loading = false, batchId = batchId, permanent = method == DeleteMethod.DELETE_PERMANENT,
        ok = n(DeleteOutcome.OK), okBytes = rows.firstOrNull { it.outcome == DeleteOutcome.OK }?.bytes ?: 0,
        skipped = n(DeleteOutcome.SKIPPED_CHANGED), failed = n(DeleteOutcome.FAILED), pending = n(DeleteOutcome.PENDING),
    )
}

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
            _state.update {
                it.copy(undoing = false, undone = r.refused == null && r.failed == 0,
                    message = r.refused?.let { m -> "Ditolak: $m" } ?: "Dipulihkan: ${r.ok} berhasil, ${r.failed} gagal. Lihat Riwayat untuk rinciannya.")
            }
        }
    }
}
