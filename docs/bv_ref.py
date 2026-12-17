#!/usr/bin/env python3
"""Referensi manifest Backup Verifier v1 (stdlib saja). Pakai: python3 bv_ref.py FOLDER_BACKUP manifest.bvm"""
import hashlib, os, sqlite3, struct, sys, time
C = 16384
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
def main(root, out):
    if os.path.exists(out): os.remove(out)
    db = sqlite3.connect(out)
    db.executescript("""PRAGMA journal_mode=DELETE; PRAGMA page_size=4096;
    CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID;
    CREATE TABLE entry(id INTEGER PRIMARY KEY, size INTEGER NOT NULL,
      sha256 BLOB NOT NULL CHECK(length(sha256)=32), partial BLOB NOT NULL CHECK(length(partial)=16),
      rel_path TEXT NOT NULL, mtime_ms INTEGER, mime TEXT);
    CREATE TABLE errors(rel_path TEXT NOT NULL, reason TEXT NOT NULL);""")
    n = 0
    for d, _, files in os.walk(root, followlinks=False):
        for name in files:
            p = os.path.join(d, name); rel = os.path.relpath(p, root).replace(os.sep, "/")
            try:
                if os.path.islink(p) or os.path.getsize(p) == 0:
                    db.execute("INSERT INTO errors VALUES(?,?)", (rel, "symlink/0 byte")); continue
                s, h, pf = fingerprints(p)
                db.execute("INSERT INTO entry(size,sha256,partial,rel_path,mtime_ms) VALUES(?,?,?,?,?)",
                           (s, h, pf, rel, int(os.path.getmtime(p) * 1000))); n += 1
            except OSError as e:
                db.execute("INSERT INTO errors VALUES(?,?)", (rel, str(e)))
    meta = {"format_version": "1", "min_reader_version": "1", "hash_algo": "sha256", "partial_spec": "BVP1",
            "created_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "tool_version": "ref-py-1",
            "source_label": os.path.basename(os.path.abspath(root)), "entry_count": str(n)}
    db.executemany("INSERT INTO meta VALUES(?,?)", meta.items())
    db.executescript("CREATE INDEX entry_size_partial ON entry(size, partial); CREATE INDEX entry_sha ON entry(sha256);")
    db.commit(); db.execute("VACUUM"); db.close()
    print(f"{n} entri -> {out}")
if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
