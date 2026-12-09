#!/usr/bin/env python3
"""Lane 4 of docs/animation.md (#2886): the moving-and-living clips, their Moves compat, first-person rules and faces.

Writes, under mods/exile-core/src/main/resources/assets/:
  punchy_moves/animations/exile/living/<beat>.json   third-person clips (Bedrock 1.8.0), named exile.living.<beat>
  punchy_moves/compat/exile_living.json              riding, seats, climbing, swimming and the greeting emotes
  punchy_moves/faces/looks/exile_*.json, shapes/      faces for the beats and the species' eyes
  exile/punchy/animations/living/<beat>.animation.json  first-person beats, named exile_living_<beat>
  exile/punchy_rules/living.json                     camera kicks on exile:living/* moments

Moves.play("living/<beat>") plays the first-person clip exile_living_<beat> (lane 1's PunchySink). Moves (third
person) plays its own actions only, so the third-person clips are bound by its riding, seat, climbing and swimming
actions and the emote wheel. Then checks every clip on the four bodies
the look kit makes (docs/characters.md): tall (Jotnar, scale 1.25), short (Pipkin, 0.5), tailed (Kobold) and legless
(Coilkin, Mantlefolk: no legs drawn). Run it after an edit; `--check` only checks.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets"
BONES = {"root", "waist", "head", "body", "right_arm", "left_arm", "right_leg", "left_leg"}
UPPER = BONES - {"right_leg", "left_leg"}


def keys(*frames: tuple[float, float, float, float]) -> dict[str, list[float]]:
    """(time, x, y, z) frames as a Bedrock channel."""
    return {f"{t:g}": [x, y, z] for t, x, y, z in frames}


def arms(*frames: tuple[float, float, float, float], mirror: bool = True) -> dict[str, dict]:
    """The same arm motion on both arms, z (and y) mirrored on the left."""
    right = keys(*frames)
    left = keys(*[(t, x, -y, -z) for t, x, y, z in frames]) if mirror else right
    return {"right_arm": {"rotation": right}, "left_arm": {"rotation": left}}


def clip(length: float, bones: dict, loop: bool = False, face: str | None = None) -> dict:
    c = {"animation_length": length, "bones": bones}
    if loop:
        c["loop"] = True
    if face:
        c["face"] = face
    return c


def rot(bone: str, *frames) -> dict:
    return {bone: {"rotation": keys(*frames)}}


def merge(*parts: dict) -> dict:
    out: dict = {}
    for p in parts:
        out.update(p)
    return out


# Third person. +X swings a hanging arm back and tips the head down; -X raises an arm forward.
THIRD = {
    # vehicles and riding
    "row_rest": clip(1, arms((0, -35, 0, 6))),
    "row": clip(1.2, merge(arms((0, -70, 0, 8), (0.6, -20, 0, 14), (1.2, -70, 0, 8)),
                           rot("body", (0, 10, 0, 0), (0.6, -8, 0, 0), (1.2, 10, 0, 0))), loop=True, face="exile_focus"),
    "cart_bench": clip(1, merge(arms((0, -40, 10, 0)), rot("body", (0, -5, 0, 0)))),
    "cart_bench_jolt": clip(0.8, merge(rot("body", (0, -5, 0, 0), (0.4, -8, 0, 0), (0.8, -5, 0, 0)),
                                       rot("head", (0, 0, 0, 0), (0.4, 2, 0, 0), (0.8, 0, 0, 0))), loop=True),
    "saddle_rest": clip(1, arms((0, -30, 8, 0))),
    "saddle": clip(0.5, merge(arms((0, -30, 8, 0), (0.25, -36, 8, 0), (0.5, -30, 8, 0)),
                              rot("body", (0, 5, 0, 0), (0.25, 0, 0, 0), (0.5, 5, 0, 0))), loop=True),
    "seat": clip(1, merge(arms((0, -15, 0, 4)), rot("head", (0, 5, 0, 0)))),
    "seat_breathe": clip(3, rot("body", (0, 0, 0, 0), (1.5, 1.5, 0, 0), (3, 0, 0, 0)), loop=True),
    # drawn vehicles and loads (Eco's way: a load leans you into it)
    "take_hold": clip(0.4, arms((0, -40, 0, 4), (0.4, -25, 0, 4))),
    "tip_barrow": clip(0.8, merge(arms((0, -25, 0, 4), (0.4, -70, 0, 4), (0.8, -25, 0, 4)),
                                  rot("body", (0, 12, 0, 0), (0.4, 4, 0, 0), (0.8, 12, 0, 0))), face="exile_strain"),
    # carrying a block (Carry On)
    "lift": clip(0.5, merge(arms((0, -90, 0, 6), (0.5, -65, 0, 6)), rot("body", (0, 25, 0, 0), (0.5, -4, 0, 0)))),
    "set_down": clip(0.5, merge(arms((0, -65, 0, 6), (0.3, -90, 0, 6), (0.5, 0, 0, 0)),
                                rot("body", (0, -4, 0, 0), (0.3, 25, 0, 0), (0.5, 0, 0, 0)))),
    # climbing, ropes, water
    "climbing": clip(1, merge(rot("right_arm", (0, -150, 0, 0), (0.5, -110, 0, 0), (1, -150, 0, 0)),
                              rot("left_arm", (0, -110, 0, 0), (0.5, -150, 0, 0), (1, -110, 0, 0)),
                              rot("right_leg", (0, -20, 0, 0), (0.5, 10, 0, 0), (1, -20, 0, 0)),
                              rot("left_leg", (0, 10, 0, 0), (0.5, -20, 0, 0), (1, 10, 0, 0))), loop=True, face="exile_focus"),
    "rope_grab": clip(0.4, arms((0, -170, 0, 0), (0.4, -150, 0, 0))),
    "swim_surface": clip(1.2, arms((0, -160, 0, 10), (0.6, -90, 0, 45), (1.2, -160, 0, 10)), loop=True),
    "swim_under": clip(1.4, arms((0, -170, 0, 8), (0.7, -20, 0, 30), (1.4, -170, 0, 8)), loop=True),
    "treading": clip(1, arms((0, -40, 0, 25), (0.5, -40, 0, 45), (1, -40, 0, 25)), loop=True),
    "splash_in": clip(0.5, arms((0, -20, 0, 40), (0.5, 0, 0, 0))),
    # sleeping and the Wake Hall
    "wake": clip(1.2, merge(arms((0, 0, 0, 0), (0.5, -170, 0, 10), (1.2, 0, 0, 0)), rot("head", (0, 0, 0, 0), (0.5, -10, 0, 0), (1.2, 0, 0, 0))),
                 face="exile_drowsy"),
    "pod_step_out": clip(1, merge(rot("head", (0, 18, 0, 0), (1, 0, 0, 0)), rot("body", (0, 6, 0, 0), (1, 0, 0, 0)),
                                  rot("right_arm", (0, 0, 0, 0), (0.4, -110, 0, 20), (1, 0, 0, 0))), face="exile_drowsy"),
    # greetings (Companies: fellows and house), played from the emote wheel
    "wave": clip(1.4, rot("right_arm", (0, -170, 0, -10), (0.35, -170, 0, 20), (0.7, -170, 0, -10), (1.05, -170, 0, 20), (1.4, -170, 0, -10)),
                 face="exile_greet"),
    "bow": clip(1.6, merge(rot("body", (0, 0, 0, 0), (0.5, 28, 0, 0), (1.1, 28, 0, 0), (1.6, 0, 0, 0)),
                           rot("head", (0, 0, 0, 0), (0.5, 15, 0, 0), (1.1, 15, 0, 0), (1.6, 0, 0, 0)),
                           rot("right_arm", (0, 0, 0, 0), (0.5, -30, 0, 25), (1.1, -30, 0, 25), (1.6, 0, 0, 0)))),
    "salute": clip(1.4, rot("right_arm", (0, 0, 0, 0), (0.3, -145, 0, 28), (1.1, -145, 0, 28), (1.4, 0, 0, 0)), face="exile_proud"),
    "hand_on_heart": clip(1.6, merge(rot("right_arm", (0, 0, 0, 0), (0.4, -60, 0, 40), (1.2, -60, 0, 40), (1.6, 0, 0, 0)),
                                     rot("head", (0, 0, 0, 0), (0.4, 10, 0, 0), (1.2, 10, 0, 0), (1.6, 0, 0, 0))), face="exile_greet"),
    "beckon": clip(1.2, rot("right_arm", (0, -70, 0, 0), (0.3, -70, 0, 0), (0.6, -95, 0, -10), (0.9, -70, 0, 0), (1.2, -70, 0, 0))),
    "cheer": clip(1.2, merge(arms((0, 0, 0, 0), (0.3, -170, 0, 15), (0.6, -150, 0, 20), (0.9, -170, 0, 15), (1.2, 0, 0, 0)),
                             rot("body", (0, 0, 0, 0), (0.3, -5, 0, 0), (1.2, 0, 0, 0))), face="exile_greet"),
    "shrug": clip(1, merge(arms((0, 0, 0, 0), (0.3, -20, 0, 35), (0.7, -20, 0, 35), (1, 0, 0, 0)),
                           rot("head", (0, 0, 0, 0), (0.3, 0, 0, 8), (0.7, 0, 0, 8), (1, 0, 0, 0)))),
    "point": clip(1.2, rot("right_arm", (0, 0, 0, 0), (0.3, -90, 0, 0), (0.9, -90, 0, 0), (1.2, 0, 0, 0))),
}
EMOTES = [("wave", "Wave"), ("bow", "Bow"), ("salute", "Salute"), ("hand_on_heart", "Hand on heart"),
          ("beckon", "Beckon"), ("cheer", "Cheer"), ("shrug", "Shrug"), ("point", "Point")]

# Which clips Moves (third person) plays itself, by its own riding, seat, climbing and swimming actions; the
# greetings are emotes. Moves cannot hear exile: conditions, so the held states (carrying, a barrow, a rope, a pod)
# have no third-person clip until a shared state carries them (#2893).
MOVES_CLIPS = {"row_rest", "row", "cart_bench", "cart_bench_jolt", "saddle_rest", "saddle", "seat", "seat_breathe",
               "climbing", "swim_surface", "swim_under", "treading"}
# First person: the one-off beats LivingMoves and CartControls play (Moves.play("living/<beat>") is the clip
# exile_living_<beat>, compat/punchy PunchySink.clipName), on the arms only.
FIRST_BEATS = ["take_hold", "tip_barrow", "lift", "set_down", "rope_grab", "wake", "pod_step_out", "splash_in"]
KICKS = [("exile:living/tip_barrow", -2.0, 0.0, 0.2), ("exile:living/lift", 1.5, 0.0, 0.15),
         ("exile:living/set_down", 2.0, 0.0, 0.15), ("exile:living/rope_grab", -1.0, 0.0, 0.12),
         ("exile:living/take_hold", 0.8, 0.0, 0.1)]

CART_CAMERA = {"horizontal": 0.9, "vertical": 0.1, "depth": 4.2, "fov": 70, "response": 4}
COMPAT = {
    "format_version": 2,
    "defaults": {"animations": {
        "passenger_state": [
            {"entities": ["minecraft:*boat", "minecraft:*raft"], "pose": "exile.living.row_rest", "moving": "exile.living.row"},
            {"entities": ["astikorcartsredux:supply_cart", "astikorcartsredux:animal_cart"], "pose": "exile.living.cart_bench",
             "moving": "exile.living.cart_bench_jolt", "camera": CART_CAMERA},
        ],
        "mount_state": {"entities": ["minecraft:horse", "minecraft:donkey", "minecraft:mule", "minecraft:camel", "minecraft:llama",
                                     "minecraft:trader_llama", "minecraft:skeleton_horse", "minecraft:zombie_horse"],
                        "pose": "exile.living.saddle_rest", "moving": "exile.living.saddle"},
        "sitting_state": [{"entities": ["*:seat", "*:chair", "*:bench", "*:stool"], "pose": "exile.living.seat",
                           "idle": "exile.living.seat_breathe"}],
        "climbing": {"clip": "exile.living.climbing", "timer_effect": "vertical_delta"},
        "swimming": {"surface": "exile.living.swim_surface", "underwater": "exile.living.swim_under",
                     "vertical": "exile.living.treading"},
    }},
    "emotes": {"menu_key": "C", "entries": [
        {"id": f"exile_{e}", "display_name": name, "animation": f"exile.living.{e}", "face": THIRD[e].get("face", "happy")}
        for e, name in EMOTES]},
}

LOOKS = {
    "exile_greet": {"extends": "happy", "cheeks": 0.5, "tilt": 0.3},
    "exile_proud": {"extends": "happy", "lids": 0.2, "brows": -0.2},
    "exile_focus": {"lids": 0.25, "brows": -0.3},
    "exile_strain": {"lids": 0.5, "brows": -0.6, "sweat": 1},
    "exile_drowsy": {"lids": 0.7, "bags": 1},
    "exile_doze": {"lids": 1},
    # the species' eyes, for a look (or a clip's face) to wear: slit (kobold, coilkin, drakekin), round (pipkin,
    # umbrani), bar (capran), beady (jotnar, ursan)
    "exile_eyes_slit": {"eyes": "exile_slit"},
    "exile_eyes_round": {"eyes": "exile_round"},
    "exile_eyes_bar": {"eyes": "exile_bar"},
    "exile_eyes_beady": {"eyes": "exile_beady"},
}
SHAPES = {  # one grid per eye size the look kit paints (2x1 on face row 4; 2x2 and 3x2 on the big-eyed builds)
    "exile_slit": {"grids": {"2x1": ["2."], "2x2": [".2", ".2"], "3x2": [".2.", ".2."]}, "colors": {"2": "#1a1410"}},
    "exile_round": {"grids": {"2x1": ["22"], "2x2": ["22", "22"], "3x2": [".2.", "222"]}, "colors": {"2": "#141018"}},
    "exile_bar": {"grids": {"2x1": ["22"], "2x2": ["..", "22"], "3x2": ["...", "222"]}, "colors": {"2": "#1a1410"}},
    "exile_beady": {"grids": {"2x1": ["2."], "2x2": ["..", "2."], "3x2": ["...", ".2."]}, "colors": {"2": "#100c0a"}},
}


def rules() -> dict:
    return {"rules": [{"id": "exile:living/kicks", "camera_kicks": [
        {"on": on, "pitch": pitch, "yaw": yaw, "return_seconds": s} for on, pitch, yaw, s in KICKS]}]}


def first(beat: str) -> dict:
    """The beat's arms, for the first-person view."""
    c = THIRD[beat]
    return {**c, "bones": {b: v for b, v in c["bones"].items() if b.endswith("_arm")}, "face": None}


# The look kit's bodies (docs/characters.md, species.json): what a clip must survive on each.
BODIES = {"tall": 1.25, "short": 0.5, "tailed": 1.0, "legless": 1.0}
MAX_BODY_PITCH = 30.0   # a tail hangs from the body's back: past this it sweeps the ground or the seat
MAX_POSITION = 3.0      # pixels, before scale: a tall body's offset grows by a quarter


def check() -> list[str]:
    errors = []
    for name, c in THIRD.items():
        bones = c["bones"]
        if set(bones) - BONES:
            errors.append(f"{name}: bones Moves doesn't read {sorted(set(bones) - BONES)}")
        moves_upper = any(any(v != [0, 0, 0] for v in ch.values()) for b in bones if b in UPPER for ch in bones[b].values())
        for body, scale in BODIES.items():
            if body == "legless" and not moves_upper:
                errors.append(f"{name}: reads only on legs, which a legless body doesn't draw")
            for b, chans in bones.items():
                for t, v in chans.get("position", {}).items():
                    if max(abs(x) for x in v) * scale > MAX_POSITION * 1.25:
                        errors.append(f"{name}@{t}: {b} moves {v} px, too far on a {body} body")
                if body == "tailed" and b == "body":
                    for t, v in chans.get("rotation", {}).items():
                        if abs(v[0]) > MAX_BODY_PITCH:
                            errors.append(f"{name}@{t}: body pitch {v[0]} swings a tail into the ground")
                if b.endswith("_arm"):   # a hand brought in to the face sinks into a big-headed build's head
                    for t, v in chans.get("rotation", {}).items():
                        inward = v[2] if b == "right_arm" else -v[2]
                        if -150 < v[0] < -115 and inward > 30:
                            errors.append(f"{name}@{t}: {b} {v} buries the hand in a big head")
    for e in [*MOVES_CLIPS, *FIRST_BEATS, *(e for e, _ in EMOTES)]:
        if e not in THIRD:
            errors.append(f"emote {e}: no clip")
    for look in LOOKS.values():
        if look.get("eyes") and look["eyes"] not in SHAPES:
            errors.append(f"look eyes {look['eyes']}: no shape")
    for c in THIRD.values():
        if c.get("face") and c["face"] not in LOOKS:
            errors.append(f"face {c['face']}: no look")
    return errors


def write(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def main() -> int:
    errors = check()
    for e in errors:
        print("FAIL", e)
    if errors or "--check" in sys.argv:
        return 1 if errors else 0
    moves = ASSETS / "punchy_moves"
    for k in [*sorted(MOVES_CLIPS), *(e for e, _ in EMOTES)]:
        write(moves / f"animations/exile/living/{k}.json", {"format_version": "1.8.0", "animations": {f"exile.living.{k}": THIRD[k]}})
    write(moves / "compat/exile_living.json", COMPAT)
    for name, look in LOOKS.items():
        write(moves / f"faces/looks/{name}.json", look)
    for name, shape in SHAPES.items():
        write(moves / f"faces/shapes/{name}.json", shape)
    for k in FIRST_BEATS:
        fp = {key: v for key, v in first(k).items() if v is not None}
        write(ASSETS / f"exile/punchy/animations/living/{k}.animation.json",
              {"format_version": "1.8.0", "animations": {f"exile_living_{k}": fp}})
    write(ASSETS / "exile/punchy_rules/living.json", rules())
    print(f"{len(MOVES_CLIPS) + len(EMOTES)} third-person clips, {len(FIRST_BEATS)} first-person, {len(EMOTES)} emotes, {len(LOOKS)} looks; "
          f"checked on {', '.join(BODIES)} bodies")
    return 0


if __name__ == "__main__":
    sys.exit(main())
