#!/usr/bin/env python3
"""Read-only resource inventory; resource files are not registry evidence."""
import argparse
import collections
import hashlib
import io
import json
import subprocess
import zipfile

PREFIX = 'assets/exile_core/'
ROOT = 'mods/exile-core/src/'


def compare(pack, revision):
    with open(pack, 'rb') as f:
        data = f.read()
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        with zipfile.ZipFile(io.BytesIO(archive.read('overrides/mods/exile_core.jar'))) as jar:
            old = {n: jar.read(n) for n in jar.namelist()
                   if n.startswith(PREFIX) and n.endswith('.json')}
    paths = subprocess.check_output(['git', 'ls-tree', '-r', '--name-only', revision, ROOT], text=True).splitlines()
    current = {p.split('/resources/', 1)[1] for p in paths if '/resources/' in p}
    result = {'pack_sha256': hashlib.sha256(data).hexdigest(), 'revision': revision, 'differences': {}}
    for kind in ('blockstates', 'models/item'):
        names = sorted(n for n in old if n.startswith(PREFIX + kind + '/') and n not in current)
        rows = []
        for name in names:
            obj = json.loads(old[name])
            if kind == 'models/item':
                parent = obj.get('parent')
                category = ('generated item' if parent == 'minecraft:item/generated' else
                            'handheld item' if parent == 'minecraft:item/handheld' else
                            'block parent' if isinstance(parent, str) and ':block/' in parent else
                            'other parent' if parent else 'no parent')
            else:
                category = 'multipart' if 'multipart' in obj else 'variants' if 'variants' in obj else 'other'
            rows.append({'id': name[len(PREFIX + kind + '/'):-5], 'category': category})
        result['differences'][kind] = {'counts': dict(sorted(collections.Counter(r['category'] for r in rows).items())), 'rows': rows}
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('pack')
    parser.add_argument('--revision', default='HEAD', help='Git revision to compare (default HEAD)')
    args = parser.parse_args()
    print(json.dumps(compare(args.pack, args.revision), indent=2))


if __name__ == '__main__':
    main()
