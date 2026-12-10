#!/usr/bin/env python3
"""Dread Queen / court rider shape drafts, following dread_queen_raw.png.

Run: python3 dread_queen_build.py
Writes exactly the two geometry files, shared materials, and shared idle clips.
No texture painting, UV packing, game installation, Gradle, or git operations.

Done criteria / plan (all checked before writing):
1. Reconstruct the sheet's three-tier gown, high collar, spired throne and rider.
2. Verify exact hooks, half-pixel boxes, mirrors, material inheritance and budgets.
3. Check transformed rest corners and both closed idle loops, including grounding.

Decisions: the brief's exact hooks and measurements govern the shape. A 36-pixel
blade cannot hang vertically from y24 without entering the floor; its sword bone
has a -70 degree rest pitch, bringing the point forward and above the floor.
The cloth and crossbar turn 90 degrees together to present the standard broadside
to the horse's profile. All geometry is authored in zero-rotation joint space.
The standing queen and throne remain separate root branches for future seating.
This is a SHAPE draft: UVs remain [0,0] for the pack's repack/paint stage.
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
from geo_preview import extent, keyframe  # noqa: E402

QHOOKS = {
    'root': (None, [0, 0, 0]), 'throne': ('root', [0, 0, 14]),
    'body': ('root', [0, 34, 0]), 'gown': ('body', [0, 34, 0]),
    'gown_mid': ('gown', [0, 23, 0]), 'gown_hem': ('gown_mid', [0, 11, 0]),
    'train': ('gown_hem', [0, 2, 9]), 'neck': ('body', [0, 52, 0]),
    'head': ('neck', [0, 54, 0]), 'crown': ('head', [0, 61, 0]),
    'eyes': ('head', [0, 56, -3.5]),
    'arm_l': ('body', [7, 50, 0]), 'forearm_l': ('arm_l', [7, 38, 0]),
    'hand_l': ('forearm_l', [7, 27, 0]), 'staff': ('hand_l', [7, 24, 0]),
    'skull': ('staff', [15, 65, -9]),
    'arm_r': ('body', [-7, 50, 0]), 'forearm_r': ('arm_r', [-7, 38, 0]),
    'hand_r': ('forearm_r', [-7, 27, 0]), 'sword': ('hand_r', [-7, 24, 0]),
}
RHOOKS = {
    'root': (None, [0, 0, 0]), 'rider_horse': ('root', [0, 22, 0]),
    'rider_neck': ('rider_horse', [0, 26, -14]),
    'rider_head': ('rider_neck', [0, 34, -22]),
    'rider_eyes': ('rider_head', [0, 36, -26]),
    'rider_tail': ('rider_horse', [0, 25, 16]),
    'rider_knight': ('rider_horse', [0, 30, 2]),
    'rider_arm_r': ('rider_knight', [-6, 45, 2]),
    'rider_arm_l': ('rider_knight', [6, 45, 2]),
    'rider_pole': ('rider_arm_r', [-7, 40, -4]),
    'rider_cloth': ('rider_pole', [-7, 96, -4]),
}
for end, z in [('f', -12), ('b', 12)]:
    for side, x in [('l', 4), ('r', -4)]:
        leg, shin = f'rider_leg_{end}{side}', f'rider_shin_{end}{side}'
        RHOOKS[leg] = ('rider_horse', [x, 16, z])
        RHOOKS[shin] = (leg, [x, 8, z])
RAMPS = set('dread_stone pallor soot_cloth iron blackened_iron steel bone resonance soot_rag hide leather court_crimson gold wood ink'.split())
FINISHES = set('seams stitching soot rivets chipped cracks glow'.split())


def box(x, y, z, w, h, d):
    return {'origin': [x, y, z], 'size': [w, h, d], 'uv': [0, 0]}


def mirrored(cubes):
    out = copy.deepcopy(cubes)
    for cb in out:
        cb['origin'][0] = -cb['origin'][0] - cb['size'][0]
        if 'pivot' in cb:
            cb['pivot'][0] *= -1
        if 'rotation' in cb:
            cb['rotation'][1] *= -1
            cb['rotation'][2] *= -1
    return out


class Rig:
    def __init__(self, hooks, materials):
        self.hooks, self.materials, self.bones = hooks, materials, []

    def add(self, name, cubes=(), material=None, finish=(), parent=None, pivot=None,
            rotation=None, wound=False):
        parent, pivot = self.hooks.get(name, (parent, pivot))
        assert pivot is not None, name
        self.bones.append(bone(name, parent, pivot, list(cubes), rotation))
        if material:
            entry = {'material': material, 'finish': list(finish)}
            if wound:
                entry['cracks'] = 'wound'
            assert name not in self.materials, name
            self.materials[name] = entry

    def pair(self, stem, cubes, material, finish=(), parent='body', pivot=(0, 0, 0), wound=False):
        for side in ('l', 'r'):
            par = parent.replace('{s}', side)
            joint = list(pivot)
            if side == 'r':
                joint[0] *= -1
            self.add(f'{stem}_{side}', cubes if side == 'l' else mirrored(cubes),
                     material, finish, par, joint, wound=wound)


def queen(materials):
    r = Rig(QHOOKS, materials)
    r.add('root')
    # Two broad steps; inset risers and bevel strips interrupt the large surfaces.
    r.add('throne', [box(-22, 0, -4, 44, 3, 36), box(-20, 3, 0, 40, 3, 30),
                    box(-11, 6, 7, 22, 12, 21), box(-12, 18, 2, 24, 3, 25),
                    box(-10, 21, 5, 20, 1, 19), box(-14, 20, 25, 28, 37, 5),
                    box(-11, 57, 25, 22, 14, 5), box(-7, 71, 25, 14, 9, 5)],
          'dread_stone', ('cracks', 'chipped'))
    r.add('throne_moulding', [box(-21, 2, -4.5, 42, 1, 1), box(-19, 5, -.5, 38, 1, 1),
                            box(-12, 17, 2, 24, 1, 26), box(-12.5, 20, 1.5, 25, 1, 26),
                            box(-13, 29, 24, 26, 2, 1), box(-12, 53, 24, 24, 2, 1),
                            box(-10, 69, 24, 20, 2, 1), box(-6, 78, 24, 12, 2, 1)],
          parent='throne', pivot=[0, 18, 14])
    # Recesses between structural piers remain actual empty space above the back.
    r.add('throne_back_carving', [box(-8, 32, 24, 16, 19, 1), box(-6, 55, 24, 12, 12, 1),
                                box(-4, 71, 24, 8, 6, 1), box(-1, 34, 22.5, 2, 15, 1.5),
                                box(-5, 44, 23, 10, 2, 1), box(-4, 46, 23, 2, 3, 1),
                                box(2, 46, 23, 2, 3, 1)],
          parent='throne', pivot=[0, 50, 25])
    arms = [box(10, 6, 3, 6, 18, 22), box(9.5, 23, 2, 7, 4, 24),
            box(10, 27, 5, 6, 1, 19), box(10, 7, 2, 6, 2, 1),
            box(10.5, 10, 1.5, 5, 10, 1), box(10, 24, 0, 6, 3, 5)]
    for x in (10, 12.5, 15):
        arms += [box(x, 24, -1, 1.5, 3, 3), box(x, 21, -2, 1.5, 3, 2)]
    r.pair('throne_arm', arms, 'dread_stone', ('cracks', 'chipped'), 'throne', (12, 18, 14))
    spire = [box(12, 25, 24, 6, 43, 7), box(12.5, 68, 24.5, 5, 9, 6),
             box(13, 77, 25, 4, 4, 5), box(14, 81, 26, 2, 3, 3),
             box(11.5, 56, 23.5, 7, 2, 8), box(12, 67, 24, 6, 2, 7),
             box(12.5, 76, 24.5, 5, 1, 6)]
    r.pair('throne_spire', spire, 'dread_stone', ('cracks', 'chipped'), 'throne', (15, 25, 27))
    r.add('throne_middle_spire', [box(-5, 78, 25, 10, 6, 5), box(-4, 84, 25, 8, 5, 5),
                                box(-3, 89, 25.5, 6, 3, 4), box(-2, 92, 26, 4, 2, 3),
                                box(-1, 94, 26.5, 2, 2, 2), box(-4.5, 83, 24.5, 9, 1, 6)],
          parent='throne', pivot=[0, 78, 27])
    r.pair('throne_banner_bar', [box(17, 68, 25, 6, 1.5, 1.5), box(22, 67.5, 24.5, 2, 2.5, 2.5)],
           'iron', ('rivets',), 'throne', (18, 69, 26))
    curtain = [box(18, 45, 25.5, 4.5, 22, .5), box(18, 41, 25.5, 1, 4, .5),
               box(19.5, 43, 25.5, 1.5, 2, .5), box(21.5, 40, 25.5, 1, 5, .5)]
    r.pair('throne_banner', curtain, 'soot_rag', ('stitching', 'soot'), 'throne', (20, 67, 26))

    # A narrow torso, shoulder planes and the metallic corset create the waist.
    r.add('body', [box(-4, 34, -3.5, 8, 6, 7), box(-5, 40, -3.5, 10, 7, 7),
                   box(-6, 47, -3.5, 12, 4, 7), box(-3, 50, -3, 6, 2, 6),
                   box(-4.5, 43, -4, 4, 4, 1), box(.5, 43, -4, 4, 4, 1)],
          'soot_cloth', ('seams', 'stitching'))
    cinch = [box(-4.5, 34, -4, 9, 2, 8), box(-4, 36, -4, 8, 1, 8),
             box(-1, 34, -4.5, 2, 3, 1)]
    for x in (-3.5, -1.5, 1, 3):
        cinch.append(box(x, 37, -4, .5, 5, .5))
    r.add('cinch', cinch, 'iron', ('rivets',), 'body', [0, 34, 0])
    collar = [box(-5, 51, 2.5, 10, 3, 1.5), box(-6, 54, 3, 12, 2, 1),
              box(-7, 56, 3.5, 14, 2, 1), box(-8, 58, 4, 16, 2, 1)]
    for s in (-1, 1):
        for i in range(3):
            x = 4 + i if s > 0 else -6 - i
            collar.append(box(x, 51 + 2*i, -.5 + i, 2, 2, 4))
    r.add('collar', collar, 'soot_cloth', ('seams',), 'body', [0, 51, 2])
    for name, low, high, hw, hd in [('gown', 22, 36, 8, 6),
                                    ('gown_mid', 10, 24, 10, 7.5),
                                    ('gown_hem', 0, 12, 12, 9)]:
        # Stepped tapered core, vertical pleats and a projecting hem on each tier.
        h = high - low
        cubes = [box(-hw, low, -hd, 2*hw, 3, 2*hd),
                 box(-hw+1, low+3, -hd+1, 2*hw-2, h-6, 2*hd-2),
                 box(-hw+2, high-3, -hd+2, 2*hw-4, 3, 2*hd-4)]
        for x in (-hw+1, -2, hw-3):
            cubes += [box(x, low+1, -hd-.5, 2, h-3, 1),
                      box(x, low+1, hd-.5, 2, h-3, 1)]
        cubes += [box(-hw-.5, low, -hd, 2*hw+1, 1, 1),
                  box(-hw-.5, low, hd-1, 2*hw+1, 1, 1)]
        r.add(name, cubes, 'soot_cloth', ('seams', 'stitching', 'soot'))
    train = [box(-10, 0, 8, 20, 3, 7), box(-9, 0, 15, 18, 2.5, 6),
             box(-7, 0, 21, 14, 2, 5), box(-4, 0, 26, 8, 1, 3),
             box(-6, 2.5, 10, 2, .5, 9), box(4, 2.5, 10, 2, .5, 9),
             box(-1, 2, 18, 2, 1, 7)]
    r.add('train', train, 'soot_cloth', ('seams', 'stitching', 'soot'))
    r.add('neck', [box(-1.5, 50, -1.5, 3, 4, 3)], 'pallor')
    r.add('head', [box(-2.5, 54, -3, 5, 4, 5), box(-2, 52, -3, 4, 2, 4),
                   box(-1, 51.5, -3.5, 2, 1, 2), box(-3, 55, -3.5, 2, 1, 1),
                   box(1, 55, -3.5, 2, 1, 1), box(-.5, 54, -4, 1, 2.5, 1),
                   box(-2.5, 57, -3.5, 2, 1, 1), box(.5, 57, -3.5, 2, 1, 1)], 'pallor')
    r.add('eyes', [box(-2, 56, -4, 1.5, 1, .5), box(.5, 56, -4, 1.5, 1, .5)],
          'resonance', ('glow',))
    r.add('mouth', [box(-1, 53, -3.5, 2, .5, .5)], 'ink', parent='head', pivot=[0, 54, 0])
    r.add('hair', [box(-3, 52, .5, 6, 6, 2), box(-3.5, 49, -1.5, 1, 8, 3),
                   box(2.5, 50, -1.5, 1, 7, 3), box(-2.5, 47, 1.5, 5, 5, 1)],
          'pallor', ('seams',), 'head', [0, 57, 1])
    crown = [box(-3.5, 58.5, -3.5, 7, 1.5, 7), box(-4, 59.5, -4, 8, .5, 1)]
    tips = []
    for x, h in [(-3, 2), (-1.5, 3), (0, 4), (1.5, 2.5), (3, 1.5)]:
        crown += [box(x-.5, 60, -3.5, 1, h-.5, 1)]
        tips.append(box(x-.5, 59.5+h, -3.5, 1, .5, 1))
    for x in (-3, 3):
        crown += [box(x-.5, 60, 1.5, 1, 2, 1)]
        tips.append(box(x-.5, 62, 1.5, 1, .5, 1))
    r.add('crown', crown, 'iron', ('chipped',))
    r.add('crown_points', tips, 'resonance', ('glow',), 'crown', [0, 61, 0])
    r.pair('arm', [box(5.5, 38, -2, 3, 12, 4), box(5, 47, -2.5, 4.5, 3, 5),
                   box(5.5, 44, -2.5, 4, 2, 5)], 'soot_cloth', ('seams', 'stitching'))
    r.pair('arm_slit', [box(6.5, 39, -2.5, 1, 7, .5)], 'pallor', parent='arm_{s}',
           pivot=(7, 44, 0), wound=True)
    r.pair('forearm', [box(5.5, 29, -1.5, 1, 9, 3), box(8, 28, -1.5, 1, 10, 3),
                       box(5.5, 27, .5, 3.5, 9, 1.5), box(5, 26, .5, 4.5, 2, 2),
                       box(5, 27, -2, 1, 2, 3), box(8.5, 27, -2, 1, 2, 3)],
           'soot_cloth', ('seams', 'stitching'), 'arm_{s}')
    r.pair('forearm_slit', [box(6.5, 28, -1.5, 1.5, 9, 2)], 'pallor',
           parent='forearm_{s}', pivot=(7, 33, 0), wound=True)
    hands = [box(5.5, 23, -2, 3, 4, 3)]
    hands += [box(5.5+i, 19.5+(i % 2)*.5, -2.5, .5, 4, 1) for i in range(3)]
    hands.append(box(8, 23, -3.5, 1, 2, 2))
    r.pair('hand', hands, 'pallor', parent='forearm_{s}')
    r.add('staff', [box(10.5, 0, -9.5, 1.5, 66, 1.5), box(10, 64.5, -10, 6.5, 1.5, 2.5),
                    box(10, 1, -10, 2.5, 1.5, 2.5), box(7.5, 24, -9, 3.5, 1.5, 7.5)] +
                   [box(10, y, -10, 2.5, 1, 2.5) for y in (12, 24, 37, 50, 60)],
          'iron', ('rivets',))
    chain = []
    for y in (61, 63):
        chain += [box(14.5, y, -9.5, .5, 2, 1.5), box(15.5, y, -9.5, .5, 2, 1.5)]
    r.add('skull', chain, 'iron')
    skull = [box(12.5, 56, -11, 5.5, 3, 4), box(13, 55, -11, 4.5, 1, 3),
             box(12.5, 59, -11, 5.5, 1, 4), box(12.5, 57, -11.5, 1, 2, .5),
             box(17, 57, -11.5, 1, 2, .5), box(14.5, 57, -11.5, 1, 1.5, .5)]
    skull += [box(x, 54, -11, .5, 1, 1) for x in (13, 14, 15, 16, 17)]
    r.add('skull_bone', skull, 'bone', ('chipped',), 'skull', [15, 58, -9])
    r.add('skull_sockets', [box(13.5, 57.5, -11.5, 1, 1, .5), box(15.5, 57.5, -11.5, 1.5, 1, .5)],
          'resonance', ('glow',), 'skull', [15, 58, -9])
    r.add('sword', [box(-7.5, 22, -.5, 1, 7, 1)], 'leather', ('seams',), rotation=[-70, 0, 0])
    r.add('sword_blade', [box(-7.5, -14, -.5, 1, 36, .5), box(-7.5, -12, -.5, 1.5, 34, .5),
                         box(-7.5, 20, -.5, 1.5, 2, 1)], 'steel', ('chipped',), 'sword', [-7, 22, 0])
    r.add('sword_fittings', [box(-10.5, 22, -1, 7, 1, 2), box(-10.5, 21, -1, 1, 2, 2),
                            box(-4.5, 21, -1, 1, 2, 2), box(-8, 29, -1, 2, 2, 2)],
          'iron', ('rivets',), 'sword', [-7, 24, 0])
    return geometry('dread_queen', r.bones, 7, 8, 3.5)


def rider(materials):
    r = Rig(RHOOKS, materials)
    r.add('root')
    r.add('rider_horse', [box(-5, 16, -13, 10, 10, 26), box(-6, 19, -10, 12, 8, 20),
                         box(-5.5, 18, -16, 11, 8, 7), box(-5.5, 17, 10, 11, 10, 6),
                         box(-4, 15, -8, 8, 3, 16)], 'hide', ('soot',), wound=True)
    ribs = [box(5, 17+i%2, z, 1, 7-i%2, 1) for i, z in enumerate((-8, -4, 0, 4, 8))]
    r.pair('rider_ribs', ribs, 'hide', ('soot',), 'rider_horse', (5, 22, 0), wound=True)
    flanks = [box(5.5, 22, -13, 1.5, 5, 10), box(5.5, 21, 3, 1.5, 6, 11),
              box(6, 21, -12, 1.5, 1, 9), box(6, 20, 4, 1.5, 1, 9),
              box(6, 18, -11, 1, 3, 3), box(6, 18, 5, 1, 2, 3)]
    r.pair('rider_barding_flank', flanks, 'blackened_iron', ('rivets', 'chipped'), 'rider_horse', (6, 25, 0))
    r.add('rider_chest_barding', [box(-4, 22, -17, 8, 5, 1.5), box(-3, 19, -17.5, 6, 4, 1.5),
                                box(-2, 17, -17, 4, 3, 1), box(-5, 25, -16.5, 10, 2, 1.5)],
          'blackened_iron', ('rivets', 'chipped'), 'rider_horse', [0, 25, -16])
    r.add('rider_saddle', [box(-5, 27, -4, 10, 2, 12), box(-4, 29, -2, 8, 1, 8),
                         box(-5, 29, -4, 10, 2, 2), box(-5, 29, 6, 10, 3, 2),
                         box(-6.5, 16, 1, 1, 12, 2), box(5.5, 16, 1, 1, 12, 2)],
          'leather', ('seams', 'stitching'), 'rider_horse', [0, 28, 2])
    r.pair('rider_stirrup', [box(5.5, 15, -1, 3, 1, 5), box(7.5, 16, -1, 1, 3, 5)],
           'blackened_iron', ('rivets',), 'rider_horse', (7, 17, 1))
    r.add('rider_neck', [box(-4, 25, -19, 8, 5, 9), box(-3.5, 29, -22, 7, 5, 8),
                        box(-3, 33, -25, 6, 5, 7)], 'hide', ('soot',), wound=True)
    r.add('rider_neck_plates', [box(-4.5, 26, -20, 9, 2, 6), box(-4, 30, -23, 8, 2, 6),
                               box(-3.5, 34, -26, 7, 2, 5)], 'blackened_iron', ('rivets', 'chipped'),
          'rider_neck', [0, 30, -19])
    r.add('rider_mane', [box(-1, 26+i*2, -12-i*2, 2, 3, 3) for i in range(6)],
          'soot_rag', ('soot',), 'rider_neck', [0, 34, -19])
    r.add('rider_head', [box(-3.5, 32, -30, 7, 8, 8), box(-3, 30, -36, 6, 6, 8),
                        box(-2.5, 29, -36.5, 5, 2, 6)], 'hide', ('soot',))
    r.add('rider_chanfron', [box(-4, 37, -30.5, 8, 3, 8), box(-3.5, 34, -33, 7, 3, 5),
                            box(-3, 32, -35.5, 6, 2, 4), box(-1, 32, -36, 2, 7, 1),
                            box(-3.5, 30, -36.5, 1, 2, 2), box(2.5, 30, -36.5, 1, 2, 2)],
          'blackened_iron', ('rivets', 'chipped'), 'rider_head', [0, 37, -27])
    r.add('rider_eyes', [box(-4, 35.5, -28, .5, 1.5, 2), box(3.5, 35.5, -28, .5, 1.5, 2)],
          'resonance', ('glow',))
    r.pair('rider_ear', [box(1.5, 39, -24, 1.5, 4, 2), box(2, 43, -24, 1, 1, 1.5)],
           'hide', parent='rider_head', pivot=(2, 39, -23))
    r.add('rider_reins', [box(-4, 32, -34, 8, 1, 1), box(-4.5, 32, -33, .5, 1, 17),
                        box(4, 32, -33, .5, 1, 17), box(-4.5, 33, -16, .5, 3, 13),
                        box(4, 33, -16, .5, 3, 13)], 'leather', ('seams',), 'rider_neck', [0, 32, -22])
    # Exact paired leg origins and joint hooks; separate shins plant four hooves.
    for end, z in [('f', -12), ('b', 12)]:
        for side, x in [('l', 4), ('r', -4)]:
            leg, shin = f'rider_leg_{end}{side}', f'rider_shin_{end}{side}'
            upper = [box(x-1.5, 9, z-1.5, 3, 8, 3), box(x-2, 14, z-2, 4, 3, 4),
                     box(x-1, 8, z-2, 2, 2, 4)]
            lower = [box(x-1, 2, z-1, 2, 6, 2), box(x-1.5, 5, z-1.5, 3, 2, 3),
                     box(x-2, 0, z-3, 4, 2, 5), box(x-2, 2, z-2, 4, 1, 3)]
            r.add(leg, upper, 'hide', ('soot',), wound=True)
            r.add(shin, lower, 'hide', ('soot',), wound=True)
    r.add('rider_tail', [box(-1.5, 23, 16, 3, 3, 4), box(-1.5, 17, 18, 3, 7, 3),
                        box(-1, 10, 19, 2, 8, 3), box(-1, 8, 20, 2, 3, 2)], 'hide', ('soot',))
    r.add('rider_knight', [box(-4, 30, -1, 8, 5, 7), box(-4, 35, -1.5, 8, 7, 7),
                          box(-5, 42, -1.5, 10, 4, 7), box(-3, 46, -.5, 6, 2, 5),
                          box(-4, 38, -2, 8, 1, 1), box(-3.5, 35, -2, 7, 2, 1)],
          'blackened_iron', ('rivets', 'chipped'))
    r.add('rider_helm', [box(-3.5, 48, -2, 7, 7, 7), box(-4, 48, -2.5, 8, 1, 8),
                        box(-3, 55, -1.5, 6, 1, 6), box(-.5, 49, -3, 1, 5, 1),
                        box(-3.5, 52.5, -3, 7, 1, 1), box(-1, 56, 0, 2, 2, 4)],
          'blackened_iron', ('rivets', 'chipped'), 'rider_knight', [0, 50, 2])
    r.add('rider_visor', [box(-2.5, 51.5, -3, 2, .5, .5), box(.5, 51.5, -3, 2, .5, .5)],
          'resonance', ('glow',), 'rider_helm', [0, 52, -2])
    r.add('rider_cape', [box(-5, 43, 5.5, 10, 3, 2), box(-5.5, 38, 6.5, 11, 5, 1),
                        box(-5, 32, 7.5, 10, 6, 1), box(-4.5, 27, 8.5, 9, 5, 1),
                        box(-4.5, 23, 9.5, 2, 4, 1), box(-1, 24, 9.5, 2, 3, 1),
                        box(3, 21, 9.5, 1.5, 6, 1)],
          'soot_rag', ('stitching', 'soot'), 'rider_knight', [0, 45, 6])
    r.pair('rider_mail_leg', [box(4, 25, -.5, 3, 7, 6), box(5, 18, 0, 2.5, 7, 4),
                            box(5, 16, -2, 3, 3, 6), box(4, 25, -1, 3.5, 2, 6.5)],
           'blackened_iron', ('rivets', 'chipped'), 'rider_knight', (4, 30, 2))
    arms = [box(5, 40, 0, 3, 5, 4), box(4.5, 44, -1, 4, 3, 6),
            box(5, 43, -1.5, 4, 1, 6.5), box(5.5, 38, -4, 2.5, 3, 6),
            box(5.5, 38, -5, 3, 3, 2)]
    r.pair('rider_arm', arms, 'blackened_iron', ('rivets', 'chipped'), 'rider_knight')
    r.add('rider_pole', [box(-8, 22, -5, 2, 80, 2)], 'wood', ('seams',))
    r.add('rider_pole_rings', [box(-8.5, y, -5.5, 3, 1, 3) for y in (23, 40, 60, 80, 95, 101)],
          'iron', ('rivets',), 'rider_pole', [-7, 40, -4])
    r.add('rider_finial', [box(-8.5, 102, -5.5, 3, 1, 3), box(-7.5, 103, -4.5, 1, 1, 1)],
          'gold', parent='rider_pole', pivot=[-7, 102, -4])
    r.add('rider_crossbar', [box(-14, 95.5, -4.5, 14, 1, 1), box(-14.5, 95, -5, 1.5, 2, 2),
                           box(-1, 95, -5, 1.5, 2, 2)],
          'gold', ('rivets',), 'rider_pole', [-7, 96, -4], rotation=[0, 90, 0])
    # A true open V at the hem, without hidden cloth filling the swallow-tail gap.
    cloth = [box(-13, 80, -4, 12, 15, .5), box(-13, 77, -4, 4, 3, .5),
             box(-5, 77, -4, 4, 3, .5), box(-13, 74, -4, 2.5, 3, .5),
             box(-3.5, 74, -4, 2.5, 3, .5), box(-13, 73, -4, 1, 1, .5),
             box(-2, 73, -4, 1, 1, .5)]
    r.add('rider_cloth', cloth, 'court_crimson', ('seams', 'stitching'), rotation=[0, 90, 0])
    sigil = [box(-10.5, 83, -4.5, 7, 1, .5), box(-10.5, 84, -4.5, 1.5, 3, .5),
             box(-8, 84, -4.5, 2, 5, .5), box(-5, 84, -4.5, 1.5, 3, .5),
             box(-13, 94, -4.5, 12, 1, .5), box(-13, 80, -4.5, .5, 14, .5),
             box(-1.5, 80, -4.5, .5, 14, .5)]
    r.add('rider_crown_sigil', sigil, 'gold', parent='rider_cloth', pivot=[-7, 87, -4])
    # The crown is visible from either side of the profile-facing banner.
    r.add('rider_crown_sigil_back', [dict(cb, origin=[cb['origin'][0], cb['origin'][1], -3.5]) for cb in sigil],
          'gold', parent='rider_cloth', pivot=[-7, 87, -4])
    return geometry('dread_rider', r.bones, 5, 8, 3.5)


def channel(length, values):
    return {str(round(i*length/(len(values)-1), 3)): v for i, v in enumerate(values)}


def animation():
    # Breathing stays above the fixed waist; skirt, train, staff foot and hooves
    # remain planted. Counterchannels cancel the small body pitch at the gown.
    q = {'body': {'rotation': channel(3, [[0,0,0], [.35,0,0], [0,0,0], [-.35,0,0], [0,0,0]])},
         'gown': {'rotation': channel(3, [[0,0,0], [-.35,0,0], [0,0,0], [.35,0,0], [0,0,0]])},
         'head': {'rotation': channel(3, [[0,0,0], [-.35,.5,0], [0,0,0], [.35,-.5,0], [0,0,0]])},
         'skull': {'rotation': channel(3, [[-3,0,-4], [0,1,0], [3,0,4], [0,-1,0], [-3,0,-4]])}}
    # Cancel body movement at the staff so its ferrule stays on the floor.
    q['arm_l'] = {'rotation': channel(3, [[0,0,0], [-.35,0,0], [0,0,0], [.35,0,0], [0,0,0]]),
                  'position': channel(3, [[0,0,0], [0,0,.0977], [0,0,0], [0,0,-.0977], [0,0,0]])}
    # The horse shifts its barrel over planted legs; child translations cancel
    # the body's motion exactly, keeping all four hooves on the floor.
    rb = {'rider_neck': {'rotation': channel(2, [[0,0,0], [1,0,0], [0,0,0], [-1,0,0], [0,0,0]])},
          'rider_head': {'rotation': channel(2, [[0,0,0], [-1.5,0,0], [0,0,0], [1.5,0,0], [0,0,0]])},
          'rider_knight': {'rotation': channel(2, [[0,0,-.5], [0,0,0], [0,0,.5], [0,0,0], [0,0,-.5]])},
          'rider_tail': {'rotation': channel(2, [[0,-2,0], [0,0,0], [0,2,0], [0,0,0], [0,-2,0]])},
          'rider_cloth': {'rotation': channel(2, [[-2,0,0], [0,1,1], [2,0,0], [0,-1,-1], [-2,0,0]])},
          'rider_cape': {'rotation': channel(2, [[0,-1,0], [-1,0,0], [0,1,0], [1,0,0], [0,-1,0]])}}
    shift = [[0,0,0], [.15,.15,0], [0,0,0], [-.15,.15,0], [0,0,0]]
    rb['rider_horse'] = {'position': channel(2, shift)}
    for end in ('f', 'b'):
        for side in ('l', 'r'):
            rb[f'rider_leg_{end}{side}'] = {'position': channel(2, [[-v for v in point] for point in shift])}
    return {'format_version': '1.8.0', 'animations': {
        'animation.dread_queen.idle': {'loop': True, 'animation_length': 3.0, 'bones': q},
        'animation.dread_rider.idle': {'loop': True, 'animation_length': 2.0, 'bones': rb}}}


def validate(doc, hooks, materials, label, budget, count_range):
    geo = doc['minecraft:geometry'][0]
    bones = {b['name']: b for b in geo['bones']}
    assert len(bones) == len(geo['bones']), 'duplicate bones'
    for name, (parent, pivot) in hooks.items():
        assert name in bones, name
        assert bones[name].get('parent') == parent, name
        assert bones[name]['pivot'] == pivot, name
    for name, b in bones.items():
        if name != 'root':
            assert b.get('parent') in bones, name
        if label == 'rider' and name != 'root':
            assert name.startswith('rider_'), name
        seen, current = set(), name
        while current is not None:
            assert current not in seen, f'cycle at {name}'
            seen.add(current)
            current = bones[current].get('parent')
        if not b.get('cubes'):
            continue
        ancestor = name
        while ancestor not in materials:
            ancestor = bones[ancestor].get('parent')
            assert ancestor is not None, f'no material for {name}'
        for cb in b['cubes']:
            assert set(cb) <= {'origin', 'size', 'uv', 'pivot', 'rotation'}
            assert cb['uv'] == [0, 0]
            assert all(v > 0 and v*2 == int(v*2) for v in cb['size']), (name, cb)
            assert all(v*2 == int(v*2) for v in cb['origin']), (name, cb)
    # Required horse leg suffixes are _fl/_fr and _bl/_br. Check those too,
    # even though the packer's free mirrored convention is specifically *_r.
    mirrored_names = set()
    for name, b in bones.items():
        twin = name[:-1]+'l' if name.endswith(('_r', '_fr', '_br')) else None
        if not twin or not b.get('cubes'):
            continue
        assert twin in bones, name
        assert b['cubes'] == mirrored(bones[twin].get('cubes', [])), f'mirror {name}'
        if name.endswith('_r'):
            mirrored_names.add(name)
    area = sum(2*w*d + 2*h*(w+d) for b in geo['bones'] if b['name'] not in mirrored_names
               for cb in b.get('cubes', []) for w,h,d in [cb['size']])
    count = sum(len(b.get('cubes', [])) for b in geo['bones'])
    assert count_range[0] <= count <= count_range[1], f'{label} cube count {count}'
    assert area < budget, f'{label} sheet area {area}'
    low, high = extent(geo, {})
    assert low >= -1e-7, (label, low)
    expected_top = 96 if label == 'queen' else 104
    assert abs(high-expected_top) < .1, (label, high)
    if label == 'queen':
        skip = set(bones)-{'crown', 'crown_points'}
        assert abs(extent(geo, {}, skip)[1]-64) < .1
        print('queen crown top: 64; throne middle spire: 96')
    else:
        hooves = {n for n in bones if n.startswith('rider_shin_')}
        assert 0 <= extent(geo, {}, set(bones)-hooves)[0] <= 1
        print('rider hooves: y0; finial: y104')
    print(f'{label}: hooks PASS; exact mirrors PASS; materials/grid PASS')
    print(f'{label}: {count} cubes; sheet {area:g} / {budget}; rest y [{low:.3f}, {high:.3f}]')
    return geo


def main():
    materials = {}
    qdoc, rdoc = queen(materials), rider(materials)
    clips = animation()
    q = validate(qdoc, QHOOKS, materials, 'queen', 160000, (220, 320))
    r = validate(rdoc, RHOOKS, materials, 'rider', 90000, (140, 220))
    for name, entry in materials.items():
        assert entry['material'] in RAMPS, name
        assert set(entry['finish']) <= FINISHES, name
        assert entry.get('cracks', 'wound') == 'wound', name
    for label, geo, length in [('queen', q, 3.0), ('rider', r, 2.0)]:
        clip = clips['animations'][f'animation.dread_{label}.idle']
        assert clip['loop'] is True and clip['animation_length'] == length
        names = {b['name'] for b in geo['bones']}
        for n, channels in clip['bones'].items():
            assert n in names, n
            for ch in channels.values():
                assert keyframe(ch, 0) == keyframe(ch, length), n
        floor = min(extent(geo, {n: {k: keyframe(v, t*length/120) for k,v in channels.items()}
                                for n,channels in clip['bones'].items()})[0] for t in range(121))
        assert floor >= -1e-7, (label, 'idle floor', floor)
        print(f'{label}: {length:g}s closed idle PASS; sampled floor {floor:.5f}')
    files = {'dread_queen_chatgpt.geo.json': qdoc, 'dread_rider_chatgpt.geo.json': rdoc,
             'dread_queen_chatgpt.materials.json': materials, 'dread_queen.animation.json': clips}
    for name, data in files.items():
        (HERE/name).write_text(json.dumps(data, indent=2)+'\n')
        print('wrote', name)


if __name__ == '__main__':
    main()
