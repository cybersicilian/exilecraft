#!/usr/bin/env python3
"""The Slag Regent's accordion fist: lazy tongs in its forearm that shoot the maul out for a pummel and a ranged bonk.

    python3 tools/textures/boss_drafts/slag_regent_arm.py

Ian, 2026-12-03: "The slag regent should be able to 'accordion pummel' its fist and extend it to do a ranged bonk".
The maul's forearm is a housing; folded flat inside it (``tongs``) are twelve lazy-tong units, two crossed iron bars
each (``tong_a_N``, ``tong_b_N``, A carrying the pins through both). Opening the bars' angle stretches the tongs and carries the
maul down the arm, so the fist punches out and back like a cartoon boxing glove. Run it, then ``bosses.py``; it is
safe to run again. It edits, in place:

- ``slag_regent.geo.json``: the tong bones under ``right_forearm`` (the maul keeps its place at the wrist);
- ``slag_regent.materials.json``: their iron;
- ``slag_regent.choreo.json``: the ``pummel`` clip (3.2 s), timed to ``RegentPummel``: the fist aims by 0.75 s, jabs
  half out at 1.0 s and 1.4 s and bonks fully out at 2.0 s, then reels in by 2.75 s. The arm and body are key poses;
  the tongs and maul are keyed every frame from one stretch curve, so the bars, pins and maul stay joined;
- ``slag_regent.effects.json``: its sounds and smoke (pistons as the tongs fire and reel in).

The geometry, in model pixels: the housing is 10 deep and runs from the elbow (y 34) to the wrist (y 19). A unit's
bars are BAR long and cross at their middles; at angle phi from the arm a unit is BAR cos(phi) long and BAR sin(phi)
across. Folded (phi 82 degrees) the twelve fill the 15 pixels of housing and stand 9.9 across, inside it; fully out
(14 degrees) they are 99 long, so the maul travels 84 pixels (5.2 blocks) past the wrist.
"""
from __future__ import annotations

import json
import math
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
UNITS, BAR, THICK = 12, 8.5, 1.5
ELBOW, WRIST, ARM_X = 34.0, 19.0, -27.0
FOLDED = (ELBOW - WRIST) / UNITS                     # each unit's length, folded
PHI_FOLDED = math.degrees(math.acos(FOLDED / BAR))
PHI_OUT = 14.0
OUT = BAR * math.cos(math.radians(PHI_OUT))          # each unit's length, fully out
JAB = 0.45                                           # a jab's stretch, as a share of the full bonk's
LAYER = THICK / 2                                    # A bars lie this far toward the model's -x, B toward +x
FPS, LENGTH = 20, 3.2
# Server timings (RegentPummel): the jabs land at 1.0 s and 1.4 s, the bonk at 2.0 s.
JAB_TIMES, BONK_TIME = (1.0, 1.4), 2.0


def unit_y(i: int) -> float:
    """Unit i's crossing, folded: the tongs run down the hanging arm from the elbow."""
    return ELBOW - (i + 0.5) * FOLDED


def tongs(geo: dict) -> None:
    bones = geo["bones"]
    bones[:] = [b for b in bones if not (b["name"] == "tongs" or b["name"].startswith("tong_"))]
    at = next(i for i, b in enumerate(bones) if b["name"] == "right_forearm")
    new = [{"name": "tongs", "parent": "right_forearm", "pivot": [ARM_X, ELBOW, 0.0]}]
    for i in range(UNITS):
        y = unit_y(i)
        # The bars open in the arm's front-back plane, so the lattice stands upright when the arm is raised to punch
        # and reads side-on to everyone watching; A and B lie side by side, a pin through both at every joint.
        pins = [cube((ARM_X, y + dy, 0.0), (2 * THICK + 0.5, THICK, THICK)) for dy in (-BAR / 2, 0.0, BAR / 2)]
        new.append({"name": f"tong_a_{i}", "parent": "tongs", "pivot": [ARM_X - LAYER, y, 0.0],
                    "rotation": [round(PHI_FOLDED, 3), 0.0, 0.0],
                    "cubes": [cube((ARM_X - LAYER, y, 0.0), (THICK, BAR, THICK))] + pins})
        new.append({"name": f"tong_b_{i}", "parent": "tongs", "pivot": [ARM_X + LAYER, y, 0.0],
                    "rotation": [round(-PHI_FOLDED, 3), 0.0, 0.0],
                    "cubes": [cube((ARM_X + LAYER, y, 0.0), (THICK, BAR, THICK))]})
    bones[at + 1:at + 1] = new


# The stretch through the clip (0 folded, 1 fully out): (seconds, stretch, ease into it).
STRETCH = [(0.0, 0.0, "linear"), (0.75, 0.0, "linear"), (0.85, 0.06, "out"), (0.9, 0.0, "in"),
           (1.0, JAB, "out"), (1.1, JAB, "linear"), (1.25, 0.0, "in_out"), (1.3, 0.0, "linear"),
           (1.4, JAB, "out"), (1.5, JAB, "linear"), (1.65, 0.0, "in_out"), (1.9, 0.0, "linear"),
           (2.0, 1.0, "out"), (2.1, 0.95, "in_out"), (2.3, 1.0, "in_out"), (2.75, 0.0, "in_out"), (3.2, 0.0, "linear")]
EASES = {"linear": lambda x: x, "in": lambda x: 1 - math.cos(math.pi * x / 2), "out": lambda x: math.sin(math.pi * x / 2),
         "in_out": lambda x: 0.5 - 0.5 * math.cos(math.pi * x)}


def stretch_at(t: float) -> float:
    for (ta, sa, _), (tb, sb, ease) in zip(STRETCH, STRETCH[1:]):
        if ta <= t <= tb:
            return sa + (sb - sa) * EASES[ease]((t - ta) / (tb - ta) if tb > ta else 1.0)
    return 0.0


def tong_tracks() -> dict:
    """Every tong bone and the maul keyed each frame: unit i's crossing slides (i + 1/2) units' growth down the arm,
    its bars open to the angle that length gives, and the maul rides the end, all twelve units' growth out."""
    tracks: dict[str, list] = {}
    frames = int(round(LENGTH * FPS))
    held = [stretch_at(f / FPS) for f in range(frames + 1)]
    for f in range(frames + 1):
        if 0 < f < frames and held[f - 1] == held[f] == held[f + 1]:
            continue  # a hold: the keys either side carry it
        t = round(f / FPS, 4)
        s = FOLDED + held[f] * (OUT - FOLDED)
        turn = math.degrees(math.acos(min(1.0, s / BAR))) - PHI_FOLDED
        grow = s - FOLDED
        for i in range(UNITS):
            slide = [0.0, round(-(i + 0.5) * grow, 3), 0.0]
            for side, sign in (("a", 1), ("b", -1)):
                tracks.setdefault(f"tong_{side}_{i}", []).append(
                    {"t": t, "ease": "linear", "pose": {"rotation": [round(sign * turn, 3), 0.0, 0.0], "position": slide}})
        tracks.setdefault("maul", []).append(
            {"t": t, "ease": "linear", "pose": {"position": [0.0, round(-UNITS * grow, 3), 0.0]}})
    return tracks


# The arm and body, as key poses (rotations as tools/textures/geo_preview.py draws them: -X swings a hanging arm
# forward). The arm aims level with the torso, which leans in 14 degrees all through the strikes, so the fist runs
# down a line falling about 14 degrees: a jab meets a head at 5 blocks, the bonk a chest at 8.
# The back (right) foot is turned so its toe stands level with the front sole: both feet bear the weight.
BRACED = {"left_leg": [-20, 0, 0], "left_shin": [22, 0, 0], "right_leg": [12, 0, 0], "right_shin": [8, 0, 0],
          "right_foot": [-17.6, 0, 0]}
AIM = {"torso": [6, -8, 2], "body": {"rotation": [0, -4, 0], "position": [0, -1.5, 0]}, "right_arm": [-90, -6, 4],
       "right_forearm": [6, 0, 0], "left_arm": [10, 0, -10], "head": [4, 6, 0], **BRACED}


def pose(base: dict, **over) -> dict:
    out = json.loads(json.dumps(base))
    out.update(over)
    return out


def key(t: float, p: dict, ease: str = "in_out") -> dict:
    return {"t": t, "ease": ease, "pose": p}


def pummel() -> dict:
    jab = pose(AIM, torso=[6, -12, 2], body={"rotation": [0, -6, 0], "position": [0, -2, 0]})
    coil = pose(AIM, torso=[6, 6, 0], body={"rotation": [0, 4, 0], "position": [0, -1, 0]}, right_arm=[-90, -2, 6])
    bonk = pose(AIM, torso=[6, -16, 3], body={"rotation": [0, -8, 0], "position": [0, -2.5, 0]}, head=[8, 8, 0],
                left_leg=[-30, 0, 0], left_shin=[34, 0, 0], right_leg=[18, 0, 0], right_shin=[20, 0, 0],
                right_foot=[-29.7, 0, 0])
    wind = {"torso": [-8, 24, -3], "body": {"rotation": [0, 8, 0], "position": [0, -1, 0]}, "right_arm": [-40, 8, 24],
            "right_forearm": [-60, 0, 0], "left_arm": [-6, 0, -8], "head": [-6, -14, 0],
            "left_leg": [-16, 0, 0], "left_shin": [18, 0, 0], "right_leg": [10, 0, 0], "right_shin": [6, 0, 0],
            "right_foot": [-13.7, 0, 0]}
    keys = [key(0.0, {}), key(0.45, wind, "out"), key(0.75, AIM),
            key(1.0, jab, "out"), key(1.25, AIM), key(1.4, jab, "out"), key(1.65, AIM),
            key(1.9, coil), key(BONK_TIME, bonk, "out_cubic"), key(2.3, pose(bonk, torso=[6, -13, 3]), "out_quad"),
            key(2.75, AIM), key(LENGTH, {})]
    marks = [{"t": t, "label": f"A jab lands: the fist's lane, half out (RegentPummel, tick {round(t * 20)})"}
             for t in JAB_TIMES]
    marks.append({"t": BONK_TIME, "label": "The bonk lands: the fist's lane, fully out, cut at the first wall "
                                           f"(RegentPummel, tick {round(BONK_TIME * 20)})"})
    return {"length": LENGTH, "loop": False, "ground": True, "keys": keys, "tracks": tong_tracks(), "marks": marks}


EFFECTS = [
    {"t": 0.05, "sound": "minecraft:block.chain.place", "volume": 1.6, "pitch": 0.5,
     "note": "the tongs rattle in their housing as it cocks the fist"},
    {"t": [0.2, 0.85], "every": 0.1, "particle": "minecraft:smoke", "from": "maul", "count": 2, "spread": 0.3, "up": 0.02},
    {"t": 0.6, "sound": "minecraft:block.blastfurnace.fire_crackle", "volume": 2.0, "pitch": 0.6},
    {"t": 0.95, "sound": "minecraft:block.piston.extend", "volume": 1.8, "pitch": 0.7, "note": "a jab fires"},
    {"t": 1.2, "sound": "minecraft:block.piston.contract", "volume": 1.4, "pitch": 0.9},
    {"t": 1.35, "sound": "minecraft:block.piston.extend", "volume": 1.8, "pitch": 0.75, "note": "a jab fires"},
    {"t": 1.6, "sound": "minecraft:block.piston.contract", "volume": 1.4, "pitch": 0.9},
    {"t": 1.8, "sound": "minecraft:block.grindstone.use", "volume": 1.6, "pitch": 0.6, "note": "it winds the bonk"},
    {"t": 1.95, "sound": "minecraft:block.piston.extend", "volume": 2.4, "pitch": 0.5, "note": "the bonk fires"},
    {"t": [1.95, 2.3], "every": 0.05, "particle": "minecraft:small_flame", "from": "maul", "count": 2, "spread": 0.3},
    {"t": 2.35, "sound": "minecraft:block.piston.contract", "volume": 1.8, "pitch": 0.5, "note": "it reels the fist in"},
]


def edit(name: str, fn, indent: int = 1) -> None:
    path = os.path.join(HERE, name)
    with open(path) as f:
        doc = json.load(f)
    fn(doc)
    with open(path, "w") as f:
        f.write(json.dumps(doc, indent=indent) + "\n")
    print("wrote", path)


def effects() -> None:
    """The effects file is laid out by hand, an entry a line, so the pummel's list goes in as text before the slag's."""
    path = os.path.join(HERE, "slag_regent.effects.json")
    with open(path) as f:
        text = f.read()
    start = text.find('  "pummel": [')
    if start >= 0:
        text = text[:start] + text[text.index("  ],\n", start) + 5:]
    block = '  "pummel": [\n' + ",\n".join("   " + json.dumps(e) for e in EFFECTS) + "\n  ],\n"
    at = text.index('  "slag": [')
    text = text[:at] + block + text[at:]
    json.loads(text)  # still JSON
    with open(path, "w") as f:
        f.write(text)
    print("wrote", path)


def choreo(doc: dict) -> None:
    doc["clips"]["pummel"] = pummel()
    note = (" The pummel's jabs land at 1.0 s and 1.4 s and its bonk at 2.0 s (RegentPummel), its tongs keyed every"
            " frame by slag_regent_arm.py, which writes it.")
    if note not in doc["_doc"]:
        doc["_doc"] += note


def main() -> None:
    edit("slag_regent.geo.json", lambda d: tongs(d["minecraft:geometry"][0]))
    edit("slag_regent.materials.json", lambda d: d.update({"tongs": {"material": "rusted_iron", "finish": ["rust"]}}), 2)
    edit("slag_regent.choreo.json", choreo)
    effects()


if __name__ == "__main__":
    main()
