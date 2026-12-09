#!/usr/bin/env python3
"""Build the clam draft from clam_raw.png. Run: python3 clam_build.py.

Done criteria: 8--45 whole-pixel boxes with the required rig; sheet-sampled
ramps and brown/white swaps; all four clips pass serialized-key FK checks.
Plan: shape the stepped fan and hollow upper valve; sample colours; author
hinge motion; write/reload all five JSON files and validate the saved data.
Only clam JSON files are written. Pillow is required. No texture painting,
UV packing, installation, git, Gradle or game launch belongs to this stage.

The closed shell measures 6 x 3.125 x 5 pixels. Whole-pixel cube sizes can
have fractional origins, as in the rat example. A recessed pink mantle and
one 1-pixel pearl sit inside the vaulted upper valve. The pearl remains a
separate game-controlled bone, without animation visibility or glow.
Close explicitly begins at open's endpoint, resolving the generic 'start
from rest' instruction in favour of the specified 'shut from open' action.
The stationary bottom valve grounds every clip; no ground solver is used.
"""
from __future__ import annotations

import copy
import itertools
import json
import math
from collections import Counter
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ZERO = [0., 0., 0.]
IDENTITY = [[1., 0., 0.], [0., 1., 0.], [0., 0., 1.]]
PARENTS = {"root": None, "bottom_shell": "root", "top_shell": "root",
           "flesh": "bottom_shell", "pearl": "bottom_shell"}
DURATIONS = {"open": .6, "close": .4, "idleOpen": 3., "idleClosed": 4.}
LOOPS = {"idleOpen", "idleClosed"}
SHARED = {"ink", "bone", "horn", "fur_tint"}
HZ = 100


def box(origin, size):
    return {"origin": list(origin), "size": list(size), "uv": [0, 0]}


def geometry():
    bones, materials = [], {}

    def bone(name, parent, pivot, material=None, cubes=()):
        b = {"name": name, "pivot": list(pivot)}
        if parent is not None:
            b["parent"] = parent
        if cubes:
            b["cubes"] = list(cubes)
            materials[name] = {"material": material}
        bones.append(b)

    bone("root", None, [0, 0, 0])
    # Fan broadens toward -Z, then trims its front corners in one voxel step.
    bone("bottom_shell", "root", [0, 0, 1.5], "clam_shell", [
        box([-2, 0, -3], [4, 1, 1]),
        box([-3, 0, -2], [6, 1, 2]),
        box([-2, 0, 0], [4, 1, 1]),
        box([-1, 0, 1], [2, 1, 1]),
    ])
    # Perimeter at the seam, with a raised central rib and paired shoulder
    # ribs above it: the crown has a real cavity for the pearl when closed.
    upper = [box([-2, 1.125, -3], [4, 1, 1]),
             box([-1, 1.125, 1], [2, 1, 1]),
             box([-1, 2.125, -2], [2, 1, 4])]
    for sign in (1, -1):
        for origin, size in [([2, 1.125, -2], [1, 1, 2]),
                             ([1, 1.125, 0], [1, 1, 1]),
                             ([1, 1.75, -2], [1, 1, 3])]:
            o = list(origin)
            if sign < 0:
                o[0] = -o[0] - size[0]
            upper.append(box(o, size))
    bone("top_shell", "root", [0, 1.125, 2], "clam_shell", upper)
    bone("flesh", "bottom_shell", [0, 1, -1], "clam_flesh", [
        box([-2, .125, -2], [4, 1, 2]),
        box([-1, .125, 0], [2, 1, 1]),
    ])
    bone("pearl", "bottom_shell", [0, 1.625, -1], "clam_pearl", [
        box([-.5, 1.125, -1.5], [1, 1, 1]),
    ])
    desc = {"identifier": "geometry.exile_core.clam", "texture_width": 64,
            "texture_height": 64, "visible_bounds_width": 2,
            "visible_bounds_height": 1.5, "visible_bounds_offset": [0, .5, 0]}
    return {"format_version": "1.12.0", "minecraft:geometry": [
        {"description": desc, "bones": bones}]}, materials


def luminance(rgb):
    return .2126 * rgb[0] + .7152 * rgb[1] + .0722 * rgb[2]


def sheet_ramps():
    # Coordinates identify colour sources on the generated concept, not a
    # hand-painted substitute. Pick actual prevalent pixels nearest these
    # luminance targets; save no derived/averaged/interpolated colours.
    specs = {
        "clam_shell": ((145, 290, 590, 402), [90, 125, 155, 185, 205], "shell"),
        "clam_shell_white": ((145, 104, 570, 286), [150, 175, 195, 215, 235], "shell"),
        "clam_flesh": ((950, 815, 1190, 858), [145, 170, 190, 210], "pink"),
        "clam_pearl": ((1048, 751, 1146, 830), [185, 210, 230, 245], "pearl"),
    }
    with Image.open(HERE / "clam_raw.png") as image:
        assert image.format == "PNG" and image.size == (1536, 1024)
        rgb = image.convert("RGB")
        counts = Counter(rgb.getdata())
        ramps = {}
        for name, (rect, levels, kind) in specs.items():
            local = Counter(rgb.crop(rect).getdata())
            candidates = []
            for colour, count in local.items():
                r, g, b = colour
                if count < 5 or (r > 180 and b > 180 and g < 70):
                    continue
                if kind == "shell" and not (r > g > b and r - b < 85):
                    continue
                if kind == "pink" and not (r > g and b >= g and r - b < 100):
                    continue
                if kind == "pearl" and not (r >= g >= b and r - b < 42):
                    continue
                candidates.append(colour)
            chosen = []
            for level in levels:
                choices = [c for c in candidates if c not in chosen]
                assert choices, (name, "insufficient sheet colours")
                chosen.append(min(choices, key=lambda c: (
                    abs(luminance(c) - level), -local[c], c)))
            ramps[name] = [bytes(c).hex() for c in sorted(chosen, key=luminance)]
    return ramps, counts


def variants():
    return {"brown": {"swap": {}},
            "white": {"swap": {"clam_shell": "clam_shell_white"}}}


def ease(u):
    return u * u * (3 - 2 * u)


def authored_pose(name, u):
    pulse = 0.
    if name == "open":
        if u <= .8:
            angle = -52 * ease(u / .8)
        else:
            angle = -52 + 2 * ease((u - .8) / .2)
    elif name == "close":
        # Brief tension, decisive snap, then settle completely closed.
        angle = -50 * (1 - ease(min(1., max(0., (u - .12) / .68))))
    elif name == "idleOpen":
        breath = math.sin(math.pi * u) ** 2
        angle = -50 - 2 * breath
        pulse = .08 * breath
    else:
        # A single short, non-penetrating valve tremor in a four-second rest.
        v = (u - .62) / .16
        angle = -.9 * math.sin(math.pi * v) ** 2 if 0 < v < 1 else 0.
    return {"top_shell": {"rotation": [angle, 0., 0.]},
            "flesh": {"position": [0., pulse, 0.]}}


def animations():
    clips = {}
    for name, duration in DURATIONS.items():
        channels = {}
        count = round(duration * HZ)
        for i in range(count + 1):
            pose = authored_pose(name, 0. if name in LOOPS and i == count else i / count)
            for bone, data in pose.items():
                for channel, value in data.items():
                    channels.setdefault(bone, {}).setdefault(channel, {})[
                        f"{i / HZ:.2f}"] = [round(v, 6) for v in value]
        clips[f"animation.clam.{name}"] = {
            "loop": name in LOOPS, "animation_length": duration, "bones": channels}
    return {"format_version": "1.8.0", "animations": clips}


def mv(m, v):
    return [sum(a * b for a, b in zip(row, v)) for row in m]


def mm(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3))
             for j in range(3)] for i in range(3)]


def add(a, b):
    return [x + y for x, y in zip(a, b)]


def rotation(angles):
    # Same Bedrock/GeckoLib file-axis conversion as the completed rat example.
    x, y, z = map(math.radians, [-angles[0], angles[1], -angles[2]])
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mm(rx, mm(ry, rz))


def corners(cube):
    return itertools.product(*[(v, v + s) for v, s in zip(cube["origin"], cube["size"])])


def points(bones, pose):
    done = {}
    for b in bones:
        r = rotation(pose.get(b["name"], {}).get("rotation", ZERO))
        pivot = b["pivot"]
        rp = mv(r, pivot)
        t = add([pivot[i] - rp[i] for i in range(3)],
                pose.get(b["name"], {}).get("position", ZERO))
        pr, pt = done.get(b.get("parent"), (IDENTITY, ZERO))
        world_r, world_t = mm(pr, r), add(mv(pr, t), pt)
        done[b["name"]] = world_r, world_t
        for cube in b.get("cubes", []):
            for p in corners(cube):
                yield b["name"], add(mv(world_r, p), world_t)


def sampled_pose(clip, time):
    pose = {}
    t = max(0., min(time, clip["animation_length"]))
    for bone, channels in clip["bones"].items():
        for channel, keys in channels.items():
            index = min(int(t * HZ + 1e-8), len(keys) - 1)
            a = keys[f"{index / HZ:.2f}"]
            b = keys[f"{min(index + 1, len(keys) - 1) / HZ:.2f}"]
            f = max(0., min(1., t * HZ - index))
            pose.setdefault(bone, {})[channel] = [x + f * (y - x) for x, y in zip(a, b)]
    return pose


def validate(geo, materials, ramps, looks, anim, sheet_counts):
    assert geo["format_version"] == "1.12.0" and anim["format_version"] == "1.8.0"
    model = geo["minecraft:geometry"][0]
    assert model["description"] == geometry()[0]["minecraft:geometry"][0]["description"]
    bones = model["bones"]
    by_name = {b["name"]: b for b in bones}
    assert len(by_name) == len(bones)
    for name, parent in PARENTS.items():
        assert name in by_name and by_name[name].get("parent") == parent
        print(f"PASS bone {name}: parent={parent}, pivot={by_name[name]['pivot']}")
    assert by_name["root"]["pivot"] == [0, 0, 0]
    assert by_name["top_shell"]["pivot"] == [0, 1.125, 2]
    total, area, seen = 0, 0, set()
    for bone in bones:
        assert set(bone) <= {"name", "parent", "pivot", "cubes"}
        assert bone.get("parent") is None or bone["parent"] in seen
        seen.add(bone["name"])
        if bone.get("cubes"):
            assert materials[bone["name"]]["material"] in set(ramps) | SHARED
        for c in bone.get("cubes", []):
            assert set(c) == {"origin", "size", "uv"} and c["uv"] == [0, 0]
            assert len(c["origin"]) == len(c["size"]) == 3
            assert all(type(s) is int and s > 0 for s in c["size"])
            assert all(math.isfinite(v) for v in c["origin"])
            w, h, d = c["size"]
            total += 1
            area += 2 * w * d + 2 * h * (w + d)
        if bone["name"].endswith("_r"):
            twin = by_name[bone["name"][:-1] + "l"]
            assert bone["pivot"] == [-twin["pivot"][0], *twin["pivot"][1:]]
            assert bone.get("parent") == twin.get("parent", "").replace("_l", "_r")
            reflected = copy.deepcopy(twin.get("cubes", []))
            for c in reflected:
                c["origin"][0] = -c["origin"][0] - c["size"][0]
            assert bone.get("cubes", []) == reflected
    assert 8 <= total <= 45 and area <= 64 * 64
    assert by_name["pearl"]["cubes"][0]["size"] == [1, 1, 1]
    rest = [p for _, p in points(bones, {})]
    extent = [(min(p[i] for p in rest), max(p[i] for p in rest)) for i in range(3)]
    assert extent == [(-3., 3.), (0., 3.125), (-3., 2.)]
    # The unpaired clam is bilaterally symmetric even without *_l/r bones.
    for b in bones:
        cubes = b.get("cubes", [])
        for c in cubes:
            r = copy.deepcopy(c)
            r["origin"][0] = -r["origin"][0] - r["size"][0]
            assert r in cubes, (b["name"], "asymmetric cube")
    print(f"PASS integer cubes and symmetry: {total} cubes; sheet total {area} texels")
    print(f"PASS rest x/y/z extent {extent}; bottom shell touches y=0")
    for name, ramp in ramps.items():
        assert name.startswith("clam_") and 3 <= len(ramp) <= 7
        rgb = [tuple(bytes.fromhex(s)) for s in ramp]
        assert all(len(c) == 3 and sheet_counts[c] > 0 for c in rgb)
        assert [luminance(c) for c in rgb] == sorted(luminance(c) for c in rgb)
    assert list(looks) == ["brown", "white"] and looks["brown"] == {"swap": {}}
    for v in looks.values():
        for a, b in v["swap"].items():
            assert a in set(ramps) | SHARED and b in set(ramps) | SHARED
    assert all(set(m) == {"material"} for m in materials.values())
    print("PASS four PNG-sampled ramps, darkest first; brown/white variants; no glow")
    clips = anim["animations"]
    assert set(clips) == {f"animation.clam.{n}" for n in DURATIONS}
    for name, duration in DURATIONS.items():
        clip = clips[f"animation.clam.{name}"]
        assert clip["loop"] is (name in LOOPS) and clip["animation_length"] == duration
        for bone, channels in clip["bones"].items():
            assert bone in by_name
            for channel, keys in channels.items():
                assert channel in {"rotation", "position"}
                times = sorted(map(float, keys))
                assert times[0] == 0 and times[-1] == duration
                assert all(0 < b - a <= .050001 for a, b in zip(times, times[1:]))
                assert all(len(v) == 3 and all(math.isfinite(x) for x in v) for v in keys.values())
                if name in LOOPS:
                    assert keys["0.00"] == keys[f"{duration:.2f}"]
        lows = []
        for i in range(round(duration * 200) + 1):
            low = min(p[1] for _, p in points(bones, sampled_pose(clip, i / 200)))
            assert -.5 <= low <= .5, (name, i / 200, low)
            lows.append(low)
        print(f"PASS {name}: lowest Y {min(lows):+.4f}..{max(lows):+.4f}; "
              f"{len(lows)} FK samples at .005 s, loop={clip['loop']}")
    opened = sampled_pose(clips["animation.clam.open"], .6)
    assert opened == sampled_pose(clips["animation.clam.close"], 0)
    assert opened == sampled_pose(clips["animation.clam.idleOpen"], 0)
    closed = sampled_pose(clips["animation.clam.close"], .4)
    assert closed == sampled_pose(clips["animation.clam.open"], 0)
    assert closed == sampled_pose(clips["animation.clam.idleClosed"], 0)
    front = [p[1] for n, p in points(bones, opened) if n == "top_shell"]
    assert max(front) > 4, "Top shell must swing upward, not through the floor"
    print("PASS open/close/idle endpoint continuity; upper shell opens upward by 50 degrees")
    print("PASS all five brief checks. Draft only; texture packing and game acceptance are downstream.")


def main():
    geo, materials = geometry()
    ramps, counts = sheet_ramps()
    outputs = {"geo": geo, "materials": materials, "ramps": ramps,
               "variants": variants(), "animation": animations()}
    for suffix, data in outputs.items():
        (HERE / f"clam.{suffix}.json").write_text(json.dumps(data, indent=2) + "\n")
    loaded = [json.loads((HERE / f"clam.{s}.json").read_text()) for s in outputs]
    validate(*loaded, counts)


if __name__ == "__main__":
    main()
