#!/usr/bin/env python3
"""Build Kaplan's drafts from his plan (docs/bosses/23-kaplan.md, Model and Animations).

    python3 tools/textures/boss_drafts/kaplan_rig.py [CLIP ...] && python3 tools/textures/bosses.py --only kaplan

Writes ``kaplan.geo.json``, ``kaplan.materials.json``, an empty ``kaplan.animation.json`` (every clip is
choreographed) and ``kaplan.choreo.json`` (his clips from ``kaplan_clips.py``) beside this file, which ``bosses.py``
paints and bakes into the mod. Safe to run again. Clearing every clip takes about an
hour; with clips named, only those are worked out again and the rest stay as they are in ``kaplan.choreo.json``.

**The rig is built at 19 blocks and drawn at scale 2** (``KaplanGeoModel``), so with the 2x skin every texel on screen
is 1/16 block, as the world's are. Rig pixels, y up from the floor, front at -z, his left at +x; 8 rig pixels make a
block on screen. Upright he would stand 38 blocks to his hood's peak; stooped 15 degrees at the waist (the torso's rest
turn) his hood is at about 34 and the clamp's vents at 41.

The look (the approved sheet, ``docs/art/kaplans-keep/concept_kaplan.png``): a hooded giant in soot-black cloth, the
grey rags of his hood, cowl and capes hanging in tatters over it, a red-brown leather sling strap across him, a belt
with a gilded buckle and leather cuffs; iron bands at the knees and shins; a clay mask with ember eye slits and a
three-bar breath vent, set back in the hood's brim, a ragged veil hanging from it to his chest and a fire cage swinging
on a chain beside it; on his back the charcoal clamp (``kaplan_clamp.py``), a beehive dome of packed earth wider than
his arms, rising over his hood; charred hands with four clawed fingers of three joints and a clawed thumb, bare feet
with three clawed toes that bend (``kaplan_limbs.py``); and a bearded felling axe, its haft as long as he is tall, its edge hot.

Bones the fight shows or hides (``KaplanGeoModel``): ``fire`` (the burning stack, shown as the earth sheds from
phase 3) is hidden at rest, as is ``face`` (under the mask, when it breaks). Crack zones (``bosses.CRACKS``) are the
clamp's earth, the three hoops, the mask, the axe's beard and the fire; his limbs, hands and feet wound and weep
embers. The feet are posed by the stride in game (the server's footfalls), so every clip here keys the legs only where
the body leaves its feet: kneeling, brought low, the Fall and the Climb. Loose cloth (``soot_rag``) has no body for the
clipping pass (``geo_unclip.SOFT``).
"""
from __future__ import annotations

import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_build import cube  # noqa: E402
from geo_rig import bone  # noqa: E402
import kaplan_clamp  # noqa: E402
import kaplan_limbs  # noqa: E402
from kaplan_clips import AXE_X, LOW, clips  # noqa: E402
from kaplan_moves import CLAMP_CLIPS, HAND_CLIPS, effects as move_effects  # noqa: E402

MODEL = "kaplan"
STOOP = 15.0  # degrees the torso leans forward at rest
DRAFT = "kaplan_chatgpt"  # ChatGPT's body (kaplan_chatgpt_build.py, briefed by kaplan_model_prompt.txt)


def drafted() -> tuple[list[dict], dict]:
    """ChatGPT's draft of his body from the concept sheet (``kaplan_chatgpt_build.py`` writes it; its checks hold the
    bone names, joints and rest turns the game code and the clips key, the exact left/right mirrors and the clearances
    for the axe and the clamp): layered cloth, rags, leather wraps and iron bands, with his hands, shins and feet drawn
    over by ``kaplan_limbs``, jointed at every knuckle and toe."""
    with open(os.path.join(HERE, f"{DRAFT}.geo.json")) as f:
        bones = json.load(f)["minecraft:geometry"][0]["bones"]
    with open(os.path.join(HERE, f"{DRAFT}.materials.json")) as f:
        return kaplan_limbs.limbs(bones, json.load(f))


def axe() -> list[dict]:
    """The felling axe, stood upright beside him at rest, edge forward: an oak haft as long as he is tall (33 blocks on
    screen), shod and banded in iron and wrapped in leather where his right fist holds it for a blow, a broad bit
    tapering to its edge, the beard hooking down and back, the edge hot. It hangs from his root, not his hand: the
    clips move it as itself and close his fists on it (``kaplan_clips``, ``geo_grip``)."""
    x = AXE_X
    return [
        bone("axe", "root", (x, 0, 0), [cube((x, 132, 0), (12, 264, 12))]),
        bone("axe_fittings", "axe", (x, 108, 0), [
            cube((x, 5, 0), (16, 10, 16)), cube((x, 160, 0), (15, 6, 15)), cube((x, 208, 0), (15, 6, 15)),
            cube((x, 266, 0), (14, 4, 14))]),
        bone("axe_grip", "axe", (x, LOW, 0), [cube((x, LOW, 0), (16, 34, 16))]),
        bone("axe_head", "axe", (x, 244, 0), [
            cube((x, 244, 0), (18, 32, 20)), cube((x, 245, -24), (8, 28, 28)), cube((x, 242, -50), (8, 46, 24)),
            cube((x, 241, -68), (5, 54, 12))]),
        bone("axe_edge", "axe_head", (x, 240, -75.5), [cube((x, 240, -75.5), (5.5, 60, 3))]),
        bone("axe_beard", "axe_head", (x, 208, -60), [cube((x, 206, -60), (7, 22, 24)), cube((x, 197, -44), (7, 10, 8))]),
    ]


def model() -> dict:
    body, _ = drafted()
    bones = body[:7] + kaplan_clamp.clamp() + body[7:] + axe()  # the clamp after the torso, before what hangs on it
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.exile_frontier.{MODEL}", "texture_width": 64, "texture_height": 64,
                        "visible_bounds_width": 24, "visible_bounds_height": 26, "visible_bounds_offset": [0, 11, 0]},
        "bones": bones}]}


IRON = {"material": "iron", "finish": ["soot", "rivets"]}
EARTH = {"material": "peat"}
GLOW = {"material": "ember", "finish": ["glow"]}


def materials() -> dict:
    _, out = drafted()
    out = {"root": out["hips"], **out,
           "axe": {"material": "wood", "finish": ["soot"]}, "axe_fittings": IRON,
           "axe_grip": {"material": "collier_leather", "finish": ["soot", "stitching"]},
           "axe_head": {"material": "iron", "finish": ["soot"]},
           "axe_edge": {"material": "ember", "finish": ["glow", "hot"]}, "axe_beard": {"material": "iron", "finish": ["soot"]},
           **kaplan_clamp.materials(EARTH, {"material": "crude_oil"}, {"material": "foliage"}, GLOW, IRON)}
    # His right side wears his left side's skin cube for cube (their cubes match), so a giant fits one 2048 sheet.
    for name in [b for b in out if b.startswith("right_")]:
        out[name] = {**out[name], "same": name.replace("right", "left", 1)}
    # Built of blocks, as the sheet draws him: every face in one-block squares, each its own shade (skin.blocks), and
    # kept plain as vanilla keeps its blocks: no rust specks on the iron, no stitched outlines on the cloth.
    return {name: {**look, "cells": 8, "finish": plain(look)} for name, look in out.items()}


def plain(look: dict) -> list[str]:
    """A look's finishes without the busy ones: rust, and the seams and stitching drawn round cloth, rag and hide (the
    leather keeps its stitching)."""
    drop = {"rust"} | ({"seams", "stitching"} if look["material"] != "collier_leather" else set())
    return [f for f in look.get("finish", []) if f not in drop]


def choreo() -> dict:
    """Springs for what trails: the hem rags on the hips, the capes on his shoulders, the vents on the clamp, the hood a
    little behind his stoop, the veil under it; the fire cage swinging on its chain. Every clip holds the axe, worked
    out frame by frame with his fists solved onto it (``kaplan_clips.clips``)."""
    only, kept = set(sys.argv[1:]), {}
    if only:
        with open(os.path.join(HERE, f"{MODEL}.choreo.json")) as f:
            kept = json.load(f)["clips"]
    springs = {"tunic_hem_rags": {"driver": "hips", "stiffness": 40, "damping": 5, "gain": 0.12, "limit": 22,
                                  "axes": [1, 0, 1]}}
    for side in ("left", "right"):
        springs[f"{side}_pauldron_cape"] = {"driver": f"{side}_upper_arm", "stiffness": 45, "damping": 5, "gain": 0.1,
                                            "limit": 18, "axes": [1, 0, 1]}
    for i in range(3):
        springs[f"vent_{i}"] = {"driver": "torso", "stiffness": 90, "damping": 6, "gain": 0.05, "limit": 8,
                                "axes": [1, 0, 1]}
    springs["hood"] = {"driver": "torso", "stiffness": 70, "damping": 7, "gain": 0.06, "limit": 10, "axes": [1, 1, 0]}
    springs["veil"] = {"driver": "hood", "stiffness": 35, "damping": 4, "gain": 0.15, "limit": 25, "axes": [1, 0, 1]}
    return {"_doc": "Kaplan's clips as key poses (tools/textures/anim.py), written by kaplan_rig.py from "
                    "kaplan_clips.py. Impact frames match the server's (KaplanAxe, KaplanEntity, KaplanStride); a clip's "
                    "marks are those timings for tools/textures/geo_viewer.",
            "model": MODEL, "fps": 20, "springs": springs,
            # The cage swings on the axe's and the move's clips only: a hand or clamp clip that baked it would pin it
            # over theirs (each actor keys only its own bones, KaplanBody).
            "hangs": {"cage": {"damping": 0.8, "limit": 35, "except": HAND_CLIPS + CLAMP_CLIPS}},
            "clips": {**kept, **clips(model()["minecraft:geometry"][0], materials(), only)}}


def effects() -> dict:
    """What his clips throw off on their own clock (``anim_fx.py``), his own particles only (Exile Frontier's
    ``kaplan`` set). The vents breathe smoke on his out-breaths and his steps, white here and his phase's colour in
    play (``KaplanEntity.fxSwap``); cinders spit from the vents and stream off the hot edge as it comes down; ash sifts
    off the clamp's earth. The server sends what lands and what the arena does: the ember lane, the char where the axe
    bites, the sawdust of a plunged foot, the lava of the Fall."""
    fx = lambda name: f"exile_frontier:kaplan/{name}"
    points = {"vents": {f"vent_{i}": [0, 18, 0] for i in range(3)}, "edge": {"axe_edge": [0, 0, 0]},
              "cage": {"cage_fire": [0, 0, 0]}, "dome": {"clamp_mid": [0, 0, 0]}}
    smoke = lambda t, n=1, up=0.06: {"t": t, "particle": fx("smoke_white"), "from": "vents", "count": n,
                                     "spread": 0.35, "up": up}
    spit = lambda t, n=2: {"t": t, "particle": fx("cinder"), "from": "vents", "count": n, "spread": 0.3, "up": 0.12,
                           "speed": 0.05}
    ash = lambda t, n=2: {"t": t, "particle": fx("ash"), "from": "dome", "count": n, "spread": 2.5, "up": 0.0}
    return {"_doc": "What each Kaplan clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx plays "
                    "it). Written by kaplan_rig.py. Seconds; points are model pixels from each bone's pivot.",
            "points": points,
            "clips": {
                "idle": [smoke(2.4, 2), smoke(2.8, 2), spit(2.6), ash(1.0), ash(3.2),
                         {"t": 1.2, "particle": fx("cinder"), "from": "cage", "count": 1, "spread": 0.1, "up": 0.04}],
                "walk": [smoke(0.05), smoke(1.05), ash(0.5, 1), ash(1.5, 1)],
                "plant": [smoke(0.45, 3, 0.04), ash(0.45, 4)],
                "rise": [{"t": [0.6, 3.4], "every": 0.4, "particle": fx("ash"), "from": "dome", "count": 3,
                          "spread": 2.5}, smoke(3.5, 4, 0.08), spit(3.5, 4)],
                "fell": [{"t": [0.5, 1.3], "every": 0.1, "particle": fx("cinder"), "from": "edge", "count": 1,
                          "spread": 0.4, "speed": 0.02},
                         {"t": [1.5, 1.75], "every": 0.05, "particle": fx("cinder"), "from": "edge", "count": 3,
                          "spread": 0.6, "speed": 0.04},
                         smoke(1.47, 3, 0.03),
                         {"t": 1.76, "particle": fx("sawdust"), "from": "edge", "count": 18, "spread": 0.6,
                          "speed": 0.25, "up": 0.1}, ash(1.78, 6), smoke(1.8, 3, 0.1)],
                "axe_wrench": [{"t": 0.35, "particle": fx("sawdust"), "from": "edge", "count": 12, "spread": 0.5,
                                "speed": 0.2, "up": 0.12}, spit(0.35, 3)],
                "death": [{"t": [0.0, 3.5], "every": 0.25, "particle": fx("cinder"), "from": "vents", "count": 3,
                           "spread": 0.6, "up": 0.1},
                          {"t": [0.0, 3.5], "every": 0.3, "particle": fx("smoke_white"), "from": "vents", "count": 2,
                           "spread": 0.5, "up": 0.08}],
                **move_effects(fx, smoke, spit, ash)}}


def main() -> None:
    files = {f"{MODEL}.geo.json": model(), f"{MODEL}.materials.json": materials(),
             f"{MODEL}.animation.json": {"format_version": "1.8.0", "animations": {}},
             f"{MODEL}.choreo.json": choreo(), f"{MODEL}.effects.json": effects()}
    for name, data in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=None if name.endswith("choreo.json") else 1) + "\n")  # 37 clips a frame a key
        print("wrote", name)


if __name__ == "__main__":
    main()
