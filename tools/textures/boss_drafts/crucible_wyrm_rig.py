#!/usr/bin/env python3
"""Fit the Crucible Wyrm's ChatGPT draft to the pipeline (docs/bosses/17-crucible-wyrm.md § Model, #3104).

    python3 tools/textures/boss_drafts/crucible_wyrm_build.py   # ChatGPT's generator: the draft as drawn
    python3 tools/textures/boss_drafts/crucible_wyrm_rig.py     # this: fit it, in place (safe to run again)

The draft (``crucible_wyrm_model_prompt.txt`` from the concept sheet ``crucible_wyrm_raw.png``: a crucible head with
a pouring lip, eighteen glass beads on iron collars, a glass fluke) is kept as drawn: one model whose beads chain from
``bead_01`` back, so a turn of one bead carries every bead behind it (a spine, as ``geo_spine`` builds them). The plan
draws each bead at its own part entity; slice 1 keeps the one chained model and its hitboxes on the bead bones. A
``"same"`` twin's materials entry carries its source's look as well, since the crack map reads every bone's material.
"""
from __future__ import annotations

import re

from gleam_consort_rig import fit_materials, load, save

MODEL = "crucible_wyrm"
# The draft calls each bead's short iron sleeve to the next bead its "neck"; it is a link in the chain, not a neck (the
# head has the one neck), and the parts audits read "neck" as a major limb wanting a zone. Renamed to "link".
LINK = re.compile(r"^(bead_\d\d)_neck$")


def relink(name: str) -> str:
    return LINK.sub(r"\1_link", name)


def main() -> None:
    geo = load(MODEL + ".geo.json")
    for b in geo["minecraft:geometry"][0]["bones"]:
        b["name"] = relink(b["name"])
        if b.get("parent"):
            b["parent"] = relink(b["parent"])
    save(MODEL + ".geo.json", geo)
    materials = {relink(k): ({**v, "same": relink(v["same"])} if isinstance(v, dict) and "same" in v else v)
                 for k, v in load(MODEL + ".materials.json").items()}
    materials = fit_materials(materials)
    save(MODEL + ".materials.json", materials)
    print(f"{MODEL}: {sum('same' in s for s in materials.values())} twins carry their looks")


if __name__ == "__main__":
    main()
