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

@Immutable data class LogItemUi(val id: Long, val title: String, val path: String, val detail: String, val isProblem: Boolean)

@HiltViewModel
class LogViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    dao: DeleteDao,
    private val exporter: HistoryCsvExporter,
) : ViewModel() {
    private val fmt = SimpleDateFormat("d MMM yyyy HH:mm:ss", Locale.forLanguageTag("id-ID"))
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    val items: Flow<PagingData<LogItemUi>> = Pager(PagingConfig(pageSize = 50, enablePlaceholders = false)) { dao.history() }.flow.map { p ->
        p.map { r ->
            val method = when (r.method) { DeleteMethod.TRASH -> "Ke sampah"; DeleteMethod.DELETE_PERMANENT -> "Hapus permanen"; DeleteMethod.RESTORE -> "Pulihkan" }
            val outcome = when (r.outcome) { DeleteOutcome.PENDING -> "MENUNGGU"; DeleteOutcome.OK -> "OK"; DeleteOutcome.FAILED -> "GAGAL"; DeleteOutcome.SKIPPED_CHANGED -> "DILEWATI (berubah)" }
            LogItemUi(
                id = r.id, title = "$method · $outcome", path = r.originalPath.substringAfterLast("/storage/emulated/0/"),
                detail = "${fmt.format(Date(r.completedAt ?: r.requestedAt))} · ${Format.bytes(r.size)}" + (r.error?.let { "\n$it" } ?: ""),
                isProblem = r.outcome != DeleteOutcome.OK,
            )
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
