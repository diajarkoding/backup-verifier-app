#!/usr/bin/env python3
"""Buat fixture manifest uji impor (F2): 1 valid (dibuat oleh bv_ref.py) + manifest rusak.
Pakai: python3 -I make_bad_manifests.py OUT_DIR   (butuh tools/bv_ref.py di folder yang sama)"""
import hashlib, os, shutil, sqlite3, subprocess, sys, tempfile
here = os.path.dirname(os.path.abspath(__file__)); out = sys.argv[1]; os.makedirs(out, exist_ok=True)

# data uji: pola i % 251 (sama dengan vektor 4.4)
src = tempfile.mkdtemp()
for n in (1, 16383, 16384, 49152, 49153, 100000):
    open(os.path.join(src, f"f{n}.bin"), "wb").write(bytes(i % 251 for i in range(n)))
ok = os.path.join(out, "ok.bvm")
subprocess.run([sys.executable, "-I", os.path.join(here, "bv_ref.py"), src, ok], check=True, stdout=subprocess.DEVNULL)

def variant(name, edit):
    p = os.path.join(out, name); shutil.copy(ok, p)
    db = sqlite3.connect(p); edit(db); db.commit(); db.execute("VACUUM"); db.close()

def meta(k, v): return lambda db: db.execute("UPDATE meta SET value=? WHERE key=?", (v, k))
variant("min_reader_2.bvm", meta("min_reader_version", "2"))
variant("entry_count_salah.bvm", meta("entry_count", "7"))
variant("hash_algo_blake3.bvm", meta("hash_algo", "blake3"))
variant("created_at_rusak.bvm", meta("created_at", "kemarin"))
variant("trigger.bvm", lambda db: db.execute("CREATE TRIGGER t AFTER INSERT ON entry BEGIN DELETE FROM errors; END"))
variant("view.bvm", lambda db: db.execute("CREATE VIEW v AS SELECT * FROM entry"))
variant("tabel_asing.bvm", lambda db: db.execute("CREATE TABLE evil(x)"))

def no_check(db):  # entry tanpa CHECK constraint -> hash 31 byte lolos skema, harus tetap ditolak isinya
    db.executescript("""DROP INDEX entry_size_partial; DROP INDEX entry_sha; ALTER TABLE entry RENAME TO old;
    CREATE TABLE entry(id INTEGER PRIMARY KEY, size INTEGER NOT NULL, sha256 BLOB NOT NULL, partial BLOB NOT NULL, rel_path TEXT NOT NULL, mtime_ms INTEGER, mime TEXT);
    INSERT INTO entry SELECT * FROM old; DROP TABLE old;
    CREATE INDEX entry_size_partial ON entry(size, partial); CREATE INDEX entry_sha ON entry(sha256);""")
    return db
def hash31(db): no_check(db); db.execute("UPDATE entry SET sha256 = substr(sha256,1,31) WHERE id=1")
def partial15(db): no_check(db); db.execute("UPDATE entry SET partial = substr(partial,1,15) WHERE id=2")
def size_text(db): no_check(db); db.execute("UPDATE entry SET size='abc' WHERE id=3")
variant("hash_31_byte.bvm", hash31); variant("partial_15_byte.bvm", partial15); variant("size_bukan_angka.bvm", size_text)

# bukan SQLite / terpotong / korup
open(os.path.join(out, "bukan_sqlite.bvm"), "wb").write(b"ini bukan database sqlite" * 100)
data = open(ok, "rb").read(); open(os.path.join(out, "terpotong.bvm"), "wb").write(data[:len(data) // 2])
b = bytearray(data)
for pg in range(1, len(b) // 4096):
    for i in range(pg * 4096 + 2500, pg * 4096 + 4090): b[i] = 0xFF   # area isi sel (ujung halaman); header file utuh
open(os.path.join(out, "korup_halaman.bvm"), "wb").write(bytes(b))
print(sorted(os.listdir(out)))
