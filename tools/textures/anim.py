#!/usr/bin/env python3
"""Bake GeckoLib clips from key poses: eased in-betweens, then overlap and sway from springs.

    python3 tools/textures/anim.py CHOREO.json MODEL.geo.json OUT.animation.json

A clip is authored the way an animator blocks one: a few key poses (anticipation, contact, recoil, settle), each
reached with an easing, and the in-betweens are computed. Parts that hang or trail (chimneys, a bucket on its pole,
a chain, a fist at the end of a long arm) are not keyed: a spring on each follows its driver bone, lagging as it
moves and overshooting as it stops, so the motion carries through the body. Everything is baked at ``fps`` samples a
second (GeckoLib interpolates linearly between them), so springs and easing play the same on every client.

CHOREO (JSON)::

    {"model": "slag_regent", "fps": 20,
     "springs": {"flue_1": {"driver": "torso", "stiffness": 60, "damping": 6, "gain": 0.12, "limit": 18,
                            "axes": [1, 0, 1]}},
     "clips": {"maul_slam": {"length": 1.5, "loop": false, "keys": [
         {"t": 0.0, "pose": {}},
         {"t": 0.8, "ease": "in_out", "pose": {"right_arm": [-160, -10, -20], "torso": [-15, -20, 0]}},
         {"t": 0.95, "ease": "in_cubic", "pose": {"right_arm": [-20, 0, 0], "body": {"position": [0, -2, 0]}}},
         {"t": 1.5, "ease": "out", "pose": {}}]}}}

Times are seconds, or beats when the clip gives ``"bpm"`` (``"beats"`` then sets its length). A key's pose lists each
bone's rotation in degrees, Bedrock's axes, added to the bone's rest rotation as GeckoLib does (``[x, y, z]``, or
``{"rotation": [...], "position": [...]}``); a bone a key leaves out is at rest at that key. ``loop`` is true, false
or ``"hold"`` (hold the last frame). Easing names are in ``EASE``. A spring drives off the summed keyed rotation of
its driver's chain from the root, so a chimney sways with the hips as well as the spine; a spring of ``stiffness`` k trails
by ``gain`` x the driver's angular acceleration / k degrees (0 none), wobbles out by ``damping``, never further than
``limit`` degrees (soft), and sways only on ``axes``. Looping clips run the springs three times round and keep the last.
"""
from __future__ import annotations

import argparse
import json
from typing import Callable

import numpy as np

Ease = Callable[[np.ndarray], np.ndarray]
EASE: dict[str, Ease] = {
    "linear": lambda x: x,
    "step": lambda x: np.where(x >= 1.0, 1.0, 0.0),
    "in_out": lambda x: 0.5 - 0.5 * np.cos(np.pi * x),
    "in": lambda x: 1.0 - np.cos(np.pi * x / 2.0),
    "out": lambda x: np.sin(np.pi * x / 2.0),
    "in_quad": lambda x: x * x,
    "out_quad": lambda x: 1.0 - (1.0 - x) ** 2,
    "in_cubic": lambda x: x ** 3,
    "out_cubic": lambda x: 1.0 - (1.0 - x) ** 3,
    "out_back": lambda x: 1.0 + 2.70158 * (x - 1.0) ** 3 + 1.70158 * (x - 1.0) ** 2,
    "in_back": lambda x: 2.70158 * x ** 3 - 1.70158 * x ** 2,
}


def channel(pose: dict, bone: str, kind: str) -> np.ndarray:
    v = pose.get(bone)
    if v is None:
        return np.zeros(3)
    if isinstance(v, list):
        return np.array(v if kind == "rotation" else [0, 0, 0], dtype=float)
    return np.array(v.get(kind, [0, 0, 0]), dtype=float)


def keyed(clip: dict, scale: float) -> tuple[list[float], list[str], list[dict]]:
    keys = sorted(clip["keys"], key=lambda k: k["t"])
    return [k["t"] * scale for k in keys], [k.get("ease", "in_out") for k in keys], [k.get("pose", {}) for k in keys]


def curve(times: list[float], eases: list[str], poses: list[dict], bone: str, kind: str,
          ts: np.ndarray) -> np.ndarray:
    """The bone's keyed values at times ts, (len(ts), 3): each key eased toward the next by the next key's easing."""
    vals = np.array([channel(p, bone, kind) for p in poses])
    out = np.repeat(vals[:1], len(ts), axis=0)
    for i in range(1, len(times)):
        seg = (ts > times[i - 1]) & (ts <= times[i])
        if seg.any():
            span = times[i] - times[i - 1]
            x = np.ones(seg.sum()) if span <= 0 else (ts[seg] - times[i - 1]) / span
            out[seg] = vals[i - 1] + (vals[i] - vals[i - 1]) * EASE[eases[i]](x)[:, None]
    out[ts > times[-1]] = vals[-1]
    return out


def chain(parents: dict[str, str | None], bone: str) -> list[str]:
    out = []
    while bone is not None:
        out.append(bone)
        bone = parents.get(bone)
    return out


def bake_clip(name: str, clip: dict, springs: dict, parents: dict[str, str | None], fps: int) -> dict:
    scale = 60.0 / clip["bpm"] if "bpm" in clip else 1.0
    length = clip["beats"] * scale if "beats" in clip else clip["length"]
    times, eases, poses = keyed(clip, scale)
    loop = clip.get("loop", False)
    n = int(round(length * fps))
    grid = np.arange(n + 1) / fps
    bones = sorted({b for p in poses for b in p})
    out: dict[str, dict] = {}
    for bone in bones:
        for kind in ("rotation", "position"):
            vals = curve(times, eases, poses, bone, kind, grid)
            if np.abs(vals).max() > 1e-6:
                out.setdefault(bone, {})[kind] = vals
    # Springs: each sprung bone trails the summed keyed rotation of its driver's chain.
    sub = 12
    dt = 1.0 / (fps * sub)
    for bone, spec in springs.items():
        if spec.get("only") and name not in spec["only"]:
            continue
        drivers = chain(parents, spec["driver"])
        fine = np.minimum(np.arange(n * sub + 1) * dt, length)
        drive = sum(curve(times, eases, poses, d, "rotation", fine) for d in drivers)
        acc = np.gradient(np.gradient(drive, dt, axis=0), dt, axis=0)
        k, c, g = spec.get("stiffness", 120.0), spec.get("damping", 9.0), spec.get("gain", 0.1)
        limit = spec.get("limit", 25.0)
        axes = np.array(spec.get("axes", [1, 1, 1]), dtype=float)
        s, vel = np.zeros(3), np.zeros(3)
        offsets = np.zeros((len(fine), 3))
        for _ in range(3 if loop is True else 1):
            for i in range(len(fine)):
                force = -k * s - c * vel - g * acc[i]
                vel += force * dt
                s += vel * dt
                offsets[i] = limit * np.tanh(s / limit) * axes
        if np.abs(offsets).max() < 0.05:
            continue
        rot = out.setdefault(bone, {}).get("rotation")
        if rot is None:
            rot = curve(times, eases, poses, bone, "rotation", grid)
        out[bone]["rotation"] = rot + offsets[::sub][: n + 1]
    bones_json = {}
    for bone, chans in sorted(out.items()):
        bones_json[bone] = {kind: {f"{grid[i]:.4g}": [round(float(c), 3) for c in vals[i]] for i in range(n + 1)}
                            for kind, vals in chans.items()}
    return {"loop": "hold_on_last_frame" if loop == "hold" else bool(loop), "animation_length": round(length, 4),
            "bones": bones_json}


def bake(choreo: dict, geo: dict) -> dict:
    """Every clip of a choreography, as GeckoLib's {"animation.<model>.<clip>": clip}."""
    parents = {b["name"]: b.get("parent") for b in geo["bones"]}
    unknown = {b for c in choreo["clips"].values() for k in c["keys"] for b in k.get("pose", {})} - set(parents)
    unknown |= {b for b in choreo.get("springs", {})} - set(parents)
    if unknown:
        raise SystemExit(f"bones not in the model: {sorted(unknown)}")
    fps = choreo.get("fps", 20)
    return {f"animation.{choreo['model']}.{name}": bake_clip(name, clip, choreo.get("springs", {}), parents, fps)
            for name, clip in choreo["clips"].items()}


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("choreo")
    ap.add_argument("model")
    ap.add_argument("out")
    args = ap.parse_args()
    with open(args.choreo) as f:
        choreo = json.load(f)
    with open(args.model) as f:
        geo = json.load(f)["minecraft:geometry"][0]
    with open(args.out, "w") as f:
        json.dump({"format_version": "1.8.0", "animations": bake(choreo, geo)}, f, indent=1)
    print("wrote", args.out)


if __name__ == "__main__":
    main()
