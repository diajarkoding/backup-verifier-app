#!/usr/bin/env python3
"""Daftar file di folder media yang terindikasi berasal dari Realme X (RMX1903). Hanya MEMBACA.
Pakai: python3 -I list_realme_candidates.py MEDIA_DIR OUT.csv
Bukti: (1) rantai pemindahan dari logs/*_apply.csv, (2) EXIF Make/Model foto, (3) tag video com.android.version, (4) pola nama."""
import csv, glob, os, re, struct, subprocess, sys
from collections import Counter
from concurrent.futures import ThreadPoolExecutor

SKIP_DIRS = {"tools", "logs"}

def origins(media):
    org = {}
    for log in sorted(glob.glob(os.path.join(media, "logs", "*_apply.csv"))):
        with open(log, newline="", encoding="utf-8") as f:
            for r in csv.DictReader(f):
                if r.get("status") in ("MOVE", "DUPLICATE") and r.get("src") and r.get("dest"):
                    org[r["dest"]] = org.get(r["src"], r["src"])
    return org

def exif_make_model(path):
    try:
        with open(path, "rb") as f:
            d = f.read(262144)
        if d[:2] != b"\xff\xd8":
            return None
        i = 2
        while i + 4 <= len(d) and d[i] == 0xFF:
            m, ln = d[i + 1], struct.unpack(">H", d[i + 2:i + 4])[0]
            if m == 0xE1 and d[i + 4:i + 10] == b"Exif\0\0":
                t = d[i + 10:i + 2 + ln]
                e = "<" if t[:2] == b"II" else ">"
                off = struct.unpack(e + "I", t[4:8])[0]
                n = struct.unpack(e + "H", t[off:off + 2])[0]
                out = {}
                for k in range(n):
                    en = t[off + 2 + 12 * k: off + 14 + 12 * k]
                    tag, typ, cnt, val = struct.unpack(e + "HHI4s", en)
                    if tag in (0x010F, 0x0110) and typ == 2:
                        o = struct.unpack(e + "I", val)[0] if cnt > 4 else None
                        raw = t[o:o + cnt] if o is not None else val[:cnt]
                        out[tag] = raw.split(b"\0")[0].decode("latin1").strip()
                return "%s %s" % (out.get(0x010F, ""), out.get(0x0110, ""))
            i += 2 + ln
    except Exception:
        return None
    return None

def video_android(path):
    try:
        r = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format_tags=com.android.version",
                            "-of", "default=nw=1:nk=1", path], capture_output=True, text=True, timeout=30)
        return r.stdout.strip()
    except Exception:
        return ""

PAT = [("kamera_realme", r"^(IMG|VID)\d{14}(_\d+)?\.(jpg|mp4)$"), ("whatsapp", r"^(IMG|VID|AUD|PTT|DOC)-\d{8}-WA\d+"),
       ("screenshot", r"^(Screenshot|Screen_recording)_"), ("kamera_lain", r"^(GT-|ASUS|DSC|PXL|\d{4}-\d\d-\d\d-)")]
def pattern(name):
    for k, p in PAT:
        if re.search(p, name, re.I):
            return k
    return ""

def main(media, out):
    org = origins(media)
    files = []
    for d, ds, fs in os.walk(media):
        ds[:] = [x for x in ds if not (d == media and x in SKIP_DIRS)]
        files += [os.path.join(d, f) for f in fs if f != ".DS_Store"]
    def info(p):
        ext = p.rsplit(".", 1)[-1].lower() if "." in p else ""
        ex = exif_make_model(p) if ext in ("jpg", "jpeg") else None
        va = video_android(p) if ext in ("mp4", "3gp") else ""
        o = org.get(p, "")
        olog = "Backup Realme X" if "Backup Realme X" in o else ("Semua Gambar" if "Semua Gambar" in o else "")
        pat = pattern(os.path.basename(p))
        realme_exif = bool(ex) and re.search(r"RMX1903|realme\s*X\b", ex, re.I) is not None
        if realme_exif: v = "DIAMBIL_REALME_X"                      # EXIF: kamera Realme X
        elif olog == "Backup Realme X" and ex and ex.strip(): v = "TERSIMPAN_DI_REALME_X_DARI_PERANGKAT_LAIN"
        elif olog == "Backup Realme X": v = "TERSIMPAN_DI_REALME_X"  # ada di backup HP; pembuat tak diketahui (video/WA/dokumen)
        elif ex and ex.strip(): v = "BUKAN_REALME_X"
        elif olog == "Semua Gambar": v = "BUKAN_REALME_X"
        elif pat == "kamera_realme": v = "KEMUNGKINAN"
        else: v = "TIDAK_DIKETAHUI"
        st = os.stat(p)
        return [os.path.relpath(p, media), st.st_size, int(st.st_mtime), v, olog, ex or "", va, pat]
    with ThreadPoolExecutor(8) as ex_:
        rows = list(ex_.map(info, files))
    rows.sort(key=lambda r: (r[3], r[0]))
    with open(out, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f); w.writerow(["rel_path", "size", "mtime", "verdict", "log_origin", "exif_make_model", "video_android", "name_pattern"]); w.writerows(rows)
    c = Counter(r[3] for r in rows); s = Counter()
    for r in rows: s[r[3]] += r[1]
    for k in c: print("%-16s %6d file  %8.2f GB" % (k, c[k], s[k] / 1e9))
    print("total", len(rows), "->", out)

if __name__ == "__main__":
    main(sys.argv[1].rstrip("/"), sys.argv[2])
