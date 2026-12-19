package com.diajarkoding.backupverifier.feature.results

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.data.delete.DeleteExecutor
import com.diajarkoding.backupverifier.core.data.delete.ManualScope
import com.diajarkoding.backupverifier.core.data.delete.PermanentConfirmation
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.R as Ds
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.uiText
import com.diajarkoding.backupverifier.core.model.Format
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ManualDeleteUi(
    val scope: ManualScope? = null,
    val loading: Boolean = false,
    val count: Long = 0,
    val bytesText: String = "",
    val samples: List<String> = emptyList(),
    val running: Boolean = false,
    val done: Int = 0,
    /** Hasil proses terakhir (ditampilkan di layar setelah dialog tertutup). */
    val result: UiText? = null,
)

/** Hapus manual file Belum aman. Selalu lewat [DeleteExecutor.executeManual] (gerbang sendiri, log `MANUAL_UNVERIFIED`). */
@HiltViewModel
class ManualDeleteViewModel @Inject constructor(private val executor: DeleteExecutor) : ViewModel() {
    private val _state = MutableStateFlow(ManualDeleteUi())
    val state: StateFlow<ManualDeleteUi> = _state

    fun open(scope: ManualScope) {
        if (_state.value.running) return
        _state.value = ManualDeleteUi(scope = scope, loading = true)
        viewModelScope.launch {
            val p = executor.previewManual(scope)
            _state.update { if (it.scope == scope) it.copy(loading = false, count = p.count, bytesText = Format.bytes(p.bytes), samples = p.samples.map { s -> s.substringAfterLast('/') }) else it }
        }
    }

    fun dismiss() { if (!_state.value.running) _state.update { it.copy(scope = null, loading = false) } }
    fun clearResult() { _state.update { it.copy(result = null) } }

    /** [permanent] = hapus permanen; hanya jalan bila [typed] persis "HAPUS" (dicek ulang di sini, bukan hanya di UI). */
    fun confirm(permanent: Boolean, typed: String) {
        val s = _state.value
        val scope = s.scope ?: return
        if (s.running || s.loading || s.count == 0L) return
        val confirmation = if (permanent) PermanentConfirmation.parse(typed) ?: return else null
        _state.update { it.copy(running = true, done = 0) }
        viewModelScope.launch {
            val r = executor.executeManual(scope, confirmation) { n -> _state.update { it.copy(done = n) } }
            val msg = r.refused?.let { uiText(R.string.results_manual_refused, it) } ?: uiText(R.string.results_manual_result, r.ok, r.failed, r.skippedChanged)
            _state.value = ManualDeleteUi(result = msg)
        }
    }
}

/** Dialog konfirmasi hapus manual: peringatan "tidak ada di backup", jumlah/byte/contoh, pilihan sampah atau permanen (ketik HAPUS). */
@Composable
fun ManualDeleteDialog(ui: ManualDeleteUi, onDismiss: () -> Unit, onConfirm: (permanent: Boolean, typed: String) -> Unit) {
    if (ui.scope == null) return
    var permanent by remember(ui.scope) { mutableStateOf(false) }
    var typed by remember(ui.scope) { mutableStateOf("") }
    val canConfirm = !ui.loading && !ui.running && ui.count > 0 && (!permanent || typed == PermanentConfirmation.REQUIRED)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.results_manual_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Banner(stringResource(R.string.results_manual_warning), BvTone.Unsafe)
                if (ui.loading) Text(stringResource(R.string.results_loading))
                else {
                    Text(
                        stringResource(R.string.results_manual_summary, pluralStringResource(Ds.plurals.bv_files, ui.count.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(), Format.count(ui.count)), ui.bytesText),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    ui.samples.forEach { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                    if (ui.count > ui.samples.size) Text(stringResource(R.string.results_manual_more, Format.count(ui.count - ui.samples.size)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth().clickable(enabled = !ui.running) { permanent = false }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = !permanent, onClick = null, modifier = Modifier.padding(end = Spacing.sm))
                    Column { Text(stringResource(R.string.results_manual_trash), style = MaterialTheme.typography.titleSmall); Text(stringResource(R.string.results_manual_trash_note), style = MaterialTheme.typography.bodySmall) }
                }
                Row(Modifier.fillMaxWidth().clickable(enabled = !ui.running) { permanent = true }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = permanent, onClick = null, modifier = Modifier.padding(end = Spacing.sm))
                    Column { Text(stringResource(R.string.results_manual_permanent), style = MaterialTheme.typography.titleSmall); Text(stringResource(R.string.results_manual_permanent_note), style = MaterialTheme.typography.bodySmall) }
                }
                if (permanent) OutlinedTextField(
                    value = typed, onValueChange = { typed = it }, singleLine = true, enabled = !ui.running,
                    label = { Text(stringResource(R.string.results_manual_type, PermanentConfirmation.REQUIRED)) }, modifier = Modifier.fillMaxWidth(),
                )
                if (ui.running) Text(stringResource(R.string.results_manual_running, ui.done, ui.count), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(permanent, typed) }, enabled = canConfirm) { Text(stringResource(if (permanent) R.string.results_manual_do_permanent else R.string.results_manual_do_trash)) } },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !ui.running) { Text(stringResource(Ds.string.bv_cancel)) } },
    )
}
