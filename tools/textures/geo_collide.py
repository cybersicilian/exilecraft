#!/usr/bin/env python3
"""Find where a GeckoLib model's parts pass through each other through its clips, without a game.

    python3 tools/textures/geo_collide.py MODEL.geo.json ANIM.json --groups left_arm,left_forearm,torso=body,... \\
        [--clips idle,walk] [--step 0.05] [--tol 0.4] [--ignore a:b,c:d] [--hide bones]

A limb through a coat, a haft through a ruff, a shin through the other shin: a clip is posed every ``step`` seconds
(rotation, position and scale keyframes, as ``geo_preview.py`` poses them, plus scale about each pivot as GeckoLib
does), every cube becomes an oriented box, and the boxes of two *groups* are tested against each other by separating
axes. A group is a bone and everything under it down to the next group's bone (``name`` or ``label=bone``); a group
whose bone's parent sits in another group is joined to that group (a forearm to its upper arm, a thigh to the hips),
and joined groups are not tested, since they meet at their joint. ``--ignore`` names more pairs not to test. Prints,
per clip, each pair that overlaps deeper than ``tol`` model pixels: how deep at worst, and when.
"""
from __future__ import annotations

import argparse
import json
import sys

import numpy as np

from geo_preview import keyframe, rot

Box = tuple[np.ndarray, np.ndarray]  # centre (3,), half-edge vectors (3, 3) as rows


def world(geo: dict, pose: dict) -> dict[str, np.ndarray]:
    """Each bone's model-space matrix in ``pose``: rotate and scale about its pivot, then move, under its parent."""
    bones = {b["name"]: b for b in geo["bones"]}
    done: dict[str, np.ndarray] = {}

    def of(name: str) -> np.ndarray:
        if name not in done:
            b = bones[name]
            extra = pose.get(name, {})
            r = rot(*(a + d for a, d in zip(b.get("rotation", [0, 0, 0]), extra.get("rotation") or [0, 0, 0])))
            rs = r @ np.diag(np.array(extra.get("scale") or [1, 1, 1], dtype=float))
            p = np.array(b.get("pivot", [0, 0, 0]), dtype=float)
            local = np.eye(4)
            local[:3, :3] = rs
            local[:3, 3] = p - rs @ p + np.array(extra.get("position") or [0, 0, 0], dtype=float)
            parent = b.get("parent")
            done[name] = (of(parent) if parent in bones else np.eye(4)) @ local
        return done[name]

    for name in bones:
        of(name)
    return done


def boxes(cube: dict, m: np.ndarray) -> Box | None:
    """The cube as an oriented box under bone matrix ``m`` (None when it is flat)."""
    origin, size = np.array(cube["origin"], dtype=float), np.array(cube["size"], dtype=float)
    if (size < 1e-6).any():
        return None
    c = np.eye(4)
    if "rotation" in cube:
        r = rot(*cube["rotation"])
        p = np.array(cube.get("pivot", origin + size / 2), dtype=float)
        c[:3, :3] = r
        c[:3, 3] = p - r @ p
    full = m @ c
    centre = (full @ np.append(origin + size / 2, 1.0))[:3]
    halves = np.array([full[:3, :3] @ (np.eye(3)[i] * size[i] / 2) for i in range(3)])
    return centre, halves


def depth(a: Box, b: Box) -> float:
    """How far two oriented boxes overlap along their least-overlapping separating axis (<= 0: apart)."""
    ca, ha = a
    cb, hb = b
    ua = [h / np.linalg.norm(h) for h in ha]
    ub = [h / np.linalg.norm(h) for h in hb]
    axes = ua + ub + [np.cross(x, y) for x in ua for y in ub]
    least = np.inf
    d = cb - ca
    for axis in axes:
        n = np.linalg.norm(axis)
        if n < 1e-6:
            continue
        axis = axis / n
        overlap = np.abs(ha @ axis).sum() + np.abs(hb @ axis).sum() - abs(d @ axis)
        if overlap <= 0:
            return overlap
        least = min(least, overlap)
    return float(least)


def groups_of(geo: dict, spec: list[str], hide: set[str]) -> tuple[dict[str, str], dict[str, str]]:
    """Each bone's group label, and each group's joined group (where its bone's parent belongs)."""
    roots = {}
    for item in spec:
        label, _, bone = item.partition("=")
        roots[bone or label] = label
    parents = {b["name"]: b.get("parent") for b in geo["bones"]}
    member: dict[str, str] = {}
    for name in parents:
        n, hidden = name, False
        while n is not None and n not in roots:
            hidden |= n in hide
            n = parents.get(n)
        if n is not None and not hidden and name not in hide:
            member[name] = roots[n]
    joined = {}
    for bone, label in roots.items():
        n = parents.get(bone)
        while n is not None and n not in roots:
            n = parents.get(n)
        if n is not None:
            joined[label] = roots[n]
    return member, joined


def pose_at(clip: dict, t: float) -> dict:
    return {bone: {k: keyframe(ch.get(k), t) for k in ("rotation", "position", "scale")}
            for bone, ch in clip.get("bones", {}).items()}


def check(geo: dict, clip: dict | None, member: dict[str, str], skip: set[frozenset], step: float, tol: float):
    """Yields (t, group a, group b, depth) for every overlap deeper than ``tol`` through the clip (or at rest)."""
    length = float(clip.get("animation_length", 0.0)) if clip else 0.0
    times = np.arange(0.0, length + 1e-6, step) if clip else [0.0]
    cubes = [(b["name"], c) for b in geo["bones"] if b["name"] in member for c in b.get("cubes", [])]
    for t in times:
        m = world(geo, pose_at(clip, t) if clip else {})
        placed = [(member[name], bx) for name, c in cubes if (bx := boxes(c, m[name])) is not None]
        worst: dict[frozenset, float] = {}
        for i, (ga, a) in enumerate(placed):
            for gb, b in placed[i + 1:]:
                pair = frozenset((ga, gb))
                if ga == gb or pair in skip:
                    continue
                if np.linalg.norm(a[0] - b[0]) > np.abs(a[1]).sum() + np.abs(b[1]).sum():
                    continue  # too far apart to touch
                d = depth(a, b)
                if d > tol and d > worst.get(pair, 0.0):
                    worst[pair] = d
        for pair, d in worst.items():
            ga, gb = sorted(pair)
            yield float(t), ga, gb, d


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("model")
    ap.add_argument("anim")
    ap.add_argument("--groups", required=True, help="group bones, comma separated (label=bone to rename)")
    ap.add_argument("--clips", default="", help="clips to check (default all, and the rest pose)")
    ap.add_argument("--ignore", default="", help="group pairs not to test, a:b comma separated")
    ap.add_argument("--hide", default="", help="bones left out with their children (hidden ones), comma separated")
    ap.add_argument("--step", type=float, default=0.05)
    ap.add_argument("--tol", type=float, default=0.4, help="model pixels of overlap to let pass (joints, padding)")
    args = ap.parse_args()
    geo = json.load(open(args.model))["minecraft:geometry"][0]
    anims = json.load(open(args.anim))["animations"]
    member, joined = groups_of(geo, [g for g in args.groups.split(",") if g], {h for h in args.hide.split(",") if h})
    skip = {frozenset((a, b)) for a, b in joined.items()}
    skip |= {frozenset(p.split(":")) for p in args.ignore.split(",") if ":" in p}
    wanted = [c for c in args.clips.split(",") if c]
    names = [n for n in anims if not wanted or n.split(".")[-1] in wanted]
    found = 0
    for name in [None, *names] if not wanted else names:
        clip = anims[name] if name else None
        hits: dict[tuple[str, str], list[tuple[float, float]]] = {}
        for t, ga, gb, d in check(geo, clip, member, skip, args.step, args.tol):
            hits.setdefault((ga, gb), []).append((t, d))
        label = name.split(".")[-1] if name else "(rest)"
        for (ga, gb), seen in sorted(hits.items(), key=lambda kv: -max(d for _, d in kv[1])):
            t_worst, d_worst = max(seen, key=lambda s: s[1])
            span = f"{seen[0][0]:.2f}-{seen[-1][0]:.2f}s" if len(seen) > 1 else f"{seen[0][0]:.2f}s"
            print(f"{label:14s} {ga:>14s} x {gb:<14s} {d_worst:5.1f} px at {t_worst:.2f}s  ({len(seen)} frames, {span})")
            found += 1
    print(f"{found} overlapping pairs")
    return 0


if __name__ == "__main__":
    sys.exit(main())
