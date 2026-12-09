#!/usr/bin/env python3
"""Stop a GeckoLib model's faces fighting: where two cubes' faces lie in one plane, facing the same way, and
overlap, stand one of the cubes a hair proud with ``inflate``.

    python3 tools/textures/geo_zfight.py MODEL.geo.json [--check]

Ian, 2026-12-03: "flickering on some of the joints for the skin in all the models ... (z-clipping, probably)". A
joint is where two bones' cubes overlap, and their flush sides lie in one plane; a swing about that plane's normal
(an elbow, a hinge) keeps them there, so the depth test can't choose and the faces flicker in turn. Every such
pair at rest is found and the two cubes are given different ``inflate`` steps of ``EPS``: a part deeper in the bone
tree stands above the one it sits on (a plate on an arm, a forearm on an upper arm), and otherwise the steps are
coloured like a map, so a ring of overlapping blocks alternates between two or three steps instead of stacking up. ``bosses.py`` runs it on every model it writes (after
``geo_paint``), so it holds through every rebuild; this command reports a model's fights (and ``--check`` exits 1
when any are left).
"""
from __future__ import annotations

import argparse
import json
import sys
from collections import defaultdict

import numpy as np

from geo_preview import affine, faces, rot, transforms

EPS = 0.06  # model pixels a step: under a texel, over the depth buffer's grain at a fight's distance
PLANE = 0.004  # model pixels: faces this close count as one plane


def _quads(geo: dict) -> list[tuple[int, np.ndarray, np.ndarray, np.ndarray, np.ndarray]]:
    """Every face at rest: (cube index, corner, edge s, edge t, unit normal), in model space."""
    mats = transforms(geo, {})
    out = []
    index = 0
    for bone in geo["bones"]:
        m = mats[bone["name"]]
        for cube in bone.get("cubes", []):
            cm = m @ affine(cube.get("pivot", [0, 0, 0]), rot(*cube["rotation"])) if "rotation" in cube else m
            inf = float(cube.get("inflate", 0))
            grown = {**cube, "origin": [c - inf for c in cube["origin"]], "size": [c + 2 * inf for c in cube["size"]]}
            for _, o, s, t in faces(grown):
                n = np.cross(cm[:3, :3] @ s, cm[:3, :3] @ t)
                if np.linalg.norm(n) > 1e-9:
                    out.append((index, cm[:3, :3] @ o + cm[:3, 3], cm[:3, :3] @ s, cm[:3, :3] @ t,
                                n / np.linalg.norm(n)))
            index += 1
    return out


def _overlap(a, b, margin: float = 0.0) -> bool:
    """Whether face b covers some of face a (both in one plane), or comes within ``margin`` model pixels of it: b's
    corners in a's own s, t coordinates."""
    _, o, s, t, _ = a
    _, o2, s2, t2, _ = b
    corners = np.stack([o2, o2 + s2, o2 + s2 + t2, o2 + t2]) - o
    ls, lt = float(np.linalg.norm(s)), float(np.linalg.norm(t))
    u, v = corners @ s / (ls * ls), corners @ t / (lt * lt)
    gap_u, gap_v = 1e-3 - margin / ls, 1e-3 - margin / lt
    return min(1, u.max()) - max(0, u.min()) > gap_u and min(1, v.max()) - max(0, v.min()) > gap_v


def fights(geo: dict, margin: float = 0.0) -> set[tuple[int, int]]:
    """Every pair of cubes (by index in bone order) with faces fighting at rest; with a ``margin``, also those whose
    faces only meet edge to edge, which would fight once both grow by the same step."""
    groups: dict[tuple, list] = defaultdict(list)
    for q in _quads(geo):
        groups[tuple(np.round(q[4], 3))].append(q)
    pairs: set[tuple[int, int]] = set()
    for qs in groups.values():
        qs.sort(key=lambda q: float(q[4] @ q[1]))
        for i, a in enumerate(qs):
            da = float(a[4] @ a[1])
            for b in qs[i + 1:]:
                if float(b[4] @ b[1]) - da > PLANE:
                    break
                if a[0] != b[0] and (_overlap(a, b, margin) or _overlap(b, a, margin)):
                    pairs.add((min(a[0], b[0]), max(a[0], b[0])))
    return pairs


def separate(geo: dict) -> int:
    """Inflates cubes so no two fight; returns how many it moved. Idempotent: run again on its own output it changes
    nothing, since a separated pair no longer shares a plane. A rare pair a step meets afresh (a turned cube's grown
    face) is settled by another pass."""
    moved = 0
    for _ in range(4):
        step = _separate(geo)
        moved += step
        if not step:
            break
    return moved


def _separate(geo: dict) -> int:
    bones = {b["name"]: b for b in geo["bones"]}

    def depth(name: str | None) -> int:
        return 0 if name not in bones else 1 + depth(bones[name].get("parent"))

    cubes, rank = [], []
    for bone in geo["bones"]:
        for cube in bone.get("cubes", []):
            rank.append((depth(bone["name"]), -float(np.prod(cube["size"])), len(cubes)))  # deeper, then smaller, wins
            cubes.append(cube)
    near = defaultdict(set)
    for a, b in fights(geo, margin=4 * EPS):  # neighbours edge to edge too: equal steps would overlap them
        near[a].add(b)
        near[b].add(a)
    level = [-1] * len(cubes)
    for c in sorted(near, key=lambda i: rank[i]):  # bulk first, so details settle on top of it
        done = [d for d in near[c] if level[d] >= 0]
        lv = max((level[d] + 1 for d in done if rank[c][0] > rank[d][0]), default=0)  # deeper: above its parent
        while lv in {level[d] for d in done}:
            lv += 1
        level[c] = lv
    moved = 0
    for cube, lv in zip(cubes, level):
        if lv > 0:
            cube["inflate"] = round(float(cube.get("inflate", 0)) + EPS * lv, 4)
            moved += 1
    return moved


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("model")
    ap.add_argument("--check", action="store_true", help="exit 1 if any faces still fight")
    args = ap.parse_args()
    with open(args.model) as f:
        geo = json.load(f)["minecraft:geometry"][0]
    left = fights(geo)
    print(f"{args.model}: {len(left)} pairs of cubes with fighting faces")
    return 1 if args.check and left else 0


if __name__ == "__main__":
    sys.exit(main())
