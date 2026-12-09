#!/usr/bin/env python3
"""Build the mole draft: python3 mole_build.py (Pillow required).

Done criteria: mirrored 8--45 whole-pixel boxes at the specified scale; exact
concept-pixel ramps; seven serialized clips passing Bedrock FK/state checks.
Plan: save/inspect imagegen sheet; author shape and ramps; bake motion; reload
and validate files, including interpolation and underground visibility.
Writes only mole.geo/materials/ramps/variants/animation.json. No texture paint,
UV packing, installation, Gradle, git, or game acceptance belongs to this stage.

Design: a stepped 4x3x7 coat, neckless face, three-pixel-wide spades, three long
claws per hand, six chunky sensory rays, and a short two-step naked tail.
Emergence/peek start in the anatomical rest pose translated underground; this
is the explicit below-ground exception to the generic one-shot rest start.
All other one-shots start at the unmodified standing rest pose. Ground contact
is solved into root keys, then independently checked from serialized tracks.
The generated raw sheet is preserved verbatim: its magenta is near #ff00ff,
not exact, and its rendered edges have shading. No code redraws that image.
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
SHARED = {"ink", "bone", "horn", "fur_tint"}
PARENTS = {"root": None, "body": "root", "head": "body", "snout": "head",
           **{f"{part}_{s}": "body" for part in ("paw", "foot") for s in ("l", "r")},
           "tail": "body"}
DURATIONS = {"digDown": 1., "underground": 1., "spawn": .8, "peek": 1.5,
             "digUp": 1., "walk": .6, "idle": 3.}
LOOPS = {"underground", "walk", "idle"}
FREE = {"digDown", "underground", "spawn", "peek", "digUp"}
HZ = 100


def box(origin, size):
    return {"origin": list(origin), "size": list(size), "uv": [0, 0]}


def geometry():
    bones, materials = [], {}

    def bone(name, parent, pivot, material=None, cubes=()):
        entry = {"name": name, "pivot": list(pivot)}
        if parent is not None:
            entry["parent"] = parent
        if cubes:
            entry["cubes"] = list(cubes)
            materials[name] = {"material": material}
        bones.append(entry)

    def pair(stem, parent, pivot, material, cubes):
        for side in ("l", "r"):
            ps, cs = list(pivot), copy.deepcopy(cubes)
            if side == "r":
                ps[0] *= -1
                for c in cs:
                    c["origin"][0] = -c["origin"][0] - c["size"][0]
            bone(f"{stem}_{side}", parent.format(s=side), ps, material, cs)

    bone("root", None, [0, 0, 0])
    bone("body", "root", [0, 2, 1.5], "mole_fur", [
        box([-2, 1, -3], [4, 2, 7]), box([-1.5, 3, -2.5], [3, 1, 6])])
    bone("head", "body", [0, 2.5, -2.5], "mole_fur", [
        box([-1.5, 1, -4], [3, 3, 2]), box([-1, 1.5, -5], [2, 2, 1])])
    pair("eye", "head", [1.5, 2.5, -3.75], "ink", [
        box([1.5, 2, -4], [1, 1, 1])])
    # A low brow buries the eye's upper edge without a painted eye dependency.
    pair("brow", "head", [1.5, 3, -3.5], "mole_fur", [
        box([1.5, 2.75, -4], [1, 1, 1])])
    bone("snout", "head", [0, 2.25, -4.75], "mole_skin", [
        box([-1, 1.75, -5.5], [2, 1, 1]), box([-.5, 1.75, -6.5], [1, 1, 1])])
    bone("nose", "snout", [0, 2.25, -6.5], "mole_skin", [
        box([-.5, 1.75, -7], [1, 1, 1])])
    for stem, pivot, origin in (
            ("ray_upper", [.5, 2.75, -6.5], [.5, 2.75, -6.75]),
            ("ray_side", [.5, 2.25, -6.5], [1.25, 1.75, -6.75]),
            ("ray_lower", [.5, 1.75, -6.5], [.5, .75, -6.75])):
        pair(stem, "nose", pivot, "mole_skin", [box(origin, [1, 1, 1])])
    pair("shoulder", "body", [1.75, 1.5, -2], "mole_fur", [
        box([1.5, .75, -2.75], [1, 2, 2])])
    pair("paw", "body", [2, 1, -2.25], "mole_skin", [
        box([2, 0, -3.25], [3, 1, 2])])
    pair("claws", "paw_{s}", [3.5, .5, -3.25], "mole_claw", [
        box([2, 0, -5.25], [1, 1, 2]),
        box([3.125, 0, -5.5], [1, 1, 2]),
        box([4.25, 0, -5.25], [1, 1, 2])])
    pair("foot", "body", [1.5, .75, 2.5], "mole_skin", [
        box([1.25, 0, 1.5], [1, 1, 2])])
    bone("tail", "body", [0, 1.75, 4], "mole_skin", [
        box([-.5, 1.25, 4], [1, 1, 2])])
    bone("tail_tip", "tail", [0, 1.75, 6], "mole_skin", [
        box([-.5, 1.25, 6], [1, 1, 1])])
    desc = {"identifier": "geometry.exile_core.mole", "texture_width": 64,
            "texture_height": 64, "visible_bounds_width": 2,
            "visible_bounds_height": 1.5, "visible_bounds_offset": [0, .5, 0]}
    return {"format_version": "1.12.0", "minecraft:geometry": [
        {"description": desc, "bones": bones}]}, materials


def luminance(rgb):
    return sum(a * b for a, b in zip(rgb, (.2126, .7152, .0722)))


def sheet_ramps():
    with Image.open(HERE / "mole_raw.png") as image:
        assert image.format == "PNG" and image.size == (1536, 1024)
        counts = Counter(image.convert("RGB").get_flattened_data())
    candidates = [c for c, n in counts.items() if n >= 20 and not (
        c[0] > 180 and c[2] > 140 and c[1] < 90)]
    # Targets select roles; each returned shade is an existing source pixel.
    targets = {"fur": ["292426", "373031", "443c3d", "554c4d", "686060"],
               "skin": ["80505d", "a96270", "be707f", "d7808f", "ee96a3"],
               "claw": ["a4917a", "c0ac92", "d6c1a6", "e6d1b7", "f0ddc3"]}
    ramps = {}
    for part, values in targets.items():
        chosen = []
        for value in values:
            rgb = tuple(bytes.fromhex(value))
            chosen.append(min((c for c in candidates if c not in chosen),
                              key=lambda c: (sum((a-b)**2 for a, b in zip(c, rgb)),
                                             -counts[c], c)))
        ramps[f"mole_{part}"] = [bytes(c).hex() for c in sorted(chosen, key=luminance)]
    return ramps, counts


def add(a, b):
    return [x+y for x, y in zip(a, b)]


def mv(m, v):
    return [sum(a*b for a, b in zip(row, v)) for row in m]


def mm(a, b):
    return [[sum(a[i][k]*b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def rotation(angles):
    # Same file/model axis conversion as rat_build.py; apply Z then Y then X.
    x, y, z = map(math.radians, (-angles[0], angles[1], -angles[2]))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mm(rx, mm(ry, rz))


def transforms(bones, pose):
    done = {}
    for b in bones:
        entry = pose.get(b["name"], {})
        r = rotation(entry.get("rotation", ZERO))
        p, rp = b["pivot"], mv(r, b["pivot"])
        t = add([p[i]-rp[i] for i in range(3)], entry.get("position", ZERO))
        pr, pt = done.get(b.get("parent"), (IDENTITY, ZERO))
        done[b["name"]] = mm(pr, r), add(mv(pr, t), pt)
    return done


def corners(cube):
    return itertools.product(*[(v, v+s) for v, s in zip(cube["origin"], cube["size"])])


def points(bones, pose):
    at = transforms(bones, pose)
    for b in bones:
        r, t = at[b["name"]]
        for cube in b.get("cubes", []):
            for corner in corners(cube):
                yield b["name"], add(mv(r, corner), t)


def minimum(bones, pose):
    return min(v[1] for _, v in points(bones, pose))


def smooth(u):
    u = max(0., min(1., u))
    return u*u*(3-2*u)


def burst(u, start, width):
    v = (u-start)/width
    return math.sin(math.pi*v)**2 if 0 <= v <= 1 else 0.


def authored_pose(clip, u, bones):
    p = {}
    phase = 2*math.pi*u
    s, c = math.sin(phase), math.cos(phase)

    def turn(name, x=0, y=0, z=0):
        p.setdefault(name, {})["rotation"] = [x, y, z]

    def move(name, x=0, y=0, z=0):
        p.setdefault(name, {})["position"] = [x, y, z]

    if clip == "idle":
        move("body", y=.06*(1-c))
        turn("head", x=.6*s)
        twitch = (burst(u, .12, .2)+burst(u, .63, .16))*math.sin(phase*15)
        move("snout", z=.08*twitch)
        turn("tail", y=3*s)
        turn("tail_tip", y=4*math.sin(phase))
        for side, sign in (("l", 1), ("r", -1)):
            for kind, amount in (("upper", 7), ("side", 10), ("lower", 6)):
                turn(f"ray_{kind}_{side}", z=sign*amount*twitch)
    elif clip == "walk":
        turn("body", z=1.2*s)
        turn("head", x=1.2*math.sin(phase*2))
        turn("tail", y=5*s)
        for side, sign in (("l", 1), ("r", -1)):
            turn(f"paw_{side}", x=12*sign*s, y=sign*8*(1-c))
            move(f"paw_{side}", y=.18*max(0, sign*s), z=.22*sign*s)
            turn(f"foot_{side}", x=-15*sign*s)
            move(f"foot_{side}", y=.12*max(0, -sign*s))
    elif clip == "underground":
        move("root", y=-4.4)
        move("snout", y=.9+.04*s)
        turn("snout", y=2*s)
        for side, sign in (("l", 1), ("r", -1)):
            turn(f"paw_{side}", x=-90+4*sign*s)
            move(f"paw_{side}", y=.55+.04*sign*s)
            turn(f"ray_side_{side}", z=sign*5*s)
    elif clip == "digDown":
        sink = smooth((u-.08)/.92)
        move("root", y=-6*sink)
        turn("body", x=12*math.sin(math.pi*u))
        turn("head", x=3*math.sin(math.pi*u))
        for side, sign in (("l", 1), ("r", -1)):
            turn(f"paw_{side}", x=-70*smooth(u)+18*sign*math.sin(phase*2)*math.sin(math.pi*u))
            turn(f"foot_{side}", x=8*math.sin(phase)*math.sin(math.pi*u))
    elif clip in {"spawn", "digUp"}:
        progress = smooth(u/(.55 if clip == "spawn" else .85))
        move("root", y=-6*(1-progress))
        envelope = math.sin(math.pi*u)
        turn("body", x=-9*envelope if clip == "spawn" else -5*envelope)
        turn("head", y=3*math.sin(phase*3)*burst(u, .55, .45))
        for side, sign in (("l", 1), ("r", -1)):
            turn(f"paw_{side}", x=-45*envelope, y=sign*12*envelope)
            turn(f"foot_{side}", x=10*sign*math.sin(phase)*envelope)
        if clip == "spawn":
            move("root", y=-6*(1-progress)+.65*burst(u, .45, .25))
            turn("body", x=-9*envelope, z=4*math.sin(phase*4)*burst(u, .55, .45))
    elif clip == "peek":
        rise = smooth(u/.3)*(1-smooth((u-.7)/.3))
        move("root", y=-6)
        move("snout", y=3.1*rise, z=-.3*rise)
        turn("snout", x=-14*rise, y=10*math.sin(phase*2)*rise)
        turn("head", y=2*math.sin(phase)*rise)
        for side, sign in (("l", 1), ("r", -1)):
            turn(f"ray_side_{side}", z=sign*7*math.sin(phase*8)*rise)
    else:
        raise ValueError(clip)

    if clip not in FREE:
        move("root", y=-minimum(bones, p))
    return p


def animations(bones):
    out = {}
    for name, duration in DURATIONS.items():
        count = round(duration*HZ)
        frames = [authored_pose(name, i/count, bones) for i in range(count+1)]
        if name in LOOPS:
            frames[-1] = copy.deepcopy(frames[0])
        tracks = {}
        for bone in sorted({b for frame in frames for b in frame}):
            for channel in ("rotation", "position"):
                values = [f.get(bone, {}).get(channel, ZERO) for f in frames]
                if any(any(abs(x) > 1e-9 for x in v) for v in values):
                    tracks.setdefault(bone, {})[channel] = {
                        f"{i/HZ:.2f}": [round(x, 7) for x in v]
                        for i, v in enumerate(values)}
        out[f"animation.mole.{name}"] = {"loop": name in LOOPS,
            "animation_length": duration, "bones": tracks}
    return {"format_version": "1.8.0", "animations": out}


def sampled_pose(clip, time):
    p = {}
    t = min(max(0., time), clip["animation_length"])
    count = round(clip["animation_length"]*HZ)
    index = min(int(math.floor(t*HZ+1e-8)), count)
    f = max(0., min(1., t*HZ-index))
    for name, channels in clip["bones"].items():
        for channel, keys in channels.items():
            a, b = keys[f"{index/HZ:.2f}"], keys[f"{min(index+1, count)/HZ:.2f}"]
            p.setdefault(name, {})[channel] = [x+f*(y-x) for x, y in zip(a, b)]
    return p


def validate(geo, materials, ramps, variants, anim, pixels):
    bones = geo["minecraft:geometry"][0]["bones"]
    by_name = {b["name"]: b for b in bones}
    assert len(by_name) == len(bones)
    assert geo["format_version"] == "1.12.0" and anim["format_version"] == "1.8.0"
    print("Required bones (parent; absolute joint pivot):")
    for name, parent in PARENTS.items():
        assert name in by_name and by_name[name].get("parent") == parent, name
        print(f"  {name}: {parent}; {by_name[name]['pivot']}")
    assert by_name["root"]["pivot"] == [0, 0, 0]
    count, area, seen = 0, 0, set()
    for b in bones:
        name = b["name"]
        assert set(b) <= {"name", "parent", "pivot", "cubes"}
        assert len(b["pivot"]) == 3 and all(math.isfinite(v) for v in b["pivot"])
        assert b.get("parent") is None or b["parent"] in seen
        seen.add(name)
        for cube in b.get("cubes", []):
            assert set(cube) == {"origin", "size", "uv"} and cube["uv"] == [0, 0]
            assert len(cube["origin"]) == len(cube["size"]) == 3
            assert all(type(s) is int and s > 0 for s in cube["size"])
            assert all(math.isfinite(v) for v in cube["origin"])
            w, h, d = cube["size"]
            area += 2*w*d+2*h*(w+d)
            count += 1
        if b.get("cubes"):
            assert set(materials[name]) == {"material"}
            assert materials[name]["material"] in set(ramps) | SHARED
        if name.endswith("_r"):
            twin = by_name[name[:-1]+"l"]
            assert b["pivot"] == [-twin["pivot"][0], *twin["pivot"][1:]]
            assert b["parent"] == twin["parent"].replace("_l", "_r")
            reflected = copy.deepcopy(twin.get("cubes", []))
            for cube in reflected:
                cube["origin"][0] = -cube["origin"][0]-cube["size"][0]
            assert b.get("cubes", []) == reflected, name
            assert materials.get(name) == materials.get(twin["name"])
    assert 8 <= count <= 45 and area <= 64*64
    body_points = [p for c in by_name["body"]["cubes"] for p in corners(c)]
    assert [max(p[i] for p in body_points)-min(p[i] for p in body_points)
            for i in range(3)] == [4, 3, 7]
    assert all(by_name[f"paw_{s}"]["cubes"][0]["size"][0] == 3 for s in ("l", "r"))
    rest = [v for _, v in points(bones, {})]
    extent = [(min(p[i] for p in rest), max(p[i] for p in rest)) for i in range(3)]
    assert extent[1][0] == 0
    for name in ("paw_l", "paw_r", "foot_l", "foot_r"):
        assert min(c["origin"][1] for c in by_name[name]["cubes"]) == 0
    print(f"PASS mirrors/whole boxes/scale: {count} cubes, sheet total {area}/4096 texels")
    print(f"PASS rest extents x/y/z: {extent}; both hands and feet on y=0")
    for name, shades in ramps.items():
        assert name.startswith("mole_") and 3 <= len(shades) <= 7
        rgb = [tuple(bytes.fromhex(s)) for s in shades]
        assert all(len(s) == 6 for s in shades) and len(set(shades)) == len(shades)
        assert all(c in pixels for c in rgb)
        assert rgb == sorted(rgb, key=luminance)
        print(f"PASS sheet-sampled {name}: {shades}")
    assert variants == {"mole": {"swap": {}}}
    for variant in variants.values():
        for source, target in variant["swap"].items():
            assert source in set(ramps) | SHARED and target in set(ramps) | SHARED
    assert set(anim["animations"]) == {f"animation.mole.{n}" for n in DURATIONS}
    for full_name, clip in anim["animations"].items():
        name = full_name.rsplit(".", 1)[-1]
        duration = DURATIONS[name]
        assert clip["animation_length"] == duration and clip["loop"] == (name in LOOPS)
        for bone, channels in clip["bones"].items():
            assert bone in by_name
            for channel, keys in channels.items():
                assert channel in {"rotation", "position"}
                times = sorted(map(float, keys))
                assert times[0] == 0 and times[-1] == duration
                assert all(0 < b-a <= .050001 for a, b in zip(times, times[1:]))
                assert all(len(v) == 3 and all(math.isfinite(x) for x in v) for v in keys.values())
                if name in LOOPS:
                    assert keys["0.00"] == keys[f"{duration:.2f}"]
        # Required 50 ms samples plus 5 ms interpolation checks.
        lows, highs, exposed, nose_visible = [], [], set(), False
        for i in range(round(duration*200)+1):
            pose = sampled_pose(clip, i/200)
            vertices = list(points(bones, pose))
            low, high = min(v[1] for _, v in vertices), max(v[1] for _, v in vertices)
            lows.append(low)
            highs.append(high)
            if name not in FREE:
                assert -.5 <= low <= .5, (name, i/200, low)
            if name == "underground":
                visible = {n for n, v in vertices if v[1] > 0}
                assert visible <= {"nose", "claws_l", "claws_r"} | {
                    f"ray_{k}_{s}" for k in ("upper", "side", "lower") for s in ("l", "r")}, visible
                exposed |= visible
            if name == "peek":
                assert all(v[1] <= 0 for n, v in vertices if n not in {
                    "snout", "nose", *[f"ray_{k}_{s}" for k in ("upper", "side", "lower")
                                       for s in ("l", "r")]})
                nose_visible |= any(v[1] > 0 for n, v in vertices if n == "nose" or n.startswith("ray_"))
        start, end = sampled_pose(clip, 0), sampled_pose(clip, duration)
        if name == "digDown":
            assert all(abs(x) < 1e-6 for channels in start.values() for v in channels.values() for x in v)
            assert highs[-1] < 0, "digDown must end completely hidden"
        if name in {"spawn", "digUp", "peek"}:
            assert highs[0] < 0, "emergence/peek must begin below the surface"
            assert all(abs(x) < 1e-6 for n, ch in start.items() if n != "root"
                       for v in ch.values() for x in v)
        if name in {"spawn", "digUp"}:
            assert all(abs(x) < 1e-6 for ch in end.values() for v in ch.values() for x in v)
        if name == "peek":
            assert nose_visible and highs[-1] < 0
        if name == "underground":
            assert {"claws_l", "claws_r", "ray_upper_l", "ray_upper_r"} <= exposed
        print(f"PASS {name:11s}: lowest Y {min(lows):+.4f} .. {max(lows):+.4f}; "
              f"{len(lows)} FK samples; {'closed loop' if name in LOOPS else 'one shot'}"
              + ("; free depth" if name in FREE else "; grounded"))
    print("PASS all five brief checks, sample provenance and state/visibility checks.")
    print("Draft only: textures not painted/repacked; not installed or tested in game.")


def main():
    geo, materials = geometry()
    ramps, pixels = sheet_ramps()
    variants = {"mole": {"swap": {}}}
    anim = animations(geo["minecraft:geometry"][0]["bones"])
    outputs = {"mole.geo.json": geo, "mole.materials.json": materials,
               "mole.ramps.json": ramps, "mole.variants.json": variants,
               "mole.animation.json": anim}
    for name, data in outputs.items():
        (HERE/name).write_text(json.dumps(data, indent=2)+"\n", encoding="utf-8")
    validate(*(json.loads((HERE/name).read_text()) for name in outputs), pixels)


if __name__ == "__main__":
    main()
