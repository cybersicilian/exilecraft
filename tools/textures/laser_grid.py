"""The laser grid's two blocks (#1104): the Laser Mirror and the Laser Receiver, drawn by pixel_style's vanilla rules on
palette.json ramps, with oritech_blocks' metal helpers (plate, rivet, glint), so they sit with the redrawn Oritech
family.

- Laser Mirror: a riveted steel frame round a sunken steel panel; the front (the side a beam leaves by) holds a
  polished silver pane with '/' glints (silver is the optics metal, docs/progression/material-roles.md).
- Laser Receiver: a platinum frame round a silicon wafer of photovoltaic dies on top (the face a beam lands on), steel
  bands with a glass sight slit on the sides, a plain steel inset below.

    python3 tools/textures/laser_grid.py           # write the textures
    python3 tools/textures/laser_grid.py --check   # exit 1 if any texture is stale

Deterministic. Run from the repository root.
"""
from __future__ import annotations

import argparse
import json
import os
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from pixel_style import N, Canvas, clumps, streaks  # noqa: E402
from oritech_blocks import OUT, XX, YY, bands, glint, grid_cells, inset_panel, plate, rivet  # noqa: E402

HERE = Path(__file__).resolve().parent


def frame_with_rivets(mat: str, border: int, seed: int, panel_sunk: bool = True) -> tuple[Canvas, np.ndarray]:
    label, seam = inset_panel(border)
    c = plate(mat, label, seam, clumps(seed, [3, 4, 5], [2, 6, 2], grain=2), sink=(label == 2) if panel_sunk else None)
    for x, y in ((1, 1), (N - 4, 1), (1, N - 4), (N - 4, N - 4)):
        rivet(c, x, y)
    return c, label


def laser_mirror_side() -> Canvas:
    c, _ = frame_with_rivets("steel", 2, 101)
    return c


def laser_mirror_front() -> Canvas:
    c, label = frame_with_rivets("steel", 2, 102, panel_sunk=False)
    pane = label == 2
    c.set(pane, clumps(103, [4, 5], [5, 5], grain=3), "silver")
    # a pane is lit from the top-left like any raised unit, and catches two long glints
    c.shift(pane & (YY == 3), +1, 1, 6)
    c.shift(pane & (XX == 3), +1, 1, 6)
    c.shift(pane & (YY == 11), -1, 1, 6)
    for x, y, n in ((4, 9, 5), (8, 11, 3)):
        glint(c, x, y, n)
    return c


def laser_receiver_top() -> Canvas:
    c, label = frame_with_rivets("platinum", 2, 111, panel_sunk=False)
    pane = label == 2
    dies, die_seam = grid_cells(3)
    wafer = pane & ~die_seam
    c.set(pane, 1, "silicon")
    c.set(wafer, clumps(112, [3, 4], [6, 4], grain=2), "silicon")
    c.shift(wafer & (dies > 0) & ((XX + YY) % 6 == 0), +2, 1, 6)
    return c


def laser_receiver_side() -> Canvas:
    label, seam = bands([5, 6, 5], [[11], [], [4]])
    c = plate("steel", label, seam, streaks(121, 1, [3, 4, 5], [2, 6, 2], run=(3, 8)))
    slit = (label == 2) & (YY >= 7) & (YY <= 8) & (XX >= 3) & (XX <= 12)
    c.set(slit, np.where(XX < 6, 4, 3), "glass")
    c.set(slit & (YY == 7) & (XX == 4), 5, "glass")
    for x in (1, 14):
        rivet(c, x, 6)
    return c


def laser_receiver_bottom() -> Canvas:
    c, _ = frame_with_rivets("steel", 3, 131)
    return c


DESIGNS: dict[str, Callable[[], Canvas]] = {
    "laser_mirror_side": laser_mirror_side,
    "laser_mirror_front": laser_mirror_front,
    "laser_receiver_top": laser_receiver_top,
    "laser_receiver_side": laser_receiver_side,
    "laser_receiver_bottom": laser_receiver_bottom,
}


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="exit 1 if any texture differs from what would be built")
    args = ap.parse_args()
    ramps = json.loads((HERE / "palette.json").read_text())["ramps"]
    stale = []
    for name, fn in DESIGNS.items():
        im: Image.Image = fn().render(ramps)
        path = OUT / f"{name}.png"
        if path.exists() and np.array_equal(np.asarray(Image.open(path).convert("RGBA")), np.asarray(im)):
            continue
        stale.append(name)
        if not args.check:
            im.save(path)
    print(f"{len(DESIGNS)} textures, {len(stale)} {'stale' if args.check else 'written'}")
    if args.check and stale:
        sys.exit(1)


if __name__ == "__main__":
    main()
