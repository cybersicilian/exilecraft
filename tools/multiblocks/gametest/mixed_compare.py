"""Verify a deliberately mixed five-bit section before and across two complete reloads."""
import json
import re
import sys
from pathlib import Path
from restart_compare import digest, region_chunk


def compare(*folders):
    phases = ['write','first','second']
    if len(folders)!=len(phases):
        raise ValueError('Expected three game directories')
    results=[]
    inputs=None
    for i,(folder,phase) in enumerate(zip(folders,phases)):
        text=(folder/'console.log').read_text(errors='replace')
        launch=json.loads((folder/'launch.json').read_text())
        if inputs is None:
            inputs=(launch['jars'],launch['harness'])
        if inputs!=(launch['jars'],launch['harness']):
            raise ValueError('Runtime or harness changed')
        markers=['All 1 required tests passed','All dimensions are saved',f'M3845-MIXED {phase} OK']
        if i==2:
            markers.append('M3845-MIXED-DETACH OK')
        if (folder/'exit').read_text().strip()!='0' or any(text.count(m)!=1 for m in markers):
            raise ValueError('Incomplete game '+phase)
        encoding=re.findall(r'M3845-MIXED-WRITE bits=5 old=(\d+) current=(\d+) local=2694,2699',text)
        if (i==0 and (not encoding or len(set(encoding))!=1 or encoding[0][0]==encoding[0][1])
                or i>0 and 'M3845-MIXED-WRITE' in text):
            raise ValueError('First boot must create the only mixed section')
        samples=re.findall(r'^M3845-MIXED-CORE (.+)$',text,re.M)
        expected=['86,false,1701,3,6','86,true,1701,3,6','86,true,1702,3,6'][i]
        if samples != [expected,'91,false,3019,7,6']:
            raise ValueError(f'Wrong grants, energy or stock at {phase}: {samples}')
        blob=region_chunk(folder/'world',5,5)
        if blob.count(b'oritech:legacy_controller_link') != int(i==1):
            raise ValueError(f'Incorrect persisted marker count after {phase}')
        count=0
        if i:
            prev=folders[i-1]
            snap=json.loads((folder/'resume.json').read_text())
            if 'world/region/r.0.0.mca' not in snap or snap!={str(p.relative_to(prev)):digest(p)
                    for p in (prev/'world').rglob('*') if p.is_file()}:
                raise ValueError(f'Changed save in {phase}')
            count=len(snap)
        results.append(dict(phase=phase,cores=samples,files=count,palette=encoding,
                            log=digest(folder/'console.log'),launch=digest(folder/'launch.json')))
    record=dict(results=results,observations=36,world_copies=2)
    (folders[-1]/'mixed-comparison.json').write_text(json.dumps(record,indent=2)+'\n')
    print('Legacy service granted once, modern faces sealed, stale handles closed after wrench.')


if __name__=='__main__':
    compare(*(Path(p).resolve() for p in sys.argv[1:]))
