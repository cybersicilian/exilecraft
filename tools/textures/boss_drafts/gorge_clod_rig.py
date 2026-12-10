#!/usr/bin/env python3
"""The Sapper Leviathan's gorge clod (``gorge_clod``): a gob of chewed spoil glistening with carbide grit, five of
them retched at once onto players outside its reach (docs/bosses/13-sapper-leviathan.md § Attacks, Retch; #2101).
Its own projectile, never a vanilla one (#2065); each leaves a bile slick where it lands (the entity's splash).

    python3 tools/textures/boss_drafts/gorge_clod_rig.py && python3 tools/textures/bosses.py --only sapper_leviathan --model gorge_clod

A lumpy clod of steppe spoil (peat-dark, packed) about 6 px across, studded with steel-bright grit, slathered in the
acid bile it was retched in, which drags out behind it as it flies. It tumbles end over end, the bile quivering, and
drops spoil dust and a drip of bile along its arc (the Leviathan's set, ``boss_particles/sapper_leviathan.json``).
``bosses.py`` paints it from the Leviathan's materials plus these.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "gorge_clod"
P = "exile_frontier:sapper_leviathan/"


def model() -> list[dict]:
    clod = [cube((0, 0, 0), (5, 5, 5)), cube((0.5, 0.5, -0.5), (6, 3.5, 4)), cube((-0.5, -0.5, 0.5), (3.5, 6, 4)),
            cube((1.5, 1.5, 1.0), (2.5, 2.5, 2.5))]
    grit = [cube((2.75, 0.5, -1.0), (0.5, 0.5, 0.5)), cube((-1.0, 2.75, 0.5), (0.5, 0.5, 0.5)),
            cube((0.5, -2.75, -1.5), (0.5, 0.5, 0.5)), cube((-2.25, -1.0, -2.0), (0.5, 0.5, 0.5)),
            cube((1.25, 1.0, -2.75), (0.5, 0.5, 0.5))]
    bile = [cube((0, 0.25, 2.25), (4, 4, 2)), cube((0, 0.5, 4.0), (2.5, 2.5, 2)), cube((0, 0.75, 5.5), (1, 1, 1.5))]
    return [bone("clod", None, []),
            bone("clod_tumble", "clod", []),
            bone("clod_body", "clod_tumble", clod),
            bone("clod_grit", "clod_tumble", grit),
            bone("clod_bile", "clod", bile)]


MATERIALS = {"clod_body": {"material": "spoil", "finish": ["chipped"]},
             "clod_grit": {"material": "steel"},
             "clod_bile": {"material": "sulfuric_acid", "finish": ["clear", "gel"]}}


def flight(length: float = 0.8) -> dict:
    return {"length": length, "keys": [
        key(length * i / 4, {"clod_tumble": {"rotation": [90.0 * i, 0, 15.0 * i]},
                             "clod_bile": {"scale": [0.9, 0.9, 1.15] if i % 2 else [1.05, 1.05, 0.9]}})
        for i in range(5)]}


def effects() -> dict:
    return {"_doc": "What the gorge clod's flight throws off each loop (its trail); the Leviathan's own particles.",
            "points": {"clod": {"clod": [0, 0, 0]}, "drip": {"clod_bile": [0, 0, 5]}},
            "clips": {"flight": [{"t": [0.0, 0.6], "every": 0.2, "particle": P + "spoil_dust", "from": "clod",
                                  "count": 1, "spread": 0.1, "speed": 0.01},
                                 {"t": 0.4, "particle": P + "bile", "from": "drip", "count": 1, "speed": 0.02}]}}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight(), effects=effects())
