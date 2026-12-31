"""Replace a portion of plain supplies in structure chests. Preserve the table's own weights, rolls and protections.

The same pass runs on a fresh structure rebuild and on installed source tables (--check). Only the act of the
place determines what can appear. A pool shared between rings must be safe in the earliest one.
"""
from __future__ import annotations

import argparse
from collections import Counter
from functools import lru_cache
import hashlib
import json
from pathlib import Path
import re

from repo_paths import CONTENT_INDEX

CONFIG = Path(__file__).with_suffix('.json')
# Keep ordinary metal supplies common. Outside the Nether, vary the generic scrap used in place of removed gear.
CHANCE = {'iron_ingot': 30, 'gold_ingot': 30, 'copper_ingot': 36, 'obsidian': 30, 'netherite_scrap': 78,
          'ender_pearl': 40, 'paper': 62, 'book': 56, 'string': 66, 'bread': 68}


@lru_cache(maxsize=1)
def catalog():
    return json.loads(CONFIG.read_text())


def validate(book, ledger, present):
    for group, data in book['groups'].items():
        if not data['choices'] or not 1 <= data['limit'] <= 8:
            raise ValueError(f'invalid size or empty group {group}')
        for item in data['choices']:
            row = ledger.get(item, {})
            if (item not in present or row.get('change') in {'merge', 'hide', 'cut'}
                    or not row.get('act', '').isdigit() or int(row['act']) > 10 or item.startswith('minecraft:')):
                raise ValueError(f'{group} requires a live dated pack item, got {item}')
            if 'worldgen only' in row.get('gate', '').lower():
                raise ValueError(f'{group} cannot give a world-only item {item}')
    roles = set(book['defaults'].values())
    for row in book['places']:
        roles.add(row['group'])
        if not row['items'] or re.compile(row['site']).match(''):
            raise ValueError(f'empty place or source for {row["group"]}')
    absent = roles ^ set(book['groups'])
    if absent:
        raise ValueError(f'unknown or unused chest groups {sorted(absent)}')


def check(pack):
    try:
        validate(catalog(), pack.last, pack.item_models)
    except ValueError as exc:
        return [str(exc)]
    return []


def allowed(entry):
    """Never replace named, conditional, enchanted, nested or otherwise special entries."""
    if entry.get('type') != 'minecraft:item' or not entry.get('name', '').startswith('minecraft:'):
        return False
    if set(entry) - {'type', 'name', 'weight', 'quality', 'functions'}:
        return False
    for f in entry.get('functions', []):
        n = f.get('count')
        if f.get('function') != 'minecraft:set_count' or set(f) - {'function', 'count', 'add'} or f.get('add'):
            return False
        if isinstance(n, dict):
            if n.get('type') != 'minecraft:uniform' or not all(isinstance(n.get(k), (int, float)) for k in ('min', 'max')):
                return False
        elif not isinstance(n, (int, float)):
            return False
    return True


def capped(entry, limit):
    """Do not turn a bulk stack into a bulk stack of a more valuable material."""
    functions = []
    for f in entry.get('functions', []):
        n = f['count']
        if isinstance(n, dict):
            n = {**n, 'min': min(n['min'], limit), 'max': min(n['max'], limit)}
            if n['min'] == n['max']:
                n = n['min']
        else:
            n = min(n, limit)
        functions.append({**f, 'count': n})
    return functions


def role(book, tid, region, source):
    for rule in book['places']:
        if source[10:] in rule['items'] and (rule['site'] == region or re.search(rule['site'], tid.partition(':')[2])):
            return rule['group']
    return book['defaults'].get(source)


def pick(choices, act, dates, draw):
    """Prefer the latest suitable supplies while retaining a portion of earlier, everyday finds."""
    eligible = [item for item in choices if item in dates and dates[item] <= act]
    if not eligible:
        return None
    latest = max(dates[item] for item in eligible)
    window = (0, 1, 1, 2)[draw % 4]
    eligible = [item for item in eligible if latest - dates[item] <= window]
    return eligible[(draw // 4) % len(eligible)]


def dress(tid, table, dates, region, floors, book=None):
    """In-place. Only select by stable table, ring, source and slot so re-running cannot replace more goods."""
    book = book or catalog()
    changed = []
    for pool in table.get('pools', []):
        gates = [c for c in pool.get('conditions', []) if c.get('condition') == 'exile_wilderness:ring']
        if pool.get('functions') or len(gates) > 1:
            continue
        rings = gates[0]['rings'] if gates else list(floors)
        act = min(floors[name] for name in rings)
        used = {e.get('name') for e in pool.get('entries', [])}
        for index, entry in enumerate(pool.get('entries', [])):
            if not allowed(entry):
                continue
            old = entry['name']
            group = role(book, tid, region, old)
            if not group:
                continue
            seed = f'{tid}/{act}/{index}/{old}'
            toss = int.from_bytes(hashlib.blake2b(seed.encode(), digest_size=8).digest(), 'big')
            chance = CHANCE.get(old[10:], 56)
            if old == 'minecraft:netherite_scrap' and region == 'the Nether':
                chance = 25
            if toss % 100 >= chance:
                continue
            rule = book['groups'][group]
            choices = rule['choices']
            if old == 'minecraft:netherite_scrap':
                choices = [i for i in choices if dates.get(i, -1) >= act - 1]
            available = [i for i in choices if i not in used]
            new = pick(available, act, dates, toss // 100)
            if new:
                if 'functions' in entry:
                    entry['functions'] = capped(entry, rule['limit'])
                entry['name'] = new
                used.add(new)
                changed.append((act, group, old, new))
    return changed


def floors(place, tier, cfg, act_in):
    if place[1] is not None:
        return {place[0]: act_in(place[1], tier)}
    return {ring['name']: act_in(ring['acts'], tier) for ring in cfg['rings']}


def supplies(generator, registered):
    """Late binding keeps this importable in the manufacturing replay without importing the loot compiler."""
    return {i: generator.LEDGER[i][0] for rule in catalog()['groups'].values() for i in rule['choices']
            if i in generator.LEDGER and generator.LEDGER[i][1] not in {'hide', 'cut', 'merge'}
            and (not registered or i in registered or i.startswith('exile_'))
            and not generator.is_gear(i) and i not in generator.NO_PURPOSE and i not in generator.FILLER}


def candidates(compiler, index):
    # The report describes the last full generation. Resolve the current pins independently for partial runs.
    if not index or not Path(index).is_dir():
        raise ValueError('Pass --index with the current pack providers')
    items, tables = set(), set()
    for file in Path(index).glob('*.json'):
        data = json.loads(file.read_text())
        items.update(data.get('items', ()))
        tables.update(data.get('loot_tables', ()))
    if not items or not tables:
        raise ValueError('No item or loot providers in this index')
    return items, sorted(tables | compiler.G.CUSTOM.keys())


def update(compiler, index):
    """Yield edits to existing, marked tables only. Leave imports, authored overrides and post-pass data intact."""
    cfg = json.loads(Path(compiler.CONFIG).read_text())
    compiler.G.load_ledger(compiler.LEDGER)
    items, tables = candidates(compiler, index)
    dates = supplies(compiler.G, items)
    missing = {i for group in catalog()['groups'].values() for i in group['choices']} - dates.keys()
    if missing:
        raise ValueError(f'missing or ineligible table supplies {sorted(missing)}')
    for tid in tables:
        path = Path(compiler.dest(tid))
        place = compiler.place_of(tid, cfg)
        if not place or not path.exists():
            continue
        table = json.loads(path.read_text())
        if (not table.get('_comment', '').startswith(compiler.MARK)
                or compiler.kind_of(tid.partition(':')[2], table) != 'chest'):
            continue
        acts = floors(place, compiler.tier_of(tid, cfg), cfg, compiler.act_in)
        changed = dress(tid, table, dates, place[0], acts)
        if changed:
            yield path, compiler.dump(table), changed


def main():
    import structure_loot
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--index', default=CONTENT_INDEX)
    p.add_argument('--check', action='store_true')
    args = p.parse_args()
    count, acts = 0, Counter()
    for path, text, changes in update(structure_loot, args.index):
        count += 1
        acts.update(a for a, *_ in changes)
        if not args.check:
            path.write_text(text)
    print(f'{count} chests need grading, {sum(acts.values())} entries by act {dict(sorted(acts.items()))}')
    return int(args.check and count > 0)


if __name__ == '__main__':
    raise SystemExit(main())
