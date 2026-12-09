#!/usr/bin/env python3
"""The Shelf, the Selenarch's arena on the Moon (docs/bosses/26-selenarch.md § Summon and arena, #2425).

Writes mods/exile-frontier/src/main/resources/data/exile_frontier/structure/selenarch_shelf.nbt: the Starwatch
observatory's Moon placement. In blocks from the tether stone (0, 0) on the mesa's top, +z south (the plan's frame;
the jigsaw may turn it, and SelenarchShelf finds the turn by the gimbal):

- the Shelf: a basalt mesa top of radius 28 (56 across), smooth basalt, its rim (the Lip) crumbled in places;
- the crater: a moat from radius 28 to 40, 36 deep, on three sides; the north quarter is land, where the dome stands;
- the tether stone: a lodestone set in the top at the centre, where the Air Lure is opened;
- six basalt tors (3x3, 4 to 6 high) inside the Lip; the first two are the southern pair that slump at the First Ring;
- the dome: half a calcite dome of radius 14, its centre 20 north, the southern half fallen, with the great
  telescope's gimbal (waxed cut copper) on its crown and the telescope hanging off it to the south;
- the switchback stair: a ledge of polished basalt up the mesa's east face, from the crater floor to the Lip;
- the star: the Lodestar fragment glowing on the crater floor west of the dome (sea lanterns until its block, #2426).

SelenarchShelf.java mirrors these figures (MESA_R, CRATER_R, DROP, DOME_Z, GIMBAL_Y, TORS); change both together.
Placed by the jigsaw structure exile_frontier:selenarch_shelf 36 under the surface heightmap, so the mesa's top lies
on the land. Run with --check to compare the file on disk without writing.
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

OUT = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/structure/selenarch_shelf.nbt"

MESA_R, CRATER_R, DROP = 28.0, 40.0, 36
DOME_Z, DOME_R, GIMBAL_Y = -20, 14.0, 16
CLEAR = 10                      # air cleared over the Shelf and the crater, above the mesa's top
# Tors (x, z, height): the first two are the southern pair (the First Ring slumps them).
TORS = [(-9, 17, 5), (9, 17, 6), (-19, 4, 4), (19, 4, 5), (-13, -12, 6), (13, -12, 4)]
STAR = (-30, -14)
STAIR_FROM, STAIR_STEP = 20.0, 2.0   # the ledge's first bearing (degrees from +x toward +z) and degrees a step
C = int(CRATER_R) + 1           # the tether's column in the template
FLOOR = 0                       # the crater floor's layer
TOP = FLOOR + DROP              # the mesa top's layer (the tether's)
SIZE = (2 * C + 1, TOP + GIMBAL_Y + 4, 2 * C + 1)

AIR = "minecraft:air"
TOP_BLOCK, CLIFF, FLOOR_BLOCK = "minecraft:smooth_basalt", "minecraft:basalt", "minecraft:smooth_basalt"
TOR, TOR_CAP = "minecraft:basalt", "minecraft:polished_basalt"
TETHER, DOME, DOME_FLOOR = "minecraft:lodestone", "minecraft:calcite", "minecraft:polished_basalt"
GIMBAL, TUBE, LENS = "minecraft:waxed_cut_copper", "minecraft:waxed_copper_block", "minecraft:tinted_glass"
LEDGE, STAR_GLOW, STAR_CORE = "minecraft:polished_basalt", "minecraft:sea_lantern", "minecraft:end_rod"

Cells = dict[tuple[int, int, int], tuple[str, dict[str, str]]]


def noise(x: int, y: int, z: int) -> float:
    """A fixed hash in [0, 1): the same ruin on every run."""
    h = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791)
    return ((h * 2654435761) & 0xFFFFFFFF) / 2 ** 32


def north(x: int, z: int) -> bool:
    """The quarter of land the dome stands on: within 45 degrees of north."""
    return z < 0 and abs(x) <= -z


def tor_at(x: int, z: int) -> tuple[int, int, int] | None:
    for t in TORS:
        if abs(x - t[0]) <= 1 and abs(z - t[1]) <= 1:
            return t
    return None


def blocks() -> Cells:
    out: Cells = {}

    def put(x: int, y: int, z: int, name: str, props: dict[str, str] | None = None) -> None:
        if 0 <= x + C < SIZE[0] and 0 <= y < SIZE[1] and 0 <= z + C < SIZE[2]:
            out[(x + C, y, z + C)] = (name, props or {})

    for x in range(-C, C + 1):
        for z in range(-C, C + 1):
            d = math.hypot(x, z)
            if d <= MESA_R:
                lip = d > MESA_R - 1.2
                put(x, TOP, z, AIR if lip and noise(x, TOP, z) < 0.35 else TOP_BLOCK)
                if d > MESA_R - 1.5 and not north(x, z):     # the cliff over the crater
                    for y in range(FLOOR, TOP):
                        put(x, y, z, CLIFF, {"axis": "y"})
                for y in range(TOP + 1, TOP + CLEAR + 1):
                    put(x, y, z, AIR)
            elif d <= CRATER_R and not north(x, z):
                put(x, FLOOR, z, FLOOR_BLOCK)
                for y in range(FLOOR + 1, TOP + CLEAR + 1):
                    put(x, y, z, AIR)
    # Tors: footings three deep, the column, a polished cap.
    for tx, tz, h in TORS:
        for x in range(tx - 1, tx + 2):
            for z in range(tz - 1, tz + 2):
                for y in range(TOP - 3, TOP + h + 1):
                    put(x, y, z, TOR_CAP if y == TOP + h else TOR, {} if y == TOP + h else {"axis": "y"})
    # The dome's floor (the north quarter's land made level), then its northern half shell, ruined.
    for x in range(-int(DOME_R) - 1, int(DOME_R) + 2):
        for z in range(DOME_Z - int(DOME_R) - 1, DOME_Z + 1):
            if math.hypot(x, z - DOME_Z) > DOME_R + 0.5:
                continue
            for y in range(TOP - 3, TOP):
                put(x, y, z, CLIFF, {"axis": "y"})
            put(x, TOP, z, DOME_FLOOR, {"axis": "y"})
            for y in range(TOP + 1, TOP + int(DOME_R) + 2):
                r = math.sqrt(x * x + (z - DOME_Z) ** 2 + (y - TOP - 1) ** 2)
                shell = DOME_R - 0.7 < r <= DOME_R + 0.3
                if shell and noise(x, y, z) >= 0.22:
                    put(x, y, z, DOME)
                elif r <= DOME_R + 0.3:
                    put(x, y, z, AIR)
    # The gimbal on the crown and the great telescope hanging off it to the south.
    for x in range(-1, 2):
        for z in range(DOME_Z - 1, DOME_Z + 2):
            put(x, TOP + GIMBAL_Y, z, GIMBAL)
    for k in range(9):
        put(0, TOP + GIMBAL_Y + 1 - k // 2, DOME_Z + 2 + k, LENS if k == 8 else TUBE)
    put(0, TOP, 0, TETHER)
    # The switchback stair: a ledge two wide up the mesa's east face, a block a step.
    for k in range(DROP):
        a = math.radians(STAIR_FROM + STAIR_STEP * k)
        for r in (MESA_R + 0.8, MESA_R + 1.8):
            x, z = round(r * math.cos(a)), round(r * math.sin(a))
            for y in range(FLOOR + 1, FLOOR + 1 + k + 1):
                put(x, y, z, LEDGE, {"axis": "y"})
    # The star on the crater floor.
    sx, sz = STAR
    for x in range(sx - 1, sx + 2):
        for z in range(sz - 1, sz + 2):
            put(x, FLOOR, z, STAR_GLOW)
    put(sx, FLOOR + 1, sz, STAR_CORE, {"facing": "up"})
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
    print(f"wrote {OUT.relative_to(ROOT)}: {SIZE[0]}x{SIZE[1]}x{SIZE[2]}, {len(cells)} blocks")
    return 0


if __name__ == "__main__":
    sys.exit(main())
