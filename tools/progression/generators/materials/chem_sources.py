import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import json, glob, os, re, csv, sys
# CONTENT_INDEX: a full content index (tools/progression/index_pack.sh); the repo is the one this file is in
IDX=_IDX; REPO=_REPO; DP=REPO+"/datapacks/exile-progression/data"
recs={}; tags={}
def walk(d):
    recs.update(d.get('recipes',{}))
    for t,v in d.get('tags',{}).items():
        if t.startswith('c:item/'): tags.setdefault('c:'+t[7:],set()).update(x if isinstance(x,str) else x.get('id','') for x in v)
    for s in d.get('jarjar',{}).values(): walk(s)
for f in glob.glob(IDX+'/*.json'):
    try: walk(json.load(open(f)))
    except: pass
for p in glob.glob(DP+'/c/tags/item/**/*.json',recursive=True):
    t='c:'+os.path.relpath(p,DP+'/c/tags/item')[:-5]
    tags.setdefault(t,set()).update(v if isinstance(v,str) else v['id'] for v in json.load(open(p))['values'])
for p in glob.glob(DP+'/*/recipe/**/*.json',recursive=True):
    rel=os.path.relpath(p,DP).split(os.sep); rid=rel[0]+':'+'/'.join(rel[2:])[:-5]
    o=json.load(open(p))
    if any(isinstance(c,dict) and c.get('type')=='neoforge:false' for c in o.get('neoforge:conditions',[])): recs.pop(rid,None)
    else: recs[rid]=o
sys.path.insert(0, os.path.join(REPO, "tools/progression")); import recipe_rules; recipe_rules.load().drop(recs)
def ok(r):
    for c in r.get('neoforge:conditions',[]) or []:
        if isinstance(c,dict) and c.get('type') in ('neoforge:false','neoforge:mod_loaded'): return False
    return True
OUTK=('result','results','output','outputs','salida','salidas','resultado')
made=set(); used=set(); made_tags=set()
for k,r in recs.items():
    if not isinstance(r,dict) or not ok(r): continue
    ins_all=re.findall(r'"(?:id|item|tag)": "([^"]+)"',json.dumps({a:b for a,b in r.items() if a not in OUTK}))
    if k.startswith('chemlib:') and all(x.startswith('chemlib:') or x.startswith('c:') for x in ins_all):
        continue  # ChemLib's own form conversions are circular, not sources
    o=json.dumps({a:b for a,b in r.items() if a in OUTK}); i=json.dumps({a:b for a,b in r.items() if a not in OUTK})
    made|=set(re.findall(r'"(?:id|item)": "([^"]+)"',o)); made_tags.update(re.findall(r'"tag": "([^"]+)"',o)); used|=set(re.findall(r'"(?:id|item)": "([^"]+)"',i))
    used|={'#'+t for t in re.findall(r'"tag": "([^"]+)"',i)}
# Exile Core's workshop recipes (docs/workshops.md; the Chemist's lab, #1120) make and use items too
for p in glob.glob(REPO+'/mods/exile-core/src/main/resources/data/*/exile/workshop_recipes/**/*.json',recursive=True):
    for k,r in json.load(open(p)).items():
        if not isinstance(r,dict) or k.startswith('_'): continue
        for o in [r.get('result',{})]+r.get('byproducts',[]):
            if o.get('item'): made.add(o['item'])
        for g in r.get('ingredients',[]):
            if g.get('item'): used.add(g['item'])
            if g.get('tag'): used.add('#'+g['tag'])
# hidden per ledger (later wins)
sys.path.insert(0,REPO+'/tools/progression'); import build
rows,_=build.read_rows(); idx=build.load_index(IDX); per={}
for r in rows:
    for x in build.expand(r['item'],idx): per[x]=r
def sourced(i):
    if i in made: return True
    for t,m in tags.items():
        if t.count('/')==1 and i in m and (t in made_tags or any(x in made for x in m)): return True
    return False
def usedby(i):
    if i in used: return True
    return any(i in m and '#'+t in used for t,m in tags.items())
out={}
for i in sorted(idx["ids"].get("chemlib", ())):
    out[i]=(sourced(i),usedby(i))
if __name__=='__main__':
    for i,(s,u) in out.items(): print(('S' if s else '-')+('U' if u else '-'), i)
    json.dump({i:list(v) for i,v in out.items()},open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'chem_sources.json'),'w'),indent=0)

def users(i):
    tg=['#'+t for t,m in tags.items() if i in m]
    res=[]
    for k,r in recs.items():
        if not isinstance(r,dict) or not ok(r) or k.startswith('chemlib:'): continue
        s=json.dumps({a:b for a,b in r.items() if a not in OUTK})
        if f'"{i}"' in s or any(f'"tag": "{t[1:]}"' in s for t in tg): res.append(k)
    return res
if len(sys.argv)>1:
    for i in sys.argv[1:]: print(i, users(i)[:6])
