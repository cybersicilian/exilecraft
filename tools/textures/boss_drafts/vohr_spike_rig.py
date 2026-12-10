#!/usr/bin/env python3
"""Vohr Ym Terat's thrown spike (``vohr_spike``): the gold spike she draws up out of her shadow in Pierce and throws
down the lane and back to her hand (docs/bosses/24-vohr-ym-terat.md § Attacks, Pierce). Her own projectile, never
vanilla particles faking a body (#2065).

    python3 tools/textures/boss_drafts/vohr_spike_rig.py

The same spike as ``held_spike`` in her fist, laid along z with its point leading (-z): a 30 px gold shaft, the filigree
knop at its middle, a thin point 6 px long, and a small lit glint at the tip so the lane can see it coming. It flies
level, twisting about its own length once a second, as a thrown spear turns. ``bosses.py`` paints it from her
materials plus these.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube, rod  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "vohr_spike"


def model() -> list[dict]:
    shaft = [rod((0, 0, 18), (0, 0, -12), 1.5), cube((0, 0, 17.5), (2.0, 2.0, 1.0))]  # the butt capped
    knop = [cube((0, 0, 2), (2.5, 2.5, 2.0)), cube((0, 0, -4), (2.0, 2.0, 1.0))]
    point = [rod((0, 0, -12), (0, 0, -18), 0.5)]
    glint = [cube((0, 0, -18.25), (1.0, 1.0, 0.5))]
    return [bone("spike", None, []),
            bone("spike_twist", "spike", []),
            bone("spike_shaft", "spike_twist", shaft),
            bone("spike_knop", "spike_twist", knop),
            bone("spike_point", "spike_twist", point),
            bone("spike_glint", "spike_twist", glint)]


MATERIALS = {"spike_shaft": {"material": "gold"},
             "spike_knop": {"material": "gold", "finish": ["filigree"]},
             "spike_point": {"material": "gold"},
             "spike_glint": {"material": "wraith_white", "finish": ["glow"]}}


def flight(length: float = 1.0) -> dict:
    return {"length": length, "keys": [key(length * i / 4, {"spike_twist": {"rotation": [0, 0, -90.0 * i]}})
                                       for i in range(5)]}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
