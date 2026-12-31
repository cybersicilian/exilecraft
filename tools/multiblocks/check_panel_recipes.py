"""Fast checks for the frame-to-panel contract, without starting a game or regenerating files."""
import csv
import json
import re
from pathlib import Path

from machine_frames import ASSETS, DATA, PANELS, TIERS, module_recipe

ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT/'mods/exile-core/src/main/java/com/cybersicilian/exile_core/multiblock/form'
LEDGER = ROOT/'docs/progression/ledger'


def read(path):
    return json.loads(path.read_text())


def check_gates(ledger, ids, entries):
    """Check guide metadata only. Crafting enforcement uses separate station and recipe rules."""
    gates = {entry['id']: entry for entry in entries}
    assert len(gates) == len(entries), 'Duplicate framework progression ID'
    for item in sorted(ids):
        row = ledger[item]
        want = dict(id=item, act=int(row['act']), change=row['change'])
        for key in ('station', 'skill', 'level'):
            if row[key]:
                want[key] = int(row[key]) if key == 'level' else row[key].lower() if key == 'skill' else row[key]
        assert gates.get(item) == want, (item, gates.get(item), want)
    return gates


def check():
    ledger = {}
    for path in LEDGER.glob('*.csv'):
        with path.open() as f:
            for row in csv.DictReader(f):
                ledger[row['item']] = row
    lang = read(ASSETS/'lang/en_us.json')
    stations = {}
    for path in (DATA/'exile/stations').glob('*.json'):
        spec = read(path)
        for recipe in spec.get('recipes', []):
            stations.setdefault(recipe, []).append(spec['station'])
    shapes = set()
    ids = set()
    for role, panel in PANELS.items():
        previous = 0
        for grade, (act, _, frame) in TIERS.items():
            name = panel.name(grade)
            full = 'exile_core:' + name
            recipe = read(DATA/f'recipe/{name}.json')
            assert recipe == module_recipe(panel, grade, TIERS), name
            assert recipe['result'] == {'id': full, 'count': 1} and full not in ids, name
            ids.add(full)
            assert lang['item.exile_core.' + name] == (grade+'_'+panel.part).replace('operator_panel','control_panel').replace('_',' ').title()
            assert ledger[full]['name'] == lang['item.exile_core.' + name]
            assert ledger[full]['station'] == ledger[f'exile_core:{grade}_machine_frame']['station']
            assert stations[full] == [ledger[full]['station'].replace('exile:', 'exile_core:')], name
            assert int(ledger[full]['act']) == act
            for part in recipe['key'].values():
                if 'item' in part:
                    item = part['item']
                    assert not item.startswith('minecraft:') and item in ledger, (name,item)
                    assert ledger[item]['change'] not in ('cut','merge','hide'), (name,item)
                    assert int(ledger[item]['act']) <= act, (name,item)
                else:
                    assert part['tag'].endswith('/'+grade)
            grid = tuple(tuple(str(recipe['key'].get(k,'')) for k in row) for row in recipe['pattern'])
            assert len(grid) == len(frame) and all(len(row) == len(frame[0]) for row in grid)
            assert all(map(any,grid)) and all(map(any,zip(*grid))), name
            size = sum(bool(c) for row in grid for c in row)
            assert size > previous, name
            previous = size
            canonical = min(grid, tuple(row[::-1] for row in grid))
            assert canonical not in shapes, name
            shapes.add(canonical)
            for suffix in ('','_moving') if role != 'panel' else ('','_base','_rim','_bolt','_bridge'):
                assert read(ASSETS/f'models/formed/facades/{name}{suffix}.json')['elements']
            assert read(ASSETS/f'models/item/{name}.json')['elements']
    assert len(PANELS) == 11 and len(ids) == 66 and 'exile_core:operator_panel' in ids
    frames = {f'exile_core:{grade}_machine_frame' for grade in TIERS}
    gates = check_gates(ledger, ids | frames, read(DATA/'exile/progression/frameworks.json')['entries'])
    for grade in TIERS:
        assert lang['tooltip.exile_core.operator_panel.'+grade]
        for part in ('charge_meter', 'charge_relay'):
            name = part if grade == 'brass' else grade+'_'+part
            assert 'exile_core:'+name not in ledger and 'exile_core:'+name not in stations
            assert 'exile_core:'+name not in gates
            assert not (DATA/f'recipe/{name}.json').exists()
    rates = re.findall(r'^    ([A-Z]+)\(([\d_]+), ([\d_]+), ([\d_]+), (\d)\)', (JAVA/'PanelGrade.java').read_text(), re.M)
    assert [r[0].lower() for r in rates] == list(TIERS)
    ring = read(DATA/'exile/multiblocks/fusion_reactor.json')['properties']['fusion_reactor']['fe_per_tick']
    for i, (grade, items, fluid, power, lanes) in enumerate(rates):
        assert int(lanes) == (1, 1, 1, 2, 4, 8)[i], grade
        assert 64 // int(items) == 8000 // int(fluid) == 64 >> i, grade
        assert int(power) > (int(rates[i-1][3]) if i else 0), grade
        if i >= 3:
            assert int(power) == (i-2)*ring, grade
    print(f'{len(ids)} unique panel recipes, six matching grids, generated progression, stock Acts, labels, models and rates OK')


if __name__ == '__main__':
    check()
