#!/usr/bin/env python3
"""Build the Cannon Walker's drafts from its plan (docs/bosses/14-cannon-walker.md, Model and Animations).

    python3 tools/textures/boss_drafts/cannon_walker_rig.py && python3 tools/textures/bosses.py --only cannon_walker

Writes ``cannon_walker.geo.json``, ``cannon_walker.materials.json``, an empty ``cannon_walker.animation.json`` (every
clip is choreographed: ``cannon_walker_moves.py``), ``cannon_walker.choreo.json`` and ``cannon_walker.effects.json``
beside this file. Safe to run again. Model pixels, y up, feet at 0, front -z (the barrel's way).

Range engine No. 2: a white-enamel gun deck carried 74 px (4.6 blocks) up on four heron legs, so players walk under
it; 8 blocks to the mortar collars, 11.5 nose to tail with the barrel.

- ``hull`` (pivot 84 up): keel, deck, a sloped glacis, three bronze armour bands, the faded violet corps ``numerals``
  ("2") on both sides.
- ``turret`` turns on y (the synced yaw): ``rangefinder`` across its brow with ``lenses`` (Resonance, they brighten as
  it locks), ``mantlet`` (the front plate, hung from its top bolts; ``bolt_0..3`` pop in turn when it sheds),
  ``breech`` at its back with ``louvre_0..2`` (hot iron glows on the glow sheet only) and the fuze ``hatch``, and the
  steam ``whistle``. ``cradle`` turns on x (the synced elevation; -x raises the gun) and carries ``barrel`` (jacket,
  tube, bands, muzzle brake; it recoils along +z).
- ``mortar_l`` / ``mortar_r`` on the rear corners, each with its ``_bore`` (heat glow) and a ``_stump`` the game shows
  when a well is wrecked. l is its left, +x in the file (GeckoLib mirrors it).
- Four legs ``leg_fl``, ``leg_fr``, ``leg_bl``, ``leg_br``: each built pointing forward (-z) from its hip and turned
  out by its hip's rest yaw toward its foot, so a key's y swings it fore and aft and x pitches it in its own plane:
  ``leg_*`` (hip block; y), ``leg_*_thigh`` (x: its 44 px rod rising outward 50 degrees to a knee 118 up, with a
  violet ``_ram``), ``leg_*_shin`` (x: a chrome rod down 114 px in a violet ``_sleeve``), ``leg_*_foot`` (x: the spade foot)
  and ``leg_*_spade`` (the blade folded up its heel, turned down to dig in).
"""
from __future__ import annotations

import math
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube, rod  # noqa: E402
from geo_rig import bone, geometry, write  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
HULL_Y = 84.0
CLEARANCE = 74.0  # the keel's underside
TURRET = (0.0, 98.0, -10.0)
CRADLE = (0.0, 110.0, -16.0)
MUZZLE_Z = -118.0
MORTAR = (17.0, 98.0, 24.0)
LEGS = {"fl": (1, -1), "fr": (-1, -1), "bl": (1, 1), "br": (-1, 1)}  # (x sign, z sign)
HIP = (24.0, HULL_Y, 28.0)  # its x and z take the leg's signs
FOOT = (64.0, 6.0, 56.0)  # the ankle at rest
KNEE_RISE, KNEE_OUT = 34.0, 28.3
REACH = math.hypot(FOOT[0] - HIP[0], FOOT[2] - HIP[2])  # hip to ankle, level
THIGH = math.hypot(KNEE_OUT, KNEE_RISE)
SHIN = math.hypot(REACH - KNEE_OUT, HIP[1] + KNEE_RISE - FOOT[1])


def hip(leg: str) -> tuple[float, float, float]:
    sx, sz = LEGS[leg]
    return (sx * HIP[0], HIP[1], sz * HIP[2])


def yaw(leg: str) -> float:
    """The hip's rest turn about y that points the leg's forward (-z) at its foot (geo_preview.rot's sense)."""
    sx, sz = LEGS[leg]
    dx, dz = sx * (FOOT[0] - HIP[0]), sz * (FOOT[2] - HIP[2])
    return math.degrees(math.atan2(-dx, -dz))


def leg_bones(leg: str) -> list[dict]:
    """One leg, built as if it pointed straight forward from its hip; the hip's rest yaw turns it out."""
    hx, hy, hz = hip(leg)
    s = lambda reach, y: (hx, y, hz - reach)  # a point ``reach`` out along the leg, at height y
    knee, ankle = s(KNEE_OUT, hy + KNEE_RISE), s(REACH, FOOT[1])
    name = f"leg_{leg}"
    out = [bone(name, "hull", (hx, hy, hz), [cube((hx, hy, hz), (12, 12, 12)), cube((hx, hy, hz), (14, 6, 14))],
                rotation=(0, yaw(leg), 0))]
    ram_a, ram_b = s(4, hy - 3), s(KNEE_OUT * 0.7, hy + KNEE_RISE * 0.7 - 4)
    out.append(bone(name + "_thigh", name, (hx, hy, hz), [rod((hx, hy, hz), knee, 8)]))
    out.append(bone(name + "_ram", name + "_thigh", ram_a, [rod(ram_a, ram_b, 4), cube(ram_a, (5, 5, 5))]))
    sleeve_end = tuple(k + (a - k) * 0.42 for k, a in zip(knee, ankle))
    out.append(bone(name + "_shin", name + "_thigh", knee, [cube(knee, (12, 12, 12)), rod(knee, ankle, 7)]))
    out.append(bone(name + "_sleeve", name + "_shin", knee, [rod(knee, sleeve_end, 11), cube(sleeve_end, (12, 2, 12))]))
    ax, ay, az = ankle
    out.append(bone(name + "_foot", name + "_shin", ankle,
                    [cube((ax, ay + 1, az), (8, 8, 8)), cube((ax, 2, az - 2), (20, 4, 24)), cube((ax, 4.5, az - 2), (14, 1, 18)),
                     cube((ax, 1.5, az - 15), (16, 3, 3))]))  # ankle ball, spade sole, its ridge, the toe lip
    heel = (ax, 4.0, az + 10)
    out.append(bone(name + "_spade", name + "_foot", heel, [cube((ax, 9.0, az + 11), (16, 10, 2))], rotation=(-20, 0, 0)))
    return out


def numeral(sx: float) -> list[dict]:
    """The corps' faded stencil "2" on one side of the deck: five strokes, a pixel and a half thick."""
    x, z0, y0 = sx * 24.25, 8.0, 84.0
    w, h, t = 6.0, 10.0, 1.5
    strokes = [(0, h - t / 2, w, t), (w / 2 - t / 2, h * 0.75, t, h / 2 - t), (0, h / 2, w, t),
               (-w / 2 + t / 2, h * 0.25, t, h / 2 - t), (0, t / 2, w, t)]
    return [cube((x, y0 + dy, z0 - sx * dz), (0.5, hh, ww)) for dz, dy, ww, hh in strokes]


def hull() -> list[dict]:
    deck = [cube((0, 77, 0), (32, 6, 56)), cube((0, 89, 0), (48, 18, 72)),
            cube((0, 90, -38.5), (44, 2, 18), (38, 0, 0)), cube((0, 99, 22), (30, 2, 18))]
    bands = [cube((0, 89, z), (50, 20, 4)) for z in (-24.0, 0.0, 24.0)]
    bands += [cube((sx * 24.5, 81, z), (1.5, 2, 70)) for sx in (-1, 1) for z in (0.0,)]  # the deck's lower rub strakes
    return [bone("root", None, (0, 0, 0), []), bone("hull", "root", (0, HULL_Y, 0), deck),
            bone("hull_bands", "hull", (0, HULL_Y, 0), bands),
            bone("numerals", "hull", (0, HULL_Y, 0), numeral(1) + numeral(-1))]


def turret() -> list[dict]:
    tx, ty, tz = TURRET
    body = [cube((0, 106, tz), (32, 16, 32)), cube((6, 116, -2), (12, 4, 12)), cube((6, 118.5, -2), (8, 1, 8)),
            cube((0, 99, tz), (34, 2, 34))]  # the turret, its cupola and hatch ring, the turret race
    out = [bone("turret", "hull", TURRET, body)]
    out.append(bone("rangefinder", "turret", (0, 117, -22),
                    [cube((0, 117, -22), (44, 6, 6))] + [cube((sx * 23, 117, -22), (7, 9, 9)) for sx in (-1, 1)]
                    + [cube((0, 115, -18), (8, 3, 4))]))
    out.append(bone("lenses", "rangefinder", (0, 117, -26.5), [cube((sx * 23, 117, -26.75), (5, 5, 0.5)) for sx in (-1, 1)]))
    out.append(bone("mantlet", "turret", (0, 116, -28),
                    [cube((0, 104, -28), (36, 24, 4)), cube((0, 110, -30.5), (16, 16, 1)),
                     cube((0, 117, -28), (38, 2, 5))]))
    for i, (sx, y) in enumerate(((-1, 114), (1, 114), (-1, 94), (1, 94))):
        out.append(bone(f"bolt_{i}", "turret", (sx * 15, y, -30.5),
                        [cube((sx * 15, y, -30.5), (3, 3, 1.5)), cube((sx * 15, y, -31.5), (1.5, 1.5, 1))]))
    out.append(bone("breech", "turret", (0, 106, 11), [cube((0, 106, 11), (16, 16, 10)), cube((0, 106, 16.25), (17, 17, 0.5))]))
    for i, y in enumerate((102.0, 106.0, 110.0)):
        out.append(bone(f"louvre_{i}", "breech", (0, y, 16.75), [cube((0, y, 16.75), (13, 2, 1))]))
    out.append(bone("hatch", "breech", (0, 114, 15), [cube((0, 114.5, 11), (12, 1.5, 8)), cube((0, 115.5, 8), (4, 1, 1))]))
    out.append(bone("whistle", "turret", (-10, 114, 2),
                    [cube((-10, 117, 2), (2, 6, 2)), cube((-10, 121, 2), (4, 4, 4)), cube((-10, 123.25, 2), (5, 0.5, 5))]))
    cx, cy, cz = CRADLE
    out.append(bone("cradle", "turret", CRADLE, [cube(CRADLE, (12, 10, 12)), cube(CRADLE, (20, 4, 4))]))
    barrel = [cube((0, cy, -30), (12, 12, 20)), cube((0, cy, -76), (10, 10, 72)), cube((0, cy, -115), (14, 14, 6)),
              cube((0, cy, -60), (11, 11, 2)), cube((0, cy, -88), (11, 11, 2)), cube((0, cy - 7, -33), (4, 4, 26))]
    barrel += [cube((sx * 8.5, cy, -115), (3, 6, 4)) for sx in (-1, 1)]  # the muzzle brake's ports
    out.append(bone("barrel", "cradle", CRADLE, barrel))
    return out


def mortars() -> list[dict]:
    out = []
    for side, sx in (("l", 1), ("r", -1)):
        mx, my, mz = sx * MORTAR[0], MORTAR[1], MORTAR[2]
        name = f"mortar_{side}"
        out.append(bone(name, "hull", (mx, my, mz),
                        [cube((mx, my + 2, mz), (18, 4, 18)), cube((mx, my + 14, mz), (14, 24, 14)),
                         cube((mx, my + 26, mz), (16, 4, 16)), cube((mx, my + 8, mz), (15, 2, 15))],
                        rotation=(-8, 0, sx * 8)))
        out.append(bone(name + "_bore", name, (mx, my + 28, mz), [cube((mx, my + 28.25, mz), (9, 0.5, 9))]))
        out.append(bone(name + "_stump", "hull", (mx, my, mz),
                        [cube((mx, my + 2, mz), (18, 4, 18)), cube((mx, my + 7, mz), (14, 6, 14))]
                        + [cube((mx + dx, my + 10.5 + h / 2, mz + dz), (4, h, 4))
                           for dx, dz, h in ((-5, -5, 5), (5, -4, 3), (4, 5, 6), (-5, 5, 2))]))
    return out


def model() -> dict:
    bones = hull() + turret() + mortars()
    for leg in LEGS:
        bones += leg_bones(leg)
    return geometry("cannon_walker", bones, 10, 9, 4)


def materials() -> dict:
    enamel = {"material": "enamel", "finish": ["chipped"]}
    violet = {"material": "void_violet"}
    out = {"root": enamel, "hull": enamel, "hull_bands": {"material": "engine_bronze", "finish": ["rivets"]},
           "numerals": {"material": "void_violet", "cracks": "none"}, "turret": enamel, "rangefinder": violet,
           "lenses": {"material": "resonance", "finish": ["glow"]}, "mantlet": enamel,
           "breech": {"material": "steel", "finish": ["heat"]}, "hatch": {"material": "steel", "finish": ["heat"]},
           "whistle": {"material": "brass"}, "cradle": {"material": "engine_bronze"}, "barrel": {"material": "chrome"}}
    for i in range(4):
        out[f"bolt_{i}"] = {"material": "chrome"}
    for i in range(3):
        out[f"louvre_{i}"] = {"material": "steel", "finish": ["heat"]}
    for side in "lr":
        out[f"mortar_{side}"] = enamel
        out[f"mortar_{side}_bore"] = {"material": "blackened_iron", "finish": ["heat"]}
        out[f"mortar_{side}_stump"] = {"material": "enamel", "finish": ["chipped", "soot"]}
    for leg in LEGS:
        out[f"leg_{leg}"] = violet
        out[f"leg_{leg}_thigh"] = {"material": "chrome"}
        out[f"leg_{leg}_shin"] = {"material": "chrome"}
        out[f"leg_{leg}_ram"] = violet
        out[f"leg_{leg}_sleeve"] = violet
        out[f"leg_{leg}_foot"] = {"material": "engine_bronze", "finish": ["rivets"]}
        out[f"leg_{leg}_spade"] = {"material": "steel", "finish": ["worn"]}
    return out


def main() -> None:
    from cannon_walker_moves import choreo, effects
    geo = model()
    write(HERE, {"cannon_walker.geo.json": geo, "cannon_walker.materials.json": materials(),
                 "cannon_walker.animation.json": {"format_version": "1.8.0", "animations": {}},
                 "cannon_walker.choreo.json": choreo(geo["minecraft:geometry"][0]),
                 "cannon_walker.effects.json": effects()})


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    main()
