#!/usr/bin/env python3
"""Draws the loading screen's vignette and tip plaque (Pillow only).

Writes pack/config/fancymenu/assets/exilecraft_vignette.png (dark edges, a
faint ember glow low in the frame) and exilecraft_tipbar.png (a soft dark band
the tip line sits on). Run from anywhere: python3 pack/tools/loading-vignette.py
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

OUT = Path(__file__).resolve().parent.parent / "config/fancymenu/assets"
W, H = 960, 540


def vignette() -> Image.Image:
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).ellipse((-W * 0.15, -H * 0.25, W * 1.15, H * 1.25), fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(120))
    dark = Image.new("RGBA", (W, H), (3, 5, 12, 0))
    alpha = mask.point(lambda v: int((255 - v) * 0.85))
    dark.putalpha(alpha)
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse((W * 0.35, H * 0.78, W * 0.65, H * 1.05), fill=(255, 150, 60, 46))
    glow = glow.filter(ImageFilter.GaussianBlur(60))
    return Image.alpha_composite(glow, dark)


def tipbar() -> Image.Image:
    band = Image.new("RGBA", (W, 40), (0, 0, 0, 0))
    d = ImageDraw.Draw(band)
    d.rectangle((0, 0, W, 40), fill=(6, 8, 16, 150))
    d.line((0, 0, W, 0), fill=(190, 150, 90, 120))
    return band


if __name__ == "__main__":
    vignette().save(OUT / "exilecraft_vignette.png", optimize=True)
    tipbar().save(OUT / "exilecraft_tipbar.png", optimize=True)
    print("wrote", OUT)
