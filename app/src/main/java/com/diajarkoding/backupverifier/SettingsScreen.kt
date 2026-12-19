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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.diajarkoding.backupverifier.core.designsystem.R as Ds
import com.diajarkoding.backupverifier.core.designsystem.KeyValueRow
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.SectionTitle
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.core.designsystem.tabular
import com.diajarkoding.backupverifier.LocaleHelper.findActivity

@Composable
fun SettingsScreen(modifier: Modifier = Modifier, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionTitle(stringResource(R.string.set_safety))
        SectionCard {
            var drag by remember(s.newFileDays) { mutableFloatStateOf(s.newFileDays.toFloat()) }
            val daysDesc = pluralStringResource(R.plurals.set_days, drag.toInt(), drag.toInt())
            Text(pluralStringResource(R.plurals.set_new_if, drag.toInt(), drag.toInt()), style = MaterialTheme.typography.titleSmall.tabular())
            Text(stringResource(R.string.set_new_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = drag, onValueChange = { drag = it }, onValueChangeFinished = { vm.setDays(drag.toInt()) },
                valueRange = 0f..90f, steps = 89,
                modifier = Modifier.semantics { stateDescription = daysDesc },
            )
        }
        SectionCard {
            Text(stringResource(R.string.set_never_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.set_never_list), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.set_never_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionCard {
            Text(stringResource(R.string.set_excl_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.set_excl_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            s.excluded.forEach { path ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(path, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { vm.removeExcluded(path) }) { Text(stringResource(R.string.set_remove)) }
                }
            }
            var draft by remember { mutableStateOf("") }
            OutlinedTextField(
                value = draft, onValueChange = { draft = it }, singleLine = true, label = { Text(stringResource(R.string.set_path_label)) },
                isError = s.invalidPath, supportingText = if (s.invalidPath) { { Text(stringResource(R.string.set_path_invalid)) } } else null, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = { vm.addExcluded(draft); draft = "" }, enabled = draft.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.set_add_excl)) }
        }
        SectionCard {
            Text(stringResource(R.string.set_method_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.set_method_note), style = MaterialTheme.typography.bodyMedium)
        }

        SectionTitle(stringResource(R.string.set_appearance))
        SectionCard {
            Text(stringResource(R.string.set_theme), style = MaterialTheme.typography.titleSmall)
            val opts = listOf("system" to R.string.set_theme_system, "light" to R.string.set_theme_light, "dark" to R.string.set_theme_dark)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                opts.forEachIndexed { i, (k, label) ->
                    SegmentedButton(
                        selected = s.themeMode == k, onClick = { vm.setTheme(k) },
                        shape = SegmentedButtonDefaults.itemShape(i, opts.size),
                    ) { Text(stringResource(label)) }
                }
            }
            val lctx = LocalContext.current
            var lang by remember { mutableStateOf(LocaleHelper.current(lctx)) }
            Text(stringResource(R.string.set_language), style = MaterialTheme.typography.titleSmall)
            val langs = listOf(LocaleHelper.SYSTEM to R.string.set_language_system, LocaleHelper.ID to R.string.set_language_id, LocaleHelper.EN to R.string.set_language_en)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                langs.forEachIndexed { i, (k, label) ->
                    SegmentedButton(
                        selected = lang == k, onClick = { if (lang != k) { lang = k; lctx.findActivity()?.let { LocaleHelper.apply(it, k) } } },
                        shape = SegmentedButtonDefaults.itemShape(i, langs.size),
                    ) { Text(stringResource(label)) }
                }
            }
            val canDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.set_dynamic), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(if (canDynamic) R.string.set_dynamic_on else R.string.set_dynamic_off),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = s.dynamicColor && canDynamic, onCheckedChange = vm::setDynamic, enabled = canDynamic)
            }
        }

        SectionTitle(stringResource(R.string.set_verify))
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.set_auto_verify), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.set_auto_verify_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = s.autoVerify, onCheckedChange = vm::setAutoVerify)
            }
        }

        SectionTitle(stringResource(R.string.set_about))
        SectionCard {
            val ctx = LocalContext.current
            val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "-" }
            KeyValueRow(stringResource(R.string.set_version), version)
            Text(stringResource(R.string.set_about_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

