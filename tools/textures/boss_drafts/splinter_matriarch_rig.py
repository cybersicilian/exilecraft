#!/usr/bin/env python3
"""Build the Splinter Matriarch's drafts from her plan (docs/bosses/03-splinter-matriarch.md, Model, Animations and
Adds): the crystal spider (``splinter_matriarch``) and her brood (``splinterling``, which is also a shatter splinter).

    python3 tools/textures/boss_drafts/splinter_matriarch_rig.py && python3 tools/textures/bosses.py --only splinter_matriarch

Writes ``splinter_matriarch.geo.json``, ``splinterling.geo.json``, ``splinter_matriarch.materials.json``, an empty
``splinter_matriarch.animation.json`` (every clip is choreographed) and both ``*.choreo.json`` beside this file, which
``bosses.py`` paints and bakes into the mod. Safe to run again. Model pixels, y up, front -z, feet at 0:

- ``body`` (no cubes, pivot at the body's centre, 24 up) carries ``thorax`` (18 x 12 x 16 with a dorsal ridge),
  ``head`` (12 x 10 x 10: ``eyes`` glowing, crystal ``fang_l``/``fang_r`` for the bite, ``palp_l``/``palp_r``),
  ``abdomen`` (26 x 20 x 30, stepped round, on a narrow waist) and the legs. Every part hangs off ``body`` rather than
  the thorax, so the reform can bring them back one at a time (thorax, head, abdomen, legs, spires).
- ``abdomen`` wears five leaning shardglass spires (``spire_a``, ``spire_b1``/``b2``, ``spire_c1``/``c2``), each a
  clear crystal round a glowing core (``spire_*_core``), so the volley lights them from inside; ``core`` is the
  Splinter Core's window on its underside, glowing, which faces the ground when she stands and the sky when she is
  dropped on her back; ``spinneret_l``/``r`` at the rear.
- Eight legs, ``leg_{l,r}{1..4}_femur`` / ``_tibia`` / ``_tip`` / ``_glint`` (l is her left, at +x in the file, 1 the
  front pair): each built pointing forward and turned out by its femur's rest yaw, so a key's x turn lifts a leg and
  its y turn swings it fore and aft. Knees stand 25 to 30 degrees up, shins fall at about 70, and each crystal tip is
  solved so its glint touches the ground.

The clips (the plan's Animations table, ticks over 20): ``stagger`` (0.9 s: struck hard, she jolts back and sags, then gathers herself), ``idle`` (4 s: palps twitch, spires sway, the abdomen
breathes, the legs shift their weight), ``walk`` (0.8 s: two alternating sets of four legs), ``volley`` (the rear and
the shot at 1.0 s), ``pluck`` (a foreleg hooks and draws the strand, released at 1.5 s), ``drop_bite`` (legs fold
by 1.25 s, she lands at 1.65 and bites), ``bite``, ``dropped`` (4 s on her back, kicking, then rolls upright), ``lay``,
``shatter`` (6 s: the web's chord, trembling, then she bursts), ``reform``, ``restring`` (the line fires at 2.0 s),
``arrive`` (6 s: down on silk, legs unfolding, six lines strung) and ``death``; ``pounce`` (a crouch, the spring at
1.1 s, held aloft) and ``land``, ``spit`` (fangs flared, the glob at 1.05 s) and ``web_shot`` (abdomen curled under,
the shot at 1.04 s). The splinterling idles, skitters and bites; her egg sac throbs (``pulse``) and bursts (``hatch``).
"""
from __future__ import annotations

import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube  # noqa: E402
from geo_preview import affine, rot, transforms  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
BODY_Y = 24.0  # the body's centre: 1.5 blocks up
SIDES = {"l": 1, "r": -1}  # her left is +x in the file (GeckoLib mirrors it)
SPREAD = {1: 50.0, 2: 18.0, 3: -15.0, 4: -45.0}  # each pair's angle forward of straight out, degrees
HIP_Z = {1: -6.0, 2: -2.0, 3: 2.0, 4: 6.0}
LIFT = {1: 30.0, 2: 25.0, 3: 25.0, 4: 28.0}  # the femur's rise
SHIN = 72.0  # every shin falls this far below level: the knee bends by the femur's rise plus this
FEMUR, TIBIA, TIP, GLINT = 20.0, 22.0, 8.0, 4.0
GAIT = {"a": ("l1", "r2", "l3", "r4"), "b": ("r1", "l2", "r3", "l4")}
SPIRES = {  # name: pivot, rest rotation, (width, height) of the three crystal steps, core width, side shard size
    "spire_a": ((0, 38, 21), (-15, 0, 0), ((7, 7), (5, 6), (3, 5)), 2.0, 3.0),
    "spire_b1": ((7.5, 38, 15), (0, 0, 22), ((5, 6), (3.5, 5), (2, 3)), 1.5, 2.5),
    "spire_b2": ((-7.5, 38, 15), (0, 0, -22), ((5, 6), (3.5, 5), (2, 3)), 1.5, 2.5),
    "spire_c1": ((5.5, 38, 30), (-25, 0, 0), ((4, 5), (3, 3.5), (1.5, 2.5)), 1.0, 2.0),
    "spire_c2": ((-5.5, 38, 30), (-25, 0, 0), ((4, 5), (3, 3.5), (1.5, 2.5)), 1.0, 2.0),
}


def bone(name: str, parent: str | None, pivot, cubes: list[dict], rotation=None) -> dict:
    out = {"name": name, "pivot": [round(float(v), 3) for v in pivot]}
    if parent:
        out["parent"] = parent
    if rotation is not None:
        out["rotation"] = [round(float(v), 3) for v in rotation]
    if cubes:
        out["cubes"] = cubes
    return out


def legs() -> list[str]:
    return [f"{s}{n}" for n in (1, 2, 3, 4) for s in SIDES]


def yaw_of(side: str, n: int) -> float:
    """The femur's rest yaw: the leg is built pointing forward (-z) and turned out to its side, ``SPREAD`` forward."""
    a = math.radians(SPREAD[n])
    dx, dz = SIDES[side] * math.cos(a), -math.sin(a)
    return math.degrees(math.atan2(-dx, -dz))  # rot(): a turn of y about the hip sends (0, 0, -1) to (-sin y, 0, -cos y)


def leg_bones(side: str, n: int) -> list[dict]:
    hip = (SIDES[side] * 9.0, BODY_Y, HIP_Z[n])
    x, y, z = hip
    knee, ankle = z - FEMUR, z - FEMUR - TIBIA
    name = f"leg_{side}{n}"
    return [
        bone(name + "_femur", "body", hip, [cube((x, y, z - FEMUR / 2 + 1), (4, 4, FEMUR + 2))],
             rotation=(-LIFT[n], yaw_of(side, n), 0)),
        bone(name + "_tibia", name + "_femur", (x, y, knee),
             [cube((x, y + 0.25, knee), (4.5, 4.5, 3)), cube((x, y, knee - TIBIA / 2 - 1), (3, 3, TIBIA - 2))],
             rotation=(LIFT[n] + SHIN, 0, 0)),
        bone(name + "_tip", name + "_tibia", (x, y, ankle), [cube((x, y, ankle - TIP / 2 + 0.5), (2, 2, TIP + 1))],
             rotation=(0, 0, 0)),
        bone(name + "_glint", name + "_tip", (x, y, ankle - TIP), [cube((x, y, ankle - TIP - GLINT / 2), (2, 2, GLINT))]),
    ]


def spire_bones(name: str) -> list[dict]:
    """A spire: three stepped crystal blocks with two shards leaning off its foot, round a glowing core that shows
    through its tip."""
    (px, py, pz), rotation, steps, core, shard = SPIRES[name]
    cubes, y = [], py
    for w, h in steps:
        cubes.append(cube((px, y + h / 2, pz), (w, h, w)))
        y += h
    w0 = steps[0][0]
    for sx in (-1, 1):  # shards at the foot, leaning out across the spire's sides
        cubes.append(cube((px + sx * w0 / 2, py + shard, pz + sx * 0.75), (shard, shard * 2.2, shard), (0, 0, -sx * 28)))
    height = y - py
    return [bone(name, "abdomen", (px, py, pz), cubes, rotation=rotation),
            bone(name + "_core", name, (px, py, pz),
                 [cube((px, py + height * 0.55 + 0.75, pz), (core, height * 0.9 + 1.5, core))])]


def matriarch_model() -> dict:
    y0 = BODY_Y
    bones = [bone("root", None, (0, 0, 0), []), bone("body", "root", (0, y0, 0), [])]
    bones.append(bone("thorax", "body", (0, y0, 0), [
        cube((0, y0, 0), (18, 12, 16)), cube((0, y0 + 6.75, 0), (10, 1.5, 12)),  # the carapace and its dorsal ridge
        cube((0, y0 - 6.5, 0), (12, 1, 10))]))  # the sternum
    bones.append(bone("head", "body", (0, y0 + 1, -8), [
        cube((0, y0, -13), (12, 10, 10)), cube((0, y0 + 5.5, -12), (8, 1, 7))]))
    eyes = [eye for sx in (-1, 1) for eye in (((sx * 1.6, y0 + 2.5), 2), ((sx * 4.1, y0 + 1.5), 2),
                                               ((sx * 2.6, y0 + 4.5), 1), ((sx * 4.6, y0 + 4.0), 1))]
    bones.append(bone("eyes", "head", (0, y0 + 2, -18),
                      [cube((ex, ey, -18.25), (s, s, 0.5)) for (ex, ey), s in eyes]))
    for side, sx in SIDES.items():
        bones.append(bone(f"fang_{side}", "head", (sx * 3, y0 - 3, -16.5), [  # crystal, hooking in at the tip
            cube((sx * 3, y0 - 4.25, -16.5), (3.5, 2.5, 3.5)), cube((sx * 3, y0 - 7.5, -16.75), (2.5, 4, 2.5)),
            cube((sx * 2.25, y0 - 10.5, -17), (1.5, 2.5, 1.5)), cube((sx * 1.5, y0 - 11.75, -17), (1.5, 1, 1))]))
        bones.append(bone(f"palp_{side}", "head", (sx * 5.5, y0 - 2, -17), [
            cube((sx * 5.5, y0 - 2, -20.5), (2, 2, 7))], rotation=(20, 0, 0)))
    bones.append(bone("abdomen", "body", (0, y0 + 2, 8), [  # stepped round, widest just behind its middle
        cube((0, 27, 7), (10, 8, 4)),  # the waist
        cube((0, 27, 12), (18, 14, 6)), cube((0, 28, 24), (26, 16, 20)), cube((0, 28, 24), (22, 20, 24)),
        cube((0, 28, 24), (16, 22, 18)), cube((0, 28, 36.5), (18, 14, 5)), cube((0, 28, 40), (10, 8, 2))]))
    bones.append(bone("core", "abdomen", (0, 16.5, 24), [cube((0, 16.5, 24), (8, 1, 8))]))
    for side, sx in SIDES.items():
        bones.append(bone(f"spinneret_{side}", "abdomen", (sx * 3, 24, 40), [cube((sx * 3, 24, 41), (4, 4, 3))]))
    for name in SPIRES:
        bones += spire_bones(name)
    for leg in legs():
        bones += leg_bones(leg[0], int(leg[1]))
    geo = geometry("splinter_matriarch", bones, 7, 5, 1.5)
    settle_feet(geo)
    return geo


def settle_feet(geo: dict) -> None:
    """Turn each crystal tip so its glint's far end stands half a pixel off the ground."""
    bones = geo["minecraft:geometry"][0]["bones"]
    by = {b["name"]: b for b in bones}
    for leg in legs():
        tip, glint = by[f"leg_{leg}_tip"], by[f"leg_{leg}_glint"]
        end = np.array([*glint["pivot"][:2], glint["pivot"][2] - GLINT, 1.0])
        lo, hi = -60.0, 90.0 - SHIN  # from jutting out to plumb, the end only falls: bisect on its height
        for _ in range(40):
            mid = (lo + hi) / 2
            tip["rotation"] = [round(mid, 3), 0, 0]
            height = (transforms(geo["minecraft:geometry"][0], {})[glint["name"]] @ end)[1]
            lo, hi = (mid, hi) if height > 0.5 else (lo, mid)
        tip["rotation"] = [round((lo + hi) / 2, 3), 0, 0]


def splinterling_model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []),
             bone("body", "root", (0, 4, 0), [cube((0, 4, 0.5), (6, 4, 7))]),
             bone("head", "body", (0, 4, -3), [cube((0, 3.5, -5), (4, 3, 4))]),
             bone("crystal", "body", (0, 6, 1), [cube((0, 7.5, 1), (2, 3, 2))]),
             bone("shard", "body", (0, 6, 0.5), [cube((0, 8.5, 0.5), (3, 5, 3))])]
    for side, sx in SIDES.items():
        for n, (spread, z) in enumerate(((45, -1.5), (15, -0.5), (-15, 0.5), (-45, 1.5)), start=1):
            a = math.radians(spread)
            yaw = math.degrees(math.atan2(-sx * math.cos(a), math.sin(a)))
            bones.append(bone(f"leg_{side}{n}", "body", (sx * 3, 4, z), [cube((sx * 3, 4, z - 3), (1, 1, 6))],
                              rotation=(38, yaw, 0)))  # down to the ground from a body 4 up
    return geometry("splinterling", bones, 1.2, 0.8, 0.3)


def egg_sac_model() -> dict:
    """Her egg sac: a see-through silk sac (8 x 10 x 8) on the ground, a glowing clutch inside (4 x 5 x 4), and the cut
    silk line it hung by (1 x 6 x 1). Draw it with a translucent render type (the sac's finish is ``gel``)."""
    bones = [bone("root", None, (0, 0, 0), []),
             bone("sac", "root", (0, 0, 0), [cube((0, 5, 0), (8, 10, 8))]),
             bone("clutch", "sac", (0, 5, 0), [cube((0, 5, 0), (4, 5, 4))]),
             bone("tether", "sac", (0, 10, 0), [cube((0, 13, 0), (1, 6, 1))])]
    return geometry("egg_sac", bones, 0.8, 1.1, 0.5)


def geometry(name: str, bones: list[dict], width: float, height: float, offset: float) -> dict:
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.exile_frontier.{name}", "texture_width": 64, "texture_height": 64,
                        "visible_bounds_width": width, "visible_bounds_height": height,
                        "visible_bounds_offset": [0, offset, 0]},
        "bones": bones}]}


def materials() -> dict:
    crystal = {"material": "shardglass", "finish": ["frost"], "cracks": "glass"}
    glow = {"material": "resonance", "finish": ["glow"]}
    chitin = {"material": "violet_chitin", "cracks": "resonant"}
    out = {"body": chitin, "thorax": {**chitin, "finish": ["seams"]}, "head": chitin, "eyes": glow,
           "abdomen": {**chitin, "finish": ["seams"]}, "core": glow, "fang_l": crystal, "fang_r": crystal,
           "palp_l": chitin, "palp_r": chitin, "spinneret_l": chitin, "spinneret_r": chitin}
    for name in SPIRES:
        out[name], out[name + "_core"] = crystal, glow
    for leg in legs():
        out[f"leg_{leg}_femur"] = out[f"leg_{leg}_tibia"] = chitin
        out[f"leg_{leg}_tip"], out[f"leg_{leg}_glint"] = crystal, glow
    out["crystal"], out["shard"] = glow, crystal  # the splinterling's back crystal; a splinter's body
    out["sac"], out["clutch"] = {"material": "shardglass", "finish": ["gel"]}, glow  # the egg sac and its brood
    out["tether"] = {"material": "linen"}
    return out


# -- clips ----------------------------------------------------------------------------------------------------------

def r3(v) -> list[float]:
    return [round(float(c), 3) for c in v]


def sampled(length: float, step: float, pose_at, loop) -> dict:
    """A clip as poses sampled every ``step`` seconds, each naming every bone it moves (so none falls back to rest)."""
    n = int(round(length / step))
    return {"length": length, "loop": loop,
            "keys": [{"t": round(i * step, 4), "ease": "linear", "pose": pose_at(i * step)} for i in range(n + 1)]}


def legs_pose(f) -> dict:
    """Every leg's femur, tibia and tip from ``f(leg, side_sign, pair) -> (lift, swing, knee, tip)``: lift < 0 raises
    the leg, swing > 0 carries it forward (whichever side), knee > 0 folds the shin in, tip > 0 curls the claw."""
    pose = {}
    for leg in legs():
        sign, n = SIDES[leg[0]], int(leg[1])
        lift, swing, knee, tip = f(leg, sign, n)
        pose[f"leg_{leg}_femur"] = r3([lift, sign * swing, 0])
        pose[f"leg_{leg}_tibia"] = r3([knee, 0, 0])
        pose[f"leg_{leg}_tip"] = r3([tip, 0, 0])
    return pose


def smooth(u: float) -> float:
    u = min(1.0, max(0.0, u))
    return u * u * (3 - 2 * u)


def idle(t: float) -> dict:
    w = 2 * math.pi * t / 4.0
    breathe = 1.0 + 0.025 * (0.5 - 0.5 * math.cos(w))

    def leg(name: str, sign: int, n: int):  # weight shifting: each leg eases up a little in turn
        u = (t / 4.0 - (n - 1) * 0.25 - (0.12 if sign < 0 else 0)) % 1.0
        lift = -4 * math.sin(math.pi * u / 0.18) if u < 0.18 else 0.0
        return lift, 1.5 * math.sin(w + n), -lift * 0.6, 0.0

    # Three twitches a loop, and every sway a whole number of turns in it, so the loop closes with no seam (#3130).
    twitch = lambda phase: 8 * math.exp(-((((t + phase) % (4.0 / 3)) - 0.15) / 0.06) ** 2)  # noqa: E731
    pose = {"body": {"rotation": r3([0.8 * math.sin(w), 0, 1.2 * math.sin(w / 2)]),
                     "position": r3([0, 0.4 * math.sin(w), 0])},
            "abdomen": {"rotation": r3([1.5 * math.sin(w - 0.6), 1.2 * math.sin(w - 0.4), 0]),
                        "scale": r3([breathe, breathe, breathe])},
            "head": r3([0, 3 * math.sin(w + 1.2), 0]),
            "palp_l": r3([twitch(0) - 4, 6 * math.sin(w * 2), 0]), "palp_r": r3([twitch(0.55) - 4, -6 * math.sin(w * 2 + 1), 0]),
            "fang_l": r3([0, 0, 3 * math.sin(w * 2)]), "fang_r": r3([0, 0, -3 * math.sin(w * 2)])}
    for i, name in enumerate(SPIRES):
        pose[name] = r3([2 * math.sin(w + i * 0.9), 0, 2 * math.cos(w + i * 1.3)])
    pose.update(legs_pose(leg))
    return pose


def walk(t: float) -> dict:
    period = 0.8

    def leg(name: str, sign: int, n: int):
        phase = (t / period + (0.0 if name in GAIT["a"] else 0.5)) % 1.0
        if phase < 0.5:  # swing: up and forward
            u = phase / 0.5
            return -18 * math.sin(math.pi * u), -14 + 28 * smooth(u), -10 * math.sin(math.pi * u), 0.0
        u = (phase - 0.5) / 0.5  # stance: planted, sweeping back
        return 0.0, 14 - 28 * u, 0.0, 0.0

    bob = math.sin(4 * math.pi * t / period)
    pose = {"body": {"rotation": r3([1.5 * bob, 0, 2 * math.sin(2 * math.pi * t / period)]),
                     "position": r3([0, 0.8 * abs(bob), 0])},
            "abdomen": r3([-2 * bob, 3 * math.sin(2 * math.pi * t / period - 0.8), 0]),
            "head": r3([1.5 * bob, -2 * math.sin(2 * math.pi * t / period), 0])}
    pose.update(legs_pose(leg))
    return pose


def all_legs(lift: float, swing: float, knee: float, tip: float = 0.0, only=None) -> dict:
    return legs_pose(lambda name, sign, n: (lift, swing, knee, tip) if only is None or name in only else (0, 0, 0, 0))


def shudder(t: float, amount: float, rate: float = 31.0) -> list[float]:
    return r3([amount * math.sin(rate * t), 0, amount * math.sin(rate * 1.37 * t + 1)])


def death(t: float) -> dict:
    pose: dict = {}
    sink = smooth((t - 0.2) / 2.2)
    pose["body"] = {"rotation": r3([4 * sink, 0, 6 * sink]), "position": r3([0, -15 * sink, 0])}

    def leg(name: str, sign: int, n: int):  # curling in under her, a pair at a time from the front
        u = smooth((t - 0.15 * n - (0.1 if sign < 0 else 0)) / 0.9)
        return -40 * u, -10 * u * sign, 55 * u, 30 * u

    pose.update(legs_pose(leg))
    for i, name in enumerate(SPIRES):  # the spires snap off one at a time
        u = min(1.0, max(0.0, (t - 0.9 - 0.35 * i) / 0.5))
        side = 1 if i % 2 else -1
        pose[name] = {"rotation": r3([-20 * u, 0, side * 70 * u]),
                      "position": r3([side * 6 * u, 10 * u - 34 * u * u, 4 * u]),
                      "scale": r3([1, 1, 1]) if u < 1 else r3([0, 0, 0])}
    pose["abdomen"] = r3([-6 * sink, 0, 0])
    pose["head"] = r3([14 * sink, 0, 0])
    return pose


def dropped(t: float) -> dict:
    """On her back for 4 s, legs kicking at the sky, then a roll upright. The back of her abdomen rests on the ground."""
    roll = smooth((t - 3.15) / 0.75)
    flip = 180.0 + 180.0 * roll  # ends a whole turn round, held there: snapped back to 0 it spun the long way in a frame
    lift = 38.0 * (1 - roll)  # flipped about the feet, her back would be 38 under the ground
    land = math.exp(-t * 6.0) * math.cos(t * 24) if t < 1.0 else 0.0

    def leg(name: str, sign: int, n: int):
        k = 1.0 - roll
        rate = 9.0 + n * 1.3 + (0.7 if sign < 0 else 0)
        return k * (-30 + 25 * math.sin(rate * t + n)), k * 20 * math.sin(rate * 0.8 * t + 2 * n), \
            k * (40 + 30 * math.sin(rate * t + n + 1.4)), 0.0

    pose = {"root": {"rotation": r3([0, 0, flip]), "position": r3([0, lift + 2 * land, 0])},
            "head": r3([-10 * (1 - roll), 12 * math.sin(5 * t) * (1 - roll), 0]),
            "fang_l": r3([0, 0, 12 * max(0, math.sin(11 * t))]), "fang_r": r3([0, 0, -12 * max(0, math.sin(11 * t))])}
    pose.update(legs_pose(leg))
    return pose


def shatter(t: float) -> dict:
    """At the knot: legs splay, the web's chord swells and she trembles harder, then bursts at 6 s."""
    return shattering(t, smooth(t / 1.5), 0.4 + 2.6 * smooth((t - 1.0) / 4.5), smooth((t - 5.55) / 0.45),
                      smooth((t - 3) / 2))


def burst(t: float) -> dict:
    """Phase two's shatter-run and converge (1 s, the run's 20-tick tell): the shatter in short. She tenses, her
    cracks shiver hard from the first frame, and she bursts from 0.8 s; gone on the last frame, and held so."""
    return shattering(t, smooth(t / 0.35), 1.2 + 1.8 * smooth(t / 0.8), smooth((t - 0.8) / 0.2), 0.6 * smooth(t / 0.8))


def shattering(t: float, splay: float, tremble: float, burst: float, swell: float) -> dict:
    """Her shattering pose: legs splayed by ``splay``, shaking by ``tremble``, spires swollen by ``swell``, and blown
    apart by ``burst`` (head forward, thorax up, abdomen back, gone at 1)."""
    gone = burst >= 1.0
    pose = {"body": {"rotation": shudder(t, tremble), "position": r3([0, 2 * splay + 1.5 * burst, 0])},
            "abdomen": {"rotation": r3([-8 * splay, 0, 0]), "scale": r3([1 + 0.06 * splay + 0.15 * burst] * 3)},
            "head": r3([-12 * splay, 0, 0])}
    pose.update(legs_pose(lambda name, sign, n: (10 * splay - 30 * burst, 0.0, -30 * splay, -20 * splay)))
    for i, name in enumerate(SPIRES):
        pose[name] = {"rotation": shudder(t + i, tremble * 1.5), "scale": r3([1 + 0.25 * swell] * 3)}
    for part, out in (("head", (0, 0, -1)), ("thorax", (0, 1, 0)), ("abdomen", (0, 0.4, 1))):
        entry = pose.get(part, {})
        entry = entry if isinstance(entry, dict) else {"rotation": entry}
        entry["position"] = r3([c * 14 * burst for c in out])
        entry["scale"] = r3([0, 0, 0]) if gone else r3([1 - 0.7 * burst] * 3)
        pose[part] = entry
    for leg in legs():
        pose.setdefault(f"leg_{leg}_femur", [0, 0, 0])
        femur = pose[f"leg_{leg}_femur"]
        pose[f"leg_{leg}_femur"] = {"rotation": femur, "scale": r3([0, 0, 0]) if gone else r3([1 - 0.6 * burst] * 3)}
    return pose


_GEO: dict = {}


def posed(pose: dict) -> dict[str, np.ndarray]:
    """Every bone's matrix in her built model under ``pose``, scale keys too (GeckoLib's order: move, pivot, turn,
    scale, unpivot), so a clip can keep her feet on the ground."""
    if not _GEO:
        _GEO.update(matriarch_model()["minecraft:geometry"][0])
    bones, done = {b["name"]: b for b in _GEO["bones"]}, {}

    def of(name: str) -> np.ndarray:
        if name not in done:
            b, key = bones[name], pose.get(name, {})
            key = key if isinstance(key, dict) else {"rotation": key}
            turn = [a + d for a, d in zip(b.get("rotation", [0, 0, 0]), key.get("rotation", [0, 0, 0]))]
            local = affine(b["pivot"], rot(*turn) @ np.diag(key.get("scale", [1, 1, 1])),
                           np.array(key.get("position", [0, 0, 0]), dtype=float))
            done[name] = of(b["parent"]) @ local if "parent" in b else local
        return done[name]

    return {name: of(name) for name in bones}


def lowest_foot(pose: dict) -> float:
    """How high the lowest glint's far end stands, in model pixels (0.5 at rest)."""
    mats, bones = posed(pose), {b["name"]: b for b in _GEO["bones"]}
    ends = []
    for leg in legs():
        x, y, z = bones[f"leg_{leg}_glint"]["pivot"]
        ends.append((mats[f"leg_{leg}_glint"] @ np.array([x, y, z - GLINT, 1.0]))[1])
    return min(ends)


# The reform's gathering parts: when each flies in and locks, where it comes from (the way the shatter's burst threw
# it: head forward, thorax up, abdomen back and up) and the tumble it unwinds on the way.
GATHER = (("thorax", 0.0, 0.3, (0, 16, 0), (0, 140, 30)),
          ("head", 0.06, 0.36, (0, 5, -20), (-60, 30, 0)),
          ("abdomen", 0.1, 0.44, (0, 10, 22), (70, -50, 0)))
REFORM_LOW = -11.0  # the body's drop while she gathers: sternum and core just off the ground
REFORM_TUCK = (-55.0, 6.0, 45.0, 25.0)  # legs folded up over her, as she arrives on silk


def reform(t: float) -> dict:
    """The shatter run backwards, with weight (1.5 s, 30 ticks). Thorax, head and abdomen fly back in tumbling along
    the lines the burst threw them out on, slow off the mark and fast into place, and lock together low on the
    ground (by 0.44 s). The legs grow out folded over her, unfold a pair at a time from the front (0.45 to 1.05) and
    push her up: the body rides on the lowest foot, so no foot sinks into the ground. The spires grow up out of the
    abdomen from their roots (0.9 to 1.34), she settles her weight once at the knees and flicks her fangs, and every
    part is at rest by 1.45, so the idle takes over without a jump."""
    clamp = lambda u: min(1.0, max(0.0, u))  # noqa: E731
    bump = lambda a, b: math.sin(math.pi * clamp((t - a) / (b - a)))  # noqa: E731  0 at a, 1 midway, 0 at b
    pose: dict = {}
    for part, start, end, away, tumble in GATHER:
        u = clamp((t - start) / (end - start))
        pull = 1 - u * u
        lock = 0.07 * clamp(1 - (t - end) / 0.15) if t >= end else 0.0  # a click as it seats
        size = (0.25 + 0.75 * u + lock) if t >= start else 0.0
        pose[part] = {"rotation": r3([c * pull for c in tumble]), "position": r3([c * pull for c in away]),
                      "scale": r3([size] * 3)}
    pose["head"]["rotation"][0] = round(pose["head"]["rotation"][0] - 12 * bump(0.4, 1.3), 3)  # head up as she rises
    pose["abdomen"]["rotation"][0] = round(pose["abdomen"]["rotation"][0] - 6 * bump(0.85, 1.4), 3)  # lifts for spires

    settle = bump(1.1, 1.42) ** 2  # one dip of her weight at the knees as the spires seat

    def leg(name: str, sign: int, n: int):
        u = 1 - (1 - clamp((t - 0.45 - 0.07 * (n - 1) - (0.03 if sign < 0 else 0)) / 0.32)) ** 3  # flicks open
        lift, swing, knee, tip = REFORM_TUCK
        return lift * (1 - u) - 5 * settle, swing * (1 - u), knee * (1 - u) + 10 * settle, tip * (1 - u)

    pose.update(legs_pose(leg))
    for name in legs():  # each grows out folded, front pair first, before it unfolds
        grow = smooth((t - 0.2 - 0.05 * (int(name[1]) - 1) - (0.03 if name[0] == "r" else 0)) / 0.22)
        pose[f"leg_{name}_femur"] = {"rotation": pose[f"leg_{name}_femur"], "scale": r3([grow] * 3)}

    for i, name in enumerate(SPIRES):  # from the root up: length first, a hair past, then girth
        u = clamp((t - 0.9 - 0.06 * i) / 0.2)
        length = 1 + 2.2 * (u - 1) ** 3 + 1.2 * (u - 1) ** 2 if u > 0 else 0.0
        girth = 0.5 + 0.5 * (1 - (1 - u) ** 3) if u > 0 else 0.0
        pose[name] = {"rotation": r3([0, 0, 0]), "scale": r3([girth, length, girth])}
    flick = 22 * bump(1.18, 1.45)
    pose["fang_l"], pose["fang_r"] = r3([0, 0, -flick]), r3([0, 0, flick])

    pose["body"] = {"rotation": r3([-4 * bump(0.5, 1.15), 0, 0]), "position": [0, 0, 0]}
    height = 0.5 - lowest_foot(pose)  # what lifts the lowest foot to where it stands at rest
    pose["body"]["position"] = r3([0, min(2.0, max(REFORM_LOW, height)), 0])
    return pose


def keyed(length: float, keys: list[tuple], loop=False) -> dict:
    return {"length": length, "loop": loop, "keys": [{"t": t, "ease": e, "pose": p} for t, e, p in keys]}


def volley() -> dict:
    rear = {"abdomen": [32, 0, 0], "body": {"rotation": [-6, 0, 0], "position": [0, -1.5, 1]}, "head": [-10, 0, 0],
            **all_legs(-8, 4, 6, only=("l1", "r1")), **{n: [-12, 0, 0] for n in SPIRES}}
    kick = {**rear, "abdomen": [40, 0, 0], "body": {"rotation": [-2, 0, 0], "position": [0, -1, 2.5]},
            **{n: [8, 0, 0] for n in SPIRES}}
    return keyed(1.5, [(0.0, "linear", {}), (0.85, "in_out", rear), (1.0, "in_cubic", rear),
                       (1.06, "out", kick), (1.5, "in_out", {})])


def pluck() -> dict:
    reach = {"leg_l1_femur": [-60, 25, 0], "leg_l1_tibia": [-50, 0, 0], "leg_l1_tip": [-20, 0, 0],
             "body": {"rotation": [-4, -6, 3], "position": [0, 0.5, 0]}, "head": [-12, 10, 0]}
    draw = {"leg_l1_femur": [-55, -22, 0], "leg_l1_tibia": [-15, 0, 0], "leg_l1_tip": [25, 0, 0],
            "body": {"rotation": [-2, 6, -4], "position": [0, 0, 1.5]}, "head": [-8, -6, 0],
            "abdomen": [4, -6, 0], **all_legs(4, -4, -4, only=("r1", "r2", "l2", "l3"))}
    snap = {"leg_l1_femur": [-58, 32, 0], "leg_l1_tibia": [-45, 0, 0], "leg_l1_tip": [-25, 0, 0],
            "body": {"rotation": [-4, -8, 2], "position": [0, 0, -1]}, "head": [-14, 12, 0]}
    return keyed(1.85, [(0.0, "linear", {}), (0.35, "out_back", reach), (0.5, "in_out", reach),
                        (1.45, "in_quad", draw), (1.55, "out", snap), (1.85, "in_out", {})])


def drop_bite() -> dict:
    tuck = {**all_legs(-55, 6, 45, 25), "body": {"rotation": [0, 0, 0], "position": [0, 4, 0]},
            "head": [8, 0, 0], "abdomen": [-6, 0, 0]}
    land = {**all_legs(14, -6, -18, -6), "body": {"rotation": [6, 0, 0], "position": [0, -5, 0]},
            "head": {"rotation": [-18, 0, 0], "position": [0, 0, -1]}, "abdomen": [8, 0, 0],
            "fang_l": [0, 0, -30], "fang_r": [0, 0, 30]}
    bite = {**land, "head": {"rotation": [16, 0, 0], "position": [0, -1, -3]}, "fang_l": [0, 0, 28],
            "fang_r": [0, 0, -28], "body": {"rotation": [8, 0, 0], "position": [0, -4, -1]}}
    return keyed(2.25, [(0.0, "linear", {}), (0.5, "in_out", {**tuck, "head": [-6, 0, 0]}), (1.25, "in_out", tuck),
                        (1.62, "in_quad", tuck), (1.68, "out", land), (1.78, "in_cubic", bite),
                        (1.95, "out", {**bite, "fang_l": [0, 0, 6], "fang_r": [0, 0, -6]}), (2.25, "in_out", {})])


def bite() -> dict:
    rear = {"head": {"rotation": [-16, 0, 0], "position": [0, 0.5, 1]}, "fang_l": [0, 0, -32], "fang_r": [0, 0, 32],
            "body": {"rotation": [-4, 0, 0], "position": [0, 0.5, 1]}, **all_legs(-10, 6, 6, only=("l1", "r1"))}
    strike = {"head": {"rotation": [14, 0, 0], "position": [0, -1, -3]}, "fang_l": [0, 0, 26], "fang_r": [0, 0, -26],
              "body": {"rotation": [6, 0, 0], "position": [0, -1, -2]}}
    return keyed(0.6, [(0.0, "linear", {}), (0.25, "in_out", rear), (0.32, "in_cubic", strike), (0.6, "in_out", {})])


def stagger() -> dict:
    """Struck hard (a leg snapped off, her finisher broken): her body jolts back and rears, legs splayed to catch it,
    fangs and palps flung wide and the spires whipped back; she sags over her feet, then gathers herself."""
    jolt = {**all_legs(-7, -8, 9, 3), "body": {"rotation": [-10, 0, 5], "position": [0, 0, 3]},
            "head": {"rotation": [-18, 8, 0], "position": [0, 0.5, 1]}, "abdomen": [12, -6, 0],
            "fang_l": [0, 0, -24], "fang_r": [0, 0, 24], "palp_l": [-16, 10, 0], "palp_r": [-16, -10, 0],
            **{n: [-10, 0, 0] for n in SPIRES}}
    sag = {**all_legs(-4, -4, 5, 2), "body": {"rotation": [4, 0, -3], "position": [0, 0, 1]}, "head": [10, -4, 0],
           "abdomen": [-4, 4, 0], **{n: [6, 0, 0] for n in SPIRES}}
    for pose in (jolt, sag):  # her lowest foot stays on the ground: the body drops only as far as the splay lets it
        pose["body"]["position"][1] = round(pose["body"]["position"][1] + 0.5 - lowest_foot(pose), 3)
    return keyed(0.9, [(0.0, "linear", {}), (0.12, "out", jolt), (0.45, "in_out", sag), (0.9, "in_out", {})])


def lay() -> dict:
    dip = {"abdomen": {"rotation": [-22, 0, 0], "scale": [1.04, 0.97, 1.06]}, "spinneret_l": [-20, 0, 0],
           "spinneret_r": [-20, 0, 0], "body": {"rotation": [3, 0, 0], "position": [0, -1, 0]},
           **all_legs(6, -4, -6, only=("l4", "r4", "l3", "r3"))}
    return keyed(1.0, [(0.0, "linear", {}), (0.45, "in_out", dip), (0.6, "out", {**dip, "abdomen": [-26, 0, 0]}),
                       (1.0, "in_out", {})])


def restring() -> dict:
    aim = {"abdomen": [24, 28, 0], "spinneret_l": [18, 10, 0], "spinneret_r": [18, 10, 0],
           "body": {"rotation": [-3, -10, 0], "position": [0, 0, 0]}, "head": [6, -12, 0]}
    fire = {**aim, "abdomen": [30, 32, 0], "body": {"rotation": [-1, -12, 0], "position": [0, 0, -1.5]}}
    return keyed(2.2, [(0.0, "linear", {}), (0.6, "in_out", aim), (1.9, "in_out", {**aim, "abdomen": [26, 26, 0]}),
                       (2.0, "in_cubic", aim), (2.04, "out", fire), (2.2, "in_out", aim)])


FRONT, REAR = ("l1", "r1", "l2", "r2"), ("l3", "r3", "l4", "r4")
FANGS_OPEN = {"fang_l": [0, 0, -34], "fang_r": [0, 0, 34]}


def pounce() -> dict:
    """A crouch tell (1.0 s), then the spring at 1.1 s, held in the air until ``land`` takes over."""
    crouch = {**all_legs(12, -6, -16, -4), "body": {"rotation": [5, 0, 0], "position": [0, -4, 2]},
              "head": [6, 0, 0], "abdomen": [-6, 0, 0]}
    spring = {**all_legs(-35, 22, 20, 10, only=FRONT), **all_legs(-10, -25, -35, -10, only=REAR), **FANGS_OPEN,
              "body": {"rotation": [-12, 0, 0], "position": [0, 3, -2]}, "head": [-14, 0, 0], "abdomen": [10, 0, 0]}
    return keyed(1.4, [(0.0, "linear", {}), (0.75, "in_out", crouch),
                       (1.0, "in_cubic", {**crouch, "body": {"rotation": [6, 0, 0], "position": [0, -4.5, 2.5]}}),
                       (1.1, "out", spring), (1.4, "in_out", {**spring, "head": [-18, 0, 0]})], "hold")


def land() -> dict:
    hit = {**all_legs(14, -6, -18, -6), "body": {"rotation": [6, 0, 0], "position": [0, -5, 0]}, "head": [-8, 0, 0],
           "abdomen": [8, 0, 0]}
    return keyed(0.5, [(0.0, "linear", {"body": {"rotation": [-8, 0, 0], "position": [0, 1, -1]}}),
                       (0.08, "out", hit), (0.5, "in_out", {})])


def spit() -> dict:
    """The head rears and the fangs flare through the tell (1.0 s), then a jolt forward as the glob leaves."""
    rear = {"head": {"rotation": [-22, 0, 0], "position": [0, 1, 1.5]}, "fang_l": [0, 0, -40], "fang_r": [0, 0, 40],
            "body": {"rotation": [-6, 0, 0], "position": [0, 1, 1.5]}, "abdomen": [6, 0, 0],
            **all_legs(-12, 6, 8, only=("l1", "r1"))}
    jolt = {"head": {"rotation": [10, 0, 0], "position": [0, -0.5, -2.5]}, **FANGS_OPEN,
            "body": {"rotation": [4, 0, 0], "position": [0, -0.5, -1.5]}}
    return keyed(1.3, [(0.0, "linear", {}), (0.8, "in_out", rear), (1.0, "in_cubic", {**rear, "head": [-25, 0, 0]}),
                       (1.05, "out", jolt), (1.3, "in_out", {})])


def web_shot() -> dict:
    """The abdomen curls under her and the spinnerets aim forward through the tell (1.0 s), then a jolt back."""
    curl = {"abdomen": [-48, 0, 0], "spinneret_l": [-40, 0, 0], "spinneret_r": [-40, 0, 0], "head": [8, 0, 0],
            "body": {"rotation": [-8, 0, 0], "position": [0, 2, 0]}, **all_legs(6, 0, -8, only=REAR)}
    fire = {**curl, "abdomen": [-40, 0, 0], "spinneret_l": [-30, 0, 0], "spinneret_r": [-30, 0, 0],
            "body": {"rotation": [-6, 0, 0], "position": [0, 2, 1.5]}}
    return keyed(1.3, [(0.0, "linear", {}), (0.8, "in_out", curl), (1.0, "in_cubic", {**curl, "abdomen": [-52, 0, 0]}),
                       (1.04, "out", fire), (1.3, "in_out", {})])


def arrive(t: float) -> dict:
    """Down from ten blocks up on a silk line (2.6 s), legs unfolding as she lands, then six lines strung to the walls,
    each with the abdomen turned to its wall and a jolt as it fires (3.8 s on, every 0.35 s)."""
    fall = smooth(t / 2.6)
    open_ = smooth((t - 2.2) / 0.9)
    spin = math.sin(t * 1.6) * 25 * (1 - fall)
    pose: dict = {"root": {"rotation": r3([0, spin, 0]), "position": r3([0, 160 * (1 - fall) ** 1.6, 0])}}
    land = math.exp(-(t - 2.6) * 7) * math.sin((t - 2.6) * 22) if t >= 2.6 else 0.0
    pose["body"] = {"rotation": r3([2 * land, 0, 0]), "position": r3([0, -2.5 * max(0, land), 0])}
    pose.update(legs_pose(lambda name, sign, n: (-55 * (1 - open_) + 4 * land, 6 * (1 - open_),
                                                 45 * (1 - open_), 25 * (1 - open_))))
    aim_yaw, kick = 0.0, 0.0
    for i in range(6):
        at = 3.8 + 0.35 * i
        if t >= at - 0.3:
            aim_yaw = 45 * math.sin(i * 2.1 + 0.5)
        if at <= t < at + 0.25:
            kick = math.exp(-(t - at) * 18)
    strung = smooth((t - 3.4) / 0.3) * (1 - smooth((t - 5.9) / 0.1))
    pose["abdomen"] = r3([(18 + 8 * kick) * strung, aim_yaw * strung, 0])
    pose["head"] = r3([-10 * (1 - open_), 0, 0])
    return pose


def matriarch_choreo() -> dict:
    springs = {"palp_l": {"driver": "head", "stiffness": 70, "damping": 7, "gain": 0.1, "limit": 14},
               "palp_r": {"driver": "head", "stiffness": 70, "damping": 7, "gain": 0.1, "limit": 14}}
    for i, name in enumerate(SPIRES):  # the spires trail the abdomen's turns a little, each its own pace
        springs[name] = {"driver": "abdomen", "stiffness": 90 + 20 * i, "damping": 6, "gain": 0.08, "limit": 10,
                         "except": ["shatter", "burst", "reform", "death"]}
    clips = {"idle": sampled(4.0, 0.1, idle, True), "walk": sampled(0.8, 0.05, walk, True),
             "volley": volley(), "pluck": pluck(), "drop_bite": drop_bite(), "bite": bite(), "stagger": stagger(),
             "dropped": sampled(4.0, 0.05, dropped, False), "lay": lay(),
             "shatter": sampled(6.0, 0.05, shatter, "hold"), "reform": sampled(1.5, 0.05, reform, False),
             "burst": sampled(1.0, 0.05, burst, "hold"),
             "restring": restring(), "arrive": sampled(6.0, 0.05, arrive, False),
             "death": sampled(3.0, 0.05, death, "hold"), "pounce": pounce(), "land": land(), "spit": spit(),
             "web_shot": web_shot(),
             # Under her web: the whole of her upside down, feet up at the strand 3 blocks over her entity's feet.
             # Its own controller plays it under every other clip (none of hers moves the root while she hangs).
             "hang": keyed(1.0, [(0.0, "linear", {"root": {"rotation": [0, 0, 180], "position": [0, 48, 0]}}),
                                 (1.0, "linear", {"root": {"rotation": [0, 0, 180], "position": [0, 48, 0]}})], True)}
    return {"model": "splinter_matriarch", "fps": 20, "springs": springs, "clips": clips}


def splinterling_choreo() -> dict:
    names = [f"leg_{s}{n}" for s in SIDES for n in (1, 2, 3, 4)]

    def skitter(t: float) -> dict:
        pose = {"body": {"rotation": r3([0, 0, 3 * math.sin(2 * math.pi * t / 0.3)]),
                         "position": r3([0, 0.3 * abs(math.sin(2 * math.pi * t / 0.3)), 0])}}
        for i, name in enumerate(names):
            phase = 2 * math.pi * (t / 0.3 + (0.5 if (i % 2) ^ (name[4] == "r") else 0))
            sign = SIDES[name[4]]
            pose[name] = r3([-12 * max(0.0, math.sin(phase)), sign * 18 * math.cos(phase), 0])
        return pose

    def rest(t: float) -> dict:
        w = 2 * math.pi * t / 2.0
        pose = {"body": {"rotation": r3([0, 0, 0]), "position": r3([0, 0.2 * math.sin(w), 0])},
                "head": r3([0, 8 * math.sin(w / 2), 0]), "crystal": {"scale": r3([1 + 0.08 * math.sin(w)] * 3)}}
        for i, name in enumerate(names):
            pose[name] = r3([-3 * max(0.0, math.sin(w + i)), 0, 0])
        return pose

    bite_clip = keyed(0.5, [(0.0, "linear", {}), (0.2, "in_out", {"head": [-20, 0, 0], "body": [-8, 0, 0]}),
                            (0.27, "in_cubic", {"head": {"rotation": [18, 0, 0], "position": [0, -0.5, -1.5]},
                                                "body": [6, 0, 0]}),
                            (0.5, "in_out", {})])
    return {"model": "splinterling", "fps": 20,
            "clips": {"idle": sampled(2.0, 0.1, rest, True), "walk": sampled(0.3, 0.05, skitter, True),
                      "bite": bite_clip}}


def egg_sac_choreo() -> dict:
    """``pulse``: a soft throb, the clutch swelling inside (1.5 s, looped). ``hatch``: it swells and shivers, bursts flat
    at 0.7 s and is gone by 0.8 (held there), as the brood spills out."""
    def throb(t: float) -> dict:
        s = 0.5 - 0.5 * math.cos(2 * math.pi * t / 1.5)
        return {"sac": {"scale": r3([1 + 0.04 * s, 1 + 0.03 * s, 1 + 0.04 * s])}, "clutch": {"scale": r3([1 + 0.15 * s] * 3)}}

    swell = {"sac": {"rotation": [0, 0, 4], "scale": [1.12, 1.1, 1.12]}, "clutch": {"scale": [1.3, 1.3, 1.3]}}
    hatch = keyed(1.0, [(0.0, "linear", {}), (0.55, "in_quad", swell),
                        (0.62, "linear", {**swell, "sac": {"rotation": [0, 0, -4], "scale": [1.15, 1.12, 1.15]}}),
                        (0.7, "out", {"sac": {"scale": [1.35, 0.55, 1.35]}, "clutch": {"scale": [0.4, 0.4, 0.4]},
                                      "tether": [0, 0, 40]}),
                        (0.8, "in_quad", {"sac": {"scale": [0, 0, 0]}}), (1.0, "linear", {"sac": {"scale": [0, 0, 0]}})],
                  "hold")
    return {"model": "egg_sac", "fps": 20, "clips": {"pulse": sampled(1.5, 0.1, throb, True), "hatch": hatch}}


def main() -> None:
    files = {"splinter_matriarch.geo.json": matriarch_model(), "splinterling.geo.json": splinterling_model(),
             "egg_sac.geo.json": egg_sac_model(), "splinter_matriarch.materials.json": materials(),
             "splinter_matriarch.animation.json": {"format_version": "1.8.0", "animations": {}},
             "splinter_matriarch.choreo.json": matriarch_choreo(), "splinterling.choreo.json": splinterling_choreo(),
             "egg_sac.choreo.json": egg_sac_choreo()}
    for name, data in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    main()
