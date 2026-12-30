"""Produce a private, disposable native payload for linkage audit, never a replacement pack."""
from inventory import *
from pathlib import Path
import re,sys,tempfile
from paired import load,CORE,PACK,encode,sha
def retained(name):
    return {e['id'] for e in load(CORE+'progression/'+name+'.json')['entries'] if e['change'] not in ('cut','hide','merge')}
def build(classes):
    data={};blocked={};routes=set()
    parts={s for s in retained('guns') if s.startswith('cgs:')}-{'cgs:guano_block'}
    inactive={'cgs:launcher_hook','cgs:potion_tank','cgs:item_launcher'}
    parts-=inactive
    arts={'cgs:'+k for k in ('launcher','blazegun','gatling','nailgun')}
    ns={s for s in retained('nuclear') if s.startswith('nuclearscience:')}
    assert all('nuclearscience:'+i in ns for i in ('cellheavywater','celldeuterium','iodinetablet','thorianitedust'))
    ids=parts|ns|{'burnt:smoke_detector','burnt:burnt_log','burnt:burnt_planks','burnt:burnt_grass','burnt:burnt_leaves'}
    for s in ('nuclear-science','cgs','burnt-basic'):
        with zipfile.ZipFile(locate(s)) as jar:
            for p in sorted(jar.namelist()):
                if not p.startswith('data/') or not p.endswith('.json'):continue
                if p.startswith('data/c/tags/item/cells/') and Path(p).stem in ['empty','heavywater','deuterium']:
                    data[p]=jar.read(p);continue
                if '/recipe/' not in p:continue
                if s=='nuclear-science' and Path(p).stem not in ('leadlined_glass','leadlined_door','leadlined_trapdoor'):continue
                src=REF/'datapacks/exile-progression'/p
                raw=src.read_bytes() if src.exists() else jar.read(p)
                r=json.loads(raw)
                outputs=r.get('results',[r.get('result',{})])
                targets={o.get('id') for o in outputs if isinstance(o,dict)}&ids
                if not targets or targets&arts:continue
                missing=set(re.findall(r'"((?:ntgl|cgs|burnt|electrodynamics|voltaic|nuclearscience):[a-z0-9_./]+)"',raw.decode()))-ids
                if missing-{'burnt:burnt_logs'}:
                    blocked[p]=sorted(missing);continue
                data[p]=raw
                routes|=targets
    for folder in ('nuclearscience','cgs'):
        for p in (REF/PACK/folder/'recipe').rglob('*.json'):
            data[p.relative_to(REF/'datapacks/exile-progression').as_posix()]=p.read_bytes()
            r=json.loads(p.read_bytes())
            routes.update(o['id'] for o in r.get('results',[r.get('result',{})]) if 'id' in o)
    for f in ('item','block'):
        data[f'data/burnt/tags/{f}/burnt_logs.json']=encode(dict(values=['burnt:burnt_log']))
    for p in REF.glob('mods/**/gun_plans/cgs_*.json'):
        spec=json.loads(p.read_text())
        assert spec['output'] in arts
        for item in spec['fittings']:
            if item.get('item','').startswith('cgs:'):assert item['item'] in routes
    assert {'nuclearscience:radiationshielding'+x for x in ('base','glass','door','trapdoor')}<=routes
    assert {'cgs:steam_engine','cgs:nail_steel','cgs:rocket'}<=routes
    for p in ['workshop_recipes/lab/radiochemistry.json','workshop_recipes/lab/industrial_chemistry.json']:
        values=load(CORE+p)
        if 'industrial' in p:
            assert values['exile_core:lab/thorium_reduction']['ingredients'][0]['item']=='nuclearscience:thorianitedust'
            assert 'nuclearscience:thorianitedust' in [v['item'] for v in values['exile_core:lab/radium_from_tailings']['byproducts']]
        else: assert values['exile_core:lab/iodine_tablet']['result']['item']=='nuclearscience:iodinetablet'
    foam=load(PACK+'exile_core/recipe/radiochemistry/decontamination_foam.json')
    assert foam['results']==[{'id':'nuclearscience:decontaminationfoam','amount':1000}]
    shell=json.loads(data['data/cgs/recipe/sequenced_assembly/gatling_round_blank.json'])
    assert shell['transitional_item']['id']=='cgs:shell_gatling'
    assert shell['results'][0]==dict(id='cgs:round_gatling_blank',count=4)
    routes.add('cgs:shell_gatling')
    assert not parts-arts-routes
    assert all(key[4:] in (HERE/'native/Catalog.java').read_text() for key in parts)
    assert 'cgs:guano' in load(PACK+'exile_core/exile/recipe_rules/ledger_cuts.json')['remove_outputs']
    print('PASS shell transitional item, four blanks, no orphaned active gun parts')
    with zipfile.ZipFile(locate('ntgl')) as z:
        names=('bullet','explosive','fire')
        for kind in names:
            key='data/ntgl/damage_type/'+kind+'.json'
            raw=z.read(key);assert json.loads(raw)['message_id']==kind
            data[key]=raw
        labels={f'death.attack.{k}':f'%1$s was hit by a {k} round from %2$s' for k in names}
        data['assets/ntgl/lang/en_us.json']=encode(labels)
        print('PASS three original weapon damage types, no NTGL provider or classes')
    # Placed layers retain their id. Keep the item cut in the ledger and add no acquisition recipe.
    with zipfile.ZipFile(locate("cgs")) as z:
        layers=json.loads(z.read("assets/cgs/blockstates/guano_block.json"))['variants']
        assert set(layers)=={f'layers={i}' for i in range(1,9)}
    from chemistry import include
    from assets import audit
    include(data,ns,parts,arts)
    from timber import resources
    resources(data)
    import shapes
    shapes.native(data)
    data['assets/cgs/blockstates/guano_block.json']=encode({'variants':{f'layers={i}':
        shapes.part(data,'cgs',f'pile_{i}',[0,0,0],[16,2*i,16],'coarse_dirt') for i in range(1,9)}})
    data['assets/cgs/models/item/guano.json']=encode({'parent':'minecraft:item/brown_dye'})
    from native_overlay import add,materialize
    add(data)
    with tempfile.TemporaryDirectory(dir=classes) as tmp:materialize(Path(tmp)/"native-overlay")
    for p in (classes/'trial').glob('*.class'):
        if not p.stem.endswith('Replay'):data['trial/'+p.name]=p.read_bytes()
    assert all('trial/'+c+'.class' in data for c in ['Char','Arms','Radiochemistry'])
    for k,v in data.items():
        if k.endswith('.class'):
            assert not any(raw in v for raw in [b'com/nukateam/ntgl/',b'Lvoltaic/',b'Lnuclearscience/',b'Lnet/mcreator/burnt/'])
    audit(classes,'native',['burnt','cgs','nuclearscience','electrodynamics'],data,dict(unresolvedRecipes=blocked,
        inactive=sorted(inactive),withoutDirectRecipe=sorted(parts-arts-routes)))
    print('Native fixture',len(data),'entries,',len(routes),'recipe outputs before cuts,',len(blocked),'unresolved recipes')
    print('Check indirect routes',sorted(parts-arts-routes))
    print('PASS Tinkers plans and fittings inputs, shielding, lab, foam and thorium data references')
if __name__=='__main__':build(Path(sys.argv[1]))
