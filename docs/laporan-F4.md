## Laporan F4 (Hasil)

- **Yang dikerjakan:**
  - **Satu definisi kategori** di `:core:model` (`ResultRules`): `VERIFIED` lama = Siap, `VERIFIED` baru (`lastModified >= cutoff`) = Masih baru, `PROBABLE_MATCH`/`SIZE_MATCH` = Kemungkinan cocok, empat status lain = Belum aman, `EXCLUDED` tidak jadi kartu. Hanya `VERIFIED` yang bisa jadi "Siap".
  - **`ResultsDao`:** kartu = satu `GROUP BY (status, lama/baru)` yang dipetakan ke kategori oleh `ResultRules.categoryOf`, dengan `cutoff` sebagai parameter (dihitung di Kotlin, bukan `strftime('now')`). Daftar per folder = `PagingSource` (`room-paging`), urut GB terbesar. Daftar Belum aman = `PagingSource` per alasan.
  - **Layar:** Ringkasan (4 kartu, pengatur N hari 0-90, daftar folder dengan Paging, banner bila scan belum selesai), Belum aman (tab per alasan + jumlah, daftar, ekspor CSV lewat `ACTION_CREATE_DOCUMENT`). Warna hanya penegas; arti selalu ada di teks. Tombol "Lihat hasil" di Home.
  - **N hari** disimpan di DataStore (default 30, dipaksa 0-90 saat tulis dan baca).
  - **Ekspor CSV** (`UnsafeCsvExporter`): path RELATIF, kolom `path_relatif,ukuran_byte,alasan`, dibaca per 1.000 baris (keyset id) dan ditulis langsung ke stream. Escape RFC 4180.
  - **Label FR-28** "versi berbeda di backup" untuk baris `MISMATCH` yang path-nya ada di manifest.
  - **Skema Room v2:** kolom `parentDir` + indeks (butuh agar "per folder" tidak perlu memuat 50 ribu baris ke memori).
- **Tidak ada** tombol hapus, pilihan "Semua siap dihapus", atau kode ubah/hapus file. Satu-satunya tulisan ke storage adalah berkas CSV yang dipilih pengguna.
- **Bukti:**
  - `./gradlew check` hijau. `ResultRulesTest` (5) dan `ResultsModelsTest` (2) lulus; jumlah testcase dihitung dari XML.
  - 24 tes instrumentasi di Realme X, 0 gagal. Baru di F4: (a) SQL kartu = agregasi `ResultRules.categoryOf` atas baris yang sama, untuk setiap status x {cutoff-1, cutoff, sekarang}; (b) jumlah per-folder = total kartu, folder unik dan terurut turun; (c) CSV: jumlah baris = kartu Belum aman, path ber-koma/kutip/newline kembali persis (diparse dengan parser terpisah), halaman 5 baris memaksa keyset berulang; (d) migrasi v1->v2 (DB v1 dibangun dari `1.json` hasil ekspor Room, dibuka lewat Room, Room memvalidasi skemanya); (e) `hasRelPath` untuk FR-28; (f) `ReasonTabs` tidak crash saat tab kosong.
  - Tes (f) diperiksa dengan mutasi: pengaman dihapus -> tes gagal dengan `IndexOutOfBoundsException`; dipulihkan -> lulus.
  - Compose compiler reports (modul `feature:results`, dibuat ulang setelah `ReasonTabs` ada): 6 composable (`ResultsScreen`, `DaysStepper`, `SummaryCard`, `FolderItem`, `UnsafeScreen`, `ReasonTabs`), **semuanya `restartable skippable`**, 0 non-skippable; semua model UI `stable`.
  - **Data asli di Realme X** (scan penuh pada pemasangan baru; jumlah per status identik dengan scan F3): `tools/verify_f4.py` menghitung ulang di Python dari DB yang ditarik dan cocok persis dengan layar.

  | Kartu | Layar HP | Hitung ulang Python |
  | --- | --- | --- |
  | Siap dihapus | 1.775 file · 54,3 MB | 1.775 · 0,05 GB |
  | Masih baru (< 30 hari) | 0 | 0 |
  | Kemungkinan cocok | 14.161 · 18,97 GB | 14.161 · 18,97 GB |
  | Belum aman | 33.955 · 15,18 GB | 33.955 · 15,18 GB |

  Folder teratas di layar (WhatsApp Video 1.621 file/7,65 GB; WhatsApp Documents 716/1,79 GB; KineMaster/Export 58/1,54 GB; WhatsApp/Databases 1/1,28 GB; DCIM/Screenshots belum aman 3.940/2,83 GB) cocok dengan hitungan Python. CSV hasil ekspor: 33.955 baris (= kartu), isi sama dengan baris DB, tidak ada path absolut, 3 path ber-koma/titik-koma selamat. N hari: stepper bekerja (30 -> 90) dan nilainya bertahan setelah `am force-stop`.
- **Cacat ditemukan di HP dan diperbaiki:** membuka "Belum aman" membuat aplikasi crash (`PrimaryScrollableTabRow` melempar `IndexOutOfBoundsException` bila tab kosong; state awal ViewModel kosong sebelum data Room tiba). Tidak tertangkap tes unit maupun tes instrumentasi lain karena layar ini baru dijangkau lewat UI. Diperbaiki dua lapis (state awal berisi 4 tab, tab row tidak dirender saat kosong) dan diberi tes regresi. Stack trace baru terbaca setelah saya menambah pencatat crash khusus build debug (`last_crash.txt` di folder internal aplikasi), karena ColorOS menyaring log aplikasi.
- **Penyimpangan:**
  1. Skema Room naik ke v2 (kolom `parentDir`). Migrasi **mengosongkan** tabel scan (`local_file`, `dir_state`, `scan_session`) dan mewajibkan scan ulang, bukan mengisi `parentDir` lewat SQL; manifest dan `deletion_log` tidak disentuh.
  2. Tes migrasi tidak memakai `MigrationTestHelper` (room-testing bentrok versi kotlinx-serialization saat dijalankan: `AbstractMethodError`); diganti tes buatan sendiri yang tetap divalidasi Room.
  3. Library yang dipakai F4: `room-paging`, `paging-compose`, `datastore-preferences`, `collections-immutable`, semuanya ada di daftar 4.3. Versi sudah tercatat di `docs/VERSIONS.md`.
  4. Satu penambahan di luar rencana: pencatat crash build debug di `BackupVerifierApp` (hanya aktif bila `FLAG_DEBUGGABLE`).
- **Keterbatasan dan BELUM DIVERIFIKASI:**
  - **Upgrade nyata v1 -> v2 di HP BELUM DIVERIFIKASI.** Kedua scan F4 berjalan pada pemasangan baru (Gradle meng-uninstall aplikasi setelah tes instrumentasi). Migrasi baru dijalankan di dalam tes instrumentasi (DB v1 buatan dari `1.json`), bukan pada pembaruan sungguhan.
  - **Kartu dan daftar folder memakai satu cutoff** yang dihitung sekali per nilai N dan dibagi lewat `StateFlow` (sebelumnya masing-masing menghitung `now` sendiri, selisih milidetik). Perbaikan ini diuji hanya lewat `check` dan pemasangan; ViewModel tidak punya tes sendiri.
  - **Selisih `filesSeen` vs jumlah baris (DUGAAN, belum direproduksi).** Scan F4 pertama menampilkan 50.284 file diproses vs 50.274 baris; F3 selisih 2; scan F4 kedua selisih 0. Penjelasan "pembulatan penghitung chunk" di `docs/hasil-uji-media.md` tidak pernah dicek dan sebaiknya diabaikan. Dari membaca `ScanEngine`: `claim()` diserialkan mutex, tetapi `inFlight.remove(dir)` terjadi di luar mutex setelah commit `DONE`. Bila worker B membaca direktori D sebagai `PENDING` tepat sebelum worker A menandainya `DONE` dan melepas `inFlight`, B bisa mengklaim D lagi dan memprosesnya dua kali. Akibatnya `filesSeen` terhitung ganda, sedangkan baris tidak ganda (upsert `REPLACE`), dan hasil status tidak berubah. Perbaikan yang terbayang: setelah `inFlight.add`, cek ulang bahwa D masih `PENDING`. Tidak diubah di F4 karena menyentuh scanner F3; butuh keputusan Anda.
  - Pemisahan "Siap" vs "Masih baru" pada data asli belum terlihat: semua 1.775 file `VERIFIED` lebih tua dari 90 hari (diperiksa di N=90 juga), jadi kartu kuning selalu 0. Logikanya terbukti hanya oleh tes batas (`cutoff-1`, `cutoff`, sekarang).
  - Label FR-28 hampir tidak akan muncul pada data nyata: `rel_path` manifest relatif terhadap folder `Media` di laptop, sedangkan path HP relatif terhadap root storage. Baris `MISMATCH` pun baru ada setelah tahap 3 (F5). Hanya `hasRelPath` yang diuji.
  - CSV tidak menetralkan sel yang diawali `=`, `+`, `-`, `@` (CSV injection di Excel). Path relatif jarang diawali karakter itu, tetapi nama file dari luar (mis. kiriman WhatsApp) bisa. Belum diputuskan: menambah awalan `'` mengubah isi data.
  - Ekspor berkas CSV 33.955 baris (3 MB) diuji; ekspor ratusan ribu baris dan pembatalan di tengah belum.
  - Angka kartu berubah-ubah selama scan berjalan (banner memberi tahu bahwa angka masih sementara), dan baris dari scan sebelumnya baru dibersihkan saat scan selesai.
  - Daftar per folder menggabung per folder induk langsung, bukan per pohon; folder dalam tidak dijumlahkan ke induknya.
  - Dark mode, ukuran font besar, dan TalkBack belum diuji.
- **Risiko:** (1) Kartu hijau "Siap dihapus" di data asli hanya berisi file <= 48 KiB (1.775 file, 54 MB), karena file besar baru bisa `VERIFIED` lewat tahap 3. Jangan membaca "19 GB kemungkinan cocok" sebagai kapasitas yang bisa dibebaskan sebelum F5. (2) Selama F4 ada 2 scan penuh di HP, keduanya pada pemasangan baru; suhu tetap normal, tapi pengukuran formal ada di F6.
- **Catatan untuk desain F5:** `upsertFiles` memakai `REPLACE` pada `path` unik, jadi setiap scan ulang memberi baris `id` baru. Pemilihan file, layar konfirmasi, dan `deletion_log` harus berkunci pada path + (size, sha256), bukan `local_file.id`. Pengaruh yang sama: ekspor CSV (keyset per `id`) bisa melewatkan atau menggandakan baris bila dijalankan saat scan berjalan; ini bagian dari keterbatasan "angka sementara".
- **Usulan F5:** tahap 3 (hash penuh file `PROBABLE_MATCH` dengan pembacaan ganda dan pengecekan ukuran/mtime), aturan keselamatan 4.9, layar Konfirmasi, pindah ke Sampah app, Riwayat + ekspor CSV, rekonsiliasi `PENDING`. Pengujian penghapusan hanya di `/sdcard/BVTest/` atau emulator. Saya berhenti di sini dan menunggu persetujuan.
