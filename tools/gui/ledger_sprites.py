#!/usr/bin/env python3
"""The Ledger's and the nearby-storage sheet's GUI sprites (#218), in the UI kit: leather, brass, parchment.

Drawn from tools/textures/palette.json's ramps by the pack's pixel rules (lit from the top-left, rims in the
material's darkest shade, clumpy grain, no gradients). Scalable pieces are small nine-slice sprites with a
.png.mcmeta, so they hold their pixel size at any GUI scale:
- ledger/cover: tooled leather with a blind-stamped rule and brass corner caps (LedgerScreen blits it at 320x200).
- ledger/page_left, page_right: parchment, the stacked page edges on the outside and the gutter's shade inside.
- ledger/star_taken, star_open, star_locked: the pack's diamond star in gold, Resonance and faded parchment.
- nearby/sheet, slot, slot_hover, button, button_hover: the pinned parchment sheet, its recessed cells and the
  brass stacking button (NearbyPanel).

    python3 tools/gui/ledger_sprites.py [--check]
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/textures"))
from pixel_style import clumps  # noqa: E402

OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites"
RAMPS: dict[str, list[str]] = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]


class Sheet:
    """A w x h picture painted in (material, shade) pairs."""

    def __init__(self, w: int, h: int, material: str, shade: int):
        self.w, self.h = w, h
        self.mat = np.full((h, w), material, dtype=object)
        self.idx = np.full((h, w), shade, dtype=int)
        self.alpha = np.full((h, w), 255, dtype=int)
        self.y, self.x = np.mgrid[0:h, 0:w]

    def paint(self, mask: np.ndarray, shade, material: str | None = None) -> None:
        self.idx[mask] = shade[mask] if isinstance(shade, np.ndarray) else shade
        if material:
            self.mat[mask] = material

    def grain(self, seed: int, levels: list[int], weights: list[float], grain: float = 1.0) -> None:
        g = clumps(seed, levels, weights, grain=grain, shape=(self.h, self.w))
        self.paint(np.ones_like(self.alpha, bool), g)

    def bevel(self, inset: int, lit: int, shade: int, rim: int | None = None) -> None:
        """A raised frame: top and left rows lit, bottom and right in shadow, optional rim outside them."""
        x, y, w, h, i = self.x, self.y, self.w, self.h, inset
        inside = (x >= i) & (x < w - i) & (y >= i) & (y < h - i)
        self.paint(inside & ((y == i) | (x == i)), lit)
        self.paint(inside & ((y == h - 1 - i) | (x == w - 1 - i)), shade)
        if rim is not None:
            self.paint((x == i - 1) | (y == i - 1) | (x == w - i) | (y == h - i), rim)

    def image(self) -> Image.Image:
        out = np.zeros((self.h, self.w, 4), np.uint8)
        for (y, x), m in np.ndenumerate(self.mat):
            hx = RAMPS[m][int(np.clip(self.idx[y, x], 0, len(RAMPS[m]) - 1))]
            out[y, x] = [int(hx[0:2], 16), int(hx[2:4], 16), int(hx[4:6], 16), self.alpha[y, x]]
        return Image.fromarray(out, "RGBA")


def nine(border: int, w: int, h: int) -> dict:
    return {"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": border}}}


# ---------------------------------------------------------------- the Ledger

def cover() -> Sheet:
    s = Sheet(64, 64, "leather", 3)
    s.grain(9101, [2, 3, 4], [2, 5, 3])
    x, y = s.x, s.y
    s.bevel(1, 5, 1, rim=0)
    rule = ((x == 6) | (x == 57) | (y == 6) | (y == 57)) & (x >= 6) & (x <= 57) & (y >= 6) & (y <= 57)
    s.paint(rule, 1)                                                   # the blind-stamped rule
    s.paint(np.roll(rule, 1, 0) & ~rule & (y > 6), 4)                 # its lit lower lip
    for fx, fy in ((False, False), (True, False), (False, True), (True, True)):
        cx = np.where(fx, 63 - x, x)
        cy = np.where(fy, 63 - y, y)
        cap = (cx + cy <= 10) & (cx >= 1) & (cy >= 1)
        s.paint(cap, 4, "brass")
        s.paint(cap & ((cx == 1) | (cy == 1)), 5 if not (fx or fy) else 3)
        s.paint(cap & (cx + cy == 10), 1)
        s.paint(cap & (cx == 3) & (cy == 3), 6)                       # the rivet
        s.paint(cap & (cx == 4) & (cy == 4), 2)
    return s


def page(right: bool) -> Sheet:
    s = Sheet(48, 48, "parchment", 6)
    s.grain(9201 + right, [5, 6], [2, 8], grain=2.5)  # broad, faint mottling: ink must read on it
    x, y = (47 - s.x) if right else s.x, s.y
    s.paint(x == 0, 2)                                                  # the stacked page edges, outside
    s.paint((x >= 1) & (x <= 3), np.where(x % 2 == 1, 4, 6))
    s.paint(y == 47, 2)
    s.paint((y >= 44) & (y <= 46) & (x > 0), np.where(y % 2 == 0, 4, 6))
    s.paint(y == 0, 5)
    for col, shade in ((47, 3), (46, 4), (45, 4), (44, 5)):            # the gutter's shade, in steps
        s.paint((x == col) & (y < 44), shade)
    return s


STAR = {"star_taken": ("gold", (1, 3, 4, 6)), "star_open": ("resonance", (1, 2, 4, 6)),
        "star_locked": ("parchment", (2, 3, 4, 5))}


def star(material: str, shades: tuple[int, int, int, int]) -> Sheet:
    rim, dark, mid, glint = shades
    s = Sheet(12, 12, material, mid)
    d = np.abs(s.x - 5.5) + np.abs(s.y - 5.5)
    s.alpha[d > 6] = 0
    s.paint(s.x + s.y > 11, dark)                                       # lower-right facets in shadow
    s.paint((d > 5) & (d <= 6), rim)
    s.paint((s.x == 4) & (s.y == 3), glint)
    return s


# ---------------------------------------------------------------- the nearby sheet

def sheet() -> Sheet:
    s = Sheet(24, 24, "parchment", 6)
    s.grain(9301, [5, 6], [2, 8], grain=2.5)
    s.bevel(1, 6, 4, rim=2)
    return s


def slot(hover: bool) -> Sheet:
    s = Sheet(17, 17, "parchment", 4 if hover else 3)
    s.grain(9401, [3, 4] if hover else [3, 3], [7, 3])
    s.paint((s.y == 0) | (s.x == 0), 1)                                # recessed: shadow on the top-left
    s.paint((s.y == 16) | (s.x == 16), 5)
    return s


def button(hover: bool) -> Sheet:
    s = Sheet(24, 13, "brass", 5 if hover else 4)
    s.bevel(1, 6 if hover else 5, 2, rim=1)
    return s


SPRITES = {
    "ledger/cover": (cover, nine(10, 64, 64)), "ledger/page_left": (lambda: page(False), nine(8, 48, 48)),
    "ledger/page_right": (lambda: page(True), nine(8, 48, 48)),
    **{f"ledger/{k}": ((lambda m=m, sh=sh: star(m, sh)), None) for k, (m, sh) in STAR.items()},
    "nearby/sheet": (sheet, nine(4, 24, 24)), "nearby/slot": (lambda: slot(False), nine(1, 17, 17)),
    "nearby/slot_hover": (lambda: slot(True), None), "nearby/button": (lambda: button(False), nine(3, 24, 13)),
    "nearby/button_hover": (lambda: button(True), nine(3, 24, 13)),
}


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for name, (draw, meta) in SPRITES.items():
        path = OUT / f"{name}.png"
        img = draw().image()
        meta_text = json.dumps(meta, indent=2) + "\n" if meta else None
        if check:
            mp = path.with_suffix(".png.mcmeta")
            if (not path.exists() or ImageChops.difference(Image.open(path).convert("RGBA"), img).getbbox()
                    or (meta_text and (not mp.exists() or mp.read_text() != meta_text))):
                stale.append(name)
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
        if meta_text:
            path.with_suffix(".png.mcmeta").write_text(meta_text)
    if stale:
        print("stale:", ", ".join(stale))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
