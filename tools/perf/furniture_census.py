"""Read an isolated Tester's managed release and validate a full QA census against StateCensus."""
import argparse
from collections import Counter, defaultdict
import hashlib
import json
import os
from pathlib import Path


def verify_owners(game, expected):
    manifest = (game.parent / '.content.json').read_bytes()
    marker = json.loads((game.parent / '.exilecraft-release.json').read_bytes())
    if hashlib.sha256(manifest).hexdigest() != expected or marker['sha256'] != expected:
        raise ValueError('release manifest does not match operator pin')
    data = json.loads(manifest)
    if data['dependencies'] != {'minecraft': '1.21.1', 'neoforge': '21.1.267'}:
        raise ValueError('recheck loader and parser versions')
    print(data['versionId'], expected)
    owners = {}
    for prefix in ('everycomp-', 'handcrafted-', 'moonlight-', 'modernfix-', 'ferritecore-',
                   'amendments-', 'mcw-lights-'):
        [entry] = [e for e in data['files'] if e['path'].startswith('mods/' + prefix)]
        owners[entry['path']] = 'sha512', entry['hashes']['sha512']
    for name in ('mods/exile_core.jar', 'mods/exile_compat.jar'):
        [digest] = [digest for path, digest, size in data['overrides'] if path == name]
        owners[name] = 'sha256', digest
    for path, (algorithm, digest) in owners.items():
        file = game / path
        if file.resolve().parent != (game / 'mods').resolve():
            raise ValueError(path)
        with file.open('rb') as source:
            if hashlib.file_digest(source, algorithm).hexdigest() != digest:
                raise ValueError(f'owner mismatch {path}')
        print(path, algorithm, digest[:16])


def read_rows(lines):
    header, *rows = lines.splitlines()
    if header != 'block\tstates':
        raise ValueError('expected block census')
    blocks = {}
    for line in rows:
        block, count = line.split('\t')
        if block in blocks or int(count) < 1 or block.count(':') != 1:
            raise ValueError(line)
        blocks[block] = int(count)
    return blocks


def reconcile(stock, full):
    namespaces, top = stock.strip().split('\n\n')
    header, *lines = namespaces.splitlines()
    if header != 'namespace\tblocks\tstates\titems':
        raise ValueError(header)
    expected = {}
    for line in lines:
        ns, count, states, _ = line.split('\t')
        if int(count):
            expected[ns] = (int(count), int(states))
    individual = read_rows(top)
    print('blocks', sum(n for n, _ in expected.values()), 'states', sum(s for _, s in expected.values()),
          'ranked', len(individual))
    for ns, totals in sorted(expected.items(), key=lambda x: -x[1][1])[:10]:
        print(ns, *totals)
    for block, states in list(individual.items())[:10]:
        print(block, states)
    if full is None:
        print('top list only, no family state totals')
        return
    blocks = read_rows(full)
    counts, sums = Counter(), Counter()
    for block, states in blocks.items():
        ns = block.split(':')[0]
        counts[ns] += 1
        sums[ns] += states
    if expected != {ns: (counts[ns], sums[ns]) for ns in counts} or not individual.items() <= blocks.items():
        raise ValueError('full census inconsistent with namespace or ranked block data')
    by_module = defaultdict(list)
    for block, states in blocks.items():
        if block.startswith('everycomp:'):
            by_module[block.split('/')[0]].append(states)
    for module, sizes in sorted(by_module.items()):
        print(module, len(sizes), sum(sizes))
    return set(blocks)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('game', type=Path)
    parser.add_argument('sha256', help='full operator pin for .content.json')
    parser.add_argument('--full', type=Path, help='FurnitureProbe.census output from the same run')
    args = parser.parse_args()
    verify_owners(args.game, args.sha256)
    stock = (args.game / 'logs/exile-blockstates.tsv').read_text()
    blocks = reconcile(stock, args.full.read_text() if args.full else None)
    base = args.game / 'dynamic-resource-pack-cache/everycomp-dynamic_resources/assets/everycomp'
    if blocks is not None:
        root = base / 'blockstates'
        ids = {'everycomp:' + p.relative_to(root).with_suffix('').as_posix() for p in root.rglob('*.json')}
        registry = {block for block in blocks if block.startswith('everycomp:')}
        for label, diff in [('registryOnly', registry - ids), ('generatedOnly', ids - registry)]:
            print(label, len(diff), *sorted(diff)[:10])
    for name in ('blockstates', 'models', 'textures', 'blockstates/hc', 'models/block/hc'):
        folder = base / name
        if not folder.is_dir():
            raise FileNotFoundError(folder)
        count = sum(len(files) for _, _, files in os.walk(folder, onerror=fail))
        print(name, count)


def fail(error):
    raise error


if __name__ == '__main__':
    main()
