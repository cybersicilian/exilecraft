#!/usr/bin/env python3
"""The Dread Queen's Crown Bolt (``crown_bolt``; docs/bosses/29-dread-queen.md § Attacks): her own projectile (Ian,
2026-12-03: "every boss that fires projectiles needs its own projectiles").

    python3 tools/textures/boss_drafts/crown_bolt_rig.py

A dark bolt that leaves the skull on her staff: a long shard of court violet with a pale white-hot core, ringed by a
small circlet of three crown points that spins as it flies, so it reads as hers and as a thing to strike out of the
air. It flies point first and straight. Its hitbox is half a block. ``bosses.py`` paints it from the Queen's
materials plus these.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "crown_bolt"


def model() -> list[dict]:
    shard = [cube((0, 0, -1), (3, 3, 6)), cube((0, 0, -5), (2, 2, 3)), cube((0, 0, -7.5), (1, 1, 2)),  # the point
             cube((0, 0, 3.5), (2, 2, 3)), cube((0, 0, 6), (1, 1, 2))]                                 # the tail
    core = [cube((0, 0, -1), (1, 1, 7))]
    circlet = [cube((0, 2.75, 0), (4, 0.5, 1)), cube((0, -2.75, 0), (4, 0.5, 1)),
               cube((2.75, 0, 0), (0.5, 4, 1)), cube((-2.75, 0, 0), (0.5, 4, 1))]
    points = [cube((0, 4, 0), (1, 2, 1)), cube((3.5, -2, 0), (1, 2, 1), (0, 0, -120)),
              cube((-3.5, -2, 0), (1, 2, 1), (0, 0, 120))]
    return [bone("bolt", None, []),
            bone("bolt_shard", "bolt", shard),
            bone("bolt_core", "bolt_shard", core),
            bone("bolt_circlet", "bolt", circlet),
            bone("bolt_points", "bolt_circlet", points)]


MATERIALS = {"bolt_shard": {"material": "court_violet", "finish": ["glow"]},
             "bolt_core": {"material": "pallor", "finish": ["glow"]},
             "bolt_circlet": {"material": "gold", "finish": ["chipped"]},
             "bolt_points": {"material": "pallor", "finish": ["glow"]}}


def flight(length: float = 0.6) -> dict:
    return {"length": length, "keys": [
        key(0.0, {"bolt_circlet": {"rotation": [0, 0, 0]}, "bolt_shard": {"rotation": [0, 0, 0]}}),
        key(length * 0.5, {"bolt_circlet": {"rotation": [0, 0, 60]}, "bolt_shard": {"rotation": [0, 0, -45]}}),
        key(length, {"bolt_circlet": {"rotation": [0, 0, 120]}, "bolt_shard": {"rotation": [0, 0, -90]}})]}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
