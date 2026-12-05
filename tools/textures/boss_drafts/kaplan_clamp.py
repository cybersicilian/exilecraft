#!/usr/bin/env python3
"""Kaplan's charcoal clamp, for ``kaplan_rig.py`` (docs/bosses/23-kaplan.md, Model; the sheet,
``docs/art/kaplans-keep/concept_kaplan.png``): a beehive dome of packed earth on his back, wider than his arms, rising
from his belt to over his hood, bound in three iron hoops, turf on its ledges, embers glowing in its seams, soot-black
clods standing out of it, three vents on its crown, and the burning stack inside.

The dome is the back of a ball of semi-axes ``A`` across, ``B`` up and ``C`` back, its middle on the plane ``FRONT``,
just behind where his raised arms and pauldrons pass. It is cut into slabs by equal steps of latitude, so each step in
is about as deep as it is tall and the ball reads round from every side. A slab is a quarter ellipse in plan, stepped
as ``TIERS`` of boxes whose corners lie on the ellipse; the narrowest tier comes forward to his back (and over his
shoulders to behind his hood), so the dome sits on him with no gap. The right half of each layer wears the left half's
skin (``same``), so the earth costs half its boxes on the sheet.

The clamp bone turns back the torso's stoop about the torso's own pivot, so the dome stands level and every number here
is where it stands at rest. Phase 3 sheds the cap and the middle layer, leaving the base up to the equator with the
fire showing over it; phase 4 sheds the base (``KaplanGeoModel``).
"""
from __future__ import annotations

import math
import random

from geo_build import cube
from geo_rig import bone

CY, A, B, C = 225.0, 106.0, 76.0, 72.0  # the ball's middle height and its semi-axes across, up and back
# The dome's middle plane, just behind his stooped back: in the torso's own frame (the clamp turns with it) it stands
# 33 px behind his shoulder line at shoulder height, clear of a raised pauldron's corner (30 px).
FRONT = 14.0
TIERS = [(0.38, 0.93), (0.66, 0.75), (0.86, 0.51), (0.99, 0.18)]  # each tier's (half width, depth) on the unit circle
LATITUDES = [-72, -60, -48, -36, -24, -12, 0, 12, 24, 36, 48, 60, 90]  # slab boundaries, degrees
LAYERS = [("clamp_base", -72, 0), ("clamp_mid", 0, 36), ("clamp_cap", 36, 90)]  # (bone, from, to): what each phase sheds
HOOPS = [-48, 0, 36]  # the latitude of the foot of each hooped slab, ground up
RIVET = 14.0  # a hoop's rivets, about this far apart
VENTS = [(-34.0, 1), (0.0, 0), (34.0, 1)]  # (x, slabs down from the crown) of each vent


def half(v: float) -> float:
    return round(v * 2) / 2


def slabs() -> list[tuple[float, float, float, str]]:
    """Every slab ground up: (foot y, top y, share of the ball's width at its middle, layer)."""
    out = []
    for p, q in zip(LATITUDES, LATITUDES[1:]):
        layer = next(name for name, lo, hi in LAYERS if lo <= p < hi)
        out.append((half(CY + B * math.sin(math.radians(p))), half(CY + B * math.sin(math.radians(q))),
                    math.cos(math.radians((p + q) / 2)), layer))
    return out


def plan(foot: float, share: float) -> list[tuple[float, float, float]]:
    """A slab's tiers in plan, narrowest first: (half width, front z, back z). A tier too thin to show is left out."""
    out: list[tuple[float, float, float]] = []
    for i, (sx, sz) in enumerate(TIERS):
        w, back = half(A * sx * share), half(FRONT + C * sz * share)
        front = FRONT
        if out and (w - out[-1][0] < 3.0 or back - front < 3.0):
            continue
        out.append((w, front, back))
    return out


def hoop(tiers: list[tuple[float, float, float]], y: float) -> list[dict]:
    """An iron band round a slab, as on the sheet: a strip along every face its tiers show (back, front and the steps'
    sides), on both halves, with square rivets along its back runs."""
    t, h = 4.0, 8.0  # the band's thickness and height
    strips, rivets = [], []
    inner = 0.0
    for i, (w, front, back) in enumerate(tiers):
        nxt = tiers[i + 1] if i + 1 < len(tiers) else None
        strips += [((inner + w) / 2, back + t / 2, w - inner + t, t), ((inner + w) / 2, front - t / 2, w - inner + t, t)]
        if nxt is None:
            strips.append((w + t / 2, (front + back) / 2, t, back - front + t))
        else:
            if back > nxt[2]:
                strips.append((w + t / 2, (back + nxt[2]) / 2, t, back - nxt[2]))
            if nxt[1] > front:
                strips.append((w + t / 2, (front + nxt[1]) / 2, t, nxt[1] - front))
        count = int((w - inner) // RIVET)
        rivets += [(inner + (w - inner) * (k + 0.5) / count, back + t + 0.5) for k in range(count)]
        inner = w
    return ([cube((s * x, y, z), (sx, h, sz)) for x, z, sx, sz in strips for s in (1, -1)]
            + [cube((s * x, y, z), (3, 3, 1)) for x, z in rivets for s in (1, -1)])


def faces(tiers: list[tuple[float, float, float]]) -> list[tuple[str, float, float, float]]:
    """The outer faces a slab shows, for things set on them: ("back", x from, x to, z) runs and ("side", z from, z to,
    x) runs, on the left half."""
    out = []
    inner = 0.0
    for i, (w, front, back) in enumerate(tiers):
        out.append(("back", inner, w, back))
        below = tiers[i + 1][2] if i + 1 < len(tiers) else front
        out.append(("side", below, back, w))
        inner = w
    return out


def dressing(rng: random.Random, tiers, foot: float, top: float, above) -> tuple[list[dict], list[dict], list[dict]]:
    """A slab's turf (on the ledge the next slab up leaves, upper half only), its glowing seams (at its foot) and its
    soot-black clods (standing out of its faces), placed by ``rng`` on either half."""
    turf, seams, clods = [], [], []
    runs = [f for f in faces(tiers) if (f[2] - f[1]) >= 8.0]
    for _ in range(3):  # glowing gaps where it meets the slab below, as on the sheet
        kind, lo, hi, at = rng.choice(runs)
        s = rng.choice((1, -1))
        length = min(hi - lo - 2.0, rng.uniform(12.0, 26.0))
        mid = rng.uniform(lo + length / 2 + 1, hi - length / 2 - 1)
        y = foot + 2.0
        seams.append(cube((s * mid, y, at + 0.25), (length, 3.0, 0.5)) if kind == "back"
                     else cube((s * (at + 0.25), y, mid), (0.5, 3.0, length)))
    for _ in range(2 if top - foot >= 12.0 else 0):
        kind, lo, hi, at = rng.choice(runs)
        s = rng.choice((1, -1))
        size = min(rng.choice((8.0, 10.0, 12.0)), hi - lo - 2.0, top - foot - 4.0)
        mid = rng.uniform(lo + size / 2 + 1, hi - size / 2 - 1)
        y = rng.uniform(foot + size / 2 + 1, top - size / 2 - 1)
        clods.append(cube((s * mid, y, at + 1.0), (size, size * 0.75, 4.0)) if kind == "back"
                     else cube((s * (at + 1.0), y, mid), (4.0, size * 0.75, size)))
    if above is not None:
        nxt = above
        ledges = [("back", 0.0, min(nxt[0][0], tiers[0][0]), nxt[0][2], tiers[0][2]),
                  ("side", tiers[-1][1], tiers[-1][2], nxt[-1][0], tiers[-1][0])]
        for kind, lo, hi, near, far in ledges:
            if far - near < 3.0 or hi - lo < 8.0:
                continue
            s = rng.choice((1, -1))
            span = min(hi - lo - 2.0, rng.uniform(10.0, 18.0))
            mid = rng.uniform(lo + span / 2, hi - span / 2)
            if kind == "back":
                turf.append(cube((s * mid, top + 0.75, (near + far) / 2), (span, 1.5, far - near)))
            else:
                turf.append(cube((s * (near + far) / 2, top + 0.75, mid), (far - near, 1.5, span)))
    return turf, seams, clods


def clamp() -> list[dict]:
    """The clamp's bones: its level frame on the torso, its three layers (each two shared halves with their turf, seams
    and clods), the hoops, the vents and the fire."""
    stoop = 15.0
    out = [bone("clamp", "torso", (0, 150, 0), [], rotation=(-stoop, 0, 0))]  # set level on his stooped back
    rng = random.Random(2067)
    all_slabs = slabs()
    plans = [plan(foot, share) for foot, _, share, _ in all_slabs]
    parts: dict[str, dict[str, list[dict]]] = {name: {"left": [], "right": [], "turf": [], "seams": [], "clods": []}
                                               for name, _, _ in LAYERS}
    for k, ((foot, top, share, layer), tiers) in enumerate(zip(all_slabs, plans)):
        y, h = (foot + top) / 2, top - foot
        for w, front, back in tiers:
            for side, s in (("left", 1), ("right", -1)):
                parts[layer][side].append(cube((s * w / 2, y, (front + back) / 2), (w, h, back - front)))
        above = plans[k + 1] if k + 1 < len(plans) and LATITUDES[k] >= 0 else None
        turf, seams, clods = dressing(rng, tiers, foot, top, above)
        parts[layer]["turf"] += turf
        parts[layer]["seams"] += seams
        parts[layer]["clods"] += clods
    for name, lo, _ in LAYERS:
        foot = half(CY + B * math.sin(math.radians(lo)))
        out.append(bone(name, "clamp", (0, foot, FRONT), []))
        for part, cubes in parts[name].items():
            if cubes:
                out.append(bone(f"{name}_{part}", name, (0, foot, FRONT), cubes))
    for i, lat in enumerate(HOOPS):
        k = LATITUDES.index(lat)
        foot, top, _, layer = all_slabs[k]
        out.append(bone(f"hoop_{i}", layer, (0, (foot + top) / 2, FRONT), hoop(plans[k], (foot + top) / 2)))
    crown = len(all_slabs) - 1
    for i, (x, down) in enumerate(VENTS):
        k = crown - down
        top = all_slabs[k][1]
        tiers = plans[k]
        z = (tiers[0][1] + tiers[0][2]) / 2 if down == 0 else half((FRONT + tiers[1][2]) / 2 + 4)
        out.append(bone(f"vent_{i}", "clamp_cap", (x, top, z), [cube((x, top + 9, z), (14, 18, 14))]))
        out.append(bone(f"vent_{i}_glow", f"vent_{i}", (x, top + 18, z), [cube((x, top + 18.25, z), (9, 0.5, 9))]))
    out.append(bone("fire", "clamp", (0, 204, 45), [  # the burning stack: a glowing heart and its tongues
        cube((0, 228, 45), (84, 40, 54)), cube((-22, 258, 40), (18, 20, 18)), cube((18, 262, 50), (16, 28, 16)),
        cube((0, 254, 32), (14, 14, 14))]))
    out.append(bone("fire_logs", "fire", (0, 204, 45), [  # the stack's charred billets, showing once the earth is gone
        cube((0, 208, 22), (90, 12, 12)), cube((0, 208, 66), (90, 12, 12)), cube((-40, 220, 44), (12, 12, 52)),
        cube((40, 220, 44), (12, 12, 52)), cube((-14, 240, 44), (12, 12, 48)), cube((14, 242, 42), (12, 12, 44))]))
    return out


def materials(earth: dict, char: dict, turf: dict, glow: dict, iron: dict) -> dict:
    """The clamp's bones' looks (the right halves wear the left's skin)."""
    out = {"clamp": earth, "fire": {"material": "ember", "finish": ["glow", "hot"]},
           "fire_logs": {"material": "wood", "finish": ["soot"]}}
    for name, _, _ in LAYERS:
        out.update({name: earth, f"{name}_left": earth, f"{name}_right": {**earth, "same": f"{name}_left"},
                    f"{name}_turf": turf, f"{name}_seams": glow, f"{name}_clods": char})
    for i in range(len(HOOPS)):
        out[f"hoop_{i}"] = iron
    for i in range(len(VENTS)):
        out.update({f"vent_{i}": {"material": "blackened_iron", "finish": ["soot"]}, f"vent_{i}_glow": glow})
    return out
