#!/usr/bin/env python3
"""Build the remodelled mobs' GeckoLib assets from their drafts (docs/creatures.md): paint, unclip, write into Exile Core.

    python3 tools/textures/creatures.py [--check] [--only MODEL ...]

A remodel draws another mod's mob with our own model (Exile Core's ``remodel/Remodel``). Each one's draft lives in
``creature_drafts/``: ChatGPT draws a concept sheet (``<model>_prompt.txt`` -> ``<model>_raw.png``) and then models and
animates it from that sheet (``<model>_model_prompt.txt``, written by ``creature_drafts/briefs.py``), leaving:

- ``<model>.geo.json``, ``<model>.materials.json``, ``<model>.animation.json`` and the generator that wrote them;
- ``<model>.ramps.json``: the ramps it fitted to its own sheet (``{"<model>_fur": ["hex", ...]}``, darkest first), merged
  into ``palette.json`` before painting (``--check`` only reports them missing);
- ``<model>.variants.json``: ``{variant: {"swap": {ramp: other ramp}, "decals": {bone: {"image": png, "faces":
  ["top", ...], "mirror": bool}}}}``, one skin per variant. A decal is a picture ChatGPT drew (a butterfly's wing),
  fitted onto the named bone's first cube's top and bottom faces: area-resampled to the face, its magenta background
  cut out (the game draws cut-out texels as holes, so a flat wing takes the picture's outline), its colours reduced to
  a few. The picture is drawn as seen from above with the mob's front at the top, so +x is its right; ``mirror``
  flips it left to right for the other side's bone. Box UV keeps the back at the top of both faces' regions, with u
  along +x (vanilla ``ModelPart.Cube``), so the picture goes on upside down; seen from below, the underside then shows
  the same pattern mirrored, as a thin wing does.

This paints every variant with ``geo_paint.paint`` at one texel a model pixel (vanilla mobs' density, so a rat stands
beside a fox without looking out of place), writes a ``_glowmask`` where any bone glows, stands flush faces apart
(``geo_zfight.py``), thins the drafted clips and turns them so no part passes through another (``geo_unclip.py``), and
writes ``geo/entity/remodel``, ``animations/entity/remodel`` and ``textures/entity/remodel/<model>_<variant>.png``
under Exile Core's assets.
"""
from __future__ import annotations

import copy
import glob
import json
import os
import sys

import numpy as np
from PIL import Image

from entity_sheet import main, regions
from geo_paint import paint
from geo_unclip import still, unclip
from geo_zfight import separate

HERE = os.path.dirname(os.path.abspath(__file__))
DRAFTS = os.path.join(HERE, "creature_drafts")
PALETTE = os.path.join(HERE, "palette.json")
ASSETS = os.path.join(HERE, "..", "..", "mods", "exile-core", "src", "main", "resources", "assets", "exile_core")
ONLY: list[str] = []
MAGENTA = np.array([255, 0, 255])


def load(name: str) -> dict:
    with open(os.path.join(DRAFTS, name)) as f:
        return json.load(f)


def text(data: dict) -> str:
    return json.dumps(data, indent=1) + "\n"


def models() -> list[str]:
    """Every draft that is ready to build: a model with its variants file."""
    found = sorted(os.path.basename(p)[:-len(".variants.json")] for p in glob.glob(os.path.join(DRAFTS, "*.variants.json")))
    return [m for m in found if os.path.exists(os.path.join(DRAFTS, m + ".geo.json")) and (not ONLY or m in ONLY)]


def merge_ramps(check: bool) -> list[str]:
    """Adds each draft's fitted ramps to palette.json (one ramp a line, as it is kept); returns those missing or changed."""
    with open(PALETTE) as f:
        data = json.load(f)
    want = {}
    for model in models():
        if os.path.exists(os.path.join(DRAFTS, model + ".ramps.json")):
            want.update(load(model + ".ramps.json"))
    stale = [k for k, v in want.items() if data["ramps"].get(k) != v]
    if stale and not check:
        data["ramps"].update({k: want[k] for k in stale})
        lines = ",\n".join(f"    {json.dumps(k)}: {json.dumps(v)}" for k, v in data["ramps"].items())
        with open(PALETTE, "w") as f:
            f.write("{\n  \"_doc\": " + json.dumps(data["_doc"]) + ",\n  \"ramps\": {\n" + lines + "\n  }\n}\n")
        print("palette: added or changed", ", ".join(stale))
        return []
    return stale


def fitted(image: str, w: int, h: int, colours: int = 8) -> np.ndarray:
    """A drawn picture fitted to a w x h face: cropped to what is not background, area-resampled, background cut out,
    colours reduced."""
    src = np.asarray(Image.open(os.path.join(DRAFTS, image)).convert("RGB")).astype(np.int32)
    key = np.abs(src - MAGENTA).sum(-1) < 120
    ys, xs = np.nonzero(~key)
    src = src[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    key = key[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    rgb = Image.fromarray(np.where(key[..., None], 0, src).astype(np.uint8)).resize((w, h), Image.BOX)
    cover = np.asarray(Image.fromarray(((~key) * 255).astype(np.uint8)).resize((w, h), Image.BOX)) / 255.0
    rgb = np.asarray(rgb).astype(np.float64) / np.maximum(cover[..., None], 1e-6)  # undo the background's darkening
    small = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8)).quantize(colours, Image.Quantize.MEDIANCUT)
    out = np.zeros((h, w, 4), dtype=np.uint8)
    out[..., :3] = np.asarray(small.convert("RGB"))
    out[..., 3] = np.where(cover >= 0.5, 255, 0)
    return out


def decal(base: np.ndarray, geo: dict, bone: str, spec: dict) -> None:
    """Paints the picture over the faces of the bone's first cube, at the uv it was painted at."""
    cube = next(b for b in geo["bones"] if b["name"] == bone)["cubes"][0]
    w, h, d = (int(round(s)) for s in cube["size"])
    u, v = (int(round(x)) for x in cube["uv"])
    for face in spec.get("faces", ["top", "bottom"]):
        x, y, fw, fh = regions((u, v, w, h, d))[face]
        if fw and fh:
            pic = fitted(spec["image"], fw, fh)[::-1]  # front at the top of the picture, back at the region's
            if spec.get("mirror"):
                pic = pic[:, ::-1]
            base[y:y + fh, x:x + fw] = pic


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
    tex = os.path.join(ASSETS, "textures", "entity", "remodel")
    for model in models():
        source, materials = load(model + ".geo.json"), load(model + ".materials.json")
        anims = load(model + ".animation.json")
        geo = source["minecraft:geometry"][0]
        for variant, spec in load(model + ".variants.json").items():
            swap = spec.get("swap", {})
            looks = {b: {**m, "material": swap.get(m.get("material", ""), m.get("material"))} for b, m in materials.items()}
            painted, base, glow = paint(copy.deepcopy(geo), looks, 1, 32, form=False)
            for bone, d in spec.get("decals", {}).items():
                decal(base, painted, bone, d)
            out[os.path.join(tex, f"{model}_{variant}.png")] = base
            if glow[..., 3].any():
                out[os.path.join(tex, f"{model}_{variant}_glowmask.png")] = glow
        paint(geo, materials, 1, 32, form=False)  # the UVs every variant shares, on the model itself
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
    missing = merge_ramps("--check" in sys.argv)
    if missing:
        print("stale: palette.json lacks", ", ".join(missing))
        sys.exit(1)
    for sub in ("geo", "animations", "textures"):
        os.makedirs(os.path.join(ASSETS, sub, "entity", "remodel"), exist_ok=True)
    sys.exit(main(__doc__, outputs))
