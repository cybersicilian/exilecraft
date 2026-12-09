"""The second set of headwear (#vanity expansion, 2026-12-03): drawn as clothes_art.py draws the first, 'cloth' grey and
tinted in game, any other ramp a trim drawn as it is. Head coordinates: x -4..4, y -8..0, z -4..4, the face toward -z.
"""
from __future__ import annotations

import math

from clothes_art import METAL, SOFT, _hem, brim, crown_of, shaggy
from garments import hat
from hair_art import _tuft
from shapes import HEADS, drape
from skin_kit import HAT, Box, Layer

def _round(n: int):
    return lambda x, y: (x - (n - 1) / 2) ** 2 + (y - (n - 1) / 2) ** 2 <= (n / 2) ** 2


def _woven(mat: str):
    def go(L: Layer, box: Box):
        x0, y0, W, H = box.band()
        for y in range(H):
            for x in range(W):
                L.put(x0 + x, y0 + y, mat, 3 if (x + y) % 2 else 4)
    return go


def _band(mat: str, rows=(-2, -1)):
    """A hatband round the foot of a crown."""
    def go(L: Layer, box: Box):
        x0, y0, W, H = box.band()
        for x in range(W):
            for r in rows:
                L.put(x0 + x, y0 + H + r, mat, 2 + (r == rows[0]))
    return go


def _dots(mat: str, every: int = 3):
    def go(L: Layer, box: Box):
        x0, y0, W, H = box.band()
        for y in range(H):
            for x in range(W):
                if (x + 2 * y) % every == 0:
                    L.put(x0 + x, y0 + y, mat, 4)
    return go


def _pleats(L: Layer, box: Box):
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(W):
            L.put(x0 + x, y0 + y, "cloth", 5 if x % 2 else 3)


def _studs(mat: str, shade: int = 5, every: int = 3):
    def go(L: Layer, box: Box):
        x0, y0, W, H = box.band()
        for x in range(1, W, every):
            L.put(x0 + x, y0 + H // 2, mat, shade)
    return go


# ---------------------------------------------------------------- hats


def straw_hat(L, S, s):
    crown_of(L, "straw", s, 3, band="second")
    S.cube("head", (-3.5, -10.6, -3.5), (7, 3, 7), "straw", s, grow=(0.5, 0, 0.5), **SOFT, paint=_woven("straw"))
    brim(S, -6.8, 16, "straw", s + 1, _round(16), edge="straw")
    S.cube("head", (-3.5, -8.4, -3.5), (7, 1, 7), "second", s + 2, grow=(0.6, 0, 0.6), shades=(2, 3), weights=(1, 1))


def bowler(L, S, s):
    crown_of(L, "cloth", s, 3)
    S.cube("head", (-4, -10.4, -4), (8, 3, 8), "cloth", s, grow=(0.4, 0, 0.4), **SOFT, paint=_band("second", (-1,)))
    S.cube("head", (-3, -11.2, -3), (6, 1, 6), "cloth", s + 1, **SOFT)
    brim(S, -7.2, 11, "cloth", s + 2, _round(11))


def fez(L, S, s):
    """A tall felt cone with its top cut flat, narrower than the head and worn high on the crown, a little back; a cord
    from a button at the top's middle runs to its edge and the tassel hangs down the side."""
    tilt = dict(pivot=(0, -8, 0), turn=(-6, 0, 0))
    S.cube("head", (-3.5, -10.8, -3.5), (7, 3, 7), "cloth", s, grow=(0.25, 0, 0.25), **tilt, **SOFT)
    S.cube("head", (-3, -13.4, -3), (6, 3, 6), "cloth", s + 1, grow=(0.1, 0, 0.1), **tilt, **SOFT, paint=_fez_top)
    S.cube("head", (-0.5, -13.8, -0.5), (1, 1, 1), "second", s + 2, **tilt, shades=(1, 2), weights=(1, 1))
    S.cube("head", (0.5, -14, -0.5), (3, 1, 1), "second", s + 3, grow=(0, -0.3, -0.2), **tilt, shades=(1, 2), weights=(1, 1))
    S.cube("head", (3.2, -13.7, -0.5), (1, 5, 1), "second", s + 4, pivot=(3.4, -13.7, 0), turn=(-6, 0, -6), sway=7,
           shades=(1, 2, 3), weights=(1, 2, 1), paint=lambda l, b: _tuft(l, b, 1))


def _fez_top(L: Layer, box: Box):
    """The felt's seam at the top: its top rim a shade darker."""
    x0, y0, W, _ = box.band()
    for x in range(W):
        L.shift(x0 + x, y0, -1)


def turban(L, S, s):
    L.wrap(HAT, "cloth", s, rows=range(5), bottom=False)
    drape(L, s, (HAT,))
    S.cube("head", (-4.5, -10.8, -4.5), (9, 4, 9), "cloth", s, grow=(0.3, 0, 0.3), **SOFT, paint=_pleats)
    S.cube("head", (-4, -11.6, -4.2), (8, 2, 8), "cloth", s + 1, pivot=(0, -10, 0), turn=(0, 0, 10), **SOFT)
    S.cube("head", (-1, -10.2, -5.6), (2, 2, 1), "brass", s + 2, **METAL,
           paint=lambda l, b: [l.put(b.face("front")[0] + i, b.face("front")[1] + j, "glass", 4) for i in (0, 1) for j in (0, 1) if i == j])


def bonnet(L, S, s):
    hat(L, "hood", "cloth", s)
    drape(L, s, (HAT,))

    def framed(L: Layer, box: Box):
        for side in ("front", "back"):
            x0, y0, w, h = box.face(side)
            for x in range(1, w - 1):
                for y in range(1, h):
                    L.erase(x0 + x, y0 + y)
    S.cube("head", (-5, -9.4, -5.6), (10, 9, 2), "cloth", s, grow=(0, 0, -0.2), **SOFT, paint=framed)
    S.pair(HEADS, (-4.6, 0, -2), (1, 4, 1), mat="cloth", seed=s + 1, pivot=(-4.4, 0, -1.5), turn=(0, 0, 18), sway=4, shades=(3, 4),
           weights=(1, 1))


def chaperon(L, S, s):
    hat(L, "hood", "cloth", s)
    drape(L, s, (HAT,))
    S.cube("head", (-4.5, -9.6, -4.5), (9, 2, 9), "cloth", s, grow=(0.6, 0, 0.6), **SOFT, paint=_pleats)
    S.cube("head", (-1, -9, 4.4), (2, 10, 1), "cloth", s + 1, pivot=(0, -9, 4.8), turn=(14, 0, 0), sway=5, **SOFT, paint=_hem(None))


def coif(L, S, s):
    hat(L, "hood", "cloth", s)
    for x in range(8):
        L.front(HAT, x, 0, "cloth", 4)
    S.cube("head", (-4, -8.6, -4), (8, 1, 8), "cloth", s, grow=(0.4, 0, 0.4), **SOFT)
    S.pair(HEADS, (-2.4, -0.4, -4.2), (1, 2, 1), mat="cloth", seed=s + 1, pivot=(-2, 0, -4), turn=(0, 0, -20), sway=2, shades=(3, 4),
           weights=(1, 1))


def pointed_hat(L, S, s):
    crown_of(L, "cloth", s, 3)
    brim(S, -7, 15, "cloth", s, _round(15))
    S.cube("head", (-4, -10.6, -4), (8, 3, 8), "cloth", s + 1, grow=(0.2, 0, 0.2), **SOFT, paint=_studs("second", 5, 4))
    S.cube("head", (-3, -13.4, -3), (6, 3, 6), "cloth", s + 2, **SOFT)
    S.cube("head", (-2, -16.2, -2), (4, 3, 4), "cloth", s + 3, pivot=(0, -13.4, 0), turn=(-8, 0, 6), **SOFT, paint=_studs("second", 4, 3))
    S.cube("head", (-1, -18.4, -1), (2, 3, 2), "cloth", s + 4, pivot=(0, -13.4, 0), turn=(-22, 0, 14), sway=3, **SOFT)


def flat_cap(L, S, s):
    crown_of(L, "cloth", s, 2)
    S.cube("head", (-4.5, -8.8, -4.5), (9, 1, 9), "cloth", s, grow=(0.4, 0, 0.3), pivot=(0, -8, 4), turn=(6, 0, 0), **SOFT)
    S.cube("head", (-3.5, -7.8, -6.8), (7, 1, 3), "cloth", s + 1, pivot=(0, -7.5, -4.5), turn=(14, 0, 0), shades=(1, 2), weights=(1, 2))


def bandana(L, S, s):
    L.wrap(HAT, "cloth", s, rows=range(3), bottom=False)
    _dots("cream")(L, Box(HAT.u, HAT.v, HAT.w, 3, HAT.d))
    S.cube("head", (-1, -6, 4.3), (2, 2, 1), "cloth", s, **SOFT)
    S.pair(HEADS, (-1.6, -4.6, 4.6), (2, 5, 1), mat="cloth", seed=s + 1, grow=(0, 0, -0.3), pivot=(0, -4.8, 5), turn=(16, 0, 14), sway=6,
           **SOFT, paint=lambda l, b: _tuft(l, b, 1))


def deerstalker(L, S, s):
    crown_of(L, "cloth", s, 3)
    S.cube("head", (-4, -10, -4), (8, 2, 8), "cloth", s, grow=(0.4, 0, 0.4), **SOFT, paint=lambda l, b: _checks(l, b))
    for z, turn in ((-7, 10), (4, -10)):
        S.cube("head", (-3.5, -7.8, z), (7, 1, 3), "cloth", s + 1, pivot=(0, -7.5, z + 1.5), turn=(turn, 0, 0), shades=(1, 2), weights=(1, 2))
    S.pair(HEADS, (-4.9, -10.4, -2), (1, 3, 4), mat="cloth", seed=s + 2, pivot=(-4.5, -8, 0), turn=(0, 0, 40), **SOFT)


def _checks(L: Layer, box: Box):
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(W):
            if (x // 2 + y) % 2 == 0:
                L.shift(x0 + x, y0 + y, -1)


def fur_hat(L, S, s):
    crown_of(L, "cloth", s, 2)
    S.cube("head", (-4, -10.4, -4), (8, 2, 8), "cloth", s, grow=(0.4, 0, 0.4), **SOFT)
    S.cube("head", (-4.5, -8.6, -4.5), (9, 3, 9), "white", s + 1, grow=(0.6, 0, 0.6), paint=shaggy)
    S.pair(HEADS, (-5.2, -6, -2.5), (1, 5, 5), mat="white", seed=s + 2, pivot=(-5, -6, 0), turn=(0, 0, 6), sway=2, paint=shaggy)


def bicorne(L, S, s):
    crown_of(L, "cloth", s, 3)
    S.cube("head", (-3.5, -9.6, -3.5), (7, 3, 7), "cloth", s, grow=(0.4, 0, 0.4), **SOFT)
    for z, turn in ((-5, -14), (4, 14)):
        S.cube("head", (-8, -12.6, z), (16, 5, 1), "cloth", s + 1, grow=(0, 0, -0.2), pivot=(0, -7.6, z + 0.5), turn=(turn, 0, 0),
               **SOFT, paint=_half_moon)


def _arc(w: int, h: int) -> list[int]:
    """The top row of each column of a half-moon w wide and h tall: an ellipse's upper half, at least a pixel tall."""
    return [min(h - 1, h - round(h * math.sqrt(max(0.0, 1 - ((x + 0.5 - w / 2) / (w / 2)) ** 2)))) for x in range(w)]


def _half_moon(L: Layer, box: Box):
    """A bicorne's flap: cloth cut to a half-moon, braided along its curved edge (front and back), its ends and top
    trimmed to the curve so no piping stands off the cloth."""
    tops = _arc(box.w, box.h)
    for side in ("front", "back"):
        x0, y0, w, h = box.face(side)
        col = tops if side == "front" else tops[::-1]
        for x in range(w):
            for y in range(h):
                if y < col[x]:
                    L.erase(x0 + x, y0 + y)
                elif y == col[x]:
                    L.put(x0 + x, y0 + y, "brass", 3 if x % 3 else 5)
    for side, top in (("right", tops[0]), ("left", tops[-1])):
        x0, y0, w, h = box.face(side)
        for x in range(w):
            for y in range(h):
                if y < top:
                    L.erase(x0 + x, y0 + y)
                elif y == top:
                    L.put(x0 + x, y0 + y, "brass", 3)
    tx, ty, w, d = box.top()
    for x in range(w):
        for y in range(d):
            if tops[x] == 0:
                L.put(tx + x, ty + y, "brass", 3)
            else:
                L.erase(tx + x, ty + y)


def feathered_cap(L, S, s):
    L.wrap(HAT, "cloth", s, rows=range(2), bottom=False)
    S.cube("head", (-4.6, -9.8, -4.6), (10, 2, 10), "cloth", s, pivot=(0, -8, 0), turn=(0, 0, -8), **SOFT)
    S.cube("head", (-4, -7.8, -6.2), (8, 1, 2), "cloth", s + 1, pivot=(0, -7.5, -4.5), turn=(12, 0, 0), shades=(1, 2), weights=(1, 2))
    S.cube("head", (3.4, -15, -1), (1, 8, 3), "cream", s + 2, pivot=(3.8, -9, 0), turn=(-30, 0, -14), sway=5, shades=(3, 4, 5),
           weights=(1, 2, 1), paint=lambda l, b: _tuft(l, b, 2))


def nightcap(L, S, s):
    L.wrap(HAT, "cloth", s, rows=range(3), bottom=False)
    S.cube("head", (-3.5, -10.6, -3.5), (7, 3, 7), "cloth", s, grow=(0.4, 0, 0.4), **SOFT)
    S.cube("head", (-2.5, -12.6, -2.5), (5, 3, 5), "cloth", s + 1, pivot=(0, -10.5, 0), turn=(0, 0, 28), **SOFT)
    S.cube("head", (-1.5, -13.6, -1.5), (3, 4, 3), "cloth", s + 2, pivot=(0, -10.5, 0), turn=(0, 0, 70), sway=4, **SOFT)
    S.cube("head", (6.8, -13.2, -1), (2, 2, 2), "white", s + 3, pivot=(0, -10.5, 0), turn=(0, 0, 70), sway=4, shades=(3, 4, 5),
           weights=(1, 2, 1), lit=False)


def toque(L, S, s):
    crown_of(L, "cloth", s, 3)
    S.cube("head", (-4, -9.6, -4), (8, 2, 8), "cloth", s, grow=(0.5, 0, 0.5), shades=(3, 4), weights=(1, 2))
    S.cube("head", (-4, -15.4, -4), (8, 6, 8), "cloth", s + 1, grow=(0.9, 0, 0.9), **SOFT, paint=_pleats)


def flower_crown(L, S, s):
    L.row(HAT, 2, "green", 2)
    L.row(HAT, 1, "green", 3)
    flowers = (("red", -3.8, -5.4), ("ochre", 0.2, -5.6), ("white", 3, -5.2), ("red", 4.6, -1.6), ("white", 4.6, 2),
               ("ochre", 2, 4.6), ("red", -2, 4.6), ("ochre", -5.4, 1.6), ("white", -5.4, -2))
    for i, (mat, x, z) in enumerate(flowers):
        S.cube("head", (x - 0.5 if abs(x) < 4.5 else x, -7.8, z if abs(z) > 4.5 else z), (1 if abs(x) > 4.5 else 2, 2, 2 if abs(x) > 4.5 else 1),
               mat, s + i, shades=(3, 4, 5), weights=(1, 2, 1))
    S.cube("head", (-4, -7.4, -4), (8, 1, 8), "green", s + 20, grow=(0.6, 0, 0.6), shades=(1, 2, 3), weights=(1, 2, 1),
           paint=lambda l, b: [l.erase(*p) for p in _top_inner(b)])


def _top_inner(box: Box):
    """Every cell of a box's top and bottom faces but their rim: a ring seen from above."""
    out = []
    for fx, fy, w, d in (box.top(), box.bottom()):
        out += [(fx + x, fy + y) for x in range(1, w - 1) for y in range(1, d - 1)]
    return out


def laurel(L, S, s):
    L.row(HAT, 2, "green", 2)
    for i, (x, z, turn) in enumerate(((-4.9, -3, 20), (-4.9, 0, 20), (-4.9, 2.6, 20))):
        S.pair(HEADS, (x, -8.4, z), (1, 2, 2), mat="green", seed=s + i, pivot=(x, -7, z), turn=(0, 0, turn), shades=(2, 3, 4),
               weights=(1, 2, 1))
    S.pair(HEADS, (-2.6, -8, 4.3), (2, 2, 1), mat="moss", seed=s + 5, pivot=(-1, -7, 4.5), turn=(0, 0, 30), shades=(2, 3), weights=(1, 1))


def hair_bow(L, S, s):
    S.cube("head", (-1, -8.2, 4.3), (2, 2, 1), "cloth", s, **SOFT)
    S.pair(HEADS, (-4, -9.2, 4.4), (3, 3, 1), mat="cloth", seed=s + 1, pivot=(-1, -7.2, 4.6), turn=(0, 0, -10), **SOFT, paint=_hem(None))
    S.pair(HEADS, (-1.8, -6.4, 4.6), (1, 4, 1), mat="cloth", seed=s + 2, pivot=(-1, -6.4, 5), turn=(10, 0, 14), sway=5, **SOFT)


def coronet(L, S, s):
    L.row(HAT, 1, "brass", 3)
    L.row(HAT, 2, "brass", 2)
    x0, y0, W, _ = HAT.band()
    for x in range(1, W, 4):
        L.put(x0 + x, y0 + 1, "red", 4)
    S.cube("head", (-4, -8.6, -4), (8, 2, 8), "brass", s, grow=(0.55, 0, 0.55), **METAL,
           paint=lambda l, b: [l.erase(*p) for p in _top_inner(b)])
    for i, (x, z) in enumerate(((-0.5, -5.2), (-4, -5.2), (3, -5.2), (-5.2, -0.5), (4.2, -0.5), (-0.5, 4.2), (-4, 4.2), (3, 4.2))):
        S.cube("head", (x, -10.4, z), (1, 2, 1), "brass", s + 1 + i, **METAL)
    S.cube("head", (-0.5, -11.2, -5.2), (1, 1, 1), "red", s + 12, shades=(3, 4), weights=(1, 1))


HEAD = {
    "straw_hat": ("", straw_hat), "bowler": ("3a3634", bowler), "fez": ("9a3028", fez), "turban": ("d8c8a4", turban),
    "bonnet": ("c8b8d0", bonnet), "chaperon": ("7a3a34", chaperon), "coif": ("e4dbc4", coif), "pointed_hat": ("3e4a7a", pointed_hat),
    "flat_cap": ("6a6458", flat_cap), "bandana": ("9a2a24", bandana), "deerstalker": ("8a7050", deerstalker),
    "fur_hat": ("5a4434", fur_hat), "bicorne": ("2e2c34", bicorne), "feathered_cap": ("6a2a3a", feathered_cap),
    "nightcap": ("a8b4c4", nightcap), "toque": ("f0ece4", toque), "flower_crown": ("", flower_crown), "laurel": ("", laurel),
    "hair_bow": ("c04a5a", hair_bow), "coronet": ("", coronet),
}
"""Each new head piece: the colour its cloth is undyed ("" when it has none), and how it is drawn."""

BARE = ("flower_crown", "laurel", "hair_bow", "coronet")
"""Worn with the hair standing as it does."""
