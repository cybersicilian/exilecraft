"""Replay every hand treatment or stroke independently from its definition."""
import csv
import json
from collections import Counter
from pathlib import Path
import re
import subprocess
import sys

from compare import digest


def index(lines):
    result = {}
    for row in csv.reader(lines):
        if len(row) != 8:
            raise ValueError(f'Malformed stroke {row}')
        name, variant, consumed, fee, made, amount, period, destination = row
        pair = name, int(variant)
        if pair in result or pair[1] not in (0, 1, 2):
            raise ValueError(f'Duplicate or invalid layout {pair}')
        if (not consumed or int(fee) < 1 or int(period) < 1 or destination not in ('TABLE','PLAYER','EFFECT')
                or (made == '-') != (destination == 'EFFECT')
                or (int(amount) != 0 if made == '-' else int(amount) <= 0)):
            raise ValueError(f'Invalid recipe {row}')
        result[pair] = row[2:]
    return result


def reconcile(measured, replay, coverage):
    server, simulation = index(measured), index(replay)
    expected = {(name, layout) for name in coverage for layout in range(3)}
    if not expected or set(server) != expected or set(simulation) != expected:
        raise ValueError(f'Incomplete layouts {expected ^ set(server)} / {expected ^ set(simulation)}')
    errors = {str(k): (server[k], simulation[k]) for k in expected if server[k] != simulation[k]}
    if errors:
        raise ValueError(f'Live and simulation differ {errors}')
    return dict(recipes=len(coverage), outcomes=len(server), by_destination=Counter(r[-1] for r in server.values()))


def compare(folder, sim, data):
    source = folder / 'console.log'
    log = source.read_text(errors='replace')
    if ((folder / 'exit').read_text().strip() != '0' or 'M3845-ATLAS-FAIL' in log
            or 'M3845-ATLAS-TOTAL' not in log or not re.search(r'All \d+ required tests passed', log, re.I)):
        raise ValueError('GameTest did not finish cleanly')
    plans = data / 'interface_frames.json'
    recipes = {name: data / 'multiblocks' / (name.split(':')[1] + '.json')
               for name in json.loads(plans.read_text()) if name.startswith('exile_core:')}
    active = {k:f for k,f in recipes.items() if json.loads(f.read_text()).get('form', {}).get('process')}
    measured = re.findall(r'^M3845-PAID (.+)$', log, re.M)
    replay = subprocess.run([sim,'strokes',data],capture_output=True,text=True,check=True).stdout.splitlines()
    for label, rows in (('server',measured), ('simulation',replay)):
        (folder / f'strokes-{label}.csv').write_text('\n'.join(sorted(rows))+'\n')
    result = reconcile(measured, replay, active)
    faults = [measured[1:], measured+[measured[0]]]
    for field, wrong in ((2,'minecraft:bedrock'),(3,'998'),(4,'minecraft:bedrock'),(5,'999'),(6,'1234'),(7,'TABLE')):
        row = measured[0].split(',')
        row[field] = wrong if wrong != row[field] else 'PLAYER'
        faults.append([','.join(row)]+measured[1:])
    for fault in faults:
        try:
            reconcile(fault, replay, active)
        except ValueError:
            continue
        raise ValueError('Accepted damaged stroke trace')
    result['rejected_mutations'] = len(faults)
    print(result)
    result['sha256'] = {path.name:digest(path) for path in (
        source,folder/'launch.json',sim,plans,folder/'strokes-server.csv',folder/'strokes-simulation.csv',*active.values())}
    (folder/'stroke-comparison.json').write_text(json.dumps(result,indent=2)+'\n')


if __name__ == '__main__':
    compare(*map(Path,sys.argv[1:]))
