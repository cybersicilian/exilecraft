"""Check construction, charged inputs, storage, payments and state at each game tick."""
from collections import defaultdict
import csv
import json
from pathlib import Path
import re
import subprocess
import sys
from compare import digest

COLUMNS = 'id,tick,received_items,received_mb,received_fe,bed,tank,charge,table,delivered,batches,state,next'.split(',')
SPEC = {'gas_wash_plant': (335,1,250,2000,3), 'dissolving_plant': (335,1,250,4000,1),
        'sintering_furnace': (1235,2,100,48000,2)}


def check(rows, expected, commits, predicted):
    if set(rows)!=set(expected) or set(commits)!=set(expected) or set(predicted)!=set(expected):
        raise ValueError('Missing or extra wet line')
    results = {}
    for label in sorted(expected):
        duration,cost,mb,fe,product = SPEC[label.rsplit('_',1)[0]]
        if len(rows[label])!=duration or len(expected[label])!=duration:
            raise ValueError(f'Incomplete {label} {len(rows[label])} / {len(expected[label])}')
        if commits[label]!=predicted[label] or len(commits[label])!=2:
            raise ValueError(f'Wrong charged work at {label}, {commits[label]} / {predicted[label]}')
        changes = []
        for tick,(seen, target) in enumerate(zip(rows[label],expected[label]),1):
            if len(seen)!=len(COLUMNS) or seen[:2]!=[label,str(tick)]:
                raise ValueError(f'Bad clock or row in {label} at tick {tick}')
            if seen!=target:
                diff = {k:(a,b) for k,a,b in zip(COLUMNS,seen,target,strict=True) if a!=b}
                raise ValueError(f'{label} at {tick}, game / simulation {diff}')
            totals = tuple(map(int,seen[2:11]))
            items,liquid,power,bed,tank,charge,made,sent,paid = totals
            if (min(totals)<0 or items!=bed+paid*cost or liquid!=tank+paid*mb
                    or power!=charge+paid*fe or made+sent!=paid*product):
                raise ValueError(f'{label} out of balance at {tick}')
            if not changes or seen[11]!=changes[-1][1]:
                changes.append((tick,seen[11]))
        if not {'IDLE','STARVED','WORKING'} <= {state for _,state in changes} or any([bed,tank,charge,made]):
            raise ValueError(f'Unexercised interruption or unspent goods on {label}')
        results[label] = dict(ticks=duration,states=changes,paid=paid,delivered=sent,
                              commits=commits[label],fe=power,mb=liquid,input=items)
    return results


def compare(folder,sim):
    source = folder/'console.log'
    log=source.read_text(errors='replace')
    if (folder/'exit').read_text().strip()!='0' or 'All 1 required tests passed' not in log:
        raise ValueError('Complete the wet GameTest')
    rows,commits = defaultdict(list),defaultdict(list)
    expected,predicted = {},{}
    for line in re.findall(r'^M3845-WET-CONFIG (.+)$',log,re.M):
        name,first,pos=line.split(',')
        if name in expected:
            raise ValueError('Duplicate configuration')
        output=subprocess.run([sim,'wet',name,first,pos],check=True,text=True,capture_output=True)
        expected[name]=list(csv.reader(output.stdout.splitlines()))
        predicted[name]=list(csv.reader(output.stderr.splitlines()))
    if set(expected)!={f'{name}_{grade}' for name in SPEC for grade in [1,2]}:
        raise ValueError('Missing commissioning evidence')
    for tag,collection in [('TICK',rows),('COMMIT',commits)]:
        for record in csv.reader(re.findall(r'^M3845-WET-'+tag+r' (.+)$',log,re.M)):
            collection[record[0]].append(record)
    if sorted(re.findall(r'^M3845-WET-END (.+)$',log,re.M))!=sorted(expected):
        raise ValueError('Incomplete dismantling')
    files = [source,sim,folder/'launch.json']
    for kind,values in [('server',rows),('simulation',expected),('predicted-jobs',predicted),('jobs',commits)]:
        csv_file=folder/f'wet-{kind}.csv'
        files.append(csv_file)
        with csv_file.open('w')as out:
            writer=csv.writer(out,lineterminator='\n')
            writer.writerow(COLUMNS if 'jobs' not in kind else ['id','tick','input','mb','output'])
            for k in sorted(values):
                writer.writerows(values[k])
    result=check(rows,expected,commits,predicted)
    key=sorted(rows)[0]
    negative=0
    for i in range(1,len(COLUMNS)):
        saved=rows[key][10][i]
        rows[key][10][i]='CORRUPTED'
        try:
            check(rows,expected,commits,predicted)
        except ValueError:
            negative+=1
        finally:
            rows[key][10][i]=saved
    if negative!=len(COLUMNS)-1:
        raise ValueError('Missed a corrupted column')
    info=dict(ticks=sum(r['ticks'] for r in result.values()),lines=len(rows),receipts=sum(map(len,commits.values())),
              rejected_mutations=negative)
    print(info)
    info.update(cases=result,sha256={p.name:digest(p)for p in files})
    (folder/'wet-comparison.json').write_text(json.dumps(info,indent=2)+'\n')


if __name__=='__main__':
    compare(*map(Path,sys.argv[1:]))
