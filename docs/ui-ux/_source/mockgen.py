"""Generator mockup Backup Verifier: HTML/CSS Material 3 -> PNG (Playwright + Chrome).
Viewport 360x780 dp @3x = 1080x2340 px (resolusi Realme X).
Semua warna diambil dari tokens.py (sumber yang sama dengan DESIGN_SYSTEM.md & Color.kt).
"""
import os, sys
from tokens import LIGHT, DARK, SEM_LIGHT, SEM_DARK

OUT = sys.argv[1] if len(sys.argv) > 1 else "out"
HERE = os.path.dirname(os.path.abspath(__file__))

def kebab(k):
    return "".join("-" + c.lower() if c.isupper() else c for c in k)

def css_vars(s, sem):
    return ";".join(f"--{kebab(k)}:{v}" for k, v in {**s, **sem}.items())

# ---------- ikon (Material Icons, Apache 2.0) ----------
I = {
 "back": "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z",
 "more": "M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
 "settings": "M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z",
 "check_circle": "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z",
 "warning": "M1 21h22L12 2 1 21zm12-3h-2v-2h2v2zm0-4h-2v-4h2v4z",
 "error": "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z",
 "info": "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z",
 "delete": "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z",
 "folder": "M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z",
 "history": "M13 3c-4.97 0-9 4.03-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42C8.27 19.99 10.51 21 13 21c4.97 0 9-4.03 9-9s-4.03-9-9-9zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8H12z",
 "home": "M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z",
 "doc": "M14 2H6c-1.1 0-1.99.9-1.99 2L4 20c0 1.1.89 2 1.99 2H18c1.1 0 2-.9 2-2V8l-6-6zm2 16H8v-2h8v2zm0-4H8v-2h8v2zm-3-5V3.5L18.5 9H13z",
 "pause": "M6 19h4V5H6v14zm8-14v14h4V5h-4z",
 "play": "M8 5v14l11-7z",
 "restore": "M13 3a9 9 0 0 0-9 9H1l4 4 4-4H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42A8.954 8.954 0 0 0 13 21a9 9 0 0 0 0-18z",
 "close": "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z",
 "upload": "M9 16h6v-6h4l-7-7-7 7h4zm-4 2h14v2H5z",
 "download": "M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z",
 "thermo": "M15 13V5c0-1.66-1.34-3-3-3S9 3.34 9 5v8c-1.21.91-2 2.37-2 4 0 2.76 2.24 5 5 5s5-2.24 5-5c0-1.63-.79-3.09-2-4zm-4-8c0-.55.45-1 1-1s1 .45 1 1h-1v1h1v2h-1v1h1v2h-2V5z",
 "shield": "M12 1L3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4zm-2 16l-4-4 1.41-1.41L10 14.17l6.59-6.59L18 9l-8 8z",
 "image": "M21 19V5c0-1.1-.9-2-2-2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2zM8.5 13.5l2.5 3.01L14.5 12l4.5 6H5l3.5-4.5z",
 "video": "M17 10.5V7c0-.55-.45-1-1-1H4c-.55 0-1 .45-1 1v10c0 .55.45 1 1 1h12c.55 0 1-.45 1-1v-3.5l4 4v-11l-4 4z",
 "chev": "M10 6L8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z",
 "lock": "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z",
 "bell": "M12 22c1.1 0 2-.9 2-2h-4c0 1.1.89 2 2 2zm6-6v-5c0-3.07-1.64-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.63 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2z",
 "storage": "M2 20h20v-4H2v4zm2-3h2v2H4v-2zM2 4v4h20V4H2zm4 3H4V5h2v2zm-4 7h20v-4H2v4zm2-3h2v2H4v-2z",
 "copy": "M16 1H4c-1.1 0-2 .9-2 2v14h2V3h12V1zm3 4H8c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h11c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm0 16H8V7h11v14z",
 "check": "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z",
 "sync": "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z",
 "battery": "M15.67 4H14V2h-4v2H8.33C7.6 4 7 4.6 7 5.33v15.33C7 21.4 7.6 22 8.33 22h7.33c.74 0 1.34-.6 1.34-1.33V5.33C17 4.6 16.4 4 15.67 4z",
 "add": "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z",
 "remove": "M19 13H5v-2h14v2z",
 "laptop": "M20 18c1.1 0 1.99-.9 1.99-2L22 6c0-1.1-.9-2-2-2H4c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2H0v2h24v-2h-4zM4 6h16v10H4V6z",
 "phone": "M17 1.01L7 1c-1.1 0-2 .9-2 2v18c0 1.1.9 2 2 2h10c1.1 0 2-.9 2-2V3c0-1.1-.9-1.99-2-1.99zM17 19H7V5h10v14z",
}

def ic(name, cls="", size=24, color=None):
    st = f' style="color:{color}"' if color else ""
    return f'<svg class="ic {cls}" width="{size}" height="{size}" viewBox="0 0 24 24"{st} aria-hidden="true"><path fill="currentColor" d="{I[name]}"/></svg>'

CSS = """
@font-face{font-family:'Roboto Mono';src:url('fonts/roboto-mono-latin-400-normal.woff2');font-weight:400}
@font-face{font-family:'Roboto Mono';src:url('fonts/roboto-mono-latin-500-normal.woff2');font-weight:500}
*{box-sizing:border-box;margin:0;padding:0}
html,body{width:360px;height:780px;overflow:hidden}
body{font-family:Roboto,sans-serif;background:var(--surface);color:var(--on-surface);-webkit-font-smoothing:antialiased;position:relative}
.num,.tnum{font-variant-numeric:tabular-nums;font-feature-settings:"tnum" 1}
.mono{font-family:'Roboto Mono',monospace;font-size:11px;line-height:16px;letter-spacing:0;word-break:break-all}
/* M3 type scale (sp == px @1x) */
.displaySmall{font-size:36px;line-height:44px;font-weight:400}
.headlineLarge{font-size:32px;line-height:40px;font-weight:400}
.headlineMedium{font-size:28px;line-height:36px;font-weight:400}
.headlineSmall{font-size:24px;line-height:32px;font-weight:400}
.titleLarge{font-size:22px;line-height:28px;font-weight:400}
.titleMedium{font-size:16px;line-height:24px;font-weight:500;letter-spacing:.15px}
.titleSmall{font-size:14px;line-height:20px;font-weight:500;letter-spacing:.1px}
.bodyLarge{font-size:16px;line-height:24px;letter-spacing:.5px}
.bodyMedium{font-size:14px;line-height:20px;letter-spacing:.25px}
.bodySmall{font-size:12px;line-height:16px;letter-spacing:.4px}
.labelLarge{font-size:14px;line-height:20px;font-weight:500;letter-spacing:.1px}
.labelMedium{font-size:12px;line-height:16px;font-weight:500;letter-spacing:.5px}
.labelSmall{font-size:11px;line-height:16px;font-weight:500;letter-spacing:.5px}
.v{color:var(--on-surface-variant)}
.ic{flex:none;display:block}
/* status bar & gesture */
.sb{height:24px;padding:0 16px;display:flex;align-items:center;justify-content:space-between;font-size:12px;font-weight:500}
.sb .r{display:flex;gap:4px;align-items:center}
.gest{position:absolute;bottom:0;left:0;right:0;height:16px;display:flex;justify-content:center;align-items:center}
.gest i{width:108px;height:4px;border-radius:2px;background:var(--on-surface);opacity:.4}
/* top app bars */
.tab{height:64px;display:flex;align-items:center;padding:0 4px;gap:4px}
.tab .t{flex:1;padding-left:4px}
.ib{width:48px;height:48px;display:flex;align-items:center;justify-content:center;border-radius:24px;color:var(--on-surface-variant)}
.ltab{height:152px;display:flex;flex-direction:column;padding:0 4px}
.ltab .row{height:64px;display:flex;align-items:center;justify-content:flex-end}
.ltab .t{padding:0 12px 28px 12px;margin-top:auto}
.ctx{background:var(--surface-container-high)}
/* content */
.ct{padding:0 16px}
.card{border-radius:12px;padding:16px}
.c-filled{background:var(--surface-container-highest)}
.c-low{background:var(--surface-container-low)}
.c-elev{background:var(--surface-container-low);box-shadow:0 1px 2px rgba(0,0,0,.3),0 1px 3px 1px rgba(0,0,0,.15)}
.c-out{background:var(--surface);border:1px solid var(--outline-variant)}
.gap8>*+*{margin-top:8px}.gap12>*+*{margin-top:12px}.gap16>*+*{margin-top:16px}
.row{display:flex;align-items:center}
.sp{flex:1}
/* buttons */
.btn{height:40px;border-radius:20px;padding:0 24px;display:inline-flex;align-items:center;justify-content:center;gap:8px;font-size:14px;font-weight:500;letter-spacing:.1px;border:none;white-space:nowrap}
.btn .ic{width:18px;height:18px}
.b-filled{background:var(--primary);color:var(--on-primary)}
.b-tonal{background:var(--secondary-container);color:var(--on-secondary-container)}
.b-out{background:transparent;color:var(--primary);border:1px solid var(--outline)}
.b-text{background:transparent;color:var(--primary);padding:0 12px}
.b-err{background:var(--error);color:var(--on-error)}
.b-errout{background:transparent;color:var(--error);border:1px solid var(--error)}
.b-dis{background:color-mix(in srgb,var(--on-surface) 12%,transparent);color:color-mix(in srgb,var(--on-surface) 38%,transparent)}
.b-full{width:100%;height:48px;border-radius:24px}
/* chips */
.chip{height:32px;border-radius:8px;border:1px solid var(--outline-variant);padding:0 12px;display:inline-flex;align-items:center;gap:6px;font-size:14px;font-weight:500;color:var(--on-surface-variant);white-space:nowrap}
.chip.sel{background:var(--secondary-container);color:var(--on-secondary-container);border-color:transparent;padding-left:8px}
.chip .ic{width:18px;height:18px}
.chips{display:flex;gap:8px;overflow:hidden}
/* status badges */
.st{display:inline-flex;align-items:center;gap:4px;height:24px;padding:0 8px;border-radius:6px;font-size:12px;font-weight:500;letter-spacing:.4px;white-space:nowrap}
.st .ic{width:16px;height:16px}
.st-safe{background:var(--safe-container);color:var(--on-safe-container)}
.st-fresh{background:var(--fresh-container);color:var(--on-fresh-container)}
.st-unsafe{background:var(--unsafe-container);color:var(--on-unsafe-container)}
.st-pending{background:var(--pending-container);color:var(--on-pending-container)}
.st-err{background:var(--error-container);color:var(--on-error-container)}
/* list */
.li{min-height:56px;display:flex;align-items:center;gap:16px;padding:8px 16px 8px 16px}
.li.two{min-height:72px}
.li .lead{width:40px;height:40px;border-radius:20px;display:flex;align-items:center;justify-content:center;flex:none}
.li .txt{flex:1;min-width:0}
.li .txt .ell{white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.li .trail{text-align:right;flex:none}
.div{height:1px;background:var(--outline-variant);margin:0 16px}
.sub{padding:16px 16px 8px;color:var(--primary)}
/* progress */
.lp{height:4px;border-radius:2px;background:var(--surface-container-highest);overflow:hidden;display:flex;gap:4px}
.lp i{display:block;height:100%;background:var(--primary);border-radius:2px}
.lp.thick{height:8px;border-radius:4px}
/* checkbox / switch / radio */
.cb{width:18px;height:18px;border-radius:2px;border:2px solid var(--on-surface-variant);flex:none}
.cb.on{background:var(--primary);border-color:var(--primary);display:flex;align-items:center;justify-content:center}
.cb.on svg{width:16px;height:16px;color:var(--on-primary)}
.cbw{width:48px;height:48px;display:flex;align-items:center;justify-content:center;flex:none;margin:-8px -12px -8px -12px}
.sw{width:52px;height:32px;border-radius:16px;border:2px solid var(--outline);background:var(--surface-container-highest);position:relative;flex:none}
.sw::after{content:'';position:absolute;left:6px;top:6px;width:16px;height:16px;border-radius:8px;background:var(--outline)}
.sw.on{background:var(--primary);border-color:var(--primary)}
.sw.on::after{left:22px;top:2px;width:24px;height:24px;border-radius:12px;background:var(--on-primary)}
/* segmented */
.seg{display:flex;height:40px;border:1px solid var(--outline);border-radius:20px;overflow:hidden}
.seg>div{flex:1;display:flex;align-items:center;justify-content:center;gap:6px;font-size:14px;font-weight:500;color:var(--on-surface)}
.seg>div+div{border-left:1px solid var(--outline)}
.seg>div.on{background:var(--secondary-container);color:var(--on-secondary-container)}
.seg .ic{width:18px;height:18px}
/* nav bar */
.nav{position:absolute;left:0;right:0;bottom:0;height:96px;background:var(--surface-container);display:flex;padding:12px 0 0}
.nav>div{flex:1;display:flex;flex-direction:column;align-items:center;gap:4px;font-size:12px;font-weight:500;color:var(--on-surface-variant)}
.nav .pill{width:64px;height:32px;border-radius:16px;display:flex;align-items:center;justify-content:center}
.nav .on{color:var(--on-surface)}
.nav .on .pill{background:var(--secondary-container);color:var(--on-secondary-container)}
.badge{position:absolute;margin:-18px 0 0 22px;min-width:16px;height:16px;border-radius:8px;background:var(--error);color:var(--on-error);font-size:11px;font-weight:500;display:flex;align-items:center;justify-content:center;padding:0 4px}
/* bottom bar / fab */
.bbar{position:absolute;left:0;right:0;bottom:0;background:var(--surface-container);padding:12px 16px 28px}
.efab{position:absolute;right:16px;height:56px;border-radius:16px;padding:0 20px 0 16px;display:flex;align-items:center;gap:12px;background:var(--primary-container);color:var(--on-primary-container);font-size:14px;font-weight:500;box-shadow:0 1px 3px rgba(0,0,0,.3),0 4px 8px 3px rgba(0,0,0,.15)}
/* scrim, sheet, dialog, snackbar */
.scrim{position:absolute;inset:0;background:rgba(0,0,0,.32)}
.sheet{position:absolute;left:0;right:0;bottom:0;background:var(--surface-container-low);border-radius:28px 28px 0 0;padding:0 24px 32px}
.handle{width:32px;height:4px;border-radius:2px;background:var(--on-surface-variant);opacity:.4;margin:22px auto 18px}
.dlg{position:absolute;left:24px;right:24px;top:50%;transform:translateY(-50%);background:var(--surface-container-high);border-radius:28px;padding:24px}
.snack{position:absolute;left:12px;right:12px;min-height:48px;border-radius:4px;background:var(--inverse-surface);color:var(--inverse-on-surface);display:flex;align-items:center;padding:4px 8px 4px 16px;font-size:14px;box-shadow:0 2px 6px rgba(0,0,0,.3)}
.snack b{color:var(--inverse-primary);font-weight:500;padding:10px 8px;font-size:14px}
/* text field */
.tf{border:2px solid var(--primary);border-radius:4px;height:56px;position:relative;display:flex;align-items:center;padding:0 14px;font-size:16px;letter-spacing:.5px}
.tf label{position:absolute;top:-9px;left:10px;padding:0 4px;background:var(--surface-container-low);font-size:12px;color:var(--primary)}
.tf .caret{width:2px;height:22px;background:var(--primary);margin-left:1px}
/* slider */
.sl{height:44px;position:relative;display:flex;align-items:center}
.sl .tr{position:absolute;left:0;right:0;height:16px;border-radius:8px;background:var(--secondary-container)}
.sl .ac{position:absolute;left:0;height:16px;border-radius:8px 2px 2px 8px;background:var(--primary)}
.sl .th{position:absolute;width:4px;height:44px;border-radius:2px;background:var(--primary)}
/* misc */
.thumb{border-radius:8px;background:var(--surface-container-highest);display:flex;align-items:center;justify-content:center;color:var(--on-surface-variant);aspect-ratio:1}
.banner{border-radius:12px;padding:12px 16px;display:flex;gap:12px;align-items:flex-start}
.kv{display:flex;justify-content:space-between;gap:12px;padding:6px 0}
.kv>:first-child{color:var(--on-surface-variant)}
.stepper{display:flex;flex-direction:column}
.stp{display:flex;gap:12px;align-items:flex-start;padding:6px 0}
.dot{width:24px;height:24px;border-radius:12px;display:flex;align-items:center;justify-content:center;flex:none}
"""

def page(body, dark=False, title=""):
    s, sem = (DARK, SEM_DARK) if dark else (LIGHT, SEM_LIGHT)
    return f"""<!DOCTYPE html><html lang="id"><head><meta charset="utf-8"><title>{title}</title>
<style>:root{{{css_vars(s, sem)}}}{CSS}</style></head><body>{body}</body></html>"""

def statusbar(t="23:41"):
    return f'<div class="sb tnum"><span>{t}</span><span class="r">{ic("battery",size=14)}<span>68%</span></span></div>'

GEST = '<div class="gest"><i></i></div>'

def nav(active):
    items = [("home", "Ringkasan"), ("doc", "Manifest"), ("delete", "Sampah"), ("history", "Riwayat")]
    h = '<div class="nav">'
    for n, l in items:
        h += f'<div class="{"on" if l == active else ""}"><div class="pill">{ic(n)}</div>{l}</div>'
    return h + "</div>"

def topbar(title, back=True, actions=("more",), cls=""):
    a = "".join(f'<div class="ib">{ic(x)}</div>' for x in actions)
    b = f'<div class="ib" style="color:var(--on-surface)">{ic("back")}</div>' if back else '<div style="width:12px"></div>'
    return f'<div class="tab {cls}">{b}<div class="t titleLarge">{title}</div>{a}</div>'

def ltopbar(title, actions=("settings",), sub=""):
    a = "".join(f'<div class="ib">{ic(x)}</div>' for x in actions)
    s = f'<div class="bodyMedium v" style="margin-top:2px">{sub}</div>' if sub else ""
    return f'<div class="ltab" style="height:{136 if sub else 120}px"><div class="row">{a}</div><div class="t" style="padding-bottom:12px"><div class="headlineMedium">{title}</div>{s}</div></div>'

def st(kind, label, icon=None):
    icons = {"safe": "check_circle", "fresh": "info", "unsafe": "warning", "pending": "sync", "err": "error"}
    return f'<span class="st st-{kind}">{ic(icon or icons[kind])}{label}</span>'

# ===================== SCREENS =====================
S = {}

# 01 Onboarding & izin storage
S["01_onboarding_permission"] = (False, statusbar() + f"""
<div class="ct" style="padding-top:16px">
  <div style="width:56px;height:56px;border-radius:16px;background:var(--primary-container);color:var(--on-primary-container);display:flex;align-items:center;justify-content:center">{ic("shield",size=32)}</div>
  <div class="headlineSmall" style="margin-top:20px">Hapus file HP dengan bukti, bukan tebakan</div>
  <div class="bodyMedium v" style="margin-top:8px">Backup Verifier mencocokkan isi file di HP dengan manifest hash dari laptop Anda. Semua berjalan offline — tidak ada file yang disalin atau diunggah.</div>
  <div class="gap8" style="margin-top:16px">
    <div class="card c-low row" style="gap:16px;align-items:flex-start">
      <div class="dot" style="background:var(--primary);color:var(--on-primary);font-size:12px;font-weight:500">1</div>
      <div class="sp"><div class="titleSmall">Akses semua file</div>
        <div class="bodySmall v" style="margin-top:2px">Wajib. Untuk membaca dan memindahkan file di storage bawaan. Folder <span class="mono" style="font-size:11px">Android/</span> dan folder tersembunyi tidak pernah disentuh.</div>
        <div class="btn b-filled" style="margin-top:12px;height:40px">{ic("lock")}Izinkan akses</div></div>
    </div>
    <div class="card c-low row" style="gap:16px;align-items:flex-start">
      <div class="dot" style="background:var(--surface-container-highest);color:var(--on-surface-variant);font-size:12px;font-weight:500">2</div>
      <div class="sp"><div class="row"><div class="titleSmall sp">Notifikasi progres</div><span class="labelSmall v">Opsional</span></div>
        <div class="bodySmall v" style="margin-top:2px">Menampilkan progres pemindaian saat app di latar belakang.</div>
        <div class="btn b-out" style="margin-top:12px">{ic("bell")}Izinkan notifikasi</div></div>
    </div>
  </div>
  <div class="banner" style="background:var(--surface-container-high);margin-top:8px">{ic("info",size=20,color="var(--on-surface-variant)")}<div class="bodySmall v">Android 10: app memakai mode storage lama (<span class="mono" style="font-size:11px">legacy</span>). Android 11+: izin "Akses semua file" di Pengaturan sistem.</div></div>
</div>
<div style="position:absolute;left:16px;right:16px;bottom:24px"><div class="btn b-full b-dis">Lanjut</div><div class="bodySmall v" style="text-align:center;margin-top:8px">Aktif setelah izin akses file diberikan</div></div>
""" + GEST)

# 02 Legacy storage warning (error state blocking)
S["02_legacy_storage_blocked"] = (False, statusbar() + topbar("Pemindaian tidak bisa dimulai", back=False, actions=()) + f"""
<div class="ct" style="padding-top:24px">
  <div style="width:64px;height:64px;border-radius:32px;background:var(--error-container);color:var(--on-error-container);display:flex;align-items:center;justify-content:center">{ic("error",size=32)}</div>
  <div class="headlineSmall" style="margin-top:20px">Mode storage lama tidak aktif</div>
  <div class="bodyMedium v" style="margin-top:8px">Sistem HP ini (Android 10) tidak menghormati pengaturan <span class="mono">requestLegacyExternalStorage</span>, sehingga app tidak dapat membaca storage secara langsung. Demi keamanan, pemindaian dan penghapusan dinonaktifkan.</div>
  <div class="card c-out" style="margin-top:20px">
    <div class="kv bodyMedium"><span>Versi Android</span><span class="tnum">10 (API 29)</span></div>
    <div class="kv bodyMedium"><span>isExternalStorageLegacy()</span><span style="color:var(--error);font-weight:500">false</span></div>
    <div class="kv bodyMedium"><span>Perangkat</span><span>realme RMX1901</span></div>
  </div>
  <div class="banner" style="background:var(--surface-container-high);margin-top:16px">{ic("info",size=20,color="var(--on-surface-variant)")}<div class="bodySmall v">Cadangan via pemilihan folder (SAF) tersedia di versi berikutnya. Data Anda tidak diubah.</div></div>
</div>
<div style="position:absolute;left:16px;right:16px;bottom:32px" class="gap8"><div class="btn b-full b-tonal">{ic("copy")}Salin info diagnostik</div><div class="btn b-full b-text">Tutup app</div></div>
""" + GEST)

# 03 Manifest – empty + imported card (Manifest tab)
S["03_manifest_import"] = (False, statusbar() + ltopbar("Manifest", sub="Bukti isi folder backup di laptop") + f"""
<div class="ct gap12">
  <div class="card c-elev">
    <div class="row" style="gap:12px">
      <div class="li" style="padding:0;min-height:0"><div class="lead" style="background:var(--primary-container);color:var(--on-primary-container)">{ic("laptop")}</div></div>
      <div class="sp"><div class="titleMedium">Backup-HP-Rina-Des2026</div><div class="bodySmall v">manifest.bvm · 3,1 MB</div></div>
      {st("safe","Valid")}
    </div>
    <div style="margin-top:12px">
      <div class="kv bodyMedium"><span>Dibuat (laptop)</span><span class="tnum">15 Des 2026, 20.14</span></div>
      <div class="kv bodyMedium"><span>Umur manifest</span><span class="tnum" style="color:var(--safe);font-weight:500">2 hari</span></div>
      <div class="kv bodyMedium"><span>Jumlah entri</span><span class="tnum">48.212 file</span></div>
      <div class="kv bodyMedium"><span>Error di laptop</span><span class="tnum">3 file dilewati</span></div>
    </div>
    <div class="lp" style="margin-top:12px"><i style="width:7%;background:var(--safe)"></i></div>
    <div class="row bodySmall v tnum" style="margin-top:6px"><span>0</span><span class="sp"></span><span>7 hari: peringatan</span><span class="sp"></span><span>30 hari: hapus diblokir</span></div>
  </div>
  <div class="titleSmall" style="padding-top:0">Cara membuat manifest</div>
  <div class="card c-low stepper bodyMedium" style="padding:10px 16px 76px">
    <div class="stp"><div class="dot" style="background:var(--secondary-container);color:var(--on-secondary-container);font-size:12px">1</div><div>Backup file HP ke laptop seperti biasa (kabel, MTP).</div></div>
    <div class="stp"><div class="dot" style="background:var(--secondary-container);color:var(--on-secondary-container);font-size:12px">2</div><div>Di laptop: <span class="mono" style="background:var(--surface-container-highest);padding:1px 4px;border-radius:4px">python3 bv_ref.py FOLDER manifest.bvm</span></div></div>
    <div class="stp"><div class="dot" style="background:var(--secondary-container);color:var(--on-secondary-container);font-size:12px">3</div><div>Salin <span class="mono">manifest.bvm</span> ke HP.</div></div>
  </div>
</div>
<div class="efab" style="bottom:108px;right:16px">{ic("upload")}Impor manifest baru</div>
""" + nav("Manifest") + GEST)

# 04 Manifest validation error (AlertDialog)
S["04_manifest_import_error"] = (False, statusbar() + ltopbar("Manifest", sub="Bukti isi folder backup di laptop") + f"""
<div class="ct"><div class="card c-low" style="height:300px"></div></div>
""" + nav("Manifest") + f"""
<div class="scrim"></div>
<div class="dlg">
  <div style="display:flex;justify-content:center;color:var(--error)">{ic("error")}</div>
  <div class="headlineSmall" style="text-align:center;margin-top:16px">Manifest ditolak</div>
  <div class="bodyMedium v" style="margin-top:16px">File <b style="color:var(--on-surface);font-weight:500">manifest_lama.bvm</b> tidak lolos validasi, jadi tidak dipakai:</div>
  <div class="card c-out" style="margin-top:12px;padding:12px;background:var(--surface-container-high)">
    <div class="row bodySmall" style="gap:8px">{ic("check_circle",size=18,color="var(--safe)")}<span class="sp">Header SQLite &amp; ukuran ≤ 200 MB</span></div>
    <div class="row bodySmall" style="gap:8px;margin-top:8px">{ic("check_circle",size=18,color="var(--safe)")}<span class="sp">integrity_check = ok</span></div>
    <div class="row bodySmall" style="gap:8px;margin-top:8px">{ic("check_circle",size=18,color="var(--safe)")}<span class="sp">Tanpa trigger / view</span></div>
    <div class="row bodySmall" style="gap:8px;margin-top:8px;color:var(--error);font-weight:500">{ic("error",size=18)}<span class="sp tnum">entry_count 48.212 ≠ isi tabel 47.980</span></div>
  </div>
  <div class="bodySmall v" style="margin-top:12px">Buat ulang manifest di laptop lalu impor lagi.</div>
  <div class="row" style="justify-content:flex-end;gap:8px;margin-top:24px"><div class="btn b-text">Detail teknis</div><div class="btn b-text">Pilih file lain</div></div>
</div>
""" + GEST)

# 05 Scan progress (Tahap 1+2)
S["05_scan_progress"] = (False, statusbar() + topbar("Memindai storage", actions=()) + f"""
<div class="ct gap12" style="padding-top:8px">
  <div class="card c-filled">
    <div class="row"><span class="labelLarge" style="color:var(--primary)">Tahap 2 dari 2 · Sidik jari parsial</span></div>
    <div class="row" style="align-items:baseline;gap:6px;margin-top:12px"><span class="displaySmall tnum">68</span><span class="titleLarge tnum">%</span><span class="sp"></span><span class="bodyMedium v tnum">± 24 dtk lagi</span></div>
    <div class="lp thick" style="margin-top:12px"><i style="width:68%"></i></div>
    <div class="row bodySmall v tnum" style="margin-top:8px"><span>Direktori 683 / 1.004</span><span class="sp"></span><span>/sdcard/DCIM/Camera</span></div>
  </div>
  <div class="row" style="gap:12px">
    <div class="card c-low sp"><div class="labelMedium v">File diperiksa</div><div class="titleLarge tnum" style="margin-top:4px">28.430</div></div>
    <div class="card c-low sp"><div class="labelMedium v">Data dibaca</div><div class="titleLarge tnum" style="margin-top:4px">1,29 GB</div></div>
  </div>
  <div class="row" style="gap:12px">
    <div class="card c-low sp"><div class="labelMedium v">Kecepatan</div><div class="titleLarge tnum" style="margin-top:4px">74 MB/s</div></div>
    <div class="card c-low sp"><div class="labelMedium v">Termal</div><div class="row" style="gap:4px;margin-top:4px">{ic("thermo",size=20,color="var(--safe)")}<span class="titleLarge">Normal</span></div></div>
  </div>
  <div class="card c-out">
    <div class="titleSmall">Hasil sementara</div>
    <div class="row" style="margin-top:12px;gap:8px">{st("pending","Kemungkinan cocok")}<span class="sp"></span><span class="bodyMedium tnum">15.903</span></div>
    <div class="row" style="margin-top:8px;gap:8px">{st("safe","Terverifikasi (≤ 48 KiB)")}<span class="sp"></span><span class="bodyMedium tnum">9.611</span></div>
    <div class="row" style="margin-top:8px;gap:8px">{st("unsafe","Tidak ada di manifest")}<span class="sp"></span><span class="bodyMedium tnum">2.894</span></div>
    <div class="row" style="margin-top:8px;gap:8px">{st("err","Error / tidak terbaca")}<span class="sp"></span><span class="bodyMedium tnum">22</span></div>
  </div>
  <div class="bodySmall v row" style="gap:8px">{ic("info",size=16)}Aman ditutup — pemindaian lanjut dari direktori terakhir.</div>
</div>
<div class="bbar row" style="gap:12px"><div class="btn b-out sp" style="height:48px;border-radius:24px">Batalkan</div><div class="btn b-filled sp" style="height:48px;border-radius:24px">{ic("pause")}Jeda</div></div>
""" + GEST)

def summary_cards(blocked=False):
    return f"""
  <div class="row" style="gap:8px;align-items:stretch">
    <div class="card sp" style="background:var(--safe-container);color:var(--on-safe-container);padding:14px">
      <div class="row" style="gap:6px">{ic("check_circle",size=18)}<span class="labelLarge">Siap dihapus</span></div>
      <div class="headlineSmall tnum" style="margin-top:8px;font-weight:500">21,6 GB</div><div class="bodySmall tnum">12.480 file</div></div>
    <div class="card sp" style="background:var(--fresh-container);color:var(--on-fresh-container);padding:14px">
      <div class="row" style="gap:6px">{ic("info",size=18)}<span class="labelLarge">Masih baru</span></div>
      <div class="headlineSmall tnum" style="margin-top:8px;font-weight:500">3,2 GB</div><div class="bodySmall tnum">1.204 file · &lt; 30 hari</div></div>
  </div>
  <div class="row" style="gap:8px;align-items:stretch">
    <div class="card sp" style="background:var(--pending-container);color:var(--on-pending-container);padding:14px">
      <div class="row" style="gap:6px">{ic("sync",size=18)}<span class="labelLarge" style="white-space:nowrap;letter-spacing:0">Kemungkinan cocok</span></div>
      <div class="headlineSmall tnum" style="margin-top:8px;font-weight:500">6,8 GB</div><div class="bodySmall tnum">3.115 file</div></div>
    <div class="card sp" style="background:var(--unsafe-container);color:var(--on-unsafe-container);padding:14px">
      <div class="row" style="gap:6px">{ic("warning",size=18)}<span class="labelLarge">Belum aman</span></div>
      <div class="headlineSmall tnum" style="margin-top:8px;font-weight:500">9,4 GB</div><div class="bodySmall tnum">2.917 file</div></div>
  </div>"""

FOLDERS = [("DCIM/Camera", "6.204", "11,9 GB", 100, "image"), ("Movies/4K", "38", "4,8 GB", 40, "video"),
           ("WhatsApp/Media/WhatsApp Images", "4.911", "2,6 GB", 22, "image"), ("Pictures/Screenshots", "1.022", "1,1 GB", 9, "image"),
           ("Download", "241", "0,7 GB", 6, "folder"), ("Documents", "64", "0,5 GB", 4, "doc")]

def folder_list(n=4):
    h = ""
    for i, (p, c, g, w, icn) in enumerate(FOLDERS[:n]):
        h += f"""<div class="li two" style="padding-left:0;padding-right:0"><div class="lead" style="background:var(--surface-container-high);color:var(--on-surface-variant)">{ic(icn)}</div>
        <div class="txt"><div class="bodyLarge ell">{p}</div><div class="bodySmall v tnum">{c} file siap dihapus</div><div class="lp" style="margin-top:6px;height:4px"><i style="width:{w}%;background:var(--safe)"></i></div></div>
        <div class="trail labelLarge tnum">{g}</div>{ic("chev",color="var(--on-surface-variant)")}</div>"""
    return h

def dashboard(dark=False, blocked=False):
    if blocked:
        mchip = f'<div class="banner" style="background:var(--error-container);color:var(--on-error-container)">{ic("lock",size=20)}<div class="sp"><div class="titleSmall">Manifest berumur 34 hari — hapus diblokir</div><div class="bodySmall" style="margin-top:2px">Disk laptop mungkin sudah berubah. Buat manifest baru di laptop untuk melanjutkan.</div><div class="row" style="margin-top:8px;gap:8px"><span class="labelLarge" style="text-decoration:underline">Impor manifest baru</span></div></div></div>'
    else:
        mchip = f'<div class="row" style="gap:8px">{st("safe","Manifest 2 hari","doc")}<span class="bodySmall v tnum">Backup-HP-Rina-Des2026 · scan 23.20</span></div>'
    storage = f"""<div><div class="row bodySmall v tnum"><span>Storage terpakai 58,9 / 64 GB</span><span class="sp"></span><span style="color:var(--safe);font-weight:500">−21,6 GB bisa dibebaskan</span></div>
      <div class="lp thick" style="margin-top:6px"><i style="width:58%;background:var(--primary)"></i><i style="width:34%;background:var(--safe)"></i></div></div>"""
    cta = (f'<div class="bbar"><div class="btn b-full b-dis">{ic("lock")}Pilih file untuk dihapus</div></div>' if blocked else
           f'<div class="efab" style="bottom:112px">{ic("shield")}Verifikasi penuh 3.115 file</div>')
    body = statusbar() + ltopbar("Ringkasan", actions=("sync", "settings")) + f"""
<div class="ct gap12" style="margin-top:-8px">{mchip}{storage}{summary_cards(blocked)}
  <div class="row" style="padding-top:4px"><span class="titleSmall">Siap dihapus per folder</span><span class="sp"></span><span class="labelLarge" style="color:var(--primary)">Terbesar ↓</span></div>
  <div style="margin-top:0">{folder_list(3 if not blocked else 2)}</div>
</div>{cta}"""
    if not blocked:
        body += nav("Ringkasan")
    return body + GEST

S["06_dashboard_summary"] = (False, dashboard())

# 07 Folder detail: file list with selection groups
def file_row(name, meta, size, sel, kind="safe", label="Terverifikasi"):
    cb = f'<div class="cbw"><div class="cb on">{ic("check")}</div></div>' if sel else '<div class="cbw"><div class="cb"></div></div>'
    return f"""<div class="li two" style="gap:12px">{cb}<div class="thumb" style="width:40px;border-radius:6px">{ic("image",size=20)}</div>
    <div class="txt"><div class="bodyMedium ell">{name}</div><div class="row" style="gap:6px;margin-top:2px">{st(kind,label)}<span class="bodySmall v tnum">{meta}</span></div></div>
    <div class="trail bodyMedium tnum">{size}</div></div>"""

S["07_folder_safe_list"] = (False, statusbar() + f"""
<div class="tab ctx"><div class="ib" style="color:var(--on-surface)">{ic("close")}</div><div class="t"><div class="titleMedium tnum">6.204 dipilih</div><div class="bodySmall v">DCIM/Camera</div></div><div class="ib">{ic("more")}</div></div>
<div class="ct" style="padding-top:12px"><div class="chips"><span class="chip sel">{ic("check")}Siap dihapus</span><span class="chip">Masih baru</span><span class="chip">Foto</span><span class="chip">Video</span></div></div>
<div class="sub labelLarge row" style="gap:12px;padding-right:16px"><div class="cbw" style="margin-left:-12px"><div class="cb on">{ic("check")}</div></div><span class="sp" style="color:var(--on-surface)">Semua siap dihapus</span><span class="tnum v">6.204 · 11,9 GB</span></div>
{file_row("IMG_20240812_171455.jpg","Agu 2024","4,8 MB",True)}
{file_row("IMG_20240812_171502.jpg","Agu 2024","5,1 MB",True)}
{file_row("VID_20240813_090211.mp4","Agu 2024","212 MB",True)}
{file_row("IMG_20240901_100344.jpg","Sep 2024","3,9 MB",True)}
<div class="sub labelLarge row" style="gap:12px;padding-right:16px;color:var(--fresh)"><div class="cbw" style="margin-left:-12px"><div class="cb"></div></div><span class="sp">Sudah terbackup, masih baru</span><span class="tnum">312 · 0,9 GB</span></div>
<div class="bodySmall v" style="padding:0 16px 4px 52px">Tidak ikut "Semua siap dihapus". Pilih manual jika yakin.</div>
{file_row("IMG_20261209_184410.jpg","8 hari lalu","3,2 MB",False,"fresh","Masih baru")}
<div class="bbar"><div class="row bodySmall v tnum" style="margin-bottom:8px"><span>Langkah berikut: SHA-256 penuh diulang untuk set ini</span></div><div class="btn b-full b-filled">{ic("shield")}Verifikasi &amp; tinjau · 11,9 GB</div></div>
""" + GEST)

# 08 Belum aman (not verified) grouped per reason
def reason(icon, kind, title, desc, count, gb, open_=False, items=()):
    head = f"""<div class="li two"><div class="lead" style="background:var(--{kind}-container);color:var(--on-{kind}-container)">{ic(icon)}</div>
      <div class="txt"><div class="titleSmall">{title}</div><div class="bodySmall v">{desc}</div></div><div class="trail"><div class="labelLarge tnum">{count}</div><div class="bodySmall v tnum">{gb}</div></div></div>"""
    for n, extra in items:
        head += f'<div class="li" style="padding-left:72px;min-height:48px"><div class="txt"><div class="bodyMedium ell">{n}</div>{extra}</div></div>'
    return head

S["08_not_verified_list"] = (False, statusbar() + topbar("Belum aman", actions=("download",)) + f"""
<div class="ct"><div class="banner" style="background:var(--unsafe-container);color:var(--on-unsafe-container)">{ic("warning",size=20)}<div class="bodySmall"><b style="font-weight:500">2.917 file · 9,4 GB</b> belum terbukti ada di backup. File ini tidak bisa dihapus dari app. Ekspor daftarnya lalu salin ulang ke laptop.</div></div></div>
<div class="ct" style="padding-top:12px"><div class="chips"><span class="chip sel">{ic("check")}Semua</span><span class="chip">Tidak di manifest</span><span class="chip">Isi berbeda</span></div></div>
<div style="margin-top:4px">
{reason("warning","unsafe","Tidak ada di manifest","Belum pernah dibackup / dikompres ulang","2.640","8,1 GB",items=[("WhatsApp/Media/…/IMG-20261201-WA0042.jpg",'<div class="bodySmall v">Petunjuk: backup dengan format asli</div>')])}
<div class="div"></div>
{reason("error","err","Isi berbeda","Ukuran/hash tidak cocok","214","1,1 GB",items=[("Documents/Skripsi_Bab3.docx",f'<div style="margin-top:4px">{st("err","Versi berbeda di backup","sync")}</div>')])}
<div class="div"></div>
{reason("sync","pending","Berubah setelah hash","Dicoba ulang otomatis (maks 3×)","41","0,15 GB")}
<div class="div"></div>
{reason("lock","err","Tidak terbaca","Izin / file terkunci","22","0,05 GB")}
</div>
<div class="bbar"><div class="btn b-full b-tonal">{ic("download")}Ekspor daftar ke CSV</div></div>
""" + GEST)

# 09 Detail file & bukti hash
S["09_file_detail_hash"] = (False, statusbar() + topbar("Detail file", actions=("more",)) + f"""
<div class="ct gap12">
  <div class="row" style="gap:16px"><div class="thumb" style="width:72px;border-radius:12px">{ic("image",size=32)}</div>
    <div class="sp" style="min-width:0"><div class="titleMedium" style="word-break:break-all">IMG_20240812_171455.jpg</div><div class="bodySmall v tnum">4,82 MB · 5.054.112 byte</div><div style="margin-top:6px">{st("safe","Terverifikasi · siap dihapus")}</div></div></div>
  <div class="card c-low">
    <div class="labelLarge" style="color:var(--primary)">Lokasi</div>
    <div class="row" style="gap:10px;margin-top:10px;align-items:flex-start">{ic("phone",size=20,color="var(--on-surface-variant)")}<div><div class="bodySmall v">Di HP</div><div class="bodyMedium" style="word-break:break-all">DCIM/Camera/IMG_20240812_171455.jpg</div></div></div>
    <div class="row" style="gap:10px;margin-top:10px;align-items:flex-start">{ic("laptop",size=20,color="var(--on-surface-variant)")}<div><div class="bodySmall v">Di backup (manifest)</div><div class="bodyMedium" style="word-break:break-all">2024/08-Agustus/Liburan Bali/IMG_20240812_171455.jpg</div></div></div>
    <div class="bodySmall v" style="margin-top:8px">Path berbeda tidak masalah — kecocokan dinilai dari isi file.</div>
  </div>
  <div class="card c-low">
    <div class="labelLarge" style="color:var(--primary)">Bukti hash</div>
    <div class="stepper" style="margin-top:8px">
      <div class="stp"><div class="dot" style="background:var(--safe);color:var(--on-safe)">{ic("check",size=16)}</div><div class="sp"><div class="bodyMedium">Tahap 1 · Ukuran cocok</div></div></div>
      <div class="stp"><div class="dot" style="background:var(--safe);color:var(--on-safe)">{ic("check",size=16)}</div><div class="sp"><div class="bodyMedium">Tahap 2 · Sidik jari BVP1</div><div class="mono v">f4a1 9c03 77be 2d10 5e88 a6c4 0b19 e2f7</div></div></div>
      <div class="stp"><div class="dot" style="background:var(--safe);color:var(--on-safe)">{ic("check",size=16)}</div><div class="sp"><div class="row"><span class="bodyMedium sp">Tahap 3 · SHA-256 penuh</span>{ic("copy",size=18,color="var(--on-surface-variant)")}</div><div class="mono">9b2e 41c7 0d5a f3e8 6c19 a7b2 54de 0f83 1a6c e9d4 77b0 2f15 c8a3 6e91 d02b 4f7a</div><div class="bodySmall v tnum" style="margin-top:4px">Dihitung 23.12 · 18 mnt lalu (berlaku ≤ 24 jam)</div></div></div>
    </div>
  </div>
  <div class="card c-out"><div class="kv bodyMedium"><span>Manifest</span><span>Backup-HP-Rina-Des2026</span></div><div class="kv bodyMedium"><span>Diubah terakhir (HP)</span><span class="tnum">12 Agu 2024</span></div></div>
</div>
""" + GEST)

# 10 Full verify progress (Tahap 3)
S["10_full_verify_progress"] = (False, statusbar() + topbar("Verifikasi penuh", actions=()) + f"""
<div class="ct gap12" style="padding-top:8px">
  <div class="bodyMedium v">Setiap file di set ini dibaca ulang seluruhnya dan dihitung SHA-256-nya. File yang tidak cocok otomatis dikeluarkan dari set hapus.</div>
  <div class="card c-filled">
    <div class="labelLarge" style="color:var(--primary)">Tahap 3 · SHA-256 penuh · DCIM/Camera</div>
    <div class="row" style="align-items:baseline;gap:6px;margin-top:12px"><span class="displaySmall tnum">7,9</span><span class="titleLarge tnum">/ 11,9 GB</span></div>
    <div class="lp thick" style="margin-top:12px"><i style="width:66%"></i></div>
    <div class="row bodySmall v tnum" style="margin-top:8px"><span>4.112 / 6.204 file</span><span class="sp"></span><span>158 MB/s · ± 26 dtk</span></div>
  </div>
  <div class="card c-out">
    <div class="row" style="gap:8px">{st("safe","Cocok")}<span class="sp"></span><span class="titleMedium tnum">4.106</span></div>
    <div class="row" style="gap:8px;margin-top:10px">{st("err","Isi berbeda — dikeluarkan")}<span class="sp"></span><span class="titleMedium tnum">4</span></div>
    <div class="row" style="gap:8px;margin-top:10px">{st("pending","Berubah saat dihash")}<span class="sp"></span><span class="titleMedium tnum">2</span></div>
  </div>
  <div class="row" style="gap:12px">
    <div class="card c-low sp row" style="gap:8px">{ic("thermo",size=20,color="var(--safe)")}<div><div class="labelMedium v">Termal</div><div class="titleSmall">Normal</div></div></div>
    <div class="card c-low sp row" style="gap:8px">{ic("battery",size=20,color="var(--safe)")}<div><div class="labelMedium v">Baterai</div><div class="titleSmall tnum">68%</div></div></div>
  </div>
  <div class="banner" style="background:var(--surface-container-high)">{ic("info",size=20,color="var(--on-surface-variant)")}<div class="bodySmall v">Otomatis dijeda jika HP terlalu panas (≥ 42 °C) atau baterai &lt; 15%.</div></div>
</div>
<div class="bbar row" style="gap:12px"><div class="btn b-out sp" style="height:48px;border-radius:24px">Batalkan</div><div class="btn b-tonal sp" style="height:48px;border-radius:24px">{ic("pause")}Jeda</div></div>
""" + GEST)

# 11 Delete review (konfirmasi lapis 3)
S["11_delete_review"] = (False, statusbar() + topbar("Tinjau sebelum hapus", actions=()) + f"""
<div class="ct gap12">
  <div class="card" style="background:var(--safe-container);color:var(--on-safe-container)">
    <div class="labelLarge">Lolos verifikasi penuh</div>
    <div class="row" style="align-items:baseline;gap:8px;margin-top:4px"><span class="headlineMedium tnum" style="font-weight:500">6.198 file</span><span class="titleMedium tnum">· 11,8 GB</span></div>
    <div class="bodySmall tnum" style="margin-top:4px">6 file dikeluarkan (4 isi berbeda, 2 berubah)</div>
  </div>
  <div class="row" style="gap:6px">{"".join(f'<div class="thumb sp">{ic("video" if i==2 else "image",size=20)}</div>' for i in range(6))}</div>
  <div class="row"><span class="labelLarge" style="color:var(--primary)">Lihat daftar lengkap</span>{ic("chev",size=18,color="var(--primary)")}</div>
  <div class="card c-out" style="padding:12px 16px">
    <div class="kv bodyMedium"><span>Manifest</span><span>Backup-HP-Rina-Des2026</span></div>
    <div class="kv bodyMedium"><span>Umur manifest</span><span class="tnum" style="color:var(--safe);font-weight:500">2 hari</span></div>
    <div class="kv bodyMedium"><span>File masih baru (&lt; 30 hari)</span><span class="tnum">0 ikut · 312 tidak dipilih</span></div>
  </div>
  <div><div class="labelLarge" style="margin-bottom:8px">Metode</div>
    <div class="seg"><div class="on">{ic("check")}Pindah ke Sampah</div><div>Hapus permanen</div></div>
    <div class="bodySmall v" style="margin-top:8px">File dipindah ke folder Sampah app dan bisa dipulihkan. Ruang baru bebas setelah Sampah dikosongkan.</div></div>
</div>
<div class="bbar gap8"><div class="btn b-full b-filled">{ic("delete")}Pindahkan 6.198 file ke Sampah</div><div class="bodySmall v tnum" style="text-align:center">size &amp; tanggal ubah dicek ulang tepat sebelum dipindah</div></div>
""" + GEST)

# 12 Permanent delete sheet (ketik HAPUS) — state: belum lengkap
S["12_delete_permanent_sheet"] = (False, statusbar() + topbar("Tinjau sebelum hapus", actions=()) + f"""
<div class="ct"><div class="card" style="background:var(--safe-container);color:var(--on-safe-container);height:110px"></div></div>
<div class="scrim"></div>
<div class="sheet"><div class="handle"></div>
  <div class="row" style="gap:12px">{ic("warning",size=28,color="var(--error)")}<div class="headlineSmall">Hapus permanen?</div></div>
  <div class="bodyMedium v" style="margin-top:12px"><b class="tnum" style="color:var(--on-surface);font-weight:500">6.198 file · 11,8 GB</b> akan dihapus langsung tanpa melewati Sampah. Tindakan ini <b style="color:var(--error);font-weight:500">tidak bisa dibatalkan</b>.</div>
  <div class="banner" style="background:var(--error-container);color:var(--on-error-container);margin-top:16px">{ic("info",size=20)}<div class="bodySmall">Disarankan: pakai "Pindah ke Sampah" kecuali Anda punya salinan kedua dari backup ini.</div></div>
  <div class="bodyMedium" style="margin-top:20px">Ketik <b class="mono" style="font-size:14px;font-weight:500">HAPUS</b> untuk mengonfirmasi</div>
  <div class="tf" style="margin-top:12px"><label>Konfirmasi</label><span class="tnum">HAP</span><span class="caret"></span></div>
  <div class="bodySmall v" style="margin-top:4px;padding-left:16px">Huruf kapital, persis sama</div>
  <div class="gap8" style="margin-top:20px"><div class="btn b-full b-dis">{ic("delete")}Hapus permanen</div><div class="btn b-full b-text">Batal, kembali ke Sampah</div></div>
</div>
""" + GEST)

# 13 Delete result
S["13_delete_result"] = (False, statusbar() + topbar("Selesai", back=False, actions=("close",)) + f"""
<div class="ct" style="padding-top:16px">
  <div style="width:72px;height:72px;border-radius:36px;background:var(--safe-container);color:var(--on-safe-container);display:flex;align-items:center;justify-content:center">{ic("check_circle",size=40)}</div>
  <div class="headlineSmall tnum" style="margin-top:20px">6.196 file dipindah ke Sampah</div>
  <div class="bodyMedium v" style="margin-top:6px">11,8 GB siap dibebaskan. Kosongkan Sampah kapan saja untuk benar-benar mengosongkan ruang.</div>
  <div class="card c-out" style="margin-top:20px">
    <div class="row" style="gap:8px">{st("safe","OK")}<span class="sp"></span><span class="titleMedium tnum">6.196</span></div>
    <div class="row" style="gap:8px;margin-top:10px">{st("pending","Dilewati: berubah","sync")}<span class="sp"></span><span class="titleMedium tnum">2</span></div>
    <div class="row" style="gap:8px;margin-top:10px">{st("err","Gagal")}<span class="sp"></span><span class="titleMedium tnum">0</span></div>
    <div class="bodySmall v" style="margin-top:12px">Verifikasi pasca-pindah: semua path asal sudah kosong. Log batch #B-20261217-2331 tersimpan.</div>
  </div>
</div>
<div style="position:absolute;left:16px;right:16px;bottom:100px" class="gap8"><div class="btn b-full b-filled">Kembali ke Ringkasan</div><div class="btn b-full b-out">{ic("delete")}Buka Sampah</div></div>
<div class="snack" style="bottom:28px"><span class="sp tnum">6.196 file dipindah</span><b>URUNGKAN</b></div>
""" + GEST)

# 14 Trash
S["14_trash"] = (False, statusbar() + ltopbar("Sampah", actions=("more",), sub="12,4 GB · 6.431 file · tidak dikosongkan otomatis") + f"""
<div class="ct gap12" style="margin-top:-4px">
  <div class="banner" style="background:var(--surface-container-high)">{ic("info",size=20,color="var(--on-surface-variant)")}<div class="bodySmall v">Disimpan di <span class="mono">/sdcard/.BackupVerifier-Sampah/</span> (tersembunyi dari galeri). Ruang storage baru bebas setelah dikosongkan.</div></div>
  <div class="card c-low">
    <div class="row"><div class="sp"><div class="titleSmall tnum">17 Des 2026, 23.31</div><div class="bodySmall v tnum">DCIM/Camera · 6.196 file</div></div><div class="titleMedium tnum">11,8 GB</div></div>
    <div class="row" style="gap:6px;margin-top:12px">{"".join(f'<div class="thumb sp">{ic("image",size=18)}</div>' for _ in range(5))}</div>
    <div class="row" style="gap:8px;margin-top:12px;justify-content:flex-end"><div class="btn b-text">{ic("restore")}Pulihkan</div><div class="btn b-errout">{ic("delete")}Kosongkan</div></div>
  </div>
  <div class="card c-low">
    <div class="row"><div class="sp"><div class="titleSmall tnum">10 Des 2026, 19.02</div><div class="bodySmall v tnum">Pictures/Screenshots · 235 file</div></div><div class="titleMedium tnum">0,6 GB</div></div>
    <div class="row" style="gap:8px;margin-top:12px;justify-content:flex-end"><div class="btn b-text">{ic("restore")}Pulihkan</div><div class="btn b-errout">{ic("delete")}Kosongkan</div></div>
  </div>
</div>
<div style="position:absolute;left:16px;right:16px;bottom:112px"><div class="btn b-full b-errout">{ic("delete")}Kosongkan semua Sampah · 12,4 GB</div></div>
""" + nav("Sampah") + GEST)

# 15 History / log
def logrow(t, sub, size, chip):
    return f"""<div class="li two"><div class="lead" style="background:var(--surface-container-high);color:var(--on-surface-variant)">{ic("history")}</div>
    <div class="txt"><div class="bodyLarge tnum ell">{t}</div><div class="bodySmall v tnum ell">{sub}</div><div style="margin-top:4px">{chip}</div></div><div class="trail labelLarge tnum">{size}</div></div>"""

S["15_history_log"] = (False, statusbar() + ltopbar("Riwayat", actions=("download",), sub="Log hapus disimpan ≥ 365 hari") + f"""
<div class="ct" style="margin-top:-4px"><div class="seg"><div class="on">{ic("check")}Semua</div><div>Sampah</div><div>Permanen</div><div>Gagal</div></div></div>
<div class="sub labelLarge">Desember 2026</div>
{logrow("17 Des, 23.31 · Pindah ke Sampah","DCIM/Camera · 6.198 file · #B-20261217-2331","11,8 GB",st("safe","6.196 OK")+" "+st("pending","2 dilewati","sync"))}
<div class="div"></div>
{logrow("12 Des, 08.47 · Hapus permanen","Movies/4K · 7 file · #B-20261212-0847","9,2 GB",st("err","Permanen","delete"))}
<div class="div"></div>
{logrow("10 Des, 19.02 · Pindah ke Sampah","Pictures/Screenshots · 235 file","0,6 GB",st("safe","235 OK"))}
<div class="div"></div>
{logrow("10 Des, 18.55 · Pulihkan","Download · 3 file","42 MB",st("pending","Dipulihkan","restore"))}
<div class="snack" style="bottom:112px"><span class="sp">Ekspor ke log_hapus_2026-12-17.csv</span><b>BUKA</b></div>
""" + nav("Riwayat") + GEST)

# 16 Settings
S["16_settings"] = (False, statusbar() + topbar("Pengaturan", actions=()) + f"""
<div class="sub labelLarge">Keselamatan</div>
<div style="padding:4px 16px 0"><div class="row"><div class="sp"><div class="bodyLarge">File dianggap "masih baru"</div><div class="bodySmall v">Diubah kurang dari N hari lalu</div></div><div class="titleMedium tnum" style="color:var(--primary)">30 hari</div></div>
<div class="sl" style="margin-top:4px"><div class="tr"></div><div class="ac" style="width:calc(33.3% - 4px)"></div><div class="th" style="left:calc(33.3% - 2px)"></div></div>
<div class="row bodySmall v tnum"><span>0</span><span class="sp"></span><span>90</span></div></div>
<div class="li two"><div class="txt"><div class="bodyLarge">Folder dikecualikan</div><div class="bodySmall v tnum">Android/ · folder titik · file 0 byte (terkunci) + 2 buatan Anda</div></div>{ic("chev",color="var(--on-surface-variant)")}</div>
<div class="li two"><div class="txt"><div class="bodyLarge">Metode hapus default</div><div class="bodySmall v">Pindah ke Sampah (disarankan)</div></div>{ic("chev",color="var(--on-surface-variant)")}</div>
<div class="div"></div>
<div class="sub labelLarge">Performa</div>
<div class="li two"><div class="txt"><div class="bodyLarge">Mode hemat panas</div><div class="bodySmall v">Satu file sekaligus saat termal MODERATE</div></div><div class="sw on"></div></div>
<div class="li two"><div class="txt"><div class="bodyLarge">Notifikasi progres</div><div class="bodySmall v">Tampil saat pemindaian berjalan</div></div><div class="sw on"></div></div>
<div class="div"></div>
<div class="sub labelLarge">Tampilan</div>
<div style="padding:4px 16px 8px"><div class="seg"><div>Sistem</div><div class="on">{ic("check")}Terang</div><div>Gelap</div></div></div>
<div class="li two"><div class="txt"><div class="bodyLarge">Warna dinamis (Material You)</div><div class="bodySmall v">Mati — warna status harus konsisten</div></div><div class="sw"></div></div>
<div class="li"><div class="txt"><div class="bodyLarge">Tentang &amp; lisensi</div><div class="bodySmall v tnum">v0.1.0-personal</div></div></div>
""" + GEST)

S["17_dashboard_manifest_blocked"] = (False, dashboard(blocked=True))
S["18_dashboard_dark"] = (True, dashboard(dark=True))

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    htmldir = os.path.join(HERE, "html"); os.makedirs(htmldir, exist_ok=True)
    from playwright.sync_api import sync_playwright
    with sync_playwright() as p:
        b = p.chromium.launch(executable_path="/usr/bin/google-chrome")
        ctx = b.new_context(viewport={"width": 360, "height": 780}, device_scale_factor=3)
        pg = ctx.new_page()
        for name, (dark, body) in S.items():
            f = os.path.join(htmldir, name + ".html")
            open(f, "w").write(page(body, dark, name))
            pg.goto("file://" + f); pg.wait_for_timeout(150)
            pg.screenshot(path=os.path.join(OUT, name + ".png"))
            print("ok", name)
        b.close()
