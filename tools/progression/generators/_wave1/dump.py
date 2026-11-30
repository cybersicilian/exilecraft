import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json,sys,collections
f=sys.argv[1]; ns=sys.argv[2]
d=json.load(open(_IDX + '/'+f))
def allsub(d):
    yield d
    for s in d.get('jarjar',{}).values(): yield from allsub(s)
lang={}
for s in allsub(d): lang.update(s.get('lang',{}))
items=sorted(set(i for s in allsub(d) for i in s.get('items',[])+s.get('blocks',[]) if i.startswith(ns+':')))
print('ITEMS',len(items))
for i in items:
    p=i.split(':')[1]
    n=lang.get('item.%s.%s'%(ns,p)) or lang.get('block.%s.%s'%(ns,p)) or ''
    print(' ',p,'|',n)
rt=collections.Counter()
for s in allsub(d):
    for rid,r in s.get('recipes',{}).items():
        rt[(r.get('type') if isinstance(r,dict) else '?')]+=1
print('RECIPE TYPES',dict(rt))
print('LOOT',[k for s in allsub(d) for k in s.get('loot_tables',{}) if 'blocks/' not in k])
print('WORLDGEN',[k for s in allsub(d) for k in s.get('worldgen',{})])
ents=[k for k in lang if k.startswith('entity.'+ns+'.')]
print('ENTITIES',ents)
