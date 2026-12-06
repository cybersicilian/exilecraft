"""Sleepers' hair and beards: strands painted on the head, volume on the hat overlay (which stands off the head in the
game), and boxes for what hangs or stands clear of it: buns, tails, braids, fins, long backs, beards.

A style's rows are covered from the top: front (per column), sides (by distance from the front), back (per column).
`over` says how far the overlay's rows fall short of the base's (None: no overlay); the rest are read in `draw`.
"""
from __future__ import annotations

from typing import Callable

import numpy as np

from skin_kit import HAT, HEAD, Box, Layer
from shapes import Cube, Shape

FRINGE = [3, 2, 2, 1, 2, 2, 1, 3]
STYLES: dict[str, dict] = {
    "cropped": {"front": FRINGE, "side": [3, 3, 3, 4, 4, 5, 5, 5], "back": [5, 5, 6, 5, 5, 6, 5, 5]},
    "parted": {"front": [2, 2, 2, 1, 1, 2, 3, 3], "side": [3, 3, 4, 4, 5, 5, 6, 6], "back": [6] * 8, "part": 5},
    "bob": {"front": [7, 3, 2, 1, 1, 2, 3, 7], "side": [7] * 8, "back": [7] * 8, "thin_brows": True, "over": 0},
    "long": {"front": [8, 3, 2, 2, 2, 2, 3, 8], "side": [8] * 8, "back": [8] * 8, "fall": (6, 8), "over": 0},
    "tied": {"front": [3, 2, 1, 1, 1, 1, 2, 3], "side": [2, 2, 3, 3, 4, 5, 6, 7], "back": [7] * 8},
    "curly": {"front": [4, 3, 3, 2, 3, 2, 3, 4], "side": [6, 6, 7, 6, 7, 6, 7, 7], "back": [7] * 8, "curls": True, "over": 0},
    "braid": {"front": [4, 2, 2, 1, 1, 2, 2, 4], "side": [3, 3, 4, 4, 5, 6, 7, 7], "back": [7] * 8, "thin_brows": True},
    "bun": {"front": [3, 2, 1, 1, 1, 1, 2, 3], "side": [2, 2, 3, 3, 4, 5, 6, 6], "back": [6] * 8, "thin_brows": True},
    "receding": {"front": [0] * 8, "side": [0, 0, 1, 3, 4, 5, 5, 5], "back": [5, 5, 6, 6, 6, 6, 5, 5], "crown": True},
    "buzzed": {"front": [1] * 8, "side": [2, 2, 2, 3, 3, 3, 4, 4], "back": [4] * 8, "short": True, "over": None},
    "widows_peak": {"front": [3, 2, 1, 2, 2, 1, 2, 3], "side": [3, 3, 4, 4, 5, 5, 6, 6], "back": [6] * 8},
    "slicked": {"front": [1] * 8, "side": [2, 3, 3, 4, 5, 6, 7, 7], "back": [8] * 8, "over": None, "combed": True},
    "fringe": {"front": [4, 3, 3, 3, 3, 3, 3, 4], "side": [6, 6, 6, 6, 7, 7, 7, 7], "back": [7] * 8, "thin_brows": True,
               "over": 0},
    "bowl": {"front": [3] * 8, "side": [4] * 8, "back": [5] * 8, "over": 0},
    "swept": {"front": [4, 4, 3, 2, 1, 1, 1, 2], "side": [4, 4, 4, 5, 5, 5, 6, 6], "back": [6] * 8},
    "undercut": {"front": [2, 2, 2, 2, 2, 1, 1, 1], "side": [2, 2, 2, 2, 3, 3, 3, 3], "back": [4] * 8, "shaved": True,
                 "over": None},
    "pompadour": {"front": [2, 1, 1, 1, 1, 1, 1, 2], "side": [3, 3, 4, 4, 5, 5, 6, 6], "back": [6] * 8},
    "mohawk": {"front": [0, 0, 0, 2, 2, 0, 0, 0], "side": [0] * 8, "back": [0, 0, 0, 7, 7, 0, 0, 0], "strip": True, "over": None},
    "topknot": {"front": [2, 1, 1, 1, 1, 1, 1, 2], "side": [2] * 8, "back": [3] * 8, "shaved": True, "over": None,
                "combed": True},
    "ponytail": {"front": [3, 2, 1, 1, 1, 1, 2, 3], "side": [2, 2, 3, 3, 4, 4, 5, 5], "back": [5] * 8, "thin_brows": True,
                 "combed": True},
    "pigtails": {"front": [3, 3, 2, 2, 2, 2, 3, 3], "side": [4, 4, 4, 5, 5, 5, 5, 5], "back": [5] * 8, "thin_brows": True,
                 "part": 4},
    "twin_braids": {"front": [4, 3, 2, 1, 1, 2, 3, 4], "side": [6, 6, 6, 6, 7, 7, 7, 7], "back": [7] * 8, "thin_brows": True,
                    "part": 4},
    "crown_braid": {"front": [2, 1, 1, 1, 1, 1, 1, 2], "side": [3, 3, 3, 4, 4, 5, 5, 5], "back": [6] * 8, "thin_brows": True,
                    "over": None},
    "mullet": {"front": [3, 2, 2, 1, 1, 2, 2, 3], "side": [3, 3, 4, 5, 6, 7, 8, 8], "back": [8] * 8, "fall": (4, 6), "over": 1},
    "shag": {"front": [5, 4, 3, 2, 3, 2, 4, 5], "side": [6, 5, 7, 6, 7, 6, 8, 7], "back": [8, 7, 8, 8, 7, 8, 7, 8],
             "fall": (3, 6), "over": 1, "ragged": True},
    "wild": {"front": [4, 3, 4, 2, 3, 4, 2, 4], "side": [6, 5, 6, 7, 6, 7, 6, 7], "back": [7, 8, 7, 8, 8, 7, 8, 7], "over": 1,
             "ragged": True},
    "afro": {"front": [4, 3, 3, 2, 2, 3, 3, 4], "side": [6, 6, 7, 7, 7, 7, 7, 7], "back": [7] * 8, "curls": True, "over": None},
    "dreads": {"front": [4, 2, 2, 2, 2, 2, 2, 4], "side": [7] * 8, "back": [8] * 8, "locks": True, "over": 0},
    "cornrows": {"front": [2, 1, 2, 1, 2, 1, 2, 1], "side": [4] * 8, "back": [8, 6, 8, 6, 8, 6, 8, 6], "rows": True, "over": None},
    "waves": {"front": [7, 4, 2, 1, 1, 2, 4, 7], "side": [8] * 8, "back": [8] * 8, "fall": (5, 8), "over": 0, "thin_brows": True,
              "ragged": True},
    "straight": {"front": [8, 3, 3, 3, 3, 3, 3, 8], "side": [8] * 8, "back": [8] * 8, "fall": (10, 8), "over": 0,
                 "thin_brows": True},
    "side_shave": {"front": [1, 1, 1, 2, 3, 4, 5, 6], "side": [2] * 8, "back": [4, 4, 5, 6, 7, 8, 8, 8], "one_side": True,
                   "thin_brows": True, "over": 1},
    "half_up": {"front": [5, 2, 1, 1, 1, 1, 2, 5], "side": [6, 6, 7, 7, 8, 8, 8, 8], "back": [8] * 8, "fall": (5, 8),
                "thin_brows": True, "over": 1},
    "tonsure": {"front": [2] * 8, "side": [3, 3, 3, 4, 4, 5, 5, 5], "back": [5] * 8, "crown": True, "over": 1},
}


def _columns(spec: dict) -> dict[int, int]:
    """Band column -> how many rows its hair falls."""
    out = {}
    fx, bx = HEAD.d, 2 * HEAD.d + HEAD.w
    for i in range(8):
        out[fx + i], out[bx + i] = spec["front"][i], spec["back"][i]
        out[HEAD.d - 1 - i] = out[HEAD.d + HEAD.w + i] = spec["side"][i]
    return out


def _strands(W: int, H: int, seed: int, spec: dict) -> np.ndarray:
    """Shades for a band of hair: each strand keeps its own shade from root to tip, with a sheen across the crown."""
    r = np.random.default_rng(seed)
    base = r.choice([1, 2, 2, 3], size=W)
    for x in range(1, W):  # strands come in locks, not one by one
        if r.random() < 0.45:
            base[x] = base[x - 1]
    out = np.tile(base, (H, 1))
    if spec.get("curls"):
        out = r.choice([1, 2, 2, 3, 4], size=(H, W))
    out[1, :] += 1
    if H > 2:
        out[2, :] += r.random(W) < 0.4
    if spec.get("locks") or spec.get("rows"):
        out[:, ::2] -= 1
    return out


def _paint(L: Layer, box: Box, depth: dict[int, int], seed: int, spec: dict):
    x0, y0, W, H = box.band()
    n = _strands(W, H, seed, spec)
    for col, d in depth.items():
        for y in range(min(d, H)):
            L.put(x0 + col, y0 + y, "hair", int(np.clip(n[y, col] - (y == d - 1), 0, 5)))


def _crown(L: Layer, box: Box, seed: int, spec: dict):
    """The top of the head: strands running back from the front edge."""
    tx, ty, w, d = box.top()
    r = np.random.default_rng(seed)
    base = r.choice([2, 2, 3, 3, 4], size=w)
    for y in range(d):
        for x in range(w):
            s = int(base[x]) - (y < 2) + (r.random() < 0.12) if not spec.get("curls") else int(r.choice([1, 2, 3, 3, 4]))
            if spec.get("rows"):
                s = 1 + 2 * (x % 2 == 0)
            L.put(tx + x, ty + y, "hair", min(5, max(0, s)))
    if spec.get("crown"):
        for y in range(1, d - 2):
            for x in range(1, w - 1):
                L.erase(tx + x, ty + y)
    if spec.get("strip"):
        for y in range(d):
            for x in range(w):
                if x not in (3, 4):
                    L.erase(tx + x, ty + y)
    if "part" in spec:
        for y in range(5):
            L.put(tx + spec["part"], ty + d - 1 - y, "hair", 0)


def _tuft(L: Layer, box: Box, rag: int):
    """Cuts a hanging box's lower edge into points."""
    x0, y0, W, H = box.band()
    for x in range(W):
        for y in range(H - (x * 2 + rag) % 3, H):
            L.erase(x0 + x, y0 + y)
    bx, by, w, d = box.bottom()
    for y in range(d):
        for x in range(w):
            L.erase(bx + x, by + y)


def _plait(L: Layer, box: Box):
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(W):
            L.put(x0 + x, y0 + y, "hair", (1, 3, 4, 2)[(x + y * (1 if x % 2 else 3)) % 4])


def _coil(L: Layer, box: Box):
    """A knot of hair wound on itself: a dark line round its middle."""
    x0, y0, W, H = box.band()
    for x in range(W):
        L.put(x0 + x, y0 + H // 2, "hair", 1)
    fx, fy, w, h = box.face("back")
    for x in range(1, w - 1):
        for y in range(1, h - 1):
            L.put(fx + x, fy + y, "hair", 1 if (x + y) % 2 else 4)


def _tie(S: Shape, at, size, bone="head", mat="rope", **kw) -> Cube:
    return S.cube(bone, at, size, mat, shades=(2, 3), weights=(1, 1), grow=(0.15, 0, 0.15), **kw)


def draw(name: str, seed: int, L: Layer, S: Shape):
    spec = STYLES[name]
    depth = _columns(spec)
    _paint(L, HEAD, depth, seed, spec)
    _crown(L, HEAD, seed + 5, spec)
    over = spec.get("over", 2)
    if over is not None:
        # the overlay stands off the head: it starts on the crown and stops short of the hairline, so the face is bare
        short = {c: max(0, d - over - (HEAD.d <= c < HEAD.d + HEAD.w and over == 0 and d < 7)) for c, d in depth.items()}
        _paint(L, HAT, short, seed + 70, spec)
        _crown(L, HAT, seed + 75, spec)
        if spec.get("ragged"):
            x0, y0, W, H = HAT.band()
            for c, d in short.items():
                if d > 2 and (c * 7 + d) % 3 == 0:
                    L.erase(x0 + c, y0 + d - 1)
    if spec.get("short") or spec.get("shaved"):
        for side in ("right", "left", "back", "front", "top"):
            x0, y0, w, h = HEAD.top() if side == "top" else HEAD.face(side)
            if side in ("front", "top") and not spec.get("short"):
                continue
            for y in range(h):
                for x in range(w):
                    if L.alpha[y0 + y, x0 + x]:
                        L.idx[y0 + y, x0 + x] = 1 if (x + y) % 3 else 0
    if spec.get("combed"):
        for y in range(8):
            for x in range(8):
                L.shift(HEAD.top()[0] + x, HEAD.top()[1] + y, 1 if x % 3 == 0 else 0)
    hx, hy, _, _ = HEAD.face("front")
    for x in ((2, 5) if spec.get("thin_brows") else (1, 2, 5, 6)):
        if spec["front"][x] <= 3:
            L.put(hx + x, hy + 3, "hair", 0)
    _boxes(name, spec, S, seed)
    if spec.get("one_side"):
        x0, y0, w, _ = HEAD.face("left")
        for y in range(7):
            for x in range(w):
                L.put(x0 + x, y0 + y, "hair", 2 + (x % 3 == 0) - (y == 6))
        S.cube("head", (3.7, -8.4, -4.3), (1, 10, 8), "hair", seed, paint=lambda l, b: _tuft(l, b, 1))
        S.cube("head", (-1, -9, -4.4), (5, 1, 8), "hair", seed + 1)


def _boxes(name: str, spec: dict, S: Shape, s: int):
    def box(at, size, seed=0, paint=None, **kw):
        return S.cube("head", at, size, "hair", s + seed, shades=(1, 2, 3), weights=(2, 4, 2), paint=paint, **kw)

    if "fall" in spec:
        rows, w = spec["fall"]
        rag = (lambda l, b: _tuft(l, b, 0)) if name != "straight" else None
        box((-w / 2, -0.5, 3.1), (w, rows, 2), 1, rag, pivot=(0, 0, 4), turn=(4, 0, 0), sway=1.5)
        if w == 8 and name != "half_up":
            S.pair(("head", "head"), (-4.7, -1, -3), (1, min(rows, 6), 5), mat="hair", seed=s + 2, paint=lambda l, b: _tuft(l, b, 1))
    if name in ("bun", "half_up"):
        size = 4 if name == "bun" else 3
        S.cube("head", (-size / 2, -6.8, 4.2), (size, size, 3), "hair", s + 3, shades=(2, 3, 4), weights=(1, 2, 2),
               paint=lambda l, b: _coil(l, b))
    if name == "topknot":
        _tie(S, (-1, -9.2, 0), (2, 1, 2))
        box((-1.5, -12, -0.5), (3, 3, 3), 3)
    if name == "ponytail":
        _tie(S, (-1, -6.5, 3.6), (2, 2, 2))
        box((-1.5, -7, 5), (3, 3, 2), 3, pivot=(0, -6, 5), turn=(8, 0, 0))
        box((-1, -5, 5.2), (2, 9, 2), 4, lambda l, b: _tuft(l, b, 1), pivot=(0, -5, 5), turn=(10, 0, 0), sway=5)
    if name == "tied":
        _tie(S, (-1, -2.5, 3.4), (2, 1, 2))
        box((-1, -1.6, 3.4), (2, 8, 2), 3, lambda l, b: _tuft(l, b, 0), pivot=(0, -2, 4), turn=(6, 0, 0), sway=3)
    if name == "pigtails":
        _tie(S, (-5.6, -5.5, -1), (2, 2, 2))
        _tie(S, (3.6, -5.5, -1), (2, 2, 2), like=S.cubes[-1])
        S.pair(("head", "head"), (-6.6, -5, -1.2), (2, 8, 2), mat="hair", seed=s + 3, pivot=(-5, -5, 0), turn=(0, 0, 12), sway=4,
               paint=lambda l, b: _tuft(l, b, 1))
    if name == "braid":
        for i, (y, h, g) in enumerate(((-2, 4, 0.3), (2, 4, 0.1), (6, 3, -0.15))):
            box((-1, y, 3.4 + i * 0.1), (2, h, 2), 3 + i, _plait, grow=(g, 0, g), pivot=(0, -2, 4), turn=(5, 0, 0), sway=3)
        _tie(S, (-1, 8.6, 3.7), (2, 1, 2), pivot=(0, -2, 4), turn=(5, 0, 0), sway=3)
    if name == "twin_braids":
        S.pair(("head", "head"), (-4.6, -1.5, -4.9), (2, 8, 2), mat="hair", seed=s + 3, paint=_plait, sway=1.5, pivot=(-3.6, -1.5, -4))
        _tie(S, (-4.6, 6, -4.9), (2, 1, 2), pivot=(-3.6, -1.5, -4), sway=1.5)
        _tie(S, (2.6, 6, -4.9), (2, 1, 2), like=S.cubes[-1], pivot=(3.6, -1.5, -4), sway=1.5)
    if name == "crown_braid":
        for at, size, seed in (((-4.5, -8.2, -5), (9, 2, 1), 3), ((-4.5, -8.2, 4), (9, 2, 1), 4)):
            box(at, size, seed, _plait)
        S.pair(("head", "head"), (-5, -8.2, -4), (1, 2, 8), mat="hair", seed=s + 5, paint=_plait)
    if name == "mohawk":
        box((-1, -12, -4.6), (2, 4, 5), 3, lambda l, b: _spikes(l, b))
        box((-1, -11.5, 0.4), (2, 4, 5), 4, lambda l, b: _spikes(l, b), pivot=(0, -8, 2), turn=(-14, 0, 0))
        box((-1, -7.5, 4), (2, 6, 1), 5, lambda l, b: _tuft(l, b, 1))
    if name == "pompadour":
        box((-4, -10.6, -5.4), (8, 3, 4), 3, grow=(0.1, 0, 0), pivot=(0, -8, -2), turn=(-8, 0, 0))
        box((-4, -9.2, -1), (8, 1, 5), 4)
    if name == "swept":
        box((-4.4, -9.6, -5), (6, 2, 5), 3, lambda l, b: _tuft(l, b, 1), pivot=(0, -8, -2), turn=(0, 0, -7))
        box((-1, -9.2, -4.2), (5, 1, 8), 4)
    if name == "undercut":
        box((-4.2, -9.4, -4.6), (8, 2, 9), 3, pivot=(0, -8, 0), turn=(-3, 0, 3))
    if name == "bowl":
        box((-4, -8.8, -4), (8, 1, 8), 3, grow=(0.7, 0, 0.7))
    if name == "afro":
        box((-5, -11, -3.6), (10, 9, 9), 3, grow=(0.6, 0.3, 0.3), lit=False)
        box((-4, -10.2, -5.4), (8, 4, 2), 4, lit=False)
    if name == "curly":
        for i, (x, y, z) in enumerate(((-4.8, -9.6, -4.4), (0.6, -9.8, -4.6), (-4.6, -9.4, 0.8), (1, -9.6, 1.4))):
            box((x, y, z), (4, 3, 4), 3 + i, lit=False)
        S.pair(("head", "head"), (-5.4, -6.4, -1.5), (2, 5, 5), mat="hair", seed=s + 9, lit=False)
    if name == "wild":
        for i, (x, y, z, t) in enumerate(((-3.5, -10.6, -3.4, (-18, 0, -16)), (1, -11, -2, (-10, 0, 14)), (-1.5, -11.2, 0.5, (16, 0, -4)),
                                          (2, -9.4, 2.4, (30, 0, 20)), (-4, -9.4, 2, (28, 0, -22)))):
            box((x, y, z), (3, 4, 2), 3 + i, lambda l, b: _spikes(l, b), pivot=(x + 1.5, y + 4, z + 1), turn=t)
        S.pair(("head", "head"), (-6, -6, -0.5), (2, 3, 3), mat="hair", seed=s + 9, pivot=(-4.5, -4, 1), turn=(0, 0, 24))
    if name == "dreads":
        first = None
        for x in (-4.2, -2.4, -0.6, 1.2, 3):
            first = S.cube("head", (x, -1, 3.4), (1, 9, 1), "hair", s + 3, like=first, pivot=(x + 0.5, -1, 4), turn=(6, 0, x), sway=2,
                           paint=_plait if first is None else None, grow=(0.1, 0, 0.1))
        S.pair(("head", "head"), (-4.9, -1, -2.6), (1, 6, 1), mat="hair", seed=s + 4, paint=_plait, grow=(0.1, 0, 0.1))
        S.pair(("head", "head"), (-4.9, -1, 0.6), (1, 8, 1), mat="hair", seed=s + 5, paint=_plait, grow=(0.1, 0, 0.1))
    if name in MORE_BOXES:
        MORE_BOXES[name](box, S, s)


def _spikes(L: Layer, box: Box):
    """Cuts a standing box's upper edge into points."""
    x0, y0, W, H = box.band()
    for x in range(W):
        for y in range((x * 2 + 1) % 3):
            L.erase(x0 + x, y0 + y)
    tx, ty, w, d = box.top()
    for y in range(d):
        for x in range(w):
            L.erase(tx + x, ty + y)


# ---------------------------------------------------------------- beards

def _jaw(L: Layer, top: int, depth: int, shade: int = 2, sides: int = 3, mat: str = "hair", box: Box = HEAD):
    """Whiskers along the jaw: the chin rows, the face's edges from row `top`, and `sides` columns back on the cheeks."""
    def put(x, y, s):
        L.front(box, x, y, mat, max(0, s))

    for x in range(8):
        for y in range(8 - depth, 8):
            put(x, y, shade + (x % 3 == 1) - (y == 7 and x % 3 != 0))
    for x in (0, 7):
        for y in range(top, 8):
            put(x, y, shade + y % 2)
    for side in ("right", "left"):
        x0, y0, w, _ = box.face(side)
        for f in range(sides):
            for y in range(top, 8):
                L.put(x0 + (w - 1 - f if side == "right" else f), y0 + y, mat, max(0, shade - (f == sides - 1) + (f + y) % 2))
    bx, by, bw, bh = box.bottom()
    for x in range(bw):
        for y in range(bh - 2, bh):
            L.put(bx + x, by + y, mat, 1 if mat == "hair" else 0)


def _mouth(L: Layer, box: Box = HEAD):
    x0, y0, _, _ = box.face("front")
    for x in (3, 4):
        L.erase(x0 + x, y0 + 6)


def _moustache(L: Layer, cols=(2, 3, 4, 5), row: int = 5, box: Box = HAT):
    for x in cols:
        L.front(box, x, row, "hair", 3 if x in (3, 4) else 2)


def _short(L: Layer):
    _jaw(L, 5, 2)
    _moustache(L)
    _mouth(L)
    L.front(HEAD, 3, 5, "hair", 1)
    L.front(HEAD, 4, 5, "hair", 1)


def _full(L: Layer):
    _jaw(L, 4, 2)
    _jaw(L, 5, 2, sides=2, box=HAT)
    _moustache(L, (1, 2, 3, 4, 5, 6))
    _mouth(L)
    _mouth(L, HAT)


def _hang(S: Shape, at, size, s, paint=None, **kw):
    return S.cube("head", at, size, "hair", s, shades=(1, 2, 3), weights=(2, 4, 2), paint=paint, **kw)


def beard_stubble(L, S, s): _jaw(L, 6, 2, shade=1, sides=2, mat="stubble"); _mouth(L)
def beard_moustache(L, S, s): _moustache(L)
def beard_goatee(L, S, s): _moustache(L); _chin(L); _hang(S, (-1.5, -1.2, -5), (3, 2, 1), s)
def beard_chin_strip(L, S, s): _chin(L, (3, 4)); _hang(S, (-1, -1.4, -4.9), (2, 2, 1), s)
def beard_chinstrap(L, S, s): _jaw(L, 3, 1, shade=1, sides=1)
def beard_short(L, S, s): _short(L)
def beard_full(L, S, s): _full(L); _hang(S, (-3.5, -1.8, -5), (7, 2, 2), s, lambda l, b: _tuft(l, b, 1))
def beard_walrus(L, S, s): _hang(S, (-3, -3.1, -5.2), (6, 2, 1), s, lambda l, b: _tuft(l, b, 1))


def _chin(L: Layer, cols=(2, 3, 4, 5)):
    for x in cols:
        L.front(HEAD, x, 7, "hair", 2)
    for x in (cols[0], cols[-1]) if len(cols) > 2 else cols:
        L.front(HEAD, x, 6, "hair", 2)


def beard_handlebar(L, S, s):
    _moustache(L, (1, 2, 3, 4, 5, 6))
    S.pair(("head", "head"), (-4.4, -4.2, -5.1), (1, 2, 1), mat="hair", seed=s, pivot=(-3.5, -3, -4.6), turn=(0, 0, -18))


def beard_sideburns(L, S, s):
    S.pair(("head", "head"), (-4.5, -5, -3.4), (1, 4, 2), mat="hair", seed=s, paint=lambda l, b: _tuft(l, b, 1))


def beard_mutton_chops(L, S, s):
    _jaw(L, 3, 1, sides=3)
    for x in (2, 3, 4, 5):
        L.erase(HEAD.face("front")[0] + x, HEAD.face("front")[1] + 7)
    S.pair(("head", "head"), (-4.7, -4.4, -4.5), (1, 5, 4), mat="hair", seed=s, paint=lambda l, b: _tuft(l, b, 1))


def beard_long(L, S, s):
    _full(L)
    _hang(S, (-3, -1.6, -5.2), (6, 5, 2), s)
    _hang(S, (-2, 3.4, -5), (4, 3, 1), s + 1, lambda l, b: _tuft(l, b, 0))


def beard_braided(L, S, s):
    _full(L)
    _hang(S, (-3, -1.6, -5.1), (6, 2, 2), s)
    _hang(S, (-1, 0.4, -5.1), (2, 6, 2), s + 1, _plait, sway=1)
    S.cube("head", (-1, 4.4, -5.1), (2, 1, 2), "brass", s + 2, grow=(0.25, 0, 0.25), shades=(3, 4), weights=(1, 1))


def beard_forked(L, S, s):
    _full(L)
    _hang(S, (-3, -1.6, -5.1), (6, 2, 2), s)
    S.pair(("head", "head"), (-3, 0.2, -5), (2, 4, 2), mat="hair", seed=s + 1, pivot=(-2, 0, -4), turn=(0, 0, 10),
           paint=lambda l, b: _tuft(l, b, 1))


BEARDS: dict[str, Callable[[Layer, Shape, int], None]] = {
    k.removeprefix("beard_"): f for k, f in list(globals().items()) if k.startswith("beard_")}


# the second set (hair_more.py), after the first so the first keep their seeds
from hair_more import MORE, MORE_BOXES  # noqa: E402

STYLES.update(MORE)
