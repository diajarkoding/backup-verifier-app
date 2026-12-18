package com.diajarkoding.backupverifier.feature.trash

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import com.diajarkoding.backupverifier.core.data.db.DeletionLogEntity
import com.diajarkoding.backupverifier.core.data.delete.OperationLock
import com.diajarkoding.backupverifier.core.data.delete.PermanentConfirmation
import com.diajarkoding.backupverifier.core.data.delete.TrashRepository
import com.diajarkoding.backupverifier.core.data.delete.TrashResult
import com.diajarkoding.backupverifier.core.model.Format
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable data class TrashBatchUi(val batchId: String, val title: String, val folder: String, val summary: String)
@Immutable data class TrashUi(val countText: String = "", val busy: Boolean = false, val message: String? = null, val typed: String = "", val empty: Boolean = true, val canEmpty: Boolean = false)

@HiltViewModel
class TrashViewModel @Inject constructor(
    private val dao: DeleteDao,
    private val repo: TrashRepository,
    lock: OperationLock,
) : ViewModel() {
    private val local = MutableStateFlow(Triple(false, null as String?, ""))

    val state: StateFlow<TrashUi> = combine(dao.observeTrashCount(), local, lock.current) { c, l, op ->
        val busy = l.first || op != null
        TrashUi("${Format.count(c.n)} file · ${Format.bytes(c.bytes)} di sampah", busy, l.second, l.third, c.n == 0L, !busy && c.n > 0 && PermanentConfirmation.parse(l.third) != null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TrashUi())

    private val dateFmt = java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale.forLanguageTag("id-ID"))

    val items: Flow<PagingData<TrashBatchUi>> = Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) { dao.trashBatches() }.flow
        .map { p ->
            p.map {
                val folder = it.samplePath.substringBeforeLast('/', "").substringAfter("/storage/emulated/0/").ifEmpty { "(root penyimpanan)" }
                TrashBatchUi(it.batchId, dateFmt.format(java.util.Date(it.at)), folder, "${Format.count(it.n)} file · ${Format.bytes(it.bytes)}")
            }
        }.cachedIn(viewModelScope)

    fun restoreBatch(batchId: String) = launchOp { report("Pulihkan batch", repo.restore(dao.batchTrashRows(batchId))) }

    fun setTyped(t: String) = local.update { it.copy(third = t) }

    private fun report(prefix: String, r: TrashResult) = r.refused?.let { "Ditolak: $it" }
        ?: "$prefix: ${r.ok} berhasil, ${r.failed} gagal (lihat Riwayat untuk alasannya)."

    private fun launchOp(block: suspend () -> String) {
        if (local.value.first) return
        local.update { it.copy(first = true, second = null) }
        viewModelScope.launch {
            val msg = try { block() } catch (e: Exception) { "Gagal: ${e.message ?: e.javaClass.simpleName}" }
            local.update { it.copy(first = false, second = msg) }
        }
    }

    fun restore(id: Long) = launchOp {
        val row: DeletionLogEntity = dao.log(id) ?: return@launchOp "Entri tidak ditemukan."
        report("Pulihkan", repo.restore(listOf(row)))
    }

    fun restoreAll() = launchOp { report("Pulihkan semua", repo.restoreAll()) }

    fun emptyTrash() = launchOp {
        val conf = PermanentConfirmation.parse(local.value.third) ?: return@launchOp "Ketik HAPUS persis untuk mengosongkan sampah."
        val r = repo.emptyTrash(conf)
        local.update { it.copy(third = "") }
        report("Kosongkan sampah", r)
    }
}
