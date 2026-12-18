package com.diajarkoding.backupverifier.feature.delete

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.KeyValueRow
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.tabular
import com.diajarkoding.backupverifier.core.model.Format

/** Mockup 13. Layar ini muncul setelah eksekutor selesai (log sudah dicocokkan dengan aksi). */
@Composable
fun ResultScreen(onHome: () -> Unit, onTrash: () -> Unit, onHistory: () -> Unit, modifier: Modifier = Modifier, vm: ResultViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(s.loading) {
        if (!s.loading && s.canUndo) {
            if (snack.showSnackbar("${Format.count(s.ok)} file dipindah ke Sampah", "URUNGKAN", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) vm.undo()
        }
    }
    // Undo lewat tombol: Snackbar URUNGKAN yang masih tampil harus ditutup.
    LaunchedEffect(s.undone, s.undoing) { if (s.undone || s.undoing) snack.currentSnackbarData?.dismiss() }
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (!s.loading) {
                val head = when {
                    s.undone -> "Dipulihkan"
                    s.permanent -> "${s.okBytesText} dibebaskan"
                    else -> "${Format.count(s.ok)} file dipindah ke Sampah"
                }
                Text(head, style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (s.undone) "File dikembalikan ke lokasi asalnya." else if (s.permanent) "File sudah dihapus permanen." else "Ruang ${s.okBytesText} baru benar-benar bebas setelah Sampah dikosongkan.",
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SectionCard {
                    KeyValueRow("Berhasil", "${Format.count(s.ok)} · ${s.okBytesText}")
                    KeyValueRow("Dilewati (file berubah)", Format.count(s.skipped))
                    KeyValueRow("Gagal", Format.count(s.failed), valueColor = if (s.failed > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    if (s.inTrash >= 0) KeyValueRow("Masih di Sampah", Format.count(s.inTrash))
                    KeyValueRow("Batch", s.batchId)
                    Text(
                        if (s.pending == 0L) "Log penghapusan sudah dicocokkan: tidak ada entri tertunda." else "${s.pending} entri masih tertunda dan akan dicocokkan saat app dibuka lagi.",
                        style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (s.failed > 0 || s.skipped > 0) Banner("Sebagian file tidak diproses dan tidak disentuh. Alasannya ada di Riwayat.", BvTone.Fresh)
                s.message?.let { Banner(it, BvTone.Neutral) }
                Button(onClick = onHome, modifier = Modifier.fillMaxWidth()) { Text("Kembali ke Ringkasan") }
                OutlinedButton(onClick = onTrash, modifier = Modifier.fillMaxWidth()) { Text("Buka Sampah") }
                if (s.failed > 0) OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) { Text("Lihat di Riwayat") }
                if (s.canUndo) OutlinedButton(onClick = vm::undo, modifier = Modifier.fillMaxWidth()) { Text("Urungkan (pulihkan batch ini)") }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
    }
}
