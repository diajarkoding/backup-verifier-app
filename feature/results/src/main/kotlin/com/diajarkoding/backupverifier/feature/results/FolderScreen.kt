package com.diajarkoding.backupverifier.feature.results

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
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
import com.diajarkoding.backupverifier.core.model.Format
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BottomActionBar
import com.diajarkoding.backupverifier.core.designsystem.BvCollapsingScaffold
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.StatusChip
import com.diajarkoding.backupverifier.core.designsystem.tabular

/** Daftar file per folder dengan seleksi. Default tidak ada yang terpilih; tidak ada thumbnail (performa daftar). */
@Composable
fun FolderScreen(onBack: () -> Unit, onOpenFile: (Long) -> Unit, onVerify: () -> Unit, modifier: Modifier = Modifier, vm: FolderViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val rows = vm.rows.collectAsLazyPagingItems()
    val filter by vm.filter.collectAsStateWithLifecycle()
    BvCollapsingScaffold(
        title = s.title.asString(), onBack = onBack, modifier = modifier,
        bottomBar = {
            BottomActionBar {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.results_selected, s.selectedCount), style = MaterialTheme.typography.titleSmall.tabular())
                    Text(s.selectedBytesText, style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (s.selectedCount > 0) TextButton(onClick = vm::clear) { Text(stringResource(Ds.string.bv_cancel)) }
                Button(onClick = onVerify, enabled = s.selectedCount > 0) { Text(stringResource(R.string.results_verify_review)) }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding() + Spacing.lg)) {
            item(key = "info", contentType = "info") {
                Banner(stringResource(R.string.results_folder_info), BvTone.Pending, Modifier.padding(Spacing.screenPadding))
            }
            item(key = "filters", contentType = "filters") {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.screenPadding), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    FolderFilter.entries.forEach { f -> FilterChip(selected = filter == f, onClick = { vm.setFilter(f) }, label = { Text(stringResource(f.labelRes)) }) }
                }
            }
            if (rows.itemCount == 0) item(key = "empty", contentType = "empty") {
                Text(stringResource(R.string.results_folder_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Spacing.screenPadding))
            }
            items(
                count = rows.itemCount,
                key = rows.itemKey { if (it is FolderRowUi.File) "f${it.id}" else "h${(it as FolderRowUi.Header).grp}" },
                contentType = rows.itemContentType { if (it is FolderRowUi.File) "file" else "header" },
            ) { i ->
                when (val r = rows[i]) {
                    is FolderRowUi.Header -> s.groups[r.grp]?.let { g -> GroupHeader(g) { vm.toggleGroup(g.grp) } }
                    is FolderRowUi.File -> FileRow(r, r.id in s.selectedIds, onToggle = { vm.toggle(r) }, onOpen = { onOpenFile(r.id) })
                    null -> Unit
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(g: GroupUi, onToggle: () -> Unit) {
    val state = when { g.selected == 0 -> ToggleableState.Off; g.selected.toLong() >= g.count -> ToggleableState.On; else -> ToggleableState.Indeterminate }
    val tone = when (g.grp) { Grp.READY -> BvTone.Safe; Grp.RECENT -> BvTone.Fresh; else -> BvTone.Pending }
    val title = g.title.asString()
    val groupDesc = stringResource(R.string.results_group_desc, title, pluralStringResource(Ds.plurals.bv_files, g.count.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(), Format.count(g.count)), g.bytesText)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(start = Spacing.sm, end = Spacing.screenPadding, top = Spacing.xs, bottom = Spacing.xs).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TriStateCheckbox(
            state = state, onClick = null, modifier = Modifier.padding(Spacing.md)
                .semantics { contentDescription = groupDesc },
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(g.note.asString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StatusChip("${Format.count(g.count)} · ${g.bytesText}", tone)
    }
}

@Composable
private fun FileRow(f: FolderRowUi.File, selected: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    val stateDesc = stringResource(if (selected) R.string.results_state_selected else R.string.results_state_unselected)
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onOpen).padding(end = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = selected, onCheckedChange = { onToggle() },
            modifier = Modifier.padding(horizontal = Spacing.sm).semantics { stateDescription = stateDesc },
        )
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(f.detail.asString(), style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (f.recent) StatusChip(stringResource(R.string.results_chip_new), BvTone.Fresh)
    }
}
