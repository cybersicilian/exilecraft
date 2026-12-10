#!/usr/bin/env python3
"""The Iron Harrier's merlin (docs/bosses/15-iron-harrier.md § Adds, #2101): a crow-sized brass ornithopter with
flapping tin wings, launched from the Harrier's bay in phase two to harry whoever is climbing. It pecks and hovers in a
climber's face; one hit downs one. A flock of them is also this eyrie's hangar muster (Act 9 plot).

    python3 tools/textures/boss_drafts/merlin_rig.py && python3 tools/textures/bosses.py --only iron_harrier --model merlin

Writes ``merlin.geo.json``, ``.materials.json`` (added to the Harrier's), ``.choreo.json`` and ``.effects.json``
beside this file. Model pixels, y up, talons at 0, front -z; 10 × 4 × 8 px. l is its left, +x in the file.

- ``body`` (a brass fuselage) > ``head`` > ``beak`` (cast iron), ``eyes`` (the Harrier's blue Resonance, glowing),
  ``key`` (the clockwork key on its back, turning as it flies, y), ``tail`` (a fan of the Harrier's stitched linen),
  ``talons`` (cast iron, tucked), ``wing_l`` > ``wing_l_tip`` and ``wing_r`` > ``wing_r_tip`` (brass ribs and tin
  leaves; z beats them, the tips a beat behind).

Clips: ``idle`` (it hovers, beating fast, bobbing), ``fly`` (forward flight, nose down, longer strokes), ``attack``
(it lunges and stabs with its beak, sparks off it), ``death`` (its wings seize, the key spins loose and it tumbles).
Its matter is the Harrier's set: soot off its engine, sparks off its beak, threads off its tail when it is downed.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from geo_rig import blip, bone, geometry, ramp, sampled, turn, wave, write  # noqa: E402

MODEL = "merlin"
P = "exile_frontier:iron_harrier/"
STEP = 0.025  # its wings beat faster than the usual 0.05 s sampling would hold
SIDES = {"l": 1, "r": -1}


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []),
             bone("body", "root", (0, 2, 0), [cube((0, 2, 0), (2, 2, 5)), cube((0, 2.25, -2.5), (1.5, 1.5, 1))]),
             bone("head", "body", (0, 2.25, -3), [cube((0, 2.5, -3.75), (1.75, 1.75, 1.5))]),
             bone("beak", "head", (0, 2.25, -4.5), [cube((0, 2.25, -5.0), (0.75, 0.75, 1)),
                                                    cube((0, 2.0, -5.75), (0.5, 0.5, 0.5))]),
             bone("eyes", "head", (0, 2.75, -4.0), [cube((0.75, 2.75, -4.0), (0.5, 0.5, 0.5)),
                                                    cube((-0.75, 2.75, -4.0), (0.5, 0.5, 0.5))]),
             bone("key", "body", (0, 3, 0.75), [cube((0, 3.25, 0.75), (0.5, 0.5, 0.5)),
                                                cube((0, 3.75, 0.75), (0.5, 0.5, 2))]),
             bone("tail", "body", (0, 2.25, 2.5), [cube((0, 2.25, 3.75), (3, 0.5, 2.5)),
                                                   cube((0, 2.25, 3.25), (1.5, 0.5, 1.5))]),
             bone("talons", "body", (0, 1, 0.5), [cube((0.5, 0.75, 0.5), (0.5, 1.5, 0.5)),
                                                  cube((-0.5, 0.75, 0.5), (0.5, 1.5, 0.5)),
                                                  cube((0.5, 0.25, 0.0), (0.5, 0.5, 1)),
                                                  cube((-0.5, 0.25, 0.0), (0.5, 0.5, 1))])]
    for side, s in SIDES.items():
        bones += [bone(f"wing_{side}", "body", (1.0 * s, 2.75, -0.5),
                       [cube((2.25 * s, 2.75, -1.25), (2.5, 0.5, 0.5)), cube((2.25 * s, 2.75, 0.25), (2.5, 0.5, 2.5))]),
                  bone(f"wing_{side}_tip", f"wing_{side}", (3.5 * s, 2.75, -0.5),
                       [cube((4.25 * s, 2.75, -1.0), (1.5, 0.5, 0.5)), cube((4.25 * s, 2.75, 0.25), (1.5, 0.5, 2))])]
    return geometry(MODEL, bones, 1, 1, 0.25)


def materials() -> dict:
    brass = {"material": "brass", "finish": ["worn"]}
    tin = {"material": "steel", "finish": ["worn"]}
    return {"root": brass, "body": {"material": "brass", "finish": ["rivets"]}, "head": brass,
            "beak": {"material": "cast_iron", "finish": ["soot"]}, "eyes": {"material": "resonance", "finish": ["glow"]},
            "key": brass, "tail": {"material": "linen", "finish": ["stitching"]},
            "talons": {"material": "cast_iron"},
            "wing_l": tin, "wing_r": tin, "wing_l_tip": tin, "wing_r_tip": tin}


def wings(t: float, period: float, span: float) -> dict:
    """A beat: z lowers the +x side, so the left wing beats down on +z and the right on -z; the tip lags."""
    beat = wave(t, period)
    tip = wave(t, period, -0.9)
    return {"wing_l": turn(0, 0, span * beat), "wing_r": turn(0, 0, -span * beat),
            "wing_l_tip": turn(0, 0, 0.6 * span * tip), "wing_r_tip": turn(0, 0, -0.6 * span * tip)}


def idle(t: float) -> dict:
    """1 s: it hovers, eight quick beats, bobbing with each downstroke, its head cocking, its key turning."""
    return {**wings(t, 0.125, 40), "body": turn(-10, 0, 3 * wave(t, 1.0), move=(0, 0.35 * wave(t, 0.125, -1.6), 0)),
            "head": turn(5, 25 * blip(t, 0.35, 0.1) - 20 * blip(t, 0.75, 0.1), 0),
            "tail": turn(-10 + 5 * wave(t, 0.5)), "key": turn(0, 360 * t, 0), "talons": turn(20)}


def fly(t: float) -> dict:
    """1 s: forward flight, nose down, four long strokes, the tail steering."""
    return {**wings(t, 0.25, 50), "body": turn(15, 0, 4 * wave(t, 1.0), move=(0, 0.4 * wave(t, 0.25, -1.6), 0)),
            "head": turn(-12), "tail": turn(5 * wave(t, 0.5), 0, 6 * wave(t, 1.0)),
            "key": turn(0, 720 * t, 0), "talons": turn(45)}


def attack(t: float) -> dict:
    """0.6 s: it pulls back, wings flared, then lunges and stabs its beak at 0.3 s, and beats away."""
    draw = ramp(t, 0.0, 0.22) * (1 - ramp(t, 0.24, 0.3))
    stab = ramp(t, 0.24, 0.3) * (1 - ramp(t, 0.38, 0.6))
    pose = wings(t, 0.15, 35 + 20 * draw)
    pose.update({"body": turn(-25 * draw + 30 * stab, 0, 0, move=(0, 0.5 * draw, 1.5 * draw - 3.0 * stab)),
                 "head": turn(-20 * draw + 25 * stab, 0, 0, move=(0, 0, -1.0 * stab)),
                 "beak": turn(10 * stab), "tail": turn(-25 * draw + 15 * stab), "talons": turn(-30 * draw),
                 "key": turn(0, 540 * t, 0)})
    return pose


def death(t: float) -> dict:
    """1 s, held: the wings seize half spread and buckle, the key spins loose, it rolls and drops nose first."""
    seize = ramp(t, 0.0, 0.2)
    roll = ramp(t, 0.1, 0.9)
    flutter = (1 - seize) * 40 * wave(t, 0.125)
    return {"wing_l": turn(0, 0, flutter + 30 * seize), "wing_r": turn(0, 0, -flutter - 10 * seize),
            "wing_l_tip": turn(0, 0, 50 * seize), "wing_r_tip": turn(0, 0, -20 * seize),
            "body": turn(50 * roll, 0, 200 * roll * roll),
            "key": turn(0, 1440 * t * (1 - t / 2), 0, move=(0, 1.5 * ramp(t, 0.3, 0.8), 0)),
            "head": turn(20 * seize, 0, 15 * seize), "eyes": turn(scale=max(0.01, 1 - ramp(t, 0.4, 0.9))),
            "tail": turn(30 * seize)}


def choreo() -> dict:
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, f, loop, **kw)
    return {"model": MODEL, "fps": 40, "springs": {},
            "clips": {"idle": s(1.0, idle, True), "fly": s(1.0, fly, True),
                      "attack": s(0.6, attack, marks=[{"t": 0.3, "note": "the peck"}]),
                      "death": s(1.0, death, "hold")}}


def effects() -> dict:
    return {"_doc": "What each merlin clip throws off (anim_fx.py bakes it in); the Harrier's own particles. "
                    "Seconds; points are model pixels from each bone's pivot.",
            "points": {"beak": {"beak": [0, 0, -1.5]}, "vent": {"body": [0, 0, 3]}, "tail": {"tail": [0, 0, 2]}},
            "clips": {"idle": [{"t": [0.0, 0.875], "every": 0.125, "sound": "minecraft:entity.phantom.flap",
                                "volume": 0.15, "pitch": 2.0},
                               {"t": 0.5, "particle": P + "soot", "from": "vent", "count": 1, "speed": 0.01}],
                      "fly": [{"t": [0.0, 0.75], "every": 0.25, "sound": "minecraft:entity.phantom.flap",
                               "volume": 0.2, "pitch": 1.8},
                              {"t": [0.0, 0.5], "every": 0.5, "particle": P + "soot", "from": "vent", "count": 1,
                               "speed": 0.01}],
                      "attack": [{"t": 0.3, "sound": "minecraft:block.anvil.place", "volume": 0.3, "pitch": 2.0,
                                  "note": "the peck"},
                                 {"t": 0.3, "particle": P + "spark", "from": "beak", "count": 4, "spread": 0.03,
                                  "speed": 0.1}],
                      "death": [{"t": 0.0, "sound": "minecraft:block.chain.fall", "volume": 0.5, "pitch": 1.8},
                                {"t": 0.05, "particle": P + "soot", "from": "vent", "count": 5, "spread": 0.1,
                                 "speed": 0.04},
                                {"t": 0.1, "particle": P + "thread", "from": "tail", "count": 3, "spread": 0.1,
                                 "speed": 0.03},
                                {"t": 0.15, "particle": P + "spark", "from": "vent", "count": 3, "speed": 0.08}]}}


if __name__ == "__main__":
    write(HERE, {f"{MODEL}.geo.json": model(), f"{MODEL}.materials.json": materials(),
                 f"{MODEL}.choreo.json": choreo(), f"{MODEL}.effects.json": effects()})
