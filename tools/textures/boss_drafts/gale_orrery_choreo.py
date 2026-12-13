#!/usr/bin/env python3
"""Write the Gale Orrery's and its planets' choreographies (``*.choreo.json``, baked by ``anim.py`` in ``bosses.py``).

    python3 tools/textures/boss_drafts/gale_orrery_choreo.py

Ian, 2026-12-03: the Orrery "needs more gimbal, animation", and its orbs "a better orbitting". Its poses are computed
here rather than typed, because the gale ring's eight slabs open and close along their own radii and a key must list
every bone it holds (a bone a key leaves out is at rest there). Run this, then ``bosses.py``.

The idle (24 s loop, on the "move" controller) turns everything at once and at its own rate: the gale ring about the
upright axis (once every 12 s), the inner gimbal rocking ±35° on its pins every 12 s while its hoop turns back through
them once in the loop (#2043: it creeps round once every 24 s, never in step with the ring), planet A round its arm
three times every 12 s and B the other way twice, each planet on its own axis, B's moon round B, the storm churning,
the pearl spinning, the bob swinging.
Action clips (on "action") never key those spinning bones, so a gust or a strike never stops the clockwork. The
crackle (4 s loop, on its own "crackle" controller) keys only the storm's bolts, flicking them on and off (#2003).

Server timings these clips are cut to (``GaleOrreryEntity``): the gust's tell is 1.0 s (``TELEGRAPH_TICKS``) and the
gust clip starts from its coiled pose; a strike lands 1.5 s after its call (``STRIKE_TELEGRAPH_TICKS``); the planets
break loose 0.45 s into the release (``RELEASE_TICKS``); the summon is B08's 24 beats at 150 bpm (``SUMMON_TICKS``).
The moves that make it travel and strike (Ian, 2026-12-03: fights that don't feel flat) are cut to theirs too: the
sweep lands at 0.8 s (``OrreryBlows``), the downdraft at 1.3 s, the low pass runs from 1.5 s to 2.2 s (``OrreryPass``),
the alignment discharges at 2.5 s (``OrrerySyzygy``), the settle is its 3.5 s lull, and the death falls from 2.5 s and
crashes at 3.75 s (``OrreryDeath``).
"""
from __future__ import annotations

import json
import math
import os
import random

import loose_storm
from gale_orrery_rig import BOLTS, STORM_PUFFS, puff_centre

HERE = os.path.dirname(os.path.abspath(__file__))
CY = 36.0
SEGMENTS = [f"segment_{i}" for i in range(8)]
EDGES = [f"edge_{i}" for i in range(8)]
PUFFS = {f"puff_{i}": tuple(puff_centre(c)) for i, (c, _, _) in enumerate(STORM_PUFFS)}

Pose = dict[str, dict[str, list[float]]]


def r3(v) -> list[float]:
    return [round(float(c), 3) for c in v]


def flare(d: float, lift: float = 0.0) -> Pose:
    """Every gale slab (and its lip) moved d along its own radius: open (+) or clapped in (-)."""
    out: Pose = {}
    for i, (seg, edge) in enumerate(zip(SEGMENTS, EDGES)):
        th = math.radians(22.5 + 45 * i)
        pos = r3((d * math.cos(th), d * math.sin(th) + lift, 0))
        out[seg] = {"position": pos}
        out[edge] = {"position": pos}
    return out


def puffs(k: float) -> Pose:
    """The storm's puffs drawn in toward the glass's heart (k < 0) or blown out past their places (k > 0)."""
    return {p: {"position": r3((k * x, k * (y - CY), k * z))} for p, (x, y, z) in PUFFS.items()}


def merge(*poses: Pose) -> Pose:
    out: Pose = {}
    for p in poses:
        for bone, chans in p.items():
            out.setdefault(bone, {}).update(chans)
    return out


def body(rot=(0, 0, 0), pos=(0, 0, 0)) -> Pose:
    return {"core": {"rotation": r3(rot), "position": r3(pos)}}


def key(t: float, pose: Pose, ease: str = "in_out") -> dict:
    return {"t": t, "ease": ease, "pose": pose}


def wave(bone: str, axis: int, amp: float, period: float, length: float, kind: str = "rotation",
         phase: int = 0) -> list[tuple[float, dict]]:
    """A sine-like swing as quarter-period keys (out to the peak, in to the middle)."""
    out = []
    steps = int(round(length / (period / 4)))
    for s in range(steps + 1):
        v = [0.0, 0.0, 0.0]
        v[axis] = amp * (0, 1, 0, -1)[(s + phase) % 4]
        out.append((s * period / 4, {bone: {kind: v}}, "out" if (s + phase) % 2 else "in"))
    return out


EASE = {"linear": lambda x: x, "in_out": lambda x: 0.5 - 0.5 * math.cos(math.pi * x),
        "in": lambda x: 1.0 - math.cos(math.pi * x / 2.0), "out": lambda x: math.sin(math.pi * x / 2.0)}


def layered(length: float, layers: list[list[tuple]], step: float = 0.2) -> list[dict]:
    """Keys every ``step`` seconds carrying several independent swings and spins on one clock, each layer eased by its
    own segments (a spin linear, a swing out to its peak and in to its middle), joined linearly between samples."""
    keys = []
    for n in range(int(round(length / step)) + 1):
        t = min(length, n * step)
        pose: Pose = {}
        for layer in layers:
            for (ta, pa, _), (tb, pb, eb) in zip(layer, layer[1:]):
                if ta - 1e-9 <= t <= tb + 1e-9:
                    x = 0.0 if tb == ta else (t - ta) / (tb - ta)
                    s = EASE[eb](min(1.0, max(0.0, x)))
                    for bone, chans in pb.items():
                        for kind, vb in chans.items():
                            va = pa.get(bone, {}).get(kind, [0, 0, 0])
                            pose.setdefault(bone, {})[kind] = r3([a + (b - a) * s for a, b in zip(va, vb)])
                    break
        keys.append(key(round(t, 4), pose, "linear"))
    return keys


def spin(bone: str, turns: float, length: float, axis: int = 1) -> list[tuple]:
    """A steady turn, linear from start to end."""
    n = 1
    out = []
    for s in range(n + 1):
        v = [0.0, 0.0, 0.0]
        v[axis] = 360.0 * turns * s / n
        out.append((length * s / n, {bone: {"rotation": v}}, "linear"))
    return out


def idle() -> dict:
    length = 24.0
    layers = [
        spin("gale_ring", 2, length), spin("orbit_spin", 6, length), spin("orbit_spin_b", -4, length),
        spin("planet_a", -8, length), spin("planet_b", 8, length), spin("pearl", 6, length),
        spin("storm", -2, length),
        wave("gimbal", 0, 30, 12, length), spin("gimbal_spin", -1, length),
        wave("core", 1, 1.5, 6, length, "position"), wave("vane", 0, 3, 3, length),
        wave("bob", 2, 4, 4, length),
    ]
    for n, p in enumerate(PUFFS):
        layers.append(wave(p, 1, 0.8, 3, length, "position", phase=n))
    keys = layered(length, layers)
    return {"length": length, "loop": True, "keys": keys}


COILED = merge(flare(3.5), body((-12, 0, 0), (0, 2, 0)), puffs(-0.45), {"vane": {"rotation": [-6, 0, 0]}})


def gust_windup() -> dict:
    """1.0 s: the ring opens to take the wind, the body rears back, the storm is drawn in; held past the gust's cue."""
    return {"length": 1.25, "loop": False, "keys": [
        key(0.0, {}),
        key(0.15, merge(body((3, 0, 0)), flare(-0.5)), "out"),
        key(0.85, COILED, "in_out"),
        key(1.0, merge(COILED, flare(3.9)), "out"),
        key(1.25, COILED, "in_out")]}


def gust() -> dict:
    """0.6 s from the coiled pose: the slabs clap in, the body lunges, the storm blows out; then it settles."""
    return {"length": 0.7, "loop": False, "keys": [
        key(0.0, COILED),
        key(0.1, merge(flare(-1.5), body((14, 0, 0), (0, -1, 0)), puffs(0.9), {"vane": {"rotation": [8, 0, 0]}}),
            "in_cubic"),
        key(0.32, merge(flare(0.8), body((-4, 0, 0)), puffs(0.3)), "out_back"),
        key(0.7, {}, "in_out")]}


def lightning_call() -> dict:
    """The storm gathers for 1.5 s and the strike lands on the beat it cracks; then it shakes itself still."""
    gather = merge(body((-8, 0, 0), (0, 4, 0)), flare(2.0), puffs(-0.8))
    return {"length": 2.1, "loop": False, "keys": [
        key(0.0, {}),
        key(0.3, merge(body((-5, 0, 0), (0, 3, 0)), puffs(-0.5)), "out"),
        key(1.2, gather, "in_out"),
        key(1.42, merge(gather, flare(2.8), body((-10, 0, 0), (0, 4.5, 0))), "in_quad"),
        key(1.5, merge(body((6, 0, 4), (0, 1, 0)), flare(-1.0), puffs(1.2)), "in_cubic"),
        key(1.7, merge(body((-2, 0, -2), (0, 1.5, 0)), flare(0.6), puffs(0.4)), "out_back"),
        key(2.1, {}, "in_out")]}


def release() -> dict:
    """Half health: the orbit winds back and whips, flinging both planets loose at 0.45 s; the body reels."""
    return {"length": 2.0, "loop": False, "keys": [
        key(0.0, {}),
        key(0.35, merge(body((-10, 0, 0), (0, 2, 0)), {"orbit": {"rotation": [0, -40, 0]}}, flare(1.0)), "in_out"),
        key(0.45, merge(body((10, 0, -6), (0, -1, 0)), {"orbit": {"rotation": [0, 60, 0]}}, flare(3.0)), "in_cubic"),
        key(0.9, merge(body((-3, 0, 3)), {"orbit": {"rotation": [0, 20, 0]}}, flare(-0.5)), "out_back"),
        key(1.4, merge(body((2, 0, -1)), {"orbit": {"rotation": [0, 0, 0]}}), "in_out"),
        key(2.0, {}, "in_out")]}


def summon() -> dict:
    """B08's first 24 beats (150 bpm), as the reveal scene cuts them: dead and sunk two bars, the lightning on beat 6,
    the eight slabs snapping out one a beat (7 to 14), the vane and gimbal righting on 15, the rise by 18, the rear on
    21 and the first gust on 23. The spinning bones are keyed here too: the idle waits while the summon plays."""
    dead_slab = {}
    for i, seg in enumerate(SEGMENTS):
        th = math.radians(22.5 + 45 * i)
        # Slack and askew, hanging out from the ring and a little down, never in through the planets' paths (Ian,
        # 2026-12-03: "The orrery's rotating rings shouldn't cut through the planets").
        tilt = (18 if i % 2 else -18, 0, 8 if i % 3 else -8)
        pos = r3((2.5 * math.cos(th), 2.5 * math.sin(th) - 1.5 - 0.5 * (i % 3), 0))
        dead_slab[seg] = {"position": pos, "rotation": list(tilt)}
        dead_slab[EDGES[i]] = {"position": pos, "rotation": list(tilt)}
    dead_rig = {"gimbal": {"rotation": [70, 0, 0]}, "orbit_spin": {"rotation": [0, 30, 0]},
                "orbit_spin_b": {"rotation": [0, -50, 0]}, "vane": {"rotation": [0, 0, 40]},
                "bob": {"rotation": [0, 0, 25]}}
    dead = merge(dead_slab, dead_rig, body((16, 0, -12), (0, -8, 0)), puffs(-0.9))
    keys = [key(0, dead), key(5.0, dead), key(5.5, merge(dead, body((14, 0, -10), (0, -7.5, 0))), "in_out"),
            key(6.0, merge(dead, body((8, 0, -6), (0, -6, 0)), puffs(0.3), {"gimbal": {"rotation": [40, 0, 0]},
                                                                           "bob": {"rotation": [0, 0, -10]}}),
                "in_cubic")]
    woke = merge(dead_rig, {"gimbal": {"rotation": [40, 0, 0]}, "bob": {"rotation": [0, 0, -4]}},
                 body((10, 0, -7), (0, -6, 0)))
    slabs = dict(dead_slab)
    keys.append(key(6.5, merge(slabs, woke), "out"))
    for i in range(8):
        beat = 7 + i
        keys.append(key(beat, merge(slabs, woke, body((10 - i * 0.5, 0, -7 + i * 0.4), (0, -6 + i * 0.1, 0))),
                        "in_out"))
        slabs.pop(SEGMENTS[i])
        slabs.pop(EDGES[i])
        keys.append(key(beat + 0.5, merge(slabs, woke, body((10 - i * 0.5, 0, -7 + i * 0.4), (0, -6 + i * 0.1, 0))),
                        "out_back"))
    low = body((6, 0, -4), (0, -5, 0))
    keys += [key(15.0, low, "out_back"),
             key(18.0, {}, "in_out"),
             key(21.0, COILED, "in_out"),
             key(23.0, COILED, "in_out"),
             key(23.25, merge(flare(-1.5), body((14, 0, 0), (0, -1, 0)), puffs(0.9)), "in_cubic"),
             key(23.6, merge(flare(0.6), body((-3, 0, 0))), "out_back"),
             key(24.0, {}, "in_out")]
    return {"bpm": 150, "beats": 24, "loop": False, "keys": keys}


def death() -> dict:
    """5 s, held (``OrreryDeath``): its gears jam and grind (it seizes and jolts, the ring stuttering open and shut), it
    sags still, then falls (the server carries it down from 2.5 s) tipping onto its side, and crashes at 3.75 s: the
    slabs tear off and lie thrown about the wreck."""
    def fallen(depth: float, spin_by: float) -> Pose:
        out: Pose = {}
        for i, (seg, edge) in enumerate(zip(SEGMENTS, EDGES)):
            th = math.radians(22.5 + 45 * i)
            # Torn outward as they fall, the top ones furthest, so none drops through the arms in the middle.
            out_by = 6 + 20 * max(0.0, math.sin(th)) ** 2 * min(1.0, depth / 12)
            # The lower ones part round the bob that swings down between them, and neighbours fall a slab's
            # thickness apart front to back, so none lies through another or through the weight (#2161).
            pos = r3((out_by * math.copysign(1, math.cos(th)) if math.sin(th) > 0
                      else (6 + 10 * min(1.0, depth / 12)) * math.copysign(1, math.cos(th)),
                      -depth - 4 * (i % 3) - 8 * math.sin(th) ** 2, 12 * ((i % 2) * 2 - 1) * min(1.0, depth / 10)))
            rot = r3((spin_by * (1 if i % 2 else -1), spin_by * 0.5, spin_by * (0.7 if i % 3 else -0.7)))
            out[seg] = {"position": pos, "rotation": rot}
            out[edge] = {"position": pos, "rotation": rot}
        return out
    slump = {"gimbal": {"rotation": [80, 0, 0]}, "vane": {"rotation": [0, 0, 60]}, "bob": {"rotation": [0, 0, 40]}}
    sagged = merge(body((14, 0, -12), (0, -4, 0)), flare(2.6, -1.5), {"vane": {"rotation": [0, 0, 30]}},
                   puffs(-0.5))
    keys = [key(0.0, {}), key(0.15, merge(body((0, 0, 8), (0, 1, 0)), flare(2.0)), "out")]
    # The jam: each jolt a little harder, the ring caught half open and slipping.
    for n, (t, x, z, d) in enumerate([(0.3, -4, -5, 0.4), (0.45, 5, 6, 2.4), (0.6, -3, -7, 0.8), (0.8, 6, 9, 2.8),
                                      (1.0, -2, -4, 1.2), (1.2, 7, 10, 3.0)]):
        keys.append(key(t, merge(body((x, 0, z), (0, -0.25 * n, 0)), flare(d), puffs(-0.1 * n)), "in_out"))
    keys += [key(1.5, merge(body((4, 0, 7), (0, -2, 0)), flare(2.2), puffs(-0.6)), "in_out"),
             key(2.4, sagged, "in_out"),
             key(2.5, sagged, "linear"),
             key(3.6, merge(body((40, 0, -50), (0, -6, 0)), flare(3.0, -2.0), slump, puffs(-0.8),
                            {"bob": {"rotation": [0, 0, 0]}}), "in_quad"),  # the bob hangs true until the slabs part
             key(3.75, merge(fallen(10, 80), slump, body((55, 0, -70), (0, -8, 0)), puffs(-0.9)), "in_cubic"),
             key(4.1, merge(fallen(14, 140), slump, body((50, 0, -66), (0, -9, 0)), puffs(-0.9)), "out_back"),
             key(5.0, merge(fallen(16, 150), slump, body((52, 0, -68), (0, -9, 0)), puffs(-0.9)), "out")]
    return {"length": 5.0, "loop": "hold", "keys": keys}


def sweep() -> dict:
    """1.5 s (``OrreryBlows.SWEEP_*``): it coils, twisting back with the ring spread, and at 0.8 s pitches forward and
    round so the gale ring scythes low through the arc in front of it; follow-through, then it rights itself."""
    coiled = merge(body((-20, -28, 6), (0, 3, 0)), flare(3.2), puffs(-0.4), {"vane": {"rotation": [-8, 0, 0]}},
                   {"bob": {"rotation": [0, 0, -15]}})
    return {"length": 1.5, "loop": False, "keys": [
        key(0.0, {}),
        key(0.15, merge(body((-6, -10, 0), (0, 1, 0)), flare(1.0)), "out"),
        key(0.65, coiled, "in_out"),
        key(0.8, merge(body((34, 26, -8), (0, -5, 0)), flare(-1.2), puffs(0.8)), "in_cubic"),
        key(0.95, merge(body((38, 30, -10), (0, -6, 0)), flare(-0.8), puffs(0.5)), "out"),
        key(1.5, {}, "in_out")]}


def downdraft() -> dict:
    """2.4 s (``OrreryBlows.DOWN_*``): it hunkers, the ring spread wide and the bob drawn up taut under the cage, the storm
    drawn in; at 1.3 s it slams down (the server drops it two blocks) and the ring claps; it hangs low after."""
    # The bob winds up 1 px, the slack its chain has in the cap's eye: at 8 and at 5 it drew chain_link_0-2 up through
    # the cap and the glass, and the unclip pass then kinked the chain 40 degrees aside and left it there. The slam
    # drops the body 4 px, not 10, since the server already drops it two blocks and the clip's drop sank it 11 px
    # below its hang (#3098).
    wound = {"bob": {"position": [0, 1, 0]}, "vane": {"rotation": [-10, 0, 0]}}
    return {"length": 2.4, "loop": False, "keys": [
        key(0.0, {}),
        key(0.2, merge(body((-4, 0, 0), (0, 2, 0)), flare(1.0)), "out"),
        key(1.1, merge(body((-10, 0, 0), (0, 6, 0)), flare(4.0), puffs(-0.8), wound), "in_out"),
        key(1.25, merge(body((-12, 0, 2), (0, 7, 0)), flare(4.3), puffs(-0.85), wound), "in_out"),
        key(1.3, merge(body((4, 0, 0), (0, -4, 0)), flare(-1.6), puffs(1.2), {"bob": {"position": [0, -3, 0]}}),
            "in_cubic"),
        key(1.5, merge(body((-2, 0, 0), (0, -3, 0)), flare(0.6), puffs(0.4), {"bob": {"position": [0, -1, 0]}}),
            "out_back"),
        key(2.4, {}, "in_out")]}


def low_pass() -> dict:
    """2.8 s (``OrreryPass``): through the 1.5 s tell it rears and draws back, the ring spread; then it pitches nose
    down, slabs streamlined, for the run down its lane (1.5 to 2.2 s), and flares out at the end to brake."""
    return {"length": 2.8, "loop": False, "keys": [
        key(0.0, {}),
        key(0.3, merge(body((-8, 0, 0), (0, 3, 0)), flare(1.5)), "out"),
        key(1.2, merge(body((-22, 0, 0), (0, 5, 0)), flare(3.0), puffs(-0.6), {"vane": {"rotation": [-12, 0, 0]}}),
            "in_out"),
        key(1.45, merge(body((-24, 0, 4), (0, 5.5, 0)), flare(3.3), puffs(-0.7)), "in_out"),
        key(1.6, merge(body((30, 0, 0), (0, -2, 0)), flare(-1.5), puffs(0.6), {"vane": {"rotation": [10, 0, 0]}}),
            "in_cubic"),
        key(2.15, merge(body((26, 0, -4), (0, -2, 0)), flare(-1.2), puffs(0.4)), "linear"),
        key(2.35, merge(body((-14, 0, 6), (0, 2, 0)), flare(3.0), puffs(0.9)), "out_back"),
        key(2.8, {}, "in_out")]}


def syzygy() -> dict:
    """3.4 s (``OrrerySyzygy``): it rises with the ring opening wider and wider and the storm drawn into the glass while
    the planets line up; at 2.5 s it discharges down the line, and it ends sagging into the settle."""
    return {"length": 3.4, "loop": False, "keys": [
        key(0.0, {}),
        key(0.4, merge(body((-6, 0, 0), (0, 4, 0)), flare(1.5), puffs(-0.3)), "out"),
        key(1.0, merge(body((-10, 0, 0), (0, 6, 0)), flare(3.6), puffs(-0.9), {"vane": {"rotation": [-6, 0, 0]}}),
            "in_out"),
        key(1.7, merge(body((-11, 0, 2), (0, 6.5, 0)), flare(3.9), puffs(-0.95)), "in_out"),
        key(2.2, merge(body((-12, 0, -2), (0, 7, 0)), flare(4.2), puffs(-1.0)), "in_out"),
        key(2.4, merge(body((-14, 0, 0), (0, 7.5, 0)), flare(4.5), puffs(-1.0)), "in_quad"),
        key(2.5, merge(body((10, 0, 0), (0, 0, 0)), flare(-1.5), puffs(1.4)), "in_cubic"),
        key(2.75, merge(body((-4, 0, 3), (0, 2, 0)), flare(1.0), puffs(0.5)), "out_back"),
        key(3.4, merge(body((8, 0, -4), (0, -3, 0)), flare(1.5, -0.5)), "in_out")]}


def settle() -> dict:
    """3.5 s (``OrreryCourse.settle``): the lull after a heavy move, the window to punish it: it sags low and askew, the
    slabs slack and drooping and the vane lolling, sways there, and gathers itself at the end."""
    def sag(x: float, z: float, y: float, d: float, lift: float, lol: float) -> Pose:
        return merge(body((x, 0, z), (0, y, 0)), flare(d, lift), {"vane": {"rotation": [0, 0, lol]}}, puffs(-0.3))
    return {"length": 3.5, "loop": False, "keys": [
        key(0.0, {}),
        key(0.4, sag(10, -6, -4, 1.8, -0.8, 18), "out"),
        key(1.4, sag(12, -8, -4.5, 2.0, -1.0, 22), "in_out"),
        key(2.4, sag(9, -5, -4, 1.7, -0.7, 16), "in_out"),
        key(3.0, sag(10, -6, -4, 1.8, -0.8, 18), "in_out"),
        key(3.5, {}, "in_out")]}


def crackle(seed: int = 2003) -> dict:
    """The storm's electricity in the glass (#2003, on its own "crackle" controller, sped up as the Orrery is hurt): a
    4 s loop keyed every frame, each bolt dark (scale 0) or lit. A bolt snaps on for 2 or 3 frames, never more than
    two at once and never the same bolt twice running, and strikes next somewhere else, turned at least 60 degrees
    about the upright; it turns while dark, a frame after it goes out, so no lit bolt ever sweeps."""
    fps, length = 20, 4.0
    rnd = random.Random(seed)
    frames, n = int(length * fps), len(BOLTS)
    lit = [[False] * n for _ in range(frames + 1)]
    turned, free_at, last, strikes = [rnd.randrange(0, 360, 15) for _ in range(n)], [0] * n, -1, []
    for f in range(frames - 4):
        if sum(lit[f]) >= 2 or rnd.random() > 0.3:
            continue
        pick = [i for i in range(n) if not lit[f][i] and free_at[i] <= f and i != last]
        if not pick:
            continue
        fewest = min(sum(s[0] == j for s in strikes) for j in pick)
        i = rnd.choice([j for j in pick if sum(s[0] == j for s in strikes) == fewest])
        dur, yaw = rnd.choice((2, 2, 3)), turned[i]
        while min(abs(yaw - turned[i]) % 360, 360 - abs(yaw - turned[i]) % 360) < 60:
            yaw = rnd.randrange(0, 360, 15)
        turned[i], free_at[i], last = yaw, f + dur + 3, i
        strikes.append((i, f, dur, yaw))
        for k in range(f, f + dur):
            lit[k][i] = True
    keys = []
    for f in range(frames + 1):
        pose: Pose = {}
        for i in range(n):
            mine = [s for s in strikes if s[0] == i]
            # Its yaw: the strike it is in or went out of a frame ago, else the next one (round the loop).
            now = next((s for s in mine if s[1] <= f <= s[1] + s[2]), None)
            ahead = now or next((s for s in mine if s[1] > f), mine[0] if mine else None)
            s = 1.0 if lit[f][i] else 0.0
            pose[f"bolt_{i}"] = {"scale": [s, s, s], "rotation": [0.0, float(ahead[3] if ahead else 0), 0.0]}
        keys.append(key(round(f / fps, 4), pose, "linear"))
    return {"length": length, "loop": True, "keys": keys}


def orrery() -> dict:
    springs = {
        "bob": {"driver": "core", "stiffness": 30, "damping": 3, "gain": 0.2, "limit": 25, "axes": [1, 0, 1]},
        "chain_link_1": {"driver": "bob", "stiffness": 60, "damping": 5, "gain": 0.08, "limit": 10, "axes": [1, 0, 1]},
        "chain_link_2": {"driver": "chain_link_1", "stiffness": 60, "damping": 5, "gain": 0.08, "limit": 10,
                         "axes": [1, 0, 1]},
        "vane": {"driver": "core", "stiffness": 80, "damping": 5, "gain": 0.1, "limit": 12, "axes": [1, 0, 1]},
    }
    return {"model": "gale_orrery", "fps": 20, "springs": springs, "clips": {
        "idle": idle(), "gust_windup": gust_windup(), "gust": gust(), "lightning_call": lightning_call(),
        "release": release(), "summon": summon(), "death": death(), "crackle": crackle(), "sweep": sweep(),
        "downdraft": downdraft(), "pass": low_pass(), "syzygy": syzygy(), "settle": settle()}}


def planet() -> dict:
    """A loose planet: tilted on its axis and spinning (its moon round it), bobbing; it rises and shudders for 1.25 s
    before each swing at its target; knocked out, it tumbles and drops."""
    length = 2.0
    idle_keys = layered(length, [
        spin("planet_a", 1, length), spin("planet_b", 1, length),
        wave("planet", 1, 0.5, 2, length, "position")])
    tilt = {"rotation": [12, 0, 8]}
    for k in idle_keys:
        k["pose"].setdefault("planet", {}).update(tilt)
    aim = [key(0.0, {"planet": tilt}),
           key(0.25, {"planet": {"rotation": [6, 0, 14], "position": [0, 1, 0]}}, "out"),
           key(0.5, {"planet": {"rotation": [18, 0, 2], "position": [0, 1.5, 0]}}, "in_out"),
           key(0.7, {"planet": {"rotation": [4, 0, 16], "position": [0, 2, 0]}}, "in_out"),
           key(0.9, {"planet": {"rotation": [20, 0, 0], "position": [0, 2.5, 0]}}, "in_out"),
           key(1.05, {"planet": {"rotation": [8, 0, 12], "position": [0, 2.5, 0]}}, "in_out"),
           key(1.25, {"planet": {"rotation": [12, 0, 8], "position": [0, -0.5, 0]}}, "in_cubic")]
    knockout = [key(0.0, {"planet": tilt}),
                key(0.15, {"planet": {"rotation": [30, 25, -16], "position": [0, 1, 0]}}, "out"),
                key(0.4, {"planet": {"rotation": [-20, 60, 24], "position": [0, -1, 0]}}, "in_out"),
                key(0.7, {"planet": {"rotation": [50, 90, -30], "position": [0, -4, 0]}}, "in_quad"),
                key(1.0, {"planet": {"rotation": [90, 100, -40], "position": [0, -6, 0]}}, "in_quad")]
    return {"model": "orrery_planet", "fps": 20, "springs": {
        "moon": {"driver": "planet", "stiffness": 50, "damping": 4, "gain": 0.1, "limit": 15}},
        "clips": {"idle": {"length": length, "loop": True, "keys": idle_keys},
                  "aim": {"length": 1.25, "loop": False, "keys": aim},
                  "knockout": {"length": 1.0, "loop": "hold", "keys": knockout}}}


def main() -> None:
    import boss_finishers  # Apogee's own clips (#2056), kept through a rerun
    for name, data in (("gale_orrery", orrery()), ("orrery_planet", planet()), ("loose_storm", loose_storm.choreo())):
        if name in boss_finishers.RECIPES:
            data["clips"] = boss_finishers.add(name, data["clips"])
        path = os.path.join(HERE, name + ".choreo.json")
        with open(path, "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", path)


if __name__ == "__main__":
    main()
