#!/usr/bin/env python3
"""Audit frame recipes and emit direct ingredient bills, not panel or upstream costs.

Run with --root pointing at a complete candidate; --output selects the CSV path.
Tags are left as tags: their members and acquisition depend on the loaded pack.
"""
import argparse
import ast
from collections import Counter
import csv
import json
import math
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
DATA = Path('mods/exile-core/src/main/resources/data/exile_core')
TIERS = {
    'primitive': (0, 2, ['WSW', 'LFL'], {'W':'minecraft:planks','S':'minecraft:stone_crafting_materials','L':'c:leathers'}),
    'brass': (1, 4, ['RPR', 'SFS', 'RPR'], None),
    'bronze': (3, 4, ['SRRS', 'PF P', 'SRRS'], None),
    'steel': (4, 6, ['SRRS', 'RPFR', 'R PR', 'SRRS'], None),
    'cobalt': (5, 8, ['SRPRS', 'RR RR', 'P F P', 'RR RR', 'SRPRS'], None),
    'duratium': (8, 12, ['SRPPRS', 'RSRRSR', 'PRF RP', 'PR  RP', 'RSRRSR', 'SRPPRS'], None),
}


def read(path):
    return json.loads(path.read_text())


def sites(path):
    tree = ast.parse(path.read_text(), filename=str(path))
    for node in tree.body:
        if isinstance(node, ast.Assign) and any(isinstance(t, ast.Name) and t.id == 'SITES' for t in node.targets):
            return ast.literal_eval(node.value)
    raise ValueError('SITES missing from site_frames.py')


def run(root, output):
    data = root / DATA
    ladder = read(data / 'exile/station_ladders/joinery.json')['tiers']
    gates = {e['id']: e for e in read(data / 'exile/progression/frameworks.json')['entries']}
    with (root / 'docs/multiblocks/frame_layouts.csv').open(newline='') as f:
        layouts = list(csv.DictReader(f))
    site_names = sites(root / 'tools/multiblocks/site_frames.py')
    issues = []
    recipes = {}
    for grade, (act, count, pattern, expected) in TIERS.items():
        path = data / 'recipe' / (grade + '_machine_frame.json')
        recipe = read(path)
        rid = 'exile_core:' + path.stem
        result = recipe['result']
        if expected is None:
            expected = {k: 'c:' + name + '/' + grade for k, name in [('R','rods'),('P','plates'),('S','screws')]}
        prior = 'wooden_frame' if grade == 'primitive' else tuple(TIERS)[tuple(TIERS).index(grade)-1] + '_machine_frame'
        expected = {**expected, 'F': 'item:exile_core:' + prior}
        actual = {k: v.get('tag', 'item:' + v.get('item', '')) for k, v in recipe['key'].items()}
        if recipe.get('type') != 'exile_core:shaped' or recipe['pattern'] != pattern or result != {'id': rid, 'count': count} or actual != expected:
            issues.append(f'{rid}: recipe differs from six-tier specification: {recipe}')
        width = max(map(len, recipe['pattern']))
        height = len(recipe['pattern'])
        station = next((t for t in ladder if t['ring'] >= max(width, height)), None)
        if station is None:
            raise ValueError(f'{rid}: no station ring fits {width}x{height}')
        progression = gates.get(rid)
        if progression is None:
            issues.append(f'{rid}: missing progression entry')
        elif progression.get('act') != act:
            issues.append(f'{rid}: progression act {progression.get("act")} differs from requested {act}')
        # Progression metadata uses exile: station IDs; preserve both raw values.
        if progression and progression.get('station', '').split(':')[-1] != station['station'].split(':')[-1]:
            issues.append(f'{rid}: progression station {progression.get("station")} differs from ladder {station["station"]}')
        counts = Counter(c for row in recipe['pattern'] for c in row if c != ' ')
        if set(counts) != set(recipe['key']):
            issues.append(f'{rid}: unused or undefined recipe keys')
        recipes[grade] = (rid, result['count'], counts, recipe['key'], station, progression or {})
    ids = [r['id'] for r in layouts]
    if len(ids) != len(set(ids)):
        issues.append('duplicate layout IDs')
    found_sites = {r['id'].split(':', 1)[-1].split('/')[-1] for r in layouts} & set(site_names)
    designs = set(read(data / 'exile/interface_frames.json')) | set(read(data / 'exile/site_frames.json'))
    if set(ids) != designs or found_sites != set(site_names):
        issues.append(f'coverage: {len(layouts)} layouts; sites found {len(found_sites)}; missing {sorted(set(site_names)-found_sites)}')
    fields = ['design_id','kind','size','design','grade','frames','recipe_id','yield','batches','crafted','excess','line_item_costs','recipe_act','progression_station','progression_skill','progression_level','station','station_grade','station_ring','station_act','station_skill','station_level','station_workroom','station_parts','station_formed']
    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open('w', newline='') as f:
        writer = csv.DictWriter(f, fieldnames=fields, lineterminator='\n')
        writer.writeheader()
        for row in layouts:
            grade = row['grade']
            rid, yield_, counts, keys, station, progression = recipes[grade]
            frames = int(row['frames'])
            batches = math.ceil(frames / yield_)
            costs = '; '.join(f'{batches * counts[k]} {"#" + v["tag"] if "tag" in v else v["item"]}' for k, v in sorted(keys.items()))
            writer.writerow(dict(design_id=row['id'],kind='site' if row['id'].split(':',1)[-1].split('/')[-1] in site_names else 'formed',size=row['size'],design=row['design'],grade=grade,frames=frames,recipe_id=rid,batches=batches,crafted=batches*yield_,excess=batches*yield_-frames,line_item_costs=costs,recipe_act=progression.get('act',''),progression_station=progression.get('station',''),progression_skill=progression.get('skill',''),progression_level=progression.get('level',''),station=station['station'],station_grade=station['grade'],station_ring=station['ring'],station_act=station['act'],station_skill=station['skill'],station_level=station['level'],station_workroom=station['workroom'],station_parts='; '.join(station['parts']),station_formed=station.get('formed','')) | {'yield': yield_})
    for issue in issues:
        print('DISCREPANCY:', issue, file=sys.stderr)
    print(f'{len(layouts)} layouts, {len(found_sites)} sites; {len(issues)} discrepancies. Direct ingredients only; tag availability, upstream recipes and real unlocks require separate evidence.', file=sys.stderr)
    return bool(issues)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--root', type=Path, default=ROOT)
    parser.add_argument('--output', type=Path, default=ROOT / 'docs/multiblocks/frame-prices.csv')
    args = parser.parse_args()
    try:
        return int(run(args.root.resolve(), args.output))
    except (OSError, ValueError, KeyError, TypeError, SyntaxError) as exc:
        print(f'frame economy: {exc}', file=sys.stderr)
        return 2

if __name__ == '__main__':
    sys.exit(main())
