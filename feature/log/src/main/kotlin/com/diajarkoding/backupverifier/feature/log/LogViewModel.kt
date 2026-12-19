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
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.asUiText
import com.diajarkoding.backupverifier.core.designsystem.uiFiles
import com.diajarkoding.backupverifier.core.designsystem.uiText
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
        val key: String, val batchId: String, val methodName: String, val title: UiText, val subtitle: UiText,
        val chip: UiText, val problem: Boolean, val bytesText: String, val monthKey: String, val manual: Boolean = false,
    ) : LogRowUi
}

enum class LogFilter(@androidx.annotation.StringRes val labelRes: Int) { ALL(R.string.log_filter_all), TRASH(R.string.log_filter_trash), PERMANENT(R.string.log_filter_permanent), FAILED(R.string.log_filter_failed) }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LogViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    dao: DeleteDao,
    private val exporter: HistoryCsvExporter,
) : ViewModel() {
    private val _message = MutableStateFlow<UiText?>(null)
    val message: StateFlow<UiText?> = _message
    private val _filter = MutableStateFlow(LogFilter.ALL)
    val filter: StateFlow<LogFilter> = _filter
    fun setFilter(f: LogFilter) { _filter.value = f }
    fun dismissMessage() { _message.value = null }

    val items: Flow<PagingData<LogRowUi>> = _filter.flatMapLatest { f ->
        Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) { dao.historyBatches(f.ordinal) }.flow
    }.map { p ->
        // Format tanggal mengikuti locale saat ini (dibuat per halaman, bukan sekali di konstruktor).
        val fmt = SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault())
        val monthFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        p.map<com.diajarkoding.backupverifier.core.data.db.HistoryBatchRow, LogRowUi> { r ->
            val method = uiText(when (r.method) { DeleteMethod.TRASH -> R.string.log_method_trash; DeleteMethod.DELETE_PERMANENT -> R.string.log_method_permanent; DeleteMethod.RESTORE -> R.string.log_method_restore })
            val problem = r.failed + r.skipped > 0
            val chip = when {
                r.pending > 0 -> uiText(R.string.log_chip_pending, r.pending)
                r.failed > 0 -> uiText(R.string.log_chip_failed, r.failed)
                r.skipped > 0 -> uiText(R.string.log_chip_skipped, r.skipped)
                else -> uiText(R.string.log_chip_ok)
            }
            val date = Date(r.at)
            LogRowUi.Batch(
                key = r.batchId + r.method.name, batchId = r.batchId, methodName = r.method.name, title = uiText(R.string.log_batch_title, fmt.format(date), method),
                subtitle = uiText(R.string.log_batch_subtitle, r.samplePath.substringBeforeLast('/', "").substringAfter("/storage/emulated/0/").takeIf { it.isNotEmpty() }?.asUiText() ?: uiText(R.string.log_root), uiFiles(r.n), r.batchId),
                chip = chip, problem = problem || r.pending > 0, bytesText = Format.bytes(r.bytes), monthKey = monthFmt.format(date), manual = r.manual > 0,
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
                val n = withContext(Dispatchers.IO) { (ctx.contentResolver.openOutputStream(uri, "wt") ?: error(ctx.getString(R.string.log_cannot_open))).use { exporter.export(it) } }
                uiText(R.string.log_exported, Format.count(n.toLong()))
            } catch (e: Exception) { uiText(R.string.log_export_failed, e.message ?: e.javaClass.simpleName) }
        }
    }
}

@Immutable data class LogItemUi(val id: Long, val path: String, val outcome: UiText, val detail: String, val sha: String, val isProblem: Boolean, val manual: Boolean = false)

@HiltViewModel
class LogDetailViewModel @Inject constructor(dao: DeleteDao, saved: androidx.lifecycle.SavedStateHandle) : ViewModel() {
    private val batch = saved.get<String>("batch").orEmpty()
    private val method = runCatching { DeleteMethod.valueOf(saved.get<String>("method").orEmpty()) }.getOrDefault(DeleteMethod.TRASH)

    val items: Flow<PagingData<LogItemUi>> = Pager(PagingConfig(pageSize = 50, enablePlaceholders = false)) { dao.batchRows(batch, method) }.flow.map { p ->
        val fmt = SimpleDateFormat("d MMM yyyy HH:mm:ss", Locale.getDefault())
        p.map { r ->
            val outcome = uiText(when (r.outcome) { DeleteOutcome.PENDING -> R.string.log_out_pending; DeleteOutcome.OK -> R.string.log_chip_ok; DeleteOutcome.FAILED -> R.string.log_out_failed; DeleteOutcome.SKIPPED_CHANGED -> R.string.log_out_skipped })
            LogItemUi(
                r.id, r.originalPath.substringAfterLast("/storage/emulated/0/"), outcome,
                "${fmt.format(Date(r.completedAt ?: r.requestedAt))} · ${Format.bytes(r.size)}" + (r.error?.let { "\n$it" } ?: ""),
                r.sha256?.joinToString("") { "%02x".format(it) }?.chunked(4)?.joinToString(" ").orEmpty(), r.outcome != DeleteOutcome.OK, r.kind == com.diajarkoding.backupverifier.core.model.DeleteKind.MANUAL_UNVERIFIED,
            )
        }
    }.cachedIn(viewModelScope)
}
