#!/usr/bin/env python3
"""Which Amendments wall-lantern states saves actually use (#2873, docs/memory-budget.md).

    python3 -I tools/perf/wall_lanterns.py WORLD_DIR [WORLD_DIR ...] [--states 1536] [--bytes 450]

Every Amendments wall lantern (`amendments:wall_lantern`, `amendments:<mod>/wall_<x>_lantern`) registers 1,536 states:
facing 4 x attachment 6 x lit 2 x light_level 16 x waterlogged 2. This reads each world's region files (every
`region/` folder under WORLD_DIR, so the Nether and other dimensions count too) and prints, per wall-lantern block
found, how many are placed and which `light_level` values they hold. That says how far `light_level` could narrow
without changing a placed lantern's light. It ends with the registry estimate: states per lantern times the heap a state
costs (`--bytes`, the 400 to 500 bytes docs/memory-budget.md gives), as is and with light_level cut to the values seen.
Reads only; no third-party packages (the NBT reader is tools/structures/templates.py's).
"""
import argparse
import collections
import os
import re
import struct
import sys
import zlib

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'structures'))
from templates import read_nbt  # noqa: E402

WALL_LANTERN = re.compile(r'^amendments:(?:[a-z0-9_.-]+/)?wall_[a-z0-9_]*lantern$')
LIGHT_LEVELS = 16


def palette_counts(section):
    """(palette, counts) of a chunk section's block states: how many of its 4,096 blocks are each palette entry."""
    states = section.get('block_states') or {}
    palette = states.get('palette') or []
    data = states.get('data')
    if len(palette) <= 1 or not data:
        return palette, [4096] * len(palette)
    bits = max(4, (len(palette) - 1).bit_length())
    per = 64 // bits
    mask = (1 << bits) - 1
    counts = [0] * len(palette)
    seen = 0
    for word in data:
        word &= (1 << 64) - 1  # NBT longs are signed
        for _ in range(per):
            if seen == 4096:
                break
            i = word & mask
            if i < len(counts):
                counts[i] += 1
            word >>= bits
            seen += 1
    return palette, counts


def chunks(region_path):
    """Each chunk's decompressed NBT bytes in one .mca file (gzip, zlib or none; LZ4 and external chunks skipped)."""
    with open(region_path, 'rb') as f:
        raw = f.read()
    if len(raw) < 8192:
        return
    for i in range(1024):
        loc = struct.unpack('>I', raw[i * 4:i * 4 + 4])[0]
        offset, sectors = (loc >> 8) * 4096, loc & 0xFF
        if not offset or not sectors or offset + 5 > len(raw):
            continue
        length, kind = struct.unpack('>IB', raw[offset:offset + 5])
        body = raw[offset + 5:offset + 4 + length]
        try:
            if kind == 2:
                yield zlib.decompress(body)
            elif kind == 1:
                yield zlib.decompress(body, 16 + zlib.MAX_WBITS)
            elif kind == 3:
                yield body
        except zlib.error:
            continue


def scan(worlds):
    """{block: Counter(light_level -> placed)} and {block: Counter((lit, light_level) -> placed)} over the worlds."""
    levels = collections.defaultdict(collections.Counter)
    lit = collections.defaultdict(collections.Counter)
    for world in worlds:
        for root, _, files in os.walk(world):
            if os.path.basename(root) != 'region':
                continue
            for name in files:
                if not name.endswith('.mca'):
                    continue
                for chunk in chunks(os.path.join(root, name)):
                    if b'wall_' not in chunk or b'lantern' not in chunk:
                        continue  # most chunks: no parse
                    for section in read_nbt(chunk).get('sections', []):
                        palette, counts = palette_counts(section)
                        for entry, n in zip(palette, counts):
                            block = entry.get('Name', '')
                            if n and WALL_LANTERN.match(block):
                                props = entry.get('Properties', {})
                                level = props.get('light_level', '?')
                                levels[block][level] += n
                                lit[block][(props.get('lit', '?'), level)] += n
    return levels, lit


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('worlds', nargs='+')
    ap.add_argument('--states', type=int, default=1536, help='states per wall lantern now')
    ap.add_argument('--bytes', type=int, default=450, help='heap per block state, bytes')
    ap.add_argument('--lanterns', type=int, default=44, help='wall lanterns registered (census)')
    a = ap.parse_args()
    levels, lit = scan(a.worlds)
    used = set()
    print('block\tplaced\tlight_level values (placed)\tlit,level (placed)')
    for block in sorted(levels):
        c = levels[block]
        used.update(c)
        print(f'{block}\t{sum(c.values())}\t'
              + ' '.join(f'{k}:{v}' for k, v in sorted(c.items(), key=lambda kv: str(kv[0]).zfill(2)))
              + '\t' + ' '.join(f'{k[0]},{k[1]}:{v}' for k, v in sorted(lit[block].items())))
    if not levels:
        print('(no wall lanterns placed in these worlds)')
    now = a.lanterns * a.states
    per_level = a.states // LIGHT_LEVELS
    kept = max(1, len(used))
    narrowed = a.lanterns * per_level * kept
    mb = a.bytes / 1e6
    print(f'\nregistry: {a.lanterns} wall lanterns x {a.states} states = {now} states, about {now * mb:.0f} MB')
    print(f'light_level values seen anywhere: {sorted(used, key=lambda v: str(v).zfill(2)) or "none"}')
    print(f'narrowed to {kept} value(s): {narrowed} states, about {narrowed * mb:.0f} MB '
          f'(saves about {(now - narrowed) * mb:.0f} MB)')


if __name__ == '__main__':
    main()
