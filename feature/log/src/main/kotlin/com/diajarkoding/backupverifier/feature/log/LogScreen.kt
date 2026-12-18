package com.diajarkoding.backupverifier.feature.log

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
import com.diajarkoding.backupverifier.core.designsystem.StatusChip

@Composable
fun LogScreen(modifier: Modifier = Modifier, vm: LogViewModel = hiltViewModel()) {
    val items = vm.items.collectAsLazyPagingItems()
    val msg by vm.message.collectAsStateWithLifecycle()
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.export(uri) }
    LazyColumn(modifier, contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        item(key = "head", contentType = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedButton(onClick = { create.launch("riwayat-hapus.csv") }, modifier = Modifier.fillMaxWidth()) { Text("Ekspor riwayat ke CSV") }
                msg?.let { Banner(it, BvTone.Neutral) }
                if (items.itemCount == 0) Text("Belum ada penghapusan.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(count = items.itemCount, key = items.itemKey { it.id }, contentType = items.itemContentType { "log" }) { i ->
            items[i]?.let {
                SectionCard {
                    StatusChip(it.title, if (it.isProblem) BvTone.Error else BvTone.Neutral)
                    Text(it.path, style = MaterialTheme.typography.bodyMedium)
                    Text(it.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
