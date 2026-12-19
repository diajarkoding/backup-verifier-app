# Laporan Iterasi 2, fase P0–P3

19 Des 2026 · branch `fitur-lanjutan`

## Status

| Fase | Commit | Build + tes unit | Diuji di perangkat |
| --- | --- | --- | --- |
| P0 ikon bar sistem | `fcde869` | Lulus | **Belum** |
| P1 bahasa | `6f531e5` | Lulus (`LocaleHelperTest`, `StringsParityTest`) | **Belum** |
| P2 halaman kategori | `e5e9fd1` | Lulus; tes DAO instrumentasi dikompilasi | **Belum** |
| P3 pratinjau + buka dengan | (commit P3) | Lulus (`PreviewRulesTest`) | **Belum** |

Tidak ada perangkat atau emulator terhubung saat pengerjaan (`adb devices` kosong). Semua tes instrumentasi (`ReasonTabsTest`, `ResultsQueryTest` termasuk dua tes baru, matriks tema, uji locale, uji FileProvider) **belum dijalankan**. Perilaku di Realme X (ColorOS) `BELUM DIVERIFIKASI`.

## Yang diubah

- **P0**: `MainActivity` memanggil `enableEdgeToEdge` ulang tiap tema efektif berubah (`SystemBarStyle.auto { dark }`), jadi warna ikon mengikuti pilihan tema app, bukan `uiMode` sistem. Ditambah `values-night/themes.xml`.
- **P1**: `LocaleHelper` (API 33+: `LocaleManager`; API 29–32: SharedPreferences sinkron + `attachBaseContext` di `Application` dan `Activity` + `recreate()`), `locales_config.xml`, kartu Bahasa di Pengaturan (Sistem/Indonesia/English). Tanpa AppCompat.
- **P2**: rute `category/{cat}` (Siap dihapus, Masih baru, Kemungkinan cocok) dan `category/UNSAFE` (tab per alasan), semuanya menampilkan **folder dulu**; ketuk folder membuka daftar file (`folder?dir&cat`, atau `unsafefolder?dir&reason` untuk Belum aman). Ringkasan hanya kartu + aksi; daftar folder dan stepper hari dihapus dari Ringkasan (stepper sudah ada di Pengaturan, usulan Q4). `BvCollapsingScaffold` (top bar `enterAlways` + tab menempel) dan `BottomActionBar` (menghormati inset navigasi) di `core/designsystem`. Scaffold induk tidak menambah inset untuk rute ini. Alur hapus (`SelectionHolder`, `DeleteScreen`, `DeletionGate`) **tidak diubah**.
- **P3**: pratinjau gambar (`ImageDecoder`, didekode ke ≤1280 px), video (thumbnail + durasi), audio (metadata), PDF (`PdfRenderer`, halaman geser), teks (64 KB pertama). Tombol Buka dengan… / Bagikan lewat `FileProvider` (flavor `personal`, hanya baca, `content://`), file di luar root storage atau di folder sampah app ditolak. Tanpa dependensi baru.

## Batasan dan catatan

- Pratinjau memakai ekstensi file untuk memilih jenis; file dengan ekstensi salah tampil "tidak ada pratinjau".
- HEIC di Android 10 bergantung dukungan perangkat; bila gagal tampil "tidak ada pratinjau".
- Ukuran APK belum diukur ulang (tanpa library baru, perubahan kecil); ukur dengan `apkanalyzer` di build `benchmark` sebelum klaim resmi.
- Tes instrumentasi lama yang mencari teks atau layar `unsafe` lama perlu dijalankan ulang di perangkat.
- P4 (hapus manual) belum dikerjakan. P5/P6 (backup) ditahan.

## Cara menjalankan tes perangkat

`adb install -r` APK debug lalu `adb shell am instrument -w -e class com.diajarkoding.backupverifier.tests.ResultsQueryTest ...` (bukan Gradle `connected*AndroidTest`, lihat `catatan-pengembangan.md` §3).
