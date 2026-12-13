#!/usr/bin/env python3
"""A biped boss down on a knee: the clips and strides its broken legs leave it (#2093; Ian, 2026-12-07: "damaging boss
parts and removing them really should affect how it moves").

    python3 tools/textures/kneel.py [MODEL ...]

Each biped's shins are breakable zones (``bosses.CRACKS``, its Java ``BossParts.Spec``). Losing one brings it down on
that knee (``Limbs.Stance.KNEEL``, ``boss/parts/Kneel.java``); a biped that falls (``gait.py``) topples and crawls once it
has lost both (Vohr hauls herself by her scythe's hook, ``hook_haul.py``), and one that doesn't (the Escapement, the
Archon) goes down on both knees. The clips, named by the knee that is down:

- ``kneel_<side>`` and ``hobble_<side>`` are loops on the legs' own late controller (``Kneel.controller``): the stump's
  knee on the floor, the good foot planted before it, knee up. The hobble pushes off that foot: it stays where it was
  planted while the body comes forward over it (the clip slides it back at the speed the Java moves the body, the gait
  file's ``hobble.<side>.travel``), then lifts and steps through, the stump's knee dragging. They are grounded on the
  stump's knee and the good foot (``"ground"``, which keys the root's height).
- ``brace_<side>`` and ``crutch_<side>`` are loops on the base controller, in place of the idle and walk: the arm on the
  lost side planted on the floor as a crutch (a fist, the maul's head, the scythe's butt) and the other carried clear of
  the floor. The crutch is planted through each push and slides back with the foot, then swings forward. Arms are solved
  against the floor (``gait.Solver``), so a maul held at the hip no longer sinks into it once the body is down.
- ``kneel`` and ``drag`` (both knees) and ``kneel_strike`` (arms up, then down into the floor before its knees at
  ``LANDS``, ``Kneel.TELL`` ticks) as before.

``apply(choreo, model)`` adds them and writes the model's gait file (``gait.write``), with the fall and crawl when it
falls (``gait.apply``): ``foundry_keeper_rig.py`` and ``vohr_ym_terat_rig.py`` call it as they write their
choreographies, and run with a model this script edits that model's choreography in place (the Slag Regent's, which has
no rig script). Safe to run again. ``bosses.py --only MODEL`` then bakes them.
"""
from __future__ import annotations

import json
import math
import os
import sys
from dataclasses import dataclass

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import gait  # noqa: E402
from geo_rig import two_bone  # noqa: E402

DRAFTS = os.path.join(HERE, "boss_drafts")

KNEEL, DRAG, STRIKE = "kneel", "drag", "kneel_strike"
SIDES = ("left", "right")
STRIKE_LENGTH, LANDS = 2.0, 1.0  # Kneel.TELL is 20 ticks
DRAG_LENGTH = 1.6  # one shuffle of each knee
PUSH = 0.55  # the share of a hobble the good foot is planted and pushing
STEP_LIFT = 5.0  # px the good foot clears the floor as it steps through


@dataclass(frozen=True)
class Biped:
    """A biped's legs (thigh, shin, foot or None, left then right), its arms (``gait.Arm``, left then right), its
    strike (the pose it raises its arms to and lands in, GeckoLib degrees: -X swings a hanging arm forward and up) and
    how fast it hobbles (blocks a second)."""
    thighs: tuple[str, str]
    shins: tuple[str, str]
    feet: tuple[str | None, str | None]
    arms: tuple[gait.Arm, gait.Arm]
    raised: dict
    struck: dict
    speed: float


def _both(left: str, right: str, rot: list) -> dict:
    """The same turn on a left and a right bone, mirrored across the body (y and z flip)."""
    return {left: rot, right: [rot[0], -rot[1], -rot[2]]}


_REGENT, _KEEPER = gait.FALLERS["slag_regent"], gait.FALLERS["foundry_keeper"]
BIPEDS: dict[str, Biped] = {
    # Both fists, maul and ladle, come down into the floor before its knees.
    "slag_regent": Biped(
        ("left_leg", "right_leg"), ("left_shin", "right_shin"), ("left_foot", "right_foot"), (_REGENT.left, _REGENT.right),
        raised={**_both("left_arm", "right_arm", [-165, 0, -10]), **_both("left_forearm", "right_forearm", [-22, 0, 0]),
                "torso": [-12, 0, 0], "head": [-10, 0, 0]},
        struck={**_both("left_arm", "right_arm", [-58, 0, -6]), **_both("left_forearm", "right_forearm", [-12, 0, 0]),
                "torso": [30, 0, 0], "head": [12, 0, 0]}, speed=1.2),
    # The tongs and the torch arm hammer down together, the crucible held level over them.
    "foundry_keeper": Biped(
        ("left_leg", "right_leg"), ("left_shin", "right_shin"), ("left_boot", "right_boot"), (_KEEPER.left, _KEEPER.right),
        raised={**_both("left_arm", "right_arm", [-160, 0, -12]), **_both("left_forearm", "right_forearm", [-25, 0, 0]),
                "torso": [-10, 0, 0], "head": [-8, 0, 0]},
        struck={**_both("left_arm", "right_arm", [-52, 0, -8]), **_both("left_forearm", "right_forearm", [-15, 0, 0]),
                "torso": [26, 0, 0], "head": [10, 0, 0]}, speed=1.4),
    # The scythe goes up over her head in her right hand and chops down before her knees; the left hand reaches after.
    # Down on a knee she leans on the scythe's butt, or on her left hand.
    "vohr_ym_terat": Biped(
        ("left_leg", "right_leg"), ("left_shin", "right_shin"), ("left_foot", "right_foot"),
        (gait.Arm("left_arm", "left_forearm", "left_hand", -8.0), gait.Arm("right_arm", "right_forearm", "right_hand", 8.0)),
        raised={"right_arm": [-172, 0, 8], "right_forearm": [-12, 0, 0], "left_arm": [-120, 0, -22],
                "left_forearm": [-20, 0, 0], "chest": [-12, 0, 0]},
        struck={"right_arm": [-72, 0, 4], "right_forearm": [-28, 0, 0], "left_arm": [-40, 0, -10],
                "left_forearm": [-10, 0, 0], "chest": [26, 0, 0]}, speed=1.6),
    # The Escapement (#3103): both anchor arms go up over the hood and come down into the floor before its knees, a
    # pallet strike from the ground; down on a knee it crutches on the anchor of the lost side.
    "escapement": Biped(
        ("left_thigh", "right_thigh"), ("left_shin", "right_shin"), ("left_foot", "right_foot"),
        (gait.Arm("left_upper_arm", "left_forearm", "left_anchor", -8.0),
         gait.Arm("right_upper_arm", "right_forearm", "right_anchor", 8.0)),
        raised={**_both("left_upper_arm", "right_upper_arm", [-168, 0, -8]), **_both("left_forearm", "right_forearm", [-18, 0, 0]),
                "trunk": [-10, 0, 0], "hood": [-6, 0, 0]},
        struck={**_both("left_upper_arm", "right_upper_arm", [-62, 0, -6]), **_both("left_forearm", "right_forearm", [-10, 0, 0]),
                "trunk": [24, 0, 0], "hood": [10, 0, 0]}, speed=1.0),
    # The Archon (#3112): the Long Fork lifted upright to his head in the right fist (archon_clips.py keeps it upright)
    # and its pommel driven into the floor before his knees, his left hand raised to the pods and brought down with it;
    # down on a knee he crutches on the fork's pommel (right) or his left fist. The fork arm rolls outward (+6, his
    # ARM_OUT), clear of the right thigh, as in every other clip of his (#3151).
    "archon": Biped(
        ("left_leg", "right_leg"), ("left_shin", "right_shin"), ("left_boot", "right_boot"),
        (gait.Arm("left_arm", "left_forearm", "left_hand", -8.0), gait.Arm("right_arm", "right_forearm", "fork_pommel", 8.0)),
        raised={"right_arm": [-110, 0, 6], "right_forearm": [-40, 0, 0], "left_arm": [-120, 0, 15],
                "left_forearm": [-20, 0, 0], "body": [-8, 0, 0], "head": [-6, 0, 0]},
        struck={"right_arm": [-30, 0, 6], "right_forearm": [-10, 0, 0], "left_arm": [-40, 0, 10],
                "left_forearm": [-10, 0, 0], "body": [18, 0, 0], "head": [8, 0, 0]}, speed=1.0),
}


def clip_names(model: str) -> list[str]:
    """Every clip this script (and gait.py, for a biped that falls) writes for ``model``."""
    out = [KNEEL, DRAG, STRIKE] + [f"{c}_{s}" for c in ("kneel", "hobble", "brace", "crutch") for s in SIDES]
    return out + (list(gait.CLIPS) if model in gait.FALLERS else [])


def planted(model: str) -> set[str]:
    """The bones ``model``'s wounded gaits solve onto the floor: its feet (a shin, with no foot), its hands, and the
    bones of its hook that bite (Vohr's blade), for the self-collision pass to pin (``geo_unclip`` ``pins``, #2961)."""
    b = BIPEDS[model]
    out = {foot or shin for foot, shin in zip(b.feet, b.shins)} | {arm.hand for arm in b.arms}
    fall = gait.FALLERS.get(model)
    if fall is not None:
        out |= {fall.left.hand, fall.right.hand} | set(fall.hook.bite if fall.hook else ())
    return out


# -- both knees (a biped that doesn't fall, both legs lost) ----------------------------------------------------------

def legs(b: Biped, left_thigh: float, right_thigh: float) -> dict:
    """Both knees down: each thigh near upright (``-`` brings the knee forward), its shin folded back flat along the
    floor behind it, and its foot pointed back, so the knee bears the weight."""
    out: dict = {}
    for thigh, shin, foot, turn in zip(b.thighs, b.shins, b.feet, (left_thigh, right_thigh)):
        out[thigh] = [turn, 0, 0]
        out[shin] = [86 - turn, 0, 0]  # the shin stays along the floor as the thigh rocks
        if foot:
            out[foot] = [70, 0, 0]
    return out


def kneel(b: Biped) -> dict:
    """Down on both knees, rocking a little as it breathes."""
    rest, breath = legs(b, -6, -6), legs(b, -9, -8)
    return {"length": 4.0, "loop": True, "ground": {"on": list(b.thighs)}, "keys": [
        {"t": 0.0, "pose": rest}, {"t": 2.0, "ease": "in_out", "pose": breath}, {"t": 4.0, "ease": "in_out", "pose": rest}]}


def drag(b: Biped) -> dict:
    """It hauls itself along on both knees: one knee shoved forward, then the other."""
    a, mid, c = legs(b, -18, 2), legs(b, -8, -8), legs(b, 2, -18)
    return {"length": DRAG_LENGTH, "loop": True, "ground": {"on": list(b.thighs)}, "keys": [
        {"t": 0.0, "pose": a}, {"t": 0.4, "ease": "in_out", "pose": mid}, {"t": 0.8, "ease": "in_out", "pose": c},
        {"t": 1.2, "ease": "in_out", "pose": mid}, {"t": DRAG_LENGTH, "ease": "in_out", "pose": a}]}


def strike(b: Biped) -> dict:
    """Arms up (0.6 s), a held beat, down into the floor at ``LANDS``, held while it is open, then back."""
    return {"length": STRIKE_LENGTH, "loop": False, "marks": {"ring": [LANDS, 2.0]}, "keys": [
        {"t": 0.0, "pose": {}},
        {"t": 0.6, "ease": "out_cubic", "pose": b.raised},
        {"t": 0.85, "ease": "in_out", "pose": b.raised},
        {"t": LANDS, "ease": "in_cubic", "pose": b.struck},
        {"t": 1.45, "ease": "linear", "pose": b.struck},
        {"t": STRIKE_LENGTH, "ease": "in_out", "pose": {}}]}


# -- one knee --------------------------------------------------------------------------------------------------------

class Lowered:
    """The body lowered onto its stump's knee, as the grounded legs' clip lowers its root: ``gait.Solver`` places the
    arms through this as it does through a fallen body's turn."""

    def __init__(self, drop: float):
        self.drop = drop

    def place(self, pts: np.ndarray, phi: float) -> np.ndarray:
        return pts - np.array([0.0, self.drop, 0.0])


class Leg:
    """A leg's joints read off the model: hip, knee and ankle heights (pivots), and the sole under the ankle."""

    def __init__(self, m: gait.Model, thigh: str, shin: str, foot: str | None):
        self.thigh, self.shin, self.foot = thigh, shin, foot
        self.hip = m.bones[thigh]["pivot"][1]
        self.knee = m.bones[shin]["pivot"][1]
        self.ankle = m.bones[foot]["pivot"][1] if foot else 0.0
        self.sole = float(m.points(m.pose({}), m.under(foot or shin))[:, 1].min())
        self.l1, self.l2 = self.hip - self.knee, self.knee - self.ankle

    def planted(self, z: float, floor: float) -> dict:
        """The thigh, shin and foot turns that put the sole flat on the floor (``floor``, model y) at ``z`` (forward is
        -z), the knee forward of the hip-to-ankle line."""
        a1, a2 = two_bone(self.l1, self.l2, -z, floor + (self.ankle - self.sole) - self.hip, 1)
        out = {self.thigh: [-(90.0 + a1), 0.0, 0.0], self.shin: [-(a2 - a1), 0.0, 0.0]}
        if self.foot:
            out[self.foot] = [90.0 + a2, 0.0, 0.0]  # the sole kept level
        return out


def one_knee(m: gait.Model, b: Biped, down: int, swing: float) -> tuple[dict, float]:
    """The stump's thigh (leg ``down``) near upright, ``swing`` degrees forward, and how far the body drops for its
    knee to rest on the floor (model pixels)."""
    pose = {b.thighs[down]: [-swing, 0.0, 0.0], b.shins[down]: [86.0 + swing, 0.0, 0.0]}
    names = m.under(b.thighs[down]) - m.under(b.shins[down])  # the shin is broken off: only the thigh's knee bears
    return pose, float(m.points(m.pose(pose), names)[:, 1].min())


def hobble_cycle(m: gait.Model, b: Biped, down: int):
    """The hobble down on knee ``down``: its legs' keys, the arms' (crutch on the lost side), the still pose, its length
    in ticks and the travel a tick (blocks)."""
    good = Leg(m, b.thighs[1 - down], b.shins[1 - down], b.feet[1 - down])
    _, drop = one_knee(m, b, down, 10.0)
    floor = drop  # model y the floor is at, the body lowered by ``drop``
    gap = good.hip - (floor + good.ankle - good.sole)
    reach = math.sqrt(max(1.0, (0.92 * (good.l1 + good.l2)) ** 2 - gap * gap))
    front, back = -0.85 * reach, 0.6 * reach
    stride = back - front
    ticks = max(16, 2 * round(stride / 16.0 / b.speed * 20 / 2))
    solver = gait.Solver(m, Lowered(drop))
    crutch, carried = b.arms[down], b.arms[1 - down]
    lo, hi = solver.span({}, crutch, 0.0)
    mid = (lo + hi) / 2
    c_front, c_back = mid - stride / 2, mid + stride / 2
    held = carry(carried)
    legs_keys, arm_keys, travel = [], [], []

    def crutch_at(u: float) -> tuple[float, float]:
        if u < PUSH:
            return c_front + stride * gait.smooth(u / PUSH), 0.0
        w = (u - PUSH) / (1.0 - PUSH)
        return c_back - stride * gait.smooth(w), gait.LIFT_HAND * math.sin(math.pi * w)

    last = None
    for tick in range(0, ticks, 2):  # once round first, so the loop starts on the arm's bend it ends on (no seam)
        last = solver.solve({}, crutch, 0.0, *crutch_at(tick / ticks), near=last)
    for tick in range(0, ticks + 1, 2):
        u = (tick / ticks) % 1.0 if tick < ticks else 0.0
        if u < PUSH:  # planted: the foot and the crutch slide back as the body comes forward over them
            w = gait.smooth(u / PUSH)
            z, lift, cz, cy = front + stride * w, 0.0, c_front + stride * w, 0.0
        else:  # the foot steps through and the crutch swings forward
            w = (u - PUSH) / (1.0 - PUSH)
            z = back - stride * gait.smooth(w)
            lift = STEP_LIFT * math.sin(math.pi * w)
            cz, cy = c_back - stride * gait.smooth(w), gait.LIFT_HAND * math.sin(math.pi * w)
        knee_pose, _ = one_knee(m, b, down, 10.0 + 8.0 * math.cos(2 * math.pi * u))  # the stump's knee shuffles
        legs_keys.append({"t": round(tick * gait.TICK, 3), "pose": {**knee_pose, **good.planted(z, floor + lift)}})
        last = solver.solve({}, crutch, 0.0, cz, cy, near=last)
        swing = 6.0 * math.sin(2 * math.pi * u)
        arm_keys.append({"t": round(tick * gait.TICK, 3), "pose": {
            **gait._arm_pose(crutch, last), carried.upper: [held[carried.upper][0] + swing, 0.0, carried.splay],
            carried.fore: held[carried.fore]}})
    for tick in range(ticks):
        u0, u1 = tick / ticks, (tick + 1) / ticks
        if u0 < PUSH:
            travel.append(round(stride * (gait.smooth(min(1.0, u1 / PUSH)) - gait.smooth(u0 / PUSH)) / 16.0, 5))
        else:
            travel.append(0.0)  # the foot in the air: the body waits on its knee
    rest_crutch = solver.solve({}, crutch, 0.0, mid)
    knee_pose, _ = one_knee(m, b, down, 12.0)
    still_legs = {**knee_pose, **good.planted(front * 0.6, floor)}
    still_arms = {**gait._arm_pose(crutch, rest_crutch), **held}
    return unwrapped(legs_keys), unwrapped(arm_keys), still_legs, still_arms, ticks, travel, stride


def unwrapped(keys: list[dict]) -> list[dict]:
    """Each bone's turns moved by whole turns to the reading nearest its key before, so a joint the solver reads past
    180 degrees between two keys doesn't spin the long way round (GeckoLib lerps the numbers; anim_audit.py's flips)."""
    last: dict[str, list[float]] = {}
    for k in keys:
        for bone, turn in k["pose"].items():
            if isinstance(turn, list):
                if bone in last:
                    turn[:] = [r + 360.0 * round((p - r) / 360.0) for r, p in zip(turn, last[bone])]
                last[bone] = turn
    return keys


def carry(arm: gait.Arm) -> dict:
    """An arm carried clear of the floor: the upper arm forward, the forearm raised."""
    return {arm.upper: [-25.0, 0.0, arm.splay], arm.fore: [-55.0, 0.0, 0.0]}


def one_knee_clips(m: gait.Model, b: Biped) -> tuple[dict, dict]:
    clips, strides = {}, {}
    for down, side in enumerate(SIDES):
        legs_keys, arm_keys, still_legs, still_arms, ticks, travel, stride = hobble_cycle(m, b, down)
        bearing = [b.thighs[down], b.feet[1 - down] or b.shins[1 - down]]
        length = round(ticks * gait.TICK, 3)
        clips[f"kneel_{side}"] = {"length": 4.0, "loop": True, "ground": {"on": bearing}, "keys": [
            {"t": 0.0, "pose": still_legs}, {"t": 4.0, "pose": still_legs}]}
        clips[f"hobble_{side}"] = {"length": length, "loop": True, "ground": {"on": bearing}, "keys": legs_keys}
        breath = {**still_arms, b.arms[1 - down].upper: [still_arms[b.arms[1 - down].upper][0] - 4, 0.0,
                                                         b.arms[1 - down].splay]}
        clips[f"brace_{side}"] = {"length": 4.0, "loop": True, "keys": [
            {"t": 0.0, "pose": still_arms}, {"t": 2.0, "ease": "in_out", "pose": breath},
            {"t": 4.0, "ease": "in_out", "pose": still_arms}]}
        clips[f"crutch_{side}"] = {"length": length, "loop": True, "keys": arm_keys}
        strides[side] = {"ticks": ticks, "travel": travel, "stride": round(stride, 2)}
    return clips, strides


def apply(choreo: dict, model: str) -> dict:
    """The choreography with the biped's knee clips (and, if it falls, its fallen ones); writes its gait file."""
    b = BIPEDS[model]
    m = gait.Model(gait.load_geo(model))
    one, strides = one_knee_clips(m, b)
    choreo.setdefault("clips", {}).update({KNEEL: kneel(b), DRAG: drag(b), STRIKE: strike(b), **one})
    data = {"hobble": strides}
    if model in gait.FALLERS:
        data.update(gait.apply(choreo, model))
    gait.leave_out(choreo, [c for c in clip_names(model) if c != STRIKE])
    gait.write(model, data)
    return choreo


def main(models: list[str]) -> int:
    for model in models or ["slag_regent"]:
        path = os.path.join(DRAFTS, model + ".choreo.json")
        with open(path) as f:
            choreo = json.load(f)
        text = json.dumps(apply(choreo, model), indent=1) + "\n"  # worked out first: a stopped run leaves the file whole
        with open(path, "w") as f:
            f.write(text)
        print(f"wrote {model}'s knee clips into {os.path.relpath(path)} and its gait file")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
