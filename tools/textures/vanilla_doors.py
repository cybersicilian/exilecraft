"""Vanilla's wooden doors and trapdoors redrawn in the pack's look (Ian, 14 Dec 2026: "these doors are ugly").

Every vanilla wood (oak, spruce, birch, jungle, acacia, dark oak, mangrove, cherry, bamboo, crimson, warped) gets a
door (top and bottom), a trapdoor and a door item, written over vanilla's into Exile Core's always-on top pack
`mod_look`. Each wood keeps its own build, the way vanilla's differ, but every one is real joinery drawn with depth:
stiles and rails bevelled as separate pieces, sunk panels whose top and left walls sit in the frame's shadow,
raised fields lit from the top left, openings with a lit sill, long grain along every piece, and iron (or brass,
copper, gold, rope) furniture that is a real part: strap hinges with rivets, ring pulls, knobs, studs, bars.

Colours: each wood's ramp is its own vanilla planks' shades, stretched one shade darker for joints and shadows and
one lighter for the lit edges, so a door sits right beside the planks it is made from. Metals are palette.json's.

Art legend (16 wide; doors 32 rows, top half first; trapdoors 16):
  Upper-case letter   a wood piece at the surface (each letter bevelled as its own piece, grain along its long side;
                      letters in VERTICAL run their grain up and down whatever their shape)
  lower-case letter   a sunk piece (a panel's floor), shaded by the depth of what is round it
  .                   open (transparent, as vanilla's door lights are)
  h r k o b           metal: strap hinge, ring, knob or latch, stud or rivet (a lit dot), bar
  ~                   lashing (rope), for bamboo

    python3 tools/textures/vanilla_doors.py            # write everything
    python3 tools/textures/vanilla_doors.py --check    # exit 1 if a file is stale
    python3 tools/textures/vanilla_doors.py --sheet out.png [--vanilla DIR]   # review sheet (vanilla beside ours)
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
PACK = ROOT / "mods/exile-core/src/main/resources/resourcepacks/mod_look/assets/minecraft/textures"
METALS = json.loads((HERE / "palette.json").read_text())["ramps"]

VERTICAL = set("LRVCADEGJPSW")  # stiles, muntins and boards run their grain up and down


# ---------------------------------------------------------------- ramps

def wood_ramp(planks: list[str], dark: float = 0.62, light: float = 1.16) -> list[str]:
    """8 shades from a planks texture's colours (darkest first): two below the planks for joints and cast shadow,
    five of the planks' own, one lit edge above them."""
    rgb = [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in planks]
    rgb.sort(key=lambda c: 0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2])
    pick = [rgb[round(i * (len(rgb) - 1) / 4)] for i in range(5)]
    lo = pick[0]
    d0 = tuple(int(v * dark * 0.78) for v in lo)
    d1 = tuple(int(v * dark) for v in lo)
    hi = tuple(min(255, int(v * light + 8)) for v in pick[-1])
    return ["%02x%02x%02x" % c for c in [d0, d1, *pick, hi]]


# vanilla 1.21 planks' colours, darkest first (read from the client jar's <wood>_planks.png)
PLANKS = {
    "oak": "67502c 7e6237 967441 9f844d af8f55 b8945f c29d62",
    "spruce": "553a1f 5a4424 614b2e 70522e 7a5a34 82613a 886539",
    "birch": "9e8b61 a59467 ae9f76 b8a875 c8b77a d7c185 d7cb8d",
    "jungle": "68462f 785437 976a44 9f714a aa7954 b88764 bf8e6b",
    "acacia": "884728 8f4c2a 99502b a05630 ad5d32 ba6337 c26d3f",
    "dark_oak": "291a0c 301e0e 3a2411 3e2912 492f17 4f3218 53381a",
    "mangrove": "5d1c1e 642423 6f2a2d 753136 773934 7f4234 8b4d3a",
    "cherry": "cd8580 dd9d97 e1a8a1 e6b3ad e7bab4 e7c2bb e7cac5",
    "bamboo": "907e3a 998741 bba84c b7ab49 c8b14d c2b54e d3bb50 d9c25e e3cc6a efd97e",
    "crimson": "3f1e2d 442131 4b2737 5c3042 6a344b 7e3a56 863e5a",
    "warped": "113835 1e4340 1f5752 2e5f51 287067 398382 3a8e8c",
}
# dark oak is near-black: lift its lit edge further so the joinery shows
LIGHT = {"dark_oak": 1.45, "spruce": 1.25, "crimson": 1.3, "warped": 1.25, "mangrove": 1.3}
DARK = {"dark_oak": 0.8, "cherry": 0.55, "birch": 0.6}


# ---------------------------------------------------------------- drawing

def pieces(art: list[str]) -> np.ndarray:
    return np.array([list(r) for r in art])


def grain(seed: int, mask: np.ndarray, vertical: bool) -> np.ndarray:
    """Long grain: runs of 3-7 pixels along the piece in shades 3-5 (4 most common), never dithered. A narrow
    piece (3 px or less across) gets quieter grain, so its bevel still reads."""
    r = np.random.default_rng(seed)
    ys, xs = np.nonzero(mask)
    across = (np.ptp(xs) if vertical else np.ptp(ys)) + 1 if len(xs) else 9
    shades = [3, 4, 4, 4, 5] if across > 3 else [3, 4, 4, 4, 4, 4, 4, 5]
    h, w = mask.shape
    out = np.full((h, w), 4)
    lines = range(w) if vertical else range(h)
    for ln in lines:
        n = h if vertical else w
        i = int(r.integers(-3, 0))
        while i < n:
            run = int(r.integers(3, 8))
            s = int(r.choice(shades))
            for k in range(max(i, 0), min(i + run, n)):
                if vertical:
                    out[k, ln] = s
                else:
                    out[ln, k] = s
            i += run
    return out


def shade(art: list[str], seed: int, smooth: bool = False) -> tuple[np.ndarray, np.ndarray]:
    """(material code per pixel, shade index per pixel). Material codes: 'w' wood, '.' open, or a metal char."""
    a = pieces(art)
    h, w = a.shape
    idx = np.full((h, w), 4)
    mat = np.full((h, w), "w", dtype=object)
    wood = np.vectorize(lambda c: c.isalpha() and c not in "hrkob")(a)
    depth = np.where(np.vectorize(str.islower)(a) & wood, -1, 0)

    for n, ch in enumerate(sorted(set(a[wood]))):
        m = a == ch
        ys, xs = np.nonzero(m)
        vert = ch.upper() in VERTICAL if ch.isupper() else (np.ptp(ys) >= np.ptp(xs))
        if not smooth:  # canes are smooth: no grain, their roundness comes from the bevel alone
            g = grain(seed * 31 + n, m, vert)
            idx[m] = g[m]

    def at(y, x):
        return a[y, x] if 0 <= y < h and 0 <= x < w else None

    def dep(y, x):
        if not (0 <= y < h and 0 <= x < w):
            return 0
        return depth[y, x] if wood[y, x] else (0 if a[y, x] in "hrkob~" else -9)

    for y in range(h):
        for x in range(w):
            if not wood[y, x]:
                continue
            ch, d = a[y, x], depth[y, x]
            v = idx[y, x]
            if d == 0:
                if at(y - 1, x) != ch:
                    v += 2
                elif at(y, x - 1) != ch:
                    v += 1
                if at(y + 1, x) != ch:
                    v = 2 if at(y + 1, x) is not None else 3
                elif at(y, x + 1) != ch:
                    v -= 1
            else:  # a sunk floor: shadowed under the frame above and left, lit against the frame below and right
                if dep(y - 1, x) > d:
                    v = 1
                elif dep(y, x - 1) > d:
                    v = 2
                elif dep(y + 1, x) > d or dep(y, x + 1) > d:
                    v += 1
                else:
                    v -= 1
            # cast shadow under metal and under the far edge of an opening
            if 0 < y and a[y - 1, x] in "hrkb~":
                v -= 1
            idx[y, x] = int(np.clip(v, 0, 7))

    for y in range(h):
        for x in range(w):
            c = a[y, x]
            if c == ".":
                mat[y, x] = "."
            elif c in "hrkob~":
                mat[y, x] = c
                same = "hkob" if c in "hkob" else c
                up = y > 0 and a[y - 1, x] in same
                down = y < h - 1 and a[y + 1, x] in same
                if c == "o":  # a rivet on a strap catches the light; a lone stud is a step down
                    idx[y, x] = 5 if down else 4
                elif c == "~":  # a twisted cord: strands lean one way, lit on top
                    idx[y, x] = (5 if (x + y) % 3 else 3) if not up else (3 if (x + y) % 3 else 1)
                else:
                    idx[y, x] = 4 if not up else 1 if not down else 3
                    if c == "k" and not up and (x == 0 or a[y, x - 1] != c):
                        idx[y, x] = 5
    return mat, idx


def render(art: list[str], seed: int, wood: list[str], metal: str) -> Image.Image:
    mat, idx = shade(art, seed, smooth=metal == "rope")
    h, w = mat.shape
    out = np.zeros((h, w, 4), np.uint8)
    for y in range(h):
        for x in range(w):
            m = mat[y, x]
            if m == ".":
                continue
            ramp = wood if m == "w" else METALS["rope"] if m == "~" else METALS[metal]
            i = int(np.clip(idx[y, x] if m == "w" else idx[y, x] * (len(ramp) - 1) / 5, 0, len(ramp) - 1))
            hx = ramp[i]
            out[y, x] = [int(hx[0:2], 16), int(hx[2:4], 16), int(hx[4:6], 16), 255]
    return Image.fromarray(out, "RGBA")


def item(art: list[str], seed: int, wood: list[str], metal: str) -> Image.Image:
    """The door as an item: its own 10x16 drawing of the same build, shaded at that size (so the bevels stay
    crisp), openings a flat dark, and a closed one-pixel rim in the wood's darkest shade (docs/sprite-style.md)."""
    small = render(art, seed, wood, metal)
    a = np.array(small)
    rgb = lambda h: [int(h[i:i + 2], 16) for i in (0, 2, 4)] + [255]
    deep = "%02x%02x%02x" % tuple(int(int(wood[0][i:i + 2], 16) * 0.6) for i in (0, 2, 4))
    a[a[..., 3] == 0] = rgb(deep)  # an opening is darker than the rim, so a light by the stile still reads
    a[:, 0] = a[:, -1] = a[0, :] = a[-1, :] = rgb(wood[0])
    out = np.zeros((16, 16, 4), np.uint8)
    out[:, 3:13] = a
    return Image.fromarray(out, "RGBA")


# ---------------------------------------------------------------- the woods' joinery

def _fielded(rows: int, _x0: int, w: int, fl: str, rc: str) -> list[str]:
    """A sunk panel w wide: a one-pixel floor (rc) round a raised field (fl)."""
    out = []
    for y in range(rows):
        if y in (0, rows - 1):
            out.append(rc * w)
        else:
            out.append(rc + fl * (w - 2) + rc)
    return out


def frame_door(top: list[str], lower: list[str], stile: int = 2, rail: int = 2, lock: int = 3, bottom: int = 3) -> list[str]:
    """Stiles L/R full height; top rail T, lock rail M and bottom rail B between them; `top` and `lower` fill
    the openings (each row 16 - 2*stile wide)."""
    inner = 16 - 2 * stile
    rows = ["L" * stile + "T" * inner + "R" * stile for _ in range(rail)]
    rows += ["L" * stile + r + "R" * stile for r in top]
    rows += ["L" * stile + "M" * inner + "R" * stile for _ in range(lock)]
    rows += ["L" * stile + r + "R" * stile for r in lower]
    rows += ["L" * stile + "B" * inner + "R" * stile for _ in range(bottom)]
    assert len(rows) == 32 and all(len(r) == 16 for r in rows), (len(rows), [len(r) for r in rows])
    return rows


def frame_trap(inner: list[str], side: int = 2) -> list[str]:
    rows = ["T" * 16 for _ in range(side)]
    rows += ["L" * side + r + "R" * side for r in inner]
    rows += ["B" * 16 for _ in range(side)]
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    return rows


def overlay(art: list[str], marks: dict[tuple[int, int], str]) -> list[str]:
    rows = [list(r) for r in art]
    for (x, y), c in marks.items():
        rows[y][x] = c
    return ["".join(r) for r in rows]


def strap(y: int, length: int, rivets=(1,), tip: bool = True) -> dict[tuple[int, int], str]:
    """A strap hinge from the hinge edge: two rows, rivets on the upper row, a spear tip."""
    m = {}
    for x in range(length):
        m[(x, y)] = "o" if x in rivets else "h"
        m[(x, y + 1)] = "h"
    if tip:
        m[(length, y)] = "h"
        m[(length, y + 1)] = "h"
        m[(length + 1, y)] = "h"
    return m


def ring(x: int, y: int) -> dict[tuple[int, int], str]:
    """A drop ring under its staple: the staple at (x+1, y), the 3x3 ring below it, wood showing through."""
    m = {(x + 1, y): "k"}
    for dx in range(3):
        m[(x + dx, y + 1)] = "r"
        m[(x + dx, y + 3)] = "r"
    m[(x, y + 2)] = "r"
    m[(x + 2, y + 2)] = "r"
    return m


def knob(x: int, y: int) -> dict[tuple[int, int], str]:
    return {(x, y): "k", (x + 1, y): "k", (x, y + 1): "k", (x + 1, y + 1): "k"}


def dark_oak():
    up = [a + "CC" + b for a, b in zip(_fielded(12, 0, 5, "F", "p"), _fielded(12, 0, 5, "G", "q"))]
    lo = [a + "CC" + b for a, b in zip(_fielded(12, 0, 5, "H", "s"), _fielded(12, 0, 5, "I", "u"))]
    d = frame_door(up, lo, rail=2, lock=3, bottom=3)
    d = overlay(d, {**strap(4, 4, rivets=(1, 3)), **strap(26, 4, rivets=(1, 3)), **ring(11, 14)})
    t_in = [a + "CC" + b for a, b in zip(_fielded(5, 0, 5, "F", "p"), _fielded(5, 0, 5, "G", "q"))]
    t_in += ["MMMMMMMMMMMM"]
    t_in += [a + "CC" + b for a, b in zip(_fielded(6, 0, 5, "H", "s"), _fielded(6, 0, 5, "I", "u"))]
    t = overlay(frame_trap(t_in), {**strap(3, 3, rivets=(1,)), **strap(11, 3, rivets=(1,))})
    return d, t, "iron"


def oak():
    light = lambda: ["....VV...." for _ in range(4)]
    top = light() + ["NNNNVVOOOO"] + light()
    lo = [a + b for a, b in zip(_fielded(13, 0, 5, "F", "p"), _fielded(13, 0, 5, "G", "q"))]
    d = frame_door(top, lo, stile=3, rail=3, lock=3, bottom=4)
    d = overlay(d, {**strap(3, 4, rivets=(1,)), **strap(27, 4, rivets=(1,)), **ring(10, 12)})
    t_in = ["...." + "VV" + "...." for _ in range(4)]
    t_in += ["NNNNVVOOOO"]
    t_in += [a + b for a, b in zip(_fielded(5, 0, 5, "F", "p"), _fielded(5, 0, 5, "G", "q"))]
    t = overlay(frame_trap(t_in, side=3), {(0, 4): "h", (1, 4): "h", (0, 11): "h", (1, 11): "h"})
    return d, t, "iron"


def spruce():
    boards = "AAAADDDDEEEEGGGG"
    d = [boards for _ in range(32)]
    for y in (10, 11, 12):  # a barred spy hatch
        rows = list(d[y])
        for x in (8, 10):
            rows[x] = "."
        rows[9] = "b"
        d[y] = "".join(rows)
    d[9] = d[9][:7] + "XXXXX" + d[9][12:]
    d[13] = d[13][:7] + "XXXXX" + d[13][12:]
    for y in (10, 11, 12):
        d[y] = d[y][:7] + "X" + d[y][8:11] + "X" + d[y][12:]
    marks = {**strap(4, 11, rivets=(1, 5, 9)), **strap(25, 11, rivets=(1, 5, 9)), **ring(11, 15)}
    d = overlay(d, marks)
    t = [boards for _ in range(16)]
    t = overlay(t, {**strap(3, 11, rivets=(1, 5, 9)), **strap(11, 11, rivets=(1, 5, 9))})
    return d, t, "iron"


def birch():
    def lattice(rows: int) -> list[str]:
        out = []
        for y in range(rows):
            if y % 3 == 0:
                out.append("NNNNNNNNNN")
            else:
                out.append("N..N..N..N")
        return out
    top = lattice(10)
    lo = _fielded(13, 0, 10, "F", "p")
    d = frame_door(top, lo, stile=3, rail=3, lock=3, bottom=3)
    d = overlay(d, {(0, 5): "h", (0, 6): "h", (1, 5): "h", (0, 26): "h", (0, 27): "h", (1, 26): "h", **knob(11, 14)})
    t_in = lattice(10)
    t = overlay(frame_trap(t_in, side=3), {(0, 4): "h", (1, 4): "h", (0, 11): "h", (1, 11): "h"})
    return d, t, "brass"


def jungle():
    def diamonds(rows: int, w: int = 10) -> list[str]:
        return ["".join("N" if (x + y) % 5 == 2 or (x - y) % 5 == 2 else "." for x in range(w)) for y in range(rows)]
    top = diamonds(11)
    lo = []
    for y in range(12):  # sunk horizontal tongue boards
        lo.append(("a", "c", "e")[(y // 4) % 3] * 10 if y % 4 != 3 else "g" * 10)
    d = frame_door(top, lo, stile=3, rail=3, lock=3, bottom=3)
    d = overlay(d, {**strap(4, 3, rivets=(1,)), **strap(26, 3, rivets=(1,)), **ring(10, 14)})
    t = overlay(frame_trap(diamonds(10), side=3), {(0, 5): "h", (1, 5): "h", (0, 10): "h", (1, 10): "h"})
    return d, t, "brass"


def acacia():
    """Two tall slit lights over sunk vertical boards, copper furniture."""
    top = ["N" + ".." + "NNNNNN" + ".." + "N" if 0 < y < 10 else "N" * 12 for y in range(11)]
    lo = ["aaaacccceeee" for _ in range(12)]
    d = frame_door(top, lo, rail=3, lock=3, bottom=3)
    d = overlay(d, {**strap(4, 3, rivets=(1,)), **strap(26, 3, rivets=(1,)), **knob(11, 15)})
    t_in = ["N" + ".." + "NNNNNN" + ".." + "N" if 1 < y < 10 else "N" * 12 for y in range(12)]
    t = overlay(frame_trap(t_in), {(0, 4): "h", (1, 4): "h", (0, 11): "h", (1, 11): "h"})
    return d, t, "copper"


def mangrove():
    def arch(rows: int, w: int = 4) -> list[str]:
        out = ["X" + "X" * w + "X"]
        out.append("X" + "X" + "." * (w - 2) + "X" + "X")
        out += ["X" + "." * w + "X" for _ in range(rows - 3)]
        out.append("X" * (w + 2))
        return out
    left = arch(11)
    right = [r.replace("X", "Y") for r in arch(11)]
    top = [a.replace("X", "S") + b.replace("Y", "W") for a, b in zip(left, right)]
    lo = [a + b for a, b in zip(_fielded(13, 0, 6, "F", "p"), _fielded(13, 0, 6, "G", "q"))]
    d = frame_door(top, lo, rail=2, lock=3, bottom=3)
    d = overlay(d, {**strap(3, 4, rivets=(1, 3)), **strap(27, 4, rivets=(1, 3)), **ring(10, 13)})
    t_in = [a + b for a, b in zip(_fielded(12, 0, 6, "F", "p"), _fielded(12, 0, 6, "G", "q"))]
    t = overlay(frame_trap(t_in), {**strap(4, 2), **strap(10, 2)})
    return d, t, "iron"


def porthole(rows: int, w: int, r: float, bars: bool) -> list[str]:
    """A round light rimmed in metal ('r'), optionally crossed by bars; the rest one wood piece N."""
    cx, cy = (w - 1) / 2, (rows - 1) / 2
    out = []
    for y in range(rows):
        row = ""
        for x in range(w):
            dd = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            bar = bars and (abs(x - cx) < 0.6 or abs(y - cy) < 0.6)
            row += ("b" if bar else ".") if dd < r else "r" if dd < r + 1 else "N"
        out.append(row)
    return out


def cherry():
    top = porthole(11, 10, 3.0, False)
    lo = _fielded(6, 0, 10, "F", "p") + ["XXXXXXXXXX"] + _fielded(6, 0, 10, "G", "q")
    d = frame_door(top, lo, stile=3, rail=2, lock=3, bottom=3)
    d = overlay(d, {(0, 4): "h", (1, 4): "h", (0, 5): "h", (0, 26): "h", (1, 26): "h", (0, 27): "h",
                    **knob(11, 14)})
    t = overlay(frame_trap(porthole(10, 10, 3.0, False), side=3), {(0, 4): "h", (1, 4): "h", (0, 11): "h", (1, 11): "h"})
    return d, t, "brass"


def bamboo():
    """Five canes side by side (3 px each, the last 4), each split into segments at staggered nodes, lashed with
    cord in two bands."""
    pool = "ADEGJPSWVC"
    spans = ((0, 3), (3, 6), (6, 9), (9, 12), (12, 16))

    def canes(rows: int, bands: tuple[int, ...]) -> list[str]:
        g = [[" "] * 16 for _ in range(rows)]
        for p, (x0, x1) in enumerate(spans):
            off = 3  # nodes level across the canes, as cut canes are matched for a door
            for y in range(rows):
                seg = (y + 8 - off) // 8
                for x in range(x0, x1):
                    g[y][x] = pool[(3 * p + seg) % len(pool)]
        for y in bands:
            g[y] = list("~" * 16)
        return ["".join(r) for r in g]
    d = canes(32, (5, 6, 25, 26))
    t = canes(16, (3, 4, 11, 12))
    return d, t, "rope"


def crimson():
    top = ["".join("." if x in (2, 3, 6, 7) else "N" for x in range(10)) if 0 < y < 10 else "N" * 10
           for y in range(11)]
    lo = []
    for y in range(12):
        lo.append(("a", "c", "e", "f")[(y // 3) % 4] * 10 if y % 3 != 2 else "g" * 10)
    d = frame_door(top, lo, stile=3, rail=3, lock=3, bottom=3)
    studs = {(x, y): "o" for x in (4, 8, 11) for y in (18, 21, 24, 27)}
    d = overlay(d, {**studs, **strap(4, 3, rivets=(1,)), **strap(27, 3, rivets=(1,)), **ring(10, 14)})
    t_top = ["".join("." if x in (2, 3, 6, 7) else "N" for x in range(10)) if 1 < y < 8 else "N" * 10
             for y in range(10)]
    t = overlay(frame_trap(t_top, side=3), {(0, 4): "h", (1, 4): "h", (0, 11): "h", (1, 11): "h"})
    return d, t, "gold"


def warped():
    top = porthole(12, 12, 3.6, True)
    lo = _fielded(11, 0, 12, "F", "p")
    d = frame_door(top, lo, rail=3, lock=3, bottom=3)
    d = overlay(d, {**strap(4, 3, rivets=(1,)), **strap(26, 3, rivets=(1,)), **knob(11, 16)})
    t = overlay(frame_trap(porthole(12, 12, 3.6, True)), {**strap(3, 2), **strap(11, 2)})
    return d, t, "brass"


# ---------------------------------------------------------------- the door items: the same builds drawn at 10x16

def item_door(top: list[str], lower: list[str], marks: dict | None = None, frame: bool = True) -> list[str]:
    if frame:  # the bottom rail takes the rows the drawing leaves
        rows = (["L" + "T" * 8 + "R"] + ["L" + r + "R" for r in top] + ["L" + "M" * 8 + "R"] +
                ["L" + r + "R" for r in lower])
        rows += ["L" + "B" * 8 + "R"] * (16 - len(rows))
    else:
        rows = top + lower
    assert len(rows) == 16 and all(len(r) == 10 for r in rows), (len(rows), [len(r) for r in rows])
    return overlay(rows, marks or {})


def _pair(rows: int, w: int, a: str, b: str, mid: str = "") -> list[str]:
    sunk = {"F": "p", "G": "q", "H": "s", "I": "u"}  # never h, k, o, r or b: those are metal
    return [x + mid + y for x, y in zip(_fielded(rows, 0, w, a, sunk[a]), _fielded(rows, 0, w, b, sunk[b]))]


ITEMS = {
    "oak": lambda: item_door(["N..VV..O"] * 2 + ["NNNVVOOO"] + ["N..VV..O"] * 2, _pair(7, 4, "F", "G"),
                             {(0, 2): "h", (0, 12): "h", (7, 7): "k"}),
    "spruce": lambda: item_door(["AAADDDEEEE"] * 16, [], {**{(x, 2): "h" for x in range(8)},
                                **{(x, 13): "h" for x in range(8)}, (5, 5): ".", (7, 5): ".", (6, 5): "b",
                                (7, 8): "k"}, frame=False),
    "birch": lambda: item_door(["..N..N.."] * 2 + ["N" * 8] + ["..N..N.."] * 2, _fielded(7, 0, 8, "F", "p"),
                               {(0, 2): "h", (0, 12): "h", (7, 7): "k"}),
    "jungle": lambda: item_door(["".join("N" if (x + y) % 4 == 1 or (x - y) % 4 == 1 else "." for x in range(8))
                                 for y in range(5)], ["aaaaaaaa", "aaaaaaaa", "gggggggg", "cccccccc", "cccccccc",
                                                      "gggggggg", "eeeeeeee"], {(0, 2): "h", (0, 12): "h", (7, 7): "k"}),
    "acacia": lambda: item_door(["NN.NN.NN"] * 5, ["aaaacccc"] * 7, {(0, 2): "h", (0, 12): "h", (7, 7): "k"}),
    "dark_oak": lambda: item_door(_pair(5, 3, "F", "G", "CC"), _pair(7, 3, "H", "I", "CC"),
                                  {(0, 2): "h", (1, 2): "h", (0, 12): "h", (1, 12): "h", (7, 6): "k", (7, 7): "k"}),
    "mangrove": lambda: item_door(["SSSSWWWW", "SS.SW.WW"] + ["S..SW..W"] * 2 + ["SSSSWWWW"], _pair(7, 4, "F", "G"),
                                  {(0, 2): "h", (0, 12): "h", (7, 7): "k"}),
    "cherry": lambda: item_door(["NNNNNNNN", "NNrrrrNN", "Nr....rN", "Nr....rN", "NNrrrrNN"], _fielded(7, 0, 8, "F", "p"),
                                {(0, 2): "h", (0, 12): "h", (7, 7): "k"}),
    "bamboo": lambda: item_door(["AAADDDEEEE"] * 5 + ["PPPSSSWWWW"] * 8 + ["AAADDDEEEE"] * 3, [],
                                {**{(x, 3): "~" for x in range(10)}, **{(x, 11): "~" for x in range(10)}},
                                frame=False),
    "crimson": lambda: item_door(["NN.NN.NN"] * 5, ["aaaaaaaa", "aaaaaaaa", "gggggggg", "cccccccc", "cccccccc",
                                                    "gggggggg", "eeeeeeee"],
                                 {(0, 2): "h", (0, 12): "h", (7, 7): "k", (3, 9): "o", (6, 9): "o", (3, 12): "o",
                                  (6, 12): "o"}),
    "warped": lambda: item_door(["NNrrrrNN", "Nr.bb.rN", "NrbbbbrN", "Nr.bb.rN", "NNrrrrNN"],
                                _fielded(7, 0, 8, "F", "p"), {(0, 2): "h", (0, 12): "h", (7, 7): "k"}),
}


DOORS = {
    "oak": (oak, 7101), "spruce": (spruce, 7121), "birch": (birch, 7141), "jungle": (jungle, 7161),
    "acacia": (acacia, 7181), "dark_oak": (dark_oak, 7201), "mangrove": (mangrove, 7221), "cherry": (cherry, 7241),
    "bamboo": (bamboo, 7261), "crimson": (crimson, 7281), "warped": (warped, 7301),
}


@dataclass
class Out:
    door_top: Image.Image
    door_bottom: Image.Image
    trapdoor: Image.Image
    item: Image.Image


def build(wood: str) -> Out:
    fn, seed = DOORS[wood]
    door, trap, metal = fn()
    ramp = wood_ramp(PLANKS[wood].split(), DARK.get(wood, 0.62), LIGHT.get(wood, 1.16))
    full = render(door, seed, ramp, metal)
    return Out(full.crop((0, 0, 16, 16)), full.crop((0, 16, 16, 32)), render(trap, seed + 7, ramp, metal),
               item(ITEMS[wood](), seed + 13, ramp, metal))


def files() -> dict[Path, Image.Image]:
    out = {}
    for w in DOORS:
        o = build(w)
        out[PACK / f"block/{w}_door_top.png"] = o.door_top
        out[PACK / f"block/{w}_door_bottom.png"] = o.door_bottom
        out[PACK / f"block/{w}_trapdoor.png"] = o.trapdoor
        out[PACK / f"item/{w}_door.png"] = o.item
    return out


def png(im: Image.Image) -> bytes:
    b = io.BytesIO()
    im.save(b, "PNG", optimize=True)
    return b.getvalue()


def sheet(path: Path, vanilla: Path | None, scale: int = 6):
    ws = list(DOORS)
    cw = 16 * scale + 8
    rows = 2 if vanilla else 1
    hgt = (32 * scale + 16 * scale + 16 * scale + 40)
    im = Image.new("RGBA", (len(ws) * cw + 8, rows * hgt + 8), (38, 38, 42, 255))

    def put(src: Image.Image, x: int, y: int, s: int = scale):
        im.alpha_composite(src.convert("RGBA").resize((src.width * s, src.height * s), Image.NEAREST), (x, y))

    for i, w in enumerate(ws):
        x = 8 + i * cw
        sets = []
        if vanilla:
            v = lambda n: Image.open(vanilla / f"{n}.png")
            sets.append((v(f"{w}_door_top"), v(f"{w}_door_bottom"), v(f"{w}_trapdoor"), v(f"item_{w}_door")))
        o = build(w)
        sets.append((o.door_top, o.door_bottom, o.trapdoor, o.item))
        for r, (t, b, tr, it) in enumerate(sets):
            y = 8 + r * hgt
            put(t, x, y)
            put(b, x, y + 16 * scale)
            put(tr, x, y + 32 * scale + 8)
            put(it, x, y + 48 * scale + 16, scale)
    im.save(path)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--vanilla", type=Path, help="folder of vanilla's door, trapdoor and item_<wood>_door PNGs")
    a = ap.parse_args()
    if a.sheet:
        sheet(a.sheet, a.vanilla)
        return 0
    stale = []
    for p, im in files().items():
        data = png(im)
        if a.check:
            if not p.exists() or np.array(Image.open(p).convert("RGBA")).tobytes() != np.array(im).tobytes():
                stale.append(p)
        else:
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(data)
    for p in stale:
        print("stale:", p.relative_to(ROOT))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
