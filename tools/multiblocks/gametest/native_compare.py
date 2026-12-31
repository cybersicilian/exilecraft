"""Read two mod controllers' traces and independently predict them with exile-sim."""
from pathlib import Path
import argparse, csv, json, re, subprocess
from compare import digest

FIELDS = 'case,tick,charge,inputs,outputs,progress,state,pause,formed'.split(',')
CASES = {'furnace': (400,10000,58,67), 'pulverizer': (750,40000,30,400)}

def check(directory, sim):
    raw=(directory/'console.log').read_text(errors='replace')
    problems=[]
    setups={}
    states={}
    for name, details in re.findall(r'^M3845-NATIVE-CONFIG (\w+),([^\r\n]+)',raw,re.M):
        if name not in CASES or name in setups:
            problems.append(f'unexpected or repeated configuration for {name}')
        setups[name]=details
    if set(setups)!=set(CASES):
        problems.append('Missing machine setup')
    seen={name:[] for name in CASES}
    for row in re.findall(r'^M3845-NATIVE ([^\r\n]+)',raw,re.M):
        obs=row.split(',')
        name=obs[0]
        if name=='furnace' and len(obs)==6:
            # This version emits no state string, pause or formed flag for the furnace.
            obs+=['','','']
        if name not in seen or len(obs)!=len(FIELDS):
            problems.append(f'unexpected observation {row}')
            continue
        seen[name].append(obs)
    predicted={}
    for name, (end,energy,cost,duration) in CASES.items():
        predicted[name]=list(csv.reader(subprocess.check_output([sim,name],text=True).splitlines()))
        if len(seen[name])!=end or len(predicted[name])!=end:
            problems.append(f'{name} trace incomplete')
        if int(setups.get(name,'0').split(',')[0])!=energy:
            problems.append(f'{name} initial charge mismatch')
        previous=energy
        changes=[]
        divergence=[]
        complete=None
        for tick,(record,target) in enumerate(zip(seen[name],predicted[name]),1):
            for row in (record,target):
                if len(row)!=len(FIELDS) or row[:2]!=[name,str(tick)]:
                    problems.append(f'bad {name} tick {tick}')
                    continue
            if record!=target:
                divergence.append(dict(tick=tick,game=record,simulation=target))
            charge,inputs,outputs=map(int,record[2:5])
            if (inputs+outputs!=1 or min(charge,inputs,outputs)<0 or previous-charge not in (0,cost) or
                (energy-charge)!=cost*min(tick,duration)):
                problems.append(f'{name} material or energy discrepancy at tick {tick}')
            previous=charge
            if outputs and complete is None:
                complete=tick
            state=record[6:] if name=='pulverizer' else ['produced' if outputs else 'processing']
            if not changes or state!=changes[-1][1]:
                changes.append([tick,state])
        if divergence:problems.append(f'{name} diverged on {len(divergence)} ticks')
        if complete!=duration or previous!=energy-cost*duration:
            problems.append(f'{name} wrong end state')
        states[name]=dict(ticks=len(seen[name]),different=len(divergence),first=divergence[:1],completed=complete,
                          spent=energy-previous,states=changes)
    files=[]
    for label,cases in [('server',seen),('simulation',predicted)]:
        f=directory/f'native-{label}.csv'
        with f.open('w',newline='') as out:
            w=csv.writer(out,lineterminator='\n')
            w.writerow(FIELDS)
            for k in sorted(cases):w.writerows(cases[k])
        files.append(f)
    if not re.search(r'All \d+ required tests passed',raw) or (directory/'exit').read_text().strip()!='0':
        problems.append('GameTest success missing')
    result=dict(cases=states,config=setups,errors=problems,
                sha256={f.name:digest(f) for f in files+[sim,directory/'launch.json',directory/'console.log']})
    (directory/'native-comparison.json').write_text(json.dumps(result,indent=2)+'\n')
    print(json.dumps(states),problems[:5])
    return not problems

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('directory',type=Path)
    p.add_argument('sim',type=Path)
    args=p.parse_args()
    raise SystemExit(int(not check(args.directory,args.sim.resolve())))
