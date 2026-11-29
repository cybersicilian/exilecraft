exec(open('load.py').read())
import re,sys
def refs(o,acc):
    if isinstance(o,dict):
        for k in ('item','id','tag','fluid'):
            v=o.get(k)
            if isinstance(v,str): acc.add(('#' if k=='tag' else '')+v)
        for v in o.values(): refs(v,acc)
    elif isinstance(o,list):
        for v in o: refs(v,acc)
    return acc
def summ(rid,r):
    res=r.get('results') or ([r['result']] if 'result' in r else [])
    out=sorted(refs(res,set()))
    ins=sorted(refs({k:v for k,v in r.items() if k not in('results','result','type')},set()))
    return f"{rid} [{r.get('type','').split(':')[-1]}{' '+r['heat_requirement'] if 'heat_requirement' in r else ''}] {' '.join(ins)} -> {' '.join(out)}"
