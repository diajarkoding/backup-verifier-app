package com.diajarkoding.backupverifier.feature.log

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.HashTextStyle
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.StatusChip
import com.diajarkoding.backupverifier.core.designsystem.tabular
import com.diajarkoding.backupverifier.core.designsystem.asString
import androidx.compose.ui.res.stringResource

@Composable
fun LogScreen(onOpenBatch: (batchId: String, method: String) -> Unit, modifier: Modifier = Modifier, vm: LogViewModel = hiltViewModel()) {
    val items = vm.items.collectAsLazyPagingItems()
    val msg by vm.message.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(msg) { msg?.let { snack.showSnackbar(it.resolve(ctx)); vm.dismissMessage() } }
    val csvName = stringResource(R.string.log_csv_name)
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.export(uri) }
    androidx.compose.foundation.layout.Box(modifier) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            item(key = "head", contentType = "head") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        LogFilter.entries.forEachIndexed { i, f ->
                            SegmentedButton(selected = filter == f, onClick = { vm.setFilter(f) }, shape = SegmentedButtonDefaults.itemShape(i, LogFilter.entries.size), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp)) {
                                Text(stringResource(f.labelRes), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                        }
                    }
                    OutlinedButton(onClick = { create.launch(csvName) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.log_export)) }
                    if (items.itemCount == 0) Text(stringResource(R.string.log_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(
                count = items.itemCount,
                key = items.itemKey { if (it is LogRowUi.Batch) it.key else "m" + (it as LogRowUi.Month).title },
                contentType = items.itemContentType { if (it is LogRowUi.Batch) "batch" else "month" },
            ) { i ->
                when (val r = items[i]) {
                    is LogRowUi.Month -> Text(r.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.sm))
                    is LogRowUi.Batch -> SectionCard(Modifier.clickable { onOpenBatch(r.batchId, r.methodName) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            Column(Modifier.weight(1f)) {
                                Text(r.title.asString(), style = MaterialTheme.typography.titleSmall)
                                Text(r.subtitle.asString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (r.manual) StatusChip(stringResource(R.string.log_manual_chip), BvTone.Fresh)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                StatusChip(r.chip.asString(), if (r.problem) BvTone.Unsafe else BvTone.Safe)
                                Text(r.bytesText, style = MaterialTheme.typography.labelMedium.tabular())
                            }
                        }
                    }
                    null -> Unit
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
    }
}

/** Isi satu batch (FR-23): path saat itu, SHA-256, hasil. Hanya baca. */
@Composable
fun LogDetailScreen(modifier: Modifier = Modifier, vm: LogDetailViewModel = hiltViewModel()) {
    val items = vm.items.collectAsLazyPagingItems()
    LazyColumn(modifier, contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        items(count = items.itemCount, key = items.itemKey { it.id }, contentType = items.itemContentType { "row" }) { i ->
            items[i]?.let {
                SectionCard {
                    StatusChip(it.outcome.asString(), if (it.isProblem) BvTone.Unsafe else BvTone.Safe)
                    Text(it.path, style = MaterialTheme.typography.bodyMedium)
                    Text(it.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (it.manual) StatusChip(stringResource(R.string.log_manual_chip), BvTone.Fresh)
                    if (it.sha.isNotEmpty()) Text(it.sha, style = HashTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
