"""Inventory industrial source definitions and detect changes to the reviewed domain.

Run from the repo root. Use --json for full rows including physical definitions,
--csv for review, --snapshot only after checking new, changed and removed rows.
An entry in a registry, kit or XP table does not establish Survival availability.
"""
import argparse
import csv
import hashlib
import json
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path
from machine_frames import TIERS, PANELS, RATINGS, stock_resources

HERE = Path(__file__).resolve().parent
LOCK = HERE / 'industry.lock'
DATA = 'mods/*/src/main/resources/data/*/'
CORE = Path('mods/exile-core/src/main/resources')
JAVA = Path('mods/exile-core/src/main/java/com/cybersicilian/exile_core')
ORI = Path('mods/oritech/common/src/main/java/rearth/oritech')
MAN = Path('mods/manifold/src/main/java/io/github/stainlessstasis/manifold')
DETAIL = ('construction', 'function', 'materials', 'energy', 'generation', 'controls',
          'instruments', 'automation', 'skills', 'faults', 'persistence', 'performance',
          'appearance', 'guide', 'survival', 'server', 'client', 'multiplayer', 'simulation')


def read(p):
    return json.loads(p.read_text())


def canonical(value):
    return json.dumps(value, sort_keys=True, ensure_ascii=False, separators=(',', ':'))


def tables(pattern):
    for p in sorted(Path().glob(DATA + 'exile/' + pattern + '.json')):
        yield p, p.parts[6], read(p)


def human(s):
    return s.split(':')[-1].replace('_', ' ').title()


def check_fitting_clearance(frame, plan, mounts):
    """Match Fittings.locate's first exposed part. Never discard other sides of a corner."""
    layers = frame['layers']
    parts = frame['form']['parts']
    cells = [((x, y, z), key) for y, layer in enumerate(layers)
             for z, line in enumerate(layer) for x, key in enumerate(line) if key != ' ']
    cells.sort(key=lambda pair: pair[1] != frame['controller'])
    sockets = {p for p, key in cells if key == plan['frame'] and list(p) not in plan['required']}
    blocked = {(tuple(f['at']), f['side']) for f in plan.get('reservedFaces', [])}
    for mount in mounts or ():
        side = mount['face']
        if side not in ('west', 'east', 'north', 'south') or mount['part'] != 'frame':
            continue
        axis = 0 if side in ('west', 'east') else 2
        extreme = min if side in ('west', 'north') else max
        edge = extreme(p[axis] for p, _ in cells)
        for pos, key in cells:
            if pos[axis] != edge or key in frame['form'].get('keep', []):
                continue
            options = frame['keys'].get(key, [])
            if isinstance(options, str):
                options = [options]
            if not set(options) - {'air', 'minecraft:air', 'any', '*'}:
                continue
            if parts.get(key, 'core' if key == frame['controller'] else 'frame') != 'frame':
                continue
            if pos in sockets and (pos, side) not in blocked:
                raise ValueError(f"{mount['role']} shares a socket face at {pos} {side}")
            break


def collect():
    rows = {}
    hosts = defaultdict(list)
    fittings = {}
    for path, _, data in tables('fittings/*'):
        fittings.update(data)
    for path, _, data in tables('machine_services/*'):
        for group, members in data['groups'].items():
            for host in members:
                hosts[host].append((group, str(path)))
        for name, spec in data['assemblies'].items():
            for group in spec['groups']:
                for host in data['groups'][group]:
                    hosts[host].append((name, spec))

    def add(kind, identity, path, spec, host=None, title=None, act=None):
        key = f'{kind} {identity}'
        if key in rows:
            raise ValueError('duplicate source identity ' + key)
        r = dict.fromkeys(DETAIL)
        r.update(id=identity, kind=kind, name=title or human(identity), act=act,
                 mod=(host or identity).partition(':')[0], host=host, source=str(path),
                 definition=spec, status='partial', verification='Source only')
        if host in hosts:
            r['automation'] = hosts[host]
        if host in fittings:
            fit = fittings[host]
            r.update(instruments=fit.get('instrument'), materials=fit.get('ports'),
                     mounts=fit.get('mounts'))
        rows[key] = r
        return r

    components = read(CORE / 'data/exile_core/exile/frame_components.json')
    profiles = read(HERE.parents[1] / CORE / 'data/exile_core/exile/interface_frames.json')
    for metal, (act, count, pattern) in TIERS.items():
        name = metal + '_machine_frame'
        path = CORE / 'data/exile_core/recipe' / (name + '.json')
        recipe = read(HERE.parents[1] / path)
        row = add('frame', 'exile_core:' + name, path, recipe, act=act)
        assert recipe['pattern'] == pattern and recipe['result']['count'] == count, path
        assert set(recipe['key']) == set('WSL' if metal == 'primitive' else 'RPS'), path
        row.update(construction=recipe['pattern'], materials=recipe['key'], function='Machine Frame',
                   yield_count=count, grade=metal)
    for role, (part, _, rated) in PANELS.items():
        for grade in RATINGS if rated else ('brass',):
            name = (grade + '_' if rated else '') + part
            path = CORE / 'data/exile_core/recipe' / (name + '.json')
            recipe = read(HERE.parents[1] / path)
            assert recipe['result']['id'] == 'exile_core:' + name
            row = add('facade', 'exile_core:' + name, path, recipe, act=TIERS[grade][0])
            row.update(function=role, materials=recipe['key'], construction=recipe['pattern'],
                       rating=RATINGS.index(grade)+1 if rated else None)
    for path, source in stock_resources():
        if path.parent.name != 'frame_stock':
            continue
        data = read(path)
        assert data == source, path
        grade = path.stem.split('_')[0]
        row = add('frame_stock', 'exile_core:frame_stock/' + path.stem, path.relative_to(HERE.parents[1]),
                  data, act=TIERS[grade][0])
        row.update(function=data['type'], materials=data['ingredients'])
    for p, ns, data in tables('multiblocks/*'):
        form = data.get('form', {})
        host = ns + ':' + form.get('group', p.stem)
        layers = data['layers']
        dims = [max(len(x) for layer in layers for x in layer), len(layers), max(map(len, layers))]
        r = add('layout', ns + ':' + p.stem, p, data, host,
                act=data.get('act', data.get('upgrades', {}).get('act')))
        r.update(dimensions=dims, construction=data['keys'], retained=form.get('keep', []),
                 controls=form.get('control'), appearance=form.get('model'),
                 function=form.get('process'), animation=form.get('signature'),
                 parts=form.get('parts'), geometry=layers)
        r['alternatives'] = components.get(r['id'], components.get(host))
        plan = profiles.pop(r['id'], None)
        if plan:
            check_fitting_clearance(data, plan, r.get('mounts'))
            key = plan['frame']
            assert (plan['layers'], plan['controller']) == (layers, data['controller']), p
            assert form['parts'][key] == 'frame' and key not in r['retained'], p
            assert set(plan['ports'].values()) <= set(form['parts'].values()), p
            cells = [[x, y, z] for y, layer in enumerate(layers)
                     for z, line in enumerate(layer) for x, ch in enumerate(line) if ch == key]
            assert all(pos in cells for pos in plan['required']), p
            r.update(profile=plan, required=plan['required'], roles=[*plan['ports'], 'panel', 'relay',
                     *(['meter'] if {'receiver','generator'} & plan['ports'].keys() else [])],
                     sockets=[pos for pos in cells if pos not in plan['required']],
                     simulation='Geometry contract only. Live comparison pending.')
        if host not in hosts:
            raise ValueError('uncovered layout ' + host)
    for p, ns, data in tables('multiblocks/fortifications/*'):
        ident = ns + ':fortifications/' + p.stem
        r = add('fortification', ident, p, data, act=data['act'])
        r.update(geometry=data['layers'], construction=data['keys'], alternatives=components.get(ident),
                 function=data['properties']['fortification'], controls=data['controller'])
    for p, ns, data in tables('bays/*'):
        for role, module in data.items():
            r = add('extension', ns + ':' + p.stem + '/' + role, p, module, ns + ':' + p.stem)
            r.update(geometry=module['layers'], construction=module['keys'], function=module['effect'])
    for p, ns, data in tables('service_yards/*'):
        for host, yard in data.items():
            r = add('yard', host, p, yard, host, yard['name'])
            r.update(geometry=yard['layers'], construction=yard['keys'], function=yard['assembly'])
    if profiles:
        raise ValueError('No source layout for ' + str(list(profiles)))
    for host, references in hosts.items():
        add('service', host, references[0][1], references, host)
    for p, ns, data in tables('production_routes/*'):
        for name, row in data.items():
            r = add('route', f'{ns}:{p.stem}/{name}', p, row, title=row['name'], act=row['act'])
            r.update(function=row['kind'], materials=[row.get('feed'), row.get('extra')],
                     steps=row['steps'], ticks=row['ticks'], energy=row.get('fe'))
    for p, _, data in tables('station_ladders/*'):
        # StationLadders.parse inherits the previous block only for a formed tier.
        station = None
        for n, tier in enumerate(data['tiers']):
            if 'station' in tier:
                station = tier['station']
            elif 'formed' not in tier or not station:
                raise ValueError(f"missing station in {p} tier {n + 1}")
            r = add('station', f"{station}/{data['domain']}/{n}", p, tier,
                    station, act=tier.get('act'))
            r['skills'] = tier.get('skill')
    path = CORE / 'assets/exile_core/installations.json'
    for row in read(path):
        host = row.get('host') or next(iter(row.get('recipes', {}).values()), None)
        r = add('installation', host or row['name'], path, row, host, row['name'], row['act'])
        r.update(skills=row.get('skill'), construction=row.get('stock'), function=row.get('note'),
                 instruments=row.get('dial'))
    for kind in ('machine_xp', 'handwork', 'workshop_recipes', 'kitchen_recipes'):
        for p, ns, data in tables(kind + '/**/*'):
            for identity, spec in data.items():
                if identity.startswith('_'):
                    continue
                if kind == 'machine_xp':
                    add('xp_candidate', identity, p, spec, identity)['skills'] = spec
                else:
                    add(kind, identity, p, spec)['materials'] = spec
    for kind in ('kiln_firing', 'mould_casting', 'crucible_melting'):
        for p, ns, data in tables(kind + '/*'):
            for n, spec in enumerate(data['entries']):
                add(kind, f'{ns}:{p.stem}/{n}', p, spec)['materials'] = spec
    for p in sorted(Path().glob(DATA + 'manifold/machine_kind/*.json')):
        data = read(p)
        r = add('machine_kind', p.parts[6] + ':' + p.stem, p, data)
        r.update(energy=data.get('power_w'), simulation='Manifold definition')
    p = ORI / 'init/BlockContent.java'
    block = re.compile(r'^\s*public static final Block\s+(\w+)\s*=\s*(.*)', re.M)
    for name, declaration in block.findall(p.read_text()):
        host = 'oritech:' + name.lower()
        add('block_candidate', host, p, declaration, host)
    p = MAN / 'registry/ManifoldBlocks.java'
    for name in re.findall(r'BLOCKS\.registerBlock\(\s*"([^"]+)"', p.read_text()):
        add('block_candidate', 'manifold:' + name, p, name, 'manifold:' + name)
    for mod in ('oritech', 'create', 'celestech', 'manifold', 'satiscraftory'):
        folder = Path('datapacks/exile-progression/data') / mod / 'recipe'
        for p in sorted(folder.rglob('*.json')):
            spec = read(p)
            r = add('override', f'{mod}:{p.relative_to(folder).with_suffix("")}', p, spec)
            r.update(function=spec.get('type'), materials=spec.get('ingredients'),
                     energy=spec.get('energy'), ticks=spec.get('time'))
    p = Path('tools/diegetics/processes.json')
    for name, spec in read(p).items():
        if not name.startswith('_'):
            add('procedure', name, p, spec)
    guide = defaultdict(list)
    for p in sorted(Path('tools/wiki/field/sections').glob('*.json')):
        for item in read(p):
            if isinstance(item, dict) and 'title' in item:
                guide[item['title'].casefold()].append((item.get('id'), item.get('edition')))
    for row in rows.values():
        # A title match is a cross-reference, never a transfer of playtest status.
        row['guide'] = guide.get(row['name'].casefold())
    return dict(sorted(rows.items()))


def snapshot(rows):
    return {k: hashlib.sha256(canonical({a: b for a, b in v.items() if a != 'guide'}).encode()).hexdigest()
            for k, v in rows.items()}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    for name in ('snapshot', 'json', 'csv'):
        mode.add_argument('--' + name, action='store_true')
    args = parser.parse_args()
    rows = collect()
    if args.json:
        print(json.dumps(rows, ensure_ascii=False, indent=2))
    elif args.csv:
        out = csv.writer(sys.stdout)
        columns = ['kind', 'id', 'name', 'act', 'host', 'dimensions', 'retained',
                   'alternatives', 'sockets', 'required', 'roles', 'status', 'verification', *DETAIL, 'source']
        out.writerow(columns)
        for r in rows.values():
            out.writerow([canonical(r[k]) if isinstance(r.get(k), (dict, list)) else r.get(k) for k in columns])
    else:
        new = snapshot(rows)
        print(len(new), 'rows', dict(Counter(v['kind'] for v in rows.values())))
        if args.snapshot:
            LOCK.write_text(''.join(f'{v} {k}\n' for k, v in new.items()))
            return
        old = {key: digest for digest, key in
               (line.split(' ', 1) for line in LOCK.read_text().splitlines())}
        if old != new:
            for k in sorted(old.keys() | new.keys()):
                if new.get(k) != old.get(k):
                    print('new' if k not in old else 'removed' if k not in new else 'changed', k)
            sys.exit('Review the affected rows and evidence before refreshing the snapshot.')


if __name__ == '__main__':
    main()
