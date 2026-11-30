#!/usr/bin/env python3
"""Factory buildings (#713, docs/factory-buildings.md), drawn by pixel_style's rules on palette.json ramps.

Act 9 by the building's role (non-locality, Prometheum); iron for the housing and the room's walls, brass for the
ports' mechanism. One visual language for the five port roles, so a role reads at a glance from any face:
- items pass through a square grated hatch, fluids through a round flanged socket, power through a copper terminal;
- 'in' ports carry four brass chevrons on the frame pointing inward, 'out' ports pointing outward.
The controller wears a Prometheum window: dark while idle, lit once the hall has formed and its room is linked.

    python3 tools/textures/factory.py                  # write the textures
    python3 tools/textures/factory.py --sheet <png>    # also a sheet: each at 8x and tiled 3x3
    python3 tools/textures/factory.py --check          # exit 1 if any output is stale
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from pixel_style import N, Canvas, bevel, clumps, grid, streaks  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/block"
RAMPS: dict[str, list[str]] = json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"]
YY, XX = np.mgrid[0:N, 0:N]
Mask = np.ndarray


def box(x0: int, y0: int, x1: int, y1: int) -> Mask:
    """Pixels with x0 <= x < x1 and y0 <= y < y1."""
    return (XX >= x0) & (XX < x1) & (YY >= y0) & (YY < y1)


def rivet(c: Canvas, x: int, y: int, mat: str = "iron") -> None:
    c.mat[y, x], c.idx[y, x] = mat, 5
    c.idx[(y + 1) % N, (x + 1) % N] = 1


def plate(seed: int, mat: str = "iron") -> Canvas:
    """A cast housing plate: drawn grain, framed 1 px, lit from the top-left, a rivet in each corner."""
    c = Canvas(mat, 3)
    c.set(np.ones((N, N), bool), streaks(seed, 1, [2, 3, 4], [1, 4, 2], run=(3, 8)))
    label = np.where(box(0, 0, N - 1, N - 1), 1, 0)
    bevel(c, label, top=+1, left=+1, bottom=-1, right=-1, lo=1, hi=5)
    c.set(~box(0, 0, N - 1, N - 1), 0)
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        rivet(c, x, y, mat)
    return c


def flange(c: Canvas, ring: Mask, lo: int = 2, hi: int = 5) -> None:
    """A brass ring lit from the top-left: its top-left half bright, bottom-right half in shadow."""
    lit = (XX + YY) < 15
    c.mat[ring] = "brass"
    c.idx[ring & lit], c.idx[ring & ~lit] = hi, lo


# ---------------------------------------------------------------- the room's wall

def factory_wall() -> Canvas:
    """The room's unbreakable wall: iron panels on a 8 px grid, riveted at their corners."""
    c = Canvas("iron", 3)
    label, joint = grid(8)
    c.set(~joint, clumps(9101, [2, 3, 4], [2, 5, 2]))
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=1, hi=5)
    c.set(joint, 0)
    for x in (1, 9):
        for y in (1, 9):
            rivet(c, x, y)
    return c


# ---------------------------------------------------------------- controller

def controller_side() -> Canvas:
    c = plate(9201)
    band = box(1, 6, N - 1, 9)  # a brass trim band at mid height
    flange(c, band & (YY == 6), 4, 5)
    flange(c, band & (YY > 6), 2, 3)
    c.idx[band & (YY == 8)] = 1
    return c


def controller_top() -> Canvas:
    c = plate(9301)
    vent = box(4, 4, 12, 12)
    c.set(vent, 1)
    c.set(vent & (YY % 2 == 0), 3)  # louvres
    c.set(vent & (YY % 2 == 0) & (XX == 4), 4)
    flange(c, box(3, 3, 13, 13) & ~vent)
    return c


def controller_front(formed: bool) -> Canvas:
    c = plate(9401 + formed)
    window = box(4, 3, 12, 10)
    flange(c, box(3, 2, 13, 11) & ~window)
    c.mat[window] = "prometheum"
    if formed:  # the linked room's light through the glass, in clumps, not a gradient
        c.set(window, clumps(9404, [3, 4, 5, 6], [1, 3, 3, 1], grain=2))
    else:
        c.set(window, np.where(clumps(9403, [0, 1], [3, 1]) == 1, 1, 0))
    c.idx[4, 4] = c.idx[4, 5] = 6 if formed else 2  # glint
    dial = box(6, 12, 10, 14)  # a brass dial under the window, its needle set by state
    flange(c, dial)
    c.mat[12, 8 if formed else 7], c.idx[12, 8 if formed else 7] = "iron", 0
    return c


# ---------------------------------------------------------------- ports

CHEVRON_IN = [(0, 0), (1, 1), (2, 0)]  # a 3 px 'v' pointing down: toward the centre from the top edge


def chevrons(c: Canvas, inward: bool) -> None:
    """Four brass chevrons, one per edge, pointing toward the centre (in) or away from it (out)."""
    for dx, dy in CHEVRON_IN:
        y = (1 + dy) if inward else (2 - dy)
        for (px, py) in ((6 + dx, y), (6 + dx, N - 1 - y), (y, 6 + dx), (N - 1 - y, 6 + dx)):
            c.mat[py, px], c.idx[py, px] = "brass", 5


def item_hatch(c: Canvas) -> None:
    hole = box(5, 5, 11, 11)
    flange(c, box(4, 4, 12, 12) & ~hole)
    c.set(hole, 0, "iron")
    c.set(hole & (XX % 2 == 1), 2)  # grate bars


def fluid_socket(c: Canvas) -> None:
    r = np.hypot(XX - 7.5, YY - 7.5)
    flange(c, (r < 4.4) & (r >= 3.0))
    c.set(r < 3.0, 1, "glass")
    c.set((r < 3.0) & ((XX + YY) < 14), 2, "glass")  # the fluid's surface catching light


def power_terminal(c: Canvas) -> None:
    r = np.hypot(XX - 7.5, YY - 7.5)
    flange(c, (r < 4.6) & (r >= 3.6))
    c.set(r < 3.6, 2, "copper")
    c.set((r < 2.6) & (r >= 1.6), 4, "copper")  # the coil's turn
    c.set((r < 3.6) & ((XX + YY) > 16), 1, "copper")
    c.set(r < 1.0, 5, "copper")  # the stud


def port(face: Callable[[Canvas], None], inward: bool | None, seed: int) -> Callable[[], Canvas]:
    def draw() -> Canvas:
        c = plate(seed)
        face(c)
        if inward is not None:
            chevrons(c, inward)
        return c
    return draw


DESIGNS: dict[str, Callable[[], Canvas]] = {
    "factory_wall": factory_wall,
    "factory_controller_side": controller_side, "factory_controller_top": controller_top,
    "factory_controller_front": lambda: controller_front(False),
    "factory_controller_front_formed": lambda: controller_front(True),
    "factory_port_item_in": port(item_hatch, True, 9501), "factory_port_item_out": port(item_hatch, False, 9502),
    "factory_port_fluid_in": port(fluid_socket, True, 9503), "factory_port_fluid_out": port(fluid_socket, False, 9504),
    "factory_port_power": port(power_terminal, None, 9505),
}


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return buf.getvalue()


def sheet(imgs: dict[str, Image.Image], path: Path) -> None:
    out = Image.new("RGBA", (2 * 290 + 8, (len(imgs) + 1) // 2 * 152 + 8), (46, 40, 34, 255))
    for j, im in enumerate(imgs.values()):
        x, y = 8 + (j % 2) * 290, 8 + (j // 2) * 152
        out.paste(im.resize((128, 128), Image.NEAREST), (x, y))
        tile = Image.new("RGBA", (48, 48))
        for k in range(9):
            tile.paste(im, (k % 3 * 16, k // 3 * 16))
        out.paste(tile.resize((144, 144), Image.NEAREST), (x + 136, y))
    out.save(path)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    imgs = {name: fn().render(RAMPS) for name, fn in DESIGNS.items()}
    if args.check:
        stale = [n for n, im in imgs.items()
                 if not (OUT / f"{n}.png").exists() or (OUT / f"{n}.png").read_bytes() != png(im)]
        if stale:
            sys.exit(f"{len(stale)} stale, e.g. {stale[0]}")
    else:
        for name, im in imgs.items():
            (OUT / f"{name}.png").write_bytes(png(im))
    if args.sheet:
        sheet(imgs, args.sheet)
    print("factory textures up to date" if args.check else f"wrote {len(imgs)} factory textures")


if __name__ == "__main__":
    main()
