"""Membangkitkan DESIGN_SYSTEM.md + file theme Compose dari tokens.py (sumber tunggal)."""
import os, sys
from tokens import LIGHT, DARK, SEM_LIGHT, SEM_DARK, contrast

OUT = sys.argv[1]
THEME = os.path.join(OUT, "compose", "ui", "theme")
os.makedirs(THEME, exist_ok=True)

USE = {
 "primary": "Tombol utama (Filled), progress bar, toggle aktif, link, judul subheader",
 "primaryContainer": "Extended FAB, ikon onboarding, avatar manifest",
 "secondary": "Aksen sekunder; dasar token `pending`",
 "secondaryContainer": "FilterChip selected, SegmentedButton selected, pill NavigationBar aktif, tombol Tonal",
 "tertiary": "Cadangan aksen data (grafik/legenda); belum dipakai di MVP",
 "tertiaryContainer": "Cadangan; belum dipakai di MVP",
 "error": "Teks/ikon destruktif, tombol Outlined destruktif (Kosongkan), tombol Hapus permanen saat aktif",
 "errorContainer": "Banner blokir manifest > 30 hari, chip MISMATCH/UNREADABLE, peringatan sheet hapus",
 "background": "Latar Scaffold", "surface": "Latar Scaffold & TopAppBar",
 "surfaceVariant": "Latar track netral (jarang)",
 "inverseSurface": "Snackbar",
}

def tbl(s, names):
    rows = ["| Role | Hex | `on*` Role | `on*` Hex | Kontras | Penggunaan |", "|---|---|---|---|---|---|"]
    for k in names:
        on = "on" + k[0].upper() + k[1:]
        if k == "inverseSurface": on = "inverseOnSurface"
        if on in s:
            r = contrast(s[k], s[on])
            rows.append(f"| `{k}` | `{s[k]}` | `{on}` | `{s[on]}` | {r:.2f}:1 {'✅' if r>=4.5 else '❌'} | {USE.get(k,'')} |")
    return "\n".join(rows)

ROLE_ORDER = ["primary","primaryContainer","secondary","secondaryContainer","tertiary","tertiaryContainer","error","errorContainer","background","surface","surfaceVariant","inverseSurface"]

def surf_tbl():
    keys = ["surfaceContainerLowest","surfaceContainerLow","surfaceContainer","surfaceContainerHigh","surfaceContainerHighest","surfaceDim","surfaceBright","outline","outlineVariant","inversePrimary","scrim"]
    use = {"surfaceContainerLowest":"Dasar kartu paling terang (cadangan)","surfaceContainerLow":"Card c-low (statistik scan, langkah), ModalBottomSheet, Elevated card manifest",
           "surfaceContainer":"NavigationBar, bottom action bar","surfaceContainerHigh":"Banner info netral, AlertDialog, contextual TopAppBar (mode seleksi)",
           "surfaceContainerHighest":"Filled card progres, track progress, thumbnail placeholder","surfaceDim":"—","surfaceBright":"—",
           "outline":"Border OutlinedButton, SegmentedButton, Switch off","outlineVariant":"Divider, border OutlinedCard & FilterChip",
           "inversePrimary":"Aksi pada Snackbar","scrim":"Scrim dialog/sheet (alpha 32%)"}
    rows = ["| Role | Light | Dark | Kontras `onSurface` (L / D) | Penggunaan |","|---|---|---|---|---|"]
    for k in keys:
        cl = contrast(LIGHT[k], LIGHT["onSurface"]); cd = contrast(DARK[k], DARK["onSurface"])
        c = f"{cl:.1f} / {cd:.1f}" if k.startswith("surface") else "—"
        rows.append(f"| `{k}` | `{LIGHT[k]}` | `{DARK[k]}` | {c} | {use[k]} |")
    return "\n".join(rows)

SEMDESC = {
 "safe": ("Aman dihapus (Emerald)", "`VERIFIED` di luar grup masih-baru", "Kartu *Siap dihapus*, chip *Terverifikasi*, bar per folder, hasil OK"),
 "fresh": ("Sudah terbackup, masih baru (Amber)", "`VERIFIED` dengan `lastModified` < N hari; juga umur manifest 8–30 hari", "Kartu *Masih baru*, chip *Masih baru*, header grup kuning"),
 "pending": ("Kemungkinan cocok / proses (Slate)", "`PROBABLE_MATCH`, `SIZE_MATCH`, `CHANGED_SINCE_HASH`, aksi *Pulihkan*", "Kartu *Kemungkinan cocok*, chip *Berubah setelah hash*"),
 "unsafe": ("Belum terverifikasi (Warm Ochre)", "`NOT_IN_MANIFEST`", "Kartu & banner *Belum aman*, chip *Tidak ada di manifest*"),
}

def sem_tbl():
    rows = ["| Token | Arti | Status file | Light (warna / container) | Dark (warna / container) | Kontras on* (L / D) | Dipakai di |","|---|---|---|---|---|---|---|"]
    for k,(arti, stt, where) in SEMDESC.items():
        on = "on"+k[0].upper()+k[1:]; c = k+"Container"; oc = "on"+k[0].upper()+k[1:]+"Container"
        L = f"`{SEM_LIGHT[k]}` / `{SEM_LIGHT[c]}`"; D = f"`{SEM_DARK[k]}` / `{SEM_DARK[c]}`"
        cr = f"{contrast(SEM_LIGHT[k],SEM_LIGHT[on]):.1f}, {contrast(SEM_LIGHT[c],SEM_LIGHT[oc]):.1f} / {contrast(SEM_DARK[k],SEM_DARK[on]):.1f}, {contrast(SEM_DARK[c],SEM_DARK[oc]):.1f}"
        rows.append(f"| `{k}` | {arti} | {stt} | {L} | {D} | {cr} | {where} |")
    rows.append(f"| `error` (M3) | Gagal / Error | `MISMATCH`, `UNREADABLE`, outcome `FAILED` | `{LIGHT['error']}` / `{LIGHT['errorContainer']}` | `{DARK['error']}` / `{DARK['errorContainer']}` | {contrast(LIGHT['error'],LIGHT['onError']):.1f}, {contrast(LIGHT['errorContainer'],LIGHT['onErrorContainer']):.1f} / {contrast(DARK['error'],DARK['onError']):.1f}, {contrast(DARK['errorContainer'],DARK['onErrorContainer']):.1f} | Chip *Isi berbeda*, *Tidak terbaca*, *Gagal* |")
    rows.append(f"| `error` (M3) | Destructive delete | Aksi hapus permanen / kosongkan Sampah | sama | sama | sama | Sheet *Hapus permanen?*, tombol *Kosongkan*, chip *Permanen* |")
    return "\n".join(rows)

def sem_full():
    rows = ["**Nilai lengkap token semantik (dipakai `StatusColors`):**", "", "| Token | Light | Dark |", "|---|---|---|"]
    for k in SEM_LIGHT:
        rows.append(f"| `{k}` | `{SEM_LIGHT[k]}` | `{SEM_DARK[k]}` |")
    return "\n".join(rows)

def text_on_surface():
    rows = ["| Warna teks/ikon | di atas | Light | Dark |","|---|---|---|---|"]
    for k in ["safe","fresh","unsafe","pending"]:
        for s in ["surface","surfaceContainerLow"]:
            rows.append(f"| `{k}` | `{s}` | {contrast(SEM_LIGHT[k],LIGHT[s]):.2f}:1 | {contrast(SEM_DARK[k],DARK[s]):.2f}:1 |")
    for k in ["primary","error","onSurfaceVariant"]:
        for s in ["surface","surfaceContainerHigh"]:
            rows.append(f"| `{k}` | `{s}` | {contrast(LIGHT[k],LIGHT[s]):.2f}:1 | {contrast(DARK[k],DARK[s]):.2f}:1 |")
    return "\n".join(rows)

def kt_hex(h): return "0xFF" + h.lstrip("#").upper()

def color_kt():
    L = "\n".join(f"val Light{k[0].upper()+k[1:]} = Color({kt_hex(v)})" for k,v in LIGHT.items())
    D = "\n".join(f"val Dark{k[0].upper()+k[1:]} = Color({kt_hex(v)})" for k,v in DARK.items())
    fields = list(SEM_LIGHT.keys())
    sem_class = "\n".join(f"    val {k}: Color," for k in fields)
    sl = "\n".join(f"    {k} = Color({kt_hex(v)})," for k,v in SEM_LIGHT.items())
    sd = "\n".join(f"    {k} = Color({kt_hex(v)})," for k,v in SEM_DARK.items())
    return f"""package com.backupverifier.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// AUTO-GENERATED dari tokens.py — jangan edit manual; ubah tokens.py lalu jalankan ulang gen_ds.py.
// Primary: Trust Teal / Deep Cyan-Slate. Tidak ada warna ungu bawaan Material 3.

// ---------- Light ----------
{L}

// ---------- Dark ----------
{D}

/** Token semantik status file (di luar ColorScheme M3). */
@Immutable
data class StatusColors(
{sem_class}
)

val LightStatusColors = StatusColors(
{sl}
)

val DarkStatusColors = StatusColors(
{sd}
)

val LocalStatusColors = staticCompositionLocalOf {{ LightStatusColors }}
"""

def scheme(prefix, fn):
    keys = [k for k in LIGHT if k not in ("onBackground",)]
    keys = list(LIGHT.keys())
    args = ",\n".join(f"    {k} = {prefix}{k[0].upper()+k[1:]}" for k in keys)
    return f"private val {fn} = {'lightColorScheme' if prefix=='Light' else 'darkColorScheme'}(\n{args},\n)"

def theme_kt():
    return f"""package com.backupverifier.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import android.os.Build

{scheme('Light','LightScheme')}

{scheme('Dark','DarkScheme')}

/**
 * Tema Backup Verifier.
 * dynamicColor = false secara DEFAULT: warna status (aman/peringatan/destruktif) harus konsisten
 * dan tidak boleh jatuh ke palet wallpaper / ungu bawaan sistem.
 * Catatan: parameter surfaceContainer* butuh material3 >= 1.2 (cek versi di docs/VERSIONS.md).
 */
@Composable
fun BackupVerifierTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {{
    val colorScheme = when {{
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {{
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }}
        darkTheme -> DarkScheme
        else -> LightScheme
    }}
    // Warna status TIDAK pernah ikut dynamic color.
    val status = if (darkTheme) DarkStatusColors else LightStatusColors
    CompositionLocalProvider(LocalStatusColors provides status) {{
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BvTypography,
            shapes = BvShapes,
            content = content,
        )
    }}
}}

/** Akses: MaterialTheme.status.safe, .freshContainer, dst. */
val MaterialTheme.status: StatusColors
    @Composable @ReadOnlyComposable get() = LocalStatusColors.current
"""

TYPE_KT = '''package com.backupverifier.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Font sistem (Roboto) — tanpa file font tambahan, menjaga APK <= 5 MB.
private val Sans = FontFamily.Default

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double) = TextStyle(
    fontFamily = Sans, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.sp,
)

val BvTypography = Typography(
    displayLarge = style(57, 64, FontWeight.Normal, -0.25),
    displayMedium = style(45, 52, FontWeight.Normal, 0.0),
    displaySmall = style(36, 44, FontWeight.Normal, 0.0),
    headlineLarge = style(32, 40, FontWeight.Normal, 0.0),
    headlineMedium = style(28, 36, FontWeight.Normal, 0.0),
    headlineSmall = style(24, 32, FontWeight.Normal, 0.0),
    titleLarge = style(22, 28, FontWeight.Normal, 0.0),
    titleMedium = style(16, 24, FontWeight.Medium, 0.15),
    titleSmall = style(14, 20, FontWeight.Medium, 0.1),
    bodyLarge = style(16, 24, FontWeight.Normal, 0.5),
    bodyMedium = style(14, 20, FontWeight.Normal, 0.25),
    bodySmall = style(12, 16, FontWeight.Normal, 0.4),
    labelLarge = style(14, 20, FontWeight.Medium, 0.1),
    labelMedium = style(12, 16, FontWeight.Medium, 0.5),
    labelSmall = style(11, 16, FontWeight.Medium, 0.5),
)

/** Angka tabular untuk ukuran (MB/GB), jumlah file, persen, kecepatan, waktu. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Hash SHA-256 / BVP1 & path teknis. */
val HashTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.sp,
)
'''

SHAPE_KT = '''package com.backupverifier.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val BvShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),   // TextField, Snackbar
    small = RoundedCornerShape(8.dp),        // FilterChip, thumbnail, status chip (6dp custom)
    medium = RoundedCornerShape(12.dp),      // Card, banner
    large = RoundedCornerShape(16.dp),       // Extended FAB
    extraLarge = RoundedCornerShape(28.dp),  // AlertDialog, ModalBottomSheet (atas)
)

/** Chip status file (Terverifikasi, Masih baru, dll). */
val StatusChipShape = RoundedCornerShape(6.dp)

object Spacing {
    val xxs = 2.dp; val xs = 4.dp; val sm = 8.dp; val md = 12.dp
    val lg = 16.dp; val xl = 24.dp; val xxl = 32.dp
    val screenPadding = 16.dp
    val minTouchTarget = 48.dp
}
'''

if __name__ == "__main__":
    open(os.path.join(THEME,"Color.kt"),"w").write(color_kt())
    open(os.path.join(THEME,"Theme.kt"),"w").write(theme_kt())
    open(os.path.join(THEME,"Type.kt"),"w").write(TYPE_KT)
    open(os.path.join(THEME,"Shape.kt"),"w").write(SHAPE_KT)
    tpl = open(os.path.join(os.path.dirname(__file__),"DESIGN_SYSTEM.tpl.md")).read()
    md = (tpl.replace("{{LIGHT_TABLE}}", tbl(LIGHT, ROLE_ORDER))
             .replace("{{DARK_TABLE}}", tbl(DARK, ROLE_ORDER))
             .replace("{{SURF_TABLE}}", surf_tbl())
             .replace("{{SEM_TABLE}}", sem_tbl()).replace("{{SEM_FULL}}", sem_full())
             .replace("{{TEXT_ON_SURFACE}}", text_on_surface())
             .replace("{{COLOR_KT}}", color_kt())
             .replace("{{TYPE_KT}}", TYPE_KT)
             .replace("{{SHAPE_KT}}", SHAPE_KT)
             .replace("{{THEME_KT}}", theme_kt()))
    open(os.path.join(OUT,"DESIGN_SYSTEM.md"),"w").write(md)
    print("ok")
