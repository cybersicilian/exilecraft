#!/usr/bin/env python3
"""Build the Concord Engine's drafts from its plan (docs/bosses/25-concord-engine.md § Model and § Animations, #2074).

    python3 tools/textures/boss_drafts/concord_engine_rig.py && python3 tools/textures/bosses.py --only concord_engine

The three engines (the Sapper Leviathan, the Crane Foreman, the Iron Harrier) are their own entities in the Concord's
fight, yoked and drawn by their own models (``boss/concord/Muster``). This model is what couples them, and only that:
the hardware between the engines, standing on the crane's footing on the worm's collar.

Writes ``concord_engine.geo.json``, ``.materials.json``, an empty ``.animation.json`` (every clip is choreographed
here), ``.choreo.json`` and ``.effects.json`` beside this file. Safe to run again. Model pixels, y up, the crane's
footing at 0, front -z (toward the worm's head).

- ``bedplate`` (COUPLING 1): a riveted bronze plate under the crane's footing, a locking ring round it, four bolts
  (``bolt_0..3``) down into the collar. ``bolts_glow``: the bolts' collars, lit while an overreach has bared them.
  ``bedplate_glow``: its lamp, on the plate's front edge.
- ``reins`` (COUPLING 2): a yoke bar before the crane and two control chains from it, forward and down to the worm's
  jaw hinges (``rein_l`` / ``rein_r``). ``reins_glow``: its lamp, on the yoke.
- ``perch`` (COUPLING 3): the perch bar and its clamp at the mast's top, 9.5 blocks over the footing, the jess line
  coiled beside it (``perch_clamp``, ``jess``). ``perch_glow``: its lamp, under the bar.
- ``f_hoist_0..3`` (on ``root``): the yard's hoist chains, hung from far above onto the bedplate's corners; the game
  shows them only in ``summon``, ``couple`` and ``split``.

A coupling's lamp is lit while it is locked and dark sprung or cold: the game sets that (``ConcordEngineGeoModel``),
not a clip.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube, ring, rod  # noqa: E402
from geo_rig import blip, bone, geometry, ramp, sampled, turn, wave, write  # noqa: E402

MODEL = "concord_engine"
P = "exile_frontier:concord_engine/"
S = "exile_frontier:boss.concord_engine."
STEP = 0.05
PLATE = 28.0                     # the bedplate's half width
BOLTS = ((-22.0, -22.0), (22.0, -22.0), (-22.0, 22.0), (22.0, 22.0))
YOKE = (0.0, 40.0, -34.0)        # the reins' yoke, before the crane's slew ring
JAW = (26.0, -34.0, -118.0)      # the left rein's end at the worm's jaw hinge (x mirrored for the right)
PERCH = (0.0, 152.0, 0.0)        # the mast's top: ConcordEngineEntity.MAST_UP blocks over the footing
HOIST_TOP, HOIST_LEN = 300.0, 150.0
SIDES = {"l": 1, "r": -1}


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []),
             bone("bedplate", "root", (0, 0, 0),
                  [cube((0, -2, 0), (2 * PLATE, 4, 2 * PLATE)), cube((0, 0.5, 0), (2 * PLATE - 8, 1, 2 * PLATE - 8))]
                  + ring((0, -1.5, 0), PLATE + 3.0, 3, 3, "xz", 16)),
             bone("bedplate_glow", "bedplate", (0, 1, -PLATE), [cube((0, 1.5, -PLATE - 1), (8, 3, 2))]),
             bone("bolts_glow", "bedplate", (0, -5, 0), [cube((x, -5, z), (6, 1, 6)) for x, z in BOLTS])]
    for i, (x, z) in enumerate(BOLTS):
        bones.append(bone(f"bolt_{i}", "bedplate", (x, -4, z), [cube((x, -8, z), (4, 12, 4)), cube((x, -1, z), (6, 2, 6))]))
    yx, yy, yz = YOKE
    bones += [bone("reins", "root", YOKE, [cube(YOKE, (64, 4, 4)), cube((yx, yy - 10, yz + 8), (6, 22, 6)),
                                           cube((yx, yy - 22, yz + 14), (10, 4, 22))]),
              bone("reins_glow", "reins", (yx, yy + 3, yz), [cube((yx, yy + 3.5, yz), (6, 3, 3))])]
    for side, s in SIDES.items():
        top = (30.0 * s, yy, yz)
        end = (JAW[0] * s, JAW[1], JAW[2])
        bones.append(bone(f"rein_{side}", "reins", top, [rod(top, end, 2.0), cube(end, (6, 6, 6)), cube(top, (5, 6, 5))]))
    px, py, pz = PERCH
    bones += [bone("perch", "root", PERCH, [cube(PERCH, (44, 3, 3)), cube((px, py - 5, pz), (8, 8, 8))]),
              bone("perch_clamp", "perch", (px, py + 1.5, pz + 2), [cube((px - 9, py + 3, pz), (4, 3, 5)),
                                                                     cube((px + 9, py + 3, pz), (4, 3, 5))]),
              bone("jess", "perch", (px + 16, py - 4, pz), ring((px + 16, py - 4, pz), 3.5, 1, 1, "xy", 10)
                   + [cube((px + 16, py - 9, pz), (1, 4, 1))]),
              bone("perch_glow", "perch", (px, py - 9, pz - 3), [cube((px, py - 9.5, pz - 4.5), (4, 3, 2))])]
    for i, (x, z) in enumerate(BOLTS):
        hook = (x * 1.1, 2.0, z * 1.1)
        bones.append(bone(f"f_hoist_{i}", "root", (hook[0], HOIST_TOP, hook[2]),
                          [rod((hook[0], HOIST_TOP, hook[2]), (hook[0], HOIST_TOP - HOIST_LEN, hook[2]), 2.0),
                           cube((hook[0], HOIST_TOP - HOIST_LEN - 3, hook[2]), (5, 6, 5))]))
    return geometry(MODEL, bones, 4, 1.5, 0.75)


def materials() -> dict:
    bronze = {"material": "engine_bronze", "finish": ["rivets"]}
    glow = {"material": "resonance", "finish": ["glow"]}
    out = {"root": {"material": "chrome"}, "bedplate": bronze, "bedplate_glow": glow, "bolts_glow": glow,
           "reins": {"material": "chrome"}, "reins_glow": glow, "rein_l": {"material": "steel"},
           "rein_r": {"material": "steel"}, "perch": {"material": "chrome"}, "perch_clamp": bronze,
           "jess": {"material": "steel", "finish": ["worn"]}, "perch_glow": glow}
    for i in range(len(BOLTS)):
        out[f"bolt_{i}"] = {"material": "steel", "finish": ["worn"]}
        out[f"f_hoist_{i}"] = {"material": "steel"}
    return out


# ---- the clips: seconds; the game's ticks are ConcordRig's and ConcordRules' ----

DROP = HOIST_TOP - HOIST_LEN - 6.0   # how far a hoist's hook hangs over the plate at rest


def hoists(down: float, sway: float = 0.0) -> dict:
    """The four hoists, ``down`` of the way (0 hauled up out of sight, 1 hooked onto the bedplate)."""
    return {f"f_hoist_{i}": turn(0, 0, sway * (1 if i % 2 else -1), move=(0, (1.0 - down) * 160.0 - DROP * down, 0))
            for i in range(len(BOLTS))}


def idle(t: float) -> dict:
    """4 s looped: the couplings strain. The reins take up and pay out as the worm moves; the perch bar rocks."""
    return {"rein_l": turn(1.5 * wave(t, 4.0), 0, 1.0 * wave(t, 2.0)),
            "rein_r": turn(1.5 * wave(t, 4.0, 0.6), 0, -1.0 * wave(t, 2.0, 0.4)),
            "reins": turn(1.0 * wave(t, 4.0, 1.0)), "perch": turn(0, 0, 0.8 * wave(t, 4.0, 2.0)),
            "jess": turn(0, 0, 4 * wave(t, 2.0)),
            "bedplate": turn(move=(0, 0.15 * wave(t, 2.0), 0)), **hoists(0.0)}


def summon(t: float) -> dict:
    """5 s: the hoists come down out of the dark over the cradle, the hardware hanging from them, apart."""
    d = ramp(t, 0.3, 4.2)
    hang = 1.0 - ramp(t, 4.0, 5.0) * 0.2
    return {**hoists(d, 2.0 * wave(t, 1.6) * (1.0 - d)),
            "bedplate": turn(0, 0, 2 * wave(t, 1.8), move=(0, 60 * hang + (1 - d) * 120, 0)),
            "reins": turn(-30 * hang, 0, 0, move=(0, 50 * hang + (1 - d) * 120, 0)),
            "rein_l": turn(25 * hang, 0, 12 * hang), "rein_r": turn(25 * hang, 0, -12 * hang),
            "perch": turn(0, 0, 6 * wave(t, 1.4), move=(0, 40 * hang + (1 - d) * 120, 0)),
            "perch_clamp": turn(-60, 0, 0)}


def couple(t: float) -> dict:
    """8 s: the hoists lower each coupling home in turn. The bedplate at 3 s, the reins at 5 s, the perch at 7 s."""
    plate, rein, perch = 1.0 - ramp(t, 1.0, 3.0), 1.0 - ramp(t, 3.4, 5.0), 1.0 - ramp(t, 5.6, 7.0)
    return {**hoists(1.0 - ramp(t, 7.0, 8.0)),
            "bedplate": turn(0, 0, 2 * plate * wave(t, 1.2), move=(0, 48 * plate - 1.5 * blip(t, 3.0, 0.1), 0)),
            **{f"bolt_{i}": turn(0, 360 * ramp(t, 3.0, 4.0), 0, move=(0, 8 * (1 - ramp(t, 3.0, 4.0)), 0))
               for i in range(len(BOLTS))},
            "reins": turn(-30 * rein, 0, 0, move=(0, 40 * rein, 0)),
            "rein_l": turn(25 * rein, 0, 12 * rein), "rein_r": turn(25 * rein, 0, -12 * rein),
            "perch": turn(0, 0, 5 * perch * wave(t, 1.0), move=(0, 32 * perch, 0)),
            "perch_clamp": turn(-60 * (1 - ramp(t, 7.0, 7.3)), 0, 0)}


def bedplate_spring(t: float) -> dict:
    """2 s: the bolts shear and fly, the plate jumps a block and slews off the collar, and hangs askew."""
    jump = ramp(t, 0.0, 0.15)
    fall = ramp(t, 0.5, 1.2)
    return {"bedplate": turn(-8 * jump + 3 * fall, 14 * jump, 6 * jump, move=(0, 14 * jump * (1 - fall) + 2, 6 * jump)),
            **{f"bolt_{i}": turn(40 * jump * (1 if i < 2 else -1), 0, 50 * jump * (1 if i % 2 else -1),
                                 move=(18 * jump * (1 if i % 2 else -1), 26 * jump - 30 * fall, 18 * jump * (-1 if i < 2 else 1)))
               for i in range(len(BOLTS))}}


def reins_spring(t: float) -> dict:
    """2 s: both chains part from the jaws and whip back and out; the yoke kicks up and hangs."""
    whip = ramp(t, 0.0, 0.2)
    sag = ramp(t, 0.6, 1.6)
    return {"reins": turn(-35 * whip + 10 * sag, 0, 0),
            "rein_l": turn(-70 * whip + 30 * sag, 0, 35 * whip + 20 * wave(t, 0.5) * (1 - sag)),
            "rein_r": turn(-70 * whip + 30 * sag, 0, -35 * whip - 20 * wave(t, 0.5, 0.3) * (1 - sag))}


def perch_spring(t: float) -> dict:
    """2 s: the clamp flies open, the bar drops at one end and swings; the jess line runs out."""
    open_ = ramp(t, 0.0, 0.15)
    swing = ramp(t, 0.1, 0.8)
    return {"perch_clamp": turn(-75 * open_, 0, 0), "perch": turn(0, 0, 28 * swing + 6 * wave(t, 0.6) * (1 - ramp(t, 1.0, 2.0))),
            "jess": turn(0, 0, 60 * swing, move=(0, -10 * swing, 0))}


def relock(pose_at, length: float = 2.0):
    """A relock, 3 s: the coupling's sprung pose wound back home in three ratchet steps, and a clank at the end."""
    def at(t: float) -> dict:
        back = 1.0 - (ramp(t, 0.2, 0.7) + ramp(t, 1.0, 1.5) + ramp(t, 1.8, 2.5)) / 3.0
        pose = pose_at(length)
        out = {}
        for name, ch in pose.items():
            out[name] = {k: [v * back for v in vals] if k != "scale" else vals for k, vals in ch.items()}
        if t > 2.5:
            for name in out:
                out[name].setdefault("position", [0, 0, 0])
                out[name]["position"] = [p + (-0.8 * blip(t, 2.6, 0.08) if i == 1 else 0) for i, p in enumerate(out[name]["position"])]
        return out
    return at


def stagger(t: float) -> dict:
    """1.5 s: the whole of it shudders as one coupling lets go."""
    k = (1.0 - ramp(t, 0.0, 1.5)) * wave(t, 0.18)
    return {"bedplate": turn(2 * k, 0, 3 * k), "reins": turn(4 * k, 0, 0), "rein_l": turn(0, 0, 6 * k),
            "rein_r": turn(0, 0, -6 * k), "perch": turn(0, 0, 5 * k)}


def split(t: float) -> dict:
    """6 s: the hoists come down, every coupling throws open at 2 s, and the hardware is hauled up off the engines."""
    d = ramp(t, 0.0, 1.8)
    go = ramp(t, 2.0, 2.3)
    up = ramp(t, 2.8, 6.0)
    return {**hoists(d * (1.0 - up)),
            "bedplate": turn(0, 10 * go, 3 * go * wave(t, 1.0), move=(0, 10 * go + 150 * up, 0)),
            **{f"bolt_{i}": turn(0, -360 * ramp(t, 1.6, 2.0), 0, move=(0, 8 * go, 0)) for i in range(len(BOLTS))},
            "reins": turn(-35 * go, 0, 0, move=(0, 150 * up, 0)),
            "rein_l": turn(-50 * go, 0, 30 * go), "rein_r": turn(-50 * go, 0, -30 * go),
            "perch": turn(0, 0, 20 * go * wave(t, 1.2), move=(0, 150 * up, 0)),
            "perch_clamp": turn(-75 * go, 0, 0)}


def death(t: float) -> dict:
    """10 s, held: the three couplings let go together; the plate slides off the collar, the reins fall slack, the
    perch bar drops the height of the mast and lies where it lands."""
    go = ramp(t, 0.3, 0.6)
    fall = ramp(t, 0.8, 2.6)
    fall = fall * fall
    return {"bedplate": turn(-10 * go + 30 * fall, 20 * go, 12 * fall, move=(10 * fall, 10 * go * (1 - fall) - 30 * fall, 20 * fall)),
            **{f"bolt_{i}": turn(60 * go, 0, 40 * go * (1 if i % 2 else -1), move=(12 * go * (1 if i % 2 else -1), 20 * go - 40 * fall, 0))
               for i in range(len(BOLTS))},
            "reins": turn(-30 * go + 70 * fall, 0, 0, move=(0, -60 * fall, 0)),
            "rein_l": turn(-60 * go + 80 * fall, 0, 30 * go), "rein_r": turn(-60 * go + 80 * fall, 0, -30 * go),
            "perch": turn(0, 0, 40 * go + 50 * fall, move=(0, -170 * fall, -20 * fall)),
            "perch_clamp": turn(-75 * go, 0, 0), "jess": turn(0, 0, 80 * fall), **hoists(0.0)}


def choreo() -> dict:
    s = lambda length, f, loop=False, **kw: sampled(length, STEP, f, loop, **kw)
    return {"model": MODEL, "fps": 20, "springs": {},
            "clips": {"idle": s(4.0, idle, True),
                      "summon": s(5.0, summon),
                      "couple": s(8.0, couple, marks=[{"t": 3.0, "note": "the bedplate home"},
                                                      {"t": 5.0, "note": "the reins home"},
                                                      {"t": 7.0, "note": "the perch clamps"}]),
                      "bedplate_spring": s(2.0, bedplate_spring, marks=[{"t": 0.15, "note": "the bolts shear"}]),
                      "reins_spring": s(2.0, reins_spring, marks=[{"t": 0.2, "note": "the chains part"}]),
                      "perch_spring": s(2.0, perch_spring, marks=[{"t": 0.15, "note": "the clamp flies open"}]),
                      "relock_bedplate": s(3.0, relock(bedplate_spring), marks=[{"t": 2.6, "note": "home"}]),
                      "relock_reins": s(3.0, relock(reins_spring), marks=[{"t": 2.6, "note": "home"}]),
                      "relock_perch": s(3.0, relock(perch_spring), marks=[{"t": 2.6, "note": "home"}]),
                      "stagger": s(1.5, stagger),
                      "split": s(6.0, split, marks=[{"t": 2.0, "note": "every coupling throws open"}]),
                      "death": s(10.0, death, "hold")}}


def effects() -> dict:
    steam = lambda t, at, n=10: {"t": t, "particle": P + "vent", "from": at, "count": n, "spread": 0.3, "speed": 0.1, "up": 0.04}
    arc = lambda t, at, n=6: {"t": t, "particle": P + "arc", "from": at, "count": n, "spread": 0.25, "speed": 0.04}
    ratchet = lambda t: {"t": t, "sound": "minecraft:block.chain.place", "volume": 1.2, "pitch": 0.7}
    relocked = lambda at: [ratchet(0.2), ratchet(1.0), ratchet(1.8), {"t": 2.6, "sound": S + "couple", "volume": 2.0, "pitch": 1.2},
                           arc(2.6, at), {"t": 2.6, "particle": P + "pulse", "from": at, "count": 2, "spread": 0.05}]
    return {"_doc": "What each Concord Engine clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx "
                    "plays it): the couplings' steam, the Resonance arc as one locks, the pall when it fails. The "
                    "engines' own effects are their own models'. Written by concord_engine_rig.py. Seconds; points "
                    "are model pixels from each bone's pivot.",
            "points": {"plate": {"bedplate": [0, 0, 0]}, "yoke": {"reins": [0, 0, 0]}, "bar": {"perch": [0, 0, 0]}},
            "clips": {"summon": [{"t": 0.3, "sound": "minecraft:block.chain.place", "volume": 2.0, "pitch": 0.5},
                                 {"t": 2.2, "sound": "minecraft:block.chain.place", "volume": 2.0, "pitch": 0.55}],
                      "couple": [{"t": 3.0, "sound": S + "couple", "volume": 3.0, "pitch": 0.8}, steam(3.0, "plate", 14), arc(3.2, "plate"),
                                 {"t": 5.0, "sound": S + "couple", "volume": 3.0, "pitch": 1.0}, steam(5.0, "yoke"), arc(5.2, "yoke"),
                                 {"t": 7.0, "sound": S + "couple", "volume": 3.0, "pitch": 1.2}, steam(7.0, "bar"), arc(7.2, "bar")],
                      "bedplate_spring": [steam(0.15, "plate", 20)],
                      "reins_spring": [steam(0.2, "yoke", 14)],
                      "perch_spring": [steam(0.15, "bar", 14)],
                      "relock_bedplate": relocked("plate"), "relock_reins": relocked("yoke"), "relock_perch": relocked("bar"),
                      "split": [{"t": 2.0, "sound": S + "spring", "volume": 3.0, "pitch": 0.6},
                                steam(2.0, "plate", 20), steam(2.0, "yoke", 14), steam(2.0, "bar", 14)],
                      "death": [{"t": 0.3, "sound": S + "spring", "volume": 3.0, "pitch": 0.5},
                                steam(0.3, "plate", 20), steam(0.3, "yoke", 14), steam(0.3, "bar", 14),
                                {"t": 2.6, "sound": "minecraft:block.anvil.land", "volume": 2.0, "pitch": 0.5},
                                {"t": 2.6, "particle": P + "pall", "from": "plate", "count": 20, "spread": 0.6, "speed": 0.03, "up": 0.02},
                                {"t": 2.6, "particle": P + "pall", "from": "bar", "count": 10, "spread": 0.4, "speed": 0.03, "up": 0.02}]}}


if __name__ == "__main__":
    write(HERE, {f"{MODEL}.geo.json": model(), f"{MODEL}.materials.json": materials(),
                 f"{MODEL}.animation.json": {"format_version": "1.8.0", "animations": {}},
                 f"{MODEL}.choreo.json": choreo(), f"{MODEL}.effects.json": effects()})
