#!/usr/bin/env python3
"""Build the Selenarch's drafts from its plan (docs/bosses/26-selenarch.md, Model and Animations).

    python3 tools/textures/boss_drafts/selenarch_rig.py && python3 tools/textures/boss_drafts/selenarch_assets.py

Writes ``selenarch.geo.json``, ``selenarch.materials.json``, an empty ``selenarch.animation.json`` (every clip is
choreographed: ``selenarch_clips.py``), ``selenarch.choreo.json`` and ``selenarch.effects.json`` (``selenarch_fx.py``)
beside this file. Safe to run again. Model pixels, y up, hooves at 0, front -z, its left at +x.

The Weightless Juggernaut: a lunar ram nine blocks at the shoulder (144 px), the horn tops near twelve, fifteen nose
to tail, in pale anorthosite plates laid like weathered fleece over slate hide, two curled horns of black impact glass
ringed with light, and basalt cloven hooves.

- ``body``: the barrel (72 x 64 x 150 with its crown, belly, brisket and rump) in hide. ``plate_1`` .. ``plate_8``
  hang from it, staggered over the back and flanks in mirrored pairs (odd its left, even its right; 1/2 the
  shoulders, 3/4 the mid flanks, 5/6 the rear back, 7/8 the haunches). Each is a breakable part (BossParts zone, a
  fall breaks it) and has ``plate_N_stump`` beside it (under ``body``), the torn fleece roots BossWear shows once it
  is gone, over the bared hide.
- ``neck`` > ``head`` (skull, muzzle, nose: one rigid piece with the neck as its parent, so a bowed head never
  folds into it) > ``brow`` (the brow shield, the ramming face, x0.2 and never broken), ``eyes`` (two dim lamps,
  glow), ``jaw``, and ``horn_l`` / ``horn_r``: spirals of 14 segments tapering 16 to 6 px,
  up, back, down behind the cheek and forward, the tips flaring out. Each horn carries ``horn_l_ring_1`` .. ``_4``
  (root to tip): the glowing bands GlowStrength lights one per phase (all four in Perigee). ``horn_l_stump`` /
  ``horn_r_stump`` (under ``head``) show when a horn snaps (the left does in phase 3).
- Legs ``leg_fl``, ``leg_fr``, ``leg_bl``, ``leg_br`` (thigh, from the hip) > ``shin_*`` (from the knee or hock) >
  ``hoof_*`` (cloven, from the fetlock). Built hanging, the fore knees a touch forward and the hind hocks back, so
  ``selenarch_clips.stand`` solves them in their plane (``geo_rig.two_bone``'s sense) and plants the hooves.
- ``tail``: a stub of fleece.
"""
from __future__ import annotations

import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_build import cube, rod  # noqa: E402
from geo_rig import bone, geometry, write  # noqa: E402

MODEL = "selenarch"
BODY = (0.0, 112.0, 0.0)  # the barrel's pivot
SIDES = {"l": 1, "r": -1}  # its left is +x in the file
# Legs: (x sign, z sign); each leg's hip, knee (or hock) and fetlock as (y, z) with x = 24 * sign.
LEGS = {"fl": (1, -1), "fr": (-1, -1), "bl": (1, 1), "br": (-1, 1)}
LEG_X = 24.0
JOINTS = {"f": ((96.0, -52.0), (48.0, -55.0), (10.0, -52.0)),   # fore: knee a touch forward
          "b": ((100.0, 52.0), (46.0, 60.0), (10.0, 52.0))}     # hind: hock back
# Plates: name: (side, centre (x, y, z), roll about z for the left one). Odd on its left, even on its right.
PLATE_SLOTS = {1: (16.0, 146.0, -38.0, 24.0), 3: (39.0, 116.0, -8.0, 68.0),
               5: (16.0, 146.0, 24.0, 24.0), 7: (39.0, 121.0, 56.0, 64.0)}
HORN_SEGMENTS = 14
REACH, LIFT = -18.0, 14.0  # the head and horns stand this far forward of the neck's root (z) and above the barrel
HORN_RINGS = (2, 5, 8, 11)  # the segments each glowing band sits on, root to tip


def joints_of(leg: str):
    """Hip, knee and fetlock of a leg (x, y, z)."""
    sx, _ = LEGS[leg]
    hip, knee, fet = JOINTS[leg[0]]
    return (sx * LEG_X, *hip), (sx * LEG_X, *knee), (sx * LEG_X, *fet)


def body_bones() -> list[dict]:
    barrel = [cube((0, 110, 0), (72, 56, 150)),        # the barrel
              cube((0, 141, 0), (60, 6, 136)),         # its crown, up to the shoulder (144)
              cube((0, 79, 0), (58, 6, 128)),          # the belly
              cube((0, 106, -79), (56, 44, 8)),        # the brisket
              cube((0, 114, 79), (58, 46, 8))]         # the rump
    return [bone("root", None, (0, 0, 0), []), bone("body", "root", BODY, barrel)]


def plate_cubes(cx: float, cy: float, cz: float, s: int) -> list[dict]:
    """A fleece plate (40 x 14 x 36, unrolled): a weathered slab, a crown on it and a lump of older growth, mirrored
    by side ``s`` so the pair's cubes match size for size (they share one skin)."""
    return [cube((cx, cy - 2.5, cz), (40, 9, 36)), cube((cx - 1 * s, cy + 4.5, cz + 1), (32, 5, 28)),
            cube((cx + 7 * s, cy + 7.5, cz - 5), (12, 2, 10))]


def stump_cubes(cx: float, cy: float, cz: float, s: int) -> list[dict]:
    """What a fall leaves of a plate: its torn roots, low and ragged over the hide."""
    return [cube((cx - 9 * s, cy - 5, cz - 6), (14, 4, 12)), cube((cx + 8 * s, cy - 5.5, cz + 7), (12, 3, 14)),
            cube((cx + 1 * s, cy - 4.5, cz - 1), (8, 5, 8)), cube((cx - 12 * s, cy - 6, cz + 11), (8, 2, 8))]


def plate_bones() -> list[dict]:
    out = []
    for n, (px, py, pz, roll) in PLATE_SLOTS.items():
        for side, s in SIDES.items():
            k = n if s > 0 else n + 1
            cx = px * s
            out.append(bone(f"plate_{k}", "body", (cx, py, pz), plate_cubes(cx, py, pz, s), rotation=(0, 0, roll * s)))
            out.append(bone(f"plate_{k}_stump", "body", (cx, py, pz), stump_cubes(cx, py, pz, s),
                            rotation=(0, 0, roll * s)))
    return out


def horn_path(s: int) -> list[tuple[float, float, float]]:
    """The horn's centre line, 15 points: from the top of the head up and back over, down behind the cheek, forward
    under it and up past the eye, 400 degrees round a centre beside the head, the radius swelling then closing and
    the line flaring out sideways, so no coil touches the one inside it."""
    cy, cz = 142.0 + LIFT, -100.0 + REACH
    pts = []
    for i in range(HORN_SEGMENTS + 1):
        u = i / HORN_SEGMENTS
        phi = math.radians(150.0 - 400.0 * u)
        r = 32.0 + 8.0 * math.sin(math.pi * u) - 12.0 * u
        x = 17.0 + 30.0 * u
        pts.append((s * x, cy + r * math.sin(phi), cz + r * math.cos(phi)))
    return pts


def thickness(i: int) -> float:
    return 16.0 - 10.0 * i / (HORN_SEGMENTS - 1)


def horn_segment(a, b, thick: float, lap: float = 0.18) -> dict:
    """One segment, run a little past both ends so the outside of the curl never opens a gap."""
    d = [q - p for p, q in zip(a, b)]
    return rod(tuple(p - lap * c for p, c in zip(a, d)), tuple(q + lap * c for q, c in zip(b, d)), thick)


def horn_bones() -> list[dict]:
    out = []
    for side, s in SIDES.items():
        pts = horn_path(s)
        name = f"horn_{side}"
        segs = [horn_segment(pts[i], pts[i + 1], thickness(i)) for i in range(HORN_SEGMENTS)]
        out.append(bone(name, "head", pts[0], segs))
        for j, i in enumerate(HORN_RINGS, 1):
            seg = segs[i]
            t = thickness(i) + 1.5
            band = cube(tuple(o + sz / 2 for o, sz in zip(seg["origin"], seg["size"])), (t, t, 2.0),
                        tuple(seg.get("rotation", (0, 0, 0))))
            out.append(bone(f"{name}_ring_{j}", name, pts[i], [band]))
        # What a snapped horn leaves: the root segment and half the next, torn.
        stump = [horn_segment(pts[0], pts[1], thickness(0)),
                 horn_segment(pts[1], tuple((p + q) / 2 for p, q in zip(pts[1], pts[2])), thickness(1) - 1)]
        out.append(bone(f"{name}_stump", "head", pts[0], stump))
    return out


def head_bones() -> list[dict]:
    z, u = REACH, LIFT
    a, b = (0.0, 116.0, -62.0), (0.0, 132.0 + u, -100.0 + z)  # the neck, narrower than it is deep
    pitch = math.degrees(math.atan2(b[1] - a[1], a[2] - b[2]))
    neck = [cube(tuple((p + q) / 2 for p, q in zip(a, b)), (24, 36, math.dist(a, b)), (-pitch, 0, 0))]
    brow = [cube((0, 140 + u, -126 + z), (44, 30, 18)),                # the brow shield
            cube((0, 154 + u, -121 + z), (36, 4, 12))]                 # its crest
    face = [cube((0, 134 + u, -112 + z), (34, 28, 30)),          # the skull, behind the shield
            cube((0, 117 + u, -134 + z), (24, 20, 26)),          # the muzzle, hung under it
            cube((0, 121 + u, -147.5 + z), (18, 9, 1))]          # the nose
    eyes = [cube((s * 17.25, 132 + u, -110 + z), (0.5, 3, 5)) for s in (1, -1)]
    jaw = [cube((0, 105.5 + u, -133 + z), (20, 5, 24))]
    return [bone("neck", "body", (0, 124, -66), neck),
            bone("head", "neck", (0, 134 + u, -102 + z), face),
            bone("brow", "head", (0, 134 + u, -102 + z), brow),
            bone("eyes", "head", (0, 132 + u, -110 + z), eyes),
            bone("jaw", "head", (0, 109 + u, -122 + z), jaw)]


def leg_bones() -> list[dict]:
    out = []
    for leg in LEGS:
        hip, knee, fet = joints_of(leg)
        x = hip[0]
        top = (x, hip[1] + (8 if leg[0] == "f" else 2), hip[2])  # the thigh's top runs up into the barrel
        hind = leg[0] == "b"
        out.append(bone(f"leg_{leg}", "body", hip, [rod(top, knee, 26 if hind else 24),
                                                   cube(knee, (20, 12, 20))]))
        out.append(bone(f"shin_{leg}", f"leg_{leg}", knee, [rod(knee, fet, 16),
                                                           cube((x, fet[1] + 3, fet[2]), (14, 6, 14))]))
        fz = fet[2] - 1.0
        out.append(bone(f"hoof_{leg}", f"shin_{leg}", fet, [
            cube((x - 4.25, 5, fz), (7.5, 10, 18)), cube((x + 4.25, 5, fz), (7.5, 10, 18)),  # the cloven toes
            cube((x, 8, fz + 9.5), (6, 3, 3))]))                                              # the dewclaws
    return out


def tail_bones() -> list[dict]:
    return [bone("tail", "body", (0, 130, 76), [cube((0, 124, 84), (20, 18, 14)), cube((0, 117, 90), (12, 8, 6))])]


def model() -> dict:
    bones = body_bones() + plate_bones() + head_bones() + horn_bones() + leg_bones() + tail_bones()
    return geometry(MODEL, bones, 16, 14, 6)


# -- materials -------------------------------------------------------------------------------------------------------

# Its ramps (hex, darkest first), for tools/textures/palette.json: until they are added there, selenarch_assets.py
# lends them to the painter. anorthosite: the highland rock, cream to dove grey; hide: slate to charcoal;
# impact_glass: black to deep teal, glossy; mare_basalt: the dark sea-floor basalt of its hooves.
RAMPS = {
    "anorthosite": ["57554f", "6f6c66", "88857d", "a29e94", "bcb7aa", "d3cdbd", "e7e1cf"],
    "hide": ["1e2023", "292c30", "35393e", "42474d", "50565d", "60676f"],
    "impact_glass": ["06090a", "0b1517", "102124", "142e32", "1a3c41", "234d53", "3a6b70", "6a9ea0"],
    "mare_basalt": ["131416", "1c1e21", "25282b", "2f3236", "3a3e43", "474c52"],
}
BASE = {"anorthosite": 0.62, "hide": 0.45, "impact_glass": 0.38, "mare_basalt": 0.42}  # skin.BASE
CALM = {"impact_glass": 0.35}  # skin.CALM: polished glass mottles little
SWATCH = {"anorthosite": "hewn_stone", "hide": "felted_wool", "mare_basalt": "slag_crust"}  # skin.SWATCH

HIDE = {"material": "hide", "cracks": "wound", "blood": "ender"}  # dead of the vacuum: it bleeds the star's teal
FLEECE = {"material": "anorthosite"}
GLASS = {"material": "impact_glass"}
LIT = {"material": "impact_glass", "finish": ["glow", "hot"], "cracks": "none"}
BASALT = {"material": "mare_basalt"}


def materials() -> dict:
    out = {"root": HIDE, "body": HIDE, "neck": HIDE, "head": HIDE, "brow": FLEECE, "jaw": HIDE, "eyes": LIT,
           "tail": FLEECE}
    for n in range(1, 9):
        out[f"plate_{n}"] = FLEECE if n % 2 else {**FLEECE, "same": f"plate_{n - 1}"}
        out[f"plate_{n}_stump"] = FLEECE if n % 2 else {**FLEECE, "same": f"plate_{n - 1}_stump"}
    for side in SIDES:
        mirror = side == "r"
        out[f"horn_{side}"] = {**GLASS, "same": "horn_l"} if mirror else GLASS
        out[f"horn_{side}_stump"] = {**GLASS, "same": "horn_l_stump"} if mirror else GLASS
        for j in range(1, len(HORN_RINGS) + 1):
            out[f"horn_{side}_ring_{j}"] = {**LIT, "same": f"horn_l_ring_{j}"} if mirror else LIT
    for leg in LEGS:
        out[f"leg_{leg}"] = HIDE
        out[f"shin_{leg}"] = HIDE
        out[f"hoof_{leg}"] = BASALT
    return out


def main() -> None:
    from selenarch_clips import choreo
    from selenarch_fx import effects
    geo = model()
    write(HERE, {f"{MODEL}.geo.json": geo, f"{MODEL}.materials.json": materials(),
                 f"{MODEL}.animation.json": {"format_version": "1.8.0", "animations": {}},
                 f"{MODEL}.choreo.json": choreo(), f"{MODEL}.effects.json": effects()})


if __name__ == "__main__":
    main()
