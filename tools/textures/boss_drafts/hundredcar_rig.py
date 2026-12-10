#!/usr/bin/env python3
"""The Hundredcar's head and its car (docs/bosses/30-hundredcar.md § Model): ChatGPT's drafts
(``hundredcar_chatgpt.geo.json``, ``hundredcar_car_chatgpt.geo.json``, from ``hundredcar_raw.png`` and
``hundredcar_model_prompt.txt``) with the head's hull rebuilt, then their clips.

    python3 tools/textures/boss_drafts/hundredcar_rig.py

The car is kept as drawn. The head's crown, petals, maw, cutter, jaw, lens and vents are kept; rebuilt here:

- **The hull**: the draft's was a square box 48 across, so the head read as a crate and its crown sat inside the
  outline. Now an octagonal hull, stepped at its corners, narrowing to a rounded nose round the crown, so the drill
  reads as the front of a boring head. The safety band follows the octagon.
- **The crown's petals**: they lay flat inside the nose. Now they splay outward from the axis, as the concept's do, and
  stand out of the hull's outline, a toothed cone you can read from across a cavern.

Writes ``hundredcar.geo.json``, ``hundredcar_car.geo.json`` and ``hundredcar.materials.json`` (both paint from it),
then ``hundredcar_clips.py``'s choreography.
"""
from __future__ import annotations

import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))

from geo_rig import bone, write  # noqa: E402

SPLAY = -18.0  # degrees each petal tips out from the drill's axis


def box(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float) -> dict:
    lo = [round(min(a, b) * 2) / 2 for a, b in ((x0, x1), (y0, y1), (z0, z1))]
    hi = [round(max(a, b) * 2) / 2 for a, b in ((x0, x1), (y0, y1), (z0, z1))]
    return {"origin": lo, "size": [max(0.5, h - l) for l, h in zip(lo, hi)], "uv": [0, 0]}


def octagon(cy: float, half: float, cut: float, z0: float, z1: float) -> list[dict]:
    """A prism along z, its section an octagon ``half`` from the axis with corners stepped in by ``cut``."""
    return [box(-half, cy - half + cut, z0, half, cy + half - cut, z1),
            box(-half + cut, cy - half, z0, half - cut, cy + half, z1),
            box(-half + cut / 2, cy - half + cut / 2, z0, half - cut / 2, cy + half - cut / 2, z1)]


def hull() -> list[dict]:
    cy = 24.0
    cubes = octagon(cy, 24, 9, -14, 40)          # the body of the head
    cubes += octagon(cy, 21, 8, -20, -14)        # the nose, stepping in
    cubes += octagon(cy, 18, 7, -24, -20)        # its lip round the crown
    band = octagon(cy, 24.5, 9, 6, 12)           # the safety band, proud of the hull
    return [bone("head", "root", [0, 24, 8], cubes), bone("head_safety_band", "head", [0, 24, 9], band)]


REBUILT = {"head", "head_overlaps", "head_safety_band"}


def build() -> tuple[dict, dict, dict]:
    with open(os.path.join(HERE, "hundredcar_chatgpt.geo.json")) as f:
        head = json.load(f)
    with open(os.path.join(HERE, "hundredcar_car_chatgpt.geo.json")) as f:
        car = json.load(f)
    with open(os.path.join(HERE, "hundredcar_chatgpt.materials.json")) as f:
        materials = json.load(f)
    geo = head["minecraft:geometry"][0]
    kept = [b for b in geo["bones"] if b["name"] not in REBUILT]
    for b in kept:
        if b["name"].startswith("petal_") and not b["name"].endswith("_teeth"):
            z = (b.get("rotation") or [0, 0, 0])[2]
            b["rotation"] = [SPLAY, 0, z]
    bones = [kept[0]] + hull() + kept[1:]
    names = [b["name"] for b in bones]
    assert len(names) == len(set(names)), "a bone twice"
    for b in bones:
        assert b.get("parent") in (None, *names), (b["name"], b.get("parent"))
    geo["bones"] = bones
    materials.pop("head_overlaps", None)
    return head, car, materials


def main() -> None:
    head, car, materials = build()
    write(HERE, {"hundredcar.geo.json": head, "hundredcar_car.geo.json": car, "hundredcar.materials.json": materials})
    for name, g in (("hundredcar", head), ("hundredcar_car", car)):
        print(f"{name}: {sum(len(b.get('cubes', [])) for b in g['minecraft:geometry'][0]['bones'])} cubes")
    try:
        import hundredcar_clips
    except ImportError:
        return
    hundredcar_clips.main()


if __name__ == "__main__":
    main()
