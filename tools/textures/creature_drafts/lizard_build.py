#!/usr/bin/env python3
"""Rebuild the lizard drafts from lizard_raw.png and lizard_model_prompt.txt.

Done: 8--45 mirrored whole-pixel boxes, sheet-sampled ramps and four variants,
three lizard clips and two detached-tail clips passing serialized-key FK checks.
Run: python3 lizard_build.py (Pillow required). Writes only the nine requested
JSON files. No painting, UV packing, installation, Gradle or git at this stage.

The rat example supplies reusable box/FK/interpolation primitives, unchanged.
The concept's stepped muzzle, pale throat, splayed toes, back spots and banded
three-link tail are reduced to this brief's 3x2x7 body and 8-pixel tail. A shared
geometry means the gecko's plump tail is also the other variants' tail: its root
is two pixels square, tapering in height and then width. Two interrupted dorsal
bands become contrasting spots by ramp swaps. Beard visibility and hat tint
are runtime hooks, not baked animation scales. All optional geometry is also
checked for ground clearance. Ramps are real source pixels, never interpolated.

Plan/checklist: (1) inspect sheet/example; (2) build shape/materials/variants;
(3) sample cyclic motion and bake contact; (4) reload JSON and validate all five
brief checks, including every optional-visibility combination and subframes.
Acceptance is draft structure and numerical motion only, not in-game rendering.
"""
from __future__ import annotations

import copy
import json
import math
import sys
from pathlib import Path

from PIL import Image

sys.dont_write_bytecode = True
from rat_build import box, corners, minimum, sampled_pose, world_shift

HERE = Path(__file__).resolve().parent
CONCEPT_PROMPT = "Use case: stylized-concept\nCreate ONE landscape PNG image, exactly 1536x1024 pixels.\nA concept sheet for a small Minecraft animal model, built only from axis-aligned boxes in vanilla Minecraft's own style (think of the vanilla fox, bee, frog and rabbit): crisp boxes, flat pixel-art texture at one texel per model pixel, few colours in clean clusters, lit from the top left, no smooth shapes, no gradients, no blur, nothing photoreal.\nShow the same green lizard at the same scale in four separate main views, standing on nothing: side view facing left (top left), front view (top right), three-quarter view from above and behind (bottom left), and one characteristic push-up pose (bottom right). Leave clear magenta space between views. Flat pure magenta #FF00FF background everywhere, also between legs; no text, labels, grid, ground or shadow.\nCreature: small original green lizard, flat low body 3 pixels wide, 2 pixels tall and 7 pixels long; splayed legs with long toes; wedge head represented by stepped boxes with a pale throat; long tapering 8-pixel tail represented by three progressively narrower box segments. Strong silhouette with a little more articulation and detail than vanilla; charming and true to the real animal, not cartoonish and not monstrous.\nAlso include two smaller extras in the clear space on this same sheet: a sandy tan bearded dragon with its spiky beard built out of tiny boxes, and a pale yellow leopard gecko with dark spots and plump banded tail, both using the same strict Minecraft box construction and pixel texture style. Include sandy brown with darker bands among these natural reptile colors. Limit each material to a small ramp of flat distinct shades so the colors can be sampled directly for game textures.\nNo props, no smooth geometry, no diagonally cut meshes, no outlines, no ambient shadow, no background texture, no lettering or watermark."
SHARED = {"ink", "bone", "horn", "fur_tint"}
REQUIRED = {
    "root": None, "body": "root", "head": "body",
    "only_beardie_beard": "head", "dye_hat": "head",
    **{f"leg_{kind}_{side}": "body" for kind in ("front", "hind") for side in ("l", "r")},
    "tail": "body", "tail_2": "tail", "tail_3": "tail_2",
}
DURATIONS = {"walk": 0.4, "sit": 3.0, "idle": 4.0}
TAIL_DURATIONS = {"flop": 0.3, "idle": 2.0}


def geometry():
    bones, materials = [], {}

    def bone(name, parent, pivot, ramp=None, cubes=()):
        b = {"name": name, "pivot": list(pivot)}
        if parent is not None:
            b["parent"] = parent
        if cubes:
            b["cubes"] = list(cubes)
            materials[name] = {"material": ramp or "lizard_coat"}
        bones.append(b)

    def pair(stem, parent, pivot, ramp, cubes):
        for side in ("l", "r"):
            p, cs = list(pivot), copy.deepcopy(cubes)
            if side == "r":
                p[0] = -p[0]
                for c in cs:
                    c["origin"][0] = -c["origin"][0] - c["size"][0]
            bone(f"{stem}_{side}", parent.format(s=side), p, ramp, cs)

    bone("root", None, [0, 0, 0])
    bone("body", "root", [0, 2, 2.5], cubes=[box([-1.5, 1, -3.5], [3, 2, 7])])
    bone("belly", "body", [0, 1.5, 0], "lizard_throat", [box([-1, 0.75, -2.5], [2, 1, 5])])
    bone("head", "body", [0, 2.5, -3.5], cubes=[
        box([-1.5, 2, -5.5], [3, 2, 2]), box([-1.5, 2, -6.5], [3, 1, 1])])
    bone("throat", "head", [0, 2, -4.5], "lizard_throat", [box([-1, 1.5, -6], [2, 1, 2])])
    pair("eye", "head", [1.5, 3, -4.5], "ink", [box([1.5, 3, -5], [1, 1, 1])])
    # Partly embedded whole-pixel boxes leave small proud patches, not floating
    # paper decals or coplanar surfaces. Two paired rows read as broken bands.
    pair("back_marks", "body", [1, 3, 0], "lizard_marks", [
        box([0.5, 2.25, -2], [1, 1, 1]), box([0.5, 2.25, 1], [1, 1, 1])])
    pair("cheek_marks", "head", [1.5, 2.5, -4], "lizard_marks", [box([0.75, 2.25, -4.5], [1, 1, 1])])
    for kind, z in (("front", -2.5), ("hind", 2.5)):
        pair(f"leg_{kind}", "body", [1, 2, z], "lizard_coat", [box([1, 0.5, z - 0.5], [2, 2, 1])])
        pair(f"foot_{kind}", f"leg_{kind}_{{s}}", [2.5, 0.75, z], "lizard_coat", [
            box([2, 0, z - 0.5], [1, 1, 2]),
            box([1.5, 0, z - 2.5], [1, 1, 2]),
            box([2.5, 0, z - 2], [1, 1, 2]),
            box([3.5, 0, z - 1.5], [1, 1, 2])])
    bone("tail", "body", [0, 1.75, 3.5], "lizard_tail_base", [box([-1, 0.75, 3.5], [2, 2, 3])])
    bone("tail_2", "tail", [0, 1.25, 6.5], "lizard_tail_band", [box([-1, 0.75, 6.5], [2, 1, 3])])
    bone("tail_3", "tail_2", [0, 1.25, 9.5], "lizard_tail_base", [box([-0.5, 0.75, 9.5], [1, 1, 2])])
    # Central chin spike, two cheek pairs and one lateral head-spine pair.
    beard = [box([-0.5, 0.75, -5.75], [1, 1, 1])]
    for x, y, z in ((0.75, 1, -5.25), (1.5, 1.5, -4.5), (1.5, 2.5, -3.75)):
        beard.extend([box([x, y, z], [1, 1, 1]), box([-x - 1, y, z], [1, 1, 1])])
    bone("only_beardie_beard", "head", [0, 2, -4.5], "lizard_beard", beard)
    bone("dye_hat", "head", [0, 4, -4.5], "fur_tint", [
        box([-2, 4, -6], [4, 1, 3]), box([-1, 5, -5.5], [2, 2, 2])])
    return wrap("lizard", bones), materials


def wrap(name, bones):
    desc = {"identifier": f"geometry.exile_core.{name}", "texture_width": 64,
            "texture_height": 64, "visible_bounds_width": 2,
            "visible_bounds_height": 1.5, "visible_bounds_offset": [0, 0.5, 0]}
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": desc, "bones": bones}]}


def dropped_tail(geo, materials):
    root = {"name": "root", "pivot": [0, 0, 0]}
    bones, mats = [root], {}
    # Identical tail dimensions, shifted so its underside is Y=0 and base Z=0.
    for i, old in enumerate(("tail", "tail_2", "tail_3"), 1):
        b = copy.deepcopy(next(b for b in geo["minecraft:geometry"][0]["bones"] if b["name"] == old))
        b["name"], b["parent"] = f"tail_{i}", "root" if i == 1 else f"tail_{i-1}"
        for p in [b["pivot"], *(c["origin"] for c in b["cubes"])]:
            p[1] -= 0.75
            p[2] -= 3.5
        mats[b["name"]] = copy.deepcopy(materials[old])
        bones.append(b)
    return wrap("lizard_tail", bones), mats


def ramps_from_sheet():
    im = Image.open(HERE / "lizard_raw.png").convert("RGB")
    assert im.size == (1536, 1024)
    # Restrict each desired colour to the animal and material's own region.
    # Nearest is a real pixel, never an averaged/quantized invented colour.
    green = (60, 70, 1475, 735)
    tan = (90, 795, 710, 990)
    gecko = (845, 803, 1450, 982)
    throat = (85, 174, 272, 228)
    pink = (1230, 835, 1440, 940)
    specs = {
        "lizard_coat": (green, ["344b18", "607b23", "8eaa37", "b4c955"]),
        "lizard_throat": (throat, ["a28b67", "c9b087", "e0c89b", "eddbb0"]),
        "lizard_marks": (green, ["3b4919", "4e641e", "627822"]),
        "lizard_tail_band": (green, ["344b18", "4e641e", "627822"]),
        "lizard_tail_base": (green, ["344b18", "607b23", "8eaa37", "b4c955"]),
        "lizard_brown_coat": (tan, ["8d5d2c", "b88c45", "dfbd81", "f0c976"]),
        "lizard_brown_marks": (tan, ["58371f", "7d4b24", "99632e"]),
        "lizard_tan_throat": (tan, ["a98d65", "d8b989", "ecd19c"]),
        "lizard_beard": (tan, ["a5804e", "d8b989", "efd9a4"]),
        "lizard_beardie_coat": (tan, ["b88c45", "cd9f52", "dfbd81", "f0c976"]),
        "lizard_gecko_coat": (gecko, ["c2963b", "ecbc51", "fcd46f", "ffe49d"]),
        "lizard_gecko_spots": (gecko, ["33281b", "50402a", "705a38"]),
        "lizard_gecko_throat": (gecko, ["c99e7e", "edb89c", "ffdbb6"]),
        "lizard_gecko_tail": (pink, ["b48d75", "d4ab90", "f0b99e"]),
    }
    ramps = {}
    for name, (rect, targets) in specs.items():
        pixels = set(im.crop(rect).getdata())
        pixels = [p for p in pixels if not (p[0] > 180 and p[1] < 80 and p[2] > 180)]
        chosen = set()
        for target in targets:
            rgb = tuple(int(target[i:i+2], 16) for i in (0, 2, 4))
            chosen.add(min(pixels, key=lambda p: (sum((a-b)**2 for a, b in zip(p, rgb)), p)))
        chosen = sorted(chosen, key=lambda p: (sum(a*b for a, b in zip(p, (0.2126, 0.7152, 0.0722))), p))
        assert 3 <= len(chosen) <= 7
        ramps[name] = ["%02x%02x%02x" % p for p in chosen]
    return ramps


def variants():
    return {
        "green": {"swap": {}},
        "brown": {"swap": {"lizard_coat": "lizard_brown_coat", "lizard_throat": "lizard_tan_throat",
                            "lizard_marks": "lizard_brown_marks", "lizard_tail_band": "lizard_brown_marks",
                            "lizard_tail_base": "lizard_brown_coat"}},
        "beardie": {"swap": {"lizard_coat": "lizard_beardie_coat", "lizard_throat": "lizard_tan_throat",
                              "lizard_marks": "lizard_brown_coat", "lizard_tail_band": "lizard_brown_coat",
                              "lizard_tail_base": "lizard_beardie_coat"}},
        "leopard_gecko": {"swap": {"lizard_coat": "lizard_gecko_coat", "lizard_throat": "lizard_gecko_throat",
                                   "lizard_marks": "lizard_gecko_spots", "lizard_tail_band": "lizard_gecko_spots",
                                   "lizard_tail_base": "lizard_gecko_tail"}},
    }


def pulse(u, start, width):
    t = (u-start)/width
    return math.sin(math.pi*t)**2 if 0 <= t <= 1 else 0.0


def authored_pose(clip, u, bones, detached=False):
    p, phase = {}, 2*math.pi*u

    def turn(name, x=0, y=0, z=0):
        p.setdefault(name, {})["rotation"] = [x, y, z]

    def move(name, x=0, y=0, z=0):
        p.setdefault(name, {})["position"] = [x, y, z]

    if detached:
        envelope = 1 if clip == "flop" else pulse(u, 0.16, 0.18) + 0.5*pulse(u, 0.68, 0.15)
        for i in range(1, 4):
            turn(f"tail_{i}", y=(16 if clip == "flop" else 5)*envelope*math.sin(phase - (i-1)*0.8))
    elif clip == "walk":
        turn("body", y=4*math.sin(phase))
        turn("head", y=-2*math.sin(phase))
        for kind, diagonal in (("front", 1), ("hind", -1)):
            for side, sign in (("l", 1), ("r", -1)):
                s = math.sin(phase)*diagonal*sign
                turn(f"leg_{kind}_{side}", y=18*s)
                move(f"foot_{kind}_{side}", y=0.38*max(0, s)**2)
        for i, name in enumerate(("tail", "tail_2", "tail_3")):
            turn(name, y=8*math.sin(phase-0.9*(i+1)))
    elif clip == "sit":
        # A shallow push-up raises the forebody 0.5--0.85 px. Upper limbs
        # already overlap the low hands, allowing them to straighten visibly.
        press = pulse(u, 0.32, 0.26) + 0.65*pulse(u, 0.74, 0.16)
        angle = -5 - 3*press
        turn("body", x=angle)
        turn("head", x=-2 - 1.5*press)
        for kind in ("front", "hind"):
            for side in ("l", "r"):
                leg, foot = f"leg_{kind}_{side}", f"foot_{kind}_{side}"
                turn(leg, x=-angle)
                # Preserve the paw's floor contact without rotating its toes
                # through the floor; the upper box remains joined to it.
                world_shift(bones, p, foot, [0, -minimum(bones, p, {foot}), 0])
        turn("tail", x=-angle)
        turn("tail_2", y=2*math.sin(phase))
    elif clip == "idle":
        move("throat", y=-0.07*(1-math.cos(phase*2)))
        turn("head", z=2*pulse(u, 0.4, 0.22))
        turn("tail_3", y=2*math.sin(phase))
    else:
        raise ValueError(clip)
    # Ground from the stance rather than from the optional beard/hat or tail.
    # Horizontal yaw in the gait keeps the planted diagonal exactly on Y=0.
    stance = {b["name"] for b in bones if b["name"].startswith("foot_")} if not detached else None
    move("root", y=-minimum(bones, p, stance))
    return p


def animations(bones, detached=False):
    clips = TAIL_DURATIONS if detached else DURATIONS
    prefix = "lizard_tail" if detached else "lizard"
    result = {}
    for clip, duration in clips.items():
        count = round(duration*100)
        frames = [authored_pose(clip, i/count, bones, detached) for i in range(count)]
        frames.append(copy.deepcopy(frames[0]))
        tracks = {}
        for name in sorted({n for frame in frames for n in frame}):
            for channel in ("rotation", "position"):
                values = [frame.get(name, {}).get(channel, [0, 0, 0]) for frame in frames]
                if any(abs(v) > 1e-9 for value in values for v in value):
                    tracks.setdefault(name, {})[channel] = {
                        f"{i/100:.2f}": [round(v, 7) for v in value] for i, value in enumerate(values)}
        result[f"animation.{prefix}.{clip}"] = {"loop": True, "animation_length": duration, "bones": tracks}
    return {"format_version": "1.8.0", "animations": result}


def validate_shape(geo, materials, ramps, detached=False):
    bones = geo["minecraft:geometry"][0]["bones"]
    by_name = {b["name"]: b for b in bones}
    assert len(by_name) == len(bones)
    expected = {"root": None, "tail_1": "root", "tail_2": "tail_1", "tail_3": "tail_2"} if detached else REQUIRED
    print("Required bones (parent, pivot):")
    for name, parent in expected.items():
        assert by_name[name].get("parent") == parent
        print(f"  {name}: {parent}, {by_name[name]['pivot']}")
    count, area, points, seen = 0, 0, [], set()
    for b in bones:
        name = b["name"]
        assert set(b) <= {"name", "parent", "pivot", "cubes"}
        assert b.get("parent") is None or b["parent"] in seen
        seen.add(name)
        assert len(b["pivot"]) == 3 and all(math.isfinite(v) for v in b["pivot"])
        if b.get("cubes"):
            assert materials[name]["material"] in ramps.keys() | SHARED
            assert set(materials[name]) == {"material"}  # no unrequested glow
        for c in b.get("cubes", []):
            assert set(c) == {"origin", "size", "uv"} and c["uv"] == [0, 0]
            assert len(c["size"]) == len(c["origin"]) == 3
            assert all(type(v) is int and v > 0 for v in c["size"])
            assert all(math.isfinite(v) for v in c["origin"])
            w, h, d = c["size"]
            count += 1
            area += 2*w*d + 2*h*(w+d)
            points.extend(corners(c))
        if name.endswith("_r"):
            twin = by_name[name[:-1]+"l"]
            assert b["pivot"] == [-twin["pivot"][0], *twin["pivot"][1:]]
            assert b["parent"] == twin["parent"].replace("_l", "_r")
            cs = copy.deepcopy(twin.get("cubes", []))
            for c in cs:
                c["origin"][0] = -c["origin"][0]-c["size"][0]
            assert cs == b.get("cubes", [])
            assert materials[name] == materials[twin["name"]]
    assert count == 3 if detached else 8 <= count <= 45
    assert area <= 64*64
    extents = [(min(p[i] for p in points), max(p[i] for p in points)) for i in range(3)]
    assert extents[1][0] == 0
    if not detached:
        assert by_name["body"]["cubes"][0]["size"] == [3, 2, 7]
        assert sum(by_name[n]["cubes"][0]["size"][2] for n in ("tail", "tail_2", "tail_3")) == 8
        for name in by_name:
            if name.startswith("foot_"):
                assert min(c["origin"][1] for c in by_name[name]["cubes"]) == 0
    print(f"PASS symmetry, integer sizes, materials: {count} cubes, sheet total {area} texels")
    print(f"PASS rest extents X/Y/Z: {extents}")
    return bones


def validate_animation(anim, bones, detached=False):
    assert anim["format_version"] == "1.8.0"
    durations = TAIL_DURATIONS if detached else DURATIONS
    prefix = "lizard_tail" if detached else "lizard"
    assert set(anim["animations"]) == {f"animation.{prefix}.{c}" for c in durations}
    names = {b["name"] for b in bones}
    for full_name, clip in anim["animations"].items():
        name = full_name.rsplit(".", 1)[-1]
        duration = durations[name]
        assert clip["loop"] is True and clip["animation_length"] == duration
        for bone, channels in clip["bones"].items():
            assert bone in names
            for channel, keys in channels.items():
                assert channel in {"rotation", "position"}
                times = sorted(map(float, keys))
                assert times[0] == 0 and times[-1] == duration
                assert all(0 < b-a <= 0.050001 for a, b in zip(times, times[1:]))
                assert keys["0.00"] == keys[f"{duration:.2f}"]
                assert all(len(v) == 3 and all(math.isfinite(x) for x in v) for v in keys.values())
        lows = []
        # 0.05 s required samples are a subset of this 0.005 s subframe sweep.
        for i in range(round(duration*200)+1):
            t = i/200
            p = sampled_pose(clip, t)
            low = minimum(bones, p)
            lows.append(low)
            assert -0.5 <= low <= 0.5, (full_name, t, low)
            if not detached:
                # Optional hidden bones must never be used as false feet.
                for beard in (False, True):
                    for hat in (False, True):
                        visible = {n for n in names if (beard or n != "only_beardie_beard") and (hat or n != "dye_hat")}
                        assert -0.5 <= minimum(bones, p, visible) <= 0.5
                for side in ("l", "r"):
                    if name == "sit":
                        for kind in ("front", "hind"):
                            assert abs(minimum(bones, p, {f"foot_{kind}_{side}"})) < 0.001
        print(f"PASS {full_name}: lowest Y {min(lows):+.5f} .. {max(lows):+.5f}; {len(lows)} FK samples, closed loop")


def validate_palette(ramps, variants_data):
    pixels = set(Image.open(HERE / "lizard_raw.png").convert("RGB").getdata())
    for name, shades in ramps.items():
        assert name.startswith("lizard_") and 3 <= len(shades) <= 7
        rgb = [tuple(int(s[i:i+2], 16) for i in (0, 2, 4)) for s in shades]
        assert all(len(s) == 6 and s == s.lower() for s in shades)
        assert all(c in pixels for c in rgb)
        luminance = [sum(a*b for a, b in zip(c, (0.2126, 0.7152, 0.0722))) for c in rgb]
        assert luminance == sorted(luminance) and len(set(shades)) == len(shades)
    assert list(variants_data) == ["green", "brown", "beardie", "leopard_gecko"]
    assert variants_data["green"] == {"swap": {}}
    for variant in variants_data.values():
        assert set(variant) == {"swap"}
        for source, dest in variant["swap"].items():
            assert source in ramps.keys() | SHARED and dest in ramps.keys() | SHARED
    print(f"PASS {len(ramps)} ramps: all shades sampled from concept pixels, darkest first; all four variant swaps valid")


def main():
    geo, mats = geometry()
    tail_geo, tail_mats = dropped_tail(geo, mats)
    bones = geo["minecraft:geometry"][0]["bones"]
    tail_bones = tail_geo["minecraft:geometry"][0]["bones"]
    outputs = {
        "lizard.geo.json": geo, "lizard.materials.json": mats,
        "lizard.ramps.json": ramps_from_sheet(), "lizard.variants.json": variants(),
        "lizard.animation.json": animations(bones),
        "lizard_tail.geo.json": tail_geo, "lizard_tail.materials.json": tail_mats,
        "lizard_tail.variants.json": variants(), "lizard_tail.animation.json": animations(tail_bones, True),
    }
    for name, value in outputs.items():
        (HERE/name).write_text(json.dumps(value, indent=2)+"\n", encoding="utf-8")
    saved = {name: json.loads((HERE/name).read_text()) for name in outputs}
    ramps, swaps = saved["lizard.ramps.json"], saved["lizard.variants.json"]
    validate_palette(ramps, swaps)
    assert saved["lizard_tail.variants.json"] == swaps
    for prefix, detached in (("lizard", False), ("lizard_tail", True)):
        g, m, a = (saved[f"{prefix}.{kind}.json"] for kind in ("geo", "materials", "animation"))
        assert g["format_version"] == "1.12.0"
        assert g["minecraft:geometry"][0]["description"] == wrap(prefix, [])["minecraft:geometry"][0]["description"]
        bs = validate_shape(g, m, ramps, detached)
        validate_animation(a, bs, detached)
    for i, old in enumerate(("tail", "tail_2", "tail_3"), 1):
        original = copy.deepcopy(next(b for b in bones if b["name"] == old)["cubes"])
        for c in original:
            c["origin"][1] -= 0.75
            c["origin"][2] -= 3.5
        assert original == tail_bones[i]["cubes"]
    print("PASS all five brief checks; nine JSON files reloaded. Draft only; not painted, installed or game-tested.")


if __name__ == "__main__":
    main()
