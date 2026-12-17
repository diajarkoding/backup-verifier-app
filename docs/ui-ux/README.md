# docs/ui-ux — Backup Verifier

Ekstrak ke root repo `BackupVerifier/` sehingga isinya berada di `docs/ui-ux/`.

| Path | Isi |
|---|---|
| `DESIGN_SYSTEM.md` | Token warna (light/dark + kontras WCAG), status semantik, tipografi + `tnum`, shape/elevation/spacing, komponen M3 & state, kode Compose |
| `UI_UX_PLAN.md` | IA & navigation graph (Mermaid), inventaris screen ↔ PRD ↔ mockup, bedah 18 screen, Safety UX, aksesibilitas, performa, hasil audit |
| `mockups/01…18_*.png` | Mockup full-screen 1080×2340 px (360×780 dp @3x, layar Realme X) |
| `compose/ui/theme/*.kt` | `Color.kt`, `Type.kt`, `Shape.kt`, `Theme.kt` siap disalin ke `ui/theme/` (ganti `package`) |
| `audit_report.md` | Hasil audit file, anti-ungu, sinkronisasi 3 arah, cakupan PRD |
| `_source/` | Generator: `tokens.py` (sumber tunggal warna), `mockgen.py` (HTML/CSS → PNG via Playwright + Chrome), `gen_ds.py`, `audit.py` |

Regenerasi (butuh Python 3, Playwright, Chrome):

```bash
cd docs/ui-ux/_source
python3 tokens.py                 # cek kontras
python3 mockgen.py ../mockups     # render PNG
python3 gen_ds.py ..              # DESIGN_SYSTEM.md + .kt
python3 audit.py ..               # audit, menulis ulang UI_UX_PLAN.md §8
```
Ubah warna hanya di `tokens.py`, lalu jalankan ulang keempat perintah — mockup, dokumen, dan kode akan tetap sinkron.
