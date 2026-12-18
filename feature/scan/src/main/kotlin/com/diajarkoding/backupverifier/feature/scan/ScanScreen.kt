package com.diajarkoding.backupverifier.feature.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.diajarkoding.backupverifier.core.designsystem.StatusChip
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.asString
import androidx.compose.ui.res.stringResource
import com.diajarkoding.backupverifier.core.work.PauseReason
import com.diajarkoding.backupverifier.core.work.ScanErrorKind
import com.diajarkoding.backupverifier.core.work.ThermalLevel
import com.diajarkoding.backupverifier.core.data.delete.Operation
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.KeyValueRow
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.SectionTitle
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.tabular

@Composable
fun ScanScreen(modifier: Modifier = Modifier, vm: ScanViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        s.error?.let { e ->
            val msg = when (e.kind) {
                ScanErrorKind.LEGACY_OFF -> stringResource(R.string.scan_err_legacy)
                ScanErrorKind.NO_PERMISSION -> stringResource(R.string.scan_err_permission)
                ScanErrorKind.NO_MANIFEST -> stringResource(R.string.scan_err_manifest)
                ScanErrorKind.BUSY -> stringResource(R.string.scan_err_busy, stringResource(when (e.busyOp) { Operation.SCAN -> R.string.scan_op_scan; Operation.VERIFY -> R.string.scan_op_verify; Operation.DELETE -> R.string.scan_op_delete; null -> R.string.scan_op_other }))
            }
            Banner(msg, BvTone.Error, title = stringResource(R.string.scan_err_title))
        }
        s.pauseReason?.let { Banner(stringResource(R.string.scan_pause_banner, pauseText(it)), BvTone.Unsafe) }
        SectionCard {
            Text(s.stateText.asString(), style = MaterialTheme.typography.titleMedium)
            val frac = s.fraction
            val pct = frac?.let { (it * 100).toInt() }
            Text(if (s.discovering) stringResource(R.string.scan_discovering) else pct?.let { "$it%" } ?: if (s.running) stringResource(R.string.scan_counting) else "–", style = MaterialTheme.typography.displaySmall.tabular())
            val desc = stringResource(R.string.scan_progress_desc, pct ?: 0)
            if (s.running || frac != null) {
                val bar = Modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = desc; liveRegion = LiveRegionMode.Polite }
                if (frac != null) LinearProgressIndicator(progress = { frac }, modifier = bar) else LinearProgressIndicator(modifier = bar)
            }
            s.etaText?.let { Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            s.dirsText?.let { Text(it.asString(), style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            s.currentDir?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StatTile(stringResource(R.string.scan_tile_files), s.filesText.asString(), Modifier.weight(1f))
            StatTile(stringResource(R.string.scan_tile_bytes), s.bytesText, Modifier.weight(1f), s.bytesSubText?.asString())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StatTile(stringResource(R.string.scan_tile_speed), s.speedText.asString(), Modifier.weight(1f), s.speedSubText?.asString())
            SectionCard(Modifier.weight(1f)) {
                Text(stringResource(R.string.scan_tile_thermal), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                StatusChip(stringResource(thermalRes(s.thermal)), if (s.thermalWarn) BvTone.Fresh else BvTone.Neutral)
            }
        }
        Text(stringResource(R.string.scan_safe_close), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(onClick = vm::pause, enabled = s.running, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.scan_pause)) }
            Button(onClick = vm::start, enabled = s.canStart, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.scan_start)) }
        }
        if (s.rows.isNotEmpty()) {
            SectionTitle(stringResource(R.string.scan_partial))
            SectionCard { s.rows.forEach { KeyValueRow(stringResource(it.labelRes), it.value.asString()) } }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier, sub: String? = null) {
    SectionCard(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium.tabular())
        sub?.let { Text(it, style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun pauseText(r: PauseReason): String = when (r) {
    is PauseReason.Hot -> stringResource(R.string.scan_pause_hot, stringResource(thermalRes(r.level)))
    PauseReason.BatteryLow -> stringResource(R.string.scan_pause_battery_low)
    is PauseReason.BatteryHot -> stringResource(R.string.scan_pause_battery_hot, r.tempC.toString())
}

@androidx.annotation.StringRes
private fun thermalRes(l: ThermalLevel?): Int = when (l) {
    null -> R.string.scan_thermal_none
    ThermalLevel.NORMAL -> R.string.scan_thermal_normal
    ThermalLevel.LIGHT -> R.string.scan_thermal_light
    ThermalLevel.MODERATE -> R.string.scan_thermal_moderate
    ThermalLevel.SEVERE -> R.string.scan_thermal_severe
    ThermalLevel.CRITICAL -> R.string.scan_thermal_critical
    ThermalLevel.EMERGENCY -> R.string.scan_thermal_emergency
    ThermalLevel.SHUTDOWN -> R.string.scan_thermal_shutdown
}
