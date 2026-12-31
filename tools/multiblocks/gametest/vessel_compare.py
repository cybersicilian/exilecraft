"""Retained work cells. Feed the simulation only site, climate and setup data."""
import csv
from io import StringIO
import json
from pathlib import Path
import re
import subprocess
import sys
from compare import digest

CASES={f'{name}-{variant}' for name in ('biogas_digester','latex_works') for variant in (1,2)}
GAS='tick rich seeds substrate_10 dome exported sludge bin field period next'.split()
LATEX='tick latex water bowl hanging dry_left charge press bowls sheets cleared'.split()


def verify(name,rows,model,actual,projected,cap):
    latex=name.startswith('latex_')
    columns=LATEX if latex else GAS
    if len(rows)!=(1900 if latex else 20800) or len(rows)!=len(model):
        raise ValueError(f'{name} incomplete')
    if actual!=projected or len(actual)!=(3 if latex else 5):
        raise ValueError(f'{name} work {actual} vs {projected}')
    for i,(record,expected) in enumerate(zip(rows,model,strict=True),1):
        if len(record)!=len(columns) or int(record[0])!=i or record!=expected:
            diff={k:(a,b) for k,a,b in zip(columns,record,expected) if a!=b}
            raise ValueError(f'{name} tick {i} observed/predicted {diff}')
        data=list(map(int,record))
        if min(data)<0:
            raise ValueError(f'{name} negative amount at {i}')
        if latex:
            _,sap,water,bowl,hanging,drying,charge,ready,bowls,sheets,cleared=data
            batches=hanging+ready+sheets
            balanced=(sap+4*batches==min(i,8) and bowl+bowls==4*batches and
                      water+250*batches==250*((i>=150)+(i>=151)) and
                      charge+1000*(sheets+ready)==1000*((i>=1550)+(i>=1630)) and
                      (not ready or cleared) and drying<=1200)
        else:
            _,rich,seeds,mix,tank,sent,sludge,bin_count,delivered,period,nxt=data
            paid=sludge+4*(bin_count+delivered)
            balanced=(mix+10*(rich+paid)+3*seeds==10*min(i,63)+3*min(4,max(0,i-63)) and
                      mix<=640 and tank<=cap and tank+sent==cap+paid*250 and period>=400 and nxt+20>i)
        if not balanced:
            raise ValueError(f'{name} unbalanced at {i}')
    if latex:
        if rows[-1][8:10]!=['8','2'] or rows[139][1]!='8' or rows[1430][4:6]!=['2','0'] or rows[1710][4:8]!=['1','0','1000','1']:
            raise ValueError(f'{name} missing blocked or resumed phase')
    elif rows[429][2:4]!=['1','639'] or rows[-1][3:9]!=['602',str(cap),'1000','0','0','1']:
        raise ValueError(f'{name} missing partial load, full gas or sludge payout')


def compare(path,sim):
    log=(path/'console.log').read_text(errors='replace')
    if (path/'exit').read_text().strip()!='0' or 'All 1 required tests passed' not in log:
        raise ValueError('Incomplete NeoForge test')
    def entries(key):
        return list(csv.reader(re.findall(r'^M3845-VESSEL-'+key+r' (.+)$',log,re.M)))
    for tag in ['CONFIG','END']:
        if sorted(row[0] for row in entries(tag))!=sorted(CASES):
            raise ValueError(f'Missing or duplicate {tag}')
    seen=set()
    cases={}
    files=[path/'launch.json',path/'console.log',sim]
    rejects=0
    paid=entries('PAID')
    if any(row[0] not in CASES for row in paid):
        raise ValueError('Stray event')
    for name,origin,pos,cap in entries('CONFIG'):
        family=name.split('-')[0]
        weather=path/f'air-{name}.csv'
        if family=='biogas_digester':
            stamps=list(csv.reader(weather.open()))
            if [int(row[0]) for row in stamps]!=list(range(1,20801)):
                raise ValueError('Missing ambient samples')
            files.append(weather)
        actual=[row for row in paid if row[0]==name]
        simout=subprocess.run([sim,'vessels',name,origin,pos,cap,weather],capture_output=True,text=True)
        if simout.returncode:
            raise ValueError(simout.stderr[-1000:])
        predicted=list(csv.reader(StringIO(simout.stdout)))
        projected=list(csv.reader(StringIO(simout.stderr)))
        live=path/f'vessel-{name}.csv'
        export=path/f'predicted-{name}.csv'
        export.write_text(simout.stdout)
        rows=list(csv.reader(live.open()))
        files.extend([live,export])
        verify(name,rows,predicted,actual,projected,int(cap))
        if family not in seen:
            seen.add(family)
            for col in range(len(rows[0])+1):
                index,at=(rows[78],col) if col<len(rows[0]) else (actual[0],1)
                old=index[at]
                index[at]=str(int(old)+1)
                try:
                    verify(name,rows,predicted,actual,projected,int(cap))
                except ValueError:
                    rejects+=1
                else:
                    raise ValueError(f'{name} accepted changed column {col}')
                finally:
                    index[at]=old
        cases[name]=dict(origin=int(origin),controller=int(pos),tank_capacity=int(cap),ticks=len(rows),receipts=actual)
    results=dict(runs=len(cases),ticks=sum(c['ticks'] for c in cases.values()),receipts=len(paid),rejected_mutations=rejects)
    print(results)
    results.update(cases=cases,sha256={f.name:digest(f) for f in files})
    (path/'vessel-comparison.json').write_text(json.dumps(results,indent=2)+'\n')


if __name__=='__main__':
    compare(*map(Path,sys.argv[1:]))
