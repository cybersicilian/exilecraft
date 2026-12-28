#!/usr/bin/env python3
"""The thrown charges' casing marks (docs/explosives.md), drawn by rule from palette.json's ramps.

The charges' own icons are ChatGPT drafts fitted to 16 px (docs/sprite-style.md, #1960): the `charges` sheets of
tools/textures/item_drafts/ through tools/textures/item_drafts.py. The casing marks stay here: a corner mark laid over
the charge's icon, two pixels of meaning, not a picture.

    python3 tools/explosives/sprites.py                  write them
    python3 tools/explosives/sprites.py --check          exit 1 if one is stale
    python3 tools/explosives/sprites.py --sheet out.png  all of them at 8x on a dark slot
"""
from __future__ import annotations

import io
import json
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


def mark(rows: list[str], ramp: str) -> Callable[[Canvas], None]:
    """A casing mark from a map drawn at the bottom left: digits index the ramp."""
    def draw(c: Canvas) -> None:
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch != ".":
                    c.put(x, 16 - len(rows) + y, ramp, int(ch), True)
    return draw


SPRITES: dict[str, Callable[[Canvas], None]] = {
    "casing_sticky": mark(["...00...", "..0650..", ".065540.", "06554430", "05433320", "04300420", ".00.0320", ".....00."], "gold"),
    "casing_bouncy": mark([".000000.", "06555540", ".000430.", "..0430..", ".0540...", "0650000.", "05444430", ".000000."], "garnet"),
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
