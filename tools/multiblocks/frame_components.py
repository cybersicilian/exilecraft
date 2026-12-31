"""Generate the registered internals, recipe book and server pattern substitutions.

python3 -B tools/multiblocks/frame_components.py [--check]
Only optional directory templates inherit generic finishes. An internal is a
required block in an existing part, with two grades that can be mixed independently.
"""
from collections import Counter, defaultdict
import csv
import io
from pathlib import Path
import json
import engineering
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
MAIN = ROOT/'mods/exile-core/src/main'
DATA = MAIN/'resources/data/exile_core'
ASSETS = MAIN/'resources/assets/exile_core'
SOURCE = MAIN/'java/com/cybersicilian/exile_core/multiblock/form'
PARTS = engineering.PARTS
FINISHES, PRICES = (json.loads((HERE/f'frame_{name}.json').read_text())
                            for name in ('finishes', 'prices'))
EFFECT = {'speed': 'work rate', 'efficiency': 'energy efficiency', 'capacity': 'capacity'}
SHELLS = {
    'drive': 'foundry/bolted_flange',
    'power': 'star/gilt_conduit',
    'pump': 'mill/copper_pipe',
    'heat': 'foundry/steel_grille',
    'arcane': 'star/dark_ceramic',
    'fiber': 'hearth/timber_frame',
    'timber': 'hearth/plank_deck',
}


def title(name):
    return name.replace('_', ' ').title()


def inputs(part, price, tuned):
    core, a, b = part['stock']
    if tuned:
        return [' D ', 'DCD', ' D '], {'D': price['tune'], 'C': 'exile_core:'+part['id']}
    key = {'C': core, 'A': a, 'B': b}
    if 'grade' in price:
        key['D'] = price['grade']
    # Changing the layout can distinguish identical bills without changing their price.
    pattern = part.get('pattern',price['pattern'])
    assert Counter(''.join(pattern)) == Counter(''.join(price['pattern'])),part['id']
    key = engineering.stock(part['id'], key)
    return engineering.joinery(part['id'], pattern, key), key


def quantities(pattern, key):
    assert set(''.join(pattern)) - {' '} == set(key)
    return Counter(key[c] for row in pattern for c in row if c != ' ')


def layout(frame, family):
    """Compile a palette delta. No slots move and the behaviour's symbol names stay intact."""
    slots = {}
    form = frame.get('form', {})
    parts = PARTS.get(family, {})
    if family not in (None, 'sintering_furnace'):
        expected = engineering.construction(family, frame['keys'])
        if expected != frame['keys']:
            raise ValueError((family, 'definition and construction stock differ'))
        for key in engineering.DATA['structure'].get(family, {}):
            assert key not in form.get('keep', [])
            base = expected[key]
            slots[key] = dict(base=base, choices=[base] if isinstance(base, str) else base)
    assert parts.keys() <= frame['keys'].keys()
    counts = Counter(''.join(row for layer in frame.get('layers', []) for row in layer))
    for symbol, base in frame['keys'].items():
        choices = [base] if isinstance(base, str) else base
        if symbol in form.get('keep', []) or (symbol == frame['controller']
                                                and family not in ('heartblood_circle', 'great_cauldron',
                                                                   'grand_assembly', 'kiln', 'bloomery')):
            assert symbol not in parts
            continue
        if symbol in parts:
            assert counts[symbol] > 0 and not set(choices) & {'air', 'any', 'minecraft:air'}
            name = parts[symbol]['id']
            options = ['exile_core:'+name, 'exile_core:tuned_'+name]
        elif family in (None, 'gravel_riddle', 'sintering_furnace') and choices[0] in FINISHES:
            options = list(dict.fromkeys(FINISHES[choices[0]] + choices))
        else:
            continue
        if symbol in parts or options != choices:
            slots[symbol] = {'base': base, 'choices': options}
    return {'controller': frame['controller'], 'slots': slots}, counts


def model(style, key, tuned):
    # The end caps are continuous where a formed rail takes its edge material.
    shell = SHELLS[style]
    band = 'star/gilt_corner' if tuned else 'mill/iron_strap_grid'
    textures = {k:'exile_core:formed/'+v for k,v in
                [('shell',shell), ('stripe',band), ('particle',shell)]}
    textures['face'] = 'exile_core:block/mechanisms/' + key
    for path in textures.values():
        assert (ASSETS/'textures'/(path.split(':')[1]+'.png')).exists(), path
    shape = 'tuned_insert' if tuned else 'insert'
    return {'parent':'exile_core:block/assembly/'+shape, 'textures':textures}


def insert():
    # Solid outline, one-pixel recessed mechanism, four visible sides and two bands.
    elements = []
    for bottom, top, inset, tile in [(0,2,0,'shell'), (2,3,0,'stripe'), (3,13,1,'face'),
                                      (13,14,0,'stripe'), (14,16,0,'shell')]:
        faces = {side:{'texture':'#'+tile, 'uv':[0,16-top,16,16-bottom]}
                 for side in ('east','west','north','south')}
        for side in ('up','down'):
            faces[side] = {'texture':'#shell'}
        elements.append({'from':[inset,bottom,inset], 'to':[16-inset,top,16-inset], 'faces':faces})
    return {'parent':'minecraft:block/block', 'elements':elements}


def tuned_insert():
    # Keep the shell for rail sampling. Cross-ties bridge the recess at the four
    # corners. A second impression identifies the tuned grade from above.
    block = insert()
    pieces = block['elements']
    pieces[-1]['faces']['up'] = {'texture':'#face'}
    for x in (0,15):
        for z in (0,15):
            sides = {side:{'texture':'#stripe','uv':[0,3,2,13]} for side in ('east','west','north','south')}
            pieces.append({'from':[x,3,z], 'to':[x+1,13,z+1], 'faces':sides})
    return block


def registry(records):
    rows = []
    for name,(family,act,part) in sorted(records.items()):
        wood = str(part['style'] in ('fiber','timber')).lower()
        rows.append(f'            new Spec("{name}", "{title(name)}", "{title(family)}", {act}, '
                    f'FrameComponent.Function.{part["effect"].upper()}, {wood})')
    return """package com.cybersicilian.exile_core.multiblock.form;

import java.util.List;

// Generated by tools/multiblocks/frame_components.py. Registry identities are fixed at startup.
final class FrameParts {
    record Spec(String id, String name, String machine, int act, FrameComponent.Function function, boolean wood) {}
    static final List<Spec> ALL = List.of(
""" + ',\n'.join(rows) + ');\n}\n'


def recipes(records):
    seen = {}
    for name, (family, act, part) in sorted(records.items()):
        for tuned in (False, True):
            key = ('tuned_' if tuned else '') + name
            pattern, ingredients = inputs(part, PRICES[str(act)], tuned)
            grid = tuple(tuple(ingredients.get(c,' ') for c in row) for row in pattern)
            for face in (grid,tuple(row[::-1] for row in grid)):
                assert seen.setdefault(face,key) == key,(key,seen[face])
            yield family, act, key, part, pattern, ingredients


def ledger(records):
    buf = io.StringIO()
    rows = csv.writer(buf, lineterminator='\n')
    rows.writerow("mod item name kind act gate station skill level change mechanism replaced_by notes".split())
    for family, act, name, part, _, _ in recipes(records):
        skill = 'construction' if act == 2 else 'engineering'
        level = PRICES[str(act)]['rating']
        station = 'workbench' if act < 5 else 'engineering_bench'
        station = engineering.station(name, station)
        rows.writerow(['exile_core', 'exile_core:'+name, title(name), 'block', act,
                       f"{skill.title()} {level} at the {station.replace('_', ' ')}", 'exile:'+station,
                       skill, level, 'recipe', 'datapack', '', f"Build the {title(family)}. Tune for {EFFECT[part['effect']]}."])
    return buf.getvalue()


def resources(records):
    skills = defaultdict(list)
    mining = defaultdict(list)
    yield ROOT/'docs/progression/ledger/machine-internals.csv', ledger(records)
    yield SOURCE/'FrameParts.java', registry(records)
    yield ASSETS/'models/block/assembly/insert.json', insert()
    yield ASSETS/'models/block/assembly/tuned_insert.json', tuned_insert()
    for _, act, key, part, pattern, ingredients in recipes(records):
        station = 'workbench' if act < 5 else 'engineering_bench'
        tuned = key.startswith('tuned_')
        item = 'exile_core:'+key
        tool = 'axe' if part['style'] in ('timber','fiber') else 'pickaxe'
        mining[tool].append(item)
        path = 'working_part/'+station+'/'+key
        quantities(pattern, ingredients)
        skills[act].append('exile_core:'+path)
        yield DATA/f'recipe/{path}.json', {
            'type':engineering.serializer(pattern), 'category':'building', 'pattern':pattern,
            'key':{k:({'tag':v[1:]} if v.startswith('#') else {'item':v}) for k,v in ingredients.items()},
            'result':{'id':item, 'count':1}}
        yield ASSETS/f'blockstates/{key}.json', {'variants':{'':{'model':'exile_core:block/'+key}}}
        yield ASSETS/f'models/block/{key}.json', model(part['style'], key, tuned)
        yield ASSETS/f'models/item/{key}.json', {'parent':'exile_core:block/'+key}
        yield DATA/f'loot_table/blocks/{key}.json', {'type':'minecraft:block', 'pools':[
            {'rolls':1, 'entries':[{'type':'minecraft:item','name':item}],
             'conditions':[{'condition':'minecraft:survives_explosion'}]}]}
    for tool,items in mining.items():
        yield DATA/f'tags/block/internals/{tool}.json', {'values':sorted(items)}
    for act, ids in sorted(skills.items()):
        yield DATA/f'exile/recipe_skills/internals/act_{act}.json', {
            'skill':'construction' if act == 2 else 'engineering',
            'level':PRICES[str(act)]['rating'], 'recipes':ids}


def documentation(bills, records):
    lines = ['# Machine internals', '',
        'Open the Ledger and choose Multiblocks to see placement and stock for the selected size. '
        'A marked internal takes either the standard or the tuned part. Mix the two grades in one machine. '
        'The material around it can vary independently. Hammer the structure apart to recover the placed grades.', '',
        'The standard set gives the normal rate. A fully tuned set adds 25% to the listed stat. '
        'Each tuned position contributes an equal share. Four tuned windings out of eight parts on a Teleporter '
        'Pad add 12.5% efficiency. The sender and receiver each use their own efficiency. '
        'External fittings keep their slots. A 25% work rate increase takes a 10-second operation to 8 seconds '
        'before any other upgrades.', '',
        'Lay fired bricks at the firebox and bellows. Larger kiln walls can use terracotta. Both kilns and bloomeries '
        'accept refractory linings. A controller recipe showing bronze, steel or lead bricks '
        'can take the corresponding metal block. Steel tiles can take steel blocks and End stone bricks '
        'can take End stone. These choices apply to machine part recipes only.', '',
        'Use the Workbench through Act 4 and the Engineering Bench from Act 5. '
        'To tune a part, place it between four tuning ingredients in a cross. Each recipe makes one block.', '',
        '| Act | Machine | Required internals | Ingredients for all standard internals | Tuning bonus |',
        '| ---: | --- | --- | ---: | --- |']
    for (act, family), bill in sorted(bills.items()):
        effect = next(iter(PARTS[family].values()))['effect']
        pieces = ', '.join(f'{n} × {title(key)}' for key,n in bill.items())
        total = sum(n * sum(quantities(*inputs(records[key][2], PRICES[str(act)], False)).values())
                    for key,n in bill.items())
        lines.append(f'| {act} | {title(family)} | {pieces} | {total:,} | {EFFECT[effect].capitalize()} |')
    lines.extend(['', '## Stock per part', '',
        'Counts include the centre block and all surrounding materials for one craft. '
        'The totals above count ingredients at the bench. The raw cost of gears, coils and other '
        'components also includes the materials used to make them.', '',
        '| Act | Part | Standard recipe | Four more to tune |', '| ---: | --- | --- | --- |'])
    for name,(family,act,part) in sorted(records.items(), key=lambda row:(row[1][1], row[1][0], row[0])):
        price = PRICES[str(act)]
        cost = quantities(*inputs(part,price,False))
        stock = ', '.join(f'{n} × `{k}`' for k,n in cost.items())
        lines.append(f'| {act} | {title(name)} | {stock} | `{price["tune"]}` |')
    lines.extend(['','## Construction data','',
        'The server applies `data/exile_core/exile/frame_components.json` to matching symbol lists '
        'before resolving layouts for the hammer, Ledger and automated builders. A replacement layout '
        'with different matchers keeps its own choices. Existing assembled machines keep their original blocks '
        'until dismantled. Rebuilding requires the listed parts.', '',
        'Directory templates in `frame_directories.json` offer finishes for optional sets of layouts '
        'that share symbols. Only symbols used by a layout participate.', '',
        'Edit `frame_components.json`, `frame_prices.json` and `frame_finishes.json` under '
        '`tools/multiblocks/`. Run `python3 -B tools/multiblocks/frame_components.py` to regenerate '
        'the registered blocks, server data, recipes, assets and tables. Append `--check` to verify them.', ''])
    return '\n'.join(lines)


def catalog():
    tables, records, bills = {}, {}, {}
    # An optional directory can declare its shared structural symbols without installing the pack.
    for folder, template in json.loads((HERE/'frame_directories.json').read_text()).items():
        assert folder.endswith('/')
        tables[folder] = layout(template, None)[0]
    # Generated forts have machine-specific palettes. Check exact bases before applying finishes.
    for path in sorted((DATA/'exile/multiblocks/fortifications').glob('*.json')):
        frame = json.loads(path.read_text())
        slots = {}
        keys = frame['keys']
        upgrades = frame['properties']['fortification']['upgrades']
        assert engineering.fort_stock(path.stem, keys, upgrades) == keys
        for key in engineering.DATA['forts'][path.stem]:
            slots[key] = dict(base=keys[key], choices=keys[key])
        tables['exile_core:fortifications/'+path.stem] = dict(controller=frame['controller'], slots=slots)
    for path in sorted(ROOT.glob('mods/*/src/main/resources/data/*/exile/multiblocks/*.json')):
        frame = json.loads(path.read_text())
        family = frame.get('form', {}).get('group', path.stem)
        row, counts = layout(frame, family)
        if row['slots']:
            tables[path.parents[2].name + ':' + path.stem] = row
        if family not in PARTS:
            continue
        act = frame.get('act', frame['upgrades'].get('act', 1))
        assert frame['upgrades']['slots'] > 0
        bill = {}
        assert len({v['effect'] for v in PARTS[family].values()}) == 1
        for key,part in PARTS[family].items():
            name = part['id']
            value = family, act, part
            assert records.setdefault(name,value) == value, name
            assert name not in bill
            bill[name] = counts[key]
        assert bills.setdefault((act,family),bill) == bill, family
    assert len(records) == sum(map(len, PARTS.values()))
    return tables, records, bills


def plan():
    tables, records, bills = catalog()
    yield DATA/'exile/frame_components.json', tables
    yield ROOT/'docs/machine-components.md', documentation(bills, records)
    yield from resources(records)


def run(check):
    seen, stale = set(), []
    for path, result in plan():
        assert path not in seen, path
        seen.add(path)
        content = result if isinstance(result, str) else json.dumps(result, indent=2)+'\n'
        if path.is_file() and path.read_text() == content:
            continue
        if check:
            stale.append(str(path.relative_to(ROOT)))
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(content)
    if stale:
        raise SystemExit('Stale resources: '+', '.join(stale[:10]))
    print(len(PARTS), 'families with working internals,', len(seen), 'outputs')


if __name__ == '__main__':
    run('--check' in sys.argv)
