#!/usr/bin/env python3
"""The Archon's clips and what they throw off (docs/bosses/22-archon.md § Animations), written beside this file as
``archon.choreo.json`` and ``archon.effects.json`` (ChatGPT's draft, ``archon.geo.json`` from ``archon_build.py``,
stands as drawn: its sizes are the plan's). Run:

    python3 tools/textures/boss_drafts/archon_clips.py

The Java side (``boss/archon/ArchonRig``) names the same clips, events from 70 in the plan's order. The Count's lamps
are not posed here: the model dims them by the synced count. Signs, in the model file's axes (he faces -z): a hanging
limb swings forward by ``-x`` (``hold`` takes forward as positive and turns it), a shin folds back by ``+x``, the body
and head lean forward by ``+x``; the right arm swings out by ``-z`` (the left by ``+z``); the left wing opens by ``+y``
(the right by ``-y``).
"""
from __future__ import annotations

import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_rig import blip, extent, ramp, sampled, settled, turn, write  # noqa: E402

with open(os.path.join(HERE, "archon.geo.json")) as _f:
    GEO = json.load(_f)["minecraft:geometry"][0]
REST_LOW = extent(GEO, {})[0]
from kneel import apply as kneeling  # noqa: E402  (his broken legs: #2093)
import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)

STEP = 0.05
LAMPS = 15
OWN = "exile_frontier:archon/"
TONE, RIME, LAMP, SIGIL, DUST = (OWN + n for n in ("fork_tone", "rime_flake", "lamp_spark", "seal_line", "pod_dust"))
CHIME = "minecraft:block.amethyst_block.chime"


def wave(t: float, period: float, ph: float = 0.0) -> float:
    return math.sin(2 * math.pi * t / period + ph)


def s(length: float, fn, loop=False, into: float = 0.25, out: float = 0.35, **extra) -> dict:
    """A clip sampled every STEP. An action clip (not a loop) eases out of the idle's first pose and back into it, or
    only out of it when it holds (death) or hands on (``out=0``), so nothing pops on or stops dead."""
    if loop is not True:
        fn = settled(fn, idle(0.0), length, into, 0.0 if loop == "hold" else out)
    return sampled(length, STEP, fn, loop, **extra)


def wings(open_: float, breathe: float = 0.0) -> dict:
    return {"left_wing": turn(y=open_ + breathe), "right_wing": turn(y=-open_ - breathe)}


# The fork arm's roll, outward: the hand at x about -11, clear of the right thigh and shin. At -8 (inward) the
# hand, grip and pommel sank 2-3 px into the leg at rest and unclip turned the legs off their planted feet (#3151).
ARM_OUT = 6.0


def hold(rx: float = 0.0, rz: float | None = None, fx: float = 0.0, lx: float = 0.0, lz: float = 0.0, lfx: float = 0.0) -> dict:
    """The arms, forward and up as positive degrees: the right holds the Long Fork, the left is free; ``fx`` and
    ``lfx`` bend the elbows (forward). ``rz`` defaults to ARM_OUT, the fork hand held clear of his right leg."""
    rz = ARM_OUT if rz is None else rz
    return {"right_arm": turn(x=-rx, z=rz), "right_forearm": turn(x=-fx), "left_arm": turn(x=-lx, z=lz),
            "left_forearm": turn(x=-lfx)}


def kneel(k: float) -> dict:
    """Down on both knees by ``k`` (0 standing, 1 knelt): thighs a little forward, shins folded back under him, the
    body leaning over them. The clip is grounded, so the root drops by what the fold takes."""
    return {"left_leg": turn(x=-12 * k), "right_leg": turn(x=-12 * k), "left_shin": turn(x=100 * k),
            "right_shin": turn(x=100 * k), "left_boot": turn(x=-10 * k), "right_boot": turn(x=-10 * k),
            "body": turn(x=8 * k)}


IDLE_LEN = 6.0
# The walk, solved rather than swung (2026-12-10, the animation audit: the swung walk left its planted feet still while
# the body went on at 47.6 px/s, his MOVEMENT_SPEED 0.26). Two-bone IK, as the Foundry Keeper's stride: the thigh 10 px
# (hip 20 to knee 10), the shin 6 (to the ankle, 4 px over the sole). Each planted ankle travels STEP px back in half
# the cycle, 37.5 px/s, as far as legs of 16 px can stride; the swinging one lifts at once into a LIFT px arc. The hips
# ride as high as the planted leg reaches (the clip is grounded on its legs); the boots stay level.
THIGH, SHIN, ANKLE, STEP_LEN, LIFT, WALK_LEN = 10.0, 6.0, 4.0, 15.0, 3.0, 0.8
# How far the hips come down in a full kneel on planted feet (``crouch``): the knees end low before them, their plates clear of the floor.
KNELT = 8.5
# The Long Fork slid this far up in his fist whenever the arm moves it: its pommel rests on the floor in the idle, and
# an arm that turned with the pommel still down dragged it across the floor (#3151).
CARRY = 4.0


def idle(t: float) -> dict:
    """Six seconds, two breaths (3 s each, as the other man-sized bosses breathe) and one look round, all whole
    periods so the loop has no seam."""
    return {**wings(0, 2.0 * wave(t, 3.0)), **hold(4 * wave(t, 3.0), ARM_OUT), "head": turn(y=10 * wave(t, IDLE_LEN)),
            "body": turn(x=1.0 * wave(t, 3.0))}


def leg_ik(z: float, y: float, hip: float) -> tuple[float, float]:
    """Thigh and shin pitch (GeckoLib degrees, +X back) that put the ankle ``z`` back of the hip and ``y`` up."""
    d = min(THIGH + SHIN - 1e-3, math.hypot(z, hip - y))
    line = math.atan2(z, hip - y)
    at_hip = math.acos((THIGH ** 2 + d ** 2 - SHIN ** 2) / (2 * THIGH * d))
    at_knee = math.acos((THIGH ** 2 + SHIN ** 2 - d ** 2) / (2 * THIGH * SHIN))
    return math.degrees(line - at_hip), math.degrees(math.pi - at_knee)


def ankle(u: float) -> tuple[float, float]:
    """A foot ``u`` of the way round its cycle: planted for the first half, travelling back; swinging for the second."""
    if u < 0.5:
        return -STEP_LEN / 2 + STEP_LEN * u * 2, ANKLE
    v = (u - 0.5) * 2
    eased = v * v * (3 - 2 * v)
    return STEP_LEN / 2 - STEP_LEN * eased, ANKLE + LIFT * math.sin(math.pi * v) ** 0.6


def walk(t: float) -> dict:
    u = (t / WALK_LEN) % 1.0
    feet = {"left": ankle(u), "right": ankle((u + 0.5) % 1.0)}
    reach = (THIGH + SHIN) * 0.995
    planted = min(feet.values(), key=lambda f: f[1])
    hip = ANKLE + math.sqrt(max(0.0, reach ** 2 - planted[0] ** 2))
    pose: dict = {}
    for side, (z, y) in feet.items():
        thigh, knee = leg_ik(z, y, hip)
        pose[f"{side}_leg"], pose[f"{side}_shin"] = turn(x=thigh), turn(x=knee)
        pose[f"{side}_boot"] = turn(x=-thigh - knee)
    swing = math.cos(2 * math.pi * u)  # +1 with the left foot forward at heel strike
    # The free left arm swings back as the left foot comes forward; the right carries the Long Fork lifted off the
    # floor (slid 4 px up in his fist), the elbow a little bent, the fork kept upright against the arm's swing.
    rx, fx = 8 + 4 * swing, 20.0
    # The fork arm is held a little out from the hip (z +6) so the pommel clears the striding shin, and the coat's
    # tail flares back off the calves.
    return {**pose, **hold(rx, 6, fx, -14 * swing), "fork": turn(x=rx + fx, move=[0, 4, 0]),
            "coat_tail": turn(x=20 + 4 * math.sin(4 * math.pi * u)), "body": turn(x=3, y=4 * swing),
            **wings(0, 1.5 * math.sin(4 * math.pi * u))}


def crouch(k: float) -> dict:
    """Down over his own planted feet by ``k`` (0 standing, 1 knelt, the knees on the floor before them): the legs
    solved as the walk's are, the ankles kept where they stood under the hips, the boots level (#3151: ``kneel`` folds
    the shins back and carries the feet off their marks). The hips' drop comes with it, as ``root``'s move, so a clip
    that uses this is not grounded again."""
    hip = ANKLE + THIGH + SHIN - KNELT * k
    thigh, knee = leg_ik(0.0, ANKLE, hip)
    legs = {f"{side}_{bone}": turn(x=a) for side in ("left", "right")
            for bone, a in (("leg", thigh), ("shin", knee), ("boot", -thigh - knee))}
    # The coat's tail (14 px of cloth from the hips) is laid out behind him as he comes down, not driven into the floor.
    return {**legs, "body": turn(x=8 * k), "coat_tail": turn(x=60 * k), "root": turn(move=[0, -KNELT * k, 0])}


def stroke(direction: float):
    """Draw the fork across to one shoulder (the tines brighten, 0.9 s of wind-up), sweep 210 degrees flat at the
    waist, carry through past the line, settle."""
    def pose(t: float) -> dict:
        draw = ramp(t, 0.0, 0.9)
        sweep = ramp(t, 0.9, 1.2)
        carry = blip(t, 1.25, 0.12)
        back = ramp(t, 1.25, 1.7)
        yaw = direction * ((-60 * draw + 210 * sweep) * (1 - back) + 12 * carry)
        return {**hold(80 * draw * (1 - back), ARM_OUT + direction * 30 * draw * (1 - sweep), 0),
                "body": turn(y=yaw * 0.35), "fork": turn(z=direction * 90 * draw * (1 - back), move=[0, CARRY, 0]),
                "left_arm": turn(x=20 * draw * (1 - back), z=-direction * 20 * sweep * (1 - back)),
                "fork_tines": turn(scale=1.0 + 0.15 * draw * (1 - back)), **wings(10 * sweep * (1 - back)),
                "left_leg": turn(x=-8 * draw * (1 - back)), "right_leg": turn(x=8 * draw * (1 - back))}
    return pose


def ring_down(t: float) -> dict:
    up = ramp(t, 0.0, 0.95)
    strike = ramp(t, 0.95, 1.25)
    rec = ramp(t, 1.6, 2.2)
    # The fork stays upright in his fist (its turn undoes the arm's and the elbow's) as he lifts it to head height,
    # tines up, then drives its pommel down into the floor before him.
    arm = 110 * up * (1 - strike) + 25 * strike * (1 - rec)
    elbow = 40 * up * (1 - strike) + 10 * strike * (1 - rec)
    return {**hold(arm, ARM_OUT, elbow), "body": turn(x=-8 * up * (1 - strike) + 10 * strike * (1 - rec)),
            "fork": turn(x=arm + elbow, z=4 * math.sin(60 * t) * strike * (1 - rec),
                         move=[0, CARRY * (1 - ramp(t, 1.0, 1.2) * (1 - ramp(t, 1.45, 1.6))), 0]),
            "root": turn(move=[0, -2 * blip(t, 1.22, 0.1), 0])}


def vent_call(t: float) -> dict:
    u = ramp(t, 0.0, 0.45)
    return {**hold(0, ARM_OUT, 0, 100 * u, 15 * u, 10 * u), "head": turn(y=-15 * u)}


def take(t: float) -> dict:
    """The lamp flares and his raised fist closes (0.4 s up, the close, held, then lowered by the settle)."""
    up = ramp(t, 0.0, 0.35)
    close = ramp(t, 0.32, 0.5)
    return {**hold(0, ARM_OUT, 0, 100 * up, 15 * up, 10 * up + 40 * close), "left_hand": turn(scale=1.0 - 0.2 * close)}


def put_back(t: float) -> dict:
    """The raised fist opens: the Put back."""
    up = ramp(t, 0.0, 0.35)
    opened = ramp(t, 0.35, 0.55)
    return {**hold(0, ARM_OUT, 0, 100 * up, 15 * up, 50 * up - 40 * opened), "left_hand": turn(scale=0.8 + 0.2 * opened)}


def seal_draw(t: float) -> dict:
    up = ramp(t, 0.0, 0.35)
    a = 2 * math.pi * ramp(t, 0.35, 1.3)
    return {**hold(0, ARM_OUT, 0, up * (80 + 20 * math.sin(a)), up * (10 + 20 * math.cos(a) - 20), 20 * up),
            "head": turn(x=-5 * up)}


def long_step(t: float) -> dict:
    """Crouch on the planted fork with the wings flared (0.7 s), a ballistic vault (0.6 s in the air, so a
    1.5-block arc, as a body falls), land into a deep knee, rise."""
    crouch_ = ramp(t, 0.0, 0.7) * (1 - ramp(t, 0.66, 0.72))
    u = (t - 0.7) / 0.6
    h = 24 * 4 * u * (1 - u) if 0 < u < 1 else 0.0
    land = ramp(t, 1.28, 1.42) * (1 - ramp(t, 1.45, 1.85))
    tuck = math.sin(math.pi * u) if 0 < u < 1 else 0.0
    pose = {**hold(40 * crouch_ + 20 * tuck, ARM_OUT), **wings(80 * ramp(t, 0.2, 0.7) * (1 - ramp(t, 1.3, 1.7))),
            "fork": turn(move=[0, CARRY, 0])}
    # Not grounded (he leaves the floor on purpose): he crouches and lands over his planted feet, the arc added to
    # the hips' drop; in the air the shins tuck back.
    down = crouch(0.45 * crouch_ + 0.5 * land)
    air = {f"{side}_shin": turn(x=down["left_shin"]["rotation"][0] + 40 * tuck) for side in ("left", "right")}
    return {**pose, **down, **air, "root": turn(move=[0, h + down["root"]["position"][1], 0])}


def point_cradle(t: float) -> dict:
    u = ramp(t, 0.0, 0.5)
    # He levels the fork like a lance: the arm forward, the fork turned in his grip till its tines point ahead.
    return {**hold(40 * u, ARM_OUT, 0), "fork": turn(x=130 * u), "head": turn(x=5 * u),
            "right_leg": turn(x=10 * u), "left_leg": turn(x=-10 * u)}


TAKEN = 3.0


def iteration_one(t: float) -> dict:
    """Falls to his knees and drops the fork; the cradle takes him in; the pod cycles; he steps out without the shell."""
    k = ramp(t, 0.0, 0.8) * (1 - ramp(t, 5.0, 6.0))
    gone = ramp(t, 2.0, 3.0) * (1 - ramp(t, 5.0, 6.0))
    shell = 1 - ramp(t, 3.5, 4.5)
    # The cradle lifts him off the floor before it takes him in and sets him down after (TAKEN px): he shrinks and
    # grows about his root, which would slide feet that were still down. The fork leans out of his hand as he sinks,
    # so its pommel is never driven into the floor.
    taken = ramp(t, 1.4, 1.9) * (1 - ramp(t, 6.0, 6.4))
    down = crouch(k)
    return {**hold(20 * k, ARM_OUT), **down,
            "root": turn(move=[0, down["root"]["position"][1] + TAKEN * taken, 0], scale=max(0.01, 1 - 0.99 * gone)),
            "fork": turn(z=-80 * ramp(t, 0.0, 0.5) * (1 - ramp(t, 5.0, 6.0)), move=[0, CARRY, 0]),
            "shell": turn(scale=max(0.01, shell))}


def starfall(t: float) -> dict:
    up = ramp(t, 0.0, 0.6) * (1 - ramp(t, 1.45, 2.1))
    return {**hold(170 * up, ARM_OUT, 0, 170 * up, 0), "fork": turn(z=90 * up),
            "fork_tines": turn(scale=1.0 + 0.2 * (blip(t, 0.7, 0.08) + blip(t, 1.0, 0.08) + blip(t, 1.3, 0.08))),
            **wings(30 * up), "body": turn(x=-6 * up)}


def over_again(t: float) -> dict:
    out = {**hold(0, ARM_OUT), "body": turn(z=2 * math.sin(30 * t) * ramp(t, 0.0, 0.3) * (1 - ramp(t, 1.6, 2.0)))}
    for n in range(LAMPS):
        down = 0.1 + 0.06 * (LAMPS - 1 - n)
        up = 1.0 + 0.06 * n
        out[f"lamp_{n}"] = turn(scale=1.0 - 0.6 * blip(t, down, 0.05) + 0.4 * blip(t, up, 0.05))
    return out


WAKE_OUT = 24.0


def wake(t: float) -> dict:
    """Out of the pod in four steps (he used to glide the 24 px with both feet down, #3151): the body goes on as
    before; each foot in turn swings past the other while the other stays where it was set, and both end side by side
    under him. The fork is carried, its pommel off the floor, till he stands."""
    u = ramp(t, 0.5, 3.0)
    gone = WAKE_OUT * u  # px the body has come
    # (from, to) of the body's travel in which a foot swings, and where it stands before and after, as px come.
    steps = {"left": [(0.0, 6.0, 0.0, 12.0), (12.0, 18.0, 12.0, 24.0)],
             "right": [(6.0, 12.0, 0.0, 18.0), (18.0, 24.0, 18.0, 24.0)]}
    feet = {}
    for side, swings in steps.items():
        at, up = swings[-1][3], 0.0
        for a, b, start, end in swings:
            if gone < a:
                at = start
                break
            if gone < b:
                v = (gone - a) / (b - a)
                at, up = start + (end - start) * v * v * (3 - 2 * v), LIFT * math.sin(math.pi * v)
                break
        feet[side] = (gone - at, ANKLE + up, up > 0.0)  # how far back of the hips, how high, swinging
    reach = (THIGH + SHIN) * 0.995
    hip = ANKLE + math.sqrt(reach ** 2 - max(abs(z) for z, _, _ in feet.values()) ** 2)
    pose: dict = {}
    for side, (z, y, _) in feet.items():
        thigh, knee = leg_ik(z, y, hip)
        pose[f"{side}_leg"], pose[f"{side}_shin"] = turn(x=thigh), turn(x=knee)
        pose[f"{side}_boot"] = turn(x=-thigh - knee)
    return {**pose, "root": turn(move=[0, hip - (ANKLE + THIGH + SHIN), WAKE_OUT * (1 - u)]),
            **wings(60 * (1 - ramp(t, 2.5, 3.5))), **hold(10 * (1 - u), ARM_OUT),
            "fork": turn(move=[0, CARRY * (1 - ramp(t, 3.1, 3.5)), 0]),
            "head": turn(x=20 * (1 - ramp(t, 3.0, 3.6))), "visor": turn(scale=0.2 + 0.8 * ramp(t, 3.0, 3.3))}


def death(t: float) -> dict:
    k = ramp(t, 0.3, 1.2)
    set_ = ramp(t, 1.2, 2.2)
    out = {**kneel(k), **hold(40 * k * (1 - set_) + 50 * set_, ARM_OUT), "fork": turn(z=-15 * set_, move=[0, -8 * set_, 0]),
           "fork_tines": turn(scale=1.0 + 0.1 * abs(math.sin(25 * t)) * ramp(t, 2.2, 2.4) * (1 - ramp(t, 5.0, 6.0))),
           "head": turn(x=20 * ramp(t, 2.0, 3.0)), "visor": turn(scale=max(0.01, 1 - ramp(t, 5.0, 5.8)))}
    for n in range(LAMPS):
        out[f"lamp_{n}"] = turn(scale=max(0.01, 1 - ramp(t, 2.5 + 0.2 * n, 2.7 + 0.2 * n)))
    return out


def flinch(t: float) -> dict:
    """Hurt: a blow lands (a part breaks, a limb goes): he rocks back off it, the head snapping up, the free hand
    thrown out for balance and the fork's tines ringing, then settles forward onto his feet."""
    hit = ramp(t, 0.0, 0.12) * (1 - ramp(t, 0.2, 0.75))
    return {"body": turn(x=-12 * hit, z=4 * hit), "head": turn(x=-15 * hit), **hold(-10 * hit, ARM_OUT - 6 * hit, 0, 25 * hit, 30 * hit),
            "fork_tines": turn(scale=1.0 + 0.08 * abs(math.sin(30 * t)) * hit), **wings(8 * hit),
            "left_leg": turn(x=8 * hit), "right_leg": turn(x=-6 * hit)}


def counted_out(t: float) -> dict:
    """The finisher: he raises the left hand to the pods and counts; at zero it closes."""
    return {**hold(0, ARM_OUT, 0, 100 * ramp(t, 0.0, 0.4), 15 * ramp(t, 0.0, 0.4), 50 * ramp(t, 2.6, 2.85)),
            "head": turn(x=-8 * ramp(t, 0.0, 0.5))}


def clips() -> dict:
    return {
        "idle": s(IDLE_LEN, idle, True), "walk": s(WALK_LEN, walk, True, ground={"on": ["left_leg", "right_leg"]}),
        "wake": s(4.0, wake, into=0.0, marks=[{"t": 4.0, "note": "the reveal ends (WAKE_TICKS 80)"}]),
        "tuning_stroke": s(1.8, stroke(1.0), ground=True, marks=[{"t": 0.9, "note": "the sweep: 210 degrees at the waist"}]),
        "stroke_return": s(1.8, stroke(-1.0), ground=True, marks=[{"t": 0.9, "note": "the sweep back"}]),
        "ring_down": s(2.4, ring_down, ground=True, marks=[{"t": 1.2, "note": "the pommel strikes: the ring goes out"}]),
        "vent_call": s(1.0, vent_call), "take": s(0.9, take, marks=[{"t": 0.4, "note": "the fist closes: the Take"}]),
        "put_back": s(0.9, put_back, marks=[{"t": 0.4, "note": "the fist opens: the Put back"}]),
        "seal_draw": s(1.7, seal_draw),
        "long_step": s(2.0, long_step,
                       marks=[{"t": 1.3, "note": "he lands"}]),
        "point_cradle": s(1.6, point_cradle, ground=True),
        "iteration_one": s(7.0, iteration_one, marks=[{"t": 6.0, "note": "he steps out without the shell"}]),
        "starfall": s(2.2, starfall), "over_again": s(2.0, over_again),
        "flinch": s(0.9, flinch, into=0.08, ground=True),
        "counted_out": s(3.2, counted_out, marks=[{"t": 1.0, "note": "seized (COUNTED_SEIZE 20)"},
                                                  {"t": 2.8, "note": "zero: put back to nothing"}]),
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
              "lamps": {f"lamp_{n}": [0, 0, 0] for n in range(LAMPS)}, "shell": {"shell": [0, 17, 2]},
              **{f"lamp_{n}": {f"lamp_{n}": [0, 0, 0]} for n in range(LAMPS)}}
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
        "flinch": [sound(0.0, "minecraft:entity.iron_golem.hurt", 2.0, 0.6, "he rocks back"),
                   fx(0.05, RIME, "collar", count=6, speed=0.06)],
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


def upright_fork(choreo: dict) -> dict:
    """kneel.py poses only his arms: in its kneel strike the Long Fork is turned in his fist to stay upright (tines up)
    as the arm lifts it and drives the pommel down, as in his ring_down. It is carried ``CARRY`` px up in the fist
    whenever the arm moves it and let down only for the blow, and the arm comes back through a lifted key of its own,
    so the pommel is set down where it rests and never dragged back along the floor (#3151)."""
    clip = choreo["clips"]["kneel_strike"]
    keys = clip["keys"]
    lands = clip["marks"]["ring"][0]
    for k in keys:
        pose = k["pose"]
        if pose:
            pose["fork"] = {"rotation": [-(pose["right_arm"][0] + pose["right_forearm"][0]), 0, 0],
                            "position": [0, CARRY if k["t"] < lands else 0, 0]}
    struck, last = keys[-2], keys[-1]
    back = {bone: [v / 2 for v in (turn_["rotation"] if isinstance(turn_, dict) else turn_)]
            for bone, turn_ in struck["pose"].items()}
    back["fork"] = {"rotation": back["fork"], "position": [0, CARRY, 0]}
    last["ease"] = "out"
    keys.insert(len(keys) - 1, {"t": round((struck["t"] + last["t"]) / 2, 3), "ease": "in", "pose": back})
    return choreo


def finishers(clips: dict) -> tuple[dict, dict]:
    """Counted Out as his own four beats (ArchonFinisher: seize 12, kill 36, #3148): the left hand rising to the pods
    (the mark), the count taking hold (the seize, ending on the raised hand), the count run down to zero with the hand
    held (the kill, the fist closing at 1.8 s in), and broken, the fist opening as in the put back."""
    made, windows = fin.chain(clips, mark=("counted_out", 0.0, 0.4), seize=("counted_out", 0.4, 1.0),
                              kill=("counted_out", 1.0, 3.2), kill_impact=2.8, grip=("left_arm", "left_forearm"),
                              release=fin.at(clips["put_back"], 0.4), broken=("put_back", 0.0, 0.9),
                              labels=("the count takes them", "zero: put back to nothing"))
    return made, windows


def main() -> None:
    choreo = {"_doc": "The Archon's clips as key poses (anim.py), written by archon_clips.py; his knee clips (kneel, "
                      "drag, kneel_strike, kneel/hobble/brace/crutch per side) by kneel.py.",
              "model": "archon", "fps": 20, "clips": clips()}
    choreo = upright_fork(kneeling(choreo, "archon"))
    made, windows = finishers(choreo["clips"])
    choreo["clips"].update(made)
    fx = effects()
    fx["clips"] = fin.with_windows(fx["clips"], windows)
    write(HERE, {"archon.choreo.json": choreo, "archon.effects.json": fx})


if __name__ == "__main__":
    main()
