#!/usr/bin/env python3
"""Build the Hollow Star and its carried star from hollow_star_raw.png.

Done: required half-scale rig, repeated box lists, closed shell, <300000 sheet
area, 160..320 boss boxes, and a seamless six-second idle. Validate saved JSON.
Plan: canonical shell/face -> force reliefs and hinged rig -> star/idle -> checks.
Run: python3 -B hollow_star_build.py. No third-party packages, git or Gradle.

Decisions: the supplied Y-up, scale-2 prompt overrides the older design table.
Keep the concept's deep square frames, inset armor and cubical heart; implement
its gear with orthogonal teeth, never a round mesh. Plates and their inner liners
hide together. Force trim stays on the cross, so breaking a plate leaves a hole.
Ray hooks have actual corner pivots; child frames repeat one diagonal cube list.
The prescribed 80-pixel diagonal rays give a ~288-pixel axis span, not 320;
retain the exact specified segment sizes rather than silently lengthening them.
UV packing, painting/translucency, further clips and installed-game acceptance
belong to the downstream pack pipeline. Only the four named JSONs are written.
"""
from __future__ import annotations

import copy
import itertools
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
CENTER = [0, 96, 0]
FORCES = ("motion", "heat", "current", "light")
RAMPS = ("force_brass", "force_kiln", "force_storm", "force_prism")
PLATES = ((-84, 12), (12, 12), (-84, 108), (12, 108))
DESCRIPTION = {
    "identifier": "geometry.exile_frontier.hollow_star",
    "texture_width": 64, "texture_height": 64,
    "visible_bounds_width": 40, "visible_bounds_height": 40,
    "visible_bounds_offset": [0, 12, 0],
}


def cube(x, y, z, w, h, d):
    return {"origin": [x, y, z], "size": [w, h, d], "uv": [0, 0]}


def turn(point, pivot, angles):
    """Same Bedrock/GeckoLib model-space convention as ../geo_preview.rot."""
    x, y, z = (p-q for p, q in zip(point, pivot))
    rx, ry, rz = (math.radians(a) for a in (-angles[0], angles[1], -angles[2]))
    y, z = y*math.cos(rx)-z*math.sin(rx), y*math.sin(rx)+z*math.cos(rx)
    x, z = x*math.cos(ry)+z*math.sin(ry), -x*math.sin(ry)+z*math.cos(ry)
    x, y = x*math.cos(rz)-y*math.sin(rz), x*math.sin(rz)+y*math.cos(rz)
    return [v+p for v, p in zip((x, y, z), pivot)]


def relief(force):
    """6..20 orthogonal relief boxes per emblem; no rotated cubes."""
    if force == "motion":
        # Open, stepped square gear around a raised square drum.
        boxes = [cube(-14, 82, -114, 28, 5, 4), cube(-14, 105, -114, 28, 5, 4),
                 cube(-14, 87, -114, 5, 18, 4), cube(9, 87, -114, 5, 18, 4),
                 cube(-6, 90, -116, 12, 12, 6)]
        for x in (-10, 4):
            boxes.extend([cube(x, 76, -114, 6, 6, 4), cube(x, 110, -114, 6, 6, 4)])
        for y in (86, 100):
            boxes.extend([cube(-20, y, -114, 6, 6, 4), cube(14, y, -114, 6, 6, 4)])
        return boxes
    if force == "heat":
        # Actual open crucible mouth, narrowing belly, projecting pouring lip.
        return [cube(-16, 103, -116, 32, 5, 6), cube(-16, 95, -116, 5, 8, 6),
                cube(11, 95, -116, 5, 8, 6), cube(-11, 91, -114, 22, 4, 4),
                cube(-8, 87, -114, 16, 4, 4), cube(-5, 83, -113, 10, 4, 3),
                cube(-4, 97, -120, 8, 6, 10)]
    if force == "current":
        # Three squared winding turns; recessed returns and a small core.
        boxes = [cube(-4, 80, -114, 8, 32, 4)]
        for y in (82, 94, 106):
            boxes.extend([cube(-16, y, -117, 28, 4, 3),
                          cube(-16, y-6, -117, 4, 6, 3),
                          cube(8, y+4, -114, 4, 4, 4)])
        return boxes
    # Nested square terraces make a stepped lens; painting provides its facets.
    return [cube(-19, 77, -112, 38, 38, 2), cube(-15, 81, -114, 30, 30, 2),
            cube(-11, 85, -116, 22, 22, 2), cube(-7, 89, -118, 14, 14, 2),
            cube(-3, 93, -120, 6, 6, 2), cube(-20, 113, -113, 5, 3, 3)]


def build():
    materials = {}

    def add(bones, name, parent, pivot, boxes=(), material=None, finish=(),
            rotation=None, same=None, cracks=False):
        bone = {"name": name, "pivot": list(pivot)}
        if parent is not None:
            bone["parent"] = parent
        if rotation is not None:
            bone["rotation"] = list(rotation)
        if boxes:
            bone["cubes"] = copy.deepcopy(list(boxes))
        bones.append(bone)
        if material:
            spec = {"material": material, "finish": list(finish)}
            if same:
                spec["same"] = same
            if cracks:
                spec["cracks"] = "resonant"
            materials[name] = spec

    b = []
    add(b, "root", None, [0, 0, 0])
    add(b, "shell", "root", CENTER)
    # Every horizontal edge is the north/top edge, posed about the shell centre.
    horizontal = [cube(-96, 180, -96, 192, 12, 12),
                  cube(-95, 181, -97, 190, 10, 1),
                  cube(-94, 182, -98, 188, 8, 1)]
    vertical = [cube(-96, 0, -96, 12, 192, 12),
                cube(-97, 1, -97, 13, 190, 1),
                cube(-98, 2, -98, 14, 188, 1)]
    for kind, count, boxes, seams in (
        ("h", 8, horizontal, [cube(-84, 179, -95, 168, 1, 1)]),
        ("v", 4, vertical, [cube(-84, 12, -95, 1, 168, 1),
                             cube(-95, 12, -84, 1, 168, 1)]),
    ):
        for i in range(count):
            name = f"beam_{kind}_{i}"
            angles = [180 if i >= 4 else 0, -90*(i % 4), 0]
            add(b, name, "shell", CENTER, boxes, "nullium", ("seams", "chipped"),
                angles, f"beam_{kind}_0" if i else None)
            add(b, name+"_seams", name, CENTER, seams, "hoard_light", ("glow",),
                same=f"beam_{kind}_0_seams" if i else None)

    slab = [cube(-84, 184, -84, 84, 8, 84), cube(-82, 192, -82, 80, 1, 80)]
    for side in ("top", "bottom"):
        for i in range(4):
            name = f"cap_{side}_{i}"
            add(b, name, "shell", CENTER, slab, "nullium", ("seams",),
                [180 if side == "bottom" else 0, -90*i, 0],
                None if side == "top" and i == 0 else "cap_top_0")
            add(b, name+"_inner", name, CENTER,
                [cube(-84, 183, -84, 84, 1, 84)], "nullium_inner", ("seams",),
                same=None if side == "top" and i == 0 else "cap_top_0_inner")

    for n, (force, ramp) in enumerate(zip(FORCES, RAMPS)):
        face = f"face_{force}"
        add(b, face+"_turn", "shell", CENTER, rotation=[0, -90*n, 0])
        add(b, face, face+"_turn", [0, 6, -90])
        for i, (x, y) in enumerate(PLATES):
            name = f"{face}_plate_{i}"
            # Slab surface is the inset centre panel, bounded by four raised rails.
            boxes = [cube(x, y, -94, 72, 72, 8),
                     cube(x, y, -96, 72, 3, 2), cube(x, y+69, -96, 72, 3, 2),
                     cube(x, y+3, -96, 3, 66, 2), cube(x+69, y+3, -96, 3, 66, 2),
                     cube(x+5, y+5, -97, 4, 4, 3),
                     cube(x+63, y+63, -97, 4, 4, 3)]
            add(b, name, face, [x+36, y+36, -90], boxes,
                "nullium", ("seams", "chipped", "cracks"),
                same=None if n == i == 0 else "face_motion_plate_0", cracks=True)
            add(b, name+"_inner", name, [x+36, y+36, -90],
                [cube(x, y, -86, 72, 72, 1)], "nullium_inner", ("seams",),
                same=None if n == i == 0 else "face_motion_plate_0_inner")
        add(b, face+"_cross", face, [0, 96, -90], [
            cube(-12, 12, -94, 24, 168, 8),
            cube(-84, 84, -94, 72, 24, 8), cube(12, 84, -94, 72, 24, 8),
            cube(-12, 12, -95, 24, 4, 1), cube(-12, 176, -95, 24, 4, 1)],
            "nullium", ("seams",), same="face_motion_cross" if n else None)
        add(b, face+"_trim", face, [0, 96, -90], [
            cube(-.5, 12, -95, 1, 168, 1), cube(-84, 95.5, -95, 168, 1, 1)],
            ramp, ("seams",))
        add(b, face+"_emblem", face, [0, 96, -100],
            [cube(-24, 72, -110, 48, 48, 16)]+relief(force),
            ramp, ("seams", "chipped", "cracks"), cracks=True)
        lit = {
            "motion": cube(-2, 94, -117, 4, 4, 1),
            "heat": cube(-3, 76, -120, 6, 21, 1),
            "current": cube(10, 84, -118, 2, 24, 1),
            "light": cube(-2, 94, -121, 4, 4, 1),
        }[force]
        add(b, face+"_emblem_lit", face+"_emblem", [0, 96, -100],
            [lit], ramp, ("glow",))
        # Forward of the relief; the Lance can widen this exact hook later.
        add(b, face+"_slit", face, [0, 96, -122],
            [cube(-1, 76, -122, 2, 40, 1)], "hoard_light", ("glow",),
            same="face_motion_slit" if n else None)

    angle = math.degrees(math.asin(1/math.sqrt(3)))
    rays = []
    for width, start, length in ((12, 0, 32), (8, 32, 28), (4, 60, 20)):
        c = cube(96-width/2, 192-width/2, -96+start, width, width, length)
        c.update(pivot=[96, 192, -96], rotation=[angle, 135, 0])
        rays.append(c)
    for i in range(8):
        angles = [180 if i >= 4 else 0, -90*(i % 4), 0]
        corner = [round(v) for v in turn([96, 192, -96], CENTER, angles)]
        name = f"ray_{i}"
        add(b, name, "shell", corner)
        add(b, name+"_shape", name, CENTER, rays, "hoard_light", ("glow",),
            angles, "ray_0_shape" if i else None)
    for name, parent, size in (("heart", "root", 48), ("heart_mid", "heart", 24),
                               ("heart_core", "heart_mid", 8)):
        add(b, name, parent, CENTER,
            [cube(-size/2, 96-size/2, -size/2, size, size, size)],
            "hoard_light", ("glow",))

    star = []
    add(star, "root", None, [0, 0, 0])
    add(star, "star", "root", [0, 8, 0])
    add(star, "star_core", "star", [0, 8, 0], [cube(-3, 5, -3, 6, 6, 6)],
        "hoard_light", ("glow",))
    add(star, "star_shell", "star", [0, 8, 0], [cube(-5, 3, -5, 10, 10, 10)],
        "hoard_light", ("glow",))
    add(star, "star_rays", "star", [0, 8, 0], [
        cube(-1, 1, -1, 2, 14, 2), cube(-7, 7, -1, 14, 2, 2)],
        "hoard_light", ("glow",))
    for i, (x, y) in enumerate(itertools.product((-5, 5), (3, 13))):
        add(star, f"star_spark_{i}", "star_rays", [x, y, 0],
            [cube(x-.5, y-.5, -.5, 1, 1, 1)], "hoard_light", ("glow",),
            same="star_spark_0" if i else None)

    def geometry(description, bones):
        return {"format_version": "1.12.0",
                "minecraft:geometry": [{"description": description, "bones": bones}]}

    small_desc = {"identifier": "geometry.exile_frontier.hoard_star",
                  "texture_width": 32, "texture_height": 32,
                  "visible_bounds_width": 2, "visible_bounds_height": 2,
                  "visible_bounds_offset": [0, .5, 0]}
    idle = {
        "root": {"position": {"0.0": [0, 0, 0], "1.5": [0, 4, 0],
                               "3.0": [0, 0, 0], "4.5": [0, -4, 0], "6.0": [0, 0, 0]}},
        "heart_mid": {"rotation": {"0.0": [0, 0, 0], "1.5": [0, 90, 0],
                                    "3.0": [0, 180, 0], "4.5": [0, 270, 0],
                                    "6.0": [0, 360, 0]}},
        "heart": {"scale": {"0.0": [1, 1, 1], "1.5": [1.06]*3,
                             "3.0": [1, 1, 1], "4.5": [1.06]*3, "6.0": [1, 1, 1]}},
    }
    for i in range(8):
        phase = i*.375
        times = sorted({0., 6.} | {phase+1.5*k for k in range(5) if phase+1.5*k <= 6})
        idle[f"ray_{i}"] = {"scale": {
            str(t): [round(1.04-.04*math.cos(2*math.pi*(t-phase)/3), 8)]*3 for t in times}}
    animation = {"format_version": "1.8.0", "animations": {
        "animation.hollow_star.idle": {"loop": True, "animation_length": 6., "bones": idle}}}
    return geometry(DESCRIPTION, b), geometry(small_desc, star), materials, animation


def posed(bones, pose=None):
    """World vertices including nested pivots, cube rotations and animation scale."""
    index = {b["name"]: b for b in bones}
    pose = pose or {}

    def world(p, name):
        b, extra = index[name], pose.get(name, {})
        pivot = b["pivot"]
        p = [v+(c-v)*s for c, v, s in zip(p, pivot, extra.get("scale", [1]*3))]
        angles = [r+a for r, a in zip(b.get("rotation", [0]*3), extra.get("rotation", [0]*3))]
        p = turn(p, pivot, angles)
        p = [v+a for v, a in zip(p, extra.get("position", [0]*3))]
        return world(p, b["parent"]) if "parent" in b else p

    result = {}
    for b in bones:
        cubes = []
        for c in b.get("cubes", []):
            corners = itertools.product(*((v, v+s) for v, s in zip(c["origin"], c["size"])))
            cubes.append([world(turn(p, c.get("pivot", [0]*3), c.get("rotation", [0]*3)), b["name"])
                          for p in corners])
        result[b["name"]] = cubes
    return result


def bounds(points):
    return [(min(p[a] for p in points), max(p[a] for p in points)) for a in range(3)]


def covered(rectangles, lo=-96, hi=96, bottom=0, top=192):
    """Exact rectangle-union coverage, partitioned at every edge (no sample gaps)."""
    xs = sorted({lo, hi} | {max(lo, min(hi, v)) for r in rectangles for v in r[:2]})
    ys = sorted({bottom, top} | {max(bottom, min(top, v)) for r in rectangles for v in r[2:]})
    for x0, x1 in zip(xs, xs[1:]):
        for y0, y1 in zip(ys, ys[1:]):
            x, y = (x0+x1)/2, (y0+y1)/2
            assert any(a-1e-7 <= x <= b+1e-7 and c-1e-7 <= y <= d+1e-7
                       for a, b, c, d in rectangles), f"Shell hole: {x0,x1,y0,y1}"


def validate(geo, small, materials, animation):
    model, star = (g["minecraft:geometry"][0] for g in (geo, small))
    assert geo["format_version"] == small["format_version"] == "1.12.0"
    assert model["description"] == DESCRIPTION
    assert star["description"]["identifier"] == "geometry.exile_frontier.hoard_star"
    index = {b["name"]: b for b in model["bones"]}
    required = {"root": (None, [0, 0, 0]), "shell": ("root", CENTER),
                "heart": ("root", CENTER), "heart_mid": ("heart", CENTER),
                "heart_core": ("heart_mid", CENTER)}
    for prefix, count in (("beam_h", 8), ("beam_v", 4), ("cap_top", 4), ("cap_bottom", 4)):
        for i in range(count):
            required[f"{prefix}_{i}"] = ("shell", CENTER)
    for n, force in enumerate(FORCES):
        f = f"face_{force}"
        required[f+"_turn"] = ("shell", CENTER)
        required[f] = (f+"_turn", [0, 6, -90])
        assert index[f+"_turn"]["rotation"] == [0, -90*n, 0]
        assert "rotation" not in index[f]
        for i, (x, y) in enumerate(PLATES):
            required[f+f"_plate_{i}"] = (f, [x+36, y+36, -90])
        for suffix, pivot in (("cross", [0, 96, -90]), ("emblem", [0, 96, -100]),
                              ("slit", [0, 96, -122])):
            required[f+"_"+suffix] = (f, pivot)
        required[f+"_emblem_lit"] = (f+"_emblem", [0, 96, -100])
    for i in range(8):
        r = [180 if i >= 4 else 0, -90*(i % 4), 0]
        required[f"ray_{i}"] = ("shell", [round(v) for v in turn([96, 192, -96], CENTER, r)])
    for name, (parent, pivot) in required.items():
        assert index[name].get("parent") == parent and index[name]["pivot"] == pivot, name
    for data in (model, star):
        bones = {b["name"]: b for b in data["bones"]}
        assert len(bones) == len(data["bones"])
        for b in bones.values():
            seen, name = set(), b["name"]
            while name is not None:
                assert name not in seen, "Bone cycle"
                seen.add(name)
                name = bones[name].get("parent")
            for c in b.get("cubes", []):
                assert set(c) <= {"origin", "size", "uv", "pivot", "rotation"}
                assert c["uv"] == [0, 0]
                assert all(s > 0 and s*2 == round(s*2) for s in c["size"])
                assert all(v*2 == round(v*2) for v in c["origin"])
                assert "rotation" not in c or b["name"].startswith("ray_")
                assert b["name"] in materials
    for n in ("star", "star_core", "star_shell", "star_rays"):
        assert any(b["name"] == n for b in star["bones"])
    print(f"PASS 1: {len(required)} boss hooks, star rig, parents/pivots, half-grid boxes")

    for prefix, count in (("beam_h", 8), ("beam_v", 4), ("cap_top", 4), ("cap_bottom", 4)):
        for i in range(count):
            assert index[f"{prefix}_{i}"]["cubes"] == index[f"{prefix}_0"]["cubes"]
    assert index["cap_top_0"]["cubes"] == index["cap_bottom_0"]["cubes"]
    for force in FORCES:
        for suffix in ("cross", "trim", "slit", *(f"plate_{i}" for i in range(4))):
            assert index[f"face_{force}_{suffix}"]["cubes"] == index[f"face_motion_{suffix}"]["cubes"]
    for i in range(8):
        assert index[f"ray_{i}_shape"]["cubes"] == index["ray_0_shape"]["cubes"]
    all_bones = {b["name"]: b for g in (model, star) for b in g["bones"] if b.get("cubes")}
    allowed_ramps = {"nullium", "nullium_inner", "hoard_light", *RAMPS}
    area = 0
    for name, b in all_bones.items():
        spec = materials[name]
        assert spec["material"] in allowed_ramps
        assert set(spec["finish"]) <= {"seams", "glow", "chipped", "cracks"}
        if "same" in spec:
            original = all_bones[spec["same"]]
            assert "same" not in materials[spec["same"]], "Use direct canonical sharing"
            assert [c["size"] for c in b["cubes"]] == [c["size"] for c in original["cubes"]]
        else:
            area += sum(2*w*d+2*h*(w+d) for w, h, d in (c["size"] for c in b["cubes"]))
        if "_plate_" in name and not name.endswith("_inner") or name.endswith("_emblem"):
            assert spec.get("cracks") == "resonant"
    assert area < 300000
    print("PASS 2: identical face, beam, slab and ray cube lists; size-compatible shared UVs")
    print(f"PASS 3: unique sheet surface {area:g} / 300000 model-pixel squared (both models)")

    world = posed(model["bones"])
    frame = [p for name, boxes in world.items() if name.startswith("beam_") and not name.endswith("_seams")
             for box in boxes for p in box]
    whole = [p for boxes in world.values() for box in boxes for p in box]
    extent = bounds(whole)
    print("REST frame bounds:", [[round(v, 3) for v in pair] for pair in bounds(frame)])
    print("REST overall bounds:", [[round(v, 3) for v in pair] for pair in extent])
    print("REST overall axis spans:", [round(hi-lo, 3) for lo, hi in extent])
    # The rotated square tip has different support widths on Y versus X/Z.
    horizontal = 192+160/math.sqrt(3)+4*(1/math.sqrt(2)+1/math.sqrt(6))
    vertical = 192+160/math.sqrt(3)+4*math.sqrt(2/3)
    assert all(abs((hi-lo)-expected) < 1e-6
               for (lo, hi), expected in zip(extent, (horizontal, vertical, horizontal)))
    print("NOTE: exact 32+28+20 diagonal rays imply ~288 axis span; brief's ~320 is approximate.")
    structural = [name for name in world if name.startswith("beam_") and not name.endswith("_seams")]
    for n, force in enumerate(FORCES):
        names = structural+[f"face_{force}_cross"]+[f"face_{force}_plate_{i}" for i in range(4)]
        rectangles = []
        for name in names:
            for box in world[name]:
                local = [turn(p, CENTER, [0, 90*n, 0]) for p in box]
                (x0, x1), (y0, y1), (z0, z1) = bounds(local)
                if z0 <= -90+1e-6 and z1 >= -90-1e-6:
                    rectangles.append(tuple(round(v, 6) for v in (x0, x1, y0, y1)))
        covered(rectangles)
        # Check the real hinge: +90 X lowers the top edge outward to the north.
        opened = posed(model["bones"], {f"face_{force}": {"rotation": [90, 0, 0]}})
        p = turn(opened[f"face_{force}_plate_2"][0][-1], CENTER, [0, 90*n, 0])
        assert p[2] < -180 and abs(p[1]-6) <= 8, (force, p)
        # Removing a plate and its children creates an unobstructed view inside.
        p = [PLATES[0][0]+36, PLATES[0][1]+36, -90]
        assert not any(c["origin"][0] < p[0] < c["origin"][0]+c["size"][0] and
                       c["origin"][1] < p[1] < c["origin"][1]+c["size"][1]
                       for c in index[f"face_{force}_cross"]["cubes"])
    # The top/bottom each have a genuine four-slab cover, without a solid interior.
    for label, height in (("top", 188), ("bottom", 4)):
        rectangles = []
        for name in structural+[f"cap_{label}_{i}" for i in range(4)]:
            for box in world[name]:
                (x0, x1), (y0, y1), (z0, z1) = bounds(box)
                if y0 <= height+1e-6 and y1 >= height-1e-6:
                    rectangles.append(tuple(round(v, 6) for v in (x0, x1, z0, z1)))
        covered(rectangles, bottom=-96, top=96)
    print("PASS 4: all six faces closed (exact coverage), four hinges open outward, plate holes remain")

    clip = animation["animations"]["animation.hollow_star.idle"]
    assert animation["format_version"] == "1.8.0" and clip["loop"] and clip["animation_length"] == 6
    idle = clip["bones"]
    assert set(idle) == {"root", "heart", "heart_mid", *(f"ray_{i}" for i in range(8))}
    assert idle["root"]["position"]["1.5"] == [0, 4, 0]
    assert idle["root"]["position"]["4.5"] == [0, -4, 0]
    assert idle["heart_mid"]["rotation"]["6.0"] == [0, 360, 0]
    assert idle["heart"]["scale"]["0.0"] == idle["heart"]["scale"]["3.0"] == idle["heart"]["scale"]["6.0"]
    for name, channels in idle.items():
        assert name in index
        for kind, keys in channels.items():
            assert min(map(float, keys)) == 0 and max(map(float, keys)) == 6
            assert all(0 <= float(t) <= 6 for t in keys)
            if kind != "rotation":
                assert all(abs(a-b) < 1e-7 for a, b in zip(keys["0.0"], keys["6.0"]))
    counts = [sum(len(b.get("cubes", [])) for b in g["bones"]) for g in (model, star)]
    assert 160 <= counts[0] <= 320 and sum(counts) <= 320
    assert counts[1] == 8
    print(f"PASS 5: {counts[0]} Hollow Star cubes + {counts[1]} hoard star cubes = {sum(counts)} total")
    print("PASS: six-second idle, +/-4 bob, one heart turn, two heart pulses, staggered looping rays")


def main():
    names = ("hollow_star_chatgpt.geo.json", "hoard_star_chatgpt.geo.json", "hollow_star_chatgpt.materials.json",
             "hollow_star_chatgpt.animation.json")
    outputs = build()
    for name, data in zip(names, outputs):
        (HERE/name).write_text(json.dumps(data, indent=2)+"\n")
    loaded = [json.loads((HERE/name).read_text()) for name in names]
    validate(*loaded)
    print("Validated four saved JSON files. Draft shape only; no skin packing or game run.")


if __name__ == "__main__":
    main()
