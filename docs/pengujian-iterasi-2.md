# Rencana uji Iterasi 2 di Realme X (P0–P4)

19 Des 2026 (hasil 20 Des 2026 di `laporan-I2-P0-P3.md`) · branch `fitur-lanjutan` (sudah di-merge, PR #4) · perangkat RMX1903, Android 10 (API 29), serial `8d7034a5`

Manifest uji: `reports/manifests/takeout_20261219T104700Z.bvm` (dibuat dari `/Users/iskan/Documents/Takeout`: 4.488 entri, 6,26 GB, 0 error). Folder `reports/` tidak ikut git.

## 0. Yang sudah disiapkan (19 Des 2026)

| Hal | Keadaan |
| --- | --- |
| Manifest | `takeout_20261219T104700Z.bvm` ada di `reports/manifests/` **dan** di `/sdcard/Download/` HP. **Belum diimpor** ke app (impor lewat intent `VIEW` tidak berhasil; impor dari layar Manifest, langkah 1) |
| Dataset uji | `/sdcard/BVTest/i2/` (58 file, 24,9 MB), SHA-256 semua file di HP dicocokkan dengan sumbernya: sama. mtime lama (60 hari) dan baru (hari ini) terjaga |
| Harapan | `reports/i2/ground-truth.json` (status dan kategori yang diharapkan per file) |
| APK | build `personal` debug dari commit `9aa0285` terpasang dengan `install -r` (data app tetap) |
| Migrasi v3 → v4 | **Sudah terbukti di data nyata**: DB HP berisi 24.346 baris `deletion_log`; setelah app dibuka, `user_version = 4`, 24.346 baris utuh (semua `kind = VERIFIED`, semua `sha256` terisi), `integrity_check = ok`, tidak ada crash. Cadangan DB v3: `reports/device-backup/v3-backup_verifier.db*` |

Isi dataset dan hasil yang diharapkan (hanya untuk dataset ini; angka total di Ringkasan juga memuat file asli HP):

| Folder (di `BVTest/i2/`) | Isi | Status harapan | Kategori |
| --- | --- | --- | --- |
| `siap/` | 24 jpg salinan persis dari Takeout, umur 60 hari | `VERIFIED` | Siap dihapus |
| `baru/` | 8 jpg salinan persis, dibuat hari ini | `VERIFIED` | Masih baru |
| `campur/` | 3 jpg persis (60 hari) + 3 jpg acak (tidak ada di manifest) | 3 `VERIFIED` + 3 `NOT_IN_MANIFEST` | Siap + Belum aman |
| `belum/` | 3 jpg acak + 1 txt | `NOT_IN_MANIFEST` | Belum aman (alasan "tidak ada di backup") |
| `belum/dalam/` | 3 jpg acak (subfolder) | `NOT_IN_MANIFEST` | Belum aman |
| `belum/beda-isi/` | 6 jpg dari Takeout dengan 1 byte diubah (di luar jendela BVP1) | lolos tahap 2, `MISMATCH` di SHA-256 penuh | Belum aman (alasan "isi berbeda") |
| `preview/` | 2 mp4, 1 png, 1 jpg (persis Takeout); `dokumen.pdf` (3 halaman), `catatan.txt` (± 150 KB, UTF-8), `arsip.zip` (kosong) | 4 `VERIFIED`, 3 `NOT_IN_MANIFEST` | Siap + Belum aman |

Total harapan dataset: 31 Siap, 8 Baru, 19 Belum aman (13 `NOT_IN_MANIFEST` + 6 `MISMATCH`). Umur 60 hari dan 0 hari membuat hasil sama untuk setelan "batas file baru" 1–59 hari (HP saat ini 25).

## 1. Aturan keselamatan

- **Semua aksi hapus/pindah HANYA di `BVTest/i2/`.** Folder lain di HP berisi data asli. Jangan pilih "Semua siap dihapus", jangan tekan tombol "Verify & review" di Ringkasan atau halaman kategori tanpa memilih folder `BVTest/i2/...` dulu (tombol itu mencakup SEMUA file Siap/Kemungkinan cocok, termasuk milik Anda).
- Untuk uji hapus terverifikasi, masuk ke folder `BVTest/i2/siap` lalu **centang file satu per satu / per grup di folder itu**, bukan lewat tombol global.
- Hapus permanen hanya pada file dataset. Pilihan default (Sampah) selalu dulu.
- Setelah selesai: kosongkan Sampah dari app dan hapus `/sdcard/BVTest/i2` (`adb shell rm -r /sdcard/BVTest/i2`).

## 2. Langkah dasar

1. Buka app → tab **Manifest** → impor `takeout_20261219T104700Z.bvm` dari Download. Harapan: label `takeout`, 4.488 entri.
2. **Pindai** penyimpanan (Ringkasan → Scan storage). Biarkan sampai selesai, termasuk verifikasi penuh otomatis.
3. Jalankan: `python3 -I tools/i2_verify_device.py scan`
   - Lulus bila semua 58 file dataset berstatus sesuai harapan (`LULUS`).
   - Jika ada yang beda, tempel keluarannya; jangan lanjut ke P4 sebelum ini bersih.

## 3. Uji per fase

### P0 — Ikon bar sistem mengikuti tema app
Ganti mode gelap sistem dari komputer: `adb -s 8d7034a5 shell cmd uimode night yes` / `no`. Ganti tema app di Pengaturan → Tampilan → Tema (Sistem/Terang/Gelap).

| # | Sistem | Tema app | Harapan ikon status bar dan bar navigasi |
| --- | --- | --- | --- |
| 0.1 | terang | Terang | gelap |
| 0.2 | terang | Gelap | **terang** (kasus bug awal) |
| 0.3 | gelap | Terang | **gelap** |
| 0.4 | gelap | Gelap | terang |
| 0.5 | terang/gelap | Sistem | mengikuti sistem |
| 0.6 | — | ganti tema saat app terbuka | ikon berubah seketika tanpa tutup app |

Ulangi 0.2 dan 0.3 dengan navigasi **gestur** dan **3 tombol** (Setelan → Sistem → Navigasi sistem). Ambil tangkapan layar: `adb exec-out screencap -p > nama.png`. Catat bila ColorOS menyimpang.

### P1 — Bahasa
| # | Aksi | Harapan |
| --- | --- | --- |
| 1.1 | Pengaturan → Bahasa → Bahasa Indonesia | Semua teks seketika Indonesia; kembali ke layar yang sama; angka memakai koma (`1,5 MB`) |
| 1.2 | → English | Semua teks Inggris; angka memakai titik |
| 1.3 | → Sistem, lalu ubah bahasa HP | App ikut bahasa HP (HP saat ini en-US) |
| 1.4 | Pindai dengan bahasa Indonesia, tarik bayangan notifikasi | Teks notifikasi pindai berbahasa Indonesia |
| 1.5 | Matikan paksa app, buka lagi | Pilihan bahasa tetap |

### P2 — Halaman per kategori
Folder muncul sebagai `BVTest/i2/...`.

| # | Aksi | Harapan |
| --- | --- | --- |
| 2.1 | Ringkasan | Hanya bar storage, 4 kartu, tombol aksi; **tanpa** daftar folder dan tanpa stepper hari |
| 2.2 | Ketuk kartu "Ready to delete" | Halaman sendiri berisi **folder**; `BVTest/i2/siap` = 24 file, `BVTest/i2/campur` = 3, `BVTest/i2/preview` = 4; urut ukuran terbesar |
| 2.3 | Ketuk `BVTest/i2/siap` | Daftar file folder itu saja (filter awal = Ready); bar bawah (jumlah terpilih, Verify & review) tetap menempel saat scroll |
| 2.4 | Kartu "Backed up, still new" | `BVTest/i2/baru` = 8 file |
| 2.5 | Kartu "Not safe yet" | Tab per alasan; tab "tidak ada di backup": folder `belum` 4, `belum/dalam` 3, `campur` 3, `preview` 3; tab "isi berbeda": `belum/beda-isi` 6. **Bukan** daftar file |
| 2.6 | Ketuk folder di tab Belum aman | Daftar file folder itu untuk alasan tab itu |
| 2.7 | Scroll ke bawah di halaman kategori dengan tab | Top bar terdorong ke atas, **tab tetap terlihat**; scroll naik: top bar muncul lagi |
| 2.8 | Bar bawah di halaman Belum aman ("Export all reasons to CSV") | Tidak ikut scroll; tidak tertutup bar navigasi sistem (gestur dan 3 tombol) |
| 2.9 | Font besar 200% (Setelan → Tampilan) | Tidak ada teks terpotong di top bar dan bar bawah |
| 2.10 | Tombol Back dari setiap halaman | Kembali satu tingkat, tanpa layar kosong |
| 2.11 | Rotasi layar di halaman kategori | Posisi/tab terpertahankan |
| 2.12 | Tab "tidak ada di backup" tanpa data (mis. sebelum pindai) | Tidak crash (pagar tab kosong) |

### P3 — Pratinjau dan Buka dengan (buka file dari `BVTest/i2/preview` lewat Belum aman/Siap → folder → file)
| # | File | Harapan |
| --- | --- | --- |
| 3.1 | `foto.jpg` | Gambar tampil; Buka dengan… → Galeri/Foto terbuka dan bisa menampilkannya |
| 3.2 | `video_0.mp4` | Thumbnail + durasi; Buka dengan… memutar di pemutar video |
| 3.3 | `gambar.png` | Gambar tampil |
| 3.4 | `dokumen.pdf` | Halaman 1 tampil, "Halaman 1 dari 3", tombol Berikutnya/Sebelumnya bekerja; Buka dengan… membuka pembaca PDF (bila ada) |
| 3.5 | `catatan.txt` | Teks tampil, ada catatan "hanya 64 KB pertama" |
| 3.6 | `arsip.zip` | "Tidak ada pratinjau"; Buka dengan… memunculkan chooser atau pesan "tidak ada app" (tanpa crash) |
| 3.7 | Bagikan pada `foto.jpg` | Chooser berbagi muncul; app penerima bisa membaca (hanya baca) |
| 3.8 | Setelah membuka di app lain, kembali ke app | Status file tidak berubah |
| 3.9 | File yang sudah dihapus lalu dibuka detailnya | Tidak crash; tombol buka memberi pesan "tidak bisa dibagikan" |

### P4 — Hapus manual (HANYA folder `BVTest/i2/belum...` dan `campur`)
Setelah tiap langkah jalankan `python3 -I tools/i2_verify_device.py log`.

| # | Aksi | Harapan |
| --- | --- | --- |
| 4.1 | Belum aman → tab "tidak ada di backup" → folder `BVTest/i2/belum` → **Hapus manual** → pilih **Pindah ke Sampah** | Dialog menampilkan peringatan "tidak ada di backup", 4 file, ukuran, 4 nama contoh. Setelah konfirmasi: 4 file di `belum/` hilang dari tempat asal; **`belum/dalam/` dan `belum/beda-isi/` tetap utuh** (tanpa rekursi). Log: 4 baris `MANUAL_UNVERIFIED  TRASH  OK` |
| 4.2 | Tab Trash | Batch dengan 4 file; **Restore** → file kembali persis ke `belum/` (isi sama) |
| 4.3 | `campur` → Hapus manual (folder) | Dialog menyebut **3** file (bukan 6). Setelah: `belum_0..2.jpg` pindah, **`aman_0..2.jpg` (VERIFIED) tidak tersentuh** |
| 4.4 | `belum/dalam` → daftar file → centang 1 file → Hapus manual (terpilih) → Sampah | Hanya 1 file yang pindah |
| 4.5 | Hapus manual → pilih **Hapus permanen** | Tombol konfirmasi nonaktif sampai kolom diisi persis `HAPUS` (huruf kecil/“hapus ” ditolak); setelah itu file hilang, **tidak ada di Sampah**, log `DELETE_PERMANENT OK` |
| 4.6 | Ubah isi satu file dari komputer (`adb shell "echo x >> /sdcard/BVTest/i2/belum/dalam/anak_1.jpg"`) lalu buka dialog dan konfirmasi **tanpa pindai ulang** | File itu dilewati (`SKIPPED_CHANGED`), tetap utuh; yang lain diproses; hasil "dilewati (berubah)" |
| 4.7 | Tab History | Batch manual berlabel "Manual · tanpa bukti backup"; detail batch menampilkan baris tanpa SHA-256 |
| 4.8 | Ekspor CSV riwayat | Ada kolom `jenis` (`VERIFIED`/`MANUAL_UNVERIFIED`); baris lama utuh |
| 4.9 | Matikan paksa app saat hapus ratusan file (opsional; tidak ada di dataset) | Tidak dipakai: dataset terlalu kecil. Diuji otomatis di `DeleteFlowTest.manual_mati_di_tengah...` |
| 4.10 | Jalur lama tidak berubah: `BVTest/i2/siap` → centang 3 file → Verify & review → Pindah ke Sampah | 3 file pindah lewat alur terverifikasi; log `VERIFIED` dengan SHA-256 |
| 4.11 | Pastikan tombol hapus manual **tidak ada** di halaman Siap/Baru/Kemungkinan cocok | Tidak ada |

### Regresi
- Tab Manifest, Trash, History, Settings terbuka tanpa crash.
- `tools/i2_verify_device.py db` setelah semua uji: `integrity ok`, `user_version 4`.
- Ukuran APK rilis: `./gradlew :app:assemblePersonalBenchmark` lalu `apkanalyzer apk file-size` (target ≤ 5 MB; sebelum iterasi: 3,56 MB).

## 4. Tes otomatis di perangkat (instrumentasi)

Hanya jalankan setelah uji manual, karena Gradle `connected*AndroidTest` **mencopot app dan menghapus data app** (`catatan-pengembangan.md` §3). Pakai:
```
./gradlew :app:assemblePersonalDebugAndroidTest
adb -s 8d7034a5 install -r app/build/outputs/apk/androidTest/personal/debug/app-personal-debug-androidTest.apk
adb -s 8d7034a5 shell am instrument -w -e class com.diajarkoding.backupverifier.tests.MigrationV4Test com.diajarkoding.backupverifier.test/androidx.test.runner.AndroidJUnitRunner
```
Ganti `class` dengan `DeleteFlowTest`, `ResultsQueryTest`, `ReasonTabsTest`. Tes ini memakai DB in-memory dan folder milik app (`getExternalFilesDir`), bukan data asli.

## 5. Pemulihan
- Kembalikan DB lama (bila perlu): hentikan app, lalu `adb exec-in run-as com.diajarkoding.backupverifier sh -c 'cat > databases/backup_verifier.db' < reports/device-backup/v3-backup_verifier.db` (hanya berguna dengan build lama; build baru akan memigrasi ulang).
- Bersihkan: kosongkan Sampah dari app; `adb shell rm -r /sdcard/BVTest/i2 /sdcard/Download/takeout_20261219T104700Z.bvm`.

## 6. Hasil pelaksanaan (ringkas)

Rincian dan perbaikan ada di `laporan-I2-P0-P3.md` ("Hasil uji di Realme X"). Lulus: P0, P1 (1.1–1.5), P2 kecuali 2.8/2.9/2.11, P3 termasuk 3.5, P4, instrumentasi 28 tes. Belum diuji: gestur vs 3 tombol, font 200% (2.9), rotasi (2.11), P1.3 dengan bahasa HP yang diubah. Catatan: 1.4 awalnya gagal (notifikasi berbahasa Inggris) dan sudah diperbaiki. Bagian Ringkasan tidak lagi punya tombol "Fully verify"; langkah yang menyebutnya kini dilakukan dari halaman kategori atau folder.
