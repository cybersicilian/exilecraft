#!/usr/bin/env python3
"""Kaplan shape draft. Run directly; writes only the two named JSON deliverables.

Done: 220-430 half-pixel box cubes, required articulation intact, exact mirrored
limbs, sheet <380000, and empty axe/clamp attachment spaces.
Refinement done criteria: visible waist/forearm gaps, humped shoulders and a
peaked hood with long rag veil; approved digits/feet unchanged; all rig, mirror,
grid, cube-count and attachment-clearance checks pass within the sheet budget.
Plan: 1. Reclaim hidden/overlapping area and reshape the body. 2. Run the full
pipeline and inspect both renders. 3. Refine from those views and run/inspect
again. Preserve the generator structure and change shape only.
Round 1 reviewed in _preview/round1_views.png and round1_body_close.png:
waist gaps and hand mass improved; shoulder crowns still too shelf-like and
upper veil partly buried. Round 2 raises the inner shoulder crowns, narrows
their tops, and steps the veil forward from the mask in connected sections.
Round 2 reviewed: veil now joins the chin visibly; narrow crown tips read as
pegs. Final pass softens those tips into shallower, broader steps and removes
one chain-link cube fully buried in the cage cap. Final renders are views.png
and body_close.png; round1_ / round2_ images preserve the visual checkpoints.
The current user brief supersedes the older proportions in 23-kaplan.md.
"""
import copy
import hashlib
import itertools
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
BONES = []
MATERIALS = {}
REQUIRED = {}


def bone(name, parent, pivot, material=None, finish=(), rotation=None,
         wound=False, required=False):
    b = {'name': name, 'pivot': list(pivot)}
    if parent is not None:
        b['parent'] = parent
    if rotation is not None:
        b['rotation'] = list(rotation)
    BONES.append(b)
    if material:
        MATERIALS[name] = {'material': material, 'finish': list(finish)}
        if wound:
            MATERIALS[name].update(cracks='wound', blood='ember')
    if required:
        REQUIRED[name] = (parent, list(pivot), list(rotation or (0, 0, 0)))
    return b


def box(b, origin, size, rotation=None, pivot=None):
    c = {'origin': list(origin), 'size': list(size), 'uv': [0, 0]}
    if rotation:
        c.update(rotation=list(rotation), pivot=list(pivot))
    b.setdefault('cubes', []).append(c)


def boxes(b, rows):
    for origin, size in rows:
        box(b, origin, size)


def band(b, x, y, z, w, h, d, thick=2):
    """Four strips, an open centre: preserve the flesh/cloth inside."""
    boxes(b, [((x, y, z), (w, h, thick)),
              ((x, y, z+d-thick), (w, h, thick)),
              ((x, y, z+thick), (thick, h, d-2*thick)),
              ((x+w-thick, y, z+thick), (thick, h, d-2*thick))])


root = bone('root', None, (0, 0, 0), required=True)
hips = bone('hips', 'root', (0, 136, 0), 'soot_cloth', ('soot', 'seams'), required=True)
boxes(hips, [((-44, 133, -25), (88, 17, 46)),
             ((-39, 127, -27), (18, 9, 2))])
belt = bone('belt', 'hips', (0, 144, 0), 'collier_leather', ('stitching', 'soot'))
band(belt, -46, 136, -30, 92, 14, 52, 2)
box(belt, (23, 133, -37), (14, 19, 4))
box(belt, (-34, 132, -36), (7, 21, 3))
buckle = bone('belt_buckle', 'hips', (0, 144, -35), 'gold', ('soot',))
boxes(buckle, [((-13, 135, -39), (26, 4, 4)),
               ((-13, 153, -39), (26, 4, 4)),
               ((-13, 139, -39), (4, 14, 4)),
               ((9, 139, -39), (4, 14, 4)),
               ((-2, 142, -40), (13, 3, 2))])
# Front and rear pleats alternate their lengths; open centre avoids a solid skirt.
skirt = bone('tunic_skirt', 'hips', (0, 136, 0), 'soot_cloth', ('soot', 'stitching'))
for z in (-32, 22):
    box(skirt, (-45, 124, z), (90, 13, 2))
    for i, x in enumerate((-52, -34, -16, 2, 20, 38)):
        y = (105, 98, 111, 103, 95, 108)[i] + (2 if z > 0 else 0)
        box(skirt, (x, y, z-2 if z < 0 else z+2), (16, 126-y, 2))
boxes(skirt, [((-48, 119, -25), (2, 18, 48)),
              ((46, 119, -25), (2, 18, 48)),
              ((-54, 102, -27), (2, 19, 52)),
              ((52, 99, -27), (2, 22, 52))])
skirt_rags = bone('tunic_hem_rags', 'hips', (0, 128, -34), 'soot_rag', ('soot', 'stitching'))
boxes(skirt_rags, [((-35, 106, -35), (9, 25, 2)),
                   ((20, 99, -35), (10, 29, 2)),
                   ((-12, 104, 24), (8, 27, 2)),
                   ((35, 111, 24), (8, 18, 2))])

for x, y, z in ((-28, 105, -34), (25, 98, -34), (-8, 103, 24), (39, 110, 24)):
    box(skirt_rags, (x-3, y-3, z), (6, 6, 2), (0, 0, 45), (x, y, z+1))

torso = bone('torso', 'hips', (0, 150, 0), 'soot_cloth', ('soot', 'seams'),
             (15, 0, 0), required=True)
# Disjoint shirt sections taper from the chest to a 92 px belt line.
boxes(torso, [((-45, 150, -29), (90, 20, 48)),
              ((-51, 170, -33), (102, 24, 56)),
              ((-58, 194, -35), (116, 28, 58))])
tunic = bone('tunic_chest', 'torso', (0, 186, -37), 'soot_cloth', ('soot', 'stitching'))
# Thin tunic front over the shirt, divided opening, short stepped folds.
boxes(tunic, [((-50, 171, -35), (46, 22, 2)),
              ((-3, 171, -37), (51, 22, 2)),
              ((-55, 194, -39), (51, 24, 2)),
              ((-3, 194, -41), (57, 24, 2)),
              ((-44, 154, -31), (39, 16, 2)),
              ((-3, 154, -33), (46, 16, 2)),
              ((-45, 177, -37), (28, 3, 2)),
              ((13, 187, -39), (32, 3, 2)),
              ((-50, 202, -41), (24, 3, 2))])
# A broad diagonal sling from his left shoulder (+X) to his right hip (-X).
strap = bone('sling_strap', 'torso', (0, 186, -41), 'collier_leather', ('stitching', 'soot'))
box(strap, (-7, 135, -43), (14, 100, 4), (0, 0, 43), (0, 185, -41))
box(strap, (41, 215, -40), (16, 17, 10))
strap_iron = bone('sling_keeper', 'torso', (24, 210, -44), 'iron', ('rust',))
boxes(strap_iron, [((19, 207, -45), (16, 3, 2)),
                   ((26, 213, -45), (15, 3, 2))])
# Mantle and cowl are the ONLY garments allowed into the clamp's upper volume.
mantle = bone('mantle', 'torso', (0, 224, 0), 'soot_rag', ('soot', 'stitching'))
# Narrow draped steps, not horizontal shoulder-spanning tabletops.
boxes(mantle, [((-60, 217, -39), (23, 9, 3)),
               ((37, 217, -39), (23, 9, 3)),
               ((-56, 207, -41), (20, 10, 3)),
               ((36, 207, -41), (20, 10, 3)),
               ((-53, 208, 25), (39, 14, 2)),
               ((-9, 206, 25), (61, 16, 2))])
cowl = bone('cowl', 'torso', (0, 231, -18), 'soot_rag', ('soot', 'stitching'))
boxes(cowl, [((-39, 223, -43), (15, 10, 3)),
             ((24, 223, -43), (15, 10, 3)),
             ((-46, 214, -45), (17, 11, 3)),
             ((29, 214, -45), (17, 11, 3)),
             ((-43, 202, -46), (10, 14, 2)),
             ((34, 198, -46), (9, 18, 2)),
             ((-29, 198, -46), (11, 19, 2)),
             ((18, 204, -46), (11, 13, 2)),
             ((-30, 222, 6), (60, 8, 2))])
for x, y in ((-38, 202), (38, 198), (-23, 198)):
    box(cowl, (x-3, y-3, -47), (6, 6, 2), (0, 0, 45), (x, y, -46))
hood = bone('hood', 'torso', (0, 204, -16), 'deepslate', ('soot', 'seams'),
            (-10, 0, 0), required=True)
# An open shell, not a solid head box. The mask remains recessed in its cavity.
boxes(hood, [((-32, 210, -54), (10, 34, 60)),
             ((22, 210, -54), (10, 34, 60)),
             ((-30, 244, -54), (8, 10, 58)),
             ((22, 244, -54), (8, 10, 58)),
             ((-28, 254, -54), (56, 6, 58)),
             ((-22, 260, -44), (44, 6, 46)),
             ((-15, 266, -30), (30, 5, 30)),
             ((-8, 271, -16), (16, 4, 16)),
             ((-22, 212, 2), (44, 42, 4)),
             ((-28, 249, -58), (56, 5, 6)),
             ((-34, 217, -58), (6, 27, 6)),
             ((28, 217, -58), (6, 27, 6))])
mask = bone('mask', 'hood', (0, 234, -50), 'fired_clay', ('soot',), required=True)
box(mask, (-22, 216, -52), (44, 34, 2))
mask_eyes = bone('mask_eyes', 'mask', (0, 237, -52), 'ember', ('glow',), required=True)
for x in (-17, 5):
    box(mask_eyes, (x, 238, -52.5), (12, 3, 0.5))
for x in (-6, -1, 4):
    box(mask_eyes, (x, 224, -52.5), (2, 7, 0.5))
face = bone('face', 'hood', (0, 234, -48), 'ash', ('soot',), required=True)
box(face, (-22, 216, -49), (44, 34, 2))
face_eyes = bone('face_eyes', 'face', (0, 237, -49), 'ember', ('glow',), required=True)
for x in (-17, 5):
    box(face_eyes, (x, 238, -49.5), (12, 3, 0.5))
for x in (-6, -1, 4):
    box(face_eyes, (x, 224, -49.5), (2, 7, 0.5))
veil = bone('veil', 'hood', (0, 216, -49), 'soot_rag', ('soot', 'stitching'), required=True)
# Connected shallow steps: the beard leaves the chin then follows the chest.
# The overlaps join in depth, avoiding floating strips or buried upper ends.
for i, x in enumerate((-20, -12, -4, 4, 12)):
    box(veil, (x, 198, -51), (8, 18, 8))
    y = (184, 178, 176, 180, 188)[i]
    box(veil, (x, y, -45), (8, 201-y, 5))
for x, y, top in ((-10, 166, 181), (-2, 164, 179), (6, 171, 183)):
    box(veil, (x, y, -42), (6, top-y, 2))
for x, y, z in ((-16, 184, -46), (-7, 166, -43), (1, 164, -43),
                (9, 171, -43), (16, 188, -46)):
    box(veil, (x-3, y-3, z), (6, 6, 2), (0, 0, 45), (x, y, z+1))
# 14x22x14 open cage. Chain alternates narrow edge-on and broad links.
cage = bone('cage', 'hood', (44, 258, -55), 'iron', ('rust', 'soot'), required=True)
box(cage, (26, 254, -56), (20, 3, 3))
for i, y in enumerate((246, 237, 228)):
    if i % 2 == 0:
        boxes(cage, [((41, y, -56), (2, 12, 2)),
                     ((45, y, -56), (2, 12, 2)),
                     ((43, y+10, -56), (2, 2, 2))])
        if i != 2:  # The final bottom bar would be wholly buried in the cage cap.
            box(cage, (43, y, -56), (2, 2, 2))
    else:
        boxes(cage, [((43, y, -58), (2, 12, 2)),
                     ((43, y, -54), (2, 12, 2)),
                     ((43, y, -56), (2, 2, 2)),
                     ((43, y+10, -56), (2, 2, 2))])
boxes(cage, [((37, 206, -62), (14, 2, 14)),
             ((37, 226, -62), (14, 2, 14)),
             ((39, 228, -60), (10, 2, 10))])
for x in (37, 43, 49):
    for z in (-62, -50):
        box(cage, (x, 208, z), (2, 18, 2))
for z in (-57, -52):
    for x in (37, 49):
        box(cage, (x, 208, z), (2, 18, 2))
cage_fire = bone('cage_fire', 'cage', (44, 214, -55), 'ember', ('glow',), required=True)
boxes(cage_fire, [((40, 208, -59), (8, 9, 8)),
                  ((41, 216, -58), (3, 7, 5)),
                  ((45, 214, -57), (2, 6, 3))])

# LEFT LEG. Every counterpart below is generated by exact reflection.
thigh = bone('left_thigh', 'hips', (38, 136, 0), 'soot_cloth', ('soot', 'seams'),
             wound=True, required=True)
boxes(thigh, [((13, 77, -25), (50, 60, 46)),
              ((15, 98, -27), (21, 4, 2)),
              ((39, 90, 20), (21, 5, 2)),
              ((39, 86, -27), (22, 3, 2)),
              ((15, 119, -27), (25, 3, 2))])
shin = bone('left_shin', 'left_thigh', (38, 72, 0), 'soot_cloth', ('soot', 'seams'),
            wound=True, required=True)
boxes(shin, [((15, 14, -23), (46, 59, 46)),
             ((18, 57, -25), (20, 4, 2)),
             ((39, 52, 22), (19, 3, 2)),
             ((37, 33, -25), (22, 3, 2)),
             ((15, 63, -24), (13, 3, 2))])
knee = bone('left_knee_band', 'left_shin', (38, 72, 0), 'iron', ('rust', 'rivets'))
band(knee, 11, 70, -27, 54, 14, 54, 3)
rivets = bone('left_leg_rivets', 'left_shin', (38, 72, -27), 'iron', ('rust',))
for x in (17, 37, 57):
    box(rivets, (x, 77, -27.5), (1, 1, 0.5))
for x in (17, 57):
    box(rivets, (x, 77, 27), (1, 1, 0.5))
shin_band = bone('left_shin_band', 'left_shin', (38, 42, 0), 'blackened_iron', ('rust',))
band(shin_band, 13, 40, -25, 50, 7, 50, 2)
ankle = bone('left_ankle_wraps', 'left_shin', (38, 18, 0), 'collier_leather', ('stitching', 'soot'))
# Stepped winding: front strips climb as they cross; rear overlap has its own end.
band(ankle, 13, 12, -26, 50, 7, 50, 2)
band(ankle, 12, 19, -25, 51, 7, 49, 2)
boxes(ankle, [((16, 26, -25), (45, 5, 3)),
              ((19, 17, -28), (9, 13, 3))])
foot = bone('left_foot', 'left_shin', (38, 12, 0), 'char_hide', ('soot',),
            wound=True, required=True)
boxes(foot, [((14, 0, -30), (48, 13, 52)),
             ((20, 12, -22), (36, 8, 34)),
             ((18, 2, 19), (40, 9, 6))])
for i, x in enumerate((17, 32, 47)):
    box(foot, (x, 2, -43), (12, 11, 17))
    box(foot, (x+1, 11, -37), (10, 4, 8))
talons = bone('left_talons', 'left_foot', (38, 7, -41), 'horn', (), required=True)
# Each talon tapers to a point in four steps, hooking down until its tip rests on the floor.
for x in (17, 32, 47):
    boxes(talons, [((x+2, 5, -51), (8, 7, 9)),
                   ((x+3, 2, -57), (6, 6, 7)),
                   ((x+4, 0, -62), (4, 4, 6)),
                   ((x+5, 0, -66), (2, 2, 5))])

upper = bone('left_upper_arm', 'torso', (80, 222, 0), 'soot_cloth', ('soot', 'seams'),
             (-15, 0, -4), wound=True, required=True)
boxes(upper, [((60, 175, -30), (40, 47, 40)),
              ((59, 199, -32), (22, 3, 2)),
              ((82, 188, -32), (19, 3, 2)),
              ((98, 182, -26), (3, 4, 34))])
fore = bone('left_forearm', 'left_upper_arm', (80, 173, 0), 'soot_cloth', ('soot', 'seams'),
            wound=True, required=True)
# Non-overlapping sleeve sections flare from elbow to wrist.
boxes(fore, [((61, 157, -29), (38, 18, 38)),
             ((59, 141, -31), (42, 16, 42)),
             ((57, 121, -33), (46, 20, 46)),
             ((59, 151, -33), (22, 3, 2)),
             ((82, 145, -33), (19, 3, 2))])
elbow = bone('left_elbow_cuff', 'left_forearm', (80, 173, 0),
             'collier_leather', ('stitching', 'soot'))
band(elbow, 59, 168, -31, 42, 9, 42, 2)
sleeve = bone('left_sleeve_hem', 'left_upper_arm', (80, 178, 0), 'soot_rag', ('soot', 'stitching'))
for x, y, w in ((60, 169, 10), (72, 164, 13), (87, 171, 12)):
    box(sleeve, (x, y, -33), (w, 181-y, 2))
wrap = bone('left_wrist_wraps', 'left_forearm', (80, 133, -8), 'collier_leather', ('stitching', 'soot'))
band(wrap, 56, 123, -34, 48, 7, 48, 2)
band(wrap, 55, 130, -33, 50, 8, 47, 2)
boxes(wrap, [((57, 138, -34), (46, 7, 3)),
             ((86, 122, -37), (9, 22, 3))])
pauldron = bone('left_pauldron', 'left_upper_arm', (80, 224, -6), 'deepslate', ('soot', 'seams'))
# Four contiguous sections: high at the neck and falling outward.
boxes(pauldron, [((56, 205, -35), (52, 14, 46)),
                 ((55, 219, -34), (44, 10, 42)),
                 ((55, 229, -32), (34, 8, 36)),
                 ((55, 237, -28), (22, 5, 30))])
cape = bone('left_pauldron_cape', 'left_upper_arm', (80, 222, 10), 'soot_rag', ('soot', 'stitching'))
# Two shallow overlapping depths; the outer skirt hangs almost to the elbow.
boxes(cape, [((55, 215, -38), (16, 18, 3)),
             ((73, 203, -37), (14, 23, 3)),
             ((89, 191, -38), (16, 24, 3)),
             ((103, 184, -32), (3, 25, 43)),
             ((57, 199, 9), (15, 34, 3)),
             ((74, 182, 11), (14, 40, 3)),
             ((90, 176, 11), (15, 36, 3)),
             ((60, 203, -40), (9, 14, 2)),
             ((77, 192, -40), (8, 22, 2)),
             ((94, 181, -40), (9, 20, 2)),
             ((77, 176, 12), (8, 22, 2)),
             ((56, 229, -34), (14, 9, 2)),
             ((57, 237, 2), (14, 5, 2))])
for x, y, z in ((64, 203, -40), (81, 192, -40), (98, 181, -40), (97, 176, 12)):
    box(cape, (x-3, y-3, z), (6, 6, 2), (0, 0, 45), (x, y, z+1))
hand = bone('left_hand', 'left_forearm', (80, 120, 0), 'char_hide', ('soot',),
            wound=True, required=True)
boxes(hand, [((55, 94, -34), (50, 28, 44)),
             ((60, 120, -34), (40, 4, 3)),
             ((62, 104, -36), (3, 15, 2)),
             ((73, 102, -36), (3, 17, 2)),
             ((84, 102, -36), (3, 17, 2)),
             ((95, 105, -36), (3, 14, 2))])
# Four fingers are across the hand's lower edge, with the dorsal surface north.
for i, x in enumerate((58, 69, 80, 91)):
    tip = (80, 77, 78, 82)[i]
    box(hand, (x, 96, -37), (10, 7, 3))
    finger = bone(f'left_finger_{i}', 'left_hand', (x+5, 97, -12),
                  'char_hide', ('soot',), (22, 0, 0), wound=True, required=True)
    boxes(finger, [((x, tip, -30), (10, 97-tip, 31)),
                   ((x+1, tip-3, -28), (8, 7, 27))])
    claw = bone(f'left_claw_{i}', f'left_finger_{i}', (x+5, tip-2, -12),
                'horn', (), (20, 0, 0), required=True)
    # A spike tapering to a point in four steps, hooking back towards the palm (+Z).
    boxes(claw, [((x+1, tip-10, -25), (8, 10, 10)),
                 ((x+2, tip-18, -22), (6, 8, 9)),
                 ((x+3, tip-25, -18), (4, 7, 7)),
                 ((x+4, tip-30, -13), (2, 5, 5))])
thumb = bone('left_thumb', 'left_hand', (58, 112, -6), 'char_hide', ('soot',),
             wound=True, required=True)
boxes(thumb, [((48, 100, -21), (13, 15, 24)),
              ((45, 91, -18), (12, 13, 20))])
thumb_claw = bone('left_thumb_claw', 'left_thumb', (50, 92, -6), 'horn', (), required=True)
boxes(thumb_claw, [((46, 82, -16), (9, 10, 11)),
                   ((47, 75, -13), (7, 8, 9)),
                   ((48, 69, -9), (5, 7, 7)),
                   ((49, 65, -5), (3, 5, 5))])

# Reflect the full left subtree, preserving cube order and absolute joint space.
for left in list(BONES):
    if not left['name'].startswith('left_'):
        continue
    right = copy.deepcopy(left)
    right['name'] = left['name'].replace('left_', 'right_', 1)
    right['parent'] = left['parent'].replace('left_', 'right_', 1)
    right['pivot'][0] *= -1
    if 'rotation' in right:
        right['rotation'][1] *= -1
        right['rotation'][2] *= -1
    if right['name'].startswith('right_finger_'):
        right['rotation'] = [70, 0, 0]
    for c in right.get('cubes', []):
        c['origin'][0] = -c['origin'][0]-c['size'][0]
        if 'pivot' in c:
            c['pivot'][0] *= -1
            c['rotation'][1] *= -1
            c['rotation'][2] *= -1
    BONES.append(right)
    MATERIALS[right['name']] = copy.deepcopy(MATERIALS[left['name']])
    if left['name'] in REQUIRED:
        REQUIRED[right['name']] = (right['parent'], right['pivot'], right.get('rotation', [0, 0, 0]))

DESCRIPTION = dict(identifier='geometry.exile_frontier.kaplan', texture_width=64,
                   texture_height=64, visible_bounds_width=24,
                   visible_bounds_height=26, visible_bounds_offset=[0, 11, 0])
GEO = {'format_version': '1.12.0', 'minecraft:geometry': [dict(description=DESCRIPTION, bones=BONES)]}


def cube_bounds(c):
    """Conservative AABB including cube rotation (Bedrock/GeckoLib axes)."""
    pts = list(itertools.product(*[(o, o+s) for o, s in zip(c['origin'], c['size'])]))
    if 'rotation' in c:
        rx, ry, rz = [math.radians(a) for a in c['rotation']]
        rx, rz = -rx, -rz
        p = c['pivot']
        turned = []
        for v in pts:
            x, y, z = [v[i]-p[i] for i in range(3)]
            y, z = y*math.cos(rx)-z*math.sin(rx), y*math.sin(rx)+z*math.cos(rx)
            x, z = x*math.cos(ry)+z*math.sin(ry), -x*math.sin(ry)+z*math.cos(ry)
            x, y = x*math.cos(rz)-y*math.sin(rz), x*math.sin(rz)+y*math.cos(rz)
            turned.append((x+p[0], y+p[1], z+p[2]))
        pts = turned
    return [min(v[i] for v in pts) for i in range(3)], [max(v[i] for v in pts) for i in range(3)]


def validate(geo, materials):
    bs = geo['minecraft:geometry'][0]['bones']
    by = {b['name']: b for b in bs}
    assert len(by) == len(bs), 'Duplicate bone name'
    assert geo['format_version'] == '1.12.0'
    assert geo['minecraft:geometry'][0]['description'] == DESCRIPTION
    # Independent hook inventory ensures no omitted generator call can hide a hook.
    hooks = {'root', 'hips', 'torso', 'hood', 'mask', 'mask_eyes', 'face',
             'face_eyes', 'veil', 'cage', 'cage_fire'}
    for side in ('left', 'right'):
        hooks.update(f'{side}_{s}' for s in ('thigh', 'shin', 'foot', 'talons',
                     'upper_arm', 'forearm', 'hand', 'thumb', 'thumb_claw'))
        hooks.update(f'{side}_{s}_{i}' for s in ('finger', 'claw') for i in range(4))
    assert set(REQUIRED) == hooks
    for n, (parent, pivot, rotation) in REQUIRED.items():
        b = by[n]
        assert b.get('parent') == parent, (n, 'parent')
        assert b['pivot'] == pivot, (n, 'pivot')
        assert b.get('rotation', [0, 0, 0]) == rotation, (n, 'rest rotation')
    # Verify the brief's explicit joint contract independently of construction.
    stated = {
        'root': (None, [0, 0, 0], [0, 0, 0]),
        'hips': ('root', [0, 136, 0], [0, 0, 0]),
        'torso': ('hips', [0, 150, 0], [15, 0, 0]),
        'hood': ('torso', [0, 204, -16], [-10, 0, 0]),
    }
    for side, sign in (('left', 1), ('right', -1)):
        for joint, parent, y in (('thigh', 'hips', 136),
                                  ('shin', f'{side}_thigh', 72),
                                  ('foot', f'{side}_shin', 12)):
            stated[f'{side}_{joint}'] = (parent, [38*sign, y, 0], [0, 0, 0])
        for joint, parent, y in (('upper_arm', 'torso', 222),
                                  ('forearm', f'{side}_upper_arm', 173),
                                  ('hand', f'{side}_forearm', 120)):
            r = [-15, 0, -4*sign] if joint == 'upper_arm' else [0, 0, 0]
            stated[f'{side}_{joint}'] = (parent, [80*sign, y, 0], r)
        for i in range(4):
            f = by[f'{side}_finger_{i}']
            c = by[f'{side}_claw_{i}']
            assert f['parent'] == f'{side}_hand'
            assert f['pivot'] == [(63+11*i)*sign, 97, -12]
            assert f['rotation'] == [22 if sign == 1 else 70, 0, 0]
            assert c['parent'] == f'{side}_finger_{i}'
            assert c['pivot'] == [(63+11*i)*sign, (80, 77, 78, 82)[i]-2, -12]
            assert c['rotation'] == [20, 0, 0]
    for name, (parent, pivot, rotation) in stated.items():
        b = by[name]
        assert b.get('parent') == parent and b['pivot'] == pivot
        assert b.get('rotation', [0, 0, 0]) == rotation
    print(f'PASS required bones: {len(hooks)}, parents, pivots and rest rotations')
    mirrored = 0
    for b in bs:
        if not b['name'].startswith('right_') or not b.get('cubes'):
            continue
        left = by[b['name'].replace('right_', 'left_', 1)]
        assert len(left['cubes']) == len(b['cubes'])
        for l, r in zip(left['cubes'], b['cubes']):
            expected = copy.deepcopy(l)
            expected['origin'][0] = -l['origin'][0]-l['size'][0]
            if 'pivot' in expected:
                expected['pivot'][0] *= -1
                expected['rotation'][1] *= -1
                expected['rotation'][2] *= -1
            assert expected == r, b['name']
        mirrored += 1
    print(f'PASS exact right/left cube mirrors: {mirrored} bone pairs')
    approved = {b['name']: b for b in bs
                if b['name'].startswith(('left_', 'right_'))
                and any(part in b['name'] for part in
                        ('finger_', 'claw_', 'thumb', '_foot', '_talons'))}
    digest = hashlib.sha256(json.dumps(approved, sort_keys=True,
                                      separators=(',', ':')).encode()).hexdigest()
    assert digest == '15857d2a4bc954815f33b653b843e70d59bed4ead5b6804e3180b0e89e689a7a', 'Approved parts changed'
    print('PASS approved fingers, claws, thumbs, feet and talons: 24 bones exactly unchanged')
    total = 0
    count = 0
    rotated = 0
    for b in bs:
        if b['name'] != 'root':
            assert b['parent'] in by
        assert len(b['pivot']) == 3
        if b.get('cubes'):
            assert b['name'] in materials
        for c in b.get('cubes', []):
            count += 1
            rotated += bool(c.get('rotation'))
            assert set(c) <= {'origin', 'size', 'uv', 'pivot', 'rotation'}
            assert c['uv'] == [0, 0]
            assert all(s > 0 and s*2 == int(s*2) for s in c['size'])
            assert all(o*2 == int(o*2) for o in c['origin'])
            w, h, d = c['size']
            if not b['name'].startswith('right_'):
                total += 2*w*d+2*h*(w+d)
            lo, hi = cube_bounds(c)
            axe = hi[0] > -128 and lo[0] < -112 and hi[2] > -8 and lo[2] < 8
            assert not axe, ('axe clearance', b['name'], c)
            exempt = b['name'] in {'torso', 'mantle', 'cowl'}
            assert exempt or hi[1] <= 150 or hi[2] <= 14, ('clamp clearance', b['name'], c)
    assert total < 380000, total
    print(f'PASS sheet total: {total:,.0f} / 380,000 ({380000-total:,.0f} spare)')
    print('PASS axe and clamp clearance, including rotated cube extents; upright construction space')
    assert 220 <= count <= 430, count  # Updated refinement brief
    print(f'PASS cube count: {count} (target 220-430); {rotated} rotated cubes')
    ramps = {'soot_cloth', 'soot_rag', 'deepslate', 'collier_leather', 'char_hide',
             'horn', 'fired_clay', 'ash', 'iron', 'blackened_iron', 'gold', 'ember', 'wood'}
    finishes = {'soot', 'rivets', 'seams', 'stitching', 'rust', 'glow'}
    for n, m in materials.items():
        assert n in by and m['material'] in ramps
        assert set(m['finish']) <= finishes
        if m['material'] == 'char_hide':
            assert m.get('cracks') == 'wound' and m.get('blood') == 'ember'
    print('PASS box UV, half-pixel grid, hierarchy, material ramps/finishes and ember wounds')


if __name__ == '__main__':
    validate(GEO, MATERIALS)
    for name, content in [('kaplan_chatgpt.geo.json', GEO),
                          ('kaplan_chatgpt.materials.json', MATERIALS)]:
        (HERE/name).write_text(json.dumps(content, indent=2)+'\n')
    validate(json.loads((HERE/'kaplan_chatgpt.geo.json').read_text()),
             json.loads((HERE/'kaplan_chatgpt.materials.json').read_text()))
