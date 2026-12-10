#!/usr/bin/env python3
"""The Dread Lich's clips as key poses (docs/bosses/28-dread-lich.md § Animations) and what each throws off, for
``dread_lich_rig.py``.

    python3 tools/textures/boss_drafts/dread_lich_clips.py      writes dread_lich.choreo.json and dread_lich.effects.json

He walks the court in a hunch, his staff planted every other step. The lantern hangs off the staff's crook as a
pendulum (``hangs``), so it swings with every lift and strike; the robe's lower tiers and the mantle trail on springs.

Impact frames are the server's (``DreadLichRig`` when it lands): Cold Skull leaves the staff at 1.0 s (20-tick tell),
Chill fans out at 1.2 s (24), Raise the Shallow strikes the floor at 1.3 s (26), Ossuary Rain at 1.5 s (30), Wail of
Names at 1.4 s (28). Dissolve (30 ticks) and Unmade end hidden or heaped and hold; Reform stands in 40 ticks; the Roll
Call reads for 120 ticks with nine beats a second and a third apart from 1.0 s.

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
        merged.update(b or {})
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


HEAPED = dict(root=at(position=[0, -14, 0]), body=[62, 0, 0], neck=[20, 0, 0], head=[24, 0, 0],
              arm_l=[40, 0, -30], arm_r=[40, 0, 30], forearm_l=[10, 0, 0], forearm_r=[30, 0, 0],
              robe=at(position=[0, -10, 0]), robe_mid=at(position=[0, -6, 0]))
READING = dict(arm_l=[-58, 0, 22], forearm_l=[-30, 0, 0], head=[16, 0, 0],
               register=at([-70, 0, 0], [-6, 18, -16]))
BEATS = [1.0 + i * 1.3 for i in range(9)]  # the Roll Call's nine lids, a second and a third apart

CLIPS: dict[str, dict] = {
    "idle": {"length": 3.0, "loop": True, "keys": [
        key(0.0), key(1.5, "in_out", body=[3, 0, 0], head=[-4, 0, 0], root=at(position=[0, -0.5, 0])),
        key(3.0, "in_out")],
        "waves": {"body": {"rotation": [0, 0, 2], "period": 3.0},
                  "arm_l": {"rotation": [4, 0, -2], "period": 3.0, "phase": 0.2},
                  "head": {"rotation": [0, 4, 0], "period": 3.0, "phase": 0.5}}},
    "walk": {"length": 2.0, "loop": True, "keys": [
        key(0.0, body=[4, 6, 0], arm_r=[-24, 0, 0], arm_l=[16, 0, 0], forearm_r=[-34, 0, 0], forearm_l=[-30, 0, 0], root=at(position=[0, 0, 0])),
        key(0.5, "in_out", body=[6, 0, 2], arm_r=[-14, 0, 0], arm_l=[4, 0, 0], forearm_r=[-32, 0, 0], forearm_l=[-30, 0, 0], root=at(position=[0, -1, 0])),
        key(1.0, "in_out", body=[4, -6, 0], arm_r=[10, 0, 0], arm_l=[-14, 0, 0], forearm_r=[-28, 0, 0], forearm_l=[-34, 0, 0], root=at(position=[0, 0, 0])),
        key(1.5, "in_out", body=[6, 0, -2], arm_r=[-6, 0, 0], arm_l=[0, 0, 0], forearm_r=[-30, 0, 0], forearm_l=[-32, 0, 0], root=at(position=[0, -1, 0])),
        key(2.0, "in_out", body=[4, 6, 0], arm_r=[-24, 0, 0], arm_l=[16, 0, 0], forearm_r=[-34, 0, 0], forearm_l=[-30, 0, 0], root=at(position=[0, 0, 0]))],
        "marks": [{"t": 0.0, "note": "the staff is planted"}]},
    "rise": {"length": 4.0, "loop": False, "keys": [
        key(0.0, root=at(position=[0, -84, 0]), body=[30, 0, 0], arm_l=[-40, 0, 0], arm_r=[-40, 0, 0]),
        key(0.8, "in", root=at(position=[0, -76, 0]), body=[30, 0, 0], arm_l=[-60, 0, -10], arm_r=[-50, 0, 10]),
        key(2.8, "in_out", root=at(position=[0, -4, 0]), body=[24, 0, 0], arm_l=[-30, 0, -10], arm_r=[-30, 0, 0]),
        key(3.3, "out", root=at(position=[0, 1, 0]), body=[-6, 0, 0], head=[-14, 0, 0]),
        key(4.0, "in_out")],
        "marks": [{"t": 3.3, "note": "he stands out of the tomb"}]},
    "skull_windup": {"length": 1.5, "loop": False, "keys": [
        key(0.0),
        key(0.85, "in_out", arm_r=[-62, 0, 8], forearm_r=[10, 0, 0], body=[-8, 10, 0], head=[-6, 0, 0]),
        key(1.0, "in_cubic", arm_r=[-30, 0, 0], forearm_r=[-10, 0, 0], body=[10, -6, 0]),
        key(1.5, "in_out")],
        "marks": [{"t": 1.0, "note": "the skull leaves the lantern"}]},
    "chill": {"length": 1.8, "loop": False, "keys": [
        key(0.0),
        key(0.9, "in_out", arm_l=[-40, 0, 30], arm_r=[-30, 0, -20], forearm_l=[-30, 0, 0], body=[-6, 0, 0]),
        key(1.2, "in_cubic", arm_l=[-60, 0, -70], arm_r=[-40, 0, 40], forearm_l=[0, 0, 0], body=[14, 0, 0]),
        key(1.8, "in_out")],
        "marks": [{"t": 1.2, "note": "the cold fan spreads", "ring": [0, 6]}]},
    "raise": {"length": 1.8, "loop": False, "keys": [
        key(0.0),
        key(0.9, "in_out", arm_r=[-50, 0, 6], body=[-10, 0, 0], head=[-10, 0, 0],
            root=at(position=[0, 2, 0])),
        key(1.3, "in_cubic", arm_r=[-6, 0, 0], forearm_r=[-14, 0, 0], body=[18, 0, 0], head=[8, 0, 0],
            root=at(position=[0, -1, 0])),
        key(1.8, "in_out")],
        "marks": [{"t": 1.3, "note": "the staff strikes the floor"}]},
    "ossuary": {"length": 2.0, "loop": False, "keys": [
        key(0.0),
        key(1.0, "in_out", arm_r=[-120, 0, 10], arm_l=[-100, 0, -14], body=[-16, 0, 0], head=[-24, 0, 0]),
        key(1.5, "in_cubic", arm_r=[-24, 0, 0], forearm_r=[-36, 0, 0], arm_l=[-10, 0, 0], body=[16, 0, 0], head=[6, 0, 0]),
        key(2.0, "in_out")],
        "marks": [{"t": 1.5, "note": "the bones fall"}]},
    "wail": {"length": 2.0, "loop": False, "keys": [
        key(0.0),
        key(0.9, "in_out", head=[-30, 0, 0], neck=[-10, 0, 0], body=[-12, 0, 0], arm_l=[-20, 0, -40],
            arm_r=[-20, 0, 30]),
        key(1.4, "in_cubic", head=[16, 0, 0], neck=[6, 0, 0], body=[14, 0, 0], arm_l=[-30, 0, -70],
            arm_r=[-30, 0, 50]),
        key(2.0, "in_out")],
        "marks": [{"t": 1.4, "note": "the wail goes out", "ring": [0, 4]}]},
    "dissolve": {"length": 1.5, "loop": "hold", "keys": [
        key(0.0),
        key(0.6, "in_out", body=[30, 0, 0], arm_l=[-30, 0, -40], arm_r=[-30, 0, 40], head=[-20, 0, 0]),
        key(1.5, "in", body=[40, 0, 0], root=at(position=[0, -96, 0]))],
        "marks": [{"t": 1.5, "note": "gone into the floor; ash runs to the graves"}]},
    "reform": {"length": 2.0, "loop": False, "keys": [
        key(0.0, body=[40, 0, 0], root=at(position=[0, -96, 0])),
        key(1.4, "in_out", body=[24, 0, 0], root=at(position=[0, -4, 0]), arm_l=[-30, 0, -20], arm_r=[-30, 0, 20],
            forearm_l=[-34, 0, 0], forearm_r=[-34, 0, 0]),
        key(2.0, "out")],
        "marks": [{"t": 2.0, "note": "he stands whole"}]},
    "unmade": {"length": 1.5, "loop": "hold", "keys": [
        key(0.0, body=[40, 0, 0], root=at(position=[0, -96, 0])),
        key(0.9, "in_out", body=[34, 0, 0], root=at(position=[0, -12, 0])),
        key(1.5, "out", None, HEAPED)],
        "marks": [{"t": 1.5, "note": "a heap of bones: x2.5"}]},
    "rollcall": {"length": 13.0, "loop": False, "keys": (
        [key(0.0), key(0.8, "in_out", None, READING)]
        + [k for t in BEATS for k in (
            key(t, "in_cubic", None, READING, head=[24, 0, 0], arm_r=[-20, 0, 0]),
            key(t + 0.5, "in_out", None, READING))]
        + [key(13.0, "in_out")]),
        "marks": [{"t": t, "note": f"lid {n + 1}"} for n, t in enumerate(BEATS)]},
    "entomb": {"length": 1.6, "loop": False, "keys": [
        key(0.0),
        key(0.6, "in_out", arm_r=[-80, 0, 0], forearm_r=[20, 0, 0], body=[0, -8, 0], head=[-8, 0, 0]),
        key(1.0, "in_cubic", arm_r=[-24, 0, 0], forearm_r=[-30, 0, 0], body=[14, 0, 0]),
        key(1.6, "in_out")],
        "marks": [{"t": 1.0, "note": "the lid drags them under"}]},
    # A part struck off him (ribs, staff, an arm): he reels back a step, the hood thrown back, and hunches again.
    "stagger": {"length": 1.2, "loop": False, "keys": [
        key(0.0),
        key(0.15, "out", body=[-12, 0, 5], head=[-20, 10, 0], arm_l=[-20, 0, -36], arm_r=[-10, 0, 30],
            root=at(position=[0, 0, 5])),
        key(0.45, "in_out", body=[-8, 0, -3], head=[-12, -6, 0], arm_l=[-16, 0, -26], arm_r=[-14, 0, 22],
            root=at(position=[0, -1, 7])),
        key(1.2, "in_out")]},
    "death": {"length": 5.0, "loop": "hold", "keys": [
        key(0.0),
        key(1.2, "in_out", body=[-14, 0, 0], head=[-30, 0, 0], arm_l=[-60, 0, -40], arm_r=[-40, 0, 30]),
        key(2.4, "in", None, HEAPED),
        key(5.0, "in", None, HEAPED, root=at(position=[0, -26, 0]), body=[80, 0, 0])],
        "marks": [{"t": 2.4, "note": "the robe drops, empty"}]},
}


def _beyond(a, b, k: float):
    """``b`` carried ``k`` past itself along ``a`` to ``b``: a pose value, a list of three or a rotation/position dict."""
    if isinstance(b, dict):
        a = a if isinstance(a, dict) else {"rotation": a or [0, 0, 0]}
        return {f: _beyond(a.get(f, [0, 0, 0]), v, k) for f, v in b.items()}
    a = a if isinstance(a, list) else (a or {}).get("rotation", [0, 0, 0])
    return [round(y + (y - x) * k, 2) for x, y in zip(a, b)]


def follow_through(clips: dict, overshoot: float = 0.15, at: float = 0.35) -> dict:
    """Every one-shot blow given a follow-through (Ian, 2026-12-09: nothing stops dead): where a clip goes straight from
    its mark's key to its last, a key is set ``at`` of the way between them carrying the blow ``overshoot`` past its mark
    (eased out), so the body runs on and settles instead of reversing on the impact frame. Shared by this lane's
    clip scripts (anu_clips.py, dread_lich_clips.py)."""
    for clip in clips.values():
        if clip.get("loop") is not False or not clip.get("marks"):
            continue
        mark = clip["marks"][0]["t"]
        keys = clip["keys"]
        i = next((n for n, k in enumerate(keys) if abs(k["t"] - mark) < 1e-6), None)
        if i is None or i == 0 or i != len(keys) - 2:
            continue
        before, hit = keys[i - 1]["pose"], keys[i]["pose"]
        pose = {b: _beyond(before.get(b), v, overshoot) for b, v in hit.items()}
        t = round(mark + (keys[-1]["t"] - mark) * at, 3)
        keys.insert(i + 1, {"t": t, "ease": "out", "pose": pose})
    return clips


follow_through(CLIPS)
CHOREO = {
    "model": "dread_lich", "fps": 20,
    "_doc": "The Dread Lich's clips (docs/bosses/28-dread-lich.md). Written by dread_lich_clips.py; anim.py bakes them.",
    "hangs": {"lantern": {"damping": 1.2, "limit": 35, "grip": 3.0}},
    "springs": {"robe_mid": {"driver": "robe", "stiffness": 50, "damping": 6, "gain": 0.15, "limit": 12,
                             "axes": [1, 0, 1]},
                "robe_hem": {"driver": "robe_mid", "stiffness": 40, "damping": 5, "gain": 0.2, "limit": 15,
                             "axes": [1, 0, 1]},
                "mantle": {"driver": "body", "stiffness": 60, "damping": 6, "gain": 0.1, "limit": 10,
                           "axes": [1, 0, 1]}},
    "clips": CLIPS,
}

# ---- effects ------------------------------------------------------------------------------------------------------

P = "exile_frontier:dread_lich/"
POINTS = {
    "lantern": {"lantern_fire": [0, 0, 0]},
    "face": {"flame": [0, 2, -1]},
    "ribs": {"ribs_fire": [0, 0, 0]},
    "foot": {"staff": [0, -30, 0]},
    "hands": {"hand_l": [0, -4, 0], "hand_r": [0, -4, 0]},
    "hand_l": {"hand_l": [0, -4, 0]},
    "hem": {"robe_hem": [0, -12, 0]},
    "register": {"register": [0, 4, 0]},
}


def fx(t, name: str, **kw) -> dict:
    return {"t": t, "particle": P + name, **kw}


EFFECTS = {
    "_doc": "What each of the Dread Lich's clips throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx "
            "plays it). His own particles, exile_frontier:dread_lich/<name> (boss_particles/dread_lich.json). Written "
            "by dread_lich_clips.py. Seconds; points are model pixels from each bone's pivot, in the bone's frame.",
    "points": POINTS,
    "clips": {
        "idle": [fx([0.0, 2.8], "grave_fire", every=0.4, **{"from": "lantern"}, count=1, spread=0.05, up=0.01),
                 fx([0.0, 2.7], "cold_wisp", every=0.9, **{"from": "face"}, count=1, spread=0.1, up=0.01)],
        "walk": [fx([0.0, 1.8], "bone_dust", every=0.3, **{"from": "hem"}, count=2, spread=0.3, speed=0.01),
                 {"t": 0.0, "sound": "minecraft:block.bone_block.step", "volume": 1.5, "pitch": 0.6},
                 {"t": 1.0, "sound": "minecraft:entity.skeleton.step", "volume": 1.2, "pitch": 0.5}],
        "rise": [
            {"t": 0.0, "sound": "minecraft:block.stone.break", "volume": 3.0, "pitch": 0.4},
            fx([0.0, 2.8], "bone_dust", every=0.2, bone="root", ground=1, ring=1.4, count=6, speed=0.04, up=0.05),
            {"t": 3.3, "sound": "minecraft:entity.skeleton.ambient", "volume": 3.0, "pitch": 0.4},
            fx(3.3, "grave_fire", **{"from": "face"}, count=10, spread=0.2, up=0.04)],
        "skull_windup": [
            fx([0.1, 0.9], "grave_fire", every=0.1, **{"from": "lantern"}, count=3, spread=0.15, speed=-0.02),
            {"t": 0.2, "sound": "minecraft:block.soul_fire.ambient", "volume": 2.5, "pitch": 0.6},
            {"t": 1.0, "sound": "minecraft:entity.wither.shoot", "volume": 1.5, "pitch": 1.4},
            fx(1.0, "grave_fire", **{"from": "lantern"}, count=14, spread=0.2, speed=0.1)],
        "chill": [
            fx([0.3, 0.9], "cold_wisp", every=0.1, **{"from": "hands"}, count=2, spread=0.2, speed=-0.02),
            {"t": 1.2, "sound": "minecraft:block.powder_snow.break", "volume": 3.0, "pitch": 0.5},
            fx(1.2, "cold_wisp", bone="root", ground=1, ring=2.0, count=40, speed=0.18, up=0.02)],
        "raise": [
            {"t": 0.4, "sound": "minecraft:entity.skeleton.ambient", "volume": 2.0, "pitch": 0.5},
            {"t": 1.3, "sound": "minecraft:block.bone_block.break", "volume": 3.0, "pitch": 0.5},
            fx(1.3, "bone_dust", **{"from": "foot"}, ground=1, ring=1.0, count=24, speed=0.14, up=0.06),
            fx(1.3, "grave_fire", **{"from": "lantern"}, count=8, spread=0.2, speed=0.06)],
        "ossuary": [
            fx([0.2, 1.0], "grave_fire", every=0.1, **{"from": "lantern"}, count=2, spread=0.2, up=0.04),
            {"t": 1.0, "sound": "minecraft:entity.skeleton.hurt", "volume": 2.5, "pitch": 0.5},
            fx(1.5, "bone_dust", **{"from": "hands"}, count=16, spread=0.4, up=0.1)],
        "wail": [
            {"t": 0.2, "sound": "minecraft:entity.vex.charge", "volume": 2.0, "pitch": 0.5},
            fx([0.3, 0.9], "cold_wisp", every=0.1, **{"from": "face"}, count=2, spread=0.1, speed=-0.02),
            {"t": 1.4, "sound": "minecraft:entity.ghast.scream", "volume": 3.0, "pitch": 0.4},
            fx(1.4, "cold_wisp", bone="root", ground=1, ring=1.6, count=50, speed=0.22, up=0.03)],
        "dissolve": [
            {"t": 0.0, "sound": "minecraft:block.soul_sand.break", "volume": 3.0, "pitch": 0.4},
            fx([0.2, 1.5], "bone_dust", every=0.1, bone="root", ground=1, ring=1.2, count=10, speed=0.08, up=0.04),
            fx([0.2, 1.5], "grave_fire", every=0.15, **{"from": "ribs"}, count=4, spread=0.4, up=0.03)],
        "reform": [
            fx([0.0, 1.4], "bone_dust", every=0.1, bone="root", ground=1, ring=-1.6, count=8, speed=0.08, up=0.06),
            {"t": 1.4, "sound": "minecraft:entity.skeleton.ambient", "volume": 2.5, "pitch": 0.5},
            fx(2.0, "grave_fire", **{"from": "face"}, count=10, spread=0.2, up=0.04)],
        "unmade": [
            {"t": 0.9, "sound": "minecraft:entity.skeleton.death", "volume": 3.0, "pitch": 0.5},
            fx(1.5, "bone_dust", bone="root", ground=1, ring=1.2, count=30, speed=0.12, up=0.08)],
        "rollcall": (
            [{"t": 0.2, "sound": "minecraft:item.book.page_turn", "volume": 2.0, "pitch": 0.5}]
            + [e for t in BEATS for e in (
                {"t": t, "sound": "minecraft:block.note_block.basedrum", "volume": 3.0, "pitch": 0.5},
                fx(t, "grave_fire", **{"from": "register"}, count=4, spread=0.1, up=0.05))]),
        "entomb": [
            {"t": 0.2, "sound": "minecraft:block.soul_fire.ambient", "volume": 2.0, "pitch": 0.5},
            fx(1.0, "bone_dust", **{"from": "foot"}, ground=1, ring=0.8, count=12, speed=0.08)],
        "death": [
            {"t": 0.0, "sound": "minecraft:entity.skeleton.death", "volume": 3.0, "pitch": 0.4},
            fx([0.0, 1.2], "grave_fire", every=0.1, **{"from": "face"}, count=2, spread=0.1, up=0.05),
            {"t": 2.4, "sound": "minecraft:block.wool.fall", "volume": 3.0, "pitch": 0.5},
            fx([2.4, 4.8], "bone_dust", every=0.3, bone="root", ground=1, ring=1.4, count=6, speed=0.04, up=0.05)],
    },
}


import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)


def finishers(clips: dict) -> tuple[dict, dict]:
    """Entomb as its own four beats (DreadLichFinisher: seize 10, kill 6, #3157): the lid raised (the mark), dragging
    them under (the seize, held), the lid shut on them (the kill) and, broken, the reform's recoil."""
    return fin.chain(clips, mark=("entomb", 0.0, 0.5), seize=("entomb", 0.5, 1.0), kill=("entomb", 1.0, 1.6),
                     kill_impact=1.3, grip=("arm_r", "forearm_r"), release=fin.at(clips["reform"], 0.3),
                     broken=("reform", 0.0, 1.0), labels=("the lid drags them under", "the lid shuts"))


def main() -> None:
    made, windows = finishers(CHOREO["clips"])
    CHOREO["clips"].update(made)
    EFFECTS["clips"] = fin.with_windows(EFFECTS["clips"], windows)
    for name, data in (("dread_lich.choreo.json", CHOREO), ("dread_lich.effects.json", EFFECTS)):
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    main()
