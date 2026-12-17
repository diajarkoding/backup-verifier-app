#!/usr/bin/env python3
"""Dataset skenario F3. Pakai: python3 -I make_scenario_dataset.py OUT_DIR ASSET_DIR
OUT_DIR/phone (hanya untuk inspeksi; tes membuat dataset sendiri dari ASSET_DIR/dataset.json di folder milik app);
ASSET_DIR/scenario.bvm + expected.json (sisi laptop + hasil yang diharapkan).
Manifest dibuat oleh bv_ref.py (referensi independen dari kode Kotlin)."""
import json, os, random, shutil, subprocess, sys, tempfile
here = os.path.dirname(os.path.abspath(__file__)); out, assets = sys.argv[1], sys.argv[2]
shutil.rmtree(out, ignore_errors=True); os.makedirs(assets, exist_ok=True)
phone, backup = os.path.join(out, "phone"), os.path.join(out, "backup")
M64 = (1 << 64) - 1
def blob(seed, n):
    """Generator deterministik xorshift64 (sama persis dengan DatasetFactory.kt); prefix-konsisten."""
    x = ((seed * 0x9E3779B97F4A7C15 + 0x1234567) & M64) or 1
    out = bytearray(n)
    for i in range(n):
        x ^= (x << 13) & M64; x ^= x >> 7; x ^= (x << 17) & M64
        out[i] = (x >> 24) & 0xFF
    return bytes(out)
def w(base, rel, data):
    p = os.path.join(base, rel); os.makedirs(os.path.dirname(p), exist_ok=True); open(p, "wb").write(data)
MB3 = 1024 * 1024  # 1 MiB (>48 KiB): jendela head [0,16K), mid [512K,528K), tail [1008K,1M)
L1, L2, L3, L4, L5 = (blob(i, MB3) for i in range(1, 6)); S = [blob(100 + i, 30000) for i in range(6)]
def flip(d, off): b = bytearray(d); b[off] ^= 0xFF; return bytes(b)
# --- sisi backup (laptop): yang masuk manifest
for rel, d in {"b/small_rename.bin": S[0], "b/large_rename.bin": L1, "deep/er/moved_large.bin": L2, "deep/er/moved_small.bin": S[1],
               "edit_head.bin": L3, "edit_outside.bin": L4, "truncated.bin": L5, "dup_large.bin": L1 + b"x", "dup_small.bin": S[2],
               "exact_48k.bin": blob(7, 49152), "over_48k.bin": blob(8, 49153), "small_edited.bin": S[3], "hidden_in_dot.bin": blob(9, MB3),
               "in_android_dir.bin": blob(10, MB3), "recent.bin": blob(11, 20000)}.items():
    w(backup, rel, d)
# --- sisi HP
exp = {}
spec = []
def ph(rel, d, status, seed=None, size=None, flip_at=None, append=""):
    w(phone, rel, d); exp[rel] = status
    spec.append({"rel": rel, "seed": seed, "size": size, "flip": flip_at, "append": append})
ph("small_renamed.dat", S[0], "VERIFIED", 100, 30000)
ph("large_renamed.jpg", L1, "PROBABLE_MATCH", 1, MB3)
ph("x/moved_large.bin", L2, "PROBABLE_MATCH", 2, MB3)
ph("x/moved_small.bin", S[1], "VERIFIED", 101, 30000)
ph("edit_head.bin", flip(L3, 100), "NOT_IN_MANIFEST", 3, MB3, 100)            # 1 byte di jendela head
ph("edit_outside.bin", flip(L4, 300_000), "PROBABLE_MATCH", 4, MB3, 300_000)      # di luar 3 jendela: tahap 2 tidak bisa melihat (tahap 3 nanti MISMATCH)
ph("truncated.bin", L5[: MB3 - 100_000], "NOT_IN_MANIFEST", 5, MB3 - 100_000)
ph("dup/copy1.bin", L1 + b"x", "PROBABLE_MATCH", 1, MB3, None, "x"); ph("dup/copy2.bin", L1 + b"x", "PROBABLE_MATCH", 1, MB3, None, "x")
ph("dup/s1.bin", S[2], "VERIFIED", 102, 30000); ph("dup/s2.bin", S[2], "VERIFIED", 102, 30000)
ph("zero.bin", b"", "EXCLUDED", 0, 0)
ph("exact_48k.bin", blob(7, 49152), "VERIFIED", 7, 49152)
ph("over_48k.bin", blob(8, 49153), "PROBABLE_MATCH", 8, 49153)
ph("small_edited.bin", flip(S[3], 12345), "NOT_IN_MANIFEST", 103, 30000, 12345)
ph("not_in_backup.bin", blob(12, 777_777), "NOT_IN_MANIFEST", 12, 777_777)
ph("recent.bin", blob(11, 20000), "CHANGED_SINCE_HASH", 11, 20000)            # mtime = sekarang (diatur di test)
ph(".hidden/secret.bin", blob(9, MB3), "ABSENT", 9, MB3)
ph("Android/data/app.bin", blob(10, MB3), "ABSENT", 10, MB3)
subprocess.run([sys.executable, "-I", os.path.join(here, "bv_ref.py"), backup, os.path.join(assets, "scenario.bvm")], check=True)
json.dump(exp, open(os.path.join(assets, "expected.json"), "w"), indent=1, sort_keys=True)
json.dump(spec, open(os.path.join(assets, "dataset.json"), "w"), indent=1)
print(len(exp), "skenario; dataset HP:", phone)
