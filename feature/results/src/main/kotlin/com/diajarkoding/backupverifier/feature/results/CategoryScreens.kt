package com.diajarkoding.backupverifier.feature.results

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BottomActionBar
import com.diajarkoding.backupverifier.core.designsystem.BvCollapsingScaffold
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.asString
import com.diajarkoding.backupverifier.core.designsystem.tabular
import com.diajarkoding.backupverifier.core.model.ResultCategory

/** Isi padding Scaffold (top bar, bar bawah) digabung dengan padding layar, supaya item pertama/terakhir tidak tertutup. */
@Composable
internal fun PaddingValues.plusScreen(): PaddingValues {
    val dir = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(dir) + ScreenPadding.calculateStartPadding(dir),
        end = calculateEndPadding(dir) + ScreenPadding.calculateEndPadding(dir),
        top = calculateTopPadding() + Spacing.md,
        bottom = calculateBottomPadding() + Spacing.md,
    )
}

/** Satu folder di halaman kategori. Mengetuknya membuka daftar file folder itu. */
@Composable
internal fun CatFolderItem(f: CatFolderUi, onClick: () -> Unit, onManualDelete: (() -> Unit)? = null) {
    SectionCard(Modifier.clickable(onClick = onClick)) {
        Text(f.title.asString(), style = MaterialTheme.typography.titleSmall)
        Text(f.detail.asString(), style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onManualDelete != null) androidx.compose.material3.TextButton(onClick = onManualDelete) { Text(stringResource(R.string.results_manual_action)) }
    }
}

/** Halaman kategori Siap dihapus / Masih baru / Kemungkinan cocok: folder terakhir dulu, file setelah folder diketuk. */
@Composable
fun CategoryScreen(
    onBack: () -> Unit, onFolder: (dir: String, cat: ResultCategory) -> Unit, onVerify: () -> Unit,
    modifier: Modifier = Modifier, vm: CategoryViewModel = hiltViewModel(),
) {
    val title by vm.title.collectAsStateWithLifecycle()
    val folders = vm.folders.collectAsLazyPagingItems()
    BvCollapsingScaffold(
        title = title.asString(), onBack = onBack, modifier = modifier,
        bottomBar = {
            // "Masih baru" sengaja tanpa tombol semua: file baru hanya diproses lewat pilihan eksplisit (B10.3).
            if (vm.category != ResultCategory.RECENT) BottomActionBar {
                Button(onClick = onVerify, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.results_verify_review)) }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = pad.plusScreen(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            item(key = "info", contentType = "info") { Banner(stringResource(R.string.results_category_info), BvTone.Pending) }
            if (folders.itemCount == 0) item(key = "empty", contentType = "empty") {
                Text(stringResource(R.string.results_category_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(count = folders.itemCount, key = folders.itemKey { it.key }, contentType = folders.itemContentType { "folder" }) { i ->
                folders[i]?.let { f -> CatFolderItem(f, onClick = { onFolder(f.key, vm.category) }) }
            }
        }
    }
}
