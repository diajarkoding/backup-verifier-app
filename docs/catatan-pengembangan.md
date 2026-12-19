# Catatan pengembangan (terbaru: 19 Des 2026, F6 dihentikan di tengah jalan)

Status: **F0–F5 selesai dan sudah di-push** (`main`, laporan di `docs/laporan-F*.md`). **F6 (performa) belum selesai**; pekerjaannya dihentikan atas permintaan pengguna. Perubahan F6 di bawah **belum di-commit**.

## 1. Perubahan F6 yang ada di working tree (belum di-commit)

| File | Isi |
| --- | --- |
| `core/work/.../Tracing.kt` (baru) | `traced(name) { }` membungkus `android.os.Trace` untuk blok SINKRON saja |
| `ScanEngine.kt` | slice `scan.enumerate` (enumerasi folder) dan `scan.partial` (hash parsial BVP1) |
| `Stage3Verifier.kt` | slice `verify.full` (SHA-256 penuh per file) |
| `app/build.gradle.kts` | build type `benchmark`: salinan `release` (R8 + shrink), ditandatangani kunci debug, `isDebuggable=false` |
| `app/src/benchmark/AndroidManifest.xml` (baru) | `<profileable android:shell="true">` khusus build benchmark |
| `MainActivity.kt` | `reportFullyDrawn()` setelah frame konten pertama, lalu `postInvalidate()` (Macrobenchmark butuh satu frame sesudah laporan; tanpa itu muncul "No RT frame slice ... after reportFullyDrawn") |
| `benchmark/build.gradle.kts` | modul `com.android.test` self-instrumenting, hanya varian `benchmark` |
| `benchmark/src/main/kotlin/.../Benchmarks.kt` (baru) | `startupCold`, `startupColdNoProfile`, `scrollUnsafeList` (fling 12x turun, 12x naik) |

Tidak ada library baru di luar daftar 4.3 (benchmark-macro-junit4 1.5.0, uiautomator 2.4.1, profileinstaller 1.4.1 sudah ada di version catalog). Versi **belum** dicatat ulang di `docs/VERSIONS.md` (baris "belum dipakai (F6)" perlu diubah).

Tes `scrollUnsafeList` terakhir sudah diubah (daftar dicari ulang tiap fling karena `StaleObjectException` dari Paging) tetapi **belum pernah selesai dijalankan**; hasil scroll belum ada.

## 2. Angka terukur di Realme X (Android 10, tidak di-root, sedang mengisi daya USB)

Data nyata: 50.313 file, 34,22 GB, manifest `media.bvm` 27.824 entri. Hanya baca; tidak ada penghapusan.

| Metrik | Target | Hasil | Catatan |
| --- | --- | --- | --- |
| Quick scan 50 rb file / 34 GB (bukan 64 GB) | <= 60 dtk | **96,9 dtk** (build debug, cache dingin); **83 dan 88 dtk** (build benchmark/R8) | **MELESET.** Scan ulang inkremental (tanpa baca file) 40,8 dtk, jadi enumerasi + stat + commit DB sudah ~40 dtk. Hanya 809 MB dibaca di tahap 2. Penyebab pasti BELUM DIVERIFIKASI (Perfetto sistem tidak bisa dipakai, lihat bagian 3) |
| RAM saat scan | PSS <= 150 MB, heap Java <= 64 MB | PSS puncak **139,8 MB**, heap Java puncak **19,2 MB** (`dumpsys meminfo`, build debug, tiap 3 dtk) | Lolos, tetapi PSS dekat batas. ~63 MB di antaranya grafis (`EGL/GL mtrack`) milik UI, bukan scan |
| Cold startup TTID / TTFD | <= 700 / <= 1.200 ms | **median 306 / 565 ms** (maks 438 / 746), 10 iterasi, build benchmark, data nyata di layar Ringkasan | Lolos. Catatan: `CompilationMode.Ignore()`, tanpa Baseline Profile |
| Ukuran APK rilis | <= 5 MB | **3,56 MB** (`app-personal-benchmark.apk`, R8); unduhan 1,77 MB (`apkanalyzer`) | Lolos. `app-personal-release-unsigned.apk` di disk (1,35 MB) usang; bangun ulang sebelum melaporkan angka resmi |
| Verifikasi penuh 64 GB <= 8 mnt, throughput >= 150 MB/s | | **BELUM DIUKUR** | Rencana: jalankan tahap 3 pada ~19 GB `PROBABLE_MATCH` data nyata (hanya baca) dan ekstrapolasi. Berhenti di layar hasil; JANGAN menekan apa pun di bagian Konfirmasi |
| Baterai <= 3% dan suhu <= +5 °C | | **BELUM DIUKUR** | HP mengisi daya (`status: 2`), jadi persen baterai tidak bermakna. Suhu saat scan: 36,6 -> 38,2 °C (+1,6 °C, selama scan 83–97 dtk). Persen drain butuh kabel dicabut dan adb nirkabel |
| Scroll 5.000 baris <= 1% frame > 16,7 ms | | **BELUM DIUKUR** | Lihat bagian 1 |
| Baseline Profile | | **BELUM DIBUAT** | `BaselineProfileRule` butuh API 33+ atau root; HP ini API 29 tanpa root. Opsi: emulator API 33+ (belum ada system image terpasang, ~1,5 GB unduhan) atau profil tulisan tangan |

## 3. Temuan dan jebakan (penting agar tidak diulang)

- **Macrobenchmark menghapus data aplikasi dan izin storage** bila `CompilationMode.DEFAULT` dipakai (terjadi dua kali). Dengan `CompilationMode.Ignore()` data dan izin bertahan (terbukti). Jangan kembalikan ke `DEFAULT` tanpa menyiapkan ulang data.
- **Jalankan benchmark dengan `adb install -r` + `adb shell am instrument`, bukan Gradle `connected*AndroidTest`**, karena Gradle meng-uninstall aplikasi di akhir. Perintah: `adb shell am instrument -w -e class com.diajarkoding.backupverifier.benchmark.Benchmarks#<tes> -e androidx.benchmark.suppressErrors "EMULATOR,LOW-BATTERY,UNLOCKED" com.diajarkoding.backupverifier.benchmark/androidx.test.runner.AndroidJUnitRunner`.
- **Build benchmark tidak debuggable, jadi `run-as` gagal** (skrip `pulldb.sh` menghasilkan "file is not a database"). Untuk menarik DB, pasang build debug.
- **Perfetto bawaan sistem tidak bisa dipakai lewat shell** di HP ini (`/data/misc/perfetto-traces` tidak ada, `/data/local/tmp` ditolak). Perfetto bawaan Macrobenchmark **berfungsi**; trace per iterasi dihasilkan otomatis. Slice `scan.*`/`verify.full` belum diperiksa muncul di trace (belum ada `TraceSectionMetric`).
- `pm clear` ditolak ColorOS (`CLEAR_APP_USER_DATA`); untuk keadaan bersih pakai `adb uninstall` lalu pasang ulang. Mengimpor ulang manifest yang sama TIDAK membersihkan hasil scan.
- `ui.sh tap` hanya mencetak koordinat; pakai `tapt.sh` untuk benar-benar menekan. Teks di dump XML memakai `&amp;`/`&lt;`.
- `adb install -r` build release-like di atas debug: izin storage runtime bisa hilang; selalu cek layar onboarding.
- Dialog izin storage: tombol "Allow" di (540, 1322) pada layar 1080x2340.

## 4. Perubahan di luar sesi saya (ditemukan 19 Des)

Repo di `main` sudah berubah dari pihak lain: merge PR #1 (`ui-ux`, redesain UI dengan navigasi bawah Summary/Manifest/Trash/History) dan PR #2 (`i18n-strings`, **semua teks UI pindah ke `res`, Inggris default, Indonesia di `values-in`**). Akibatnya:
- Laporan F1–F5 menyebut teks UI berbahasa Indonesia; UI sekarang Inggris pada HP berbahasa Inggris. Skrip otomasi UI saya (`tapt.sh`) harus memakai teks Inggris ("Scan storage", "Start / resume", "Allow access").
- Tes instrumentasi yang mencari teks Indonesia **belum dijalankan ulang** setelah merge; status 37 tes lulus berlaku untuk kode sebelum PR itu. BELUM DIVERIFIKASI pada `main` sekarang.

## 5. Keadaan HP saat ini

- Terpasang: build **benchmark** (`com.diajarkoding.backupverifier`) + APK `com.diajarkoding.backupverifier.benchmark`. Izin storage diberikan, manifest `Media` (27.824 entri, 17 Des) aktif, scan penuh selesai (ringkasan: 1.775 file "Ready to delete" = file <= 48 KiB; sisanya belum tahap 3).
- `/sdcard/Download/media.bvm` ada. `/sdcard/BVTest/ds` sisa uji F0 (tidak diubah). Sampah aplikasi kosong. Tidak ada penghapusan data asli di sesi mana pun.
- Proses `am instrument` benchmark dan sampler memori yang saya jalankan sudah dihentikan.

## 6. Sisa pekerjaan F6 (urutan saran)

1. Jalankan `scrollUnsafeList` (sudah dibangun ulang; pasang APK benchmark dan jalankan perintah di bagian 3). Hitung jumlah baris yang tergulir (jarak fling / tinggi baris) agar klaim "5.000 baris" jujur; laporkan P50/P90/P95/P99 `frameDurationCpuMs` dan `frameOverrunMs`.
2. Tahap 3 pada data nyata (read-only) untuk throughput dan waktu; sampel PSS/heap dengan `memsamp.sh` (pola grep sudah diperbaiki: `^ +TOTAL +[0-9]|Java Heap:`).
3. Tambah `TraceSectionMetric` untuk `scan.enumerate`, `scan.partial`, `verify.full` dan buktikan slice muncul; pakai untuk menjelaskan 83–97 dtk quick scan, lalu putuskan apakah ada optimasi aman (mis. ukuran commit, paralelisme enumerasi). Jangan mengendurkan pemeriksaan keselamatan demi target.
4. Baseline Profile (emulator API 33+ atau profil tulisan tangan) dan ukur ulang startup; bandingkan dengan `startupColdNoProfile`.
5. Baterai: minta pengguna mencabut kabel (adb nirkabel), jalankan tahap 3 ~19 GB, ambil `dumpsys batterystats`/`dumpsys battery`.
6. `tools/make_dataset.py` (nama dari PRD) belum ditulis. Ruang HP tinggal ~5,2 GB (96% penuh): batasi dataset <= 2–2,5 GB dan sisakan >= 2,5 GB bebas.
7. Bangun ulang APK rilis untuk ukuran resmi, perbarui `docs/VERSIONS.md`, tulis `docs/laporan-F6.md` (format bagian 9), jalankan `./gradlew check` dan tes instrumentasi di `main` terbaru, commit lokal.
8. Pulihkan HP ke keadaan akhir: manifest `media.bvm` + scan segar.

## 7. Pekerjaan terbuka dari F5 (belum berubah)

Retry tahap 3 (60 dtk x3), penghapusan per folder di UI, ekspor CSV riwayat lewat layar di HP, upgrade DB v1->v2->v3 di HP nyata, netralisasi CSV injection, thumbnail pada foto/video asli, dark mode/font besar/TalkBack.

## 8. Manifest `media` baru, penamaan, dan verifier lebih presisi (19 Des 2026)

- Konvensi nama manifest: `docs/penamaan-manifest.md` (`<label>_<YYYYMMDD>T<HHMMSS>Z.bvm`, UTC, label `[a-z0-9-]`). `tools/bv_ref.py` (v`ref-py-2`) membuat nama otomatis, menormalkan path ke NFC, melewati `.DS_Store`, dan membuang file yang berubah saat di-hash ke tabel `errors`.
- Manifest: `reports/manifests/media_20261218T173527Z.bvm`, 23.632 entri dari `Audio, Documents, Images, Others, Videos` (91,03 GB, 0 error, 60 dtk). Pemeriksa independen (meniru `ManifestValidator`, cocokkan disk, hitung ulang BVP1/SHA-256 untuk 203 sampel) lulus semua.
- App: alasan status kini kode terstruktur `ReasonCode` di kolom `local_file.error` (tanpa migrasi; teks lama tetap tampil), detail file menjelaskan tahap yang gagal dan "belum diverifikasi penuh", jumlah salinan di backup, serta verifikasi penuh otomatis setelah pindai (`AutoVerifier`, setelan `auto_full_verify`, default aktif). Aturan hapus (`DeletionGate`, verifikasi per sesi sebelum hapus) tidak diubah.
- Catatan: alur hapus tetap memverifikasi ulang dalam sesinya sendiri, jadi membaca ulang file besar saat hapus.
- Uji nyata (Realme X, 19 Des 2026, manifest `media` 23.632 entri, scan penuh + verifikasi otomatis): 50.310 file. `PROBABLE_MATCH` 14.161 -> **0**; `VERIFIED` 15.936 (19,02 GB); `NOT_IN_MANIFEST` 33.990 (32.447 `NO_SIZE`, 843 `SAME_SIZE_DIFF_PARTIAL`, 700 `SAME_SIZE_DIFF_HASH`); `EXCLUDED` 383; `CHANGED_SINCE_HASH` 1 (ditunda, baru diubah); `UNREADABLE` 0; `MISMATCH` 0. `tools/verify_scan_db.py` lulus (aturan "VERIFIED <= 48 KiB" diganti: file besar boleh VERIFIED bila SHA-256 penuh cocok; ditambah pemeriksaan konsistensi kode alasan). `sha256sum` langsung di HP untuk 25 file besar acak (seed 7): 25/25 cocok dengan manifest.
- Efek samping uji: `connectedPersonalDebugAndroidTest` mencopot app dari HP (data app lama hilang); app dipasang ulang (build `personal` debug, bukan benchmark).

## 9. Iterasi 2 selesai dan di-merge (20 Des 2026)

- PR #4 (`fitur-lanjutan` → `main`, 13 commit) sudah di-merge; branch dihapus. Hasil uji di Realme X, perbaikan pasca-uji, dan temuan terbuka: `docs/laporan-I2-P0-P3.md` ("Hasil uji di Realme X"). Rencana uji: `docs/pengujian-iterasi-2.md` (§6).
- Perubahan perilaku yang perlu diingat: Ringkasan tanpa tombol "Fully verify"; ganti bahasa di API < 33 tanpa `recreate()`; `InputStream.readNBytes(byte[],int,int)` dilarang (API 33, minSdk 29); `monkey` membuka layar Diagnostik, buka app dengan `am start -n com.diajarkoding.backupverifier/.MainActivity`.
- Keadaan HP: build `personal` debug terbaru terpasang, pindai penuh selesai 20 Des (Belum aman 29.667 file). Dataset `BVTest/i2` sudah terpakai (lihat laporan); siapkan ulang dengan `tools/i2_prepare_device.sh` sebelum uji berikutnya.
- P5/P6 (backup) tetap ditahan.
