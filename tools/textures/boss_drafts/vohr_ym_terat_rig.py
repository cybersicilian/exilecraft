#!/usr/bin/env python3
"""Build Vohr Ym Terat's drafts from her plan (docs/bosses/24-vohr-ym-terat.md, Model and Animations).

    python3 tools/textures/boss_drafts/vohr_ym_terat_rig.py && python3 tools/textures/bosses.py --only vohr_ym_terat

Writes ``vohr_ym_terat.geo.json``, ``vohr_ym_terat.materials.json``, an empty ``vohr_ym_terat.animation.json`` (every
clip is choreographed) and ``vohr_ym_terat.choreo.json`` (its clips from ``vohr_ym_terat_clips.py``) beside this file,
which ``bosses.py`` paints and bakes into the mod. Safe to run again. In model pixels, y up from the floor, the front at
-z, her left at +x.

Ian, 2026-12-03: "a blazingly white, towering persona of death, with a reaper, moves in stretching, unnatural, haunting
ways, and has a golden phantom of the opera mask affixed to a shadowy mass by a long golden spike"; and of the first
draft: "Doesn't look polished, threatening, or ornate enough" and "that nail driving the mask into her face just ain't
right". So: a dancer six blocks tall, en pointe on legs far too long, in a gilt-edged coat with a dagged hem, pointed
pauldrons, a great ruff, every white part full bright (``wraith_white`` with ``glow``; the motley in ``harlequin``
lozenges on bodice, sleeves and tights; ``gilt`` rims on coat and plates); where her head should be, a heap of shadow
(``umbra``) run through from below by a long gold spike that rises out of it as a spire, a gold sunburst at its back,
the gold half-mask held to the shadow's face by a clasp over the brow to the spike (a reliquary, not a nail); gold
talons; and a reaper's scythe taller than she is. The bones her moves stretch are kept apart from what rides on them,
so a stretch never squashes the mask:

- ``waist`` stretches (scale y) and ``chest`` is its sibling, moved up by the same amount (``clips.torso``);
- ``neck`` (a column of shadow) stretches and ``shade`` is its sibling, moved up with it (``clips.neck``);
- ``*_forearm`` and ``*_shin`` stretch with what hangs off them (long hands, long feet): that is the look.

Breakable parts (BossParts, VohrYmTeratEntity): ``mask`` (a weak spot), ``spike`` (its hitbox on ``spike_tail``, the
spire over her head), ``blade``; their ``_stump`` bones show once they are destroyed (BossWear). ``held_spike`` is the
spike in her left fist, drawn up out of her shadow, shown only while Pierce has it out (VohrYmTeratGeoModel).
"""
from __future__ import annotations

import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_build import cube, ring, rod  # noqa: E402
from vohr_ym_terat_clips import clips  # noqa: E402
from kneel import apply as kneeling  # noqa: E402

SIDES = {"left": 1, "right": -1}
MODEL = "vohr_ym_terat"


def bone(name: str, parent: str | None, pivot, cubes: list[dict], rotation=None) -> dict:
    out = {"name": name, "pivot": [round(float(v), 3) for v in pivot]}
    if parent:
        out["parent"] = parent
    if rotation is not None:
        out["rotation"] = [round(float(v), 3) for v in rotation]
    if cubes:
        out["cubes"] = cubes
    return out


def dags(y: float, xs: list[float], z: float, side: bool = False) -> list[dict]:
    """A dagged hem: diamond points along a panel's foot, half of each hanging below it. ``side`` for a panel that runs
    front to back (its points along z)."""
    if side:
        return [cube((z, y, x), (1.25, 2, 2), (45, 0, 0)) for x in xs]
    return [cube((x, y, z), (2, 2, 1.25), (0, 0, 45)) for x in xs]


def fan(i: int, s: int) -> tuple[float, float, float]:
    """Where pleat ``i`` of a tail hangs: how far along the hem side its top is, its slant in degrees, and how far it
    stands out (every other pleat proud, so the cloth falls in folds). ``s`` 0 for the back, else the side's sign."""
    return (2.6 * i, 5.5 * i, 0.5 * (i % 2)) if s == 0 else (0.5 + 2.4 * i, 5.0 * i, 0.5 * (i % 2 == 0))


def pleat(i: int, s: int, down: float, size: tuple[float, float, float], turn: float = 0.0) -> dict:
    """A piece of pleat ``i``, ``down`` from the tail's waist along the pleat's slant: ``size`` is across the cloth,
    down it and through it."""
    at, slant, out = fan(i, s)
    r = math.radians(slant)
    along, y = at + down * math.sin(r), 51.0 - down * math.cos(r)
    if s == 0:
        return cube((along, y, 3.5 + out), size, (0, 0, -slant + turn))
    return cube(((5.5 + out) * s, y, along), (size[2], size[1], size[0]), (-slant + turn, 0, 0))


def tail(i: int, s: int) -> list[dict]:
    """One pleat of the coat's tail: narrow at the waist, wider below, ending in a point."""
    n = 43.0 - (3.0 if i % 2 else 0.0)
    return [pleat(i, s, n * 0.22, (3.5, n * 0.44, 1)), pleat(i, s, n * 0.72, (5, n * 0.56, 1)),
            pleat(i, s, n, (3.5, 3.5, 1), 45.0)]


def hem(i: int, s: int) -> dict:
    n = 43.0 - (3.0 if i % 2 else 0.0)
    return pleat(i, s, n - 1.5, (5.5, 1, 1.5))


def leg(name: str, s: int) -> list[dict]:
    """Thigh, shin and a pointed foot: she stands on her toes, so the foot hangs straight down off the shin, a gold
    ribbon wound up the shin."""
    x = 3.0 * s
    return [
        bone(f"{name}_leg", "root", (x, 48, 0), [
            cube((x, 42.5, 0), (5, 11, 5)), cube((x, 33.5, 0), (4, 9, 4)), cube((x, 27.5, 0), (3.5, 4, 3.5))]),
        bone(f"{name}_shin", f"{name}_leg", (x, 25, 0), [
            cube((x, 25, -0.25), (3.5, 3, 4)), cube((x, 19, 0.5), (3.5, 10, 4)), cube((x, 9, 0), (2.5, 11, 2.5))]),
        bone(f"{name}_foot", f"{name}_shin", (x, 4, 0), [
            cube((x, 2, -0.25), (2.5, 4, 2.5)), cube((x, 4.25, 1.25), (2, 1.5, 1.5)),
            cube((x, 0.25, -0.25), (1.5, 0.5, 1.5))]),
        bone(f"{name}_ribbon", f"{name}_foot", (x, 6, 0), [
            cube((x, 6, 0), (3.5, 1, 3.5)), cube((x, 9, 0), (3.5, 0.5, 3.5), (0, 0, 18 * s)),
            cube((x, 12, 0), (3.5, 0.5, 3.5), (0, 0, -18 * s))]),
    ]


def arm(name: str, s: int) -> list[dict]:
    """A pointed pauldron over a puffed sleeve, an arm that hangs below her knees, a dagged bell cuff and a
    long-fingered glove with gold talons."""
    x = 9.5 * s
    # Each long finger has a knuckle, a middle joint and its gold talon, and the thumb a joint and a talon, so her
    # fist closes on the scythe and her free hand rests, claws and splays (geo_hands, boss_hands; Ian, 2026-12-09).
    # ``*_claws`` stays, empty, for the clips and springs that still key it.
    fingers = []
    for i, z in enumerate((-1.25, -0.5, 0.25, 1.0)):
        fingers += [
            bone(f"{name}_finger_{i}", f"{name}_hand", (x, 25.5, z), [cube((x, 23.75, z), (0.5, 3.5, 0.5))]),
            bone(f"{name}_finger_{i}_tip", f"{name}_finger_{i}", (x, 22, z), [cube((x, 20.25, z), (0.5, 3.5, 0.5))]),
            bone(f"{name}_talon_{i}", f"{name}_finger_{i}_tip", (x, 18.5, z),
                 [cube((x, 17.75, z), (0.5, 1.5, 0.5), (14, 0, 0))])]
    tx = x - 0.75 * s
    fingers += [
        bone(f"{name}_thumb", f"{name}_hand", (tx, 27.25, -1.75), [cube((tx, 25.5, -1.75), (0.5, 3.5, 0.5))]),
        bone(f"{name}_thumb_talon", f"{name}_thumb", (tx, 23.75, -1.9), [cube((tx, 23.25, -1.9), (0.5, 1.5, 0.5))])]
    return [
        bone(f"{name}_arm", "chest", (9.0 * s, 70, 0), [
            cube((x, 68.5, 0), (5.5, 5, 5.5)), cube((x, 64.5, 0), (4.5, 4, 4.5)), cube((x, 60.5, 0), (3.5, 5, 3.5)),
            cube((x, 52.5, 0), (2.5, 11, 2.5))], rotation=(0, 0, -8 * s)),
        bone(f"{name}_pauldron", f"{name}_arm", (9.0 * s, 72, 0), [
            # three plates lapped down the shoulder like a lily's petals, each longer and steeper than the one over it
            cube((x - 0.5 * s, 72.75, 0), (6.5, 1, 6), (0, 0, 14 * s)),
            cube((x + 1.75 * s, 71, 0), (6.5, 1, 7.5), (0, 0, 34 * s)),
            cube((x + 3 * s, 68.25, 0), (6, 1, 6.5), (0, 0, 60 * s))]),
        bone(f"{name}_pauldron_spike", f"{name}_pauldron", (9.0 * s, 72, 0), [
            rod((x + 1.5 * s, 72, 0), (x + 5.5 * s, 76.5, 0), 1.5), rod((x + 5.5 * s, 76.5, 0), (x + 7 * s, 81, 0), 1),
            rod((x + 7 * s, 81, 0), (x + 6.5 * s, 85, 0), 0.5)]),
        bone(f"{name}_forearm", f"{name}_arm", (x, 47.5, 0), [
            # the sleeve opens down the forearm to a bell, its back drawn out long
            cube((x, 45, 0), (2.5, 6, 2.5)), cube((x, 39.5, 0), (3, 6, 3)), cube((x, 35, 0.25), (3.5, 4, 4)),
            cube((x, 31.5, 0.5), (4.5, 4, 5)), cube((x, 29.5, 3), (3.5, 8, 1), (14, 0, 0)),
            *dags(25.75, [x], 4),
            *dags(29.5, [x - 1.25, x + 1.25], -2.25), *dags(29.5, [x - 1.25, x + 1.25], 2.25),
            *dags(29.5, [-1.25, 1.25], x + 2.25 * s, side=True)]),
        bone(f"{name}_cuff", f"{name}_forearm", (x, 32.5, 0), [cube((x, 32.5, 0), (5, 0.75, 5))]),
        bone(f"{name}_hand", f"{name}_forearm", (x, 29.5, 0), [cube((x, 27.5, 0), (1.5, 4, 3))]),
        bone(f"{name}_claws", f"{name}_hand", (x, 19, 0), []),
        *fingers,
    ]


def scythe() -> list[dict]:
    """The reaper: an ebony haft from the floor to over her head through her right fist, banded in gold, with a gold
    finial at its foot and a spur at its head, and a long blade that curves out to her right and down, a gold spine
    along its back and a white-hot edge along its inside."""
    x = -9.5
    bands = [cube((x, y, 0), (2.25, 1, 2.25)) for y in (14, 36, 75, 88)]
    return [
        bone("scythe", "right_hand", (x, 28, 0), [cube((x, 51, 0), (1.5, 98, 1.5))], rotation=(0, 0, -8)),
        bone("scythe_fittings", "scythe", (x, 28, 0), [
            cube((x, 3.5, 0), (2.5, 1.5, 2.5)), cube((x, 1.75, 0), (1.5, 2, 1.5)), cube((x, 60, 0), (2.5, 1.5, 2.5)),
            cube((x, 97.5, 0), (3, 3.5, 3)), *bands,
            *ring((x + 3, 97, 0), 3, 1, 1, "xy", 4, -40, 75)]),            # the spur
        bone("blade", "scythe", (x, 98, 0), ring((x, 76, 0), 22, 4, 1, "xy", 20, 92, 210, 1.12)),
        bone("blade_spine", "blade", (x, 98, 0), ring((x, 76, 0), 24.25, 0.75, 1.5, "xy", 20, 92, 204, 1.12)),
        bone("blade_edge", "blade", (x, 98, 0), ring((x, 76, 0), 19.75, 0.5, 1.5, "xy", 20, 96, 210, 1.12)),
        bone("blade_stump", "scythe", (x, 98, 0), [cube((x - 2, 98.5, 0), (3, 3, 1), (0, 0, 20))]),
    ]


def head() -> list[dict]:
    """The neck's shadow; the shadow mass on it, wisps peeling off; the gold half-mask held on its face by a clasp
    over the brow; and the long gold spike the mass is run through, rising out of it as a spire with a sunburst
    nimbus at its back, so the mask, the shadow and the spike read as one reliquary."""
    shade = [
        cube((0, 85, 0.5), (10, 10, 9)),                              # the mass
        cube((0.5, 91.5, 1.5), (8, 5, 7), (-12, 0, 4)),               # its crown, slumped back
        cube((0, 83.5, 4.5), (9, 12, 3), (10, 0, 0)),                 # a veil of it down her back
        cube((-5.25, 85, 1.5), (1.5, 7, 6)),                          # behind the mask's wrap
        cube((5.5, 85.5, 0.5), (2.5, 8, 7), (0, 0, -8)),              # bulging out on the unmasked side
        cube((1.5, 79, -1), (6, 2.5, 5)),                             # the jaw's droop
        cube((3.5, 77, -2.5), (1, 4, 1), (0, 0, 8)), cube((1.5, 76, -3), (1, 5, 1), (0, 0, -5)),   # it drips
        cube((-1.5, 94.5, 2), (4, 1.5, 4))]
    wisps = {"wisp_1": ((6.5, 92, 0), (1.5, 1.5, 1.5)), "wisp_2": ((-6.5, 90, 3), (1, 1, 1)),
             "wisp_3": ((1, 97, 2), (2, 1, 2)), "wisp_4": ((-3, 95.5, -2.5), (1, 1.5, 1)),
             "wisp_5": ((4, 80, 4), (1.5, 1, 1.5))}
    rays = []
    for i in range(16):
        a = 22.5 * i
        if 215 < a < 325:                                             # none down into the ruff
            continue
        long = i % 2 == 0
        r0, r1 = 7.0, (15.5 if long else 11.0) + (2.5 if i % 4 == 0 else 0.0)
        ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
        rays.append(rod((r0 * ca, 88 + r0 * sa, 6.5), (r1 * ca, 88 + r1 * sa, 6.5), 0.75 if long else 0.5))
    out = [
        bone("neck", "chest", (0, 73, 0), [cube((0, 76.5, 0.5), (3, 7, 3))]),
        bone("shade", "chest", (0, 79, 0), shade, rotation=(6, 0, 0)),
        *[bone(n, "shade", c, [cube(c, s)]) for n, (c, s) in wisps.items()],
        bone("shadow_eye", "shade", (2.5, 86.5, -4), [cube((2.5, 86.5, -4.15), (1, 0.5, 0.5))]),
        # The half-mask, stepped to the Phantom's shape: broad over the brow, its inner edge down the parting of the
        # face, its lower edge sweeping up from the lip to the jaw; a raised brow and cheekbone; an almond eye.
        bone("mask", "shade", (-1, 86, -4.5), [
            cube((-2, 93, -5), (5, 1, 1.5)), cube((-2.25, 92, -5), (7, 1, 1.5)),   # the brow, rounded over
            cube((-2.25, 88, -5), (8.5, 7, 1.5)),             # forehead and eye, across the parting
            cube((-2.75, 83.5, -5), (7.5, 2, 1.5)),           # the cheek
            cube((-2.75, 81.5, -5), (6, 2, 1.5)),             # under the cheekbone
            cube((-2.25, 79.75, -5), (4, 1.5, 1.5)),          # down to its point at the lip
            cube((-1.75, 78.5, -5), (2, 1, 1.5)),
            cube((-6.75, 87, -2.5), (1, 9, 5)),               # wrapped round her right side
            cube((-6.25, 82, -3.75), (1, 3, 2.5)),            # the jaw's sweep up to it
            cube((1.25, 85.75, -6), (1, 4.5, 1)), cube((1.0, 83.75, -6.25), (1.5, 1, 1.5))]),   # the nose
        bone("mask_trim", "mask", (-1, 86, -5.5), [
            rod((0.5, 89, -5.9), (-3.5, 90.5, -5.9), 0.75), rod((-3.5, 90.5, -5.9), (-6, 89, -5.6), 0.75),   # the brow
            rod((-1.5, 83, -5.9), (-5.5, 85, -5.6), 0.75),     # the cheekbone
            cube((-3.25, 83.5, -5.9), (0.5, 2, 0.5))]),        # a tear
        bone("mask_clasp", "mask", (-1, 91, -4.5), [
            rod((-1.5, 93, -4.75), (-0.75, 97.5, -2), 1), rod((-0.75, 97.5, -2), (0, 97.5, 1.5), 1)]),
        bone("mask_eye", "mask", (-2.5, 86.5, -5.75), [cube((-3, 87, -5.75), (4.5, 1.5, 0.5)), cube((-3.25, 87, -5.75), (2.5, 2.5, 0.5))]),
        bone("mask_glint", "mask_eye", (-2.5, 86.5, -6.1), [cube((-2.25, 86.5, -6.1), (1, 1, 0.5))]),
        bone("mask_stump", "spike", (0, 96.5, 1.5), [cube((0, 96.5, 1.5), (2, 1.5, 2))]),
        bone("spike", "shade", (0, 76, 1.5), [rod((0, 76, 1.5), (0, 98, 1.5), 1.5)]),
        bone("spike_tail", "spike", (0, 97, 1.5), [
            cube((0, 97.5, 1.5), (3, 1, 3)),                  # the collar where it leaves the shadow
            rod((0, 97, 1.5), (0, 112, 1.5), 1.5),
            cube((0, 103, 1.5), (2.5, 2, 2.5)),               # a knop
            cube((0, 109, 1.5), (2, 1, 2)),
            rod((0, 112, 1.5), (0, 120, 1.5), 1), rod((0, 120, 1.5), (0, 125, 1.5), 0.5)]),
        bone("nimbus", "shade", (0, 88, 6.5), ring((0, 88, 6.5), 7, 0.75, 0.5, "xy", 20) + rays),
        bone("spike_stump", "shade", (0, 96.5, 1.5), [cube((0, 96.75, 1.5), (2, 1.5, 2), (0, 0, 15))]),
    ]
    return out


def body() -> list[dict]:
    # A cartwheel ruff: one great disc of set pleats, every other one lifted, on a narrow band.
    pleats = 24
    ruff = ring((0, 74.25, 0.5), 3.25, 1, 2.5, "xz", 12)
    for i in range(pleats):
        a = 360.0 * i / pleats
        ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
        y, lift = (75.75, 9.0) if i % 2 else (74.75, 3.0)
        r = 6.0
        bar = cube((r * ca, y, 0.5 + r * sa), (6, 1, 2), (0, 0, 0))
        bar["pivot"], bar["rotation"] = [round(r * ca, 3), y, round(0.5 + r * sa, 3)], [0, round(-a, 3), round(-lift, 3)]
        ruff.append(bar)
    out = [
        bone("body", "root", (0, 48, 0), []),
        bone("hips", "body", (0, 48, 0), [cube((0, 49.5, 0), (9, 5, 6))]),
        bone("peplum", "hips", (0, 52, 0), [
            c for s in (1, -1) for c in (cube((s * 2.75, 49, -3.0), (4, 5.5, 1), (-10, 0, 12 * s)),
                                         cube((s * 3.35, 46, -3.5), (3, 3, 1), (-10, 0, 45 + 12 * s)))]),
        # Its side tabs hang over the hip joints, so each is its own bone hinged at its top: it opens with a leg
        # raised to its side (``clips.dressed``), as the coat's side tails do, instead of the thigh's root passing
        # through it (#2072).
        *[bone(f"peplum_{name}", "peplum", (s * 4.5, 51.5, 0.5),
               [cube((s * 4.5, 49, 0.5), (1, 5.5, 5.5), (0, 0, -12 * s)),
                cube((s * 5.05, 46.25, 0.5), (1, 3.5, 3.5), (45, 0, -12 * s))]) for name, s in SIDES.items()],
        bone("coat_back", "hips", (0, 51, 3), [c for i in range(-2, 3) for c in tail(i, 0)],
             rotation=(7, 0, 0)),
        bone("coat_back_hem", "coat_back", (0, 6, 3.5), [hem(i, 0) for i in range(-2, 3)]),
        bone("waist", "body", (0, 52, 0), [cube((0, 56, 0.5), (6, 8, 4.5))]),
        bone("belt", "waist", (0, 53, 0.5), [cube((0, 53, 0.5), (7, 1.5, 5.5)), cube((0, 53, -2.5), (2.5, 2.5, 0.75))]),
        # The chest carries the arms; its own cubes are the bodice's, so the torso's hitbox leaves out the arms and
        # the scythe in her fist (a six-block haft would swallow every blow aimed at her).
        bone("chest", "body", (0, 60, 0), [], rotation=(5, 0, 0)),
        bone("bodice", "chest", (0, 60, 0), [
            cube((0, 61.5, 0.5), (7, 3, 5)), cube((0, 64.5, 0.5), (9, 3, 5.5)), cube((0, 67.5, 0.5), (11.5, 3, 6.5)),
            cube((0, 70.25, 0.5), (13.5, 2.5, 6)), cube((0, 72, 0.5), (15, 1.5, 5))]),
        bone("stomacher", "chest", (0, 65, -2.5), [
            cube((0, 64.5, -2.75), (2, 9, 0.5)), cube((-1.75, 67, -3), (1, 7, 0.5), (0, 0, -24)),
            cube((1.75, 67, -3), (1, 7, 0.5), (0, 0, 24)), cube((0, 60.25, -2.75), (1, 1.5, 0.5), (0, 0, 45))]),
        bone("chest_trim", "chest", (0, 60.75, 0.5), [cube((0, 60.75, 0.5), (9, 1, 6.25))]),
        bone("gorget", "chest", (0, 72.5, 0.5), ring((0, 72.5, 0.5), 5.25, 1.5, 1.5, "xz", 12)),
        bone("ruff", "chest", (0, 73, 0.5), ruff),
        bone("ruff_trim", "ruff", (0, 75.25, 0.5), ring((0, 74.75, 0.5), 9.0, 0.5, 0.5, "xz", 24)),
    ]
    for name, s in SIDES.items():
        x = 5.5 * s
        out.append(bone(f"coat_{name}", "hips", (5.0 * s, 51, 0), [
            c for i in range(-1, 2) for c in tail(i, s)], rotation=(0, 0, -5 * s)))
        out.append(bone(f"coat_{name}_hem", f"coat_{name}", (x, 6.5, 0.5), [hem(i, s) for i in range(-1, 2)]))
    return out


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), [])]
    for name, s in SIDES.items():
        bones += leg(name, s)
    bones += body()
    bones += head()
    for name, s in SIDES.items():
        bones += arm(name, s)
    bones += scythe()
    bones.append(bone("held_spike", "left_hand", (9.5, 27, -1), [
        rod((9.5, 20, -1), (9.5, 50, -1), 1.5), cube((9.5, 36, -1), (2.5, 2, 2.5)), rod((9.5, 50, -1), (9.5, 56, -1), 0.5)]))
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.exile_frontier.{MODEL}", "texture_width": 128, "texture_height": 128,
                        "visible_bounds_width": 7, "visible_bounds_height": 9, "visible_bounds_offset": [0, 3.5, 0]},
        "bones": bones}]}


WHITE = {"material": "wraith_white", "finish": ["glow"]}
GILT = {"material": "wraith_white", "finish": ["glow", "gilt"]}
HEMMED = {"material": "wraith_white", "finish": ["glow", "hem"]}  # gold braid along its foot alone
MOTLEY = {"material": "wraith_white", "finish": ["glow", "harlequin"]}
GOLD = {"material": "gold"}
ORNATE = {"material": "gold", "finish": ["filigree"]}
UMBRA = {"material": "umbra", "cracks": "none"}  # a shadow has nothing to crack


def materials() -> dict:
    out = {"root": WHITE, "hips": WHITE, "peplum": HEMMED, "coat_back": WHITE, "waist": MOTLEY, "chest": MOTLEY, "bodice": MOTLEY,
           "ruff": WHITE, "ruff_trim": GOLD, "gorget": ORNATE, "stomacher": GOLD,
           "belt": ORNATE, "chest_trim": GOLD, "coat_back_hem": GOLD,
           "neck": UMBRA, "shade": UMBRA, "mask": {"material": "gold", "finish": ["glow"]}, "mask_trim": GOLD, "mask_clasp": GOLD,
           "mask_eye": UMBRA, "mask_glint": WHITE, "shadow_eye": WHITE, "spike": GOLD, "spike_tail": ORNATE,
           "nimbus": GOLD, "mask_stump": GOLD, "spike_stump": GOLD,
           "scythe": UMBRA, "scythe_fittings": GOLD, "blade": {"material": "silver"},
           "blade_spine": GOLD, "blade_edge": WHITE, "blade_stump": {"material": "silver"}, "held_spike": GOLD}
    for name in SIDES:
        out.update({f"{name}_leg": MOTLEY, f"{name}_shin": MOTLEY, f"{name}_foot": WHITE, f"{name}_ribbon": GOLD,
                    f"coat_{name}": WHITE, f"coat_{name}_hem": GOLD, f"{name}_arm": WHITE, f"{name}_forearm": HEMMED,
                    f"{name}_hand": UMBRA, f"{name}_pauldron": GILT, f"{name}_pauldron_spike": GOLD,
                    f"{name}_cuff": GOLD, f"{name}_claws": GOLD, f"{name}_thumb": UMBRA, f"{name}_thumb_talon": GOLD})
        for i in range(4):
            out.update({f"{name}_finger_{i}": UMBRA, f"{name}_finger_{i}_tip": UMBRA, f"{name}_talon_{i}": GOLD})
    return out


def choreo() -> dict:
    springs = {coat: {"driver": "hips", "stiffness": 45, "damping": 5, "gain": 0.16, "limit": 28, "axes": [1, 0, 1],
                      "except": ["death", "lights_out"]}
               for coat in ("coat_back", "coat_left", "coat_right")}
    springs["ruff"] = {"driver": "chest", "stiffness": 160, "damping": 12, "gain": 0.04, "limit": 6, "axes": [1, 0, 1]}
    # Follow-through: the hand trails the forearm and the talons trail the hand, so every arm move ends at the fingers.
    springs["left_hand"] = {"driver": "left_forearm", "stiffness": 70, "damping": 6, "gain": 0.05, "limit": 16,
                            "axes": [1, 0, 1], "except": ["death"]}
    for side in SIDES:
        springs[f"{side}_claws"] = {"driver": f"{side}_hand", "stiffness": 90, "damping": 5, "gain": 0.05, "limit": 20,
                                    "axes": [1, 0, 1], "except": ["death"]}
    # Her head holds its own facing while her body moves under it (the clips' gaze keys are in the model's frame);
    # her pitch follows a little, so a deep fold still tips the mask. Not when her strings are cut or she dies.
    steady = {"shade": {"weight": [0.85, 1.0, 0.9], "except": ["unpaid", "death", "shade"]}}
    out = {"_doc": "Vohr Ym Terat's clips as key poses (tools/textures/anim.py), written by vohr_ym_terat_rig.py from "
                    "vohr_ym_terat_clips.py. Impact frames match the server's tells (VohrAttacks); a clip's marks are "
                    "those timings for tools/textures/geo_viewer.",
            "model": MODEL, "fps": 20, "springs": springs, "steady": steady, "clips": clips()}
    return carried(kneeling(out, MODEL))  # her kneel, drag and kneel strike for broken legs (#2093)


# The scythe in her knee clips (kneel.py poses only the arms): turned end over end as the arm goes up for the kneel
# strike, so the haft stays upright beside her head and chops down out in front; on the crutch, leaning out to her
# right, and back as well while the arm is forward, so the haft clears her head as the arm swings and plants and her
# legs and coat as it swings back (#2072).
STRIKE_SCYTHE = [180, 0, 8]  # leant 8 degrees off the forearm it lies along, so its fittings clear the cuff (#2161)
CRUTCH_SCYTHE = {"back": [0, 0, 15], "forward": [-15, 0, 26]}
CRUTCH_YAW = 40.0  # degrees the crutch arm is turned out to her right, so its folded hand passes wide of her mask


def carried(choreo: dict) -> dict:
    for k in choreo["clips"]["kneel_strike"]["keys"]:
        if not k["pose"]:
            continue  # the strike starts and ends from her rest
        arm = k["pose"]["right_arm"]
        if arm[0] < -150:  # raised overhead out past her mask, not beside it (overhead, out is -z)
            arm = [arm[0], arm[1], min(arm[2], -14.0)]
        k["pose"] = {**k["pose"], "right_arm": arm, "scythe": list(STRIKE_SCYTHE)}
    for clip in ("crutch_right", "brace_right"):  # a yaw keeps the hand at its height, so the plant stays on the floor
        back = False
        for k in choreo["clips"][clip]["keys"]:
            arm = list(k["pose"]["right_arm"])
            was, back = back, arm[0] > -60
            turn = CRUTCH_SCYTHE["back" if back or was else "forward"]  # turned once the arm has come through
            k["pose"] = {**k["pose"], "right_arm": [arm[0], arm[1] + CRUTCH_YAW, arm[2]], "scythe": list(turn)}
    return choreo


def main() -> None:
    files = {f"{MODEL}.geo.json": model(), f"{MODEL}.materials.json": materials(),
             f"{MODEL}.animation.json": {"format_version": "1.8.0", "animations": {}},
             f"{MODEL}.choreo.json": choreo()}
    for name, data in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    main()
