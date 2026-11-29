import json,sys
d=json.load(open('/home/user/content-index/twilightforest-1.21.1-4.8.3345-universal.json'))
lt=d['loot_tables']
def items(o,acc):
    if isinstance(o,dict):
        if o.get('type') in ('minecraft:item','minecraft:loot_table','minecraft:tag'):
            n=o.get('name') or o.get('value')
            fn=[f.get('function') for f in o.get('functions',[])]
            acc.append((o['type'].split(':')[1],n if isinstance(n,str) else 'inline',o.get('weight',1),','.join(x.split(':')[-1] for x in fn if x)))
        for v in o.values(): items(v,acc)
    elif isinstance(o,list):
        for v in o: items(v,acc)
for k in sorted(lt):
    if k.startswith('twilightforest:blocks/'): continue
    if len(sys.argv)>1 and not any(a in k for a in sys.argv[1:]): continue
    acc=[]; items(lt[k],acc)
    print('##',k)
    print('   '+' | '.join(f"{n.replace('twilightforest:','tf:').replace('minecraft:','mc:')}{'('+t+')' if t!='item' else ''}w{w}{'['+f+']' if f else ''}" for t,n,w,f in acc))
