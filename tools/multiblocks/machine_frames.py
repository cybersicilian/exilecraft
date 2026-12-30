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


def resources():
    for metal in ('brass', 'bronze', 'cobalt'):
        name = metal + '_machine_frame'
        full = 'exile_core:' + name
        yield ASSETS / f'models/block/{name}.json', model('frame', metal)
        yield ASSETS / f'models/item/{name}.json', {'parent': 'exile_core:block/'+name}
        yield ASSETS / f'blockstates/{name}.json', {'variants': {'': {'model': 'exile_core:block/'+name}}}
        yield DATA / f'loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{
            'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': full}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}]}
        yield DATA / f'recipe/{name}.json', {
            'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': ['SPS', 'PCP', 'SPS'],
            'key': {'S': {'tag': 'c:screws'}, 'P': {'tag': 'c:plates/'+metal},
                    'C': {'item': 'exile_core:'+metal+'_machine_core'}}, 'result': {'id': full, 'count': 2}}
    variants = {}
    for role in MARKS:
        name = 'frame_' + role
        trim = {'input': 'cobalt', 'output': 'bronze', 'generator': 'red', 'receiver': 'brass'}.get(role, 'plate')
        yield ASSETS / f'models/block/{name}.json', model(role, trim)
        for turn, face in enumerate(('north', 'east', 'south', 'west')):
            variants[f'facing={face},role={role}'] = {'model':'exile_core:block/'+name, 'y':90*turn}
    yield ASSETS / 'blockstates/fitted_machine_frame.json', {'variants': variants}


if __name__ == '__main__':
    for path, data in resources():
        text = json.dumps(data, separators=(',', ':'))+'\n'
        if '--check' in sys.argv:
            if path.read_text()!=text:
                raise SystemExit(f'Stale frame resource {path}')
        else:
            path.parent.mkdir(exist_ok=True, parents=True)
            path.write_text(text)
