#!/usr/bin/env python3
"""The Dread Lich's Cold Skull (``cold_skull``; docs/bosses/28-dread-lich.md § Attacks): his own projectile (Ian,
2026-12-03: "every boss that fires projectiles needs its own projectiles").

    python3 tools/textures/boss_drafts/cold_skull_rig.py

A small skull of old bone, 6 px across, its sockets lit with his grave fire and a tongue of that fire streaming back
from the crown. It flies face first and slowly, homing; its jaw chatters and the flame licks as it goes, so it reads
as a thing that can be swatted out of the air. Its hitbox is half a block. ``bosses.py`` paints it from the Lich's
materials plus these.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "cold_skull"


def model() -> list[dict]:
    cranium = [cube((0, 1, 0), (6, 5, 6)), cube((0, 3.75, 0.5), (5, 0.5, 5)),     # the dome
               cube((0, -1.75, -1.5), (4, 1.5, 3))]                               # the upper teeth
    sockets = [cube((-1.5, 1, -3.1), (1.5, 1.5, 0.5)), cube((1.5, 1, -3.1), (1.5, 1.5, 0.5)),
               cube((0, -0.6, -3.1), (1, 1, 0.5))]
    jaw = [cube((0, -3, -1.0), (4, 1, 3.5))]
    fire = [cube((0, 2, 4), (3, 3, 3)), cube((0, 2.5, 6.5), (2, 2, 3)), cube((0, 3, 8.5), (1, 1, 2))]
    return [bone("skull", None, []),
            bone("skull_bob", "skull", []),
            bone("skull_cranium", "skull_bob", cranium),
            bone("skull_sockets", "skull_cranium", sockets),
            bone("skull_jaw", "skull_bob", jaw, pivot=(0, -2.5, 1.0)),
            bone("skull_fire", "skull_bob", fire, pivot=(0, 2, 3))]


MATERIALS = {"skull_cranium": {"material": "bone", "finish": ["chipped"]},
             "skull_jaw": {"material": "bone", "finish": ["chipped"]},
             "skull_sockets": {"material": "grave_flame", "finish": ["glow"]},
             "skull_fire": {"material": "grave_flame", "finish": ["glow"]}}


def flight(length: float = 0.8) -> dict:
    return {"length": length, "keys": [
        key(0.0, {"skull_jaw": {"rotation": [0, 0, 0]}, "skull_fire": {"rotation": [0, -8, 0]},
                  "skull_bob": {"position": [0, 0, 0]}}),
        key(length * 0.25, {"skull_jaw": {"rotation": [18, 0, 0]}, "skull_fire": {"rotation": [6, 0, 0]},
                            "skull_bob": {"position": [0, 0.5, 0]}}, "in_out"),
        key(length * 0.5, {"skull_jaw": {"rotation": [0, 0, 0]}, "skull_fire": {"rotation": [0, 8, 0]},
                           "skull_bob": {"position": [0, 0, 0]}}, "in_out"),
        key(length * 0.75, {"skull_jaw": {"rotation": [18, 0, 0]}, "skull_fire": {"rotation": [-6, 0, 0]},
                            "skull_bob": {"position": [0, -0.5, 0]}}, "in_out"),
        key(length, {"skull_jaw": {"rotation": [0, 0, 0]}, "skull_fire": {"rotation": [0, -8, 0]},
                     "skull_bob": {"position": [0, 0, 0]}}, "in_out")]}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight())
