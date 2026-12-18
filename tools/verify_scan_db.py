#!/usr/bin/env python3
"""Pembanding independen hasil scan. Pakai: python3 -I verify_scan_db.py DB_DIR MANIFEST.bvm [CANDIDATES.csv]
DB_DIR berisi backup_verifier.db (+ -wal, -shm bila ada). Tidak mengubah apa pun; semua dibuka read-only/immutable di salinan."""
import csv, sqlite3, sys, os, shutil, tempfile, collections
db_dir, mf = sys.argv[1], sys.argv[2]; cand = sys.argv[3] if len(sys.argv) > 3 else None
tmp = tempfile.mkdtemp()
for f in os.listdir(db_dir): shutil.copy(os.path.join(db_dir, f), tmp)
db = sqlite3.connect(os.path.join(tmp, "backup_verifier.db")); m = sqlite3.connect("file:%s?mode=ro" % mf, uri=True)
ROOT = "/storage/emulated/0/"; SMALL = 49152; bad = []
def fail(msg): bad.append(msg); print("  [GAGAL]", msg)

print("sesi:", db.execute("select scanGen,state,filesSeen,bytesRead from scan_session").fetchall())
cnt = db.execute("select status,count(*),coalesce(sum(size),0) from local_file group by 1 order by 2 desc").fetchall()
for s, n, b in cnt: print("  %-20s %8d file %9.2f GB" % (s, n, b / 1e9))
tot = db.execute("select count(*) from local_file").fetchone()[0]; print("  total baris:", tot)

# 1) VERIFIED: (size, fullHash 32 byte) ada di manifest (file kecil dari tahap 2, file besar dari tahap 3)
rows = db.execute("select path,size,fullHash,matchedRelPath from local_file where status='VERIFIED'").fetchall()
for p, sz, fh, rel in rows:
    # File > 48 KiB boleh VERIFIED hanya bila SHA-256 penuh dihitung (tahap 3 / verifikasi otomatis): fullHash wajib ada dan cocok.
    if fh is None or len(fh) != 32 or not m.execute("select 1 from entry where size=? and sha256=?", (sz, fh)).fetchone(): fail("VERIFIED tanpa pasangan (size,sha256) di manifest: " + p)
print("VERIFIED diperiksa:", len(rows))
# 1b) alasan NOT_IN_MANIFEST konsisten dengan manifest (NO_SIZE => ukuran tak ada; SAME_SIZE_* => ukuran ada)
msizes = {r[0] for r in m.execute("select distinct size from entry")}
for p, sz, err in db.execute("select path,size,error from local_file where status='NOT_IN_MANIFEST'").fetchall():
    if err == "NO_SIZE" and sz in msizes: fail("NO_SIZE tapi ukuran ada di manifest: " + p)
    if err in ("SAME_SIZE_DIFF_PARTIAL", "SAME_SIZE_DIFF_HASH") and sz not in msizes: fail("%s tapi ukuran tak ada di manifest: %s" % (err, p))
# 2) PROBABLE_MATCH: (size, partial) ada di manifest; tak punya fullHash
rows = db.execute("select path,size,partialHash,fullHash from local_file where status='PROBABLE_MATCH'").fetchall()
for p, sz, ph, fh in rows:
    if sz <= SMALL: fail("PROBABLE_MATCH untuk file kecil: " + p)
    if ph is None or not m.execute("select 1 from entry where size=? and partial=?", (sz, ph)).fetchone(): fail("PROBABLE tanpa pasangan (size,partial): " + p)
print("PROBABLE_MATCH diperiksa:", len(rows))
# 3) NOT_IN_MANIFEST konsisten
sizes = {r[0] for r in m.execute("select distinct size from entry")}; fulls = {(r[0], bytes(r[1])) for r in m.execute("select size,sha256 from entry")}
parts = {(r[0], bytes(r[1])) for r in m.execute("select size,partial from entry")}
n = 0
for p, sz, ph, fh in db.execute("select path,size,partialHash,fullHash from local_file where status='NOT_IN_MANIFEST'"):
    n += 1
    if ph is None:
        if sz in sizes: fail("NOT_IN_MANIFEST tanpa PF padahal ukuran ada di manifest: " + p)
    elif sz <= SMALL and fh is not None:
        if (sz, bytes(fh)) in fulls: fail("NOT_IN_MANIFEST padahal hash penuh ada di manifest: " + p)
    elif (sz, bytes(ph)) in parts: fail("NOT_IN_MANIFEST padahal (size,partial) ada: " + p)
print("NOT_IN_MANIFEST diperiksa:", n)
# 4) pengecualian: Android/ di root, folder berawalan titik; file 0 byte
for (p,) in db.execute("select path from local_file where status<>'UNREADABLE'"):
    rel = p[len(ROOT):] if p.startswith(ROOT) else p
    parts_ = rel.split("/")
    if parts_[0].lower() == "android" or any(x.startswith(".") for x in parts_[:-1]): fail("path terlarang dipindai: " + p)
for (p,) in db.execute("select path from local_file where size=0 and status<>'EXCLUDED'"): fail("0 byte bukan EXCLUDED: " + p)
print("UNREADABLE:", [(r[0][-60:], r[1][:60]) for r in db.execute("select path,error from local_file where status='UNREADABLE' limit 8")])

# 5) sebaran terhadap daftar kandidat Realme X (berdasarkan rel_path manifest = rel_path di Media)
if cand:
    verdict = {r["rel_path"]: r["verdict"] for r in csv.DictReader(open(cand))}
    matched = collections.Counter(); seen = set()
    for (rel,) in db.execute("select matchedRelPath from local_file where status in ('VERIFIED','PROBABLE_MATCH') and matchedRelPath is not null"): seen.add(rel)
    for rel, v in verdict.items(): matched[(v, rel in seen)] += 1
    print("Kandidat Media (manifest) yang SEKARANG MASIH ADA di HP (cocok):")
    for v in sorted({k[0] for k in matched}): print("  %-45s masih di HP: %6d  tidak ada di HP: %6d" % (v, matched[(v, True)], matched[(v, False)]))
print("HASIL:", "LULUS semua invarian" if not bad else "%d PELANGGARAN" % len(bad)); sys.exit(1 if bad else 0)
