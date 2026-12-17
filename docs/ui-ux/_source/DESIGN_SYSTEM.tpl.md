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

{{LIGHT_TABLE}}

### 2.2 Dark mode

{{DARK_TABLE}}

### 2.3 Hierarki surface (Light & Dark)

{{SURF_TABLE}}

---

## 3. Token semantik status file

Status file PRD (FR-16) dipetakan ke 5 keluarga warna. Setiap chip status **selalu** berisi ikon + label teks (tidak mengandalkan warna saja).

{{SEM_TABLE}}

{{SEM_FULL}}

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

{{TEXT_ON_SURFACE}}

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
{{COLOR_KT}}```

### 8.2 `Type.kt`

```kotlin
{{TYPE_KT}}```

### 8.3 `Shape.kt`

```kotlin
{{SHAPE_KT}}```

### 8.4 `Theme.kt`

```kotlin
{{THEME_KT}}```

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
