#!/usr/bin/env python3
"""The Sepulchre's template (docs/bosses/28-dread-lich.md § Summon and arena, #3201).

Writes mods/exile-frontier/src/main/resources/data/exile_frontier/structure/sepulchre.nbt: a sunken crypt court in a
Dread Land graveyard, all in blocks from the central grave (0, 0):

- floor: 41 by 41 (the plan's 40 by 40, odd so the central grave has a middle) of deepslate tiles, a few cracked, sunk
  5 below the land; the dread stone the plan names is Ice and Fire's, so the pack's deepslate stands in for it as it
  does in the Hall of Standards;
- wall: deepslate bricks 2 thick round the floor, up to the land and a block over it, soul lanterns in niches;
- nine graves three by three, 8 apart: a pit 2 deep under an exile_frontier:grave_lid, shut (the call opens them);
- eight headstones, 3 wide and 2 high, outside the ring of graves: the only cover;
- the lectern (exile_frontier:sextons_lectern) on the north side, 17 from the middle, a candle on either hand;
- the stair: 3 wide, down through the south wall from the land (Hollow's seal shuts it).

The template is placed by the jigsaw structure exile_frontier:sepulchre 9 blocks under the surface heightmap, so its
floor's top lies 5 below the land; the air inside the wall carves the court, 12 high. Run with --check to compare the
file on disk without writing.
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

OUT = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/structure/sepulchre.nbt"

HALF = 20            # the floor runs -20..20
WALL = 2             # wall thickness
SINK = 5             # the floor's top lies this far below the land
SPACING = 8          # graves, centre to centre (GraveSet.SPACING)
PIT = 2              # a grave's depth, lid included (GraveSet.DEPTH)
C = HALF + WALL + SINK   # the centre's column in the template: room for the stair south of the wall
FLOOR = 3            # the floor's layer (the lids lie in it)
LAND = FLOOR + 1 + SINK  # the land's first air layer
HEIGHT = 12          # the court's clear height
SIZE = (2 * C + 1, FLOOR + 1 + HEIGHT, 2 * C + 1)
TOP = SIZE[1] - 1

TILE, CRACKED = "minecraft:deepslate_tiles", "minecraft:cracked_deepslate_tiles"
BRICK, BRICK_CRACKED = "minecraft:deepslate_bricks", "minecraft:cracked_deepslate_bricks"
STAIR = "minecraft:deepslate_brick_stairs"
STONE = "minecraft:polished_deepslate"
LANTERN = "minecraft:soul_lantern"
CANDLE = "minecraft:white_candle"
LID = "exile_frontier:grave_lid"
LECTERN = "exile_frontier:sextons_lectern"
AIR = "minecraft:air"
LECTERN_AT = (0, -17)
# Eight headstones outside the ring of graves: (x, z, along) with `along` the axis the stone is 3 wide on.
HEADSTONES = [(sx * 5, sz * 14, "x") for sx in (-1, 1) for sz in (-1, 1)] + \
             [(sx * 14, sz * 5, "z") for sx in (-1, 1) for sz in (-1, 1)]


def worn(x: int, y: int, z: int, one_in: int) -> bool:
    return (x * 73856093 ^ y * 19349663 ^ z * 83492791) % one_in == 0


def graves() -> list[tuple[int, int]]:
    return [(gx * SPACING, gz * SPACING) for gx in (-1, 0, 1) for gz in (-1, 0, 1)]


def blocks() -> dict[tuple[int, int, int], tuple[str, dict[str, str]]]:
    out: dict[tuple[int, int, int], tuple[str, dict[str, str]]] = {}

    def put(x: int, y: int, z: int, name: str, props: dict[str, str] | None = None) -> None:
        out[(x + C, y, z + C)] = (name, props or {})

    edge = HALF + WALL
    for x in range(-edge, edge + 1):
        for z in range(-edge, edge + 1):
            if abs(x) <= HALF and abs(z) <= HALF:
                for y in range(0, FLOOR):
                    put(x, y, z, BRICK)
                put(x, FLOOR, z, CRACKED if worn(x, FLOOR, z, 9) else TILE)
                for y in range(FLOOR + 1, TOP + 1):
                    put(x, y, z, AIR)
            else:
                for y in range(0, LAND + 1):
                    put(x, y, z, BRICK_CRACKED if worn(x, y, z, 11) else BRICK)
    # Soul lanterns in niches in the inner face of each wall.
    for along in (-12, 0, 12):
        for x, z in ((along, -HALF - 1), (along, HALF + 1), (-HALF - 1, along), (HALF + 1, along)):
            if (x, z) == (0, HALF + 1):
                continue  # the stair comes through here
            put(x, FLOOR + 4, z, LANTERN, {"hanging": "false", "waterlogged": "false"})
            put(x, FLOOR + 5, z, AIR)
    # The nine graves: a shut lid in the floor, the pit under it.
    for x, z in graves():
        put(x, FLOOR, z, LID, {"stage": "3"})
        for d in range(1, PIT):
            put(x, FLOOR - d, z, AIR)
    # Eight headstones.
    for x, z, along in HEADSTONES:
        for w in (-1, 0, 1):
            for y in (FLOOR + 1, FLOOR + 2):
                put(x + (w if along == "x" else 0), y, z + (w if along == "z" else 0), STONE)
    # The lectern, a candle on either hand.
    lx, lz = LECTERN_AT
    put(lx, FLOOR + 1, lz, LECTERN, {"register": "false"})
    for side in (-1, 1):
        put(lx + side, FLOOR + 1, lz, CANDLE, {"candles": "3", "lit": "true", "waterlogged": "false"})
    # The stair down through the south wall: step s stands s+1 over the floor, s blocks out from the wall's inner face.
    for s in range(SINK):
        z = HALF + 1 + s
        for w in (-1, 0, 1):
            step = FLOOR + 1 + s
            for y in range(0, step):
                put(w, y, z, BRICK)
            put(w, step, z, STAIR, {"facing": "south", "half": "bottom", "shape": "straight", "waterlogged": "false"})
            for y in range(step + 1, TOP + 1):
                put(w, y, z, AIR)
    return out


def build(cells: dict[tuple[int, int, int], tuple[str, dict[str, str]]]) -> bytes:
    placed = [(pos, name, props) for pos, (name, props) in sorted(cells.items())]
    return gzip.compress(dump(template(SIZE, placed)), compresslevel=6, mtime=0)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="compare with the file on disk, write nothing")
    args = parser.parse_args()
    cells = blocks()
    # The fight reads nine lids, one of them in the middle, and a lectern within Sepulchre.REACH of all of them.
    lids = [pos for pos, (name, _) in cells.items() if name == LID]
    assert len(lids) == 9 and (C, FLOOR, C) in lids, lids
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
