"""Press physical socket faces with the existing mill palette. Run with --check for drift."""
from panel_recipes import PANELS, module_recipe
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / 'mods/exile-core/src/main/resources'
ASSETS = ROOT / 'assets/exile_core'
DATA = ROOT / 'data/exile_core'
PALETTE = dict(iron='g_414651', black='d_232634', plate='p_8d9ba2', brass='t_ebaf56',
               bronze='j_af6134', cobalt='a_8ec7d8', red='r_ae3f30', ivory='c_e6dec6')
FACES = ['east', 'west', 'up', 'down', 'north', 'south']
MARKS = {
    'frame': ['  #  ', ' ### ', '## ##', ' ### ', '  #  '],
    'input': ['  #  ', '  #  ', '# # #', ' ### ', '  #  '],
    'output': ['  #  ', ' ### ', '# # #', '  #  ', '  #  '],
    'receiver': ['   # ', '  #  ', '#####', '  #  ', ' #   '],
    'generator': ['  #  ', '# # #', ' ### ', '# # #', '  #  '],
    'fluid': ['  #  ', '  #  ', ' # # ', '#   #', ' ### '],
    'drain': ['  #  ', ' # # ', '#   #', ' ### ', '  #  '],
    'signal': [' #  #', ' #  #', '## ##', '  #  ', '  #  '],
    'shaft': [' ### ', '# # #', '#####', '# # #', ' ### '],
    'dynamo': ['  #  ', ' #   ', '#####', '   # ', '  #  '],
    'crank': ['  ## ', ' #  #', ' #   ', '  #  ', '  #  '],
    'panel': ['#####', '#   #', '#####', '     ', '# # #'],
    'meter': ['  #  ', '# # #', '# # #', '# # #', '#####'],
    'relay': ['##   ', ' #  #', ' # # ', ' ##  ', ' #   '],
}


def block(x, y, z, w, h, d, metal):
    return {'from': [x, y, z], 'to': [x+w, y+h, z+d],
            'faces': {face: {'texture': '#' + metal} for face in FACES}}


def model(role, trim):
    parts = [block(0, 0, 1, 16, 16, 15, 'iron'), block(1, 1, .8, 14, 14, .2, 'black')]
    for s in (0, 14):
        parts += [block(s, 0, 0, 2, 16, 1, trim), block(2, s, 0, 12, 2, 1, trim)]
        for t in (0, 14):
            parts.append(block(s+.5, t+.5, -.1, 1, 1, .1, 'plate'))
    if role in ('input', 'output', 'fluid', 'drain'):
        for y in (3, 11):
            parts.append(block(3, y, .2, 10, 2, .6, 'plate'))
        parts.append(block(4, 5, .3, 8, 6, .5, 'iron'))
    elif role in ('generator', 'receiver'):
        for x in (3, 11):
            parts += [block(x, 4, .25, 2, 8, .55, 'plate'), block(x, 6, -.35, 2, 4, .6, 'bronze')]
    for row, line in enumerate(MARKS[role]):
        for col, ch in enumerate(line):
            if ch == '#':
                parts.append(block(5.5+col, 9.5-row, 0, 1, 1, .3, 'cobalt' if role in ('fluid', 'drain') else 'ivory'))
    tex = {name: 'exile_core:formed/mill/stock_'+code for name, code in PALETTE.items()}
    tex['particle'] = tex[trim]
    return {'textures': tex, 'elements': parts}


TIERS = {
    'primitive': (0, 2, ['WSW', 'LFL']),
    'brass': (1, 4, ['RPR', 'SFS', 'RPR']),
    'bronze': (3, 4, ['SRRS', 'PF P', 'SRRS']),
    'steel': (4, 6, ['SRRS', 'RPFR', 'R PR', 'SRRS']),
    'cobalt': (5, 8, ['SRPRS', 'RR RR', 'P F P', 'RR RR', 'SRPRS']),
    'duratium': (8, 12, ['SRPPRS', 'RSRRSR', 'PRF RP', 'PR  RP', 'RSRRSR', 'SRPPRS']),
}
WOOD = {'wooden_input_hatch':('input',['P P','RLR',' P ']),
        'wooden_output_hatch':('output',[' P ','RLR','P P']),
        'wooden_operator_panel':('panel',['PPP','RCR','PLP'])}


def wooden_recipe(name, pattern):
    materials = {'P':'minecraft:planks','R':'exile_core:wooden_peg','C':'exile_tinkers:cordage','L':'c:leathers'}
    return {'type':'exile_core:shaped', 'category':'misc', 'pattern':pattern,
            'key':{k:{'item' if k in ('C','R') else 'tag':t} for k,t in materials.items() if k in ''.join(pattern)},
            'result':{'id':'exile_core:'+name,'count':1}}


PALETTE.update(primitive='h_65432f', steel='f_758698', duratium='a_80beba')


def frame_recipe(grade):
    _, count, pattern = TIERS[grade]
    if grade == 'primitive':
        key = {'W': {'tag': 'minecraft:planks'}, 'S': {'tag': 'minecraft:stone_crafting_materials'},
               'L': {'tag': 'c:leathers'}}
    else:
        key = {k: {'tag': 'c:'+form+'/'+grade} for k, form in
               [('R', 'rods'), ('P', 'plates'), ('S', 'screws')]}
    grades = tuple(TIERS)
    prior = 'wooden_frame' if grade == 'primitive' else grades[grades.index(grade) - 1] + '_machine_frame'
    key['F'] = {'item': 'exile_core:' + prior}
    return {'type': 'exile_core:shaped', 'category': 'misc', 'pattern': pattern,
            'key': key, 'result': {'id': 'exile_core:'+grade+'_machine_frame', 'count': count}}


def textures(trim):
    tex = {name: 'exile_core:formed/mill/stock_'+code for name, code in PALETTE.items()}
    tex['particle'] = tex[trim]
    return tex


def frame_model(grade, assembled=False):
    # JoinedFrames trims the outer four texels of any face against the same material.
    # Keep end caps, bolt heads and longitudinal rail ends in this band.
    # Open struts at the corners, inset webs, bolted cover plates on all six sides.
    parts = [block(1, 1, 1, 14, 14, 14, 'iron' if grade!='primitive' else 'primitive')]
    for a in (0, 14):
        for b in (0, 14):
            parts.extend([block(a,b,0,2,2,16,grade),block(a,2,b,2,12,2,grade),block(2,a,b,12,2,2,grade)])
    for s in (.45,15.15):
        for a in (2.5,12.5):
            for b in (2.5,12.5):
                metal = 'black' if grade=='primitive' else 'plate'
                parts.extend([block(a,b,s,1,1,.4,metal),block(a,s,b,1,.4,1,metal),block(s,a,b,.4,1,1,metal)])
        parts.extend([block(4,4,s,8,8,.4,grade),block(4,s,4,8,.4,8,grade),block(s,4,4,.4,8,8,grade)])
    if assembled:
        # Slim uprights and rails on constructed supports. The adapted body
        # occupies the middle, so keep a clear view through the truss.
        parts = parts[1:13]
        band = 'primitive' if grade == 'primitive' else 'plate'
        for x in (0, 13.75):
            for z in (0, 13.75):
                for y in (1.8, 13.4):
                    parts.append(block(x,y,z,2.25,.8,2.25,band))
        # End plates are local to exposed sides. JoinedFrames omits their
        # geometry at a connection, leaving the longitudinal rails unbroken.
        for q in (.45,14.95):
            parts.extend([block(1.5,.35,q,13,1.25,.6,band), block(q,.35,1.5,.6,1.25,13,band)])
    return {'textures': textures(grade), 'elements': parts}


def facade(role, trim):
    # Plate depth is under two pixels. The rear surface sits on the structural frame.
    base = model(role,trim)
    base['elements'][0] = block(0,0,1,16,16,.65,'iron')
    for e in base['elements']:
        e['from'][2] += 6
        e['to'][2] += 6
    for i in range(tuple(TIERS).index(trim)+1):
        base['elements'].append(block(3+i*1.75,13,5.85,1,.6,.4,'ivory'))
    base['display'] = {'gui': {'rotation': [20, 155, 0], 'scale': [.88,.88,.88]},
                       'fixed': {'rotation': [0,180,0], 'translation': [0,0,0], 'scale':[1,1,1]}}
    return base


def surface_layers(role, trim):
    base = facade(role,trim)
    if role == 'panel':
        # A fitted cabinet has one continuous mounting rail. The paid tile remains
        # visible beyond instrument detail range, on a loose frame, and with F1.
        for suffix, parts in {
            '_base': [block(0,0,-.38,16,16,1.38,'black' if trim!='primitive' else 'iron')],
            '_rim': [block(15,0,-.92,1,16,.54,trim),block(14.75,1,-.64,.25,14,.26,'plate')],
            '_bolt': [block(15.16,15.16,-1.1,.68,.68,.18,'plate')],
            '_bridge': [block(15.46,2.5,-.47,.54,11,.09,'iron')],
        }.items():
            yield suffix, {'textures': base['textures'], 'elements': parts}
    # Separate sliding gates and contact shoes from the fixed trim. Local north is the working side.
    parts = base['elements']
    moving = []
    if role in ('input','output','fluid','drain'):
        moving.append(block(4.25,5,5.72,7.5,.75,.25,trim))
        moving.append(block(4.25,5.75,5.80,7.5,.25,.20,'black'))
    if role in ('generator','receiver'):
        for x in (3.25,11.25):
            moving.append(block(x,7,5.25,1.5,2,.40,'ivory'))
    if role in ('shaft','dynamo'):
        parts += [block(4,4,5.75,8,8,1,'iron'),block(5,5,5.3,6,6,1,'black')]
        moving += [block(6,6,3.85,4,4,2,trim),block(7,7,3.75,2,2,.20,'plate'),block(7.5,9,3.6,1,2,.25,'ivory')]
    if role=='crank':
        parts += [block(6,6,5.8,4,4,1,'black'),block(7,7,5.1,2,2,1.3,trim)]
        moving += [block(7,7,4.4,2,6,1,trim),block(7,11,2.2,2,2,2.2,'plate')]
    if role in ('meter','relay','signal'):
        # Vertical track at the left of the stamped symbol. A distinct lower notch means no reading.
        parts += [block(2.5,3,6.15,2,10,.45,'iron'), block(2.5,2.4,6.02,2,.40,.55,'red')]
        for y in (3.5,7.5,11.5):
            parts.append(block(2.5,y,5.95,1,.25,.25,'plate'))
        moving += [block(2.25,3.3,5.65,2.5,.65,.30,'ivory'),block(4.75,3.45,5.70,.4,.35,.25,trim)]
    for e in parts+moving:
        for key in ('from','to'):
            e[key][2] = round(e[key][2]-7.65,3)
    yield '', {'textures': base['textures'], 'elements': parts}
    if moving:
        yield '_moving', {'textures': base['textures'], 'elements': moving}


def stock_model(metal, form):
    if form=='screw':
        parts=[block(6,1,6,4,11,4,metal),block(3,12,3,10,3,10,metal),block(7,15,3,2,.15,10,'black')]
        for y in (2,4,6,8,10):
            parts.append(block(5.6,y,5.6,4.8,.7,4.8,'plate'))
    elif form=='rod':
        parts=[block(6,0,6,4,16,4,metal),block(6,0,5.9,.75,16,.1,'ivory')]
    else:
        parts=[block(1,1,7,14,14,2,metal),block(1,14,6.9,14,1,.1,'plate')]
    return {'textures':textures(metal),'elements':parts,
            'display':{'gui':{'rotation':[25,32,30], 'scale':[.92,.92,.92]}}}


def resources():
    for metal in TIERS:
        name = metal + '_machine_frame'
        full = 'exile_core:' + name
        yield ASSETS / f'models/block/{name}.json', frame_model(metal)
        yield ASSETS / f'models/item/{name}.json', {'parent': 'exile_core:block/'+name}
        yield ASSETS / f'models/block/{name}_joined.json', frame_model(metal, assembled=True)
        yield ASSETS / f'blockstates/{name}.json', {'variants': {
            'bound=false': {'model':'exile_core:block/'+name},
            'bound=true': {'model':'exile_core:block/'+name+'_joined'}}}
        yield DATA / f'loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{
            'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': full}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}]}
        yield DATA / f'recipe/{name}.json', frame_recipe(metal)
    for role, panel in PANELS.items():
        for metal in TIERS:
            name = panel.name(metal)
            yield ASSETS / f'models/item/{name}.json', facade(role,metal)
            for suffix, layer in surface_layers(role,metal):
                yield ASSETS / f'models/formed/facades/{name}{suffix}.json', layer
            yield DATA / f'recipe/{name}.json', module_recipe(panel,metal,TIERS)
    for role in ('meter','relay'):
        for metal in TIERS:
            name = ('' if metal=='brass' else metal+'_')+'charge_'+role
            yield ASSETS / f'models/item/{name}.json', facade(role,metal)
            for suffix, layer in surface_layers(role,metal):
                yield ASSETS / f'models/formed/facades/{name}{suffix}.json',layer
    for name,(role,pattern) in WOOD.items():
        yield ASSETS / f'models/item/{name}.json', facade(role,'primitive')
        for suffix,layer in surface_layers(role,'primitive'):
            yield ASSETS / f'models/formed/facades/{name}{suffix}.json',layer
        yield DATA / f'recipe/{name}.json',wooden_recipe(name,pattern)
    # One half of a double strap between adjacent fitted housings.
    yield ASSETS / 'models/formed/facades/clasp.json', {'textures': textures('iron'), 'elements': [
        part for y in (3,11.5) for part in (block(14.28,y,-1.84,1.72,1.5,.19,'iron'),
                                            block(14.58,y+.38,-1.99,.68,.74,.15,'plate'))]}
    yield from stock_resources()
    # Legacy states are retained. The actual fitted item is rendered once, by the master.
    yield ASSETS / 'blockstates/fitted_machine_frame.json', {
        'variants': {'': {'model':'exile_core:block/frame_frame'}}}


def stock_resources():
    for metal in list(TIERS)[1:]:
        for form in (['screw'] + (['rod'] if metal in ('cobalt','duratium') else [])
                     + (['plate'] if metal=='duratium' else [])):
            name=metal+'_'+form
            output='exile_core:'+name
            yield ASSETS / f'models/item/{name}.json', stock_model(metal,form)
            yield ROOT / f'data/c/tags/item/{form}s/{metal}.json', {'replace':False, 'values':[output]}
            source='c:'+('rods' if form=='screw' else 'ingots')+'/'+metal
            tool='soft_mallets' if form=='plate' else 'files'
            count=4 if form=='screw' else 1
            # Two rods make a matched batch. One rod and a file still give the common screws.
            materials=[{'tag':source}] * (2 if form=='screw' else 1)
            yield DATA / f'recipe/frame_stock/{name}.json', {
                'type': 'exile_core:tool_shapeless', 'category': 'misc',
                'ingredients': [*materials, {'tag':'exile_core:tools/'+tool}],
                'result': {'id':output, 'count':count*len(materials)}}
            if form in ('plate','rod'):
                mod='createaddition' if form=='rod' else 'create'
                yield DATA / f'recipe/frame_stock/{name}_machine.json', {
                    'neoforge:conditions':[{'type':'neoforge:mod_loaded','modid':mod}],
                    'type': 'create:pressing' if form=='plate' else 'createaddition:rolling',
                    'ingredients':[{'tag':source}], 'results':[{'id':output,'count':2 if form=='rod' else 1}]}


if __name__ == '__main__':
    for path, data in resources():
        text = json.dumps(data, separators=(',', ':'))+'\n'
        if '--check' in sys.argv:
            if path.read_text()!=text:
                raise SystemExit(f'Stale frame resource {path}')
        else:
            path.parent.mkdir(exist_ok=True, parents=True)
            path.write_text(text)
