"""Sumber tunggal token warna Backup Verifier.
Dipakai oleh: generator mockup (CSS vars), generator tabel DESIGN_SYSTEM.md, dan Color.kt.
"""

LIGHT = {
    "primary": "#00687A", "onPrimary": "#FFFFFF",
    "primaryContainer": "#B3EBF7", "onPrimaryContainer": "#001F26",
    "secondary": "#4A6268", "onSecondary": "#FFFFFF",
    "secondaryContainer": "#CDE7ED", "onSecondaryContainer": "#051F24",
    "tertiary": "#48607B", "onTertiary": "#FFFFFF",
    "tertiaryContainer": "#D0E4FF", "onTertiaryContainer": "#011D34",
    "error": "#B42318", "onError": "#FFFFFF",
    "errorContainer": "#FFDAD5", "onErrorContainer": "#410001",
    "background": "#F5FAFB", "onBackground": "#171D1E",
    "surface": "#F5FAFB", "onSurface": "#171D1E",
    "surfaceVariant": "#DBE4E6", "onSurfaceVariant": "#3F484A",
    "outline": "#6F797B", "outlineVariant": "#BFC8CA",
    "surfaceContainerLowest": "#FFFFFF", "surfaceContainerLow": "#EFF5F6",
    "surfaceContainer": "#E9EFF0", "surfaceContainerHigh": "#E3E9EA",
    "surfaceContainerHighest": "#DEE3E5",
    "surfaceDim": "#D5DBDC", "surfaceBright": "#F5FAFB",
    "inverseSurface": "#2B3133", "inverseOnSurface": "#ECF2F3",
    "inversePrimary": "#84D2E6", "scrim": "#000000",
}

DARK = {
    "primary": "#84D2E6", "onPrimary": "#00363F",
    "primaryContainer": "#004E5C", "onPrimaryContainer": "#B3EBF7",
    "secondary": "#B1CBD1", "onSecondary": "#1C3439",
    "secondaryContainer": "#334A50", "onSecondaryContainer": "#CDE7ED",
    "tertiary": "#B1C8E8", "onTertiary": "#1A3148",
    "tertiaryContainer": "#31485F", "onTertiaryContainer": "#D0E4FF",
    "error": "#FFB4AB", "onError": "#690005",
    "errorContainer": "#93000A", "onErrorContainer": "#FFDAD6",
    "background": "#0F1416", "onBackground": "#DEE3E5",
    "surface": "#0F1416", "onSurface": "#DEE3E5",
    "surfaceVariant": "#3F484A", "onSurfaceVariant": "#BFC8CA",
    "outline": "#899294", "outlineVariant": "#3F484A",
    "surfaceContainerLowest": "#0A0F10", "surfaceContainerLow": "#171D1E",
    "surfaceContainer": "#1B2122", "surfaceContainerHigh": "#252B2C",
    "surfaceContainerHighest": "#303637",
    "surfaceDim": "#0F1416", "surfaceBright": "#353A3C",
    "inverseSurface": "#DEE3E5", "inverseOnSurface": "#2B3133",
    "inversePrimary": "#00687A", "scrim": "#000000",
}

# Token semantik status file (extended colors, di luar ColorScheme M3)
SEM_LIGHT = {
    "safe": "#1B6B4A", "onSafe": "#FFFFFF", "safeContainer": "#B5F1CF", "onSafeContainer": "#002113",
    "fresh": "#745B00", "onFresh": "#FFFFFF", "freshContainer": "#FFE08A", "onFreshContainer": "#241A00",
    "unsafe": "#8A4F00", "onUnsafe": "#FFFFFF", "unsafeContainer": "#FFDCBF", "onUnsafeContainer": "#2D1600",
    "pending": "#4A6268", "onPending": "#FFFFFF", "pendingContainer": "#CDE7ED", "onPendingContainer": "#051F24",
}
SEM_DARK = {
    "safe": "#8FD8B0", "onSafe": "#003822", "safeContainer": "#005234", "onSafeContainer": "#ABF5CB",
    "fresh": "#E9C34A", "onFresh": "#3D2E00", "freshContainer": "#584400", "onFreshContainer": "#FFE08A",
    "unsafe": "#FFB874", "onUnsafe": "#4A2800", "unsafeContainer": "#6A3C00", "onUnsafeContainer": "#FFDCBF",
    "pending": "#B1CBD1", "onPending": "#1C3439", "pendingContainer": "#334A50", "onPendingContainer": "#CDE7ED",
}



def _lin(c):
    c = c / 255
    return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4


def lum(hexc):
    h = hexc.lstrip("#")
    r, g, b = (int(h[i:i + 2], 16) for i in (0, 2, 4))
    return 0.2126 * _lin(r) + 0.7152 * _lin(g) + 0.0722 * _lin(b)


def contrast(a, b):
    la, lb = lum(a), lum(b)
    hi, lo = max(la, lb), min(la, lb)
    return (hi + 0.05) / (lo + 0.05)


def pairs(scheme):
    """(role, on-role) pasangan yang wajib lolos AA teks."""
    out = []
    for k in scheme:
        if k.startswith("on"):
            base = k[2].lower() + k[3:]
            if base in scheme:
                out.append((base, k))
    return out


if __name__ == "__main__":
    bad = 0
    for name, sch in [("LIGHT", LIGHT), ("DARK", DARK), ("SEM_LIGHT", SEM_LIGHT), ("SEM_DARK", SEM_DARK)]:
        for base, on in pairs(sch):
            r = contrast(sch[base], sch[on])
            flag = "OK" if r >= 4.5 else "FAIL"
            bad += r < 4.5
            print(f"{name:10} {base:24} {sch[base]} / {on:26} {sch[on]}  {r:5.2f}  {flag}")
    # Warna status dipakai sebagai teks/ikon di atas surface & surfaceContainerLow
    for name, sem, base in [("L", SEM_LIGHT, LIGHT), ("D", SEM_DARK, DARK)]:
        for k in ["safe", "fresh", "unsafe", "pending"]:
            for s in ["surface", "surfaceContainerLow", "surfaceContainerLowest"]:
                r = contrast(sem[k], base[s]); bad += r < 4.5
                print(f"{name} {k:8} on {s:24} {r:5.2f} {'OK' if r>=4.5 else 'FAIL'}")
        for k in ["primary", "error", "onSurfaceVariant"]:
            for s in ["surface", "surfaceContainerHigh"]:
                r = contrast(base[k], base[s]); bad += r < 4.5
                print(f"{name} {k:8} on {s:24} {r:5.2f} {'OK' if r>=4.5 else 'FAIL'}")
    print("FAILS:", bad)
