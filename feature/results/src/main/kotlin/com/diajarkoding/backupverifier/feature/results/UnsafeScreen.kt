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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import com.diajarkoding.backupverifier.core.data.delete.ManualScope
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
import com.diajarkoding.backupverifier.core.designsystem.BottomActionBar
import com.diajarkoding.backupverifier.core.designsystem.BvCollapsingScaffold
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.StatusChip
import com.diajarkoding.backupverifier.core.designsystem.tabular
import com.diajarkoding.backupverifier.core.model.UnsafeReason
import kotlinx.collections.immutable.ImmutableList

/** Belum aman: tab per alasan; isi tab = folder terakhir. Ekspor CSV menempel di bawah. */
@Composable
fun UnsafeScreen(onBack: () -> Unit, onFolder: (dir: String, reason: UnsafeReason) -> Unit, modifier: Modifier = Modifier, vm: UnsafeViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val folders = vm.items.collectAsLazyPagingItems()
    val csvName = stringResource(R.string.results_csv_name)
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.export(uri) }
    val mvm: ManualDeleteViewModel = hiltViewModel()
    val md by mvm.state.collectAsStateWithLifecycle()
    ManualDeleteDialog(md, onDismiss = mvm::dismiss, onConfirm = mvm::confirm)
    BvCollapsingScaffold(
        title = stringResource(R.string.results_card_unsafe), onBack = onBack, modifier = modifier,
        tabs = { ReasonTabs(s.tabs, s.selected, vm::select) },
        bottomBar = {
            BottomActionBar {
                Button(
                    onClick = { create.launch(csvName) }, enabled = !s.exporting && s.tabs.any { it.count > 0 },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(if (s.exporting) R.string.results_exporting else R.string.results_export_csv)) }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = pad.plusScreen(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            item(key = "banner", contentType = "banner") { Banner(stringResource(R.string.results_unsafe_banner), BvTone.Unsafe) }
            s.message?.let { m -> item(key = "msg", contentType = "msg") { Text(m.asString(), style = MaterialTheme.typography.bodySmall) } }
            md.result?.let { r -> item(key = "mresult", contentType = "msg") { Banner(r.asString(), BvTone.Pending) } }
            items(count = folders.itemCount, key = folders.itemKey { it.key }, contentType = folders.itemContentType { "folder" }) { i ->
                folders[i]?.let { f -> CatFolderItem(f, onClick = { onFolder(f.key, s.selected) }, onManualDelete = { mvm.open(ManualScope.Folder(s.selected, f.key)) }) }
            }
        }
    }
}

/** File "Belum aman" di satu folder (untuk satu alasan). Ketuk file -> detail; kotak centang -> hapus manual (tanpa bukti backup). */
@Composable
fun UnsafeFilesScreen(onBack: () -> Unit, onOpen: (Long) -> Unit, modifier: Modifier = Modifier, vm: UnsafeFilesViewModel = hiltViewModel()) {
    val items = vm.items.collectAsLazyPagingItems()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val mvm: ManualDeleteViewModel = hiltViewModel()
    val md by mvm.state.collectAsStateWithLifecycle()
    ManualDeleteDialog(md, onDismiss = mvm::dismiss, onConfirm = { p, t -> mvm.confirm(p, t); vm.clearSelection() })
    BvCollapsingScaffold(
        title = vm.title.asString(), onBack = onBack, modifier = modifier,
        bottomBar = {
            BottomActionBar {
                Text(stringResource(R.string.results_selected, selected.size), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall.tabular())
                TextButton(onClick = { mvm.open(ManualScope.Folder(vm.reason, vm.folder)) }) { Text(stringResource(R.string.results_manual_all_in_folder)) }
                Button(onClick = { mvm.open(ManualScope.Files(selected)) }, enabled = selected.isNotEmpty()) { Text(stringResource(R.string.results_manual_action)) }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = pad.plusScreen(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            item(key = "banner", contentType = "banner") { Banner(stringResource(R.string.results_unsafe_banner), BvTone.Unsafe) }
            md.result?.let { r -> item(key = "mresult", contentType = "msg") { Banner(r.asString(), BvTone.Pending) } }
            items(count = items.itemCount, key = items.itemKey { it.id }, contentType = items.itemContentType { "unsafe" }) { i ->
                items[i]?.let {
                    SectionCard(Modifier.clickable { onOpen(it.id) }) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(checked = it.id in selected, onCheckedChange = { _ -> vm.toggle(it.id) })
                            Column(Modifier.weight(1f)) {
                                Text(it.path.asString(), style = MaterialTheme.typography.bodyMedium)
                                Text(it.detail.asString(), style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                it.flag?.let { f -> StatusChip(f.asString(), BvTone.Fresh) }
                            }
                        }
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
