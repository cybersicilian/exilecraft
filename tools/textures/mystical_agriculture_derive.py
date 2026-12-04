"""Derive the per-crop part of mystical_agriculture.json (run once, then the build is self-contained).

For each Mystical Agriculture resource crop: its material kind (the emblem on its grist and the shape of its
head) and a 7-shade ramp. The ramp's colour source is the material's own vanilla texture where there is one;
for modded materials, MA's essence sprite is sampled as a colour source only (palette, never pixels), then
sprite_kit.ramp_from_rgb caps saturation and compresses extremes. Kinds come from matching MA's essence
silhouettes against its templates, with the hand overrides below.

    uv run --with pillow --with numpy python3 tools/textures/mystical_agriculture.py --derive <MA assets dir>
"""
from __future__ import annotations

import colorsys
import json
import os

import numpy as np
from PIL import Image

from sprite_kit import ramp_from_rgb
from vanilla_kit import VanillaJar, frames

MOBS = {"armadillo", "basalz", "blaze", "blitz", "blizz", "breeze", "chicken", "cow", "creeper", "enderman",
        "experience", "fish", "ghast", "phantom", "pig", "rabbit", "sheep", "skeleton", "slime", "spider",
        "squid", "turtle", "wither_skeleton", "zombie"}
CUT = {"soulium"}  # everything soul/soulium is cut from the pack
KINDS = ("diamond", "dust", "flame", "gem", "ingot", "quartz", "rock", "rod", "tall_gem")
KIND_OVERRIDE = {
    "coal": "rock", "coral": "dust", "dye": "dust", "honey": "dust", "menril": "gem", "mystical_flower": "dust",
    "silicon": "gem", "certus_quartz": "quartz", "fluix": "quartz", "ice": "quartz", "dirt": "rock",
    "lapis_lazuli": "gem", "nature": "dust", "prismarine": "quartz", "steeleaf": "ingot", "rubber": "rock",
    "wood": "rod", "emerald": "tall_gem",
}
VANILLA = {
    "stone": "block/stone", "dirt": "block/dirt", "wood": "block/oak_log", "ice": "block/ice",
    "deepslate": "block/deepslate", "nature": "block/moss_block", "nether": "block/netherrack",
    "coal": "item/coal", "honey": "item/honeycomb", "amethyst": "item/amethyst_shard", "iron": "item/iron_ingot",
    "copper": "item/copper_ingot", "nether_quartz": "item/quartz", "glowstone": "item/glowstone_dust",
    "redstone": "item/redstone", "obsidian": "block/obsidian", "prismarine": "item/prismarine_shard",
    "sculk": "block/sculk", "gold": "item/gold_ingot", "lapis_lazuli": "item/lapis_lazuli",
    "end": "block/end_stone", "diamond": "item/diamond", "emerald": "item/emerald",
    "netherite": "item/netherite_ingot",
}
FRAMES = {  # animated crops: one colour source per frame
    "dye": ["item/red_dye", "item/yellow_dye", "item/lime_dye", "item/blue_dye"],
    "coral": ["block/brain_coral_block", "block/tube_coral_block", "block/horn_coral_block",
              "block/fire_coral_block"],
    "mystical_flower": ["block/poppy", "block/dandelion", "block/cornflower", "block/allium"],
}
INFERIUM = ["2b2418", "4a4232", "625842", "7c7155", "978b6a", "ada183", "c8bc96"]


def pixels(img: Image.Image, drop_green: bool = False) -> np.ndarray:
    a = np.array(img.convert("RGBA"))
    px = a[a[..., 3] > 0][:, :3].astype(float)
    if drop_green:
        h = np.array([colorsys.rgb_to_hls(*(p / 255))[0] for p in px])
        keep = (h < 0.17) | (h > 0.45)
        px = px[keep] if keep.sum() > 4 else px
    return px


def kind_of(name: str, ess: Image.Image, ma: str) -> str:
    if name in KIND_OVERRIDE:
        return KIND_OVERRIDE[name]
    a = np.array(ess.convert("RGBA"))[:16, :, 3] > 0
    best, score = "ingot", -1.0
    for k in KINDS:
        m = np.array(Image.open(os.path.join(ma, f"textures/item/essence_{k}.png")).convert("RGBA"))[..., 3] > 0
        s = (a & m).sum() / max((a | m).sum(), 1)
        if s > score:
            best, score = k, s
    return best


def derive(ma: str, jar: VanillaJar) -> dict[str, dict]:
    ess_dir = os.path.join(ma, "textures/item/essence")
    names = sorted(f[:-12] for f in os.listdir(ess_dir) if f.endswith("_essence.png"))
    crops: dict[str, dict] = {"inferium": {"kind": "dust", "ramp": INFERIUM, "essence": False,
                                           "source": "coarse grist"}}
    for name in names:
        if name in MOBS or name in CUT:
            continue
        ess = Image.open(os.path.join(ess_dir, f"{name}_essence.png"))
        entry: dict = {"kind": kind_of(name, ess, ma)}
        if name in FRAMES:
            srcs = FRAMES[name]
            entry["frames"] = [ramp_from_rgb(pixels(jar.texture(s), drop_green=name == "mystical_flower"))
                               for s in srcs]
            entry["ramp"] = entry["frames"][0]
            entry["frametime"] = 12
            entry["source"] = srcs
            entry["compare"] = srcs[0]
        elif name in VANILLA:
            entry["ramp"] = ramp_from_rgb(pixels(jar.texture(VANILLA[name])))
            entry["source"] = VANILLA[name]
            entry["compare"] = VANILLA[name]
        else:
            fr = frames(ess.convert("RGBA"))
            entry["ramp"] = ramp_from_rgb(pixels(fr[0]))
            entry["source"] = "MA essence palette"
            if len(fr) > 1:
                entry["frames"] = [ramp_from_rgb(pixels(f)) for f in fr]
                entry["frametime"] = 18
        crops[name] = entry
    return crops


def dump_spec(spec: dict) -> str:
    """The spec as JSON with one ramp, member, model or crop per line (diff-friendly)."""
    parts = []
    for k, v in spec.items():
        if isinstance(v, dict) and v and all(isinstance(x, (list, dict)) for x in v.values()):
            inner = ",\n".join(f"  {json.dumps(kk)}: {json.dumps(vv)}" for kk, vv in v.items())
            parts.append(f" {json.dumps(k)}: {{\n{inner}\n }}")
        elif isinstance(v, list) and v and all(isinstance(x, dict) for x in v):
            inner = ",\n".join(f"  {json.dumps(x)}" for x in v)
            parts.append(f" {json.dumps(k)}: [\n{inner}\n ]")
        else:
            parts.append(f" {json.dumps(k)}: {json.dumps(v)}")
    return "{\n" + ",\n".join(parts) + "\n}\n"


def write_crops(spec_path: str, crops: dict[str, dict]) -> None:
    spec = json.load(open(spec_path))
    spec["crops"] = crops
    open(spec_path, "w").write(dump_spec(spec))
