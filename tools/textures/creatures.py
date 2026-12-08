#!/usr/bin/env python3
"""Build the remodelled mobs' GeckoLib assets from their drafts (docs/creatures.md): paint, unclip, write into Exile Core.

    python3 tools/textures/creatures.py [--check] [--only MODEL ...]

A remodel draws another mod's mob with our own model (Exile Core's ``remodel/Remodel``). Each one's draft lives in
``creature_drafts/``: ChatGPT draws a concept sheet (``<model>_prompt.txt`` -> ``<model>_raw.png``) and then models and
animates it from that sheet (``<model>_model_prompt.txt`` -> ``<model>.geo.json``, ``<model>.materials.json``,
``<model>.animation.json``, and the generator it wrote). This paints every model with ``geo_paint.paint`` at one texel
a model pixel (vanilla mobs' density, so a rat stands beside a fox without looking out of place), once per variant
(``VARIANTS``: the same UVs with materials swapped), stands flush faces apart (``geo_zfight.py``), turns clips so no
part passes through another (``geo_unclip.py``), and writes ``geo/entity/remodel``, ``animations/entity/remodel`` and
``textures/entity/remodel/<model>_<variant>.png`` under Exile Core's assets.
"""
from __future__ import annotations

import copy
import json
import os
import sys

import numpy as np

from entity_sheet import main
from geo_paint import paint
from geo_unclip import still, unclip
from geo_zfight import separate

HERE = os.path.dirname(os.path.abspath(__file__))
DRAFTS = os.path.join(HERE, "creature_drafts")
ASSETS = os.path.join(HERE, "..", "..", "mods", "exile-core", "src", "main", "resources", "assets", "exile_core")
# model: variant -> ramp swaps. The variant names are the mob's own (Naturalist's rat_variant/*.json), so the game finds
# the skin by the variant the mob carries; the first is Remodel's fallback.
VARIANTS: dict[str, dict[str, dict[str, str]]] = {
    "rat": {"brown": {}, "black": {"rat_fur": "rat_fur_black", "rat_belly": "rat_fur_black"},
            "white": {"rat_fur": "rat_fur_white", "rat_belly": "rat_fur_white", "ink": "rat_eye_albino"}},
}
ONLY: list[str] = []


def text(data: dict) -> str:
    return json.dumps(data, indent=1) + "\n"


def thinned(clips: dict, places: int = 2, tol: float = 0.02) -> dict:
    """The clips with values rounded and every key dropped that lies on the line between its neighbours (GeckoLib
    interpolates linearly between keys): a draft sampled every 0.05 s keeps only the keys its curves need."""
    out = copy.deepcopy(clips)
    for clip in out.values():
        for channels in clip.get("bones", {}).values():
            for name, frames in list(channels.items()):
                if not isinstance(frames, dict) or "vector" in frames:
                    continue
                keys = sorted((float(t), [round(float(x), places) for x in (v if isinstance(v, list) else v["post"])])
                              for t, v in frames.items() if isinstance(v, list) or "post" in v)
                if len(keys) != len(frames):
                    continue  # a key shape we don't read: keep the channel as drafted
                kept = [keys[0]]
                for i in range(1, len(keys) - 1):
                    (t0, a), (t1, b), (t2, c) = kept[-1], keys[i], keys[i + 1]
                    f = (t1 - t0) / (t2 - t0)
                    if any(abs(a[j] + (c[j] - a[j]) * f - b[j]) > tol for j in range(3)):
                        kept.append(keys[i])
                kept.append(keys[-1])
                channels[name] = {f"{t:.2f}".rstrip("0").rstrip(".") if t else "0.0": v for t, v in kept}
    return out


def outputs() -> dict[str, np.ndarray | str]:
    out: dict[str, np.ndarray | str] = {}
    for model, variants in VARIANTS.items():
        if ONLY and model not in ONLY:
            continue
        with open(os.path.join(DRAFTS, model + ".geo.json")) as f:
            source = json.load(f)
        with open(os.path.join(DRAFTS, model + ".materials.json")) as f:
            materials = json.load(f)
        with open(os.path.join(DRAFTS, model + ".animation.json")) as f:
            anims = json.load(f)
        geo = source["minecraft:geometry"][0]
        for variant, swap in variants.items():
            looks = {b: {**spec, "material": swap.get(spec.get("material", ""), spec.get("material"))}
                     for b, spec in materials.items()}
            _, base, _ = paint(copy.deepcopy(geo), looks, 1, 32)
            out[os.path.join(ASSETS, "textures", "entity", "remodel", f"{model}_{variant}.png")] = base
        paint(geo, materials, 1, 32)  # the UVs every variant shares, on the model itself
        separate(geo)  # flush faces at joints stand apart, so they don't flicker
        clips, turned = unclip(geo, thinned(anims["animations"]), still(geo, materials))
        for clip, frames in turned.items():
            print(f"{model} {clip}: {frames} frames turned clear of itself", file=sys.stderr)
        out[os.path.join(ASSETS, "geo", "entity", "remodel", model + ".geo.json")] = text(source)
        out[os.path.join(ASSETS, "animations", "entity", "remodel", model + ".animation.json")] = text(
            {"format_version": anims.get("format_version", "1.8.0"), "animations": clips})
    return out


if __name__ == "__main__":
    while "--only" in sys.argv:
        at = sys.argv.index("--only")
        ONLY.append(sys.argv[at + 1])
        del sys.argv[at:at + 2]
    for sub in ("geo", "animations", "textures"):
        os.makedirs(os.path.join(ASSETS, sub, "entity", "remodel"), exist_ok=True)
    sys.exit(main(__doc__, outputs))
