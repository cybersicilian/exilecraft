#!/usr/bin/env python3
"""Writes lane 3's combat and magic body clips (docs/animation.md, #2885).

Each clip is one Bedrock "1.8.0" animation, written twice: third person for Punchy! Moves
(assets/punchy_moves/animations/exile/combat/<beat>.json) and first person for Punchy!
(assets/exile/punchy/animations/combat/<beat>.animation.json). The animation inside is named exile.combat.<beat>
(the adapter's clip name for exile:combat/<beat>, compat/punchy/PunchySink.clipName).

Clips move bones by rotation only (degrees, offsets from the rest pose), plus at most a pixel of root drop, so
they fit every species' body: tall, short and tailed rigs bend at the same joints. Blows wind up before they land.

Run from the repository root: python3 tools/anim/gen_combat_clips.py
"""
import json
import math
from pathlib import Path

RES = Path("mods/exile-core/src/main/resources/assets")
THIRD = RES / "punchy_moves/animations/exile/combat"
FIRST = RES / "exile/punchy/animations/combat"

# First person sees only the arms, held items and the camera; the head's turn becomes a slight camera turn.
FP_BONES = {"right_arm": ("right_arm", 0.6), "left_arm": ("left_arm", 0.6), "right_item": ("item_right", 0.6),
            "left_item": ("item_left", 0.6), "head": ("camera", 0.25), "waist": ("camera", 0.15)}


def keys(*frames):
    """frames: (time, [x, y, z]) pairs -> a Bedrock channel."""
    return {f"{t:.2f}": [round(v, 2) for v in xyz] for t, xyz in frames}


def sway(length, amp_x, amp_y, base=(0, 0, 0), steps=8):
    """A slow figure-eight about base, for aim wobble and held tremble; loops cleanly."""
    out = []
    for i in range(steps + 1):
        a = 2 * math.pi * i / steps
        out.append((length * i / steps, [base[0] + amp_x * math.sin(a), base[1] + amp_y * math.sin(2 * a), base[2]]))
    return keys(*out)


def rot(*frames):
    return {"rotation": keys(*frames)}


Z = [0, 0, 0]

# beat: (length seconds, loop, {bone: channels}). Moments play once; conditions loop while they hold.
CLIPS = {
    # Guns: carry, aim, fire, reload, chamber, jam.
    "gun_held": (2.0, True, {"right_arm": rot((0, [-28, 0, 0]), (2, [-28, 0, 0])),
                             "left_arm": rot((0, [-22, 18, 0]), (2, [-22, 18, 0]))}),
    "gun_aim": (2.0, True, {"right_arm": rot((0, [-84, -6, 0]), (2, [-84, -6, 0])),
                            "left_arm": rot((0, [-80, 28, 0]), (2, [-80, 28, 0])),
                            "head": rot((0, [4, 0, 0]), (2, [4, 0, 0]))}),
    "aim_shaky": (2.4, True, {"waist": sway(2.4, 3.0, 2.0), "right_arm": sway(2.4, 4.0, 2.5),
                              "left_arm": sway(2.4, 3.5, 2.0)}),
    "aim_unsteady": (3.2, True, {"waist": sway(3.2, 1.0, 0.7), "right_arm": sway(3.2, 1.5, 1.0),
                                 "left_arm": sway(3.2, 1.2, 0.8)}),
    "gun_fire": (0.35, False, {"right_arm": rot((0, Z), (0.05, [-14, 0, 0]), (0.35, Z)),
                               "left_arm": rot((0, Z), (0.05, [-10, 0, 0]), (0.35, Z)),
                               "waist": rot((0, Z), (0.06, [-3, 0, 0]), (0.35, Z)),
                               "head": rot((0, Z), (0.06, [-4, 0, 0]), (0.35, Z))}),
    # Tip in, reach down, seat and settle. Start and end the loop at the same supported pose.
    "gun_reload": (0.6, False, {
        "right_arm": rot((0, Z), (.13, [-13, 3, -5]), (.38, [-44, -6, -24]), (.6, [-40, -4, -20])),
        "left_arm": rot((0, Z), (.16, [-17, 8, 6]), (.43, [-58, 34, -7]), (.6, [-50, 30, -4])),
        "head": rot((0, Z), (.42, [12, -5, 0]), (.6, [10, -4, 0]))}),
    "gun_reloading": (0.8, True, {
        "right_arm": rot((0, [-40, -4, -20]), (.32, [-37, -2, -25]), (.56, [-43, -5, -19]),
                         (.64, [-39, -4, -18]), (.8, [-40, -4, -20])),
        "left_arm": rot((0, [-50, 30, -4]), (.22, [-21, 9, 8]), (.34, [-19, 12, 6]),
                        (.49, [-49, 34, -6]), (.57, [-65, 37, -10]), (.65, [-57, 33, -7]), (.8, [-50, 30, -4])),
        "head": rot((0, [10, -4, 0]), (.34, [12, -2, 0]), (.8, [10, -4, 0]))}),
    "gun_chamber": (0.45, False, {
        "left_arm": rot((0, [-50, 30, -4]), (.11, [-32, 24, 4]), (.2, [-63, 32, -7]), (.32, [-44, 17, 0]), (.45, Z)),
        "right_arm": rot((0, [-40, -4, -20]), (.14, [-45, -6, -16]), (.22, [-38, -3, -11]), (.45, Z)),
        "head": rot((0, [10, -4, 0]), (.21, [8, -3, 0]), (.45, Z))}),
    "gun_jam": (0.8, False, {"right_arm": rot((0, Z), (0.15, [-50, 0, -15]), (0.3, [-44, 0, -10]), (0.45, [-50, 0, -15]), (0.8, Z)),
                             "left_arm": rot((0, Z), (0.2, [-60, 30, 0]), (0.35, [-50, 25, 0]), (0.5, [-60, 30, 0]), (0.8, Z)),
                             "head": rot((0, Z), (0.15, [22, -8, 0]), (0.6, [22, 8, 0]), (0.8, Z))}),
    # Bows: nock (the wind-up), hold the draw, loose. Crossbows: crank, latch, loose.
    "bow_nock": (0.35, False, {"left_arm": rot((0, Z), (0.35, [-88, 10, 0])),
                               "right_arm": rot((0, Z), (0.2, [-70, -20, 0]), (0.35, [-88, -38, 0])),
                               "waist": rot((0, Z), (0.35, [0, 12, 0]))}),
    "bow_draw": (1.6, True, {"left_arm": sway(1.6, 1.2, 0.6, (-88, 10, 0)),
                             "right_arm": sway(1.6, 1.0, 0.5, (-88, -42, 0)),
                             "waist": rot((0, [0, 12, 0]), (1.6, [0, 12, 0]))}),
    "bow_loose": (0.3, False, {"right_arm": rot((0, [-88, -42, 0]), (0.06, [-80, -70, 10]), (0.3, Z)),
                               "left_arm": rot((0, [-88, 10, 0]), (0.08, [-92, 10, 0]), (0.3, Z)),
                               "waist": rot((0, [0, 12, 0]), (0.3, Z))}),
    "crossbow_crank": (0.6, True, {"left_arm": rot((0, [-45, 20, 0]), (0.3, [-35, 20, 0]), (0.6, [-45, 20, 0])),
                                   "right_arm": rot((0, [-30, 0, 0]), (0.3, [-55, 0, 0]), (0.6, [-30, 0, 0])),
                                   "waist": rot((0, [10, 0, 0]), (0.6, [10, 0, 0]))}),
    "crossbow_latch": (0.25, False, {"right_arm": rot((0, [-55, 0, 0]), (0.08, [-20, 0, 0]), (0.25, Z)),
                                     "waist": rot((0, [10, 0, 0]), (0.25, Z))}),
    "crossbow_loose": (0.3, False, {"right_arm": rot((0, [-85, 0, 0]), (0.05, [-97, 0, 0]), (0.3, [-85, 0, 0])),
                                    "left_arm": rot((0, [-85, 20, 0]), (0.05, [-95, 20, 0]), (0.3, [-85, 20, 0])),
                                    "head": rot((0, Z), (0.06, [-3, 0, 0]), (0.3, Z))}),
    # Throws: the cocked arm held, then the release; a flick for light throwables, with its own short wind-up.
    "throw_windup": (1.0, True, {"right_arm": rot((0, [-160, 0, 15]), (1.0, [-160, 0, 15])),
                                 "left_arm": rot((0, [-50, 20, 0]), (1.0, [-50, 20, 0])),
                                 "waist": rot((0, [-6, -22, 0]), (1.0, [-6, -22, 0]))}),
    "throw_release": (0.35, False, {"right_arm": rot((0, [-160, 0, 15]), (0.08, [-70, 10, 0]), (0.35, Z)),
                                    "left_arm": rot((0, [-50, 20, 0]), (0.1, [-10, 0, 0]), (0.35, Z)),
                                    "waist": rot((0, [-6, -22, 0]), (0.08, [8, 18, 0]), (0.35, Z))}),
    "throw_flick": (0.4, False, {"right_arm": rot((0, Z), (0.15, [-150, 0, 10]), (0.22, [-60, 0, 0]), (0.4, Z)),
                                 "waist": rot((0, Z), (0.15, [0, -12, 0]), (0.22, [0, 10, 0]), (0.4, Z))}),
    # Shields: brace (the raise), hold, the jolt of a blocked blow.
    "shield_brace": (0.25, False, {"left_arm": rot((0, Z), (0.25, [-70, 35, 0])),
                                   "waist": rot((0, Z), (0.25, [8, 6, 0])),
                                   "right_leg": rot((0, Z), (0.25, [-10, 0, 0])),
                                   "left_leg": rot((0, Z), (0.25, [8, 0, 0]))}),
    "shield_raised": (2.0, True, {"left_arm": rot((0, [-70, 35, 0]), (2, [-70, 35, 0])),
                                  "waist": rot((0, [8, 6, 0]), (2, [8, 6, 0]))}),
    "shield_jolt": (0.25, False, {"left_arm": rot((0, [-70, 35, 0]), (0.05, [-55, 30, 0]), (0.25, [-70, 35, 0])),
                                  "waist": rot((0, [8, 6, 0]), (0.05, [-4, 6, 0]), (0.25, [8, 6, 0])),
                                  "head": rot((0, Z), (0.05, [-6, 0, 0]), (0.25, Z))}),
    # Spells: gather (the wind-up), a long cast's charge, a continuous cast's channel, the release.
    "spell_windup": (0.45, False, {"right_arm": rot((0, Z), (0.25, [-50, -30, 0]), (0.45, [-75, -10, 0])),
                                   "left_arm": rot((0, Z), (0.25, [-50, 30, 0]), (0.45, [-75, 10, 0])),
                                   "waist": rot((0, Z), (0.25, [-5, 0, 0]), (0.45, [4, 0, 0])),
                                   "head": rot((0, Z), (0.25, [10, 0, 0]), (0.45, Z))}),
    "spell_charge": (1.2, True, {"right_arm": sway(1.2, 2.0, 1.5, (-60, -25, 0)),
                                 "left_arm": sway(1.2, 2.0, 1.5, (-60, 25, 0)),
                                 "waist": rot((0, [-4, 0, 0]), (1.2, [-4, 0, 0]))}),
    "spell_channel": (1.0, True, {"right_arm": sway(1.0, 1.5, 1.0, (-88, -4, 0)),
                                  "left_arm": rot((0, [-35, 25, 0]), (1.0, [-35, 25, 0])),
                                  "waist": rot((0, [6, 0, 0]), (1.0, [6, 0, 0]))}),
    "spell_release": (0.35, False, {"right_arm": rot((0, [-60, -25, 0]), (0.08, [-95, 0, 0]), (0.35, Z)),
                                    "left_arm": rot((0, [-60, 25, 0]), (0.08, [-90, 5, 0]), (0.35, Z)),
                                    "waist": rot((0, [-4, 0, 0]), (0.08, [8, 0, 0]), (0.35, Z))}),
    # Exile techniques: a short weight shift before the technique's own clip.
    "technique_windup": (0.3, False, {"waist": rot((0, Z), (0.15, [-6, -8, 0]), (0.3, Z)),
                                      "right_arm": rot((0, Z), (0.15, [-30, 0, 10]), (0.3, Z))}),
    # Afflictions (#2881): the werewolf turn, form, howl and revert; feeding.
    "werewolf_transform": (1.3, False, {"waist": rot((0, Z), (0.3, [25, 0, 0]), (0.8, [-15, 0, 0]), (1.3, [20, 0, 0])),
                                        "head": rot((0, Z), (0.3, [20, 0, 0]), (0.8, [-35, 0, 0]), (1.3, [-5, 0, 0])),
                                        "right_arm": rot((0, Z), (0.3, [-20, 0, 10]), (0.8, [-40, 0, 60]), (1.3, [-35, 0, 5])),
                                        "left_arm": rot((0, Z), (0.3, [-20, 0, -10]), (0.8, [-40, 0, -60]), (1.3, [-35, 0, -5])),
                                        "right_leg": rot((0, Z), (1.3, [-12, 0, 0])), "left_leg": rot((0, Z), (1.3, [8, 0, 0])),
                                        "root": {"position": keys((0, Z), (0.3, [0, -1, 0]), (1.3, [0, -1, 0]))}}),
    "werewolf_form": (2.0, True, {"waist": sway(2.0, 1.5, 0.0, (20, 0, 0)),
                                  "head": rot((0, [-5, 0, 0]), (2, [-5, 0, 0])),
                                  "right_arm": sway(2.0, 3.0, 0.0, (-35, 0, 5)),
                                  "left_arm": sway(2.0, 3.0, 0.0, (-35, 0, -5)),
                                  "right_leg": rot((0, [-12, 0, 0]), (2, [-12, 0, 0])),
                                  "left_leg": rot((0, [8, 0, 0]), (2, [8, 0, 0])),
                                  "root": {"position": keys((0, [0, -1, 0]), (2, [0, -1, 0]))}}),
    "werewolf_revert": (0.9, False, {"waist": rot((0, [20, 0, 0]), (0.4, [-4, 0, 0]), (0.9, Z)),
                                     "head": rot((0, [-5, 0, 0]), (0.3, [6, 12, 0]), (0.5, [6, -12, 0]), (0.9, Z)),
                                     "right_arm": rot((0, [-35, 0, 5]), (0.9, Z)), "left_arm": rot((0, [-35, 0, -5]), (0.9, Z)),
                                     "root": {"position": keys((0, [0, -1, 0]), (0.9, Z))}}),
    "howl": (1.6, False, {"head": rot((0, Z), (0.3, [15, 0, 0]), (0.6, [-50, 0, 0]), (1.3, [-50, 0, 0]), (1.6, Z)),
                          "waist": rot((0, Z), (0.3, [10, 0, 0]), (0.6, [-14, 0, 0]), (1.3, [-14, 0, 0]), (1.6, Z)),
                          "right_arm": rot((0, Z), (0.6, [-10, 0, 25]), (1.3, [-10, 0, 25]), (1.6, Z)),
                          "left_arm": rot((0, Z), (0.6, [-10, 0, -25]), (1.3, [-10, 0, -25]), (1.6, Z))}),
    "feed_bite": (0.6, False, {"waist": rot((0, Z), (0.2, [-8, 0, 0]), (0.3, [28, 0, 0]), (0.6, [18, 0, 0])),
                               "head": rot((0, Z), (0.2, [-10, 0, 0]), (0.3, [20, 0, 0]), (0.6, [15, 0, 0])),
                               "right_arm": rot((0, Z), (0.3, [-55, -20, 0]), (0.6, [-50, -20, 0])),
                               "left_arm": rot((0, Z), (0.3, [-55, 20, 0]), (0.6, [-50, 20, 0]))}),
    "feeding": (1.4, True, {"waist": sway(1.4, 1.5, 0.0, (18, 0, 0)), "head": rot((0, [15, 0, 0]), (1.4, [15, 0, 0])),
                            "right_arm": rot((0, [-50, -20, 0]), (1.4, [-50, -20, 0])),
                            "left_arm": rot((0, [-50, 20, 0]), (1.4, [-50, 20, 0]))}),
    # Better Combat's third-person attacks (Moves' better_combat block): each winds up, then lands at impact.
    "melee_slash_right": (0.55, False, {"right_arm": rot((0, Z), (0.22, [-120, 40, 30]), (0.32, [-60, -50, -10]), (0.55, Z)),
                                        "waist": rot((0, Z), (0.22, [0, 25, 0]), (0.32, [4, -25, 0]), (0.55, Z))}),
    "melee_slash_left": (0.55, False, {"right_arm": rot((0, Z), (0.22, [-80, -60, -20]), (0.32, [-90, 50, 10]), (0.55, Z)),
                                       "waist": rot((0, Z), (0.22, [0, -25, 0]), (0.32, [4, 25, 0]), (0.55, Z))}),
    "melee_stab": (0.5, False, {"right_arm": rot((0, Z), (0.2, [-60, 0, 0]), (0.28, [-95, 0, 0]), (0.5, Z)),
                                "waist": rot((0, Z), (0.2, [-6, 15, 0]), (0.28, [10, -5, 0]), (0.5, Z)),
                                "right_leg": rot((0, Z), (0.28, [-15, 0, 0]), (0.5, Z))}),
    "melee_overhead": (0.75, False, {"right_arm": rot((0, Z), (0.35, [-170, 0, 0]), (0.45, [-40, 0, 0]), (0.75, Z)),
                                     "left_arm": rot((0, Z), (0.35, [-165, 0, 0]), (0.45, [-40, 0, 0]), (0.75, Z)),
                                     "waist": rot((0, Z), (0.35, [-10, 0, 0]), (0.45, [22, 0, 0]), (0.75, Z)),
                                     "root": {"position": keys((0, Z), (0.45, [0, -1, 0]), (0.75, Z))}}),
}


def first_person(bones):
    out = {}
    for bone, channels in bones.items():
        if bone not in FP_BONES or "rotation" not in channels:
            continue
        name, scale = FP_BONES[bone]
        if name in out:
            continue
        out[name] = {"rotation": {t: [round(v * scale, 2) for v in xyz] for t, xyz in channels["rotation"].items()}}
    return out


def anim(length, loop, bones, fp=False):
    a = {"animation_length": length, "bones": bones}
    if loop:
        a["loop"] = True
    if fp:
        a["timeline"] = {"0.0": "use_keyframes_v2;"}
    return a


def write(path, name, body):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({"format_version": "1.8.0", "animations": {name: body}}, indent=1) + "\n")


def main():
    for beat, (length, loop, bones) in CLIPS.items():
        name = f"exile.combat.{beat}"
        write(THIRD / f"{beat}.json", name, anim(length, loop, bones))
        if not beat.startswith("melee_"):   # first-person melee is lane 1's (#2883)
            write(FIRST / f"{beat}.animation.json", name, anim(length, loop, first_person(bones), fp=True))
    print(f"{len(CLIPS)} clips")


if __name__ == "__main__":
    main()
