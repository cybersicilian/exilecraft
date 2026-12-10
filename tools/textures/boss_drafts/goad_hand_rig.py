#!/usr/bin/env python3
"""The Sapper Leviathan's goad-hand (docs/bosses/13-sapper-leviathan.md § Adds, #2101): one of the automaton handlers
who drove the worm, in a tarred apron with a forked goad. They have no part in the fight: they are the hangar's muster,
the woken crew that raids the nearest town (Act 9 plot).

    python3 tools/textures/boss_drafts/goad_hand_rig.py && python3 tools/textures/bosses.py --only sapper_leviathan --model goad_hand

Writes ``goad_hand.geo.json``, ``.materials.json`` (added to the Leviathan's), ``.choreo.json`` and ``.effects.json``
beside this file. Model pixels, y up, feet at 0, front -z; 12 × 28 × 8 px, the goad's fork standing above its head.
l is its left, +x in the file.

- ``hips`` > ``thigh_l`` / ``thigh_r`` > ``shin_l`` / ``shin_r`` (steel, bronze feet), ``apron`` (tarred linen, hung
  from the belt to the knees), ``torso`` (bellbronze, the order's bronze, as the plates it drove) > ``head`` (a bronze
  pot with a visor slit) > ``eye`` (the slit's blue Resonance glow), ``arm_l`` > ``fore_l``, ``arm_r`` > ``fore_r``
  > ``goad`` (an iron pole held upright at its side) > ``goad_fork`` (two tines, their tips the goad's blue arc).

Clips: ``idle`` (it shifts its weight, its visor turns), ``walk`` (a stiff march, the goad's foot swinging),
``attack`` (it levels the goad and jabs, the fork arcing blue on the hit), ``death`` (its knees go, it pitches
forward and its eye goes out). Its matter is the Leviathan's set: the goad's spark, grit off the bronze.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from geo_rig import blip, bone, geometry, ramp, sampled, turn, wave, write  # noqa: E402

MODEL = "goad_hand"
P = "exile_frontier:sapper_leviathan/"
STEP = 0.05
SIDES = {"l": 1, "r": -1}
HAND_Y = 11.75


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []),
             bone("hips", "root", (0, 12, 0), [cube((0, 12.5, 0), (6, 3, 4))]),
             bone("apron", "hips", (0, 14.5, -2.25), [cube((0, 10.5, -2.5), (7, 9, 0.5)),
                                                      cube((0, 14.25, 0), (7, 1, 4.5))])]
    for side, s in SIDES.items():
        x = 1.75 * s
        bones += [bone(f"thigh_{side}", "hips", (x, 11.5, 0), [cube((x, 9.0, 0), (2.5, 5.5, 2.5))]),
                  bone(f"shin_{side}", f"thigh_{side}", (x, 6.0, 0), [cube((x, 3.5, 0), (2.25, 5.5, 2.25)),
                                                                     cube((x, 0.75, -0.75), (3, 1.5, 4))])]
    bones += [bone("torso", "hips", (0, 14, 0), [cube((0, 18.5, 0), (8, 8, 5)), cube((0, 19.5, -2.75), (5, 4, 0.5))]),
              bone("head", "torso", (0, 22.5, 0), [cube((0, 23, 0), (2, 1, 2)), cube((0, 25.5, 0), (4.5, 4.5, 4.5)),
                                                   cube((0, 27.75, 0), (3, 0.5, 3))]),
              bone("eye", "head", (0, 26, -2.25), [cube((0, 26, -2.4), (3, 0.75, 0.5))])]
    for side, s in SIDES.items():
        x = 5.25 * s
        bones += [bone(f"arm_{side}", "torso", (x, 21.5, 0), [cube((x, 19.5, 0), (2, 5, 2))]),
                  bone(f"fore_{side}", f"arm_{side}", (x, 17.0, 0), [cube((x, 14.75, 0), (2, 4.5, 2)),
                                                                     cube((x, HAND_Y, 0), (2.5, 1.5, 2.5))])]
    x = -5.25
    bones += [bone("goad", "fore_r", (x, HAND_Y, 0), [cube((x, 15.0, 0), (1, 26, 1))]),
              bone("goad_fork", "goad", (x, 28.0, 0), [cube((x, 28.25, 0), (3, 0.5, 0.75)),
                                                      cube((x - 1.25, 29.75, 0), (0.5, 3, 0.5)),
                                                      cube((x + 1.25, 29.75, 0), (0.5, 3, 0.5))]),
              bone("goad_tips", "goad_fork", (x, 31.0, 0), [cube((x - 1.25, 31.5, 0), (0.5, 0.5, 0.5)),
                                                           cube((x + 1.25, 31.5, 0), (0.5, 0.5, 0.5))])]
    return geometry(MODEL, bones, 2, 2.5, 1.0)


def materials() -> dict:
    steel = {"material": "steel"}
    bronze = {"material": "bellbronze", "finish": ["verdigris", "rivets"]}
    out = {"root": steel, "hips": steel, "apron": {"material": "tar_linen", "finish": ["stitching"]},
           "torso": bronze, "head": {"material": "bellbronze", "finish": ["verdigris"]},
           "eye": {"material": "resonance", "finish": ["glow"]},
           "goad": {"material": "iron", "finish": ["rust"]}, "goad_fork": {"material": "iron", "finish": ["rust"]},
           "goad_tips": {"material": "resonance", "finish": ["glow"]}}
    for side in SIDES:
        out.update({f"thigh_{side}": steel, f"shin_{side}": steel, f"arm_{side}": steel, f"fore_{side}": bronze})
    return out


def idle(t: float) -> dict:
    """4 s: weight from foot to foot, the visor turning to look, the eye flickering."""
    return {"hips": turn(0, 0, 1.5 * wave(t, 4.0), move=(0.3 * wave(t, 4.0), 0, 0)),
            "torso": turn(1.0 * wave(t, 2.0), 0, -1.5 * wave(t, 4.0)),
            "head": turn(0, 25 * blip(t, 1.2, 0.4) - 20 * blip(t, 2.8, 0.4), 0),
            "eye": turn(scale=1 + 0.15 * blip(t, 3.5, 0.1)),
            "apron": turn(1.5 * wave(t, 4.0, 1.0)),
            "fore_r": turn(-4 + 1 * wave(t, 2.0))}


def walk(t: float) -> dict:
    """1 s: a stiff march, a stride every half second, the goad planted like a staff and lifted between."""
    stride = wave(t, 1.0)
    knee = lambda phase: 30 * max(0.0, wave(t, 1.0, phase))
    return {"thigh_l": turn(-25 * stride), "thigh_r": turn(25 * stride),
            "shin_l": turn(knee(-1.4)), "shin_r": turn(knee(1.74)),
            "hips": turn(0, 6 * stride, 0, move=(0, 0.4 * abs(wave(t, 0.5)), 0)),
            "torso": turn(3, -6 * stride, 0), "arm_l": turn(18 * stride),
            "arm_r": turn(-10 * stride), "fore_r": turn(-6), "apron": turn(8 * abs(stride)),
            "head": turn(0, 3 * stride, 0)}


def attack(t: float) -> dict:
    """1 s: it raises its arm and tips the goad down to level, fork forward, then jabs at 0.55 s and holds the arc."""
    level = ramp(t, 0.0, 0.35) * (1 - ramp(t, 0.8, 1.0))
    jab = ramp(t, 0.48, 0.56) * (1 - ramp(t, 0.7, 0.9))
    return {"arm_r": turn(-55 * level - 15 * jab, 0, 0),
            "fore_r": turn(-20 * level, 0, 0),
            "goad": turn(165 * level, -10 * level, 0, move=(0, 0, -3 * jab)),
            "torso": turn(6 * level + 8 * jab, 20 * level - 10 * jab, 0),
            "thigh_r": turn(-15 * jab), "shin_r": turn(15 * jab), "thigh_l": turn(12 * level),
            "hips": turn(0, 10 * level, 0, move=(0, -0.5 * jab, -1.0 * jab)),
            "goad_tips": turn(scale=1 + 0.8 * blip(t, 0.56, 0.06))}


def death(t: float) -> dict:
    """1.2 s, held: the knees give, it pitches onto its face and the goad clatters down; the eye dims out."""
    knees = ramp(t, 0.0, 0.35)
    fall = ramp(t, 0.3, 0.8)
    fall = fall * fall
    return {"thigh_l": turn(-10 * knees), "thigh_r": turn(-12 * knees),
            "shin_l": turn(80 * knees * (1 - fall) + 10 * fall), "shin_r": turn(85 * knees * (1 - fall) + 10 * fall),
            "hips": turn(80 * fall, 0, 0, move=(0, -4.5 * knees - 5.0 * fall, -4.0 * fall)),
            "torso": turn(10 * knees), "head": turn(-15 * fall, 10 * fall, 0),
            "arm_r": turn(-30 * fall, 0, -20 * fall), "goad": turn(0, 0, -60 * ramp(t, 0.2, 0.7)),
            "eye": turn(scale=max(0.01, 1 - ramp(t, 0.6, 1.1)))}


def choreo() -> dict:
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, f, loop, **kw)
    return {"model": MODEL, "fps": 20,
            "springs": {"apron": {"driver": "hips", "stiffness": 120, "damping": 8, "gain": 0.05, "limit": 10,
                                  "axes": [1, 0, 1]}},
            "clips": {"idle": s(4.0, idle, True), "walk": s(1.0, walk, True),
                      "attack": s(1.0, attack, marks=[{"t": 0.56, "note": "the jab"}]),
                      "death": s(1.2, death, "hold")}}


def effects() -> dict:
    return {"_doc": "What each goad-hand clip throws off (anim_fx.py bakes it in); the Leviathan's own particles. "
                    "Seconds; points are model pixels from each bone's pivot.",
            "points": {"tips": {"goad_tips": [0, 0.5, 0]}, "feet": {"shin_l": [0, -5.5, 0], "shin_r": [0, -5.5, 0]}},
            "clips": {"walk": [{"t": 0.0, "sound": "minecraft:block.chain.step", "volume": 0.5, "pitch": 0.8},
                               {"t": 0.5, "sound": "minecraft:block.chain.step", "volume": 0.5, "pitch": 0.75}],
                      "attack": [{"t": 0.2, "sound": "minecraft:block.chain.place", "volume": 0.7, "pitch": 1.2},
                                 {"t": 0.56, "sound": "minecraft:block.respawn_anchor.charge", "volume": 0.6,
                                  "pitch": 1.8, "note": "the goad's arc"},
                                 {"t": [0.52, 0.72], "every": 0.05, "particle": P + "goad_spark", "from": "tips",
                                  "count": 2, "spread": 0.05, "speed": 0.08}],
                      "death": [{"t": 0.3, "sound": "minecraft:block.anvil.land", "volume": 0.5, "pitch": 1.4},
                                {"t": 0.75, "sound": "minecraft:block.chain.break", "volume": 0.8, "pitch": 0.9},
                                {"t": 0.75, "particle": P + "grit", "from": "feet", "ground": 1, "count": 4,
                                 "spread": 0.3, "speed": 0.05}]}}


if __name__ == "__main__":
    write(HERE, {f"{MODEL}.geo.json": model(), f"{MODEL}.materials.json": materials(),
                 f"{MODEL}.choreo.json": choreo(), f"{MODEL}.effects.json": effects()})
