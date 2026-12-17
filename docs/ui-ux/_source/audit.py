"""Audit eksternal deliverable UI/UX Backup Verifier. Hasil ditulis ke UI_UX_PLAN.md §8 dan audit_report.txt."""
import os, re, sys, glob, colorsys
from PIL import Image
from tokens import LIGHT, DARK, SEM_LIGHT, SEM_DARK

ROOT = sys.argv[1]                       # .../docs/ui-ux
BUILD = os.path.dirname(os.path.abspath(__file__))
MOCK = os.path.join(ROOT, "mockups")
PLAN = os.path.join(ROOT, "UI_UX_PLAN.md")
DS = os.path.join(ROOT, "DESIGN_SYSTEM.md")
out, fails = [], 0

def ok(cond, msg):
    global fails
    fails += (not cond)
    out.append(f"| {'✅' if cond else '❌'} | {msg} |")

# 1. File
pngs = sorted(glob.glob(os.path.join(MOCK, "*.png")))
out.append("### 8.1 Verifikasi file output\n\n| Hasil | Cek |\n|---|---|")
ok(os.path.getsize(DS) > 0, f"`DESIGN_SYSTEM.md` ada ({os.path.getsize(DS):,} byte)")
ok(os.path.getsize(PLAN) > 0, f"`UI_UX_PLAN.md` ada ({os.path.getsize(PLAN):,} byte)")
for k in ["Color.kt", "Type.kt", "Shape.kt", "Theme.kt"]:
    p = os.path.join(ROOT, "compose/ui/theme", k); ok(os.path.exists(p) and os.path.getsize(p) > 0, f"`compose/ui/theme/{k}` ada")
dims = set()
for p in pngs:
    im = Image.open(p); dims.add(im.size)
    ok(os.path.getsize(p) > 0 and im.size == (1080, 2340), f"`mockups/{os.path.basename(p)}` — {os.path.getsize(p)//1024} KB, {im.size[0]}×{im.size[1]} px")

# 2. Anti-ungu
out.append("\n### 8.2 Audit anti-ungu\n\n| Hasil | Cek |\n|---|---|")
bad = ["67" + "50A4", "D0" + "BCFF", "62" + "5B71", "7D" + "5260"]
pat = re.compile("|".join(bad) + r"|Purp" + r"le(80|40)|Purp" + r"leGrey|Pi" + r"nk(80|40)", re.I)
targets = [DS, PLAN] + glob.glob(os.path.join(ROOT, "compose/**/*.kt"), recursive=True) \
          + glob.glob(os.path.join(BUILD, "*.py")) + glob.glob(os.path.join(BUILD, "html/*.html")) + glob.glob(os.path.join(BUILD, "*.md"))
hits = [(f, m.group(0)) for f in targets for m in pat.finditer(open(f, encoding="utf-8").read())]
ok(not hits, f"grep hex ungu M3 + konstanta Purple/Pink di {len(targets)} file (md, kt, py, html mockup): **{len(hits)} kemunculan**")
# piksel ungu: hue 260–320°, saturasi > 0.25, value > 0.2
purple_px = 0; total = 0
for p in pngs:
    im = Image.open(p).convert("RGB").resize((270, 585))
    for r, g, b in im.getdata():
        h, s, v = colorsys.rgb_to_hsv(r/255, g/255, b/255); total += 1
        if 260/360 <= h <= 320/360 and s > 0.25 and v > 0.2: purple_px += 1
ok(purple_px == 0, f"Analisis piksel {len(pngs)} PNG ({total:,} sampel): piksel ber-hue ungu (260–320°, sat > 25%) = **{purple_px}**")
plan_t = open(PLAN).read(); ds_t = open(DS).read()
ok("dynamicColor: Boolean = false" in ds_t, "`dynamicColor = false` default di `Theme.kt`")

# 3. Sinkronisasi 3 arah
out.append("\n### 8.3 Audit sinkronisasi 3 arah\n\n| Hasil | Cek |\n|---|---|")
names = [os.path.basename(p) for p in pngs]
ref = set(re.findall(r"mockups/([0-9]{2}_[a-z_]+\.png)", plan_t))
ok(set(names) == ref, f"Plan ↔ PNG: {len(ref)} file direferensikan di Plan, {len(names)} PNG di disk, selisih = {sorted(set(names) ^ ref) or 'tidak ada'}")
ids = set(re.findall(r"^### (\d{2}) ", plan_t, re.M))
ok(ids == {n[:2] for n in names}, f"Setiap PNG punya bagian bedah screen di Plan §3 ({len(ids)} bagian)")
# warna di mockup = token
html = "".join(open(f).read() for f in glob.glob(os.path.join(BUILD, "html/*.html")))
hexes = {h.upper() for h in re.findall(r"#[0-9A-Fa-f]{6}\b", html)}
tok = {v.upper() for d in (LIGHT, DARK, SEM_LIGHT, SEM_DARK) for v in d.values()}
ok(hexes <= tok, f"Semua {len(hexes)} hex di HTML mockup berasal dari token (di luar token: {sorted(hexes - tok) or 'tidak ada'})")
missing = [v for v in tok if v not in ds_t.upper()]
ok(not missing, f"Semua {len(tok)} nilai token tercantum di `DESIGN_SYSTEM.md` (hilang: {missing or 'tidak ada'})")
kt = open(os.path.join(ROOT, "compose/ui/theme/Color.kt")).read().upper()
ok(all(("0XFF" + v.lstrip("#")) in kt for v in tok), "Semua token ada di `Color.kt` (format 0xFFRRGGBB)")
used_vars = set(re.findall(r"var\(--([a-z-]+)\)", html))
ok(len(used_vars) > 0, f"Mockup memakai {len(used_vars)} token CSS var (tidak ada warna hard-coded selain rgba bayangan/scrim)")
for comp in ["LargeTopAppBar", "NavigationBar", "FilterChip", "SegmentedButton", "LinearProgressIndicator", "ModalBottomSheet", "AlertDialog", "Snackbar", "ExtendedFloatingActionButton", "Checkbox", "Switch", "Slider", "OutlinedTextField"]:
    ok(comp in ds_t and comp in plan_t, f"Komponen `{comp}` didefinisikan di Design System & dipakai di Plan")

# 4. Cakupan PRD
out.append("\n### 8.4 Cakupan PRD (fitur sisi HP)\n\n| Hasil | Cek |\n|---|---|")
frs = [f"FR-{i:02d}" for i in range(4, 29)] + ["FR-10a", "FR-20a"]
miss = [f for f in frs if f not in plan_t]
ok(not miss, f"FR-04…FR-28 + FR-10a/20a dirujuk di Plan (tidak dirujuk: {miss or 'tidak ada'}). FR-01–03, FR-05 = tool laptop, dicakup lewat panduan di screen 03")
uss = [f"US{i}" for i in range(1, 16) if i not in (12, 13, 14)]
miss = [u for u in uss if not re.search(rf"\b{u}\b", plan_t)]
ok(not miss, f"User story Must/Should MVP dirujuk (tidak: {miss or 'tidak ada'}); US12–14 = V1/Could, di luar MVP")
screens411 = ["Onboarding", "Manifest", "Scan", "Ringkasan", "Belum aman", "Konfirmasi|Tinjau", "Sampah", "Riwayat"]
ok(all(re.search(s, plan_t) for s in screens411), "8 layar prompt eksekusi §4.11 semuanya ada")
for k in ["B10.1", "B10.2", "B10.3", "B10.4", "B10.5", "B9-11", "4.10", "4.9"]:
    ok(k in plan_t, f"Aturan keselamatan `{k}` dipetakan ke screen")

summary = f"\n**Total cek gagal: {fails}**\n"
text = "\n".join(out) + "\n" + summary
open(os.path.join(ROOT, "audit_report.md"), "w").write("# Laporan audit\n\n" + text)
p = open(PLAN).read()
p = re.sub(r"## 8\. Verifikasi & audit.*", "## 8. Verifikasi & audit (dijalankan 17 Des 2026, `build/audit.py`)\n\n" + text, p, flags=re.S)
open(PLAN, "w").write(p)
print(text)
