#!/usr/bin/env python3
"""The Crane Foreman's girder (``girder``): the steel beam its hook lifts off a stack in ``girder_drop``, swings over a
target and lets fall (docs/bosses/14-crane-foreman.md § Attacks, Girder Drop; #2101). Its own projectile (#2065); it
lies where it lands as rubble for 200 ticks and its stack is one girder lower (the entity's work).

    python3 tools/textures/boss_drafts/girder_rig.py && python3 tools/textures/bosses.py --only crane_foreman --model girder

A riveted steel I-beam four blocks long (64 px, along z), a block high and nearly a block across its flanges, its ends
dipped in the yard's chipped yellow enamel, a chrome lifting shackle on its top flange where the hook held it. It is
modelled lying flat round the origin: ``BossShotRenderer`` turns a shot's front along its flight, so the
``GirderShot`` keeps its pitch at 0 as it falls (yaw only, from the hook's swing) and the beam drops level, as a lifted
girder does. In flight it teeters and slews a little and its shackle swings; it sheds a little sand off its flanges
(the Foreman's set, ``boss_particles/crane_foreman.json``). Its culling bounds are 5 blocks.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_build import cube  # noqa: E402
from shot_rig import bone, key, write  # noqa: E402

MODEL = "girder"
P = "exile_frontier:crane_foreman/"
LENGTH = 64.0


def model() -> list[dict]:
    beam = [cube((0, 7, 0), (14, 2, LENGTH - 2)), cube((0, -7, 0), (14, 2, LENGTH - 2)),
            cube((0, 0, 0), (3, 12, LENGTH - 2))]
    # stiffener plates across the web every 12 px, and splice plates riveted over the flanges at the thirds
    beam += [cube((0, 0, z), (11, 12, 1)) for z in (-24, -12, 12, 24)]
    beam += [cube((0, 8.25, z), (12, 0.5, 6)) for z in (-10.5, 10.5)]
    ends = []
    for s in (-1, 1):
        z = s * (LENGTH / 2 - 1)
        ends += [cube((0, 7, z), (14, 2, 2)), cube((0, -7, z), (14, 2, 2)), cube((0, 0, z), (3, 12, 2))]
    shackle = [cube((0, 9.0, 0), (3, 1, 3)), cube((0, 11.0, -1.25), (1, 3, 0.5)), cube((0, 11.0, 1.25), (1, 3, 0.5)),
               cube((0, 12.75, 0), (1, 0.5, 3))]
    return [bone("girder", None, []),
            bone("girder_beam", "girder", beam),
            bone("girder_ends", "girder_beam", ends),
            bone("girder_shackle", "girder_beam", shackle, pivot=(0, 8, 0))]


MATERIALS = {"girder_beam": {"material": "steel", "finish": ["rivets", "worn"]},
             "girder_ends": {"material": "sunwort", "finish": ["chipped"]},
             "girder_shackle": {"material": "chrome"}}


def flight(length: float = 2.0) -> dict:
    teeter = (0.0, 4.0, 0.0, -4.0, 0.0)
    slew = (0.0, 2.0, 0.0, -2.0, 0.0)
    swing = (0.0, 18.0, 0.0, -18.0, 0.0)
    return {"length": length, "keys": [
        key(length * i / 4, {"girder_beam": {"rotation": [slew[i] * 0.5, slew[i], teeter[i]]},
                             "girder_shackle": {"rotation": [0, 0, -swing[i]]}}, "in_out")
        for i in range(5)]}


def effects() -> dict:
    return {"_doc": "What the girder's flight throws off each loop: sand shaken off its flanges (the Foreman's own).",
            "points": {"ends": {"girder_ends": [0, -8, 30]}, "front": {"girder_ends": [0, -8, -30]}},
            "clips": {"flight": [{"t": 0.0, "particle": P + "sand", "from": "ends", "count": 2, "spread": 0.3,
                                  "speed": 0.02},
                                 {"t": 1.0, "particle": P + "sand", "from": "front", "count": 2, "spread": 0.3,
                                  "speed": 0.02}]}}


if __name__ == "__main__":
    write(HERE, MODEL, model(), MATERIALS, flight(), effects=effects(), bounds=5)
