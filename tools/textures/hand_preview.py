#!/usr/bin/env python3
"""Close-ups of a model's hands, posed at a moment of a clip, so grips, fists and finger curls can be judged.

    python3 tools/textures/hand_preview.py MODEL OUT.png [--hands forearm_r,forearm_l] [--clips idle@1.0,raise@0.9]
                                                       [--yaws 160,250,340] [--scale 16] [--assets DIR]

Each named bone (a forearm, or whatever carries the hand) is drawn alone with everything it carries, a staff or a
scythe included, from each yaw, one row per clip moment, through ``geo_preview.render`` (so the pose is exactly what
the game draws, seen in a mirror). ``MODEL`` is a model name in Exile Frontier's assets. A whole figure at a glance
leaves a hand two pixels across; a hand needs its own view.
"""
from __future__ import annotations

import argparse
import copy
import json
import os

import numpy as np
from PIL import Image

from geo_preview import keyframe, render

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "..", "mods", "exile-frontier", "src", "main", "resources", "assets", "exile_frontier")


def subtree(geo: dict, root: str) -> set[str]:
    kids: dict[str, list[str]] = {}
    for b in geo["bones"]:
        kids.setdefault(b.get("parent") or "", []).append(b["name"])
    out, todo = set(), [root]
    while todo:
        n = todo.pop()
        out.add(n)
        todo.extend(kids.get(n, []))
    return out


def posed(clip: dict, t: float) -> dict:
    return {bone: {"rotation": keyframe(ch.get("rotation"), t), "position": keyframe(ch.get("position"), t)}
            for bone, ch in clip.get("bones", {}).items()}


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("model")
    ap.add_argument("out")
    ap.add_argument("--hands", default="forearm_r,forearm_l")
    ap.add_argument("--clips", default="idle@1.0")
    ap.add_argument("--yaws", default="160,250,340")
    ap.add_argument("--scale", type=int, default=16)
    ap.add_argument("--assets", default=ASSETS)
    args = ap.parse_args()
    geo_all = json.load(open(os.path.join(args.assets, "geo", "entity", args.model + ".geo.json")))
    geo_all = geo_all["minecraft:geometry"][0]
    tex = np.asarray(Image.open(os.path.join(args.assets, "textures", "entity", args.model + ".png")).convert("RGBA"))
    gpath = os.path.join(args.assets, "textures", "entity", args.model + "_glowmask.png")
    glow = np.asarray(Image.open(gpath).convert("RGBA")) if os.path.exists(gpath) else None
    anims = json.load(open(os.path.join(args.assets, "animations", "entity", args.model + ".animation.json")))
    anims = anims["animations"]
    rows = []
    for moment in args.clips.split(","):
        name, _, at = moment.partition("@")
        key = next(k for k in anims if k == name or k.endswith("." + name))
        pose = posed(anims[key], float(at or 0))
        views = []
        for hand in args.hands.split(","):
            geo = copy.deepcopy(geo_all)
            keep = subtree(geo, hand)
            for b in geo["bones"]:
                if b["name"] not in keep:
                    b["cubes"] = []
            views += [render(geo, tex, glow, float(y), args.scale, pose) for y in args.yaws.split(",")]
        rows.append(views)
    width = max(sum(v.width for v in r) for r in rows)
    out = Image.new("RGB", (width, sum(max(v.height for v in r) for r in rows)), (28, 26, 34))
    y = 0
    for r in rows:
        x, h = 0, max(v.height for v in r)
        for v in r:
            out.paste(v, (x, y + h - v.height))
            x += v.width
        y += h
    out.save(args.out)
    print("wrote", args.out)


if __name__ == "__main__":
    main()
