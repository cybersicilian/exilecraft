#!/usr/bin/env python3
"""Draws the advancement tree's tab backgrounds ("grounds") as one family (Ian, 2026-11-30: the vanilla block
backgrounds were a hideous colour pairing: honeycomb, redstone, purpur, prismarine and bookshelf side by side).

Every ground is a quiet 16x16 tile at one value and a low chroma, so the tabs read as a set and the node frames,
lines and titles stay the loudest thing on screen. The hue is the tab's only character:
  act tabs    dark speckled stone (the road, act by act)
  trade tabs  a touch lighter, a grained hide (the crafts)
Written to mods/exile-core/.../textures/gui/advancements/backgrounds/<tab>.png; a tab source names it as
"background": "exile_core:textures/gui/advancements/backgrounds/<tab>.png".

    python3 tools/advancements/grounds.py           # write
    python3 tools/advancements/grounds.py --check   # write nothing; exit 1 when a tile is stale or missing
"""
import argparse
import colorsys
import io
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/advancements/backgrounds")

# family -> (lightness, saturation) of the base; every tab of a family shares them
FAMILIES = {"act": (0.20, 0.16), "trade": (0.24, 0.20)}
# tab -> (family, hue in degrees)
TABS = {
    "landfall": ("act", 38), "first_spark": ("act", 4), "shards_and_steam": ("act", 22),
    "foundry_keeper": ("act", 235), "slag_regent": ("act", 14), "warden": ("act", 195),
    "tolling_ring": ("act", 268), "wither": ("act", 30), "ender_dragon": ("act", 52),
    "above_the_sky": ("act", 255),
    "kitchen": ("trade", 10), "fields": ("trade", 70), "apiary": ("trade", 42), "critters": ("trade", 28),
    "fishing": ("trade", 188), "alchemy": ("trade", 95), "botany": ("trade", 120), "dark_arts": ("trade", 345),
    "glyphcraft": ("trade", 292), "spellcraft": ("trade", 265), "library": ("trade", 20), "commons": ("trade", 32),
}


def noise(x, y, seed):
    """A repeatable value in [0, 1) per pixel (no PRNG state, so every run draws the same tile)."""
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65536.0


def rgb(h, l, s):
    r, g, b = colorsys.hls_to_rgb(h / 360.0, max(0.0, min(1.0, l)), s)
    return round(r * 255), round(g * 255), round(b * 255), 255


def tile(family, hue, seed):
    l0, s = FAMILIES[family]
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        # a hide's grain runs in rows: each row leans a little lighter or darker
        row = (noise(0, y, seed + 7) - 0.5) * 0.025 if family == "trade" else 0.0
        for x in range(16):
            n = noise(x, y, seed)
            l = l0 + row + (n - 0.5) * 0.03
            if n > 0.93:
                l -= 0.035          # a dark fleck
            elif family == "act" and n < 0.05:
                l += 0.03           # a pale grain of stone
            img.putpixel((x, y), rgb(hue, l, s))
    return img


def png(img):
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--check", action="store_true", help="write nothing; exit 1 when a tile is stale or missing")
    args = ap.parse_args()
    stale = []
    os.makedirs(OUT, exist_ok=True)
    for i, (tab, (family, hue)) in enumerate(sorted(TABS.items())):
        data, path = png(tile(family, hue, i + 1)), os.path.join(OUT, tab + ".png")
        if os.path.exists(path) and open(path, "rb").read() == data:
            continue
        stale.append(os.path.relpath(path, ROOT))
        if not args.check:
            with open(path, "wb") as f:
                f.write(data)
    for name in sorted(os.listdir(OUT)):
        if name.endswith(".png") and name[:-4] not in TABS:
            stale.append(os.path.relpath(os.path.join(OUT, name), ROOT) + " (no tab)")
    if args.check and stale:
        print("stale grounds:\n  " + "\n  ".join(stale))
        sys.exit(1)
    print(("would write " if args.check else "wrote ") + str(len(stale)) + " ground(s)")


if __name__ == "__main__":
    main()
