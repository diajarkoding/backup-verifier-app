package com.diajarkoding.backupverifier.feature.results

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.diajarkoding.backupverifier.core.designsystem.asString
import com.diajarkoding.backupverifier.core.designsystem.R as Ds
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.HashTextStyle
import com.diajarkoding.backupverifier.core.designsystem.KeyValueRow
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.SectionTitle
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.StatusChip

/** Detail file & bukti hash. Hanya baca; tidak ada aksi hapus di sini. */
@Composable
fun FileDetailScreen(modifier: Modifier = Modifier, vm: FileDetailViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    when (val s = st) {
        DetailState.Loading -> Text(stringResource(R.string.results_loading), modifier.padding(ScreenPadding))
        DetailState.NotFound -> Banner(stringResource(R.string.results_detail_gone), BvTone.Fresh, modifier.padding(ScreenPadding))
        is DetailState.Ready -> Content(s.ui, modifier)
    }
}

@Composable
private fun Content(u: FileDetailUi, modifier: Modifier) {
    val clip = LocalClipboardManager.current
    val hashDesc = stringResource(R.string.results_detail_hash_desc)
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(u.name, style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatusChip(u.statusText.asString(), u.tone.toBv())
            StatusChip(u.sizeText, BvTone.Neutral)
        }
        u.note?.let { Banner(it.asString(), u.noteTone.toBv(), title = stringResource(R.string.results_detail_error)) }
        SectionTitle(stringResource(R.string.results_detail_location))
        SectionCard {
            Text(stringResource(R.string.results_detail_on_phone), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(u.phonePath, style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.results_detail_in_backup), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(u.backupPath ?: stringResource(R.string.results_detail_not_found), style = MaterialTheme.typography.bodyMedium)
            if (u.backupPath != null && u.backupPath != u.phonePath) Text(stringResource(R.string.results_detail_path_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            u.copiesText?.let { Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            KeyValueRow(stringResource(R.string.results_detail_modified), u.modifiedText)
        }
        SectionTitle(stringResource(R.string.results_detail_evidence))
        SectionCard {
            u.steps.forEach { step ->
                val tone = when (step.state) { StepState.DONE -> BvTone.Safe; StepState.FAILED -> BvTone.Error; StepState.PENDING -> BvTone.Neutral }
                Text(step.title.asString(), style = MaterialTheme.typography.titleSmall)
                StatusChip(step.stateText.asString(), tone)
                step.detail?.let { Text(it, style = HashTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        u.hash?.let { h ->
            SectionCard {
                Text("SHA-256", style = MaterialTheme.typography.titleSmall)
                Text(h, style = HashTextStyle, modifier = Modifier.semantics { contentDescription = hashDesc })
                u.hashedAtText?.let { Text(stringResource(R.string.results_detail_hashed_at, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                OutlinedButton(onClick = { clip.setText(AnnotatedString(h.replace(" ", ""))) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.results_detail_copy_hash)) }
            }
        }
    }
}
