#!/usr/bin/env python3
"""Build Kaplan's drafts from his plan (docs/bosses/23-kaplan.md, Model and Animations).

    python3 tools/textures/boss_drafts/kaplan_rig.py && python3 tools/textures/bosses.py --only kaplan

Writes ``kaplan.geo.json``, ``kaplan.materials.json``, an empty ``kaplan.animation.json`` (every clip is
choreographed) and ``kaplan.choreo.json`` (his clips from ``kaplan_clips.py``) beside this file, which ``bosses.py``
paints and bakes into the mod. Safe to run again.

**The rig is built at 19 blocks and drawn at scale 2** (``KaplanGeoModel``), so with the 2x skin every texel on screen
is 1/16 block, as the world's are. Rig pixels, y up from the floor, front at -z, his left at +x; 8 rig pixels make a
block on screen. Upright he would stand 38 blocks to his hood; stooped 15 degrees at the waist (the torso's rest turn)
his hood is at about 35 and the clamp's vents at 38.

The look (the approved sheet, ``docs/art/kaplans-keep/concept_kaplan.png``): a hooded giant in soot-black cloth and
leather, a sling strap across him and a gilded buckle, iron bands at the knees and shins; a clay mask with ember eye
slits and a three-bar breath vent, set back in the hood's brim; on his back a squat beehive dome of packed earth
(the charcoal clamp) in three iron hoops, its seams glowing, turf on it, three vents on its crown; and a bearded
felling axe, haft as long as he is tall, its edge hot.

Bones the fight shows or hides (``KaplanGeoModel``): ``fire`` (the burning stack, shown as the earth sheds from
phase 3) is hidden at rest, as is ``face`` (under the mask, when it breaks). Crack zones (``bosses.CRACKS``)
are the clamp's earth, the three hoops, the mask, the axe's beard and the fire; his legs and hands wound and weep
embers. The feet are posed by the stride in game (the server's footfalls), so every clip here keys the legs only
where the body leaves its feet: kneeling, brought low, the Fall and the Climb.
"""
from __future__ import annotations

import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_build import cube  # noqa: E402
from geo_rig import bone  # noqa: E402
from kaplan_clips import clips  # noqa: E402

MODEL = "kaplan"
SIDES = {"left": 1, "right": -1}
STOOP = 15.0  # degrees the torso leans forward at rest
CLAMP_Z = 54.0  # the clamp's middle: the dome sits on his back and rises over his shoulders, the hood set in its front
CLAMP_Y, CLAMP_W, CLAMP_H, CLAMP_D = 222.0, 184.0, 132.0, 128.0  # the dome's middle height and its full size


def dags(y: float, xs: list[float], z: float, side: bool = False) -> list[dict]:
    """A ragged hem: diamond points along a panel's foot, half of each hanging below it."""
    if side:
        return [cube((z, y, x), (4, 10, 10), (45, 0, 0)) for x in xs]
    return [cube((x, y, z), (10, 10, 4), (0, 0, 45)) for x in xs]


def strap(a, b, thick: float) -> dict:
    """A band from a to b across his front: a cube along y turned about z into the line (``rod`` lies along z, whose
    box UV wastes most of the sheet on a long thin band), leaned back about x to follow the chest."""
    dx, dy, dz = (q - p for p, q in zip(a, b))
    length = math.hypot(dx, dy)
    mid = tuple((p + q) / 2 for p, q in zip(a, b))
    return cube(mid, (thick, length, thick), (math.degrees(math.atan2(dz, length)), 0.0,
                                               -math.degrees(math.atan2(dx, -dy))))


def legs() -> list[dict]:
    out = []
    for name, s in SIDES.items():
        x = 38.0 * s
        out += [
            # the thigh's top sunk in the hips' box, clear of his torso as he leans into a blow
            bone(f"{name}_thigh", "hips", (x, 136, 0), [cube((x, 100, 0), (44, 56, 44))]),
            bone(f"{name}_knee_band", f"{name}_thigh", (x, 76, 0), [cube((x, 77, 0), (48, 10, 48))]),
            bone(f"{name}_shin", f"{name}_thigh", (x, 72, 0), [cube((x, 42, 0), (38, 60, 38))]),
            bone(f"{name}_shin_band", f"{name}_shin", (x, 52, 0), [cube((x, 52, 0), (42, 6, 42))]),
            bone(f"{name}_foot", f"{name}_shin", (x, 12, 0), [
                cube((x, 6, -6), (46, 12, 56)),                 # the boot, six blocks by seven on screen
                cube((x, 18, 0), (44, 12, 44))]),               # its cuff
            bone(f"{name}_toecap", f"{name}_foot", (x, 6, -33), [cube((x, 5, -33.5), (46.5, 10, 2.5))]),
        ]
    return out


def body() -> list[dict]:
    out = [
        bone("hips", "root", (0, 136, 0), [cube((0, 136, 0), (100, 28, 56))]),
        bone("belt", "hips", (0, 146, 0), [cube((0, 146, 0), (106, 10, 62)), cube((-47, 136, -22), (14, 18, 10))]),
        bone("buckle", "belt", (0, 146, -31), [cube((0, 146, -31.5), (16, 14, 3))]),
        bone("skirt_front", "hips", (0, 150, -30), [cube((0, 124, -30), (90, 52, 4)),
                                                   *dags(98, [-36, -18, 0, 18, 36], -30)]),
        bone("skirt_back", "hips", (0, 150, 30), [cube((0, 124, 30), (90, 52, 4)), *dags(98, [-36, -18, 0, 18, 36], 30)]),
    ]
    for name, s in SIDES.items():
        x = 57.0 * s
        out.append(bone(f"skirt_{name}", "hips", (55.0 * s, 150, 0), [
            cube((x, 124, 0), (4, 52, 58)), *dags(98, [-18, 0, 18], x, side=True)], rotation=(0, 0, -4 * s)))
    out += [
        bone("torso", "hips", (0, 150, 0), [cube((0, 170, -4), (124, 40, 56)), cube((0, 217, 0), (156, 54, 76))],
             rotation=(STOOP, 0, 0)),
        bone("mantle", "torso", (0, 240, 0), [  # clear of his arms as they swing forward and in for a blow
            cube((0, 240, 15), (146, 14, 50)), cube((0, 240, -27), (106, 14, 34)), *dags(232, [-42, -21, 0, 21, 42], -44)]),
        bone("strap", "torso", (0, 200, -38), [strap((62, 242, -39), (-50, 168, -37), 9)]),  # ends over the belt
    ]
    return out


def head() -> list[dict]:
    """The hood sunk low between his shoulders, the dome rising behind it, its brim standing proud of the clay mask."""
    return [
        bone("hood", "torso", (0, 214, -14), [
            cube((0, 238, -22), (56, 52, 56)),                  # the hood
            cube((0, 220, -12), (76, 14, 66)),                  # its cowl over the shoulders
            cube((0, 263, -52), (56, 6, 6)),                    # the brim, over the mask
            cube((-25, 239, -52), (6, 44, 6)), cube((25, 239, -52), (6, 44, 6))], rotation=(-10, 0, 0)),
        bone("hood_peak", "hood", (0, 264, -4), [cube((0, 268, 4), (26, 14, 34), (-18, 0, 0)),
                                                 cube((0, 273, 20), (14, 8, 14), (-30, 0, 0))]),
        bone("mask", "hood", (0, 238, -50), [cube((0, 238, -51), (38, 28, 2))]),
        bone("veil", "hood", (0, 224, -48), [cube((0, 210, -48), (40, 28, 4)), *dags(196, [-14, 0, 14], -48)]),
        bone("mask_eyes", "mask", (0, 242, -52.25), [
            cube((-9, 244, -52.25), (10, 4, 0.5)), cube((9, 244, -52.25), (10, 4, 0.5)),
            *[cube((x, 230, -52.25), (2.5, 8, 0.5)) for x in (-6, 0, 6)]]),
        bone("face", "hood", (0, 238, -50.5), [cube((0, 238, -50.5), (36, 26, 1))]),
        bone("face_eyes", "face", (0, 243, -51.25), [cube((-8, 243, -51.25), (6, 3, 0.5)),
                                                     cube((8, 243, -51.25), (6, 3, 0.5))]),
    ]


# The clamp's earth in slabs, ground up, each sized to the dome at its middle (a ball bulging over his shoulders):
# (bone, slabs as (bottom, top)). Phase 3 sheds the cap and the middle, phase 4 the base.
LAYERS = [("clamp_base", [(156, 172), (172, 190), (190, 236)]),  # the equator one slab: the ball barely curves there
          ("clamp_mid", [(236, 256), (256, 272)]),
          ("clamp_cap", [(272, 284), (284, 292)])]
# Slabs at his shoulders' height are a cross of two boxes, the ball's outline there, so the corners where his upper arms
# and pauldrons swing (x 79 out, z up to 27) stay empty: (bottom, top) of each.
CROSSED = {(190, 236), (236, 256)}
WIDE, DEEP = 0.42, 0.78  # the crossed slab's wide box's share of the depth, and the deep box's share of the width
# Each hoop bands one plain slab and goes with its layer: (layer, slab bottom, slab top).
HOOPS = [("clamp_base", 172, 190), ("clamp_mid", 256, 272), ("clamp_cap", 272, 284)]
# Turf on the ledges each slab leaves above the next: (layer, x, y, z, w, h, d).
TURF = [("clamp_base", 91.75, 228, 70, 1.5, 8, 16), ("clamp_base", -91.75, 222, 40, 1.5, 8, 18),
        ("clamp_base", 30, 226, 118.25, 18, 8, 1.5), ("clamp_base", -40, 204, 118.25, 14, 6, 1.5),
        ("clamp_mid", 78, 256.75, 44, 12, 1.5, 12), ("clamp_mid", -78, 256.75, 70, 12, 1.5, 12),
        ("clamp_mid", 20, 256.75, 108, 16, 1.5, 8), ("clamp_mid", 60, 272.75, 70, 16, 1.5, 14),
        ("clamp_mid", -58, 272.75, 40, 14, 1.5, 12), ("clamp_cap", -38, 284.75, 60, 12, 1.5, 10)]


def dome(bottom: float, top: float) -> tuple[float, float]:
    """The dome's half width and half depth at the middle of the slab from ``bottom`` to ``top``."""
    rise = ((bottom + top) / 2 - CLAMP_Y) / (CLAMP_H / 2)
    share = math.sqrt(max(0.09, 1.0 - rise * rise))
    return CLAMP_W / 2 * share, CLAMP_D / 2 * share


def hoop(bottom: float, top: float) -> list[dict]:
    """An iron band round one slab: four strips on its faces (a ring as one box would spend a slab's top on the
    sheet)."""
    hw, hd = dome(bottom, top)
    y, z = (bottom + top) / 2, CLAMP_Z
    return [cube((0, y, z - hd - 1.5), (2 * hw + 6, 6, 3)), cube((0, y, z + hd + 1.5), (2 * hw + 6, 6, 3)),
            cube((hw + 1.5, y, z), (3, 6, 2 * hd)), cube((-hw - 1.5, y, z), (3, 6, 2 * hd))]


def clamp() -> list[dict]:
    """The charcoal clamp: a dome of packed earth on a burning stack, wider than his shoulders, its seams glowing,
    bound in three iron hoops, turf on its ledges, three vents on its crown. Each hoop and the turf go with their
    layer."""
    out = [bone("clamp", "torso", (0, 156, CLAMP_Z), [], rotation=(-STOOP, 0, 0))]  # set level on his stooped back
    for name, slabs in LAYERS:
        cubes = []
        for bottom, top in slabs:
            hw, hd = dome(bottom, top)
            y, h = (bottom + top) / 2, top - bottom
            if (bottom, top) in CROSSED:
                cubes += [cube((0, y, CLAMP_Z), (round(2 * hw), h, round(2 * hd * WIDE))),
                          cube((0, y, CLAMP_Z), (round(2 * hw * DEEP), h, round(2 * hd)))]
            else:
                cubes.append(cube((0, y, CLAMP_Z), (round(2 * hw), h, round(2 * hd))))
        out.append(bone(name, "clamp", (0, slabs[0][0], CLAMP_Z), cubes))
        out.append(bone(f"{name}_turf", name, (0, slabs[0][0], CLAMP_Z),
                        [cube((x, y, z), (w, h, d)) for layer, x, y, z, w, h, d in TURF if layer == name]))
    for i, (layer, bottom, top) in enumerate(HOOPS):
        out.append(bone(f"hoop_{i}", layer, (0, (bottom + top) / 2, CLAMP_Z), hoop(bottom, top)))
    for i, (x, z) in enumerate([(-34, 44), (0, 60), (34, 46)]):
        base = 292 if x == 0 else 284
        out.append(bone(f"vent_{i}", "clamp_cap", (x, base, z), [cube((x, base + 9, z), (14, 18, 14))]))
        out.append(bone(f"vent_{i}_glow", f"vent_{i}", (x, base + 18, z), [cube((x, base + 18.25, z), (9, 0.5, 9))]))
    out.append(bone("fire", "clamp", (0, 190, CLAMP_Z), [
        cube((0, 230, CLAMP_Z), (110, 40, 70)), cube((-28, 266, 50), (24, 24, 24)), cube((22, 272, 62), (20, 36, 20)),
        cube((0, 262, 36), (18, 16, 18))]))
    return out


def arms() -> list[dict]:
    """Shoulders under the mantle; arms that hang to his knees (the stoop is undone at the shoulder, so they hang
    plumb); great gloved hands, the thumb on the inside."""
    out = []
    for name, s in SIDES.items():
        x = 100.0 * s
        out += [
            bone(f"{name}_upper_arm", "torso", (98.0 * s, 236, 0), [cube((x, 211, 0), (38, 60, 38))],
                 rotation=(-STOOP, 0, -4 * s)),
            bone(f"{name}_pauldron", f"{name}_upper_arm", (x, 236, 0), [cube((x + 2 * s, 238, 0), (46, 18, 48))]),
            bone(f"{name}_forearm", f"{name}_upper_arm", (x, 181, 0), [cube((x, 152, 0), (42, 58, 42))]),
            bone(f"{name}_bracer", f"{name}_forearm", (x, 136, 0), [cube((x, 136, 0), (46, 20, 46))]),
            bone(f"{name}_hand", f"{name}_forearm", (x, 123, 0), [
                cube((x, 104, 0), (44, 38, 44)), cube((x - 26 * s, 108, -10), (8, 22, 14)),
                cube((x, 81, -4), (40, 8, 34))]),
        ]
    return out


def axe() -> list[dict]:
    """The felling axe in his right fist, edge forward: an oak haft as long as he is tall (32 blocks on screen), shod
    and banded in iron, a broad bit whose beard hooks down and back, its edge hot."""
    x = -126.0
    return [
        bone("axe", "right_hand", (x, 104, 0), [cube((x, 128, 0), (12, 256, 12))]),
        bone("axe_fittings", "axe", (x, 104, 0), [
            cube((x, 5, 0), (16, 10, 16)), cube((x, 150, 0), (15, 6, 15)), cube((x, 196, 0), (15, 6, 15)),
            cube((x, 257, 0), (14, 4, 14))]),
        bone("axe_head", "axe", (x, 232, 0), [
            cube((x, 232, 0), (18, 32, 20)), cube((x, 233, -24), (8, 28, 28)), cube((x, 230, -58), (8, 44, 40))]),
        bone("axe_edge", "axe_head", (x, 222, -81), [cube((x, 222, -81), (8.5, 72, 6))]),
        bone("axe_beard", "axe_head", (x, 208, -66), [cube((x, 194, -66), (8, 28, 28)), cube((x, 184, -48), (8, 10, 8))]),
    ]


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), [])] + legs() + body() + head() + clamp() + arms() + axe()
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.exile_frontier.{MODEL}", "texture_width": 64, "texture_height": 64,
                        "visible_bounds_width": 24, "visible_bounds_height": 24, "visible_bounds_offset": [0, 10, 0]},
        "bones": bones}]}


CLOTH = {"material": "deepslate", "finish": ["soot", "stitching"]}
FLESH = {"material": "deepslate", "finish": ["soot"], "cracks": "wound", "blood": "ember"}  # wounds weep embers
LEATHER = {"material": "leather", "finish": ["soot", "stitching"]}
GLOVE = {"material": "leather", "finish": ["soot"], "cracks": "wound", "blood": "ember"}
HOOD = {"material": "slag", "finish": ["soot"]}
IRON = {"material": "iron", "finish": ["soot", "rivets"]}
EARTH = {"material": "peat", "finish": ["cracks"]}  # glowing seams between the packed earth
GLOW = {"material": "ember", "finish": ["glow"]}
TURF_SKIN = {"material": "foliage"}


def materials() -> dict:
    out = {"root": CLOTH, "hips": CLOTH, "belt": LEATHER, "buckle": {"material": "gold"}, "skirt_front": CLOTH,
           "skirt_back": CLOTH, "torso": CLOTH, "mantle": CLOTH, "strap": LEATHER,
           "hood": HOOD, "hood_peak": HOOD, "mask": {"material": "fired_clay", "finish": ["soot"]}, "mask_eyes": GLOW,
           "face": {"material": "ash", "finish": ["soot"], "cracks": "wound", "blood": "ember"}, "face_eyes": GLOW,
           "clamp": EARTH, "clamp_base": EARTH, "clamp_mid": EARTH, "clamp_cap": EARTH,
           "clamp_base_turf": TURF_SKIN, "clamp_mid_turf": TURF_SKIN, "clamp_cap_turf": TURF_SKIN,
           "veil": HOOD, "fire": {"material": "ember", "finish": ["glow", "hot"]},
           "axe": {"material": "wood", "finish": ["soot"]}, "axe_fittings": IRON, "axe_head": {"material": "iron", "finish": ["soot"]},
           "axe_edge": {"material": "ember", "finish": ["glow", "hot"]}, "axe_beard": {"material": "iron", "finish": ["soot"]}}
    for i in range(3):
        out.update({f"hoop_{i}": IRON, f"vent_{i}": {"material": "blackened_iron", "finish": ["soot"]},
                    f"vent_{i}_glow": GLOW})
    for name in SIDES:
        out.update({f"skirt_{name}": CLOTH, f"{name}_thigh": FLESH, f"{name}_knee_band": IRON, f"{name}_shin": FLESH,
                    f"{name}_shin_band": IRON, f"{name}_foot": LEATHER, f"{name}_toecap": IRON,
                    f"{name}_upper_arm": CLOTH, f"{name}_pauldron": LEATHER, f"{name}_forearm": CLOTH,
                    f"{name}_bracer": LEATHER, f"{name}_hand": GLOVE})
    # His right side wears his left side's skin cube for cube (their cubes match), so a giant fits one 2048 sheet.
    for bone_name in [b for b in out if b.startswith("right_") or b == "skirt_right"]:
        out[bone_name] = {**out[bone_name], "same": bone_name.replace("right", "left")}
    return out


def choreo() -> dict:
    """Springs for what trails: the skirt panels on the hips, the vents on the clamp, the hood a little behind his
    stoop; and the axe hanging from his fist where no clip holds it."""
    springs = {f"skirt_{p}": {"driver": "hips", "stiffness": 40, "damping": 5, "gain": 0.12, "limit": 22,
                              "axes": [1, 0, 1]} for p in ("front", "back", "left", "right")}
    for i in range(3):
        springs[f"vent_{i}"] = {"driver": "torso", "stiffness": 90, "damping": 6, "gain": 0.05, "limit": 8,
                                "axes": [1, 0, 1]}
    springs["hood"] = {"driver": "torso", "stiffness": 70, "damping": 7, "gain": 0.06, "limit": 10, "axes": [1, 1, 0]}
    return {"_doc": "Kaplan's clips as key poses (tools/textures/anim.py), written by kaplan_rig.py from "
                    "kaplan_clips.py. Impact frames match the server's (KaplanAxe, KaplanEntity, KaplanStride); a clip's "
                    "marks are those timings for tools/textures/geo_viewer.",
            "model": MODEL, "fps": 20, "springs": springs, "clips": clips()}


def effects() -> dict:
    """What his clips throw off on their own clock (``anim_fx.py``), his own particles only (Exile Frontier's
    ``kaplan`` set). The server sends what lands and what the arena does: the ember lane, the char where the axe
    bites, the sawdust of a plunged foot, the lava of the Fall."""
    fx = lambda name: f"exile_frontier:kaplan/{name}"
    vents = {"vents": {f"vent_{i}": [0, 18, 0] for i in range(3)}, "edge": {"axe_edge": [0, 0, 0]}}
    puff = lambda t, n=1: {"t": t, "particle": fx("ember"), "from": "vents", "count": n, "spread": 0.3, "up": 0.08}
    return {"_doc": "What each Kaplan clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx plays "
                    "it). Written by kaplan_rig.py. Seconds; points are model pixels from each bone's pivot.",
            "points": vents,
            "clips": {
                "idle": [puff(2.6, 2), {"t": 2.9, "particle": fx("char_flake"), "from": "vents", "count": 1,
                                         "spread": 0.4, "up": 0.05}],
                "walk": [puff(0.05), puff(1.05)],
                "rise": [{"t": [0.6, 3.4], "every": 0.4, "particle": fx("char_flake"), "from": "vents", "count": 2,
                          "spread": 0.5, "up": 0.06}, puff(3.5, 4)],
                "fell": [{"t": [0.5, 1.3], "every": 0.1, "particle": fx("ember"), "from": "edge", "count": 1,
                          "spread": 0.4, "speed": 0.02},
                         {"t": 1.76, "particle": fx("sawdust"), "from": "edge", "count": 18, "spread": 0.6,
                          "speed": 0.25, "up": 0.1}],
                "axe_wrench": [{"t": 0.6, "particle": fx("sawdust"), "from": "edge", "count": 12, "spread": 0.5,
                                "speed": 0.2, "up": 0.12}],
                "death": [{"t": [0.0, 3.5], "every": 0.25, "particle": fx("ember"), "from": "vents", "count": 3,
                           "spread": 0.6, "up": 0.1}]}}


def main() -> None:
    files = {f"{MODEL}.geo.json": model(), f"{MODEL}.materials.json": materials(),
             f"{MODEL}.animation.json": {"format_version": "1.8.0", "animations": {}},
             f"{MODEL}.choreo.json": choreo(), f"{MODEL}.effects.json": effects()}
    for name, data in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    main()
