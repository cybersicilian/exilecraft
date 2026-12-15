#!/usr/bin/env python3
"""The Mossback Engine's clips, as key poses for ``anim.py`` (written by ``mossback_engine_rig.py``).

Signs, from ``geo_preview.rot`` (GeckoLib's view): a turn of +x tips a bone's front down, so the segments forward of
the middle curl with +x and those behind it with -x; a leg on side ``s`` (+1 its left, +x) lifts with z = -s x a and
swings forward with y = s x a; ``wheel`` +x rolls it forward. Ticks are the plan's; a clip is ticks / 20 seconds.

Clips: ``idle`` (2 s), ``walk`` (1 s), ``summon`` (the wake, 11 beats of B05 at 132 bpm: the half-buried mossy
mound it sleeps as blows its whistles, heaves out of the ground and unrolls), the burrow (``dig``: it rears, the
drill spins up and it screws itself into the floor nose first, curling as it goes, until only its whistles show;
``lock``: the whistles rise and shriek, the lane fixed; ``tunnel``: the whistles plough through the floor; ``erupt``:
it bursts up out of the floor, uncurls and lands dazed; ``erupt_flip``: it bursts up against a pier's footing and
lands on its back), ``flipped`` / ``right_itself`` (legs kicking, the heart to the sky, then over onto its feet),
``gyre`` (Dissonant: curled, spinning at the wall), ``slam`` and ``double_slam_l`` / ``_r`` (the rear, the heart
showing, the slam; the double turns 90 degrees between), ``stamp``, ``cog_toss`` / ``cog_toss_two``, ``exhaust``
(the stacks swivel back, the whistle lids chattering, then blow), ``dock`` (the Burn-off: it sits astride the plinth
and the moss burns off plate by plate), ``shed_plates`` (Dissonant) and ``death``. ``whirr`` is the ambient loop on its
own controller: the heart gear and the twelve joint cogs turning.
"""
from __future__ import annotations

import math

from mossback_engine_rig import CURL, LEG_PLATES, LIFT, ORDER, SIDES, legs

FRONT = ("plate2", "plate1", "head")  # out from the middle, forward
BACK = ("plate4", "plate5", "tail")
REST_TURN = {"head": 7.0, "plate1": 3.0, "tail": -6.0, "plate5": -3.0}
FACE = -135.0  # the wheel's turn when curled to look at its target: the gauges forward, a little down
TAIL_UP = 3 * CURL  # the wheel's turn that stands the tail, and its whistles, on top: how it lies buried
STACK_DROP = 21.0  # how far the stacks draw down into the tail when it curls
KNEE = 86.0  # the shin's fold when the legs tuck under: its rest bend is 73, and 180 is through the thigh
HEART, BELLY, BAND = 0.25, 0.42, 0.7  # curled: the heart's and bellies' size inside the ring, a band's height
TUCK = (0.05, 0.5)  # the part of the fold over which the legs and the heart draw in
MOSS = ("moss_head", "moss1", "moss2", "moss3", "moss4", "moss5", "moss_tail")


def r3(v) -> list[float]:
    return [round(float(c), 3) for c in v]


def smooth(u: float) -> float:
    u = min(1.0, max(0.0, u))
    return u * u * (3 - 2 * u)


def keyed(length: float, keys: list[tuple], loop=False, **extra) -> dict:
    return {"length": round(length, 4), "loop": loop,
            "keys": [{"t": round(t, 4), "ease": e, "pose": p} for t, e, p in keys], **extra}


def sampled(length: float, step: float, pose_at, loop, **extra) -> dict:
    n = int(round(length / step))
    return {"length": round(length, 4), "loop": loop,
            "keys": [{"t": round(i * step, 4), "ease": "linear", "pose": pose_at(i * step)} for i in range(n + 1)],
            **extra}


def spine(curl: float, each: dict | None = None) -> dict:
    """Every joint curled by ``curl`` (0 standing, 1 a closed wheel) plus any extra turn of its own, as key turns
    (added to the rest turn): forward of the middle +x, behind it -x."""
    each = each or {}
    pose = {}
    for chain, sign in ((FRONT, 1), (BACK, -1)):
        for name in chain:
            full = CURL - sign * REST_TURN.get(name, 0.0)  # to a joint of exactly CURL from its rest
            pose[name] = r3([sign * full * curl + each.get(name, 0.0), 0, 0])
    return pose


def leg_pose(f) -> dict:
    """Each leg from ``f(leg, side, pair) -> (lift, swing, knee, foot)``: lift > 0 raises it, swing > 0 carries it
    forward, knee > 0 folds the shin up under, foot > 0 tips the toes up."""
    pose = {}
    for leg in legs():
        s, n = SIDES[leg[0]], int(leg[1])
        lift, swing, knee, foot = f(leg, s, n)
        pose[f"leg_{leg}"] = r3([0, s * swing, -s * lift])
        pose[f"leg_{leg}_shin"] = r3([0, 0, s * knee])
        pose[f"leg_{leg}_foot"] = r3([-foot, 0, s * (lift - knee)])  # the pad stays level with the body
    return pose


def all_legs(lift: float, swing: float = 0.0, knee: float = 0.0, foot: float = 0.0, only=None) -> dict:
    return leg_pose(lambda leg, s, n: (lift, swing, knee, foot) if only is None or leg in only else (0, 0, 0, 0))


def stacks_in(u: float, rise: float = 0.0) -> dict:
    """The stacks drawn ``u`` of the way down into the tail (``STACK_DROP`` deep at 1), lifted ``rise``. Drawn as a
    squash onto their foot, not a slide: what would be inside the tail is not there to pass through it (#3096)."""
    u = min(1.0, max(0.0, u))
    side = 0.0 if u > 0.995 else 1.0
    return {"rotation": [0, 0, 0], "position": r3([0, rise, 0]), "scale": r3([side, (1 - u) * side, side])}


def folded(u: float) -> dict:
    """Legs folded flat under the keel, antennae laid back along the shell, stacks drawn down into the tail.
    The knee folds 95, short of laying the shin through its own thigh (#3096); past the half fold the legs, the
    cogs on their hips and the bellies between the plates draw in (scale), since a closed wheel has no room for them:
    a woodlouse's legs are out of sight inside the ball."""
    pose = all_legs(75 * u, 0, KNEE * u, 20 * u)
    draw, tuck = smooth((u - 0.5) / 0.5), smooth((u - TUCK[0]) / (TUCK[1] - TUCK[0]))
    if tuck > 0:  # the legs go first: they are in before the fold would carry them through the bands and cogs
        for leg in legs():
            pose[f"leg_{leg}"] = {"rotation": pose[f"leg_{leg}"], "scale": r3([1 - tuck] * 3)}
    pose.update({"antenna_l": r3([-170 * u, 0, 0]), "antenna_r": r3([-170 * u, 0, 0]),
                 "antenna_l_tip": r3([20 * u, 0, 0]), "antenna_r_tip": r3([20 * u, 0, 0]),
                 "stacks": stacks_in(u),
                 "drill": {"rotation": [0, 0, 0], "position": [0, 0, 0]},
                 "scoop": r3([15 * u, 0, 0])})
    if tuck > 0:
        pose["heart"] = {"scale": r3([1 - (1 - HEART) * tuck, 1, 1 - (1 - HEART) * tuck])}
    if draw > 0:
        # What the ring has no room for where the head meets the tail and on its inside: drawn in as it closes.
        gone = r3([1 - draw] * 3)
        pose["scoop"] = {"rotation": pose["scoop"], "scale": gone}
        pose["drill_mount"] = {"scale": gone}
        pose["uropods"] = {"scale": gone}
        for name in ORDER:
            pose[f"{name}_belly"] = {"scale": r3([1, 1, 1 - (1 - BELLY) * draw])}
            # the lower band telescopes up under the shell's lip, clear of its neighbours' below the joint line
            pose[f"{name}_band"] = {"scale": r3([1, 1 - (1 - BAND) * draw, 1])}
    return pose


def curled(u: float, face: float = 0.0, extra: dict | None = None) -> dict:
    """Curled ``u`` of the way, the body raised so the wheel rests on the ground, the wheel turned ``face``."""
    pose = {**spine(u), **folded(smooth(u * 1.4)),
            "body": {"rotation": [0, 0, 0], "position": r3([0, LIFT * smooth(u), 0])},
            "wheel": r3([face, 0, 0])}
    pose.update(extra or {})
    return pose


def lit(pose: dict, u: float = 1.0) -> dict:
    """The white lamps pushed out over the amber ones (they wait inside the visor)."""
    return {**pose, "lamps_lit": {"rotation": [0, 0, 0], "position": r3([0, 0, -1.25 * u])}}


def low_point(geo: dict, pose: dict) -> float:
    """The lowest corner of the posed model, model pixels (moss included: phase 1's outline)."""
    return extent(geo, pose)[0]


_BODY: dict = {}


def extent(geo: dict, pose: dict) -> tuple[float, float]:
    """The lowest and highest corners of the posed model, model pixels. A bone the pose scales is measured at that
    size, and one scaled away to nothing not at all (the legs and stacks a closed wheel has drawn in, #3096)."""
    import numpy as np
    from geo_preview import affine, rot
    from geo_unclip import Body
    full = {k: (v if isinstance(v, dict) else {"rotation": v}) for k, v in pose.items()}
    body = _BODY.get(id(geo)) or _BODY.setdefault(id(geo), Body(geo, set(), 1.0, 0.5))
    at = body.matrices(full)
    low, high = math.inf, -math.inf
    for b in geo["bones"]:
        m = at[b["name"]]
        if abs(np.linalg.det(m[:3, :3])) < 1e-9:
            continue
        for cb in b.get("cubes", []):
            (x0, y0, z0), (w, h, d) = cb["origin"], cb["size"]
            corners = np.array([[x, y, z, 1.0] for x in (x0, x0 + w) for y in (y0, y0 + h) for z in (z0, z0 + d)]).T
            if "rotation" in cb:
                corners = affine(cb["pivot"], rot(*cb["rotation"])) @ corners
            ys = (m @ corners)[1]
            low, high = min(low, float(ys.min())), max(high, float(ys.max()))
    return low, high


def buried(geo: dict, pose: dict, showing: float) -> dict:
    """The pose sunk (``root`` lowered) until only its top ``showing`` pixels stand above the ground."""
    root = pose.get("root", {})
    root = root if isinstance(root, dict) else {"rotation": root}
    turn = root.get("rotation", [0, 0, 0])
    _, high = extent(geo, {**pose, "root": {"rotation": turn, "position": [0, 0, 0]}})
    return {**pose, "root": {"rotation": r3(turn), "position": r3([0, showing - high, 0])}}


def grounded(geo: dict, pose: dict, sink: float = 0.0) -> dict:
    """The pose with ``root`` raised (or lowered) so its lowest point rests ``sink`` pixels into the ground."""
    root = pose.get("root", {})
    root = root if isinstance(root, dict) else {"rotation": root}
    turn = root.get("rotation", [0, 0, 0])
    trial = {**pose, "root": {"rotation": turn, "position": [0, 0, 0]}}
    rise = sink - low_point(geo, trial)
    return {**pose, "root": {"rotation": r3(turn), "position": r3([0, rise, 0])}}


def choreo(geo: dict) -> dict:
    from mossback_engine_moves import clips, springs
    return {"model": "mossback_engine", "fps": 20, "springs": springs(), "clips": clips(geo)}
