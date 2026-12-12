#!/usr/bin/env python3
"""Score every biome on structural, decorative and functional use; see README.md."""
import json,glob,os,re,collections
import sys
d=json.load(open(sys.argv[1] if len(sys.argv)>1 else 'scan.json'))
B,T,S,SS,M=d['B'],d['T'],d['S'],d['SS'],d['M']
ROOT=os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
R=ROOT+'/mods'
# overlay repo biomes for our mods
for p in glob.glob(R+'/*/src/main/resources/data/*/worldgen/biome/*.json'):
    ns=p.split('/data/')[1].split('/')[0]; rid=f"{ns}:{os.path.basename(p)[:-5]}"
    j=json.load(open(p)); feats=[]
    def flat(x):
        if isinstance(x,str): feats.append(x)
        elif isinstance(x,list): [flat(y) for y in x]
    flat(j.get('features',[]))
    mobs=[e.get('type') for v in (j.get('spawners') or {}).values() for e in (v or []) if isinstance(e,dict)]
    ef=j.get('effects',{})
    B[rid]=dict(src='repo',f=feats,m=mobs,p='particle' in ef,a='ambient_sound' in ef,ad='additions_sound' in ef,mu='music' in ef)
for p in glob.glob(R+'/*/src/main/resources/data/*/tags/worldgen/biome/**/*.json',recursive=True):
    ns=p.split('/data/')[1].split('/')[0]; rid=ns+':'+p.split('/tags/worldgen/biome/')[1][:-5]
    vals=[v if isinstance(v,str) else v.get('id') for v in json.load(open(p)).get('values',[])]
    T[rid]=sorted(set(T.get(rid,[])+vals))
def tag(t,seen=None):
    seen=seen or set()
    if t in seen: return set()
    seen.add(t); out=set()
    for v in T.get(t,[]):
        if not v: continue
        if v.startswith('#'): out|=tag(v[1:],seen)
        else: out.add(v)
    return out
def hs(x):
    if x is None: return set()
    if isinstance(x,str): return tag(x[1:]) if x.startswith('#') else {x}
    if isinstance(x,list):
        o=set()
        for y in x: o|=hs(y)
        return o
    if isinstance(x,dict):
        t=x.get('type','')
        if 'not' in t: return set(B)-hs(x.get('value'))
        if 'any' in t or 'or' in t: return hs(x.get('values'))
        if 'and' in t:
            vs=[hs(v) for v in x.get('values',[])]; return set.intersection(*vs) if vs else set()
    return set()
def dim(b):
    ns,n=b.split(':')
    m={'twilightforest':'Twilight Forest','undergarden':'Undergarden','aether':'Aether','deeperdarker':'Otherside','nullscape':'End','incendium':'Nether','rocketnautics':'Moon','the_sift':'The Sift','fossilslegacy':'Prehistoric','alexscaves':'Overworld caves','cyberspace':'Cyberspace','ae2':'Utility','neovitae':'Utility','terrablender':'Utility','blueprint':'Utility','exile_scp':'The Quiet','werewolves':'Utility'}
    if ns in m: return m[ns]
    if ns=='ars_nouveau' and n=='jar': return 'Utility'
    if ns=='minecraft':
        if n in('nether_wastes','soul_sand_valley','crimson_forest','warped_forest','basalt_deltas'): return 'Nether'
        if n in('the_end','end_highlands','end_midlands','small_end_islands','end_barrens'): return 'End'
        if n=='the_void': return 'Utility'
        if n in('lush_caves','dripstone_caves','deep_dark'): return 'Overworld caves'
    if ns=='exile_wilderness' and n in('welkin','sky_isle','bloom_isle','gale_isle','sky_fen'): return 'Welkin'
    if ns=='exile_wilderness' and n=='core': return 'The Core'
    if ns=='exile_wilderness' and n in('brine_caves','foxfire_hollows','guano_caves','rime_caves','selenite_caves'): return 'Overworld caves'
    if ns=='exile_frontier' and n in('glassmelt','long_noon','stillwork','strikefields'): return 'Reaches'
    if ns=='terramity': return 'Overworld caves'
    return 'Overworld'
# structures per biome
placed=set(x for v in SS.values() for x in v if x)
SB=collections.defaultdict(set); width={}
for sid,s in S.items():
    if sid not in placed: continue
    bs=hs(s['b']); width[sid]=len(bs)
    for b in bs: SB[b].add(sid)
# modifiers
MF=collections.defaultdict(set); MS=collections.defaultdict(set); mw={}
for mid,m in M.items():
    t=m['t'] or ''
    if 'remove' in t or 'blacklist' in t or t=='neoforge:none': continue
    bs=hs(m['b']); mw[mid]=len(bs)
    fs=[]; 
    f=m.get('f')
    if isinstance(f,str): fs=[f]
    elif isinstance(f,list): fs=[x for x in f if isinstance(x,str)]
    for b in bs:
        if fs: MF[b].update(fs)
        if m.get('s'): MS[b].update(x for x in m['s'] if x)
PLUMB=re.compile(r'lake|spring|disk_|monster_room|freeze_top|fossil|underwater_magma|blue_ice|void_start|ice_patch|dripstone|sculk|glow_lichen|(^|[_/])(ores?|geode|deposit|vein)($|[_/])|ore_|_ore|cave_vines|seagrass_simple|life_crystal|lunar_crater|fairy|gnome')
ORE=re.compile(r'(^|[_/])(ores?|geode|deposit|vein)($|[_/])|ore_|_ore')
# Unreachable dimensions excluded from the biome audit (#3407): Fossils Legacy is integrated
# strictly as an overworld paleontology/revival chain + Anu's Nether Weighing Hall (docs/plans/fossils-intake.md).
UNREACHABLE_NS = {'fossilslegacy'}
dims=collections.defaultdict(list)
for b in B:
    if b.split(':')[0] in UNREACHABLE_NS: continue
    dims[dim(b)].append(b)
# feature frequency within dimension
rows=[]
for dm,bs in dims.items():
    cnt=collections.Counter(); mcnt=collections.Counter(); scnt=collections.Counter()
    SBD=collections.defaultdict(set)
    for b in bs:
        for s_ in SB[b]: SBD[s_].add(b)
    for b in bs:
        fs=set(x for x in set(B[b]['f'])|MF[b] if ':' in x); cnt.update(fs); mcnt.update(set(B[b]['m'])|MS[b]); scnt.update(SB[b])
    n=len(bs)
    for b in bs:
        fs=set(x for x in set(B[b]['f'])|MF[b] if ':' in x)
        own=lambda c,x: c[x]<=max(2,min(8,0.25*n))
        decor=[f for f in fs if not PLUMB.search(f.split(':')[1])]
        decor_own=[f for f in decor if own(cnt,f)]
        ores=[f for f in fs if ORE.search(f.split(':')[1])]
        ores_own=[f for f in ores if own(cnt,f)]
        mobs=set(B[b]['m'])|MS[b]; mobs_own=[x for x in mobs if own(mcnt,x)]
        st=SB[b]; st_own=[s for s in st if width.get(s,999)<=30 and len(SBD[s])<=max(3,min(12,0.4*n))]
        air=int(B[b]['p'])+int(B[b]['a'] or B[b]['ad'])
        rows.append(dict(b=b,dim=dm,n=n,st=len(st),st_own=sorted(st_own),dec=len(decor),dec_own=sorted(decor_own),air=air,ores=len(ores),ores_own=sorted(ores_own),mobs=len(mobs),mobs_own=sorted(mobs_own)))

for r in rows:
    r['S']=2 if len(r['st_own'])>=3 else 1 if r['st_own'] else 0
    dd=len(r['dec_own'])+r['air']; r['D']=2 if dd>=5 else 1 if dd>=2 else 0
    u=len(r['ores_own'])+len(r['mobs_own']); r['F']=2 if u>=4 else 1 if u>=1 else 0
W={0:'thin',1:'some',2:'strong'}
def short(xs,k=3): return ', '.join(x.split(':')[1].split('/')[-1] for x in xs[:k])+(f' +{len(xs)-k}' if len(xs)>k else '')
order=['Overworld','Overworld caves','Reaches','Welkin','Nether','Undergarden','Twilight Forest','Aether','End','Otherside','The Sift','Moon','The Core','The Quiet','Cyberspace','Utility']
by=collections.defaultdict(list)
for r in rows: by[r['dim']].append(r)
L=['# Every biome in the game, scored','','Generated by `tools/worldgen/biome_content/analyse.py` from a scan of the pack (see its README). Read with docs/biome-audit.md.','','**S** structural (structures of its own), **D** decorative (features of its own plus particles or sound), **F** functional (ores and mobs of its own). 0 thin, 1 some, 2 strong. Sorted weakest first.','']
for dm in order+[x for x in by if x not in order]:
    rs=by.get(dm)
    if not rs: continue
    L+=[f'## {dm} ({len(rs)})','','| Biome | S | D | F | Its own structures | Its own features | Its own ores and mobs |','|---|---|---|---|---|---|---|']
    for r in sorted(rs,key=lambda r:(r['S']+r['D']+r['F'],r['b'])):
        L.append(f"| `{r['b']}` | {r['S']} | {r['D']} | {r['F']} | {short(r['st_own'])} | {short(r['dec_own'])}{' (air)' if r['air'] else ''} | {short(sorted(set(r['ores_own'])|set(r['mobs_own'])))} |")
    L.append('')
open(ROOT+'/docs/biome-audit-all.md','w').write('\n'.join(L))
print(len(rows),'biomes scored')
