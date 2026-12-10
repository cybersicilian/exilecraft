#!/usr/bin/env python3
"""Build the Prism Choir shape, materials and idle, using prism_choir_raw.png.

Done: required rig and exact repeated cube lists; 180..300 half-grid boxes;
shared sheet <70000; rest span about 116, tips y=0/36, lips y=45; looping idle.
Plan: construct canonical parts -> repeat through joint frames -> serialize ->
validate the files on disk. Run: python3 -B prism_choir_build.py.

Decisions: the model prompt's Y-up rig takes precedence over the older design
doc's Y-down table. The nominal 116-wide crown measures 113.29 at rest because
16-wide mouths sit at radius 50 and 22.5-degree bearings. The heart's 24x8x24
band is a four-rail frame, leaving the key visible through the crystal core.
Painting, UV packing, other clips and game integration belong to the pack tools.
No Gradle, git, texture generation or edits outside the four model deliverables.
"""
from __future__ import annotations

import itertools
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
TINTS = ("rose", "amber", "lemon", "mint", "sky", "lilac", "peach", "pearl")
DESCRIPTION = {
    "identifier": "geometry.exile_frontier.prism_choir",
    "texture_width": 64, "texture_height": 64,
    "visible_bounds_width": 9, "visible_bounds_height": 5,
    "visible_bounds_offset": [0, 1.5, 0],
}


def cube(x, y, z, w, h, d):
    return {"origin": [x, y, z], "size": [w, h, d], "uv": [0, 0]}


def ring(x, y, z, width, height, wall):
    """Four non-overlapping walls; an actual open square, not a capped slab."""
    r = width / 2
    return [cube(x-r, y, z-r, width, height, wall),
            cube(x-r, y, z+r-wall, width, height, wall),
            cube(x-r, y, z-r+wall, wall, height, width-2*wall),
            cube(x+r-wall, y, z-r+wall, wall, height, width-2*wall)]


def build():
    bones, materials = [], {}

    def add(name, parent, pivot, boxes=(), material=None, finish=(),
            rotation=None, same=None, cracks=False):
        b = {"name": name, "pivot": list(pivot)}
        if parent is not None:
            b["parent"] = parent
        if rotation is not None:
            b["rotation"] = list(rotation)
        if boxes:
            b["cubes"] = list(boxes)
        bones.append(b)
        if material:
            spec = {"material": material, "finish": list(finish)}
            if same:
                spec["same"] = same
            if cracks:
                spec["cracks"] = "glass"
            materials[name] = spec

    add("root", None, (0, 0, 0))
    add("hoop", "root", (0, 24, 0))
    for n in range(8):
        name = f"hoop_seg_{n}"
        # Tangent beam; the positive-Z end owns the whole knuckle at the seam.
        add(name, "hoop", (0, 24, 0), [
            cube(48.5, 22.5, -21, 3, 3, 42),
            cube(49, 25.5, -20.5, 2, 1, 41),
            cube(48, 23, -20, .5, 2, 40),
            cube(51.5, 23, -20, .5, 2, 40),
            cube(47.5, 21.5, 18.5, 5, 5, 5),
            cube(47, 22.5, 19.5, .5, 3, 3),
            cube(52.5, 22.5, 19.5, .5, 3, 3),
            cube(48.5, 26.5, 19.5, 3, .5, 3),
            cube(48.5, 21, 19.5, 3, .5, 3),
        ], "prism_glass", ("seams", "frost"), (0, -45*n, 0),
            same="hoop_seg_0" if n else None, cracks=True)
        add(name+"_underside", name, (50, 24, 0),
            [cube(49, 22, -20.5, 2, .5, 41)], "prism_deep", ("frost",),
            same="hoop_seg_0_underside" if n else None)
        add(name+"_fitting", name, (50, 24, 21),
            [cube(47, 24.5, 20.5, 6, .5, 1)], "chrome", ("seams",),
            same="hoop_seg_0_fitting" if n else None)

    for n in range(4):
        name = f"spoke_{n}"
        add(name, "hoop", (0, 24, 0), [cube(12, 23, -1, 38, 2, 2)],
            "prism_glass", ("frost",), (0, -90*n, 0),
            same="spoke_0" if n else None)
        add(name+"_collar", name, (31, 24, 0),
            [cube(29.5, 22.5, -1.5, 3, 3, 3)], "prism_deep", ("frost",),
            same="spoke_0_collar" if n else None)

    for n, tint in enumerate(TINTS):
        name = f"bell_{n}"
        add(name+"_arm", "hoop", (0, 24, 0), rotation=(0, -(22.5+45*n), 0))
        # Ten primary boxes: crown, shoulder, waist, flare, four lip walls,
        # and two proud vertical facet ridges. No cube caps the upper mouth.
        add(name, name+"_arm", (50, 24, 0), [
            cube(47, 26, -3, 6, 2, 6),
            cube(45, 28, -5, 10, 4, 10),
            cube(44, 32, -6, 12, 6, 12),
            cube(43, 38, -7, 14, 4, 14),
            *ring(50, 42, 0, 16, 3, 3),
            cube(43.5, 32, -3, .5, 6, 6),
            cube(56, 32, -3, .5, 6, 6),
        ], "prism_glass", ("seams", "frost"),
            same="bell_0" if n else None, cracks=True)
        add(name+"_inner_rim", name, (50, 45, 0), ring(50, 44.5, 0, 10, .5, .5),
            "prism_deep", ("frost",), same="bell_0_inner_rim" if n else None)
        add(name+"_cradle", name, (50, 24, 0), [
            cube(46, 24, -1, 8, 2, 2),
            cube(45, 25, -1, 2, 4, 2),
            cube(53, 25, -1, 2, 4, 2),
        ], "chrome", ("seams",), same="bell_0_cradle" if n else None)
        add(name+"_band", name, (50, 35, 0), ring(50, 34, 0, 14, 2, 1),
            "tint_"+tint, ("frost",))
        add(name+"_clapper", name, (50, 46, 0), [cube(49, 47, -1, 2, 4, 2)],
            "resonance", ("frost", "glow"), same="bell_0_clapper" if n else None)

    add("heart", "root", (0, 18, 0), [cube(-8, 10, -8, 16, 16, 16)],
        "prism_glass", ("seams", "frost"), cracks=True)
    add("heart_band", "heart", (0, 18, 0), ring(0, 14, 0, 24, 8, 4),
        "prism_deep", ("seams", "frost"), rotation=(0, 45, 0))
    facets = [((12.5, 18, 0), cube(12, 12, -5, 1, 12, 10)),
              ((0, 18, 12.5), cube(-5, 12, 12, 10, 12, 1)),
              ((-12.5, 18, 0), cube(-13, 12, -5, 1, 12, 10)),
              ((0, 18, -12.5), cube(-5, 12, -13, 10, 12, 1))]
    for n, (pivot, plate) in enumerate(facets):
        add(f"heart_facet_{n}", "heart_band", pivot, [plate],
            "prism_glass", ("seams", "frost"))
    add("heart_tip_top", "heart", (0, 26, 0), [
        cube(-6, 26, -6, 12, 3, 12), cube(-5, 29, -5, 10, 3, 10),
        cube(-3, 32, -3, 6, 2, 6), cube(-1, 34, -1, 2, 2, 2),
    ], "prism_glass", ("frost",))
    add("heart_tip_bottom", "heart", (0, 10, 0), [
        cube(-6, 7, -6, 12, 3, 12), cube(-5, 4, -5, 10, 3, 10),
        cube(-3, 2, -3, 6, 2, 6), cube(-1, 0, -1, 2, 2, 2),
    ], "prism_glass", ("frost",))
    # A hollow rectangular bow makes the shank and bit read as an old door key.
    add("key", "heart", (0, 18, 0), [
        cube(-2, 13, -2, 4, 10, 4), cube(0, 13, -1, 6, 4, 2),
        cube(-3, 24, -1, 6, 1, 2), cube(-3, 21, -1, 6, 1, 2),
        cube(-3, 22, -1, 1, 2, 2), cube(2, 22, -1, 1, 2, 2),
    ], "resonance", ("frost", "glow"))
    geo = {"format_version": "1.12.0", "minecraft:geometry": [
        {"description": DESCRIPTION, "bones": bones}]}
    return geo, materials


def idle():
    channels = {"hoop": {"rotation": {"0.0": [0, 0, 0], "18.0": [0, -360, 0]}},
                "key": {"rotation": {"0.0": [0, 0, 0], "18.0": [0, 360, 0]}}}
    # Samples are linear keyframes: no Molang or runtime-dependent expression.
    times = [i * .1875 for i in range(97)]
    clean = lambda x: round(x, 6) if abs(x) > 1e-8 else 0
    for n in range(8):
        channels[f"bell_{n}_clapper"] = {"position": {
            str(t): [0, clean(math.sin(2*math.pi*t/3-n*math.pi/4)), 0] for t in times}}
    channels["heart"] = {"rotation": {
        str(t): [clean(2*math.sin(2*math.pi*t/18)), 0,
                 clean(2*math.cos(2*math.pi*t/18))] for t in times}}
    return {"format_version": "1.8.0", "animations": {"animation.prism_choir.idle": {
        "loop": True, "animation_length": 18.0, "bones": channels}}}


def rotate(point, angles):
    """GeckoLib in file coordinates: Z @ Y @ X, angle signs (-X,+Y,-Z)."""
    x, y, z = point
    ax, ay, az = map(math.radians, (-angles[0], angles[1], -angles[2]))
    y, z = math.cos(ax)*y-math.sin(ax)*z, math.sin(ax)*y+math.cos(ax)*z
    x, z = math.cos(ay)*x+math.sin(ay)*z, -math.sin(ay)*x+math.cos(ay)*z
    return [math.cos(az)*x-math.sin(az)*y, math.sin(az)*x+math.cos(az)*y, z]


def posed(bones, pose=None):
    index = {b["name"]: b for b in bones}
    pose = pose or {}

    def turn(p, pivot, angles):
        q = rotate([p[i]-pivot[i] for i in range(3)], angles)
        return [q[i]+pivot[i] for i in range(3)]

    def world(p, name):
        b = index[name]
        extra = pose.get(name, {})
        angles = [a+d for a, d in zip(b.get("rotation", [0, 0, 0]),
                                      extra.get("rotation", [0, 0, 0]))]
        p = turn(p, b["pivot"], angles)
        p = [p[i]+extra.get("position", [0, 0, 0])[i] for i in range(3)]
        return world(p, b["parent"]) if "parent" in b else p

    out = {}
    for b in bones:
        points = []
        for c in b.get("cubes", []):
            for p in itertools.product(*( (v, v+s) for v, s in zip(c["origin"], c["size"]))):
                if "rotation" in c:
                    p = turn(p, c["pivot"], c["rotation"])
                points.append(world(p, b["name"]))
        out[b["name"]] = points
    return out


def validate(geo, materials, animation):
    assert geo["format_version"] == "1.12.0"
    assert len(geo["minecraft:geometry"]) == 1
    model = geo["minecraft:geometry"][0]
    assert model["description"] == DESCRIPTION
    bones = model["bones"]
    index = {b["name"]: b for b in bones}
    assert len(index) == len(bones)
    expected = {"root": (None, [0, 0, 0]), "hoop": ("root", [0, 24, 0]),
                "heart": ("root", [0, 18, 0]), "heart_band": ("heart", [0, 18, 0]),
                "heart_tip_top": ("heart", [0, 26, 0]),
                "heart_tip_bottom": ("heart", [0, 10, 0]), "key": ("heart", [0, 18, 0])}
    for n in range(8):
        expected[f"hoop_seg_{n}"] = ("hoop", [0, 24, 0])
        expected[f"bell_{n}_arm"] = ("hoop", [0, 24, 0])
        expected[f"bell_{n}"] = (f"bell_{n}_arm", [50, 24, 0])
        expected[f"bell_{n}_band"] = (f"bell_{n}", [50, 35, 0])
        expected[f"bell_{n}_clapper"] = (f"bell_{n}", [50, 46, 0])
        assert index[f"hoop_seg_{n}"]["rotation"] == [0, -45*n, 0]
        assert index[f"bell_{n}_arm"]["rotation"] == [0, -(22.5+45*n), 0]
    for n, pivot in enumerate(([12.5, 18, 0], [0, 18, 12.5],
                                [-12.5, 18, 0], [0, 18, -12.5])):
        expected[f"spoke_{n}"] = ("hoop", [0, 24, 0])
        expected[f"heart_facet_{n}"] = ("heart_band", pivot)
        assert index[f"spoke_{n}"]["rotation"] == [0, -90*n, 0]
    assert index["heart_band"]["rotation"] == [0, 45, 0]
    for name, (parent, pivot) in expected.items():
        assert index[name].get("parent") == parent, name+" parent"
        assert index[name]["pivot"] == pivot, name+" pivot"
    for b in bones:
        seen, current = set(), b["name"]
        while current is not None:
            assert current not in seen, "Bone cycle"
            seen.add(current)
            current = index[current].get("parent")
    print(f"PASS 1: {len(expected)} required bones, parents, pivots and rest rotations")

    repeated = 0
    for prefix, count, suffixes in (("bell", 8, ("", "_band", "_clapper", "_inner_rim", "_cradle")),
                                     ("hoop_seg", 8, ("", "_underside", "_fitting")),
                                     ("spoke", 4, ("", "_collar"))):
        for n in range(1, count):
            for suffix in suffixes:
                name, source = f"{prefix}_{n}{suffix}", f"{prefix}_0{suffix}"
                assert index[name]["cubes"] == index[source]["cubes"], name
                if suffix != "_band":
                    assert materials[name]["same"] == source, name+" shared skin"
                repeated += 1
    print(f"PASS 2: {repeated} repeated cube lists match their canonical part exactly")

    area, count = 0, 0
    ramps = {"prism_glass", "prism_deep", "chrome", "resonance", *("tint_"+t for t in TINTS)}
    for b in bones:
        name = b["name"]
        if not b.get("cubes"):
            continue
        spec = materials[name]
        assert spec["material"] in ramps
        assert set(spec["finish"]) <= {"seams", "frost", "glow", "chipped"}
        if spec["material"] != "chrome":
            assert "frost" in spec["finish"], name
        if spec["material"] == "resonance":
            assert "glow" in spec["finish"], name
        if "same" in spec:
            source = materials[spec["same"]]
            assert "same" not in source and spec["material"] == source["material"]
            assert spec["finish"] == source["finish"]
        for c in b["cubes"]:
            assert set(c) == {"origin", "size", "uv"}, name+" cube fields"
            assert c["uv"] == [0, 0]
            assert all(math.isfinite(v) and v*2 == round(v*2) for v in c["origin"])
            assert all(math.isfinite(v) and v > 0 and v*2 == round(v*2) for v in c["size"])
            w, h, d = c["size"]
            if "same" not in spec:
                area += 2*w*d+2*h*(w+d)
            count += 1
    for n, tint in enumerate(TINTS):
        assert materials[f"bell_{n}_band"]["material"] == "tint_"+tint
        assert "same" not in materials[f"bell_{n}_band"]
        assert materials[f"bell_{n}"]["cracks"] == "glass"
        assert materials[f"hoop_seg_{n}"]["cracks"] == "glass"
    assert materials["heart"]["cracks"] == "glass"
    assert area < 70000, area
    print(f"PASS 3: sheet surface total {area:,.1f} < 70,000; materials, sharing, half-grid and UV valid")

    points = posed(bones)
    all_points = [p for group in points.values() for p in group]
    lo = [min(p[i] for p in all_points) for i in range(3)]
    hi = [max(p[i] for p in all_points) for i in range(3)]
    span = [hi[i]-lo[i] for i in range(3)]
    assert all(abs(span[i]-116) < 4 for i in (0, 2)), span
    assert abs(lo[1]) < 1e-8
    assert max(p[1] for p in points["heart_tip_top"]) == 36
    assert min(p[1] for p in points["heart_tip_bottom"]) == 0
    for n in range(8):
        assert max(p[1] for p in points[f"bell_{n}"]) == 45
        assert min(p[1] for p in points[f"bell_{n}_clapper"]) == 47
    print(f"PASS 4: posed rest min={[round(v, 3) for v in lo]}, max={[round(v, 3) for v in hi]}")
    print(f"        span={span[0]:.3f} x {span[1]:.3f} x {span[2]:.3f}; heart y=0..36; lips y=45; clapper gap=2")
    assert 180 <= count <= 300, count
    print(f"PASS 5: {count} cubes (180..300)")

    # The mouth is open through its rim and walls, with the well floor at y42.
    for name in ("bell_0", "bell_0_inner_rim"):
        for c in index[name]["cubes"]:
            x, y, z = c["origin"]
            w, h, d = c["size"]
            assert not (y+h > 42 and x < 54.5 and x+w > 45.5 and z < 4.5 and z+d > -4.5)
    for c in index["key"]["cubes"]:
        x, y, z = c["origin"]
        w, h, d = c["size"]
        assert 10 < y and y+h < 26
        assert max(math.hypot(a, b) for a in (x, x+w) for b in (z, z+d)) < 8
    assert animation["format_version"] == "1.8.0"
    assert set(animation["animations"]) == {"animation.prism_choir.idle"}
    clip = animation["animations"]["animation.prism_choir.idle"]
    assert clip["loop"] is True and clip["animation_length"] == 18.0
    assert set(clip["bones"]) == {"hoop", "heart", "key", *(f"bell_{n}_clapper" for n in range(8))}
    assert clip["bones"]["hoop"]["rotation"] == {"0.0": [0, 0, 0], "18.0": [0, -360, 0]}
    for name, channels in clip["bones"].items():
        for channel, frames in channels.items():
            times = sorted(map(float, frames))
            assert times[0] == 0 and times[-1] == 18
            assert all(len(v) == 3 and all(math.isfinite(a) for a in v) for v in frames.values())
            first, last = frames[str(times[0])], frames[str(times[-1])]
            assert all(abs(a-b) < 1e-6 or channel == "rotation" and abs((a-b) % 360) < 1e-6
                       for a, b in zip(first, last)), name+" loop seam"
            if name.endswith("_clapper"):
                assert channel == "position"
                ys = [v[1] for v in frames.values()]
                assert min(ys) == -1 and max(ys) == 1
                n = int(name.split("_")[1])
                for t, v in frames.items():
                    assert abs(v[1]-math.sin(2*math.pi*float(t)/3-n*math.pi/4)) < 1e-6
            if name == "heart":
                assert all(abs(v[0]) <= 2 and abs(v[2]) <= 2 for v in frames.values())
    print("PASS 6: open mouths; key stays inside core throughout its turn; 18s idle loops; clapper ripple +/-1; heart sway +/-2")


def main():
    geo, materials = build()
    outputs = {"geo": geo, "materials": materials, "animation": idle()}
    for suffix, data in outputs.items():
        (HERE / f"prism_choir_chatgpt.{suffix}.json").write_text(json.dumps(data, indent=2, allow_nan=False)+"\n")
    # Check the serialized deliverables, not only the in-memory construction.
    disk = {suffix: json.loads((HERE / f"prism_choir_chatgpt.{suffix}.json").read_text()) for suffix in outputs}
    validate(disk["geo"], disk["materials"], disk["animation"])


if __name__ == "__main__":
    main()
