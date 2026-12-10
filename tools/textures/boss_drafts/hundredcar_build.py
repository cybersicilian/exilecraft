#!/usr/bin/env python3
"""Build the Hundredcar's shape-first GeckoLib head and reusable car.

Reference: hundredcar_raw.png, generated once with built-in image_gen,
1536x1024, 2026-12-09. Follow hundredcar_model_prompt.txt and
docs/bosses/30-hundredcar.md, Model. No image drawing occurs here.

Done criteria / execution plan:
1. Build layered, hollow shells, the six identical closed petals, and one car.
2. Check hooks, material inheritance, copies, symmetry, budgets and posed bounds.
3. Write just the two geometries, shared materials and one swim animation.

Run: PYTHONDONTWRITEBYTECODE=1 python3 hundredcar_build.py
UVs remain [0, 0] for the existing 2x painter. This is a shape draft; texture
painting, state-driven crown/lid opening, runtime integration and game acceptance
belong to the later pipeline. No Gradle or git operations are performed.
The requested 30-degree crown loop has an intentional phase reset at 2 s;
30 degrees is not a symmetry period of a six-petal (60-degree) crown.
"""
from __future__ import annotations

from copy import deepcopy
from itertools import product
import json
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from geo_build import cube  # noqa: E402
from geo_preview import transforms  # noqa: E402


def look(material, *finish, **extra):
    return {"material": material, "finish": list(finish), **extra}


PLATE = look("gunmetal", "seams", "rivets", "soot")
ORANGE = look("safety_orange", "chipped", "seams")
STEEL = look("steel", "seams")
DIRT = look("spoil", "soot")
RUBY = look("ruby_lens", "glow")
AMBER = look("amber_lamp", "glow")
HOT = look("ember", "glow")
DARK = look("ink", "soot")


class Draft:
    def __init__(self):
        self.bones = []
        self.materials = {}

    def add(self, name, parent, pivot, boxes=(), material=None, rotation=None):
        bone = {"name": name, "pivot": list(pivot)}
        if parent is not None:
            bone["parent"] = parent
        if rotation is not None:
            bone["rotation"] = list(rotation)
        if boxes:
            bone["cubes"] = list(boxes)
        self.bones.append(bone)
        if material is not None:
            self.materials[name] = deepcopy(material)
        return bone


HEAD_HOOKS = {
    "root": (None, [0, 0, 0]),
    "head": ("root", [0, 24, 8]),
    "crown": ("head", [0, 24, -24]),
    "maw": ("crown", [0, 24, -24]),
    "cutter": ("maw", [0, 24, -22]),
    "jaw_lower": ("head", [0, 6, -20]),
    "lens_eye": ("head", [0, 42, -22]),
    "vent_l": ("head", [24, 24, 10]),
    "vent_r": ("head", [-24, 24, 10]),
    **{f"petal_{i}": ("crown", [0, 24, -24]) for i in range(6)},
}
CAR_HOOKS = {
    "root": (None, [0, 0, 0]),
    "car_body": ("root", [0, 16, 0]),
    "car_hopper_lid": ("car_body", [0, 32, 8]),
    "car_lens_l": ("car_body", [16, 16, 0]),
    "car_lens_r": ("car_body", [-16, 16, 0]),
    "car_lamp": ("car_body", [12, 32, 8]),
    "car_drawbar": ("car_body", [0, 16, -10]),
    "car_cutter_folded": ("car_body", [0, 4, -10]),
}


def head_shell(d):
    d.add("root", None, (0, 0, 0))
    shell = []
    # Hollow wall panels: no solid front blocking the maw. Front flank walls
    # frame real vent apertures instead of burying the glow under armour.
    for z, length in ((-9.5, 29), (26, 28)):
        for y in (2, 46):
            shell.append(cube((0, y, z), (36, 4, length)))
        for x in (-22, 22):
            if z < 0:
                shell.extend([cube((x, 12, z), (4, 8, length)),
                              cube((x, 36, z), (4, 8, length)),
                              cube((x, 24, -22), (4, 16, 4))])
            else:
                shell.append(cube((x, 24, z), (4, 32, length)))
    # Short stepped shoulders bridge the walls while preserving deep grooves.
    for x in (-19, 19):
        for y in (6, 42):
            shell.append(cube((x, y, 9), (6, 4, 60)))
    shell.extend([cube((0, 24, 38), (36, 36, 4)),
                  cube((0, 24, 34.5), (32, 32, 3))])
    d.add("head", "root", (0, 24, 8), shell, PLATE)

    panels = []
    for x in (-23, 23):
        for y in (12, 36):
            for z in (-14, 26):
                panels.append(cube((x, y, z), (2, 8, 20)))
    for y in (1, 47):
        for x in (-10, 10):
            for z in (-13, 27):
                panels.append(cube((x, y, z), (15, 2, 22)))
    d.add("head_overlaps", "head", (0, 24, 8), panels, PLATE)

    bands = []
    for x in (-23, 23):
        for y in (14, 34):
            bands.append(cube((x, y, 9), (2, 18, 6)))
    for y in (1, 47):
        for x in (-10, 10):
            bands.append(cube((x, y, 9), (18, 2, 6)))
    d.add("head_safety_band", "head", (0, 24, 9), bands, ORANGE)

    bolts = [cube((x, y, z), (1, 1, 1))
             for x in (-23, 23) for y in (10, 38) for z in (-21, 3, 15, 36)]
    d.add("head_pin_rows", "head", (0, 24, 8), bolts, STEEL)
    spoil = [cube((x, y, z), (w, h, 3))
             for x, y, z, w, h in ((-18, 3, -18, 5, 3), (18, 4, -10, 4, 4),
                                  (-20, 7, 19, 4, 3), (20, 6, 30, 4, 2),
                                  (-12, 1, 38, 6, 2), (9, 2, 38, 5, 3))]
    d.add("head_seam_spoil", "head", (0, 4, 8), spoil, DIRT)

    for side, x in (("l", 23), ("r", -23)):
        p = (24 if side == "l" else -24, 24, 10)
        name = f"vent_{side}"
        d.add(name, "head", p, [cube((x, 24, -6), (1, 15, 22))], HOT)
        d.add(f"vent_frame_{side}", name, p, [
            cube((x, 16, -6), (2, 2, 25)), cube((x, 32, -6), (2, 2, 25)),
            cube((x, 24, -18), (2, 14, 2)), cube((x, 24, 6), (2, 14, 2)),
            *[cube((x, y, -6), (2, 1, 22)) for y in (19, 24, 29)]], PLATE)

    d.add("jaw_lower", "head", (0, 6, -20), [
        cube((0, 4, -25), (28, 4, 8)), cube((0, 7, -27), (24, 2, 6)),
        cube((-13, 8, -22), (4, 6, 8)), cube((13, 8, -22), (4, 6, 8))], PLATE)
    d.add("jaw_chisel", "jaw_lower", (0, 6, -20), [
        cube((x, 8, -29), (4, 2, 4)) for x in (-8, 0, 8)], STEEL)
    d.add("lens_eye", "head", (0, 42, -22), [
        cube((0, 42, -23), (8, 10, 2)), cube((0, 42, -24), (12, 6, 2)),
        cube((0, 42, -25.5), (6, 6, 1))], RUBY)
    d.add("eye_socket", "head", (0, 42, -22), [
        cube((0, 42, -21), (12, 12, 2)), cube((0, 47, -22), (14, 2, 4)),
        cube((0, 36, -22), (12, 2, 4))], PLATE)


def crown(d):
    d.add("crown", "head", (0, 24, -24))
    # Octagonal recess with a stepped back wall; the disk sits ahead of it.
    d.add("maw", "crown", (0, 24, -24), [
        cube((0, 24, -14), (26, 20, 2)), cube((0, 24, -14), (20, 26, 2)),
        cube((-15, 24, -19), (2, 20, 10)), cube((15, 24, -19), (2, 20, 10)),
        cube((0, 9, -19), (20, 2, 10)), cube((0, 39, -19), (20, 2, 10))], DARK)
    d.add("cutter", "maw", (0, 24, -22), [
        cube((0, 24, -22), (16, 20, 2)), cube((0, 24, -22), (20, 12, 2)),
        cube((0, 24, -23.5), (6, 6, 1)),
        cube((-7, 29, -23), (4, 6, 2)), cube((7, 19, -23), (4, 6, 2))], HOT)
    d.add("cutter_arms", "cutter", (0, 24, -22), [
        cube((0, 31, -24), (4, 6, 2)), cube((7, 24, -24), (6, 4, 2)),
        cube((0, 17, -24), (4, 6, 2)), cube((-7, 24, -24), (6, 4, 2))], STEEL)

    # Canonical petal points up from the common axis, then steps inward over
    # 22 pixels of snout. Nine back pieces + nine teeth = eighteen per petal.
    backs = [cube((0, 38, -24), (14, 4, 4)),
             cube((0, 36, -28), (14, 4, 6)),
             cube((0, 33, -34), (12, 4, 6)),
             cube((0, 30, -40), (8, 4, 6)),
             cube((0, 27.5, -44.5), (4, 3, 3)),
             cube((0, 38.5, -28), (4, 1, 6)),
             cube((0, 35.5, -34), (3, 1, 6)),
             cube((-5.5, 35.5, -29), (1, 1, 4)),
             cube((5.5, 35.5, -29), (1, 1, 4))]
    teeth = [cube((x, y, z), (2, 2, 3))
             for y, z, spread in ((33, -28.5, 4), (30, -34.5, 3), (27, -40.5, 2))
             for x in (-spread, 0, spread)]
    for i in range(6):
        spec = {**PLATE, "cracks": "metal"}
        if i:
            spec["same"] = "petal_0"
        d.add(f"petal_{i}", "crown", (0, 24, -24), deepcopy(backs), spec, (0, 0, 60 * i))
        tooth_spec = {**STEEL, "cracks": "metal"}
        if i:
            tooth_spec["same"] = "petal_0_teeth"
        d.add(f"petal_{i}_teeth", f"petal_{i}", (0, 38, -24), deepcopy(teeth), tooth_spec)


def mirror_bone(d, left):
    right = deepcopy(left)
    right["name"] = left["name"][:-2] + "_r"
    parent = left["parent"]
    right["parent"] = parent[:-2] + "_r" if parent.endswith("_l") else parent
    right["pivot"][0] *= -1
    for box in right.get("cubes", []):
        box["origin"][0] = -box["origin"][0] - box["size"][0]
    d.bones.append(right)
    d.materials[right["name"]] = {**deepcopy(d.materials[left["name"]]), "same": left["name"]}


def car(d):
    d.add("root", None, (0, 0, 0))
    # An actual hollow hopper. Split front/back panels leave a stepped silhouette.
    d.add("car_body", "root", (0, 16, 0), [
        cube((0, 1.5, 0), (28, 3, 18)),
        *[cube((0, y, z), (28, 12, 2)) for y in (9, 22) for z in (-9, 9)]], PLATE)
    left = d.add("car_flank_l", "car_body", (16, 16, 0), [
        cube((14, 16, 0), (2, 26, 16)),
        cube((15, 28, 0), (2, 4, 20)), cube((15, 5, 0), (2, 4, 20))], PLATE)
    mirror_bone(d, left)
    d.add("car_band", "car_body", (0, 16, 0), [
        cube((0, 15.5, -9.5), (28, 5, 1)), cube((0, 15.5, 9.5), (28, 5, 1))], ORANGE)
    left = d.add("car_band_l", "car_body", (16, 16, 0), [
        cube((15.5, 15.5, 0), (1, 5, 18))], ORANGE)
    mirror_bone(d, left)
    lid = d.add("car_hopper_lid", "car_body", (0, 32, 8), [
        cube((0, 31, 0), (28, 2, 16)), cube((0, 32.5, 0), (24, 1, 12)),
        cube((-9, 30.5, 0), (4, 1, 16)), cube((9, 30.5, 0), (4, 1, 16))], PLATE)
    d.add("car_lid_hardware", lid["name"], lid["pivot"], [
        cube((-9, 31, 8.5), (5, 2, 3)), cube((9, 31, 8.5), (5, 2, 3)),
        cube((-4, 33, -2), (2, 2, 2)), cube((4, 33, -2), (2, 2, 2)),
        cube((0, 34, -2), (10, 1, 2))], STEEL)
    left = d.add("car_lens_l", "car_body", (16, 16, 0), [
        cube((16, 17, 0), (1, 10, 6)), cube((16, 17, 0), (1, 6, 10)),
        cube((17, 17, 0), (1, 6, 6))], RUBY)
    mirror_bone(d, left)
    left = d.add("car_lens_rim_l", "car_body", (16, 16, 0), [
        cube((15.5, 17, 0), (1, 12, 8)), cube((15.5, 17, 0), (1, 8, 12))], PLATE)
    mirror_bone(d, left)
    d.add("car_lamp", "car_body", (12, 32, 8), [
        cube((12, 33, 7), (3, 4, 3))], AMBER)
    d.add("car_lamp_cage", "car_body", (12, 32, 8), [
        cube((12, 31.5, 7), (5, 1, 5)), cube((12, 35.5, 7), (5, 1, 5)),
        cube((10, 33.5, 5), (1, 3, 1)), cube((14, 33.5, 9), (1, 3, 1))], PLATE)
    d.add("car_drawbar", "car_body", (0, 16, -10), [
        cube((0, 16, -12.5), (4, 2, 5)), cube((0, 16, -15), (6, 3, 2)),
        cube((0, 16, 12.5), (4, 2, 5)), cube((0, 16, 15), (6, 3, 2))], PLATE)
    d.add("car_drawbar_pins", "car_drawbar", (0, 16, -10), [
        cube((0, 16, z), (2, 5, 2)) for z in (-15, 15)], STEEL)
    d.add("car_cutter_folded", "car_body", (0, 4, -10), [
        cube((0, 3, -9), (20, 2, 4)),
        *[cube((x, 2, -11), (3, 2, 4)) for x in (-7, 0, 7)]], STEEL)
    left = d.add("car_rivets_l", "car_body", (16, 16, 0), [
        cube((15.5, y, z), (1, 1, 1)) for y in (7, 26) for z in (-8, 8)], STEEL)
    mirror_bone(d, left)
    left = d.add("car_spoil_l", "car_body", (16, 16, 0), [
        cube((14.5, 3, -5), (3, 3, 4)), cube((14, 4, 6), (4, 2, 3))], DIRT)
    mirror_bone(d, left)


def swim():
    return {"format_version": "1.8.0", "animations": {
        "animation.hundredcar.swim": {"loop": True, "animation_length": 2.0, "bones": {
            "crown": {"rotation": {"0.0": [0, 0, 0], "2.0": [0, 0, 30]}},
            "vent_l": {"scale": {"0.0": [1, 1, 1], "1.0": [1.06, 1.06, 1.06], "2.0": [1, 1, 1]}},
            "vent_r": {"scale": {"0.0": [1, 1, 1], "1.0": [1.06, 1.06, 1.06], "2.0": [1, 1, 1]}},
            "lens_eye": {"position": {"0.0": [0, 0, 0], "1.0": [0, 0.5, 0], "2.0": [0, 0, 0]}}
        }}}}


def bounds(bones):
    matrices = transforms({"bones": bones}, {})
    points = []
    for bone in bones:
        for box in bone.get("cubes", []):
            assert "rotation" not in box
            for corner in product((0, 1), repeat=3):
                p = [o + n * s for o, n, s in zip(box["origin"], corner, box["size"])]
                points.append((matrices[bone["name"]] @ [*p, 1])[:3])
    low = [min(p[i] for p in points) for i in range(3)]
    high = [max(p[i] for p in points) for i in range(3)]
    return low, high, [b - a for a, b in zip(low, high)]


def validate(d, hooks, label, budget, count_range):
    by_name = {b["name"]: b for b in d.bones}
    assert len(by_name) == len(d.bones), "Duplicate bones"
    for name, (parent, pivot) in hooks.items():
        b = by_name[name]
        assert b.get("parent") == parent and b["pivot"] == pivot, name
        expected = [0, 0, 60 * int(name[-1])] if name.startswith("petal_") else [0, 0, 0]
        assert b.get("rotation", [0, 0, 0]) == expected, name
    palette = json.loads((HERE.parent / "palette.json").read_text())["ramps"]
    area = 0
    count = 0
    twins = 0
    for name, b in by_name.items():
        if b.get("parent"):
            assert b["parent"] in by_name
        if label == "car" and name != "root":
            assert name.startswith("car_")
        # Follow every parent chain to detect cycles as well as orphan hooks.
        path = set()
        at = name
        while at is not None:
            assert at not in path, name
            path.add(at)
            at = by_name[at].get("parent")
        boxes = b.get("cubes", [])
        if not boxes:
            continue
        spec = d.materials[name]
        assert spec["material"] in palette, spec
        assert set(spec["finish"]) <= {"seams", "rivets", "chipped", "soot", "rust", "glow"}
        source = spec.get("same")
        if source:
            twin = deepcopy(by_name[source]["cubes"])
            if name.endswith("_r"):
                for c in twin:
                    c["origin"][0] = -c["origin"][0] - c["size"][0]
            assert boxes == twin, name
            twins += 1
        if label == "car" and name.endswith("_r"):
            assert source == name[:-2] + "_l", name
        for box in boxes:
            assert set(box) == {"origin", "size", "uv"} and box["uv"] == [0, 0]
            assert all(s > 0 and abs(2 * s - round(2 * s)) < 1e-8 for s in box["size"])
            assert all(abs(2 * o - round(2 * o)) < 1e-8 for o in box["origin"])
            count += 1
            if not source:
                w, h, depth = box["size"]
                area += 2 * w * depth + 2 * h * (w + depth)
    assert area < budget, (label, area, budget)
    assert count_range[0] <= count <= count_range[1], (label, count)
    low, high, size = bounds(d.bones)
    print(f"PASS {label}: {len(hooks)} required bones, parents, pivots and rest rotations")
    print(f"PASS {label}: {twins} exact reused/mirrored bone patches; half-pixel cubes and box UVs")
    print(f"PASS {label}: sheet surface {area:g} < {budget}; {count} cubes; {len(d.bones)} bones")
    print(f"PASS {label}: posed bounds {list(map(lambda n: round(float(n), 3), low))} to "
          f"{list(map(lambda n: round(float(n), 3), high))}; extent "
          f"{list(map(lambda n: round(float(n), 3), size))}")
    return by_name, low, high, size


def geometry(d, car_model=False):
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.exile_frontier.hundredcar" + ("_car" if car_model else ""),
                        "texture_width": 64, "texture_height": 64,
                        "visible_bounds_width": 3 if car_model else 6,
                        "visible_bounds_height": 3 if car_model else 5,
                        "visible_bounds_offset": [0, 1 if car_model else 1.5, 0]},
        "bones": d.bones}]}


def main():
    assert (HERE / "hundredcar_raw.png").is_file(), "Save the generated concept sheet first"
    head = Draft()
    head_shell(head)
    crown(head)
    wagon = Draft()
    car(wagon)
    by_name, low, high, extent = validate(head, HEAD_HOOKS, "head", 90000, (160, 260))
    assert low[1] == 0 and high[1] == 48
    assert 48 <= extent[0] <= 50 and 84 <= extent[2] <= 88
    petals = [b for b in head.bones if b["name"].startswith("petal_")]
    for i in range(6):
        assert by_name[f"petal_{i}"]["cubes"] == by_name["petal_0"]["cubes"]
        assert head.materials[f"petal_{i}"]["cracks"] == "metal"
    p_low, p_high, _ = bounds([b for b in head.bones if not b.get("cubes") or b in petals])
    assert abs(p_low[2] + 46) < 0.1, p_low
    assert p_low[0] >= -24 and p_high[0] <= 24 and p_low[1] >= 0 and p_high[1] <= 48
    print(f"PASS crown: six identical 18-cube petal assemblies; closed tip z={p_low[2]:g}; within radius bounds")
    _, c_low, c_high, c_extent = validate(wagon, CAR_HOOKS, "car", 12000, (40, 70))
    assert c_low[1] == 0 and c_high[1] <= 36
    assert 32 <= c_extent[0] <= 36 and c_extent[2] == 32
    animation = swim()
    clip = animation["animations"]["animation.hundredcar.swim"]
    assert len(animation["animations"]) == 1 and clip["loop"] is True and clip["animation_length"] == 2
    assert clip["bones"]["crown"]["rotation"]["2.0"] == [0, 0, 30]
    for name, channels in clip["bones"].items():
        assert name in by_name
        for channel, keys in channels.items():
            assert min(map(float, keys)) == 0 and max(map(float, keys)) == 2
            if channel != "rotation":
                assert keys["0.0"] == keys["2.0"]
    for name in ("vent_l", "vent_r"):
        assert clip["bones"][name]["scale"]["1.0"] == [1.06, 1.06, 1.06]
    assert clip["bones"]["lens_eye"]["position"]["1.0"] == [0, 0.5, 0]
    print("PASS animation: one 2 s swim loop; 30 degree crown, 1.06 vent pulse, 0.5 px eye bob")
    print("NOTE: crown rotation resets by 30 degrees at the specified loop boundary")
    outputs = {"hundredcar_chatgpt.geo.json": geometry(head),
               "hundredcar_car_chatgpt.geo.json": geometry(wagon, True),
               "hundredcar_chatgpt.materials.json": head.materials | wagon.materials,
               "hundredcar.animation.json": animation}
    for name, data in outputs.items():
        (HERE / name).write_text(json.dumps(data, indent=2, allow_nan=False) + "\n")
        print(f"wrote {name}")


if __name__ == "__main__":
    main()
