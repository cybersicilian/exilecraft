#!/usr/bin/env python3
"""Dread Lich shape draft, based on dread_lich_raw.png and bosses/28-dread-lich.md.

Run: python3 dread_lich_build.py
Writes only dread_lich_chatgpt.geo.json and dread_lich_chatgpt.materials.json beside this script; dread_lich_rig.py rebuilds them.
The companion dread_lich.animation.json is authored separately and checked here.

Done criteria / execution checklist:
1. Match the concept's tiered silhouette, open hood, exposed ribs and sexton kit.
2. Validate hook transforms, half-pixel boxes, exact arm mirrors and sheet budget.
3. Check all rest-pose corners and the closed, three-second idle clip.

The brief's exact hooks override the older design document's schematic part tree.
Cloth hangs from root; the stooped upper body alone carries the arms and equipment.
UVs deliberately remain [0, 0] for the pack's subsequent repack/paint tools.
This is a shape/material draft, not a painted or installed game asset.
"""
from __future__ import annotations

import copy
import itertools
import json
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from geo_rig import bone, geometry, write  # noqa: E402
from geo_preview import extent, keyframe, transforms  # noqa: E402
import numpy as np  # noqa: E402


REQUIRED = {
    "root": (None, [0, 0, 0], [0, 0, 0]),
    "body": ("root", [0, 40, 0], [18, 0, 0]),
    "ribs": ("body", [0, 56, -7], [0, 0, 0]),
    "ribs_fire": ("ribs", [0, 56, -5], [0, 0, 0]),
    "neck": ("body", [0, 66, -2], [0, 0, 0]),
    "head": ("neck", [0, 68, -3], [-12, 0, 0]),
    "flame": ("head", [0, 73, -7], [0, 0, 0]),
    "hood": ("head", [0, 68, -3], [0, 0, 0]),
    "robe": ("root", [0, 40, 0], [0, 0, 0]),
    "robe_mid": ("robe", [0, 23, 0], [0, 0, 0]),
    "robe_hem": ("robe_mid", [0, 11, 0], [0, 0, 0]),
    "arm_l": ("body", [11, 64, -1], [-10, 0, -6]),
    "forearm_l": ("arm_l", [11, 48, -1], [-20, 0, 0]),
    "hand_l": ("forearm_l", [11, 33, -1], [0, 0, 0]),
    "arm_r": ("body", [-11, 64, -1], [-10, 0, 6]),
    "forearm_r": ("arm_r", [-11, 48, -1], [-35, 0, 0]),
    "hand_r": ("forearm_r", [-11, 33, -1], [0, 0, 0]),
    "staff": ("hand_r", [-11, 30, -1], [0, 0, 0]),
    "lantern": ("staff", [-11, 93, -7], [0, 0, 0]),
    "lantern_fire": ("lantern", [-11, 84, -7], [0, 0, 0]),
    "keys": ("body", [-9, 41, -7], [0, 0, 0]),
    "register": ("body", [10, 40, 0], [0, 0, 0]),
}


def box(x, y, z, w, h, d):
    """Min-corner box: all dimensions and coordinates are on the half-pixel grid."""
    return {"origin": [x, y, z], "size": [w, h, d], "uv": [0, 0]}


def build():
    bones, materials = [], {}

    def add(name, cubes=(), material=None, finish=(), parent=None, pivot=None, cracks=False):
        if name in REQUIRED:
            par, joint, rotation = REQUIRED[name]
        else:
            par, joint, rotation = parent, pivot, [0, 0, 0]
        bones.append(bone(name, par, joint, list(cubes), rotation))
        if material:
            materials[name] = {"material": material, "finish": list(finish)}
            if cracks:
                materials[name]["cracks"] = "wound"

    add("root")
    # An actual open chest, not a fire image laid over a solid robe box.
    add("body", [box(-9, 40, 2, 18, 24, 4), box(-10, 61, -5, 20, 5, 9),
                 box(-10, 42, -6, 3, 19, 9), box(7, 42, -6, 3, 19, 9),
                 box(-8, 40, -5, 16, 5, 8), box(-8, 63, 0, 16, 5, 5)],
        "funeral_linen", ("seams", "stitching", "soot"))
    edges = []
    for side in (-1, 1):
        for i, y in enumerate((44, 49, 55, 60)):
            x = (6 if side > 0 else -8) + (0.5 if i % 2 else 0)
            edges.append(box(x, y, -7, 2, 3 + i % 2, 1.5))
    add("chest_rent", edges, "funeral_linen", ("stitching", "soot"),
        parent="body", pivot=[0, 55, -6])
    back_panels = [box(-8, 45, 6, 5, 17, 1.5), box(-2.5, 42, 6.5, 5, 19, 1.5),
                   box(3, 46, 6, 5, 16, 1.5), box(-0.5, 45, 8, 1, 18, 0.5)]
    for s in (-1, 1):
        back_panels += [box(2 if s > 0 else -11, 61, 5, 9, 5, 3),
                        box(5 if s > 0 else -12, 58, 5, 7, 4, 2),
                        box(8 if s > 0 else -12, 55, 4.5, 4, 4, 2)]
    add("back_mantle", back_panels, "funeral_linen", ("seams", "stitching", "soot"),
        parent="body", pivot=[0, 64, 4])
    ribs = [box(-1, 45, -8, 2, 18, 2)]
    for y, width in ((46, 5), (50, 6), (54, 6.5), (58, 6), (62, 5)):
        for s in (-1, 1):
            ribs.append(box(1 if s > 0 else -width - 1, y, -7.5, width, 1.5, 1.5))
            ribs.append(box(width if s > 0 else -width - 1, y + 1, -6, 1, 1.5, 3))
    add("ribs", ribs, "blackened_iron", ("rust", "rivets", "chipped"))
    add("ribs_fire", [box(-4, 47, -5.5, 8, 13, 2), box(-5, 51, -5, 2, 7, 2),
                      box(3, 52, -5, 2, 9, 2), box(-2, 59, -5, 3, 4, 2)],
        "grave_flame", ("glow",))

    # Three shells overlap by two pixels; no hidden solid skirt fills the tatter gaps.
    tiers = (("robe", 22, 40, 11, 9), ("robe_mid", 10, 24, 13, 11),
             ("robe_hem", 0, 12, 15, 13))
    for name, low, high, halfw, halfd in tiers:
        skirt = [box(-halfw + 2, low + 6, -halfd + 2, 2 * halfw - 4, high - low - 6, 2),
                 box(-halfw + 2, low + 6, halfd - 4, 2 * halfw - 4, high - low - 6, 2),
                 box(-halfw + 2, low + 6, -halfd + 4, 2, high - low - 6, 2 * halfd - 8),
                 box(halfw - 4, low + 6, -halfd + 4, 2, high - low - 6, 2 * halfd - 8)]
        add(name, skirt, "funeral_linen", ("seams", "stitching", "soot"))
        # Front/back pleats and hanging uneven strips. Selected strips sway separately.
        for back in (False, True):
            z = halfd - 2 if back else -halfd
            strips = []
            for i in range(7):
                x = -halfw + 1 + i * (2 * halfw - 4) // 7
                bottom = low + (0, 3, 1, 4, 2, 0, 3)[i]
                width = (2, 3, 2, 3, 2, 3, 2)[i]
                cb = box(x, bottom, z, width, high - bottom - (i % 3), 2)
                if i in (1, 5):
                    suffix = "back" if back else "front"
                    add(f"{name}_{suffix}_tatter_{i}", [cb], parent=name,
                        pivot=[x + 1, high - 2, z + 1])
                else:
                    strips.append(cb)
            add(f"{name}_{'back' if back else 'front'}_pleats", strips,
                parent=name, pivot=[0, high, z])
        for s in (-1, 1):
            strips = [box(halfw - 2 if s > 0 else -halfw, low + i % 3,
                          -halfd + 3 + i * (halfd - 3), 2, high - low - i % 3 - 1, 3)
                      for i in range(3)]
            add(f"{name}_side_{'left' if s > 0 else 'right'}", strips,
                parent=name, pivot=[s * halfw, high, 0])
        add(f"{name}_back_seam", [box(-0.5, low + 5, halfd, 1, high - low - 5, 0.5)],
            parent=name, pivot=[0, high, halfd])

    add("neck", [box(-2, 64, -3, 4, 5, 4)], "bone", ("chipped",))
    # The cavity is a rear wall inside a hollow hood, not a conventional skull face.
    add("head", [box(-3.5, 68, -6, 1, 4, 3), box(2.5, 68, -6, 1, 4, 3),
                 box(-3.5, 67, -7, 7, 1.5, 2)], "bone", ("chipped",))
    add("hood_hollow", [box(-5, 69, -2, 10, 10, 1)], "ink", (),
        parent="hood", pivot=[0, 74, -2])
    hood = [box(-7, 67, -9, 2, 10, 13), box(5, 67, -9, 2, 10, 13),
            box(-5, 68, 2, 10, 8, 2), box(-1, 81, -12, 2, 1, 14)]
    # A pitched box-stepped roof leaves a peaked opening rather than a flat cap.
    for s in (-1, 1):
        for i in range(3):
            x = 5 - i * 2
            hood.append(box(x if s > 0 else -x - 2, 75 + i * 2,
                            -11, 2, 2, 15))
    # Stepped peaked opening and layered brim on both cheeks.
    for s in (-1, 1):
        for i in range(3):
            hood.append(box(s * (5 - i * 2) - (2 if s < 0 else 0),
                            74 + i * 2, -12, 2, 3, 2))
        hood.append(box(5 if s > 0 else -7, 65, -9, 2, 5, 4))
    hood += [box(-0.5, 70, 4, 1, 9, 0.5), box(-1, 79, -8, 2, 2, 11)]
    add("hood", hood, "funeral_linen", ("seams", "stitching", "soot"))
    flames = []
    for s in (-1, 1):
        x = 1.5 if s > 0 else -4.5
        flames += [box(x, 73.5, -9, 3, 1.5, 1), box(x + 1, 75, -8.5, 1, 3, 1)]
    flames += [box(-2.5, 69.5, -8.5, 5, 1.5, 1),
               box(-3.5, 70.5, -8, 1, 2, 1), box(2.5, 70.5, -8, 1, 2, 1),
               box(-1.5, 68.5, -8.5, 1, 1, 1), box(0.5, 68.5, -8.5, 1, 1, 1)]
    add("flame", flames, "grave_flame", ("glow",))

    # Author one arm; clone every cube in the same order across X for UV sharing.
    arm_specs = [
        ("arm", "funeral_linen", ("seams", "stitching", "soot"), [
            box(8, 49, -4, 6, 14, 6), box(7.5, 60, -4.5, 7, 4, 7),
            box(8, 47, -5, 2, 9, 2), box(12, 45, -5, 2, 10, 2),
            box(10, 46, 2, 3, 11, 2), box(8, 50, 2, 2, 9, 2)]),
        ("forearm", "funeral_linen", ("seams", "stitching", "soot"), [
            box(9, 36, -3, 4, 12, 4), box(8.5, 43, -4, 5, 5, 6),
            box(8.5, 33, 1, 1.5, 8, 2), box(12, 34, 1, 1.5, 7, 2)]),
        ("hand", "bone", ("chipped",), [box(9, 29, -3, 4, 4, 3),
            box(8.5, 30, -3.5, 5, 1.5, 3.5)]),
    ]
    for stem, material, finish, cubes in arm_specs:
        for side in ("l", "r"):
            mirrored = copy.deepcopy(cubes)
            if side == "r":
                for cb in mirrored:
                    cb["origin"][0] = -cb["origin"][0] - cb["size"][0]
            add(f"{stem}_{side}", mirrored, material, finish, cracks=stem != "hand")
    for side, s in (("l", 1), ("r", -1)):
        add(f"wrist_{side}", [box(10 if s > 0 else -11.5, 32, -2, 1.5, 4, 2)],
            "bone", ("chipped",), parent=f"hand_{side}", pivot=[s * 11, 33, -1], cracks=True)
        for i in range(4):
            x = 9 + i
            length = (5, 7, 6, 5)[i]
            cs = [box(x, 29 - length, -3, 0.5, length - 2, 1),
                  box(x, 27, -3.5, 1, 2, 1.5),
                  box(x, 28 - length, -4, 0.5, 2, 1)]
            if s < 0:
                for cb in cs:
                    cb["origin"][0] = -cb["origin"][0] - cb["size"][0]
            add(f"finger_{i}_{side}", cs, "bone", ("chipped",),
                parent=f"hand_{side}", pivot=[s * x, 29, -2])
        thumb = [box(8 if s > 0 else -9, 27, -2, 1, 4, 1.5),
                 box(8 if s > 0 else -9, 26, -3, 1, 2, 1)]
        add(f"thumb_{side}", thumb, "bone", ("chipped",),
            parent=f"hand_{side}", pivot=[s * 9, 31, -1])

    shaft = [box(-12, 0, -2, 2, 96, 2)]
    shaft += [box(-12.5, y, -2.5, 3, 1.5, 3) for y in (0, 16, 32, 48, 64, 80)]
    shaft += [box(-12, 96, -5, 2, 2, 5), box(-12, 95, -8, 2, 3, 3),
              box(-12, 93, -8, 2, 2, 2)]
    add("staff", shaft, "blackened_iron", ("rust", "rivets"))
    # Short chain belongs to the pendulum, so it swings from the exact crook tip.
    lantern = [box(-11.5, 90, -7.5, 1, 3, 1),
               box(-14, 80, -10, 6, 1, 6), box(-14, 87, -10, 6, 1, 6),
               box(-13, 88, -9, 4, 1, 4), box(-12, 89, -8, 2, 1, 2)]
    lantern += [box(x, 81, z, 0.5, 6, 0.5) for x in (-14, -8.5) for z in (-10, -4.5)]
    add("lantern", lantern, "blackened_iron", ("rust", "rivets"))
    add("lantern_fire", [box(-12.5, 81, -8.5, 3, 4, 3),
                         box(-11.5, 85, -7.5, 1, 2, 1),
                         box(-13, 82, -8, 1, 3, 2)], "grave_flame", ("glow",))

    # Square-stepped loop, five distinct key bits, and small blank parchment tags.
    ring = [box(-11, 40, -8, 4, 1, 1), box(-12, 37, -8, 1, 3, 1),
            box(-7, 37, -8, 1, 3, 1), box(-11, 36, -8, 4, 1, 1)]
    for i in range(5):
        x, y = -12 + i * 1.5, 30 - i % 3
        ring += [box(x, y, -8.5, 0.5, 7 + i % 3, 0.5),
                 box(x, y, -9, 1 + (i % 2) * 0.5, 1, 1)]
    add("keys", ring, "blackened_iron", ("rust", "chipped"))
    add("key_tags", [box(-12 + i * 1.5, 33 + i % 2, -9, 1, 2, 0.5) for i in range(5)],
        "parchment", ("chipped",), parent="keys", pivot=[-9, 39, -8])
    add("belt", [box(-10, 40, -7, 20, 2, 1.5), box(-10.5, 40, -5.5, 1.5, 2, 11),
                 box(9, 40, -5.5, 1.5, 2, 11)], "leather", ("seams",),
        parent="body", pivot=[0, 41, 0])
    add("register", [box(10, 30, -5, 1, 13, 9), box(14, 30, -5, 1, 13, 9),
                     box(10, 30, 3, 5, 13, 1), box(10.5, 34, -5.5, 4, 2, 1),
                     box(10, 42, -3, 5, 3, 1.5)], "leather", ("seams", "rivets"))
    add("register_pages", [box(11, 31, -4.5, 3, 11, 7.5),
                           box(11.5, 31.5, -5, 2, 10, 0.5)],
        "parchment", (), parent="register", pivot=[12, 36, -1])
    add("register_clasp", [box(11, 34, -6, 3, 2, 0.5)],
        "blackened_iron", ("rust",), parent="register", pivot=[12, 35, -5])
    return geometry("dread_lich", bones, 6, 7, 3), materials


def validate(geo, materials):
    model = geo["minecraft:geometry"][0]
    bones = {b["name"]: b for b in model["bones"]}
    assert len(bones) == len(model["bones"]), "Duplicate bone"
    for name, (parent, pivot, rotation) in REQUIRED.items():
        b = bones[name]
        assert b.get("parent") == parent, name
        assert b["pivot"] == pivot, name
        assert b.get("rotation", [0, 0, 0]) == rotation, name
    print(f"PASS required hooks: {len(REQUIRED)} parents, pivots and rest rotations")
    ramps = {"funeral_linen", "blackened_iron", "bone", "grave_flame", "leather", "parchment", "ink"}
    finishes = {"seams", "stitching", "soot", "rust", "rivets", "chipped", "glow"}
    count, cost, mirror_count = 0, 0, 0
    for name, b in bones.items():
        assert name == "root" or b.get("parent") in bones, name
        entry, ancestor = materials.get(name), b
        while entry is None and ancestor.get("parent"):
            ancestor = bones[ancestor["parent"]]
            entry = materials.get(ancestor["name"])
        cubes = b.get("cubes", [])
        if cubes:
            assert entry and entry["material"] in ramps, name
            assert set(entry["finish"]) <= finishes, name
        mirrored = name.endswith("_r") and bool(cubes)
        if mirrored:
            twin = copy.deepcopy(bones[name[:-2] + "_l"]["cubes"])
            for cb in twin:
                cb["origin"][0] = -cb["origin"][0] - cb["size"][0]
            assert twin == cubes, name
            mirror_count += 1
        for cb in cubes:
            assert set(cb) == {"origin", "size", "uv"}, (name, cb)
            assert cb["uv"] == [0, 0]
            assert all(v > 0 and v * 2 == round(v * 2) for v in cb["size"]), name
            assert all(v * 2 == round(v * 2) for v in cb["origin"]), name
            w, h, d = cb["size"]
            count += 1
            if not mirrored:
                cost += 2 * w * d + 2 * h * (w + d)
    assert cost < 120000, cost
    assert 200 <= count <= 300, count
    print(f"PASS exact mirrored right-side cube bones: {mirror_count}")
    print(f"PASS sheet budget: {cost:g} / 120000 model-pixel face area")
    print(f"PASS cube count: {count}; bones: {len(bones)}; material entries: {len(materials)}")
    # Reuse the pack's GeckoLib-sign transforms, including every inherited rest turn.
    matrices = transforms(model, {})
    points, hem, hood = [], [], []
    for name, b in bones.items():
        for cb in b.get("cubes", []):
            axes = [(v, v + s) for v, s in zip(cb["origin"], cb["size"])]
            p = np.array([(*c, 1) for c in itertools.product(*axes)]).T
            posed = (matrices[name] @ p)[:3].T
            points.extend(posed)
            if name.startswith("robe_hem"):
                hem.extend(posed)
            if name == "hood":
                hood.extend(posed)
    lo, hi = np.min(points, axis=0), np.max(points, axis=0)
    assert lo[1] >= -1e-7, lo
    hem_low = float(np.min(hem, axis=0)[1])
    hood_high = float(np.max(hood, axis=0)[1])
    assert 0 <= hem_low <= 1, hem_low
    assert 77 <= hood_high <= 84, hood_high
    print(f"PASS posed rest bounds: min {lo.round(3).tolist()}, max {hi.round(3).tolist()}")
    print(f"PASS hem low: {hem_low:.3f}; hood high: {hood_high:.3f}")
    animation = json.loads((HERE / "dread_lich.animation.json").read_text())
    assert animation["format_version"] == "1.8.0"
    assert set(animation["animations"]) == {"animation.dread_lich.idle"}
    clip = animation["animations"]["animation.dread_lich.idle"]
    assert clip["loop"] is True and clip["animation_length"] == 3.0
    for name, channels in clip["bones"].items():
        assert name in bones, name
        for channel in channels.values():
            assert channel["0.0"] == channel["3.0"], name
            assert all(0 <= float(t) <= 3 for t in channel), name
    scale = clip["bones"]["flame"]["scale"]
    assert min(v for vec in scale.values() for v in vec) == 0.95
    assert max(v for vec in scale.values() for v in vec) == 1.08
    print("PASS idle: one closed 3.0 s loop, valid bones, flame scale 0.95..1.08")
    idle_low = float("inf")
    for t in np.linspace(0, 3, 121):
        pose = {name: {ch: keyframe(keys, float(t)) for ch, keys in channels.items()}
                for name, channels in clip["bones"].items()}
        low, _ = extent(model, pose)
        idle_low = min(idle_low, low)
    assert idle_low >= -1e-7, idle_low
    print(f"PASS sampled idle ground clearance (121 poses): {idle_low:.3f}")


if __name__ == "__main__":
    geo, materials = build()
    validate(geo, materials)
    write(str(HERE), {"dread_lich_chatgpt.geo.json": geo, "dread_lich_chatgpt.materials.json": materials})
