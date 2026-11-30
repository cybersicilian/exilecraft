"""Decor blocks that survive the dedup: OUT_DIR/blocks.json minus the decor ledger's hide and cut rows.
Looks behind Chipped (#615) count as kept. Usage: python3 -I tools/decor/kept_decor.py REPO OUT_DIR (#602)."""
import json,csv,fnmatch,sys,glob,collections
W=sys.argv[1]; S=sys.argv[2]
blocks=json.load(open(S+'/blocks.json'))
hidden=set(); globs=[]
for f in []:
    if '/build/' in f: continue
    for v in json.load(open(f)).get('values',[]):
        v=v['id'] if isinstance(v,dict) else v
        (globs if '*' in v else hidden).add(v) if not isinstance(globs,list) else (globs.append(v) if '*' in v else hidden.add(v))
for r in csv.DictReader(open(W+'/docs/progression/ledger/decor.csv')):
    if r['change'] in ('hide','cut'):
        for it in r['item'].split(';'):
            it=it.strip()
            (globs.append(it) if '*' in it else hidden.add(it))
NS='mcwfurnitures mcwroofs mcwwindows mcwdoors mcwfences mcwtrpdoors mcwlights mcwpaths mcwstairs mcwbridges mcwholidays handcrafted supplementaries furniture hearth_and_timber lilis_pottery candlelight createdeco dndecor interiors framedblocks stoneworks bits_n_bobs farmersdelight quark amendments'.split()
kept={}
gone=collections.Counter()
for b,p in blocks.items():
    ns=b.split(':')[0]
    if ns not in NS: continue
    if b in hidden or any(fnmatch.fnmatch(b,g) for g in globs): gone[ns]+=1; continue
    kept[b]=p
json.dump(kept,open(S+'/kept.json','w'),indent=0)
c=collections.Counter(k.split(':')[0] for k in kept)
print(len(hidden),'ids',len(globs),'globs hidden')
for ns in NS: print(f'{ns:18} kept {c[ns]:4} hidden {gone[ns]}')
