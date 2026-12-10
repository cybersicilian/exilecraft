#!/usr/bin/env python3
"""The Iron Harrier's bomb (``harrier_bomb``): a finned cast-iron bomb, six of them dropped from its bay ten ticks
apart in ``bomb_run`` (twelve in the carpet), each bursting in its own flak where it lands
(docs/bosses/15-iron-harrier.md § Attacks, Bomb Run; #2101). Its own projectile (#2065); the burst is the entity's
(the Harrier's ``flak`` particle).

    python3 tools/textures/boss_drafts/harrier_bomb_rig.py && python3 tools/textures/bosses.py --only iron_harrier --model harrier_bomb

A riveted, sooty cast-iron body, 4 px across and 10 long, a brass band and fuse cap at its nose (-z, toward the
ground as it falls: ``BossShotRenderer`` turns its front along its flight), a cone and four brass fins at its tail
and, ahead of the fuse, the steel arming vane that spins it live as it drops. In flight it rolls slowly on its fins,
the vane whirling, and trails the Harrier's bomb smoke (``boss_particles/iron_harrier.json``).
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "harrier_bomb"
P = "exile_frontier:iron_harrier/"


def model() -> list[dict]:
    body = [cube((0, 0, 0), (4, 4, 6)), cube((0, 0, 0), (3, 5, 5)), cube((0, 0, 0), (5, 3, 5)),
            cube((0, 0, -3.75), (3, 3, 1.5)), cube((0, 0, 3.75), (3, 3, 1.5)), cube((0, 0, 5.0), (2, 2, 1))]
    brass = [cube((0, 0, -2.0), (4.5, 4.5, 0.75)), cube((0, 0, -4.75), (2, 2, 0.5)),
             cube((0, 2.25, 5.25), (0.5, 2.5, 2.5)), cube((0, -2.25, 5.25), (0.5, 2.5, 2.5)),
             cube((2.25, 0, 5.25), (2.5, 0.5, 2.5)), cube((-2.25, 0, 5.25), (2.5, 0.5, 2.5))]
    vane = [cube((0, 0, -5.25), (0.5, 0.5, 0.5)), cube((0, 0, -5.75), (3, 0.5, 0.5)), cube((0, 0, -5.75), (0.5, 3, 0.5))]
    return [bone("bomb", None, []),
            bone("bomb_roll", "bomb", []),
            bone("bomb_body", "bomb_roll", body),
            bone("bomb_fins", "bomb_roll", brass),
            bone("bomb_vane", "bomb_roll", vane, pivot=(0, 0, -5.5))]


MATERIALS = {"bomb_body": {"material": "cast_iron", "finish": ["rivets", "soot"]},
             "bomb_fins": {"material": "brass", "finish": ["worn"]},
             "bomb_vane": {"material": "steel", "finish": ["worn"]}}


def flight(length: float = 1.0, steps: int = 16) -> dict:
    """One slow roll of the body a second, the vane five turns, keyed every sixteenth so no step passes 180 degrees."""
    return {"length": length, "keys": [
        key(length * i / steps, {"bomb_roll": {"rotation": [0, 0, 360.0 * i / steps]},
                                 "bomb_vane": {"rotation": [0, 0, 5 * 360.0 * i / steps]}})
        for i in range(steps + 1)]}


def effects() -> dict:
    return {"_doc": "What the harrier bomb's flight throws off each loop: the Harrier's bomb smoke off its tail.",
            "points": {"tail": {"bomb": [0, 0, 6]}},
            "clips": {"flight": [{"t": [0.0, 0.75], "every": 0.25, "particle": P + "smoke", "from": "tail",
                                  "count": 1, "spread": 0.05, "speed": 0.01}]}}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight(), effects=effects())
