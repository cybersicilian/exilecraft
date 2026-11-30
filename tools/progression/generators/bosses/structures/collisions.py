import os
HERE = os.path.dirname(os.path.abspath(__file__))                       # working files (nbt.json, inventory.json, rows.csv)
REPO = os.path.abspath(os.path.join(HERE, "../../../../.."))
JAR_DIR = os.environ.get("PACK_JARS", os.path.join(REPO, "pack-run/client/mods"))   # the installed pack's jars
IDXD = os.environ.get("PACK_INDEX", os.path.join(REPO, "pack-run/content-index"))  # tools/progression/index_pack.sh output
import json,glob,os,zipfile,collections,sys
JARS = {"nova_structures": "dungeons-and-taverns-v4.4.4.jar", "trek": "trek-B0.6.2.jar", "explorify": "Explorify v1.6.6.mod.jar","mvs": "MoogsVoyagerStructures-universal-1.21-5.1.3.jar"}
def mcfiles(z):
    out=set()
    for n in z.namelist():
        if n.endswith('.json') and (n.startswith('data/minecraft/') or n.startswith('f15/data/minecraft/') or n.startswith('f41/data/minecraft/')): out.add(n.split('data/',1)[1])
    return out
mine={ns:mcfiles(zipfile.ZipFile(f'{JAR_DIR}/'+j)) for ns,j in JARS.items()}
others=collections.defaultdict(set)
for j in glob.glob(f'{JAR_DIR}/*.jar'):
    b=os.path.basename(j)
    if b in JARS.values(): continue
    try: z=zipfile.ZipFile(j)
    except Exception: continue
    for n in z.namelist():
        if n.startswith('data/minecraft/') and n.endswith('.json'): others[n[5:]].add(b[:34])
van=json.load(open(f'{IDXD}/server-1.21.1-extra.json'))
vset=set()
for k in van['loot_tables']: vset.add('minecraft/loot_table/'+k.split(':')[1]+'.json')
for k in van['worldgen']:
    ns,p=k.split('worldgen/')[1].split(':',1); vset.add('minecraft/worldgen/'+p+'.json')
for k in van['tags']:
    vset.add('minecraft/tags/'+k.split(':',1)[1]+'.json')
packd=collections.defaultdict(set)
for root in ['datapacks/exile-progression/data','datapacks/exile-world/data','datapacks/exile-ores/data']+[g[len(REPO)+1:] for g in glob.glob(REPO+'/mods/*/src/main/resources/data')]:
    for f in glob.glob(os.path.join(REPO,root,'minecraft','**','*.json'),recursive=True):
        packd['minecraft/'+f.split('/data/minecraft/')[1]].add(root.split('/src')[0])
res={}
for ns,fs in mine.items():
    print('=====',ns,len(fs))
    for f in sorted(fs):
        v='VANILLA' if f in vset else 'new'
        o=sorted(others.get(f,())); p=sorted(packd.get(f,())); sib=[n for n,g in mine.items() if n!=ns and f in g]
        res.setdefault(ns,[]).append((f,v,p,o,sib))
        if v=='VANILLA' or o or p or sib or 'tags/' in f: print(' ',f, v, 'PACK:',p, 'JARS:',o[:4], 'SIB:',sib)
json.dump(res,open(f'{HERE}/collisions.json','w'),indent=0)
