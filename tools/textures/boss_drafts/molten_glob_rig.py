#!/usr/bin/env python3
"""The Slag Regent's molten glob (``molten_glob``), the slag it flings from its ladle: its own projectile, not
vanilla's magma cream (Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles").

    python3 tools/textures/boss_drafts/molten_glob_rig.py

A white-hot core of molten slag (``glob_core``, ember, glowing) about 7 px across, in a crust of cooling slag plates
(``glob_crust``, the Regent's slag with glowing cracks) with gaps where the core shows, and a drip of melt trailing it
(``glob_drip``). In flight the crust rolls round the core, the core quivers, and the drip stretches and snaps back.
Its hitbox is half a block, so it reads about that size. ``bosses.py`` paints it from the Regent's materials.
"""
from __future__ import annotations

import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "molten_glob"
# Crust plates round the roll axis (z): angle in degrees, tangential width, length along z, centre along z.
PLATES = [(15, 4.5, 5.0, -0.5), (100, 3.5, 4.0, 0.5), (190, 4.5, 4.5, -0.25), (280, 3.0, 5.5, 0.25), (235, 2.0, 2.5, 2.25)]


def plate(angle: float, width: float, length: float, z: float, radius: float = 4.0) -> dict:
    a = math.radians(angle)
    return cube((radius * math.cos(a), radius * math.sin(a), z), (width, 1.0, length), (0.0, 0.0, -(angle - 90.0)))


def model() -> list[dict]:
    core = [cube((0, 0, 0), (7, 5, 5)), cube((0, 0, 0), (5, 7, 5)), cube((0, 0, 0), (5, 5, 7))]
    crust = [plate(*p) for p in PLATES]
    crust.append(cube((0.5, 0.5, -4.0), (4.0, 3.5, 1.0), (0, 0, 12)))  # the cap it leads with
    drip = [cube((0, -0.5, 4.5), (3, 3, 2.5)), cube((0, -1.0, 6.5), (2, 2, 2)), cube((0, -1.5, 8.25), (1, 1, 1.5))]
    return [bone("glob", None, []),
            bone("glob_core", "glob", core),
            bone("glob_crust", "glob", crust),
            bone("glob_drip", "glob", drip, pivot=(0, 0, 3.25))]


MATERIALS = {"glob": {"material": "slag", "finish": ["cracks"]}, "glob_core": {"material": "ember", "finish": ["hot"]},
             "glob_crust": {"material": "slag", "finish": ["cracks"]}, "glob_drip": {"material": "ember", "finish": []}}


def flight(length: float = 1.0, steps: int = 12) -> dict:
    """The crust rolls a turn a second; the core quivers twice and the drip stretches three times in that loop."""
    keys = []
    for i in range(steps + 1):
        u = i / steps
        quiver = 1.0 - 0.06 * math.sin(4 * math.pi * u)
        stretch = 1.0 + 0.25 * math.sin(6 * math.pi * u)
        keys.append(key(length * u, {"glob_crust": {"rotation": [0, 0, 360.0 * u]},
                                     "glob_core": {"scale": [quiver, quiver, 2.0 - quiver]},
                                     "glob_drip": {"scale": [1.0, 1.0, stretch],
                                                   "rotation": [5.0 * math.sin(2 * math.pi * u), 0, 0]}}))
    return {"length": length, "keys": keys}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
