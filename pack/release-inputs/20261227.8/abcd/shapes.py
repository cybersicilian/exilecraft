"""Generate private functional visual cues using the installed block texture names only."""
from paired import encode
DIRECTIONS='down up north south west east'.split()
def part(data,ns,name,lo,hi,surface):
    texture='minecraft:block/'+surface
    key=ns+':block/'+name
    data['assets/'+ns+'/models/block/'+name+'.json']=encode({
        'parent':'minecraft:block/block','textures':{'particle':texture,'material':texture},
        'elements':[{'from':lo,'to':hi,'faces':{f:{'texture':'#material'} for f in DIRECTIONS}}]})
    return {'model':key}
def slab(data,ns,name,face,depth,surface):
    i=DIRECTIONS.index(face)
    lo,hi=[0]*3,[16]*3
    axis=(1,2,0)[i//2]
    if i%2:lo[axis]=16-depth
    else:hi[axis]=depth
    return part(data,ns,name,lo,hi,surface)
def decor(data):
    labels={};sides={}
    for i,face in enumerate(DIRECTIONS):
        for size,depth in [('normal',8),('medium',12),('large',16)]:
            sides['facing='+face+',size='+size]=slab(data,'dndecor','jacket_'+face+'_'+size,face,depth,'cut_copper')
        sides['facing='+face+',size=small']={'model':'minecraft:block/air'}
        key=('face=ceiling' if i==0 else 'face=floor' if i==1 else 'face=wall,facing='+face)
        labels[key]=slab(data,'dndecor','label_'+face,DIRECTIONS[i^1],2,'smooth_stone')
    data['assets/dndecor/blockstates/text_plate.json']=encode({'variants':labels})
    data['assets/dndecor/blockstates/boiler_structure.json']=encode({'variants':sides})
    # One variant per face mask makes paid shafts visible even with static fallback rendering.
    for stem in ('stepped_lever','breaker_switch'):
        variants={}
        for face,x in [('floor',0),('wall',90),('ceiling',180)]:
            for i,d in enumerate(('north','east','south','west')):
                for n in range(16):
                    variants[f'face={face},facing={d},power={n}']={'model':'minecraft:block/lever'+('_on' if n else ''),'x':x,'y':90*i}
        data['assets/dndecor/blockstates/'+stem+'.json']=encode({'variants':variants})
    from bridge import groups
    parts=[{'apply':part(data,'createcasing','gear_case',[2,2,2],[14,14,14],'iron_block')}]
    for i,d in enumerate(DIRECTIONS):
        lo=[6]*3;hi=[10]*3;a=(1,2,0)[i//2]
        lo[a],hi[a]=(14,16) if i%2 else (0,2)
        parts.append({'when':{d:'true'},'apply':part(data,'createcasing','stub_'+d,lo,hi,'polished_andesite')})
    for key in groups()['MACHINES']:
        name=key.split(':')[1]
        if name.endswith('gearbox'):spec={'multipart':parts}
        else:
            spec={'variants':{f'axis={axis},active={active}':{'model':'minecraft:block/observer'+('_on' if active=='true' else ''),'x':x,'y':y}
                for axis,x,y in [('x',0,90),('y',90,0),('z',0,0)] for active in ('true','false')}}
        data['assets/createcasing/blockstates/'+name+'.json']=encode(spec)
def native(data):
    for key,parent in [('chemicalextractor','blast_furnace'),('radioactiveprocessor','furnace'),('falloutscrubber','smoker')]:
        data['assets/nuclearscience/blockstates/'+key+'.json']=encode({'variants':{
            'facing='+d+',lit='+lit:{'model':'minecraft:block/'+parent+('_on' if lit=='true' else ''),'y':i*90}
            for i,d in enumerate(('north','east','south','west')) for lit in ('false','true')}})
    vertical={'type=double':{'model':'minecraft:block/dark_oak_planks'}}
    for d in DIRECTIONS[2:]:vertical['type='+d]=slab(data,'burnt','slab_'+d,d,8,'dark_oak_planks')
    data['assets/burnt/blockstates/burnt_vertical_slab.json']=encode({'variants':vertical})
    for phase in ['burnt','smoldering']:
        branches={}
        for i in range(1,9):
            branches['radius='+str(i)]=part(data,'burnt',phase+'_branch_'+str(i),[8-i,0,8-i],[8+i,16,8+i],
                'stripped_dark_oak_log' if phase=='burnt' else 'magma')
        data['assets/burnt/blockstates/'+phase+'_branch.json']=encode({'variants':branches})
