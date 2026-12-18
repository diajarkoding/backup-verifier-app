package com.diajarkoding.backupverifier.feature.results

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.SectionTitle
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.StatusChip
import com.diajarkoding.backupverifier.core.designsystem.SummaryCard
import com.diajarkoding.backupverifier.core.designsystem.tabular

internal fun Tone.toBv(): BvTone = when (this) {
    Tone.GREEN -> BvTone.Safe
    Tone.YELLOW -> BvTone.Fresh
    Tone.RED -> BvTone.Unsafe
    Tone.NEUTRAL -> BvTone.Pending
}

/** Ringkasan (dashboard). Tidak ada tombol hapus langsung: hapus selalu lewat verifikasi penuh. */
@Composable
fun ResultsScreen(onUnsafe: () -> Unit, onFolder: (String) -> Unit, onScan: () -> Unit, onVerify: () -> Unit, modifier: Modifier = Modifier, vm: ResultsViewModel = hiltViewModel()) {
    val s by vm.summary.collectAsStateWithLifecycle()
    val folders = vm.folders.collectAsLazyPagingItems()
    LazyColumn(modifier, contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        s.banner?.let { b -> item(key = "banner", contentType = "banner") { Banner(b, BvTone.Error, title = "Perhatian") } }
        item(key = "actions", contentType = "actions") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedButton(onClick = onScan, modifier = Modifier.weight(1f)) { Text("Pindai ulang") }
                Button(onClick = onVerify, modifier = Modifier.weight(1f)) { Text("Verifikasi & hapus") }
            }
        }
        item(key = "cards", contentType = "cards") {
            // Grid 2x2; satu kolom bila font diperbesar agar teks tidak terpotong.
            val oneColumn = LocalDensity.current.fontScale > 1.3f
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                s.cards.chunked(if (oneColumn) 1 else 2).forEach { rowCards ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.height(IntrinsicSize.Max)) {
                        rowCards.forEach { c -> SummaryCard(c.title, c.filesText, c.bytesText, c.note, c.tone.toBv(), Modifier.weight(1f).fillMaxHeight()) }
                    }
                }
            }
        }
        s.excludedText?.let { t -> item(key = "excluded", contentType = "note") { Text(t, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        item(key = "days", contentType = "days") { DaysStepper(s.newFileDays, vm::setDays) }
        item(key = "unsafe-btn", contentType = "button") { OutlinedButton(onClick = onUnsafe, modifier = Modifier.fillMaxWidth()) { Text("Lihat yang belum aman / ekspor CSV") } }
        item(key = "folders-title", contentType = "title") { SectionTitle("Per folder (terbesar dulu)") }
        items(count = folders.itemCount, key = folders.itemKey { it.key }, contentType = folders.itemContentType { "folder" }) { i ->
            folders[i]?.let { FolderItem(it, onClick = { onFolder(it.key) }) }
        }
    }
}

@Composable
private fun DaysStepper(days: Int, onChange: (Int) -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Column(Modifier.weight(1f)) {
                Text("Batas file baru", style = MaterialTheme.typography.titleSmall)
                Text("Dianggap baru jika < $days hari", style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = { onChange(days - 5) }, enabled = days > 0) { Text("−5") }
            OutlinedButton(onClick = { onChange(days + 5) }, enabled = days < 90) { Text("+5") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderItem(f: FolderUi, onClick: () -> Unit) {
    SectionCard(Modifier.clickable(onClick = onClick)) {
        Text(f.title, style = MaterialTheme.typography.titleSmall)
        Text(f.totalText, style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Arti selalu ada di teks ("Siap", "Baru", "Kemungkinan", "Belum aman"); warna hanya penegas.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            f.chips.forEach { ch -> StatusChip(ch.text, ch.tone.toBv()) }
        }
    }
}
