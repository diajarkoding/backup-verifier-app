package com.diajarkoding.backupverifier

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diajarkoding.backupverifier.core.designsystem.KeyValueRow
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.SectionTitle
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.tabular

@Composable
fun SettingsScreen(modifier: Modifier = Modifier, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionTitle("Keselamatan")
        SectionCard {
            var drag by remember(s.newFileDays) { mutableFloatStateOf(s.newFileDays.toFloat()) }
            Text("File dianggap baru jika berumur < ${drag.toInt()} hari", style = MaterialTheme.typography.titleSmall.tabular())
            Text("File baru tidak ikut “Siap dihapus” dan dihitung terpisah. Rentang 0–90 hari.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = drag, onValueChange = { drag = it }, onValueChangeFinished = { vm.setDays(drag.toInt()) },
                valueRange = 0f..90f, steps = 89,
                modifier = Modifier.semantics { stateDescription = "${drag.toInt()} hari" },
            )
        }
        SectionCard {
            Text("Folder yang tidak pernah disentuh", style = MaterialTheme.typography.titleSmall)
            Text("🔒 Android/ · folder berawalan titik · file 0 byte", style = MaterialTheme.typography.bodyMedium)
            Text("Bawaan sistem dan tidak bisa diubah.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionCard {
            Text("Folder yang dikecualikan (buatan Anda)", style = MaterialTheme.typography.titleSmall)
            Text("Folder ini dan isinya dilewati pada pemindaian berikutnya. Contoh: Download/Sementara", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            s.excluded.forEach { path ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(path, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { vm.removeExcluded(path) }) { Text("Hapus") }
                }
            }
            var draft by remember { mutableStateOf("") }
            OutlinedTextField(
                value = draft, onValueChange = { draft = it }, singleLine = true, label = { Text("Path relatif dari root storage") },
                isError = s.error != null, supportingText = s.error?.let { e -> { Text(e) } }, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = { vm.addExcluded(draft); draft = "" }, enabled = draft.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Tambah pengecualian") }
        }
        SectionCard {
            Text("Metode hapus bawaan", style = MaterialTheme.typography.titleSmall)
            Text("Pindah ke Sampah (bisa dipulihkan). Hapus permanen selalu butuh ketik HAPUS.", style = MaterialTheme.typography.bodyMedium)
        }

        SectionTitle("Tampilan")
        SectionCard {
            Text("Tema", style = MaterialTheme.typography.titleSmall)
            val opts = listOf("system" to "Sistem", "light" to "Terang", "dark" to "Gelap")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                opts.forEachIndexed { i, (k, label) ->
                    SegmentedButton(
                        selected = s.themeMode == k, onClick = { vm.setTheme(k) },
                        shape = SegmentedButtonDefaults.itemShape(i, opts.size),
                    ) { Text(label) }
                }
            }
            val canDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Column(Modifier.weight(1f)) {
                    Text("Warna dinamis", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (canDynamic) "Ikuti warna wallpaper. Warna status (aman/peringatan) tetap konsisten." else "Butuh Android 12 atau lebih baru.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = s.dynamicColor && canDynamic, onCheckedChange = vm::setDynamic, enabled = canDynamic)
            }
        }

        SectionTitle("Tentang")
        SectionCard {
            val ctx = LocalContext.current
            val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "-" }
            KeyValueRow("Versi", version)
            Text("Backup Verifier bekerja sepenuhnya offline. Tidak ada penghapusan otomatis atau terjadwal.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

