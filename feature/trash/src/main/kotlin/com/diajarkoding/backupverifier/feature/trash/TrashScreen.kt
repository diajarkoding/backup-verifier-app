package com.diajarkoding.backupverifier.feature.trash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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

@Composable
fun TrashScreen(vm: TrashViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val items = vm.items.collectAsLazyPagingItems()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "head", contentType = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sampah aplikasi", style = MaterialTheme.typography.headlineMedium)
                Text(s.countText)
                Text("Dikosongkan hanya secara manual. Tidak ada pengosongan otomatis.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = vm::restoreAll, enabled = !s.busy && !s.empty, modifier = Modifier.fillMaxWidth()) { Text("Pulihkan semua") }
                OutlinedTextField(value = s.typed, onValueChange = vm::setTyped, label = { Text("Ketik HAPUS untuk mengosongkan sampah") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = vm::emptyTrash, enabled = s.canEmpty, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Kosongkan sampah (permanen)") }
                s.message?.let { Text(it) }
            }
        }
        items(count = items.itemCount, key = items.itemKey { it.id }, contentType = items.itemContentType { "trash" }) { i ->
            items[i]?.let { t ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(t.path.substringAfterLast("/storage/emulated/0/"), style = MaterialTheme.typography.bodyMedium)
                        Text(t.sizeText, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { vm.restore(t.id) }, enabled = !s.busy, modifier = Modifier.padding(start = 4.dp)) { Text("Pulihkan") }
                }
            }
        }
    }
}
