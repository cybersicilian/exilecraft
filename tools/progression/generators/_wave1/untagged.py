import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json,glob,os,re,collections
IDX=_IDX
ct=json.load(open('ctags.json'))
tagged=set()
for k,d in ct.items():
    for ns,v in d.items(): tagged|=set(v)
pat={'ingots':r'_ingot$','nuggets':r'_nugget$','dusts':r'_dust$','plates':r'_(plate|sheet)$','storage_blocks':r'_block$','raw_materials':r'^raw_','ores':r'_ore$','rods':r'_rod$','wires':r'_wire$','gears':r'_gear$'}
skip={'chemlib'}
out=collections.defaultdict(list)
def walk(d):
    for i in d.get('items',[]):
        ns,p=i.split(':')
        for k,r in pat.items():
            if re.search(r,p) and i not in tagged:
                out[ns].append(i)
    for s in d.get('jarjar',{}).values(): walk(s)
for f in glob.glob(IDX+'/*.json'):
    walk(json.load(open(f)))
mine={'tfmg','createmetallurgy','alloyed','create_mechanical_extruder','create_diamond_factory','createbb','createmadlab','createchromaticreturn','better_material','createoreexcavation','chemlib'}
for ns in sorted(out):
    v=sorted(set(out[ns]))
    if ns in mine or ns in('create','oritech','tconstruct','createaddition','celestech','creatingspace','createbigcannons','ae2','minecraft'):
        print(ns,len(v),' '.join(x.split(':')[1] for x in v)[:1500])
