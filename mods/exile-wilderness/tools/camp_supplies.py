"""Add dated local suppliers to the ordinary roll of each generated Wilderness chest."""
from functools import cache
import json
from pathlib import Path


@cache
def schedules():
    return json.loads(Path(__file__).with_suffix('.json').read_text())


def stock(name, pool):
    rows = schedules()[name].copy()
    for entry in pool['entries']:
        choice = rows.pop(entry.get('name'), None)
        if choice is None:
            continue
        functions = entry.setdefault('functions', [])
        if entry['type'] != 'minecraft:item' or any(f['function'] != 'minecraft:set_count' for f in functions):
            raise ValueError(f'{name} needs a plain supply slot for {entry}')
        branch = {'function': 'exile_core:field_supply', 'item': choice['item'], 'limit': choice['limit']}
        conditions = []
        if choice['act']:
            conditions.append({'condition': 'exile_core:player_act', 'act': choice['act']})
        if choice['chance'] < 1:
            conditions.append({'condition': 'minecraft:random_chance', 'chance': choice['chance']})
        if conditions:
            branch['conditions'] = conditions
        functions.append(branch)
    if rows:
        raise ValueError(f'{name} has no source for {sorted(rows)}')
