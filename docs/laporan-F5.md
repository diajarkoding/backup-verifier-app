## Laporan F5 (Verifikasi penuh, hapus, sampah, riwayat)

- **Yang dikerjakan:**
  - **Perbaikan race scanner (F3) lebih dulu.** `ScanEngine.claim()` mengambil daftar `PENDING` lalu `inFlight.add(d)`. `inFlight.remove(d)` dilakukan setelah commit `DONE`, sehingga worker yang memegang daftar PENDING lama bisa mengklaim ulang direktori yang sudah selesai. Perbaikan: setelah `inFlight.add(d)`, cek ulang `ScanDao.isPending(gen, d) > 0`; bila tidak, `inFlight.remove(d)` dan lewati.
  - **Tahap 3** (`Stage3Verifier`): SHA-256 penuh untuk `PROBABLE_MATCH`/`VERIFIED` (tanpa "Masih baru" kecuali diminta), paralel 2, file >= 256 MB berjalan sendiri, stat sebelum dan sesudah baca, file yang diubah < 2 menit lalu ditunda. Hasilnya dicatat per sesi di tabel `verification` (kunci: sesi + path), bukan di `local_file.id`.
  - **Gerbang 4.9** (`DeletionGate`, fungsi murni): hash dihitung ulang di sesi ini (<= 24 jam) dan `(size, sha256)` ada di manifest aktif; stat ulang tepat sebelum aksi; manifest <= 30 hari; bukan `Android/`, folder titik, file 0 byte, symlink, di luar root, atau di dalam sampah.
  - **Eksekutor** (`DeleteExecutor`), urutan per file di `NonCancellable`: tulis `deletion_log` PENDING -> gerbang + stat -> aksi (rename ke sampah, atau hapus) -> log OK -> notifikasi media scanner dan hapus baris `local_file`. Tidak pernah dijalankan di worker, tidak ada penghapusan otomatis atau terjadwal.
  - **Sampah aplikasi** `/sdcard/.BackupVerifier-Sampah/<batch>/<path relatif>` + `.nomedia`. Pulihkan (satu/semua) menolak menimpa file yang sudah ada di jalur asal. Kosongkan sampah dan hapus permanen hanya lewat `PermanentConfirmation` (harus tepat `HAPUS`).
  - **Rekonsiliasi** (`Reconciler`) saat startup: baris PENDING sisa (proses mati) diselesaikan hanya dengan membaca keadaan file dan menulis log; tidak pernah memindah atau menghapus file.
  - **`OperationLock`** (SCAN/VERIFY/DELETE): satu operasi berat sekali jalan.
  - **Layar:** Verifikasi & hapus (cakupan, hasil tahap 3, kartu hijau dan kuning terpisah, 6 thumbnail, pilihan sampah/permanen), Sampah, Riwayat (paging + ekspor CSV `HistoryCsvExporter`).
  - **Skema Room v3:** tabel `verification`, indeks `deletion_log.trashPath`. `MIGRATION_2_3` tidak menghapus data.
  - Modul baru: `feature:delete`, `feature:trash`, `feature:log`. **Tidak ada library baru** di luar daftar 4.3.
- **Bukti:**
  - **Race, sebelum dan sesudah.** `ScanRaceTest`: 600 direktori kecil x 8 putaran, memastikan tiap direktori diproses tepat sekali dan `filesSeen == jumlah baris`. **Gagal pada kode lama di putaran ke-4**, lulus setelah perbaikan. Jadi selisih "filesSeen > baris" di F3/F4 (dugaan di laporan F4) **kini terjelaskan, direproduksi, dan diperbaiki**; penjelasan "pembulatan chunk" di laporan F4 salah.
  - `./gradlew check` hijau dan 37 tes instrumentasi di Realme X, 0 gagal (hitungan dari XML hasil). JVM: `DeletionGateTest` 5, `ResultRulesTest` 5, `ResultsModelsTest` 2.
  - **5 tes wajib** (`DeleteFlowTest`, 12 tes): (1) file berubah antara tahap 3 dan aksi -> `SKIPPED_CHANGED` (ubah ukuran, dan ubah mtime saja), file ketiga tetap terhapus; (2) manifest 31 hari ditolak di tingkat eksekutor, ditambah varian gerbang per file; (3) sampah lalu pulihkan dengan SHA sama, dan pulihkan menolak menimpa file baru; (4a/4b) simulasi mati setelah PENDING dan setelah aksi, hasil `Reconciler` benar; (5) tanpa `HAPUS` tidak ada hapus permanen. Tambahan: hash saat scan tanpa catatan sesi tidak cukup, verifikasi palsu untuk `Android/` dan folder titik ditolak, kunci operasi, tahap 3 (cocok, beda, baru ditunda, file jarang 257 MB), CSV riwayat = isi log.
  - **Pemeriksaan mutasi:** empat pengaman dinonaktifkan satu per satu (cek ukuran/mtime, umur manifest di gerbang, blok jalur `Android/`+folder titik, cek timpa saat pulihkan). Tes wajib 1, 2, 3 dan tes jalur terlarang gagal sesuai harapan; kode dipulihkan dengan `git checkout` dan gerbang dikonfirmasi utuh.
  - Compose compiler reports: `DeleteScreen`, `TrashScreen`, `LogScreen` restartable dan skippable, model UI stabil.
  - **Uji nyata di Realme X, hanya di `/sdcard/BVTest/f5/` (data asli tidak disentuh).** Dataset acak 13 file di HP (+ manifest laptop 11 entri, dibuat `tools/bv_ref.py`): file dipindah/diganti nama, satu file 100 KB dengan 1 byte diubah di luar jendela BVP1, 2 file tidak ada di manifest, 2 file berumur 5 hari, nama berkoma dan berkutip. mtime disetel 60 hari dengan `touch -d`.
    1. Scan penuh `/sdcard` (50.288 file): 3 `VERIFIED`, 8 `PROBABLE_MATCH`, 2 `NOT_IN_MANIFEST`. **Sebelum menekan hapus**, DB ditarik dan semua `PROBABLE_MATCH`/`VERIFIED` dicek berada di bawah `BVTest/`: 0 di luar.
    2. Verifikasi penuh: cakupan 9 file (3,2 MB). File yang diubah mengandung `MISMATCH` (benar: PROBABLE saat scan, MISMATCH di tahap 3). 8 cocok penuh, tabel `verification` berisi 8 jalur, semuanya di bawah `BVTest/f5/`.
    3. Sebelum menekan "Pindah ke sampah", saya sengaja menambah satu byte ke `volatile.bin`. Hasil: **7 berhasil, 1 dilewati karena berubah, 0 gagal.** File itu tetap di tempatnya.
    4. `sha256sum` di HP untuk 7 file di sampah = hitungan laptop dari sumbernya (7 dari 7). Struktur sampah `<batch>/BVTest/f5/...` + `.nomedia` benar, folder dan nama berkoma/berkutip utuh.
    5. Pulihkan satu file: SHA identik dengan aslinya. Lalu jalur asal `med2.bin` saya isi file baru, "Pulihkan" ditekan: **gagal, isi file baru tetap utuh**, file sampah tetap di sampah.
    6. Mengetik `hapus` (huruf kecil): tombol tetap nonaktif. Mengetik `HAPUS`: aktif. Hasil: 6 dihapus permanen, sampah tinggal `.nomedia`, file lain (edited, extra, recent, volatile, med1, med2 baru) utuh.
    7. `deletion_log` akhir: TRASH OK 7, TRASH SKIPPED_CHANGED 1, RESTORE OK 1, RESTORE FAILED 1, DELETE_PERMANENT OK 6, PENDING 0.
  - File uji (`BVTest/f5`, `bvtest.bvm`) sudah dihapus dari HP. CSV ekspor saya dari F4 juga sudah dihapus sebelumnya.
- **Penyimpangan:**
  1. `MigrationTestHelper` tidak dipakai (bentrok kotlinx-serialization, `AbstractMethodError`); tes migrasi buatan sendiri 1->2->3.
  2. **Retry tahap 3 (tunggu 60 detik, 3 kali) tidak diimplementasikan.** File yang berubah saat dibaca ditandai `CHANGED_SINCE_HASH`; pengguna menjalankan ulang.
  3. **Penghapusan per folder tidak tersambung di UI**; hanya cakupan global. `Stage3Scope` sudah punya parameter `folder`, tetapi layar belum memakainya.
  4. Ketergantungan tes: semua tes instrumentasi ada di `:app` (modul library crash di Realme X).
- **Keterbatasan dan BELUM DIVERIFIKASI:**
  - **Ekspor CSV riwayat lewat layar di HP BELUM diuji.** Isi CSV diuji di tes instrumentasi (cocok dengan log), tetapi dialog `CreateDocument` tidak saya jalankan di perangkat.
  - **Upgrade DB v2 -> v3 di HP nyata BELUM DIVERIFIKASI.** Migrasi hanya dijalankan di tes instrumentasi; uji HP berjalan pada pemasangan baru.
  - **Edit dengan ukuran sama dan mtime sama (dalam granularitas stat) tidak terdeteksi oleh pengecekan size+mtime.** Tes 1 memakai perubahan ukuran dan perubahan mtime eksplisit. Risiko ini kecil karena hash dihitung ulang di sesi yang sama, tetapi jendela antara hash dan rename tetap ada.
  - CSV tidak menetralkan sel berawalan `=`, `+`, `-`, `@` (CSV injection), sama seperti F4. Belum diputuskan.
  - Batas 24 jam sesi verifikasi dan penolakan manifest > 30 hari diuji di tingkat eksekutor; di UI hanya dicek bahwa manifest 0 hari lolos.
  - Penghapusan permanen pada ratusan ribu file, pembatalan di tengah, baterai rendah, dan penyimpanan hampir penuh belum diuji. Performa (F6) belum diukur.
  - Dark mode, font besar, dan TalkBack belum diuji.
  - Thumbnail memakai `ThumbnailUtils` (bukan Coil/Glide); pada uji nyata kotak thumbnail tampak kosong (file acak bukan gambar), perilaku untuk foto/video asli BELUM DIVERIFIKASI.
- **Risiko:**
  1. Kartu hijau "Siap dihapus" di data asli hanya berisi file <= 48 KiB sampai tahap 3 dijalankan. "Kemungkinan cocok" **bukan** daftar yang boleh dihapus; hanya hasil tahap 3 yang masuk ke konfirmasi.
  2. Mengimpor manifest uji menggantikan `media.bvm` aktif dan mengosongkan data scan. Untuk kembali ke data asli: impor ulang `/sdcard/Download/media.bvm` lalu scan ulang.
  3. File yang dipindahkan ke sampah tetap memakai ruang sampai dikosongkan manual.
- **Usulan F6:** pengukuran performa pada 50 ribu file (waktu scan penuh, tahap 3 pada file besar, memori), uji ekspor CSV besar, retry tahap 3, penghapusan per folder, dan uji upgrade DB di HP.
