import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json,sys,re
M={"fd":"FarmersDelight-1.21.1-1.3.4.json","cc":"create-confectionery1.21.1_v1.1.3b.json","cafe":"createcafe-1.4.3.json","g":"garnished-2.1.9.2+1.21.1-neoforged.json"}
def ing(x):
    if isinstance(x,list): return '|'.join(ing(i) for i in x)
    if isinstance(x,dict):
        if 'item' in x:
            it=x['item']
            if isinstance(it,dict): return ing(it)
            return it.split(':')[-1] if not it.startswith('minecraft') else 'mc:'+it.split(':')[1]
        if 'tag' in x: return '#'+x['tag']
        if 'fluid' in x: return 'F:'+x['fluid']+'x'+str(x.get('amount',''))
        if 'fluid_tag' in x: return 'F#'+x['fluid_tag']+'x'+str(x.get('amount',''))
        if 'id' in x: return x['id'].split(':')[-1]+('x'+str(x['count']) if x.get('count',1)!=1 else '')
        if 'type' in x and 'amount' in x: return 'F:'+str(x.get('fluid',x.get('tag','?')))+'x'+str(x['amount'])
        if 'ingredient' in x: return ing(x['ingredient'])
        if 'basePredicate' in x: return ing(x['basePredicate'])
        return json.dumps(x)[:60]
    return str(x)
def summ(rid,r):
    t=r.get('type','').split(':')[-1]
    ins=[]
    if 'key' in r: ins=[f"{k}={ing(v)}" for k,v in r['key'].items()]
    for k in ('ingredients','ingredient','base','addition','template','container'):
        if k in r:
            v=r[k]; ins+= [ing(i) for i in v] if isinstance(v,list) else [ing(v)]
    out=r.get('result') or r.get('results') or r.get('output')
    if isinstance(out,list): o=','.join(ing(i) for i in out)
    else: o=ing(out) if out else ''
    extra=''
    if 'sequence' in r: extra=' seq['+';'.join(s.get('type','').split(':')[-1]+':'+','.join(ing(i) for i in s.get('ingredients',[])) for s in r['sequence'])+']'
    if r.get('heat_requirement') or r.get('heatRequirement'): extra+=' heat='+str(r.get('heat_requirement') or r.get('heatRequirement'))
    if 'tool' in r: extra+=' tool='+ing(r['tool'])
    if 'neoforge:conditions' in r: extra+=' cond'
    return f"{rid} [{t}] {' + '.join(ins)} -> {o}{extra}"
if __name__=='__main__':
    m=sys.argv[1]; pat=re.compile(sys.argv[2]) if len(sys.argv)>2 else None
    d=json.load(open(_IDX + '/'+M[m]))
    for rid,r in sorted(d['recipes'].items()):
        s=summ(rid,r)
        if pat is None or pat.search(s): print(s)
