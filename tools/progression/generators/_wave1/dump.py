import json,sys,collections
f=sys.argv[1]; ns=sys.argv[2]
d=json.load(open('/home/user/content-index/'+f))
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
