#!/usr/bin/env python3
"""Writes the work-and-crafting body clips (docs/animation.md § Lane 2, #2884).

One table of keyframes per verb (`WorkBeat` in Exile Core's `anim/`) writes, for each verb, a clip named
`exile.work.<verb>` (the adapter's name for the moment `exile:work/<verb>`, `compat/punchy/PunchySink.clipName`):

- third person, `assets/punchy_moves/animations/exile/work/<verb>.json`: what townsfolk play when they work
  (`anim/client/WorkPose` reads it), and what a Moves path for players would play (#2893);
- first person, `assets/exile/punchy/animations/work/<verb>.animation.json`, played at the beat by
  `Moves.play("work/<verb>")` (`anim/client/BeatsClient`), the adapter's direct path to `PunchyApi.playClip`;
- `assets/exile/punchy_rules/work.json`: camera kicks on the hard blows;
- `assets/punchy_moves/compat/exile_work.json`: the lane's Moves compat file, valid and empty (Moves can't hear
  `exile:` moments).

Bedrock 1.8.0 keyframes: rotation in degrees (x negative raises an arm forward and up, as in Blockbench), keys in
seconds. Every blow has a wind-up key before it. Only head, body and the four limbs move, by rotation alone, so a clip
fits tall, short and tailed bodies alike (no position offsets that assume a human's proportions; legs barely move,
and a tailed body's hidden legs lose nothing).

Run from the repository root: `python3 tools/anim/work_clips.py` (writes), `--check` (fails if files differ).
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-core/src/main/resources/assets"
THIRD = RES / "punchy_moves/animations/exile/work"
FIRST = RES / "exile/punchy/animations/work"
RULES = RES / "exile/punchy_rules/work.json"
COMPAT = RES / "punchy_moves/compat/exile_work.json"

Z = [0, 0, 0]


def keys(*pairs):
    """(time, [x, y, z]) pairs to a Bedrock channel; every clip starts and ends at rest."""
    out = {"0.0": Z}
    for t, v in pairs:
        out[str(round(float(t), 2))] = v
    return out


def rest_end(length, *pairs):
    return keys(*pairs, (length, Z))


# verb: (seconds, {bone: [(t, [x, y, z]), ...]}) -- a blow is (wind-up key, strike key, rebound key)
CLIPS = {
    "strike": (0.8, {
        "right_arm": [(0.30, [-160, 10, -10]), (0.42, [-40, 0, 0]), (0.55, [-55, 0, 0])],
        "left_arm": [(0.30, [-30, -10, 10]), (0.42, [-40, -15, 10]), (0.60, [-30, -10, 5])],
        "body": [(0.30, [-5, 0, 0]), (0.42, [12, 0, 0]), (0.55, [8, 0, 0])],
        "head": [(0.30, [-5, 0, 0]), (0.42, [12, 0, 0])],
        "right_leg": [(0.42, [-4, 0, 0])], "left_leg": [(0.42, [4, 0, 0])],
    }),
    "tap": (0.5, {
        "right_arm": [(0.12, [-50, 0, 0]), (0.24, [-85, 5, 0]), (0.32, [-45, 0, 0]), (0.40, [-50, 0, 0])],
        "left_arm": [(0.10, [-45, -15, 5]), (0.40, [-45, -15, 5])],
        "body": [(0.24, [6, 0, 0]), (0.32, [10, 0, 0])],
        "head": [(0.20, [12, 0, 0])],
    }),
    "saw": (0.9, {
        "right_arm": [(0.15, [-45, 0, 0]), (0.40, [-80, 0, 0]), (0.65, [-45, 0, 0]), (0.80, [-70, 0, 0])],
        "left_arm": [(0.15, [-40, -20, 10]), (0.80, [-40, -20, 10])],
        "body": [(0.15, [8, 0, 0]), (0.40, [14, 5, 0]), (0.65, [8, 0, 0]), (0.80, [12, 3, 0])],
        "head": [(0.20, [10, 0, 0])],
    }),
    "crank": (1.0, {
        "right_arm": [(0.15, [-60, 0, -10]), (0.40, [-88, 0, 0]), (0.65, [-60, 0, 12]), (0.85, [-40, 0, 0])],
        "left_arm": [(0.20, [-20, 0, 8]), (0.80, [-20, 0, 8])],
        "body": [(0.40, [4, -5, 0]), (0.65, [8, 5, 0])],
    }),
    "pump": (0.8, {
        "right_arm": [(0.20, [-55, 0, -22]), (0.45, [-62, 0, 10]), (0.60, [-58, 0, 5])],
        "left_arm": [(0.20, [-55, 0, 22]), (0.45, [-62, 0, -10]), (0.60, [-58, 0, -5])],
        "body": [(0.20, [-3, 0, 0]), (0.45, [10, 0, 0])],
        "head": [(0.45, [6, 0, 0])],
    }),
    "stir": (1.0, {
        "right_arm": [(0.20, [-55, -15, 0]), (0.45, [-62, 0, -10]), (0.70, [-55, 15, 0]), (0.90, [-50, 0, 8])],
        "left_arm": [(0.20, [-30, -10, 5]), (0.90, [-30, -10, 5])],
        "body": [(0.20, [8, -4, 0]), (0.45, [10, 0, 0]), (0.70, [8, 4, 0])],
        "head": [(0.30, [14, 0, 0])],
    }),
    "knead": (0.8, {
        "right_arm": [(0.20, [-60, 0, 5]), (0.40, [-35, 0, 5]), (0.60, [-50, 0, 5])],
        "left_arm": [(0.20, [-60, 0, -5]), (0.40, [-35, 0, -5]), (0.60, [-50, 0, -5])],
        "body": [(0.20, [5, 0, 0]), (0.40, [18, 0, 0]), (0.60, [10, 0, 0])],
        "head": [(0.40, [15, 0, 0])],
    }),
    "grind": (0.9, {
        "right_arm": [(0.20, [-45, -10, 0]), (0.45, [-52, 0, -8]), (0.70, [-45, 10, 0])],
        "left_arm": [(0.20, [-40, -20, 8]), (0.75, [-40, -20, 8])],
        "body": [(0.20, [8, 0, 0]), (0.70, [8, 0, 0])],
        "head": [(0.30, [16, 0, 0])],
    }),
    "cut": (0.6, {
        "right_arm": [(0.20, [-72, 12, 0]), (0.34, [-35, -10, 0]), (0.45, [-40, -8, 0])],
        "left_arm": [(0.15, [-40, -15, 8]), (0.45, [-40, -15, 8])],
        "body": [(0.20, [4, 0, 0]), (0.34, [10, 0, 0])],
        "head": [(0.25, [14, 0, 0])],
    }),
    "pour": (1.0, {
        "right_arm": [(0.25, [-66, 0, 0]), (0.55, [-72, 0, 26]), (0.80, [-66, 0, 5])],
        "left_arm": [(0.25, [-52, -12, 6]), (0.80, [-52, -12, 6])],
        "body": [(0.55, [8, 0, 0])],
        "head": [(0.40, [12, 0, 0])],
    }),
    "quench": (1.0, {
        "right_arm": [(0.25, [-72, 0, -5]), (0.45, [-25, 0, 0]), (0.85, [-28, 0, 0])],
        "left_arm": [(0.25, [-66, 0, 5]), (0.45, [-25, 0, 0]), (0.85, [-28, 0, 0])],
        "body": [(0.25, [2, 0, 0]), (0.45, [18, 0, 0]), (0.85, [16, 0, 0])],
        "head": [(0.45, [20, 0, 0])],
    }),
    "file": (0.7, {
        "right_arm": [(0.15, [-45, 0, 0]), (0.45, [-72, 0, 0]), (0.55, [-68, 0, 0])],
        "left_arm": [(0.15, [-55, -10, 5]), (0.45, [-62, -10, 5])],
        "body": [(0.15, [6, 0, 0]), (0.45, [14, 0, 0])],
        "head": [(0.30, [14, 0, 0])],
    }),
    "pull": (0.9, {
        "right_arm": [(0.20, [-62, 0, 0]), (0.50, [-22, 0, 0]), (0.70, [-30, 0, 0])],
        "left_arm": [(0.20, [-62, 0, 0]), (0.50, [-22, 0, 0]), (0.70, [-30, 0, 0])],
        "body": [(0.20, [10, 0, 0]), (0.50, [-12, 0, 0]), (0.70, [-6, 0, 0])],
        "right_leg": [(0.50, [-6, 0, 0])], "left_leg": [(0.50, [8, 0, 0])],
    }),
    "light": (0.9, {
        "right_arm": [(0.25, [-65, 0, 0]), (0.38, [-30, 0, 10]), (0.55, [-40, 0, 5])],
        "left_arm": [(0.25, [-45, -10, 5]), (0.60, [-45, -10, 5])],
        "body": [(0.25, [20, 0, 0]), (0.60, [20, 0, 0])],
        "head": [(0.25, [12, 0, 0]), (0.60, [12, 0, 0])],
    }),
    "rock": (1.0, {
        "right_arm": [(0.25, [-45, 10, 0]), (0.50, [-50, -10, 0]), (0.75, [-45, 10, 0])],
        "left_arm": [(0.25, [-45, 10, 0]), (0.50, [-50, -10, 0]), (0.75, [-45, 10, 0])],
        "body": [(0.25, [10, 0, 6]), (0.50, [12, 0, -6]), (0.75, [10, 0, 6])],
    }),
    "bind": (1.0, {
        "right_arm": [(0.20, [-50, -20, 0]), (0.45, [-55, 25, 0]), (0.70, [-50, -20, 0])],
        "left_arm": [(0.20, [-50, 15, 0]), (0.70, [-50, 15, 0])],
        "body": [(0.30, [8, 0, 0])],
        "head": [(0.30, [16, 0, 0])],
    }),
    "inscribe": (0.8, {
        "right_arm": [(0.20, [-50, 0, -4]), (0.35, [-48, 6, 4]), (0.50, [-52, -6, -4]), (0.65, [-50, 0, 0])],
        "left_arm": [(0.20, [-35, -10, 5]), (0.65, [-35, -10, 5])],
        "body": [(0.20, [8, 0, 0])],
        "head": [(0.20, [16, 0, 0])],
    }),
    "weave": (0.9, {
        "right_arm": [(0.20, [-50, 0, -35]), (0.40, [-55, 0, 25]), (0.65, [-50, 0, 0])],
        "left_arm": [(0.40, [-50, 0, 0]), (0.60, [-22, 0, 0])],
        "body": [(0.40, [4, -6, 0]), (0.60, [8, 0, 0])],
    }),
    "lay": (0.5, {
        "right_arm": [(0.20, [-52, 0, 0]), (0.30, [-48, 0, 0])],
        "body": [(0.20, [10, 0, 0])],
        "head": [(0.20, [12, 0, 0])],
    }),
    "take": (0.5, {
        "right_arm": [(0.18, [-55, 0, 0]), (0.34, [-32, 0, 0])],
        "body": [(0.18, [10, 0, 0]), (0.34, [2, 0, 0])],
    }),
    "plate": (0.8, {
        "right_arm": [(0.30, [-82, 0, 0]), (0.60, [-80, 0, 0])],
        "body": [(0.30, [6, 0, 0]), (0.60, [6, 0, 0])],
        "head": [(0.30, [10, 10, 0]), (0.60, [10, 10, 0])],
    }),
    "till": (0.8, {
        "right_arm": [(0.30, [-135, 0, 0]), (0.42, [-40, 0, 0]), (0.55, [-50, 0, 0])],
        "left_arm": [(0.30, [-125, 0, 0]), (0.42, [-38, 0, 0]), (0.55, [-48, 0, 0])],
        "body": [(0.30, [-4, 0, 0]), (0.42, [16, 0, 0])],
        "head": [(0.42, [14, 0, 0])],
    }),
    "sow": (0.9, {
        "right_arm": [(0.20, [-40, 30, 0]), (0.50, [-62, -30, 0]), (0.65, [-55, -25, 0])],
        "body": [(0.20, [4, 8, 0]), (0.50, [8, -8, 0])],
        "head": [(0.30, [12, 0, 0])],
    }),
    "milk": (1.0, {
        "right_arm": [(0.20, [-50, 0, 0]), (0.40, [-68, 0, 0]), (0.60, [-50, 0, 0]), (0.80, [-62, 0, 0])],
        "left_arm": [(0.20, [-68, 0, 0]), (0.40, [-50, 0, 0]), (0.60, [-68, 0, 0]), (0.80, [-52, 0, 0])],
        "body": [(0.20, [22, 0, 0]), (0.85, [22, 0, 0])],
        "head": [(0.20, [8, 0, 0])],
    }),
    "shear": (0.8, {
        "right_arm": [(0.20, [-50, -10, 0]), (0.32, [-55, 8, 0]), (0.44, [-50, -10, 0]), (0.56, [-55, 8, 0])],
        "left_arm": [(0.20, [-40, -20, 10]), (0.60, [-40, -20, 10])],
        "body": [(0.20, [10, 0, 0])],
        "head": [(0.20, [10, 0, 0])],
    }),
    "brush": (0.8, {
        "right_arm": [(0.20, [-45, -10, 0]), (0.40, [-65, 15, 0]), (0.60, [-45, -10, 0])],
        "body": [(0.30, [8, 0, 0])],
        "head": [(0.30, [10, 0, 0])],
    }),
    "net": (0.7, {
        "right_arm": [(0.20, [-100, 60, 0]), (0.40, [-60, -50, 0]), (0.52, [-55, -45, 0])],
        "body": [(0.20, [0, 15, 0]), (0.40, [6, -15, 0])],
        "head": [(0.20, [0, 10, 0]), (0.40, [0, -10, 0])],
    }),
    # The grips converge before extending together. Keep the return short enough for a second load.
    "clamp": (0.6, {
        "left_arm": [(0.10, [-58, -26, 16]), (0.20, [-76, -18, 5]), (0.39, [-55, -13, 4]), (0.48, [-48, -5, 13])],
        "right_arm": [(0.10, [-50, 15, -9]), (0.20, [-73, 18, -5]), (0.39, [-54, 13, -4]), (0.48, [-43, 6, -8])],
        "body": [(0.20, [3, 0, 0]), (0.39, [13, 0, 0])],
        "head": [(0.20, [10, 0, 0]), (0.39, [15, 0, 0])],
    }),
    "tip_in": (0.75, {
        "left_arm": [(0.15, [-86, -20, 10]), (0.32, [-95, -32, -48]), (0.43, [-93, -31, -42]), (0.57, [-72, -14, 6])],
        "right_arm": [(0.15, [-60, 16, -8]), (0.43, [-58, 16, -8]), (0.57, [-49, 12, -5])],
        "head": [(0.18, [12, 0, 0]), (0.51, [12, 0, 0])],
    }),
    "examine": (1.2, {
        "right_arm": [(0.30, [-82, -20, 0]), (0.60, [-84, -20, 12]), (0.90, [-82, -20, -8])],
        "body": [(0.30, [2, 0, 0])],
        "head": [(0.30, [8, -15, 0]), (0.90, [8, -15, 0])],
    }),
}

# Punchy!'s first-person arms sit near the camera: the same motion at about half the swing reads as the third-person
# one does from afar; the hard blows nudge the camera through the rule file (KICKS).
FIRST_SCALE = 0.5


def third(verb: str) -> dict:
    length, bones = CLIPS[verb]
    return {"format_version": "1.8.0", "animations": {f"exile.work.{verb}": {
        "animation_length": length,
        "bones": {b: {"rotation": rest_end(length, *ks)} for b, ks in bones.items()},
    }}}


def first(verb: str) -> dict:
    length, bones = CLIPS[verb]
    fp = {}
    for b in ("right_arm", "left_arm"):
        if b in bones:
            fp[b] = {"rotation": rest_end(length, *[(t, [round(c * FIRST_SCALE, 1) for c in v]) for t, v in bones[b]])}
    return {"format_version": "1.8.0", "animations": {f"exile.work.{verb}": {
        "animation_length": length,
        "bones": fp,
        "timeline": {"0.0": "use_keyframes_v2;anim_speed_1;"},
    }}}


# blows that land hard enough to nudge your view: (pitch, return seconds)
KICKS = {"strike": (1.2, 0.2), "till": (1.0, 0.2), "quench": (0.8, 0.3), "tap": (0.4, 0.12), "pull": (-0.6, 0.25)}


def rules() -> dict:
    """First-person rules: rules can't bind clips (docs/animation.md), so this file only kicks the camera."""
    return {"rules": [{"id": "exile:work/kicks", "camera_kicks": [
        {"on": f"exile:work/{v}", "pitch": p, "yaw": 0, "return_seconds": r} for v, (p, r) in KICKS.items()
    ]}]}


def compat() -> dict:
    # Moves can't hear exile: moments (docs/animation.md, "Who sees what"); the work clips reach bodies through
    # Exile Core's own pose (anim/client/WorkPose) instead. This file stays as the lane's own, valid and empty.
    return {"format_version": 2}


def files() -> dict[Path, dict]:
    out = {}
    for v in CLIPS:
        out[THIRD / f"{v}.json"] = third(v)
        out[FIRST / f"{v}.animation.json"] = first(v)
    out[RULES] = rules()
    out[COMPAT] = compat()
    return out


def main() -> int:
    check = "--check" in sys.argv
    bad = 0
    for path, data in files().items():
        text = re.sub(r"\[\s+(-?[\d.]+),\s+(-?[\d.]+),\s+(-?[\d.]+)\s+\]", r"[\1, \2, \3]",
                      json.dumps(data, indent=2)) + "\n"   # keys on one line each
        if check:
            if not path.exists() or path.read_text() != text:
                print(f"differs: {path.relative_to(ROOT)}")
                bad += 1
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text)
    if not check:
        print(f"wrote {len(CLIPS)} verbs: {2 * len(CLIPS)} clips, rules and compat")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
