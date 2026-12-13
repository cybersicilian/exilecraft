#!/usr/bin/env python3
"""The Slag Regent's clips for the moves that replaced its slag wave (docs/bosses/07-slag-regent.md, #3095).

    python3 tools/textures/boss_drafts/slag_regent_plan07.py            # report what it would write
    python3 tools/textures/boss_drafts/slag_regent_plan07.py --write    # into slag_regent.choreo.json and .effects.json
    python3 tools/textures/bake_clips.py slag_regent slag_regent        # bakes the clips that changed

The clips, each timed to the server's ticks (``SlagRegentEntity``, ``RegentTap``, ``RegentCrank``):

- ``bellows`` (44 ticks): the chest door swings 100 degrees open over the 24-tick tell as it leans back and draws,
  then it leans in for the 20-tick blast, the bellows pumping.
- ``stoke_wrench`` (30): both hands on the damper's wheel, the torso twists 40 degrees and back; the damper opens as
  it ends.
- ``tapping`` (100): the crouch (20), the leap to the tap hole (the server carries it, landing at 32), three maul
  strikes on the plug at 40, 60 and 80, each the slam's own swing, then it steps back, arms wide, into the pour.
- ``overpour`` (60, Dissonant): door open, arms thrown wide, it draws the furnace's surge, and throws it out at 52.
- ``crucible_rain`` (72, Dissonant): the ladle raised high overhead and held; it flicks at 60 and the rain falls.
- ``stagger`` (12): a limb comes off and it flinches off the blow.
- its finisher's own four clips, from ``boss_finishers.RECIPES`` (they were written there and never added here).

Arms and torso only, on the slam's and the fling's own key poses where a move is one of those, so the feet stay where
the idle has them (the tapping's crouch, leap and strikes are grounded by the bake). Safe to run again.
"""
from __future__ import annotations

import copy
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
CHOREO = os.path.join(HERE, "slag_regent.choreo.json")
EFFECTS = os.path.join(HERE, "slag_regent.effects.json")
FX = "exile_frontier:slag_regent/"
NOTE = (" The bellows' blast lands at 1.2 s (BELLOWS_TELL 24), the tapping's strikes at 2, 3 and 4 s (RegentTap), the"
        " stoke's wrench ends at 1.5 s, the overpour's surge at 2.6 s and the crucible rain at 3 s; written by"
        " slag_regent_plan07.py.")


def key(t: float, pose: dict, ease: str = "in_out") -> dict:
    return {"t": round(t, 3), "ease": ease, "pose": pose}


def merge(*poses: dict) -> dict:
    out: dict = {}
    for p in poses:
        out.update(copy.deepcopy(p))
    return out


def bellows() -> dict:
    drawn = {"torso": [-10, 0, 0], "head": [-8, 0, 0], "body": {"position": [0, 0.8, 0]}, "door": [0, 60, 0],
             "bellows_left": [0, 0, -16], "bellows_right": [0, 0, 16], "right_arm": [-10, 0, 14],
             "left_arm": [-10, 0, -14]}
    blast = {"torso": [16, 0, 0], "head": [8, 0, 0], "body": {"position": [0, -1.5, 0]}, "door": [0, 100, 0],
             "bellows_left": [0, 0, 8], "bellows_right": [0, 0, -8], "right_arm": [14, 0, 10], "left_arm": [12, 0, -10]}
    pump = merge(blast, {"torso": [18, 0, 0], "bellows_left": [0, 0, -6], "bellows_right": [0, 0, 6]})
    return {"length": 2.2, "loop": False, "keys": [
        key(0.0, {}), key(0.75, drawn, "out"), key(1.05, merge(drawn, {"door": [0, 95, 0], "torso": [-12, 0, 0]})),
        key(1.2, blast, "in_cubic"), key(1.45, pump), key(1.7, blast), key(1.95, pump), key(2.2, {})],
        "marks": [{"t": 1.2, "label": "The blast (BELLOWS_TELL 24): a 60 degree cone, 8 blocks, for 20 ticks",
                   "ring": [4.0, 4.0]}]}


def stoke_wrench() -> dict:
    grip = {"right_arm": [-80, 0, 8], "right_forearm": [-20, 0, 0], "left_arm": [-80, 0, -8],
            "left_forearm": [-20, 0, 0], "torso": [8, 0, 0], "head": [6, 0, 0]}
    return {"length": 1.5, "loop": False, "keys": [
        key(0.0, {}), key(0.3, grip, "out"),
        key(0.8, merge(grip, {"torso": [8, 40, 0], "head": [6, -22, 0], "body": {"rotation": [0, 8, 0]}})),
        key(1.25, merge(grip, {"torso": [8, -14, 0], "head": [6, 8, 0], "body": {"rotation": [0, -4, 0]}}), "in_cubic"),
        key(1.5, {})],
        "marks": [{"t": 1.5, "label": "The damper bangs open (WRENCH 30)"}]}


def tapping(slam: dict) -> dict:
    """The crouch and leap, then the slam's own wind-up, blow and recovery three times over."""
    by_t = {k["t"]: k["pose"] for k in slam["keys"]}
    raised, wound, blow, sunk = by_t[0.5], by_t[0.8], by_t[0.95], by_t[1.08]
    crouch = {"body": {"position": [0, -1, 0]}, "torso": [16, 0, 0], "head": [-6, 0, 0],
              "right_arm": [-150, -10, 16], "right_forearm": [-40, 0, 0], "left_arm": [20, 0, -14],
              "left_leg": [-26, 0, 0], "left_shin": [48, 0, 0], "left_foot": [-22, 0, 0],
              "right_leg": [-26, 0, 0], "right_shin": [48, 0, 0], "right_foot": [-22, 0, 0]}
    air = {"torso": [-8, 0, 0], "head": [-4, 0, 0], "right_arm": [-170, -10, 16], "right_forearm": [-46, 0, 0],
           "left_arm": [-30, 0, -20], "left_leg": [-24, 0, 0], "left_shin": [50, 0, 0], "left_foot": [20, 0, 0],
           "right_leg": [-10, 0, 0], "right_shin": [36, 0, 0], "right_foot": [20, 0, 0]}
    keys = [key(0.0, {}), key(0.9, crouch, "in_out"), key(1.0, merge(crouch, {"body": {"position": [0, -0.5, 0]}}), "in"),
            key(1.3, air, "out"), key(1.6, crouch, "in_quad"),
            key(1.82, wound, "out")]
    for n, t in enumerate((2.0, 3.0, 4.0)):
        if n:
            keys += [key(t - 0.5, raised, "out"), key(t - 0.18, wound, "in_out")]
        keys += [key(t, blow, "in_cubic"), key(t + 0.13, sunk, "out_quad")]
    roar = {"torso": [-10, 0, 0], "head": [-20, 0, 0], "right_arm": [-12, 0, 24], "left_arm": [-12, 0, -24],
            "door": [0, 70, 0], "body": {"position": [0, 1.0, 0]}}
    keys += [key(4.6, roar, "in_out"), key(5.0, {})]
    return {"length": 5.0, "loop": False, "ground": True, "keys": keys,
            "marks": [{"t": 1.0, "label": "It leaves the floor for the tap hole (TAKEOFF 20; it lands at 32)"},
                      {"t": 2.0, "label": "The first strike on the plug (40)", "ring": {"bone": "maul", "radius": 1.5}},
                      {"t": 3.0, "label": "The second (60)"},
                      {"t": 4.0, "label": "The third (80): the plug bursts and the slag front runs"}]}


def overpour() -> dict:
    wide = {"torso": [-16, 0, 0], "head": [-26, 0, 0], "right_arm": [-20, 0, 40], "left_arm": [-20, 0, -40],
            "door": [0, 100, 0], "body": {"position": [0, 1.5, 0]}}
    keys = [key(0.0, {}), key(0.5, wide, "out")]
    for n in range(6):  # the bellows work as the furnace surges into it
        side = 14 if n % 2 else -14
        keys.append(key(0.8 + 0.3 * n, merge(wide, {"torso": [-18 if n % 2 else -15, 0, 0],
                                                    "bellows_left": [0, 0, -side], "bellows_right": [0, 0, side]})))
    keys += [key(2.6, {"torso": [20, 0, 0], "head": [12, 0, 0], "right_arm": [10, 0, 12], "left_arm": [10, 0, -12],
                       "door": [0, 100, 0], "body": {"position": [0, -2, 0]}}, "in_cubic"),
             key(3.0, {})]
    return {"length": 3.0, "loop": False, "keys": keys,
            "marks": [{"t": 2.6, "label": "The surge leaves it: every damper bangs open"},
                      {"t": 3.0, "label": "The Overpour begins (OVERPOUR 60)"}]}


def crucible_rain() -> dict:
    high = {"left_arm": [-172, 0, -8], "left_forearm": [-16, 0, 0], "ladle": [-20, 0, 0], "torso": [-8, -10, 0],
            "head": [-20, 10, 0], "right_arm": [6, 0, 8]}
    return {"length": 3.6, "loop": False, "keys": [
        key(0.0, {}), key(0.6, high, "out"), key(1.3, merge(high, {"left_arm": [-176, 0, -5], "torso": [-9, -8, 0]})),
        key(2.0, high), key(2.75, merge(high, {"left_arm": [-178, 0, -6], "torso": [-12, -12, 0]})),
        key(3.0, {"left_arm": [-112, 0, -4], "left_forearm": [-6, 0, 0], "ladle": [-70, 0, 0], "torso": [12, 12, 0],
                  "head": [4, 6, 0], "right_arm": [10, 0, 6]}, "in_cubic"),
        key(3.6, {})],
        "marks": [{"t": 3.0, "label": "The rain falls (RAIN_TELL 60): 35% everywhere but round a shut stack"}]}


def stagger() -> dict:
    return {"length": 0.6, "loop": False, "keys": [
        key(0.0, {}, "linear"),
        key(0.1, {"torso": [-12, 8, 4], "head": [-14, 10, 0], "right_arm": [-14, 0, 12], "left_arm": [-10, 0, -12],
                  "body": {"position": [0, 0, 1.5]}}, "out"),
        key(0.32, {"torso": [6, -4, -2], "head": [6, -5, 0], "body": {"position": [0, -0.6, -0.5]}}),
        key(0.6, {})]}


def effects() -> dict:
    fire, soot, cinder, spatter = FX + "slagfire", FX + "soot", FX + "cinder", FX + "spatter"
    strike = [{"particle": FX + "clinker", "from": "maul", "ground": 1, "ring": 1.0, "count": 24, "speed": 0.25,
               "up": 0.14}, {"particle": spatter, "from": "maul", "ground": 1, "count": 8, "spread": 0.5},
              {"sound": "minecraft:block.anvil.land", "volume": 3.0, "pitch": 0.5}]
    tap = [{"t": 0.05, "sound": "minecraft:block.grindstone.use", "volume": 1.5, "pitch": 0.4},
           {"t": [0.2, 0.9], "every": 0.1, "particle": cinder, "from": "maul", "count": 2, "spread": 0.25, "up": 0.02},
           {"t": 1.0, "particle": soot, "from": "sole", "ground": 1, "ring": 1.2, "count": 12, "speed": 0.08}]
    for n, t in enumerate((2.0, 3.0, 4.0)):
        tap += [{"t": t, **e, **({"pitch": 0.5 - 0.06 * n} if "sound" in e else {})} for e in strike]
    tap += [{"t": [4.0, 4.9], "every": 0.1, "particle": fire, "from": "body", "count": 3, "spread": 0.6, "up": 0.06,
             "note": "its plates smoke in the pour"},
            {"t": 4.6, "sound": "minecraft:block.blastfurnace.fire_crackle", "volume": 3.0, "pitch": 0.5}]
    return {
        "bellows": [
            {"t": 0.1, "sound": "minecraft:entity.breeze.inhale", "volume": 2.5, "pitch": 0.35, "note": "the wheeze"},
            {"t": [0.3, 1.15], "every": 0.1, "particle": cinder, "from": "firebox", "count": 2, "spread": 0.3,
             "up": 0.03, "note": "embers gather in the open door"},
            {"t": 1.2, "sound": "minecraft:item.firecharge.use", "volume": 3.0, "pitch": 0.45},
            {"t": [1.2, 2.1], "every": 0.05, "particle": fire, "from": "firebox", "count": 8, "spread": 0.5,
             "speed": 0.35, "dir": [0, 0.05, -1], "note": "the breath"},
            {"t": [1.3, 2.1], "every": 0.15, "particle": soot, "from": "flues", "count": 1, "up": 0.08}],
        "stoke_wrench": [
            {"t": 0.3, "sound": "minecraft:block.chain.place", "volume": 2.0, "pitch": 0.5},
            {"t": [0.35, 1.2], "every": 0.15, "sound": "minecraft:block.grindstone.use", "volume": 1.2, "pitch": 0.7},
            {"t": [0.4, 1.2], "every": 0.1, "particle": cinder, "from": "fists", "count": 2, "spread": 0.2},
            {"t": 1.5, "particle": fire, "from": "flues", "count": 4, "spread": 0.15, "speed": 0.05, "up": 0.18}],
        "tapping": tap,
        "overpour": [
            {"t": 0.3, "sound": "minecraft:entity.breeze.inhale", "volume": 3.0, "pitch": 0.3},
            {"t": [0.5, 2.5], "every": 0.1, "particle": fire, "from": "firebox", "count": 5, "spread": 0.4,
             "speed": 0.06, "dir": [0, 0.3, -1]},
            {"t": [0.6, 2.5], "every": 0.15, "particle": fire, "from": "tuyeres", "count": 2, "spread": 0.1,
             "speed": 0.06},
            {"t": 2.6, "particle": fire, "from": "flues", "count": 8, "spread": 0.2, "speed": 0.08, "up": 0.25},
            {"t": 2.6, "particle": FX + "blast", "from": "body", "count": 1},
            {"t": 2.6, "sound": "minecraft:entity.generic.explode", "volume": 3.0, "pitch": 0.5}],
        "crucible_rain": [
            {"t": 0.1, "sound": "minecraft:item.bucket.fill_lava", "volume": 2.5, "pitch": 0.5},
            {"t": [0.6, 2.9], "every": 0.1, "particle": spatter, "from": "ladle", "count": 2, "spread": 0.25,
             "up": 0.1, "note": "the cup boils over, held high"},
            {"t": [0.6, 2.9], "every": 0.2, "particle": fire, "from": "ladle", "count": 2, "spread": 0.2, "up": 0.15},
            {"t": 3.0, "sound": "minecraft:entity.blaze.shoot", "volume": 3.0, "pitch": 0.4},
            {"t": 3.0, "particle": spatter, "from": "ladle", "count": 16, "spread": 0.6, "speed": 0.3, "up": 0.3}],
        "stagger": [
            {"t": 0.0, "particle": spatter, "from": "body", "count": 6, "spread": 0.5},
            {"t": 0.0, "sound": "minecraft:entity.iron_golem.damage", "volume": 2.0, "pitch": 0.5}],
    }


def build(doc: dict, fx: dict) -> tuple[dict, dict]:
    import boss_finishers
    clips = doc["clips"]
    made = {"bellows": bellows(), "stoke_wrench": stoke_wrench(), "tapping": tapping(clips["maul_slam"]),
            "overpour": overpour(), "crucible_rain": crucible_rain(), "stagger": stagger()}
    clips = {**{k: v for k, v in clips.items() if k not in made}, **made}
    doc["clips"] = boss_finishers.add("slag_regent", clips)
    if NOTE not in doc.get("_doc", ""):
        doc["_doc"] = doc.get("_doc", "") + NOTE
    fx["clips"] = {**fx["clips"], **effects()}
    fx["clips"] = boss_finishers.effects("slag_regent", doc["clips"], fx["clips"])
    # The moves' springs and the ladle's hang stay as they are; the crucible rain holds the ladle, so it does not swing.
    hang = doc.get("hangs", {}).get("ladle")
    if hang is not None and "crucible_rain" not in hang.get("except", []):
        hang["except"] = list(hang.get("except", [])) + ["crucible_rain"]
    return doc, fx


def spliced(text: str, clips: dict) -> str:
    """The effects file is laid out by hand, an entry a line, so each clip's list goes in as text before the slag's
    (as slag_regent_barrage.py does)."""
    for name, entries in clips.items():
        start = text.find(f'  "{name}": [')
        if start >= 0:
            text = text[:start] + text[text.index("  ],\n", start) + 5:]
        block = f'  "{name}": [\n' + ",\n".join("   " + json.dumps(e) for e in entries) + "\n  ],\n"
        at = text.index('  "slag": [')
        text = text[:at] + block + text[at:]
    json.loads(text)  # still JSON
    return text


def main() -> None:
    with open(CHOREO) as f:
        doc = json.load(f)
    with open(EFFECTS) as f:
        text = f.read()
    fx = json.loads(text)
    before, had = set(doc["clips"]), dict(fx["clips"])
    doc, fx = build(doc, fx)
    print("clips added:", sorted(set(doc["clips"]) - before) or "none (rewritten in place)")
    if "--write" in sys.argv:
        with open(CHOREO, "w") as f:
            f.write(json.dumps(doc, indent=1) + "\n")
        with open(EFFECTS, "w") as f:
            f.write(spliced(text, {k: v for k, v in fx["clips"].items() if had.get(k) != v}))
        print("wrote", CHOREO, "and", EFFECTS)


if __name__ == "__main__":
    main()
