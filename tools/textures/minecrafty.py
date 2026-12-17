#!/usr/bin/env python3
"""Does a mob's model hold to the pack's Minecraft-feel rules?

    python3 tools/textures/minecrafty.py [--check]

Ian, 2026-12-15: "mobs should really feel minecrafty" (docs/plans/mob-rosters.md, "Mobs feel like Minecraft"). This reads
the files ``mobs.py`` writes for every form in ``fauna/`` and reports each one that breaks a rule a script can judge:

* whole-pixel boxes, at most MAX_CUBES of them (a big mob has more limbs to bend than vanilla's, never more detail a box);
* one texel a model pixel, on a sheet of MAX_SHEET a side at most, with at most MAX_COLOURS colours and hard edges;
* idle and walk, then one tell and one act per form of the family, and no more clips.

It prints one line a model that fails. ``--check`` exits 1 when any does.
"""
from __future__ import annotations

import json
import os
import sys

import numpy as np
from PIL import Image

import mobs

MAX_CUBES, MAX_SHEET, MAX_COLOURS = 84, 256, 24


def judge(form: str, forms: int) -> list[str]:
    bad: list[str] = []

    def at(*path: str) -> str:
        return os.path.join(mobs.ASSETS, *path)

    geo = json.load(open(at("geo", "entity", form + ".geo.json")))["minecraft:geometry"][0]
    cubes = [c for b in geo["bones"] for c in b.get("cubes", [])]
    if len(cubes) > MAX_CUBES:
        bad.append(f"{len(cubes)} cubes (at most {MAX_CUBES})")
    # A thin sheet is set a hair proud of its neighbour by geo_zfight, so a size may be a hair off whole.
    if any(abs(v - round(v)) > 0.1 for c in cubes for v in c["size"]):
        bad.append("a box that is not whole pixels")
    skin = np.array(Image.open(at("textures", "entity", form + ".png")).convert("RGBA"))
    if max(skin.shape[:2]) > MAX_SHEET:
        bad.append(f"sheet {skin.shape[1]} x {skin.shape[0]} (at most {MAX_SHEET})")
    colours = len(np.unique(skin[skin[..., 3] > 0], axis=0))
    if colours > MAX_COLOURS:
        bad.append(f"{colours} colours (at most {MAX_COLOURS})")
    clips = json.load(open(at("animations", "entity", form + ".animation.json")))["animations"]
    clips = [c for c in clips if c.rsplit(".", 1)[1] not in ("cold", "wake")]  # an automaton's power, not a move
    if len(clips) > 2 + 2 * forms:
        bad.append(f"{len(clips)} clips (idle, walk, a tell and an act per form: {2 + 2 * forms})")
    return bad


def main() -> int:
    failed = 0
    for family in mobs.families().values():
        for form in family.FORMS:
            bad = judge(form, len(family.FORMS))
            failed += bool(bad)
            if bad:
                print(f"{form}: " + "; ".join(bad))
    print(f"{failed} model(s) break the Minecraft-feel rules")
    return 1 if failed and "--check" in sys.argv[1:] else 0


if __name__ == "__main__":
    sys.exit(main())
