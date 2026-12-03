#!/usr/bin/env python3
"""Cut the ChatGPT-painted material sheet into the swatches ``skin.py`` takes its painted detail from.

    python3 tools/textures/swatches.py [--check]

The sheet (``boss_drafts/material_swatches_raw.png``, prompt beside it) is a 4 x 4 grid of painted materials. Each
cell, trimmed of its edge, is scaled to 128 x 128 and written to ``swatches/<name>.png``. ``skin.py`` mirrors a
swatch into a 256 x 256 tile and reads only its light and dark, so the swatches shape the skin's clusters while the
colours still come from palette.json.
"""
from __future__ import annotations

import os
import sys

import numpy as np
from PIL import Image

from entity_sheet import main

HERE = os.path.dirname(os.path.abspath(__file__))
SHEET = os.path.join(HERE, "boss_drafts", "material_swatches_raw.png")
OUT = os.path.join(HERE, "swatches")
SIZE, TRIM = 128, 0.04
GRID = [["gilt_brass", "verdigris_brass", "blackened_iron", "riveted_iron"],
        ["storm_glass", "thundercloud", "canvas", "cobalt_enamel"],
        ["verdigris", "slag_crust", "cast_iron", "ember"],
        ["bell_bronze", "hammered_copper", "star_light", "furnace_brick"]]


def outputs() -> dict[str, np.ndarray]:
    sheet = Image.open(SHEET).convert("RGBA")
    cw, ch = sheet.width / 4, sheet.height / 4
    out = {}
    for r, row in enumerate(GRID):
        for c, name in enumerate(row):
            box = (int(c * cw + cw * TRIM), int(r * ch + ch * TRIM), int((c + 1) * cw - cw * TRIM),
                   int((r + 1) * ch - ch * TRIM))
            out[os.path.join(OUT, name + ".png")] = np.asarray(sheet.crop(box).resize((SIZE, SIZE), Image.LANCZOS))
    return out


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    sys.exit(main(__doc__, outputs))
