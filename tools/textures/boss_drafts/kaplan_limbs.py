#!/usr/bin/env python3
"""Kaplan's hands, shins and feet, jointed (Ian, 2026-12-16: "refine and improve all the boss models, especially those
with hand and toe joints - starting with Kaplan"), for ``kaplan_rig.py``.

ChatGPT's draft gave him a brick of a palm with four slabs for fingers, each a single joint as deep as the palm, so a
fist was a folded box with the haft running through it; and a slab of a foot with toes and talons fixed to it. This
module draws those parts again and takes the place of the draft's bones of the same names:

- **Hand**: a palm with a wrist, a thumb's pad and a heel, knuckles in a shallow arc, and four fingers of three joints
  each: ``finger_<i>`` at the knuckle, ``finger_<i>_mid``, and ``claw_<i>``, the last joint with its claw. The thumb has
  two: ``thumb`` and ``thumb_claw``. The joints' spacing is worked out from the haft: every finger's three bones lie
  against a bar ``HAFT`` px from its middle when the fist is shut (``wrap``), so the fist closes round the axe.
- **Foot**: a heel, an arch, a broad ball and three toes of two joints: ``toe_<i>`` at the ball and ``talon_<i>``, the
  toe's end with its claw, so a foot can roll, grip and tuck under a knee.
- **Shin**: a calf that swells behind and narrows to the ankle's wraps. The knee's and shin's iron bands stay the
  draft's.

Rig pixels, his left side (+x), front at -z; ``limbs`` mirrors it for his right. Joints the game and the clips name
(wrist, ankle, knee) are where the draft has them. Rotations are Bedrock degrees as ``geo_preview.rot`` draws them: on
a finger hanging down, +X closes it toward the palm (+z); on a toe pointing ahead, -X lifts it.
"""
from __future__ import annotations

import copy
import math

Bone = dict
Vec = tuple[float, float, float]

HAFT = 7.0  # the bar a shut fist closes round: the axe's haft is 12 across, its leather 16
THICK = 13.0  # a finger's depth at the knuckle
R = HAFT + THICK / 2  # from the bar's middle to a wrapped finger's middle line
KNUCKLE_Z = -13.0
HOLLOW: Vec = (80.0, 100.0, KNUCKLE_Z + R)  # the bar's middle in a shut left fist; it runs along x

# index (by his body) to little: the finger's middle line, its knuckle's height, its three bones' lengths, its width
FINGERS = ((62.5, 91.0, (18.0, 16.0, 10.0), 11.0), (74.5, 90.0, (19.5, 17.0, 11.0), 11.0),
           (86.5, 90.5, (18.5, 16.5, 10.0), 11.0), (98.0, 92.5, (16.0, 14.0, 9.0), 10.0))
# Each toe's middle line, its length from the ball, its width.
TOES = ((21.0, 13.0, 14.0), (38.0, 16.0, 15.0), (55.0, 12.0, 13.0))
BALL = (9.0, -35.0)  # the toes' joint: its height and how far ahead of the ankle

Pose = dict[str, list[float]]


def wrap(i: int) -> tuple[float, float, float]:
    """The three joint turns that lay finger ``i`` against the bar: each bone's middle line touches the circle ``R``
    round ``HOLLOW``, so the turn at a joint is twice the angle its tangent points make."""
    _, y, (first, second, _), _ = FINGERS[i]
    a = math.atan((HOLLOW[1] - y) / R)
    b = math.atan(first / R - math.tan(a))
    c = math.atan(second / R - math.tan(b))
    return tuple(math.degrees(2 * v) for v in (a, b, c))


# A hand open, at rest and shut, as joint turns: (knuckle, middle, claw) a finger, (base, tip) the thumb's about x, and
# the thumb's splay from the palm.
REST = ((14.0, 18.0, 14.0), (17.0, 22.0, 16.0), (21.0, 26.0, 18.0), (26.0, 30.0, 20.0))
REST_THUMB, REST_SPLAY = (28.0, -8.0), 34.0
SHUT_THUMB, SHUT_SPLAY = (94.0, -78.0), 4.0  # over the top of the bar and down across the index finger's end
OPEN = (-6.0, 2.0, 6.0)
OPEN_THUMB, OPEN_SPLAY = (6.0, 6.0), 52.0
FAN = (11.0, 3.5, -3.5, -11.0)  # how far each finger of an open hand leans from the middle


def _lerp(a: float, b: float, x: float) -> float:
    return a + (b - a) * x


def closed(side: str, shut: float, claw: float = 0.0) -> Pose:
    """A hand ``shut`` so far: -1 spread wide, 0 at rest, 1 closed round the haft, above 1 clenched past it; its claws
    hooked ``claw`` degrees more. Keys added to the model's rest, as a clip's are."""
    s = 1.0 if side == "left" else -1.0
    out: Pose = {}
    far = min(shut, 1.0) if shut >= 0 else -max(shut, -1.0)
    for i in range(4):
        goal = wrap(i) if shut >= 0 else OPEN
        turn = [_lerp(r, g, far) - r for r, g in zip(REST[i], goal)]
        if shut > 1:
            turn = [v + 30.0 * (shut - 1.0) for v in turn]
        turn[2] += claw
        fan = FAN[i] * -min(shut, 0.0)
        names = (f"{side}_finger_{i}", f"{side}_finger_{i}_mid", f"{side}_claw_{i}")
        for name, v, z in zip(names, turn, (fan, 0.0, 0.0)):
            out[name] = [round(v, 3), 0.0, round(z * s, 3)]
    goal, splay = (SHUT_THUMB, SHUT_SPLAY) if shut >= 0 else (OPEN_THUMB, OPEN_SPLAY)
    out[f"{side}_thumb"] = [round(_lerp(REST_THUMB[0], goal[0], far) - REST_THUMB[0], 3), 0.0,
                            round((_lerp(REST_SPLAY, splay, far) - REST_SPLAY) * s, 3)]
    out[f"{side}_thumb_claw"] = [round(_lerp(REST_THUMB[1], goal[1], far) - REST_THUMB[1] - claw * 0.3, 3), 0.0, 0.0]
    return out


def toes(side: str, bend: float, claw: float = 0.0, fan: float = 0.0) -> Pose:
    """A foot's toes bent at the ball (``bend``, negative lifts them, as when the heel comes up), their claws hooked
    ``claw`` more and the outer two spread ``fan``."""
    s = 1.0 if side == "left" else -1.0
    out: Pose = {}
    for i in range(3):
        out[f"{side}_toe_{i}"] = [bend, round((1 - i) * fan * s, 3), 0.0]
        out[f"{side}_talon_{i}"] = [claw, 0.0, 0.0]
    return out


# -- the model -----------------------------------------------------------------------------------------------------

def _half(v: float) -> float:
    return round(v * 2) / 2


def _box(x: float, y: float, z: float, w: float, h: float, d: float) -> dict:
    """A cube from its least corner, on the half-pixel grid."""
    return {"origin": [_half(x), _half(y), _half(z)], "size": [_half(w), _half(h), _half(d)], "uv": [0, 0]}


def _bone(name: str, parent: str, pivot: Vec, cubes: list[dict], rotation: Vec | None = None) -> Bone:
    out: Bone = {"name": name, "parent": parent, "pivot": [float(v) for v in pivot]}
    if rotation:
        out["rotation"] = [float(v) for v in rotation]
    return {**out, "cubes": cubes}


def _segment(x: float, y: float, z: float, length: float, w: float, d: float, knob: float) -> list[dict]:
    """One bone of a finger hanging from its joint at (x, y, z): the shaft, and a knuckle a little wider round the joint
    that fills the bend when the joint closes."""
    return [_box(x - w / 2, y - length, z - d / 2, w, length, d),
            _box(x - w / 2 - 0.5, y - knob / 2, z - d / 2 - 1, w + 1, knob, d + 0.5)]


def _claw(x: float, y: float, z: float, w: float, d: float) -> list[dict]:
    """A claw under a finger's end at (x, y, z), four steps to a point, hooking toward the palm (+z)."""
    return [_box(x - w / 2, y - 4, z - d / 2, w, 6, d), _box(x - w / 2 + 1, y - 8, z - d / 2 + 1.5, w - 2, 5, d - 2.5),
            _box(x - w / 2 + 2, y - 12, z - d / 2 + 3.5, w - 4, 5, d - 4.5),
            _box(x - 1, y - 15, z - d / 2 + 5.5, 2, 4, 2.5)]


def hand() -> list[Bone]:
    palm = [_box(60, 112, -27, 40, 10, 26),  # the wrist, inside the cuff's wraps
            _box(57, 100, -26, 47, 14, 20), _box(56, 91, -25, 49, 10, 18),  # the back of the hand, to the knuckles
            _box(59, 108, -28, 41, 6, 3),
            _box(84, 102, -6.5, 18, 13, 5), _box(60, 108, -6.5, 18, 8, 4.5)]  # the heel, and the thumb's pad
    for x, y, _, w in FINGERS:  # each finger's cord down the back of the hand to its knuckle
        palm += [_box(x - 1.5, 97, -28, 3, 13, 3), _box(x - w / 2 + 0.5, y - 3, -27, w - 1, 8, 4)]
    out = [_bone("left_hand", "left_forearm", (80, 120, 0), palm)]
    for i, (x, y, (first, second, third), w) in enumerate(FINGERS):
        z, rest = KNUCKLE_Z, REST[i]
        mid, tip = y - first, y - first - second
        out.append(_bone(f"left_finger_{i}", "left_hand", (x, y, z), _segment(x, y, z, first, w, THICK, 8),
                         (rest[0], 0, 0)))
        out.append(_bone(f"left_finger_{i}_mid", f"left_finger_{i}", (x, mid, z),
                         _segment(x, mid, z, second, w - 1, THICK - 1, 7), (rest[1], 0, 0)))
        out.append(_bone(f"left_claw_{i}", f"left_finger_{i}_mid", (x, tip, z), [], (rest[2], 0, 0)))
        out.append(_bone(f"left_finger_{i}_tip", f"left_claw_{i}", (x, tip, z),
                         _segment(x, tip, z, third, w - 2, THICK - 2, 6)))
        out.append(_bone(f"left_claw_{i}_horn", f"left_claw_{i}", (x, tip - third, z),
                         _claw(x, tip - third, z, w - 3, THICK - 4)))
    x, y, z = 55.0, 113.0, -13.0
    out.append(_bone("left_thumb", "left_hand", (x, y, z),
                     _segment(x, y, z, 21, 12, 14, 10) + [_box(x - 5, y - 13, z + 5, 10, 11, 4)],
                     (REST_THUMB[0], 0, REST_SPLAY)))
    out.append(_bone("left_thumb_claw", "left_thumb", (x, y - 21, z), [], (REST_THUMB[1], 0, 0)))
    out.append(_bone("left_thumb_tip", "left_thumb_claw", (x, y - 21, z), _segment(x, y - 21, z, 13, 11, 12, 7)))
    # The thumb's claw hooks the other way, toward the fingers it closes over.
    out.append(_bone("left_thumb_horn", "left_thumb_claw", (x, y - 34, z),
                     [{**c, "origin": [c["origin"][0], c["origin"][1], 2 * z - c["origin"][2] - c["size"][2]]}
                      for c in _claw(x, y - 34, z, 8, 9)]))
    return out


def foot() -> list[Bone]:
    y, z = BALL
    sole = [_box(16, 0, 6, 44, 12, 20), _box(20, 2, 25, 36, 9, 4), _box(19, 11, 4, 38, 8, 19),  # the heel
            _box(17, 2, -16, 42, 13, 23), _box(19, 14, -18, 38, 7, 24),  # the arch, clear of the deck
            _box(12, 0, -36, 52, 13, 21), _box(16, 12, -30, 44, 5, 13),  # the ball, broader than the heel
            _box(10, 1, -33, 3, 8, 15), _box(63, 1, -33, 3, 8, 15)]
    for x, _, w in TOES:  # each toe's cord up the instep
        sole.append(_box(x * 0.9 + 3.8 - 1.5, 15, -27, 3, 4, 12))
        sole.append(_box(x - w / 2 + 1, 11, -38, w - 2, 4, 9))
    out = [_bone("left_foot", "left_shin", (38, 12, 0), sole)]
    for i, (x, length, w) in enumerate(TOES):
        end = z - length
        out.append(_bone(f"left_toe_{i}", "left_foot", (x, y - 3, z),
                         [_box(x - w / 2, 0, end, w, 11, length + 1), _box(x - w / 2 + 1, 10, end + 2, w - 2, 3, 8)]))
        out.append(_bone(f"left_talon_{i}", f"left_toe_{i}", (x, y - 4, end), []))
        out.append(_bone(f"left_toe_{i}_tip", f"left_talon_{i}", (x, y - 4, end),
                         [_box(x - w / 2 + 0.5, 0.5, end - 8, w - 1, 9.5, 10),
                          _box(x - w / 2 + 1.5, 9, end - 6, w - 3, 2, 6)]))
        out.append(_bone(f"left_talon_{i}_horn", f"left_talon_{i}", (x, y - 4, end - 8),
                         [_box(x - 4, 3, end - 13, 8, 7, 8), _box(x - 3, 2, end - 18, 6, 6, 6),
                          _box(x - 2, 1, end - 22, 4, 4, 5), _box(x - 1, 0, end - 25, 2, 3, 4)]))
    return out


def shin() -> list[Bone]:
    """The shin's cloth, to take the place of the draft's straight box, and the wraps round the narrower ankle."""
    cloth = [_box(15, 46, -23, 46, 27, 46), _box(17, 30, -21, 42, 17, 42), _box(18, 13, -20, 40, 18, 40),
             _box(20, 48, 22, 36, 19, 4), _box(23, 36, 20, 30, 13, 4),  # the calf
             _box(18, 57, -25, 20, 4, 2), _box(39, 52, 25, 14, 3, 2), _box(36, 33, -23, 20, 3, 2),
             _box(20, 27, -22, 16, 3, 2)]

    def band(x: float, y: float, z: float, w: float, h: float, d: float, t: float = 2) -> list[dict]:
        return [_box(x, y, z, w, h, t), _box(x, y, z + d - t, w, h, t), _box(x, y, z + t, t, h, d - 2 * t),
                _box(x + w - t, y, z + t, t, h, d - 2 * t)]

    wraps = band(16, 12, -22, 44, 6, 44) + band(15, 17, -21, 45, 7, 43) + band(16.5, 23, -22, 43, 5, 43.5) \
        + [_box(19, 16, -24, 9, 12, 3)]
    return [_bone("left_shin", "left_thigh", (38, 72, 0), cloth),
            _bone("left_ankle_wraps", "left_shin", (38, 18, 0), wraps)]


def mirrored(bone: Bone) -> Bone:
    """His right side's bone from his left's: reflected in x, its turns about y and z turned back."""
    out = copy.deepcopy(bone)
    out["name"] = bone["name"].replace("left_", "right_", 1)
    out["parent"] = bone["parent"].replace("left_", "right_", 1)
    out["pivot"][0] *= -1
    if "rotation" in out:
        out["rotation"] = [out["rotation"][0], -out["rotation"][1], -out["rotation"][2]]
    for c in out["cubes"]:
        c["origin"][0] = -c["origin"][0] - c["size"][0]
    return out


SKIN = {"material": "char_hide", "finish": ["soot"], "cracks": "wound", "blood": "ember"}
HORN = {"material": "horn", "finish": []}
GONE = ("_hand", "_thumb", "_finger_", "_claw_", "_foot", "_talons")  # the draft's bones these take the place of


def limbs(bones: list[Bone], looks: dict[str, dict]) -> tuple[list[Bone], dict[str, dict]]:
    """``bones`` and ``looks`` (the draft's) with his hands, shins and feet drawn as this module has them."""
    redrawn = {b["name"]: b for left in shin() for b in (left, mirrored(left))}
    kept = [redrawn.get(b["name"], b) for b in bones
            if not (b["name"].startswith(("left_", "right_")) and any(g in b["name"] for g in GONE))]
    names = {b["name"] for b in kept}
    looks = {n: look for n, look in looks.items() if n in names}
    for left in hand() + foot():
        for b in (left, mirrored(left)):
            kept.append(b)
            looks[b["name"]] = dict(HORN if b["name"].endswith("_horn") else SKIN)
    return kept, looks
