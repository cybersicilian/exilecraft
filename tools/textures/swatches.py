#!/usr/bin/env python3
"""Cut the ChatGPT-painted material sheet into the swatches ``skin.py`` takes its painted detail from.

    python3 tools/textures/swatches.py [--check]

Each sheet (``boss_drafts/material_swatches_raw.png`` and ``material_swatches_2_raw.png``, prompts beside them) is a
4 x 4 grid of painted materials. Each cell, trimmed of its edge, is scaled to 128 x 128 and written to
``swatches/<name>.png``. The second sheet holds cloth, rag, leather, earth, skin and horn (Kaplan's, #2067) and more for
later bosses. ``skin.py`` mirrors a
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
OUT = os.path.join(HERE, "swatches")
SIZE, TRIM = 128, 0.04
SHEETS = {
    "material_swatches_raw.png": [["gilt_brass", "verdigris_brass", "blackened_iron", "riveted_iron"],
                                  ["storm_glass", "thundercloud", "canvas", "cobalt_enamel"],
                                  ["verdigris", "slag_crust", "cast_iron", "ember"],
                                  ["bell_bronze", "hammered_copper", "star_light", "furnace_brick"]],
    "material_swatches_2_raw.png": [["soot_wool", "frayed_rag", "worn_leather", "packed_earth"],
                                    ["charred_skin", "claw_horn", "fired_clay", "felted_wool"],
                                    ["turf", "oak_grain", "lump_charcoal", "rope"],
                                    ["coarse_fur", "scales", "feathers", "hewn_stone"]]}


def outputs() -> dict[str, np.ndarray]:
    out = {}
    for file, grid in SHEETS.items():
        sheet = Image.open(os.path.join(HERE, "boss_drafts", file)).convert("RGBA")
        cw, ch = sheet.width / 4, sheet.height / 4
        for r, row in enumerate(grid):
            for c, name in enumerate(row):
                box = (int(c * cw + cw * TRIM), int(r * ch + ch * TRIM), int((c + 1) * cw - cw * TRIM),
                       int((r + 1) * ch - ch * TRIM))
                out[os.path.join(OUT, name + ".png")] = np.asarray(sheet.crop(box).resize((SIZE, SIZE), Image.LANCZOS))
    return out


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    sys.exit(main(__doc__, outputs))
