# Plan pengembangan Iterasi 2

19 Des 2026 · branch `fitur-lanjutan` · acuan kebutuhan: `docs/prd-iterasi-2.md`

## 0. Aturan kerja

- Satu fase = satu atau beberapa commit Conventional Commits berbahasa Indonesia, mengikuti gaya `git log`. Tanpa atribusi AI.
- Setiap fase ditutup dengan `./gradlew check`, tes instrumentasi yang terdampak, dan laporan singkat `docs/laporan-I2-P<n>.md` (format sama dengan `laporan-F*.md`).
- Tes instrumentasi dijalankan dengan `adb install -r` + `adb shell am instrument`, bukan Gradle `connected*AndroidTest`, karena Gradle mencopot app dan data uji (`catatan-pengembangan.md` §3).
- Fase yang menyentuh penghapusan (P4; P5 bila dibuka) wajib menyertakan uji yang membuktikan aturan lama **tidak** melonggar (`DeletionGateTest` tetap lulus tanpa diubah).
- Setiap dependensi baru: catat di `docs/VERSIONS.md` dan laporkan selisih ukuran APK.

## 1. Urutan fase menurut prioritas

Urutan dari paling aman ke paling berisiko. Kriteria "aman": tidak menyentuh file pengguna, penghapusan, atau skema database, dan mudah dibatalkan dengan `git revert`.

| Prioritas | Fase | Jenis | Isi | Permintaan | Bergantung pada | Risiko ke data | Ukuran \[ASUMSI\] | Status |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **P0** | Perbaikan | Warna ikon bar sistem mengikuti tema app | 2 | — | Tidak ada | S | Siap |
| 2 | **P1** | Fitur aman | Bahasa id/en/Sistem | 1 | — | Tidak ada (preferensi saja) | M | Siap |
| 3 | **P2** | Fitur aman | Halaman kategori, folder → file, aksi menempel, top bar menyusut | 3, 5, 6, 9 | P0 (inset) | Rendah: hanya tampilan dan query baca; alur hapus tidak diubah | L | Siap |
| 4 | **P3** | Fitur aman | Pratinjau dan Buka dengan | 4 | P2 (layar detail) | Rendah: baca saja, `FileProvider` read-only | M | Siap |
| 5 | **P4** | Fitur berisiko | Hapus manual Belum aman + migrasi Room v4 | 8 | P2 | **Tinggi**: menghapus file tanpa bukti backup, migrasi skema | M | Siap setelah P0–P3 lulus; wajib uji migrasi dan `DeletionGateTest` tanpa diubah |
| 6 | **P5** | Backup | Inti backup + tujuan A (SAF/OTG): template, salin/pindah, checkpoint, manifest | 7 | P4 (migrasi DB berurutan) | **Kritis**: menulis ke tujuan dan (mode pindah) menghapus sumber | XL | **⛔ JANGAN DIEKSEKUSI DULU** |
| 7 | **P6** | Backup | Tujuan B: agen laptop `bv serve --receive` lewat jaringan yang sama | 7 | Antarmuka `BackupTarget` dari P5 | **Kritis**: izin `INTERNET`, server di laptop | L | **⛔ JANGAN DIEKSEKUSI DULU** |

### 1.1 Aturan penahanan fitur backup (P5, P6)

- **Jangan** menulis kode, membuat modul `:feature:backup`, menambah izin `INTERNET`, atau membuat migrasi `backup_session`/`backup_item` untuk P5/P6 sampai pengguna memberi lampu hijau tertulis.
- Spike OTG (Realme X) juga **belum** dijalankan, karena menyentuh storage dan perangkat nyata.
- PRD §8 dan rencana P5/P6 di bawah tetap dipertahankan sebagai desain, tidak dibuang.
- Konsekuensi: migrasi Room dari P4 berhenti di **v4**. Migrasi v5 (tabel backup) tidak dibuat.
- Pertanyaan Q6–Q8 tidak perlu dijawab sebelum fitur backup dibuka.

### 1.2 Alasan urutan

- **P0** adalah bug tampilan yang terisolasi, jadi selesai paling cepat dengan risiko terendah.
- **P1** menyentuh startup (locale) tetapi tidak menyentuh data.
- **P2** adalah restrukturisasi UI terbesar. Karena `DeleteScreen` dan `SelectionHolder` tidak diubah, jalur hapus terverifikasi tetap seperti sekarang. P3 dan P4 bergantung pada layar baru dari P2.
- **P3** hanya membaca file, tetapi baru bermakna setelah layar detail dari P2 stabil.
- **P4** ditaruh paling akhir di antara fitur yang boleh dieksekusi karena satu-satunya yang menambah kemampuan menghapus file tak terbukti dan mengubah skema DB. Dikerjakan setelah UI stabil agar bisa diuji di layar final.
- **P5/P6** ditahan (lihat §1.1).

## 2. P0 — Ikon bar sistem di mode gelap

**Tugas**
1. Reproduksi di Realme X: 4 kombinasi sistem × app, navigasi gestur dan 3 tombol. Tangkapan layar "sebelum".
2. `MainActivity`: pindahkan penentuan gaya bar ke Compose. `DisposableEffect(dark) { enableEdgeToEdge(SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }, SystemBarStyle.auto(lightScrim, darkScrim) { dark }); onDispose {} }`.
3. Tambah `res/values-night/themes.xml` (induk `android:Theme.Material.NoActionBar`) agar window awal mengikuti mode gelap sistem.
4. Periksa layar Onboarding dan Blokir legacy (di luar `NavHost`) juga mengikuti.

**Uji**: instrumentasi `SystemBarsTest`, yang mengubah `themeMode` lalu memeriksa `WindowInsetsControllerCompat.isAppearanceLightStatusBars` / `isAppearanceLightNavigationBars`. Ditambah matriks tangkapan layar manual.

**Selesai bila**: ikon selalu kontras di semua kombinasi, termasuk setelah tema diubah tanpa restart.

## 3. P1 — Bahasa aplikasi

**Tugas**
1. `core/data`: `LocalePrefs` berbasis SharedPreferences (sinkron), dengan nilai `""` (Sistem), `"in"`, `"en"`.
2. `app`: `LocaleHelper.wrap(context)` dipakai di `BackupVerifierApp.attachBaseContext` dan `MainActivity.attachBaseContext` untuk API 29–32. Di API 33+ pakai `LocaleManager.setApplicationLocales`, lalu baca balik saat startup agar pilihan dari Setelan sistem tercermin di Pengaturan.
3. `res/xml/locales_config.xml` (`en`, `in`) + `android:localeConfig` di `AndroidManifest.xml`.
4. `Locale.setDefault(...)` saat pilihan diterapkan (untuk `Format`).
5. Notifikasi worker: `ScanWorker` membuat Context berbahasa dari prefs `bv_locale` setiap membuat notifikasi (Context Application hanya dibungkus sekali saat proses mulai).
6. Pengaturan: bagian "Bahasa" dengan 3 radio. Saat dipilih: simpan → terapkan. API < 33 **tanpa `recreate()`** (kedip layar kosong): `LocaleHelper.tagState` memicu `MainActivity` menyusun ulang dengan `contextFor`; API 33+ memakai `LocaleManager`.
7. Teks baru di `values` + `values-in`.

**Uji**
- Unit: `LocaleHelper` memetakan `""`/`in`/`en` ke `LocaleList` yang benar.
- Instrumentasi: pilih English → judul Ringkasan dalam bahasa Inggris; pilih Indonesia → bahasa Indonesia; `Format.bytes` memakai koma desimal untuk `in`.
- Jalankan ulang tes instrumentasi lama yang mencari teks. Status mereka setelah PR #2 masih `BELUM DIVERIFIKASI` (`catatan-pengembangan.md` §4), dan tes perlu mengunci locale agar tidak bergantung pada bahasa HP.

**Keputusan di fase ini**: ukur selisih APK bila memakai AppCompat. Jika < 300 KB dan kodenya jauh lebih sederhana, catat sebagai alternatif di laporan, tetapi default tetap tanpa AppCompat.

## 4. P2 — Halaman kategori

### 4.1 Data (`core/data`, `core/model`)

1. `ResultsDao`: query agregat folder per kategori, `folderTotals(statuses, minMtime, maxMtime): PagingSource<FolderTotalRow>` dengan `GROUP BY parentDir ORDER BY bytes DESC`. Filter dari `ResultRules.filterFor(cat, cutoff)`, dan untuk Belum aman ditambah filter alasan (`status = :reasonStatus`).
2. `ResultsDao`: daftar file per (kategori, folder), `PagingSource` yang dibatasi status + rentang mtime.
3. `EXPLAIN QUERY PLAN` di DB nyata (50 rb baris). Tambah indeks `(status, parentDir)` hanya bila perlu. Indeks berarti migrasi Room, jadi gabungkan dengan migrasi P4 bila memungkinkan.

### 4.2 Navigasi dan kerangka layar (`app`)

1. Rute baru: `category/{cat}`, `category/{cat}/folder?dir={dir}&reason={reason}`. Rute `unsafe` diganti `category/UNSAFE`. `folder?dir=` lama dihapus atau dialihkan.
2. Pindahkan `TopAppBar` dari `Scaffold` root ke tiap layar. Root hanya memegang `NavigationBar` untuk tab top-level. Buat komponen `BvScreenScaffold(title, onBack, scrollBehavior, tabs?, bottomBar?)` di `core/designsystem` agar semua layar konsisten.
3. Hindari padding inset ganda: `contentWindowInsets` root = `WindowInsets(0)` untuk rute non-top-level.

### 4.3 Layar (`feature/results`)

1. `ResultsScreen`: hapus daftar folder, `listState` scroll-ke-folder, dan stepper (bila Q4 = pindah ke Pengaturan). Kartu → `onCategory(cat)`.
2. `CategoryScreen` + `CategoryViewModel`: daftar folder Paging. Untuk UNSAFE, tab alasan memakai `ReasonTabs` yang sudah ada, dengan pengaman tab kosong dipertahankan. Top bar `enterAlwaysScrollBehavior` + `nestedScroll`; tab di-pin di bawah top bar.
3. `CategoryFolderScreen`: generalisasi `FolderScreen` (seleksi, filter jenis foto/video), dibatasi kategori. Bar aksi bawah sesuai tabel PRD §5.3.
4. `UnsafeScreen` lama dihapus setelah `CategoryScreen(UNSAFE)` setara: banner, tab, ekspor CSV di bar bawah.
5. Perbarui jalur `SelectionHolder` → `DeleteScreen` agar seleksi dari halaman kategori tetap masuk ke verifikasi penuh yang sama.

### 4.4 Uji

- Unit: pemetaan kategori → filter (perluas `ResultRulesTest`), urutan folder menurut byte.
- Instrumentasi: `ReasonTabsTest` tetap lulus. Tambah `CategoryNavigationTest` (kartu → folder → file → detail → back) dan uji bahwa bar aksi tetap terlihat setelah scroll ke bawah.
- Macrobenchmark `scrollUnsafeList` diarahkan ke layar baru (daftar folder lalu daftar file). Target B7.
- Manual: font 200%, TalkBack, mode gelap.

**Selesai bila**: Ringkasan tanpa daftar; 4 kategori membuka halaman sendiri; Belum aman menampilkan folder dulu; aksi menempel; top bar menyusut dengan tab tetap terlihat.

## 5. P3 — Pratinjau dan Buka dengan

1. `AndroidManifest.xml` (flavor `personal`): `FileProvider` dengan authority `${applicationId}.files`, `res/xml/file_paths.xml` hanya `external-path` root. Folder `.BackupVerifier-Sampah` ditolak di kode sebelum membuat URI.
2. `core/storage`: `PreviewLoader`, berisi `image(path, targetPx)` (`ImageDecoder` + `setTargetSize`, `ALLOCATOR_SOFTWARE`), `videoFrame`, `audioMeta`, `pdfPage(path, index, widthPx)` (`PdfRenderer`), `textHead(path, 64 KB)`. Semua di `Dispatchers.IO`, dibatalkan saat layar keluar. Bitmap tidak disimpan di ViewModel lebih dari satu.
3. `FileDetailScreen`: area pratinjau + tombol **Buka dengan…** (`Intent.createChooser(ACTION_VIEW)`) dan **Bagikan**. Tangani `ActivityNotFoundException`.
4. Batas memori: gambar maksimal lebar layar × 2. Hormati PSS ≤ 150 MB (B7).

**Uji**: unit untuk pemilihan jenis pratinjau dari MIME/ekstensi; instrumentasi dengan fixture jpg/mp4/pdf/txt di `androidTest/assets`; `FileProvider` menolak path di luar root. Manual: buka dengan Galeri/Foto/pembaca PDF di Realme X.

## 6. P4 — Hapus manual Belum aman

1. **Migrasi Room v3 → v4**: `deletion_log.kind TEXT NOT NULL DEFAULT 'VERIFIED'`, `sha256` dan `manifestId` nullable (SQLite: buat tabel baru, salin, ganti nama). Ekspor skema `4.json`. Tambah `MigrationTest` v3→v4 yang mempertahankan isi baris. Gabungkan indeks dari P2 bila ada.
2. `core/data/delete`: `ManualDeletionGate`, yang menjalankan pemeriksaan non-verifikasi dari `DeletionGate`. Pemeriksaan bersama diekstrak ke fungsi bersama **tanpa mengubah perilaku** `DeletionGate` (dibuktikan `DeletionGateTest` lulus tanpa diubah).
3. `DeleteExecutor`: parameter `kind`. Untuk `MANUAL_UNVERIFIED` lewati syarat `VerificationEntity`, tetapi tetap tulis log `PENDING` sebelum aksi dan cek size/mtime ulang.
4. `Reconciler` menangani baris `MANUAL_UNVERIFIED`. `TrashRepository` memulihkan kedua jenis.
5. UI: aksi Hapus manual di `CategoryScreen(UNSAFE)` (per folder) dan di daftar file (pilihan). Sheet konfirmasi berisi peringatan "tidak ada di backup", jumlah, byte, 6 contoh nama, dan dua pilihan: pindah ke sampah app (terpilih lebih dulu) atau hapus permanen, yang baru jalan setelah konfirmasi ketik `HAPUS` (Q3).
6. Riwayat: label jenis; `HistoryCsvExporter` menambah kolom `kind`. `tools/` (`bv audit`/skrip verifikasi) melewati `MANUAL_UNVERIFIED`.

**Uji**: unit `ManualDeletionGateTest` (setiap blok), uji "hapus folder hanya menghapus file Belum aman terindeks, bukan subfolder/file lain", migrasi, rekonsiliasi `PENDING` setelah `am kill`. Instrumentasi alur sampah → pulihkan untuk file manual.

## 7. P5 — Backup ke tujuan SAF/OTG  ⛔ DITAHAN, JANGAN DIEKSEKUSI

> Desain saja. Tidak ada kode, modul, izin, migrasi, atau spike perangkat sampai ada persetujuan tertulis (lihat §1.1).

Q2 terjawab: tujuan SAF/OTG dan agen LAN dikerjakan sekaligus (PRD §8.4). Q6, Q7, dan Q8 masih memakai usulan default PRD sampai dijawab.

**Spike dulu (maks. 1 hari, hasil dicatat):**
- Di Realme X: OTG terbaca? Volume muncul di picker SAF? Kecepatan tulis + baca ulang 1 GB? Format FAT32/exFAT?
- Apakah `DocumentsContract.renameDocument` didukung provider OTG (untuk `.bvpart` → nama akhir)?
- `COLUMN_AVAILABLE_BYTES` tersedia di root OTG?

**Tugas**
0. Tetapkan antarmuka `BackupTarget` (`exists`, `write`, `readBackHash`, `publishManifest`) dan kontrak hasil `(size, sha256, partial)` lebih dulu, karena P6 bergantung padanya.
1. Modul baru `:feature:backup` + `core/work/backup`.
2. Model: `BackupProfile` (DataStore/Room), `FolderTemplate` (parser token + sanitasi FR-51, murni JVM agar mudah diuji), tabel Room `backup_session` + `backup_item` (masuk migrasi v4→v5).
3. `BackupWorker` (CoroutineWorker + FGS `dataSync`): salin streaming dengan `DigestInputStream`, `sync()`, rename, baca ulang SHA-256 + BVP1 dari tujuan, tulis status per item. Paralelisme 1 (I/O sekuensial ke USB), dengan `ThrottleController` yang sudah ada.
4. `PhoneManifestWriter`: tulis `.bvm` sesuai B8.9 + `penamaan-manifest.md` ke cache internal, validasi dengan `ManifestValidator`, salin ke root tujuan, lalu impor lewat `ManifestRepository` yang sudah ada.
5. Mode pindah: setelah manifest terimpor, buat sesi hapus terverifikasi untuk item `VERIFIED` lewat `SelectionHolder` → alur Tahap 3 + `DeletionGate` yang ada. Tidak ada jalur hapus baru.
6. UI: daftar profil, editor profil (pilih tujuan, sumber, template dengan pratinjau 3 contoh, mode), layar progres, laporan sesi. Pintu masuk dari Ringkasan dan dari halaman Belum aman ("Backup file ini").
7. Tool laptop: `bv_ref.py --check` diperluas agar bisa memeriksa ulang manifest buatan HP terhadap disk OTG (pemeriksa independen).

**Uji**
- Unit: `FolderTemplateTest` (setiap token, sanitasi, NFC, panjang, tabrakan, file > 4 GiB di FAT32), penulis manifest menghasilkan file yang lolos `ManifestValidator`, dan vektor emas BVP1 sama dengan `tools/bv_ref.py`.
- Properti: salinan yang diubah 1 byte di tujuan sebelum baca ulang → item `FAILED`, sumber tidak tersentuh.
- Instrumentasi: tujuan berupa folder SAF di emulator, alur salin dan pindah end-to-end, `am kill` di tengah → lanjut dari checkpoint, `.bvpart` dibersihkan.
- Perangkat: Realme X + flashdisk OTG, backup ± 2 GB (ruang HP terbatas, `catatan-pengembangan.md` §6), lalu cocokkan manifest di laptop dengan `bv_ref.py`.

**Selesai bila**: backup salin dan pindah ke OTG berhasil; manifest di tujuan lolos validasi di HP dan di laptop; tidak ada sumber terhapus tanpa hash baca-ulang yang cocok.

## 8. P6 — Agen laptop di jaringan yang sama  ⛔ DITAHAN, JANGAN DIEKSEKUSI

> Desain saja, sama seperti P5.

1. `tools/bv_serve.py` (stdlib: `http.server` + `ssl`): `bv serve --receive ROOT`, yang menampilkan QR berisi `host:port`, token sekali pakai, dan fingerprint sertifikat self-signed.
2. Protokol: `PUT /files/<relpath>` streaming; agen menulis `.bvpart`, `fsync`, rename, menghitung SHA-256 + BVP1 dari disk, lalu mengembalikan JSON. `GET /exists?size=&sha=` untuk melewati file yang sudah ada. Di akhir, agen membuat manifest (logika `bv_ref.py`) dan mengirimkannya ke HP.
3. App: izin `INTERNET` dan klien `HttpsURLConnection` dengan pinning fingerprint. Pairing default lewat **kode pairing yang diketik** (tanpa library). Pemindai QR (ML Kit/ZXing) menambah ukuran APK, jadi baru dipakai bila spike menunjukkan selisihnya masih di bawah batas.
4. Keamanan: token kedaluwarsa 10 menit, hanya IP LAN, path dinormalisasi dan ditolak bila keluar dari ROOT.

**Uji**: tes Python untuk traversal path, token salah, dan file berubah; instrumentasi app ke agen di laptop dev (WiFi yang sama); manifest dari agen lolos `ManifestValidator`.

## 9. Risiko rencana

| Risiko | Fase | Mitigasi |
| --- | --- | --- |
| Memindah `TopAppBar` ke tiap layar merusak judul, back, atau inset di layar lain | P2 | Komponen `BvScreenScaffold` tunggal; migrasi layar satu per satu; cek tangkapan layar semua rute |
| Tes instrumentasi lama gagal karena teks/locale | P1 | Kunci locale di tes; jalankan seluruh suite di akhir P1 |
| Migrasi Room di HP nyata gagal | P4, P5 | `MigrationTest` + uji upgrade build lama → baru di Realme X tanpa uninstall |
| Ruang HP uji tinggal ± 5 GB | P5 | Dataset backup ≤ 2 GB; bersihkan setelah uji |
| OTG di Realme X/ColorOS tidak bisa ditulis | P5 | Spike di awal; bila gagal, tujuan LAN (P6) tetap memberi jalur backup sementara OTG diselidiki |
| Ukuran APK melewati 5 MB | P3, P6 | Tanpa library gambar/QR/SMB; ukur tiap fase |

## 10. Langkah berikutnya

1. Q1–Q3 sudah terjawab (19 Des 2026). Q4–Q8 memakai usulan default PRD kecuali diubah pengguna.
2. Mulai P0, lalu P1 → P2 → P3 → P4 sesuai prioritas. P5 dan P6 menunggu persetujuan.
