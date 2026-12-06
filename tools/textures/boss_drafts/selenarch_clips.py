#!/usr/bin/env python3
"""The Selenarch's clips and springs (written by ``selenarch_rig.py``; the plan's Animations table, docs/bosses/26).

Every pose that stands plants its hooves: ``stand`` moves and tilts the barrel and solves each leg in its own plane
(thigh and shin, the fore knee bending forward and the hind hock back, as ``geo_rig.two_bone``), rolling the plane out
for a hoof set wide and keeping the hoof level, so a crouch, a rear, a skid or a gallop never slides a hoof that
stands. Airborne poses key the legs directly (``tucked``, ``flail``). Ticks are the plan's (a clip is ticks / 20
seconds); ``marks`` are the server's timings (SelenarchAttacks, SelenarchCharge, SelenarchFall, BossFinisher).

It is light on the Moon, so it moves like it: a gallop that bounds (all four hooves off the ground half of every
stride), a slow tumble when it falls, dust that falls in clean arcs. And it is a ram: the weight is in the head and
horns, which lead every move and lag every stop.

Signs (``geo_preview.rot``): the body's +x tips its front down, +y turns its front toward its right (-x), +z lowers
its left (+x) side. A hanging limb swings back with +x and out to its left with -z. The jaw opens with +x, the tail
lifts with +x.
"""
from __future__ import annotations

import math

import numpy as np

from geo_preview import rot
from geo_rig import blip, ramp, sampled, smooth, turn, wave
from selenarch_rig import BODY, HORN_RINGS, LEGS, joints_of

STEP = 0.05
FORE, HIND = ("fl", "fr"), ("bl", "br")
PLATES = [f"plate_{n}" for n in range(1, 9)]
RINGS = range(1, len(HORN_RINGS) + 1)
HOOVES = ["hoof_fl", "hoof_fr", "hoof_bl", "hoof_br"]
ON_HOOVES = {"on": HOOVES}


# -- shaping ---------------------------------------------------------------------------------------------------------

def track(t: float, pts: list[tuple]) -> float:
    """A value through ``(time, value)`` keys, eased in and out between each pair (held before the first and after
    the last)."""
    if t <= pts[0][0]:
        return pts[0][1]
    for (t0, v0), (t1, v1) in zip(pts, pts[1:]):
        if t <= t1:
            return v0 + (v1 - v0) * smooth((t - t0) / (t1 - t0))
    return pts[-1][1]


def add(*poses: dict) -> dict:
    """Poses summed bone by bone and channel by channel (rotations and moves add; scales multiply)."""
    out: dict[str, dict] = {}
    for p in poses:
        for b, v in p.items():
            chans = {"rotation": v} if isinstance(v, list) else v
            have = out.setdefault(b, {})
            for k, val in chans.items():
                if k == "scale":
                    have[k] = [a * c for a, c in zip(have.get(k, [1, 1, 1]), val)]
                else:
                    have[k] = [a + c for a, c in zip(have.get(k, [0, 0, 0]), val)]
    return {b: {k: [round(float(c), 3) for c in v] for k, v in ch.items()} for b, ch in out.items()}


def mix(a: dict, b: dict, u: float) -> dict:
    """``a`` eased into ``b`` by ``u`` (0 all a, 1 all b), channel by channel."""
    rest = {"rotation": [0, 0, 0], "position": [0, 0, 0], "scale": [1, 1, 1]}
    out: dict[str, dict] = {}
    for bone in set(a) | set(b):
        ca = a.get(bone, {})
        cb = b.get(bone, {})
        ca = {"rotation": ca} if isinstance(ca, list) else ca
        cb = {"rotation": cb} if isinstance(cb, list) else cb
        out[bone] = {k: [x + (y - x) * u for x, y in zip(ca.get(k, rest[k]), cb.get(k, rest[k]))]
                     for k in set(ca) | set(cb)}
    return out


# -- the legs --------------------------------------------------------------------------------------------------------

def _leg(leg: str):
    hip, knee, fet = (np.array(p) for p in joints_of(leg))
    l1 = float(np.hypot(*(knee - hip)[1:]))
    l2 = float(np.hypot(*(fet - knee)[1:]))
    a1 = math.atan2(knee[2] - hip[2], hip[1] - knee[1])  # from straight down toward the back (+z)
    a2 = math.atan2(fet[2] - knee[2], knee[1] - fet[1])
    return hip, fet, l1, l2, a1, a2, (-1 if leg[0] == "f" else 1)


LEG = {leg: _leg(leg) for leg in LEGS}


def solve(leg: str, d: np.ndarray, pitch: float, roll: float) -> dict:
    """The leg's three bones to put its fetlock at ``d`` from its hip (in the body's frame), hoof level in the world."""
    _, _, l1, l2, a10, a20, bend = LEG[leg]
    dx, dy, dz = d
    down = math.hypot(dx, dy)
    splay = -math.degrees(math.atan2(dx, -dy))
    dist = min(l1 + l2 - 1e-3, max(abs(l1 - l2) + 1e-3, math.hypot(down, dz)))
    beta = math.atan2(dz, down)
    gamma = math.acos(max(-1.0, min(1.0, (l1 * l1 + dist * dist - l2 * l2) / (2 * l1 * dist))))
    a1 = beta + bend * gamma
    kz, ky = l1 * math.sin(a1), l1 * math.cos(a1)
    a2 = math.atan2(dz - kz, down - ky)
    t1, t2 = math.degrees(a1 - a10), math.degrees(a2 - a20)
    return {f"leg_{leg}": turn(t1, 0, splay), f"shin_{leg}": turn(t2 - t1), f"hoof_{leg}": turn(-pitch - t2, 0, -splay - roll)}


def stand(dy: float = 0.0, pitch: float = 0.0, roll: float = 0.0, yaw: float = 0.0, feet: dict | None = None,
          move: tuple[float, float] = (0.0, 0.0), slide: bool = False) -> dict:
    """The barrel moved (``dy`` up, ``move`` along x and z) and turned, every leg solved to its hoof. ``feet`` gives a
    leg ``(out, forward, up)`` pixels from where it stands at rest (out away from the midline, forward along -z), or
    ``"loose"`` to leave it to the caller. ``slide``: the hooves slew round with the barrel's yaw (a skid ploughs them
    sideways) instead of standing where they were."""
    feet = feet or {}
    r = rot(pitch, yaw, roll)
    carry = rot(0, yaw, 0) if slide else np.eye(3)
    pivot = np.array(BODY)
    shift = np.array([move[0], dy, move[1]])
    pose = {"body": turn(pitch, yaw, roll, move=(move[0], dy, move[1]))}
    for leg, (sx, _) in LEGS.items():
        f = feet.get(leg, (0.0, 0.0, 0.0))
        if f == "loose":
            continue
        hip, fet = LEG[leg][0], LEG[leg][1]
        target = carry @ (fet + np.array([sx * f[0], f[2], -f[1]]) - pivot) + pivot
        local = r.T @ (target - pivot - shift) + pivot
        pose.update(solve(leg, local - hip, pitch, roll))
    return pose


def tucked(f: float = 1.0, paddle: float = 0.0) -> dict:
    """Legs folded under it in the air: the fore knees drawn up with the cannons folded back, the hind legs gathered
    forward under the belly; ``paddle`` swings them a little."""
    out = {}
    for leg in FORE:
        out.update({f"leg_{leg}": turn(-48 * f + paddle), f"shin_{leg}": turn(96 * f - paddle), f"hoof_{leg}": turn(-30 * f)})
    for leg in HIND:
        out.update({f"leg_{leg}": turn(-44 * f - paddle), f"shin_{leg}": turn(70 * f + paddle), f"hoof_{leg}": turn(10 * f)})
    return out


def flail(t: float, amp: float = 1.0, period: float = 1.2) -> dict:
    """Legs kicking in the air, each on its own phase."""
    out = {}
    for i, leg in enumerate(LEGS):
        ph = 1.7 * i
        out.update({f"leg_{leg}": turn(amp * 34 * math.sin(2 * math.pi * t / period + ph), 0,
                                       amp * 8 * math.sin(2 * math.pi * t / period * 0.7 + ph) * LEGS[leg][0]),
                    f"shin_{leg}": turn(amp * (35 + 30 * math.sin(2 * math.pi * t / period + ph + 1.1))),
                    f"hoof_{leg}": turn(-amp * 15)})
    return out


def kneel_fore(f: float) -> dict:
    """The fore legs folded at the knee, the cannon and hoof tucked back under: it goes down on its knees."""
    return {leg_bone: v for leg in FORE for leg_bone, v in
            {f"leg_{leg}": turn(-12 * f), f"shin_{leg}": turn(118 * f), f"hoof_{leg}": turn(-50 * f)}.items()}


def fold_hind(f: float) -> dict:
    """The hind legs folded under the belly, as it lies down."""
    return {b: v for leg in HIND for b, v in
            {f"leg_{leg}": turn(-62 * f), f"shin_{leg}": turn(128 * f), f"hoof_{leg}": turn(-40 * f)}.items()}


# -- the rest of it --------------------------------------------------------------------------------------------------

def head(nx: float = 0.0, ny: float = 0.0, hx: float = 0.0, hy: float = 0.0, hz: float = 0.0, jaw: float = 0.0) -> dict:
    out = {"neck": turn(nx, ny, 0), "head": turn(hx, hy, hz)}
    if jaw:
        out["jaw"] = turn(jaw)
    return out


def rattle(t: float, amp: float, freq: float = 5.0) -> dict:
    """The plates shaking on the barrel, each on its own phase (a landing, the fall)."""
    if amp < 0.05:
        return {}
    return {p: turn(amp * math.sin(2 * math.pi * freq * t + 1.3 * i), 0, 0.7 * amp * math.sin(2 * math.pi * freq * t + 2.1 * i))
            for i, p in enumerate(PLATES)}


def rings(scale_of) -> dict:
    """Each horn's glowing bands scaled (``scale_of(j)``, j 1 root to 4 tip): a flare swells them, death sinks them
    into the horn as they go out."""
    out = {}
    for j in RINGS:
        s = scale_of(j)
        if abs(s - 1.0) > 1e-3:
            for side in "lr":
                out[f"horn_{side}_ring_{j}"] = turn(scale=s)
    return out


def tail(x: float = 0.0, y: float = 0.0) -> dict:
    return {"tail": turn(x, y, 0)}


def gait(leg: str, t: float, period: float, stride: float, lift: float) -> tuple[float, float, float]:
    """(out, forward, up) of a hoof in the walk: diagonal pairs, each hoof down half the cycle."""
    phase = (t / period + (0.0 if leg in ("fl", "br") else 0.5)) % 1.0
    if phase < 0.5:
        u = phase / 0.5
        return 0.0, -stride + 2 * stride * smooth(u), lift * math.sin(math.pi * u)
    u = (phase - 0.5) / 0.5
    return 0.0, stride - 2 * stride * u, 0.0


# -- standing and moving ---------------------------------------------------------------------------------------------

BRACED = {leg: (5.0, 0.0, 0.0) for leg in LEGS}  # hooves set wide and dug in


def idle_braced(t: float) -> dict:
    """60 ticks: head low, hooves dug in, the barrel breathing; on the out-breath the jaw drops and frost leaves a
    cracked plate (effects)."""
    b = wave(t, 3.0)
    return add(stand(-3 + 0.9 * b, 1.5 + 0.4 * b, feet=BRACED),
               head(9 + 1.5 * wave(t, 3.0, 0.6), 3 * wave(t, 3.0, 1.0), 12, 0, 1.5 * wave(t, 1.5), 5 * blip(t, 1.9, 0.25)),
               tail(4 + 10 * blip(t, 0.8, 0.08), 8 * blip(t, 0.85, 0.08)))


def walk(t: float) -> dict:
    """2 s: a heavy, springy walk, diagonal pairs, the head nodding with each step."""
    feet = {leg: gait(leg, t, 2.0, 18.0, 14.0) for leg in LEGS}
    return add(stand(1.2 * wave(t, 1.0, 1.2), 1.0 * wave(t, 1.0), 1.5 * wave(t, 2.0), feet=feet),
               head(8 + 3 * wave(t, 1.0, 0.6), 2 * wave(t, 2.0), 0, 0, 1.5 * wave(t, 2.0, 0.3)),
               tail(6 + 4 * wave(t, 1.0)))


def charge_windup(t: float) -> dict:
    """30 ticks: it rears, comes down and paws twice, then drops its head with the horns flaring."""
    rear = track(t, [(0.0, 0.0), (0.35, 1.0), (0.5, 1.0), (0.62, 0.0)])
    low = track(t, [(0.95, 0.0), (1.25, 1.0)])
    paws = 0.0
    for at in (0.68, 0.9):
        paws += math.sin(math.pi * min(1.0, max(0.0, (t - at) / 0.2)))
    up = 34 * rear
    feet = {"fl": (2, 14 * rear + 6 * paws, up + 8 * paws), "fr": (2, 14 * rear, up)}
    pose = stand(8 * rear - 7 * low, -22 * rear + 5 * low, feet=feet)
    return add(pose, head(-14 * rear + 26 * low, 0, -6 * rear + 12 * low, 0, 0, 10 * rear),
               tail(20 * rear + 10 * low), rings(lambda j: 1 + 0.18 * blip(t, 1.15 + 0.04 * j, 0.1)))


def charge(t: float) -> dict:
    """12 ticks, looped: a bounding gallop in low gravity. The fore hooves land, then the hinds drive it off, and for
    half the stride all four are off the ground, reaching fore and aft."""
    u = (t / 0.6) % 1.0
    air = u >= 0.5
    dy = 18 * math.sin(math.pi * (u - 0.5) / 0.5) if air else -3 * math.sin(math.pi * u / 0.5)
    pitch = 5 * math.cos(2 * math.pi * (u - 0.05))
    feet = {}
    for leg in LEGS:
        start, stance = (0.0, 0.3) if leg in FORE else (0.2, 0.3)
        reach_f, reach_b = (-26.0, 14.0) if leg in FORE else (-10.0, 30.0)
        p = (u - start) % 1.0
        if p < stance:
            s = p / stance
            feet[leg] = (2.0, -(reach_f + (reach_b - reach_f) * s), 0.0)
        else:
            s = (p - stance) / (1 - stance)
            z = reach_b - (reach_b - reach_f) * smooth(s)
            feet[leg] = (2.0, -z, max(0.0, dy) + 8 + 14 * math.sin(math.pi * s))
    return add(stand(dy, pitch, feet=feet), head(22 - 3 * wave(t, 0.6, 0.5), 0, 12), tail(26 + 6 * wave(t, 0.6)),
               rattle(t, 1.5, 1 / 0.6))


def skid(t: float) -> dict:
    """20 ticks: the end of a charge. Hooves splay and plough, the barrel slews round and sits back (glassy sparks
    off the hooves): the light window."""
    k = track(t, [(0.0, 0.0), (0.22, 1.0), (0.55, 1.0), (1.0, 0.25)])
    slew = track(t, [(0.0, 0.0), (0.35, 26.0), (0.6, 22.0), (1.0, 10.0)])
    feet = {"fl": (8 * k, 16 * k, 0), "fr": (8 * k, 16 * k, 0), "bl": (6 * k, 6 * k, 0), "br": (6 * k, 6 * k, 0)}
    return add(stand(-10 * k, -5 * k, 6 * k, slew, feet=feet, slide=True),
               head(5 - 18 * k, -16 * k, -6 * k, 0, 0, 8 * k), tail(16 * k), rattle(t, 3 * k, 6))


def bound_windup(t: float) -> dict:
    """40 ticks: a deep crouch, every leg gathering, a quiver; then it springs."""
    c = track(t, [(0.1, 0.0), (1.4, 1.0)])
    spring = track(t, [(1.75, 0.0), (2.0, 1.0)])
    quiver = 0.8 * wave(t, 0.2) * ramp(t, 1.2, 1.5) * (1 - spring)
    feet = {leg: (2 * c, (-8 if leg in FORE else 8) * c, 0) for leg in LEGS}
    return add(stand(-26 * c + 12 * spring + quiver, 4 * c - 10 * spring, feet=feet),
               head(10 * c - 26 * spring, 0, -10 * spring), tail(-6 * c + 22 * spring))


def bound(t: float) -> dict:
    """In the air, looped (2 s): tucked tight and turning slowly over in the low gravity, the legs paddling."""
    return add({"body": turn(-6 + 5 * wave(t, 2.0), 0, 5 * wave(t, 2.0, 1.2))},
               tucked(0.9 + 0.1 * wave(t, 2.0), 6 * wave(t, 1.0)), head(-6 + 4 * wave(t, 2.0, 0.4), 0, -4),
               tail(18 + 6 * wave(t, 1.0)), rattle(t, 1.5, 2.0))


def land(t: float) -> dict:
    """16 ticks: all four hooves at once, the barrel driven down and the plates rattling."""
    c = smooth(t / 0.08) if t < 0.08 else 1 - smooth((t - 0.08) / 0.55)
    feet = {leg: (6 * c, 0, 0) for leg in LEGS}
    return add(stand(-18 * c, 3 * c, feet=feet), head(14 * c, 0, 6 * c, 0, 0, 6 * c), tail(-10 * c),
               rattle(t, 7 * math.exp(-5 * t), 5.0))


def hook(t: float) -> dict:
    """22 ticks: the head swings to its left and the left horn drops low (18 ticks), then sweeps across in an arc."""
    keys = lambda pts: track(t, pts)
    ny = keys([(0.0, 0.0), (0.7, -18.0), (0.8, -20.0), (0.98, 22.0), (1.1, 16.0)])
    hy = keys([(0.0, 0.0), (0.7, -12.0), (0.8, -13.0), (0.98, 14.0), (1.1, 10.0)])
    hz = keys([(0.0, 0.0), (0.7, 15.0), (0.98, 10.0), (1.1, 6.0)])
    nx = keys([(0.0, 8.0), (0.7, 16.0), (0.98, 14.0), (1.1, 10.0)])
    yaw = keys([(0.0, 0.0), (0.7, -20.0), (0.8, -21.0), (0.98, 22.0), (1.1, 16.0)])
    roll = keys([(0.0, 0.0), (0.7, 4.0), (0.98, -4.0), (1.1, -2.0)])
    step = keys([(0.0, 0.0), (0.55, 1.0)])
    feet = {"fl": (8 * step, 4 * step, 0), "fr": (2, -2 * step, 0), "bl": (3, 0, 0), "br": (3, 0, 0)}
    return add(stand(keys([(0.0, 0.0), (0.7, -6.0), (0.98, -4.0), (1.1, -3.0)]), 2, roll, yaw, feet, slide=True),
               head(nx, ny, 10, hy, hz), tail(6, -10 * ny / 22))


def toss(t: float) -> dict:
    """28 ticks: head to the ground, the horns dig under a slab of regolith and scoop it, then the head whips up and
    flings it (it leaves at 26 ticks)."""
    keys = lambda pts: track(t, pts)
    nx = keys([(0.0, 8.0), (0.55, 36.0), (0.85, 40.0), (1.3, -14.0), (1.4, -10.0)])
    hx = keys([(0.0, 0.0), (0.55, 40.0), (0.85, 44.0), (1.3, -14.0), (1.4, -8.0)])
    pitch = keys([(0.0, 0.0), (0.55, 10.0), (0.85, 10.0), (1.3, -12.0), (1.4, -7.0)])
    dy = keys([(0.0, 0.0), (0.55, -10.0), (0.85, -12.0), (1.2, 4.0), (1.4, 0.0)])
    dig = keys([(0.5, 0.0), (0.85, 1.0), (1.0, 0.0)])
    feet = {"fl": (3, -6 * dig, 0), "fr": (3, -6 * dig, 0), "bl": (3, 0, 0), "br": (3, 0, 0)}
    return add(stand(dy, pitch, feet=feet), head(nx, 0, hx, 0, 3 * dig * wave(t, 0.15), 6 * dig),
               tail(keys([(0.85, 0.0), (1.3, 18.0), (1.4, 10.0)])))


# -- falling and coming back -----------------------------------------------------------------------------------------

def fall(t: float) -> dict:
    """Off the Lip, holding its last frame (6 s: 36 blocks under the Moon's gravity): it kicks and turns over onto its
    side, slowly, plates fluttering, head thrashing."""
    roll = track(t, [(0.0, 0.0), (1.5, 25.0), (4.0, 70.0), (6.0, 90.0)])
    calm = 1 - ramp(t, 4.5, 6.0)
    pitch = -6 + 14 * math.sin(2 * math.pi * t / 3.0) * calm
    return add({"body": turn(pitch, 0, roll)}, flail(t, 0.4 + 0.6 * calm),
               head(-20 + 15 * math.sin(2 * math.pi * t / 2.0) * calm, 25 * math.sin(2 * math.pi * t / 2.6) * calm,
                    0, 0, 0, 10 + 6 * math.sin(2 * math.pi * t / 1.3)),
               tail(20 * math.sin(2 * math.pi * t / 1.5)), rattle(t, 6 * calm + 1, 2.6))


SIDE = 90.0  # on its left side, as the fall leaves it


def lying(t: float, shudder: float = 0.0) -> dict:
    limp = {}
    for leg in LEGS:
        fore = leg in FORE
        limp.update({f"leg_{leg}": turn(-20 if fore else 18, 0, -6 * LEGS[leg][0]), f"shin_{leg}": turn(18 if fore else 10),
                     f"hoof_{leg}": turn(-10)})
    return add({"body": turn(0, 0, SIDE + shudder)}, limp, head(14, 0, 6, 0, -10, 10), tail(-8))


def fallen(t: float) -> dict:
    """40 ticks on the crater floor on its side: the landing jolts through it (a plate bursts off: the server's), it
    shudders once and lies stunned."""
    bounce = 7 * math.exp(-4 * t) * math.sin(2 * math.pi * 2 * t) + 3 * blip(t, 0.95, 0.08)
    return add(lying(t, bounce), flail(t, 0.25 * math.exp(-3 * t), 0.5), rattle(t, 6 * math.exp(-4 * t), 4.0))


def return_windup(t: float) -> dict:
    """60 ticks: it rolls up onto its hooves, scrambling, gathers deep, and its horns blaze before the Return."""
    up = track(t, [(0.15, 0.0), (1.1, 1.0)])
    plant = ramp(t, 0.8, 1.2)
    c = track(t, [(1.2, 0.0), (2.0, 1.0)])
    spring = track(t, [(2.75, 0.0), (3.0, 1.0)])
    feet = {leg: (2 * c, (-8 if leg in FORE else 8) * c, 0) for leg in LEGS}
    standing = stand(-28 * c + 10 * spring, 4 * c - 8 * spring, feet=feet)
    rolling = add({"body": turn(0, 0, SIDE * (1 - up))}, flail(t, 0.8, 0.6))
    blaze = lambda j: 1 + 0.25 * ramp(t, 2.2 + 0.08 * j, 2.4 + 0.08 * j) * (1 - 0.4 * ramp(t, 2.6, 3.0))
    return add(mix(rolling, standing, plant), head(10 - 26 * ramp(t, 2.2, 2.6), 0, -8 * ramp(t, 2.2, 2.6)),
               tail(-4 + 20 * spring), rings(blaze))


def death(t: float) -> dict:
    """100 ticks, held: it sinks to its knees, the hinds fold under it, the horn rings go out one by one from the tips,
    and the head bows onto the star."""
    fk = track(t, [(0.4, 0.0), (1.6, 1.0)])
    hk = track(t, [(2.2, 0.0), (3.4, 1.0)])
    bow = track(t, [(3.4, 0.0), (4.6, 1.0)])
    body = {"body": turn(16 * fk - 12 * hk, 0, 0, move=(0, -42 * fk - 30 * hk, 0))}
    hind = stand(-42 * fk, 16 * fk, feet={"fl": "loose", "fr": "loose"})
    hind.pop("body")
    legs = mix(hind, fold_hind(1.0), hk)
    out = rings(lambda j: 1 - 0.28 * ramp(t, 2.0 + 0.5 * (len(HORN_RINGS) - j), 2.2 + 0.5 * (len(HORN_RINGS) - j)))
    return add(body, kneel_fore(fk), legs, head(6 + 28 * bow, 0, 4 + 36 * bow, 0, 6 * bow, 4 + 6 * bow),
               tail(-14 * ramp(t, 1.0, 3.0)), out)


def hoof_pin(t: float) -> dict:
    """The finisher, 62 ticks (rung 9: 22 of tell, 40 of hold). It rears over the spent player, brings its left
    forehoof down on them as the seize lands (22 ticks), grinds, and stamps as the hold runs out."""
    pitch = track(t, [(0.0, 0.0), (0.75, -34.0), (0.85, -36.0), (1.1, -4.0), (3.0, -2.0)])
    dy = track(t, [(0.0, 0.0), (0.8, 14.0), (1.1, -6.0), (3.0, -4.0)]) - 5 * blip(t, 3.02, 0.05)
    grind = ramp(t, 1.1, 1.3)
    sway = 3 * math.sin(2 * math.pi * (t - 1.1) / 0.7) * grind
    plant = ramp(t, 0.85, 1.1)
    up = 40 * (1 - plant)
    paw = 14 * math.sin(2 * math.pi * t / 0.45) * (1 - plant) * ramp(t, 0.3, 0.5)
    feet = {"fl": (2, 26 * plant + 10 * (1 - plant), up + paw), "fr": (2, 6 * plant + 12 * (1 - plant), up - paw),
            "bl": (3, 0, 0), "br": (3, 0, 0)}
    twist = {"hoof_fl": turn(0, 14 * math.sin(2 * math.pi * (t - 1.1) / 0.7) * grind, 0)}
    return add(stand(dy, pitch + 3 * grind + 2 * sway / 3, sway, feet=feet), twist,
               head(-16 * (1 - plant) + 28 * plant, 0, -8 * (1 - plant) + 10 * plant, 0, 0, 6 + 4 * grind),
               tail(16 * (1 - plant) + 4))


def rise(t: float) -> dict:
    """120 ticks: it climbs out of the crater over the Lip (it starts 3.5 blocks behind the spot it stands on and 12
    below, the crater at its back): horns first, then the forehooves hook over and it hauls itself up, stands, and
    shakes the dust off in slow arcs."""
    climb = track(t, [(0.0, 0.0), (1.6, 0.6), (2.8, 0.82), (4.0, 1.0)])
    lean = track(t, [(0.0, -62.0), (1.6, -60.0), (2.8, -40.0), (4.0, 0.0)])
    root = {"root": turn(move=(0, -190 * (1 - climb), 56 * (1 - ramp(t, 1.6, 4.0))))}
    hooked = ramp(t, 1.6, 2.4)
    climbing = add({"body": turn(lean, 0, 0)}, flail(t, 0.5 * (1 - hooked), 0.9),
                   {f"leg_{leg}": turn(-70 * hooked) for leg in FORE}, {f"shin_{leg}": turn(30 * hooked) for leg in FORE})
    shake_t = t - 4.2
    shake = 12 * math.exp(-1.8 * shake_t) * math.sin(2 * math.pi * shake_t / 0.5) if shake_t > 0 else 0.0
    standing = stand(0, 0, shake * 0.5, feet=BRACED)
    out = mix(climbing, standing, ramp(t, 3.4, 4.0))
    look = head(-20 * (1 - ramp(t, 2.8, 4.0)), 2.2 * shake, 0, 1.6 * shake, 0.8 * shake, 6 * blip(t, 5.6, 0.2))
    return add(root, out, look, tail(-0.8 * shake), rattle(t, abs(shake) * 0.5, 4.0))


# -- the choreography ------------------------------------------------------------------------------------------------

def clips() -> dict:
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, f, loop, **kw)
    return {
        "rise": s(6.0, rise, marks=[{"t": 0.8, "note": "the horns clear the Lip"},
                                    {"t": 2.4, "note": "the forehooves hook over"},
                                    {"t": 4.0, "note": "it stands on the Shelf"},
                                    {"t": 6.0, "note": "the fight starts (summon scene, 120 ticks)"}]),
        "idle_braced": s(3.0, idle_braced, True, ground=ON_HOOVES),
        "walk": s(2.0, walk, True, ground=ON_HOOVES),
        "charge_windup": s(1.5, charge_windup, ground=ON_HOOVES,
                           marks=[{"t": 1.5, "note": "it charges down the drawn lane (CHARGE_TELL 30)"}]),
        "charge": s(0.6, charge, True),
        "skid": s(1.0, skid, ground=ON_HOOVES,
                  marks=[{"t": 0.0, "note": "the light window opens: pushes count in full for 20 ticks"},
                         {"t": 1.0, "note": "braced again"}]),
        "bound_windup": s(2.0, bound_windup, ground=ON_HOOVES,
                          marks=[{"t": 2.0, "note": "it leaves the ground (BOUND_TELL 40); the circle is drawn"}]),
        "bound": s(2.0, bound, True),
        "land": s(0.8, land, ground=ON_HOOVES,
                  marks=[{"t": 0.0, "note": "it lands: 25% in the circle, the ring of regolith goes out"}]),
        "hook": s(1.1, hook, ground=ON_HOOVES,
                  marks=[{"t": 0.9, "note": "the horn passes: a 120 degree arc (HOOK_TELL 18)"}]),
        "toss": s(1.4, toss, ground=ON_HOOVES,
                  marks=[{"t": 1.3, "note": "the slab leaves for its marked circle (26 ticks)"}]),
        "fall": s(6.0, fall, "hold", marks=[{"t": 6.0, "note": "36 blocks down: it lands on the crater floor"}]),
        "fallen": s(2.0, fallen, ground=True,
                    marks=[{"t": 0.0, "note": "it lands: a plate breaks"}, {"t": 2.0, "note": "stunned 40 ticks"}]),
        "return_windup": s(3.0, return_windup, ground=True,
                           marks=[{"t": 0.0, "note": "the Return's landing spot is marked, 60 ticks ahead"},
                                  {"t": 3.0, "note": "it leaps (bound, then land)"}]),
        "death": s(5.0, death, "hold", ground=True,
                   marks=[{"t": 2.0, "note": "the tip rings start to go out"},
                          {"t": 5.0, "note": "the body is removed (deathTicks 100)", "end": True}]),
        "hoof_pin": s(3.1, hoof_pin, ground=ON_HOOVES,
                      marks=[{"t": 1.1, "note": "the hoof comes down: the seize (finisher tell 22)"},
                             {"t": 3.1, "note": "the stamp: the kill if nobody frees them (hold 40)"}]),
    }


def springs() -> dict:
    out = {"tail": {"driver": "body", "stiffness": 60, "damping": 6, "gain": 0.08, "limit": 18, "axes": [1, 1, 0],
                    "except": ["death"]},
           "jaw": {"driver": "head", "stiffness": 110, "damping": 9, "gain": 0.04, "limit": 8, "axes": [1, 0, 0],
                   "except": ["death"]}}
    for p in PLATES:
        out[p] = {"driver": "body", "stiffness": 200, "damping": 12, "gain": 0.025, "limit": 4, "axes": [1, 0, 1],
                  "except": ["death", "fallen"]}
    return out


def choreo() -> dict:
    return {"_doc": "The Selenarch's clips as key poses (tools/textures/anim.py), written by selenarch_rig.py from "
                    "selenarch_clips.py. Marks are the server's timings for tools/textures/geo_viewer.",
            "model": "selenarch", "fps": 20, "springs": springs(), "clips": clips()}
