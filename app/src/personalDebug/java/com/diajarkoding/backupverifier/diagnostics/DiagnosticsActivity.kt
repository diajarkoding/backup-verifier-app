package com.diajarkoding.backupverifier.diagnostics

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diajarkoding.backupverifier.core.designsystem.BackupVerifierTheme

/** Layar Diagnostik F0 (khusus build personalDebug). */
class DiagnosticsActivity : ComponentActivity() {
    private val vm: DiagnosticsViewModel by viewModels()

    private val readPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshEnv() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BackupVerifierTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    DiagnosticsScreen(
                        state = state,
                        onRequestPermission = ::requestStorageAccess,
                        onRunSha = vm::runSha,
                        onRunRead = vm::runRead,
                        modifier = Modifier.padding(padding),
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshEnv()
    }

    private fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")),
            )
        } else {
            readPermission.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
}

@Composable
private fun DiagnosticsScreen(
    state: DiagnosticsState,
    onRequestPermission: () -> Unit,
    onRunSha: () -> Unit,
    onRunRead: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Diagnostik F0", style = MaterialTheme.typography.headlineSmall)
        Section("Lingkungan", state.env)
        Section("/proc/cpuinfo — Features", state.cpuFeatures)
        Button(onClick = onRequestPermission) { Text("Minta izin storage") }
        Button(onClick = onRunSha, enabled = !state.busy) { Text("Benchmark SHA-256 (64 MB, 1 dan 2 thread)") }
        Section("SHA-256", state.sha)
        Button(onClick = onRunRead, enabled = !state.busy) { Text("Baca berurutan file 1 GB di /sdcard/BVTest/") }
        Section("Baca sekuensial", state.read)
        Text(
            "Salin hasil: pilih teks, atau ambil dari logcat: adb logcat -s BVDiag",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun Section(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        SelectionContainer {
            Text(body, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
    }
}
