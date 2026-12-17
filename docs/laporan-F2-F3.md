## Laporan F2 (Manifest)
- **Yang dikerjakan:** `ManifestValidator` (header SQLite, batas 200 MB, `integrity_check`, hanya tabel/indeks yang dikenal, tolak trigger/view/objek asing, `min_reader_version<=1`, `hash_algo=sha256`, `entry_count`, **panjang hash dan tipe isi diperiksa langsung** sehingga manifest tanpa CHECK constraint tetap ditolak), `ManifestRepository.import` (satu jalur: stream -> file sementara internal dengan batas 200 MB -> validasi -> pindah; dipakai picker `OpenDocument`, intent VIEW, dan SEND), `ManifestReader`, layar Manifest (label, tanggal, umur dengan peringatan >7 hari dan blokir >30 hari, jumlah entri).
- **Bukti:** `connectedPersonalDebugAndroidTest` di Realme X: 14 tes validator lulus. Fixture dibuat `tools/make_bad_manifests.py` (manifest valid dibuat `bv_ref.py` asli): terpotong, korup halaman, bukan SQLite, hash 31 byte, sidik jari 15 byte, size bukan angka, trigger, view, tabel asing, `min_reader_version=2`, `entry_count` salah, `hash_algo=blake3`, `created_at` rusak -> semuanya ditolak dengan pesan jelas. `media.bvm` (27.824 entri, buatan `bv_ref.py`) diimpor di HP lewat intent VIEW dan tampil benar.
- **Penyimpangan:** (1) Manifest TIDAK di-ATTACH ke Room; dibaca lewat koneksi `SQLiteDatabase` read-only sendiri. ATTACH hanya berlaku per koneksi dan pool WAL Room memakai banyak koneksi, jadi query `m.entry` bisa gagal acak. Semua kebutuhan (cek ukuran, (size,partial), (size,sha256)) adalah query titik, jadi tidak ada join yang hilang. (2) Fixture `korup_halaman` pertama kali lolos validasi karena saya merusak byte di area kosong halaman; fixture diperbaiki (merusak area isi sel), validator tidak berubah.
- **BELUM DIVERIFIKASI:** jalur picker `ACTION_OPEN_DOCUMENT` sampai file terpilih (picker bawaan menyembunyikan storage internal; chooser dan picker terbuka, pemilihan file tidak diotomasi). Intent SEND belum diuji.
- **Risiko:** tidak ada baru.

## Laporan F3 (Pemindai)
- **Yang dikerjakan:** `DirectoryEnumerator` (NIO, symlink tidak diikuti; `Android/` di root dan folder berawalan titik dilewati), `ScanEngine` (tahap 1 dan 2, enumerasi paralel 2 dan tahap 2 paralel 4, buffer direct 256 KiB per worker, checkpoint per direktori dengan commit per 500 file, `scanGen`, pemindaian ulang inkremental, cek `(size, lastModified)` sebelum dan sesudah baca, file <2 menit ditunda, file 0 byte `EXCLUDED`, direktori tak terbaca dicatat `UNREADABLE`), `ThrottleController` (listener termal; MODERATE -> 1 pekerja + jeda 50 ms per 64 MB; SEVERE+ jeda; baterai <15% atau >=42 C jeda), `ScanWorker` (`@HiltWorker`, unique work KEEP, foreground `dataSync`, `setRequiresBatteryNotLow`, tanpa `setRequiresCharging`), layar Pindai. Tidak ada kode hapus/ubah file sama sekali.
- **Invarian keselamatan (diuji):** `VERIFIED` hanya untuk file <= 48 KiB dan hanya dari hash penuh; file di atas 48 KiB paling tinggi `PROBABLE_MATCH`.
- **Bukti, skenario terkontrol** (`ScanScenarioTest`, 3 tes lulus di Realme X; manifest dari `bv_ref.py`, dataset dari generator deterministik yang sama di Python dan Kotlin):

  | Skenario | Hasil |
  | --- | --- |
  | rename, file kecil / besar | VERIFIED / PROBABLE_MATCH |
  | dipindah, kecil / besar | VERIFIED / PROBABLE_MATCH |
  | 1 byte diubah di jendela head | NOT_IN_MANIFEST |
  | 1 byte diubah di luar 3 jendela | PROBABLE_MATCH (batas tahap 2; tahap 3 di F5 yang menangkapnya) |
  | terpotong | NOT_IN_MANIFEST |
  | duplikat (kecil dan besar) | semua salinan cocok |
  | 0 byte | EXCLUDED |
  | di folder titik / `Android/` | tidak dipindai |
  | tepat 48 KiB / 48 KiB + 1 | VERIFIED / PROBABLE_MATCH |
  | baru diubah (<2 menit) | CHANGED_SINCE_HASH |
  | kecil diedit 1 byte | NOT_IN_MANIFEST |

  Tes checkpoint: setelah root `DONE` proses "dimatikan"; engine baru melanjutkan dan tidak memproses ulang direktori `DONE`; hasil akhir sama dengan scan utuh. Scan ulang inkremental menghasilkan hasil sama.
- **Bukti, data asli di Realme X** (lihat `docs/hasil-uji-media.md`): scan penuh 50.276 file / 1.553 direktori; pembanding independen (`tools/verify_scan_db.py`) lulus; cek silang 80 file acak dengan `sha256sum` di HP: 0 anomali. Proses dimatikan paksa di tengah scan (`am force-stop`): sesi tetap `RUNNING`, 249 direktori `DONE` tetap `DONE`, setelah "Mulai / lanjutkan" sesi yang sama selesai dengan hasil identik dengan scan tanpa gangguan.
- **Penyimpangan:** (1) Tes instrumentasi dipindah ke `:app` (APK uji modul library dimatikan ColorOS dengan sinyal 9 tanpa stack). (2) Dataset uji dibuat di folder milik app, bukan `/sdcard/BVTest` (Gradle meng-uninstall app setelah tes sehingga izin storage hilang; `pm grant` diblokir ColorOS). (3) Kill uji memakai `am force-stop`; `am kill`/`run-as kill` tidak bisa mematikan proses foreground ini. Android tidak menjalankan ulang pekerjaan setelah `force-stop` sampai app dibuka dan pengguna menekan lanjut; ini perilaku sistem, bukan bug. Kill biasa (OOM/swipe) di mana WorkManager menjadwalkan ulang belum diuji.
- **Cacat ditemukan dan diperbaiki:** progres sesi (`filesSeen`, `bytesRead`) hanya ditulis saat mulai/selesai sehingga setelah proses mati tampil 0; kini disimpan tiap ~2 detik. Deklarasi `foregroundServiceType=dataSync` ditambahkan ke manifest `:core:work` (lint); `check` hijau.
- **Catatan performa (bukan target F3, diukur formal di F6):** scan penuh pertama 89,9 dtk untuk 50.276 file / 809 MB dibaca = ~560 file/dtk, lebih lambat dari target <=60 dtk. Belum ada profil penyebab (dugaan: query Room per file untuk `existing`, commit per 500 file, enumerasi NIO).
- **BELUM DIVERIFIKASI:** perilaku saat suhu >= MODERATE (suhu selama uji normal); jeda baterai <15%; scan saat layar mati / Doze; menghitung PSS/heap; kill biasa dengan reschedule WorkManager; penggantian manifest saat scan sedang berjalan (VM memanggil `pause()` lebih dulu, tapi belum diuji).
- **Risiko dan pertanyaan:** (1) `PROBABLE_MATCH` BUKAN bukti aman-hapus; hanya tahap 3 (F5) yang boleh menjadikan file `VERIFIED`. (2) 1 file `CHANGED_SINCE_HASH` pada scan nyata (file baru <2 menit); wajar. (3) Sebagian besar file yang "tidak ada di backup" adalah file yang memang belum dibackup (lihat ringkasan).
- **Usulan F4:** layar Ringkasan (4 kartu), daftar per folder dengan Paging, grup file baru (<30 hari), layar Belum aman per alasan, ekspor CSV. F5 (verifikasi penuh + hapus) baru setelah F4 disetujui.
