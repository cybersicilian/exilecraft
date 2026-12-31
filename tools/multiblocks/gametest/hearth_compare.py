"""Retained chambers. Independent simulation receives only commissioning inputs."""
import csv
from io import StringIO
import json
from pathlib import Path
import re
import subprocess
import sys
from compare import digest

MACHINES = ([f'bloomery_{h}' for h in range(3,9)] +
            [f'kiln_{h}' for h in range(1,6)] + ['kiln_2_mirrored','kiln_4_mirrored'])
CASES = {f'{k}-{v}' for k in MACHINES for v in range(3)}
BASE = ['tick','air_added','input','finished','delivered']


def check(name, rows, predicted, job, observed):
    kiln = name.startswith('kiln_')
    cols = BASE + (['burn_left','lit','held'] if kiln else ['celsius','air','fuel'])
    length = 4150 if kiln else 1450
    if len(rows)!=length or len(predicted)!=length or len(job)!=1 or job!=observed:
        raise ValueError(f'{name} missing observations or payment {len(rows)} {job} {observed}')
    for tick,(live,model) in enumerate(zip(rows,predicted,strict=True),1):
        if len(live)!=8 or live[0]!=str(tick):
            raise ValueError(f'{name} bad observation {tick}')
        if live!=model:
            diff={key:(v,p) for key,v,p in zip(cols,live,model,strict=True) if v!=p}
            raise ValueError(f'{name} at {tick}, live / simulated {diff}')
        if sum(map(int,live[2:5]))!=1 or min(map(int,live))<0:
            raise ValueError(f'{name} conservation at {tick}')
    if rows[-1][4]!='1':
        raise ValueError(f'{name} no delivery')
    if kiln:
        if sum(row[7]=='1' for row in rows)!=60 or rows[-1][5:]!=['0','0','0']:
            raise ValueError(f'{name} incorrect damper or burn')
    elif int(rows[400][5])>=int(rows[364][5]) or int(rows[-1][5])<1400:
        raise ValueError(f'{name} no cooling and reheating')


def compare(path,sim):
    log=(path/'console.log').read_text(errors='replace')
    if (path/'exit').read_text().strip()!='0' or 'All 1 required tests passed' not in log:
        raise ValueError('Run the natural heat test first')
    def records(tag):
        return list(csv.reader(re.findall(r'^M3845-HEAT-'+tag+r' (.+)$',log,re.M)))
    for tag in ['CONFIG','PAID','END']:
        if sorted(row[0] for row in records(tag))!=sorted(CASES):
            raise ValueError(f'Missing or duplicate {tag}')
    paid={row[0]:row for row in records('PAID')}
    results={}
    files=[path/'launch.json',path/'console.log',sim]
    refused=0
    tested=set()
    for name,start,pos,source,fuel in records('CONFIG'):
        supply=('charcoal','4000') if name.startswith('kiln_') else ('tfmg:coal_coke','6400')
        if (source,fuel)!=supply:
            raise ValueError(f'{name} missing fuel receipt')
        raw=path/f'heat-{name}.csv'
        predicted=path/f'sim-{name}.csv'
        out=subprocess.run([sim,'hearth',name,start,pos,fuel],capture_output=True,text=True,check=True)
        predicted.write_text(out.stdout)
        files.extend([raw,predicted])
        rows=list(csv.reader(StringIO(raw.read_text())))
        model=list(csv.reader(StringIO(out.stdout)))
        job=list(csv.reader(StringIO(out.stderr)))
        seen=[paid[name]]
        check(name,rows,model,job,seen)
        family=name.split('_')[0]
        if family not in tested:
            tested.add(family)
            for col in range(9):
                index=rows[21] if col<8 else seen[0]
                i=col if col<8 else 1
                old=index[i]
                index[i]=str(int(old)+1)
                try:
                    check(name,rows,model,job,seen)
                except ValueError:
                    refused+=1
                else:
                    raise ValueError(f'{name} ignored corrupt field {col}')
                finally:
                    index[i]=old
        results[name]=dict(ticks=len(rows),start=int(start),pos=int(pos),energy_source=source,
                           paid=int(job[0][1]),sent=int(rows[-1][4]))
    info=dict(ticks=sum(case['ticks'] for case in results.values()),installations=len(results),receipts=len(paid),
              fixed_fuel_banks=sum(case['energy_source']=='bank' for case in results.values()),rejected_mutations=refused)
    print(info)
    info.update(cases=results,sha256={p.name:digest(p) for p in files})
    (path/'heat-comparison.json').write_text(json.dumps(info,indent=2)+'\n')


if __name__=='__main__':
    compare(*map(Path,sys.argv[1:]))
