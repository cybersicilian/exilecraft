#!/usr/bin/env python3
"""Draws the title and loading screen art for FancyMenu and Drippy Loading Screen (#323).

The palette is the UI kit's, copied from Exile Core's LedgerScreen (leather, brass, parchment) plus the style guide's one
Resonance blue-white glow. Art is drawn at 1/4 size and scaled up with nearest-neighbour, so it reads as vanilla-plus
pixel art at any GUI scale. Deterministic (fixed seed): rerun after a palette change and commit the PNGs.

Usage: python3 pack/tools/ui-kit-screens.py   (needs Pillow; writes pack/config/fancymenu/assets/)
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent.parent / "config" / "fancymenu" / "assets"

# UI kit (Exile Core LedgerScreen) and the Act 0 look (wood, stone, rope, raw copper; warm browns).
LEATHER, LEATHER_HI = (0x4A, 0x2E, 0x1C), (0x6B, 0x4A, 0x2E)
BRASS, BRASS_DARK, BRASS_HI = (0xB8, 0x91, 0x3E), (0x7A, 0x5A, 0x22), (0xD0, 0xA8, 0x50)
PAPER_EDGE = (0xC8, 0xB4, 0x88)
# Resonance has one colour: a soft blue-white glow (style guide). Core, mid, falloff.
RES_CORE, RES_MID, RES_OUT = (0xE8, 0xF4, 0xFF), (0x9A, 0xD0, 0xFF), (0x3F, 0x7F, 0xB8)
NIGHT_TOP, NIGHT_LOW = (0x07, 0x09, 0x12), (0x1C, 0x1A, 0x22)
GROUND, RUIN = (0x16, 0x10, 0x0C), (0x24, 0x1A, 0x12)


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def glow(img, cx, cy, radius, core=RES_CORE, mid=RES_MID, out=RES_OUT):
    """Additive radial glow, brightest at the centre."""
    px = img.load()
    for y in range(max(0, cy - radius), min(img.height, cy + radius + 1)):
        for x in range(max(0, cx - radius), min(img.width, cx + radius + 1)):
            d = math.hypot(x - cx, y - cy) / radius
            if d >= 1:
                continue
            t = (1 - d) ** 2.2
            c = lerp(out, mid, min(1, t * 2)) if t < 0.5 else lerp(mid, core, (t - 0.5) * 2)
            r, g, b = px[x, y][:3]
            px[x, y] = tuple(min(255, int(v + w * t)) for v, w in zip((r, g, b), c))


def brass_frame(d, w, h, inset=0, thick=3):
    """Riveted brass trim around the edge: dark outer line, brass body, a highlight on the inner edge."""
    for i in range(thick):
        col = BRASS_DARK if i == 0 else (BRASS if i < thick - 1 else BRASS_HI)
        d.rectangle([inset + i, inset + i, w - 1 - inset - i, h - 1 - inset - i], outline=col)
    for x in range(inset + 8, w - inset - 4, 24):  # rivets
        for y in (inset + 1, h - inset - 2):
            d.point((x, y), fill=BRASS_HI)
    for y in range(inset + 8, h - inset - 4, 24):
        for x in (inset + 1, w - inset - 2):
            d.point((x, y), fill=BRASS_HI)


def title(w=480, h=270, scale=4):
    """Act 0's sky: a sparse starfield with dark gaps where stars fell, the Hollow Star, and a ruined artificer tower
    on the horizon with a relay pylon still glowing Resonance blue-white."""
    rnd = random.Random(2027)
    img = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        d.line([(0, y), (w, y)], fill=lerp(NIGHT_TOP, NIGHT_LOW, y / h))
    gaps = [(rnd.randrange(w), rnd.randrange(h // 2), rnd.randrange(18, 40)) for _ in range(5)]
    for _ in range(260):
        x, y = rnd.randrange(w), rnd.randrange(int(h * 0.7))
        if any(math.hypot(x - gx, y - gy) < gr for gx, gy, gr in gaps):
            continue
        v = rnd.choice((90, 120, 150, 200))
        d.point((x, y), fill=(v, v, min(255, v + 10)))
    # The Hollow Star: cold white with a dark, hungry ring.
    hx, hy = int(w * 0.78), int(h * 0.2)
    glow(img, hx, hy, 22, core=(0xF4, 0xF6, 0xFF), mid=(0x8A, 0x90, 0xA8), out=(0x20, 0x22, 0x30))
    d.ellipse([hx - 4, hy - 4, hx + 4, hy + 4], outline=(0x05, 0x06, 0x0C))
    # Horizon hills and the tower ruin, in warm Act 0 browns.
    for x in range(w):
        y = int(h * 0.78 + 6 * math.sin(x / 37) + 4 * math.sin(x / 13 + 1))
        d.line([(x, y), (x, h)], fill=GROUND)
    tx = int(w * 0.2)
    d.polygon([(tx - 9, h * 0.8), (tx - 6, h * 0.42), (tx + 3, h * 0.38), (tx + 5, h * 0.47), (tx + 9, h * 0.8)], fill=RUIN)
    for wy in (0.5, 0.6, 0.7):
        d.rectangle([tx - 2, int(h * wy), tx, int(h * wy) + 3], fill=lerp(RUIN, BRASS_DARK, 0.6))
    px = int(w * 0.62)
    d.line([(px, int(h * 0.62)), (px, int(h * 0.8))], fill=RUIN, width=2)
    glow(img, px, int(h * 0.6), 14)
    brass_frame(ImageDraw.Draw(img), w, h)
    return img.resize((w * scale, h * scale), Image.NEAREST)


def leather(w, h, seed):
    """The Ledger's leather cover: dark, faintly grained, with a parchment-edge stitch line inside the brass."""
    rnd = random.Random(seed)
    img = Image.new("RGB", (w, h), LEATHER)
    px = img.load()
    for y in range(h):
        for x in range(w):
            n = rnd.random()
            if n > 0.97:
                px[x, y] = LEATHER_HI
            elif n < 0.03:
                px[x, y] = lerp(LEATHER, (0, 0, 0), 0.25)
    d = ImageDraw.Draw(img)
    for x in range(8, w - 8, 4):
        d.point((x, 6), fill=PAPER_EDGE)
        d.point((x, h - 7), fill=PAPER_EDGE)
    for y in range(8, h - 8, 4):
        d.point((6, y), fill=PAPER_EDGE)
        d.point((w - 7, y), fill=PAPER_EDGE)
    brass_frame(d, w, h)
    return img


def loading(w=480, h=270, scale=4):
    return leather(w, h, 11).resize((w * scale, h * scale), Image.NEAREST)


def emblem(size=64, scale=4):
    """A brass gear with a Resonance core: the loading screen's logo."""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    c, r = size // 2, size // 2 - 6
    for i in range(10):  # teeth
        a = i * math.tau / 10
        x, y = c + (r + 1) * math.cos(a), c + (r + 1) * math.sin(a)
        d.rectangle([x - 3, y - 3, x + 3, y + 3], fill=BRASS_DARK)
    d.ellipse([c - r, c - r, c + r, c + r], fill=BRASS, outline=BRASS_DARK)
    d.ellipse([c - r + 4, c - r + 4, c + r - 4, c + r - 4], outline=BRASS_HI)
    d.ellipse([c - 9, c - 9, c + 9, c + 9], fill=(0x12, 0x14, 0x1C), outline=BRASS_DARK)
    rgb = img.convert("RGB")
    glow(rgb, c, c, 9, out=RES_MID)
    glow(rgb, c, c, 5)
    core = rgb.crop((c - 9, c - 9, c + 10, c + 10))
    mask = Image.new("L", (19, 19), 0)
    ImageDraw.Draw(mask).ellipse([1, 1, 17, 17], fill=255)
    img.paste(core, (c - 9, c - 9), mask)
    return img.resize((size * scale, size * scale), Image.NEAREST)


def bar(w=200, h=8, fill=False, scale=4):
    """Progress bar: a brass-trimmed slot, filled with the Resonance glow as loading proceeds."""
    img = Image.new("RGB", (w, h), (0x12, 0x0C, 0x08))
    d = ImageDraw.Draw(img)
    if fill:
        for y in range(h):
            d.line([(0, y), (w, y)], fill=lerp(RES_CORE, RES_OUT, abs(y - h / 2) / (h / 2)))
    d.rectangle([0, 0, w - 1, h - 1], outline=BRASS_DARK)
    d.line([(1, 1), (w - 2, 1)], fill=BRASS_HI if not fill else RES_CORE)
    return img.resize((w * scale, h * scale), Image.NEAREST)


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    title().save(OUT / "exile_title.png")
    loading().save(OUT / "exile_loading.png")
    emblem().save(OUT / "exile_emblem.png")
    bar().save(OUT / "exile_bar_back.png")
    bar(fill=True).save(OUT / "exile_bar_fill.png")
    print("Wrote", ", ".join(sorted(p.name for p in OUT.glob("exile_*.png"))))
