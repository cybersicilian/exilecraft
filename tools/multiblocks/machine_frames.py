"""Press physical socket faces with the existing mill palette. Run with --check for drift."""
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
    'panel': [],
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
    if role in ('input', 'output', 'fluid'):
        for y in (3, 11):
            parts.append(block(3, y, .2, 10, 2, .6, 'plate'))
        parts.append(block(4, 5, .3, 8, 6, .5, 'iron'))
    elif role in ('generator', 'receiver'):
        for x in (3, 11):
            parts += [block(x, 4, .25, 2, 8, .55, 'plate'), block(x, 6, -.35, 2, 4, .6, 'bronze')]
    for row, line in enumerate(MARKS[role]):
        for col, ch in enumerate(line):
            if ch == '#':
                parts.append(block(5.5+col, 9.5-row, 0, 1, 1, .3, 'cobalt' if role == 'fluid' else 'ivory'))
    tex = {name: 'exile_core:formed/mill/stock_'+code for name, code in PALETTE.items()}
    tex['particle'] = tex[trim]
    return {'textures': tex, 'elements': parts}


TIERS = {
    'primitive': (0, 2, ['WSW', 'LWL']),
    'brass': (1, 4, ['RPR', 'S S', 'RPR']),
    'bronze': (3, 4, ['SRRS', 'P  P', 'SRRS']),
    'steel': (4, 6, ['SRRS', 'RP R', 'R PR', 'SRRS']),
    'cobalt': (5, 8, ['SRPRS', 'RR RR', 'P   P', 'RR RR', 'SRPRS']),
    'duratium': (8, 12, ['SRPPRS', 'RSRRSR', 'PR  RP', 'PR  RP', 'RSRRSR', 'SRPPRS']),
}
RATINGS = ('brass', 'bronze', 'cobalt')
# Id, working part, independently rated interface.
PANELS = {
    'input': ('input_hatch', 'minecraft:hopper', True),
    'output': ('output_hatch', 'create:andesite_funnel', True),
    'fluid': ('fluid_hatch', 'minecraft:bucket', True),
    'receiver': ('power_receiver', 'minecraft:lightning_rod', True),
    'generator': ('generator_module', 'create:clutch', True),
    'panel': ('operator_panel', 'minecraft:lever', False),
    'meter': ('charge_meter', 'minecraft:compass', False),
    'relay': ('charge_relay', 'create:redstone_contact', False),
}
PALETTE.update(primitive='h_65432f', steel='f_758698', duratium='a_80beba')


def frame_recipe(grade):
    _, count, pattern = TIERS[grade]
    if grade == 'primitive':
        key = {'W': {'tag': 'minecraft:planks'}, 'S': {'tag': 'minecraft:stone_crafting_materials'},
               'L': {'tag': 'c:leathers'}}
    else:
        key = {k: {'tag': 'c:'+form+'/'+grade} for k, form in
               [('R', 'rods'), ('P', 'plates'), ('S', 'screws')]}
    return {'type': 'exile_core:shaped', 'category': 'misc', 'pattern': pattern,
            'key': key, 'result': {'id': 'exile_core:'+grade+'_machine_frame', 'count': count}}


def module_recipe(name, role, metal):
    # Only modules consume functional cores. A bare frame cannot route, operate or measure.
    key = {'P': {'tag': 'c:plates/'+metal}, 'C': {'item': 'exile_core:'+metal+'_machine_core'},
           'S': {'tag': 'c:screws/'+metal}, 'W': {'item': PANELS[role][1]}}
    return {'type': 'exile_core:shaped', 'category': 'misc', 'pattern': ['SPS', 'PCP', 'SWS'],
            'key': key, 'result': {'id': 'exile_core:'+name, 'count': 1}}


def textures(trim):
    tex = {name: 'exile_core:formed/mill/stock_'+code for name, code in PALETTE.items()}
    tex['particle'] = tex[trim]
    return tex


def frame_model(grade):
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
    return {'textures': textures(grade), 'elements': parts}


def facade(role, trim):
    # Plate depth is under two pixels. The rear surface sits on the structural frame.
    base = model(role,trim)
    base['elements'][0] = block(0,0,1,16,16,.65,'iron')
    for e in base['elements']:
        e['from'][2] += 6
        e['to'][2] += 6
    for i in range(RATINGS.index(trim)+1):
        base['elements'].append(block(3+i*2,13,5.85,1,.6,.4,'ivory'))
    base['display'] = {'gui': {'rotation': [20, 155, 0], 'scale': [.88,.88,.88]},
                       'fixed': {'rotation': [0,180,0], 'translation': [0,0,0], 'scale':[1,1,1]}}
    return base


def surface_layers(role, trim):
    base = facade(role,trim)
    # Separate sliding gates and contact shoes from the fixed trim. Local north is the working side.
    parts = base['elements']
    moving = []
    if role in ('input','output','fluid'):
        moving.append(block(4.25,5,5.72,7.5,.75,.25,trim))
        moving.append(block(4.25,5.75,5.80,7.5,.25,.20,'black'))
    if role in ('generator','receiver'):
        for x in (3.25,11.25):
            moving.append(block(x,7,5.25,1.5,2,.40,'ivory'))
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
        yield ASSETS / f'blockstates/{name}.json', {'variants': {'': {'model': 'exile_core:block/'+name}}}
        yield DATA / f'loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{
            'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': full}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}]}
        yield DATA / f'recipe/{name}.json', frame_recipe(metal)
    for role, (part, _, rated) in PANELS.items():
        for metal in RATINGS if rated else ['brass']:
            name = (metal+'_' if rated else '')+part
            yield ASSETS / f'models/item/{name}.json', facade(role,metal)
            for suffix, layer in surface_layers(role,metal):
                yield ASSETS / f'models/formed/facades/{name}{suffix}.json', layer
            yield DATA / f'recipe/{name}.json', module_recipe(name,role,metal)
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
