#!/usr/bin/env python3
"""The Siege Loom's clips, springs and effects (written by ``siege_loom_rig.py``; the plan's Animations table).

Ticks are the plan's (a clip is ticks / 20 seconds); each clip's ``marks`` are the server's timings on its frames.
Signs (``geo_preview.rot``): the reed's +x tips it back under the beam, -x swings it forward (west, the beat); a
wheel's +x rolls the gantry west; the card drum's -x carries its top east, toward the chute; a lid opens with z
+90 on the left (+x) side and -90 on the right; a picking stick draws back outboard (+z left, -z right) and snaps
inboard; the girders sag with z -1.75 (left) and +1.75 (right).

Clips: ``idle`` (2 s: the card loop ticks one card, heddles bob, the reed sways), ``roll`` (1.5 s loop: wheels turn,
trucks rock, the reed and harness lift clear), ``pick_l`` / ``pick_r`` / ``pick_both`` (the 24-tick tell: lid bangs
open, the stick draws back and snaps at 1.2 s), ``beat`` (30-tick ratchet, the 16-tick lurch), ``card_drop``,
``card_read``, ``shed``, ``drop_box`` (24 + 4 + 40 + 20 ticks), ``misread`` (sag over 20, 80 down, wind up 20),
``curtain`` (the reed to the beam, both boxes cocked, the loop racing), ``cast_off`` (the loop runs out and a new one
clacks on), ``split`` (the twin unlatches), ``summon`` (the card read that wakes it: 100 ticks) and ``death``.
"""
from __future__ import annotations

import math

from geo_rig import blip, keyed, merge, ramp, sampled, smooth, turn, wave
from siege_loom_rig import CARD_RISE, HEDDLES, SIDES

STEP = 0.05
WHEELS = [f"truck_{s}_wheel_{w}" for s in SIDES for w in "fb"]
CHAINS = [f"chain_{i}" for i in range(4)]
WHEEL_TURN = 360.0 / (2 * math.pi * 6.0)  # degrees a wheel turns per pixel travelled


def stepped(u: float, steps: int, sharp: float = 0.35) -> float:
    """0 to 1 in ``steps`` ratchet clicks: each step snaps over the first ``sharp`` of its slot."""
    u = min(1.0, max(0.0, u))
    n = min(steps - 1, int(u * steps))
    return (n + smooth((u * steps - n) / sharp)) / steps


def wheels(angle: float) -> dict:
    return {w: turn(angle) for w in WHEELS}


def lid(side: str, u: float) -> dict:
    return {f"shuttle_lid_{side}": turn(z=SIDES[side] * 90 * u)}


def picker(side: str, a: float) -> dict:
    return {f"picker_{side}": turn(z=SIDES[side] * a)}


def drop(dy: float, tilt: float = 0.0, swing: float = 0.0) -> dict:
    """The carriage lowered ``dy`` on its chains (negative down), tilted on z and swung on x."""
    pose = {"carriage": turn(swing, 0, tilt, move=(0, dy, 0))}
    pose.update({c: turn(move=(0, dy, 0)) for c in CHAINS})
    return pose


def sag(u: float) -> dict:
    return {"girder_l": turn(z=-1.75 * u), "girder_r": turn(z=1.75 * u)}


def heddles(f) -> dict:
    return {f"heddle_{i}": turn(move=(0, f(i), 0)) for i in range(HEDDLES)}


def lamps(s: float) -> dict:
    return {"jacquard_lamps": turn(scale=[s, s, 1])}


# -- standing and rolling -------------------------------------------------------------------------------------------

def idle(t: float) -> dict:
    tick = ramp(t, 0.9, 1.02) + 0.08 * blip(t, 1.06, 0.04)  # the drum's snap, a little overshoot
    return merge({"card_drum": turn(-30 * tick), "reed": turn(1.0 * wave(t, 2.0)),
                  "needles": turn(move=(0, -1.5 * blip(t, 0.98, 0.05), 0)),
                  "carriage": turn(z=0.25 * wave(t, 2.0, 0.5))},
                 heddles(lambda i: 0.5 * wave(t, 2.0, 0.6 * i)), lamps(1 + 0.06 * wave(t, 1.0)),
                 lid("l", 0.04 * blip(t, 0.45, 0.05)), lid("r", 0.04 * blip(t, 1.55, 0.05)))


def roll(t: float) -> dict:
    """1.5 s: one wheel turn (25.6 px a second at 0.08 blocks a tick; the game speeds the controller up for phase
    two); trucks rock, the carriage swings, the reed is raised forward and the harness drawn up out of reach."""
    pose = merge(wheels(360 * t / 1.5), {"truck_l": turn(1.0 * wave(t, 0.75)), "truck_r": turn(1.0 * wave(t, 0.75, 1.2)),
                                         "reed": turn(-70 + 2 * wave(t, 0.75)),
                                         "harness": turn(move=(0, 26, 0)),
                                         "carriage": turn(1.5 * wave(t, 1.5), 0, 0.4 * wave(t, 0.75))},
                 heddles(lambda i: 1.0 * wave(t, 0.75, 0.5 * i)))
    return pose


# -- the picks ------------------------------------------------------------------------------------------------------

def pick_angle(t: float) -> float:
    if t < 1.1:
        return 60 * ramp(t, 0.3, 1.05)
    if t < 1.2:
        return 60 - 85 * smooth((t - 1.1) / 0.1) ** 2  # the snap
    return -25 * (1 - ramp(t, 1.25, 1.6))


def lid_open(t: float) -> float:
    return min(1.0, (t / 0.12) ** 0.6) * (1 - ramp(t, 1.35, 1.55)) + 0.08 * blip(t, 0.16, 0.04)


def pick(sides: tuple[str, ...]):
    def pose(t: float) -> dict:
        out = {"reed": turn(-3 * blip(t, 1.22, 0.06))}
        for side in sides:
            out.update(lid(side, lid_open(t)))
            out.update(picker(side, pick_angle(t)))
            out[f"truck_{side}"] = turn(z=SIDES[side] * 1.2 * blip(t, 1.2, 0.05))
        return out
    return pose


# -- the beat -------------------------------------------------------------------------------------------------------

def beat(t: float) -> dict:
    """The reed ratchets back 35 degrees in five clicks (30 ticks), the brakes let go and the gantry lurches west
    16 ticks with the reed swung forward 50, then the reed falls back to hang."""
    if t < 1.5:
        a = 35 * stepped(ramp(t, 0.1, 1.2), 5)
    elif t < 2.3:
        a = 35 - 85 * (smooth((t - 1.5) / 0.35) ** 3 if t < 1.85 else 1.0)
    else:
        u = ramp(t, 2.3, 3.0)
        a = -50 * (1 - u) + 8 * math.sin(math.pi * u) * (1 - u)
    dip = -2 * (ramp(t, 1.45, 1.55) - ramp(t, 2.1, 2.4))
    spin = 360 * 3.4 * ramp(t, 1.5, 2.3)
    pose = merge({"reed": turn(a, move=(0, dip, 0)), "trolley": turn(move=(0, dip, 0)),
                  "girder_l": turn(move=(0, dip, 0)), "girder_r": turn(move=(0, dip, 0))},
                 wheels(spin), drop(0, 0, 6 * blip(t, 1.65, 0.12) - 5 * blip(t, 2.35, 0.12)))
    return pose


# -- cards ----------------------------------------------------------------------------------------------------------

def card_drop(t: float) -> dict:
    u = ramp(t, 0.15, 0.7)
    fall = 1 - u + 0.06 * math.sin(math.pi * ramp(t, 0.7, 0.9))  # a little bounce off the chute stops
    return {"card_drum": turn(-30 * ramp(t, 0.0, 0.25)), "card": turn(4 * blip(t, 0.8, 0.06), move=(0, CARD_RISE * fall, 0)),
            "needles": turn(move=(0, 2 * (1 - ramp(t, 0.0, 0.2)), 0))}


def card_read(t: float) -> dict:
    up = smooth(t / 0.15) ** 2
    return {"card": turn(move=(0, CARD_RISE * up, 0)), "needles": turn(move=(0, -6 * ramp(t, 0.15, 0.22), 0)),
            "reader": turn(-1.5 * blip(t, 0.16, 0.03))}


def shed(t: float) -> dict:
    lift = 8 * smooth(t / 0.3) * (1 - ramp(t, 1.2, 1.5))
    hum = 0.4 * math.sin(2 * math.pi * 9 * t) * ramp(t, 0.3, 0.5) * (1 - ramp(t, 1.1, 1.3))
    return merge({"harness": turn(z=hum, move=(0, lift, 0))}, heddles(lambda i: 0.6 * wave(t, 0.4, 0.9 * i)))


# -- the drop and the jam -------------------------------------------------------------------------------------------

def winch(t: float, a: float, b: float) -> float:
    """How far up the carriage is wound between a and b: six ratchet pulls."""
    return stepped(ramp(t, a, b), 6, 0.6)


def drop_box(t: float) -> dict:
    """24-tick tell (the chains slip), the 4-tick plunge, 40 ticks on the floor, 20 to wind up."""
    if t < 1.2:
        dy = -1.5 * ramp(t, 0.15, 0.2) - 1.5 * ramp(t, 0.5, 0.55) - 1.5 * ramp(t, 0.85, 0.9)
    elif t < 1.4:
        dy = -4.5 - 43.5 * ((t - 1.2) / 0.2) ** 2
    elif t < 3.4:
        dy = -48 + 2.5 * blip(t, 1.5, 0.05)
    else:
        dy = -48 * (1 - winch(t, 3.4, 4.4))
    tilt = 2.0 * ramp(t, 1.4, 1.5) * (1 - ramp(t, 3.4, 3.6))
    swing = 3 * wave(t, 0.6) * (1 - ramp(t, 0.0, 1.2)) * ramp(t, 0.1, 0.3)
    jolt = -1.0 * blip(t, 1.42, 0.05)
    return merge(drop(dy, tilt, swing), {"reed": turn(3 * blip(t, 1.45, 0.08)), "trolley": turn(move=(0, jolt, 0))},
                 heddles(lambda i: 3 * blip(t, 1.43 + 0.01 * i, 0.06)))


def misread(t: float) -> dict:
    """Needles jam half down, the drum shudders, a twang, the carriage sags to the floor over 20 ticks and lies 80,
    then winds up over 20."""
    shudder = 10 * math.sin(2 * math.pi * 7 * t) * math.exp(-1.6 * t) * ramp(t, 0.0, 0.05)
    if t < 5.3:
        dy = -48 * smooth((t - 0.3) / 1.0) if t > 0.3 else 0.0
    else:
        dy = -48 * (1 - winch(t, 5.3, 6.3))
    flicker = 1 - 0.5 * (ramp(t, 1.3, 1.35) - ramp(t, 1.4, 1.45)) - 0.6 * blip(t, 2.6, 0.04) - 0.4 * blip(t, 4.1, 0.05)
    return merge({"card_drum": turn(shudder), "needles": turn(move=(0, -4 * ramp(t, 0.0, 0.1) * (1 - ramp(t, 5.3, 5.6)), 0)),
                  "reader": turn(4 * blip(t, 0.32, 0.04))},
                 drop(dy, 3 * ramp(t, 0.6, 1.3) * (1 - ramp(t, 5.3, 5.5))), lamps(flicker))


# -- set pieces -----------------------------------------------------------------------------------------------------

def curtain(t: float) -> dict:
    """The Curtain's 100 ticks: the reed rises to the beam, both boxes open and cock, the loop races, the heddles all
    rise; the siege card drops at the end (its own card_drop follows)."""
    pose = merge({"reed": turn(-88 * smooth(t / 1.5)), "card_drum": turn(-30 * 14 * ramp(t, 0.5, 4.5) ** 1.3)},
                 lamps(1 + 0.3 * ramp(t, 0.0, 0.6) + 0.08 * wave(t, 0.25)),
                 heddles(lambda i: 8 * ramp(t, 1.0 + 0.08 * i, 1.4 + 0.08 * i)), drop(0, 0, 1.5 * wave(t, 1.2)))
    for side in SIDES:
        pose.update(lid(side, ramp(t, 0.3, 0.5)))
        pose.update(picker(side, 60 * ramp(t, 0.6, 1.6)))
    return pose


def cast_off(t: float) -> dict:
    """100 ticks: the gantry runs east, the loop runs out (cards fall), the drum spins bare, a new loop clacks on."""
    out_u, on_u = ramp(t, 0.4, 2.4), stepped(ramp(t, 3.0, 4.4), 6, 0.5)
    s = max(0.001, (1 - out_u) + on_u)
    return merge({"card_drum": turn(-360 * 4.5 * ramp(t, 0.2, 4.6)), "card_loop": turn(scale=[1, s, s]),
                  "reed": turn(-60 * smooth(t / 0.8) * (1 - ramp(t, 4.2, 5.0)))},
                 wheels(-360 * 6 * ramp(t, 0.0, 2.0)), lamps(1 + 0.25 * blip(t, 4.5, 0.2)))


def split(t: float) -> dict:
    """60 ticks: the twin carriage's latches let go and it slides off along the beam."""
    u = ramp(t, 0.8, 2.6)
    return {"twin_trolley": turn(z=-1.5 * blip(t, 0.6, 0.08), move=(96 * u, 0, 0)),
            "trolley": turn(z=1.0 * blip(t, 0.6, 0.08)), "twin_carriage": turn(z=-3 * blip(t, 2.7, 0.15))}


def asleep() -> dict:
    """Buried in its hangar: the carriage on the floor, the reed hanging slack, the lamps dark, the needles down."""
    return merge(drop(-48, 2.0), {"reed": turn(9), "needles": turn(move=(0, -4, 0))}, lamps(0.15))


def summon(t: float) -> dict:
    """The card read that wakes it (100 ticks): the lamps flicker on, the drum clacks four cards, the needles stutter,
    the carriage winds up off the floor, the reed swings up and beats once, then the wheels turn to roll out."""
    on = ramp(t, 0.2, 1.0) * (1 - 0.6 * blip(t, 0.45, 0.04) - 0.5 * blip(t, 0.7, 0.03))
    clack = stepped(ramp(t, 0.9, 2.5), 4, 0.25)
    wind = winch(t, 2.4, 3.6)
    if t < 3.4:
        reed = 9 * (1 - ramp(t, 2.6, 3.4))
    elif t < 3.9:
        reed = -32 * math.sin(math.pi * (t - 3.4) / 0.5)
    else:
        reed = 4 * math.sin(math.pi * ramp(t, 3.9, 4.4)) * (1 - ramp(t, 3.9, 4.6))
    return merge(drop(-48 * (1 - wind), 2.0 * (1 - wind), 2 * blip(t, 3.65, 0.1)),
                 {"reed": turn(reed), "card_drum": turn(-30 * 4 * clack),
                  "needles": turn(move=(0, -4 * (1 - ramp(t, 0.9, 1.1)) - 2 * blip(t, 1.3, 0.04) - 2 * blip(t, 1.7, 0.04), 0))},
                 lamps(0.15 + 0.85 * on), wheels(-360 * 0.6 * ramp(t, 4.3, 5.0)),
                 heddles(lambda i: 2 * blip(t, 3.6 + 0.02 * i, 0.08)))


def death(t: float) -> dict:
    """80 ticks: the needles rain out, the loop slumps, the beam groans and sags, the harness drops to the floor."""
    u = ramp(t, 0.6, 3.2)
    dy = -48 * smooth((t - 1.4) / 1.2) if t > 1.4 else 0.0
    return merge(sag(u), {"needles": turn(move=(0, -60 * ramp(t, 0.2, 0.9) ** 2, 0)),
                          "card_loop": turn(-12 * u, 0, 0, scale=[1, 1 - 0.25 * u, 1]),
                          "card_drum": turn(-8 * math.sin(math.pi * ramp(t, 0.0, 0.5))),
                          "trolley": turn(move=(0, -6 * u, 0)), "reed": turn(14 * u + 4 * wave(t, 0.9) * (1 - u), move=(0, -5 * u, 0))},
                 drop(dy, 4 * ramp(t, 2.4, 2.8)), lamps(max(0.05, 1 - ramp(t, 0.3, 3.6))),
                 heddles(lambda i: -6 * ramp(t, 2.5 + 0.03 * i, 2.8 + 0.03 * i)))


def clips(geo: dict) -> dict:
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, f, loop, **kw)
    return {
        "idle": s(2.0, idle, True), "roll": s(1.5, roll, True),
        "pick_l": s(1.6, pick(("l",)), marks=[{"t": 1.2, "note": "the shuttle leaves (24-tick tell)"}]),
        "pick_r": s(1.6, pick(("r",)), marks=[{"t": 1.2, "note": "the shuttle leaves (24-tick tell)"}]),
        "pick_both": s(1.6, pick(("l", "r")), marks=[{"t": 1.2, "note": "both shuttles leave"}]),
        "beat": s(3.0, beat, marks=[{"t": 1.5, "note": "brakes off: the lurch west (16 ticks)"},
                                    {"t": 2.3, "note": "the lurch ends"}]),
        "card_drop": s(1.0, card_drop, marks=[{"t": 0.75, "note": "the card hangs (read in 60 ticks)"}]),
        "card_read": s(0.5, card_read, marks=[{"t": 0.15, "note": "read: the pattern weaves"}]),
        "shed": s(1.5, shed, marks=[{"t": 1.5, "note": "the threads snap down"}]),
        "drop_box": s(4.4, drop_box, marks=[{"t": 1.2, "note": "the plunge (24-tick tell)"},
                                            {"t": 1.4, "note": "lands: 40 ticks at x1.5"},
                                            {"t": 3.4, "note": "winds up (20 ticks)"}]),
        "misread": s(6.3, misread, marks=[{"t": 1.3, "note": "on the floor: 80 ticks at x1.5"},
                                          {"t": 5.3, "note": "winds up"}]),
        "curtain": s(5.0, curtain), "cast_off": s(5.0, cast_off, marks=[{"t": 3.0, "note": "invulnerable ends"}]),
        "split": s(3.0, split), "summon": s(5.0, summon, marks=[{"t": 5.0, "note": "awake: rolls out of its bay"}]),
        "death": s(4.0, death, "hold"),
    }


def springs() -> dict:
    out = {}
    for side in SIDES:  # lids and sticks rattle with the truck's jolts
        out[f"shuttle_lid_{side}"] = {"driver": f"truck_{side}", "stiffness": 160, "damping": 9, "gain": 0.06,
                                      "limit": 8, "axes": [0, 0, 1], "except": ["curtain"]}
    for i in range(HEDDLES):  # the heddle wires trail the harness
        out[f"heddle_{i}_eye"] = {"driver": f"heddle_{i}", "stiffness": 90, "damping": 7, "gain": 0.08, "limit": 6,
                                  "axes": [1, 0, 1]}
    out["card_rims"] = {"driver": "card", "stiffness": 200, "damping": 12, "gain": 0.02, "limit": 3, "axes": [1, 0, 0]}
    return out


def choreo(geo: dict) -> dict:
    return {"model": "siege_loom", "fps": 20, "springs": springs(), "clips": clips(geo)}


# -- effects --------------------------------------------------------------------------------------------------------

def fx(t, particle=None, sound=None, **kw) -> dict:
    out = {"t": t}
    if particle:
        out["particle"] = particle
    if sound:
        out["sound"] = sound
    out.update(kw)
    return out


SPARK, ROD, CRIT = "exile_frontier:siege_loom/spark", "exile_frontier:siege_loom/thread_light", "exile_frontier:siege_loom/spark"
DUST = "exile_frontier:siege_loom/fibre"
CARDS = "exile_frontier:siege_loom/chaff"


def effects() -> dict:
    points = {
        "mouth_l": {"shuttle_box_l": [-11, 0, 0]}, "mouth_r": {"shuttle_box_r": [11, 0, 0]},
        "teeth": {"reed_teeth": [x, -62, 0] for x in (-150, -90, -30, 30, 90, 150)},
        "wheels": {w: [0, -6, 0] for w in WHEELS},
        "needles": {"needles": [0, -10, 0]}, "drum": {"card_drum": [0, 8, 0]},
        "card": {"card": [0, -24, 0]}, "lamps": {"jacquard_lamps": [0, 0, -1]},
        "foot": {"harness": [x, -50, 0] for x in (-30, 0, 30)},
        "housing": {"carriage": [x, -13, z] for x in (-30, 30) for z in (-14, 14)},
        "fairleads": {f"chain_{i}": [0, -8, 0] for i in range(4)},
        "girder": {"girder_l": [-196, -8, 0], "girder_r": [196, -8, 0]},
    }
    brake = fx(0.0, sound="minecraft:block.grindstone.use", volume=1.8, pitch=1.7, note="the brake squeal")

    def picks(sides):
        out = []
        for side in sides:
            m = f"mouth_{side}"
            out += [fx(0.0, sound="minecraft:block.iron_trapdoor.open", volume=1.8, pitch=0.7, note="the lid bangs open"),
                    fx([0.3, 1.0], "exile_frontier:siege_loom/lint", every=0.35, **{"from": m}, count=1, spread=0.1),
                    fx(1.2, sound="minecraft:block.piston.extend", volume=2.0, pitch=1.5, note="the stick snaps"),
                    fx(1.2, CRIT, **{"from": m}, count=10, speed=0.4, spread=0.2),
                    fx(1.21, SPARK, **{"from": m}, count=8, speed=0.3)]
        return out

    clips = {
        "idle": [fx(0.95, sound="minecraft:block.comparator.click", volume=0.8, pitch=0.6, note="the loop ticks a card"),
                 fx(1.0, ROD, **{"from": "lamps"}, count=1, spread=0.05)],
        "roll": [fx([0.0, 1.4], "exile_frontier:siege_loom/lint", every=0.35, **{"from": "wheels"}, count=1, spread=0.1),
                 fx(0.0, sound="minecraft:entity.minecart.riding", volume=0.9, pitch=0.6)],
        "pick_l": [brake] + picks(("l",)), "pick_r": [brake] + picks(("r",)), "pick_both": [brake] + picks(("l", "r")),
        "beat": [brake] + [fx(0.1 + 0.22 * i, sound="minecraft:block.chain.place", volume=1.4, pitch=0.6 + 0.05 * i)
                           for i in range(5)] + [
            fx(1.5, sound="minecraft:block.piston.contract", volume=2.0, pitch=0.5, note="brakes off"),
            fx([1.5, 2.2], "exile_frontier:siege_loom/lint", every=0.1, **{"from": "wheels"}, count=2, spread=0.2),
            fx([1.5, 2.2], SPARK, every=0.1, **{"from": "wheels"}, count=2, speed=0.2),
            fx(1.85, sound="minecraft:item.mace.smash_ground_heavy", volume=2.2, pitch=0.6, note="the reed rams wire"),
            fx(1.85, CRIT, **{"from": "teeth"}, count=6, speed=0.4, spread=0.3),
            fx(1.9, sound="minecraft:block.chain.step", volume=1.6, pitch=0.5)],
        "card_drop": [fx(0.0, sound="minecraft:block.comparator.click", volume=1.2, pitch=0.5),
                      fx(0.15, sound="minecraft:block.chain.step", volume=1.4, pitch=1.4, note="the card rattles down"),
                      fx(0.7, sound="minecraft:block.iron_trapdoor.open", volume=1.0, pitch=1.6),
                      fx(0.72, ROD, **{"from": "card"}, count=6, spread=1.2)],
        "card_read": [fx(0.15, sound="minecraft:block.dispenser.launch", volume=1.6, pitch=1.6, note="the reader snaps"),
                      fx(0.2, sound="minecraft:block.comparator.click", volume=1.6, pitch=1.2),
                      fx(0.2, SPARK, **{"from": "needles"}, count=10, spread=0.6, speed=0.1)],
        "shed": [fx(0.0, sound="minecraft:block.amethyst_block.resonate", volume=2.0, pitch=0.5, note="the bowed hum rises"),
                 fx([0.2, 1.4], ROD, every=0.2, **{"from": "foot"}, count=1, spread=0.3, up=-0.05),
                 fx(1.45, sound="minecraft:block.chain.break", volume=1.8, pitch=0.7, note="the threads snap down")],
        "drop_box": [brake] + [fx(0.15 + 0.35 * i, sound="minecraft:block.chain.step", volume=1.6, pitch=0.7) for i in range(3)] + [
            fx([0.1, 1.1], "exile_frontier:siege_loom/fibre", every=0.2, **{"from": "fairleads"}, count=2, spread=0.1),
            fx(1.2, sound="minecraft:block.chain.break", volume=2.0, pitch=0.6, note="the chains run"),
            fx(1.4, sound="minecraft:item.mace.smash_ground_heavy", volume=2.4, pitch=0.7, note="the carriage hits the plate"),
            fx(1.4, sound="minecraft:block.anvil.land", volume=1.6, pitch=0.5),
            fx(1.4, DUST, **{"from": "foot"}, ground=1, ring=2.5, count=30, speed=0.3, up=0.05),
            fx(1.4, CRIT, **{"from": "housing"}, count=6, speed=0.4),
            fx([3.4, 4.3], every=0.17, sound="minecraft:block.chain.place", volume=1.2, pitch=0.8,
               note="the winch ratchets it up")],
        "misread": [fx(0.0, sound="minecraft:block.grindstone.use", volume=2.0, pitch=0.5, note="grinding gears"),
                    fx([0.0, 0.6], SPARK, every=0.1, **{"from": "drum"}, count=3, speed=0.3),
                    fx(0.32, sound="minecraft:block.tripwire.attach", volume=2.0, pitch=0.5, note="the sprung twang"),
                    fx(0.4, "exile_frontier:siege_loom/lint", **{"from": "needles"}, count=6, spread=0.4, up=0.03),
                    fx(1.3, sound="minecraft:block.anvil.land", volume=1.4, pitch=0.6),
                    fx(1.3, DUST, **{"from": "foot"}, ground=1, ring=2.2, count=24, speed=0.2),
                    fx([1.5, 5.1], "exile_frontier:siege_loom/lint", every=0.4, **{"from": "housing"}, count=1, up=0.04),
                    fx([1.5, 5.1], SPARK, every=0.6, **{"from": "drum"}, count=2, speed=0.15),
                    fx([5.3, 6.2], every=0.17, sound="minecraft:block.chain.place", volume=1.2, pitch=0.8)],
        "curtain": [fx(0.0, sound="minecraft:block.note_block.didgeridoo", volume=3.0, pitch=0.5, note="the siege horn"),
                    fx(1.5, sound="minecraft:block.note_block.didgeridoo", volume=3.0, pitch=0.53),
                    fx(0.3, sound="minecraft:block.iron_trapdoor.open", volume=2.0, pitch=0.6),
                    fx([0.6, 4.5], every=0.25, sound="minecraft:block.comparator.click", volume=1.2, pitch=1.4),
                    fx([0.6, 4.5], ROD, every=0.25, **{"from": "drum"}, count=2, spread=0.4),
                    fx([1.0, 4.8], ROD, every=0.3, **{"from": "lamps"}, count=1, spread=0.1)],
        "cast_off": [fx([0.4, 2.4], CARDS, every=0.1, **{"from": "drum"}, count=6, spread=1.4, speed=0.08, up=-0.02,
                        note="the cards come down like leaves"),
                     fx(0.4, sound="minecraft:block.chain.break", volume=2.0, pitch=0.8),
                     fx([3.0, 4.4], every=0.24, sound="minecraft:block.chain.place", volume=1.4, pitch=1.1,
                        note="a new loop clacks on"),
                     fx(4.5, sound="minecraft:block.beacon.activate", volume=1.6, pitch=0.8),
                     fx(4.5, ROD, **{"from": "lamps"}, count=10, speed=0.15)],
        "split": [fx(0.6, sound="minecraft:block.iron_trapdoor.open", volume=2.0, pitch=0.5, note="the latches let go"),
                  fx(0.62, SPARK, **{"from": "housing"}, count=10, speed=0.3),
                  fx(0.8, sound="minecraft:entity.minecart.riding", volume=1.4, pitch=0.8)],
        "summon": [fx(0.2, sound="minecraft:block.dispenser.launch", volume=2.0, pitch=1.5, note="the reader's snap"),
                   fx(0.45, sound="minecraft:block.beacon.activate", volume=1.6, pitch=0.6),
                   fx([0.9, 2.5], every=0.4, sound="minecraft:block.comparator.click", volume=1.6, pitch=0.7),
                   fx([0.9, 2.5], ROD, every=0.4, **{"from": "drum"}, count=3, spread=0.4),
                   fx(1.0, sound="minecraft:block.amethyst_block.resonate", volume=3.0, pitch=0.5,
                      note="the warp sheet draws tight"),
                   fx(2.4, "exile_frontier:siege_loom/lint", **{"from": "housing"}, count=12, spread=0.6, up=0.04),
                   fx([2.4, 3.5], every=0.2, sound="minecraft:block.chain.place", volume=1.4, pitch=0.7),
                   fx(3.65, sound="minecraft:item.mace.smash_ground_heavy", volume=2.0, pitch=0.7, note="it beats once"),
                   fx(3.65, CRIT, **{"from": "teeth"}, count=6, speed=0.4),
                   fx(4.3, sound="minecraft:entity.minecart.riding", volume=1.6, pitch=0.6)],
        "death": [fx(0.2, sound="minecraft:block.chain.break", volume=2.0, pitch=1.4, note="needles like rain on tin"),
                  fx([0.2, 0.9], CRIT, every=0.1, **{"from": "needles"}, count=3, spread=0.8, up=-0.1),
                  fx(0.6, sound="minecraft:entity.iron_golem.death", volume=2.0, pitch=0.5, note="the beam groans"),
                  fx([0.6, 3.2], "exile_frontier:siege_loom/fibre", every=0.3, **{"from": "girder"}, count=3, spread=0.3),
                  fx(2.6, sound="minecraft:item.mace.smash_ground_heavy", volume=2.0, pitch=0.6),
                  fx(2.6, DUST, **{"from": "foot"}, ground=1, ring=2.5, count=30, speed=0.25),
                  fx([1.0, 3.8], "exile_frontier:siege_loom/lint", every=0.4, **{"from": "housing"}, count=2, up=0.05)],
    }
    return {"_doc": "What each Siege Loom clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx "
                    "plays it). The server keeps what lands: the shuttle and its wall, the threads, the cells, the "
                    "curtain. Written by siege_loom_rig.py. Seconds; points are model pixels from each bone's pivot.",
            "points": points, "clips": clips}
