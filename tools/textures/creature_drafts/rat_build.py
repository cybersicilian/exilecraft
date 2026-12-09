#!/usr/bin/env python3
"""Rebuild the rat draft from rat_raw.png's silhouette and rat_model_prompt.txt.

Done criteria: 30--55 valid mirrored boxes; all seven cyclic clips; sampled
ground contact with Bedrock forward kinematics. Run: python3 rat_build.py.
Only the three rat JSON files beside this generator are written. No painting,
UV packing, installation, Gradle, or game launch belongs to this draft stage.

Design: stepped pear-shaped rump, narrower shoulders, blunt stepped muzzle,
separate material overlays, and an articulated four-link naked tail. Whiskers
are deliberately chunky whole-pixel strands, suitable for a vanilla-size mob.
Motion is sampled at 100 Hz, including the exact 0.36-second run endpoint.
Grounding is baked into root keys; the independent validator interpolates the
serialized keys and checks every box corner, including between sample keys.
"""
from __future__ import annotations

import copy
import itertools
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
ZERO = [0.0, 0.0, 0.0]
IDENTITY = [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]]
RAMPS = {"rat_fur", "rat_belly", "rat_skin", "ink", "rat_tooth"}
PARENTS = {
    "root": None, "body": "root", "chest": "body", "head": "chest",
    **{n: "head" for n in ("ear_l", "ear_r", "eye_l", "eye_r", "nose", "teeth")},
    **{f"ear_inner_{s}": f"ear_{s}" for s in ("l", "r")},
    **{f"leg_front_{s}": "chest" for s in ("l", "r")},
    **{f"paw_front_{s}": f"leg_front_{s}" for s in ("l", "r")},
    **{f"leg_hind_{s}": "body" for s in ("l", "r")},
    **{f"foot_hind_{s}": f"leg_hind_{s}" for s in ("l", "r")},
    "tail_1": "body", "tail_2": "tail_1", "tail_3": "tail_2", "tail_4": "tail_3",
}
DURATIONS = {"idle": 3.0, "walk": 0.5, "run": 0.36, "swim": 0.8,
             "standing": 2.0, "sit": 2.5, "sleep": 4.0}
GROUNDED = {"idle", "walk", "standing", "sit", "sleep"}


def box(origin, size):
    return {"origin": list(origin), "size": list(size), "uv": [0, 0]}


def geometry():
    bones, materials = [], {}

    def bone(name, parent, pivot, material="rat_fur", cubes=()):
        entry = {"name": name, "pivot": list(pivot)}
        if parent is not None:
            entry["parent"] = parent
        if cubes:
            entry["cubes"] = list(cubes)
            materials[name] = {"material": material}
        bones.append(entry)

    def pair(stem, parent, pivot, material, cubes):
        for side in ("l", "r"):
            ps = list(pivot)
            cs = copy.deepcopy(cubes)
            if side == "r":
                ps[0] *= -1
                for c in cs:
                    c["origin"][0] = -c["origin"][0] - c["size"][0]
            bone(f"{stem}_{side}", parent.format(s=side), ps, material, cs)

    bone("root", None, [0, 0, 0])
    bone("body", "root", [0, 4, 3], cubes=[
        box([-2.5, 1.5, 0], [5, 4, 4]),
        box([-2, 5.5, 1], [4, 1, 2]),
        box([-0.5, 6.5, 1], [1, 1, 2]),
    ])
    bone("belly", "body", [0, 2, 0], "rat_belly", [box([-1.5, 1.5, -3], [3, 1, 4])])
    bone("chest", "body", [0, 4, 0], cubes=[
        box([-2, 2, -4], [4, 3, 4]), box([-0.5, 5, -3], [1, 1, 4]),
    ])
    bone("breast", "chest", [0, 3, -3], "rat_belly", [box([-1, 2, -4.5], [2, 2, 1])])
    bone("head", "chest", [0, 5, -4], cubes=[
        box([-2, 3, -6], [4, 4, 3]),
        box([-2, 3, -7], [4, 2, 1]),
        box([-1.5, 3, -8], [3, 2, 1]),
    ])
    bone("chin", "head", [0, 3, -6], "rat_belly", [box([-1, 2.5, -7], [2, 1, 2])])
    pair("ear", "head", [1.5, 7, -4], "rat_fur", [box([1, 7, -4], [2, 2, 1])])
    pair("ear_inner", "ear_{s}", [1.5, 7, -4], "rat_skin", [box([1, 7, -5], [2, 2, 1])])
    pair("eye", "head", [2, 5.5, -5.5], "ink", [box([2, 5, -6], [1, 1, 1])])
    bone("nose", "head", [0, 4, -8], "rat_skin", [box([-0.5, 3.5, -9], [1, 1, 1])])
    bone("teeth", "head", [0, 3.5, -8], "rat_tooth", [
        box([-1, 2.5, -8.5], [1, 1, 1]), box([0, 2.5, -8.5], [1, 1, 1]),
    ])
    pair("whisker", "head", [1, 4, -7.5], "rat_belly", [
        box([1.5, 4, -8], [2, 1, 1]), box([2, 4.5, -6.5], [2, 1, 1]),
    ])
    pair("leg_front", "chest", [1.5, 3, -3], "rat_fur", [box([1, 1, -3.5], [1, 2, 1])])
    pair("paw_front", "leg_front_{s}", [1.5, 1, -3], "rat_skin", [
        box([1, 0, -4], [1, 1, 2]), box([2, 0, -4], [1, 1, 1]),
    ])
    # Hip pivots share the body's Y/Z hinge: counter-rotation plants both feet
    # throughout rearing, without translating the thigh away from its socket.
    pair("leg_hind", "body", [2.5, 4, 3], "rat_fur", [box([1.5, 1, 1], [2, 3, 2])])
    pair("inner_hind", "leg_hind_{s}", [2.5, 4, 3], "rat_belly", [box([0.5, 1, 1], [1, 2, 2])])
    pair("foot_hind", "leg_hind_{s}", [2.5, 1, 2], "rat_skin", [
        box([2, 0, -1], [1, 1, 4]), box([3, 0, -1], [1, 1, 1]),
    ])
    tail = [([0, 2, 4], [-1, 1, 4], [2, 2, 4]),
            ([0, 1.5, 8], [-0.5, 0.5, 8], [1, 2, 3]),
            ([0, 0.5, 11], [-0.5, 0, 11], [1, 1, 3]),
            ([0, 0.5, 14], [-0.5, 0, 14], [1, 1, 3])]
    for i, (pivot, origin, size) in enumerate(tail, 1):
        bone(f"tail_{i}", "body" if i == 1 else f"tail_{i-1}", pivot, "rat_skin", [box(origin, size)])
    desc = {"identifier": "geometry.exile_core.rat", "texture_width": 64, "texture_height": 64,
            "visible_bounds_width": 2, "visible_bounds_height": 1.5, "visible_bounds_offset": [0, 0.5, 0]}
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": desc, "bones": bones}]}, materials


def add(a, b):
    return [x + y for x, y in zip(a, b)]


def mv(m, v):
    return [sum(a * b for a, b in zip(row, v)) for row in m]


def mm(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def rotation(angles):
    # Bedrock file axes as drawn by GeckoLib: X/Z signs reverse in model space.
    # Apply Z, then Y, then X to a column vector. All authored local rotations
    # use only one axis, so the runtime's equivalent Euler convention agrees.
    x, y, z = [math.radians(v) for v in (-angles[0], angles[1], -angles[2])]
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mm(rx, mm(ry, rz))


def transforms(bones, pose):
    done = {}
    for b in bones:
        r = rotation(pose.get(b["name"], {}).get("rotation", ZERO))
        p = b["pivot"]
        rp = mv(r, p)
        t = add([p[i] - rp[i] for i in range(3)], pose.get(b["name"], {}).get("position", ZERO))
        pr, pt = done.get(b.get("parent"), (IDENTITY, ZERO))
        done[b["name"]] = mm(pr, r), add(mv(pr, t), pt)
    return done


def corners(cube):
    return itertools.product(*[(v, v + s) for v, s in zip(cube["origin"], cube["size"])])


def minimum(bones, pose, names=None):
    at = transforms(bones, pose)
    low = math.inf
    for b in bones:
        if names is not None and b["name"] not in names:
            continue
        r, t = at[b["name"]]
        for c in b.get("cubes", []):
            # An affine box reaches its minimum Y at one of its eight corners.
            low = min(low, *(sum(a * v for a, v in zip(r[1], p)) + t[1] for p in corners(c)))
    return low


def world_shift(bones, pose, name, displacement):
    parent = next(b.get("parent") for b in bones if b["name"] == name)
    r, _ = transforms(bones, pose).get(parent, (IDENTITY, ZERO))
    inverse = [list(col) for col in zip(*r)]
    entry = pose.setdefault(name, {})
    entry["position"] = add(entry.get("position", ZERO), mv(inverse, displacement))


def burst(u, start, width):
    phase = (u - start) / width
    return math.sin(math.pi * phase) ** 2 if 0 <= phase <= 1 else 0.0


def authored_pose(clip, u, bones):
    p = {}
    phase = 2 * math.pi * u
    s, c = math.sin(phase), math.cos(phase)

    def turn(name, x=0, y=0, z=0):
        p.setdefault(name, {})["rotation"] = [x, y, z]

    def move(name, x=0, y=0, z=0):
        p.setdefault(name, {})["position"] = [x, y, z]

    def sniff(amount=1):
        envelope = burst(u, 0.12, 0.17) + burst(u, 0.64, 0.16)
        twitch = amount * envelope * math.sin(phase * 18)
        move("nose", y=0.06 * twitch, z=0.08 * twitch)
        move("teeth", y=0.025 * twitch, z=0.035 * twitch)

    if clip == "idle":
        breath = 0.09 * (1 - c)
        move("body", y=breath)
        for side in ("l", "r"):
            move(f"leg_hind_{side}", y=-breath)
            move(f"leg_front_{side}", y=-breath)
        turn("head", x=0.7 * s)
        turn("ear_l", z=12 * burst(u, 0.4, 0.09))
        turn("ear_r", z=-8 * burst(u, 0.79, 0.07))
        for i in range(2, 5):
            turn(f"tail_{i}", y=(i - 1) * 2.2 * s)
        sniff()
    elif clip == "walk":
        turn("root", z=1.6 * s)
        move("body", y=0.06 * math.cos(2 * phase))
        turn("head", x=1.8 * math.sin(2 * phase))
        for side, sign in (("l", 1), ("r", -1)):
            for kind, diagonal in (("front", 1), ("hind", -1)):
                a = 22 * sign * diagonal * s
                turn(f"leg_{kind}_{side}", x=a)
                turn(f"{'paw_front' if kind == 'front' else 'foot_hind'}_{side}", x=-0.65 * a)
        for i in range(1, 5):
            turn(f"tail_{i}", y=4 * math.sin(phase - 0.5 * i))
    elif clip == "run":
        turn("body", x=8 * s)
        turn("chest", x=-15 * s)
        turn("head", x=2 * s)
        for side in ("l", "r"):
            turn(f"leg_hind_{side}", x=37 * s)
            turn(f"leg_front_{side}", x=-43 * math.sin(phase - 0.65))
            turn(f"foot_hind_{side}", x=-20 * s)
            turn(f"paw_front_{side}", x=24 * math.sin(phase - 0.65))
        turn("tail_1", x=-8 * s + 4)
        for i in range(2, 5):
            turn(f"tail_{i}", y=3 * math.sin(phase - i * 0.35))
    elif clip == "swim":
        turn("body", x=-10)
        turn("head", x=-2 * s)
        move("root", y=-0.6 + 0.12 * c)
        for index, name in enumerate(("leg_front_l", "leg_hind_r", "leg_front_r", "leg_hind_l")):
            turn(name, x=32 * math.sin(phase + index * math.pi / 2))
        turn("tail_1", x=10)
        for i in range(2, 5):
            turn(f"tail_{i}", y=17 * math.sin(phase - 0.7 * (i - 2)))
    elif clip == "standing":
        angle = -60 - 0.6 * s
        turn("body", x=angle)
        turn("chest", x=4)
        turn("head", x=23 + 2 * s)
        for side in ("l", "r"):
            turn(f"leg_hind_{side}", x=-angle)
            turn(f"leg_front_{side}", x=-15)
            turn(f"paw_front_{side}", x=65)
        turn("tail_1", x=-angle)
        for i in range(2, 5):
            turn(f"tail_{i}", y=1.8 * s)
        sniff(1.3)
    elif clip == "sit":
        turn("body", x=-30)
        turn("chest", x=60)
        turn("head", x=-29 + 1.2 * s)
        groom = burst(u, 0.22, 0.28)
        for side in ("l", "r"):
            turn(f"leg_hind_{side}", x=30)
            turn(f"leg_front_{side}", x=-30 - (90 * groom if side == "l" else 0))
            # Lower each shoulder only 0.134 px to plant the resting hands.
            at = transforms(bones, p)
            pivot = next(b["pivot"] for b in bones if b["name"] == f"leg_front_{side}")
            r, t = at["chest"]
            shoulder_y = add(mv(r, pivot), t)[1]
            world_shift(bones, p, f"leg_front_{side}", [0, 3 - shoulder_y, 0])
            turn(f"paw_front_{side}", x=-30 * groom if side == "l" else 0)
        turn("tail_1", x=30)
        turn("tail_3", y=3 * s)
        sniff(0.4)
    elif clip == "sleep":
        turn("root", y=12)
        turn("body", x=-5)
        turn("chest", x=8)
        turn("head", x=24)
        # A separate yaw joint under head would change required feature parents;
        # the curl instead comes from the tail and folded limbs.
        for side in ("l", "r"):
            turn(f"leg_hind_{side}", x=-80)
            turn(f"leg_front_{side}", x=90)
            turn(f"foot_hind_{side}", x=80)
            turn(f"paw_front_{side}", x=-90)
        turn("tail_1", x=5)
        for i, angle in ((2, 65), (3, 60), (4, 55)):
            turn(f"tail_{i}", y=angle)
        move("body", y=0.25 * (1 - c))
        turn("ear_l", x=70)
        turn("ear_r", x=70)
    else:
        raise ValueError(clip)

    non_tail = {b["name"] for b in bones if not b["name"].startswith("tail_")}
    if clip in GROUNDED or clip == "run":
        floor = minimum(bones, p, non_tail)
        # Solve the stance height from the posed feet/body, then bake the motion.
        lift = 1.6 * max(0, s) ** 2 if clip == "run" else 0
        if clip == "sleep":
            lift = 0.25 * (1 - c)  # retain a half-pixel slow breathing cycle
        move("root", y=-floor + lift)
    if clip in GROUNDED:
        tail_names = {f"tail_{i}" for i in range(1, 5)}
        tail_low = minimum(bones, p, tail_names)
        # Rest the long tail on the floor rather than using it as a false foot.
        world_shift(bones, p, "tail_1", [0, -tail_low, 0])
    return p


def animations(bones):
    out = {}
    for clip, duration in DURATIONS.items():
        steps = round(duration * 100)
        frames = [authored_pose(clip, i / steps, bones) for i in range(steps)]
        frames.append(copy.deepcopy(frames[0]))
        tracks = {}
        names = sorted({n for f in frames for n in f})
        for name in names:
            for channel in ("rotation", "position"):
                values = [f.get(name, {}).get(channel, ZERO) for f in frames]
                if any(any(abs(x) > 1e-9 for x in v) for v in values):
                    tracks.setdefault(name, {})[channel] = {
                        f"{i / 100:.2f}": [round(x, 7) for x in v] for i, v in enumerate(values)}
        out[f"animation.rat.{clip}"] = {"loop": True, "animation_length": duration, "bones": tracks}
    return {"format_version": "1.8.0", "animations": out}


def sampled_pose(clip, time):
    p = {}
    # Keys are uniformly sampled at 100 Hz. Interpolate the saved values, never
    # call authored_pose in validation: this catches missing/incorrect output.
    for name, channels in clip["bones"].items():
        for channel, keys in channels.items():
            t = min(max(0, time), clip["animation_length"])
            index = min(int(math.floor(t * 100 + 1e-8)), len(keys) - 1)
            a = keys[f"{index / 100:.2f}"]
            b = keys[f"{min(index + 1, len(keys) - 1) / 100:.2f}"]
            f = max(0, min(1, t * 100 - index))
            p.setdefault(name, {})[channel] = [x + f * (y - x) for x, y in zip(a, b)]
    return p


def validate(geo, materials, anim):
    assert geo["format_version"] == "1.12.0" and anim["format_version"] == "1.8.0"
    bones = geo["minecraft:geometry"][0]["bones"]
    by_name = {b["name"]: b for b in bones}
    assert len(by_name) == len(bones)
    print("Required bones, parents and absolute pivots:")
    for name, parent in PARENTS.items():
        assert name in by_name and by_name[name].get("parent") == parent, name
        print(f"  {name}: {parent or '(none)'} {by_name[name]['pivot']}")
    cube_count, sheet_total = 0, 0
    rest_points = []
    seen = set()
    for b in bones:
        name = b["name"]
        assert set(b) <= {"name", "pivot", "parent", "cubes"}, name
        assert b.get("parent") is None or b["parent"] in seen
        seen.add(name)
        for cube in b.get("cubes", []):
            assert set(cube) == {"origin", "size", "uv"} and cube["uv"] == [0, 0]
            assert all(type(s) is int and s > 0 for s in cube["size"]), cube
            assert cube["origin"][1] >= 0, cube
            assert all(math.isfinite(v) for v in cube["origin"])
            w, h, d = cube["size"]
            sheet_total += 2 * w * d + 2 * h * (w + d)
            cube_count += 1
            rest_points.extend(corners(cube))
        if b.get("cubes"):
            assert materials[name]["material"] in RAMPS
        if name.endswith("_r"):
            twin = by_name[name[:-1] + "l"]
            assert b["pivot"] == [-twin["pivot"][0], *twin["pivot"][1:]], name
            reflected = copy.deepcopy(twin.get("cubes", []))
            for cube in reflected:
                cube["origin"][0] = -cube["origin"][0] - cube["size"][0]
            assert b.get("cubes", []) == reflected, name
    assert 30 <= cube_count <= 55, cube_count
    assert sheet_total <= 64 * 64
    print(f"PASS symmetry and integer boxes: {cube_count} cubes; sheet total {sheet_total} texels")
    extent = [(min(p[i] for p in rest_points), max(p[i] for p in rest_points)) for i in range(3)]
    print(f"PASS rest extents x/y/z: {extent}")
    for name in ("paw_front_l", "paw_front_r", "foot_hind_l", "foot_hind_r"):
        assert min(c["origin"][1] for c in by_name[name]["cubes"]) == 0
    assert extent[1][0] == 0
    assert set(anim["animations"]) == {f"animation.rat.{n}" for n in DURATIONS}
    non_tail = {n for n in by_name if not n.startswith("tail_")}
    for full_name, clip in anim["animations"].items():
        name = full_name.rsplit(".", 1)[-1]
        assert clip["loop"] is True and clip["animation_length"] == DURATIONS[name]
        for bone, channels in clip["bones"].items():
            assert bone in by_name
            for channel, keys in channels.items():
                assert channel in {"rotation", "position"}
                times = sorted(map(float, keys))
                assert times[0] == 0 and times[-1] == clip["animation_length"]
                assert all(0 < b - a <= 0.050001 for a, b in zip(times, times[1:]))
                assert keys[f"{times[0]:.2f}"] == keys[f"{times[-1]:.2f}"]
                assert all(len(v) == 3 and all(math.isfinite(x) for x in v) for v in keys.values())
        # Required 0.05-second samples plus endpoints, augmented by 0.005-second
        # subframes to check runtime interpolation between the generated keys.
        duration = clip["animation_length"]
        times = sorted({min(i * 0.05, duration) for i in range(math.ceil(duration / 0.05) + 1)} |
                       {min(i * 0.005, duration) for i in range(math.ceil(duration / 0.005) + 1)})
        lows, stance_lows, hind_lows = [], [], []
        for t in times:
            pose = sampled_pose(clip, t)
            low = minimum(bones, pose)
            stance = minimum(bones, pose, non_tail)
            lows.append(low)
            stance_lows.append(stance)
            if name in GROUNDED:
                assert -0.5 <= low <= 0.5, (name, t, low)
                assert -0.5 <= stance <= 0.500001, (name, t, "stance", stance)
            if name == "run":
                assert low >= -0.5, (name, t, "running tail below ground", low)
            if name == "standing":
                for side in ("l", "r"):
                    foot_low = minimum(bones, pose, {f"foot_hind_{side}"})
                    assert abs(foot_low) < 0.001, (name, t, side, foot_low)
                    hind_lows.append(foot_low)
        print(f"PASS {name:8s}: lowest Y {min(lows):+.4f} .. {max(lows):+.4f}; "
              f"feet/body {min(stance_lows):+.4f} .. {max(stance_lows):+.4f}; {len(times)} FK samples; closed loop")
    print("PASS all six brief checks. Draft only: no painted texture or in-game acceptance.")


def main():
    assert (HERE / "rat_raw.png").is_file(), "Generate and save the concept sheet first"
    geo, materials = geometry()
    anim = animations(geo["minecraft:geometry"][0]["bones"])
    outputs = {"rat.geo.json": geo, "rat.materials.json": materials, "rat.animation.json": anim}
    for name, data in outputs.items():
        (HERE / name).write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    # Validate files after reloading, not just the in-memory authoring data.
    validate(*(json.loads((HERE / n).read_text()) for n in outputs))


if __name__ == "__main__":
    main()
