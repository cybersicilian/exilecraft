#!/usr/bin/env python3
"""Draw the deep wanderers' five material skins (Exile Legends, #2941) on the spider model's box UV (64x32).

    python3 tools/textures/wanderers.py [--check] [--preview DIR]

One skin per material (basalt, verdigris, glass, bone, slag), each in its own ramp from palette.json with its own
weathering: basalt's columnar cracks, verdigris running down green-crusted bronze, glass's pale facets, bone's
sutures and pits, slag's cooled crust with ember in its fissures. Eyes are ember on every skin. Writes
``mods/exile-legends/.../textures/entity/wanderer/<material>.png``. The body-plan models (crawler, strider, coiled,
many-legged) are still the spider's; their boxes will share these skins' UV once they are modelled.
"""
from __future__ import annotations

import os

import numpy as np
from PIL import Image

from entity_sheet import Boxes, Sheet, main, seed

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "..", "mods", "exile-legends", "src", "main", "resources", "assets", "exile_legends",
                   "textures", "entity", "wanderer")
# Vanilla SpiderModel's boxes (texOffs, addBox sizes): the legs share one region.
BOXES: Boxes = {"head": ((32, 4, 8, 8, 8), "m"), "neck": ((0, 0, 6, 6, 6), "m"), "body": ((0, 12, 10, 8, 12), "m"),
                "leg": ((18, 0, 16, 2, 2), "m")}
# material id -> (ramp, base shade, crack ramp or None, crack shade, crack density)
SKINS = {"basalt": ("mare_basalt", 2, "ember", 1, 0.05), "verdigris": ("verdigris", 2, "copper", 2, 0.08),
         "glass": ("glass", 3, "resonance", 1, 0.05), "bone": ("bone", 3, "stone", 1, 0.10),
         "slag": ("slag", 2, "ember", 2, 0.09)}


def skin(material: str) -> np.ndarray:
    ramp, base, crack, crack_shade, density = SKINS[material]
    boxes: Boxes = {k: (b, ramp) for k, (b, _) in BOXES.items()}
    s = Sheet(boxes, 64, 32, layers=())
    rng = np.random.default_rng(seed("wanderer_" + material))
    for name in boxes:
        s.plate(name, base=base)
    # Fissures: short, vertical-leaning runs across the body and head, in the material's crack colour.
    for name in ("body", "head", "neck"):
        for side in ("north", "east", "west", "south", "top"):
            x, y, w, h = s.face(name, side)
            for _ in range(max(1, int(w * h * density / 3))):
                cx, cy = int(rng.integers(1, max(2, w - 1))), int(rng.integers(0, max(1, h - 2)))
                for k in range(int(rng.integers(2, 5))):
                    i, j = cx + int(rng.integers(-1, 2)) * (k % 2), cy + k
                    if 0 <= i < w and 0 <= j < h and crack:
                        s.put(x + i, y + j, crack, crack_shade)
    # Eyes: four ember pips on the head's front.
    x, y, w, h = s.face("head", "north")
    for i, j in ((1, 2), (2, 2), (5, 2), (6, 2), (2, 4), (5, 4)):
        s.put(x + i, y + j, "ember", 4)
    return s.layers["base"]


def outputs() -> dict[str, np.ndarray]:
    return {os.path.join(OUT, f"{m}.png"): skin(m) for m in SKINS}


def previews() -> dict[str, Image.Image]:
    strip = np.concatenate([skin(m) for m in SKINS], axis=1)
    return {"wanderer_skins.png": Image.fromarray(strip, "RGBA").resize((strip.shape[1] * 4, 128), Image.NEAREST)}


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    raise SystemExit(main(__doc__, outputs, previews))
