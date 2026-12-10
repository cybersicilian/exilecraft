#!/usr/bin/env python3
"""Echoes shape drafts, following echoes_raw.png and echoes_model_prompt.txt.

Done criteria: all four hook rigs and mirrored/repeated parts validate; each
boss has 70..160 cubes (note 25..50), half-pixel boxes, y=0 lowest point,
sheet cost <40000, and a seamless idle of the requested duration.
Plan: construct canonical parts; mirror/repeat; serialize seven deliverables;
reload and check hooks, materials, budgets, extents and looping animation.

The precise Y-up prompt rig wins over the older design table. Smooth-looking
cloth, crystal points and cymbal corners in the concept become stepped boxes.
Repeated parts compare in joint-local coordinates because Bedrock cube origins
are absolute. Right twins additionally reflect X. No texture drawing, packing,
other clips, game integration, Gradle or Git. Run: python3 -B echoes_build.py.
The image was generated once using the user's concept prompt. Its background
is near-magenta rather than uniformly #FF00FF; the raw image is preserved.
"""
from __future__ import annotations

import copy
import itertools
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
NAMES = {"remembered_fall": ("fall_", 3, 3),
         "broken_chord": ("chord_", 3, 3),
         "chord_note": ("note_", 1, 3.5),
         "first_voice": ("voice_", 3, 7)}
RAMPS = {"nullium", "nullium_inner", "resonance", "starglass",
         "chord_teal", "bone_white", "chrome", "shardglass"}
MODELS, MATERIALS, REQUIRED = {}, {}, {}


def box(x, y, z, w, h, d):
    return {"origin": [x, y, z], "size": [w, h, d], "uv": [0, 0]}


class Rig:
    def __init__(self, name):
        self.name, self.bones, self.index = name, [], {}
        REQUIRED[name] = {}
        self.add("root", None, (0, 0, 0), required=True)

    def add(self, name, parent, pivot, cubes=(), material=None, finish=(),
            cracks=None, same=None, rotation=None, required=False):
        assert name not in self.index
        bone = {"name": name, "pivot": list(pivot)}
        if parent is not None:
            bone["parent"] = parent
        if cubes:
            bone["cubes"] = list(cubes)
        if rotation:
            bone["rotation"] = list(rotation)
        self.bones.append(bone)
        self.index[name] = bone
        if material:
            spec = {"material": material, "finish": list(finish)}
            if cracks:
                spec["cracks"] = cracks
            if same:
                spec["same"] = same
            MATERIALS[name] = spec
        if required:
            REQUIRED[self.name][name] = (parent, list(pivot))
        return bone

    def twin(self, source, name, parent, required=False):
        old = self.index[source]
        cubes = copy.deepcopy(old.get("cubes", []))
        for cube in cubes:
            cube["origin"][0] = -cube["origin"][0] - cube["size"][0]
        spec = MATERIALS[source]
        rot = old.get("rotation")
        return self.add(name, parent, [-old["pivot"][0], *old["pivot"][1:]],
                        cubes, spec["material"], spec["finish"],
                        spec.get("cracks"), source,
                        [rot[0], -rot[1], -rot[2]] if rot else None, required)

    def save(self):
        _, width, height = NAMES[self.name]
        MODELS[self.name] = {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": "geometry.exile_frontier." + self.name,
                            "texture_width": 64, "texture_height": 64,
                            "visible_bounds_width": width, "visible_bounds_height": height,
                            "visible_bounds_offset": [0, height / 2, 0]},
            "bones": self.bones}]}


def remembered_fall():
    r = Rig("remembered_fall")
    core = [box(-12, 8, -12, 24, 24, 24), box(-11, 9, -11, 22, 22, 22)]
    core += [box(x-1, y-1, z-1, 2, 2, 2)
             for x, y, z in itertools.product((-12, 12), (8, 32), (-12, 12))]
    r.add("fall_core", "root", (0, 20, 0), core, "resonance", ("glow",), required=True)
    # Three disconnected slabs establish each plate; narrow proud layers give
    # chipped edges without an unbroken backing cube sealing the fissures.
    for side, y, pivot in (("top", 32, (0, 36, 0)), ("bottom", 0, (0, 4, 0))):
        n = "fall_shell_" + side
        outer = y + 7 if side == "top" else y
        cubes = [box(-18, y+1, -17, 11, 6, 34), box(-6, y, -18, 10, 8, 36),
                 box(5, y+1, -16, 13, 6, 32), box(-17, outer, -15, 9, 1, 29),
                 box(6, outer, -14, 10, 1, 26), box(-7, outer, -10, 1, 1, 12),
                 box(3, outer, 1, 1, 1, 12)]
        r.add(n, "fall_core", pivot, cubes, "nullium", ("chipped", "seams"),
              "resonant", required=True)
        inner_y = 31.5 if side == "top" else 7.5
        r.add(n+"_inner", n, pivot,
              [box(-16, inner_y, -15, 9, 1, 30), box(-5, inner_y, -16, 8, 1, 32),
               box(5, inner_y, -14, 11, 1, 28)], "nullium_inner", ("seams",))
    r.add("fall_shell_left", "fall_core", (14, 20, -18), [
        box(10, 10, -18, 7, 9, 16), box(10, 20, -18, 8, 10, 16),
        box(10, 11, -1, 7, 18, 19), box(17, 12, -16, 1, 6, 12),
        box(17, 21, -16, 1, 7, 12), box(17, 13, 2, 1, 14, 13),
        box(17.5, 16, -3, .5, 7, 1)], "nullium", ("chipped", "seams"),
        "resonant", required=True)
    r.add("fall_shell_left_inner", "fall_shell_left", (14, 20, -18),
          [box(9.5, 12, -16, 1, 6, 13), box(9.5, 21, -16, 1, 7, 13),
           box(9.5, 13, 0, 1, 14, 16)], "nullium_inner", ("seams",))
    r.twin("fall_shell_left", "fall_shell_right", "fall_core", True)
    r.twin("fall_shell_left_inner", "fall_shell_right_inner", "fall_shell_right")
    for i, (sx, sy) in enumerate(itertools.product((1, -1), (1, -1))):
        x, y, z = sx*12, 20+sy*12, -12
        r.add(f"fall_ray_{i}", "fall_core", (x, y, z), [
            box(x-3, y-3, z-18, 6, 6, 18), box(x-2, y-2, z-19, 4, 4, 1),
            box(x-1, y-1, z-20, 2, 2, 1)], "resonance", ("glow", "frost"),
            rotation=(-sy*12, -sx*15, 0), required=True)
    z = 12
    for i, (s, length) in enumerate(((20, 24), (16, 24), (12, 20), (10, 16), (6, 16), (4, 12))):
        n, half = f"fall_tail_{i}", s/2
        wall = 1 if s >= 10 else .5
        rails = [box(x, y, z, wall, wall, length) for x, y in
                 itertools.product((-half, half-wall), (20-half, 20+half-wall))]
        rails += [box(-half, 20-half, z, s, wall, 2),
                  box(-half, 20+half-wall, z, s, wall, 2)]
        r.add(n, "fall_core" if i == 0 else f"fall_tail_{i-1}", (0, 20, z),
              rails, "nullium", ("chipped",), "resonant", required=True)
        r.add(n+"_glow", n, (0, 20, z), [
            box(-half+wall, 20-half+wall, z+.5, s-2*wall, s-2*wall, length-1),
            box(-half/2, 20+half-wall, z+2, half, wall+1, length/2),
            box(half-wall, 20-half/2, z+length/2, wall+1, half, length/2-1)],
            "starglass", ("glow", "stripe"), required=True)
        z += length
    r.save()


def plane_box(u, v, normal, width, height, depth, axis, sign):
    # Local panel coordinates U,V,N -> absolute cardinal face about (0,14,0).
    origin, size = [u, v, normal], [width, height, depth]
    if sign < 0:
        origin[2] = -normal-depth
    order = {"z": (0, 1, 2), "x": (2, 1, 0), "y": (0, 2, 1)}[axis]
    p, s = [origin[i] for i in order], [size[i] for i in order]
    p[1] += 14
    return box(*p, *s)


def broken_chord():
    r = Rig("broken_chord")
    r.add("chord_heart", "root", (0, 14, 0), [
        box(-10, 4, -10, 20, 20, 20), box(-9, 5, -9, 18, 18, 18),
        *[box(x-1, y-1, z-1, 2, 2, 2) for x, y, z in
          itertools.product((-10, 10), (4, 24), (-10, 10))]],
        "resonance", ("glow",), required=True)
    for label, axis, sign in (("n", "z", -1), ("s", "z", 1), ("e", "x", 1),
                              ("w", "x", -1), ("up", "y", 1), ("down", "y", -1)):
        n = "chord_plate_" + label
        def cb(u, v, normal, w, h, d):
            return plane_box(u, v, normal, w, h, d, axis, sign)
        cubes = [cb(u, v, 12, 11, 11, 1.5) for u, v in itertools.product((-12, 1), repeat=2)]
        # Shoulder tabs reach the nominal 28px silhouette; cropped corners
        # retain the 2px edge apertures between perpendicular plates.
        cubes += [cb(-14, -4, 12, 2, 8, 1.5), cb(12, -4, 12, 2, 8, 1.5),
                  cb(-4, -14, 12, 8, 2, 1.5), cb(-4, 12, 12, 8, 2, 1.5),
                  cb(-11, -11, 13.5, 9, 9, .5), cb(2, 2, 13.5, 9, 9, .5),
                  cb(-3, -9, 13, 1, 7, 1), cb(2, 1, 13, 1, 8, 1)]
        r.add(n, "chord_heart", (0, 14, 0), cubes, "nullium", ("seams", "chipped"),
              "resonant", required=True)
        r.add(n+"_inner", n, (0, 14, 0), [cb(-11, -11, 11.5, 9, 9, .5),
                                                       cb(2, 2, 11.5, 9, 9, .5)],
              "nullium_inner", ("seams",))
    for i, (x, angle) in enumerate(((-6, -18), (-2, 12), (2, -12), (6, 18))):
        r.add(f"chord_crack_{i}", "chord_heart", (x, 14, -13), [
            box(x-1, 2, -13.5, 2, 24, 2), box(x-1.5, 7+i*2, -15, 1, 5, 1.5),
            box(x+.5, 16-i, -15, 1, 6, 1.5)], "chord_teal", ("glow",),
            rotation=(0, 0, angle), required=True)
    r.save()


def chord_note():
    r = Rig("chord_note")
    r.add("note_shaft", "root", (0, 25, 0), [
        box(-3, 10, -5, 6, 30, 10), box(-5, 10, -3, 2, 30, 6),
        box(3, 10, -3, 2, 30, 6), box(-4, 12, -4, 1, 26, 1),
        box(3, 12, -4, 1, 26, 1), box(-4, 12, 3, 1, 26, 1),
        box(3, 12, 3, 1, 26, 1)], "chord_teal", ("frost", "seams"), "glass", required=True)
    for side in ("top", "bottom"):
        cubes = []
        for y, h, w in ((40, 4, 6), (44, 3, 4), (47, 2, 2), (49, 1, 1)):
            cubes.append(box(-w/2, y if side == "top" else 50-y-h, -w/2, w, h, w))
        r.add("note_cap_"+side, "note_shaft", (0, 40 if side == "top" else 10, 0),
              cubes, "chord_teal", ("frost",), "glass", required=True)
    for i in range(4):
        r.add(f"note_fin_{i}", "note_shaft", (0, 25, 0), [
            box(-1, 19, -8, 2, 12, 6), box(-.5, 17, -7, 1, 2, 4),
            box(-.5, 31, -7, 1, 2, 4)], "chord_teal", ("frost",), "glass",
            same="note_fin_0" if i else None, rotation=(0, i*90, 0), required=True)
    r.add("note_pip", "note_shaft", (0, 25, -5), [box(-2, 23, -6, 4, 4, 1)],
          "resonance", ("glow",), required=True)
    r.add("note_pip_frame", "note_shaft", (0, 25, -5), [
        box(-3, 22, -5.5, 1, 6, 1), box(2, 22, -5.5, 1, 6, 1),
        box(-2, 22, -5.5, 4, 1, 1)], "chord_teal", ("frost",), "glass")
    r.save()


def first_voice():
    r = Rig("first_voice")
    r.add("voice_belt", "root", (0, 34, 0), [box(-12, 32, -7, 24, 4, 14),
          box(-11, 35, -7.5, 22, 1, 1), box(-11, 32, -7.5, 22, 1, 1)],
          "chrome", ("seams",), required=True)
    for i, (x, z) in enumerate(itertools.product((-8, 0, 8), (-4, 4))):
        r.add(f"voice_rod_{i}", "voice_belt", (x, 32, z), [
            box(x-1, 4, z-1, 2, 28, 2), box(x-1.5, 2, z-1.5, 3, 2, 3),
            box(x-1, 0, z-1, 2, 2, 2), box(x-1.5, 30, z-1.5, 3, 2, 3)],
            "chrome", ("seams",), same="voice_rod_0" if i else None, required=True)
    r.add("voice_body", "voice_belt", (0, 38, 0), [
        box(-5, 38, -6, 10, 36, 12), box(-10, 39, -5, 5, 34, 10),
        box(5, 39, -5, 5, 34, 10), box(-12, 34, -7, 7, 27, 2),
        box(-4, 33, -8, 8, 31, 2), box(5, 34, -7, 7, 27, 2),
        box(-12, 34, 5, 11, 27, 2), box(1, 34, 5, 11, 27, 2),
        box(-14, 32, -6, 2, 20, 12), box(12, 32, -6, 2, 20, 12),
        box(-14, 68, -8, 28, 4, 16), box(-13, 72, -7, 26, 4, 14),
        box(-12, 67, -9, 10, 2, 2), box(2, 67, -9, 10, 2, 2),
        box(-7, 63, -9, 4, 6, 1), box(3, 63, -9, 4, 6, 1)],
        "bone_white", ("seams",), "glass", required=True)
    r.add("voice_mantle_trim", "voice_body", (0, 72, 0), [
        box(-14.5, 68, -8.5, 29, 1, 1), box(-14.5, 68, 7.5, 29, 1, 1),
        box(-14.5, 68, -7.5, 1, 1, 15), box(13.5, 68, -7.5, 1, 1, 15),
        box(-1, 36, -8.5, 2, 28, .5)], "chrome", ("seams",))
    for i, x in enumerate((-10, -2, 6)):
        for side, z in (("front", -8.5), ("back", 6.5)):
            r.add(f"voice_hem_{side}_{i}", "voice_body", (x+3, 34, z+1), [
                box(x, 28, z, 6, 7, 2), box(x+.5, 26, z+.5, 5, 2, 1),
                box(x+1, 35, z, 4, 3, 2)], "nullium", ("chipped", "seams"), "resonant")
    r.add("voice_head", "voice_body", (0, 74, 0), [
        box(-8, 74, -8, 16, 16, 16), box(-7, 75, -8.5, 14, 14, .5),
        box(-5, 77, -9, 10, 10, .5)], "resonance", ("glow", "frost"), required=True)
    for label, pivot, cubes in (
        ("up", (0, 90, 0), [box(-1, 90, -1, 2, 10, 2), box(-.5, 97, -1.5, 1, 2, 3)]),
        ("left", (8, 82, 0), [box(8, 81, -1, 10, 2, 2), box(15, 81.5, -1.5, 2, 1, 3)]),
        ("right", (-8, 82, 0), [box(-18, 81, -1, 10, 2, 2), box(-17, 81.5, -1.5, 2, 1, 3)]),
        ("back", (0, 82, 8), [box(-1, 81, 8, 2, 2, 10), box(-1.5, 81.5, 15, 3, 1, 2)])):
        r.add("voice_ray_"+label, "voice_head", pivot, cubes, "resonance", ("glow",), required=True)
    r.add("voice_left_arm", "voice_body", (13, 72, 0), [
        box(10, 42, -3, 6, 30, 6), box(9.5, 54, -3.5, 1, 16, 7),
        box(15.5, 54, -3.5, 1, 16, 7), box(10.5, 48, -3.5, 5, 12, 1)],
        "bone_white", ("seams",), "glass", rotation=(0, 0, -4), required=True)
    r.add("voice_left_cuff", "voice_left_arm", (13, 44, 0), [
        box(9.5, 43, -3.5, 7, 2, 7), box(10, 45, -4, 6, 1, 1)], "chrome", ("seams",))
    r.add("voice_left_plate", "voice_left_arm", (13, 42, 0), [
        box(8, 24, -5, 10, 22, 2), box(6, 26, -5, 2, 18, 2),
        box(18, 26, -5, 2, 18, 2), box(8, 24, -5.5, 10, 1, .5),
        box(8, 45, -5.5, 10, 1, .5), box(6, 27, -5.5, 1, 16, .5),
        box(19, 27, -5.5, 1, 16, .5)], "chrome", ("seams",), required=True)
    r.add("voice_left_plate_face", "voice_left_plate", (13, 35, -5),
          [box(8, 26, -6, 10, 18, 1)], "bone_white", ("seams",), "glass")
    r.add("voice_left_plate_boss", "voice_left_plate", (13, 35, -6),
          [box(11, 32, -7, 4, 6, 1)], "resonance", ("glow",))
    for part, parent in (("arm", "voice_body"), ("cuff", "voice_right_arm"),
                         ("plate", "voice_right_arm"), ("plate_face", "voice_right_plate"),
                         ("plate_boss", "voice_right_plate")):
        r.twin("voice_left_"+part, "voice_right_"+part, parent, part in {"arm", "plate"})
    r.save()


def wave(duration, amplitude, phase=0, axis=0, bias=0):
    keys = {}
    for i in range(17):
        vec = [0, 0, 0]
        vec[axis] = round(bias + amplitude*math.sin(2*math.pi*i/16+phase), 5)
        keys[f"{duration*i/16:.5f}"] = vec
    return keys


def animations():
    clips = {}
    def clip(model, duration, bones):
        clips[f"animation.{model}.idle"] = {"loop": True, "animation_length": duration, "bones": bones}
    fall = {"fall_core": {"position": wave(3, .5, axis=1)}}
    for n, axis, sign in (("top", 1, 1), ("bottom", 1, -1), ("left", 0, 1), ("right", 0, -1)):
        fall["fall_shell_"+n] = {"position": wave(3, sign, axis=axis, bias=sign)}
    for i in range(6):
        fall[f"fall_tail_{i}"] = {"rotation": wave(3, 8, -i*math.pi/3, axis=0)}
    for i in range(4):
        fall[f"fall_ray_{i}"] = {"rotation": wave(3, 8, i*math.pi/2, axis=2)}
    clip("remembered_fall", 3, fall)
    chord = {}
    for n, axis, sign in (("n", 2, -1), ("s", 2, 1), ("e", 0, 1),
                           ("w", 0, -1), ("up", 1, 1), ("down", 1, -1)):
        chord["chord_plate_"+n] = {"position": wave(2, sign*.5, axis=axis, bias=sign*.5)}
    clip("broken_chord", 2, chord)
    clip("chord_note", 2, {"root": {"position": wave(2, 1, axis=1),
                                                   "rotation": wave(2, 12, axis=1)}})
    voice = {"voice_head": {"rotation": wave(3, 3, axis=1)}}
    for i in range(6):
        voice[f"voice_rod_{i}"] = {"rotation": wave(3, 5, -i*math.pi/3, axis=0)}
    for side, sign in (("left", 1), ("right", -1)):
        voice[f"voice_{side}_plate"] = {"rotation": wave(3, 3*sign, axis=2)}
        voice[f"voice_{side}_arm"] = {"rotation": wave(3, sign, axis=2)}
    for i, n in enumerate(("up", "left", "right", "back")):
        voice["voice_ray_"+n] = {"rotation": wave(3, 7, i*math.pi/2, axis=1 if n == "up" else 0)}
    clip("first_voice", 3, voice)
    return {"format_version": "1.8.0", "animations": clips}


def turn(point, pivot, angles):
    x, y, z = [a-b for a, b in zip(point, pivot)]
    # Same axis signs and order as tools/textures/geo_preview.py (GeckoLib).
    rx, ry, rz = [math.radians(a*s) for a, s in zip(angles, (-1, 1, -1))]
    y, z = y*math.cos(rx)-z*math.sin(rx), y*math.sin(rx)+z*math.cos(rx)
    x, z = x*math.cos(ry)+z*math.sin(ry), -x*math.sin(ry)+z*math.cos(ry)
    x, y = x*math.cos(rz)-y*math.sin(rz), x*math.sin(rz)+y*math.cos(rz)
    return [x+pivot[0], y+pivot[1], z+pivot[2]]


def local_cubes(bone, mirror=False):
    out = copy.deepcopy(bone.get("cubes", []))
    for cube in out:
        cube["origin"] = [v-p for v, p in zip(cube["origin"], bone["pivot"])]
        if mirror:
            cube["origin"][0] = -cube["origin"][0]-cube["size"][0]
    return out


def validate(models, materials, animation):
    all_bones, owner = {}, {}
    for name, geo in models.items():
        prefix, width, height = NAMES[name]
        assert geo["format_version"] == "1.12.0"
        assert len(geo["minecraft:geometry"]) == 1
        model = geo["minecraft:geometry"][0]
        d = model["description"]
        assert d == {"identifier": "geometry.exile_frontier."+name,
                     "texture_width": 64, "texture_height": 64,
                     "visible_bounds_width": width, "visible_bounds_height": height,
                     "visible_bounds_offset": [0, height/2, 0]}
        bones = model["bones"]
        index = {b["name"]: b for b in bones}
        assert len(index) == len(bones)
        for n, (parent, pivot) in REQUIRED[name].items():
            assert n in index and index[n].get("parent") == parent and index[n]["pivot"] == pivot, n
        for b in bones:
            n = b["name"]
            assert n == "root" or n.startswith(prefix)
            assert n == "root" or n not in all_bones, n
            if n != "root":
                all_bones[n], owner[n] = b, name
            assert b.get("parent") in index if n != "root" else "parent" not in b
            assert all(v*2 == int(v*2) for v in b["pivot"])
            chain, cursor = set(), n
            while cursor:
                assert cursor not in chain, "cycle: "+n
                chain.add(cursor)
                cursor = index[cursor].get("parent")
            for c in b.get("cubes", []):
                assert set(c) == {"origin", "size", "uv"} and c["uv"] == [0, 0]
                assert all(s > 0 for s in c["size"])
                assert all(v*2 == int(v*2) for v in c["origin"]+c["size"])
            if b.get("cubes"):
                cursor = n
                while cursor not in materials:
                    cursor = index[cursor].get("parent")
                    assert cursor, "missing material: "+n
    for n, spec in materials.items():
        assert n in all_bones and spec["material"] in RAMPS
        assert set(spec["finish"]) <= {"seams", "frost", "glow", "chipped", "stripe"}
        assert spec.get("cracks") in (None, "resonant", "glass")
        if "same" in spec:
            src = spec["same"]
            assert src in all_bones and owner[src] == owner[n] and "same" not in materials[src]
            mirror = "right" in n and "left" in src
            assert local_cubes(all_bones[n]) == local_cubes(all_bones[src], mirror), n+" same mismatch"
            assert {k:v for k,v in spec.items() if k != "same"} == materials[src], n+" material mismatch"
    print(f"PASS required hooks: {sum(map(len, REQUIRED.values()))}; unique prefixed bones: {len(all_bones)}")
    print(f"PASS same/mirrored parts: {sum('same' in v for v in materials.values())}")
    for name, geo in models.items():
        index = {b["name"]: b for b in geo["minecraft:geometry"][0]["bones"]}
        def world(point, n):
            b = index[n]
            point = turn(point, b["pivot"], b.get("rotation", [0, 0, 0]))
            return world(point, b["parent"]) if "parent" in b else point
        points, total, count = [], 0, 0
        for n, b in index.items():
            for c in b.get("cubes", []):
                count += 1
                w, h, d = c["size"]
                if "same" not in materials.get(n, {}):
                    total += 2*w*d+2*h*(w+d)
                points.extend(world(p, n) for p in itertools.product(*
                              [(v, v+s) for v, s in zip(c["origin"], c["size"])]))
        lo, hi = ([min(p[i] for p in points) for i in range(3)],
                  [max(p[i] for p in points) for i in range(3)])
        assert total < 40000, (name, total)
        assert (25 <= count <= 50) if name == "chord_note" else (70 <= count <= 160), (name, count)
        assert abs(lo[1]) < 1e-6, (name, "lowest Y", lo[1])
        print(f"PASS {name}: {count} cubes; sheet {total:g}/40000; "
              f"rest min {[round(v,3) for v in lo]} max {[round(v,3) for v in hi]}; "
              f"span {[round(b-a,3) for a,b in zip(lo,hi)]} px")
    assert animation["format_version"] == "1.8.0"
    assert set(animation["animations"]) == {f"animation.{n}.idle" for n in NAMES}
    for n in NAMES:
        clip = animation["animations"][f"animation.{n}.idle"]
        duration = 2 if n in {"broken_chord", "chord_note"} else 3
        assert clip["loop"] is True and clip["animation_length"] == duration
        names = {b["name"] for b in models[n]["minecraft:geometry"][0]["bones"]}
        assert set(clip["bones"]) <= names
        for channels in clip["bones"].values():
            assert set(channels) <= {"position", "rotation"}
            for keys in channels.values():
                times = sorted(map(float, keys))
                assert times[0] == 0 and times[-1] == duration
                assert list(keys.values())[0] == list(keys.values())[-1]
                assert all(len(v) == 3 and all(math.isfinite(x) for x in v) for v in keys.values())
    print("PASS four idle clips: valid targets, finite keyframes, matching loop endpoints")


def main():
    for build in (remembered_fall, broken_chord, chord_note, first_voice):
        build()
    output = {name+".geo.json": model for name, model in MODELS.items()}
    output.update({"echoes.materials.json": MATERIALS, "echoes.animation.json": animations()})
    for name, data in output.items():
        (HERE/name).write_text(json.dumps(data, indent=2)+"\n")
    loaded = {n: json.loads((HERE/(n+".geo.json")).read_text()) for n in NAMES}
    validate(loaded, json.loads((HERE/"echoes.materials.json").read_text()),
             json.loads((HERE/"echoes.animation.json").read_text()))


if __name__ == "__main__":
    main()
