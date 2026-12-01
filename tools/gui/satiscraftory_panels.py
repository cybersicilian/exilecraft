#!/usr/bin/env python3
"""Satiscraftory's device panels (#1271), drawn as the machines' own faces: Ian, 2026-11-30, "interaction with
constructs like this should be diegetic ... actually have interactive skeuomorphic menus" (docs/feedback.md).

- `gui/miner_panel.png` (176x194): the miner's brass plate. Kit wells (tools/gui/kit_textures.py: brown wells with a
  shadowed top-left and a lit bottom-right) for the output and the player's inventory, a sunk channel for the drill's
  progress, a lamp socket, a round boss under the selector knob, an engraved rule above the inventory, a rivet in each
  corner. No lettering.
- `gui/miner_parts.png` (128x64): the sample windows (24x36: a brass bezel round a glass pane over a bone-white needle
  dial) lit amber, dark and dusty; the knurled selector knob (20x20); the status lamps (8x8: off, amber, green, red).
- `gui/scanner_device.png` (232x152): the handheld resource scanner. A blackened-iron case with screws, a deep bezel
  round an amber phosphor tube (the map is drawn on it in code), a north notch, a brass dial plate for the ore kinds
  with tick marks, a sweep lamp and a speaker grille.

Colours are palette.json ramps (brass, blackened iron, bone, glass, ember) and the kit's Bezel constants, light from
the top-left, 1 px joints, no gradients except the phosphor's own glow. Deterministic.

    python3 tools/gui/satiscraftory_panels.py           # write the textures
    python3 tools/gui/satiscraftory_panels.py --check   # exit 1 if any is stale
"""
from __future__ import annotations

import io
import json
import math
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/satiscraftory/src/main/resources/assets/satiscraftory/textures/gui"
RAMPS = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]
OUTLINE = "1e120a"                                  # Bezel.java, the kit's outline
WELL, WELL_SHADOW, WELL_LIT = "8a7352", "3a2a1c", "eedfb8"   # kit_textures.py: a slot's well and its bevel


def c(hex_: str, a: int = 255) -> tuple[int, int, int, int]:
    return int(hex_[0:2], 16), int(hex_[2:4], 16), int(hex_[4:6], 16), a


def ramp(name: str, i: int) -> tuple[int, int, int, int]:
    """Shade i of a palette ramp (clamped: some ramps have six shades, some seven)."""
    r = RAMPS[name]
    return c(r[max(0, min(i, len(r) - 1))])


def noise(x: int, y: int, seed: int = 0) -> int:
    """A stable hash in 0..99 per pixel: clumps of the plate's three shades without dithering."""
    h = (x // 2 * 73856093) ^ (y // 2 * 19349663) ^ (seed * 83492791)
    return (h ^ (h >> 13)) % 100


class Img:
    def __init__(self, w: int, h: int):
        self.im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.px = self.im.load()
        self.w, self.h = w, h

    def put(self, x: int, y: int, col) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[x, y] = col

    def rect(self, x0: int, y0: int, x1: int, y1: int, col) -> None:
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.put(x, y, col)

    def frame(self, x0: int, y0: int, x1: int, y1: int, col) -> None:
        for x in range(x0, x1):
            self.put(x, y0, col)
            self.put(x, y1 - 1, col)
        for y in range(y0, y1):
            self.put(x0, y, col)
            self.put(x1 - 1, y, col)

    def bevel(self, x0: int, y0: int, x1: int, y1: int, lit, shade) -> None:
        """Top and left `lit`, bottom and right `shade` (raised); swap them for a sunk piece."""
        for x in range(x0, x1):
            self.put(x, y0, lit)
            self.put(x, y1 - 1, shade)
        for y in range(y0, y1):
            self.put(x0, y, lit)
            self.put(x1 - 1, y, shade)

    def disc(self, cx: float, cy: float, r: float, col, inner: float = -1) -> None:
        for y in range(int(cy - r - 1), int(cy + r + 2)):
            for x in range(int(cx - r - 1), int(cx + r + 2)):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if inner < d <= r:
                    self.put(x, y, col)

    def lit_ring(self, cx: float, cy: float, r: float, width: float, lit, mid, shade) -> None:
        """A round rim lit from the top-left."""
        for y in range(int(cy - r - 1), int(cy + r + 2)):
            for x in range(int(cx - r - 1), int(cx + r + 2)):
                dx, dy = x + 0.5 - cx, y + 0.5 - cy
                if r - width < math.hypot(dx, dy) <= r:
                    t = -(dx + dy)
                    self.put(x, y, lit if t > r * 0.35 else shade if t < -r * 0.35 else mid)

    def png(self) -> bytes:
        buf = io.BytesIO()
        self.im.save(buf, format="PNG", optimize=False)
        return buf.getvalue()


def plate(g: Img, x0: int, y0: int, x1: int, y1: int, mat: str, base: int, seed: int) -> None:
    """A metal plate: clumpy three-shade face, a lit top-left edge, a shadowed bottom-right, an outline."""
    for y in range(y0, y1):
        for x in range(x0, x1):
            n = noise(x, y, seed)
            g.put(x, y, ramp(mat, base + (1 if n < 7 else -1 if n > 93 else 0)))
    g.bevel(x0 + 1, y0 + 1, x1 - 1, y1 - 1, ramp(mat, base + 2), ramp(mat, base - 2))
    g.frame(x0, y0, x1, y1, c(OUTLINE))


def rivet(g: Img, x: int, y: int, mat: str = "brass") -> None:
    g.put(x, y, ramp(mat, 6))
    g.put(x + 1, y, ramp(mat, 4))
    g.put(x, y + 1, ramp(mat, 4))
    g.put(x + 1, y + 1, c(OUTLINE))


def well(g: Img, x: int, y: int, w: int = 18, h: int = 18, inner=None) -> None:
    """A kit slot well: sunk, shadowed top-left, lit bottom-right."""
    g.rect(x, y, x + w, y + h, inner or c(WELL))
    g.bevel(x, y, x + w, y + h, c(WELL_SHADOW), c(WELL_LIT))


def engraved_rule(g: Img, x0: int, x1: int, y: int) -> None:
    for x in range(x0, x1):
        g.put(x, y, ramp("brass", 1))
        g.put(x, y + 1, ramp("brass", 5))


# ---------------------------------------------------------------- the miner

INV_X, INV_Y, SLOT = 8, 112, (12, 14)   # MinerBlockEntity: SLOT_X/SLOT_Y, PLAYER_INV_X, INV_Y
KNOB = (88, 88)                          # MinerScreen.KNOB_X/Y


def miner_panel() -> Img:
    g = Img(176, 194)
    plate(g, 0, 0, 176, 194, "brass", 4, 1)
    for x, y in ((3, 3), (171, 3), (3, 189), (171, 189)):
        rivet(g, x, y)
    well(g, SLOT[0] - 1, SLOT[1] - 1)
    # the drill's progress: a sunk channel, its floor blackened iron
    g.rect(36, 17, 142, 25, ramp("blackened_iron", 1))
    g.bevel(36, 17, 142, 25, ramp("brass", 1), ramp("brass", 6))
    # the lamp's socket: a sunk ring
    g.lit_ring(155.5, 21, 6, 1.6, ramp("brass", 1), ramp("brass", 2), ramp("brass", 6))
    engraved_rule(g, 6, 170, 29)
    # the selector knob's boss: a raised round plate with a sunk ring, under the knob sprite
    g.disc(KNOB[0], KNOB[1], 13, ramp("brass", 3))
    g.lit_ring(KNOB[0], KNOB[1], 13, 1.5, ramp("brass", 6), ramp("brass", 4), ramp("brass", 1))
    g.lit_ring(KNOB[0], KNOB[1], 11.5, 1, ramp("brass", 1), ramp("brass", 2), ramp("brass", 5))
    engraved_rule(g, 6, 170, 105)
    for row in range(3):
        for col in range(9):
            well(g, INV_X + col * 18 - 1, INV_Y + row * 18 - 1)
    for col in range(9):
        well(g, INV_X + col * 18 - 1, INV_Y + 58 - 1)
    return g


def glass(g: Img, x0: int, y0: int, state: str) -> None:
    """The 18x18 pane: `lit` glows amber from a lamp behind; `dark` is clear glass on black; `dusty` is filmed over."""
    for y in range(18):
        for x in range(18):
            d = math.hypot(x - 8.5, y - 8.5)
            n = noise(x * 3, y * 3, 7)
            if state == "lit":
                col = ramp("gold", 6 if d < 4 else 5 if d < 7 else 4 if d < 10 else 3)
            elif state == "dark":
                col = ramp("blackened_iron", 2 if n < 20 else 1)
            else:
                col = ramp("ash", 1 if n < 70 else 2) if n % 9 else ramp("ash", 3)
            g.put(x0 + x, y0 + y, col)
    streak = ramp("gold", 6) if state == "lit" else ramp("glass", 2) if state == "dark" else ramp("ash", 4)
    for i in range(5):  # a glint across the top-left corner of the pane
        g.put(x0 + 2 + i, y0 + 6 - i, streak)
    g.bevel(x0, y0, x0 + 18, y0 + 18, c(OUTLINE), ramp("brass", 2))


def dial_face(g: Img, x0: int, y0: int, dull: bool) -> None:
    """The needle dial under the pane: a bone-white half disc with five ticks (the needle is drawn in code)."""
    face = ramp("bone", 3 if dull else 5)
    g.rect(x0, y0, x0 + 18, y0 + 11, ramp("brass", 1))
    cx, cy = x0 + 9, y0 + 10
    for y in range(y0 + 1, y0 + 10):
        for x in range(x0 + 1, x0 + 17):
            if math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= 8.2:
                g.put(x, y, face)
    for k in range(5):  # ticks at 0, 1/4, 1/2, 3/4, full, on the rim
        a = math.radians(-80 + 40 * k)
        g.put(round(cx - 0.5 + 7 * math.sin(a)), round(cy - 0.5 - 7 * math.cos(a)), ramp("ink", 2))
    g.put(cx - 1, cy - 1, ramp("brass", 5))  # the pivot's boss
    g.put(cx, cy - 1, ramp("brass", 3))


def window(g: Img, x0: int, state: str) -> None:
    plate(g, x0, 0, x0 + 24, 36, "brass", 4 if state != "dusty" else 3, 3)
    glass(g, x0 + 3, 3, state)
    dial_face(g, x0 + 3, 23, state == "dusty")
    for x, y in ((x0 + 2, 33), (x0 + 21, 33)):
        g.put(x, y, ramp("brass", 6))


def knob(g: Img, x0: int, y0: int) -> None:
    cx, cy = x0 + 10, y0 + 10
    g.disc(cx, cy, 9.5, c(OUTLINE))
    for k in range(28):  # knurled rim: alternating ridges round the edge
        a = 2 * math.pi * k / 28
        light = -(math.cos(a) + math.sin(a)) > 0.3
        col = ramp("brass", (6 if light else 4) if k % 2 == 0 else (3 if light else 1))
        g.put(round(cx - 0.5 + 8.4 * math.cos(a)), round(cy - 0.5 + 8.4 * math.sin(a)), col)
    g.disc(cx, cy, 7.4, ramp("brass", 4))
    g.lit_ring(cx, cy, 7.4, 1, ramp("brass", 6), ramp("brass", 4), ramp("brass", 2))
    g.disc(cx, cy, 3, ramp("brass", 5))
    g.put(cx - 2, cy - 2, ramp("brass", 6))


def lamp(g: Img, x0: int, mat: str | None) -> None:
    cx, cy = x0 + 4, 4
    g.disc(cx, cy, 3.6, c(OUTLINE))
    g.disc(cx, cy, 2.8, ramp(mat, 3) if mat else ramp("blackened_iron", 3))
    g.disc(cx, cy, 1.5, ramp(mat, 5) if mat else ramp("blackened_iron", 4))
    g.put(cx - 2, cy - 2, ramp(mat, 6) if mat else ramp("blackened_iron", 5))




def miner_parts() -> Img:
    g = Img(128, 64)
    for i, state in enumerate(("lit", "dark", "dusty")):
        window(g, i * 24, state)
    knob(g, 72, 0)
    for i, mat in enumerate((None, "gold", "terrasteel", "cinderbloom")):
        sub = Img(8, 8)
        lamp(sub, 0, mat)
        g.im.paste(sub.im, (96 + i * 8, 0))
    return g


# ---------------------------------------------------------------- the scanner

TUBE = (14, 14, 138, 138)   # ScannerDeviceScreen.TUBE_*: the phosphor the map is drawn on
DIAL = (188, 70, 34)         # ScannerDeviceScreen.DIAL_X/Y/R: the ore kinds sit round this ring


def scanner_device() -> Img:
    g = Img(232, 152)
    # the case: blackened iron with rounded corners
    for y in range(152):
        for x in range(232):
            corner = min(x, 231 - x) < 4 and min(y, 151 - y) < 4
            if corner and math.hypot(min(x, 231 - x) - 4, min(y, 151 - y) - 4) > 4.2:
                continue
            n = noise(x, y, 11)
            g.put(x, y, ramp("blackened_iron", 4 if n < 6 else 2 if n > 94 else 3))
    for x in range(232):
        for y in range(152):
            if g.px[x, y][3] and any(not (0 <= x + dx < 232 and 0 <= y + dy < 152) or g.px[x + dx, y + dy][3] == 0
                                     for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                g.put(x, y, ramp("blackened_iron", 0))
    g.bevel(1, 1, 231, 151, ramp("blackened_iron", 5), ramp("blackened_iron", 1))
    for x, y in ((5, 5), (225, 5), (5, 145), (225, 145)):
        g.put(x, y, ramp("steel", 5))
        g.put(x + 1, y, ramp("steel", 3))
        g.put(x, y + 1, ramp("steel", 3))
        g.put(x + 1, y + 1, ramp("steel", 1))
    # the tube's bezel: a deep stepped frame, and the phosphor glass inside it
    x0, y0, x1, y1 = TUBE
    g.rect(x0 - 5, y0 - 5, x1 + 5, y1 + 5, ramp("blackened_iron", 2))
    g.bevel(x0 - 5, y0 - 5, x1 + 5, y1 + 5, ramp("blackened_iron", 1), ramp("blackened_iron", 5))
    g.bevel(x0 - 2, y0 - 2, x1 + 2, y1 + 2, ramp("blackened_iron", 0), ramp("blackened_iron", 4))
    for y in range(y0 - 1, y1 + 1):
        for x in range(x0 - 1, x1 + 1):
            g.put(x, y, c("140a03") if (y - y0) % 2 else c("1a0e04"))
    # north: a notch cut in the bezel's top, centred
    mid = (x0 + x1) // 2
    for dx in range(-2, 3):
        g.put(mid + dx, y0 - 4, ramp("ember", 3) if abs(dx) < 2 else ramp("blackened_iron", 0))
    g.put(mid, y0 - 3, ramp("ember", 4))
    # the dial plate: brass, with a tick ring the ore kinds sit on
    cx, cy, r = DIAL
    g.disc(cx, cy, r + 5, c(OUTLINE))
    for y in range(cy - r - 5, cy + r + 6):
        for x in range(cx - r - 5, cx + r + 6):
            if math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r + 4:
                n = noise(x, y, 13)
                g.put(x, y, ramp("brass", 4 if n < 93 else 5))
    g.lit_ring(cx, cy, r + 4, 1.2, ramp("brass", 6), ramp("brass", 4), ramp("brass", 1))
    g.lit_ring(cx, cy, r - 7, 1, ramp("brass", 1), ramp("brass", 2), ramp("brass", 6))
    for k in range(36):
        a = 2 * math.pi * k / 36
        g.put(round(cx - 0.5 + (r + 2) * math.sin(a)), round(cy - 0.5 - (r + 2) * math.cos(a)), ramp("brass", 1))
    # the sweep lamp (lit in code while a scan pings) and the speaker grille
    g.lit_ring(214.5, 132.5, 4, 1.4, ramp("blackened_iron", 1), ramp("blackened_iron", 2), ramp("blackened_iron", 5))
    for k in range(5):
        y = 120 + k * 4
        g.rect(156, y, 196, y + 2, ramp("blackened_iron", 0))
        g.rect(156, y + 2, 196, y + 3, ramp("blackened_iron", 5))
    return g


OUTPUTS = {
    "miner_panel.png": miner_panel,
    "miner_parts.png": miner_parts,
    "scanner_device.png": scanner_device,
}


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for name, draw in OUTPUTS.items():
        data, path = draw().png(), OUT / name
        if check:
            if not path.exists() or Image.open(path).convert("RGBA").tobytes() != Image.open(io.BytesIO(data)).tobytes():
                stale.append(name)
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        print(f"wrote {path.relative_to(ROOT)}")
    for name in stale:
        print(f"stale: {name} (run python3 tools/gui/satiscraftory_panels.py)")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
