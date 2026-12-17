package com.diajarkoding.backupverifier.feature.results

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey

internal fun toneColor(t: Tone, dark: Boolean): Color = when (t) {
    Tone.GREEN -> if (dark) Color(0xFF1F3D24) else Color(0xFFD7F0DA)
    Tone.YELLOW -> if (dark) Color(0xFF4A4217) else Color(0xFFFFF3C4)
    Tone.RED -> if (dark) Color(0xFF4A1F1F) else Color(0xFFFFDAD6)
    Tone.NEUTRAL -> if (dark) Color(0xFF2B2F36) else Color(0xFFE6E9EE)
}

@Composable
fun ResultsScreen(onUnsafe: () -> Unit, vm: ResultsViewModel = hiltViewModel()) {
    val s by vm.summary.collectAsStateWithLifecycle()
    val folders = vm.folders.collectAsLazyPagingItems()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "title", contentType = "title") { Text("Hasil pemindaian", style = MaterialTheme.typography.headlineMedium) }
        s.banner?.let { b -> item(key = "banner", contentType = "banner") { Text(b, color = MaterialTheme.colorScheme.error) } }
        item(key = "days", contentType = "days") { DaysStepper(s.newFileDays, vm::setDays) }
        items(s.cards, key = { it.category.name }, contentType = { "card" }) { SummaryCard(it) }
        s.excludedText?.let { t -> item(key = "excluded", contentType = "note") { Text(t, style = MaterialTheme.typography.bodySmall) } }
        item(key = "unsafe-btn", contentType = "button") { OutlinedButton(onClick = onUnsafe, modifier = Modifier.fillMaxWidth()) { Text("Lihat yang belum aman / ekspor CSV") } }
        item(key = "folders-title", contentType = "title") { Text("Per folder (terbesar dulu)", style = MaterialTheme.typography.titleMedium) }
        items(count = folders.itemCount, key = folders.itemKey { it.key }, contentType = folders.itemContentType { "folder" }) { i ->
            folders[i]?.let { FolderItem(it) }
        }
    }
}

@Composable
private fun DaysStepper(days: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("File dianggap baru jika < $days hari", modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { onChange(days - 5) }, enabled = days > 0) { Text("−5") }
        OutlinedButton(onClick = { onChange(days + 5) }, enabled = days < 90) { Text("+5") }
    }
}

@Composable
private fun SummaryCard(c: CardUi) {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    Card(colors = CardDefaults.cardColors(containerColor = toneColor(c.tone, dark), contentColor = MaterialTheme.colorScheme.onSurface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(c.title, style = MaterialTheme.typography.titleSmall)
            Text("${c.filesText} · ${c.bytesText}", style = MaterialTheme.typography.headlineSmall)
            Text(c.note, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun FolderItem(f: FolderUi) {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(f.title, style = MaterialTheme.typography.titleSmall)
            Text(f.totalText, style = MaterialTheme.typography.bodySmall)
            // Arti selalu ada di teks ("Siap", "Baru", "Kemungkinan", "Belum aman"); warna hanya penegas.
            f.chips.forEach { ch ->
                Text(
                    ch.text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                        .background(toneColor(ch.tone, dark), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}
