#!/usr/bin/env python3
"""The Ooze Regent's glob (``gel_glob``), thrown by its Spit and its Spray: its own projectile, not vanilla's slime
ball (Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles"; #2065, #2579).

    python3 tools/textures/boss_drafts/gel_glob_rig.py

A gobbet of the Regent's sky gel, round at the front and drawn out behind into a dripping tail, with a clot of its
nucleus (dense gel, Resonance glowing through it) floating inside. In flight the gel wobbles and the clot drifts round.
About 8 px across, its hitbox 0.625 of a block (docs/bosses/02-ooze-regent.md § Attacks, Spit). ``bosses.py`` paints
it from the Regent's materials (sky slime; the earth variant's recolour is the Regent's) plus these.
"""
from __future__ import annotations

import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, write  # noqa: E402
from shot_rig import key  # noqa: E402

MODEL = "gel_glob"


def model() -> list[dict]:
    drop = [cube((0, 0, 0), (6, 6, 6)), cube((0, 0, 0), (8, 4.5, 4.5)), cube((0, 0, 0), (4.5, 8, 4.5)),
            cube((0, 0, -0.5), (4.5, 4.5, 8))]  # round all over, a little fuller at the front it leads with
    tail = [cube((0, 0.25, 4.5), (3.5, 3.5, 2.5)), cube((0, 0.5, 6.5), (2.0, 2.0, 2.0)),
            cube((0, 0.75, 8.0), (1.0, 1.0, 1.5))]  # drawn out behind, a bead at its end
    return [bone("glob", None, []),
            bone("gel_drop", "glob", drop),
            bone("gel_tail", "glob", tail, pivot=(0, 0, 3.5)),
            bone("gel_clot", "glob", [cube((0.5, 0.5, 0.0), (3, 3, 3))], pivot=(0.5, 0.5, 0.0))]


MATERIALS = {"gel_drop": {"material": "sky_slime", "finish": ["gel"], "cracks": "none"},
             "gel_tail": {"material": "sky_slime", "finish": ["gel"], "cracks": "none"},
             "gel_clot": {"material": "sky_slime", "finish": ["dense", "lightning"], "cracks": "none"}}


def flight(length: float = 1.0, steps: int = 10) -> dict:
    """The gel wobbles twice a loop, keeping its volume; the tail sways; the clot drifts round once."""
    keys = []
    for i in range(steps + 1):
        u = i / steps
        wob = 1.0 + 0.08 * math.sin(4 * math.pi * u)
        keys.append(key(length * u, {"gel_drop": {"scale": [wob, 2.0 - wob, 1.0 + 0.5 * (1.0 - wob)]},
                                     "gel_tail": {"rotation": [8.0 * math.sin(4 * math.pi * u + 0.8),
                                                               10.0 * math.sin(2 * math.pi * u), 0]},
                                     "gel_clot": {"position": [0.6 * math.cos(2 * math.pi * u),
                                                               0.6 * math.sin(2 * math.pi * u), 0.0]}}))
    return {"length": length, "keys": keys}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
