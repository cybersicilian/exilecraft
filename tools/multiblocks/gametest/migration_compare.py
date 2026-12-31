"""Audit an old-pin native save reopened under the new fork against an uninterrupted simulation."""
import json
from pathlib import Path
import re
import sys
from native_compare import check
from restart_compare import digest


def compare(saved, resumed, binary):
    snapshot=json.loads((resumed/'resume.json').read_text())
    if not snapshot.get('world/region/r.0.0.mca') or snapshot!={str(p.relative_to(saved)):digest(p)
            for p in (saved/'world').rglob('*') if p.is_file()}:
        raise ValueError('World snapshot mismatch')
    launches=[json.loads((p/'launch.json').read_text()) for p in [saved,resumed]]
    if launches[0]['harness']!=launches[1]['harness']:
        raise ValueError('Test code changed across migration')
    jars=[x['jars'] for x in launches]
    changes=sorted(k for k in jars[0].keys()|jars[1].keys() if jars[0].get(k)!=jars[1].get(k))
    if len(changes)!=2 or not all(re.match(r'oritech-neoforge-.*\.jar$',k) for k in changes):
        raise ValueError(f'Expected a single Oritech change, found {changes}')
    logs=[]
    for folder, phase, version in [(saved,'save','1.2.14'),(resumed,'resume','1.2.15')]:
        log=(folder/'console.log').read_text(errors='replace')
        expected=[f'M3845-MIGRATION {phase} OK',f'M3845-VERSIONS {phase},{version},',
                  'All 1 required tests passed','All dimensions are saved']
        if phase=='resume':
            expected.append('M3845-PORTS sealed fresh, six wrench detents, stale handles closed')
        if (folder/'exit').read_text().strip()!='0' or not all(token in log for token in expected):
            raise ValueError(f'Unsuccessful {phase} boot')
        logs.append(log)
    links=re.findall(r'^M3845-LINKS [^,]+,(.+)$','\n'.join(logs),re.M)
    if len(links)!=3 or len(set(links))!=1:
        raise ValueError(f'Machine orientation, linked parts or rating changed {links}')
    # The normalized getter needs a resolved RecipeHolder. At initial chunk load
    # check serialized work and recipe identity as well as that transient API state.
    disk=re.findall(r'^M3845-DISK (\w+),([\d.]+),([^,]+),([\d.]+),(true|false)$','\n'.join(logs),re.M)
    if len(disk)!=2 or [r[0] for r in disk]!=['save','resume'] or disk[0][1:3]!=disk[1][1:3] or float(disk[0][1])!=25:
        raise ValueError(f'Pulverizer work or recipe changed {disk}')
    boundary={}
    for kind in ['furnace','pulverizer']:
        original=re.findall('^M3845-NATIVE '+kind+r',25,(.+)$',logs[0],re.M)
        restored=re.findall('^M3845-RESTORED '+kind+r',(.+)$',logs[1],re.M)
        if len(original)!=1 or len(restored)!=1:
            raise ValueError(f'Incomplete transition for {kind}')
        before=original[0].split(',')
        after=restored[0].split(',')
        if kind=='pulverizer':
            if before[3]!=disk[0][3] or after[3]!=disk[1][3] or disk[0][4]!='true' or float(before[3])!=25/400:
                raise ValueError(f'Invalid recipe progress sample {disk}')
            if disk[1][4]=='false' and float(after[3])==0:
                # Only the initial uncached getter may differ. Every live tick, including
                # the very first one after loading, must match the uninterrupted trace.
                del before[3],after[3]
        if before!=after:
            raise ValueError(f'Disk transition changed {kind}: {original} vs {restored}')
        boundary[kind]={'original':original[0],'restored':restored[0]}
    facts=dict(disk=disk,links=links[0],boundary=boundary,changes=changes,world_files=len(snapshot),
               manifests=[digest(f/'launch.json') for f in [saved,resumed]],
               logs=[digest(f/'console.log') for f in [saved,resumed]])
    (resumed/'migration.json').write_text(json.dumps(facts,indent=2)+'\n')
    print(facts)
    if not check(resumed,binary,raw='\n'.join(logs)):
        raise ValueError('Native recipe simulation mismatch')


if __name__=='__main__':
    compare(*[Path(p).resolve() for p in sys.argv[1:]])
