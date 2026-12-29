"""Build client browsing groups from the pack's Chipped looks, food variety rows and pinned mechanism models."""
import argparse
from collections import defaultdict
import json
from catalogue_parts import looks, models, parts
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / 'mods/exile-core/src/main/resources'
EXILE = CORE / 'data/exile_core/exile'
OUT = CORE / 'assets/exile_core/catalogue_groups.json'
LOOKS = ROOT / 'datapacks/exile-progression/data/chipped/tags/item/exile'
SHAPES = ('dining_bench', 'side_table', 'fancy_bed', 'chair', 'bench', 'table',
          'couch', 'cushion', 'counter', 'cupboard', 'drawer', 'shelf', 'nightstand', 'desk')


def entries(folder):
    for f in sorted((EXILE / folder).glob('*.json')):
        for key, value in json.loads(f.read_text()).items():
            if not key.startswith('_') and isinstance(value, dict):
                yield key, value


def mechanisms():
    """Read the pinned model ids. Only strip material, keeping the entire working part and orientation."""
    finish = ("andesite", "brass", "copper", "industrial_iron", "railway", "refined_radiance",
              "shadow_steel", "weathered_iron", "zinc")
    for part in sorted(models("create-encased", "createcasing")):
        if 'creative' in part or '/' in part or part.endswith('_sheet'):
            continue
        key = 'createcasing:' + part
        for wheel in ('large_cogwheel', 'cogwheel', 'shaft'):
            if part.endswith('_' + wheel):
                shell = 'encased_' if '_encased_' in part else ''
                yield key, 'kinetics/' + shell + wheel
                break
        else:
            vertical = part.startswith('vertical_')
            plain = part.removeprefix('vertical_')
            for casing in finish:
                if plain.startswith(casing + '_'):
                    verb = plain[len(casing) + 1:]
                    yield key, 'kinetics/' + ('vertical_' if vertical else '') + verb
                    break


def groups():
    rows = dict(entries('furniture'))
    keys = dict(mechanisms())
    # These three modules combine inside one wearable. The basic handheld stays separate.
    for item in ('ae2:wireless_crafting_terminal', 'ae2wtlib:wireless_pattern_access_terminal',
                 'ae2wtlib:wireless_pattern_encoding_terminal', 'ae2wtlib:wireless_universal_terminal'):
        keys[item] = 'storage/wireless_terminal'
    for source in (looks(LOOKS), parts()):
        for key, group in source:
            existing = keys.setdefault(key, group)
            if existing != group:
                raise ValueError(f'{key} belongs to {existing} and {group}')
    # Bring the basic Create part into the same chooser as its skins.
    originals = models('create', 'create')
    for group in set(keys.values()):
        if group.startswith('kinetics/'):
            job = group.split('/')[1]
            part = {'press': 'mechanical_press', 'mixer': 'mechanical_mixer'}.get(job, job)
            if part in originals:
                keys['create:' + part] = group

    for key, row in entries('foods'):
        if row.get('variety'):
            keys[key] = 'food/' + row['variety']
    for key in rows:
        if key.startswith('handcrafted:'):
            for shape in SHAPES:
                if key.endswith('_' + shape):
                    keys[key] = shape
                    break
        if key.startswith("furniture:") and key.endswith(("_bench", "_desk_chair")):
            keys[key] = 'chair' if key.endswith('_desk_chair') else 'bench'
        if key.startswith("furniture:lamp_wall_"):
            keys[key] = 'wall_lamp'
        if key.startswith("furniture:sofa_"):
            keys[key] = 'sofa'
    for shape in ('bench', 'chair', 'table', 'lamp', 'curtain', 'awning'):
        for f in sorted(LOOKS.glob('*_' + shape + '.json')):
            for item in json.loads(f.read_text())['values']:
                key = item['id'] if isinstance(item, dict) else item
                if key in keys and keys[key] != shape:
                    raise ValueError(f'{key} belongs to {shape} and {keys[key]}')
                keys[key] = shape
    scores = defaultdict(set)
    result = defaultdict(list)
    for key, group in sorted(keys.items()):
        result[group].append(key)
        if group in ('bench', 'chair', 'table', 'fancy_bed', 'lamp'):
            row = rows[key]
            scores[group].add((row['category'], row['value'], row.get('room', 'any')))
    for shape, values in scores.items():
        if len(values) > 1:
            raise ValueError(f'{shape} scores differ by supplier or finish {values}')
    return {k: v for k, v in sorted(result.items()) if len(v) > 1}


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write', action='store_true')
    data = groups()
    rendered = [f'  {json.dumps(k)}: {json.dumps(v)}' for k, v in data.items()]
    text = '{\n "groups": {\n' + ',\n'.join(rendered) + '\n },\n "wood_shapes": ' + json.dumps(SHAPES) + '\n}\n'
    if parser.parse_args().write:
        OUT.write_text(text)
    elif not OUT.exists() or OUT.read_text() != text:
        raise SystemExit('Regenerate with catalogue_groups.py --write')
    print(f'{sum(map(len, data.values()))} variants across {len(data)} groups')
