package com.diajarkoding.backupverifier

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.diajarkoding.backupverifier.feature.manifest.ImportIntentBus
import com.diajarkoding.backupverifier.feature.manifest.ManifestScreen
import com.diajarkoding.backupverifier.feature.delete.DeleteScreen
import com.diajarkoding.backupverifier.feature.log.LogScreen
import com.diajarkoding.backupverifier.feature.results.ResultsScreen
import com.diajarkoding.backupverifier.feature.trash.TrashScreen
import com.diajarkoding.backupverifier.feature.results.UnsafeScreen
import com.diajarkoding.backupverifier.feature.scan.ScanScreen
import com.diajarkoding.backupverifier.ui.theme.BackupVerifierTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            BackupVerifierTheme {
                val nav = rememberNavController()
                Scaffold(Modifier.fillMaxSize()) { pad ->
                    NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
                        composable("home") { HomeScreen(onManifest = { nav.navigate("manifest") }, onScan = { nav.navigate("scan") }, onResults = { nav.navigate("results") }, onDelete = { nav.navigate("delete") }, onTrash = { nav.navigate("trash") }, onLog = { nav.navigate("log") }) }
                        composable("manifest") { ManifestScreen() }
                        composable("scan") { ScanScreen() }
                        composable("results") { ResultsScreen(onUnsafe = { nav.navigate("unsafe") }) }
                        composable("unsafe") { UnsafeScreen() }
                        composable("delete") { DeleteScreen() }
                        composable("trash") { TrashScreen() }
                        composable("log") { LogScreen() }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        val uri: Uri? = when (i?.action) {
            Intent.ACTION_VIEW -> i.data
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else @Suppress("DEPRECATION") i.getParcelableExtra(Intent.EXTRA_STREAM)
            else -> null
        }
        if (uri != null) ImportIntentBus.offer(uri)
    }
}

@Composable
private fun HomeScreen(onManifest: () -> Unit, onScan: () -> Unit, onResults: () -> Unit, onDelete: () -> Unit, onTrash: () -> Unit, onLog: () -> Unit, vm: HomeViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    LifecycleResumeEffect(Unit) { vm.refresh(); onPauseOrDispose { } }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.refresh() }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Backup Verifier", style = MaterialTheme.typography.headlineMedium)
        Text("1. Izin storage", style = MaterialTheme.typography.titleMedium)
        Text(s.permissionText, color = if (s.permissionOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        if (!s.permissionOk) {
            OutlinedButton(onClick = {
                if (Build.VERSION.SDK_INT >= 30) {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                } else {
                    perms.launch(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
                }
            }) { Text("Beri izin") }
        }
        Text("2. Manifest", style = MaterialTheme.typography.titleMedium)
        Text(s.manifestText)
        Button(onClick = onManifest) { Text("Kelola manifest") }
        Text("3. Pindai", style = MaterialTheme.typography.titleMedium)
        Button(onClick = onScan, enabled = s.permissionOk) { Text("Buka pemindaian") }
        Text("4. Hasil", style = MaterialTheme.typography.titleMedium)
        Button(onClick = onResults) { Text("Lihat hasil") }
        Text("5. Verifikasi & hapus", style = MaterialTheme.typography.titleMedium)
        Button(onClick = onDelete) { Text("Verifikasi & hapus") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onTrash) { Text("Sampah") }
            OutlinedButton(onClick = onLog) { Text("Riwayat") }
        }
    }
}
