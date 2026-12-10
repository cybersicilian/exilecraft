#!/usr/bin/env python3
"""The Archon's clips and what they throw off (docs/bosses/22-archon.md § Animations), written beside this file as
``archon.choreo.json`` and ``archon.effects.json`` (ChatGPT's draft, ``archon.geo.json`` from ``archon_build.py``,
stands as drawn: its sizes are the plan's). Run:

    python3 tools/textures/boss_drafts/archon_clips.py

The Java side (``boss/archon/ArchonRig``) names the same clips, events from 70 in the plan's order. The Count's lamps
are not posed here: the model dims them by the synced count. Signs, in the model file's axes: an arm comes forward by
``+x``; the right arm swings out by ``-z`` (the left by ``+z``); the left wing opens by ``+y`` (the right by ``-y``).
"""
from __future__ import annotations

import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_rig import blip, ramp, sampled, turn, write  # noqa: E402

STEP = 0.05
LAMPS = 15
OWN = "exile_frontier:archon/"
TONE, RIME, LAMP, SIGIL, DUST = (OWN + n for n in ("fork_tone", "rime_flake", "lamp_spark", "seal_line", "pod_dust"))
CHIME = "minecraft:block.amethyst_block.chime"


def wave(t: float, period: float, ph: float = 0.0) -> float:
    return math.sin(2 * math.pi * t / period + ph)


def s(length: float, fn, loop=False, **extra) -> dict:
    return sampled(length, STEP, fn, loop, **extra)


def wings(open_: float, breathe: float = 0.0) -> dict:
    return {"left_wing": turn(y=open_ + breathe), "right_wing": turn(y=-open_ - breathe)}


def hold(rx: float = 0.0, rz: float = -8.0, fx: float = 0.0, lx: float = 0.0, lz: float = 0.0, lfx: float = 0.0) -> dict:
    """The arms: the right holds the Long Fork (its arm, forearm and the fork's own tilt), the left is free."""
    return {"right_arm": turn(x=rx, z=rz), "right_forearm": turn(x=fx), "left_arm": turn(x=lx, z=lz),
            "left_forearm": turn(x=lfx)}


def idle(t: float) -> dict:
    return {**wings(0, 2.0 * wave(t, 3.0)), **hold(4 * wave(t, 3.0), -8), "head": turn(y=10 * wave(t, 6.0)),
            "body": turn(x=1.0 * wave(t, 3.0))}


def walk(t: float) -> dict:
    sw = 28 * wave(t, 1.5)
    return {"left_leg": turn(x=sw), "right_leg": turn(x=-sw), **hold(-6 - 6 * wave(t, 1.5), -8, 0, -sw * 0.6),
            "coat_tail": turn(x=10 + 4 * wave(t, 0.75)), "body": turn(y=4 * wave(t, 1.5)), **wings(0, 1.5 * wave(t, 0.75))}


def stroke(direction: float):
    """Draw the fork across to one shoulder (the tines brighten), sweep 210 degrees flat at the waist, recover."""
    def pose(t: float) -> dict:
        draw = ramp(t, 0.0, 0.9)
        sweep = ramp(t, 0.9, 1.2)
        back = ramp(t, 1.2, 1.7)
        yaw = direction * (-60 * draw + 210 * sweep) * (1 - back)
        return {**hold(80 * (draw - back * draw), -8 + direction * 30 * draw * (1 - sweep), 0),
                "body": turn(y=yaw * 0.35), "fork": turn(z=direction * 90 * draw * (1 - back)),
                "fork_tines": turn(scale=1.0 + 0.15 * draw * (1 - back)), **wings(10 * sweep * (1 - back))}
    return pose


def ring_down(t: float) -> dict:
    up = ramp(t, 0.0, 1.0)
    strike = ramp(t, 1.0, 1.2)
    rec = ramp(t, 1.6, 2.0)
    return {**hold(160 * up * (1 - strike) + 40 * strike * (1 - rec), -8, -30 * up * (1 - strike)),
            "body": turn(x=-8 * up * (1 - strike) + 10 * strike * (1 - rec)),
            "fork": turn(z=4 * math.sin(60 * t) * strike * (1 - rec)), "root": turn(move=[0, -2 * blip(t, 1.2, 0.08), 0])}


def vent_call(t: float) -> dict:
    u = ramp(t, 0.0, 0.4)
    return {**hold(0, -8, 0, 100 * u, 15 * u, 10 * u), "head": turn(y=-15 * u)}


def take(t: float) -> dict:
    return {**hold(0, -8, 0, 100, 15, 10 + 40 * ramp(t, 0.0, 0.2)), "left_hand": turn(scale=1.0 - 0.2 * ramp(t, 0.0, 0.2))}


def put_back(t: float) -> dict:
    return {**hold(0, -8, 0, 100 * (1 - ramp(t, 0.1, 0.3)), 15, 50 * (1 - ramp(t, 0.0, 0.3))),
            "left_hand": turn(scale=0.8 + 0.2 * ramp(t, 0.0, 0.1))}


def seal_draw(t: float) -> dict:
    a = 2 * math.pi * ramp(t, 0.2, 1.3)
    return {**hold(0, -8, 0, 80 + 20 * math.sin(a), 10 + 20 * math.cos(a), 20), "head": turn(x=-5 * ramp(t, 0.0, 0.3))}


def long_step(t: float) -> dict:
    crouch = ramp(t, 0.0, 0.7) * (1 - ramp(t, 0.7, 0.8))
    air = ramp(t, 0.7, 1.3)
    land = blip(t, 1.35, 0.1)
    h = 64 * math.sin(math.pi * air) if 0 < air < 1 else 0.0
    return {**hold(40 * crouch, -8), **wings(80 * ramp(t, 0.2, 0.7) * (1 - ramp(t, 1.3, 1.6))),
            "root": turn(move=[0, -4 * crouch + h - 3 * land, 0]), "body": turn(x=15 * crouch + 10 * land),
            "left_leg": turn(x=-40 * crouch), "right_leg": turn(x=-40 * crouch)}


def point_cradle(t: float) -> dict:
    u = ramp(t, 0.0, 0.5)
    return {**hold(90 * u, -8, 0), "fork": turn(x=-90 * u), "head": turn(x=5 * u)}


def iteration_one(t: float) -> dict:
    """Falls to his knees and drops the fork; the cradle takes him in; the pod cycles; he steps out without the shell."""
    kneel = ramp(t, 0.0, 0.8)
    gone = ramp(t, 2.0, 3.0) * (1 - ramp(t, 5.0, 6.0))
    shell = 1 - ramp(t, 3.5, 4.5)
    return {"root": turn(move=[0, -8 * kneel * (1 - ramp(t, 5.0, 6.0)), 0], scale=max(0.01, 1 - 0.99 * gone)),
            "left_leg": turn(x=-80 * kneel * (1 - ramp(t, 5.0, 6.0))), "right_leg": turn(x=-80 * kneel * (1 - ramp(t, 5.0, 6.0))),
            "fork": turn(z=-80 * ramp(t, 0.6, 1.0), move=[0, -10 * ramp(t, 0.6, 1.0), 0]),
            "shell": turn(scale=max(0.01, shell)), **hold(-20 * kneel, -8)}


def starfall(t: float) -> dict:
    up = ramp(t, 0.0, 0.5)
    return {**hold(170 * up, -8, 0, 170 * up, 0), "fork": turn(z=90 * up),
            "fork_tines": turn(scale=1.0 + 0.2 * (blip(t, 0.7, 0.08) + blip(t, 1.0, 0.08) + blip(t, 1.3, 0.08))),
            **wings(30 * up)}


def over_again(t: float) -> dict:
    out = {**hold(0, -8), "body": turn(z=2 * math.sin(30 * t) * ramp(t, 0.0, 0.3))}
    for n in range(LAMPS):
        down = 0.1 + 0.06 * (LAMPS - 1 - n)
        up = 1.0 + 0.06 * n
        out[f"lamp_{n}"] = turn(scale=1.0 - 0.6 * blip(t, down, 0.05) + 0.4 * blip(t, up, 0.05))
    return out


def wake(t: float) -> dict:
    u = ramp(t, 0.5, 3.0)
    return {"root": turn(move=[0, 0, 24 * (1 - u)]), **wings(60 * (1 - ramp(t, 2.5, 3.5))), **hold(-10 * (1 - u), -8),
            "head": turn(x=20 * (1 - ramp(t, 3.0, 3.6))), "visor": turn(scale=0.2 + 0.8 * ramp(t, 3.0, 3.3))}


def death(t: float) -> dict:
    kneel = ramp(t, 0.3, 1.2)
    set_ = ramp(t, 1.2, 2.2)
    out = {"root": turn(move=[0, -8 * kneel, 0]), "left_leg": turn(x=-80 * kneel), "right_leg": turn(x=-80 * kneel),
           **hold(40 * kneel * (1 - set_) + 50 * set_, -8), "fork": turn(z=-15 * set_, move=[0, -8 * set_, 0]),
           "fork_tines": turn(scale=1.0 + 0.1 * abs(math.sin(25 * t)) * ramp(t, 2.2, 2.4) * (1 - ramp(t, 5.0, 6.0))),
           "head": turn(x=20 * ramp(t, 2.0, 3.0)), "visor": turn(scale=max(0.01, 1 - ramp(t, 5.0, 5.8)))}
    for n in range(LAMPS):
        out[f"lamp_{n}"] = turn(scale=max(0.01, 1 - ramp(t, 2.5 + 0.2 * n, 2.7 + 0.2 * n)))
    return out


def counted_out(t: float) -> dict:
    """The finisher: he raises the left hand to the pods and counts; at zero it closes."""
    return {**hold(0, -8, 0, 100 * ramp(t, 0.0, 0.4), 15, 50 * ramp(t, 2.8, 3.0)), "head": turn(x=-8 * ramp(t, 0.0, 0.5))}


def clips() -> dict:
    return {
        "idle": s(3.0, idle, True), "walk": s(1.5, walk, True),
        "wake": s(4.0, wake, marks=[{"t": 4.0, "note": "the reveal ends (WAKE_TICKS 80)"}]),
        "tuning_stroke": s(1.7, stroke(1.0), marks=[{"t": 0.9, "note": "the sweep: 210 degrees at the waist"}]),
        "stroke_return": s(1.6, stroke(-1.0), ground=True, marks=[{"t": 0.9, "note": "the sweep back"}]),
        "ring_down": s(2.0, ring_down, ground=True, marks=[{"t": 1.2, "note": "the pommel strikes: the ring goes out"}]),
        "vent_call": s(0.6, vent_call), "take": s(0.4, take), "put_back": s(0.3, put_back),
        "seal_draw": s(1.5, seal_draw), "long_step": s(1.6, long_step, marks=[{"t": 1.35, "note": "he lands"}]),
        "point_cradle": s(1.2, point_cradle),
        "iteration_one": s(7.0, iteration_one, ground=True, marks=[{"t": 6.0, "note": "he steps out without the shell"}]),
        "starfall": s(1.5, starfall), "over_again": s(2.0, over_again),
        "counted_out": s(3.0, counted_out, marks=[{"t": 1.0, "note": "seized (COUNTED_SEIZE 20)"},
                                                  {"t": 2.9, "note": "zero: put back to nothing"}]),
        "death": s(6.0, death, "hold", ground=True, marks=[{"t": 6.0, "note": "removed (DEATH_TICKS 120)", "end": True}]),
    }


def sound(t, sid: str, volume: float = 1.0, pitch: float = 1.0, note: str | None = None) -> dict:
    out = {"t": t, "sound": sid, "volume": volume, "pitch": pitch}
    if note:
        out["note"] = note
    return out


def fx(t, particle: str, src: str, **kw) -> dict:
    return {"t": t, "particle": particle, "from": src, **kw}


def effects() -> dict:
    points = {"tines": {"fork_tines": [0, 20, 0]}, "pommel": {"fork_pommel": [0, 0, 0]},
              "hand": {"left_hand": [0, -2, 0]}, "collar": {"collar": [0, 0, 0]}, "feet": {"root": [0, 0, 0]},
              "lamps": {f"lamp_{n}": [0, 0, 0] for n in range(LAMPS)}, "shell": {"shell": [0, 17, 2]}}
    clips_ = {
        "idle": [fx([0.0, 3.0], RIME, "collar", every=0.75, count=1, speed=0.01)],
        "wake": [sound(0.0, "minecraft:block.iron_door.open", 2.5, 0.5, "the pod opens"),
                 fx([0.5, 3.0], DUST, "shell", every=0.3, count=2, speed=0.03),
                 sound(3.1, "minecraft:block.beacon.activate", 2.0, 1.2, "the visor lights")],
        "tuning_stroke": [sound(0.0, CHIME, 2.0, 0.7, "the tines brighten"),
                          sound(0.9, "minecraft:entity.player.attack.sweep", 2.5, 0.6),
                          fx([0.9, 1.2], TONE, "tines", every=0.05, count=2, speed=0.05)],
        "stroke_return": [sound(0.9, "minecraft:entity.player.attack.sweep", 2.5, 0.65),
                          fx([0.9, 1.2], TONE, "tines", every=0.05, count=2, speed=0.05)],
        "ring_down": [sound(1.2, "minecraft:block.bell.use", 3.0, 0.5, "the pommel strikes"),
                      fx(1.2, TONE, "pommel", ground=1, ring=1.0, count=24, speed=0.3),
                      {**sound([1.3, 1.9], CHIME, 1.2, 1.0), "every": 0.2}],
        "vent_call": [sound(0.2, "minecraft:block.piston.extend", 1.6, 0.6)],
        "take": [sound(0.0, "minecraft:block.beacon.power_select", 2.0, 1.4, "a lamp flares"),
                 fx(0.0, LAMP, "hand", count=6, speed=0.08)],
        "put_back": [sound(0.0, "minecraft:entity.enderman.teleport", 2.0, 0.6)],
        "seal_draw": [fx([0.2, 1.3], SIGIL, "hand", every=0.05, count=1, speed=0.0)],
        "long_step": [sound(0.7, "minecraft:entity.goat.long_jump", 2.0, 0.6),
                      sound(1.35, "minecraft:block.anvil.land", 2.0, 0.6),
                      fx(1.35, RIME, "feet", ground=1, ring=1.2, count=20, speed=0.2)],
        "iteration_one": [sound(0.6, "minecraft:block.chain.fall", 2.5, 0.6, "the fork falls"),
                          sound(2.0, "minecraft:block.iron_door.close", 3.0, 0.4, "the cradle takes him"),
                          fx([2.0, 5.0], DUST, "shell", every=0.2, count=3, speed=0.05),
                          sound(5.5, "minecraft:block.iron_door.open", 3.0, 0.5, "he steps out")],
        "starfall": [*[sound(0.7 + 0.3 * k, CHIME, 3.0, 0.5 + 0.25 * k, "the tines ring" if k == 0 else None)
                       for k in range(3)], fx([0.7, 1.3], TONE, "tines", every=0.1, count=3, speed=0.1)],
        "over_again": [sound(0.0, "minecraft:block.beacon.deactivate", 2.0, 2.0, "the lamps run backward"),
                       fx([0.1, 1.9], LAMP, "lamps", every=0.3, count=1, speed=0.02)],
        "counted_out": [{**sound([0.5, 2.8], "minecraft:block.note_block.hat", 2.0, 0.8), "every": 0.15},
                        sound(2.9, "minecraft:block.beacon.deactivate", 3.0, 0.5, "zero")],
        "death": [sound(1.2, "minecraft:block.chain.place", 2.0, 0.6, "he sets the fork down"),
                  {**sound([2.2, 5.0], CHIME, 1.0, 0.8), "every": 0.4},
                  *[fx(2.6 + 0.2 * n, LAMP, f"lamp_{n}", count=3, speed=0.03) for n in range(LAMPS)],
                  sound(5.6, "minecraft:block.beacon.deactivate", 3.0, 0.4, "the last lamp")],
    }
    return {"_doc": "What each Archon clip throws off, written by archon_clips.py. Its own particles, "
                    "exile_frontier:archon/<name> (boss_particles/archon.json); vanilla sounds stand in.",
            "points": points, "clips": clips_}


def main() -> None:
    write(HERE, {"archon.choreo.json": {"_doc": "The Archon's clips as key poses (anim.py), written by archon_clips.py.",
                                        "model": "archon", "fps": 20, "clips": clips()},
                 "archon.effects.json": effects()})


if __name__ == "__main__":
    main()
