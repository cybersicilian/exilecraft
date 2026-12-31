"""Validate the structure samples emitted by the loaded Minecraft game."""
import csv
import json
import re
from pathlib import Path
import subprocess as sp
import sys
from compare import digest as sha


def compare(p, tool, data):
    if not __debug__:
        raise ValueError('Structural comparisons require Python assertions')
    p, tool, data=p.resolve(), tool.resolve(), data.resolve()
    observations=p/'atlas.jsonl'
    log=(p/'console.log').read_text()
    native='M3845-SITES-DESIGNS' in log
    plans=data/('site_frames.json' if native else 'interface_frames.json')
    if (p/'exit').read_text().strip()!='0' or 'All 1 required tests passed' not in log:
        raise ValueError('Incomplete GameTest')
    assert 'M3845-ATLAS-FAIL' not in log and 'M3845-ATLAS-TOTAL' in log
    with (p/'atlas.csv').open('w') as out,(p/'simulation.log').open('w') as err:
        sp.run([tool,'atlas',plans,observations],cwd=p,check=True,stdout=out,stderr=err)
    specs=json.loads(plans.read_bytes())
    if log.count(f'M3845-ATLAS-TOTAL {len(specs)*3} errors=0')!=1 or len(specs)!=(15 if native else 90):
        raise ValueError('Unexpected number of builds')
    expected={(name,v) for name in specs for v in (1,2)}
    measured={}
    pairs=set()
    def layout(fittings):
        return frozenset((tuple(f['offset']),tuple(f['face']),f['role']) for f in fittings)
    rated={'input','output','fluid','drain','receiver','generator'}
    probes={}
    for record in re.findall(r'^M3845-ATLAS-PORTS (.+)$',log,re.M):
        mid,v,refit,count,kept=record.split()
        probe=(mid,int(v),int(refit))
        assert probe not in probes and 0<=int(kept)<=int(count)
        probes[probe]=(int(count),int(kept))
    changes=re.findall(r'^M3845-PALETTE (\S+) (\S) (\S+) (\S+)$',log,re.M)
    totals={}
    if not native:
        assert len(probes)==len(expected)*2 and changes
        assert all(a in specs and b!=c for a,_,b,c in changes)
        totals=dict(rated_endpoints=sum(x[0]for x in probes.values()),
                    retained=sum(x[1]for x in probes.values()), changed_material_groups=len(changes),
                    alternative_palettes=len({x[0]for x in changes}))
    mounted=0
    checks=[]
    for line in observations.read_text().splitlines():
        r=json.loads(line)
        machine,v=r['id'],r['variant']
        canonical=(machine,v)
        assert canonical in expected and canonical not in measured,canonical
        measured[canonical]=list(map(str,[r['rotation'],len(r['cells']),len(r['before']),len(r['after'])]))
        assert len(set(tuple(c[:3])for c in r['cells']))==len(r['cells'])
        left,right=[layout(r[what])for what in ('before','after')]
        assert left!=right and len(left)==len(r['before']) and len(right)==len(r['after'])
        assert left and right
        assert all(0<=cell[3]<len(r['palette'])for cell in r['cells'])
        def actual(fitting):
            x,y,z=fitting['offset']
            a,b=fitting['face']
            for _ in range(r['rotation']):
                x,z,a,b=-z,x,-b,a
            return ((x,y,z),(a,b),fitting['role'])
        allowed={frozenset(actual(f) for f in faces) for faces in specs[machine]['arrangements']}
        assert left in allowed and right in allowed,machine
        if not native:
            for refit,layout_faces in enumerate((left,right)):
                count,_=probes.pop((machine,v,refit))
                assert count==sum(role in rated for _,_,role in layout_faces),(machine,v,refit,count)
        mounted+=len(left)+len(right)
        pairs.add(machine)
        checks.append(dict(id=machine,layout=v,rotation=r['rotation'],blocks=len(r['cells']),fittings=len(left),refitted=len(right)))
    assert not probes
    assert expected==set(measured) and pairs==set(specs)
    for id,variant,*rest in csv.reader((p/'atlas.csv').open()):
        assert measured.pop((id,int(variant)))==rest
    assert not measured
    doc=dict(**totals,designs=len(pairs),observations=len(checks),mounts=mounted,placed_then_remounted=2*len(checks),
        trial_cells=sum(t['blocks']for t in checks),
        negative_attempts_live=3*len(checks),negative_cases_sim=6*len(checks),
        sha256={f.name:sha(f)for f in (plans,tool,observations,p/'atlas.csv',p/'console.log')})
    print(json.dumps({k:v for k,v in doc.items() if k!='sha256'}))
    (p/'comparison.json').write_text(json.dumps({**doc,'results':checks},indent=2)+'\n')


if __name__=='__main__':
    compare(*map(Path,sys.argv[1:]))
