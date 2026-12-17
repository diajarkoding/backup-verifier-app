package com.diajarkoding.backupverifier.feature.results

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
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
import com.diajarkoding.backupverifier.core.model.UnsafeReason
import kotlinx.collections.immutable.ImmutableList

@Composable
fun UnsafeScreen(vm: UnsafeViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val items = vm.items.collectAsLazyPagingItems()
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.export(uri) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Belum aman", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp))
        ReasonTabs(s.tabs, s.selected, vm::select)
        Button(
            onClick = { create.launch("belum-aman.csv") }, enabled = !s.exporting && s.tabs.any { it.count > 0 },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) { Text(if (s.exporting) "Mengekspor…" else "Ekspor semua alasan ke CSV") }
        s.message?.let { Text(it, modifier = Modifier.padding(horizontal = 16.dp)) }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(count = items.itemCount, key = items.itemKey { it.id }, contentType = items.itemContentType { "unsafe" }) { i ->
                items[i]?.let {
                    Column {
                        Text(it.path, style = MaterialTheme.typography.bodyMedium)
                        Text(it.detail, style = MaterialTheme.typography.bodySmall)
                        it.flag?.let { f -> Text(f, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary) }
                    }
                }
            }
        }
    }
}

/** Dipisah agar bisa diuji sendiri: PrimaryScrollableTabRow crash (IndexOutOfBounds) bila tab kosong, jadi tidak dirender saat kosong. */
@Composable
fun ReasonTabs(tabs: ImmutableList<ReasonTab>, selected: UnsafeReason, onSelect: (UnsafeReason) -> Unit) {
    if (tabs.isEmpty()) return
    PrimaryScrollableTabRow(selectedTabIndex = tabs.indexOfFirst { it.reason == selected }.coerceAtLeast(0)) {
        tabs.forEach { t ->
            Tab(selected = t.reason == selected, onClick = { onSelect(t.reason) }, text = { Text("${t.title} (${t.countText})") })
        }
    }
}
