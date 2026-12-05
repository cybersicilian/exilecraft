#!/usr/bin/env python3
"""The thrown charges' 16 px icons and casing marks (docs/explosives.md), drawn by rule from palette.json's ramps.

ChatGPT's image tool refused the charges' sheet twice (its violence filter, 2026-12-03), so these are drawn here in
the style guide's terms (docs/sprite-style.md): one object, light from the top left, a one-pixel rim in the dark shade
of the material it bounds, 4 to 6 shades a material, one or two bright accents. A ChatGPT or PixelLab redraw that
gets past the filter replaces them through tools/textures/item_drafts.py (#1960).

    python3 tools/explosives/sprites.py                  write them
    python3 tools/explosives/sprites.py --check          exit 1 if one is stale
    python3 tools/explosives/sprites.py --sheet out.png  all of them at 8x on a dark slot
"""
from __future__ import annotations

import io
import json
import math
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/item/explosive"
RAMPS: dict[str, list[str]] = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]
Px = tuple[str, int]  # (ramp, shade)


class Canvas:
    """16x16 of (ramp, shade). Body pixels get the rim; fixed ones (wicks, sparks, smoke, confetti) don't."""

    def __init__(self) -> None:
        self.px: dict[tuple[int, int], Px] = {}
        self.fixed: set[tuple[int, int]] = set()

    def put(self, x: int, y: int, ramp: str, shade: int, fixed: bool = False) -> None:
        if 0 <= x < 16 and 0 <= y < 16:
            self.px[(x, y)] = (ramp, min(shade, len(RAMPS[ramp]) - 1))
            (self.fixed.add if fixed else self.fixed.discard)((x, y))

    def over(self, x: int, y: int, ramp: str, shade: int) -> None:
        """Paint only where the body already is."""
        if (x, y) in self.px:
            self.put(x, y, ramp, shade)

    def rim(self) -> None:
        edge: dict[tuple[int, int], str] = {}
        for (x, y), (ramp, _) in self.px.items():
            if (x, y) in self.fixed:
                continue
            for n in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if 0 <= n[0] < 16 and 0 <= n[1] < 16 and n not in self.px:
                    edge.setdefault(n, ramp)
        for (x, y), ramp in edge.items():
            self.put(x, y, ramp, 0)

    def image(self) -> Image.Image:
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for (x, y), (ramp, shade) in self.px.items():
            h = RAMPS[ramp][shade]
            img.putpixel((x, y), (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255))
        return img


def lit(ramp: str, t: float, lo: int = 1) -> int:
    """A shade for t in [-1, 1] (1 faces the light), lo..top."""
    top = len(RAMPS[ramp]) - 1
    return lo + round(max(0.0, min(1.0, (t + 1) / 2)) * (top - lo))


def ball(c: Canvas, ramp: str, cx: float = 7.5, cy: float = 9.0, r: float = 5.2, lo: int = 1) -> None:
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            if dx * dx + dy * dy <= r * r:
                c.put(x, y, ramp, lit(ramp, -(dx + dy) / (r * 1.2), lo))
    c.put(int(cx - r * 0.45), int(cy - r * 0.45), ramp, len(RAMPS[ramp]) - 1)


def rod(c: Canvas, a: tuple[float, float], b: tuple[float, float], radius: Callable[[float], float],
        ramp: Callable[[float], str], lo: int = 1) -> None:
    """A round bar from a to b; radius and ramp by s (0 at a, 1 at b). Its upper left side is lit."""
    ux, uy = b[0] - a[0], b[1] - a[1]
    length = math.hypot(ux, uy)
    ux, uy = ux / length, uy / length
    nx, ny = uy, -ux  # perpendicular, toward the upper left for a bar rising to the right
    if nx + ny > 0:
        nx, ny = -nx, -ny
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - a[0], y + 0.5 - a[1]
            s = (px * ux + py * uy) / length
            d = px * nx + py * ny
            r = radius(min(1.0, max(0.0, s)))
            if -0.05 <= s <= 1.05 and abs(d) <= r:
                m = ramp(s)
                c.put(x, y, m, lit(m, d / max(r, 0.5), lo))


def wick(c: Canvas, at: tuple[int, int], steps: tuple[tuple[int, int], ...] = ((0, -1), (1, -2))) -> None:
    """A tan wick from at, and its spark."""
    x, y = at
    c.put(x, y, "rope", 2, True)
    for dx, dy in steps:
        c.put(x + dx, y + dy, "rope", 4, True)
    ex, ey = x + steps[-1][0] + 1, y + steps[-1][1] - 1
    c.put(ex, ey, "ember", 5, True)
    c.put(ex, ey + 1, "ember", 3, True)


def clay_grenade(c: Canvas) -> None:
    ball(c, "fired_clay")
    for x, y, s in ((4, 9, 5), (4, 10, 2), (9, 7, 5), (10, 7, 4), (10, 8, 2), (7, 11, 4), (8, 11, 5), (8, 12, 2)):
        c.over(x, y, "stone", s)
    wick(c, (8, 3))


def powder_bomb(c: Canvas) -> None:
    ball(c, "carbon", lo=2)
    for y in range(4, 15):
        c.over(8, y, "rope", 4 if y < 9 else 3)
    for x in range(2, 14):
        c.over(x, 9, "rope", 4 if x < 8 else 3)
    c.over(8, 9, "rope", 5)
    wick(c, (8, 3))


def fill_bomb(c: Canvas) -> None:
    ball(c, "peat", lo=2)
    for x, y, s in ((5, 10, 3), (10, 8, 3), (9, 12, 2), (6, 7, 4)):
        c.over(x, y, "stone", s)
    for x, y, s in ((5, 3, 3), (5, 2, 5), (4, 2, 4), (6, 3, 4), (6, 2, 3)):
        c.put(x, y, "foliage", s, True)
    wick(c, (8, 3))


def wet_bomb(c: Canvas) -> None:
    ball(c, "sapphire", lo=2)
    for x in range(2, 14):
        c.over(x, 9 if x % 2 else 10, "salt", 5)
    wick(c, (8, 3))


def honey_bomb(c: Canvas) -> None:
    ball(c, "hide_glue", cy=8.5, lo=2)
    for x, y0, y1 in ((4, 11, 13), (8, 13, 15), (11, 11, 12)):
        for y in range(y0, y1 + 1):
            c.put(x, y, "hide_glue", 5 if y < y1 else 4)
    wick(c, (8, 2), ((0, -1), (1, -2)))


def magma_bomb(c: Canvas) -> None:
    ball(c, "blackened_iron", lo=2)
    for x, y, s in ((5, 6, 3), (6, 7, 4), (6, 8, 3), (7, 9, 4), (8, 9, 5), (9, 10, 4), (10, 11, 3),
                    (10, 6, 3), (10, 7, 4), (4, 11, 3), (5, 11, 4), (7, 12, 3)):
        c.over(x, y, "ember", s)
    wick(c, (8, 3))


def dry_bomb(c: Canvas) -> None:
    ball(c, "salt", lo=1)
    for x in range(2, 14):
        c.over(x, 9, "ash", 3)
        c.over(x, 10, "ash", 2)
    wick(c, (8, 3))


def beenade(c: Canvas) -> None:
    ball(c, "topaz", lo=3)
    for x in range(2, 14):
        for y in (6, 9, 12):
            c.over(x, y, "carbon", 3 if x < 8 else 2)
    for x, y in ((4, 4), (5, 4), (11, 4), (12, 4)):
        c.put(x, y, "glass", 4, True)
    wick(c, (8, 3))


def smoke_bomb(c: Canvas) -> None:
    for y in range(8, 15):
        for x in range(5, 11):
            c.put(x, y, "ash", (5, 4, 4, 3, 3, 2)[x - 5] - (1 if y == 14 else 0))
    for x in range(5, 11):
        c.put(x, 11, "linen", (5, 4, 4, 3, 3, 2)[x - 5])
    for x in range(6, 10):
        c.put(x, 7, "ash", 3)
    c.put(7, 6, "ash", 4)
    c.put(8, 6, "ash", 3)
    for x, y, s in ((7, 5, 3), (8, 4, 3), (7, 3, 4), (8, 3, 5), (9, 3, 4), (6, 2, 3), (7, 2, 5), (8, 2, 5), (9, 2, 4),
                    (10, 2, 3), (7, 1, 4), (8, 1, 4), (9, 1, 3)):
        c.put(x, y, "salt", s, True)


def confetti_popper(c: Canvas) -> None:
    rod(c, (3.0, 13.0), (10.5, 5.5), lambda s: 0.6 + 2.6 * s, lambda s: "garnet" if int(s * 5) % 2 == 0 else "salt", lo=2)
    for x, y in ((10, 5), (11, 6), (9, 4), (11, 5), (10, 4)):
        if (x, y) in c.px:
            c.put(x, y, "carbon", 1)
    for x, y, m in ((12, 2, "topaz"), (14, 4, "sapphire"), (10, 1, "foliage"), (13, 0, "garnet"), (15, 1, "topaz"),
                    (14, 7, "foliage"), (12, 5, "salt")):
        c.put(x, y, m, len(RAMPS[m]) - 2, True)


def dynamite(c: Canvas) -> None:
    rod(c, (3.0, 13.0), (11.5, 4.5), lambda s: 1.9,
        lambda s: "parchment" if 0.12 <= s <= 0.24 or 0.76 <= s <= 0.88 else "blood", lo=2)
    wick(c, (13, 3), ((1, -1),))


def bore_charge(c: Canvas) -> None:
    rod(c, (2.0, 14.0), (11.5, 4.5), lambda s: min(2.2, 0.4 + s * 10),
        lambda s: "blackened_iron" if s <= 0.3 or s >= 0.86 else "iron", lo=2)
    wick(c, (13, 3), ((1, -1),))


def bomb_fish(c: Canvas) -> None:
    cx, cy, rx, ry = 8.5, 9.0, 5.2, 3.9
    for y in range(16):
        for x in range(16):
            dx, dy = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
            if dx * dx + dy * dy <= 1:
                belly = y + 0.5 > cy + 1.2
                m = "salt" if belly else "sapphire"
                c.put(x, y, m, lit(m, -(dx + dy) / 1.3, 2))
    for x, half in ((1, 3), (2, 2), (3, 1)):
        for y in range(9 - half, 9 + half + 1):
            c.put(x, y, "sapphire", 3 if y < 9 else 2)
    for x, y in ((7, 4), (8, 4), (8, 5), (9, 5)):
        c.put(x, y, "sapphire", 3)
    c.put(7, 11, "sapphire", 2)
    c.put(8, 11, "sapphire", 3)
    c.put(11, 8, "salt", 5)
    c.put(12, 8, "carbon", 0)
    c.put(13, 10, "sapphire", 1)
    wick(c, (10, 5), ((1, -1), (1, -2)))


def mark(rows: list[str], ramp: str) -> Callable[[Canvas], None]:
    """A casing mark from a map drawn at the bottom left: digits index the ramp."""
    def draw(c: Canvas) -> None:
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch != ".":
                    c.put(x, 10 + y, ramp, int(ch), True)
    return draw


SPRITES: dict[str, Callable[[Canvas], None]] = {
    "clay_grenade": clay_grenade, "powder_bomb": powder_bomb, "dynamite": dynamite, "bore_charge": bore_charge,
    "fill_bomb": fill_bomb, "wet_bomb": wet_bomb, "honey_bomb": honey_bomb, "magma_bomb": magma_bomb,
    "dry_bomb": dry_bomb, "beenade": beenade, "smoke_bomb": smoke_bomb, "confetti_popper": confetti_popper,
    "bomb_fish": bomb_fish,
    "casing_sticky": mark([".000..", "06650.", "065540", "045430", ".0430.", "..00.."], "hide_glue"),
    "casing_bouncy": mark([".0000.", "065430", "054330", "043320", "033220", ".0000."], "garnet"),
}


def render(name: str) -> Image.Image:
    c = Canvas()
    SPRITES[name](c)
    c.rim()
    return c.image()


def png(img: Image.Image) -> bytes:
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def sheet(path: Path) -> None:
    names = list(SPRITES)
    out = Image.new("RGBA", (len(names) * 140, 140), (0x8b, 0x8b, 0x8b, 255))
    for i, n in enumerate(names):
        slot = Image.new("RGBA", (16, 16), (0x37, 0x37, 0x37, 255))
        slot.alpha_composite(render(n))
        out.paste(slot.resize((128, 128), Image.NEAREST), (i * 140 + 6, 6))
    out.save(path)


def main() -> int:
    if "--sheet" in sys.argv:
        sheet(Path(sys.argv[sys.argv.index("--sheet") + 1]))
        return 0
    check, stale = "--check" in sys.argv, 0
    for name in SPRITES:
        path, img = OUT / f"{name}.png", render(name)
        if path.exists() and Image.open(path).convert("RGBA").tobytes() == img.tobytes():
            continue
        stale += 1
        if check:
            print(f"stale: {path.relative_to(ROOT)}")
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(png(img))
            print(f"wrote: {path.relative_to(ROOT)}")
    return 1 if check and stale else 0


if __name__ == "__main__":
    sys.exit(main())
