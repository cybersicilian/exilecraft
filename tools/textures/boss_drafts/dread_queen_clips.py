#!/usr/bin/env python3
"""The Dread Queen's clips and her riders' (docs/bosses/29-dread-queen.md § Animations) and what each throws off, for
``dread_queen_rig.py``.

    python3 tools/textures/boss_drafts/dread_queen_clips.py
        writes dread_queen.choreo.json, dread_rider.choreo.json and their .effects.json

She holds court seated: her body sits back into the throne and her gown folds over her lap. ``descend`` stands her and
walks her down off the dais, after which she fights on foot (``walk``). The throne is a bone of her model that stays
where it stands. The skull swings off the staff's crook as a pendulum; the gown's tiers trail on springs. Each rider
walks, gallops a lane in ``charge``, falls in ``unseat``, and the pole is lifted again in ``reraise``.

Impact frames are the server's: the sweep lands at 1.1 s (22 ticks), the crown bolt leaves the skull at 1.0 s (20),
the thralls rise at 1.2 s (24), the charge sets off at 1.3 s (26), the knight hits the ground at 1.0 s (20).

Axes are GeckoLib's degrees as ``geo_preview.rot`` draws them: +X swings a hanging limb back, -X forward and up; a left
limb swings out with -Z, a right one with +Z; +Y turns her front toward her right.
"""
from __future__ import annotations

import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))


def key(t: float, ease: str | None = None, *base: dict | None, **pose) -> dict:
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


SEATED = dict(body=at([-6, 0, 0], [0, -12, 8]), staff=[66, 0, 0], gown_mid=[-70, 0, 0], gown_hem=[40, 0, 0], train=[20, 0, 0],
              arm_l=[-30, 0, -6], forearm_l=[-30, 0, 0], arm_r=[-20, 0, 6], forearm_r=[-40, 0, 0])
STANDING = dict(body=at([0, 0, 0], [0, 0, 0]))
# Walking, she carries the sword point up and the staff off the floor, so neither drags.
CARRY = dict(arm_l=[-16, 0, 0], forearm_l=[-22, 0, 0], staff=at([32, 0, 0], [0, 5, 0]), arm_r=[-16, 0, 6], forearm_r=[-30, 0, 0])

QUEEN: dict[str, dict] = {
    "idle": {"length": 3.0, "loop": True, "keys": [
        key(0.0, None, SEATED), key(1.5, "in_out", SEATED, head=[-4, 6, 0], body=at([-10, 0, 0], [0, -11.2, 8]), arm_l=[-33, 0, -7], arm_r=[-23, 0, 7]),
        key(3.0, "in_out", SEATED)]},
    "walk": {"length": 2.0, "loop": True, "keys": [
        key(0.0, body=[0, 4, 0], **{**CARRY, "arm_l": [-24, 0, 0]}, root=at(position=[0, 0, 0])),
        key(0.5, "in_out", body=[0, 0, 2], **CARRY, root=at(position=[0, 0.8, 0])),
        key(1.0, "in_out", body=[0, -4, 0], **{**CARRY, "arm_l": [-10, 0, 0]}, root=at(position=[0, 0, 0])),
        key(1.5, "in_out", body=[0, 0, -2], **CARRY, root=at(position=[0, 0.8, 0])),
        key(2.0, "in_out", body=[0, 4, 0], **{**CARRY, "arm_l": [-24, 0, 0]}, root=at(position=[0, 0, 0]))]},
    "rise": {"length": 4.5, "loop": False, "keys": [
        key(0.0, None, SEATED, head=[30, 0, 0], neck=[10, 0, 0]),
        key(2.5, "in_out", SEATED, head=[20, 0, 0], neck=[6, 0, 0]),
        key(3.5, "out", SEATED, head=[-10, 0, 0]),
        key(4.5, "in_out", None, SEATED)],
        "marks": [{"t": 3.5, "note": "her eyes open"}]},
    "descend": {"length": 3.0, "loop": False, "keys": [
        key(0.0, None, SEATED),
        key(1.0, "in_out", SEATED, body=at([10, 0, 0], [0, -8, 4]), arm_l=[-20, 0, -10], arm_r=[-20, 0, 10]),
        key(1.8, "out", None, STANDING, head=[-6, 0, 0]),
        key(3.0, "in_out", None, STANDING)],
        "marks": [{"t": 1.8, "note": "she stands; the throne cracks"}]},
    "review": {"length": 7.0, "loop": False, "keys": [
        key(0.0), key(1.0, "in_out", arm_l=[-150, 0, -10], head=[-12, 0, 0]),
        key(6.0, arm_l=[-150, 0, -10], head=[-12, 0, 0]), key(7.0, "in_out")],
        "marks": [{"t": 1.0, "note": "every standard flies"}]},
    "death": {"length": 5.5, "loop": "hold", "keys": [
        key(0.0),
        key(1.0, "in_out", head=[-24, 0, 0], arm_l=[-30, 0, -30], arm_r=[-30, 0, 30], crown=at([0, 0, 0], [0, 0, 0])),
        key(2.2, "in", body=at([30, 0, 0], [0, -14, 0]), head=[30, 0, 0], crown=at([60, 0, 30], [6, -40, -8])),
        key(5.5, "in", body=at([40, 0, 0], [0, -18, 0]), head=[34, 0, 0], arm_l=[20, 0, -20], arm_r=[20, 0, 20],
            crown=at([90, 0, 60], [8, -50, -10]))],
        "marks": [{"t": 2.2, "note": "the crown falls"}]},
}



def twist(base: dict, yaw: float, pitch: float = 0.0) -> dict:
    """Her body turned ``yaw`` and leant ``pitch`` from ``base``'s, where ``base`` sets it (seated, she sits lower)."""
    body = base.get("body", {})
    rot = body.get("rotation", [0, 0, 0])
    return at([rot[0] + pitch, yaw, 0], body.get("position", [0, 0, 0]))


def blows(base: dict) -> dict[str, dict]:
    """Her blows keyed on ``base``: SEATED on the throne, STANDING off it (phase three). Each leaves its idle and comes
    back to it, with a wind-up of at least 0.8 s, a fast eased blow on the mark, an overshoot and a settle."""
    return {
        "sweep": {"length": 1.8, "loop": False, "keys": [
            key(0.0, None, base),
            key(0.8, "in_out", base, arm_r=[-84, 0, -40], forearm_r=[-48, 0, 0], body=twist(base, -22, -4)),
            key(0.9, "in_out", base, arm_r=[-86, 0, -46], forearm_r=[-52, 0, 0], body=twist(base, -24, -4)),
            key(1.1, "in_cubic", base, arm_r=[-70, 0, 70], forearm_r=[0, 0, 0], body=twist(base, 28, 4)),
            key(1.3, "out", base, arm_r=[-60, 0, 84], forearm_r=[-6, 0, 0], body=twist(base, 34, 5)),
            key(1.8, "in_out", None, base)],
            "marks": [{"t": 1.1, "note": "the sword's arc lands"}]},
        "bolt_windup": {"length": 1.5, "loop": False, "keys": [
            key(0.0, None, base),
            key(0.85, "in_out", base, arm_l=[-80, 0, -10], forearm_l=[-10, 0, 0], head=[-10, 0, 0], body=twist(base, 6, -3)),
            key(1.0, "in_cubic", base, arm_l=[-50, 0, 0], forearm_l=[-30, 0, 0], head=[2, 0, 0], body=twist(base, -4, 3)),
            key(1.15, "out", base, arm_l=[-44, 0, 2], forearm_l=[-34, 0, 0], head=[4, 0, 0], body=twist(base, -6, 4)),
            key(1.5, "in_out", None, base)],
            "marks": [{"t": 1.0, "note": "the crown bolt leaves the skull"}]},
        "command": {"length": 1.8, "loop": False, "keys": [
            key(0.0, None, base),
            key(0.9, "in_out", base, arm_r=[-30, 0, 10], head=[-8, 0, 0], body=twist(base, 0, -4)),
            key(1.2, "in_cubic", base, arm_r=[-95, 0, 0], forearm_r=[0, 0, 0], head=[4, 0, 0], body=twist(base, 0, 4)),
            key(1.4, "out", base, arm_r=[-100, 0, -2], forearm_r=[-4, 0, 0], head=[5, 0, 0], body=twist(base, 0, 5)),
            key(1.8, "in_out", None, base)],
            "marks": [{"t": 1.2, "note": "she points: the thralls climb, or her reach runs"}]},
        # A rider unseated, or a part struck off her: she reels back, her head thrown back, and draws herself up.
        "stagger": {"length": 2.0, "loop": False, "keys": [
            key(0.0, None, base),
            key(0.15, "out", base, head=[-20, 10, 0], arm_l=[-20, 0, -30], arm_r=[-24, 0, 30], body=twist(base, 10, -10)),
            key(0.6, "in_out", base, head=[-12, -4, 0], arm_l=[-16, 0, -20], arm_r=[-20, 0, 20], body=twist(base, -4, -7)),
            key(1.4, "in_out", base, head=[-4, 0, 0], body=twist(base, 0, -2)),
            key(2.0, "in_out", None, base)]},
        # Knighted, her finisher: the sword rises with a spent player on it (1.0 s, the seize), is held over the court,
        # then lowered and the player let fall on the dais.
        "knight": {"length": 3.0, "loop": False, "keys": [
            key(0.0, None, base),
            key(0.5, "in_out", base, arm_r=[-60, 0, 10], forearm_r=[-30, 0, 0], body=twist(base, 0, -4)),
            key(1.0, "out", base, arm_r=[-165, 0, 10], forearm_r=[-10, 0, 0], head=[-14, 0, 0], body=twist(base, 0, 3)),
            key(2.4, "in_out", base, arm_r=[-160, 0, 12], forearm_r=[-12, 0, 0], head=[-12, 0, 0], body=twist(base, 0, 2)),
            key(3.0, "in_out", None, base)],
            "marks": [{"t": 1.0, "note": "the player is held aloft"}]},
    }


QUEEN.update(blows(SEATED))
QUEEN.update({f"{n}_standing": c for n, c in blows(STANDING).items()})


def planted(clips: dict[str, dict]) -> None:
    """Her skirt is a child of her body, so a turned body would swing her lap off the throne (and her hips off her
    feet): wherever a key turns the body, the gown turns back by as much, and only her torso twists."""
    for clip in clips.values():
        for k in clip["keys"]:
            body = k.get("pose", {}).get("body")
            rot = body.get("rotation") if isinstance(body, dict) else body
            if rot and rot[1] and "gown" not in k["pose"]:
                k["pose"]["gown"] = [0, -rot[1], 0]


planted(QUEEN)
QUEEN["stand"] = {"length": 3.0, "loop": True, "keys": [
    key(0.0, None, STANDING), key(1.5, "in_out", STANDING, head=[-3, 6, 0], arm_r=[-6, 0, 4], body=twist(STANDING, 0, -1.5)),
    key(3.0, "in_out", None, STANDING)]}
# Her sword arm gone (a stump), she sweeps on the left with the staff's heel: a mirror of the sweep, 22 ticks.
QUEEN["sweep_left"] = {"length": 1.8, "loop": False, "keys": [
    key(0.0, None, STANDING),
    key(0.8, "in_out", STANDING, arm_l=[-70, 0, 40], forearm_l=[-25, 0, 0], body=twist(STANDING, 22, -4)),
    key(0.9, "in_out", STANDING, arm_l=[-72, 0, 46], forearm_l=[-28, 0, 0], body=twist(STANDING, 24, -4)),
    key(1.1, "in_cubic", STANDING, arm_l=[-70, 0, -70], forearm_l=[0, 0, 0], body=twist(STANDING, -28, 4)),
    key(1.3, "out", STANDING, arm_l=[-60, 0, -84], forearm_l=[-6, 0, 0], body=twist(STANDING, -34, 5)),
    key(1.8, "in_out", None, STANDING)],
    "marks": [{"t": 1.1, "note": "the staff's arc lands"}]}

GALLOP = 0.6
RIDER: dict[str, dict] = {
    "idle": {"length": 2.0, "loop": True, "keys": [
        key(0.0),
        key(1.0, "in_out", rider_horse=at([0, 0, 1.5], [0, 0.6, 0]), rider_neck=[-5, 0, 0], rider_head=[4, 0, 0],
            rider_knight=[0, 0, -1.5]),
        key(2.0, "in_out")],
        "waves": {"rider_neck": {"rotation": [4, 0, 0], "period": 1.0}}},
    "charge": {"length": GALLOP * 3, "loop": True, "keys": [
        k for i in range(3) for k in (
            key(GALLOP * i, "in_out", rider_leg_fl=[-40, 0, 0], rider_leg_fr=[-30, 0, 0], rider_leg_bl=[30, 0, 0],
                rider_leg_br=[40, 0, 0], rider_horse=at([-6, 0, 0], [0, 2, 0]), rider_pole=[-40, 0, 0]),
            key(GALLOP * i + GALLOP / 2, "in_out", rider_leg_fl=[30, 0, 0], rider_leg_fr=[40, 0, 0],
                rider_leg_bl=[-30, 0, 0], rider_leg_br=[-40, 0, 0], rider_horse=at([6, 0, 0], [0, 0, 0]),
                rider_pole=[-40, 0, 0]))] + [
        key(GALLOP * 3, "in_out", rider_leg_fl=[-40, 0, 0], rider_leg_fr=[-30, 0, 0], rider_leg_bl=[30, 0, 0],
            rider_leg_br=[40, 0, 0], rider_horse=at([-6, 0, 0], [0, 2, 0]), rider_pole=[-40, 0, 0])],
        "marks": [{"t": 0.0, "note": "the lane is ridden"}]},  # a loop: the gallop round the track and down a lane
    "shy": {"length": 0.8, "loop": False, "keys": [
        key(0.0),
        key(0.15, "out", rider_horse=at([-10, 6, 0], [0, 2, 2]), rider_neck=[-16, 0, 0], rider_head=[-10, 8, 0],
            rider_leg_fl=[-30, 0, 0], rider_leg_fr=[-24, 0, 0], rider_knight=at([8, 0, -6], [0, 0, 0])),
        key(0.4, "in_out", rider_horse=at([-4, -3, 0], [0, 1, 1]), rider_neck=[-6, 0, 0], rider_head=[-4, -4, 0],
            rider_leg_fl=[-10, 0, 0], rider_knight=at([-4, 0, 3], [0, 0, 0])),
        key(0.8, "in_out")]},
    "unseat": {"length": 1.6, "loop": "hold", "keys": [
        key(0.0),
        key(0.5, "out", rider_knight=at([0, 0, 30], [-4, 4, 0]), rider_pole=[0, 0, 40]),
        key(1.0, "in_cubic", rider_knight=at([0, 0, 85], [-18, -22, 0]), rider_pole=[0, 0, 4]),
        key(1.6, "out", rider_knight=at([0, 0, 90], [-20, -24, 0]), rider_pole=[0, 0, 0])],
        "marks": [{"t": 1.0, "note": "the knight is on the ground"}]},
    "reraise": {"length": 2.0, "loop": False, "keys": [
        key(0.0, rider_knight=at([0, 0, 90], [-20, -24, 0]), rider_pole=[0, 0, 0]),
        key(1.2, "in_out", rider_knight=at([0, 0, 20], [-6, 0, 0]), rider_pole=[0, 0, 30]),
        key(2.0, "out")],
        "marks": [{"t": 2.0, "note": "the standard is up"}]},
    "death": {"length": 3.0, "loop": "hold", "keys": [
        key(0.0),
        key(1.2, "in", rider_horse=at([0, 0, 0], [0, -8, 0]), rider_leg_fl=[-60, 0, 0], rider_leg_fr=[-60, 0, 0],
            rider_knight=at([20, 0, 0], [0, -4, 0])),
        key(3.0, "in", rider_horse=at([0, 0, 80], [0, -14, 0]), rider_knight=at([40, 0, 0], [0, -6, 0]))]},
}


def hobble(lame: str, sound: str) -> dict:
    """A three-legged walk (#3113): the broken foreleg ``lame`` is carried tucked, the sound one ``sound`` takes the
    whole fore end, so the horse dips onto it and throws its head up as it lands; the hind legs walk as they do."""
    carried = {f"rider_leg_{lame}": [-52, 0, 0], f"rider_shin_{lame}": [70, 0, 0]}
    return {"length": 1.2, "loop": True, "keys": [
        key(0.0, None, carried, **{f"rider_leg_{sound}": [-22, 0, 0]}, rider_leg_bl=[16, 0, 0], rider_leg_br=[-16, 0, 0],
            rider_horse=at([-2, 0, 0], [0, 1.0, 0]), rider_neck=[-10, 0, 0], rider_head=[-6, 0, 0]),
        key(0.45, "in_cubic", carried, **{f"rider_leg_{sound}": [10, 0, 0]}, rider_leg_bl=[-4, 0, 0],
            rider_leg_br=[4, 0, 0], rider_horse=at([5, 0, 0], [0, -1.6, 0]), rider_neck=[9, 0, 0],
            rider_head=[8, 0, 0], rider_knight=[4, 0, 0]),
        key(0.75, "out", carried, **{f"rider_leg_{sound}": [24, 0, 0]}, rider_leg_bl=[-16, 0, 0],
            rider_leg_br=[16, 0, 0], rider_horse=at([2, 0, 0], [0, -0.6, 0]), rider_neck=[2, 0, 0],
            rider_head=[2, 0, 0], rider_knight=[1, 0, 0]),
        key(1.2, "in_out", carried, **{f"rider_leg_{sound}": [-22, 0, 0]}, rider_leg_bl=[16, 0, 0],
            rider_leg_br=[-16, 0, 0], rider_horse=at([-2, 0, 0], [0, 1.0, 0]), rider_neck=[-10, 0, 0],
            rider_head=[-6, 0, 0])],
        "marks": [{"t": 0.45, "note": "the sound foreleg takes the weight"}]}


RIDER["hobble_left"] = hobble("fl", "fr")
RIDER["hobble_right"] = hobble("fr", "fl")


def choreo(model: str, clips: dict, hangs: dict, springs: dict) -> dict:
    return {"model": model, "fps": 20, "hangs": hangs, "springs": springs, "clips": clips,
            "_doc": f"The Dread Queen's {model} clips (docs/bosses/29-dread-queen.md). Written by dread_queen_clips.py."}


QUEEN_CHOREO = choreo("dread_queen", QUEEN, {"skull": {"damping": 1.3, "limit": 35, "grip": 3.0}},
                      {"gown_hem": {"driver": "gown_mid", "stiffness": 45, "damping": 5, "gain": 0.15, "limit": 12,
                                    "axes": [1, 0, 1]},
                       "train": {"driver": "gown_hem", "stiffness": 35, "damping": 5, "gain": 0.2, "limit": 15,
                                 "axes": [1, 0, 1]}})
RIDER_CHOREO = choreo("dread_rider", RIDER, {},
                      {"rider_cloth": {"driver": "rider_pole", "stiffness": 30, "damping": 4, "gain": 0.3, "limit": 25,
                                       "axes": [0, 1, 1]},
                       "rider_tail": {"driver": "rider_horse", "stiffness": 40, "damping": 5, "gain": 0.25,
                                      "limit": 20, "axes": [1, 0, 1]}})

P = "exile_frontier:dread_queen/"
QUEEN_FX = {
    "_doc": "What each of the Dread Queen's clips throws off (anim_fx.py bakes it in; BossFx plays it). Her own "
            "particles, exile_frontier:dread_queen/<name>. Written by dread_queen_clips.py.",
    "points": {"crown": {"crown_points": [0, 3, 0]}, "skull": {"skull_sockets": [0, 0, -1]},
               "sword": {"sword_blade": [0, -10, 0]}, "hem": {"gown_hem": [0, -10, 0]}},
    "clips": {
        "idle": [{"t": [0.0, 2.7], "every": 0.9, "particle": P + "crown_ash", "from": "crown", "count": 1,
                  "spread": 0.1, "up": 0.01}],
        "rise": [{"t": 0.2, "sound": "minecraft:block.deepslate.break", "volume": 3.0, "pitch": 0.5},
                 {"t": [0.2, 2.4], "every": 0.3, "particle": P + "banner_dust", "bone": "throne", "count": 4,
                  "spread": 1.2, "up": 0.03},
                 {"t": 3.5, "particle": P + "crown_ash", "from": "crown", "count": 12, "spread": 0.2, "up": 0.04},
                 {"t": 3.5, "sound": "minecraft:entity.evoker.prepare_summon", "volume": 2.5, "pitch": 0.6}],
        "sweep": [{"t": 0.3, "sound": "minecraft:item.armor.equip_netherite", "volume": 2.0, "pitch": 0.6},
                  {"t": [0.9, 1.3], "every": 0.05, "particle": P + "hoof_spark", "from": "sword", "count": 2,
                   "spread": 0.1},
                  {"t": 1.1, "sound": "minecraft:entity.player.attack.sweep", "volume": 2.5, "pitch": 0.6}],
        "bolt_windup": [{"t": [0.1, 0.9], "every": 0.1, "particle": P + "crown_ash", "from": "skull", "count": 2,
                         "spread": 0.1, "speed": -0.02},
                        {"t": 1.0, "sound": "minecraft:entity.evoker.cast_spell", "volume": 2.0, "pitch": 0.7}],
        "command": [{"t": 1.2, "sound": "minecraft:entity.evoker.prepare_summon", "volume": 2.5, "pitch": 0.5},
                    {"t": 1.2, "particle": P + "banner_dust", "bone": "root", "ground": 1, "ring": 3.0, "count": 30,
                     "speed": 0.06, "up": 0.08}],
        "descend": [{"t": 1.8, "sound": "minecraft:block.deepslate.break", "volume": 3.0, "pitch": 0.4},
                    {"t": 1.8, "particle": P + "banner_dust", "bone": "throne", "count": 30, "spread": 1.5,
                     "up": 0.05}],
        "review": [{"t": 1.0, "sound": "minecraft:event.raid.horn", "volume": 3.0, "pitch": 0.6}],
        "knight": [{"t": 1.0, "sound": "minecraft:item.trident.return", "volume": 2.5, "pitch": 0.5},
                   {"t": [1.0, 2.4], "every": 0.2, "particle": P + "crown_ash", "from": "sword", "count": 2,
                    "spread": 0.2}],
        "death": [{"t": 2.2, "sound": "minecraft:block.chain.fall", "volume": 3.0, "pitch": 0.5},
                  {"t": [0.0, 5.0], "every": 0.4, "particle": P + "crown_ash", "from": "crown", "count": 2,
                   "spread": 0.2, "up": 0.03}],
    },
}
RIDER_FX = {
    "_doc": "What each of the Dread Queen's riders' clips throws off. Written by dread_queen_clips.py.",
    "points": {"hooves": {"rider_shin_fl": [0, -8, 0], "rider_shin_fr": [0, -8, 0], "rider_shin_bl": [0, -8, 0],
                          "rider_shin_br": [0, -8, 0]},
               "cloth": {"rider_cloth": [0, -6, 0]}},
    "clips": {
        "charge": [{"t": [0.0, 1.5], "every": 0.3, "particle": P + "hoof_spark", "from": "hooves", "count": 2,
                    "spread": 0.1, "up": 0.05},
                   {"t": 0.0, "sound": "minecraft:entity.horse.gallop", "volume": 2.0, "pitch": 0.6}],
        "unseat": [{"t": 1.0, "sound": "minecraft:entity.iron_golem.damage", "volume": 2.0, "pitch": 0.7},
                   {"t": 1.0, "particle": P + "banner_dust", "from": "cloth", "count": 12, "spread": 0.4}],
        "reraise": [{"t": 2.0, "sound": "minecraft:item.armor.equip_chain", "volume": 2.0, "pitch": 0.6}],
    },
}


for _name in ("sweep", "bolt_windup", "command", "knight"):
    QUEEN_FX["clips"][_name + "_standing"] = QUEEN_FX["clips"][_name]
QUEEN_FX["clips"]["sweep_left"] = [dict(e, **({"from": "skull"} if e.get("from") == "sword" else {}))
                                   for e in QUEEN_FX["clips"]["sweep"]]


import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)


def finishers(clips: dict) -> tuple[dict, dict]:
    """Knighted as its own four beats (DreadQueenFinisher: seize 12, kill 24, #3157): the sword raised (the mark), the
    player lifted aloft on it (the seize, held), the dubbing stroke (the kill) and, broken, the sweep's recoil."""
    return fin.chain(clips, mark=("knight", 0.0, 0.4), seize=("knight", 0.4, 1.0), kill=("knight", 1.0, 3.0),
                     kill_impact=2.2, grip=("arm_r", "forearm_r"), release=fin.at(clips["sweep"], 0.5),
                     broken=("sweep", 0.0, 1.0), labels=("held aloft", "knighted"))


def finishers_standing(clips: dict) -> tuple[dict, dict]:
    """Knighted off the throne (#3113): the same four beats cut from ``knight_standing``, named ``*_standing``
    (DreadQueenEntity.finisherClip picks them once she has descended)."""
    made, windows = fin.chain(clips, mark=("knight_standing", 0.0, 0.4), seize=("knight_standing", 0.4, 1.0),
                              kill=("knight_standing", 1.0, 3.0), kill_impact=2.2, grip=("arm_r", "forearm_r"),
                              release=fin.at(clips["sweep_standing"], 0.5), broken=("sweep_standing", 0.0, 1.0),
                              labels=("held aloft", "knighted"))
    return ({k + "_standing": v for k, v in made.items()}, {k + "_standing": v for k, v in windows.items()})


def main() -> None:
    made, windows = finishers(QUEEN_CHOREO["clips"])
    made_standing, windows_standing = finishers_standing(QUEEN_CHOREO["clips"])
    made.update(made_standing)
    windows.update(windows_standing)
    QUEEN_CHOREO["clips"].update(made)
    QUEEN_FX["clips"] = fin.with_windows(QUEEN_FX["clips"], windows)
    for name, data in (("dread_queen.choreo.json", QUEEN_CHOREO), ("dread_rider.choreo.json", RIDER_CHOREO),
                       ("dread_queen.effects.json", QUEEN_FX), ("dread_rider.effects.json", RIDER_FX)):
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    main()
