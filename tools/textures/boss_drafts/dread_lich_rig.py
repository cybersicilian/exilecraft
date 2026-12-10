#!/usr/bin/env python3
"""The Dread Lich's model (docs/bosses/28-dread-lich.md § Model): ChatGPT's draft (``dread_lich_chatgpt.geo.json``, from
``dread_lich_raw.png`` and ``dread_lich_model_prompt.txt``) with the parts it stepped badly rebuilt, then his clips.

    python3 tools/textures/boss_drafts/dread_lich_rig.py

Kept as drawn: the iron ribcage and the grave fire in it, the skull and its flame, the bone hands, the key ring and its
tags, the belt and the register. Rebuilt here:

- **The robe**: the draft stacked three plain boxes with a few strips, so he read as a stone pillar. Now three tiers
  of funeral linen, each wider than the one above, every hem torn into strips of uneven length all round.
- **The hood**: a peaked cowl, open in front, its point falling back, the hollow inside it dark round the skull.
- **The mantle**: a torn shoulder cape, open over the ribs so the fire shows.
- **The arms**: loose sleeves to the elbow with their hems torn, and bare bone forearms below (two bones each).
- **The staff**: it leaned back over his shoulder; now it stands upright in his hand, the lantern hanging off its crook.
- **The fingers**: each finger and thumb gets a tip joint (``geo_hands.split``), so his fist wraps the staff.

Writes ``dread_lich.geo.json`` and ``dread_lich.materials.json``, then ``dread_lich_clips.py``'s choreography.
"""
from __future__ import annotations

import copy
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))

from geo_hands import split  # noqa: E402
from geo_rig import bone, write  # noqa: E402


def box(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float) -> dict:
    """A cube from one corner to the other, on the half-pixel grid."""
    lo = [round(min(a, b) * 2) / 2 for a, b in ((x0, x1), (y0, y1), (z0, z1))]
    hi = [round(max(a, b) * 2) / 2 for a, b in ((x0, x1), (y0, y1), (z0, z1))]
    return {"origin": lo, "size": [max(0.5, h - l) for l, h in zip(lo, hi)], "uv": [0, 0]}


def mirrored(cubes: list[dict]) -> list[dict]:
    out = []
    for c in cubes:
        m = copy.deepcopy(c)
        m["origin"][0] = round(-(c["origin"][0] + c["size"][0]), 3)
        out.append(m)
    return out


def ragged(seed: int, n: int, lo: float, hi: float) -> list[float]:
    """``n`` strip lengths between lo and hi, uneven but the same every run (a small LCG, no random module state)."""
    out, x = [], seed
    for _ in range(n):
        x = (x * 1103515245 + 12345) % (1 << 31)
        out.append(round((lo + (hi - lo) * (x % 1000) / 999) * 2) / 2)
    return out


def hem(seed: int, y: float, hw: float, hd: float, lo: float, hi: float, skip_front: float = 0.0) -> list[dict]:
    """Torn strips round a hem at height ``y``, hanging from it lo..hi pixels: 2 wide, a pixel proud of the cloth, with
    a gap of one between them; every third strip tears to a narrower tail. ``skip_front`` leaves the front middle
    (|x| < skip_front) open."""
    spots: list[tuple[str, float]] = []
    x = -hw
    while x + 2 <= hw:
        spots += [("f", x), ("b", x)]
        x += 3
    z = -hd + 1
    while z + 2 <= hd - 1:
        spots += [("l", z), ("r", z)]
        z += 3
    lengths = ragged(seed, len(spots), lo, hi)
    out = []
    for n, ((side, at), length) in enumerate(zip(spots, lengths)):
        if side == "f" and skip_front and abs(at + 1) < skip_front:
            continue
        bottom = y - length
        if side == "f":
            out.append(box(at, bottom, -hd - 1, at + 2, y + 1, -hd))
        elif side == "b":
            out.append(box(at, bottom, hd, at + 2, y + 1, hd + 1))
        elif side == "l":
            out.append(box(hw, bottom, at, hw + 1, y + 1, at + 2))
        else:
            out.append(box(-hw - 1, bottom, at, -hw, y + 1, at + 2))
        if n % 3 == 0 and length >= 3:  # a narrower tail torn further down
            c = copy.deepcopy(out[-1])
            o, s = c["origin"], c["size"]
            wide = 0 if side in ("f", "b") else 2
            s[wide] = 1.0
            o[1], s[1] = bottom - 2, 2.0
            out.append(c)
    return out


# ---- robe ---------------------------------------------------------------------------------------------------------

def core(y0: float, y1: float, hw: float, hd: float) -> list[dict]:
    """A tier's cloth with its corners notched, so it hangs round and not square."""
    return [box(-hw, y0, -hd + 1.5, hw, y1, hd - 1.5), box(-hw + 1.5, y0, -hd, hw - 1.5, y1, hd)]


def robe() -> list[dict]:
    """Three tiers, each wider than the one above it, each hem torn all round over a darker underlayer."""
    top = core(30, 41, 8, 6) + hem(7, 31, 8, 6, 4, 9)
    mid = core(18, 25, 10, 8) + [box(-7, 18, -5, 7, 31, 5)] + hem(19, 19, 10, 8, 4, 9)
    low = core(4, 13, 12, 10) + [box(-9, 4, -7, 9, 19, 7)] + hem(31, 5, 12, 10, 2, 5)
    return [bone("robe", "root", [0, 40, 0], top), bone("robe_mid", "robe", [0, 26, 0], mid),
            bone("robe_hem", "robe_mid", [0, 14, 0], low)]


# ---- body, mantle -------------------------------------------------------------------------------------------------

def body() -> list[dict]:
    """The torso behind the ribs: open in front over them, the robe's top tucked under the belt."""
    torso = [box(-7, 40, -3, 7, 64, 5),                  # behind the ribcage
             box(-8, 40, -6, -5, 64, 5), box(5, 40, -6, 8, 64, 5),  # the robe's edges either side of the rent
             box(-7, 40, -6, 7, 45, -3),                 # the front below the ribs
             box(-9, 60, -4, 9, 66, 5)]                  # the shoulders
    mantle = [box(-10.5, 62, -5, -5, 67, 6), box(5, 62, -5, 10.5, 67, 6), box(-10.5, 62, 3, 10.5, 67, 6),
              box(-9, 66, -4, 9, 68, 5)]
    mantle += hem(43, 62, 10.5, 5.5, 4, 10, skip_front=5)
    return [bone("body", "root", [0, 40, 0], torso, rotation=[18, 0, 0]),
            bone("mantle", "body", [0, 66, 0], mantle)]


# ---- hood ---------------------------------------------------------------------------------------------------------

def hood() -> list[dict]:
    """A peaked cowl round the skull (x 3.5, y 67-72, z -7 to -3), open in front, its point falling back."""
    cubes = [box(-6.5, 65, -10, -4.5, 78, 3), box(4.5, 65, -10, 6.5, 78, 3),   # its sides
             box(-6.5, 65, 1, 6.5, 78, 4),                                     # its back
             box(-6.5, 77, -11, 6.5, 80, 4),                                   # its crown, over the brow
             box(-5, 80, -8, 5, 82, 4), box(-3.5, 82, -5, 3.5, 84, 4.5),       # the point, stepping back
             box(-2, 84, -2, 2, 86, 5), box(-1, 86, 1, 1, 87.5, 6)]
    cubes += [box(-7, 64, -11, -5, 72, -9), box(5, 64, -11, 7, 72, -9)]        # the opening's folded edges
    hollow = [box(-4.5, 65, 0, 4.5, 77, 1), box(-4.5, 76, -9, 4.5, 77, 1)]     # dark inside, behind and over him
    return [bone("hood", "head", [0, 68, -3], cubes), bone("hood_hollow", "hood", [0, 74, -2], hollow)]


# ---- arms ---------------------------------------------------------------------------------------------------------

def arms() -> list[dict]:
    sleeve = [box(8.5, 52, -3.5, 13.5, 64, 1.5), box(8, 48, -4, 14, 53, 2)]
    sleeve += [box(x, 48 - n, z0, x + 1.5, 49, z1) for x, n, z0, z1 in
               ((8, 5, -4.5, -4), (10.5, 3, -4.5, -4), (12.5, 6, -4.5, -4), (14, 4, -3, -1), (14, 7, 0, 1.5),
                (9, 6, 2, 2.5), (11.5, 4, 2, 2.5))]
    fore = [box(9.5, 46, -2.5, 12.5, 49, 0.5),           # the elbow
            box(10, 33, -2, 11, 46.5, -1), box(11.5, 33, -1.5, 12.5, 46.5, -0.5),  # its two bones
            box(9.5, 32, -2.5, 12.5, 34, 0.5)]           # the wrist's knob
    out = []
    for side, s in (("l", 1), ("r", -1)):
        up = sleeve if s > 0 else mirrored(sleeve)
        fo = fore if s > 0 else mirrored(fore)
        out.append(bone(f"arm_{side}", "body", [11 * s, 64, -1], up, rotation=[-10, 0, -6 * s]))
        out.append(bone(f"forearm_{side}", f"arm_{side}", [11 * s, 48, -1], fo,
                        rotation=[-20 if s > 0 else -35, 0, 0]))
    return out


# ---- assembly -----------------------------------------------------------------------------------------------------

REBUILT = {"body", "chest_rent", "back_mantle", "robe", "robe_mid", "robe_hem", "hood", "hood_hollow",
           "arm_l", "arm_r", "forearm_l", "forearm_r"}
DROPPED_UNDER = ("robe_",)  # the draft's tatter and pleat bones, now in the tiers' own hems
LINEN = {"material": "funeral_linen", "finish": ["soot"], "cracks": "wound"}
MATERIALS = {
    "body": LINEN, "mantle": LINEN, "robe": LINEN, "robe_mid": LINEN, "robe_hem": LINEN,
    "hood": {"material": "funeral_linen", "finish": ["soot"]},
    "hood_hollow": {"material": "ink", "finish": []},
    "arm_l": LINEN, "arm_r": LINEN,
    "forearm_l": {"material": "bone", "finish": ["chipped"], "cracks": "wound"},
    "forearm_r": {"material": "bone", "finish": ["chipped"], "cracks": "wound"},
}
STAFF_UPRIGHT = 27.0  # the hand's chain leans it 18 - 10 - 35 = -27 degrees; the staff turns back by as much


def build() -> tuple[dict, dict]:
    with open(os.path.join(HERE, "dread_lich_chatgpt.geo.json")) as f:
        draft = json.load(f)
    with open(os.path.join(HERE, "dread_lich_chatgpt.materials.json")) as f:
        materials = json.load(f)
    geo = draft["minecraft:geometry"][0]
    kept = [b for b in geo["bones"] if b["name"] not in REBUILT
            and not (b["name"].startswith(DROPPED_UNDER) and b.get("parent", "").startswith("robe"))]
    for b in kept:
        if b["name"] == "staff":
            b["rotation"] = [STAFF_UPRIGHT, 0, 0]
    new = body() + robe() + hood() + arms()
    bones = [kept[0]] + new + kept[1:]
    names = [b["name"] for b in bones]
    assert len(names) == len(set(names)), "a bone twice"
    for b in bones:
        assert b.get("parent") in (None, *names), (b["name"], b.get("parent"))
    geo["bones"] = bones
    for name in list(materials):
        if name not in names and not name.startswith("_"):
            materials.pop(name)
    materials.update(MATERIALS)
    # Each finger and thumb was one rigid bar, so a hand could only swing them open or shut like a paddle: a second
    # joint at each makes a fist that wraps the staff and a hand that rests, claws or splays (geo_hands, boss_hands).
    for side in ("l", "r"):
        for finger in (*(f"finger_{i}_{side}" for i in range(4)), f"thumb_{side}"):
            split(bones, materials, finger)
    return draft, materials


def main() -> None:
    draft, materials = build()
    write(HERE, {"dread_lich.geo.json": draft, "dread_lich.materials.json": materials})
    cubes = sum(len(b.get("cubes", [])) for b in draft["minecraft:geometry"][0]["bones"])
    print(f"dread_lich: {cubes} cubes")
    try:
        import dread_lich_clips
    except ImportError:
        return
    dread_lich_clips.main()


if __name__ == "__main__":
    main()
