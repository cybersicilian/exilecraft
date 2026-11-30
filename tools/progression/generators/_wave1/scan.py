import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json,glob,os,re,collections,sys
IDX=_IDX
KINDS=['ingots','nuggets','dusts','plates','gems','storage_blocks','raw_materials','ores','rods','wires','gears','sheets']
res=collections.defaultdict(lambda: collections.defaultdict(set))  # (kind,mat)->ns->ids
def walk(d,jar):
    for t,v in d.get('tags',{}).items():
        m=re.match(r'c:(item|block)/([a-z_]+)/([a-z0-9_/]+)$',t)
        if not m or m.group(2) not in KINDS: continue
        for x in v:
            x=x if isinstance(x,str) else x.get('id','')
            if x.startswith('#') or not x: continue
            res[(m.group(2),m.group(3))][x.split(':')[0]].add(x)
    for s in d.get('jarjar',{}).values(): walk(s,jar)
for f in glob.glob(IDX+'/*.json'):
    try: walk(json.load(open(f)),os.path.basename(f))
    except Exception as e: print('ERR',f,e,file=sys.stderr)
out={f'{k}/{m}':{ns:sorted(v) for ns,v in d.items()} for (k,m),d in sorted(res.items())}
json.dump(out,open('ctags.json','w'),indent=1)
mats=collections.defaultdict(lambda: collections.defaultdict(set))
for (k,m),d in res.items():
    base=m.split('/')[0]
    for ns in d: mats[base][ns].add(k)
for m in sorted(mats):
    nss={ns for ns in mats[m] if ns!='minecraft'}
    print(m, {ns:sorted(v) for ns,v in mats[m].items()})
