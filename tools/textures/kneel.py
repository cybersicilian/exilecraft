#!/usr/bin/env python3
"""A biped boss on its knees: the ``kneel``, ``drag`` and ``kneel_strike`` clips its broken legs leave it (#2093).

    python3 tools/textures/kneel.py [MODEL ...]

Ian (2026-12-04, #2093): a biped boss's legs break, and it kneels and drags itself, slower and lower, its blows from the
ground. Each biped's shins are breakable zones (``bosses.CRACKS``, its Java ``BossParts.Spec``); losing either brings it
to its knees (``boss/parts/Kneel.java``, ``Limbs.Builder.kneels``). Three clips draw it:

- ``kneel`` and ``drag`` are loops on a late controller of their own (``Kneel.controller``), after the moves: they key
  only the thighs, shins and feet, and are grounded on the legs (``"ground"``, which keys the root's height), so
  whatever move plays above them, the boss makes it from its knees. Every spring, hang and steadied bone the
  choreography has leaves them out (``except``), so a ladle still swings and a head still floats under them.
- ``kneel_strike`` is a move on the action controller like any other: arms up, then down into the floor before its
  knees at ``LANDS`` seconds (``Kneel.TELL`` ticks), held while it is open, then back. It keys only the upper body.

``apply(choreo, model)`` adds the three and the exceptions to a choreography: ``foundry_keeper_rig.py`` and
``vohr_ym_terat_rig.py`` call it as they write theirs, and run with a model this script edits that model's choreography
in place (the Slag Regent's, which has no rig script). Safe to run again. ``bosses.py --only MODEL`` then bakes them.
"""
from __future__ import annotations

import json
import os
import sys
from dataclasses import dataclass

HERE = os.path.dirname(os.path.abspath(__file__))
DRAFTS = os.path.join(HERE, "boss_drafts")

KNEEL, DRAG, STRIKE = "kneel", "drag", "kneel_strike"
LOOPS = (KNEEL, DRAG)
STRIKE_LENGTH, LANDS = 2.0, 1.0  # Kneel.TELL is 20 ticks
DRAG_LENGTH = 1.6  # one shuffle of each knee


@dataclass(frozen=True)
class Biped:
    """A biped's legs (thigh, shin, foot or None, left then right) and its strike: the pose it raises its arms to and
    the pose it lands in, each as rotations by bone (GeckoLib's degrees: -X swings a hanging arm forward and up)."""
    thighs: tuple[str, str]
    shins: tuple[str, str]
    feet: tuple[str | None, str | None]
    raised: dict
    struck: dict


def _both(left: str, right: str, rot: list) -> dict:
    """The same turn on a left and a right bone, mirrored across the body (y and z flip)."""
    return {left: rot, right: [rot[0], -rot[1], -rot[2]]}


BIPEDS: dict[str, Biped] = {
    # Both fists, maul and ladle, come down into the floor before its knees.
    "slag_regent": Biped(
        ("left_leg", "right_leg"), ("left_shin", "right_shin"), ("left_foot", "right_foot"),
        raised={**_both("left_arm", "right_arm", [-165, 0, -10]), **_both("left_forearm", "right_forearm", [-22, 0, 0]),
                "torso": [-12, 0, 0], "head": [-10, 0, 0]},
        struck={**_both("left_arm", "right_arm", [-58, 0, -6]), **_both("left_forearm", "right_forearm", [-12, 0, 0]),
                "torso": [30, 0, 0], "head": [12, 0, 0]}),
    # The tongs and the torch arm hammer down together, the crucible held level over them.
    "foundry_keeper": Biped(
        ("left_leg", "right_leg"), ("left_shin", "right_shin"), ("left_boot", "right_boot"),
        raised={**_both("left_arm", "right_arm", [-160, 0, -12]), **_both("left_forearm", "right_forearm", [-25, 0, 0]),
                "torso": [-10, 0, 0], "head": [-8, 0, 0]},
        struck={**_both("left_arm", "right_arm", [-52, 0, -8]), **_both("left_forearm", "right_forearm", [-15, 0, 0]),
                "torso": [26, 0, 0], "head": [10, 0, 0]}),
    # The scythe goes up over her head in her right hand and chops down before her knees; the left hand reaches after.
    "vohr_ym_terat": Biped(
        ("left_leg", "right_leg"), ("left_shin", "right_shin"), ("left_foot", "right_foot"),
        raised={"right_arm": [-172, 0, 8], "right_forearm": [-12, 0, 0], "left_arm": [-120, 0, -22],
                "left_forearm": [-20, 0, 0], "chest": [-12, 0, 0]},
        struck={"right_arm": [-72, 0, 4], "right_forearm": [-28, 0, 0], "left_arm": [-40, 0, -10],
                "left_forearm": [-10, 0, 0], "chest": [26, 0, 0]}),
}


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


def ground(b: Biped) -> dict:
    return {"on": list(b.thighs)}


def kneel(b: Biped) -> dict:
    """Down on both knees, rocking a little as it breathes."""
    rest, breath = legs(b, -6, -6), legs(b, -9, -8)
    return {"length": 4.0, "loop": True, "ground": ground(b), "keys": [
        {"t": 0.0, "pose": rest}, {"t": 2.0, "ease": "in_out", "pose": breath}, {"t": 4.0, "ease": "in_out", "pose": rest}]}


def drag(b: Biped) -> dict:
    """It hauls itself along on its knees: one knee shoved forward, then the other."""
    a, mid, c = legs(b, -18, 2), legs(b, -8, -8), legs(b, 2, -18)
    return {"length": DRAG_LENGTH, "loop": True, "ground": ground(b), "keys": [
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


def apply(choreo: dict, model: str) -> dict:
    """The choreography with the biped's three clips, and its springs, hangs and steadied bones out of the loops."""
    b = BIPEDS[model]
    choreo.setdefault("clips", {}).update({KNEEL: kneel(b), DRAG: drag(b), STRIKE: strike(b)})
    for kind in ("springs", "hangs", "steady"):
        for spec in choreo.get(kind, {}).values():
            if spec.get("only"):
                continue  # already plays in named clips only
            spec["except"] = list(spec.get("except", [])) + [c for c in LOOPS if c not in spec.get("except", [])]
    return choreo


def main(models: list[str]) -> int:
    for model in models or ["slag_regent"]:
        path = os.path.join(DRAFTS, model + ".choreo.json")
        with open(path) as f:
            choreo = json.load(f)
        with open(path, "w") as f:
            f.write(json.dumps(apply(choreo, model), indent=1) + "\n")
        print(f"wrote {KNEEL}, {DRAG} and {STRIKE} into {os.path.relpath(path)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
