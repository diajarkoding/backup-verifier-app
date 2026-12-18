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
        s.blockReason?.let { Banner(it, BvTone.Error, title = "Penghapusan diblokir") }
        when (s.phase) {
            Phase.VERIFYING -> ProgressPane(s)
            Phase.VERIFIED, Phase.DELETING -> ReviewPane(s, vm)
            else -> IntroPane(s, vm)
        }
        s.resultText?.let { Banner(it, BvTone.Neutral, title = "Hasil") }
    }
}

@Composable
private fun IntroPane(s: DeleteUi, vm: DeleteViewModel) {
    SectionCard {
        KeyValueRow("Manifest", s.manifestText)
        Text("Hanya file yang hash penuhnya (SHA-256) dihitung ulang di sesi ini dan cocok dengan manifest yang bisa dihapus.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SectionTitle("Verifikasi penuh")
    SectionCard {
        s.selectionText?.let { sel ->
            Text("Pilihan Anda: $sel", style = MaterialTheme.typography.titleSmall)
            Text("Hanya file terpilih yang diverifikasi dan diproses.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = vm::clearSelection) { Text("Hapus pilihan, pakai semua kandidat") }
        }
        if (s.selectionText == null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Switch(checked = s.includeRecent, onCheckedChange = vm::setIncludeRecent)
            Text("Sertakan file yang masih baru (< ${s.newFileDays} hari)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
        Text(s.scopeText, style = MaterialTheme.typography.bodyMedium.tabular())
        s.verifySummary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Button(onClick = vm::verify, enabled = s.canVerify, modifier = Modifier.fillMaxWidth()) { Text("Verifikasi penuh") }
    }
}

/** Mockup 10. File yang gagal dikeluarkan otomatis dan jumlahnya SELALU ditampilkan. */
@Composable
private fun ProgressPane(s: DeleteUi) {
    Text("Menghitung ulang SHA-256 seluruh isi file. Jangan tutup app; proses ini bisa memakan waktu.", style = MaterialTheme.typography.bodyMedium)
    SectionCard {
        val pct = ((s.vFraction ?: 0f) * 100).toInt()
        Text("$pct%", style = MaterialTheme.typography.displaySmall.tabular())
        val bar = Modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = "Verifikasi penuh $pct persen"; liveRegion = LiveRegionMode.Polite }
        s.vFraction?.let { f -> LinearProgressIndicator(progress = { f }, modifier = bar) } ?: LinearProgressIndicator(modifier = bar)
        KeyValueRow("Data dibaca", "${s.vBytesText} / ${s.vTotalBytesText}")
        KeyValueRow("File", "${s.vDone} / ${s.vTotal}")
    }
    SectionTitle("Hasil sementara")
    SectionCard {
        KeyValueRow("Cocok dengan backup", "${s.vVerified}")
        KeyValueRow("Isi berbeda (dikeluarkan)", "${s.vMismatch}")
        KeyValueRow("Berubah / ditunda (dikeluarkan)", "${s.vChanged}")
    }
}

/** Mockup 11 (+12 untuk permanen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewPane(s: DeleteUi, vm: DeleteViewModel) {
    val working = s.phase == Phase.DELETING
    var sheet by remember { mutableStateOf(false) }
    val excluded = s.vMismatch + s.vChanged
    Banner(s.readyText + if (excluded > 0) "\n$excluded file dikeluarkan otomatis karena gagal verifikasi." else "", BvTone.Safe, title = "Lolos verifikasi penuh")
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
        KeyValueRow("Manifest", s.manifestText)
        KeyValueRow("Yang akan diproses", s.selectedText)
        val included = if (s.includeRecent) s.recentCount else 0
        KeyValueRow("File masih baru (< ${s.newFileDays} hari)", "$included ikut · ${s.recentCount - included} tidak dipilih")
    }
    SectionTitle("Metode")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        SegmentedButton(selected = !s.permanent, onClick = { vm.setPermanent(false) }, enabled = !working, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Sampah") }
        SegmentedButton(selected = s.permanent, onClick = { vm.setPermanent(true) }, enabled = !working, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Hapus permanen") }
    }
    Text(
        if (s.permanent) "File dihapus selamanya dan tidak bisa dipulihkan." else "File dipindah ke Sampah app dan bisa dipulihkan kapan saja.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    s.progressText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
    // Tombol aman tidak pernah merah; merah hanya untuk jalur permanen.
    if (s.permanent) {
        OutlinedButton(
            onClick = { sheet = true }, enabled = s.canDeletePermanentStep && !working, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text("Lanjut ke hapus permanen") }
    } else {
        Button(onClick = vm::delete, enabled = s.canDelete && !working, modifier = Modifier.fillMaxWidth()) { Text("Pindahkan ${s.selectedText} ke Sampah") }
    }

    if (sheet) {
        // Tidak bisa ditutup dengan swipe saat penghapusan berjalan; ketuk scrim = batal.
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !working })
        ModalBottomSheet(onDismissRequest = { if (!working) { vm.setTyped(""); sheet = false } }, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(horizontal = Spacing.screenPadding).padding(bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Icon(BvIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(32.dp))
                Text("Hapus permanen ${s.selectedText}?", style = MaterialTheme.typography.titleLarge)
                Text("Tindakan ini tidak bisa dibatalkan.", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                Banner("Lebih aman memakai Sampah. Pastikan backup mengikuti aturan 3-2-1 (3 salinan, 2 media, 1 di luar rumah).", BvTone.Fresh)
                OutlinedTextField(
                    value = s.typed, onValueChange = vm::setTyped, singleLine = true, enabled = !working,
                    label = { Text("Ketik HAPUS") }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Ketik HAPUS dengan huruf kapital untuk mengonfirmasi hapus permanen" },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                )
                Button(
                    onClick = { vm.delete(); sheet = false }, enabled = s.canDelete && !working, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                ) { Text("Hapus permanen ${s.selectedText}") }
                TextButton(onClick = { vm.setPermanent(false); sheet = false }, enabled = !working, modifier = Modifier.fillMaxWidth()) { Text("Batal, kembali ke Sampah") }
            }
        }
    }
}
