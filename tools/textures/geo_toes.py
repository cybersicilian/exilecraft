#!/usr/bin/env python3
"""Feet that bend: toes (or a boot's toe cap) on a hinge at the ball of the foot, turned by what the foot is doing in
every clip rather than keyed by hand (Ian, 2026-12-16: "refine and improve all the boss models, especially those with
hand and toe joints").

``TOES[model]`` says where each foot's hinge is. ``hinge`` moves the cubes ahead of it onto ``*_toe`` bones before the
model is painted, so the drafts stay as drawn. ``flexed`` then reads each baked frame: while the ball of the foot is
near the floor and the heel has come up, the toes bend back to lie flat and the foot rolls over them; lifted clear,
they hang. A foot turned on its side or its back (a fall, a kneel) lets them relax. ``bosses.py`` and ``bake_clips.py``
call both, and ``bosses.py --skins`` gives a boss its toes without baking its clips again.
"""
from __future__ import annotations

import copy
import math
from dataclasses import dataclass

import numpy as np

from geo_grip import Rig
from geo_hands import frame_pose, thinned, times_of

HANG = 16.0  # how far they hang from a lifted foot
# The wounded gaits are stood on the floor by the server's lift (gait.py), not by the clip, so a foot's height in the file
# says nothing there: a foot the right way up in them is planted.
LIFTED = ("kneel_left", "kneel_right", "hobble_", "brace_", "crutch_")


@dataclass(frozen=True)
class Toes:
    """A foot's hinge: the foot bone, ``line`` (the file's z: cubes whose middle lies ahead of it are toes), the
    hinge's height, whether each toe has a joint of its own (else they bend as one cap) and whether a cube the line
    crosses is cut there (a boot's sole); ``lift`` is the most they bend back, degrees;
    ``tip`` adds a second joint ahead of each toe: how much narrower and lower than the toe it is, and its length."""
    foot: str
    line: float
    height: float = 1.0
    each: bool = False
    cut: bool = False
    lift: float = 55.0
    tip: tuple[float, float, float] | None = None


def pair(foot: str, *args, **kw) -> list[Toes]:
    return [Toes(f"{side}_{foot}", *args, **kw) for side in ("left", "right")]


TOES: dict[str, list[Toes]] = {
    "slag_regent": pair("foot", -7.0, 1.5, each=True, tip=(1.0, 1.0, 3.0)),
    "foundry_keeper": pair("boot", -2.5, 0.5, cut=True, lift=40.0),
    "archon": pair("boot", -1.5, 0.5, cut=True, lift=32.0),
    # Its walking legs, each with three iron toes.
    "mossback_engine": [Toes(f"leg_{s}{i}_foot", z - 4.5, 0.5, each=True) for s in "lr"
                        for i, z in ((2, -19.0), (3, 0.0), (4, 19.0))],
}


def toe_names(spec: Toes, n: int) -> list[str]:
    return [f"{spec.foot}_toe_{i}" for i in range(n)] if spec.each else [f"{spec.foot}_toe"]


def hinge(geo: dict, materials: dict, model: str) -> None:
    """Give ``model``'s feet their toe bones, in the foot's own material."""
    bones = geo["bones"]
    for spec in TOES.get(model, []):
        foot = next(b for b in bones if b["name"] == spec.foot)
        near, ahead = [], []
        for c in foot.get("cubes", []):
            z0, z1 = c["origin"][2], c["origin"][2] + c["size"][2]
            if spec.cut and z0 < spec.line < z1 and not c.get("rotation"):
                front, back = copy.deepcopy(c), copy.deepcopy(c)
                at = z0 + round((spec.line - z0) * 2) / 2  # both halves keep whole texels
                front["size"][2] = round(at - z0, 4)
                back["origin"][2], back["size"][2] = round(at, 4), round(z1 - at, 4)
                ahead.append(front)
                near.append(back)
            else:
                (ahead if (z0 + z1) / 2 < spec.line else near).append(c)
        if not ahead:
            raise SystemExit(f"toes: nothing of {model}'s {spec.foot} lies ahead of z {spec.line}")
        foot["cubes"] = near
        groups = [[c] for c in ahead] if spec.each else [ahead]
        at = bones.index(foot) + 1
        for name, cubes in zip(toe_names(spec, len(groups)), groups):
            lo = min(c["origin"][0] for c in cubes)
            hi = max(c["origin"][0] + c["size"][0] for c in cubes)
            bones.insert(at, {"name": name, "parent": spec.foot, "pivot": [(lo + hi) / 2, spec.height, spec.line],
                              "cubes": cubes})
            at += 1
            made = [name]
            if spec.tip:
                (x, y, z), (w, h, _) = cubes[0]["origin"], cubes[0]["size"]
                thin, low, long = spec.tip
                bones.insert(at, {"name": f"{name}_tip", "parent": name, "pivot": [(lo + hi) / 2, spec.height, z], "cubes": [
                    {"origin": [x + thin / 2, y, z - long], "size": [w - thin, h - low, long], "uv": [0, 0]}]})
                made.append(f"{name}_tip")
                at += 1
            if spec.foot in materials:
                materials.update({n: _worn(materials[spec.foot], spec.foot, n) for n in made})


def _worn(look: dict, foot: str, toe: str) -> dict:
    """The foot's material for its toe; a foot in its twin's skin (``same``) has toes in its twin's toes'."""
    return {**look, "same": look["same"] + toe[len(foot):]} if "same" in look else look


def smooth(u: float) -> float:
    u = min(1.0, max(0.0, u))
    return u * u * (3 - 2 * u)


def bend(m: np.ndarray, pivot: list[float], reach: float, lift: float, planted: bool = False) -> tuple[float, float]:
    """The turns (degrees on x, + toward the sole) of the toes and of their tips for a foot standing as ``m`` says: ``reach`` is the
    toes' length, ``lift`` the most they bend back, ``planted`` a foot known to stand."""
    ahead = m[:3, :3] @ np.array([0.0, 0.0, -1.0])
    dip = -math.degrees(math.asin(float(np.clip(ahead[1], -1.0, 1.0))))  # how far the foot points down
    level = smooth((float(m[1, 1]) - 0.25) / 0.35)  # 1 the right way up, 0 on its side or over
    height = float((m @ np.array([*pivot, 1.0]))[1]) - pivot[1]
    down = 1.0 if planted else 1.0 - smooth((height - 0.5) / reach)
    hang = HANG * (1.0 - down * level)
    return round(hang - level * down * min(lift, max(0.0, dip)), 2), round(hang * 1.5, 2)


def flexed(geo: dict, clips: dict, model: str) -> dict:
    """``clips`` (baked) with ``model``'s toes turned frame by frame."""
    specs = TOES.get(model)
    if not specs:
        return clips
    rig = Rig(geo)
    out = {}
    for name, clip in clips.items():
        clip = copy.deepcopy(clip)
        bones = clip.setdefault("bones", {})
        for spec in specs:
            toes = [b for b in geo["bones"] if b["name"].startswith(f"{spec.foot}_toe")]
            # A clip that moves nothing of this leg plays over one that does; keyed here it would hold the toes still.
            if not any(b in bones for b in rig.chain(spec.foot)[-3:]):
                for b in toes:
                    bones.pop(b["name"], None)
                continue
            reach = max(1.0, max(spec.line - c["origin"][2] for b in toes for c in b["cubes"]))
            turns = {f"{t:g}": bend(rig.matrix(frame_pose(clip, t), spec.foot), toes[0]["pivot"], reach, spec.lift,
                                     name.split(".")[-1].startswith(LIFTED))
                     for t in times_of(clip)}
            for b in toes:
                far = b["name"].endswith("_tip")
                bones[b["name"]] = {"rotation": thinned({k: [v[far], 0.0, 0.0] for k, v in turns.items()}, 0.4)}
        out[name] = clip
    return out
