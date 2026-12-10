#!/usr/bin/env python3
"""Helpers for a boss's own projectiles (Ian, 2026-12-03: "every boss that fires projectiles needs its own
projectiles"): each is a small box model drafted by ``boss_drafts/<model>_rig.py``, which writes its drafts with
``write`` and lists the model in ``bosses.py``'s ``SHOTS`` under its boss, whose palette ramps it is painted from.

    from shot_rig import bone, write, key

In game Exile Frontier's ``BossShot`` flies it and ``BossShotRenderer`` draws it, centred on the entity's box and turned
so its front (-z, as every boss model faces) points along its flight. So a shot is modelled round the origin in model
pixels, its nose toward -z and whatever trails it toward +z, and kept about as big as its hitbox. Its one clip is
``flight``, a loop it plays the whole way (a crust that rolls, a drop that quivers, a splinter that spins). A shot with
more than one look keeps each under a bone ``look_<n>`` (``look_0`` first); the entity's look picks the one shown.
"""
from __future__ import annotations

import json
import os

Pose = dict


def bone(name: str, parent: str | None, cubes: list[dict], pivot=(0.0, 0.0, 0.0), rotation=None) -> dict:
    out: dict = {"name": name, "pivot": [round(float(c), 3) for c in pivot]}
    if parent:
        out["parent"] = parent
    if rotation is not None and any(abs(r) > 1e-9 for r in rotation):
        out["rotation"] = [round(float(r), 3) for r in rotation]
    if cubes:
        out["cubes"] = cubes
    return out


def key(t: float, pose: Pose, ease: str = "linear") -> dict:
    return {"t": t, "ease": ease, "pose": pose}


def write(here: str, model: str, bones: list[dict], materials: dict, flight: dict, springs: dict | None = None,
          effects: dict | None = None, bounds: float = 2) -> None:
    """Writes ``<model>.geo.json`` (culling bounds ``bounds`` blocks across round the origin: 2 unless the shot is
    longer, as a girder is), ``<model>.materials.json`` (its bones' looks, added to its boss's),
    ``<model>.choreo.json`` (its looping ``flight`` clip: length and keys or tracks) and, given ``effects``,
    ``<model>.effects.json``: what the ``flight`` clip throws off each loop (a trail from its boss's particle set), in
    ``anim_fx.py``'s form. ``BossShot`` plays them through ``BossFx``; the splash where it lands is its entity's."""
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.exile_frontier.{model}", "texture_width": 64, "texture_height": 64,
                        "visible_bounds_width": bounds, "visible_bounds_height": bounds, "visible_bounds_offset": [0, 0, 0]},
        "bones": bones}]}
    choreo = {"model": model, "fps": 20, "springs": springs or {}, "clips": {"flight": {"loop": True, **flight}}}
    files = [(".geo.json", geo), (".materials.json", materials), (".choreo.json", choreo)]
    if effects:
        files.append((".effects.json", effects))
    for suffix, data in files:
        with open(os.path.join(here, model + suffix), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", model + suffix)
