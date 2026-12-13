#!/usr/bin/env python3
"""Anu's clips as key poses (docs/bosses/27-anu.md § Animations) and what each throws off, for ``anu_rig.py``.

    python3 tools/textures/boss_drafts/anu_clips.py      writes anu.choreo.json and anu.effects.json

He floats: nothing he does is grounded (his shroud trails above the floor), save the rise and the death, which climb
out of the floor and sink back into it. The beam's lean is no clip: ``AnuGeoModel`` turns the beam each frame from the
synced lean, and the chains hang from it here as pendulums (``hangs``), so a pan swings plumb under any tilt or blow.
His shroud's tail and his lappets trail on springs.

Impact frames are the server's (``AnuRig``): the Sun Bolt leaves the disc at 1.0 s (BOLT_TELL 20), Gore lands at 0.8 s
(GORE_TELL 16), the Ankh Sweep at 1.1 s (SWEEP_TELL 22), the first ring of Ash of Ages rises at 1.2 s (ASH_TELL 24,
then every 0.6 s; Call the Embalmed and Bone Revival land on the same 1.2 s), the swap turns the beam over 1.5 s (SWAP_TICKS 30), the ground clip's pan meets the floor at 0.9 s
(the finisher's GROUND_IMPACT 18). The ground, spill and Last Weighing clips hold their last frame until the next clip.

Axes are GeckoLib's degrees as ``geo_preview.rot`` draws them: +X swings a hanging limb back (and bows the body), -X
swings it forward and up; a left limb swings out with -Z, a right one with +Z; +Y turns his front toward his right.
"""
from __future__ import annotations

import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))


def key(t: float, ease: str | None = None, *base: dict, **pose) -> dict:
    """A key pose: the ``base`` poses merged in order, then the bones named here over them."""
    merged: dict = {}
    for b in base:
        merged.update(b)
    merged.update(pose)
    k: dict = {"t": t, "pose": merged}
    if ease:
        k["ease"] = ease
    return k


def at(rotation=None, position=None) -> dict:
    out: dict = {}
    if rotation is not None:
        out["rotation"] = rotation
    if position is not None:
        out["position"] = position
    return out


# ---- poses --------------------------------------------------------------------------------------------------------

BUCKLED = dict(body=[22, 0, 0], neck=[12, 0, 0], head=[10, 0, 0], arm_l=[-25, 0, -18], arm_r=[-25, 0, 18],
               forearm_l=[-30, 0, 0], forearm_r=[-30, 0, 0], root=at(position=[0, -10, 0]))
CROSSED = dict(arm_l=[-62, -10, 38], forearm_l=[-78, 0, 0], arm_r=[-62, 10, -38], forearm_r=[-78, 0, 0],
               head=[8, 0, 0])
SPREAD = dict(arm_l=[-20, 0, -82], arm_r=[-20, 0, 82], forearm_l=[-10, 0, 0], forearm_r=[-10, 0, 0])


def sweep(side: str) -> dict:
    """The Ankh Sweep on one arm's side: coil away, the arm thrown out level, the body wheeling through 180 degrees."""
    s = 1 if side == "l" else -1
    arm, fore = f"arm_{side}", f"forearm_{side}"
    return {"length": 1.8, "loop": False, "keys": [
        key(0.0),
        key(0.9, "in_out", body=[-6, 28 * s, 6 * s], **{arm: [-35, 0, -105 * s], fore: [-20, 0, 0]},
            head=[0, -12 * s, 0]),
        key(1.1, "in_cubic", body=[4, -48 * s, -4 * s], **{arm: [-10, 0, -88 * s], fore: [0, 0, 0]},
            head=[0, 10 * s, 0]),
        key(1.3, "out", body=[4, -58 * s, -2 * s], **{arm: [-5, 0, -70 * s], fore: [-8, 0, 0]}),
        key(1.8, "in_out")],
        "marks": [{"t": 1.1, "note": "the sweep lands", "ring": [0, 7.5]}]}


CLIPS: dict[str, dict] = {
    "idle": {"length": 3.0, "loop": True, "keys": [
        key(0.0, root=at(position=[0, 0, 0])),
        key(0.75, "in_out", root=at(position=[0, 1, 0]), head=[-2, 0, 0]),
        key(1.5, "in_out", root=at(position=[0, 0, 0])),
        key(2.25, "in_out", root=at(position=[0, -1, 0]), head=[1, 0, 0]),
        key(3.0, "in_out", root=at(position=[0, 0, 0]))],
        "waves": {"beam": {"rotation": [0, 0, 2], "period": 3.0},
                  "arm_l": {"rotation": [3, 0, -2], "period": 3.0, "phase": 0.1},
                  "arm_r": {"rotation": [3, 0, 2], "period": 3.0, "phase": 0.6},
                  "shroud_tip": {"rotation": [4, 0, 3], "period": 3.0, "phase": 0.3}}},
    "drift": {"length": 2.0, "loop": True, "keys": [
        key(0.0, body=[8, 0, 0], arm_l=[14, 0, -4], arm_r=[14, 0, 4], shroud=[10, 0, 0], shroud_tip=[16, 0, 0],
            root=at(position=[0, 0, 0])),
        key(1.0, "in_out", body=[8, 0, 0], arm_l=[18, 0, -4], arm_r=[18, 0, 4], shroud=[12, 0, 0],
            shroud_tip=[22, 0, 0], root=at(position=[0, 1.5, 0])),
        key(2.0, "in_out", body=[8, 0, 0], arm_l=[14, 0, -4], arm_r=[14, 0, 4], shroud=[10, 0, 0],
            shroud_tip=[16, 0, 0], root=at(position=[0, 0, 0]))],
        "waves": {"shroud_tip": {"rotation": [0, 0, 6], "period": 2.0}}},
    "rise": {"length": 5.0, "loop": False, "keys": [
        key(0.0, root=at(position=[0, -122, 0]), **CROSSED),
        key(0.6, "in", root=at(position=[0, -112, 0]), **CROSSED),
        key(3.0, "in_out", root=at(position=[0, -14, 0]), **CROSSED),
        key(3.6, "out", root=at(position=[0, 2, 0]), **CROSSED, body=[-6, 0, 0]),
        key(4.3, "in_out", root=at(position=[0, 0, 0]), body=[-10, 0, 0], head=[-14, 0, 0], **SPREAD),
        key(5.0, "in_out")],
        "marks": [{"t": 3.6, "note": "he stands clear of the floor"}]},
    "bolt_windup": {"length": 1.5, "loop": False, "keys": [
        key(0.0),
        key(0.85, "in_out", head=[-28, 0, 0], neck=[-10, 0, 0], body=[-8, 0, 0], arm_l=[-30, 0, -40],
            arm_r=[-30, 0, 40], forearm_l=[-30, 0, 0], forearm_r=[-30, 0, 0]),
        key(1.0, "in_cubic", head=[6, 0, 0], body=[6, 0, 0], arm_r=[-88, 0, 6], forearm_r=[0, 0, 0],
            arm_l=[-10, 0, -20]),
        key(1.5, "in_out")],
        "marks": [{"t": 1.0, "note": "the bolt leaves the disc"}]},
    "gore": {"length": 1.4, "loop": False, "keys": [
        key(0.0),
        key(0.6, "in_out", body=[-16, 0, 0], head=[16, 0, 0], neck=[8, 0, 0], arm_l=[20, 0, -14], arm_r=[20, 0, 14],
            root=at(position=[0, 2, 6])),
        key(0.8, "in_cubic", body=[30, 0, 0], head=[18, 0, 0], neck=[6, 0, 0], arm_l=[30, 0, -20],
            arm_r=[30, 0, 20], root=at(position=[0, -6, -26])),
        key(1.0, "out", body=[24, 0, 0], head=[8, 0, 0], root=at(position=[0, -5, -24])),
        key(1.4, "in_out")],
        "marks": [{"t": 0.8, "note": "the tusks land"}]},
    "sweep_l": sweep("l"),
    "sweep_r": sweep("r"),
    "ash": {"length": 2.4, "loop": False, "keys": [
        key(0.0),
        key(0.9, "in_out", arm_l=[-150, 0, -20], arm_r=[-150, 0, 20], forearm_l=[-10, 0, 0], forearm_r=[-10, 0, 0],
            body=[-10, 0, 0], head=[-16, 0, 0], root=at(position=[0, 4, 0])),
        key(1.2, "in_cubic", arm_l=[20, 0, -30], arm_r=[20, 0, 30], forearm_l=[-20, 0, 0], forearm_r=[-20, 0, 0],
            body=[18, 0, 0], head=[12, 0, 0], root=at(position=[0, -6, 0])),
        key(1.9, "out", arm_l=[10, 0, -24], arm_r=[10, 0, 24], body=[12, 0, 0], root=at(position=[0, -4, 0])),
        key(2.4, "in_out")],
        "marks": [{"t": 1.2, "note": "the first ring rises", "ring": [0, 3.5]},
                  {"t": 1.8, "note": "the second ring", "ring": [0, 7.5]}]},
    # Call the Embalmed (#3099): both hands sweep low and out toward the walls, then lift, palms up, and the embalmed
    # climb out of the floor there at 1.2 s (ASH_TELL 24, as the ash's first ring).
    "call": {"length": 2.2, "loop": False, "keys": [
        key(0.0),
        key(0.7, "in_out", arm_l=[18, 0, -64], arm_r=[18, 0, 64], forearm_l=[-12, 0, 0], forearm_r=[-12, 0, 0],
            body=[14, 0, 0], neck=[6, 0, 0], head=[10, 0, 0], root=at(position=[0, -5, 0])),
        key(1.2, "in_cubic", arm_l=[-58, 0, -70], arm_r=[-58, 0, 70], forearm_l=[-34, 0, 0], forearm_r=[-34, 0, 0],
            body=[-8, 0, 0], head=[-14, 0, 0], root=at(position=[0, 3, 0])),
        key(1.7, "out", arm_l=[-50, 0, -66], arm_r=[-50, 0, 66], forearm_l=[-30, 0, 0], forearm_r=[-30, 0, 0],
            body=[-6, 0, 0], head=[-10, 0, 0], root=at(position=[0, 2, 0])),
        key(2.2, "in_out")],
        "marks": [{"t": 1.2, "note": "the embalmed climb out at the walls"}]},
    # Bone Revival (#3099): his right hand reaches for a rib pillar, closes, and hauls the fossil up out of it at
    # 1.2 s. The right arm, because the left is torn off in phase three.
    "revive": {"length": 2.0, "loop": False, "keys": [
        key(0.0),
        key(0.6, "in_out", arm_r=[-78, -14, 22], forearm_r=[-8, 0, 0], body=[4, -16, 0], head=[2, -12, 0],
            arm_l=[10, 0, -16]),
        key(0.95, "in_out", arm_r=[-70, -14, 20], forearm_r=[-52, 0, 0], body=[8, -16, 0], head=[6, -12, 0],
            arm_l=[10, 0, -16]),
        key(1.2, "in_cubic", arm_r=[-142, -8, 14], forearm_r=[-20, 0, 0], body=[-10, -8, 0], head=[-16, -6, 0],
            arm_l=[14, 0, -20], root=at(position=[0, 4, 0])),
        key(1.6, "out", arm_r=[-130, -8, 14], forearm_r=[-18, 0, 0], body=[-8, -8, 0], head=[-12, -6, 0],
            root=at(position=[0, 3, 0])),
        key(2.0, "in_out")],
        "marks": [{"t": 1.2, "note": "the fossil stands"}]},
    "weigh": {"length": 1.4, "loop": False, "keys": [
        key(0.0),
        key(0.5, "in_out", arm_r=[-92, -10, 4], forearm_r=[-6, 0, 0], head=[-4, -10, 0], body=[0, -12, 0]),
        key(1.0, arm_r=[-90, -10, 4], forearm_r=[-6, 0, 0], head=[-4, -10, 0], body=[0, -12, 0]),
        key(1.4, "in_out")],
        "marks": [{"t": 0.5, "note": "the feather is set on them"}]},
    "swap": {"length": 1.5, "loop": False, "keys": [
        key(0.0),
        key(0.4, "in_out", beam=at([0, 0, 0], [0, 18, 0]), arm_l=[-160, 0, -10], arm_r=[-160, 0, 10],
            head=[10, 0, 0]),
        key(1.1, "in_out", beam=at([0, 180, 0], [0, 18, 0]), arm_l=[-160, 0, -10], arm_r=[-160, 0, 10],
            head=[10, 0, 0]),
        key(1.5, "in_out", beam=at([0, 180, 0], [0, 0, 0]))],
        "marks": [{"t": 1.5, "note": "the heart hangs on the other side"}]},
    "ground": {"length": 1.5, "loop": "hold", "keys": [
        key(0.0),
        key(0.6, "in_out", body=[-8, 0, 0], head=[-10, 0, 0], arm_l=[-30, 0, -40], arm_r=[-30, 0, 40]),
        key(0.9, "in_cubic", BUCKLED),
        key(1.5, "out", BUCKLED)],
        "marks": [{"t": 0.9, "note": "the pan meets the floor"}]},
    "ground_feather": {"length": 2.0, "loop": "hold", "keys": [
        key(0.0),
        key(0.5, "in_out", body=[-8, 0, 0], head=[-10, 0, 0], arm_l=[-30, 0, -40], arm_r=[-30, 0, 40]),
        key(0.8, "in_cubic", BUCKLED),
        key(2.0, "out", BUCKLED)]},
    "spill": {"length": 1.0, "loop": "hold", "keys": [
        key(0.0, None, BUCKLED),
        key(0.4, "in_quad", BUCKLED, heart=at([40, 0, 0], [0, 3, -7])),
        key(1.0, "out_back", BUCKLED, heart=at([90, 20, 0], [0, -4, -16]))],
        "marks": [{"t": 1.0, "note": "the heart lies spilled: x2.5"}]},
    "regather": {"length": 2.0, "loop": False, "keys": [
        key(0.0, None, BUCKLED, heart=at([90, 20, 0], [0, -4, -16])),
        key(0.8, "in_out", BUCKLED, arm_l=[-60, 0, -30], arm_r=[-60, 0, 30], heart=at([90, 20, 0], [0, -4, -16])),
        key(1.05, "in_out", body=[14, 0, 0], arm_l=[-50, 0, -24], arm_r=[-50, 0, 24],
            heart=at([40, 10, 0], [0, 6, -9])),
        key(1.3, "in_out", body=[10, 0, 0], arm_l=[-40, 0, -20], arm_r=[-40, 0, 20], heart=at([0, 0, 0], [0, 0, 0])),
        key(2.0, "in_out")]},
    "last_weighing": {"length": 2.0, "loop": "hold", "keys": [
        key(0.0),
        key(1.2, "in_out", root=at(position=[0, 90, 0]), body=[-8, 0, 0], head=[-12, 0, 0], **SPREAD),
        key(2.0, "in_out", root=at(position=[0, 96, 0]), body=[-6, 0, 0], head=[-10, 0, 0], **SPREAD)],
        "marks": [{"t": 2.0, "note": "the Assessors' count begins"}]},
    # A part struck off him (mask, tusk, arm): he recoils, head thrown back, arms flung wide, and gathers himself.
    "stagger": {"length": 1.2, "loop": False, "keys": [
        key(0.0),
        key(0.15, "out", body=[-14, 0, 4], head=[-22, 8, 0], neck=[-8, 0, 0], arm_l=[-30, 0, -40], arm_r=[-20, 0, 36],
            root=at(position=[0, 0, 6])),
        key(0.45, "in_out", body=[-10, 0, -3], head=[-14, -6, 0], neck=[-6, 0, 0], arm_l=[-22, 0, -30],
            arm_r=[-26, 0, 28], root=at(position=[0, -1, 8])),
        key(1.2, "in_out")]},
    "turn": {"length": 0.8, "loop": False, "keys": [
        key(0.0), key(0.35, "in_out", body=[0, 20, 0], head=[0, 14, 0]), key(0.8, "in_out")]},
    "death": {"length": 6.0, "loop": "hold", "keys": [
        key(0.0),
        key(1.2, "in_out", BUCKLED),
        key(2.4, "in_out", CROSSED, body=[4, 0, 0], root=at(position=[0, -4, 0])),
        key(6.0, "in", CROSSED, body=[4, 0, 0], root=at(position=[0, -124, 0]))],
        "marks": [{"t": 6.0, "note": "he is under the floor"}]},
}

from dread_lich_clips import follow_through  # noqa: E402  (this lane's shared pass)

follow_through(CLIPS)
CHOREO = {
    "model": "anu", "fps": 20,
    "_doc": "Anu's clips (docs/bosses/27-anu.md). Written by anu_clips.py; anim.py bakes them.",
    "hangs": {"chain_l": {"damping": 1.4, "limit": 40, "grip": 4.0},
              "chain_r": {"damping": 1.4, "limit": 40, "grip": 4.0}},
    "springs": {"shroud_tip": {"driver": "body", "stiffness": 40, "damping": 5, "gain": 0.2, "limit": 20,
                               "axes": [1, 0, 1]},
                "lappets": {"driver": "neck", "stiffness": 60, "damping": 6, "gain": 0.1, "limit": 10,
                            "axes": [1, 0, 1]}},
    "clips": CLIPS,
}

# ---- effects ------------------------------------------------------------------------------------------------------

P = "exile_frontier:anu/"
POINTS = {
    "disc": {"disc_boss": [0, 0, -2]},
    "hands": {"hand_l": [0, -6, 0], "hand_r": [0, -6, 0]},
    "hand_l": {"hand_l": [0, -6, 0]},
    "hand_r": {"hand_r": [0, -6, 0]},
    "heart": {"heart": [0, 4, 0]},
    "pans": {"pan_l": [0, 0, 0], "pan_r": [0, 0, 0]},
    "hem": {"shroud_tip": [0, -22, 0]},
    "tusks": {"tusk_l": [0, 8, -2], "tusk_r": [0, 8, -2]},
    "mask": {"mask": [0, 8, -9]},
}


def ash(t, **kw) -> dict:
    return {"t": t, "particle": P + "soul_ash", **kw}


EFFECTS = {
    "_doc": "What each of Anu's clips throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx plays it). "
            "His own particles, exile_frontier:anu/<name> (boss_particles/anu.json). The server keeps what lands. "
            "Written by anu_clips.py. Seconds; points are model pixels from each bone's pivot, in the bone's frame.",
    "points": POINTS,
    "clips": {
        "idle": [ash([0.0, 2.8], every=0.4, **{"from": "hem"}, count=1, spread=0.2, speed=0.005, up=-0.01)],
        "drift": [ash([0.0, 1.8], every=0.2, **{"from": "hem"}, count=2, spread=0.2, speed=0.01, up=-0.01)],
        "rise": [
            {"t": 0.2, "sound": "minecraft:block.soul_sand.break", "volume": 3.0, "pitch": 0.5},
            ash([0.2, 3.2], every=0.2, bone="root", ground=1, ring=1.6, count=8, speed=0.05, up=0.06),
            {"t": [0.6, 3.0], "every": 0.3, "particle": P + "resin_thread", "from": "hands", "count": 2,
             "spread": 0.3, "up": 0.02},
            {"t": 3.6, "sound": "minecraft:block.chain.place", "volume": 2.5, "pitch": 0.5,
             "note": "the pans swing on their chains"},
            {"t": 4.3, "sound": "minecraft:entity.piglin_brute.angry", "volume": 3.0, "pitch": 0.45},
            {"t": 4.3, "particle": P + "sun_bolt", "from": "disc", "count": 12, "spread": 0.6, "speed": 0.05}],
        "bolt_windup": [
            {"t": [0.1, 0.9], "every": 0.1, "particle": P + "sun_bolt", "from": "disc", "count": 3, "spread": 0.7,
             "speed": -0.02},
            {"t": 0.2, "sound": "minecraft:block.beacon.power_select", "volume": 2.0, "pitch": 1.4},
            {"t": 1.0, "particle": P + "sun_bolt", "from": "disc", "count": 16, "spread": 0.2, "speed": 0.12},
            {"t": 1.0, "particle": P + "sun_bolt", "from": "hand_r", "count": 6, "spread": 0.1, "speed": 0.1}],
        "gore": [
            {"t": 0.1, "sound": "minecraft:entity.hoglin.angry", "volume": 2.5, "pitch": 0.5},
            ash([0.6, 0.8], every=0.1, **{"from": "hem"}, count=4, speed=0.05),
            {"t": 0.8, "particle": P + "soul_ash", "from": "tusks", "count": 10, "spread": 0.3, "speed": 0.15},
            {"t": 0.8, "sound": "minecraft:entity.ravager.attack", "volume": 2.0, "pitch": 0.6},
            ash(0.8, bone="root", ground=1, ring=1.2, count=14, speed=0.15, up=0.05)],
        "sweep_l": [
            {"t": 0.3, "sound": "minecraft:entity.piglin_brute.angry", "volume": 2.0, "pitch": 0.6},
            {"t": [0.9, 1.3], "every": 0.05, "particle": P + "soul_ash", "from": "hand_l", "count": 3,
             "spread": 0.2, "speed": 0.02},
            {"t": 1.1, "sound": "minecraft:entity.player.attack.sweep", "volume": 2.5, "pitch": 0.5}],
        "sweep_r": [
            {"t": 0.3, "sound": "minecraft:entity.piglin_brute.angry", "volume": 2.0, "pitch": 0.6},
            {"t": [0.9, 1.3], "every": 0.05, "particle": P + "soul_ash", "from": "hand_r", "count": 3,
             "spread": 0.2, "speed": 0.02},
            {"t": 1.1, "sound": "minecraft:entity.player.attack.sweep", "volume": 2.5, "pitch": 0.5}],
        "ash": [
            {"t": 0.2, "sound": "minecraft:block.soul_sand.step", "volume": 3.0, "pitch": 0.5},
            {"t": [0.2, 0.9], "every": 0.1, "particle": P + "soul_ash", "from": "hands", "count": 3,
             "spread": 0.3, "up": 0.04},
            {"t": 1.2, "sound": "minecraft:block.soul_soil.break", "volume": 3.0, "pitch": 0.5},
            ash(1.2, bone="root", ground=1, ring=3.0, count=30, speed=0.08, up=0.12),
            ash(1.8, bone="root", ground=1, ring=7.0, count=40, speed=0.08, up=0.12),
            ash(2.4, bone="root", ground=1, ring=11.0, count=50, speed=0.08, up=0.12)],
        "call": [
            {"t": 0.2, "sound": "minecraft:particle.soul_escape", "volume": 2.5, "pitch": 0.4},
            {"t": [0.7, 1.2], "every": 0.1, "particle": P + "soul_ash", "from": "hands", "count": 3,
             "spread": 0.3, "up": 0.06},
            {"t": 1.2, "sound": "minecraft:block.rooted_dirt.break", "volume": 2.5, "pitch": 0.5},
            {"t": [1.2, 1.7], "every": 0.1, "particle": P + "resin_thread", "from": "hands", "count": 2,
             "spread": 0.3, "up": 0.03}],
        "revive": [
            {"t": 0.2, "sound": "minecraft:particle.soul_escape", "volume": 2.5, "pitch": 0.6},
            {"t": [0.6, 1.2], "every": 0.1, "particle": P + "resin_thread", "from": "hand_r", "count": 2,
             "spread": 0.2, "speed": 0.02},
            {"t": 1.2, "sound": "minecraft:block.bone_block.break", "volume": 2.5, "pitch": 0.5},
            {"t": 1.2, "particle": P + "soul_ash", "from": "hand_r", "count": 14, "spread": 0.4, "speed": 0.08}],
        "weigh": [
            {"t": 0.5, "sound": "minecraft:block.amethyst_block.chime", "volume": 2.0, "pitch": 0.5},
            {"t": 0.5, "particle": P + "feather_down", "from": "hand_r", "count": 4, "spread": 0.2, "speed": 0.02}],
        "swap": [
            {"t": 0.2, "sound": "minecraft:block.chain.break", "volume": 2.5, "pitch": 0.6},
            {"t": [0.4, 1.1], "every": 0.1, "particle": P + "resin_thread", "from": "pans", "count": 1,
             "spread": 0.2},
            {"t": 1.5, "sound": "minecraft:block.anvil.land", "volume": 1.2, "pitch": 0.7}],
        "ground": [
            {"t": 0.1, "sound": "minecraft:block.chain.step", "volume": 2.0, "pitch": 0.5},
            {"t": 0.9, "particle": P + "soul_ash", "from": "pans", "ground": 1, "ring": 1.4, "count": 20,
             "speed": 0.12, "up": 0.08}],
        "ground_feather": [
            {"t": 0.8, "particle": P + "feather_down", "from": "pans", "count": 6, "spread": 0.5, "speed": 0.02},
            {"t": 0.8, "particle": P + "soul_ash", "from": "pans", "ground": 1, "ring": 1.2, "count": 14,
             "speed": 0.1, "up": 0.06}],
        "spill": [
            {"t": 0.2, "sound": "minecraft:block.honey_block.slide", "volume": 2.0, "pitch": 0.5},
            {"t": [0.0, 1.0], "every": 0.1, "particle": P + "resin_thread", "from": "heart", "count": 1,
             "spread": 0.05},
            {"t": 1.0, "sound": "minecraft:block.honey_block.fall", "volume": 2.0, "pitch": 0.5},
            {"t": 1.0, "particle": P + "soul_ash", "from": "heart", "count": 12, "spread": 0.3, "up": 0.05}],
        "regather": [
            {"t": [0.6, 1.3], "every": 0.1, "particle": P + "resin_thread", "from": "heart", "count": 1,
             "spread": 0.05},
            {"t": 1.3, "sound": "minecraft:block.chain.place", "volume": 2.0, "pitch": 0.6}],
        "last_weighing": [
            {"t": 0.0, "sound": "minecraft:block.bell.resonate", "volume": 3.0, "pitch": 0.5},
            ash([0.0, 1.2], every=0.1, **{"from": "hem"}, count=4, spread=0.4, up=-0.04),
            {"t": 1.2, "particle": P + "sun_bolt", "from": "disc", "count": 20, "spread": 0.8, "speed": 0.06}],
        "death": [
            {"t": 0.0, "sound": "minecraft:entity.piglin_brute.death", "volume": 3.0, "pitch": 0.5},
            {"t": [0.0, 2.4], "every": 0.3, "particle": P + "feather_down", "from": "pans", "count": 1,
             "spread": 0.3},
            {"t": [2.4, 6.0], "every": 0.2, "particle": P + "soul_ash", "bone": "root", "ground": 1, "ring": 1.6,
             "count": 6, "speed": 0.04, "up": 0.08},
            {"t": 5.8, "sound": "minecraft:block.soul_sand.break", "volume": 3.0, "pitch": 0.4}],
    },
}


import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)


def finishers(clips: dict) -> tuple[dict, dict]:
    """Weighed as its own four beats (AnuFinisher: seize 18, kill 6, #3157): the feather set on them (the mark), the pan
    pressing them to the floor (the seize, ending where the grip's pan meets it), the weight bearing down (the kill) and,
    broken, the regather's recoil."""
    return fin.chain(clips, mark=("weigh", 0.0, 0.5), seize=("ground", 0.0, 0.9), kill=("ground", 0.9, 1.5),
                     kill_impact=1.2, grip=("arm_l", "forearm_l"), release=fin.at(clips["regather"], 0.4),
                     broken=("regather", 0.0, 1.0), labels=("the pan pins them", "the weight comes down"))


def main() -> None:
    made, windows = finishers(CHOREO["clips"])
    CHOREO["clips"].update(made)
    EFFECTS["clips"] = fin.with_windows(EFFECTS["clips"], windows)
    for name, data in (("anu.choreo.json", CHOREO), ("anu.effects.json", EFFECTS)):
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    main()
