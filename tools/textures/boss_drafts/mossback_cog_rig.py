#!/usr/bin/env python3
"""The Mossback Engine's tossed cog (``mossback_cog``; #2578, #2648): the cogwheel it raises from inside its head onto
the scoop and flings (docs/bosses § Mossback Engine). Its own projectile, never a vanilla stand-in (#2065).

    python3 tools/textures/boss_drafts/mossback_cog_rig.py

The same Create cogwheel as the rig's ``cog_a``/``cog_b``, at a block across: a brass wheel of two crossed squares
with eight teeth round its rim, an andesite hub and axle stub through it, and moss caught between three of its teeth
(phase 1 drags it up out of the mound). It flies upright, edge on to its line, and spins about its axle (x) a full turn
every half second. ``bosses.py`` paints it from the Engine's materials plus these.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube, ring  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "mossback_cog"
C = (0.0, 0.0, 0.0)


def model() -> list[dict]:
    wheel = [cube(C, (4, 11, 11)), cube(C, (4, 11, 11), (45, 0, 0))] + ring(C, 6.5, 2.5, 4, "yz", 8, 22.5, 382.5, 0.45)
    hub = [cube(C, (5, 4, 4)), cube(C, (7, 2, 2))]
    moss = [cube((0, 5.5, 2.5), (4.5, 2, 2)), cube((0, -3.5, 5.0), (4.5, 2, 2)), cube((0, -5.5, -3.0), (4.5, 2, 1.5)),
            cube((1.5, 4.0, 4.5), (1.5, 1, 1))]
    return [bone("cog", None, []),
            bone("cog_spin", "cog", []),
            bone("cog_wheel", "cog_spin", wheel),
            bone("cog_hub", "cog_spin", hub),
            bone("cog_moss", "cog_spin", moss)]


MATERIALS = {"cog_wheel": {"material": "brass"},
             "cog_hub": {"material": "andesite"},
             "cog_moss": {"material": "foliage", "cracks": "none"}}


def flight(length: float = 0.5) -> dict:
    return {"length": length, "keys": [key(length * i / 4, {"cog_spin": {"rotation": [-90.0 * i, 0, 0]}})
                                       for i in range(5)]}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
