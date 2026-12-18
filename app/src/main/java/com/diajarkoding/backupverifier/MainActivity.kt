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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.diajarkoding.backupverifier.core.designsystem.Banner
import com.diajarkoding.backupverifier.core.designsystem.BackupVerifierTheme
import com.diajarkoding.backupverifier.core.designsystem.BvIcons
import com.diajarkoding.backupverifier.core.designsystem.BvTone
import com.diajarkoding.backupverifier.core.designsystem.ScreenPadding
import com.diajarkoding.backupverifier.core.designsystem.SectionCard
import com.diajarkoding.backupverifier.core.designsystem.Spacing
import com.diajarkoding.backupverifier.feature.delete.DeleteScreen
import com.diajarkoding.backupverifier.feature.delete.ResultScreen
import com.diajarkoding.backupverifier.feature.log.LogDetailScreen
import com.diajarkoding.backupverifier.feature.log.LogScreen
import com.diajarkoding.backupverifier.feature.manifest.ImportIntentBus
import com.diajarkoding.backupverifier.feature.manifest.ManifestScreen
import com.diajarkoding.backupverifier.feature.results.FileDetailScreen
import com.diajarkoding.backupverifier.feature.results.FolderScreen
import com.diajarkoding.backupverifier.feature.results.ResultsScreen
import com.diajarkoding.backupverifier.feature.results.UnsafeScreen
import com.diajarkoding.backupverifier.feature.scan.ScanScreen
import com.diajarkoding.backupverifier.feature.trash.TrashScreen
import dagger.hilt.android.AndroidEntryPoint

private data class Dest(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val TOP = listOf(
    Dest("results", "Ringkasan", BvIcons.Dashboard),
    Dest("manifest", "Manifest", BvIcons.Manifest),
    Dest("trash", "Sampah", BvIcons.Trash),
    Dest("log", "Riwayat", BvIcons.History),
)

private val TITLES = mapOf(
    "results" to "Ringkasan", "manifest" to "Manifest", "trash" to "Sampah", "log" to "Riwayat",
    "scan" to "Memindai storage", "settings" to "Pengaturan", "logdetail/{batch}/{method}" to "Isi batch", "folder?dir={dir}" to "Pilih file", "file/{id}" to "Detail file", "unsafe" to "Belum aman", "delete" to "Verifikasi & hapus", "result/{batch}" to "Hasil penghapusan",
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Hanya saat peluncuran pertama: setelah recreate (rotasi, ubah font/tema) intent yang sama TIDAK boleh diimpor ulang.
        if (savedInstanceState == null) handle(intent)
        setContent {
            val sv: SettingsViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()
            val st by sv.state.collectAsStateWithLifecycle()
            val dark = when (st.themeMode) { "light" -> false; "dark" -> true; else -> androidx.compose.foundation.isSystemInDarkTheme() }
            BackupVerifierTheme(darkTheme = dark, dynamicColor = st.dynamicColor) { AppRoot() }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot(home: HomeViewModel = hiltViewModel()) {
    val h by home.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) { home.refresh(); onPauseOrDispose { } }
    if (!h.loaded) { Scaffold(Modifier.fillMaxSize()) { }; return }
    if (h.legacyBlocked) {
        Scaffold(Modifier.fillMaxSize()) { pad -> LegacyBlocked(Modifier.padding(pad)) }
        return
    }
    if (!h.permissionOk) {
        Scaffold(Modifier.fillMaxSize()) { pad -> Onboarding(h.permissionText, Modifier.padding(pad), home::refresh) }
        return
    }
    val nav = rememberNavController()
    // Titik awal ditentukan sekali; mengimpor manifest tidak boleh memindahkan pengguna dari layar Manifest.
    val start = androidx.compose.runtime.remember { if (h.hasManifest) "results" else "manifest" }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val isTop = TOP.any { it.route == route }
    fun top(r: String) = nav.navigate(r) {
        popUpTo("results") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    // Dari layar non-tab (mis. Hasil): buang layar di atas Ringkasan, JANGAN simpan state-nya (kalau disimpan, tab Ringkasan
    // nanti memulihkan layar Hasil itu).
    fun go(r: String) = nav.navigate(r) { popUpTo("results"); launchSingleTop = true }
    Scaffold(
        Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(TITLES[route] ?: "Backup Verifier") },
                actions = { if (route == "results") IconButton(onClick = { nav.navigate("settings") }) { Icon(BvIcons.Settings, contentDescription = "Pengaturan") } },
                navigationIcon = { if (!isTop && route != null) IconButton(onClick = { nav.popBackStack() }) { Icon(BvIcons.Back, contentDescription = "Kembali") } },
            )
        },
        bottomBar = {
            if (isTop) {
                // Label tab tidak boleh pecah di font 200%: batasi skala font bar ini saja (isi layar tetap mengikuti pengaturan).
                val d0 = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d0.density, fontScale = d0.fontScale.coerceAtMost(1.15f)),
                ) {
                    NavigationBar {
                        TOP.forEach { d ->
                            NavigationBarItem(selected = route == d.route, onClick = { top(d.route) }, icon = { Icon(d.icon, contentDescription = null) }, label = { Text(d.label, maxLines = 1) })
                        }
                    }
                }
            }
        },
    ) { pad ->
        val m = Modifier.padding(pad)
        // Tanpa animasi dekoratif: fade 150 ms saja (UI_UX_PLAN §5, reduce motion).
        NavHost(
            nav, startDestination = start, modifier = Modifier,
            enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(150)) },
            exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)) },
            popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(150)) },
            popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)) },
        ) {
            composable("results") { ResultsScreen(onUnsafe = { nav.navigate("unsafe") }, onFolder = { nav.navigate("folder?dir=${android.net.Uri.encode(it)}") }, onScan = { nav.navigate("scan") }, onVerify = { nav.navigate("delete") }, onManifest = { go("manifest") }, modifier = m) }
            composable("manifest") { ManifestScreen(onScan = { nav.navigate("scan") }, modifier = m) }
            composable("trash") { TrashScreen(m) }
            composable("log") { LogScreen(onOpenBatch = { b, mth -> nav.navigate("logdetail/$b/$mth") }, modifier = m) }
            composable("logdetail/{batch}/{method}") { LogDetailScreen(m) }
            composable("scan") { ScanScreen(m) }
            composable("unsafe") { UnsafeScreen(onOpen = { nav.navigate("file/$it") }, modifier = m) }
            composable("file/{id}", arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.LongType })) { FileDetailScreen(m) }
            composable("folder?dir={dir}", arguments = listOf(androidx.navigation.navArgument("dir") { type = androidx.navigation.NavType.StringType; defaultValue = "" })) {
                FolderScreen(onOpenFile = { nav.navigate("file/$it") }, onVerify = { nav.navigate("delete") }, modifier = m)
            }
            composable("settings") { SettingsScreen(m) }
            composable("delete") { DeleteScreen(onResult = { b -> nav.navigate("result/$b") { popUpTo("delete") { inclusive = true } } }, modifier = m) }
            composable("result/{batch}", arguments = listOf(androidx.navigation.navArgument("batch") { type = androidx.navigation.NavType.StringType })) {
                ResultScreen(onHome = { go("results") }, onTrash = { go("trash") }, onHistory = { go("log") }, modifier = m)
            }
        }
    }
}

/** Gate izin storage (mockup 01). Layar ini tidak bisa dilewati sebelum izin diberikan. */
@Composable
private fun Onboarding(permissionText: String, modifier: Modifier, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onChanged() }
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Text("Hapus file HP dengan bukti, bukan tebakan", style = MaterialTheme.typography.headlineMedium)
        Text("Backup Verifier membandingkan file di HP dengan manifest backup dari laptop. Semua berjalan offline; tidak ada data yang dikirim ke mana pun.", style = MaterialTheme.typography.bodyLarge)
        SectionCard {
            Text("1. Izinkan akses file", style = MaterialTheme.typography.titleMedium)
            Text("Dibutuhkan untuk membaca isi file saat verifikasi. Folder Android/ dan folder berawalan titik tidak pernah disentuh.", style = MaterialTheme.typography.bodyMedium)
        }
        SectionCard {
            Text("2. Impor manifest dari laptop", style = MaterialTheme.typography.titleMedium)
            Text("Setelah izin diberikan, impor manifest.bvm lalu pindai storage.", style = MaterialTheme.typography.bodyMedium)
        }
        Banner(permissionText, BvTone.Fresh, title = "Izin belum lengkap")
        Button(
            onClick = {
                if (Build.VERSION.SDK_INT >= 30) {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                } else {
                    perms.launch(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Izinkan akses") }
    }
}

/** Mockup 02: layar terminal, tidak ada jalan ke scan/hapus. Data pengguna tidak diubah. */
@Composable
private fun LegacyBlocked(modifier: Modifier) {
    val ctx = LocalContext.current
    val info = "SDK ${Build.VERSION.SDK_INT} · ${Build.MANUFACTURER} ${Build.MODEL} · isExternalStorageLegacy=${if (Build.VERSION.SDK_INT == 29) android.os.Environment.isExternalStorageLegacy() else "n/a"}"
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Icon(BvIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(64.dp))
        Text("Mode storage lama tidak aktif", style = MaterialTheme.typography.headlineMedium)
        Text("Perangkat ini tidak mengizinkan akses penuh ke storage di Android 10, jadi pemindaian dan penghapusan dihentikan demi keamanan. Data Anda tidak diubah.", style = MaterialTheme.typography.bodyLarge)
        SectionCard { Text("Info diagnostik", style = MaterialTheme.typography.titleSmall); Text(info, style = MaterialTheme.typography.bodySmall) }
        Banner("Dukungan lewat pemilih folder (SAF) direncanakan di versi berikutnya.", BvTone.Pending)
        Button(onClick = {
            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("diagnostik", info))
        }, modifier = Modifier.fillMaxWidth()) { Text("Salin info diagnostik") }
        TextButton(onClick = { (ctx as? android.app.Activity)?.finish() }, modifier = Modifier.fillMaxWidth()) { Text("Tutup app") }
    }
}
