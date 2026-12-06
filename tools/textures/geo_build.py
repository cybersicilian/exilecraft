#!/usr/bin/env python3
"""Building blocks for box models: rings, arcs and rods out of rotated cubes, in Bedrock geometry form.

    from geo_build import ring, rod

A curved part in a box model is a run of short straight bars, each turned to the curve's tangent (GeckoLib, like
Bedrock, takes any cube rotation). This keeps every curve smooth at any size, so an armillary's gimbals, a gale
ring's slabs or a pendulum's hoop are a few lines instead of hand-placed staircases. Angles are in the model file's
own axes as ``geo_preview.py`` draws them (GeckoLib's view in a mirror; see ``geo_preview.rot``).

``ring(centre, radius, thick, depth, plane, count, start, end, fill)``: ``count`` bars round an arc from ``start`` to
``end`` degrees (a whole ring by default) in ``plane`` "xy", "xz" or "yz" (the plane the ring lies in); ``thick``
is radial, ``depth`` across the plane; ``fill`` is the share of each bar's slot it covers (1 closes the ring, less
leaves gaps between slabs). ``rod(a, b, thick)``: one bar from point a to point b, turned to lie along it.
"""
from __future__ import annotations

import math

Vec = tuple[float, float, float]


def _r(v: float) -> float:
    return round(v, 3)


GRID = 0.5  # a texel on a 2x skin: every size is a whole number of texels, so box UVs land on the grid


def cube(centre: Vec, size: Vec, rotation: Vec = (0.0, 0.0, 0.0)) -> dict:
    """One cube centred on ``centre``, turned about its own centre; each side rounded to the texel grid."""
    size = tuple(max(GRID, round(s / GRID) * GRID) for s in size)
    out = {"origin": [_r(c - s / 2) for c, s in zip(centre, size)], "size": [_r(s) for s in size], "uv": [0, 0]}
    if any(abs(a) > 1e-9 for a in rotation):
        out["pivot"] = [_r(c) for c in centre]
        out["rotation"] = [_r(a) for a in rotation]
    return out


def ring(centre: Vec, radius: float, thick: float, depth: float, plane: str = "xy", count: int = 24,
         start: float = 0.0, end: float = 360.0, fill: float = 1.08) -> list[dict]:
    span = (end - start) / count
    length = 2.0 * radius * math.sin(math.radians(span) / 2.0) * fill
    cx, cy, cz = centre
    out = []
    for i in range(count):
        a = math.radians(start + span * (i + 0.5))
        u, v = radius * math.cos(a), radius * math.sin(a)
        turn = math.degrees(a) - 90.0
        if plane == "xy":   # in the x-y plane, turned about z (geo_preview's -z)
            out.append(cube((cx + u, cy + v, cz), (length, thick, depth), (0.0, 0.0, -turn)))
        elif plane == "xz":  # level, turned about y
            out.append(cube((cx + u, cy, cz + v), (length, depth, thick), (0.0, -turn, 0.0)))
        elif plane == "yz":  # upright, edge on to the front, turned about x
            out.append(cube((cx, cy + v, cz + u), (depth, thick, length), (turn, 0.0, 0.0)))
        else:
            raise ValueError(plane)
    return out


def rod(a: Vec, b: Vec, thick: float) -> dict:
    """A bar from a to b: a cube along z, turned by yaw (y) then pitch (x) to lie along the segment."""
    d = [q - p for p, q in zip(a, b)]
    length = math.sqrt(sum(c * c for c in d))
    yaw = math.degrees(math.atan2(d[0], d[2]))
    pitch = math.degrees(math.atan2(-d[1], math.hypot(d[0], d[2])))
    mid = tuple((p + q) / 2 for p, q in zip(a, b))
    return cube(mid, (thick, thick, length), (-pitch, yaw, 0.0))
