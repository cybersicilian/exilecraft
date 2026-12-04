#!/usr/bin/env python3
"""Kaplan's clips as key poses (docs/bosses/23-kaplan.md § Animations), for ``kaplan_rig.py``.

A giant moves slowly and lands hard: long eased wind-ups, a short fast fall onto each blow, the weight carried on
through the body after it. Every impact frame is the server's: the Felling Stroke lands 1.75 s into ``fell``
(KaplanAxe.TELL 35), the axe is stuck for ``axe_stuck`` (STUCK 60) and wrenched free over ``axe_wrench`` (WRENCH 20),
the plant takes 0.75 s (KaplanStride.PLANT 15), brought low holds 5 s (LOW_TICKS 100) and the haul out takes 2 s
(HAUL_TICKS 40), the Fall's flail 2 s, then the lava (PIT_TICKS 60), and the Climb 5 s (CLIMB_TICKS 100).

His feet stand where the server's stride puts them (``KaplanGeoModel`` reaches them each frame while he is on his
feet), so standing clips key no legs. Kneeling, brought low, the Fall and the Climb key them, and the model leaves
them be.

Angles are GeckoLib's degrees added to the rest pose (tools/textures/geo_preview.rot): +X swings a hanging limb back
and leans the torso forward, -X swings it forward and up; a left limb swings out with -Z, a right one with +Z; +Y
turns the front toward his right (-x). The torso rests stooped 15 degrees and the upper arms rest turned back 15 to
hang plumb, so an arm's line from the shoulder is the sum of the torso's and the arm chain's keys. The axe's haft
points up from his fist at rest: its key turns it in the fist (90 points the head ahead, 180 down).
"""
from __future__ import annotations

import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_rig import two_bone  # noqa: E402

THIGH, SHIN = 64.0, 60.0  # rig pixels, hip to knee and knee to ankle
ANKLE = 12.0  # the ankle's height over the sole


def arm(side: str, up: float, elbow: float = 0.0, wrist: float = 0.0, inward: float = 0.0, out: float = 0.0) -> dict:
    """One arm: ``up`` raises it forward (negative is up), ``elbow`` bends the forearm forward, ``inward`` swings a
    forward arm in toward his middle (about y), ``out`` lifts an overhead or hanging arm away from his side."""
    s = 1 if side == "left" else -1
    return {f"{side}_upper_arm": [up, inward * s, -out * s], f"{side}_forearm": [elbow, 0, 0],
            f"{side}_hand": [wrist, 0, 0]}


def both(up: float, elbow: float = 0.0, wrist: float = 0.0, inward: float = 0.0, out: float = 0.0) -> dict:
    return {**arm("left", up, elbow, wrist, inward, out), **arm("right", up, elbow, wrist, inward, out)}


def folded(side: str, drop: float, reach: float, splay: float = 30.0) -> dict:
    """A leg folded under a hip ``drop`` pixels lower than at rest, its sole flat on the old floor ``reach`` pixels
    ahead of the hip: the thigh and shin solved in the leg's plane, the foot turned back to level. The knee is splayed
    ``splay`` degrees out to his side, so his chest pitched over it clears it."""
    rise = -(136.0 - drop - ANKLE)
    a1, a2 = two_bone(THIGH, SHIN, reach, rise, bend=1)
    thigh = -(a1 + 90.0)
    shin = -(a2 + 90.0)
    out = -splay if side == "left" else splay  # a left limb goes out along -z
    return {f"{side}_thigh": [thigh, 0, out], f"{side}_shin": [shin - thigh, 0, 0], f"{side}_foot": [-shin, 0, -out]}


def key(t: float, ease: str | None, *parts: dict) -> dict:
    pose: dict = {}
    for p in parts:
        pose.update(p)
    k = {"t": t, "pose": pose}
    if ease:
        k["ease"] = ease
    return k


# -- poses ---------------------------------------------------------------------------------------------------------

def ready() -> dict:
    """Planted for a blow: the axe brought across his body in both hands, head up over his left shoulder (the sheet's
    front view)."""
    return {"torso": [6, 0, 0], **arm("right", -40, -35, 0, 10), **arm("left", -55, -30, 0, 28),
            "axe": [40, 0, -30]}


def overhead(lean: float = -12.0) -> dict:
    """The Felling Stroke's top: both arms up over the hood and a little back, the haft down his back, his weight
    thrown back. The hood stays set in the dome (tipped back, it would sink into it)."""
    return {"torso": [lean, 0, 0], **both(-165, -15, -5, out=-14), "axe": [62, 0, 0]}


# The bite, whatever his lean: (arms up, axe) for each torso lean, solved with geo_rig.point so the edge's lowest corner
# sits 6 px into the deck 31 blocks ahead of his feet (z -248), near the far end of KaplanAxe's lane (REACH 34), and
# stays within a block of it while he hauls at it.
BITE = {28: (-91.2, 177.8), 25: (-85.2, 172.3), 21: (-75.4, 161.7), 16: (-72.7, 165.0)}


def bitten(lean: float = 25.0) -> dict:
    """The axe in the deck far ahead of him: arms down after it, the haft along their line, his back bent over it."""
    up, axe = BITE[lean]
    return {"torso": [lean, 0, 0], **both(up, 0, 10, inward=18), "axe": [axe, 0, 0]}  # the hood bowed with him


def kneeling() -> dict:
    """Down on his right knee before the throne, the axe stood upright before him in his right fist, his left hand on
    his left knee, his hood bowed."""
    return {"left_thigh": [-74, 0, -14], "left_shin": [76, 0, 0], "left_foot": [0, 0, 14], "right_thigh": [8, 0, 0],
            "right_shin": [82, 0, 0], "right_foot": [-30, 0, 0], "torso": [6, 0, 0], "hood": [16, 0, 0],
            **arm("right", -45, -20, 0, 8), "axe": [50, 0, 0], **arm("left", -38, -12, 10, 6)}


def low(plunged: str) -> dict:
    """Brought low: the bay under one foot gone, that leg down through the floor to the hip, the other folded up
    under him, his chest pitched over onto his free hand and the axe planted on the deck."""
    other = "right" if plunged == "left" else "left"
    drop = 110.0
    return {"root": {"rotation": [0, 0, 0], "position": [0, -drop, 0]},
            f"{plunged}_thigh": [-8, 0, 0], f"{plunged}_shin": [4, 0, 0], **folded(other, drop, 40.0),
            "torso": [42, 0, 4 if plunged == "left" else -4], "hood": [-28, 0, 0],
            **arm("left", -10, -20, 25, 6), **arm("right", -20, -25, 10, 4), "axe": [60, 0, 0]}


# -- clips ---------------------------------------------------------------------------------------------------------

def idle() -> dict:
    """Breath in his shoulders over four seconds; the vents puff on the out-breath (effects)."""
    breathe = {"torso": [-2, 0, 0], "hood": [-1.5, 0, 0], **both(-1.5, -2)}
    return {"length": 4.0, "loop": True, "keys": [
        key(0.0, None), key(1.8, "in_out", breathe), key(4.0, "in_out")]}


def walk() -> dict:
    """His weight from foot to foot over a stride (the feet are the stride's): the torso rolls over the planted side,
    the hips drop as a foot comes down, the free arm swings against it, the clamp sways."""
    side = lambda s: {"torso": [3, 0, 4 * s], "hips": {"rotation": [0, 0, -2 * s], "position": [0, -3, 0]},
                      **arm("left", 6 * s, -4), "right_upper_arm": [-2 * s, 0, 0]}
    return {"length": 2.0, "loop": True, "keys": [
        key(0.0, None, side(1)), key(1.0, "in_out", side(-1)), key(2.0, "in_out", side(1))]}


def plant() -> dict:
    """The back foot drawn up beside the front one with a thud (the stride's 15 ticks), the axe lifted across him."""
    thud = {"hips": {"rotation": [0, 0, 0], "position": [0, -6, 0]}, "torso": [8, 0, 0], **both(-10, -10)}
    return {"length": 0.75, "loop": False, "keys": [
        key(0.0, None), key(0.45, "in_cubic", thud), key(0.75, "out_back", ready())],
        "marks": [{"t": 0.45, "label": "The back foot comes down (KaplanStride.PLANT 15)"}]}


def fell() -> dict:
    """The Felling Stroke: up over his hood through the tell (35 ticks, the ember lane burning out ahead of him), a
    breath held at the top, then down in a quarter second into the deck 31 blocks ahead, his weight after it."""
    return {"length": 2.05, "loop": "hold", "keys": [
        key(0.0, None, ready()),
        key(1.3, "in_out_cubic", overhead(-12)),
        key(1.47, "out", overhead(-15), {"left_upper_arm": [-170, 0, 14], "right_upper_arm": [-170, 0, -14]}),
        key(1.75, "in_cubic", bitten(25)),
        key(2.05, "out_back", bitten(28))],
        "marks": [{"t": 1.75, "label": "The axe bites: the lane is struck and its keys cut (KaplanAxe.TELL 35)"}]}


def axe_stuck() -> dict:
    """The axe fast in the deck: he hauls at the haft, leaning back on it, once hard and once again."""
    base = bitten(28)
    haul = lambda lean: {**bitten(lean), "hips": {"rotation": [0, 0, 0], "position": [0, -4, 0]}}
    return {"length": 1.5, "loop": True, "keys": [
        key(0.0, None, base), key(0.4, "in_cubic", haul(16)), key(0.75, "out", base),
        key(1.1, "in_cubic", haul(21)), key(1.5, "out", base)]}


def axe_wrench() -> dict:
    """It comes free (20 ticks): a heave back, the axe ripped up out of the deck and swung up to his side."""
    return {"length": 1.0, "loop": False, "keys": [
        key(0.0, None, bitten(28)),
        key(0.35, "in_cubic", {"torso": [4, 0, 0], **both(-105, -10, 0, inward=12), "axe": [150, 0, 0]}),
        key(0.6, "out_cubic", {"torso": [-4, 0, 0], **arm("right", -60, -30), **arm("left", -20, -10), "axe": [40, 0, 0]}),
        key(1.0, "in_out")],
        "marks": [{"t": 0.35, "label": "The axe tears free (KaplanAxe.WRENCH 20)"}]}


def kneel() -> dict:
    """Kneeling on the King's Bay until the fight wakes him; he breathes, slow."""
    k = kneeling()
    breath = {**k, "torso": [9, 0, 0], "hood": [14, 0, 0]}
    return {"length": 4.0, "loop": True, "ground": {"on": ["left_foot", "right_shin", "right_foot"]}, "keys": [
        key(0.0, None, k), key(2.0, "in_out", breath), key(4.0, "in_out", k)]}


def rise() -> dict:
    """The reveal: a hand on his knee, up off it, the hood lifted, the axe swung up and set beside him."""
    k = kneeling()
    push = {**k, "torso": [24, 0, 0], "hood": [6, 0, 0], **arm("left", -30, -6, 10, 6)}
    half = {"left_thigh": [-40, 0, 0], "left_shin": [40, 0, 0], "right_thigh": [-20, 0, 0], "right_shin": [40, 0, 0],
            "torso": [18, 0, 0], "hood": [-4, 0, 0], **arm("right", -50, -20), "axe": [50, 0, 0], **arm("left", -10, -10)}
    tall = {"torso": [-8, 0, 0], "hood": [-14, 0, 0], **arm("right", -80, -40), "axe": [70, 0, -20],
            **arm("left", -10, -20, out=20)}
    return {"length": 4.0, "loop": False, "ground": {"on": ["left_foot", "right_foot", "right_shin"]}, "keys": [
        key(0.0, None, k), key(0.9, "in_out", push), key(2.2, "in_out_cubic", half), key(3.1, "out_cubic", tall),
        key(4.0, "in_out")]}


def brought_low(plunged: str) -> dict:
    """The bay under one foot falls: down through it to the hip in half a second, then held there (LOW_TICKS 100),
    hauling breaths, the hood up at whoever did it."""
    p = low(plunged)
    heave = {**p, "torso": [38, 0, p["torso"][2]], "hood": [-32, 0, 0]}
    return {"length": 2.0, "loop": "hold", "keys": [
        key(0.0, None), key(0.5, "in_cubic", p), key(0.8, "out", {**p, "torso": [46, 0, p["torso"][2]]}),
        key(1.4, "in_out", heave), key(2.0, "in_out", p)]}


def haul_out(plunged: str) -> dict:
    """Heaving out of the gap (HAUL_TICKS 40): his free hand and the axe push, the plunged leg comes up over the edge."""
    p = low(plunged)
    other = "right" if plunged == "left" else "left"
    climb = {"root": {"rotation": [0, 0, 0], "position": [0, -45, 0]}, **folded(other, 45.0, 30.0),
             f"{plunged}_thigh": [-95, 0, 0], f"{plunged}_shin": [95, 0, 0], "torso": [30, 0, 0], "hood": [-20, 0, 0],
             **arm("left", -30, -10, 20), **arm("right", -40, -20, 10), "axe": [60, 0, 0]}
    return {"length": 2.0, "loop": "hold", "keys": [
        key(0.0, None, p), key(0.9, "in_out_cubic", climb), key(2.0, "in_out")]}


def fall() -> dict:
    """The bay under both feet goes: arms thrown up and out, back arched, legs kicking, down into the lava."""
    flail = {"torso": [-22, 0, 0], "hood": [-26, 0, 0], **both(-150, -20, 0, out=40), "axe": [30, 0, 0],
             "left_thigh": [-35, 0, 0], "left_shin": [40, 0, 0], "right_thigh": [-10, 0, 0], "right_shin": [20, 0, 0]}
    sunk = {**flail, "torso": [12, 0, 0], "hood": [-30, 0, 0], **both(-110, -40, out=30), "axe": [80, 0, 0]}
    return {"length": 2.0, "loop": "hold", "keys": [
        key(0.0, None), key(0.35, "out_cubic", flail), key(1.2, "in_out", {**flail, **both(-160, -10, out=46)}),
        key(2.0, "in_out", sunk)]}


def climb() -> dict:
    """Up out of the Pit (CLIMB_TICKS 100): the axe hooked over the deck's edge above, his left hand reaching past it,
    hauling hand over hand, a knee up on the pier's face."""
    hook = lambda r, l, knee: {"torso": [24, 0, 0], "hood": [-30, 0, 0], **arm("right", r, -20, 0, 8),
                               "axe": [120, 0, 0], **arm("left", l, -15, 0, 8),
                               "left_thigh": [-knee, 0, 0], "left_shin": [knee, 0, 0],
                               "right_thigh": [-(60 - knee), 0, 0], "right_shin": [60 - knee, 0, 0]}
    return {"length": 5.0, "loop": "hold", "keys": [
        key(0.0, None, hook(-160, -120, 20)), key(1.2, "in_out_cubic", hook(-120, -170, 50)),
        key(2.4, "in_out_cubic", hook(-165, -125, 15)), key(3.6, "in_out_cubic", hook(-115, -168, 55)),
        key(5.0, "in_out", {})]}


def death() -> dict:
    """The Last Fall's end: he goes back into the lava, arms up, and under."""
    sink = {"root": {"rotation": [0, 0, 0], "position": [0, -260, 0]}, "torso": [-30, 0, 0], "hood": [-36, 0, 0],
            **both(-170, -10, out=30), "axe": [60, 0, 0]}
    return {"length": 4.0, "loop": "hold", "keys": [
        key(0.0, None), key(1.2, "in_out", {**sink, "root": {"rotation": [0, 0, 0], "position": [0, -60, 0]}}),
        key(4.0, "in_quad", sink)]}


def clips() -> dict:
    return {"idle": idle(), "walk": walk(), "plant": plant(), "fell": fell(), "axe_stuck": axe_stuck(),
            "axe_wrench": axe_wrench(), "kneel": kneel(), "rise": rise(),
            "low_left": brought_low("left"), "low_right": brought_low("right"),
            "haul_left": haul_out("left"), "haul_right": haul_out("right"),
            "fall": fall(), "climb": climb(), "death": death()}


if __name__ == "__main__":
    import json
    print(json.dumps({n: round(c["length"], 2) for n, c in clips().items()}))
    print(json.dumps(folded("right", 110.0, 40.0)))
