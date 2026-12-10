#!/usr/bin/env python3
"""Fit the Escapement's ChatGPT draft to the pipeline (docs/bosses/16-escapement.md, #3103 § Model).

    python3 tools/textures/boss_drafts/escapement_build.py   # ChatGPT's generator: the draft as drawn
    python3 tools/textures/boss_drafts/escapement_rig.py     # this: fit it, in place (safe to run again)
    python3 tools/textures/boss_drafts/escapement_moves.py   # its clips and effects

The draft (``escapement_model_prompt.txt`` from the concept sheet ``escapement_raw.png``: a walking longcase clock,
its escape wheel on its back, anchor hands tipped with garnet pallets) is kept as drawn. A ``"same"`` twin's materials
entry carries its source's look as well, since the crack map reads every bone's own material.
"""
from __future__ import annotations

from gleam_consort_rig import fit_materials, load, save

MODEL = "escapement"


def main() -> None:
    materials = fit_materials(load(MODEL + ".materials.json"))
    save(MODEL + ".materials.json", materials)
    print(f"{MODEL}: {sum('same' in s for s in materials.values())} twins carry their looks")


if __name__ == "__main__":
    main()
