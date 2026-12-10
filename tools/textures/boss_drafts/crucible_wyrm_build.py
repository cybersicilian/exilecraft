#!/usr/bin/env python3
"""Crucible Wyrm shape draft from crucible_wyrm_raw.png and boss 17's Model.

Run from any directory: python3 crucible_wyrm_build.py
Writes only this boss's geo, materials and animation JSON beside this script.

Done criteria / plan:
1. Build a hollow crucible head, eighteen instanced beads and a tapered paddle.
2. Check exact hooks, half-pixel boxes, shared skins, counts and sheet budget.
3. Check a closed two-second idle, positive jaw opening and phased fin sway.

The model brief's y-up layout overrides the design document's older y-down
schematic. At rest the chain is straight: the renderer owns the swimming path.
The concept's hollow spout, bright throat/key, crown sail and open handles are
retained. All shapes are unrotated boxes; rounding comes from stepped outlines.
UVs are placeholders for geo_paint.py, not a ready-to-install texture atlas.
No Gradle, git, game integration or other bosses' files are touched.
"""
from __future__ import annotations

import copy
import json
import math
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from geo_rig import bone, geometry, write  # noqa: E402

ROLES = ("collar", "lug_l", "lug_r", "shell", "core", "neck", "fin")
REQUIRED = {
    "root": (None, [0, 0, 0]),
    "head": ("root", [0, 18, 0]),
    "jaw": ("head", [0, 8, -14]),
    "throat": ("head", [0, 16, -16]),
    "key": ("throat", [0, 14, -21]),
    "eyes": ("head", [0, 24, -36]),
    "crest": ("head", [0, 30, -18]),
    "crest_glow": ("crest", [0, 30, -18]),
    "collar": ("head", [0, 18, -2]),
    "lug_l": ("collar", [22, 18, -2]),
    "lug_r": ("collar", [-22, 18, -2]),
    "tail_a": ("bead_18", [0, 18, 580]),
    "tail_b": ("tail_a", [0, 18, 600]),
    "fluke": ("tail_b", [0, 18, 616]),
    "fluke_glow": ("fluke", [0, 18, 616]),
}
for number in range(1, 19):
    name = f"bead_{number:02}"
    start = 4 + 32 * (number - 1)
    REQUIRED[name] = ("root" if number == 1 else f"bead_{number - 1:02}",
                      [0, 18, start])
    for role in ROLES:
        joint = [0, 18, start]
        if role in ("lug_l", "lug_r"):
            joint = [18 if role == "lug_l" else -18, 18, start + 2]
        elif role == "fin":
            joint = [0, 34, start + 16]
        REQUIRED[f"{name}_{role}"] = (name, joint)


def box(x, y, z, w, h, d):
    return {"origin": [x, y, z], "size": [w, h, d], "uv": [0, 0]}


def mirror(cubes):
    result = copy.deepcopy(cubes)
    for cube in result:
        cube["origin"][0] = -cube["origin"][0] - cube["size"][0]
    return result


def build():
    bones, materials = [], {}

    def add(name, cubes=(), material=None, finish=(), cracks="none",
            parent=None, pivot=None, same=None):
        par, joint = REQUIRED.get(name, (parent, pivot))
        assert joint is not None, name
        bones.append(bone(name, par, joint, list(cubes)))
        if same:
            materials[name] = {"same": same}
        elif cubes:
            materials[name] = {"material": material, "finish": list(finish),
                               "cracks": cracks}

    add("root")
    # Hollow bowl: terraces meet at their boundaries, leaving its top open.
    skull = [box(-12, 16, -28, 24, 2, 22)]
    for x, y, z, w, h, d in (
        (12, 16, -28, 3, 5, 22), (15, 19, -30, 3, 6, 26),
        (18, 23, -32, 2, 5, 28), (12, 9, -28, 3, 7, 22),
    ):
        skull.extend([box(x, y, z, w, h, d), box(-x - w, y, z, w, h, d)])
    skull += [box(-12, 18, -8, 24, 6, 4), box(-15, 24, -6, 30, 4, 2),
              box(-12, 18, -31, 24, 3, 3), box(-15, 21, -34, 30, 3, 3),
              box(-17, 24, -36, 34, 4, 2),
              box(-16, 16, -36, 8, 6, 6), box(8, 16, -36, 8, 6, 6)]
    # Low cheek supports bracket the mouth instead of filling its opening.
    for sign in (-1, 1):
        for level in range(3):
            x = 12 + 2 * level
            skull.append(box(x if sign > 0 else -x - 2, 4 + 3 * level,
                             -28 - 2 * level, 2, 5, 14 + 2 * level))
    add("head", skull, "cinderbloom", ("clear", "gel", "frost"), "glass")

    # Rectangular stepped rim in eight pieces: genuinely open crucible aperture.
    rim = [box(-16, 28, -36, 32, 3, 3), box(-16, 28, -4, 32, 3, 4),
           box(-20, 28, -30, 3, 3, 24), box(17, 28, -30, 3, 3, 24),
           box(-19, 28, -33, 3, 3, 3), box(16, 28, -33, 3, 3, 3),
           box(-19, 28, -6, 3, 3, 3), box(16, 28, -6, 3, 3, 3)]
    add("rim", rim, "blackened_iron", ("soot", "worn"), "split",
        parent="head", pivot=[0, 28, -18])
    rivets = [box(x, 29, z, 1.5, 1.5, 0.5)
              for z in (-36.5, 0) for x in (-13, -5, 3.5, 11.5)]
    rivets += [box(x, 29, z, 0.5, 1.5, 1.5)
               for x in (-20.5, 20) for z in (-25, -12)]
    add("rim_rivets", rivets, "blackened_iron", ("worn",), "split",
        parent="head", pivot=[0, 29, -18])

    # A pouring trough, open at its top; the nose is not a solid rectangular beak.
    spout = [box(-11, 22, -48, 22, 2, 12),
             box(-14, 24, -44, 3, 6, 8), box(11, 24, -44, 3, 6, 8),
             box(-12, 24, -48, 2, 4, 4), box(10, 24, -48, 2, 4, 4),
             box(-14, 22, -40, 3, 2, 4), box(11, 22, -40, 3, 2, 4)]
    add("spout", spout, "cinderbloom", ("clear", "frost"), "glass",
        parent="head", pivot=[0, 26, -36])
    add("spout_underside", [box(-9, 20, -46, 18, 2, 8),
                             box(-11, 21, -40, 22, 1, 4)], "cinderite",
        ("soot", "chipped"), "glass", parent="head", pivot=[0, 22, -36])

    jaw = [box(-12, 2, -34, 24, 2, 18), box(-16, 4, -32, 32, 4, 16),
           box(-12, 4, -36, 24, 4, 4), box(-16, 6, -32, 2, 3, 14),
           box(14, 6, -32, 2, 3, 14), box(-12, 6, -36, 24, 3, 2)]
    add("jaw", jaw, "slag", ("chipped", "worn"), "split")
    teeth = [box(x, 9, -35, 2, h, 2)
             for x, h in ((-11, 2), (-6, 3), (-1, 2), (4, 3), (9, 2))]
    teeth += [box(x, 9, z, 2, h, 2)
              for x in (-15, 13) for z, h in ((-29, 2), (-23, 3))]
    add("jaw_shards", teeth, "cinderbloom", ("clear", "frost"), "glass",
        parent="jaw", pivot=[0, 8, -14])
    hinges = [box(16, 6, -18, 2, 6, 6), box(18, 7, -17, 1, 4, 4)]
    add("jaw_hinge_l", hinges, "blackened_iron", ("rivets", "worn"), "split",
        parent="jaw", pivot=[17, 8, -14])
    add("jaw_hinge_r", mirror(hinges), parent="jaw", pivot=[-17, 8, -14],
        same="jaw_hinge_l")
    add("throat", [box(-12, 8, -16, 24, 16, 1),
                   box(-10, 8, -29, 20, 1, 13),
                   box(-12, 9, -27, 2, 2, 11), box(10, 9, -27, 2, 2, 11),
                   box(-8, 10, -17, 16, 12, 1)], "ember", ("glow", "hot"))
    add("key", [box(-3, 11, -24, 6, 6, 6)], "ember", ("hot", "glow"))
    # Place the eye slits under the projecting lip so they remain visible head-on.
    add("eyes", [box(8, 17, -37, 6, 4, 1), box(-14, 17, -37, 6, 4, 1)],
        "ember", ("hot", "glow"))
    add("eye_brows", [box(-15, 21, -37, 8, 1.5, 1),
                      box(7, 21, -37, 8, 1.5, 1)], "cinderite", ("soot",),
        parent="head", pivot=[0, 21, -36])

    # A continuous sail with a stepped upper edge, matching the concept crown.
    crest = [box(-2, 30, -34, 4, 5, 6), box(-2, 30, -28, 4, 10, 6),
             box(-2, 30, -22, 4, 16, 8), box(-2, 30, -14, 4, 11, 6),
             box(-2, 30, -8, 4, 6, 6)]
    add("crest", crest, "cinderbloom", ("clear", "frost"), "glass")
    edges = [box(-2, c["origin"][1] + c["size"][1] - 1,
                 c["origin"][2], 4, 1, c["size"][2]) for c in crest]
    # Replace the upper texel of each sail column rather than overlap a face.
    for cube in crest:
        cube["size"][1] -= 1
    add("crest_glow", edges, "ember", ("glow", "hot"))

    collar = [box(-22, 2, -4, 44, 3, 4), box(-22, 31, -4, 44, 3, 4),
              box(-22, 5, -4, 3, 26, 4), box(19, 5, -4, 3, 26, 4)]
    collar += [box(x, y, -4.5, 2, 2, 0.5)
               for x in (-20, 18) for y in (7, 27)]
    add("collar", collar, "blackened_iron", ("rivets", "soot", "worn"), "split")
    handles = [box(22, 14, -4, 6, 2, 4), box(26, 16, -4, 2, 4, 4),
               box(22, 20, -4, 6, 2, 4)]
    add("lug_l", handles, "blackened_iron", ("worn",), "split")
    add("lug_r", mirror(handles), same="lug_l")
    add("head_neck", [box(-6, 12, 0, 12, 12, 4)], "ember", ("glow",),
        parent="head", pivot=[0, 18, 0])

    # Author one bead: all later roles share its UVs in exactly the same order.
    template = {
        "collar": [box(-18, 0, 0, 36, 2, 4), box(-18, 34, 0, 36, 2, 4),
                   box(-18, 2, 0, 2, 32, 4), box(16, 2, 0, 2, 32, 4)]
                  + [box(x, y, -0.5, 1.5, 1.5, 0.5)
                     for x in (-16.5, 15) for y in (4, 30.5)],
        "lug_l": [box(18, 14, 0, 6, 2, 4), box(22, 16, 0, 2, 4, 4),
                  box(18, 20, 0, 6, 2, 4)],
        "shell": [box(-14, 4, 6, 28, 28, 20), box(-16, 6, 8, 32, 24, 16),
                  box(-12, 2, 8, 24, 32, 16), box(-12, 6, 4, 24, 24, 2),
                  box(-12, 6, 26, 24, 24, 2)],
        "core": [box(-10, 8, 7, 20, 20, 18), box(-12, 10, 9, 24, 16, 14),
                 box(-8, 6, 9, 16, 24, 14)],
        "neck": [box(-6, 12, 28, 12, 12, 4)],
        "fin": [box(-1, 34, 8, 2, 4, 4), box(-1, 34, 12, 2, 8, 4),
                box(-1, 34, 16, 2, 10, 4), box(-1, 34, 20, 2, 6, 4)],
    }
    template["lug_r"] = mirror(template["lug_l"])
    specs = {
        "collar": ("blackened_iron", ("rivets", "soot", "worn"), "split"),
        "lug_l": ("blackened_iron", ("worn",), "split"),
        "shell": ("cinderbloom", ("clear", "gel", "frost"), "glass"),
        "core": ("ember", ("glow",), "none"),
        "neck": ("ember", ("glow",), "none"),
        "fin": ("cinderbloom", ("clear", "frost"), "glass"),
    }
    for number in range(1, 19):
        name, start = f"bead_{number:02}", 4 + 32 * (number - 1)
        add(name)
        for role in ROLES:
            cubes = copy.deepcopy(template[role])
            for cube in cubes:
                cube["origin"][2] += start
            target = f"bead_01_{role}" if number > 1 else (
                "bead_01_lug_l" if role == "lug_r" else None)
            spec = specs.get(role, (None, (), "none"))
            add(f"{name}_{role}", cubes, *spec, same=target)

    # Smaller stepped glass beads terminate in a thin upright paddle.
    add("tail_a", [box(-10, 8, 582, 20, 20, 16), box(-12, 10, 584, 24, 16, 12),
                   box(-8, 6, 584, 16, 24, 12), box(-8, 10, 580, 16, 16, 2),
                   box(-8, 10, 598, 16, 16, 2)],
        "cinderbloom", ("clear", "gel", "frost"), "glass")
    add("tail_a_core", [box(-7, 11, 584, 14, 14, 12)], "ember", ("glow",),
        parent="tail_a", pivot=[0, 18, 580])
    add("tail_a_band", [box(-12, 6, 580, 24, 2, 2), box(-12, 28, 580, 24, 2, 2),
                        box(-12, 8, 580, 2, 20, 2), box(10, 8, 580, 2, 20, 2)],
        "blackened_iron", ("rivets", "worn"), "split",
        parent="tail_a", pivot=[0, 18, 580])
    add("tail_b", [box(-6, 12, 602, 12, 12, 12), box(-8, 14, 604, 16, 8, 8),
                   box(-4, 10, 604, 8, 16, 8), box(-4, 14, 600, 8, 8, 2),
                   box(-4, 14, 614, 8, 8, 2)],
        "cinderbloom", ("clear", "gel", "frost"), "glass")
    add("tail_b_core", [box(-4, 14, 603, 8, 8, 10)], "ember", ("glow",),
        parent="tail_b", pivot=[0, 18, 600])
    add("tail_b_band", [box(-8, 10, 600, 16, 2, 2), box(-8, 24, 600, 16, 2, 2),
                        box(-8, 12, 600, 2, 12, 2), box(6, 12, 600, 2, 12, 2)],
        "blackened_iron", ("rivets", "worn"), "split",
        parent="tail_b", pivot=[0, 18, 600])
    # Non-overlapping sail columns, with their glowing top and bottom borders.
    paddle = [box(-1, y + 1, z, 2, h - 2, d)
              for z, y, h, d in ((616, 14, 8, 4), (620, 10, 16, 4),
                                 (624, 6, 24, 8), (632, 10, 16, 4))]
    add("fluke", paddle, "cinderbloom", ("clear", "frost"), "glass")
    borders = [box(-1, y, z, 2, 1, d)
               for z, low, height, d in ((616, 14, 8, 4), (620, 10, 16, 4),
                                         (624, 6, 24, 8), (632, 10, 16, 4))
               for y in (low, low + height - 1)]
    add("fluke_glow", borders, "ember", ("glow", "hot"))
    return geometry("crucible_wyrm", bones, 48, 8, 2), materials


def idle():
    # Numeric samples work in GeckoLib and in the repository preview tool.
    # 0.35 radians of delay per bead matches the documented swimming wave.
    channels = {"jaw": {"rotation": {}},
                **{f"bead_{n:02}_fin": {"rotation": {}} for n in range(1, 19)}}
    for step in range(41):
        t = step / 20
        key = f"{t:.2f}"
        channels["jaw"]["rotation"][key] = [round(2 - 2 * math.cos(math.pi * t), 5), 0, 0]
        for number in range(1, 19):
            phase = (number - 1) * 0.35
            sway = round(6 * math.sin(math.pi * t - phase), 5)
            channels[f"bead_{number:02}_fin"]["rotation"][key] = [0, 0, sway]
    return {"format_version": "1.8.0", "animations": {
        "animation.crucible_wyrm.idle": {
            "loop": True, "animation_length": 2, "bones": channels}}}


def validate(source, materials, animation):
    geo = source["minecraft:geometry"][0]
    bones = {b["name"]: b for b in geo["bones"]}
    assert len(bones) == len(geo["bones"]), "duplicate bone names"
    for name, (parent, pivot) in REQUIRED.items():
        assert name in bones, f"missing {name}"
        assert bones[name].get("parent") == parent, name
        assert bones[name]["pivot"] == pivot, name
    assert not bones["head"].get("rotation"), "head must face north"
    assert source["format_version"] == "1.12.0"
    assert geo["description"] == geometry("crucible_wyrm", [], 48, 8, 2)["minecraft:geometry"][0]["description"]
    for name, b in bones.items():
        assert not b.get("rotation"), f"axis-aligned rest pose: {name}"
        assert all(v * 2 == round(v * 2) for v in b["pivot"]), name
        seen, at = set(), name
        while at is not None:
            assert at not in seen and at in bones, f"invalid hierarchy: {name}"
            seen.add(at)
            at = bones[at].get("parent")
    print(f"PASS hooks: {len(REQUIRED)} required bones; hierarchy and pivots valid")

    def sizes(name):
        return [cube["size"] for cube in bones[name].get("cubes", [])]

    for number in range(1, 19):
        name = f"bead_{number:02}"
        assert not bones[name].get("cubes"), name
        for role in ROLES:
            part = f"{name}_{role}"
            if number > 1:
                target = f"bead_01_{role}"
                assert sizes(part) == sizes(target), part
                assert materials[part] == {"same": target}, part
        assert 16 <= sum(len(sizes(f"{name}_{r}")) for r in ROLES) <= 30
    for name in bones:
        if name.endswith("_r"):
            target = name[:-2] + "_l"
            assert sizes(name) == sizes(target), name
            assert bones[name]["cubes"] == mirror(bones[target]["cubes"]), name
            at, seen = name, set()
            while "same" in materials[at]:
                assert at not in seen, name
                seen.add(at)
                at = materials[at]["same"]
            assert at == ("bead_01_lug_l" if name.startswith("bead_") else target)
    print("PASS shared skins: 17 x 7 bead parts and every mirrored right handle")

    ramps = {"cinderbloom", "ember", "blackened_iron", "slag", "cinderite", "ink"}
    finishes = {"clear", "gel", "frost", "glow", "hot", "rivets", "seams", "soot",
                "chipped", "worn"}
    total, count = 0, 0
    low, high = [math.inf] * 3, [-math.inf] * 3
    for name, b in bones.items():
        cubes = b.get("cubes", [])
        if cubes:
            assert name in materials, name
            at, visited = name, set()
            while "same" in materials[at]:
                assert at not in visited, name
                visited.add(at)
                target = materials[at]["same"]
                assert sizes(at) == sizes(target), name
                at = target
            spec = materials[at]
            assert spec["material"] in ramps, name
            assert set(spec["finish"]) <= finishes, name
            assert spec["cracks"] in {"glass", "split", "none"}, name
            if name.endswith("_shell") or name in ("crest", "fluke"):
                assert spec["cracks"] == "glass" and "clear" in spec["finish"], name
            if name.endswith(("_core", "_neck")):
                assert spec["cracks"] == "none" and "glow" in spec["finish"], name
        for cube in cubes:
            assert set(cube) == {"origin", "size", "uv"}, name
            assert cube["uv"] == [0, 0], name
            assert all(v > 0 and v * 2 == round(v * 2) for v in cube["size"]), name
            assert all(v * 2 == round(v * 2) for v in cube["origin"]), name
            assert cube["origin"][1] >= 0, name
            w, h, d = cube["size"]
            if "same" not in materials[name]:
                total += 2 * w * d + 2 * h * (w + d)
            for axis in range(3):
                low[axis] = min(low[axis], cube["origin"][axis])
                high[axis] = max(high[axis], cube["origin"][axis] + cube["size"][axis])
            count += 1
    assert total < 200000, total
    assert 670 <= high[2] - low[2] <= 710, (low, high)
    print(f"PASS sheet: {total:g} / 200000 model-pixel texels, shared bones excluded")
    print(f"PASS extent: {low} .. {high}; length {high[2] - low[2]:g} px; {count} cubes")

    def under(name, ancestor):
        while name is not None:
            if name == ancestor:
                return True
            name = bones[name].get("parent")
        return False

    head_count = sum(len(b.get("cubes", [])) for n, b in bones.items() if under(n, "head"))
    tail_count = sum(len(b.get("cubes", [])) for n, b in bones.items() if under(n, "tail_a"))
    assert 80 <= head_count <= 140, head_count
    assert 20 <= tail_count <= 40, tail_count
    bead_count = sum(len(sizes(f"bead_01_{r}")) for r in ROLES)
    print(f"PASS fidelity: head {head_count}; each bead {bead_count}; tail {tail_count} cubes")

    assert animation["format_version"] == "1.8.0"
    assert set(animation["animations"]) == {"animation.crucible_wyrm.idle"}
    clip = animation["animations"]["animation.crucible_wyrm.idle"]
    assert clip["loop"] is True and clip["animation_length"] == 2
    assert set(clip["bones"]) == {"jaw", *(f"bead_{n:02}_fin" for n in range(1, 19))}
    for name, channel in clip["bones"].items():
        keys = channel["rotation"]
        assert keys["0.00"] == keys["2.00"], f"loop seam: {name}"
        assert len(keys) == 41
        for t, value in keys.items():
            if name == "jaw":
                expected = [round(2 - 2 * math.cos(math.pi * float(t)), 5), 0, 0]
            else:
                number = int(name.split("_")[1])
                expected = [0, 0, round(6 * math.sin(math.pi * float(t) - (number - 1) * 0.35), 5)]
            assert value == expected, name
    assert clip["bones"]["jaw"]["rotation"]["1.00"] == [4, 0, 0]
    # Positive GeckoLib X tips the jaw's front downward; at maximum opening
    # its lowest front corner remains over the ground (hinge at y=8, z=-14).
    assert 8 + (2 - 8) * math.cos(math.radians(4)) - 20 * math.sin(math.radians(4)) > 0
    print("PASS idle: 2 s loop; jaw 0..4 degrees; 18 fins +/-6 degrees, phased 0.35 rad")


def main():
    source, materials = build()
    animation = idle()
    validate(source, materials, animation)
    files = {"crucible_wyrm.geo.json": source,
             "crucible_wyrm.materials.json": materials,
             "crucible_wyrm.animation.json": animation}
    # Round-trip all three before replacing any output.
    for data in files.values():
        assert json.loads(json.dumps(data, allow_nan=False)) == data
    write(str(HERE), files)


if __name__ == "__main__":
    main()
