#!/usr/bin/env python3
"""PLACEHOLDER art for the windspar, the Welkin's rigging wood (#3393), until its own art is drawn.

    python3 tools/textures/windspar_placeholders.py [--check]

The windspar is a wind-flagged conifer above the cloud sea: silver-grey bark weathered by the wind, pale straw timber,
blue-grey needles. Until it is drawn, every texture of the redwood's family is recoloured into those ramps: each pixel
keeps its brightness and takes the windspar's hue (block, item, entity and GUI textures, and the leaves). Normal and
specular maps (_n, _s) are copied as they are. Existing files are left alone (they may be the real art by then);
--check exits 1 when one is missing.
"""
from __future__ import annotations

import colorsys
import os
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
TEX = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures")
SOURCE, WOOD = "redwood", "windspar"
SKIP = ("heartwood", "sapling")
# (hue, saturation scale, lift): bark silver-grey, timber pale straw, needles blue-grey green
BARK = (0.10, 0.25, 0.18)
TIMBER = (0.12, 0.55, 0.22)
NEEDLES = (0.42, 0.55, 0.05)


def tone(path: str) -> tuple[float, float, float]:
    name = os.path.basename(path)
    if "leaves" in name:
        return NEEDLES
    bark = ("_log" in name and "stripped" not in name and "top" not in name) or name.endswith("_wood.png")
    return BARK if bark else TIMBER


def recolour(src: str, dst: str) -> None:
    hue, sat, lift = tone(dst)
    im = Image.open(src).convert("RGBA")
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            _, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            v = min(1.0, v * (1 - lift) + lift)
            rr, gg, bb = colorsys.hsv_to_rgb(hue, min(1.0, s * sat), v)
            px[x, y] = (round(rr * 255), round(gg * 255), round(bb * 255), a)
    im.save(dst)


def pairs() -> list[tuple[str, str]]:
    out = []
    for dirpath, _, files in os.walk(TEX):
        for f in files:
            if SOURCE not in f or any(k in f for k in SKIP) or not f.endswith(".png") or "/biome" in dirpath:
                continue
            out.append((os.path.join(dirpath, f), os.path.join(dirpath, f.replace(SOURCE, WOOD))))
    return sorted(out)


def main() -> None:
    check = "--check" in sys.argv
    missing = [d for _, d in pairs() if not os.path.exists(d)]
    if check:
        if missing:
            sys.exit(f"{len(missing)} windspar textures missing, e.g. {os.path.relpath(missing[0], ROOT)}")
        print("windspar placeholders present")
        return
    for src, dst in pairs():
        if os.path.exists(dst):
            continue
        if dst.endswith(("_n.png", "_s.png")):
            Image.open(src).save(dst)
        else:
            recolour(src, dst)
    print(f"wrote {len(missing)} windspar placeholder textures")


if __name__ == "__main__":
    main()
