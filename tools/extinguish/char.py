"""Put a flame out in a texture: find the flame's pixels by colour and redraw them as a cold, charred wick.

Two cases, told apart by how much of the texture is flame-coloured:
- a flame drawn on an object (torch tip, candle wick, the fire inside a lantern, a jack o'lantern's face): those pixels
  become charcoal greys, darkest where the flame was hottest (its core), so the wick reads as burnt, not painted over;
- a glow seen through a surface (paper lanterns, lamp shades): most of the texture is lit paper, so the whole surface
  is darkened and greyed evenly to unlit paper instead of blackened.
Metal is protected: gold and brass are as warm as fire, so a pixel counts as flame only when it is brighter and paler
than metal shading gets (or soul-fire cyan), and an isolated warm pixel inside a large warm area is left alone.
"""
from __future__ import annotations

import colorsys

from PIL import Image

GLOW_SHARE = 0.30  # above this share of opaque pixels, treat the texture as a glow-through surface


def flame_kind(r: int, g: int, b: int) -> str | None:
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    deg = h * 360
    if v >= 0.96 and s <= 0.55 and (deg <= 70 or s <= 0.12):
        return "core"            # white-hot or pale yellow core
    if v >= 0.86 and 15 <= deg <= 62 and s >= 0.45 and g >= 150:
        return "flame"           # bright yellow-orange
    if v >= 0.80 and deg < 15 and s >= 0.6 and r >= 220:
        return "edge"            # red-orange flame edge
    if v >= 0.70 and 165 <= deg <= 200 and s >= 0.35:
        return "soul"            # soul fire
    return None


ASH = {"core": (38, 35, 33), "flame": (58, 54, 50), "edge": (74, 69, 64), "soul": (52, 56, 58)}


def lit_regions(marks: dict[tuple[int, int], str]) -> dict[tuple[int, int], str]:
    """Keep only 8-connected flame regions that hold a white-hot core or soul-fire pixel: a flame has a hot heart,
    while warm highlights on wood, paper or pumpkin skin are orange or red all through."""
    keep: dict[tuple[int, int], str] = {}
    seen: set[tuple[int, int]] = set()
    for start in marks:
        if start in seen:
            continue
        region, stack = [], [start]
        seen.add(start)
        while stack:
            x, y = stack.pop()
            region.append((x, y))
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1):
                    n = (x + dx, y + dy)
                    if n in marks and n not in seen:
                        seen.add(n)
                        stack.append(n)
        if any(marks[p] in ("core", "soul") for p in region):
            keep.update({p: marks[p] for p in region})
    return keep


def snuff(img: Image.Image, mode: str | None = None) -> tuple[Image.Image, int]:
    """Return the snuffed texture and how many pixels changed (0 means the texture has no visible flame).
    `mode` forces "char" (flame on an object), "glow" (light through a surface) or "clear" (a flame-only texture);
    None decides between char and glow by the glow share."""
    px = img.load()
    w, h = img.size
    marks: dict[tuple[int, int], str] = {}
    opaque = 0
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a < 8:
                continue
            opaque += 1
            k = flame_kind(r, g, b)
            if k:
                marks[(x, y)] = k
    if mode == "clear":  # a texture that is only flame: the whole flame goes away
        out = Image.new("RGBA", img.size, (0, 0, 0, 0))
        return out, opaque
    glow = mode == "glow" or (mode is None and opaque and len(marks) / opaque > GLOW_SHARE)
    if not glow:
        marks = lit_regions(marks)
    if not marks and mode != "glow":
        return img, 0
    out = img.copy()
    op = out.load()
    if glow:  # unlit paper: the whole surface darkens evenly, so its pattern survives
        changed = 0
        for y in range(h):
            for x in range(w):
                r, g, b, a = px[x, y]
                if a < 8:
                    continue
                hh, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
                nr, ng, nb = colorsys.hsv_to_rgb(hh, s * 0.8, v * 0.68)
                op[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
                changed += 1
        return out, changed
    for (x, y), k in marks.items():
        a = px[x, y][3]
        op[x, y] = (*ASH[k], a)
    return out, len(marks)


def sheet(pairs: list[tuple[str, Image.Image, Image.Image]], scale: int = 8, cols: int = 6) -> Image.Image:
    """A contact sheet: each texture before and after, scaled up, for checking the result by eye."""
    cell = 16 * scale
    rows = (len(pairs) + cols - 1) // cols
    canvas = Image.new("RGBA", (cols * (2 * cell + 24), rows * (cell + 16)), (120, 140, 160, 255))
    for i, (_, a, b) in enumerate(pairs):
        cx, cy = (i % cols) * (2 * cell + 24), (i // cols) * (cell + 16)
        for j, im in enumerate((a, b)):
            frame = im.crop((0, 0, im.width, min(im.height, im.width)))
            canvas.alpha_composite(frame.resize((cell, cell), Image.NEAREST), (cx + j * (cell + 4), cy))
    return canvas
