#!/usr/bin/env python3
"""The Artificer's Bestiary held open in hand (#2943): its page and cover texture, drawn by hand as letters.

    python3 tools/textures/bestiary_held.py [--check]

Writes textures/item/artificers_bestiary_open.png for models/item/artificers_bestiary_open.json, the 3D open book the
hands and frames show (models/item/artificers_bestiary.json keeps the 16 px sprite for the inventory and the ground).
Rows 0-7 are the spread: the left page a beast sketched in ink, the right page lines of notes; rows 8-11 the page
edges; rows 12-15 the leather cover with its brass corner. Letters are works_stamps.KEY's ramps and shades.
"""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from works_faces import shade  # noqa: E402

ROWS = [
    "PPPPPPPnnPPPPPPP",
    "P..PPPPpnPk.kk.P",
    "...PPPPpnPPPPPPP",
    "P.....PpnPk.k.kP",
    "PP.....pnPPPPPPP",
    "PP.P.P.pnPk.kk.P",
    "PPPPPPPpnPPPPPPP",
    "pppppppnnppppppp",
    "PpPpPpPpPpPpPpPp",
    "pnpnpnpnpnpnpnpn",
    "PpPpPpPpPpPpPpPp",
    "nnnnnnnnnnnnnnnn",
    "QQQQQQQQQQQQQQBY",
    "QqqqqqqqqqqqqqqB",
    "QqqqqqqqqqqqqqqQ",
    "hhhhhhhhhhhhhhhh",
]
OUT = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core/textures/item/artificers_bestiary_open.png"


def draw() -> Image.Image:
    return Image.fromarray(np.array([[shade(c) for c in row] for row in ROWS], np.uint8), "RGB").convert("RGBA")


def main() -> None:
    img = draw()
    if "--check" in sys.argv:
        same = OUT.exists() and np.array_equal(np.asarray(Image.open(OUT).convert("RGBA")), np.asarray(img))
        sys.exit(0 if same else 1)
    img.save(OUT)
    print(f"wrote {OUT.name}")


if __name__ == "__main__":
    main()
