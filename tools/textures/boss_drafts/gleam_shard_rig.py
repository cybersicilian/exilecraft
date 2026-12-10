#!/usr/bin/env python3
"""The Gleam Consort's crystal shard (``gleam_shard``), thrown in its fans and blink bursts and split three ways by a
gleamlet: its own projectile (Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles").

    python3 tools/textures/boss_drafts/gleam_shard_rig.py

A spike of the Consort's crown crystal (shardglass, frosted) 4 x 4 x 12 px as the plan sizes it
(docs/bosses/12-gleam-consort.md § Attacks), square in section and turned edge-up: a long faceted point in front, a
collar of enamel where it broke off the veil, and a blue-white core of caught starlight that shows down its length. It
flies point first and turns about its length once a second, slower than the Matriarch's splinters: a thrown jewel, not
a splinter. Its hitbox is 0.3 of a block. ``bosses.py`` paints it from the Consort's materials plus these.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "gleam_shard"
EDGE = (0.0, 0.0, 45.0)  # square section turned edge-up


def model() -> list[dict]:
    crystal = [cube((0, 0, 0.5), (3.0, 3.0, 7.0), EDGE),
               cube((0, 0, -4.0), (2.0, 2.0, 2.5), EDGE), cube((0, 0, -5.75), (1.0, 1.0, 1.5), EDGE),  # the point
               cube((0.75, 0.75, 1.5), (1.0, 1.0, 4.0), EDGE)]  # a facet proud of the shaft
    collar = [cube((0, 0, 4.5), (4.0, 4.0, 1.5), EDGE), cube((0, 0, 5.75), (2.5, 2.5, 1.0), EDGE)]
    core = [cube((0, 0, 0.0), (1.0, 1.0, 9.0), EDGE)]
    return [bone("shard", None, []),
            bone("shard_spin", "shard", []),
            bone("shard_crystal", "shard_spin", crystal),
            bone("shard_collar", "shard_spin", collar),
            bone("shard_core", "shard_spin", core)]


MATERIALS = {"shard_crystal": {"material": "shardglass", "finish": ["frost"]},
             "shard_collar": {"material": "enamel", "finish": ["chipped"]},
             "shard_core": {"material": "resonance", "finish": ["glow"]}}


def flight(length: float = 1.0) -> dict:
    return {"length": length, "keys": [key(length * i / 4, {"shard_spin": {"rotation": [0, 0, 90.0 * i]}})
                                       for i in range(5)]}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
