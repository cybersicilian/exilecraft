#!/usr/bin/env python3
"""Counterfactual client resource census. Never opens a save or modifies the pack."""
import argparse
from collections import Counter, defaultdict
import tomllib
import hashlib
import json
from pathlib import Path
import struct
import zipfile

GROUPS = {
    'Every Compat': {'everycomp'},
    'Handcrafted': {'handcrafted'},
    'Tinkers': {'tconstruct', 'exile_tinkers'},
    'Amendments': {'amendments'},
    'FramedBlocks': {'framedblocks'},
    'Chipped': {'chipped'},
    'Superb Warfare': {'superbwarfare'},
    'CelesTech': {'celestech'},
    'Exile Frontier': {'exile_frontier'},
}
OWNERS = {ns: group for group, namespaces in GROUPS.items() for ns in namespaces}


class Census:
    def __init__(self):
        self.rows = defaultdict(Counter)
        self.seen = set()

    def count(self, path, read):
        parts = path.split('/')
        if len(parts) < 4 or parts[0] != 'assets' or parts[1] not in OWNERS:
            return
        if path in self.seen:
            raise ValueError('Ambiguous source ' + path)
        self.seen.add(path)
        group = OWNERS[parts[1]]
        row = self.rows[group]
        kind = parts[2]
        if kind == 'textures' and path.endswith('.png'):
            data = read()
            if data[:8] != b'\x89PNG\r\n\x1a\n':
                raise ValueError('Expected PNG ' + path)
            w, h = struct.unpack('>II', data[16:24])
            row['sheets'] += 1
            row['rgba'] += 4 * w * h
        if path.endswith('.json'):
            if kind == 'models':
                row['models'] += 1
            elif kind == 'blockstates':
                variants = len(json.loads(read()).get('variants', {}))
                row['variants'] += variants
                if parts[1] == 'everycomp' and parts[3] == 'hc':
                    self.rows['EC furniture']['variants'] += variants
            elif kind in ('animations', 'geo'):
                row[kind] += 1

    def run(self, game, census):
        for path in sorted((game / 'mods').glob('*.jar')):
            with zipfile.ZipFile(path) as jar:
                # Select the owning mod, ignoring cross-mod overrides. Count each ID once.
                meta = 'META-INF/neoforge.mods.toml'
                if meta not in jar.NameToInfo:
                    continue
                ns = tomllib.loads(jar.read(meta).decode('utf-8-sig'))['mods'][0]['modId']
                if ns not in OWNERS:
                    continue
                for name in jar.namelist():
                    if name.endswith('/') or not name.startswith('assets/' + ns + '/'):
                        continue
                    self.count(name, lambda: jar.read(name))
        cache = game / 'dynamic-resource-pack-cache/everycomp-dynamic_resources'
        if not (cache / 'assets/everycomp/blockstates').is_dir():
            raise ValueError('Need a generated Every Compat client cache')
        for folder, _, files in (cache / 'assets/everycomp').walk():
            for file in files:
                path = folder / file
                name = path.relative_to(cache).as_posix()
                if name not in self.seen:
                    self.count(name, path.read_bytes)
        print('Server census SHA256', hashlib.sha256(census.read_bytes()).hexdigest())
        for line in census.read_text().splitlines()[1:]:
            if not line:
                break
            ns, blocks, states, _ = line.split('\t')
            if ns in OWNERS:
                row = self.rows[OWNERS[ns]]
                row.update(blocks=int(blocks), states=int(states))
        print('Single-group omissions, no dependency closure. Registry counts are from the supplied server census.')
        print('group                 blocks   states  models variants sheets  RGBA MiB  geo animations')
        for group in [*GROUPS, 'EC furniture']:
            row = self.rows[group]
            if group == 'EC furniture':
                print('Of Every Compat variants, Handcrafted contributes', row['variants'])
                continue
            if not row['states'] or not row['sheets']:
                raise ValueError('Incomplete data for ' + group)
            print(f"{group:21} {row['blocks']:6} {row['states']:8} {row['models']:7} {row['variants']:8}"
                  f" {row['sheets']:6} {row['rgba']/1048576:9.2f} {row['geo']:4} {row['animations']:5}")


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('game', type=Path)
    parser.add_argument('census', type=Path)
    args = parser.parse_args()
    Census().run(args.game, args.census)
