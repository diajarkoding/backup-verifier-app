package com.diajarkoding.backupverifier.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Kerangka layar dengan top bar yang terdorong ke atas saat daftar di-scroll (padanan SliverAppBar). Baris [tabs] berada di bawah
 * top bar dan tetap terlihat. [bottomBar] menempel di bawah dan tidak ikut scroll. Layar ini memegang sendiri semua inset sistem,
 * jadi rute yang memakainya tidak boleh diberi padding inset oleh Scaffold induk.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BvCollapsingScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    tabs: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val behavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    Scaffold(
        modifier.nestedScroll(behavior.nestedScrollConnection),
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(BvIcons.Back, contentDescription = stringResource(R.string.bv_back)) } },
                    scrollBehavior = behavior,
                )
                tabs?.invoke()
            }
        },
        bottomBar = { bottomBar?.invoke() },
        content = content,
    )
}

/** Bar aksi bawah yang menempel; latar mengisi area di bawah bar navigasi sistem, isinya berhenti di atasnya. */
@Composable
fun BottomActionBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), tonalElevation = 3.dp) {
        Row(
            Modifier.navigationBarsPadding().padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            content = content,
        )
    }
}
