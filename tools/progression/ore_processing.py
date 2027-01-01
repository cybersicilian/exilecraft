"""Generate the pack's ore adapters. Run after provider generators, or use --check for drift."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Iterator

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / 'datapacks/exile-progression/data'
CORE = ROOT / 'mods/exile-core/src/main/resources/data/exile_core/exile'
TABLE = CORE / 'ore_processing/pack.json'
RULES = DATA / 'exile_core/exile/recipe_rules/ore_processing.json'
# Unlisted family members belong to the industrial providers. The base metals
# come from the same family manifest that owns the ingot, raw stock and nugget.
INDUSTRIAL = {'nickel': 'oritech', 'platinum': 'oritech', 'uranium': 'oritech',
              'aluminum': 'immersiveengineering'}
IE = {'lead', 'silver', 'nickel', 'uranium', 'aluminum'}
GRIT = ('copper', 'iron', 'gold', 'nickel', 'platinum')
SIDE = {'iron': 'nickel', 'copper': 'gold', 'gold': 'copper'}
OXIDES = {'iron': 'iron', 'copper': 'copper_i', 'nickel': 'nickel'}
# No platinum from Overworld pentlandite. Nickel's distinct return is chromium.
TRACES = {'nickel': ('chemlib:chromium_oxide_dust', .25),
          'lead': ('chemlib:silver_nugget', .25)}


def recipe(key: str) -> Path:
    namespace, path = key.split(':')
    return DATA / namespace / 'recipe' / (path + '.json')


def flows() -> dict[str, dict]:
    variants = json.loads((CORE / 'families/pack.json').read_text())['families']['metal']['variants']
    forms = {m: {k: row[k]['item'] for k in ('raw', 'ingot', 'nugget')}
             for m, v in variants.items() if 'item' in (row := v['members']).get('raw', {})}
    for m, provider in INDUSTRIAL.items():
        forms[m] = dict(raw=f'{provider}:raw_{m}', ingot=f'chemlib:{m}_ingot', nugget=f'chemlib:{m}_nugget')
    table = {}
    for m, f in forms.items():
        wash = 'exile_wilderness:splashing/' if m == 'tin' else 'create:splashing/'
        if m in IE:
            wash += 'immersiveengineering/'
        row = dict(raw=f['raw'], ingot=f['ingot'], crushed=f'create:crushed_raw_{m}',
                   wash=wash + 'crushed_raw_' + m, washed=f['nugget'], count=9,
                   gas=m not in ('tin', 'uranium', 'aluminum'))
        if m != 'tin':  # cassiterite already drops oxide powder
            row['crush'] = 'create:crushing/raw_' + m
        table[m] = row
    return table


def product(item: str, count: int = 1) -> dict:
    return dict(id=item, count=count)


def process(kind: str, feed: str, outputs: list[dict], **kwargs) -> dict:
    part = {'tag': feed[1:]} if feed.startswith('#') else {'item': feed}
    return dict(type=kind, ingredients=[part], results=outputs, **kwargs)


def machines(table: dict[str, dict]) -> Iterator[tuple[Path, dict]]:
    for m, row in table.items():
        if m in IE:
            outputs = [product(row['washed'], row['count'])]
            if m in TRACES:
                item, chance = TRACES[m]
                outputs.append(dict(id=item, chance=chance))
            yield recipe(row['wash']), process('create:splashing', row['crushed'], outputs)
        if m in ('tin', 'uranium'):
            continue
        # Silk-touched blocks must never pay a second raw-ore bonus via the gas plant.
        prefix = ('compat/create/' if m == 'zinc' else
                  'compat/immersiveengineering/' if m in IE and m not in GRIT else '')
        for machine, ticks in [('grinder', 40), ('pulverizer', 100)]:
            outputs = [product(row['crushed'], 2)]
            if machine == 'grinder':
                if m in SIDE:
                    outputs.append(product(f'oritech:small_{SIDE[m]}_clump', 3))
                elif m in TRACES:
                    outputs.append(product(TRACES[m][0]))
                elif m == 'silver':
                    outputs.append(product('chemlib:copper_dust'))
                elif m == 'zinc':
                    outputs.append(product('minecraft:gunpowder'))
            yield recipe(f'oritech:{machine}/{prefix}ore/{m}'), process(
                'oritech:' + machine, '#c:ores/' + m, outputs, time=ticks)
        if m not in GRIT:
            continue
        for stage, feed, fraction in [('raw', '#c:raw_materials/' + m, 6), ('crushed', row['crushed'], 3)]:
            grit = [product(f'oritech:{m}_clump'), product(f'oritech:small_{m}_clump', fraction)]
            if m in SIDE:
                grit.append(product(f'oritech:small_{SIDE[m]}_clump', 3))
            yield recipe(f'oritech:grinder/{stage}/{m}'), process('oritech:grinder', feed, grit, time=40)
        for acid in (False, True):
            outputs = [product(f'oritech:{m}_gem')]
            extra = {}
            if acid:
                if m in SIDE:
                    outputs.append(product(f'oritech:small_{SIDE[m]}_dust', 3))
                extra['fluidOutputs'] = [dict(amount=250, fluid='oritech:still_mineral_slurry')]
            if m == 'nickel':
                outputs.append(product(TRACES[m][0]))
            fluid = '#c:sulfuric_acid' if acid else 'minecraft:water'
            path = 'clumpacid' if acid else 'clump'
            yield recipe(f'oritech:centrifuge/fluid/{path}/{m}'), process(
                'oritech:centrifuge_fluid', '#c:clumps/' + m, outputs,
                fluidInput={'fluid': fluid}, time=225 if m == 'platinum' else 150, **extra)
        feed = f'chemlib:{OXIDES[m]}_oxide_dust' if m in OXIDES else f'oritech:{m}_gem'
        condition = {'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': 'chemlib'}]} if m in OXIDES else {}
        yield recipe('oritech:foundry/alloy/gem/' + m), dict(type='oritech:foundry', **condition,
            ingredients=[dict(item=feed)] * 2, results=[product(row['ingot'], 3)], time=80)


def projections() -> Iterator[tuple[Path, dict]]:
    table = flows()
    yield TABLE, table
    yield from machines(table)
    # Keep fuel recovery in the irradiated-stock routes. Mechanical sorting
    # separates the native ore without creating reactor products.
    for suffix, feed, result, count in [
            ('', '#c:raw_materials/uranium', 'chemlib:uranium_dust', 2),
            ('ore', 'oritech:deepslate_uranium_ore', 'oritech:raw_uranium', 3),
            ('crystal', 'oritech:uranium_crystal', 'oritech:raw_uranium', 5)]:
        yield recipe('oritech:grinder/uranium' + suffix), process(
            'oritech:grinder', feed, [product(result, count)], time=40)
    # A deployer carries the tool away for the next pass. Both feeds are spent.
    for key, feed, tool, result in [
            ('magnetic_sand', 'exile_wilderness:black_sand', 'tfmg:magnet', 'chemlib:iron_oxide_dust'),
            ('screen_tailings', 'exile_core:tailings', 'exile_core:riddle_mesh', 'minecraft:sand')]:
        yield recipe('exile_core:deploying/' + key), dict(type='create:deploying',
            ingredients=[dict(item=feed), dict(item=tool)], keep_held_item=True, results=[product(result)])
    yield recipe('exile_core:splashing/tailings'), process('create:splashing', 'exile_core:tailings',
        [product('minecraft:clay_ball'), dict(id='minecraft:flint', chance=.25)])
    # Float the sulfide with oil, skim and roast in the same staffed lab.
    # Produces the established oxide for reduction, never a second raw charge.
    lab = {}
    for m in ('lead', 'zinc'):
        lab[f'exile_core:lab/float_and_roast_{m}'] = dict(
            ingredients=[dict(item=table[m]['crushed'], count=2),
                         dict(item='wildernature:fish_oil'), dict(item='minecraft:water_bucket')],
            needs=['tub', 'hearth', 'heat'], ring=2, seconds=50, calories=25,
            first_xp=38, xp=5, smoke=4, perks={'chemistry.draught_hood': 'half_smoke'},
            result=dict(item=f'chemlib:{m}_oxide_dust', count=3),
            byproducts=[dict(item='minecraft:bucket', count=1)])
    yield CORE / 'workshop_recipes/lab/flotation.json', lab
    # Keep existing circuit and old-stock ids. Only retire competing operations.
    remove = ['oritech:laser/plutoniumdust', 'chemlib:crushing/ilmenite', 'celestech:crushing/spodumene',
              'createpropulsion:crushing/raw_platinum_block',
              'oritech:blasting/compat/create/crushed_nickel_to_nickel_ingot',
              'createpropulsion:blasting/platinum_ingot_from_crushed_raw_platinum']
    for m in ('lead', 'nickel'):
        remove += [f'tfmg:crushing/{prefix}{m}_ore' for prefix in ('', 'deepslate_')]
        remove += [f'tfmg:{kind}/{m}_ingot_from_crushed_blasting' for kind in ('blasting', 'smelting')]
        remove.append(f'tfmg:smelting/{m}_ingot_from_raw_blasting')
        remove.append(f'tfmg:smelting/{m}_ingot_from_ore_blasting')
    for prefix in ('', 'deepslate_'):
        remove.append(f'exile_wilderness:crushing/{prefix}cassiterite_ore')
    for kind in ('blasting', 'smelting'):
        remove.extend(f'electrodynamics:{kind}/{m}_ingot_from_ore' for m in ('lead', 'silver'))
        remove.append(f'electrodynamics:{kind}/silver_ingot_from_raw_ore')
        remove.append(f'electrodynamics:{kind}/lead_ingot_from_raw_ore')
        remove.append(f'immersiveengineering:smelting/ingot_lead{"_from_blasting" if kind == "blasting" else ""}3')
        name = 'lead_ingot_from_raw' + ('_blasting' if kind == 'blasting' else '')
        yield recipe(f'tfmg:{kind}/{name}'), dict(type='minecraft:' + kind, category='misc',
            cookingtime=100 if kind == 'blasting' else 200, experience=0.0,
            ingredient={'tag': 'c:raw_materials/lead'}, result=product(table['lead']['ingot']))
    yield RULES, dict(remove=sorted(remove))


def check(write: bool = False) -> list[str]:
    stale = []
    for path, data in projections():
        if path.is_file():
            current = json.loads(path.read_text())
            if '_comment' in current:
                data = {'_comment': current['_comment'], **data}
        if path.is_file() and current == data:
            continue
        if write:
            path.parent.mkdir(exist_ok=True, parents=True)
            path.write_text(json.dumps(data, indent=2) + '\n')
        else:
            stale.append(str(path.relative_to(ROOT)))
    return stale


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    missing = check(not parser.parse_args().check)
    if missing:
        raise SystemExit('Stale ore data:\n' + '\n'.join(missing))
    print(f'{len(flows())} ore families, {len(list(projections()))} projections')
