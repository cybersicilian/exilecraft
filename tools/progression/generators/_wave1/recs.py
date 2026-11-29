import json,sys
sys.path.insert(0,'/tmp/claude-0/-home-user/8e631c1a-66c1-558e-bfdc-5ddcc23f8b21/scratchpad')
from ci import *
def ingr(o):
    out=[]
    def rec(x):
        if isinstance(x,dict):
            if 'tag' in x and isinstance(x['tag'],str): out.append('#'+x['tag']); return
            if 'item' in x and isinstance(x['item'],str): out.append(x['item']); return
            if 'fluid' in x and isinstance(x['fluid'],str): out.append('~'+x['fluid']); return
            for k,v in x.items():
                if k in ('result','results','output','neoforge:conditions','conditions'): continue
                rec(v)
        elif isinstance(x,list):
            for v in x: rec(v)
        elif isinstance(x,str) and ':' in x: out.append(x)
    rec(o)
    from collections import Counter
    c=Counter(out); return ' '.join(f"{k}x{v}" if v>1 else k for k,v in c.items())
def res(o):
    r=o.get('result') or o.get('results') or o.get('output')
    if isinstance(r,list): return ','.join((x.get('id') or x.get('item') or str(x)) if isinstance(x,dict) else str(x) for x in r)
    if isinstance(r,dict): return (r.get('id') or r.get('item') or str(r))+(f" x{r.get('count')}" if r.get('count',1)!=1 else '')
    return str(r)
if __name__=="__main__":
    d=load(sys.argv[1]); flt=sys.argv[2] if len(sys.argv)>2 else ''
    for s in flat(d):
        for rid,r in sorted(s.get('recipes',{}).items()):
            if flt and flt not in rid: continue
            t=r.get('type','?').replace('minecraft:','')
            p=r.get('pattern')
            print(f"{rid} [{t}] -> {res(r)} :: {ingr({k:v for k,v in r.items() if k not in ('type',)})}" + (f" pat={p}" if p else ''))
