package com.diajarkoding.backupverifier.feature.manifest

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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

@Composable
fun ManifestScreen(modifier: Modifier = Modifier, vm: ManifestViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.import(uri) }
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        if (state.importing) {
            SectionCard {
                Text("Memeriksa integritas manifest…", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        state.error?.let { Banner(it, BvTone.Error, title = "Manifest ditolak") }
        state.info?.let { Banner(it, BvTone.Safe) }
        val m = state.manifest
        if (m == null) {
            SectionCard {
                Text("Belum ada manifest", style = MaterialTheme.typography.titleMedium)
                Text("Buat manifest.bvm di laptop dari folder tujuan backup, salin ke HP, lalu impor di sini.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val tone = when (m.ageLevel) { AgeLevel.OK -> BvTone.Safe; AgeLevel.WARN -> BvTone.Fresh; AgeLevel.BLOCK -> BvTone.Error }
            SectionCard {
                Text(m.label, style = MaterialTheme.typography.titleMedium)
                StatusChip(when (m.ageLevel) { AgeLevel.OK -> "Valid · umur baik"; AgeLevel.WARN -> "Valid · sudah lama"; AgeLevel.BLOCK -> "Terlalu lama · hapus diblokir" }, tone)
                KeyValueRow("Dibuat", m.createdText)
                KeyValueRow("Umur", m.ageText)
                KeyValueRow("Isi", m.entryCountText)
                KeyValueRow("Sidik jari parsial", m.partialSpec)
            }
            if (m.ageLevel != AgeLevel.OK) {
                Banner(
                    if (m.ageLevel == AgeLevel.BLOCK) "Manifest lebih dari 30 hari: penghapusan diblokir. Impor manifest baru dari laptop." else "Manifest lebih dari 7 hari. Sebaiknya buat manifest baru sebelum menghapus.",
                    if (m.ageLevel == AgeLevel.BLOCK) BvTone.Error else BvTone.Fresh,
                )
            }
        }
        SectionTitle("Cara membuat manifest")
        SectionCard {
            Text("1. Di laptop, jalankan bv_ref.py pada folder backup.", style = MaterialTheme.typography.bodyMedium)
            Text("2. Salin manifest.bvm ke HP (kabel / cloud).", style = MaterialTheme.typography.bodyMedium)
            Text("3. Tekan “Impor manifest” lalu pilih file itu.", style = MaterialTheme.typography.bodyMedium)
        }
        Button(
            onClick = { picker.launch(arrayOf("application/octet-stream", "application/vnd.sqlite3", "application/x-sqlite3", "*/*")) },
            enabled = !state.importing, modifier = Modifier.fillMaxWidth(),
        ) { Text(if (m == null) "Impor manifest" else "Impor manifest baru") }
    }
}
