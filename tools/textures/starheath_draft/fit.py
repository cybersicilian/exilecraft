#!/usr/bin/env python3
"""Fit the generated starheath flower draft to the pack's 16px item style."""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "tools/textures"))
from sprite_fit import cells, fit, ramp  # noqa: E402

source = Path(__file__).with_name("flower.png")
part = next(cells(np.asarray(Image.open(source).convert("RGBA"), dtype=float), 1, 1))
palette = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]
ramps = [ramp(palette[name]) for name in ("foliage", "glimmer", "linen")]
fit(part, ramps).save(ROOT / "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/item/starheath_flower.png")
