"""Check acquisition from the frozen ore datapack and the retained Oritech, lab and Core inputs."""
from paired import *
from snapshot import git,BASE
from assets import visuals
def include(data,ns,parts,arts):
    orekeys={'electrodynamics:'+k for k in ['orethorium','deepslateorethorium','raworethorium','raworeblockthorium']}
    path='datapacks/exile-ores/data/exile_ores/worldgen/configured_feature/monazite.json'
    feature=json.loads(git('show',BASE+':'+path))
    assert feature['neoforge:conditions']==[{'type':'neoforge:mod_loaded','modid':'electrodynamics'}]
    ores={t['state']['Name'] for t in feature['config']['targets']}
    assert len(ores)==2 and ores<=orekeys
    with zipfile.ZipFile(locate('electrodynamics')) as z:
        for p in z.namelist():
            if p.endswith('thorium.json') and ('/tags/' in p or '/loot_table/blocks/' in p or '/recipe/raw_' in p):
                value=z.read(p)
                assert set(re.findall(r'"(electrodynamics:[\w_]+)"',value.decode()))<=orekeys,p
                data[p]=value
    for ore in ores:assert b'electrodynamics:raworethorium' in data['data/electrodynamics/loot_table/blocks/'+ore.split(':')[1]+'.json']
    assert json.loads(data['data/c/tags/item/raw_materials/thorium.json'])['values']==['electrodynamics:raworethorium']
    with zipfile.ZipFile(locate('oritech')) as z:
        assert 'oritech:still_sulfuric_acid' in json.loads(z.read('data/c/tags/fluid/sulfuric_acid.json'))['values']
    with zipfile.ZipFile(locate('nuclear-science')) as z:
        name='data/c/tags/fluid/decontamination_foam.json';data[name]=z.read(name)
        assert 'nuclearscience:decontaminationfoam' in json.loads(data[name])['values']
    for tag,items in [('block/contamination/washers',['falloutscrubber']),('item/iodine_tablets',['iodinetablet']),
                      ('block/radiation_shielding',['radiationshielding'+s for s in ('base','glass','door','trapdoor')])]:
        values=load(CORE[:-6]+'tags/'+tag+'.json')['values']
        assert all('nuclearscience:'+k in [i if isinstance(i,str) else i['id'] for i in values] for k in items)
    for cell,key in [('empty','cellempty'),('heavywater','cellheavywater'),('deuterium','celldeuterium')]:
        assert 'nuclearscience:'+key in json.loads(data['data/c/tags/item/cells/'+cell+'.json'])['values']
    colors={'chemicalextractor':'blast_furnace','radioactiveprocessor':'furnace','falloutscrubber':'smoker',
        'radiationshieldingbase':'iron_block','radiationshieldingglass':'glass','radiationshieldingdoor':'iron_door_bottom_left',
        'radiationshieldingtrapdoor':'iron_trapdoor_bottom','irradiatedblockgrass':'podzol','irradiatedblocksoil':'coarse_dirt',
        'irradiatedblockpetrifiedwood':'basalt','orethorium':'iron_ore','deepslateorethorium':'deepslate_iron_ore',
        'raworeblockthorium':'raw_iron_block','smoke_detector':'observer','burnt_log':'stripped_dark_oak_log',
        'burnt_planks':'dark_oak_planks','burnt_leaves':'oak_leaves','burnt_grass':'coarse_dirt'}
    models={}
    burn={'burnt:'+k for k in ('smoke_detector','burnt_log','burnt_planks','burnt_leaves','burnt_grass')}
    for key in ns|orekeys|burn|parts:
        k=key.split(':')[1]
        if k=='decontaminationfoam':continue
        if k in colors:models[key]='minecraft:block/'+colors[k]
        else:
            item={'iodinetablet':'sugar','cellempty':'bucket','cellheavywater':'water_bucket','celldeuterium':'powder_snow_bucket',
                  'raworethorium':'raw_iron','thorianitedust':'glowstone_dust','nailgun':'crossbow','blazegun':'blaze_rod',
                  'launcher':'firework_rocket','gatling':'bow','spear':'arrow','rocket':'firework_rocket','rocket_small':'firework_star',
                  'scope':'spyglass','nail_steel':'iron_nugget','nail':'flint','big_bayonet':'iron_sword'}.get(k,'copper_ingot')
            models[key]='minecraft:item/'+item
    blocks={k for k in models if k.split(':')[1] in colors}
    door='nuclearscience:radiationshieldingdoor'
    visuals(data,models,blocks,{door:[{'condition':'minecraft:block_state_property','block':door,'properties':{'half':'lower'}}]})
    data['assets/nuclearscience/models/item/radiationshieldingdoor.json']=encode({'parent':'minecraft:item/iron_door'})
    for k,material in [('pickaxe',blocks-burn),('axe',{'burnt:burnt_log','burnt:burnt_planks'})]:
        data[f'data/minecraft/tags/block/mineable/{k}.json']=encode(dict(values=sorted(material)))
    data['data/minecraft/tags/block/needs_iron_tool.json']=encode(dict(values=sorted(ores)))
    for kind in ['leaves','grass','branch','planks','log']:
        for prefix in ['smoldering_','burnt_','recovering_']:
            if prefix=='recovering_' and kind!='grass':continue
            path='assets/burnt/blockstates/'+prefix+kind+'.json'
            parent=colors.get('burnt_'+kind,'stripped_dark_oak_log')
            data.setdefault(path,encode(dict(variants={'':{'model':'minecraft:block/'+parent}})))
    print('PASS monazite feature and drops, raw thorium, Oritech acid, three cell tags, foam, iodine, washer and shields')
