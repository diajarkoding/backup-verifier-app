package com.diajarkoding.backupverifier.feature.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun ScanScreen(modifier: Modifier = Modifier, vm: ScanViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Pemindaian", style = MaterialTheme.typography.headlineSmall)
        Text(s.stateText, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = vm::start, enabled = s.canStart) { Text("Mulai / lanjutkan") }
            OutlinedButton(onClick = vm::pause, enabled = s.running) { Text("Jeda") }
        }
        s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        s.pauseReason?.let { Text("Dijeda otomatis: $it", color = MaterialTheme.colorScheme.error) }
        Text("${s.filesText} diproses, ${s.bytesText}")
        Text("Kecepatan baca: ${s.speedText}   Termal: ${s.thermalText}")
        s.currentDir?.let { Text("Folder: $it", style = MaterialTheme.typography.bodySmall) }
        if (s.rows.isNotEmpty()) {
            Text("Hasil sementara", style = MaterialTheme.typography.titleMedium)
            s.rows.forEach { Text("${it.label}: ${it.countText} file, ${it.sizeText}") }
        }
    }
}
