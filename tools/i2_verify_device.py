#!/usr/bin/env python3
"""Pemeriksa hasil uji Iterasi 2 di perangkat (stdlib saja; hanya BACA). Butuh build debug (run-as) dan adb.

  python3 -I tools/i2_verify_device.py scan [--device SERIAL] [--truth reports/i2/ground-truth.json]
      Bandingkan status local_file untuk file dataset dengan harapan di ground-truth.json (setelah pindai + verifikasi otomatis).
  python3 -I tools/i2_verify_device.py log [--device SERIAL] [--truth ...]
      Tampilkan deletion_log untuk dataset (jenis, metode, hasil), dan apakah tiap file masih ada di HP / di sampah.
  python3 -I tools/i2_verify_device.py db [--device SERIAL]
      Versi skema, integrity_check, jumlah baris deletion_log (cek migrasi).
"""
import argparse, json, os, sqlite3, subprocess, sys, tempfile

PKG = "com.diajarkoding.backupverifier"
ROOT = "/storage/emulated/0/BVTest/i2/"


def adb(dev, *a, binary=False):
    return subprocess.run(["adb", "-s", dev, *a], capture_output=True, check=False).stdout if binary else subprocess.run(["adb", "-s", dev, *a], capture_output=True, text=True).stdout


def pull_db(dev):
    d = tempfile.mkdtemp(prefix="i2db-")
    for f in ("backup_verifier.db", "backup_verifier.db-wal", "backup_verifier.db-shm"):
        data = adb(dev, "exec-out", "run-as", PKG, "cat", f"databases/{f}", binary=True)
        if data: open(os.path.join(d, f), "wb").write(data)
    return sqlite3.connect(os.path.join(d, "backup_verifier.db"))


def exists(dev, path): return adb(dev, "shell", f'test -e "{path}" && echo Y || echo N').strip() == "Y"


def main():
    ap = argparse.ArgumentParser(); ap.add_argument("mode", choices=["scan", "log", "db"])
    ap.add_argument("--device", default=os.environ.get("ANDROID_SERIAL", "8d7034a5")); ap.add_argument("--truth", default="reports/i2/ground-truth.json")
    a = ap.parse_args(); db = pull_db(a.device)
    if a.mode == "db":
        print("user_version", db.execute("pragma user_version").fetchone()[0], "| integrity", db.execute("pragma integrity_check").fetchone()[0])
        print("deletion_log:", db.execute("select count(*), sum(kind='VERIFIED'), sum(kind='MANUAL_UNVERIFIED'), sum(sha256 is null) from deletion_log").fetchone(), "(total, VERIFIED, MANUAL, tanpa sha256)")
        print("manifest:", db.execute("select id,label,entryCount from manifest").fetchall()); return 0
    truth = json.load(open(a.truth))["files"]
    if a.mode == "scan":
        bad = 0; seen = {}
        for rel, t in truth.items():
            r = db.execute("select status, error from local_file where path=?", (ROOT + rel,)).fetchone()
            got = r[0] if r else "(tidak ada di indeks)"
            seen[(t["status"], got)] = seen.get((t["status"], got), 0) + 1
            if got != t["status"]:
                bad += 1; print(f"BEDA  {rel}: harapan {t['status']}, hasil {got} {r[1] if r else ''}")
        print("harapan -> hasil:", {f"{k[0]}->{k[1]}": v for k, v in sorted(seen.items())})
        print("LULUS" if bad == 0 else f"GAGAL: {bad} dari {len(truth)} berbeda"); return 1 if bad else 0
    rows = db.execute("select id,kind,method,outcome,originalPath,trashPath,error from deletion_log where originalPath like ? order by id", (ROOT + "%",)).fetchall()
    for id_, kind, m, o, p, tp, err in rows:
        print(f"#{id_} {kind:17} {m:16} {o:15} {p.replace(ROOT, '')}" + (f"  [{err}]" if err else "") + (f"  sampah:{'ada' if tp and exists(a.device, tp) else 'tidak'}" if tp else ""))
    print("--- keberadaan file dataset di HP")
    gone = [rel for rel in truth if not exists(a.device, ROOT + rel)]
    print(f"{len(truth) - len(gone)} ada, {len(gone)} tidak ada"); [print("  hilang:", g) for g in gone]
    return 0


if __name__ == "__main__": sys.exit(main())
