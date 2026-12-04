"""Sprite kit: general primitives for 16x16 item sprites and small GUI work, in vanilla's pixel-art rules.

General, no pack names here (candidates to move into pixel_style.py / vanilla_kit.py once the other session's edits
land):
- `ascii_canvas`: hand-drawn sprites from ASCII, one legend entry per character -> (material, shade).
- `dome_shade`: outline-free silhouette shading for items. Light from the top-left: slopes facing up-left are lit,
  the bottom and right rims take the material's darkest shades, the top and left rims a light one. No black
  outline: rims are the material's own dark shades, as on vanilla's diamond or ingots.
- `sparkle`: a 1-3 px glint.
- `ramp_from_rgb`: a vanilla-plus shade ramp from any material's pixels: hue from the material, lightness spread
  over 5-7 shades, saturation capped and extremes compressed (no neon, no pure black or white).
- `remap_palette`: tone remap of a GUI sheet, keeping its UV layout pixel for pixel.
- `review_sheet` and `hotbar`: review images (reference / before / after at 8x plus 1x; a GUI-scale hotbar).
"""
from __future__ import annotations

import colorsys
from typing import Callable, Sequence

import numpy as np
from PIL import Image, ImageDraw

from pixel_style import N, Canvas, clumps

Legend = dict[str, tuple[str, int]]
Mask = np.ndarray
Ramps = dict[str, list[str]]


# ---------------------------------------------------------------- drawing

def ascii_canvas(art: Sequence[str], legend: Legend) -> Canvas:
    """A transparent canvas painted from 16x16 ASCII; '.' (or any char missing from `legend`) stays clear."""
    assert len(art) == N and all(len(r) == N for r in art), "sprite art must be 16x16"
    c = Canvas(next(iter(legend.values()))[0], 0)
    c.alpha[:] = 0
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch in legend:
                mat, shade = legend[ch]
                c.mat[y, x], c.idx[y, x], c.alpha[y, x] = mat, shade, 255
    return c


def mask_of(art: Sequence[str], chars: str) -> Mask:
    return np.array([[ch in chars for ch in row] for row in art], dtype=bool)


def _shift(m: Mask, dy: int, dx: int) -> Mask:
    """Shift without wrapping (sprites do not tile)."""
    out = np.zeros_like(m)
    ys, yd = (slice(0, N - dy), slice(dy, N)) if dy >= 0 else (slice(-dy, N), slice(0, N + dy))
    xs, xd = (slice(0, N - dx), slice(dx, N)) if dx >= 0 else (slice(-dx, N), slice(0, N + dx))
    out[yd, xd] = m[ys, xs]
    return out


def rims(mask: Mask) -> tuple[Mask, Mask, Mask, Mask]:
    """(top, left, bottom, right) rim pixels: mask pixels whose neighbour that way is outside the mask."""
    return (mask & ~_shift(mask, 1, 0), mask & ~_shift(mask, 0, 1),
            mask & ~_shift(mask, -1, 0), mask & ~_shift(mask, 0, -1))


def dome(mask: Mask) -> np.ndarray:
    """Chamfer distance to the outside: a height field that is 1 on the rim and rises toward the middle."""
    d = mask.astype(float)
    cur = mask.copy()
    for k in range(2, N):
        cur = cur & _shift(cur, 1, 0) & _shift(cur, -1, 0) & _shift(cur, 0, 1) & _shift(cur, 0, -1)
        if not cur.any():
            break
        d[cur] = k
    return d


def dome_shade(c: Canvas, mask: Mask, material: str, seed: int, shades: tuple[int, int] = (1, 6),
               grain: float = 1.0, noise: float = 0.35, height: float = 0.5, flat: float = 0.0) -> None:
    """Shade a silhouette as a lit lump: brightness follows the slope toward the top-left light (difference of
    the dome with its upper-left neighbour) plus the dome's height, with clumpy noise; rims as vanilla items.
    `flat` 0..1 flattens the lump toward one tone (plates, faces)."""
    lo, hi = shades
    h = dome(mask)
    h = h / max(h.max(), 1)
    slope = h - _shift(h, 1, 1)
    t = 0.5 + (1 - flat) * (0.9 * slope + height * (h - 0.5))
    t += (clumps(seed, [0, 1, 2, 3], [1, 2, 2, 1], grain=grain) - 1.5) / 3 * noise
    idx = np.clip(np.round(lo + 1 + t * (hi - lo - 1.5)), lo + 1, hi - 1).astype(int)
    top, left, bottom, right = rims(mask)
    idx = np.where(top | left, np.minimum(idx + 1, hi), idx)
    idx = np.where(right, np.minimum(idx, lo + 1), idx)
    idx = np.where(bottom, lo, idx)
    c.mat[mask], c.idx[mask], c.alpha[mask] = material, idx[mask], 255


def speckle(c: Canvas, where: Mask, material: str, seed: int, share: float, shades: tuple[int, int]) -> Mask:
    """Scatter single grains of a second material (salt-and-pepper on purpose: grist is granular), lighter on the
    lit side."""
    r = np.random.default_rng(seed)
    pick = where & (r.random((N, N)) < share)
    lit = c.idx >= np.median(c.idx[where]) if where.any() else pick
    c.mat[pick] = material
    c.idx[pick] = np.where(lit[pick], shades[1], shades[0])
    return pick


def sparkle(c: Canvas, x: int, y: int, material: str, core: int, arm: int | None = None) -> Mask:
    """A glint: one bright pixel, optionally with a dimmer plus of arms."""
    m = np.zeros((N, N), bool)
    m[y, x] = True
    c.mat[y, x], c.idx[y, x], c.alpha[y, x] = material, core, 255
    if arm is not None:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if 0 <= x + dx < N and 0 <= y + dy < N:
                c.mat[y + dy, x + dx], c.idx[y + dy, x + dx], c.alpha[y + dy, x + dx] = material, arm, 255
                m[y + dy, x + dx] = True
    return m


def render_frames(c: Canvas, ramps: Ramps, material: str, frames: list[list[str]]) -> list[Image.Image]:
    """Render one drawing once per frame ramp of `material` (an animation that changes colour, not shape)."""
    return [c.render({**ramps, material: f}) for f in frames]


# ---------------------------------------------------------------- colour

def _hex(rgb: tuple[float, float, float]) -> str:
    return "".join(f"{int(round(min(max(v, 0), 1) * 255)):02x}" for v in rgb)


def ramp_from_rgb(px: np.ndarray, n: int = 7, sat_cap: float = 0.62, lo: float = 0.1, hi: float = 0.86,
                  span: float = 0.62) -> list[str]:
    """Shade ramp (darkest first) from a material's pixels (k x 3, 0-255): split the pixels into `n` equal bands
    by luminance and take each band's mean colour, so the ramp keeps the material's own hue drift (gold's orange
    shadows, copper's pink highlights). Then vanilla-plus it: HLS saturation capped at `sat_cap`, lightness
    squeezed to at most `span` around the material's median and clamped into [lo, hi] (no neon, no pure black
    or white)."""
    px = px.astype(float)
    lum = px @ np.array([0.2126, 0.7152, 0.0722])
    bands = np.array_split(px[np.argsort(lum, kind="stable")], n)
    cols = [b.mean(0) / 255 if len(b) else px.mean(0) / 255 for b in bands]
    hls = [list(colorsys.rgb_to_hls(*c)) for c in cols]
    ls = np.array([h[1] for h in hls])
    mid = float(np.median(ls))
    width = max(ls.max() - ls.min(), 0.3)
    scale = min(1.0, span / width)
    out = []
    for i, (h, l, s) in enumerate(hls):
        l2 = float(np.clip(mid + (l - mid) * scale, lo + i * 0.02, hi))
        out.append(_hex(colorsys.hls_to_rgb(h, l2, min(s, sat_cap))))
    return out


def remap_palette(img: Image.Image, exact: dict[str, str], greys: list[tuple[int, str]],
                  chroma_ramp: list[str], chroma_min: float = 0.18) -> Image.Image:
    """Tone remap for GUI sheets (UV layout must stay exact). Colours in `exact` map 1:1; other near-grey colours
    take the `greys` (source luminance, hex) curve; saturated colours (bars, flames) take `chroma_ramp` by
    brightness (mostly HSV value, so a full bar is bright and an empty one dark). Alpha is kept."""
    a = np.array(img.convert("RGBA")).astype(float)
    rgb, out = a[..., :3], a.copy()
    lum = rgb @ np.array([0.2126, 0.7152, 0.0722])
    mx, mn = rgb.max(-1), rgb.min(-1)
    sat = np.where(mx > 0, (mx - mn) / np.maximum(mx, 1), 0)
    gx = np.array([g[0] for g in greys], float)
    gc = np.array([[int(g[1][i:i + 2], 16) for i in (0, 2, 4)] for g in greys], float)
    cr = np.array([[int(h[i:i + 2], 16) for i in (0, 2, 4)] for h in chroma_ramp], float)
    for ch in range(3):
        out[..., ch] = np.interp(lum, gx, gc[:, ch])
    chrom = (sat >= chroma_min) & (a[..., 3] > 0)
    t = np.clip(0.75 * mx / 255 + 0.25 * lum / 255, 0, 1) ** 1.8 * (len(cr) - 1)  # value-led, so empty bars stay dark
    for ch in range(3):
        out[..., ch] = np.where(chrom, np.interp(t, np.arange(len(cr)), cr[:, ch]), out[..., ch])
    for src, dst in exact.items():
        hit = np.all(rgb == [int(src[i:i + 2], 16) for i in (0, 2, 4)], axis=-1)
        out[hit, :3] = [int(dst[i:i + 2], 16) for i in (0, 2, 4)]
    return Image.fromarray(np.uint8(np.round(out)), "RGBA")


# ---------------------------------------------------------------- review images

Cell = tuple[str, Image.Image | None]
BG = (34, 34, 38, 255)


def _first_frame(im: Image.Image) -> Image.Image:
    return im.crop((0, 0, im.width, im.width)) if im.height > im.width else im


def review_sheet(rows: list[tuple[str, list[Cell]]], px: int = 128, cols: int = 2) -> Image.Image:
    """Rows of (name, [(label, image)]) shown at `px` (8x for 16x16) plus the last image at 1x; rows flow into
    `cols` columns so sheets stay squarish."""
    ncell = max(len(r[1]) for r in rows)
    cw, lab, head = px + 6, 12, 128
    rw = head + ncell * cw + 24
    per = (len(rows) + cols - 1) // cols
    sheet = Image.new("RGBA", (rw * cols, per * (px + lab + 6)), BG)
    d = ImageDraw.Draw(sheet)
    for k, (name, cells) in enumerate(rows):
        ox, oy = (k // per) * rw, (k % per) * (px + lab + 6) + 3
        d.text((ox + 4, oy + px // 2 - 6), name[:21], fill=(230, 230, 230, 255))
        for x, (label, im) in enumerate(cells):
            if im is None:
                continue
            f = _first_frame(im)
            sheet.alpha_composite(f.resize((px, px), Image.NEAREST), (ox + head + x * cw, oy))
            d.text((ox + head + x * cw, oy + px + 1), label, fill=(170, 170, 170, 255))
        last = cells[-1][1]
        if last is not None:
            f = _first_frame(last)
            sheet.alpha_composite(f, (ox + head + ncell * cw + 2, oy + px - f.height))
    return sheet


def strip_row(name_imgs: list[tuple[str, Image.Image]], scale: int = 4, per_row: int = 16) -> Image.Image:
    """Many small sprites in a grid at `scale`, named below (per-crop sheets)."""
    cw, ch = 16 * scale + 8, 16 * scale + 14
    rows = (len(name_imgs) + per_row - 1) // per_row
    sheet = Image.new("RGBA", (per_row * cw, rows * ch), BG)
    d = ImageDraw.Draw(sheet)
    for k, (name, im) in enumerate(name_imgs):
        ox, oy = (k % per_row) * cw + 4, (k // per_row) * ch + 2
        sheet.alpha_composite(_first_frame(im).resize((16 * scale, 16 * scale), Image.NEAREST), (ox, oy))
        d.text((ox, oy + 16 * scale), name[:11], fill=(190, 190, 190, 255))
    return sheet


def hotbar(icons: list[Image.Image | None], scale: int = 3) -> Image.Image:
    """A 9-slot hotbar strip on vanilla's grey inventory panel at GUI scale `scale`."""
    w, h = 9 * 18 + 14, 18 + 14
    base = Image.new("RGBA", (w, h), (198, 198, 198, 255))
    d = ImageDraw.Draw(base)
    d.rectangle((0, 0, w - 1, h - 1), outline=(0, 0, 0, 255))
    d.line((1, 1, w - 3, 1), fill=(255, 255, 255, 255))
    d.line((1, 1, 1, h - 3), fill=(255, 255, 255, 255))
    d.line((2, h - 2, w - 2, h - 2), fill=(85, 85, 85, 255))
    d.line((w - 2, 2, w - 2, h - 2), fill=(85, 85, 85, 255))
    for i in range(9):
        x, y = 7 + i * 18, 7
        d.rectangle((x, y, x + 17, y + 17), fill=(139, 139, 139, 255))
        d.line((x, y, x + 16, y), fill=(55, 55, 55, 255))
        d.line((x, y, x, y + 16), fill=(55, 55, 55, 255))
        d.line((x + 1, y + 17, x + 17, y + 17), fill=(255, 255, 255, 255))
        d.line((x + 17, y + 1, x + 17, y + 17), fill=(255, 255, 255, 255))
        if i < len(icons) and icons[i] is not None:
            base.alpha_composite(_first_frame(icons[i]).resize((16, 16), Image.NEAREST), (x + 1, y + 1))
    return base.resize((w * scale, h * scale), Image.NEAREST)


def stack(images: list[Image.Image], gap: int = 8) -> Image.Image:
    w = max(i.width for i in images)
    out = Image.new("RGBA", (w, sum(i.height for i in images) + gap * (len(images) - 1)), BG)
    y = 0
    for im in images:
        out.alpha_composite(im, (0, y))
        y += im.height + gap
    return out


DesignFn = Callable[[], tuple[Canvas, Mask | None]]
