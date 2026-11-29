import json,sys
d=json.load(open(sys.argv[1]))
pref=sys.argv[2]
def ents(o,out):
    if isinstance(o,dict):
        if o.get('type') in ('minecraft:item','item') and 'name' in o: out.append(o['name'].replace('minecraft:','mc:'))
        elif o.get('type') in ('minecraft:loot_table',) : out.append('LT:'+str(o.get('value') or o.get('name')))
        elif o.get('type')=='minecraft:tag': out.append('#'+o['name'])
        for v in o.values(): ents(v,out)
    elif isinstance(o,list):
        for v in o: ents(v,out)
lts=d['loot_tables']
for j in d.get('jarjar',[]) if isinstance(d.get('jarjar'),list) else []:
    lts.update(j.get('loot_tables',{}))
for k,v in sorted(lts.items()):
    if pref in k:
        out=[];ents(v,out)
        print(k,'|',len(v.get('pools',[])),'pools |',' '.join(dict.fromkeys(out)))
