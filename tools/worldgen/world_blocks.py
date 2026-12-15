#!/usr/bin/env python3
"""Read blocks back out of a saved world (Anvil .mca, 1.18+ paletted sections) without the game.

Library and CLI for live worldgen checks (#3445): after a server has generated and saved chunks, this answers what
block sits at a position, where a column's surface is, and which namespaces an area's blocks come from, so approach
heights, roof clearance and palettes can be checked offline. Only zlib, gzip and uncompressed chunks are read (servers
writing LZ4 regions are skipped with a message). No third-party packages; NBT comes from tools/structures/templates.py.

    world_blocks.py DIM_DIR column X Z            the column from the top: runs of (y_top, y_bottom, block)
    world_blocks.py DIM_DIR area X Z R            surface heights on a 9x9 grid over the square and its namespaces
    world_blocks.py DIM_DIR find BLOCK X Z R      positions of a block (substring of its id) in the square
    world_blocks.py DIM_DIR air X Y Z             headroom: air blocks above the position before something solid

DIM_DIR is a dimension folder holding region/ (the world folder for the Overworld, DIM-1, DIM1 or
dimensions/<ns>/<path> for the others).
"""
from __future__ import annotations

import argparse
import collections
import struct
import sys
import zlib
from functools import lru_cache
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'structures'))
from templates import read_nbt  # noqa: E402

AIR = frozenset({'minecraft:air', 'minecraft:cave_air', 'minecraft:void_air'})
SOFT = AIR | frozenset({'minecraft:short_grass', 'minecraft:tall_grass', 'minecraft:snow', 'minecraft:fern'})
Section = tuple[list[str], list[int]]


def _chunk_raw(region: Path, cx: int, cz: int) -> bytes | None:
    if not region.exists():
        return None
    raw = region.read_bytes()
    i = (cx & 31) + (cz & 31) * 32
    loc = struct.unpack('>I', raw[i * 4:i * 4 + 4])[0]
    offset, sectors = (loc >> 8) * 4096, loc & 0xFF
    if not offset or not sectors:
        return None
    length, kind = struct.unpack('>IB', raw[offset:offset + 5])
    body = raw[offset + 5:offset + 4 + length]
    if kind == 2:
        return zlib.decompress(body)
    if kind == 1:
        return zlib.decompress(body, 16 + zlib.MAX_WBITS)
    if kind == 3:
        return body
    print(f'world_blocks: chunk {cx},{cz} uses compression {kind} (LZ4 is not read)', file=sys.stderr)
    return None


def _indices(states: list[int], size: int) -> list[int]:
    bits = max(4, (size - 1).bit_length())
    per, mask, out = 64 // bits, (1 << bits) - 1, []
    for word in states:
        word &= (1 << 64) - 1
        for _ in range(per):
            if len(out) == 4096:
                return out
            out.append(word & mask)
            word >>= bits
    return out


class World:
    """One dimension's saved blocks; chunks are parsed once and kept."""

    def __init__(self, dim_dir: Path):
        self.dir = Path(dim_dir)

    @lru_cache(maxsize=512)
    def chunk(self, cx: int, cz: int) -> dict[int, Section] | None:
        raw = _chunk_raw(self.dir / 'region' / f'r.{cx >> 5}.{cz >> 5}.mca', cx, cz)
        if raw is None:
            return None
        root = read_nbt(raw)
        if root.get('Status', '').removeprefix('minecraft:') != 'full':
            return None
        sections = {}
        for s in root.get('sections', []):
            states = s.get('block_states') or {}
            palette = [p.get('Name', 'minecraft:air') for p in states.get('palette', [])]
            if palette:
                data = states.get('data')
                sections[s['Y']] = (palette, _indices(data, len(palette)) if data else [0] * 4096)
        return sections

    def block(self, x: int, y: int, z: int) -> str | None:
        """The block id at a position, or None when its chunk was never fully generated and saved."""
        sections = self.chunk(x >> 4, z >> 4)
        if sections is None:
            return None
        section = sections.get(y >> 4)
        if section is None:
            return 'minecraft:air'
        palette, index = section
        return palette[index[((y & 15) << 8) | ((z & 15) << 4) | (x & 15)]]

    def span(self, x: int, z: int) -> tuple[int, int]:
        sections = self.chunk(x >> 4, z >> 4) or {0: None}
        return min(sections) * 16, max(sections) * 16 + 15

    def surface(self, x: int, z: int, skip: frozenset[str] = SOFT) -> tuple[int, str] | None:
        """The highest block not in `skip` (air, grass and snow layers by default) and its id."""
        if self.chunk(x >> 4, z >> 4) is None:
            return None
        low, high = self.span(x, z)
        for y in range(high, low - 1, -1):
            name = self.block(x, y, z)
            if name not in skip:
                return y, name
        return None

    def column(self, x: int, z: int) -> list[tuple[int, int, str]]:
        low, high = self.span(x, z)
        runs: list[tuple[int, int, str]] = []
        for y in range(high, low - 1, -1):
            name = self.block(x, y, z) or '?'
            if runs and runs[-1][2] == name:
                runs[-1] = (runs[-1][0], y, name)
            else:
                runs.append((y, y, name))
        return runs

    def headroom(self, x: int, y: int, z: int, limit: int = 32) -> int:
        for dy in range(limit):
            if self.block(x, y + dy, z) not in SOFT:
                return dy
        return limit

    def namespaces(self, x: int, z: int, r: int) -> collections.Counter[str]:
        """Block counts by namespace over the square's saved sections, air left out."""
        counts: collections.Counter[str] = collections.Counter()
        for cx in range((x - r) >> 4, ((x + r) >> 4) + 1):
            for cz in range((z - r) >> 4, ((z + r) >> 4) + 1):
                for palette, index in (self.chunk(cx, cz) or {}).values():
                    for i in index:
                        name = palette[i]
                        if name not in AIR:
                            counts[name.split(':')[0]] += 1
        return counts

    def find(self, needle: str, x: int, z: int, r: int) -> list[tuple[int, int, int, str]]:
        hits = []
        for cx in range((x - r) >> 4, ((x + r) >> 4) + 1):
            for cz in range((z - r) >> 4, ((z + r) >> 4) + 1):
                for sy, (palette, index) in (self.chunk(cx, cz) or {}).items():
                    wanted = {i for i, name in enumerate(palette) if needle in name}
                    for n, i in enumerate(index) if wanted else ():
                        if i in wanted:
                            hits.append((cx * 16 + (n & 15), sy * 16 + (n >> 8), cz * 16 + ((n >> 4) & 15), palette[i]))
        return hits


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('dim_dir', type=Path)
    ap.add_argument('verb', choices=('column', 'area', 'find', 'air'))
    ap.add_argument('args', nargs='+')
    a = ap.parse_args(argv)
    world = World(a.dim_dir)
    if a.verb == 'column':
        x, z = map(int, a.args)
        for top, bottom, name in world.column(x, z):
            print(f'{top:5d} {bottom:5d} {name}')
    elif a.verb == 'air':
        x, y, z = map(int, a.args)
        print(world.headroom(x, y, z))
    elif a.verb == 'area':
        x, z, r = map(int, a.args)
        step = max(1, r // 4)
        for dz in range(-r, r + 1, step):
            cells = []
            for dx in range(-r, r + 1, step):
                top = world.surface(x + dx, z + dz)
                cells.append(f'{top[0]:4d}' if top else '   .')
            print(f'z{z + dz:+6d} ' + ' '.join(cells))
        print(dict(world.namespaces(x, z, r).most_common()))
    else:
        needle, (x, z, r) = a.args[0], map(int, a.args[1:])
        for hit in world.find(needle, x, z, r)[:200]:
            print(*hit)
    return 0


if __name__ == '__main__':
    sys.exit(main())
