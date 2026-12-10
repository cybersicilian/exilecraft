#!/usr/bin/env python3
"""The Crucible Wyrm's spat glob (``kiln_glob``): a gob of white-hot kiln glass from its throat, lobbed in its spit
(docs/bosses/17-crucible-wyrm.md § Attacks, #3104). Its own projectile, never a vanilla fireball (#2065).

    python3 tools/textures/boss_drafts/kiln_glob_rig.py

A molten core (ember, glowing) in a skin of cooling cinderbloom glass with a crust of slag on its trailing side, 6 px
across, drawn out a little behind as it flies; it tumbles slowly and its skin pulses, once a second. ``bosses.py``
paints it from the Wyrm's materials plus these.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "kiln_glob"


def model() -> list[dict]:
    core = [cube((0, 0, 0), (4.0, 4.0, 4.0))]
    skin = [cube((0, 0, 0.5), (6.0, 5.0, 6.0)), cube((0, 0, 3.5), (4.0, 4.0, 2.0)), cube((0, 0, 5.0), (2.0, 2.0, 1.5))]
    crust = [cube((1.0, -1.5, 2.5), (3.0, 2.0, 3.0)), cube((-1.5, 1.0, 3.0), (2.0, 2.0, 2.0))]
    return [bone("glob", None, []),
            bone("glob_tumble", "glob", []),
            bone("glob_core", "glob_tumble", core),
            bone("glob_skin", "glob_tumble", skin),
            bone("glob_crust", "glob_tumble", crust)]


MATERIALS = {"glob_core": {"material": "ember", "finish": ["glow", "hot"]},
             "glob_skin": {"material": "cinderbloom", "finish": ["clear", "gel"]},
             "glob_crust": {"material": "slag", "finish": ["chipped"]}}


def flight(length: float = 1.0) -> dict:
    return {"length": length, "keys": [
        key(length * i / 4, {"glob_tumble": {"rotation": [0, 0, 90.0 * i]},
                             "glob_skin": {"scale": [1.08, 0.94, 1.0] if i % 2 else [0.96, 1.04, 1.0]}})
        for i in range(5)]}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
