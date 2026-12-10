#!/usr/bin/env python3
"""The Hollow Star's clips and what they throw off (docs/bosses/20-hollow-star.md § Animations), written beside this
file as ``hollow_star.choreo.json`` (key poses, baked by ``anim.py``), ``hollow_star.effects.json`` (``anim_fx.py``)
and an empty ``hollow_star.animation.json``. Run after ``hollow_star_rig.py``:

    python3 tools/textures/boss_drafts/hollow_star_clips.py

The Java side (``boss/hollowstar/HollowStarRig``) names the same clips. The quarter turns are not a clip: the
GeoModel turns ``shell`` to ``FACING`` from ``TURN_START`` (so the turn lasts 60 ticks in phase 1 and 40 in phase 2
off one rig), and ``turn`` only shakes it. Signs, in the model file's axes: a face's ``x`` turn (+) swings it out and
down about its bottom hinge; ``root`` moves in model pixels, 8 to the block (drawn at scale 2).

- ``idle`` (6 s): bobs 4 px, the heart pulses twice, the rays shimmer one after another.
- ``turn_tell`` (2 s), ``turn`` (3 s): the seams flare and the shell shudders; the turn's settle.
- ``cast_<force>`` (2.5 to 3 s): the awake face's emblem works.
- ``lance`` (2 s), ``plate_break_<force>_<k>`` (1 s), ``emblem_dark_<force>`` (1 s).
- ``cracking`` (6 s): two heavy half-turns; ``opening`` (8 s, held): the faces fall open front first;
  ``top_lift`` (3 s, held): the lid goes up 40 blocks.
- ``gaze_<n>`` (2 s, held), ``heart_pulse`` (1.5 s), ``last_star`` (3 s, held), ``death`` (15 s, held).
- ``star_spin`` (2 s, loop) and ``star_free`` (2 s) on the loose star, ``hoard_star.choreo.json``.
"""
from __future__ import annotations

import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_rig import blip, ramp, sampled, settled, turn, write  # noqa: E402
import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)

MODEL = "hollow_star"
FORCES = ("motion", "heat", "current", "light")
STEP = 0.05
BLOCK = 8.0
OWN = "exile_frontier:hollow_star/"
MOTE, SHARD, GLINT, SPARK, MOLTEN, ARC = (OWN + n for n in ("draw_mote", "nullium_shard", "star_glint",
                                                            "seam_spark", "molten_drip", "arc_spark"))
CHIME = "minecraft:block.amethyst_block.chime"


def back(u: float) -> float:
    u = min(1.0, max(0.0, u))
    c = 1.70158
    return 1 + (c + 1) * (u - 1) ** 3 + c * (u - 1) ** 2


def shake(t: float, amp: float, hz: float = 11.0, ph: float = 0.0) -> float:
    return amp * math.sin(2 * math.pi * hz * t + ph)


def idle(t: float) -> dict:
    pulse = blip(t, 0.4, 0.25) + blip(t, 3.4, 0.25)
    pose = {"root": turn(move=[0, 4.0 * math.sin(2 * math.pi * t / 6), 0]),
            "heart": turn(scale=1.0 + 0.06 * pulse), "heart_core": turn(y=60.0 * t)}
    for n in range(8):
        pose[f"ray_{n}"] = turn(scale=1.0 + 0.06 * math.sin(2 * math.pi * (t / 1.5 - n / 8)))
    return pose


def stagger(t: float) -> dict:
    """A plate or an emblem broken by the players' hits: the shell rocks back 3 degrees off the blow and jumps 7 px on
    its stone, rings like a struck bell and settles by 1.3 s; the heart flinches small and the rays gutter."""
    # It rocks about its heart, so it lifts as it rocks: its lowest corner stays over its stone.
    knock = back(t / 0.15) * (1 - ramp(t, 0.35, 1.3))
    ring = 1 - ramp(t, 0.1, 1.2)
    pose = {"shell": turn(x=-3.0 * knock + shake(t, 0.8 * ring, 9), z=shake(t, 0.5 * ring, 7, 1.0),
                          move=[0, 7.0 * knock + 3.0 * ring, 0]),
            "heart": turn(scale=1.0 - 0.15 * blip(t, 0.12, 0.12) + 0.05 * blip(t, 0.4, 0.15))}
    for n in range(8):
        pose[f"ray_{n}"] = turn(scale=max(0.01, 1.0 - 0.5 * blip(t, 0.1 + 0.03 * n, 0.12)))
    return pose


def turn_tell(t: float) -> dict:
    return {"shell": turn(y=shake(t, 1.0 * ramp(t, 0.2, 2.0), 9), z=shake(t, 0.6 * ramp(t, 0.6, 2.0), 7, 1))}


def turn_settle(t: float) -> dict:
    return {"shell": turn(y=shake(t, 1.0 * (1 - ramp(t, 0.0, 3.0)), 6)),
            "root": turn(move=[0, -2.0 * blip(t, 2.9, 0.12), 0])}


def cast(force: str):
    lit, sign = f"face_{force}_emblem_lit", f"face_{force}_sign"

    def pose(t: float) -> dict:
        up = ramp(t, 0.0, 0.6) * (1 - ramp(t, 2.2, 2.5))
        out = {lit: turn(scale=1.0 + 0.3 * up)}
        if force == "motion":
            out[sign] = turn(z=-720.0 * ramp(t, 0.0, 2.5) ** 2)
        elif force == "heat":
            out[sign] = turn(z=-25.0 * up, move=[0, 2.0 * up, 0])
        elif force == "current":
            out[sign] = turn(move=[shake(t, 0.6 * up, 17), shake(t, 0.6 * up, 13, 1), 0])
        else:
            out[sign] = turn(scale=1.0 + 0.08 * up + 0.04 * blip(t, 1.6, 0.2))
        out[f"face_{force}"] = turn(x=shake(t, 0.4 * up, 8))
        return out
    return pose


def lance(t: float) -> dict:
    out = {}
    for force in FORCES:
        out[f"face_{force}_slit"] = turn(scale=[1.0 + 3.0 * ramp(t, 0.0, 0.5) * (1 - ramp(t, 1.6, 2.0)), 1.0, 1.0])
    out["heart_mid"] = turn(scale=1.0 + 0.1 * blip(t, 1.5, 0.1))
    return out


def plate_break(force: str, k: int):
    def pose(t: float) -> dict:
        # The crack loosens it in its frame (it shrinks clear of the beams' lips), then it is blown out and tumbles.
        out = -16.0 * ramp(t, 0.06, 0.28) - 2.0 * blip(t, 0.32, 0.06)
        loose = 1.0 - 0.15 * ramp(t, 0.0, 0.06)
        return {f"face_{force}_plate_{k}": turn(move=[0, -10.0 * ramp(t, 0.35, 1.0) ** 2, out],
                                                x=-25.0 * ramp(t, 0.3, 1.0),
                                                scale=max(0.01, loose * (1 - ramp(t, 0.5, 1.0))))}
    return pose


def emblem_dark(force: str):
    def pose(t: float) -> dict:
        return {f"face_{force}_emblem_lit": turn(scale=max(0.01, 1 - ramp(t, 0.2, 0.8))),
                f"face_{force}_sign": turn(z=shake(t, 3.0 * (1 - ramp(t, 0.0, 0.8)), 6))}
    return pose


def cracking(t: float) -> dict:
    turns = 180.0 * (ramp(t, 0.4, 2.4) + ramp(t, 3.2, 5.2))
    heavy = 2.0 * (ramp(t, 0.0, 0.4) * (1 - ramp(t, 5.4, 6.0)))
    # Each half-turn ends in a jolt: the shell hops on its plinth and drops back, never into it (it rocks about its
    # heart, so the hop also lifts the corners clear of the rocking).
    hop = 2.5 * blip(t, 2.5, 0.15) + 2.5 * blip(t, 5.3, 0.15) + 3.0 * heavy / 2.0
    pose = {"shell": turn(y=turns + shake(t, heavy, 5), x=shake(t, heavy * 0.6, 7, 1), z=shake(t, heavy * 0.6, 6, 2),
                          move=[0, hop, 0])}
    for force in FORCES:
        pose[f"face_{force}_slit"] = turn(scale=[1.0 + 2.0 * ramp(t, 4.5, 6.0), 1.0, 1.0])
    return pose


OPEN_ORDER = ("motion", "heat", "light", "current")  # front first, then the sides, the back last


def opening(t: float) -> dict:
    """The Opening (§ The memorable moment): four latches crack (ticks 0-40), the front face tips toward the Landing
    over 100 ticks and slams at tick 140; the sides and the back fall between 100 and 160."""
    pose = {"heart": turn(scale=1.0 + 0.1 * ramp(t, 6.5, 8.0))}
    for i, force in enumerate(OPEN_ORDER):
        t0, t1 = ((2.0, 7.0), (5.0, 7.6), (5.3, 7.8), (5.6, 8.0))[i]
        swing = 90.0 * ramp(t, t0, t1) ** 2 - 5.0 * blip(t, t1 + 0.12, 0.1)
        pose[f"face_{force}"] = turn(x=swing + shake(t, 1.2 * blip(t, 0.5 * i + 0.25, 0.15), 9))
    return pose


def top_lift(t: float) -> dict:
    up = 40 * BLOCK * ramp(t, 0.2, 2.9)
    return {f"cap_top_{n}": turn(move=[0, up + 2.0 * math.sin(4 * t + n) * ramp(t, 0.0, 0.5), 0], y=4.0 * ramp(t, 0.2, 2.9))
            for n in range(4)}


def gaze(n: int):
    def pose(t: float) -> dict:
        yaw = -90.0 * n if n < 3 else 90.0  # the short way round to the face it looks at
        return {"heart_mid": turn(y=yaw * ramp(t, 0.0, 0.9) - 0.06 * yaw * blip(t, 1.0, 0.15)),
                "heart_core": turn(scale=1.0 + 0.2 * ramp(t, 0.6, 2.0))}
    return pose


def heart_pulse(t: float) -> dict:
    s = 1.0 - 0.2 * ramp(t, 0.0, 0.45) + 0.5 * ramp(t, 0.45, 0.7) - 0.3 * ramp(t, 0.7, 1.5)
    return {"heart": turn(scale=s)}


def wake(t: float) -> dict:
    """Its summon: the Star wakes in the hoard. Each face's plates seat home in turn (they hang a little proud of the
    shell, then close with a jolt), its emblem flaring as the face closes, and last the heart's first beat."""
    pose = {"root": turn(move=[0, 2.0 * blip(t, 3.75, 0.2), 0])}  # the first beat lifts it off its stone
    for i, force in enumerate(FORCES):
        t0 = 0.3 + 0.7 * i
        for k in range(4):
            seat = ramp(t, t0 + 0.08 * k, t0 + 0.08 * k + 0.45)
            # Proud of the shell it hangs a little small, so it clears the frame's lips; it swells home as it seats.
            pose[f"face_{force}_plate_{k}"] = turn(move=[0, 0, -8.0 * (1 - seat) + 0.8 * blip(t, t0 + 0.08 * k + 0.5, 0.06)],
                                                   scale=1.0 - 0.15 * (1 - ramp(t, t0 + 0.08 * k + 0.35, t0 + 0.08 * k + 0.5)))
        pose[f"face_{force}_emblem"] = turn(scale=0.85 + 0.15 * ramp(t, t0 + 0.4, t0 + 0.6) + 0.12 * blip(t, t0 + 0.65, 0.1))
    pose["heart"] = turn(scale=1.0 - 0.15 * ramp(t, 3.2, 3.5) * (1 - ramp(t, 3.5, 3.7)) + 0.2 * blip(t, 3.7, 0.12))
    return pose


def last_star(t: float) -> dict:
    s = max(0.2, 1.0 - 0.8 * ramp(t, 0.0, 2.2) ** 2)
    return {"heart": turn(scale=s, y=360.0 * ramp(t, 0.0, 2.6) ** 2), "heart_mid": turn(scale=1.0 + 0.5 * ramp(t, 1.5, 3.0)),
            "heart_core": turn(scale=1.0 + 1.0 * ramp(t, 2.2, 3.0))}


def death(t: float) -> dict:
    """The memorable moment: the stars go home, the shell's light goes out seam by seam, the plates fall in, and the
    empty Star settles onto its stone, dark."""
    pose = {"heart": turn(scale=max(0.01, 0.2 * (1 - ramp(t, 1.0, 4.0)))),
            "root": turn(move=[0, -24.0 * ramp(t, 10.0, 13.5) ** 2 + 3.0 * blip(t, 13.6, 0.12), 0])}
    for i, force in enumerate(OPEN_ORDER):
        t0 = 5.0 + 1.0 * i
        pose[f"face_{force}"] = turn(x=90.0 + 4.0 * blip(t, t0, 0.15))
        for k in range(4):
            tk = t0 + 0.2 * k
            pose[f"face_{force}_plate_{k}"] = turn(move=[0, -40.0 * ramp(t, tk, tk + 0.6) ** 2, 0],
                                                   x=-20.0 * ramp(t, tk, tk + 0.6))
    for n in range(8):
        pose[f"ray_{n}"] = turn(scale=max(0.01, 1 - ramp(t, 2.0 + 0.4 * n, 2.6 + 0.4 * n)))
    for n in range(4):
        pose[f"cap_top_{n}"] = turn(move=[0, 40 * BLOCK * (1 - ramp(t, 8.0, 10.5) ** 2), 0])
    return pose


def star_spin(t: float) -> dict:
    return {"star": turn(y=180.0 * t, move=[0, math.sin(math.pi * t), 0]),
            "star_rays": turn(z=-90.0 * t, scale=1.0 + 0.1 * math.sin(2 * math.pi * t))}


def star_free(t: float) -> dict:
    return {"star": turn(scale=0.4 + 0.6 * back(t / 0.4), y=360.0 * ramp(t, 0.0, 2.0)),
            "star_core": turn(scale=1.0 + 0.4 * blip(t, 0.4, 0.2))}


def s(length: float, fn, loop=False, step: float = STEP, into: float = 0.25, out: float = 0.35, **extra) -> dict:
    """A clip sampled every ``step``. An action clip (not a loop) eases out of the idle's first pose and back into it,
    or only out of it when it holds (``"hold"``)."""
    if loop is not True:
        fn = settled(fn, idle(0.0), length, into, 0.0 if loop == "hold" else out)
    return sampled(length, step, fn, loop, **extra)


def clips() -> dict:
    out = {
        "idle": s(6.0, idle, True, 0.1),
        "turn_tell": s(2.0, turn_tell, marks=[{"t": 2.0, "note": "the turn starts (TURN_TELL 40)"}]),
        "turn": s(3.0, turn_settle, marks=[{"t": 2.0, "note": "phase 2's turn ends (40)"},
                                           {"t": 3.0, "note": "phase 1's turn ends (60)"}]),
        "lance": s(2.0, lance, marks=[{"t": 1.5, "note": "the Lance fires for 10 ticks (LANCE_TELL 30)"}]),
        "cracking": s(6.0, cracking, marks=[{"t": 6.0, "note": "phase 2 begins (CRACKING 120)"}]),
        "opening": s(8.0, opening, "hold", marks=[{"t": 7.0, "note": "the front face slams: 50% and a knockdown under it"},
                                                  {"t": 8.0, "note": "OPEN = 2: the petals become blocks (tick 160)"}]),
        "top_lift": s(3.0, top_lift, "hold"),
        "wake": s(4.5, wake, into=0.0, marks=[{"t": 4.5, "note": "the reveal ends"}]),
        "stagger": s(1.4, stagger, into=0.1),
        "heart_pulse": s(1.5, heart_pulse, marks=[{"t": 0.7, "note": "the pulse goes out"}]),
        "last_star": s(3.0, last_star, "hold"),
        "death": s(15.0, death, "hold", into=0.0, marks=[{"t": 15.0, "note": "the body is removed (DEATH 300)", "end": True}]),
    }
    for force in FORCES:
        length = 3.0 if force == "heat" else 2.5
        out[f"cast_{force}"] = s(length, cast(force))
        out[f"emblem_dark_{force}"] = s(1.0, emblem_dark(force))
        for k in range(4):
            out[f"plate_break_{force}_{k}"] = s(1.0, plate_break(force, k), into=0.0, out=0.0)
    for n in range(4):
        out[f"gaze_{n}"] = s(2.0, gaze(n), "hold")
    return out


def choreo() -> dict:
    return {"_doc": "The Hollow Star's clips as key poses (tools/textures/anim.py), written by hollow_star_clips.py. "
                    "Marks are the server's timings (HollowStarRig) for tools/textures/geo_viewer.",
            "model": MODEL, "fps": 20, "clips": clips()}


# ---- effects ----

def sound(t, sid: str, volume: float = 1.0, pitch: float = 1.0, note: str | None = None) -> dict:
    out = {"t": t, "sound": sid, "volume": volume, "pitch": pitch}
    if note:
        out["note"] = note
    return out


def fx(t, particle: str, src: str, **kw) -> dict:
    return {"t": t, "particle": particle, "from": src, **kw}


def points() -> dict:
    out = {"heart": {"heart": [0, 0, 0]}, "base": {"root": [0, 0, 0]},
           "rays": {f"ray_{n}": [0, 0, 0] for n in range(8)},
           "seams": {f"beam_v_{n}": [0, 0, 0] for n in range(4)}}
    for force in FORCES:
        out[f"emblem_{force}"] = {f"face_{force}_emblem_lit": [0, 0, 0]}
        out[f"slit_{force}"] = {f"face_{force}_slit": [0, 0, 0]}
        out[f"face_{force}"] = {f"face_{force}_plate_{k}": [0, 0, 0] for k in range(4)}
        for k in range(4):
            out[f"plate_{force}_{k}"] = {f"face_{force}_plate_{k}": [0, 0, 0]}
    return out


def clip_fx() -> dict:
    cast_fx = {
        "motion": [sound(0.0, "minecraft:block.grindstone.use", 2.5, 0.5, "the gear spins up: a rising rumble"),
                   fx([0.3, 2.5], MOTE, "emblem_motion", every=0.1, count=3, speed=-0.3, spread=4.0,
                      note="the dust thickens toward the face")],
        "heat": [sound(0.0, "minecraft:block.blastfurnace.fire_crackle", 3.0, 0.6, "the kiln roars"),
                 fx([0.6, 3.0], MOLTEN, "emblem_heat", every=0.1, count=2, speed=0.02, up=-0.1)],
        "current": [sound(0.0, "minecraft:block.beacon.ambient", 2.0, 1.8, "the coils crackle"),
                    fx([0.2, 2.5], ARC, "emblem_current", every=0.08, count=2, speed=0.15)],
        "light": [sound(0.0, "minecraft:block.beacon.power_select", 2.5, 1.4, "a rising choir chord"),
                  fx([0.5, 2.0], GLINT, "face_light", every=0.1, count=1, spread=0.6),
                  sound(1.6, CHIME, 3.0, 1.5, "the Glare's peak")],
    }
    out = {
        "idle": [fx([0.0, 6.0], MOTE, "base", every=0.5, count=2, spread=12.0, speed=-0.05, up=0.0,
                    note="dust streaming in: the Draw"),
                 sound(0.4, "minecraft:block.beacon.ambient", 1.2, 0.5, "the heart's slow beat")],
        "turn_tell": [sound(0.0, "minecraft:block.piston.contract", 3.0, 0.4, "the latches let go"),
                      fx([0.2, 2.0], SPARK, "seams", every=0.2, count=2, speed=0.05)],
        "turn": [sound(0.0, "minecraft:block.grindstone.use", 3.0, 0.35, "a cube of stone turning"),
                 sound(2.9, "minecraft:block.anvil.land", 2.0, 0.4, "it locks")],
        "lance": [sound(0.0, "minecraft:block.beacon.activate", 2.5, 1.8, "the lance draws: a whine"),
                  *[fx([0.3, 1.5], SPARK, f"slit_{f}", every=0.15, count=1, speed=0.02) for f in FORCES],
                  sound(1.5, "minecraft:entity.warden.sonic_boom", 2.5, 1.6, "it fires")],
        "cracking": [sound(0.0, "minecraft:entity.warden.emerge", 3.0, 0.5, "the Star shudders"),
                     sound(2.4, "minecraft:block.anvil.land", 3.0, 0.3), sound(5.2, "minecraft:block.anvil.land", 3.0, 0.3),
                     fx([0.4, 5.5], SHARD, "seams", every=0.25, count=2, speed=0.12),
                     fx(5.5, SPARK, "seams", count=20, speed=0.2, note="every seam splits wide")],
        "opening": [*[sound(0.5 * i + 0.25, "minecraft:block.iron_door.open", 3.0, 0.3, "a latch cracks" if i == 0 else None)
                      for i in range(4)],
                    sound(2.0, "minecraft:entity.warden.emerge", 3.0, 0.4, "the groan rises as it tips"),
                    *[x for force, t1 in zip(OPEN_ORDER, (7.0, 7.6, 7.8, 8.0)) for x in (
                        sound(t1, "minecraft:block.anvil.land", 3.0, 0.3, "a face slams" if force == "motion" else None),
                        fx(t1, SHARD, f"face_{force}", ground=1, ring=4.0, count=24, speed=0.2, up=0.15))],
                    fx([6.5, 8.0], GLINT, "heart", every=0.2, count=3, speed=0.1)],
        "top_lift": [sound(0.3, "minecraft:block.beacon.power_select", 3.0, 0.4, "the lid goes up"),
                     fx([0.3, 2.8], SHARD, "heart", every=0.3, count=2, speed=0.05, up=-0.2)],
        "wake": [*[sound(0.75 + 0.7 * i, "minecraft:block.iron_door.close", 3.0, 0.5 + 0.1 * i,
                         "a face closes" if i == 0 else None) for i in range(4)],
                 sound(3.7, "minecraft:block.respawn_anchor.charge", 3.0, 0.4, "its first beat"),
                 fx(3.7, GLINT, "heart", count=24, speed=0.3)],
        "stagger": [sound(0.0, "minecraft:block.anvil.land", 2.0, 0.6, "the shell rings, struck"),
                    fx(0.05, SPARK, "seams", count=4, speed=0.12), fx(0.1, GLINT, "rays", count=1, speed=0.05)],
        "heart_pulse": [sound(0.45, "minecraft:block.respawn_anchor.charge", 2.5, 0.5, "the heart pulses"),
                        fx(0.7, GLINT, "heart", count=16, speed=0.3)],
        "last_star": [sound(0.0, "minecraft:block.beacon.deactivate", 3.0, 0.6, "the heart collapses"),
                      fx([0.0, 2.2], MOTE, "heart", every=0.1, count=3, speed=-0.2, spread=3.0),
                      sound(2.6, CHIME, 3.0, 0.5, "one star")],
        "death": [sound(0.5, CHIME, 3.0, 1.2, "the last star goes home"),
                  fx([0.5, 4.0], GLINT, "heart", every=0.2, count=2, speed=0.05, up=0.2),
                  *[sound(2.0 + 0.4 * n, "minecraft:block.glass.break", 1.4, 1.2 - 0.07 * n) for n in range(8)],
                  *[sound(5.0 + i, "minecraft:block.anvil.land", 2.0, 0.35) for i in range(4)],
                  fx([5.0, 9.0], SHARD, "base", every=0.5, count=4, spread=6.0, up=0.1),
                  sound(13.6, "minecraft:block.respawn_anchor.deplete", 3.0, 0.4, "the empty Star settles, dark"),
                  fx(13.6, MOTE, "base", ground=1, ring=6.0, count=60, speed=0.3)],
    }
    for force in FORCES:
        out[f"cast_{force}"] = cast_fx[force]
        out[f"emblem_dark_{force}"] = [sound(0.0, "minecraft:block.beacon.deactivate", 2.5, 0.7, "an emblem goes dark"),
                                       fx(0.1, SPARK, f"emblem_{force}", count=10, speed=0.15)]
        for k in range(4):
            out[f"plate_break_{force}_{k}"] = [
                sound(0.0, "minecraft:block.anvil.break", 2.0, 0.6, "a plate pops out" if k == 0 else None),
                fx(0.05, SHARD, f"plate_{force}_{k}", count=14, speed=0.2),
                fx(0.1, GLINT, f"plate_{force}_{k}", count=6, speed=0.1)]
    for n in range(4):
        out[f"gaze_{n}"] = [sound(0.0, "minecraft:block.beacon.power_select", 2.0, 0.8, "its eye turns"),
                            fx(0.8, GLINT, "heart", count=6, speed=0.1)]
    return out


def effects() -> dict:
    return {"_doc": "What each Hollow Star clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx "
                    "plays it). Its own particles, exile_frontier:hollow_star/<name> (boss_particles/hollow_star.json); "
                    "vanilla sounds stand in until its own are recorded. The server keeps what lands. Written by "
                    "hollow_star_clips.py. Seconds; points are model pixels from each bone's pivot.",
            "points": points(), "clips": clip_fx()}


def star() -> tuple[dict, dict]:
    """The loose star's own clips (``hoard_star.geo.json``): bosses.py bakes each model's choreography on its own."""
    choreo = {"_doc": "A loose star's clips (the Hollow Star's hoard), written by hollow_star_clips.py.",
              "model": "hoard_star", "fps": 20,
              "clips": {"star_spin": sampled(4.0, STEP, star_spin, True), "star_free": sampled(2.0, STEP, star_free)}}
    fx_ = {"_doc": "What a loose star throws off, written by hollow_star_clips.py.",
           "points": {"star": {"star": [0, 0, 0]}},
           "clips": {"star_free": [sound(0.0, CHIME, 2.0, 1.6, "a star comes loose"),
                                   fx(0.2, GLINT, "star", count=8, speed=0.1)],
                     "star_spin": [fx(1.0, GLINT, "star", count=1, speed=0.02)]}}
    return choreo, fx_


def finishers(clips: dict) -> tuple[dict, dict]:
    """Drawn In as its own four beats (HollowStarFinisher: seize 10, kill 14, #3148): the cast's opening motion (the
    mark), drawing the player in to the face (the seize, held), the heart's pulse going out through them (the kill)
    and, broken, the turn's tell recoil thrown over the hold."""
    return fin.chain(clips, mark=("cast_motion", 0.0, 0.5), seize=("cast_motion", 0.5, 1.0),
                     kill=("heart_pulse", 0.0, 1.5), kill_impact=0.7, release=fin.at(clips["turn_tell"], 0.4),
                     broken=("turn_tell", 0.0, 0.9), labels=("drawn in to the face", "the pulse goes out"))


def main() -> None:
    star_choreo, star_fx = star()
    made = choreo()
    finished, windows = finishers(made["clips"])
    made["clips"].update(finished)
    fx = effects()
    fx["clips"] = fin.with_windows(fx["clips"], windows)
    write(HERE, {f"{MODEL}.choreo.json": made, f"{MODEL}.effects.json": fx,
                 f"{MODEL}.animation.json": {"format_version": "1.8.0", "animations": {}},
                 "hoard_star.choreo.json": star_choreo, "hoard_star.effects.json": star_fx})


if __name__ == "__main__":
    main()
