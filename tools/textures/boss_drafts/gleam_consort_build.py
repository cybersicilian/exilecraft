#!/usr/bin/env python3
"""Build the Gleam Consort shape draft from gleam_consort_raw.png.

Done: all named rig hooks, mirrored skins and half-pixel boxes validate; the
boss has 150..260 cubes under 160000 sheet units; the ground add has 15..35.
Plan: stepped gel/clear skirt -> articulated porcelain/crown -> add/idle ->
validate serialized files. Run: python3 -B gleam_consort_build.py [--check].

Decisions: the brief enumerates NINE plates despite calling them eight; retain
all four top plates, three hanging plates and two doors, with resonant cracks.
The y>=10 hover rule applies to the boss; the explicitly ground-hopping add
rests at y=0. Door aperture follows the sheet's stepped inner edges. The model
brief's explicit rig/scale overrides the older vanilla tree in the design doc.
Raw UVs are placeholders for geo_paint.py, never a game-ready packed texture.
Only the four requested JSON files are written. No Gradle or git is used.
"""
from __future__ import annotations

import argparse
import copy
import itertools
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent


def box(x, y, z, w, h, d):
    return {"origin": [x, y, z], "size": [w, h, d], "uv": [0, 0]}


def reflect(cube):
    result = copy.deepcopy(cube)
    result["origin"][0] = -cube["origin"][0] - cube["size"][0]
    return result


class Model:
    def __init__(self, name, texture):
        self.name, self.texture = name, texture
        self.bones, self.materials = {}, {}

    def bone(self, name, parent, pivot, cubes=(), material=None, finish=(),
             rotation=None, cracks=None):
        assert name not in self.bones, name
        entry = {"name": name, "pivot": list(pivot)}
        if parent is not None:
            entry["parent"] = parent
        if cubes:
            entry["cubes"] = list(cubes)
        if rotation:
            entry["rotation"] = list(rotation)
        self.bones[name] = entry
        if material:
            self.materials[name] = {"material": material, "finish": list(finish)}
            if cracks:
                self.materials[name]["cracks"] = cracks
        return entry

    def mirror(self, source, target, parent=None):
        src = self.bones[source]
        p = src["pivot"]
        entry = self.bone(target, parent or src.get("parent"), (-p[0], p[1], p[2]),
                          [reflect(c) for c in src.get("cubes", [])])
        if "rotation" in src:
            x, y, z = src["rotation"]
            entry["rotation"] = [x, -y, -z]
        if src.get("cubes"):
            self.materials[target] = {"same": source}

    def geometry(self):
        boss = self.name == "gleam_consort"
        return {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": "geometry.exile_frontier." + self.name,
                            "texture_width": self.texture,
                            "texture_height": self.texture,
                            "visible_bounds_width": 8 if boss else 2,
                            "visible_bounds_height": 8 if boss else 2,
                            "visible_bounds_offset": [0, 3 if boss else .5, 0]},
            "bones": list(self.bones.values())}]}


def consort():
    m = Model("gleam_consort", 64)
    m.bone("root", None, (0, 0, 0))
    m.bone("body", "root", (0, 24, 0))
    m.bone("gel", "body", (0, 56, 0), [
        box(-30, 24, -30, 60, 64, 60),
        box(-32, 28, -32, 64, 56, 64),
        box(-31, 26, -31, 62, 60, 62)],
        "void_violet", ("gel", "layered"), cracks="none")
    # Thin inner rind stays above the clear skirt, leaving a view of the core.
    m.bone("gel_rind", "gel", (0, 56, 0), [
        box(-28, 49, -28, 12, 35, 1.5),
        box(16, 49, -28, 12, 35, 1.5),
        box(-16, 81, -28, 32, 3, 1.5),
        box(-28, 49, 26.5, 56, 35, 1.5),
        box(-28, 49, -26.5, 1.5, 35, 53),
        box(26.5, 49, -26.5, 1.5, 35, 53),
        box(-26.5, 83, -26.5, 53, 1.5, 53)],
        "void_violet", ("gel", "dense", "layered"), cracks="none")
    bubbles = []
    for x, y, z, s in [(-23, 37, -24, 4), (20, 33, -25, 3),
                       (-12, 30, 24, 2), (24, 44, 13, 3),
                       (-22, 65, 19, 4), (15, 77, 21, 2),
                       (7, 40, -24, 2), (-25, 32, 3, 3)]:
        bubbles += [box(x, y, z, s, s, s),
                    box(x+.5, y+s-.5, z-.5, 1, .5, 1)]
    m.bone("gel_bubbles", "gel", (0, 56, 0), bubbles,
           "void_violet", ("gel", "layered"), cracks="none")
    for i, (x, z, w, length) in enumerate([
            (-17, -9, 6, 8), (13, 9, 6, 10),
            (-2, 16, 4, 12), (16, -18, 4, 6)], 1):
        m.bone(f"drip_{i}", "gel", (x, 24, z), [
            box(x-w/2, 21, z-w/2, w, 3, w),
            box(x-w/2+.5, 26-length, z-w/2+.5, w-1, length-5, w-1),
            box(x-w/2+1, 24-length, z-w/2+1, w-2, 2, w-2)],
            "void_violet", ("gel", "layered"), cracks="none")
    core = [box(-7, 51, -7, 14, 14, 14)]
    for axis in range(3):
        for sign in (-1, 1):
            o, s = [-4, 54, -4], [8, 8, 8]
            o[axis] = [0, 58, 0][axis] + (-8 if sign < 0 else 7)
            s[axis] = 1
            core.append(box(*o, *s))
    m.bone("core", "body", (0, 58, 0), core,
           "resonance", ("glow", "frost"), rotation=(45, 0, 45))
    cage = [box(-11, 57, -11, 22, 2, 2), box(-11, 57, 9, 22, 2, 2),
            box(-11, 57, -9, 2, 2, 18), box(9, 57, -9, 2, 2, 18)]
    cage += [box(x, 56.5, z, 3, 3, 3) for x in (-11.5, 8.5)
             for z in (-11.5, 8.5)]
    m.bone("core_ring", "core", (0, 58, 0), cage, "chrome", ("worn",))
    m.bone("eyes", "body", (0, 68, -26), [
        box(7, 63, -27, 6, 10, 2), box(-13, 63, -27, 6, 10, 2)],
        "ink", ("seams",))
    m.bone("eye_glint_l", "eyes", (10, 69, -27), [
        box(9, 68, -27.5, 2, 2, .5), box(9.5, 64, -27.5, 1, 3.5, .5)],
        "resonance", ("glow",))
    m.mirror("eye_glint_l", "eye_glint_r")
    m.bone("mouth", "body", (0, 46, -27), [
        box(-10, 43, -28, 20, 6, 2),
        box(-12, 44, -28, 2, 4, 2), box(10, 44, -28, 2, 4, 2)],
        "ink", ("seams",))
    m.bone("veil", "body", (0, 88, 0))
    for name, sx, sz in [("ne", 1, -1), ("nw", -1, -1),
                          ("se", 1, 1), ("sw", -1, 1)]:
        # Canonical northeast quadrant; reflected around the cross, not rotated.
        def quad(c):
            c = copy.deepcopy(c)
            if sx < 0:
                c = reflect(c)
            if sz > 0:
                c["origin"][2] = -c["origin"][2]-c["size"][2]
            return c
        n = "plate_" + name
        m.bone(n, "veil", (0, 88, 0), list(map(quad, [
            box(3, 88, -29, 26, 3, 26),
            box(2, 88.5, -27, 1, 2, 23),
            box(5, 88.5, -30, 22, 2, 1),
            box(7, 91, -25, 16, .5, 16)])),
            "enamel", ("chipped", "seams"), cracks="resonant")
        m.bone(n+"_trim", n, (0, 88, 0), list(map(quad, [
            box(2, 87.5, -30, 28, .5, 28),
            box(1.5, 88, -30.5, .5, 3, 29),
            box(29.5, 88, -30.5, .5, 3, 29),
            box(2, 88, -30.5, 27.5, 3, .5),
            box(2, 88, -2, 27.5, 3, .5)])), "chrome", ("worn",))
        m.bone(n+"_cracks", n, (0, 88, 0), list(map(quad, [
            box(3, 91, -7, 9, .5, .5),
            box(11.5, 91, -17, .5, .5, 10.5),
            box(12, 91, -17, 6, .5, .5)])), "resonance", ("glow",))
    hanging_plate(m, "plate_l", (33, 88, 0), "side")
    for suffix in ("", "_trim", "_cracks"):
        m.mirror("plate_l"+suffix, "plate_r"+suffix,
                 "veil" if not suffix else "plate_r")
    hanging_plate(m, "plate_back", (0, 88, 33), "back")
    door(m)
    for suffix in ("", "_trim", "_cracks", "_hinges"):
        m.mirror("door_l"+suffix, "door_r"+suffix,
                 "veil" if not suffix else "door_r")
    m.bone("crack", "veil", (0, 88, 0), [
        box(-1, 88, -30, 2, 1, 60), box(-30, 88, -1, 60, 1, 2)],
        "resonance", ("glow",))
    m.bone("spikes", "veil", (0, 91, 0))
    for n, x, z, w, h in [("c", 0, 0, 8, 10),
                           ("ne", 22, -22, 4, 6), ("nw", -22, -22, 4, 6),
                           ("se", 22, 22, 4, 6), ("sw", -22, 22, 4, 6)]:
        name = "spike_" + n
        levels = [(0, 4, 8), (4, 3, 6), (7, 2, 4), (9, 1, 2)] if w == 8 else [
            (0, 3, 4), (3, 2, 3), (5, 1, 1)]
        m.bone(name, "spikes", (x, 91, z), [
            box(x-s/2, 91+y, z-s/2, s, height, s)
            for y, height, s in levels], "shardglass", ("frost", "glow"))
        m.bone(name+"_socket", name, (x, 91, z), [
            box(x-w/2-1, 90, z-w/2-1, w+2, 1, w+2),
            box(x-w/2-.5, 91, z-w/2-.5, w+1, .5, w+1)], "chrome", ("worn",))
    return m


def hanging_plate(m, name, pivot, plane):
    # Local u goes across a panel, v up it, t outward from its gel face.
    def panel(u, v, t, w, h, d):
        if plane == "side":
            return box(33+t, v, u, d, h, w)
        return box(u, v, 33+t, w, h, d)
    slabs = [(-26, 50, 0, 52, 38, 3), (-28, 53, .5, 2, 33, 2),
             (26, 54, .5, 2, 32, 2), (-22, 48, .5, 42, 2, 2),
             (-20, 59, 3, 14, 18, .5), (9, 72, 3, 12, 10, .5)]
    trim = [(-26, 88, -.5, 52, .5, 4), (-26, 49.5, -.5, 52, .5, 4),
            (-28.5, 53, -.5, .5, 33, 4), (28, 54, -.5, .5, 32, 4),
            (-28.5, 52.5, -.5, 2.5, .5, 4), (26, 53.5, -.5, 2, .5, 4),
            (-22.5, 48, -.5, .5, 1.5, 4), (20, 48, -.5, .5, 1.5, 4)]
    cracks = [(-8, 78, 3, .5, 10, .5), (-8, 77.5, 3, 13, .5, .5),
              (4.5, 67, 3, .5, 11, .5), (5, 66.5, 3, 11, .5, .5),
              (15.5, 56, 3, .5, 11, .5)]
    m.bone(name, "veil", pivot, [panel(*c) for c in slabs],
           "enamel", ("chipped", "seams"), cracks="resonant")
    m.bone(name+"_trim", name, pivot, [panel(*c) for c in trim], "chrome", ("worn",))
    m.bone(name+"_cracks", name, pivot, [panel(*c) for c in cracks],
           "resonance", ("glow",))


def door(m):
    p = (30, 88, -33)
    # Open, shy face aperture cut out of the inner edge; no huge flat slab.
    m.bone("door_l", "veil", p, [
        box(3, 80, -36, 27, 8, 3), box(14, 69, -36, 16, 11, 3),
        box(18, 57, -36, 12, 12, 3), box(22, 48, -36, 8, 9, 3),
        box(2, 82, -35.5, 1, 5, 2),
        box(16, 73, -36.5, 10, 10, .5),
        box(22, 55, -36.5, 5, 9, .5)],
        "enamel", ("chipped", "seams"), cracks="resonant")
    m.bone("door_l_trim", "door_l", p, [
        box(30, 48, -36.5, .5, 40, 4), box(3, 88, -36.5, 27, .5, 4),
        box(2.5, 80, -36.5, .5, 2, 4), box(3, 79.5, -36.5, 11, .5, 4),
        box(13.5, 69, -36.5, .5, 10.5, 4), box(14, 68.5, -36.5, 4, .5, 4),
        box(17.5, 57, -36.5, .5, 11.5, 4), box(18, 56.5, -36.5, 4, .5, 4),
        box(21.5, 48, -36.5, .5, 8.5, 4), box(22, 47.5, -36.5, 8, .5, 4)],
        "chrome", ("worn",))
    m.bone("door_l_cracks", "door_l", p, [
        box(7, 84, -36.5, 14, .5, .5), box(20.5, 78, -36.5, .5, 6, .5),
        box(21, 77.5, -36.5, 5, .5, .5), box(25.5, 66, -36.5, .5, 11.5, .5),
        box(18, 65.5, -36.5, 8, .5, .5)], "resonance", ("glow",))
    knuckles = []
    for y in (52, 66, 80):
        knuckles += [box(29, y, -37, 3, 5, 4), box(30, y+.5, -37.5, 1, 4, .5)]
    m.bone("door_l_hinges", "door_l", p, knuckles, "chrome", ("worn",))


def gleamlet():
    m = Model("gleamlet", 32)
    m.bone("root", None, (0, 0, 0))
    m.bone("gleamlet_body", "root", (0, 0, 0))
    m.bone("gleamlet_gel", "gleamlet_body", (0, 8, 0), [
        box(-7, 0, -7, 14, 16, 14), box(-8, 2, -8, 16, 12, 16),
        box(-7.5, 1, -7.5, 15, 14, 15)],
        "void_violet", ("gel", "layered"), cracks="none")
    m.bone("gleamlet_rind", "gleamlet_gel", (0, 8, 0), [
        box(-6, 9, -6, 12, 5, 1), box(-6, 9, 5, 12, 5, 1)],
        "void_violet", ("gel", "dense", "layered"), cracks="none")
    m.bone("gleamlet_prism", "gleamlet_body", (0, 7, 0), [
        box(-3, 4, -3, 6, 6, 6), box(-2, 10, -2, 4, .5, 4),
        box(-2, 3.5, -2, 4, .5, 4)], "resonance", ("glow", "frost"),
        rotation=(45, 0, 45))
    m.bone("gleamlet_cap", "gleamlet_body", (0, 16, 0), [
        box(-5, 16, -5, 10, 2, 10), box(-4, 18, -4, 8, .5, 8)],
        "enamel", ("chipped", "seams"), cracks="resonant")
    m.bone("gleamlet_rim", "gleamlet_cap", (0, 16, 0), [
        box(-6, 16, -6, 12, 1, 1), box(-6, 16, 5, 12, 1, 1),
        box(-6, 16, -5, 1, 1, 10), box(5, 16, -5, 1, 1, 10)], "chrome", ("worn",))
    m.bone("gleamlet_eyes", "gleamlet_body", (0, 11, -7), [
        box(-4, 10, -7.5, 2, 3, 1), box(2, 10, -7.5, 2, 3, 1)], "ink", ())
    m.bone("gleamlet_glints", "gleamlet_eyes", (0, 11, -7), [
        box(-3.5, 11.5, -8, 1, 1, .5), box(2.5, 11.5, -8, 1, 1, .5)],
        "resonance", ("glow",))
    return m


def idle():
    times = [i/8 for i in range(25)]
    def frames(fn):
        return {str(t): [round(v, 6) for v in fn(t)] for t in times}
    channels = {"body": {"position": frames(lambda t: (0, math.sin(t*2*math.pi/3), 0))},
                "core": {"rotation": {"0.0": [0, 0, 0], "3.0": [0, 360, 0]}}}
    breathe = frames(lambda t: (0, .25*(1-math.cos(t*2*math.pi/3)), 0))
    for n in ("plate_ne", "plate_nw", "plate_se", "plate_sw"):
        channels[n] = {"position": breathe}
    return {"format_version": "1.8.0", "animations": {
        "animation.gleam_consort.idle": {"loop": True, "animation_length": 3,
                                        "bones": channels}}}


def posed_point(point, bone, bones):
    """Rest corner transform in the same Euler convention as geo_preview.py."""
    p = list(point)
    while bone:
        b = bones[bone]
        px, py, pz = b["pivot"]
        x, y, z = (p[0]-px, p[1]-py, p[2]-pz)
        rx, ry, rz = b.get("rotation", [0, 0, 0])
        rx, ry, rz = map(math.radians, (-rx, ry, -rz))
        y, z = y*math.cos(rx)-z*math.sin(rx), y*math.sin(rx)+z*math.cos(rx)
        x, z = x*math.cos(ry)+z*math.sin(ry), -x*math.sin(ry)+z*math.cos(ry)
        x, y = x*math.cos(rz)-y*math.sin(rz), x*math.sin(rz)+y*math.cos(rz)
        p = [x+px, y+py, z+pz]
        bone = b.get("parent")
    return p


def bounds(bones, subset=None):
    points = []
    for n, b in bones.items():
        if subset is not None and n not in subset:
            continue
        for c in b.get("cubes", []):
            for corner in itertools.product((0, 1), repeat=3):
                p = [o+t*s for o, t, s in zip(c["origin"], corner, c["size"])]
                points.append(posed_point(p, n, bones))
    return ([min(p[a] for p in points) for a in range(3)],
            [max(p[a] for p in points) for a in range(3)])


def resolved(name, mats):
    visited = set()
    while "same" in mats[name]:
        assert name not in visited, ("material cycle", name)
        visited.add(name)
        name = mats[name]["same"]
    return mats[name]


def required_hooks():
    hooks = {"root": (None, [0, 0, 0]), "body": ("root", [0, 24, 0]),
             "gel": ("body", [0, 56, 0]), "core": ("body", [0, 58, 0]),
             "core_ring": ("core", [0, 58, 0]), "eyes": ("body", [0, 68, -26]),
             "mouth": ("body", [0, 46, -27]), "veil": ("body", [0, 88, 0]),
             "plate_l": ("veil", [33, 88, 0]), "plate_r": ("veil", [-33, 88, 0]),
             "plate_back": ("veil", [0, 88, 33]),
             "door_l": ("veil", [30, 88, -33]), "door_r": ("veil", [-30, 88, -33]),
             "crack": ("veil", [0, 88, 0]), "spikes": ("veil", [0, 91, 0])}
    for i, p in enumerate([[-17, 24, -9], [13, 24, 9], [-2, 24, 16], [16, 24, -18]], 1):
        hooks[f"drip_{i}"] = ("gel", p)
    for q, x, z in [("ne", 22, -22), ("nw", -22, -22),
                     ("se", 22, 22), ("sw", -22, 22), ("c", 0, 0)]:
        if q != "c":
            hooks["plate_"+q] = ("veil", [0, 88, 0])
        hooks["spike_"+q] = ("spikes", [x, 91, z])
    for s, x in [("l", 10), ("r", -10)]:
        hooks["eye_glint_"+s] = ("eyes", [x, 69, -27])
    for n in ("plate_l", "plate_r", "plate_back", "door_l", "door_r"):
        for suffix in ("_trim", "_cracks"):
            hooks[n+suffix] = (n, hooks[n][1])
    return hooks


def validate(geo, mats, is_boss):
    g = geo["minecraft:geometry"][0]
    seq = g["bones"]
    bones = {b["name"]: b for b in seq}
    assert len(bones) == len(seq)
    assert geo["format_version"] == "1.12.0"
    hooks = required_hooks() if is_boss else {
        "root": (None, [0, 0, 0]), "gleamlet_body": ("root", [0, 0, 0]),
        "gleamlet_gel": ("gleamlet_body", [0, 8, 0]),
        "gleamlet_prism": ("gleamlet_body", [0, 7, 0]),
        "gleamlet_cap": ("gleamlet_body", [0, 16, 0]),
        "gleamlet_eyes": ("gleamlet_body", [0, 11, -7])}
    for n, (parent, pivot) in hooks.items():
        assert n in bones, ("missing hook", n)
        assert (bones[n].get("parent"), bones[n]["pivot"]) == (parent, pivot), n
    sheet, count, mirrored = 0, 0, 0
    for n, b in bones.items():
        seen, at = set(), n
        while at is not None:
            assert at in bones and at not in seen, ("hierarchy", n, at)
            seen.add(at)
            at = bones[at].get("parent")
        for c in b.get("cubes", []):
            assert set(c) == {"origin", "size", "uv"}, (n, c)
            assert c["uv"] == [0, 0]
            assert len(c["size"]) == len(c["origin"]) == 3
            assert all(s > 0 and s*2 == round(s*2) for s in c["size"]), (n, c)
            assert all(v*2 == round(v*2) for v in c["origin"]), (n, c)
            spec = resolved(n, mats)
            assert spec["material"] in {"void_violet", "enamel", "chrome", "resonance", "shardglass", "ink"}
            if spec["material"] == "void_violet":
                assert "gel" in spec["finish"] and spec.get("cracks") == "none", n
            if "same" not in mats[n]:
                w, h, d = c["size"]
                sheet += 2*w*d+2*h*(w+d)
            count += 1
        if b.get("cubes") and (n.endswith("_r") or "same" in mats[n]):
            src = n[:-2]+"_l" if n.endswith("_r") else mats[n]["same"]
            assert mats[n] == {"same": src}, n
            assert b["cubes"] == [reflect(c) for c in bones[src]["cubes"]], n
            assert b["pivot"] == [-bones[src]["pivot"][0], *bones[src]["pivot"][1:]], n
            mirrored += 1
    lo, hi = bounds(bones)
    assert sheet < 160000, sheet
    assert (150 <= count <= 260) if is_boss else (15 <= count <= 35), count
    assert lo[1] >= (10 if is_boss else 0), lo
    if is_boss:
        assert not bones["body"].get("cubes")
        assert bones["core"]["rotation"] == [45, 0, 45]
        gel_lo, gel_hi = bounds(bones, {"gel"})
        assert gel_lo == [-32, 24, -32] and gel_hi == [32, 88, 32]
        assert hi[1] == 101
        for n in ("plate_ne", "plate_nw", "plate_se", "plate_sw", "plate_l",
                  "plate_r", "plate_back", "door_l", "door_r"):
            assert resolved(n, mats)["cracks"] == "resonant", n
        print(f"PASS gel envelope: {gel_lo} .. {gel_hi}; crown tip: {hi[1]}")
    else:
        assert bounds(bones, {"gleamlet_gel"}) == ([-8, 0, -8], [8, 16, 8])
    print(f"PASS {g['description']['identifier']}: {count} cubes, {len(bones)} bones, "
          f"{mirrored} exact mirror aliases; bounds {lo} .. {hi}; sheet {sheet:g}")
    return sheet


def validate_idle(animation):
    assert animation["format_version"] == "1.8.0"
    a = animation["animations"]["animation.gleam_consort.idle"]
    assert a["loop"] is True and a["animation_length"] == 3
    channels = a["bones"]
    bob = channels["body"]["position"]
    assert bob["0.0"] == bob["3.0"] == [0, 0, 0]
    assert min(p[1] for p in bob.values()) == -1 and max(p[1] for p in bob.values()) == 1
    assert channels["core"]["rotation"] == {"0.0": [0, 0, 0], "3.0": [0, 360, 0]}
    for n in ("plate_ne", "plate_nw", "plate_se", "plate_sw"):
        poses = channels[n]["position"]
        assert poses["0.0"] == poses["3.0"] == [0, 0, 0]
        assert max(p[1] for p in poses.values()) == .5
    print("PASS idle: seamless 3 s loop, +/-1 px bob, 360 degree core spin, 0.5 px plate lift")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="validate without rewriting; fail on stale output")
    args = parser.parse_args()
    boss, add = consort(), gleamlet()
    mats = boss.materials | add.materials
    outputs = {"gleam_consort.geo.json": boss.geometry(),
               "gleam_consort.materials.json": mats,
               "gleam_consort.animation.json": idle(),
               "gleamlet.geo.json": add.geometry()}
    # Check the serialized representation, not just the in-memory builder.
    text = {n: json.dumps(v, indent=2)+"\n" for n, v in outputs.items()}
    data = {n: json.loads(s) for n, s in text.items()}
    total = validate(data["gleam_consort.geo.json"], mats, True)
    total += validate(data["gleamlet.geo.json"], mats, False)
    assert total < 160000, total
    print(f"PASS combined sheet budget: {total:g} / 160000 (mirrored skins excluded)")
    validate_idle(data["gleam_consort.animation.json"])
    for name, content in text.items():
        path = HERE / name
        if args.check:
            assert path.read_text() == content, f"stale output: {name}"
        else:
            path.write_text(content)
    print("PASS four JSON outputs " + ("match the generator" if args.check else "written"))


if __name__ == "__main__":
    main()
