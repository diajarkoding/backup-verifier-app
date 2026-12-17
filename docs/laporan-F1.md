## Laporan F1
- **Yang dikerjakan:** `:core:hashing` (JVM murni): `Bvp1`, `Bvp1Hasher` (tahap 2 `partial`, tahap 3 `full`; `FileChannel.read(buf, position)`, offset `Long`, buffer direct 256 KiB dipakai ulang), `toHex`.
- **Bukti:** `./gradlew :core:hashing:test` hijau, 7 test.
  - 6 vektor wajib 4.4 (PF dan SHA-256) cocok. Vektor yang sama juga dihasilkan identik oleh `tools/bv_ref.py` (dicek terpisah), jadi sisi laptop dan HP terbukti sama.
  - Batas 3C-1, 3C, 3C+1 (+ 12 ukuran lain) cocok dengan implementasi referensi independen (array penuh di memori).
  - File sparse 2^31 + 12.305 byte (offset di atas 2^31) cocok dengan referensi independen (`RandomAccessFile` / `FileInputStream`).
  - Property test, **tiap properti 10.000 iterasi** (dibuktikan lewat `assertEquals(iterations, ctx.attempts())`; waktu 2,9 dtk dan 6,7 dtk):
    ubah 1 byte acak -> SHA-256 penuh selalu beda; salin/rename -> PF dan hash selalu sama.
    Iterasi bisa dinaikkan: `-Dbv.iterations=1000000`.
  - File lebih pendek dari ukuran yang dicatat -> `IOException`, bukan hash palsu.
- **Penyimpangan:** (1) Untuk size sedikit di atas 3C potongan `mid` dan `tail` bisa tumpang tindih (mis. 49.153). Itu sifat spesifikasi (tetap deterministik), bukan bug; test saya semula salah mengasumsikan tidak tumpang tindih dan sudah dikoreksi. (2) Test "ubah 1 byte" memeriksa hash penuh, bukan PF (PF memang boleh sama bila byte yang diubah di luar tiga jendela).
- **BELUM DIVERIFIKASI:** 1.000.000 iterasi (target CI malam) belum dijalankan; file 5 GB sparse belum diuji (diuji 2 GiB+).
- **Risiko:** tidak ada baru.
