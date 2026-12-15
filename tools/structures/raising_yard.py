#!/usr/bin/env python3
"""The Raising Yard, the Crane Foreman's yard at the Stormglass Erg's edge (docs/bosses/14-crane-foreman.md
§ Summon and arena, #3000).

Writes mods/exile-frontier/src/main/resources/data/exile_frontier/structure/raising_yard.nbt. In blocks from the yard's
middle, +x east toward the Foreman's bay, +z south (the plan's frame; the jigsaw may turn it, and ForemanYard reads the
turn from the tally board's facing):

- the yard: 57 by 57 (x and z from -28 to 28, so the board and the bay have a middle column; the plan says 56), sunk
  16 into the dunes and open to the sky, walled in yard stone (Foundry stone: unbreakable without a beyond-tier tool,
  blast-proof), its floor yard stone under one layer of sand;
- the gantry rails: a bronze rail along the top of the north and the south wall (Dissonant's Rail Grab);
- the west stair: a trench 3 wide cut through the west wall south of the middle, sixteen steps down from the land;
- the tally board: on the floor against the west wall's middle, facing the yard; the work order is hung on it;
- the bay: the Foreman's, in the east wall behind a hangar's Cast Lock, with two girder racks.

The girder stacks and the tower frames are not in the template: ForemanYard raises them as FightBlocks when the work
order is hung and gives the floor back when the fight ends. ForemanYard.java mirrors these figures; change both
together. Placed by the jigsaw structure exile_frontier:raising_yard with its walls' tops level with the land. Run
with --check to compare the file on disk without writing.
"""
from __future__ import annotations

import argparse
import gzip
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(HERE))
from nbt_write import dump, template  # noqa: E402

OUT = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/structure/raising_yard.nbt"

HALF = 28                        # the yard's floor runs from -HALF to HALF
WALL_AT = HALF + 1               # the walls' column
FLOOR = 2                        # the first air layer: plate under one layer of sand
DEEP = 16                        # how far the yard is sunk
LAND = FLOOR + DEEP              # the first air layer over the land: the rim
STAIR_Z = (3, 4, 5)              # the west stair's three columns
BAY_LONG, BAY_HALF, BAY_HIGH = 12, 6, 9
DOOR_HALF, DOOR_HIGH = 4, 8
WEST = WALL_AT + DEEP + 2        # template blocks west of the middle (the stair and its head)
EAST = WALL_AT + BAY_LONG + 1
SIZE = (WEST + EAST + 1, LAND + 3, 2 * WALL_AT + 1)

AIR = "minecraft:air"
PLATE, WALL, DECK = "exile_frontier:foundry_stone", "exile_frontier:foundry_bricks", "exile_frontier:polished_foundry_stone"
STEP = "exile_frontier:polished_foundry_stone_stairs"
SAND = "minecraft:sand"
BRONZE, LOCK, BOARD = "exile_frontier:bellbronze_block", "exile_frontier:hangar_lock", "exile_frontier:tally_board"
LAMP = "minecraft:waxed_copper_bulb"

Cells = dict[tuple[int, int, int], tuple[str, dict[str, str]]]


def blocks() -> Cells:
    out: Cells = {}

    def put(x: int, y: int, z: int, name: str, props: dict[str, str] | None = None) -> None:
        if 0 <= x + WEST < SIZE[0] and 0 <= y < SIZE[1] and 0 <= z + WALL_AT < SIZE[2]:
            out[(x + WEST, y, z + WALL_AT)] = (name, props or {})

    # The pit: plate, one layer of sand, air to above the land; walls to the land's level.
    for x in range(-WALL_AT, WALL_AT + 1):
        for z in range(-WALL_AT, WALL_AT + 1):
            edge = abs(x) == WALL_AT or abs(z) == WALL_AT
            for y in range(0, SIZE[1]):
                if y >= LAND:
                    put(x, y, z, AIR)
                elif edge:
                    put(x, y, z, DECK if y == LAND - 1 else WALL)
                elif y == 0:
                    put(x, y, z, PLATE)
                elif y == 1:
                    put(x, y, z, SAND)
                else:
                    put(x, y, z, AIR)
    # The gantry rails along the north and south walls' tops.
    for x in range(-WALL_AT, WALL_AT + 1):
        put(x, LAND, -WALL_AT, BRONZE)
        put(x, LAND, WALL_AT, BRONZE)
    # The west stair: a trench through the wall, sixteen steps up to the land, walled either side.
    for k in range(0, DEEP + 2):
        x = -WALL_AT - k
        top = min(FLOOR - 1 + k, LAND - 1)       # the trench's floor block at this column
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
    # The tally board, against the west wall's middle, facing the yard.
    put(-HALF, FLOOR, 0, BOARD, {"facing": "east"})
    # The Foreman's bay behind its Cast Lock.
    for x in range(WALL_AT, WALL_AT + BAY_LONG + 2):
        for z in range(-BAY_HALF - 1, BAY_HALF + 2):
            for y in range(FLOOR - 1, FLOOR + BAY_HIGH + 1):
                if x == WALL_AT:
                    continue
                shell = x == WALL_AT + BAY_LONG + 1 or abs(z) == BAY_HALF + 1 or y in (FLOOR - 1, FLOOR + BAY_HIGH)
                put(x, y, z, (PLATE if y == FLOOR - 1 else WALL) if shell else AIR)
    for z in range(-DOOR_HALF, DOOR_HALF + 1):
        for y in range(FLOOR, FLOOR + DOOR_HIGH):
            put(WALL_AT, y, z, LOCK)
    for z in (-BAY_HALF, BAY_HALF):
        for x in range(WALL_AT + 3, WALL_AT + BAY_LONG - 1):
            for y in range(FLOOR, FLOOR + 2):
                put(x, y, z, BRONZE)
    put(WALL_AT + BAY_LONG // 2, FLOOR + BAY_HIGH, 0, LAMP, {"lit": "true", "powered": "false"})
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
