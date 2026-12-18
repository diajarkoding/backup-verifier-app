package com.diajarkoding.backupverifier.feature.delete

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.diajarkoding.backupverifier.core.designsystem.asString
import com.diajarkoding.backupverifier.core.designsystem.R as Ds
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvIcons
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.KeyValueRow
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.SectionTitle
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.tabular

/** Alur 10 -> 11 -> 12 dalam satu rute, dipilih menurut fase. Layar 13 (hasil) dibuka lewat [onResult]. */
@Composable
fun DeleteScreen(onResult: (String) -> Unit, modifier: Modifier = Modifier, vm: DeleteViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(s.resultBatch) { s.resultBatch?.let { onResult(it); vm.consumeResult() } }
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        s.blockReason?.let { Banner(it.asString(), BvTone.Error, title = stringResource(R.string.delete_blocked_title)) }
        when (s.phase) {
            Phase.VERIFYING -> ProgressPane(s)
            Phase.VERIFIED, Phase.DELETING -> ReviewPane(s, vm)
            else -> IntroPane(s, vm)
        }
        s.resultText?.let { Banner(it.asString(), BvTone.Neutral, title = stringResource(R.string.delete_result_title)) }
    }
}

@Composable
private fun IntroPane(s: DeleteUi, vm: DeleteViewModel) {
    SectionCard {
        KeyValueRow(stringResource(R.string.delete_kv_manifest), s.manifestText.asString())
        Text(stringResource(R.string.delete_intro_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SectionTitle(stringResource(R.string.delete_verify_title))
    SectionCard {
        s.selectionText?.let { sel ->
            Text(stringResource(R.string.delete_your_selection, sel.asString()), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.delete_only_selected), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = vm::clearSelection) { Text(stringResource(R.string.delete_clear_selection)) }
        }
        if (s.selectionText == null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Switch(checked = s.includeRecent, onCheckedChange = vm::setIncludeRecent)
            Text(pluralStringResource(R.plurals.delete_include_new, s.newFileDays, s.newFileDays), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
        Text(s.scopeText.asString(), style = MaterialTheme.typography.bodyMedium.tabular())
        s.verifySummary?.let { Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Button(onClick = vm::verify, enabled = s.canVerify, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.delete_verify_btn)) }
    }
}

/** Mockup 10. File yang gagal dikeluarkan otomatis dan jumlahnya SELALU ditampilkan. */
@Composable
private fun ProgressPane(s: DeleteUi) {
    Text(stringResource(R.string.delete_progress_note), style = MaterialTheme.typography.bodyMedium)
    SectionCard {
        val pct = ((s.vFraction ?: 0f) * 100).toInt()
        Text("$pct%", style = MaterialTheme.typography.displaySmall.tabular())
        val barDesc = stringResource(R.string.delete_progress_desc, pct)
        val bar = Modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = barDesc; liveRegion = LiveRegionMode.Polite }
        s.vFraction?.let { f -> LinearProgressIndicator(progress = { f }, modifier = bar) } ?: LinearProgressIndicator(modifier = bar)
        KeyValueRow(stringResource(R.string.delete_kv_bytes), "${s.vBytesText} / ${s.vTotalBytesText}")
        KeyValueRow(stringResource(R.string.delete_kv_files), "${s.vDone} / ${s.vTotal}")
    }
    SectionTitle(stringResource(R.string.delete_partial))
    SectionCard {
        KeyValueRow(stringResource(R.string.delete_kv_matched), "${s.vVerified}")
        KeyValueRow(stringResource(R.string.delete_kv_mismatch), "${s.vMismatch}")
        KeyValueRow(stringResource(R.string.delete_kv_changed), "${s.vChanged}")
    }
}

/** Mockup 11 (+12 untuk permanen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewPane(s: DeleteUi, vm: DeleteViewModel) {
    val working = s.phase == Phase.DELETING
    var sheet by remember { mutableStateOf(false) }
    val typeDesc = stringResource(R.string.delete_type_desc)
    val excluded = s.vMismatch + s.vChanged
    Banner(s.readyText.asString() + if (excluded > 0) "\n" + pluralStringResource(R.plurals.delete_excluded_auto, excluded, excluded) else "", BvTone.Safe, title = stringResource(R.string.delete_passed_title))
    if (s.thumbs.isNotEmpty()) SectionCard {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            s.thumbs.forEach { t ->
                if (t.bitmap != null) Image(t.bitmap, contentDescription = t.name, modifier = Modifier.size(48.dp))
                else Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small))
            }
        }
        Text(s.thumbs.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall, maxLines = 3, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SectionCard {
        KeyValueRow(stringResource(R.string.delete_kv_manifest), s.manifestText.asString())
        KeyValueRow(stringResource(R.string.delete_kv_to_process), s.selectedText.asString())
        val included = if (s.includeRecent) s.recentCount else 0
        KeyValueRow(pluralStringResource(R.plurals.delete_recent_kv, s.newFileDays, s.newFileDays), stringResource(R.string.delete_recent_value, included, s.recentCount - included))
    }
    SectionTitle(stringResource(R.string.delete_method))
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        SegmentedButton(selected = !s.permanent, onClick = { vm.setPermanent(false) }, enabled = !working, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.delete_method_trash_btn)) }
        SegmentedButton(selected = s.permanent, onClick = { vm.setPermanent(true) }, enabled = !working, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.delete_method_perm_btn)) }
    }
    Text(
        stringResource(if (s.permanent) R.string.delete_perm_note else R.string.delete_trash_note),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    s.progressText?.let { Text(it.asString(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
    // Tombol aman tidak pernah merah; merah hanya untuk jalur permanen.
    if (s.permanent) {
        OutlinedButton(
            onClick = { sheet = true }, enabled = s.canDeletePermanentStep && !working, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text(stringResource(R.string.delete_continue_perm)) }
    } else {
        Button(onClick = vm::delete, enabled = s.canDelete && !working, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.delete_move_btn, s.selectedText.asString())) }
    }

    if (sheet) {
        // Tidak bisa ditutup dengan swipe saat penghapusan berjalan; ketuk scrim = batal.
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !working })
        ModalBottomSheet(onDismissRequest = { if (!working) { vm.setTyped(""); sheet = false } }, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(horizontal = Spacing.screenPadding).padding(bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Icon(BvIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(32.dp))
                Text(stringResource(R.string.delete_sheet_title, s.selectedText.asString()), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.delete_sheet_irreversible), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                Banner(stringResource(R.string.delete_sheet_banner), BvTone.Fresh)
                OutlinedTextField(
                    value = s.typed, onValueChange = vm::setTyped, singleLine = true, enabled = !working,
                    label = { Text(stringResource(R.string.delete_type_label)) }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = typeDesc },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                )
                Button(
                    onClick = { vm.delete(); sheet = false }, enabled = s.canDelete && !working, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                ) { Text(stringResource(R.string.delete_perm_btn, s.selectedText.asString())) }
                TextButton(onClick = { vm.setPermanent(false); sheet = false }, enabled = !working, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.delete_cancel_back)) }
            }
        }
    }
}
