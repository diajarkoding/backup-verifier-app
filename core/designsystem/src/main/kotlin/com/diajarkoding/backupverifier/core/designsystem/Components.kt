package com.diajarkoding.backupverifier.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Nada semantik. Arti selalu dibawa teks; warna hanya penegas (WCAG 1.4.1). */
@Immutable
enum class BvTone { Safe, Fresh, Pending, Unsafe, Error, Neutral }

@Immutable
data class ToneColors(val container: Color, val content: Color, val accent: Color)

@Composable
fun BvTone.colors(): ToneColors {
    val s = MaterialTheme.status
    val c = MaterialTheme.colorScheme
    return when (this) {
        BvTone.Safe -> ToneColors(s.safeContainer, s.onSafeContainer, s.safe)
        BvTone.Fresh -> ToneColors(s.freshContainer, s.onFreshContainer, s.fresh)
        BvTone.Pending -> ToneColors(s.pendingContainer, s.onPendingContainer, s.pending)
        BvTone.Unsafe -> ToneColors(s.unsafeContainer, s.onUnsafeContainer, s.unsafe)
        BvTone.Error -> ToneColors(c.errorContainer, c.onErrorContainer, c.error)
        BvTone.Neutral -> ToneColors(c.surfaceContainerHigh, c.onSurface, c.onSurfaceVariant)
    }
}

/** Chip status: teks + warna. Ikon opsional lewat [leading] (contentDescription null). */
@Composable
fun StatusChip(text: String, tone: BvTone, modifier: Modifier = Modifier) {
    val col = tone.colors()
    val glyph = when (tone) {
        BvTone.Safe -> BvIcons.Check
        BvTone.Unsafe, BvTone.Error -> BvIcons.Warning
        BvTone.Fresh -> BvIcons.History
        else -> null
    }
    Surface(modifier, shape = StatusChipShape, color = col.container, contentColor = col.content) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            // Ikon dekoratif: arti sudah ada di teks (contentDescription = null).
            if (glyph != null) Icon(glyph, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium.tabular(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Kartu ringkasan berwarna (judul, nilai besar, catatan). Dibaca TalkBack sebagai satu kesatuan. */
@Composable
fun SummaryCard(title: String, value: String, supporting: String, note: String, tone: BvTone, modifier: Modifier = Modifier) {
    val col = tone.colors()
    Card(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = col.container, contentColor = col.content),
    ) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(value, style = MaterialTheme.typography.headlineSmall.tabular())
            Text(supporting, style = MaterialTheme.typography.labelLarge.tabular())
            Text(note, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Banner informasi / peringatan / error di dalam layar. */
@Composable
fun Banner(text: String, tone: BvTone, modifier: Modifier = Modifier, title: String? = null) {
    val col = tone.colors()
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = col.container, contentColor = col.content) {
        Column(Modifier.padding(Spacing.md + 2.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = modifier.padding(top = Spacing.sm))
}

@Composable
fun KeyValueRow(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.tabular(), color = valueColor)
    }
}

/** Kartu netral (surfaceContainerLow) dengan padding standar. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { content() }
    }
}

/** Padding layar standar untuk daftar. */
val ScreenPadding = PaddingValues(horizontal = Spacing.screenPadding, vertical = Spacing.lg)

