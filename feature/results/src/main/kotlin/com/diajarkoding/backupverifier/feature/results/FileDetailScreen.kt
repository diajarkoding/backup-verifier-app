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
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext

/** Detail file & bukti hash. Hanya baca; tidak ada aksi hapus di sini. */
@Composable
fun FileDetailScreen(modifier: Modifier = Modifier, vm: FileDetailViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    when (val s = st) {
        DetailState.Loading -> Text(stringResource(R.string.results_loading), modifier.padding(ScreenPadding))
        DetailState.NotFound -> Banner(stringResource(R.string.results_detail_gone), BvTone.Fresh, modifier.padding(ScreenPadding))
        is DetailState.Ready -> {
            val preview by vm.preview.collectAsStateWithLifecycle()
            Content(s.ui, preview, vm::pdfStep, modifier)
        }
    }
}

@Composable
private fun Content(u: FileDetailUi, preview: PreviewState, onPdfStep: (Int) -> Unit, modifier: Modifier) {
    val clip = LocalClipboardManager.current
    val hashDesc = stringResource(R.string.results_detail_hash_desc)
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(u.name, style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatusChip(u.statusText.asString(), u.tone.toBv())
            StatusChip(u.sizeText, BvTone.Neutral)
        }
        if (u.absPath.isNotEmpty()) PreviewSection(u.absPath, preview, onPdfStep)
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

/** Pratinjau + Buka dengan / Bagikan. Hanya baca: tidak mengubah file maupun status verifikasi. */
@Composable
private fun PreviewSection(path: String, preview: PreviewState, onPdfStep: (Int) -> Unit) {
    val ctx = LocalContext.current
    var result by remember { mutableStateOf<OpenResult?>(null) }
    val chooser = stringResource(R.string.results_open_chooser)
    SectionTitle(stringResource(R.string.results_preview))
    SectionCard {
        when (preview) {
            PreviewState.Loading -> Box(Modifier.fillMaxWidth().padding(Spacing.lg), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            PreviewState.Unavailable -> Text(stringResource(R.string.results_preview_unavailable), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            is PreviewState.Image -> Image(preview.bitmap.asImageBitmap(), contentDescription = stringResource(R.string.results_preview_image_desc), Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
            is PreviewState.Video -> {
                preview.bitmap?.let { Image(it.asImageBitmap(), contentDescription = stringResource(R.string.results_preview_video_desc), Modifier.fillMaxWidth(), contentScale = ContentScale.Fit) }
                preview.durationMs?.let { Text(stringResource(R.string.results_preview_duration, PreviewRules.duration(it)), style = MaterialTheme.typography.bodySmall) }
                Text(stringResource(R.string.results_preview_play_elsewhere), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is PreviewState.Audio -> {
                Text(preview.title ?: path.substringAfterLast('/'), style = MaterialTheme.typography.titleSmall)
                preview.artist?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                preview.durationMs?.let { Text(stringResource(R.string.results_preview_duration, PreviewRules.duration(it)), style = MaterialTheme.typography.bodySmall) }
                Text(stringResource(R.string.results_preview_play_elsewhere), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is PreviewState.Pdf -> {
                Image(preview.bitmap.asImageBitmap(), contentDescription = stringResource(R.string.results_preview_pdf_desc, preview.page + 1), Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TextButton(onClick = { onPdfStep(-1) }, enabled = preview.page > 0) { Text(stringResource(R.string.results_preview_prev)) }
                    Text(stringResource(R.string.results_preview_page, preview.page + 1, preview.pages), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { onPdfStep(1) }, enabled = preview.page + 1 < preview.pages) { Text(stringResource(R.string.results_preview_next)) }
                }
            }
            is PreviewState.Text -> {
                Text(preview.text, style = MaterialTheme.typography.bodySmall)
                if (preview.truncated) Text(stringResource(R.string.results_preview_truncated), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(onClick = { result = ExternalOpen.launch(ctx, path, share = false, chooserTitle = chooser) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.results_open_with)) }
            OutlinedButton(onClick = { result = ExternalOpen.launch(ctx, path, share = true, chooserTitle = chooser) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.results_share)) }
        }
        when (result) {
            OpenResult.NO_APP -> Text(stringResource(R.string.results_open_no_app), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            OpenResult.BLOCKED -> Text(stringResource(R.string.results_open_blocked), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            else -> Unit
        }
    }
}
