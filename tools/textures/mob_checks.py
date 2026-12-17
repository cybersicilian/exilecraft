#!/usr/bin/env python3
"""Pose every mob through every clip and say where a limb goes into the body or through the floor.

    python3 tools/textures/mob_checks.py [--only FAMILY ...] [--tol PX]

The mobs' half of ``boss_checks.py``, over what ``mobs.py`` builds and with the same rule (``boss_checks.collisions``): a
pair of bones is named when a clip pushes it more than ``tol`` model pixels deeper than it stands at rest, joints aside.
A clip that takes a mob that stands more than two pixels through the ground is named too, unless it is meant to
(``UNDER``). Exits 1 when anything is found.
"""
from __future__ import annotations

import argparse
import sys

import numpy as np

import mobs
from boss_checks import collisions
from fauna.kit import Mob
from geo_preview import extent

# Clips that come up out of the ground, dig in it, fall flat on it, tumble, or play in the air.
UNDER = {("tide_scuttler", "heave"), ("wight", "wake"), ("wight", "fall"), ("wight", "rise"), ("mare_lurker", "tremble"),
         ("mare_lurker", "burst"), ("hookburr", "walk"), ("clinker", "cling"), ("regolith_skipper", "leap"), ("wall_skink", "spring"), ("rootling", "dig")}


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--only", action="append", default=[])
    ap.add_argument("--tol", type=float, default=2.0)
    args = ap.parse_args()
    mobs.ONLY[:] = args.only
    found = 0
    for name, family in mobs.families().items():
        if family.CLIPS is None:
            continue
        for form in family.FORMS:
            m = Mob()
            family.build(m, form)
            bones, _ = m.done()
            geo = {"bones": bones}
            have = {b["name"] for b in bones}
            hide = {b for b in have if "_stump" in b}
            clips = {k: {**c, "bones": {b: v for b, v in c["bones"].items() if b in have}} for k, c in family.CLIPS.items()}
            for clip, a, b, deep, at, _ in collisions(geo, clips, hide, args.tol, 0.6, 0.1):
                print(f"{form} {clip}: {a} x {b} {deep:.1f} px too deep at {at:.1f}s")
                found += 1
            floor = extent(geo, {}, hide)[0]
            for k, clip in clips.items():
                if (name, k) in UNDER or floor > 1:
                    continue
                length = clip.get("animation_length", 0)
                low, at = min((extent(geo, {b: {c: v for c, v in p.items() if c != "scale"} for b, p in mobs.posed(clip, t).items()}, hide)[0], t)
                              for t in np.arange(0, length + 1e-6, max(length / 12, 0.05)))
                if low < floor - 2:
                    print(f"{form} {k}: {floor - low:.1f} px into the ground at {at:.1f}s")
                    found += 1
    print(f"{found} found")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
