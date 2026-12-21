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
- ``spoke_0..3`` out to the hoop at 0, 90, 180 and 270 degrees; ``hoop_0..7`` the octagon (apothem 38.6),
  iron with Resonance forks; ``hoop_N_rim`` and ``spoke_N_rim`` are lit strips under the bars and spokes, so the frame
  reads against a night sky (#2088).
- ``bell_0..7`` hang from the hoop's corners (radius 41.8), each turned so its yoke lies along the hoop and it swings
  out and in. The bell is bronze, and the six that ever break carry glowing Resonance cracks; ``bell_N_yoke`` iron;
  ``bell_N_clapper`` hangs free in it, a pendulum (``CLAPPER``), so it lags each swing and knocks the lip;
  ``bell_N_glow`` its mouth, lit through a toll's tell.
- ``tenor`` hangs on two links under the hub: ``tenor_bell``, 20 across at the lip, and its clapper.

The clips: ``idle`` (16 s: the turn, a sway rippling round the hoop a beat apart, the tenor and chain drifting),
``toll`` (1.6 s, the impact at 1.0 s as the entity's telegraph times it: every bell draws back, then swings through
together and the crown dips), ``break_2`` and ``break_3`` (the bells that break in that phase snap and fall),
``drop`` (the crown drop: bells drawn out over the mark, the fall, the landing at 1.8 s, then a limp low hang),
``swoop`` (leans back over the lane, dives nose first, flares out at the far end and hangs low), ``death`` (5.5 s:
each bell rings a last note and hangs still, the hoop cracks, it falls and crashes at 3.2 s, sinking onto its lips with
the tenor driven into the floor; TollingRingDeath keeps the same clock) and ``summon``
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
    # The rim light (#2088): a Resonance strip under each bar and spoke, so the frame draws its octagon against a night
    # sky; short of the corners, where the bells' yokes hang. Each is its bar's child, so it goes when the bar breaks.
    rims = ring((0, HOOP_Y - 2.25, 0), APOTHEM, 2, 1, plane="xz", count=BELLS, fill=0.62)
    for i, bar in enumerate(ring((0, HOOP_Y, 0), APOTHEM, 4, 4, plane="xz", count=BELLS)):
        a = math.radians(22.5 + 45 * i)
        at = (APOTHEM * math.cos(a), HOOP_Y, APOTHEM * math.sin(a))
        bones.append(bone(f"hoop_{i}", "ring", at, [bar]))
        bones.append(bone(f"hoop_{i}_rim", f"hoop_{i}", at, [rims[i]]))
    for i in range(4):
        a = math.radians(i * 90)
        bones.append(bone(f"spoke_{i}_rim", f"spoke_{i}", (0, 40, 0),
                          [rod((7 * math.cos(a), 40, 7 * math.sin(a)), ((APOTHEM - 4) * math.cos(a), 40,
                                                                      (APOTHEM - 4) * math.sin(a)), 1)]))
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
    for i in range(2, 6):
        y = 33.5 - 5.5 * (i - 2)
        bones.append(bone(f"link_{i}", "ring", (0, y, 0), link((0, y, 0), 7, 4, "x" if i % 2 == 0 else "z")))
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
           # Embers in the joints (#2088): the hub, where the spokes meet, glows through its cracks at night.
           "hub": {"material": "iron", "finish": ["rivets", "rust", "cracks"]},
           "hub_window": {"material": "resonance", "finish": ["glow"]},
           "chain_0": {"material": "blackened_iron"},
           "tenor": {"material": "blackened_iron"},
           "tenor_bell": {"material": "bellbronze", "finish": ["verdigris", "filigree"]},
           "tenor_clapper": {"material": "blackened_iron"}}
    for i in range(2, 6):
        out[f"link_{i}"] = {"material": "blackened_iron"}
    # The frame carries Resonance as the bells do (#2088): glowing forks in the iron, and a lit strip under every bar.
    for i in range(4):
        out[f"spoke_{i}"] = {"material": "iron", "finish": ["rust", "lightning"]}
        out[f"spoke_{i}_rim"] = {"material": "resonance", "finish": ["glow"]}
    for i in range(BELLS):
        out[f"hoop_{i}"] = {"material": "iron", "finish": ["rivets", "rust", "lightning"]}
        out[f"hoop_{i}_rim"] = {"material": "resonance", "finish": ["glow"]}
    for i in range(BELLS):
        out[f"bell_{i}"] = {"material": "bellbronze",
                            "finish": ["verdigris", "lightning"] if i in CRACKED else ["verdigris"]}
        out[f"bell_{i}_yoke"] = {"material": "iron", "finish": ["rivets", "cracks"]}  # the hoop's corner joints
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


def clamp01(x: float) -> float:
    return min(1.0, max(0.0, x))


def smooth(x: float) -> float:
    x = clamp01(x)
    return x * x * (3 - 2 * x)


def ring_bell(t: float, i: int) -> float:
    """A bell's sway as the idle has it (a ripple round the hoop, a beat apart), for clips that key the bells."""
    return 6 * math.sin(2 * math.pi * (t - i * BEAT / 2) / 2.0)


# The death (TollingRingDeath, on the same clock): every 4 ticks a bell rings a last note and hangs still; at 1.8 s the
# hoop cracks and shudders; at 2.5 s the server lets it fall; at 3.2 s it crashes to the floor and the last toll rings out.
DEATH_SILENT = [0.2 * (i + 1) for i in range(BELLS)]
DEATH_CRACK, DEATH_DROP, DEATH_CRASH, DEATH_LENGTH = 1.8, 2.5, 3.2, 5.5


def ring_death(t: float) -> dict:
    pose: dict = {}
    crack = smooth((t - DEATH_CRACK) / 0.7)
    fall = smooth((t - DEATH_DROP) / (DEATH_CRASH - DEATH_DROP))
    wreck = smooth((t - DEATH_CRASH) / 0.2)
    d = max(0.0, t - DEATH_CRASH)
    bounce = 2.5 * math.exp(-9 * d) * math.sin(2 * math.pi * d / 0.3) if t >= DEATH_CRASH else 0.0
    shudder = 1.6 * crack * (1 - wreck) * math.sin(70 * t)
    # The crown sinks onto its lips as it lands, tipped a little: the tenor is driven into the floor under it.
    pose["root"] = {"rotation": r3([(10 * crack + 8 * fall) * (1 - wreck) + 5 * wreck, 0, shudder]),
                    "position": r3([0, -18 * wreck + bounce, 0])}
    for i in range(BELLS):
        s = DEATH_SILENT[i]
        rx = ring_bell(t, i) if t < s else 26 * math.exp(-4 * (t - s)) * math.sin(2 * math.pi * (t - s) / 0.5)
        rx += -30 * fall * (1 - wreck)  # the fall lifts their lips out
        side = (14 if i % 2 else -10) + 4 * (i % 3)
        pose[f"bell_{i}"] = {"rotation": r3([rx * (1 - wreck) - (28 + 5 * (i % 3)) * wreck, 0, side * wreck]),
                             "position": r3([0, -3 * wreck, 0])}
    for i in range(BELLS):  # the hoop cracks at its joints and sags apart where it lands
        a = math.radians(22.5 + 45 * i)
        jitter = 2.5 * crack * (1 - wreck) * math.sin(55 * t + i)
        pose[f"hoop_{i}"] = {"rotation": r3([0, 0, jitter + (12 if i % 2 else -12) * wreck]),
                             "position": r3([3 * wreck * math.cos(a), -3 * wreck, 3 * wreck * math.sin(a)])}
    for i in range(4):
        pose[f"spoke_{i}"] = [(7 if i % 2 else -7) * wreck, 0, 0]
    pose["tenor"] = {"rotation": r3([8 * fall * (1 - wreck) + 28 * wreck, 0, 6 * wreck]), "position": r3([0, 0, 0])}
    pose["chain_1"] = [-40 * fall * (1 - wreck) + 75 * wreck, 0, 0]  # whips up in the fall, falls slack after
    pose["chain_2"] = [-25 * fall * (1 - wreck) - 80 * wreck, 0, 20 * wreck]
    return pose


# The crown drop (TollingRingDrop, ticks): it glides over the marked spot (to 20), holds, falls (30 to 35), lands at 36,
# then hangs low and limp, the window to hit it, until 81.
DROP_TELL, DROP_IMPACT, DROP_LENGTH = 1.5, 1.8, 4.05


def ring_drop(t: float) -> dict:
    draw = smooth(t / 0.8) * (1 - smooth((t - 1.5) / 0.25))
    quiver = 2.0 * math.sin(2 * math.pi * 6 * t) * smooth((t - 0.8) / 0.3) * (1 - smooth((t - DROP_TELL) / 0.1))
    fall = smooth((t - DROP_TELL) / (DROP_IMPACT - DROP_TELL))
    d = max(0.0, t - DROP_IMPACT)
    struck = math.exp(-5 * d) * math.cos(2 * math.pi * d / 0.6) if t >= DROP_IMPACT else 0.0
    limp = smooth((t - 2.1) / 0.4)
    pose: dict = {"root": {"rotation": r3([5 * limp, 0, 3 * limp]),
                           "position": r3([0, -2.5 * math.exp(-12 * d) * math.cos(2 * math.pi * d / 0.35)
                                           if t >= DROP_IMPACT else 0.0, 0])},
                  "tenor": {"rotation": r3([10 * struck + 4 * limp * math.sin(2 * math.pi * t / 2.2), 0, 0]),
                            "position": r3([0, 3 * draw, 0])}}
    for i in range(BELLS):
        out = -28 * draw - 12 * fall * (1 - struck) + quiver  # drawn out on the glide, flung out as it falls
        hang = 7 * limp * math.sin(2 * math.pi * (t - i * 0.15) / 2.4)
        pose[f"bell_{i}"] = [out * (1 - limp) + 38 * struck + hang, 0, 0]
    return pose


# The swoop (TollingRingSwoop, ticks): it leans back over the lane (to 30), dives down it nose first (30 to 50), flares
# out at the far end and hangs there low (to 90).
SWOOP_TELL, SWOOP_END, SWOOP_LENGTH = 1.5, 2.5, 4.5


def ring_swoop(t: float) -> dict:
    lean = smooth(t / 0.6) * (1 - smooth((t - SWOOP_TELL) / 0.3))
    dive = smooth((t - SWOOP_TELL) / 0.3) * (1 - smooth((t - SWOOP_END + 0.1) / 0.25))
    d = max(0.0, t - SWOOP_END)
    flare = math.exp(-4 * d) * math.cos(2 * math.pi * d / 0.7) if t >= SWOOP_END - 0.1 else 0.0
    limp = smooth((t - 3.0) / 0.5)
    quiver = 2.5 * math.sin(2 * math.pi * 7 * t) * smooth((t - 0.6) / 0.3) * (1 - smooth((t - SWOOP_TELL) / 0.1))
    pose: dict = {"root": {"rotation": r3([-14 * lean + 15 * dive - 10 * flare * (1 - limp) + 4 * limp, 0, 0]),
                           "position": r3([0, 2 * lean, 0])},
                  "tenor": [-10 * lean + 26 * dive - 28 * flare + 3 * limp * math.sin(2 * math.pi * t / 2.0), 0, 0]}
    for i in range(BELLS):
        flutter = 4 * math.sin(2 * math.pi * 5 * t + i) * dive
        hang = 6 * limp * math.sin(2 * math.pi * (t - i * 0.15) / 2.4)
        pose[f"bell_{i}"] = [(-20 * lean + quiver - 32 * dive + flutter + 30 * flare) * (1 - limp) + hang, 0, 0]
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
    # The server moves the body to its anchor; this small lift marks the start while the tenor drops in model code.
    last_hour = {"length": 1.5, "loop": False, "keys": [
        {"t": 0.0, "pose": {}},
        {"t": 0.5, "ease": "out", "pose": {"root": {"position": [0, 3, 0]}}},
        {"t": 1.5, "ease": "in_out", "pose": {}}]}
    clips = {"last_hour": last_hour, "idle": sampled(16.0, 0.2, ring_idle, True), "toll": toll,
             "death": sampled(DEATH_LENGTH, 0.05, ring_death, "hold"),
             "drop": sampled(DROP_LENGTH, 0.05, ring_drop, False),
             "swoop": sampled(SWOOP_LENGTH, 0.05, ring_swoop, False),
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
    import boss_finishers  # Rung Out's own clips (#2056), kept through a rerun
    return {"model": "tolling_ring", "fps": 20, "hangs": hangs, "clips": boss_finishers.add("tolling_ring", clips)}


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
