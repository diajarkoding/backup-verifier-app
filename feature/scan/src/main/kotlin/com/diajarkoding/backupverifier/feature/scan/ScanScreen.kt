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
        s.error?.let { Banner(it, BvTone.Error, title = "Pemindaian tidak bisa dimulai") }
        s.pauseReason?.let { Banner("Dijeda otomatis: $it. Akan dilanjutkan bila kondisi membaik.", BvTone.Unsafe) }
        SectionCard {
            Text(s.stateText, style = MaterialTheme.typography.titleMedium)
            val frac = s.fraction
            val pct = frac?.let { (it * 100).toInt() }
            Text(if (s.discovering) "Menemukan folder…" else pct?.let { "$it%" } ?: if (s.running) "Menghitung folder…" else "–", style = MaterialTheme.typography.displaySmall.tabular())
            val desc = "Kemajuan pemindaian ${pct ?: 0} persen"
            if (s.running || frac != null) {
                val bar = Modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = desc; liveRegion = LiveRegionMode.Polite }
                if (frac != null) LinearProgressIndicator(progress = { frac }, modifier = bar) else LinearProgressIndicator(modifier = bar)
            }
            s.etaText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            s.dirsText?.let { Text(it, style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            s.currentDir?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StatTile("File diperiksa", s.filesText, Modifier.weight(1f))
            StatTile("Data dibaca", s.bytesText.removeSuffix(" dibaca"), Modifier.weight(1f), s.bytesSubText)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StatTile("Kecepatan", s.speedText, Modifier.weight(1f), s.speedSubText)
            SectionCard(Modifier.weight(1f)) {
                Text("Termal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                StatusChip(s.thermalText, if (s.thermalWarn) BvTone.Fresh else BvTone.Neutral)
            }
        }
        Text("Aman ditutup: pemindaian berjalan di latar belakang dan bisa dilanjutkan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(onClick = vm::pause, enabled = s.running, modifier = Modifier.weight(1f)) { Text("Jeda") }
            Button(onClick = vm::start, enabled = s.canStart, modifier = Modifier.weight(1f)) { Text("Mulai / lanjutkan") }
        }
        if (s.rows.isNotEmpty()) {
            SectionTitle("Hasil sementara")
            SectionCard { s.rows.forEach { KeyValueRow(it.label, "${it.countText} file · ${it.sizeText}") } }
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
