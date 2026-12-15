#!/usr/bin/env python3
"""Stand-in models, clips and skins for the wild fauna (#2487): wall skinks, rootlings, thornbacks, stonewasps, ash kites.

    python3 tools/textures/wild_fauna.py [--check]

The five families of docs/progression/balance/roster.json that Exile Frontier's ``wilds`` package builds (14 forms)
have no drawn models yet. Until they do, this writes stand-ins by rule, the way the Moon fauna's are (#2654): one box
model a family (``geo/entity/<family>.geo.json``, box UVs packed on a 64 px sheet), its clips
(``animations/entity/<family>.animation.json``: idle, walk, and each form's tell and act, named as ``WildBeast`` plays
them), and one skin a form (``textures/entity/<form>.png``: the form's ground colour with a darker band every fourth
row, and its field marks from the roster on the cubes that carry them), with an empty ``_cracks`` map and a
``_glowmask`` (empty, but for a part that glows: the Gloom Skink's throat). Every zone ``WildParts`` breaks has a bone
of its name and a ``<zone>_stump`` that shows once it is broken (``BossWear``).

These are placeholders, not art: the five family models and 14 skins are owed (see the issue). ``--check`` writes
nothing and exits 1 when a file on disk differs.
"""
from __future__ import annotations

import io
import json
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "..", "mods", "exile-frontier", "src", "main", "resources", "assets", "exile_frontier")
SHEET = 64


def box(tag: str, origin: list[float], size: list[float]) -> dict:
    return {"tag": tag, "origin": origin, "size": size}


# family: (visible bounds [width, height], bones). A bone: (name, parent, pivot, cubes). z is negative ahead, as the
# Moon fauna's models have it; 16 units a block.
MODELS: dict[str, tuple[list[float], list[tuple]]] = {
    "wall_skink": ([2.5, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 4, 0], [box("body", [-3, 2, -7], [6, 4, 14])]),
        ("head", "body", [0, 4, -7], [box("head", [-3, 2, -12], [6, 4, 5])]),
        ("throat", "head", [0, 2, -9], [box("throat", [-2, 1, -11], [4, 1, 4])]),
        ("tail", "body", [0, 4, 7], [box("tail", [-1.5, 2.5, 7], [3, 3, 9])]),
        ("legs", "body", [0, 3, 0], [box("legs", [-7, 0, -6], [4, 3, 2]), box("legs", [3, 0, -6], [4, 3, 2]),
                                     box("legs", [-7, 0, 4], [4, 3, 2]), box("legs", [3, 0, 4], [4, 3, 2])]),
        ("legs_stump", "body", [0, 3, 0], [box("stump", [-4, 2, -6], [1, 1, 2]), box("stump", [3, 2, 4], [1, 1, 2])]),
    ]),
    "rootling": ([1.5, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 5, 0], [box("body", [-4, 2, -4], [8, 7, 8])]),
        ("head", "body", [0, 7, -4], [box("head", [-3, 4, -8], [6, 5, 4])]),
        ("snout", "head", [0, 5, -8], [box("snout", [-1, 4, -10], [2, 2, 2])]),
        ("claws", "body", [0, 3, -3], [box("claws", [-7, 0, -6], [3, 3, 5]), box("claws", [4, 0, -6], [3, 3, 5])]),
        ("claws_stump", "body", [0, 3, -3], [box("stump", [-5, 1, -4], [1, 2, 2]), box("stump", [4, 1, -4], [1, 2, 2])]),
        ("feet", "body", [0, 2, 3], [box("feet", [-4, 0, 1], [3, 2, 4]), box("feet", [1, 0, 1], [3, 2, 4])]),
        ("shoulders", "body", [0, 9, 0], [box("shoulders", [-5, 9, -4], [10, 1, 7])]),
    ]),
    "thornback": ([2, 2], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 7, 0], [box("body", [-5, 3, -7], [10, 8, 14])]),
        ("head", "body", [0, 6, -7], [box("head", [-3, 3, -12], [6, 5, 5])]),
        ("quills", "body", [0, 11, 0], [box("quills", [-4, 11, -6], [1, 5, 12]), box("quills", [-1, 11, -6], [2, 6, 12]),
                                        box("quills", [3, 11, -6], [1, 5, 12])]),
        ("quills_stump", "body", [0, 11, 0], [box("stump", [-4, 11, -5], [8, 1, 10])]),
        ("leg_fl", "body", [-3, 3, -5], [box("leg", [-5, 0, -6], [3, 3, 3])]),
        ("leg_fr", "body", [3, 3, -5], [box("leg", [2, 0, -6], [3, 3, 3])]),
        ("leg_bl", "body", [-3, 3, 5], [box("leg", [-5, 0, 3], [3, 3, 3])]),
        ("leg_br", "body", [3, 3, 5], [box("leg", [2, 0, 3], [3, 3, 3])]),
    ]),
    "stonewasp": ([2.5, 2], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 6, 0], [box("body", [-4, 3, -5], [8, 6, 9])]),
        ("abdomen", "body", [0, 6, 4], [box("abdomen", [-3, 2, 4], [6, 6, 9])]),
        ("head", "body", [0, 6, -5], [box("head", [-3, 3, -9], [6, 5, 4])]),
        ("plate", "head", [0, 6, -9], [box("plate", [-8, 1, -11], [16, 9, 2])]),
        ("plate_stump", "head", [0, 6, -9], [box("stump", [-4, 3, -10], [8, 5, 1])]),
        ("legs", "body", [0, 3, 0], [box("legs", [-8, 0, -4], [4, 3, 1]), box("legs", [4, 0, -4], [4, 3, 1]),
                                     box("legs", [-8, 0, -1], [4, 3, 1]), box("legs", [4, 0, -1], [4, 3, 1]),
                                     box("legs", [-8, 0, 2], [4, 3, 1]), box("legs", [4, 0, 2], [4, 3, 1])]),
    ]),
    "ash_kite": ([4, 2], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 8, 0], [box("body", [-3, 5, -5], [6, 6, 10])]),
        ("head", "body", [0, 10, -5], [box("head", [-2, 8, -9], [4, 4, 4])]),
        ("beak", "head", [0, 9, -9], [box("beak", [-1, 8, -12], [2, 2, 3])]),
        ("ruff", "body", [0, 10, -5], [box("ruff", [-3.5, 7, -6], [7, 5, 1])]),
        ("wings", "body", [0, 10, 0], [box("wings", [-19, 9, -4], [16, 1, 9]), box("wings", [3, 9, -4], [16, 1, 9])]),
        ("wings_stump", "body", [0, 10, 0], [box("stump", [-6, 9, -2], [3, 1, 4]), box("stump", [3, 9, -2], [3, 1, 4])]),
        ("tail", "body", [0, 8, 5], [box("tail", [-3, 8, 5], [6, 1, 7])]),
        ("feet", "body", [0, 5, 1], [box("feet", [-3, 2, 0], [2, 3, 2]), box("feet", [1, 2, 0], [2, 3, 2])]),
    ]),
}


def key(*frames: tuple[float, list[float]]) -> dict:
    return {f"{t:g}": v for t, v in frames}


def loop(length: float, bones: dict) -> dict:
    return {"animation_length": length, "bones": bones, "loop": True}


def once(length: float, bones: dict) -> dict:
    return {"animation_length": length, "bones": bones}


def swing(channel: str, axis: int, amount: float, length: float) -> dict:
    a, b = [0, 0, 0], [0, 0, 0]
    a[axis], b[axis] = amount, -amount
    return {channel: key((0, a), (length / 2, b), (length, a))}


# family: its clips. Each form's tell and act are the clips its class names (wilds/*Entity.java).
CLIPS: dict[str, dict[str, dict]] = {
    "wall_skink": {
        "idle": loop(2.0, {"tail": swing("rotation", 1, 6, 2.0)}),
        "walk": loop(0.4, {"legs": swing("rotation", 1, 10, 0.4), "tail": swing("rotation", 1, 12, 0.4)}),
        # Wall Skink: it hisses on the wall, then lets go.
        "hiss": once(0.5, {"head": {"rotation": key((0, [0, 0, 0]), (0.2, [-20, 0, 0]), (0.5, [-20, 0, 0]))}}),
        "drop": once(0.6, {"legs": {"rotation": key((0, [0, 0, 25]), (0.6, [0, 0, 0]))}}),
        # Canyon Leaper: braces low against the rock, then springs.
        "brace": once(1.0, {"body": {"position": key((0, [0, 0, 0]), (0.4, [0, -1.5, 2]), (1.0, [0, -1.5, 2]))},
                            "tail": {"rotation": key((0, [0, 0, 0]), (1.0, [25, 0, 0]))}}),
        "spring": once(1.0, {"legs": {"rotation": key((0, [-35, 0, 0]), (1.0, [0, 0, 0]))}}),
        # Gloom Skink: anchors and swells its throat, then whips the tongue out.
        "anchor": once(1.25, {"throat": {"scale": key((0, [1, 1, 1]), (0.6, [1.6, 2.4, 1.6]), (1.25, [1.8, 3, 1.8]))}}),
        "snare": once(0.75, {"head": {"rotation": key((0, [-15, 0, 0]), (0.2, [10, 0, 0]), (0.75, [0, 0, 0]))},
                             "throat": {"scale": key((0, [1.8, 3, 1.8]), (0.3, [1, 1, 1]))}}),
    },
    "rootling": {
        "idle": loop(2.0, {"head": swing("rotation", 1, 8, 2.0)}),
        "walk": loop(0.4, {"feet": swing("rotation", 0, 14, 0.4), "claws": swing("rotation", 0, -10, 0.4)}),
        # Rootling: chitters, head up, then rushes with the band.
        "chitter": once(0.75, {"head": {"rotation": key((0, [0, 0, 0]), (0.15, [-18, 0, 0]), (0.3, [-8, 0, 0]),
                                                            (0.45, [-18, 0, 0]), (0.75, [-18, 0, 0]))}}),
        "rush": once(0.5, {"body": {"rotation": key((0, [12, 0, 0]), (0.5, [0, 0, 0]))}}),
        # Mender: stops and bends to its bandmate, then licks.
        "tend": once(0.75, {"body": {"rotation": key((0, [0, 0, 0]), (0.4, [20, 0, 0]), (0.75, [20, 0, 0]))}}),
        "mend": once(0.5, {"head": {"rotation": key((0, [20, 0, 0]), (0.25, [32, 0, 0]), (0.5, [20, 0, 0]))}}),
        # Stump Brute: digs its claws in, then heaves.
        "dig": once(1.25, {"claws": {"position": key((0, [0, 0, 0]), (0.5, [0, -1.5, 0]), (1.25, [0, -1.5, 0]))},
                           "body": {"rotation": key((0, [0, 0, 0]), (0.5, [18, 0, 0]), (1.25, [18, 0, 0]))}}),
        "heave": once(0.75, {"body": {"rotation": key((0, [18, 0, 0]), (0.25, [-25, 0, 0]), (0.75, [0, 0, 0]))},
                             "claws": {"rotation": key((0, [0, 0, 0]), (0.25, [-70, 0, 0]), (0.75, [0, 0, 0]))}}),
    },
    "thornback": {
        "idle": loop(2.0, {"head": swing("rotation", 0, 5, 2.0)}),
        "walk": loop(0.6, {"leg_fl": swing("rotation", 0, 20, 0.6), "leg_br": swing("rotation", 0, 20, 0.6),
                           "leg_fr": swing("rotation", 0, -20, 0.6), "leg_bl": swing("rotation", 0, -20, 0.6)}),
        # Thornback: rattles its quills, then curls with a snap and stays curled (ThornCurl.CURLED ticks).
        "rattle": once(0.5, {"quills": swing("rotation", 2, 6, 0.125)}),
        "curl": once(3.5, {"body": {"rotation": key((0, [0, 0, 0]), (0.15, [35, 0, 0]), (3.2, [35, 0, 0]), (3.5, [0, 0, 0])),
                                    "position": key((0, [0, 0, 0]), (0.15, [0, -3, 0]), (3.2, [0, -3, 0]), (3.5, [0, 0, 0]))},
                           "head": {"rotation": key((0, [0, 0, 0]), (0.15, [60, 0, 0]), (3.2, [60, 0, 0]), (3.5, [0, 0, 0]))},
                           "quills": {"scale": key((0, [1, 1, 1]), (0.15, [1.3, 1.5, 1.1]), (3.2, [1.3, 1.5, 1.1]), (3.5, [1, 1, 1]))}}),
        # Quillcaster: turns its back and shakes, then throws.
        "turn": once(1.0, {"root": {"rotation": key((0, [0, 0, 0]), (0.4, [0, 180, 0]), (1.0, [0, 180, 0]))},
                           "quills": {"rotation": key((0.4, [0, 0, 5]), (0.5, [0, 0, -5]), (0.6, [0, 0, 5]), (0.7, [0, 0, -5]),
                                                      (0.8, [0, 0, 5]), (0.9, [0, 0, -5]), (1.0, [0, 0, 0]))}}),
        "volley": once(0.75, {"root": {"rotation": key((0, [0, 180, 0]), (0.45, [0, 180, 0]), (0.75, [0, 0, 0]))},
                              "quills": {"scale": key((0, [1, 1.6, 1]), (0.3, [1, 0.7, 1]), (0.75, [1, 1, 1]))}}),
    },
    "stonewasp": {
        "idle": loop(2.0, {"abdomen": swing("rotation", 0, 4, 2.0)}),
        "walk": loop(0.3, {"legs": swing("rotation", 1, 9, 0.3)}),
        # Grub: writhes, then bites.
        "writhe": once(0.5, {"abdomen": swing("rotation", 1, 20, 0.25)}),
        "bite": once(0.3, {"head": {"rotation": key((0, [0, 0, 0]), (0.1, [18, 0, 0]), (0.3, [0, 0, 0]))}}),
        # Warder: lowers the plate, then grinds forward.
        "lower": once(1.0, {"head": {"rotation": key((0, [0, 0, 0]), (0.5, [14, 0, 0]), (1.0, [14, 0, 0]))}}),
        "grind": once(1.0, {"body": {"position": key((0, [0, 0, 0]), (0.5, [0, 0, -2]), (1.0, [0, 0, 0]))},
                            "head": {"rotation": key((0, [14, 0, 0]), (1.0, [0, 0, 0]))}}),
        # Spitter: rears, its abdomen pulsing twice, then spits.
        "pulse": once(1.5, {"body": {"rotation": key((0, [0, 0, 0]), (0.3, [-25, 0, 0]), (1.5, [-25, 0, 0]))},
                            "abdomen": {"scale": key((0, [1, 1, 1]), (0.5, [1.35, 1.35, 1.35]), (0.75, [1, 1, 1]),
                                                     (1.1, [1.35, 1.35, 1.35]), (1.5, [1, 1, 1]))}}),
        "spit": once(0.5, {"body": {"rotation": key((0, [-25, 0, 0]), (0.15, [10, 0, 0]), (0.5, [0, 0, 0]))}}),
    },
    "ash_kite": {
        "idle": loop(2.0, {"wings": swing("rotation", 2, 4, 2.0)}),
        "walk": loop(0.8, {"wings": swing("rotation", 2, 22, 0.8)}),
        # Ashpicker: tightens its circle, then stoops.
        "circle": once(1.0, {"body": {"rotation": key((0, [0, 0, 0]), (0.5, [0, 0, 25]), (1.0, [0, 0, 25]))}}),
        "stoop": once(0.75, {"body": {"rotation": key((0, [0, 0, 25]), (0.2, [50, 0, 0]), (0.75, [0, 0, 0]))},
                             "wings": {"rotation": key((0, [0, 0, 0]), (0.2, [0, 0, -30]), (0.75, [0, 0, 0]))}}),
        # Pyre Kite: spreads its wings wide, then beats.
        "spread": once(1.0, {"wings": {"scale": key((0, [1, 1, 1]), (0.4, [1.3, 1, 1.2]), (1.0, [1.3, 1, 1.2])),
                                       "rotation": key((0, [0, 0, 0]), (0.4, [0, 0, -12]), (1.0, [0, 0, -12]))}}),
        "beat": once(2.0, {"wings": {"scale": key((0, [1.3, 1, 1.2]), (2.0, [1, 1, 1])),
                                     "rotation": key((0, [-30, 0, 0]), (0.25, [30, 0, 0]), (0.5, [-30, 0, 0]), (0.75, [30, 0, 0]),
                                                     (1.0, [-30, 0, 0]), (1.25, [30, 0, 0]), (1.5, [-30, 0, 0]), (1.75, [30, 0, 0]),
                                                     (2.0, [0, 0, 0]))}}),
        # Bonebreaker: clutches the stone and climbs, then opens its feet.
        "clutch": once(0.75, {"feet": {"scale": key((0, [1, 1, 1]), (0.4, [1.6, 1.3, 1.6]), (0.75, [1.6, 1.3, 1.6]))}}),
        "drop": once(0.5, {"feet": {"scale": key((0, [1.6, 1.3, 1.6]), (0.2, [1, 1, 1])),
                                    "rotation": key((0, [0, 0, 0]), (0.2, [-40, 0, 0]), (0.5, [0, 0, 0]))}}),
    },
}

# form: (family, ground, band, {tag: colour} field marks from the roster, {tag: colour} glow).
SKINS: dict[str, tuple[str, tuple, tuple, dict, dict]] = {
    # Wall skinks: slate-green with pale toe pads; ochre-banded flanks; ash-black with a glowing violet throat pouch.
    "wall_skink": ("wall_skink", (96, 122, 104), (62, 84, 72), {"legs": (198, 204, 180), "throat": (150, 170, 140)}, {}),
    "canyon_leaper": ("wall_skink", (128, 110, 84), (176, 132, 58), {"legs": (104, 84, 62), "throat": (190, 160, 110)}, {}),
    "gloom_skink": ("wall_skink", (44, 42, 46), (26, 24, 30), {"throat": (158, 96, 214)}, {"throat": (176, 110, 236)}),
    # Rootlings: leaf-brown with spade claws; pale-furred with a resin-yellow chest; bark-plated across the shoulders.
    "rootling": ("rootling", (112, 84, 52), (78, 58, 36), {"claws": (196, 184, 160), "snout": (64, 46, 34)}, {}),
    "rootling_mender": ("rootling", (204, 192, 168), (164, 150, 124), {"claws": (150, 136, 110), "snout": (212, 164, 52),
                                                                       "feet": (212, 164, 52)}, {}),
    "stump_brute": ("rootling", (96, 74, 50), (64, 48, 32), {"shoulders": (58, 46, 36), "claws": (176, 164, 140),
                                                             "snout": (52, 38, 28)}, {}),
    # Thornbacks: grey-brown; rust-banded quills twice as long.
    "thornback": ("thornback", (122, 110, 96), (86, 76, 66), {"quills": (70, 62, 56), "head": (140, 126, 108)}, {}),
    "quillcaster": ("thornback", (130, 104, 84), (92, 70, 56), {"quills": (168, 84, 44), "head": (150, 122, 98)}, {}),
    # Stonewasps: thumb-pale grub; black head plate; amber belly.
    "stonewasp_grub": ("stonewasp", (214, 202, 180), (176, 160, 136), {"plate": (196, 182, 158), "head": (150, 126, 96)}, {}),
    "stonewasp_warder": ("stonewasp", (104, 96, 88), (70, 64, 60), {"plate": (28, 28, 32), "abdomen": (120, 104, 84)}, {}),
    "stonewasp_spitter": ("stonewasp", (110, 100, 88), (76, 68, 60), {"abdomen": (208, 148, 48), "plate": (84, 76, 68)}, {}),
    # Ash kites: soot-grey; rust-shouldered; white-ruffed. All bare-headed.
    "ashpicker": ("ash_kite", (84, 82, 84), (56, 54, 58), {"head": (150, 112, 104), "beak": (40, 38, 40), "ruff": (84, 82, 84)}, {}),
    "pyre_kite": ("ash_kite", (92, 80, 74), (62, 52, 48), {"wings": (150, 78, 44), "head": (160, 110, 98), "beak": (44, 40, 40),
                                                            "ruff": (92, 80, 74)}, {}),
    "bonebreaker": ("ash_kite", (70, 66, 64), (46, 42, 42), {"ruff": (232, 228, 216), "head": (170, 124, 110),
                                                              "beak": (200, 180, 120), "feet": (188, 170, 110)}, {}),
}


def packed(family: str) -> tuple[list[dict], dict[str, list[tuple[int, int, int, int]]]]:
    """The family's bones in Bedrock form with box UVs packed in shelves, and each tag's rectangles on the sheet."""
    bones, rects = [], {}
    x = y = shelf = 0
    seen: dict[tuple, tuple[int, int]] = {}
    for name, parent, pivot, cubes in MODELS[family][1]:
        bone = {"name": name, "pivot": pivot}
        if parent:
            bone["parent"] = parent
        out = []
        for c in cubes:
            w, h, d = (int(-(-s // 1)) for s in c["size"])
            tw, th = 2 * (w + d), d + h
            slot = (c["tag"], w, h, d)
            if slot not in seen:  # cubes of one tag and size share a patch, as the Moon ram's legs do
                if x + tw > SHEET:
                    x, y, shelf = 0, y + shelf, 0
                if y + th > SHEET:
                    raise SystemExit(f"{family}: skin sheet full at {name}")
                seen[slot] = (x, y)
                rects.setdefault(c["tag"], []).append((x, y, tw, th))
                x, shelf = x + tw, max(shelf, th)
            out.append({"origin": c["origin"], "size": c["size"], "uv": list(seen[slot])})
        if out:
            bone["cubes"] = out
        bones.append(bone)
    return bones, rects


def geo(family: str) -> dict:
    (width, height), _ = MODELS[family]
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.exile_frontier.{family}", "texture_width": SHEET, "texture_height": SHEET,
                        "visible_bounds_width": width, "visible_bounds_height": height,
                        "visible_bounds_offset": [0, height / 2, 0]},
        "bones": packed(family)[0]}]}


def clips(family: str) -> dict:
    return {"format_version": "1.8.0",
            "animations": {f"animation.{family}.{name}": clip for name, clip in CLIPS[family].items()}}


def png(image: Image.Image) -> bytes:
    data = io.BytesIO()
    image.save(data, "PNG")
    return data.getvalue()


def skin(form: str, glow: bool = False) -> bytes:
    family, ground, band, marks, glows = SKINS[form]
    rects = packed(family)[1]
    image = Image.new("RGBA", (SHEET, SHEET), (0, 0, 0, 0))
    px = image.load()
    if glow:
        for tag, colour in glows.items():
            for x0, y0, w, h in rects[tag]:
                for yy in range(y0, y0 + h):
                    for xx in range(x0, x0 + w):
                        px[xx, yy] = (*colour, 255)
        return png(image)
    for yy in range(SHEET):  # the Moon stand-ins' look: the ground colour, a darker band every fourth row
        for xx in range(SHEET):
            px[xx, yy] = (*(band if yy % 4 == 3 else ground), 255)
    for tag, colour in marks.items():
        dark = tuple(max(0, c - 34) for c in colour)
        for x0, y0, w, h in rects[tag]:
            for yy in range(y0, y0 + h):
                for xx in range(x0, x0 + w):
                    px[xx, yy] = (*(dark if yy % 4 == 3 else colour), 255)
    return png(image)


def text(data: dict) -> bytes:
    return (json.dumps(data, indent=1) + "\n").encode()


def outputs() -> dict[str, bytes]:
    out = {}
    for family in MODELS:
        out[f"geo/entity/{family}.geo.json"] = text(geo(family))
        out[f"animations/entity/{family}.animation.json"] = text(clips(family))
    empty = png(Image.new("RGBA", (SHEET, SHEET), (0, 0, 0, 0)))
    for form in SKINS:
        out[f"textures/entity/{form}.png"] = skin(form)
        out[f"textures/entity/{form}_cracks.png"] = empty
        out[f"textures/entity/{form}_glowmask.png"] = skin(form, glow=True)
    return out


def main() -> int:
    check = "--check" in sys.argv[1:]
    stale = 0
    for rel, data in sorted(outputs().items()):
        path = os.path.normpath(os.path.join(ASSETS, rel))
        old = open(path, "rb").read() if os.path.exists(path) else None
        if old == data:
            continue
        stale += 1
        if check:
            print(f"stale: {os.path.relpath(path)}")
        else:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "wb") as f:
                f.write(data)
            print(f"wrote {os.path.relpath(path)}")
    return 1 if check and stale else 0


if __name__ == "__main__":
    sys.exit(main())
