#!/usr/bin/env python3
"""PLACEHOLDER art for HarvestCraft 2's orchard (#2521), until its own art is drawn (#2770). Nothing here is
final: delete each output as its real art lands.

    python3 tools/textures/orchard_placeholders.py [--check]

Writes, under mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures:
  - block/<tree>_leaves.png for the 17 grafted trees: plain clumped foliage in one hue per tree, holed like vanilla's
    leaves (not the trees' own leaf shapes);
  - block/<vine>_vine_stage0..3.png and item/<vine>_cutting.png for the pepper, vanilla and passion fruit vines;
  - block/dragonfruit_fruit.png, the dragon fruit's skin on Dynamic Trees Plus's saguaro fruit model;
  - the olive, pawpaw, guava and star fruit woods: copies of a fruit wood's art (harvestcraft_table.NEW_WOODS names
    which), every block, item, entity and GUI texture and its _n/_s maps (Exile Core's gen_crates.py draws their
    crates from these planks).
Existing files are left alone (they may be the real art by then); --check exits 1 when one is missing.
"""
from __future__ import annotations

import os
import re
import shutil
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "../.."))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(ROOT, "tools/progression/generators/food"))
from pixel_style import N, clumps, rng  # noqa: E402
from harvestcraft_table import GRAFTED, NEW_WOODS, VINE_ID  # noqa: E402

TEX = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures")
# foliage ramps, darkest first: a hue per tree so the placeholders are told apart in the world
LEAF = {
    "apricot": ("26401c", "345a26", "467532", "5c8f3f"), "plum": ("2c3a22", "3c4f2c", "506a38", "678545"),
    "grapefruit": ("1f3f1a", "2b5823", "3a732e", "4d8f3b"), "lime": ("1c4a1c", "276426", "348132", "46a042"),
    "rambutan": ("21401f", "2e5a2a", "3f7638", "549247"), "gooseberry": ("2f4a24", "3f6330", "547e3e", "6c9a4e"),
    "candlenut": ("3a4a36", "4f6249", "687e5f", "849b78"), "nutmeg": ("1a3a20", "24522c", "316c3a", "428a4b"),
    "olive": ("3f4a3a", "57634f", "717e67", "8f9a83"), "pawpaw": ("23441f", "305e2a", "417a37", "579747"),
    "soursop": ("1b3d22", "26562f", "33703d", "458d4f"), "guava": ("2f4522", "40602e", "557c3c", "6e984d"),
    "papaya": ("2a4d1e", "3a6928", "4d8634", "65a543"), "starfruit": ("244a26", "316535", "418145", "559e58"),
    "tamarind": ("2c4220", "3c5a2b", "507438", "688f48"), "jackfruit": ("1d3c1b", "295325", "376c31", "498940"),
    "breadfruit": ("223f1a", "2f5824", "3f7330", "538f3e"),
}
VINE = {"pepper": "a3241e", "vanilla": "4f6b2a", "passion_fruit": "6a3a7a"}   # the fruit on a ripe vine
STEM = ("2e4a1e", "41662a", "578338")
ORDER = ["block", "item", "entity/boat", "entity/chest_boat", "entity/signs", "entity/signs/hanging", "gui/hanging_signs"]


def hexrgb(h: str) -> tuple[int, int, int, int]:
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255


def leaves(stem: str, seed: int) -> Image.Image:
    ramp = LEAF[stem]
    shade = clumps(seed, [0, 1, 2, 3], [2, 4, 4, 2])
    holes = clumps(seed + 7, [0, 1], [3, 7], grain=1) == 0
    out = np.zeros((N, N, 4), np.uint8)
    for y in range(N):
        for x in range(N):
            out[y, x] = (0, 0, 0, 0) if holes[y, x] else hexrgb(ramp[shade[y, x]])
    return Image.fromarray(out, "RGBA")


def vine(fruit: str, stage: int, seed: int) -> Image.Image:
    """A vine on a stake: the stem climbs with the stage, leaves off it, fruit at stage 3."""
    out = np.zeros((N, N, 4), np.uint8)
    top = (12, 8, 4, 1)[stage]
    r = rng(seed)
    for y in range(top, N):
        out[y, 7] = hexrgb("6b4a2c")                      # the stake
        x = 8 + (1 if (y // 3) % 2 else 0)
        out[y, x] = hexrgb(STEM[1])
        if y % 3 == 0:
            for dx in (-2, -1, 2, 3):
                if 0 <= x + dx < N and r.random() < 0.8:
                    out[y, x + dx] = hexrgb(STEM[int(r.integers(0, 3))])
    if stage == 3:
        for y in range(top + 2, N - 2, 4):
            out[y, 10] = out[y + 1, 10] = hexrgb(fruit)
    return Image.fromarray(out, "RGBA")


def cutting(fruit: str) -> Image.Image:
    out = np.zeros((N, N, 4), np.uint8)
    for i in range(3, 13):
        out[15 - i, i] = hexrgb(STEM[0])
        if i % 3 == 0:
            out[14 - i, i] = out[15 - i, i + 1] = hexrgb(STEM[2])
    out[3, 12] = out[3, 13] = hexrgb(fruit)
    return Image.fromarray(out, "RGBA")


def dragonfruit_skin() -> Image.Image:
    shade = clumps(2521, [0, 1, 2], [2, 5, 3])
    ramp = ("a8124f", "d02a6a", "e8558a")
    out = np.array([[hexrgb(ramp[shade[y, x]]) for x in range(N)] for y in range(N)], np.uint8)
    for y in range(1, N, 4):
        for x in range((y // 4) % 2 * 2, N, 4):
            out[y, x] = hexrgb("7da23a")                  # the scales' green tips
    return Image.fromarray(out, "RGBA")


def wood_copies() -> dict[str, str]:
    """New wood's texture path -> the donor fruit wood's file it copies."""
    out = {}
    for wood, (_, donor) in NEW_WOODS.items():
        name = re.compile(rf"^(stripped_)?{donor}(_[a-z_]+)?(\.png|\.png\.mcmeta)$")
        for sub in ORDER:
            d = os.path.join(TEX, sub)
            if not os.path.isdir(d):
                continue
            for f in sorted(os.listdir(d)):
                if name.match(f) and not f.startswith(f"{donor}_leaves"):
                    out[os.path.join(d, f.replace(donor, wood, 1))] = os.path.join(d, f)
    return out


def images() -> dict[str, Image.Image]:
    out = {}
    for i, stem in enumerate(sorted(GRAFTED)):
        out[os.path.join(TEX, f"block/{stem}_leaves.png")] = leaves(stem, 2521 + 10 * i)
    for i, vid in enumerate(sorted(VINE_ID.values())):
        for st in range(4):
            out[os.path.join(TEX, f"block/{vid}_vine_stage{st}.png")] = vine(VINE[vid], st, 2600 + 10 * i + st)
        out[os.path.join(TEX, f"item/{vid}_cutting.png")] = cutting(VINE[vid])
    out[os.path.join(TEX, "block/dragonfruit_fruit.png")] = dragonfruit_skin()
    return out


def main(check: bool) -> int:
    missing = []
    for path, img in images().items():
        if not os.path.exists(path):
            missing.append(path)
            if not check:
                img.save(path)
    for path, src in wood_copies().items():
        if not os.path.exists(path):
            missing.append(path)
            if not check:
                shutil.copyfile(src, path)
    print(f"{len(missing)} placeholder{'s' if len(missing) != 1 else ''} {'missing' if check else 'written'}")
    return 1 if check and missing else 0


if __name__ == "__main__":
    sys.exit(main("--check" in sys.argv))
