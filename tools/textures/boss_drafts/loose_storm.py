#!/usr/bin/env python3
"""The Gale Orrery's storm, loose: its model (``loose_storm.geo.json``) and its clips (``loose_storm.choreo.json``).

``gale_orrery_rig.py`` and ``gale_orrery_choreo.py`` write them with the Orrery's own; ``bosses.py`` bakes them.

Ian, 2026-12-03: "The storm should run loose when the glass is broken", then "the loose storm needs more rain and
lightning fluidity" (#2043). The cloud is the glass's thundercloud grown wider than a cart, about 4 blocks across:

- ``storm`` holds its puffs, which heave and drift each on its own beat, and the strike's two stepped forks
  (``lightning``, shown as a bolt lands; Exile Frontier's ``LooseStormGeoModel``).
- ``crawlers``: anvil crawlers, stepped bolts running along the cloud's underside. Each is a chain of segments
  (``crawl_N_M``) that light one after another, so a short bright worm crawls across the cloud's belly.
- ``flicks``: short bolts on the cloud's flanks that snap on for two or three frames, as the storm glass's crackle
  does (#2003). The crackle clip plays both, and the model shows more of them while a strike gathers.
- ``rain``: a lattice of streaks from the cloud's base down past the ground, one sheet (``rain_sheet``) falling a row
  a loop, so it reads as steady rain; the ground hides what falls past it, and the entity splashes where it lands.

The entity's feet are at y 0; the cloud hangs 14 to 42 px up.
"""
from __future__ import annotations

import math
import os
import random
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube  # noqa: E402

PUFFS = [((0, 27, 0), 18), ((-15, 25, 4), 14), ((15, 26, -3), 14), ((-5, 32, -9), 12), ((6, 33, 8), 12),
         ((-24, 21, -5), 9), ((24, 22, 6), 9), ((3, 19, -13), 10), ((-4, 19, 12), 10)]
# The strike's forks, stepped: (x, z) and the heights each run drops through, jogging sideways between them.
FORKS = [((-8, 2), [(-8, 12, 7), (-11, 7, 2), (-7, 2, -4), (-10, -4, -9)]),
         ((9, -3), [(9, 12, 8), (12, 8, 3), (8, 3, -4)])]
CRAWLERS, CRAWL_STEPS = 4, 7
FLICKS = 6
BOLT = 1.0
# The rain: streaks RAIN_STREAK px long, a row every RAIN_ROW px down each column, from the cloud's base to RAIN_SPAN
# below it (9 blocks: the cloud hangs 7 over whoever it follows, and the ground hides what falls past it), and one row
# more hidden in the cloud, so columns stand only under the cloud's thick middle; the sheet falls a row each RAIN_LOOP
# seconds (5 blocks a second), and the loop's restart is the only place it jumps, where every row is back in its place.
RAIN_SPAN, RAIN_ROW, RAIN_STREAK, RAIN_COLUMNS, RAIN_LOOP = 144.0, 16.0, 6.0, 40, 0.2
FPS = 20


def _bone(geo: dict, name: str, parent: str, pivot, cubes: list[dict]) -> None:
    geo["bones"].append({"name": name, "parent": parent, "pivot": [float(v) for v in pivot], "cubes": cubes})


def underside(x: float, z: float) -> float | None:
    """The cloud's lowest face over (x, z), in model px, or None where no puff covers it."""
    span = cloud_span(x, z)
    return span[0] if span else None


def cloud_span(x: float, z: float) -> tuple[float, float] | None:
    """The cloud's lowest and highest faces over (x, z), in model px, or None where no puff covers it."""
    low = high = None
    for (cx, cy, cz), b in PUFFS:
        e = max(2, round(b / 4))
        if abs(x - cx) <= b / 2 and abs(z - cz) <= b / 2:
            low = cy - (b + e) / 2 if low is None else min(low, cy - (b + e) / 2)
            high = cy + (b + e) / 2 if high is None else max(high, cy + (b + e) / 2)
    return None if low is None else (low, high)


def stepped(points: list[tuple[float, float, float]], thick: float = BOLT) -> list[dict]:
    """A bolt through ``points``: level along x to the next corner, then along z, then up or down to its height."""
    out = []
    for (x0, y0, z0), (x1, y1, z1) in zip(points, points[1:]):
        if x1 != x0:
            out.append(cube(((x0 + x1) / 2, y0, z0), (abs(x1 - x0) + thick, thick, thick)))
        if z1 != z0:
            out.append(cube((x1, y0, (z0 + z1) / 2), (thick, thick, abs(z1 - z0) + thick)))
        if y1 != y0:
            out.append(cube((x1, (y0 + y1) / 2, z1), (thick, abs(y1 - y0) + thick, thick)))
    return out


def crawl_paths(rng: random.Random) -> list[list[tuple[float, float, float]]]:
    """Each crawler's corners: a wandering walk under the cloud's belly, a pixel beneath it, never off its edge."""
    paths = []
    while len(paths) < CRAWLERS:
        x, z = rng.uniform(-18, 18), rng.uniform(-8, 8)
        if underside(x, z) is None:
            continue
        path = [(round(x), underside(x, z) - 1.0, round(z))]
        heading = rng.uniform(0, 2 * math.pi)
        for _ in range(CRAWL_STEPS * 3):
            if len(path) > CRAWL_STEPS:
                break
            heading += rng.uniform(-0.9, 0.9)
            nx, nz = round(x + 5 * math.cos(heading)), round(z + 5 * math.sin(heading))
            if underside(nx, nz) is None or (nx, nz) == (path[-1][0], path[-1][2]):
                heading += math.pi / 2
                continue
            x, z = nx, nz
            path.append((x, underside(x, z) - 1.0, z))
        if len(path) == CRAWL_STEPS + 1:
            paths.append(path)
    return paths


def flick_paths(rng: random.Random) -> list[list[tuple[float, float, float]]]:
    """Short forks out of the cloud's flanks, three corners each, stepping down and out from a puff's side."""
    paths = []
    for i in range(FLICKS):
        (cx, cy, cz), b = PUFFS[1 + i % (len(PUFFS) - 1)]
        side = 1 if i % 2 else -1
        x0, z0 = cx + side * (b / 2 + 0.5), cz + rng.choice((-2, 0, 2))
        y0 = cy - rng.choice((0, 2))
        x1, y1, z1 = x0 + side * rng.choice((2, 3)), y0 - rng.choice((3, 4)), z0 + rng.choice((-2, 2))
        x2, y2, z2 = x1 + side * rng.choice((1, 2)), y1 - rng.choice((3, 5)), z1 + rng.choice((-1, 1))
        paths.append([(x0, y0, z0), (x1, y1, z1), (x2, y2, z2)])
    return paths


def model() -> dict:
    """The loose storm's geometry (``loose_storm.geo.json``)."""
    rng = random.Random(2043)
    geo = {"description": {"identifier": "geometry.exile_frontier.loose_storm", "texture_width": 16,
                           "texture_height": 16, "visible_bounds_width": 5, "visible_bounds_height": 8,
                           "visible_bounds_offset": [0, -1.5, 0]},
           "bones": [{"name": "root", "pivot": [0, 0, 0]}]}
    _bone(geo, "storm", "root", (0, 26, 0), [])
    for i, (c, b) in enumerate(PUFFS):
        e = max(2, round(b / 4))
        _bone(geo, f"puff_{i}", "storm", c, [cube(c, (b + e, b, b)), cube(c, (b, b + e, b)), cube(c, (b, b, b + e))])
    forks = []
    for (_, z), runs in FORKS:
        for i, (x, top, bottom) in enumerate(runs):
            forks.append(cube((x, (top + bottom) / 2, z), (1.5, top - bottom + 1.5, 1.5)))
            if i + 1 < len(runs):
                nx = runs[i + 1][0]
                forks.append(cube(((x + nx) / 2, bottom, z), (abs(nx - x) + 1.5, 1.5, 1.5)))
    _bone(geo, "lightning", "storm", (0, 12, 0), forks)
    _bone(geo, "crawlers", "storm", (0, 26, 0), [])
    for i, path in enumerate(crawl_paths(rng)):
        for j in range(CRAWL_STEPS):
            _bone(geo, f"crawl_{i}_{j}", "crawlers", path[j], stepped(path[j:j + 2]))
    _bone(geo, "flicks", "storm", (0, 26, 0), [])
    for i, path in enumerate(flick_paths(rng)):
        _bone(geo, f"flick_{i}", "flicks", path[0], stepped(path))
    _bone(geo, "rain", "root", (0, 14, 0), [])
    streaks, columns = [], 0
    while columns < RAIN_COLUMNS:
        a, r = rng.uniform(0, 2 * math.pi), 22 * math.sqrt(rng.random())
        x, z = round(r * math.cos(a) * 2) / 2, round(0.7 * r * math.sin(a) * 2) / 2
        span = cloud_span(x, z)
        if span is None or span[1] - span[0] < RAIN_ROW + RAIN_STREAK + 1:
            continue  # too thin here to hide the row that falls into view
        columns += 1
        base, phase = span[0], rng.uniform(0, RAIN_ROW)
        k = -1  # the row at -1 starts hidden in the cloud and falls into view
        while RAIN_ROW * k + phase < RAIN_SPAN:
            top = base + 0.5 - phase - k * RAIN_ROW
            streaks.append(cube((x, top - RAIN_STREAK / 2, z), (0.5, RAIN_STREAK, 0.5)))
            k += 1
    _bone(geo, "rain_sheet", "rain", (0, 14, 0), streaks)
    return {"format_version": "1.12.0", "minecraft:geometry": [geo]}


# Beside the Orrery's own in gale_orrery.materials.json, whose storm and lightning the cloud shares.
MATERIALS = {
    "crawlers": {"material": "resonance", "finish": ["glow"]},
    "flicks": {"material": "resonance", "finish": ["glow"]},
    "rain": {"material": "glass", "finish": ["clear"]},
}


def _key(t: float, pose: dict, ease: str = "linear") -> dict:
    return {"t": round(t, 4), "ease": ease, "pose": pose}


def _churn(length: float = 24.0, step: float = 0.2) -> list[dict]:
    """Each puff drifts round a small ellipse and swells and settles on beats of its own (4, 6, 8 or 12 s), sampled
    as true sines, while the whole cloud turns once: a slow roil rather than a bob."""
    keys = []
    periods = (4.0, 6.0, 8.0, 12.0)
    for n in range(int(round(length / step)) + 1):
        t = min(length, n * step)
        pose: dict = {"storm": {"rotation": [0.0, round(360.0 * t / length, 3), 0.0]}}
        for i in range(len(PUFFS)):
            w = 2 * math.pi * t / periods[i % 4]
            ph = i * 1.7
            pose[f"puff_{i}"] = {
                "position": [round(1.4 * math.cos(w + ph), 3), round(1.2 * math.sin(w + ph * 0.5), 3),
                             round(1.0 * math.sin(w + ph), 3)],
                "scale": [round(1.0 + 0.06 * math.sin(w * 0.5 + ph), 3)] * 3}
        keys.append(_key(t, pose))
    return keys


def _lit_crackle(length: float, rng: random.Random) -> dict[str, list[bool]]:
    """Frame by frame, which crawler segments and flicks are lit over one loop."""
    frames = int(round(length * FPS))
    lit = {f"crawl_{i}_{j}": [False] * frames for i in range(CRAWLERS) for j in range(CRAWL_STEPS)}
    lit.update({f"flick_{i}": [False] * frames for i in range(FLICKS)})
    # Two crawls a crawler a loop, spread round it: the head moves a segment every two frames, each segment burning
    # four, so about two are lit at once; every other crawl runs the chain backwards.
    for i in range(CRAWLERS):
        for c in range(2):
            start = int(frames * (i / CRAWLERS + c / 2) + rng.randrange(0, 6)) % frames
            order = range(CRAWL_STEPS) if (i + c) % 2 == 0 else reversed(range(CRAWL_STEPS))
            for step, j in enumerate(order):
                for f in range(4):
                    lit[f"crawl_{i}_{j}"][(start + 2 * step + f) % frames] = True
    # Flicks: snap on for 2 or 3 frames, never two at once, never the same twice running.
    last, f = -1, 0
    while f < frames - 3:
        if rng.random() < 0.18:
            i = rng.choice([k for k in range(FLICKS) if k != last])
            dur = rng.choice((2, 2, 3))
            for k in range(dur):
                lit[f"flick_{i}"][f + k] = True
            last, f = i, f + dur + 2
        else:
            f += 1
    return lit


def _crackle(length: float = 4.0) -> dict:
    """The storm's electricity (4 s loop on its own controller, sped up while a strike gathers): each bone a track
    of steps between dark (scale 0) and lit."""
    tracks = {}
    for bone, lit in _lit_crackle(length, random.Random(2043)).items():
        keys = [_key(0.0, {"scale": [1.0 if lit[0] else 0.0] * 3}, "step")]
        for f in range(1, len(lit)):
            if lit[f] != lit[f - 1]:
                keys.append(_key(f / FPS, {"scale": [1.0 if lit[f] else 0.0] * 3}, "step"))
        keys.append(_key(length, {"scale": [1.0 if lit[0] else 0.0] * 3}, "step"))
        tracks[bone] = keys
    return {"length": length, "loop": True, "tracks": tracks}


def choreo() -> dict:
    """The loose storm's clips: its churn (24 s), its rain (a row's fall) and its crackle (4 s), each on a controller
    of its own (``LooseStormEntity``)."""
    rain = {"rain_sheet": [_key(0.0, {"position": [0.0, 0.0, 0.0]}),
                           _key(RAIN_LOOP, {"position": [0.0, -RAIN_ROW, 0.0]})]}
    return {"model": "loose_storm", "fps": FPS, "clips": {
        "idle": {"length": 24.0, "loop": True, "keys": _churn()},
        "rain": {"length": RAIN_LOOP, "loop": True, "tracks": rain},
        "crackle": _crackle()}}
