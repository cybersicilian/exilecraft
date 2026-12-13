#!/usr/bin/env python3
"""The Thrummother's clips and her guard drone's, as key poses for ``anim.py`` (docs/bosses/04-thrummother.md
§ Animations). Writes ``thrummother.choreo.json`` and ``thrummother_drone.choreo.json`` beside this file; then
``bosses.py --only thrummother`` bakes them into the mod.

Signs (``geo_preview.rot``, GeckoLib's view): +x tips a bone's front down; a wing folded at rest
(``thrummother_build.WING_REST``) spreads by turning y back toward 0 (left +, right -) and beats on z (side s lifts
with z = -s x a); a leg on side s (+1 left) lifts with z = s x a off its rest splay and swings forward with y = -s x a. The abdomen is a chain: each segment turns 1.4 times
as far as the one ahead, so a waggle of 25 degrees at segment 4 starts at 9 at segment 1.

Clips: ``idle`` (2 s), ``walk`` (1 s), ``fly`` (0.2 s blur), ``summon`` (she crawls out of the royal comb, 2 s),
``dance_turn`` (0.5), ``buzz`` (0.4; ``buzz_fast`` 0.3 for phase 2), ``launch`` (0.6), ``charge_windup`` (1.5),
``charge_turn`` (1.0), ``thrum`` (1.5), ``pipe`` (1.0), ``fan`` (5.0), ``swarming`` (5.0), ``stagger`` (0.6, a leg
lost), ``death`` (3.0, held).
The drone: ``idle`` (hover), ``dart_windup`` (0.6), ``dart`` (0.4), ``death`` (1.0).
"""
from __future__ import annotations

import json
import math
import os

HERE = os.path.dirname(os.path.abspath(__file__))
from thrummother_build import WING_REST  # noqa: E402  (beside this file)

SIDES = {"l": 1, "r": -1}
LEGS = ("front", "mid", "hind")
STRIDE = 15.0  # a walking leg's swing at the hip, degrees either way
SEG = (9.1, 12.8, 17.9, 25.0)  # waggle per abdomen segment, degrees, out to 25 at the fourth


def key(t: float, pose: dict, ease: str = "in_out") -> dict:
    return {"t": round(t, 4), "ease": ease, "pose": pose}


def clip(length: float, keys: list[dict], loop=False) -> dict:
    return {"length": round(length, 4), "loop": loop, "keys": keys}


def merge(*poses: dict) -> dict:
    out: dict = {}
    for p in poses:
        for bone, v in p.items():
            if bone in out and isinstance(out[bone], list) and isinstance(v, list):
                out[bone] = [round(a + b, 3) for a, b in zip(out[bone], v)]
            else:
                out[bone] = v
    return out


def wings(spread: float, flap: float = 0.0, hind_lag: float = 0.6) -> dict:
    """``spread`` 0 folded back over the abdomen (thrummother_build.WING_REST), 1 straight out to the side; ``flap``
    degrees up (+) or down. A left wing turns out with +y and lifts with -z; the right mirrors it."""
    pose = {}
    for s, k in SIDES.items():
        for kind, lag in (("forewing", 1.0), ("hindwing", hind_lag)):
            fold = -WING_REST[kind][1]
            pose[f"{kind}_{s}"] = [0.0, round(k * fold * spread, 3), round(-k * flap * lag, 3)]
    return pose


def waggle(a: float) -> dict:
    """The abdomen chain swung ``a`` (-1 to 1) of a full waggle; the glow stripes ride their segments."""
    return {f"abdomen_{i + 1}": [0.0, round(SEG[i] * a, 3), 0.0] for i in range(4)}


def curl(deg: float) -> dict:
    """The abdomen curled under by ``deg`` at segment 1, more down the chain."""
    return {f"abdomen_{i + 1}": [round(-deg * (0.6 + 0.2 * i), 3), 0.0, 0.0] for i in range(4)}


def legs(phase: float, lift: float = 18.0, swing: float = 16.0, tuck: float = 0.0) -> dict:
    """A tripod gait at ``phase`` (0-1): front and hind of one side with the middle of the other. ``tuck`` folds
    every leg up under the body (flight)."""
    pose = {}
    for s, k in SIDES.items():
        for i, leg in enumerate(LEGS):
            group = (i % 2 == 0) == (k > 0)
            p = (phase + (0.0 if group else 0.5)) % 1.0
            up = max(0.0, -math.sin(p * 2 * math.pi)) * lift  # lifted through the swing forward, planted sweeping back
            fwd = math.cos(p * 2 * math.pi) * swing
            pose[f"leg_{leg}_{s}"] = [round(-tuck, 3), round(-k * fwd, 3), round(k * (up + tuck * 0.5), 3)]
            if tuck:
                pose[f"tibia_{leg}_{s}"] = [0.0, 0.0, round(-k * tuck, 3)]
    return pose


def rise(px: float, pitch: float = 0.0) -> dict:
    return {"thorax": {"rotation": [round(pitch, 3), 0.0, 0.0], "position": [0.0, round(px, 3), 0.0]}}


def antennae(x: float, y: float = 0.0) -> dict:
    return {"antenna_l": [x, y, 0.0], "antenna_r": [x, -y, 0.0]}


def queen() -> dict:
    clips: dict = {}
    clips["idle"] = clip(2.0, [
        key(0.0, merge(wings(0.0), antennae(0, 10))),
        key(0.5, merge(wings(0.05, 4), antennae(-4, 0), {"abdomen_2": {"position": [0, 0, 0.5]}})),
        key(1.0, merge(wings(0.0), antennae(0, -10))),
        key(1.5, merge(wings(0.05, 4), antennae(-4, 0), {"abdomen_2": {"position": [0, 0, 0.5]}})),
        key(2.0, merge(wings(0.0), antennae(0, 10)))], loop=True)
    # Three strides a second, each foot planted for a sixth of a second and swept back STRIDE degrees either way: its
    # reach then covers the 7 px the body walks in that time (0.25 speed, 44 px/s), so the feet hold the floor. A wider
    # swing puts each tibia through the leg behind it.
    clips["walk"] = clip(1.0, [key(i / 24, merge(legs(i / 8, 12.0, STRIDE), waggle(0.16 * math.sin(i / 12 * 2 * math.pi))),
                               "linear") for i in range(25)], loop=True)
    clips["fly"] = clip(0.2, [
        key(0.0, merge(wings(1.0, 40), legs(0, 0, 0, 30), rise(16)), "linear"),
        key(0.1, merge(wings(1.0, -40), legs(0, 0, 0, 30), rise(16.5)), "linear"),
        key(0.2, merge(wings(1.0, 40), legs(0, 0, 0, 30), rise(16)), "linear")], loop=True)
    clips["summon"] = clip(2.0, [
        key(0.0, merge(rise(-14, 50), curl(20), antennae(30), wings(0.0))),
        key(0.6, merge(rise(-6, 30), curl(12), antennae(-10, 15), legs(0.25, 24, 20))),
        key(1.2, merge(rise(-1, 10), curl(4), antennae(-15, -15), legs(0.75, 24, 20))),
        key(1.6, merge(rise(0), wings(0.6, 20), antennae(-20))),
        key(2.0, merge(wings(0.0), antennae(0)))], loop="hold")
    clips["dance_turn"] = clip(0.5, [
        key(0.0, {}),
        key(0.25, merge(antennae(25), {"head": [15, 0, 0]}, legs(0.3, 10, 10))),
        key(0.5, merge(antennae(30), {"head": [10, 0, 0]}))])
    for name, length in (("buzz", 0.4), ("buzz_fast", 0.3)):
        q = length / 4
        clips[name] = clip(length, [
            key(0.0, merge(antennae(30), wings(0.1, 6))),
            key(q, merge(antennae(30), waggle(-1.0), wings(0.1, -6)), "out"),
            key(2 * q, merge(antennae(30), waggle(0.0), wings(0.1, 6))),
            key(3 * q, merge(antennae(30), waggle(1.0), wings(0.1, -6)), "out"),
            key(length, merge(antennae(30), wings(0.1, 0)))])
    cells_up = {f"royal_cell_{c}": {"position": [0, 1, 0]} for c in ("l1", "l2", "r1")}
    clips["launch"] = clip(0.6, [
        key(0.0, {}),
        key(0.15, merge(cells_up, {"mantle": [-6, 0, 0]}, wings(0.4, 15)), "out"),
        key(0.6, merge(wings(0.1)))])
    # She lifts off before she curls: the abdomen swings down under her as it curls, and at the old 8 to 10 px it
    # went 17 px into the floor (#3093). She rises clear of it, then leans in and settles to the plan's height.
    clips["charge_windup"] = clip(1.5, [
        key(0.0, {}),
        key(0.4, merge(rise(25, -5), wings(1.0, 30), curl(15), legs(0, 0, 0, 20))),
        key(0.45, merge(rise(26, -5), wings(1.0, -30), curl(18), legs(0, 0, 0, 25)), "linear"),
        key(0.5, merge(rise(27, -5), wings(1.0, 30), curl(20), legs(0, 0, 0, 25)), "linear"),
        key(1.2, merge(rise(18, 15), wings(1.0, -30), curl(30), {"head": [15, 0, 0]}, legs(0, 0, 0, 30))),
        key(1.25, merge(rise(18, 15), wings(1.0, 30), curl(30), {"head": [15, 0, 0]}, legs(0, 0, 0, 30)), "linear"),
        key(1.5, merge(rise(18, 18), wings(1.0, -30), curl(32), {"head": [15, 0, 0]}, legs(0, 0, 0, 30)), "linear")],
        loop="hold")
    clips["charge_turn"] = clip(1.0, [
        key(0.0, merge(rise(16, 18), wings(1.0, 30), curl(30), legs(0, 0, 0, 30))),
        key(0.3, merge(rise(10, -10), wings(1.0, -30), waggle(-1.6), legs(0.5, 30, 25)), "out"),
        key(0.6, merge(rise(6, -5), wings(1.0, 30), waggle(1.0), legs(0.0, 30, 25))),
        key(1.0, merge(rise(4), wings(0.6, 10)))])
    jitter = [key(i * 0.1, merge(wings(-0.15, -8), {"thorax": {"position": [0.5 * (-1) ** i, 0, 0]}},
                                 {"shard": {"scale": [1 + 0.03 * i, 1 + 0.03 * i, 1 + 0.03 * i]}}), "linear")
              for i in range(15)]
    clips["thrum"] = clip(1.5, [key(0.0, {})] + jitter[1:] + [
        key(1.5, merge(wings(0.9, 25), {"shard": {"scale": [1.1, 1.1, 1.1]}}), "out")])
    clips["pipe"] = clip(1.0, [
        key(0.0, {}),
        key(0.3, merge({"head": [-25, 0, 0]}, antennae(-40), wings(0.2, 10))),
        key(0.45, merge({"head": [-25, 0, 0]}, antennae(-40), {"thorax": {"position": [0, 0.6, 0]}}), "linear"),
        key(0.55, merge({"head": [-25, 0, 0]}, antennae(-40), {"thorax": {"position": [0, -0.4, 0]}}), "linear"),
        key(0.8, merge({"head": [-20, 0, 0]}, antennae(-30))),
        key(1.0, {})])
    fan = [key(0.0, {}), key(1.5, merge(wings(1.15, 0), legs(0, 0, 0, -8), {"head": [10, 0, 0]})),
           key(2.0, merge(wings(1.15, 0), legs(0, 0, 0, -8)))]
    t = 2.0
    swing = 1
    while t < 4.8:
        t = round(t + 0.3, 2)
        fan.append(key(t, merge(wings(1.15, 60 * swing), legs(0, 0, 0, -8))))
        swing = -swing
    fan.append(key(5.0, merge(wings(0.3, 0))))
    clips["fan"] = clip(5.0, fan)
    cracked = {f"royal_cell_{c}": {"scale": [0, 0, 0]} for c in ("l1", "l2", "r1")}
    clips["swarming"] = clip(5.0, [
        key(0.0, {}),
        # Reared this far back her abdomen's end was 6 px under the comb (#3093): she lifts 13 px, not 6.
        key(0.6, merge(rise(13, -40), {"head": [-30, 0, 0]}, antennae(-40), curl(-20), wings(0.6, 20))),
        key(1.0, merge(rise(13, -42), {"head": [-30, 0, 0]}, antennae(-40), curl(-22), wings(1.0, 40))),
        # The wings stay up and spread over the pour; they had swept down over a second and snapped back up in a
        # frame at 1.95 s (80 degrees, the animation audit), which read as a twitch, not a beat.
        key(1.95, merge(rise(13, -42), curl(-22), wings(1.0, 30), cells_up)),
        key(2.0, merge(rise(13, -42), curl(-22), wings(1.0, 30), cracked), "linear"),
        key(4.0, merge(rise(13, -38), curl(-18), wings(1.0, 20), cracked)),
        key(5.0, merge(cracked, wings(0.3)))], loop="hold")
    # A leg breaks off at the knee (ThrumRig.LIMBS): she flinches down onto the side that gave, wings flaring.
    clips["stagger"] = clip(0.6, [
        key(0.0, {}),
        key(0.12, merge(rise(-2, 5), wings(0.5, 25), antennae(18, 10), curl(-5)), "out"),
        key(0.3, merge(rise(-1, -3), wings(0.3, -10), antennae(-8, -6), curl(-2))),
        key(0.6, {})])
    clips["death"] = clip(3.0, [
        key(0.0, {}),
        key(1.0, merge(rise(-4, 8), wings(0.4, -20), antennae(40))),
        key(2.0, merge(rise(-8, 4), wings(0.6, -35), antennae(60),
                       {f"abdomen_{i}": {"position": [0, 0, -2]} for i in range(2, 5)})),
        key(3.0, merge(rise(-9, 2), wings(0.6, -40), antennae(65), {"shard": {"scale": [0.9, 0.9, 0.9]}},
                       {f"abdomen_{i}": {"position": [0, 0, -2]} for i in range(2, 5)}))], loop="hold")
    springs = {f"antenna_tip_{s}": {"driver": f"antenna_{s}", "stiffness": 60, "damping": 6, "gain": 0.12,
                                    "limit": 20, "except": ["fly", "buzz_fast"]} for s in SIDES}
    springs.update({f"royal_cell_{c}": {"driver": "mantle", "stiffness": 90, "damping": 7, "gain": 0.08,
                                        "limit": 12, "except": ["swarming"]} for c in ("l1", "l2", "r1")})
    return {"model": "thrummother", "fps": 20, "springs": springs, "clips": clips}


def drone() -> dict:
    def flap(a, extra=None):
        p = {"drone_wing_l": [0, 0, a], "drone_wing_r": [0, 0, -a]}
        p.update(extra or {})
        return p

    clips = {
        "idle": clip(0.2, [key(0.0, flap(45, {"drone_body": {"position": [0, 0, 0]}}), "linear"),
                           key(0.1, flap(-45, {"drone_body": {"position": [0, 0.4, 0]}}), "linear"),
                           key(0.2, flap(45, {"drone_body": {"position": [0, 0, 0]}}), "linear")], loop=True),
        "dart_windup": clip(0.6, [key(0.0, flap(45)),
                                  key(0.3, flap(-45, {"drone_body": [-25, 0, 0], "drone_abdomen": [-35, 0, 0]})),
                                  key(0.6, flap(45, {"drone_body": [-30, 0, 0], "drone_abdomen": [-45, 0, 0]}))]),
        "dart": clip(0.4, [key(0.0, flap(45, {"drone_body": [-30, 0, 0], "drone_abdomen": [-45, 0, 0]})),
                           key(0.1, flap(-45, {"drone_body": [15, 0, 0], "drone_abdomen": [40, 0, 0]}), "out"),
                           key(0.4, flap(45))]),
        "death": clip(1.0, [key(0.0, {}), key(1.0, flap(-20, {"drone_body": [0, 0, 180],
                                                             "drone_root": {"position": [0, -2, 0]}}))], loop="hold"),
    }
    return {"model": "thrummother_drone", "fps": 20, "springs": {}, "clips": clips}


if __name__ == "__main__":
    for data in (queen(), drone()):
        path = os.path.join(HERE, data["model"] + ".choreo.json")
        with open(path, "w") as f:
            json.dump(data, f, indent=1)
            f.write("\n")
        print(path, len(data["clips"]), "clips")
