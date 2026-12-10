#!/usr/bin/env python3
"""Anu's model (docs/bosses/27-anu.md § Model): ChatGPT's draft (``anu_chatgpt.geo.json``, from ``anu_raw.png`` and
``anu_model_prompt.txt``) with the parts it stepped badly rebuilt, then his clips and effects.

    python3 tools/textures/boss_drafts/anu_rig.py

The draft's beam, chains, pans, heart, feather, shroud, lappets and hands are kept as drawn. Rebuilt here:

- **The body**: the draft's was a wrapped column as wide as the shoulders, so the arms read as part of it. Now a
  narrow ribcage (18 wide at the shoulders, 12 at the waist) in stepped linen bands, a torn rent over the chest where
  four bone ribs show over a dark hollow, and slipped strips hanging loose; the arms hang clear of it.
- **The arms**: thin, wound in stepped bands with a loose strip each, so they read as a mummy's from across the hall.
- **The head**: raised clear of the beam (it ran through his jaw), a piglin's mask with a real snout, brow, cheek
  plates and nostrils, tusks that curve up past the snout, and the mummified face fitted inside the mask (the draft's
  stood out round it), so it shows only once the mask breaks.
- **The fingers**: each finger and thumb gets a tip joint (``geo_hands.split``), so his hands close, cup and splay
  (``boss_hands.ANU``).
- **The sun disc**: the draft stacked relief into a gold bun; now a flat stepped disc two pixels deep, a darker rim
  standing proud on both faces, and a raised boss.

Writes ``anu.geo.json`` and ``anu.materials.json``, then ``anu_clips.py``'s choreography and effects.
"""
from __future__ import annotations

import copy
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))

from geo_hands import split  # noqa: E402
from geo_rig import bone, write  # noqa: E402

Box = tuple[float, float, float, float, float, float]
LIFT = 3.0  # the head and everything on it rise this much, clear of the beam


def box(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float) -> dict:
    """A cube from its min to its max corner, on the half-pixel grid."""
    lo = [round(min(a, b) * 2) / 2 for a, b in ((x0, x1), (y0, y1), (z0, z1))]
    hi = [round(max(a, b) * 2) / 2 for a, b in ((x0, x1), (y0, y1), (z0, z1))]
    return {"origin": lo, "size": [max(0.5, h - l) for l, h in zip(lo, hi)], "uv": [0, 0]}


def mirrored(cubes: list[dict]) -> list[dict]:
    """The same cubes mirrored in x, in the same order (a *_r twin costs no sheet)."""
    out = []
    for c in cubes:
        m = copy.deepcopy(c)
        m["origin"][0] = round(-(c["origin"][0] + c["size"][0]), 3)
        if "pivot" in m:
            m["pivot"][0] = -m["pivot"][0]
            m["rotation"] = [m["rotation"][0], -m["rotation"][1], -m["rotation"][2]]
        out.append(m)
    return out


def lifted(b: dict, dy: float) -> dict:
    b = copy.deepcopy(b)
    b["pivot"][1] += dy
    for c in b.get("cubes", []):
        c["origin"][1] += dy
        if "pivot" in c:
            c["pivot"][1] += dy
    return b


# ---- body ---------------------------------------------------------------------------------------------------------

def body() -> list[dict]:
    """A narrow ribcage wound in linen bands, each band half a pixel proud of the one below, the rent at the chest."""
    cubes = [box(-6, 52, -4, 6, 62, 4),  # waist
             box(-8, 62, -4, 8, 74, 5),  # chest, its front sunk a pixel in the rent
             box(-8, 62, -5, -5, 74, -4), box(5, 62, -5, 8, 74, -4),  # the rent's flanks
             box(-9, 74, -5, 9, 80, 5)]  # shoulders
    # bands: (y0, y1, half width, half depth); the chest bands leave the rent (x -5..5, y 64..73) open in front
    for y0, y1, hw, hd in ((53, 55, 6.5, 4.5), (56.5, 58.5, 6.5, 4.5), (59.5, 61.5, 7, 4.5), (75, 77, 9.5, 5.5),
                           (78, 80, 9.5, 5.5)):
        cubes.append(box(-hw, y0, -hd, hw, y1, hd))
    for y0, y1 in ((62, 64), (73.5, 75)):
        cubes.append(box(-8.5, y0, -5.5, 8.5, y1, 5.5))
    for y0, y1 in ((64.5, 66.5), (67.5, 69.5), (70.5, 72.5)):  # the bands broken by the rent: sides and back only
        cubes += [box(5, y0, -5.5, 8.5, y1, 5.5), box(-8.5, y0, -5.5, -5, y1, 5.5), box(-5, y0, 5, 5, y1, 5.5)]
    # shoulder knobs, wrapped
    cubes += [box(8, 75, -3, 11, 80, 3), box(-11, 75, -3, -8, 80, 3)]
    # a slipped band hanging loose off the waist, and a diagonal strip across the back
    cubes.append(box(4, 46, -4.5, 6, 54, -4))
    strip = box(-7, 66, 5, 7, 67.5, 5.5)
    strip["pivot"] = [0, 66.75, 5.25]
    strip["rotation"] = [0, 0, 28]
    cubes.append(strip)
    return [bone("body", "root", [0, 52, 0], cubes)]


def ribs() -> list[dict]:
    """Four bone ribs across the rent, a breastbone down their middle, a dark hollow behind them."""
    cubes = [box(-0.75, 64, -5.75, 0.75, 73, -5.25)]  # the breastbone
    for y in (64.5, 66.5, 68.5, 70.5):
        cubes += [box(-5, y, -5.5, -1, y + 1, -5), box(1, y, -5.5, 5, y + 1, -5)]
    hollow = [box(-5, 63.5, -4.5, 5, 73.5, -4)]
    return [bone("ribs", "body", [0, 67, 0], cubes), bone("rib_hollow", "body", [0, 67, 0], hollow)]


# ---- arms ---------------------------------------------------------------------------------------------------------

def arm_cubes(top: float, bottom: float, half: float, bands: list[float]) -> list[dict]:
    """One wrapped limb bone along y at x 13: its core and stepped bands, each a half pixel proud."""
    cubes = [box(13 - half, bottom, -half, 13 + half, top, half)]
    for y in bands:
        cubes.append(box(13 - half - 0.5, y, -half - 0.5, 13 + half + 0.5, y + 1.5, half + 0.5))
    return cubes


def arms() -> list[dict]:
    upper = arm_cubes(78, 58, 2, [74, 69.5, 65, 60.5])
    upper.append(box(15, 60, -1, 15.5, 70, 0.5))  # a loose strip down the outside
    fore = arm_cubes(58, 39, 1.75, [55, 51, 47, 43])
    fore.append(box(10.5, 41, 1.5, 11, 50, 2))
    out = []
    for side, s in (("l", 1), ("r", -1)):
        up = upper if s > 0 else mirrored(upper)
        fo = fore if s > 0 else mirrored(fore)
        out.append(bone(f"arm_{side}", "body", [13 * s, 78, 0], up))
        out.append(bone(f"forearm_{side}", f"arm_{side}", [13 * s, 58, 0], fo))
    return out


# ---- head ---------------------------------------------------------------------------------------------------------

Y0 = 84 + LIFT  # the head's base


def head() -> list[dict]:
    """The mask over the face, the face fitted inside it, the tusks, and the neck that carries it clear of the beam."""
    y = Y0
    neck = bone("neck", "body", [0, 80, 0], [box(-3.5, 80, -3, 3.5, y + 1, 3), box(-4, 82, -3.5, 4, 84, 3.5)])
    skull = bone("head", "neck", [0, y, 0], [box(-6.5, y, -6, 6.5, y + 13, 5)])  # the wrapped skull behind the mask
    mask = [box(-7, y + 1, -9, 7, y + 15, -6),           # the face plate
            box(-5, y + 1, -16, 5, y + 7, -9),           # the snout
            box(-4.5, y + 7, -14, 4.5, y + 8, -9),       # the snout's ridge
            box(-7.5, y + 11, -9.5, 7.5, y + 13, -6),    # the brow
            box(-7.5, y + 2, -9.5, -5, y + 8, -6.5), box(5, y + 2, -9.5, 7.5, y + 8, -6.5),  # cheek plates
            box(-3, y, -15.5, 3, y + 1, -9),             # the lower lip
            box(-7, y + 14, -6, 7, y + 16, 4),           # the crown band
            box(-1.5, y + 15, -8, 1.5, y + 18, -6)]      # the uraeus on the brow
    nostrils = [box(-3.5, y + 3, -16.5, -1, y + 5, -16), box(1, y + 3, -16.5, 3.5, y + 5, -16)]
    eyes = [box(-5.5, y + 9, -9.5, -2, y + 10, -9), box(2, y + 9, -9.5, 5.5, y + 10, -9)]
    face = [box(-6, y + 1.5, -8.5, 6, y + 13.5, -6.5), box(-4, y + 1.5, -15, 4, y + 6, -8.5),
            box(-6.5, y + 10.5, -8.5, 6.5, y + 12, -7)]
    face_eyes = [box(-5, y + 9, -9, -2.5, y + 10, -8.5), box(2.5, y + 9, -9, 5, y + 10, -8.5)]
    tusk = [box(4.5, y + 1, -15, 6.5, y + 4, -12.5), box(5, y + 4, -15.5, 7, y + 7, -13.5),
            box(5.5, y + 7, -16, 7, y + 10, -14.5), box(5.75, y + 10, -16, 6.75, y + 11.5, -15)]
    return [neck, skull,
            bone("mask", "head", [0, y, 0], mask), bone("nostrils", "mask", [0, y, 0], nostrils),
            bone("mask_eyes", "mask", [0, y, 0], eyes),
            bone("face", "head", [0, y, 0], face), bone("face_eyes", "face", [0, y, 0], face_eyes),
            bone("tusk_l", "head", [5.5, y + 2, -13.5], tusk),
            bone("tusk_r", "head", [-5.5, y + 2, -13.5], mirrored(tusk))]


def disc() -> list[dict]:
    """The sun disc: a flat stepped disc, its darker rim proud on both faces, a raised boss at its middle."""
    cy, cz, r = Y0 + 18.0, 7.0, 12.0
    # nested rectangles step the round (each a whole slab, so it paints as beaten plate, not as stripes)
    steps = ((11, 4), (10, 6.5), (8.5, 8.5), (6.5, 10), (4, 11))
    fill = [box(-hw, cy - hh, cz - 1, hw, cy + hh, cz + 1) for hw, hh in steps]
    # the rim: the same steps' outer edges, a pixel and a half wide, proud on both faces
    rim = []
    for (hw, hh), (nw, nh) in zip(steps, steps[1:] + ((0, 12),)):
        for sx in (-1, 1):
            rim.append(box(sx * hw, cy - hh, cz - 1.5, sx * (hw + 1), cy + hh, cz + 1.5))  # its side
            for sy in (-1, 1):  # its shoulder, out to the next step's side
                rim.append(box(sx * nw, cy + sy * hh, cz - 1.5, sx * hw, cy + sy * (hh + 1), cz + 1.5))
    rim.append(box(-4, cy + 11, cz - 1.5, 4, cy + 12, cz + 1.5))
    rim.append(box(-4, cy - 12, cz - 1.5, 4, cy - 11, cz + 1.5))
    boss = [box(-3, cy - 3, cz - 2, 3, cy + 3, cz - 1), box(-2, cy - 4, cz - 1.75, 2, cy + 4, cz - 1.25),
            box(-4, cy - 2, cz - 1.75, 4, cy + 2, cz - 1.25)]
    return [bone("disc", "head", [0, cy, cz], fill), bone("disc_rim", "disc", [0, cy, cz], rim),
            bone("disc_boss", "disc", [0, cy, cz], boss)]


# ---- assembly -----------------------------------------------------------------------------------------------------

REBUILT = {"body", "ribs", "neck", "head", "face", "face_eyes", "mask", "nostrils", "mask_eyes", "tusk_l", "tusk_r",
           "disc", "disc_relief", "arm_l", "arm_r", "forearm_l", "forearm_r"}
HEAD_KEPT = {"lappets", "lappet_l", "lappet_stripes_l", "lappet_r", "lappet_stripes_r", "lappet_back",
             "lappet_back_stripes"}

MATERIALS = {
    "body": {"material": "tar_linen", "finish": ["seams", "stitching", "soot"], "cracks": "wound"},
    "ribs": {"material": "bone", "finish": ["chipped"], "cracks": "wound"},
    "rib_hollow": {"material": "ink", "finish": []},
    "neck": {"material": "tar_linen", "finish": ["seams", "stitching"], "cracks": "wound"},
    "head": {"material": "tar_linen", "finish": ["seams", "stitching"]},
    "mask": {"material": "beaten_gold", "finish": ["chipped", "rivets"]},
    "nostrils": {"material": "ink", "finish": []},
    "mask_eyes": {"material": "soul_glow", "finish": ["glow"]},
    "face": {"material": "mummy_hide", "finish": ["chipped", "soot"], "cracks": "wound"},
    "face_eyes": {"material": "soul_glow", "finish": ["glow"]},
    "tusk_l": {"material": "beaten_gold", "finish": ["chipped"]},
    "tusk_r": {"material": "beaten_gold", "finish": ["chipped"]},
    "disc": {"material": "beaten_gold", "finish": ["chipped"]},
    "disc_rim": {"material": "beaten_gold", "finish": ["chipped", "soot", "rivets"]},
    "disc_boss": {"material": "gold", "finish": ["chipped"]},
    "arm_l": {"material": "tar_linen", "finish": ["seams", "stitching", "soot"], "cracks": "wound"},
    "arm_r": {"material": "tar_linen", "finish": ["seams", "stitching", "soot"], "cracks": "wound"},
    "forearm_l": {"material": "tar_linen", "finish": ["seams", "stitching", "soot"], "cracks": "wound"},
    "forearm_r": {"material": "tar_linen", "finish": ["seams", "stitching", "soot"], "cracks": "wound"},
}


def build() -> tuple[dict, dict]:
    with open(os.path.join(HERE, "anu_chatgpt.geo.json")) as f:
        draft = json.load(f)
    with open(os.path.join(HERE, "anu_chatgpt.materials.json")) as f:
        materials = json.load(f)
    geo = draft["minecraft:geometry"][0]
    kept = []
    for b in geo["bones"]:
        if b["name"] in REBUILT:
            continue
        if b["name"] in HEAD_KEPT:
            b = lifted(b, LIFT)
        kept.append(b)
    new = body() + ribs() + arms() + head() + disc()
    bones = [kept[0]] + new + kept[1:]  # root first, then the rebuilt parts, then the draft's own
    names = [b["name"] for b in bones]
    assert len(names) == len(set(names)), "a bone twice"
    for b in bones:  # every parent exists
        assert b.get("parent") in (None, *names), (b["name"], b.get("parent"))
    for b in bones:
        if b["name"] == "lappets":
            b["parent"] = "head"
    geo["bones"] = bones
    geo["description"]["visible_bounds_height"] = 9.5
    materials.update(MATERIALS)
    materials.pop("disc_relief", None)
    # Each finger and thumb was one rigid bar: a second joint at each lets his hands close, cup and splay.
    for side in ("l", "r"):
        for finger in (*(f"finger_{i}_{side}" for i in range(4)), f"thumb_{side}"):
            split(bones, materials, finger, on_grid(bones, finger))
    return draft, materials


def on_grid(bones: list[dict], name: str) -> float:
    """The fraction of finger ``name`` at which ``geo_hands.split`` cuts nearest its middle with the cut on the
    half-pixel grid, so both halves stay whole texels at the skin's two texels a pixel."""
    b = next(x for x in bones if x["name"] == name)
    pivot = b["pivot"]
    corners = [[c["origin"][a] + c["size"][a] * k[a] for a in range(3)]
               for c in b.get("cubes", []) for k in [(i, j, l) for i in (0, 1) for j in (0, 1) for l in (0, 1)]]
    far = max(corners, key=lambda p: sum((p[a] - pivot[a]) ** 2 for a in range(3)))
    d = [far[a] - pivot[a] for a in range(3)]
    ax = max(range(3), key=lambda a: abs(d[a]))
    cut = round((pivot[ax] + d[ax] * 0.5) * 2) / 2
    return (cut - pivot[ax]) / d[ax]


def main() -> None:
    draft, materials = build()
    write(HERE, {"anu.geo.json": draft, "anu.materials.json": materials})
    cubes = sum(len(b.get("cubes", [])) for b in draft["minecraft:geometry"][0]["bones"])
    print(f"anu: {cubes} cubes")
    try:
        import anu_clips  # noqa: F401  (writes anu.choreo.json and anu.effects.json)
        anu_clips.main()
    except ImportError:
        pass


if __name__ == "__main__":
    main()
