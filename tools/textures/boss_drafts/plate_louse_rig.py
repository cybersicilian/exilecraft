#!/usr/bin/env python3
"""The Sapper Leviathan's plate louse (docs/bosses/13-sapper-leviathan.md § Adds, #2101): a palm-sized louse that
lives under its ring plates, two scuttling out of a seam each time a plate breaks to bite and to crust a bare segment
over again. One hit kills one.

    python3 tools/textures/boss_drafts/plate_louse_rig.py && python3 tools/textures/bosses.py --only sapper_leviathan --model plate_louse

Writes ``plate_louse.geo.json``, ``.materials.json`` (added to the Leviathan's), ``.choreo.json`` and
``.effects.json`` beside this file. Model pixels, y up, feet at 0, front -z; 6 × 3 × 8 px.

- ``louse`` (the body, on its legs' hips) > ``louse_belly`` (soft, the Leviathan's dark blood-flesh), ``louse_back``
  (three overlapping bellbronze plates, verdigris in the laps: the same bronze as the plates it lives under),
  ``louse_head`` > ``louse_jaw_l`` / ``louse_jaw_r`` (mandibles; y closes them).
- ``leg_l0..5`` / ``leg_r0..5``: twelve legs, front to back, each a hip bone splayed out and down (z) at rest; a step
  swings it (y) and lifts it (z). l is the louse's left, +x in the file.

Clips: ``idle`` (plates breathe, jaws work), ``walk`` (a fast scuttle, legs in two alternating ripples), ``attack``
(it rears and bites), ``death`` (it flips onto its back and its legs curl). Its matter is the Leviathan's set
(``boss_particles/sapper_leviathan.json``): grit off its plates as it scuttles, blood where it bursts.
"""
from __future__ import annotations

import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from geo_rig import blip, bone, geometry, ramp, sampled, turn, wave, write  # noqa: E402

MODEL = "plate_louse"
P = "exile_frontier:sapper_leviathan/"
STEP = 0.05
SIDES = {"l": 1, "r": -1}
LEGS = 6
HIP_Y = 1.25
SPLAY = 35.0  # the legs' rest droop, degrees: their tips touch the floor


def leg_z(i: int) -> float:
    return -2.5 + i * 1.0


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []),
             bone("louse", "root", (0, HIP_Y, 0), []),
             bone("louse_belly", "louse", (0, HIP_Y, 0), [cube((0, 1.25, 0.25), (4, 1.5, 7))]),
             bone("louse_back", "louse", (0, 2, 0), [cube((0, 2.25, -2.0), (5, 1, 2.5)),
                                                    cube((0, 2.5, 0.25), (6, 1, 2.5)),
                                                    cube((0, 2.25, 2.5), (5, 1, 2.5)),
                                                    cube((0, 2.0, 3.75), (3, 0.5, 1))]),
             bone("louse_head", "louse", (0, 1.5, -3.25), [cube((0, 1.5, -3.75), (3, 1.5, 1.5)),
                                                           cube((0, 2.25, -3.5), (2, 0.5, 1))])]
    for side, s in SIDES.items():
        bones.append(bone(f"louse_jaw_{side}", "louse_head", (0.75 * s, 1.25, -4.5),
                          [cube((0.75 * s, 1.25, -5.0), (0.5, 0.5, 1))]))
    for side, s in SIDES.items():
        for i in range(LEGS):
            z = leg_z(i)
            bones.append(bone(f"leg_{side}{i}", "louse", (2.0 * s, HIP_Y, z),
                              [cube((3.0 * s, HIP_Y, z), (2, 0.5, 0.5))], rotation=(0, 0, SPLAY * s)))
    return geometry(MODEL, bones, 1, 1, 0.25)


def materials() -> dict:
    out = {"root": {"material": "blood", "cracks": "wound"},
           "louse": {"material": "blood", "cracks": "wound"},
           "louse_belly": {"material": "blood", "cracks": "wound"},
           "louse_back": {"material": "bellbronze", "finish": ["verdigris", "rivets"]},
           "louse_head": {"material": "bellbronze", "finish": ["verdigris"]},
           "louse_jaw_l": {"material": "bone"}, "louse_jaw_r": {"material": "bone"}}
    for side in SIDES:
        for i in range(LEGS):
            out[f"leg_{side}{i}"] = {"material": "ink"}
    return out


def legs(t: float, period: float, swing: float, lift: float) -> dict:
    """Two ripples of six: left evens with right odds, then the others, each leg a step behind the one before."""
    pose = {}
    for side, s in SIDES.items():
        for i in range(LEGS):
            phase = 2 * math.pi * (((i + (0 if side == "l" else 1)) % 2) * 0.5 + i * 0.04)
            fwd = wave(t, period, phase)
            up = max(0.0, wave(t, period, phase + math.pi / 2))
            pose[f"leg_{side}{i}"] = turn(0, swing * fwd * s, -lift * up * s)
    return pose


def idle(t: float) -> dict:
    """2 s: the plates lift and settle as it breathes, the jaws work, a leg or two shifts."""
    jaw = 12 * max(0.0, wave(t, 0.5))
    pose = {"louse_back": turn(-2 * max(0.0, wave(t, 2.0)), move=(0, 0.15 * max(0.0, wave(t, 2.0)), 0)),
            "louse_head": turn(3 * wave(t, 1.0)),
            "louse_jaw_l": turn(0, jaw, 0), "louse_jaw_r": turn(0, -jaw, 0)}
    pose["leg_l0"] = turn(0, 8 * blip(t, 0.6, 0.12), -10 * blip(t, 0.6, 0.12))
    pose["leg_r3"] = turn(0, -8 * blip(t, 1.4, 0.12), 10 * blip(t, 1.4, 0.12))
    return pose


def walk(t: float) -> dict:
    """0.5 s: the scuttle, legs rippling, the body jittering low."""
    return {**legs(t, 0.25, 22, 18), "louse": turn(1.5 * wave(t, 0.125), 0, 2 * wave(t, 0.25),
                                                    move=(0, 0.15 * abs(wave(t, 0.125)), 0)),
            "louse_head": turn(0, 4 * wave(t, 0.25), 0)}


def attack(t: float) -> dict:
    """0.5 s: it rears on its back legs, jaws wide, and drops onto the bite at 0.3 s."""
    rear = ramp(t, 0.0, 0.2) * (1 - ramp(t, 0.26, 0.32))
    bite = ramp(t, 0.26, 0.32) * (1 - ramp(t, 0.38, 0.5))
    jaw = 30 * rear - 10 * bite
    pose = {"louse": turn(-25 * rear + 10 * bite, move=(0, 1.0 * rear, -1.0 * bite)),
            "louse_head": turn(-10 * rear + 15 * bite),
            "louse_jaw_l": turn(0, jaw, 0), "louse_jaw_r": turn(0, -jaw, 0)}
    for side, s in SIDES.items():
        for i in range(3):  # the front legs paw the air as it rears
            pose[f"leg_{side}{i}"] = turn(0, 20 * rear * s * wave(t, 0.1, i), -25 * rear * s)
    return pose


def death(t: float) -> dict:
    """0.8 s, held: it bursts a little, rolls onto its back and its legs curl in over its belly."""
    u = ramp(t, 0.05, 0.45)
    curl = ramp(t, 0.3, 0.7)
    pose = {"louse": turn(0, 0, 180 * u, move=(0, 0.5 * u + 1.0 * math.sin(math.pi * u), 0)),
            "louse_jaw_l": turn(0, 25 * curl, 0), "louse_jaw_r": turn(0, -25 * curl, 0)}
    for side, s in SIDES.items():
        for i in range(LEGS):
            twitch = 12 * (1 - curl) * wave(t, 0.08, i)
            pose[f"leg_{side}{i}"] = turn(0, twitch * s, (-70 * curl) * s)
    return pose


def choreo() -> dict:
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, f, loop, **kw)
    return {"model": MODEL, "fps": 20, "springs": {},
            "clips": {"idle": s(2.0, idle, True), "walk": s(0.5, walk, True),
                      "attack": s(0.5, attack, marks=[{"t": 0.3, "note": "the bite"}]),
                      "death": s(0.8, death, "hold")}}


def effects() -> dict:
    return {"_doc": "What each plate louse clip throws off (anim_fx.py bakes it in); the Leviathan's own particles. "
                    "Seconds; points are model pixels from each bone's pivot.",
            "points": {"jaws": {"louse_head": [0, 0, -2]}, "belly": {"louse_belly": [0, 0, 0]}},
            "clips": {"walk": [{"t": 0.0, "sound": "minecraft:entity.silverfish.step", "volume": 0.3, "pitch": 1.6},
                               {"t": 0.25, "particle": P + "grit", "from": "belly", "ground": 1, "count": 1,
                                "spread": 0.1, "speed": 0.01}],
                      "attack": [{"t": 0.3, "sound": "minecraft:entity.spider.step", "volume": 0.6, "pitch": 1.8,
                                  "note": "the bite"}],
                      "death": [{"t": 0.0, "sound": "minecraft:entity.silverfish.death", "volume": 0.6, "pitch": 0.7},
                                {"t": 0.05, "particle": P + "blood", "from": "belly", "count": 5, "spread": 0.1,
                                 "speed": 0.06},
                                {"t": 0.1, "particle": P + "grit", "from": "belly", "count": 3, "spread": 0.1,
                                 "speed": 0.04}]}}


if __name__ == "__main__":
    write(HERE, {f"{MODEL}.geo.json": model(), f"{MODEL}.materials.json": materials(),
                 f"{MODEL}.choreo.json": choreo(), f"{MODEL}.effects.json": effects()})
