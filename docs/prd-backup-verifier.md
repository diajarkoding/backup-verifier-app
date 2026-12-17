# PRD Backup Verifier (Android)

Dec 16, 2026 · @Iskan

## 0. Status verifikasi dan cara membaca dokumen ini

Rekomendasi inti: **manifest SQLite dibuat di laptop dari folder tujuan backup, lalu dicocokkan di HP dengan SHA-256 bertahap.** Ada dua build:

- **`personal` (MVP, sideload):** memindai seluruh storage bawaan.
- **`play` (rilis publik):** memindai per folder via SAF, tanpa izin storage sensitif.

Klaim izin, kebijakan, dan spesifikasi diverifikasi ulang dari sumber resmi pada **16 Des 2026**.

- Label yang dipakai:
  - **\[TERVERIFIKASI\]** — dicek di sumber resmi/terbuka, tanggal akses 16 Des 2026.
  - **\[BUKTI\]** — diukur di sesi ini, atau logika yang bisa dicek ulang.
  - **\[ASUMSI\]** — estimasi dengan dasar hitungan; wajib diukur di Realme X.
  - `BELUM DIVERIFIKASI` — belum ada sumber yang memastikan.
- Pengukuran format manifest dan hash dilakukan di workspace cloud (Intel Xeon 2,3 GHz, SHA-NI, AVX-512), **bukan** Snapdragon 710. Yang dipakai hanya rasio antarformat.

### 0.1 Hasil verifikasi (akses 16 Des 2026)

| Klaim | Hasil | Status | Sumber |
| --- | --- | --- | --- |
| Target SDK Play | App baru dan update wajib target **API 36** sejak 31 Agu 2026; perpanjangan bisa diminta sampai 1 Nov 2026 | \[TERVERIFIKASI\] | [Target API level requirements](https://developer.android.com/google/play/requirements/target-sdk), [Play Console Help](https://support.google.com/googleplay/android-developer/answer/11926878) |
| `requestLegacyExternalStorage` | Diabaikan sistem setelah app target Android 11; dokumentasi tetap menyarankan `true` untuk perangkat Android 10 | \[TERVERIFIKASI\] | [Storage updates in Android 11](https://developer.android.com/about/versions/11/privacy/storage) |
| Batasan `ACTION_OPEN_DOCUMENT_TREE` | Tidak bisa memilih: root storage internal, root SD card yang dianggap reliable, folder `Download`. File di `Android/data/` dan `Android/obb/` tidak bisa dipilih. Berlaku hanya jika app target Android 11+ | \[TERVERIFIKASI\] | Sama |
| Batasan SAF di perangkat Android 10 | Batasan di atas adalah perubahan Android 11, jadi tidak ada di Realme X (Android 10) | Inferensi dari sumber di atas; uji di perangkat | — |
| `createTrashRequest` / `createDeleteRequest` | Android 11+; sistem menampilkan dialog persetujuan; item trash dihapus permanen setelah “periode yang ditentukan sistem”. **Koreksi:** angka 30 hari tidak disebut dokumentasi | \[TERVERIFIKASI\] | [Access media files](https://developer.android.com/training/data-storage/shared/media) (diperbarui 9 Des 2026) |
| `RecoverableSecurityException` | Persetujuan per item, setiap kali mengubah media yang bukan buatan app | \[TERVERIFIKASI\] | Sama |
| Trash dari URI SAF via `getMediaUri()` | Laporan CommonsWare: URI hasil konversi tidak bekerja untuk request batch | Tidak dipakai | [CommonsWare: Batched Access](https://commonsware.com/R/pages/chap-mediastore-003) |
| All Files Access di Play | Diizinkan: file manager, backup & restore, antivirus, document management, pencarian di perangkat, enkripsi, migrasi perangkat. **Tidak diizinkan:** akses file media, pemilihan file manual oleh pengguna; SAF disarankan | \[TERVERIFIKASI\] | [Use of All files access](https://support.google.com/googleplay/android-developer/answer/10467955) |
| Cakupan `MANAGE_EXTERNAL_STORAGE` | Baca/tulis semua shared storage, isi `MediaStore.Files`, root SD dan USB OTG | \[TERVERIFIKASI\] | [Manage all files](https://developer.android.com/training/data-storage/manage-all-files) |
| Photo & Video Permissions | `READ_MEDIA_IMAGES/VIDEO` hanya untuk app dengan kebutuhan inti akses luas, lewat deklarasi | \[TERVERIFIKASI\] | [Photo and Video Permissions](https://support.google.com/googleplay/android-developer/answer/14115180) |
| FGS `dataSync` | Target Android 15+: total 6 jam per 24 jam; timer reset saat pengguna membuka app | \[TERVERIFIKASI\] | [Foreground service timeouts](https://developer.android.com/develop/background-work/services/fgs/timeout) |
| Instruksi SHA2 di SD710 | Tidak ada sumber spesifik SD710; Snapdragon generasi sebelumnya (Galaxy S8/S9) menampilkan flag `sha2` | `BELUM DIVERIFIKASI` — tidak ada log SD710 publik; kemungkinan besar ada (B15.3) | [cpuinfo Galaxy S9](https://android.googlesource.com/platform/external/cpuinfo/+/f90cd4930f62c199c55d9fda5fe81c0d0a796abb/test/cpuinfo/galaxy-s9-us.armeabi.log) |
| Throughput baca UFS 2.1 Realme X | Belum ada angka terukur | `BELUM DIVERIFIKASI` — ukur | — |

### 0.2 Spesifikasi perangkat acuan Realme X \[TERVERIFIKASI\]

| Komponen | Nilai | Dipakai untuk |
| --- | --- | --- |
| SoC | Snapdragon 710, 10 nm; 2× 2,2 GHz Kryo 360 Gold + 6× 1,7 GHz Kryo 360 Silver (basis Cortex-A75 / A55) | Paralelisme CPU: 2 core besar |
| GPU | Adreno 616 | Frame Compose 60 Hz |
| RAM / storage | 4/64, 6/64, 4/128, 8/128, 8/256 GB; LPDDR4X; UFS 2.1 | Acuan varian RAM 4 GB |
| Slot kartu | **Tidak ada** | SD card tidak relevan untuk perangkat ini |
| Layar | 6,53" AMOLED 1080×2340, 60 Hz | Budget frame 16,7 ms |
| Baterai | 3.765 mAh, 20 W VOOC 3.0 | Estimasi konsumsi |
| OS | Rilis Android 9 (ColorOS 6), **pembaruan terakhir Android 10** (Realme UI) | Realme X hanya menguji API 29 |

Sumber: [GSMArena Realme X](https://m.gsmarena.com/realme_x-9700.php), [realme.com specs](https://www.realme.com/global/realme-x/specs), [devicespecifications](https://www.devicespecifications.com/en/model/202f50ae).

Akibat penting: Realme X berjalan di Android 10, sehingga `MANAGE_EXTERNAL_STORAGE`, `createTrashRequest`, dan FUSE tidak ada di perangkat ini. Semua perilaku API 30+ diuji di emulator atau perangkat lain.

## A. Brainstorming

Konsep terpilih: **Konsep 1 (manifest dari tujuan backup)**, karena satu-satunya yang membuktikan isi salinan di laptop tanpa membuat HP menjalankan transfer atau izin luas.

### A1. Tiga alternatif konsep

| Konsep | Cara kerja | Kekuatan | Kelemahan | Cocok untuk |
| --- | --- | --- | --- | --- |
| **1. Manifest dari tujuan backup** | CLI laptop menghitung hash semua file di folder backup → manifest SQLite → diimpor ke HP → HP mencocokkan hash file lokal → tandai aman dihapus | Membuktikan isi salinan (bukan niat menyalin); offline; tahan rename/pindah; cara backup bebas (kabel, MTP, kartu) | Pengguna harus menjalankan tool di laptop; manifest bisa basi | Pengguna yang sudah backup manual dan ingin kepastian |
| **2. Phone-first + tanda terima** | HP membuat manifest sebelum backup → pengguna salin file + manifest ke laptop → tool laptop memverifikasi dan membuat “tanda terima” → tanda terima dikembalikan ke HP | Hash HP sudah ada sebelum transfer; laptop hanya memverifikasi | Dua kali transfer; HP harus hash semua file dulu (mahal baterai); alur 2 arah membingungkan | Pengguna teliti yang backup berkala ke folder yang sama |
| **3. Transfer terverifikasi (app yang membackup)** | App mengirim file ke agen desktop via LAN; agen menghitung hash setelah tulis; HP hapus jika hash sama | Paling otomatis; tidak ada manifest terpisah | Scope jauh lebih besar (protokol, agen, resume); bersaing dengan Syncthing/PhotoSync; perlu jaringan | Pengguna awam yang belum punya kebiasaan backup |

### A2. Keputusan produk paling kritis

| Keputusan | Pilihan | Alasan |
| --- | --- | --- |
| Manifest dibuat di mana | **Di laptop, setelah backup, dari folder tujuan backup** | Hash dihitung dari salinan yang sudah tertulis di disk laptop, jadi backup terpotong atau korup otomatis tidak cocok. Manifest dari HP hanya membuktikan isi HP. |
| Transport ke HP (MVP) | **Kabel USB / MTP**: salin `manifest.bvm` ke HP, impor via `ACTION_OPEN_DOCUMENT` atau Share | Nol infrastruktur, nol izin jaringan, bekerja offline |
| Transport (V1) | **WiFi lokal + QR**: `bv serve` di laptop menampilkan QR berisi URL LAN, token sekali pakai, dan SHA-256 manifest | Tanpa kabel; integritas dicek dengan hash di QR. Butuh izin `INTERNET` (izin normal) dan konfigurasi cleartext untuk IP LAN |
| Cloud | **Tidak** di versi pertama | Isu privasi daftar file, scope akun/server |
| Cakupan pemindaian | **Hanya folder yang dipilih pengguna** (SAF tree) di build Play; MVP pribadi memindai seluruh storage bawaan | Tanpa izin sensitif Play; pengguna sadar apa yang dipindai; scan lebih cepat |

### A3. Risiko terbesar yang bisa menggagalkan produk

1. **File terhapus padahal backup tidak valid** (bug pencocokan, manifest salah folder, file berubah antara hash dan hapus). Satu kejadian merusak kepercayaan permanen. *Mitigasi:* hash penuh SHA-256 ulang tepat sebelum hapus, trash bila tersedia, log hapus, uji properti/fuzz.
2. **Kebijakan Play menolak izin luas** (`MANAGE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES/VIDEO`). *Mitigasi:* desain berbasis SAF tanpa izin sensitif; build sideload terpisah bila perlu All Files Access.
3. **Friksi tool laptop**: pengguna tidak mau menjalankan CLI. *Mitigasi:* single binary Windows/macOS/Linux, mode drag-and-drop folder, perintah satu baris; GUI ringan di V1.
4. **Enumerasi SAF lambat** untuk 50.000 file (IPC per direktori, FUSE di Android 11+). *Mitigasi:* `DocumentsContract.buildChildDocumentsUriUsingTree` + satu query per direktori dengan proyeksi minimal; jangan pakai `DocumentFile.listFiles()` untuk iterasi; checkpoint per direktori.
5. **“Terverifikasi” disalahartikan sebagai aman selamanya** — disk laptop bisa rusak setelahnya. *Mitigasi:* tampilkan umur manifest, peringatan bila >30 hari, anjuran salinan kedua (3-2-1).
6. **Throttling termal dan OEM killer** (ColorOS/Realme UI mematikan kerja latar). *Mitigasi:* WorkManager + foreground service bertipe `dataSync`, checkpoint di Room, pantau `PowerManager.getCurrentThermalStatus()`.
7. **Folder tak bisa dipilih via SAF** di API 30+ (root storage, `Download/`, `Android/data`, `Android/obb`) — `BELUM DIVERIFIKASI`. *Mitigasi:* arahkan pengguna memilih subfolder; jelaskan keterbatasan di UI.

### A4. Analisis aplikasi sejenis — `BELUM DIVERIFIKASI`

Fitur di bawah dari ingatan per Juni 2026; cek ulang sebelum dipakai untuk positioning.

| Produk | Yang sudah baik | Celah yang bisa diisi |
| --- | --- | --- |
| Google Photos “Free up space” | Menghapus foto/video yang sudah terbackup, satu ketukan | Hanya untuk backup ke Google Photos; tidak untuk laptop/disk lokal; tidak mencakup dokumen |
| Files by Google | Bersih-bersih junk, duplikat, file besar | Tidak tahu apa yang sudah dibackup ke perangkat lain |
| Syncthing (fork Android) | Sinkron P2P, cek hash blok | Model sinkron, bukan “aman dihapus”; menghapus di HP bisa ikut menghapus di laptop jika salah konfigurasi |
| PhotoSync dan sejenisnya | Transfer ke komputer via WiFi | Bergantung app sebagai pengirim; tidak memverifikasi backup manual yang sudah ada |
| FreeFileSync, dupeGuru, Czkawka (desktop) | Perbandingan isi berbasis hash, deteksi duplikat | Tidak ada sisi HP; tidak menghapus di HP |
| `sha256sum`, `hashdeep`, `rsync --checksum` | Akurat, standar | Tidak ramah pengguna awam; tidak ada UI hapus di HP |

**Celah utama:** belum ada alat yang memverifikasi backup manual *apa pun caranya* ke laptop, tahan rename/pindah, lalu menghapus di HP dengan log audit.

### A5. Rekomendasi konsep

**Konsep 1**, dengan alasan:

- Satu-satunya yang membuktikan **isi di tujuan backup**, sesuai masalah pengguna (“apakah benar-benar tersalin?”).
- Tidak mengubah kebiasaan backup yang sudah ada.
- Scope MVP kecil: CLI hashing + app Android verifikasi/hapus.
- Bisa berevolusi ke Konsep 3 (transfer LAN) di V2 tanpa membuang skema data.

## B1. Ringkasan produk

1. **Masalah:** setelah backup manual ke laptop, pengguna tidak tahu file mana yang benar-benar tersalin, sehingga tidak berani menghapus dan storage HP penuh.
2. **Solusi:** tool laptop membuat manifest hash dari folder backup; app Android mencocokkan isi file HP dengan manifest berdasarkan konten, bukan nama atau path.
3. **Hasil:** daftar “aman dihapus” (SHA-256 penuh cocok + ukuran cocok), dikelompokkan per folder, dengan total GB yang bisa dibebaskan.
4. **Aksi:** hapus langsung dari app, dengan konfirmasi berlapis, trash bila OS mendukung, dan log audit.
5. **Nilai:** keyakinan berbasis bukti untuk menghapus, offline, tanpa izin storage sensitif, ringan di HP kelas bawah.

## B2. Tujuan dan non-tujuan

### Tujuan (MVP)

| ID | Tujuan | Target terukur |
| --- | --- | --- |
| G1 | Pengguna bisa membebaskan storage dengan yakin | ≥ 60% pengguna yang mengimpor manifest menghapus ≥ 1 GB dalam 7 hari |
| G2 | Tidak ada penghapusan salah | False-positive “aman dihapus” = **0** di uji internal ≥ 1.000.000 operasi; produksi < 1 per 10⁶ file dihapus |
| G3 | Cepat di perangkat acuan | Quick scan 50.000 file ≤ 90 dtk; verifikasi penuh 64 GB ≤ 8 mnt (lihat B7) |
| G4 | Ringan | Unduhan APK arm64 ≤ 5 MB; terpasang ≤ 15 MB |
| G5 | Hemat | Verifikasi penuh 64 GB ≤ 3% baterai; kenaikan suhu baterai ≤ 5 °C |

### Non-tujuan (sengaja tidak dikerjakan di versi pertama)

- Membuat backup / transfer file (app tidak menyalin apa pun).
- Sinkronisasi dua arah atau penghapusan di laptop.
- Backup cloud, akun, server, analytics pihak ketiga.
- Pemindaian seluruh storage di build Play (build pribadi boleh), SD card / USB OTG (V2), atau `Android/data` milik app lain.
- Deteksi duplikat di HP sebagai fitur utama (hanya ditampilkan sebagai info).
- Pencocokan “mirip” (perceptual hash) untuk foto yang dikompres ulang — dianggap file berbeda.
- Penghapusan otomatis atau terjadwal.
- iOS, tablet layout khusus, Wear OS.

## B3. Persona dan skenario

| Persona | Profil | Kebutuhan utama | Skenario |
| --- | --- | --- | --- |
| **Rina, mahasiswi** | Realme X 64 GB, storage 95% penuh, backup foto ke laptop via kabel tiap bulan | Cepat tahu foto mana boleh dihapus; tidak paham hash | Setelah menyalin DCIM ke laptop, jalankan `bv` di laptop, salin manifest ke HP, hapus 12 GB foto lama |
| **Dimas, fotografer acara** | Rekam video 4K, file 2–10 GB, backup ke HDD eksternal | Akurasi untuk file besar; tidak mau ada yang hilang | Folder di laptop sudah direorganisasi per klien (rename + pindah); app tetap mengenali file via hash |
| **Pak Hendra, staf IT kantor kecil** | Mengurus HP karyawan; backup ke NAS | Log hapus yang bisa diaudit; proses berulang | Ekspor log CSV setelah pembersihan untuk arsip |
| **Sari, pengguna WhatsApp berat** | Ribuan media WhatsApp, banyak duplikat | Folder media WA; tahu mana sudah aman | Pilih folder media WA via SAF; lihat duplikat yang semuanya sudah ada di backup |

## B4. User stories + MoSCoW

| ID | User story | Prioritas |
| --- | --- | --- |
| US1 | Sebagai Rina, saya ingin membuat manifest dari folder backup di laptop dengan satu perintah, supaya tidak perlu paham teknis | Must |
| US2 | Sebagai Rina, saya ingin mengimpor manifest dari file di HP, supaya tidak perlu internet | Must |
| US3 | Sebagai Sari, saya ingin memilih folder mana yang dipindai, supaya data pribadi lain tidak disentuh | Must |
| US4 | Sebagai Dimas, saya ingin file tetap dikenali walau sudah di-rename dan dipindah di laptop, supaya reorganisasi tidak merusak verifikasi | Must |
| US5 | Sebagai Rina, saya ingin melihat total GB yang aman dihapus per folder, supaya bisa memutuskan cepat | Must |
| US6 | Sebagai Dimas, saya ingin file diverifikasi ulang penuh tepat sebelum dihapus, supaya tidak ada file berubah yang ikut terhapus | Must |
| US7 | Sebagai semua persona, saya ingin konfirmasi eksplisit sebelum hapus, supaya tidak ada penghapusan tak sengaja | Must |
| US8 | Sebagai Pak Hendra, saya ingin log penghapusan yang bisa diekspor, supaya ada jejak audit | Should |
| US9 | Sebagai Rina, saya ingin file terhapus masuk trash bila memungkinkan, supaya bisa dibatalkan | Should |
| US10 | Sebagai Dimas, saya ingin melihat file yang gagal diverifikasi beserta alasannya, supaya bisa backup ulang | Must |
| US11 | Sebagai Rina, saya ingin pemindaian lanjut setelah app ditutup sistem, supaya tidak mengulang dari nol | Must |
| US12 | Sebagai Rina, saya ingin mengirim manifest via QR/WiFi lokal, supaya tanpa kabel | Could (V1) |
| US13 | Sebagai Pak Hendra, saya ingin menggabungkan beberapa manifest (beberapa disk backup) | Should (V1) |
| US14 | Sebagai Sari, saya ingin melihat duplikat lokal yang semuanya sudah terbackup | Could |
| US15 | Sebagai pengguna, saya ingin app menghapus otomatis tiap minggu | Won't |

## B5. Alur pengguna utama

```mermaid
flowchart TD
  A[Backup manual ke laptop] --> B[Laptop: bv scan FOLDER_BACKUP]
  B --> C[manifest.bvm SQLite: hash dari salinan di disk laptop]
  C --> D{Transport}
  D -->|MVP: kabel/MTP| E[Salin ke HP, impor via ACTION_OPEN_DOCUMENT]
  D -->|V1: QR + WiFi lokal| E2[Unduh, cek SHA-256 dari QR]
  E --> F[Validasi: format_version, integrity_check, jumlah entri]
  E2 --> F
  F -->|gagal| F1[Tolak + pesan alasan]
  F -->|ok| G[Pilih folder HP via ACTION_OPEN_DOCUMENT_TREE]
  G --> H[Tahap 1: enumerasi + filter ukuran]
  H --> I[Tahap 2: sidik jari parsial head/mid/tail]
  I --> J[Hasil sementara: KEMUNGKINAN COCOK / TIDAK ADA / ERROR]
  J --> K[Pengguna pilih set untuk dihapus]
  K --> L[Tahap 3: SHA-256 penuh untuk set terpilih]
  L -->|tidak cocok| L1[Keluarkan dari set, status MISMATCH]
  L -->|cocok| M[Layar konfirmasi: jumlah, GB, contoh file, metode hapus]
  M --> N{API dan tipe file}
  N -->|API 30+ media| O[MediaStore.createTrashRequest - dialog sistem]
  N -->|lainnya| P[DocumentsContract.deleteDocument - permanen]
  O --> Q[Verifikasi pasca-hapus: query ulang URI]
  P --> Q
  Q --> R[Tulis deletion_log + ringkasan storage terbebas]
```

Aturan kunci alur: tidak ada file yang mencapai langkah hapus tanpa melewati Tahap 3 dalam sesi yang sama (lihat B10).

## B6. Kebutuhan fungsional

### Pembuatan manifest (tool laptop `bv`)

- **FR-01** `bv scan <folder> -o manifest.bvm` menelusuri folder backup secara rekursif dan menghitung per file: ukuran, SHA-256 penuh, sidik jari parsial (definisi di B8.3), path relatif, mtime.
- **FR-02** Hash dihitung dari file **di disk tujuan backup**, bukan dari HP atau cache.
- **FR-03** Tool menolak symlink keluar folder, melewati file 0 byte (dicatat), dan mencatat file yang gagal dibaca ke tabel `errors`.
- **FR-04** Manifest berisi header: `format_version`, `tool_version`, `created_at` (UTC), `source_label`, `entry_count`, `hash_algo`, `partial_spec`.
- **FR-05** Distribusi: single binary Windows/macOS/Linux (Rust, tanpa runtime; MVP awal memakai skrip Python referensi di B8.9), plus skrip Python referensi untuk audit.

### Impor manifest

- **FR-06** Impor via `ACTION_OPEN_DOCUMENT` (MIME `application/octet-stream`, `application/vnd.sqlite3`) dan via intent Share.
- **FR-07** Validasi sebelum dipakai: magic header SQLite, `PRAGMA integrity_check`, `format_version` didukung, `COUNT(*)` = `entry_count`, panjang hash 32 byte.
- **FR-08** Manifest disalin ke storage internal app; isi dipakai via `ATTACH DATABASE` (tanpa parsing ke heap).
- **FR-09** Banyak manifest bisa aktif sekaligus (V1); tiap hasil verifikasi menyimpan `manifest_id` sumbernya.

### Pemindaian

- **FR-10** Pengguna memilih ≥ 1 folder via `ACTION_OPEN_DOCUMENT_TREE`; izin disimpan dengan `takePersistableUriPermission` (read + write).
- **FR-11** Enumerasi memakai `DocumentsContract.buildChildDocumentsUriUsingTree` + `ContentResolver.query` dengan proyeksi `DOCUMENT_ID, DISPLAY_NAME, SIZE, LAST_MODIFIED, MIME_TYPE, FLAGS`.
- **FR-12** Pemindaian berjalan di WorkManager dengan checkpoint per direktori; bisa dijeda, dilanjutkan, dan bertahan saat proses dimatikan.
- **FR-13** Pemindaian inkremental: file dengan `(document_id, size, last_modified)` sama dengan indeks sebelumnya tidak dibaca ulang.
- **FR-14** Folder pengecualian bawaan dan buatan pengguna (B10.3).

* **FR-10a** Flavor `personal`: tanpa pemilihan folder; root = `Environment.getExternalStorageDirectory()`, enumerasi via `java.io.File`, pengecualian B10.3 tetap berlaku. Flavor `play`: FR-10 dan FR-11 (SAF).

### Pencocokan dan status verifikasi

- **FR-15** Pencocokan 3 tahap (B8.3). Identitas = SHA-256 penuh + ukuran. Nama/path hanya untuk tampilan.
- **FR-16** Status per file: `NOT_IN_MANIFEST`, `SIZE_MATCH`, `PROBABLE_MATCH`, `VERIFIED`, `MISMATCH`, `CHANGED_SINCE_HASH`, `UNREADABLE`, `EXCLUDED`.
- **FR-17** `VERIFIED` kedaluwarsa bila size/mtime berubah atau umur hash > 24 jam; harus dihitung ulang sebelum hapus.

### Penghapusan

- **FR-18** Hanya file `VERIFIED` di sesi hapus yang sama yang bisa dihapus.
- **FR-19** Tepat sebelum hapus: cek ulang size + mtime; jika berubah → batal untuk file itu.
- **FR-20** API 30+ dan file media: `MediaStore.getMediaUri()` → `MediaStore.createTrashRequest()` (bisa dipulihkan). Lainnya: `DocumentsContract.deleteDocument()` (permanen) dengan konfirmasi ketik.
- **FR-21** Penghapusan dalam batch ≤ 500 file; gagal sebagian tidak membatalkan batch lain.
- **FR-22** Verifikasi pasca-hapus: query ulang URI; file harus tidak ada atau `IS_TRASHED = 1`.

* **FR-20a** Flavor `personal`: default **pindah ke sampah app** (`File.renameTo()` ke `/sdcard/.BackupVerifier-Sampah/<batch>/`, satu volume sehingga instan). Pengguna bisa memulihkan atau mengosongkan sampah. Opsi **hapus permanen langsung** (`File.delete()`) tersedia dengan konfirmasi ketik. Di API 30+, file media boleh memakai `MediaStore.createTrashRequest()` karena `MANAGE_EXTERNAL_STORAGE` membuka isi `MediaStore.Files`.

### Riwayat dan log

- **FR-23** Tiap file yang dihapus dicatat: path saat itu, ukuran, SHA-256, `manifest_id`, entri manifest yang cocok (path di laptop), metode, waktu, hasil.
- **FR-24** Ekspor log ke CSV via `ACTION_CREATE_DOCUMENT`.
- **FR-25** Log disimpan minimal 365 hari atau sampai pengguna menghapusnya.

### File yang gagal diverifikasi

- **FR-26** Layar “Belum aman” per alasan: tidak ada di manifest, isi berbeda, berubah setelah hash, tidak terbaca.
- **FR-27** Ekspor daftar file yang belum terbackup (path relatif) agar bisa disalin ulang ke laptop.
- **FR-28** File `MISMATCH` dengan path yang sama di manifest diberi label khusus “versi berbeda di backup”.

## B7. Anggaran performa untuk Realme X

Semua angka di tabel ini **\[ASUMSI\]** sampai diukur dengan Macrobenchmark/microbenchmark di perangkat. Dasar hitungan ada di bawah tabel.

### B7.1 Asumsi dasar

| Simbol | Nilai | Dasar |
| --- | --- | --- |
| N | 50.000 file | Kebutuhan |
| S | 64 GiB total → rata-rata 1,34 MB/file | 64 × 1024 / 50.000 |
| R\_seq | 160 MB/s efektif baca berurutan via SAF | UFS 2.1 baca sekuensial mentah \~700–850 MB/s (`BELUM DIVERIFIKASI`), dipotong besar untuk overhead FUSE (Android 11), open per file, file campuran kecil/besar |
| R\_rand | 80 MB/s efektif untuk baca potongan 16 KiB | Baca acak kecil jauh lebih lambat dari sekuensial |
| T\_open | 0,5 ms per buka file via `openFileDescriptor` | IPC ke DocumentsProvider |
| T\_dir | 30 ms per query direktori, 1.000 direktori | IPC + cursor |
| H\_cpu | SHA-256 ≥ 400 MB/s per core besar | Conscrypt/BoringSSL pakai instruksi ARMv8 SHA2 jika SoC mendukung (`BELUM DIVERIFIKASI` untuk SD710); tanpa instruksi itu \~150–200 MB/s/core |
| P | 2,5–3,5 W konsumsi saat hashing | SoC 2 core besar + UFS aktif + layar mati |
| E\_bat | 3.765 mAh × 3,85 V ≈ 14,5 Wh | Spesifikasi baterai (`BELUM DIVERIFIKASI`) |

### B7.2 Target

| Metrik | Target | Hitungan |
| --- | --- | --- |
| Quick scan awal (Tahap 1+2), 50.000 file / 64 GB | **≤ 90 dtk** | Enumerasi 1.000 × 30 ms = 30 dtk; baca parsial 50.000 × 48 KiB = 2,29 GiB ÷ 80 MB/s ≈ 30 dtk; open 50.000 × 0,5 ms ÷ 4 jalur = 6 dtk; tulis Room 50.000 baris ≈ 5 dtk → ± 71 dtk + margin 25% |
| Verifikasi penuh (Tahap 3), seluruh 64 GB | **≤ 8 mnt** | 65.536 MB ÷ 160 MB/s = 410 dtk (6,8 mnt); CPU tidak jadi bottleneck jika H\_cpu ≥ 160 MB/s |
| Verifikasi pra-hapus 10 GB | **≤ 75 dtk** | 10.240 MB ÷ 160 MB/s = 64 dtk |
| Pemindaian inkremental (≤ 2% file berubah) | **≤ 45 dtk** | Enumerasi 30 dtk (SAF tidak punya change journal) + parsial 1.000 file × 48 KiB ≈ 1 dtk + Room 3 dtk |
| RAM aplikasi saat scan | **PSS ≤ 150 MB; Java heap ≤ 64 MB** | Manifest tidak dimuat ke heap (SQLite ATTACH); buffer 2 × 256 KiB; daftar via Paging 3. Acuan varian RAM 4 GB |
| Baterai: verifikasi penuh 64 GB | **≤ 3%** | 6,8 mnt × 3,5 W = 0,40 Wh ÷ 14,5 Wh = 2,7% |
| Baterai: quick scan | **≤ 0,5%** | 90 dtk × 2,5 W = 0,06 Wh = 0,4% |
| Suhu | Kenaikan suhu baterai **≤ 5 °C**; jeda jika `THERMAL_STATUS_SEVERE` atau suhu baterai ≥ 42 °C | `PowerManager.getCurrentThermalStatus()` (API 29); `EXTRA_TEMPERATURE` dari `ACTION_BATTERY_CHANGED` |
| Throughput hash CPU (microbenchmark `MessageDigest` SHA-256, buffer di RAM) | **≥ 400 MB/s per core besar** | Jika < 150 MB/s, evaluasi ulang BLAKE3 JNI (B8.4) |
| Throughput pipeline end-to-end | **≥ 150 MB/s** | I/O-bound |
| Ukuran unduhan APK (split arm64-v8a) | **≤ 5 MB** | B8.11 |
| Ukuran terpasang | **≤ 15 MB** (tanpa data) | B8.11 |
| Cold startup | **TTID ≤ 700 ms, TTFD ≤ 1.200 ms** dengan Baseline Profile | B8.10 |
| Scroll daftar 50.000 baris | **≤ 1% frame > 16,7 ms; P90 frame ≤ 12 ms** | Layar 60 Hz |

Catatan bukti dari sesi ini **\[BUKTI\]**: hashing bukan bottleneck di arsitektur modern — di workspace x86, SHA-256 mencapai 1.185 MB/s satu thread (dengan SHA-NI), jauh di atas throughput storage HP. Di SD710 rasio ini belum terbukti dan wajib diukur.

**Flavor `personal` di Realme X (Android 10) \[ASUMSI\]:** enumerasi via `java.io.File` tanpa IPC SAF, estimasi 3–8 dtk untuk 50.000 file (bukan 30 dtk), sehingga target quick scan bisa diperketat ke **≤ 60 dtk**. Pastikan dengan Macrobenchmark sebelum target diubah.

## B8. Arsitektur teknis (Kotlin + Compose)

### B8.1 Akses storage di Android 10+

Keputusan: **dua product flavor dari satu codebase**, `minSdk 29`, `targetSdk 36`, `compileSdk 36` (target 36 wajib untuk app baru dan update di Play sejak 31 Agu 2026 \[TERVERIFIKASI\]).

| Flavor | Distribusi | Cakupan | Mekanisme Android 10 (API 29) | Mekanisme Android 11+ (API 30+) |
| --- | --- | --- | --- | --- |
| **`personal`** (MVP) | Sideload, pemakaian pribadi | Seluruh storage bawaan | `requestLegacyExternalStorage="true"` + `READ_EXTERNAL_STORAGE` + `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion=29`) → akses `java.io.File` langsung | `MANAGE_EXTERNAL_STORAGE` via `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`; cek `Environment.isExternalStorageManager()` |
| **`play`** (rilis publik, V1) | Google Play | Folder pilihan pengguna | SAF tree (root bisa dipilih di Android 10) | SAF tree (root, `Download/`, `Android/data`, `Android/obb` tidak bisa) |

**Kenapa `personal` di Android 10 tetap bekerja dengan `targetSdk 36`:** sistem baru mengabaikan `requestLegacyExternalStorage` di perangkat Android 11+ untuk app yang target Android 11+. Dokumentasi menyarankan tetap memasang flag ini untuk perangkat Android 10 \[TERVERIFIKASI\]. Apakah ColorOS/Realme UI menghormati flag ini perlu diuji langsung di Realme X.

**Perbandingan pendekatan:**

| Kriteria | MediaStore | SAF tree URI | Akses penuh (`legacy` API 29 / `MANAGE_EXTERNAL_STORAGE` API 30+) |
| --- | --- | --- | --- |
| Cakupan | Hanya media; di bawah scoped storage `MediaStore.Files` hanya menampilkan media buatan app sendiri tanpa izin baca \[TERVERIFIKASI\] | Folder yang dipilih, semua tipe file | Seluruh shared storage; `MANAGE_EXTERNAL_STORAGE` juga membuka isi `MediaStore.Files` \[TERVERIFIKASI\] |
| Izin | `READ_EXTERNAL_STORAGE` (≤ 32) / `READ_MEDIA_*` (33+) | Tidak ada izin manifest | Izin khusus |
| Kecepatan enumerasi | Cepat (satu query) | Lambat (1 query IPC per direktori) | Cepat (`java.io.File` / NIO) |
| Hapus | Trash/delete batch dengan dialog (API 30+) | `DocumentsContract.deleteDocument`, permanen | `File.delete()` permanen, atau `File.renameTo()` ke folder sampah app |
| Risiko Play | Sedang–tinggi | Rendah | **Tinggi** (lihat di bawah) |

**Risiko kebijakan All Files Access \[TERVERIFIKASI\]:** kategori yang diizinkan adalah file manager, backup & restore, antivirus, document management, pencarian di perangkat, enkripsi folder, dan migrasi perangkat. Akses file media dan pemilihan file manual oleh pengguna **tidak** diizinkan, dan SAF disarankan sebagai alternatif. App ini tidak menyalin file (bukan backup & restore), jadi deklarasinya kemungkinan besar ditolak (inferensi). Karena itu `MANAGE_EXTERNAL_STORAGE` hanya ada di flavor `personal` dan **tidak pernah** dikirim ke Play.

**Photo & Video Permissions \[TERVERIFIKASI\]:** `READ_MEDIA_IMAGES/VIDEO` hanya untuk app dengan kebutuhan inti akses luas, lewat deklarasi. Tidak dipakai.

**Izin lain:** `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` (API 34+), `POST_NOTIFICATIONS` (API 33+). Untuk target Android 15+, FGS `dataSync` dibatasi 6 jam per 24 jam dan timer reset saat pengguna membuka app \[TERVERIFIKASI\]. Verifikasi penuh ≤ 8 menit, jadi batas ini tidak tercapai. Kewajiban deklarasi tipe FGS di Play Console hanya relevan untuk flavor `play` — `BELUM DIVERIFIKASI`.

### B8.2 Identitas file tahan rename dan pindah

Identitas = **(ukuran, SHA-256 penuh)**. Nama, path, dan ID dokumen hanya untuk tampilan dan cache.

| Kandidat identitas | Kenapa gagal |
| --- | --- |
| Path | Berubah setiap rename/pindah; struktur folder di laptop berbeda dari HP |
| Nama file | Tidak unik (`IMG_0001.jpg` berulang tiap kamera/reset); bisa diganti pengguna |
| `mtime` | Bisa direset oleh MTP, tool copy, atau unzip |
| MediaStore `_ID` | Lokal per perangkat; berubah bila file dihapus lalu diindeks ulang |
| SAF `DOCUMENT_ID` | Untuk `ExternalStorageProvider` berbasis path (mis. `primary:DCIM/Camera/x.jpg`) — berubah saat rename (`BELUM DIVERIFIKASI` untuk semua OEM) |
| **Hash konten** | Sama selama byte sama, di mana pun file berada → **dipakai** |

Cache lokal (`document_id`, `size`, `last_modified` → hash) hanya mempercepat pemindaian ulang. Cache **tidak pernah** dipakai untuk keputusan hapus.

### B8.3 Staged hashing (inti)

| Tahap | Input | Biaya baca per file | Keluaran | Sifat keputusan |
| --- | --- | --- | --- | --- |
| 1. Ukuran | `SIZE` dari cursor SAF | 0 byte | Ukuran tidak ada di manifest → `NOT_IN_MANIFEST` | Pasti (ukuran beda = isi beda) |
| 2. Sidik jari parsial | 3 potongan × 16 KiB | ≤ 48 KiB | PF cocok → `PROBABLE_MATCH`; tidak cocok → `NOT_IN_MANIFEST` | PF beda = pasti beda; PF sama = belum pasti sama |
| 3. SHA-256 penuh | Seluruh file | = ukuran file | `(size, sha256)` ada di manifest → `VERIFIED`; tidak → `MISMATCH` | Satu-satunya dasar hapus |

**Definisi PF (spesifikasi `BVP1`, harus identik di laptop dan HP):**

- `C = 16.384` byte.
- Jika `size ≤ 3C` (48 KiB): baca seluruh file. PF dan SHA-256 penuh dihitung dari bacaan yang sama, jadi Tahap 3 gratis.
- Jika `size > 3C`: offset `head = 0`, `mid = floor(size / 2 / 4096) × 4096`, `tail = size − C`. Dibaca berurutan naik.
- `PF = SHA-256("BVP1" ‖ uint64_le(size) ‖ head ‖ mid ‖ tail)`, dipotong 16 byte pertama.
- Ukuran dimasukkan ke PF agar file berukuran beda dengan potongan sama tidak bertabrakan.
- Ambang 16 KiB dipilih karena: header JPEG/MP4/ZIP umumnya berbeda di 16 KiB pertama; tail menangkap file terpotong; mid menangkap file yang diedit di tengah. Total 2,29 GiB untuk 50.000 file (B7).

**Kasus tepi tahapan:**

- **File 0 byte:** `EXCLUDED` (tidak membebaskan ruang, tidak bisa dibuktikan).
- **File sangat kecil (≤ 48 KiB):** dibaca penuh di Tahap 2, langsung `VERIFIED` atau `NOT_IN_MANIFEST`.
- **File sedang ditulis:** catat `(size, last_modified)` sebelum dan sesudah hash; beda → `CHANGED_SINCE_HASH`, coba ulang setelah 60 dtk, maksimal 3 kali. File dengan `last_modified` < 2 menit lalu ditunda.
- **File dikompres ulang** (WhatsApp, konversi HEIC→JPEG saat copy ke Windows, “storage saver”): byte berbeda → tidak cocok. Ini **perilaku yang benar**; UI memberi petunjuk “backup dengan format asli”.
- **Metadata diubah** (rotasi EXIF oleh galeri): byte berbeda → `MISMATCH` dengan label “versi berbeda” bila path relatif sama.
- **File > 2 GB:** semua offset `Long`; baca via `FileChannel.read(buf, position)`; tidak ada `Int` untuk ukuran.

```kotlin
// Tahap 2 — baca posisional, buffer dipakai ulang per worker
fun partial(ch: FileChannel, size: Long, md: MessageDigest, buf: ByteBuffer): ByteArray {
    md.reset(); md.update("BVP1".toByteArray()); md.update(le64(size))
    val offsets = if (size <= 3 * C) longArrayOf(0) else
        longArrayOf(0, (size / 2 / 4096) * 4096, size - C)
    val len = if (size <= 3 * C) size else C.toLong()
    for (off in offsets) readFully(ch, off, len, buf) { md.update(it) }
    return md.digest().copyOf(16)
}
```

### B8.4 Pilihan algoritma hash

Rekomendasi tegas: **SHA-256 via `MessageDigest` untuk hash penuh dan PF.** Pipeline dibatasi storage (± 160 MB/s), jadi kecepatan CPU tambahan dari BLAKE3/xxHash tidak mempercepat apa pun, sementara SHA-256 tidak menambah byte ke APK dan tersedia di semua desktop.

| Kriteria | SHA-256 (`MessageDigest`) | BLAKE3 | xxHash (XXH3-128 / XXH64) |
| --- | --- | --- | --- |
| Kriptografis | Ya | Ya | Tidak |
| Throughput x86 1 thread **\[BUKTI\]**, Xeon 2,3 GHz | 1.185 MB/s (dengan SHA-NI) | 4.893 MB/s (AVX-512) | XXH3-128: 10.676; XXH64: 4.919 MB/s |
| Estimasi SD710 1 core besar **\[ASUMSI\]** | 400–1.000 MB/s dengan instruksi ARMv8 SHA2; 150–200 MB/s tanpa | 500–1.000 MB/s (NEON) | 2.000+ MB/s (NEON) |
| Akselerasi hardware ARM | Instruksi SHA2 ARMv8 Crypto Extension (opsional per SoC; SD710 `BELUM DIVERIFIKASI`) | Tidak ada instruksi khusus; SIMD NEON | SIMD NEON |
| Ketersediaan Android | Bawaan (Conscrypt/BoringSSL) | Tidak ada di platform; perlu JNI dari implementasi C resmi atau port Java | Tidak ada di platform; library pihak ketiga (JNI atau Java murni) `BELUM DIVERIFIKASI` |
| Biaya APK | 0 | `.so` per ABI (estimasi 50–150 KB arm64) **\[ASUMSI\]** | Kecil–sedang |
| Tool desktop | `sha256sum`, `certutil`, Python `hashlib` | `b3sum` | `xxhsum` |
| Risiko tabrakan (50.000 file) | Praktis nol (≈ n²/2²⁵⁷) | Praktis nol | XXH64: ≈ 6,8×10⁻¹¹ per manifest (n²/2⁶⁵); tidak tahan sengaja |

**Kriteria keluar:** jika microbenchmark di Realme X menunjukkan SHA-256 < 150 MB/s per core, V1 menambah BLAKE3 via JNI. Field `hash_algo` di manifest sudah menyiapkan migrasi ini.

### B8.5 Paralelisme I/O

| Fase | Dispatcher | Paralelisme (Realme X) | Alasan |
| --- | --- | --- | --- |
| Enumerasi SAF | `Dispatchers.IO.limitedParallelism(2)` | 2 | Bottleneck IPC provider; lebih dari 2 tidak menambah throughput **\[ASUMSI\]** |
| Tahap 2 (baca kecil) | `Dispatchers.IO.limitedParallelism(4)` | 4 | Baca acak kecil diuntungkan antrean perintah UFS **\[ASUMSI\]** |
| Tahap 3 (hash penuh) | `Dispatchers.IO.limitedParallelism(2)` | 2 file < 256 MB; **1** untuk file ≥ 256 MB | 2 core besar; baca sekuensial besar paralel menyebabkan saling potong |
| Tulis Room | Satu writer, batch 500 baris per transaksi | 1 | SQLite single-writer |

- **Buffer:** 256 KiB `ByteBuffer.allocateDirect` per worker, dipakai ulang; tidak ada alokasi per file.
- **Urutan baca:** per direktori (lokalitas), dalam direktori sesuai urutan enumerasi; tiap file dibaca berurutan dari awal.
- **Adaptasi termal:** `PowerManager.addThermalStatusListener` (API 29). `MODERATE` → paralelisme 1 + jeda 50 ms tiap 64 MB; `SEVERE` atau lebih → jeda total, lanjut saat turun ke `LIGHT`. API 30+: `getThermalHeadroom(10) > 0,85` → turunkan ke 1.
- **Baterai:** verifikasi penuh boleh berjalan **tanpa mengisi daya** (tidak memakai `setRequiresCharging`). Constraint `setRequiresBatteryNotLow(true)`; jeda otomatis jika baterai < 15% di tengah proses.
- Core Silver tidak dimanfaatkan sengaja: throughput rendah, menambah panas tanpa menambah kecepatan karena I/O-bound.

### B8.6 Arsitektur aplikasi

Pola: **MVVM + unidirectional data flow**, satu `StateFlow<UiState>` per layar, dikumpulkan dengan `collectAsStateWithLifecycle()`. Room adalah sumber kebenaran; worker menulis ke Room, UI membaca dari Room.

```text
:app                 Activity, Navigation Compose, Hilt entry point
:core:model          data class murni Kotlin (FileStatus, Fingerprint)
:core:hashing        BVP1 + SHA-256 streaming; murni JVM, uji vektor bersama tool laptop
:core:storage        SafEnumerator, SafReader, Deleter (SAF / MediaStore)
:core:data           Room (AppDb + ATTACH manifest), DataStore, repository
:core:work           ScanWorker, VerifyWorker (CoroutineWorker + @HiltWorker)
:feature:manifest    impor + validasi
:feature:scan        pilih folder, progres
:feature:results     ringkasan, per folder, belum aman
:feature:delete      konfirmasi, eksekusi, hasil
:feature:log         riwayat + ekspor CSV
:baselineprofile     generator Baseline Profile
:benchmark           Macrobenchmark
```

| Keputusan | Pilihan | Alasan |
| --- | --- | --- |
| DI | **Hilt (KSP)** | Compile-time, tanpa refleksi saat startup; `@HiltWorker` untuk WorkManager. Jika target ukuran APK meleset, ganti ke DI manual (`AppContainer`) |
| Database | **Room** + `ATTACH DATABASE` untuk manifest | Query join langsung, tanpa parsing ke heap |
| Preferensi | **DataStore Preferences** | Aturan pengecualian, umur minimum file, mode termal |
| Daftar besar | **Paging 3** dari Room (`PagingSource`) | 50.000 baris tidak dimuat ke memori |
| Kerja latar | **WorkManager** `CoroutineWorker` + `setForeground(ForegroundInfo(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC))` | Bertahan saat proses mati, constraint baterai, retry; FGS hanya selama scan aktif |
| Penghapusan | **Di foreground (Activity/ViewModel)**, bukan worker | `createTrashRequest` butuh dialog sistem via `ActivityResultContracts.StartIntentSenderForResult`; pengguna harus hadir |

**Konsistensi saat background atau proses dimatikan:**

- `ScanWorker` dijalankan sebagai unique work (`ExistingWorkPolicy.KEEP`) sehingga tidak ada dua scan bersamaan.
- Checkpoint: tabel `scan_session` + kolom `dir_state` per direktori (`PENDING/DONE`). Worker yang dimulai ulang melanjutkan dari direktori `PENDING`.
- Setiap file ditulis ke Room dengan `scan_gen`; baris dengan `scan_gen` lama setelah scan selesai = file sudah hilang → dihapus dari indeks.
- Log hapus ditulis **sebelum** aksi dengan `outcome = PENDING`. Saat startup, baris `PENDING` direkonsiliasi dengan query ulang URI.
- Agresivitas OEM (ColorOS/Realme UI) terhadap kerja latar `BELUM DIVERIFIKASI`; mitigasi utama adalah checkpoint, bukan mengandalkan proses hidup.

### B8.7 Skema data lokal (Room)

```kotlin
@Entity(tableName = "manifest")
data class ManifestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String, val formatVersion: Int, val hashAlgo: String,
    val partialSpec: String, val createdAt: Long, val importedAt: Long,
    val entryCount: Int, val fileSha256: ByteArray, val dbFileName: String,
)

@Entity(tableName = "local_file",
    indices = [Index(value = ["treeUri", "documentId"], unique = true),
               Index("size"), Index("status"), Index("fullHash")])
data class LocalFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val treeUri: String, val documentId: String, val relPath: String,
    val displayName: String, val mime: String?, val size: Long,
    val lastModified: Long, val partialHash: ByteArray?,   // 16 byte
    val fullHash: ByteArray?, val fullHashedAt: Long?,     // 32 byte
    val status: FileStatus, val matchedManifestId: Long?,
    val matchedRelPath: String?, val scanGen: Int, val error: String?,
)

@Entity(tableName = "deletion_log", indices = [Index("batchId")])
data class DeletionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchId: String, val relPath: String, val size: Long,
    val sha256: ByteArray, val manifestId: Long, val manifestRelPath: String,
    val method: DeleteMethod,          // TRASH, DELETE_PERMANENT
    val requestedAt: Long, val completedAt: Long?,
    val outcome: Outcome, val error: String?,  // PENDING, OK, FAILED, SKIPPED_CHANGED
)

@Entity(tableName = "scan_session")
data class ScanSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scanGen: Int, val startedAt: Long, val finishedAt: Long?,
    val state: String, val filesSeen: Int, val bytesHashed: Long,
)

@Dao interface MatchDao {
    // Tahap 2: kandidat dari manifest ter-ATTACH sebagai 'm'
    @Query("""UPDATE local_file SET status = 'PROBABLE_MATCH'
        WHERE status = 'SIZE_MATCH' AND EXISTS (SELECT 1 FROM m.entry e
          WHERE e.size = local_file.size AND e.partial = local_file.partialHash)""")
    suspend fun promoteProbable(): Int

    @Query("""SELECT relPath FROM m.entry
        WHERE size = :size AND sha256 = :sha LIMIT 1""")
    suspend fun findFull(size: Long, sha: ByteArray): String?
}
```

Catatan: query ke skema `m.` (ATTACH) tidak divalidasi Room saat kompilasi; pakai `SupportSQLiteDatabase` atau `@RawQuery` jika compiler Room menolak — `BELUM DIVERIFIKASI`.

### B8.8 Format manifest: perbandingan terukur

Pilihan: **SQLite (`.bvm`)**. Ukurannya hampir sekecil CBOR, tetapi di Android tidak perlu parsing sama sekali: file di-ATTACH dan dipakai lewat indeks yang dibangun di laptop.

**Pengukuran \[BUKTI\]:** 50.000 entri sintetis; field path relatif (\~50 karakter), size, mtime, SHA-256 (32 byte), PF (8 byte di pengujian; spesifikasi akhir 16 byte menambah ± 400 KB di format biner, ± 800 KB di format teks). Format teks menyimpan hash sebagai hex. Python 3, terbaik dari 3 kali, Xeon 2,3 GHz.

| Format | Ukuran mentah | Ukuran gzip | Parse/baca penuh (x86, Python) | Streaming | Dibaca manusia | Dibuat dari desktop | Library Android |
| --- | --- | --- | --- | --- | --- | --- | --- |
| JSON (array) | 8.331 KB | 3.126 KB | 34 ms | Butuh parser streaming (`android.util.JsonReader`) | Ya | Sangat mudah | Bawaan (`JsonReader`) atau kotlinx.serialization |
| NDJSON | 8.331 KB | 3.127 KB | 97 ms | Ya, per baris | Ya | Sangat mudah | Bawaan |
| CSV | 7.012 KB | 3.050 KB | 65 ms | Ya, per baris | Ya | Sangat mudah | Parser manual (escaping koma/kutip di path) |
| CBOR | 4.772 KB | 2.917 KB | 25 ms | Bisa, tergantung library | Tidak | Perlu library | Perlu library (mis. kotlinx-serialization-cbor) |
| **SQLite** | **4.896 KB** | 3.101 KB | 34 ms (`SELECT *` penuh) | Tidak perlu: query berindeks | Tidak (tapi bisa dibuka DB Browser) | Mudah (Python `sqlite3` stdlib, Go/Rust) | **Bawaan** |

**Estimasi di Realme X \[ASUMSI\]:**

| Format | Langkah di HP | Estimasi |
| --- | --- | --- |
| JSON/NDJSON/CSV | Parse 8 MB streaming + insert 50.000 baris ke Room | 0,5–1,5 dtk parse + 2–4 dtk insert/indeks |
| CBOR | Decode 4,8 MB + insert | 0,3–1 dtk + 2–4 dtk |
| SQLite | Salin file + `PRAGMA integrity_check` + ATTACH | 0,1–0,5 dtk total; indeks sudah ada |

Temuan pengukuran: SHA-256 acak tidak bisa dikompresi, jadi gzip menyamakan semua format di ± 3 MB. Perbedaan yang tersisa ada di kerja di HP, dan di sana SQLite unggul.

**Syarat teknis SQLite manifest:**

- Tool laptop menulis dengan `journal_mode=DELETE`, `page_size=4096`, lalu `VACUUM` — satu file, tanpa `-wal`.
- Hindari fitur SQLite baru (mis. tabel `STRICT`); versi SQLite di Android 10 lebih lama dari desktop — versi tepatnya `BELUM DIVERIFIKASI`.
- Manifest dianggap input tak tepercaya: buka read-only, periksa `sqlite_master` hanya berisi objek yang diharapkan, tolak trigger/view.

### B8.9 Struktur manifest akhir

```sql
CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID;
-- format_version=1, min_reader_version=1, hash_algo=sha256,
-- partial_spec=BVP1, created_at, tool_version, source_label,
-- entry_count, root_hint (informasi saja)
CREATE TABLE entry(
  id        INTEGER PRIMARY KEY,
  size      INTEGER NOT NULL,                          -- wajib
  sha256    BLOB NOT NULL CHECK(length(sha256) = 32),  -- wajib (identitas)
  partial   BLOB NOT NULL CHECK(length(partial) = 16), -- wajib (Tahap 2)
  rel_path  TEXT NOT NULL,                             -- tampilan/log saja
  mtime_ms  INTEGER,                                   -- informasi saja
  mime      TEXT
);
CREATE INDEX entry_size_partial ON entry(size, partial);
CREATE INDEX entry_sha ON entry(sha256);
CREATE TABLE errors(rel_path TEXT NOT NULL, reason TEXT NOT NULL);
```

- **Field wajib untuk pencocokan:** `size`, `sha256`, `partial`. Tidak ada yang bergantung pada path atau nama, jadi rename dan pindah berkali-kali tidak berpengaruh.
- **Versioning:** `format_version` naik untuk perubahan apa pun; `min_reader_version` naik hanya untuk perubahan yang merusak kompatibilitas. App menolak manifest bila `min_reader_version` > yang didukung, dengan pesan “perbarui app”.
- Kolom tambahan boleh ditambah tanpa menaikkan `min_reader_version`.
- Jika `partial_spec` tidak dikenal: lewati Tahap 2, langsung SHA-256 penuh untuk file yang ukurannya cocok (lambat tapi tetap benar).
- Jika `hash_algo` tidak dikenal: tolak manifest.

**Skrip referensi Python (stdlib saja) untuk eksperimen MVP \[BUKTI\]:** diuji 16 Des 2026 pada file 1, 16.383, 49.152, 49.153, dan 5.000.000 byte. `PRAGMA integrity_check` = ok; salinan yang di-rename menghasilkan PF identik; file 0 byte masuk tabel `errors`. Tool Rust nanti wajib menghasilkan byte manifest yang setara untuk vektor uji yang sama.

```python
#!/usr/bin/env python3
# Pakai: python3 bv_ref.py FOLDER_BACKUP manifest.bvm
import hashlib, os, sqlite3, struct, sys, time
C = 16384

def fingerprints(path):
    size = os.path.getsize(path)
    full = hashlib.sha256()
    with open(path, "rb") as f:
        if size <= 3 * C:
            data = f.read(); full.update(data)
            pf = hashlib.sha256(b"BVP1" + struct.pack("<Q", size) + data).digest()[:16]
            return size, full.digest(), pf
        pf = hashlib.sha256(b"BVP1" + struct.pack("<Q", size))
        for off in (0, (size // 2 // 4096) * 4096, size - C):
            f.seek(off); pf.update(f.read(C))
        f.seek(0)
        while chunk := f.read(1 << 20):
            full.update(chunk)
    return size, full.digest(), pf.digest()[:16]

def main(root, out):
    if os.path.exists(out): os.remove(out)
    db = sqlite3.connect(out)
    db.executescript("""PRAGMA journal_mode=DELETE; PRAGMA page_size=4096;
    CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID;
    CREATE TABLE entry(id INTEGER PRIMARY KEY, size INTEGER NOT NULL,
      sha256 BLOB NOT NULL CHECK(length(sha256)=32),
      partial BLOB NOT NULL CHECK(length(partial)=16),
      rel_path TEXT NOT NULL, mtime_ms INTEGER, mime TEXT);
    CREATE TABLE errors(rel_path TEXT NOT NULL, reason TEXT NOT NULL);""")
    n = 0
    for d, _, files in os.walk(root, followlinks=False):
        for name in files:
            p = os.path.join(d, name)
            rel = os.path.relpath(p, root).replace(os.sep, "/")
            try:
                if os.path.islink(p) or os.path.getsize(p) == 0:
                    db.execute("INSERT INTO errors VALUES(?,?)", (rel, "symlink/0 byte")); continue
                s, h, pf = fingerprints(p)
                db.execute("INSERT INTO entry(size,sha256,partial,rel_path,mtime_ms) VALUES(?,?,?,?,?)",
                           (s, h, pf, rel, int(os.path.getmtime(p) * 1000))); n += 1
            except OSError as e:
                db.execute("INSERT INTO errors VALUES(?,?)", (rel, str(e)))
    meta = {"format_version": "1", "min_reader_version": "1", "hash_algo": "sha256",
            "partial_spec": "BVP1", "tool_version": "ref-py-1",
            "created_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
            "source_label": os.path.basename(os.path.abspath(root)), "entry_count": str(n)}
    db.executemany("INSERT INTO meta VALUES(?,?)", meta.items())
    db.executescript("CREATE INDEX entry_size_partial ON entry(size, partial);"
                     "CREATE INDEX entry_sha ON entry(sha256);")
    db.commit(); db.execute("VACUUM"); db.close()
    print(f"{n} entri -> {out}")

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
```

### B8.10 Performa Compose di perangkat low-end

Target di Realme X (dari B7): **cold startup TTID ≤ 700 ms, TTFD ≤ 1.200 ms; ≤ 1% frame jank saat scroll.**

- `LazyColumn(items, key = { it.id }, contentType = { it.kind })` — kunci stabil `Long` dari Room, bukan indeks.
- Model UI `@Immutable data class`; koleksi memakai `kotlinx.collections.immutable.ImmutableList` atau Paging (`LazyPagingItems`).
- Tidak ada alokasi di composable: format ukuran (`"1,2 GB"`) dan tanggal dihitung di ViewModel/mapper, bukan di `Text()`.
- `derivedStateOf` untuk state turunan scroll (mis. tombol “kembali ke atas”), `remember` untuk lambda yang dibuat ulang.
- Progres scan diperbarui maksimal 4 kali/detik (`conflate()` + `sample(250)`), bukan per file.
- Thumbnail hanya di layar konfirmasi, via `ContentResolver.loadThumbnail` (API 29) ukuran 96 px, tanpa library gambar.
- Aktifkan Compose compiler metrics/reports (`reportsDestination`, `metricsDestination`) di CI; target **0 composable non-skippable** di layar daftar.
- Strong skipping mode aktif (default di Compose compiler terbaru — `BELUM DIVERIFIKASI` untuk versi yang dipakai).
- **Baseline Profile** via modul `:baselineprofile` (`BaselineProfileRule`): jalur startup → layar ringkasan → scroll 5.000 baris hasil → buka layar konfirmasi. Ditambah Startup Profile untuk DEX layout.
- `ProfileInstaller` disertakan agar profil terpasang juga pada sideload.

### B8.11 Ukuran aplikasi

Target: **unduhan ≤ 5 MB, terpasang ≤ 15 MB.** Tidak ada library native di MVP, jadi tidak ada split ABI.

- R8 full mode + `isMinifyEnabled = true` + `isShrinkResources = true`.
- Batasi locale (`id`, `en`) lewat `androidResources.localeFilters` (nama properti tergantung versi AGP — `BELUM DIVERIFIKASI`).
- Tidak memakai: `material-icons-extended` (salin hanya ikon yang dipakai sebagai vector), Coil/Glide, Gson/Moshi, Firebase, Play Services, Accompanist, OkHttp di MVP.
- Rilis sebagai AAB (split density/bahasa otomatis).
- CI memeriksa ukuran dengan `apkanalyzer`; build gagal jika naik > 300 KB tanpa justifikasi.
- Estimasi **\[ASUMSI\]**: Compose + Material3 + Room + WorkManager + Hilt setelah R8 ≈ 3–4,5 MB unduhan.

## B9. Ketahanan dan kasus tepi

| # | Kasus | Perilaku | Status hasil |
| --- | --- | --- | --- |
| 1 | File di-rename di HP | Hash sama; nama diabaikan | `VERIFIED` |
| 2 | File di-rename/dipindah berkali-kali di laptop | Manifest dibuat ulang; `rel_path` hanya info | `VERIFIED` |
| 3 | Ekstensi diubah (`.jpg` → `.dat`) | Isi sama → cocok; UI menampilkan nama di laptop | `VERIFIED` |
| 4 | Duplikat di HP (2 salinan isi sama) | Keduanya cocok ke entri yang sama; info “duplikat lokal”; opsi “sisakan 1 salinan di HP” | `VERIFIED` (keduanya) |
| 5 | Duplikat di laptop | Banyak entri hash sama; cukup satu | `VERIFIED` |
| 6 | File diedit setelah backup | Ukuran atau PF/hash beda; jika path relatif sama → label “versi berbeda di backup” | `MISMATCH` |
| 7 | Backup terpotong (copy gagal di tengah) | Manifest dari disk tujuan: ukuran lebih kecil atau tail beda → tidak cocok | `NOT_IN_MANIFEST` |
| 8 | File sedang ditulis/dipakai | `(size, mtime)` berubah selama hash; file < 2 menit ditunda | `CHANGED_SINCE_HASH`, coba ulang 3× |
| 9 | Folder tak terjangkau izin (`Android/data`, root `Download/` di API 30+) atau izin dicabut | Cek `ContentResolver.persistedUriPermissions` setiap mulai; minta grant ulang | `UNREADABLE` |
| 10 | File > 2 GB (video 4K) | Offset `Long`, `FileChannel` posisional; 4 GB ≈ 26 dtk pada 160 MB/s; jika disk backup FAT32, file > 4 GB tidak bisa ada di backup | Normal / `NOT_IN_MANIFEST` |
| 11 | File sudah dihapus di laptop tapi masih di manifest (manifest basi) | **Tidak bisa dideteksi dari HP.** Peringatan bila manifest > 7 hari; blokir hapus bila > 30 hari; anjuran buat manifest di hari yang sama | Peringatan |
| 12 | Manifest versi format berbeda | Aturan `min_reader_version` (B8.9); `partial_spec` asing → jalur lambat | Tolak / jalur lambat |
| 13 | Manifest dibuat dari HP sendiri (folder MTP/gvfs di laptop) | Tool laptop mendeteksi path MTP (mis. `gvfs/mtp:`) dan menolak | Ditolak di laptop |
| 14 | File placeholder cloud di laptop (OneDrive Files On-Demand) | Tool mendeteksi atribut offline dan mencatat sebagai error, bukan diunduh diam-diam — detail API Windows `BELUM DIVERIFIKASI` | Tidak masuk manifest |
| 15 | Dua file ukuran + PF sama, isi beda | Tertangkap di Tahap 3 | `MISMATCH` |
| 16 | SD card / USB OTG dicabut saat scan | Error baca; checkpoint memungkinkan lanjut | `UNREADABLE` |
| 17 | File dikompres ulang (WhatsApp, HEIC→JPEG) | Byte beda; petunjuk “backup format asli” | `NOT_IN_MANIFEST` |

## B10. UX dan keselamatan penghapusan

### B10.1 Prinsip

- **Tidak ada penghapusan otomatis atau terjadwal**, di versi mana pun.
- Default: tidak ada file terpilih. Pengguna memilih folder atau grup secara eksplisit.
- Konfirmasi berlapis:
  1. Pilih set (per folder / semua `VERIFIED`).
  2. Tahap 3 berjalan untuk set itu; yang gagal dikeluarkan otomatis.
  3. Layar tinjauan: jumlah file, total GB, nama + umur manifest, metode (trash/permanen), 6 thumbnail contoh, tautan ke daftar lengkap.
  4. Permanen: ketik `HAPUS` atau tahan tombol 2 detik. Trash (API 30+): dialog sistem.

### B10.2 Kriteria “aman dihapus” (semua wajib terpenuhi)

1. SHA-256 penuh dihitung di perangkat **dalam sesi hapus ini** (≤ 24 jam).
2. Pasangan `(size, sha256)` ada di manifest aktif yang lolos validasi.
3. `size` dan `last_modified` dicek ulang tepat sebelum aksi hapus dan tidak berubah.
4. Manifest berumur ≤ 30 hari (8–30 hari: peringatan kuning).
5. File tidak terkena aturan pengecualian.

### B10.3 Aturan pengecualian bawaan

- `Android/data`, `Android/obb` (memang tak terjangkau SAF) dan `Android/media/*` default dikecualikan kecuali dipilih eksplisit.
- Folder tersembunyi (`.thumbnails`, `.trashed-*`, folder diawali titik).
- File berumur < N hari ditandai, bukan dikecualikan (default **N = 30**, bisa 0–90) berdasarkan `last_modified`.
- File 0 byte.
- Daftar folder pengecualian buatan pengguna (DataStore).

**Tujuan aturan N hari:** bukan menjamin backup (itu tugas hash), tetapi melindungi file yang masih aktif dipakai, misalnya foto bulan ini. Default **30 hari**. File baru yang sudah `VERIFIED` **tetap bisa dihapus**, tetapi tampil di grup terpisah “Sudah terbackup, masih baru (< 30 hari)” dengan label kuning. File ini tidak ikut terpilih saat pengguna memilih “Semua siap dihapus”, dan layar konfirmasi menyebut jumlahnya secara terpisah.

**Tujuan batas umur manifest:** manifest adalah foto keadaan disk laptop pada saat dibuat. Jika setelah itu file di laptop dihapus, dipindah ke disk lain, atau disk rusak, HP tidak bisa mengetahuinya. Makin tua manifest, makin besar kemungkinan isinya tidak lagi sesuai kenyataan. Aturan: peringatan setelah 7 hari, blokir hapus setelah 30 hari; membuat manifest baru cukup menjalankan ulang tool.

### B10.4 Tampilan hasil

- Kartu ringkasan: **Aman dihapus** (file, GB) · **Kemungkinan cocok, belum diverifikasi penuh** (file, GB) · **Belum aman** (file, GB).
- Daftar per folder, diurutkan menurun berdasarkan GB yang bisa dibebaskan.
- Tab “Belum aman” dikelompokkan per alasan (B6 FR-26), dengan ekspor daftar.

Kartu ringkasan dipisah menjadi empat: **Siap dihapus** (hijau) · **Sudah terbackup, masih baru < 30 hari** (kuning, bisa dihapus dengan pilihan eksplisit) · **Kemungkinan cocok, belum diverifikasi penuh** · **Belum aman**.

### B10.5 Undo / trash

Keputusan: **penghapusan permanen diizinkan di MVP, dan default-nya masuk sampah dulu.** Android 10 tidak punya trash sistem, jadi flavor `personal` memakai folder sampah milik app.

| Mekanisme | API | Batch | Bisa dibatalkan | Dipakai di | Catatan |
| --- | --- | --- | --- | --- | --- |
| **Sampah app** (`File.renameTo()` ke `/sdcard/.BackupVerifier-Sampah/<batch>/`) | 29+ | Ya | Ya (pulihkan ke path asal dari `deletion_log`) | `personal`, **default** | Instan (satu volume), tapi ruang baru bebas setelah sampah dikosongkan. Folder tersembunyi berisi .nomedia agar galeri tidak menampilkannya; isinya dilihat, dipulihkan, dan dikosongkan dari layar Sampah di app. Dikosongkan manual saja, tanpa hapus otomatis |
| `File.delete()` | 29+ | Ya | Tidak | `personal`, opsi “hapus permanen” | Konfirmasi ketik `HAPUS` |
| `MediaStore.createTrashRequest()` | 30+ | Ya, satu dialog sistem | Ya; item trash dihapus setelah periode yang ditentukan sistem \[TERVERIFIKASI\] | `personal` di API 30+ (media), `play` jika URI MediaStore tersedia | Tidak tersedia di Realme X |
| `MediaStore.createDeleteRequest()` | 30+ | Ya, satu dialog | Tidak | Tidak dipakai | Trash lebih aman |
| `RecoverableSecurityException` | 29 | Tidak: persetujuan per item \[TERVERIFIKASI\] | Tidak | Tidak dipakai | Tidak praktis untuk ratusan file |
| `DocumentsContract.deleteDocument()` | 29+ | Ya, tanpa dialog | Tidak | `play` | Ditambah folder sampah via `DocumentsContract.moveDocument()` di dalam tree (dukungan provider `BELUM DIVERIFIKASI`) |

Konversi URI SAF ke MediaStore (`MediaStore.getMediaUri()`) untuk trash tidak dipakai, karena laporan CommonsWare menyebut URI hasil konversi tidak bekerja untuk request batch.

## B11. Metrik keberhasilan

| Metrik | Target | Cara ukur |
| --- | --- | --- |
| Waktu impor manifest → penghapusan pertama berhasil | Median ≤ 10 menit | Event lokal; beta tester opt-in |
| Storage dibebaskan per pengguna aktif | Median ≥ 5 GB / 30 hari | Agregat dari `deletion_log` (opt-in) |
| File terverifikasi per sesi | Median ≥ 2.000 | `scan_session` |
| **False-positive “aman dihapus”** | **0** di uji internal ≥ 1.000.000 operasi; produksi **< 1 per 1.000.000 file dihapus** | Uji properti/fuzz; `bv audit deletion_log.csv` di laptop memeriksa setiap SHA-256 yang dihapus ada di backup; laporan pengguna |
| Retensi | ≥ 30% pengguna melakukan ≥ 2 sesi pembersihan dalam 60 hari | Play Console + opt-in |
| Kualitas | Crash-free ≥ 99,5%; ANR di bawah ambang “bad behavior” Play (± 0,47% — `BELUM DIVERIFIKASI`) | Android vitals |

Tanpa SDK analytics pihak ketiga (non-tujuan). Metrik produksi berasal dari Play Console dan data opt-in tanpa nama file.

## B12. Risiko dan mitigasi

| Risiko | Kategori | Dampak | Probabilitas | Mitigasi |
| --- | --- | --- | --- | --- |
| File terhapus padahal tidak ada di backup | Teknis | Kritis | Rendah | Hash penuh ulang sebelum hapus, cek size/mtime ulang, trash, log, uji properti |
| Manifest basi (disk backup berubah setelah manifest dibuat) | Perilaku | Tinggi | Sedang | Peringatan umur, blokir > 30 hari, `bv audit` |
| Deklarasi All Files Access ditolak | Kebijakan | Tinggi | Tinggi | Tidak dipakai di Play; SAF; flavor sideload |
| Kebijakan Photo & Video menolak `READ_MEDIA_*` | Kebijakan | Sedang | Sedang–tinggi | Tidak dipakai di MVP |
| Deklarasi FGS `dataSync` dipertanyakan | Kebijakan | Sedang | Rendah–sedang | Justifikasi “memproses file lokal pilihan pengguna”; fallback scan hanya saat app terbuka |
| Pengguna tidak mau pakai tool laptop | Perilaku | Tinggi | Sedang–tinggi | Single binary, drag-and-drop, GUI di V1, panduan bergambar |
| Enumerasi SAF jauh lebih lambat dari asumsi | Teknis | Sedang | Sedang | Query per direktori dengan proyeksi minimal, paralel 2, ukur di minggu pertama |
| SD710 tanpa instruksi SHA2 → hash lambat | Teknis | Sedang | Rendah–sedang | Microbenchmark awal; BLAKE3 JNI sebagai cadangan |
| Throttling termal / pembatasan latar OEM | Teknis | Sedang | Sedang | Listener termal, checkpoint, WorkManager + FGS |
| Spesifikasi perangkat acuan berbeda dari asumsi | Proses | Sedang | Sedang | Verifikasi spesifikasi + benchmark perangkat fisik sebelum menetapkan target final |
| Manifest berbahaya (SQLite dimanipulasi) | Keamanan | Sedang | Rendah | Read-only, cek `sqlite_master`, tolak trigger/view, batas ukuran 200 MB |

## B13. Rencana pengujian

### B13.1 Unit test (JVM, `:core:hashing`, `:core:data`)

- **Vektor emas bersama tool laptop:** file 0, 1, 16.383, 16.384, 16.385, 49.151, 49.152, 49.153 byte, 2³¹+1 byte dan 5 GB (sparse) → PF dan SHA-256 harus identik di Kotlin dan CLI.
- Offset PF: `mid` selalu kelipatan 4096; `tail` tidak tumpang-tindih salah pada batas 3C.
- **Property-based** (mis. Kotest property): konten acak + ubah 1 byte di posisi acak → tidak pernah `VERIFIED`; rename/pindah acak → selalu `VERIFIED`. Target 1.000.000 iterasi di CI malam.
- Mesin status: transisi ilegal (`NOT_IN_MANIFEST` → hapus) ditolak.
- Validasi manifest: SQLite korup, panjang hash salah, `min_reader_version` tinggi, ada trigger → ditolak.

### B13.2 Instrumentation test

- Alur hapus end-to-end di emulator: buat file, generate manifest, pilih tree via UI Automator di DocumentsUI, hapus, cek `deletion_log`.
- Dialog `createTrashRequest`: UI Automator klik izinkan/tolak; tolak → log `FAILED`, file utuh.
- File diubah antara Tahap 3 dan hapus → dilewati (`SKIPPED_CHANGED`).
- Proses dimatikan (`adb shell am kill`) saat scan dan saat hapus → lanjut dari checkpoint, rekonsiliasi log `PENDING`.
- Izin tree dicabut → status `UNREADABLE` + prompt grant ulang.

### B13.3 Macrobenchmark

- `StartupTimingMetric`, cold, `CompilationMode.None()` vs `CompilationMode.Partial(BaselineProfileMode.Require)` → target TTID ≤ 700 ms.
- `FrameTimingMetric` scroll 5.000 baris hasil → ≤ 1% frame > 16,7 ms.
- `TraceSectionMetric` untuk bagian `scan.enumerate`, `scan.partial`, `verify.full` dengan dataset 50.000 file / 64 GB yang dibuat skrip `adb push`.
- Microbenchmark (`androidx.benchmark`) untuk `MessageDigest` SHA-256 di buffer RAM → dasar keputusan B8.4.
- Pengukuran baterai/suhu: Battery Historian + `dumpsys batterystats` untuk run verifikasi penuh.

### B13.4 Matriks perangkat dan versi

| API | Perangkat | Fokus |
| --- | --- | --- |
| 29 (Android 10) | **Realme X fisik** (versi OS terakhirnya Android 10) | Flavor `personal`: legacy storage, sampah app, performa acuan, termal, baterai |
| 30 (Android 11) | Emulator | `MANAGE_EXTERNAL_STORAGE`, FUSE, `createTrashRequest`, batasan SAF tree |
| 33 (Android 13) | Emulator (+ perangkat fisik kelas bawah bila ada) | `POST_NOTIFICATIONS` |
| 34 (Android 14) | Emulator | Tipe FGS wajib |
| 35–36 | Emulator Pixel | Batas `dataSync` 6 jam, perilaku `targetSdk 36` |

Performa API 30+ di emulator tidak mewakili perangkat low-end; angka performa resmi hanya dari Realme X.

## B14. Roadmap berfase

| Fase | Isi | Sengaja ditunda | Effort relatif |
| --- | --- | --- | --- |
| **MVP (pribadi)** | Flavor `personal` sideload; scan seluruh storage bawaan; manifest dari skrip Python referensi; impor manifest via file; staged hashing 3 tahap; hasil per folder; sampah app + hapus permanen; log + ekspor CSV; checkpoint; benchmark di Realme X | Tool Rust, SAF, rilis Play, transfer WiFi, SD card/OTG | 80 \[ASUMSI\] |
| **V1 (rilis Play)** | Tool laptop Rust (`bv scan`, `bv audit`); flavor `play` dengan SAF per folder; Baseline Profile + Macrobenchmark lengkap; QR + WiFi lokal; multi-manifest; GUI desktop sederhana | Enumerasi MediaStore, SD card/OTG | 80 |
| **V2** | SD card dan USB OTG; inkremental via `MediaStore.getGeneration()` (API 30+); BLAKE3 jika benchmark mengharuskan; eksplorasi transfer terverifikasi via LAN | Cloud, pencocokan perseptual, hapus otomatis | 90 |

## B15. Keputusan dan pertanyaan tersisa

### B15.1 Keputusan (16 Des 2026)

| # | Topik | Keputusan |
| --- | --- | --- |
| 1 | Verifikasi fakta | Selesai 16 Des 2026; hasil di bagian 0.1. Sisa: instruksi SHA2 dan throughput UFS Realme X (diukur di perangkat) |
| 2 | Perangkat acuan | Realme X fisik tersedia; Android 10 (API 29) |
| 3 | Tool laptop | Eksperimen awal: skrip Python referensi (B8.9). Produk: **Rust**. Code signing ditunda sampai rilis publik |
| 4 | Pengecualian file baru | N = 30 hari; file baru tetap bisa dihapus tetapi ditandai terpisah dari yang siap dihapus (B10.3) |
| 5 | Umur manifest | Peringatan > 7 hari, blokir hapus > 30 hari (B10.3) |
| 6 | Penghapusan | Permanen diizinkan di MVP; default masuk sampah app dulu (B10.5) |
| 7 | Verifikasi penuh | Boleh tanpa mengisi daya; hanya `BatteryNotLow` + termal (B8.5) |
| 8 | Format `sha256sum` alternatif | **Tidak didukung.** Hanya berguna untuk mengimpor hasil tool lain; karena tool dibuat sendiri, satu format SQLite cukup |
| 9 | Model bisnis | Gratis. MVP untuk pemakaian pribadi dengan scan seluruh storage; rilis publik per folder (SAF) |
| 10 | SD card / USB OTG | V2; MVP hanya storage bawaan (Realme X tidak punya slot kartu) |

### B15.2 Keputusan tambahan (16 Des 2026)

| # | Topik | Keputusan |
| --- | --- | --- |
| 11 | Lokasi folder sampah | Tersembunyi: `/sdcard/.BackupVerifier-Sampah/` + file `.nomedia`; isi hanya ditampilkan di layar Sampah app |
| 12 | Pengosongan sampah | Manual saja; tidak ada hapus otomatis atau notifikasi berkala |
| 13 | File baru (< 30 hari) | Tetap bisa dihapus, tetapi ditandai dan dipisah dari grup “Siap dihapus” |

Catatan implementasi sampah: setelah `File.renameTo()`, panggil `MediaScannerConnection.scanFile()` untuk path lama agar entri galeri yang basi hilang.

### B15.3 Hasil riset komunitas

**1. Instruksi `sha2` di Snapdragon 710: kemungkinan besar ada, tetapi tidak ada log publik khusus SD710.**

- Log `/proc/cpuinfo` Snapdragon lain (Galaxy S8 dan S9 versi US) menampilkan `aes pmull sha1 sha2` di semua core ([cpuinfo S9](https://android.googlesource.com/platform/external/cpuinfo/+/f90cd4930f62c199c55d9fda5fe81c0d0a796abb/test/cpuinfo/galaxy-s9-us.armeabi.log)).
- Core besar SD710 berbasis Cortex-A75 ([WikiChip](https://en.wikichip.org/wiki/710)).
- Keputusan: **tidak memblokir.** `MessageDigest` (BoringSSL) otomatis memakai instruksi ini jika ada. Microbenchmark hash di hari pertama sudah cukup sebagai bukti.

**2. `requestLegacyExternalStorage` di Android 10 dengan `targetSdk 36`: menurut sumber Google dan komunitas, tetap berlaku.**

- Artikel Android Developers “Scope Storage Myths”: flag ini tetap bekerja di perangkat Android 10 setelah target dinaikkan ke Android 11 ([Medium](https://medium.com/androiddevelopers/scope-storage-myths-ca6a97d7ff37)).
- CommonsWare: rilis final Android 10 menghormati flag ini terlepas dari `targetSdkVersion` ([CommonsWare](https://commonsware.com/R/pages/chap-scoped-002)).
- Ada satu laporan yang bertentangan (Redmi 8, Android 10, target 30), tetapi tidak jelas apakah flag dipasang ([forum B4X](https://www.b4x.com/android/forum/threads/solved-bug-in-my-application-on-the-same-device-if-i-change-only-targetsdk.137160/)). Belum ada laporan khusus Realme UI.
- Pengaman di kode: cek `Environment.isExternalStorageLegacy()` (API 29) saat startup. Jika `false`, tampilkan peringatan dan gunakan SAF dengan root storage (di Android 10 root masih bisa dipilih).
