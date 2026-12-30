from paired import *
def keys():
    names=set(INV['burnt-basic']['blocks']) & set(INV['burnt-basic']['items'])
    family={e['id'] for e in load(CORE+'progression/burnt.json')['entries'] if e['change'] not in ('hide','merge','cut')}
    picked={k[6:] for k in names&family}-{'burnt_log','burnt_planks','burnt_grass','burnt_leaves','smoke_detector','recovering_grass'}
    assert {'burnt_door','burnt_slab','burnt_pressure_plate','burnt_wool','burnt_stairs'}<=picked
    return sorted(picked)
def generate():
    s='package trial;\nimport java.util.Set;\nfinal class Timber {\n'
    s+='    static final String[] KEYS={\n        '+',\n        '.join(map(json.dumps,keys()))+'};\n'
    s+='    static final Set<String> WOODS=Set.of("oak","spruce","dark_oak","acacia","cherry","birch","jungle","mangrove","bamboo","bamboo_mosaic");\n}\n'
    (HERE/'native/Timber.java').write_text(s)
def resources(data):
    from assets import visuals
    models={};checks={};tags=collections.defaultdict(list)
    for key in keys():
        full='burnt:'+key
        model='dark_oak_planks'
        for suffix in ['stairs','slab','trapdoor','door','button','pressure_plate','fencegate','fence','ladder','carpet','wall','log','wood']:
            if not key.endswith('_'+suffix):continue
            if suffix in ['stairs','slab','button','pressure_plate']:model='dark_oak_'+suffix
            else:model={'door':'dark_oak_door_bottom_left','trapdoor':'dark_oak_trapdoor_bottom','fencegate':'dark_oak_fence_gate',
                'fence':'dark_oak_fence_post','ladder':'ladder','carpet':'black_carpet','wall':'blackstone_wall_post',
                'log':'stripped_dark_oak_log','wood':'stripped_dark_oak_wood'}[suffix]
            if suffix=='door':checks[full]=[{'condition':'minecraft:block_state_property','block':full,'properties':{'half':'lower'}}]
            if suffix in ('fence','fencegate','wall'):tags['fence_gates' if suffix=='fencegate' else suffix+'s'].append(full)
            break
        if key.startswith('cracked_'):model=key[8:].replace('grey','gray')
        if key in ('burnt_wool','burnt_cobblestone','burnt_bookshelf'):model={'burnt_wool':'black_wool','burnt_cobblestone':'cobblestone','burnt_bookshelf':'bookshelf'}[key]
        models[full]='minecraft:block/'+model
        tags['mineable/pickaxe' if key.startswith('cracked_') else 'mineable/axe'].append(full)
    for k,model in {'burnt_barrel':'barrel','burnt_farmland':'farmland','burnt_farmland_moist':'farmland_moist',
        'burnt_dirt':'coarse_dirt','burnt_path':'dirt_path','burnt_pumpkin':'pumpkin','burnt_carved_pumpkin':'carved_pumpkin',
        'burnt_melon':'melon','burnt_hay':'hay_block','burnt_cactus':'cactus','burnt_jack_o_lantern':'jack_o_lantern',
        'burnt_sail':'black_carpet','burnt_symmetric_sail':'black_carpet','burnt_moss':'moss_block',
        'burnt_campfire':'campfire_off','burnt_crops':'wheat_stage0','burnt_sugar_cane':'sugar_cane',
        'burnt_fern':'fern','burnt_high_grass':'short_grass','burnt_azalea':'azalea','burnt_scaffolding':'scaffolding_stable'}.items():
        assert 'burnt:'+k in models,k
        models['burnt:'+k]='minecraft:block/'+model
    old=json.loads(data['assets/burnt/lang/en_us.json'])
    visuals(data,models,set(models),checks)
    path='assets/burnt/lang/en_us.json'
    data[path]=encode(old|json.loads(data[path])|{'item.burnt.baked_apple':'Baked Apple'})
    data['assets/burnt/models/item/baked_apple.json']=encode({'parent':'minecraft:item/apple'})
    data['assets/burnt/models/item/recovering_grass.json']=encode({'parent':'minecraft:block/coarse_dirt'})
    for key in keys():
        if key.endswith('_slab'):
            dest='data/burnt/loot_table/blocks/'+key+'.json'
            loot=json.loads(data[dest])
            loot['pools'][0]['entries'][0]['functions']=[{'function':'minecraft:set_count','count':2,'conditions':[
                {'condition':'minecraft:block_state_property','block':'burnt:'+key,'properties':{'type':'double'}}]}]
            data[dest]=encode(loot)
    for key in checks:data['assets/burnt/models/item/'+key[6:]+'.json']=encode({'parent':'minecraft:item/dark_oak_door'})
    for tag,values in tags.items():
        path='data/minecraft/tags/block/'+tag+'.json'
        prior=json.loads(data.get(path,b'{"values":[]}'))['values']
        data[path]=encode(dict(values=sorted(set(prior+values))))
    print('PASS',len(models),'additional Burnt building IDs found in block, item and active progression lists')
if __name__=='__main__':generate()
