#!/usr/bin/env python3
"""Rebuild the caterpillar draft. Run python3 caterpillar_build.py.
Concept: caterpillar_raw.png. Seven lobes including head, tiny paired limbs,
yellow side stripe and alternating dark side marks. No painting or UV packing.
Only the five caterpillar JSON deliverables are written.
"""
from __future__ import annotations
import copy
import itertools
import json
import math
from pathlib import Path
from collections import Counter
from PIL import Image

HERE = Path(__file__).resolve().parent
ZERO = [0., 0., 0.]
IDENTITY = [[1., 0., 0.], [0., 1., 0.], [0., 0., 1.]]
SHARED = {'ink', 'bone', 'horn', 'fur_tint'}
PARENTS = {'root': None, 'head': 'root', **{f'segment_{i}': 'root' for i in range(1, 7)}}


def box(origin, size):
    return {'origin': list(origin), 'size': list(size), 'uv': [0, 0]}


def geometry():
    bones, materials = [], {}
    def bone(name, parent, pivot, cubes=(), ramp='caterpillar_green'):
        b = {'name': name, 'pivot': list(pivot)}
        if parent: b['parent'] = parent
        if cubes:
            b['cubes'] = list(cubes)
            materials[name] = {'material': ramp}
        bones.append(b)
    def pair(stem, parent, pivot, cubes, ramp):
        for side in ('l', 'r'):
            p, cs = list(pivot), copy.deepcopy(cubes)
            if side == 'r':
                p[0] *= -1
                for c in cs: c['origin'][0] = -c['origin'][0] - c['size'][0]
            bone(f'{stem}_{side}', parent, p, cs, ramp)
    bone('root', None, [0, 0, 0])
    bone('head', 'root', [0, 2, -3], [box([-1.5, 1, -4], [3, 2, 2]), box([-1, 3, -3.5], [2, 1, 1])])
    pair('eye', 'head', [1, 2, -4], [box([.5, 2, -5], [1, 1, 1])], 'ink')
    pair('feeler', 'head', [1, 3, -3], [box([.5, 3.5, -3.5], [1, 1, 1])], 'caterpillar_dark')
    for i in range(1, 7):
        z = i - 3
        name = f'segment_{i}'
        cubes = [box([-1, 1, z], [2, 2, 1])]
        if i in (2, 3, 4): cubes.append(box([-.5, 3, z], [1, 1, 1]))
        bone(name, 'root', [0, 2, z+.5], cubes)
        pair(f'stripe_{i}', name, [1, 2, z+.5], [box([1, 1.5, z], [1, 1, 1])], 'caterpillar_yellow')
        if i in (1, 3, 5):
            pair(f'dot_{i}', name, [1.5, 2, z+.5], [box([1.1, 1.5, z], [1, 1, 1])], 'ink')
        if i != 3:
            pair(f'leg_{i}', name, [.75, 1, z+.5], [box([.25, 0, z], [1, 1, 1])], 'caterpillar_cream' if i > 2 else 'caterpillar_dark')
    pair('leg_front', 'head', [.75, 1, -3], [box([.25, 0, -3.5], [1, 1, 1])], 'caterpillar_dark')
    desc = {'identifier':'geometry.exile_core.caterpillar', 'texture_width':64, 'texture_height':64, 'visible_bounds_width':2, 'visible_bounds_height':1.5, 'visible_bounds_offset':[0,.5,0]}
    return {'format_version':'1.12.0','minecraft:geometry':[{'description':desc,'bones':bones}]}, materials


def ramps():
    # Choose actual frequent sheet pixels in hue bands, then spread selections
    # across observed brightness. No invented hex colours enter the ramps.
    with Image.open(HERE / 'caterpillar_raw.png') as im:
        assert im.size == (1536, 1024)
        counts = Counter(im.convert('RGB').get_flattened_data())
    bands = {
        'green': lambda r,g,b: g > 1.3*r and g > 2*b and 70 < g < 230,
        'yellow': lambda r,g,b: r > 140 and g > 130 and b < 90 and .8 < r/g < 1.4,
        'cream': lambda r,g,b: r > 130 and g > 110 and 50 < b < 180 and r > g > b,
        'dark': lambda r,g,b: 15 < g < 100 and g > r and g > b*1.3,
    }
    result = {}
    for name, predicate in bands.items():
        candidates = [rgb for rgb, count in counts.items() if count >= 8 and predicate(*rgb)]
        candidates.sort(key=lambda c: sum(c))
        assert len(candidates) >= 5
        colors = [candidates[round((len(candidates)-1)*q)] for q in (.08,.3,.5,.7,.92)]
        result['caterpillar_'+name] = [''.join(f'{v:02x}' for v in rgb) for rgb in colors]
        assert all(tuple(bytes.fromhex(c)) in counts for c in result['caterpillar_'+name])
    return result


def add(a, b):
    return [x + y for x, y in zip(a, b)]


def mv(m, v):
    return [sum(a * b for a, b in zip(row, v)) for row in m]


def mm(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def rotation(angles):
    # Bedrock file axes as drawn by GeckoLib: X/Z signs reverse in model space.
    # Apply Z, then Y, then X to a column vector. All authored local rotations
    # use only one axis, so the runtime's equivalent Euler convention agrees.
    x, y, z = [math.radians(v) for v in (-angles[0], angles[1], -angles[2])]
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mm(rx, mm(ry, rz))


def transforms(bones, pose):
    done = {}
    for b in bones:
        r = rotation(pose.get(b["name"], {}).get("rotation", ZERO))
        p = b["pivot"]
        rp = mv(r, p)
        t = add([p[i] - rp[i] for i in range(3)], pose.get(b["name"], {}).get("position", ZERO))
        pr, pt = done.get(b.get("parent"), (IDENTITY, ZERO))
        done[b["name"]] = mm(pr, r), add(mv(pr, t), pt)
    return done


def corners(cube):
    return itertools.product(*[(v, v + s) for v, s in zip(cube["origin"], cube["size"])])


def minimum(bones, pose, names=None):
    at = transforms(bones, pose)
    low = math.inf
    for b in bones:
        if names is not None and b["name"] not in names:
            continue
        r, t = at[b["name"]]
        for c in b.get("cubes", []):
            # An affine box reaches its minimum Y at one of its eight corners.
            low = min(low, *(sum(a * v for a, v in zip(r[1], p)) + t[1] for p in corners(c)))
    return low



def animations():
    clips = {}
    for clip, duration in [('crawl', .8), ('idle', 3.)]:
        tracks = {}
        steps = round(duration / .05)
        for index, name in enumerate(['head'] + [f'segment_{i}' for i in range(1, 7)]):
            positions, rotations = {}, {}
            for k in range(steps + 1):
                u = (k % steps) / steps
                phase = 2 * math.pi * (u + index / 7)
                if clip == 'crawl':
                    # Increasing phase offsets make the crest travel tail -> head.
                    lift = .24 * max(0, math.sin(phase))**2
                    reach = .18 * math.cos(phase)
                    rotation_value = [2 * math.sin(phase), 0, 0]
                    position_value = [0, lift, reach]
                else:
                    position_value = [0, .07 * (1-math.cos(phase)), 0]
                    rotation_value = [1.5*math.sin(phase), 2*math.sin(2*math.pi*u) if index == 0 else 0, 0]
                key = f'{k*.05:.2f}'
                positions[key] = [round(v, 7) for v in position_value]
                rotations[key] = [round(v, 7) for v in rotation_value]
            tracks[name] = {'position': positions, 'rotation': rotations}
        clips['animation.caterpillar.'+clip] = {'loop':True,'animation_length':duration,'bones':tracks}
    return {'format_version':'1.8.0','animations':clips}


def pose_at(clip, t):
    pose = {}
    for name, channels in clip['bones'].items():
        pose[name] = {}
        for channel, keys in channels.items():
            times = sorted(float(k) for k in keys)
            a = max(v for v in times if v <= t+1e-8)
            b = min((v for v in times if v >= t-1e-8), default=a)
            f = (t-a)/(b-a) if b > a else 0
            pose[name][channel] = [x+(y-x)*f for x,y in zip(keys[f'{a:.2f}'],keys[f'{b:.2f}'])]
    return pose


def validate(geo, materials, colors, variants, anim):
    bones = geo['minecraft:geometry'][0]['bones']
    by_name = {b['name']: b for b in bones}
    assert len(by_name) == len(bones)
    for name, parent in PARENTS.items():
        assert by_name[name].get('parent') == parent
        print('PASS required bone:', name, parent, by_name[name]['pivot'])
    count, area, points = 0, 0, []
    seen = set()
    for b in bones:
        assert set(b) <= {'name','parent','pivot','cubes'}
        assert b.get('parent') is None or b['parent'] in seen
        seen.add(b['name'])
        for c in b.get('cubes', []):
            assert set(c) == {'origin','size','uv'} and c['uv'] == [0,0]
            assert all(type(v) is int and v > 0 for v in c['size'])
            assert c['origin'][1] >= 0
            count += 1
            w,h,d = c['size']; area += 2*w*d+2*h*(w+d)
            points.extend(corners(c))
        if b.get('cubes'): assert materials[b['name']]['material'] in set(colors)|SHARED
        if b['name'].endswith('_r'):
            twin = by_name[b['name'][:-1]+'l']
            assert b['pivot'] == [-twin['pivot'][0], *twin['pivot'][1:]]
            assert b['parent'] == twin['parent']
            reflected = copy.deepcopy(twin['cubes'])
            for c in reflected: c['origin'][0] = -c['origin'][0]-c['size'][0]
            assert b['cubes'] == reflected
    assert 8 <= count <= 45 and area <= 4096
    extent = [(min(p[i] for p in points),max(p[i] for p in points)) for i in range(3)]
    assert extent[1][0] == 0
    print(f'PASS mirrored whole boxes: {count}; sheet total: {area}; extent x/y/z: {extent}')
    for name, ramp in colors.items():
        assert name.startswith('caterpillar_') and 3 <= len(ramp) <= 7
        assert list(map(lambda s: sum(bytes.fromhex(s)), ramp)) == sorted(sum(bytes.fromhex(s)) for s in ramp)
    assert variants == {'caterpillar': {'swap': {}}}
    for variant in variants.values():
        for a,b in variant['swap'].items(): assert a in set(colors)|SHARED and b in set(colors)|SHARED
    assert set(anim['animations']) == {'animation.caterpillar.crawl','animation.caterpillar.idle'}
    for name, clip in anim['animations'].items():
        assert clip['loop'] is True
        for bone, channels in clip['bones'].items():
            assert bone in by_name
            for keys in channels.values():
                times = sorted(float(t) for t in keys)
                assert times[0] == 0 and times[-1] == clip['animation_length']
                assert all(b-a <= .050001 for a,b in zip(times,times[1:]))
                assert keys['0.00'] == keys[f"{clip['animation_length']:.2f}"]
        lows = [minimum(bones, pose_at(clip, k*.025)) for k in range(round(clip['animation_length']/.025)+1)]
        assert all(-.5 <= y <= .5 for y in lows), (name,min(lows),max(lows))
        print(f'PASS {name}: {len(lows)} FK samples, lowest Y {min(lows):+.4f} .. {max(lows):+.4f}; closed loop')
    print('PASS sampled concept ramps, materials and variants; all six checks.')


def main():
    geo, materials = geometry()
    outputs = {'geo':geo, 'materials':materials, 'ramps':ramps(), 'variants':{'caterpillar':{'swap':{}}}, 'animation':animations()}
    for suffix, data in outputs.items():
        path = HERE / f'caterpillar.{suffix}.json'
        path.write_text(json.dumps(data, indent=2)+'\n')
    validate(*(json.loads((HERE/f'caterpillar.{s}.json').read_text()) for s in outputs))


if __name__ == '__main__':
    main()
