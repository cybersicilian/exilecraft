"""Bind structural surface names to the blocks players put in the pattern.

The client may not have a copy of the server's recipe table. Ship local offsets
in the resource pack, relative to the controller at zero turns. Only offsets
are shared across players. The block states come from each machine's originals.
"""
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
TARGET = ROOT/'mods/exile-core/src/main/resources/assets/exile_core/formed_materials.json'


def slot(ref):
    name = ref.split('/')[-1]
    return name[6].upper() if name.startswith('stock_') and name[7:8] == '_' else name


def plan():
    bindings = json.loads(Path(__file__).with_name('construction.json').read_text())
    result = {}
    families = set()
    available = {}
    for path in sorted(ROOT.glob('mods/*/src/main/resources/data/*/exile/multiblocks/*.json')):
        data = json.loads(path.read_text())
        form = data.get('form', {})
        family = form.get('group', path.stem)
        families.add(family)
        if not form:
            assert not bindings[family]
            continue
        model = form['model']
        ns, name = model.split(':')
        source = path.parents[4]/'assets'/ns/'models'/(name+'.json')
        tiles = {slot(v) for v in json.loads(source.read_text())['textures'].values()}
        cells = [(x,y,z,k) for y,layer in enumerate(data['layers'])
                 for z,row in enumerate(layer) for x,k in enumerate(row) if k != ' ']
        (cx,cy,cz), = [(x,y,z) for x,y,z,k in cells if k == data['controller']]
        available.setdefault(family, set()).update(k for *_, k in cells)
        sources = {}
        for surface, keys in bindings[family].items():
            assert surface in tiles, (family,surface,tiles)
            assert set(keys).isdisjoint(form.get('keep',[])), (family,keys)
            offsets = [[x-cx,y-cy,z-cz] for x,y,z,k in cells if k in keys]
            assert offsets, (family,keys)
            sources[surface] = offsets
        assert model not in result and sources, model
        result[model] = sources
    assert families == bindings.keys(), families ^ bindings.keys()
    for family, surfaces in bindings.items():
        for surface, keys in surfaces.items():
            unknown = set(keys) - available[family]
            assert not unknown, (family, surface, unknown)
    return '{\n'+',\n'.join('  '+json.dumps(k)+': '+json.dumps(v,separators=(',',':'))
                            for k,v in sorted(result.items()))+'\n}\n'


if __name__ == '__main__':
    content = plan()
    if '--check' in sys.argv:
        if TARGET.read_text() != content:
            raise SystemExit('Stale construction surfaces')
    else:
        TARGET.write_text(content)
    print('Construction surfaces:', len(json.loads(content)), 'models')
