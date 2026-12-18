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
        DetailState.Loading -> Text("Memuat…", modifier.padding(ScreenPadding))
        DetailState.NotFound -> Banner("File ini tidak ada lagi di hasil pemindaian (mungkin pemindaian ulang menghapusnya).", BvTone.Fresh, modifier.padding(ScreenPadding))
        is DetailState.Ready -> Content(s.ui, modifier)
    }
}

@Composable
private fun Content(u: FileDetailUi, modifier: Modifier) {
    val clip = LocalClipboardManager.current
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(u.name, style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatusChip(u.statusText, u.tone.toBv())
            StatusChip(u.sizeText, BvTone.Neutral)
        }
        u.error?.let { Banner(it, BvTone.Error, title = "Catatan galat") }
        SectionTitle("Lokasi")
        SectionCard {
            Text("Di HP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(u.phonePath, style = MaterialTheme.typography.bodyMedium)
            Text("Di backup", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(u.backupPath ?: "Tidak ditemukan", style = MaterialTheme.typography.bodyMedium)
            if (u.backupPath != null && u.backupPath != u.phonePath) Text("Path berbeda tidak masalah; yang dibandingkan adalah isi file.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            KeyValueRow("Terakhir diubah", u.modifiedText)
        }
        SectionTitle("Bukti verifikasi")
        SectionCard {
            u.steps.forEach { step ->
                val tone = when (step.state) { StepState.DONE -> BvTone.Safe; StepState.FAILED -> BvTone.Error; StepState.PENDING -> BvTone.Neutral }
                Text(step.title, style = MaterialTheme.typography.titleSmall)
                StatusChip(step.stateText, tone)
                step.detail?.let { Text(it, style = HashTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        u.hash?.let { h ->
            SectionCard {
                Text("SHA-256", style = MaterialTheme.typography.titleSmall)
                Text(h, style = HashTextStyle, modifier = Modifier.semantics { contentDescription = "SHA-256, 64 karakter. Gunakan tombol Salin hash." })
                u.hashedAtText?.let { Text("Dihitung $it · berlaku 24 jam", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                OutlinedButton(onClick = { clip.setText(AnnotatedString(h.replace(" ", ""))) }, modifier = Modifier.fillMaxWidth()) { Text("Salin hash") }
            }
        }
    }
}
