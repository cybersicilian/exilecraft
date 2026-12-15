#!/usr/bin/env python3
"""Does a wild mob's stand-in model hold to the pack's Minecraft-feel rules?

    python3 tools/textures/minecrafty.py [--check]

Ian, 2026-12-15: "mobs should really feel minecrafty" (docs/plans/mob-rosters.md § "Mobs feel like Minecraft").
This reads the models, clips and skins that wild_fauna.py and landfall_fauna.py write and reports each one that breaks
a rule a script can judge:

* at most 16 cubes a model, whole-pixel sizes (a centred odd box may sit on a half pixel), no tilted cubes in the rest pose;
* a skin sheet of 64 x 64 at most, with at most 24 colours (flat, hard-edged, no gradients);
* idle and walk, then one tell and one act per form that shares the model, and no more clips.

It prints one line a model. ``--check`` exits 1 when any model breaks a rule.
"""
from __future__ import annotations

import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wild_fauna as wf  # noqa: E402
import landfall_fauna as lf  # noqa: E402

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
ASSETS = os.path.join(ROOT, "mods", "exile-frontier", "src", "main", "resources", "assets", "exile_frontier")
MAX_CUBES, MAX_SHEET, MAX_COLOURS = 16, 64, 24


def whole(v: float) -> bool:
    return float(v) == int(v)


def colours(path: str) -> int | None:
    try:
        from PIL import Image
    except ImportError:
        return None
    with Image.open(path) as im:
        got = im.convert("RGBA").getcolors(maxcolors=4096)
    return None if got is None else sum(1 for _, c in got if c[3])


def judge(model: str, forms: list[str]) -> list[str]:
    bad: list[str] = []
    geo = json.load(open(os.path.join(ASSETS, "geo", "entity", model + ".geo.json")))["minecraft:geometry"][0]
    cubes = [c for b in geo["bones"] for c in b.get("cubes", [])]
    if len(cubes) > MAX_CUBES:
        bad.append(f"{len(cubes)} cubes (at most {MAX_CUBES})")
    # An odd-width box centred on the body sits on a half pixel, as vanilla's do; sizes are always whole.
    if any(not whole(v) for c in cubes for v in c["size"]) or any(not whole(2 * v) for c in cubes for v in c["origin"]):
        bad.append("a cube off the pixel grid")
    if any(c.get("rotation") for c in cubes) or any(any(b.get("rotation", [])) for b in geo["bones"]):
        bad.append("a tilted cube or bone in the rest pose")
    desc = geo["description"]
    if max(desc["texture_width"], desc["texture_height"]) > MAX_SHEET:
        bad.append(f"sheet {desc['texture_width']} x {desc['texture_height']} (at most {MAX_SHEET})")
    clips = json.load(open(os.path.join(ASSETS, "animations", "entity", model + ".animation.json")))["animations"]
    allowed = 2 + 2 * len(forms)
    if len(clips) > allowed:
        bad.append(f"{len(clips)} clips (idle, walk, a tell and an act per form: {allowed})")
    for form in forms:
        n = colours(os.path.join(ASSETS, "textures", "entity", form + ".png"))
        if n is not None and n > MAX_COLOURS:
            bad.append(f"{form}'s skin has {n} colours (at most {MAX_COLOURS})")
    return bad


def main() -> int:
    failed = 0
    for mod in (wf, lf):
        by_model: dict[str, list[str]] = {}
        for form, skin in mod.SKINS.items():
            by_model.setdefault(skin[0], []).append(form)
        for model in mod.MODELS:
            bad = judge(model, by_model.get(model, []))
            failed += bool(bad)
            print(f"{model}: " + ("; ".join(bad) if bad else "ok"))
    if failed:
        print(f"{failed} model(s) break the Minecraft-feel rules")
    return 1 if failed and "--check" in sys.argv[1:] else 0


if __name__ == "__main__":
    sys.exit(main())
