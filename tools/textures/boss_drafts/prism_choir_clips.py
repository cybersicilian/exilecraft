#!/usr/bin/env python3
"""The Prism Choir's clips and what they throw off (docs/bosses/19-prism-choir.md § Animations), written beside this
file as ``prism_choir.choreo.json`` (key poses, baked by ``anim.py``), ``prism_choir.effects.json`` (``anim_fx.py``)
and an empty ``prism_choir.animation.json`` (every clip is choreographed). Run after ``prism_choir_rig.py``:

    python3 tools/textures/boss_drafts/prism_choir_clips.py

The Java side (``boss/prism/PrismChoirRig``) names the same clips and times its beats by their lengths. Signs, in
the model file's axes: a bell's ``z`` turn tips its mouth outward (+) or in (-) about its trunnions; ``heart_facet_N``
slides out along its own face (0 and 2 along x, 1 and 3 along z); the hoop turns by ``-y``.

- ``idle`` (18 s, on the world clock: the server poses the bells' hitboxes from it): the hoop turns once round, the
  bells rock a degree a beat apart, the clappers bob and spin in a ripple, the heart sways and the key turns in it.
- ``descend`` (5 s, the summon and the omen): it comes down through the oculus mouth-down, like the Ring it reflects,
  and the bells turn upright one by one; the clappers kindle as each rights.
- ``hymn_aim_N`` / ``hymn_fire_N`` / ``crack_N`` (2.5 / 1.5 / 0.5 s), for each bell: it tips 20 degrees toward its
  mirror, its clapper rises; it flares and shivers as it fires; a returned beam jolts it back.
- ``unvoiced`` (held) and ``rising_chord``: it sinks 2.5 blocks with its bells drooping, then snaps them upright.
- ``invert`` (3 s): the Ring Remembers: each bell turns over in its cradle, tolls once mouth-down and rights.
- ``octave`` (11 s): every bell turns out to its mirror and shakes harder to the end.
- ``shatter`` (3 s, held): the bells burst round the ring, the hoop breaks and falls, the heart drops.
- ``keynote``, ``keynote_reel``, ``flare``, ``sweep``, ``sweep_twin``, ``held_note`` (the finisher) and ``death`` on
  the heart alone.
"""
from __future__ import annotations

import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_rig import blip, extent, merge, ramp, sampled, settled, turn, write  # noqa: E402
import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)

MODEL = "prism_choir"
BELLS = 8
STEP = 0.05
FLOOR = 64.0  # model pixels the Choir hangs over the Belfry floor, at least: what falls lands there and goes
FACET_OUT = {0: (1, 0, 0), 1: (0, 0, 1), 2: (-1, 0, 0), 3: (0, 0, -1)}
OWN = "exile_frontier:prism_choir/"
GLINT, SHARD, MOTE, RING, SPARK = (OWN + n for n in ("prism_glint", "glass_shard", "light_mote", "chord_ring",
                                                     "key_spark"))
CHIME, RESONATE = "minecraft:block.amethyst_block.chime", "minecraft:block.amethyst_block.resonate"
CLUSTER, GLASS, BELL = "minecraft:block.amethyst_cluster.break", "minecraft:block.glass.break", "minecraft:block.bell.use"


def back(u: float) -> float:
    """0 to 1 with a little overshoot past 1 (a snap that settles)."""
    u = min(1.0, max(0.0, u))
    c = 1.70158
    return 1 + (c + 1) * (u - 1) ** 3 + c * (u - 1) ** 2


def shiver(t: float, amp: float, hz: float, phase: float = 0.0) -> float:
    return amp * math.sin(2 * math.pi * hz * t + phase)


def facets(out: float, which=range(4)) -> dict:
    return {f"heart_facet_{n}": turn(move=[c * out for c in FACET_OUT[n]]) for n in which}


# ---- the ring ----

def idle(t: float) -> dict:
    # The whole ring breathes: it rises and settles 1.5 px on a 6 s swell, the heart a beat behind.
    pose = {"root": turn(move=[0, 1.5 * math.sin(2 * math.pi * t / 6), 0]), "hoop": turn(y=-360.0 * t / 18.0),
            "heart": turn(x=1.5 * math.sin(2 * math.pi * t / 6 + 1), z=2.0 * math.sin(2 * math.pi * t / 9),
                          move=[0, math.sin(2 * math.pi * t / 6), 0]),
            "key": turn(y=-360.0 * t / 18.0)}
    for n in range(BELLS):
        ph = -2 * math.pi * n / BELLS
        pose[f"bell_{n}"] = turn(z=1.2 * math.sin(2 * math.pi * t / 6 + ph))
        pose[f"bell_{n}_clapper"] = turn(y=360.0 * t / 6.0, move=[0, math.sin(2 * math.pi * t / 3 + ph), 0])
    return pose


def descend(t: float) -> dict:
    drop = 160.0 * (1 - ramp(t, 0.0, 3.6)) - 3.0 * blip(t, 3.9, 0.25)
    pose = {"root": turn(move=[0, drop, 0]), "heart": turn(y=180 * (1 - ramp(t, 0.0, 3.8))),
            "key": turn(scale=0.6 + 0.4 * ramp(t, 3.5, 4.5))}
    for n in range(BELLS):
        t0 = 1.6 + 0.3 * n
        # Each bell swings down from folded over a full second, eased in, and overshoots a little as it settles.
        up = ramp(t, t0, t0 + 1.0)
        pose[f"bell_{n}"] = turn(z=180.0 * (1 - up) - 8.0 * blip(t, t0 + 1.05, 0.15)
                                 + shiver(t, 2.0 * blip(t, t0 + 1.2, 0.15), 14))
        pose[f"bell_{n}_clapper"] = turn(move=[0, 2.0 * blip(t, t0 + 1.05, 0.12), 0],
                                         scale=max(0.01, ramp(t, t0 + 0.7, t0 + 1.0)))
    return pose


def hymn_aim(n: int):
    def pose(t: float) -> dict:
        tip = 20.0 * ramp(t, 0.0, 0.6)
        quake = shiver(t, 0.3 + 1.2 * ramp(t, 0.8, 2.5), 9)
        return {f"bell_{n}": turn(z=tip + quake, scale=1.0 + 0.03 * ramp(t, 1.8, 2.5)),
                f"bell_{n}_clapper": turn(move=[0, 2.0 * ramp(t, 0.1, 0.8), 0],
                                          scale=1.0 + 0.2 * ramp(t, 0.6, 2.5) + 0.08 * math.sin(12 * t))}
    return pose


def hymn_fire(n: int):
    def pose(t: float) -> dict:
        settle = 1 - ramp(t, 1.05, 1.5)
        flare = 1.0 + 0.1 * blip(t, 0.06, 0.12)
        return {f"bell_{n}": turn(z=20.0 * settle + shiver(t, 3.0 * (1 - ramp(t, 0.0, 1.1)), 11), scale=flare),
                f"bell_{n}_clapper": turn(move=[0, 2.0 * settle, 0], scale=1.0 + 0.25 * settle)}
    return pose


def crack(n: int):
    def pose(t: float) -> dict:
        z = -15.0 * blip(t, 0.08, 0.06) + 6.0 * blip(t, 0.25, 0.06) - 2.0 * blip(t, 0.38, 0.05)
        return {f"bell_{n}": turn(z=z), f"bell_{n}_clapper": turn(move=[0, 1.5 * blip(t, 0.1, 0.06), 0])}
    return pose


def droop(t: float, amount: float) -> dict:
    """The unvoiced pose, by ``amount``: sunk, bells drooping outward, clappers low and small."""
    pose = {"root": turn(move=[0, -40.0 * amount, 0]), "heart": turn(x=4.0 * amount)}
    for n in range(BELLS):
        pose[f"bell_{n}"] = turn(z=30.0 * amount + 3.0 * amount * math.sin(n * 1.7))
        pose[f"bell_{n}_clapper"] = turn(move=[0, -1.5 * amount, 0], scale=1.0 - 0.25 * amount)
    return pose


def unvoiced(t: float) -> dict:
    a = ramp(t, 0.0, 1.1) + 0.05 * blip(t, 1.12, 0.08)
    return droop(t, a)


def rising_chord(t: float) -> dict:
    # Gathers from the droop (the bells sag a little further, 0.3 s), then snaps up on the chord at 0.4 s and rings.
    pose = droop(t, 1.0 + 0.1 * ramp(t, 0.0, 0.3) - 1.1 * ramp(t, 0.3, 1.0))
    for n in range(BELLS):
        snap = 33.0 * (1 - ramp(t, 0.3, 0.45)) - 6.0 * blip(t, 0.5, 0.08) + 2.0 * blip(t, 0.65, 0.08) \
            if t < 0.9 else 0.0
        pose[f"bell_{n}"] = turn(z=snap)
        pose[f"bell_{n}_clapper"] = turn(move=[0, 3.0 * blip(t, 0.4, 0.1), 0], scale=1.0 + 0.3 * blip(t, 0.4, 0.1))
    return pose


def invert(t: float) -> dict:
    pose = {}
    for n in range(BELLS):
        t0 = 0.2 * n
        over = 180.0 * ramp(t, t0, t0 + 0.55)
        toll = 28.0 * blip(t, t0 + 0.7, 0.12) - 16.0 * blip(t, t0 + 0.92, 0.12) + 6.0 * blip(t, t0 + 1.08, 0.1)
        right = 180.0 * ramp(t, t0 + 1.05, t0 + 1.6)
        pose[f"bell_{n}"] = turn(z=over + toll + right)
        pose[f"bell_{n}_clapper"] = turn(scale=max(0.01, 1 - ramp(t, t0, t0 + 0.2) + ramp(t, t0 + 1.4, t0 + 1.55)))
    pose["heart"] = turn(move=[0, 2.0 * math.sin(math.pi * min(1.0, t / 3.0)), 0])
    return pose


def octave(t: float) -> dict:
    pose = {"heart": turn(y=0, move=[0, 2.0 * ramp(t, 0.0, 2.0), 0], scale=1.0 + 0.04 * ramp(t, 3.0, 11.0)),
            "key": turn(scale=1.0 + 0.3 * ramp(t, 0.0, 11.0))}
    grow = ramp(t, 1.5, 11.0)
    for n in range(BELLS):
        t0 = 0.15 * n
        pose[f"bell_{n}"] = turn(z=35.0 * back((t - t0) / 0.7) + shiver(t, 0.4 + 2.6 * grow, 8 + n * 0.5, n))
        pose[f"bell_{n}_clapper"] = turn(move=[0, 3.0 * ramp(t, t0, t0 + 1.0), 0],
                                         scale=1.0 + 0.35 * grow + 0.06 * math.sin(10 * t + n))
    return pose


with open(os.path.join(HERE, MODEL + ".geo.json")) as _f:
    GEO = json.load(_f)["minecraft:geometry"][0]
_KIDS: dict[str, list[str]] = {}
for _b in GEO["bones"]:
    _KIDS.setdefault(_b.get("parent"), []).append(_b["name"])


def _subtree(bone: str) -> set[str]:
    out, todo = set(), [bone]
    while todo:
        b = todo.pop()
        out.add(b)
        todo += _KIDS.get(b, [])
    return out


_OTHERS = {}


def landed(bone: str, x: float, y: float, z: float, drop: float, scale: float):
    """A falling piece turned (x, y, z) and dropped ``drop`` px, stopped where its own lowest corner meets the Belfry
    floor (FLOOR under the rest pose): it tumbles about the hoop's centre, so its turn alone can carry it lower."""
    if bone not in _OTHERS:
        _OTHERS[bone] = {b["name"] for b in GEO["bones"]} - _subtree(bone)
    if drop > 0:
        low = extent(GEO, {bone: turn(x=x, y=y, z=z)}, _OTHERS[bone])[0]
        drop = min(drop, max(0.0, low + FLOOR))
    return turn(x=x, y=y, z=z, move=[0, -drop, 0], scale=scale)


def shatter(t: float) -> dict:
    pose = {}
    for n in range(BELLS):
        t0 = 0.15 + 0.25 * n
        # A bell swells a little as it bursts (more would press it into the hoop) and is gone in 0.12 s.
        burst = 1.0 + 0.1 * ramp(t, t0, t0 + 0.08) if t < t0 + 0.08 else max(0.01, 1.1 * (1 - ramp(t, t0 + 0.08,
                                                                                                        t0 + 0.2)))
        pose[f"bell_{n}"] = turn(z=35.0 + shiver(t, 3.0 * (1 - ramp(t, t0 - 0.3, t0)), 9), scale=burst)
    fall = max(0.0, t - 2.0)
    for n in range(8):
        f = max(0.0, fall - 0.04 * n)
        side = 1 if n % 2 else -1
        pose[f"hoop_seg_{n}"] = landed(f"hoop_seg_{n}", side * 70.0 * min(1.0, f / 0.9), 0.0,
                                       side * 25.0 * min(1.0, f / 0.9), 260.0 * f * f, max(0.01, 1 - ramp(f, 0.75, 1.0)))
    for n in range(4):
        f = max(0.0, fall - 0.1 - 0.05 * n)
        pose[f"spoke_{n}"] = landed(f"spoke_{n}", 0.0, 0.0, -40.0 * min(1.0, f / 0.8), 240.0 * f * f,
                                    max(0.01, 1 - ramp(f, 0.75, 1.0)))
    pose["heart"] = turn(move=[0, -16.0 * ramp(t, 2.0, 2.35) + 3.0 * blip(t, 2.5, 0.1), 0],
                         x=shiver(t, 3.0 * blip(t, 2.4, 0.25), 7))
    pose["key"] = turn(scale=1.0 + 0.4 * blip(t, 2.0, 0.2))
    return pose


def stagger(t: float) -> dict:
    """A bell shattered by the players' hits: the ring is knocked off true, tips 8 degrees and drops 6 px, every bell
    swings in its cradle and rings down, the heart shivers; it rights itself by 1.4 s."""
    knock = back(t / 0.18) * (1 - ramp(t, 0.45, 1.4))
    pose = {"root": turn(move=[0, -6.0 * knock, 0]), "hoop": turn(x=-8.0 * knock, z=3.0 * knock),
            "heart": turn(x=shiver(t, 3.0 * (1 - ramp(t, 0.0, 1.0)), 7), z=-4.0 * knock)}
    for n in range(BELLS):
        ring = 1 - ramp(t, 0.1, 1.3)
        pose[f"bell_{n}"] = turn(z=10.0 * knock * math.cos(2 * math.pi * n / BELLS) + shiver(t, 5.0 * ring, 4.5, n))
    return pose


# ---- the heart ----

def keynote(t: float) -> dict:
    out = 2.0 * ramp(t, 0.0, 0.4) * (1 - ramp(t, 3.1, 3.5))
    fire = ramp(t, 1.98, 2.02) * (1 - ramp(t, 2.0, 3.5))
    return merge(facets(out, [0]), {
        "heart": turn(x=shiver(t, 2.0 * fire, 12), z=-5.0 * ramp(t, 0.0, 0.6) * (1 - ramp(t, 2.8, 3.5))
                      + shiver(t, 2.0 * fire, 13, 1.0)),
        "key": turn(scale=1.0 + 0.25 * ramp(t, 0.2, 2.0) * (1 - ramp(t, 2.0, 3.4)))})


def keynote_reel(t: float) -> dict:
    tip = 20.0 * back(t / 0.25) * (1 - ramp(t, 1.1, 2.0))
    return {"heart": turn(x=tip + shiver(t, 3.0 * (1 - ramp(t, 0.0, 1.2)), 6),
                          move=[0, -16.0 * ramp(t, 0.0, 0.3) * (1 - ramp(t, 1.0, 2.0)), 0]),
            "key": turn(scale=1.0 - 0.3 * blip(t, 0.2, 0.2))}


def flare(t: float) -> dict:
    out = 2.0 * back(t / 0.4) * (1 - ramp(t, 1.6, 2.0))
    return merge(facets(out), {"heart": turn(scale=1.0 + 0.06 * blip(t, 0.45, 0.2)),
                               "key": turn(scale=1.0 + 0.4 * ramp(t, 0.0, 0.4) * (1 - ramp(t, 1.4, 2.0)))})


def sweep(which):
    def pose(t: float) -> dict:
        return merge(facets(1.5 * ramp(t, 0.0, 0.3) * (1 - ramp(t, 5.7, 6.0)), which),
                     {"heart": turn(y=-360.0 * t / 6.0, x=shiver(t, 0.6, 9)), "key": turn(scale=1.15)})
    return pose


# (Dissonant) the heart splits along its band into three parts that drift 3 blocks (48 px) apart, 120 degrees round,
# and stay apart: the top tip with one facet, two facets, the bottom tip with the last; the key hangs in the middle.
SPLIT_PARTS = ((0.0, ("heart_tip_top", "heart_facet_0")), (120.0, ("heart_facet_1", "heart_facet_2")),
               (240.0, ("heart_tip_bottom", "heart_facet_3")))


def split(t: float) -> dict:
    crack = shiver(t, 2.5 * ramp(t, 0.0, 0.5) * (1 - ramp(t, 0.5, 0.7)), 13)
    pose = {"heart": turn(x=crack, z=shiver(t, 1.5 * blip(t, 0.5, 0.2), 11, 1.0)),
            "heart_band": turn(scale=1.0 + 0.15 * blip(t, 0.55, 0.1) - 0.1 * ramp(t, 0.6, 1.0)),
            "key": turn(scale=1.0 + 0.3 * ramp(t, 0.5, 0.9), y=90.0 * ramp(t, 0.5, 2.0))}
    for deg, bones in SPLIT_PARTS:
        out = 48.0 * ramp(t, 0.55, 2.0) + 2.0 * blip(t, 2.05, 0.15)
        dx, dz = out * math.cos(math.radians(deg)), out * math.sin(math.radians(deg))
        for b in bones:
            pose[b] = turn(move=[dx, 0, dz], y=30.0 * ramp(t, 0.55, 2.0))
    return pose


def held_note(t: float) -> dict:
    grow = ramp(t, 0.0, 2.5)
    snap = blip(t, 2.55, 0.08)
    return merge(facets(1.0 + 1.0 * grow + 1.5 * snap),
                 {"heart": turn(x=shiver(t, 0.5 + 2.0 * grow, 14), z=shiver(t, 0.5 + 2.0 * grow, 15, 1.3),
                                scale=1.0 + 0.12 * snap),
                  "key": turn(scale=1.0 + 0.4 * grow * (1 - ramp(t, 2.6, 3.0)))})


def death(t: float) -> dict:
    pose = {"heart": turn(x=shiver(t, 3.0 * (1 - ramp(t, 0.4, 1.6)), 10), z=8.0 * ramp(t, 0.9, 1.6),
                          move=[0, -12.0 * ramp(t, 0.9, 1.4), 0]),
            "heart_tip_bottom": turn(scale=max(0.01, 1 - ramp(t, 0.35, 0.55))),
            "heart_tip_top": turn(scale=max(0.01, 1 - ramp(t, 0.65, 0.85)))}
    for n in range(4):
        f = max(0.0, t - 0.9 - 0.1 * n)
        dx, _, dz = FACET_OUT[n]
        pose[f"heart_facet_{n}"] = turn(x=60 * min(1.0, f), move=[dx * 8 * min(1.0, f), -min(FLOOR, 70.0 * f * f),
                                                                   dz * 8 * min(1.0, f)])
    drop = max(0.0, t - 1.9)
    pose["key"] = turn(move=[0, -20.0 * ramp(t, 1.5, 1.9) - min(40.0, 150.0 * drop * drop) + 2.0 * blip(t, 2.45, 0.06), 0],
                       z=80.0 * ramp(t, 1.9, 2.4), scale=1.4 - 0.4 * ramp(t, 2.0, 3.0))
    return pose


def s(length: float, fn, loop=False, step: float = STEP, into: float = 0.25, out: float = 0.35, **extra) -> dict:
    """A clip sampled every ``step``. An action clip (not a loop) eases out of the idle's first pose and back into it,
    or only out of it when it holds (``"hold"``) or hands on (``out=0``); a clip chained from a held one starts where
    that one stopped (``into=0``)."""
    if loop is not True:
        fn = settled(fn, idle(0.0), length, into, 0.0 if loop == "hold" else out)
    return sampled(length, step, fn, loop, **extra)


def clips() -> dict:
    out = {
        "idle": s(18.0, idle, True, 0.1),
        "descend": s(5.0, descend, into=0.0, marks=[{"t": 5.0, "note": "the reveal ends (DESCEND_TICKS 100); the bar shows"}]),
        "unvoiced": s(1.2, unvoiced, "hold", marks=[{"t": 1.2, "note": "unvoiced: it takes 150% until the chord"}]),
        "rising_chord": s(1.2, rising_chord, into=0.0, marks=[{"t": 0.4, "note": "the chord: a 6-block ring, 3 knockback",
                                                     "ring": [0, 6]}]),
        "invert": s(3.0, invert, marks=[{"t": 3.0, "note": "the Ring Remembers ends (INVERT_TICKS 60)"}]),
        "octave": s(11.0, octave, "hold", marks=[{"t": 11.0, "note": "the beams fire (OCTAVE_TICKS 220)"}]),
        "shatter": s(3.0, shatter, "hold", into=0.4, marks=[{"t": 3.0, "note": "the heart hangs free (SHATTER_TICKS 60)"}]),
        "keynote": s(3.5, keynote, marks=[{"t": 2.0, "note": "the Keynote fires for 30 ticks"}]),
        "keynote_reel": s(2.0, keynote_reel),
        "flare": s(2.0, flare, marks=[{"t": 0.4, "note": "the white wash"}]),
        "sweep": s(6.0, sweep([0])),
        "sweep_twin": s(6.0, sweep([0, 2])),
        "held_note": s(3.0, held_note, marks=[{"t": 1.0, "note": "the held player is seized (HELD_NOTE_SEIZE 20)"},
                                              {"t": 2.5, "note": "they shatter (HELD_NOTE_KILL 50)"}]),
        "stagger": s(1.5, stagger, into=0.1),
        "split": s(2.0, split, "hold", marks=[{"t": 0.55, "note": "the heart splits (Dissonant, SPLIT 40 ticks)"}]),
        "death": s(3.0, death, "hold", marks=[{"t": 3.0, "note": "the body is removed (DEATH_TICKS 60)", "end": True}]),
    }
    for n in range(BELLS):
        out[f"hymn_aim_{n}"] = s(2.5, hymn_aim(n), "hold", marks=[{"t": 2.5, "note": "the beam fires (HYMN_AIM_TICKS 50)"}])
        out[f"hymn_fire_{n}"] = s(1.5, hymn_fire(n), into=0.0)
        out[f"crack_{n}"] = s(0.5, crack(n))
    return out


def springs() -> dict:
    return {f"bell_{n}_clapper": {"driver": f"bell_{n}", "stiffness": 70, "damping": 5, "gain": 0.1, "limit": 20,
                                  "axes": [1, 0, 1], "except": ["shatter", "death"]} for n in range(BELLS)}


def choreo() -> dict:
    return {"_doc": "The Prism Choir's clips as key poses (tools/textures/anim.py), written by prism_choir_clips.py. "
                    "Marks are the server's timings (PrismChoirRig) for tools/textures/geo_viewer.",
            "model": MODEL, "fps": 20, "springs": springs(), "clips": clips(),
            # It hangs anchored with its lowest point FLOOR px over the Belfry floor (PrismChoirEntity lifts its anchor
            # there), so it may sink that far (the Unvoiced droop, the hoop's fall) without going under.
            "aloft": FLOOR}


# ---- effects ----

def sound(t, sid: str, volume: float = 1.0, pitch: float = 1.0, note: str | None = None) -> dict:
    out = {"t": t, "sound": sid, "volume": volume, "pitch": pitch}
    if note:
        out["note"] = note
    return out


def fx(t, particle: str, src: str, **kw) -> dict:
    return {"t": t, "particle": particle, "from": src, **kw}


def points() -> dict:
    out = {"heart": {"heart": [0, 0, 0]}, "key": {"key": [0, 0, 0]}, "tip": {"heart_tip_bottom": [0, -9, 0]},
           "mouths": {f"bell_{n}": [0, 9, 0] for n in range(BELLS)},
           "clappers": {f"bell_{n}_clapper": [0, 0, 0] for n in range(BELLS)},
           "hoop": {f"hoop_seg_{n}": [50, 0, 0] for n in range(8)},
           "facets": {f"heart_facet_{n}": [0, 0, 0] for n in range(4)}}
    for n in range(BELLS):
        out[f"mouth_{n}"] = {f"bell_{n}": [0, 9, 0]}
        out[f"clapper_{n}"] = {f"bell_{n}_clapper": [0, 0, 0]}
    return out


def pitch(n: int) -> float:
    """Bell n's note on one scale (a major scale from the lowest bell)."""
    return round(0.5 * 2 ** ((0, 2, 4, 5, 7, 9, 11, 12)[n] / 12), 3)


def clip_fx() -> dict:
    out = {
        "idle": [fx(2.0 + 2.25 * n, MOTE, f"clapper_{n}", count=1, speed=0.01, up=0.02) for n in range(BELLS)]
        + [sound(9.0, RESONATE, 0.4, 0.6, "a faint hum")],
        "descend": [sound(0.0, "minecraft:block.beacon.ambient", 2.0, 0.5, "a long shimmer falling in pitch"),
                    fx([0.0, 3.6], GLINT, "hoop", every=0.4, count=1, spread=0.2),
                    *[x for n in range(BELLS) for x in (
                        sound(2.65 + 0.3 * n, CHIME, 1.4, pitch(n), f"bell {n} rights"),
                        fx(2.65 + 0.3 * n, MOTE, f"clapper_{n}", count=3, speed=0.03, up=0.02))],
                    sound(4.85, BELL, 1.2, 1.6, "it settles, ringing"), fx(4.85, SPARK, "key", count=6, speed=0.06)],
        "unvoiced": [sound(0.0, "minecraft:block.glass.hit", 1.6, 0.6, "a hand on the bells"),
                     fx(0.1, SHARD, "mouths", count=1, speed=0.03)],
        "rising_chord": [*[sound(0.35, CHIME, 2.0, pitch(n) * 0.5) for n in (0, 2, 4, 7)],
                         fx(0.4, RING, "tip", ground=1, ring=1.5, count=24, speed=0.35, note="the chord's ring"),
                         fx(0.4, GLINT, "mouths", count=2, speed=0.05)],
        "invert": [x for n in range(BELLS) for x in (
            sound(0.2 * n + 0.7, BELL, 1.4, 0.5, "the Ring's toll, through glass" if n == 0 else None),
            fx(0.2 * n + 0.7, MOTE, f"mouth_{n}", count=2, speed=0.04))],
        "octave": [*[sound(1.0 + 1.25 * n, CHIME, 1.0 + 0.15 * n, pitch(n), "a voice joins" if n == 0 else None)
                     for n in range(BELLS)],
                   fx([1.0, 11.0], MOTE, "clappers", every=0.5, count=1, speed=0.03, up=0.03),
                   fx([6.0, 11.0], GLINT, "mouths", every=0.4, count=1, spread=0.2),
                   sound(10.0, RESONATE, 2.5, 0.5, "the crescendo")],
        "shatter": [*[x for n in range(BELLS) for x in (
            sound(0.23 + 0.25 * n, GLASS, 2.0, pitch(7 - n) * 1.6, "a bell bursts, a step lower" if n == 0 else None),
            fx(0.23 + 0.25 * n, SHARD, f"mouth_{n}", count=14, speed=0.22, up=0.1),
            fx(0.23 + 0.25 * n, GLINT, f"mouth_{n}", count=4, speed=0.1))],
                    sound(2.0, BELL, 3.0, 0.5, "the last note: the Ring's toll"),
                    sound(2.05, CLUSTER, 3.0, 0.5, "the hoop breaks"),
                    fx(2.05, SHARD, "hoop", count=6, speed=0.15, up=0.05),
                    fx(2.4, SPARK, "key", count=10, speed=0.1)],
        "keynote": [sound(0.0, "minecraft:block.beacon.power_select", 1.6, 1.2, "the key's tone climbs"),
                    fx([0.4, 2.0], SPARK, "key", every=0.2, count=1, speed=0.02),
                    sound(2.0, RESONATE, 2.5, 1.0, "a held white tone"),
                    fx(2.0, GLINT, "facets", count=3, speed=0.08)],
        "keynote_reel": [sound(0.0, CLUSTER, 2.0, 0.8, "it cracks off"), fx(0.05, SHARD, "heart", count=12, speed=0.2),
                         fx(0.05, GLINT, "heart", count=6, speed=0.12)],
        "flare": [sound(0.0, "minecraft:block.beacon.activate", 1.6, 1.6, "a rising whine"),
                  sound(0.4, "minecraft:block.glass.place", 2.0, 0.6, "a soft white thump"),
                  fx(0.4, GLINT, "facets", count=8, speed=0.2), fx(0.4, MOTE, "heart", count=10, speed=0.15)],
        "sweep": [sound(0.0, "minecraft:block.beacon.ambient", 2.0, 1.4, "a steady hum"),
                  fx([0.3, 5.7], GLINT, "facets", every=0.3, count=1, speed=0.02)],
        "sweep_twin": [sound(0.0, "minecraft:block.beacon.ambient", 2.0, 1.5, "two hums"),
                       fx([0.3, 5.7], GLINT, "facets", every=0.3, count=1, speed=0.02)],
        "held_note": [sound(0.0, RESONATE, 2.0, 0.8, "one held note"),
                      {**sound([0.5, 2.4], CHIME, 1.2, 1.0), "every": 0.4},
                      fx([0.3, 2.5], MOTE, "tip", every=0.15, count=2, speed=0.03, dir=[0, -1, 0]),
                      sound(2.5, GLASS, 3.0, 1.4, "they ring like glass and shatter"),
                      fx(2.5, SHARD, "tip", count=20, speed=0.25)],
        "stagger": [sound(0.0, GLASS, 2.0, 0.8, "a bell gone: the ring lurches"), sound(0.1, BELL, 1.6, 0.7),
                    fx(0.05, GLINT, "mouths", count=1, speed=0.08), fx(0.1, MOTE, "clappers", count=1, speed=0.04)],
        "split": [sound(0.0, "minecraft:block.glass.hit", 2.0, 0.5, "the band creaks"),
                  sound(0.55, CLUSTER, 3.0, 0.6, "it splits three ways"),
                  fx(0.55, SHARD, "heart", count=16, speed=0.2), fx(0.55, GLINT, "facets", count=4, speed=0.1),
                  fx([0.6, 2.0], SPARK, "key", every=0.2, count=1, speed=0.03)],
        "death": [sound(0.35, CLUSTER, 2.0, 0.7, "the tips crack"), fx(0.45, SHARD, "tip", count=10, speed=0.15),
                  sound(0.9, GLASS, 2.5, 0.6), fx(0.95, SHARD, "facets", count=4, speed=0.1),
                  fx([1.5, 2.4], SPARK, "key", every=0.15, count=2, speed=0.04),
                  sound(2.45, BELL, 2.0, 2.0, "the key rings on the floor"), sound(2.7, BELL, 1.0, 2.0)],
    }
    for n in range(BELLS):
        out[f"hymn_aim_{n}"] = [sound(0.0, CHIME, 1.6, pitch(n), "its note, rising a fifth"),
                                sound(1.25, CHIME, 1.6, round(pitch(n) * 1.5, 3)),
                                fx([0.6, 2.5], MOTE, f"clapper_{n}", every=0.25, count=1, speed=0.02, up=0.02)]
        out[f"hymn_fire_{n}"] = [sound(0.0, RESONATE, 2.5, pitch(n) * 2, "the beam: a bright sustained tone"),
                                 fx(0.0, GLINT, f"mouth_{n}", count=6, speed=0.12),
                                 fx([0.0, 1.0], MOTE, f"mouth_{n}", every=0.1, count=1, speed=0.05, up=0.05)]
        out[f"crack_{n}"] = [sound(0.0, "minecraft:block.glass.hit", 2.0, 1.2, "a glass tick"),
                             fx(0.05, SHARD, f"mouth_{n}", count=6, speed=0.12)]
    return out


def effects() -> dict:
    return {"_doc": "What each Prism Choir clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx "
                    "plays it). Its own particles, exile_frontier:prism_choir/<name> (boss_particles/prism_choir.json); "
                    "vanilla sounds stand in until its own are recorded. The server keeps what lands (beams, rings). "
                    "Written by prism_choir_clips.py. Seconds; points are model pixels from each bone's pivot.",
            "points": points(), "clips": clip_fx()}


def finishers(clips: dict) -> tuple[dict, dict]:
    """The Held Note as its own four beats (PrismChoirFinisher: seize 10, kill 30, #3148), cut from held_note: the note
    gathering (the mark), taking hold (the seize, held), sung up to the shatter (the kill) and, broken, the Keynote
    reel's recoil thrown over the hold."""
    return fin.chain(clips, mark=("held_note", 0.0, 0.5), seize=("held_note", 0.5, 1.0), kill=("held_note", 1.0, 3.0),
                     kill_impact=2.5, release=fin.at(clips["keynote_reel"], 0.3), broken=("keynote_reel", 0.0, 0.9),
                     labels=("the note takes hold", "they shatter"))


def main() -> None:
    made = choreo()
    finished, windows = finishers(made["clips"])
    made["clips"].update(finished)
    fx = effects()
    fx["clips"] = fin.with_windows(fx["clips"], windows)
    write(HERE, {f"{MODEL}.choreo.json": made, f"{MODEL}.effects.json": fx,
                 f"{MODEL}.animation.json": {"format_version": "1.8.0", "animations": {}}})


if __name__ == "__main__":
    main()
