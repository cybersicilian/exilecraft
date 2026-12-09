#!/usr/bin/env python3
"""Build the firefly draft from firefly_raw.png and firefly_model_prompt.txt.

Done criteria: 8--45 mirrored whole-pixel boxes, sampled concept-pixel ramps,
and closed fly/walk/idle clips with serialized-key forward-kinematics checks.
Run: python3 firefly_build.py (Pillow required). Writes only the five firefly
JSON files. The source concept is the one built-in image_gen result, copied
unchanged as firefly_raw.png. No drawing, UV packing, painting or installation.

Plan: (1) reduce the concept to its tiny dark core, red shield and lantern;
(2) sample ramps and author tripod walking, flight and lantern breathing;
(3) reload all outputs, check contracts, symmetry, colours and animated feet.
The 2x2x5 abdomen envelope is divided into a 2x2x3 dark body and a 2x2x2
lantern, avoiding coincident material overlays. Case halves hinge at the
front; thin whole-pixel wings sit below them. A three-bone leg chain on each
side supplies the two opposing tripods without animating the shared legs hook.
Rest geometry has no rotations. Motion uses the rat example's Bedrock axis
conversion and Z/Y/X order, extended to support lantern scale about its pivot.
Draft acceptance is structural only; repacked textures and game playback are
the consumer's next stage, outside this folder's brief.
"""
from __future__ import annotations

import copy
import itertools
import json
import math
from collections import Counter
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ZERO = [0.0, 0.0, 0.0]
ONE = [1.0, 1.0, 1.0]
IDENTITY = [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]]
SHARED = {'ink', 'bone', 'horn', 'fur_tint'}
DURATIONS = {'fly': .25, 'walk': .6, 'idle': 3.0}
PARENTS = {'root': None, 'body': 'root', 'head': 'body',
           'antenna_l': 'head', 'antenna_r': 'head',
           'elytron_l': 'body', 'elytron_r': 'body',
           'wing_l': 'body', 'wing_r': 'body',
           'legs': 'body', 'lantern': 'body'}


def box(origin, size):
    return {'origin': list(origin), 'size': list(size), 'uv': [0, 0]}


def geometry():
    bones, materials = [], {}

    def bone(name, parent, pivot, cubes=(), material='firefly_shell'):
        entry = {'name': name, 'pivot': list(pivot)}
        if parent is not None:
            entry['parent'] = parent
        if cubes:
            entry['cubes'] = list(cubes)
            materials[name] = {'material': material}
        bones.append(entry)

    def pair(stem, parent, pivot, cubes, material='firefly_shell'):
        for side in ('l', 'r'):
            p, cs = list(pivot), copy.deepcopy(cubes)
            if side == 'r':
                p[0] *= -1
                for c in cs:
                    c['origin'][0] = -c['origin'][0] - c['size'][0]
            bone(f'{stem}_{side}', parent.format(s=side), p, cs, material)

    bone('root', None, [0, 0, 0])
    bone('body', 'root', [0, 3, -1], [box([-1, 2, -2], [2, 2, 3])])
    bone('lantern', 'body', [0, 3, 2], [box([-1, 2, 1], [2, 2, 2])],
         'firefly_lantern')
    materials['lantern']['finish'] = ['glow']
    bone('shield', 'body', [0, 3, -2.5], [box([-1.5, 2, -3], [3, 2, 1])],
         'firefly_shield')
    bone('head', 'body', [0, 3, -3], [box([-1, 2, -4], [2, 2, 1])])
    pair('eye', 'head', [1, 3, -3.5],
         [box([1, 2.5, -4], [1, 1, 1])], 'firefly_eye')
    pair('antenna', 'head', [.5, 4, -3.5], [
        box([0, 4, -4], [1, 1, 1]), box([.5, 5, -4.5], [1, 1, 1])])
    pair('elytron', 'body', [.05, 4, -2],
         [box([.05, 3.5, -2], [1, 1, 4])])
    pair('wing', 'body', [0, 3.25, -2],
         [box([0, 3.25, -2], [2, 0, 4])], 'firefly_wing')
    bone('legs', 'body', [0, 2, -1])
    for kind, z in (('front', -2), ('middle', -.5), ('hind', 1)):
        pair(f'leg_{kind}', 'legs', [1, 2, z],
             [box([1, 1, z-.5], [2, 1, 1])])
        pair(f'shin_{kind}', f'leg_{kind}_{{s}}', [2.5, 1, z],
             [box([2, 0, z-.5], [1, 1, 1])])
    description = {'identifier': 'geometry.exile_core.firefly',
                   'texture_width': 64, 'texture_height': 64,
                   'visible_bounds_width': 2, 'visible_bounds_height': 1.5,
                   'visible_bounds_offset': [0, .5, 0]}
    return {'format_version': '1.12.0', 'minecraft:geometry': [
        {'description': description, 'bones': bones}]}, materials


def luminance(rgb):
    return sum(a*b for a, b in zip(rgb, (.2126, .7152, .0722)))


def ramps():
    """Select actual frequent sheet pixels, never invented or blended colours."""
    with Image.open(HERE / 'firefly_raw.png') as im:
        assert im.size == (1536, 1024) and im.format == 'PNG'
        counts = Counter(im.convert('RGB').get_flattened_data())
    pools = {
        'shell': lambda r, g, b: 12 < r < 110 and .45*r < g < r and b < g,
        'shield': lambda r, g, b: r > 90 and r > g*1.7 and g > b*1.5 and g < 120,
        'lantern': lambda r, g, b: g > 110 and .65*g < r < 1.2*g and b < g*.7,
        'wing': lambda r, g, b: 90 < r < 240 and 65 < g < 220 and b > g
        and r > g and abs(r-b) < 55,
        'eye': lambda r, g, b: 120 < r < 240 and .70*r < g < r and .5*r < b < g,
    }
    targets = {
        'shell': [(30, 22, 18), (42, 29, 24), (57, 38, 32), (76, 52, 44), (98, 69, 57)],
        'shield': [(130, 37, 24), (171, 49, 31), (198, 65, 39), (224, 84, 49), (242, 108, 62)],
        'lantern': [(125, 134, 40), (173, 185, 61), (216, 231, 85), (248, 251, 122), (252, 249, 157)],
        'wing': [(145, 92, 149), (179, 116, 176), (199, 150, 189), (220, 184, 211)],
        'eye': [(145, 116, 98), (185, 154, 135), (221, 195, 174)],
    }
    result = {}
    for part, predicate in pools.items():
        candidates = [c for c, n in counts.items() if n >= 10 and predicate(*c)]
        chosen = []
        for target in targets[part]:
            rgb = min((c for c in candidates if c not in chosen),
                      key=lambda c: (sum((a-b)**2 for a, b in zip(c, target)),
                                     -counts[c], c))
            chosen.append(rgb)
        result[f'firefly_{part}'] = [bytes(c).hex() for c in sorted(chosen, key=luminance)]
    return result


def mv(matrix, vector):
    return [sum(a*b for a, b in zip(row, vector)) for row in matrix]


def mm(a, b):
    return [[sum(a[i][k]*b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def rotation(angles):
    # Same Bedrock-to-model signs as the finished rat example; Z, then Y, X.
    x, y, z = map(math.radians, (-angles[0], angles[1], -angles[2]))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mm(rx, mm(ry, rz))


def transforms(bones, pose):
    done = {}
    for bone in bones:
        channels = pose.get(bone['name'], {})
        r = rotation(channels.get('rotation', ZERO))
        scale = channels.get('scale', ONE)
        a = [[v*scale[j] for j, v in enumerate(row)] for row in r]
        pivot, offset = bone['pivot'], channels.get('position', ZERO)
        ap = mv(a, pivot)
        t = [pivot[i]-ap[i]+offset[i] for i in range(3)]
        pa, pt = done.get(bone.get('parent'), (IDENTITY, ZERO))
        done[bone['name']] = mm(pa, a), [v+w for v, w in zip(mv(pa, t), pt)]
    return done


def corners(cube):
    return itertools.product(*[(v, v+s) for v, s in zip(cube['origin'], cube['size'])])


def minimum(bones, pose, names=None):
    at = transforms(bones, pose)
    values = []
    for bone in bones:
        if names is not None and bone['name'] not in names:
            continue
        a, t = at[bone['name']]
        for cube in bone.get('cubes', []):
            values.extend(mv(a, p)[1]+t[1] for p in corners(cube))
    return min(values)


def authored_pose(clip, u, bones):
    pose = {}
    phase = 2*math.pi*u

    def turn(name, x=0, y=0, z=0):
        pose.setdefault(name, {})['rotation'] = [x, y, z]

    for side, sign in (('l', 1), ('r', -1)):
        turn(f'antenna_{side}', x=2*math.sin(phase),
             y=sign*4*math.sin(phase + .35))
    if clip == 'idle':
        pulse = 1 + .035*(1-math.cos(phase))
        pose['lantern'] = {'scale': [pulse, pulse, pulse]}
        turn('head', x=.6*math.sin(phase))
    elif clip == 'walk':
        turn('head', x=1.2*math.sin(2*phase))
        for side, sign in (('l', 1), ('r', -1)):
            for kind, tripod in (('front', 1), ('middle', -1), ('hind', 1)):
                # L front/hind + R middle alternate with the other tripod.
                stride = sign*tripod*math.sin(phase)
                lift = max(0, stride)
                turn(f'leg_{kind}_{side}', y=18*sign*stride, z=-sign*12*lift)
                turn(f'shin_{kind}_{side}', x=8*stride, z=sign*8*lift)
        # Bake the posed stance height, then validate serialized interpolation.
        pose['root'] = {'position': [0, -minimum(bones, pose), 0]}
    elif clip == 'fly':
        turn('body', x=-14)
        pose['root'] = {'position': [0, 3+.12*math.sin(phase), 0]}
        for side, sign in (('l', 1), ('r', -1)):
            turn(f'elytron_{side}', y=sign*48, z=-sign*28)
            # Four wingbeats per 0.25-second loop, sampled at 200 Hz.
            turn(f'wing_{side}', z=-sign*(12+65*math.sin(4*phase)))
            for kind in ('front', 'middle', 'hind'):
                turn(f'leg_{kind}_{side}', x=10, z=sign*48)
                turn(f'shin_{kind}_{side}', x=12+3*math.sin(phase), z=-sign*20)
    else:
        raise ValueError(clip)
    return pose


def animations(bones):
    output = {}
    for clip, duration in DURATIONS.items():
        steps = round(duration*200)
        frames = [authored_pose(clip, i/steps, bones) for i in range(steps)]
        frames.append(copy.deepcopy(frames[0]))
        tracks = {}
        for name in sorted({n for frame in frames for n in frame}):
            for channel in ('rotation', 'position', 'scale'):
                default = ONE if channel == 'scale' else ZERO
                values = [f.get(name, {}).get(channel, default) for f in frames]
                if any(v != default for v in values):
                    tracks.setdefault(name, {})[channel] = {
                        f'{i/200:.3f}': [round(x, 7) for x in v]
                        for i, v in enumerate(values)}
        output[f'animation.firefly.{clip}'] = {
            'loop': True, 'animation_length': duration, 'bones': tracks}
    return {'format_version': '1.8.0', 'animations': output}


def sampled_pose(clip, time):
    pose = {}
    for bone, channels in clip['bones'].items():
        for channel, keys in channels.items():
            times = sorted(map(float, keys))
            index = min(int(math.floor(time*200+1e-8)), len(times)-1)
            a, b = keys[f'{times[index]:.3f}'], keys[f'{times[min(index+1, len(times)-1)]:.3f}']
            f = max(0, min(1, time*200-index))
            pose.setdefault(bone, {})[channel] = [x+f*(y-x) for x, y in zip(a, b)]
    return pose


def validate(geo, materials, colours, variants, anim):
    assert geo['format_version'] == '1.12.0'
    assert anim['format_version'] == '1.8.0'
    model, = geo['minecraft:geometry']
    assert model['description'] == {
        'identifier': 'geometry.exile_core.firefly', 'texture_width': 64,
        'texture_height': 64, 'visible_bounds_width': 2,
        'visible_bounds_height': 1.5, 'visible_bounds_offset': [0, .5, 0]}
    bones = model['bones']
    by_name = {b['name']: b for b in bones}
    assert len(by_name) == len(bones)
    print('Required bone parents and pivots:')
    for name, parent in PARENTS.items():
        assert by_name[name].get('parent') == parent, name
        print(f'  {name}: {parent or "(none)"}, {by_name[name]["pivot"]}')
    assert by_name['root']['pivot'] == [0, 0, 0]
    count, area, seen, rest = 0, 0, set(), []
    for bone in bones:
        name = bone['name']
        assert set(bone) <= {'name', 'parent', 'pivot', 'cubes'}
        assert name == 'root' or bone['parent'] in seen
        assert len(bone['pivot']) == 3 and all(math.isfinite(x) for x in bone['pivot'])
        seen.add(name)
        for cube in bone.get('cubes', []):
            assert set(cube) == {'origin', 'size', 'uv'} and cube['uv'] == [0, 0]
            assert len(cube['size']) == len(cube['origin']) == 3
            assert all(type(s) is int and s >= 0 for s in cube['size'])
            if 0 in cube['size']:
                assert name in {'wing_l', 'wing_r'} and cube['size'] == [2, 0, 4]
            else:
                assert all(s > 0 for s in cube['size'])
            assert all(math.isfinite(v) for v in cube['origin'])
            assert cube['origin'][1] >= 0
            w, h, d = cube['size']
            area += 2*w*d+2*h*(w+d)
            count += 1
            rest.extend(corners(cube))
        if bone.get('cubes'):
            assert materials[name]['material'] in set(colours) | SHARED
        if name.endswith('_r'):
            twin = by_name[name[:-1]+'l']
            assert bone['pivot'] == [-twin['pivot'][0], *twin['pivot'][1:]]
            expected_parent = twin['parent'].removesuffix('_l')+'_r' if twin['parent'].endswith('_l') else twin['parent']
            assert bone['parent'] == expected_parent
            reflected = copy.deepcopy(twin.get('cubes', []))
            for cube in reflected:
                cube['origin'][0] = -cube['origin'][0]-cube['size'][0]
            # Decimal offsets can accumulate roundoff during reflection.
            for actual, expected in zip(bone.get('cubes', []), reflected):
                assert actual['size'] == expected['size'] and actual['uv'] == expected['uv']
                assert all(abs(a-b) < 1e-9 for a, b in zip(actual['origin'], expected['origin']))
            assert len(bone.get('cubes', [])) == len(reflected)
            assert materials.get(name) == materials.get(twin['name'])
    assert 8 <= count <= 45 and area <= 64*64
    assert {n for n, m in materials.items() if m.get('finish')} == {'lantern'}
    assert materials['lantern'] == {'material': 'firefly_lantern', 'finish': ['glow']}
    assert materials['wing_l']['material'] == materials['wing_r']['material'] == 'firefly_wing'
    print(f'PASS exact mirrored twins; {count} integer boxes; sheet total {area} texels')
    extent = [(min(p[i] for p in rest), max(p[i] for p in rest)) for i in range(3)]
    assert extent[1][0] == 0
    abdomen = [p for n in ('body', 'lantern') for c in by_name[n]['cubes'] for p in corners(c)]
    assert [max(p[i] for p in abdomen)-min(p[i] for p in abdomen) for i in range(3)] == [2, 2, 5]
    for side in ('l', 'r'):
        for kind in ('front', 'middle', 'hind'):
            assert by_name[f'shin_{kind}_{side}']['cubes'][0]['origin'][1] == 0
    print(f'PASS rest extents x/y/z {extent}; all six feet touch y=0; abdomen 2x2x5')
    with Image.open(HERE / 'firefly_raw.png') as im:
        pixels = set(im.convert('RGB').get_flattened_data())
    for name, ramp in colours.items():
        assert name.startswith('firefly_') and 3 <= len(ramp) <= 7
        rgb = [tuple(bytes.fromhex(c)) for c in ramp]
        assert all(len(c) == 6 and c == c.lower() for c in ramp)
        assert len(set(ramp)) == len(ramp) and all(c in pixels for c in rgb)
        assert rgb == sorted(rgb, key=luminance)
    assert variants == {'firefly': {'swap': {}}}
    for variant in variants.values():
        for source, target in variant['swap'].items():
            assert source in set(colours) | SHARED and target in set(colours) | SHARED
    print('PASS all custom ramp shades are exact concept pixels, darkest first; base variant')
    assert set(anim['animations']) == {f'animation.firefly.{c}' for c in DURATIONS}
    for full_name, clip in anim['animations'].items():
        name = full_name.rsplit('.', 1)[-1]
        duration = DURATIONS[name]
        assert clip['loop'] is True and clip['animation_length'] == duration
        for bone, channels in clip['bones'].items():
            assert bone in by_name
            for channel, keys in channels.items():
                assert channel in {'rotation', 'position', 'scale'}
                if channel == 'scale':
                    assert bone == 'lantern' and name == 'idle'
                times = sorted(map(float, keys))
                assert times[0] == 0 and times[-1] == duration
                assert all(0 < b-a <= .050001 for a, b in zip(times, times[1:]))
                assert keys[f'{times[0]:.3f}'] == keys[f'{times[-1]:.3f}']
                assert all(len(v) == 3 and all(math.isfinite(x) for x in v) for v in keys.values())
        # Required 50 ms samples, plus 2.5 ms checks between stored 5 ms keys.
        times = {min(i*.05, duration) for i in range(math.ceil(duration/.05)+1)}
        times |= {i/400 for i in range(round(duration*400)+1)}
        lows = [minimum(bones, sampled_pose(clip, t)) for t in sorted(times)]
        if name == 'fly':
            assert min(lows) > .5, (name, min(lows))
        else:
            assert -.5 <= min(lows) and max(lows) <= .5, (name, min(lows), max(lows))
        print(f'PASS {name}: lowest Y {min(lows):+.5f} .. {max(lows):+.5f}; '
              f'{len(times)} FK samples; closed loop')
    print('PASS all five brief checks. Draft only: no UV packing, painted texture or game acceptance.')


def main():
    geo, materials = geometry()
    colours = ramps()
    variants = {'firefly': {'swap': {}}}
    anim = animations(geo['minecraft:geometry'][0]['bones'])
    outputs = {'firefly.geo.json': geo, 'firefly.materials.json': materials,
               'firefly.ramps.json': colours, 'firefly.variants.json': variants,
               'firefly.animation.json': anim}
    for name, data in outputs.items():
        (HERE / name).write_text(json.dumps(data, indent=2)+'\n', encoding='utf-8')
    validate(*(json.loads((HERE / name).read_text()) for name in outputs))


if __name__ == '__main__':
    main()
