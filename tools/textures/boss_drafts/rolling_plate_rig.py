#!/usr/bin/env python3
"""The Mossback Engine's Dissonant add, the rolling plate (``mossback_plate``; docs/bosses/05-mossback-engine.md, Adds).

    python3 tools/textures/boss_drafts/rolling_plate_rig.py && python3 tools/textures/bosses.py --only mossback_engine --model mossback_plate

Writes ``mossback_plate.geo.json``, ``mossback_plate.materials.json`` (its bones, added to the Engine's materials) and
``mossback_plate.choreo.json`` beside this file; ``bosses.py`` paints and bakes them into Exile Frontier. Safe to run
again. Model pixels, y up, front -z, lying flat on the ground at rest.

A shed shell (the Engine's ``shed_plates`` tears shells 1 and 5 off, ``mossback_engine_rig.py``): its brass-casing lower
band (52 wide, 8 tall, 14 long), the lip where the bands step, and the narrower upper band on it, the moss gone. It is
the shape the issue (#2052) calls (b): the band tumbling end over end along its lane, turning about its long axis like
a log, 3.25 blocks across the lane and 0.9 high, so its lane reads as wide as it is. Lying flat it is the plan's slab
(3.5 x 0.6 x 0.75 blocks once it bites 4 px into the tile). It is built in two halves either side of the ember heat
seam that ran down the Engine's back, so a crack sags it in the middle and death breaks it in two.

- ``root`` > ``plate`` (no cubes; its pivot the band's middle, 7 up, about which it tumbles) > ``plate_l`` / ``plate_r``
  (each half: lower band, lip, upper band; hinged at the top of the seam, so a sag opens the crack
  underneath) and ``plate_seam`` (the ember seam, a
  ring standing a quarter pixel proud all round the middle).

Clips: ``wobble`` (10 ticks: it rocks on its face, readying), ``roll`` (looped: two tumbles a half second, 0.7 blocks a
tick along a 3.5-block round), ``topple`` (it slams down flat and bites 4 px into the tile, held), ``crack`` (from the
topple's rest: the halves sag at the seam, which flares; held) and ``death`` (the halves break apart and sink, held).
"""
from __future__ import annotations

import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from geo_rig import bone, geometry, keyed, r3, sampled  # noqa: E402

MODEL = "mossback_plate"
W, UPPER_W, LIP_W = 52.0, 40.0, 48.0  # the Engine's plate 1 and 5: lower band, upper band and lip widths
LOWER, UPPER = (0.0, 8.0), (8.0, 14.0)  # the bands' heights, lying flat (the Engine's 18-26 and 26-32, set down)
L = 14.0  # its length along the lane
MID = (LOWER[0] + UPPER[1]) / 2  # the middle it tumbles about
BITE = 4.0  # how far it sinks into the tile when it topples


def half(sx: int) -> list[dict]:
    """One half of the band, x from the seam out to its end on side ``sx``."""
    return [cube((sx * W / 4, (LOWER[0] + LOWER[1]) / 2, 0), (W / 2, LOWER[1] - LOWER[0], L)),
            cube((sx * LIP_W / 4, LOWER[1] + 0.5, 0), (LIP_W / 2, 1, L - 0.5)),
            cube((sx * UPPER_W / 4, (UPPER[0] + UPPER[1]) / 2, 0), (UPPER_W / 2, UPPER[1] - UPPER[0], L - 1))]


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []),
             bone("plate", "root", (0, MID, 0), []),
             bone("plate_l", "plate", (0, UPPER[1], 0), half(1)),
             bone("plate_r", "plate", (0, UPPER[1], 0), half(-1)),
             bone("plate_seam", "plate", (0, MID, 0), [cube((0, MID, 0), (1.5, UPPER[1] - LOWER[0] + 0.5, L + 0.5))])]
    return geometry(MODEL, bones, 3.6, 1.2, 0.4)


MATERIALS = {"root": {"material": "brass"}, "plate": {"material": "brass"},
             "plate_l": {"material": "brass", "finish": ["dark_casing", "verdigris", "rivets"]},
             "plate_r": {"material": "brass", "finish": ["dark_casing", "verdigris", "rivets"]},
             "plate_seam": {"material": "ember", "finish": ["hot"]}}


def tumble(t: float, turns_per_s: float) -> dict:
    """Its pose ``t`` seconds into a roll: turned about x, its middle lifted so a corner, not the middle, meets the
    ground (a square's lowest corner swings out to the half-diagonal)."""
    a = 360.0 * turns_per_s * t
    rad = math.radians(a)
    half_h, half_l = (UPPER[1] - LOWER[0]) / 2, L / 2
    low = abs(half_h * math.cos(rad)) + abs(half_l * math.sin(rad))  # its lowest point under the middle
    return {"plate": {"rotation": r3([a, 0, 0]), "position": r3([0, low - half_h, 0])}}


def choreo() -> dict:
    wobble = keyed(0.5, [(0.0, "linear", {}),
                         (0.12, "in_out", {"plate": [-10, 0, 2]}),
                         (0.25, "in_out", {"plate": [8, 0, -2]}),
                         (0.38, "in_out", {"plate": [-5, 0, 1]}),
                         (0.5, "out", {})])
    roll = sampled(0.5, 0.05, lambda t: tumble(t, 4.0), True)
    flat = {"root": {"position": [0, -BITE, 0]}}
    topple = keyed(0.75, [(0.0, "linear", {"plate": {"rotation": [45, 0, 0], "position": [0, 2.9, 0]}}),
                          (0.2, "in_quad", {"plate": [0, 0, 0]}),
                          (0.3, "out", {"plate": [-6, 0, 1.5], "root": {"position": [0, -BITE * 0.7, 0]}}),
                          (0.45, "in_out", {**flat, "plate": [2, 0, -0.5]}),
                          (0.75, "out", flat)], "hold")
    sag = {**flat, "plate_l": [0, 0, -4], "plate_r": [0, 0, 4]}
    crack = keyed(0.5, [(0.0, "linear", flat),
                        (0.08, "out", {**flat, "plate": [0, 0, 2], "plate_seam": {"scale": [1.6, 1.1, 1.1]}}),
                        (0.16, "in_out", {**sag, "plate": [0, 0, -1.5], "plate_seam": {"scale": [1.3, 1.05, 1.05]}}),
                        (0.5, "out", sag)], "hold")
    death = keyed(1.0, [(0.0, "linear", sag),
                        (0.15, "out", {**flat, "plate_l": {"rotation": [0, 0, -14], "position": [3, 0, 0]},
                                       "plate_r": {"rotation": [0, 0, 14], "position": [-3, 0, 0]},
                                       "plate_seam": {"scale": [2.0, 1.2, 1.2]}}),
                        (0.6, "in_out", {"root": {"position": [0, -BITE - 3, 0]},
                                         "plate_l": {"rotation": [6, 0, -18], "position": [5, 0, 0]},
                                         "plate_r": {"rotation": [-6, 0, 18], "position": [-5, 0, 0]},
                                         "plate_seam": {"scale": [0, 0, 0]}}),
                        (1.0, "in_quad", {"root": {"position": [0, -BITE - 12, 0], "scale": [0.2, 0.2, 0.2]},
                                          "plate_l": {"rotation": [6, 0, -18], "position": [5, 0, 0]},
                                          "plate_r": {"rotation": [-6, 0, 18], "position": [-5, 0, 0]},
                                          "plate_seam": {"scale": [0, 0, 0]}})], "hold")
    wobble["ground"] = True
    return {"model": MODEL, "fps": 20,
            "clips": {"wobble": wobble, "roll": roll, "topple": topple, "crack": crack, "death": death}}


def main() -> None:
    files = {f"{MODEL}.geo.json": model(), f"{MODEL}.materials.json": MATERIALS, f"{MODEL}.choreo.json": choreo()}
    for name, data in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    main()
