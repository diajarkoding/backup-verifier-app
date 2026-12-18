# Penamaan manifest (`.bvm`)

Aturan ini ditegakkan oleh `tools/bv_ref.py`. App tidak bergantung pada nama file (label di app diambil dari `meta.source_label`), jadi konsistensi dijaga di sisi pembuat.

## Format
```
<label>_<YYYYMMDD>T<HHMMSS>Z.bvm        contoh: media_20261219T084500Z.bvm
```
- `<label>`: huruf kecil ASCII `[a-z0-9-]`, 1–32 karakter, tanpa spasi (aman untuk FAT/MTP dan picker Android). Regex nama lengkap: `^[a-z0-9-]{1,32}_\d{8}T\d{6}Z\.bvm$`.
- Waktu **UTC**, sama persis dengan `meta.created_at` (`2026-12-19T08:45:00Z`), jadi nama dan isi tidak bisa berbeda dan urutan nama = urutan waktu.
- `meta.source_label` = `<label>` yang sama (itulah yang tampil di app).
- Manifest tidak pernah ditimpa; versi terbaru = timestamp terbesar.
- Lokasi: `reports/manifests/` (di `.gitignore`, tidak ikut commit).

| Benar | Salah | Alasan |
| --- | --- | --- |
| `media_20261219T084500Z.bvm` | `media.bvm` | tanpa waktu |
| `foto-hp-2026_20261219T084500Z.bvm` | `Foto HP_20261219T084500Z.bvm` | huruf besar dan spasi |
| `media_20261219T084500Z.bvm` | `media_2026-12-19.bvm` | bukan format waktu UTC |

## Membuat
```
python3 -I tools/bv_ref.py ROOT reports/manifests --label media [SUBDIR ...]
```
- Tanpa `SUBDIR`: seluruh `ROOT`. Dengan `SUBDIR`: hanya subfolder itu; `rel_path` tetap relatif ke `ROOT` (`Images/...`) dan dinormalisasi Unicode NFC (Android memakai NFC, macOS NFD).
- `.DS_Store` dilewati. File 0 byte/symlink, atau yang berubah saat di-hash, masuk tabel `errors`, bukan `entry`.
- Meta tambahan: `source_scope` (daftar SUBDIR), `source_bytes`, `tool_version`. Satu baris ringkasan ditambahkan ke `manifest-build.log` di folder keluaran.
- Label tidak valid ditolak. Bentuk lama `bv_ref.py ROOT OUT.bvm` tetap jalan untuk fixture/tes, dengan peringatan bila nama tidak sesuai.

## Memeriksa
```
python3 -I tools/bv_ref.py --check-name media_20261219T084500Z.bvm
```
