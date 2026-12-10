#!/usr/bin/env python3
"""The Drill Abbot's and its Lay-brothers' clips, springs, hangs and effects (written by ``drill_abbot_rig.py``; the
plan's Animations table).

The right hand never leaves the drill's grip: ``hold`` solves the right arm (``geo_rig.two_bone`` in the arm's own
plane, which every turn on x keeps) to wherever the posed shaft carries the grip. The censer's chain is six
pendulums (``hangs``), so it trails every lurch; the Censer Sweep keys it outright, swung out round the raised hand.
Signs (``geo_preview.rot``): +x tips a bone's front (-z) down, +z lowers its +x (left) side; the drill shaft's +x dips
the bit; the bit spins on z; a skirt lifts outward on -z (left) or +z (right); the hopper tips back on -x.

Clips: ``idle`` (80 ticks), ``roll`` (1 s), ``mark``, ``spin_up`` (30) then ``spin`` (looped), ``charge`` (looped,
spinning, skirts flared), ``undercut`` (15), ``stall`` (10, then held), ``tear_free``, ``tread_pivot`` (20 tell + 10),
``spoil_throw`` (20 tell + 10), ``censer_raise`` (25), ``censer_sweep`` (40), ``descent`` (160), ``burrow`` (30),
``surface`` (20), ``summon`` (it bores up through the lectern) and ``death`` (it stalls one last time).
"""
from __future__ import annotations

import math

import numpy as np

from drill_abbot_rig import CENSER_HAND, GRIP, LINKS, SHOULDER, SIDES, WHEELS, WHEEL_R, unhunch
from geo_rig import blip, merge, point, ramp, sampled, smooth, turn, two_bone, wave

STEP = 0.05
SPEED = math.radians(540.0) * WHEEL_R  # px a second rolled in ``roll``: 1.5 wheel turns, so the loop meets itself
GEO: dict = {}  # the built geometry, for the arm solver


# -- the right hand on the grip -------------------------------------------------------------------------------------

def _plane(side: str) -> tuple[np.ndarray, np.ndarray, np.ndarray, float, float, float, float]:
    """The arm's shoulder, elbow and hand in the torso's frame, its segments' lengths in the (y, z) plane, and their
    rest angles above level (forward along -z)."""
    from drill_abbot_rig import elbow
    s = np.array(SHOULDER[side])
    h = unhunch(GRIP if side == "r" else CENSER_HAND)
    e = elbow(side, h)
    l1 = math.hypot(e[1] - s[1], e[2] - s[2])
    l2 = math.hypot(h[1] - e[1], h[2] - e[2])
    a1 = math.degrees(math.atan2(e[1] - s[1], -(e[2] - s[2])))
    a2 = math.degrees(math.atan2(h[1] - e[1], -(h[2] - e[2])))
    return s, e, h, l1, l2, a1, a2


def hold(pose: dict) -> dict:
    """The right arm's keys that keep its hand on the grip as ``pose`` carries the shaft and the torso."""
    from geo_preview import transforms
    s, _, h, l1, l2, a1, a2 = _plane("r")
    full = {k: (v if isinstance(v, dict) else {"rotation": v}) for k, v in pose.items()}
    at = transforms(GEO, full)
    grip_rest_world = np.array(GRIP)
    # The grip in the shaft's own frame is the rest point (the shaft has no rest turn), carried by the posed shaft.
    target = at["drill_shaft"] @ np.array([*grip_rest_world, 1.0])
    local = np.linalg.inv(at["torso"]) @ target  # into the torso's own frame
    v = local[:3] - s
    b1, b2 = two_bone(l1, l2, -v[2], v[1], -1)
    d1, d2 = b1 - a1, b2 - a2
    return {"arm_r": turn(-d1), "arm_r_fore": turn(-(d2 - d1))}


def body(pose: dict) -> dict:
    """A pose with the right hand kept on its grip."""
    return merge(pose, hold(pose))


# -- parts ----------------------------------------------------------------------------------------------------------

def wheels(dist: float, side_dist: dict | None = None) -> dict:
    """Every road wheel turned for ``dist`` px rolled (or each side's own, for a pivot)."""
    out = {}
    for side in SIDES:
        d = (side_dist or {}).get(side, dist)
        for i in range(len(WHEELS)):
            out[f"wheel_{side}_{i}"] = turn(-math.degrees(d / WHEEL_R))
    return out


def skirts(lift: float, l: float | None = None) -> dict:
    """Both skirts lifted outward ``lift`` degrees (the left one ``l`` if given)."""
    return {"skirt_l": turn(0, 0, -(lift if l is None else l)), "skirt_r": turn(0, 0, lift)}


def spin(angle: float) -> dict:
    return {"bit": turn(0, 0, angle)}


def spun(t: float, rate: float = 720.0, rise: float = 0.0) -> float:
    """The bit's angle at t, spinning up over ``rise`` seconds to ``rate`` degrees a second."""
    if rise <= 0:
        return rate * t
    if t < rise:
        return rate * t * t / (2 * rise)
    return rate * (t - rise / 2)


def lantern(yaw: float = 0.0, pitch: float = 0.0, s: float = 1.0) -> dict:
    return {"lantern": turn(pitch, yaw, 0, scale=s)}


def torso(lean: float = 0.0, twist: float = 0.0, side: float = 0.0) -> dict:
    return {"torso": turn(lean, twist, side)}


# -- standing and rolling -------------------------------------------------------------------------------------------

def idle(t: float) -> dict:
    """80 ticks: the hood sways 2 degrees, the spoil settles, the lantern sweeps 15 degrees each way."""
    return body(merge(torso(0.8 * wave(t, 4.0)), {"hood": turn(0.5 * wave(t, 4.0, 1.0), 0, 2 * wave(t, 4.0, 0.5))},
                      lantern(15 * wave(t, 4.0)), {"spoil": turn(move=(0, -0.25 * (1 + wave(t, 2.0)), 0))},
                      {"hull": turn(move=(0, 0.15 * wave(t, 0.5), 0))}))


def roll(t: float) -> dict:
    """1 s: the wheels roll, the skirts bob a pixel, the hull hums on its tracks."""
    hum = 0.3 * wave(t, 0.25)
    return body(merge(wheels(SPEED * t), {"hull": turn(0.3 * wave(t, 0.5), move=(0, hum, 0))},
                      {"skirt_l": turn(0, 0, -1.5 * wave(t, 0.5)), "skirt_r": turn(0, 0, 1.5 * wave(t, 0.5, 1.0))},
                      lantern(6 * wave(t, 1.0))))


def mark(t: float) -> dict:
    """20 ticks: the lantern swings to the target and holds (the game turns the head to aim); the hood dips 10."""
    u = ramp(t, 0.0, 0.3)
    return body(merge(torso(3 * u), {"hood": turn(10 * u)}, lantern(0, 4 * u, 1 + 0.3 * u + 0.15 * blip(t, 0.35, 0.05))))


# -- the drill ------------------------------------------------------------------------------------------------------

def spin_up(t: float) -> dict:
    """30 ticks: the bit spins up to 720 degrees a second, the torso leans 10 lower, the flutes glow (the game's)."""
    u = ramp(t, 0.0, 1.0)
    return body(merge(torso(10 * u), spin(spun(t, 720.0, 1.5)), {"hull": turn(0.6 * u * wave(t, 0.1), move=(0, 0, 0))},
                      lantern(0, 2 * u)))


def spinning(t: float) -> dict:
    """1 s looped: the bit at speed under a leaning torso, the hull shaking."""
    return body(merge(torso(10), spin(720.0 * t), {"hull": turn(0.5 * wave(t, 0.1), move=(0, 0.2 * wave(t, 0.05), 0))},
                      lantern(0, 2)))


def charge(t: float) -> dict:
    """1 s looped: treads at speed, skirts flared back 15, the bit spinning, the body thrown forward."""
    return body(merge(torso(14), spin(720.0 * t), wheels(2 * SPEED * t), skirts(15),
                      {"hull": turn(1.5 + 0.6 * wave(t, 0.1), move=(0, 0.4 * wave(t, 0.05), 0))}, lantern(0, 4)))


DIP = 35.0  # the undercut's swing down: the tip buries in the floor


def undercut(t: float) -> dict:
    """15 ticks: the drill swings down 35 and buries its tip, the body pitching over it."""
    u = ramp(t, 0.1, 0.55)
    bite = blip(t, 0.6, 0.05)
    return body(merge(torso(10 + 8 * u), spin(720.0 * t), {"drill_shaft": turn(DIP * u + 2 * bite)},
                      {"hull": turn(3 * u, move=(0, -bite, 0))}, lantern(0, 6 * u)))


def stall(t: float) -> dict:
    """10 ticks, then held: the buried bit lurches 2 px deeper and stops dead, the body tips 3 more, the hatch swings
    open on the gearbox and its gears turn (the gearbox stays open while the clip holds its last frame)."""
    lurch = ramp(t, 0.0, 0.12)
    open_ = ramp(t, 0.15, 0.45)
    slam = blip(t, 0.47, 0.04)
    a = 720.0 * 0.12 * smooth(t / 0.12) if t < 0.12 else 720.0 * 0.12
    return body(merge(torso(18 + 2 * lurch), spin(a), {"drill_shaft": turn(DIP + 4 * lurch, move=(0, -2 * lurch, -1 * lurch))},
                      {"hull": turn(3 + 3 * lurch - 0.6 * slam)}, {"hatch": turn(112 * open_ - 4 * slam)},
                      {"gear_a": turn(0, 0, 300 * t), "gear_b": turn(0, 0, -450 * t)}, lantern(0, 6, 1 - 0.2 * lurch)))


def tear_free(t: float) -> dict:
    """20 ticks: treads spin in place, skirts lift, the body rocks 4 px, the drill wrenches up out of the floor."""
    rock = 4 * math.sin(2 * math.pi * 3 * t) * (1 - ramp(t, 0.7, 1.0))
    up = ramp(t, 0.5, 0.85)
    shut = ramp(t, 0.6, 0.95)
    return body(merge(torso(20 - 20 * up), spin(720.0 * 0.12 + 200 * max(0.0, t - 0.5)),
                      {"drill_shaft": turn((DIP + 4) * (1 - up) - 6 * blip(t, 0.85, 0.06))},
                      {"hull": turn(6 * (1 - up) + 0.5 * rock, move=(0, abs(rock) * 0.5, 0))}, wheels(3 * SPEED * t),
                      skirts(12 * ramp(t, 0.0, 0.15) * (1 - ramp(t, 0.8, 1.0))), {"hatch": turn(112 * (1 - shut))},
                      {"gear_a": turn(0, 0, 300 * (0.5 + t)), "gear_b": turn(0, 0, -450 * (0.5 + t))}))


def tread_pivot(t: float) -> dict:
    """20 ticks of tell (both skirts clank up), then 10: the treads counter-rotate and the body yaws 90 (the game turns
    the entity; the clip shows the treads fighting it)."""
    lift = ramp(t, 0.0, 0.2) * (1 - ramp(t, 1.3, 1.5))
    turn_ = ramp(t, 1.0, 1.5)
    return body(merge(skirts(20 * lift), wheels(0, {"l": SPEED * 1.5 * turn_, "r": -SPEED * 1.5 * turn_}),
                      {"hull": turn(0, 6 * blip(t, 1.25, 0.15), -1.5 * blip(t, 0.1, 0.06), move=(0, 0.6 * blip(t, 0.12, 0.05), 0))},
                      torso(2 * lift, -8 * blip(t, 1.3, 0.2))))


def spoil_throw(t: float) -> dict:
    """20 ticks of tell (the hopper tips back with a clatter), then 10: it pitches its spoil."""
    tip = 15 * ramp(t, 0.0, 0.9) + 25 * ramp(t, 1.0, 1.12)
    back = 1 - ramp(t, 1.25, 1.5)
    throw = ramp(t, 1.0, 1.15)
    return body(merge({"hopper": turn(-tip * back)}, torso(-6 * ramp(t, 0.0, 0.9) * back - 4 * blip(t, 1.05, 0.06)),
                      {"spoil": turn(move=(0, 6 * throw * back, 4 * throw * back), scale=max(0.001, 1 - throw * back))},
                      {"hull": turn(-1.2 * blip(t, 1.05, 0.06))}))


# -- the censer -----------------------------------------------------------------------------------------------------

def arm_l(lift: float, out: float = 0.0, swing: float = 0.0, bend: float = 0.0) -> dict:
    """The censer arm raised ``lift`` degrees up from its rest, spun ``swing`` round its shoulder, its elbow bent
    ``bend`` more (a bent arm swings the hand slower, so the censer is not flung out along it)."""
    return {"arm_l": turn(-lift, swing, -out), "arm_l_fore": turn(-bend)}


LIFT = 100.0  # the censer arm overhead: it rests reaching forward, nearly level


def censer_raise(t: float) -> dict:
    """25 ticks: the left arm lifts overhead, the chain hangs straight, the slits brighten."""
    u = ramp(t, 0.0, 1.15)
    return body(merge(arm_l(LIFT * u, 20 * u, 0.0, 35 * math.sin(math.pi * min(1.0, t / 1.15))), torso(-4 * u, 0, 3 * u),
                      {"censer_slits": turn(scale=1 + 0.25 * u + 0.1 * u * wave(t, 0.15))}))


def sweep_dir(phi: float, droop: float) -> np.ndarray:
    """The world way a chain link points as the censer whirls at heading ``phi``, ``droop`` degrees below level."""
    d = math.radians(droop)
    return np.array([math.sin(phi) * math.cos(d), -math.sin(d), -math.cos(phi) * math.cos(d)])


def aim_down(parent_world: np.ndarray, rest_world_rot: np.ndarray, want: np.ndarray) -> list[float]:
    """The key rotation that turns a hanging bone (its rest down along -y) to point ``want`` in the world, its parent
    posed as ``parent_world`` (3x3) and its own rest turn ``rest_world_rot`` (3x3, relative to the parent)."""
    from anim import euler, turn as swing_to
    down = parent_world @ rest_world_rot @ np.array([0.0, -1.0, 0.0])
    m = swing_to(down / np.linalg.norm(down), want / np.linalg.norm(want))
    local = parent_world.T @ m @ parent_world @ rest_world_rot
    return list(euler(local[None])[0])


def censer_sweep(t: float) -> dict:
    """40 ticks: the raised arm circles once, the chain swung out nearly level, each link trailing 10 degrees."""
    from geo_preview import rot, transforms
    u = ramp(t, 0.0, 0.25) * (1 - ramp(t, 1.75, 2.0))
    phi = 2 * math.pi * smooth(min(1.0, t / 2.0))
    pose = body(merge(arm_l(LIFT, 20, math.degrees(phi)), torso(-4, -10 * math.sin(phi), 3)))
    rests = {b["name"]: b for b in GEO["bones"]}
    for i in range(LINKS):
        name = f"chain_{i}"
        full = {k: (v if isinstance(v, dict) else {"rotation": v}) for k, v in pose.items()}
        at = transforms(GEO, full)
        parent = rests[name]["parent"]
        pw = at[parent][:3, :3]
        rest = rot(*rests[name].get("rotation", [0, 0, 0]))
        want = (1 - u) * np.array([0.0, -1.0, 0.0]) + u * sweep_dir(phi - math.radians(10 * (i + 1)), 18 - 2 * i)
        r = aim_down(pw, rest, want)
        base = rests[name].get("rotation", [0, 0, 0])
        pose[name] = turn(r[0] - base[0], r[1] - base[1], r[2] - base[2])
    pose["censer"] = turn(0, 0, 0)
    pose["censer_slits"] = turn(scale=1.3 + 0.1 * wave(t, 0.1))
    return pose


def plumb(pose: dict) -> dict:
    """``pose`` with the censer's chain keyed straight down from the hand (for the set pieces where the whole Abbot
    sinks or rises too fast for its pendulums: they would float and flip)."""
    from geo_preview import rot, transforms
    rests = {b["name"]: b for b in GEO["bones"]}
    full = {k: (v if isinstance(v, dict) else {"rotation": v}) for k, v in pose.items()}
    pw = transforms(GEO, full)[rests["chain_0"]["parent"]][:3, :3]
    base = rests["chain_0"].get("rotation", [0, 0, 0])
    r = aim_down(pw, rot(*base), np.array([0.0, -1.0, 0.0]))
    return merge(pose, {"chain_0": turn(r[0] - base[0], r[1] - base[1], r[2] - base[2])})


# -- set pieces -----------------------------------------------------------------------------------------------------

def descent(t: float) -> dict:
    """160 ticks: it points its drill straight down (intoning), bores, and sinks 9 blocks with the deck."""
    point_down = ramp(t, 0.3, 1.5)
    sink = ramp(t, 3.0, 7.5)
    return plumb(body(merge(torso(30 * point_down + 2 * wave(t, 0.4) * ramp(t, 1.5, 2.0)),
                      {"drill_shaft": turn(80 * point_down)}, spin(spun(max(0.0, t - 1.5), 900.0, 1.0)),
                      {"hull": turn(8 * point_down + 0.8 * wave(t, 0.1) * ramp(t, 2.0, 2.5)),
                       "chassis": turn(move=(0, -144 * sink, 0))},
                      lantern(25 * math.sin(2 * math.pi * t / 1.6) * ramp(t, 2.0, 2.5), 0, 1.2),
                      {"censer_slits": turn(scale=1.2)})))


def burrow(t: float) -> dict:
    """30 ticks: it sinks into the spoil to its lantern, the drill working the floor before it."""
    u = ramp(t, 0.0, 1.5)
    return plumb(body(merge(torso(14 * u), {"drill_shaft": turn(30 * u)}, spin(720.0 * t),
                      {"hull": turn(4 * u + 0.6 * wave(t, 0.1)), "chassis": turn(move=(0, -54 * u, 0))},
                      wheels(2 * SPEED * t))))


def surface(t: float) -> dict:
    """20 ticks: it rises drill-first out of the spoil, tipping back as it climbs out."""
    u = ramp(t, 0.0, 0.9)
    return plumb(body(merge(torso(-6 * (1 - u) + 4 * blip(t, 0.95, 0.06)), {"drill_shaft": turn(-40 * (1 - u))},
                      spin(720.0 * t), {"chassis": turn(-14 * (1 - u), move=(0, -54 * (1 - u), 0))},
                      wheels(2 * SPEED * t))))


def summon(t: float) -> dict:
    """100 ticks: it bores up through the lectern drill-first, settles on its treads, its lantern lights and it
    lifts the censer once, then lowers it."""
    up = ramp(t, 0.5, 2.0)
    settle = ramp(t, 1.7, 2.7)
    on = ramp(t, 2.5, 3.0) * (1 - 0.6 * blip(t, 2.7, 0.04))
    lift = ramp(t, 3.4, 4.0) * (1 - ramp(t, 4.4, 4.9))
    pose = merge(torso(-8 * (1 - settle) + 10 * blip(t, 4.2, 0.3)), {"drill_shaft": turn(-55 * (1 - settle))},
                 spin(spun(t, 720.0, 0.5) * (1 - ramp(t, 2.2, 3.0))),
                 {"chassis": turn(-20 * (1 - settle), move=(0, -60 * (1 - up), 0)),
                  "hull": turn(move=(0, 1.5 * blip(t, 2.3, 0.06), 0))},
                 lantern(0, 0, max(0.05, on)), arm_l(60 * lift), {"hood": turn(-6 * lift)})
    return plumb(body(pose))


def death(t: float) -> dict:
    """60 ticks: it stalls in the keel one last time; the bit winds down over 40, the lantern fades, the hatch falls
    open on the Abbot Core."""
    u = ramp(t, 0.0, 0.5)
    wind = 720.0 * (t - t * t / 4.0) if t < 2.0 else 720.0
    fall = ramp(t, 1.8, 2.1)
    return body(merge(torso(18 * u + 10 * ramp(t, 2.0, 2.8)), {"drill_shaft": turn((DIP + 6) * u)}, spin(wind),
                      {"hull": turn(6 * u - 1.5 * blip(t, 2.1, 0.05), 0, 2 * ramp(t, 1.5, 2.5))},
                      {"hatch": turn(150 * fall * fall)}, lantern(0, 10 * u, max(0.05, 1 - ramp(t, 1.0, 2.6))),
                      {"hood": turn(14 * ramp(t, 2.0, 2.8))}, arm_l(-10 * ramp(t, 2.0, 2.6))))


def clips(geo: dict) -> dict:
    GEO.clear()
    GEO.update(geo)
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, f, loop, **kw)
    return {
        "idle": s(4.0, idle, True), "roll": s(1.0, roll, True),
        "mark": s(1.0, mark, marks=[{"t": 0.3, "note": "the lantern holds on its mark"}]),
        "spin_up": s(1.5, spin_up), "spin": s(1.0, spinning, True), "charge": s(1.0, charge, True),
        "undercut": s(0.75, undercut, marks=[{"t": 0.6, "note": "the tip bites: the plume starts"}]),
        "stall": s(0.5, stall, "hold", marks=[{"t": 0.45, "note": "the gearbox is open"}]),
        "tear_free": s(1.0, tear_free, marks=[{"t": 0.85, "note": "the drill comes free: the rear push"}]),
        "tread_pivot": s(1.5, tread_pivot, marks=[{"t": 1.0, "note": "it turns: the flank throw"}]),
        "spoil_throw": s(1.5, spoil_throw, marks=[{"t": 1.0, "note": "the rocks leave"}]),
        "censer_raise": s(1.25, censer_raise), "censer_sweep": s(2.0, censer_sweep),
        "descent": s(8.0, descent, "hold", marks=[{"t": 3.0, "note": "the deck starts to go"}]),
        "burrow": s(1.5, burrow, "hold"), "surface": s(1.0, surface),
        "summon": s(5.0, summon), "death": s(3.0, death, "hold"),
    }


def hangs() -> dict:
    """Each chain link and the censer swing under gravity from the link above (the sweep keys them instead)."""
    # The first link may hang any way from the hand (it falls plumb from a raised arm); the rest bend 40 at most.
    keyed_here = ["censer_sweep", "descent", "burrow", "surface", "summon"]
    out = {f"chain_{i}": {"damping": 5.0, "limit": 175 if i == 0 else 40, "soften": 0.06, "except": keyed_here}
           for i in range(LINKS)}
    # The censer comes to rest on the floor; where the chain is keyed it rides its chain.
    out["censer"] = {"damping": 3.0, "limit": 40, "floor": 0.5, "soften": 0.06,
                     "except": keyed_here}
    return out


def springs() -> dict:
    return {"spoil": {"driver": "hopper", "stiffness": 120, "damping": 9, "gain": 0.03, "limit": 3, "axes": [1, 0, 1],
                      "except": ["spoil_throw"]},
            "hood": {"driver": "torso", "stiffness": 140, "damping": 10, "gain": 0.02, "limit": 3, "axes": [1, 0, 1],
                     "only": ["roll", "charge", "tear_free", "tread_pivot"]}}


def choreo(geo: dict) -> dict:
    return {"model": "drill_abbot", "fps": 20, "springs": springs(), "hangs": hangs(), "clips": clips(geo)}


# -- effects --------------------------------------------------------------------------------------------------------

DUST = "exile_frontier:drill_abbot/grit"
SPOIL = "exile_frontier:drill_abbot/clod"
PLATE = "exile_frontier:drill_abbot/grit"


def fx(t, particle=None, sound=None, **kw) -> dict:
    out = {"t": t}
    if particle:
        out["particle"] = particle
    if sound:
        out["sound"] = sound
    out.update(kw)
    return out


def effects() -> dict:
    # Model pixels from each bone's pivot, in its own frame.
    points = {"tip": {"bit": [0, 0, -34]}, "bit": {"bit": [0, 0, -6]}, "lantern": {"lantern": [0, 0, -4]},
              "gearbox": {"gearbox": [0, 0, 3]}, "hopper": {"hopper": [0, 12, -7]},
              "treads": {"tread_l": [0, -8, 0], "tread_r": [0, -8, 0]},
              "tread_ends": {"tread_l": [0, -8, -30], "tread_r": [0, -8, -30]},
              "rear": {"hull": [0, -12, 30]}, "skirts": {"skirt_l": [1, -14, 0], "skirt_r": [-1, -14, 0]},
              "censer": {"censer": [0, -11, 0]}, "hood": {"hood": [0, 16, 0]}}
    intone = lambda t, pitch=0.5, volume=2.0, note=None: fx(t, sound="minecraft:block.note_block.didgeridoo",
                                                            volume=volume, pitch=pitch, **({"note": note} if note else {}))
    whine = lambda t, pitch: fx(t, sound="minecraft:block.grindstone.use", volume=1.6, pitch=pitch)
    clips = {
        "idle": [fx([0.0, 3.5], "exile_frontier:drill_abbot/incense", every=0.5, **{"from": "censer"}, count=1, up=0.02),
                 fx(2.0, sound="minecraft:block.chain.step", volume=0.5, pitch=0.8)],
        "roll": [fx(0.0, sound="minecraft:entity.minecart.riding", volume=0.8, pitch=0.6, note="tread clatter"),
                 fx([0.0, 0.9], DUST, every=0.15, **{"from": "treads"}, count=2, ground=1, speed=0.05)],
        "mark": [intone(0.0, 0.5, 2.4, "one low chant note"),
                 fx(0.3, "exile_frontier:drill_abbot/glint", **{"from": "lantern"}, count=3, spread=0.05, speed=0.02)],
        "spin_up": [whine(0.0, 0.5), whine(0.5, 0.8), whine(1.0, 1.2),
                    fx([0.5, 1.5], "exile_frontier:drill_abbot/swarf", every=0.1, **{"from": "bit"}, count=2, speed=0.2, spread=0.4)],
        "spin": [whine(0.0, 1.3), whine(0.5, 1.3),
                 fx([0.0, 0.95], "exile_frontier:drill_abbot/swarf", every=0.1, **{"from": "bit"}, count=2, speed=0.2, spread=0.4)],
        "charge": [fx(0.0, sound="minecraft:entity.ravager.roar", volume=1.0, pitch=0.5, note="tread roar"), whine(0.0, 1.4),
                   fx([0.0, 0.95], DUST, every=0.05, **{"from": "treads"}, count=3, ground=1, speed=0.15, up=0.1),
                   fx([0.0, 0.95], "exile_frontier:drill_abbot/swarf", every=0.1, **{"from": "tip"}, count=2, speed=0.3)],
        "undercut": [whine(0.0, 1.2), fx(0.6, sound="minecraft:block.deepslate.break", volume=2.4, pitch=0.5, note="the tip bites"),
                     fx(0.6, DUST, **{"from": "tip"}, ground=1, ring=1.0, count=18, speed=0.25, up=0.15)],
        "stall": [fx(0.0, sound="minecraft:block.anvil.land", volume=2.0, pitch=0.5, note="it stops dead"),
                  fx(0.05, sound="minecraft:block.grindstone.use", volume=2.0, pitch=0.4),
                  fx(0.05, "exile_frontier:drill_abbot/plume", **{"from": "tip"}, count=10, spread=0.5, up=0.1),
                  fx(0.2, sound="minecraft:block.iron_trapdoor.open", volume=2.0, pitch=0.6, note="the hatch swings open"),
                  fx(0.45, sound="minecraft:block.iron_door.close", volume=1.6, pitch=0.5),
                  fx(0.3, "exile_frontier:drill_abbot/swarf", **{"from": "gearbox"}, count=10, spread=0.3, speed=0.1)],
        "tear_free": [fx(0.0, sound="minecraft:block.grindstone.use", volume=2.4, pitch=0.5, note="treads grinding, rising"),
                      fx(0.3, sound="minecraft:block.grindstone.use", volume=2.4, pitch=0.7),
                      fx(0.6, sound="minecraft:block.grindstone.use", volume=2.4, pitch=0.9),
                      fx([0.0, 0.8], DUST, every=0.05, **{"from": "treads"}, count=4, ground=1, speed=0.25, up=0.15),
                      fx(0.85, sound="minecraft:block.deepslate.break", volume=3.0, pitch=0.4, note="the drill rips free"),
                      fx(0.85, SPOIL, **{"from": "tip"}, count=24, spread=0.6, speed=0.3, up=0.3),
                      fx(0.85, "exile_frontier:drill_abbot/plume", **{"from": "rear"}, count=1)],
        "tread_pivot": [fx(0.0, sound="minecraft:block.iron_trapdoor.open", volume=2.0, pitch=0.5, note="skirts clank up"),
                        fx(0.08, sound="minecraft:block.iron_trapdoor.open", volume=2.0, pitch=0.55),
                        fx(1.0, sound="minecraft:block.grindstone.use", volume=2.0, pitch=0.6, note="a tread squeal"),
                        fx(1.05, DUST, **{"from": "treads"}, ground=1, ring=2.0, count=24, speed=0.3, up=0.1),
                        fx(1.4, sound="minecraft:block.iron_trapdoor.close", volume=2.0, pitch=0.5)],
        "spoil_throw": [fx(0.0, sound="minecraft:block.gravel.break", volume=2.0, pitch=0.6, note="rocks clatter in the hopper"),
                        fx(0.5, sound="minecraft:block.gravel.break", volume=2.0, pitch=0.55),
                        fx([0.0, 0.9], SPOIL, every=0.2, **{"from": "hopper"}, count=2, up=0.05),
                        fx(1.05, sound="minecraft:entity.iron_golem.attack", volume=2.0, pitch=0.5, note="the throw"),
                        fx(1.05, SPOIL, **{"from": "hopper"}, count=30, spread=0.6, speed=0.5, up=0.6)],
        "censer_raise": [fx(0.0, sound="minecraft:block.chain.place", volume=2.0, pitch=0.6, note="a chain rattle"),
                         fx(0.2, sound="minecraft:block.chain.step", volume=2.0, pitch=0.7),
                         fx(0.0, sound="minecraft:block.fire.extinguish", volume=1.4, pitch=0.5, note="a rising hiss"),
                         fx(0.6, sound="minecraft:block.fire.extinguish", volume=1.8, pitch=0.8),
                         fx([0.0, 1.2], "exile_frontier:drill_abbot/incense", every=0.1, **{"from": "censer"}, count=2, up=0.05),
                         fx([0.6, 1.2], "exile_frontier:drill_abbot/ember", every=0.1, **{"from": "censer"}, count=1, speed=0.02)],
        "censer_sweep": [fx(q * 0.5, sound="minecraft:entity.player.attack.sweep", volume=2.4, pitch=0.5,
                            **({"note": "a heavy whoosh each quarter turn"} if q == 0 else {})) for q in range(4)]
                        + [fx([0.0, 2.0], "exile_frontier:drill_abbot/ember", every=0.05, **{"from": "censer"}, count=2, speed=0.03),
                           fx([0.0, 2.0], "exile_frontier:drill_abbot/plume", every=0.1, **{"from": "censer"}, count=1, speed=0.02),
                           fx([0.0, 2.0], DUST, every=0.1, **{"from": "censer"}, count=2, speed=0.1)],
        "descent": [intone(0.3, 0.5, 3.0, "one long chant note"), intone(1.5, 0.5, 3.0), intone(2.7, 0.47, 3.0),
                    whine(1.5, 0.6), whine(2.2, 1.0), whine(3.0, 1.3),
                    fx(3.0, sound="minecraft:block.deepslate.break", volume=3.0, pitch=0.4),
                    fx([3.0, 7.5], PLATE, every=0.2, **{"from": "treads"}, count=6, spread=2.0, speed=0.2),
                    fx([1.5, 7.5], DUST, every=0.1, **{"from": "tip"}, count=4, spread=0.5, speed=0.3, up=0.2),
                    fx(7.6, sound="minecraft:item.mace.smash_ground_heavy", volume=3.0, pitch=0.5, note="it lands drill-first")],
        "burrow": [whine(0.0, 1.1), fx([0.0, 1.5], SPOIL, every=0.05, **{"from": "treads"}, count=4, spread=0.6, speed=0.2, up=0.2),
                   fx(0.0, sound="minecraft:block.gravel.break", volume=2.0, pitch=0.5)],
        "surface": [whine(0.0, 1.1), fx(0.0, sound="minecraft:block.deepslate.break", volume=2.4, pitch=0.5),
                    fx([0.0, 0.9], SPOIL, every=0.05, **{"from": "tip"}, count=4, spread=0.6, speed=0.3, up=0.3)],
        "summon": [fx(0.0, sound="minecraft:block.grindstone.use", volume=2.0, pitch=0.5, note="it bores up through the lectern"),
                   fx(0.5, sound="minecraft:block.deepslate.break", volume=3.0, pitch=0.5),
                   fx([0.5, 2.0], SPOIL, every=0.05, **{"from": "tip"}, count=4, spread=0.8, speed=0.3, up=0.3),
                   fx(2.3, sound="minecraft:entity.iron_golem.step", volume=2.0, pitch=0.5),
                   fx(2.3, DUST, **{"from": "treads"}, ground=1, ring=2.0, count=20, speed=0.2),
                   fx(2.6, sound="minecraft:block.beacon.activate", volume=1.6, pitch=0.7, note="the lantern lights"),
                   intone(3.2, 0.5, 3.0, "the chant"),
                   fx(3.5, sound="minecraft:block.chain.place", volume=1.6, pitch=0.6),
                   fx([3.5, 4.8], "exile_frontier:drill_abbot/incense", every=0.1, **{"from": "censer"}, count=2, up=0.05)],
        "death": [fx(0.0, sound="minecraft:block.anvil.land", volume=2.0, pitch=0.45, note="one last stall"),
                  whine(0.0, 1.0), whine(0.6, 0.7), whine(1.2, 0.5),
                  fx(1.8, sound="minecraft:block.iron_trapdoor.open", volume=2.0, pitch=0.5, note="the hatch falls open"),
                  fx(2.1, sound="minecraft:block.anvil.land", volume=1.4, pitch=0.6),
                  fx(2.1, "exile_frontier:drill_abbot/glint", **{"from": "gearbox"}, count=8, spread=0.2, speed=0.02),
                  fx([0.0, 2.6], "exile_frontier:drill_abbot/plume", every=0.2, **{"from": "gearbox"}, count=1, up=0.05)],
    }
    return {"_doc": "What each Drill Abbot clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx plays "
                    "it). The server keeps what lands: the dust stripe, the plume, the spoil heaps, the censer band, the "
                    "deck's falling plates. Written by drill_abbot_rig.py. Seconds; points are model pixels from each "
                    "bone's pivot.",
            "points": points, "clips": clips}


# -- the Lay-brother ------------------------------------------------------------------------------------------------

def lb_idle(t: float) -> dict:
    return {"lb_robe": turn(1.5 * wave(t, 2.0), 0, 1 * wave(t, 2.0, 1.0)), "lb_hood": turn(0, 6 * wave(t, 4.0), 0),
            "lb_eye": turn(scale=1 + 0.1 * wave(t, 1.0))}


def lb_walk(t: float) -> dict:
    """1 s: it rolls, rocking on its single roller, the drill bobbing."""
    return {"lb_roller": turn(-360 * t), "lb_robe": turn(4 + 2 * wave(t, 0.5), 0, 3 * wave(t, 1.0)),
            "lb_body": turn(move=(0, 0.3 * abs(wave(t, 0.5)), 0)), "lb_arm": turn(4 * wave(t, 0.5, 1.0))}


def lb_tamp(t: float) -> dict:
    """1 s looped: it pumps its hand drill down into the fill, the whole robe behind each stroke."""
    stroke = max(0.0, math.sin(2 * math.pi * t)) ** 2
    return {"lb_arm": turn(25 * stroke), "lb_robe": turn(6 + 8 * stroke), "lb_drill": turn(0, 0, 720 * t),
            "lb_hood": turn(5 * stroke)}


def lb_drill(t: float) -> dict:
    """15 ticks: the drill whirs up and jabs forward on the hit."""
    jab = ramp(t, 0.35, 0.45) * (1 - ramp(t, 0.5, 0.75))
    return {"lb_arm": turn(-20 * ramp(t, 0.0, 0.3) * (1 - jab) + 10 * jab, move=(0, 0, -3 * jab)),
            "lb_robe": turn(-4 * ramp(t, 0.0, 0.3) + 10 * jab), "lb_drill": turn(0, 0, spun(t, 1080.0, 0.3))}


def lb_death(t: float) -> dict:
    u = ramp(t, 0.0, 0.8)
    return {"lb_robe": turn(70 * u * u, 0, 10 * u), "lb_eye": turn(scale=max(0.01, 1 - ramp(t, 0.2, 0.9))),
            "lb_body": turn(move=(0, -1.5 * u, 0)), "lb_drill": turn(0, 0, 400 * t * (1 - t / 2))}


def lay_choreo(geo: dict) -> dict:
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, f, loop, **kw)
    return {"model": "lay_brother", "fps": 20, "springs": {
                "lb_hood": {"driver": "lb_robe", "stiffness": 140, "damping": 9, "gain": 0.04, "limit": 6, "axes": [1, 0, 1]}},
            "clips": {"idle": s(4.0, lb_idle, True), "walk": s(1.0, lb_walk, True), "tamp": s(1.0, lb_tamp, True),
                      "drill": s(0.75, lb_drill, marks=[{"t": 0.45, "note": "the hit"}]), "death": s(1.0, lb_death, "hold")}}


def lay_effects() -> dict:
    return {"_doc": "What each Lay-brother clip throws off (anim_fx.py bakes it in). Seconds; points are model pixels "
                    "from each bone's pivot.",
            "points": {"bit": {"lb_drill": [0, 0, -6]}, "eye": {"lb_eye": [0, 0, -1]}, "roller": {"lb_roller": [0, -2, 0]}},
            "clips": {"walk": [fx(0.0, sound="minecraft:entity.minecart.riding", volume=0.4, pitch=1.4)],
                      "tamp": [fx(0.25, sound="minecraft:block.gravel.place", volume=1.0, pitch=0.8, note="a tamp"),
                               fx(0.25, SPOIL, **{"from": "bit"}, ground=1, count=4, speed=0.1)],
                      "drill": [fx(0.0, sound="minecraft:block.grindstone.use", volume=1.0, pitch=1.6, note="the hand drill whirs"),
                                fx(0.45, "exile_frontier:drill_abbot/swarf", **{"from": "bit"}, count=4, speed=0.2)],
                      "death": [fx(0.0, sound="minecraft:block.chain.break", volume=1.0, pitch=1.2),
                                fx(0.8, SPOIL, **{"from": "roller"}, count=8, spread=0.3, speed=0.1)]}}
