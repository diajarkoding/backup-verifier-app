# Design System — Backup Verifier (Android, Material 3 + Jetpack Compose)

> Versi 1.0 · 17 Des 2026 · Sumber: `prd-backup-verifier.md` (16 Des 2026) + `prompt-eksekusi-mpv.md` (flavor `personal`).
> Semua hex, rasio kontras, dan kode Kotlin di dokumen ini **dibangkitkan dari satu sumber** (`build/tokens.py`) yang juga dipakai untuk me-render mockup di `mockups/`. Tidak ada angka yang diketik ulang manual.

---

## 1. Prinsip desain

| # | Prinsip | Wujud di UI |
|---|---|---|
| P1 | **Bukti sebelum aksi** | Setiap angka "aman dihapus" bisa ditelusuri ke bukti hash (layar Detail file). Status ditulis dengan kata, bukan hanya warna. |
| P2 | **Default yang tidak menghapus** | Tidak ada file terpilih secara default; metode default = *Pindah ke Sampah*; tombol destruktif tidak pernah berwarna primary. |
| P3 | **Satu warna = satu arti** | Hijau hanya untuk `VERIFIED` siap dihapus; amber hanya untuk "masih baru"/umur manifest; ochre untuk belum aman; merah hanya untuk error & destruktif. |
| P4 | **Tenang & teknis** | Teal-slate netral, permukaan datar (tonal elevation), tipografi angka tabular, hash monospace. |
| P5 | **Ringan untuk Realme X** | Tanpa blur, tanpa bayangan berlapis, tanpa animasi dekoratif; progres di-update ≤ 4×/detik; thumbnail hanya di layar konfirmasi. |

### 1.1 Aturan anti-ungu (WAJIB)

- **Dilarang** memakai warna bawaan template Material 3 / Compose: primary ungu baseline `67-50-A4`, primary dark `D0-BC-FF`, secondary `62-5B-71`, tertiary `7D-52-60`, konstanta template Android Studio `Purple*`, `Pink*` (varian 80/40/Grey), atau seed ungu default. *(Hex sengaja ditulis dengan tanda hubung agar audit grep pada dokumen ini sendiri tetap nol.)*
- `dynamicColor` **default = `false`** di `BackupVerifierTheme` sehingga tema tidak jatuh ke palet wallpaper/ungu sistem. Toggle di Pengaturan ditampilkan **mati** (mockup 16). Walaupun suatu saat dinyalakan, **warna status tidak ikut dynamic color** (disediakan lewat `LocalStatusColors`).
- Hapus file `ui/theme/Color.kt` bawaan template Android Studio sebelum menyalin versi di §8.
- Audit otomatis: `grep -RniE "6750[A]4|D0BC[F]F|625B[7]1|7D52[6]0|Purp[l]e(80|40|Grey)|Pin[k](80|40)" app/ core/ feature/` harus kosong (lihat laporan audit di `UI_UX_PLAN.md` §8).

---

## 2. Token warna — ColorScheme Material 3

Palet: **Primary Trust Teal / Deep Cyan-Slate** (`#00687A`), secondary slate kebiruan, tertiary steel blue (hue ±212°, bukan ungu). Semua pasangan role ↔ `on*` lolos **WCAG AA 4.5:1** (dihitung dengan rumus luminans relatif WCAG 2.x).

### 2.1 Light mode

| Role | Hex | `on*` Role | `on*` Hex | Kontras | Penggunaan |
|---|---|---|---|---|---|
| `primary` | `#00687A` | `onPrimary` | `#FFFFFF` | 6.44:1 ✅ | Tombol utama (Filled), progress bar, toggle aktif, link, judul subheader |
| `primaryContainer` | `#B3EBF7` | `onPrimaryContainer` | `#001F26` | 13.19:1 ✅ | Extended FAB, ikon onboarding, avatar manifest |
| `secondary` | `#4A6268` | `onSecondary` | `#FFFFFF` | 6.49:1 ✅ | Aksen sekunder; dasar token `pending` |
| `secondaryContainer` | `#CDE7ED` | `onSecondaryContainer` | `#051F24` | 13.23:1 ✅ | FilterChip selected, SegmentedButton selected, pill NavigationBar aktif, tombol Tonal |
| `tertiary` | `#48607B` | `onTertiary` | `#FFFFFF` | 6.49:1 ✅ | Cadangan aksen data (grafik/legenda); belum dipakai di MVP |
| `tertiaryContainer` | `#D0E4FF` | `onTertiaryContainer` | `#011D34` | 13.23:1 ✅ | Cadangan; belum dipakai di MVP |
| `error` | `#B42318` | `onError` | `#FFFFFF` | 6.57:1 ✅ | Teks/ikon destruktif, tombol Outlined destruktif (Kosongkan), tombol Hapus permanen saat aktif |
| `errorContainer` | `#FFDAD5` | `onErrorContainer` | `#410001` | 13.26:1 ✅ | Banner blokir manifest > 30 hari, chip MISMATCH/UNREADABLE, peringatan sheet hapus |
| `background` | `#F5FAFB` | `onBackground` | `#171D1E` | 16.21:1 ✅ | Latar Scaffold |
| `surface` | `#F5FAFB` | `onSurface` | `#171D1E` | 16.21:1 ✅ | Latar Scaffold & TopAppBar |
| `surfaceVariant` | `#DBE4E6` | `onSurfaceVariant` | `#3F484A` | 7.26:1 ✅ | Latar track netral (jarang) |
| `inverseSurface` | `#2B3133` | `inverseOnSurface` | `#ECF2F3` | 11.68:1 ✅ | Snackbar |

### 2.2 Dark mode

| Role | Hex | `on*` Role | `on*` Hex | Kontras | Penggunaan |
|---|---|---|---|---|---|
| `primary` | `#84D2E6` | `onPrimary` | `#00363F` | 7.72:1 ✅ | Tombol utama (Filled), progress bar, toggle aktif, link, judul subheader |
| `primaryContainer` | `#004E5C` | `onPrimaryContainer` | `#B3EBF7` | 7.19:1 ✅ | Extended FAB, ikon onboarding, avatar manifest |
| `secondary` | `#B1CBD1` | `onSecondary` | `#1C3439` | 7.71:1 ✅ | Aksen sekunder; dasar token `pending` |
| `secondaryContainer` | `#334A50` | `onSecondaryContainer` | `#CDE7ED` | 7.27:1 ✅ | FilterChip selected, SegmentedButton selected, pill NavigationBar aktif, tombol Tonal |
| `tertiary` | `#B1C8E8` | `onTertiary` | `#1A3148` | 7.80:1 ✅ | Cadangan aksen data (grafik/legenda); belum dipakai di MVP |
| `tertiaryContainer` | `#31485F` | `onTertiaryContainer` | `#D0E4FF` | 7.30:1 ✅ | Cadangan; belum dipakai di MVP |
| `error` | `#FFB4AB` | `onError` | `#690005` | 7.72:1 ✅ | Teks/ikon destruktif, tombol Outlined destruktif (Kosongkan), tombol Hapus permanen saat aktif |
| `errorContainer` | `#93000A` | `onErrorContainer` | `#FFDAD6` | 7.24:1 ✅ | Banner blokir manifest > 30 hari, chip MISMATCH/UNREADABLE, peringatan sheet hapus |
| `background` | `#0F1416` | `onBackground` | `#DEE3E5` | 14.33:1 ✅ | Latar Scaffold |
| `surface` | `#0F1416` | `onSurface` | `#DEE3E5` | 14.33:1 ✅ | Latar Scaffold & TopAppBar |
| `surfaceVariant` | `#3F484A` | `onSurfaceVariant` | `#BFC8CA` | 5.51:1 ✅ | Latar track netral (jarang) |
| `inverseSurface` | `#DEE3E5` | `inverseOnSurface` | `#2B3133` | 10.21:1 ✅ | Snackbar |

### 2.3 Hierarki surface (Light & Dark)

| Role | Light | Dark | Kontras `onSurface` (L / D) | Penggunaan |
|---|---|---|---|---|
| `surfaceContainerLowest` | `#FFFFFF` | `#0A0F10` | 17.1 / 14.9 | Dasar kartu paling terang (cadangan) |
| `surfaceContainerLow` | `#EFF5F6` | `#171D1E` | 15.5 / 13.2 | Card c-low (statistik scan, langkah), ModalBottomSheet, Elevated card manifest |
| `surfaceContainer` | `#E9EFF0` | `#1B2122` | 14.7 / 12.6 | NavigationBar, bottom action bar |
| `surfaceContainerHigh` | `#E3E9EA` | `#252B2C` | 13.9 / 11.1 | Banner info netral, AlertDialog, contextual TopAppBar (mode seleksi) |
| `surfaceContainerHighest` | `#DEE3E5` | `#303637` | 13.2 / 9.5 | Filled card progres, track progress, thumbnail placeholder |
| `surfaceDim` | `#D5DBDC` | `#0F1416` | 12.2 / 14.3 | — |
| `surfaceBright` | `#F5FAFB` | `#353A3C` | 16.2 / 8.9 | — |
| `outline` | `#6F797B` | `#899294` | — | Border OutlinedButton, SegmentedButton, Switch off |
| `outlineVariant` | `#BFC8CA` | `#3F484A` | — | Divider, border OutlinedCard & FilterChip |
| `inversePrimary` | `#84D2E6` | `#00687A` | — | Aksi pada Snackbar |
| `scrim` | `#000000` | `#000000` | — | Scrim dialog/sheet (alpha 32%) |

---

## 3. Token semantik status file

Status file PRD (FR-16) dipetakan ke 5 keluarga warna. Setiap chip status **selalu** berisi ikon + label teks (tidak mengandalkan warna saja).

| Token | Arti | Status file | Light (warna / container) | Dark (warna / container) | Kontras on* (L / D) | Dipakai di |
|---|---|---|---|---|---|---|
| `safe` | Aman dihapus (Emerald) | `VERIFIED` di luar grup masih-baru | `#1B6B4A` / `#B5F1CF` | `#8FD8B0` / `#005234` | 6.5, 13.4 / 7.9, 7.4 | Kartu *Siap dihapus*, chip *Terverifikasi*, bar per folder, hasil OK |
| `fresh` | Sudah terbackup, masih baru (Amber) | `VERIFIED` dengan `lastModified` < N hari; juga umur manifest 8–30 hari | `#745B00` / `#FFE08A` | `#E9C34A` / `#584400` | 6.5, 13.3 / 7.8, 7.3 | Kartu *Masih baru*, chip *Masih baru*, header grup kuning |
| `pending` | Kemungkinan cocok / proses (Slate) | `PROBABLE_MATCH`, `SIZE_MATCH`, `CHANGED_SINCE_HASH`, aksi *Pulihkan* | `#4A6268` / `#CDE7ED` | `#B1CBD1` / `#334A50` | 6.5, 13.2 / 7.7, 7.3 | Kartu *Kemungkinan cocok*, chip *Berubah setelah hash* |
| `unsafe` | Belum terverifikasi (Warm Ochre) | `NOT_IN_MANIFEST` | `#8A4F00` / `#FFDCBF` | `#FFB874` / `#6A3C00` | 6.6, 13.2 / 7.8, 7.2 | Kartu & banner *Belum aman*, chip *Tidak ada di manifest* |
| `error` (M3) | Gagal / Error | `MISMATCH`, `UNREADABLE`, outcome `FAILED` | `#B42318` / `#FFDAD5` | `#FFB4AB` / `#93000A` | 6.6, 13.3 / 7.7, 7.2 | Chip *Isi berbeda*, *Tidak terbaca*, *Gagal* |
| `error` (M3) | Destructive delete | Aksi hapus permanen / kosongkan Sampah | sama | sama | sama | Sheet *Hapus permanen?*, tombol *Kosongkan*, chip *Permanen* |

**Nilai lengkap token semantik (dipakai `StatusColors`):**

| Token | Light | Dark |
|---|---|---|
| `safe` | `#1B6B4A` | `#8FD8B0` |
| `onSafe` | `#FFFFFF` | `#003822` |
| `safeContainer` | `#B5F1CF` | `#005234` |
| `onSafeContainer` | `#002113` | `#ABF5CB` |
| `fresh` | `#745B00` | `#E9C34A` |
| `onFresh` | `#FFFFFF` | `#3D2E00` |
| `freshContainer` | `#FFE08A` | `#584400` |
| `onFreshContainer` | `#241A00` | `#FFE08A` |
| `unsafe` | `#8A4F00` | `#FFB874` |
| `onUnsafe` | `#FFFFFF` | `#4A2800` |
| `unsafeContainer` | `#FFDCBF` | `#6A3C00` |
| `onUnsafeContainer` | `#2D1600` | `#FFDCBF` |
| `pending` | `#4A6268` | `#B1CBD1` |
| `onPending` | `#FFFFFF` | `#1C3439` |
| `pendingContainer` | `#CDE7ED` | `#334A50` |
| `onPendingContainer` | `#051F24` | `#CDE7ED` |

### 3.1 Pemetaan status → komponen

| Status (`FileStatus`) | Label UI | Token | Ikon | Bisa masuk set hapus? |
|---|---|---|---|---|
| `VERIFIED` (lama ≥ N hari) | Terverifikasi | `safe` | check_circle | Ya (setelah Tahap 3 ulang di sesi hapus) |
| `VERIFIED` (baru < N hari) | Masih baru | `fresh` | info | Ya, hanya dengan pilihan eksplisit; tidak ikut "Semua siap dihapus" |
| `PROBABLE_MATCH` / `SIZE_MATCH` | Kemungkinan cocok | `pending` | sync | Tidak (harus lolos Tahap 3 dulu) |
| `CHANGED_SINCE_HASH` | Berubah setelah hash | `pending` | sync | Tidak |
| `NOT_IN_MANIFEST` | Tidak ada di manifest | `unsafe` | warning | **Tidak pernah** |
| `MISMATCH` | Isi berbeda / *Versi berbeda di backup* | `error` | error / sync | **Tidak pernah** |
| `UNREADABLE` | Tidak terbaca | `error` | lock | **Tidak pernah** |
| `EXCLUDED` | Dikecualikan | `onSurfaceVariant` (netral) | — | **Tidak pernah** |

### 3.2 Umur manifest (B10.2 / 4.5)

| Umur | Token | Tampilan |
|---|---|---|
| 0–7 hari | `safe` | Chip "Manifest N hari" hijau |
| 8–30 hari | `fresh` | Chip amber + teks "Manifest mulai basi, buat ulang di laptop" `[ASUMSI UX]` |
| > 30 hari | `errorContainer` | Banner blokir + tombol hapus `disabled` (mockup 17) |

### 3.3 Kontras teks/ikon berwarna di atas surface

| Warna teks/ikon | di atas | Light | Dark |
|---|---|---|---|
| `safe` | `surface` | 6.14:1 | 11.15:1 |
| `safe` | `surfaceContainerLow` | 5.87:1 | 10.25:1 |
| `fresh` | `surface` | 6.16:1 | 10.93:1 |
| `fresh` | `surfaceContainerLow` | 5.89:1 | 10.05:1 |
| `unsafe` | `surface` | 6.24:1 | 10.92:1 |
| `unsafe` | `surfaceContainerLow` | 5.96:1 | 10.04:1 |
| `pending` | `surface` | 6.16:1 | 10.89:1 |
| `pending` | `surfaceContainerLow` | 5.89:1 | 10.02:1 |
| `primary` | `surface` | 6.12:1 | 10.90:1 |
| `primary` | `surfaceContainerHigh` | 5.25:1 | 8.45:1 |
| `error` | `surface` | 6.25:1 | 10.93:1 |
| `error` | `surfaceContainerHigh` | 5.36:1 | 8.47:1 |
| `onSurfaceVariant` | `surface` | 8.92:1 | 10.89:1 |
| `onSurfaceVariant` | `surfaceContainerHigh` | 7.65:1 | 8.44:1 |

---

## 4. Tipografi

Font: **Roboto (font sistem)** — tidak menambah byte APK. Hash & path teknis: `FontFamily.Monospace` (Roboto Mono di mockup; di perangkat jatuh ke monospace sistem).

| Token M3 | Size / Line (sp) | Weight | Tracking | Dipakai untuk |
|---|---|---|---|---|
| displaySmall | 36 / 44 | 400 | 0 | Angka progres besar (68 %, 7,9 GB) |
| headlineMedium | 28 / 36 | 400 | 0 | Judul LargeTopAppBar (Ringkasan, Manifest, Sampah, Riwayat) |
| headlineSmall | 24 / 32 | 400 | 0 | Judul onboarding/hasil, angka GB di kartu ringkasan (Medium 500), judul dialog/sheet |
| titleLarge | 22 / 28 | 400 | 0 | Judul TopAppBar kecil, angka statistik scan |
| titleMedium | 16 / 24 | 500 | 0.15 | Nama manifest, nama file di detail, angka hasil |
| titleSmall | 14 / 20 | 500 | 0.1 | Judul kartu/grup, judul banner |
| bodyLarge | 16 / 24 | 400 | 0.5 | Baris list utama |
| bodyMedium | 14 / 20 | 400 | 0.25 | Isi kartu, deskripsi |
| bodySmall | 12 / 16 | 400 | 0.4 | Metadata, helper text |
| labelLarge | 14 / 20 | 500 | 0.1 | Tombol, subheader, label kartu |
| labelMedium | 12 / 16 | 500 | 0.5 | Label statistik, NavigationBar |
| labelSmall | 11 / 16 | 500 | 0.5 | "Opsional", badge |
| *HashTextStyle* | 11 / 16 | 400 mono | 0 | SHA-256, BVP1, path `/sdcard/...` |

### 4.1 Aturan angka tabular (`tnum`)

- **Wajib** `fontFeatureSettings = "tnum"` (helper `TextStyle.tabular()`) untuk: ukuran (B/KB/MB/GB), jumlah file, persentase, MB/s, sisa waktu, tanggal-jam, batch ID. Tujuannya angka tidak "bergoyang" saat progres berjalan.
- Format angka **id-ID**: pemisah ribuan titik (`48.212`), desimal koma (`21,6 GB`), jam dengan titik (`23.31`). Satuan memakai basis 1024 tetapi ditulis "GB/MB" (konsisten dengan PRD).
- Format dikerjakan di mapper/ViewModel, **bukan** di composable (B8.10).
- Hash ditampilkan dikelompokkan per 4 karakter hex dan bisa disalin (ikon copy) — memudahkan pencocokan manual dengan `sha256sum`.

---

## 5. Shape, elevation, spacing

### 5.1 Shape

| Token | Radius | Komponen |
|---|---|---|
| extraSmall | 4dp | OutlinedTextField, Snackbar |
| *StatusChipShape* | 6dp | Chip status file |
| small | 8dp | FilterChip, thumbnail |
| medium | 12dp | Card, banner |
| large | 16dp | Extended FAB |
| extraLarge | 28dp | AlertDialog, ModalBottomSheet |
| full | 50% | Button (20dp/24dp), SegmentedButton, pill nav, Switch |

### 5.2 Elevation (tonal, bukan bayangan)

| Level | Implementasi | Komponen |
|---|---|---|
| 0 | `surface` | Scaffold, TopAppBar (belum scroll), OutlinedCard |
| 1 | `surfaceContainerLow` + shadow 1dp | ElevatedCard manifest, ModalBottomSheet |
| 2 | `surfaceContainer` | NavigationBar, bottom action bar, TopAppBar saat scroll |
| 3 | `surfaceContainerHigh` + shadow 3dp | Extended FAB (primaryContainer), AlertDialog |

Low-end: maksimal satu bayangan per layar (FAB **atau** dialog), tidak ada `Modifier.blur`, scrim polos alpha 32%.

### 5.3 Spacing (grid 4dp/8dp)

| Token | dp | Contoh |
|---|---|---|
| xxs | 2 | Jarak judul–subjudul di kartu |
| xs | 4 | Ikon–teks di chip |
| sm | 8 | Antar kartu ringkasan, antar chip |
| md | 12 | Antar kartu di kolom, padding banner vertikal |
| lg | 16 | Padding layar horizontal, padding kartu |
| xl | 24 | Padding dialog/sheet |
| xxl | 32 | Ruang atas layar hero |
| Touch target | 48 | IconButton, checkbox wrapper, baris list (min 56/72) |

---

## 6. Komponen Material 3 & state

| Komponen | Dipakai di (mockup) | Default | Selected / Aktif | Disabled | Loading / proses |
|---|---|---|---|---|---|
| `Scaffold` | semua | `surface` | — | — | — |
| `LargeTopAppBar` | 03, 06, 14, 15, 17, 18 | judul headlineMedium | collapse saat scroll → `surfaceContainer` | — | — |
| `TopAppBar` (small) | 02, 05, 08–13, 16 | judul titleLarge + back | Contextual (mode pilih) `surfaceContainerHigh`, ikon close + "N dipilih" (07) | — | — |
| `NavigationBar` | 03, 06, 14, 15, 18 | ikon `onSurfaceVariant` | pill `secondaryContainer` + label `onSurface` | — | — |
| `ExtendedFloatingActionButton` | 03 (Impor), 06/18 (Verifikasi penuh) | `primaryContainer` | — | disembunyikan bila tidak ada aksi | ikon diganti `CircularProgressIndicator` 24dp `[ASUMSI UX]` |
| `Button` (Filled) | 01, 07, 11, 13 | `primary` | — | `onSurface` 12% / teks 38% (01 "Lanjut", 17) | label + progress kecil |
| `FilledTonalButton` | 02, 08, 10 | `secondaryContainer` | — | idem | — |
| `OutlinedButton` | 01, 05, 10, 13 | border `outline`, teks `primary` | — | idem | — |
| `OutlinedButton` destruktif | 14 (Kosongkan) | border & teks `error` | — | idem | — |
| `Button` destruktif (`error`) | 12 (aktif setelah HAPUS diketik) | `error`/`onError` | — | **disabled sampai teks = `HAPUS`** (12) | — |
| `TextButton` | 02, 04, 12, 14 | teks `primary` | — | 38% | — |
| `FilterChip` | 07, 08 | border `outlineVariant` | `secondaryContainer` + ikon check | 38% | — |
| `SegmentedButton` (single) | 11 (metode), 15 (filter), 16 (tema) | border `outline` | `secondaryContainer` + check | 38% | — |
| `Checkbox` | 07 | border `onSurfaceVariant` | `primary` + check `onPrimary` | 38% | — (tri-state untuk header grup) |
| `Switch` | 16 | track `surfaceContainerHighest` | track `primary`, thumb `onPrimary` | 38% | — |
| `Slider` (M3 2024) | 16 (N hari 0–90) | track `secondaryContainer` | active `primary` | 38% | — |
| `LinearProgressIndicator` | 03 (umur), 05, 06, 10 | track `surfaceContainerHighest` | indikator `primary` / `safe` | — | determinate saja (indeterminate hanya fase enumerasi awal) |
| `Card` / `ElevatedCard` / `OutlinedCard` | semua | lihat §5.2 | kartu ringkasan bisa diklik → daftar terkait | — | — |
| `ListItem` | 06, 07, 08, 15, 16 | 56/72dp | baris terpilih: checkbox aktif | — | — |
| `ModalBottomSheet` | 12 | `surfaceContainerLow`, drag handle | — | — | — |
| `AlertDialog` | 04 | `surfaceContainerHigh`, ikon `error` | — | — | — |
| `Snackbar` | 13, 15 | `inverseSurface` + aksi `inversePrimary` | — | — | — |
| `OutlinedTextField` | 12 | border `outline` | fokus: border 2dp `primary` | — | — |
| Status chip (custom `Surface`) | 05–15 | lihat §3 | — | — | — |
| Banner (custom `Surface`) | 01–03, 08, 10, 12, 14, 17 | `surfaceContainerHigh` (info), `unsafeContainer` (peringatan), `errorContainer` (blokir) | — | — | — |

---

## 7. Ikonografi

Hanya ikon yang dipakai disalin sebagai VectorDrawable dari Material Icons (Apache 2.0) — **tanpa `material-icons-extended`** (B8.11). Daftar: arrow_back, close, more_vert, settings, refresh/sync, home, description, delete, history, folder, image, videocam, check, check_circle, warning, error, info, lock, shield (verified_user), upload, download, pause, play_arrow, restore, thermostat, battery_full, notifications, content_copy, laptop, smartphone, chevron_right, add.

---

## 8. Kode referensi Compose (`ui/theme/`)

File yang sama juga tersedia terpisah di `compose/ui/theme/` di dalam paket ini. Ganti `package` sesuai modul (`:app` atau `:core:ui`).

### 8.1 `Color.kt`

```kotlin
package com.backupverifier.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// AUTO-GENERATED dari tokens.py — jangan edit manual; ubah tokens.py lalu jalankan ulang gen_ds.py.
// Primary: Trust Teal / Deep Cyan-Slate. Tidak ada warna ungu bawaan Material 3.

// ---------- Light ----------
val LightPrimary = Color(0xFF00687A)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFB3EBF7)
val LightOnPrimaryContainer = Color(0xFF001F26)
val LightSecondary = Color(0xFF4A6268)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFCDE7ED)
val LightOnSecondaryContainer = Color(0xFF051F24)
val LightTertiary = Color(0xFF48607B)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFD0E4FF)
val LightOnTertiaryContainer = Color(0xFF011D34)
val LightError = Color(0xFFB42318)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD5)
val LightOnErrorContainer = Color(0xFF410001)
val LightBackground = Color(0xFFF5FAFB)
val LightOnBackground = Color(0xFF171D1E)
val LightSurface = Color(0xFFF5FAFB)
val LightOnSurface = Color(0xFF171D1E)
val LightSurfaceVariant = Color(0xFFDBE4E6)
val LightOnSurfaceVariant = Color(0xFF3F484A)
val LightOutline = Color(0xFF6F797B)
val LightOutlineVariant = Color(0xFFBFC8CA)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFEFF5F6)
val LightSurfaceContainer = Color(0xFFE9EFF0)
val LightSurfaceContainerHigh = Color(0xFFE3E9EA)
val LightSurfaceContainerHighest = Color(0xFFDEE3E5)
val LightSurfaceDim = Color(0xFFD5DBDC)
val LightSurfaceBright = Color(0xFFF5FAFB)
val LightInverseSurface = Color(0xFF2B3133)
val LightInverseOnSurface = Color(0xFFECF2F3)
val LightInversePrimary = Color(0xFF84D2E6)
val LightScrim = Color(0xFF000000)

// ---------- Dark ----------
val DarkPrimary = Color(0xFF84D2E6)
val DarkOnPrimary = Color(0xFF00363F)
val DarkPrimaryContainer = Color(0xFF004E5C)
val DarkOnPrimaryContainer = Color(0xFFB3EBF7)
val DarkSecondary = Color(0xFFB1CBD1)
val DarkOnSecondary = Color(0xFF1C3439)
val DarkSecondaryContainer = Color(0xFF334A50)
val DarkOnSecondaryContainer = Color(0xFFCDE7ED)
val DarkTertiary = Color(0xFFB1C8E8)
val DarkOnTertiary = Color(0xFF1A3148)
val DarkTertiaryContainer = Color(0xFF31485F)
val DarkOnTertiaryContainer = Color(0xFFD0E4FF)
val DarkError = Color(0xFFFFB4AB)
val DarkOnError = Color(0xFF690005)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)
val DarkBackground = Color(0xFF0F1416)
val DarkOnBackground = Color(0xFFDEE3E5)
val DarkSurface = Color(0xFF0F1416)
val DarkOnSurface = Color(0xFFDEE3E5)
val DarkSurfaceVariant = Color(0xFF3F484A)
val DarkOnSurfaceVariant = Color(0xFFBFC8CA)
val DarkOutline = Color(0xFF899294)
val DarkOutlineVariant = Color(0xFF3F484A)
val DarkSurfaceContainerLowest = Color(0xFF0A0F10)
val DarkSurfaceContainerLow = Color(0xFF171D1E)
val DarkSurfaceContainer = Color(0xFF1B2122)
val DarkSurfaceContainerHigh = Color(0xFF252B2C)
val DarkSurfaceContainerHighest = Color(0xFF303637)
val DarkSurfaceDim = Color(0xFF0F1416)
val DarkSurfaceBright = Color(0xFF353A3C)
val DarkInverseSurface = Color(0xFFDEE3E5)
val DarkInverseOnSurface = Color(0xFF2B3133)
val DarkInversePrimary = Color(0xFF00687A)
val DarkScrim = Color(0xFF000000)

/** Token semantik status file (di luar ColorScheme M3). */
@Immutable
data class StatusColors(
    val safe: Color,
    val onSafe: Color,
    val safeContainer: Color,
    val onSafeContainer: Color,
    val fresh: Color,
    val onFresh: Color,
    val freshContainer: Color,
    val onFreshContainer: Color,
    val unsafe: Color,
    val onUnsafe: Color,
    val unsafeContainer: Color,
    val onUnsafeContainer: Color,
    val pending: Color,
    val onPending: Color,
    val pendingContainer: Color,
    val onPendingContainer: Color,
)

val LightStatusColors = StatusColors(
    safe = Color(0xFF1B6B4A),
    onSafe = Color(0xFFFFFFFF),
    safeContainer = Color(0xFFB5F1CF),
    onSafeContainer = Color(0xFF002113),
    fresh = Color(0xFF745B00),
    onFresh = Color(0xFFFFFFFF),
    freshContainer = Color(0xFFFFE08A),
    onFreshContainer = Color(0xFF241A00),
    unsafe = Color(0xFF8A4F00),
    onUnsafe = Color(0xFFFFFFFF),
    unsafeContainer = Color(0xFFFFDCBF),
    onUnsafeContainer = Color(0xFF2D1600),
    pending = Color(0xFF4A6268),
    onPending = Color(0xFFFFFFFF),
    pendingContainer = Color(0xFFCDE7ED),
    onPendingContainer = Color(0xFF051F24),
)

val DarkStatusColors = StatusColors(
    safe = Color(0xFF8FD8B0),
    onSafe = Color(0xFF003822),
    safeContainer = Color(0xFF005234),
    onSafeContainer = Color(0xFFABF5CB),
    fresh = Color(0xFFE9C34A),
    onFresh = Color(0xFF3D2E00),
    freshContainer = Color(0xFF584400),
    onFreshContainer = Color(0xFFFFE08A),
    unsafe = Color(0xFFFFB874),
    onUnsafe = Color(0xFF4A2800),
    unsafeContainer = Color(0xFF6A3C00),
    onUnsafeContainer = Color(0xFFFFDCBF),
    pending = Color(0xFFB1CBD1),
    onPending = Color(0xFF1C3439),
    pendingContainer = Color(0xFF334A50),
    onPendingContainer = Color(0xFFCDE7ED),
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }
```

### 8.2 `Type.kt`

```kotlin
package com.backupverifier.ui.theme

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
```

### 8.3 `Shape.kt`

```kotlin
package com.backupverifier.ui.theme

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
```

### 8.4 `Theme.kt`

```kotlin
package com.backupverifier.ui.theme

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

private val LightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    surfaceDim = LightSurfaceDim,
    surfaceBright = LightSurfaceBright,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    inversePrimary = LightInversePrimary,
    scrim = LightScrim,
)

private val DarkScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    surfaceDim = DarkSurfaceDim,
    surfaceBright = DarkSurfaceBright,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    inversePrimary = DarkInversePrimary,
    scrim = DarkScrim,
)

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
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkScheme
        else -> LightScheme
    }
    // Warna status TIDAK pernah ikut dynamic color.
    val status = if (darkTheme) DarkStatusColors else LightStatusColors
    CompositionLocalProvider(LocalStatusColors provides status) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BvTypography,
            shapes = BvShapes,
            content = content,
        )
    }
}

/** Akses: MaterialTheme.status.safe, .freshContainer, dst. */
val MaterialTheme.status: StatusColors
    @Composable @ReadOnlyComposable get() = LocalStatusColors.current
```

### 8.5 Contoh pemakaian token status

```kotlin
@Composable
fun StatusChip(label: String, icon: ImageVector, container: Color, content: Color) {
    Surface(color = container, contentColor = content, shape = StatusChipShape) {
        Row(Modifier.height(24.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

// VERIFIED siap dihapus
StatusChip("Terverifikasi", Icons.Filled.CheckCircle,
    MaterialTheme.status.safeContainer, MaterialTheme.status.onSafeContainer)
```

> `BELUM DIVERIFIKASI`: nama parameter `surfaceContainer*` di `lightColorScheme()` tersedia sejak Material3 1.2.0; cocokkan dengan versi di `docs/VERSIONS.md` saat F0.
