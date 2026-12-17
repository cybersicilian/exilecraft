#!/usr/bin/env python3
"""Kaplan's clips (docs/bosses/23-kaplan.md § Animations), for ``kaplan_rig.py``.

**The axe is held, not hung** (Ian, 2026-12-04: "It should hold the ax properly, and be dynamic and fluid"). The axe
hangs from his root, not from a hand, and is animated as itself: its path is keyed in sweeping arcs about his shoulders
(``swing``), or it stands where it was planted or bitten (``fixed``), and every hand on it is solved each frame by
``geo_grip`` so the fist closes round the haft, the haft running through the hollow of its curled fingers. In the
Felling Stroke his top hand slides down the haft as it comes over. A one-handed carry (the Fall, the flail) goes the
other way: the arm is keyed and the axe rides in the fist.

A giant moves slowly and lands hard: a gathering dip before each lift, long eased wind-ups, a held coil at the top, a
short fast fall onto each blow, the weight carried on through the body after it, and the hood, veil, capes and rags
trailing on springs (``kaplan_rig.choreo``). Every impact frame is the server's: the Felling Stroke lands 1.75 s into
``fell`` (KaplanAxe.TELL 35), the axe is stuck for ``axe_stuck`` (STUCK 60) and wrenched free over ``axe_wrench``
(WRENCH 20), the plant takes 0.75 s (KaplanStride.PLANT 15), brought low holds 5 s (LOW_TICKS 100) and the haul out
takes 2 s (HAUL_TICKS 40), the Fall's flail 2 s, then the lava (PIT_TICKS 60), and the Climb 5 s (CLIMB_TICKS 100).

His feet stand where the server's stride puts them (``KaplanGeoModel`` reaches them each frame while he is on his
feet), so standing clips key no legs and never move the root. Kneeling, brought low, the Fall and the Climb key them.

Angles are GeckoLib's degrees added to the rest pose (tools/textures/geo_preview.rot): +X swings a hanging limb back
and leans the torso forward, -X swings it forward and up; a left limb swings out with -Z, a right one with +Z; +Y
turns the front toward his right (-x). Positions are rig pixels, y up, front -z, his left +x.
"""
from __future__ import annotations

import math
import os
import sys
from typing import Callable

import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from anim import EASE  # noqa: E402
from geo_grip import Grip, Joint, Prop, Rig, held, place, track  # noqa: E402
from geo_clear import clear_all  # noqa: E402
from geo_unclip import still  # noqa: E402
from kaplan_limbs import HOLLOW, closed, toes  # noqa: E402

THIGH = 64.0  # rig pixels, hip to knee
HIP, SHIN_HALF = 136.0, 27.0  # the hip's height standing, and half a banded shin's depth
AXE_X = -120.0  # the haft's line in the file (kaplan_rig.axe)
# The axe: its haft's foot and axis, its blade facing -z. Each fist's hollow, the middle of the bar its fingers wrap
# (``kaplan_limbs``), and its tube, thumb side toward the axe's head.
AXE = Prop("axe", (AXE_X, 0.0, 0.0))
GRIPS = {"right": Grip("right_hand", (-HOLLOW[0], *HOLLOW[1:]), (1.0, 0.0, 0.0)),
         "left": Grip("left_hand", HOLLOW, (-1.0, 0.0, 0.0))}


def joints(side: str) -> list[Joint]:
    """What a gripping arm may turn: the shoulder freely, the elbow forward only and the forearm's twist, the wrist."""
    return [Joint(f"{side}_upper_arm"), Joint(f"{side}_forearm", (1, 1, 0), (-150, -90, 0), (10, 90, 0)),
            Joint(f"{side}_hand", (1, 1, 1), (-90, -90, -120), (90, 90, 120))]


ARMS = {side: joints(side) for side in GRIPS}
LOW, HIGH = 40.0, 92.0  # where his hands hold the haft for a blow: the right near its foot, the left above it
STAND = 122.0  # where his right hand holds it standing: at his hip, its foot on the deck
EDGE = [np.array([x, y, z]) for x in (-122.75, -117.25) for y in (210.0, 270.0) for z in (-77.0, -74.0)]


# -- pieces of pose ------------------------------------------------------------------------------------------------

def arm(side: str, up: float, elbow: float = 0.0, wrist: float = 0.0, inward: float = 0.0, out: float = 0.0) -> dict:
    """One arm: ``up`` raises it forward (negative is up), ``elbow`` bends the forearm forward, ``inward`` swings a
    forward arm in toward his middle (about y), ``out`` lifts an overhead or hanging arm away from his side."""
    s = 1 if side == "left" else -1
    return {f"{side}_upper_arm": [up, inward * s, -out * s], f"{side}_forearm": [elbow, 0, 0],
            f"{side}_hand": [wrist, 0, 0]}


SHUT = 62.0  # degrees of ``curl`` from a hand at rest to a fist shut round the haft


def fist(side: str, curl: float, claw: float = 0.0) -> dict:
    """A hand closed ``curl`` degrees: 0 at rest, ``SHUT`` round the haft, more clenched, negative spread open; its
    claws hooked ``claw`` more. Every joint of every finger follows (``kaplan_limbs.closed``)."""
    return closed(side, curl / SHUT, claw * 0.5)


GRIPPED = {**closed("right", 1.0), **closed("left", 1.0)}  # both fists shut round the haft


def hips(drop: float = 0.0, roll: float = 0.0, lunge: float = 0.0) -> dict:
    """His hips lowered ``drop``, rolled, and carried ``lunge`` forward (the stride's leg reach keeps his feet)."""
    return {"hips": {"rotation": [0, 0, roll], "position": [0, -drop, -lunge]}}


def trailing(side: str, drop: float) -> dict:
    """A leg knelt on the deck under a hip ``drop`` pixels lower than at rest (28 at least), its knee behind the hip and
    its shin laid flat back along the deck. Folded up in front, a thigh as thick as his went through his chest."""
    back = float(np.degrees(np.arccos(np.clip((HIP - drop - SHIN_HALF) / THIGH, 0.0, 1.0))))
    return {f"{side}_thigh": [back, 0, 0], f"{side}_shin": [90.0 - back, 0, 0], f"{side}_foot": [60, 0, 0],
            **toes(side, 0)}


def key(t: float, ease: str | None, *parts: dict) -> dict:
    pose: dict = {}
    for p in parts:
        pose.update(p)
    k = {"t": t, "pose": pose}
    if ease:
        k["ease"] = ease
    return k


# -- the axe's path ------------------------------------------------------------------------------------------------

def direction(pitch: float, yaw: float = 0.0) -> np.ndarray:
    """0 pitch points up, 90 ahead, 180 down; yaw swings the plane toward his right (+) or left (-)."""
    p, y = math.radians(pitch), math.radians(yaw)
    return np.array([-math.sin(p) * math.sin(y), math.cos(p), -math.sin(p) * math.cos(y)])


def blade(pitch: float, yaw: float, roll: float) -> tuple[np.ndarray, np.ndarray]:
    """The haft's line for (pitch, yaw) and its blade leading the way the pitch turns, rolled ``roll`` about it."""
    d = direction(pitch, yaw)
    lead = direction(pitch + 90.0, yaw)
    ro = math.radians(roll)
    return d, lead * math.cos(ro) + np.cross(d, lead) * math.sin(ro)


def neck(rig: Rig, pose: dict) -> np.ndarray:
    """Between his shoulders, posed: what a two-handed swing turns about."""
    return sum(rig.point(pose, f"{side}_upper_arm", rig.bones[f"{side}_upper_arm"]["pivot"]) for side in GRIPS) / 2.0


HOOD = Joint("hood", axes=(1, 1, 1), low=(-60, -60, -30), high=(40, 60, 30))  # it draws back from a fist or the haft

Params = dict[str, float]


def where(rig: Rig, pose: dict, p: Params) -> dict:
    """The axe's key for one set of parameters: "phi", "psi", "r" put the point ``s`` up the haft that far from between
    his shoulders in that direction (as pitch and yaw), so it swings with him; or "x", "y", "z" put it there, where
    it stands whatever he does; "pitch", "yaw" and "roll" give the haft's line and the blade's way."""
    d, face = blade(p["pitch"], p.get("yaw", 0.0), p.get("roll", 0.0))
    if "phi" in p:
        at = neck(rig, pose) + direction(p["phi"], p.get("psi", 0.0)) * p["r"]
    else:
        at = np.array([p["x"], p["y"], p["z"]])
    return place(rig, pose, AXE, p.get("s", LOW), at, d, face)


def swung(offset: tuple[float, float, float], pitch: float, yaw: float, roll: float, s: float = LOW) -> Params:
    """Swung parameters putting the point ``s`` up the haft at ``offset`` from between his shoulders (as his body is
    posed at that key), the haft along (pitch, yaw), rolled ``roll``."""
    v = np.array(offset, dtype=float)
    r = float(np.linalg.norm(v))
    phi = math.degrees(math.acos(v[1] / r))
    psi = math.degrees(math.atan2(-v[0], -v[2]))
    return {"s": s, "phi": phi, "psi": psi, "r": r, "pitch": pitch, "yaw": yaw, "roll": roll}


def stood(rig: Rig, pose: dict, p: Params) -> Params:
    """Swung parameters as standing ones: where their point is with the body posed so."""
    if "phi" not in p:
        return p
    at = neck(rig, pose) + direction(p["phi"], p.get("psi", 0.0)) * p["r"]
    keep = {k: v for k, v in p.items() if k not in ("phi", "psi", "r")}
    return {**keep, "x": float(at[0]), "y": float(at[1]), "z": float(at[2])}


Holds = dict[str, list[tuple[float, float | None]]]
REACH = 108.0  # how far from its shoulder a fist is put on the haft at most: his arm reaches 122, and needs a bend to turn


def within(rig: Rig, pose: dict, at: np.ndarray, d: np.ndarray, s: float, fists: dict[str, float]) -> np.ndarray:
    """``at`` (the point ``s`` up a haft along ``d``) moved as little as keeps every fist (its place up the haft) within
    ``REACH`` of its shoulder: alternating projections onto each arm's reach."""
    shoulders = {side: rig.point(pose, f"{side}_upper_arm", rig.bones[f"{side}_upper_arm"]["pivot"]) for side in fists}
    at = np.array(at, dtype=float)
    for _ in range(200):
        moved = False
        for side, up in fists.items():
            v = at + d * (up - s) - shoulders[side]
            far = float(np.linalg.norm(v)) - REACH
            if far > 1e-3:
                at -= v / np.linalg.norm(v) * far
                moved = True
        if not moved:
            break
    return at


def swing(keys: list[tuple[float, str | None, Params]], hands: Holds | None = None
          ) -> Callable[[Rig, dict, float], dict]:
    """The axe's path from keyed parameters (``where``), each span eased by its end key's easing, so the head sweeps
    true arcs about his shoulder (swung keys) or holds its ground (standing ones). Two keys of either kind blend in
    their own terms; a span from a swung key to a standing one blends standing, so a blow lands where it was aimed. A
    swung axe is kept where the fists of ``hands`` can reach it (``within``)."""
    keys = sorted(keys, key=lambda k: k[0])

    def put(rig: Rig, pose: dict, p: Params, t: float) -> dict:
        fists = {side: up for side, (up, firm) in ((h, track(k, t)) for h, k in (hands or {}).items()) if firm > 0.5}
        if "phi" not in p or not fists:
            return where(rig, pose, p)
        d, s = direction(p["pitch"], p.get("yaw", 0.0)), p.get("s", LOW)
        spot = within(rig, pose, neck(rig, pose) + direction(p["phi"], p.get("psi", 0.0)) * p["r"], d, s, fists)
        keep = {k: v for k, v in p.items() if k not in ("phi", "psi", "r")}
        return where(rig, pose, {**keep, "s": s, "x": float(spot[0]), "y": float(spot[1]), "z": float(spot[2])})

    def at(rig: Rig, pose: dict, t: float) -> dict:
        if t <= keys[0][0]:
            return put(rig, pose, keys[0][2], t)
        for (t0, _, a), (t1, ease, b) in zip(keys, keys[1:]):
            if t <= t1:
                x = float(EASE[ease or "in_out"](np.array([(t - t0) / max(t1 - t0, 1e-6)]))[0])
                if ("phi" in a) != ("phi" in b):
                    a, b = stood(rig, pose, a), stood(rig, pose, b)
                at0 = lambda q, k: q.get(k, LOW if k == "s" else 0.0)
                return put(rig, pose, {k: at0(a, k) + (at0(b, k) - at0(a, k)) * x for k in a.keys() | b.keys()}, t)
        return put(rig, pose, keys[-1][2], t)

    return at


def edge_low(rig: Rig, pose: dict) -> np.ndarray:
    return min((rig.point(pose, "axe_edge", c) for c in EDGE), key=lambda p: p[1])


def posed(*parts: dict) -> dict:
    """Key-pose parts (a bone's rotation as a list, or its channels as a dict) as the solver's pose."""
    out: dict = {}
    for part in parts:
        for bone, v in part.items():
            out[bone] = {"rotation": list(v)} if isinstance(v, list) else dict(v)
    return out


# -- poses ---------------------------------------------------------------------------------------------------------

def ready_arms() -> dict:
    """Where his arms are drawn toward while they hold the axe across him: the left low at his hip on the haft's foot,
    the right across his chest high on the haft (the solve closes both fists on it)."""
    return {**arm("left", -40, -50, 0, 10), **arm("right", -70, -60, 0, 30)}


# The two-handed holds, as his left fist (on the haft's foot) from between his shoulders, and the haft's line. A
# right-handed chopper: the left fist stays at the foot, the right slides along above it.
READY = swung((40.0, -80.0, -62.0), 40.0, 90.0, -90.0)  # across him, the head up by his right shoulder
DIP = swung((34.0, -92.0, -52.0), 52.0, 90.0, -90.0)  # the gathering before the lift, the head dipped
TOP = swung((0.0, 30.0, -80.0), -28.0, 0.0, 0.0)  # raised high before his face, the head up over his hood
COIL = swung((0.0, 38.0, -70.0), -48.0, 0.0, 0.0)  # the breath held, the head gone back over the clamp
LIFT = swung((10.0, -30.0, -96.0), 14.0, 45.0, -45.0)  # rising before his chest, turning upright
UP_ARMS = {**arm("left", -150, -40, 0, 20), **arm("right", -150, -40, 0, 20)}
DOWN_ARMS = {**arm("left", -70, -15, 0, 25), **arm("right", -70, -15, 0, 25)}


def stand_at(foot: tuple[float, float, float], s: float, pitch: float, yaw: float, roll: float) -> Params:
    """Standing parameters for an axe whose foot is on the deck at ``foot``, held at ``s``."""
    at = np.array(foot) + direction(pitch, yaw) * s
    return {"s": s, "x": float(at[0]), "y": float(at[1]), "z": float(at[2]), "pitch": pitch, "yaw": yaw, "roll": roll}


# Stood on the deck at his right side by his toes, leaning in to his hand, blade forward: how he waits.
PLANTED = stand_at((-104.0, 0.0, -40.0), STAND, -12.0, 90.0, -90.0)


def kneeling_legs() -> dict:
    return {"left_thigh": [-74, 0, -14], "left_shin": [76, 0, 0], "left_foot": [0, 0, 14], "right_thigh": [8, 0, 0],
            "right_shin": [82, 0, 0], "right_foot": [-30, 0, 0], **toes("right", -56, 6), **toes("left", 0, 4)}


def low_body(plunged: str) -> dict:
    """Brought low: the bay under one foot gone, that leg down through the floor past the knee, the other
    knelt on the deck and trailing behind, his chest pitched over onto his free palm and his
    mask down in reach of a blade (no higher than 48 rig pixels)."""
    other = "right" if plunged == "left" else "left"
    drop = 95.0
    return {"root": {"rotation": [0, 0, 0], "position": [0, -drop, 0]},
            f"{plunged}_thigh": [-8, 0, 0], f"{plunged}_shin": [4, 0, 0], **trailing(other, drop),
            "torso": [55, 0, 4 if plunged == "left" else -4], "hood": [-8, 0, 0],
            **arm("left", 30, -60, 30, out=35), **fist("left", -20, -10), **arm("right", -40, -30, 0, 10)}


def grounded(rig: Rig, pose: dict, bones: list[str]) -> float:
    """How far to lower his root so the lowest corner of ``bones``' cubes rests on the deck, posed so."""
    low = min(rig.point(pose, b, (c["origin"][0] + dx * c["size"][0], c["origin"][1] + dy * c["size"][1],
                                  c["origin"][2] + dz * c["size"][2]))[1]
              for b in bones for c in rig.bones[b].get("cubes", [])
              for dx in (0, 1) for dy in (0, 1) for dz in (0, 1))
    return float(low)


def on_knees(rig: Rig, legs: dict, *parts: dict) -> dict:
    """A kneeling pose's parts with his root lowered until his knee, shin and feet rest on the deck."""
    body = {**legs}
    for p in parts:
        body.update(p)
    body.pop("root", None)
    drop = grounded(rig, posed(body), ["left_foot", "right_shin", "right_foot", *(f"right_toe_{i}_tip" for i in range(3))])
    return {**body, "root": {"rotation": [0, 0, 0], "position": [0, -drop, 0]}}


Clip = dict


def hold(path: list[tuple[float, str | None, Params]], **hands: list[tuple[float, float | None]]) -> dict:
    return {"prop": "axe", "lead": "prop", "path": swing(path, hands), "hands": hands}


def carried(**hands: list[tuple[float, float | None]]) -> dict:
    """The axe carried in his right fist where the arm's keys take it (the other hands solved onto it)."""
    return {"prop": "axe", "lead": "right", "hands": {"right": [(0.0, LOW)], **hands}}


# -- the clips -----------------------------------------------------------------------------------------------------

def idle() -> Clip:
    """Waiting, the axe planted at his side and his right fist round it at his hip: breath in his shoulders over four
    seconds, his weight shifting, his hood turning to look, his free claws flexing. The vents puff (effects)."""
    rest = {**GRIPPED, **arm("left", -4, -10), **fist("left", 6)}
    breathe = {**rest, "torso": [-2.5, 0, 0], "hood": [-3, 9, 0], **hips(1.5, 1.5), **arm("left", -2, -14),
               **fist("left", 34, 26), **toes("right", -3, 12), **toes("left", 0, 0)}
    look = {**rest, "torso": [1, 0, -1.5], "hood": [2, -7, 0], **hips(0, -1), **toes("left", -3, 12),
            **toes("right", 0, 0)}
    return {"length": 4.0, "loop": True, "keys": [
        key(0.0, None, rest), key(1.8, "in_out", breathe), key(3.0, "in_out", look), key(4.0, "in_out", rest)],
        "hold": hold([(0.0, None, PLANTED)], right=[(0.0, STAND)])}


def walk() -> Clip:
    """His weight from foot to foot over a stride (the feet are the stride's): the torso rolls over the planted side,
    the hips drop as a foot comes down, the free arm swings against it, the axe carried upright at his side, its head
    nodding forward with each step."""
    carry = swung((-92.0, -106.0, -62.0), 28.0, -8.0, 0.0, s=70.0)  # in his right fist at his side, foot off the deck
    side = lambda s: {"torso": [3, 0, 4 * s], **hips(4 if s > 0 else 2, -2 * s), **arm("left", 9 * s, -6),
                      **GRIPPED, **fist("left", 4 + 8 * s), "hood": [-1, -3 * s, 0],
                      **toes("left", -4 + 4 * s, 8 + 8 * s, 2 - 2 * s), **toes("right", -4 - 4 * s, 8 - 8 * s, 2 + 2 * s)}
    nod = lambda s: {**carry, "pitch": carry["pitch"] + 5 * s, "phi": carry["phi"] - 4 * s}
    return {"length": 2.0, "loop": True, "keys": [
        key(0.0, None, side(1)), key(1.0, "in_out", side(-1)), key(2.0, "in_out", side(1))],
        "hold": hold([(0.0, None, nod(1)), (1.0, "in_out", nod(-1)), (2.0, "in_out", nod(1))],
                     right=[(0.0, 70.0)])}


DUG = {**toes("left", 0, 16, 4), **toes("right", 0, 16, 4)}  # his toes dug into the planks under a blow
LOOSE = {**toes("left", -10, 0, 7), **toes("right", -10, 0, 7)}  # lifted and spread as his weight goes back
READY_BODY = {"torso": [8, 0, -3], **hips(4), "hood": [-4, 0, 0], **toes("left", 0, 6), **toes("right", 0, 6)}


def plant() -> Clip:
    """The back foot drawn up beside the front one with a thud (the stride's 15 ticks): the axe pulled out of the deck
    and swung across him, the left fist catching it high, the right sliding down to its foot."""
    thud = {"torso": [12, 0, 0], **hips(9), "hood": [-2, 0, 0], **ready_arms(), **GRIPPED}
    lift = {**PLANTED, "x": PLANTED["x"] + 12.0, "y": PLANTED["y"] + 28.0, "z": PLANTED["z"] - 10.0, "pitch": -14.0}
    return {"length": 0.75, "loop": False, "keys": [
        key(0.0, None, GRIPPED), key(0.45, "in_cubic", thud), key(0.75, "out_back", READY_BODY, ready_arms(), GRIPPED)],
        "hold": hold([(0.0, None, PLANTED), (0.3, "in_out", lift), (0.75, "out_cubic", READY)],
                     right=[(0.0, STAND), (0.75, 124.0)], left=[(0.0, None), (0.3, None), (0.6, LOW)]),
        "marks": [{"t": 0.45, "label": "The back foot comes down (KaplanStride.PLANT 15)"}]}


STRIKE_BODY = {"torso": [32, 0, 0], **hips(24, 0, 28), "hood": [-20, 0, 0], **DUG}  # lunged in after it
AFTER_BODY = {"torso": [36, 0, 1], **hips(28, 1, 32), "hood": [-24, 0, 0], **DUG}
# Where his fists bring the haft down: the left at its foot before his chest, a block and a half right of his middle,
# the haft 26 degrees below level, so the edge's heel bites 6 px into the deck 33 blocks ahead, at the far end of
# KaplanAxe's lane (REACH 34). Both arms are within reach there (left 94, right 98 of 134 px) and the fists clear of
# his chest; with an axe as long as he is tall, a steeper chop would need his fists above his shoulders.
STRIKE = {"s": LOW, "x": -12.0, "y": 164.0, "z": -90.0, "pitch": 116.0, "yaw": 0.0, "roll": 0.0}


def struck(rig: Rig) -> tuple[Params, Params]:
    """The blow's swung parameters (so the downswing arcs about his shoulders) and the bitten axe's standing ones
    (where it then stays)."""
    pose = posed(STRIKE_BODY)
    at = np.array([STRIKE["x"], STRIKE["y"], STRIKE["z"]])
    return swung(tuple(at - neck(rig, pose)), STRIKE["pitch"], STRIKE["yaw"], STRIKE["roll"]), STRIKE


def fell(rig: Rig) -> Clip:
    """The Felling Stroke: a gathering dip, then up over his hood through the tell (35 ticks, the ember lane burning out
    ahead of him), the top hand sliding up the haft as it rises, a breath held coiled at the top, then down in a quarter
    second along one great arc into the deck as far ahead as his arms reach (``STRIKE``), down the middle of
    KaplanAxe's lane, his weight carried on after it."""
    b, bit = struck(rig)
    return {"length": 2.05, "loop": "hold", "keys": [
        key(0.0, None, READY_BODY, ready_arms(), GRIPPED),
        key(0.35, "in_out", {"torso": [16, 0, -4], **hips(10, -1), "hood": [-2, 0, 0]}, ready_arms(), GRIPPED),
        key(1.3, "in_out_cubic", {"torso": [-7, 0, 1], **hips(0), "hood": [-10, 0, 0]}, UP_ARMS, GRIPPED, LOOSE),
        key(1.47, "out", {"torso": [-10, 0, 1], **hips(-1), "hood": [-12, 0, 0]}, UP_ARMS, GRIPPED, LOOSE),
        key(1.75, "in_cubic", STRIKE_BODY, DOWN_ARMS, GRIPPED),
        key(2.05, "out_back", AFTER_BODY, DOWN_ARMS, GRIPPED)],
        "hold": hold([(0.0, None, READY), (0.35, "in_out", DIP), (0.85, "in_out", LIFT), (1.3, "in_out", TOP),
                      (1.47, "out", COIL), (1.75, "in_cubic", b), (2.05, None, bit)],
                     left=[(0.0, LOW)], right=[(0.0, 124.0), (0.35, 120.0), (0.9, HIGH)]),
        "marks": [{"t": 1.75, "label": "The axe bites: the lane is struck and its keys cut (KaplanAxe.TELL 35)"}]}


def axe_stuck(rig: Rig) -> Clip:
    """The axe fast in the deck: he hauls at the haft, leaning back on it, once hard and once again."""
    _, bit = struck(rig)
    haul = lambda lean, drop: {"torso": [lean + 8, 0, 0], **hips(drop + 10, 0, 18), "hood": [-26, 0, 0],
                                **toes("left", -14, 22, 6), **toes("right", -14, 22, 6)}  # sat back on it
    return {"length": 1.5, "loop": True, "keys": [
        key(0.0, None, AFTER_BODY, DOWN_ARMS, GRIPPED), key(0.4, "in_out", haul(17, 4), DOWN_ARMS, GRIPPED),
        key(0.75, "in_out", AFTER_BODY, DOWN_ARMS, GRIPPED), key(1.1, "in_out", haul(21, 6), DOWN_ARMS, GRIPPED),
        key(1.5, "in_out", AFTER_BODY, DOWN_ARMS, GRIPPED)],
        "hold": hold([(0.0, None, bit)], left=[(0.0, LOW)], right=[(0.0, HIGH)])}


def axe_wrench(rig: Rig) -> Clip:
    """It comes free (20 ticks): levered up, a heave back that rips the bit out of the deck, the axe swung up past his
    shoulder and set down beside him, his left hand letting go, his right loosing it a moment as it stands and taking it
    again at his hip (the two holds are a wrist's half turn apart)."""
    _, bit = struck(rig)
    lever = {**bit, "y": bit["y"] + 26.0, "z": bit["z"] + 18.0, "pitch": bit["pitch"] - 14.0}
    free = {**bit, "y": bit["y"] + 70.0, "z": bit["z"] + 46.0, "pitch": bit["pitch"] - 40.0}
    up = swung((-90.0, -50.0, -50.0), 14.0, 40.0, -40.0, s=HIGH)  # swung up by his right shoulder
    return {"length": 1.0, "loop": False, "keys": [
        key(0.0, None, AFTER_BODY, DOWN_ARMS, GRIPPED),
        key(0.2, "in_out", {"torso": [20, 0, 0], **hips(9), "hood": [-22, 0, 0]}, DOWN_ARMS, GRIPPED),
        key(0.35, "in_cubic", {"torso": [2, 0, -3], **hips(3), "hood": [-8, 0, 0]}, ready_arms(), GRIPPED),
        key(0.6, "out_cubic", {"torso": [-5, 0, -4], **hips(-1), "hood": [-6, 4, 0]}, ready_arms(), GRIPPED),
        key(1.0, "in_out", GRIPPED)],
        "hold": hold([(0.0, None, bit), (0.2, "in_out", lever), (0.35, "in_cubic", free), (0.6, "out_cubic", up),
                      (1.0, "in_out", PLANTED)],
                     right=[(0.0, HIGH), (0.5, HIGH), (0.75, None), (0.95, STAND)],
                     left=[(0.0, LOW), (0.3, LOW), (0.5, None)]),
        "marks": [{"t": 0.35, "label": "The axe tears free (KaplanAxe.WRENCH 20)"}]}


# Kneeling: the axe stood on the deck before his right knee, its head up, his right fist high on the haft.
KNEEL_AXE = stand_at((-60.0, 0.0, -122.0), 170.0, -6.0, 0.0, 0.0)


# His left arm with the hand over his raised knee, its fingers curled down the front of it (solved so the wrist sits on
# the kneecap's top edge): breathed out, breathed in (he sinks onto it), and pressing on it to push himself up.
KNEE_OUT = (-33.0, -37.0, 46.0, 24.0, -4.0)
KNEE_IN = (-33.5, -38.5, 46.0, 24.0, -4.5)
KNEE_PUSH = (-30.0, -80.0, 70.0, 30.0, 14.0)


def kneeling(rig: Rig, torso: float, hood: list[float], left: tuple[float, ...]) -> dict:
    """On his knees leaning on the axe, his left hand over his raised knee."""
    return on_knees(rig, kneeling_legs(), {"torso": [torso, 0, 0], "hood": hood}, GRIPPED, arm("left", *left),
                    fist("left", 20, 10))


def kneel(rig: Rig) -> Clip:
    """Kneeling on the King's Bay until the fight wakes him, leaning on his axe, his left hand over his raised knee: a
    slow breath, then his hood turning a little to look, which sets the fire cage swinging on its chain, and the claws
    on his knee flexing one after another. The reveal holds it close up before the rise, which starts from its first
    key."""
    rest = kneeling(rig, 6, [10, 0, 0], KNEE_OUT)
    breath = kneeling(rig, 10, [16, 0, 0], KNEE_IN)
    look = kneeling(rig, 6, [7, -11, 3], KNEE_OUT)
    claws = {f"left_{part}_{i}": {"rotation": [amp, 0, 0], "period": 1.2, "phase": 0.14 * i - lag, "from": 3.0,
                                  "to": 5.4, "fade": 0.5}
             for i in range(4) for part, amp, lag in (("finger", 5, 0.05), ("claw", 16, 0.0))}
    return {"length": 6.0, "loop": True, "keys": [
        key(0.0, None, rest), key(2.6, "in_out", breath), key(3.6, "in_out", rest), key(4.6, "in_out", look),
        key(6.0, "in_out", rest)],
        "waves": claws, "hold": hold([(0.0, None, KNEEL_AXE)], right=[(0.0, 170.0)])}


def rise(rig: Rig) -> Clip:
    """The reveal: a hand on his knee, up off it leaning on the axe, the hood lifted, the axe swung up and set down
    beside him."""
    k = kneeling(rig, 6, [10, 0, 0], KNEE_OUT)  # the kneel loop's first key, exactly
    push = {**kneeling(rig, 14, [4, 0, 0], KNEE_PUSH), **fist("left", 4, 24)}  # leaning onto the hand, claws in
    half = on_knees(rig, {"left_thigh": [-40, 0, 0], "left_shin": [40, 0, 0], "left_foot": [0, 0, 0],
                          "right_thigh": [-20, 0, 0], "right_shin": [40, 0, 0], "right_foot": [-20, 0, 0],
                          **toes("right", 0, 0), **toes("left", 0, 10)},
                    {"torso": [18, 0, 0], "hood": [-4, 0, 0]}, GRIPPED, arm("left", -10, -10))
    tall = {"torso": [-8, 0, 0], "hood": [-14, 0, 0], **GRIPPED, **arm("left", -10, -20, out=20),
            "root": {"rotation": [0, 0, 0], "position": [0, 0, 0]}}
    raised = swung((-96.0, -40.0, -40.0), 24.0, 50.0, -30.0, s=130.0)  # swung up at his right side
    return {"length": 4.0, "loop": False, "keys": [
        key(0.0, None, k), key(0.9, "in_out", push), key(2.2, "in_out_cubic", half), key(3.1, "out_cubic", tall),
        key(4.0, "in_out", GRIPPED, {"root": tall["root"]})],
        "hold": hold([(0.0, None, KNEEL_AXE), (0.9, None, KNEEL_AXE), (2.2, "in_out_cubic", KNEEL_AXE),
                      (3.1, "out_cubic", raised), (4.0, "in_out", PLANTED)],
                     right=[(0.0, 170.0), (2.2, 170.0), (3.1, 130.0), (4.0, STAND)])}


BRACE = stand_at((-132.0, 0.0, -96.0), 100.0, 22.0, 180.0, 0.0)  # brought low, the axe braced on the deck


def brought_low(plunged: str) -> Clip:
    """The bay under one foot falls: down through it to the hip in half a second, his fist thrown off the haft as he
    drops and the axe toppling onto the deck beside him, where he grabs it to brace himself; then held there
    (LOW_TICKS 100), hauling breaths, the hood up at whoever did it."""
    p = {**low_body(plunged), **GRIPPED}
    heave = {**p, "torso": [51, 0, p["torso"][2]], "hood": [-20, 0, 0]}
    return {"length": 2.0, "loop": "hold", "keys": [
        key(0.0, None, GRIPPED), key(0.5, "in_cubic", p), key(0.8, "out", {**p, "torso": [59, 0, p["torso"][2]]}),
        key(1.4, "in_out", heave), key(2.0, "in_out", p)],
        "hold": hold([(0.0, None, PLANTED), (0.6, "in_out", BRACE)],
                     right=[(0.0, STAND), (0.15, None), (0.45, None), (0.85, 100.0)])}


def haul_out(plunged: str) -> Clip:
    """Heaving out of the gap (HAUL_TICKS 40): his free hand and the braced axe push, the plunged leg comes up over
    the edge, and he stands, the axe stood beside him and his fist shifting to hold it at his hip."""
    p = {**low_body(plunged), **GRIPPED}
    other = "right" if plunged == "left" else "left"
    climb = {"root": {"rotation": [0, 0, 0], "position": [0, -45, 0]}, **trailing(other, 45.0),
             f"{plunged}_thigh": [-80, 0, -12 if plunged == "left" else 12], f"{plunged}_shin": [80, 0, 0], "torso": [12, 0, 0], "hood": [-20, 0, 0],
             **arm("left", -30, -10, 20), **GRIPPED}
    stand = {"root": {"rotation": [0, 0, 0], "position": [0, 0, 0]}, **GRIPPED}
    return {"length": 2.0, "loop": "hold", "keys": [
        key(0.0, None, p), key(0.9, "in_out_cubic", climb), key(2.0, "in_out", stand)],
        "hold": hold([(0.0, None, BRACE), (0.9, None, BRACE), (2.0, "in_out", PLANTED)],
                     right=[(0.0, 100.0), (1.1, 100.0), (1.35, None), (1.75, STAND)])}


def fall() -> Clip:
    """The bay under both feet goes: arms thrown up and out, the axe flung up in his fist, back arched, legs kicking,
    down into the lava."""
    up = lambda lift, out, bend: {**arm("left", lift, bend, out=out), **arm("right", lift, bend, out=out),
                                  "right_hand": [0, 0, 70]}
    flail = {"torso": [-22, 0, 0], "hood": [-26, 0, 0], **up(-150, 40, -20), **GRIPPED, **fist("left", -20),
             "left_thigh": [-35, 0, 0], "left_shin": [40, 0, 0], "right_thigh": [-10, 0, 0], "right_shin": [20, 0, 0],
             **toes("left", -24, -6, 12), **toes("right", 18, 20, 4)}
    sunk = {**flail, "torso": [12, 0, 0], "hood": [-30, 0, 0], **up(-110, 30, -40)}
    return {"length": 2.0, "loop": "hold", "keys": [
        key(0.0, None, GRIPPED, {"right_hand": [0, 0, 70]}), key(0.35, "out_cubic", flail),
        key(1.2, "in_out", {**flail, **up(-160, 46, -10)}), key(2.0, "in_out", sunk)],
        "hold": carried()}


def climb() -> Clip:
    """Up out of the Pit (CLIMB_TICKS 100): the axe hooked over the deck's edge above, his left hand reaching past it,
    hauling hand over hand, a knee up on the pier's face."""
    hook = lambda r, l, knee: {"torso": [24, 0, 0], "hood": [-30, 0, 0], **arm("right", r, -20, 0, 8),
                               "right_hand": [-40, 0, 80], **GRIPPED, **arm("left", l, -15, 0, 8),
                               **fist("left", 30, 20), "left_thigh": [-knee, 0, 0], "left_shin": [knee, 0, 0],
                               "right_thigh": [-(60 - knee), 0, 0], "right_shin": [60 - knee, 0, 0],
                               **toes("left", 24 - knee * 0.5, 30), **toes("right", knee * 0.5 - 6, 30)}
    return {"length": 5.0, "loop": "hold", "keys": [
        key(0.0, None, hook(-160, -120, 20)), key(1.2, "in_out_cubic", hook(-120, -170, 50)),
        key(2.4, "in_out_cubic", hook(-165, -125, 15)), key(3.6, "in_out_cubic", hook(-115, -168, 55)),
        key(5.0, "in_out", GRIPPED, {"right_hand": [0, 0, 70]})],
        "hold": carried()}


def death() -> Clip:
    """The Last Fall's end: he goes back into the lava, arms up, the axe still in his fist, and under."""
    sink = {"root": {"rotation": [0, 0, 0], "position": [0, -260, 0]}, "torso": [-30, 0, 0], "hood": [-36, 0, 0],
            **arm("left", -170, -10, out=30), **arm("right", -170, -10, out=30), "right_hand": [0, 0, 70], **GRIPPED}
    return {"length": 4.0, "loop": "hold", "keys": [
        key(0.0, None, GRIPPED, {"right_hand": [0, 0, 70]}),
        key(1.2, "in_out", {**sink, "root": {"rotation": [0, 0, 0], "position": [0, -60, 0]}, **fist("left", -50, 20)}),
        key(2.6, "in_out", {**sink, "root": {"rotation": [0, 0, 0], "position": [0, -135, 0]}, **fist("left", 20, 40)}),
        key(4.0, "in_out", {**sink, **fist("left", -12)})],
        "hold": carried()}


def clips(geo: dict, materials: dict, only: set[str] = frozenset(), report: Callable[[str], None] = print) -> dict:
    """Every clip (or ``only`` some), its hold worked out frame by frame (``geo_grip.held``); reports how far each fist missed its haft."""
    rig = Rig(geo)
    raw = {"idle": idle(), "walk": walk(), "plant": plant(), "fell": fell(rig), "axe_stuck": axe_stuck(rig),
           "axe_wrench": axe_wrench(rig), "kneel": kneel(rig), "rise": rise(rig),
           "low_left": brought_low("left"), "low_right": brought_low("right"),
           "haul_left": haul_out("left"), "haul_right": haul_out("right"),
           "fall": fall(), "climb": climb(), "death": death()}
    import kaplan_moves  # the Axe's other blows, the Hand's and the Clamp's (#2202); it builds on this file
    axe, plain = kaplan_moves.raw(rig)
    raw.update(axe)
    if only:
        raw, plain = ({n: c for n, c in some.items() if n in only} for some in (raw, plain))
    ready: dict[str, tuple[dict, dict | None]] = {name: (clip, None) for name, clip in plain.items()}
    for name, clip in raw.items():
        done = held(clip, rig, {"axe": AXE}, GRIPS, ARMS)
        frames = done.pop("_grip_misses")
        bad = [f for f in frames if f[2] > 3.0]
        report(f"{name}: grip miss {done.pop('_grip_miss')} px" + (f", over 3 px at {bad[:6]}..." if bad else ""))
        ready[name] = (done, clip["hold"]["hands"])
    # Arms and axe carried clear of his body (Ian, 2026-12-16): the Hand's clips free his left arm alone.
    return clear_all(geo, still(geo, materials), ready, AXE, GRIPS, ARMS, report, [HOOD])
