#!/usr/bin/env python3
"""The Slag Regent's flue jet (``flue_jet``), the fire its organ of flue stacks lobs in the Flue Barrage (Ian,
2026-12-03: "The slag regent should lob jets of fire from its pipe organ"): its own projectile, not vanilla's fireball
(Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles").

    python3 tools/textures/boss_drafts/flue_jet_rig.py

A gout of flame torn off a stack's mouth: a white-hot head (``jet_core``, ember, hot) about 6 px across that leads,
a body of flame trailing it in four tapering layers (``jet_flame``), and two tongues licking off its sides
(``jet_tongue_l``, ``jet_tongue_r``). In flight the head throbs, the body stretches and snaps back, the tongues flick
and the whole flame rolls slowly about its line. Its hitbox is 0.6 of a block; the tail runs a block behind it, as a
flame's would. ``bosses.py`` paints it from the Regent's materials.
"""
from __future__ import annotations

import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "flue_jet"
# The body's layers, head to tail: centre along z, width, length; each a little higher than the last, as flame rises.
LAYERS = [(2.5, 6.0, 5.0), (6.5, 4.5, 4.0), (10.0, 3.0, 3.5), (13.0, 1.5, 3.0)]


def model() -> list[dict]:
    core = [cube((0, 0, -1.5), (5, 5, 6)), cube((0, 0, -1.5), (6, 4, 4)), cube((0, 0, -1.5), (4, 6, 4))]
    flame = [cube((0, 0.25 * i, z), (w, w, d)) for i, (z, w, d) in enumerate(LAYERS)]
    left = [cube((2.75, 0.5, 4.5), (1.5, 1.0, 5.0), (0, -18, 0)), cube((3.75, 1.0, 8.0), (1.0, 1.0, 3.0), (0, -28, 0))]
    right = [cube((-2.75, -0.5, 5.0), (1.5, 1.0, 4.5), (0, 18, 0)), cube((-3.5, 0.0, 8.0), (1.0, 1.0, 2.5), (0, 26, 0))]
    return [bone("jet", None, []),
            bone("jet_core", "jet", core),
            bone("jet_flame", "jet", flame, pivot=(0, 0, 0.5)),
            bone("jet_tongue_l", "jet_flame", left, pivot=(2.5, 0.5, 2.0)),
            bone("jet_tongue_r", "jet_flame", right, pivot=(-2.5, -0.5, 2.5))]


MATERIALS = {"jet": {"material": "ember", "finish": ["hot"]}, "jet_core": {"material": "ember", "finish": ["hot"]},
             "jet_flame": {"material": "ember", "finish": []}, "jet_tongue_l": {"material": "ember", "finish": []},
             "jet_tongue_r": {"material": "ember", "finish": []}}


def flight(length: float = 1.0, steps: int = 20) -> dict:
    """In one loop (a second) the flame rolls a turn about its line, the head throbs five times, the body stretches
    four times and the tongues flick twice, out of step with each other."""
    keys = []
    for i in range(steps + 1):
        u = i / steps
        throb = 1.0 + 0.1 * math.sin(10 * math.pi * u)
        stretch = 1.0 + 0.22 * math.sin(8 * math.pi * u)
        keys.append(key(length * u, {
            "jet": {"rotation": [0, 0, 360.0 * u]},
            "jet_core": {"scale": [throb, throb, 2.0 - throb]},
            "jet_flame": {"scale": [2.0 - stretch, 2.0 - stretch, stretch]},
            "jet_tongue_l": {"rotation": [0, -20.0 * math.sin(4 * math.pi * u), 8.0 * math.sin(8 * math.pi * u)]},
            "jet_tongue_r": {"rotation": [0, 20.0 * math.sin(4 * math.pi * u + 1.9), -8.0 * math.sin(8 * math.pi * u)]}}))
    return {"length": length, "keys": keys}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
