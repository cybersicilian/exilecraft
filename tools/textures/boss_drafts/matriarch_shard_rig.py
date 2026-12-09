#!/usr/bin/env python3
"""The Splinter Matriarch's shard (``matriarch_shard``), loosed from her spires in a fan: her own projectile, not
vanilla's amethyst shard (Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles").

    python3 tools/textures/boss_drafts/matriarch_shard_rig.py

A splinter of her spire glass (shardglass, frosted, veined with Resonance) about 13 px long, square in section and
turned edge-up so it reads as a crystal: a long point at the front, a snapped base behind where the glowing Resonance
core shows through the break, and a small side crystal grown off it. It flies point first and spins about its length,
twice a second. Its hitbox is 0.3 of a block. ``bosses.py`` paints it from her materials plus these.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "matriarch_shard"
EDGE = (0.0, 0.0, 45.0)  # square section turned edge-up


def model() -> list[dict]:
    glass = [cube((0, 0, 0), (2.5, 2.5, 7), EDGE),
             cube((0, 0, -4.75), (1.5, 1.5, 2.5), EDGE), cube((0, 0, -6.5), (0.5, 0.5, 1.0), EDGE),  # the point
             cube((0, 0.25, 4.0), (2.0, 2.0, 1.0), EDGE), cube((0.5, -0.25, 4.75), (1.0, 1.0, 0.5), EDGE),  # snapped base
             cube((1.25, 1.0, 1.0), (1.0, 1.0, 3.0), (20.0, 0.0, 45.0))]  # a side crystal
    core = [cube((0, 0, 1.25), (1.0, 1.0, 7.0), EDGE)]  # runs out to the break, where it shows
    return [bone("shard", None, []),
            bone("shard_spin", "shard", []),
            bone("shard_glass", "shard_spin", glass),
            bone("shard_core", "shard_spin", core)]


MATERIALS = {"shard_glass": {"material": "shardglass", "finish": ["frost", "lightning"]},
             "shard_core": {"material": "resonance", "finish": ["glow"]}}


def flight(length: float = 0.5) -> dict:
    return {"length": length, "keys": [key(length * i / 4, {"shard_spin": {"rotation": [0, 0, 90.0 * i]}})
                                       for i in range(5)]}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
