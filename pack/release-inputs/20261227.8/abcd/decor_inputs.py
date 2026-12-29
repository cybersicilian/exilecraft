from bridge import *
from assets import visuals,audit
def build(folder):
    groupset=groups()
    keep=retained()
    parcels=groupset['PARCELS']
    data={};routes=set()
    tags={'create:packages','create:auto_clutches','create:configurable_gearboxes'}
    for slug in B[:3]:
        with zipfile.ZipFile(locate(slug)) as z:
            for path in z.namelist():
                if not path.endswith('.json') or '/tags/item/' not in path:continue
                key=path[5:-5].replace('/tags/item/',':')
                if key not in tags and not (('container' in key or 'large_fans' in key) and key.startswith('dndecor:')):continue
                v=json.loads(z.read(path))
                entries=[i for i in v['values'] if (i if isinstance(i,str) else i['id']) in keep]
                if entries:
                    tags.add(key);data[path]=encode(dict(replace=False,values=entries))
            for path in z.namelist():
                if not path.endswith('.json') or '/recipe/' not in path:continue
                raw=z.read(path);r=json.loads(raw)
                outputs={i.get('id') for i in r.get('results',[r.get('result',{})]) if isinstance(i,dict)}
                if not outputs&keep:continue
                deps=set(re.findall(r'"((?:dndecor|createframed|createcasing):[a-z0-9_./]+)"',raw.decode()))
                if deps-(keep|tags) or b'dye_depot:' in raw:continue
                data[path]=raw;routes.update(outputs&keep)
    ingredients={'plates/andesite_alloy':'createdeco:andesite_sheet','plates/industrial_iron':'tfmg:cast_iron_sheet',
                 'plates/zinc':'chemlib:zinc_plate','ingots/andesite_alloy':'create:andesite_alloy',
                 'ingots/shadow_steel':'create:shadow_steel','ingots/refined_radiance':'create:refined_radiance'}
    for k in MATERIALS:
        if k.endswith('_sheet'):ingredients['plates/'+k.split(':')[1][:-6]]=k
    for k,v in ingredients.items():data['data/c/tags/item/'+k+'.json']=encode({'values':[v]})
    for slug,id in [('create-deco','andesite_alloy'),('chemlib','zinc'),('tfmg-community-edition','industrial_iron')]:
        ns,name=ingredients['plates/'+id].split(':')
        with zipfile.ZipFile(locate(slug)) as z:assert f'assets/{ns}/models/item/{name}.json' in z.namelist()
    print('PASS recaser sheet inputs and existing merged material sources')
    assert MATERIALS<=routes
    assert set(json.loads(data['data/create/tags/item/packages.json'])['values'])==parcels
    assert {'dndecor:container','dndecor:stepped_lever','createcasing:andesite_configurable_gearbox',
            'createcasing:andesite_automatic_clutch'}<=routes
    models={}
    for k in keep:
        if k in parcels:dst='create:item/cardboard_package_'+('12x12' if 'karpboard' in k else '10x8')
        elif k in MATERIALS:dst='minecraft:item/iron_ingot' if k.endswith('_sheet') else 'minecraft:block/iron_block'
        elif k=='createcasing:recaser':dst='minecraft:item/brush'
        elif k=='dndecor:boiler_structure':continue
        elif k=='dndecor:text_plate':dst='minecraft:block/air'
        elif k.endswith('_boiler'):dst='minecraft:block/copper_block'
        elif k.endswith('container'):dst='minecraft:block/barrel'
        elif k.endswith('clutch'):dst='minecraft:block/observer'
        elif k.endswith('gearbox'):dst='minecraft:block/piston'
        elif k.endswith('large_fan'):dst='minecraft:block/chiseled_copper'
        elif k.endswith(('lever','switch')):dst='minecraft:block/lever'
        else:dst='minecraft:block/redstone_lamp'
        models[k]=dst
    visuals(data,models,keep-parcels-{'createcasing:recaser'}-{k for k in MATERIALS if k.endswith('_sheet')})
    data['assets/dndecor/models/item/text_plate.json']=encode({'parent':'minecraft:item/iron_ingot'})
    data['assets/dndecor/blockstates/boiler_structure.json']=encode({'variants':{'':{'model':'minecraft:block/air'}}})
    for k in groupset['FURNITURE']:
        if not k.endswith('container'):
            data['assets/dndecor/blockstates/'+k.partition(':')[2]+'.json']=encode({'variants':{
                'lit=false':{'model':'minecraft:block/redstone_lamp'},'lit=true':{'model':'minecraft:block/redstone_lamp_on'}}})
    import shapes
    shapes.decor(data)
    for p in (folder/'decor').glob('*.class'):data['decor/'+p.name]=p.read_bytes()
    assert keep-parcels-routes=={'dndecor:boiler_structure'},keep-parcels-routes
    assert all('decor/'+i+'.class' in data for i in ['Bridge','Drive','Parcels'])
    audit(folder,'decor',NS[:3],data,dict(held=sorted(keep),recipes=sorted(routes),unrouted=sorted(keep-parcels-routes),
          scores=load(CORE+'furniture/dndecor.json'),styles={k:[12,12,23] if 'karpboard' in k else [10,8,18] for k in sorted(parcels)}))
    print('PASS bridge',len(keep),'IDs,',len(parcels),'packages,',len(routes),'recipe outputs, unrouted',sorted(keep-parcels-routes))
if __name__=='__main__':build(Path(sys.argv[1]))
