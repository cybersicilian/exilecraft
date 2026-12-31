"""Match one real PEM electrolyzer against an independent factory and reservoir model."""
import argparse, csv, json, re, subprocess
from pathlib import Path
from compare import digest

HEADER = 'tick,accepted_FE,accepted_water,gas_out,accepted_gas,charge,water,hydrogen,oxygen,progress,state,pause,running,formed'.split(',')
GASES = ['chemlib:hydrogen_fluid', 'chemlib:oxygen_fluid']
WATER = Path('data/celestech/recipe/electrolizador/agua.json')

def verify(actual, predicted):
    if len(actual)!=2100 or len(predicted)!=2100:
        raise ValueError('incomplete run')
    read=[0,0,0,0]
    stops=set()
    states=[]
    prior=None
    lost=0
    progress=0
    for tick,(row,expected) in enumerate(zip(actual,predicted),1):
        if row!=expected or len(row)!=len(HEADER) or row[0]!=str(tick):
            raise ValueError(f'PEM observation {tick} differs\n  got {row}\n  sim {expected}')
        power,fill,moved,charge,water,h,o=(int(row[i]) for i in (1,2,4,5,6,7,8))
        gas=row[3]
        if (gas not in GASES and gas!='') or bool(gas)!=bool(moved):
            raise ValueError('unknown gas balance')
        read[0]+=power
        read[1]+=fill
        if gas: read[2+GASES.index(gas)]+=moved
        if row[11]=='2':
            lost+=min(10,progress)
        cycles,part=divmod(read[0]-charge-lost,400)
        progress=part
        if not (0<=moved<=750 and 0<=fill<=750 and 0<=power<=4000
                and min(h,o,water,charge)>=0 and max(h,o,water)<=8000
                and read[1]-water==h+read[2]==2*(o+read[3])==cycles*100
                and abs(float(row[9])-part/400)<1e-6 and row[-1]=='true'):
            raise ValueError(f'PEM reaction violated conservation at {tick}')
        if row[11]=='2' and part and charge<20:
            stops.add('low_charge')
        if row[11]=='3' and h==8000 and water>=100:
            stops.add('full')
        if row[11]=='1' and water==0 and read[1]==9000:
            stops.add('exhausted')
        state=tuple(row[10:13])
        if prior!=state:
            states.append((tick,*state))
            prior=state
    if read!=[38000,9000,9000,4500] or h+o+water!=0 or charge!=1800 or lost!=200 or len(stops)!=3:
        raise ValueError(f'Balance or holds missing {read} {stops}')
    return {'ticks':len(actual),'different':0,'spent':read[0]-charge,'lost_to_cooling':lost,'supplied':read[1],'discharged':dict(zip(GASES,read[2:])),
            'holds':sorted(stops),'transitions':states}

def controls(rows,expected):
    changed=0
    for index,column,value in [(10,5,'1234'),(11,9,'0.0'),(41,12,'false'),(60,8,'0'),
                               (1698,11,'0'),(1699,3,GASES[1]),(1700,4,'751'),(2099,13,'false')]:
        edited=rows.copy()
        edited[index]=edited[index].copy()
        if edited[index][column]==value: raise ValueError('ineffective mutation')
        edited[index][column]=value
        try: verify(edited,expected)
        except ValueError: changed+=1
        else: raise ValueError('accepted an altered sample')
    return changed

def compare(d, sim):
    log=d/'console.log'
    raw=log.read_text(errors='replace')
    if not re.search(r'All \d+ required tests passed',raw) or (d/'exit').read_text().strip()!='0':
        raise ValueError('Missing successful test exit')
    recipe=d/'stock/testpacks/progression'/WATER
    data=json.loads(recipe.read_text())
    if (data['energia']!=20 or data['ticks']!=20 or data['fluidos_entrada']!=[{'amount':100,'fluid':'minecraft:water'}]
        or data['fluidos_salida']!=[{'amount':n,'id':gas} for n,gas in zip([100,50],GASES)]):
        raise ValueError('recipe changed')
    if len(re.findall(r'^M3845-GASES ',raw,re.M))!=1:
        raise ValueError('gas check missing')
    actual=[row.split(',') for row in re.findall(r'^M3845-PEM ([^\r\n]+)',raw,re.M)]
    expected=list(csv.reader(subprocess.check_output([sim,'pem'],text=True).splitlines()))
    files=[log,sim,recipe,d/'launch.json']
    for name,rows in [('server',actual),('simulation',expected)]:
        p=d/f'pem-{name}.csv'
        with p.open('w',newline='') as f:
            w=csv.writer(f,lineterminator='\n')
            w.writerow(HEADER)
            w.writerows(rows)
        files.append(p)
    result=verify(actual,expected)
    mutations=controls(actual,expected)
    proof=dict(cases={'pem':result},mutations=mutations,errors=[],sha256={f.name:digest(f) for f in files})
    (d/'pem-comparison.json').write_text(json.dumps(proof,indent=2)+'\n')
    print('PEM', result['ticks'],'ticks',result['holds'],result['discharged'],mutations,'mutations rejected')

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory',type=Path)
    parser.add_argument('simulation',type=Path)
    args=parser.parse_args()
    compare(args.directory,args.simulation.resolve())
