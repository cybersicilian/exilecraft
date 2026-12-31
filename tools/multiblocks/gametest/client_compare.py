"""Compare a completed Exile Lens tour with the independent Exile Sim mill schedule."""
import csv
import json
import re
import subprocess
import sys
from pathlib import Path
from compare import digest

FIELDS='tick,fed,supplied,deck,table,delivered,charge,state,due'.split(',')


def compare(run, sim):
    text = (run / 'console.log').read_text(errors='replace')
    report = json.loads((run / 'exit.json').read_text())
    setup = re.findall(r'^M3845-CLIENT-CONFIG (\d+),(-?\d+),145,12,4800,545(,345)?$', text, re.M)
    if len(setup) != 1:
        raise ValueError('Missing or repeated client rig')
    traces = {'server': [s.split(',') for s in re.findall(r'^M3845-CLIENT (.+)$', text, re.M)]}
    mode = 'client-stock' if setup[0][2] else 'client'
    simrun = subprocess.run([sim, mode, *setup[0][:2]], check=True, text=True, capture_output=True)
    traces['simulation'] = list(csv.reader(simrun.stdout.splitlines()))
    errors = []
    if (report['code'] or not report['complete'] or not report['shots'] or 'M3845-WRONG-OUTPUT' in text
            or text.count('M3845-CLIENT-END exile_core:lumber_factory\n') != 1):
        errors.append('Incomplete game or invalid goods')
    for name, sha in report['shots'].items():
        if digest(run / 'screenshots' / name) != sha:
            errors.append('Modified capture ' + name)
    for token in ['FaceScreen', 'MachinePanelScreen', 'wall=2 plate=true', 'moving=true', 'M3845-JOIN ']:
        if token not in text:
            errors.append('No client evidence for ' + token)
    files = [run / name for name in ('console.log','inputs.json','exit.json')]
    for name, rows in traces.items():
        if len(rows) != 545:
            errors.append(f'{name} has {len(rows)} ticks')
        path = run / f'client-{name}.csv'
        files.append(path)
        with path.open('w',newline='') as f:
            writer = csv.writer(f,lineterminator='\n')
            writer.writerow(FIELDS)
            writer.writerows(rows)
    transitions, examples, different = [], {}, 0
    for t,(seen,predicted) in enumerate(zip(*traces.values()),1):
        if len(seen)!=len(FIELDS) or len(predicted)!=len(FIELDS) or seen[0]!=str(t) or predicted[0]!=str(t):
            errors.append(f'Bad row at {t}')
            break
        fed, supply, logs, made, sent, energy = map(int,seen[1:7])
        if min(fed,supply,logs,made,sent,energy)<0 or fed>12 or supply>4800 or logs>fed or (
                made+sent!=6*(fed-logs) or energy+400*(fed-logs)!=supply):
            errors.append(f'Invalid balance at {t}')
            break
        if seen != predicted:
            different += 1
            for key,x,y in zip(FIELDS,seen,predicted):
                if x!=y:
                    examples.setdefault(key,dict(tick=t,actual=x,expected=y))
        if not transitions or transitions[-1][-1]!=seen[7]:
            transitions.append([t,seen[7]])
    if different:
        errors.append(f'{different} ticks differed')
    final = traces['server'][-1] if traces['server'] else []
    if final[1:7] != ['12','4800','0','0','72','0']:
        errors.append('Mill failed to clear')
    results = dict(formed=int(setup[0][0]),position=int(setup[0][1]),states=transitions,errors=errors,
                   ticks=len(traces['server']),different=different,examples=examples,final=final,
                   sha256={f.name:digest(f) for f in [sim,*files]})
    (run / 'client-comparison.json').write_text(json.dumps(results,indent=2)+'\n')
    print({k:v for k,v in results.items() if k!='sha256'})
    return not errors


if __name__=='__main__':
    sys.exit(0 if compare(*(Path(p).resolve() for p in sys.argv[1:])) else 1)
