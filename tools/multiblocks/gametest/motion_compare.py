"""Check displayed material identity, placement and release against independently
simulated completed cuts. The client clock can trail the authoritative update.
"""
import csv
import json
from pathlib import Path
import re
import sys
from collections import Counter
from compare import digest


def check(folder):
    text = (folder / 'console.log').read_text(errors='replace')
    paired = json.loads((folder / 'client-comparison.json').read_text())
    if paired['errors'] or paired['different'] or paired['ticks'] != 545:
        raise ValueError('Complete the live comparison first')
    inputs = folder / 'client-simulation.csv'
    if digest(inputs) != paired['sha256'][inputs.name]:
        raise ValueError('Simulation changed')
    rows = list(csv.DictReader(inputs.open()))
    prior, cuts = 0, {}
    for r in rows:
        cut = int(r['fed']) - int(r['deck'])
        if cut > prior:
            cuts[int(r['tick'])] = (cut-prior,6*(cut-prior))
        prior = cut
    actual = re.findall(r'^M3845-COMMIT (.+)$', text, re.M)
    lines = [f'{tick},100,{a},{b},true,true' for tick,(a,b) in cuts.items()]
    if len(lines) != 3 or lines != actual:
        raise ValueError('Wrong live work receipts')
    counts = Counter()
    projection = re.findall(r'^M3845-PROJECTION (.+)$',text,re.M)
    errors, observed, seen, xs, ys, zs = [], set(), set(), {}, {}, {}
    for line in projection:
        raw = line.split(',')
        tick, moving, bed, stock, commit, period, used, made, events = raw
        tick, commit, stock = int(tick),int(commit),int(stock)
        if tick in seen or not 1 <= tick <= 545:
            errors.append(f'Duplicate or out of range sample {tick}')
        seen.add(tick)
        if commit:
            observed.add(commit)
            pair = cuts.get(commit)
            if not pair or used != f'stripped_oak_log={pair[0]}' or made != f'oak_planks={pair[1]}' or int(period)!=100:
                errors.append(f'Renderer has the wrong recipe at {tick}')
        elif made!='-' or used!='-':
            errors.append(f'Unpaid recipe at {tick}')
        if bed!='-' and not bed.startswith('stripped_oak_log='):
            errors.append(f'Unrelated deck contents at {tick}')
        saw_bin = False
        drawn = 0
        for event in events.split():
            stage, item, x, y, z = event.split('@')
            counts[stage] += 1
            xs.setdefault(stage,[]).append(int(x))
            ys.setdefault(stage,[]).append(int(y))
            zs.setdefault(stage,[]).append(int(z))
            name, amount = item.split('=')
            if stage in ('INLET','QUEUED','FEED','TOOL'):
                if name!='stripped_oak_log' or int(amount)<=0:
                    errors.append(f'Incorrect feed at {tick}')
                if stage=='FEED' and moving!='WORKING':
                    errors.append(f'Advancing while stopped at {tick}')
            elif stage in ('RELEASE','BIN','OUTLET'):
                if not commit or name!='oak_planks' or int(amount)<=0:
                    errors.append(f'Unpaid or incorrect product at {tick}')
                if stage!='OUTLET':
                    saw_bin=True
                    drawn+=int(amount)
                    if int(amount)>stock:
                        errors.append(f'More planks than the table owns at {tick}')
                if stage=='RELEASE' and (tick-commit<0 or tick-commit>=39):
                    errors.append(f'Release outside the committed blade cycle at {tick}')
            else:
                errors.append(f'Unknown stage {stage}')
        if drawn!=stock:
            errors.append(f'Displayed {drawn} of {stock} actual boards at {tick}')
        if stock>0 and not saw_bin:
            errors.append(f'Table stock absent at {tick}')
        if tick>=510 and events:
            errors.append(f'Phantom goods after emptying the machine at {tick}')
    if not seen or min(seen)>144 or max(seen)<510 or len(seen)<360:
        errors.append(f'Insufficient presentation samples {len(seen)}')
    if set(cuts)!=observed:
        errors.append('Some completed passes never arrived at the client')
    for name in ('INLET','FEED','TOOL','RELEASE','BIN','OUTLET'):
        if not counts[name]:
            errors.append(f'No visible {name}')
    for name, dist in [('FEED',400),('RELEASE',650),('INLET',250),('OUTLET',250)]:
        if name in xs and max(xs[name])-min(xs[name])<dist:
            errors.append(f'No material travel at {name}')
    if 'BIN' in ys and max(ys['BIN'])-min(ys['BIN'])<300:
        errors.append('The pile never grew')
    if xs.get('FEED') and xs.get('RELEASE') and max(xs['FEED'])>=min(xs['RELEASE']):
        errors.append('Stock crosses the blade before the cut')
    report = dict(samples=len(seen),cuts=sorted(cuts),counts=counts,errors=errors[:10],
                  bounds={k:[[min(a[k]),max(a[k])]for a in [xs,ys,zs]]for k in xs},
                  evidence={p.name:digest(p)for p in [folder/'console.log',folder/'client-comparison.json',inputs]})
    (folder/'motion.json').write_text(json.dumps(report,indent=2)+'\n')
    print({k:v for k,v in report.items() if k not in ('evidence','bounds')})
    return not errors


if __name__=='__main__':
    sys.exit(0 if check(Path(sys.argv[1])) else 1)
