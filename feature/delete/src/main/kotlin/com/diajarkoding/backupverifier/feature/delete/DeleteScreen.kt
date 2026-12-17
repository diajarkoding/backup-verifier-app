package com.diajarkoding.backupverifier.feature.delete

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun DeleteScreen(vm: DeleteViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Verifikasi penuh & hapus", style = MaterialTheme.typography.headlineMedium)
        Text("Manifest: ${s.manifestText}")
        s.blockReason?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Text("1. Verifikasi penuh (SHA-256)", style = MaterialTheme.typography.titleMedium)
        Text("Hanya file yang hash penuhnya dihitung ulang di sesi ini dan cocok dengan manifest yang bisa dihapus.", style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(checked = s.includeRecent, onCheckedChange = vm::setIncludeRecent, enabled = s.phase != Phase.VERIFYING && s.phase != Phase.DELETING)
            Text("Sertakan file yang masih baru (< ${s.newFileDays} hari)", modifier = Modifier.weight(1f))
        }
        Text(s.scopeText)
        Button(onClick = vm::verify, enabled = s.canVerify) { Text("Verifikasi penuh") }
        s.progressText?.let { Text(it) }
        s.verifySummary?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        if (s.phase == Phase.VERIFIED || s.phase == Phase.DELETING) {
            Text("2. Konfirmasi", style = MaterialTheme.typography.titleMedium)
            Box(Modifier.fillMaxWidth().background(Color(0xFFD7F0DA)).padding(10.dp)) { Text(s.readyText, color = Color.Black) }
            Box(Modifier.fillMaxWidth().background(Color(0xFFFFF3C4)).padding(10.dp)) {
                Text(s.recentText + if (s.includeRecent) "\n(ikut dihapus)" else "\n(TIDAK ikut dihapus)", color = Color.Black)
            }
            Text("Yang akan diproses: ${s.selectedText}", style = MaterialTheme.typography.titleSmall)
            if (s.thumbs.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.thumbs.forEach { t ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (t.bitmap != null) Image(t.bitmap, contentDescription = t.name, modifier = Modifier.size(48.dp))
                            else Box(Modifier.size(48.dp).background(Color(0xFFE6E9EE)))
                        }
                    }
                }
                Text(s.thumbs.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall, maxLines = 3)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = !s.permanent, onClick = { vm.setPermanent(false) }); Text("Pindah ke sampah aplikasi (bisa dipulihkan) — bawaan")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = s.permanent, onClick = { vm.setPermanent(true) }); Text("Hapus permanen (tidak bisa dipulihkan)")
            }
            if (s.permanent) {
                OutlinedTextField(value = s.typed, onValueChange = vm::setTyped, label = { Text("Ketik HAPUS untuk mengonfirmasi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Button(
                onClick = vm::delete, enabled = s.canDelete,
                colors = if (s.permanent) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors(),
            ) { Text(if (s.permanent) "Hapus permanen" else "Pindah ke sampah") }
        }
        s.resultText?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}
