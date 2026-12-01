#!/usr/bin/env python3
"""Builds the Exilecraft title-screen art for FancyMenu from ChatGPT-generated sources.

Sources live in pack/tools/title-art/: each *_raw.png came from ChatGPT image generation (through `codex exec`, see
*_prompt.txt beside it). Generation is not deterministic, so the raw PNGs are committed and this step is: rerun it after
replacing a raw image, then commit the outputs in pack/config/fancymenu/assets/.

- logo_raw.png: the logo on flat magenta. Magenta is keyed to alpha (with the spill unblended), trimmed, scaled.
- background_raw.png: the title backdrop, scaled to 1920x1080 with a light vignette; a blurred, darker copy backs the
  loading screens (Drippy's early window and its overlay) so the progress bar reads on it.
- exilecraft_splashes.txt (written by hand, not here): the title screen's splash lines, one per line.

Usage: python3 pack/tools/title-art.py   (needs Pillow); then pack/tools/title-logo-anim.py animates the logo
"""
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageEnhance, ImageFilter

HERE = Path(__file__).resolve().parent
SRC = HERE / "title-art"
OUT = HERE.parent / "config" / "fancymenu" / "assets"

KEY = (255, 0, 255)  # the chroma key the logo prompt asks for
SCREEN = (1920, 1080)
LOGO_WIDTH = 1200  # FancyMenu draws it ~270 GUI units wide: 1080 px at GUI scale 4, so 1200 keeps it sharp


def key_out(img, lo=70, hi=190):
    """Magenta to alpha. Strength = min(r, b) - g: 255 on the key, near 0 on the logo's browns, reds and creams.
    Between lo and hi alpha ramps down, and the key colour blended into those edge pixels is removed."""
    img = img.convert("RGB")
    out = Image.new("RGBA", img.size)
    src, dst = img.load(), out.load()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b = src[x, y]
            m = min(r, b) - g
            a = 1.0 if m <= lo else 0.0 if m >= hi else 1 - (m - lo) / (hi - lo)
            if a == 0:
                dst[x, y] = (0, 0, 0, 0)
                continue
            if a < 1:  # unblend: c = a * true + (1 - a) * key
                r, g, b = (max(0, min(255, int((c - (1 - a) * k) / a))) for c, k in zip((r, g, b), KEY))
            dst[x, y] = (r, g, b, int(a * 255))
    return out


def logo():
    img = key_out(Image.open(SRC / "logo_raw.png"))
    img = img.crop(img.getchannel("A").point(lambda v: 255 if v > 24 else 0).getbbox())
    h = round(img.height * LOGO_WIDTH / img.width)
    return img.resize((LOGO_WIDTH, h), Image.LANCZOS)


def vignette(size, strength):
    """Multiply mask: 1.0 in the middle, falling to 1 - strength at the corners."""
    w, h = size
    small = Image.new("L", (w // 8, h // 8), 0)
    d = ImageDraw.Draw(small)
    d.ellipse([-w // 40, -h // 24, w // 8 + w // 40, h // 8 + h // 24], fill=255)
    mask = small.filter(ImageFilter.GaussianBlur(w // 48)).resize(size, Image.BICUBIC)
    floor = int(255 * (1 - strength))
    return mask.point(lambda v: floor + (255 - floor) * v // 255)


def background():
    img = Image.open(SRC / "background_raw.png").convert("RGB")
    w, h = img.size
    target = SCREEN[0] / SCREEN[1]
    if w / h > target:  # crop to 16:9 first, centred
        cw = round(h * target)
        img = img.crop(((w - cw) // 2, 0, (w - cw) // 2 + cw, h))
    elif w / h < target:
        ch = round(w / target)
        img = img.crop((0, (h - ch) // 2, w, (h - ch) // 2 + ch))
    img = img.resize(SCREEN, Image.LANCZOS)
    return ImageChops.multiply(img, Image.merge("RGB", [vignette(SCREEN, 0.35)] * 3))


def loading(bg):
    """Blurred and dark, at half size: Drippy's early window stretches it, and the blur hides the scaling."""
    small = bg.resize((SCREEN[0] // 2, SCREEN[1] // 2), Image.LANCZOS).filter(ImageFilter.GaussianBlur(3))
    return ImageEnhance.Brightness(small).enhance(0.45)


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    logo().save(OUT / "exilecraft_logo.png", optimize=True)
    bg = background()
    bg.save(OUT / "exilecraft_title.jpg", quality=90, optimize=True)  # a photo-like backdrop: JPG is a fifth the size
    loading(bg).save(OUT / "exilecraft_loading.png", optimize=True)
    print("wrote", *(p.name for p in sorted(OUT.glob("exilecraft_*.*"))))
