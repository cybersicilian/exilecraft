#!/usr/bin/env python3
"""Fit the Gleam Consort's ChatGPT draft to the pipeline (docs/bosses/12-gleam-consort.md § Model).

    python3 tools/textures/boss_drafts/gleam_consort_build.py   # ChatGPT's generator: the draft as drawn
    python3 tools/textures/boss_drafts/gleam_consort_rig.py     # this: fit it, in place
    python3 tools/textures/boss_drafts/gleam_consort_moves.py   # its clips and effects

The draft (``gleam_consort_model_prompt.txt`` from the concept sheet ``gleam_consort_raw.png``) is kept as drawn. This
fits it, in place, and is safe to run again:

- a ``"same"`` twin's materials entry carries its source's look as well (the crack map reads every bone's material);
- the gel wears ``ender_gel``, the plan's own violet (#2A1A4A to #5B3A8C), not the Act 9 engines' near-black
  ``void_violet``, so it reads as lit jelly over the End's dark;
- the crown is raised: the draft's spikes were 10 px stepped pyramids that read as studs from below. The centre spike
  is now a faceted crystal 21 px tall with two side crystals leaning off it, the corner ones 11 px, as the concept
  sheet draws them, so the crown is the silhouette's peak and the centre spike (a breakable zone) reads as a part.
"""
from __future__ import annotations

import json
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
MODEL = "gleam_consort"


def load(name: str) -> dict:
    with open(os.path.join(HERE, name)) as f:
        return json.load(f)


def save(name: str, data: dict) -> None:
    with open(os.path.join(HERE, name), "w") as f:
        json.dump(data, f, indent=1)
        f.write("\n")


def fit_materials(materials: dict) -> dict:
    """Every ``same`` twin wears its source's look as well, so tools that read a bone's material find one."""
    out = {}
    for bone, spec in materials.items():
        if isinstance(spec, dict) and "same" in spec and "material" not in spec:
            src = materials[spec["same"]]
            while "material" not in src and "same" in src:  # a twin of a twin: follow the chain to a look
                src = materials[src["same"]]
            spec = {**{k: v for k, v in src.items() if k != "same"}, "same": spec["same"]}
        out[bone] = spec
    return out


GEL_BONES = ("gel", "gel_rind", "gel_bubbles", "drip_1", "drip_2", "drip_3", "drip_4")
GLEAMLET_GEL = ("gleamlet_gel", "gleamlet_rind")
FOOT = 91.0  # the spikes stand on the top plates' raised panels


def spike_c() -> list[dict]:
    """The crown's centre crystal: a square shaft turned 45 degrees (a diamond from the front), stepped to a point, with
    two smaller crystals leaning off it."""
    turned = (0.0, 45.0, 0.0)
    return [cube((0, FOOT + 2.5, 0), (8, 5, 8)),  # its foot, square on the socket
            cube((0, FOOT + 9.0, 0), (6.5, 9, 6.5), turned),
            cube((0, FOOT + 15.5, 0), (4.5, 4, 4.5), turned),
            cube((0, FOOT + 19.0, 0), (2.5, 3, 2.5), turned),
            cube((0, FOOT + 21.0, 0), (1, 1.5, 1), turned),
            cube((3.5, FOOT + 6.5, -1.0), (3, 7, 3), (0.0, 30.0, -22.0)),  # side crystals, leaning out
            cube((4.75, FOOT + 10.5, -1.5), (1.5, 2.5, 1.5), (0.0, 30.0, -22.0)),
            cube((-3.0, FOOT + 5.0, 2.0), (2.5, 5, 2.5), (0.0, -20.0, 20.0))]


def spike_corner(x: float, z: float) -> list[dict]:
    turned = (0.0, 45.0, 0.0)
    return [cube((x, FOOT + 2.0, z), (4, 4, 4)),
            cube((x, FOOT + 5.5, z), (3, 3, 3), turned),
            cube((x, FOOT + 8.5, z), (2, 3, 2), turned),
            cube((x, FOOT + 10.5, z), (1, 1, 1), turned)]


def fit_geometry(geo: dict) -> None:
    bones = {b["name"]: b for b in geo["bones"]}
    bones["spike_c"]["cubes"] = spike_c()
    for name, (x, z) in {"spike_ne": (22, -22), "spike_nw": (-22, -22), "spike_se": (22, 22),
                         "spike_sw": (-22, 22)}.items():
        bones[name]["cubes"] = spike_corner(x, z)


def main() -> None:
    materials = fit_materials(load(MODEL + ".materials.json"))
    for bone in GEL_BONES + GLEAMLET_GEL:
        if bone in materials:
            materials[bone]["material"] = "ender_gel"
    save(MODEL + ".materials.json", materials)
    source = load(MODEL + ".geo.json")
    fit_geometry(source["minecraft:geometry"][0])
    save(MODEL + ".geo.json", source)
    print(f"{MODEL}: {sum('same' in s for s in materials.values())} twins carry their looks; gel in ender_gel; crown raised")


if __name__ == "__main__":
    main()
