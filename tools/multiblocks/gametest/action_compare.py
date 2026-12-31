"""Correlate hand or shaft delivery, simulated recipe and client process poses.
Use the exact data snapshot from the client run. The caller still reviews the
screenshots to judge framing, silhouette, lighting and physical occlusion.
"""
from collections import Counter, defaultdict
from pathlib import Path
import json
import re
import subprocess
import sys
from compare import digest
from stroke_compare import index


def read_events(rows, simulation):
    jobs = {}
    for line in rows:
        fields = line.split(',')
        if len(fields) != 10:
            raise ValueError('Malformed delivery')
        machine, mode, *values, when, age = fields
        key = machine, int(mode)
        if key in jobs or key not in simulation or values != simulation[key]:
            raise ValueError(f'Unexpected payment {line}')
        jobs[key] = (int(when), int(age))
    return jobs


def inspect(key, recipe, paid, rows, action):
    used, fee, made, amount, duration, delivery = recipe
    period = int(duration)
    counts = Counter()
    points = defaultdict(set)
    seen = set()
    phase_ticks = defaultdict(list)
    for tick, age, start, span, state, effect, shaft, poses in rows:
        tick, age, start, span = map(int, (tick, age, start, span))
        if tick in seen or age < 28 or age > 1500 or effect != action:
            raise ValueError(f'{key} duplicated or unexpected view {tick}')
        seen.add(tick)
        if start and (start != paid[0] or span != period):
            raise ValueError(f'{key} client job differs at {tick}')
        phase = (tick - paid[0] + .5) / period
        stages = Counter()
        for marker in poses.split():
            stage, material, units, x, y, z, w, h, degrees, glow = marker.split('@')
            if stage not in ('INLET','QUEUED','FEED','TOOL','RELEASE','BIN'):
                raise ValueError(f'{key} unexpected material destination {stage}')
            if min(int(w), int(h), int(units)) < 1 or glow not in ('true','false'):
                raise ValueError(f'{key} invalid rendered size or payload')
            output = stage in ('RELEASE','BIN')
            if material != (made if output else used):
                raise ValueError(f'{key} wrong workpiece {marker}')
            if output and (delivery == 'EFFECT' or not start and stage != 'BIN' or phase < .58):
                raise ValueError(f'{key} premature or fabricated output at {tick}')
            if stage == 'BIN' and delivery != 'TABLE':
                raise ValueError(f'{key} transient product appeared in storage')
            if stage in ('TOOL','RELEASE') and not 0 <= phase < 1:
                raise ValueError(f'{key} action outside the paid cycle')
            if stage == 'TOOL' and (not start or phase < .32 or phase >= .58):
                raise ValueError(f'{key} tool out of phase')
            if stage in ('FEED','TOOL','RELEASE') and start and state != 'WORKING':
                raise ValueError(f'{key} step while stopped')
            counts[stage] += 1
            stages[output] += int(units)
            phase_ticks[stage].append(tick)
            points[stage].add(tuple(map(int,(x,y,z,w,h,degrees)))+(glow,))
        if stages[True] > int(amount) or stages[False] > int(fee):
            raise ValueError(f'{key} excess visible stock at {tick}')
    needed = {'FEED','TOOL'}
    if delivery != 'EFFECT':
        needed.add('RELEASE')
    if not needed <= counts.keys() or len(points['FEED']) < 2 or len(points['TOOL']) < 2:
        raise ValueError(f'{key} missing motion {counts}')
    if min(phase_ticks['FEED']) >= min(phase_ticks['TOOL']):
        raise ValueError(f'{key} tool used before feed')
    if delivery != 'EFFECT' and min(phase_ticks['RELEASE']) <= max(phase_ticks['TOOL']):
        raise ValueError(f'{key} out of order release')
    return dict(machine=key[0], mode=key[1], action=action, destination=delivery, tick=paid[0],
                samples=len(seen), stages=counts, poses={k:len(v) for k,v in points.items()})


def compare(run, tool, resources):
    source = run / 'console.log'
    log = source.read_text(errors='replace')
    status = json.loads((run/'exit.json').read_text())
    data = resources / 'data/exile_core/exile'
    plan = resources / 'assets/exile_core/process_paths.json'
    routes = json.loads(plan.read_text())
    if (not status['complete'] or status['code'] or 'M3845-GALLERY-FAIL' in log or '/FATAL]' in log):
        raise ValueError('Unfinished or failed tour')
    simulation = index(subprocess.run([tool,'strokes',data],text=True,capture_output=True,check=True).stdout.splitlines())
    events = read_events(re.findall(r'^M3845-ONSTAGE (.+)$',log,re.M),simulation)
    samples = defaultdict(list)
    for row in re.findall(r'^M3845-ACTION (.+)$',log,re.M):
        name, mode, *components = row.split(',',9)
        samples[(name,int(mode))].append(components)
    if not events or events.keys() != samples.keys():
        raise ValueError('Unmatched server and client observations')
    shots = {name: digest(run/'screenshots'/name) for name in status['shots']}
    if shots != status['shots']:
        raise ValueError('Changed screenshots')
    outputs = []
    for key, paid in events.items():
        short = key[0].split(':')[1]
        spec = json.loads((data/'multiblocks'/f'{short}.json').read_text())
        for stage in ('feed','internal','release'):
            suffix = '-' + short.replace('_','-') + '-' + stage + '.png'
            if sum(f.endswith(suffix) for f in shots) != 1:
                raise ValueError(f'Missing shot {suffix}')
        action = routes[spec['form']['model']]['action']
        outputs.append(inspect(key, simulation[key], paid, samples[key], action))
    remaining = sorted({k[0] for k in simulation} - {k[0] for k in events})
    result = dict(actions=len(events), samples=sum(o['samples'] for o in outputs),
                  screenshots=len(shots), missing=remaining)
    print(result)
    result.update(machines=outputs,sha256={p.name:digest(p) for p in (source,run/'inputs.json',run/'exit.json',plan,tool)})
    (run/'action-comparison.json').write_text(json.dumps(result,indent=2)+'\n')


if __name__=='__main__':
    compare(*map(Path,sys.argv[1:]))
