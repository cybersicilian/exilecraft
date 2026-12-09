#!/usr/bin/env python3
"""The Slag Regent's Flue Barrage: its organ of flue stacks lobs jets of fire, one stack after another.

    python3 tools/textures/boss_drafts/slag_regent_barrage.py [--bake]

Ian, 2026-12-03: "The slag regent should lob jets of fire from its pipe organ". The organ is the crown of five flue
stacks behind its head (``slag_regent_organ.py`` makes it breathe). Here the Regent plants its feet and hunches so the
crown leans toward the court, draws breath (the stacks swell with it as the breathe loop already does), and the stacks
fire in a run from its right to its left (``ORDER``, the organ's run), one every ``STEP`` from ``FIRST``: each kicks
back on its spring as its jet leaves, the furnace bucks under the shot, and each stack's note sounds a step up a minor
chord, so the barrage plays as an organ would. The server (``RegentOrgan``) launches each jet on its stack's beat from
its mouth (``MOUTHS``, printed by this script), so a choked stack, whose molten mouth is hidden, throws nothing: the
mouth effects come off the ``_lit`` bones and a choked stack only coughs soot off its damper.

Only rotation is keyed on the stacks: the breathe loop runs on a controller after the clips' and keys their scale and
position, which would win over the clip's.

It edits, in place, and is safe to run again:

- ``slag_regent.choreo.json``: the ``organ_barrage`` clip (2.5 s, ``LENGTH``);
- ``slag_regent.effects.json``: the motion's sounds and particles.

With ``--bake`` it also bakes this one clip (``anim.bake``, ``anim_fx.bake_effects``) into the mod's
``animations/entity/slag_regent.animation.json``, leaving every other clip there as it is, and prints each stack's
mouth on its firing frame for ``RegentOrgan.MOUTHS``; ``bosses.py --only slag_regent`` bakes every clip the same way.
"""
from __future__ import annotations

import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))

CLIP = "organ_barrage"
LENGTH = 2.5
FIRST = 0.9  # RegentOrgan.FIRST 18 ticks: the first stack fires
STEP = 0.15  # RegentOrgan.STEP 3 ticks between stacks
# The run, the Regent's right to its left (model x -15, -9, 0, 9, 15), as slag_regent_organ.py plays it.
ORDER = ["flue_3", "flue_1", "flue_centre", "flue_2", "flue_4"]
# A minor chord up the run, in semitones over the first note: the organ's notes as it fires.
CHORD = [0, 3, 7, 10, 12]
FEET = ["left_foot", "right_foot"]
ANIMATIONS = os.path.join(HERE, "..", "..", "..", "mods", "exile-frontier", "src", "main", "resources", "assets",
                          "exile_frontier", "animations", "entity", "slag_regent.animation.json")


def fires(i: int) -> float:
    return round(FIRST + i * STEP, 4)


def legs(thigh: float, shin: float, foot: float, back: float = 0.0) -> dict:
    """Both legs bent alike; ``back`` sets the right leg that much further back, a braced stance."""
    return {"left_leg": [thigh, 0, 0], "left_shin": [shin, 0, 0], "left_foot": [foot, 0, 0],
            "right_leg": [thigh + back, 0, 0], "right_shin": [shin, 0, 0], "right_foot": [foot - back, 0, 0]}


# Rotations as tools/textures/geo_preview.py draws them: +X tips a bone's top forward, -X on a thigh lifts the knee
# forward, +X on a shin folds the heel back. The furnace tips forward so the crown leans toward the court; the head
# tips back to keep its gaze on it; the shoulders hunch, the maul hangs out of the way and the ladle arm braces.
BRACE = {**legs(-12, 20, -8, back=10), "body": {"position": [0, -0.5, 0]}, "torso": [12, 0, 0], "head": [-9, 0, 0],
         "right_arm": [-6, 0, 16], "right_forearm": [-10, 0, 0], "left_arm": [-18, 0, -26], "left_forearm": [-14, 0, 0]}
DRAW = {**legs(-18, 28, -10, back=10), "body": {"position": [0, -1, 0]}, "torso": [18, 0, 0], "head": [-12, 0, 0],
        "right_arm": [-4, 0, 20], "right_forearm": [-12, 0, 0], "left_arm": [-22, 0, -30], "left_forearm": [-18, 0, 0]}
BUCK = 4.0  # the furnace jolts back this many degrees under each shot
RECOVER = {**legs(-6, 10, -4, back=4), "torso": [5, 0, 0], "head": [-4, 0, 0], "right_arm": [0, 0, 6],
           "left_arm": [-6, 0, -10]}


def key(t: float, pose: dict, ease: str = "in_out") -> dict:
    return {"t": t, "ease": ease, "pose": pose}


def bucked(pose: dict, by: float) -> dict:
    out = dict(pose)
    out["torso"] = [pose["torso"][0] - by, 0, 0]
    out["head"] = [pose["head"][0] + by * 0.6, 0, 0]
    return out


def kick(i: int) -> dict:
    """A stack whips back as its jet leaves, then rocks forward past rest and settles (its spring sways on it)."""
    t = fires(i)
    return {"keys": [{"t": 0.0, "pose": [0, 0, 0]},
                     {"t": t - 0.05, "pose": [3, 0, 0]},
                     {"t": t, "ease": "out", "pose": [-16, 0, 0]},
                     {"t": t + 0.12, "ease": "in_out", "pose": [7, 0, 0]},
                     {"t": t + 0.35, "ease": "in_out", "pose": [0, 0, 0]}]}


def clip() -> dict:
    keys = [key(0.0, {}), key(0.55, BRACE, "out"), key(FIRST - 0.05, DRAW)]
    for i in range(len(ORDER)):
        keys.append(key(fires(i), bucked(DRAW, BUCK), "out"))
        keys.append(key(fires(i) + 0.1, DRAW, "in_out"))
    keys += [key(fires(len(ORDER) - 1) + 0.35, DRAW), key(2.1, RECOVER, "in_out"), key(LENGTH, {}, "in_out")]
    marks = [{"t": fires(i), "label": f"{flue} fires its jet (RegentOrgan.FIRST + {i} x STEP)"}
             for i, flue in enumerate(ORDER)]
    return {"length": LENGTH, "loop": False, "ground": {"on": FEET}, "keys": keys,
            "tracks": {flue: kick(i) for i, flue in enumerate(ORDER)}, "marks": marks}


def effects() -> list[dict]:
    fx: list[dict] = [
        {"t": 0.0, "sound": "minecraft:block.blastfurnace.fire_crackle", "volume": 2.0, "pitch": 0.55,
         "note": "the furnace stokes up"},
        {"t": 0.3, "sound": "minecraft:entity.breeze.inhale", "volume": 2.0, "pitch": 0.45,
         "note": "it draws breath through the stacks"},
        {"t": [0.3, FIRST - 0.05], "every": 0.1, "particle": "exile_frontier:slag_regent/slagfire", "from": "mouths",
         "count": 1, "spread": 0.08, "up": 0.04, "note": "fire wells up in every open mouth"},
        {"t": [0.5, FIRST - 0.05], "every": 0.15, "particle": "exile_frontier:slag_regent/cinder", "from": "mouths",
         "count": 1, "spread": 0.1, "up": 0.06},
        {"t": 0.6, "sound": "minecraft:block.grindstone.use", "volume": 1.2, "pitch": 0.5, "note": "the knees brace"},
    ]
    for i, flue in enumerate(ORDER):
        t = fires(i)
        fx += [
            {"t": t, "particle": "exile_frontier:slag_regent/blast", "bone": flue + "_lit", "at": [0, 1, 0], "count": 1,
             "note": f"{flue} fires"},
            {"t": t, "particle": "exile_frontier:slag_regent/slagfire", "bone": flue + "_lit", "at": [0, 1, 0],
             "count": 10, "spread": 0.18, "up": 0.3},
            {"t": t, "particle": "exile_frontier:slag_regent/spark", "bone": flue + "_lit", "at": [0, 1, 0], "count": 5,
             "spread": 0.12, "up": 0.22},
            {"t": t, "particle": "exile_frontier:slag_regent/soot", "bone": flue + "_shut", "at": [0, 1, 0], "count": 4,
             "spread": 0.15, "up": 0.05, "note": "a choked stack only coughs"},
            {"t": t, "sound": "minecraft:entity.firework_rocket.launch", "volume": 2.2, "pitch": 0.5,
             "note": "the thoomp"},
            {"t": t, "sound": "minecraft:block.note_block.didgeridoo", "volume": 1.6,
             "pitch": round(0.5 * 2 ** (CHORD[i] / 12), 3), "note": "its note in the chord"},
        ]
    fx += [
        {"t": [fires(len(ORDER) - 1) + 0.1, 2.4], "every": 0.15, "particle": "exile_frontier:slag_regent/fume",
         "from": "mouths", "count": 1, "spread": 0.1, "up": 0.05, "note": "the stacks smoke after"},
        {"t": 2.0, "sound": "minecraft:block.fire.extinguish", "volume": 1.0, "pitch": 0.6},
    ]
    return fx


def write_choreo() -> None:
    path = os.path.join(HERE, "slag_regent.choreo.json")
    with open(path) as f:
        doc = json.load(f)
    doc["clips"][CLIP] = clip()
    note = (" The organ barrage fires the stacks in a run from 0.9 s, 0.15 s apart (RegentOrgan), written by"
            " slag_regent_barrage.py.")
    if note not in doc["_doc"]:
        doc["_doc"] += note
    with open(path, "w") as f:
        f.write(json.dumps(doc, indent=1) + "\n")
    print("wrote", path)


def write_effects() -> None:
    """The effects file is laid out by hand, an entry a line, so the barrage's list goes in as text before the slag's;
    its ``mouths`` points are the five molten mouths, which hide while a stack is choked."""
    path = os.path.join(HERE, "slag_regent.effects.json")
    with open(path) as f:
        text = f.read()
    doc = json.loads(text)
    if "mouths" not in doc["points"]:
        mouths = '  "mouths": {' + ", ".join(f'"{f}_lit": [0, 1, 0]' for f in ORDER) + "},\n"
        at = text.index('  "flues": {')
        text = text[:at] + mouths + text[at:]
    start = text.find(f'  "{CLIP}": [')
    if start >= 0:
        text = text[:start] + text[text.index("  ],\n", start) + 5:]
    block = f'  "{CLIP}": [\n' + ",\n".join("   " + json.dumps(e) for e in effects()) + "\n  ],\n"
    at = text.index('  "slag": [')
    text = text[:at] + block + text[at:]
    json.loads(text)  # still JSON
    with open(path, "w") as f:
        f.write(text)
    print("wrote", path)


def bake_one() -> dict:
    """This clip alone into the mod's animation file, as bosses.py bakes it; the other clips there are left alone."""
    from anim import bake
    from anim_fx import bake_effects

    with open(os.path.join(HERE, "slag_regent.geo.json")) as f:
        geo = json.load(f)["minecraft:geometry"][0]
    with open(os.path.join(HERE, "slag_regent.choreo.json")) as f:
        doc = json.load(f)
    with open(os.path.join(HERE, "slag_regent.effects.json")) as f:
        fx = json.load(f)
    one = {**doc, "clips": {CLIP: doc["clips"][CLIP]}}
    baked = bake_effects(bake(one, geo), {**fx, "clips": {CLIP: fx["clips"][CLIP]}}, "slag_regent",
                         {b["name"] for b in geo["bones"]}, {})
    with open(ANIMATIONS) as f:
        out = json.load(f)
    out["animations"].update(baked)
    with open(ANIMATIONS, "w") as f:
        f.write(json.dumps(out, indent=1) + "\n")
    print("wrote", os.path.normpath(ANIMATIONS))
    return geo


def mouths(geo: dict) -> None:
    """Each stack's mouth (the top of its ``_lit`` cap) on its firing frame, model pixels in the file's axes, as baked:
    ``RegentOrgan.MOUTHS`` takes them in ``ORDER``."""
    from geo_preview import keyframe, transforms
    import numpy as np

    with open(ANIMATIONS) as f:
        clip = json.load(f)["animations"][f"animation.slag_regent.{CLIP}"]
    bones = {b["name"]: b for b in geo["bones"]}
    for i, flue in enumerate(ORDER):
        t = fires(i)
        pose = {name: {"rotation": keyframe(ch.get("rotation"), t), "position": keyframe(ch.get("position"), t)}
                for name, ch in clip["bones"].items()}
        m = transforms(geo, pose)[flue + "_lit"]
        top = np.array([*bones[flue + "_lit"]["pivot"], 1.0]) + np.array([0, 1, 0, 0])
        x, y, z = (m @ top)[:3]
        print(f"    {{{x:.2f}, {y:.2f}, {z:.2f}}}, // {flue} at {t} s")


def main() -> None:
    write_choreo()
    write_effects()
    if "--bake" in sys.argv:
        mouths(bake_one())


if __name__ == "__main__":
    main()
