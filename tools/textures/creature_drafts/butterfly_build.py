#!/usr/bin/env python3
"""Build the butterfly draft using butterfly_raw.png and butterfly_model_prompt.txt.

Done: 8--45 mirrored integer boxes including two flat 6x9 wings; seven decal
variants; closed fly/idle cycles with serialized-key FK contact checks.
Run: python3 butterfly_build.py (requires Pillow and both generated sheets).

Only butterfly.*.json and butterfly_wing_<variant>.png are written here. The
concept's stepped body, eye cubes and clubbed antennae are reduced to tiny-mob
scale. Wings are single XZ planes; their alpha decals supply the silhouette.
All custom ramp colours are exact concept-sheet pixels. The shared dark body
works for all species, whose distinct markings come from image decals.

Plan: build/validate shape and sampled motion; extract the seven generated
wing pictures by their magenta background; validate all serialized outputs.
No UV repacking, texture painting, installation, Gradle or git in this stage.
The generated source images are inputs and are never modified by this script.
"""
from __future__ import annotations

import argparse
import copy
import itertools
import json
import math
from collections import Counter
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ZERO = [0.0, 0.0, 0.0]
IDENTITY = [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]]
VARIANTS = ('blue_morpho', 'clouded_yellow', 'jade_green_swallowtail', 'monarch',
            'purple_emperor', 'red_admiral', 'swallowtail')
SHARED = {'ink', 'bone', 'horn', 'fur_tint'}
PARENTS = {'root': None, 'body': 'root', 'head': 'body',
           'antenna_l': 'head', 'antenna_r': 'head',
           'wing_l': 'body', 'wing_r': 'body'}
DURATIONS = {'fly': 0.3, 'idle': 3.0}


def box(origin, size):
    return {'origin': list(origin), 'size': list(size), 'uv': [0, 0]}


def geometry():
    bones, materials = [], {}

    def bone(name, parent, pivot, cubes=(), material='butterfly_body'):
        entry = {'name': name, 'pivot': list(pivot)}
        if parent is not None:
            entry['parent'] = parent
        if cubes:
            entry['cubes'] = list(cubes)
            materials[name] = {'material': material}
        bones.append(entry)

    def pair(stem, parent, pivot, cubes, material='butterfly_body'):
        for side in ('l', 'r'):
            p, cs = list(pivot), copy.deepcopy(cubes)
            if side == 'r':
                p[0] = -p[0]
                for c in cs:
                    c['origin'][0] = -c['origin'][0] - c['size'][0]
            bone(f'{stem}_{side}', parent, p, cs, material)

    bone('root', None, [0, 0, 0])
    bone('body', 'root', [0, 1.5, -0.5], [box([-.5, 1, -2], [1, 1, 2])])
    bone('abdomen_1', 'body', [0, 1.5, 0], [box([-.5, 1, 0], [1, 1, 1])])
    bone('abdomen_2', 'abdomen_1', [0, 1.5, 1], [box([-.5, 1, 1], [1, 1, 1])])
    bone('head', 'body', [0, 1.75, -2], [box([-.5, 1.25, -3], [1, 1, 1])])
    # One-pixel eyes protrude 0.25 px ahead of the head, without a billboard.
    pair('eye', 'head', [.5, 1.75, -2.75],
         [box([0, 1.25, -3.25], [1, 1, 1])], 'ink')
    pair('antenna', 'head', [.5, 2.25, -2.75], [
        box([0, 2.25, -3], [1, 1, 1]),
        box([.5, 3.25, -3.5], [1, 1, 1]),
        box([.5, 4.25, -4], [2, 1, 1]),
    ])
    for part, z in (('front', -1.5), ('middle', 0), ('hind', 1.5)):
        pair(f'leg_{part}', 'body', [.5, 1, z], [box([.5, 0, z-.5], [1, 1, 1])])
    pair('wing', 'body', [.5, 2, -1],
         [box([.5, 2, -4], [6, 0, 9])], 'butterfly_wing')
    desc = {'identifier': 'geometry.exile_core.butterfly', 'texture_width': 64,
            'texture_height': 64, 'visible_bounds_width': 2,
            'visible_bounds_height': 1.5, 'visible_bounds_offset': [0, .5, 0]}
    return {'format_version': '1.12.0', 'minecraft:geometry': [
        {'description': desc, 'bones': bones}]}, materials


def luminance(rgb):
    return sum(a*b for a, b in zip(rgb, (.2126, .7152, .0722)))


def ramps():
    with Image.open(HERE / 'butterfly_raw.png') as im:
        assert im.size == (1536, 1024) and im.format == 'PNG'
        counts = Counter(im.convert('RGB').get_flattened_data())
    neutral = [rgb for rgb, count in counts.items()
               if count >= 8 and max(rgb)-min(rgb) <= 35 and max(rgb) <= 180]
    result = {}
    for name, levels in {'body': (22, 35, 51, 71, 94),
                         'wing': (100, 126, 153)}.items():
        chosen = []
        for level in levels:
            rgb = min((c for c in neutral if c not in chosen),
                      key=lambda c: sum((v-level)**2 for v in c))
            chosen.append(rgb)
        result[f'butterfly_{name}'] = [bytes(c).hex() for c in sorted(chosen, key=luminance)]
    return result


def variants():
    return {name: {'swap': {}, 'decals': {
        # The pictures are right wings seen from above (body edge on the right), the -x side's.
        'wing_l': {'image': f'butterfly_wing_{name}.png', 'mirror': True},
        'wing_r': {'image': f'butterfly_wing_{name}.png'}}}
        for name in VARIANTS}


def authored_pose(clip, u):
    phase = math.tau*u
    if clip == 'fly':
        angle = -20 - 50*math.cos(phase)
        pose = {'root': {'position': [0, 3 + .25*math.cos(phase), 0]},
                'abdomen_1': {'rotation': [3*math.sin(phase), 0, 0]},
                'abdomen_2': {'rotation': [2*math.sin(phase-.3), 0, 0]}}
    else:
        # Upright dwell, slow opening, slow closing, then upright dwell again.
        t = u*3
        if t < .6 or t > 2.4:
            angle = -87
        else:
            angle = -87*math.cos(math.pi*(t-.6)/1.8)**2
        pose = {'head': {'rotation': [1.2*math.sin(phase), 0, 0]}}
    pose['wing_l'] = {'rotation': [0, 0, angle]}
    pose['wing_r'] = {'rotation': [0, 0, -angle]}
    for side, offset in (('l', 0), ('r', .7)):
        twitch = math.sin(phase*9 + offset)*math.sin(phase)**8
        pose[f'antenna_{side}'] = {'rotation': [2*twitch, 0, 0]}
    return pose


def animations():
    out = {}
    for name, duration in DURATIONS.items():
        steps = round(duration*100)
        frames = [authored_pose(name, i/steps) for i in range(steps)]
        frames.append(copy.deepcopy(frames[0]))
        tracks = {}
        for bone in sorted({b for f in frames for b in f}):
            for channel in ('rotation', 'position'):
                values = [f.get(bone, {}).get(channel, ZERO) for f in frames]
                if any(any(abs(v) > 1e-9 for v in value) for value in values):
                    tracks.setdefault(bone, {})[channel] = {
                        f'{i/100:.2f}': [round(v, 7) for v in value]
                        for i, value in enumerate(values)}
        out[f'animation.butterfly.{name}'] = {
            'loop': True, 'animation_length': duration, 'bones': tracks}
    return {'format_version': '1.8.0', 'animations': out}


def mv(m, v):
    return [sum(a*b for a, b in zip(row, v)) for row in m]


def mm(a, b):
    return [[sum(a[i][k]*b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def rotation(angles):
    # Same Bedrock/GeckoLib model-space convention as rat_build.py:
    # reverse file X/Z signs, then apply Z, Y, X to each column vector.
    x, y, z = map(math.radians, (-angles[0], angles[1], -angles[2]))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mm(rx, mm(ry, rz))


def transforms(bones, pose):
    done = {}
    for b in bones:
        channels = pose.get(b['name'], {})
        r = rotation(channels.get('rotation', ZERO))
        p, offset = b['pivot'], channels.get('position', ZERO)
        rp = mv(r, p)
        t = [p[i]-rp[i]+offset[i] for i in range(3)]
        pr, pt = done.get(b.get('parent'), (IDENTITY, ZERO))
        t = [a+b for a, b in zip(mv(pr, t), pt)]
        done[b['name']] = mm(pr, r), t
    return done


def corners(cube):
    return itertools.product(*[(v, v+s) for v, s in zip(cube['origin'], cube['size'])])


def world_points(bones, pose):
    at = transforms(bones, pose)
    for b in bones:
        r, t = at[b['name']]
        for c in b.get('cubes', []):
            for p in corners(c):
                yield [a+b for a, b in zip(mv(r, p), t)]


def sampled_pose(clip, time):
    pose = {}
    for bone, channels in clip['bones'].items():
        for channel, keys in channels.items():
            index = min(int(math.floor(time*100+1e-8)), len(keys)-1)
            a = keys[f'{index/100:.2f}']
            b = keys[f'{min(index+1, len(keys)-1)/100:.2f}']
            f = max(0, min(1, time*100-index))
            pose.setdefault(bone, {})[channel] = [x+f*(y-x) for x, y in zip(a, b)]
    return pose


def extract_wings():
    """Crop supplied image art only; no procedural pattern drawing or recolouring."""
    source = HERE / 'butterfly_wings_raw.png'
    if not source.is_file():
        raise FileNotFoundError('Need butterfly_wings_raw.png: seven generated wing patterns')
    with Image.open(source) as original:
        assert original.format == 'PNG' and original.size == (1536, 1024)
        sheet = original.convert('RGB')
    # Find the wide magenta gaps rather than assuming exact cell alignment.
    # Generated rows can drift horizontally; preserve their reading order.
    mask = Image.new('L', sheet.size)
    mask.putdata([
        0 if r > 160 and b > 140 and r-g > 75 and b-g > 65 else 255
        for r, g, b in sheet.get_flattened_data()
    ])
    cells = []
    for top, bottom, expected in ((0, 512, 4), (512, 1024, 3)):
        row = mask.crop((0, top, sheet.width, bottom))
        spans, start = [], None
        for x in range(sheet.width + 1):
            occupied = x < sheet.width and row.crop((x, 0, x+1, row.height)).getbbox()
            if occupied and start is None:
                start = x
            elif not occupied and start is not None:
                spans.append((start, top, x, bottom))
                start = None
        assert len(spans) == expected, (top, 'expected wing count', expected, spans)
        cells.extend(spans)
    for name, cell in zip(VARIANTS, cells):
        im = sheet.crop(cell).convert('RGBA')
        # Tolerate image-generator compression and near-magenta edge pixels.
        im.putalpha(mask.crop(cell))
        bounds = im.getchannel('A').getbbox()
        assert bounds is not None, (name, 'empty cell')
        im = im.crop(bounds)
        im.save(HERE / f'butterfly_wing_{name}.png')
        print(f'CUT {name}: {bounds}, {im.width}x{im.height} RGBA')


def validate(geo, materials, palette, species, anim, require_decals=True):
    assert geo['format_version'] == '1.12.0' and anim['format_version'] == '1.8.0'
    bones = geo['minecraft:geometry'][0]['bones']
    by_name = {b['name']: b for b in bones}
    assert len(by_name) == len(bones)
    print('Required bones, parents and absolute pivots:')
    for name, parent in PARENTS.items():
        assert by_name[name].get('parent') == parent
        print(f'  {name}: {parent or "(none)"} {by_name[name]["pivot"]}')
    assert by_name['root']['pivot'] == [0, 0, 0]
    count = total = 0
    seen = set()
    for b in bones:
        name = b['name']
        assert set(b) <= {'name', 'parent', 'pivot', 'cubes'}
        assert b.get('parent') is None or b['parent'] in seen
        assert len(b['pivot']) == 3 and all(math.isfinite(x) for x in b['pivot'])
        seen.add(name)
        if b.get('cubes'):
            assert materials[name]['material'] in set(palette) | SHARED
            assert set(materials[name]) == {'material'}
        for c in b.get('cubes', []):
            assert set(c) == {'origin', 'size', 'uv'} and c['uv'] == [0, 0]
            assert len(c['origin']) == len(c['size']) == 3
            assert all(math.isfinite(v) for v in c['origin'])
            assert all(type(s) is int and s >= 0 for s in c['size'])
            w, h, d = c['size']
            if name in ('wing_l', 'wing_r'):
                assert c['size'] == [6, 0, 9] and len(b['cubes']) == 1
            else:
                assert min(c['size']) > 0
            total += 2*w*d + 2*h*(w+d)
            count += 1
        if name.endswith('_r'):
            twin = by_name[name[:-1]+'l']
            assert b['pivot'] == [-twin['pivot'][0], *twin['pivot'][1:]]
            parent = twin.get('parent')
            if parent and parent.endswith('_l'):
                parent = parent[:-1]+'r'
            assert b.get('parent') == parent
            reflected = copy.deepcopy(twin.get('cubes', []))
            for c in reflected:
                c['origin'][0] = -c['origin'][0]-c['size'][0]
            assert b.get('cubes', []) == reflected
            assert materials.get(name) == materials.get(twin['name'])
    assert 8 <= count <= 45 and total <= 64*64
    print(f'PASS mirrored integer boxes: {count} cubes; sheet total {total} texels')
    points = list(world_points(bones, {}))
    extent = [(min(p[i] for p in points), max(p[i] for p in points)) for i in range(3)]
    assert extent[1][0] == 0
    for name, b in by_name.items():
        if name.startswith('leg_'):
            assert min(c['origin'][1] for c in b['cubes']) == 0
    print(f'PASS grounded rest extent x/y/z: {extent}')
    with Image.open(HERE / 'butterfly_raw.png') as im:
        pixels = set(im.convert('RGB').get_flattened_data())
    for name, ramp in palette.items():
        assert name.startswith('butterfly_') and 3 <= len(ramp) <= 7
        rgb = [tuple(bytes.fromhex(c)) for c in ramp]
        assert all(len(c) == 6 and c == c.lower() for c in ramp)
        assert all(c in pixels for c in rgb)
        assert rgb == sorted(rgb, key=luminance)
    print(f'PASS {len(palette)} ramps: 3--7 exact concept pixels, darkest first')
    assert tuple(species) == VARIANTS and species[VARIANTS[0]]['swap'] == {}
    for name, spec in species.items():
        assert set(spec) == {'swap', 'decals'}
        for src, dst in spec['swap'].items():
            assert src in set(palette) | SHARED and dst in set(palette) | SHARED
        assert spec['decals'] == variants()[name]['decals']
        if require_decals:
            with Image.open(HERE / spec['decals']['wing_l']['image']) as im:
                assert im.format == 'PNG' and im.mode == 'RGBA'
                assert im.getchannel('A').getextrema() == (0, 255)
                assert im.getchannel('A').getbbox() == (0, 0, im.width, im.height)
    print('PASS seven variant ramp/decal contracts' +
          (' and cropped transparent PNGs' if require_decals else ' (decal files PENDING)'))
    assert set(anim['animations']) == {f'animation.butterfly.{n}' for n in DURATIONS}
    for full_name, clip in anim['animations'].items():
        name = full_name.rsplit('.', 1)[-1]
        duration = DURATIONS[name]
        assert clip['loop'] is True and clip['animation_length'] == duration
        for bone, channels in clip['bones'].items():
            assert bone in by_name
            for channel, keys in channels.items():
                assert channel in {'position', 'rotation'}
                times = sorted(map(float, keys))
                assert times[0] == 0 and times[-1] == duration
                assert all(0 < b-a <= .050001 for a, b in zip(times, times[1:]))
                assert keys['0.00'] == keys[f'{duration:.2f}']
                assert all(len(v) == 3 and all(math.isfinite(x) for x in v) for v in keys.values())
        lows = []
        for i in range(round(duration*200)+1):
            t = min(duration, i/200)
            points = list(world_points(bones, sampled_pose(clip, t)))
            low = min(p[1] for p in points)
            lows.append(low)
            if name == 'idle':
                assert -.5 <= low <= .5, (name, t, low)
            else:
                assert low > 0, (name, t, low)
        angles = [v[2] for v in clip['bones']['wing_l']['rotation'].values()]
        if name == 'fly':
            assert min(angles) == -70 and max(angles) == 30
        else:
            assert min(angles) == -87 and max(angles) == 0
        print(f'PASS {name}: lowest Y {min(lows):+.4f} .. {max(lows):+.4f}; '
              f'{len(lows)} FK samples (0.005 s including 0.05 s); loop closed')
    print('PASS model checks. Draft only; texture packing and in-game acceptance not run.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--model-only', action='store_true',
                        help='Build/check model JSON while the generated wing source is pending')
    args = parser.parse_args()
    geo, materials = geometry()
    outputs = {'butterfly.geo.json': geo, 'butterfly.materials.json': materials,
               'butterfly.ramps.json': ramps(), 'butterfly.variants.json': variants(),
               'butterfly.animation.json': animations()}
    for name, data in outputs.items():
        (HERE / name).write_text(json.dumps(data, indent=2)+'\n', encoding='utf-8')
    if not args.model_only:
        extract_wings()
    validate(*(json.loads((HERE / n).read_text()) for n in outputs),
             require_decals=not args.model_only)
    if args.model_only:
        print('INCOMPLETE: wing-sheet generation and seven decal PNGs remain pending.')


if __name__ == '__main__':
    main()
