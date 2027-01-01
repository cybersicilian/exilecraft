#!/usr/bin/env python3
"""Validate the material inventory and emit its implemented mixer recipes."""
import argparse
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TABLE = ROOT / 'datapacks/exile-progression/data/exile_core/exile/materials/materials.json'
PACK = ROOT / 'datapacks/exile-progression/data'
DESIGN = ROOT / 'tools/encyclopedia/src/materials.md'
TINKERS = ROOT / 'mods/exile-tinkers/src/main/resources/data'
ORE_TABLE = ROOT / 'datapacks/exile-ores/data/exile_ores/ore_table.json'


def slug(name):
    return re.sub(r'[^a-z0-9]+', '_', name.lower()).strip('_')


def design_names(text, start, end):
    section = text.split(start, 1)[1].split(end, 1)[0]
    lines = [line for line in section.splitlines() if line.startswith('|')][2:]
    return {slug(line.split('|')[1].strip().split(' (')[0]) for line in lines}


def recipe(row):
    ingredients = []
    for item in row['ingredients']:
        ingredients.extend([{'tag': item['tag']}] * item['count'])
    return {'type': 'create:mixing', 'heat_requirement': row['heat'],
            'ingredients': ingredients, 'results': [{'id': row['result'], 'count': row['count']}]}


def recipe_path(row):
    namespace, path = row['recipe_id'].split(':', 1)
    return PACK / namespace / 'recipe' / (path + '.json')


def validate(data, design, ore_table):
    errors = []
    if data.get('version') != 1:
        errors.append('unsupported table version')
    for section in ('materials', 'ores', 'alloys'):
        ids = [row['id'] for row in data[section]]
        if len(ids) != len(set(ids)):
            errors.append(f'duplicate {section} row')
    for section, start, end in [('materials', '## Metals and alloys', '**Slime islands'),
                                 ('ores', '## Ores and minerals', 'Story materials from')]:
        expected = design_names(design, start, end)
        actual = {row.get('design_id', row['id']) for row in data[section]}
        errors.extend(f'{section}: missing {name}' for name in sorted(expected - actual))
    actual_ores = {row.get('ore_table', row['id']) for row in data['ores']}  # 'ore_table': the ore table's name
    errors.extend(f'ore table: missing {row["name"]}' for row in ore_table['ores'] if row['name'] not in actual_ores)
    material_ids = {row['id'] for row in data['materials']}
    results, recipes = set(), set()
    for row in data['alloys']:
        if row['id'] not in material_ids:
            errors.append(f'alloy {row["id"]}: missing material row')
        if row['result'] in results or row['recipe_id'] in recipes:
            errors.append(f'alloy {row["id"]}: duplicate result or recipe id')
        results.add(row['result']); recipes.add(row['recipe_id'])
        if not row['ingredients'] or any(i['count'] <= 0 for i in row['ingredients']) or row['count'] <= 0:
            errors.append(f'alloy {row["id"]}: invalid quantities')
    return errors


def tinkers_materials(root=TINKERS):
    return {p.stem for p in root.glob('*/tinkering/materials/*/*.json')}


def tinkers_coverage(data, names):
    """(errors, pending rows, cut-but-still-defined) for Tinkers materials"""
    cov = data.get('tinkers_coverage', {})
    listed = {n for key in ('cut', 'organic_or_stone', 'pending') for n in cov.get(key, [])}
    signatures = cov.get('part_signatures', {})
    listed.update(signatures)
    rows = {row['id'] for row in data['materials']}
    errors = [f'tinkers material {n}: no materials row or coverage entry' for n in sorted(names - rows - listed)]
    # Treat unmodelled chemistry and verified component functions as independent evidence.
    root = TINKERS / 'exile_tinkers/tinkering/materials'
    for name in sorted(names & signatures.keys()):
        try:
            stats = json.loads((root / 'stats' / (name + '.json')).read_text())['stats']
            traits = json.loads((root / 'traits' / (name + '.json')).read_text())['default']
            definition = json.loads((root / 'definition' / (name + '.json')).read_text())
            signature = ','.join(sorted(stats)) + ' | ' + ','.join(sorted(t['name'] for t in traits))
            if definition.get('hidden', False) or not stats or not traits or signature != signatures[name]:
                errors.append(f'tinkers material {name}: part signature changed')
        except (OSError, KeyError, ValueError):
            errors.append(f'tinkers material {name}: incomplete part declaration')
    # Cut materials still shipping stats files, and metals owed a row, are reported, not failed (#52).
    return errors, sorted(set(cov.get('pending', [])) & names), sorted(set(cov.get('cut', [])) & names)


def duplicate_mixer_recipes(data, pack):
    """Audit local datapack mixer recipes for competing outputs, not upstream jars."""
    expected = {r['result']: r['recipe_id'] for r in data['alloys']}
    found = {output: [] for output in expected}
    for path in pack.glob('*/recipe/**/*.json'):
        body = json.loads(path.read_text())
        if body.get('type') != 'create:mixing':
            continue
        if any(c.get('type') == 'neoforge:false' for c in body.get('neoforge:conditions', [])):
            continue
        for result in body.get('results', []):
            if isinstance(result, dict) and result.get('id') in found:
                found[result['id']].append(str(path.relative_to(pack)))
    return [f'{output}: multiple local mixer recipes: {", ".join(paths)}'
            for output, paths in found.items() if len(paths) > 1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write', action='store_true', help='write generated recipes')
    args = parser.parse_args()
    data = json.loads(TABLE.read_text())
    errors = validate(data, DESIGN.read_text(), json.loads(ORE_TABLE.read_text()))
    if errors:
        print('\n'.join(errors))
        return 1
    for row in data['alloys']:
        path = recipe_path(row)
        expected = recipe(row)
        if args.write:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(json.dumps(expected, indent=2) + '\n')
        elif not path.exists() or json.loads(path.read_text()) != expected:
            errors.append(f'{row["recipe_id"]}: generated recipe differs')
    errors.extend(duplicate_mixer_recipes(data, PACK))
    cover_errors, pending, uncut = tinkers_coverage(data, tinkers_materials())
    errors.extend(cover_errors)
    if errors:
        print('\n'.join(errors))
        return 1
    if pending:
        print(f'pending rows (#52): {", ".join(pending)}')
    if uncut:
        print(f'cut but still defined (#52): {", ".join(uncut)}')
    print(f'OK: {len(data["materials"])} material rows, {len(data["ores"])} ore rows, {len(data["alloys"])} generated mixer recipes')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
