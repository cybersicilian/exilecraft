"""Face and neck pieces (2026-12-03): what is worn on the face under any hat, and round the neck over any coat. Face
pieces paint the head's overlay and stand off it (WornMesh.Fit.FACE); neck pieces paint the jacket's top rows and stand
off a coat's (Fit.NECK). Head x -4..4, y -8..0, z -4..4; body x -4..4, y 0..12, z -2..2; the front toward -z.
"""
from __future__ import annotations

from clothes_art import METAL, SOFT, _hem, _rim, shaggy
from clothes_art_head import _pleats, _top_inner
from hair_art import _tuft
from shapes import BODIES, HEADS
from skin_kit import HAT, JACKET, Box, Layer

# ---------------------------------------------------------------- face


def _lens(mat: str, shade: int):
    """A rim whose middle is a lens of `mat` on the front and back."""
    def go(L: Layer, box: Box):
        for side in ("front", "back"):
            x0, y0, w, h = box.face(side)
            for x in range(1, w - 1):
                for y in range(1, h - 1):
                    L.put(x0 + x, y0 + y, mat, shade + (x == 1 and y == 1))
    return go


def _holes(eyes, mouth=None, mat="soot"):
    """Dark eye holes (and a mouth) cut in a mask's front: cells (x, y) from its top left."""
    def go(L: Layer, box: Box):
        x0, y0, _, _ = box.face("front")
        for x, y in eyes:
            L.put(x0 + x, y0 + y, mat, 0)
        for x, y in mouth or ():
            L.put(x0 + x, y0 + y, mat, 1)
    return go


def _strap(L: Layer, row: int, mat: str = "dark_leather"):
    x0, y0, W, _ = HAT.band()
    for x in range(W):
        if HAT.side_of(x) != "front":
            L.put(x0 + x, y0 + row, mat, 1)


def monocle(L, S, s):
    S.cube("head", (-3.6, -5.2, -4.7), (3, 3, 1), "brass", s, grow=(-0.1, -0.1, -0.2), **METAL, paint=_lens("glass", 4))
    S.cube("head", (-3.4, -2.4, -4.6), (1, 4, 1), "brass", s + 1, grow=(-0.3, 0, -0.3), pivot=(-3, -2.4, -4.4), turn=(0, 0, 20),
           sway=4, **METAL)


def goggles(L, S, s):
    _strap(L, 3)
    S.pair(HEADS, (-3.8, -5.2, -5.6), (3, 3, 2), mat="brass", seed=s, **METAL, paint=_lens("glass", 3))
    S.cube("head", (-0.8, -4.4, -5), (2, 1, 1), "dark_leather", s + 1, shades=(1, 2), weights=(1, 1))


def round_shades(L, S, s):
    for side in ("right", "left"):
        x0, y0, w, _ = HAT.face(side)
        for f in range(6):
            L.put(x0 + (w - 1 - f if side == "right" else f), y0 + 3, "brass", 2)
    S.pair(HEADS, (-3.8, -5, -5.3), (3, 3, 1), mat="brass", seed=s, grow=(-0.1, -0.1, -0.2), **METAL, paint=_lens("soot", 1))
    S.cube("head", (-0.8, -4.4, -5.2), (2, 1, 1), "brass", s + 1, grow=(0, -0.3, -0.3), **METAL)


def half_mask(L, S, s):
    _strap(L, 3, "soot")
    S.cube("head", (-4.5, -6.2, -5.2), (9, 3, 1), "cloth", s, grow=(0, 0, -0.1), **SOFT,
           paint=lambda l, b: (_edge(l, b, "brass"), _holes(((2, 1), (3, 1), (5, 1), (6, 1)))(l, b)))
    S.cube("head", (3.8, -8.4, -5.1), (1, 3, 1), "cream", s + 1, pivot=(4, -6, -5), turn=(0, 0, -20), shades=(3, 4, 5), weights=(1, 2, 1),
           paint=lambda l, b: _tuft(l, b, 1))


def _edge(L: Layer, box: Box, mat: str):
    x0, y0, w, h = box.face("front")
    for x in range(w):
        L.put(x0 + x, y0, mat, 4)
        L.put(x0 + x, y0 + h - 1, mat, 2)


def porcelain_mask(L, S, s):
    _strap(L, 2, "soot")
    S.cube("head", (-4, -8, -5), (8, 8, 1), "white", s, grow=(0.2, 0, -0.1), shades=(3, 4, 5), weights=(1, 4, 2),
           paint=_holes(((2, 3), (5, 3)), ((3, 6), (4, 6))))


def fox_mask(L, S, s):
    _strap(L, 2, "soot")
    S.cube("head", (-4, -8, -5), (8, 6, 1), "white", s, grow=(0.2, 0, -0.1), shades=(3, 4, 5), weights=(1, 4, 2),
           paint=lambda l, b: (_holes(((2, 3), (5, 3)))(l, b), _marks(l, b)))
    S.cube("head", (-2, -4.4, -7), (4, 3, 2), "white", s + 1, shades=(3, 4, 5), weights=(1, 3, 1),
           paint=lambda l, b: l.put(b.face("front")[0] + 1, b.face("front")[1], "soot", 1))
    S.pair(HEADS, (-4, -10.4, -5), (2, 3, 1), mat="white", seed=s + 2, pivot=(-3, -8, -5), turn=(0, 0, -10), shades=(3, 4, 5),
           weights=(1, 2, 1), paint=lambda l, b: l.put(b.face("front")[0] + 1, b.face("front")[1] + 1, "red", 3))


def _marks(L: Layer, box: Box):
    x0, y0, _, _ = box.face("front")
    for x, y in ((1, 1), (2, 2), (6, 1), (5, 2), (3, 0), (4, 0)):
        L.put(x0 + x, y0 + y, "red", 3)


def skull_mask(L, S, s):
    _strap(L, 2, "soot")
    S.cube("head", (-4, -8.2, -5), (8, 6, 1), "cream", s, grow=(0.3, 0, -0.1), shades=(3, 4, 5), weights=(1, 4, 2),
           paint=_holes(((1, 2), (2, 2), (5, 2), (6, 2), (1, 3), (2, 3), (5, 3), (6, 3), (3, 4), (4, 4))))
    S.cube("head", (-3, -2.2, -5), (6, 2, 1), "cream", s + 1, grow=(0, 0, -0.1), shades=(3, 4), weights=(2, 1),
           paint=_holes(((0, 0), (2, 0), (4, 0)), mat="soot"))


def plague_mask(L, S, s):
    _strap(L, 3)
    L.wrap(HAT, "dark_leather", s, rows=range(4, 8), top=False, bottom=False)
    S.cube("head", (-4, -8, -5), (8, 6, 1), "dark_leather", s, grow=(0.2, 0, -0.1), shades=(1, 2, 3), weights=(1, 3, 1))
    S.pair(HEADS, (-3.6, -6, -5.6), (3, 3, 1), mat="brass", seed=s + 1, **METAL, paint=_lens("glass", 3))
    S.cube("head", (-2, -3.6, -8), (4, 3, 4), "dark_leather", s + 2, pivot=(0, -2.4, -5), turn=(-12, 0, 0), shades=(1, 2, 3), weights=(1, 2, 1))
    S.cube("head", (-1, -2.6, -11.4), (2, 2, 4), "dark_leather", s + 3, pivot=(0, -2.4, -5), turn=(-24, 0, 0), shades=(1, 2), weights=(1, 1))


def veil(L, S, s):
    _strap(L, 3, "cloth")
    S.cube("head", (-4.4, -4.6, -5), (9, 6, 1), "cloth", s, grow=(0, 0, -0.3), pivot=(0, -4.6, -5), turn=(-6, 0, 0), sway=1.5,
           shades=(4, 5), weights=(2, 1), paint=_hem(None))


def blindfold(L, S, s):
    L.row(HAT, 3, "cloth", 2)
    L.row(HAT, 4, "cloth", 1)
    S.cube("head", (-1, -5, 4.3), (2, 2, 1), "cloth", s, **SOFT)
    S.pair(HEADS, (-1.6, -3.6, 4.6), (1, 5, 1), mat="cloth", seed=s + 1, pivot=(0, -4, 5), turn=(14, 0, 12), sway=6, **SOFT)


def nose_ring(L, S, s):
    S.cube("head", (-0.5, -2.6, -4.9), (1, 1, 1), "brass", s, grow=(0.1, 0.1, 0.1), **METAL,
           paint=lambda l, b: [l.erase(*p) for p in _top_inner(b)])


def earrings(L, S, s):
    S.pair(HEADS, (-4.8, -3.6, -0.5), (1, 2, 1), mat="brass", seed=s, pivot=(-4.6, -3.6, 0), sway=5, **METAL)
    S.pair(HEADS, (-5, -2, -1), (1, 2, 2), mat="brass", seed=s + 1, pivot=(-4.6, -3.6, 0), sway=5, **METAL,
           paint=lambda l, b: [l.erase(*p) for p in _sides_inner(b)])


def _sides_inner(box: Box):
    out = []
    for side in ("right", "left"):
        x0, y0, w, h = box.face(side)
        out += [(x0 + x, y0 + y) for x in range(1, w - 1) for y in range(1, h - 1)]
    return out


# ---------------------------------------------------------------- neck


def _necklace(L: Layer, mats, depth: int = 4, every: int = 1):
    """A loop hanging down the jacket's front, round the back at the top: one material per bead, in turn."""
    fx, fy, w, _ = JACKET.face("front")
    path = [(0, 0), (1, 1), (2, 2), (3, depth - 1), (4, depth - 1), (5, 2), (6, 1), (7, 0)]
    for i, (x, y) in enumerate(path):
        if i % every == 0:
            L.put(fx + x, fy + y, mats[i % len(mats)], 4 if i % 2 else 3)
    for side in ("right", "left", "back"):
        x0, y0, w2, _ = JACKET.face(side)
        for x in range(w2):
            L.put(x0 + x, y0, mats[x % len(mats)], 2)


def _collar_band(S, mat: str, s: int, g=0.6, h=1, **kw):
    return S.cube("body", (-4, -0.6, -2), (8, h, 4), mat, s, grow=(g, 0.1, g), **{**SOFT, **kw},
                  paint=lambda l, b: [l.erase(*p) for p in _top_inner(b)])


def cravat(L, S, s):
    _collar_band(S, "cloth", s, shades=(3, 4))
    S.cube("body", (-1, 0.2, -3), (2, 2, 1), "cloth", s + 1, **SOFT)
    S.cube("body", (-1.5, 2, -2.9), (3, 4, 1), "cloth", s + 2, grow=(0, 0, -0.2), **SOFT, paint=_pleats)


def ruff(L, S, s):
    S.cube("body", (-4, -1, -2), (8, 2, 4), "cloth", s, grow=(2.2, 0, 2.2), shades=(3, 4, 5), weights=(1, 2, 1),
           paint=lambda l, b: (_pleats(l, b), [l.erase(*p) for p in _top_inner(b)]))


def choker(L, S, s):
    _collar_band(S, "cloth", s, g=0.45)
    S.cube("body", (-0.5, -0.2, -2.9), (1, 1, 1), "glass", s + 1, shades=(3, 4), weights=(1, 1))


def pendant(L, S, s):
    _necklace(L, ("rope",), depth=4)
    S.cube("body", (-1, 3.4, -2.9), (2, 2, 1), "brass", s, **METAL,
           paint=lambda l, b: l.put(b.face("front")[0], b.face("front")[1] + 1, "glass", 4))


def locket(L, S, s):
    _necklace(L, ("brass",), depth=4)
    S.cube("body", (-1, 3.4, -2.9), (2, 2, 1), "brass", s, **METAL, paint=lambda l, b: l.erase(b.face("front")[0] + 1, b.face("front")[1] + 1))


def torc(L, S, s):
    def opened(L: Layer, box: Box):
        x0, y0, w, h = box.face("front")
        for y in range(h):
            for x in (3, 4):
                L.erase(x0 + x, y0 + y)
        [L.erase(*p) for p in _top_inner(box)]
    S.cube("body", (-4, -0.6, -2), (8, 1, 4), "brass", s, grow=(0.7, 0.15, 0.7), **METAL, paint=opened)
    S.pair(BODIES, (-1.8, -0.8, -3), (1, 1, 1), mat="brass", seed=s + 1, grow=(0.15, 0.15, 0.15), **METAL)


def bead_necklace(L, S, s):
    _necklace(L, ("red", "blue", "ochre"), depth=5)
    for i, (x, mat) in enumerate(((-2, "red"), (-0.5, "blue"), (1, "ochre"))):
        S.cube("body", (x, 3 + (i == 1), -2.8), (1, 1, 1), mat, s + i, shades=(3, 4), weights=(1, 1))


def shell_necklace(L, S, s):
    _necklace(L, ("rope",), depth=4)
    for i, x in enumerate((-2.5, -0.5, 1.5)):
        S.cube("body", (x, 2.4 + (i == 1), -3), (1, 2, 1), "cream", s + i, shades=(3, 4, 5), weights=(1, 2, 1))


def tooth_necklace(L, S, s):
    _necklace(L, ("leather",), depth=4)
    for i, x in enumerate((-2.6, -1.4, -0.2, 1, 2.2)):
        S.cube("body", (x, 1.8 + (i in (1, 2, 3)), -2.9), (1, 2, 1), "cream", s + i, grow=(-0.1, 0, -0.1), pivot=(x, 2, -2.8),
               turn=(0, 0, (i - 2) * 8), shades=(3, 4, 5), weights=(1, 2, 1))


def neckerchief(L, S, s):
    fx, fy, w, _ = JACKET.face("front")
    for y in range(4):
        for x in range(y, w - y):
            L.put(fx + x, fy + y, "cloth", 3 if y == 0 else 2)
    L.row(JACKET, 0, "cloth", 3)
    _collar_band(S, "cloth", s, g=0.7, h=1)
    S.cube("body", (-1, 0.2, -3), (2, 2, 1), "cloth", s + 1, **SOFT)


def bow_tie(L, S, s):
    _collar_band(S, "white", s, g=0.55, shades=(3, 4))
    S.cube("body", (-0.5, 0, -3.1), (1, 1, 1), "cloth", s + 1, shades=(1, 2), weights=(1, 1))
    S.pair(BODIES, (-2, -0.4, -3), (2, 2, 1), mat="cloth", seed=s + 2, pivot=(-0.5, 0.5, -2.8), turn=(0, 0, 6), **SOFT)


def fur_collar(L, S, s):
    for side in ("right", "front", "left", "back"):
        x0, y0, w, _ = JACKET.face(side)
        for x in range(w):
            for y in range(2):
                L.put(x0 + x, y0 + y, "cloth", 2 + (y == 0))
    S.cube("body", (-4, -1, -2), (8, 2, 4), "white", s, grow=(1.3, 0.1, 1.3), paint=lambda l, b: (shaggy(l, b), [l.erase(*p) for p in _top_inner(b)]))


def chain(L, S, s):
    _necklace(L, ("iron",), depth=5)
    for i, x in enumerate((-2.5, -0.5, 1.5)):
        S.cube("body", (x, 2.6 + (i == 1) * 1.6, -2.9), (2, 1, 1), "iron", s + i, **METAL,
               paint=lambda l, b: l.erase(b.face("front")[0] + 1, b.face("front")[1]))


FACE = {
    "monocle": ("", monocle), "goggles": ("", goggles), "round_shades": ("", round_shades), "half_mask": ("2e2a3a", half_mask),
    "porcelain_mask": ("", porcelain_mask), "fox_mask": ("", fox_mask), "skull_mask": ("", skull_mask),
    "plague_mask": ("", plague_mask), "veil": ("e8e4dc", veil), "blindfold": ("3a3440", blindfold), "nose_ring": ("", nose_ring),
    "earrings": ("", earrings),
}
NECK = {
    "cravat": ("ece6d8", cravat), "ruff": ("f0ece4", ruff), "choker": ("2a2430", choker), "pendant": ("", pendant),
    "locket": ("", locket), "torc": ("", torc), "bead_necklace": ("", bead_necklace), "shell_necklace": ("", shell_necklace),
    "tooth_necklace": ("", tooth_necklace), "neckerchief": ("a84a3c", neckerchief), "bow_tie": ("2a2a34", bow_tie),
    "fur_collar": ("5a4a3e", fur_collar), "chain": ("", chain),
}
