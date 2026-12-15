#!/usr/bin/env python3
"""Exile Wilderness item sprites drawn by vanilla's item rules from palette.json's ramps.

- The atlas: a leather-bound book seen from the upper left, so the light falls the way it does on every pack item:
  the gilt-edged page tops and the spine catch it, the bottom and right edges are in shadow. A brass compass rose is
  tooled into the cover, its top and left points lit.
- Raw enderite and the enderite ingot (#1073): the pack's raw chunk and Frontier ingot (oritech_items' shapes, so every
  raw metal and ingot shares a silhouette) on palette.json's `enderite` ramp.

    python3 tools/textures/wild_items.py [--check]
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from item_drafts import drawn  # noqa: E402
from core_items_art import DIGITS, Legend, pal  # noqa: E402
from oritech_items import draw  # noqa: E402
from sprite_kit import ascii_canvas  # noqa: E402

HERE = Path(__file__).resolve().parent
OUT = HERE.parents[1] / "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/item"
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]

# Digits leather (0 rim .. 5 lit); a-d parchment page edges; g-j brass, k its shadow.
ATLAS = [
    "................",
    "..000000000000..",
    ".0dddddddddddc0.",
    ".0cbbbbbbbbbba0.",
    ".05444444444430.",
    ".05244333333320.",
    ".0ig43333j33320.",
    ".05243333i33320.",
    ".0524333ihg3320.",
    ".05243jihkggk20.",
    ".0524333hgk3320.",
    ".0ig43333g33320.",
    ".05243333k32220.",
    ".04122222222210.",
    "..000000000000..",
    "................",
]
ATLAS_LEGEND: Legend = {**pal("leather", DIGITS), **{"a": ("parchment", 2), "b": ("parchment", 4),
                                                     "c": ("parchment", 5), "d": ("parchment", 6)},
                        "g": ("brass", 3), "h": ("brass", 4), "i": ("brass", 5), "j": ("brass", 6),
                        "k": ("brass", 1)}

SPRITES = {"atlas": (ATLAS, ATLAS_LEGEND)}
# item -> (oritech_items kind, ramp, seed)
METALS = {"raw_enderite": ("raw", "enderite", 611), "enderite_ingot": ("ingot", "enderite", 612),
          "enderite_nugget": ("nugget", "enderite", 613)}


def images() -> dict[str, "Image.Image"]:
    out = {name: ascii_canvas([row.replace(" ", ".") for row in art], legend).render(RAMPS)
           for name, (art, legend) in SPRITES.items()}
    out.update({name: draw(kind, mat, seed).render(RAMPS) for name, (kind, mat, seed) in METALS.items()})
    return out


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    ours = drawn()  # redrawn from a draft (item_drafts.py)
    for name, img in images().items():
        if f"exile_wilderness:item/{name}" in ours:
            continue
        path = OUT / f"{name}.png"
        if check:
            from PIL import Image, ImageChops
            if not path.exists() or ImageChops.difference(Image.open(path).convert("RGBA"), img).getbbox():
                stale.append(name)
        else:
            img.save(path)
    if stale:
        print("stale:", ", ".join(stale))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
