#!/usr/bin/env python3
"""The Ooze Regent's and its gel corks' clips as key poses for ``anim.py`` (written by ``ooze_regent_rig.py``; their
effects are ``ooze_regent_fx.py``). Ticks are the plan's (docs/bosses/02-ooze-regent.md); a clip is ticks / 20 s.

Four controllers, each keying its own bones, so a gape stays open while the Regent spits:

- ``move``: ``idle`` (it breathes), ``walk`` (it flows: the front pours forward, the back drags after).
- ``gel`` (ambient, over everything): the jiggle (``wob``, ``mid_wob``, ``top_wob``: a wobble that runs up the tiers,
  each a beat behind the one below), the nucleus's heartbeat, bubbles rise and pop, beads swell and fall down the
  rinds, what it swallowed drifts. Only the clench, wake, finisher and death clips key the nucleus as well.
- ``gape``: the rinds and septum, which hold the gape's state between cues. ``gape_open`` / ``gape_two`` (30 ticks:
  the face quivers, then sags open, held), ``clench`` / ``clench_two`` (the 40-tick tell, the nucleus racing, the
  Clench on tick 40), ``half_clench_front`` / ``_back`` (the septum rises at tick 10, that half expels on tick 30).
- ``action``: ``summon``, ``settle``, ``spit``, ``spray``, ``corks``, ``inhale`` (Undertow), ``buffet``, ``drink``,
  ``erupt``, ``surge``, ``sky_slam``, ``wake`` (Dissonant), ``death``, ``half_squeeze_*``, and its finisher
  (docs/bosses/finishers.md): ``subsume`` (the seize), ``subsume_kill`` and ``expel`` (the flinch when it is broken).

The jiggle is three things: the ambient wobble, springs on ``mid`` and ``top`` (``SPRINGS``: every lean the gel makes
carries up through the tiers, overshoots and wobbles out), and ``shiver``: after every landing, slosh and gulp the gel
rings down in squash and stretch, the upper tiers a beat behind.

Signs (``geo_preview.rot``): +x on ``gel`` or a tier leans it forward (its top toward -z). Squash and stretch are
scales: the gel's about its foot, keeping its volume, and each tier's in y about its own foot.
"""
from __future__ import annotations

import math

from ooze_regent_rig import BASE_H, BEAD_FEET, LOBES, POD, RIND_H, SKIRT

FPS = 20
RIND_DOWN = -RIND_H  # a rind's full drop: its height, into the ground
FOOT_Z = max([SKIRT[1]] + [abs(c[2]) + s[2] / 2 for c, s in LOBES])
"""How far the puddle runs fore and aft of the gel's pivot: a lean dips that edge by ``FOOT_Z`` sin(lean), so
``body`` lifts the gel by as much and the foot stays on the ground (#3138)."""
SPRINGS = {"mid": {"driver": "gel", "stiffness": 60, "damping": 5.5, "gain": 0.4, "limit": 14, "axes": [1, 0, 1]},
           "top": {"driver": "mid", "stiffness": 50, "damping": 4.5, "gain": 0.5, "limit": 22, "axes": [1, 0, 1]},
           # the Sky Slam's bulb lags its pod's curl and wobbles on after it lands
           "pod_bulb": {"driver": "pod_8", "stiffness": 80, "damping": 4, "gain": 0.3, "limit": 25, "axes": [1, 0, 1],
                        "only": ["sky_slam"]}}


def r3(v) -> list[float]:
    return [round(float(c), 3) for c in v]


def clip(length: float, keys: list[tuple], loop=False, marks: list[dict] | None = None, **extra) -> dict:
    out = {"length": round(length, 4), "loop": loop,
           "keys": [{"t": round(t, 4), "ease": e, "pose": p} for t, e, p in keys], **extra}
    if marks:
        out["marks"] = marks
    return out


def join(*poses: dict) -> dict:
    out: dict = {}
    for pose in poses:
        for bone, v in pose.items():
            v = {"rotation": v} if isinstance(v, list) else v
            out.setdefault(bone, {}).update(v)
    return out


def mark(t: float, label: str, **extra) -> dict:
    return {"t": t, "label": label, **extra}


def body(sy: float = 1.0, sxz: float | None = None, mid: float = 1.0, top: float = 1.0, lean: float = 0.0,
         sway=((0, 0), (0, 0)), top_lean: float = 0.0, root_y: float = 0.0, mid_lean: float = 0.0,
         mid_w: float = 1.0, top_w: float = 1.0, slosh: tuple[float, float] = (1.0, 0.0)) -> dict:
    """The gel's pose: its squash ``sy`` about its foot (``sxz`` keeps its volume when None), its lean forward (+) in
    degrees and its ``slosh`` (its length along the aim as a scale, and how far forward it has flowed, px); the mid
    and top tiers' stretch (y), width (``mid_w``, ``top_w``), sway ((x, z) px each) and lean; and the whole Regent's
    height (``root_y``, sinking into the pool). A lean lifts the gel so the foot's dipped edge stays on the ground."""
    sxz = 1.0 / math.sqrt(sy) if sxz is None else sxz
    lift = FOOT_Z * sxz * slosh[0] * math.sin(math.radians(abs(lean)))  # keep the dipped edge of the foot on the ground
    pose = {"gel": {"scale": r3([sxz, sy, sxz * slosh[0]]), "rotation": r3([lean, 0, 0]),
                    "position": r3([0, lift, -slosh[1]])},
            "mid": {"scale": r3([mid_w, mid, mid_w]), "position": r3([sway[0][0], 0, sway[0][1]]),
                    "rotation": r3([mid_lean, 0, 0])},
            "top": {"scale": r3([top_w, top, top_w]), "position": r3([sway[1][0], 0, sway[1][1]]),
                    "rotation": r3([top_lean, 0, 0])}}
    if root_y:
        pose["root"] = {"position": r3([0, root_y, 0])}
    return pose


def shiver(t0: float, amp: float, n: int = 4, step: float = 0.13, decay: float = 0.55, lean: float = 0.0) -> list:
    """The gel ringing down after a landing, a slosh or a gulp: ``n`` keys ``step`` s apart after ``t0``, squash and
    stretch by turns (``amp`` first, a share), each ``decay`` of the last, the mid tier a key behind the gel and the
    top two behind, then rest. ``lean`` rocks it fore and aft the same way (the springs carry that up the tiers)."""
    a = [amp * (-decay) ** i for i in range(n)] + [0.0]
    keys = [(t0 + (i + 1) * step, "in_out", body(1 + a[i], mid=1 + 1.3 * (a[i - 1] if i else 0.0),
                                                 top=1 + 1.6 * (a[i - 2] if i > 1 else 0.0),
                                                 lean=lean * (-decay) ** i)) for i in range(n)]
    return keys + [(t0 + (n + 1) * step, "in_out", body())]


def gape(front: float = 0.0, back: float = 0.0, septum: float = 0.0, bulge: float = 0.0,
         shake: tuple[float, float] = (0.0, 0.0)) -> dict:
    """The gape controller's bones: each face rind's drop (``RIND_DOWN`` open), how far the septum stands (0 flat in
    the skirt, 1 the rind's full height), the closed rinds' bulge (0 to 1) through a clench tell, and how much the front and
    back rinds thicken as they shudder before a gape."""
    pose = {"rind_front": {"position": r3([0, front, 0]), "scale": r3([1, 1, 1 + 1.5 * shake[0]])},
            "rind_back": {"position": r3([0, back, 0]), "scale": r3([1, 1, 1 + 1.5 * shake[1]])},
            "septum": {"scale": r3([1, 1 + (RIND_H / 2 - 1) * septum, 1])}}
    if bulge:
        for side, axis in (("left", 0), ("right", 0), ("front", 2), ("back", 2)):
            if (side == "front" and front) or (side == "back" and back):
                continue
            s = [1.0, 1.0, 1.0]
            s[axis] = 1.0 + bulge
            pose[f"rind_{side}"] = {"scale": r3(s), "position": r3([0, bulge, 0])}
    return pose


def pod(grow: float, lean: float = 0.0, bend: float = 0.0, bulb=(1.0, 1.0)) -> dict:
    """The pseudopod's pose: its size (0 hidden, 1 full: a uniform scale on its root, so it grows out of the top), its
    root's lean forward (+, degrees) and the bend at every joint after it (+ curls it forward, alike at each, so it
    makes an even arc), and its bulb's (width, height) scale."""
    pose = {"pod_1": {"scale": r3([grow] * 3), "rotation": r3([lean, 0, 0])}}
    for i in range(2, POD[0] + 1):
        pose[f"pod_{i}"] = {"rotation": r3([bend, 0, 0])}
    pose["pod_bulb"] = {"scale": r3([bulb[0], bulb[1], bulb[0]])}
    return pose


ARC = (19.5, 25.0)
"""The pod's lean and bend at the slam: an arch 5 blocks high whose bulb comes down face first 5.3 blocks out."""


def beat(keys: list[tuple[float, float]]) -> list[dict]:
    """The nucleus's own track: (time, scale) beats, each a quick swell and a slower ease back."""
    return [{"t": t, "ease": "out" if s > 1 else "in_out", "pose": {"scale": [s, s, s]} if s != 1 else {}}
            for t, s in keys]


# -- the move controller ---------------------------------------------------------------------------------------------
def idle() -> dict:
    return clip(3.0, [(0.0, "linear", body()), (1.5, "in_out", body(1.03, mid=1.02, top=1.03)),
                      (3.0, "in_out", body())], loop=True)


def walk() -> dict:
    """An ooze's flow, never a hop: its front pours forward while the tiers lag behind, then its back drags in after
    and the tiers slop forward past it (1.2 s a stride)."""
    return clip(1.2, [(0.0, "linear", body()),
                      (0.3, "in_out", body(0.94, lean=2, sway=((0, 1.5), (0, 3)), slosh=(1.14, 5))),
                      (0.6, "in_out", body(0.97, lean=3, sway=((0, -0.5), (0, 0.5)), slosh=(1.08, 4))),
                      (0.9, "in_out", body(1.04, lean=-1.5, sway=((0, -2), (0, -3.5)), slosh=(0.94, 1))),
                      (1.2, "in_out", body())], loop=True)


# -- the gel controller (ambient) ------------------------------------------------------------------------------------
BUBBLE_RISE = [(20, 2.0, 0.0), (16, 3.0, 0.7), (22, 6.0, 2.5), (9, 3.0, 1.9), (8, 2.0, 1.1), (4, 1.5, 0.4)]
"""Each bubble's rise in px, its period and its offset (s): the loop is 6 s, so every period divides it."""
BEADS = {"front1": (3.0, 0.0), "front2": (6.0, 1.3), "back1": (6.0, 4.1), "left1": (3.0, 1.9), "right1": (6.0, 2.7),
         "sag1": (3.0, 0.8), "sag2": (6.0, 3.3)}
"""Each drip's bead: its period and offset: it swells, stretches, falls to the ground and grows again."""
JIGGLE = {"wob": (0.04, 2.0, 0.0), "mid_wob": (0.06, 3.0, 0.3), "top_wob": (0.08, 4.5, 0.6)}
"""Each wobble bone's sag (a share), its rock (degrees) and its lag (s) behind the base, so the wobble climbs slowly
up the tiers, a heavy ooze's, over a 3 s round."""
WOBBLE = 3.0
HEART = [(0.0, 1.0), (0.08, 1.1), (0.2, 1.0), (0.3, 1.06), (0.45, 1.0), (1.5, 1.0)]
"""The nucleus's heartbeat, lub-dub every 1.5 s."""


def gel_loop() -> dict:
    tracks: dict = {}
    for name, (sq, rock, lag) in JIGGLE.items():
        def w(s: float, rx: float, rz: float) -> dict:
            return {"scale": r3([1 / math.sqrt(1 + s), 1 + s, 1 / math.sqrt(1 + s)]), "rotation": r3([rx, 0, rz])}
        # A slow rock round (a circle) under a sag and recovery twice as fast.
        q = WOBBLE / 4
        tracks[name] = {"period": WOBBLE, "offset": lag, "keys": [
            {"t": 0.0, "ease": "in_out", "pose": w(-sq, 0, rock)}, {"t": q, "ease": "in_out", "pose": w(sq, rock, 0)},
            {"t": 2 * q, "ease": "in_out", "pose": w(-sq, 0, -rock)}, {"t": 3 * q, "ease": "in_out", "pose": w(sq, -rock, 0)},
            {"t": WOBBLE, "ease": "in_out", "pose": w(-sq, 0, rock)}]}
    tracks["nucleus"] = {"period": 1.5, "offset": 0.0, "keys": beat(HEART)}
    tracks["pod_1"] = [{"t": 0.0, "ease": "linear", "pose": {"scale": [0, 0, 0]}}]  # the pod is hidden but in Sky Slam
    for i, (rise, period, offset) in enumerate(BUBBLE_RISE, 1):
        p = period
        tracks[f"bubble_{i}"] = {"period": p, "offset": offset, "keys": [
            {"t": 0.0, "ease": "linear", "pose": {"position": [0, 0, 0], "scale": [0.3, 0.3, 0.3]}},
            {"t": 0.15 * p, "ease": "out", "pose": {"position": r3([0, 0.1 * rise, 0]), "scale": [1, 1, 1]}},
            {"t": 0.85 * p, "ease": "in_out", "pose": {"position": r3([0.5, rise, 0]), "scale": [1.15, 1.15, 1.15]}},
            {"t": 0.9 * p, "ease": "in", "pose": {"position": r3([0.5, rise + 0.5, 0]), "scale": [0.05, 0.05, 0.05]}},
            {"t": 0.999 * p, "ease": "linear", "pose": {"position": [0, 0, 0], "scale": [0.05, 0.05, 0.05]}}]}
    for name, (p, offset) in BEADS.items():
        fall = BEAD_FEET[name] - 1.5  # down to the ground
        tracks[f"drip_{name}_bead"] = {"period": p, "offset": offset, "keys": [
            {"t": 0.0, "ease": "linear", "pose": {"scale": [0.4, 0.4, 0.4]}},
            {"t": 0.55 * p, "ease": "in_out", "pose": {"scale": [1, 1.5, 1]}},
            {"t": 0.72 * p, "ease": "in", "pose": {"scale": [0.75, 2.1, 0.75]}},
            {"t": 0.8 * p, "ease": "in_quad", "pose": {"position": [0, 1.5 - fall, 0], "scale": [0.8, 0.9, 0.8]}},
            {"t": 0.84 * p, "ease": "out", "pose": {"position": [0, 1 - fall, 0], "scale": [1.4, 0.2, 1.4]}},
            {"t": 0.9 * p, "ease": "linear", "pose": {"position": [0, 1 - fall, 0], "scale": [0.05, 0.05, 0.05]}},
            {"t": 0.999 * p, "ease": "linear", "pose": {"scale": [0.05, 0.05, 0.05]}}]}
    for name, turn, bob, period, offset in (("pick", [5, 10, -4], 0.8, 6.0, 0.0), ("femur", [-6, 0, 8], 0.6, 6.0, 2.0),
                                            ("skull", [4, 14, -3], 0.5, 6.0, 3.5)):
        tracks[name] = {"period": period, "offset": offset, "keys": [
            {"t": 0.0, "ease": "linear", "pose": {}},
            {"t": period / 2, "ease": "in_out", "pose": {"rotation": turn, "position": [0, bob, 0]}},
            {"t": period, "ease": "in_out", "pose": {}}]}
    return {"length": 6.0, "loop": True, "tracks": tracks}


# -- the gape controller ---------------------------------------------------------------------------------------------
def gape_open(two: bool) -> dict:
    """The face shudders (the rind thickens and twitches three times), then sags open into the ground."""
    b = 1.0 if two else 0.0

    def q(y: float, k: float) -> dict:
        return gape(front=y, back=y * b, shake=(k, k * b))
    return clip(1.5, [(0.0, "linear", gape()), (0.1, "in_out", q(1.0, 1.0)), (0.2, "in_out", q(-1.0, 0.3)),
                      (0.3, "in_out", q(1.0, 1.2)), (0.4, "in_out", q(-1.5, 0.4)), (0.5, "in_out", q(0.5, 1.0)),
                      (0.65, "in_out", q(-3.0, 0.6)), (1.2, "in_out", q(0.84 * RIND_DOWN, 0.2)),
                      (1.5, "out", gape(RIND_DOWN, RIND_DOWN * b))], loop="hold",
                marks=[mark(1.5, f"Open: walk in through the {'front or back' if two else 'front'} "
                                 f"({'120' if two else '100'} ticks)")])


def clench(two: bool) -> dict:
    """The 40-tick tell: the nucleus races, the closed rinds bulge and the tiers sink; on tick 40 the face snaps shut
    in a squeeze and the gel rings down."""
    back = RIND_DOWN if two else 0.0
    race = [(0.0, 1.0)] + [(t + d, s) for i, t in enumerate((0.0, 0.5, 0.9, 1.2, 1.45, 1.62, 1.76, 1.88))
                           for d, s in ((0.05, 1.1 + 0.025 * i), (0.1, 1.02 + 0.01 * i))]
    return clip(2.5, [(0.0, "linear", join(gape(RIND_DOWN, back), body())),
                      (1.0, "in_out", join(gape(RIND_DOWN, back, bulge=0.6), body(0.98, mid=0.88, top=0.9))),
                      (1.85, "in_out", join(gape(RIND_DOWN, back, bulge=1.0), body(0.96, mid=0.75, top=0.8))),
                      (2.0, "out_cubic", join(gape(bulge=0.4), body(1.12, mid=1.1, top=1.05)))]
                + shiver(2.0, -0.08, n=3, step=0.12),
                tracks={"nucleus": beat(race + [(2.0, 0.8), (2.4, 1.0)])},
                marks=[mark(2.0, "Clench: whoever is inside takes 20% and is thrown 4 blocks out the open face")])


def half_clench(front: bool) -> dict:
    """The septum rises across the middle (tick 10); the clenched half squeezes its divers out of its own face (tick
    30), then the septum sinks and the gape stays open (held). The body's lean is ``half_squeeze_*`` on the action
    controller, cued with it, so the held gape never freezes the idle."""
    rinds = dict(front=RIND_DOWN, back=RIND_DOWN)
    return clip(2.0, [(0.0, "linear", gape(**rinds)), (0.2, "in_out", gape(**rinds)),
                      (0.5, "out_back", gape(septum=1, **rinds)), (1.4, "in_out", gape(septum=1, **rinds)),
                      (1.5, "out_cubic", gape(septum=1, **rinds)), (2.0, "in_out", gape(**rinds))], loop="hold",
                marks=[mark(0.5, "The septum is up: cross to the other half"),
                       mark(1.5, f"Half-Clench: the {'front' if front else 'back'} half throws its divers out (15%)")])


def half_squeeze(front: bool) -> dict:
    sign = 1 if front else -1
    return clip(2.0, [(0.0, "linear", body()), (0.5, "out_back", body(0.99, lean=sign * 2)),
                      (1.4, "in_out", body(0.97, lean=sign * 4, top_lean=sign * 6)),
                      (1.5, "out_cubic", body(1.06, lean=-sign * 2, top_lean=-sign * 3))]
                + shiver(1.5, -0.05, n=3, step=0.12, lean=sign * 2))


# -- the action controller -------------------------------------------------------------------------------------------
def summon() -> dict:
    """Out of the pool (60 ticks): at first only the crown stands above the gel, as its omen does; it lifts, dips,
    and the mound heaves up through it tall and thin, splats and rings down."""
    return clip(3.0, [(0.0, "linear", body(root_y=-50)), (0.6, "in_out", body(root_y=-46)),
                      (0.85, "in_out", body(root_y=-48)),
                      (1.9, "out_cubic", body(1.22, mid=1.15, top=1.2, root_y=4)),
                      (2.2, "in_quad", body(0.78, mid=0.85, top=0.8))] + shiver(2.2, 0.12, n=5, step=0.13),
                marks=[mark(3.0, "Risen: it can be hurt and starts its cycle")])


def settle() -> dict:
    return clip(2.5, [(0.0, "linear", body()), (0.6, "in_out", body(0.82, mid=0.85, top=0.85)),
                      (1.2, "in_out", body(0.72, mid=0.8, top=0.75, sway=((0, 0), (0, 0.5)))),
                      (1.35, "out_cubic", body(1.25, mid=1.15, top=1.2)),
                      (1.65, "out", body(1.08, mid=1.05, top=1.05)),
                      (1.95, "in_quad", body(1.15, mid=1.12, top=1.15)),
                      (2.0, "in_cubic", body(0.7, mid=0.75, top=0.7))] + shiver(2.0, 0.12, n=3, step=0.12),
                marks=[mark(1.2, "Off the ground: the 6 x 6 shadow is locked"),
                       mark(2.0, "Lands: the 4 x 4 footprint takes 25%", ring=[0, 2.0])])


def spit() -> dict:
    return clip(1.25, [(0.0, "linear", body()), (0.45, "in_out", body(1.03, mid=1.05, top=1.9)),
                       (0.65, "in", body(1.04, mid=1.06, top=2.1, top_lean=-14)),
                       (0.75, "out_cubic", body(0.95, mid=1.0, top=1.2, top_lean=16)),
                       (0.95, "out", body(1.0, top=0.95, top_lean=-3)), (1.25, "in_out", body())],
                marks=[mark(0.75, "The glob leaves for the farthest player")])


def spray() -> dict:
    return clip(1.6, [(0.0, "linear", body()), (0.3, "in_out", body(1.02, mid=1.05, top=1.8)),
                      (0.45, "in", body(0.97, mid=1.0, top=1.35)), (0.6, "out", body(1.03, mid=1.06, top=1.9)),
                      (0.75, "in", body(0.97, mid=1.0, top=1.4)),
                      (0.9, "out", body(1.04, mid=1.08, top=2.0, top_lean=-8)),
                      (1.0, "out_cubic", body(0.94, mid=1.0, top=1.1, top_lean=10)),
                      (1.25, "out", body(1.0, top=1.0, top_lean=-2)), (1.6, "in_out", body())],
                marks=[mark(1.0, "The fan of five globs leaves, 12 degrees apart")])


def corks() -> dict:
    return clip(1.0, [(0.0, "linear", body()), (0.35, "in_out", body(1.02, top=1.6)),
                      (0.5, "out_cubic", body(0.96, top=0.85)), (0.58, "out", body(1.02, top=1.3)),
                      (0.66, "out_cubic", body(0.97, top=0.9)), (1.0, "in_out", body())],
                marks=[mark(0.5, "The first cork pops"), mark(0.66, "The second cork pops")])


def inhale() -> dict:
    keys = [(0.0, "linear", body()), (1.0, "in_out", body(1.08, mid=1.25, top=1.2))]
    for i, t in enumerate((1.5, 2.0, 2.5, 3.0, 3.5, 4.0)):
        keys.append((t, "in_out", body(1.12 if i % 2 == 0 else 1.06, mid=1.28 if i % 2 == 0 else 1.22, top=1.2)))
    keys += [(4.2, "out_cubic", body(0.92, mid=0.95, top=0.95)), (4.5, "in_out", body())]
    return clip(4.5, keys, marks=[mark(1.0, "The pull starts: 0.09 blocks a tick toward it, within 12"),
                                  mark(4.0, "The pull ends")])


def buffet() -> dict:
    return clip(0.75, [(0.0, "linear", body()), (0.4, "in_quad", body(0.97, lean=10, top_lean=4)),
                       (0.5, "out", body(1.02, lean=-3, top_lean=-2)), (0.75, "in_out", body())],
                marks=[mark(0.4, "The slap lands on whoever hugs a closed face (12%)", ring=[2.2, 0.8])])


def drink() -> dict:
    """Into the pool (60 ticks): it gathers, pours itself down thin, and the crown goes last."""
    return clip(3.0, [(0.0, "linear", body()), (0.4, "in_out", body(0.88, mid=0.9, top=0.9)),
                      (2.6, "in_quad", join(body(1.15, mid=1.1, top=1.1, root_y=-46), {"crown": {"position": [0, 6, 0]}})),
                      (3.0, "out", join(body(1.2, root_y=-66), {"crown": {"position": [0, 0, 0]}}))], loop="hold",
                marks=[mark(3.0, "Under: it moves through the island unseen (beneath)")])


def erupt() -> dict:
    return clip(1.0, [(0.0, "linear", body(1.3, mid=1.2, top=1.2, root_y=-50)),
                      (0.35, "out_cubic", body(1.28, mid=1.2, top=1.2, root_y=6)),
                      (0.6, "in_quad", body(0.75, mid=0.85, top=0.8))] + shiver(0.6, 0.08, n=2, step=0.12),
                marks=[mark(0.3, "Bursts up: 30% to anyone in the 5 x 5 patch", ring=[0, 2.5])])


def surge() -> dict:
    """Surge (65 ticks): it sloshes back and forth, building, its lane marked down its aim (the 30-tick tell), throws
    its whole mass forward as a wave (tick 30) whose crest curls over and crashes 6 blocks out (tick 37), then pulls
    itself back together where it stood, wobbling."""
    keys = [(0.0, "linear", body()),
            (0.35, "in_out", body(0.98, lean=-5, top_lean=-4, slosh=(1.0, -3))),
            (0.7, "in_out", body(0.97, lean=5, top_lean=5, slosh=(1.0, 2))),
            (1.15, "in_out", body(0.9, lean=-11, mid=1.05, top_lean=-10, sway=((0, 3), (0, 4)), slosh=(1.08, -6))),
            (1.5, "in_cubic", body(0.7, sxz=1.0, lean=4, mid=0.9, top_lean=22, sway=((0, -4), (0, -6)),
                                   slosh=(1.6, 18))),
            (1.75, "out", body(0.45, sxz=0.92, mid=0.75, top=0.9, top_lean=38, sway=((0, -8), (0, -10)),
                               slosh=(1.94, 36))),
            (1.95, "out_quad", body(0.36, sxz=0.95, mid=0.55, top=0.6, top_lean=8, slosh=(1.98, 38))),
            (2.15, "in_out", body(0.5, sxz=0.9, mid=0.7, top=0.7, slosh=(1.6, 24))),
            (2.4, "in_out", body(1.22, sxz=0.88, mid=1.15, top=1.2, lean=-6, top_lean=-8, slosh=(0.88, -1)))]
    return clip(3.25, keys + shiver(2.4, -0.14, n=4, step=0.16, lean=6),
                marks=[mark(0.0, "Its lane is marked: 6 blocks down its aim, 4 wide", ring=[3.5, 2.0]),
                       mark(1.5, "It surges"),
                       mark(1.85, "The wave runs the lane: 20%, carried 1 block on", ring=[5.0, 1.5])])


def sky_slam() -> dict:
    """Sky Slam (80 ticks): it gathers, and a pseudopod of its gel grows straight up out of its top into the sky (13
    blocks; the tiers sink as the gel drains into it) while the target's shadow follows; at full height the shadow
    locks (tick 24) and the bulb swells; it bows back, then curls over in a great arc, every joint bending alike, the
    bulb swinging round and down face first 5.3 blocks out (tick 40), where it splats and spreads; the pod sags,
    pulls back down into the top like a tongue, and the mound wobbles out."""
    a0, th = ARC
    drained = dict(mid=0.85, top=0.6)
    keys = [(0.0, "linear", join(body(), pod(0))),
            (0.35, "in_out", join(body(0.82, mid=0.85, top=0.85), pod(0))),
            (0.45, "out", join(body(0.95, mid=0.95, top=1.1), pod(0.2))),
            (0.8, "in_out", join(body(0.9, **drained), pod(0.7, 4, -1.5, (1.1, 1.1)))),
            (1.2, "out", join(body(0.88, **drained), pod(1.0, -3, 1.0, (1.25, 1.2)))),
            (1.5, "in_out", join(body(0.9, **drained), pod(1.0, -10, -2.0, (1.35, 1.25))))]
    for f in (0.15, 0.35, 0.6, 0.85):  # the curl, quickening: the bulb swings round its arc
        keys.append((1.5 + 0.5 * f, "linear", join(body(0.9, **drained),
                                                  pod(1.0, -10 + (a0 + 10) * f * f, -2 + (th + 2) * f * f, (1.35, 1.25)))))
    keys += [(2.0, "linear", join(body(0.86, **drained), pod(1.0, a0, th, (1.6, 0.6)))),
             (2.15, "out", join(body(0.9, **drained), pod(1.0, a0 - 1.5, th + 0.5, (1.85, 0.45)))),
             (2.5, "in_out", join(body(0.9, **drained), pod(1.0, a0 - 1, th + 0.3, (1.75, 0.5)))),
             (2.8, "in_quad", join(body(0.92, **drained), pod(0.7, a0 * 0.5, th * 0.5, (1.2, 0.8)))),
             (3.05, "in_out", join(body(1.12, mid=1.1, top=1.25), pod(0.15, 2, 2))),
             (3.12, "linear", join(body(1.1, mid=1.08, top=1.2), pod(0)))]
    return clip(4.0, keys + [(t, e, join(p, pod(0))) for t, e, p in shiver(3.12, -0.12, n=4, step=0.17, lean=-3)],
                marks=[mark(0.0, "The shadow follows its target"),
                       mark(1.2, "At full height: the shadow locks", ring=[5.3, 1.5]),
                       mark(2.0, "The bulb lands: 25% in its 3 x 3, a puddle left", ring=[5.3, 1.5])])


def subsume() -> dict:
    """Subsume, its finisher's seize (cued 28 ticks before the grip, docs/bosses/finishers.md): it rears and its
    front gapes wide at the spent player, lunges, flowing forward over the crimson ring with its top curling over,
    closes on them (tick 28), and gulps them back to its middle, a swallow running up the tiers."""
    def maw(y: float) -> dict:
        return {"rind_front": {"position": [0, y, 0]}}
    keys = [(0.0, "linear", body()),
            (0.45, "in_out", join(body(1.12, lean=-9, mid=1.1, top=1.1, top_lean=-16), maw(-12))),
            (0.9, "out", join(body(1.2, lean=-14, mid=1.18, top=1.15, top_lean=-30, sway=((0, 2.5), (0, 3.5))),
                              maw(RIND_DOWN))),
            (1.2, "in_cubic", join(body(0.84, lean=12, mid=0.9, top=1.1, top_lean=40, slosh=(1.45, 26)),
                                   maw(RIND_DOWN))),
            (1.4, "out", join(body(0.78, lean=8, mid=0.85, top=0.95, top_lean=28, slosh=(1.4, 24)), maw(0))),
            (1.7, "in_out", body(1.1, lean=-3, mid=0.95, top=0.95, slosh=(1.1, 8))),
            (1.95, "in_out", body(0.96, mid=1.12, top=0.92, slosh=(1.0, 2))),
            (2.15, "in_out", body(1.02, mid=0.95, top=1.14))]
    return clip(2.8, keys + shiver(2.15, -0.06, n=3, step=0.15),
                tracks={"nucleus": beat([(0.0, 1.0), (1.45, 1.2), (1.7, 1.0), (1.95, 1.15), (2.3, 1.0)])},
                marks=[mark(1.2, "It flows over the crimson ring"),
                       mark(1.4, "Seize: a spent player still in the ring is held at its middle", ring=[3.5, 1.5])])


def subsume_kill() -> dict:
    """The kill (cued 20 ticks before it): the gel draws in round the held player and crushes down on them."""
    return clip(1.6, [(0.0, "linear", body()), (0.6, "in_out", body(1.08, mid=0.9, top=0.9)),
                      (0.9, "in_cubic", body(0.88, mid=0.8, top=0.85)),
                      (1.0, "out_cubic", body(1.15, mid=1.12, top=1.1))] + shiver(1.0, -0.08, n=3, step=0.13),
                tracks={"nucleus": beat([(0.0, 1.0), (0.6, 1.25), (0.9, 1.3), (1.0, 0.8), (1.4, 1.0)])},
                marks=[mark(1.0, "The kill: the held player is subsumed")])


def expel() -> dict:
    """The flinch, when the hold is broken: it heaves and spits the held player out the front (tick 8)."""
    rind = lambda y: {"rind_front": {"position": [0, y, 0]}}  # noqa: E731
    return clip(0.9, [(0.0, "linear", body()), (0.25, "in_out", join(body(0.86, mid=0.85, top=0.9, lean=-4), rind(-8))),
                      (0.4, "out_cubic", join(body(1.12, lean=9, top_lean=10), rind(RIND_DOWN))),
                      (0.55, "in_out", join(body(0.96, lean=-2), rind(-6)))] + shiver(0.55, 0.05, n=2, step=0.11),
                marks=[mark(0.4, "Spat out the front: they drop free with 40 ticks of grace")])


def wake() -> dict:
    """Dissonant (40 ticks, invulnerable): it clenches, and the nucleus swells and shudders as it flares."""
    shudder = [{"t": 0.0, "ease": "linear", "pose": {}}]
    for i, t in enumerate((0.3, 0.45, 0.6, 0.75, 0.9, 1.15, 1.3, 1.45)):
        j = 1 if i % 2 else -1
        s = 1.3 + 0.05 * (i % 3)
        shudder.append({"t": t, "ease": "linear", "pose": {"rotation": [0, 0, j * 5], "position": [j * 0.6, 0, 0],
                                                          "scale": [s, s, s]}})
    shudder.append({"t": 1.8, "ease": "out", "pose": {}})
    return clip(2.0, [(0.0, "linear", body()), (0.3, "out_cubic", body(1.12, mid=0.9, top=0.9)),
                      (1.0, "in_out", body(1.08, mid=0.92, top=0.92)), (1.7, "in_out", body(1.1, mid=0.9, top=0.9)),
                      (2.0, "out", body())],
                tracks={"nucleus": shudder}, marks=[mark(2.0, "Phase three: the nucleus wakes")])


def death() -> dict:
    """A full clench, then it slumps (each tier sinks), the crown slides off the cap, and the nucleus slides out the
    front and lies there, the loot."""
    def slump(base_y: float, mid: float, top: float, **extra) -> dict:
        sxz = 1.0 / math.sqrt(base_y)
        return join({"base": {"scale": r3([sxz, base_y, sxz])},
                     "mid": {"scale": r3([1, mid, 1]), "position": r3([0, BASE_H * (base_y - 1), 0])},
                     "top": {"scale": r3([1, top, 1])}}, extra)
    off = {"crown": {"position": [-9, -7, 0], "rotation": [0, 0, 55]}}
    out = lambda z, y, rx, s=1.0: {"nucleus": {"position": [0, y, z], "rotation": [rx, 0, 0],  # noqa: E731
                                               "scale": r3([s, 2 - s, s])}}
    return clip(3.5, [(0.0, "linear", body()),
                      (0.5, "in_out", join(body(1.14, mid=0.85, top=0.85), {"nucleus": {"scale": [1.25, 1.25, 1.25]}})),
                      (0.8, "in_quad", slump(0.8, 0.8, 0.8)), (1.0, "linear", slump(0.72, 0.72, 0.72)),
                      (1.6, "out_back", slump(0.6, 0.62, 0.6, **off)),
                      (2.0, "in_quad", slump(0.55, 0.6, 0.55, **off, **out(-20, -4, 20))),
                      (2.4, "linear", slump(0.55, 0.6, 0.55, **off, **out(-38, -9, 60))),
                      (2.8, "out_quad", slump(0.55, 0.6, 0.55, **off, **out(-50, -11, 90, 1.15))),
                      (3.5, "linear", slump(0.55, 0.6, 0.55, **off, **out(-50, -11, 90)))], loop="hold",
                marks=[mark(2.8, "The nucleus rests outside it: the body goes, the loot drops", end=True)])


def regent_choreo() -> dict:
    clips = {"idle": idle(), "walk": walk(), "gel": gel_loop(),
             "gape_open": gape_open(False), "gape_two": gape_open(True), "clench": clench(False),
             "clench_two": clench(True), "half_clench_front": half_clench(True), "half_clench_back": half_clench(False),
             "half_squeeze_front": half_squeeze(True), "half_squeeze_back": half_squeeze(False),
             "summon": summon(), "settle": settle(), "spit": spit(), "spray": spray(), "corks": corks(),
             "inhale": inhale(), "buffet": buffet(), "drink": drink(), "erupt": erupt(), "surge": surge(),
             "sky_slam": sky_slam(), "subsume": subsume(), "subsume_kill": subsume_kill(), "expel": expel(),
             "wake": wake(), "death": death()}
    return {"_doc": "Written by ooze_regent_rig.py from ooze_regent_clips.py; edit those, not this.",
            "model": "ooze_regent", "fps": FPS, "springs": SPRINGS, "clips": clips}


# -- the gel cork ----------------------------------------------------------------------------------------------------
def squat(sy: float, lean: float = 0.0, y: float = 0.0, extra: dict | None = None) -> dict:
    s = 1.0 / math.sqrt(sy)
    return join({"body": {"scale": r3([s, sy, s]), "rotation": r3([lean, 0, 0]), "position": r3([0, y, 0])}},
                extra or {})


def cork_choreo() -> dict:
    clips = {
        "idle": clip(1.5, [(0.0, "linear", squat(1.0)), (0.4, "in_out", squat(1.07)), (0.75, "in_out", squat(0.97)),
                           (1.1, "in_out", squat(1.03)), (1.5, "in_out", squat(1.0))], loop=True),
        "walk": clip(0.6, [(0.0, "linear", squat(1.0)), (0.12, "in_out", squat(0.72)), (0.25, "out_cubic", squat(1.28, -8, 4)),
                           (0.4, "in_quad", squat(1.1, 4, 3)), (0.47, "in_cubic", squat(0.75)),
                           (0.53, "out", squat(1.1)), (0.6, "in_out", squat(1.0))], loop=True),
        # Thrown off the Regent's top tier: a tumble in the air (20 ticks), then it lands squashed and wobbles.
        "pop": clip(1.5, [(0.0, "linear", squat(1.3)), (0.5, "linear", squat(1.15, 180)), (1.0, "linear", squat(1.1, 360)),
                          (1.1, "out", squat(0.65, 360)), (1.22, "in_out", squat(1.2, 360)),
                          (1.34, "in_out", squat(0.9, 360)), (1.5, "in_out", squat(1.0, 360))]),
        # Seated on an open face: it flattens against it and leans in, its crystal standing proud (held).
        "seat": clip(0.75, [(0.0, "linear", squat(1.0)), (0.3, "out_back", squat(0.6, 25)),
                            (0.75, "in_out", squat(0.7, 18, extra={"crystal": {"position": [0, 1, 0]}}))], loop="hold"),
        "bite": clip(0.5, [(0.0, "linear", squat(1.0)), (0.15, "in_out", squat(0.85, -10)), (0.25, "out_cubic", squat(1.15, 22)),
                           (0.5, "in_out", squat(1.0))], marks=[mark(0.25, "The bite lands (5%)")]),
        "death": clip(0.75, [(0.0, "linear", squat(1.0)), (0.2, "in_out", squat(1.25)),
                             (0.45, "out_cubic", squat(0.2, extra={"crystal": {"position": [0, 3, 0], "rotation": [25, 0, 15]}})),
                             (0.75, "in_out", squat(0.15, extra={"crystal": {"position": [0, -2, -1], "rotation": [80, 0, 15]}}))],
                      loop="hold"),
    }
    return {"_doc": "Written by ooze_regent_rig.py from ooze_regent_clips.py; edit those, not this.",
            "model": "gel_cork", "fps": FPS, "clips": clips}
