#!/usr/bin/env python3
"""The Eyrie, the Iron Harrier's launch shaft under the Tusk Steppe (docs/bosses/15-iron-harrier.md § Summon and arena,
#3001).

Writes mods/exile-frontier/src/main/resources/data/exile_frontier/structure/harrier_eyrie.nbt. In blocks from the
falconer's post at the deck's centre (0, 0), +x east toward the launch mast, +z south, heights over the deck (the
plan's frame; the jigsaw may turn it, and HarrierEyrie reads the turn from the post's facing):

- the shaft: 40 across and 56 deep, walled in eyrie stone (Foundry stone), its floor the plated mews deck;
- four heat vents in the deck (magma under a grate's gap: a thermal a glider climbs);
- three galleries ringing the wall at +12, +24 and +36, 3 wide, railed, an alcove every 45 degrees between the ladders;
- ladders at the four points of the compass from the deck to the rim, each shut at the top by a hatch;
- four rows of signal lamps in the wall at +30, +24, +18 and +12, sixteen to a row;
- the iris: an iron roof across the shaft's mouth, its ring of eyrie stone round it holding the hatches;
- the way in: an open stair from the land down to the third gallery on the west side (no lock: the lure is swung
  from the open deck);
- the hangar's rooms: a side tunnel off the deck to the south, shut by a hangar's Cast Lock;
- on the rim: the launch mast east of the mouth (24 high, a caged ladder, a crow's nest at 20, the beacon on top)
  and two heat stacks north and south.

HarrierEyrie.java mirrors these figures; change both together. Placed by the jigsaw structure
exile_frontier:harrier_eyrie with the iris one under the land. Run with --check to compare the file on disk without
writing.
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

OUT = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/structure/harrier_eyrie.nbt"

R = 20                           # the shaft's radius: its wall stands at 20
DEEP = 56                        # from the deck to the iris
DECK = 2                         # the deck's first air layer in the template (plate under it, a footing under that)
GALLERIES = (12, 24, 36)         # each gallery's walking level over the deck
ROWS = (30, 24, 18, 12)          # the signal lamps' rows over the deck
LAMPS = 16                       # lamps to a row
IRIS = DECK + DEEP               # the iris's layer; the land's first air is one above
IRIS_R = 17.5                    # the iris's own radius; the stone ring round it carries the hatches
VENT = 9                         # the heat vents' distance from the post, on the diagonals
MAST_X, MAST_HIGH, NEST = 26, 24, 20
STACK_Z, STACK_HIGH = 26, 5
STAIR = DEEP - GALLERIES[2] + 1  # steps from the third gallery up to the land
WEST = R + 3 + STAIR             # blocks of the template west of the post
EAST, SOUTH = MAST_X + 3, STACK_Z + 12
SIZE = (WEST + EAST + 1, IRIS + 1 + MAST_HIGH + 3, 2 * SOUTH + 1)

AIR = "minecraft:air"
STONE, PLATE, DECKING = "exile_frontier:foundry_bricks", "exile_frontier:foundry_stone", "exile_frontier:polished_foundry_stone"
RAIL, STEP = "exile_frontier:polished_foundry_stone_wall", "exile_frontier:polished_foundry_stone_stairs"
PILLAR, CAGE = "exile_frontier:foundry_pillar", "minecraft:iron_bars"
LAMP, POST, LOCK = "exile_frontier:signal_lamp", "exile_frontier:falconers_post", "exile_frontier:hangar_lock"
IRON, HATCH, LADDER, MAGMA = "minecraft:iron_block", "minecraft:iron_trapdoor", "minecraft:ladder", "minecraft:magma_block"
COMPASS = ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south"))   # dx, dz, the ladder's facing

Cells = dict[tuple[int, int, int], tuple[str, dict[str, str]]]


def ladder_cell(x: int, z: int) -> bool:
    return (abs(x), abs(z)) in ((R - 1, 0), (0, R - 1))


def blocks() -> Cells:
    out: Cells = {}

    def put(x: int, y: int, z: int, name: str, props: dict[str, str] | None = None) -> None:
        if 0 <= x + WEST < SIZE[0] and 0 <= y < SIZE[1] and 0 <= z + SOUTH < SIZE[2]:
            out[(x + WEST, y, z + SOUTH)] = (name, props or {})

    walk = {DECK + g - 1 for g in GALLERIES}
    for x in range(-R - 1, R + 2):
        for z in range(-R - 1, R + 2):
            d = math.hypot(x, z)
            if d > R + 1.5:
                continue
            for y in range(0, IRIS + 1):
                if d > R - 0.5:
                    put(x, y, z, STONE)                                   # the wall, two thick
                elif y < DECK:
                    put(x, y, z, PLATE if y == DECK - 1 else STONE)
                elif y == IRIS:
                    put(x, y, z, IRON if d <= IRIS_R else PLATE)
                elif y in walk and d > R - 3.5 and not ladder_cell(x, z):
                    put(x, y, z, DECKING)                                 # a gallery's deck
                elif y - 1 in walk and R - 3.5 < d <= R - 2.5 and x != 0 and z != 0:
                    put(x, y, z, RAIL)                                    # its rail, open at the ladders
                else:
                    put(x, y, z, AIR)
    # Alcoves (old roosts) cut two deep into the wall on the diagonals of each gallery.
    for g in GALLERIES:
        for k in range(8):
            a = math.radians(22.5 + 45 * k)
            for r in (R, R + 1):
                x, z = round(r * math.cos(a)), round(r * math.sin(a))
                for y in range(DECK + g, DECK + g + 3):
                    put(x, y, z, AIR)
    # Ladders from the deck to the rim, a hatch at the head of each.
    for dx, dz, facing in COMPASS:
        x, z = dx * (R - 1), dz * (R - 1)
        for y in range(DECK, IRIS):
            put(x, y, z, LADDER, {"facing": facing, "waterlogged": "false"})
        put(x, IRIS, z, HATCH, {"facing": facing, "half": "top", "open": "false", "powered": "false", "waterlogged": "false"})
    # The signal lamps, sixteen to a row, dark until the fight lights a row.
    for row in ROWS:
        for k in range(LAMPS):
            a = math.radians(11.25 + 360.0 / LAMPS * k)
            put(round(R * math.cos(a)), DECK + row, round(R * math.sin(a)), LAMP, {"signal": "dark"})
    # Heat vents: a square of magma set in the deck.
    for sx in (-1, 1):
        for sz in (-1, 1):
            for x in (sx * VENT, sx * VENT + 1):
                for z in (sz * VENT, sz * VENT + 1):
                    put(x, DECK - 1, z, MAGMA)
    put(0, DECK, 0, POST, {"facing": "east"})
    # The way in: an open stair from the land down the west side to the third gallery.
    top = DECK + GALLERIES[2]
    for z in range(-2, 3):
        for x in range(-WEST, -R + 1):
            k = max(0, -x - R - 2)
            floor = top - 1 + min(k, STAIR)
            for y in range(floor - 1, floor + 6):
                wall = abs(z) == 2 or y == floor - 1 or y == floor + 5
                if y > IRIS:
                    if not wall:
                        put(x, y, z, AIR)
                elif wall:
                    put(x, y, z, STONE)
                elif y == floor and 0 < k <= STAIR:
                    put(x, y, z, STEP, {"facing": "west", "half": "bottom", "shape": "straight", "waterlogged": "false"})
                elif y == floor:
                    put(x, y, z, DECKING)
                else:
                    put(x, y, z, AIR)
    # The hangar's rooms: a side tunnel south off the deck behind a Cast Lock, and one room.
    for z in range(R - 1, R + 12):
        for x in range(-5, 6):
            for y in range(DECK - 1, DECK + 6):
                room = z > R + 2
                half = 4 if room else 1
                if abs(x) > half + 1:
                    continue
                shell = abs(x) == half + 1 or y in (DECK - 1, DECK + 5 if room else DECK + 3) or z == R + 11
                if not room and y > DECK + 3:
                    continue
                if z < R + 2 and math.hypot(x, z) <= R - 0.5:
                    continue                                              # the shaft itself
                put(x, y, z, STONE if shell else AIR)
    for x in range(-1, 2):
        for y in range(DECK, DECK + 3):
            put(x, y, R, LOCK)
            put(x, y, R + 1, AIR)
    # The rim: the launch mast east of the mouth, and a heat stack north and south.
    rim = IRIS + 1
    for y in range(IRIS - 5, rim + MAST_HIGH):
        put(MAST_X, y, 0, PILLAR, {"axis": "y"})
        if y >= rim:
            put(MAST_X - 1, y, 0, LADDER, {"facing": "west", "waterlogged": "false"})
            for cx, cz in ((MAST_X - 2, 0), (MAST_X - 1, -1), (MAST_X - 1, 1)):
                if y > rim + 1 and y != rim + NEST:                      # the cage, open at the foot and the nest
                    put(cx, y, cz, CAGE)
    for x in range(MAST_X - 3, MAST_X + 3):
        for z in range(-2, 3):
            if (x, z) not in ((MAST_X, 0), (MAST_X - 1, 0)):
                put(x, rim + NEST - 1, z, DECKING)
    put(MAST_X, rim + MAST_HIGH, 0, LAMP, {"signal": "dark"})
    for sz in (-STACK_Z, STACK_Z):
        for x in range(-1, 2):
            for z in range(sz - 1, sz + 2):
                for y in range(IRIS - 5, rim + STACK_HIGH):
                    core = x == 0 and z == sz
                    put(x, y, z, MAGMA if core and y == rim + STACK_HIGH - 1 else STONE)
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
    print(f"wrote {OUT.relative_to(ROOT)}: {SIZE[0]}x{SIZE[1]}x{SIZE[2]}, {len(cells)} blocks, land layer {IRIS + 1}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
