import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json,sys,re
f=sys.argv[1]; skip=set(sys.argv[2].split(',')) if len(sys.argv)>2 else set()
d=json.load(open(_IDX + '/'+f))
def short(o):
    s=json.dumps(o)
    s=re.sub(r'"(item|tag|id|fluid)": ','',s)
    return s
for k,r in sorted(d['recipes'].items()):
    if not isinstance(r,dict): print(k,"| NONE"); continue
    t=r.get('type','?')
    if t in skip: continue
    ins=r.get('ingredients') or r.get('ingredient') or r.get('key') or r.get('input') or {k2:v for k2,v in r.items() if k2 not in('type','results','result','output')}
    outs=r.get('results') or r.get('result') or r.get('output') or r.get('outputs')
    extra={k2:r[k2] for k2 in ('heat_requirement','heatRequirement') if k2 in r}
    print(k,'|',t,'|',short(ins)[:260],'=>',short(outs)[:200],extra or '')
