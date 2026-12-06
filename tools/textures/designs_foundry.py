"""The Sunken Foundry's stone in its theme, the order's bell foundry (docs/art/foundry-theme/, DESIGN-CALLS § The
Foundry, vibrant at every level).

Foundry stone is the cold upper works: soot-black bellstone, cobalt-glazed tile, bell-bronze inlay, moss and verdigris
where the wet gets in. Forge stone is the casting floors below: scorched firebrick with molten bell-metal (ember, the
glow) in its joints and cracks, and cast-iron bands. Most textures are fitted from a ChatGPT draft
(foundry_drafts/<sheet>_raw.png, its prompt beside it; generation is not repeatable, so the drafts are kept) by
block_fit.fit_fine. The fit lost three shapes, which are drawn here by hand instead: the bell-mouthed shingles of both
stones and the carved bell on chiseled Foundry stone (the molten bell on chiseled forge stone is the draft's). The
cracked bricks take vanilla's cracks on the fitted bricks, and the glazed tiles get straight grout and their crazing
back. The draft's cells 14 to 16 of each sheet are alternatives no block wears yet.

Each design returns (Canvas, glow mask or None) as designs.py's do; the ramps are families.json's.
"""
from __future__ import annotations

import json
import os
from functools import cache

import numpy as np

from block_fit import fit_fine
from designs import embers, polished
from pixel_style import N, Canvas, bevel, clumps, crack, grid, path, per_unit, stamp
from pixel_style import cells as plates
from sprite_fit import cells, keyed, ramp

HERE = os.path.dirname(os.path.abspath(__file__))
GRID = (4, 4)

# design: (sheet, cell in reading order from 1, ramps with the stone first, the ramps that win a texel as accents)
Tile = tuple[str, int, tuple[str, ...], tuple[str, ...]]
TILES: dict[str, Tile] = {
    "foundry_bricks": ("foundry", 1, ("foundry",), ()),
    "foundry_tiles": ("foundry", 3, ("cobalt", "foundry"), ("foundry",)),
    "cracked_foundry_tiles": ("foundry", 4, ("cobalt", "foundry"), ("foundry",)),
    "polished_foundry_stone": ("foundry", 6, ("foundry",), ()),
    "foundry_stone": ("foundry", 8, ("foundry",), ()),
    "cobbled_foundry_stone": ("foundry", 9, ("foundry",), ()),
    "mossy_foundry_bricks": ("foundry", 10, ("foundry", "moss", "verdigris"), ("moss", "verdigris")),
    "foundry_pillar": ("foundry", 11, ("foundry", "bellbronze"), ("bellbronze",)),
    "foundry_pillar_top": ("foundry", 12, ("foundry", "bellbronze"), ("bellbronze",)),
    "cut_foundry_stone": ("foundry", 13, ("foundry",), ()),
    "forge_bricks": ("forge", 1, ("forge", "ember"), ("ember",)),
    "cracked_forge_bricks": ("forge", 2, ("forge", "ember"), ("ember",)),
    "forge_tiles": ("forge", 3, ("forge", "ember"), ("ember",)),
    "cracked_forge_tiles": ("forge", 4, ("forge", "ember"), ("ember",)),
    "polished_forge_stone": ("forge", 6, ("forge",), ()),
    "chiseled_forge_stone": ("forge", 7, ("forge", "ember"), ("ember",)),
    "forge_stone": ("forge", 8, ("forge", "ember"), ("ember",)),
    "cobbled_forge_stone": ("forge", 9, ("forge", "ember"), ("ember",)),
    "mossy_forge_bricks": ("forge", 10, ("forge", "moss"), ("moss",)),
    "forge_pillar": ("forge", 11, ("forge", "cast_iron", "ember"), ("cast_iron", "ember")),
    "forge_pillar_top": ("forge", 12, ("forge", "cast_iron"), ("cast_iron",)),
    "cut_forge_stone": ("forge", 13, ("forge",), ()),
}


@cache
def ramps() -> dict[str, list[str]]:
    return json.load(open(os.path.join(HERE, "families.json")))["ramps"]


@cache
def draft(sheet: str) -> list[np.ndarray]:
    return list(cells(keyed(os.path.join(HERE, "foundry_drafts", f"{sheet}_raw.png")), *GRID))


# Molten metal is told from the firebrick by its bright shades only: the ramp's dark reds are a rust brick's highlights.
KNOW = {"ember": slice(2, None)}


def fitted(name: str) -> Canvas:
    """The design's draft cell on the 16 px grid, as a Canvas of (material, shade)."""
    sheet, cell, names, accents = TILES[name]
    fam, shade = fit_fine(draft(sheet)[cell - 1], [ramp(ramps()[n]) for n in names],
                          accents=tuple(names.index(a) for a in accents),
                          know=[ramp(ramps()[n][KNOW.get(n, slice(None))]) for n in names])
    c = Canvas(names[0])
    c.mat = np.array(names, dtype=object)[fam]
    c.idx = shade
    return c


def drawn(name: str):
    def design():
        c = fitted(name)
        glow = c.mat == "ember"
        return c, glow if glow.any() else None
    design.__name__ = name
    return design


# ---------------------------------------------------------------- by hand where the fit lost the shape

def cracked_foundry_bricks(seed=11):
    """The fitted bricks with two cracks and a chipped corner, as vanilla cracks its bricks."""
    c = fitted("foundry_bricks")
    joint = c.idx <= 1
    crack(c, [(2, 0), (3, 2), (5, 3), (5, 5), (7, 6)], groove=1)
    crack(c, [(12, 8), (11, 10), (13, 11), (13, 13), (11, 14)], groove=1)
    c.set((path([(9, 1), (10, 1)]) | path([(9, 2), (9, 2)])) & ~joint, 2)
    return c, None


def glaze(name: str, seed: int) -> Canvas:
    """Cobalt tiles with straight bellstone grout on the 8 px grid and fine crazing a step lighter than the glaze."""
    c = fitted(name)
    _, joint = grid(8)
    c.set(joint, clumps(seed + 3, [0, 1], [2, 5]), "foundry")
    _, border = plates(seed, 9)
    lit = np.zeros((N, N), bool)
    lit[1::8, :] = lit[:, 1::8] = True  # each tile's lit top and left rim keeps its own shade
    craze = border & ~joint & ~lit & (c.mat == "cobalt") & (c.idx >= 2)
    c.shift(craze, 1, 0, 5)
    return c


def foundry_tiles(seed=23):
    return glaze("foundry_tiles", seed), None


def cracked_foundry_tiles(seed=23):
    return glaze("cracked_foundry_tiles", seed), None


# One bell-mouthed scale on an 8 px pitch: '#' its face (crown, body, flared lip), '.' the shadowed course beneath. Four
# courses of four rows, every other one shifted half a scale, so the dark notches between rims draw the bell mouths.
BELL_SCALE = ["..###...", ".#####..", ".#####..", "#######."]


def scale_layout(rows=BELL_SCALE, offsets=(0, 4, 0, 4)) -> np.ndarray:
    h, w = len(rows), len(rows[0])
    label = np.zeros((N, N), int)
    uid = 1
    for k, off in enumerate(offsets):
        for s in range(N // w):
            for y in range(h):
                for x in range(w):
                    if rows[y][x] == "#":
                        label[k * h + y, (off + s * w + x) % N] = uid
            uid += 1
    return label


def bell_shingles(mat: str, seed: int) -> tuple[Canvas, np.ndarray]:
    """Scales lit top-left; the gap right under each rim is the deepest shadow. Returns the canvas and that gap."""
    label = scale_layout()
    face = label > 0
    c = Canvas(mat, 1)
    c.set(face, clumps(seed, [3, 4, 5], [1, 4, 4]))
    per_unit(c, label, seed + 7)
    bevel(c, label, top=+1, left=+1, bottom=-1, right=-1, lo=2, hi=6)
    under_rim = np.roll(face, 1, 0) & ~face
    c.set(~face, clumps(seed + 3, [1, 2], [4, 1]))
    c.set(under_rim, 0)
    return c, under_rim


def foundry_shingles(seed=27):
    return bell_shingles("foundry", seed)[0], None


def forge_shingles(seed=27):
    """The same bell scales in firebrick, a few of the rims' shadows holding molten metal."""
    c, under_rim = bell_shingles("forge", seed + 100)
    return c, embers(c, under_rim, seed, share=0.2)


# The order's bell carved in relief: 'h' handle loop, '#' bell (dome, straight waist, flare), 'b' bronze lip,
# 'm' mouth, 'o' clapper, 'n' notch. Chiseled forge stone is the same bell being cast (the draft's cell 7).
BELL = [
    "................",
    ".n.....hh.....n.",
    "......h..h......",
    "......####......",
    ".....######.....",
    "....########....",
    "....########....",
    ".n..########..n.",
    "....########....",
    "...##########...",
    "..############..",
    "..bbbbbbbbbbbb..",
    "...mmmmoommmm...",
    ".......oo.......",
    ".n............n.",
    "................",
]


def chiseled_foundry_stone(seed=31):
    c = polished("foundry", seed)
    m = stamp(BELL)
    body = m["#"] | m["h"]
    inner = np.zeros((N, N), bool)
    inner[1:N - 1, 1:N - 1] = True
    raised = body | m["b"] | m["o"]
    field = inner & ~raised & ~m["m"]
    c.set(field, clumps(seed + 2, [2, 3], [3, 1]))  # the sunk panel
    for y in range(N):  # a round body lit from the left, shaded across each row
        xs = np.flatnonzero(body[y])
        if len(xs) < 3:
            c.idx[y, xs] = 5
            continue
        for i, x in enumerate(xs):
            t = i / (len(xs) - 1)
            c.idx[y, x] = 6 if i == 0 else 5 if t < 0.34 else 4 if t < 0.7 else 3 if i < len(xs) - 1 else 2
    top = body & ~np.roll(body, 1, 0)
    left = np.arange(N)[None, :] < N // 2
    c.set(top & left, 6)
    c.set(top & ~left, 4)
    col = np.arange(N)[None, :] * np.ones((N, 1), int)
    c.set(m["b"], np.where(col < 5, 5, np.where(col < 11, 4, 2)), "bellbronze")
    c.set(m["m"], 0)
    c.set(m["o"], 3)
    c.idx[12, 7] = 4
    c.set(np.roll(np.roll(raised, 1, 0), 1, 1) & field, 1)  # cast down-right onto the panel
    c.set(m["n"], 0)  # notches: a dark pit, its lower-right lip lit
    c.set(np.roll(np.roll(m["n"], 1, 0), 1, 1) & field, 4)
    return c, None


DESIGNS = {name: drawn(name) for name in TILES} | {f.__name__: f for f in (
    cracked_foundry_bricks, foundry_tiles, cracked_foundry_tiles, foundry_shingles, forge_shingles,
    chiseled_foundry_stone)}
assert all(c.shape == (N, N) for c in (fitted("foundry_bricks").idx,))
