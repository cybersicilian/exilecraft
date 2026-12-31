"""Check and retain native controller layouts from a private Minecraft server.
No jar or source inventory is sufficient to pass this check on its own.
"""
import argparse
from collections import Counter, defaultdict
import csv
import hashlib
import json
from pathlib import Path
import re

TABLES = Path(__file__).resolve().parents[3] / 'docs/multiblocks/native'
SIDES = ('north', 'east', 'south', 'west')
ORIGIN = (0, 0, 0)


def need(condition, message):
    if not condition:
        raise ValueError(message)


def unique(d, key, value):
    need(key not in d, f'Duplicate {key}')
    d[key] = value


def fields(parts):
    return dict(part.split('=', 1) for part in parts)


def points(text):
    if text == 'unsupported':
        return []
    need(text.startswith('[') and text.endswith(']'), f'Malformed coordinates {text}')
    return [tuple(map(int, p)) for p in re.findall(r'\((-?\d+),(-?\d+),(-?\d+)\)', text)]


def positions(text, roles=False):
    result = {}
    if text:
        for entry in text.split(';'):
            a = entry.split(',')
            need(len(a) == (4 if roles else 3), f'Invalid footprint {entry}')
            unique(result, tuple(map(int, a[:3])), a[3] if roles else 'reserved')
    return result


def turn(pos, side):
    x, y, z = pos
    for _ in range(SIDES.index(side)):
        x, z = -z, x
    return x, y, z


def capture(log):
    registry, shapes, outcomes, pairs = {}, {}, {}, {}
    found = None
    ports = {}
    for line in log.splitlines():
        if not line.startswith(('M3845-BLOCK', 'M3845-PORTS ', 'M3845-OR ', 'M3845-CE ', 'M3845-PAIR ')):
            continue
        kind, *parts = line.split()
        if kind == 'M3845-BLOCK':
            name, block, entity = parts
            unique(registry, name, (block, entity))
        if kind == 'M3845-BLOCKS':
            need(found is None and len(registry) == int(parts[0]), 'Truncated registry')
            found = set(parts[1].split(','))
        if kind == 'M3845-PORTS':
            block, plan, side, *sides = parts
            values = {face:tuple(map(int,flags.split(','))) for face,flags in fields(sides).items()}
            need(set(values) == set(SIDES) | {'up','down'} and len(sides) == 6, f'Missing side {block}')
            need(all(len(v) == 4 and min(v) >= 0 and max(v[2:]) <= 1 for v in values.values()),
                 f'Malformed side exposes {block}')
            unique(ports,(block,plan,side),values)
        if kind == 'M3845-OR':
            item = fields(parts)
            name, facing = item['id'], item['state_facing']
            key = name, name.split(':', 1)[1], facing
            need(item['status'] in ('ok', 'formed'), f'Unverified {key} {item}')
            if item['status'] == 'formed':
                unique(outcomes, key, item)
            else:
                cores, addons = points(item['core']), points(item['addon'])
                need(name in registry and registry[name][1] == item['be_class'], f'Controller mismatch {key}')
                need(cores and ORIGIN not in cores and len(set(cores)) == len(cores), f'Invalid cores {key}')
                unique(shapes, key, dict(cores=sorted(cores), addons=sorted(addons), facing=item['core_facing']))
        if kind == 'M3845-CE':
            name, plan, side, tier, walls, *rest = parts
            key = name, plan, side
            item = fields(rest)
            if 'layout' in item:
                layout = positions(item['layout'], True)
                reserved = positions(item['reserved'])
                need(not layout.keys() & reserved.keys(), f'Conflicting roles {key}')
                unique(shapes, key, dict(tier=int(tier), walls=int(walls), model=item['model'],
                                         animation=item['animation'], reserved=sorted(reserved),
                                         cells=sorted((*p, v) for p, v in layout.items())))
            else:
                unique(outcomes, key, item)
        if kind == 'M3845-PAIR':
            name, side, *rest = parts
            item = fields(rest)
            need(item['facing'] == side and item['formed'] == 'true', f'Unformed pair {name} {side}')
            cells = positions(item['parts'], True)
            count = 0 if name == 'celestech:water_pump' else 3 if name == 'celestech:structure_loader' else 1
            need(ORIGIN not in cells and len(cells) == count and all(
                value == 'celestech:machine_part' for value in cells.values()), f'Incorrect attached parts {name} {side}')
            unique(pairs, (name, name.split(':', 1)[1], side), dict(pair=sorted(cells)))
    need(found is not None and set(shapes) == set(outcomes), 'Missing inspection or build result')
    need(set(ports) == shapes.keys() | pairs.keys(), 'Missing connection survey')
    for designs in [shapes,pairs]:
        for key, value in designs.items():
            value['ports']=ports[key]
    return registry, found, shapes, outcomes, pairs


def rotations(shapes):
    groups = defaultdict(dict)
    for (block, pattern, side), design in shapes.items():
        groups[block, pattern][side] = design
    for key, by_side in groups.items():
        if 'none' in by_side:
            need(set(by_side) == {'none'}, f'Mixed facing modes {key}')
            continue
        need(set(by_side) in (set(SIDES), set(SIDES) | {'up', 'down'}), f'Incomplete rotations {key}')
        north = by_side['north']
        for side in SIDES[1:]:
            for section in ['cores', 'cells', 'reserved', 'pair', 'addons']:
                if section not in north:
                    continue
                expected = sorted((*turn(p[:3], side), *p[3:]) for p in north[section])
                need(expected == by_side[side][section], f'Offset mismatch {key} {side} {section}')
    return groups


def verify(data, tables=TABLES):
    registry, found, shapes, outcomes, pairs = data
    references = {}
    for ns in ('celestech', 'oritech', 'create'):
        with (tables / (ns + '.csv')).open(encoding='utf-8') as handle:
            rows = list(csv.DictReader(handle))
        references[ns] = {row['controller_id'] for row in rows}
        need(not references[ns] - registry.keys(), f'Absent {ns} IDs {references[ns] - registry.keys()}')
    need(references['oritech'] == found == {key[0] for key in shapes if 'cores' in shapes[key]},
         'Oritech controller roster does not match the assembly survey')
    native = shapes | pairs
    need(references['celestech'] == {k[0] for k in native if k[0].startswith('celestech:')},
         'CelesTech reference and assembly inventories disagree')
    proof = Counter()
    for key, shape in shapes.items():
        result = outcomes[key]
        if 'cores' in shape:
            expected = 7 if key[0] == 'oritech:unstable_container' else 2
            need(int(result['parts']) == len(shape['cores']) and float(result['quality']) == expected,
                 f'Native core count or quality changed {key}')
            proof['oritech_assemblies'] += 1
        elif not shape['cells']:
            need(key[0] == 'celestech:matter_injector' and result.get('standalone') == 'true'
                 and result.get('facing') == key[2], f'Unexpected empty drawing {key}')
            proof['celestech_standalone'] += 1
        else:
            need(sum(c[3]!='AIRE' for c in shape['cells']) == shape['walls'], f'Paid wall count {key}')
            for state in ('formed', 'broken', 'repaired', 'live', 'held', 'withdrawn',
                          'packed', 'placed', 'spent', 'returned'):
                need(result.get(state) == 'true', f'Failed {state} check {key}')
            need(result.get('count') == '1' and int(result['quality']) == shape['tier'], f'Package count or tier {key}')
            if key[0] == 'celestech:energy_bank':
                height = int(key[1].split('_')[-1]) if '_' in key[1] else 3
                need(int(result['height']) == height, f'Bank size {key}')
            proof['celestech_rebuilt'] += 1
    for design in pairs.values():
        proof['celestech_compact' if design['pair'] else 'celestech_standalone'] += 1
    groups = rotations(native)
    proof['designs'] = len(groups)
    proof['placements'] = len(native)
    proof['sides'] = sum(len(v['ports']) for v in native.values())
    proof['registry_rows'] = len(registry)
    proof['create_registered_only'] = len(references['create'])
    # Fixed minima for the shipped packs. A disappearing variant or a missing
    # vertical placement is an audit failure even if other families expanded.
    need(proof['oritech_assemblies'] >= 107 and proof['celestech_rebuilt'] >= 92
         and proof['celestech_compact'] >= 64 and proof['celestech_standalone'] >= 8, 'Incomplete native test')
    return proof


def negative_controls(data,tables):
    registry, _, shapes, outcomes, pairs = data
    furnace = ('oritech:powered_furnace_block','powered_furnace_block','east')
    bank = ('celestech:energy_bank','banco_6','north')
    pair = ('celestech:structure_loader','structure_loader','north')
    changes = [(outcomes[furnace],'quality','3'), (outcomes[furnace],'parts','4'),
               (shapes[furnace],'cores',[(8,7,6)]), (shapes[bank],'walls',0),
               (outcomes[bank],'count','2'), (outcomes[bank],'spent','false'),
               (outcomes[bank],'packed','false'), (outcomes[bank],'height','3'),
               (outcomes[bank],'repaired','false'), (outcomes[bank],'returned','false'),
               (outcomes[bank],'withdrawn','false'), (pairs[pair],'pair',[(1,2,3)])]
    for row,key,wrong in changes:
        prior = row[key]
        row[key] = wrong
        try:
            verify(data, tables)
        except ValueError:
            pass
        else:
            raise ValueError(f'Undetected change to {key}')
        finally:
            row[key] = prior
    return len(changes)


def compare(folder, tables=TABLES):
    need((folder / 'exit').read_text().strip() == '0', 'GameTest launch failed')
    path = folder / 'console.log'
    log = path.read_bytes()
    text = log.decode(errors='replace')
    need(text.count('M3845-REGISTRY complete') == 1 and 'All 1 required tests passed' in text,
         'Expected a complete native registry GameTest')
    data = capture(text)
    proof = verify(data, tables)
    proof["mutations_rejected"] = negative_controls(data,tables)
    registry, _, shapes, outcomes, pairs = data
    records = [dict(controller=k[0], design=k[1], direction=k[2], entity=registry[k[0]][1],
                    layout=v, formation=outcomes.get(k, {'formed': 'true'}))
               for k, v in sorted((shapes | pairs).items())]
    report = {'sha256': hashlib.sha256(log).hexdigest(), 'counts': proof, 'placements': records}
    (folder / 'native-footprints.json').write_text(json.dumps(report, separators=(',', ':')) + '\n')
    print(json.dumps(proof, sort_keys=True))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('folder', type=Path)
    args = parser.parse_args()
    compare(args.folder)
