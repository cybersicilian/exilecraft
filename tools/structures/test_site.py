#!/usr/bin/env python3
"""The small template the template-site GameTest places (exile_wilderness:sites/test_site): lopsided on purpose, so a
wrong turn or a seam between chunks shows. A 7 x 6 x 5 block of stone with an open bay at its south-west foot (a
column the foundation must leave alone), a diorite tower at its north-east corner and oak stairs along its south
eave.

    python3 -I tools/structures/test_site.py mods/exile-wilderness/src/main/resources/data/exile_wilderness/structure/sites/test_site.nbt
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import nbt_write  # noqa: E402


def blocks():
    for x in range(7):
        for z in range(5):
            for y in range(4):
                if x == 0 and z == 4 and y < 2:
                    continue  # the open bay
                yield (x, y, z), "minecraft:stone", {}
            yield (x, 4, z), "minecraft:oak_stairs" if z == 4 else "minecraft:oak_planks", (
                {"facing": "north", "half": "bottom", "shape": "straight", "waterlogged": "false"} if z == 4 else {})
    for y in range(4, 6):
        for x in (5, 6):
            for z in (0, 1):
                yield (x, y + 1, z), "minecraft:polished_diorite", {}


if __name__ == "__main__":
    nbt_write.write_template(Path(sys.argv[1]), (7, 7, 5), list(blocks()))
