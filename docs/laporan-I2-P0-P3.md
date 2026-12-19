# Laporan Iterasi 2, fase P0–P4

19 Des 2026 · branch `fitur-lanjutan`

## Status

| Fase | Commit | Build + tes unit | Diuji di perangkat |
| --- | --- | --- | --- |
| P0 ikon bar sistem | `fcde869` | Lulus | **Belum** |
| P1 bahasa | `6f531e5` | Lulus (`LocaleHelperTest`, `StringsParityTest`) | **Belum** |
| P2 halaman kategori | `e5e9fd1` | Lulus; tes DAO instrumentasi dikompilasi | **Belum** |
| P3 pratinjau + buka dengan | `a0b168a` | Lulus (`PreviewRulesTest`) | **Belum** |
| P4 hapus manual + migrasi v4 | (commit P4) | Lulus (`ManualDeletionGateTest`, `DeletionGateTest` tanpa perubahan); tes instrumentasi dikompilasi | **Belum** |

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
- P5/P6 (backup) ditahan.

## P4 — Hapus manual file Belum aman

- **Jalur terpisah.** `DeleteExecutor.executeManual` + `ManualDeletionGate`. `DeletionGate.kt` dan `DeletionGateTest.kt` **tidak berubah** (`git diff` kosong). Pagar yang dipertahankan: di luar root, folder sampah, `Android/` dan folder berawalan titik, symlink, file hilang, bukan file biasa, 0 byte, berubah sejak pindai (`SKIPPED_CHANGED`). Syarat tambahan: baris scan harus masih berstatus Belum aman saat gerbang dicek.
- **Cakupan "folder"** = file Belum aman terindeks di folder itu untuk alasan tab aktif. Bukan hapus rekursif: subfolder dan file berstatus lain tidak tersentuh (diuji).
- **Konfirmasi**: dialog dengan peringatan "tidak ada di backup", jumlah, byte, 6 contoh nama, dua pilihan: pindah ke sampah app (terpilih lebih dulu) atau hapus permanen (wajib mengetik `HAPUS`; dicek ulang di ViewModel dan lewat `PermanentConfirmation`, bukan hanya UI).
- **Pintu masuk**: tombol "Hapus manual" per folder di halaman Belum aman; di daftar file ada kotak centang + "Hapus manual" (terpilih) + "Semua di folder". Aksi dari layar detail file belum dibuat.
- **Log**: `deletion_log.kind` (`VERIFIED`/`MANUAL_UNVERIFIED`); `sha256`, `manifestId`, `manifestRelPath` kini boleh null. Riwayat menampilkan label "Manual · tanpa bukti backup"; ekspor CSV riwayat menambah kolom `jenis`. Sampah dan pemulihan bekerja sama untuk kedua jenis (kolom `kind` ikut tersalin ke baris RESTORE).
- **Migrasi Room v3 → v4** (`MIGRATION_3_4`): tabel dibangun ulang, semua baris disalin dengan id yang sama dan `kind = 'VERIFIED'`, indeks dibuat ulang; DDL sama dengan `schemas/4.json`. Diuji di `MigrationV4Test` (instrumentasi). Rantai v1→v4 di `ResultsQueryTest` ikut diperbarui.
- **Rekonsiliasi `PENDING`** memakai `Reconciler` yang sudah ada (tanpa perubahan); diuji untuk baris manual (`manual_mati_di_tengah...`).
- **Metrik G2 / audit**: tidak ada tool di repo yang membaca `deletion_log` (`tools/`), jadi tidak ada yang perlu dilewati sekarang. Bila nanti `bv audit` dibuat, ia harus melewati `kind = MANUAL_UNVERIFIED`.

Tes instrumentasi baru (belum dijalankan di perangkat): enam tes manual di `DeleteFlowTest` (folder-only, berubah sejak pindai, status berubah, ids + permanen, folder sampah, mati di tengah) dan `MigrationV4Test`.

## Cara menjalankan tes perangkat

`adb install -r` APK debug lalu `adb shell am instrument -w -e class com.diajarkoding.backupverifier.tests.ResultsQueryTest ...` (bukan Gradle `connected*AndroidTest`, lihat `catatan-pengembangan.md` §3).
