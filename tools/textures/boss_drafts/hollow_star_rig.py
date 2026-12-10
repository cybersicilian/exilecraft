#!/usr/bin/env python3
"""Build the Hollow Star's model from its ChatGPT draft and its plan (docs/bosses/20-hollow-star.md, Model).

    python3 tools/textures/boss_drafts/hollow_star_rig.py && python3 tools/textures/boss_drafts/hollow_star_clips.py

ChatGPT drew the concept sheet (``hollow_star_raw.png``, from ``hollow_star_prompt.txt``) and drafted the model
(``hollow_star_chatgpt.geo.json``, ``hoard_star_chatgpt.geo.json`` and their materials, from
``hollow_star_model_prompt.txt``; ``hollow_star_build.py`` writes them). The draft's frame, plates, caps, rays and
heart stand as drafted; this rebuilds what read poorly at the arena's distance and writes ``hollow_star.geo.json``,
``hoard_star.geo.json`` and ``hollow_star.materials.json`` beside this file. Model pixels, drawn at scale 2 (the cube
is 192 px, 24 blocks), y up, the cube's bottom at 0, the awake face north (-z).

- The four **emblems** are each force's sign, big enough to read from the Landing 60 blocks off (96 px across on a
  plate standing proud of the cross): Motion a brass gear (drum, eight teeth, spokes, a lit axle), Heat a kiln-red
  crucible pouring molten glass down the face, Current storm-blue coil turns stepped toward you round a lit core, and
  Light nested lens facets, a white-hot centre and its cross of light and four rainbow corner pixels.
  ``face_<force>_emblem_lit`` carries each one's glow (GlowStrength lights the awake face's).
- The **slit** the Lance opens runs down the cross's lower bar (``face_<force>_slit``, scaled open in ``lance``).
- The **seams** of light along every beam's inner edges are 2 px, so the frame reads lit from afar.
- The draft's "cracks" finish (molten fissures) is taken off: Nullium cracks with light (``"cracks": "resonant"``).
"""
from __future__ import annotations

import copy
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_build import cube  # noqa: E402
from geo_rig import bone, write  # noqa: E402

MODEL = "hollow_star"
FORCES = ("motion", "heat", "current", "light")
RAMP = {"motion": "force_brass", "heat": "force_kiln", "current": "force_storm", "light": "force_prism"}
C = (0.0, 96.0)        # the face's centre (x, y) on the north face
FRONT = -94.0          # the plates' and cross's front plane
RAINBOW = ("tint_rose", "tint_amber", "tint_mint", "tint_sky")

# The painter's rows (lent by hollow_star_assets.py): Nullium is matte and dark, its detail calm; the hoard's light
# and the force trims sit high.
BASE = {"nullium": 0.55, "nullium_inner": 0.5, "hoard_light": 0.7, "force_brass": 0.55, "force_kiln": 0.55,
        "force_storm": 0.55, "force_prism": 0.7}
CALM = {"nullium": 0.6, "hoard_light": 0.3, "force_prism": 0.4}
SWATCH = {"nullium": "cast_iron", "nullium_inner": "cast_iron", "force_brass": "gilt_brass",
          "force_kiln": "fired_clay", "force_storm": "cobalt_enamel", "hoard_light": "star_light"}


def frame(cx: float, cy: float, z: float, size: float, bar: float, depth: float, turn: float = 0.0) -> list[dict]:
    """A square frame ``size`` across of bars ``bar`` wide, its front at ``z``; ``turn`` degrees about z."""
    h = size / 2 - bar / 2
    out = []
    for (dx, dy, w, hh) in ((0, h, size, bar), (0, -h, size, bar), (h, 0, bar, size - 2 * bar),
                            (-h, 0, bar, size - 2 * bar)):
        a = math.radians(turn)
        x, y = cx + dx * math.cos(a) - dy * math.sin(a), cy + dx * math.sin(a) + dy * math.cos(a)
        out.append(cube((x, y, z - depth / 2), (w, hh, depth), (0, 0, turn)))
    return out


def plinth() -> list[dict]:
    """The emblem's plate, proud of the cross, with a stepped rim."""
    cx, cy = C
    return [cube((cx, cy, FRONT - 4), (64, 64, 8))] + frame(cx, cy, FRONT - 8, 64, 4, 2)


def motion() -> tuple[list[dict], list[dict]]:
    cx, cy = C
    z = FRONT - 8
    body = [cube((cx, cy, z - 3), (32, 24, 6)), cube((cx, cy, z - 3), (24, 32, 6))]        # the drum
    for k in range(8):
        a = math.radians(45 * k)
        body.append(cube((cx + 21 * math.cos(a), cy + 21 * math.sin(a), z - 3), (8, 8, 6), (0, 0, 45 * k)))
    body += [cube((cx, cy, z - 7), (14, 14, 2)),                                            # the hub
             cube((cx, cy + 8, z - 7), (3, 6, 1.5)), cube((cx, cy - 8, z - 7), (3, 6, 1.5)),
             cube((cx + 8, cy, z - 7), (6, 3, 1.5)), cube((cx - 8, cy, z - 7), (6, 3, 1.5))]
    lit = [cube((cx, cy, z - 8.5), (6, 6, 1))]                                             # the axle's light
    return body, lit


def heat() -> tuple[list[dict], list[dict]]:
    cx, cy = C
    z = FRONT - 8
    body = [cube((cx, cy - 2, z - 5), (28, 22, 10)), cube((cx, cy - 2, z - 5), (22, 28, 10)),  # the crucible
            cube((cx, cy + 12, z - 6), (34, 4, 12)),                                         # its lip
            cube((cx + 15, cy + 13, z - 7), (10, 5, 8), (0, 0, -20)),                        # the spout
            cube((cx - 9, cy - 18, z - 3), (6, 4, 6)), cube((cx + 9, cy - 18, z - 3), (6, 4, 6))]  # its feet
    lit = [cube((cx, cy + 14.25, z - 6), (28, 0.5, 9)),                                      # the molten surface
           cube((cx + 19, cy - 6, z - 4), (4, 34, 2)), cube((cx + 19, cy - 25, z - 3), (8, 4, 4))]  # the pour, and pool
    return body, lit


def current() -> tuple[list[dict], list[dict]]:
    cx, cy = C
    z = FRONT - 8
    body = (frame(cx, cy, z, 44, 5, 4) + frame(cx, cy, z - 4, 30, 5, 4) + frame(cx, cy, z - 8, 18, 4, 4)
            + [cube((cx - 17, cy + 25, z - 3), (4, 8, 4)), cube((cx + 17, cy + 25, z - 3), (4, 8, 4))])  # terminals
    lit = [cube((cx, cy, z - 10), (8, 8, 4)), cube((cx - 17, cy + 29.5, z - 3), (2, 1, 2)),
           cube((cx + 17, cy + 29.5, z - 3), (2, 1, 2))]
    return body, lit


def light() -> tuple[list[dict], list[dict], list[list[dict]]]:
    cx, cy = C
    z = FRONT - 8
    body = frame(cx, cy, z, 46, 4, 3) + frame(cx, cy, z - 3, 32, 4, 3) + frame(cx, cy, z - 6, 20, 3, 3)
    lit = [cube((cx, cy, z - 7.5), (10, 10, 2)), cube((cx, cy, z - 8), (4, 18, 1)), cube((cx, cy, z - 8), (18, 4, 1))]
    corners = [[cube((cx + sx * 21, cy + sy * 21, z - 3.5), (2, 2, 1))] for sx, sy in ((-1, 1), (1, 1), (1, -1), (-1, -1))]
    return body, lit, corners


def grown(cubes: list[dict], k: float = 1.5) -> list[dict]:
    """The emblem scaled up ``k`` about the face's centre in x and y (its depth a little), so it reads from afar."""
    out = []
    for c in cubes:
        c = copy.deepcopy(c)
        for key in ("origin", "pivot"):
            if key in c:
                c[key] = [C[0] + (c[key][0] - C[0]) * k, C[1] + (c[key][1] - C[1]) * k,
                          FRONT + (c[key][2] - FRONT) * 1.25]
        c["size"] = [max(0.5, round(c["size"][0] * k * 2) / 2), max(0.5, round(c["size"][1] * k * 2) / 2),
                     max(0.5, round(c["size"][2] * 1.25 * 2) / 2)]
        c["origin"] = [round(v * 2) / 2 for v in c["origin"]]
        out.append(c)
    return out


def rebuilt(bones: list[dict]) -> list[dict]:
    by = {b["name"]: b for b in bones}
    out = []
    for b in bones:
        b = copy.deepcopy(b)
        name = b["name"]
        if name.endswith("_seams"):
            for c in b.get("cubes", []):  # 1 px seams to 2 px, grown toward the face's inside
                c["size"] = [s if s > 2 else 2 for s in c["size"]]
        for force in FORCES:
            if name == f"face_{force}_emblem":
                b["cubes"] = grown(plinth())
            elif name == f"face_{force}_slit":
                b["pivot"] = [0, 40, FRONT - 0.5]
                b["cubes"] = [cube((0, 40, FRONT - 0.75), (2, 48, 1.5))]
        out.append(b)
        if name.startswith("face_") and name.endswith("_emblem") and name[5:-7] in FORCES:
            force = name[5:-7]
            pivot = list(by[name]["pivot"])
            if force == "light":
                body, lit, corners = light()
                out.append(bone(f"face_{force}_sign", name, pivot, grown(body)))
                for k, cubes in enumerate(corners):
                    out.append(bone(f"face_{force}_prism_{k}", name, pivot, grown(cubes)))
            else:
                body, lit = {"motion": motion, "heat": heat, "current": current}[force]()
                out.append(bone(f"face_{force}_sign", name, pivot, grown(body)))
            for o in out:
                if o["name"] == f"face_{force}_emblem_lit":
                    o["cubes"] = lit
    # an emblem's lit bone was written before its sign was built: give it its cubes now
    for force in FORCES:
        lit = {"motion": motion, "heat": heat, "current": current}.get(force, lambda: light()[:2])()[1]
        for o in out:
            if o["name"] == f"face_{force}_emblem_lit":
                o["cubes"] = grown(lit)
    return out


def materials(draft: dict) -> dict:
    out = {}
    for name, spec in draft.items():
        spec = copy.deepcopy(spec)
        spec["finish"] = [f for f in spec.get("finish", []) if f != "cracks"]
        out[name] = spec
    for force in FORCES:
        out[f"face_{force}_sign"] = {"material": RAMP[force], "finish": ["seams", "chipped"], "cracks": "resonant"}
        out[f"face_{force}_emblem"] = {"material": "nullium", "finish": ["seams", "chipped"], "cracks": "resonant"}
        out[f"face_{force}_emblem_lit"] = {"material": "ember" if force == "heat" else RAMP[force], "finish": ["glow"]}
        out[f"face_{force}_slit"] = {"material": "hoard_light", "finish": ["glow"]}
    for k, ramp in enumerate(RAINBOW):
        out[f"face_light_prism_{k}"] = {"material": ramp, "finish": ["glow"]}
    return out


def main() -> None:
    geo = json.load(open(os.path.join(HERE, f"{MODEL}_chatgpt.geo.json")))
    g = geo["minecraft:geometry"][0]
    g["bones"] = rebuilt(g["bones"])
    star = json.load(open(os.path.join(HERE, "hoard_star_chatgpt.geo.json")))
    mats = materials(json.load(open(os.path.join(HERE, f"{MODEL}_chatgpt.materials.json"))))
    write(HERE, {f"{MODEL}.geo.json": geo, "hoard_star.geo.json": star, f"{MODEL}.materials.json": mats})


if __name__ == "__main__":
    main()
