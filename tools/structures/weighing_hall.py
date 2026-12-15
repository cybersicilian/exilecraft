#!/usr/bin/env python3
"""The Weighing Hall, Anu's sunken pyramid in a Soul Sand Valley (docs/bosses/27-anu.md § Summon and arena, #3099).

Writes mods/exile-frontier/src/main/resources/data/exile_frontier/structure/weighing_hall.nbt. In blocks from the
weighing altar (0, 0, 0), +z into the hall (the altar's facing), +x to the altar's left hand as it looks down the hall
(east while it faces south), heights over the floor's first air layer. The hall's long axis runs between cells -1 and 0
(x = -0.5), so everything is mirrored about it:

- the hall: 44 by 44 inside (x -22..21, z -3..40) and 14 high, a soul soil floor, walls and ceiling of blackstone;
- six rib pillars (bone, 3 by 3, floor to ceiling), the only cover;
- the forty-two Assessors on plinths along the west, north and east walls, numbered round the hall from the door;
- the altar against the north wall with the great scales (the altar block draws them), and the floor seal before it,
  where Anu rises;
- eight soul-fire braziers;
- the door in the south wall, and past it the outer tomb: a sarcophagus (the chest that holds the heart fragment),
  four canopic jars, and a stair up to the valley;
- over the ceiling, the stepped cap of the pyramid, which is all of it that shows.

AnuHall.java mirrors these figures; change both together. Placed by the jigsaw structure exile_frontier:weighing_hall.
Run with --check to compare the file on disk without writing.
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

OUT = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/structure/weighing_hall.nbt"

WEST, EAST = -22, 21             # the hall's inside, x
NORTH, SOUTH = -3, 40            # the hall's inside, z
HIGH = 14                        # air layers from the floor to the ceiling
WALL = 2                         # the walls' thickness
FLOOR = 2                        # the floor's first air layer in the template (soul soil under it, a footing under that)
PILLARS = tuple((x, z) for z in (5, 18, 32) for x in (-9, 8))   # each rib pillar's middle cell
SEAL_X, SEAL_Z = (-3, 2), (4, 9)                                # the floor seal he rises through
PLINTH = 2                       # an Assessor stands this far over the floor
BRAZIERS = tuple((x, z) for z in (0, 12, 25, 37) for x in (-16, 15))
DOOR_X, DOOR_HIGH = (-2, 1), 4   # the door, the tomb's way out and the stair, all on the axis
TOMB_X, TOMB_Z, TOMB_HIGH = (-6, 5), (43, 53), 6
CHEST = (0, 48)                  # the sarcophagus
JARS = ((-5, 44), (4, 44), (-5, 52), (4, 52))
STAIR_Z, STEPS = 55, 14          # the stair's first step and how many it climbs
CAP = HIGH + 2                   # the cap's first layer over the floor

X0, Z0 = WEST - WALL, NORTH - WALL
SIZE = (EAST + WALL - X0 + 1, FLOOR + CAP + 12, STAIR_Z + STEPS - Z0 + 1)

AIR = "minecraft:air"
BRICK, STONE, SOIL = "minecraft:polished_blackstone_bricks", "minecraft:blackstone", "minecraft:soul_soil"
GILT, SEAL, CHISEL = "minecraft:gilded_blackstone", "minecraft:chiseled_polished_blackstone", "minecraft:polished_blackstone"
BONE, CAPSTONE = "minecraft:bone_block", "minecraft:nether_bricks"
ALTAR, ASSESSOR = "exile_frontier:weighing_altar", "exile_frontier:assessor"
LOOT = "exile_frontier:chests/weighing_hall_tomb"

Cells = dict[tuple[int, int, int], tuple[str, dict[str, str]]]


def assessors() -> list[tuple[int, int, str]]:
    """Each Assessor's cell and facing, in the order their eyes light: up the west wall from the door, along the north
    wall behind the altar, and down the east wall."""
    west = [(WEST, z, "east") for z in range(SOUTH, NORTH, -3)]
    north = [(x, NORTH, "south") for x in (-20, -17, -14, -11, -8, -5, 4, 7, 10, 13, 16, 19)]
    east = [(EAST, z, "west") for z in range(NORTH + 1, SOUTH + 1, 3)]
    return west + north + east


def blocks() -> tuple[Cells, dict[tuple[int, int, int], dict]]:
    out: Cells = {}
    nbt: dict[tuple[int, int, int], dict] = {}

    def key(x: int, y: int, z: int) -> tuple[int, int, int]:
        return (x - X0, y + FLOOR, z - Z0)

    def put(x: int, y: int, z: int, name: str, props: dict[str, str] | None = None) -> None:
        k = key(x, y, z)
        if 0 <= k[0] < SIZE[0] and 0 <= k[1] < SIZE[1] and 0 <= k[2] < SIZE[2]:
            out[k] = (name, props or {})

    # The hall: footing, soul soil, air, ceiling, inside two-thick walls.
    for x in range(WEST - WALL, EAST + WALL + 1):
        for z in range(NORTH - WALL, SOUTH + WALL + 1):
            inside = WEST <= x <= EAST and NORTH <= z <= SOUTH
            for y in range(-FLOOR, HIGH + 2):
                if not inside:
                    put(x, y, z, BRICK)
                elif y == -2:
                    put(x, y, z, STONE)
                elif y == -1:
                    put(x, y, z, SOIL)
                elif y >= HIGH:
                    put(x, y, z, STONE)
                else:
                    put(x, y, z, AIR)
    # The cap: the pyramid's steps over the ceiling, two in on every side with each layer.
    for y in range(CAP, CAP + 12):
        inset = 2 * (y - CAP + 1)
        for x in range(WEST - WALL + inset, EAST + WALL - inset + 1):
            for z in range(NORTH - WALL + inset, SOUTH + WALL - inset + 1):
                put(x, y, z, CAPSTONE)
    # The rib pillars.
    for px, pz in PILLARS:
        for x in range(px - 1, px + 2):
            for z in range(pz - 1, pz + 2):
                for y in range(0, HIGH):
                    put(x, y, z, BONE, {"axis": "y"})
    # The Assessors on their plinths, dark until the Last Weighing lights them.
    for x, z, facing in assessors():
        for y in range(0, PLINTH):
            put(x, y, z, CHISEL)
        put(x, PLINTH, z, ASSESSOR, {"facing": facing, "lit": "false"})
    # The altar on its gilded dais, and the floor seal before it.
    for x in range(-2, 2):
        for z in range(-1, 2):
            put(x, -1, z, GILT)
    put(0, 0, 0, ALTAR, {"facing": "south", "pan": "empty"})
    for x in range(SEAL_X[0], SEAL_X[1] + 1):
        for z in range(SEAL_Z[0], SEAL_Z[1] + 1):
            put(x, -1, z, SEAL)
    # The braziers: soul fire on a blackstone post.
    for x, z in BRAZIERS:
        put(x, 0, z, "minecraft:polished_blackstone_wall",
            {"east": "none", "north": "none", "south": "none", "west": "none", "up": "true", "waterlogged": "false"})
        put(x, 1, z, "minecraft:soul_campfire", {"facing": "north", "lit": "true", "signal_fire": "false", "waterlogged": "false"})
    # The door through the south wall.
    for x in range(DOOR_X[0], DOOR_X[1] + 1):
        for z in range(SOUTH + 1, SOUTH + WALL + 1):
            for y in range(0, DOOR_HIGH):
                put(x, y, z, AIR)
    # The outer tomb, its sarcophagus and jars.
    for x in range(TOMB_X[0] - 1, TOMB_X[1] + 2):
        for z in range(TOMB_Z[0], TOMB_Z[1] + 2):
            for y in range(-1, TOMB_HIGH + 1):
                shell = x in (TOMB_X[0] - 1, TOMB_X[1] + 1) or z == TOMB_Z[1] + 1 or y in (-1, TOMB_HIGH)
                put(x, y, z, BRICK if shell else AIR)
    cx, cz = CHEST
    for x in (cx - 1, cx + 1):
        put(x, 0, cz, BONE, {"axis": "z"})
    put(cx, 0, cz, "minecraft:chest", {"facing": "north", "type": "single", "waterlogged": "false"})
    nbt[key(cx, 0, cz)] = {"id": "minecraft:chest", "LootTable": LOOT}
    for x, z in JARS:
        put(x, 0, z, "minecraft:decorated_pot", {"facing": "north", "cracked": "false", "waterlogged": "false"})
    # The way out: a doorway in the tomb's south wall and a stair up to the valley.
    for x in range(DOOR_X[0], DOOR_X[1] + 1):
        for y in range(0, DOOR_HIGH):
            put(x, y, TOMB_Z[1] + 1, AIR)
    for k in range(STEPS + 1):
        z = STAIR_Z + k
        for x in range(DOOR_X[0] - 1, DOOR_X[1] + 2):
            side = x in (DOOR_X[0] - 1, DOOR_X[1] + 1)
            for y in range(k - 1, k + DOOR_HIGH + 2):
                if side or y == k - 1 or y == k + DOOR_HIGH + 1:
                    put(x, y, z, BRICK)
                elif y == k and k < STEPS:
                    put(x, y, z, "minecraft:polished_blackstone_brick_stairs",
                        {"facing": "south", "half": "bottom", "shape": "straight", "waterlogged": "false"})
                else:
                    put(x, y, z, AIR)
    return out, nbt


def build(cells: Cells, nbt: dict[tuple[int, int, int], dict]) -> bytes:
    placed = [(pos, name, props) for pos, (name, props) in sorted(cells.items())]
    root = template(SIZE, placed)
    for entry in root["blocks"]:
        extra = nbt.get(tuple(entry["pos"]))
        if extra:
            entry["nbt"] = extra
    return gzip.compress(dump(root), compresslevel=6, mtime=0)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="compare with the file on disk, write nothing")
    args = parser.parse_args()
    cells, nbt = blocks()
    seen = {(x, z) for x, z, _ in assessors()}
    assert len(seen) == 42, f"{len(seen)} Assessors, not forty-two"
    data = build(cells, nbt)
    if args.check:
        same = OUT.exists() and gzip.decompress(OUT.read_bytes()) == gzip.decompress(data)
        print(f"{OUT.relative_to(ROOT)}: {'up to date' if same else 'out of date'}")
        return 0 if same else 1
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_bytes(data)
    print(f"wrote {OUT.relative_to(ROOT)}: {SIZE[0]}x{SIZE[1]}x{SIZE[2]}, {len(cells)} blocks, floor layer {FLOOR}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
