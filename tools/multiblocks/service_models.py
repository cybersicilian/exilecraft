"""Draw fitted core housings and directional observer covers in sixteenths.

The east cover occupies the air above the observer, x in [16,32]. Rotate
around the core, never rewriting an observer or its host. The raised details
sit in the air cell only. The assembly remains usable with a low ceiling.
"""
import json
import sys
from pathlib import Path

import architecture
import formed_models as fm
from hand_models import pieces
from stock_materials import swatch
from workshop_mesh import skin


def turn(box, n):
    x,y,z,r,h,b,*rest = box
    for _ in range(n):
        x,z,r,b = 1-b,x,1-z,r
    return x,y,z,r,h,b,*rest


def models():
    root = fm.CORE / 'assets/exile_core/models/block'
    data = json.loads(Path(__file__).with_name('service_models.json').read_text())
    sheet = {k:swatch(k,v) for k,v in architecture.DRAWINGS['stock'].items()}
    sheet['A'] = swatch('A', data['accent'])
    for name, commands in data['cores'].items():
        body, face = fm.Shape(), fm.Shape()
        pieces(body, sheet, data['shell'])
        pieces(face, sheet, commands)
        body.boxes.extend(turn(box,n) for n in range(4) for box in face.boxes)
        yield root/(name+'_machine_core.json'), body
    for part, commands in data['covers'].items():
        cover = fm.Shape()
        pieces(cover, sheet, commands)
        for n, side in enumerate(('east','south','west','north')):
            arm = fm.Shape()
            if part == 'chute' and side in ('west','north'):
                pieces(arm, sheet, data['infeed'])
            arm.boxes = [turn(box,n) for box in cover.boxes + arm.boxes]
            yield root/'service'/(part+'_'+side+'.json'), arm


def run(check):
    stale = []
    for path, shape in models():
        limit = 1 if path.parent.name=='block' else 2
        for box in shape.boxes:
            assert all(1-limit <= x < y <= limit for x,y in zip(box[:3],box[3:6])), (path,box)
        skin(shape)
        model = json.loads(fm.model_json(shape, fm.Space((.5,.5,.5),1), 'mill', 'From tools/multiblocks/service_models.json'))
        for texture in model['textures'].values():
            assert (fm.CORE/'assets/exile_core/textures'/(texture.split(':')[1]+'.png')).exists(),texture
        model['parent'] = 'minecraft:block/block'
        model['render_type'] = 'minecraft:solid'
        for element in model['elements']:
            for face in element['faces'].values():
                if '/stock_l_' in model['textures'][face['texture'][1:]]:
                    element['light_emission'] = 8
        text = json.dumps(model, separators=(',',':')).replace('},{"from"', '},\n{"from"')+'\n'
        if not path.exists() or path.read_text() != text:
            if check:
                stale.append(path.name)
            else:
                path.parent.mkdir(parents=True,exist_ok=True)
                path.write_text(text)
    if stale:
        raise SystemExit(f'Stale service models: {stale}')


if __name__ == '__main__':
    run('--check' in sys.argv)
