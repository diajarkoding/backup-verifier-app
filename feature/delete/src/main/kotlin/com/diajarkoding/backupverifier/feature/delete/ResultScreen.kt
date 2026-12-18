package com.diajarkoding.backupverifier.feature.delete

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.diajarkoding.backupverifier.core.designsystem.asString
import com.diajarkoding.backupverifier.core.designsystem.R as Ds
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.KeyValueRow
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.tabular
import com.diajarkoding.backupverifier.core.model.Format

/** Mockup 13. Layar ini muncul setelah eksekutor selesai (log sudah dicocokkan dengan aksi). */
@Composable
fun ResultScreen(onHome: () -> Unit, onTrash: () -> Unit, onHistory: () -> Unit, modifier: Modifier = Modifier, vm: ResultViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val movedHead = pluralStringResource(R.plurals.result_moved_head, s.ok.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(), Format.count(s.ok))
    val undoLabel = stringResource(R.string.result_undo_action)
    val movedMsg = pluralStringResource(R.plurals.result_moved_snack, s.ok.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(), Format.count(s.ok))
    LaunchedEffect(s.loading) {
        if (!s.loading && s.canUndo) {
            if (snack.showSnackbar(movedMsg, undoLabel, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) vm.undo()
        }
    }
    // Undo lewat tombol: Snackbar URUNGKAN yang masih tampil harus ditutup.
    LaunchedEffect(s.undone, s.undoing) { if (s.undone || s.undoing) snack.currentSnackbarData?.dismiss() }
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (!s.loading) {
                val head = when {
                    s.undone -> stringResource(R.string.result_head_restored)
                    s.permanent -> stringResource(R.string.result_head_freed, s.okBytesText)
                    else -> movedHead
                }
                Text(head, style = MaterialTheme.typography.headlineMedium)
                Text(
                    stringResource(if (s.undone) R.string.result_sub_restored else if (s.permanent) R.string.result_sub_perm else R.string.result_sub_trash, s.okBytesText),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SectionCard {
                    KeyValueRow(stringResource(R.string.result_kv_ok), "${Format.count(s.ok)} · ${s.okBytesText}")
                    KeyValueRow(stringResource(R.string.result_kv_skipped), Format.count(s.skipped))
                    KeyValueRow(stringResource(R.string.result_kv_failed), Format.count(s.failed), valueColor = if (s.failed > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    if (s.inTrash >= 0) KeyValueRow(stringResource(R.string.result_kv_in_trash), Format.count(s.inTrash))
                    KeyValueRow(stringResource(R.string.result_kv_batch), s.batchId)
                    Text(
                        if (s.pending == 0L) stringResource(R.string.result_pending_none) else pluralStringResource(R.plurals.result_pending, s.pending.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(), s.pending),
                        style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (s.failed > 0 || s.skipped > 0) Banner(stringResource(R.string.result_partial_banner), BvTone.Fresh)
                s.message?.let { Banner(it.asString(), BvTone.Neutral) }
                Button(onClick = onHome, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.result_back_home)) }
                OutlinedButton(onClick = onTrash, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.result_open_trash)) }
                if (s.failed > 0) OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.result_open_history)) }
                if (s.canUndo) OutlinedButton(onClick = vm::undo, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.result_undo_btn)) }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
    }
}
