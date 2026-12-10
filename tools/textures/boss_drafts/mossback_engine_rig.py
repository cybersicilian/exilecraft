#!/usr/bin/env python3
"""Build the Mossback Engine's drafts from its plan (docs/bosses/05-mossback-engine.md, Model and Animations).

    python3 tools/textures/boss_drafts/mossback_engine_rig.py && python3 tools/textures/bosses.py --only mossback_engine

Writes ``mossback_engine.geo.json``, ``mossback_engine.materials.json``, an empty ``mossback_engine.animation.json``
(every clip is choreographed: ``mossback_engine_clips.py`` holds the toolkit, ``mossback_engine_moves.py`` the clips)
and ``mossback_engine.choreo.json`` beside this file, which ``bosses.py`` paints and bakes into the mod. Safe to run
again. Model pixels, y up, front -z, feet at 0.

A burrowing machine in Create's look (Ian, 2026-12-03: "a steampunk / create design aesthetic and be a burrowing
enemy"): a brass pill bug of seven segments, 14 long each (98 in all, 6.1 blocks; 7.6 with the antennae), 56 wide and
35 tall at its mossy back (50 to the whistles), that curls into a drill wheel and tunnels.

- ``root`` > ``wheel`` (no cubes; its pivot is the curled wheel's centre, 29.5 up) > ``body`` > ``plate3``, the
  middle segment. The spine runs out both ways: ``plate2`` > ``plate1`` > ``head`` forward, ``plate4`` > ``plate5`` >
  ``tail`` back, each jointed 20 up at its keel's edge. Every joint turns ``CURL`` (360/7 degrees) about x to close the
  wheel: +x forward of the middle, -x behind it. Head and tail droop a little at rest, so the back is domed.
- A segment is its andesite-casing keel (the segment bone) under a ``<seg>_shell`` (the brass upper band and its lip),
  which carries the ``<seg>_band`` (the lower band, brass casing) and its moss (``moss_head``, ``moss1`` .. ``moss5``,
  ``moss_tail``). A shell sheds whole (Dissonant); the moss burns off at the phase change. ``seam_N`` (ember) is the
  heat seam at joint N counting from the head, shown from phase 2.
- At every joint, on each side, a Create cogwheel on its axle: ``cog_{l,r}N`` (wooden teeth) and ``cog_{l,r}N_hub``
  (andesite). Curled, the twelve ring the wheel's hub like a planet gear set. They turn in ``whirr``.
- The animal under the casing (the First Heresy, #2062): a woodlouse the order cased in brass, shown where the casing
  parts. ``chitin_N`` at joint N is grey living chitin in the groove between the bands (under the heat seam, which
  covers it from phase 2) and a collar round both cogs' axles; ``<seg>_carapace`` is the living back inside each brass
  shell, bared when a shell sheds (Dissonant); ``<seg>_belly`` is the soft, pale underside under each keel (two strips
  either side of the heart on the middle plate), the inside of the wheel when it curls; ``leg_{l,r}N_limb`` and
  ``_tarsus`` are its own jointed legs gripped in the piston sleeves, showing under each cylinder and down each pole to
  a claw by the foot. The casing cracks ``breach`` (``geo_cracks``): it splits open onto living shell, and the crack
  bleeds.
- ``heart``, a brass gear under the middle keel round its glowing ``heart_core``: hidden standing, inside the wheel
  curled, to the sky when it is flipped.
- Three pairs of piston legs on plates 2 to 4: ``leg_{l,r}{2,3,4}`` (andesite casing: hip, cylinder, knee),
  ``_shin`` (the wooden extension pole and its rod), ``_foot``. l is its left, +x in the file (GeckoLib mirrors it).
- ``head``: ``drill_mount`` with the stepped ``drill`` (it spins about z), ``gauges`` (two brass-cased gauges for
  eyes) with ``lamps`` (their amber dials), ``lamps_lit`` (white dials, set back inside until a lock pushes them out)
  and ``needle_l``/``needle_r``; the ``scoop`` plough under the drill with ``cog_a``/``cog_b`` hidden inside the head
  until a toss raises them; ``antenna_{l,r}`` > ``_tip``, copper pipes.
- ``tail``: uropods, and ``stacks`` > ``stack_{l,r}`` (copper fluid pipes) > ``whistle_{l,r}`` (Create steam
  whistles) > ``cap_{l,r}`` (their hinged lids) and ``stack_{l,r}_mouth`` (ember, phase 2's glow in the slit).
"""
from __future__ import annotations

import json
import math
import os
import random
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube, ring, rod  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
L = 14.0  # a segment's length along the spine
J = 20.0  # the joints' height: two pixels into the lower band, so the wheel closes on the outside
KEEL = (12.0, 19.0)  # the keel's bottom and top
LOWER, UPPER, MOSS = (18.0, 26.0), (26.0, 32.0), (32.0, 35.0)
CURL = 360.0 / 7.0
APOTHEM = L / 2 / math.tan(math.pi / 7)  # the joints' heptagon, from the wheel's centre to a segment's middle
RIM = MOSS[1] - J + APOTHEM  # the mossy rim's radius when curled
WHEEL_Y = round(RIM * 2) / 2  # the curled wheel's centre stands one rim radius up
LIFT = WHEEL_Y - (J - APOTHEM)  # how far the body rises as it curls, so the wheel rests on the ground
# name: (z of its middle, width, keel width, parent, joint z, rest turn about x). Head forward (-z).
SEGMENTS = {
    "head": (-42.0, 46.0, 34.0, "plate1", -35.0, 7.0),
    "plate1": (-28.0, 52.0, 38.0, "plate2", -21.0, 3.0),
    "plate2": (-14.0, 56.0, 40.0, "plate3", -7.0, 0.0),
    "plate3": (0.0, 56.0, 40.0, "body", 0.0, 0.0),
    "plate4": (14.0, 56.0, 40.0, "plate3", 7.0, 0.0),
    "plate5": (28.0, 52.0, 38.0, "plate4", 21.0, -3.0),
    "tail": (42.0, 46.0, 34.0, "plate5", 35.0, -6.0),
}
ORDER = ["head", "plate1", "plate2", "plate3", "plate4", "plate5", "tail"]
SIDES = {"l": 1, "r": -1}
LEG_PLATES = (2, 3, 4)
LEG_SPLAY = {2: -5.0, 3: 0.0, 4: 5.0}  # the foot's z from the hip's, so the front pair reaches forward
HIP, KNEE, ANKLE = (21.0, 15.0), (37.0, 16.5), (40.0, 2.5)  # (x out from the middle, y) of each leg's joints
ZF = SEGMENTS["head"][0] - L / 2  # the head's front face
COG_R = 5.5


def bone(name: str, parent: str | None, pivot, cubes: list[dict], rotation=None) -> dict:
    out = {"name": name, "pivot": [round(float(v), 3) for v in pivot]}
    if parent:
        out["parent"] = parent
    if rotation is not None and any(abs(r) > 1e-9 for r in rotation):
        out["rotation"] = [round(float(v), 3) for v in rotation]
    if cubes:
        out["cubes"] = cubes
    return out


def legs() -> list[str]:
    return [f"{s}{n}" for n in LEG_PLATES for s in SIDES]


def moss_name(seg: str) -> str:
    return f"moss_{seg}" if seg in ("head", "tail") else f"moss{seg[-1]}"


def joint_owner(i: int) -> str:
    """The segment that turns at joint i (0 = head/plate1): the outer of the two."""
    return ORDER[i] if i < 3 else ORDER[i + 1]


def moss_cubes(name: str, zc: float, w: float) -> list[dict]:
    """A mat on the back with a drape down one side, tufts and a hanging strand, different on each segment."""
    rng = random.Random(name)
    mat_w = w - rng.choice((14, 16, 18, 22))
    x0 = rng.uniform(-3, 3)
    out = [cube((x0, MOSS[0] + 1.5, zc + rng.uniform(-1, 1)), (mat_w, 3, L + rng.choice((2, 4, 5)))),
           cube((x0 + rng.uniform(-4, 4), MOSS[0] + 3.25, zc + rng.uniform(-2, 2)),
                (mat_w - rng.choice((8, 12, 16)), 1.5, L - rng.choice((2, 4, 6))))]
    side = rng.choice((-1, 1))
    out.append(cube((side * (w / 2 - 7), UPPER[0] + 3, zc + rng.uniform(-2, 2)), (8, 4, L - 2), (0, 0, side * 35)))
    for _ in range(rng.randint(2, 3)):
        x, z = rng.uniform(-mat_w / 2 + 3, mat_w / 2 - 3), zc + rng.uniform(-L / 2 + 2, L / 2 - 2)
        out.append(cube((x, MOSS[1] + 2, z), (3, 5, 3), (rng.uniform(-12, 12), rng.uniform(0, 90), rng.uniform(-12, 12))))
    if rng.random() < 0.6:
        sx = -side
        out.append(cube((sx * (w / 2 - 1), LOWER[1] - 1.5, zc + rng.uniform(-3, 3)), (1, 7, 1), (0, 0, sx * 8)))
    return out


def segment_bones() -> list[dict]:
    bones: list[dict] = []
    for name in ORDER:
        zc, w, keel_w, parent, jz, rest = SEGMENTS[name]
        keel = cube((0, (KEEL[0] + KEEL[1]) / 2, zc), (keel_w, KEEL[1] - KEEL[0], L - 0.5))
        bones.append(bone(name, parent, (0, J, jz), [keel], rotation=(rest, 0, 0)))
        bones.append(bone(f"{name}_shell", name, (0, UPPER[1], zc),
                          [cube((0, (UPPER[0] + UPPER[1]) / 2, zc), (w - 12, UPPER[1] - UPPER[0], L - 1)),
                           cube((0, UPPER[0] + 0.5, zc), (w - 4, 1, L - 0.5))]))  # the lip where the bands step
        bones.append(bone(f"{name}_band", f"{name}_shell", (0, LOWER[1], zc),
                          [cube((0, (LOWER[0] + LOWER[1]) / 2, zc), (w, LOWER[1] - LOWER[0], L))]))
        bones.append(bone(moss_name(name), f"{name}_shell", (0, MOSS[0], zc), moss_cubes(name, zc, w)))
        # The living back inside the shell (whole inside the band and shell while cased) and the pale belly under the keel.
        bones.append(bone(f"{name}_carapace", name, (0, UPPER[0], zc),
                          [cube((0, (KEEL[1] + UPPER[1] - 2) / 2, zc), (w - 14, UPPER[1] - 2 - KEEL[1], L - 2))]))
        bones.append(bone(f"{name}_belly", name, (0, KEEL[0], zc), belly_cubes(name, zc, keel_w)))
    for i in range(6):
        front, back = ORDER[i], ORDER[i + 1]
        zj = SEGMENTS[front][0] + L / 2
        w = min(SEGMENTS[front][1], SEGMENTS[back][1])
        bones.append(bone(f"seam_{i + 1}", joint_owner(i), (0, J, zj),
                          [cube((0, 25.0, zj), (w - 3, 12, 1.5)), cube((0, UPPER[1] - 0.75, zj), (w - 13, 1, 1.5))]))
        x = max(SEGMENTS[front][1], SEGMENTS[back][1]) / 2 + 1.25
        # The joint's living chitin: a band in the groove under the seam, and a collar behind each cogwheel.
        arthro = [cube((0, (KEEL[1] + UPPER[1] - 1.5) / 2, zj), (w - 8, UPPER[1] - 1.5 - KEEL[1], 3))]
        for sx in SIDES.values():
            c = (sx * (x - 1.0), J, zj)
            arthro += [cube(c, (0.5, 11, 11)), cube(c, (0.5, 11, 11), (45, 0, 0))]
        bones.append(bone(f"chitin_{i + 1}", joint_owner(i), (0, J, zj), arthro))
        for side, sx in SIDES.items():
            c = (sx * x, J, zj)
            teeth = ring(c, COG_R - 0.75, 1.5, 1.5, "yz", 8, 22.5, 382.5, 0.45)
            bones.append(bone(f"cog_{side}{i + 1}", joint_owner(i), c,
                              [cube(c, (1.5, 8, 8)), cube(c, (1.5, 8, 8), (45, 0, 0))] + teeth))
            bones.append(bone(f"cog_{side}{i + 1}_hub", f"cog_{side}{i + 1}", c,
                              [cube((c[0] + sx * 0.75, J, zj), (2, 3.5, 3.5)), cube((c[0] - sx * 1.5, J, zj), (2, 2, 2))]))
    return bones


def belly_cubes(name: str, zc: float, keel_w: float) -> list[dict]:
    """The pale underside under a keel, a pixel deep; on the middle plate two strips clear of the heart's gear."""
    y, half = KEEL[0] - 0.5, keel_w / 2 - 3
    if name != "plate3":
        return [cube((0, y, zc), (keel_w - 6, 1, L - 2))]
    clear = 12.0  # the heart gear's rim
    return [cube((sx * (clear + half) / 2, y, zc), (half - clear, 1, L - 2)) for sx in (-1, 1)]


def heart_bones() -> list[dict]:
    y = KEEL[0] - 1.25
    gear = [cube((0, y, 0), (18, 2, 18))] + ring((0, y, 0), 10.0, 3.0, 2.0, "xz", 10, 0, 360, 0.45)
    gear += [cube((0, y - 1.25, 0), (16, 0.5, 2.5), (0, a, 0)) for a in (0, 60, 120)]  # spokes
    return [bone("heart", "plate3", (0, y, 0), gear),
            bone("heart_core", "heart", (0, y, 0), [cube((0, y - 1.25, 0), (7, 1, 7)), cube((0, y - 1.5, 0), (4, 1, 4))])]


def bar(a, b, thick: float, pad: float = 0.0) -> dict:
    """A bar along x turned to lie from a to b (legs: they reach out sideways)."""
    d = [q - p for p, q in zip(a, b)]
    length = math.sqrt(sum(c * c for c in d)) + pad
    mid = [(p + q) / 2 for p, q in zip(a, b)]
    yaw = math.degrees(math.atan2(d[2], d[0]))
    roll = math.degrees(math.atan2(d[1], math.hypot(d[0], d[2])))
    return cube(mid, (length, thick, thick), (0, -yaw, roll))


def leg_bones(side: str, n: int) -> list[dict]:
    sx = SIDES[side]
    zc = SEGMENTS[f"plate{n}"][0]
    hip = (sx * HIP[0], HIP[1], zc)
    knee = (sx * KNEE[0], KNEE[1], zc + LEG_SPLAY[n] * 0.5)
    ankle = (sx * ANKLE[0], ANKLE[1], zc + LEG_SPLAY[n])
    name = f"leg_{side}{n}"

    def toward(a, b, f):
        return [p + (q - p) * f for p, q in zip(a, b)]

    thigh = [cube(hip, (8, 6, 8)), bar(hip, knee, 6, 1), cube(toward(hip, knee, 0.85), (3, 7.5, 7.5)), cube(knee, (6, 6, 6)),
             bar((hip[0], hip[1] + 3, hip[2]), (knee[0] - sx * 3, knee[1] + 3.5, knee[2]), 2)]
    shin = [bar(knee, ankle, 3.5, 1), cube(toward(knee, ankle, 0.3), (4.5, 1.5, 4.5)),
            cube(toward(knee, ankle, 0.7), (4.5, 1.5, 4.5)),
            bar((knee[0] + sx * 2.5, knee[1], knee[2] - 1.5), (ankle[0] + sx * 1, ankle[1] + 3, ankle[2] - 1.5), 1.5)]
    foot = [cube((ankle[0], 1.0, ankle[2]), (8, 2, 10)), cube((ankle[0], 3.0, ankle[2]), (5, 2, 5))]
    foot += [cube((ankle[0] + dx, 0.75, ankle[2] - 6), (2, 1.5, 3)) for dx in (-2.5, 0, 2.5)]  # toes
    # Its own leg, gripped in the sleeve: under the cylinder to a knee knob, then down the pole's inside to a claw.
    low = (hip[0], hip[1] - 3, hip[2])
    knob = (knee[0] - sx * 1.5, knee[1] - 3.5, knee[2])
    limb = [bar(low, knob, 2.5, 1), cube(knob, (3, 3, 3))]
    heel = (ankle[0] - sx * 3, ankle[1] + 3, ankle[2] - 1)
    tarsus = [bar((knee[0] - sx * 2.5, knee[1] - 2, knee[2] + 1.5), heel, 1.5, 0.5),
              cube((heel[0], 1.75, heel[2] - 2), (1.5, 2, 4), (20, 0, 0))]  # the claw, hooked forward, clear of the floor
    return [bone(name, f"plate{n}", hip, thigh), bone(name + "_limb", name, hip, limb),
            bone(name + "_shin", name, knee, shin), bone(name + "_tarsus", name + "_shin", knee, tarsus),
            bone(name + "_foot", name + "_shin", ankle, foot)]


def head_bones() -> list[dict]:
    zf, dy = ZF, 22.0  # the head's front face; the drill's axis
    tiers = [((12, 12, 2.5), 0.0), ((9.5, 9.5, 2.5), 22.5), ((7, 7, 2.5), 45.0), ((4.5, 4.5, 2.5), 67.5), ((2, 2, 2), 90.0)]
    drill, z = [], zf - 1.0
    for (w, h, d), turn in tiers:  # a stepped cone, each step turned on the last, with a cutter flute across it
        drill.append(cube((0, dy, z - d / 2), (w, h, d), (0, 0, turn)))
        drill.append(cube((0, dy, z - d / 2 - 0.25), (w * 0.35, h + 1.5, d * 0.6), (0, 0, turn + 45)))
        z -= d
    bones = [bone("drill_mount", "head", (0, dy, zf), [cube((0, dy, zf - 0.25), (15, 15, 1.5)),
                                                        cube((0, dy, zf - 0.25), (15, 15, 1.5), (0, 0, 45))]),
             bone("drill", "drill_mount", (0, dy, zf - 1), drill),
             bone("gauges", "head", (0, 28.5, zf), [cube((sx * 11.5, 28.5, zf - 0.5), (7, 6, 2)) for sx in (-1, 1)]),
             bone("lamps", "gauges", (0, 28.5, zf - 1.5), [cube((sx * 11.5, 28.5, zf - 1.75), (5, 4, 0.5)) for sx in (-1, 1)]),
             bone("lamps_lit", "gauges", (0, 28.5, zf), [cube((sx * 11.5, 28.5, zf + 0.25), (4.5, 3.5, 0.5)) for sx in (-1, 1)])]
    for side, sx in SIDES.items():
        bones.append(bone(f"needle_{side}", "gauges", (sx * 11.5, 27.25, zf - 2),
                          [cube((sx * 11.5, 28.5, zf - 2.25), (0.5, 2.5, 0.5))], rotation=(0, 0, -sx * 30)))
    bones.append(bone("scoop", "head", (0, 15.5, zf), [cube((0, 14.0, zf - 3), (36, 1.5, 6), (-18, 0, 0)),
                                                       cube((0, 14.5, zf - 0.5), (30, 2, 2))]
                      + [cube((sx * 17.5, 15.0, zf - 2.5), (1.5, 3, 5)) for sx in (-1, 1)]))
    for nm, x in (("cog_a", -10.0), ("cog_b", 10.0)):  # cogs wait inside the head; a toss raises them onto the scoop
        c = (x, 20.0, zf + 6)
        bones.append(bone(nm, "scoop", c, [cube(c, (3, 7, 7)), cube(c, (3, 7, 7), (45, 0, 0)),
                                           cube((x - 0.25, 20, zf + 6), (3.5, 2.5, 2.5))]
                          + ring(c, 4.0, 1.5, 3, "yz", 8, 22.5, 382.5, 0.45)))
    for side, sx in SIDES.items():
        base = (sx * 15, UPPER[1] + 0.5, zf + 3)
        tip = (base[0] + sx * 6, base[1] + 6, base[2] - 9)  # the first span: out and forward, rising
        end = (tip[0] + sx * 4, tip[1] + 3, tip[2] - 8)
        bones.append(bone(f"antenna_{side}", "head", base, [cube(base, (4, 3, 4)), rod(base, tip, 2)]))
        bones.append(bone(f"antenna_{side}_tip", f"antenna_{side}", tip,
                          [rod(tip, end, 1.5), cube(tip, (2.5, 2.5, 2.5)), cube(end, (4, 4, 4)), cube(end, (5, 1, 5))]))
    return bones


def tail_bones() -> list[dict]:
    zb = SEGMENTS["tail"][0] + L / 2
    bones = [bone("uropods", "tail", (0, 16, zb), [cube((sx * 16, 16, zb + 4), (6, 4, 10), (0, sx * -20, 0))
                                                   for sx in (-1, 1)])]
    top = (0, UPPER[1], SEGMENTS["tail"][0] + 1)
    base = UPPER[1] + 2
    bones.append(bone("stacks", "tail", top, [cube((0, UPPER[1] + 1, top[2]), (22, 2, 9))]))
    for side, sx in SIDES.items():
        x = sx * 7
        pipe = [cube((x, base + 6.5, top[2]), (5, 13, 5)), cube((x, base + 2, top[2]), (6.5, 1.5, 6.5)),
                cube((x, base + 10, top[2]), (6.5, 1.5, 6.5))]  # a fluid pipe and its flanges
        bones.append(bone(f"stack_{side}", "stacks", (x, base, top[2]), pipe))
        wy = base + 13
        bones.append(bone(f"whistle_{side}", f"stack_{side}", (x, wy, top[2]),
                          [cube((x, wy + 3, top[2]), (6, 6, 6)), cube((x, wy + 0.5, top[2]), (7, 1, 7))]))
        lid = (x, wy + 6, top[2] + 3)  # hinged at the back of the whistle's top
        bones.append(bone(f"cap_{side}", f"whistle_{side}", lid, [cube((x, wy + 6.75, top[2]), (7, 1.5, 7)),
                                                                  cube((x, wy + 8, top[2]), (2, 1, 2))]))
        bones.append(bone(f"stack_{side}_mouth", f"whistle_{side}", (x, wy + 3, top[2] + 3),
                          [cube((x, wy + 3.5, top[2] + 3.1), (4, 1.5, 0.5))]))  # the slit, facing back
    return bones


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []), bone("wheel", "root", (0, WHEEL_Y, 0), []),
             bone("body", "wheel", (0, J, 0), [])]
    bones += segment_bones() + heart_bones()
    for leg in legs():
        bones += leg_bones(leg[0], int(leg[1]))
    bones += head_bones() + tail_bones()
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.exile_frontier.mossback_engine", "texture_width": 64,
                        "texture_height": 64, "visible_bounds_width": 8, "visible_bounds_height": 5,
                        "visible_bounds_offset": [0, 1.5, 0]},
        "bones": bones}]}


def materials() -> dict:
    brass = {"material": "brass", "finish": ["verdigris", "rivets"]}
    casing = {"material": "andesite", "finish": ["casing"]}
    ember = {"material": "ember", "finish": ["hot"]}
    out = {"heart": {"material": "brass", "finish": ["filigree"]}, "heart_core": {"material": "resonance", "finish": ["glow"]},
           "drill_mount": {"material": "brass", "finish": ["dark_casing"]}, "drill": {"material": "steel"},
           "gauges": {"material": "brass", "finish": ["dark_casing"]}, "lamps": {"material": "ember"}, "lamps_lit": ember,
           "needle_l": {"material": "blood"}, "needle_r": {"material": "blood"},
           "scoop": {"material": "iron", "finish": ["rust"]}, "cog_a": {"material": "wood"}, "cog_b": {"material": "wood"},
           "uropods": brass, "stacks": {"material": "andesite", "finish": ["rivets"]},
           "cap_l": {"material": "brass"}, "cap_r": {"material": "brass"}, "stack_l_mouth": ember, "stack_r_mouth": ember}
    for side in SIDES:
        out[f"antenna_{side}"] = {"material": "copper", "finish": ["verdigris"]}
        out[f"antenna_{side}_tip"] = {"material": "copper", "finish": ["verdigris"]}
        out[f"stack_{side}"] = {"material": "copper", "finish": ["soot", "verdigris"]}
        out[f"whistle_{side}"] = {"material": "brass", "finish": ["verdigris"]}
        for i in range(1, 7):
            out[f"cog_{side}{i}"] = {"material": "wood"}
            out[f"cog_{side}{i}_hub"] = {"material": "andesite"}
    # The woodlouse: grey living chitin (wounds, not cracks) and its pale belly; the casing over it breaches onto it.
    chitin = {"material": "hide", "cracks": "wound"}
    for name in ORDER:
        out[name] = {**casing, "cracks": "breach", "under": "tallow"}
        out[f"{name}_shell"] = {**brass, "cracks": "breach", "under": "hide"}
        out[f"{name}_band"] = {"material": "brass", "finish": ["dark_casing", "verdigris"], "cracks": "breach", "under": "hide"}
        out[moss_name(name)] = {"material": "foliage", "cracks": "none"}
        out[f"{name}_carapace"] = chitin
        out[f"{name}_belly"] = {"material": "tallow"}
    for i in range(1, 7):
        out[f"seam_{i}"] = ember
        out[f"chitin_{i}"] = chitin
    for leg in legs():
        out[f"leg_{leg}"] = casing
        out[f"leg_{leg}_limb"] = chitin
        out[f"leg_{leg}_shin"] = {"material": "wood"}
        out[f"leg_{leg}_tarsus"] = chitin
        out[f"leg_{leg}_foot"] = {"material": "andesite", "finish": ["rivets"]}
    return out


def main() -> None:
    from mossback_engine_clips import choreo
    geo = model()
    files = {"mossback_engine.geo.json": geo, "mossback_engine.materials.json": materials(),
             "mossback_engine.animation.json": {"format_version": "1.8.0", "animations": {}},
             "mossback_engine.choreo.json": choreo(geo["minecraft:geometry"][0])}
    for name, data in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    main()
