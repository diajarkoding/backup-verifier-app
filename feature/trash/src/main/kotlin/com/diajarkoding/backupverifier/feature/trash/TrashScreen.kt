package com.diajarkoding.backupverifier.feature.trash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.tabular

@Composable
fun TrashScreen(modifier: Modifier = Modifier, vm: TrashViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val items = vm.items.collectAsLazyPagingItems()
    LazyColumn(modifier, contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        item(key = "head", contentType = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Banner("Dikosongkan hanya secara manual. Tidak ada pengosongan otomatis.", BvTone.Neutral, title = s.countText)
                if (s.empty) {
                    SectionCard { Text("Sampah kosong", style = MaterialTheme.typography.titleMedium) }
                } else {
                    Button(onClick = vm::restoreAll, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) { Text("Pulihkan semua") }
                    SectionCard {
                        OutlinedTextField(
                            value = s.typed, onValueChange = vm::setTyped, label = { Text("Ketik HAPUS untuk mengosongkan sampah") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = vm::emptyTrash, enabled = s.canEmpty, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                        ) { Text("Kosongkan sampah (permanen)") }
                    }
                }
                s.message?.let { Banner(it, BvTone.Neutral) }
            }
        }
        items(count = items.itemCount, key = items.itemKey { it.id }, contentType = items.itemContentType { "trash" }) { i ->
            items[i]?.let { t ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(t.path.substringAfterLast("/storage/emulated/0/"), style = MaterialTheme.typography.bodyMedium)
                            Text(t.sizeText, style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { vm.restore(t.id) }, enabled = !s.busy) { Text("Pulihkan") }
                    }
                }
            }
        }
    }
}
