#!/usr/bin/env python3
"""The Concord Engine's clips, hangs, springs and effects (written by ``concord_engine_rig.py``; the plan's Animations
table, docs/bosses/25-concord-engine.md).

Most of every clip is the three engines' own moves, renamed under their prefixes (``renamed``): the Walker's ``stand``
plants its feet under whatever its hull does, the Abbot's ``body`` keeps its right hand on the drill, the Loom's
``misread`` jams its needles. What is new is the coupling itself: the hoists, the collar, the kingpin and the clamps,
the three couplings sprung and relocked, and the set pieces that put the three together and take them apart.

Signs as the engines' own (``geo_preview.rot``): +x tips a bone's front down, +z lowers its +x side. The abbot group
and the hoists are placed by world targets (``seat``), so the Abbot rests on the floor whatever the Walker's hull does.
"""
from __future__ import annotations

import math

import numpy as np

import cannon_walker_moves as wm
import drill_abbot_moves as am
import drill_abbot_rig
import siege_loom_moves as lm
from cannon_walker_rig import CLEARANCE, HULL_Y, LEGS
from concord_engine_rig import HOISTS, SEAT, SINK
from geo_rig import blip, merge, ramp, renamed, sampled, smooth, turn, wave

STEP = 0.05
GEO: dict = {}  # the composed geometry (``plumb``)
KNOWN: set[str] = set()
OFF = 0.001  # a dark glow's scale
CARRY = (45.0, 10.0)  # the censer arm's lift and spread while coupled: the censer hangs clear of the front-left thigh
FRONT = -95.0  # where the Abbot sits on the floor before it is hoisted on and after it rolls off (z)
HOOK = 61.0  # the hoists' hooks above the Abbot's chassis (on its mantle)
JACQUARD_TOP = 190.0  # the jacquard's top at rest, where the hoists hook it
UP = 230.0
RUN_IN = 80.0  # how far the barrel runs in through its cradle (out the hull's rear) while the Abbot boards or leaves  # how far up the gantry draws the jacquard and the hoists, out of the fight
# The lance: the drill's swing, the hull's drop (the kingpin's head just meets the floor) and its nose-down tilt.
LANCE_DIP, LANCE_LOW, LANCE_PITCH = 60.0, -50.0, 24.0
COUPLINGS = {"collar": ["a_collar_glow"], "kingpin": ["w_kingpin_glow"], "clamps": ["l_clamp_l_glow", "l_clamp_r_glow"]}
LIGHTS = [g for gs in COUPLINGS.values() for g in gs] + ["heart"]


# -- names ----------------------------------------------------------------------------------------------------------

def W(pose: dict) -> dict:
    return renamed(pose, "w_", KNOWN)


def L(pose: dict) -> dict:
    """A Loom pose on the Concord: its shuttle boxes are the sponsons on the other side (``concord_engine_rig``)."""
    names = {}
    for other, side in (("r", "l"), ("l", "r")):
        names.update({f"shuttle_box_{other}": f"sponson_{side}", f"shuttle_lid_{other}": f"sponson_{side}_lid"})
    return renamed({names.get(k, k): v for k, v in pose.items()}, "l_", KNOWN)


def abbot(pose: dict | None = None, carry: float = 1.0) -> dict:
    """An Abbot pose in its own names, its right hand kept on the grip and its censer carried, renamed."""
    lift, out = CARRY
    return renamed(am.body(merge(am.arm_l(lift * carry, out * carry), pose or {})), "a_", KNOWN)


def lights(s: float, names=None) -> dict:
    return {g: turn(scale=max(OFF, s)) for g in (names or LIGHTS)}


def flicker(t: float, at: float) -> float:
    """A glow coming on at ``at``: two stutters, then steady."""
    return ramp(t, at, at + 0.05) * (1 - 0.8 * blip(t, at + 0.12, 0.03) - 0.6 * blip(t, at + 0.25, 0.03))


# -- placing the Abbot and the hoists by the world --------------------------------------------------------------------

def hull_of(pose: dict) -> tuple[np.ndarray, np.ndarray]:
    """The Walker hull's rotation and its move in ``pose`` (renamed)."""
    from geo_preview import rot
    h = pose.get("w_hull", {})
    r = h.get("rotation", [0, 0, 0])
    return rot(*r), np.array(h.get("position", [0, 0, 0]), dtype=float)


def seat(pose: dict, world, tilt=(0.0, 0.0, 0.0)) -> dict:
    """The abbot group's key that sets its chassis pivot at ``world`` and keeps it upright (plus ``tilt``) however
    the hull is posed: its move is in the hull's frame, so the hull's own turn is taken back."""
    r, d = hull_of(pose)
    c = np.array([0.0, HULL_Y, 0.0])
    m = r.T @ (np.array(world, dtype=float) - c - d) + c - np.array([0.0, SEAT, 0.0])
    hr = pose.get("w_hull", {}).get("rotation", [0, 0, 0])
    return {"abbot": turn(tilt[0] - hr[0], tilt[1] - hr[1], tilt[2] - hr[2], move=list(m))}


def hoists(hooks: list, drop: float = 0.0) -> dict:
    """The four hoist chains with their hooks at ``hooks`` (world, each hoist's own), or drawn ``drop`` up the
    gantry."""
    out = {}
    for i, (x, z) in enumerate(HOISTS):
        hx, hy, hz = hooks[i]
        out[f"l_hoist_{i}"] = turn(move=[hx - x, hy - (SEAT + HOOK) + drop, hz - z])
    return out


def abbot_hooks(world) -> list:
    return [(x, world[1] + HOOK, world[2] + z) for x, z in HOISTS]


def jacquard_hooks(pose: dict, rise: float) -> list:
    """The hoists' hooks on the jacquard's top as the hull carries the mast and the jacquard rides ``rise`` up it."""
    r, d = hull_of(pose)
    c = np.array([0.0, HULL_Y, 0.0])
    out = []
    for x, z in HOISTS:
        p = np.array([x, JACQUARD_TOP + rise, 40.0 + (z + 2) * 0.8])
        out.append(tuple(r @ (p - c) + c + d))
    return out


def plumb(pose: dict) -> dict:
    """``pose`` with the censer's chain keyed straight down from the hand, for the set pieces that move the Abbot too
    fast for its pendulums (the Abbot's own ``plumb``, on the composed model)."""
    from geo_preview import rot, transforms
    rests = {b["name"]: b for b in GEO["bones"]}
    full = {k: (v if isinstance(v, dict) else {"rotation": v}) for k, v in pose.items()}
    pw = transforms(GEO, full)[rests["a_chain_0"]["parent"]][:3, :3]
    base = rests["a_chain_0"].get("rotation", [0, 0, 0])
    r = am.aim_down(pw, rot(*base), np.array([0.0, -1.0, 0.0]))
    return merge(pose, {"a_chain_0": turn(r[0] - base[0], r[1] - base[1], r[2] - base[2])})


def pinned(pose: dict, bone: str, world: np.ndarray) -> dict:
    """The key that holds ``bone`` at the world transform ``world`` (4x4) whatever its parents do in ``pose``."""
    from anim import euler
    from geo_preview import transforms
    b = next(x for x in GEO["bones"] if x["name"] == bone)
    full = {k: (v if isinstance(v, dict) else {"rotation": v}) for k, v in pose.items()}
    local = np.linalg.inv(transforms(GEO, full)[b["parent"]]) @ world
    r, piv = local[:3, :3], np.array(b["pivot"], dtype=float)
    key = euler(r[None])[0] - np.array(b.get("rotation", [0, 0, 0]))
    return {bone: turn(*key, move=list(local[:3, 3] - (piv - r @ piv)))}


def world_of(pose: dict) -> dict:
    from geo_preview import transforms
    return transforms(GEO, {k: (v if isinstance(v, dict) else {"rotation": v}) for k, v in pose.items()})


def keep_card(pose: dict, clear: float = 4.0) -> dict:
    """``pose`` with the card ridden up its chute as far as keeps its foot ``clear`` px off the floor (it hangs 1.5
    blocks up standing, so it rides up as the Walker kneels and hangs at the same height, in reach)."""
    at = world_of(pose)
    b = next(x for x in GEO["bones"] if x["name"] == "l_card")
    low = min((at["l_card"] @ np.array([x, c["origin"][1], z, 1.0]))[1]
              for c in b["cubes"] for x in (c["origin"][0], c["origin"][0] + c["size"][0])
              for z in (c["origin"][2], c["origin"][2] + c["size"][2]))
    if low >= clear:
        return pose
    key = dict(pose.get("l_card", turn()))
    key["position"] = list(np.array(key.get("position", [0, 0, 0]), dtype=float) + [0, clear - low, 0])
    return merge(pose, {"l_card": key})


def level_feet(pose: dict) -> dict:
    """``pose`` with every foot pad turned flat to the floor (the Walker's own solve levels a foot only along its
    leg, which is all its small tilts need; the lance tilts the deck 24 degrees)."""
    rest, at = world_of({}), world_of(pose)
    out = {}
    for leg in LEGS:
        name = f"w_leg_{leg}_foot"
        piv = np.array(next(b for b in GEO["bones"] if b["name"] == name)["pivot"], dtype=float)
        p = (at[name] @ np.array([*piv, 1.0]))[:3]
        w = np.eye(4)
        w[:3, :3] = rest[name][:3, :3]
        w[:3, 3] = p - w[:3, :3] @ piv
        out.update(pinned(pose, name, w))
    return merge(pose, out)


def card_fall(t: float) -> np.ndarray:
    """The card's world transform as it drops off its chute onto its edge and falls flat on its back (``death``)."""
    from geo_preview import affine, rot
    drop = 22.0 * min(1.0, ramp(t, 1.0, 1.3) ** 2) - 1.0 * blip(t, 1.32, 0.04)  # its plugs stand 2 px proud of its back
    back = smooth(ramp(t, 1.3, 1.8)) ** 1.5
    lie = affine([0.0, 24.0 - drop, 65.5], rot(-88 * back - 2 * blip(t, 1.82, 0.05), 0, 0))  # over its back foot edge
    fall = np.eye(4)
    fall[1, 3] = -drop
    return lie @ fall


# -- the couplings --------------------------------------------------------------------------------------------------

def collar(u: float) -> dict:
    """The collar let go by ``u``: its clamps lift 4 px and spread off the deck's edges, its light out."""
    return merge({"a_collar": turn(move=(0, 4 * u, 0), scale=[1 + 0.2 * u, 1, 1])}, lights(1 - u, COUPLINGS["collar"]))


def pin(drop: float, tip: float, floor: float) -> dict:
    """The kingpin dropped ``drop`` of the way to the floor (its head ``floor`` px above it) and toppled ``tip``
    over sideways, rolled out from under the keel onto the floor."""
    a = math.radians(85 * tip)
    over = 24.5 * (1 - math.cos(a)) - 8.0 * math.sin(a)  # the pivot's fall as the pin tips (its collar lies widest)
    return {"w_kingpin": turn(0, 0, -85 * tip, move=(30 * tip, -floor * drop - over, 0))}


def kingpin(u: float, floor: float) -> dict:
    """The kingpin let go by ``u``: it falls out of the keel onto its head, then topples flat; its light out."""
    drop = min(1.0, (u / 0.7) ** 2)
    tip = smooth(ramp(u, 0.7, 1.0))
    return merge(pin(drop, tip, floor), lights(1 - min(1.0, 3 * u), COUPLINGS["kingpin"]))


def pin_floor(pose: dict) -> float:
    """How far the kingpin's head hangs above the floor as the hull is posed."""
    return CLEARANCE - 24.5 + hull_of(pose)[1][1]


def clamps(u: float) -> dict:
    """The jacquard's clamps thrown up off the Abbot's mantle by ``u``, their lights out."""
    return merge({f"l_clamp_{s}": turn(-55 * u, 0, s_ * 8 * u) for s, s_ in (("l", 1), ("r", -1))},
                 lights(1 - u, COUPLINGS["clamps"]))


def heart(t: float, hot: float) -> dict:
    """The heart, pulsing hot while a coupling is sprung (it takes double then)."""
    s = 1 + hot * (0.2 + 0.08 * wave(t, 0.4))
    return {"heart": turn(0, 45 * hot * t, 0, scale=s)}


def knelt(k: float, t: float = 0.0, roll: float = 0.0) -> dict:
    """The Walker kneeling by ``k`` (its own kneel), the deck breathing low."""
    return W(merge(wm.stand(wm.KNEEL * k + 0.6 * k * wave(t, 2.5), -2 * k, roll, {leg: (16 * k, 0, 0) for leg in LEGS}),
                   wm.lenses(1 - 0.4 * k)))


# -- standing and walking -------------------------------------------------------------------------------------------

def idle(t: float) -> dict:
    """80 ticks: the Walker breathes, the Abbot's lantern sweeps, the card drum ticks, the sponson lids rattle."""
    return merge(W(wm.idle(t)), abbot(am.idle(t)), L(lm.idle(t)), L({"jacquard": turn(0.3 * wave(t, 4.0, 1.5))}))


def walk(t: float) -> dict:
    """40 ticks a stride: the Walker's gait under a rocking Abbot, the jacquard swaying on its mast."""
    return merge(W(wm.walk(t)), abbot(merge(am.idle(2 * t), am.torso(1.5 * wave(t, 1.0, 0.3), 0, -1.5 * wave(t, 2.0, 0.2)))),
                 L({"jacquard": turn(0.6 * wave(t, 1.0, 0.6), 0, -1.2 * wave(t, 2.0, 0.4))}),
                 L(lm.lid("l", 0.06 * blip(t % 1.0, 0.1, 0.05))), L(lm.lid("r", 0.06 * blip(t % 1.0, 0.6, 0.05))))


# -- the lance and its stall (the collar) ---------------------------------------------------------------------------

def lance_pose(t: float, dip: float, low: float, spin: float, stow: float, extra: dict | None = None) -> dict:
    """The Engine leaning into its lance: the hull down ``low`` and nose-down, the gun run in ``stow`` (the bit
    swings down through where its barrel was), the drill swung down ``dip``, the censer held up out of the way."""
    # The front feet step out further: the nose-down hull brings their hips low, inside the legs' fold limit.
    feet = {leg: ((22 if leg[0] == "f" else 10) * low, 0, 0) for leg in LEGS}
    w = W(merge(wm.stand(LANCE_LOW * low, LANCE_PITCH * low, 0.0, feet),
                {"barrel": turn(move=(0, 0, RUN_IN * stow))}))
    a = abbot(merge(am.torso(10 * min(1.0, 3 * low) + 16 * dip), am.spin(spin), {"drill_shaft": turn(LANCE_DIP * dip)},
                    {"hull": turn(3 * dip)}, am.lantern(0, 6 * dip), am.arm_l(CARRY[0] + 30 * low, CARRY[1]), extra or {}))
    return level_feet(merge(w, a))


def lance(t: float) -> dict:
    """30 ticks of tell (the bit spins up, the gun runs in, the Walker sinks and noses down), 15: the drill swings down
    and bites the floor between the front feet, then 15 to come back up (``stall`` takes over from the bite instead
    when it lands in a trench)."""
    back = ramp(t, 2.3, 2.9)
    low = (0.35 * ramp(t, 0.2, 1.4) + 0.65 * ramp(t, 1.5, 1.9)) * (1 - back)
    dip = (ramp(t, 1.55, 2.0) + 0.04 * blip(t, 2.05, 0.05)) * (1 - ramp(t, 2.25, 2.7))
    stow = ramp(t, 0.2, 0.8) * (1 - ramp(t, 2.6, 3.0))
    return lance_pose(t, dip, low, am.spun(t, 720.0, 1.5), stow)


def stall(t: float) -> dict:
    """10 ticks, then held: the lance stalls in its trench, the collar springs, the Abbot slews 12 degrees on the
    deck, its gearbox swings open; the Walker sags."""
    lurch = ramp(t, 0.0, 0.12)
    u = ramp(t, 0.1, 0.3)
    a = 1080.0 + 86.0 * smooth(t / 0.12) if t < 0.12 else 1166.0
    pose = lance_pose(t, 1.0 + 0.05 * lurch, 1.0, a, 1.0,
                      {"hatch": turn(112 * ramp(t, 0.15, 0.45)), "gear_a": turn(0, 0, 300 * t),
                       "gear_b": turn(0, 0, -450 * t)})
    return merge(pose, collar(u), {"abbot": turn(0, -12 * u, 0, move=(2 * u, -1 * blip(t, 0.3, 0.05), 0))},
                 heart(t, u))


def relock_collar(t: float) -> dict:
    """40 ticks: the drill tears free, the Abbot slews back square, the collar clanks home, the Walker stands."""
    free = ramp(t, 0.15, 0.7)
    home = ramp(t, 0.75, 0.95)
    rise = ramp(t, 1.0, 1.9)
    rock = 3 * math.sin(2 * math.pi * 3 * t) * (1 - ramp(t, 0.4, 0.7))
    pose = lance_pose(t, 1.05 * (1 - free), 1 - rise, 1166.0 + 200 * max(0.0, t - 0.5), 1 - ramp(t, 1.3, 1.8),
                      {"hatch": turn(112 * (1 - ramp(t, 0.3, 0.7))), "hull": turn(3 * (1 - free) + 0.4 * rock)})
    return merge(pose, collar(1 - home), {"abbot": turn(0, -12 * (1 - home), 0, move=(2 * (1 - home), 0, 0))},
                 heart(t, 1 - home))


# -- the kingpin ----------------------------------------------------------------------------------------------------

def kingpin_drop(t: float) -> dict:
    """20 ticks, then held: the kingpin drops out of the keel with a bang, the deck slumps toward the left and the
    Walker kneels over the dead zone."""
    k = smooth(ramp(t, 0.25, 1.0))
    pose = merge(knelt(k, t, 5 * smooth(ramp(t, 0.05, 0.4))), abbot(am.torso(5 * k, 0, 3 * k)), heart(t, k))
    return merge(pose, kingpin(ramp(t, 0.0, 0.45), pin_floor(pose)))


def relock_kingpin(t: float) -> dict:
    """40 ticks: the kingpin is winched upright in six pulls and rams home into the keel, the deck rights, it
    stands."""
    k = 1 - smooth(ramp(t, 1.0, 1.9))
    home = ramp(t, 0.9, 1.0)
    pose = merge(knelt(k, t, 5 * (1 - ramp(t, 0.9, 1.2))), abbot(am.torso(5 * k, 0, 3 * k)), heart(t, 1 - home))
    pose.update(pin(1 - home, 1 - lm.winch(t, 0.05, 0.85), pin_floor(pose)))
    pose["w_kingpin"]["position"][1] += 1.5 * blip(t, 1.0, 0.04)
    return merge(pose, lights(ramp(t, 1.0, 1.05), COUPLINGS["kingpin"]))


# -- the misread (the clamps) ---------------------------------------------------------------------------------------

def misread(t: float) -> dict:
    """30 ticks, then held: the jacquard reads a full card, its needles jam and its drum shudders, it throws both
    clamps and tips back on its mast; the Walker kneels."""
    u = ramp(t, 0.55, 0.75)
    k = smooth(ramp(t, 0.7, 1.5))
    loom = lm.misread(min(t, 1.5))
    loom = {b: loom[b] for b in ("card_drum", "needles", "reader", "jacquard_lamps") if b in loom}
    return merge(knelt(k, t), abbot(am.torso(-4 * u + 4 * k)), L(loom), clamps(u),
                 L({"jacquard": turn(-9 * u + 2 * blip(t, 0.75, 0.06))}), heart(t, u))


def relock_clamps(t: float) -> dict:
    """40 ticks: the jacquard rights itself, the clamps swing down and clank shut, its lamps come back, it stands."""
    back = ramp(t, 0.1, 0.6)
    shut = ramp(t, 0.55, 0.8)
    k = 1 - smooth(ramp(t, 1.0, 1.9))
    return merge(knelt(k, t), abbot(am.torso(4 * k)), clamps(1 - shut), L(lm.lamps(0.5 + 0.5 * ramp(t, 0.8, 0.9))),
                 L({"jacquard": turn(-9 * (1 - back) + 1.5 * blip(t, 0.8, 0.05)), "needles": turn(move=(0, -4 * (1 - back), 0))}),
                 heart(t, 1 - shut))


# -- the guns -------------------------------------------------------------------------------------------------------

def bracket(t: float) -> dict:
    """23 ticks: the hip gun fires (the Walker's ``fire``), the whole Engine rocking on its legs."""
    return merge(W(wm.fire(t)), abbot(am.torso(-2 * blip(t, 0.08, 0.1))))


def shuttle(side: str):
    """32 ticks: one sponson's lid bangs open (the 24-tick tell, smoke at the mouth), it throws its shuttle with a
    kick back on its bracket, the deck jolts away from it."""
    other = "r" if side == "l" else "l"
    sx = 1 if side == "l" else -1

    def pose(t: float) -> dict:
        kick = 3 * blip(t, 1.22, 0.06)
        w = W(wm.stand(-0.6 * blip(t, 1.24, 0.08), 0.0, -sx * 1.2 * blip(t, 1.24, 0.1)))
        return merge(w, abbot(), L(lm.lid(other, lm.lid_open(t))),
                     {f"l_sponson_{side}": turn(z=sx * 1.5 * blip(t, 1.22, 0.05), move=(-sx * kick, 0, 0))})
    return pose


# -- the censer -----------------------------------------------------------------------------------------------------

def censer_raise(t: float) -> dict:
    """25 ticks: the censer arm lifts from its carry to overhead, the slits brighten."""
    u = ramp(t, 0.0, 1.15)
    lift, out = CARRY
    bend = 35 * math.sin(math.pi * min(1.0, t / 1.15))
    return abbot(merge(am.arm_l(lift + (am.LIFT - lift) * u, out + (20 - out) * u, 0.0, bend), am.torso(-4 * u, 0, 3 * u),
                       {"censer_slits": turn(scale=1 + 0.25 * u + 0.1 * u * wave(t, 0.15))}))


def censer_sweep(t: float) -> dict:
    return renamed(am.censer_sweep(t), "a_", KNOWN)


# -- the coupling ---------------------------------------------------------------------------------------------------

def couple(t: float) -> dict:
    """160 ticks at the muster dais: the Walker kneels and its turret rises out of the way, the hoists lift the Abbot
    from the floor ahead onto the deck, the turret sinks, the Abbot sets down and its collar closes, the kingpin
    drives home; the hoists bring the jacquard down onto its mast and its clamps shut; it rises, and the three
    couplings and the heart light together."""
    k = smooth(ramp(t, 0.0, 1.2)) * (1 - smooth(ramp(t, 6.6, 7.6)))
    turret_up = ramp(t, 0.2, 0.8) * (1 - ramp(t, 2.6, 3.3))
    stow = ramp(t, 0.3, 0.9) * (1 - ramp(t, 6.8, 7.5))
    pose = W(merge(wm.stand(wm.KNEEL * k, 0.0, 0.0, {leg: (16 * k, 0, 0) for leg in LEGS}),
                   {"turret": turn(move=(0, SINK * turret_up, 0)), "barrel": turn(move=(0, 0, RUN_IN * stow))}))
    _, d = hull_of(pose)
    deck = SEAT + d[1]
    # The Abbot: on the floor ahead, lifted clear of the deck's edge, carried back over it, set down.
    lift, back, down = ramp(t, 1.6, 2.5), ramp(t, 2.5, 3.5), ramp(t, 3.5, 4.0)
    h = (deck + 22) * smooth(lift) - 22 * smooth(down) if t < 4.0 else deck
    z = FRONT * (1 - smooth(back))
    hoisted = t < 4.0
    sway = 3 * math.sin(2 * math.pi * 0.8 * (t - 1.6)) * ramp(t, 1.7, 2.0) * (1 - ramp(t, 3.4, 3.9)) if hoisted else 0.0
    world = (0.0, h + (-1.5 * blip(t, 4.02, 0.05) if t > 3.9 else 0.0), z)
    pose.update(seat(pose, world, (sway, 0.0, 0.0)) if t < 4.05 else {})
    on = flicker(t, 7.0)
    pose.update(abbot(merge(am.lantern(0, 0, max(OFF, on)), am.torso(-6 * (1 - ramp(t, 6.8, 7.4))))))
    pose.update(collar(1 - ramp(t, 4.05, 4.3)))
    # The kingpin drives up into the keel as the Abbot's weight comes on the deck.
    pose["w_kingpin"] = turn(move=(0, 20 * (1 - ramp(t, 3.95, 4.1)), 0))  # drawn up in the keel until it drives down
    pose.update(lights(OFF, ["w_kingpin_glow"]))
    # The jacquard: drawn up out of the frame, lowered onto its mast on the hoists, its clamps shut.
    rise = UP * (1 - smooth(ramp(t, 4.9, 6.2)))
    pose.update(L({"jacquard": turn(move=(0, rise, 0))}))
    pose.update(clamps(1 - ramp(t, 6.2, 6.45)))
    # The hoists: down onto the Abbot, carry it, unhook and rise, come down with the jacquard, unhook and rise away.
    if t < 4.3:
        drop = UP * (1 - smooth(ramp(t, 0.6, 1.5)))
        pose.update(hoists(abbot_hooks(world), drop))
    elif t < 4.9:
        u = smooth(ramp(t, 4.3, 4.9))
        a, j = abbot_hooks((0.0, deck, 0.0)), jacquard_hooks(pose, UP)
        pose.update(hoists([tuple((1 - u) * np.array(p) + u * np.array(q)) for p, q in zip(a, j)]))
    else:
        pose.update(hoists(jacquard_hooks(pose, rise), UP * smooth(ramp(t, 6.35, 7.0))))
    pose.update(lights(on))
    pose.update(W(wm.lenses(max(OFF, 0.2 + 0.8 * on))))
    pose.update(L(lm.lamps(max(OFF, on))))
    pose.update(heart(t, 0.0) if t > 7.0 else {"heart": turn(scale=OFF)})
    return plumb(pose)


def split(t: float) -> dict:
    """100 ticks at 60%: the couplings blow in steam and go dark, the hoists come down and draw the jacquard up to the
    gantry, the Walker kneels and the Abbot rolls off the deck's nose to the floor, the turret rises, the Walker
    stands alone."""
    k = smooth(ramp(t, 0.6, 1.6)) * (1 - smooth(ramp(t, 3.8, 4.8)))
    turret_up = ramp(t, 3.2, 3.9)
    stow = ramp(t, 0.6, 1.2) * (1 - ramp(t, 4.2, 4.8))
    pose = W(merge(wm.stand(wm.KNEEL * k, 0.0, 0.0, {leg: (16 * k, 0, 0) for leg in LEGS}),
                   {"turret": turn(move=(0, SINK * turret_up, 0)), "barrel": turn(move=(0, 0, RUN_IN * stow))},
                   {"whistle": turn(0, 0, 4 * math.sin(2 * math.pi * 12 * t) * blip(t, 4.6, 0.3))}))
    _, d = hull_of(pose)
    deck = SEAT + d[1]
    dark = 1 - ramp(t, 0.1, 0.4) + 0.6 * blip(t, 0.25, 0.03)
    pose.update(merge(collar(ramp(t, 0.3, 0.45)), clamps(ramp(t, 0.35, 0.55)), lights(dark)))
    pose.update({"heart": turn(scale=max(OFF, dark))})
    # The Abbot rolls forward off the nose: level along the deck, nose down over the edge, a drop, a bounce.
    s = ramp(t, 1.6, 3.4)
    z = FRONT * smooth(s)
    over = ramp(t, 2.3, 2.7)
    fall = ramp(t, 2.6, 3.0)
    h = deck * (1 - fall * fall) + 2 * blip(t, 3.05, 0.06)
    pitch = 22 * over * (1 - fall) - 4 * blip(t, 3.0, 0.08)
    pose.update(seat(pose, (0.0, h, z), (pitch, 0.0, 0.0)))
    pose.update(abbot(merge(am.wheels(-FRONT * smooth(s)), am.skirts(10 * blip(t, 3.0, 0.1)),
                            am.torso(-6 * blip(t, 3.05, 0.15) + 4 * over * (1 - fall)))))
    # The jacquard: the hoists come down and hook it, then draw it up to the gantry.
    rise = UP * smooth(ramp(t, 1.5, 3.2))
    pose.update(L(merge({"jacquard": turn(move=(0, rise, 0))}, lm.lamps(max(OFF, dark)))))
    pose.update(hoists(jacquard_hooks(pose, rise), UP * (1 - smooth(ramp(t, 0.4, 1.4)))))
    return plumb(pose)


# -- the fall -------------------------------------------------------------------------------------------------------

def death(t: float) -> dict:
    """100 ticks: the couplings spring one by one (the collar, the clamps, the kingpin), the card drops off its chute,
    the mast topples back with the jacquard, the Abbot slides off the low corner, the Walker's legs give way."""
    pose = W(merge(wm.death(min(4.0, max(0.0, t - 1.0))),
                   {"cradle": turn(-8 * ramp(t, 2.0, 3.4)), "barrel": turn(move=(0, 0, 0.5 * RUN_IN * ramp(t, 1.4, 2.6)))}))
    pose.update(merge(collar(ramp(t, 0.2, 0.4)), clamps(ramp(t, 0.7, 0.9)), kingpin(ramp(t, 1.2, 1.6), pin_floor(pose))))
    pose.update({"heart": turn(0, 0, 0, scale=max(OFF, 1 - ramp(t, 3.0, 3.6) + 0.5 * blip(t, 2.0, 0.05)))})
    # The card falls off the chute; the mast goes over backwards, the jacquard with it.
    topple = ramp(t, 1.6, 2.8)
    pose.update(L(lm.lamps(max(OFF, 1 - ramp(t, 0.7, 1.0) + 0.4 * blip(t, 1.8, 0.05)))))
    pose["l_mast"] = turn(-88 * topple * topple + 4 * blip(t, 2.85, 0.08))
    # The Abbot slews on its loosened collar, then tips over onto its left side on the sinking deck.
    slew = ramp(t, 0.2, 0.5)
    tip = ramp(t, 2.2, 3.0) ** 2
    pose["abbot"] = turn(3 * tip, 8 * slew + 4 * tip, 26 * tip - 3 * blip(t, 3.05, 0.06),
                         move=(4 * slew + 14 * tip, -3 * tip, -2 * slew))
    pose.update(abbot(merge(am.death(min(t, 3.0)), am.lantern(0, 10, max(OFF, 1 - ramp(t, 2.0, 3.4))))))
    return plumb(merge(pose, pinned(pose, "l_card", card_fall(t))))


# -- the table ------------------------------------------------------------------------------------------------------

def clips(geo: dict) -> dict:
    GEO.clear()
    GEO.update(geo)
    KNOWN.clear()
    KNOWN.update(b["name"] for b in geo["bones"])
    am.GEO.clear()
    am.GEO.update(drill_abbot_rig.model()["minecraft:geometry"][0])
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, (lambda t: keep_card(f(t))) if f is not death else f,
                                                     loop, **kw)
    return {
        "idle": s(4.0, idle, True), "walk": s(2.0, walk, True),
        "couple": s(8.0, couple, marks=[{"t": 4.0, "note": "the Abbot is on the deck"},
                                        {"t": 7.0, "note": "the lights: it fights"}]),
        "lance": s(3.0, lance, marks=[{"t": 2.0, "note": "the tip bites between the front feet"}]),
        "stall": s(0.5, stall, "hold", marks=[{"t": 0.3, "note": "the collar is sprung: kneel 160 at x2"}]),
        "relock_collar": s(2.0, relock_collar, marks=[{"t": 0.95, "note": "the collar is home"}]),
        "kingpin_drop": s(1.0, kingpin_drop, "hold", marks=[{"t": 0.45, "note": "the pin is down: kneel 160 at x2"}]),
        "relock_kingpin": s(2.0, relock_kingpin, marks=[{"t": 1.0, "note": "the kingpin is home"}]),
        "misread": s(1.5, misread, "hold", marks=[{"t": 0.75, "note": "the clamps are thrown: kneel 160 at x2"}]),
        "relock_clamps": s(2.0, relock_clamps, marks=[{"t": 0.8, "note": "the clamps are shut"}]),
        "bracket": s(1.15, bracket, marks=[{"t": 0.0, "note": "the shot leaves"}]),
        "shuttle_l": s(1.6, shuttle("l"), marks=[{"t": 1.2, "note": "the shuttle leaves (24-tick tell)"}]),
        "shuttle_r": s(1.6, shuttle("r"), marks=[{"t": 1.2, "note": "the shuttle leaves (24-tick tell)"}]),
        "censer_raise": s(1.25, censer_raise), "censer_sweep": s(2.0, censer_sweep),
        "split": s(5.0, split, "hold", marks=[{"t": 3.0, "note": "the Abbot is on the floor"},
                                              {"t": 4.8, "note": "the three engines take over"}]),
        "death": s(5.0, death, "hold"),
    }


def hangs() -> dict:
    """The censer's chain swings as the Abbot's does; the set pieces and the sweep key it instead."""
    keyed_here = ["censer_sweep", "couple", "split", "death"]
    out = {f"a_{k}": dict(v, **{"except": keyed_here}) for k, v in am.hangs().items()}
    return out


def springs() -> dict:
    out = {"w_whistle": {"driver": "w_turret", "stiffness": 120, "damping": 8, "gain": 0.05, "limit": 8, "axes": [1, 0, 1]},
           "a_hood": {"driver": "a_torso", "stiffness": 140, "damping": 10, "gain": 0.02, "limit": 3, "axes": [1, 0, 1],
                      "only": ["walk", "lance", "relock_collar", "stall"]},
           "l_card": {"driver": "l_jacquard", "stiffness": 60, "damping": 6, "gain": 0.05, "limit": 4, "axes": [1, 0, 1],
                      "only": ["walk", "bracket", "kingpin_drop", "relock_kingpin", "shuttle_l", "shuttle_r"]}}
    for side in "lr":  # the sponson lids rattle with the hull's jolts
        out[f"l_sponson_{side}_lid"] = {"driver": "w_hull", "stiffness": 160, "damping": 9, "gain": 0.06, "limit": 8,
                                        "axes": [0, 0, 1], "except": [f"shuttle_{side}", "death"]}
    return out


def choreo(geo: dict) -> dict:
    return {"model": "concord_engine", "fps": 20, "springs": springs(), "hangs": hangs(), "clips": clips(geo)}


# -- effects --------------------------------------------------------------------------------------------------------

def fx(t, particle=None, sound=None, **kw) -> dict:
    out = {"t": t}
    if particle:
        out["particle"] = particle
    if sound:
        out["sound"] = sound
    out.update(kw)
    return out


def borrow(engine_fx: dict, prefix: str, clip: str, shift: float = 0.0) -> list:
    """An engine's effects for one of its clips, its points under the prefix, shifted ``shift`` seconds."""
    out = []
    for e in engine_fx["clips"].get(clip, []):
        e = dict(e)
        if "from" in e:
            e["from"] = prefix + e["from"]
        e["t"] = [x + shift for x in e["t"]] if isinstance(e["t"], list) else e["t"] + shift
        out.append(e)
    return out


def borrowed_points(engine_fx: dict, prefix: str, bones=None) -> dict:
    out = {}
    for name, where in engine_fx["points"].items():
        moved = {prefix + (bones or {}).get(b, b): p for b, p in where.items()}
        moved = {b: p for b, p in moved.items() if not KNOWN or b in KNOWN}
        if moved:
            out[prefix + name] = moved
    return out


# Its own particles (boss_particles/concord_engine.json, #2061) and the engines' own where an engine's part throws them
C, W, A, L = (f"exile_frontier:{b}/" for b in ("concord_engine", "cannon_walker", "drill_abbot", "siege_loom"))
STEAM, ARC, PULSE, PALL = C + "vent", C + "arc", C + "pulse", C + "pall"
CLANK = lambda t, pitch=0.6, note=None: fx(t, sound="minecraft:block.anvil.land", volume=2.0, pitch=pitch,
                                          **({"note": note} if note else {}))


def effects() -> dict:
    wfx, afx, lfx = wm.effects(), am.effects(), lm.effects()
    loom_bones = {"shuttle_box_l": "sponson_r", "shuttle_box_r": "sponson_l"}
    points = merge(borrowed_points(wfx, "w_"), borrowed_points(afx, "a_"), borrowed_points(lfx, "l_", loom_bones))
    points.update({
        "collar": {"a_collar": [x, 0, z] for x in (-21.5, 21.5) for z in (-22, 0, 22)},
        "kingpin": {"w_kingpin": [0, -23, 0]}, "heart": {"heart": [0, 0, 0]},
        "clamps": {"l_clamp_l": [-5, 6, -28], "l_clamp_r": [5, 6, -28]},
        "hooks": {f"l_hoist_{i}": [0, -139, 0] for i in range(4)},
        "mast": {"l_mast": [0, 0, 0]}, "jacquard": {"l_jacquard": [0, 20, 0]},
    })
    steam = lambda t, at, n=10: fx(t, STEAM, **{"from": at}, count=n, speed=0.15, spread=0.3, up=0.1)
    stagger = lambda t: [fx(t, sound="minecraft:block.beacon.deactivate", volume=2.0, pitch=0.6, note="a coupling goes dark"),
                         fx(t, PULSE, **{"from": "heart"}, count=8, spread=0.3, speed=0.05)]
    relit = lambda t: [fx(t, sound="minecraft:block.beacon.activate", volume=2.0, pitch=0.8, note="the coupling relights"),
                       fx(t, PULSE, **{"from": "heart"}, count=6, spread=0.2, speed=0.03)]
    shuttle_fx = lambda side: [
        fx(0.0, sound="minecraft:block.iron_trapdoor.open", volume=1.8, pitch=0.7, note="the lid bangs open"),
        fx([0.3, 1.0], L + "lint", every=0.35, **{"from": f"l_mouth_{'r' if side == 'l' else 'l'}"}, count=1, spread=0.1),
        fx(1.2, sound="minecraft:block.piston.extend", volume=2.0, pitch=1.4, note="the throw"),
        fx(1.2, L + "spark", **{"from": f"l_mouth_{'r' if side == 'l' else 'l'}"}, count=10, speed=0.4, spread=0.2),
        fx(1.21, L + "spark", **{"from": f"l_mouth_{'r' if side == 'l' else 'l'}"}, count=8, speed=0.3)]
    clips = {
        "idle": borrow(wfx, "w_", "idle") + borrow(afx, "a_", "idle") + borrow(lfx, "l_", "idle"),
        "walk": borrow(wfx, "w_", "walk") + [fx(0.5, sound="minecraft:block.chain.step", volume=0.8, pitch=0.6),
                                              fx(1.5, sound="minecraft:block.chain.step", volume=0.8, pitch=0.65)],
        "couple": [fx(0.0, sound="minecraft:block.piston.contract", volume=2.0, pitch=0.5, note="it kneels in the cradle"),
                   fx(0.6, sound="minecraft:block.chain.place", volume=2.4, pitch=0.5, note="the hoists pay out"),
                   fx(1.5, sound="minecraft:block.chain.step", volume=2.0, pitch=0.6),
                   fx(1.6, sound="minecraft:block.chain.place", volume=2.4, pitch=0.6, note="the Abbot leaves the floor"),
                   fx(2.6, sound="minecraft:block.piston.contract", volume=1.6, pitch=0.6, note="the turret sinks"),
                   fx(4.0, sound="minecraft:block.anvil.land", volume=3.0, pitch=0.5, note="the Abbot on the deck"),
                   fx(4.0, W + "spoil", **{"from": "w_feet"}, ground=1, ring=1.5, count=12, speed=0.2),
                   fx(4.05, sound="minecraft:block.iron_door.close", volume=2.0, pitch=0.6, note="the kingpin drives home"),
                   CLANK(4.25, 0.7, "the collar closes"), steam(4.25, "collar", 6),
                   fx(4.9, sound="minecraft:block.chain.place", volume=2.4, pitch=0.5, note="the jacquard comes down"),
                   fx(6.2, sound="minecraft:block.piston.extend", volume=2.0, pitch=0.6),
                   CLANK(6.45, 0.65, "the clamps shut"), steam(6.45, "clamps", 6),
                   fx(6.6, sound="minecraft:block.piston.extend", volume=2.0, pitch=0.5, note="it rises"),
                   fx(7.0, sound="minecraft:block.beacon.activate", volume=3.0, pitch=0.6, note="the three lights as one"),
                   fx(7.0, PULSE, **{"from": "heart"}, count=16, spread=0.4, speed=0.08),
                   fx(7.0, ARC, **{"from": "collar"}, count=1), fx(7.0, ARC, **{"from": "clamps"}, count=2),
                   fx(7.0, ARC, **{"from": "kingpin"}, count=2),
                   fx(7.3, sound="minecraft:block.note_block.didgeridoo", volume=3.0, pitch=0.5, note="the chant"),
                   fx(7.3, sound="minecraft:entity.iron_golem.step", volume=2.0, pitch=0.5)],
        "lance": borrow(afx, "a_", "spin_up") + borrow(afx, "a_", "undercut", 1.5)
                 + [fx(0.2, sound="minecraft:block.piston.contract", volume=1.6, pitch=0.6, note="the Walker sinks")],
        "stall": borrow(afx, "a_", "stall") + [CLANK(0.2, 0.5, "the collar springs"), steam(0.2, "collar")] + stagger(0.3),
        "relock_collar": borrow(afx, "a_", "tear_free")[:6] + [CLANK(0.95, 0.75, "the collar clanks home")] + relit(0.95)
                         + [fx(1.0, sound="minecraft:block.piston.extend", volume=1.6, pitch=0.6)],
        "kingpin_drop": [fx(0.0, sound="minecraft:block.iron_door.open", volume=2.4, pitch=0.5, note="the pin lets go"),
                         steam(0.0, "kingpin", 12), CLANK(0.45, 0.45, "it hits the floor"),
                         fx(0.45, W + "spoil", **{"from": "kingpin"}, ground=1, ring=1.0, count=12, speed=0.15)] + stagger(0.1),
        "relock_kingpin": [fx(0.1 + 0.15 * i, sound="minecraft:block.chain.place", volume=1.6, pitch=0.55 + 0.04 * i)
                           for i in range(6)] + [CLANK(1.0, 0.7, "the kingpin is home")] + relit(1.0),
        "misread": borrow(lfx, "l_", "misread")[:4] + [CLANK(0.6, 0.6, "the clamps are thrown"), steam(0.6, "clamps")]
                   + stagger(0.7),
        "relock_clamps": [fx(0.1, sound="minecraft:block.piston.contract", volume=1.6, pitch=0.6, note="the jacquard rights"),
                          CLANK(0.8, 0.7, "the clamps shut"), steam(0.8, "clamps", 6)] + relit(0.8),
        "bracket": borrow(wfx, "w_", "fire"),
        "shuttle_l": shuttle_fx("l"), "shuttle_r": shuttle_fx("r"),
        "censer_raise": borrow(afx, "a_", "censer_raise"), "censer_sweep": borrow(afx, "a_", "censer_sweep"),
        "split": [fx(0.1, sound="minecraft:block.fire.extinguish", volume=3.0, pitch=0.5, note="the couplings blow"),
                  steam(0.1, "collar", 16), steam(0.1, "clamps", 16), steam(0.1, "kingpin", 10), steam(0.1, "heart", 20),
                  fx(0.3, sound="minecraft:block.beacon.deactivate", volume=3.0, pitch=0.5),
                  fx(0.4, sound="minecraft:block.chain.place", volume=2.4, pitch=0.5, note="the hoists come down"),
                  fx(1.5, sound="minecraft:block.chain.place", volume=2.4, pitch=0.6, note="the jacquard goes up"),
                  fx(1.6, sound="minecraft:entity.minecart.riding", volume=1.2, pitch=0.6, note="the Abbot rolls off"),
                  CLANK(3.0, 0.5, "it lands on the floor"),
                  fx(3.0, A + "grit", **{"from": "a_treads"}, ground=1, ring=2.0, count=20, speed=0.2),
                  fx(3.3, sound="minecraft:block.piston.extend", volume=1.6, pitch=0.6, note="the turret rises"),
                  fx(4.6, sound="minecraft:block.note_block.didgeridoo", volume=2.0, pitch=1.0, note="the Walker's whistle")],
        "death": [CLANK(0.2, 0.5, "the collar springs"), steam(0.2, "collar"),
                  CLANK(0.7, 0.55, "the clamps"), steam(0.7, "clamps"),
                  fx(1.2, sound="minecraft:block.iron_door.open", volume=2.4, pitch=0.45, note="the kingpin"),
                  CLANK(1.6, 0.45), fx(1.4, sound="minecraft:block.wood.break", volume=2.0, pitch=0.6, note="the card lands"),
                  fx(1.6, sound="minecraft:entity.iron_golem.damage", volume=2.4, pitch=0.5, note="the mast gives"),
                  fx(2.85, sound="minecraft:entity.generic.explode", volume=2.4, pitch=0.6, note="the jacquard hits"),
                  fx(2.85, PALL, **{"from": "jacquard"}, count=20, spread=1.0, speed=0.05),
                  fx(3.0, sound="minecraft:block.anvil.land", volume=3.0, pitch=0.4, note="the Abbot topples on the deck"),
                  fx(3.4, sound="minecraft:block.beacon.deactivate", volume=3.0, pitch=0.4, note="the heart goes out"),
                  fx([0.2, 4.5], PALL, every=0.3, **{"from": "heart"}, count=1, up=0.05)]
                 + borrow(wfx, "w_", "death", 1.0),
    }
    for name, fxs in clips.items():  # what an engine's effect needed and the Concord left out goes too
        clips[name] = [e for e in fxs if "from" not in e or e["from"] in points]
    return {"_doc": "What each Concord Engine clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx "
                    "plays it); most of it the three engines' own, their points under their prefixes. Written by "
                    "concord_engine_rig.py. Seconds; points are model pixels from each bone's pivot.",
            "points": points, "clips": clips}
