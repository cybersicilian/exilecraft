#!/usr/bin/env python3
"""The Ledger's recipe pages' sprites (#1758): what is drawn in pen between the things on a page, and a slip's margin marks.

- ledger/recipe/arrow, arrow_full: the arrow from what goes in to what comes out, dry and inked over as it fills.
- flame, flame_full: a fire, drawn and burning; plus, shapeless: "and", and "in any arrangement".
- slot, slot_large: a place for a thing, pressed into the paper; catalyst: the ring on a thing that is not used up.
- making, using: what makes a thing (arrow in), what it makes (arrow out).
- fill, fill_off: lay it out; way, way_on: the way to make it; plan: put it on the Plan.
- resourcepacks/ledger_paper (Core's built-in pack, above every mod): JEI's slots, arrow, flame and plus, which other
  mods' recipes are drawn with, are the same ones.

    python3 tools/gui/recipe_sprites.py [--check]
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image, ImageChops

sys.path.insert(0, str(Path(__file__).resolve().parent))
from ledger_sprites import OUT, PEN, Sheet, drawn  # noqa: E402

JEI = OUT.parents[4] / "resourcepacks/ledger_paper/assets/jei/textures/gui/sprites"

DRY = {"#": ("leather", 3, 150), "-": ("leather", 4, 110)}
WET = {"#": ("leather", 0, 240), "-": ("leather", 1, 220)}
COLD = {"#": ("leather", 2, 170), "+": ("leather", 4, 90), "-": ("leather", 4, 60)}
LIT = {"#": ("ember", 1, 255), "+": ("ember", 3, 255), "-": ("ember", 5, 255)}

ARROW = """
........................
........................
........................
..............##........
...............##.......
................##......
.................##.....
..................##....
..-####################.
..---#################..
..................##....
.................##.....
................##......
...............##.......
..............##........
........................
........................
"""
FLAME = """
..............
......#.......
......##......
.....#+#......
.....#++#..#..
..#.#++++#.##.
..###+++++#+#.
..#+++--++++#.
..#++----++#..
..#++-----+#..
...#+----+#...
...##+--+##...
.....####.....
..............
"""
PLUS = """
.............
.............
......#......
......##.....
.....##......
.....##......
..##########.
.##########..
......##.....
......##.....
.....##......
......#......
.............
"""
SHAPELESS = """
##.....##
.##...##.
..##.##..
...###...
..##.##..
.##...##.
##.....##
.........
"""
CATALYST = """
..##..
.#..#.
#....#
#....#
.#..#.
..##..
"""
MAKING = """
...............
..........###..
.........#...#.
.#.......#...#.
.##......#####.
.###.....#+++#.
.#####...#+++#.
..######.#+++#.
.#####...#+++#.
.###.....#+++#.
.##......#####.
.#.............
...............
...............
...............
"""
USING = """
...............
..###..........
.#...#.........
.#...#....#....
.#####....##...
.#+++#....###..
.#+++#..#####..
.#+++#.#######.
.#+++#..#####..
.#+++#....###..
.#####....##...
..........#....
...............
...............
...............
"""
FILL = """
#########
#..#..#.#
#..#..#.#
#########
#..#+++.#
#..+++++#
######+##
......+..
......+..
"""
WAY = """
....#....
....#....
...###...
#########
.#.....#.
..#...#..
.#.....#.
.##...##.
##.....##
"""
WAY_ON = """
....#....
....#....
...###...
#########
.#######.
..#####..
.#######.
.##...##.
##.....##
"""
PLAN = """
.#######.
.#.....#.
.#.##.+#.
.#.....#.
.#.##.+#.
.#.....#.
.#.##.+#.
.#.....#.
.#######.
"""


def slot(n: int) -> Sheet:
    """A place pressed into the paper: its rim's top and left in shadow, its foot and right catching the light."""
    s = Sheet(n, n, "parchment", 4)
    x, y = s.x, s.y
    s.alpha[:] = 110
    s.paint((x == 0) | (y == 0), 1)
    s.paint((x == n - 1) | (y == n - 1), 6)
    edge = (x == 0) | (y == 0) | (x == n - 1) | (y == n - 1)
    s.alpha[edge] = 200
    s.alpha[0, n - 1] = s.alpha[n - 1, 0] = 90
    return s


OFF = {"#": ("leather", 4, 120), "+": ("leather", 4, 120)}
GO = {"#": ("leather", 1, 235), "+": ("foliage", 2, 255)}
GILT = {"#": ("gold", 2, 255)}

SPRITES = {
    "arrow": lambda: drawn(ARROW, DRY), "arrow_full": lambda: drawn(ARROW, WET), "flame": lambda: drawn(FLAME, COLD),
    "flame_full": lambda: drawn(FLAME, LIT), "plus": lambda: drawn(PLUS, PEN), "shapeless": lambda: drawn(SHAPELESS, PEN),
    "slot": lambda: slot(18), "slot_large": lambda: slot(26), "catalyst": lambda: drawn(CATALYST, {"#": ("ultramarine", 2, 255)}),
    "making": lambda: drawn(MAKING, PEN), "using": lambda: drawn(USING, PEN), "fill": lambda: drawn(FILL, GO),
    "fill_off": lambda: drawn(FILL, OFF), "way": lambda: drawn(WAY, PEN), "way_on": lambda: drawn(WAY_ON, GILT), "plan": lambda: drawn(PLAN, GO),
}


#: JEI's sprite -> ours; its arrow is two pixels narrower and one shorter, all margin.
JEI_SPRITES = {
    "slot": ("slot", None), "output_slot": ("slot_large", None), "recipe_arrow": ("arrow", (1, 0, 23, 16)),
    "recipe_arrow_filled": ("arrow_full", (1, 0, 23, 16)), "recipe_plus_sign": ("plus", None),
    "icons/flame_empty": ("flame", None), "icons/flame": ("flame_full", None),
}


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    images = {k: fn().image() for k, fn in SPRITES.items()}
    files = {OUT / f"ledger/recipe/{k}.png": img for k, img in images.items()}
    files |= {JEI / f"{k}.png": images[ours].crop(box) if box else images[ours] for k, (ours, box) in JEI_SPRITES.items()}
    for path, img in files.items():
        if check:
            if not path.exists() or ImageChops.difference(Image.open(path).convert("RGBA"), img).getbbox():
                stale.append(path.name)
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
    if stale:
        print("stale:", ", ".join(stale))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
