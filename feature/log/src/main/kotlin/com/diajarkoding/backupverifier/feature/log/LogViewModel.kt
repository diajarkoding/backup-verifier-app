package com.diajarkoding.backupverifier.feature.log

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import androidx.paging.insertSeparators
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import com.diajarkoding.backupverifier.core.data.HistoryCsvExporter
import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import com.diajarkoding.backupverifier.core.model.DeleteMethod
import com.diajarkoding.backupverifier.core.model.DeleteOutcome
import com.diajarkoding.backupverifier.core.model.Format
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface LogRowUi {
    @Immutable data class Month(val title: String) : LogRowUi
    @Immutable data class Batch(
        val key: String, val batchId: String, val methodName: String, val title: String, val subtitle: String,
        val chip: String, val problem: Boolean, val bytesText: String, val monthKey: String,
    ) : LogRowUi
}

enum class LogFilter(val label: String) { ALL("Semua"), TRASH("Sampah"), PERMANENT("Permanen"), FAILED("Gagal") }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LogViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    dao: DeleteDao,
    private val exporter: HistoryCsvExporter,
) : ViewModel() {
    private val fmt = SimpleDateFormat("d MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"))
    private val monthFmt = SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID"))
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    private val _filter = MutableStateFlow(LogFilter.ALL)
    val filter: StateFlow<LogFilter> = _filter
    fun setFilter(f: LogFilter) { _filter.value = f }
    fun dismissMessage() { _message.value = null }

    val items: Flow<PagingData<LogRowUi>> = _filter.flatMapLatest { f ->
        Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) { dao.historyBatches(f.ordinal) }.flow
    }.map { p ->
        p.map<com.diajarkoding.backupverifier.core.data.db.HistoryBatchRow, LogRowUi> { r ->
            val method = when (r.method) { DeleteMethod.TRASH -> "Ke Sampah"; DeleteMethod.DELETE_PERMANENT -> "Hapus permanen"; DeleteMethod.RESTORE -> "Pulihkan" }
            val problem = r.failed + r.skipped > 0
            val chip = when {
                r.pending > 0 -> "${r.pending} menunggu"
                r.failed > 0 -> "${r.failed} gagal"
                r.skipped > 0 -> "${r.skipped} dilewati"
                else -> "OK"
            }
            val date = Date(r.at)
            LogRowUi.Batch(
                key = r.batchId + r.method.name, batchId = r.batchId, methodName = r.method.name, title = "${fmt.format(date)} · $method",
                subtitle = "${r.samplePath.substringBeforeLast('/', "").substringAfter("/storage/emulated/0/").ifEmpty { "(root)" }} · ${Format.count(r.n)} file · ${r.batchId}",
                chip = chip, problem = problem || r.pending > 0, bytesText = Format.bytes(r.bytes), monthKey = monthFmt.format(date),
            )
        }
    }.map { p ->
        p.insertSeparators { before, after ->
            val a = after as? LogRowUi.Batch
            if (a != null && (before as? LogRowUi.Batch)?.monthKey != a.monthKey) LogRowUi.Month(a.monthKey) else null
        }
    }.cachedIn(viewModelScope)

    fun export(uri: Uri) {
        viewModelScope.launch {
            _message.value = try {
                val n = withContext(Dispatchers.IO) { (ctx.contentResolver.openOutputStream(uri, "wt") ?: error("tidak bisa membuka tujuan")).use { exporter.export(it) } }
                "Diekspor: ${Format.count(n.toLong())} baris."
            } catch (e: Exception) { "Ekspor gagal: ${e.message ?: e.javaClass.simpleName}" }
        }
    }
}

@Immutable data class LogItemUi(val id: Long, val path: String, val outcome: String, val detail: String, val sha: String, val isProblem: Boolean)

@HiltViewModel
class LogDetailViewModel @Inject constructor(dao: DeleteDao, saved: androidx.lifecycle.SavedStateHandle) : ViewModel() {
    private val fmt = SimpleDateFormat("d MMM yyyy HH:mm:ss", Locale.forLanguageTag("id-ID"))
    private val batch = saved.get<String>("batch").orEmpty()
    private val method = runCatching { DeleteMethod.valueOf(saved.get<String>("method").orEmpty()) }.getOrDefault(DeleteMethod.TRASH)

    val items: Flow<PagingData<LogItemUi>> = Pager(PagingConfig(pageSize = 50, enablePlaceholders = false)) { dao.batchRows(batch, method) }.flow.map { p ->
        p.map { r ->
            val outcome = when (r.outcome) { DeleteOutcome.PENDING -> "MENUNGGU"; DeleteOutcome.OK -> "OK"; DeleteOutcome.FAILED -> "GAGAL"; DeleteOutcome.SKIPPED_CHANGED -> "DILEWATI (berubah)" }
            LogItemUi(
                r.id, r.originalPath.substringAfterLast("/storage/emulated/0/"), outcome,
                "${fmt.format(Date(r.completedAt ?: r.requestedAt))} · ${Format.bytes(r.size)}" + (r.error?.let { "\n$it" } ?: ""),
                r.sha256.joinToString("") { "%02x".format(it) }.chunked(4).joinToString(" "), r.outcome != DeleteOutcome.OK,
            )
        }
    }.cachedIn(viewModelScope)
}
