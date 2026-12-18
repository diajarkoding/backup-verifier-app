package com.diajarkoding.backupverifier.feature.manifest

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import com.diajarkoding.backupverifier.core.designsystem.status
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.diajarkoding.backupverifier.core.designsystem.BvIcons
import com.diajarkoding.backupverifier.core.designsystem.colors
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRule
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.padding
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.KeyValueRow
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.SectionTitle
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.StatusChip
import com.diajarkoding.backupverifier.core.designsystem.status
import com.diajarkoding.backupverifier.core.designsystem.asString
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.diajarkoding.backupverifier.core.designsystem.R as Ds

@Composable
fun ManifestScreen(onScan: () -> Unit, modifier: Modifier = Modifier, vm: ManifestViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.import(uri) }
    val snack = remember { SnackbarHostState() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val actionLabel = stringResource(R.string.manifest_snack_action)
    LaunchedEffect(state.info) {
        state.info?.let {
            val r = snack.showSnackbar(it.resolve(ctx), actionLabel = actionLabel, duration = SnackbarDuration.Long)
            vm.dismissInfo()
            if (r == SnackbarResult.ActionPerformed) onScan()
        }
    }
    if (state.rejectedRule != null) RejectedDialog(state.rejectedRule!!, state.errorDetail, onDismiss = vm::dismissError) {
        vm.dismissError(); picker.launch(arrayOf("application/octet-stream", "application/vnd.sqlite3", "application/x-sqlite3", "*/*"))
    }
    Box(modifier) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        if (state.importing) {
            SectionCard {
                Text(stringResource(R.string.manifest_importing), style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        if (state.rejectedRule == null) state.error?.let { Banner(it.asString(), BvTone.Error, title = stringResource(R.string.manifest_import_failed)) }
        val m = state.manifest
        if (m == null) {
            SectionCard {
                Text(stringResource(R.string.manifest_none_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.manifest_none_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val tone = when (m.ageLevel) { AgeLevel.OK -> BvTone.Safe; AgeLevel.WARN -> BvTone.Fresh; AgeLevel.BLOCK -> BvTone.Error }
            SectionCard {
                Text(m.label, style = MaterialTheme.typography.titleMedium)
                StatusChip(stringResource(when (m.ageLevel) { AgeLevel.OK -> R.string.manifest_chip_ok; AgeLevel.WARN -> R.string.manifest_chip_warn; AgeLevel.BLOCK -> R.string.manifest_chip_block }), tone)
                KeyValueRow(stringResource(R.string.manifest_kv_created), m.createdText)
                KeyValueRow(stringResource(R.string.manifest_kv_age), m.ageText.asString())
                KeyValueRow(stringResource(R.string.manifest_kv_content), m.entryCountText.asString())
                KeyValueRow(stringResource(R.string.manifest_kv_partial), m.partialSpec)
                AgeBar(m.ageDays, tone)
            }
            if (m.ageLevel != AgeLevel.OK) {
                Banner(
                    stringResource(if (m.ageLevel == AgeLevel.BLOCK) R.string.manifest_banner_block else R.string.manifest_banner_warn),
                    if (m.ageLevel == AgeLevel.BLOCK) BvTone.Error else BvTone.Fresh,
                )
            }
        }
        SectionTitle(stringResource(R.string.manifest_howto))
        SectionCard {
            Text(stringResource(R.string.manifest_step1), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.manifest_step2), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.manifest_step3), style = MaterialTheme.typography.bodyMedium)
        }
        Button(
            onClick = { picker.launch(arrayOf("application/octet-stream", "application/vnd.sqlite3", "application/x-sqlite3", "*/*")) },
            enabled = !state.importing, modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(if (m == null) R.string.manifest_import else R.string.manifest_import_new)) }
    }
    SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
    }
}

/** Bar umur 0–30 hari dengan penanda 7 dan 30 (hijau ≤ 7, amber 8–30, merah > 30). */
@Composable
private fun AgeBar(days: Long, tone: BvTone) {
    val fill = tone.colors().accent
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val frac = (days.coerceIn(0, 30) / 30f)
    val desc = stringResource(R.string.manifest_age_desc, days)
    val mark = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.semantics { contentDescription = desc }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Canvas(Modifier.fillMaxWidth().height(8.dp)) {
            drawRoundRect(track, cornerRadius = CornerRadius(4.dp.toPx()))
            drawRoundRect(fill, size = Size(size.width * frac, size.height), cornerRadius = CornerRadius(4.dp.toPx()))
            listOf(7f / 30, 1f).forEach { f -> drawLine(mark, Offset(size.width * f - 1.dp.toPx(), 0f), Offset(size.width * f - 1.dp.toPx(), size.height), 2.dp.toPx()) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0", style = MaterialTheme.typography.labelSmall, color = mark)
            Text(stringResource(R.string.manifest_mark_7), style = MaterialTheme.typography.labelSmall, color = mark)
            Text(stringResource(R.string.manifest_mark_30), style = MaterialTheme.typography.labelSmall, color = mark)
        }
    }
}

/** Mockup 04: aturan yang lolos ✓, yang gagal ✗, sisanya belum diperiksa. Manifest ditolak tidak pernah dipakai sebagian. */
@Composable
private fun RejectedDialog(failed: ManifestRule, detail: String?, onDismiss: () -> Unit, onPickOther: () -> Unit) {
    val rules = ManifestRule.entries.filter { it != ManifestRule.OTHER }
    val failIdx = rules.indexOf(failed)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(BvIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(stringResource(R.string.manifest_rejected_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(stringResource(ruleReason(failed)), style = MaterialTheme.typography.bodyMedium)
                if (detail != null && failed != ManifestRule.SIZE && failed != ManifestRule.HEADER) Text(stringResource(R.string.manifest_rejected_detail, detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                rules.forEachIndexed { i, r ->
                    val (mark, color) = when {
                        failIdx < 0 || i < failIdx -> (if (failIdx < 0) "–" else "✓") to MaterialTheme.status.safe
                        i == failIdx -> "✗" to MaterialTheme.colorScheme.error
                        else -> "–" to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(mark, color = color, style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(ruleLabel(r)), style = MaterialTheme.typography.bodySmall, color = if (i == failIdx) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onPickOther) { Text(stringResource(R.string.manifest_pick_other)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Ds.string.bv_close)) } },
    )
}

@androidx.annotation.StringRes
private fun ruleLabel(r: ManifestRule): Int = when (r) {
    ManifestRule.SIZE -> R.string.manifest_rule_size
    ManifestRule.HEADER -> R.string.manifest_rule_header
    ManifestRule.INTEGRITY -> R.string.manifest_rule_integrity
    ManifestRule.OBJECTS -> R.string.manifest_rule_objects
    ManifestRule.STRUCTURE -> R.string.manifest_rule_structure
    ManifestRule.META -> R.string.manifest_rule_meta
    ManifestRule.VERSION -> R.string.manifest_rule_version
    ManifestRule.ALGO -> R.string.manifest_rule_algo
    ManifestRule.ENTRY_DATA -> R.string.manifest_rule_entry_data
    ManifestRule.ENTRY_COUNT -> R.string.manifest_rule_entry_count
    ManifestRule.OTHER -> R.string.manifest_rule_other
}

/** Alasan singkat per aturan yang gagal (dilokalkan). Rincian teknis dari validator ditampilkan terpisah. */
@androidx.annotation.StringRes
private fun ruleReason(r: ManifestRule): Int = when (r) {
    ManifestRule.SIZE -> R.string.manifest_why_size
    ManifestRule.HEADER -> R.string.manifest_why_header
    ManifestRule.INTEGRITY -> R.string.manifest_why_integrity
    ManifestRule.OBJECTS -> R.string.manifest_why_objects
    ManifestRule.STRUCTURE -> R.string.manifest_why_structure
    ManifestRule.META -> R.string.manifest_why_meta
    ManifestRule.VERSION -> R.string.manifest_why_version
    ManifestRule.ALGO -> R.string.manifest_why_algo
    ManifestRule.ENTRY_DATA -> R.string.manifest_why_entry_data
    ManifestRule.ENTRY_COUNT -> R.string.manifest_why_entry_count
    ManifestRule.OTHER -> R.string.manifest_why_other
}
