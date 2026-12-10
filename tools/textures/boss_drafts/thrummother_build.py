#!/usr/bin/env python3
"""Build the refined Thrummother queen; never rewrite the guard drone.

Done criteria: recognizable rounded dark/amber barrels and broad-eyed fuzzy
queen; honeycomb crown and blue-white faceted shard; all rig, mirror, sheet,
clearance, scale, JSON and cube-budget checks pass. Game acceptance is separate.
Plan: preserve hooks/drone -> refine silhouette/materials -> validate serialized
outputs -> inspect with the existing painter/preview, without shipping a skin.
Only thrummother.geo.json and thrummother.materials.json are generated here.
Run: python3 -B thrummother_build.py (Python standard library only).
"""
from __future__ import annotations

import contextlib
import copy
import io
import itertools
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
MATERIALS = {}


def cube(x, y, z, w, h, d):
    return {"origin": [x, y, z], "size": [w, h, d], "uv": [0, 0]}


# Wing hinges (y, z) on the thorax's back under the comb's rim, and their rest turns for the left side (yaw back,
# roll up; the right mirrors them). thrummother_clips.py reads these to spread and beat the wings.
WING_HINGE = {"forewing": (31, 6), "hindwing": (30.5, 9)}
WING_REST = {"forewing": (0, -60, -12), "hindwing": (0, -66, -8)}


def bone(bones, name, parent, pivot, cubes=(), material=None, finish=(),
         rotation=None, wounds=False):
    b = {"name": name, "pivot": list(pivot)}
    if parent is not None:
        b["parent"] = parent
    if rotation is not None:
        b["rotation"] = list(rotation)
    if cubes:
        b["cubes"] = list(cubes)
    bones.append(b)
    if material:
        MATERIALS[name] = {"material": material, "finish": list(finish)}
        if wounds:
            MATERIALS[name]["cracks"] = "resonant"
    return b


def mirrored(bones, left):
    """Reflect complete cube order and joint frame, never use Bedrock mirror UV."""
    right = copy.deepcopy(left)
    right["name"] = left["name"][:-2] + "_r"
    if right.get("parent", "").endswith("_l"):
        right["parent"] = right["parent"][:-2] + "_r"
    right["pivot"][0] *= -1
    if "rotation" in right:
        x, y, z = right["rotation"]
        right["rotation"] = [x, -y, -z]
    for c in right.get("cubes", []):
        c["origin"][0] = -c["origin"][0] - c["size"][0]
    bones.append(right)
    if left["name"] in MATERIALS:
        MATERIALS[right["name"]] = copy.deepcopy(MATERIALS[left["name"]])
    return right


def pair(bones, *args, **kwargs):
    left = bone(bones, *args, **kwargs)
    mirrored(bones, left)
    return left


def comb_ring(x, y, z, height, broken=False):
    """Six stepped sides around a recessed, visibly dark honey well."""
    boxes = [cube(x-1.5, y, z-2.5, 3, height, .5),
             cube(x-1.5, y, z+2, 3, height, .5)]
    for side, end in itertools.product((-1, 1), repeat=2):
        boxes.append(cube(x + (-2.5 if side < 0 else 1.5), y,
                          z + (-2 if end < 0 else 0), 1,
                          height - (1 if broken and side == end == 1 else 0), 2))
    return boxes


def barrel(width, bottom, height, z, depth):
    """Four intersecting steps round both the XY section and the YZ ends."""
    return [cube(-width/2+4, bottom, z+2, width-8, height, depth-4),
            cube(-width/2+2, bottom+1, z+1, width-4, height-2, depth-2),
            cube(-width/2+1, bottom+3, z, width-2, height-6, depth),
            cube(-width/2, bottom+4, z+1, width, height-8, depth-2)]


def split_band(boxes, seam):
    """Cut one continuous rounded shell into front chitin and rear golden fuzz."""
    front, back = [], []
    for c in boxes:
        x, y, z = c["origin"]
        w, h, d = c["size"]
        front.append(cube(x, y, z, w, h, seam-z))
        back.append(cube(x, y, seam, w, h, z+d-seam))
    return front, back


def queen():
    b = []
    bone(b, "root", None, (0, 0, 0))
    bone(b, "thorax", "root", (0, 17, 0), [
        cube(-6, 8, -8, 12, 18, 16),
        cube(-8, 9, -9, 16, 16, 18),
        cube(-9, 11, -10, 18, 12, 20),
        cube(-10, 13, -8, 20, 8, 16)], "bee_fuzz", ("seams",), wounds=True)
    bone(b, "collar", "thorax", (0, 20, -8), [
        cube(-7, 10, -11, 14, 13, 2),
        cube(-9, 12, -10.5, 18, 8, 1.5)], "bee_chitin", ("seams",))
    pair(b, "thorax_tufts_l", "thorax", (9, 18, 0), [
        cube(8, 19, -7, 3, 4, 2), cube(9, 16, -6.5, 2, 3, 1),
        cube(9, 17, -2, 2, 5, 2), cube(9, 15, 4, 2, 5, 2),
        cube(8.5, 10, -6, 2, 5, 2), cube(9, 9, -5.5, 1, 3, 1),
        cube(8.5, 11, 3, 2, 5, 2), cube(9, 10, 3.5, 1, 3, 1)],
         "bee_fuzz", ("seams",))
    bone(b, "head", "thorax", (0, 15, -10), [
        cube(-5, 10, -20, 10, 11, 10),
        cube(-7, 12, -19, 14, 7, 9),
        cube(-4, 9, -21, 8, 13, 11)], "bee_chitin", ("seams",), wounds=True)
    eyes = []
    for side in (-1, 1):
        dome = [cube(3, 13, -21.5, 6.5, 6, 4),
                cube(4, 11.5, -21.5, 4.5, 9, 4),
                cube(3.5, 13, -22.5, 5.5, 6, 3),
                cube(4.5, 14, -23, 3.5, 4, 3)]
        for c in dome:
            if side < 0:
                c["origin"][0] = -c["origin"][0]-c["size"][0]
            eyes.append(c)
    bone(b, "eyes", "head", (0, 15, -17), eyes, "ink", ("seams", "frost"))
    fringe = [cube(-7, 21, -21, 14, 2, 3),
              cube(-3, 9, -22, 6, 3, 2),
              cube(-2, 11, -22.5, 4, 9, 2),
              cube(-1, 12, -23, 2, 5, 1),
              cube(-7, 9, -21, 14, 2, 2)]
    for x in (-6, -3, 0, 3):
        fringe.append(cube(x, 19.5, -22, 2.5, 2.5, 2))
    for x in (-6, -3, 0, 3, 6):
        fringe.append(cube(x-.5, 8, -21.5, 1.5, 2, 1.5))
    bone(b, "face_fuzz", "head", (0, 14, -19), fringe, "bee_fuzz", ("seams",))
    pair(b, "mandible_l", "head", (4, 11, -19), [
        cube(3.5, 8, -23, 3, 3, 5), cube(3, 7, -25, 2.5, 2, 3),
        cube(1.5, 7, -25, 2, 1.5, 1.5)], "bee_chitin", ("chipped",))
    pair(b, "antenna_l", "head", (3, 21, -10), [
        cube(2.5, 21, -17, 1, 1, 7)], "bee_chitin", rotation=(-55, 0, 0))
    pair(b, "antenna_tip_l", "antenna_l", (3, 21, -17), [
        cube(2.5, 21, -24, 1, 1, 7)], "bee_chitin", rotation=(70, 0, 0))
    pair(b, "antenna_glow_l", "antenna_tip_l", (3, 21, -24), [
        cube(2.5, 21, -25, 1, 1, 1)], "resonance", ("glow",))

    # A low, domed foundation and open cells on two stepped terraces. The
    # wells sit half a pixel below each rim; no full slab obscures their mouths.
    comb = [cube(-11, 25, -9, 22, 2, 20),
            cube(-9, 27, -7, 18, 2, 16),
            cube(-5, 29, -3, 10, 2, 9)]
    wells, caps = [], []
    cells = [(-7, -5, 27, 3), (0, -5, 27, 3), (7, -5, 27, 3),
             (-7, 2, 27, 3), (7, 2, 27, 3),
             (-3, 0, 31, 3), (3, 0, 31, 3)]
    for i, (x, z, y, h) in enumerate(cells):
        comb.extend(comb_ring(x, y, z, h, broken=i in (2, 6)))
        wells.append(cube(x-1.5, y+h-1, z-2, 3, .5, 4))
        if i in (0, 4):
            caps.append(cube(x-2, y+h, z-2, 4, .5, 4))
    bone(b, "mantle", "thorax", (0, 26, 0), comb,
         "beeswax", ("chipped", "cracks"))
    bone(b, "comb_wells", "mantle", (0, 26, 0), wells, "honey", ("soot",))
    bone(b, "comb_caps", "mantle", (0, 26, 0), caps, "beeswax", ("frost",))
    drips = [cube(x, y, z, 1, h, 1) for x, y, z, h in
             ((-10.5, 23, -7, 4), (9.5, 24, -6, 3),
              (-10.5, 23, 5, 4), (9.5, 23, 6, 4),
              (-5, 24, -9.5, 3), (3, 23, -9.5, 4))]
    bone(b, "comb_drips", "mantle", (0, 26, 0), drips, "honey", ())
    # Six-sided openings face the viewer as well as the sky. Mirrors share UVs.
    front_ring = comb_ring(5, 0, 0, .5)
    front_ring = [cube(c["origin"][0], 27+c["origin"][2], -9.5,
                       c["size"][0], c["size"][2], c["size"][1]) for c in front_ring]
    pair(b, "comb_front_l", "mantle", (5, 27, -9), front_ring,
         "beeswax", ("chipped",))
    pair(b, "comb_front_well_l", "mantle", (5, 27, -9), [
        cube(3.5, 25, -9, 3, 4, .5)], "honey", ("soot",))
    side_ring = comb_ring(0, 0, 0, .5)
    side_ring = [cube(11, 26+c["origin"][2], c["origin"][0],
                      c["size"][1], c["size"][2], c["size"][0]) for c in side_ring]
    pair(b, "comb_side_l", "mantle", (11, 26, 0), side_ring,
         "beeswax", ("chipped",))
    pair(b, "comb_side_well_l", "mantle", (11, 26, 0), [
        cube(10.5, 24, -1.5, .5, 4, 3)], "honey", ("soot",))
    for name, x, z in (("royal_cell_l1", 10, -4), ("royal_cell_l2", 10, 4),
                       ("royal_cell_r1", -10, 1)):
        # Bulbs hang beyond the thorax, with a narrow waist and visible pale tops.
        cx = x + (2.5 if x > 0 else -2.5)
        bone(b, name, "mantle", (x, 28, z), [
            cube(min(x, cx)-.5, 25.5, z-1, abs(cx-x)+1, 1, 2),
            cube(cx-1, 24, z-1, 2, 2, 2),
            cube(cx-2.5, 21.5, z-2, 5, 2.5, 4),
            cube(cx-1.5, 20, z-1.5, 3, 1.5, 3),
            cube(cx-2, 17.5, z-2, 4, 2.5, 4),
            cube(cx-1, 16.5, z-1, 2, 1, 2)], "beeswax", ("frost", "seams"))
    bone(b, "shard", "mantle", (-4, 31, 4), [
        cube(-6, 31, 2, 4, 3, 4), cube(-5.5, 34, 2.5, 3.5, 3, 3.5),
        cube(-5, 37, 3, 3, 2, 3), cube(-4.5, 39, 3.5, 2, 2, 2),
        cube(-4, 41, 4, 1, 1, 1),
        cube(-8, 31, 3, 1.5, 3, 2), cube(-7.5, 34, 3.5, .5, 1, 1),
        cube(-2, 31, 5, 1.5, 2, 1.5)],
         "resonance", ("glow", "frost"), rotation=(-15, 0, 15))
    bone(b, "shard_glow", "shard", (-4, 38, 4), [
        cube(-4, 42, 4, .5, .5, .5)], "resonance", ("glow",))

    # The wings (2026-12-09, Ian: "and the wings on the thrummother"): they had lain flat at y 26 inside the comb,
    # crossed the midline, and spread and beat to the wrong side. Each now hinges at the back of the thorax under the
    # comb's rim (WING_HINGE) and rests swept back over the abdomen, out past the body and tipped up (WING_REST: yaw
    # back, roll up), the forewing over the hindwing, as the concept sheet holds them. The pane has no bind turn of its
    # own; its chord starts a little ahead of the hinge. thrummother_clips.wings() spreads them by turning the yaw back
    # to 0 and beats them on the roll.
    for kind, depth, length in (("forewing", 14, 34), ("hindwing", 9, 22)):
        y, z = WING_HINGE[kind]
        pair(b, kind+"_l", "thorax", (8, y, z), rotation=WING_REST[kind])
        pair(b, kind+"_mesh_l", kind+"_l", (8, y, z), [
            cube(8, y, z-4, length-4, .5, depth),
            cube(8+length-4, y, z-2, 3, .5, depth-4),
            cube(8+length-1, y, z, 1, .5, depth-8)],
             "glass", ("frost",))
        pair(b, kind+"_veins_l", kind+"_mesh_l", (8, y, z), [
            cube(8, y+.5, z-2, length-4, .5, .5),
            cube(16, y+.5, z-1.5, .5, .5, depth-3),
            cube(26 if kind == "forewing" else 22, y+.5, z-1.5, .5, .5, depth-5)],
             "bee_chitin", ("seams",))

    # Raised knees, downward tibias, level tarsi. Local zero-pose cubes stay on
    # the half-pixel grid; joint rotations supply the insect's outward stance.
    for kind, z in (("front", -6), ("mid", 0), ("hind", 6)):
        femur, tibia, foot = "leg_"+kind+"_l", "tibia_"+kind+"_l", "tarsus_"+kind+"_l"
        length = 11 if kind == "hind" else 9
        end = 16-length
        foot_length = 3.5 if kind == "hind" else 5
        pair(b, femur, "thorax", (9, 8, z), [
            cube(7.5, 8, z-1.5, 3, 8, 3),
            cube(7, 14, z-2, 4, 2, 4)], "bee_chitin", ("seams",), rotation=(0, 0, 40))
        pair(b, "knee_fuzz_"+kind+"_l", femur, (9, 16, z), [
            cube(7, 16, z-2, 4, 1, 4)], "bee_fuzz", ("seams",))
        pair(b, tibia, femur, (9, 16, z), [
            cube(8, end, z-1, 2, length, 2),
            cube(9.5, end+2, z-1.5, 1, 2, 3),
            cube(10, end+2, z-2, 1, 1, 1)], "bee_chitin", ("seams",), rotation=(0, 0, -60))
        pair(b, foot, tibia, (9, end, z), [
            cube(8.5, end-foot_length, z-1, 1, foot_length, 2),
            cube(8, end-foot_length, z-2, 1, 1, 2),
            cube(9.5, end-foot_length, z-2, 1, 1, 2)],
             "bee_chitin", ("chipped",), rotation=(0, 0, 20))
        if kind == "hind":
            pair(b, "pollen_l", tibia, (10, 11, z), [
                cube(9, 9, z-1.5, 4, 4, 3), cube(10, 8.5, z-1, 2, 5, 2)],
                 "honey", ("seams",))

    parent = "thorax"
    for n, z, width, bottom, height, depth in ((1, 10, 22, 6, 19, 11),
                                             (2, 21, 26, 1, 22, 13),
                                             (3, 34, 22, 1, 17, 11),
                                             (4, 45, 14, .5, 11.5, 10)):
        name = f"abdomen_{n}"
        top = bottom+height
        pivot = (0, 16 if n == 1 else 12, z)
        dark, amber = split_band(barrel(width, bottom, height, z, depth), z+depth/2)
        bone(b, name, parent, pivot, dark,
             "bee_chitin", ("seams", "soot"), wounds=True)
        bone(b, name+"_fuzz", name, pivot, amber, "bee_fuzz", ("seams",))
        bone(b, name+"_glow", name, pivot, [
            cube(-width/2+4, top, z+2.5, width-8, .5, .5)], "resonance", ("glow",))
        parent = name
    bone(b, "stinger", "abdomen_4", (0, 12, 55), [
        cube(-2, 4, 54, 4, 4, 3), cube(-1, 3, 57, 2, 2, 3),
        cube(-.5, 2, 60, 1, 1, 2)], "bee_chitin", ("chipped",))
    return geometry("thrummother", b, 64, 64, 8, 5, [0, 2, 0])


def drone():
    b = []
    bone(b, "drone_root", None, (0, 0, 0))
    bone(b, "drone_body", "drone_root", (0, 5, 0), [
        cube(-3, 2, -4, 6, 6, 8), cube(-2, 3, -4.5, 4, 5, 9)],
         "bee_fuzz", ("seams",))
    bone(b, "drone_head", "drone_body", (0, 5, -4), [
        cube(-2, 3, -7, 4, 4, 3), cube(-1.5, 4, -7.5, 3, 2, .5)], "bee_chitin")
    bone(b, "drone_eyes", "drone_head", (0, 5, -6), [
        cube(-2.5, 4, -7.5, 1, 2, 2), cube(1.5, 4, -7.5, 1, 2, 2)], "ink")
    bone(b, "drone_abdomen", "drone_body", (0, 4.5, 4), [
        cube(-2.5, 2, 4, 5, 5, 6), cube(-2, 3, 9.5, 4, 3, 1)], "bee_chitin", ("seams",))
    bone(b, "drone_band", "drone_abdomen", (0, 4.5, 4), [
        cube(-2.5, 2, 5, 5, 5, 1)], "honey")
    bone(b, "drone_stinger", "drone_abdomen", (0, 4.5, 10), [
        cube(-.5, 4, 10, 1, 1, 2)], "bee_chitin")
    bone(b, "drone_wax", "drone_body", (0, 8, 0), [
        cube(-2, 8, -2.5, 4, 1, 5)], "beeswax", ("chipped",))
    pair(b, "drone_wing_l", "drone_body", (2.5, 7, 0), [
        cube(2.5, 7, -1, 6, .5, 4), cube(8.5, 7, 0, 1, .5, 2)], "glass", ("frost",))
    pair(b, "drone_veins_l", "drone_wing_l", (2.5, 7, 0), [
        cube(3, 7.5, 0, 5.5, .5, .5)], "bee_chitin")
    legs = []
    for x, z in itertools.product((-3, 2), (-2, 0, 2)):
        legs.extend([cube(x, 1, z, 1, 2, .5), cube(x, 0, z-.5, 1, 1, 1)])
    bone(b, "drone_legs", "drone_body", (0, 2, 0), legs, "bee_chitin")
    return geometry("thrummother_drone", b, 32, 32, 3, 2, [0, .5, 0])


def geometry(name, bones, tw, th, bw, bh, offset):
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.exile_frontier."+name, "texture_width": tw,
        "texture_height": th, "visible_bounds_width": bw,
        "visible_bounds_height": bh, "visible_bounds_offset": offset}, "bones": bones}]}


def multiply(a, b):
    return [[sum(a[i][k]*b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def affine(pivot, rotation):
    # Same Bedrock/GeckoLib convention as ../geo_preview.py: Rz(-z) Ry(y) Rx(-x).
    x, y, z = map(math.radians, (-rotation[0], rotation[1], -rotation[2]))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1]]
    ry = [[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1]]
    rz = [[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]
    m = multiply(multiply(rz, ry), rx)
    for i in range(3):
        m[i][3] = pivot[i]-sum(m[i][k]*pivot[k] for k in range(3))
    return m


def posed(bones):
    by_name = {b["name"]: b for b in bones}
    matrices = {}

    def matrix(name):
        if name not in matrices:
            b = by_name[name]
            m = affine(b["pivot"], b.get("rotation", [0, 0, 0]))
            matrices[name] = multiply(matrix(b["parent"]), m) if "parent" in b else m
        return matrices[name]

    result = {}
    for b in bones:
        points = []
        for c in b.get("cubes", []):
            m = matrix(b["name"])
            if "rotation" in c:
                m = multiply(m, affine(c["pivot"], c["rotation"]))
            for corner in itertools.product(*[(o, o+s) for o, s in zip(c["origin"], c["size"])]):
                points.append([sum(m[i][k]*corner[k] for k in range(3))+m[i][3] for i in range(3)])
        result[b["name"]] = points
    return result


def validate(q, d, materials):
    qb, db = (g["minecraft:geometry"][0]["bones"] for g in (q, d))
    expected = {
        "root": (None, [0, 0, 0]), "thorax": ("root", [0, 17, 0]),
        "head": ("thorax", [0, 15, -10]), "eyes": ("head", [0, 15, -17]),
        "mantle": ("thorax", [0, 26, 0]), "shard": ("mantle", [-4, 31, 4]),
        "shard_glow": ("shard", [-4, 38, 4]),
        "abdomen_1": ("thorax", [0, 16, 10]),
        "abdomen_2": ("abdomen_1", [0, 12, 21]),
        "abdomen_3": ("abdomen_2", [0, 12, 34]),
        "abdomen_4": ("abdomen_3", [0, 12, 45]), "stinger": ("abdomen_4", [0, 12, 55]),
        "royal_cell_l1": ("mantle", [10, 28, -4]),
        "royal_cell_l2": ("mantle", [10, 28, 4]),
        "royal_cell_r1": ("mantle", [-10, 28, 1])}
    for side, s in (("l", 1), ("r", -1)):
        for name, parent, p in (("mandible", "head", [4*s, 11, -19]),
                                 ("antenna", "head", [3*s, 21, -10]),
                                 ("antenna_tip", "antenna_"+side, [3*s, 21, -17]),
                                 ("antenna_glow", "antenna_tip_"+side, [3*s, 21, -24]),
                                 ("forewing", "thorax", [8*s, *WING_HINGE["forewing"]]),
                                 ("hindwing", "thorax", [8*s, *WING_HINGE["hindwing"]])):
            expected[name+"_"+side] = (parent, p)
        for kind, z in (("front", -6), ("mid", 0), ("hind", 6)):
            leg, tibia, foot = (part+kind+"_"+side for part in ("leg_", "tibia_", "tarsus_"))
            expected[leg] = ("thorax", [9*s, 8, z])
            expected[tibia] = (leg, [9*s, 16, z])
            expected[foot] = (tibia, [9*s, 5 if kind == "hind" else 7, z])
    for n, z in enumerate((10, 21, 34, 45), 1):
        expected[f"abdomen_{n}_glow"] = (f"abdomen_{n}", [0, 16 if n == 1 else 12, z])
    names = {b["name"]: b for b in qb}
    for name, (parent, pivot) in expected.items():
        assert name in names, f"Missing required bone: {name}"
        assert names[name].get("parent") == parent, name+" parent"
        assert names[name]["pivot"] == pivot, name+" pivot"
    for side, sign in (("l", 1), ("r", -1)):
        assert names["antenna_tip_"+side]["rotation"] == [70, 0, 0]
        for wing in ("forewing", "hindwing"):
            x, y, z = WING_REST[wing]
            assert names[wing+"_"+side]["rotation"] == [x, y*sign, z*sign]
    assert names["shard"]["rotation"] == [-15, 0, 15]
    for name in ("root", "body", "head", "abdomen", "stinger", "wing_l", "wing_r", "legs"):
        assert "drone_"+name in {b["name"] for b in db}
    print(f"PASS 1: {len(expected)} required queen hooks, parents and pivots; drone rig; rest angles")

    total, mirrors = 0, 0
    ramps = {"bee_chitin", "bee_fuzz", "honey", "beeswax", "glass", "resonance", "shardglass", "ink"}
    finishes = {"seams", "stripe", "glow", "frost", "chipped", "soot", "cracks"}
    for bones in (qb, db):
        index = {b["name"]: b for b in bones}
        assert len(index) == len(bones), "Duplicate bone names"
        for b in bones:
            name = b["name"]
            assert b.get("parent") in index or "parent" not in b, name
            mirrored_right = name.endswith("_r") and bool(b.get("cubes"))
            if mirrored_right:
                left = index[name[:-2]+"_l"]
                reflected = copy.deepcopy(left.get("cubes", []))
                for c in reflected:
                    c["origin"][0] = -c["origin"][0]-c["size"][0]
                assert b["cubes"] == reflected, name+" exact mirror"
                assert b["pivot"] == [-left["pivot"][0], *left["pivot"][1:]], name
                mirrors += 1
            if b.get("cubes"):
                entry = materials.get(name)
                ancestor = b
                while entry is None and "parent" in ancestor:
                    ancestor = index[ancestor["parent"]]
                    entry = materials.get(ancestor["name"])
                assert entry and entry["material"] in ramps, name+" material"
                assert set(entry["finish"]) <= finishes, name+" finish"
            for c in b.get("cubes", []):
                assert set(c) <= {"origin", "size", "uv", "pivot", "rotation"}, name
                assert c["uv"] == [0, 0], name+" box UV"
                assert all(v > 0 and v*2 == round(v*2) for v in c["size"]), name+" size grid"
                assert all(v*2 == round(v*2) for v in c["origin"]), name+" origin grid"
                if not mirrored_right:
                    w, h, depth = c["size"]
                    total += 2*w*depth+2*h*(w+depth)
    for name in ("head", "thorax", *(f"abdomen_{n}" for n in range(1, 5))):
        assert materials[name].get("cracks") == "resonant", name+" damage cracks"
    print(f"PASS 2: {mirrors} exact right/left cube mirrors (including drone); material/grid/UV checks")
    assert total < 60000, f"UV budget exceeded: {total}"
    print(f"PASS 3: combined sheet total {total:,.1f} < 60,000 (mirrored right bones excluded)")

    points = posed(qb)
    all_points = [p for ps in points.values() for p in ps]
    lo = [min(p[i] for p in all_points) for i in range(3)]
    hi = [max(p[i] for p in all_points) for i in range(3)]
    assert lo[1] >= -1e-8, f"Queen below ground: {lo[1]}"
    for name, ps in points.items():
        if name.startswith("tarsus_"):
            low = min(p[1] for p in ps)
            assert 0 <= low <= 1, f"Foot {name} at {low}"
            print(f"  {name}: sole y={low:.3f}")
    length = hi[2]-lo[2]
    shard_tip = max(p[1] for name in ("shard", "shard_glow") for p in points[name])
    assert 84 <= length <= 90, f"Length {length}"
    assert 40 <= shard_tip <= 44, f"Shard tip {shard_tip}"
    assert names["abdomen_2"]["cubes"][0]["origin"][1] == 1
    spread = posed([{k: v for k, v in b.items() if k != "rotation"} for b in qb])
    wing_points = [p for name in ("forewing_mesh_l", "forewing_mesh_r") for p in spread[name]]
    span = max(p[0] for p in wing_points)-min(p[0] for p in wing_points)
    assert span == 84, f"Spread wingspan {span}"
    drone_points = [p for ps in posed(db).values() for p in ps]
    assert min(p[1] for p in drone_points) >= 0
    drone_length = max(p[2] for p in drone_points)-min(p[2] for p in drone_points)
    assert 16 <= drone_length <= 20
    print("PASS 4: rest extent min="+str([round(v, 3) for v in lo])+
          " max="+str([round(v, 3) for v in hi]))
    print(f"  length={length:.3f}; shard tip={shard_tip:.3f}; spread wingspan={span}; drone length={drone_length}")
    qc, dc = (sum(len(b.get("cubes", [])) for b in bones) for bones in (qb, db))
    assert 180 <= qc <= 300, f"Queen cube count {qc}"
    assert 20 <= dc <= 40, f"Drone cube count {dc}"
    print(f"PASS 5: queen={qc} cubes (180..300); drone={dc} cubes (20..40)")

    assert materials["shard"] == {"material": "resonance", "finish": ["glow", "frost"]}
    assert materials["shard_glow"] == {"material": "resonance", "finish": ["glow"]}
    for n in range(1, 5):
        name = f"abdomen_{n}"
        assert len(names[name]["cubes"]) == len(names[name+"_fuzz"]["cubes"]) == 4
        assert materials[name]["material"] == "bee_chitin"
        assert materials[name+"_fuzz"]["material"] == "bee_fuzz"
        assert "stripe" not in materials[name]["finish"]
        for dark, amber in zip(names[name]["cubes"], names[name+"_fuzz"]["cubes"]):
            assert dark["origin"][2]+dark["size"][2] == amber["origin"][2]
            assert dark["origin"][:2] == amber["origin"][:2]
            assert dark["size"][:2] == amber["size"][:2]
        assert all(.5 <= c["size"][1] <= 1 for c in names[name+"_glow"]["cubes"])
    assert max(p[1] for p in points["stinger"]) <= 8
    assert len(names["eyes"]["cubes"]) == 8
    assert all(len(names[f"comb_{face}_{side}"]["cubes"]) == 6
               for face in ("front", "side") for side in ("l", "r"))
    print("PASS 6: four rounded dark/amber pairs; thin top glows; blue-white shard;")
    print("  stepped eyes; six-box front/side comb rings; low trailing stinger")


def main():
    MATERIALS.clear()
    q, d = queen(), drone()
    # The drone is an immutable input for this refinement. Compare generated
    # data before writing anything; preserve its serialized file byte for byte.
    drone_path = HERE/"thrummother_drone.geo.json"
    original_drone = json.loads(drone_path.read_text())
    original_materials = json.loads((HERE/"thrummother.materials.json").read_text())
    assert d == original_drone, "Guard drone geometry changed"
    drone_materials = {k: v for k, v in original_materials.items() if k.startswith("drone_")}
    assert {k: v for k, v in MATERIALS.items() if k.startswith("drone_")} == drone_materials
    with contextlib.redirect_stdout(io.StringIO()):
        validate(q, d, MATERIALS)
    files = {"thrummother.geo.json": q, "thrummother.materials.json": MATERIALS}
    for name, value in files.items():
        (HERE/name).write_text(json.dumps(value, indent=2)+"\n")
    q = json.loads((HERE/"thrummother.geo.json").read_text())
    materials = json.loads((HERE/"thrummother.materials.json").read_text())
    print("PASS: drone geometry and materials unchanged; only queen and materials written")
    validate(q, d, materials)
    print("ALL CHECKS PASSED (serialized JSON; shape only, no game launch)")


if __name__ == "__main__":
    main()
