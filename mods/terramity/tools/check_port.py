"""Static checks on the port's resources, standing in for a boot while boot tests are paused (#632).

    python3 -I mods/terramity/tools/check_port.py

Checks that every block in blocks.json has a blockstate, an item model and a loot table; that every model, parent and
texture a blockstate reaches exists here or in vanilla; that every template pool piece, structure set and biome tag a
kept structure names exists; that every terramity placed feature a biome lists exists; that every recipe and loot
entry names something registered; and that every lang key is used. Exits 1 on any problem.
"""
import json
import re
import sys
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / 'src/main/resources'
A, D = RES / 'assets/terramity', RES / 'data/terramity'
problems = []


def load(p):
    try:
        return json.loads(p.read_text())
    except (OSError, ValueError) as e:
        problems.append(f'{p.relative_to(RES)}: {e}')
        return {}


def refs(obj):
    if isinstance(obj, dict):
        for v in obj.values():
            yield from refs(v)
    elif isinstance(obj, list):
        for v in obj:
            yield from refs(v)
    elif isinstance(obj, str) and obj.startswith('terramity:'):
        yield obj.split(':', 1)[1]


def check_model(path, seen):
    if path in seen:
        return
    seen.add(path)
    model = A / 'models' / f'{path}.json'
    if not model.exists():
        problems.append(f'missing model terramity:{path}')
        return
    data = load(model)
    parent = data.get('parent', '')
    if parent.startswith('terramity:'):
        check_model(parent.split(':', 1)[1], seen)
    for ref in refs(data.get('textures', {})):
        if not (A / 'textures' / f'{ref}.png').exists():
            problems.append(f'{model.relative_to(RES)}: missing texture terramity:{ref}')


def main():
    table = load(RES / 'terramity/port/blocks.json')
    keep = load(Path(__file__).resolve().parent / 'keep.json')
    blocks = [r['id'] for r in table['blocks']] + keep.get('blocks', [])
    registered = set(blocks) | set(keep.get('items', [])) | set(keep.get('entities', [])) | set(keep.get('fluids', []))
    seen = set()
    for b in blocks:
        bs = A / 'blockstates' / f'{b}.json'
        if not bs.exists():
            problems.append(f'{b}: no blockstate')
            continue
        for r in refs(load(bs)):
            check_model(r, seen)
        check_model(f'item/{b}', seen)
        if not (D / 'loot_table/blocks' / f'{b}.json').exists():
            problems.append(f'{b}: no loot table')
    for model in (A / 'models').rglob('*.json'):
        check_model(model.relative_to(A / 'models').with_suffix('').as_posix(), seen)
    for p in list(D.glob('recipe/*.json')) + list(D.glob('loot_table/**/*.json')):
        for r in set(refs(load(p))):
            if '/' not in r and r not in registered:
                problems.append(f'{p.relative_to(RES)}: names unregistered terramity:{r}')
    for st in D.glob('worldgen/structure/*.json'):
        sid = st.stem
        s = load(st)
        if not (D / 'worldgen/structure_set' / f'{sid}.json').exists():
            problems.append(f'structure {sid}: no structure set')
        tag = s.get('biomes', '')
        if tag.startswith('#terramity:') and not (D / 'tags/worldgen/biome' / f'{tag[11:]}.json').exists():
            problems.append(f'structure {sid}: no biome tag {tag}')
        pool = s.get('start_pool', '')
        if not (D / 'worldgen/template_pool' / f'{pool.split(":", 1)[1]}.json').exists():
            problems.append(f'structure {sid}: no start pool {pool}')
    for pool in D.glob('worldgen/template_pool/**/*.json'):
        for el in load(pool).get('elements', []):
            loc = el['element'].get('location', '')
            if loc.startswith('terramity:') and not (D / 'structure' / f'{loc[10:]}.nbt').exists():
                problems.append(f'{pool.relative_to(RES)}: no piece {loc}')
    for biome in D.glob('worldgen/biome/*.json'):
        for step in load(biome).get('features', []):
            for f in step:
                if f.startswith('terramity:') and not (D / 'worldgen/placed_feature' / f'{f[10:]}.json').exists():
                    problems.append(f'{biome.stem}: no placed feature {f}')
    for pf in D.glob('worldgen/placed_feature/*.json'):
        f = load(pf).get('feature', '')
        if f.startswith('terramity:') and not (D / 'worldgen/configured_feature' / f'{f[10:]}.json').exists():
            problems.append(f'{pf.stem}: no configured feature {f}')
    lang = load(A / 'lang/en_us.json')
    for k in lang:
        m = re.match(r'(block|item|entity)\.terramity\.(\w+)$', k)
        if m and m.group(2) not in registered:
            problems.append(f'lang key {k} names nothing registered')
    for b in blocks:
        if f'block.terramity.{b}' not in lang:
            problems.append(f'{b}: no en_us name')
    for p in problems:
        print(p)
    print(f'{len(problems)} problems; {len(blocks)} blocks, {len(list(D.glob("worldgen/structure/*.json")))} structures')
    sys.exit(1 if problems else 0)


if __name__ == '__main__':
    main()
