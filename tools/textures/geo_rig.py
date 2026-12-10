#!/usr/bin/env python3
"""Shared helpers for boss rig scripts (``boss_drafts/<boss>_rig.py``) and the clips they choreograph.

    from geo_rig import bone, geometry, write, keyed, sampled, smooth, ramp, blip, wave, merge, r3, two_bone

A rig script builds a model out of ``geo_build`` cubes, one ``bone`` at a time, wraps the bones with ``geometry`` and
writes its drafts with ``write``; its clips are poses sampled over time (``sampled``) or a few key poses (``keyed``)
that ``anim.py`` bakes. Model pixels, y up, front -z, feet at 0. Signs follow ``geo_preview.rot`` (GeckoLib's view):
+x tips a bone's front (-z) down, +y turns its front toward -x, +z lowers its +x side.

``two_bone`` solves a two-segment limb (a walker's thigh and shin) in its own plane, so a clip can plant a foot and
move the body over it; ``extent`` and ``grounded`` read a posed model's height, so a pose can be stood on the floor.
``subtree``, ``graft`` and ``renamed`` build a model out of other models' bones (the Concord Engine is the Loom, the
Walker and the Abbot coupled) and play their clips on it.
"""
from __future__ import annotations

import json
import math
import os

import numpy as np

Pose = dict


def r3(v) -> list[float]:
    return [round(float(c), 3) for c in v]


def bone(name: str, parent: str | None, pivot, cubes: list[dict], rotation=None) -> dict:
    out: dict = {"name": name, "pivot": r3(pivot)}
    if parent:
        out["parent"] = parent
    if rotation is not None and any(abs(r) > 1e-9 for r in rotation):
        out["rotation"] = r3(rotation)
    if cubes:
        out["cubes"] = cubes
    return out


def geometry(model: str, bones: list[dict], width: float, height: float, offset_y: float) -> dict:
    """A Bedrock geometry file; ``width``, ``height`` and ``offset_y`` (blocks) are its culling bounds."""
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.exile_frontier.{model}", "texture_width": 64, "texture_height": 64,
                        "visible_bounds_width": width, "visible_bounds_height": height,
                        "visible_bounds_offset": [0, offset_y, 0]},
        "bones": bones}]}


def write(here: str, files: dict[str, dict]) -> None:
    for name, data in files.items():
        with open(os.path.join(here, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


# -- clip shaping ---------------------------------------------------------------------------------------------------

def smooth(u: float) -> float:
    u = min(1.0, max(0.0, u))
    return u * u * (3 - 2 * u)


def ramp(t: float, a: float, b: float) -> float:
    """0 before a, 1 after b, smooth between."""
    return smooth((t - a) / (b - a)) if b > a else float(t >= a)


def blip(t: float, at: float, width: float) -> float:
    return math.exp(-(((t - at) / width) ** 2))


def wave(t: float, period: float, phase: float = 0.0) -> float:
    return math.sin(2 * math.pi * t / period + phase)


def merge(*poses: Pose) -> Pose:
    out: Pose = {}
    for p in poses:
        out.update(p)
    return out


def keyed(length: float, keys: list[tuple], loop=False, **extra) -> dict:
    return {"length": round(length, 4), "loop": loop,
            "keys": [{"t": round(t, 4), "ease": e, "pose": p} for t, e, p in keys], **extra}


def sampled(length: float, step: float, pose_at, loop=False, **extra) -> dict:
    """A clip sampled from ``pose_at(t)`` every ``step`` seconds (linear between: shape the motion in ``pose_at``)."""
    n = int(round(length / step))
    return {"length": round(length, 4), "loop": loop,
            "keys": [{"t": round(i * step, 4), "ease": "linear", "pose": pose_at(i * step)} for i in range(n + 1)],
            **extra}


def turn(x: float = 0.0, y: float = 0.0, z: float = 0.0, move=None, scale=None) -> dict:
    """One bone's channels for a pose."""
    out: dict = {"rotation": r3([x, y, z])}
    if move is not None:
        out["position"] = r3(move)
    if scale is not None:
        out["scale"] = r3(scale if isinstance(scale, (list, tuple)) else [scale] * 3)
    return out


def settled(pose_at, rest: Pose, length: float, into: float = 0.25, out: float = 0.35):
    """``pose_at`` eased out of ``rest`` (the idle's first pose) over its first ``into`` seconds and back into it over
    its last ``out`` (0 for a clip that holds or hands on), so an action clip neither pops on nor stops dead."""
    def at(t: float) -> Pose:
        w = max(1.0 - ramp(t, 0.0, into) if into > 0 else 0.0, ramp(t, length - out, length) if out > 0 else 0.0)
        pose = pose_at(t)
        if w <= 0.0:
            return pose
        blended: Pose = {}
        for name in set(pose) | set(rest):
            a, b = pose.get(name, {}), rest.get(name, {})
            chans = {}
            for k in set(a) | set(b):
                unit = [1.0] * 3 if k == "scale" else [0.0] * 3
                va, vb = a.get(k, unit), b.get(k, unit)
                if k == "rotation":  # a spun part settles to the nearest whole turn, never unwinds
                    vb = [y + 360.0 * round((x - y) / 360.0) for x, y in zip(va, vb)]
                chans[k] = r3([x + (y - x) * w for x, y in zip(va, vb)])
            blended[name] = chans
        return blended
    return at


# -- limbs ----------------------------------------------------------------------------------------------------------

def two_bone(l1: float, l2: float, reach: float, rise: float, bend: int = 1) -> tuple[float, float]:
    """A thigh of length ``l1`` and a shin of ``l2`` from a hip to a foot ``reach`` out and ``rise`` up (negative
    below), in the limb's plane: the thigh's and the shin's angles above level, degrees. ``bend`` +1 puts the knee
    above the hip-to-foot line (a heron's), -1 below. A foot out of reach is met as nearly as the limb stretches."""
    d = max(1e-6, min(l1 + l2 - 1e-6, max(abs(l1 - l2) + 1e-6, math.hypot(reach, rise))))
    base = math.atan2(rise, reach)
    inner = math.acos(max(-1.0, min(1.0, (l1 * l1 + d * d - l2 * l2) / (2 * l1 * d))))
    a1 = base + bend * inner
    kx, ky = l1 * math.cos(a1), l1 * math.sin(a1)
    a2 = math.atan2(rise - ky, reach - kx)
    return math.degrees(a1), math.degrees(a2)


# -- posed extents --------------------------------------------------------------------------------------------------

def extent(geo: dict, pose: Pose, skip: set[str] | None = None) -> tuple[float, float]:
    """The lowest and highest corners of the posed model, model pixels (bones in ``skip`` and their cubes left out)."""
    from geo_preview import affine, rot, transforms
    full = {k: (v if isinstance(v, dict) else {"rotation": v}) for k, v in pose.items()}
    at = transforms(geo, full)
    low, high = math.inf, -math.inf
    for b in geo["bones"]:
        if skip and b["name"] in skip:
            continue
        for cb in b.get("cubes", []):
            (x0, y0, z0), (w, h, d) = cb["origin"], cb["size"]
            corners = np.array([[x, y, z, 1.0] for x in (x0, x0 + w) for y in (y0, y0 + h) for z in (z0, z0 + d)]).T
            if "rotation" in cb:
                corners = affine(cb["pivot"], rot(*cb["rotation"])) @ corners
            ys = (at[b["name"]] @ corners)[1]
            low, high = min(low, float(ys.min())), max(high, float(ys.max()))
    return low, high


def point(geo: dict, pose: Pose, bone_name: str, local) -> np.ndarray:
    """Where a point given in the model file's coordinates on ``bone_name`` lands in the posed model."""
    from geo_preview import transforms
    full = {k: (v if isinstance(v, dict) else {"rotation": v}) for k, v in pose.items()}
    m = transforms(geo, full)[bone_name]
    return (m @ np.array([*local, 1.0]))[:3]


# -- composing models from other models -----------------------------------------------------------------------------

def subtree(bones: list[dict], top: str, skip: set[str] | None = None) -> list[dict]:
    """``top`` and every bone under it, in file order, less any bone in ``skip`` (and what hangs from it)."""
    skip = skip or set()
    keep: set[str] = set()
    for b in bones:
        if b["name"] in skip:
            continue
        if b["name"] == top or b.get("parent") in keep:
            keep.add(b["name"])
    return [b for b in bones if b["name"] in keep]


def graft(bones: list[dict], prefix: str, parent: str, move=(0.0, 0.0, 0.0), parents: dict[str, str] | None = None,
          drop_turned: set[str] | None = None) -> list[dict]:
    """Copies of ``bones`` renamed ``prefix + name``, moved by ``move`` (pivots, cube origins and cube pivots), their
    top bones hung from ``parent`` (or from ``parents[name]``, already prefixed). ``drop_turned`` names bones whose
    turned cubes (rods hung off the part's old mount) are left behind. A key written for the source model plays on the
    copy under the prefixed name (``renamed``), since keys are relative to each bone's own rest."""
    import copy as _copy
    names = {b["name"] for b in bones}
    d = np.array(move, dtype=float)
    out = []
    for b in bones:
        c = _copy.deepcopy(b)
        c["name"] = prefix + b["name"]
        p = b.get("parent")
        c["parent"] = (parents or {}).get(b["name"]) or (prefix + p if p in names else parent)
        c["pivot"] = r3(np.array(b["pivot"]) + d)
        cubes = []
        for cb in c.get("cubes", []):
            if drop_turned and b["name"] in drop_turned and "rotation" in cb:
                continue
            cb["origin"] = r3(np.array(cb["origin"]) + d)
            if "pivot" in cb:
                cb["pivot"] = r3(np.array(cb["pivot"]) + d)
            cubes.append(cb)
        if cubes:
            c["cubes"] = cubes
        else:
            c.pop("cubes", None)
        out.append(c)
    return out


def renamed(pose: Pose, prefix: str, known: set[str] | None = None) -> Pose:
    """A pose's keys under ``prefix`` (the bones ``graft`` copied), less any the composed model left out."""
    out = {prefix + k: v for k, v in pose.items()}
    return {k: v for k, v in out.items() if known is None or k in known}
