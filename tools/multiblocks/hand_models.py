"""Compile hand-machine blueprints into baked models and synchronized look data.

Coordinates in sixteenths from the rear left floor corner, +Z faces the operator.
A box is [material,x0,y0,z0,x1,y1,z1]. Prefix material with x:, y: or z: for
a drum [centre xyz, radius, length, optional wall]. Repeat with ["repeat",
count, dx, dy, dz, ...shapes]. See workshop/ and docs/multiblock-fittings.md.
"""
import argparse
import json
from pathlib import Path

import formed_models as fm
import works
from workshop_mesh import mortise, skin
from stock_materials import enamel, facings, stock, swatch

DRAWINGS = Path(__file__).with_name("workshop")


def pieces(shape, palette, commands, origin=(0, 0, 0)):
    for op, *args in commands:
        if op == 'repeat':
            n, *rest = args
            assert 1 <= n <= 24
            for i in range(n):
                pieces(shape, palette, rest[3:], tuple(a+i*b for a,b in zip(origin, rest[:3])))
            continue
        axis, _, key = op.rpartition(':')
        tile = palette[key]
        def box(lo, hi):
            shape.px((0,0,0), *(v + origin[j] for point in (lo,hi) for j,v in enumerate(point)), tile)
        if not axis:
            assert len(args) == 6
            box(args[:3], args[3:])
            continue
        # Octagonal sections with square ends. A ring has a continuous bore.
        x,y,z,r,length,*wall = args
        k = 'xyz'.index(axis)
        a,b = (k+1)%3, (k+2)%3
        def band(u,v,s,t):
            lo,hi = [x,y,z], [x,y,z]
            lo[a] += u
            hi[a] += v
            lo[b] += s
            hi[b] += t
            lo[k] -= length/2
            hi[k] += length/2
            box(lo, hi)
        # Stair-step the bore and perimeter independently. Each horizontal
        # span has disjoint interiors, including at the four shoulders.
        def profile(radius):
            steps = ((.6, 1), (1, .6)) if r <= 5 else (
                ((.42, 1), (.82, .82), (1, .42)) if r <= 12 else
                ((.38, 1), (.67, .9), (.9, .67), (1, .38)))
            return [(round(radius*f, 3), round(radius*g, 3)) for f,g in steps]
        outer = profile(r)
        inner = []
        if wall:
            w, = wall
            assert 0 < w < r
            inner = profile(r - w)
        def width(steps, at):
            return next((width for edge,width in steps if at < edge), 0)
        start = 0
        for end in sorted({end for end,_ in outer+inner}):
            extent = width(outer, start)
            hole = width(inner, start)
            spans = [(-extent, -hole), (hole, extent)] if hole else [(-extent, extent)]
            for left, right in spans:
                if start == 0:
                    band(left, right, -end, end)
                else:
                    band(left, right, start, end)
                    band(left, right, -end, -start)
            start = end


def geometry(p, spec, palette, era):
    look = fm.Look(p, era)
    pieces(look.body, palette, spec['body'])
    # The front bezel stays anchored on the real control block across irregular footprints.
    if spec.get('bezel', True):
        x,y,z = (v*16 for v in p.ctrl)
        family = p.form.get('group', p.name)
        backing = palette['B']
        if family in fm.WORKING_PARTS:
            tile = fm.WORKING_PARTS[family]['id']
            backing = fm.Inlay(tile, backing)
            # The moving dial covers the middle of the bezel. Stamp the upper lug too.
            top = min(15.875, max(15, look.body.bounds()[1][1] * 16 - y))
            look.body.px((0,0,0), x+1,y+12.625,z+15.5, x+1+top-12.625,y+top,z+16,
                         fm.Inlay(tile, palette['J']))
        look.body.px((0,0,0), x+1,y+2,z+14, x+15,y+14,z+16, backing)
        for i in (1,13):
            look.body.px((0,0,0), x+i,y+1,z+13, x+i+2,y+15,z+15.5, palette['J'])
    for tile, metal, *rect in spec.get('inlays', []):
        look.body.px((0,0,0), *rect, fm.Inlay(tile, palette[metal]))
    for opening in spec.get('bores', []):
        mortise(look.body, opening)
    name,axis,motion,travel,*pin = spec['drive']
    assert len(pin)==3 and motion in ('slide','spin','rock')
    rotor = look.signature(name, tuple(v/16 for v in pin), axis, motion, travel)
    pieces(rotor, palette, spec['moving'])
    for group in spec.get('layers', []):
        opts = dict(group)
        parts = opts.pop('pieces')
        layer = look.dressing(opts.pop('name'), **opts)
        pieces(layer, palette, parts)
    return look


def render(p, res, spec=None):
    drawings = DRAWINGS if p.namespace == 'exile_core' else DRAWINGS / p.namespace
    spec = spec or json.loads((drawings / (p.name + '.json')).read_text())
    era = fm.era_of(p.data['upgrades']['act'])
    colours = stock(era)
    colours.update(zip('EL', spec['finish'], strict=True))
    colours.update(spec.get('materials', {}))
    tiles = {}
    palette = {}
    for code, colour in colours.items():
        name = {'E': p.name + '_enamel', 'L': p.name + '_light'}.get(code, swatch(code, colour))
        palette[code] = name
        tile = fm.CORE/'assets/exile_core/textures/formed'/era/(name+'.png')
        tiles[tile] = enamel(colour, code, era)
    look = geometry(p, spec, palette, era)
    for shape in [look.body, look.sig[1], *(s for _,s,_ in look.dress)]:
        skin(shape)
    files, keys = fm.build(p, look, res)
    for path,text in files.items():
        files[path] = fm.compact_model(text.replace('tools/multiblocks/formed_models.py', 'tools/multiblocks/hand_models.py'))
    return {**files, **tiles}, keys


def main(check):
    stale = []
    used = set()
    import architecture
    swatches = {era:set(stock(era).items()) for era in fm.STOCK}
    for _, ns, path, data, (make, act) in fm.targets():
        drawing = architecture.DRAWINGS['families'].get(data['form'].get('group',path.stem))
        if drawing:
            era = make(fm.Pattern(path.stem, data, ns)).era
            swatches[era].update(architecture.palette(drawing).items())
    for era, colours in swatches.items():
        sheet = {swatch(code,colour):enamel(colour,code,era) for code,colour in sorted(colours)}
        sheet.update(facings(era))
        for name, pixels in sheet.items():
            path = fm.CORE/'assets/exile_core/textures/formed'/era/(name+'.png')
            if not path.exists() or path.read_bytes() != pixels:
                if check:
                    stale.append(path.name)
                else:
                    path.write_bytes(pixels)
    paths = set(fm.ROOT.glob('mods/*/src/main/resources/data/*/exile/multiblocks/*.json'))
    root = fm.CORE/'data/exile_core/exile/multiblocks'
    paths.update(root/q.name for q in works.DRAWINGS.glob('*.json'))
    for path in sorted(paths):
        ns = path.parents[2].name
        spec = None
        if ns == 'exile_core' and (works.DRAWINGS/path.name).exists():
            data, spec = works.compile_works(works.DRAWINGS/path.name)
        else:
            data = json.loads(path.read_text())
            if ns == 'exile_core':
                if 'process' not in data.get('form', {}):
                    continue
                used.add(path.stem)
            elif not (DRAWINGS / ns / path.name).exists():
                continue
        models, keys = render(fm.Pattern(path.stem, data, ns), path.parents[4], spec)
        if 'dress' not in keys:
            raise ValueError(f'{path.stem}: missing secondary action')
        data['form'].update(keys)
        models[path] = works.encode(data) if spec else json.dumps(data, indent=2, ensure_ascii=False) + '\n'
        for target, text in models.items():
            content = text if isinstance(text,bytes) else text.encode()
            if target.exists() and target.read_bytes() == content:
                continue
            if check:
                stale.append(target.name)
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(content)
    assert {p.stem for p in DRAWINGS.glob('*.json')} == used
    if stale:
        raise SystemExit(f'Stale hand process models: {stale}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    main(parser.parse_args().check)
