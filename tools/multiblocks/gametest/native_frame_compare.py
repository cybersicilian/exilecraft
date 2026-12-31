"""Compare the native frames, installed sides and refit against Exile Sim."""
import csv
import hashlib
import json
from pathlib import Path
import subprocess
from registry_compare import need, SIDES


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def check(folder, table, executable):
    executable = Path(executable).resolve()
    plans = json.loads(table.read_text())
    definitions, expected = {}, {}
    live = json.loads((folder / 'native-footprints.json').read_text())
    for row in live['placements']:
        controller = row['controller']
        if controller in ('celestech:water_pump', 'celestech:matter_injector'):
            continue
        face = row['direction']
        yaw = SIDES.index(face) if face in SIDES else 0
        key = '/'.join([controller, row['design'], 'horizontal' if face in SIDES else face])
        entry = plans[key]
        block = entry['block']
        need(block == controller, f'Foreign design {key}')
        plan = entry['plan'] | {'port_sides':entry['sides']}
        # Derive expected rotations from the live registry. An extra shape
        # without a controller or a duplicate must not erase a required case.
        tag = f'{key}/{yaw}'
        need(tag not in definitions, f'Duplicate {tag}')
        definitions[tag] = plan
        for variant in [1, 2]:
            expected[tag, variant] = yaw
    need(set(plans) == {k.rsplit('/',1)[0] for k in definitions}, 'Unexpected structural drawing')
    read = {}
    for line in (folder / 'console.log').read_text(errors='replace').splitlines():
        if not line.startswith('M3845-RAILS '):
            continue
        _, tag, index, material, cells, total, rated = line.split()
        k = tag, int(index)
        need(k in expected and k not in read, f'Unknown or duplicate {k}')
        grades = definitions[tag]['grades']
        need(material == grades[0 if index == '1' else -1], f'Incorrect frame {k}')
        read[k] = int(cells), int(total), int(rated), material
    need(expected.keys() == read.keys(), f'Unexercised native builds {len(expected)-len(read)}')
    observed = folder / 'atlas.jsonl'
    samples = [json.loads(line) for line in observed.read_text().splitlines()]
    need(len(samples) == len(expected), 'Missing in-world layout')
    for sample in samples:
        tag, index = sample['id'], sample['variant']
        k = tag, index
        cells, total, rated, material = read[k]
        need(len(sample['cells']) == cells+1 and sample['rotation'] == expected[k], f'Cells or yaw {k}')
        need(sample['palette'][0]['id'] == tag.split('/')[0], f'Owner changed {k}')
        need({p['id'] for p in sample['palette'][1:]} == {f'exile_core:{material}_machine_frame'},
             f'Wrong material {k}')
        required = {'panel'} | set(definitions[tag]['ports'])
        a,b = sample['before'], sample['after']
        need(len(a)+len(b)==total and sum(f['role']!='panel' for f in a+b)==rated, f'Count drift {k}')
        def mask(group):
            return {(tuple(m['offset']),tuple(m['face']),m['role']) for m in group}
        need(mask(a)!=mask(b), f'Same routing twice {k}')
        for group in (a,b):
            need({mount['role'] for mount in group} == required and len(group)>len(required), f'No spare {k}')
    specs = folder / 'frame-projection.json'
    specs.write_text(json.dumps(definitions, separators=(',', ':'))+'\n')
    output = folder / 'native-sim.csv'
    with output.open('w') as out, (folder / 'native-sim.log').open('w') as err:
        subprocess.run([executable,'atlas',specs.resolve(),observed.resolve()], cwd=folder, check=True, stdout=out, stderr=err)
    checked = set()
    with output.open() as handle:
        for tag, variant, turn, cells, before, after in csv.reader(handle):
            k = tag, int(variant)
            need(k not in checked and int(turn) == expected[k] and int(cells) == read[k][0] + 1
                 and int(before)+int(after) == read[k][1], f'Projection differs {k}')
            checked.add(k)
    need(checked == read.keys(), 'Missing simulation replies')
    report = dict(orientation_cases=len(definitions),builds=len(checked),
                  members=sum(v[0] for v in read.values()), attachments=sum(v[1] for v in read.values()),
                  rated=sum(v[2] for v in read.values()), live_negative=6*len(checked),sim_negative=6*len(checked),
                  sha256={f.name:sha(f) for f in (folder/'console.log',table,observed,specs,output,executable)})
    (folder/'native-comparison.json').write_text(json.dumps(report,indent=2)+'\n')
    print({k:v for k,v in report.items() if k!='sha256'})


if __name__=='__main__':
    import sys
    check(Path(sys.argv[1]),Path(sys.argv[2]),Path(sys.argv[3]))
