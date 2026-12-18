package com.diajarkoding.backupverifier.feature.delete

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.KeyValueRow
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.SectionTitle
import com.diajarkoding.backupverifier.core.designsystem.Spacing

@Composable
fun DeleteScreen(modifier: Modifier = Modifier, vm: DeleteViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val working = s.phase == Phase.VERIFYING || s.phase == Phase.DELETING
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        s.blockReason?.let { Banner(it, BvTone.Error, title = "Penghapusan diblokir") }
        SectionCard {
            KeyValueRow("Manifest", s.manifestText)
            Text("Hanya file yang hash penuhnya (SHA-256) dihitung ulang di sesi ini dan cocok dengan manifest yang bisa dihapus.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionTitle("1. Verifikasi penuh")
        SectionCard {
            s.selectionText?.let { sel ->
                Text("Pilihan Anda: $sel", style = MaterialTheme.typography.titleSmall)
                Text("Hanya file terpilih yang diverifikasi dan diproses.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!working) androidx.compose.material3.TextButton(onClick = vm::clearSelection) { Text("Hapus pilihan, pakai semua kandidat") }
            }
            if (s.selectionText == null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Switch(checked = s.includeRecent, onCheckedChange = vm::setIncludeRecent, enabled = !working)
                Text("Sertakan file yang masih baru (< ${s.newFileDays} hari)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
            Text(s.scopeText, style = MaterialTheme.typography.bodyMedium)
            s.progressText?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            s.verifySummary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Button(onClick = vm::verify, enabled = s.canVerify, modifier = Modifier.fillMaxWidth()) { Text("Verifikasi penuh") }
        }

        if (s.phase == Phase.VERIFIED || s.phase == Phase.DELETING) {
            SectionTitle("2. Tinjau sebelum hapus")
            Banner(s.readyText, BvTone.Safe, title = "Lolos verifikasi penuh")
            Banner(s.recentText + if (s.includeRecent) " — ikut dihapus" else " — TIDAK ikut dihapus", BvTone.Fresh)
            SectionCard {
                KeyValueRow("Yang akan diproses", s.selectedText)
                if (s.thumbs.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        s.thumbs.forEach { t ->
                            if (t.bitmap != null) Image(t.bitmap, contentDescription = t.name, modifier = Modifier.size(48.dp))
                            else Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small))
                        }
                    }
                    Text(s.thumbs.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall, maxLines = 3, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SectionTitle("Metode")
            Column(Modifier.selectableGroup()) {
                MethodRow(!s.permanent, "Pindah ke Sampah (bisa dipulihkan) — bawaan") { vm.setPermanent(false) }
                MethodRow(s.permanent, "Hapus permanen (tidak bisa dibatalkan)") { vm.setPermanent(true) }
            }
            if (s.permanent) {
                Banner("Tindakan ini tidak bisa dibatalkan. Sebaiknya pakai Sampah dan pastikan backup mengikuti aturan 3-2-1.", BvTone.Error)
                OutlinedTextField(
                    value = s.typed, onValueChange = vm::setTyped, label = { Text("Ketik HAPUS untuk mengonfirmasi") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth(),
                )
            }
            // Tombol aman tidak pernah merah; merah hanya untuk hapus permanen.
            Button(
                onClick = vm::delete, enabled = s.canDelete, modifier = Modifier.fillMaxWidth(),
                colors = if (s.permanent) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError) else ButtonDefaults.buttonColors(),
            ) { Text(if (s.permanent) "Hapus permanen ${s.selectedText}" else "Pindahkan ${s.selectedText} ke Sampah") }
        }
        s.resultText?.let { Banner(it, BvTone.Neutral, title = "Hasil") }
    }
}

@Composable
private fun MethodRow(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, onClick = onClick, role = Role.RadioButton).padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.padding(start = Spacing.md), style = MaterialTheme.typography.bodyMedium)
    }
}
