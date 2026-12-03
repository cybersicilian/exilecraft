#!/usr/bin/env python3
"""Build the bosses' GeckoLib assets from their drafts: paint, retime to the music, and write them into the mod.

    python3 tools/textures/bosses.py [--check]

Each boss's draft lives in ``boss_drafts/`` (ChatGPT models it from a concept sheet and a brief, both kept there:
``<boss>_model_prompt.txt``): ``<boss>.geo.json``, ``<boss>.animation.json`` and ``<boss>.materials.json``, and optionally
``<model>.choreo.json``, key poses that ``anim.py`` bakes into clips replacing the draft's of the same name. This
paints every model with ``geo_paint.paint`` (HD skin, ``skin.py``), retimes clips whose music was not the brief's
(``RETIME``: every keyframe time scaled, so a summon drafted on 0.5 s beats lands on the boss theme's own), splits a
draft's animations by model (``animation.<model>.<clip>`` goes to ``<model>.animation.json``), and writes
``geo/entity``, ``animations/entity`` and ``textures/entity`` under Exile Frontier's assets, where GeckoLib's
``DefaultedEntityGeoModel`` looks.
"""
from __future__ import annotations

import copy
import json
import os
import sys

import numpy as np

from anim import bake
from entity_sheet import main
from geo_paint import paint

HERE = os.path.dirname(os.path.abspath(__file__))
DRAFTS = os.path.join(HERE, "boss_drafts")
ASSETS = os.path.join(HERE, "..", "..", "mods", "exile-frontier", "src", "main", "resources", "assets", "exile_frontier")
# boss: the models its draft holds (the boss's own first), sharing its materials and animation file.
BOSSES = {"slag_regent": ["slag_regent"], "gale_orrery": ["gale_orrery", "orrery_planet", "loose_storm"]}
# (model, clip): factor every keyframe time is scaled by, for a drafted clip whose music was not the brief's. Clips
# authored in a choreography (below) are written on their own beat and need none.
RETIME: dict[tuple[str, str], float] = {}


def retimed(clip: dict, factor: float) -> dict:
    out = copy.deepcopy(clip)
    out["animation_length"] = round(clip["animation_length"] * factor, 4)
    for channels in out.get("bones", {}).values():
        for name, frames in list(channels.items()):
            if isinstance(frames, dict) and "vector" not in frames:
                channels[name] = {f"{float(t) * factor:.4f}": v for t, v in frames.items()}
    return out


def text(data: dict) -> str:
    return json.dumps(data, indent=1) + "\n"


def outputs() -> dict[str, np.ndarray | str]:
    out: dict[str, np.ndarray | str] = {}
    for boss, models in BOSSES.items():
        with open(os.path.join(DRAFTS, boss + ".materials.json")) as f:
            materials = json.load(f)
        with open(os.path.join(DRAFTS, boss + ".animation.json")) as f:
            anims = json.load(f)

        for model in models:
            with open(os.path.join(DRAFTS, model + ".geo.json")) as f:
                source = json.load(f)
            _, base, glow = paint(source["minecraft:geometry"][0], materials, 2)
            out[os.path.join(ASSETS, "geo", "entity", model + ".geo.json")] = text(source)
            out[os.path.join(ASSETS, "textures", "entity", model + ".png")] = base
            out[os.path.join(ASSETS, "textures", "entity", model + "_glowmask.png")] = glow
            prefix = f"animation.{model}."
            clips = {}
            for name, clip in anims["animations"].items():
                if name.startswith(prefix):
                    factor = RETIME.get((model, name[len(prefix):]))
                    clips[name] = retimed(clip, factor) if factor else clip
            choreo_path = os.path.join(DRAFTS, model + ".choreo.json")
            if os.path.exists(choreo_path):
                with open(choreo_path) as f:
                    clips.update(bake(json.load(f), source["minecraft:geometry"][0]))  # key poses win over the draft
            out[os.path.join(ASSETS, "animations", "entity", model + ".animation.json")] = text(
                {"format_version": anims.get("format_version", "1.8.0"), "animations": clips})
    return out


if __name__ == "__main__":
    for sub in ("geo", "animations", "textures"):
        os.makedirs(os.path.join(ASSETS, sub, "entity"), exist_ok=True)
    sys.exit(main(__doc__, outputs))
