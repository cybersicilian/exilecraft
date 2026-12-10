#!/usr/bin/env python3
"""The instrument roll's sprites (F3 in survival, #1789), from ChatGPT-made sources in instrument_roll/.

instruments_raw.png (a 4 x 2 sheet) and roll_raw.png came from ChatGPT image generation (instrument_roll/prompt.txt).
Generation is not deterministic, so the raws are committed and this step is: magenta is keyed to alpha, each object is
trimmed, area-downscaled to the pixel grid and held to a small palette. The needle and the watch hand are drawn here.

    python3 tools/gui/instrument_roll.py
"""
from __future__ import annotations

from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent / "instrument_roll"
OUT = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites/survey"
OBJECTS = ("compass", "watch", "depth", "sextant", "theodolite", "star_chart", "gps")
COLS, ROWS, FACE, ROLL = 4, 2, 26, (250, 64)
NEEDLE = ["..##..", "..##..", ".####.", ".#++#.", ".#++#.", ".#++#.", ".#++#.", ".#++#.", "##++##", "##@@##",
          "##@@##", "##==##", ".#==#.", ".#==#.", ".#==#.", ".#==#.", ".#==#.", ".####.", "..##..", "..##.."]
HAND = ["..##..", "..##..", ".####.", "..##..", "..##..", "..##..", "..##..", "..##..", "..##..", ".####.",
        ".####.", "..##..", "......", "......", "......", "......", "......", "......", "......", "......"]
INK = {"#": (42, 23, 13, 255), "+": (192, 58, 42, 255), "@": (242, 215, 122, 255), "=": (217, 201, 160, 255)}


def keyed(image: Image.Image) -> np.ndarray:
    px = np.asarray(image.convert("RGBA")).astype(int).copy()
    r, g, b = px[..., 0], px[..., 1], px[..., 2]
    magenta = np.minimum(r, b) - g
    px[..., 3] = np.clip((190 - magenta) * 255 // 120, 0, 255)
    spill = np.clip(magenta, 0, None) * (px[..., 3] < 255)
    px[..., 0] -= spill // 2
    px[..., 2] -= spill // 2
    return np.clip(px, 0, 255).astype(np.uint8)


def fitted(cell: np.ndarray, size: tuple[int, int], stretch: bool, colours: int) -> Image.Image:
    ys, xs = np.nonzero(cell[..., 3] > 127)
    crop = Image.fromarray(cell[ys.min():ys.max() + 1, xs.min():xs.max() + 1], "RGBA")
    w, h = size
    if not stretch:
        k = min((w - 1) / crop.width, (h - 1) / crop.height)
        w, h = max(1, round(crop.width * k)), max(1, round(crop.height * k))
    small = crop.resize((w, h), Image.BOX)
    alpha = np.asarray(small)[..., 3] > 127
    flat = np.asarray(small.convert("RGB").quantize(colours, Image.MEDIANCUT).convert("RGB"))
    out = np.dstack([flat, alpha.astype(np.uint8) * 255])
    sheet = Image.new("RGBA", size, (0, 0, 0, 0))
    sheet.paste(Image.fromarray(out, "RGBA"), ((size[0] - w) // 2, (size[1] - h) // 2))
    return sheet


def mark(rows: list[str]) -> Image.Image:
    im = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c in INK:
                im.putpixel((x, y), INK[c])
    return im


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    raw = keyed(Image.open(HERE / "instruments_raw.png"))
    ch, cw = raw.shape[0] // ROWS, raw.shape[1] // COLS
    for n, name in enumerate(OBJECTS):
        r, c = divmod(n, COLS)
        fitted(raw[r * ch:(r + 1) * ch, c * cw:(c + 1) * cw], (FACE, FACE), False, 12).save(OUT / f"{name}.png")
    fitted(keyed(Image.open(HERE / "roll_raw.png")), ROLL, True, 28).save(OUT / "roll.png")
    mark(NEEDLE).save(OUT / "needle.png")
    mark(HAND).save(OUT / "hand.png")


if __name__ == "__main__":
    main()
