#!/usr/bin/env python3
"""Build the hedgehog draft from hedgehog_raw.png; run with python3 hedgehog_build.py.

Done: 8--45 mirrored whole-pixel boxes, sheet-sampled ramps and three variants,
eight serialized clips passing Bedrock FK ground-contact and closure checks.
Plan: author the stepped shell/rig; sample the sheet; bake motion; reload/check.
Writes only the five hedgehog JSON files beside this generator. No installation,
palette changes, Gradle or game launch. Pillow is the only external dependency.

The six cream crown tips and four flank tips simplify the concept's layered coat
at tiny animal scale. A hinged brow closes over the tucked face. The optional
neutral dye hat is included in all-cube grounding, even when normally hidden.
Unhide starts at hide's held endpoint, as required to uncurl without a jump.
Rolling uses two forward half-turns with yaw turnovers of the curled ball: a
closed tumbling Euler cycle, avoiding a 360-to-0 interpolation rewind at its seam.
The free airborne clip keeps its centre fixed; it has no ground-height solver.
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
ZERO = [0.0, 0.0, 0.0]
IDENTITY = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
SHARED = {"ink", "bone", "horn", "fur_tint"}
PARENTS = {"root": None, "body": "root", "head": "body", "spines": "body",
           "dye_hat": "head", **{f"leg_{k}_{s}": "body"
                                   for k in ("front", "hind") for s in ("l", "r")}}
DURATIONS = {"hide": .8, "unhide": .8, "rollGround": .5, "rollAir": .4,
             "sit": 3., "walk": .4, "idleEvent": 2., "idle": 3.}
LOOPS = {"rollGround", "rollAir", "sit", "walk", "idle"}
FREE = {"rollAir"}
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

    def pair(stem, parent, pivot, material, cubes):
        for side in ("l", "r"):
            ps, cs = list(pivot), copy.deepcopy(cubes)
            if side == "r":
                ps[0] *= -1
                for c in cs:
                    c["origin"][0] = -c["origin"][0] - c["size"][0]
            bone(f"{stem}_{side}", parent.format(s=side), ps, material, cs)

    bone("root", None, [0, 0, 0])
    bone("body", "root", [0, 2.5, .5], "hedgehog_fur", [
        box([-1.5, 1, -.75], [3, 2, 3])])
    bone("belly", "body", [0, 1.5, .5], "hedgehog_belly", [
        box([-1.5, .75, -.75], [3, 1, 3])])
    bone("head", "body", [0, 2, -.75], "hedgehog_fur", [
        box([-1.5, 1, -1.75], [3, 2, 1]),
        box([-1, 1.25, -2.75], [2, 1, 1])])
    bone("chin", "head", [0, 1.25, -1.75], "hedgehog_belly", [
        box([-1, .75, -2.25], [2, 1, 1])])
    bone("nose", "head", [0, 1.75, -2.75], "ink", [
        box([-.5, 1.25, -3.75], [1, 1, 1])])
    pair("eye", "head", [1, 2.5, -1.75], "ink", [
        box([.5, 2, -2.75], [1, 1, 1])])
    pair("ear", "head", [1, 2.75, -1], "hedgehog_fur", [
        box([.75, 2.75, -1.25], [1, 1, 1])])
    bone("spines", "body", [0, 2.5, .5], "hedgehog_spines", [
        box([-1.5, 1.5, -.75], [3, 2, 3]),
        box([-1.5, 1.5, 2.25], [3, 1, 1])])
    bone("spine_brow", "spines", [0, 3, -.75], "hedgehog_spines", [
        box([-1.5, 2.5, -1.75], [3, 1, 1])])
    bone("brow_tips", "spine_brow", [0, 3, -.75], "hedgehog_tips", [
        box([x, 3.5, -1.25], [1, 1, 1]) for x in (-1.5, .5)])
    bone("crown_tips", "spines", [0, 3.5, .5], "hedgehog_tips", [
        box([x, 3.5, z], [1, 1, 1]) for z in (.25, 1.75) for x in (-1.5, .5)])
    pair("flank", "spines", [1.5, 2.5, .5], "hedgehog_spines", [
        box([1.5, 1.5, z], [1, 1, 1]) for z in (-.5, 1.25)])
    pair("flank_tips", "flank_{s}", [1.5, 2.5, .5], "hedgehog_tips", [
        box([1.5, 2.5, z], [1, 1, 1]) for z in (-.5, 1.25)])
    for kind, z in (("front", -1), ("hind", 1.75)):
        pair(f"leg_{kind}", "body", [1, 1.5, z], "hedgehog_fur", [
            box([.5, .5, z - .5], [1, 1, 1])])
        pair(f"paw_{kind}", f"leg_{kind}_{{s}}", [1, .5, z], "hedgehog_paws", [
            box([.5, 0, z - .75], [1, 1, 1])])
    bone("dye_hat", "head", [0, 3, -1], "fur_tint", [
        box([-1.5, 3, -1.75], [3, 1, 2]),
        box([-1, 4, -1.25], [2, 1, 1])])
    desc = {"identifier": "geometry.exile_core.hedgehog", "texture_width": 64,
            "texture_height": 64, "visible_bounds_width": 2,
            "visible_bounds_height": 1.5, "visible_bounds_offset": [0, .5, 0]}
    return {"format_version": "1.12.0", "minecraft:geometry": [
        {"description": desc, "bones": bones}]}, materials


def luminance(rgb):
    return sum(a * b for a, b in zip(rgb, (.2126, .7152, .0722)))


def sheet_ramps():
    """Fit targets to frequent actual RGB pixels, never synthesize a shade.

    Targets express the ramp's role; output hex values are exact sheet pixels.
    Dark uses the nose's charcoal and shaded brown; blonde uses lit spine tips.
    """
    with Image.open(HERE / "hedgehog_raw.png") as image:
        assert image.format == "PNG" and image.size == (1536, 1024)
        counts = Counter(image.convert("RGB").get_flattened_data())
    candidates = [c for c, n in counts.items() if n >= 12 and not (c[0] > 180 and c[2] > 140 and c[1] < 90)]
    targets = {
        "spines": ["39291c", "51321d", "684326", "805633", "986d43"],
        "tips": ["b59363", "ceb082", "e0c497", "efd5ab"],
        "fur": ["715032", "90633f", "ad7e53", "c39263"],
        "belly": ["a28662", "ba9c72", "d0b48a", "e5cda4"],
        "paws": ["38271b", "50331e", "6a452b", "855b37"],
        "dark_spines": ["1e1e1b", "2d2a23", "413225", "55402d"],
        "dark_tips": ["735535", "907046", "ad8a59", "c6a57a"],
        "dark_fur": ["302b24", "4b3928", "695039", "886b4a"],
        "white_spines": ["ad9069", "c6a97c", "ddc297", "efd5ab"],
        "white_tips": ["ccb38d", "ddc8a1", "edd7ae", "f5e0b7"],
        "white_fur": ["ae9068", "c7a77b", "ddc096", "eed6ac"],
    }
    ramps = {}
    for part, wants in targets.items():
        chosen = []
        for target in wants:
            rgb = tuple(bytes.fromhex(target))
            c = min((c for c in candidates if c not in chosen),
                    key=lambda c: (sum((a - b) ** 2 for a, b in zip(c, rgb)), -counts[c], c))
            chosen.append(c)
        ramps[f"hedgehog_{part}"] = [bytes(c).hex() for c in sorted(chosen, key=luminance)]
    return ramps, counts


def variants():
    return {"brown": {"swap": {}}, **{v: {"swap": {
        f"hedgehog_{p}": f"hedgehog_{v}_{p}" for p in ("spines", "tips", "fur")}}
        for v in ("dark", "white")}}


def add(a, b):
    return [x + y for x, y in zip(a, b)]


def mv(m, v):
    return [sum(a * b for a, b in zip(row, v)) for row in m]


def mm(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def rotation(angles):
    # Model-space Bedrock/GeckoLib signs; apply Z, then Y, then X.
    x, y, z = map(math.radians, (-angles[0], angles[1], -angles[2]))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mm(rx, mm(ry, rz))


def transforms(bones, pose):
    done = {}
    for b in bones:
        r = rotation(pose.get(b["name"], {}).get("rotation", ZERO))
        pivot = b["pivot"]
        rp = mv(r, pivot)
        t = add([pivot[i] - rp[i] for i in range(3)],
                pose.get(b["name"], {}).get("position", ZERO))
        pr, pt = done.get(b.get("parent"), (IDENTITY, ZERO))
        done[b["name"]] = mm(pr, r), add(mv(pr, t), pt)
    return done


def corners(cube):
    return itertools.product(*[(v, v + s) for v, s in zip(cube["origin"], cube["size"])])


def points(bones, pose, names=None):
    at = transforms(bones, pose)
    for b in bones:
        if names is None or b["name"] in names:
            r, t = at[b["name"]]
            for c in b.get("cubes", []):
                for p in corners(c):
                    yield add(mv(r, p), t)


def minimum(bones, pose):
    return min(p[1] for p in points(bones, pose))


def smooth(t):
    t = max(0., min(1., t))
    return t * t * (3 - 2 * t)


def pulse(u, start, width):
    t = (u - start) / width
    return math.sin(math.pi * t) ** 2 if 0 <= t <= 1 else 0.


def authored_pose(clip, u, bones):
    p = {}
    phase = 2 * math.pi * u
    s, c = math.sin(phase), math.cos(phase)

    def turn(n, x=0, y=0, z=0):
        p.setdefault(n, {})["rotation"] = [x, y, z]

    def move(n, x=0, y=0, z=0):
        p.setdefault(n, {})["position"] = [x, y, z]

    def curled(amount):
        turn("head", x=90 * amount)
        move("head", y=2 * amount, z=1.1 * amount)
        turn("spine_brow", x=45 * amount)
        move("dye_hat", y=-2.5 * amount, z=-.5 * amount)
        for side in ("l", "r"):
            move(f"ear_{side}", y=-.75 * amount, z=-.75 * amount)
        for kind, direction in (("front", -1), ("hind", 1)):
            for side, sign in (("l", 1), ("r", -1)):
                n = f"leg_{kind}_{side}"
                turn(n, x=direction * 90 * amount)
                move(n, x=-sign * .3 * amount, y=.8 * amount,
                     z=-direction * amount)

    if clip in {"hide", "unhide"}:
        curled(smooth(u if clip == "hide" else 1 - u))
    elif clip in {"rollGround", "rollAir"}:
        curled(1)
        # Parent yaw reverses local X's world direction between the half-turns.
        # Thus both long X strokes roll forward; no channel jumps at the seam.
        if u < .4:
            x, yaw = 180 * smooth(u / .4), 0
        elif u < .5:
            x, yaw = 180, 180 * smooth((u - .4) / .1)
        elif u < .9:
            x, yaw = 180 * (1 - smooth((u - .5) / .4)), 180
        else:
            x, yaw = 0, 180 * (1 - smooth((u - .9) / .1))
        turn("body", x=x)
        turn("root", y=yaw)
        if clip == "rollAir":
            turn("root", y=yaw, z=24 * s)
        # Rotate about the ball's own centre instead of orbiting the root.
        centre = [0, 2.5, .5]
        spun = mv(rotation(p["root"]["rotation"]), centre)
        move("root", x=centre[0] - spun[0], z=centre[2] - spun[2],
             y=4.5 - spun[1] if clip == "rollAir" else 0)
    elif clip == "walk":
        turn("body", z=1.3 * s)
        turn("head", x=2 * math.sin(2 * phase))
        move("spines", y=.075 * (1 - math.cos(2 * phase)))
        for kind, diagonal in (("front", 1), ("hind", -1)):
            for side, sign in (("l", 1), ("r", -1)):
                turn(f"leg_{kind}_{side}", x=25 * diagonal * sign * s)
    elif clip == "sit":
        turn("body", x=-18)
        turn("head", x=16 + 1.2 * s)
        for side in ("l", "r"):
            turn(f"leg_hind_{side}", x=40)
            turn(f"leg_front_{side}", x=-12)
        move("spines", y=.035 * (1 - c))
        move("nose", z=.06 * pulse(u, .4, .15) * math.sin(phase * 14))
    elif clip == "idleEvent":
        sniff = pulse(u, .05, .68)
        turn("head", x=12 * sniff - 4 * pulse(u, .76, .24))
        move("head", y=-.45 * sniff, z=-.15 * sniff)
        move("nose", z=.08 * sniff * math.sin(phase * 16))
        turn("ear_l", z=7 * pulse(u, .72, .14))
        turn("ear_r", z=-7 * pulse(u, .78, .14))
    elif clip == "idle":
        breath = .05 * (1 - c)
        move("body", y=breath)
        for kind in ("front", "hind"):
            for side in ("l", "r"):
                move(f"leg_{kind}_{side}", y=-breath)
        twitch = pulse(u, .15, .15) + pulse(u, .67, .15)
        move("nose", y=.025 * twitch * math.sin(phase * 16),
             z=.06 * twitch * math.sin(phase * 16))
        turn("ear_l", z=6 * pulse(u, .47, .09))
    else:
        raise ValueError(clip)
    if clip not in FREE:
        # Bake contact into root keys using all corners, including the dye hat.
        p.setdefault("root", {}).setdefault("position", ZERO.copy())[1] -= minimum(bones, p)
    return p


def animations(bones):
    out = {}
    for clip, duration in DURATIONS.items():
        steps = round(duration * HZ)
        frames = [authored_pose(clip, i / steps, bones) for i in range(steps + 1)]
        if clip in LOOPS:
            frames[-1] = copy.deepcopy(frames[0])
        tracks = {}
        for name in sorted({n for frame in frames for n in frame}):
            for channel in ("rotation", "position"):
                values = [f.get(name, {}).get(channel, ZERO) for f in frames]
                if any(abs(x) > 1e-9 for v in values for x in v):
                    tracks.setdefault(name, {})[channel] = {
                        f"{i / HZ:.2f}": [round(x, 7) for x in v]
                        for i, v in enumerate(values)}
        loop = True if clip in LOOPS else "hold_on_last_frame" if clip == "hide" else False
        out[f"animation.hedgehog.{clip}"] = {
            "loop": loop, "animation_length": duration, "bones": tracks}
    return {"format_version": "1.8.0", "animations": out}


def sampled_pose(clip, time):
    p = {}
    t = min(max(0., time), clip["animation_length"]) * HZ
    for name, channels in clip["bones"].items():
        for channel, keys in channels.items():
            i = min(int(math.floor(t + 1e-8)), len(keys) - 1)
            j = min(i + 1, len(keys) - 1)
            a, b = keys[f"{i / HZ:.2f}"], keys[f"{j / HZ:.2f}"]
            f = max(0., min(1., t - i))
            p.setdefault(name, {})[channel] = [x + f * (y - x) for x, y in zip(a, b)]
    return p


def validate(geo, materials, ramps, looks, anim, sheet_counts):
    assert geo["format_version"] == "1.12.0" and anim["format_version"] == "1.8.0"
    bones = geo["minecraft:geometry"][0]["bones"]
    by_name = {b["name"]: b for b in bones}
    assert len(by_name) == len(bones)
    print("Required bones: parent; absolute pivot")
    for name, parent in PARENTS.items():
        assert by_name[name].get("parent") == parent
        print(f"  {name}: {parent}; {by_name[name]['pivot']}")
    assert by_name["root"]["pivot"] == [0, 0, 0]
    count, area, seen = 0, 0, set()
    for b in bones:
        name = b["name"]
        assert set(b) <= {"name", "parent", "pivot", "cubes"}
        assert b.get("parent") is None or b["parent"] in seen
        seen.add(name)
        if b.get("cubes"):
            assert materials[name]["material"] in set(ramps) | SHARED
            assert "finish" not in materials[name]
        for cube in b.get("cubes", []):
            assert set(cube) == {"origin", "size", "uv"} and cube["uv"] == [0, 0]
            assert all(type(s) is int and s > 0 for s in cube["size"])
            assert all(math.isfinite(v) for v in cube["origin"])
            w, h, d = cube["size"]
            count += 1
            area += 2 * w * d + 2 * h * (w + d)
        if name.endswith("_r"):
            left = by_name[name[:-1] + "l"]
            assert b["parent"] == left["parent"].replace("_l", "_r")
            assert b["pivot"] == [-left["pivot"][0], *left["pivot"][1:]]
            cs = copy.deepcopy(left["cubes"])
            for cube in cs:
                cube["origin"][0] = -cube["origin"][0] - cube["size"][0]
            assert b["cubes"] == cs
            assert materials[name] == materials[left["name"]]
    assert 8 <= count <= 45 and area <= 64 * 64
    print(f"PASS integer cubes and exact mirror twins: {count} cubes; sheet total {area} texels")
    pts = list(points(bones, {}))
    extent = [(min(p[i] for p in pts), max(p[i] for p in pts)) for i in range(3)]
    natural = list(points(bones, {}, set(by_name) - {"dye_hat"}))
    natural_extent = [(min(p[i] for p in natural), max(p[i] for p in natural)) for i in range(3)]
    assert extent[1][0] == 0
    for kind in ("front", "hind"):
        for side in ("l", "r"):
            assert min(c["origin"][1] for c in by_name[f"paw_{kind}_{side}"]["cubes"]) == 0
    print(f"PASS rest extents X/Y/Z: {extent}; hat hidden: {natural_extent}")
    assert set(materials) == {b["name"] for b in bones if b.get("cubes")}
    for name, ramp in ramps.items():
        assert name.startswith("hedgehog_") and 3 <= len(ramp) <= 7
        rgb = [tuple(bytes.fromhex(h)) for h in ramp]
        assert all(len(h) == 6 and c in sheet_counts for h, c in zip(ramp, rgb))
        assert len(set(ramp)) == len(ramp)
        assert list(map(luminance, rgb)) == sorted(map(luminance, rgb))
    assert list(looks) == ["brown", "dark", "white"] and looks["brown"] == {"swap": {}}
    for v in looks.values():
        for a, b in v["swap"].items():
            assert a in set(ramps) | SHARED and b in set(ramps) | SHARED
    print(f"PASS {len(ramps)} ramps sampled from PNG pixels; brown/dark/white swaps")
    assert set(anim["animations"]) == {f"animation.hedgehog.{n}" for n in DURATIONS}
    for full, clip in anim["animations"].items():
        name = full.rsplit(".", 1)[-1]
        assert clip["animation_length"] == DURATIONS[name]
        expected = True if name in LOOPS else "hold_on_last_frame" if name == "hide" else False
        assert clip["loop"] == expected
        for n, channels in clip["bones"].items():
            assert n in by_name
            for channel, keys in channels.items():
                assert channel in {"rotation", "position"}
                times = sorted(map(float, keys))
                assert times[0] == 0 and times[-1] == DURATIONS[name]
                assert all(0 < b - a <= .050001 for a, b in zip(times, times[1:]))
                assert all(len(v) == 3 and all(math.isfinite(x) for x in v) for v in keys.values())
                if name in LOOPS:
                    assert keys["0.00"] == keys[f"{DURATIONS[name]:.2f}"]
        # Required 0.05s samples plus 0.005s subframes catch interpolation dips.
        lows = [minimum(bones, sampled_pose(clip, i / 200))
                for i in range(round(DURATIONS[name] * 200) + 1)]
        if name not in FREE:
            assert min(lows) >= -.5 and max(lows) <= .5, (name, min(lows), max(lows))
        print(f"PASS {name:10}: lowest Y {min(lows):+.4f} .. {max(lows):+.4f}; "
              f"{len(lows)} FK samples; {'free air' if name in FREE else 'grounded'}; {clip['loop']=}")
    clips = anim["animations"]
    hidden = sampled_pose(clips["animation.hedgehog.hide"], .8)
    opening = sampled_pose(clips["animation.hedgehog.unhide"], 0)
    assert list(points(bones, hidden)) == list(points(bones, opening))
    rolling = sampled_pose(clips["animation.hedgehog.rollGround"], 0)
    assert list(points(bones, hidden)) == list(points(bones, rolling))
    tucked_names = {"head", "chin", "nose", "eye_l", "eye_r", "ear_l", "ear_r", "dye_hat"}
    tucked_names |= {n for n in by_name if n.startswith(("leg_", "paw_"))}
    tucked = list(points(bones, hidden, tucked_names))
    for i, (lo, hi) in enumerate(((-2.5, 2.5), (0, 3.75), (-1.75, 3.25))):
        assert all(lo - 1e-6 <= p[i] <= hi + 1e-6 for p in tucked)
    for name, t in (("hide", 0), ("unhide", .8), ("idleEvent", 0), ("idleEvent", 2)):
        ps = list(points(bones, sampled_pose(clips[f"animation.hedgehog.{name}"], t)))
        assert all(abs(a - b) < 1e-6 for p, q in zip(ps, pts) for a, b in zip(p, q))
    print("PASS tucked head/limbs/hat envelope, hide/unhide/roll continuity and one-shot rest endpoints")
    print("Draft checks passed. No painted shipping texture, installation or game acceptance.")


def main():
    geo, materials = geometry()
    ramps, counts = sheet_ramps()
    anim = animations(geo["minecraft:geometry"][0]["bones"])
    outputs = {"geo": geo, "materials": materials, "ramps": ramps,
               "variants": variants(), "animation": anim}
    for suffix, data in outputs.items():
        (HERE / f"hedgehog.{suffix}.json").write_text(json.dumps(data, indent=2) + "\n")
    saved = [json.loads((HERE / f"hedgehog.{suffix}.json").read_text()) for suffix in outputs]
    validate(*saved, counts)


if __name__ == "__main__":
    main()
