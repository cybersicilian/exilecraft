#!/usr/bin/env python3
"""Build the starfish draft; run python3 starfish_build.py (requires Pillow).

Done: 8--45 whole-pixel boxes, five radial arms, sheet-sampled ramps,
four variants and a four-second closed idle with validated ground contact.
Plan: stepped grid silhouette, separate distal hinges, sample concept colours,
write/reload five JSON files, check geometry and serialized animation with FK.
Only the five starfish JSON outputs are written. No painting or game build.
The concept's five rays and raised bumpy centre are reduced to nine pixels.
Grid steps approximate the prescribed 72-degree directions without rotated
rest cubes. A stationary centre grounds the sequential positive tip curls.
"""
from __future__ import annotations
import copy
import itertools
import json
import math
import colorsys
from collections import Counter
from pathlib import Path
from PIL import Image

HERE = Path(__file__).resolve().parent
ZERO = [0., 0., 0.]
IDENTITY = [[1., 0., 0.], [0., 1., 0.], [0., 0., 1.]]
SHARED = {'ink', 'bone', 'horn', 'fur_tint'}


def geometry():
    bones = [{'name': 'root', 'pivot': [0, 0, 0]}]
    materials = {}
    def bone(name, parent, pivot, cubes, ramp='starfish_skin'):
        b = {'name': name, 'parent': parent, 'pivot': pivot}
        if cubes:
            b['cubes'] = [{'origin': o, 'size': s, 'uv': [0, 0]} for o, s in cubes]
            materials[name] = {'material': ramp}
        bones.append(b)
    bone('centre', 'root', [0, 0, 0], [([-1.5, 0, -1.5], [3, 1, 3]),
                                        ([-1, 1, -1], [2, 1, 2])])
    for i in range(5):
        a = math.radians(i * 72)
        dx, dz = math.sin(a), -math.cos(a)
        # All min corners are on the half-pixel grid; cube sizes stay integral.
        def point(radius):
            return [round(dx * radius), round(dz * radius)]
        x, z = point(1.5)
        tx, tz = point(2.7)
        ex, ez = point(4)
        name = f'arm_{i+1}'
        bone(name, 'centre', [dx, .5, dz], [([x-1, 0, z-1], [2, 1, 2])])
        bone(f'{name}_tip', name, [x, .5, z], [
            ([tx-1, 0, tz-1], [2, 1, 2]), ([ex-.5, 0, ez-.5], [1, 1, 1])])
        bone(f'{name}_bump', name, [x, 1, z], [([x-.5, 1, z-.5], [1, 1, 1])], 'starfish_bumps')
    desc = {'identifier': 'geometry.exile_core.starfish', 'texture_width': 64,
            'texture_height': 64, 'visible_bounds_width': 2,
            'visible_bounds_height': 1.5, 'visible_bounds_offset': [0, .5, 0]}
    return {'format_version': '1.12.0', 'minecraft:geometry': [{'description': desc, 'bones': bones}]}, materials


def sheet_ramps():
    with Image.open(HERE / 'starfish_raw.png') as im:
        assert im.size == (1536, 1024), im.size
        counts = Counter(im.convert('RGB').getdata())
    groups = {k: [] for k in ('orange', 'red', 'blue', 'purple')}
    for rgb, count in counts.items():
        h, s, v = colorsys.rgb_to_hsv(*(x / 255 for x in rgb))
        if count < 3 or s < .35 or v < .18 or (rgb[0] > 220 and rgb[2] > 220 and rgb[1] < 60):
            continue
        hue = h * 360
        key = ('orange' if 15 <= hue <= 65 else 'red' if hue < 15 or hue >= 350
               else 'blue' if 200 <= hue < 265 else 'purple' if 265 <= hue < 315 else None)
        if key:
            groups[key].append((rgb, count))
    ramps = {}
    for key, candidates in groups.items():
        assert len(candidates) >= 5, f'Concept lacks {key} pixels'
        # Frequent original pixels, spread across observed luminance; no mixing.
        candidates = sorted(candidates, key=lambda p: p[1], reverse=True)[:400]
        candidates.sort(key=lambda p: sum(a*b for a,b in zip(p[0], (.2126,.7152,.0722))))
        selected = [candidates[round((len(candidates)-1)*q/4)][0] for q in range(5)]
        ramps['starfish_' + ('skin' if key == 'orange' else key)] = ['%02x%02x%02x' % c for c in selected]
    ramps['starfish_bumps'] = ramps['starfish_skin'][-3:]
    return ramps


def animations():
    tracks = {}
    for i in range(5):
        a = math.radians(i*72)
        keys = {}
        for frame in range(81):
            u = frame / 80
            # One quiet curl per arm in sequence; flat rest at both endpoints.
            phase = (u - i*.14) / .30
            curl = 5 * math.sin(math.pi*phase)**2 if 0 < phase < 1 else 0
            keys[f'{frame*.05:.2f}'] = [round(-curl*math.cos(a), 7), 0,
                                        round(-curl*math.sin(a), 7)]
        tracks[f'arm_{i+1}_tip'] = {'rotation': keys}
    return {'format_version': '1.8.0', 'animations': {'animation.starfish.idle': {
        'loop': True, 'animation_length': 4, 'bones': tracks}}}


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



def validate(geo, materials, ramps, variants, anim):
    bones = geo['minecraft:geometry'][0]['bones']
    by_name = {b['name']: b for b in bones}
    required = {'root': None, 'centre': 'root', **{f'arm_{i}': 'centre' for i in range(1, 6)}}
    for name, parent in required.items():
        assert by_name[name].get('parent') == parent
        print(f'PASS bone {name}: parent={parent}, pivot={by_name[name]["pivot"]}')
    points, count, area = [], 0, 0
    seen = set()
    for b in bones:
        assert b['name'] not in seen
        assert b.get('parent') is None or b['parent'] in seen
        seen.add(b['name'])
        assert set(b) <= {'name', 'parent', 'pivot', 'cubes'}
        if b['name'].endswith('_r'):
            twin = by_name[b['name'][:-1]+'l']
            assert b['pivot'] == [-twin['pivot'][0], *twin['pivot'][1:]]
            cs = copy.deepcopy(twin.get('cubes', []))
            for c in cs:
                c['origin'][0] = -c['origin'][0]-c['size'][0]
            assert cs == b.get('cubes', [])
        for c in b.get('cubes', []):
            assert set(c) == {'origin', 'size', 'uv'} and c['uv'] == [0, 0]
            assert all(type(s) is int and s > 0 for s in c['size'])
            assert materials[b['name']]['material'] in ramps
            w, h, d = c['size']
            area += 2*w*d+2*h*(w+d)
            count += 1
            points.extend(corners(c))
    assert 8 <= count <= 45 and area <= 4096
    extent = [(min(p[i] for p in points), max(p[i] for p in points)) for i in range(3)]
    assert extent[1] == (0, 2)
    print(f'PASS whole boxes and symmetry: {count} cubes; sheet total {area}; rest x/y/z {extent}')
    with Image.open(HERE/'starfish_raw.png') as im:
        pixels = set(im.convert('RGB').getdata())
    for name, ramp in ramps.items():
        assert name.startswith('starfish_') and 3 <= len(ramp) <= 7
        lum = []
        for colour in ramp:
            rgb = tuple(bytes.fromhex(colour))
            assert len(rgb) == 3 and rgb in pixels
            lum.append(sum(a*b for a,b in zip(rgb, (.2126,.7152,.0722))))
        assert lum == sorted(lum)
    assert set(variants) == {'orange', 'red', 'blue', 'purple'}
    assert variants['orange'] == {'swap': {}}
    for v in variants.values():
        for source, target in v['swap'].items():
            assert source in ramps.keys() | SHARED and target in ramps.keys() | SHARED
    print('PASS four variants and all ramp shades sampled from concept pixels')
    assert set(anim['animations']) == {'animation.starfish.idle'}
    clip = anim['animations']['animation.starfish.idle']
    assert clip['loop'] is True and clip['animation_length'] == 4
    for name, channels in clip['bones'].items():
        assert name in by_name
        for channel, keys in channels.items():
            assert channel in {'rotation', 'position'}
            assert len(keys) == 81 and keys['0.00'] == keys['4.00']
    lows = []
    # Check required samples plus interpolation subframes using saved keys.
    for frame in range(401):
        t = frame*.01
        idx = min(int(t/.05+1e-8), 80)
        blend = max(0, min(1, t/.05-idx))
        pose = {}
        for name, channels in clip['bones'].items():
            pose[name] = {}
            for channel, keys in channels.items():
                a, b = keys[f'{idx*.05:.2f}'], keys[f'{min(idx+1,80)*.05:.2f}']
                pose[name][channel] = [x+(y-x)*blend for x,y in zip(a,b)]
        low = minimum(bones, pose)
        assert -.5 <= low <= .5, (t, low)
        lows.append(low)
    print(f'PASS idle: 401 FK samples; lowest Y {min(lows):+.4f} .. {max(lows):+.4f}; closed loop')
    print('PASS all checks. Draft only; no painted texture or game acceptance.')


def main():
    geo, materials = geometry()
    ramps = sheet_ramps()
    variants = {'orange': {'swap': {}}}
    for colour in ('red', 'blue', 'purple'):
        variants[colour] = {'swap': {'starfish_skin': f'starfish_{colour}',
                                    'starfish_bumps': f'starfish_{colour}'}}
    outputs = {'geo': geo, 'materials': materials, 'ramps': ramps,
               'variants': variants, 'animation': animations()}
    for suffix, data in outputs.items():
        (HERE/f'starfish.{suffix}.json').write_text(json.dumps(data, indent=2)+'\n')
    loaded = [json.loads((HERE/f'starfish.{s}.json').read_text()) for s in outputs]
    validate(*loaded)


if __name__ == '__main__':
    main()
