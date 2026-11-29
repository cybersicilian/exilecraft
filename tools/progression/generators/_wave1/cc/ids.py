exec(open('load.py').read())
import re
ids=collections.defaultdict(dict)
for j in JARS:
    d=load(j)
    for p,s in flat(d):
        lang=s.get('lang',{})
        for i in s.get('items',[])+s.get('blocks',[]):
            ns,pth=i.split(':',1)
            ids[ns].setdefault(i,'')
        for k,v in lang.items():
            q=k.split('.')
            if q[0] in('item','block') and len(q)==3:
                i=q[1]+':'+q[2]; ids[q[1]].setdefault(i,''); ids[q[1]][i]=ids[q[1]][i] or v
            if q[0]=='entity' and len(q)==3: ids['@ent'][q[1]+':'+q[2]]=v
for ns in ids:
    with open(f'ids_{ns}.txt','w') as f:
        for i,n in sorted(ids[ns].items()): f.write(f'{i}\t{n}\n')
    print(ns,len(ids[ns]))
