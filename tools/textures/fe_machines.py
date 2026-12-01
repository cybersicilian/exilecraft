#!/usr/bin/env python3
"""Two Act 7 FE machines, drawn by pixel_style's vanilla rules on palette.json ramps with oritech_blocks' metal
helpers (plate, bands, rivet), so they sit with the steel family the laser grid and Oritech already use.

- Node pressurizer (`jd_resource_nodes:node_pressurizer`, #1222): a riveted steel pressure housing. Each side is the
  vessel between a cap band and a base band, with a copper pipe stub on a bolted steel flange (the nozzle it pushes
  into the node beside it; it works on every face, so every side has one). The top is a bolted lid round a pressure
  gauge: a brass bezel, a white dial with ticks and its needle in the red; the bottom a cross-ribbed foot plate.
- Grid interface (`manifold:grid_interface`, #1260): a transformer, where the FE network meets the engine's grid.
  The sides are two copper coils wound on a laminated nickel core (yoke above and below, centre limb between), each
  coil bound with a plastic band; the top is the terminal face, two plastic bushings with stacked sheds round copper
  studs, joined by nothing (input and output stay apart); the bottom a riveted steel base.
- Breaker (`exile_core:breaker`, #1117): a riveted steel box. The front is a sunk panel with a dark slot and a
  plastic handle in it, up when closed and down when tripped, under a sight window that shows green when it passes
  current and red when it has tripped; the top (line) and bottom (load) each carry one terminal bushing.

    python3 tools/textures/fe_machines.py                # write the textures
    python3 tools/textures/fe_machines.py --sheet <png>  # also a review sheet: 8x, 3x3 tiled, the block beside vanilla
    python3 tools/textures/fe_machines.py --check        # exit 1 if any texture is stale

Deterministic. Run from the repository root.
"""
from __future__ import annotations

import argparse
import io
import json
import os
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(__file__))
from pixel_style import N, Canvas, clumps, streaks  # noqa: E402
from oritech_blocks import XX, YY, bands, inset_panel, plate, rivet  # noqa: E402

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
NODES = ROOT / "mods/resource-nodes/src/main/resources/assets/jd_resource_nodes/textures/block"
MANIFOLD = ROOT / "mods/manifold/src/main/resources/assets/manifold/textures/block"
CORE = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/block"
Mask = np.ndarray


def dist(cx: float, cy: float) -> np.ndarray:
    return np.hypot(XX - cx, YY - cy)


def lit_ring(c: Canvas, ring: Mask, mat: str, cx: float, cy: float, lo: int, mid: int, hi: int,
             sunk: bool = False) -> None:
    """A round raised rim lit from the top-left: the top-left arc `hi`, the bottom-right arc `lo`, the sides `mid`.
    `sunk` swaps them (a bore's inner wall catches light on its far, bottom-right side)."""
    toward = (cx - XX) + (cy - YY)  # > 0 on the top-left of the centre
    a, b = (lo, hi) if sunk else (hi, lo)
    c.mat[ring] = mat
    c.idx[ring] = mid
    c.idx[ring & (toward > 1.0)] = a
    c.idx[ring & (toward < -1.0)] = b


Legend = dict[str, tuple[str, int]]


def decal(c: Canvas, art: list[str], x0: int, y0: int, legend: Legend) -> None:
    """Hand-drawn ASCII art placed at (x0, y0); each character a (material, shade), '.' left alone."""
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            if ch != ".":
                c.mat[y0 + dy, x0 + dx], c.idx[y0 + dy, x0 + dx] = legend[ch]


# ---------------------------------------------------------------- node pressurizer

def housing(seed: int) -> Canvas:
    """The pressure vessel's side: a deep cap band, the body, a base band; steel, lit top-left, riveted bands."""
    label, seam = bands([3, 11, 2])
    c = plate("steel", label, seam, streaks(seed, 0, [3, 4, 5], [2, 6, 2], run=(3, 7)))
    c.shift(label == 2, -1, 2, 6)  # the body sits a shade behind the bands that hoop it
    for x in (2, 7, 12):
        rivet(c, x, 0)
        rivet(c, x, 14)
    return c


# A bolted steel flange round a copper pipe stub (the nozzle into the node), lit from the top-left.
NOZZLE = [
    "...oooo...",
    ".ooHHhhoo.",
    ".obhmmmbo.",
    "oHhsCCmmso",
    "oHmCxxkmdo",
    "ohmcxykmdo",
    "ohmmkkmmdo",
    ".obmmmmbo.",
    ".oosdddoo.",
    "...oooo...",
]
NOZZLE_KEY: Legend = {
    "o": ("steel", 1), "H": ("steel", 6), "h": ("steel", 5), "m": ("steel", 4), "d": ("steel", 3),
    "b": ("steel", 6), "s": ("steel", 2),
    "C": ("copper", 5), "c": ("copper", 4), "k": ("copper", 2), "x": ("copper", 0), "y": ("copper", 1),
}

# A pressure gauge: brass bezel, a bone dial with ticks, a red zone at the top right and the needle up against it.
GAUGE = [
    "...oooo...",
    ".ooBBBboo.",
    ".oBwtwrbo.",
    "oBgwwwnrdo",
    "oBtwwnwwdo",
    "obwwpwwtdo",
    "obwvwwwvdo",
    ".obvvvvdo.",
    ".ooddddoo.",
    "...oooo...",
]
GAUGE_KEY: Legend = {
    "o": ("steel", 1), "B": ("brass", 6), "b": ("brass", 4), "d": ("brass", 2),
    "g": ("bone", 5), "w": ("bone", 4), "v": ("bone", 3), "t": ("bone", 1),
    "r": ("prometheum", 3), "n": ("ink", 1), "p": ("brass", 5),
}


def node_pressurizer_side() -> Canvas:
    c = housing(1301)
    decal(c, NOZZLE, 3, 3, NOZZLE_KEY)
    return c


def node_pressurizer_top() -> Canvas:
    label, seam = inset_panel(1)
    c = plate("steel", label, seam, clumps(1311, [3, 4, 5], [2, 6, 2], grain=2), sink=label == 2)
    for x, y in ((1, 1), (12, 1), (1, 12), (12, 12)):
        rivet(c, x, y)
    decal(c, GAUGE, 3, 3, GAUGE_KEY)
    return c


def node_pressurizer_bottom() -> Canvas:
    label, seam = bands([8, 8], [[7], [7]])
    c = plate("steel", label, seam, clumps(1321, [3, 4, 5], [2, 6, 2], grain=2))
    c.shift(label > 0, -1, 2, 6)
    for x, y in ((2, 2), (11, 2), (2, 11), (11, 11)):
        rivet(c, x, y)
    return c


# ---------------------------------------------------------------- grid interface (transformer)

CORE_ROWS = (0, 1, 2, 13, 14, 15)


def grid_interface_side() -> Canvas:
    c = Canvas("nickel", 3)
    yoke = np.isin(YY, CORE_ROWS)
    limb = (XX >= 7) & (XX <= 8) & ~yoke
    core = yoke | limb
    # laminations: the core is a stack of thin sheets, every other row a step down
    c.set(core, clumps(1401, [3, 4], [5, 5], grain=1))
    c.shift(yoke & (YY % 2 == 1), -1, 1, 6)
    c.shift(limb & (XX == 8), -1, 1, 6)
    c.idx[YY == 0] = np.minimum(c.idx[YY == 0] + 2, 6)  # the yoke's top edge catches the light
    c.idx[(YY == 2) | (YY == 15)] = 1  # and its underside is in shadow
    c.idx[limb & (XX == 7)] = 5
    # two coils, one each side of the centre limb; a turn of wire per row, each coil a lit cylinder
    for x0, x1 in ((0, 6), (9, 15)):
        coil = (XX >= x0) & (XX <= x1) & ~yoke
        across = np.array([4, 5, 5, 4, 3, 2, 1])[np.clip(XX - x0, 0, 6)] if x1 - x0 == 6 else 0
        c.set(coil, across, "copper")
        c.shift(coil & (YY % 2 == 0), -1, 1, 6)  # the groove between turns
        c.shift(coil & (YY == 3), -1, 0, 6)  # under the yoke
        tape = coil & (YY >= 7) & (YY <= 8)
        c.set(tape, np.array([3, 4, 4, 3, 3, 2, 1])[np.clip(XX - x0, 0, 6)], "plastic")
        c.idx[tape & (YY == 8)] = np.maximum(c.idx[tape & (YY == 8)] - 1, 1)
    c.idx[(XX == 15) & ~yoke] = 1  # the block's own seam
    return c


def bushing(c: Canvas, cx: float, cy: float) -> None:
    """An insulator seen from above: two plastic sheds stepping up to a copper stud, each lit from the top-left."""
    r = dist(cx, cy)
    lit_ring(c, (r < 3.7) & (r >= 2.5), "plastic", cx, cy, 1, 2, 4)
    c.set((r < 2.5) & (r >= 1.9), 2, "steel")  # the groove between the sheds, in shadow
    lit_ring(c, (r < 1.9) & (r >= 1.0), "plastic", cx, cy, 2, 3, 5)
    stud = r < 1.0
    c.set(stud, 5, "copper")
    shadow = (r >= 3.7) & (r < 4.5) & ((XX - cx) + (YY - cy) > 1.5)  # cast on the plate, bottom-right
    c.idx[shadow] = np.maximum(c.idx[shadow] - 2, 1)


def grid_interface_top() -> Canvas:
    label, seam = inset_panel(1)
    c = plate("steel", label, seam, clumps(1411, [3, 4, 5], [2, 6, 2], grain=2), sink=label == 2)
    for x, y in ((12, 1), (1, 12)):
        rivet(c, x, y)
    bushing(c, 5.0, 5.0)  # input and output, set apart on the diagonal
    bushing(c, 10.0, 10.0)
    return c


def grid_interface_bottom() -> Canvas:
    label, seam = inset_panel(2)
    c = plate("steel", label, seam, clumps(1421, [3, 4, 5], [2, 6, 2], grain=2), sink=label == 2)
    for x, y in ((1, 1), (12, 1), (1, 12), (12, 12)):
        rivet(c, x, y)
    return c


# ---------------------------------------------------------------- breaker

# The handle in its slot: a plastic grip lit from the top, its underside in shadow, a steel stem down into the slot.
HANDLE = [
    "HHHHHH",
    "hmmmmd",
    "dddddd",
    "..ss..",
]
HANDLE_KEY: Legend = {"H": ("plastic", 6), "h": ("plastic", 5), "m": ("plastic", 4), "d": ("plastic", 1),
                      "s": ("steel", 5)}


def breaker_front(tripped: bool) -> Canvas:
    label, seam = inset_panel(1)
    c = plate("steel", label, seam, clumps(1501, [3, 4, 5], [2, 6, 2], grain=2), sink=label == 2)
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        rivet(c, x, y)
    window = (XX >= 6) & (XX <= 9) & (YY >= 3) & (YY <= 4)
    c.set(window, 3, "prometheum" if tripped else "foliage")
    c.idx[window & (YY == 3) & (XX == 6)] = 6 if tripped else 5  # a glint on the glass
    c.set(((XX == 5) | (XX == 10)) & (YY >= 2) & (YY <= 5) | ((YY == 2) | (YY == 5)) & (XX >= 5) & (XX <= 10), 1, "steel")
    slot = (XX >= 7) & (XX <= 8) & (YY >= 7) & (YY <= 13)
    c.set(slot, 0, "steel")
    c.idx[slot & (XX == 8)] = 1
    if tripped:
        decal(c, HANDLE[::-1][:1] + HANDLE[:3], 5, 10, HANDLE_KEY)
    else:
        decal(c, HANDLE, 5, 7, HANDLE_KEY)
    return c


def breaker_side() -> Canvas:
    return housing(1511)


def breaker_terminal(seed: int) -> Canvas:
    label, seam = inset_panel(1)
    c = plate("steel", label, seam, clumps(seed, [3, 4, 5], [2, 6, 2], grain=2), sink=label == 2)
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        rivet(c, x, y)
    bushing(c, 7.5, 7.5)
    return c


DESIGNS: dict[str, tuple[Path, Callable[[], Canvas]]] = {
    "node_pressurizer_side": (NODES, node_pressurizer_side),
    "node_pressurizer_top": (NODES, node_pressurizer_top),
    "node_pressurizer_bottom": (NODES, node_pressurizer_bottom),
    "grid_interface_side": (MANIFOLD, grid_interface_side),
    "grid_interface_top": (MANIFOLD, grid_interface_top),
    "grid_interface_bottom": (MANIFOLD, grid_interface_bottom),
    "breaker_front": (CORE, lambda: breaker_front(False)),
    "breaker_front_tripped": (CORE, lambda: breaker_front(True)),
    "breaker_side": (CORE, breaker_side),
    "breaker_top": (CORE, lambda: breaker_terminal(1521)),
    "breaker_bottom": (CORE, lambda: breaker_terminal(1531)),
}
# name -> vanilla compare
BLOCKS = {"node_pressurizer": "block/blast_furnace", "grid_interface": "block/smithing_table", "breaker": "block/smoker"}


# ---------------------------------------------------------------- review sheet

def iso(top: Image.Image, side: Image.Image) -> Image.Image:
    """The block as the inventory draws it (tools/wiki/icons.cube), at 2x."""
    sys.path.insert(0, str(ROOT / "tools/wiki"))
    import icons  # noqa: E402

    def enc(im: Image.Image) -> bytes:
        buf = io.BytesIO()
        im.save(buf, "PNG")
        return buf.getvalue()
    t, s = icons.decode(enc(top)), icons.decode(enc(side))
    out = Image.open(io.BytesIO(icons.encode(icons.cube(t, s, s)))).convert("RGBA")
    return out.resize((128, 128), Image.NEAREST)


def sheet(made: dict[str, Image.Image], path: Path) -> None:
    from vanilla_kit import VanillaJar
    jar = VanillaJar.find()
    rows: list[list[tuple[str, Image.Image]]] = []
    for block, vanilla in BLOCKS.items():
        top, side = made[f"{block}_top"], made[f"{block}_side"]
        vtop = jar.texture(vanilla + "_top")
        vside = jar.texture(vanilla + ("_side" if block == "node_pressurizer" else "_front"))
        if block == "breaker":
            side = made["breaker_front"]
        row = [(n, made[n]) for n in made if n.startswith(block)]
        rows.append(row + [("block", iso(top, side)), ("vanilla", iso(vtop, vside))])
    w = 8 + max(len(r) for r in rows) * 152
    out = Image.new("RGBA", (w, 8 + len(rows) * 2 * 152), (46, 40, 34, 255))
    d = ImageDraw.Draw(out)
    for i, row in enumerate(rows):
        y = 8 + i * 2 * 152
        x = 8
        for name, im in row:
            big = im if im.width == 128 else im.resize((128, 128), Image.NEAREST)
            out.alpha_composite(big, (x, y))
            d.text((x, y + 130), name.replace("node_pressurizer_", "").replace("grid_interface_", "").replace("breaker_", ""),
                   fill=(220, 220, 220, 255))
            x += 152
        x = 8
        for name, im in row[:3]:  # 1x tiled 3x3 beside a 1x tile, to judge the repeat at game size
            tile = Image.new("RGBA", (48, 48))
            for k in range(9):
                tile.paste(im, (k % 3 * 16, k // 3 * 16))
            out.alpha_composite(tile.resize((96, 96), Image.NEAREST), (x, y + 152))
            out.alpha_composite(im, (x + 104, y + 152))
            x += 152
    out.save(path)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--sheet", type=Path, help="write a review sheet here")
    ap.add_argument("--check", action="store_true", help="exit 1 if any texture differs from what would be built")
    args = ap.parse_args()
    ramps = json.loads((HERE / "palette.json").read_text())["ramps"]
    made = {name: fn().render(ramps) for name, (_, fn) in DESIGNS.items()}
    stale = []
    for name, im in made.items():
        path = DESIGNS[name][0] / f"{name}.png"
        if path.exists() and np.array_equal(np.asarray(Image.open(path).convert("RGBA")), np.asarray(im)):
            continue
        stale.append(name)
        if not args.check:
            path.parent.mkdir(parents=True, exist_ok=True)
            im.save(path)
    if args.sheet:
        sheet(made, args.sheet)
    print(f"{len(made)} textures, {len(stale)} {'stale' if args.check else 'written'}")
    if args.check and stale:
        sys.exit(1)


if __name__ == "__main__":
    main()
