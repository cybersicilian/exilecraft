#!/usr/bin/env python3
"""The Archon shape draft, based on archon_raw.png and 22-archon.md / Model.

Run: python3 archon_build.py. Writes only the three requested JSON files.
Plan / done criteria:
1. Build layered box anatomy, coat, reliquary, fifteen lamps and upright fork.
2. Check hooks, half-pixel boxes, mirrored limbs, materials and sheet budget.
3. Check transformed rest/open extents, grounding and the closed idle loop.

Decisions: the model brief's exact hooks and measurements govern discrepancies
with the painted reference and older design document. Arms are authored hanging
straight; the fork grip meets the front of the right glove at y9. The fork's
haft sits 3px forward of the wrist hook, clearing the right Count lamps; the
stepped yoke carries the tines a further 2px forward to clear the hood.
Glass is authored
open and folded by the required wing rest rotations. The right pane is offset
one pixel in Z, so its non-mirrored glass/frame children deliberately do not use
right_* names or claim a mirrored skin. Frames sit inside the 42px open span.
Large coat faces are interrupted by stepped lapels, hems and a real back slit.
The chest zero is four luminous strokes surrounding a dark inset, not a slab.
This is a shape draft: UV packing, painting and game acceptance are downstream.
No Gradle, git, handoff-file edits, installation or other file writes.
"""
from __future__ import annotations

import copy
import json
from pathlib import Path
import sys

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from geo_rig import bone, geometry  # noqa: E402
from geo_preview import extent, keyframe, transforms  # noqa: E402
from glove import Glove, fit  # noqa: E402
import numpy as np  # noqa: E402

GLOVE = Glove(thick=3.0, length=3.0, breadth=4.0, finger=1.0, gap=0.0, joints=(2.5, 2.5))
HOOKS = {
    'root': (None, [0, 0, 0]), 'body': ('root', [0, 20, 0]),
    'coat_tail': ('body', [0, 20, 3]), 'panel': ('body', [0, 30, -3.5]),
    'panel_digit': ('panel', [0, 30, -4.5]),
    'head': ('body', [0, 36, 0]), 'visor': ('head', [0, 40, -3.5]),
    'fork': ('right_hand', [-8, 9, 0]),
    'fork_tines': ('fork', [-8, 41, -5]),
    'shell': ('body', [0, 28, 4]),
    'left_wing': ('shell', [9, 46, 6]),
    'right_wing': ('shell', [-9, 46, 6]),
    'count_frame': ('shell', [0, 40, 2]),
}
for side, x in [('left', 3), ('right', -3)]:
    HOOKS[f'{side}_leg'] = ('root', [x, 20, 0])
    HOOKS[f'{side}_shin'] = (f'{side}_leg', [x, 10, 0])
    ax = 8 if side == 'left' else -8
    HOOKS[f'{side}_arm'] = ('body', [ax, 35, 0])
    HOOKS[f'{side}_forearm'] = (f'{side}_arm', [ax, 22, 0])
    HOOKS[f'{side}_hand'] = (f'{side}_forearm', [ax, 11, 0])
LAMP_CENTRES = ([[13, y, .5] for y in (42, 46, 50, 54, 58)]
                + [[x, 62, .5] for x in (8, 4, 0, -4, -8)]
                + [[-13, y, .5] for y in (58, 54, 50, 46, 42)])
for i, centre in enumerate(LAMP_CENTRES):
    HOOKS[f'lamp_{i}'] = ('count_frame', centre)
RAMPS = set('coat_black coat_lining brass enamel chrome glass rime resonance collier_leather'.split())
FINISHES = set('seams stitching rivets frost glow chipped'.split())


def box(x, y, z, w, h, d):
    return {'origin': [x, y, z], 'size': [w, h, d], 'uv': [0, 0]}


def mirrored(cubes):
    out = copy.deepcopy(cubes)
    for cube in out:
        cube['origin'][0] = -cube['origin'][0] - cube['size'][0]
    return out


class Rig:
    def __init__(self):
        self.bones = []
        self.materials = {}

    def add(self, name, cubes=(), material=None, finish=(), parent=None,
            pivot=None, rotation=None, cracks=None, same=None):
        parent, pivot = HOOKS.get(name, (parent, pivot))
        assert pivot is not None, name
        self.bones.append(bone(name, parent, pivot, list(cubes), rotation))
        if material:
            entry = {'material': material, 'finish': list(finish)}
            if cracks:
                entry['cracks'] = cracks
            if same:
                entry['same'] = same
            self.materials[name] = entry

    def pair(self, stem, cubes, material, finish=(), parent='body',
             pivot=(0, 20, 0), cracks=None):
        for side in ('left', 'right'):
            p = list(pivot)
            if side == 'right':
                p[0] *= -1
            self.add(f'{side}_{stem}', cubes if side == 'left' else mirrored(cubes),
                     material, finish, parent.replace('{side}', side), p,
                     cracks=cracks, same=f'left_{stem}' if side == 'right' else None)


def build():
    r = Rig()
    r.add('root')
    # Upper and lower leg cubes meet exactly at the knee, without spanning it.
    r.pair('leg', [box(.5, 10, -2.5, 5, 10, 5)], 'coat_black', ('seams',),
           parent='root', cracks='wound')
    r.pair('shin', [box(.5, 0, -2.5, 5, 10, 5)], 'coat_black', ('seams',),
           parent='{side}_leg', cracks='wound')
    r.pair('boot', [box(0, 0, -3.5, 6, 1, 7), box(.5, 1, -3, 5, 3, 6),
                    box(0, 1, -3.5, 6, 1.5, 2), box(.5, 3, -2.5, 5, 2, 5)],
           'collier_leather', ('seams', 'stitching'), '{side}_shin', [3, 4, 0])
    r.pair('boot_buckles', [box(1, y, -3.5, 3, .5, .5) for y in (2.5, 4)],
           'brass', (), '{side}_shin', [3, 4, 0])
    r.pair('knee_fold', [box(.5, 10, -3, 5, 1, .5)], 'coat_black', ('seams',),
           '{side}_leg', [3, 10, 0], 'wound')

    r.add('body', [box(-6, 20, -3, 12, 16, 6)], 'coat_black', ('seams',), cracks='wound')
    r.add('waistcoat', [box(-4, 23, -3.5, 8, 11, .5),
                        box(-3, 21, -3.5, 6, 2, .5)],
          'coat_lining', ('seams', 'stitching'), 'body', [0, 28, -3], cracks='wound')
    r.pair('lapel', [box(3.5, 31, -4, 2, 4, 1), box(2.5, 28, -4, 2, 3, 1),
                     box(1.5, 26, -4, 2, 2, 1)],
           'coat_black', ('seams', 'stitching'), pivot=[4, 34, -3], cracks='wound')
    r.add('coat_tail', [box(-6, 6, 3, 5.5, 14, 1), box(.5, 6, 3, 5.5, 14, 1),
                        box(-6, 8, -3, 1, 12, 6), box(5, 8, -3, 1, 12, 6),
                        box(-6, 6, -3.5, 3.5, 14, 1), box(2.5, 6, -3.5, 3.5, 14, 1)],
          'coat_black', ('seams', 'stitching'), cracks='wound')
    r.add('tail_lining', [box(-4.5, 7, -2.5, 2, 12, .5), box(2.5, 7, -2.5, 2, 12, .5),
                          box(-5.5, 6, 2.5, 5, 13, .5), box(.5, 6, 2.5, 5, 13, .5)],
          'coat_lining', ('seams',), 'coat_tail', [0, 20, 3], cracks='wound')
    r.pair('tail_folds', [box(5.5, 7, -2, 1, 12, 2), box(5.5, 6, 2, 1, 13, 2),
                          box(3.5, 5.5, -4, 2.5, 1, 1.5)],
           'coat_black', ('seams',), 'coat_tail', [5, 20, 3], 'wound')
    r.pair('pocket', [box(3, 18.5, -4.5, 3, 2, 1)], 'coat_black', ('stitching',),
           'coat_tail', [4, 20, -3], 'wound')
    r.add('coat_buttons', [box(x, y, -4, 1, 1, .5)
                           for x in (-4.5, 3.5) for y in (9, 13, 17)],
          'brass', (), 'coat_tail', [0, 20, 3])
    r.add('belt', [box(-6.5, 21, -3.5, 13, 2, 7)], 'collier_leather', ('stitching',),
          'body', [0, 22, 0])
    r.add('belt_buckle', [box(-1.5, 21, -4, 3, .5, .5), box(-1.5, 22.5, -4, 3, .5, .5),
                          box(-1.5, 21.5, -4, .5, 1, .5), box(1, 21.5, -4, .5, 1, .5),
                          box(-.5, 21.5, -4.5, 2, .5, .5)],
          'brass', (), 'belt', [0, 22, -3.5])
    r.pair('harness', [box(4.5, 23, -4.5, 1, 12, .5), box(4.5, 23, 3, 1, 12, .5)],
           'collier_leather', ('stitching',), pivot=[5, 35, 0])
    r.pair('harness_fittings', [box(4, y, -5, 2, 1, .5) for y in (25, 33)],
           'brass', ('rivets',), pivot=[5, 35, 0])
    r.add('panel', [box(-3, 28, -4.5, 6, 4, 1)], 'brass', ('rivets',))
    r.add('panel_inset', [box(-2.5, 28.5, -5, 5, 3, .5)], 'coat_black', (),
          'panel', [0, 30, -4.5])
    r.add('panel_digit', [box(-2, 29, -5.5, 4, .5, .5),
                          box(-2, 30.5, -5.5, 4, .5, .5),
                          box(-2, 29.5, -5.5, .5, 1, .5),
                          box(1.5, 29.5, -5.5, .5, 1, .5)],
          'resonance', ('glow',))
    r.add('collar', [box(-5, 34, -4, 10, 3, 2), box(-5, 34, 2, 10, 3, 2),
                     box(-5, 34, -2, 2, 3, 4), box(3, 34, -2, 2, 3, 4)]
          + [box(x, 37, -4, 1, h, 1) for x, h in [(-4, 1), (-2, .5), (1, 1), (3, .5)]],
          'rime', ('frost',), 'body', [0, 36, 0])
    r.add('head', [box(-3.5, 36, -3.5, 7, 8, 7), box(-4, 36, 1, 8, 6, 3),
                   box(-4, 42, -4, 8, 1.5, 1), box(-3.5, 38, -4, 1, 4, .5),
                   box(2.5, 38, -4, 1, 4, .5), box(-3, 43.5, -3, 6, .5, 6)],
          'coat_black', ('seams', 'stitching'), cracks='wound')
    r.add('breather', [box(-2.5, 36.5, -5.5, 5, 3, 2)], 'brass', ('rivets',),
          'head', [0, 38, -4])
    r.add('breather_grille', [box(x, 37, -6, .5, 2, .5) for x in (-1.5, -.5, .5, 1.5)],
          'coat_black', (), 'breather', [0, 38, -5.5])
    r.add('visor', [box(-2.5, 39.5, -4.5, 5, 2, 1)], 'resonance', ('glow',))
    r.pair('arm', [box(6, 22, -2, 4, 13, 4), box(5.5, 32, -2.5, 5, 3, 5),
                   box(6, 30, -2.5, 4, 1, .5)],
           'coat_black', ('seams', 'stitching'), cracks='wound')
    r.pair('forearm', [box(6, 11, -2, 4, 11, 4), box(5.5, 11, -2.5, 5, 3, 5)],
           'coat_black', ('seams',), '{side}_arm', cracks='wound')
    r.pair('cuff_lining', [box(5.5, 10.5, -2.5, 5, .5, 5)], 'coat_lining',
           ('stitching',), '{side}_forearm', [8, 11, 0], 'wound')
    r.pair('cuff_clasp', [box(6, 12, -3, 4, 1, .5)], 'brass', ('rivets',),
           '{side}_forearm', [8, 12, 0])
    r.pair('hand', [box(6, 7, -2, 4, 4, 4), box(5.5, 8, -1.5, .5, 2, 2)]
           + [box(x, 8, -2.5, 1, 1.5, .5) for x in (6, 7.5, 9)],
           'coat_black', ('seams',), '{side}_forearm', cracks='wound')

    r.add('shell', [box(-7, 28, 4, 14, 34, 3), box(-8, 26, 3, 16, 3, 6),
                    box(-9, 62, 2.5, 18, 2, 7), box(-8, 64, 3, 16, 1, 6),
                    box(-7, 26, 2.5, 14, 1, .5), box(-6, 29, 7, 12, 32, .5)],
          'enamel', ('chipped',), cracks='glass')
    r.pair('shell_rail', [box(7, 28, 3.5, 2, 34, 4), box(6.5, 29, 7.5, 1, 32, .5),
                          box(6.5, 26.5, 2, 2.5, 2, 7), box(7, 62, 2, 2, 1, 8)],
           'chrome', ('rivets',), 'shell', [8, 28, 5], 'glass')
    r.pair('rail_rivets', [box(7.5, y, 7.5, 1, 1, .5) for y in (30, 40, 50, 60)],
           'brass', (), 'shell', [8, 28, 5], 'glass')
    # Wing hooks are empty hinges: non-mirrored children preserve the Z stagger.
    for side, sign, z in [('left', 1, 6), ('right', -1, 7)]:
        wing = f'{side}_wing'
        x = 9 if sign == 1 else -21
        r.add(wing, rotation=[0, -90 * sign, 0])
        r.add(f'wing_glass_{side}', [box(x, 30, z, 12, 32, 1)], 'glass', ('frost',),
              wing, [9 * sign, 46, 6], cracks='glass')
        r.add(f'wing_frame_{side}', [box(x, 30, z - .5, 1, 32, 2),
                                    box(x + 11, 30, z - .5, 1, 32, 2),
                                    box(x + 1, 30, z - .5, 10, 1, 2),
                                    box(x + 1, 61, z - .5, 10, 1, 2),
                                    box(x + 1, 45.5, z - .5, 10, 1, 2)],
              'chrome', ('rivets',), wing, [9 * sign, 46, 6], cracks='glass')
        r.add(f'wing_hinges_{side}', [box(8.5 if sign == 1 else -9.5, y, z - 1, 1, 2, 3)
                                     for y in (33, 56)],
              'brass', ('rivets',), wing, [9 * sign, 46, 6], cracks='glass')
    # What a wing leaves on the shell when it cracks off (#3112): its hinges and the two ends of the hinge-side post,
    # snapped short, with a jag of the cross rails. Beside the wing, not under it, so it stays when the wing hides;
    # shown only once the wing is broken (BossWear). The right is the left mirrored (a texel off the right pane's
    # own stagger in Z), so the two share one skin.
    stub = [box(9, 31, 5.5, 1, 6, 2), box(9, 54, 5.5, 1, 6, 2), box(10, 32, 5.5, 1.5, 1, 2),
            box(10, 57, 5.5, 1, 1, 2), box(8.5, 33, 5, 1, 2, 3), box(8.5, 56, 5, 1, 2, 3)]
    r.add('left_wing_stump', stub, 'chrome', ('rivets', 'chipped'), 'shell', [9, 46, 6], rotation=[0, -90, 0])
    r.add('right_wing_stump', mirrored(stub), 'chrome', ('rivets', 'chipped'), 'shell', [-9, 46, 6],
          rotation=[0, 90, 0], same='left_wing_stump')
    r.add('count_frame', [box(12, 40, 1, 2, 22, 2), box(-14, 40, 1, 2, 22, 2),
                          box(-14, 62, 1, 28, 2, 2),
                          box(8, 40, 1, 4, 2, 2), box(-12, 40, 1, 4, 2, 2)],
          'chrome', ('rivets',), cracks='glass')
    r.add('frame_fittings', [box(x, y, .5, 3, 1, 3)
                             for x in (-14.5, 11.5) for y in (40, 61)],
          'brass', ('rivets',), 'count_frame', [0, 40, 2], cracks='glass')
    for i, (x, y, z) in enumerate(LAMP_CENTRES):
        r.add(f'lamp_{i}', [box(x - 1.5, y - 1.5, z - 1.5, 3, 3, 3)],
              'resonance', ('glow',), cracks='glass', same='lamp_0' if i else None)
        r.add(f'lamp_mount_{i}', [box(x - 1.5, y - 2.5, z - 1.5, 3, 1, 3)],
              'brass', ('rivets',), f'lamp_{i}', [x, y, z], cracks='glass',
              same='lamp_mount_0' if i else None)

    r.add('fork', [box(-9, 13, -1, 2, 25, 2)], 'chrome', ('chipped',))
    r.add('fork_pommel', [box(-10, 0, -2, 4, 4, 4), box(-9.5, 4, -1.5, 3, 1, 3)],
          'brass', ('rivets',), 'fork', [-8, 2, 0])
    # The grip is the shaft's own thickness, bound in the coat's lining, so his fingers close round it.
    r.add('fork_grip', [box(-9, 5, -1, 2, 8, 2)], 'coat_lining', ('stitching',), 'fork', [-8, 9, 0])
    r.add('fork_grip_caps', [box(-10, y, -2, 4, 1, 4) for y in (4, 13)],
          'brass', (), 'fork', [-8, 9, 0])
    r.add('fork_yoke', [box(-13, 38, -1.5, 10, 3, 3), box(-11, 36, -1.5, 6, 2, 3),
                        box(-12.5, 41, -1.5, 3, 1, 3), box(-6.5, 41, -1.5, 3, 1, 3)],
          'chrome', ('rivets',), 'fork', [-8, 38, 0])
    r.add('fork_tines', [box(-13, 41, -1, 2, 22, 2), box(-5, 41, -1, 2, 22, 2)],
          'chrome', ('chipped',))
    r.add('fork_edges', [box(-11.5, 42, -1.5, .5, 21, .5),
                          box(-5, 42, -1.5, .5, 21, .5)],
          'resonance', ('glow',), 'fork_tines', [-8, 41, 0])
    for b in r.bones:
        if b['name'] == 'fork' or b['name'].startswith('fork_'):
            for cb in b.get('cubes', []):
                cb['origin'][2] -= 3
            if b['name'] not in ('fork', 'fork_tines'):
                b['pivot'][2] -= 3
            if b['name'] in ('fork_tines', 'fork_edges'):
                for cb in b.get('cubes', []):
                    cb['origin'][2] -= 2
                if b['name'] == 'fork_edges':
                    b['pivot'][2] -= 2
            if b['name'] == 'fork_yoke':
                for cb in b['cubes'][2:]:
                    cb['origin'][2] -= 2
    # Jointed gloves in place of the block hands (Ian, 2026-12-16): the right closed on the Long Fork, the left the
    # hand that counts (boss_hands.py). In the fork grip's leather, so the fingers read against the black coat.
    for palm, side in (('left_hand', 1), ('right_hand', -1)):
        r.materials[palm] = {**r.materials[palm], 'material': 'collier_leather'}
        fit(r.bones, r.materials, palm, side, GLOVE)
    return geometry('archon', r.bones, 7, 6, 2.5), r.materials


def idle():
    def channel(values):
        return {str(t): v for t, v in values}

    bones = {
        'body': {'position': channel([(0, [0, 0, 0]), (1.5, [0, .3, 0]), (3, [0, 0, 0])])},
        'left_wing': {'rotation': channel([(0, [0, 0, 0]), (1.5, [0, 2, 0]), (3, [0, 0, 0])])},
        'right_wing': {'rotation': channel([(0, [0, 0, 0]), (1.5, [0, -2, 0]), (3, [0, 0, 0])])},
        'fork_tines': {'rotation': channel([(0, [0, 0, 0]), (.75, [0, 0, 1]),
                                            (1.5, [0, 0, 0]), (2.25, [0, 0, -1]), (3, [0, 0, 0])])},
    }
    for i in range(15):
        start = round(.1 + i * .18, 3)
        bones[f'lamp_{i}'] = {'scale': channel([(0, [1, 1, 1]), (start, [1, 1, 1]),
                                                (round(start + .06, 3), [1.05] * 3),
                                                (round(start + .12, 3), [1, 1, 1]), (3, [1, 1, 1])])}
    return {'format_version': '1.8.0', 'animations': {'animation.archon.idle': {
        'loop': True, 'animation_length': 3.0, 'bones': bones}}}


def validate(geo, materials, animation):
    model = geo['minecraft:geometry'][0]
    by_name = {b['name']: b for b in model['bones']}
    assert len(by_name) == len(model['bones']), 'duplicate bones'
    for name, (parent, pivot) in HOOKS.items():
        assert name in by_name, name
        b = by_name[name]
        assert b.get('parent') == parent and b['pivot'] == pivot, name
    print(f'PASS required hooks: {len(HOOKS)}, exact parents and pivots')
    total = 0
    count = 0
    pairs = 0
    for name, b in by_name.items():
        if 'parent' in b:
            assert b['parent'] in by_name, name
        if name.startswith('right_') and b.get('cubes'):
            twin = 'left_' + name[6:]
            assert b['cubes'] == mirrored(by_name[twin]['cubes']), name
            assert materials[name]['same'] == twin, name
            pairs += 1
        if b.get('cubes'):
            assert name in materials, name
        for cb in b.get('cubes', []):
            assert set(cb) == {'origin', 'size', 'uv'}, name
            assert cb['uv'] == [0, 0]
            assert all(v > 0 and v * 2 == int(v * 2) for v in cb['size']), name
            assert all(v * 2 == int(v * 2) for v in cb['origin']), name
            w, h, d = cb['size']
            if 'same' not in materials[name]:
                total += 2 * w * d + 2 * h * (w + d)
            count += 1
    for name, entry in materials.items():
        assert name in by_name and entry['material'] in RAMPS, name
        assert set(entry['finish']) <= FINISHES, name
        assert entry.get('cracks') in (None, 'wound', 'glass'), name
        if 'same' in entry:
            source = entry['same']
            assert source != name and source in by_name, name
            assert 'same' not in materials[source], name
            assert [c['size'] for c in by_name[name]['cubes']] == [c['size'] for c in by_name[source]['cubes']], name
            assert {k: v for k, v in entry.items() if k != 'same'} == materials[source], name
    assert 150 <= count <= 260, count
    assert total < 30000, total
    print(f'PASS mirrored right/left cube bones: {pairs}')
    print(f'PASS sheet area: {total:g} / 30000 model-pixel faces (shared skins free)')
    print(f'PASS cube count: {count} (required 150-260)')
    low, high = extent(model, {})
    assert abs(low) < 1e-7 and abs(high - 65) < 1e-7, (low, high)
    for side in ('left', 'right'):
        boot_only = {'bones': [b if b['name'] == f'{side}_boot' else
                              {k: v for k, v in b.items() if k != 'cubes'} for b in model['bones']]}
        assert abs(extent(boot_only, {})[0]) < 1e-7, side
    hood_top = max(cb['origin'][1] + cb['size'][1] for cb in by_name['head']['cubes'])
    assert hood_top == 44
    print(f'PASS posed rest extent: y {low:g}..{high:g}; hood {hood_top:g}; both soles at 0')
    # Compute transformed wing width, not just the raw authored bounds.
    def wing_bounds(pose):
        mats = transforms(model, pose)
        points = []
        for name, b in by_name.items():
            if not name.startswith('wing_'):
                continue
            for cb in b.get('cubes', []):
                (x, y, z), (w, h, d) = cb['origin'], cb['size']
                points.extend((mats[name] @ np.array([xx, yy, zz, 1]))[:3]
                              for xx in (x, x + w) for yy in (y, y + h) for zz in (z, z + d))
        points = np.asarray(points)
        return points.min(axis=0), points.max(axis=0)
    opened = {'left_wing': {'rotation': [0, 90, 0]}, 'right_wing': {'rotation': [0, -90, 0]}}
    lo, hi = wing_bounds(opened)
    assert abs(hi[0] - lo[0] - 42) < 1e-7, (lo, hi)
    lo, hi = wing_bounds({})
    assert lo[2] >= 5.5 - 1e-7, (lo, hi)
    print(f'PASS wings: open width 42; folded glass/frame behind shell (z {lo[2]:g}..{hi[2]:g})')
    for cb in by_name['fork_tines']['cubes']:
        for name in ('head', 'visor', 'breather', 'count_frame', *[f'lamp_{i}' for i in range(15)]):
            for other in by_name[name].get('cubes', []):
                overlaps = all(min(o + s, p + d) > max(o, p)
                               for o, s, p, d in zip(cb['origin'], cb['size'], other['origin'], other['size']))
                assert not overlaps, f'fork tine intersects {name}'
    print('PASS upright fork: tines clear hood, visor, breather, all Count lamps and frame')
    clip = animation['animations']['animation.archon.idle']
    assert clip['loop'] is True and clip['animation_length'] == 3.0
    for name, channels in clip['bones'].items():
        assert name in by_name
        for c in channels.values():
            assert min(map(float, c)) == 0 and max(map(float, c)) == 3
            assert keyframe(c, 0) == keyframe(c, 3), name
    for step in range(61):
        t = step / 20
        pose = {name: {ch: keyframe(keys, t) for ch, keys in channels.items() if ch != 'scale'}
                for name, channels in clip['bones'].items()}
        assert abs(extent(model, pose)[0]) < 1e-7, t
    assert len([n for n in by_name if n.startswith('lamp_') and n[5:].isdigit()]) == 15
    print('PASS idle: closed 3s loop; 15 sequential lamp pulses; 61 grounded pose samples')


def main():
    geo, materials = build()
    animation = idle()
    validate(geo, materials, animation)
    for filename, value in [('archon.geo.json', geo), ('archon.materials.json', materials),
                            ('archon.animation.json', animation)]:
        (HERE / filename).write_text(json.dumps(value, indent=2) + '\n')
        print(f'wrote {filename}')


if __name__ == '__main__':
    main()
