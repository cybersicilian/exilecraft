"""Verify the resolved ore ladder, including provider collisions and metal balance."""
from __future__ import annotations

import argparse
from collections import defaultdict
from fractions import Fraction
import json
from pathlib import Path
import re
from tempfile import TemporaryDirectory
from typing import Callable

import ore_processing as ore
from manufacturing import providers
import world

SINGLE = {'create:crushing', 'create:splashing', 'oritech:grinder', 'oritech:pulverizer',
          'immersiveengineering:crusher', 'minecraft:smelting', 'minecraft:blasting'}
FORMS = re.compile(r'(^|:)(crushed_raw_|raw_)|_ore$|:ore_|cassiterite|ilmenite$|spodumene$|:tailings$')
GAS = {'iron', 'copper', 'gold', 'lead', 'zinc', 'silver', 'nickel', 'platinum'}


def read(path: Path) -> dict:
    return json.loads(path.read_text())


def inputs(row: dict) -> list:
    if 'ingredients' in row:
        return row['ingredients']
    return [row.get('ingredient', row.get('input', {}))]


def outputs(row: dict) -> list[dict]:
    results = row.get('results', [row.get('result', {})])
    return [r for r in results if isinstance(r, dict)] if isinstance(results, list) else []


def options(slot: object, resolve: Callable) -> set[str]:
    if isinstance(slot, list):
        return set().union(*(options(s, resolve) for s in slot))
    if not isinstance(slot, dict):
        return set()
    if isinstance(slot.get('item'), str):
        return {slot['item']}
    if isinstance(slot.get('tag'), str) and ':' in slot['tag']:
        return set(resolve(world.tag_key(slot['tag'])))
    return set()


def conflicts(recipes: dict, resolve: Callable, table: dict) -> list[str]:
    issues, operations = [], defaultdict(list)
    raw = {r['raw'] for r in table.values()}
    sifter = read(ore.CORE / 'multiblocks/gravel_riddle.json')
    meshes = set(sifter['keys'][sifter['controller']])
    recovered = {r[key] for r in table.values() for key in ('ingot', 'washed', 'crushed')}
    for key, row in recipes.items():
        kind = row.get('type', '')
        slots = inputs(row)
        if kind == 'create:deploying' and isinstance(slots, list) and any(
                meshes.intersection(options(slot, resolve)) for slot in slots):
            issues.append(f'{key} uses a Sifter Mesh on a Deployer')
        if not isinstance(slots, list) or len(slots) != 1:
            continue
        if kind not in SINGLE and not kind.startswith(('oritech:', 'create:', 'immersiveengineering:')):
            continue
        vals = options(slots[0], resolve)
        out = {r.get('id') for r in outputs(row)}
        if kind in SINGLE:
            for name in vals:
                if FORMS.search(name):
                    operations[kind, name].append(key)
        if out & raw and (vals & recovered or kind in SINGLE and any(FORMS.search(v) for v in vals)):
            if out & {r['raw'] for r in table.values() if r['gas']}:
                issues.append(f'{key} returns a gas-eligible charge')
        if any('nickel' in v for v in vals) and any('platinum' in str(v) for v in out):
            issues.append(f'{key} pays End platinum from nickel')
        if any('uranium' in v for v in vals) and any('plutonium' in str(v) for v in out):
            issues.append(f'{key} creates reactor product from unspent ore')
        for output in outputs(row):
            if output.get('id') in vals and output.get('id') in recovered | raw | {'exile_core:tailings'}:
                issues.append(f'{key} returns its own charge')
    for (kind, name), keys in operations.items():
        if len(keys) > 1:
            issues.append(f'{kind} {name} collision: {keys}')
    return issues


def recovery(recipes: dict, resolve: Callable, table: dict) -> list[str]:
    """Bound same-metal recycling by total nugget value, including probabilistic extras."""
    issues = []
    value, charges = {}, set()
    for m, f in table.items():
        for group, units in [('nuggets', 1), ('ingots', 9), ('dusts', 9), ('storage_blocks', 81)]:
            for item in resolve('c:item/' + group + '/' + m):
                value[item] = (m, units)
        value[f['washed']] = (m, 1)
        value[f['ingot']] = (m, 9)
        if f['gas']:
            charges.update({f['raw'], *resolve('c:item/ores/' + m), *resolve('c:item/raw_materials/' + m)})
    if charges & value.keys():
        issues.append('finished metal tagged as ore: ' + str(sorted(charges & value.keys())))
    for key, row in recipes.items():
        slots = inputs(row)
        if 'pattern' in row and isinstance(row.get('key'), dict):
            slots = [row['key'].get(x) for line in row['pattern'] for x in line if x != ' ']
        if not isinstance(slots, list) or not slots or not outputs(row):
            continue
        out = outputs(row)
        if not any(r.get('id') in value or r.get('id') in charges for r in out):
            continue
        alternatives = [options(x, resolve) & value.keys() for x in slots]
        if not all(alternatives):
            continue
        for m in set.intersection(*[{value[x][0] for x in choices} for choices in alternatives]):
            cost = sum(min(value[x][1] for x in choices if value[x][0] == m) *
                       (slot.get('count', 1) if isinstance(slot, dict) else 1)
                       for slot, choices in zip(slots, alternatives))
            paid = sum(value[r['id']][1] * r.get('count', 1) for r in out
                       if value.get(r.get('id'), (None,))[0] == m)
            if paid > cost or any(r.get('id') in charges for r in out):
                issues.append(f'{key} recycles {cost} {m} units into {paid} or fresh ore')
    return issues


def labs() -> dict:
    return {key.split('/')[-1]: row for p in (ore.CORE / 'workshop_recipes/lab').glob('*.json')
            for key, row in read(p).items() if key.startswith('exile_core:lab/')}


def chemistry(lab: dict, plant: dict, recipes: dict) -> list[str]:
    issues = []

    def batch(name, ring, needs, feed, result, byproduct=None):
        row = lab.get(name, {})
        got = [(x.get('item', x.get('tag')), x.get('count', 1)) for x in row.get('ingredients', [])]
        out = row.get('result', {})
        if (sorted(got) != sorted(feed) or out.get('item') != result[0] or out.get('count', 1) != result[1]
                or not set(needs.split()) <= set(row.get('needs', [])) or row.get('ring') != ring
                or byproduct and row.get('byproducts') != [dict(item=byproduct, count=1)]):
            issues.append('disconnected or ungated lab batch ' + name)

    bucket = 'minecraft:bucket'
    for m, mineral, reduce, needs in [('lead', 'galena', 'reduce_litharge', 'hearth heat'),
                                      ('zinc', 'blende', 'zinc_retort', 'retort heat')]:
        oxide = 'chemlib:' + m + '_oxide_dust'
        batch('roast_' + mineral + '_captured', 2, 'retort heat',
              [('c:raw_materials/' + m, 2), (bucket, 1)], (oxide, 3), 'chemlib:sulfur_dioxide_bucket')
        batch('float_and_roast_' + m, 2, 'tub hearth heat',
              [(ore.flows()[m]['crushed'], 2), ('wildernature:fish_oil', 1), ('minecraft:water_bucket', 1)],
              (oxide, 3), bucket)
        batch(reduce, 2, needs, [(oxide, 2), ('minecraft:charcoal', 1)], (ore.flows()[m]['ingot'], 2))
    chloride = 'chemlib:nickel_chloride_dust'
    batch('nickel_chloride', 7, 'tub', [('c:raw_materials/nickel', 1), ('chemlib:hydrochloric_acid_bucket', 1)],
          (chloride, 3), bucket)
    batch('electrolyse_nickel_chloride', 7, 'electrolysis power', [(chloride, 2), (bucket, 1)],
          ('chemlib:nickel_ingot', 1), 'chemlib:chlorine_bucket')
    hydroxide, oxide = 'chemlib:aluminum_hydroxide_dust', 'chemlib:aluminum_oxide_dust'
    batch('bayer_leach', 3, 'tub heat', [('minecraft:clay_ball', 4), ('chemlib:sodium_hydroxide_dust', 1),
          ('minecraft:water_bucket', 1)], (hydroxide, 2), bucket)
    batch('calcine_alumina', 3, 'hearth heat', [(hydroxide, 2)], (oxide, 1))
    dust = 'chemlib:aluminum_dust'
    furnace = recipes.get('chemlib:aluminum_ingot_from_smelting_aluminum_dust', {})
    if (plant.get('fe') != 4000 or plant.get('acid_mb') != 250 or
            dict(ore=oxide, out=dust) not in plant.get('dissolves', []) or
            furnace.get('ingredient') != dict(item=dust) or
            outputs(furnace)[0].get('id') != ore.flows()['aluminum']['ingot']):
        issues.append('lost alumina dissolution or finishing cost')
    return issues


def balance(m: str, recipes: dict) -> Fraction:
    """Net primary metal in ingots per raw piece. Never credit the trace element twice."""
    def step(key: str, feed: str, output: str, amount: int, count: int = 1) -> dict:
        row = recipes['oritech:' + key]
        slots = inputs(row)
        if len(slots) != count or any(x.get('item', x.get('tag')) != feed for x in slots):
            raise ValueError(f'{key} disconnected input')
        result = outputs(row)[0]
        if result['id'] != output or result.get('count', 1) != amount or result.get('chance', 1) != 1:
            raise ValueError(f'{key} invalid yield')
        return row

    clump, gem = f'oritech:{m}_clump', f'oritech:{m}_gem'
    grinder = step('grinder/raw/' + m, 'c:raw_materials/' + m, clump, 1)
    small = outputs(grinder)[1]
    crushed = step('grinder/crushed/' + m, ore.flows()[m]['crushed'], clump, 1)
    if outputs(crushed)[1] != ore.product(f'oritech:small_{m}_clump', 3):
        raise ValueError('bad crushed recovery ' + m)
    joined = recipes['oritech:' + m + '_clump']
    if (small['id'] != f'oritech:small_{m}_clump' or len(inputs(joined)) != 9 or
            any(x.get('item') != small['id'] for x in inputs(joined)) or
            outputs(joined)[0] != ore.product(clump)):
        raise ValueError('bad grit conversion ' + m)
    for path, fluid in [('clump', 'minecraft:water'), ('clumpacid', '#c:sulfuric_acid')]:
        row = step(f'centrifuge/fluid/{path}/{m}', 'c:clumps/' + m, gem, 1)
        if row['fluidInput']['fluid'] != fluid or row['fluidInput'].get('amount', 1) <= 0:
            raise ValueError('unpaid separation ' + m)
    stock = gem
    if m in ore.OXIDES:
        stock = 'chemlib:' + ore.OXIDES[m] + '_oxide_dust'
        roast = step('refinery/roast/' + m, gem, stock, 1)
        if roast['fluidOutputs'] != [dict(amount=1000, fluid='chemlib:sulfur_dioxide_fluid')]:
            raise ValueError('missing gas recovery ' + m)
    step('foundry/alloy/gem/' + m, stock, ore.flows()[m]['ingot'], 3, 2)
    return (1 + Fraction(small['count'], 9)) * Fraction(3, 2)


def check(pack) -> list[str]:
    issues = ore.check()
    table = read(ore.TABLE)
    recipes = {k: v for k, v in pack.recipes.items() if pack.possible(v)}
    issues += conflicts(recipes, pack.resolve, table)
    issues += recovery(recipes, pack.resolve, table)
    plant = read(ore.CORE / 'multiblocks/dissolving_plant.json')['properties']['dissolving_plant']
    issues += chemistry(labs(), plant, recipes)

    def require(ok: bool, message: str) -> None:
        if not ok:
            issues.append(message)

    for path, row in ore.projections():
        if 'recipe' not in path.parts:
            continue
        namespace, _, *name = path.relative_to(ore.DATA).with_suffix('').parts
        key = namespace + ':' + '/'.join(name)
        require(key in recipes, 'cut projection ' + key)
        for out in outputs(row):
            require(out['id'] in pack.items, 'unknown result ' + out['id'])
    require({m for m, f in table.items() if f['gas']} == GAS, 'changed gas eligibility')
    for m, f in table.items():
        for key in ('raw', 'ingot', 'crushed', 'washed'):
            require(f[key] in pack.items, f'{m} missing {key}')
        for phase, feed, output, n in [('crush', 'raw', 'crushed', 1), ('wash', 'crushed', 'washed', 9)]:
            if phase == 'crush' and m == 'tin':
                continue
            r = recipes.get(f[phase], {})
            results = outputs(r)
            require(r.get('type') == ('create:crushing' if phase == 'crush' else 'create:splashing')
                    and len(inputs(r)) == 1 and f[feed] in options(inputs(r)[0], pack.resolve)
                    and results and results[0].get('id') == f[output] and results[0].get('chance', 1) == 1
                    and results[0].get('count', 1) == n and all(x.get('id') != f[output] for x in results[1:]),
                    f'{m} broken or multiplied {phase}')
        if m in GAS:
            require(any(v.get('type') in ('minecraft:smelting', 'minecraft:blasting')
                        and f['raw'] in options(v.get('ingredient'), pack.resolve)
                        and v.get('result', {}).get('id') in pack.resolve('c:item/ingots/' + m)
                        for v in recipes.values()), m + ' missing furnace route')
    for m in ore.GRIT:
        try:
            require(balance(m, recipes) == Fraction(5, 2), m + ' primary recovery')
            require({table[m]['crushed'], f'oritech:{m}_clump'} <= pack.resolve('c:item/clumps/' + m),
                    'missing handoff ' + m)
        except (KeyError, IndexError, ValueError) as e:
            issues.append(f'{m}: {e}')
    require(not any('platinum' in str(r) or 'osmium' in str(r)
                    for r in recipes['immersiveengineering:mineral/pentlandite']['ores']), 'Overworld platinum')
    require(recipes['immersiveengineering:blastfurnace/steel']['slag']['tag'] == 'c:slag'
            and 'immersiveengineering:smelting/slag_glass' in recipes, 'lost slag recovery')
    require(recipes['minetorio:display_panel']['key']['I']['tag'] == 'c:plates/iron'
            and not set(recipes) & {'minetorio:iron_plate', 'minetorio:copper_plate', 'minetorio:uranium_processing'},
            'MineTorio parallel ore chain')
    require(recipes['exile_frontier:crushing/raw_prismium']['results'][0]['id'] ==
            read(ore.CORE / 'multiblocks/prism_veil_works.json')['form']['process']['input'], 'prismium')
    require(read(ore.CORE / 'multiblocks/gas_wash_plant.json')['properties']['gas_wash'] ==
            dict(gas_mb=250, fe=2000, oxygen_yield=3, acid_yield=4), 'gas cost or recovery')
    print(f'{len(pack.mods)} mod IDs, {len(pack.recipes)} indexed recipes, {len(recipes)} possible, '
          f'{len(pack.disabled)} disabled, {len(table)} metals, {len(ore.GRIT)} concentrate chains')
    return issues


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--index', type=Path)
    parser.add_argument('--mods', action='append', default=[])
    args = parser.parse_args()
    with TemporaryDirectory() as scratch:
        index = args.index or Path(scratch) / 'pins'
        if not args.index:
            providers.index(index, args.mods)
        problems = check(world.load(str(index)))
    if problems:
        raise SystemExit('\n'.join(problems))
    print('Ore processing checks passed')


if __name__ == '__main__':
    main()
