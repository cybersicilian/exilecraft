#!/usr/bin/env python3
"""A segmented body that follows a path, for rig clips: a worm that dives, breaches or coils, each ring going where
the one ahead of it went (the clip-side twin of Exile Frontier's SpinePath, which places the same bones in game).

    from geo_spine import Turtle, Chain, layer

``Turtle(start, legs, yaw0=0, pitch0=0)`` is a path from ``start`` heading forward (-z, or turned by ``yaw0`` and
``pitch0``), each leg ``(length, yaw, pitch)`` turning
evenly by ``yaw`` degrees (toward +x) and ``pitch`` (up) over its length; behind the start it runs straight back, so a
body laid along it from any point is whole. ``at(s)`` is the point ``s`` model pixels along it.

``Chain(geo, links, head)`` reads a chain of bones from a model: ``links`` front to back, each the parent of the next,
the first hanging from the root at the lead point; ``head`` (optional) hangs from the root there too, facing forward.
``pose(path, s)`` lays the chain with its lead point at ``path.at(s)``: the root moved there, every link turned so the
line to the next pivot lies along the path, the head turned along the path ahead. Rotations come out in GeckoLib's
Euler angles (``geo_preview.rot``), each link's relative to its parent, so the pose bakes like any key.

``layer(*poses)`` adds poses channel by channel (rotations and moves add, scales multiply), so a stretch, a swell or a
twitch rides on top of a laid spine.
"""
from __future__ import annotations

import math

import numpy as np

from geo_preview import rot

Vec = np.ndarray


def heading(yaw: float, pitch: float) -> Vec:
    """Forward for a turtle turned ``yaw`` toward +x and ``pitch`` up (degrees): -z at rest."""
    y, p = math.radians(yaw), math.radians(pitch)
    return np.array([math.cos(p) * math.sin(y), math.sin(p), -math.cos(p) * math.cos(y)])


class Turtle:
    def __init__(self, start, legs: list[tuple[float, float, float]], step: float = 1.0, yaw0: float = 0.0,
                 pitch0: float = 0.0):
        pts, yaw, pitch = [np.array(start, dtype=float)], yaw0, pitch0
        self.start = heading(yaw0, pitch0)
        for length, dyaw, dpitch in legs:
            n = max(1, int(round(length / step)))
            for _ in range(n):
                yaw += dyaw / n / 2
                pitch += dpitch / n / 2
                pts.append(pts[-1] + heading(yaw, pitch) * (length / n))
                yaw += dyaw / n / 2
                pitch += dpitch / n / 2
        self.points = np.array(pts)
        seg = np.linalg.norm(np.diff(self.points, axis=0), axis=1)
        self.s = np.concatenate([[0.0], np.cumsum(seg)])
        self.end = heading(yaw, pitch)

    def at(self, s: float) -> Vec:
        if s <= 0:
            return self.points[0] + self.start * s
        if s >= self.s[-1]:
            return self.points[-1] + self.end * (s - self.s[-1])
        i = int(np.searchsorted(self.s, s)) - 1
        u = (s - self.s[i]) / max(1e-9, self.s[i + 1] - self.s[i])
        return self.points[i] * (1 - u) + self.points[i + 1] * u


def angles(u: Vec) -> tuple[float, float]:
    """The (x, y) Euler turn that points a bone's +z along ``u``."""
    u = u / np.linalg.norm(u)
    return math.degrees(math.asin(max(-1.0, min(1.0, u[1])))), math.degrees(math.atan2(u[0], u[2]))


def euler(m: np.ndarray) -> list[float]:
    """GeckoLib Euler angles (``geo_preview.rot``) for a rotation matrix."""
    b = math.asin(max(-1.0, min(1.0, -m[2, 0])))
    a = math.atan2(m[2, 1], m[2, 2])
    c = math.atan2(m[1, 0], m[0, 0])
    return [round(-math.degrees(a), 3), round(math.degrees(b), 3), round(-math.degrees(c), 3)]


def align(rest: Vec, target: Vec) -> np.ndarray:
    return rot(*angles(target), 0) @ rot(*angles(rest), 0).T


class Chain:
    def __init__(self, geo: dict, links: list[str], head: str | None = None, tail: float = 40.0, lead: float = 60.0):
        bones = {b["name"]: b for b in geo["bones"]}
        self.links, self.head, self.lead = links, head, lead
        self.pivots = [np.array(bones[n]["pivot"], dtype=float) for n in links]
        ends = self.pivots[1:] + [self.pivots[-1] + np.array([0.0, 0.0, tail])]
        # Each link lies along +z at rest (a tapering body drops its pivots a little; that drop rides along as is).
        self.rest = [np.array([0.0, 0.0, e[2] - p[2]]) for p, e in zip(self.pivots, ends)]
        self.d = np.concatenate([[0.0], np.cumsum([np.linalg.norm(r) for r in self.rest])])

    def pose(self, path: Turtle, s: float, root: str = "root") -> dict:
        out: dict = {root: {"rotation": [0, 0, 0], "position": [round(float(c), 3) for c in path.at(s) - self.pivots[0]]}}
        above = np.eye(3)
        for i, name in enumerate(self.links):
            world = align(self.rest[i], path.at(s - self.d[i + 1]) - path.at(s - self.d[i]))
            out[name] = {"rotation": euler(above.T @ world)}
            above = world
        if self.head:
            out[self.head] = {"rotation": euler(align(np.array([0.0, 0.0, 1.0]), path.at(s) - path.at(s + self.lead)))}
        return out


def layer(*poses: dict) -> dict:
    out: dict = {}
    for pose in poses:
        for name, v in pose.items():
            v = v if isinstance(v, dict) else {"rotation": v}
            have = out.setdefault(name, {})
            for ch in ("rotation", "position"):
                if ch in v:
                    have[ch] = [round(a + b, 3) for a, b in zip(have.get(ch, [0, 0, 0]), v[ch])]
            if "scale" in v:
                have["scale"] = [round(a * b, 3) for a, b in zip(have.get("scale", [1, 1, 1]), v["scale"])]
    return out
