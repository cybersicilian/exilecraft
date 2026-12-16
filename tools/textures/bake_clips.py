"""Re-bake only some clips of one boss model and splice them into its shipped ``.animation.json``.

    python3 tools/textures/bake_clips.py BOSS MODEL [CLIP ...] [--check]

``bosses.py --only BOSS`` repaints the skins and re-bakes every clip, which takes most of an hour on a loaded machine.
This runs the same clip steps as ``bosses.outputs()`` (stumps, paint for the UVs, separate, bake, effects, unclip, hands
and unclip again)
for the clips whose choreography differs from HEAD's, plus any named, and leaves every other clip in the shipped file
byte for byte.
``--check`` re-bakes them and reports which differ from the shipped file instead of writing it. Skins, glowmasks and
crack maps are not touched: run ``bosses.py`` when the model or its materials change.
"""
from __future__ import annotations

import copy
import json
import os
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, HERE)

from anim_thin import thin_clips  # noqa: E402
from geo_toes import flexed, hinge  # noqa: E402
from boss_hands import POSED_FIRST, posed as hands_posed  # noqa: E402
from bosses import (ASSETS, CRACKS, DRAFTS, LIMB, PINS, UNCLIP_SKIP, bake, bake_effects, bodiless, paint,  # noqa: E402
                    separate, still, stumps, text, unclip)


def head_clips(path: str) -> dict:
    rel = os.path.relpath(path, REPO)
    shown = subprocess.run(["git", "-C", REPO, "show", f"HEAD:{rel}"], capture_output=True, text=True)
    return json.loads(shown.stdout).get("clips", {}) if shown.returncode == 0 else {}


def main(argv: list[str]) -> int:
    check = "--check" in argv
    args = [a for a in argv if a != "--check"]
    if len(args) < 2:
        print(__doc__)
        return 2
    boss, model, named = args[0], args[1], set(args[2:])
    with open(os.path.join(DRAFTS, boss + ".materials.json")) as f:
        materials = json.load(f)
    own = os.path.join(DRAFTS, model + ".materials.json")
    if model != boss and os.path.exists(own):
        with open(own) as f:
            materials = {**materials, **json.load(f)}
    with open(os.path.join(DRAFTS, model + ".geo.json")) as f:
        geo = json.load(f)["minecraft:geometry"][0]
    choreo_path = os.path.join(DRAFTS, model + ".choreo.json")
    with open(choreo_path) as f:
        choreo = json.load(f)
    old = head_clips(choreo_path)
    wanted = {n for n, c in choreo["clips"].items() if old.get(n) != c} | named
    if not wanted:
        print("no clip differs from HEAD; name the clips to re-bake")
        return 0
    hinge(geo, materials, model)
    if model in CRACKS:
        stumps(geo, materials, [z for z in CRACKS[model]["zones"] if LIMB.search(z)])
    paint(geo, materials, 2, 256, {})  # lays out the UVs the unclip pass reads; the sheets are not written
    separate(geo)
    sub = copy.deepcopy(choreo)
    sub["clips"] = {n: c for n, c in choreo["clips"].items() if n in wanted}
    clips = bake(sub, geo)
    effects_path = os.path.join(DRAFTS, model + ".effects.json")
    if os.path.exists(effects_path):
        with open(effects_path) as f:
            effects = json.load(f)
        effects["clips"] = {n: e for n, e in effects.get("clips", {}).items() if n in wanted}
        clips = bake_effects(clips, effects, model, {b["name"] for b in geo["bones"]},
                             {n: c["bpm"] for n, c in sub["clips"].items() if "bpm" in c})
    if model not in POSED_FIRST:
        clips, turned = unclip(geo, clips, still(geo, materials, bodiless(model)), UNCLIP_SKIP.get(model, set()),
                               pins=PINS.get(model))
        for clip, frames in turned.items():
            print(f"{model} {clip}: {frames} frames turned clear of itself", file=sys.stderr)
    clips = hands_posed(model, geo, clips, still(geo, materials, bodiless(model)), UNCLIP_SKIP.get(model, set()),
                        PINS.get(model))
    clips = flexed(geo, clips, model)
    clips = thin_clips(clips)  # as bosses.py ships them (#2725)
    shipped_path = os.path.join(ASSETS, "animations", "entity", model + ".animation.json")
    with open(shipped_path) as f:
        shipped = json.load(f)
    print("re-baking", sorted(wanted))
    if check:
        differ = [n for n, c in clips.items() if shipped["animations"].get(n) != c]
        print("differ from the shipped file:", differ or "none")
        return 0
    shipped["animations"].update(clips)
    with open(shipped_path, "w") as f:
        f.write(text(shipped))
    print(f"wrote {shipped_path}: {len(clips)} clips")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
