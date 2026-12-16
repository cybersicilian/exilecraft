#!/usr/bin/env python3
"""Fit the Arc Tyrant's ChatGPT draft to the pipeline (docs/bosses/18-arc-tyrant.md § Model, #3105).

    python3 tools/textures/boss_drafts/arc_tyrant_build.py   # ChatGPT's generator: the draft as drawn
    python3 tools/textures/boss_drafts/arc_tyrant_rig.py     # this: fit it, in place (safe to run again)

The draft (``arc_tyrant_model_prompt.txt`` from the concept sheet ``arc_tyrant_raw.png``: a copper coil-chested
tyrant on a lightning tail, porcelain insulators at every joint, prong claws with glowing tips, a crown of eight lamps)
is kept as drawn. A ``"same"`` twin's materials entry carries its source's look as well, since the crack map reads
every bone's own material.
"""
from __future__ import annotations

from gleam_consort_rig import fit_materials, load, save
from geo_hands import split  # noqa: E402  (gleam_consort_rig puts tools/textures on the path)

MODEL = "arc_tyrant"


# The draft hangs the body from the tail's tip (root > tail_3 > tail_2 > tail_1 > skirt > chest), so bending a tail
# segment swung the whole tyrant about the perch and breaking one would have hidden all of it. The body is the rig's
# root instead: the skirt hangs from the root, and the tail hangs down from the skirt, each segment pivoting at its top
# (where it meets the one above). The pivots stay where they are on the model; only the joints' order turns over.
TAIL_TOPS = {"tail_1": ("skirt", 58.0), "tail_2": ("tail_1", 38.0), "tail_3": ("tail_2", 18.0)}


def fit_geometry(geo: dict) -> int:
    bones = {b["name"]: b for b in geo["minecraft:geometry"][0]["bones"]}
    bones["skirt"]["parent"] = "root"
    for name, (parent, top) in TAIL_TOPS.items():
        bones[name]["parent"] = parent
        bones[name]["pivot"] = [0, top, 0]
    # a parent before its children, as GeckoLib and the tools read them
    order, seen = [], set()

    def visit(name: str) -> None:
        if name in seen:
            return
        parent = bones[name].get("parent")
        if parent:
            visit(parent)
        seen.add(name)
        order.append(bones[name])

    for name in list(bones):
        visit(name)
    geo["minecraft:geometry"][0]["bones"] = order
    return len(TAIL_TOPS) + 1


HOOK = 16.0  # degrees each prong's outer half leans in at rest, so the pair reads as a claw and not a fork


def hook_prongs(geo: dict, materials: dict) -> int:
    """Give every prong a knuckle half way down, its outer half and glowing tip on a joint of their own
    (``*_hook_*``) that the clips flex against the spread (Ian, 2026-12-16: hand joints on every boss)."""
    bones = geo["minecraft:geometry"][0]["bones"]
    made = 0
    for side, sign in (("left", 1), ("right", -1)):
        for label, inward in (("a", -1), ("b", 1)):
            prong, hook, tip = (f"{side}_{part}_{label}" for part in ("prong", "hook", "tip"))
            if any(b["name"] == hook for b in bones):
                continue
            split(bones, materials, prong, 0.5, hook)
            by = {b["name"]: b for b in bones}
            by[hook]["rotation"] = [0, 0, HOOK * inward * sign]
            by[tip]["parent"] = hook
            look = materials.get(hook)
            if look and "same" in look:
                look["same"] = look["same"].replace("_prong_", "_hook_")
            made += 1
    return made


def main() -> None:
    materials = fit_materials(load(MODEL + ".materials.json"))
    geo = load(MODEL + ".geo.json")
    moved = fit_geometry(geo)
    hook_prongs(geo, materials)
    save(MODEL + ".materials.json", materials)
    save(MODEL + ".geo.json", geo)
    print(f"{MODEL}: {sum('same' in s for s in materials.values())} twins carry their looks; {moved} joints re-hung "
          "from the body")


if __name__ == "__main__":
    main()
