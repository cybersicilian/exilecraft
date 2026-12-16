"""The working blocks' faces (#1838): materials and details, fitted from block_drafts/works_*.png by block_fit.

`TILES[name] = (sheet, cell in reading order, ramps, (width, height), part of the cell)`; a tile smaller than 16 px sits
at its texture's top left. Written by working_blocks.py to textures/block/works/<name>.png.
"""
from __future__ import annotations

import json
import os
from pathlib import Path

import numpy as np
from PIL import Image

from block_fit import WHOLE, Rect, face, sheet
from sprite_fit import cells, keyed, ramp
from works_foundry import faces as foundry_faces
from works_hand import faces as hand_faces
from works_pit import faces as pit_faces
from works_pottery import faces as pottery_faces
from works_room import faces as room_faces
from works_stamps import KEY, STAMPS

HERE = os.path.dirname(os.path.abspath(__file__))
PALETTE: dict[str, list[str]] = json.load(open(os.path.join(HERE, "palette.json")))["ramps"]
OLIVE = ["323a20", "3d4726", "49542d", "566335", "66743f"]
PAINT = ["3a1210", "571a16", "76241d", "963026", "b04536", "c9664f"]

Tile = tuple[str, int, list[str], tuple[int, int], Rect]
FULL = (16, 16)
M, D = "works_materials", "works_details"
TILES: dict[str, Tile] = {
    "timber": (M, 0, ["wood_dark", "iron_mid"], FULL, WHOLE),
    "post": (M, 1, ["wood_dark"], FULL, WHOLE),
    "end": (M, 2, ["wood_dark"], FULL, WHOLE),
    "board": (M, 3, ["wood_pale"], FULL, WHOLE),
    "plate": (M, 4, ["cast_iron_dark", "iron_mid"], FULL, WHOLE),
    "bar": (M, 5, ["bar"], FULL, WHOLE),
    "brass": (M, 6, ["brass_mid"], FULL, WHOLE),
    "copper": (M, 7, ["copper_mid"], FULL, WHOLE),
    "stone": (M, 8, ["stone"], FULL, WHOLE),
    "ceramic": (M, 9, ["linen_pale"], FULL, WHOLE),
    "olive": (M, 10, ["olive", "wood_dark"], FULL, WHOLE),
    "red": (M, 11, ["paint_mid"], FULL, (0.08, 0.08, 0.92, 0.92)),
    "linen": (M, 12, ["linen_pale"], FULL, WHOLE),
    "crimson": (M, 13, ["paint"], FULL, WHOLE),
    "parchment": (M, 14, ["parchment_pale"], FULL, WHOLE),
    "wicker": (M, 15, ["rope"], FULL, WHOLE),
    "book": (D, 1, ["paint", "parchment_pale", "brass"], (12, 10), (0.0, 0.0, 1.0, 0.98)),
    "charter": (D, 2, ["parchment_pale", "paint"], (14, 14), (0.02, 0.02, 0.98, 0.98)),
}
OWN = {"olive": OLIVE, "paint": PAINT, "paint_mid": PAINT[1:5], "wood_dark": PALETTE["wood"][:5],
       "wood_pale": PALETTE["wood"][3:], "parchment_pale": PALETTE["parchment"][2:], "linen_pale": PALETTE["linen"][2:],
       "cast_iron_dark": PALETTE["cast_iron"][1:5], "iron_mid": PALETTE["iron"][2:5], "bar": PALETTE["cast_iron"][:4],
       "brass_mid": PALETTE["brass"][1:], "copper_mid": PALETTE["copper"][1:6]}


def ramps(names: list[str]) -> list[np.ndarray]:
    return [ramp(OWN.get(n) or PALETTE[n]) for n in names]


def faces() -> dict[str, Image.Image]:
    drafts = {s: list(cells(keyed_path(s), 4, 4)) for s in (M, D)}
    out = {name: sheet(face(drafts[s][cell], ramps(names), size, rect))
           for name, (s, cell, names, size, rect) in TILES.items()}
    for name, rows in STAMPS.items():
        out[name] = sheet(np.array([[shade(c) for c in row] for row in rows], np.uint8))
    cold = {"6": "D", "1": "j", "3": "c"}  # the same coil in cold copper, for the item
    rows = ["".join(cold[c] for c in row) for row in STAMPS["coil"]]
    out["coil_cold"] = sheet(np.array([[shade(c) for c in row] for row in rows], np.uint8))
    out.update(foundry_faces())
    out.update(pottery_faces())
    out.update(hand_faces())
    out.update(room_faces())
    out.update(pit_faces())
    return out


def shade(letter: str) -> list[int]:
    name, i = KEY[letter]
    return [int(PALETTE[name][i][k:k + 2], 16) for k in (0, 2, 4)]


def keyed_path(name: str) -> np.ndarray:
    return keyed(Path(HERE) / "block_drafts" / f"{name}.png")
