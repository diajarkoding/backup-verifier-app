package com.diajarkoding.backupverifier

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.diajarkoding.backupverifier.core.designsystem.R as Ds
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
import com.diajarkoding.backupverifier.feature.results.CategoryScreen
import com.diajarkoding.backupverifier.feature.results.FileDetailScreen
import com.diajarkoding.backupverifier.feature.results.UnsafeFilesScreen
import com.diajarkoding.backupverifier.feature.results.FolderScreen
import com.diajarkoding.backupverifier.feature.results.ResultsScreen
import com.diajarkoding.backupverifier.feature.results.UnsafeScreen
import com.diajarkoding.backupverifier.feature.scan.ScanScreen
import com.diajarkoding.backupverifier.feature.trash.TrashScreen
import dagger.hilt.android.AndroidEntryPoint

private data class Dest(val route: String, @androidx.annotation.StringRes val label: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val TOP = listOf(
    Dest("results", R.string.nav_results, BvIcons.Dashboard),
    Dest("manifest", R.string.nav_manifest, BvIcons.Manifest),
    Dest("trash", R.string.nav_trash, BvIcons.Trash),
    Dest("log", R.string.nav_log, BvIcons.History),
)

/** Rute dengan top bar sendiri (BvCollapsingScaffold). */
private val OWN_BAR = listOf("category/", "unsafe", "folder")

private val TITLES = mapOf(
    "results" to R.string.nav_results, "manifest" to R.string.nav_manifest, "trash" to R.string.nav_trash, "log" to R.string.nav_log,
    "scan" to R.string.title_scan, "settings" to Ds.string.bv_settings, "logdetail/{batch}/{method}" to R.string.title_batch, "folder?dir={dir}" to R.string.title_pick_files,
    "file/{id}" to R.string.title_file_detail, "delete" to R.string.title_delete, "result/{batch}" to R.string.title_result,
)

// Scrim navigasi 3 tombol (nilai bawaan enableEdgeToEdge); navigasi gestur transparan.
private val NAV_LIGHT_SCRIM = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val NAV_DARK_SCRIM = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private lateinit var rawBase: android.content.Context

    override fun attachBaseContext(newBase: android.content.Context) {
        rawBase = newBase
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_BackupVerifier)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Hanya saat peluncuran pertama: setelah recreate (rotasi, ubah font/tema) intent yang sama TIDAK boleh diimpor ulang.
        if (savedInstanceState == null) handle(intent)
        LocaleHelper.tagState = LocaleHelper.current(this)
        setContent {
            val sv: SettingsViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()
            val st by sv.state.collectAsStateWithLifecycle()
            val dark = when (st.themeMode) { "light" -> false; "dark" -> true; else -> androidx.compose.foundation.isSystemInDarkTheme() }
            // Warna ikon bar sistem harus mengikuti tema EFEKTIF app, bukan mode gelap sistem (enableEdgeToEdge() tanpa argumen
            // memakai uiMode sistem). Dipanggil ulang tiap `dark` berubah, termasuk saat tema diganti dari Pengaturan.
            androidx.compose.runtime.DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(NAV_LIGHT_SCRIM, NAV_DARK_SCRIM) { dark },
                )
                onDispose { }
            }
            // Bahasa diganti tanpa recreate activity: Compose menerima Context yang resources-nya berbahasa baru.
            // ContextWrapper(this) menjaga findActivity()/launcher tetap jalan; hanya resources yang diganti.
            val localized = androidx.compose.runtime.remember(LocaleHelper.tagState) { LocaleHelper.contextFor(rawBase, LocaleHelper.tagState) }
            val ctx = androidx.compose.runtime.remember(localized) {
                object : android.content.ContextWrapper(this@MainActivity) { override fun getResources() = localized.resources }
            }
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalContext provides ctx,
                androidx.compose.ui.platform.LocalConfiguration provides localized.resources.configuration,
            ) { BackupVerifierTheme(darkTheme = dark, dynamicColor = st.dynamicColor) { AppRoot() } }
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
    // TTFD (Macrobenchmark): layar pertama yang bermakna sudah tersusun setelah status awal dimuat.
    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    androidx.compose.runtime.LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { } // tunggu frame berisi konten pertama
        activity?.reportFullyDrawn()
        activity?.window?.decorView?.postInvalidate() // Macrobenchmark butuh satu frame sesudah laporan
    }
    if (h.legacyBlocked) {
        Scaffold(Modifier.fillMaxSize()) { pad -> LegacyBlocked(Modifier.padding(pad)) }
        return
    }
    if (!h.permissionOk) {
        Scaffold(Modifier.fillMaxSize()) { pad -> Onboarding(Modifier.padding(pad), home::refresh) }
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
    // Layar kategori/daftar memegang top bar dan inset sendiri (top bar menyusut saat scroll); Scaffold ini lalu tidak boleh menambah inset.
    val ownBar = route != null && OWN_BAR.any { route.startsWith(it) }
    Scaffold(
        Modifier.fillMaxSize(),
        contentWindowInsets = if (ownBar) androidx.compose.foundation.layout.WindowInsets(0) else androidx.compose.material3.ScaffoldDefaults.contentWindowInsets,
        topBar = {
            if (!ownBar) TopAppBar(
                title = { Text(stringResource(TITLES[route] ?: R.string.app_name)) },
                actions = { if (route == "results") IconButton(onClick = { nav.navigate("settings") }) { Icon(BvIcons.Settings, contentDescription = stringResource(Ds.string.bv_settings)) } },
                navigationIcon = { if (!isTop && route != null) IconButton(onClick = { nav.popBackStack() }) { Icon(BvIcons.Back, contentDescription = stringResource(Ds.string.bv_back)) } },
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
                            NavigationBarItem(selected = route == d.route, onClick = { top(d.route) }, icon = { Icon(d.icon, contentDescription = null) }, label = { Text(stringResource(d.label), maxLines = 1) })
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
            composable("results") { ResultsScreen(onCategory = { nav.navigate("category/${it.name}") }, onScan = { nav.navigate("scan") }, onManifest = { go("manifest") }, modifier = m) }
            composable("manifest") { ManifestScreen(onScan = { nav.navigate("scan") }, modifier = m) }
            composable("trash") { TrashScreen(m) }
            composable("log") { LogScreen(onOpenBatch = { b, mth -> nav.navigate("logdetail/$b/$mth") }, modifier = m) }
            composable("logdetail/{batch}/{method}") { LogDetailScreen(m) }
            composable("scan") { ScanScreen(m) }
            composable("category/UNSAFE") {
                UnsafeScreen(onBack = { nav.popBackStack() }, onFolder = { dir, reason -> nav.navigate("unsafefolder?dir=${android.net.Uri.encode(dir)}&reason=${reason.name}") })
            }
            composable("category/{cat}", arguments = listOf(androidx.navigation.navArgument("cat") { type = androidx.navigation.NavType.StringType })) {
                CategoryScreen(onBack = { nav.popBackStack() }, onFolder = { dir, cat -> nav.navigate("folder?dir=${android.net.Uri.encode(dir)}&cat=${cat.name}") }, onVerify = { nav.navigate("delete") })
            }
            composable(
                "unsafefolder?dir={dir}&reason={reason}",
                arguments = listOf(
                    androidx.navigation.navArgument("dir") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                    androidx.navigation.navArgument("reason") { type = androidx.navigation.NavType.StringType; defaultValue = "NOT_IN_MANIFEST" },
                ),
            ) { UnsafeFilesScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate("file/$it") }) }
            composable("file/{id}", arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.LongType })) { FileDetailScreen(m) }
            composable(
                "folder?dir={dir}&cat={cat}",
                arguments = listOf(
                    androidx.navigation.navArgument("dir") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                    androidx.navigation.navArgument("cat") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                ),
            ) { FolderScreen(onBack = { nav.popBackStack() }, onOpenFile = { nav.navigate("file/$it") }, onVerify = { nav.navigate("delete") }) }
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
private fun Onboarding(modifier: Modifier, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onChanged() }
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Text(stringResource(R.string.onb_headline), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.onb_intro), style = MaterialTheme.typography.bodyLarge)
        SectionCard {
            Text(stringResource(R.string.onb_step1_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.onb_step1_body), style = MaterialTheme.typography.bodyMedium)
        }
        SectionCard {
            Text(stringResource(R.string.onb_step2_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.onb_step2_body), style = MaterialTheme.typography.bodyMedium)
        }
        Banner(stringResource(R.string.onb_permission_missing), BvTone.Fresh, title = stringResource(R.string.onb_permission_incomplete))
        Button(
            onClick = {
                if (Build.VERSION.SDK_INT >= 30) {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                } else {
                    perms.launch(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.onb_allow)) }
    }
}

/** Mockup 02: layar terminal, tidak ada jalan ke scan/hapus. Data pengguna tidak diubah. */
@Composable
private fun LegacyBlocked(modifier: Modifier) {
    val ctx = LocalContext.current
    val info = "SDK ${Build.VERSION.SDK_INT} · ${Build.MANUFACTURER} ${Build.MODEL} · isExternalStorageLegacy=${if (Build.VERSION.SDK_INT == 29) android.os.Environment.isExternalStorageLegacy() else "n/a"}"
    Column(modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Icon(BvIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(64.dp))
        Text(stringResource(R.string.legacy_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.legacy_body), style = MaterialTheme.typography.bodyLarge)
        SectionCard { Text(stringResource(R.string.legacy_diag), style = MaterialTheme.typography.titleSmall); Text(info, style = MaterialTheme.typography.bodySmall) }
        Banner(stringResource(R.string.legacy_saf), BvTone.Pending)
        Button(onClick = {
            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("diagnostic", info))
        }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.legacy_copy)) }
        TextButton(onClick = { (ctx as? android.app.Activity)?.finish() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.legacy_close)) }
    }
}
