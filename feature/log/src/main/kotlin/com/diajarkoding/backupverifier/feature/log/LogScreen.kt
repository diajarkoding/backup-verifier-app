package com.diajarkoding.backupverifier.feature.log

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey

@Composable
fun LogScreen(vm: LogViewModel = hiltViewModel()) {
    val items = vm.items.collectAsLazyPagingItems()
    val msg by vm.message.collectAsStateWithLifecycle()
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.export(uri) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "head", contentType = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Riwayat", style = MaterialTheme.typography.headlineMedium)
                Button(onClick = { create.launch("riwayat-hapus.csv") }, modifier = Modifier.fillMaxWidth()) { Text("Ekspor riwayat ke CSV") }
                msg?.let { Text(it) }
            }
        }
        items(count = items.itemCount, key = items.itemKey { it.id }, contentType = items.itemContentType { "log" }) { i ->
            items[i]?.let {
                Column {
                    Text(it.title, style = MaterialTheme.typography.titleSmall, color = if (it.isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    Text(it.path, style = MaterialTheme.typography.bodyMedium)
                    Text(it.detail, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
