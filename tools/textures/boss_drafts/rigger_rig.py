#!/usr/bin/env python3
"""The Crane Foreman's rigger (docs/bosses/14-crane-foreman.md § Adds, #2101): a knee-high brass automaton with a
spanner arm and a coil of hose on its back. In phase two up to three climb the Foreman's legs to splice a knot's bared
hoses; one hit knocks one off. They are also this yard's hangar muster (Act 9 plot), sent to raid the nearest town.

    python3 tools/textures/boss_drafts/rigger_rig.py && python3 tools/textures/bosses.py --only crane_foreman --model rigger

Writes ``rigger.geo.json``, ``.materials.json`` (added to the Foreman's), ``.choreo.json`` and ``.effects.json``
beside this file. Model pixels, y up, feet at 0, front -z; 10 × 20 × 8 px. l is its left, +x in the file.

- ``hips`` > ``thigh_l`` / ``thigh_r`` > ``shin_l`` / ``shin_r`` (brass, cast-iron feet), ``body`` (a riveted brass
  boiler with a chrome band and a yellow enamel tally plate, the yard's colours) > ``hose`` (the coil on its back, the
  Foreman's black oil hose), ``head`` (a brass box under a chipped yellow enamel helm and a stub stack) > ``lamp`` (its
  ember eye), ``arm_l`` > ``fore_l`` (a clamp hand), ``arm_r`` > ``spanner`` (its right forearm is the spanner).

Clips: ``idle`` (it ticks over, the lamp flickering), ``walk`` (a quick stomp), ``climb`` (hand over hand up a leg,
facing it, the feet pushing), ``attack`` (it wrenches with the spanner: the same blow splices a hose and hits a
player), ``death`` (it topples backward, a gasp of steam, the lamp out). Its matter is the Foreman's set: sparks off
the spanner, steam and oil when it breaks.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube, ring  # noqa: E402
from geo_rig import blip, bone, geometry, ramp, sampled, turn, wave, write  # noqa: E402

MODEL = "rigger"
P = "exile_frontier:crane_foreman/"
STEP = 0.05
SIDES = {"l": 1, "r": -1}


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []),
             bone("hips", "root", (0, 8, 0), [cube((0, 8.5, 0), (5, 2, 3.5))])]
    for side, s in SIDES.items():
        x = 1.75 * s
        bones += [bone(f"thigh_{side}", "hips", (x, 8, 0), [cube((x, 6, 0), (2, 4, 2))]),
                  bone(f"shin_{side}", f"thigh_{side}", (x, 4, 0), [cube((x, 2.25, 0), (2, 3.5, 2)),
                                                                   cube((x, 0.5, -0.5), (2.5, 1, 3))])]
    coil = ring((0, 12.5, 3.25), 2.25, 1, 1, "xy", 10) + ring((0, 12.5, 4.25), 2.25, 1, 1, "xy", 10, start=18,
                                                                 end=378)
    bones += [bone("body", "hips", (0, 9.5, 0), [cube((0, 12.5, 0), (6, 6, 5)), cube((0, 12.5, 0), (6.5, 1, 5.5)),
                                                  cube((0, 13.75, -2.75), (2.5, 2, 0.5))]),
              bone("hose", "body", (0, 12.5, 3.25), coil + [cube((1.75, 10.25, 4.25), (1, 2, 1))]),
              bone("head", "body", (0, 15.5, 0), [cube((0, 17, 0), (4, 3, 3.5)), cube((0, 19.5, 1), (1, 1, 1))]),
              bone("helm", "head", (0, 18.5, 0), [cube((0, 18.75, 0), (4.5, 0.5, 4)), cube((0, 18.25, -2.0), (4.5, 0.5, 0.5))]),
              bone("lamp", "head", (0, 17.25, -1.75), [cube((0, 17.25, -1.9), (2.5, 1, 0.5))]),
              bone("arm_l", "body", (3.5, 14, 0), [cube((4, 12.5, 0), (1.5, 3.5, 1.5))]),
              bone("fore_l", "arm_l", (4, 11, 0), [cube((4, 9.5, 0), (1.5, 3, 1.5)), cube((4, 7.75, 0), (2, 1.5, 2))]),
              bone("arm_r", "body", (-3.5, 14, 0), [cube((-4, 12.5, 0), (1.5, 3.5, 1.5))]),
              bone("spanner", "arm_r", (-4, 11, 0), [cube((-4, 8.5, 0), (1, 5, 1)), cube((-4, 5.75, 0), (2.5, 1, 1)),
                                                     cube((-4.875, 4.75, 0), (0.75, 1.5, 1)),
                                                     cube((-3.125, 4.75, 0), (0.75, 1.5, 1))])]
    return geometry(MODEL, bones, 1, 1.5, 0.6)


def materials() -> dict:
    brass = {"material": "brass", "finish": ["rivets"]}
    return {"root": {"material": "chrome"}, "hips": {"material": "chrome"},
            "thigh_l": brass, "thigh_r": brass, "shin_l": {"material": "brass"}, "shin_r": {"material": "brass"},
            "body": brass, "hose": {"material": "crude_oil"},
            "head": {"material": "brass"}, "lamp": {"material": "ember", "finish": ["glow"]},
            "arm_l": {"material": "chrome"}, "fore_l": {"material": "brass"},
            "arm_r": {"material": "chrome"}, "spanner": {"material": "steel", "finish": ["worn"]},
            "helm": {"material": "sunwort", "finish": ["chipped"]}}


def idle(t: float) -> dict:
    """3 s: it ticks over, rocking on its feet, the lamp flickering, the spanner tapping its leg."""
    return {"body": turn(1.5 * wave(t, 1.5), 0, 1 * wave(t, 3.0)),
            "head": turn(0, 15 * blip(t, 0.9, 0.3) - 15 * blip(t, 2.2, 0.3), 0),
            "lamp": turn(scale=1 + 0.12 * blip(t, 1.6, 0.08) + 0.08 * wave(t, 0.5)),
            "arm_r": turn(-10 * blip(t, 0.4, 0.08) - 10 * blip(t, 0.7, 0.08)),
            "hips": turn(move=(0, 0.15 * wave(t, 1.5), 0))}


def walk(t: float) -> dict:
    """0.6 s: short quick steps, the body rocking side to side over each foot, arms swinging."""
    stride = wave(t, 0.6)
    return {"thigh_l": turn(-30 * stride), "thigh_r": turn(30 * stride),
            "shin_l": turn(35 * max(0.0, wave(t, 0.6, -1.4))), "shin_r": turn(35 * max(0.0, wave(t, 0.6, 1.74))),
            "hips": turn(0, 0, 4 * stride, move=(0, 0.5 * abs(wave(t, 0.3)), 0)),
            "body": turn(5, 0, -3 * stride), "arm_l": turn(25 * stride), "arm_r": turn(-25 * stride),
            "head": turn(0, 0, 2 * stride)}


def climb(t: float) -> dict:
    """0.8 s looped: facing the leg it climbs, a hand up, then the other, the feet pushing between."""
    a, b = max(0.0, wave(t, 0.8)), max(0.0, -wave(t, 0.8))
    return {"arm_l": turn(-150 * a - 100 * b), "arm_r": turn(-100 * a - 150 * b),
            "fore_l": turn(-20 * a), "thigh_l": turn(-50 * b - 10), "thigh_r": turn(-50 * a - 10),
            "shin_l": turn(60 * b + 10), "shin_r": turn(60 * a + 10),
            "body": turn(-8, 0, 3 * wave(t, 0.8)), "head": turn(-15),
            "hips": turn(move=(0, 0.6 * abs(wave(t, 0.4)), 0.5))}


def attack(t: float) -> dict:
    """0.8 s: it rears the spanner up and back, wrenches it down and across at 0.4 s, and shakes it loose."""
    wind = ramp(t, 0.0, 0.3) * (1 - ramp(t, 0.34, 0.42))
    hit = ramp(t, 0.34, 0.42) * (1 - ramp(t, 0.55, 0.8))
    return {"arm_r": turn(-150 * wind - 60 * hit, 0, -15 * wind + 20 * hit),
            "spanner": turn(-30 * wind + 20 * hit, 0, 0),
            "body": turn(-8 * wind + 14 * hit, 20 * wind - 25 * hit, 0),
            "arm_l": turn(-20 * wind + 10 * hit), "head": turn(-6 * wind + 6 * hit),
            "thigh_r": turn(-20 * hit), "shin_r": turn(20 * hit),
            "hips": turn(move=(0, -0.5 * hit, -0.75 * hit))}


def death(t: float) -> dict:
    """1 s, held: a jolt, it topples onto its back, legs kicking up once; the lamp goes out."""
    fall = ramp(t, 0.1, 0.55)
    fall = fall * fall
    kick = blip(t, 0.6, 0.08)
    return {"hips": turn(-85 * fall, 0, 8 * fall, move=(0, -5.0 * fall, 5.0 * fall)),
            "body": turn(10 * blip(t, 0.05, 0.05)),
            "thigh_l": turn(-30 * kick - 10 * fall), "thigh_r": turn(-20 * kick - 15 * fall),
            "arm_l": turn(-60 * fall, 0, 20 * fall), "arm_r": turn(-50 * fall, 0, -25 * fall),
            "head": turn(20 * fall, 15 * fall, 0), "hose": turn(0, 0, 25 * ramp(t, 0.4, 0.9)),
            "lamp": turn(scale=max(0.01, 1 - ramp(t, 0.5, 0.95)))}


def choreo() -> dict:
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, f, loop, **kw)
    return {"model": MODEL, "fps": 20, "springs": {},
            "clips": {"idle": s(3.0, idle, True), "walk": s(0.6, walk, True), "climb": s(0.8, climb, True),
                      "attack": s(0.8, attack, marks=[{"t": 0.4, "note": "the wrench"}]),
                      "death": s(1.0, death, "hold")}}


def effects() -> dict:
    return {"_doc": "What each rigger clip throws off (anim_fx.py bakes it in); the Foreman's own particles. "
                    "Seconds; points are model pixels from each bone's pivot.",
            "points": {"jaw": {"spanner": [0, -6, 0]}, "stack": {"head": [0, 4.5, 1]},
                       "hose": {"hose": [0, 0, 1]}},
            "clips": {"walk": [{"t": 0.0, "sound": "minecraft:block.chain.step", "volume": 0.35, "pitch": 1.6},
                               {"t": 0.3, "sound": "minecraft:block.chain.step", "volume": 0.35, "pitch": 1.5}],
                      "idle": [{"t": 2.0, "particle": P + "steam", "from": "stack", "count": 1, "spread": 0.02,
                                "up": 0.04}],
                      "climb": [{"t": 0.0, "sound": "minecraft:block.chain.step", "volume": 0.4, "pitch": 1.3},
                                {"t": 0.4, "sound": "minecraft:block.chain.step", "volume": 0.4, "pitch": 1.4}],
                      "attack": [{"t": 0.1, "sound": "minecraft:block.iron_trapdoor.open", "volume": 0.5, "pitch": 1.8},
                                 {"t": 0.4, "sound": "minecraft:block.anvil.land", "volume": 0.4, "pitch": 1.9,
                                  "note": "the wrench"},
                                 {"t": 0.4, "particle": P + "spark", "from": "jaw", "count": 5, "spread": 0.05,
                                  "speed": 0.12}],
                      "death": [{"t": 0.05, "sound": "minecraft:entity.iron_golem.death", "volume": 0.5, "pitch": 2.0},
                                {"t": 0.1, "particle": P + "steam", "from": "stack", "count": 6, "spread": 0.1,
                                 "speed": 0.05, "up": 0.06},
                                {"t": 0.55, "sound": "minecraft:block.anvil.place", "volume": 0.5, "pitch": 1.6},
                                {"t": 0.55, "particle": P + "oil", "from": "hose", "count": 4, "spread": 0.1,
                                 "speed": 0.06}]}}


if __name__ == "__main__":
    write(HERE, {f"{MODEL}.geo.json": model(), f"{MODEL}.materials.json": materials(),
                 f"{MODEL}.choreo.json": choreo(), f"{MODEL}.effects.json": effects()})
