#!/usr/bin/env python3
"""The Crane Foreman's clips and effects (written by ``crane_foreman_rig.py``; the plan's Animations table).

Ticks are the plan's (a clip is ticks / 20 seconds); ``marks`` are the server's timings on the clip's frames.
Signs (``geo_preview.rot``): a boom section's -x raises it (its front up), +x lowers it; +y swings a boom's front
toward -x; the slew's +y turns the upper works the same way; an outrigger's tube moves -y to telescope out (the
chassis then rises by as much; ``legs`` splits that reach between the ram and the tube); a bucket jaw opens with z +40 on the l (+x) side and -40 on the r.

The move controller's loops are ``idle`` and ``crawl`` (phase one), ``idle_tall`` and ``stride`` (phase two, standing
on the telescoped outriggers: the root up ``STAND``, every tube out as far); the action clips key only the booms,
heads, slew and mast, so they play over either stance. ``stand`` rises from the one to the other, ``death`` falls
from the tall stance. One ``limp_<head>`` clip a head, since a clip can't choose its bones.
"""
from __future__ import annotations

import math

from crane_foreman_rig import CABLE, CORNERS, HEADS
from geo_rig import blip, ramp, sampled, smooth, turn, wave
from geo_spine import layer

STEP = 0.05
STAND = 112.0  # how far phase two's tubes telescope out, and the chassis rises
RAM_OUT = 56.0  # how far an outrigger's ram runs out before its tube follows (crane_foreman_rig.RAM)
RAM_UP = 6.0  # how far it draws up past rest before its pad meets the tube
PAIRS = (("fl", "br"), ("fr", "bl"))


def boom(name: str, lift: float = 0.0, fold: float = 0.0, yaw: float = 0.0) -> dict:
    """A boom raised by ``lift`` (degrees up at the shoulder), its forearm folded by ``fold`` (down), swung ``yaw``."""
    return {f"boom_{name}_0": turn(-lift, yaw), f"boom_{name}_1": turn(fold)}


def stance(u: float) -> dict:
    """The chassis raised on its telescoped tubes: 0 squat, 1 standing."""
    out = {"root": turn(move=(0, STAND * u, 0))}
    out.update({f"outrigger_{c}_tube": turn(move=(0, -STAND * u, 0)) for c in CORNERS})
    return out


def lamp(yaw: float = 0.0, pitch: float = 0.0, glow: float = 1.0) -> dict:
    return {"head_foreman": turn(pitch, yaw), "foreman_lamp": turn(scale=glow)}


def jaws(u: float) -> dict:
    return {"bucket_jaw_l": turn(0, 0, 40 * u), "bucket_jaw_r": turn(0, 0, -40 * u)}


def cable(out: float) -> dict:
    """The hook's cable paid out by ``out`` px a link (negative reels it in)."""
    return {f"hook_cable_{i}": turn(move=(0, -out, 0)) for i in range(CABLE)}


def flame(s: float) -> dict:
    return {"torch_flame": turn(scale=[1, 1, s])}


def breathe(t: float, period: float) -> dict:
    out = {}
    for k, name in enumerate(HEADS):
        out.update(boom(name, 2.5 * wave(t, period, 1.3 * k), 2.0 * wave(t, period, 1.3 * k + 0.8)))
    return out


def gait(t: float, period: float, lift: float, swing: float, raise_: float = 8.0) -> dict:
    """Outriggers lifted and set down in diagonal pairs, crab-like: each pair steps in its half of the cycle. A step
    raises the beam ``raise_`` degrees and draws the leg up ``lift`` px (only standing: squat, the ram has no room)."""
    out = {}
    for k, pair in enumerate(PAIRS):
        u = ((t / period) - 0.5 * k) % 1.0
        up = math.sin(math.pi * min(1.0, u * 2)) if u < 0.5 else 0.0
        fwd = math.cos(2 * math.pi * u)
        for c in pair:
            sx, sz = CORNERS[c]
            out[f"outrigger_{c}"] = turn(-raise_ * up, swing * fwd * sx * sz)
            out[f"outrigger_{c}_jack"] = turn(raise_ * up)
            out[f"outrigger_{c}_tube"] = turn(move=(0, lift * up, 0))
    out["chassis"] = turn(1.2 * wave(t, period / 2), 0, 1.5 * wave(t, period, 0.5))
    return out


# -- stances and loops ----------------------------------------------------------------------------------------------

def idle(t):
    return layer(breathe(t, 3.0), lamp(38 * wave(t, 3.0), -6), jaws(0.08 + 0.06 * wave(t, 1.5)),
                 flame(1 + 0.25 * wave(t, 0.3)), {"slew": turn(0, 4 * wave(t, 3.0, 2.0))})


def crawl(t):
    return layer(gait(t, 2.0, 0, 9, 19), breathe(t, 2.0), lamp(14 * wave(t, 2.0), -4), flame(1 + 0.25 * wave(t, 0.3)))


def idle_tall(t):
    return layer(stance(1), idle(t), {"furnace_shutter_l": turn(0, 0, 80), "furnace_shutter_r": turn(0, 0, -80)})


def stride(t):
    return layer(stance(1), gait(t, 2.5, 34, 16), breathe(t, 2.5), lamp(18 * wave(t, 2.5), -10),
                 {"furnace_shutter_l": turn(0, 0, 80), "furnace_shutter_r": turn(0, 0, -80)})


# -- the four heads -------------------------------------------------------------------------------------------------

def bucket_scoop(t):
    wind, strike, lift = ramp(t, 0.05, 0.95), ramp(t, 1.0, 1.2) ** 1.5, ramp(t, 1.3, 1.5)
    b = boom("bucket", 36 * wind - 80 * strike + 44 * lift, 40 * wind - 84 * strike + 44 * lift, -14 * wind + 14 * strike)
    return layer(b, jaws(1.0 * wind * (1 - ramp(t, 1.15, 1.22)) + 0.1 * blip(t, 1.25, 0.04)),
                 lamp(-18 * wind, -12 * wind, 1 + 0.4 * blip(t, 0.2, 0.06)),
                 {"slew": turn(0, -14 * wind + 6 * strike), "mast": turn(-8 * wind + 14 * strike - 6 * lift)})


def torch_sweep(t):
    wind, sweep = ramp(t, 0.05, 1.0), ramp(t, 1.1, 1.55)
    b = boom("torch", 10 * wind - 18 * sweep, -30 * sweep, 45 * wind - 95 * sweep + 50 * ramp(t, 1.6, 1.75))
    return layer(b, flame(1 + 2.5 * wind * (1 - ramp(t, 1.6, 1.75)) + 1.5 * sweep * (1 - ramp(t, 1.6, 1.75))),
                 lamp(22 * wind - 40 * sweep, -8, 1 + 0.4 * blip(t, 0.2, 0.06)), {"slew": turn(0, 12 * wind - 24 * sweep)})


def hook_cast(t):
    wind, cast, back = ramp(t, 0.05, 0.95), ramp(t, 1.0, 1.15), ramp(t, 1.25, 1.5)
    b = boom("hook", 30 * wind - 62 * cast + 32 * back, 16 * wind - 60 * cast + 44 * back, 30 * wind - 30 * cast)
    return layer(b, cable(-4 * wind + 22 * cast * (1 - back)), lamp(16 * wind, -10, 1 + 0.4 * blip(t, 0.2, 0.06)))


def ball_swing(t):
    """The ball drawn back, then swung round the rear on its boom alone (the slew stays, so the other heads keep
    clear of the legs), the boom raised and reached out as it winds, so the ball crosses the rear outriggers above and
    outside their knees (#2160) and comes home past them before it sinks to rest."""
    wind, swing = ramp(t, 0.05, 1.05), ramp(t, 1.1, 1.45) ** 1.3
    high = ramp(t, 0.4, 1.1) * (1 - ramp(t, 1.6, 1.75))
    b = boom("ball", 18 * wind - 22 * swing + 15 * high, -10 * wind - 34 * swing - 30 * high,
             35 * ramp(t, 0.05, 0.65) - 155 * swing + 120 * ramp(t, 1.5, 1.68))
    return layer(b, lamp(-30 * wind + 50 * swing, -8, 1 + 0.4 * blip(t, 0.2, 0.06)))


def two_hand(t):
    """The lamp flashes twice and the bucket and torch draw back together, then cross in front (30 + 10 ticks)."""
    wind, strike = ramp(t, 0.1, 1.4), ramp(t, 1.5, 1.85)
    return layer(boom("bucket", 24 * wind - 50 * strike, 20 * wind - 60 * strike, -30 * wind + 48 * strike),
                 boom("torch", 24 * wind - 50 * strike, 20 * wind - 60 * strike, 30 * wind - 48 * strike),
                 jaws(wind * (1 - ramp(t, 1.8, 1.9))), flame(1 + 2 * wind),
                 lamp(0, -14 * wind, 1 + 0.6 * (blip(t, 0.3, 0.06) + blip(t, 0.7, 0.06))))


def knot_pose(t: float, u: float) -> dict:
    """Bucket and torch booms locked across each other in front, straining; the hoses swell bare."""
    shake = u * (2.0 * math.sin(47 * t) + 1.2 * math.sin(31 * t + 1))
    out = layer(boom("bucket", -26 * u, -60 * u, 2 * u + shake), boom("torch", -26 * u, -60 * u, -2 * u - shake),
                {"slew": turn(0, 0.8 * shake)}, {"chassis": turn(0.5 * shake, 0, 0.6 * shake)})
    for name in ("bucket", "torch"):
        out = layer(out, {f"hose_{name}": turn(move=(0, 3 * u, 0), scale=[1 + 0.35 * u] * 3),
                          f"ram_{name}_0": turn(move=(0, 0, 1.5 * u * math.sin(60 * t)))})
    return out


def knot(t):
    return layer(knot_pose(t, ramp(t, 0.0, 0.25)), lamp(0, -18, 1 + 0.3 * math.sin(25 * t)), jaws(0.6), flame(2.5))


def wrench(t):
    u = 1 - ramp(t, 0.0, 0.18)
    out = knot_pose(t, u)
    whip = blip(t, 0.3, 0.12) * (1 - ramp(t, 0.5, 0.8))
    return layer(out, boom("bucket", 30 * whip, 0, -50 * whip), boom("torch", 30 * whip, 0, 50 * whip), jaws(0.6 * u))


# head: how far its boom sags (down at the shoulder, unfolded at the elbow, swung) when its hoses split. The rear
# heads, ball and hook, sag only till what hangs from them rests on the ground between the rear legs, and slowly, so
# their chain and cable hang about plumb: dropped as far and fast as the front heads, they swung into a leg (#2160).
SAG = {"ball": (20, 22, 22), "hook": (20, 0, -8)}
# head: how far its boom swings in toward the rear's middle as the Foreman dies, before the hull keels over.
KEEL = {"ball": 35}


def limp(name: str):
    lift, fold, yaw = SAG.get(name, (62, 55, 14))

    def pose(t):
        drop = ramp(t, 0.1, 1.0) if name in SAG else ramp(t, 0.1, 0.6) ** 2
        drag = 3 * blip(t, 0.62, 0.06)
        return layer(boom(name, -lift * drop - drag, -fold * drop, yaw * drop),
                     lamp(0, 0, 1 + 0.5 * blip(t, 0.1, 0.05)))
    return pose


# -- phase two ------------------------------------------------------------------------------------------------------

def stand(t):
    splay = ramp(t, 0.2, 1.4)
    rise = sum(ramp(t, 1.6 + 0.8 * k, 2.2 + 0.8 * k) for k in range(4)) / 4  # four ratchets up
    out = layer(stance(rise), {f"outrigger_{c}": turn(0, 10 * splay * CORNERS[c][0] * CORNERS[c][1]) for c in CORNERS})
    shake = (1 - ramp(t, 4.8, 5.2)) * blip(t % 0.8, 0.6, 0.06) * 2.0
    flail = ramp(t, 1.5, 3.0) * (1 - ramp(t, 6.0, 7.5))
    for k, name in enumerate(HEADS):
        out = layer(out, boom(name, 30 * flail + 6 * math.sin(3 * t + k), -20 * flail, 12 * flail * math.sin(2 * t + k)))
    shut = ramp(t, 5.0, 5.6)
    return layer(out, {"chassis": turn(shake, 0, shake * 0.5), "furnace_shutter_l": turn(0, 0, 80 * shut),
                       "furnace_shutter_r": turn(0, 0, -80 * shut)},
                 lamp(0, -20 * flail, 1 + 0.6 * ramp(t, 5.0, 5.4) * (1 - ramp(t, 6.4, 7.0))))


def ram(t):
    wind, strike, back = ramp(t, 0.05, 1.45), ramp(t, 1.5, 1.85) ** 2, ramp(t, 2.1, 2.9)
    lean = -28 * wind * (1 - strike) + 120 * strike * (1 - back)
    return layer({"mast": turn(lean, 0, 0, move=(0, -6 * strike * (1 - back), 0)), "slew": turn(-4 * strike * (1 - back))},
                 lamp(0, 30 * strike * (1 - back), 1 + 0.6 * wind * (1 - strike)),
                 {f"boom_{n}_0": turn(-14 * wind * (1 - back)) for n in HEADS})


def girder_drop(t):
    lift, swing, drop = ramp(t, 0.05, 0.6), ramp(t, 0.6, 1.2), ramp(t, 1.2, 1.3)
    b = boom("hook", 40 * lift - 10 * swing, -20 * lift, -60 * swing)
    return layer(b, cable(-6 * lift + 26 * drop * (1 - ramp(t, 1.5, 1.7))), {"slew": turn(0, 30 * swing)},
                 lamp(30 * swing, -12, 1 + 0.5 * blip(t, 1.2, 0.05)))


def slew(t):
    out_ = ramp(t, 0.1, 1.4) * (1 - ramp(t, 3.3, 3.5))
    spin = 360 * smooth(ramp(t, 1.5, 3.4))
    pose = {"slew": turn(0, spin)}
    for name in HEADS:
        pose = layer(pose, boom(name, -26 * out_, -64 * out_))
    return layer(pose, lamp(0, -10, 1 + 0.4 * out_), flame(1 + 2 * out_), jaws(out_))


def summon(t):
    unfold = [ramp(t, 0.4 + 0.25 * k, 1.4 + 0.25 * k) for k in range(4)]
    out = {}
    for k, c in enumerate(CORNERS):
        sx, sz = CORNERS[c]
        u = unfold[k]
        out[f"outrigger_{c}"] = turn(30 * (1 - u), -45 * (1 - u) * sx * sz)
        out[f"outrigger_{c}_jack"] = turn(-30 * (1 - u))
        out[f"outrigger_{c}_tube"] = turn(move=(0, RAM_UP * (1 - u), 0))
    out = layer(out, {"root": turn(move=(0, -30 * (1 - ramp(t, 0.6, 2.0)), 0))})
    for k, name in enumerate(HEADS):
        u = ramp(t, 2.0 + 0.4 * k, 2.6 + 0.4 * k)
        out = layer(out, boom(name, -70 * (1 - u) + 8 * blip(t, 2.6 + 0.4 * k, 0.08), 60 * (1 - u)))
    mast = 1 - ramp(t, 3.6, 4.2)
    return layer(out, {"mast": turn(move=(0, -70 * mast, 0))}, lamp(0, 0, 0.01 + ramp(t, 4.2, 4.35)),
                 flame(0.01 + ramp(t, 4.4, 4.5)), jaws(0.8 * blip(t, 3.2, 0.2)))


def death(t):
    fall = [ramp(t, 0.5 + 0.35 * k, 0.9 + 0.35 * k) for k in range(4)]
    out = stance(1 - 0.85 * smooth(min(1.0, sum(fall) / 4 * 1.2)))
    for k, c in enumerate(("fr", "br", "fl", "bl")):
        out = layer(out, {f"outrigger_{c}_tube": turn(move=(0, 20 * fall[k], 0))})
    topple = ramp(t, 1.4, 2.6)
    out = layer(out, {"chassis": turn(4 * topple, 0, -16 * topple), "root": turn(move=(0, -8 * topple, 0))})
    for k, name in enumerate(HEADS):
        d = ramp(t, 2.2 + 0.3 * k, 2.8 + 0.3 * k)
        if name in KEEL:  # swung in between the rear legs before the hull keels over onto them, then sags (#2160)
            lift, fold, _ = SAG[name]
            out = layer(out, boom(name, -lift * d, -fold * d, KEEL[name] * ramp(t, 0.6, 1.6)))
            continue
        out = layer(out, boom(name, -64 * d, -50 * d, 10 * d * (k - 1.5)))
    return layer(out, {"mast": turn(12 * ramp(t, 2.0, 3.2), 0, -20 * ramp(t, 2.0, 3.2))},
                 lamp(0, 30 * ramp(t, 3.0, 3.6), 1 - 0.95 * ramp(t, 5.2, 5.8)), flame(1 - 0.99 * ramp(t, 2.4, 2.6)))


# -- Fed to the Worm (docs/bosses/25-concord-engine.md § Finisher, #3459) ---------------------------------------------
# Coupled on the worm's collar, the crane lends the Concord its hook: ``BossFinisher.lend`` plays these on the beats
# the Concord's own finisher cues (``ConcordFinisher``: the seize's grip 12 ticks in, the kill's 30). The slew brings
# the hook, which rests aft, round to the bow where the worm's head is, and takes it home again after the kill or a
# break, so the clip the controller falls back to never snaps it round.

FED_SLEW = 180.0  # the hook's shoulder is aft; half a turn brings it over the bow
TUCK = (-26.0, -64.0)  # a boom's lift and fold drawn in to slew, as ``slew`` draws them, so no head swings into a leg
HOLD = (30.0, 14.0, -2.0)  # the hook's lift, fold and cable through the hold: the held player lifted clear


def fed(hook: tuple[float, float, float], slew: float, tuck: float, look: float) -> dict:
    """The hook at ``hook`` (lift, fold, cable), the works slewed ``slew`` of the half turn, the other heads drawn in
    by ``tuck``."""
    pose = layer({"slew": turn(0, FED_SLEW * slew)}, boom("hook", hook[0], hook[1]), cable(hook[2]), lamp(0, look))
    for name in HEADS:
        if name != "hook":
            pose = layer(pose, boom(name, TUCK[0] * tuck, TUCK[1] * tuck))
    return pose


def towards(a: tuple, b: tuple, u: float) -> tuple:
    return tuple(x + (y - x) * u for x, y in zip(a, b))


TUCKED = (TUCK[0], TUCK[1], 0.0)
REACH = (24.0, 10.0, -2.0)  # the hook reached out over the marked player


def shared_mark(t):
    """The heads draw in (0.35), the works slew the hook round over the bow (0.95) and it reaches out over the marked
    player (1.25), the others still drawn in."""
    tuck, spin, out = ramp(t, 0.0, 0.35), ramp(t, 0.3, 0.95), ramp(t, 0.95, 1.25)
    return fed(towards(towards((0.0, 0.0, 0.0), TUCKED, tuck), REACH, out), spin, tuck, -14 * out)


def shared_seize(t):
    """The hook drops on its cable (0.35) and reels in, lifting the held player clear of the yard (0.6, the grip)."""
    drop, up = ramp(t, 0.0, 0.35), ramp(t, 0.35, 0.6)
    low = (REACH[0] - 26, REACH[1] - 24, 22.0)
    return fed(towards(towards(REACH, low, drop), HOLD, up), 1.0, 1.0, -14 - 6 * drop)


def shared_kill(t):
    """It swings the held player out over the worm's head and pays them down into the jaws (1.5, the kill), shudders
    as the jaws shut on the cable, draws in and slews home (2.7), and lets its heads down again."""
    over, down = ramp(t, 0.0, 0.8), ramp(t, 0.8, 1.5)
    tuck_in, home, untuck = ramp(t, 1.65, 2.0), ramp(t, 2.0, 2.7), ramp(t, 2.7, 3.0)
    swung = (HOLD[0] - 22 * over - 16 * down, HOLD[1] + 22 * over, HOLD[2] + 4 * over + 20 * down - 3 * blip(t, 1.55, 0.05))
    hook = towards(towards(swung, TUCKED, tuck_in), (0.0, 0.0, 0.0), untuck)
    return layer(fed(hook, 1 - home, 1 - untuck, (-20 - 14 * down) * (1 - tuck_in)),
                 {"mast": turn(4 * blip(t, 1.55, 0.06))})


def shared_break(t):
    """A coupling springs: the hook jerks up and lets go (0.1), the mast rocks, it draws in, slews home (1.1) and lets
    its heads down again."""
    jolt, tuck_in, home, untuck = ramp(t, 0.0, 0.1), ramp(t, 0.2, 0.45), ramp(t, 0.45, 1.1), ramp(t, 1.1, 1.5)
    jerked = (HOLD[0] + 14 * jolt, HOLD[1] - 8 * jolt, HOLD[2] - 1 * jolt)
    hook = towards(towards(jerked, TUCKED, tuck_in), (0.0, 0.0, 0.0), untuck)
    return layer(fed(hook, 1 - home, 1 - untuck, -20 * (1 - tuck_in)),
                 {"mast": turn(-6 * blip(t, 0.15, 0.08) + 3 * blip(t, 0.4, 0.1))})

CLIPS = {"idle": (3.0, True, idle), "crawl": (2.0, True, crawl), "idle_tall": (3.0, True, idle_tall),
         "stride": (2.5, True, stride), "bucket_scoop": (1.5, False, bucket_scoop),
         "torch_sweep": (1.75, False, torch_sweep), "hook_cast": (1.5, False, hook_cast),
         "ball_swing": (1.75, False, ball_swing), "two_hand": (2.0, False, two_hand), "knot": (3.5, "hold", knot),
         "wrench": (0.8, False, wrench), "stand": (8.0, False, stand), "ram": (3.0, False, ram),
         "girder_drop": (1.7, False, girder_drop), "slew": (3.5, False, slew), "summon": (5.0, False, summon),
         "death": (6.0, "hold", death)}
CLIPS.update({f"limp_{n}": (1.5, "hold", limp(n)) for n in HEADS})
CLIPS.update({"shared_mark": (1.25, "hold", shared_mark), "shared_seize": (0.6, "hold", shared_seize),
              "shared_kill": (3.0, False, shared_kill), "shared_break": (1.5, False, shared_break)})
MARKS = {"bucket_scoop": [(1.2, "the bucket bites: a hole and a heap")], "torch_sweep": [(1.1, "the sweep's arc"),
                                                                                         (1.55, "it ends")],
         "hook_cast": [(1.15, "the hook lands")], "ball_swing": [(1.45, "the ball passes")],
         "two_hand": [(1.85, "both strike: paths that cross knot")], "knot": [(0.25, "knotted: hoses x3")],
         "wrench": [(0.18, "torn apart")], "stand": [(5.0, "the belly furnace opens: x2"), (8.0, "phase two")],
         "ram": [(1.85, "the helm lands")], "girder_drop": [(1.2, "the girder falls")],
         "slew": [(1.5, "the turn begins"), (3.4, "a full turn")], "summon": [(5.0, "awake")],
         "shared_seize": [(0.6, "the grip: the held player lifted")], "shared_kill": [(1.5, "into the jaws: the kill")]}


def legs(pose: dict) -> dict:
    """The clips key each outrigger's whole reach on its ``_tube`` (-y out); this splits it between its two stages,
    the ram running out (or drawn up into the tube, ``RAM_UP`` at most) first and the tube following past ``RAM_OUT``,
    so neither leaves the one above it."""
    pose = dict(pose)
    for c in CORNERS:
        v = pose.get(f"outrigger_{c}_tube")
        if not v or "position" not in v:
            continue
        x, y, z = v["position"]
        ram = min(max(y, -RAM_OUT), RAM_UP)
        pose[f"outrigger_{c}_tube"] = {**v, "position": [x, round(y - ram, 3), z]}
        pose[f"outrigger_{c}_ram"] = {"rotation": [0, 0, 0], "position": [0, round(ram, 3), 0]}
    return pose


def clips(geo: dict) -> dict:
    out = {}
    for name, (length, loop, pose) in CLIPS.items():
        clip = sampled(length, STEP, lambda t, p=pose: legs(p(t)), loop=loop)
        if name in MARKS:
            clip["marks"] = [{"t": t, "note": note} for t, note in MARKS[name]]
        if name in ("idle", "crawl", "summon"):
            clip["ground"] = {"on": [f"outrigger_{c}_pad" for c in CORNERS]}
        out[name] = clip
    return out


def choreo(geo: dict) -> dict:
    return {"model": "crane_foreman", "fps": 20,
            "hangs": {"ball_chain": {"damping": 0.7, "limit": 75, "floor": 1.0, "soften": 0.1},
                      "hook_cable_0": {"damping": 1.0, "limit": 40, "floor": 1.0, "grip": 40}},
            "steady": {"head_bucket": {"weight": [1, 0, 1], "to": "slew"}},
            "springs": {"foreman_whistle": {"driver": "mast", "stiffness": 90, "damping": 6, "gain": 0.12, "limit": 14,
                                            "axes": [1, 0, 1]}},
            "clips": clips(geo)}


# -- effects --------------------------------------------------------------------------------------------------------

P = "exile_frontier:crane_foreman/"


def fx(t, particle=None, sound=None, **kw) -> dict:
    out = {"t": t}
    if particle:
        out["particle"] = P + particle
    if sound:
        out["sound"] = "minecraft:" + sound
    out.update(kw)
    return out


def effects() -> dict:
    points = {
        "pads": {f"outrigger_{c}_pad": [0, -4, 0] for c in CORNERS},
        "lamp": {"foreman_lamp": [0, 0, -2]}, "whistle": {"foreman_whistle": [0, 18, 0]},
        "flame": {"torch_flame": [0, 0, -3]}, "bucket": {"head_bucket": [0, -66, 0]},
        "hook": {"hook": [0, -40, 20]}, "ball": {"ball": [0, -26, 0]}, "furnace": {"furnace": [0, -6, 0]},
        "deck": {"chassis": [x, 0, z] for x in (-40, 40) for z in (-50, 50)},
    }
    for n in HEADS:
        points[f"elbow_{n}"] = {f"hose_{n}": [0, 20, 0]}
        points[f"ram_{n}"] = {f"ram_{n}_0": [0, -15, -40]}
    hiss = lambda t, n: [fx(t, sound="block.fire.extinguish", volume=1.2, pitch=0.6, note="the rams hiss"),
                         fx(t, "steam", **{"from": f"ram_{n}"}, count=4, speed=0.08, up=0.04)]
    step = lambda t: [fx(t, "sand", **{"from": "pads"}, count=3, spread=0.5, speed=0.1, up=0.05),
                      fx(t, sound="block.sand.step", volume=1.2, pitch=0.6)]
    clips = {
        "idle": [fx(0.8, sound="block.piston.contract", volume=0.6, pitch=0.6, note="a ram breathes")]
        + [fx([0.0, 2.9], "flame", every=0.3, **{"from": "flame"}, count=1, speed=0.01)],
        "crawl": step(0.5) + step(1.5) + [fx(0.0, sound="block.piston.extend", volume=1.0, pitch=0.6)],
        "idle_tall": [fx([0.0, 2.9], "flame", every=0.3, **{"from": "flame"}, count=1, speed=0.01),
                      fx([0.0, 2.8], "furnace_glow", every=0.4, **{"from": "furnace"}, count=1, up=-0.02)],
        "stride": step(0.62) + step(1.87) + [fx(0.0, sound="block.anvil.step", volume=1.6, pitch=0.5)],
        "bucket_scoop": hiss(0.1, "bucket") + [fx(0.1, sound="block.iron_trapdoor.open", volume=1.8, pitch=0.6),
                                               fx(1.2, sound="block.gravel.break", volume=2.4, pitch=0.5, note="the bite"),
                                               fx(1.2, "sand", **{"from": "bucket"}, count=24, speed=0.3, spread=0.8),
                                               fx([1.3, 1.5], "sand", every=0.05, **{"from": "bucket"}, count=3, up=-0.1)],
        "torch_sweep": hiss(0.1, "torch") + [fx(0.2, sound="item.firecharge.use", volume=2.0, pitch=0.6),
                                             fx([0.5, 1.6], "flame", every=0.05, **{"from": "flame"}, count=3, speed=0.3,
                                                dir=[0, 0, -1]),
                                             fx([1.1, 1.6], "scorch", every=0.1, **{"from": "flame"}, ground=1, count=2),
                                             fx(1.1, sound="entity.blaze.shoot", volume=2.0, pitch=0.5)],
        "hook_cast": hiss(0.1, "hook") + [fx(1.0, sound="block.chain.break", volume=1.8, pitch=0.8, note="the cable runs"),
                                          fx(1.15, sound="block.anvil.land", volume=1.6, pitch=0.7),
                                          fx(1.15, "spark", **{"from": "hook"}, count=8, speed=0.3)],
        "ball_swing": hiss(0.1, "ball") + [fx([0.3, 1.0], sound="block.chain.step", every=0.25, volume=1.4, pitch=0.6),
                                           fx(1.3, sound="entity.player.attack.sweep", volume=2.4, pitch=0.4),
                                           fx(1.45, sound="entity.iron_golem.attack", volume=2.0, pitch=0.5)],
        "two_hand": [fx(0.3, sound="block.note_block.bell", volume=2.0, pitch=0.5, note="the lamp flashes"),
                     fx(0.7, sound="block.note_block.bell", volume=2.0, pitch=0.5)] + hiss(0.9, "bucket")
        + hiss(0.9, "torch") + [fx(1.85, sound="block.anvil.land", volume=2.0, pitch=0.6)],
        "knot": [fx(0.2, sound="block.anvil.place", volume=2.4, pitch=0.5, note="the booms lock"),
                 fx([0.2, 3.4], "spark", every=0.15, **{"from": "elbow_bucket"}, count=2, speed=0.25),
                 fx([0.2, 3.4], "hose_spit", every=0.2, **{"from": "elbow_torch"}, count=2, speed=0.2),
                 fx([0.2, 3.4], "oil", every=0.3, **{"from": "elbow_bucket"}, count=1, speed=0.15),
                 fx([0.4, 3.2], sound="block.grindstone.use", every=0.6, volume=1.8, pitch=0.5)],
        "wrench": [fx(0.05, sound="entity.iron_golem.damage", volume=2.4, pitch=0.5, note="the shriek"),
                   fx(0.05, "spark", **{"from": "elbow_bucket"}, count=14, speed=0.45),
                   fx(0.1, "oil", **{"from": "elbow_torch"}, count=8, speed=0.3)],
        "stand": [fx(0.2 + 0.8 * k, sound="block.piston.extend", volume=2.4, pitch=0.5 + 0.05 * k) for k in range(5)]
        + [fx(1.6 + 0.8 * k, "steam", **{"from": "pads"}, count=4, speed=0.1, up=0.05) for k in range(4)]
        + [fx(5.0, sound="block.iron_door.open", volume=2.4, pitch=0.5, note="the furnace opens"),
           fx(5.1, "furnace_glow", **{"from": "furnace"}, count=12, speed=0.1, up=-0.05),
           fx(6.0, sound="block.note_block.didgeridoo", volume=3.0, pitch=0.5, note="the whistle: standing order"),
           fx(6.0, "steam", **{"from": "whistle"}, count=14, speed=0.15, up=0.1)],
        "ram": [fx(0.2, sound="block.piston.contract", volume=2.0, pitch=0.5), fx(1.5, sound="block.piston.extend", volume=2.4, pitch=0.4),
                fx(1.85, sound="item.mace.smash_ground_heavy", volume=2.6, pitch=0.5, note="the helm lands"),
                fx(1.85, "sand", **{"from": "lamp"}, ground=1, ring=3.0, count=30, speed=0.3)],
        "girder_drop": hiss(0.05, "hook") + [fx(0.6, sound="block.chain.step", volume=1.6, pitch=0.6),
                                             fx(1.2, sound="block.chain.break", volume=2.0, pitch=0.7, note="let go")],
        "slew": [fx(0.1, sound="block.grindstone.use", volume=2.4, pitch=0.5),
                 fx([1.5, 3.4], sound="entity.minecart.riding", every=0.6, volume=1.6, pitch=0.5),
                 fx([1.5, 3.4], "spark", every=0.15, **{"from": "deck"}, count=1, speed=0.2)],
        "summon": [fx(0.4 + 0.25 * k, sound="block.piston.extend", volume=1.8, pitch=0.6) for k in range(4)]
        + [fx(0.5 + 0.25 * k, "sand", **{"from": "pads"}, count=4, speed=0.15) for k in range(4)]
        + [fx(2.0 + 0.4 * k, sound="block.piston.contract", volume=1.6, pitch=0.7) for k in range(4)]
        + [fx(4.2, sound="block.beacon.activate", volume=2.0, pitch=0.6, note="the lamp lights"),
           fx(4.4, sound="block.note_block.didgeridoo", volume=3.0, pitch=0.6, note="the whistle"),
           fx(4.4, "steam", **{"from": "whistle"}, count=12, speed=0.15, up=0.1)],
        "death": [fx(0.5 + 0.35 * k, sound="block.chain.break", volume=2.0, pitch=0.6) for k in range(4)]
        + [fx(1.4, sound="entity.iron_golem.death", volume=2.6, pitch=0.5),
           fx(2.6, sound="item.mace.smash_ground_heavy", volume=2.6, pitch=0.5),
           fx(2.6, "sand", **{"from": "deck"}, ground=1, ring=4.0, count=40, speed=0.3),
           fx([2.6, 5.6], "oil", every=0.4, **{"from": "elbow_ball"}, count=1, up=-0.05),
           fx([2.6, 5.6], "steam", every=0.5, **{"from": "deck"}, count=2, up=0.05),
           fx(5.8, sound="block.beacon.deactivate", volume=2.0, pitch=0.6, note="the lamp goes out")],
    }
    for n in HEADS:
        clips[f"limp_{n}"] = [fx(0.1, sound="entity.iron_golem.damage", volume=2.0, pitch=0.6, note="the hoses split"),
                              fx([0.1, 1.4], "hose_spit", every=0.1, **{"from": f"elbow_{n}"}, count=2, speed=0.3),
                              fx([0.1, 1.4], "oil", every=0.2, **{"from": f"elbow_{n}"}, count=1, up=-0.05),
                              fx(0.62, sound="block.anvil.land", volume=1.8, pitch=0.6)]
    return {"_doc": "What each Crane Foreman clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx "
                    "plays it). The server keeps what lands: each head's strike and chalk, the knot, the girder. "
                    "Written by crane_foreman_rig.py. Seconds; points are model pixels from each bone's pivot.",
            "points": points, "clips": clips}
