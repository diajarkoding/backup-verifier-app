package com.diajarkoding.backupverifier.feature.manifest

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun ManifestScreen(modifier: Modifier = Modifier, vm: ManifestViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.import(uri) }
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Manifest", style = MaterialTheme.typography.headlineSmall)
        Text("Pilih file manifest.bvm yang dibuat di laptop dari folder tujuan backup.", style = MaterialTheme.typography.bodyMedium)
        Button(onClick = { picker.launch(arrayOf("application/octet-stream", "application/vnd.sqlite3", "application/x-sqlite3", "*/*")) }, enabled = !state.importing) {
            Text("Impor manifest…")
        }
        if (state.importing) CircularProgressIndicator()
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        state.manifest?.let { m ->
            Text("Manifest aktif", style = MaterialTheme.typography.titleMedium)
            Text("Label: ${m.label}")
            Text("Dibuat: ${m.createdText}")
            Text("Umur: ${m.ageText}", color = if (m.ageLevel == AgeLevel.OK) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
            Text("Isi: ${m.entryCountText} (sidik jari ${m.partialSpec})")
        } ?: Text("Belum ada manifest.")
    }
}
