#!/usr/bin/env python3
"""Build the Arc Tyrant's shape-first Bedrock / GeckoLib 4 drafts.

Reference: arc_tyrant_raw.png, generated once with built-in image_gen on
2026-12-09 using arc_tyrant_prompt.txt's concept and the user's three-view layout.
The image is reference only: this script generates geometry, never image art.

Done criteria / plan:
1. Preserve the sheet's crown, five coil ridges, glazed joints and forked claws.
2. Emit only the three requested JSON drafts; validate hooks, mirrored skins,
   half-pixel sizes, 180..300 cubes, y=0..122 and surface budget <160000.
3. Check a two-second looping idle with phased tails and opening claw prongs.

Run: python3 arc_tyrant_build.py
No Gradle, git, texture painting, integration, or other files are involved.
UVs intentionally remain [0, 0] for the pack's later repack/paint pass.
The model is unpainted and has not been accepted in-game.
"""
from __future__ import annotations

from copy import deepcopy
import json
import math
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from geo_build import cube  # noqa: E402 -- canonical half-pixel box helper

COPPER = {"material": "copper", "finish": ["verdigris", "rivets", "seams"]}
CLAY = {"material": "fired_clay", "finish": ["chipped", "frost"]}
ENAMEL = {"material": "enamel", "finish": ["chipped", "frost"]}
STEEL = {"material": "steel", "finish": ["worn"]}
PATINA = {"material": "verdigris", "finish": ["worn"]}
SLATE = {"material": "storm_cloud", "finish": ["seams"], "cracks": "split"}
GLOW = {"material": "resonance", "finish": ["glow"], "cracks": "none"}


class Draft:
    def __init__(self):
        self.bones = []
        self.materials = {}

    def add(self, name, parent, pivot, boxes=(), look=None):
        b = {"name": name, "pivot": list(pivot)}
        if parent is not None:
            b["parent"] = parent
        if boxes:
            b["cubes"] = list(boxes)
        self.bones.append(b)
        if look is not None:
            self.materials[name] = deepcopy(look)
        return b

    def detail(self, name, parent, pivot, boxes, look):
        return self.add(name, parent, pivot, boxes, look)


def tail(d):
    d.add("root", None, (0, 0, 0))
    # Offsets overlap vertically: a connected zigzag, never a smooth cone.
    paths = {
        "tail_3": ("root", 0, [
            ((0, 1, 0), (0.5, 2, 0.5)), ((0.5, 3, 0), (1.5, 3, 1.5)),
            ((-0.5, 6, 0.5), (2, 4, 2)), ((0.5, 9, -0.5), (2.5, 4, 2.5)),
            ((-0.5, 12, 0), (3, 4, 3)), ((0.5, 15.5, 0), (4, 5, 4)),
            ((-2, 13.5, 1), (1, 3, 1))]),
        "tail_2": ("tail_3", 18, [
            ((0.5, 20, 0), (4, 4, 4)), ((-1, 23, 0.5), (4, 4, 4)),
            ((0.5, 26, -0.5), (4.5, 4, 4.5)), ((-0.5, 29, 0.5), (5, 4, 5)),
            ((1, 32, 0), (5, 4, 5)), ((0, 36, 0), (6, 4, 6)),
            ((-3, 30, 1), (1, 4, 1))]),
        "tail_1": ("tail_2", 38, [
            ((0, 40, 0), (6, 4, 6)), ((1, 43, -0.5), (6, 4, 6)),
            ((-0.5, 46, 0.5), (6.5, 4, 6.5)), ((0.5, 49, 0), (7, 4, 7)),
            ((-0.5, 52, -0.5), (7, 4, 7)), ((0, 56, 0), (8, 4, 8)),
            ((3.5, 47, 1), (1, 4, 1))]),
    }
    for name, (parent, y, path) in paths.items():
        d.add(name, parent, (0, y, 0), [cube(p, s) for p, s in path], GLOW)
    d.detail("tail_collar", "tail_1", (0, 56.5, 0),
             [cube((0, 56.5, 0), (12, 3, 12))], COPPER)
    d.detail("tail_collar_bolts", "tail_collar", (0, 56.5, 0),
             [cube((x, 56.5, z), (1, 1, 0.5)) for x in (-4, 4) for z in (-6.25, 6.25)], STEEL)


def torso(d):
    # Broad bottom of the terminal bell, visibly stepped in towards the chest.
    d.add("skirt", "tail_1", (0, 58, 0), [
        cube((0, 59, 0), (14, 2, 10)), cube((0, 62, 0), (18, 4, 14)),
        cube((0, 64, 0), (14, 2, 10)), cube((0, 65, 0), (10, 2, 8)),
        cube((0, 60.5, -7.5), (18, 1, 1)), cube((0, 60.5, 7.5), (18, 1, 1)),
        cube((-9.5, 60.5, 0), (1, 1, 14)), cube((9.5, 60.5, 0), (1, 1, 14))], COPPER)
    d.add("chest", "skirt", (0, 64, 0), [cube((0, 77, 0), (22, 26, 14))], SLATE)
    windings = []
    for y in (67, 72, 77, 82, 87):
        # Four non-coplanar strips per ridge: the dark core shows in each groove.
        windings.extend([cube((0, y, -7.5), (24, 2, 1)), cube((0, y, 7.5), (24, 2, 1)),
                         cube((-11.5, y, 0), (1, 2, 14)), cube((11.5, y, 0), (1, 2, 14))])
    d.add("coil", "chest", (0, 77, 0), windings, {**COPPER, "cracks": "split"})
    d.detail("coil_bindings", "chest", (0, 77, 0),
             [cube((x, 77, 8.5), (2, 26, 1)) for x in (-7, 7)], COPPER)
    d.detail("chest_bolts", "chest", (0, 77, 0),
             [cube((x, y, -7.5), (1, 1, 1)) for y in (65, 89) for x in (-8, 0, 8)], STEEL)
    d.detail("chest_patina", "chest", (0, 77, 0),
             [cube((x, 69.5, -7.5), (2, 1, 0.5)) for x in (-8, 8)], PATINA)
    d.add("yoke", "chest", (0, 90, 0), [cube((0, 92, 0), (40, 4, 6)),
          cube((-15, 92, -3.5), (5, 5, 1)), cube((15, 92, -3.5), (5, 5, 1))], COPPER)
    d.detail("yoke_bolts", "yoke", (0, 92, 0),
             [cube((x, 92, z), (2, 2, 1)) for x in (-15, 15) for z in (-4.5, 3.5)], STEEL)
    d.detail("yoke_patina", "yoke", (0, 92, 0),
             [cube((x, 91, -3.5), (3, 1, 0.5)) for x in (-9, 9)], PATINA)


def head_and_neck(d):
    d.add("neck", "chest", (0, 92, 0), [cube((0, 98, 0), (4, 12, 4))], COPPER)
    discs, bands = [], []
    for y in (94, 98, 102):
        discs.extend([cube((0, y, 0), (10, 2, 8)), cube((0, y, 0), (8, 2, 10)),
                      cube((0, y + 1.5, 0), (6, 1, 6))])
        bands.extend([cube((0, y + 0.5, 0), (10.5, 1, 6)),
                      cube((0, y + 0.5, 0), (6, 1, 10.5))])
    d.detail("neck_porcelain", "neck", (0, 98, 0), discs, CLAY)
    d.detail("neck_bands", "neck", (0, 98, 0), bands, ENAMEL)
    d.add("head", "neck", (0, 104, 0), [cube((0, 109, 0), (10, 8, 8)),
          cube((0, 109, 0), (8, 8, 10)), cube((0, 104.5, 0), (8, 1, 8))], SLATE)
    d.detail("head_rims", "head", (0, 109, 0),
             [cube((0, y, 0), (10, 1, 10)) for y in (105, 113.5)], COPPER)
    d.add("eye", "head", (0, 110, -5), [cube((0, 110, -5), (6, 1, 1))], GLOW)
    d.add("jaw", "head", (0, 106, -4), [cube((0, 106, -5), (8, 2, 2)),
          cube((-3, 107.5, -5), (2, 1, 2)), cube((3, 107.5, -5), (2, 1, 2))], STEEL)
    d.detail("head_bolts", "head", (0, 109, 0),
             [cube((x, y, -5.25), (1, 1, 0.5)) for x in (-4, 4) for y in (108, 112)], STEEL)


def crown(d):
    posts, collars, brackets = [], [], []
    for x in (-7.5, 7.5):
        for z in (-7.5, 7.5):
            posts.append(cube((x, 117, z), (2, 6, 2)))
            collars.extend(cube((x, y, z), (3, 1, 3)) for y in (114.5, 118.5))
            # Step from the small can's corners out to the four crown posts.
            brackets.append(cube((math.copysign(6, x), 114.5, math.copysign(6, z)), (4, 1, 4)))
    d.add("crown", "head", (0, 114, 0), posts + collars + brackets, COPPER)
    for i in range(8):
        theta = math.radians(45 * i)
        p = [round(12 * math.sin(theta), 3), 120, round(-12 * math.cos(theta), 3)]
        # Every box rotates about the segment centre, including its offset lamp.
        def box(offset, size):
            c = cube(tuple(a + b for a, b in zip(p, offset)), size)
            if i:
                c.update(pivot=p[:], rotation=[0, -45 * i, 0])
            return c
        spec = {**COPPER, "cracks": "split"}
        if i:
            spec["same"] = "crown_seg_0"
        d.add(f"crown_seg_{i}", "crown", p, [
            box((0, 0, 0), (10, 4, 4)), box((0, 1.5, 0), (8, 1, 5)),
            box((0, -1.5, 0), (8, 1, 5))], spec)
        d.add(f"crown_lamp_{i}", f"crown_seg_{i}", p,
              [box((0, 0, -2.25), (6, 1, 0.5))], GLOW)


def left_arm(d):
    d.add("left_arm", "yoke", (20, 90, 0), [cube((20, 74, 0), (8, 32, 4)),
          cube((20, 88, -2.5), (6, 4, 1))], COPPER)
    d.detail("left_shoulder_porcelain", "left_arm", (20, 90, 0), [
        cube((20, 87, 0), (8, 6, 6)), cube((20, 87, 0), (6, 6, 8)),
        cube((20, 90.5, 0), (4, 1, 4))], CLAY)
    d.detail("left_shoulder_bands", "left_arm", (20, 90, 0),
             [cube((20, y, 0), (8.5, 1, 8.5)) for y in (85, 89)], ENAMEL)
    d.detail("left_arm_bolts", "left_arm", (20, 90, 0),
             [cube((x, 81, -2.5), (1, 1, 1)) for x in (17, 23)], STEEL)
    d.detail("left_arm_patina", "left_arm", (20, 90, 0),
             [cube((18, 69, -2.5), (2, 6, 0.5))], PATINA)
    d.add("left_forearm", "left_arm", (20, 58, 0),
          [cube((20, 44, 0), (6, 28, 4))], COPPER)
    d.detail("left_elbow_porcelain", "left_forearm", (20, 58, 0), [
        cube((20, 56, 0), (8, 4, 6)), cube((20, 56, 0), (6, 4, 8)),
        cube((20, 58.5, 0), (4, 1, 4))], CLAY)
    d.detail("left_elbow_bands", "left_forearm", (20, 58, 0),
             [cube((20, y, 0), (8.5, 1, 8.5)) for y in (54.5, 57.5)], ENAMEL)
    d.detail("left_forearm_bolts", "left_forearm", (20, 58, 0),
             [cube((x, 32, -2.5), (1, 1, 1)) for x in (18, 22)], STEEL)
    d.detail("left_forearm_patina", "left_forearm", (20, 58, 0),
             [cube((21, 39, -2.5), (2, 4, 0.5))], PATINA)
    d.add("left_claw", "left_forearm", (20, 30, 0), [cube((20, 28, 0), (8, 4, 6)),
          cube((20, 28, -3.5), (7, 3, 1))], {**COPPER, "cracks": "split"})
    d.detail("left_claw_bolts", "left_claw", (20, 30, 0),
             [cube((x, 28, -4.5), (1, 1, 1)) for x in (17.5, 22.5)], STEEL)
    d.detail("left_claw_patina", "left_claw", (20, 30, 0),
             [cube((20, 27, 3.5), (4, 1, 0.5))], PATINA)
    for label, x in (("a", 17), ("b", 23)):
        d.add(f"left_prong_{label}", "left_claw", (x, 26, 0), [
            cube((x, 20, 0), (2, 12, 2)), cube((x, 14.5, 0), (1.5, 3, 1.5))], COPPER)
        d.add(f"left_tip_{label}", f"left_prong_{label}", (x, 13.5, 0), [
            cube((x, 13.5, 0), (3, 2, 2)), cube((x, 13.5, 0), (2, 3, 2)),
            cube((x, 13.5, 0), (2, 2, 3))], GLOW)
    d.detail("left_spark", "left_claw", (20, 13.5, 0), [
        cube((18.5, 13.5, 0), (2, 0.5, 0.5)), cube((20, 14, 0), (1, 1.5, 0.5)),
        cube((21.5, 14.5, 0), (2, 0.5, 0.5))], GLOW)


def mirror_arms(d):
    for b in list(d.bones):
        if not b["name"].startswith("left_"):
            continue
        r = deepcopy(b)
        r["name"] = b["name"].replace("left_", "right_", 1)
        r["parent"] = b["parent"].replace("left_", "right_", 1)
        r["pivot"][0] *= -1
        for c in r.get("cubes", []):
            c["origin"][0] = -c["origin"][0] - c["size"][0]
        d.bones.append(r)
        d.materials[r["name"]] = {"same": b["name"]}


def idle():
    bones = {}
    for name, phase in (("tail_3", 0), ("tail_2", 2 * math.pi / 3), ("tail_1", 4 * math.pi / 3)):
        bones[name] = {"rotation": {
            f"{i / 24:.6f}": [0, 0, round(6 * math.sin(math.pi * i / 24 + phase), 5)]
            for i in range(49)}}
    bones["crown"] = {"rotation": {"0.0": [0, 0, 0], "2.0": [0, 360, 0]}}
    for side, sign in (("left", 1), ("right", -1)):
        for prong, direction in (("a", 1), ("b", -1)):
            bones[f"{side}_prong_{prong}"] = {"rotation": {
                f"{i / 24:.6f}": [0, 0, round(sign * direction * (2 - 2 * math.cos(math.pi * i / 24)), 5)]
                for i in range(49)}}
    return {"format_version": "1.8.0", "animations": {
        "animation.arc_tyrant.idle": {"loop": True, "animation_length": 2.0, "bones": bones}}}


def validate(d, animation):
    by_name = {b["name"]: b for b in d.bones}
    assert len(by_name) == len(d.bones), "Duplicate bone"
    required = {
        "root": (None, [0, 0, 0]), "tail_3": ("root", [0, 0, 0]),
        "tail_2": ("tail_3", [0, 18, 0]), "tail_1": ("tail_2", [0, 38, 0]),
        "skirt": ("tail_1", [0, 58, 0]), "chest": ("skirt", [0, 64, 0]),
        "coil": ("chest", [0, 77, 0]), "yoke": ("chest", [0, 90, 0]),
        "neck": ("chest", [0, 92, 0]), "head": ("neck", [0, 104, 0]),
        "eye": ("head", [0, 110, -5]), "jaw": ("head", [0, 106, -4]),
        "crown": ("head", [0, 114, 0]),
    }
    for i in range(8):
        p = [round(12 * math.sin(math.radians(i * 45)), 3), 120,
             round(-12 * math.cos(math.radians(i * 45)), 3)]
        required[f"crown_seg_{i}"] = ("crown", p)
        required[f"crown_lamp_{i}"] = (f"crown_seg_{i}", p)
    for side, s in (("left", 1), ("right", -1)):
        for part, parent, y in (("arm", "yoke", 90), ("forearm", f"{side}_arm", 58),
                                ("claw", f"{side}_forearm", 30)):
            required[f"{side}_{part}"] = (parent, [20 * s, y, 0])
        for label, x in (("a", 17 * s), ("b", 23 * s)):
            required[f"{side}_prong_{label}"] = (f"{side}_claw", [x, 26, 0])
            required[f"{side}_tip_{label}"] = (f"{side}_prong_{label}", [x, 13.5, 0])
    for name, (parent, pivot) in required.items():
        b = by_name[name]
        assert b.get("parent") == parent and b["pivot"] == pivot, name
    print(f"PASS: {len(required)} required hooks, parents and pivots")
    area = count = mirrored = 0
    low, high = math.inf, -math.inf
    ramps = {"copper", "verdigris", "fired_clay", "enamel", "storm_cloud", "steel", "resonance"}
    for b in d.bones:
        name = b["name"]
        chain, at = set(), name
        while at is not None:
            assert at in by_name and at not in chain, f"Broken parent tree: {name}"
            chain.add(at)
            at = by_name[at].get("parent")
        spec = d.materials.get(name, {})
        if b.get("cubes"):
            assert spec and ("same" in spec or spec["material"] in ramps), name
        if "same" in spec:
            source = by_name[spec["same"]].get("cubes", [])
            assert [c["size"] for c in b["cubes"]] == [c["size"] for c in source], name
        if name.startswith("right_") and b.get("cubes"):
            twin = name.replace("right_", "left_", 1)
            assert spec == {"same": twin}, name
            for c, l in zip(b["cubes"], by_name[twin]["cubes"], strict=True):
                expected = deepcopy(l)
                expected["origin"][0] = -l["origin"][0] - l["size"][0]
                assert c == expected, name
            mirrored += 1
        for c in b.get("cubes", []):
            assert set(c) <= {"origin", "size", "uv", "pivot", "rotation"}, name
            assert c["uv"] == [0, 0] and len(c["origin"]) == len(c["size"]) == 3, name
            assert all(s > 0 and s * 2 == round(s * 2) for s in c["size"]), name
            if "rotation" in c:
                assert name.startswith("crown_") and c["rotation"][0] == c["rotation"][2] == 0
                assert "pivot" in c
            assert not any(b.get("rotation", [0, 0, 0])), "Extent assumes zero rest pose"
            w, h, depth = c["size"]
            if "same" not in spec:
                area += 2 * w * depth + 2 * h * (w + depth)
            low = min(low, c["origin"][1])
            high = max(high, c["origin"][1] + h)
            count += 1
    assert low == 0 and 120 <= high <= 124, (low, high)
    assert 180 <= count <= 300, count
    assert area < 160000, area
    for i in range(1, 8):
        assert d.materials[f"crown_seg_{i}"]["same"] == "crown_seg_0"
    for name in ("tail_3", "tail_2", "tail_1"):
        assert d.materials[name] == GLOW
    for name in ("head", "chest", "left_claw", "coil", "crown_seg_0"):
        assert d.materials[name]["cracks"] == "split"
    clip = animation["animations"]["animation.arc_tyrant.idle"]
    assert clip["loop"] is True and clip["animation_length"] == 2
    for name, channels in clip["bones"].items():
        assert name in by_name
        keys = channels["rotation"]
        assert min(map(float, keys)) == 0 and max(map(float, keys)) == 2
        values = list(keys.values())
        if name == "crown":
            assert values[-1] == [0, 360, 0]
        else:
            assert values[0] == values[-1], name
            limit = 6 if name.startswith("tail_") else 4
            assert max(abs(v[2]) for v in values) <= limit
    print(f"PASS: {mirrored} exactly mirrored right bones and reusable crown segments")
    print(f"PASS: sheet surface total {area:g} / 160000 model-pixel squares")
    print(f"PASS: extent y={low:g}..{high:g}; {count} cubes; {len(d.bones)} bones")
    print("PASS: box UVs, half-pixel sizes, material ramps and 2 s looping idle")


def main():
    assert (HERE / "arc_tyrant_raw.png").is_file(), "Concept sheet must be saved first"
    d = Draft()
    tail(d)
    torso(d)
    head_and_neck(d)
    crown(d)
    left_arm(d)
    mirror_arms(d)
    animation = idle()
    validate(d, animation)
    geometry = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.exile_frontier.arc_tyrant",
                        "texture_width": 64, "texture_height": 64,
                        "visible_bounds_width": 8, "visible_bounds_height": 9,
                        "visible_bounds_offset": [0, 4, 0]}, "bones": d.bones}]}
    for suffix, value in (("geo", geometry), ("materials", d.materials), ("animation", animation)):
        destination = HERE / f"arc_tyrant.{suffix}.json"
        destination.write_text(json.dumps(value, indent=2, allow_nan=False) + "\n")
        print(f"wrote {destination.name}")


if __name__ == "__main__":
    main()
