"""Compare instrumented GameTest observations against a separate exile-sim process. Fail closed."""
import argparse, csv, hashlib, json, re, subprocess
from collections import Counter
from pathlib import Path

FIELDS = 'case,tick,receiver_a,receiver_b,source_a,source_b,charge,inserted,inputs,outputs,exported,state,enabled,next'.split(',')
NAMES = {'machine_shop': 15, 'lumber_factory': 325, 'lumber_factory_full': 325}

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def compare(run, sim):
    console = run/'console.log'
    raw = console.read_text(errors='replace')
    cfg, measurements, simulations, problems, summaries = {}, {}, {}, [], {}
    for name, first, pos, initial_next, capacity, cells in re.findall(
            r'M3845-CONFIG (\w+),(\d+),(-?\d+),(\d+),(\d+),(\d+)$', raw, re.M):
        if name in cfg or name not in NAMES:
            problems.append(f'Unexpected or repeated setup {name}')
            continue
        cfg[name] = dict(start=int(first), position=int(pos), next=int(initial_next), capacity=int(capacity))
        if int(initial_next)!=int(first)+100 or int(capacity)!=(24000 if name=="machine_shop" else 16000) or int(cells)!=256:
            problems.append(f'{name} unexpected cycle, buffer or stack size')
        predictions = subprocess.run([sim, name, first, pos], capture_output=True, text=True, check=True)
        simulations[name] = list(csv.reader(predictions.stdout.splitlines()))
    for name, rest in re.findall(r'M3845-TICK (\w+),([A-Z0-9_,\-]+)', raw):
        measurements.setdefault(name, []).append([name]+rest.split(','))
    for label, data in [('server',measurements),('simulation',simulations)]:
        with (run/f'{label}.csv').open('w', newline='') as f:
            writer = csv.writer(f,lineterminator="\n")
            writer.writerow(FIELDS)
            for name in sorted(data):
                writer.writerows(data[name])
        if set(data) != set(NAMES):
            problems.append(f'{label} case set {list(data)}')
    for name, size in NAMES.items():
        observed = measurements.get(name, [])
        expected = simulations.get(name, [])
        if len(observed)!=size or len(expected)!=size or raw.count('EXILE_MACHINE_END '+name+'\n')!=1:
            problems.append(f'{name} incomplete, {len(observed)} game ticks, {len(expected)} predicted, expected {size}')
        changes, different, example, stats = [], 0, {}, Counter()
        for tick,(got,ref) in enumerate(zip(observed,expected),1):
            if len(got)!=len(FIELDS) or len(ref)!=len(FIELDS) or got[1]!=str(tick) or ref[1]!=str(tick):
                problems.append(f'{name} invalid tick {tick}')
                break
            if got!=ref:
                different+=1
                for key,actual,target in zip(FIELDS,got,ref):
                    if actual!=target:
                        stats[key]+=1
                        example.setdefault(key,dict(tick=tick,game=actual,simulation=target))
            if not changes or got[11]!=changes[-1][1]:
                changes.append([tick,got[11]])
            a,b,energy,total,inputs,outputs,exported = map(int,got[4:11])
            done=total-inputs
            if (min(a,b,energy,total,done,inputs,outputs,exported)<0 or
                energy+a+b+400*done != (40000 if name=='machine_shop' else 3200) or
                outputs+exported != 6*done+(12*256 if name.endswith('_full') else 0)):
                problems.append(f'{name} lost resources at tick {tick}')
                break
        if different: problems.append(f'{name} diverged on {different} ticks')
        summaries[name] = dict(ticks=len(observed),different=different,states=changes,counts=stats,example=example,
                               final=dict(zip(FIELDS,observed[-1])) if observed else None)
    if not (run/'exit').exists() or (run/'exit').read_text().strip()!='0':
        problems.append('Minecraft did not exit cleanly')
    if not re.search(r'All \d+ required tests passed',raw, re.I):
        problems.append('GameTest result missing')
    results=dict(setups=cfg, cases=summaries, errors=problems,
                 sha256={p.name:digest(p) for p in (console,run/'launch.json',sim,run/'server.csv',run/'simulation.csv')})
    (run/'comparison.json').write_text(json.dumps(results,indent=2)+'\n')
    print(json.dumps(results['cases']))
    for e in problems: print(e)
    return not problems

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('run',type=Path)
    parser.add_argument('sim',type=Path)
    args=parser.parse_args()
    raise SystemExit(int(not compare(args.run,args.sim.resolve())))
