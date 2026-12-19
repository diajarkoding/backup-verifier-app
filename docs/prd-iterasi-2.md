# PRD Iterasi 2: bahasa, tema, halaman hasil, pratinjau, hapus manual, backup

19 Des 2026 · @Iskan · branch `fitur-lanjutan`

Dokumen ini **menambah** `prd-backup-verifier.md` (PRD dasar). PRD dasar tidak ditulis ulang. Bagian 1 merangkum bagian PRD dasar yang berubah. Label tetap sama: **\[TERVERIFIKASI\]**, **\[BUKTI\]**, **\[ASUMSI\]**, `BELUM DIVERIFIKASI`. Penomoran kebutuhan fungsional melanjutkan dari FR-29.

Rencana eksekusi: `docs/plan-iterasi-2.md`.

## 0. Permintaan asli (diringkas)

| # | Permintaan | Bagian |
| --- | --- | --- |
| 1 | Pilihan bahasa id/en di Pengaturan, default mengikuti sistem | §3 |
| 2 | Di mode gelap, ikon status bar dan navigasi sistem tidak berubah warna menjadi terang | §4 |
| 3 | Daftar hasil scan dipindah dari Ringkasan; setiap kategori (Siap dihapus, Masih baru, Kemungkinan cocok, Belum aman) punya halaman sendiri | §5 |
| 4 | File bisa dipratinjau di app atau dibuka di app lain yang mendukung ekstensinya | §6 |
| 5 | Tombol aksi di halaman kategori menempel di bawah dan tidak ikut scroll | §5.3 |
| 6 | Halaman bertab memakai top bar yang menyusut saat scroll (padanan SliverAppBar) | §5.4 |
| 7 | Backup ke perangkat tujuan (jaringan yang sama, OTG/USB), dengan struktur folder template atau custom, sekaligus membuat manifest; mode salin atau pindah | §8 |
| 8 | Hapus manual file/folder yang belum aman | §7 |
| 9 | Halaman Belum aman menampilkan daftar folder terakhir (seperti Siap dihapus); file muncul setelah folder diketuk | §5.2 |

## 1. Perubahan terhadap PRD dasar

| Bagian PRD dasar | Isi lama | Perubahan |
| --- | --- | --- |
| B2 Non-tujuan | "Membuat backup / transfer file (app tidak menyalin apa pun)" | **Dicabut sebagian.** App bisa menyalin atau memindah file ke tujuan backup (§8). Prinsip FR-02 tetap berlaku: manifest dibuat dari isi yang dibaca **di tujuan**, bukan dari hash sumber |
| B2 Non-tujuan | SD card / USB OTG di V2 | OTG dimajukan, tetapi **hanya sebagai tujuan backup**, bukan sumber scan |
| B15.1 #10 | SD card/OTG ditunda ke V2 | Lihat baris di atas |
| B6 FR-18 | Hanya file `VERIFIED` yang bisa dihapus | Tetap berlaku untuk **hapus terverifikasi**. Ada jalur terpisah **hapus manual** (§7) dengan gerbang, konfirmasi, dan penanda log sendiri. `DeletionGate` tidak dilonggarkan |
| B10.4 Tampilan hasil | Kartu + daftar per folder di Ringkasan; Belum aman per alasan berisi daftar file | Ringkasan hanya menampilkan kartu. Setiap kategori punya halaman, dan setiap halaman menampilkan **folder dulu, file setelah diketuk** (§5) |
| B8.10 | Thumbnail hanya di layar konfirmasi | Pratinjau di layar detail file (§6), dengan API platform, tanpa library gambar |
| B8.11 | Tanpa Coil/Glide, OkHttp; locale `id`, `en` | Tetap. Penambahan dependensi (SMB, media3) wajib dijustifikasi terhadap batas APK ≤ 5 MB (sekarang 3,56 MB \[BUKTI\], `catatan-pengembangan.md` §2) |
| B11 False-positive | Semua entri `deletion_log` dianggap hapus terverifikasi | Entri hapus manual **tidak dihitung** dalam G2 dan dilewati `bv audit` (§7.3) |

## 2. Keadaan kode saat ini (dasar perencanaan) \[BUKTI\]

Diperiksa di `main` @ `007b4cd`, 19 Des 2026.

- `MainActivity` adalah `ComponentActivity`. **AppCompat tidak ada** di `gradle/libs.versions.toml`.
- `enableEdgeToEdge()` dipanggil tanpa argumen di `onCreate`. Tema app (`themeMode`) dibaca belakangan di Compose. `res/values/themes.xml` hanya punya satu tema berinduk `android:Theme.Material.Light.NoActionBar`, tanpa varian `values-night`.
- Satu `Scaffold` + `TopAppBar` global di `AppRoot`, dengan judul dari peta `TITLES`. Tidak ada layar yang punya top bar sendiri.
- `ResultsScreen` (Ringkasan): kartu 2×2 dan tombol pindai ulang / CSV. **Tidak ada tombol verifikasi di Ringkasan** (dihapus 20 Des 2026): verifikasi dimulai dari "Verify & review" di halaman kategori dan folder. Kartu membuka halaman kategori.
- `UnsafeScreen`: banner, `PrimaryScrollableTabRow` per alasan, tombol CSV, lalu **daftar file**. `ReasonTabs` tidak dirender saat tab kosong (pernah crash `IndexOutOfBounds`, diuji di `ReasonTabsTest`).
- `FolderScreen`: file per folder untuk status `VERIFIED`/`PROBABLE_MATCH` saja, dengan filter `FolderFilter` dan bar bawah yang menempel.
- Teks UI sudah di `res` di 9 modul (`values` Inggris, `values-in` Indonesia).
- `Format` memakai `Locale.getDefault()` untuk angka.
- Room `AppDb` versi 3. `DeletionLogEntity.sha256: ByteArray` dan `manifestId: Long` **non-null**.
- Flavor `personal` memakai path `java.io.File`.

## 3. Bahasa aplikasi (id/en) — FR-29 s.d. FR-31

- **FR-29** Pengaturan punya pilihan bahasa: **Sistem** (default), **Bahasa Indonesia**, **English**. "Sistem" berarti daftar locale app kosong, jadi app mengikuti bahasa perangkat.
- **FR-30** Perubahan berlaku seketika tanpa restart manual. Activity dibuat ulang, dan state layar (tab, scroll, pilihan) tetap.
- **FR-31** Bahasa yang dipilih juga dipakai di teks **di luar Activity**: notifikasi scan/verifikasi dari `ScanWorker` (memakai application context), nama berkas CSV, dan format angka di `Format`.

Desain teknis:

| Topik | Keputusan | Alasan |
| --- | --- | --- |
| API 33+ | `LocaleManager.setApplicationLocales()` + `res/xml/locales_config.xml` + `android:localeConfig` di manifest | Bahasa per-app juga muncul di Setelan sistem Android 13+ \[TERVERIFIKASI ulang saat implementasi\] |
| API 29–32 | Preferensi **sinkron** (SharedPreferences kecil, bukan DataStore yang async) + `attachBaseContext` membungkus `Configuration.setLocale` di `Application` dan `Activity`. **Tanpa `recreate()`** (menampilkan layar kosong sesaat): `MainActivity` menyusun ulang Compose dengan Context berbahasa baru lewat `LocaleHelper.tagState` + `contextFor`. `ScanWorker` membaca pilihan terbaru dari prefs saat membuat notifikasi | AppCompat tidak dipakai. `AppCompatDelegate.setApplicationLocales` butuh AppCompat, dan AppCompat menambah ukuran APK. Locale harus diketahui sebelum frame pertama |
| `Locale.setDefault` | Diset bersamaan dengan pilihan | `Format` membaca `Locale.getDefault()`; tanpa ini, angka tetap berformat bahasa sistem |
| Alternatif | AppCompat 1.7+ (`setApplicationLocales` + `AppLocalesMetadataHolderService` untuk penyimpanan otomatis) | Lebih sedikit kode. Ditolak kecuali ukuran APK terbukti naik < 300 KB (aturan CI B8.11). `BELUM DIVERIFIKASI` |

Kriteria terima: (a) ubah bahasa di Pengaturan → semua layar, notifikasi scan berikutnya, dan format angka ikut berubah; (b) pilih "Sistem" lalu ubah bahasa perangkat → app ikut; (c) di Android 13+ pilihan dari Setelan sistem tercermin di Pengaturan app; (d) uji di Realme X (API 29) dan emulator API 33+.

## 4. Warna ikon bar sistem di mode gelap — FR-32

**Gejala:** saat tema gelap aktif, ikon status bar dan navigasi sistem tetap gelap di atas latar gelap.

**Penyebab yang paling mungkin** \[BUKTI dari kode, perilaku di HP `BELUM DIVERIFIKASI`\]:

1. `enableEdgeToEdge()` tanpa argumen memakai `SystemBarStyle.auto`, yang menentukan warna ikon dari **mode gelap sistem** (`uiMode`), bukan dari pilihan tema di app. Jika app diset "Gelap" sementara sistem terang, ikon tetap gelap.
2. Tema window berinduk `Theme.Material.Light` tanpa `values-night`, sehingga window awal (dan splash) selalu terang. ColorOS/Realme UI di Android 10 bisa membaca atribut window ini.

- **FR-32** Warna ikon status bar dan navigasi sistem selalu kontras dengan tema efektif app (Sistem/Terang/Gelap), termasuk saat tema diubah dari Pengaturan tanpa restart.

Desain: `enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(light, dark) { isDark }, navigationBarStyle = …)` dipanggil ulang dari Compose setiap kali `isDark` berubah (`DisposableEffect(isDark)`). Ditambah tema `values-night` (induk `Theme.Material.NoActionBar`) atau satu tema DayNight agar window awal benar.

Kriteria terima: matriks 4 kombinasi (sistem terang/gelap × app terang/gelap) + "Sistem", di **navigasi gestur dan 3 tombol**, di Realme X (API 29) dan emulator API 35+ (edge-to-edge wajib). Bukti berupa tangkapan layar.

## 5. Halaman hasil per kategori — FR-33 s.d. FR-39

### 5.1 Struktur baru

```mermaid
flowchart TD
  R[Ringkasan: bar storage + 4 kartu + tombol pindai ulang] --> C1[Siap dihapus]
  R --> C2[Sudah terbackup, masih baru]
  R --> C3[Kemungkinan cocok]
  R --> C4[Belum aman: tab per alasan]
  C1 & C2 & C3 & C4 --> F[Daftar folder terakhir + ukuran + jumlah]
  F --> L[Daftar file di folder itu, dengan seleksi]
  L --> D[Detail file + pratinjau]
```

- **FR-33** Ringkasan tidak lagi menampilkan daftar folder. Isinya: chip manifest, banner, bar storage, empat kartu kategori, dan aksi pindai ulang. Stepper "batas file baru" tetap di Ringkasan atau dipindah ke Pengaturan (keputusan terbuka Q4).
- **FR-34** Mengetuk kartu membuka halaman kategorinya (`category/{cat}`). Setiap halaman kategori menampilkan **daftar folder terakhir** (`parentDir`) yang memuat file kategori itu, diurutkan menurun menurut ukuran, dengan jumlah file dan total byte.
- **FR-35** Mengetuk folder membuka daftar file **yang dibatasi oleh kategori dan folder itu** (bukan semua status di folder itu).

### 5.2 Belum aman (permintaan 9)

- **FR-36** Halaman Belum aman tetap memakai tab per alasan (`UnsafeReason`: tidak ada di backup, isi berbeda, berubah setelah hash, tidak terbaca). Isi tiap tab adalah **daftar folder**, dan file baru tampil setelah folder diketuk. Ekspor CSV tetap ada.
- Pengaman yang ada tetap dipertahankan: baris tab tidak dirender bila daftar tab kosong.

### 5.3 Aksi menempel di bawah (permintaan 5)

- **FR-37** Setiap halaman kategori dan daftar file punya bar aksi bawah yang tidak ikut scroll dan menghormati inset `navigationBars`. Isi aksinya:

| Halaman | Aksi utama | Aksi lain |
| --- | --- | --- |
| Siap dihapus | Verifikasi & tinjau (N file) | Pilih semua di folder |
| Masih baru | Verifikasi & tinjau (pilihan eksplisit) | — |
| Kemungkinan cocok | Verifikasi penuh sekarang | — |
| Belum aman | Ekspor CSV | Hapus manual (§7) |
| Daftar file | Sesuai kategori asal | Pilih semua / batal |

### 5.4 Top bar menyusut (permintaan 6)

- **FR-38** Halaman yang punya tab atau daftar panjang memakai `TopAppBar`/`MediumTopAppBar` dengan `TopAppBarDefaults.enterAlwaysScrollBehavior()` (atau `exitUntilCollapsed`) dan `Modifier.nestedScroll`. Saat daftar di-scroll ke bawah, top bar terdorong ke atas, sedangkan **baris tab tetap menempel** di atas daftar. Ini padanan Compose untuk `SliverAppBar` + tab yang di-pin di Flutter.
- Konsekuensi arsitektur: top bar harus dimiliki layar, bukan `Scaffold` global di `AppRoot`. Layar kategori dan daftar file punya `Scaffold` sendiri; root tidak boleh menambah padding inset dua kali.

### 5.5 Kinerja

- **FR-39** Daftar folder per kategori dihitung dengan agregasi SQL (`GROUP BY parentDir`) lewat Paging, bukan di memori. Target B7 berlaku: scroll 5.000 baris ≤ 1% frame > 16,7 ms. Indeks baru (mis. `(status, parentDir)`) ditambahkan hanya bila `EXPLAIN QUERY PLAN` menunjukkan scan penuh.

## 6. Pratinjau dan buka dengan app lain — FR-40 s.d. FR-43

- **FR-40** Detail file punya area pratinjau sesuai jenis:

| Jenis (MIME/ekstensi) | Di dalam app | Cara |
| --- | --- | --- |
| Gambar (jpg, png, webp, heic, gif) | Ya, gambar diperkecil sesuai lebar layar | `ImageDecoder` (API 28+) dengan `setTargetSize`; HEIC sesuai dukungan perangkat |
| Video | Thumbnail + durasi; putar di app lain | `MediaMetadataRetriever.getFrameAtTime` / `ThumbnailUtils.createVideoThumbnail` |
| Audio | Metadata (judul, durasi); putar di app lain | `MediaMetadataRetriever` |
| PDF | Halaman 1 (bisa geser beberapa halaman) | `PdfRenderer` (platform) |
| Teks (txt, csv, json, log, md) | 64 KB pertama | Baca terbatas, encoding UTF-8 |
| Lainnya | Ikon + info | — |

- **FR-41** Tombol **Buka dengan…** mengirim `ACTION_VIEW` ke app lain lewat **`FileProvider`** (`content://`, `FLAG_GRANT_READ_URI_PERMISSION`, read-only) dengan chooser. Flavor `personal` memakai path `File`, dan `file://` ke app lain menyebabkan `FileUriExposedException`. Jika tidak ada app yang bisa membuka (`ActivityNotFoundException`), tampilkan pesan dan tawarkan **Bagikan**.
- **FR-42** Pratinjau dan Buka dengan **tidak pernah** memberi izin tulis, dan tidak mengubah status verifikasi. File yang terbukti berubah setelah dibuka di app lain tertangkap oleh cek size/mtime yang sudah ada sebelum hapus (FR-19).
- **FR-43** Tanpa dependensi baru: tidak memakai Coil/Glide/media3 (B8.11). Pemutar video di dalam app adalah keputusan terbuka (Q5); default-nya diserahkan ke app lain.

Keamanan: `FileProvider` hanya membagikan path di bawah root storage yang dipindai, tidak pernah folder sampah app atau database internal (`paths.xml` dibatasi, URI dibuat per permintaan).

## 7. Hapus manual file/folder Belum aman — FR-44 s.d. FR-48

Permintaan ini **berlawanan dengan prinsip inti** (B10, FR-18): file Belum aman memang tidak terbukti ada di backup. Karena itu fiturnya dibuat sebagai jalur terpisah yang tidak bisa tertukar dengan hapus terverifikasi.

- **FR-44** Aksi **Hapus manual** hanya ada di halaman Belum aman (folder dan file) dan di detail file berstatus Belum aman. Teks tombol dan konfirmasi menyebut terang-terangan: "File ini **tidak ada di backup**."
- **FR-45** "Hapus folder" berarti menghapus **file Belum aman yang terindeks** di folder itu (pada alasan/tab yang aktif), **bukan** menghapus direktori secara rekursif. Subfolder dan file berstatus lain tidak tersentuh.
- **FR-46** Gerbang sendiri, `ManualDeletionGate`, mempertahankan aturan non-verifikasi dari `DeletionGate`: `OUTSIDE_ROOT`, `IN_TRASH`, `EXCLUDED_DIR`, `SYMLINK`, `MISSING`, `NOT_REGULAR`, dan cek size/mtime ulang tepat sebelum aksi. `DeletionGate` sendiri **tidak diubah**.
- **FR-47** Sheet konfirmasi menawarkan **dua pilihan**: **pindah ke sampah app** (bisa dipulihkan, terpilih lebih dulu) dan **hapus permanen**. Hapus permanen hanya jalan setelah konfirmasi tambahan (ketik `HAPUS`). Konfirmasi menampilkan jumlah file, total byte, dan contoh 6 nama file. Keputusan Q3, 19 Des 2026.
- **FR-48** Log: entri `deletion_log` diberi penanda `kind = MANUAL_UNVERIFIED`. `sha256` dan `manifestId` boleh null untuk jenis ini. Riwayat menampilkan label "Hapus manual (tanpa bukti backup)".

### 7.3 Dampak data dan metrik

- **Migrasi Room v3 → v4**: kolom `kind` (default `VERIFIED`), `sha256` dan `manifestId` menjadi nullable. Migrasi harus mempertahankan semua baris lama (uji `MigrationTestHelper`). Rekonsiliasi baris `PENDING` (B8.6) harus menangani jenis baru.
- Ekspor CSV riwayat menambah kolom `kind`. `bv audit` melewati baris `MANUAL_UNVERIFIED`. Metrik G2 (false-positive) hanya menghitung `VERIFIED`.
- Pemulihan dari sampah bekerja sama untuk kedua jenis.

## 8. Backup dari HP ke perangkat tujuan — FR-49 s.d. FR-60

> **⛔ DITAHAN (19 Des 2026): jangan dieksekusi.** Bagian ini adalah desain. Implementasi (P5, P6) menunggu persetujuan tertulis pengguna. Item 1–6 dan 8 dikerjakan lebih dulu sesuai prioritas di `plan-iterasi-2.md` §1.

Fitur terbesar di iterasi ini, dan pergeseran produk: app tidak lagi hanya memverifikasi backup buatan pengguna, tetapi juga **membuat** backup. Prinsip yang tidak berubah: **yang membuktikan backup adalah hash isi yang dibaca dari tujuan**, bukan niat menyalin.

### 8.1 Tujuan backup (transport)

Fakta teknis yang membatasi pilihan:

- **USB kabel HP → laptop:** HP berperan sebagai perangkat MTP. Laptop bisa menarik file, tetapi app di HP **tidak bisa mendorong** file ke disk laptop lewat kabel ini \[TERVERIFIKASI ulang saat implementasi\]. Opsi "USB ke laptop" hanya realistis lewat tool laptop (laptop yang menarik) atau USB tethering (lalu jadi jalur jaringan).
- **OTG (flashdisk/HDD ke HP):** volume removable. Akses tulis lewat **SAF tree** (`ACTION_OPEN_DOCUMENT_TREE`) di semua flavor. `MANAGE_EXTERNAL_STORAGE` (API 30+) membuka root OTG, tetapi di API 29 akses legacy ke volume removable `BELUM DIVERIFIKASI` — uji di Realme X.
- **Jaringan yang sama:** butuh izin `INTERNET` dan sebuah server di tujuan.

| Opsi | Cara | Kelebihan | Kekurangan | Usulan |
| --- | --- | --- | --- | --- |
| **A. Folder via SAF** | Pengguna memilih folder tujuan lewat picker sistem: flashdisk OTG, atau DocumentsProvider lain yang terpasang (mis. app klien SMB/NAS) | Satu jalur kode untuk OTG dan provider; tanpa izin/dependensi baru | Kecepatan bergantung provider; tidak ada SMB bawaan | **Dikerjakan (P5)** |
| **B. Agen laptop `bv serve --receive`** | Tool laptop (Python sekarang, Rust nanti) menerima file lewat HTTP di LAN, pairing via QR berisi token + fingerprint; agen menghitung SHA-256 **di disk tujuan** setelah tulis dan mengembalikan hasilnya | Bukti hash dihitung oleh mesin tujuan dari disk (paling kuat); cocok dengan rencana V1 (QR + WiFi lokal, B15) | Pengguna menjalankan tool di laptop; `INTERNET` + cleartext LAN atau TLS self-signed | **Dikerjakan (P6), bersamaan dengan A** |
| C. Klien SMB/WebDAV di app | App menulis langsung ke share Windows/NAS | Tanpa tool laptop | Library SMB menambah ratusan KB (`BELUM DIVERIFIKASI`), kredensial disimpan di HP, banyak varian server | Ditunda; diputuskan setelah B1/B2 |

### 8.2 Kebutuhan fungsional

- **FR-49** Pengguna membuat **profil backup**: tujuan (SAF tree atau agen LAN yang dipasangkan), sumber (folder/kategori yang dipilih, default file Belum aman alasan "tidak ada di backup"), template struktur folder, dan mode (salin/pindah).
- **FR-50** **Template struktur folder.** Template bawaan:

| Template | Pola | Contoh hasil |
| --- | --- | --- |
| Sama seperti di HP | `{path}` | `DCIM/Camera/IMG_1.jpg` |
| Per tahun/bulan | `{yyyy}/{MM}/{name}` | `2026/12/IMG_1.jpg` |
| Per jenis lalu tahun | `{type}/{yyyy}/{name}` | `Foto/2026/IMG_1.jpg` |
| Per folder sumber lalu tahun | `{folder}/{yyyy}/{name}` | `Camera/2026/IMG_1.jpg` |

  Template custom memakai token: `{path}` (path relatif dari root, tanpa nama), `{folder}` (folder terakhir), `{name}`, `{base}`, `{ext}`, `{yyyy}`, `{MM}`, `{dd}`, `{type}` (Foto/Video/Audio/Dokumen/Lainnya dari MIME), `{device}` (nama perangkat). Tanggal diambil dari `lastModified`. Tanggal EXIF ditunda (Q6). Editor menampilkan pratinjau 3 contoh file sebelum disimpan.
- **FR-51** **Sanitasi nama** untuk FAT32/exFAT: buang `\ : * ? " < > |`, karakter kontrol, dan spasi/titik di ujung, batasi panjang segmen 255 byte, normalisasi NFC. Di FAT32, file > 4 GiB ditolak sebelum disalin dengan pesan yang jelas.
- **FR-52** **Kebijakan tabrakan:** jika path tujuan sudah ada, (a) isi sama (ukuran + SHA-256 sama) → lewati, catat "sudah ada"; (b) isi beda → simpan dengan sufiks ` (1)`, ` (2)`, …. File di tujuan **tidak pernah ditimpa**.
- **FR-53** **Salin terverifikasi**, per file:
  1. Hitung SHA-256 sumber sambil menyalin (satu kali baca).
  2. Tulis ke nama sementara `.<nama>.bvpart`, `flush` + `FileDescriptor.sync()`, tutup, lalu rename ke nama akhir (bila provider mendukung rename; jika tidak, tulis langsung dan tandai).
  3. **Baca ulang file di tujuan** dan hitung SHA-256 + BVP1. Cocok dengan sumber → berhasil; tidak cocok → hapus salinan tujuan, tandai gagal.
  4. Untuk agen LAN (B2), langkah 3 dilakukan agen di disk laptop.
- **FR-54** **Mode pindah** = salin terverifikasi (FR-53) → sumber masuk ke jalur hapus **terverifikasi** yang sudah ada (`DeletionGate`, default sampah app, `deletion_log` dengan `manifestId` manifest hasil backup). Sumber **tidak pernah** dihapus sebelum hash baca-ulang tujuan cocok dan manifest selesai ditulis. Konfirmasi pindah menyebut jumlah dan byte yang akan dipindah.
- **FR-55** **Manifest otomatis:** setelah sesi backup, app menulis `.bvm` ke root tujuan dengan skema B8.9 dan nama sesuai `penamaan-manifest.md` (`<label>_<UTC>.bvm`, label dari nama profil). Entri berasal dari hasil baca-ulang tujuan (FR-53 langkah 3). Manifest ini harus lolos `ManifestValidator` yang sama, lalu langsung diimpor ke app sebagai manifest aktif. `tool_version` = `app-<versi>`.
- **FR-56** **Manifest kumulatif:** backup berikutnya ke tujuan yang sama membuat manifest baru (tidak menimpa). Entri file yang sudah ada di tujuan dan dilewati (FR-52a) ikut dicatat bila hash-nya dibaca dari tujuan di sesi itu. Penggabungan multi-manifest mengikuti FR-09.
- **FR-57** Backup berjalan di WorkManager + FGS `dataSync` dengan **checkpoint per file** (tabel `backup_item`: `PENDING/COPIED/VERIFIED/FAILED/SKIPPED`). Proses mati → lanjut dari item `PENDING`; file `.bvpart` sisa dibersihkan. Batas FGS `dataSync` 6 jam/24 jam (API 35+) \[TERVERIFIKASI di PRD dasar\]: jika tercapai, sesi dijeda dengan notifikasi.
- **FR-58** Sebelum mulai: cek ruang kosong tujuan (bila provider memberi `COLUMN_AVAILABLE_BYTES`) dan sumber cukup untuk file `.bvpart` terbesar. Cabut OTG di tengah jalan → item aktif `FAILED`, sesi dijeda, tidak ada sumber yang dihapus.
- **FR-59** Laporan sesi: jumlah tersalin, dilewati (sudah ada), gagal (dengan alasan), byte, durasi, kecepatan, nama manifest. Bisa diekspor CSV.
- **FR-60** Setelah backup selesai, scan ulang tidak wajib: file yang tersalin langsung ditandai `VERIFIED` terhadap manifest baru **hanya** jika size/mtime sumber belum berubah sejak hash dihitung. Hapus tetap melewati Tahap 3 di sesi hapus (B10.2).

### 8.4 Satu inti, dua tujuan

Tujuan A (SAF/OTG) dan B (agen LAN) dikerjakan bersamaan (Q2). Agar keduanya tidak menjadi dua implementasi terpisah, semua logika berada di satu inti, dan perbedaannya hanya di antarmuka `BackupTarget`:

| Bagian | Bersama (inti) | Khusus tujuan |
| --- | --- | --- |
| Profil, sumber, template, sanitasi, tabrakan | Ya (FR-49 s.d. FR-52) | — |
| Checkpoint `backup_item`, worker, FGS, laporan | Ya (FR-57 s.d. FR-59) | — |
| Tulis file | — | A: SAF `openOutputStream` + `.bvpart` + rename. B: `PUT` streaming ke agen |
| Hash baca-ulang di tujuan | Kontrak sama: tujuan mengembalikan `(size, sha256, partial)` | A: HP membaca ulang lewat SAF. B: agen menghitung dari disk laptop |
| Cek sudah ada | Kontrak sama | A: query SAF + hash. B: `GET /exists` |
| Manifest | `PhoneManifestWriter` (A) atau manifest dari agen (B); keduanya wajib lolos `ManifestValidator` lalu diimpor | `source_kind` = `phone_readback` / `agent_disk` |
| Mode pindah | Ya, selalu lewat jalur hapus terverifikasi (FR-54) | — |

### 8.3 Risiko khusus backup

| Risiko | Dampak | Mitigasi |
| --- | --- | --- |
| Baca-ulang dari tujuan dilayani dari page cache HP, bukan dari media | Hash cocok padahal media rusak | `sync()` sebelum tutup; untuk OTG, baca ulang lewat file descriptor baru. Tidak ada cara membuang cache tanpa root. Dicatat sebagai batasan; agen LAN (B2) tidak terkena karena hash dihitung di laptop. `BELUM DIVERIFIKASI` seberapa sering ini terjadi |
| Mode pindah menghapus sumber padahal salinan buruk | Kritis | FR-53 + FR-54: hapus hanya lewat gerbang terverifikasi setelah hash baca-ulang cocok; default sampah app |
| Provider SAF lambat (OTG USB 2.0, provider SMB) | Waktu lama, FGS timeout | Checkpoint per file, estimasi waktu sebelum mulai, jeda/lanjut |
| FAT32 dan nama tidak valid | Gagal tulis | FR-51 |
| Tulisan tidak atomik di provider tanpa rename | File setengah jadi terlihat valid | Baca-ulang wajib; file gagal dihapus dari tujuan; manifest hanya memuat file terverifikasi |
| Manifest dari HP dianggap setara manifest laptop | Kepercayaan berlebih | Meta `source_kind = phone_readback` (kolom tambahan, tidak menaikkan `min_reader_version`); UI menampilkan asal manifest |

## 9. Kebutuhan non-fungsional (tambahan)

| Aspek | Target |
| --- | --- |
| Ukuran APK | Tetap ≤ 5 MB. Setiap dependensi baru dilaporkan selisihnya (`apkanalyzer`) |
| Kinerja daftar kategori | Sama dengan B7 (scroll ≤ 1% frame jank) |
| Backup OTG | Throughput dicatat, bukan target. Baca-ulang menambah ± 1× waktu baca \[ASUMSI\] |
| Aksesibilitas | Font 200% tanpa teks terpotong di bar aksi bawah dan top bar menyusut; TalkBack membaca status dan aksi |
| Bahasa | Semua teks baru ada di `values` dan `values-in` |

## 10. Pertanyaan terbuka

| # | Pertanyaan | Usulan default |
| --- | --- | --- |
| Q1 | Permintaan 3 berakhir dengan "… punya halaman sendiri **dan**" — kalimatnya terpotong. Ada kebutuhan lanjutan? | **Terjawab 19 Des:** "dan" menyambung ke poin 4–6 (pratinjau, aksi menempel, top bar menyusut). Tidak ada kebutuhan tambahan |
| Q2 | Tujuan backup mana yang dikerjakan pertama: OTG/SAF (A), agen LAN (B), atau klien SMB (C)? | **Terjawab 19 Des:** A dan B dua-duanya, sekaligus dalam iterasi ini, di atas satu inti backup bersama (§8.4). C ditunda |
| Q3 | Hapus manual: default ke sampah app (bisa dipulihkan) atau langsung permanen? | **Terjawab 19 Des:** dua-duanya tersedia; hapus permanen wajib konfirmasi dulu (FR-47) |
| Q4 | Stepper "batas file baru" tetap di Ringkasan atau pindah ke Pengaturan? | Pindah ke Pengaturan (sudah ada di sana) |
| Q5 | Perlu pemutar video di dalam app (media3, menambah ukuran APK)? | Tidak; buka di app lain |
| Q6 | Template tanggal memakai tanggal EXIF (waktu foto diambil) atau `lastModified`? | `lastModified` dulu; EXIF fase berikutnya |
| Q7 | Mode pindah: sumber masuk sampah app (ruang belum bebas sampai dikosongkan) atau langsung permanen? | Sampah app, mengikuti B10.5 |
| Q8 | Flavor `play`: backup ikut dirilis, atau `personal` dulu? | `personal` dulu |
