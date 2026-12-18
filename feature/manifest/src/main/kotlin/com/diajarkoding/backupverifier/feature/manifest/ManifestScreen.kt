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

@Composable
fun ManifestScreen(onScan: () -> Unit, modifier: Modifier = Modifier, vm: ManifestViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.import(uri) }
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(state.info) {
        state.info?.let {
            val r = snack.showSnackbar(it, actionLabel = "Mulai pindai", duration = SnackbarDuration.Long)
            vm.dismissInfo()
            if (r == SnackbarResult.ActionPerformed) onScan()
        }
    }
    if (state.rejectedRule != null) RejectedDialog(state.rejectedRule!!, state.error.orEmpty(), onDismiss = vm::dismissError) {
        vm.dismissError(); picker.launch(arrayOf("application/octet-stream", "application/vnd.sqlite3", "application/x-sqlite3", "*/*"))
    }
    Box(modifier) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        if (state.importing) {
            SectionCard {
                Text("Memeriksa integritas manifest…", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        if (state.rejectedRule == null) state.error?.let { Banner(it, BvTone.Error, title = "Impor gagal") }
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
                AgeBar(m.ageDays, tone)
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
    SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
    }
}

/** Bar umur 0–30 hari dengan penanda 7 dan 30 (hijau ≤ 7, amber 8–30, merah > 30). */
@Composable
private fun AgeBar(days: Long, tone: BvTone) {
    val fill = tone.colors().accent
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val frac = (days.coerceIn(0, 30) / 30f)
    val mark = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.semantics { contentDescription = "Umur manifest $days hari dari batas 30 hari" }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Canvas(Modifier.fillMaxWidth().height(8.dp)) {
            drawRoundRect(track, cornerRadius = CornerRadius(4.dp.toPx()))
            drawRoundRect(fill, size = Size(size.width * frac, size.height), cornerRadius = CornerRadius(4.dp.toPx()))
            listOf(7f / 30, 1f).forEach { f -> drawLine(mark, Offset(size.width * f - 1.dp.toPx(), 0f), Offset(size.width * f - 1.dp.toPx(), size.height), 2.dp.toPx()) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0", style = MaterialTheme.typography.labelSmall, color = mark)
            Text("7 hari: peringatan", style = MaterialTheme.typography.labelSmall, color = mark)
            Text("30: blokir", style = MaterialTheme.typography.labelSmall, color = mark)
        }
    }
}

/** Mockup 04: aturan yang lolos ✓, yang gagal ✗, sisanya belum diperiksa. Manifest ditolak tidak pernah dipakai sebagian. */
@Composable
private fun RejectedDialog(failed: ManifestRule, reason: String, onDismiss: () -> Unit, onPickOther: () -> Unit) {
    val rules = ManifestRule.entries.filter { it != ManifestRule.OTHER }
    val failIdx = rules.indexOf(failed)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(BvIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Manifest ditolak") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(reason, style = MaterialTheme.typography.bodyMedium)
                rules.forEachIndexed { i, r ->
                    val (mark, color) = when {
                        failIdx < 0 || i < failIdx -> (if (failIdx < 0) "–" else "✓") to MaterialTheme.status.safe
                        i == failIdx -> "✗" to MaterialTheme.colorScheme.error
                        else -> "–" to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(mark, color = color, style = MaterialTheme.typography.titleSmall)
                        Text(r.label, style = MaterialTheme.typography.bodySmall, color = if (i == failIdx) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onPickOther) { Text("Pilih file lain") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
    )
}
