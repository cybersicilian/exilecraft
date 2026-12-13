#!/usr/bin/env python3
"""Exile Core's Act 0-1 workshop blocks, drawn by pixel_style's rules from palette.json's shared ramps.

Handmade materials in warm browns: the alchemy bench (wood), the alchemist's iron cauldron, the salt pan (fired
clay, brine and salt crust), kiln ash, twine, the fired clay of crocks, jars and moulds, and the five material
swatches. The clay cauldron is drawn by mods/exile-core/tools/gen_clay_cauldron_art.py and the campfire stages by
campfire_stages.py; both use the same ramps. The bench's tool atlas (alchemy_bench_tools) is the art thread's
hand art; its flask is plain glass, since the bench is a bench of physical tools, not a Resonance device.

Several of these are UV atlases rather than tiles (the bench's side packs its shelf, legs and table edge; the
cauldron's side its wall and legs); the layout notes on each function say which pixels each face samples.

    python3 tools/textures/core_blocks.py                      # write the textures
    python3 tools/textures/core_blocks.py --sheet <png>        # also a review sheet (vanilla / before / after)
"""
from __future__ import annotations

import argparse
import io
import json
import subprocess
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from pixel_style import N, Canvas, bevel, cells, clumps, path, per_unit, rings, rng, streaks  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
OUT = ASSETS / "textures/block"
RAMPS: dict[str, list[str]] = json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"]

Mask = np.ndarray
Level = tuple[str, int]


def rows(y0: int, y1: int, x0: int = 0, x1: int = N) -> Mask:
    m = np.zeros((N, N), bool)
    m[y0:y1, x0:x1] = True
    return m


def paint(c: Canvas, where: Mask, levels: list[Level], weights: list[float], seed: int, grain: float = 1.0) -> None:
    """Clumpy noise over `where`, each clump level a (material, shade) so two materials can share one field."""
    f = clumps(seed, list(range(len(levels))), weights, grain)
    for i, (mat, shade) in enumerate(levels):
        m = where & (f == i)
        c.mat[m], c.idx[m] = mat, shade


def boards(heights: list[int], ends: list[list[int]]) -> tuple[np.ndarray, Mask]:
    """Horizontal boards, each `height` px including its 1 px bottom joint, with end joints at the given x."""
    label = np.zeros((N, N), int)
    joint = np.zeros((N, N), bool)
    y, uid = 0, 1
    for h, xs in zip(heights, ends):
        cuts = sorted(xs)
        for x in range(N):
            label[y:y + h, x] = uid + sum(x >= cx for cx in cuts) % max(len(cuts), 1)
        for cx in cuts:
            joint[y:y + h, cx % N] = True
        joint[y + h - 1, :] = True
        y, uid = y + h, uid + len(cuts) + 1
    label[joint] = 0
    return label, joint


def grain_boards(c: Canvas, label: np.ndarray, joint: Mask, seed: int, levels=(2, 3, 4), lit: int = 1) -> None:
    """Long-grain boards: streaks along x, one tone step per board, lit top edge, joints in shades 0-1."""
    g = streaks(seed, 1, list(levels), [2, 4, 2], run=(2, 6))
    c.set(~joint, g, "wood")
    per_unit(c, label, seed + 1, (-1, 0, 0, 1))
    bevel(c, label, top=lit, left=0, bottom=-1, right=0, lo=1, hi=6)
    c.set(joint, 1, "wood")
    c.set(joint & (clumps(seed + 2, [0, 1], [1, 3]) == 0), 0, "wood")


# ---------------------------------------------------------------- alchemy bench (wood)

def bench_top() -> Canvas:
    """Table top (up and down faces): three long boards pegged at both ends, a flask's scorch ring on the middle."""
    c = Canvas("wood", 4)
    label, joint = boards([5, 5, 6], [[], [], []])
    grain_boards(c, label, joint, 4101)
    for y in (1, 6, 12):
        for x in (1, 14):
            c.set(rows(y, y + 1, x, x + 1), 1)
            c.set(rows(y + 1, y + 2, x, x + 1), 2)
    r = rings(9.5, 8.0, p=2)
    c.shift((r >= 2.1) & (r < 3.0) & ~joint, -2, 1)
    return c


def bench_side() -> Canvas:
    """Atlas. Rows 0-13 x cols 0-13: the shelf's top and underside (boards). Cols 14-15 rows 0-10: a leg's sides
    (upright grain, lit left column). Rows 14-15: the table top's edge (lit row over a shaded one)."""
    c = Canvas("wood", 3)
    label, joint = boards([4, 3, 4, 3, 2], [[9], [4], [12], [7], []])
    grain_boards(c, label, joint, 4201, levels=(2, 3, 3))
    leg = rows(0, 14, 14, 16)
    v = streaks(4202, 0, [-1, 0, 1], [1, 3, 1], run=(2, 5))
    c.set(rows(0, 14, 14, 15), 4 + np.minimum(v, 0))
    c.set(rows(0, 14, 15, 16), 2 + np.maximum(v, 0))
    c.mat[leg] = "wood"
    edge = streaks(4203, 1, [-1, 0, 1], [1, 3, 1], run=(2, 6))
    c.set(rows(14, 15), np.clip(4 + edge, 4, 5))
    c.set(rows(15, 16), np.clip(2 + edge, 2, 3))
    return c


def bench_side2() -> Canvas:
    """Atlas. Row 0 cols 2-15: the shelf's edge. Cols 0-1 rows 0-1: the legs' feet (end grain). The rest is rough
    board edge so the texture still reads as wood anywhere it is sampled."""
    c = Canvas("wood", 3)
    label, joint = boards([4, 4, 4, 4], [[6], [13], [3], [10]])
    grain_boards(c, label, joint, 4301)
    c.set(rows(0, 1, 2, 16), np.clip(3 + streaks(4302, 1, [-1, 0, 1], [1, 3, 1]), 3, 4))
    for (x, y), s in {(0, 0): 3, (1, 0): 2, (0, 1): 2, (1, 1): 1}.items():
        c.set(rows(y, y + 1, x, x + 1), s, "wood")
    return c


# ---------------------------------------------------------------- iron cauldron

def cauldron_side() -> Canvas:
    """Atlas. Rows 0-12: the outer wall (rolled rim, a riveted hoop, a darker foot). Rows 13-15 cols 0-1: a leg's
    sides (cols 14-15 the same, so the wall and legs line up wherever they are sampled)."""
    c = Canvas("iron", 3)
    paint(c, rows(3, 13), [("iron", 1), ("iron", 2), ("iron", 3)], [2, 6, 0.4], 5101, grain=2)
    paint(c, rows(0, 1), [("iron", 3), ("iron", 4)], [1, 2], 5102)
    c.set(rows(1, 2), 3)
    c.set(rows(2, 3), 0)
    c.set(rows(7, 8), 3)
    c.set(rows(8, 9), 1)
    for x in (2, 6, 10, 14):
        c.set(rows(7, 8, x, x + 1), 4)
        c.set(rows(8, 9, x, x + 1), 0)
    paint(c, rows(11, 13), [("iron", 1), ("iron", 2)], [3, 2], 5103)
    paint(c, rows(13, 16), [("iron", 0), ("iron", 1)], [1, 2], 5104)
    for x0 in (0, 14):
        c.set(rows(13, 16, x0, x0 + 1), 3)
        c.set(rows(13, 16, x0 + 1, x0 + 2), 1)
        c.set(rows(15, 16, x0, x0 + 2), 1)
    return c


def cauldron_inner() -> Canvas:
    """Atlas. Rows 0-12: the inner wall, lit at the lip and darkening toward the floor. Rows 13-15: the sides of the
    firebox under the floor, seen between the legs: banked coals."""
    c = Canvas("iron", 2)
    paint(c, rows(1, 10), [("iron", 1), ("iron", 2), ("iron", 3)], [4, 4, 0.3], 5201, grain=2)
    paint(c, rows(10, 13), [("iron", 0), ("iron", 1), ("iron", 2)], [1, 4, 1], 5202, grain=2)
    paint(c, rows(0, 1), [("iron", 3), ("iron", 4)], [2, 1], 5203)
    paint(c, rows(13, 16), [("ink", 0), ("ink", 2), ("ember", 0), ("ember", 1), ("ember", 2), ("ember", 3)],
          [2, 2, 2, 2, 1, 0.6], 5204)
    c.set(rows(13, 14), 0, "ink")
    c.set(rows(13, 14) & (clumps(5205, [0, 1], [3, 1]) == 1), 1, "ember")
    return c


def cauldron_top() -> Canvas:
    """The rim's top: a 2 px frame (the only part shown), lit on its outer top-left edges; inside, the dark pot."""
    c = Canvas("iron", 1)
    frame = ~rows(2, 14, 2, 14)
    paint(c, frame, [("iron", 2), ("iron", 3), ("iron", 4)], [1, 3, 1], 5301)
    c.set(rows(0, 1) | rows(0, 16, 0, 1), 4)
    c.set((rows(15, 16) | rows(0, 16, 15, 16)) & ~rows(0, 1, 0, 1), 2)
    paint(c, ~frame, [("iron", 0), ("iron", 1), ("iron", 2)], [2, 4, 1], 5302, grain=2)
    return c


def cauldron_bottom() -> Canvas:
    """The pot's floor (seen from above inside the rim) and its underside: cast plate with two scrape marks."""
    c = Canvas("iron", 2)
    paint(c, rows(0, 16), [("iron", 0), ("iron", 1), ("iron", 2)], [2, 4, 2], 5401, grain=2)
    for pts in ([(3, 4), (6, 5), (8, 4)], [(9, 11), (12, 12)]):
        m = path(pts)
        c.set(m, 0)
        c.set(np.roll(m, 1, 0) & ~m, 3)
    return c


# ---------------------------------------------------------------- clay, salt, ash, cord

def fired_clay() -> Canvas:
    """Wheel-thrown fired clay (crock, storage jar, crucible, mould, toilet): the crock's ramp, faint throwing
    ridges every half block."""
    c = Canvas("fired_clay", 4)
    paint(c, rows(0, 16), [("fired_clay", 2), ("fired_clay", 3), ("fired_clay", 4), ("fired_clay", 5)],
          [0.2, 4, 5, 0.3], 6101, grain=2)
    for y, seed in ((4, 6102), (12, 6103)):
        run = streaks(seed, 1, [0, 1], [1, 2], run=(3, 7))[y] == 1
        c.shift(rows(y, y + 1) & run[None, :], +1, 0, 5)
        c.shift(rows(y + 1, y + 2) & run[None, :], -1, 2, 5)
    return c


def salt_pan_body() -> Canvas:
    """The pan's floor and walls: hand-pressed fired clay in broad blotches, a hairline crack, salt left in the
    pores."""
    c = Canvas("fired_clay", 3)
    paint(c, rows(0, 16), [("fired_clay", 2), ("fired_clay", 3), ("fired_clay", 4)], [1.5, 4, 2.5], 6201, grain=2)
    m = path([(10, 9), (12, 10), (13, 12)])
    c.shift(np.roll(np.roll(m, 1, 0), 1, 1) & ~m, -1, 1)
    c.set(m, 1, "fired_clay")
    for x, y in ((3, 3), (12, 2), (6, 8)):
        c.set(rows(y, y + 1, x, x + 1), 2, "salt")
    return c


def salt_pan_water() -> Canvas:
    """Brine in the pan, seen from above: broad blue-grey water, ripples lit on their upper edge, salt scum."""
    c = Canvas("glass", 2)
    paint(c, rows(0, 16), [("glass", 1), ("glass", 2), ("glass", 3)], [3, 5, 0.4], 6301, grain=2)
    for x, y, n in ((1, 2, 5), (9, 5, 4), (4, 9, 5), (11, 12, 4), (13, 1, 3)):
        xs = [(x + i) % N for i in range(n)]
        c.set(rows(y, y + 1) & np.isin(np.arange(N), xs)[None, :], 3, "glass")
        c.set(rows(y + 1, y + 2) & np.isin(np.arange(N), xs[1:])[None, :], 1, "glass")
    for x, y in ((7, 1), (14, 8), (2, 13)):
        c.set(rows(y, y + 1, x, x + 1), 3, "salt")
    return c


def salt_pan_salt() -> Canvas:
    """Salt crust: Voronoi plates lit from the top-left, hairline cracks between them."""
    c = Canvas("salt", 3)
    label, border = cells(6401, 7)
    paint(c, label > 0, [("salt", 2), ("salt", 3), ("salt", 4)], [1, 3, 2], 6402)
    per_unit(c, label, 6403, (-1, 0, 0, 0, 1))
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=1, hi=5)
    c.set(border, 1, "salt")
    c.set(border & (clumps(6404, [0, 1], [1, 4]) == 0), 0, "salt")
    return c


def kiln_ash() -> Canvas:
    """A burnt-out pit kiln's bed: pale wood ash with charcoal lumps and white flakes."""
    c = Canvas("ash", 3)
    paint(c, rows(0, 16), [("ash", 1), ("ash", 2), ("ash", 3), ("ash", 4)], [0.5, 3, 4, 1.5], 6501, grain=2)
    for x, y, w, h in ((2, 2, 2, 1), (10, 4, 2, 1), (5, 9, 1, 1), (12, 11, 2, 2), (1, 13, 2, 1), (8, 14, 1, 1)):
        c.set(rows(y, y + h, x, x + w), 1, "ink")
        c.set(rows(y, y + 1, x, x + 1), 2, "ink")
        c.set(rows(y + h, y + h + 1, x + 1, x + w + 1) & ~rows(y, y + h, x, x + w), 1, "ash")
    for x, y in ((7, 1), (14, 7), (3, 6), (9, 11)):
        c.set(rows(y, y + 1, x, x + 1), 5, "ash")
    return c


def twine() -> Canvas:
    """Twine wound round a stake: 2 px cords of short strands (a groove between each), the lower row in shadow.
    The stake's wrap samples rows 0-1 (one cord) on its sides and the 5x5 corner on top."""
    c = Canvas("rope", 3)
    top = [4, 4, 3, 2]     # each strand lit on its left, a groove between strands
    bottom = [3, 3, 2, 1]  # the lower row in shadow; cords start at random phases so the wraps never line up
    r = rng(6601)
    for k in range(N // 2):
        off = int(r.integers(0, 4))
        for x in range(N):
            p = (x + off) % 4
            c.idx[2 * k, x] = top[p] + (p == 0 and (x * 7 + k) % 5 == 0)
            c.idx[2 * k + 1, x] = bottom[p]
    return c


def salt_line() -> Canvas:
    """Sprinkled salt (#1126), drawn like vanilla's redstone dust: a band of loose grains down the middle, sparse at
    its edges with a few strays, on a clear ground. Each clump is lit on its top and left, shadowed underneath, never outlined. The
    line's dot samples the 6x6 centre and each arm a 6x5 strip from the edge, so the band runs top to bottom."""
    c = Canvas("salt", 3)
    density = np.array([0, 0, 0, 0, 0.1, 0.4, 0.75, 0.9, 0.9, 0.75, 0.4, 0.1, 0, 0, 0, 0])
    rank = clumps(6701, list(range(20)), [1] * 20, grain=1) / 20   # clumpy, evenly spread ranks
    keep = rank < density[None, :]
    paint(c, keep, [("salt", 2), ("salt", 3), ("salt", 4)], [1, 3, 2], 6703)
    above, below = np.roll(keep, 1, 0), np.roll(keep, -1, 0)
    left = np.roll(keep, 1, 1)
    c.set(keep & ~above, 5)                       # the lit top of each clump
    c.set(keep & above & ~left & ~below, 4)       # and its lit left side
    c.set(keep & ~below & above, 1)               # the shadow under it
    c.clear(~keep)
    return c


# ---------------------------------------------------------------- material swatches
# No shipped model uses these yet: they are the faces of the alchemy props the art thread modelled but that have no
# block yet (alembic and still: glass, copper; mortar and pestle: iron, wood; bellows: wood, copper; water jug: clay).
# Their block models wait in tools/wiki/art/pixellab-art.zip until the blocks are registered (#587).

def clay_material() -> Canvas:
    """Raw clay: damp blotches with finger smears (a lit ridge over its groove)."""
    c = Canvas("raw_clay", 2)
    paint(c, rows(0, 16), [("raw_clay", 1), ("raw_clay", 2), ("raw_clay", 3)], [0.4, 5, 3], 7101, grain=2)
    for pts in ([(1, 3), (4, 2), (7, 3)], [(8, 8), (11, 7), (14, 8)], [(2, 12), (5, 11), (8, 12)]):
        m = path(pts)
        c.set(m, 3)
        c.set(np.roll(m, 1, 0) & ~m, 1)
    return c


def glass_material() -> Canvas:
    """Hand-blown glass: wavy broad tones, a lit top-left rim and shaded bottom-right, two glints."""
    c = Canvas("glass", 3)
    paint(c, rows(0, 16), [("glass", 2), ("glass", 3), ("glass", 4)], [2, 5, 0.5], 7201, grain=2)
    label = np.ones((N, N), int)
    label[:, 15] = 0
    label[15, :] = 0
    bevel(c, label, top=+1, left=+1, bottom=-1, right=-1, lo=1, hi=5, wrap=True)
    c.set(rows(15, 16) | rows(0, 16, 15, 16), 1)
    c.set(path([(3, 6), (6, 3)]), 5)
    c.set(path([(5, 7), (7, 5)]), 4)
    c.set(path([(10, 12), (11, 11)]), 5)
    return c


def wood_material() -> Canvas:
    """Rough-sawn boards: long grain, staggered end joints, a knot."""
    c = Canvas("wood", 4)
    label, joint = boards([8, 8], [[10], [3]])
    grain_boards(c, label, joint, 7301)
    r = rings(12.0, 11.5, p=2)
    c.set((r < 1.6) & ~joint, 2)
    c.set((r >= 1.6) & (r < 2.3) & ~joint, 3)
    c.set((r < 0.8) & ~joint, 1)
    return c


def copper_material() -> Canvas:
    """Hammered raw copper: Voronoi facets, each lit from the top-left."""
    c = Canvas("copper", 4)
    label, border = cells(7401, 7)
    per_unit(c, label, 7403, (-1, 0, 0, 1))
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=2, hi=6)
    c.set(border, 2, "copper")
    return c


def iron_material() -> Canvas:
    """Wrought iron plate: two plates in running bond with drawn grain and a rivet at each end."""
    c = Canvas("iron", 3)
    label, joint = boards([8, 8], [[15], [7]])
    c.set(~joint, streaks(7501, 1, [1, 2, 3], [1, 4, 2], run=(3, 7)), "iron")
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=1, hi=5)
    c.set(joint, 0, "iron")
    for x, y in ((2, 3), (12, 3), (10, 11), (4, 11)):
        c.set(rows(y, y + 1, x, x + 1), 4)
        c.set(rows(y + 1, y + 2, x + 1, x + 2), 0)
    return c


DESIGNS: dict[str, Callable[[], Canvas]] = {
    "alchemy_bench_top": bench_top, "alchemy_bench_side": bench_side, "alchemy_bench_side2": bench_side2,
    "cauldron_side": cauldron_side, "cauldron_inner": cauldron_inner, "cauldron_top": cauldron_top,
    "cauldron_bottom": cauldron_bottom, "fired_clay": fired_clay, "salt_pan_body": salt_pan_body,
    "salt_pan_water": salt_pan_water, "salt_pan_salt": salt_pan_salt, "kiln_ash": kiln_ash, "twine": twine,
    "clay_material": clay_material, "glass_material": glass_material, "wood_material": wood_material,
    "copper_material": copper_material, "iron_material": iron_material, "salt_line": salt_line,
}


# ---------------------------------------------------------------- review

BEFORE = "HEAD"  # the git ref the review sheet shows as "before" (--before)


def _head(rel: str) -> Image.Image | None:
    try:
        raw = subprocess.run(["git", "show", f"{BEFORE}:{rel}"], cwd=ROOT, capture_output=True, check=True).stdout
        return Image.open(io.BytesIO(raw)).convert("RGBA")
    except subprocess.CalledProcessError:
        return None


def review(out: Path, extra: list[str]) -> None:
    """Rows: vanilla comparison, before (the --before ref), after, after tiled 3x3; then model elevations."""
    from model_view import elevation, tiled
    from sprite_kit import review_sheet, stack
    from vanilla_kit import VanillaJar
    jar = VanillaJar.find()
    compare = {"alchemy": "crafting_table_top", "cauldron": "cauldron_side", "fired_clay": "terracotta",
               "salt_pan_body": "terracotta", "salt_pan_salt": "calcite", "salt_pan_water": "water_still",
               "kiln_ash": "gravel", "twine": "stripped_oak_log", "clay_material": "clay", "glass": "glass",
               "wood": "oak_planks", "copper": "copper_block", "iron": "iron_block", "campfire_log_lit":
               "campfire_log_lit", "campfire_log": "campfire_log", "campfire_fire": "campfire_fire",
               "clay_cauldron": "terracotta", "salt_line": "redstone_dust_line0"}
    rows_: list[tuple[str, list[tuple[str, Image.Image | None]]]] = []
    for name in list(DESIGNS) + extra:
        rel = f"mods/exile-core/src/main/resources/assets/exile_core/textures/block/{name}.png"
        key = max((k for k in compare if name.startswith(k)), key=len, default=None)
        van = jar.texture("block/" + compare[key]) if key else None
        if van is not None and key == "salt_pan_water":
            van = van.crop((0, 0, 16, 16))
        after = Image.open(ROOT / rel).convert("RGBA")
        rows_.append((name, [("vanilla", van), ("before", _head(rel)), ("after", after), ("3x3", tiled(after))]))
    sheets = [review_sheet(rows_, px=144, cols=2)]
    views = []
    for model in ("alchemy_bench", "cauldron", "clay_cauldron", "salt_pan"):
        # the cauldrons' pots are moving parts (works_sweep.py): their items still hold every box
        kind = "item" if model.endswith("cauldron") else "block"
        m = json.loads((ASSETS / f"models/{kind}/{model}.json").read_text())
        for when, load in (("before", lambda r: _head(str((ASSETS / r).relative_to(ROOT)))),
                           ("after", lambda r: Image.open(ASSETS / r).convert("RGBA"))):
            tex = {f"#{k}": load(f"textures/block/{v.split('/')[-1]}.png") for k, v in m["textures"].items()}
            views += [(f"{model} {when} S", elevation(m, tex, "south", 9)), (f"{model} {when} up",
                                                                               elevation(m, tex, "up", 9))]
    none: Image.Image | None = None
    vrows = [(views[i][0].split(" ")[0], [(" ".join(v[0].split(" ")[1:]), v[1]) for v in views[i:i + 4]] + [("", none)])
             for i in range(0, len(views), 4)]
    sheets.append(review_sheet(vrows, px=144, cols=1))
    stack(sheets).save(out)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--extra", default="", help="comma list of other block textures to show on the sheet")
    ap.add_argument("--before", default="HEAD", help="git ref for the sheet's before column")
    args = ap.parse_args()
    global BEFORE
    BEFORE = args.before
    for name, fn in DESIGNS.items():
        fn().render(RAMPS).save(OUT / f"{name}.png")
    print(f"wrote {len(DESIGNS)} textures to {OUT.relative_to(ROOT)}")
    if args.sheet:
        review(args.sheet, [e for e in args.extra.split(",") if e])
        print("sheet", args.sheet)


if __name__ == "__main__":
    main()
