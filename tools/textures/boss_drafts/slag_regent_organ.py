#!/usr/bin/env python3
"""The Slag Regent's organ: the crown of five flue stacks behind its head speaks on every breath.

    python3 tools/textures/boss_drafts/slag_regent_organ.py [CHOREO]

Ian, 2026-12-03: "the slag regent's 'organ' at the back should be animated too" (too: its plates already breathe,
#2005). The stacks join the ``breathe`` loop in ``slag_regent.choreo.json`` (or CHOREO), the loop SlagRegentEntity
runs on a controller of its own and quickens as the shed nears, so the organ plays faster as the Regent strains. The
plates draw in over the first 1.2 s; on the exhale the breath leaves through the stacks in a run, from the short stack
on one side up to the tall centre one and down the other (``ORDER``), each speaking in turn: the stack stretches, its
cobalt rim lifts and flares, and its molten mouth wells up out of it. A choked stack's mouth is hidden
(SlagRegentGeoModel), so a choked stack only strains against its damper. Only scale and position are keyed, so the
stacks' springs (their sway, a rotation baked into every clip) still play under it.

It also keeps the ladle's hang out of the breathe loop: a loop's controller runs after the clips', so the hang baked
into it held the ladle still in every clip (the slag loop already kept it out for the same reason).

Run it, then bake (``python3 tools/textures/bosses.py --only slag_regent``). It is safe to run again: it rewrites the
tracks it owns.
"""
from __future__ import annotations

import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
CHOREO = os.path.join(HERE, "slag_regent.choreo.json")

# The run, the Regent's right to its left: short, tall, tallest, tall, short (model x -15, -9, 0, 9, 15).
ORDER = ["flue_3", "flue_1", "flue_centre", "flue_2", "flue_4"]
BREATH = 3.0  # the breathe loop's length (its plates' period)
START = 1.25  # the first stack speaks as the plates begin to settle (their inhale peaks at 1.2 s)
STEP = 0.15  # between one stack and the next
RISE = 0.18  # a stack's swell, eased out
FALL = 0.6  # back at rest by then, eased in and out
# Each bone's pose at the peak, in model pixels; its rest is scale 1, position 0.
PEAK = {
    "": {"scale": [1.08, 1.06, 1.08]},  # the stack stretches up from its foot
    "_rim": {"scale": [1.2, 1.0, 1.2], "position": [0, 1.0, 0]},  # the rim lifts off the mouth and flares
    "_lit": {"scale": [0.85, 3.0, 0.85]},  # the molten mouth wells up out of it in a tongue
}
NOTE = (" The breathe loop's flue stacks speak in a run on each exhale, written by slag_regent_organ.py; the ladle's"
        " hang stays out of the loops, whose controllers run after the clips'.")


def rest(peak: dict) -> dict:
    return {k: ([1, 1, 1] if k == "scale" else [0, 0, 0]) for k in peak}


def track(peak: dict, offset: float) -> dict:
    return {"period": BREATH, "offset": round(offset, 4), "keys": [
        {"t": 0, "pose": rest(peak)},
        {"t": RISE, "ease": "out", "pose": peak},
        {"t": FALL, "ease": "in_out", "pose": rest(peak)},
        {"t": BREATH, "ease": "in_out", "pose": rest(peak)}]}


def organ(doc: dict) -> None:
    tracks = doc["clips"]["breathe"]["tracks"]
    for i, flue in enumerate(ORDER):
        for suffix, peak in PEAK.items():
            tracks[flue + suffix] = track(peak, START + i * STEP)
    except_ = doc["hangs"]["ladle"].setdefault("except", [])
    if "breathe" not in except_:
        except_.append("breathe")
    if NOTE not in doc["_doc"]:
        doc["_doc"] += NOTE


def main() -> None:
    path = sys.argv[1] if len(sys.argv) > 1 else CHOREO
    with open(path) as f:
        doc = json.load(f)
    organ(doc)
    with open(path, "w") as f:
        f.write(json.dumps(doc, indent=1) + "\n")
    print("wrote", path)


if __name__ == "__main__":
    main()
