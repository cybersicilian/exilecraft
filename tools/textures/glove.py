#!/usr/bin/env python3
"""A small jointed hand for a boss of man's height: four fingers of two joints and a thumb on a palm that faces the
body, in place of a block with finger strips drawn on it (Ian, 2026-12-16: "refine and improve all the boss models,
especially those with hand and toe joints").

``glove(...)`` returns the palm's cubes and the finger bones, ready to hang from the model's own hand bone, whose name
and pivot stay as they were (clips, effects and Java name it). ``hand(...)`` is the same hand for ``boss_hands``: the
fingers stand in a row front to back, so they close inward about z and their fist's tube runs front to back, as Vohr's
do; a forearm held out in front of the body so holds an upright staff, and one hanging at the side a lance.
"""
from __future__ import annotations

from dataclasses import dataclass

from geo_hands import Hand
from geo_rig import bone


@dataclass(frozen=True)
class Glove:
    """A hand's measures in pixels: the palm's thickness (x), length (y) and breadth (z); the fingers' width, the gap
    between them, and their two joints' lengths; ``steps``, how much longer than that each finger is, index to
    little."""
    thick: float
    length: float
    breadth: float
    finger: float
    gap: float
    joints: tuple[float, float]
    steps: tuple[float, float, float, float] = (0.0, 0.5, 0.5, 0.0)


def names(palm: str) -> tuple[tuple[tuple[str, str], ...], tuple[str, str]]:
    return (tuple((f"{palm}_finger_{i}", f"{palm}_finger_{i}_tip") for i in range(4)),
            (f"{palm}_thumb", f"{palm}_thumb_tip"))


def box(x: float, y: float, z: float, w: float, h: float, d: float) -> dict:
    """A cube centred on ``x`` and ``z`` whose top is at ``y``."""
    return {"origin": [round(x - w / 2, 3), round(y - h, 3), round(z - d / 2, 3)], "size": [w, h, d], "uv": [0, 0]}


def glove(palm: str, side: int, at: tuple[float, float, float], g: Glove) -> tuple[list[dict], list[dict]]:
    """The palm's cubes and the finger bones of the hand ``palm``, its wrist at ``at``, ``side`` +1 for the left."""
    x, y, z = at
    fingers, thumb = names(palm)
    cubes = [box(x, y, z, g.thick, g.length, g.breadth)]
    bones: list[dict] = []
    knuckle = y - g.length
    pitch = g.finger + g.gap
    for i, (base, tip) in enumerate(fingers):
        fz = z + (i - 1.5) * pitch
        near, far = g.joints[0] + g.steps[i] / 2, g.joints[1] + g.steps[i] / 2
        near, far = round(near * 2) / 2, round(far * 2) / 2
        # The joints sit on the palm's side of the finger, so a fist folds shut without opening a notch on its back.
        fx = x - side * g.finger / 4
        bones.append(bone(base, palm, (fx, knuckle, fz), [box(x, knuckle, fz, g.finger, near, g.finger)]))
        bones.append(bone(tip, base, (fx, knuckle - near, fz), [box(x, knuckle - near, fz, g.finger, far, g.finger)]))
    # The thumb rides the palm's front edge, a little toward the body, and folds back over the fingers.
    tx, ty = x - side * round(g.thick / 2) / 2, y - round(g.length * 0.8) / 2
    tz = z - g.breadth / 2 - g.finger / 2
    half = max(1.0, round(g.length * 0.5 * 2) / 2)
    bones.append(bone(thumb[0], palm, (tx, ty, tz), [box(tx, ty, tz, g.finger, half, g.finger)]))
    bones.append(bone(thumb[1], thumb[0], (tx, ty - half, tz), [box(tx, ty - half, tz, g.finger, half, g.finger)]))
    return cubes, bones


def hand(palm: str, side: int) -> Hand:
    """``glove``'s hand for ``boss_hands.SPECS``."""
    s = float(side)
    fingers, thumb = names(palm)
    return Hand(palm, fingers, thumb, (0.0, 0.0, -s), (1.0, 0.0, 0.0), (0.7, 0.0, -0.7 * s))


def fit(bones: list[dict], materials: dict, palm: str, side: int, g: Glove) -> None:
    """Give the hand bone ``palm`` of ``bones`` this hand in place of its cubes, the fingers in the palm's material."""
    b = next(b for b in bones if b["name"] == palm)
    cubes, fingers = glove(palm, side, tuple(b["pivot"]), g)
    b["cubes"] = cubes
    at = bones.index(b) + 1
    bones[at:at] = fingers
    worn = materials.get(palm)
    if worn is None:
        return
    for f in fingers:
        # A hand that wears its twin's skin (``same``) has fingers that wear its twin's fingers'.
        materials[f["name"]] = {**worn, "same": worn["same"] + f["name"][len(palm):]} if "same" in worn else worn
