#!/usr/bin/env python3
"""Referensi manifest Backup Verifier v1 (stdlib saja).

Pakai (disarankan, nama file otomatis sesuai konvensi docs/penamaan-manifest.md):
  python3 -I bv_ref.py ROOT OUT_DIR --label LABEL [SUBDIR ...]
     -> OUT_DIR/<label>_<YYYYMMDD>T<HHMMSS>Z.bvm   (waktu UTC = meta.created_at; tidak pernah menimpa)
Bentuk lama (tetap didukung, dipakai skrip fixture):
  python3 -I bv_ref.py ROOT OUT.bvm [SUBDIR ...]
Periksa nama:
  python3 -I bv_ref.py --check-name NAMA.bvm
"""
import argparse, hashlib, os, re, sqlite3, struct, sys, time, unicodedata
C = 16384
LABEL_RE = re.compile(r"^[a-z0-9-]{1,32}$")
NAME_RE = re.compile(r"^([a-z0-9-]{1,32})_(\d{8})T(\d{6})Z\.bvm$")
SKIP_NAMES = {".DS_Store"}  # metadata macOS; tidak pernah ada di HP
TOOL_VERSION = "ref-py-2"


def fingerprints(path):
    size = os.path.getsize(path)
    full = hashlib.sha256()
    with open(path, "rb") as f:
        if size <= 3 * C:
            data = f.read()
            full.update(data)
            pf = hashlib.sha256(b"BVP1" + struct.pack("<Q", size) + data).digest()[:16]
            return size, full.digest(), pf
        pf = hashlib.sha256(b"BVP1" + struct.pack("<Q", size))
        for off in (0, (size // 2 // 4096) * 4096, size - C):
            f.seek(off); pf.update(f.read(C))
        f.seek(0)
        while chunk := f.read(1 << 20):
            full.update(chunk)
    return size, full.digest(), pf.digest()[:16]


def check_name(name):
    """Kembalikan (label, created_at_iso) bila nama sesuai konvensi, selain itu None."""
    m = NAME_RE.match(os.path.basename(name))
    if not m: return None
    d, t = m.group(2), m.group(3)
    return m.group(1), f"{d[:4]}-{d[4:6]}-{d[6:]}T{t[:2]}:{t[2:4]}:{t[4:]}Z"


def walk_files(root, subdirs):
    """(path, rel NFC) untuk file di bawah SUBDIR (atau seluruh ROOT bila kosong). Urutan deterministik."""
    bases = [os.path.join(root, s) for s in subdirs] if subdirs else [root]
    for base in bases:
        if not os.path.isdir(base) or os.path.islink(base):
            sys.exit(f"SUBDIR tidak ada atau symlink: {base}")
        for d, dirs, files in os.walk(base, followlinks=False):
            dirs.sort()
            for name in sorted(files):
                if name in SKIP_NAMES: continue
                p = os.path.join(d, name)
                yield p, unicodedata.normalize("NFC", os.path.relpath(p, root).replace(os.sep, "/"))


def main(root, out, subdirs, label, created_ts):
    created_at = time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime(created_ts))
    t0 = time.time()
    if os.path.exists(out): os.remove(out)
    db = sqlite3.connect(out)
    db.executescript("""PRAGMA journal_mode=DELETE; PRAGMA page_size=4096;
    CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID;
    CREATE TABLE entry(id INTEGER PRIMARY KEY, size INTEGER NOT NULL,
      sha256 BLOB NOT NULL CHECK(length(sha256)=32), partial BLOB NOT NULL CHECK(length(partial)=16),
      rel_path TEXT NOT NULL, mtime_ms INTEGER, mime TEXT);
    CREATE TABLE errors(rel_path TEXT NOT NULL, reason TEXT NOT NULL);""")
    n = nerr = total_bytes = 0
    for p, rel in walk_files(root, subdirs):
        try:
            if os.path.islink(p) or os.path.getsize(p) == 0:
                db.execute("INSERT INTO errors VALUES(?,?)", (rel, "symlink/0 byte")); nerr += 1; continue
            st0 = os.stat(p)
            s, h, pf = fingerprints(p)
            st1 = os.stat(p)
            if (st0.st_size, st0.st_mtime_ns) != (st1.st_size, st1.st_mtime_ns) or s != st0.st_size:
                db.execute("INSERT INTO errors VALUES(?,?)", (rel, "berubah saat di-hash")); nerr += 1; continue
            db.execute("INSERT INTO entry(size,sha256,partial,rel_path,mtime_ms) VALUES(?,?,?,?,?)",
                       (s, h, pf, rel, int(st1.st_mtime * 1000))); n += 1; total_bytes += s
        except OSError as e:
            db.execute("INSERT INTO errors VALUES(?,?)", (rel, str(e))); nerr += 1
    meta = {"format_version": "1", "min_reader_version": "1", "hash_algo": "sha256", "partial_spec": "BVP1",
            "created_at": created_at, "tool_version": TOOL_VERSION, "source_label": label,
            "entry_count": str(n), "source_bytes": str(total_bytes)}
    if subdirs: meta["source_scope"] = ",".join(subdirs)
    db.executemany("INSERT INTO meta VALUES(?,?)", meta.items())
    db.executescript("CREATE INDEX entry_size_partial ON entry(size, partial); CREATE INDEX entry_sha ON entry(sha256);")
    db.commit(); db.execute("VACUUM"); db.close()
    dur = time.time() - t0
    print(f"{n} entri, {nerr} error -> {out}")
    try:
        with open(os.path.join(os.path.dirname(os.path.abspath(out)), "manifest-build.log"), "a") as lg:
            lg.write(f"{created_at} {os.path.basename(out)} entri={n} error={nerr} bytes={total_bytes} durasi={dur:.0f}s\n")
    except OSError:
        pass
    return n, nerr


if __name__ == "__main__":
    if len(sys.argv) >= 2 and sys.argv[1] == "--check-name":
        r = check_name(sys.argv[2]) if len(sys.argv) > 2 else None
        print(f"OK label={r[0]} created_at={r[1]}" if r else "NAMA TIDAK SESUAI: <label>_<YYYYMMDD>T<HHMMSS>Z.bvm, label [a-z0-9-]{1,32}")
        sys.exit(0 if r else 1)
    ap = argparse.ArgumentParser(description="Buat manifest .bvm (format v1)")
    ap.add_argument("root"); ap.add_argument("out", help="folder keluaran (nama otomatis) atau file .bvm eksplisit")
    ap.add_argument("subdirs", nargs="*"); ap.add_argument("--label")
    a = ap.parse_args()
    now = int(time.time())
    if a.out.endswith(".bvm"):  # bentuk lama
        label = a.label or os.path.basename(os.path.abspath(a.root))
        if not check_name(a.out) or not LABEL_RE.match(label):
            print("PERINGATAN: nama/label tidak sesuai konvensi (lihat docs/penamaan-manifest.md)", file=sys.stderr)
        os.makedirs(os.path.dirname(os.path.abspath(a.out)), exist_ok=True)
        main(a.root, a.out, a.subdirs, label, now)
    else:
        if not a.label or not LABEL_RE.match(a.label):
            sys.exit("--label wajib dan harus cocok [a-z0-9-]{1,32} (huruf kecil ASCII, tanpa spasi)")
        os.makedirs(a.out, exist_ok=True)
        name = f"{a.label}_{time.strftime('%Y%m%dT%H%M%SZ', time.gmtime(now))}.bvm"
        dest = os.path.join(a.out, name)
        if os.path.exists(dest): sys.exit(f"sudah ada, tidak menimpa: {dest}")
        main(a.root, dest, a.subdirs, a.label, now)
