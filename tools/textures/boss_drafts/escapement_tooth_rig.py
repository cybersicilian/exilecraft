#!/usr/bin/env python3
"""The Escapement's thrown tooth (``escapement_tooth``): one of the twelve brass teeth off its escape wheel, rolled
out in its Tooth Fan and thrown up in its Tooth Rain (docs/bosses/16-escapement.md, #3103 § Attacks). Its own projectile,
never a vanilla stand-in (#2065).

    python3 tools/textures/boss_drafts/escapement_tooth_rig.py

A wheel tooth as the wheel wears it, 6 x 8 px with its lit tip, set on a short brass root it broke off at, and a disc
of the wheel's rim behind it so it reads as rolling: it flies upright and turns end over end about x, twice a second
(a rolling cog tooth, the tip flashing round). ``bosses.py`` paints it from the Escapement's materials plus these.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "escapement_tooth"


def model() -> list[dict]:
    tooth = [cube((0, 0, 0), (4.0, 6.0, 6.0)), cube((0, 4.0, -0.5), (4.0, 2.0, 4.0)),
             cube((0, 5.5, -1.5), (4.0, 1.0, 2.0))]
    tip = [cube((0, 5.75, -2.5), (4.5, 2.0, 3.0))]
    rim = [cube((0, -3.5, 0), (5.0, 2.0, 9.0)), cube((0, -3.0, 0), (5.5, 1.0, 10.0))]
    return [bone("tooth", None, []),
            bone("tooth_roll", "tooth", []),
            bone("tooth_body", "tooth_roll", tooth),
            bone("tooth_rim", "tooth_roll", rim),
            bone("tooth_tip", "tooth_roll", tip)]


MATERIALS = {"tooth_body": {"material": "brass", "finish": ["worn", "rivets"]},
             "tooth_rim": {"material": "bellbronze", "finish": ["ticks"]},
             "tooth_tip": {"material": "resonance", "finish": ["glow"]}}


def flight(length: float = 0.5) -> dict:
    return {"length": length, "keys": [key(length * i / 4, {"tooth_roll": {"rotation": [-90.0 * i, 0, 0]}})
                                       for i in range(5)]}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
