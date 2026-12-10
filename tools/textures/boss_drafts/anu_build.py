#!/usr/bin/env python3
"""Anu shape draft, following anu_raw.png and docs/bosses/27-anu.md.

Done criteria: 200-300 half-pixel boxes; exact rig/mirror contracts; sheet area
under 150000; hem >=4, disc crown 114, six-block beam; seamless 3-second idle.
Plan completed: concept/rig -> layered shapes/materials -> checks -> front/back
preview. Disc insets made continuous and side lappets brought forward after QA.
Run: python3 -B anu_build.py. Writes ONLY anu_chatgpt.geo.json and anu_chatgpt.materials.json (ChatGPT's draft; anu_rig.py rebuilds it into anu.geo.json).
The separate anu.animation.json is validated, never overwritten. UVs deliberately
remain [0, 0] for the pack's subsequent repack/paint pipeline. No game acceptance
is implied. The specific prompt's file boundary excludes repository handoff edits.
"""
from __future__ import annotations

import copy
import itertools
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
BONES = []
MATERIALS = {}
# Pivots absent from the brief are explicit design choices here. Mask and face
# share the head joint so breakaway meshes and eye layers remain registered.
REQUIRED = {
    "root": (None, [0, 0, 0]),
    "body": ("root", [0, 52, 0]),
    "shroud": ("body", [0, 52, 0]),
    "shroud_tip": ("shroud", [0, 30, 0]),
    "neck": ("body", [0, 80, 0]),
    "head": ("neck", [0, 84, 0]),
    "mask": ("head", [0, 84, 0]),
    "mask_eyes": ("mask", [0, 84, 0]),
    "face": ("head", [0, 84, 0]),
    "face_eyes": ("face", [0, 84, 0]),
    "tusk_l": ("head", [5, 86, -8]),
    "tusk_r": ("head", [-5, 86, -8]),
    "lappets": ("head", [0, 96, 3]),
    "disc": ("head", [0, 102, 6]),
    "beam": ("body", [0, 84, 4]),
    "finial_l": ("beam", [48, 84, 4]),
    "finial_r": ("beam", [-48, 84, 4]),
    "chain_l": ("beam", [44, 84, 4]),
    "chain_r": ("beam", [-44, 84, 4]),
    "pan_l": ("chain_l", [44, 32, 4]),
    "pan_r": ("chain_r", [-44, 32, 4]),
    "heart": ("pan_l", [44, 33, 4]),
    "heart_glow": ("heart", [44, 33, 4]),
    "feather": ("pan_r", [-44, 33, 4]),
}
for side, sign in (("l", 1), ("r", -1)):
    for name, parent, height in (("arm", "body", 78),
                                 ("forearm", "arm_" + side, 58),
                                 ("hand", "forearm_" + side, 38)):
        REQUIRED[name + "_" + side] = (parent, [13 * sign, height, 0])


def bone(name, parent, pivot, material=None, finish=(), wound=False):
    result = {"name": name, "pivot": list(pivot)}
    if parent is not None:
        result["parent"] = parent
    BONES.append(result)
    if material:
        MATERIALS[name] = {"material": material, "finish": list(finish)}
        if wound:
            MATERIALS[name]["cracks"] = "wound"
    return result


def hook(name, material=None, finish=(), wound=False):
    parent, pivot = REQUIRED[name]
    return bone(name, parent, pivot, material, finish, wound)


def box(target, origin, size, rotation=None, pivot=None):
    result = {"origin": list(origin), "size": list(size), "uv": [0, 0]}
    if rotation is not None:
        result.update(rotation=list(rotation), pivot=list(pivot))
    target.setdefault("cubes", []).append(result)
    return result


def reflect(left):
    right = copy.deepcopy(left)
    right["name"] = left["name"][:-2] + "_r"
    if right.get("parent", "").endswith("_l"):
        right["parent"] = right["parent"][:-2] + "_r"
    right["pivot"][0] *= -1
    for cube in right.get("cubes", []):
        cube["origin"][0] = -cube["origin"][0] - cube["size"][0]
        if "rotation" in cube:
            cube["pivot"][0] *= -1
            rx, ry, rz = cube["rotation"]
            cube["rotation"] = [rx, -ry, -rz]
    return right


def mirror(left):
    right = reflect(left)
    BONES.append(right)
    MATERIALS[right["name"]] = copy.deepcopy(MATERIALS[left["name"]])
    return right


def build():
    BONES.clear()
    MATERIALS.clear()
    hook("root")
    body = hook("body", "tar_linen", ("seams", "stitching", "soot"), True)
    for y, w, h, d in ((52, 16, 9, 10), (61, 18, 11, 11), (72, 22, 8, 12)):
        box(body, (-w / 2, y, -d / 2), (w, h, d))
    # Split surface bands leave real openings over the exposed rib ends.
    for i, y in enumerate((54, 59, 65, 71, 77)):
        width = (17, 18, 19, 21, 23)[i]
        for z in (-6.5, 5.5):
            box(body, (-width / 2, y, z), (width, 2, 1))
    ribs = bone("ribs", "body", (0, 67, 0), "mummy_hide", ("chipped",), True)
    for y, width in ((62, 14), (68, 16), (74, 18)):
        for z in (-6.5, 6):
            box(ribs, (-width / 2, y, z), (width, 1.5, 1))
    box(ribs, (-1, 60, -6), (2, 17, 1))
    box(ribs, (-1, 60, 5), (2, 18, 1))
    for x, y, h in ((-7, 61, 12), (2, 56, 15), (7, 68, 10)):
        box(body, (x, y, 6.5), (2, h, .5))

    shroud = hook("shroud", "tar_linen", ("seams", "stitching", "soot"))
    tip = hook("shroud_tip", "tar_linen", ("seams", "stitching", "soot"))
    for target, rows in ((shroud, ((30, 12, 4, 9), (34, 13, 4, 10),
                                 (38, 14, 4, 10), (42, 15, 4, 11),
                                 (46, 17, 3, 11), (49, 18, 3, 12))),
                         (tip, ((6, 5, 4, 4), (10, 6, 5, 5),
                                (15, 8, 5, 6), (20, 10, 5, 7), (25, 11, 5, 8)))):
        for i, (y, w, h, d) in enumerate(rows):
            box(target, (-w / 2, y, -d / 2), (w, h, d))
            # Alternating front/back proud folds, stepped, never smooth.
            box(target, (-w / 2 + 1, y + .5, -d / 2 - .5 if i % 2 else d / 2),
                (w - 1, 1.5, .5))
        tatter = bone(target["name"] + "_tatters", target["name"],
                      target["pivot"], "tar_linen", ("seams", "soot"))
        start = 31 if target is shroud else 6
        for x, offset, height, z in ((-6, 2, 12, 3), (4, 5, 11, -4),
                                      (-3, 0, 8, -3), (2, 3, 14, 4)):
            box(tatter, (x, start + offset, z), (1, height, .5))
    neck = hook("neck", "tar_linen", ("seams", "soot"), True)
    for i in range(3):
        box(neck, (-3.5 - i * .5, 80 + i, -3.5), (7 + i, 1.5, 7))
    hook("head")
    face = hook("face", "mummy_hide", ("chipped", "soot"), True)
    box(face, (-6.5, 84, -5), (13, 15, 10))
    box(face, (-4.5, 86, -11), (9, 5, 6))
    box(face, (-5, 84, -7), (10, 2, 7))
    for sign in (-1, 1):
        box(face, (7 if sign > 0 else -10, 94, 0), (3, 4, 2))
        box(face, (6 if sign > 0 else -8, 92, 0), (2, 3, 3))
    face_eyes = hook("face_eyes", "soul_glow", ("glow",))
    for x in (-5, 2):
        box(face_eyes, (x, 93, -5.5), (3, 1, .5))

    mask = hook("mask", "beaten_gold", ("chipped", "rivets"))
    for origin, size in (((-6.5, 96, -6), (13, 4, 1)),
                         ((-6.5, 89, -6), (2, 7, 1)),
                         ((4.5, 89, -6), (2, 7, 1)),
                         ((-4.5, 92, -6), (9, 1, 1)),
                         ((-2, 93, -6.5), (4, 5, 1.5)),
                         ((-5, 84, -8), (10, 2, 2)),
                         ((-5, 86, -12), (10, 6, 6)),
                         ((-4, 87, -14), (8, 4, 2)),
                         ((-3.5, 91, -13), (7, 1, 1)),
                         ((-6, 94.5, -6.5), (4, 1.5, .5)),
                         ((2, 94.5, -6.5), (4, 1.5, .5))):
        box(mask, origin, size)
    nostrils = bone("nostrils", "mask", (0, 84, 0), "ink")
    for x in (-3, 1.5):
        box(nostrils, (x, 88, -14.5), (1.5, 2.5, .5))
    eyes = hook("mask_eyes", "soul_glow", ("glow",))
    for x in (-4.5, 2):
        box(eyes, (x, 93, -6), (2.5, 1, .5))
    tusk = hook("tusk_l", "beaten_gold", ("chipped",))
    for origin, size in (((5, 85, -10), (3, 3, 3)),
                         ((6, 87, -12), (3, 3, 3)),
                         ((7, 89, -13), (2, 4, 2)),
                         ((7, 93, -13), (1.5, 3, 1.5))):
        box(tusk, origin, size)
    mirror(tusk)

    hook("lappets", "tar_linen", ("seams", "soot"))
    lap = bone("lappet_l", "lappets", (7, 96, 3), "tar_linen", ("seams", "soot"))
    stripes = bone("lappet_stripes_l", "lappet_l", (7, 96, 3), "beaten_gold", ("chipped",))
    for i, (x, y, z) in enumerate(((6, 92, -4), (7, 86, -4), (8, 80, -4), (9, 74, -4))):
        box(lap, (x, y, z), (4, 6, 3))
        if i < 3:
            box(stripes, (x - .5, y + 3, z - .5), (5, 2, 4))
    mirror(lap)
    mirror(stripes)
    back = bone("lappet_back", "lappets", (0, 96, 4), "tar_linen", ("seams", "soot"))
    back_gold = bone("lappet_back_stripes", "lappet_back", (0, 96, 4), "beaten_gold", ("chipped",))
    for i, (y, width) in enumerate(((90, 13), (84, 14), (77, 12))):
        box(back, (-width / 2, y, 6 + i), (width, 6, 2))
        box(back_gold, (-width / 2, y + 3, 8 + i), (width, 2, .5))

    disc = hook("disc", "beaten_gold", ("chipped", "soot"))
    relief = bone("disc_relief", "disc", (0, 102, 6), "beaten_gold", ("chipped",))
    y = 90
    for height, width in ((2, 12), (3, 18), (4, 22), (6, 24), (4, 22), (3, 18), (2, 12)):
        box(disc, (-width / 2, y, 4.5), (width, height, 3))
        for z in (4, 7.5):
            inset_y = y + (1 if y == 90 else 0)
            inset_h = height - (1 if y in (90, 112) else 0)
            box(relief, (-width / 2 + 1, inset_y, z), (width - 2, inset_h, .5))
        y += height
    for z in (3.5, 8):
        box(relief, (-3, 99, z), (6, 6, .5))

    beam = hook("beam", "beaten_gold", ("chipped", "rivets", "soot"))
    for origin, size in (((-48, 82.5, 2), (96, 3, 4)),
                         ((-13, 82, 1.5), (26, 4, 5)),
                         ((-5, 81.5, 1), (10, 5, 6))):
        box(beam, origin, size)
    for x in (-36, -16, 14, 34):
        box(beam, (x, 82, 1.5), (2, 4, 5))
    for z in (0, 7):
        box(beam, (-3, 82.5, z), (6, 3, 1))
    finial = hook("finial_l", "beaten_gold", ("chipped", "rivets"))
    for origin, size in (((46, 81, 1), (4, 6, 6)),
                         ((46.5, 87, 1.5), (3, 1, 5)),
                         ((47, 88, 2.5), (2, 2, 3)),
                         ((46.5, 83, .5), (3, 2, .5))):
        box(finial, origin, size)
    mirror(finial)

    chain = hook("chain_l", "gold", ("chipped",))
    # Three continuous slender rods with raised alternating link collars. Using
    # per-cube rotations only here keeps joint rest frames level and predictable.
    angle = math.degrees(math.atan2(8, 52))
    for rotation in ((0, 0, angle), (0, 0, -angle), (angle, 0, 0)):
        box(chain, (43.5, 31.5, 3.5), (1, 52.5, 1), rotation, (44, 84, 4))
        for i in range(7):
            origin = (43, 33 + i * 7, 3.5) if i % 2 else (43.5, 33 + i * 7, 3)
            size = (2, 2.5, 1) if i % 2 else (1, 2.5, 2)
            box(chain, origin, size, rotation, (44, 84, 4))
    mirror(chain)
    pan = hook("pan_l", "beaten_gold", ("chipped", "rivets", "soot"))
    for origin, size in (((38, 29, -2), (12, 1, 12)),
                         ((36, 30, -3), (16, 1, 14)),
                         ((35, 31, -3), (18, 1, 14)),
                         ((35, 32, -4), (18, 1, 1)),
                         ((35, 32, 11), (18, 1, 1)),
                         ((35, 32, -3), (1, 1, 14)),
                         ((52, 32, -3), (1, 1, 14))):
        box(pan, origin, size)
    mirror(pan)
    heart = hook("heart", "tar_linen", ("seams", "stitching"))
    resin = bone("heart_resin", "heart", (44, 33, 4), "rope", ("seams",))
    glow = hook("heart_glow", "soul_glow", ("glow",))
    for origin, size in (((41, 33, 1), (6, 5, 6)),
                         ((40, 35, 2), (8, 3, 4)),
                         ((41, 38, 2), (3, 2, 4)),
                         ((45, 38, 2), (2, 1.5, 3))):
        box(heart, origin, size)
    for origin, size in (((40.5, 34, 1.5), (7, 1, 6)),
                         ((41, 36, .5), (6, 1, 7)),
                         ((43, 33, .5), (1, 6, 7))):
        box(resin, origin, size)
    for origin, size in (((42, 35, .5), (3, .5, .5)),
                         ((45, 37, 1), (2, .5, .5)),
                         ((41, 35, 7), (4, 1, .5)),
                         ((40, 36, 2.5), (.5, 1, 3)),
                         ((47.5, 35, 2.5), (.5, 1, 3)),
                         ((43.5, 38, 2.5), (1.5, .5, 3))):
        box(glow, origin, size)
    feather = hook("feather", "linen", ("seams",))
    quill = bone("feather_quill", "feather", (-44, 33, 4), "mummy_hide")
    box(quill, (-44.5, 33, -7), (1, .5, 22))
    for i, width in enumerate((1, 2, 3, 3, 3, 3, 2, 2, 1)):
        box(feather, (-44 - width / 2, 33.5, -6 + i * 2), (width, .5, 2))

    for name, y in (("arm_l", 58), ("forearm_l", 38)):
        arm = hook(name, "tar_linen", ("seams", "stitching", "soot"), True)
        box(arm, (11, y, -2), (4, 20, 4))
        for i in range(4):
            box(arm, (10.5, y + 2 + i * 4.5, -2.5), (5, 2, 5))
        mirror(arm)
    wrist = bone("wrist_l", "forearm_l", (13, 39, 0), "beaten_gold", ("rivets", "chipped"))
    box(wrist, (10, 38, -3), (6, 3, 6))
    box(wrist, (11, 39, -3.5), (4, 1.5, .5))
    mirror(wrist)
    hand = hook("hand_l", "mummy_hide", ("chipped",), True)
    box(hand, (10, 33, -2), (6, 5, 4))
    box(hand, (10.5, 34, -2.5), (5, 3, .5))
    mirror(hand)
    nails = bone("nails_l", "hand_l", (13, 33, 0), "ink")
    for i, x in enumerate((10, 11.5, 13, 14.5)):
        finger = bone("finger_%d_l" % i, "hand_l", (x + .5, 34, 0),
                      "mummy_hide", ("chipped",), True)
        bottom = (27, 26, 26.5, 28)[i]
        box(finger, (x, 30, -1.5), (1, 4, 2))
        box(finger, (x, bottom, -2), (1, 30 - bottom, 1.5))
        box(nails, (x, bottom, -2.5), (1, 1, .5))
        mirror(finger)
    thumb = bone("thumb_l", "hand_l", (10, 36, 0), "mummy_hide", ("chipped",), True)
    box(thumb, (8.5, 32, -1.5), (1.5, 4, 2))
    box(thumb, (8, 30.5, -2), (1.5, 2, 1.5))
    box(nails, (8, 30.5, -2.5), (1.5, 1, .5))
    mirror(thumb)
    mirror(nails)
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.exile_frontier.anu",
                        "texture_width": 64, "texture_height": 64,
                        "visible_bounds_width": 9, "visible_bounds_height": 9,
                        "visible_bounds_offset": [0, 3.5, 0]}, "bones": BONES}]}


def rotate(point, pivot, angles):
    """GeckoLib's Bedrock cube transform, matching tools/textures/geo_preview.py."""
    x, y, z = (v - p for v, p in zip(point, pivot))
    rx, ry, rz = (math.radians(v * s) for v, s in zip(angles, (-1, 1, -1)))
    y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
    x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    return [x + pivot[0], y + pivot[1], z + pivot[2]]


def corners(cube):
    for point in itertools.product(*( (o, o + s) for o, s in zip(cube["origin"], cube["size"]) )):
        yield rotate(point, cube["pivot"], cube["rotation"]) if "rotation" in cube else point


def validate(geometry, materials):
    bones = geometry["minecraft:geometry"][0]["bones"]
    indexed = {b["name"]: b for b in bones}
    assert len(indexed) == len(bones), "duplicate bone"
    for name, (parent, pivot) in REQUIRED.items():
        assert name in indexed, name
        assert indexed[name].get("parent") == parent, name
        assert indexed[name]["pivot"] == pivot, name
    print(f"PASS required bones: {len(REQUIRED)} (parents and pivots)")
    ramps = {"tar_linen", "beaten_gold", "mummy_hide", "soul_glow", "bone", "linen", "rope", "gold", "ink"}
    finishes = {"seams", "stitching", "chipped", "soot", "rivets", "glow"}
    all_points, disc_points, beam_points = [], [], []
    area, count, mirrors = 0, 0, 0
    for b in bones:
        name = b["name"]
        assert b.get("rotation", [0, 0, 0]) == [0, 0, 0]
        seen = {name}
        parent = b.get("parent")
        while parent is not None:
            assert parent in indexed and parent not in seen, name
            seen.add(parent)
            parent = indexed[parent].get("parent")
        cubes = b.get("cubes", [])
        if not cubes:
            continue
        assert name in materials
        assert materials[name]["material"] in ramps
        assert set(materials[name]["finish"]) <= finishes
        if "cracks" in materials[name]:
            assert materials[name]["cracks"] == "wound"
        mirrored = name.endswith("_r")
        if mirrored:
            twin = indexed[name[:-2] + "_l"]
            assert b == reflect(twin), name
            assert materials[name] == materials[twin["name"]], name
            mirrors += 1
        for c in cubes:
            assert set(c) <= {"origin", "size", "uv", "rotation", "pivot"}
            assert c["uv"] == [0, 0]
            assert len(c["origin"]) == len(c["size"]) == 3
            assert all(math.isfinite(v) and v * 2 == round(v * 2) for v in c["origin"] + c["size"])
            assert all(v > 0 for v in c["size"])
            w, h, d = c["size"]
            if not mirrored:
                area += 2 * w * d + 2 * h * (w + d)
            pts = list(corners(c))
            all_points.extend(pts)
            if "disc" in seen:
                disc_points.extend(pts)
            if "beam" in seen and "chain_l" not in seen and "chain_r" not in seen:
                beam_points.extend(pts)
            count += 1
    lo = [min(p[i] for p in all_points) for i in range(3)]
    hi = [max(p[i] for p in all_points) for i in range(3)]
    assert lo[1] >= 4
    assert max(p[1] for p in disc_points) == 114
    assert min(p[0] for p in beam_points) == -50
    assert max(p[0] for p in beam_points) == 50
    assert area < 150000
    assert 200 <= count <= 300, count
    print(f"PASS exact mirrored cube bones: {mirrors}")
    print(f"PASS sheet area excluding mirrored right twins: {area:g} < 150000")
    print(f"PASS rest extent: min {lo}, max {hi}; disc top 114; beam x [-50, 50]")
    print(f"PASS cube count: {count} (200-300)")
    validate_idle(indexed)


def validate_idle(indexed):
    animation = json.loads((HERE / "anu.animation.json").read_text())
    assert animation["format_version"] == "1.8.0"
    assert set(animation["animations"]) == {"animation.anu.idle"}
    idle = animation["animations"]["animation.anu.idle"]
    assert idle["loop"] is True and idle["animation_length"] == 3.0
    for name, channels in idle["bones"].items():
        assert name in indexed
        for frames in channels.values():
            assert frames["0.0"] == frames["3.0"], (name, "loop seam")
            assert all(0 <= float(t) <= 3 for t in frames)
            assert all(len(v) == 3 and all(math.isfinite(n) for n in v) for v in frames.values())
    beam = idle["bones"]["beam"]["rotation"]
    for side in ("l", "r"):
        chain = idle["bones"]["chain_" + side]["rotation"]
        pan = idle["bones"]["pan_" + side]["rotation"]
        for t in beam:
            assert beam[t][2] + chain[t][2] + pan[t][2] == 0
    bob = idle["bones"]["root"]["position"]
    assert max(v[1] for v in bob.values()) == 1 and min(v[1] for v in bob.values()) == -1
    assert max(abs(v[2]) for v in beam.values()) == 2
    print("PASS idle: 3.0s seamless loop, +/-1px bob, +/-2deg beam, level pans")


def main():
    geometry = build()
    validate(geometry, MATERIALS)
    for name, payload in (("anu_chatgpt.geo.json", geometry), ("anu_chatgpt.materials.json", MATERIALS)):
        (HERE / name).write_text(json.dumps(payload, indent=2) + "\n")
    validate(json.loads((HERE / "anu_chatgpt.geo.json").read_text()),
             json.loads((HERE / "anu_chatgpt.materials.json").read_text()))


if __name__ == "__main__":
    main()
