package com.diajarkoding.backupverifier.feature.trash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.diajarkoding.backupverifier.core.designsystem.asString
import androidx.compose.ui.res.stringResource
import com.diajarkoding.backupverifier.core.designsystem.R as Ds
import com.diajarkoding.backupverifier.core.designsystem.tabular

@Composable
fun TrashScreen(modifier: Modifier = Modifier, vm: TrashViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val items = vm.items.collectAsLazyPagingItems()
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        // Mengosongkan Sampah = penghapusan permanen, jadi tetap butuh ketik HAPUS (aturan S6).
        AlertDialog(
            onDismissRequest = { confirm = false; vm.setTyped("") },
            title = { Text(stringResource(R.string.trash_empty_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(stringResource(R.string.trash_empty_body, s.countText.asString()), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = s.typed, onValueChange = vm::setTyped, label = { Text(stringResource(R.string.trash_type_label)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { vm.emptyTrash(); confirm = false }, enabled = s.canEmpty) { Text(stringResource(R.string.trash_empty_confirm), color = if (s.canEmpty) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) } },
            dismissButton = { TextButton(onClick = { confirm = false; vm.setTyped("") }) { Text(stringResource(Ds.string.bv_cancel)) } },
        )
    }
    LazyColumn(modifier, contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        item(key = "head", contentType = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Banner(stringResource(R.string.trash_location), BvTone.Neutral, title = s.countText.asString())
                if (s.empty) SectionCard { Text(stringResource(R.string.trash_is_empty), style = MaterialTheme.typography.titleMedium) }
                s.message?.let { Banner(it.asString(), BvTone.Neutral) }
            }
        }
        items(count = items.itemCount, key = items.itemKey { it.batchId }, contentType = items.itemContentType { "batch" }) { i ->
            items[i]?.let { b ->
                SectionCard {
                    Text(b.title, style = MaterialTheme.typography.titleSmall)
                    Text(b.subtitle.asString(), style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { vm.restoreBatch(b.batchId) }, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.trash_restore_batch)) }
                }
            }
        }
        if (!s.empty) item(key = "foot", contentType = "foot") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Button(onClick = vm::restoreAll, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.trash_restore_all)) }
                OutlinedButton(onClick = { confirm = true }, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.trash_empty_all), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
