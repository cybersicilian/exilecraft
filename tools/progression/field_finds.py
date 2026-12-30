"""Validate hunter substitutions against the effective entity tables and the same item index as shops."""
from __future__ import annotations

import json
from pathlib import Path

from trade_stock import CORE, RETIRED
import world

# Deliberately small. Expanding this list needs a review of the loss to ordinary kills.
COMMON = {'minecraft:' + item for item in (
    'basalt blaze_powder bone bone_meal charcoal coal cobblestone cod copper_ingot feather flint gunpowder '
    'iron_ingot iron_nugget kelp magma_cream paper quartz raw_copper raw_iron rotten_flesh slime_ball string '
    'sugar wheat_seeds').split()}


def items(tree):
    if isinstance(tree, dict):
        if tree.get('type') in ('minecraft:item', 'item'):
            yield tree['name']
        for child in tree.values():
            yield from items(child)
    elif isinstance(tree, list):
        for child in tree:
            yield from items(child)


def inspect(mob, rule, table, pack):
    if mob in pack.retired_mobs:
        raise ValueError(f'{mob} is a retired or replaced species')
    source = rule['from']
    drops = set(items(table))
    if source not in COMMON or source not in drops or not rule['finds']:
        raise ValueError(f'{mob} needs an existing plain supply, got {source}')
    if any(i.endswith('_bead') or ':music_disc' in i or i == 'minecraft:painting' for i in drops):
        raise ValueError(f'{mob} carries special spoils')
    previous = -1
    for tier in rule['finds']:
        item, act = tier['item'], tier['act']
        row = pack.last.get(item, {})
        if (item in drops or item.startswith('minecraft:') or item not in pack.item_models
                or row.get('change') in RETIRED or not row.get('act', '').isdigit()
                or 'worldgen only' in row.get('gate', '').lower()):
            raise ValueError(f'{mob} needs a distinct, live pack item, got {item}')
        if type(act) is not int or not previous < act <= 10 or int(row['act']) > act:
            raise ValueError(f'{mob} cannot give {item} at act {act}')
        drops.add(item)
        previous = act


def check(pack):
    seen = set()
    for path in sorted((CORE / 'exile/field_finds').glob('*.json')):
        for mob, rule in json.loads(path.read_text()).items():
            if mob in seen:
                yield f'{path.name} repeats {mob}'
                continue
            seen.add(mob)
            ns, name = mob.split(':')
            override = Path(world.DP) / ns / 'loot_table/entities' / (name + '.json')
            table = (json.loads(override.read_text()) if override.is_file()
                     else pack.entity_loot.get(f'{ns}:entities/{name}'))
            try:
                inspect(mob, rule, table, pack)
            except ValueError as err:
                yield str(err)
    if not seen:
        yield 'Missing field finds'
