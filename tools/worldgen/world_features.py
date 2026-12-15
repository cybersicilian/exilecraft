#!/usr/bin/env python3
"""Find landscape features in a saved world's chunks: waterfalls, sheltered crossings, bank plants, arches and caves.

For live worldgen acceptance (#3445): after a survey server has generated and saved an area, this lists coordinates a
player can go and look at, from the blocks alone (tools/worldgen/world_blocks.py reads them).

    world_features.py DIM_DIR X1 Z1 X2 Z2 [--step 2] [--limit 5]

What counts (heuristics, so look before you trust a hit):
- waterfall: a column of water at least 6 blocks tall from the surface, with open air beside it partway down;
- crossing: spruce-plank roofing over an oak deck or railing, with water near the deck (Waterside's sheltered crossing);
- plant: lily pads, moss carpet, ferns and the bank flowers Waterside plants, within 3 blocks of water;
- arch: natural rock (stone kinds, tuff, calcite, sandstone, terracotta) at least 3 thick over at least 4 blocks of air,
  with ground under the air, near the surface;
- cave: at least 8 blocks of air more than 12 blocks under the surface.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from world_blocks import AIR, World  # noqa: E402

WATER = 'minecraft:water'
PLANTS = ('minecraft:lily_pad', 'minecraft:moss_carpet', 'minecraft:fern', 'minecraft:oxeye_daisy',
          'minecraft:azure_bluet')
ROCK = ('stone', 'deepslate', 'andesite', 'granite', 'diorite', 'tuff', 'calcite', 'sandstone', 'terracotta')


def natural_rock(name: str) -> bool:
    return name.startswith('minecraft:') and any(k in name for k in ROCK) \
        and not any(k in name for k in ('brick', 'polished', 'slab', 'stairs', 'wall', 'cobble', 'cut_', 'smooth',
                                         'chiseled', 'mossy', 'tile'))


def column(world: World, x: int, z: int) -> list[str]:
    low, high = world.span(x, z)
    return [world.block(x, y, z) or 'minecraft:air' for y in range(low, high + 1)]


def scan(world: World, x1: int, z1: int, x2: int, z2: int, step: int) -> dict[str, list[tuple[int, int, int, str]]]:
    found: dict[str, list[tuple[int, int, int, str]]] = {k: [] for k in
                                                         ('waterfall', 'crossing', 'plant', 'arch', 'cave')}
    for x in range(x1, x2 + 1, step):
        for z in range(z1, z2 + 1, step):
            if world.chunk(x >> 4, z >> 4) is None:
                continue
            low, _ = world.span(x, z)
            col = column(world, x, z)
            top = max((i for i, b in enumerate(col) if b not in AIR), default=0)
            run = 0
            for i in range(top, -1, -1):  # water runs, top down
                if col[i] == WATER:
                    run += 1
                    continue
                if run >= 6 and i + run >= top - 2:  # a fall from the surface, not an aquifer pocket
                    y = low + i + 1 + run // 2
                    if any(world.block(x + dx, y, z + dz) in AIR for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                        found['waterfall'].append((x, y, z, f'{run} tall'))
                run = 0
            name = col[top]
            if name == 'minecraft:spruce_planks' and any(b in ('minecraft:oak_fence', 'minecraft:oak_planks')
                                                         for b in col[max(0, top - 9):top]):
                deck = low + top - 9
                if any(world.block(x + dx, y, z + dz) == WATER for y in range(deck - 4, deck + 4)
                       for dx, dz in ((0, 0), (3, 0), (-3, 0), (0, 3), (0, -3), (6, 0), (-6, 0), (0, 6), (0, -6))):
                    found['crossing'].append((x, low + top, z, 'roof'))
            for i in range(max(0, top - 2), min(len(col), top + 2)):
                if col[i] in PLANTS and any(world.block(x + dx, low + i - 1, z + dz) == WATER
                                            for dx in range(-3, 4, 3) for dz in range(-3, 4, 3)):
                    found['plant'].append((x, low + i, z, col[i].split(':')[1]))
            i = top  # an arch: rock over air over ground, near the surface
            rock = 0
            while i >= 0 and natural_rock(col[i]):
                rock, i = rock + 1, i - 1
            gap = 0
            while i >= 0 and col[i] in AIR:
                gap, i = gap + 1, i - 1
            if rock >= 3 and gap >= 4 and i >= 0 and col[i] not in AIR and col[i] != WATER:
                found['arch'].append((x, low + top - rock, z, f'{rock} rock over {gap} air'))
            gap = 0
            for i in range(top - 12, -1, -1):
                if col[i] in AIR:
                    gap += 1
                elif gap >= 8:
                    found['cave'].append((x, low + i + 1, z, f'{gap} air, {top - i - gap} under surface'))
                    break
                else:
                    gap = 0
    return found


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('dim_dir', type=Path)
    ap.add_argument('box', nargs=4, type=int, metavar='N', help='X1 Z1 X2 Z2')
    ap.add_argument('--step', type=int, default=2)
    ap.add_argument('--limit', type=int, default=5)
    a = ap.parse_args(argv)
    found = scan(World(a.dim_dir), *a.box, a.step)
    for kind, hits in found.items():
        shown = hits[:: max(1, len(hits) // a.limit)][:a.limit] if hits else []
        print(f'{kind}: {len(hits)} columns; ' + '; '.join(f'({x}, {y}, {z}) {note}' for x, y, z, note in shown))
    return 0


if __name__ == '__main__':
    sys.exit(main())
