import json,sys
d=json.load(open(sys.argv[1]))
filt=sys.argv[2] if len(sys.argv)>2 else ''
def walk(d):
    yield d
    for s in d.get('jarjar',{}).values(): yield from walk(s)
def ing(x):
    if isinstance(x,list): return '|'.join(ing(y) for y in x)
    if isinstance(x,dict):
        if 'tag' in x: return '#'+x['tag']
        if 'item' in x: return x['item'].split(':',1)[1] if x['item'].startswith(('sophisticated','ae2','megacells','extendedae','storagedrawers','toms')) else x['item']
        if 'ingredient' in x: return ing(x['ingredient'])
        if 'type' in x: return x['type']+'?'
    return str(x)
for dd in walk(d):
  for k,v in sorted(dd.get('recipes',{}).items()):
    if filt not in k: continue
    t=v.get('type','').split(':')[-1]
    ins=[]
    if 'key' in v: ins=[f"{a}={ing(b)}" for a,b in v['key'].items()]; pat='/'.join(v.get('pattern',[]))
    else:
        pat=''
        for f in ('ingredients','ingredient','base','addition','template','input','top','middle','bottom'):
            if f in v: ins.append(f+':'+ing(v[f]))
    r=v.get('result',v.get('output',''))
    if isinstance(r,dict): r=f"{r.get('id',r.get('item',''))}x{r.get('count',1)}"
    c=' COND' if 'neoforge:conditions' in v else ''
    print(k,t,pat,' '.join(ins),'->',r,c)
