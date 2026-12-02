#!/usr/bin/env python3
"""Boards that stand in the world to be read and picked from (Exile Core, ui/client/WorldBoard): the recipe-card rack
on a station and the stockpile's tally board. One sheet, `textures/entity/world_board.png` (128x160), 72 px to a block
(a board is one block square, drawn finer than a block face so a card and its picture read).

- card rack (0,0 72x72): a split-wood rack with brass corner plates; a parchment name plate held by two tacks; five
  ledges that the cards stand on, a brass peg at each place. Empty, it is bare ledges and pegs.
- tally board (0,80 72x72): slate in the same frame, with the ghosts of rubbed-out chalk and a ruled line.
- pieces (x 72 on): the frame's edge, a parchment card, the chalk mark round the pointed-at picture, the brass slider,
  chalk, the box it fills (how full) and an up-and-down arrow (how high).

Colours are palette.json ramps, light from the top-left. Deterministic.

    python3 tools/gui/world_boards.py           # write the sheet
    python3 tools/gui/world_boards.py --check   # exit 1 if it is stale
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from satiscraftory_panels import ROOT, Img, noise, ramp  # noqa: E402

OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/entity/world_board.png"
W, H = 128, 160
SIDE, FRAME = 72, 3                   # WorldBoard.SIDE, FRAME
GRID_X, GRID_Y, PITCH = 3, 14, 11     # WorldBoard's grid: six places by five
COLS, ROWS = 6, 5
CARD_W, CARD_H = 10, 9
TALLY_Y = 80


def grain(x: int, y: int, seed: int) -> int:
    """Wood running across: long streaks of three shades."""
    n = noise((x + seed * 7 + (y * 5) % 11) // 5, y * 2, seed)
    return 1 if n < 22 else -1 if n > 80 else 0


def wooden_frame(g: Img, oy: int, seed: int) -> None:
    """Four split battens with brass plates over the corners."""
    for y in range(SIDE):
        for x in range(SIDE):
            edge = min(x, y, SIDE - 1 - x, SIDE - 1 - y)
            if edge >= FRAME:
                continue
            upright = min(x, SIDE - 1 - x) < FRAME and FRAME <= y < SIDE - FRAME
            n = grain(y, x, seed) if upright else grain(x, y, seed)
            lit = edge == 0 and (x == 0 or y == 0)
            dark = edge == 0 and not lit or edge == FRAME - 1 and (x == FRAME - 1 or y == FRAME - 1)
            g.put(x, oy + y, ramp("wood", 5 if lit else 1 if dark else 3 + n))
    for cx, cy in ((0, 0), (SIDE - 6, 0), (0, SIDE - 6), (SIDE - 6, SIDE - 6)):
        for y in range(6):
            for x in range(6):
                px, py = cx + x, cy + y
                if min(px, py, SIDE - 1 - px, SIDE - 1 - py) >= FRAME:
                    continue
                g.put(px, oy + py, ramp("brass", 5 if px == cx or py == cy else 2 if x == 5 or y == 5 else 4))
        rx, ry = (1 if cx == 0 else SIDE - 2), (1 if cy == 0 else SIDE - 2)
        g.put(rx, oy + ry, ramp("brass", 6))


def rack(g: Img) -> None:
    wooden_frame(g, 0, 11)
    for y in range(FRAME, SIDE - FRAME):      # the back: dark upright boards, so the cards stand out
        for x in range(FRAME, SIDE - FRAME):
            board = (x - FRAME) // 22
            seam = (x - FRAME) % 22 == 21
            g.put(x, y, ramp("wood", 0 if seam else 1 + (1 if grain(y, x, 23 + board) > 0 else 0)))
    for x in range(FRAME, SIDE - FRAME):      # the frame's shadow on the back
        g.put(x, FRAME, ramp("wood", 0))
    # the name plate: parchment, a tack at each end
    for y in range(5, 13):
        for x in range(7, SIDE - 7):
            rim = y == 12 or x == SIDE - 8
            g.put(x, y, ramp("parchment", 4 if rim else 5 if noise(x, y, 9) < 24 else 6))
    for x in (9, SIDE - 10):
        g.put(x, 8, ramp("brass", 5))
        g.put(x, 9, ramp("brass", 1))
    for r in range(ROWS):
        ly = GRID_Y + r * PITCH + CARD_H      # a ledge, two pixels: its lit lip and its face
        for x in range(FRAME, SIDE - FRAME):
            g.put(x, ly, ramp("wood", 5 if noise(x, r, 31) < 60 else 4))
            g.put(x, ly + 1, ramp("wood", 3 if (x - FRAME) % 22 else 2))
        for c_ in range(COLS):                # a brass peg at each place
            px = GRID_X + c_ * PITCH + PITCH // 2
            g.put(px, ly - 6, ramp("brass", 5))
            g.put(px, ly - 5, ramp("brass", 2))


def tally(g: Img) -> None:
    wooden_frame(g, TALLY_Y, 47)
    for y in range(FRAME, SIDE - FRAME):
        for x in range(FRAME, SIDE - FRAME):
            n, smudge = noise(x // 3, y, 61), noise(x // 7 + y // 2, y // 2, 67)
            g.put(x, TALLY_Y + y, ramp("steel", 2 if smudge < 5 else 0 if n < 9 else 1))
    for x in range(5, SIDE - 5):              # ruled off from the pictures
        if noise(x, 0, 73) < 88:
            g.put(x, TALLY_Y + 13, chalk(x, 13))


def chalk(x: int, y: int):
    return ramp("salt", 4 if noise(x, y, 71) < 70 else 3)


def pieces(g: Img) -> None:
    for y in range(SIDE):                     # the frame's edge (72..80), seen from the side
        for x in range(8):
            g.put(72 + x, y, ramp("wood", 2 + (1 if grain(y, x, 83) > 0 else 0)))
    for y in range(CARD_H):                   # a card (84,0): parchment, its lower edge in shade, a dog-eared corner
        for x in range(CARD_W):
            if x == CARD_W - 1 and y == 0:
                continue
            rim = y == CARD_H - 1 or x == CARD_W - 1
            ear = (x, y) in ((CARD_W - 2, 0), (CARD_W - 2, 1), (CARD_W - 1, 1))
            g.put(84 + x, y, ramp("parchment", 4 if ear else 3 if rim else 6 if noise(x, y, 91) < 82 else 5))
    for i in range(PITCH):                    # the chalk mark (84,12): a hand-drawn ring round the pointed-at picture
        for x, y in ((i, 0), (i, PITCH - 1), (0, i), (PITCH - 1, i)):
            if (x in (0, PITCH - 1)) and (y in (0, PITCH - 1)) or noise(x, y, 97) > 90:
                continue
            g.put(84 + x, 12 + y, ramp("salt", 5))
    for y in range(9):                        # the slider (84,26): brass, on the frame's right batten
        for x in range(3):
            g.put(84 + x, 26 + y, ramp("brass", 5 if x == 0 or y == 0 else 2 if y == 8 else 4))
    for y in range(8):                        # chalk (84,40), for the bar's fill
        for x in range(26):
            g.put(84 + x, 40 + y, ramp("salt", 3 + (1 if noise(x, y, 101) < 55 else 0)))
    for x in range(25):                       # the chalk box (84,50): filled as far as the stockpile is
        g.put(84 + x, 50, chalk(x, 0))
        g.put(84 + x, 56, chalk(x, 6))
    for y in range(7):
        g.put(84, 50 + y, chalk(0, y))
        g.put(108, 50 + y, chalk(24, y))
        g.put(85, 58 + y, chalk(1, y))        # how high (84,58): an arrow up and down
    for x in (84, 86):
        g.put(x, 59, chalk(x, 1))
        g.put(x, 63, chalk(x, 5))


def main() -> int:
    g = Img(W, H)
    rack(g)
    tally(g)
    pieces(g)
    png = g.png()
    if "--check" in sys.argv:
        stale = not OUT.exists() or OUT.read_bytes() != png
        if stale:
            print(f"stale: {OUT.relative_to(ROOT)}")
        return int(stale)
    OUT.write_bytes(png)
    return 0


if __name__ == "__main__":
    sys.exit(main())
