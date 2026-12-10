#!/usr/bin/env python3
"""Escapement shape draft, following escapement_raw.png and escapement_model_prompt.txt.

Done criteria: 260-420 half-pixel-sized boxes; exact game hooks and mirrored
limbs; <300000 unique face pixels; grounded 158px silhouette and 96px wheel.
Plan: build layered clock/limbs, repeat wheel parts, write idle, validate all.
Run: PYTHONDONTWRITEBYTECODE=1 python3 escapement_build.py
Only writes the three escapement JSON drafts beside this generator. UVs are
deliberately placeholders for geo_paint.py. No game assets are installed.
"""
from __future__ import annotations

import copy
import itertools
import json
import math
from pathlib import Path
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from geo_build import cube, ring
from geo_preview import affine, keyframe, rot, transforms
import numpy as np


BONES: list[dict] = []
MATERIALS: dict[str, dict] = {}
REQUIRED: dict[str, tuple[str | None, list[float]]] = {
    "root": (None, [0, 0, 0]), "pelvis": ("root", [0, 60, 0]),
    "trunk": ("pelvis", [0, 70, 0]), "window": ("trunk", [0, 92, -10]),
    "pendulum": ("trunk", [0, 112, -4]),
    "pendulum_bob": ("pendulum", [0, 77, -4]),
    "hood": ("trunk", [0, 114, 0]), "dial": ("hood", [0, 131, -12]),
    "hand_hour": ("dial", [0, 131, -12]),
    "hand_minute": ("dial", [0, 131, -12]),
    "numerals": ("dial", [0, 131, -12]),
    "escape_wheel": ("trunk", [0, 100, 14]),
}
for side, sign in (("left", 1), ("right", -1)):
    for part, parent, pivot in (
        ("thigh", "pelvis", [10, 60, 0]),
        ("shin", f"{side}_thigh", [10, 30, 0]),
        ("foot", f"{side}_shin", [10, 4, 0]),
        ("upper_arm", "trunk", [19, 110, 0]),
        ("forearm", f"{side}_upper_arm", [19, 74, 0]),
        ("anchor", f"{side}_forearm", [19, 40, 0]),
        ("pallets", f"{side}_anchor", [19, 37, 0]),
    ):
        REQUIRED[f"{side}_{part}"] = (parent, [sign * pivot[0], *pivot[1:]])
for i in range(12):
    a = math.radians(i * 30)
    REQUIRED[f"tooth_{i}"] = ("escape_wheel", [42 * math.sin(a), 100 + 42 * math.cos(a), 14])
    REQUIRED[f"tooth_{i}_tip"] = (f"tooth_{i}", [1.5 * math.cos(a) + 47 * math.sin(a),
                                               100 - 1.5 * math.sin(a) + 47 * math.cos(a), 14])


def bone(name, parent=None, pivot=None, material="brass", finish=(), cracks=False, rotation=None):
    if name in REQUIRED:
        parent, pivot = REQUIRED[name]
    entry = {"name": name, "pivot": pivot or [0, 0, 0]}
    if parent:
        entry["parent"] = parent
    if rotation:
        entry["rotation"] = rotation
    BONES.append(entry)
    MATERIALS[name] = {"material": material, "finish": list(finish)}
    if cracks:
        MATERIALS[name]["cracks"] = "split"
    return entry


def box(b, centre, size, turn=None, pivot=None):
    cb = cube(tuple(centre), tuple(size))
    if turn:
        cb.update(rotation=list(turn), pivot=list(pivot or centre))
    b.setdefault("cubes", []).append(cb)
    return cb


def layers(b, x, y, z, rows):
    for dy, w, h, d in rows:
        box(b, (x, y + dy, z), (w, h, d))


def disc(b, x, y, z, diameter, depth):
    """Nonoverlapping horizontal bands: stepped round silhouette, no flat plate corners."""
    unit = diameter / 10
    # 10/16/20 widths in the source sheet become five stepped bands.
    for off, width, height in ((-4, 6, 2), (-2.5, 8, 1), (0, 10, 4), (2.5, 8, 1), (4, 6, 2)):
        box(b, (x, y + off * unit, z), (width * unit, height * unit, depth))


def mirror_limb():
    for left in list(BONES):
        if not left["name"].startswith("left_"):
            continue
        right = copy.deepcopy(left)
        name = left["name"]
        right["name"] = name.replace("left_", "right_", 1)
        if right.get("parent", "").startswith("left_"):
            right["parent"] = right["parent"].replace("left_", "right_", 1)
        right["pivot"][0] *= -1
        if "rotation" in right:
            right["rotation"][1:] = [-v for v in right["rotation"][1:]]
        for cb in right.get("cubes", []):
            cb["origin"][0] = -cb["origin"][0] - cb["size"][0]
            if "pivot" in cb:
                cb["pivot"][0] *= -1
                cb["rotation"][1:] = [-v for v in cb["rotation"][1:]]
        BONES.append(right)
        MATERIALS[right["name"]] = {"same": name}


def build_body():
    bone("root")
    p = bone("pelvis", finish=("filigree", "worn"))
    layers(p, 0, 60, 0, [(1, 40, 2, 28), (3, 38, 2, 26), (5.5, 36, 3, 24),
                          (8, 38, 2, 26), (9.5, 36, 1, 24)])
    for x in (-15, 15):
        box(p, (x, 65.5, -12.5), (3, 3, 1))
    leg = bone("left_thigh", finish=("seams", "rivets"))
    box(leg, (10, 45, 0), (8, 30, 8))
    for dx in (-5, 5):
        box(leg, (10 + dx, 45, -4), (2, 30, 4))
        box(leg, (10 + dx, 45, 4), (2, 30, 4))
    layers(leg, 10, 30, 0, [(0, 14, 4, 14), (3, 12, 2, 12), (27, 14, 2, 14), (29, 12, 2, 12)])
    for dx, dz in ((-7, -4), (-7, 4), (7, -4), (7, 4), (-4, -7), (4, -7), (-4, 7), (4, 7)):
        box(leg, (10 + dx, 30, dz), (3, 4, 3))
    g = bone("left_thigh_train", "left_thigh", [10, 45, 0], "bellbronze", ("verdigris",))
    for y, dx in ((36, -1.5), (45, 1.5), (54, -1.5)):
        disc(g, 10 + dx, y, -4.5, 5, 1)
    shin = bone("left_shin", finish=("seams", "worn"))
    box(shin, (10, 17, 0), (8, 26, 8))
    for dx in (-5, 5):
        box(shin, (10 + dx, 17, 0), (2, 26, 12))
    layers(shin, 10, 4, 0, [(1, 14, 2, 14), (3, 12, 2, 12), (22, 14, 2, 14)])
    sw = bone("left_shin_wheel", "left_shin", [17, 17, 0], "bellbronze", ("ticks", "rivets"))
    # A 6x6x2 wheel on the OUTSIDE face, its stepped disc lies in yz.
    for dy, dz, h, d in ((0, 0, 4, 6), (-2.5, 0, 1, 4), (2.5, 0, 1, 4)):
        box(sw, (17, 17 + dy, dz), (2, h, d))
    box(sw, (18.5, 17, 0), (1, 2, 2))
    foot = bone("left_foot", finish=("worn", "seams"))
    # Bun profile in both elevation and plan, keeping 20x4x24 overall.
    for y, height, inset in ((0.5, 1, 2), (2, 2, 0)):
        for dz, width, depth in ((-10, 14, 4), (-6, 18, 4), (0, 20, 8), (6, 18, 4), (10, 14, 4)):
            box(foot, (10, y, -2 + dz), (width - inset, height, depth))
    for dz, width, depth in ((-7, 10, 4), (0, 14, 10), (7, 10, 4)):
        box(foot, (10, 3.5, -2 + dz), (width, 1, depth))
    t = bone("trunk", "pelvis", material="bellbronze", finish=("seams", "verdigris"), cracks=True)
    box(t, (0, 92, 10), (32, 44, 2))
    box(t, (0, 92, 11.5), (26, 36, 1))
    box(t, (0, 92, 12.5), (20, 28, 1))
    frame = bone("case_frame", "trunk", [0, 70, 0], finish=("filigree", "rivets"), cracks=True)
    for x in (-14.5, 14.5):
        box(frame, (x, 92, 0), (3, 44, 18))
        box(frame, (x, 92, -10), (5, 44, 2))
        box(frame, (x, 92, -11.5), (2, 38, 1))
    for y in (73.5, 110.5):
        box(frame, (0, y, -10), (24, 7, 2))
        box(frame, (0, y, -11.5), (25, 2, 1))
    layers(frame, 0, 70, 0, [(1, 34, 2, 22), (43, 34, 2, 22)])
    window = bone("window", material="glass", finish=("clear", "frost"))
    box(window, (0, 92, -10), (22, 30, 0.5))
    pend = bone("pendulum", material="steel", finish=("worn",))
    box(pend, (0, 97, -4), (2, 30, 2))
    box(pend, (0, 111, -4), (4, 2, 3))
    bob = bone("pendulum_bob", material="resonance", finish=("glow",))
    disc(bob, 0, 77, -4, 10, 3)


def build_hood():
    h = bone("hood", finish=("filigree", "rivets"), cracks=True)
    box(h, (0, 131, 9), (36, 30, 4))
    box(h, (0, 131, 11.5), (30, 24, 1))
    box(h, (0, 131, 12.5), (24, 18, 1))
    for x in (-16, 16):
        box(h, (x, 131, -1), (4, 30, 18))
        box(h, (x, 131, -11), (3, 26, 2))
    layers(h, 0, 114, 0, [(1, 38, 2, 24), (3, 36, 2, 22),
                           (31, 38, 2, 24), (33, 40, 2, 26)])
    # Pediment is a stepped triangular cap rather than one flat rectangle.
    for y, w in ((149, 32), (151, 24), (153, 16), (155, 8)):
        box(h, (0, y, 0), (w, 2, 22))
    for x in (-16, 16):
        layers(h, x, 148, 0, [(1, 6, 2, 6), (3, 4, 2, 4),
                              (5, 6, 2, 6), (7, 4, 2, 4), (9, 2, 2, 2)])
    # Layered chapter ring is made from axis-aligned stepped strips.
    bezel = bone("chapter_ring", "hood", [0, 131, -12], finish=("ticks", "filigree"))
    for y in (-14, 14):
        box(bezel, (0, 131 + y, -12.5), (20, 2, 3))
    for x in (-14, 14):
        box(bezel, (x, 131, -12.5), (2, 20, 3))
    for sx, sy in itertools.product((-1, 1), repeat=2):
        box(bezel, (sx * 11, 131 + sy * 12, -12.5), (4, 2, 3))
        box(bezel, (sx * 12, 131 + sy * 10, -12.5), (2, 4, 3))
    dial = bone("dial", material="enamel", finish=("worn",))
    # 26px face with corners stepped off: five contiguous, nonoverlapping bands.
    for dy, width, height in ((-12, 18, 2), (-10, 22, 2), (0, 26, 18), (10, 22, 2), (12, 18, 2)):
        box(dial, (0, 131 + dy, -12.5), (width, height, 1))
    marks = bone("numerals", material="resonance", finish=("glow",))
    ink = bone("numeral_ink", "numerals", [0, 131, -12], "ink")
    for i in range(12):
        a = math.radians(i * 30)
        x, y = round(10 * math.sin(a) * 2) / 2, 131 + round(10 * math.cos(a) * 2) / 2
        # Twelve black chapter marks with a slender luminous outer lip.
        box(ink, (x, y, -13.5), (1, 3 if i % 3 == 0 else 2, 0.5))
        box(marks, (x + 0.5, y, -13.5), (0.5, 2, 0.5))
    hour = bone("hand_hour", material="steel", rotation=[0, 0, -50])
    box(hour, (0, 135, -14), (2, 8, 1))
    box(hour, (0, 131, -14), (4, 4, 1))
    minute = bone("hand_minute", material="steel", rotation=[0, 0, 55])
    box(minute, (0, 136.5, -15.5), (2, 11, 1))
    box(minute, (0, 131, -15.5), (2, 2, 2))


def build_arms():
    arm = bone("left_upper_arm", finish=("seams", "rivets"), rotation=[0, 0, -10])
    box(arm, (19, 110, 0), (16, 8, 16))
    box(arm, (19, 110, -8.5), (12, 6, 1))
    box(arm, (19, 110, -9.5), (6, 4, 1))
    box(arm, (19, 92, 0), (8, 36, 12))
    for dx in (-5, 5):
        box(arm, (19 + dx, 92, 0), (2, 32, 8))
    for y in (76, 92, 105):
        box(arm, (19, y, 0), (12, 3, 12))
    fore = bone("left_forearm", finish=("seams", "rivets"), cracks=True, rotation=[0, 0, 4])
    box(fore, (19, 57, 0), (6, 34, 10))
    for dx in (-4, 4):
        box(fore, (19 + dx, 57, 0), (2, 30, 6))
    for y in (42, 57, 72):
        box(fore, (19, y, 0), (12, 3, 12))
    anchor = bone("left_anchor", finish=("rivets", "worn"), cracks=True)
    box(anchor, (19, 40, 0), (12, 12, 12))
    box(anchor, (19, 40, -6.5), (8, 8, 1))
    box(anchor, (19, 40, -7.5), (4, 4, 1))
    box(anchor, (19, 35, 0), (36, 6, 6))
    box(anchor, (19, 35, -3.5), (32, 2, 1))
    pallets = bone("left_pallets", finish=("worn",), cracks=True)
    tips = bone("left_pallet_tips", "left_pallets", [19, 37, 0], "garnet", ("worn",), cracks=True)
    for sign in (-1, 1):
        pivot = [19 + sign * 15, 37, 0]
        turn = [0, 0, sign * 20]
        # The last four pixels of the 14px pallet are ruby, visibly exposed.
        box(pallets, (pivot[0], 32, 0), (6, 10, 6), turn, pivot)
        box(tips, (pivot[0], 25, 0), (6, 4, 6.5), turn, pivot)
    mirror_limb()


def build_wheel():
    w = bone("escape_wheel", finish=("ticks", "rivets", "worn"), cracks=True)
    w.setdefault("cubes", []).extend(ring((0, 100, 14), 40, 4, 4, count=24))
    for i in range(8):
        box(w, (0, 121, 14), (4, 38, 4), (0, 0, i * 45), [0, 100, 14])
    layers(w, 0, 100, 14, [(0, 12, 12, 6)])
    box(w, (0, 100, 18), (10, 10, 2))
    box(w, (0, 100, 19.5), (6, 6, 1))
    for x, y in itertools.product((-4, 4), repeat=2):
        box(w, (x, 100 + y, 19.5), (1, 1, 1))
    for i in range(12):
        tooth = bone(f"tooth_{i}", finish=("worn",), cracks=True)
        # All twelve are rigidly rotated copies, sharing exact size/order UVs.
        turn, pivot = [0, 0, i * 30], [0, 100, 14]
        box(tooth, (0, 141, 14), (6, 6, 4), turn, pivot)
        box(tooth, (1, 145, 14), (4, 2, 4), turn, pivot)
        box(tooth, (2, 146.5, 14), (2, 1, 4), turn, pivot)
        tip = bone(f"tooth_{i}_tip", material="resonance", finish=("glow",))
        box(tip, (1.5, 147, 14), (3, 2, 4), turn, pivot)
        if i:
            MATERIALS[f"tooth_{i}"] = {"same": "tooth_0"}
            MATERIALS[f"tooth_{i}_tip"] = {"same": "tooth_0_tip"}


def idle():
    # Eight spokes and twelve teeth only repeat together every 90 degrees.
    # Resetting keyed 0->60 at the 2s seam would visibly turn the wheel back.
    # GeckoLib 4's life_time is the animatable's unwrapped clock in seconds:
    # exact one-second snaps continue forward across every clip loop.
    wheel = [0, 0, "math.floor(query.life_time) * 30"]
    anchor = {"0.0": [0, 0, -4], "0.975": [0, 0, -4], "1.0": [0, 0, 4],
              "1.975": [0, 0, 4], "2.0": [0, 0, -4]}
    pendulum = {f"{i / 16:.4f}": [0, 0, round(12 * math.cos(math.pi * i / 16), 6)] for i in range(33)}
    channels = {"pendulum": {"rotation": pendulum}, "escape_wheel": {"rotation": wheel},
                "left_anchor": {"rotation": anchor},
                "right_anchor": {"rotation": {t: [0, 0, -v[2]] for t, v in anchor.items()}}}
    clip = {"loop": True, "animation_length": 2, "bones": channels}
    return {"format_version": "1.8.0", "animations": {"animation.escapement.idle": clip}}


def sample_idle(animation, seconds):
    """Numerical QA pose; geo_preview's regular sampler accepts only numeric keys."""
    channels = animation["animations"]["animation.escapement.idle"]["bones"]
    pose = {}
    for name, tracks in channels.items():
        value = tracks["rotation"]
        if isinstance(value, list) and isinstance(value[2], str):
            assert value == [0, 0, "math.floor(query.life_time) * 30"]
            rotation = [0, 0, math.floor(seconds) * 30]
        else:
            rotation = keyframe(value, seconds % 2)
        pose[name] = {"rotation": rotation}
    return pose


def points(b, matrix):
    for cb in b.get("cubes", []):
        origin, size = cb["origin"], cb["size"]
        corners = np.array([[*v, 1] for v in itertools.product(*[(o, o + s) for o, s in zip(origin, size)])]).T
        if "rotation" in cb:
            corners = affine(cb["pivot"], rot(*cb["rotation"])) @ corners
        yield (matrix @ corners)[:3].T


def validate(geometry, animation):
    by_name = {b["name"]: b for b in BONES}
    assert len(by_name) == len(BONES), "duplicate bone"
    for name, (parent, pivot) in REQUIRED.items():
        assert name in by_name, name
        b = by_name[name]
        assert b.get("parent") == parent, (name, "parent")
        assert np.allclose(b["pivot"], pivot), (name, "pivot")
    print(f"PASS required hooks: {len(REQUIRED)} exact names, parents and pivots")
    count, total, mirrored = 0, 0, 0
    ramps = {"brass", "bellbronze", "enamel", "ink", "steel", "garnet", "glass", "resonance", "wood"}
    finishes = {"filigree", "rivets", "seams", "ticks", "chipped", "worn", "verdigris", "glow", "frost", "clear"}
    for b in BONES:
        name, spec = b["name"], MATERIALS[b["name"]]
        assert not b.get("parent") or b["parent"] in by_name
        if "same" in spec:
            source = by_name[spec["same"]]
            assert len(b.get("cubes", [])) == len(source.get("cubes", []))
            for cb, src in zip(b.get("cubes", []), source.get("cubes", [])):
                assert cb["size"] == src["size"], name
        else:
            assert spec["material"] in ramps and set(spec["finish"]) <= finishes
        if name.startswith("right_") and b.get("cubes"):
            twin = name.replace("right_", "left_", 1)
            assert spec == {"same": twin}, name
            for cb, src in zip(b["cubes"], by_name[twin]["cubes"]):
                assert cb["size"] == src["size"]
                assert np.allclose(cb["origin"], [-src["origin"][0] - src["size"][0], *src["origin"][1:]])
                if "rotation" in src:
                    assert cb["pivot"] == [-src["pivot"][0], *src["pivot"][1:]]
                    assert cb["rotation"] == [src["rotation"][0], -src["rotation"][1], -src["rotation"][2]]
            mirrored += 1
        for cb in b.get("cubes", []):
            count += 1
            assert set(cb) <= {"origin", "size", "uv", "rotation", "pivot"}
            assert cb["uv"] == [0, 0]
            assert all(s > 0 and abs(s * 2 - round(s * 2)) < 1e-7 for s in cb["size"]), (name, cb)
            if "same" not in spec:
                w, h, d = cb["size"]
                total += 2 * w * d + 2 * h * (w + d)
    assert 260 <= count <= 420, count
    assert total < 300000, total
    print(f"PASS mirrored parts: {mirrored}; cube count: {count}; unique sheet surface: {total:g} < 300000")
    at = transforms(geometry, {})
    bounds = np.concatenate([v for b in BONES for v in points(b, at[b["name"]])])
    lo, hi = bounds.min(axis=0), bounds.max(axis=0)
    assert abs(lo[1]) < 1e-6 and 156 <= hi[1] <= 160, (lo, hi)
    for side in ("left", "right"):
        foot = np.concatenate(list(points(by_name[f"{side}_foot"], at[f"{side}_foot"])))
        assert abs(foot[:, 1].min()) < 1e-6
    wheel = np.concatenate([v for b in BONES if b["name"] == "escape_wheel" or b["name"].startswith("tooth_")
                            for v in points(b, at[b["name"]])])
    span = np.ptp(wheel, axis=0)
    assert 95 <= span[0] <= 97 and 95 <= span[1] <= 97, span
    print(f"PASS posed bounds: min {lo.round(3).tolist()}, max {hi.round(3).tolist()}; wheel {span.round(3).tolist()} px")
    clip = animation["animations"]["animation.escapement.idle"]
    assert clip["loop"] is True and clip["animation_length"] == 2
    channels = clip["bones"]
    angles = [v[2] for v in channels["pendulum"]["rotation"].values()]
    assert min(angles) == -12 and max(angles) == 12
    for t, expected in ((0, 0), (0.999, 0), (1, 30), (1.999, 30), (2, 60), (2.001, 60), (3, 90)):
        pose = sample_idle(animation, t)
        assert pose["escape_wheel"]["rotation"][2] == expected
        assert abs(pose["left_anchor"]["rotation"][2]) <= 4
        assert pose["left_anchor"]["rotation"][2] == -pose["right_anchor"]["rotation"][2]
    print("PASS idle: 2s loop, pendulum +/-12deg, 30deg/s wheel snaps without loop rewind, mirrored +/-4deg anchors")


def main():
    build_body()
    build_hood()
    build_arms()
    build_wheel()
    geometry = {"description": {"identifier": "geometry.exile_frontier.escapement", "texture_width": 64,
                               "texture_height": 64, "visible_bounds_width": 10, "visible_bounds_height": 12,
                               "visible_bounds_offset": [0, 5, 0]}, "bones": BONES}
    animation = idle()
    validate(geometry, animation)
    folder = Path(__file__).resolve().parent
    for name, data in (("geo", {"format_version": "1.12.0", "minecraft:geometry": [geometry]}),
                       ("materials", MATERIALS), ("animation", animation)):
        (folder / f"escapement.{name}.json").write_text(json.dumps(data, indent=2) + "\n")
    print("Wrote escapement.geo.json, escapement.materials.json, escapement.animation.json")


if __name__ == "__main__":
    main()
