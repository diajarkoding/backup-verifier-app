# Hasil F0 di Realme X (RMX1903), 17 Des 2026

Perangkat: Realme RMX1903, Android 10 (API 29), RAM 3.623 MB (`free`), storage 95% terpakai. Build `personalDebug`.

| # | Pengukuran | Hasil |
| --- | --- | --- |
| 1 | `Build.VERSION.SDK_INT` / `isExternalStorageLegacy()` | 29 / **true** (flag `requestLegacyExternalStorage` dihormati ColorOS/Realme UI) |
| 2 | `/proc/cpuinfo` Features (8 core, identik) | `fp asimd evtstrm aes pmull sha1 sha2 crc32 atomics fphp asimdhp` -> flag `sha2` ada |
| 3 | SHA-256 64 MB, potongan 256 KiB, provider AndroidOpenSSL | 1 thread: median **1.025,9 MB/s** (1008-1029); 2 thread: median **2.099,6 MB/s** total (skala 2,0x) |
| 4 | Baca sekuensial 1 GB, buffer direct 256 KiB | jalan 1: **418,9 MB/s**; jalan 2: **411,7 MB/s** |

Catatan:
- 1 MB = 1.000.000 byte. Benchmark SHA berjalan saat suhu baterai 34,5 C, baterai 35%.
- Baca 1 GB: sebelum jalan 1, file pengusir cache 4 GB ditulis lalu dihapus. Jalan 1 ~ jalan 2, jadi tidak ada tanda cache RAM menggelembungkan angka. **BELUM DIVERIFIKASI** bahwa jalan 1 benar-benar dingin (tanpa reboot).
- Kesimpulan untuk PRD B8.4: SHA-256 >> 150 MB/s per core, BLAKE3/JNI tidak diperlukan. Pipeline akan I/O-bound (~410 MB/s baca > target 150 MB/s).
- `pm grant` runtime permission diblokir ColorOS lewat adb; izin storage harus lewat dialog di layar.
- Tulis `dd` ke /sdcard hanya 20-25 MB/s (urandom/zero lewat adb shell), bukan ukuran throughput baca.
