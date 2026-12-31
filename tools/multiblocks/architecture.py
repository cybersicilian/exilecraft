"""A machine's visible structure, in blocks relative to the pattern's rear left corner.

Recipes keep their own cell keys. The drawing shares the pattern's width, height
and depth and the behaviour's moving group, reservoirs and instrument layers.
"""
from copy import copy
import json
from pathlib import Path

from stock_materials import stock, swatch
from works import expand
from workshop_mesh import skin

DRAWINGS = json.loads(Path(__file__).with_name('architecture.json').read_text())
MECHANISMS = json.loads(Path(__file__).with_name('mechanisms.json').read_text())

FITTINGS = json.loads(Path(__file__).with_name('fittings.json').read_text())


def palette(drawing):
    return {**DRAWINGS['stock'], **drawing.get('finish', {})}


def coordinate(v, p):
    if not isinstance(v, str):
        return v
    return {'h':p.h, 'w':p.w, 'd':p.d}[v[0]] + float(v[1:] or 0)


def apply(p, look):
    from hand_models import pieces
    group = p.form.get('group', p.name)
    drawing = DRAWINGS['families'].get(group)
    if not drawing:
        return
    look.architecture = True
    look.keep_transform = drawing.get("keep_transform", False)
    colours = {code:swatch(code, rgb) for code,rgb in palette(drawing).items()}

    def draw(shape, commands):
        resolved = [[op, *(coordinate(n,p) for n in args)] for op,*args in commands]
        pieces(shape, colours, expand(resolved))

    if drawing.get('replace'):
        look.body.boxes.clear()
        look.body.cubes.clear()
    draw(look.body, drawing['body'])
    # Anchor fittings in pattern blocks, draw the insert itself in sixteenths.
    # Size changes affect its local geometry, never the anchor or repeat count.
    def resize(commands, scale):
        for op, *args in commands:
            if op == 'repeat':
                count, x, y, z, *children = args
                yield [op, count, x*scale, y*scale, z*scale, *resize(children, scale)]
            else:
                yield [op, *(v*scale for v in args)]

    for name, x, y, z, scale in FITTINGS['mounts'][group]:
        origin = tuple(coordinate(n,p)*16 for n in (x,y,z))
        pieces(look.body, colours, resize(FITTINGS['parts'][name], scale), origin)
    if drawing.get('replace'):
        skin(look.body)
    if 'rotor' in drawing:
        shape = look.sig[1]
        shape.boxes.clear()
        draw(shape, drawing['rotor'])
        skin(shape)
    if 'drive' in drawing:
        part,x,y,z,axis,motion,amount = drawing['drive']
        shape = look.signature(part, (x,y,z), axis, motion, amount)
        draw(shape, drawing['moving'])
        skin(shape)
    if 'tilt' in drawing:
        axis, angle = drawing['tilt']
        assert axis in 'xyz' and abs(angle) in (22.5,45)
        shape, pivot = look.sig[1:3]
        shape.boxes = [(*box[:7], (axis,angle,pivot),box[8]) for box in shape.boxes]
    for layer in drawing.get('layers', []):
        opts = dict(layer)
        bits = opts.pop('pieces')
        name = opts.pop('name')
        look.dress = [layer for layer in look.dress if layer[0] != name]
        shape = look.dressing(name, **opts)
        draw(shape, bits)
        skin(shape)
    # Keep the sight glasses, lamps and load indicators on their own state layers.
    for shape in [look.body, *([look.sig[1]] if look.sig else []), *(s for _,s,_ in look.dress)]:
        def quiet(tile):
            if isinstance(tile,dict):
                return {k:quiet(v) for k,v in tile.items()}
            return colours.get(DRAWINGS['tiles'].get(tile), tile)
        shape.boxes = [(*b[:6],quiet(b[6]),*b[7:]) for b in shape.boxes]
        shape.cubes = {pos:quiet(tex) for pos,tex in shape.cubes.items()}


def detailed(p, look):
    """Attach stock details in the same space as the original working part.

    Each row contains a material and two corners in pattern blocks. As in
    architecture.json, dimensions can follow the chosen height, width or depth.
    A detail moves with its parent, including a carriage or tilted tool. Keep
    the input reusable for the editor and for a second export of the same look.
    """
    if p.namespace != 'exile_core':
        return look
    plan = MECHANISMS.get(p.form.get('group', p.name))
    if not plan:
        return look
    result = copy(look)
    target = plan['on']
    if target == 'body':
        original = look.body
    elif look.sig and target == look.sig[0]:
        original = look.sig[1]
    else:
        matching = [part for name, part, _ in look.dress if name == target]
        if not matching or any(part is not matching[0] for part in matching):
            raise ValueError(f'{p.name}: no single moving part named {target}')
        original = matching[0]

    shape = copy(original)
    shape.boxes = list(original.boxes)
    turn = None
    if plan.get('tilted'):
        turns = {box[7] for box in shape.boxes}
        if len(turns) != 1 or None in turns:
            raise ValueError(f'{p.name}: expected a single tilt on {target}')
        turn = turns.pop()
    palette = {code: swatch(code, value) for code, value in stock(look.era).items()}
    for material, *coords in plan['boxes']:
        tile = palette[material] if len(material) == 1 else material
        shape.box(*(coordinate(v, p) for v in coords), tile, turn)
    if original is look.body:
        result.body = shape
    elif look.sig and original is look.sig[1]:
        result.sig = (target, shape, *look.sig[2:])
    else:
        result.dress = [(key, shape if part is original else part, opts)
                        for key, part, opts in look.dress]
    return result
