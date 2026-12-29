"""Reversible dry runs only. Never substitute for a save migration or a recipe/loot check."""
from bridge import *
from compat import packed,unpack,nbt
from templates_trial import replacements
DEFAULTS=replacements()
VANILLA=ROOT/'mods/exile-core/build/moddev/artifacts/neoforge-21.1.267-client-extra-aka-minecraft-resources.jar'
SHAPES={
    'stairs':dict(facing='north south east west',half='top bottom',shape='straight inner_left inner_right outer_left outer_right',waterlogged='false true'),
    'slab':dict(type='top bottom double',waterlogged='false true'),
    'wall':dict(**{side:'none low tall' for side in ['east','west','north','south']},up='true false',waterlogged='false true'),
    'pillar':dict(axis='x y z'),'solid':{}}
def kind(k):
    return next((x for x in SHAPES if k.endswith('_'+x)),'solid')
def target(key,existing):
    if key in RESTORE:return RESTORE[key]
    if key in DEFAULTS:return DEFAULTS[key]
    name=key.split(':')[1]
    suffix=kind(key)
    mats=['dark_prismarine','red_sandstone','end_stone','deepslate','blackstone','prismarine','netherrack','sandstone',
          'purpur','andesite','granite','diorite','basalt','calcite','quartz','tuff','stone']
    material=next((m for m in mats if m in name),'stone')
    base={'netherrack':'nether_brick','basalt':'polished_blackstone','calcite':'diorite','end_stone':'end_stone_brick',
        'stone':'stone_brick'}.get(material,material)
    if suffix=='pillar':options=[material+'_pillar','quartz_pillar']
    elif suffix=='solid':
        options=[name,base+'_bricks',base+'s',base,base+'_block',material,material+'_block','stone_bricks']
    else:
        options=[m+'_'+suffix for m in [base,material,'polished_'+base,'stone_brick']]
    return next('minecraft:'+v for v in options if v in existing)
def swap(raw,mapping):
    entry=unpack(raw)
    if len(entry)>2 or any(k not in [b'Name',b'Properties'] for k,t in entry):raise ValueError('not a bare palette entry')
    name=nbt.text(entry.get('Name').value)
    shape=kind(name)
    if name not in mapping:raise ValueError('unreviewed')
    props=entry.get('Properties')
    fields={} if not props else {nbt.text(k):nbt.text(v.value) for k,v in props.value if v.type==nbt.STRING}
    if (props and len(fields)!=len(props.value)) or fields.keys()!=SHAPES[shape].keys():raise ValueError('unknown state')
    if any(v not in SHAPES[shape][k].split() for k,v in fields.items()):raise ValueError('unknown value')
    entry.put('Name',nbt.string(mapping[name]))
    return packed(entry)
def run():
    from itertools import product
    with zipfile.ZipFile(VANILLA) as jar:
        names={Path(n).stem for n in jar.namelist() if n.startswith('assets/minecraft/blockstates/') and n.endswith('.json')}
    rows=load(CORE+'progression/decor.json')['entries']
    ids={e['id'] for e in rows if e['id'].startswith('stoneworks:') and e['change'] not in ('hide','merge','cut')}
    mapping={id:target(id,names) for id in sorted(ids)}
    assert len(ids)==498 and ids<=set(INV['stoneworks']['blocks'])
    assert all(k[10:] in names or k in INV['goety']['blocks'] for k in mapping.values())
    count=Counter()
    for id,dst in mapping.items():
        shape=kind(id);props=SHAPES[shape]
        assert shape==kind(dst),(id,dst)
        for row in product(*(v.split() for v in props.values())):
            fields=dict(zip(props,row))
            if fields.get('type')=='double' and fields['waterlogged']=='true':continue
            raw=packed(nbt.state_tag(id,fields or None).value)
            alt=swap(raw,mapping)
            assert swap(alt,{dst:id})==raw
            count[shape]+=1
        try:swap(packed(nbt.state_tag(id,{'unsafe':'x'}).value),mapping)
        except ValueError:pass
        else:raise AssertionError('unexpected state')
    print('PASS',len(ids),'stone keys,',sum(count.values()),'synthetic typed shape round trips',dict(count))
    (HERE/'evidence/masonry.json').write_bytes(encode(dict(reviewOnly=True,counts=count,targets=mapping)))
if __name__=='__main__':run()
