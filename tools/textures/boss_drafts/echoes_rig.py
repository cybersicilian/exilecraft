#!/usr/bin/env python3
"""Fix up the Echoes' ChatGPT drafts where they read poorly (docs/bosses/21-echoes.md, Model), then run
``echoes_clips.py``:

    python3 tools/textures/boss_drafts/echoes_build.py     # ChatGPT's generator: the four drafts
    python3 tools/textures/boss_drafts/echoes_rig.py       # these fixes, in place
    python3 tools/textures/boss_drafts/echoes_clips.py

- **The Broken Chord's cracks** were four tilted teal blades standing off the front plate (they read as grass). They
  are now seams of light in the plates' own gaps: a vertical and a horizontal one on the front, and one down each
  side, flush with the plates, so the cube reads as cracked and leaking.
- **The First Voice's arms** hung straight inside its robe. They now hold the cymbal-plates out from its sides, as the
  concept has them, and the robe flares at the hem over the chime rods.

Idempotent: it keys on the drafts' shapes and rewrites the same values each run.
"""
from __future__ import annotations

import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402

FRONT = -13.75  # the front plate's face plane, plus a hair so the seam sits in its gap


def seams() -> dict[str, tuple[list[dict], list[float]]]:
    """Each crack bone's cubes and pivot: in the plates' 2 px gaps, a step proud of them."""
    return {
        "chord_crack_0": ([cube((0, 14, FRONT), (2, 24, 1)), cube((-1, 9, FRONT - 0.5), (1, 3, 1)),
                           cube((1, 19, FRONT - 0.5), (1, 3, 1))], [0, 14, FRONT]),
        "chord_crack_1": ([cube((0, 14, FRONT), (24, 2, 1)), cube((-6, 15, FRONT - 0.5), (3, 1, 1)),
                           cube((7, 13, FRONT - 0.5), (3, 1, 1))], [0, 14, FRONT]),
        "chord_crack_2": ([cube((-FRONT, 14, 0), (1, 24, 2)), cube((-FRONT + 0.5, 6, -1), (1, 4, 1))], [-FRONT, 14, 0]),
        "chord_crack_3": ([cube((FRONT, 14, 0), (1, 24, 2)), cube((FRONT - 0.5, 21, 1), (1, 4, 1))], [FRONT, 14, 0]),
    }


ARMS = {"voice_left_arm": [-15, 0, -40], "voice_right_arm": [-15, 0, 40]}
HEM = [cube((0, 31, 0), (30, 6, 18)), cube((0, 28, 0), (34, 3, 20))]


def fix(path: str, edit) -> None:
    with open(path) as f:
        geo = json.load(f)
    for b in geo["minecraft:geometry"][0]["bones"]:
        edit(b)
    with open(path, "w") as f:
        json.dump(geo, f, indent=2)
        f.write("\n")
    print("fixed", os.path.basename(path))


def chord(b: dict) -> None:
    if b["name"] in seams():
        b["cubes"], b["pivot"] = seams()[b["name"]]
        b.pop("rotation", None)


def voice(b: dict) -> None:
    if b["name"] in ARMS:
        b["rotation"] = ARMS[b["name"]]
    if b["name"] == "voice_body":
        hem = [c["size"] for c in HEM]
        b["cubes"] = [c for c in b["cubes"] if c["size"] not in hem] + HEM


def main() -> None:
    fix(os.path.join(HERE, "broken_chord.geo.json"), chord)
    fix(os.path.join(HERE, "first_voice.geo.json"), voice)


if __name__ == "__main__":
    main()
