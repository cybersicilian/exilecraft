"""Construction schedules shared by the layout, parts and native recipe emitters."""
import json

from pathlib import Path

DATA = json.loads((Path(__file__).with_name('engineering.json')).read_text())


def joinery(name, default, key):
    """Spaces are tooling clearance. Reject padded grids or silently dropped materials."""
    pattern = DATA['joinery'].get(name)
    if not pattern:
        return default
    rows = [row.replace('.', ' ') for row in pattern.split('/')]
    width = len(rows[0])
    if not (1 <= width <= 6 and 1 <= len(rows) <= 6 and all(len(r)==width for r in rows)
            and all(r.strip() for r in rows) and all(''.join(col).strip() for col in zip(*rows))
            and set(''.join(rows)) - {' '} == set(key)):
        raise ValueError((name, rows, key))
    return rows


def stock(name, key):
    result = dict(key)
    for symbol, value in DATA['materials'].get(name, {}).items():
        # An additional component needs a matching position in the authored grid.
        if symbol not in result and symbol not in DATA['joinery'].get(name, ''):
            raise ValueError((name, symbol))
        result[symbol] = value
    return result


def serializer(rows):
    return 'exile_core:shaped' if max(len(rows), len(rows[0])) > 3 else 'minecraft:crafting_shaped'


PARTS = json.loads(Path(__file__).with_name('frame_components.json').read_text())


def construction(family, keys):
    """Generate complete new-build choices even when no component overlay is installed."""
    structural = DATA['structure'].get(family, {})
    internals = PARTS.get(family, {})
    if structural.keys() & internals.keys() or not (structural.keys() | internals.keys()) <= keys.keys():
        raise ValueError((family, 'unbound construction role'))
    result = {**keys, **structural}
    for symbol, part in internals.items():
        result[symbol] = ['exile_core:' + part['id'], 'exile_core:tuned_' + part['id']]
    return result


def fort_stock(name, keys, upgrades):
    stock = DATA['forts'][name]
    if set(stock) & (set(upgrades) | {'C', 'M'}) or not stock.keys() <= keys.keys():
        raise ValueError((name, 'reserved or absent fort role'))
    return {**keys, **stock}


def station(name, base):
    """Keep the recipe ID stable even where its former bench cannot fit the new pattern."""
    pattern = DATA['joinery'].get(name, '').split('/')
    side = max(len(pattern), len(pattern[0]))
    if side == 6:
        return 'grand_assembly_table'
    if side == 5:
        return 'engineering_bench'
    if side == 4 and base == 'crafting_stump':
        return 'workbench'
    return base
