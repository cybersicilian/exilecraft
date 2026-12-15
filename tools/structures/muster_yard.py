#!/usr/bin/env python3
"""The Muster Yard, the Concord Engine's yard (docs/bosses/25-concord-engine.md § Summon and arena, #2074).

Writes mods/exile-frontier/src/main/resources/data/exile_frontier/structure/muster_yard.nbt. In blocks from the
cradle's middle, +x east straight ahead of the muster dais, +z south (the jigsaw may turn it; ConcordYard reads the
turn from the dais's facing):

- the yard: round, 36 to its wall, sunk 12 into the land and open to the sky, walled in yard stone (Foundry stone:
  unbreakable without a beyond-tier tool, blast-proof), its floor plate under one layer that says whose ground it is;
- the cradle: a bronze ring 11 across in the middle, flush with the floor;
- the three thirds, each an engine's own ground with its bay in the wall at its middle:
  the spoil third straight ahead of the dais (east): loose spoil over the plate, three bait hooks on posts;
  the work third to the dais's right (south-west): sand, girder stacks and two gantry frames;
  the flight third to its left (north-west): stepped stone galleries rising to the wall, heat vents and the beacon mast;
- the muster dais: on the floor against the west wall, facing the yard; the three couplings are set into it;
- the west stair: a trench 3 wide through the west wall south of the dais, twelve steps down from the land.

ConcordYard.java mirrors these figures (HALF, DEEP, the dais's distance, the template's middle and floor layer);
change both together. Placed by the jigsaw structure exile_frontier:muster_yard with its wall's top level with the
land. Run with --check to compare the file on disk without writing.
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

OUT = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/structure/muster_yard.nbt"

HALF = 36                        # the floor's radius (ConcordYard.HALF)
MARGIN = 14                      # template blocks past the floor: the wall, the bays, the stair
MIDDLE = HALF + MARGIN           # the cradle's middle in the template (ConcordYard.MIDDLE)
FLOOR = 2                        # the first air layer (ConcordYard.FLOOR): plate, one ground layer, then air
DEEP = 12                        # how far the yard is sunk (ConcordYard.DEEP)
LAND = FLOOR + DEEP              # the first air layer over the land
DAIS = HALF - 1                  # the dais's distance from the middle (ConcordYard.DAIS)
CRADLE = 5.5                     # the cradle ring's radius
BAY_LONG, BAY_HALF, BAY_HIGH = 10, 5, 9
STAIR_Z = (3, 4, 5)
SIZE = (2 * MIDDLE + 1, LAND + 3, 2 * MIDDLE + 1)
THIRDS = {"spoil": 0.0, "work": 120.0, "flight": -120.0}   # degrees clockwise from east to each third's middle

AIR = "minecraft:air"
PLATE, WALL, DECK = "exile_frontier:foundry_stone", "exile_frontier:foundry_bricks", "exile_frontier:polished_foundry_stone"
STEP = "exile_frontier:polished_foundry_stone_stairs"
SPOIL, SAND = "minecraft:coarse_dirt", "minecraft:sand"
BRONZE, DAIS_BLOCK = "exile_frontier:bellbronze_block", "exile_frontier:muster_dais"
CHAIN, LAMP, VENT = "minecraft:chain", "minecraft:waxed_copper_bulb", "minecraft:waxed_copper_grate"

Cells = dict[tuple[int, int, int], tuple[str, dict[str, str]]]


def bearing(x: float, z: float) -> float:
    """Degrees clockwise (from above) from east to (x, z), -180 to 180: +z is south, the dais's right hand."""
    return math.degrees(math.atan2(z, x))


def third(x: float, z: float) -> str:
    b = bearing(x, z)
    return "spoil" if abs(b) <= 60.0 else "work" if b > 0.0 else "flight"


def along(name: str, out: float) -> tuple[int, int]:
    a = math.radians(THIRDS[name])
    return round(math.cos(a) * out), round(math.sin(a) * out)


def blocks() -> Cells:
    out: Cells = {}

    def put(x: int, y: int, z: int, name: str, props: dict[str, str] | None = None) -> None:
        if 0 <= x + MIDDLE < SIZE[0] and 0 <= y < SIZE[1] and 0 <= z + MIDDLE < SIZE[2]:
            out[(x + MIDDLE, y, z + MIDDLE)] = (name, props or {})

    # The pit: plate, one ground layer by third, air to above the land; a wall two thick to the land's level.
    for x in range(-MIDDLE, MIDDLE + 1):
        for z in range(-MIDDLE, MIDDLE + 1):
            r = math.hypot(x, z)
            if r > HALF + 2.5:
                continue
            wall = r > HALF + 0.5
            ground = {"spoil": SPOIL, "work": SAND, "flight": DECK}[third(x, z)]
            # the flight third's galleries: a step up every 3 blocks from 21 out
            rise = max(0, int((r - 21.0) // 3.0)) if third(x, z) == "flight" and not wall else 0
            for y in range(0, SIZE[1]):
                if y >= LAND:
                    put(x, y, z, AIR)
                elif wall:
                    put(x, y, z, DECK if y == LAND - 1 else WALL)
                elif y == 0:
                    put(x, y, z, PLATE)
                elif y == 1:
                    put(x, y, z, BRONZE if abs(r - CRADLE) <= 0.5 else ground)
                elif y < FLOOR + rise:
                    put(x, y, z, DECK)
                else:
                    put(x, y, z, AIR)
    # The three bays, each in the wall at the middle of its third: a hall the engine wakes in, open to the yard.
    for name, deg in THIRDS.items():
        a = math.radians(deg)
        fx, fz = math.cos(a), math.sin(a)
        for x in range(-MIDDLE, MIDDLE + 1):
            for z in range(-MIDDLE, MIDDLE + 1):
                fore, side = x * fx + z * fz, -x * fz + z * fx
                if not (HALF - 1.0 < fore <= HALF + BAY_LONG + 1.5 and abs(side) <= BAY_HALF + 1.5):
                    continue
                if math.hypot(x, z) <= HALF + 0.5:
                    continue                       # the floor before the bay's mouth stays the yard's
                inside = fore <= HALF + BAY_LONG + 0.5 and abs(side) <= BAY_HALF + 0.5
                for y in range(FLOOR - 1, FLOOR + BAY_HIGH + 1):
                    if y == FLOOR - 1:
                        put(x, y, z, PLATE)
                    elif inside and y < FLOOR + BAY_HIGH:
                        put(x, y, z, AIR)
                    else:
                        put(x, y, z, WALL)
        lx, lz = along(name, HALF + BAY_LONG // 2)
        put(lx, FLOOR + BAY_HIGH, lz, LAMP, {"lit": "true", "powered": "false"})
    # The spoil third's bait hooks: three posts with a chain off each.
    for deg in (-30.0, 0.0, 30.0):
        a = math.radians(deg)
        x, z = round(math.cos(a) * 16), round(math.sin(a) * 16)
        for y in range(FLOOR, FLOOR + 4):
            put(x, y, z, BRONZE)
        put(x + 1, FLOOR + 3, z, BRONZE)
        put(x + 1, FLOOR + 2, z, CHAIN, {"axis": "y", "waterlogged": "false"})
    # The work third's girder stacks and gantry frames.
    for d, o in ((100.0, 14), (125.0, 24), (145.0, 16)):
        a = math.radians(d)
        x, z = round(math.cos(a) * o), round(math.sin(a) * o)
        for dx in range(0, 3):
            for y in range(FLOOR, FLOOR + 2):
                put(x + dx, y, z, BRONZE)
    for d, o in ((110.0, 26), (135.0, 27)):
        a = math.radians(d)
        x, z = round(math.cos(a) * o), round(math.sin(a) * o)
        for y in range(FLOOR, FLOOR + 7):
            put(x, y, z, BRONZE)
            put(x + 4, y, z, BRONZE)
        for dx in range(0, 5):
            put(x + dx, FLOOR + 6, z, BRONZE)
    # The flight third's heat vents and its beacon mast.
    for d, o in ((-100.0, 12), (-125.0, 17), (-145.0, 12)):
        a = math.radians(d)
        x, z = round(math.cos(a) * o), round(math.sin(a) * o)
        put(x, 1, z, VENT, {"waterlogged": "false"})
    mx, mz = along("flight", 20)
    for y in range(1, FLOOR + 18):
        put(mx, y, mz, BRONZE)
    put(mx, FLOOR + 18, mz, LAMP, {"lit": "true", "powered": "false"})
    # The west stair: a trench through the wall south of the dais, twelve steps up to the land.
    start = HALF
    for k in range(0, DEEP + 2):
        x = -start - k
        top = min(FLOOR - 1 + k, LAND - 1)
        for z in range(STAIR_Z[0] - 1, STAIR_Z[-1] + 2):
            side = z not in STAIR_Z
            for y in range(0, SIZE[1]):
                if y >= LAND:
                    put(x, y, z, AIR)
                elif side:
                    if k > 0:
                        put(x, y, z, WALL)
                elif y > top:
                    put(x, y, z, AIR)
                elif y == top and 0 < k <= DEEP:
                    put(x, y, z, STEP, {"facing": "west", "half": "bottom", "shape": "straight", "waterlogged": "false"})
                elif y == top and k > DEEP:
                    put(x, y, z, DECK)
                elif k > 0:
                    put(x, y, z, WALL)
    # The muster dais, against the west wall, facing the yard.
    put(-DAIS, FLOOR - 1, 0, DECK)
    put(-DAIS, FLOOR, 0, DAIS_BLOCK, {"facing": "east", "set": "0"})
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
