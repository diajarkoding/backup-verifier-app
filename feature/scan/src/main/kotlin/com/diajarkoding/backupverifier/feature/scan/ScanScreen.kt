package com.diajarkoding.backupverifier.feature.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
            if (s.running) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("${s.filesText} diproses · ${s.bytesText}", style = MaterialTheme.typography.headlineSmall.tabular())
            s.currentDir?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2) }
        }
        SectionCard {
            KeyValueRow("Kecepatan baca", s.speedText)
            KeyValueRow("Termal", s.thermalText)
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
