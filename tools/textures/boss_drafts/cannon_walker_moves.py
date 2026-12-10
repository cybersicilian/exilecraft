#!/usr/bin/env python3
"""The Cannon Walker's clips, springs and effects (written by ``cannon_walker_rig.py``; the plan's Animations table).

Every pose plants its feet: ``stand`` moves the hull and solves each leg (``geo_rig.two_bone`` in the leg's plane,
less the hull's own tilt), so a bob, a recoil, a kneel or a stride never slides a foot that should stand. Ticks are
the plan's (a clip is ticks / 20 seconds); ``marks`` are the server's timings. Signs (``geo_preview.rot``): the hull's
+x tips its front down, +z lowers its left (+x) side; the cradle's -x raises the gun; the barrel recoils along +z.

The turret's yaw and the cradle's elevation are the synced aim, set by the game's model after the clips; ``summon``,
``star_shell``, ``shed_mantlet`` and ``death`` key them, so the game aims only while none of these plays.

Clips: ``idle`` (4 s), ``walk`` (2 s: diagonal pairs, knees lifting, the deck rolling), ``fire`` (23 ticks), ``vent``,
``mortar``, ``fuze_set``, ``stomp_fl`` / ``_fr`` / ``_bl`` / ``_br`` (24 up, 6 down, then it sets the foot back),
``displace``, ``dig_in``, ``shed_mantlet`` (four bolts 10 ticks apart, the plate tips off and lands six blocks ahead),
``star_shell``, ``kneel`` (30 down, 100 held, 30 up), ``summon`` (it rises from its parked crouch) and ``death``.
"""
from __future__ import annotations

import math

import numpy as np

from cannon_walker_rig import FOOT, HIP, HULL_Y, KNEE_OUT, KNEE_RISE, LEGS, REACH, SHIN, THIGH, hip, yaw
from geo_rig import blip, merge, ramp, sampled, smooth, turn, two_bone, wave

STEP = 0.05
A1 = math.degrees(math.atan2(KNEE_RISE, KNEE_OUT))  # the thigh's and shin's rest angles above level
A2 = math.degrees(math.atan2(FOOT[1] - (HIP[1] + KNEE_RISE), REACH - KNEE_OUT))
STRIDE = 12.8  # half a stride, model pixels: 1.6 blocks a second over a 2 s cycle, each foot down half of it
PAIRS = {"fl": 0.0, "br": 0.0, "fr": 0.5, "bl": 0.5}
KNEEL = -50.0  # the deck's drop when it kneels: clearance 74 to 24
FOLD = SHIN - THIGH + 0.3  # the nearest a foot comes to its hip, the knee folded shut


def _rot(rx: float, ry: float, rz: float) -> np.ndarray:
    from geo_preview import rot
    return rot(rx, ry, rz)


def foot_home(leg: str) -> np.ndarray:
    sx, sz = LEGS[leg]
    return np.array([sx * FOOT[0], FOOT[1], sz * FOOT[2]])


def outward(leg: str) -> np.ndarray:
    v = foot_home(leg) - np.array(hip(leg))
    v[1] = 0.0
    return v / np.linalg.norm(v)


def stand(dy: float = 0.0, pitch: float = 0.0, roll: float = 0.0, feet: dict | None = None,
          level: bool = True) -> dict:
    """The hull moved ``dy`` and tilted (``pitch`` on x, ``roll`` on z) with every leg solved to its foot. ``feet``
    gives a leg ``(out, forward, up)`` pixels from home (out along the leg, forward along the body's -z), or
    ``"loose"`` to leave it as the hull carries it."""
    feet = feet or {}
    r = _rot(pitch, 0, roll)
    pivot = np.array([0.0, HULL_Y, 0.0])
    pose = {"hull": turn(pitch, 0, roll, move=(0, dy, 0))}
    for leg in LEGS:
        if feet.get(leg) == "loose":
            continue
        out, fwd, up = feet.get(leg, (0.0, 0.0, 0.0))
        target = foot_home(leg) + out * outward(leg) + np.array([0.0, up, -fwd])
        # The foot as the hull sees it: the leg is solved in the hull's own frame, so its tilt costs nothing.
        v = r.T @ (target - pivot - np.array([0.0, dy, 0.0])) + pivot - np.array(hip(leg))
        reach, rise = math.hypot(v[0], v[2]), v[1]
        if math.hypot(reach, rise) < FOLD and reach > 0:  # folded past its limit: the foot skids out to it
            reach = math.sqrt(max(0.0, FOLD * FOLD - rise * rise))
        swing = math.degrees(math.atan2(-v[0], -v[2])) - yaw(leg)
        swing = (swing + 180) % 360 - 180
        a1, a2 = two_bone(THIGH, SHIN, reach, rise, 1)
        d = outward(leg)
        induced = pitch * (-d[2]) + roll * d[0]  # the hull's tilt along the leg, which the foot takes back
        d1, d2 = a1 - A1, a2 - A2
        pose[f"leg_{leg}"] = turn(0, swing, 0)
        pose[f"leg_{leg}_thigh"] = turn(-d1)
        pose[f"leg_{leg}_shin"] = turn(-d2 + d1)
        pose[f"leg_{leg}_foot"] = turn(d2 - induced if level else 0.0)
    return pose


def lenses(s: float, shift: float = 0.0) -> dict:
    return {"lenses": turn(move=(shift, 0, 0), scale=[s, s, 1])}


def recoil(t: float, at: float) -> float:
    """The barrel's run back: 8 px in 3 ticks, home over 20."""
    if t < at:
        return 0.0
    u = t - at
    return 8 * smooth(u / 0.15) if u < 0.15 else 8 * (1 - smooth((u - 0.15) / 1.0))


# -- standing and walking -------------------------------------------------------------------------------------------

def idle(t: float) -> dict:
    """4 s: the deck breathes a pixel on its legs, the lenses tick left and right, the mortar bores breathe."""
    tick = 0.4 * (1 if (t % 2.0) < 1.0 else -1) * ramp(t % 1.0, 0.0, 0.08)
    bore = 1 + 0.06 * wave(t, 2.0)
    return merge(stand(0.5 + 0.5 * wave(t, 4.0), 0.3 * wave(t, 4.0, 1.0), 0.3 * wave(t, 4.0, 2.2)),
                 lenses(1 + 0.08 * wave(t, 1.0), tick),
                 {"mortar_l_bore": turn(scale=[bore, 1, bore]), "mortar_r_bore": turn(scale=[2 - bore, 1, 2 - bore])})


def gait(leg: str, t: float, period: float = 2.0) -> tuple[float, float, float]:
    """(out, forward, up) of a foot in the walk: a diagonal pair swings while the other stands."""
    phase = (t / period + PAIRS[leg]) % 1.0
    if phase < 0.5:
        u = phase / 0.5
        return 0.0, -STRIDE + 2 * STRIDE * smooth(u), 16 * math.sin(math.pi * u)
    u = (phase - 0.5) / 0.5
    return 0.0, STRIDE - 2 * STRIDE * u, 0.0


def walk(t: float) -> dict:
    feet = {leg: gait(leg, t) for leg in LEGS}
    pose = stand(1.0 + 1.0 * abs(wave(t, 2.0)), 0.6 * wave(t, 1.0, 0.5), 2.0 * wave(t, 2.0), feet)
    return merge(pose, {"mortar_l": turn(-8 + 1.5 * wave(t, 1.0), 0, 8), "mortar_r": turn(-8 + 1.5 * wave(t, 1.0, 0.4), 0, -8)})


# -- the guns -------------------------------------------------------------------------------------------------------

def fire(t: float) -> dict:
    """23 ticks: the shot at 0, the barrel runs back 8 px in 3 ticks and home in 20, the deck rocks back 2 degrees."""
    rock = -2.0 * math.exp(-3.0 * t) * math.cos(2 * math.pi * 1.6 * t) * ramp(t, 0.0, 0.05)
    return merge(stand(-0.8 * blip(t, 0.12, 0.08), rock), {"barrel": turn(move=(0, 0, recoil(t, 0.0)))},
                 lenses(1 + 0.4 * blip(t, 0.0, 0.08)))


def vent(t: float) -> dict:
    open_ = ramp(t, 0.0, 0.1) * (1 - ramp(t, 0.4, 0.55))
    return {f"louvre_{i}": turn(70 * open_ * ramp(t, 0.02 * i, 0.08 + 0.02 * i)) for i in range(3)}


def mortar(t: float) -> dict:
    kick = lambda at: -3 * smooth((t - at) / 0.05) * (1 - ramp(t, at + 0.08, at + 0.45)) if t > at else 0.0
    return merge(stand(-1.2 * blip(t, 0.1, 0.1)),
                 {"mortar_l": turn(-8, 0, 8, move=(0, kick(0.0), 0)), "mortar_r": turn(-8, 0, -8, move=(0, kick(0.12), 0))})


def fuze_set(t: float) -> dict:
    hatch = -100 * ramp(t, 0.0, 0.18) * (1 - ramp(t, 0.8, 0.95))
    clicks = sum(blip(t, at, 0.025) for at in (0.35, 0.5, 0.65))
    return {"hatch": turn(hatch), "breech": turn(0, 0, 1.2 * clicks)}


def star_shell(t: float) -> dict:
    """30 ticks: the gun climbs to full elevation and fires one slow shell (0.9 s), then lowers."""
    up = ramp(t, 0.0, 0.8) * (1 - ramp(t, 1.25, 1.5))
    return merge(stand(-0.6 * blip(t, 1.0, 0.08), -1.2 * blip(t, 0.95, 0.1)),
                 {"cradle": turn(-62 * up), "barrel": turn(move=(0, 0, 0.6 * recoil(t, 0.9)))}, lenses(1.3))


# -- legs -----------------------------------------------------------------------------------------------------------

def stomp(leg: str):
    """24 ticks lifting the foot 2 blocks, high and wide, 6 to slam it down in front, then it sets the foot home."""
    sx, sz = LEGS[leg]

    def pose(t: float) -> dict:
        lift = ramp(t, 0.0, 1.1)
        if t < 1.2:  # the foot climbs high and wide (the long shin can't tuck under), trembling at the top
            up, out, fwd = 32 * lift + 1.5 * wave(t, 0.3) * lift, 22 * lift, 10 * lift
        elif t < 1.5:  # the slam: down and in onto its target
            u = (t - 1.2) / 0.3
            up, out, fwd = 33 * (1 - u * u), 22 - 14 * u * u, 10
        else:  # it sets the foot back home
            back = ramp(t, 1.7, 2.2)
            up, out, fwd = 8 * math.sin(math.pi * back), 8 * (1 - back), 10 * (1 - back)
        shift = ramp(t, 0.0, 0.5) * (1 - ramp(t, 1.7, 2.2))
        jolt = -2.5 * blip(t, 1.52, 0.06)
        return stand(jolt, 2.0 * sz * shift, -2.0 * sx * shift, {leg: (out, fwd, up)})
    return pose


def displace(t: float) -> dict:
    """40 ticks: the two-tone whistle, the deck rises 8 px as the legs straighten under it."""
    u = ramp(t, 0.3, 1.6)
    return merge(stand(8 * u, -1.5 * blip(t, 0.6, 0.25), 0.0, {leg: (-6 * u, 0, 0) for leg in LEGS}),
                 {"whistle": turn(0, 0, 4 * math.sin(2 * math.pi * 12 * t) * blip(t, 0.5, 0.35))})


def spades(u: float) -> dict:
    return {f"leg_{leg}_spade": turn(-160 * u) for leg in LEGS}


def dig_in(t: float) -> dict:
    """40 ticks: the feet splay, each spade bites with a thump (0.2 s apart), the deck settles 4 px."""
    out = ramp(t, 0.0, 0.8)
    pose = stand(-4 * ramp(t, 0.8, 1.9), 0.0, 0.0, {leg: (6 * out, 0, 0) for leg in LEGS})
    for i, leg in enumerate(("fl", "br", "fr", "bl")):
        pose[f"leg_{leg}_spade"] = turn(-160 * ramp(t, 0.9 + 0.2 * i, 1.05 + 0.2 * i))
    return pose


def kneel(t: float) -> dict:
    """30 ticks down, 100 held low (the deck in sword reach), 30 up."""
    u = smooth(t / 1.5) * (1 - ramp(t, 6.5, 8.0))
    low = ramp(t, 1.5, 1.6) * (1 - ramp(t, 6.4, 6.5))
    return merge(stand(KNEEL * u + 0.6 * low * wave(t, 2.5), -2 * u, 0.0, {leg: (16 * u, 0, 0) for leg in LEGS}),
                 lenses(1 - 0.5 * low * (blip(t, 3.0, 0.05) + blip(t, 5.1, 0.04))))


# -- the mantlet ----------------------------------------------------------------------------------------------------

BOLTS = ((2, 0.3), (3, 0.8), (0, 1.3), (1, 1.8))  # bottom pair first, then the top pair it hangs from
BOLT_X = {0: -1, 1: 1, 2: -1, 3: 1}


def shed_mantlet(t: float) -> dict:
    """60 ticks: four bolts pop 10 ticks apart, the plate tips forward off its last bolts and slams flat ahead."""
    pose = stand(-1.5 * blip(t, 2.75, 0.08), 1.5 * blip(t, 2.0, 0.2))
    for i, at in BOLTS:
        u = ramp(t, at, at + 0.25)
        gone = 0.001 if t > at + 0.3 else 1.0
        pose[f"bolt_{i}"] = turn(360 * u, 0, 0, move=(BOLT_X[i] * 6 * u, 10 * math.sin(math.pi * u), -14 * u), scale=gone)
    if t < 1.9:
        tip = 2.5 * ramp(t, 0.35, 0.5) + 2.5 * ramp(t, 0.85, 1.0)  # it sags as the lower bolts go
        pose["mantlet"] = turn(-tip)
    elif t < 2.7:
        u = ((t - 1.9) / 0.8) ** 2
        pose["mantlet"] = turn(-5 - 85 * u, move=(0, -114 * smooth(ramp(t, 2.2, 2.7)), -70 * ramp(t, 2.0, 2.7)))
    else:
        bounce = 3 * blip(t, 2.82, 0.06)
        pose["mantlet"] = turn(-90 + 2 * blip(t, 2.82, 0.06), move=(0, -114 + bounce, -70))
    return pose


# -- the wake and the fall ------------------------------------------------------------------------------------------

def summon(t: float) -> dict:
    """100 ticks in its hangar: parked low with its gun down, the lenses flicker on and the rangefinder sweeps, it
    rises on its legs, the gun levels, the whistle blows."""
    rise = ramp(t, 2.2, 3.8)
    u = 1 - rise
    on = ramp(t, 0.3, 1.0) * (1 - 0.7 * blip(t, 0.5, 0.04) - 0.5 * blip(t, 0.75, 0.03))
    sweep = 25 * math.sin(math.pi * ramp(t, 1.0, 2.4) * 2) * (1 - ramp(t, 2.2, 2.4))
    return merge(stand(KNEEL * smooth(u) + 2 * blip(t, 3.9, 0.1), -2 * u + 1.5 * blip(t, 3.0, 0.3), 0.0,
                       {leg: (16 * u, 0, 0) for leg in LEGS}),
                 lenses(0.2 + 0.8 * on, 0.4 * wave(t, 0.5) * ramp(t, 1.0, 1.2) * (1 - ramp(t, 2.2, 2.4))),
                 {"turret": turn(0, sweep, 0), "cradle": turn(10 * (1 - ramp(t, 3.0, 3.8))),
                  "whistle": turn(0, 0, 4 * math.sin(2 * math.pi * 12 * t) * blip(t, 4.2, 0.3))})


DEATH_ORDER = (("fl", 0.3), ("br", 1.3), ("fr", 2.0), ("bl", 2.7))


def death(t: float) -> dict:
    """80 ticks: the legs give way one by one, the deck drops a corner at a time, the barrel droops, a misfire."""
    feet, dy, pitch, roll = {}, 0.0, 0.0, 0.0
    for leg, at in DEATH_ORDER:
        u = smooth(((t - at) / 0.45) ** 1.5) if t > at else 0.0
        sx, sz = LEGS[leg]
        feet[leg] = (60 * u, 0.0, 4 * math.sin(math.pi * min(1.0, u * 1.2)))
        dy -= 16.5 * u
        pitch += -sz * 5 * u
        roll += sx * 5 * u
    return merge(stand(dy + 2 * blip(t, 3.2, 0.06), pitch, roll, feet),
                 {"cradle": turn(22 * ramp(t, 2.0, 3.4)), "barrel": turn(move=(0, 0, 1.5 * blip(t, 3.8, 0.04))),
                  "turret": turn(0, 6 * ramp(t, 1.3, 2.4), 0)},
                 lenses(max(0.05, 1 - ramp(t, 2.6, 3.9)) * (1 - 0.6 * blip(t, 1.4, 0.05))))


def clips(geo: dict) -> dict:
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, f, loop, **kw)
    out = {
        "idle": s(4.0, idle, True), "walk": s(2.0, walk, True),
        "fire": s(1.15, fire, marks=[{"t": 0.0, "note": "the shot leaves"}]),
        "vent": s(0.6, vent, marks=[{"t": 0.0, "note": "steam cone behind, 10 ticks; the breech glows 60"}]),
        "mortar": s(0.6, mortar, marks=[{"t": 0.0, "note": "the shells leave"}]),
        "fuze_set": s(1.0, fuze_set, marks=[{"t": 1.0, "note": "the airburst shot"}]),
        "displace": s(2.0, displace, marks=[{"t": 2.0, "note": "it strides away"}]),
        "dig_in": s(2.0, dig_in), "star_shell": s(1.5, star_shell, marks=[{"t": 0.9, "note": "the star shell leaves"}]),
        "shed_mantlet": s(3.0, shed_mantlet, "hold", marks=[{"t": 2.7, "note": "the plate lands: a 5x3x1 wall"}]),
        "kneel": s(8.0, kneel, marks=[{"t": 1.5, "note": "down: 100 ticks at x2"}, {"t": 6.5, "note": "it rises"}]),
        "summon": s(5.0, summon), "death": s(4.0, death, "hold"),
    }
    for leg in LEGS:
        out[f"stomp_{leg}"] = s(2.2, stomp(leg), marks=[{"t": 1.5, "note": "the foot lands: 2 blocks round it"}])
    return out


def springs() -> dict:
    out = {"whistle": {"driver": "turret", "stiffness": 120, "damping": 8, "gain": 0.05, "limit": 8, "axes": [1, 0, 1]},
           "rangefinder": {"driver": "turret", "stiffness": 220, "damping": 12, "gain": 0.02, "limit": 3, "axes": [1, 0, 1],
                           "except": ["death"]}}
    for side in "lr":
        out[f"mortar_{side}_bore"] = {"driver": f"mortar_{side}", "stiffness": 200, "damping": 12, "gain": 0.01,
                                      "limit": 2, "axes": [1, 0, 1]}
    return out


def choreo(geo: dict) -> dict:
    return {"model": "cannon_walker", "fps": 20, "springs": springs(), "clips": clips(geo)}


# -- effects --------------------------------------------------------------------------------------------------------

SAND = "exile_frontier:cannon_walker/spoil"
PLATE = "exile_frontier:cannon_walker/spoil"


def fx(t, particle=None, sound=None, **kw) -> dict:
    out = {"t": t}
    if particle:
        out["particle"] = particle
    if sound:
        out["sound"] = sound
    out.update(kw)
    return out


def effects() -> dict:
    points = {"muzzle": {"barrel": [0, 0, -103]}, "louvres": {"breech": [0, 0, 6]},
              "bores": {"mortar_l": [0, 28, 0], "mortar_r": [0, 28, 0]}, "bore_l": {"mortar_l": [0, 28, 0]},
              "bore_r": {"mortar_r": [0, 28, 0]}, "whistle": {"whistle": [0, 9, 0]},
              "lenses": {"rangefinder": [x, 0, -5] for x in (-23, 23)}, "hatch": {"breech": [0, 9, -2]},
              "feet": {f"leg_{leg}_foot": [0, -5, 0] for leg in LEGS},
              "plate": {"mantlet": [0, -12, -2]}}
    for leg in LEGS:
        points[f"foot_{leg}"] = {f"leg_{leg}_foot": [0, -5, 0]}
    for i in range(4):
        points[f"bolt_{i}"] = {f"bolt_{i}": [0, 0, 0]}
    step = lambda t, leg: [fx(t, sound="minecraft:entity.iron_golem.step", volume=1.6, pitch=0.55),
                           fx(t, SAND, **{"from": f"foot_{leg}"}, ground=1, ring=0.8, count=8, speed=0.12)]
    clips = {
        "idle": [fx(1.0, sound="minecraft:block.comparator.click", volume=0.6, pitch=1.5, note="the lenses tick"),
                 fx(3.0, sound="minecraft:block.comparator.click", volume=0.6, pitch=1.3),
                 fx([0.0, 3.5], "exile_frontier:cannon_walker/smoke", every=0.5, **{"from": "bores"}, count=1, up=0.03)],
        "walk": step(1.0, "fl") + step(1.0, "br") + step(0.0, "fr") + step(0.0, "bl") + [
            fx(0.05, sound="minecraft:block.piston.contract", volume=0.8, pitch=0.6, note="the hydraulic hiss"),
            fx(1.05, sound="minecraft:block.piston.contract", volume=0.8, pitch=0.62)],
        "fire": [fx(0.0, sound="minecraft:entity.generic.explode", volume=4.0, pitch=0.5, note="the report"),
                 fx(0.0, sound="minecraft:item.mace.smash_ground_heavy", volume=3.0, pitch=0.5),
                 fx(0.0, "exile_frontier:cannon_walker/blast", **{"from": "muzzle"}, count=2, spread=0.3),
                 fx(0.0, "exile_frontier:cannon_walker/flash", **{"from": "muzzle"}, count=20, speed=0.25, spread=0.3),
                 fx(0.05, "exile_frontier:cannon_walker/smoke", **{"from": "muzzle"}, count=16, speed=0.1, spread=0.5),
                 fx(0.05, SAND, **{"from": "feet"}, ground=1, ring=1.5, count=10, speed=0.2),
                 fx([0.2, 1.0], "exile_frontier:cannon_walker/smoke", every=0.2, **{"from": "muzzle"}, count=2, up=0.04)],
        "vent": [fx(0.0, sound="minecraft:block.iron_trapdoor.open", volume=1.4, pitch=0.8, note="louvres clatter"),
                 fx(0.02, sound="minecraft:block.fire.extinguish", volume=2.0, pitch=0.6, note="the steam hiss"),
                 fx([0.0, 0.45], "exile_frontier:cannon_walker/vapour", every=0.05, **{"from": "louvres"}, count=4, dir=[0, 0.1, 1], speed=0.5)],
        "mortar": [fx(0.0, sound="minecraft:block.piston.contract", volume=2.4, pitch=0.5, note="thoomp"),
                   fx(0.12, sound="minecraft:block.piston.contract", volume=2.4, pitch=0.45, note="thoomp"),
                   fx(0.0, "exile_frontier:cannon_walker/flash", **{"from": "bore_l"}, count=10, speed=0.2, up=0.3),
                   fx(0.12, "exile_frontier:cannon_walker/flash", **{"from": "bore_r"}, count=10, speed=0.2, up=0.3),
                   fx(0.02, "exile_frontier:cannon_walker/smoke", **{"from": "bores"}, count=8, spread=0.3, up=0.2)],
        "fuze_set": [fx(0.0, sound="minecraft:block.iron_trapdoor.open", volume=1.4, pitch=1.0)]
                    + [fx(at, sound="minecraft:block.comparator.click", volume=1.6, pitch=0.8) for at in (0.35, 0.5, 0.65)]
                    + [fx(0.85, sound="minecraft:block.iron_trapdoor.close", volume=1.4, pitch=1.0),
                       fx([0.35, 0.65], "exile_frontier:cannon_walker/spark", every=0.15, **{"from": "hatch"}, count=3)],
        "displace": [fx(0.3, sound="minecraft:block.note_block.flute", volume=3.0, pitch=0.7, note="the two-tone whistle"),
                     fx(0.65, sound="minecraft:block.note_block.flute", volume=3.0, pitch=0.94),
                     fx([0.3, 1.0], "exile_frontier:cannon_walker/vapour", every=0.05, **{"from": "whistle"}, count=2, up=0.2),
                     fx(0.4, sound="minecraft:block.piston.extend", volume=1.6, pitch=0.5)],
        "dig_in": [x for i, leg in enumerate(("fl", "br", "fr", "bl")) for x in (
            fx(1.0 + 0.2 * i, sound="minecraft:entity.ravager.step", volume=2.0, pitch=0.5),
            fx(1.0 + 0.2 * i, SAND, **{"from": f"foot_{leg}"}, ground=1, ring=1.2, count=14, speed=0.2, up=0.1))],
        "shed_mantlet": [x for i, at in BOLTS for x in (
            fx(at, sound="minecraft:block.piston.extend", volume=2.0, pitch=1.8, note="a bolt pops"),
            fx(at, "exile_frontier:cannon_walker/spark", **{"from": f"bolt_{i}"}, count=8, speed=0.3),
            fx(at, "exile_frontier:cannon_walker/smoke", **{"from": f"bolt_{i}"}, count=4, speed=0.05))] + [
            fx(2.0, sound="minecraft:block.anvil.use", volume=1.6, pitch=0.5),
            fx(2.7, sound="minecraft:item.mace.smash_ground_heavy", volume=3.0, pitch=0.5, note="the slab lands"),
            fx(2.7, sound="minecraft:block.anvil.land", volume=2.0, pitch=0.6),
            fx(2.72, SAND, **{"from": "plate"}, ground=1, ring=3.0, count=40, speed=0.3, up=0.1),
            fx(2.72, PLATE, **{"from": "plate"}, count=10, spread=1.0, speed=0.2)],
        "star_shell": [fx(0.1, sound="minecraft:block.piston.extend", volume=1.4, pitch=0.5),
                       fx(0.9, sound="minecraft:entity.firework_rocket.launch", volume=3.0, pitch=0.5, note="one slow shell"),
                       fx(0.9, "exile_frontier:cannon_walker/star", **{"from": "muzzle"}, count=10, speed=0.15),
                       fx(0.92, "exile_frontier:cannon_walker/smoke", **{"from": "muzzle"}, count=8, spread=0.4)],
        "kneel": [fx(0.0, sound="minecraft:entity.iron_golem.hurt", volume=2.0, pitch=0.4, note="a long metal groan"),
                  fx(0.1, sound="minecraft:block.piston.contract", volume=2.0, pitch=0.4),
                  fx(1.5, sound="minecraft:entity.ravager.step", volume=2.4, pitch=0.5),
                  fx(1.5, SAND, **{"from": "feet"}, ground=1, ring=1.5, count=12, speed=0.2),
                  fx([1.6, 6.4], "exile_frontier:cannon_walker/smoke", every=0.6, **{"from": "louvres"}, count=2, up=0.05),
                  fx(6.5, sound="minecraft:block.piston.extend", volume=2.0, pitch=0.45)],
        "summon": [fx(0.3, sound="minecraft:block.beacon.activate", volume=1.8, pitch=0.8, note="the rangefinder wakes"),
                   fx(0.35, "exile_frontier:cannon_walker/glint", **{"from": "lenses"}, count=4, spread=0.1),
                   fx([1.0, 2.2], every=0.35, sound="minecraft:block.comparator.click", volume=1.0, pitch=1.4),
                   fx(2.2, sound="minecraft:block.piston.extend", volume=2.2, pitch=0.45, note="it rises"),
                   fx([2.2, 3.6], "exile_frontier:cannon_walker/vapour", every=0.2, **{"from": "louvres"}, count=2, up=0.05),
                   fx(4.0, sound="minecraft:block.note_block.flute", volume=3.0, pitch=0.7),
                   fx(4.35, sound="minecraft:block.note_block.flute", volume=3.0, pitch=0.94),
                   fx([4.0, 4.8], "exile_frontier:cannon_walker/vapour", every=0.05, **{"from": "whistle"}, count=2, up=0.2)],
        "death": [x for leg, at in DEATH_ORDER for x in (
            fx(at, sound="minecraft:block.anvil.destroy", volume=2.0, pitch=0.5, note="a leg gives way"),
            fx(at + 0.4, sound="minecraft:entity.ravager.step", volume=2.0, pitch=0.5),
            fx(at + 0.4, SAND, **{"from": f"foot_{leg}"}, ground=1, ring=1.0, count=10, speed=0.15))] + [
            fx(3.2, sound="minecraft:item.mace.smash_ground_heavy", volume=3.0, pitch=0.45, note="the deck hits the sand"),
            fx(3.2, SAND, **{"from": "feet"}, ground=1, ring=3.0, count=30, speed=0.3),
            fx(3.8, sound="minecraft:block.comparator.click", volume=1.6, pitch=0.6, note="a last misfire click"),
            fx([1.0, 3.9], "exile_frontier:cannon_walker/smoke", every=0.3, **{"from": "louvres"}, count=2, up=0.05)],
    }
    for leg in LEGS:
        clips[f"stomp_{leg}"] = [fx(0.0, sound="minecraft:block.fire.extinguish", volume=1.6, pitch=0.6, note="the lift hiss"),
                                 fx([0.0, 1.1], SAND, every=0.3, **{"from": f"foot_{leg}"}, count=3, up=-0.05),
                                 fx(1.5, sound="minecraft:item.mace.smash_ground_heavy", volume=2.6, pitch=0.6),
                                 fx(1.5, sound="minecraft:entity.ravager.step", volume=2.0, pitch=0.5),
                                 fx(1.5, SAND, **{"from": f"foot_{leg}"}, ground=1, ring=2.0, count=26, speed=0.3, up=0.08)]
    return {"_doc": "What each Cannon Walker clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx "
                    "plays it). The server keeps what lands: shells, brackets and puffs, the barrage, the steam cone's "
                    "hurt, the stomp's ring, the fallen plate's blocks. Written by cannon_walker_rig.py. Seconds; "
                    "points are model pixels from each bone's pivot.",
            "points": points, "clips": clips}
