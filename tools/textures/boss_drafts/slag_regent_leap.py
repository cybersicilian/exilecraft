#!/usr/bin/env python3
"""The Slag Regent's jump smash: it crouches, leaps onto a marked spot and drives its maul into the floor.

    python3 tools/textures/boss_drafts/slag_regent_leap.py [--bake]

Ian, 2026-12-03: "The Slag Regent should have a jump smash too". The clip only poses the body: the server carries the
Regent along its arc (``RegentLeap``), so the clip stays on the ground under it (its feet bear the weight in every
frame, ``"ground": {"on": [feet]}``) and its hitboxes swing with the maul through the flight. It is safe to run again.
It edits, in place:

- ``slag_regent.choreo.json``: the ``jump_smash`` clip (3.0 s), timed to ``RegentLeap``: it crouches with the maul
  hauled overhead, leaves the floor at 1.0 s (``TAKEOFF``), tucks at the top of the arc with the maul cocked behind its
  head, swings, and lands at 1.8 s (``LANDS``) with the maul in the floor where the ring was marked; it stays bent over
  it until 2.45 s, the window to hit it, then wrenches the maul free;
- ``slag_regent.effects.json``: the motion's sounds and particles (the stacks roar as it gathers itself and stream
  flame in the air, the maul trails fire as it swings, dust off both soles at the push-off and the landing).

With ``--bake`` it also bakes this one clip (``anim.bake``, ``anim_fx.bake_effects``) into the mod's
``animations/entity/slag_regent.animation.json``, leaving every other clip there as it is, for when another session
is partway through the Regent's other clips; ``bosses.py --only slag_regent`` bakes them all the same way.
"""
from __future__ import annotations

import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))

LENGTH = 3.0
TAKEOFF, LANDS = 1.0, 1.8  # RegentLeap.TAKEOFF 20 and LANDS 36 ticks
FEET = ["left_foot", "right_foot"]


def legs(thigh: float, shin: float, foot: float, back: float = 0.0) -> dict:
    """Both legs bent alike (a two-footed jump); ``back`` sets the right leg that much further back, a stagger."""
    return {"left_leg": [thigh, 0, 0], "left_shin": [shin, 0, 0], "left_foot": [foot, 0, 0],
            "right_leg": [thigh + back, 0, 0], "right_shin": [shin, 0, 0], "right_foot": [foot - back, 0, 0]}


def key(t: float, pose: dict, ease: str = "in_out") -> dict:
    return {"t": t, "ease": ease, "pose": pose}


# Rotations as tools/textures/geo_preview.py draws them: +X tips a bone's top forward (a hanging arm swings back, so
# -X raises it in front), -X on a thigh lifts the knee forward, +X on a shin folds the heel back.
# The legs hang from the root, not from ``body`` (the pelvis), so lowering the pelvis or lifting a thigh past about 50
# degrees sinks the legs into the belly (#2963). The crouch keeps the pelvis 2 px up on the legs instead (``HIPS``),
# the ground (``"on"`` the feet) brings the whole furnace down, and the knees come up no higher than 50 degrees.
HIPS = {"position": [0, 2, 0]}
CROUCH = {**legs(-46, 78, -32), "body": HIPS, "torso": [22, 6, 0], "head": [-22, -4, 0],
          "right_arm": [-168, -10, 16], "right_forearm": [-40, 0, 0], "maul": [-20, 0, 0], "left_arm": [-42, 0, -28]}
COIL = {**legs(-50, 84, -34), "body": HIPS, "torso": [28, 8, 0], "head": [-26, -4, 0],
        "right_arm": [-176, -12, 18], "right_forearm": [-46, 0, 0], "maul": [-24, 0, 0], "left_arm": [-50, 0, -32]}
# The push-off: legs straight, toes down, the whole furnace stretched upright, the maul at the top of its reach.
PUSH = {**legs(8, 6, 22), "torso": [-6, 0, 0], "head": [-14, 0, 0], "right_arm": [-186, -6, 10],
        "right_forearm": [-22, 0, 0], "maul": [-10, 0, 0], "left_arm": [-64, 0, -40]}
# The top of the arc: knees tucked, the furnace arched back, the maul cocked behind its head.
TUCK = {**legs(-50, 70, -12), "body": HIPS, "torso": [-12, 0, 0], "head": [-8, 0, 0], "right_arm": [-204, -6, 10],
        "right_forearm": [-52, 0, 0], "maul": [-32, 0, 0], "left_arm": [-34, 0, -50]}
SWING = {**legs(-40, 50, -10), "body": HIPS, "torso": [12, 0, 0], "head": [4, 0, 0], "right_arm": [-150, -4, 8],
         "right_forearm": [-30, 0, 0], "maul": [-6, 0, 0], "left_arm": [-10, 0, -40]}
# The landing: the maul driven into the floor ahead, both knees deep, the ladle arm flung back for balance. The head
# bites about 4 px into the floor as it lands, 6 as the body sinks onto it and about 4 while it stays stuck there
# (``anim.py --ground`` reads that as the maul, not the feet, which bear the weight).
SMASH = {**legs(-48, 80, -32, back=12), "body": HIPS, "torso": [36, 0, 2], "head": [16, 0, 0],
         "right_arm": [-56, 0, 4], "right_forearm": [-20, 0, 0], "maul": [10, 0, 0], "left_arm": [24, 0, -22]}
SINK = {**legs(-50, 84, -34, back=12), "body": HIPS, "torso": [39, 0, 3], "head": [18, 0, 0],
        "right_arm": [-53, 0, 4], "right_forearm": [-18, 0, 0], "maul": [13, 0, 0], "left_arm": [20, 0, -20]}
STUCK = {**legs(-46, 76, -30, back=10), "body": HIPS, "torso": [36, 0, 2], "head": [10, 0, 0],
         "right_arm": [-55, 0, 4], "right_forearm": [-20, 0, 0], "maul": [12, 0, 0], "left_arm": [16, 0, -18]}
# It wrenches the maul out of the floor with a twist of the furnace.
WRENCH = {**legs(-24, 36, -12, back=6), "torso": [12, 14, 0], "head": [2, 8, 0], "right_arm": [-84, -10, 12],
          "right_forearm": [-42, 0, 0], "maul": [-8, 0, 0], "left_arm": [4, 0, -14]}


def clip() -> dict:
    keys = [key(0.0, {}), key(0.6, CROUCH, "out"), key(0.9, COIL), key(1.05, PUSH, "out_cubic"),
            key(1.4, TUCK, "out"), key(1.62, SWING, "in_out"), key(LANDS, SMASH, "in_cubic"),
            key(1.95, SINK, "out_quad"), key(2.45, STUCK), key(2.7, WRENCH, "out"), key(LENGTH, {})]
    marks = [{"t": TAKEOFF, "label": "Its feet leave the floor: the server carries it along the arc (RegentLeap.TAKEOFF 20)"},
             {"t": LANDS, "label": "It lands: everyone within 3.5 of the maul's head is hit (RegentLeap.LANDS 36)",
              "ring": {"bone": "maul", "radius": 3.5}}]
    return {"length": LENGTH, "loop": False, "ground": {"on": FEET}, "keys": keys, "marks": marks}


EFFECTS = [
    {"t": 0.1, "sound": "minecraft:block.blastfurnace.fire_crackle", "volume": 2.0, "pitch": 0.5,
     "note": "the furnace stokes up as it gathers itself"},
    {"t": [0.2, 0.95], "every": 0.1, "particle": "exile_frontier:slag_regent/cinder", "from": "maul", "count": 2,
     "spread": 0.25, "up": 0.02},
    {"t": [0.5, 0.95], "every": 0.15, "particle": "exile_frontier:slag_regent/slagfire", "from": "flues", "count": 1,
     "up": 0.08, "note": "the stacks roar"},
    {"t": 0.55, "sound": "minecraft:block.grindstone.use", "volume": 1.4, "pitch": 0.45, "note": "the knees grind"},
    {"t": 1.0, "sound": "minecraft:entity.iron_golem.attack", "volume": 2.5, "pitch": 0.4, "note": "the heave"},
    {"t": 1.0, "particle": "exile_frontier:slag_regent/soot", "bone": "left_foot", "at": [0, -4, -2], "ground": 1,
     "ring": 1.4, "count": 10, "speed": 0.1, "up": 0.03, "note": "dust off both soles at the push-off"},
    {"t": 1.0, "particle": "exile_frontier:slag_regent/soot", "bone": "right_foot", "at": [0, -4, -2], "ground": 1,
     "ring": 1.4, "count": 10, "speed": 0.1, "up": 0.03},
    {"t": [1.05, 1.75], "every": 0.05, "particle": "exile_frontier:slag_regent/slagfire", "from": "flues", "count": 1,
     "up": -0.02, "note": "the stacks stream flame through the air"},
    {"t": [1.05, 1.55], "every": 0.1, "particle": "exile_frontier:slag_regent/cinder", "from": "maul", "count": 2,
     "spread": 0.3},
    {"t": 1.6, "sound": "minecraft:entity.player.attack.sweep", "volume": 2.5, "pitch": 0.4, "note": "the swing"},
    {"t": [1.64, 1.76], "every": 0.04, "particle": "exile_frontier:slag_regent/slagfire", "from": "maul", "count": 5,
     "spread": 0.35, "note": "the trail"},
    {"t": LANDS, "particle": "exile_frontier:slag_regent/clinker", "from": "maul", "ground": 1, "ring": 1.6, "count": 40,
     "speed": 0.32, "up": 0.16},
    {"t": LANDS, "particle": "exile_frontier:slag_regent/blast", "from": "maul", "ground": 1, "count": 1},
    {"t": LANDS, "sound": "minecraft:item.mace.smash_ground_heavy", "volume": 2.5, "pitch": 0.5},
    {"t": [1.85, 2.45], "every": 0.1, "particle": "exile_frontier:slag_regent/fume", "from": "maul", "count": 2,
     "spread": 0.4, "up": 0.03, "note": "the maul smokes in the floor"},
    {"t": 2.5, "sound": "minecraft:block.grindstone.use", "volume": 1.6, "pitch": 0.4,
     "note": "it wrenches the maul out of the floor"},
    {"t": 2.55, "particle": "exile_frontier:slag_regent/clinker", "from": "maul", "count": 8, "spread": 0.3,
     "up": 0.1},
]


def choreo() -> None:
    path = os.path.join(HERE, "slag_regent.choreo.json")
    with open(path) as f:
        doc = json.load(f)
    doc["clips"]["jump_smash"] = clip()
    note = (" The jump smash leaves the floor at 1.0 s and lands at 1.8 s (RegentLeap), written by"
            " slag_regent_leap.py.")
    if note not in doc["_doc"]:
        doc["_doc"] += note
    with open(path, "w") as f:
        f.write(json.dumps(doc, indent=1) + "\n")
    print("wrote", path)


def effects() -> None:
    """The effects file is laid out by hand, an entry a line, so the jump's list goes in as text before the slag's."""
    path = os.path.join(HERE, "slag_regent.effects.json")
    with open(path) as f:
        text = f.read()
    start = text.find('  "jump_smash": [')
    if start >= 0:
        text = text[:start] + text[text.index("  ],\n", start) + 5:]
    block = '  "jump_smash": [\n' + ",\n".join("   " + json.dumps(e) for e in EFFECTS) + "\n  ],\n"
    at = text.index('  "slag": [')
    text = text[:at] + block + text[at:]
    json.loads(text)  # still JSON
    with open(path, "w") as f:
        f.write(text)
    print("wrote", path)


def bake_one() -> None:
    """This clip alone into the mod's animation file, as bosses.py bakes it; the other clips there are left alone."""
    from anim import bake
    from anim_fx import bake_effects

    with open(os.path.join(HERE, "slag_regent.geo.json")) as f:
        geo = json.load(f)["minecraft:geometry"][0]
    with open(os.path.join(HERE, "slag_regent.choreo.json")) as f:
        doc = json.load(f)
    with open(os.path.join(HERE, "slag_regent.effects.json")) as f:
        fx = json.load(f)
    one = {**doc, "clips": {"jump_smash": doc["clips"]["jump_smash"]}}
    baked = bake_effects(bake(one, geo), {**fx, "clips": {"jump_smash": fx["clips"]["jump_smash"]}}, "slag_regent",
                         {b["name"] for b in geo["bones"]}, {})
    path = os.path.join(HERE, "..", "..", "..", "mods", "exile-frontier", "src", "main", "resources", "assets",
                        "exile_frontier", "animations", "entity", "slag_regent.animation.json")
    with open(path) as f:
        out = json.load(f)
    out["animations"].update(baked)
    with open(path, "w") as f:
        f.write(json.dumps(out, indent=1) + "\n")
    print("wrote", os.path.normpath(path))


def main() -> None:
    choreo()
    effects()
    if "--bake" in sys.argv:
        bake_one()


if __name__ == "__main__":
    main()
