#!/usr/bin/env python3
"""Writes the werewolf's beast-shape remodel (#2837): geo, animations and skin under Exile Core's remodel/ folders.

The model is drawn at beast scale (about 1.6x a wolf: it stands ~26 px at the shoulder) and is played by
forms/client/BeastLook through the remodel pipeline (clips: howl, run, walk, idle). Not a ChatGPT draft: the cubes are
laid out here and the fur is painted per face with the same box-UV the pipeline reads, so a hand-drawn skin can later
replace ``werewolf_grey.png`` without touching the geo.  Run: ``python3 tools/textures/werewolf_build.py``.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core"
SIZE = 128

# (bone, parent, pivot, [(name, origin, size)])
BONES = [
    ("root", None, (0, 0, 0), []),
    ("body", "root", (0, 18, 6), [("body", (-5, 13, -2), (10, 10, 14))]),
    ("chest", "body", (0, 18, -2), [("chest", (-6, 13, -12), (12, 12, 10)), ("mane", (-3, 25, -12), (6, 2, 14))]),
    ("head", "chest", (0, 21, -12), [("skull", (-4.5, 17, -20), (9, 8, 8)), ("snout", (-2.5, 17, -26), (5, 4, 6)),
                                      ("nose", (-1.5, 20, -27), (3, 1, 1))]),
    ("jaw", "head", (0, 18, -20), [("jaw", (-2, 15, -25), (4, 2, 5)), ("fangs", (-2, 17, -25), (4, 1, 1))]),
    ("ear_l", "head", (3.5, 25, -16), [("ear_l", (2.5, 25, -17), (2, 4, 1.5))]),
    ("ear_r", "head", (-3.5, 25, -16), [("ear_r", (-4.5, 25, -17), (2, 4, 1.5))]),
    ("tail", "body", (0, 20, 12), [("tail", (-1.5, 11, 12), (3, 10, 3))]),
    ("leg_fl", "body", (4, 14, -8), [("leg_fl", (2, 2, -10), (4, 12, 4)), ("claw_fl", (2, 0, -11), (4, 2, 1))]),
    ("leg_fr", "body", (-4, 14, -8), [("leg_fr", (-6, 2, -10), (4, 12, 4)), ("claw_fr", (-6, 0, -11), (4, 2, 1))]),
    ("leg_bl", "body", (4, 14, 9), [("leg_bl", (2, 2, 7), (4, 12, 5)), ("claw_bl", (2, 0, 6), (4, 2, 1))]),
    ("leg_br", "body", (-4, 14, 9), [("leg_br", (-6, 2, 7), (4, 12, 5)), ("claw_br", (-6, 0, 6), (4, 2, 1))]),
]


def pack():
    """Shelf-pack every cube's box-UV footprint into the atlas: {cube: (u, v)}."""
    boxes = [(n, s) for _, _, _, cs in BONES for n, _, s in cs]
    pos, x, y, row = {}, 0, 0, 0
    for name, (w, h, d) in sorted(boxes, key=lambda b: -(b[1][1] + b[1][2])):
        fw, fh = math.ceil(2 * (w + d)), math.ceil(d + h)
        if x + fw > SIZE:
            x, y, row = 0, y + row, 0
        pos[name] = (x, y)
        x, row = x + fw, max(row, fh)
    assert y + row <= SIZE
    return pos


def geo(uv):
    bones = []
    for name, parent, pivot, cubes in BONES:
        b = {"name": name, "pivot": list(pivot)}
        if parent:
            b["parent"] = parent
        if cubes:
            b["cubes"] = [{"origin": list(o), "size": list(s), "uv": list(uv[n])} for n, o, s in cubes]
        bones.append(b)
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.exile_core.werewolf", "texture_width": SIZE, "texture_height": SIZE,
        "visible_bounds_width": 4, "visible_bounds_height": 3, "visible_bounds_offset": [0, 1, 0]}, "bones": bones}]}


def faces(u, v, w, h, d):
    """Box-UV rectangles (x, y, w, h) of a cube's faces."""
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "east": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}


def texture(uv):
    rng = random.Random(2837)
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    px = img.load()
    fur, belly, dark = (86, 84, 92), (128, 122, 118), (38, 34, 40)
    for _, _, _, cubes in BONES:
        for name, _, (w, h, d) in cubes:
            u, v = (int(c) for c in uv[name])
            for face, (x, y, fw, fh) in faces(u, v, w, h, d).items():
                for i in range(math.ceil(fw)):
                    for j in range(math.ceil(fh)):
                        base = belly if face == "bottom" or (name in ("body", "chest") and j > fh * 0.7) else fur
                        if name.startswith("claw") or name == "nose":
                            base = dark
                        if name == "fangs":
                            base = (232, 228, 214)
                        if name.startswith("leg") and j > fh - 3:
                            base = dark            # dark paws
                        shade = rng.randint(-14, 10) + (8 if (i + j * 3) % 7 == 0 else 0)  # fur streaks
                        px[int(x) + i, int(y) + j] = tuple(max(0, min(255, c + shade)) for c in base) + (255,)
    # eyes: red, slanted, on the skull's front face (north)
    u, v = (int(c) for c in uv["skull"])
    fx, fy, fw, fh = faces(u, v, 9, 8, 8)["north"]
    for ex in (1, 6):
        px[fx + ex, fy + 3] = (255, 60, 30, 255)
        px[fx + ex + 1, fy + 3] = (255, 150, 40, 255)
        px[fx + ex, fy + 2] = (30, 20, 20, 255)
    return img


def key(t, v):
    return {f"{t:g}": v}


def track(frames):
    out = {}
    for t, v in frames:
        out.update(key(t, v))
    return out


def clip(length, bones, loop=True):
    return {"loop": loop, "animation_length": length, "bones": bones}


def sway(length, fn, steps=8):
    return track([(length * i / steps, fn(2 * math.pi * i / steps)) for i in range(steps + 1)])


def gait(length, amp):
    """Legs swing in diagonal pairs, the body bobbing twice a stride."""
    def leg(phase):
        return {"rotation": sway(length, lambda a: [amp * math.sin(a + phase), 0, 0])}
    return {"leg_fl": leg(0), "leg_br": leg(0), "leg_fr": leg(math.pi), "leg_bl": leg(math.pi),
            "body": {"position": sway(length, lambda a: [0, 0.4 * math.cos(2 * a), 0])},
            "tail": {"rotation": sway(length, lambda a: [-10 + 6 * math.sin(2 * a), 8 * math.sin(a), 0])}}


def animations():
    idle = {"chest": {"position": sway(3, lambda a: [0, 0.25 * math.sin(a), 0])},
            "head": {"rotation": sway(3, lambda a: [2 * math.sin(a), 4 * math.sin(a / 2 + 1), 0])},
            "tail": {"rotation": sway(3, lambda a: [-14, 6 * math.sin(a), 0])},
            "ear_l": {"rotation": track([(0, [0, 0, 0]), (1.4, [0, 0, 0]), (1.5, [0, 0, 14]), (1.7, [0, 0, 0]), (3, [0, 0, 0])])}}
    howl = {"chest": {"rotation": track([(0, [0, 0, 0]), (0.5, [-14, 0, 0]), (2.5, [-14, 0, 0]), (3, [0, 0, 0])])},
            "head": {"rotation": track([(0, [0, 0, 0]), (0.5, [-62, 0, 0]), (2.5, [-62, 0, 0]), (3, [0, 0, 0])])},
            "jaw": {"rotation": track([(0, [0, 0, 0]), (0.6, [38, 0, 0]), (2.4, [34, 0, 0]), (3, [0, 0, 0])])},
            "leg_fl": {"rotation": track([(0, [0, 0, 0]), (0.5, [10, 0, 0]), (2.5, [10, 0, 0]), (3, [0, 0, 0])])},
            "leg_fr": {"rotation": track([(0, [0, 0, 0]), (0.5, [10, 0, 0]), (2.5, [10, 0, 0]), (3, [0, 0, 0])])},
            "tail": {"rotation": sway(3, lambda a: [-30, 0, 0])}}
    return {"format_version": "1.8.0", "animations": {
        "animation.werewolf.idle": clip(3, idle), "animation.werewolf.walk": clip(1, gait(1, 32)),
        "animation.werewolf.run": clip(0.6, gait(0.6, 52)), "animation.werewolf.howl": clip(3, howl)}}


def main():
    uv = pack()
    out = ROOT
    (out / "geo/entity/remodel/werewolf.geo.json").write_text(json.dumps(geo(uv), indent=1))
    (out / "animations/entity/remodel/werewolf.animation.json").write_text(json.dumps(animations(), indent=1))
    texture(uv).save(out / "textures/entity/remodel/werewolf_grey.png")
    print("werewolf: geo, animations, skin written")


if __name__ == "__main__":
    main()
