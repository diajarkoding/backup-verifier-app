#!/usr/bin/env python3
"""Dataset uji Iterasi 2 untuk Realme X (stdlib saja).

Membuat folder staging dari file Takeout + ground-truth JSON (status yang DIHARAPKAN per file terhadap manifest).
Tidak menulis apa pun ke folder Takeout. Folder staging lalu di-push ke /sdcard/BVTest/i2 oleh tools/i2_prepare_device.sh.

  python3 -I tools/i2_dataset.py TAKEOUT_DIR MANIFEST.bvm STAGING_DIR GROUND_TRUTH.json
"""
import hashlib, json, os, random, shutil, sqlite3, struct, sys, time

C = 16384
DAY = 86400


def fingerprints(path):
    size = os.path.getsize(path)
    full = hashlib.sha256()
    with open(path, "rb") as f:
        if size <= 3 * C:
            data = f.read(); full.update(data)
            return size, full.digest(), hashlib.sha256(b"BVP1" + struct.pack("<Q", size) + data).digest()[:16]
        pf = hashlib.sha256(b"BVP1" + struct.pack("<Q", size))
        for off in (0, (size // 2 // 4096) * 4096, size - C):
            f.seek(off); pf.update(f.read(C))
        f.seek(0)
        while chunk := f.read(1 << 20): full.update(chunk)
    return size, full.digest(), pf.digest()[:16]


def minimal_pdf(pages):
    objs = ["<< /Type /Catalog /Pages 2 0 R >>"]
    kids = " ".join(f"{3 + i * 2} 0 R" for i in range(pages))
    objs.append(f"<< /Type /Pages /Kids [{kids}] /Count {pages} >>")
    for i in range(pages):
        pn = 3 + i * 2
        objs.append(f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 200] /Contents {pn + 1} 0 R /Resources << /Font << /F1 << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> >> >> >>")
        stream = f"BT /F1 24 Tf 40 100 Td (Halaman {i + 1} dari {pages}) Tj ET"
        objs.append(f"<< /Length {len(stream)} >>\nstream\n{stream}\nendstream")
    out = b"%PDF-1.4\n"; offs = []
    for n, o in enumerate(objs, 1):
        offs.append(len(out)); out += f"{n} 0 obj\n{o}\nendobj\n".encode()
    x = len(out)
    out += f"xref\n0 {len(objs) + 1}\n0000000000 65535 f \n".encode() + b"".join(f"{o:010d} 00000 n \n".encode() for o in offs)
    return out + f"trailer\n<< /Size {len(objs) + 1} /Root 1 0 R >>\nstartxref\n{x}\n%%EOF\n".encode()


def main(takeout, manifest, staging, truth_path):
    rnd = random.Random(20261219)
    now = time.time()
    db = sqlite3.connect(manifest)
    known = {(s, bytes(h)) for s, h in db.execute("SELECT size, sha256 FROM entry")}
    partials = {(s, bytes(p)) for s, p in db.execute("SELECT size, partial FROM entry")}
    sizes = {s for s, _ in known}
    jpgs = [r for r in db.execute("SELECT rel_path, size FROM entry WHERE rel_path LIKE '%.jpg' AND size BETWEEN 150000 AND 3000000 ORDER BY rel_path")]
    mp4 = [r for r in db.execute("SELECT rel_path, size FROM entry WHERE rel_path LIKE '%.mp4' ORDER BY size LIMIT 4")]
    png = [r for r in db.execute("SELECT rel_path, size FROM entry WHERE rel_path LIKE '%.png' ORDER BY size LIMIT 1")]
    rnd.shuffle(jpgs)
    pool = iter(jpgs)
    if os.path.exists(staging): shutil.rmtree(staging)
    truth = {}

    def put_copy(dst_rel, src_rel, age_days, flip=False):
        src = os.path.join(takeout, src_rel); dst = os.path.join(staging, dst_rel)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copyfile(src, dst)
        if flip:
            with open(dst, "r+b") as f:  # di luar jendela BVP1 (head/mid/tail) agar lolos tahap 2 lalu gagal di SHA-256 penuh
                f.seek(17000); b = f.read(1); f.seek(17000); f.write(bytes([b[0] ^ 0xFF]))
        t = now - age_days * DAY
        os.utime(dst, (t, t))
        return dst_rel

    def put_bytes(dst_rel, data, age_days):
        dst = os.path.join(staging, dst_rel); os.makedirs(os.path.dirname(dst), exist_ok=True)
        open(dst, "wb").write(data); t = now - age_days * DAY; os.utime(dst, (t, t))
        return dst_rel

    def expect(rel, age_days):
        dst = os.path.join(staging, rel)
        size, h, pf = fingerprints(dst)
        if (size, h) in known: st = "VERIFIED"
        elif size not in sizes: st = "NOT_IN_MANIFEST"
        elif (size, pf) not in partials: st = "NOT_IN_MANIFEST"
        else: st = "MISMATCH"
        cat = {"VERIFIED": "READY" if age_days >= 30 else "RECENT"}.get(st, "UNSAFE")
        truth[rel] = {"status": st, "category": cat, "size": size, "age_days": age_days}

    for i in range(24): expect(put_copy(f"siap/foto_{i:02d}.jpg", next(pool)[0], 60), 60)
    for i in range(8): expect(put_copy(f"baru/foto_{i:02d}.jpg", next(pool)[0], 0), 0)
    for i in range(3): expect(put_copy(f"campur/aman_{i}.jpg", next(pool)[0], 60), 60)
    for i in range(3): expect(put_bytes(f"campur/belum_{i}.jpg", rnd.randbytes(70_000 + i), 60), 60)
    for i in range(3): expect(put_bytes(f"belum/tidak_ada_{i}.jpg", rnd.randbytes(120_000 + i * 7), 60), 60)
    expect(put_bytes("belum/catatan_belum.txt", ("baris uji hapus manual\n" * 40).encode(), 60), 60)
    for i in range(3): expect(put_bytes(f"belum/dalam/anak_{i}.jpg", rnd.randbytes(90_000 + i * 11), 60), 60)
    for i in range(6): expect(put_copy(f"belum/beda-isi/foto_{i}.jpg", next(pool)[0], 60, flip=True), 60)
    # pratinjau: semua jenis
    for i, (rel, _) in enumerate(mp4[:2]): expect(put_copy(f"preview/video_{i}.mp4", rel, 60), 60)
    if png: expect(put_copy("preview/gambar.png", png[0][0], 60), 60)
    expect(put_copy("preview/foto.jpg", next(pool)[0], 60), 60)
    expect(put_bytes("preview/dokumen.pdf", minimal_pdf(3), 60), 60)
    teks = ("Baris uji pratinjau teks: åäö 日本語 — 1234567890\n" * 3000).encode()  # ± 150 KB, melewati batas 64 KB
    expect(put_bytes("preview/catatan.txt", teks, 60), 60)
    expect(put_bytes("preview/arsip.zip", b"PK\x05\x06" + b"\0" * 18, 60), 60)  # ZIP kosong valid: tanpa pratinjau

    summary = {}
    for v in truth.values(): summary[v["category"]] = summary.get(v["category"], 0) + 1
    json.dump({"manifest": os.path.basename(manifest), "files": truth, "summary": summary}, open(truth_path, "w"), indent=1, ensure_ascii=False)
    total = sum(v["size"] for v in truth.values())
    print(f"{len(truth)} file, {total / 1e6:.1f} MB; harapan per kategori (hanya dataset ini): {summary}")


if __name__ == "__main__":
    main(*sys.argv[1:5])
