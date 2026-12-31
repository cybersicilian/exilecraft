#!/usr/bin/env python3
"""The metal family's missing item forms (#1826): dust, rod, wire and gear for the pack's metals, from one table.

Logical completion (design rules 5 and 6) gives every metal the same forms. Where no mod in the pack has a form, Exile
Core registers it (`crafting/MetalFamily.java`, the same table) and this writes everything else it needs: the 16 px
icon, the item model, the name, its `#c:` tag, its recipe, its ledger row and its member of the family manifest.

  dust   milled from the ingot (Create millstone)
  rod    rolled from the ingot, two a roll (Create Crafts & Additions rolling mill, as its own rods are)
  wire   rolled from the sheet, two a roll (the same mill)
  spring two matching wires wound on a peg, or paired on driven crafters
  foil   a metal sheet beaten with a soft mallet or pressed in a batch
  gear   four sheets about a rod, at the workbench

The decor set no mod has is written here too, as blocks from a second table (DECOR): textures drawn by rule in the
metal's ramp, block and item models, blockstate, loot table, tags, recipe, name, ledger row and manifest member.

  cut, bricks, tiles, pillar, grate   cut from the metal's block at the mason table, four a block
  bars                                six ingots, sixteen bars
  chain                               nugget, ingot, nugget
  door                                six ingots, three doors
  trapdoor                            six sheets, two trapdoors
  lantern                             six nuggets and two glass panes about a torch
  raw_block                           nine of the metal's raw form pressed in a basin, and back by hand (tin's is
                                      cassiterite dust: the one raw block no mod in the pack has)

The full ore set is kept (Ian, 2026-12-13, #3485): nothing in it is cut. Silver's ore, deepslate ore, raw silver and
raw block are Immersive Engineering's, placed by the ore pack (datapacks/tools/gen_ores.py); tin's deepslate ore is
Exile Wilderness's deepslate tin stone. FILLS names them for the manifest.

The block textures are stand-ins by rule (one pattern for every metal, told apart by ramp); the art pass is owed.

Usage:
  python3 tools/textures/metal_family.py [--check] [--sheet OUT.png]
"""
from __future__ import annotations

import argparse
import csv
import io
import json
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(HERE))

from item_drafts import drawn  # noqa: E402
import oritech_items as oi  # noqa: E402
from pixel_style import Canvas  # noqa: E402

NS = "exile_core"
RES = ROOT / "mods/exile-core/src/main/resources"
JAVA = ROOT / "mods/exile-core/src/main/java/com/cybersicilian/exile_core/crafting/MetalFamily.java"
TAGS = RES / "data/c/tags/item"  # beside Exile Core's other #c: tags for its own items; check.py reads them here
RECIPES = ROOT / "datapacks/exile-progression/data/exile_core/recipe/metal_family"
LEDGER = ROOT / "docs/progression/ledger/materials.csv"
LEDGER_JSON = RES / "data/exile_core/exile/progression/materials.json"
MANIFEST = RES / "data/exile_core/exile/families/pack.json"
ISSUE = "#1826"

# name, title, ramp (palette.json), act of its ingot, forms no mod in the pack has
METALS = [
    ("copper", "Copper", "copper", 0, ["gear", "spring", "foil"]),
    ("tin", "Tin", "tin", 1, ["dust", "rod", "wire", "gear", "foil"]),
    ("zinc", "Zinc", "zinc", 1, ["dust", "rod", "wire", "gear", "foil"]),
    ("lead", "Lead", "lead", 2, ["rod", "wire", "gear", "foil"]),
    ("silver", "Silver", "silver", 2, ["rod", "wire", "gear", "foil"]),
    ("gold", "Gold", "gold", 2, ["gear", "foil"]),
    ("iron", "Iron", "iron", 1, ["gear", "spring", "foil"]),
    ("bronze", "Bronze", "bronze", 3, ["dust", "rod", "wire", "gear", "spring", "foil"]),
    ("brass", "Brass", "brass", 1, ["dust", "wire", "spring", "foil"]),
    ("steel", "Steel", "steel", 4, ["dust", "rod", "gear", "spring", "foil"]),
    ("cast_iron", "Cast Iron", "cast_iron", 1, ["dust", "rod", "wire", "gear"]),
    ("nickel", "Nickel", "nickel", 7, ["wire", "spring", "foil"]),
    ("platinum", "Platinum", "platinum", 8, ["wire", "foil"]),
    ("electrum", "Electrum", "electrum", 2, ["spring", "foil"]),
    ("aluminum", "Aluminum", "aluminum", 9, ["spring", "foil"]),
]
FORMS = {  # form: (title, #c: tag folder, family member)
    "dust": ("Dust", "dusts", "dust"),
    "rod": ("Rod", "rods", "rod"),
    "wire": ("Wire", "wires", "wire"),
    "spring": ("Spring", "springs", "spring"),
    "foil": ("Foil", "foils", "foil"),
    "gear": ("Gear", "gears", "gear"),
}
# The decor set no mod in the pack has, per metal (the same table as MetalFamily.java's decor rows).
DECOR = [
    ("copper", ["bricks", "pillar", "lantern"]),
    ("tin", ["cut", "bricks", "tiles", "pillar", "grate", "bars", "chain", "door", "trapdoor", "lantern", "raw_block"]),
    ("zinc", ["cut", "tiles", "pillar", "grate", "chain", "lantern"]),
    ("lead", ["cut", "bricks", "tiles", "pillar", "grate", "chain", "door", "trapdoor", "lantern"]),
    ("silver", ["cut", "bricks", "tiles", "pillar", "grate", "bars", "chain", "door", "trapdoor", "lantern"]),
    ("gold", ["cut", "bricks", "tiles", "pillar", "chain", "lantern"]),
    ("iron", ["bricks", "tiles", "grate"]),
    ("bronze", ["bricks", "tiles", "grate", "bars", "chain", "door", "trapdoor", "lantern"]),
    ("brass", ["cut", "pillar", "grate", "chain", "lantern"]),
    ("steel", ["cut", "bricks", "tiles", "pillar", "grate", "chain", "lantern"]),
    ("cast_iron", ["cut", "bricks", "tiles", "pillar", "grate", "chain", "door", "trapdoor", "lantern"]),
]
KINDS = {  # kind: name pattern
    "cut": "Cut {}", "bricks": "{} Bricks", "tiles": "{} Tiles", "pillar": "{} Pillar", "grate": "{} Grate",
    "bars": "{} Bars", "chain": "{} Chain", "door": "{} Door", "trapdoor": "{} Trapdoor", "lantern": "{} Lantern",
    "raw_block": "Block of Raw {}",
}
NAMES = {("tin", "raw_block"): "Block of Cassiterite"}  # a name that is not the pattern's
# A raw block's raw form: (item pressed nine to the block, ramp it is drawn in, what the ledger calls nine of it)
RAW = {"tin": ("chemlib:tin_oxide_dust", "cassiterite", "cassiterite dust")}
CUT_KINDS = ("cut", "bricks", "tiles", "pillar", "grate")  # cut from the block at the mason table
BLOCKS_ROOT = "data/minecraft/tags/block"
# Members of the manifest that are cut, with the reason (docs/progression/DESIGN-CALLS.md). None now: Ian kept the full
# ore set (2026-12-13, #3485), overruling the six cuts of silver's and tin's ores and raws made here earlier that day.
CUTS: dict[tuple[str, str], str] = {}
# Members other mods' items fill. UNCUT are the six that were cut: a manifest that still says so is put right.
FILLS = {
    ("tin", "raw"): {"item": "chemlib:tin_oxide_dust"},  # what cassiterite ore drops
    ("tin", "deepslate_ore"): {"item": "exile_wilderness:deepslate_cassiterite_ore"},
    ("silver", "ore"): {"item": "immersiveengineering:ore_silver", "tags": ["c:ores/silver"]},
    ("silver", "deepslate_ore"): {"item": "immersiveengineering:deepslate_ore_silver"},
    ("silver", "raw"): {"item": "immersiveengineering:raw_silver", "tags": ["c:raw_materials/silver"]},
    ("silver", "raw_block"): {"item": "immersiveengineering:raw_block_silver", "tags": ["c:storage_blocks/raw_silver"]},
}
UNCUT = {("silver", "ore"), ("silver", "deepslate_ore"), ("silver", "raw"), ("silver", "raw_block"),
         ("tin", "deepslate_ore"), ("tin", "raw_block")}

ROLLING_ACT = 1  # the rolling mill and its rods are Act 1 (create-power.csv)
LEVEL = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 7: 46, 8: 55, 9: 65}  # the skill level the metal's own ingot asks at its act


def item(metal: str, form: str) -> str:
    return f"{NS}:{metal}_{form}"


# ---------------------------------------------------------------- icons

def rim(mask: np.ndarray) -> np.ndarray:
    """The cells of a shape that touch a clear cell (or the edge): its one-pixel outline."""
    p = np.pad(mask, 1)
    inner = p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:]
    return mask & ~inner


def canvas(mat: str, mask: np.ndarray, shade: np.ndarray, edge: int = 1) -> Canvas:
    c = Canvas(mat, 0)
    c.alpha[:] = 0
    c.alpha[mask] = 255
    c.idx[mask] = shade[mask]
    c.idx[rim(mask)] = edge  # the dark shade of the metal it bounds, never black
    return c


# Tooth count, socket radius, stock width, winding pitch, lantern roof and link length.
PROFILES = {
    "nickel": (8, 1.8, 2, 2, 1, 3), "platinum": (10, 2.0, 2, 3, 2, 3),
    "copper": (8, 1.8, 3, 1, 1, 3), "tin": (10, 2.0, 2, 1, 2, 3),
    "zinc": (6, 2.5, 3, 2, 3, 4), "lead": (6, 1.6, 4, 3, 0, 5),
    "silver": (12, 2.4, 2, 4, 4, 2), "gold": (8, 2.4, 3, 1, 4, 4),
    "iron": (8, 1.3, 3, 2, 2, 3), "bronze": (9, 2.2, 3, 5, 3, 3),
    "brass": (8, 1.6, 3, 6, 2, 5), "steel": (10, 1.5, 3, 0, 1, 4),
    "cast_iron": (7, 1.4, 4, 0, 0, 3),
}


def rod(mat: str) -> Canvas:
    _, _, width, pitch, _, _ = PROFILES[mat]
    y, x = grid()
    u, v = x - y, x + y - 15
    collar = (np.abs(u) == 9 - pitch) | (np.abs(u) == 10 - pitch)
    mask = (np.abs(v) <= width + collar) & (np.abs(u) <= 15 - width)
    shades = np.select([collar, u >= 12-width, v < 0, v == 0], [2, 4, 5, 4], default=2)
    return canvas(mat, mask, shades, 0)


def wire(mat: str) -> Canvas:
    pitch = PROFILES[mat][3]
    y, x = grid()
    dy = y - 7
    r = np.hypot(x - 7.5 + (pitch % 3 - 1)*dy/4, dy * (1.3 - pitch*.05))
    ring = (r >= 2.0 + .4*(pitch % 3)) & (r <= 7.1)
    tail = (y >= 12) & (y <= 14) & (x >= 8) & (x <= 15 - (pitch % 2))
    band = np.floor(r - .2 * dy).astype(int) % 3 == 1
    shade = np.where(band, 2, np.where(x + y < 14, 5, 4))
    c = canvas(mat, ring | tail, shade, 0)
    c.idx[13, 10:15 - (pitch % 2)] = 4
    return c


def spring(mat: str) -> Canvas:
    y, x = grid()
    # Four turns. Dark return strokes sit behind the lit front edges.
    front = (y + x // 4 - 3) % 4
    mask = (x >= 2) & (x <= 13) & (y + x // 4 >= 3) & (y + x // 4 <= 17)
    ends = (x <= 3) | (x >= 12)
    shades = np.select([front == 0, front == 1, front == 2], [1, 5, 3], default=1)
    return canvas(mat, mask & ((front != 3) | ends), shades)


def foil(mat: str) -> Canvas:
    y, x = grid()
    # A loose sheet curling off the roll, with a dark hollow at the end.
    roll = (x >= 4) & (y >= 1) & (y <= 6) & ((x - 13)**2 + (y - 3.5)**2 <= 7)
    sheet = (x >= 1) & (x <= 13) & (y >= 1) & (y <= 14) & (x + y >= 6) & (x + y <= 24)
    shines = (x + y == 12) | (x + y == 13) | (x + y == 19)
    shades = np.select([roll, y == 2, y == 5, y < 5, shines, x + y > 20], [1, 5, 2, 4, 5, 3], default=4)
    return canvas(mat, sheet | roll, shades)


def gear(mat: str) -> Canvas:
    teeth, bore, *_ = PROFILES[mat]
    y, x = grid()
    dx, dy = x - 7.5, y - 7.5
    r, angle = np.hypot(dx, dy), np.arctan2(dy, dx)
    tooth = np.cos(teeth * angle) > -.23
    mask = ((r <= 5.9) | (tooth & (r <= 7.95))) & (r > bore)
    lit = dx + dy < 0
    shade = np.where(r <= bore+1.7, np.where(lit, 2, 5), np.where(lit, 4, 3))
    c = canvas(mat, mask, shade, 1)
    c.idx[mask & tooth & (r > 6) & lit] = 4
    c.idx[mask & tooth & (r > 5) & (r < 6.4) & lit] = 5
    c.idx[mask & (r < bore+1)] = 0
    return c


def draw(metal: str, form: str, ramp: str, seed: int) -> Canvas:
    if form == "dust":
        return oi.draw("dust", ramp, seed)
    return {"rod": rod, "wire": wire, "gear": gear, "spring": spring, "foil": foil}[form](ramp)


# ---------------------------------------------------------------- data

# ---------------------------------------------------------------- decor blocks

def block_id(metal: str, kind: str) -> str:
    if kind == "raw_block":
        return f"raw_{metal}_block"
    return f"cut_{metal}" if kind == "cut" else f"{metal}_{kind}"


def grid():
    return np.mgrid[0:16, 0:16]


def speck(seed: int, base: np.ndarray, amount: float = 0.14) -> np.ndarray:
    """A plate's wear: a few cells a shade down or up."""
    r = np.random.default_rng(seed).random((16, 16))
    return np.where(r < amount / 2, base - 1, np.where(r > 1 - amount / 2, base + 1, base))


def plate(mat: str, idx: np.ndarray, alpha: np.ndarray | None = None) -> Canvas:
    c = Canvas(mat, 0)
    c.idx[:] = np.clip(idx, 1, 5)
    if alpha is not None:
        c.alpha[:] = np.where(alpha, 255, 0)
    return c


def t_cut(mat: str, seed: int) -> Canvas:
    y, x = grid()
    qx, qy = x % 8, y % 8
    idx = speck(seed, np.full((16, 16), 3))
    idx = np.where((qx == 0) | (qy == 0), 4, idx)
    idx = np.where((qx == 7) | (qy == 7), 2, idx)
    return plate(mat, idx)


def t_raw(mat: str, seed: int) -> Canvas:
    """A raw block: lumps of the mineral packed together, each lit from the top-left and dark at its lower rim."""
    r = np.random.default_rng(seed)
    pts = r.random((11, 2)) * 16
    y, x = grid()
    d = np.stack([np.minimum(abs(x - px), 16 - abs(x - px)) ** 2 + np.minimum(abs(y - py), 16 - abs(y - py)) ** 2
                  for px, py in pts])
    near = np.argmin(d, axis=0)
    idx = speck(seed + 1, 2 + (near % 2))
    idx = np.where(np.roll(near, 1, axis=0) != near, idx + 1, idx)     # top edge of a lump catches the light
    idx = np.where(np.roll(near, 1, axis=1) != near, idx + 1, idx)     # so does its left edge
    idx = np.where(np.roll(near, -1, axis=0) != near, 1, idx)          # its lower rim is in shadow
    idx = np.where(np.roll(near, -1, axis=1) != near, 1, idx)
    return plate(mat, idx)


def t_bricks(mat: str, seed: int) -> Canvas:
    y, x = grid()
    row = y // 4
    bx = (x + np.where(row % 2 == 1, 4, 0)) % 8
    idx = speck(seed, np.full((16, 16), 3))
    idx = np.where(y % 4 == 0, 4, idx)
    idx = np.where((y % 4 == 3) | (bx == 7), 1, idx)
    return plate(mat, idx)


def t_tiles(mat: str, seed: int) -> Canvas:
    y, x = grid()
    idx = np.where(((x // 4) + (y // 4)) % 2 == 0, 3, 4)
    idx = np.where((x % 4 == 0) | (y % 4 == 0), idx + 1, idx)
    idx = np.where((x % 4 == 3) | (y % 4 == 3), 1, idx)
    return plate(mat, idx)


def t_pillar_side(mat: str, seed: int) -> Canvas:
    y, x = grid()
    idx = np.array([2, 5, 4, 2])[x % 4]
    idx = np.where((y == 0) | (y == 15), 2, idx)
    idx = np.where((y == 1) | (y == 14), 4, idx)
    return plate(mat, idx)


def t_pillar_top(mat: str, seed: int) -> Canvas:
    y, x = grid()
    d = np.maximum(np.abs(x - 7.5), np.abs(y - 7.5))
    idx = np.where(d > 7, 2, np.where(d > 6, 4, np.where(d > 3, 3, np.where(d > 2, 2, 4))))
    return plate(mat, speck(seed, idx, 0.06))


def t_grate(mat: str, seed: int) -> Canvas:
    y, x = grid()
    v, h = x % 4 == 0, y % 4 == 0
    edge = (x == 0) | (x == 15) | (y == 0) | (y == 15)
    idx = np.where(v & h, 5, np.where(h, 4, 3))
    idx = np.where(edge, 2, idx)
    return plate(mat, idx, v | h | edge)


def t_bars(mat: str, seed: int) -> Canvas:
    y, x = grid()
    bar = (x % 4 == 3) | (x % 4 == 0)
    rail = (y == 0) | (y == 15)
    idx = np.where(x % 4 == 3, 4, 2)
    idx = np.where(rail, 3, idx)
    return plate(mat, idx, bar | rail)


def t_chain(mat: str, seed: int) -> Canvas:
    """Vanilla's chain layout: columns 0 to 2 are one plane of links, columns 3 to 5 the plane across it."""
    idx = np.full((16, 16), 3)
    alpha = np.zeros((16, 16), dtype=bool)
    for plane, shift in ((0, 0), (3, 4)):
        for yy in range(16):
            r = (yy + shift) % 8
            cells = {0: [(1, 4)], 1: [(0, 4), (2, 2)], 2: [(0, 4), (2, 2)], 3: [(0, 4), (2, 2)], 4: [(1, 2)]}.get(r, [(1, 3)])
            for cx, shade in cells:
                alpha[yy, plane + cx] = True
                idx[yy, plane + cx] = shade
    return plate(mat, idx, alpha)


def t_door(mat: str, seed: int, top: bool) -> Canvas:
    y, x = grid()
    idx = speck(seed, np.full((16, 16), 3), 0.08)
    frame = (x == 0) | (x == 15) | ((y == 0) if top else (y == 15))
    idx = np.where((x == 1) | (x == 14), 4, idx)
    idx = np.where(frame, 2, idx)
    alpha = np.ones((16, 16), dtype=bool)
    if top:
        slot = ((x >= 4) & (x <= 6) | (x >= 9) & (x <= 11)) & (y >= 3) & (y <= 9)
        rim_ = ((x >= 3) & (x <= 12)) & (y >= 2) & (y <= 10) & ~slot
        idx = np.where(rim_, 1, idx)
        alpha &= ~slot
        idx = np.where((y >= 13) & (x >= 11) & (x <= 12), 5, idx)  # the handle, at the door's middle
    else:
        panel = (x >= 3) & (x <= 12) & (y >= 3) & (y <= 12)
        idx = np.where(panel & ((x == 3) | (y == 3)), 2, idx)
        idx = np.where(panel & ((x == 12) | (y == 12)), 4, idx)
        idx = np.where((y <= 0) & (x >= 11) & (x <= 12), 5, idx)
    return plate(mat, idx, alpha)


def t_trapdoor(mat: str, seed: int) -> Canvas:
    y, x = grid()
    idx = speck(seed, np.full((16, 16), 3), 0.08)
    idx = np.where((x == 1) | (x == 14) | (y == 1) | (y == 14), 4, idx)
    idx = np.where((x == 0) | (x == 15) | (y == 0) | (y == 15), 2, idx)
    idx = np.where((x == 7) | (y == 7), 4, idx)
    idx = np.where((x == 8) | (y == 8), 2, idx)
    hole = ((x >= 3) & (x <= 5) | (x >= 10) & (x <= 12)) & ((y >= 3) & (y <= 5) | (y >= 10) & (y <= 12))
    return plate(mat, idx, ~hole)


def t_lantern(mat: str, seed: int) -> Canvas:
    """Vanilla's lantern layout: the body's sides at (0,2)-(6,9), its top and bottom at (0,9)-(6,15), the cap's sides
    at (1,0)-(5,2) and top at (1,10)-(5,14), and the chain's bits at (11,1)-(14,12)."""
    y, x = grid()
    c = Canvas(mat, 3)
    c.alpha[:] = 0
    side = (x <= 5) & (y >= 2) & (y <= 8)
    c.alpha[side] = 255
    c.idx[side & ((x == 0) | (x == 5))] = 2
    c.idx[side & (y == 2)] = 4
    c.idx[side & (y == 8)] = 1
    glass = (x >= 1) & (x <= 4) & (y >= 3) & (y <= 7)
    c.mat[glass] = "gold"
    c.idx[glass] = np.where((x >= 2) & (x <= 3) & (y >= 4) & (y <= 6), 6, 5)[glass]
    ends = (x <= 5) & (y >= 9) & (y <= 14)
    c.alpha[ends] = 255
    c.idx[ends] = 3
    c.idx[ends & ((x == 0) | (x == 5) | (y == 9) | (y == 14))] = 2
    c.idx[(x >= 1) & (x <= 4) & (y >= 10) & (y <= 13)] = 4
    cap = (x >= 1) & (x <= 4) & (y <= 1)
    c.alpha[cap] = 255
    c.idx[cap] = np.where(y == 0, 4, 2)[cap]
    link = (x >= 11) & (x <= 13) & (y >= 1) & (y <= 12) & ((x == 12) | (y % 4 == 1) | (y % 4 == 2))
    c.alpha[link] = 255
    c.idx[link] = np.where(x == 12, 3, np.where(x == 11, 4, 2))[link]
    return c


def i_lantern(mat: str, seed: int) -> Canvas:
    *_, roof, width = PROFILES[mat]
    y, x = grid()
    d = abs(x - 7.5)
    ring = (d < 2) & (y <= 3) & ~((d < 1) & (y == 1))
    cap = (y >= 3) & (y <= 5) & (d < 6 - (5-y)*(roof+1)/3)
    frame = (y >= 6) & (y <= 13) & (d < 4 + width//3)
    foot = (y > 13) & (d < 6 - (roof % 3) - (y == 15))
    shape = ring | cap | frame | foot
    c = canvas(mat, shape, np.where((x < 7) | (y == 5) | (y == 13), 5, 2), 0)
    glass = frame & (y <= 12) & (y > 6) & (d < 3 + width//3)
    if roof in (0, 2):
        glass &= (y != 10) | (d < 2)
    if roof == 3:
        glass &= (d + abs(10-y) < 6)
    c.mat[glass] = "gold"
    c.idx[glass] = np.select([d + abs(10-y) < 2.6, y < 9, d > 2], [6, 3, 4], 5)[glass]
    c.idx[cap & (y == 4) & (x <= 8)] = 5
    c.idx[ring & (x == 6)] = 4
    c.idx[glass & (x <= 7) & (y <= 9)] = 6
    c.idx[glass & (x > 8) & (y >= 10)] = 3
    return c


def i_chain(mat: str, seed: int) -> Canvas:
    *_, roof, length = PROFILES[mat]
    y, x = grid()
    u, v = x - y, x + y - 15
    c = Canvas(mat, 0)
    c.alpha[:] = 0
    for center in (-9, 9, 0):
        along = np.abs(u - center)
        width = (2 if center == 0 else 3) + length // 2
        r = np.hypot(np.maximum(0, along - (7-width)), v)
        link = (r <= width + .45) & (r > width - 3)
        c.alpha[link] = 255
        c.idx[link] = np.select([r > width-.5, v < 0, along > 5], [0, 5, 4], 2)[link]
    if roof % 2:
        c.alpha[:] = c.alpha[:, ::-1].copy()
        c.idx[:] = c.idx[:, ::-1].copy()
    return c


def i_door(mat: str, seed: int) -> Canvas:
    y, x = grid()
    c = Canvas(mat, 3)
    c.alpha[:] = 0
    door = (x >= 3) & (x <= 12) & (y >= 0) & (y <= 15)
    c.alpha[door] = 255
    c.idx[door & ((x == 3) | (x == 12) | (y == 0) | (y == 15))] = 1
    c.idx[door & ((x == 4) | (y == 1)) & (x < 12) & (x > 3) & (y > 0) & (y < 15)] = 4
    slot = ((x >= 5) & (x <= 6) | (x >= 9) & (x <= 10)) & (y >= 3) & (y <= 6)
    c.alpha[slot] = 0
    panel = (x >= 5) & (x <= 10) & (y >= 10) & (y <= 13)
    c.idx[panel & ((x == 5) | (y == 10))] = 2
    c.idx[panel & ((x == 10) | (y == 13))] = 4
    c.idx[(x == 10) & (y >= 7) & (y <= 8)] = 5
    return c


def tex_id(name: str) -> str:
    return f"{NS}:block/{name}"


def model(parent: str, textures: dict, render: str | None = None) -> dict:
    m = {"parent": parent, "textures": textures}
    if render:
        m["render_type"] = render
    return m


def door_state(path: str) -> dict:
    variants = {}
    base = {"east": 0, "south": 90, "west": 180, "north": 270}
    for facing, y0 in base.items():
        for half in ("lower", "upper"):
            part = "bottom" if half == "lower" else "top"
            for hinge in ("left", "right"):
                for is_open in (False, True):
                    name = f"{NS}:block/{path}_{part}_{hinge}" + ("_open" if is_open else "")
                    rot = (y0 + (0 if not is_open else 90 if hinge == "left" else 270)) % 360
                    v = {"model": name}
                    if rot:
                        v["y"] = rot
                    variants[f"facing={facing},half={half},hinge={hinge},open={str(is_open).lower()}"] = v
    return {"variants": variants}


def trapdoor_state(path: str) -> dict:
    variants = {}
    for facing, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for half in ("bottom", "top"):
            variants[f"facing={facing},half={half},open=false"] = {"model": f"{NS}:block/{path}_{half}"}
            v = {"model": f"{NS}:block/{path}_open"}
            if rot:
                v["y"] = rot
            variants[f"facing={facing},half={half},open=true"] = v
    return {"variants": variants}


def bars_state(path: str) -> dict:
    m = lambda part: f"{NS}:block/{path}_{part}"  # noqa: E731
    f = "false"
    return {"multipart": [
        {"apply": {"model": m("post_ends")}},
        {"when": {"north": f, "east": f, "south": f, "west": f}, "apply": {"model": m("post")}},
        {"when": {"north": "true", "east": f, "south": f, "west": f}, "apply": {"model": m("cap")}},
        {"when": {"north": f, "east": "true", "south": f, "west": f}, "apply": {"model": m("cap"), "y": 90}},
        {"when": {"north": f, "east": f, "south": "true", "west": f}, "apply": {"model": m("cap_alt")}},
        {"when": {"north": f, "east": f, "south": f, "west": "true"}, "apply": {"model": m("cap_alt"), "y": 90}},
        {"when": {"north": "true"}, "apply": {"model": m("side")}},
        {"when": {"east": "true"}, "apply": {"model": m("side"), "y": 90}},
        {"when": {"south": "true"}, "apply": {"model": m("side_alt")}},
        {"when": {"west": "true"}, "apply": {"model": m("side_alt"), "y": 90}},
    ]}


def axis_state(upright: str, lying: str) -> dict:
    return {"variants": {"axis=y": {"model": upright}, "axis=z": {"model": lying, "x": 90},
                         "axis=x": {"model": lying, "x": 90, "y": 90}}}


def decor_recipe(metal: str, kind: str, path: str) -> dict:
    ingot, nugget, plate_ = {"tag": f"c:ingots/{metal}"}, {"tag": f"c:nuggets/{metal}"}, {"tag": f"c:plates/{metal}"}
    result = lambda n: {"id": f"{NS}:{path}", "count": n}  # noqa: E731
    if kind == "raw_block":  # pressed in a basin, as the pack's other storage blocks are (docs/progression/pressing.md)
        raw = RAW[metal][0]
        return {"type": "create:compacting", "ingredients": [{"item": raw}] * 9, "results": [{"id": f"{NS}:{path}"}],
                "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": m}
                                        for m in dict.fromkeys(["create", raw.split(":")[0]])]}
    if kind in CUT_KINDS:
        return {"type": "minecraft:stonecutting", "ingredient": {"tag": f"c:storage_blocks/{metal}"}, "result": result(4)}
    shaped = {"type": "minecraft:crafting_shaped", "category": "building"}
    if kind == "bars":
        return {**shaped, "pattern": ["###", "###"], "key": {"#": ingot}, "result": result(16)}
    if kind == "chain":
        return {**shaped, "pattern": ["n", "#", "n"], "key": {"#": ingot, "n": nugget}, "result": result(1)}
    if kind == "door":
        return {**shaped, "pattern": ["##", "##", "##"], "key": {"#": ingot}, "result": result(3)}
    if kind == "trapdoor":
        return {**shaped, "pattern": ["###", "###"], "key": {"#": plate_}, "result": result(2)}
    return {**shaped, "pattern": ["nnn", "gtg", "nnn"],
            "key": {"n": nugget, "g": {"tag": "c:glass_panes"}, "t": {"item": "minecraft:torch"}},
            "result": result(1)}


def decor_row(metal: str, title: str, act: int, kind: str, path: str) -> list[str]:
    low = title.lower()
    if kind == "raw_block":
        return [NS, f"{NS}:{path}", NAMES.get((metal, kind), KINDS[kind].format(title)), "block", str(act),
                f"Nine {RAW[metal][2]} pressed in a basin (Mechanical Press, Act 1); broken back to nine by hand",
                "create:mechanical_press", "", "", "keep", "none", "",
                f"The metal's raw block (full ore set, Ian 2026-12-13, {ISSUE}): tools/textures/metal_family.py"]
    if kind in CUT_KINDS:
        gate, station = f"Cut from a block of {low} at the mason table, four a block", "exile:masonry_table"
    else:
        gate = {"bars": f"Six {low} ingots, sixteen bars", "chain": f"A {low} ingot between two nuggets",
                "door": f"Six {low} ingots, three doors", "trapdoor": f"Six {low} sheets, two trapdoors",
                "lantern": f"Six {low} nuggets and two glass panes around a torch"}[kind]
        station = "exile:workbench"
    return [NS, f"{NS}:{path}", KINDS[kind].format(title), "block", str(act), gate, station, "construction",
            str(LEVEL[act]), "keep", "none", "", f"Metal family decor ({ISSUE}): tools/textures/metal_family.py"]


def decor(out: "Out", ramps: dict, lang: dict, rows: list, members: dict) -> int:
    """Writes every decor block's files; returns how many blocks."""
    titles = {m[0]: (m[1], m[2], m[3]) for m in METALS}
    assets = RES / f"assets/{NS}"
    pick, doors, trapdoors = [], [], []
    count = 0
    for n, (metal, kinds) in enumerate(DECOR):
        title, ramp, act = titles[metal]
        for k, kind in enumerate(kinds):
            path = block_id(metal, kind)
            seed = 18260 + 31 * n + k
            bid = f"{NS}:{path}"
            count += 1

            def png(name: str, c: Canvas, folder: str = "block") -> None:
                out.png(assets / f"textures/{folder}/{name}.png", c.render(ramps))

            def block_model(name: str, m: dict) -> None:
                out.json(assets / f"models/block/{name}.json", m)

            state = {"variants": {"": {"model": f"{NS}:block/{path}"}}}
            item_model = {"parent": f"{NS}:block/{path}"}
            flat = {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{path}"}}
            if kind == "raw_block":
                raw = RAW[metal]
                png(path, t_raw(raw[1], seed))
                block_model(path, model("minecraft:block/cube_all", {"all": tex_id(path)}))
                entry = [{"id": bid, "required": False}]
                out.tag(RES / f"data/c/tags/block/storage_blocks/raw_{metal}.json", entry)
                out.tag(TAGS / f"storage_blocks/raw_{metal}.json", entry)
                out.json(RECIPES / kind / f"{metal}_unpack.json", {
                    "type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [{"item": bid}],
                    "result": {"id": raw[0], "count": 9},
                    "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": raw[0].split(":")[0]}]})
            elif kind in ("cut", "bricks", "tiles"):
                png(path, {"cut": t_cut, "bricks": t_bricks, "tiles": t_tiles}[kind](ramp, seed))
                block_model(path, model("minecraft:block/cube_all", {"all": tex_id(path)}))
            elif kind == "pillar":
                png(path, t_pillar_side(ramp, seed))
                png(path + "_top", t_pillar_top(ramp, seed))
                tx = {"end": tex_id(path + "_top"), "side": tex_id(path)}
                block_model(path, model("minecraft:block/cube_column", tx))
                block_model(path + "_horizontal", model("minecraft:block/cube_column_horizontal", tx))
                state = axis_state(f"{NS}:block/{path}", f"{NS}:block/{path}_horizontal")
            elif kind == "grate":
                png(path, t_grate(ramp, seed))
                block_model(path, model("minecraft:block/cube_all", {"all": tex_id(path)}, "minecraft:cutout"))
            elif kind == "bars":
                png(path, t_bars(ramp, seed))
                tx = {"bars": tex_id(path), "edge": tex_id(path), "particle": tex_id(path)}
                for part in ("post", "post_ends", "side", "side_alt", "cap", "cap_alt"):
                    block_model(f"{path}_{part}", model(f"minecraft:block/iron_bars_{part}", tx, "minecraft:cutout_mipped"))
                state = bars_state(path)
                item_model = {"parent": "minecraft:item/generated", "textures": {"layer0": tex_id(path)}}
            elif kind == "chain":
                png(path, t_chain(ramp, seed))
                png(path, i_chain(ramp, seed), "item")
                block_model(path, model("minecraft:block/chain", {"all": tex_id(path), "particle": tex_id(path)},
                                        "minecraft:cutout_mipped"))
                state = axis_state(f"{NS}:block/{path}", f"{NS}:block/{path}")
                item_model = flat
            elif kind == "door":
                png(path + "_top", t_door(ramp, seed, True))
                png(path + "_bottom", t_door(ramp, seed, False))
                png(path, i_door(ramp, seed), "item")
                tx = {"bottom": tex_id(path + "_bottom"), "top": tex_id(path + "_top")}
                for part in ("bottom", "top"):
                    for hinge in ("left", "right"):
                        for suffix in ("", "_open"):
                            block_model(f"{path}_{part}_{hinge}{suffix}",
                                        model(f"minecraft:block/door_{part}_{hinge}{suffix}", tx, "minecraft:cutout"))
                state = door_state(path)
                item_model = flat
                doors.append(bid)
            elif kind == "trapdoor":
                png(path, t_trapdoor(ramp, seed))
                for part in ("bottom", "top", "open"):
                    block_model(f"{path}_{part}", model(f"minecraft:block/template_trapdoor_{part}",
                                                        {"texture": tex_id(path)}, "minecraft:cutout"))
                state = trapdoor_state(path)
                item_model = {"parent": f"{NS}:block/{path}_bottom"}
                trapdoors.append(bid)
            else:  # lantern
                png(path, t_lantern(ramp, seed))
                png(path, i_lantern(ramp, seed), "item")
                block_model(path, model("minecraft:block/template_lantern", {"lantern": tex_id(path)}, "minecraft:cutout"))
                block_model(path + "_hanging", model("minecraft:block/template_hanging_lantern",
                                                     {"lantern": tex_id(path)}, "minecraft:cutout"))
                state = {"variants": {"hanging=false": {"model": f"{NS}:block/{path}"},
                                      "hanging=true": {"model": f"{NS}:block/{path}_hanging"}}}
                item_model = flat
            out.json(assets / f"blockstates/{path}.json", state)
            out.json(assets / f"models/item/{path}.json", item_model)
            pool = {"rolls": 1, "entries": [{"type": "minecraft:item", "name": bid}],
                    "conditions": [{"condition": "minecraft:survives_explosion"}]}
            if kind == "door":  # one door from its lower half
                pool["entries"][0]["conditions"] = [{"condition": "minecraft:block_state_property", "block": bid,
                                                     "properties": {"half": "lower"}}]
            out.json(RES / f"data/{NS}/loot_table/blocks/{path}.json",
                     {"type": "minecraft:block", "pools": [pool], "random_sequence": f"{NS}:blocks/{path}"})
            out.json(RECIPES / kind / f"{metal}.json", decor_recipe(metal, kind, path))
            lang[f"block.{NS}.{path}"] = NAMES.get((metal, kind), KINDS[kind].format(title))
            rows.append(decor_row(metal, title, act, kind, path))
            members[(metal, kind)] = {"item": bid, "tags": [f"c:storage_blocks/raw_{metal}"]} if kind == "raw_block" \
                else {"item": bid}
            pick.append(bid)
    out.tag(RES / BLOCKS_ROOT / "mineable/pickaxe.json", pick)
    out.tag(RES / BLOCKS_ROOT / "doors.json", doors)
    out.tag(RES / BLOCKS_ROOT / "trapdoors.json", trapdoors)
    return count


def output_item(metal: str, form: str) -> str:
    """Keep registered legacy stacks readable, with one mill output per metal."""
    if form == "dust" and metal in ("tin", "zinc"):
        return f"chemlib:{metal}_dust"
    return item(metal, form)


def recipe(metal: str, form: str) -> dict:
    ingot, plate, rods = f"c:ingots/{metal}", f"c:plates/{metal}", f"c:rods/{metal}"
    if form == "dust":
        return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "create"}],
                "type": "create:milling", "ingredients": [{"tag": ingot}], "processing_time": 100,
                "results": [{"id": output_item(metal, form), "count": 1}]}
    if form == "spring":
        return {"type": "minecraft:crafting_shaped", "pattern": ["WPW"],
                "key": {"W": {"tag": f"c:wires/{metal}"}, "P": {"item": "exile_core:wooden_peg"}},
                "result": {"id": item(metal, form), "count": 1}}
    if form == "foil":
        return {"type": "exile_core:tool_shapeless", "category": "misc",
                "ingredients": [{"tag": plate}, {"tag": "exile_core:tools/soft_mallets"}],
                "result": {"id": item(metal, form), "count": 2}}
    if form in ("rod", "wire"):
        return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "createaddition"}],
                "type": "createaddition:rolling", "ingredients": [{"tag": ingot if form == "rod" else plate}],
                "results": [{"count": 2, "id": item(metal, form)}]}
    return {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": [" # ", "#/#", " # "],
            "key": {"#": {"tag": plate}, "/": {"tag": rods}}, "result": {"id": item(metal, form), "count": 1}}


def ledger_row(metal: str, title: str, act: int, form: str) -> list[str]:
    name = f"{title} {FORMS[form][0]}"
    if output_item(metal, form) != item(metal, form):
        return [NS, item(metal, form), name, "item", str(act), "Merged", "", "", "", "merge", "datapack",
                output_item(metal, form), "ChemLib supplies the mill and the metal family."]
    low = title.lower()
    if form == "dust":
        gate, station, skill, level = f"Milled from a {low} ingot", "", "", ""
    elif form == "rod":
        act = max(act, ROLLING_ACT)
        gate, station, skill, level = f"Rolled from a {low} ingot", "createaddition:rolling_mill", "engineering", LEVEL[act]
    elif form in ("spring", "foil"):
        act = max(act, ROLLING_ACT)
        gate = "Wind two wires around a wooden peg" if form == "spring" else "Beat a sheet with a soft mallet"
        station, skill, level = "exile:workbench", "engineering", LEVEL[act]
    elif form == "wire":
        act = max(act, ROLLING_ACT)
        gate, station, skill, level = f"Rolled from a {low} sheet", "createaddition:rolling_mill", "engineering", LEVEL[act]
    else:
        act = max(act, ROLLING_ACT)
        gate, station, skill, level = f"Four {low} sheets about a {low} rod", "exile:workbench", "engineering", LEVEL[act]
    return [NS, item(metal, form), name, "item", str(act), gate, station, skill, str(level), "keep", "none", "",
            f"Metal family form ({ISSUE}): tools/textures/metal_family.py"]


def csv_line(row: list[str]) -> str:
    out = io.StringIO()
    csv.writer(out, lineterminator="\n").writerow(row)
    return out.getvalue()


class Out:
    def __init__(self, check: bool):
        self.check = check
        self.stale: list[str] = []

    def text(self, path: Path, text: str) -> None:
        if path.exists() and path.read_text(encoding="utf-8") == text:
            return
        if self.check:
            self.stale.append(str(path.relative_to(ROOT)))
            return
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    def json(self, path: Path, obj) -> None:
        self.text(path, json.dumps(obj, indent=2, ensure_ascii=False) + "\n")

    def png(self, path: Path, im: Image.Image) -> None:
        if path.exists() and Image.open(path).convert("RGBA").tobytes() == im.convert("RGBA").tobytes():
            return
        if self.check:
            self.stale.append(str(path.relative_to(ROOT)))
            return
        path.parent.mkdir(parents=True, exist_ok=True)
        im.save(path)

    def tag(self, path: Path, entries: list) -> None:
        data = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"replace": False, "values": []}
        seen = {e["id"] if isinstance(e, dict) else e for e in data["values"]}
        add = [e for e in entries if (e["id"] if isinstance(e, dict) else e) not in seen]
        if add or not path.exists():
            data["values"] = data["values"] + add
            self.json(path, data)


def java_ids() -> set[str]:
    """The ids MetalFamily.java registers: its table's `"metal", "form", ...` rows."""
    ids = set()
    for metal, forms in re.findall(r'row\("(\w+)"((?:,\s*"\w+")+)\)', JAVA.read_text(encoding="utf-8")):
        for form in re.findall(r'"(\w+)"', forms):
            ids.add(item(metal, form))
    return ids


def java_blocks() -> set[str]:
    """The decor blocks MetalFamily.java registers: its `decor("metal", "kind", ...)` rows."""
    ids = set()
    for metal, kinds in re.findall(r'decor\("(\w+)"((?:,\s*"\w+")+)\)', JAVA.read_text(encoding="utf-8")):
        for kind in re.findall(r'"(\w+)"', kinds):
            ids.add(f"{NS}:{block_id(metal, kind)}")
    return ids


def fitting_requirements(families: dict) -> None:
    """Require each registered foil and spring, even if its proof drops out of the manifest."""
    forms = {metal: row for metal, _, _, _, row in METALS}
    fittings = ("foil", "spring")
    for name in ("metal", "metal_fittings"):
        family = families[name]
        required = family["required"]
        for form in fittings:
            if form not in required:
                required.append(form)
        for metal, variant in family["variants"].items():
            if metal not in forms:
                continue
            # Retain the other requirements, including rail parts supplied by a separate generator.
            other = set(variant.get("required", required)).difference(fittings)
            needed = [form for form in required if form in other or form in fittings and form in forms[metal]]
            if needed == required:
                variant.pop("required", None)
            else:
                variant["required"] = needed


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", help="write every icon at 8x on a dark slot to this PNG, for review")
    args = ap.parse_args()
    drafted = drawn()
    ramps = json.loads((HERE / "palette.json").read_text(encoding="utf-8"))["ramps"]
    out = Out(args.check)

    lang: dict[str, str] = {}
    roots: dict[str, list] = {}
    rows: list[list[str]] = []
    members: dict[tuple[str, str], dict] = {}
    icons: list[Image.Image] = []
    for n, (metal, title, ramp, act, forms) in enumerate(METALS):
        for form in forms:
            word, folder, member = FORMS[form]
            path = f"{metal}_{form}"
            texture = RES / f"assets/{NS}/textures/item/{path}.png"
            if f"{NS}:item/{path}" in drafted:
                im = Image.open(texture).convert("RGBA")
            else:
                im = draw(metal, form, ramp, 1826 + 7 * n).render(ramps)
                out.png(texture, im)
            icons.append(im)
            out.json(RES / f"assets/{NS}/models/item/{path}.json",
                     {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{path}"}})
            lang[f"item.{NS}.{path}"] = f"{title} {word}"
            out.tag(TAGS / folder / f"{metal}.json", [item(metal, form)])
            roots.setdefault(folder, []).append({"id": f"#c:{folder}/{metal}", "required": False})
            out.json(RECIPES / form / f"{metal}.json", recipe(metal, form))
            if form == "wire" and metal in ("nickel", "platinum"):
                out.json(RECIPES / form / f"{metal}_hand.json", {
                    "type": "exile_core:tool_shapeless", "category": "misc",
                    "ingredients": [{"tag": f"c:plates/{metal}"}, {"tag": "exile_core:tools/wire_cutters"}],
                    "result": {"id": item(metal, form), "count": 1}})
            if form in ("spring", "foil"):
                powered = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "create"}]}
                if form == "spring":
                    powered.update(type="create:mechanical_crafting", pattern=["WW"], accept_mirrored=False,
                                   key={"W": {"tag": f"c:wires/{metal}"}}, result={"id": item(metal, form), "count": 2})
                else:
                    powered.update(type="create:pressing", ingredients=[{"tag": f"c:plates/{metal}"}],
                                   results=[{"id": item(metal, form), "count": 4}])
                out.json(RECIPES / form / f"{metal}_powered.json", powered)
            rows.append(ledger_row(metal, title, act, form))
            members[(metal, member)] = {"item": output_item(metal, form), "tags": [f"c:{folder}/{metal}"]}
    for folder, entries in sorted(roots.items()):
        out.tag(TAGS / f"{folder}.json", entries)
    items = len(rows)
    blocks = decor(out, ramps, lang, rows, members)

    lang_path = RES / f"assets/{NS}/lang/en_us.json"
    names = json.loads(lang_path.read_text(encoding="utf-8"))
    new = {k: v for k, v in lang.items() if k not in names}
    if new:  # added at the end as text: the file is not kept in json.dumps' form, and the other lines are not ours
        text = lang_path.read_text(encoding="utf-8").rstrip()
        assert text.endswith("}")
        pad = " " * json_indent(lang_path)
        lines = "".join(f",\n{pad}{json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}" for k, v in new.items())
        out.text(lang_path, text[:-1].rstrip() + lines + "\n}\n")

    ledger = LEDGER.read_text(encoding="utf-8")
    have = {line.split(",")[1] for line in ledger.splitlines()[1:] if line.count(",") >= 1}
    add = "".join(csv_line(r) for r in rows if r[1] not in have)
    if add:
        out.text(LEDGER, ledger + ("" if ledger.endswith("\n") else "\n") + add)

    # The ledger's game data is build.py's (--write, with a content index). The rows are also put in here in build.py's
    # own form, so the items have their act and gate where no index is at hand; a later build.py --write gives the same.
    built = json.loads(LEDGER_JSON.read_text(encoding="utf-8"))
    known = {e["id"] for e in built["entries"]}
    fresh = []
    for r in rows:
        if r[1] in known:
            continue
        e = {"id": r[1], "act": int(r[4]), "change": r[9]}
        if r[7]:
            e["skill"], e["level"] = r[7], int(r[8])
        if r[6]:
            e["station"] = r[6]
        fresh.append(e)
    if fresh:
        built["entries"] = sorted(built["entries"] + fresh, key=lambda e: e["id"])
        out.json(LEDGER_JSON, built)

    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    variants = manifest["families"]["metal"]["variants"]

    def unset(now, key) -> bool:
        """A member still to fill: missing, open, or one of the six cuts Ian undid."""
        return now is None or "open" in now or ("cut" in now and key in UNCUT)

    for (metal, member), filled in members.items():
        # Metals supplied by other mods need only the fittings, without a second ore or decor set.
        if metal not in variants:
            family = manifest["families"].setdefault("metal_fittings", {"required": ["foil", "wire"], "variants": {}})
            target = family["variants"].setdefault(metal, {"members": {}})["members"]
            if member == "foil" and metal in ("aluminum", "electrum"):
                provider = "tfmg:aluminum_wire" if metal == "aluminum" else "createaddition:electrum_wire"
                if "wire" not in target:
                    target["wire"] = {"item": provider, "tags": [f"c:wires/{metal}"]}
        else:
            target = variants[metal]["members"]
        now = target.get(member)
        if now != filled and unset(now, (metal, member)):
            target[member] = filled
    for (metal, member), why in CUTS.items():
        now = variants[metal]["members"].get(member)
        if now is None or "open" in now:
            variants[metal]["members"][member] = {"cut": why}
    for (metal, member), filled in FILLS.items():
        now = variants[metal]["members"].get(member)
        if now != filled and unset(now, (metal, member)):
            variants[metal]["members"][member] = filled
    fitting_requirements(manifest["families"])
    out.text(MANIFEST, json.dumps(manifest, indent=json_indent(MANIFEST), ensure_ascii=False) + "\n")

    item_ids = {r[1] for r in rows[:items]}
    missing = sorted(item_ids - java_ids())
    extra = sorted(java_ids() - item_ids)

    if args.sheet:
        cols = 8
        sheet = Image.new("RGBA", (cols * 144, -(-len(icons) // cols) * 144), (40, 40, 44, 255))
        for i, im in enumerate(icons):
            big = im.resize((128, 128), Image.NEAREST)
            sheet.paste(big, ((i % cols) * 144 + 8, (i // cols) * 144 + 8), big)
            sheet.paste(im, ((i % cols) * 144 + 124, (i // cols) * 144 + 124), im)
        sheet.save(args.sheet)

    want_blocks = {f"{NS}:{block_id(m, k)}" for m, kinds in DECOR for k in kinds}
    missing += sorted(want_blocks - java_blocks())
    extra += sorted(java_blocks() - want_blocks)

    for i in missing:
        print("not registered in MetalFamily.java:", i)
    for i in extra:
        print("registered in MetalFamily.java but not in the table:", i)
    if args.check:
        for p in out.stale:
            print("stale:", p)
        if out.stale or missing or extra:
            return 1
        print(f"OK: {items} metal family items and {blocks} decor blocks up to date")
        return 0
    print(f"wrote {items} metal family items and {blocks} decor blocks")
    return 1 if missing or extra else 0


def json_indent(path: Path) -> int:
    """The indent a JSON file is kept at, read from its second line."""
    lines = path.read_text(encoding="utf-8").splitlines()
    return len(lines[1]) - len(lines[1].lstrip()) if len(lines) > 1 else 2


if __name__ == "__main__":
    sys.exit(main())
