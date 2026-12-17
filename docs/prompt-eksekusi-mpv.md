# Prompt Eksekusi — Backup Verifier MVP (flavor `personal`)

> Tempel seluruh isi file ini ke coding agent (mis. Claude Code) di folder proyek kosong.
> Sumber keputusan: PRD "Backup Verifier (Android)", versi 17 Des 2026.

---

## 1. Peran dan tujuan

Kamu adalah Senior Android Engineer (Kotlin, Jetpack Compose). Tugasmu membangun **MVP Backup Verifier** untuk pemakaian pribadi. Aplikasi ini mencocokkan file di HP dengan manifest SQLite yang dibuat di laptop, lalu menghapus file yang terbukti sudah terbackup.

Kerjakan **per fase** (bagian 7). Di akhir setiap fase: build harus lulus, test harus lulus, tulis laporan (bagian 9), lalu **berhenti dan tunggu persetujuan** sebelum lanjut ke fase berikutnya.

## 2. Aturan kerja (wajib)

1. **Jangan mengarang API, versi library, atau perilaku Android.** Sebelum menulis `libs.versions.toml`, cek versi stabil terbaru dari sumber resmi (Google Maven, release notes AndroidX, Kotlin). Catat versi dan sumbernya di `docs/VERSIONS.md`. Kalau tidak bisa memastikan sesuatu, tulis `BELUM DIVERIFIKASI` dan tanyakan.
2. Kode harus compile di setiap commit. Commit kecil dengan pesan jelas.
3. Jangan menambah library di luar daftar bagian 4.3 tanpa alasan tertulis di laporan.
4. **Keselamatan data adalah prioritas di atas kecepatan.** Kalau ragu, pilih perilaku yang tidak menghapus apa pun.
5. Test penghapusan hanya boleh menyentuh folder uji (`/sdcard/BVTest/`) atau storage emulator. **Jangan pernah** menjalankan penghapusan pada data asli saat pengembangan.
6. Bahasa: identifier kode dalam bahasa Inggris; teks UI dan laporan dalam bahasa Indonesia.

## 3. Konteks produk (ringkas)

- **Masalah:** pengguna membackup file HP secara manual ke laptop, tetapi tidak tahu file mana yang benar-benar sudah tersalin, sehingga takut menghapus.
- **Alur:** tool laptop membuat `manifest.bvm` (SQLite) dari **folder tujuan backup** → file disalin ke HP lewat kabel → app mengimpor manifest → app memindai storage HP → mencocokkan berdasarkan **isi file (ukuran + SHA-256)**, bukan nama atau path → menampilkan file yang aman dihapus → pengguna menghapus dengan konfirmasi.
- **Identitas file = (size, SHA-256 penuh).** Nama dan path hanya untuk tampilan. File harus tetap dikenali walau sudah di-rename atau dipindah berkali-kali.
- **Perangkat acuan:** Realme X (Snapdragon 710: 2× Cortex-A75 2,2 GHz + 6× A55 1,7 GHz; RAM 4–8 GB; UFS 2.1; **Android 10 / API 29**, tanpa slot kartu). Fitur API 30+ diuji di emulator.
- Manifest untuk uji dibuat dengan skrip `bv_ref.py` (Python stdlib). Salin skrip itu ke `tools/bv_ref.py` di repo.

## 4. Spesifikasi teknis

### 4.1 Build

| Item | Nilai |
| --- | --- |
| Bahasa / UI | Kotlin, Jetpack Compose, Material 3 |
| `minSdk` / `targetSdk` / `compileSdk` | 29 / 36 / 36 |
| Product flavor | `personal` (dikerjakan sekarang) dan `play` (kerangka kosong saja; diisi di V1) |
| ABI | Tidak ada library native |
| Rilis | R8 full mode, `isMinifyEnabled = true`, `isShrinkResources = true`, locale `id` + `en` |

### 4.2 Akses storage — flavor `personal`

- **Android 10 (API 29):** `android:requestLegacyExternalStorage="true"`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion="29"`). Akses langsung lewat `java.io.File`.
- **Android 11+ (API 30+):** `MANAGE_EXTERNAL_STORAGE`. Minta lewat intent `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`, cek dengan `Environment.isExternalStorageManager()`.
- **Pengaman di startup (API 29):** cek `Environment.isExternalStorageLegacy()`. Kalau `false`, tampilkan layar peringatan yang menjelaskan masalahnya dan jangan lanjut memindai. Cadangan via SAF masuk V1.
- Izin lain: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `POST_NOTIFICATIONS` (runtime, API 33+).
- Root pemindaian: `Environment.getExternalStorageDirectory()`, hanya storage bawaan.

**Pengecualian bawaan:** jangan pernah memindai atau menghapus isi
- `Android/` (seluruhnya),
- folder yang namanya diawali titik (termasuk folder sampah app),
- file 0 byte.

### 4.3 Library yang diizinkan

Compose BOM, Material 3, Navigation Compose, Lifecycle (`collectAsStateWithLifecycle`), Room (KSP), Paging 3 (`room-paging`), WorkManager, DataStore Preferences, Hilt (KSP) + `hilt-work`, kotlinx-coroutines, kotlinx-collections-immutable, ProfileInstaller, Baseline Profile Gradle plugin, Macrobenchmark, androidx.benchmark (microbenchmark). Untuk test: JUnit, Kotest property testing (atau jqwik), Turbine, Room testing, UI Automator.

**Dilarang:** Coil/Glide, Gson/Moshi, OkHttp/Retrofit, Firebase, Play Services, Accompanist, `material-icons-extended`.

### 4.4 Spesifikasi sidik jari `BVP1` (harus identik dengan `bv_ref.py`)

- `C = 16384`.
- Jika `size ≤ 3C`: baca seluruh file. `PF = SHA-256("BVP1" ‖ uint64_le(size) ‖ seluruh_isi)[0..16]`. SHA-256 penuh dihitung dari bacaan yang sama.
- Jika `size > 3C`: offset `head = 0`, `mid = (size / 2 / 4096) * 4096` (pembagian bilangan bulat), `tail = size − C`. `PF = SHA-256("BVP1" ‖ uint64_le(size) ‖ head[C] ‖ mid[C] ‖ tail[C])[0..16]`.
- Gunakan `MessageDigest.getInstance("SHA-256")`. Baca dengan `FileChannel.read(buf, position)` dan semua offset bertipe `Long`.

**Vektor uji wajib** (isi file: `byte[i] = i % 251`):

| Ukuran (byte) | PF (hex, 16 byte) | SHA-256 penuh (hex) |
| --- | --- | --- |
| 1 | `f4322d7049fc3506c0a85d098e268986` | `6e340b9cffb37a989ca544e6bb780a2c78901d3fb33738768511a30617afa01d` |
| 16383 | `5645ebd335113639933d816a5186f645` | `e08c7d58e58b9318263144a618d6f2b6f6825974decd9e6f9371567354b6f566` |
| 16384 | `3c1f3765830eac68831aa4027bbff718` | `4348e3b98e8a327b34ced39c1da9e67cdb4cd5e48e4d7960607a3ae403d35f0c` |
| 49152 | `42052185a3895160b39749b45ec88585` | `664d1e34fe80e8713fefa2b9c30df7d7877bbffd850411ffda14f54bd1ce847c` |
| 49153 | `912429e49a32e7b06d97d8fec9e12643` | `20c61a40632e315a836a16167d41e646abdd4b2392625515df571dcd43284c02` |
| 5000000 | `eb68480351dc41d0cc740a277748265b` | `d9b380b7e7b4216832cfebb75dbef64d95d592bcad101548204a03d9e0ddce70` |

### 4.5 Format manifest (`.bvm`, SQLite)

```sql
CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID;
-- format_version, min_reader_version, hash_algo=sha256, partial_spec=BVP1,
-- created_at (UTC ISO-8601), tool_version, source_label, entry_count
CREATE TABLE entry(id INTEGER PRIMARY KEY, size INTEGER NOT NULL,
  sha256 BLOB NOT NULL CHECK(length(sha256)=32),
  partial BLOB NOT NULL CHECK(length(partial)=16),
  rel_path TEXT NOT NULL, mtime_ms INTEGER, mime TEXT);
CREATE TABLE errors(rel_path TEXT NOT NULL, reason TEXT NOT NULL);
CREATE INDEX entry_size_partial ON entry(size, partial);
CREATE INDEX entry_sha ON entry(sha256);
```

**Validasi impor** (tolak dengan pesan yang jelas jika gagal):

1. Header file SQLite valid dan ukuran file ≤ 200 MB.
2. Buka **read-only**, lalu `PRAGMA integrity_check` harus `ok`.
3. `sqlite_master` hanya berisi tabel/indeks di atas; tolak trigger dan view.
4. `min_reader_version ≤ 1` dan `hash_algo = sha256`.
5. `COUNT(*)` tabel `entry` = `entry_count`.

Kalau `partial_spec` bukan `BVP1`, lewati Tahap 2 dan langsung pakai SHA-256 penuh untuk file yang ukurannya cocok.

Setelah valid, salin manifest ke storage internal app dan pakai lewat `ATTACH DATABASE` (jangan parse ke heap). Jika Room menolak query ke skema `m.`, pakai `SupportSQLiteDatabase` atau `@RawQuery`.

**Umur manifest:** di atas 7 hari tampilkan peringatan; di atas 30 hari **blokir penghapusan**.

### 4.6 Status file dan pipeline

**Status:** `NOT_IN_MANIFEST`, `SIZE_MATCH`, `PROBABLE_MATCH`, `VERIFIED`, `MISMATCH`, `CHANGED_SINCE_HASH`, `UNREADABLE`, `EXCLUDED`.

| Tahap | Aksi | Hasil |
| --- | --- | --- |
| 1 | Ukuran file tidak ada di manifest | `NOT_IN_MANIFEST` (tanpa membaca file) |
| 2 | Hitung PF; cocokkan `(size, partial)` | Cocok → `PROBABLE_MATCH`; tidak cocok → `NOT_IN_MANIFEST`. File ≤ 48 KiB langsung `VERIFIED` atau `NOT_IN_MANIFEST` |
| 3 | SHA-256 penuh, hanya untuk set yang akan dihapus (atau saat pengguna menekan “Verifikasi penuh”) | `(size, sha256)` ada di manifest → `VERIFIED`; tidak ada → `MISMATCH` |

- Catat `(size, lastModified)` sebelum dan sesudah hash. Kalau berubah → `CHANGED_SINCE_HASH`, coba ulang setelah 60 detik, maksimal 3 kali.
- File dengan `lastModified` kurang dari 2 menit lalu ditunda.
- `MISMATCH` yang path relatifnya sama dengan entri manifest diberi label “versi berbeda di backup”.
- **Paralelisme:**
    - Enumerasi: `Dispatchers.IO.limitedParallelism(2)`.
    - Tahap 2: `limitedParallelism(4)`.
    - Tahap 3: `limitedParallelism(2)`, tetapi file ≥ 256 MB diproses satu per satu.
    - Buffer `ByteBuffer.allocateDirect(256 KiB)` per worker, dipakai ulang.
- **Termal dan baterai:**
    - Daftarkan `PowerManager.addThermalStatusListener`. Status `MODERATE` → paralelisme 1 + jeda 50 ms setiap 64 MB. Status `SEVERE` atau lebih → jeda total.
    - Pakai `setRequiresBatteryNotLow(true)`. **Jangan** pakai `setRequiresCharging`.
    - Jeda juga kalau baterai < 15% atau suhu baterai ≥ 42 °C.

### 4.7 Kerja latar dan konsistensi

- Pemindaian berjalan di `CoroutineWorker` (`@HiltWorker`) sebagai unique work (`ExistingWorkPolicy.KEEP`), dengan `setForeground(ForegroundInfo(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC))`.
- Checkpoint per direktori di Room (`PENDING`/`DONE`). Worker yang dimulai ulang melanjutkan dari direktori yang masih `PENDING`.
- Setiap baris file punya `scanGen`. Baris dengan `scanGen` lama setelah scan selesai = file sudah hilang dari HP.
- **Penghapusan dijalankan di ViewModel saat app terbuka, bukan di worker.**

### 4.8 Room (minimal)

Tabel `manifest`, `local_file`, `deletion_log`, `scan_session`, `dir_state`:

- `local_file` menyimpan: `path` (unique), `relPath`, `size`, `lastModified`, `partialHash`, `fullHash`, `fullHashedAt`, `status`, `matchedManifestId`, `matchedRelPath`, `scanGen`, `error`.
- `deletion_log` menyimpan: `batchId`, `originalPath`, `trashPath`, `size`, `sha256`, `manifestId`, `manifestRelPath`, `method` (`TRASH`/`DELETE_PERMANENT`/`RESTORE`), `requestedAt`, `completedAt`, `outcome` (`PENDING`/`OK`/`FAILED`/`SKIPPED_CHANGED`), `error`.

### 4.9 Penghapusan dan sampah (aturan keras)

**File boleh dihapus hanya jika SEMUA syarat ini terpenuhi:**

1. SHA-256 penuh dihitung ulang **dalam sesi hapus yang sama** (≤ 24 jam) dan `(size, sha256)` ada di manifest aktif.
2. `size` dan `lastModified` dicek ulang tepat sebelum aksi, dan tidak berubah.
3. Umur manifest ≤ 30 hari.
4. File tidak terkena pengecualian bawaan (4.2).

**Alur penghapusan:**

- Baris `deletion_log` ditulis dengan `outcome = PENDING` **sebelum** aksi. Saat startup, rekonsiliasi baris `PENDING` dengan mengecek apakah file masih ada.
- **Default = pindah ke sampah:** `File.renameTo()` ke `/sdcard/.BackupVerifier-Sampah/<batchId>/<relPath>`. Buat file `.nomedia` di folder sampah. Setelah dipindah, panggil `MediaScannerConnection.scanFile()` untuk path lama.
- **Hapus permanen** (`File.delete()`) hanya lewat pilihan eksplisit, dengan konfirmasi mengetik `HAPUS`.
- **Layar Sampah:** daftar isi sampah, pulihkan ke path asal (dari `deletion_log`), dan kosongkan **manual**. Tidak ada pengosongan otomatis.
- Proses dalam batch ≤ 500 file. Kegagalan satu file tidak membatalkan file lain.
- **Tidak ada penghapusan otomatis atau terjadwal dalam kondisi apa pun.**

### 4.10 File baru

File `VERIFIED` dengan `lastModified` < N hari (default **N = 30**, bisa diatur 0–90 lewat DataStore) **tetap bisa dihapus**, tetapi:

- ditampilkan di grup kuning terpisah, “Sudah terbackup, masih baru”;
- **tidak** ikut terpilih saat pengguna memilih “Semua siap dihapus”;
- jumlahnya disebut terpisah di layar konfirmasi.

### 4.11 Layar (Compose)

1. **Onboarding izin:** cek legacy/All Files Access dan notifikasi.
2. **Manifest:** impor via `ACTION_OPEN_DOCUMENT`; tampilkan label, tanggal, umur, jumlah entri.
3. **Scan:** progres (file, GB, kecepatan MB/s, status termal), tombol jeda/lanjut.
4. **Ringkasan:** empat kartu — Siap dihapus · Sudah terbackup, masih baru · Kemungkinan cocok, belum diverifikasi penuh · Belum aman. Di bawahnya daftar per folder, diurutkan menurut GB terbesar.
5. **Belum aman:** dikelompokkan per alasan; ekspor daftar path ke CSV lewat `ACTION_CREATE_DOCUMENT`.
6. **Konfirmasi hapus:** jumlah file, GB, nama + umur manifest, metode, 6 thumbnail (`ContentResolver.loadThumbnail` atau `ThumbnailUtils`, 96 px). Tombol default = pindah ke sampah.
7. **Sampah:** pulihkan dan kosongkan.
8. **Riwayat:** isi `deletion_log`; ekspor CSV.

**Aturan Compose:**

- `LazyColumn` dengan `key` stabil (id Room) dan `contentType`.
- Model UI ditandai `@Immutable` dan memakai `ImmutableList` atau Paging.
- Format angka dan tanggal dikerjakan di mapper, bukan di composable.
- Progres di-update maksimal 4×/detik (`sample(250)`).
- Aktifkan Compose compiler reports. Target: 0 composable non-skippable di layar daftar.

## 5. Struktur modul

```text
:app  :core:model  :core:hashing  :core:storage  :core:data  :core:work
:feature:manifest  :feature:scan  :feature:results  :feature:delete  :feature:trash  :feature:log
:baselineprofile  :benchmark
```

`:core:hashing` harus murni JVM (tanpa dependensi Android), supaya bisa di-unit test langsung terhadap vektor 4.4.

## 6. Target performa (Realme X, akan diukur di F6)

| Metrik | Target |
| --- | --- |
| Quick scan (Tahap 1+2), 50.000 file / 64 GB | ≤ 60 detik |
| Verifikasi penuh 64 GB | ≤ 8 menit |
| Throughput pipeline | ≥ 150 MB/s |
| RAM | PSS ≤ 150 MB, Java heap ≤ 64 MB |
| Baterai | Verifikasi penuh 64 GB ≤ 3%; kenaikan suhu baterai ≤ 5 °C |
| Cold startup | TTID ≤ 700 ms, TTFD ≤ 1.200 ms |
| Scroll 5.000 baris | ≤ 1% frame > 16,7 ms |
| Ukuran APK rilis | ≤ 5 MB |

Semua angka ini estimasi. Kalau hasil ukur meleset, laporkan angka asli beserta penyebabnya; **jangan menurunkan standar keselamatan** demi mengejar target.

## 7. Fase pekerjaan

### F0 — Kerangka proyek + spike di Realme X

- Siapkan proyek, modul, version catalog (versi dicek dari sumber resmi), Hilt, flavor, dan CI lokal (`./gradlew check`).
- Buat **layar Diagnostik** (khusus build debug) yang menampilkan:
    - `Build.VERSION.SDK_INT` dan nilai `Environment.isExternalStorageLegacy()`;
    - baris `Features` dari `/proc/cpuinfo` (cukup ditampilkan, tidak dipakai untuk logika);
    - microbenchmark `MessageDigest` SHA-256 pada buffer 64 MB di RAM (MB/s, 1 thread dan 2 thread);
    - throughput baca sekuensial satu file 1 GB di `/sdcard/BVTest/` (MB/s).
- **Selesai jika:** APK debug terpasang di Realme X dan keempat angka di atas tercatat di laporan.

### F1 — `:core:hashing`

- Implementasi `BVP1` + SHA-256 streaming.
- Unit test vektor 4.4 (buat file dengan pola `i % 251`).
- **Property test (≥ 10.000 iterasi lokal):**
    - mengubah 1 byte di posisi acak tidak pernah menghasilkan hash penuh yang sama;
    - menyalin atau me-rename file selalu menghasilkan PF dan hash yang sama.
- Test batas: ukuran 3C−1, 3C, 3C+1; offset di atas 2³¹ (file sparse).
- **Selesai jika:** semua vektor cocok dan property test hijau.

### F2 — Manifest

- Impor, salin ke storage internal, validasi 4.5, `ATTACH`, layar Manifest.
- Test dengan manifest korup, hash 31 byte, trigger, `min_reader_version = 2`, dan `entry_count` salah → semuanya harus ditolak dengan pesan yang jelas.
- **Selesai jika:** manifest dari `tools/bv_ref.py` diterima, dan semua manifest rusak ditolak.

### F3 — Pemindai

- Enumerasi `java.io.File` dengan pengecualian, Tahap 1 + 2, worker, checkpoint, `scanGen`, dan listener termal.
- Instrumentation test: matikan proses di tengah scan (`adb shell am kill`) → scan harus lanjut tanpa mengulang direktori yang sudah `DONE`.
- **Selesai jika:** scan `/sdcard/BVTest/` (dataset uji) menghasilkan status yang benar untuk skenario rename, pindah, diedit, terpotong, duplikat, dan file 0 byte.

### F4 — Hasil

- Layar Ringkasan, daftar per folder (Paging), grup file baru, layar Belum aman, ekspor CSV.

### F5 — Verifikasi penuh + hapus + sampah + riwayat

- Tahap 3, aturan 4.9, layar Konfirmasi, Sampah, Riwayat, rekonsiliasi `PENDING`.
- **Test wajib:**
    1. File diubah antara Tahap 3 dan aksi hapus → `SKIPPED_CHANGED`, file tetap utuh.
    2. Manifest berumur 31 hari → tombol hapus nonaktif.
    3. Pindah ke sampah, lalu pulihkan → file kembali ke path asal dengan SHA-256 sama.
    4. Proses dimatikan di tengah batch → rekonsiliasi benar.
    5. Hapus permanen tanpa mengetik `HAPUS` → tidak bisa dijalankan.
    6. File `NOT_IN_MANIFEST` / `PROBABLE_MATCH` / `MISMATCH` tidak pernah bisa masuk set hapus (uji juga di level repository, bukan hanya UI).

### F6 — Performa dan ukuran

- **Skrip dataset:** `tools/make_dataset.py` membuat ±50.000 file campuran (foto 1–8 MB, dokumen kecil, beberapa video > 2 GB jika ruang cukup) di `/sdcard/BVTest/`, lalu manifest-nya. Jika ruang Realme X tidak cukup untuk 64 GB, ukur pada skala yang muat dan laporkan ekstrapolasinya.
- **Benchmark:** Macrobenchmark startup dan scroll; `TraceSectionMetric` untuk `scan.enumerate`, `scan.partial`, `verify.full`.
- Buat Baseline Profile.
- Ukur baterai dan suhu (`dumpsys batterystats`, `dumpsys battery`).
- Periksa ukuran dengan `apkanalyzer`.
- **Selesai jika:** tabel bagian 6 terisi angka asli dari Realme X.

## 8. Di luar cakupan MVP (jangan dikerjakan)

- SAF / flavor `play`, tool Rust, rilis Play;
- transfer WiFi/QR, cloud, multi-manifest;
- SD card / USB OTG;
- BLAKE3/JNI;
- perceptual hash;
- penghapusan otomatis;
- analytics.

## 9. Format laporan per fase

```markdown
## Laporan F<n>
- Yang dikerjakan: …
- Bukti: perintah yang dijalankan + ringkasan output (test, build, angka benchmark)
- Penyimpangan dari prompt + alasannya
- Hal yang BELUM DIVERIFIKASI
- Risiko / pertanyaan untuk pemilik produk
- Usulan langkah F<n+1>
```

Mulai dari **F0**. Sebelum menulis kode, tampilkan dulu rencana singkat F0 (≤ 15 baris) dan daftar versi library beserta sumbernya.
