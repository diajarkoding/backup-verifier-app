package com.diajarkoding.backupverifier.feature.results

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.diajarkoding.backupverifier.core.designsystem.asString
import com.diajarkoding.backupverifier.core.designsystem.R as Ds
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.StatusChip
import com.diajarkoding.backupverifier.core.designsystem.tabular
import com.diajarkoding.backupverifier.core.model.UnsafeReason
import kotlinx.collections.immutable.ImmutableList

@Composable
fun UnsafeScreen(onOpen: (Long) -> Unit, modifier: Modifier = Modifier, vm: UnsafeViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val items = vm.items.collectAsLazyPagingItems()
    val csvName = stringResource(R.string.results_csv_name)
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.export(uri) }
    Column(modifier) {
        Banner(stringResource(R.string.results_unsafe_banner), BvTone.Unsafe, Modifier.padding(horizontal = Spacing.screenPadding, vertical = Spacing.sm))
        ReasonTabs(s.tabs, s.selected, vm::select)
        Button(
            onClick = { create.launch(csvName) }, enabled = !s.exporting && s.tabs.any { it.count > 0 },
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenPadding, vertical = Spacing.sm),
        ) { Text(stringResource(if (s.exporting) R.string.results_exporting else R.string.results_export_csv)) }
        s.message?.let { Text(it.asString(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = Spacing.screenPadding)) }
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            items(count = items.itemCount, key = items.itemKey { it.id }, contentType = items.itemContentType { "unsafe" }) { i ->
                items[i]?.let {
                    SectionCard(Modifier.clickable { onOpen(it.id) }) {
                        Text(it.path.asString(), style = MaterialTheme.typography.bodyMedium)
                        Text(it.detail.asString(), style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        it.flag?.let { f -> StatusChip(f.asString(), BvTone.Fresh) }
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
            Tab(selected = t.reason == selected, onClick = { onSelect(t.reason) }, text = { Text("${t.title.asString()} (${t.countText})") })
        }
    }
}
