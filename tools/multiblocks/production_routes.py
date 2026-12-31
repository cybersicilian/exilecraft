"""Build bulk tuning contracts, validate the whole route network and print its recipe book."""
import argparse
import csv
import io
import json
import re
import sys
import zipfile
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / 'tools/lang'))
import physical_units  # noqa: E402

DATA = ROOT / 'mods/exile-core/src/main/resources/data/exile_core'
ROUTES = DATA / 'exile/production_routes'
ID = re.compile(r'[a-z0-9_.-]+:[a-z0-9_./-]+')
KINDS = {'PRODUCT': {}, 'AURA': {'radius': 96, 'seconds': 3600},
         'SERVICE': {'seconds': 3600}, 'REPAIR': {'durability': 1024}, 'CHARGE': {'fe': 10000000}}


def read(file):
    def unique(entries):
        obj = dict(entries)
        if len(obj) != len(entries):
            raise ValueError(f'{file}: duplicate key')
        return obj
    return json.loads(file.read_text(), object_pairs_hook=unique)


def families():
    acts = {}
    for f in ROOT.glob('mods/*/src/main/resources/data/*/exile/multiblocks/*.json'):
        data = read(f)
        host = f.parents[2].name + ':' + (data.get('form', {}).get('group') or f.stem)
        act = data.get('act', data.get('upgrades', {}).get('act', 0))
        acts[host] = min(acts.get(host, act), act)
    return acts


def tuning(acts):
    steps = read(HERE / 'route_tuning.json')
    # A tuning line needs every upstream station. Its bench alternative stays at the part's own act.
    loaders = read(DATA.parents[1] / 'assets/exile_core/loader_stock.json')
    routes = {}
    for machine, parts in read(HERE / 'frame_components.json').items():
        host = 'exile_core:' + machine
        for spec in parts.values():
            part = spec['id']
            recipe, = (DATA / 'recipe/working_part').glob('*/tuned_' + part + '.json')
            row = read(recipe)
            assert row['result']['id'] == 'exile_core:tuned_' + part
            assert ''.join(row['pattern']).count('D') == 4 and row['key']['C']['item'] == 'exile_core:' + part
            stops = [*steps.pop(part), host]
            act = max(max(acts.get(key, 0), loaders.get(key, {}).get('act', 0)) for key in stops)
            routes[part] = dict(name='Tune ' + part.replace('_', ' '), act=act, ticks=40 + 10 * act,
                                steps=[[s] for s in stops],
                                feed=dict(item=row['key']['C']['item'], count=1),
                                extra=dict(item=row['key']['D']['item'], count=3), kind='PRODUCT',
                                product=dict(item=row['result']['id'], count=1))
    assert not steps, steps
    return routes


def validate(rows, acts):
    hosts, stock, bindings = set(), set(), {}
    for key, r in rows.items():
        kind = r['kind']
        assert kind in KINDS and r['name'].strip(), key
        for field, maximum in dict(act=10, ticks=72000, **KINDS[kind]).items():
            low = {'act': 2, 'ticks': 20}.get(field, 1)
            assert type(r[field]) is int and low <= r[field] <= maximum, (key, field)
        assert 2 <= len(r['steps']) <= 12, key
        seen = set()
        for slot in r['steps']:
            assert isinstance(slot, list) and slot, key
            for h in slot:
                assert ID.fullmatch(h) and h not in seen and r['act'] >= acts.get(h, 0), (key, h)
                pair = (h, r['feed']['item'])
                assert pair not in bindings, (key, bindings.get(pair), pair)
                bindings[pair] = key
                seen.add(h)
                hosts.add(h)
        if kind == 'AURA':
            assert ID.fullmatch(r['effect']), key
        assert ('product' in r) == (kind == 'PRODUCT') and ('effect' in r) == (kind == 'AURA'), key
        used = set()
        for k in ['feed', 'extra'] + (['product'] if kind == 'PRODUCT' else []):
            item, count = r[k]['item'], r[k]['count']
            assert ID.fullmatch(item) and type(count) is int and 1 <= count <= 64, key
            assert item not in used and item != 'minecraft:air', key
            used.add(item)
            stock.add(item)
    assert not acts.keys() - hosts, ('unserved families', acts.keys() - hosts)
    main = read(DATA / 'exile/machine_services/main.json')
    scalable = {h for cap in main['assemblies'].values() if cap['kind'] in ('efficiency','speed')
                for group in cap['groups'] for h in main['groups'][group]}
    for key, r in rows.items():
        if r['kind'] == 'SERVICE':
            assert sum(bool(set(slot) & scalable) for slot in r['steps']) >= 2, ('no service pair', key)
    # Several construction recipes supply masonry or an inactive controller. Require its formed face instead.
    formed = {'immersiveengineering:cokebrick':'immersiveengineering:coke_oven',
              'immersiveengineering:blastbrick':'immersiveengineering:blast_furnace',
              'immersiveengineering:blastbrick_reinforced':'immersiveengineering:advanced_blast_furnace',
              'immersiveengineering:heavy_engineering':'immersiveengineering:excavator',
              'complicated_bees:mellarium_base':'complicated_bees:mellarium_controller'}
    for spec in read(DATA.parents[1] / 'assets/exile_core/installations.json'):
        block = spec.get('host') or next(iter(spec['recipes'].values()))
        required = formed.get(block, block.removesuffix('_disabled'))
        assert required in hosts | stock, ('unserved installation', spec['name'], required)
    ledger = {}
    for f in (ROOT / 'docs/progression/ledger').glob('*.csv'):
        with f.open() as src:
            for row in csv.DictReader(src):
                if row['item'] in hosts | stock:
                    ledger[row['item']] = row
    for key, r in rows.items():
        for slot in r['steps'] + [[r[k]['item']] for k in ('feed', 'extra', 'product') if k in r]:
            assert any(h not in ledger or (ledger[h]['change'] not in ('cut','merge') and
                       (not ledger[h]['act'].isdigit() or int(ledger[h]['act']) <= r['act'])) for h in slot), (key, slot)
    return hosts, stock


def installed(mods, hosts, stock, acts):
    blocks, items = set(), set()
    def scan(z, nested=False):
        for name in z.namelist():
            if nested and name.endswith('.jar'):
                with zipfile.ZipFile(io.BytesIO(z.read(name))) as inner:
                    scan(inner)
            m = re.fullmatch(r'assets/([^/]+)/(blockstates|models/item)/([^/]+)\.json', name)
            if m:
                (blocks if m[2] == 'blockstates' else items).add(m[1] + ':' + m[3])
    for jar in mods.glob('*.jar'):
        with zipfile.ZipFile(jar) as z:
            scan(z, 'aeronautics' in jar.name.lower())
    for f in (DATA.parents[1] / 'assets/exile_core/models/item').glob('*.json'):
        items.add('exile_core:' + f.stem)
    missing = {i for i in ((hosts - blocks - acts.keys()) | (stock - items)) if not i.startswith('minecraft:')}
    assert not missing, ('missing assets in mod jars or native source', sorted(missing))


def book(rows):
    lines = ['# Production routes', '',
             'From Act 2, point a wall-mounted Smart Observer at each station and put a machine core behind it. '
             'Use a separate core at each stop. A powered shutoff lever disconnects the station.',
             '', 'For an active End portal, aim at the outside of a filled frame. At a Twilight portal, '
             'aim at a grass or dirt block on the edge of the pool. The next block along that line must be '
             'the active portal. Keep the rim and the portal loaded and accessible. '
             'The observer reads the portal through that one block. It does not transfer anything through it.',
             '', 'The listed Act unlocks the route at a working station. Building the workshop can take longer. '
             'Allow Act 9 for a Stellar Fabricator, its circuits and coils, and titanium plate. '
             'Use an existing station sooner if you can reach it.',
             '', 'Use a book on a core to see unlocked routes. Move the book to your off hand and hold the first ingredient. '
             'Use each core in order. At the last core, check the bill and use it again to pay. '
             'Repeat batches there while the line stays loaded in one dimension. Revisit an earlier step to reroute from it.',
             '', 'Carry the second ingredient in your inventory. Only plain stacks count. The book stays with you. '
             'Recovery time applies per player and route. Equipment work repairs worn repairable armour or charges hotbar devices up to their acceptance limits. '
             'Stay within six blocks of the final core to charge. A reserve pauses when devices fill or the outlet disconnects. '
             'Run another commissioned charging route to move any balance there without a second payment. '
             'Area effects reach the operator and nearby allies. A refused batch takes nothing.',
             '', 'For service runs, fit a compatible speed or efficiency cap on the cores you want to enhance. '
             'Each eligible controller on the route receives one extra unit of fitting strength for the duration. '
             'A controller can hold one boost at a time. Keep the fitting connected. Storage and chamber limits stay fixed.',
             '', 'Craft standard parts first. Each tuning route uses three tuning ingredients, saving one per part. '
             'You can still tune on the bench before building the line.', '']
    import working_parts
    def label(s):
        if s.startswith("exile_core:"):
            row = working_parts.FIT.get(s.split(":")[1], {})
            if "machine_name" in row:
                return row["machine_name"]
        return s.split(':')[-1].replace('_',' ').title()
    def name(s):
        return label(s) + ' (' + s.split(':')[0] + ')'
    def cost(c):
        return str(c['count']) + ' × ' + name(c['item'])
    for act in sorted({r['act'] for r in rows.values()}):
        lines.extend([f'## Act {act}', '', '| Job | Stations in order | Hold | Supply | Result | Recovery |',
                      '|---|---|---|---|---|---:|'])
        for r in sorted(rows.values(), key=lambda r:r['name']):
            if r['act'] != act:
                continue
            stops = ' → '.join(' / '.join(map(name, choices)) for choices in r['steps'])
            match r['kind']:
                case 'PRODUCT': out = cost(r['product'])
                case 'SERVICE': out = f"Fitting strength +1 · {r['seconds']}s"
                case 'REPAIR': out = f"+{r['durability']} per armour piece"
                case 'CHARGE': out = f"Up to {physical_units.stored(r['fe'])}"
                case 'AURA': out = f"{label(r['effect'])} · {r['seconds']}s · {r['radius']}m"
            lines.append(f"| {r['name']} | {stops} | {cost(r['feed'])} | {cost(r['extra'])} | {out} | {r['ticks']/20:g}s |")
        lines.append('')
    return '\n'.join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write', action='store_true')
    parser.add_argument('--mods', type=Path)
    args = parser.parse_args()
    acts = families()
    tuned = tuning(acts)
    generated = ROUTES / 'tuning.json'
    files = {p.stem:read(p) for p in ROUTES.glob('*.json') if p != generated}
    files['tuning'] = tuned
    rows = {f'{f}/{k}':r for f, data in files.items() for k,r in data.items()}
    hosts, stock = validate(rows, acts)
    if args.mods:
        installed(args.mods, hosts, stock, acts)
    for path, expected in [(generated, json.dumps(tuned, indent=2) + '\n'), (ROOT / 'docs/machine-routes.md', book(rows))]:
        if args.write:
            path.write_text(expected)
        elif path.read_text() != expected:
            raise SystemExit(f'{path} is stale. Run production_routes.py --write')
    print(len(rows), 'routes,', len(hosts), 'station IDs,', len(acts), 'native families,', len(tuned), 'tuned internals')
    print(Counter(r['kind'] for r in rows.values()))


if __name__ == '__main__':
    main()
