#!/usr/bin/env python3
"""Build the Ooze Regent's drafts from its plan (docs/bosses/02-ooze-regent.md, Model and Animations).

    python3 tools/textures/boss_drafts/ooze_regent_rig.py && python3 tools/textures/bosses.py --only ooze_regent

Writes ``ooze_regent.geo.json``, ``gel_cork.geo.json`` (its add), ``ooze_regent.materials.json`` (both models'), an
empty ``ooze_regent.animation.json`` (every clip is choreographed, in ``ooze_regent_clips.py``), both models'
``.choreo.json`` and ``ooze_regent.effects.json`` beside this file, which ``bosses.py`` paints (sky slime, and earth
slime as the ``_earth`` variant) and bakes into the mod. Safe to run again. Model pixels, y up, front -z, feet at 0.

A sounding pool that drank Resonance for a hundred years and kept it: one drop of see-through slime 4 blocks wide
and 3 of gel, its heart a clot of gel round the Resonance it drank, and slime crystals grown up through its cap
like a crown (3.65 blocks). What it swallowed floats inside: a pick, the anvil, an apprentice's femur and skull. No
brass, no clockwork: everything it is, is slime.

The drop is built of layers: each a squircle of crossed boxes whose width follows its profile (``girth``: tucked at
the foot, straight walls, a round crown), cut into three tiers where it wobbles, with bulges sagging off it. Its look
is ``gel`` + ``layered`` (one calm shade a face) in the shell "body", so ``geo_paint`` clears every face inside it
and the stack draws as one shell.

- ``root`` > ``aim`` (the GeoModel's yaw toward the target for Surge, Sky Slam and Subsume, so the body's own yaw stays
  on quarter turns) > ``gel``: the whole body's squash and stretch, by scale about its foot, and its slosh (position).
  ``wob``, ``mid_wob`` and ``top_wob`` are the jiggle: only the ambient ``gel`` loop keys them, a wobble that runs up
  the tiers under every other clip. Its tiers telescope by scale about their own feet (never by moving apart):
  ``base`` (to 26, two bulges, on ``skirt``, the puddle it sits in), ``mid`` (to 38, a bulge at the back) > ``top``
  (the cap to 49, slumped askew) > ``crown`` (the slime crystals, askew too). Springs on ``mid`` and ``top`` (in the
  choreography) make every lean carry through and wobble out.
- ``rind_{front,back,left,right}``: the base's firmer skin on the flat of each side, a strip a layer up to 22,
  lying ``on`` the body. A gape slides the front rind 22 down into the ground, showing the clear gel and the nucleus
  behind it. The open face is always the front: the Regent turns a quarter turn at a time to bring its front to the
  face it opens, so its part boxes stay square. Drips run down the rinds (``drip_<side><n>``, whose ``_bead`` swells
  and falls in the ambient loop), so a gape takes them down too; strands hang off the bulges (``drip_sag1``, 2).
  ``septum``: a membrane lying flat in the skirt that stands up across the middle for a Half-Clench.
- ``nucleus``: the weak point, a lobed clot of dense gel at chest height with Resonance forking through it, beating
  in the ambient loop; it races through a clench tell, flares as it wakes and slides out the front as it dies.
- ``pod_1`` .. ``pod_8`` > ``pod_bulb``: the Sky Slam's pseudopod, rooted in the top tier under ``aim`` (so it reaches
  for the target and inherits no squash), scaled to nothing except in that clip. It grows straight up into the sky,
  then curls over in an even arc, every joint bending alike, and its bulb comes down on the target.
- ``flotsam`` > ``pick`` > ``pick_head``, ``anvil``, ``femur``, ``skull`` > ``skull_eyes``; ``bubbles`` >
  ``bubble_1`` .. ``bubble_6``, which rise and pop in the ambient ``gel`` loop.

``l``/left is +x in the file, as GeckoLib mirrors it (the Mossback Engine's rule).
"""
from __future__ import annotations

import json
import math
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
BASE_H, MID_H = 26.0, 12.0  # where the mid tier stands (the base's top) and its height: the top tier's foot at 38
POD = (8, 20.0, 40.0)  # the Sky Slam's pseudopod: its segments, each one's length, and where it roots (y)
NUCLEUS_Y = 16.0  # the nucleus's centre, at chest height in the base
CROWN = [(0, 9.0), (51, 6.0), (103, 7.5), (154, 5.5), (206, 5.5), (257, 7.5), (309, 6.0)]
"""The crown's crystals round the cap: each one's bearing (degrees from the front, toward the left) and height."""
SIDES = {"front": (0, -1), "back": (0, 1), "left": (1, 0), "right": (-1, 0)}  # (x, z) normals: front -z, left +x
RIND_H = 22.0  # the rinds' height: the base's walls, below its shoulder
DOME = (31.0, 30.0)  # the body's half-widths at its widest (x, z): a drop 62 by 60
LAYERS = {"base": [(0, 2), (2, 6), (6, 12), (12, 17), (17, 22), (22, 26)], "mid": [(26, 30), (30, 34), (34, 38)],
          "top": [(38, 42), (42, 46), (46, 49)]}
"""Each tier's layers of the dome, bottom to top: one drop, cut in three where it wobbles."""
TIER_AT = {"base": (0.0, 0.0), "mid": (1.0, -1.0), "top": (2.5, -2.0)}  # each tier's centre (x, z): the cap slumps askew
BULGES = {  # lumps sagging off the drop, so it isn't a perfect one: centre (x, z), half-widths, layers (y0, y1, girth)
    "base": [((22, -21), (10, 10), [(13, 17, 0.85), (17, 22, 1.0), (22, 27.5, 0.9), (27.5, 30.5, 0.6)]),
             ((-23, 17), (9, 11), [(10, 14, 0.8), (14, 19, 1.0), (19, 24, 0.9), (24, 27.5, 0.6)])],
    "mid": [((-14, 12), (12, 11), [(27, 31.5, 0.9), (31.5, 35.5, 1.0), (35.5, 39.5, 0.75)])],
}
SKIRT = (35.0, 34.0, 1.5)  # the puddle it sits in: a squircle's half-widths and its depth
LOBES = [((-18, 0.5, -36.5), (16, 1, 6)), ((22, 0.5, 36.5), (18, 1, 5)), ((37.5, 0.5, 8), (6, 1, 20)),
         ((-37, 0.5, -14), (5, 1, 14))]  # where the puddle has run further
CROWN_AT = (2.5, 49.0, -2.0)  # the crown's foot on the cap; it sits askew (``crown`` bone's rest turn)
SAGS = {"sag1": (28.0, 13.0, -27.0, 5.0), "sag2": (-28.5, 10.0, 23.0, 4.0)}
"""Strands hanging off the bulges that overhang the base: where each leaves the bulge's underside, and how long."""
DRIPS = {"front": [(-16.0, 12.0), (10.0, 16.0)], "back": [(-6.0, 11.0)], "left": [(13.0, 14.0)],
         "right": [(-15.0, 15.0)]}  # each rind's drips: where along the face, and how low each runs before its bead
BUBBLES = [(-18, 6, -10, 2.0), (20, 8, 14, 2.5), (-6, 4, 18, 1.5), (16, 31, -12, 2.0), (-14, 33, 10, 1.5),
           (4, 44, -6, 1.5)]  # x, y, z, size: three in the base, two in the mid tier, one in the top


def bone(name: str, parent: str | None, pivot, cubes: list[dict], rotation=None) -> dict:
    out = {"name": name, "pivot": [round(float(v), 3) for v in pivot]}
    if parent:
        out["parent"] = parent
    if rotation is not None and any(abs(r) > 1e-9 for r in rotation):
        out["rotation"] = [round(float(v), 3) for v in rotation]
    if cubes:
        out["cubes"] = cubes
    return out


def girth(y: float) -> float:
    """The drop's width at height y, a fraction of its widest: tucked in at the foot, straight walls, a round crown."""
    if y < 4:
        return 0.92 + 0.02 * y
    return 1.0 if y <= 9 else math.sqrt(max(0.0, 1 - ((y - 9) / 42) ** 2))


def layer(cx: float, cz: float, rx: float, rz: float, y0: float, y1: float, f: float) -> list[dict]:
    """One layer of a rounded lump: a squircle f * (rx, rz) across, of crossed boxes (three, or two when it's small)."""
    ax, az = rx * f, rz * f
    shapes = ((1.0, 0.62), (0.62, 1.0), (0.84, 0.84)) if min(ax, az) >= 6 else ((1.0, 0.7), (0.7, 1.0))
    return [cube((cx, (y0 + y1) / 2, cz), (max(1, round(2 * ax * sx)), y1 - y0, max(1, round(2 * az * sz))))
            for sx, sz in shapes]


def tier(name: str) -> list[dict]:
    """A tier's slice of the drop and the bulges that sag off it."""
    cx, cz = TIER_AT[name]
    out = [c for y0, y1 in LAYERS[name] for c in layer(cx, cz, *DOME, y0, y1, girth((y0 + y1) / 2))]
    for (bx, bz), (rx, rz), layers in BULGES.get(name, []):
        out += [c for y0, y1, f in layers for c in layer(bx, bz, rx, rz, y0, y1, f)]
    return out


def rind(nx: int, nz: int) -> tuple[list[dict], float]:
    """A rind: a strip of firm skin over each of the base's layers below its shoulder, lying on the flat of the
    squircle's side and half a pixel into it (so it never lies in the face's plane), and how far out the outermost
    strip reaches."""
    strips, reach = [], 0.0
    for y0, y1 in LAYERS["base"]:
        if y1 > RIND_H:
            break
        f = girth((y0 + y1) / 2)
        out = (DOME[0] if nx else DOME[1]) * f
        wide = round(2 * 0.62 * (DOME[1] if nx else DOME[0]) * f)
        at, size = out + 0.25, (1.5, y1 - y0, wide) if nx else (wide, y1 - y0, 1.5)
        strips.append(cube((nx * at, (y0 + y1) / 2, 0) if nx else (0, (y0 + y1) / 2, nz * at), size))
        reach = max(reach, out + 1.0)
    return strips, reach


def gel_bones() -> list[dict]:
    """The drop in three tiers on its puddle, the rinds on the base's walls, the drips and sags."""
    rx, rz, deep = SKIRT
    skirt = layer(0, 0, rx, rz, 0, deep, 1.0) + [cube(c, s) for c, s in LOBES]
    bones = [bone("aim", "root", (0, 0, 0), []), bone("gel", "aim", (0, 0, 0), []), bone("wob", "gel", (0, 0, 0), []),
             bone("base", "wob", (0, 0, 0), tier("base")), bone("skirt", "base", (0, 0, 0), skirt)]
    for name, (nx, nz) in SIDES.items():
        strips, reach = rind(nx, nz)
        bones.append(bone(f"rind_{name}", "base", (nx * DOME[0], 0, nz * DOME[1]), strips))
        # Drips run down the rind from its top edge, just off its outermost strip, so a gape carries them down with
        # it; each bead swells and falls.
        for i, (along, foot) in enumerate(DRIPS[name], 1):
            x, z = (along, nz * (reach + 0.5)) if nz else (nx * (reach + 0.5), along)
            run = (2.5, RIND_H - foot, 1) if nz else (1, RIND_H - foot, 2.5)
            bones.append(bone(f"drip_{name}{i}", f"rind_{name}", (x, RIND_H, z),
                              [cube((x, (RIND_H + foot) / 2, z), run),
                               cube((x, RIND_H - 0.5, z), (3.5 if nz else 1.5, 1, 3.5 if nx else 1.5))]))
            bones.append(bone(f"drip_{name}{i}_bead", f"drip_{name}{i}", (x, foot, z),
                              [cube((x, foot - 1.25, z), (3, 2.5, 3))]))
    for name, (x, y, z, length) in SAGS.items():  # strands off the overhanging bulges, each with its bead
        bones.append(bone(f"drip_{name}", "base", (x, y, z), [cube((x, y - length / 2, z), (2, length, 2))]))
        bones.append(bone(f"drip_{name}_bead", f"drip_{name}", (x, y - length, z),
                          [cube((x, y - length - 1.25, z), (3, 2.5, 3))]))
    # The septum lies flat in the skirt until a Half-Clench stands it up (scale y 11: 22 high), so nothing hangs below
    # the floor in a picture of it.
    bones.append(bone("septum", "base", (0, 0, 0), [cube((0, 1, 0), (58, 2, 1))]))
    bones.append(bone("mid_wob", "wob", (0, BASE_H, 0), []))
    bones.append(bone("mid", "mid_wob", (0, BASE_H, 0), tier("mid")))
    y0 = BASE_H + MID_H
    bones.append(bone("top_wob", "mid", (0, y0, 0), []))
    bones.append(bone("top", "top_wob", (0, y0, 0), tier("top")))
    cx, cy, cz = CROWN_AT
    bones.append(bone("crown", "top", CROWN_AT, crown(cy, cx, cz), rotation=(-6, 0, 9)))
    bones.append(bone("bubbles", "wob", (0, 0, 0), []))
    for i, (x, y, z, s) in enumerate(BUBBLES, 1):
        bones.append(bone(f"bubble_{i}", "bubbles", (x, y, z), [cube((x, y, z), (s, s, s))]))
    return bones


BEAD_FEET = {**{f"{side}{i}": foot for side, drips in DRIPS.items() for i, (_, foot) in enumerate(drips, 1)},
             **{name: y - length for name, (_, y, _, length) in SAGS.items()}}
"""Every bead's height (its foot), by name, for the ambient loop's fall to the ground."""


def crown(y: float, cx: float = 0.0, cz: float = 0.0) -> list[dict]:
    """Slime crystals grown up through the cap (Tinkers' budding slime crystals), each leaning out from the middle,
    the tallest at the front, with a small one between each pair."""
    out = []
    for i, (bearing, h) in enumerate(CROWN):
        for b, size, r, tilt in ((bearing, (2.5, h, 2.5), 8.0, 16.0),
                                 (bearing + 180 / len(CROWN), (1.5, h * 0.5, 1.5), 9.5, 24.0)):
            dx, dz = math.sin(math.radians(b)), -math.cos(math.radians(b))
            t = math.radians(tilt)
            up = (dx * math.sin(t), math.cos(t), dz * math.sin(t))
            half = size[1] / 2 - 0.5  # each sits half a pixel into the cap
            centre = (cx + dx * r + up[0] * half, y + up[1] * half, cz + dz * r + up[2] * half)
            out.append(cube(centre, size, (-dz * tilt, 0, dx * tilt)))
    return out


def pod_bones() -> list[dict]:
    """The pseudopod: segments tapering from 24 to 16 wide, each overlapping the next so a bend never opens a gap,
    and a heavy bulb at its tip."""
    n, length, y0 = POD
    out, parent = [], "aim"
    for i in range(n):
        y, w = y0 + i * length, 24 - 8 * i / (n - 1)
        out.append(bone(f"pod_{i + 1}", parent, (0, y, 0), [cube((0, y + length / 2, 0), (w, length + 3, w))]))
        parent = f"pod_{i + 1}"
    y = y0 + n * length
    out.append(bone("pod_bulb", parent, (0, y, 0), [cube((0, y + 7, 0), (26, 14, 26)), cube((0, y + 7, 0), (20, 18, 20))]))
    return out


def nucleus_bones() -> list[dict]:
    """A lobed clot of dense gel (a rounded box: three slabs crossed through a core) with Resonance forking in it."""
    y = NUCLEUS_Y
    return [bone("nucleus", "wob", (0, y, 0), [cube((0, y, 0), (10, 10, 10)), cube((0, y, 0), (12, 7, 7)),
                                               cube((0, y, 0), (7, 12, 7)), cube((0, y, 0), (7, 7, 12)),
                                               cube((3.5, y + 4.5, -2.5), (4, 4, 4))])]


def flotsam_bones() -> list[dict]:
    return [
        bone("flotsam", "wob", (0, 0, 0), []),
        bone("pick", "flotsam", (13, 13, 9), [cube((13, 13, 9), (1.5, 11, 1.5))], rotation=(0, 25, 30)),
        bone("pick_head", "pick", (13, 18.5, 9), [cube((13, 18.5, 9), (10, 1.5, 2)), cube((8.25, 17.75, 9), (1.5, 1.5, 1.5)),
                                                  cube((17.75, 17.75, 9), (1.5, 1.5, 1.5))]),
        bone("anvil", "flotsam", (-14, 0, 11), [cube((-14, 1, 11), (9, 2, 6)), cube((-14, 3.5, 11), (5, 3, 3.5)),
                                                cube((-14, 6.5, 11), (11, 3, 5)), cube((-20.5, 6.75, 11), (2.5, 2, 3)),
                                                cube((-22.25, 7, 11), (1.5, 1.5, 2))], rotation=(0, 20, 0)),
        bone("femur", "flotsam", (9, 9, -13), [cube((9, 9, -13), (1.5, 9, 1.5)), cube((9, 13.75, -13), (3, 2, 2)),
                                               cube((9, 4.25, -13), (2.5, 2, 2.5))], rotation=(70, 15, 0)),
        bone("skull", "flotsam", (-9, 4, -16), [cube((-9, 6.5, -16), (5, 4.5, 5.5)), cube((-9, 3.5, -17.25), (4, 1.5, 3))],
             rotation=(-12, 35, 18)),
        bone("skull_eyes", "skull", (-9, 6, -18.75), [cube((-10.25, 6, -18.75), (1, 1, 0.5)),
                                                      cube((-7.75, 6, -18.75), (1, 1, 0.5)),
                                                      cube((-9, 4.75, -18.75), (0.5, 1, 0.5))]),
    ]


def geometry(name: str, bones: list[dict], width: float, height: float, offset: float) -> dict:
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.exile_frontier.{name}", "texture_width": 64, "texture_height": 64,
                        "visible_bounds_width": width, "visible_bounds_height": height,
                        "visible_bounds_offset": [0, offset, 0]},
        "bones": bones}]}


def regent() -> dict:
    return geometry("ooze_regent", [bone("root", None, (0, 0, 0), [])] + gel_bones() + nucleus_bones() + pod_bones() + flotsam_bones(),
                    6, 5, 2)


def cork() -> dict:
    """A gel cork: a squat gel dome round a knot of the Regent's clot, a slime crystal sticking 3 px out of its top
    (what it seats with), and two dark eyes in its front, as the plan's Adds draws it."""
    return geometry("gel_cork", [
        bone("root", None, (0, 0, 0), []),
        bone("body", "root", (0, 0, 0), [cube((0, 3, 0), (10, 6, 10)), cube((0, 0.75, 0), (12, 1.5, 12))]),
        bone("top", "body", (0, 6, 0), [cube((0, 7.5, 0), (6, 3, 6))]),
        bone("knot", "body", (0, 4, 0), [cube((0, 4, 0), (4, 4, 4))]),
        bone("crystal", "body", (0, 8, 0), [cube((0.5, 10.5, 0), (2, 5, 2), (0, 0, 12)),
                                            cube((-1.25, 9.5, 0.5), (1, 2.5, 1), (8, 0, -20))]),
        bone("eyes", "body", (0, 4.5, -5.25), [cube((-1.75, 4.5, -5.25), (1, 1.5, 0.5)),
                                               cube((1.75, 4.5, -5.25), (1, 1.5, 0.5))]),
    ], 1.5, 1.5, 0.4)


def materials() -> dict:
    # The drop's tiers and puddle are one shell (geo_paint clears where they cover each other); the pseudopod is
    # another, its segments and bulb.
    gel = {"material": "sky_slime", "finish": ["gel", "layered"], "cracks": "none", "shell": "body"}
    pod = {"material": "sky_slime", "finish": ["gel", "layered"], "cracks": "none", "shell": "pod"}
    rind = {"material": "sky_slime", "finish": ["gel", "layered", "dense"], "cracks": "none"}
    still = {"cracks": "none"}  # what it swallowed doesn't crack with it
    heart = {"material": "sky_slime", "finish": ["dense", "lightning"]}  # clotted gel, Resonance forking through it
    crystal = {"material": "sky_slime", "finish": ["frost", "worn"]}  # slime crystal: opaque, faceted, sparkling
    out = {"gel": gel, "bubbles": {"material": "glass", "finish": ["gel"], "cracks": "none"}, "septum": rind,
           "nucleus": heart, "crown": crystal, "pod_1": pod, "pod_bulb": {**rind, "shell": "pod"},
           "pick": {"material": "wood", **still}, "pick_head": {"material": "iron", "finish": ["rust"], **still},
           "anvil": {"material": "cast_iron", "finish": ["rust"], **still}, "femur": {"material": "bone", **still},
           "skull": {"material": "bone", **still}, "skull_eyes": {"material": "ink", **still},
           # the gel cork's own bones
           "body": gel, "knot": heart, "crystal": crystal, "eyes": {"material": "ink"}}
    for side in SIDES:  # a rind lies on the body: the drop hides its inner faces, so it reads as a skin, not a box
        out[f"rind_{side}"] = {**rind, "on": "body"}
        for i in range(1, len(DRIPS[side]) + 1):
            out[f"drip_{side}{i}_bead"] = rind
    return out


def main() -> None:
    from ooze_regent_clips import cork_choreo, regent_choreo
    from ooze_regent_fx import cork_effects, effects
    files = {"ooze_regent.geo.json": regent(), "gel_cork.geo.json": cork(), "ooze_regent.materials.json": materials(),
             "ooze_regent.animation.json": {"format_version": "1.8.0", "animations": {}},
             "ooze_regent.choreo.json": regent_choreo(), "gel_cork.choreo.json": cork_choreo(),
             "ooze_regent.effects.json": effects(), "gel_cork.effects.json": cork_effects()}
    for name, data in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    main()
