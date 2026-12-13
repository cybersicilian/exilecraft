#!/usr/bin/env python3
"""The Stall, the Sapper Leviathan's hangar under the Stonewood Barrens (docs/bosses/13-sapper-leviathan.md
§ Summon and arena, #2999).

Writes mods/exile-frontier/src/main/resources/data/exile_frontier/structure/leviathan_stall.nbt. In blocks from the
west wall's inner corner, +x east, +z south (the plan's frame; the jigsaw may turn it, and LeviathanStall reads the turn
from the feed chute's facing):

- the vault: 64 long (x 1 to 64), 41 wide (z 1 to 41, so the anchor and the chute have a middle column; the plan says
  40) and 18 high over the yard, walled, floored and roofed in hangar plate (Foundry stone: unbreakable without a
  beyond-tier tool, blast-proof);
- the walkway: 5 wide round the edge, its top one above the yard;
- the yard: packed spoil (coarse dirt) 2 deep inside the walkway, over plate;
- the gouge ring: a half ring cut into the floor 29 blocks from the anchor (the chain's reach before a link pops): a
  worn path across the spoil and cobbled plate across the walkway;
- the anchor: a bronze ring-bolt 3 by 3 in the east wall, its middle 3 over the yard, and the bore behind it (5 wide,
  9 high, 8 deep) that the anchor scene opens;
- the gallery: the handlers' walkway along the west wall, 6 over the yard, with a stair down at each end;
- the feed chute: in the west wall under the gallery, facing the yard; the gorging cask is rolled into it;
- the crew room: off the gallery's north end (the Pilot, the Act 9 resident, is found there once the worm falls);
- the way in: a doorway from the gallery through the west wall, shut by a hangar's Cast Lock, and a stair up to the
  land.

LeviathanStall.java mirrors these figures; change both together. Placed by the jigsaw structure
exile_frontier:leviathan_stall with its stair's head on the land. Run with --check to compare the file on disk
without writing.
"""
from __future__ import annotations

import argparse
import gzip
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(HERE))
from nbt_write import dump, template  # noqa: E402

OUT = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/structure/leviathan_stall.nbt"

LONG, WIDE, HIGH, WALK = 64, 41, 18, 5
MID = (WIDE + 1) // 2            # the middle column (z), the anchor's and the chute's
YARD = 3                         # the yard's first air layer: the worm's floor
WALK_TOP = YARD                  # the walkway's top block, one above the spoil
ROOF = YARD + HIGH               # the roof's layer
REACH = 29.0                     # the chain and the head: the gouge ring's radius from the anchor
GALLERY = YARD + 6               # the gallery's deck
BORE = 8                         # blocks of bore behind the anchor
BURIED = 5                       # blocks of land over the roof
LAND = ROOF + BURIED + 1         # the first air layer over the land: the stair's head
STAIR = LAND - GALLERY           # steps from the landing behind the lock up to the land
WEST = STAIR + 4                 # blocks of the template west of the wall (the landing and the stair)
SIZE = (WEST + LONG + 2 + BORE + 1, LAND + 4, WIDE + 2)

AIR = "minecraft:air"
PLATE, WALL, DECK = "exile_frontier:foundry_stone", "exile_frontier:foundry_bricks", "exile_frontier:polished_foundry_stone"
STEP, GOUGED = "exile_frontier:polished_foundry_stone_stairs", "exile_frontier:cobbled_foundry_stone"
SPOIL, RUT = "minecraft:coarse_dirt", "minecraft:dirt_path"
BRONZE, LOCK, CHUTE = "exile_frontier:bellbronze_block", "exile_frontier:hangar_lock", "exile_frontier:feed_chute"
LAMP, ROCK = "minecraft:waxed_copper_bulb", "minecraft:tuff"

Cells = dict[tuple[int, int, int], tuple[str, dict[str, str]]]


def yard(x: int, z: int) -> bool:
    return WALK < x <= LONG - WALK and WALK < z <= WIDE - WALK


def blocks() -> Cells:
    out: Cells = {}

    def put(x: int, y: int, z: int, name: str, props: dict[str, str] | None = None) -> None:
        if 0 <= x + WEST < SIZE[0] and 0 <= y < SIZE[1] and 0 <= z < SIZE[2]:
            out[(x + WEST, y, z)] = (name, props or {})

    # The shell and what it holds: plate under all, spoil in the yard, the walkway round it, air to the roof.
    for x in range(0, LONG + 2):
        for z in range(0, WIDE + 2):
            edge = x in (0, LONG + 1) or z in (0, WIDE + 1)
            for y in range(0, ROOF + 1):
                if edge:
                    put(x, y, z, WALL)
                elif y == 0 or y == ROOF:
                    put(x, y, z, PLATE)
                elif y < YARD:
                    put(x, y, z, SPOIL if yard(x, z) else PLATE)
                elif y == WALK_TOP and not yard(x, z):
                    put(x, y, z, DECK)
                else:
                    put(x, y, z, AIR)
            if not edge and x % 8 == 4 and z % 8 == 5:
                put(x, ROOF, z, LAMP, {"lit": "true", "powered": "false"})
    # The gouge ring, where a century of chained lunges stopped.
    for x in range(1, LONG + 1):
        for z in range(1, WIDE + 1):
            if abs(math.hypot(LONG + 1 - (x + 0.5), MID + 0.5 - (z + 0.5)) - REACH) <= 0.6:
                if yard(x, z):
                    put(x, YARD - 1, z, RUT)
                else:
                    put(x, WALK_TOP, z, GOUGED)
    # The anchor in the east wall, and the bore behind it cased in rock.
    for y in range(YARD, YARD + 9):
        for z in range(MID - 2, MID + 3):
            for x in range(LONG + 2, LONG + 2 + BORE):
                put(x, y, z, AIR)
    for x in range(LONG + 2, LONG + 2 + BORE + 1):
        for y in range(YARD - 1, YARD + 10):
            for z in range(MID - 3, MID + 4):
                inside = YARD <= y < YARD + 9 and MID - 2 <= z <= MID + 2 and x < LONG + 2 + BORE
                if not inside:
                    put(x, y, z, ROCK)
    for y in range(YARD + 2, YARD + 5):
        for z in range(MID - 1, MID + 2):
            put(LONG + 1, y, z, BRONZE)
    # The gallery along the west wall, a stair down at each end.
    for z in range(1, WIDE + 1):
        for x in range(1, WALK):
            put(x, GALLERY - 1, z, DECK)
    for z0 in (1, WIDE - 1):
        for k in range(1, GALLERY - YARD + 1):
            x, top = WALK - 1 + k, GALLERY - 1 - k
            for z in (z0, z0 + 1):
                for y in range(WALK_TOP + 1 if not yard(x, z) else YARD, top):
                    put(x, y, z, WALL)
                if top >= YARD:
                    put(x, top, z, STEP, {"facing": "west", "half": "bottom", "shape": "straight", "waterlogged": "false"})
    # The feed chute under the gallery, facing the yard.
    put(0, WALK_TOP + 1, MID, CHUTE, {"facing": "east"})
    # The way in: the Cast Lock in the west wall on the gallery, the landing behind it and the stair up to the land.
    for z in range(MID - 2, MID + 3):
        for x in range(-WEST, 0):
            k = max(0, -x - 3)                       # steps climbed by this column
            floor = GALLERY - 1 + min(k, STAIR)
            for y in range(floor - 1, floor + 6):
                wall = z in (MID - 2, MID + 2) or y == floor - 1 or y == floor + 5
                if y >= LAND and not wall:
                    put(x, y, z, AIR)
                elif wall and y < LAND:
                    put(x, y, z, WALL)
                elif y == floor and 0 < k <= STAIR:
                    put(x, y, z, STEP, {"facing": "west", "half": "bottom", "shape": "straight", "waterlogged": "false"})
                elif y == floor:
                    put(x, y, z, DECK)
                elif y < LAND:
                    put(x, y, z, AIR)
    for y in range(GALLERY, GALLERY + 3):
        for z in range(MID - 1, MID + 2):
            put(0, y, z, LOCK)
    # The crew room off the gallery's north end.
    for x in range(-8, 0):
        for z in range(2, 10):
            for y in range(GALLERY - 1, GALLERY + 5):
                shell = x == -8 or z in (2, 9) or y in (GALLERY - 1, GALLERY + 4)
                put(x, y, z, WALL if shell else AIR)
    for y in range(GALLERY, GALLERY + 2):
        put(0, y, 5, AIR)
        put(0, y, 6, AIR)
    put(-4, GALLERY + 4, 6, LAMP, {"lit": "true", "powered": "false"})
    return out


def build(cells: Cells) -> bytes:
    placed = [(pos, name, props) for pos, (name, props) in sorted(cells.items())]
    return gzip.compress(dump(template(SIZE, placed)), compresslevel=6, mtime=0)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="compare with the file on disk, write nothing")
    args = parser.parse_args()
    cells = blocks()
    data = build(cells)
    if args.check:
        same = OUT.exists() and gzip.decompress(OUT.read_bytes()) == gzip.decompress(data)
        print(f"{OUT.relative_to(ROOT)}: {'up to date' if same else 'out of date'}")
        return 0 if same else 1
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_bytes(data)
    print(f"wrote {OUT.relative_to(ROOT)}: {SIZE[0]}x{SIZE[1]}x{SIZE[2]}, {len(cells)} blocks, land layer {LAND}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
