#!/usr/bin/env python3
"""The Dread Queen's models (docs/bosses/29-dread-queen.md § Model): ChatGPT's drafts (``dread_queen_chatgpt.geo.json``
and ``dread_rider_chatgpt.geo.json``, from ``dread_queen_raw.png`` and ``dread_queen_model_prompt.txt``) with what they
missed put right, then her clips.

    python3 tools/textures/boss_drafts/dread_queen_rig.py

Kept as drawn: the throne's shape, the queen's body, crown, staff and skull, and the rider whole. Put right here:

- **The throne's stone**: the draft painted it with molten cracks, so it glowed orange like a forge. Dread stone is
  cold: chipped and sooted, no glow.
- **Her gown**: the draft's soot cloth read black against the stone; the concept's gown is a deep court violet, so the
  gown, bodice and sleeves are court violet now and she stands out of her throne.
- **Her sword**: the draft's was a stub seven pixels long turned flat. Now a long blade she rests point-down on the
  dais, a crossguard, a wrapped grip in her right hand and a pommel above it, as in the concept.

Writes ``dread_queen.geo.json``, ``dread_rider.geo.json`` and ``dread_queen.materials.json`` (both models paint from
it), then ``dread_queen_clips.py``'s choreography.
"""
from __future__ import annotations

import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))

from geo_rig import bone, write  # noqa: E402


def box(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float) -> dict:
    lo = [round(min(a, b) * 2) / 2 for a, b in ((x0, x1), (y0, y1), (z0, z1))]
    hi = [round(max(a, b) * 2) / 2 for a, b in ((x0, x1), (y0, y1), (z0, z1))]
    return {"origin": lo, "size": [max(0.5, h - l) for l, h in zip(lo, hi)], "uv": [0, 0]}


def sword() -> list[dict]:
    """Point-down by her right hand (pivot x -7, y 24): blade to the floor, guard under the fist, pommel over it."""
    x, z = -7.0, 0.0
    blade = [box(x - 1, 2, z - 0.5, x + 1, 20, z + 0.5), box(x - 0.5, 0, z - 0.5, x + 0.5, 2, z + 0.5),  # blade, point
             box(x - 0.25, 4, z - 0.75, x + 0.25, 19, z - 0.5)]                                        # its fuller
    hilt = [box(x - 3.5, 20, z - 1, x + 3.5, 21.5, z + 1),          # the crossguard
            box(x - 0.75, 21.5, z - 0.75, x + 0.75, 28, z + 0.75),  # the grip, in her fist
            box(x - 1.25, 28, z - 1.25, x + 1.25, 30, z + 1.25)]    # the pommel
    return [bone("sword", "hand_r", [x, 24, z], hilt), bone("sword_blade", "sword", [x, 24, z], blade)]


STONE = {"material": "dread_stone", "finish": ["chipped", "soot"]}
VIOLET = {"material": "court_violet", "finish": ["seams", "soot"]}
GOWN = {"material": "court_violet", "finish": ["seams", "soot"], "cracks": "wound"}
MATERIALS = {
    "throne": STONE, "throne_arm_l": STONE, "throne_arm_r": STONE, "throne_spire_l": STONE, "throne_spire_r": STONE,
    "body": GOWN, "collar": {"material": "soot_cloth", "finish": ["seams"]},
    "gown": GOWN, "gown_mid": GOWN, "gown_hem": GOWN, "train": GOWN,
    "arm_l": VIOLET, "arm_r": VIOLET, "forearm_l": VIOLET, "forearm_r": VIOLET,
    "sword": {"material": "blackened_iron", "finish": ["chipped"]},
    "sword_blade": {"material": "steel", "finish": ["chipped"]},
}


def build() -> tuple[dict, dict, dict]:
    with open(os.path.join(HERE, "dread_queen_chatgpt.geo.json")) as f:
        queen = json.load(f)
    with open(os.path.join(HERE, "dread_rider_chatgpt.geo.json")) as f:
        rider = json.load(f)
    with open(os.path.join(HERE, "dread_queen_chatgpt.materials.json")) as f:
        materials = json.load(f)
    geo = queen["minecraft:geometry"][0]
    bones = [b for b in geo["bones"] if b["name"] not in ("sword", "sword_blade", "sword_fittings")] + sword()
    names = [b["name"] for b in bones]
    assert len(names) == len(set(names)), "a bone twice"
    for b in bones:
        assert b.get("parent") in (None, *names), (b["name"], b.get("parent"))
    geo["bones"] = bones
    materials.update(MATERIALS)
    return queen, rider, materials


def main() -> None:
    queen, rider, materials = build()
    write(HERE, {"dread_queen.geo.json": queen, "dread_rider.geo.json": rider, "dread_queen.materials.json": materials})
    for name, g in (("dread_queen", queen), ("dread_rider", rider)):
        print(f"{name}: {sum(len(b.get('cubes', [])) for b in g['minecraft:geometry'][0]['bones'])} cubes")
    try:
        import dread_queen_clips
    except ImportError:
        return
    dread_queen_clips.main()


if __name__ == "__main__":
    main()
