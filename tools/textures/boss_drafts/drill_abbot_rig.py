#!/usr/bin/env python3
"""Build the Drill Abbot's drafts from its plan (docs/bosses/15-drill-abbot.md, Model and Animations).

    python3 tools/textures/boss_drafts/drill_abbot_rig.py && python3 tools/textures/bosses.py --only drill_abbot

Writes ``drill_abbot.geo.json``, ``lay_brother.geo.json`` (its add), ``drill_abbot.materials.json`` (both models'
bones), an empty ``drill_abbot.animation.json`` (every clip is choreographed: ``drill_abbot_moves.py``), and the
``.choreo.json`` and ``.effects.json`` of each model beside this file. Safe to run again. Model pixels, y up, feet at
0, front -z (the drill's way); l is the Abbot's left, +x in the file (GeckoLib mirrors it).

A hooded white-enamel monk on tank treads, 4.75 blocks to the hood's peak, carrying a cone drill at chest height like
a crozier, a spoil hopper on its back and a censer in its left hand:

- ``chassis`` carries the whole Abbot: the set pieces sink, raise and tip it; the hull rides its treads on it.
- ``tread_l`` / ``tread_r``: frame, runs and end arcs, cleats on the top and bottom runs (``tread_*_top`` /
  ``tread_*_bottom``: the game's model slides them by the distance rolled, modulo their 6 px spacing), road wheels
  ``wheel_*_0..3`` (x rolls them).
- ``hull`` (pivot on its floor): the body, sponsons and fenders, a sloped glacis, the rear frame round the
  ``gearbox`` (``gear_a``, ``gear_b`` turn on z; its ``core`` glows) behind the ``hatch`` (x opens it outward),
  ``skirt_l`` / ``skirt_r`` hung from the fenders (z lifts them outward), ``drill_shaft`` (x pitches it) > ``bit``
  (z spins it: five stepped rings, each twisted 15 degrees on the last so the cone reads as a spiral, and a carbide
  tip) > ``bit_flutes`` (one ridge a ring, stepping round the corners; heat-glow while it spins).
- ``torso`` (rest x +20: hunched) > ``mantle`` (the cowl's cape), ``hood`` > ``hood_lining`` (violet, inside the face
  cavity), ``lantern`` (the one blue-white eye, in the cavity; y and x aim it) > ``lens`` (its violet rim);
  ``hopper`` (open-topped, hinged at its bottom back edge; x tips it back) > ``spoil``; ``arm_r`` > ``arm_r_fore``
  (its hand on the shaft's grip collar), ``arm_l`` > ``arm_l_fore`` > ``chain_0..5`` > ``censer`` (> ``censer_slits``,
  ember glow): each link a pendulum (``hangs``), so the censer trails every move.

The Lay-brother (24 px): ``lb_body`` > ``lb_robe``, ``lb_hood`` > ``lb_eye``, ``lb_roller``, ``lb_arm`` >
``lb_drill`` (its stepped bit spins on z).
"""
from __future__ import annotations

import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube, ring, rod  # noqa: E402
from geo_rig import bone, geometry, two_bone, write  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
SIDES = {"l": 1, "r": -1}
TREAD_X, TREAD_Y, TREAD_HALF = 25.0, 8.0, 26.0  # a tread's centre line, its axle height, half its straight run
WHEELS = (-22.0, -8.0, 6.0, 20.0)
WHEEL_R = 5.0
CLEAT = 6.0  # the cleats' spacing: the game slides them by the distance rolled, modulo this
SHAFT = (0.0, 20.0, -26.0)  # the drill shaft's pivot on the hull's front: the bit's centre line is chest height
BIT = (0.0, 20.0, -46.0)
RINGS = ((30.0, -49.0), (24.0, -55.0), (18.0, -61.0), (12.0, -67.0), (6.0, -73.0))  # (width, centre z)
TWIST = 10.0
TORSO = (0.0, 32.0, -4.0)
HUNCH = 22.0
HOOD = (0.0, 60.0, -10.0)
LANTERN = (0.0, 69.0, -13.0)
HOPPER = (0.0, 38.0, 21.0)  # its bottom back edge, the hinge it tips back on
GRIP = (-8.0, 25.5, -36.0)  # the right hand on the shaft's grip collar, at rest (world)
CENSER_HAND = (30.0, 46.0, -40.0)  # the left hand holding the censer out before the left tread, at rest (world)
SHOULDER = {"r": (-18.0, 53.0, -8.0), "l": (18.0, 53.0, -8.0)}  # in the torso's own (unhunched) frame
UPPER, FORE = 16.0, 18.0  # the arms' segments, in their own (y, z) plane
LINKS, LINK = 6, 3.0


def unhunch(p) -> np.ndarray:
    """A world point at rest, in the torso's own frame (the file's, before its hunch)."""
    from geo_preview import rot
    piv = np.array(TORSO)
    return np.linalg.inv(rot(HUNCH, 0, 0)) @ (np.array(p, dtype=float) - piv) + piv


def elbow(leg: str, hand) -> np.ndarray:
    """The elbow that lets the arm reach ``hand`` (the torso's frame) from its shoulder, bent back like an arm."""
    s = np.array(SHOULDER[leg])
    v = np.array(hand) - s
    reach, rise = -v[2], v[1]  # forward along -z, up along y
    a1, _ = two_bone(UPPER, FORE, reach, rise, -1)
    r = math.radians(a1)
    return s + np.array([(hand[0] - s[0]) * 0.4, UPPER * math.sin(r), -UPPER * math.cos(r)])


# -- treads and hull ------------------------------------------------------------------------------------------------

def tread(side: str) -> list[dict]:
    sx = SIDES[side]
    x = sx * TREAD_X
    frame = [cube((x, TREAD_Y, 0), (12, 10, 2 * TREAD_HALF)), cube((x, 14.0, 0), (14, 2, 2 * TREAD_HALF)),
             cube((x, 2.0, 0), (14, 2, 2 * TREAD_HALF))]
    frame += ring((x, TREAD_Y, -TREAD_HALF), 7.0, 2.0, 14.0, "yz", 6, 90, 270)  # the front arc
    frame += ring((x, TREAD_Y, TREAD_HALF), 7.0, 2.0, 14.0, "yz", 6, -90, 90)  # the back arc
    zs = [z for z in np.arange(-TREAD_HALF + 2, TREAD_HALF - 1, CLEAT)]
    out = [bone(f"tread_{side}", "chassis", (x, TREAD_Y, 0), frame),
           bone(f"tread_{side}_top", f"tread_{side}", (x, 15.5, 0), [cube((x, 15.5, z), (14, 1, 2)) for z in zs]),
           bone(f"tread_{side}_bottom", f"tread_{side}", (x, 0.5, 0), [cube((x, 0.5, z), (14, 1, 2)) for z in zs])]
    wx = x + sx * 7.0
    d = 2 * WHEEL_R * 0.92
    for i, z in enumerate(WHEELS):
        out.append(bone(f"wheel_{side}_{i}", f"tread_{side}", (wx, TREAD_Y, z),
                        [cube((wx, TREAD_Y, z), (2, d, d), (a, 0, 0)) for a in (0.0, 30.0, 60.0)]
                        + [cube((wx + sx * 1.25, TREAD_Y, z), (1, 4, 4)), cube((wx + sx * 1.25, TREAD_Y, z), (1, 4, 4), (45, 0, 0))]))
    return out


def hull() -> list[dict]:
    body = [cube((0, 23, -4), (36, 18, 44)),  # the body, open at the back round the gearbox
            cube((0, 30.5, -27.5), (34, 2, 12), (28, 0, 0)),  # the glacis, sloping down to the shaft
            cube((0, 15, 22), (22, 2, 8)), cube((0, 31, 22), (22, 2, 8))]  # the rear frame's sill and lintel
    body += [cube((sx * 14.5, 23, 22), (7, 18, 8)) for sx in (-1, 1)]  # its jambs
    body += [cube((sx * 26, 17, 0), (18, 2, 58)) for sx in (-1, 1)]  # fenders over the treads
    body += [cube((sx * 18.75, 26, -4), (1.5, 8, 40)) for sx in (-1, 1)]  # the hull's side armour
    body += [cube((0, 32.5, 12), (24, 1, 10)), cube((0, 32.5, -20), (20, 1, 6))]  # deck grilles
    out = [bone("hull", "chassis", (0, 14, 0), body)]
    for side, sx in SIDES.items():
        out.append(bone(f"skirt_{side}", "hull", (sx * 34.75, 17, 0),
                        [cube((sx * 34.75, 12, 0), (1.5, 10, 52)), cube((sx * 34.75, 16.5, 0), (2.5, 1, 54))]
                        + [cube((sx * 35.75, 12, z), (0.5, 8, 1)) for z in (-17.0, 0.0, 17.0)]))
    out.append(bone("gearbox", "hull", (0, 23, 22), [cube((0, 23, 18.5), (20, 12, 1))]))  # its dark back plate
    out.append(bone("gear_a", "gearbox", (-4, 22, 20),
                    [cube((-4, 22, 20), (11, 11, 2)), cube((-4, 22, 20), (11, 11, 2), (0, 0, 45)), cube((-4, 22, 20.5), (3, 3, 3))]))
    out.append(bone("gear_b", "gearbox", (5, 26, 20.5),
                    [cube((5, 26, 20.5), (7, 7, 2)), cube((5, 26, 20.5), (7, 7, 2), (0, 0, 45))]))
    out.append(bone("core", "gearbox", (4, 19, 21), [cube((4, 19, 21), (5, 5, 5))]))
    out.append(bone("hatch", "hull", (0, 30, 26.5),
                    [cube((0, 23, 26.75), (22, 14, 1.5)), cube((0, 23, 27.75), (4, 2, 1)), cube((0, 29, 27), (18, 1, 1))]))
    return out


def drill() -> list[dict]:
    sx, sy, sz = SHAFT
    out = [bone("drill_shaft", "hull", SHAFT,
                [cube((0, sy, -36), (10, 10, 20)), cube((0, sy, -29), (14, 14, 3)), cube((0, sy, -43), (13, 13, 3)),
                 cube((-6, 25.5, -36), (3, 4, 8))])]  # the shaft, its hull collar and bit collar, the right hand's grip
    bit = []
    for i, (w, z) in enumerate(RINGS):
        bit.append(cube((0, sy, z), (w, w, 6), (0, 0, TWIST * i)))
    bit.append(cube((0, sy, -78), (2, 2, 4), (0, 0, TWIST * 5)))
    out.append(bone("bit", "drill_shaft", BIT, bit))
    flutes = []
    for i, (w, z) in enumerate(RINGS[:4]):
        a = math.radians(45 + TWIST * i + 90 * i)
        r = w / 2 * math.sqrt(2) - 1.5
        flutes.append(cube((r * math.cos(a), sy + r * math.sin(a), z), (2, 2, 6), (0, 0, TWIST * i)))
    out.append(bone("bit_flutes", "bit", BIT, flutes))
    return out


# -- the monk -------------------------------------------------------------------------------------------------------

def arm(side: str, hand_world, hand_size, extra_fore: list[dict] | None = None) -> list[dict]:
    s = np.array(SHOULDER[side])
    h = unhunch(hand_world)
    e = elbow(side, h)
    sx = SIDES[side]
    out = [bone(f"arm_{side}", "torso", s,
                [cube(s, (10, 10, 10)), cube(s + np.array([sx * 1, 3, 0]), (12, 3, 11)), rod(s, e, 8)]),
           bone(f"arm_{side}_fore", f"arm_{side}", e, [cube(e, (8, 8, 8)), rod(e, h, 7), cube(h, hand_size)] + (extra_fore or []))]
    return out


def monk() -> list[dict]:
    torso = [cube((0, 45, -4), (28, 26, 24)),  # the body under its robe
             cube((0, 35, -4), (34, 6, 30))]  # the robe's hem, pooled on the deck
    out = [bone("torso", "hull", TORSO, torso, rotation=(HUNCH, 0, 0)),
           bone("belt", "torso", TORSO, [cube((0, 40.5, -4), (30, 3, 26)), cube((7, 36, -17.5), (2, 7, 2)),
                                         cube((7, 32, -17.5), (3, 2, 3))]),  # the rope belt and its knotted end
           bone("scapular", "torso", TORSO, [cube((0, 46, -16.25), (7, 24, 0.5)), cube((0, 46, 8.25), (7, 22, 0.5))]),
           bone("mantle", "torso", (0, 56, -4), [cube((0, 55, -4), (34, 5, 28)), cube((0, 52, -4), (36, 2, 30)),
                                                  cube((0, 58.5, -5), (26, 3, 22))])]  # the cape and the cowl's collar
    shell = [cube((0, 70, -3), (22, 20, 14)),  # the hood's back, behind the face cavity
             cube((9, 69, -14), (4, 18, 8)), cube((-9, 69, -14), (4, 18, 8)),  # its cheeks
             cube((0, 77, -14), (14, 4, 8)), cube((0, 61.5, -14), (14, 3, 8)),  # brow and chin
             cube((0, 79, -19), (22, 3, 4)),  # the brim, overhanging the face
             cube((0, 81, -5), (18, 2, 18)), cube((0, 82.5, -3), (12, 2, 12)),  # its rounded crown
             cube((0, 76, 5), (8, 10, 4)), cube((0, 69, 7), (6, 8, 3)), cube((0, 63, 8), (4, 6, 2))]  # the liripipe
    out.append(bone("hood", "torso", HOOD, shell))
    out.append(bone("hood_lining", "hood", HOOD,
                    [cube((0, 69, -10.25), (12, 13, 0.5)), cube((6.75, 69, -14), (0.5, 13, 8)),
                     cube((-6.75, 69, -14), (0.5, 13, 8)), cube((0, 74.75, -14), (12, 0.5, 8)),
                     cube((0, 63.25, -14), (12, 0.5, 8))]))
    lx, ly, lz = LANTERN
    out.append(bone("lantern", "hood", LANTERN, [cube((0, ly, lz), (4, 4, 4))]))
    out.append(bone("lens", "lantern", LANTERN,
                    [cube((0, ly + 2.75, lz - 2.5), (6, 1.5, 1)), cube((0, ly - 2.75, lz - 2.5), (6, 1.5, 1)),
                     cube((2.75, ly, lz - 2.5), (1.5, 4, 1)), cube((-2.75, ly, lz - 2.5), (1.5, 4, 1))]))
    hopper = [cube((0, 39, 14), (22, 2, 14)), cube((0, 44.5, 7.5), (22, 11, 1)), cube((0, 44.5, 20.5), (22, 11, 1)),
              cube((10.5, 44.5, 14), (1, 11, 12)), cube((-10.5, 44.5, 14), (1, 11, 12)),
              cube((0, 50, 14), (23, 1, 15)), cube((0, 44, 6), (14, 4, 3))]  # rim band, its mount on the back
    out.append(bone("hopper", "torso", HOPPER, hopper))
    out.append(bone("spoil", "hopper", (0, 48, 14),
                    [cube((0, 48, 14), (20, 2, 12)), cube((-5, 49.5, 12), (5, 3, 5)), cube((4, 49.5, 16.5), (6, 3, 4)),
                     cube((0.5, 50, 13), (4, 4, 4)), cube((-6, 49, 17), (3, 2, 3))]))
    out += arm("r", GRIP, (7, 6, 7))
    out += arm("l", CENSER_HAND, (7, 6, 7))
    return out


def censer() -> list[dict]:
    hand = unhunch(CENSER_HAND)
    x, y, z = hand
    out, parent = [], "arm_l_fore"
    top = y - 3.0
    for i in range(LINKS):
        size = (1, 3.5, 3) if i % 2 == 0 else (3, 3.5, 1)
        # The first link hangs plumb at rest, against the torso's hunch; the rest hang from it.
        out.append(bone(f"chain_{i}", parent, (x, top, z), [cube((x, top - LINK / 2, z), size)],
                        rotation=(-HUNCH, 0, 0) if i == 0 else None))
        parent, top = f"chain_{i}", top - LINK
    out.append(bone("censer", parent, (x, top, z),
                    [cube((x, top - 1.5, z), (6, 3, 6)), cube((x, top - 4, z), (12, 3, 12)),  # finial and cap
                     cube((x, top - 11, z), (10, 12, 10)), cube((x, top - 17.75, z), (6, 1.5, 6))]))  # body and foot
    slits = [cube((x + dx * 5.25, top - 11, z + dz * 5.25), (2 if dz else 0.5, 6, 2 if dx else 0.5))
             for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))]
    out.append(bone("censer_slits", "censer", (x, top - 11, z), slits))
    return out


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []), bone("chassis", "root", (0, 0, 0), [])]
    bones += tread("l") + tread("r") + hull() + drill() + monk()
    # The censer's chain hangs from the left hand: its bones come from the torso's frame, so build them there.
    bones += censer()
    return geometry("drill_abbot", bones, 7, 6, 2.5)


def lay_brother() -> dict:
    """The delving house's drill monk, 24 px tall: a robe on a roller, a hood with one glowing eye, a hand drill
    held forward and down (its arm's rest x tips it 35 degrees; the drill spins on its own z)."""
    sh = (-5.5, 15.0, -1.0)
    hand = (sh[0], sh[1], sh[2] - 11.0)  # the forearm's end, before the arm's tilt
    bones = [bone("root", None, (0, 0, 0), []),
             bone("lb_body", "root", (0, 4, 0), [cube((0, 3, 0), (8, 4, 6)), cube((0, 3, 0), (3, 3, 7))]),
             bone("lb_roller", "lb_body", (0, 2, 0), [cube((0, 2, 0), (7, 4, 4)), cube((0, 2, 0), (7, 4, 4), (45, 0, 0))]),
             bone("lb_robe", "lb_body", (0, 4, 0), [cube((0, 11, 0), (10, 14, 8)), cube((0, 5, 0), (11, 2, 9)),
                                                    cube((0, 11.5, -4.25), (4, 11, 0.5)), cube((0, 9, 0), (10.5, 1.5, 8.5))]),
             bone("lb_hood", "lb_robe", (0, 18, -1), [cube((0, 21, 0), (8, 7, 8)), cube((0, 23.5, -4.5), (9, 2, 2)),
                                                       cube((0, 25, 2), (4, 1.5, 4))]),
             bone("lb_eye", "lb_hood", (0, 21, -4), [cube((0, 21, -4.25), (2, 2, 1))]),
             bone("lb_arm", "lb_robe", sh, [cube(sh, (3, 3, 3)), cube((sh[0], sh[1], sh[2] - 6), (4, 4, 10))],
                  rotation=(35, 0, 0)),
             bone("lb_drill", "lb_arm", hand, [cube((hand[0], hand[1], hand[2] - 1), (4, 4, 2)),
                                               cube((hand[0], hand[1], hand[2] - 3), (3, 3, 2)),
                                               cube((hand[0], hand[1], hand[2] - 5), (2, 2, 2))])]
    return geometry("lay_brother", bones, 1, 2, 0.75)


def materials() -> dict:
    enamel = {"material": "enamel", "finish": ["primer"]}
    chrome = {"material": "chrome"}
    violet = {"material": "void_violet"}
    out = {"root": enamel, "hull": enamel, "skirt_l": enamel, "skirt_r": enamel,
           "gearbox": {"material": "blackened_iron"}, "gear_a": {"material": "brass"}, "gear_b": {"material": "brass"},
           "core": {"material": "resonance", "finish": ["glow"]}, "hatch": {"material": "enamel", "finish": ["primer", "rivets"]},
           "drill_shaft": {"material": "engine_bronze", "finish": ["rivets"]}, "bit": chrome,
           "bit_flutes": {"material": "blackened_iron", "finish": ["heat"]},
           "torso": enamel, "belt": {"material": "brass"}, "scapular": violet, "mantle": enamel, "hood": enamel, "hood_lining": violet,
           "lantern": {"material": "resonance", "finish": ["glow"]}, "lens": violet,
           "hopper": {"material": "engine_bronze", "finish": ["rivets"]}, "spoil": {"material": "rusted_iron"},
           "censer": {"material": "brass"}, "censer_slits": {"material": "ember", "finish": ["glow"]},
           # the Lay-brother
           "lb_body": {"material": "engine_bronze"}, "lb_roller": chrome, "lb_robe": enamel, "lb_hood": enamel,
           "lb_eye": {"material": "resonance", "finish": ["glow"]}, "lb_arm": enamel, "lb_drill": chrome}
    for side in SIDES:
        out[f"tread_{side}"] = {"material": "blackened_iron", "finish": ["rivets"]}
        out[f"tread_{side}_top"] = {"material": "cast_iron"}
        out[f"tread_{side}_bottom"] = {"material": "cast_iron"}
        for i in range(len(WHEELS)):
            out[f"wheel_{side}_{i}"] = chrome
        out[f"arm_{side}"] = enamel
        out[f"arm_{side}_fore"] = enamel
    for i in range(LINKS):
        out[f"chain_{i}"] = {"material": "steel"}
    return out


def main() -> None:
    from drill_abbot_moves import choreo, effects, lay_choreo, lay_effects
    geo, lay = model(), lay_brother()
    write(HERE, {"drill_abbot.geo.json": geo, "lay_brother.geo.json": lay, "drill_abbot.materials.json": materials(),
                 "drill_abbot.animation.json": {"format_version": "1.8.0", "animations": {}},
                 "drill_abbot.choreo.json": choreo(geo["minecraft:geometry"][0]),
                 "drill_abbot.effects.json": effects(),
                 "lay_brother.choreo.json": lay_choreo(lay["minecraft:geometry"][0]),
                 "lay_brother.effects.json": lay_effects()})


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    main()
