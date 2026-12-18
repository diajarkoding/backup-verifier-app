# UI/UX Plan — Backup Verifier (Android)

> Versi 1.0 · 17 Des 2026 · Sumber: `prd-backup-verifier.md` (B5 alur, B6 FR, B10 keselamatan) + `prompt-eksekusi-mpv.md` §4.11 (8 layar MVP).
> Cakupan: **flavor `personal` (MVP)**. Perbedaan flavor `play` (SAF) dicatat di §6.
> Token warna/tipografi/komponen mengacu ke `DESIGN_SYSTEM.md`. Mockup PNG 1080×2340 (360×780 dp @3x, layar Realme X) ada di `mockups/`.
> Detail yang tidak dinyatakan eksplisit di PRD diberi label **`[ASUMSI UX]`**.

---

## 1. Arsitektur informasi

### 1.1 Struktur navigasi

- **4 tujuan top-level** di `NavigationBar`: **Ringkasan** (start) · **Manifest** · **Sampah** · **Riwayat**. `[ASUMSI UX]` — PRD menyebut 8 layar tanpa menentukan navigasi; Sampah & Riwayat dijadikan top-level karena pengguna kembali ke sana di luar alur hapus (pulihkan, audit, ekspor).
- **Pengaturan** dibuka dari ikon gear di TopAppBar Ringkasan (bukan tab, jarang dipakai).
- **Alur linier** (tanpa NavigationBar, tombol back aktif): Onboarding → Scan → Daftar folder → Verifikasi penuh → Tinjau → (Sheet permanen) → Hasil.
- **Gate startup:** izin belum ada → Onboarding; `isExternalStorageLegacy() == false` di API 29 → layar Blokir (tidak bisa dilewati).

### 1.2 Navigation graph

```mermaid
flowchart TD
  start((Start)) --> gate{Izin akses file?}
  gate -- belum --> S01[01 Onboarding &amp; izin]
  S01 --> legacy
  gate -- sudah --> legacy{API 29: isExternalStorageLegacy?}
  legacy -- false --> S02[02 Blokir: mode storage lama tidak aktif]
  legacy -- true / API 30+ --> hasM{Ada manifest aktif?}
  hasM -- tidak --> S03[03 Manifest / impor]
  hasM -- ya --> S06[06 Ringkasan]

  subgraph TOP[NavigationBar]
    S06
    S03
    S14[14 Sampah]
    S15[15 Riwayat]
  end

  S03 -- ACTION_OPEN_DOCUMENT --> val{Validasi FR-07}
  val -- gagal --> S04[04 Dialog: manifest ditolak]
  S04 --> S03
  val -- ok --> S05[05 Scan Tahap 1+2]
  S06 -- ikon refresh --> S05
  S05 -- selesai --> S06
  S06 -- umur > 30 hari --> S17[17 Ringkasan: hapus diblokir]
  S17 -- impor manifest baru --> S03
  S06 -- kartu Belum aman --> S08[08 Belum aman]
  S06 -- FAB verifikasi penuh --> S10
  S06 -- baris folder --> S07[07 Daftar file per folder + seleksi]
  S07 -- ketuk file --> S09[09 Detail file &amp; bukti hash]
  S08 -- ketuk file --> S09
  S07 -- Verifikasi &amp; tinjau --> S10[10 Verifikasi penuh Tahap 3]
  S10 -- selesai --> S11[11 Tinjau sebelum hapus]
  S11 -- Pindah ke Sampah --> S13[13 Hasil]
  S11 -- pilih Hapus permanen --> S12[12 Sheet: ketik HAPUS]
  S12 -- HAPUS valid --> S13
  S12 -- batal --> S11
  S13 --> S06
  S13 -- Buka Sampah --> S14
  S06 -- gear --> S16[16 Pengaturan]
  S15 -- ekspor CSV --> csv[(ACTION_CREATE_DOCUMENT)]
  S08 -- ekspor CSV --> csv
```

### 1.3 Pemetaan ke alur PRD B5

| Langkah PRD B5 | Screen |
|---|---|
| E. Salin ke HP, impor via `ACTION_OPEN_DOCUMENT` | 03 |
| F. Validasi → F1 tolak + alasan | 04 |
| G. Pilih folder (flavor `play`) / root storage (flavor `personal`) | 01 (izin) · `play`: picker SAF di 03→05 `[V1]` |
| H–I. Tahap 1 enumerasi + Tahap 2 PF | 05 |
| J. Hasil sementara | 05 (live) → 06 |
| K. Pengguna pilih set | 06 → 07 |
| L. Tahap 3 SHA-256 penuh; L1 MISMATCH dikeluarkan | 10 |
| M. Layar konfirmasi (jumlah, GB, contoh, metode) | 11 (+12 untuk permanen) |
| N–P. Trash / delete | 11/12 → aksi di ViewModel |
| Q. Verifikasi pasca-hapus | 13 |
| R. `deletion_log` + ringkasan terbebas | 13, 15 |

---

## 2. Inventaris screen & pemetaan PRD

| ID | Nama screen | Tujuan | Fitur PRD terkait | Mockup |
|---|---|---|---|---|
| 01 | Onboarding & izin storage | Minta akses semua file (wajib) + notifikasi (opsional), jelaskan sifat offline | 4.2, 4.11-1, B8.1, US3 | `mockups/01_onboarding_permission.png` |
| 02 | Blokir: legacy storage | Hentikan scan/hapus bila `isExternalStorageLegacy()=false` | 4.2 pengaman startup, B15.3-2 | `mockups/02_legacy_storage_blocked.png` |
| 03 | Manifest / Impor manifest | Impor `.bvm`, tampilkan label, tanggal, umur, entri; panduan membuat manifest | FR-04, FR-06–08, 4.11-2, US1, US2 | `mockups/03_manifest_import.png` |
| 04 | Dialog manifest ditolak | Tampilkan hasil validasi per aturan & alasan gagal | FR-07, 4.5 validasi 1–5, B9-12 | `mockups/04_manifest_import_error.png` |
| 05 | Proses scan & progres hash | Progres Tahap 1+2: file, GB, MB/s, termal, jeda/lanjut, hasil sementara | FR-10a, FR-11–13, B8.5, 4.11-3, US11 | `mockups/05_scan_progress.png` |
| 06 | Ringkasan (Dashboard) | 4 kartu ringkasan + daftar per folder urut GB terbesar, umur manifest | B10.4, 4.11-4, US5, FR-17 | `mockups/06_dashboard_summary.png` |
| 07 | Daftar aman dihapus per folder | Pilih file/grup secara eksplisit; grup "masih baru" terpisah | B10.1-1, B10.3, 4.10, US5, US7 | `mockups/07_folder_safe_list.png` |
| 08 | Belum aman (belum terverifikasi) | Daftar per alasan + ekspor CSV untuk backup ulang | FR-26–28, 4.11-5, US10 | `mockups/08_not_verified_list.png` |
| 09 | Detail file & bukti hash | Bukti 3 tahap, SHA-256, PF, path HP vs path backup | FR-15, B8.2, B8.3, US4 | `mockups/09_file_detail_hash.png` |
| 10 | Verifikasi penuh (Tahap 3) | Hash penuh untuk set terpilih; yang gagal dikeluarkan otomatis | FR-17–19, B10.1-2, US6 | `mockups/10_full_verify_progress.png` |
| 11 | Tinjau sebelum hapus | Konfirmasi lapis 3: jumlah, GB, manifest+umur, metode, 6 thumbnail, file baru | B10.1-3, FR-20a, 4.9, 4.10, 4.11-6, US7, US9 | `mockups/11_delete_review.png` |
| 12 | Sheet hapus permanen | Konfirmasi lapis 4: ketik `HAPUS` | B10.1-4, FR-20a, 4.9 | `mockups/12_delete_permanent_sheet.png` |
| 13 | Hasil penghapusan | Ringkasan OK / dilewati / gagal + verifikasi pasca-aksi + urungkan | FR-21, FR-22, 4.9 | `mockups/13_delete_result.png` |
| 14 | Sampah | Pulihkan & kosongkan manual per batch | B10.5, B15.2-11/12, 4.9, 4.11-7, US9 | `mockups/14_trash.png` |
| 15 | Riwayat / log penghapusan | Isi `deletion_log`, filter, ekspor CSV | FR-23–25, 4.11-8, US8 | `mockups/15_history_log.png` |
| 16 | Pengaturan | N hari (0–90), pengecualian, metode default, termal, tema, warna dinamis | B10.3, FR-14, B8.5, 4.10 | `mockups/16_settings.png` |
| 17 | Ringkasan — hapus diblokir (manifest > 30 hari) | State blokir umur manifest | B9-11, B10.2-4, 4.5 | `mockups/17_dashboard_manifest_blocked.png` |
| 18 | Ringkasan — Dark mode | Validasi token dark | Design System | `mockups/18_dashboard_dark.png` |

---

## 3. Bedah detail tiap screen

Konvensi: **Layout** (urutan atas→bawah) · **Komponen M3** · **Interaksi** · **States** (empty/loading/error) · **Safety UX**.

### 01 Onboarding & izin storage
- **Layout:** status bar → ikon shield 56dp (`primaryContainer`) → headline "Hapus file HP dengan bukti, bukan tebakan" → body offline → 2 kartu langkah bernomor → banner info Android 10/11+ → tombol "Lanjut" penuh + helper.
- **Komponen:** `Card` (surfaceContainerLow), `Button` filled "Izinkan akses", `OutlinedButton` "Izinkan notifikasi", `Button` disabled.
- **Interaksi:** API 29 → runtime `READ/WRITE_EXTERNAL_STORAGE`; API 30+ → `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`, saat kembali cek `isExternalStorageManager()` di `onResume`. Notifikasi `POST_NOTIFICATIONS` hanya API 33+ (kartu 2 disembunyikan di bawahnya `[ASUMSI UX]`).
- **States:** izin diberi → kartu 1 berubah jadi chip "Diizinkan" (`safe`) dan "Lanjut" aktif `[ASUMSI UX]`. Ditolak permanen → teks "Buka Pengaturan sistem".
- **Safety:** menegaskan `Android/`, folder titik tidak pernah disentuh (4.2).

### 02 Blokir: mode storage lama tidak aktif
- **Layout:** TopAppBar tanpa back → ikon error 64dp → headline → penjelasan → kartu diagnostik (SDK, `isExternalStorageLegacy`, model) → banner SAF V1 → "Salin info diagnostik" (tonal) + "Tutup app".
- **States:** layar terminal; tidak ada jalan ke scan/hapus. Ini error state paling keras.
- **Safety:** "Data Anda tidak diubah" — mencegah panik.

### 03 Manifest / Impor manifest
- **Layout:** `LargeTopAppBar` "Manifest" + subjudul → `ElevatedCard` manifest aktif (label, ukuran file, chip Valid, kv: Dibuat, Umur, Jumlah entri, Error di laptop) → bar umur 0–30 hari dengan penanda 7/30 → "Cara membuat manifest" 3 langkah (perintah `bv_ref.py` monospace) → `ExtendedFloatingActionButton` "Impor manifest baru" → NavigationBar.
- **Data:** label, `created_at`, `entry_count`, jumlah `errors` dibaca dari header manifest (FR-04; dibuat tool laptop FR-01–FR-05). Manifest disalin ke storage internal & dipakai via `ATTACH DATABASE`, tanpa parsing ke heap (FR-08).
- **Interaksi:** FAB → `ACTION_OPEN_DOCUMENT` (MIME `application/octet-stream`, `application/vnd.sqlite3`); juga menerima intent Share (FR-06). Setelah valid, otomatis tawarkan scan (Snackbar "Manifest diimpor · Mulai pindai") `[ASUMSI UX]`.
- **States:** *Empty* (pertama kali): kartu manifest diganti ilustrasi ikon laptop + teks "Belum ada manifest" dan FAB tetap `[ASUMSI UX]`. *Loading* validasi: `LinearProgressIndicator` indeterminate di kartu + teks "Memeriksa integritas…" (0,1–0,5 dtk, B8.8). *Error*: dialog 04. Satu manifest aktif di MVP (multi-manifest = V1, FR-09).
- **Safety:** warna umur (§3.2 Design System): hijau ≤ 7, amber 8–30, merah > 30.

### 04 Dialog manifest ditolak
- **Komponen:** `AlertDialog` dengan ikon `error`, checklist aturan (✓ hijau / ✗ merah), aksi "Detail teknis" & "Pilih file lain".
- **Pesan per aturan (4.5):** ukuran > 200 MB / bukan SQLite · `integrity_check` gagal · ada trigger/view · `min_reader_version > 1` → "Perbarui app" · `hash_algo ≠ sha256` · `entry_count` tidak cocok · panjang hash ≠ 32 byte. `partial_spec ≠ BVP1` **bukan** penolakan → Snackbar info "Pencocokan lebih lambat (tanpa sidik jari parsial)".
- **Safety:** manifest ditolak tidak pernah dipakai sebagian.

### 05 Proses scan & progres hash (Tahap 1+2)
- **Layout:** TopAppBar "Memindai storage" → `Card` filled: label tahap, persen `displaySmall` tnum, estimasi sisa, progress 8dp, direktori x/y + path aktif → grid 2×2 statistik (File diperiksa, Data dibaca, Kecepatan MB/s, Termal) → kartu "Hasil sementara" dengan chip status → catatan "Aman ditutup" → bottom bar Batalkan / Jeda.
- **Interaksi:** Jeda ↔ Lanjut (ikon pause/play). Batalkan → dialog konfirmasi ringan `[ASUMSI UX]`. Scan berjalan di `CoroutineWorker` + FGS `dataSync` dengan checkpoint per direktori, bisa dijeda/dilanjutkan dan bertahan saat proses dimatikan (FR-12); notifikasi menampilkan persen yang sama.
- **States:** *Loading awal* enumerasi (persen belum diketahui) → progress indeterminate + "Menghitung folder…". *Dijeda termal* (`MODERATE`): chip termal amber "Hangat — melambat"; `SEVERE`: kartu berubah jadi banner `unsafeContainer` "Dijeda: HP terlalu panas, lanjut otomatis" `[ASUMSI UX]`. *Baterai < 15%*: banner serupa. *Proses dimatikan*: saat dibuka ulang, layar langsung menampilkan progres dari checkpoint.
- **Performa:** update ≤ 4×/detik (`sample(250)`), angka diformat di mapper.

### 06 Ringkasan (Dashboard)
- **Layout:** LargeTopAppBar "Ringkasan" (aksi: refresh scan, pengaturan) → chip "Manifest 2 hari" + label & waktu scan → bar storage (terpakai vs bisa dibebaskan) → **4 kartu** 2×2: Siap dihapus (`safe`), Masih baru (`fresh`), Kemungkinan cocok (`pending`), Belum aman (`unsafe`) → "Siap dihapus per folder" urut GB menurun (`ListItem` + mini progress `safe`) → Extended FAB "Verifikasi penuh 3.115 file" → NavigationBar.
- **Interaksi:** kartu → daftar terfilter (Siap/Masih baru → 07, Belum aman → 08, Kemungkinan cocok → 10). Baris folder → 07. Refresh → 05 (inkremental, FR-13).
- **States:** *Empty* (manifest ada, belum scan): kartu diganti CTA "Pindai storage" `[ASUMSI UX]`. *0 siap dihapus*: teks "Belum ada file terbukti terbackup" + tautan ke Belum aman. *Manifest > 30 hari*: lihat 17. *Manifest 8–30 hari*: chip amber.
- **Safety:** tidak ada tombol hapus langsung di Ringkasan; hapus selalu lewat seleksi (07).

### 07 Daftar aman dihapus per folder (seleksi)
- **Layout:** Contextual TopAppBar (`surfaceContainerHigh`): close, "6.204 dipilih", nama folder → FilterChip (Siap dihapus, Masih baru, Foto, Video) → header grup "Semua siap dihapus" + checkbox tri-state + total → baris file (checkbox, thumbnail placeholder ikon, nama, chip status, bulan, ukuran) → header grup amber "Sudah terbackup, masih baru" (tidak dicentang) + helper → bottom bar "Verifikasi & tinjau · 11,9 GB".
- **Interaksi:** default **tidak ada yang terpilih** saat masuk dari Ringkasan; centang header grup memilih seluruh grup (B10.1-1). Mockup memperlihatkan state setelah pengguna mencentang "Semua siap dihapus". Ketuk baris → 09. Grup masih baru hanya terpilih per item/header grupnya sendiri (4.10).
- **States:** *Loading*: Paging 3 placeholder baris abu (tanpa shimmer animasi). *Empty* filter → teks "Tidak ada file di filter ini".
- **Performa:** `LazyColumn` + `LazyPagingItems`, `key = id`, `contentType = header|file`. **Tidak ada thumbnail asli di daftar** (B8.10) — ikon tipe file saja.

### 08 Belum aman
- **Layout:** TopAppBar + aksi ekspor → banner `unsafeContainer` (total + "tidak bisa dihapus dari app") → FilterChip alasan → grup alasan (lead ikon berwarna, judul, deskripsi, jumlah & GB) dengan contoh baris → bottom "Ekspor daftar ke CSV".
- **Status yang ditampilkan:** turunan `FileStatus` FR-16 (lihat Design System §3.1).
- **Alasan (FR-26):** Tidak ada di manifest (`unsafe`, + petunjuk "backup dengan format asli" untuk file WA/HEIC, B9-17) · Isi berbeda (`error`, label khusus **"Versi berbeda di backup"** bila path relatif sama, FR-28) · Berubah setelah hash (`pending`, retry 3×) · Tidak terbaca (`error`, lock).
- **Interaksi:** ekspor → `ACTION_CREATE_DOCUMENT` CSV path relatif (FR-27); Snackbar konfirmasi.
- **Safety:** tidak ada checkbox — file di layar ini tidak dapat dipilih untuk hapus.

### 09 Detail file & bukti hash
- **Layout:** header (thumbnail, nama, ukuran MB + byte, chip status) → kartu Lokasi (HP vs backup, catatan "path berbeda tidak masalah") → kartu Bukti hash: stepper Tahap 1/2/3 dengan PF 16 byte & SHA-256 32 byte monospace dikelompokkan per 4, tombol salin, waktu hash + masa berlaku 24 jam → kartu manifest & tanggal ubah.
- **States:** Tahap belum dijalankan = dot abu "Belum"; Tahap gagal = dot `error` + penjelasan. `VERIFIED` kedaluwarsa (> 24 jam / size-mtime berubah, FR-17) → chip `pending` "Perlu verifikasi ulang".
- **Aksesibilitas:** hash dibaca TalkBack sebagai "SHA-256, 64 karakter, ketuk dua kali untuk menyalin" (bukan dieja).

### 10 Verifikasi penuh (Tahap 3)
- **Layout:** penjelasan → kartu progres (GB dibaca / total, file x/y, MB/s, sisa) → kartu hasil langsung (Cocok / Isi berbeda — dikeluarkan / Berubah saat dihash) → termal & baterai → banner jeda otomatis → Batalkan / Jeda.
- **Interaksi:** selesai → otomatis ke 11. Dijalankan di foreground selama sesi hapus (tidak di worker yang sama dengan scan) `[ASUMSI UX]`; jika keluar app, progres tersimpan tapi aksi hapus tetap harus dikonfirmasi ulang.
- **Safety:** file `MISMATCH`/`CHANGED_SINCE_HASH` dikeluarkan otomatis (B10.1-2) dan **jumlahnya ditampilkan**, tidak disembunyikan.

### 11 Tinjau sebelum hapus (konfirmasi lapis 3)
- **Layout:** kartu `safeContainer` "Lolos verifikasi penuh · 6.198 file · 11,8 GB" + jumlah dikeluarkan → 6 thumbnail 96px (`ContentResolver.loadThumbnail`) → "Lihat daftar lengkap" → kartu kv: manifest, umur, **file masih baru: 0 ikut · 312 tidak dipilih** (4.10) → `SegmentedButton` Metode: **Pindah ke Sampah (default)** | Hapus permanen → helper → tombol "Pindahkan 6.198 file ke Sampah" + catatan cek ulang size/mtime.
- **Interaksi:** pilih "Hapus permanen" → tombol berubah jadi `OutlinedButton` error "Lanjut ke hapus permanen" → membuka 12 `[ASUMSI UX]`.
- **States:** manifest > 30 hari → tombol disabled + banner merah (tes F5-2). Manifest 8–30 hari → baris umur amber.
- **Safety:** tombol aksi utama tidak pernah memakai warna `error` untuk metode Sampah; label tombol menyebut jumlah file eksplisit.

### 12 Sheet hapus permanen (konfirmasi lapis 4)
- **Komponen:** `ModalBottomSheet` (`surfaceContainerLow`), ikon warning `error`, ringkasan jumlah & GB, kata "tidak bisa dibatalkan" berwarna `error`, banner saran memakai Sampah, `OutlinedTextField` "Ketik HAPUS", tombol `error` **disabled sampai input persis `HAPUS`**, `TextButton` "Batal, kembali ke Sampah".
- **Detail:** pembandingan case-sensitive, trim spasi; keyboard `KeyboardCapitalization.Characters`. PRD B10.1 juga menyebut "tahan 2 detik" — **tidak dipakai** di MVP karena prompt eksekusi 4.9 mewajibkan ketik `HAPUS`.
- **Safety:** sheet tidak bisa ditutup dengan swipe saat tombol aktif ditekan; tap scrim = batal.

### 13 Hasil penghapusan
- **Layout:** ikon sukses `safeContainer` → headline jumlah dipindah → penjelasan ruang bebas setelah Sampah dikosongkan → kartu outcome OK / Dilewati (`SKIPPED_CHANGED`) / Gagal + kalimat verifikasi pasca-aksi + batch ID → "Kembali ke Ringkasan" + "Buka Sampah" → Snackbar "URUNGKAN" (memulihkan batch ini).
- **States:** Gagal > 0 → kartu outcome menampilkan daftar alasan & tombol "Lihat di Riwayat". Hapus permanen → ikon delete, teks "11,8 GB dibebaskan", tanpa Snackbar urungkan.
- **Safety:** `deletion_log` sudah ditulis `PENDING` sebelum aksi; layar ini muncul setelah rekonsiliasi (FR-22).

### 14 Sampah
- **Layout:** LargeTopAppBar "Sampah" + subjudul total & "tidak dikosongkan otomatis" → banner lokasi `/sdcard/.BackupVerifier-Sampah/` (.nomedia) → kartu per batch (tanggal, folder, jumlah, GB, thumbnail, Pulihkan / Kosongkan) → tombol outlined error "Kosongkan semua Sampah" → NavigationBar.
- **Interaksi:** Pulihkan → kembalikan ke path asal dari `deletion_log` (method `RESTORE`); konflik nama di path asal → dialog "Ganti nama / Lewati" `[ASUMSI UX]`. Kosongkan → `AlertDialog` destruktif dengan jumlah & GB (tidak perlu ketik HAPUS karena file sudah terbukti di backup dan pengguna sudah melewati konfirmasi sebelumnya) `[ASUMSI UX]`.
- **States:** *Empty*: ikon delete + "Sampah kosong".
- **Safety:** tidak ada pengosongan otomatis/terjadwal (B15.2-12).

### 15 Riwayat / log penghapusan
- **Layout:** LargeTopAppBar + aksi ekspor → `SegmentedButton` filter (Semua/Sampah/Permanen/Gagal) → subheader bulan → baris batch (judul waktu+metode, folder·jumlah·batch ID, chip outcome, total GB) → Snackbar hasil ekspor.
- **Interaksi:** ketuk batch → daftar file batch dengan path saat itu, path di laptop, SHA-256, outcome (FR-23) `[ASUMSI UX: layar detail batch memakai pola list 07 tanpa checkbox]`. Ekspor → CSV via `ACTION_CREATE_DOCUMENT` (FR-24) — kolom sesuai `deletion_log`, cocok untuk `bv audit` (B11).
- **States:** *Empty*: "Belum ada penghapusan". Retensi ≥ 365 hari (FR-25).

### 16 Pengaturan
- **Isi:** Keselamatan (Slider N hari 0–90 default 30; Folder dikecualikan — bawaan terkunci + buatan pengguna; Metode hapus default) · Performa (Mode hemat panas; Notifikasi progres) · Tampilan (SegmentedButton tema; Switch warna dinamis **mati** default) · Tentang.
- **Safety:** pengecualian bawaan (`Android/`, folder titik, 0 byte) tampil dengan ikon gembok dan tidak bisa dihapus dari daftar. Mengubah N hari memicu hitung ulang grup (tanpa scan ulang) `[ASUMSI UX]`.

### 17 Ringkasan — hapus diblokir
- Banner `errorContainer` dengan ikon gembok "Manifest berumur 34 hari — hapus diblokir" + penjelasan basi + tautan "Impor manifest baru"; kartu ringkasan tetap informatif; bottom bar "Pilih file untuk dihapus" disabled. Dicek juga di repository (bukan hanya UI) — tes F5-2 & F5-6.

### 18 Ringkasan — Dark mode
- Sama dengan 06 memakai token dark; memastikan kartu status tetap terbaca (kontras ≥ 4.5:1 tercantum di Design System §3).

---

## 4. Safety UX — aturan pencegahan salah hapus

| # | Aturan | Sumber PRD | Di mana ditegakkan |
|---|---|---|---|
| S1 | Tidak ada hapus otomatis/terjadwal, di versi mana pun | B10.1, US15 Won't | Tidak ada UI penjadwalan sama sekali |
| S2 | Default tidak ada file terpilih | B10.1 | 07 masuk dengan 0 dipilih |
| S3 | Hanya `VERIFIED` dengan SHA-256 penuh di sesi yang sama (≤ 24 jam) | FR-18, B10.2-1, 4.9-1 | 10 wajib dilewati; repository menolak status lain |
| S4 | File yang gagal Tahap 3 dikeluarkan otomatis & ditampilkan | B10.1-2 | 10, 11 |
| S5 | Layar tinjauan: jumlah, GB, manifest + umur, metode, 6 thumbnail, daftar lengkap | B10.1-3 | 11 |
| S6 | Default metode = Sampah app; permanen butuh ketik `HAPUS` | FR-20a, 4.9 | 11, 12 |
| S7 | Cek ulang size + mtime tepat sebelum aksi; berubah → `SKIPPED_CHANGED` | FR-19, B10.2-3 | 11 (catatan), 13 (hasil) |
| S8 | Manifest > 7 hari peringatan, > 30 hari blokir | B9-11, B10.2-4 | 03, 06, 11, 17 |
| S9 | File masih baru (< N hari) tidak ikut "Semua siap dihapus", dihitung terpisah | B10.3, 4.10 | 06, 07, 11 |
| S10 | Pengecualian bawaan tidak pernah dipindai/dihapus | B10.3, 4.2 | 01, 16 |
| S11 | Log ditulis `PENDING` sebelum aksi; rekonsiliasi di startup | B8.6 | 13, 15 |
| S12 | Status selalu ditulis dengan kata + ikon, tidak hanya warna | WCAG 1.4.1 | Semua chip status |
| S13 | Warna `error` hanya untuk destruktif/error; tombol "aman" tidak merah | Design System P3 | 11–14 |
| S14 | "Terverifikasi" ≠ aman selamanya: umur manifest selalu terlihat + anjuran 3-2-1 | A3-5 | 03 (bar umur), 06 (chip) · teks 3-2-1 di 12 |

---

## 5. Aksesibilitas

- **Touch target ≥ 48dp:** IconButton 48dp; checkbox dibungkus area 48dp (`Modifier.minimumInteractiveComponentSize()`); baris list 56/72dp; tombol bawah 48dp.
- **Kontras:** semua pasangan teks lolos AA 4.5:1 (tabel Design System §2–3); teks disabled mengikuti spesifikasi M3 (38%) yang dikecualikan WCAG.
- **TalkBack labels** (contoh, teks id):
  - Kartu ringkasan: `"Siap dihapus, 21,6 gigabita, 12.480 file. Ketuk untuk melihat."` — `Modifier.semantics(mergeDescendants = true)`.
  - Chip status: label teks sudah cukup; ikon `contentDescription = null`.
  - Checkbox header grup: `"Pilih semua siap dihapus, 6.204 file, 11,9 gigabita"` + `stateDescription` "dipilih/tidak dipilih/sebagian".
  - Progres: `progressSemantics(value)` + `liveRegion = Polite`, diumumkan tiap 10% saja `[ASUMSI UX]` agar tidak membanjiri.
  - Field HAPUS: `"Ketik HAPUS dengan huruf kapital untuk mengonfirmasi hapus permanen"`; error state diumumkan.
  - Hash: deskripsi ringkas + aksi kustom "Salin hash".
- **Font scale 200%:** kartu ringkasan berubah dari grid 2×2 ke 1 kolom bila `fontScale > 1.3` `[ASUMSI UX]`; tidak ada teks dengan tinggi tetap.
- **Bahasa:** teks UI bahasa Indonesia; locale `id` + `en` (B8.11).
- **Reduce motion:** tidak ada animasi dekoratif; transisi navigasi default fade 150 ms.

---

## 6. Catatan flavor `play` (V1, bukan MVP)

- 01 diganti: tidak ada izin storage; langkah "Pilih folder untuk dipindai" (`ACTION_OPEN_DOCUMENT_TREE`, multi-folder, `takePersistableUriPermission`).
- Banner keterbatasan API 30+: root storage, `Download/`, `Android/data|obb` tidak bisa dipilih → arahkan ke subfolder (A3-7).
- Metode hapus: `createTrashRequest` (dialog sistem) untuk media bila URI MediaStore tersedia; lainnya `DocumentsContract.deleteDocument` permanen dengan ketik `HAPUS`.
- Izin dicabut → status `UNREADABLE` + prompt grant ulang (B9-9).

---

## 7. Optimasi performa Compose (Realme X, Android 10, Adreno 616, 60 Hz)

| Area | Keputusan UI | Target PRD |
|---|---|---|
| Daftar 50.000 baris | `LazyColumn` + Paging 3, `key` Long Room, `contentType`; baris tanpa thumbnail; tinggi baris tetap 72dp | ≤ 1% frame > 16,7 ms; P90 ≤ 12 ms |
| Stabilitas | Model UI `@Immutable`, `ImmutableList`; lambda di-`remember`; 0 composable non-skippable di daftar (Compose reports) | B8.10 |
| Progres | `conflate()` + `sample(250)`; hanya `Text` angka & `LinearProgressIndicator` yang recompose (state dibaca di lambda `progress = { }`) | ≤ 4 update/detik |
| Format | `"21,6 GB"`, tanggal, persen dihitung di mapper | Tanpa alokasi di composable |
| Visual | Tanpa blur, gradient, shimmer, Lottie; elevasi tonal; maksimal 1 shadow per layar | GPU low-end |
| Gambar | Thumbnail hanya di 11 & 14, `loadThumbnail` 96px, tanpa Coil/Glide | APK ≤ 5 MB |
| Ikon | Vector individual, bukan `material-icons-extended` | B8.11 |
| Startup | Start destination ringan (Ringkasan dari Room, tanpa scan); Baseline Profile: startup → Ringkasan → scroll 5.000 baris → buka 11 | TTID ≤ 700 ms |
| Dark mode | Warna dari `MaterialTheme`, tanpa recompute palet runtime (dynamicColor off) | — |

---

## 8. Verifikasi & audit (dijalankan 17 Des 2026, `build/audit.py`)

### 8.1 Verifikasi file output

| Hasil | Cek |
|---|---|
| ✅ | `DESIGN_SYSTEM.md` ada (32,270 byte) |
| ✅ | `UI_UX_PLAN.md` ada (29,121 byte) |
| ✅ | `compose/ui/theme/Color.kt` ada |
| ✅ | `compose/ui/theme/Type.kt` ada |
| ✅ | `compose/ui/theme/Shape.kt` ada |
| ✅ | `compose/ui/theme/Theme.kt` ada |
| ✅ | `mockups/01_onboarding_permission.png` — 272 KB, 1080×2340 px |
| ✅ | `mockups/02_legacy_storage_blocked.png` — 243 KB, 1080×2340 px |
| ✅ | `mockups/03_manifest_import.png` — 250 KB, 1080×2340 px |
| ✅ | `mockups/04_manifest_import_error.png` — 195 KB, 1080×2340 px |
| ✅ | `mockups/05_scan_progress.png` — 228 KB, 1080×2340 px |
| ✅ | `mockups/06_dashboard_summary.png` — 279 KB, 1080×2340 px |
| ✅ | `mockups/07_folder_safe_list.png` — 287 KB, 1080×2340 px |
| ✅ | `mockups/08_not_verified_list.png` — 264 KB, 1080×2340 px |
| ✅ | `mockups/09_file_detail_hash.png` — 287 KB, 1080×2340 px |
| ✅ | `mockups/10_full_verify_progress.png` — 222 KB, 1080×2340 px |
| ✅ | `mockups/11_delete_review.png` — 232 KB, 1080×2340 px |
| ✅ | `mockups/12_delete_permanent_sheet.png` — 185 KB, 1080×2340 px |
| ✅ | `mockups/13_delete_result.png` — 207 KB, 1080×2340 px |
| ✅ | `mockups/14_trash.png` — 236 KB, 1080×2340 px |
| ✅ | `mockups/15_history_log.png` — 276 KB, 1080×2340 px |
| ✅ | `mockups/16_settings.png` — 241 KB, 1080×2340 px |
| ✅ | `mockups/17_dashboard_manifest_blocked.png` — 265 KB, 1080×2340 px |
| ✅ | `mockups/18_dashboard_dark.png` — 276 KB, 1080×2340 px |

### 8.2 Audit anti-ungu

| Hasil | Cek |
|---|---|
| ✅ | grep hex ungu M3 + konstanta Purple/Pink di 29 file (md, kt, py, html mockup): **0 kemunculan** |
| ✅ | Analisis piksel 18 PNG (2,843,100 sampel): piksel ber-hue ungu (260–320°, sat > 25%) = **0** |
| ✅ | `dynamicColor = false` default di `Theme.kt` |

### 8.3 Audit sinkronisasi 3 arah

| Hasil | Cek |
|---|---|
| ✅ | Plan ↔ PNG: 18 file direferensikan di Plan, 18 PNG di disk, selisih = tidak ada |
| ✅ | Setiap PNG punya bagian bedah screen di Plan §3 (18 bagian) |
| ✅ | Semua 66 hex di HTML mockup berasal dari token (di luar token: tidak ada) |
| ✅ | Semua 66 nilai token tercantum di `DESIGN_SYSTEM.md` (hilang: tidak ada) |
| ✅ | Semua token ada di `Color.kt` (format 0xFFRRGGBB) |
| ✅ | Mockup memakai 35 token CSS var (tidak ada warna hard-coded selain rgba bayangan/scrim) |
| ✅ | Komponen `LargeTopAppBar` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `NavigationBar` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `FilterChip` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `SegmentedButton` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `LinearProgressIndicator` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `ModalBottomSheet` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `AlertDialog` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `Snackbar` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `ExtendedFloatingActionButton` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `Checkbox` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `Switch` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `Slider` didefinisikan di Design System & dipakai di Plan |
| ✅ | Komponen `OutlinedTextField` didefinisikan di Design System & dipakai di Plan |

### 8.4 Cakupan PRD (fitur sisi HP)

| Hasil | Cek |
|---|---|
| ✅ | FR-04…FR-28 + FR-10a/20a dirujuk di Plan (tidak dirujuk: tidak ada). FR-01–03, FR-05 = tool laptop, dicakup lewat panduan di screen 03 |
| ✅ | User story Must/Should MVP dirujuk (tidak: tidak ada); US12–14 = V1/Could, di luar MVP |
| ✅ | 8 layar prompt eksekusi §4.11 semuanya ada |
| ✅ | Aturan keselamatan `B10.1` dipetakan ke screen |
| ✅ | Aturan keselamatan `B10.2` dipetakan ke screen |
| ✅ | Aturan keselamatan `B10.3` dipetakan ke screen |
| ✅ | Aturan keselamatan `B10.4` dipetakan ke screen |
| ✅ | Aturan keselamatan `B10.5` dipetakan ke screen |
| ✅ | Aturan keselamatan `B9-11` dipetakan ke screen |
| ✅ | Aturan keselamatan `4.10` dipetakan ke screen |
| ✅ | Aturan keselamatan `4.9` dipetakan ke screen |

**Total cek gagal: 0**

## 9. Status implementasi (branch `ui-ux`, diuji 18 Des 2026)

**Terimplementasi:** semua layar utama (01, 03–18 kecuali 02): onboarding izin, Manifest (+ dialog ditolak berisi checklist aturan, bar umur 7/30 hari), Ringkasan (grid 2×2, chip filter folder, bar storage, tombol "Verifikasi penuh N file"), Scan (progres determinate, ETA, chip termal), Belum aman, daftar file per folder dengan checkbox, Detail file, alur Verifikasi → Tinjau → sheet ketik `HAPUS` → Hasil + URUNGKAN, Sampah per batch, Riwayat per batch (filter, subheader bulan, detail), Pengaturan (hari baru, tema, warna dinamis, folder dikecualikan buatan pengguna). Transisi fade 150 ms. Aturan keselamatan tidak berubah.

**Teruji di emulator Pixel 5 API 34:** 38 tes instrumentasi hijau; walk-through manual onboarding → impor manifest → pindai → verifikasi penuh → Sampah → URUNGKAN → Riwayat; mode gelap; font 200%; manifest ditolak.

**Belum / sengaja tidak dikerjakan:**
- Layar 02 (blokir legacy storage) hanya muncul di API 29; tidak bisa diuji di emulator API 34.
- **i18n selesai (id + en).** Semua teks UI ada di `res` tiap modul (`values` = Inggris sebagai cadangan umum, `values-in` = Indonesia). Direktori Indonesia HARUS bernama `values-in` (kode lama Android) dan `localeFilters` di `app/build.gradle.kts` memuat `"in"`: dengan `values` Indonesia tanpa qualifier, pengguna berdaftar locale `[id, en-US]` justru melihat Inggris, dan `values-id` tidak pernah dicocokkan saat runtime (diuji di emulator).
  - Teks yang dibentuk ViewModel memakai `UiText` (id resource + argumen; `core:designsystem`) sehingga mengikuti locale tanpa membuat ulang ViewModel. Plural lewat `plurals` (Inggris one/other, Indonesia other).
  - Tanggal dan angka mengikuti `Locale.getDefault()` (`Format`, formatter dibuat per pemanggilan).
  - Kata kunci hapus permanen tetap `HAPUS` di semua bahasa (`PermanentConfirmation`); dijaga oleh tes.
  - `StringsParityTest` memastikan kunci dan placeholder `values` dan `values-in` sama di semua modul.
  - **Belum diterjemahkan (sengaja):** pesan teknis yang disimpan di DB/log/CSV dan pesan penolakan inti (`DeletionGate`, `DeleteExecutor`, `TrashRepository`, `Reconciler`, `ManifestValidator`, galat pemindai per file). Pengguna berbahasa Inggris melihatnya dalam bahasa Indonesia, mis. baris "Technical detail" pada dialog manifest ditolak dan alasan per file di Riwayat.
- Dialog "Batalkan" pemindaian (layar hanya punya Jeda/Mulai).
- Pengaturan mode hemat panas & notifikasi progres. Metode hapus bawaan sengaja tidak dibuat: bawaan "permanen" melemahkan aturan S6 (Sampah sebagai bawaan).
- Dialog konflik nama saat memulihkan; kegagalan hanya dilaporkan sebagai jumlah.
- TalkBack, 60 Hz pada 5.000 baris, dan perangkat fisik (Realme X) belum diuji.
