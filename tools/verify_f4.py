#!/usr/bin/env python3
"""Pembanding independen F4. Pakai: python3 -I verify_f4.py DB_DIR CSV [HARI=30]
Menghitung ulang empat kartu dan 8 folder teratas dari DB Room hasil tarikan (aturan ditulis ulang di sini, bukan dari Kotlin),
lalu mencocokkan CSV ekspor memakai modul csv Python."""
import csv, os, shutil, sqlite3, sys, tempfile, time, collections
db_dir, csv_path = sys.argv[1], sys.argv[2]; days = int(sys.argv[3]) if len(sys.argv) > 3 else 30
tmp = tempfile.mkdtemp()
for f in os.listdir(db_dir): shutil.copy(os.path.join(db_dir, f), tmp)
db = sqlite3.connect(os.path.join(tmp, "backup_verifier.db"))
cut = int(time.time() * 1000) - days * 86400000
rows = db.execute("select relPath,size,lastModified,status,parentDir from local_file").fetchall()
def cat(st, m):
    if st == "VERIFIED": return "READY" if m < cut else "RECENT"
    if st in ("PROBABLE_MATCH", "SIZE_MATCH"): return "PROBABLE"
    if st in ("NOT_IN_MANIFEST", "MISMATCH", "CHANGED_SINCE_HASH", "UNREADABLE"): return "UNSAFE"
    return "EXCLUDED"
cards = collections.defaultdict(lambda: [0, 0]); fold = collections.defaultdict(lambda: collections.defaultdict(lambda: [0, 0]))
for rel, sz, m, st, pd in rows:
    c = cat(st, m); cards[c][0] += 1; cards[c][1] += sz
    if c != "EXCLUDED": fold[pd][c][0] += 1; fold[pd][c][1] += sz
print("KARTU (hitung ulang di Python):")
for c in ("READY", "RECENT", "PROBABLE", "UNSAFE", "EXCLUDED"): print("  %-9s %7d file %8.2f GB" % (c, cards[c][0], cards[c][1] / 1e9))
bad = []
# parentDir harus sama dengan folder induk relPath (untuk baris non-UNREADABLE)
for rel, sz, m, st, pd in rows:
    if st != "UNREADABLE" and pd != rel.rpartition("/")[0]: bad.append("parentDir salah: %r vs %r" % (pd, rel))
tot = {f: sum(v[1] for v in d.values()) for f, d in fold.items()}
print("8 FOLDER TERATAS (GB terbesar):")
for f in sorted(tot, key=lambda k: (-tot[k], k))[:8]:
    d = fold[f]; print("  %-48s %6d file %6.2f GB | siap %d, baru %d, kemungkinan %d, belum aman %d" % (f or "(root)", sum(v[0] for v in d.values()), tot[f] / 1e9, d["READY"][0], d["RECENT"][0], d["PROBABLE"][0], d["UNSAFE"][0]))
# CSV
with open(csv_path, newline="", encoding="utf-8") as fh: data = list(csv.reader(fh))
hdr, body = data[0], data[1:]
print("CSV header:", hdr, "| baris data:", len(body))
if hdr != ["path_relatif", "ukuran_byte", "alasan"]: bad.append("header CSV salah")
if len(body) != cards["UNSAFE"][0]: bad.append("baris CSV %d != kartu Belum aman %d" % (len(body), cards["UNSAFE"][0]))
code = {"NOT_IN_MANIFEST": "tidak_ada_di_backup", "MISMATCH": "isi_berbeda", "CHANGED_SINCE_HASH": "berubah_setelah_hash", "UNREADABLE": "tidak_terbaca"}
want = collections.Counter((rel, str(sz), code[st]) for rel, sz, m, st, pd in rows if st in code)
got = collections.Counter((r[0], r[1], r[2]) for r in body)
if want != got: bad.append("isi CSV != baris DB (selisih %d)" % sum(((want - got) + (got - want)).values()))
if any(r[0].startswith("/") for r in body): bad.append("ada path absolut di CSV")
tricky = [r[0] for r in body if "," in r[0] or '"' in r[0]]
print("path berkoma/berkutip yang selamat di CSV:", len(tricky), tricky[:2])
print("alasan di CSV:", dict(collections.Counter(r[2] for r in body)))
for b in bad: print("  [GAGAL]", b)
print("HASIL:", "LULUS" if not bad else "%d PELANGGARAN" % len(bad)); sys.exit(1 if bad else 0)
