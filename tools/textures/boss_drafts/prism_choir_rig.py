#!/usr/bin/env python3
"""Build the Prism Choir's model from its ChatGPT draft and its plan (docs/bosses/19-prism-choir.md, Model).

    python3 tools/textures/boss_drafts/prism_choir_rig.py && python3 tools/textures/boss_drafts/prism_choir_clips.py

ChatGPT drew the concept sheet (``prism_choir_raw.png``, from ``prism_choir_prompt.txt``) and drafted the model
(``prism_choir_chatgpt.geo.json`` and its materials, from ``prism_choir_model_prompt.txt``; ``prism_choir_build.py``
writes them). The draft had the layout right but a hoop as thin as a rail, square bells, and bells on the knuckles;
this rebuilds every part on the draft's frame, as the sheet shows it, and writes ``prism_choir.geo.json`` and
``prism_choir.materials.json`` beside this file. Model pixels at scale 1, y up, the heart's lower tip at 0, front -z.

- ``hoop`` (pivot 0, 24, 0): ``hoop_seg_0`` .. ``_7``, one octagon side each (radius 50), every one the same cubes
  turned 45 degrees about the centre: a chunky faceted beam (6 x 5 with a top ridge, stepped bevels and a deep keel)
  and the knuckle gem at its corner with a silver collar. They fall apart in the shatter.
- ``spoke_0`` .. ``_3``: crystal rods from the heart's band to the hoop, a collar halfway.
- ``bell_N_mount`` (the bell's place round the hoop, turned -45 N degrees) carries ``bell_N_cradle`` (a silver saddle
  and two tall posts on the beam, which never move) and ``bell_N``: the mouth-up crystal bell, hung on trunnions at its
  waist (pivot 50, 36, 0, the axle along z), so it tilts toward a mirror and turns right over in its cradle without
  passing through the hoop. Round by crossed boxes, tier on tier: crown, shoulder, waist, flare and an open square lip
  with its dark mouth (``bell_N_mouth``). ``bell_N_band`` is its tint band (it glows while the bell sings) and
  ``bell_N_clapper`` the Resonance crystal floating above its mouth. Every bell is the same cubes (one skin) but for
  the band's tint.
- ``heart`` (pivot 0, 18, 0): the core, clear crystal lit from within, so ``key`` (the Key of Light, glowing) shows inside;
  ``heart_band`` turned 45 degrees with ``heart_facet_0`` .. ``_3`` on its faces (they slide out in a Flare and a
  Keynote); ``heart_tip_top`` / ``heart_tip_bottom`` the stepped points.
"""
from __future__ import annotations

import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_build import cube  # noqa: E402
from geo_rig import bone, geometry, write  # noqa: E402

MODEL = "prism_choir"
BELLS = 8
TINTS = ("rose", "amber", "lemon", "mint", "sky", "lilac", "peach", "pearl")
R = 50.0                       # the hoop's radius (to a side's middle)
HY = 24.0                      # the hoop's plane
SIDE = 2 * R * math.tan(math.radians(22.5))  # an octagon side, 41.4
AXLE = 36.0                    # a bell's trunnions: it turns over about its own middle
HEART = (0.0, 18.0, 0.0)

# The painter's rows for its materials (lent by prism_choir_assets.py until skin.py carries them): frosted crystal sits
# high on its ramp and mottles little (it is polished), its detail from the storm glass swatch; the tints are calm.
BASE = {"prism_glass": 0.7, "prism_deep": 0.5}
CALM = {"prism_glass": 0.35, "prism_deep": 0.45, **{f"tint_{t}": 0.3 for t in TINTS}}
SWATCH = {"prism_glass": "storm_glass", "prism_deep": "storm_glass"}


def cross(cx: float, cy: float, cz: float, w: float, h: float, cut: float = 2.0) -> list[dict]:
    """A round tier w across and h tall: two crossed boxes, each a ``cut`` narrower one way, so its corners step in."""
    return [cube((cx, cy, cz), (w, h, w - cut)), cube((cx, cy, cz), (w - cut, h, w))]


def hoop_side() -> tuple[list[dict], list[dict], list[dict]]:
    """One octagon side on +x (along z) and the knuckle at its +z corner: (beam, keel, collar)."""
    zc = SIDE / 2
    beam = [cube((R, HY, 0), (6, 5, SIDE)),                       # the beam
            cube((R, HY + 3, 0), (3, 1, SIDE - 6)),               # its ridge
            cube((R + 3.25, HY + 0.5, 0), (0.5, 3, SIDE - 4)),    # stepped bevels, outer and inner
            cube((R - 3.25, HY + 0.5, 0), (0.5, 3, SIDE - 4)),
            cube((R, HY, zc), (8, 8, 8)),                         # the knuckle gem at the corner
            cube((R, HY, zc), (10, 5, 5)), cube((R, HY, zc), (5, 10, 5)), cube((R, HY, zc), (5, 5, 10)),
            cube((R, HY + 5.5, zc), (3, 1, 3))]                   # its crown facet
    keel = [cube((R, HY - 3, 0), (3, 1, SIDE - 8)),               # the deep keel under the beam
            cube((R, HY - 5.5, zc), (3, 1, 3))]                   # the gem's lower facet
    collar = [cube((R, HY + 2.75, zc), (8.5, 0.5, 8.5)), cube((R, HY - 2.75, zc), (8.5, 0.5, 8.5))]
    return beam, keel, collar


def bell_cubes() -> dict[str, list[dict]]:
    """Bell 0's parts at its place (x 50, z 0); every bell is these cubes turned round the hoop."""
    x = R
    body = (cross(x, 28.5, 0, 4, 1, 1) + cross(x, 29.5, 0, 7, 1, 2)    # the crown, stepped
            + cross(x, 32.0, 0, 10, 4) + cross(x, 37.0, 0, 12, 6)      # shoulder, waist
            + cross(x, 41.0, 0, 14, 2) + cross(x, 42.5, 0, 15, 1))     # the flare
    lip = [cube((x, 44.5, -7.0), (16, 3, 2)), cube((x, 44.5, 7.0), (16, 3, 2)),   # the open square lip
           cube((x - 7.0, 44.5, 0), (2, 3, 12)), cube((x + 7.0, 44.5, 0), (2, 3, 12)),
           cube((x, 46.25, -7.75), (14, 0.5, 0.5)), cube((x, 46.25, 7.75), (14, 0.5, 0.5))]  # its rim's lit edge
    ridges = [cube((x + s * 6.25, 37.0, z * 4.25), (0.5, 5, 0.5)) for s in (-1, 1) for z in (-1, 1)]
    mouth = [cube((x, 43.25, 0), (12, 0.5, 12))]                                   # dark inside the mouth
    band = [cube((x, 37.5, -6.25), (11, 2, 0.5)), cube((x, 37.5, 6.25), (11, 2, 0.5)),
            cube((x - 6.25, 37.5, 0), (0.5, 2, 11)), cube((x + 6.25, 37.5, 0), (0.5, 2, 11))]
    cradle = [cube((x, 27.25, 0), (6, 1, 20)),                                     # the saddle on the beam
              cube((x, 31.5, -9.5), (2, 10, 1.5)), cube((x, 31.5, 9.5), (2, 10, 1.5)),   # posts
              cube((x, 37.0, -9.5), (3, 1, 2)), cube((x, 37.0, 9.5), (3, 1, 2)),          # their caps
              cube((x, AXLE, -7.75), (2, 2, 2)), cube((x, AXLE, 7.75), (2, 2, 2))]         # trunnion pins
    clapper = [cube((x, 49.0, 0), (2, 3, 2)), cube((x, 51.0, 0), (1, 1, 1)), cube((x, 47.0, 0), (1, 1, 1)),
               cube((x, 49.0, 0), (3, 1, 1)), cube((x, 49.0, 0), (1, 1, 3))]
    return {"body": body + lip + ridges, "mouth": mouth, "band": band, "cradle": cradle, "clapper": clapper}


def heart_cubes() -> dict[str, list[dict]]:
    cx, cy, cz = HEART
    core = [cube((cx, cy, cz), (16, 16, 16))]
    band = [cube((cx, cy, -10), (24, 8, 4)), cube((cx, cy, 10), (24, 8, 4)),     # a hollow ring 24 across, turned
            cube((-10, cy, cz), (4, 8, 16)), cube((10, cy, cz), (4, 8, 16))]      # 45 degrees by its bone
    top = (cross(cx, 27.5, cz, 12, 3) + cross(cx, 30.5, cz, 8, 3) + [cube((cx, 33.0, cz), (4, 2, 4)),
                                                                     cube((cx, 35.0, cz), (2, 2, 2))])
    bottom = (cross(cx, 8.5, cz, 12, 3) + cross(cx, 5.5, cz, 8, 3) + [cube((cx, 3.0, cz), (4, 2, 4)),
                                                                      cube((cx, 1.0, cz), (2, 2, 2))])
    key = [cube((0, 16.0, 0), (2, 8, 2)),                                        # the shank
           cube((0, 24.5, 0), (6, 1, 2)), cube((0, 20.5, 0), (6, 1, 2)),          # the bow, a ring
           cube((-2.5, 22.5, 0), (1, 3, 2)), cube((2.5, 22.5, 0), (1, 3, 2)),
           cube((2.0, 12.5, 0), (2, 1, 2)), cube((2.5, 14.5, 0), (3, 1, 2))]      # the bit's teeth
    facets = {n: [cube(c, s), cube(c2, s2)] for n, (c, s, c2, s2) in enumerate((
        ((12.5, cy, 0), (1, 12, 10), (13.25, cy, 0), (0.5, 8, 6)),
        ((0, cy, 12.5), (10, 12, 1), (0, cy, 13.25), (6, 8, 0.5)),
        ((-12.5, cy, 0), (1, 12, 10), (-13.25, cy, 0), (0.5, 8, 6)),
        ((0, cy, -12.5), (10, 12, 1), (0, cy, -13.25), (6, 8, 0.5))))}
    return {"core": core, "band": band, "top": top, "bottom": bottom, "key": key, "facets": facets}


def spoke_cubes() -> list[dict]:
    return [cube((31.0, HY, 0), (32, 2, 2)), cube((31.0, HY + 1.25, 0), (30, 0.5, 1))]


def bones() -> list[dict]:
    out = [bone("root", None, (0, 0, 0), []), bone("hoop", "root", (0, HY, 0), [])]
    beam, keel, collar = hoop_side()
    for n in range(8):
        seg = f"hoop_seg_{n}"
        out += [bone(seg, "hoop", (0, HY, 0), beam, (0, -45 * n, 0)),
                bone(f"{seg}_keel", seg, (R, HY, 0), keel), bone(f"{seg}_collar", seg, (R, HY, 0), collar)]
    for n in range(4):
        out.append(bone(f"spoke_{n}", "hoop", (0, HY, 0), [], (0, -90 * n, 0)))
        out.append(bone(f"spoke_{n}_rod", f"spoke_{n}", (15, HY, 0), spoke_cubes()))
        out.append(bone(f"spoke_{n}_collar", f"spoke_{n}", (31, HY, 0), [cube((31.0, HY, 0), (3, 3, 3))]))
    bell = bell_cubes()
    for n in range(BELLS):
        mount, b = f"bell_{n}_mount", f"bell_{n}"
        out += [bone(mount, "hoop", (0, HY, 0), [], (0, -45 * n, 0)),
                bone(f"{b}_cradle", mount, (R, HY, 0), bell["cradle"]),
                bone(b, mount, (R, AXLE, 0), bell["body"]),
                bone(f"{b}_mouth", b, (R, 43, 0), bell["mouth"]),
                bone(f"{b}_band", b, (R, 37.5, 0), bell["band"]),
                bone(f"{b}_clapper", b, (R, 49, 0), bell["clapper"])]
    h = heart_cubes()
    out += [bone("heart", "root", HEART, h["core"]),
            bone("heart_band", "heart", HEART, h["band"], (0, 45, 0))]
    for n, cubes in h["facets"].items():
        pivot = cubes[0]["origin"][0] + cubes[0]["size"][0] / 2, HEART[1], cubes[0]["origin"][2] + cubes[0]["size"][2] / 2
        out.append(bone(f"heart_facet_{n}", "heart_band", pivot, cubes))
    out += [bone("heart_tip_top", "heart", (0, 26, 0), h["top"]),
            bone("heart_tip_bottom", "heart", (0, 10, 0), h["bottom"]),
            bone("key", "heart", HEART, h["key"])]
    return out


def materials() -> dict:
    glass = {"material": "prism_glass", "finish": ["seams"], "cracks": "glass"}
    out: dict = {"hoop_seg_0": dict(glass), "hoop_seg_0_keel": {"material": "prism_deep", "finish": ["seams"]},
                 "hoop_seg_0_collar": {"material": "chrome", "finish": ["matte"]},
                 "spoke_0_rod": {"material": "prism_glass", "finish": ["frost"]},
                 "spoke_0_collar": {"material": "prism_deep", "finish": ["seams"]},
                 "bell_0": dict(glass), "bell_0_mouth": {"material": "prism_deep", "finish": []},
                 "bell_0_cradle": {"material": "chrome", "finish": ["seams"]},
                 "bell_0_clapper": {"material": "resonance", "finish": ["glow", "frost"]},
                 "heart": {"material": "resonance", "finish": ["clear", "glow"], "cracks": "glass"},  # lit from within
                 "heart_band": {"material": "prism_glass", "finish": ["seams"], "cracks": "glass"},
                 "heart_facet_0": {"material": "prism_glass", "finish": ["frost"]},
                 "heart_tip_top": dict(glass), "heart_tip_bottom": {**glass, "same": "heart_tip_top"},
                 "key": {"material": "resonance", "finish": ["glow"]}}
    out["heart_tip_bottom"] = dict(glass)  # mirrored in y, not the same cubes
    for n in range(1, 8):
        for part in ("", "_keel", "_collar"):
            out[f"hoop_seg_{n}{part}"] = {**out[f"hoop_seg_0{part}"], "same": f"hoop_seg_0{part}"}
    for n in range(1, 4):
        for part in ("_rod", "_collar"):
            out[f"spoke_{n}{part}"] = {**out[f"spoke_0{part}"], "same": f"spoke_0{part}"}
        out[f"heart_facet_{n}"] = dict(out["heart_facet_0"])
    for n in range(BELLS):
        if n:
            for part in ("", "_mouth", "_cradle", "_clapper"):
                out[f"bell_{n}{part}"] = {**out[f"bell_0{part}"], "same": f"bell_0{part}"}
        out[f"bell_{n}_band"] = {"material": f"tint_{TINTS[n]}", "finish": ["glow"]}
    return out


def main() -> None:
    write(HERE, {f"{MODEL}.geo.json": geometry(MODEL, bones(), 9, 4, 1.5), f"{MODEL}.materials.json": materials()})


if __name__ == "__main__":
    main()
