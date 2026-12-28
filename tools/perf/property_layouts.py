import sys,json,collections,zipfile,math
from pathlib import Path
root=Path(sys.argv[1])
freq=collections.Counter()
mods=collections.Counter()
seen=set()
def add(name,read):
    if name in seen:return
    seen.add(name)
    try:
        data=json.loads(read())
        keys=data['variants']
        if not 2<=len(keys)<=2048:return
        props={}
        for k in keys:
            d=dict(p.split('=') for p in k.split(','))
            if not props:props={p:set() for p in sorted(d)}
            if d.keys()!=props.keys():return
            for p,v in d.items():props[p].add(v)
        if any(len(s)<2 or len(s)>64 for s in props.values()):return
        if math.prod(map(len,props.values()))!=len(keys):return
        spec=' '.join(k+':'+str(len(v)) for k,v in props.items())
        freq[spec]+=1
        mods[name.split('/')[1]]+=1
    except (KeyError,ValueError,TypeError):return
generated=root/'dynamic-resource-pack-cache/everycomp-dynamic_resources'
for p in (generated/'assets/everycomp/blockstates').rglob('*.json'):
    add(p.relative_to(generated).as_posix(),p.read_bytes)
for path in sorted((root/'mods').glob('*.jar')):
    with zipfile.ZipFile(path) as z:
        for n in z.namelist():
            if n.startswith('assets/') and '/blockstates/' in n and n.endswith('.json'):
                add(n,lambda:z.read(n))
if not freq or not mods['everycomp']:
    raise SystemExit("Populate the Every Compat cache first.")
print('files' ,len(seen),'complete variant grids',sum(freq.values()),'distinct domains',len(freq))
print('mods',mods.most_common(10))
print('layouts',freq.most_common(8))
Path('shapes.tsv').write_text(''.join(str(n)+'\t'+s+'\n' for s,n in freq.most_common()))
