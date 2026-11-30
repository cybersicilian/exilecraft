"""Skin kit: draw original 64x64 player-layout skins by vanilla's rules, in layers.

General, with no pack names: a `Layer` is a 64x64 grid of (material, shade, alpha); body parts are boxes on the
player UV layout, and each box's four sides form one contiguous band in the texture (right, front, left, back), so
clothing is painted as bands that wrap the limb. Shading follows the measured vanilla rules in
tools/textures/pixel_style.py: clumpy noise over three shades with the middle one commonest, 1 px seams and hems a
shade or two down, light from above (a part's top row lighter), no dithering or gradients.

Layers are composited at runtime (body, outfit, hair) or flattened here into a full skin.
"""
from __future__ import annotations

import sys
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "textures"))
from pixel_style import clumps  # noqa: E402

S = 64


@dataclass(frozen=True)
class Box:
    """A cube on the skin: UV origin (u, v), width, height, depth, as in the vanilla model."""
    u: int
    v: int
    w: int
    h: int
    d: int

    @property
    def around(self) -> int:
        return 2 * (self.w + self.d)

    def band(self) -> tuple[int, int, int, int]:
        """x0, y0, width, height of the side band: right, front, left, back in a row."""
        return self.u, self.v + self.d, self.around, self.h

    def top(self) -> tuple[int, int, int, int]:
        return self.u + self.d, self.v, self.w, self.d

    def bottom(self) -> tuple[int, int, int, int]:
        return self.u + self.d + self.w, self.v, self.w, self.d

    def face(self, name: str) -> tuple[int, int, int, int]:
        x, y, _, h = self.band()
        off = {"right": (0, self.d), "front": (self.d, self.w), "left": (self.d + self.w, self.d),
               "back": (2 * self.d + self.w, self.w)}[name]
        return x + off[0], y, off[1], h

    def side_of(self, i: int) -> str:
        """Which face column i of the band (0..around-1) lies on."""
        if i < self.d:
            return "right"
        if i < self.d + self.w:
            return "front"
        if i < 2 * self.d + self.w:
            return "left"
        return "back"


# The player model (wide arms). Overlays sit 0.25-0.5 px proud of the base and take the same shapes.
HEAD, HAT = Box(0, 0, 8, 8, 8), Box(32, 0, 8, 8, 8)
BODY, JACKET = Box(16, 16, 8, 12, 4), Box(16, 32, 8, 12, 4)
R_LEG, R_PANTS = Box(0, 16, 4, 12, 4), Box(0, 32, 4, 12, 4)
L_LEG, L_PANTS = Box(16, 48, 4, 12, 4), Box(0, 48, 4, 12, 4)
LEGS, PANTS = (R_LEG, L_LEG), (R_PANTS, L_PANTS)

# Arms differ by build: wide (4 px, Steve) or slim (3 px, Alex). Drawing code asks arms() and sleeves() for the
# build in use, set with `with build("slim"):`.
_ARMS = {
    "wide": (Box(40, 16, 4, 12, 4), Box(32, 48, 4, 12, 4), Box(40, 32, 4, 12, 4), Box(48, 48, 4, 12, 4)),
    "slim": (Box(40, 16, 3, 12, 4), Box(32, 48, 3, 12, 4), Box(40, 32, 3, 12, 4), Box(48, 48, 3, 12, 4)),
}
_build = ["wide"]


class build:
    def __init__(self, name: str):
        self.name = name

    def __enter__(self):
        _build.append(self.name)

    def __exit__(self, *exc):
        _build.pop()


def arms() -> tuple[Box, Box]:
    r, l, _, _ = _ARMS[_build[-1]]
    return r, l


def sleeves() -> tuple[Box, Box]:
    _, _, r, l = _ARMS[_build[-1]]
    return r, l


class Layer:
    def __init__(self):
        self.mat = np.full((S, S), "", dtype=object)
        self.idx = np.zeros((S, S), dtype=int)
        self.alpha = np.zeros((S, S), dtype=int)

    # -- writing

    def put(self, x: int, y: int, mat: str, shade: int):
        if 0 <= x < S and 0 <= y < S:
            self.mat[y, x], self.idx[y, x], self.alpha[y, x] = mat, shade, 255

    def erase(self, x: int, y: int):
        if 0 <= x < S and 0 <= y < S:
            self.alpha[y, x] = 0

    def shift(self, x: int, y: int, by: int):
        if 0 <= x < S and 0 <= y < S and self.alpha[y, x]:
            self.idx[y, x] = max(0, self.idx[y, x] + by)

    def fill(self, rect, mat: str, seed: int, shades=(1, 2, 3), weights=(2, 5, 2), grain: float = 1.0):
        x0, y0, w, h = rect
        n = clumps(seed, list(shades), list(weights), grain, shape=(h, w))
        for y in range(h):
            for x in range(w):
                self.put(x0 + x, y0 + y, mat, int(n[y, x]))

    def wrap(self, box: Box, mat: str, seed: int, rows=None, cols=None, top=True, bottom=True, **kw):
        """Paints a garment around a box: band rows (default all), optionally only some band columns, plus its
        top and bottom faces when the garment reaches them. Top row a shade lighter, hem a shade darker."""
        x0, y0, W, H = box.band()
        rows = range(H) if rows is None else rows
        cols = range(W) if cols is None else cols
        n = clumps(seed, list(kw.get("shades", (1, 2, 3))), list(kw.get("weights", (1, 6, 2))), kw.get("grain", 2.0),
                   shape=(H, W))
        rows = list(rows)
        for y in rows:
            for x in cols:
                shade = int(n[y, x]) + (1 if y == 0 else 0) - (1 if y == rows[-1] and kw.get("hem", True) else 0)
                self.put(x0 + x, y0 + y, mat, shade)
        if top and rows and rows[0] == 0:
            self.fill(box.top(), mat, seed + 7, shades=(2, 3, 4), weights=(2, 5, 2))
        if bottom and rows and rows[-1] == H - 1:
            self.fill(box.bottom(), mat, seed + 9, shades=(0, 1, 1), weights=(1, 3, 1))

    def row(self, box: Box, y: int, mat: str, shade: int, cols=None):
        """One band row in a flat shade: belts, cuffs, hems, trims."""
        x0, y0, W, _ = box.band()
        for x in (range(W) if cols is None else cols):
            self.put(x0 + x, y0 + y, mat, shade)

    def front(self, box: Box, x: int, y: int, mat: str, shade: int):
        fx, fy, _, _ = box.face("front")
        self.put(fx + x, fy + y, mat, shade)

    def back(self, box: Box, x: int, y: int, mat: str, shade: int):
        fx, fy, _, _ = box.face("back")
        self.put(fx + x, fy + y, mat, shade)

    def over(self, other: "Layer") -> "Layer":
        out = Layer()
        for a in (self, other):
            m = a.alpha > 0
            out.mat[m], out.idx[m], out.alpha[m] = a.mat[m], a.idx[m], a.alpha[m]
        return out

    # -- reading

    def render(self, ramps: dict[str, list[str]]) -> Image.Image:
        out = np.zeros((S, S, 4), dtype=np.uint8)
        for y in range(S):
            for x in range(S):
                if not self.alpha[y, x]:
                    continue
                ramp = ramps[self.mat[y, x]]
                h = ramp[int(np.clip(self.idx[y, x], 0, len(ramp) - 1))]
                out[y, x] = [int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), self.alpha[y, x]]
        return Image.fromarray(out, "RGBA")


def tint(img: Image.Image, hex_colour: str) -> Image.Image:
    """Multiplies an image by a colour, as the game's coloured model layer does."""
    a = np.array(img).astype(float)
    c = np.array([int(hex_colour[i:i + 2], 16) for i in (0, 2, 4)], dtype=float) / 255
    a[..., :3] *= c
    return Image.fromarray(a.clip(0, 255).astype(np.uint8), "RGBA")


def stack(*images: Image.Image) -> Image.Image:
    out = Image.new("RGBA", (S, S))
    for im in images:
        out.alpha_composite(im)
    return out


# ---------------------------------------------------------------- previews

def _crop(img, rect):
    x, y, w, h = rect
    return img.crop((x, y, x + w, y + h))


def figure(skin: Image.Image, side: str = "front", slim: bool = False) -> Image.Image:
    with build("slim" if slim else "wide"):
        return _figure(skin, side)


def _figure(skin: Image.Image, side: str) -> Image.Image:
    """A flat 16x32 view of a skin from the front or back, overlays laid on the base."""
    out = Image.new("RGBA", (16, 32))
    flip = side == "back"
    (ra, la), (rs, ls) = arms(), sleeves()
    parts = [(HEAD, HAT, 4, 0), (BODY, JACKET, 4, 8), (ra, rs, 4 - ra.w, 8), (la, ls, 12, 8),
             (R_LEG, R_PANTS, 4, 20), (L_LEG, L_PANTS, 8, 20)]
    for base, overlay, x, y in parts:
        if flip:
            x = 16 - x - base.w
        for box in (base, overlay):
            im = _crop(skin, box.face(side))
            out.alpha_composite(im, (x, y))
    return out


def sheet(rows: list[tuple[str, list]], scale: int = 6) -> Image.Image:
    """Front and back figures in rows, on a mid-grey ground."""
    cols = max(len(r[1]) for r in rows)
    w, h = 16 * scale + 6, 32 * scale + 6
    out = Image.new("RGBA", (cols * 2 * w, len(rows) * h), (78, 80, 84, 255))
    for r, (_, skins) in enumerate(rows):
        for c, entry in enumerate(skins):
            skin, slim = entry if isinstance(entry, tuple) else (entry, False)
            for k, side in enumerate(("front", "back")):
                f = figure(skin, side, slim).resize((16 * scale, 32 * scale), Image.NEAREST)
                out.alpha_composite(f, ((2 * c + k) * w + 3, r * h + 3))
    return out
