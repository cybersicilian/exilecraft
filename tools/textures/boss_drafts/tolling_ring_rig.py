#!/usr/bin/env python3
"""Build the Tolling Ring's drafts from its plan (docs/bosses/01-tolling-ring.md, Model and Animations): the crown of
bells (``tolling_ring``) and a bell broken loose (``tolling_bell``).

    python3 tools/textures/boss_drafts/tolling_ring_rig.py && python3 tools/textures/bosses.py

Writes ``tolling_ring.geo.json``, ``tolling_bell.geo.json``, ``tolling_ring.materials.json``, an empty
``tolling_ring.animation.json`` (every clip is choreographed) and both ``*.choreo.json`` beside this file, which
``bosses.py`` paints and bakes into the mod. Safe to run again. In model pixels, the tenor's ball at the feet:

- ``ring`` (pivot 0, 41, 0) turns once every 16 s in the idle, on the world clock, carrying everything below.
- ``hub`` 10 x 6 x 10 at 37 to 43 with four rivets; ``hub_window`` under it, Resonance light, pulses on the beat.
- ``sky_chain``: three open links rising from the hub to a snapped end, swaying a little.
- ``spoke_0..3`` out to the hoop at 0, 90, 180 and 270 degrees; ``hoop_0..7`` the octagon (apothem 38.6).
- ``bell_0..7`` hang from the hoop's corners (radius 41.8), each turned so its yoke lies along the hoop and it swings
  out and in. The bell is bronze, and the six that ever break carry glowing Resonance cracks; ``bell_N_yoke`` iron;
  ``bell_N_clapper`` hangs free in it, a pendulum (``CLAPPER``), so it lags each swing and knocks the lip;
  ``bell_N_glow`` its mouth, lit through a toll's tell.
- ``tenor`` hangs on two links under the hub: ``tenor_bell``, 20 across at the lip, and its clapper.

The clips: ``idle`` (16 s: the turn, a sway rippling round the hoop a beat apart, the tenor and chain drifting),
``toll`` (1.6 s, the impact at 1.0 s as the entity's telegraph times it: every bell draws back, then swings through
together and the crown dips), ``break_2`` and ``break_3`` (the bells that break in that phase snap and fall) and
``death`` (3 s: the bells drop one by one round the hoop, the hoop comes apart, the tenor falls last) and ``summon``
(its reveal, 16 beats of B01: it wakes out of a dead hang and tolls on beats 4 and 12). The loose bell
idles in a slow sway and lunges (0.6 s, then 0.4 s while its clapper rings down).
"""
from __future__ import annotations

import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube, ring, rod  # noqa: E402
from geo_preview import rot  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
BELLS = 8
CORNER = 41.8  # the hoop's corners, where the bells hang
APOTHEM = 38.6
HOOP_Y = 41.0
YOKE_TOP = 39.0
CRACKED = (0, 1, 2, 4, 5, 6)  # the bells that ever break (TollingRingBells): their bronze shows glowing cracks
BREAKS = {2: (0, 2, 4, 6), 3: (1, 5)}
BEAT = 0.5  # seconds: the idle's beat, one tick of the Ring's clock every 10 ticks
SUMMON_BPM = 138.0  # its reveal scene's clock (B01), 16 beats


def bone(name: str, parent: str | None, pivot, cubes: list[dict], rotation=None) -> dict:
    out = {"name": name, "pivot": [round(float(v), 3) for v in pivot]}
    if parent:
        out["parent"] = parent
    if rotation is not None:
        out["rotation"] = [round(float(v), 3) for v in rotation]
    if cubes:
        out["cubes"] = cubes
    return out


def link(centre, height: float, width: float, plane: str, bar: float = 1.5) -> list[dict]:
    """An open chain link standing upright, its loop in the x-y ``plane`` ("x") or the z-y one ("z")."""
    cx, cy, cz = centre
    side, end = (width - bar) / 2, (height - bar) / 2
    if plane == "x":
        return [cube((cx - side, cy, cz), (bar, height, bar)), cube((cx + side, cy, cz), (bar, height, bar)),
                cube((cx, cy + end, cz), (width, bar, bar)), cube((cx, cy - end, cz), (width, bar, bar))]
    return [cube((cx, cy, cz - side), (bar, height, bar)), cube((cx, cy, cz + side), (bar, height, bar)),
            cube((cx, cy + end, cz), (bar, bar, width)), cube((cx, cy - end, cz), (bar, bar, width))]


def bell_parts(x: float, z: float, top: float, loose: bool = False) -> dict[str, list[dict]]:
    """One bell around (x, z), its yoke's top at ``top``, the yoke along x (the plan's heights are for a top at 39)."""
    def y(v: float) -> float:
        return top - YOKE_TOP + v
    body = [cube((x, y(32), z), (6, 2, 6)), cube((x, y(29), z), (8, 4, 8)), cube((x, y(26.5), z), (9, 1, 9)),
            cube((x, y(24), z), (10, 4, 10)),
            cube((x, y(20.5), z - 6), (14, 3, 2)), cube((x, y(20.5), z + 6), (14, 3, 2)),
            cube((x - 6, y(20.5), z), (2, 3, 10)), cube((x + 6, y(20.5), z), (2, 3, 10))]
    if loose:  # the yoke snapped: a stub of it on the crown
        yoke = [cube((x, y(34.5), z), (2, 3, 2))]
    else:
        yoke = [cube((x, y(38), z), (10, 2, 3)), cube((x - 3, y(35), z), (2, 4, 2)), cube((x + 3, y(35), z), (2, 4, 2))]
    return {"body": body, "yoke": yoke,
            "clapper": [cube((x, y(19), z), (2, 4, 2)), cube((x, y(15.5), z), (4, 3, 4))],
            "glow": [cube((x, y(21.75), z), (10, 0.5, 10))]}


def yaw_along(angle: float) -> float:
    """The bone yaw (degrees, as GeckoLib turns it) that lays the bell's x axis along the hoop at ``angle``."""
    tangent = np.array([-math.sin(angle), 0.0, math.cos(angle)])
    for yaw in (-math.degrees(angle) - 90.0, math.degrees(angle) + 90.0):
        if abs(abs(float(rot(0, yaw, 0) @ np.array([1.0, 0, 0]) @ tangent)) - 1.0) < 1e-6:
            return yaw
    raise AssertionError("no yaw lays the yoke along the hoop")


def ring_model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []), bone("ring", "root", (0, HOOP_Y, 0), [])]
    bones.append(bone("hub", "ring", (0, 40, 0), [cube((0, 40, 0), (10, 6, 10))] +
                      [cube((sx * 4, 44, sz * 4), (2, 2, 2)) for sx in (-1, 1) for sz in (-1, 1)]))
    bones.append(bone("hub_window", "hub", (0, 37, 0), [cube((0, 36.75, 0), (6, 0.5, 6))]))
    chain = [((0, 48.5, 0), 7.5, 5, "x"), ((0, 54.5, 0), 7.5, 5, "z"), ((0, 59.75, 0), 5, 5, "x")]
    parent = "hub"
    for i, (at, h, w, plane) in enumerate(chain):
        cubes = link(at, h, w, plane)
        if i == len(chain) - 1:
            cubes = cubes[:3]  # the top link snapped: its upper end is gone
        bones.append(bone(f"chain_{i}", parent, (0, at[1] - h / 2 + 0.75, 0), cubes))
        parent = f"chain_{i}"
    for i in range(4):
        a = math.radians(i * 90)
        bones.append(bone(f"spoke_{i}", "ring", (0, 41.5, 0),
                          [rod((5 * math.cos(a), 41.5, 5 * math.sin(a)), (APOTHEM * math.cos(a), 41.5,
                                                                         APOTHEM * math.sin(a)), 3)]))
    for i, bar in enumerate(ring((0, HOOP_Y, 0), APOTHEM, 4, 4, plane="xz", count=BELLS)):
        a = math.radians(22.5 + 45 * i)
        bones.append(bone(f"hoop_{i}", "ring", (APOTHEM * math.cos(a), HOOP_Y, APOTHEM * math.sin(a)), [bar]))
    for i in range(BELLS):
        a = math.radians(45 * i)
        x, z = CORNER * math.cos(a), CORNER * math.sin(a)
        p = bell_parts(x, z, YOKE_TOP)
        name = f"bell_{i}"
        bones.append(bone(name, "ring", (x, YOKE_TOP, z), p["body"], rotation=(0, yaw_along(a), 0)))
        bones.append(bone(name + "_yoke", name, (x, YOKE_TOP, z), p["yoke"]))
        bones.append(bone(name + "_clapper", name, (x, 21, z), p["clapper"]))
        bones.append(bone(name + "_glow", name, (x, 22, z), p["glow"]))
    bones.append(bone("tenor", "ring", (0, 37, 0), link((0, 33.5, 0), 7, 4, "x") + link((0, 28, 0), 7, 4, "z")))
    bones.append(bone("tenor_bell", "tenor", (0, 25, 0), [
        cube((0, 23, 0), (4, 4, 2)), cube((0, 19.5, 0), (8, 3, 8)), cube((0, 15.5, 0), (12, 5, 12)),
        cube((0, 12.5, 0), (14, 1, 14)), cube((0, 9.5, 0), (16, 7, 16)),
        cube((0, 4, -8.5), (20, 4, 3)), cube((0, 4, 8.5), (20, 4, 3)),
        cube((-8.5, 4, 0), (3, 4, 14)), cube((8.5, 4, 0), (3, 4, 14))]))
    bones.append(bone("tenor_clapper", "tenor_bell", (0, 6, 0),
                      [cube((0, 5, 0), (2, 3, 2)), cube((0, 2, 0), (5, 4, 5))]))
    return geometry("tolling_ring", bones, 7, 5, 2.5)


def bell_model() -> dict:
    # The loose bell's ball sits at its feet: the hanging bell's heights less 14, its stub's top at 22.
    p = bell_parts(0, 0, YOKE_TOP - 14, loose=True)
    bones = [bone("root", None, (0, 0, 0), []),
             bone("bell", "root", (0, 22, 0), p["body"]),
             bone("bell_yoke", "bell", (0, 22, 0), p["yoke"]),
             bone("bell_clapper", "bell", (0, 7, 0), p["clapper"]),
             bone("bell_glow", "bell", (0, 8, 0), p["glow"])]
    return geometry("tolling_bell", bones, 1.5, 1.8, 0.8)


def geometry(name: str, bones: list[dict], width: float, height: float, offset: float) -> dict:
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.exile_frontier.{name}", "texture_width": 64, "texture_height": 64,
                        "visible_bounds_width": width, "visible_bounds_height": height,
                        "visible_bounds_offset": [0, offset, 0]},
        "bones": bones}]}


def materials() -> dict:
    out = {"ring": {"material": "iron", "finish": ["rivets", "rust"]},
           "hub_window": {"material": "resonance", "finish": ["glow"]},
           "chain_0": {"material": "blackened_iron"},
           "tenor": {"material": "blackened_iron"},
           "tenor_bell": {"material": "bellbronze", "finish": ["verdigris", "filigree"]},
           "tenor_clapper": {"material": "blackened_iron"}}
    for i in range(4):
        out[f"spoke_{i}"] = {"material": "iron", "finish": ["rust"]}
    for i in range(BELLS):
        out[f"bell_{i}"] = {"material": "bellbronze",
                            "finish": ["verdigris", "lightning"] if i in CRACKED else ["verdigris"]}
        out[f"bell_{i}_yoke"] = {"material": "iron", "finish": ["rivets"]}
        out[f"bell_{i}_clapper"] = {"material": "blackened_iron"}
        out[f"bell_{i}_glow"] = {"material": "resonance", "finish": ["glow"]}
    out["bell"] = {"material": "bellbronze", "finish": ["verdigris", "lightning"]}
    out["bell_yoke"] = {"material": "iron"}
    out["bell_clapper"] = {"material": "blackened_iron"}
    out["bell_glow"] = {"material": "resonance", "finish": ["glow"]}
    return out


def r3(v) -> list[float]:
    return [round(float(c), 3) for c in v]


def sampled(length: float, step: float, pose_at, loop) -> dict:
    """A clip as poses sampled every ``step`` seconds, each naming every bone it moves (so none falls back to rest)."""
    n = int(round(length / step))
    return {"length": length, "loop": loop,
            "keys": [{"t": round(i * step, 4), "ease": "linear", "pose": pose_at(i * step)} for i in range(n + 1)]}


def ring_idle(t: float) -> dict:
    pose = {"ring": {"rotation": [0, -360.0 * t / 16.0, 0]},
            "tenor": {"rotation": r3([1.5 * math.sin(2 * math.pi * t / 4), 0, 1.5 * math.cos(2 * math.pi * t / 4)])},
            "chain_1": {"rotation": r3([2.5 * math.sin(2 * math.pi * t / 4 + 1), 0, 0])},
            "chain_2": {"rotation": r3([0, 0, 3 * math.sin(2 * math.pi * t / 4 + 2)])}}
    for i in range(BELLS):  # a sway rippling round the hoop, a beat apart; once round every 2 s
        pose[f"bell_{i}"] = {"rotation": r3([6 * math.sin(2 * math.pi * (t - i * BEAT / 2) / 2.0), 0, 0])}
    return pose


def ring_death(t: float) -> dict:
    pose: dict = {}
    for i in range(BELLS):  # silenced one by one round the hoop, every 5 ticks
        u = min(1.0, max(0.0, (t - 0.2 - 0.25 * i) / 0.6))
        pose[f"bell_{i}"] = {"rotation": r3([45 * u + 35 * u * u, 0, (12 if i % 2 else -12) * u]),
                             "position": r3([0, -48 * u * u, 0])}
    for i in range(BELLS):  # then the hoop comes apart into its eight bars
        a = math.radians(22.5 + 45 * i)
        u = min(1.0, max(0.0, (t - 2.0) / 0.8))
        pose[f"hoop_{i}"] = {"rotation": r3([30 * u, 0, (25 if i % 2 else -25) * u]),
                             "position": r3([5 * u * math.cos(a), -40 * u * u, 5 * u * math.sin(a)])}
    u = min(1.0, max(0.0, (t - 2.4) / 0.6))  # the tenor last
    pose["tenor"] = {"rotation": r3([8 * u, 0, 0]), "position": r3([0, -30 * u * u, 0])}
    return pose


def ring_summon(t: float) -> dict:
    """The reveal (scene R on B01's clock, 138 bpm, 16 beats): it wakes out of a dead hang, rising, and tolls on beats
    4 and 12, a ripple running round the hoop under its name card on beat 8. The idle's turn carries on beneath it."""
    b = t * SUMMON_BPM / 60.0

    def toll(at: float) -> float:  # draw back over the two beats before, swing through on the beat, ring down after
        if b < at - 2:
            return 0.0
        if b < at:
            u = (b - at + 2) / 2
            return -26 * u * u * (3 - 2 * u)
        d = (b - at) * 60.0 / SUMMON_BPM
        return 44 * math.exp(-1.6 * d) * math.cos(2 * math.pi * d / 1.1)

    swing = toll(4) + toll(12)
    wake = min(1.0, b / 4)
    dip = sum(-2.2 * math.exp(-((b - at - 0.2) / 0.45) ** 2) for at in (4, 12))
    pose: dict = {"root": {"position": r3([0, -10 * (1 - wake) ** 2 + dip, 0])},
                  "tenor": {"rotation": r3([-0.4 * swing, 0, 0])},
                  "chain_1": {"rotation": r3([0.1 * swing, 0, 0])}}
    for i in range(BELLS):
        lean = (9 if i % 2 else -7) * (1 - wake) ** 2  # hung dead, each a little askew
        u = b - 6.5 - i * 0.25
        ripple = 12 * math.sin(math.pi * u / 1.0) if 0 <= u <= 2 else 0.0
        pose[f"bell_{i}"] = {"rotation": r3([swing + ripple, 0, lean])}
    return pose


CLAPPER = {"damping": 1.2, "limit": 28, "soften": 0.04}
"""Every clapper's hang (anim.py): it swings on its own under gravity, bleeding slowly, and the bell's lip stops it
28 degrees off the bell's axis, so it hangs plumb as the bell tips and is knocked along when the swing outruns it
(Ian, 2026-12-03: "The clapper in the tolling bell should be separate")."""


def ring_choreo() -> dict:
    swing = [f"bell_{i}" for i in range(BELLS)]

    def all_bells(x: float) -> dict:
        return {b: [x, 0, 0] for b in swing}

    toll = {"length": 1.6, "loop": False, "keys": [
        {"t": 0.0, "pose": {}},
        {"t": 0.5, "ease": "in_out", "pose": {**all_bells(-24), "tenor": [-8, 0, 0], "root": {"position": [0, 1, 0]}}},
        {"t": 1.0, "ease": "in_cubic", "pose": {**all_bells(42), "tenor": [16, 0, 0], "root": {"position": [0, -2, 0]}}},
        {"t": 1.3, "ease": "out", "pose": {**all_bells(-10), "tenor": [-6, 0, 0], "root": {"position": [0, 0.5, 0]}}},
        {"t": 1.6, "ease": "in_out", "pose": {}}]}
    clips = {"idle": sampled(16.0, 0.2, ring_idle, True), "toll": toll,
             "death": sampled(3.0, 0.05, ring_death, "hold"),
             "summon": sampled(16 * 60.0 / SUMMON_BPM, 0.05, ring_summon, False)}
    for phase, falling in BREAKS.items():
        def snap(rotation, position, shudder):
            pose = {f"bell_{i}": {"rotation": rotation, "position": position} for i in falling}
            pose.update({f"bell_{i}": [shudder, 0, 0] for i in range(BELLS) if i not in falling})
            return pose
        clips[f"break_{phase}"] = {"length": 1.0, "loop": False, "keys": [
            {"t": 0.0, "pose": {}},
            {"t": 0.3, "ease": "out", "pose": snap([40, 0, 0], [0, 2, 0], 10)},
            {"t": 1.0, "ease": "in_quad", "pose": snap([70, 0, 25], [0, -14, 0], 0)}]}
    hangs = {f"bell_{i}_clapper": CLAPPER for i in range(BELLS)}
    hangs["tenor_clapper"] = {**CLAPPER, "limit": 24}
    return {"model": "tolling_ring", "fps": 20, "hangs": hangs, "clips": clips}


def bell_choreo() -> dict:
    def idle(t: float) -> dict:
        w = 2 * math.pi * t / 2.0
        return {"bell": {"rotation": r3([5 * math.sin(w), 0, 3 * math.cos(w)])},
                "root": {"position": r3([0, 0.75 * math.sin(w * 0.5), 0])}}
    # The bell is back at rest by 0.6 s; the clip runs on (inside the bite's 20-tick cooldown) while the clapper
    # rings down, so the idle takes it over nearly plumb.
    lunge = {"length": 1.0, "loop": False, "keys": [
        {"t": 0.0, "pose": {}},
        {"t": 0.25, "ease": "in_out", "pose": {"bell": [-30, 0, 0]}},
        {"t": 0.4, "ease": "in_cubic", "pose": {"bell": [40, 0, 0]}},
        {"t": 0.6, "ease": "out", "pose": {}},
        {"t": 1.0, "pose": {}}]}
    return {"model": "tolling_bell", "fps": 20,
            "hangs": {"bell_clapper": CLAPPER},
            "clips": {"idle": sampled(4.0, 0.1, idle, True), "lunge": lunge}}


def main() -> None:
    files = {"tolling_ring.geo.json": ring_model(), "tolling_bell.geo.json": bell_model(),
             "tolling_ring.materials.json": materials(),
             "tolling_ring.animation.json": {"format_version": "1.8.0", "animations": {}},
             "tolling_ring.choreo.json": ring_choreo(), "tolling_bell.choreo.json": bell_choreo()}
    for name, data in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    main()
