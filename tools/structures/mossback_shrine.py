#!/usr/bin/env python3
"""The Mossback shrine's template (docs/bosses/05-mossback-engine.md § Summon and arena, #2578).

Writes mods/exile-frontier/src/main/resources/data/exile_frontier/structure/mossback_shrine.nbt: a sunken round
courtyard in the Verdigris Wilds, all in blocks from the plinth (0, 0):

- floor: a disc of radius 20 of verdigris tile (waxed oxidized cut copper), sunk 3 below the land;
- wall: radius 20 to 21.6 of tuff bricks, 4 high and 4 deep below the floor, open arches (3 wide) at N, E, S, W with
  steps up to the land outside (tuff bricks are not a footing, so a burrow into the wall comes up dazed);
- heart plinth: 3x3, 1 high, at the centre, the plinth block itself facing north (toward the mound; the Engine's
  mound 12 blocks north is heaped by the plinth's block entity, which can heap it again after a reset);
- piers: four 3x3 columns 5 high at (+-8, +-8), their footings 4 deep under the floor, of shrine stone
  (#exile_frontier:mossback_footings);
- steam vents: eight 2x2 copper grates at radius 16, at 22.5 degrees plus every 45 (never in line with a pier).

The template is placed by the jigsaw structure exile_frontier:mossback_shrine 8 blocks under the surface heightmap,
so its floor's top lies 3 below the land; air inside the wall carves the bowl. Run with --check to compare the file
on disk without writing.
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

OUT = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/structure/mossback_shrine.nbt"

FLOOR_R, WALL_R, VENT_R, PIER_AT = 20.0, 21.6, 16.0, 8
STEPS = 3            # steps up from the arches to the land
C = int(WALL_R) + STEPS + 1   # the centre's column in the template
SIZE = (2 * C + 1, 13, 2 * C + 1)
BELOW, FLOOR, LAND = 0, 4, 8  # footings' bottom, the floor's layer, the land's first air layer
TOP = SIZE[1] - 1

TILE = "minecraft:waxed_oxidized_cut_copper"
GRATE = "minecraft:waxed_oxidized_copper_grate"
WALL = "minecraft:tuff_bricks"
STAIR = "minecraft:tuff_brick_stairs"
PLINTH = "exile_frontier:mossback_plinth"
PLINTH_RING = "minecraft:waxed_oxidized_chiseled_copper"
PIER, PIER_MOSS, PIER_CAP = "minecraft:stone_bricks", "minecraft:mossy_stone_bricks", "minecraft:chiseled_stone_bricks"
AIR = "minecraft:air"
ARCHES = {"north": (0, -1), "east": (1, 0), "south": (0, 1), "west": (-1, 0)}


def vents() -> set[tuple[int, int]]:
    cells = set()
    for k in range(8):
        a = math.radians(22.5 + 45 * k)
        x, z = math.floor(VENT_R * math.cos(a)), math.floor(VENT_R * math.sin(a))
        cells |= {(x, z), (x + 1, z), (x, z + 1), (x + 1, z + 1)}
    return cells


def pier(x: int, z: int) -> bool:
    return any(abs(x - px) <= 1 and abs(z - pz) <= 1 for px in (-PIER_AT, PIER_AT) for pz in (-PIER_AT, PIER_AT))


def arch(x: int, z: int) -> bool:
    return (abs(x) <= 1 and z != 0) or (abs(z) <= 1 and x != 0)


def blocks() -> dict[tuple[int, int, int], tuple[str, dict[str, str]]]:
    out: dict[tuple[int, int, int], tuple[str, dict[str, str]]] = {}

    def put(x: int, y: int, z: int, name: str, props: dict[str, str] | None = None) -> None:
        out[(x + C, y, z + C)] = (name, props or {})

    grates = vents()
    for x in range(-C, C + 1):
        for z in range(-C, C + 1):
            d = math.hypot(x, z)
            if d < FLOOR_R:
                if pier(x, z):
                    for y in range(BELOW, FLOOR + 6):
                        name = PIER_CAP if y == FLOOR + 5 else PIER_MOSS if y > FLOOR and (x + y + z) % 3 == 0 else PIER
                        put(x, y, z, name)
                    for y in range(FLOOR + 6, TOP + 1):
                        put(x, y, z, AIR)
                    continue
                put(x, FLOOR, z, GRATE if (x, z) in grates else TILE)
                for y in range(FLOOR + 1, TOP + 1):
                    put(x, y, z, AIR)
            elif d < WALL_R:
                for y in range(BELOW, LAND + 1):
                    open_arch = arch(x, z) and FLOOR < y
                    put(x, y, z, AIR if open_arch else WALL)
                if arch(x, z):
                    for y in range(LAND + 1, TOP + 1):
                        put(x, y, z, AIR)
    # Steps from each arch up to the land, cut into the bank.
    for facing, (dx, dz) in ARCHES.items():
        for s in range(STEPS):
            r = int(WALL_R) + 1 + s
            for w in (-1, 0, 1):
                x, z = dx * r + (w if dx == 0 else 0), dz * r + (w if dz == 0 else 0)
                step = FLOOR + 1 + s
                for y in range(FLOOR, step):
                    put(x, y, z, WALL)
                put(x, step, z, STAIR, {"facing": facing, "half": "bottom", "shape": "straight", "waterlogged": "false"})
                for y in range(step + 1, min(TOP, step + 4) + 1):
                    put(x, y, z, AIR)
    # The heart plinth, facing its mound to the north.
    for x in (-1, 0, 1):
        for z in (-1, 0, 1):
            if x == 0 and z == 0:
                put(0, FLOOR + 1, 0, PLINTH, {"facing": "north"})
            else:
                put(x, FLOOR + 1, z, PLINTH_RING)
    return out


def build(cells: dict[tuple[int, int, int], tuple[str, dict[str, str]]]) -> bytes:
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
    print(f"wrote {OUT.relative_to(ROOT)}: {SIZE[0]}x{SIZE[1]}x{SIZE[2]}, {len(cells)} blocks")
    return 0


if __name__ == "__main__":
    sys.exit(main())
