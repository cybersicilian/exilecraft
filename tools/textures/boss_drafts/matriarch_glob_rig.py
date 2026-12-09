#!/usr/bin/env python3
"""The Splinter Matriarch's glob (``matriarch_glob``), lobbed from her fangs or spinnerets: her own projectile, not
vanilla's slime ball and cobweb (Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles").

    python3 tools/textures/boss_drafts/matriarch_glob_rig.py

Two looks, the entity's look picking one (``MatriarchGlob``):

- ``look_0``, venom: a teardrop of sour green venom gel, round at the front and drawn out behind, with a fleck of
  Resonance (glowing) inside it. In flight it quivers.
- ``look_1``, web: a wad of her lilac silk, a knot wrapped round three ways, trailing two loose threads. In flight the
  wad rolls and the threads stream and sway behind it.

About 7 px across, its hitbox 0.4 of a block. ``bosses.py`` paints it from her materials plus these.
"""
from __future__ import annotations

import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube, ring, rod  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "matriarch_glob"


def venom() -> list[dict]:
    drop = [cube((0, 0, 0), (4.5, 4.5, 4.5)), cube((0, 0, 0), (6, 3.5, 3.5)), cube((0, 0, 0), (3.5, 6, 3.5)),
            cube((0, 0, -0.25), (3.5, 3.5, 6.5)),  # round all over, a little fuller at the front it leads with
            cube((0, 0.25, 3.75), (2.5, 2.5, 2.0)), cube((0, 0.5, 5.5), (1.5, 1.5, 2.0)),
            cube((0, 0.75, 7.0), (1.0, 1.0, 1.0))]  # drawn out behind into a tail
    return [bone("look_0", "glob", []),
            bone("venom_drop", "look_0", drop),
            bone("venom_fleck", "look_0", [cube((0.5, 0.5, 0.0), (2, 2, 2))], pivot=(0.5, 0.5, 0.0))]


def web() -> list[dict]:
    wraps = [bone(f"web_wrap_{i}", "web_ball", ring((0, 0, 0), 3.0, 1.0, 1.0, plane, 10, fill=1.1), rotation=tilt)
             for i, (plane, tilt) in enumerate((("xy", (20, 0, 0)), ("xz", (0, 0, 30)), ("yz", (0, 35, 0))))]
    threads = [rod((1.0, 0.5, 2.5), (2.0, -0.5, 8.0), 0.5), rod((-1.0, -0.5, 2.5), (-1.5, 1.0, 7.0), 0.5)]
    return [bone("look_1", "glob", []),
            bone("web_ball", "look_1", [cube((0, 0, 0), (4.5, 4.5, 4.5))]),
            *wraps,
            bone("web_threads", "look_1", threads, pivot=(0, 0, 2.5))]


def model() -> list[dict]:
    return [bone("glob", None, []), *venom(), *web()]


MATERIALS = {"venom_drop": {"material": "sulfuric_acid", "finish": ["gel"]},
             "venom_fleck": {"material": "resonance", "finish": ["glow"]},
             "web_ball": {"material": "nightlace", "finish": []},
             "web_threads": {"material": "nightlace", "finish": []}}


def flight(length: float = 1.2, steps: int = 12) -> dict:
    """Venom quivers three times a loop and its fleck drifts round; the web wad rolls a turn, its threads sway twice."""
    keys = []
    for i in range(steps + 1):
        u = i / steps
        quiver = 1.0 + 0.07 * math.sin(6 * math.pi * u)
        drift = [0.4 * math.cos(2 * math.pi * u), 0.4 * math.sin(2 * math.pi * u), 0.0]
        keys.append(key(length * u, {"venom_drop": {"scale": [quiver, 2.0 - quiver, 1.0 + 0.5 * (1.0 - quiver)]},
                                     "venom_fleck": {"position": drift},
                                     "web_ball": {"rotation": [0, 0, -360.0 * u]},
                                     "web_threads": {"rotation": [6.0 * math.sin(4 * math.pi * u),
                                                                  10.0 * math.sin(4 * math.pi * u + 1.0), 0]}}))
    return {"length": length, "keys": keys}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
