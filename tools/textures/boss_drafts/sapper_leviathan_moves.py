#!/usr/bin/env python3
"""The Sapper Leviathan's clips and effects (written by ``sapper_leviathan_rig.py``; the plan's Animations table).

Ticks are the plan's (a clip is ticks / 20 seconds); ``marks`` are the server's timings on the clip's frames. A clip
that moves the whole body lays it along a path with ``geo_spine`` (dive, surface, breach, coil, rear, summon), so each
ring goes where the one ahead of it went; in game SpinePath lays the same bones and these clips ride on top.

Signs (``geo_preview.rot``): a link's +x lifts its rear (front down), +y swings its rear toward +x; a jaw's -x opens
it outward; the root's +z rolls the body onto its +x flank. A stretch slides every segment from ``seg_01`` back
``SLIDE`` px on its joint and swells the seams into the gaps.
"""
from __future__ import annotations

import math

import numpy as np

from geo_rig import blip, ramp, sampled, smooth, turn, wave
from geo_spine import Chain, Turtle, layer
from sapper_leviathan_rig import AXIS, CHAIN, MAWS, SEGS, SLIDE

STEP = 0.05
SEG = [f"seg_{i:02d}" for i in range(SEGS)]
LINKS = ["collar"] + SEG + ["tail"]
FLESH = [f"flesh_{i:02d}" for i in range(SEGS)]
PLATES = [f"plate_{i:02d}" for i in range(SEGS)]
SEAMS = [f"seam_{i:02d}" for i in range(SEGS - 1)]
JAWS = [f"jaw_{n}" for n in MAWS]
CHAINS = [f"chain_{i}" for i in range(CHAIN)]
SPINE: Chain | None = None  # set by choreo() from the model


def lay(legs, start=None, at=None, s=None, yaw0=0.0, pitch0=0.0) -> dict:
    """The body laid along a path from its tail end forward: ``legs`` shape the front; ``at`` (default the rest
    collar joint) is where the lead point lands when ``s`` is the whole length."""
    total = SPINE.d[-1]
    head = sum(length for length, _, _ in legs)
    path = Turtle((0.0, AXIS, total), [(total - head, 0.0, 0.0)] + list(legs)) if start is None else \
        Turtle(start, list(legs), yaw0=yaw0, pitch0=pitch0)
    if at is not None:
        path.points += np.array(at) - path.at(path.s[-1])
    return SPINE.pose(path, path.s[-1] if s is None else s)


def mix(a: dict, b: dict, u: float) -> dict:
    """Pose ``a`` eased toward ``b`` by ``u`` (channels linear)."""
    names = set(a) | set(b)
    out = {}
    for n in names:
        pa, pb = a.get(n, {}), b.get(n, {})
        ch = {}
        for c in ("rotation", "position"):
            va, vb = pa.get(c, [0, 0, 0]), pb.get(c, [0, 0, 0])
            ch[c] = [round(x + (y - x) * u, 3) for x, y in zip(va, vb)]
        out[n] = ch
    return out


def headings(yaws, pitches=None, rolls=None) -> dict:
    """Links turned so link i points along world yaw/pitch ``yaws[i]`` / ``pitches[i]`` (differenced into joints)."""
    out, py, pp = {}, 0.0, 0.0
    for i, name in enumerate(LINKS):
        y = yaws[i] if i < len(yaws) else yaws[-1]
        p = (pitches[i] if i < len(pitches) else pitches[-1]) if pitches else 0.0
        out[name] = turn(p - pp, y - py, rolls[i] if rolls and i < len(rolls) else 0.0)
        py, pp = y, p
    return out


def jaws(deg: float, each=(0.0, 0.0, 0.0)) -> dict:
    return {j: turn(-(deg + d)) for j, d in zip(JAWS, each)}


def stretch(u: float, t: float = 0.0, shake: float = 0.0) -> dict:
    out = {}
    for i in range(1, SEGS):
        out[SEG[i]] = turn(move=(0, 0, SLIDE * u))
    for i, seam in enumerate(SEAMS):
        out[seam] = turn(move=(0, 0, -SLIDE / 2 * u), scale=[1 + 0.22 * u, 1 + 0.22 * u, 1 + 0.8 * u])
    for i, plate in enumerate(PLATES):
        out[plate] = turn(z=shake * u * 1.6 * math.sin(37 * t + 1.7 * i), x=shake * u * 0.8 * math.sin(29 * t + i))
    return out


def swell(centre: float, amp: float, width: float = 1.0) -> dict:
    out = {}
    for i in range(SEGS):
        g = 1 + amp * math.exp(-(((i + 1) - centre) / width) ** 2)
        out[FLESH[i]] = turn(scale=[g, g, 1])
        out[PLATES[i]] = turn(scale=[g, g, 1])
    return out


def lamp(yaw: float, pitch: float = 0.0, glow: float = 1.0) -> dict:
    return {"goad_lamp": turn(pitch, yaw), "goad_lens": turn(scale=glow)}


REAR = [(70, 0, 40), (70, 30, 30), (70, -58, -12), (60, 26, -36)]


def rear_shape(u: float) -> dict:
    return lay([(n, y * u, p * u) for n, y, p in REAR])


# -- clips ----------------------------------------------------------------------------------------------------------

def idle(t):
    c = 16 - 17 * (t / 4.0)
    sway = headings([1.6 * wave(t, 4.0, -0.45 * i) for i in range(len(LINKS))])
    return layer(sway, swell(c, 0.06, 1.3), jaws(4 + 3 * wave(t, 4.0)), lamp(38 * wave(t, 4.0), -6),
                 {"head": turn(2.5 * wave(t, 4.0, 1.0), 3 * wave(t, 4.0, 2.0))},
                 {p: turn(z=1.2 * blip(t, 1.0 + 0.04 * i, 0.04)) for i, p in enumerate(PLATES[::3])})


def slither(t):
    body = headings([11 * wave(t, 2.0, -2 * math.pi * i / 8) for i in range(len(LINKS))])
    return layer(body, {"head": turn(0, -8 * wave(t, 2.0, 0.6))}, jaws(3), lamp(-11 * wave(t, 2.0), -4),
                 swell(16 - 16 * (t / 2.0), 0.04, 1.5))


def rear(t):
    u = smooth(t / 1.1)
    return layer(rear_shape(u), jaws(48 * ramp(t, 0.35, 1.0) + 4 * blip(t, 1.0, 0.06)),
                 lamp(0, -22 * u), {"head": turn(10 * u)}, swell(4, 0.08 * u, 2))


def lunge(t):
    u = 1 - ramp(t, 0.0, 0.3) ** 1.6
    snap = 70 * ramp(t, 0.05, 0.25) - 74 * ramp(t, 0.3, 0.38)
    return layer(rear_shape(u), jaws(48 * (1 - ramp(t, 0.0, 0.05)) + snap), lamp(0, -22 * u),
                 {"root": turn(move=(0, 0, -28 * blip(t, 0.34, 0.08)))})


def stretch_clip(t):
    u = ramp(t, 0.0, 0.18) + 0.08 * blip(t, 0.2, 0.04)
    return layer(stretch(u, t, 1.0), jaws(24 + 4 * wave(t, 0.5)), {"head": turn(8 * u, 0, 2 * wave(t, 0.3))},
                 lamp(4 * wave(t, 0.23), 0), {"collar": turn(3 * u)})


def recoil(t):
    out = {}
    for i in range(1, SEGS):
        at = 0.04 + 0.03 * i
        shut = ramp(t, at, at + 0.06)
        out[SEG[i]] = turn(move=(0, 0, SLIDE * (1 - shut) - 2.5 * blip(t, at + 0.08, 0.03)))
    for i, seam in enumerate(SEAMS):
        v = 1 - ramp(t, 0.04 + 0.03 * (i + 1), 0.1 + 0.03 * (i + 1))
        out[seam] = turn(move=(0, 0, -SLIDE / 2 * v), scale=[1 + 0.22 * v, 1 + 0.22 * v, 1 + 0.8 * v])
    kink = headings([6 * blip(t, 0.1 + 0.035 * i, 0.08) * (-1) ** i for i in range(len(LINKS))])
    return layer(out, kink, {"root": turn(move=(0, 0, 18 * ramp(t, 0.05, 0.5)))}, jaws(24 * (1 - ramp(t, 0, 0.2))))


def sweep(t):
    wind = ramp(t, 0.1, 1.4)
    roll = 48 * wind * (1 - ramp(t, 2.1, 2.5))
    out = []
    for i in range(len(LINKS)):
        w = smooth(i / (len(LINKS) - 1))
        back = -70 * w * wind
        lash = ramp(t, 1.5 + 0.025 * i, 1.75 + 0.025 * i)
        out.append(back + 150 * w * lash - 80 * w * ramp(t, 2.0, 2.5))
    return layer(headings(out), {"root": turn(0, 0, roll)}, jaws(30 * wind), lamp(-30 * wind, -10))


def retch(t):
    c = 16 - 16 * ramp(t, 0.15, 1.45)
    gape = 72 * ramp(t, 1.35, 1.6) * (1 - ramp(t, 1.8, 2.0))
    return layer(swell(c, 0.28 * (1 - ramp(t, 1.45, 1.6)), 0.85), jaws(gape),
                 {"head": turn(-14 * ramp(t, 1.1, 1.45) + 24 * blip(t, 1.62, 0.07), move=(0, 0, -10 * blip(t, 1.62, 0.07)))},
                 headings([3 * blip(t, 0.15 + 0.09 * (15 - i), 0.1) for i in range(len(LINKS))]))


def dive(t):
    s = SPINE.d[-1] + 360 * ramp(t, 0.0, 1.0) ** 1.4
    return layer(lay([(30, 0, 0), (110, 0, -100)], s=s), jaws(-2))


def surface(t):
    total = SPINE.d[-1]
    s = total + 140 * smooth(t / 0.8)
    legs = [(total - 40, 0, 0), (140, 0, -90), (40, 0, 0)]
    pose = lay(legs, start=(0, AXIS - 300, 0), pitch0=90, at=(0, AXIS, 0), s=s)
    return layer(pose, jaws(20 * blip(t, 0.45, 0.15)))


def thrash(t):
    crackle = 1 - ramp(t, 2.7, 3.0)
    coil = {f"goad_coil_{s}": turn(4 * math.sin(53 * t + k), 0, 4 * math.sin(41 * t + k)) for k, s in enumerate("lr")}
    if t < 1.0:
        body = layer({"head": turn(-16 * ramp(t, 0.2, 0.9))}, headings([4 * ramp(t, 0.2, 0.9)] * 4 + [0]))
        return layer(body, coil, lamp(12 * math.sin(31 * t), -10, 1 + 0.2 * math.sin(60 * t)))
    u = t - 1.0
    eight = {"head": turn(-16 * (1 - ramp(t, 1.0, 1.3)) + 20 * math.sin(4 * math.pi * u), 42 * math.sin(2 * math.pi * u)),
             "collar": turn(0, 16 * math.sin(2 * math.pi * u - 0.6), 6 * math.sin(2 * math.pi * u))}
    tail = headings([0, 0] + [7 * math.sin(2 * math.pi * u - 0.35 * i) for i in range(2, len(LINKS))])
    return layer(eight, tail, jaws(28 + 26 * math.sin(8 * math.pi * u)), coil,
                 lamp(30 * math.sin(2 * math.pi * u), -10, 1 + 0.2 * crackle * math.sin(60 * t)))


def breach(t):
    total = SPINE.d[-1]
    legs = [(140, 0, 0), (360, 0, -125), (420, 0, 0)]
    s = 150 + 760 * ramp(t, 0.0, 2.5) ** 1.15
    pose = lay(legs, start=(0, AXIS - 150, -170), pitch0=62, s=s)
    open_ = ramp(t, 0.85, 1.0) * (1 - ramp(t, 2.35, 2.5))
    return layer(pose, stretch(open_, t, 0.6), jaws(40 * blip(t, 0.6, 0.3)))


def coil(t):
    total = SPINE.d[-1]
    r = 98 - 20 * ramp(t, 2.0, 2.4) + 3 * blip(t, 2.45, 0.05)
    ring = 2 * math.pi * r
    s = total + 0.93 * ring * smooth(t / 2.0)
    pose = lay([(total, 0, 0), (ring * 1.2, 1.2 * 360, 0)], start=(0, AXIS, total), s=s)
    return layer(pose, jaws(36 * ramp(t, 1.6, 2.0) - 30 * ramp(t, 2.0, 2.15)))


def chain_break(t):
    heave = sum(blip(t, at, 0.22) * k for at, k in ((1.3, 0.55), (2.7, 0.8), (4.1, 1.0)))
    tore = ramp(t, 4.35, 4.45)
    lurch = -70 * ramp(t, 4.4, 4.9) * (1 - ramp(t, 5.4, 6.6))
    strain = {"root": turn(move=(0, 0, -26 * heave + lurch)), "collar": turn(6 * heave), "head": turn(10 * heave)}
    taut = {c: turn(-1.5 * heave * (1 - tore)) for c in CHAINS}
    whip = {c: turn(0, 34 * tore * math.sin(14 * (t - 4.4) - 0.9 * i) * math.exp(-1.4 * max(0, t - 4.4)),
                    0) for i, c in enumerate(CHAINS)}
    up = ramp(t, 5.0, 5.8) * (1 - ramp(t, 6.4, 7.0))
    roar = 70 * ramp(t, 5.5, 5.9) * (1 - ramp(t, 6.5, 6.9))
    return layer(rear_shape(up), stretch(min(1.0, heave), t, heave), strain, taut, whip,
                 jaws(18 * heave + roar), lamp(0, -18 * up, 1 + 0.3 * blip(t, 5.7, 0.1)))


def unseam(t):
    burst = ramp(t, 0.55, 0.65)
    return layer({"tail": turn(34 * ramp(t, 0.0, 0.5) * (1 - ramp(t, 1.1, 1.5)), 6 * math.sin(30 * t) * (1 - burst)),
                  SEG[-1]: turn(10 * ramp(t, 0.0, 0.5) * (1 - ramp(t, 1.1, 1.5))),
                  "tail_wire": turn(move=(0, 0, 8 * burst), scale=max(0.01, (1 + 0.5 * burst) * (1 - ramp(t, 0.66, 0.72)))),
                  "tail_lip_l": turn(0, 55 * burst), "tail_lip_r": turn(0, -55 * burst)})


def summon(t):
    total = SPINE.d[-1]
    legs = [(total - 60, 0, 0), (220, 0, -120), (90, 0, -40)]
    s = 120 + (total + 140) * ramp(t, 0.6, 2.6)
    rise = lay(legs, start=(0, AXIS - 330, -40), pitch0=90, s=s)
    settle = ramp(t, 3.0, 4.6)
    body = mix(rise, lay([]), settle)
    roar = 72 * ramp(t, 1.9, 2.3) * (1 - ramp(t, 3.0, 3.4))
    return layer(body, jaws(roar + 6 * blip(t, 3.6, 0.1)), lamp(0, 40 * (1 - ramp(t, 3.5, 4.0)), ramp(t, 3.5, 3.7) + 0.01))


def death(t):
    u = ramp(t, 0.1, 0.45)
    shake = 1 - ramp(t, 1.0, 2.0)
    out = layer(stretch(u, t, shake), jaws(50 * ramp(t, 0.5, 1.2)), {"head": turn(18 * ramp(t, 0.5, 1.4), 6),
                "root": turn(move=(0, -3 * ramp(t, 0.5, 1.4), 0))}, lamp(0, 30 * ramp(t, 0.6, 1.2), 1 - 0.9 * ramp(t, 5.4, 5.9)))
    for i, plate in enumerate(PLATES):
        f = ramp(t, 1.2 + 0.3 * i, 1.55 + 0.3 * i)
        side = 1 if i % 2 else -1
        out = layer(out, {plate: turn(0, 0, side * 80 * f, move=(side * 20 * f, -20 * f, 0))})
    curl = ramp(t, 5.2, 5.9)
    return layer(out, {"tail": turn(0, 40 * curl), SEG[-1]: turn(0, 15 * curl)})


# -- Fed to the Worm (docs/bosses/25-concord-engine.md § Finisher, #3459) ---------------------------------------------
# Coupled under the crane, the worm lends the Concord its jaws: ``BossFinisher.lend`` plays these on the beats the
# Concord's own finisher cues (``ConcordFinisher``: the seize's grip 12 ticks in, the kill's 30). It rears as for a
# lunge and waits, gaping, under the crane's hook; at the kill it rises to meet what the hook pays down.

def shared_mark(t):
    """It rears and its jaws part (1.0), as the lunge's tell, and holds there under the hook."""
    u = smooth(t / 1.0)
    return layer(rear_shape(u), jaws(48 * ramp(t, 0.3, 1.0)), lamp(0, -22 * u), {"head": turn(10 * u)})


def shared_seize(t):
    """As the hook lifts the player, the head tips back to watch them and the jaws gape wider (0.6, the grip)."""
    u = ramp(t, 0.0, 0.6)
    return layer(rear_shape(1.0), jaws(48 + 18 * u), lamp(0, -22 - 10 * u), {"head": turn(10 - 14 * u)})


def shared_kill(t):
    """The head rises to the hook (1.4), the jaws snap shut on what it pays down (1.5, the kill), swallow (a swell
    running down the body), and it settles back to rest."""
    rise, snap, down = ramp(t, 0.6, 1.4), ramp(t, 1.42, 1.52), ramp(t, 2.1, 3.0)
    gulp = 1.5 + 6.0 * ramp(t, 1.55, 2.6)
    return layer(rear_shape(1.0 - down), jaws((66 + 8 * rise) * (1 - snap) - 4 * snap * (1 - down)),
                 lamp(0, (-32 + 10 * rise) * (1 - down)), {"head": turn((-4 - 10 * rise + 14 * snap) * (1 - down))},
                 swell(gulp, 0.12 * ramp(t, 1.5, 1.6) * (1 - ramp(t, 2.6, 3.0)), 1.2))


def shared_break(t):
    """A coupling springs and the hook lets go: the jaws snap on nothing (0.1) and it sinks back, shaking its head."""
    snap, down = ramp(t, 0.0, 0.1), ramp(t, 0.15, 1.2)
    return layer(rear_shape(1.0 - down), jaws(66 * (1 - snap) + 4 * snap * (1 - down)),
                 lamp(0, -32 * (1 - down)), {"head": turn(-4 * (1 - down), 12 * wave(t, 0.4) * (1 - down))})


CLIPS = {"idle": (4.0, True, idle), "slither": (2.0, True, slither), "rear": (1.2, "hold", rear),
         "lunge": (0.5, False, lunge), "stretch": (2.5, "hold", stretch_clip), "recoil": (0.8, False, recoil),
         "sweep": (2.5, False, sweep), "retch": (2.0, False, retch), "dive": (1.0, "hold", dive),
         "surface": (0.8, False, surface), "thrash": (3.0, False, thrash), "breach": (2.5, False, breach),
         "coil": (3.0, False, coil), "chain_break": (7.0, False, chain_break), "unseam": (1.5, False, unseam),
         "summon": (5.0, False, summon), "death": (6.0, "hold", death),
         "shared_mark": (1.0, "hold", shared_mark), "shared_seize": (0.6, "hold", shared_seize),
         "shared_kill": (3.0, False, shared_kill), "shared_break": (1.2, False, shared_break)}
MARKS = {"rear": [(1.2, "the lunge's 24-tick tell ends")], "lunge": [(0.34, "the jaws snap: the lunge lands")],
         "stretch": [(0.18, "full stretch: seams x2.5 for 50 ticks (30 in phase two)")],
         "recoil": [(0.45, "plates shut: seams x0")], "sweep": [(1.5, "the yard sweep (30-tick tell)"),
                                                                   (1.9, "the sweep passes")],
         "retch": [(1.62, "the gorge clod flies")], "dive": [(0.7, "under the spoil")],
         "surface": [(0.45, "breaks the floor: the strike lands")], "thrash": [(1.0, "the goad fires: the thrash")],
         "breach": [(1.0, "apex: seams open 30 ticks")], "coil": [(2.0, "the coil closes")],
         "chain_break": [(4.4, "the anchor tears out: phase two")], "unseam": [(0.6, "the tail's wire bursts")],
         "summon": [(5.0, "awake")], "shared_seize": [(0.6, "the grip: it gapes under the hook")],
         "shared_kill": [(1.5, "the jaws shut: the kill")]}


def clips(geo: dict) -> dict:
    out = {}
    for name, (length, loop, pose) in CLIPS.items():
        clip = sampled(length, STEP, pose, loop=loop)
        if name in MARKS:
            clip["marks"] = [{"t": t, "note": note} for t, note in MARKS[name]]
        if name in ("idle", "slither", "stretch", "recoil", "retch", "death"):
            clip["ground"] = True
        out[name] = clip
    return out


def choreo(geo: dict) -> dict:
    global SPINE
    SPINE = Chain(geo, LINKS, head="head", tail=64.0)
    return {"model": "sapper_leviathan", "fps": 20, "springs": {
        "goad_lamp": {"driver": "collar", "stiffness": 80, "damping": 7, "gain": 0.1, "limit": 12, "axes": [1, 0, 1]}},
        "clips": clips(geo)}


# -- effects --------------------------------------------------------------------------------------------------------

P = "exile_frontier:sapper_leviathan/"


def fx(t, particle=None, sound=None, **kw) -> dict:
    out = {"t": t}
    if particle:
        out["particle"] = P + particle
    if sound:
        out["sound"] = "minecraft:" + sound
    out.update(kw)
    return out


def effects() -> dict:
    points = {
        "maw": {"head": [0, 0, -104]}, "throat": {"throat": [0, 0, -2]},
        "teeth": {f"teeth_{n}": [0, -3, -30] for n in MAWS}, "lamp": {"goad_lens": [0, 0, -3]},
        "coils": {f"goad_core_{s}": [0, 14, 0] for s in "lr"},
        "belly": {SEG[i]: [0, -34, 20] for i in range(0, SEGS, 3)} | {"collar": [0, -40, 20]},
        "plates": {PLATES[i]: [0, 34, 20] for i in range(0, SEGS, 2)},
        "seams": {SEAMS[i]: [0, 30, 0] for i in range(0, SEGS - 1, 2)},
        "tail_mouth": {"tail": [0, -6, 62]}, "chain": {CHAINS[i]: [0, -3, 17] for i in range(0, CHAIN, 3)},
        "snout": {"head": [0, -36, -60]},
    }
    clips = {
        "idle": [fx(t, sound="block.chain.step", volume=0.7, pitch=0.55, note="plates clink") for t in (1.0, 3.0)],
        "slither": [fx([0.0, 1.8], "spoil_dust", every=0.3, **{"from": "belly"}, count=1, spread=0.3)],
        "rear": [fx(0.0, sound="entity.warden.angry", volume=2.4, pitch=0.6, note="the hiss"),
                 fx(0.4, "goad_spark", **{"from": "lamp"}, count=4, speed=0.1),
                 fx(0.6, sound="block.beacon.ambient", volume=1.6, pitch=1.6, note="the goad lamp locks on")],
        "lunge": [fx(0.05, sound="entity.ravager.attack", volume=2.4, pitch=0.6),
                  fx(0.32, sound="entity.evoker_fangs.attack", volume=2.4, pitch=0.5, note="the jaws snap"),
                  fx(0.32, "spoil", **{"from": "snout"}, count=14, speed=0.35, spread=0.6),
                  fx(0.34, "grit", **{"from": "teeth"}, count=4, speed=0.2)],
        "stretch": [fx(0.0, sound="block.piston.extend", volume=2.0, pitch=0.5, note="the plates slide apart"),
                    fx(0.1, sound="entity.warden.agitated", volume=2.0, pitch=0.5),
                    fx([0.2, 2.3], "blood", every=0.4, **{"from": "seams"}, count=1, spread=0.2, up=-0.02),
                    fx([0.2, 2.3], "grit", every=0.5, **{"from": "plates"}, count=1, spread=0.3)],
        "recoil": [fx(0.06 + 0.06 * i, sound="block.chain.place", volume=1.6, pitch=0.6 + 0.05 * i) for i in range(6)]
        + [fx(0.1, "grit", **{"from": "plates"}, count=3, speed=0.25, spread=0.3),
           fx(0.45, sound="block.anvil.land", volume=1.2, pitch=0.55, note="the last plate slams")],
        "sweep": [fx(0.1, sound="entity.ravager.roar", volume=2.4, pitch=0.5),
                  fx([0.2, 1.4], "spoil_dust", every=0.25, **{"from": "belly"}, count=2, spread=0.4),
                  fx(1.5, sound="entity.player.attack.sweep", volume=2.6, pitch=0.4, note="the yard sweep"),
                  fx([1.5, 2.0], "spoil", every=0.1, **{"from": "belly"}, count=6, speed=0.4, spread=0.6, up=0.1)],
        "retch": [fx(0.2, sound="entity.slime.squish", volume=2.0, pitch=0.4, note="the lump swells at the tail"),
                  fx([0.2, 1.4], "bile", every=0.3, **{"from": "seams"}, count=1, spread=0.2, up=-0.02),
                  fx(1.4, sound="entity.player.burp", volume=2.4, pitch=0.3),
                  fx(1.62, sound="entity.llama.spit", volume=2.4, pitch=0.4, note="the gorge clod"),
                  fx(1.62, "bile", **{"from": "maw"}, count=16, speed=0.4, spread=0.3)],
        "dive": [fx(0.1, sound="entity.warden.dig", volume=2.4, pitch=0.7),
                 fx([0.2, 1.0], "spoil", every=0.1, **{"from": "snout"}, count=6, speed=0.35, spread=0.6, up=0.15),
                 fx(0.3, sound="block.gravel.break", volume=2.4, pitch=0.5)],
        "surface": [fx(0.3, sound="entity.warden.emerge", volume=2.4, pitch=0.8),
                    fx(0.45, "spoil", **{"from": "maw"}, count=30, speed=0.5, spread=1.4, up=0.2),
                    fx(0.45, "spoil_dust", **{"from": "maw"}, ground=1, ring=3.0, count=24, speed=0.3)],
        "thrash": [fx([0.0, 1.0], "goad_spark", every=0.1, **{"from": "coils"}, count=2, speed=0.15),
                   fx(0.0, sound="block.respawn_anchor.charge", volume=2.0, pitch=1.4, note="the goad crackles"),
                   fx(1.0, sound="entity.warden.roar", volume=2.4, pitch=0.7),
                   fx([1.0, 2.9], "goad_spark", every=0.15, **{"from": "lamp"}, count=2, speed=0.2),
                   fx([1.0, 2.9], sound="entity.evoker_fangs.attack", every=0.25, volume=1.6, pitch=0.6)],
        "breach": [fx(0.1, sound="entity.warden.emerge", volume=2.6, pitch=0.6),
                   fx([0.0, 0.6], "spoil", every=0.1, **{"from": "maw"}, count=8, speed=0.45, spread=0.8, up=0.2),
                   fx(0.9, sound="entity.ravager.roar", volume=2.6, pitch=0.45, note="apex: the seams open"),
                   fx([1.0, 2.3], "blood", every=0.3, **{"from": "seams"}, count=1, spread=0.2, up=-0.03),
                   fx(2.0, sound="block.gravel.break", volume=2.4, pitch=0.5),
                   fx([2.0, 2.5], "spoil", every=0.1, **{"from": "snout"}, count=6, speed=0.4, spread=0.8, up=0.2)],
        "coil": [fx([0.0, 2.0], sound="block.chain.step", every=0.3, volume=1.4, pitch=0.6),
                 fx([0.0, 2.0], "spoil_dust", every=0.2, **{"from": "belly"}, count=2, spread=0.4),
                 fx(2.0, sound="entity.warden.angry", volume=2.4, pitch=0.5, note="the coil closes"),
                 fx(2.05, "grit", **{"from": "plates"}, count=3, speed=0.25)],
        "chain_break": [fx(at, sound="block.chain.break", volume=2.0 + 0.3 * k, pitch=0.6 - 0.05 * k, note="a heave")
                        for k, at in enumerate((1.3, 2.7, 4.1))]
        + [fx(at, "chain_spark", **{"from": "chain"}, count=6, speed=0.25) for at in (1.3, 2.7, 4.1)]
        + [fx(4.4, sound="block.anvil.break", volume=2.6, pitch=0.5, note="the anchor tears out of the wall"),
           fx(4.4, sound="entity.generic.explode", volume=1.6, pitch=0.6),
           fx([4.4, 5.4], "chain_spark", every=0.1, **{"from": "chain"}, count=3, speed=0.3),
           fx(5.7, sound="entity.ravager.roar", volume=3.0, pitch=0.5, note="the roar: phase two"),
           fx(5.7, "goad_spark", **{"from": "lamp"}, count=12, speed=0.25)],
        "unseam": [fx(0.6, sound="block.chain.break", volume=2.2, pitch=1.4, note="the wire bursts"),
                   fx(0.6, "grit", **{"from": "tail_mouth"}, count=10, speed=0.4, spread=0.2),
                   fx(0.62, "blood", **{"from": "tail_mouth"}, count=10, speed=0.25),
                   fx(0.7, sound="entity.warden.roar", volume=2.4, pitch=1.3, note="the second maw")],
        "summon": [fx(0.4, sound="entity.warden.emerge", volume=3.0, pitch=0.5),
                   fx([0.6, 1.6], "spoil", every=0.1, **{"from": "maw"}, count=10, speed=0.5, spread=1.2, up=0.25),
                   fx(0.7, "spoil_dust", **{"from": "maw"}, ground=1, ring=4.0, count=40, speed=0.35),
                   fx(2.0, sound="entity.ravager.roar", volume=3.0, pitch=0.45, note="the jaws flower"),
                   fx(3.6, sound="block.beacon.activate", volume=2.0, pitch=0.7, note="the goad lamp lights"),
                   fx(3.6, "goad_spark", **{"from": "lamp"}, count=10, speed=0.2)],
        "death": [fx(0.1, sound="entity.warden.death", volume=2.6, pitch=0.6),
                  fx([0.3, 1.2], "blood", every=0.15, **{"from": "seams"}, count=1, spread=0.2, up=-0.02)]
        + [fx(1.4 + 0.3 * i, sound="block.anvil.land", volume=0.9, pitch=1.3 - 0.03 * i) for i in range(SEGS)]
        + [fx(1.4 + 0.3 * i, "grit", bone=PLATES[i], at=[0, 30, 20], count=3, speed=0.2) for i in range(SEGS)]
        + [fx(5.9, "goad_spark", **{"from": "lamp"}, count=4, speed=0.05)],
    }
    return {"_doc": "What each Sapper Leviathan clip throws off, on the clip's own clock (anim_fx.py bakes it in; "
                    "BossFx plays it). The server keeps what lands: the lunge, the clod, the sweep's lane, the coil. "
                    "Written by sapper_leviathan_rig.py. Seconds; points are model pixels from each bone's pivot.",
            "points": points, "clips": clips}
