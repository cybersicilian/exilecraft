#!/usr/bin/env python3
"""Animates the Exilecraft title logo through the pack's technology ladder, as one APNG for FancyMenu.

Reads pack/config/fancymenu/assets/exilecraft_logo.png (built by title-art.py) and writes exilecraft_logo.apng beside
it. Only the big EXILECRAFT letters change; the BC27 plaque, chains, lantern and motto stay as drawn. The letters'
light and shade are kept and remapped onto each era's material ramp, and a slanted glowing front sweeps one era into
the next:

  stone and timber (Act 0) -> brass and rotation (Create) -> copper and electricity -> steel and laser -> stone ...

The power ladder is docs/progression (rotation, then electricity, then laser; #1104). Frames that don't move are held
by their duration instead of repeated, which keeps the file small and FancyMenu's frame textures few.

Usage: python3 pack/tools/title-logo-anim.py   (needs Pillow)
"""
import math
import random
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "config" / "fancymenu" / "assets"
WIDTH = 800  # FancyMenu draws it 270 GUI units wide: 810 px at GUI scale 3
WIPE_FRAMES, WIPE_MS = 8, 70
SLANT = 0.35  # the front leans: x + SLANT * y is what it passes


def ramp(*stops):
    """A 256-entry colour ramp through evenly spaced RGB stops, dark to light."""
    out = []
    for i in range(256):
        t = i / 255 * (len(stops) - 1)
        a, b = stops[int(t)], stops[min(int(t) + 1, len(stops) - 1)]
        f = t - int(t)
        out.append(tuple(round(a[k] + (b[k] - a[k]) * f) for k in range(3)))
    return out


# name, material ramp, crack colour (None: cracks are dark seams), front glow, effect
ERAS = [
    ("stone", ramp((14, 14, 16), (58, 60, 58), (104, 108, 98), (150, 152, 140), (205, 204, 192)), None, (255, 236, 200), None),
    ("rotation", ramp((26, 14, 6), (102, 64, 22), (184, 132, 48), (232, 192, 96), (255, 240, 190)), None, (255, 214, 120), "glint"),
    ("electric", ramp((24, 8, 6), (104, 42, 22), (184, 92, 48), (226, 146, 92), (255, 214, 176)), (150, 210, 255), (170, 225, 255), "arcs"),
    ("laser", ramp((8, 10, 14), (40, 46, 58), (88, 98, 116), (148, 158, 176), (214, 222, 236)), (255, 60, 48), (255, 90, 70), "pulse"),
]


def masks(img):
    """Which pixels are the big letters, and which of those are the drawn glowing cracks."""
    w, h = img.size
    px = img.load()
    plaque = (round(w * 0.317), round(w * 0.683))  # BC27 plaque and its chains, under the letters
    lantern = round(w * 0.95)
    letters, cracks = set(), set()
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a < 8:
                continue
            band = y < h * 0.632 or (y < h * 0.748 and (x < plaque[0] or plaque[1] < x < lantern))
            if not band:
                continue
            letters.add((x, y))
            if b > r + 50 and g > r + 30:
                cracks.add((x, y))
    return letters, cracks


def luma(c):
    return min(255, int(0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2]))


def add(c, glow, k):
    return tuple(min(255, int(c[i] + glow[i] * k)) for i in range(3))


def paint(base, letters, cracks, era, t, rng):
    """One era's look at time t (0..1 through its effect)."""
    name, rmp, crack, _, effect = era
    px = base.load()
    out = {}
    w = base.width
    arcs = {p for p in cracks if rng.random() < 0.55} if effect == "arcs" else set()
    for p in letters:
        r, g, b, a = px[p]
        lum = luma((r, g, b))
        if p in cracks:
            if crack is None:
                c = rmp[max(0, lum // 4)]  # a dark mortar seam
            elif effect == "arcs":
                c = add(rmp[60], crack, 1.0) if p in arcs else rmp[70]
            else:  # pulse
                k = 0.55 + 0.45 * math.sin(t * 2 * math.pi)
                c = add(rmp[40], crack, k)
        else:
            c = rmp[lum]
        if effect == "glint":  # a band of light across the brass
            d = abs(p[0] + SLANT * p[1] - (-200 + t * (w + 400)))
            if d < 60:
                c = add(c, (255, 240, 200), 0.6 * (1 - d / 60))
        out[p] = (*c, a)
    return out


def compose(base, layers):
    img = base.copy()
    px = img.load()
    for layer in layers:
        for p, c in layer.items():
            px[p] = c
    return img


def wipe(base, letters, old, new, era_new, f):
    """The front at fraction f: new era behind it, old ahead, a glow along it."""
    w = base.width
    front = -80 + f * (w + 160 + SLANT * base.height)
    glow = era_new[3]
    layer = {}
    for p in letters:
        s = p[0] + SLANT * p[1]
        c = new[p] if s < front else old[p]
        d = abs(s - front)
        if d < 18:
            c = (*add(c[:3], glow, 0.9 * (1 - d / 18)), c[3])
        layer[p] = c
    return layer


def frames():
    """(image, milliseconds, era index) per frame; a wipe counts as the era it leaves."""
    base = Image.open(ASSETS / "exilecraft_logo.png").convert("RGBA")
    base = base.resize((WIDTH, round(base.height * WIDTH / base.width)), Image.LANCZOS)
    letters, cracks = masks(base)
    rng = random.Random(27)
    out = []
    for i, era in enumerate(ERAS):
        effect = era[4]
        steps = {None: [(0.0, 1500)], "glint": [(k / 10, 90) for k in range(11)] + [(1.0, 500)],
                 "arcs": [(k / 8, 110) for k in range(14)], "pulse": [(k / 10, 120) for k in range(10)]}[effect]
        for t, ms in steps:
            out.append((compose(base, [paint(base, letters, cracks, era, t, rng)]), ms, i))
        nxt = ERAS[(i + 1) % len(ERAS)]
        old = paint(base, letters, cracks, era, steps[-1][0], rng)
        new = paint(base, letters, cracks, nxt, 0.0, rng)
        for k in range(1, WIPE_FRAMES + 1):
            out.append((compose(base, [wipe(base, letters, old, new, nxt, k / (WIPE_FRAMES + 1))]), WIPE_MS, i))
    return out


if __name__ == "__main__":
    seq = frames()
    first, rest = seq[0][0], [f for f, *_ in seq[1:]]
    dest = ASSETS / "exilecraft_logo.apng"
    first.save(dest, format="PNG", save_all=True, append_images=rest, duration=[s[1] for s in seq], loop=0,
               disposal=0, blend=0, optimize=True)
    print(f"wrote {dest.name}: {len(seq)} frames, {sum(s[1] for s in seq) / 1000:.1f} s, {dest.stat().st_size // 1024} KiB")
