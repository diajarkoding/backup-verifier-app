# Hasil uji nyata: manifest `Media` vs storage Realme X (17 Des 2026)

Manifest: `reports/media.bvm` dibuat `tools/bv_ref.py` dari `/Users/iskan/Documents/Media` (27.824 entri, 5,3 MB). Scan: seluruh storage bawaan Realme X, flavor `personal`, hanya baca.
Daftar asal file: `reports/realme_x_candidates.csv` (privat, tidak di-commit) dibuat `tools/list_realme_candidates.py` dari EXIF, tag video, dan rantai log `Media/logs`.

## Hasil scan (tahap 1+2, belum ada penghapusan)
Scan pertama: 89,9 dtk, 50.276 file (50.274 baris; 2 baris selisih; penyebabnya BELUM DIVERIFIKASI, lihat dugaan di docs/laporan-F4.md), 1.553 direktori, 809 MB dibaca.

| Status | File | Ukuran | Arti |
| --- | ---: | ---: | --- |
| PROBABLE_MATCH | 14.161 | 18,97 GB | cocok (size + sidik jari 3 jendela); belum bukti penuh |
| VERIFIED | 1.775 | 0,05 GB | file <= 48 KiB, hash penuh cocok |
| NOT_IN_MANIFEST | 33.954 | 15,18 GB | tidak ada di backup |
| EXCLUDED | 383 | 0 | 0 byte |
| CHANGED_SINCE_HASH | 1 | ~0 | baru diubah (<2 menit), ditunda |
| UNREADABLE | 0 | 0 | |

## Validasi
- Pembanding independen `tools/verify_scan_db.py` (membuka DB Room hasil tarikan + manifest): semua `VERIFIED` punya (size, sha256) di manifest dan <= 48 KiB; semua `PROBABLE_MATCH` punya (size, partial) di manifest; `NOT_IN_MANIFEST` konsisten; tidak ada path di `Android/` atau folder titik; tidak ada 0 byte non-EXCLUDED. **Lulus**, juga pada hasil setelah kill.
- Cek silang `sha256sum` langsung di HP, 80 file acak (seed tetap): 20 `VERIFIED` semuanya identik dengan manifest; 40 `PROBABLE_MATCH` semuanya ternyata identik penuh (0 positif palsu pada sampel, bukan jaminan); 20 `NOT_IN_MANIFEST` semuanya memang tidak ada di manifest.
- Kill di tengah scan: lanjut dari checkpoint, hasil identik (lihat laporan F3).

## Sebaran terhadap daftar asal file (kandidat di Media yang masih ada di HP)
| Kategori kandidat | Masih ada di HP | Tidak ada di HP |
| --- | ---: | ---: |
| DIAMBIL_REALME_X (EXIF) | 798 | 2.945 |
| TERSIMPAN_DI_REALME_X (backup HP) | 14.812 | 2.490 |
| TERSIMPAN_DI_REALME_X_DARI_PERANGKAT_LAIN | 114 | 315 |
| BUKAN_REALME_X | 1 | 6.318 |

Bacaan: ~15,7 ribu file yang tercatat berasal dari/ada di Realme X masih berada di HP dan sudah punya salinan di Media, jadi kandidat bebas ruang (~19 GB berstatus PROBABLE_MATCH; masih perlu verifikasi penuh F5). Hanya 1 file "bukan Realme X" yang ada di HP, konsisten dengan klasifikasi asal.
33.954 file (15,2 GB) di HP belum ada di Media/backup.
