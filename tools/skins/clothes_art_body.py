"""The second set of chest, leg and foot clothes (2026-12-03), drawn as clothes_art.py draws the first. Body x -4..4,
y 0..12, z -2..2; arms y -2..10; legs y 0..12; the front toward -z.
"""
from __future__ import annotations

from clothes_art import (METAL, SOFT, _hem, _legs, _piped, _slashed, _torso, _wound, buckle, collar, cuffs, flare, hanging,
                         lapels, ring, shaggy, shins, soles, toes, waistband)
from clothes_art_head import _pleats, _studs
from garments import boots, coat, quilt, shirt, stripes, trousers
from shapes import BODIES, LEG_BONES
from skin_kit import BODY, JACKET, LEGS, PANTS, Box, Layer, arms, sleeves


def _ribbed(L: Layer, box: Box):
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(W):
            L.put(x0 + x, y0 + y, "cloth", 4 if x % 2 else 2)


def _knit(L: Layer, boxes):
    """Knitted cloth: a light and dark stitch in turn, rows offset."""
    for box in boxes:
        x0, y0, W, H = box.band()
        for y in range(H):
            for x in range(W):
                if L.alpha[y0 + y, x0 + x] and L.mat[y0 + y, x0 + x] == "cloth":
                    L.put(x0 + x, y0 + y, "cloth", 3 if (x + y // 2) % 2 else 2)


def _buttons(L: Layer, box: Box, x: int, rows, mat: str = "brass"):
    for y in rows:
        L.front(box, x, y, mat, 4)


# ---------------------------------------------------------------- chest


def sweater(L, S, s):
    shirt(L, "cloth", s, collar="round")
    _knit(L, (BODY, *arms()))
    cuffs(S, 8.2, 2, 0.75, seed=s + 1, paint=_ribbed)
    ring(S, 10.4, 2, 0.7, seed=s + 2, paint=_ribbed)
    S.cube("body", (-4, -0.6, -2), (8, 1, 4), "cloth", s + 3, grow=(0.55, 0.1, 0.55), paint=_ribbed)


def cardigan(L, S, s):
    shirt(L, "cloth", s, collar="open")
    _knit(L, (BODY, *arms()))
    _buttons(L, BODY, 4, (3, 5, 7, 9))
    cuffs(S, 8.2, 2, 0.75, seed=s + 1, paint=_ribbed)
    ring(S, 10.4, 2, 0.7, seed=s + 2, paint=_ribbed)
    S.pair(BODIES, (-3.6, 0, -2.9), (2, 6, 1), mat="cloth", seed=s + 3, grow=(0, 0, -0.2), paint=_ribbed)


def frock_coat(L, S, s):
    coat(L, "cloth", s, skirts=4)
    _torso(L, s)
    for y in (2, 4, 6):
        L.front(JACKET, 2, y, "brass", 4)
        L.front(JACKET, 5, y, "brass", 3)
    lapels(S, s + 1)
    collar(S, s + 2, h=2, g=1.1)
    cuffs(S, 6.6, 3, 1.1, seed=s + 3, paint=_piped)
    S.pair(BODIES, (-3.6, 10, 2.4), (3, 9, 1), mat="cloth", seed=s + 4, pivot=(-2, 10, 2.8), turn=(6, 0, 4), sway=3, **SOFT, paint=_hem(None))


def duster(L, S, s):
    coat(L, "cloth", s, skirts=12)
    _torso(L, s)
    collar(S, s + 1, h=2, g=1.2, mat="dark_leather", shades=(1, 2))
    S.cube("body", (-4, -0.2, -2), (8, 3, 4), "cloth", s + 2, grow=(1.4, 0.1, 1.4), **SOFT, paint=_hem(None))
    flare(S, 12, 2, s + 3, h=5, g=1.0)
    cuffs(S, 7, 3, 1.05, seed=s + 4, shades=(1, 2))


def greatcoat(L, S, s):
    coat(L, "cloth", s, skirts=9, open_front=False)
    _torso(L, s)
    for y in (1, 3, 5, 7, 9):
        L.front(JACKET, 1, y, "brass", 4)
        L.front(JACKET, 6, y, "brass", 3)
    collar(S, s + 1, h=3, g=1.2)
    S.cube("body", (-4, 0, -2), (8, 4, 4), "cloth", s + 2, grow=(1.3, 0.1, 1.3), **SOFT, paint=_hem(None))
    flare(S, 6, 1, s + 3, h=4, g=1.0)
    cuffs(S, 6.6, 3, 1.15, seed=s + 4, shades=(1, 2))
    ring(S, 9.4, 1, 1.15, "dark_leather", s + 5)


def fur_coat(L, S, s):
    coat(L, "cloth", s, skirts=7)
    _torso(L, s)
    S.cube("body", (-4, -1, -2), (8, 3, 4), "white", s + 1, grow=(1.3, 0.1, 1.3), paint=shaggy)
    cuffs(S, 6.8, 3, 1.15, "white", s + 2, paint=shaggy)
    flare(S, 5, 1, s + 3, h=3, g=1.0)
    shins(S, 6.2, 1, 1.35, "white", s + 4, paint=shaggy)


def oilskin_coat(L, S, s):
    coat(L, "oilskin", s, skirts=8, open_front=False)
    _torso(L, s)
    for y in (2, 5, 8):
        L.front(JACKET, 5, y, "iron", 4)
    collar(S, s + 1, h=2, g=1.15, mat="oilskin")
    S.cube("body", (-4, 0, -2), (8, 3, 4), "oilskin", s + 2, grow=(1.3, 0.1, 1.3), shades=(2, 3, 4), weights=(1, 2, 1), paint=_hem(None))
    flare(S, 4, 1, s + 3, h=4, g=1.0, mat="oilskin")
    cuffs(S, 6.8, 3, 1.1, "oilskin", s + 4, shades=(2, 3))


def lab_coat(L, S, s):
    coat(L, "cloth", s, skirts=9)
    _torso(L, s)
    for y in (3, 6, 9):
        L.front(JACKET, 1, y, "brass", 4)
    lapels(S, s + 1)
    collar(S, s + 2, h=1, g=1.1)
    S.pair(BODIES, (-3.8, 8.4, -3.6), (2, 2, 1), mat="cloth", seed=s + 3, grow=(0, 0, -0.2), shades=(3, 4), weights=(1, 2))
    S.cube("body", (1.6, 2, -3.6), (2, 2, 1), "cloth", s + 4, grow=(0, 0, -0.2), shades=(3, 4), weights=(1, 2))
    flare(S, 6, 1, s + 5, h=4, g=1.0)


def gambeson(L, S, s):
    shirt(L, "cloth", s, collar="round")
    _torso(L, s)
    for b in (BODY, *arms()):
        quilt(L, b, every=2)
    collar(S, s + 1, h=2, g=0.7)
    ring(S, 9.6, 3, 0.9, seed=s + 2, paint=lambda l, b: quilt(l, b, every=2))
    cuffs(S, 7.4, 2, 0.85, seed=s + 3)


def corset(L, S, s):
    for r in range(2, 12):
        L.row(JACKET, r, "cloth", 2 + (r == 2))
    _torso(L, s)
    fx, fy, _, _ = JACKET.face("front")
    for r in range(2, 12):
        L.put(fx + 3 + r % 2, fy + r, "leather", 3)
    S.cube("body", (-4, 3, -2), (8, 7, 4), "cloth", s, grow=(0.7, 0, 0.7), **SOFT,
           paint=lambda l, b: [l.put(b.face("front")[0] + 3 + y % 2, b.face("front")[1] + y, "leather", 3) for y in range(7)])
    S.pair(BODIES, (-3.2, 1.6, -2.4), (1, 2, 4), mat="cloth", seed=s + 1, grow=(0, 0, 0.6), shades=(2, 3), weights=(1, 1))


def cassock(L, S, s):
    shirt(L, "cloth", s, collar="round")
    _torso(L, s)
    hanging(L, "cloth", s, 12)
    _buttons(L, BODY, 4, range(1, 12))
    collar(S, s + 1, h=1, g=0.6, mat="white", shades=(4, 5))
    cuffs(S, 7.6, 2, 0.95, seed=s + 2, shades=(1, 2))
    flare(S, 6, 2, s + 3, h=3, g=1.0)


def wrap_robe(L, S, s):
    shirt(L, "cloth", s, collar="v")
    _torso(L, s)
    hanging(L, "cloth", s, 9)
    fx, fy, _, _ = BODY.face("front")
    for y in range(12):
        L.put(fx + min(7, 2 + y // 2), fy + y, "cloth", 1)
    cuffs(S, 4.4, 5, 1.2, seed=s + 1, paint=_hem(None))
    ring(S, 8, 3, 0.9, seed=s + 2, shades=(1, 2))
    flare(S, 6, 1, s + 3, h=4, g=1.05)


def dress(L, S, s):
    shirt(L, "cloth", s, collar="round", sleeves="short")
    _torso(L, s)
    hanging(L, "cloth", s, 9)
    L.row(BODY, 8, "cloth", 1)
    ring(S, 8.4, 1, 0.7, seed=s + 1, shades=(1, 2))
    shins(S, 2, 4, 0.95, seed=s + 2)
    shins(S, 5.6, 4, 1.25, seed=s + 3, paint=_hem(None))


def gown(L, S, s):
    shirt(L, "cloth", s, collar="v")
    _torso(L, s)
    hanging(L, "cloth", s, 12, trim="brass")
    cuffs(S, -2, 4, 1.2, seed=s + 1, paint=_slashed)
    ring(S, 8, 1, 0.75, "brass", s + 2, **METAL)
    flare(S, 1, 4, s + 3, h=3, g=0.95, trim="brass")


def sleeveless_tunic(L, S, s):
    shirt(L, "cloth", s, collar="v", sleeves="none")
    _torso(L, s)
    hanging(L, "cloth", s, 4)
    ring(S, 9.4, 1, 0.85, "leather", s + 1)
    buckle(S, (-1, 9, -3.4))
    shins(S, 1.4, 3, 0.95, seed=s + 2, paint=_hem(None))
    S.pair(BODIES, (-4, -0.3, -2), (2, 1, 4), mat="cloth", seed=s + 3, grow=(0.4, 0.1, 0.5), shades=(3, 4), weights=(1, 1))


# ---------------------------------------------------------------- legs


def shorts(L, S, s):
    trousers(L, "cloth", s, to=5)
    waistband(L, "cloth", s)
    _legs(L, s)
    ring(S, 10.2, 1, 0.5, "leather", s + 1)
    shins(S, 4.6, 1, 0.6, seed=s + 2, shades=(1, 2))


def overalls(L, S, s):
    trousers(L, "cloth", s, knees=True)
    fx, fy, _, _ = JACKET.face("front")
    for y in range(3, 12):
        for x in range(1, 7):
            L.put(fx + x, fy + y, "cloth", 2 + (y == 3))
    for y in range(3):
        L.front(JACKET, 1, y, "cloth", 2)
        L.front(JACKET, 6, y, "cloth", 2)
    for y in range(8):
        L.back(JACKET, 1 + y * 6 // 8, y, "cloth", 2)
        L.back(JACKET, 6 - y * 6 // 8, y, "cloth", 2)
    for y in range(8, 12):
        L.row(JACKET, y, "cloth", 2)
    _legs(L, s)
    S.pair(BODIES, (-3.2, 2.8, -2.9), (1, 1, 1), mat="brass", seed=s + 1, **METAL)
    S.cube("body", (-2, 5, -2.9), (4, 2, 1), "cloth", s + 2, grow=(0, 0, -0.2), shades=(1, 2), weights=(1, 2))
    shins(S, 10.6, 1, 0.6, seed=s + 3, shades=(3, 4))


def hose(L, S, s):
    trousers(L, "cloth", s)
    waistband(L, "cloth", s)
    ring(S, 10.4, 1, 0.4, seed=s + 1, shades=(1, 2))


def loincloth(L, S, s):
    L.row(PANTS[0], 0, "leather", 2)
    L.row(PANTS[1], 0, "leather", 2)
    ring(S, 10.2, 1, 0.6, "leather", s)
    S.cube("body", (-2, 11, -2.9), (4, 6, 1), "cloth", s + 1, grow=(0, 0, -0.2), pivot=(0, 11, -2.6), sway=3, **SOFT, paint=_hem(None))
    S.cube("body", (-2, 11, 1.9), (4, 6, 1), "cloth", s + 2, grow=(0, 0, -0.2), pivot=(0, 11, 2.2), sway=3, **SOFT, paint=_hem(None))


def sarong(L, S, s):
    waistband(L, "cloth", s)
    hanging(L, "cloth", s, 10)
    _legs(L, s)
    for p in PANTS:
        x0, y0, W, _ = p.band()
        for y in range(10):
            L.put(x0 + (y // 2) % W, y0 + y, "cloth", 1)
    shins(S, 2, 5, 0.95, seed=s + 1)
    shins(S, 6.6, 4, 1.15, seed=s + 2, paint=_hem(None))
    S.cube("body", (2.6, 10, -2.8), (2, 2, 1), "cloth", s + 3, **SOFT)


def chaps(L, S, s):
    for i, p in enumerate(PANTS):
        cols = [c for c in range(p.around) if p.side_of(c) != "back"]
        L.wrap(p, "leather", s + i, cols=cols, bottom=False)
    L.row(JACKET, 11, "leather", 2)
    ring(S, 10.4, 1, 0.6, "leather", s + 1)
    buckle(S, (-1, 10, -3.2))
    S.cube("right_leg", (-2.9, 1, -1), (1, 10, 2), "leather", s + 2, grow=(0, 0, -0.2), shades=(2, 3), weights=(1, 1),
           paint=lambda l, b: _fringe(l, b))
    S.cube("left_leg", (1.9, 1, -1), (1, 10, 2), "leather", s + 2, grow=(0, 0, -0.2), like=S.cubes[-1])


def _fringe(L: Layer, box: Box):
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(W):
            if (x + y) % 2:
                L.erase(x0 + x, y0 + y)


def patched_trousers(L, S, s):
    trousers(L, "cloth", s, knees=True)
    waistband(L, "cloth", s)
    _legs(L, s)
    for leg, (mat, x, y) in zip(LEGS, (("linen", 1, 5), ("brown", 0, 7))):
        for dx in (0, 1):
            for dy in (0, 1, 2):
                L.front(leg, x + dx, y + dy, mat, 2 + (dy == 0))
    ring(S, 10.2, 1, 0.5, "rope", s + 1, shades=(2, 3))
    shins(S, 10.4, 1, 0.6, seed=s + 2, shades=(1, 2))


def leggings(L, S, s):
    trousers(L, "cloth", s)
    for p in PANTS:
        L.wrap(p, "cloth", s + 3, rows=range(10, 12), top=False, bottom=False)
    shins(S, 10.2, 2, 0.4, seed=s + 1, paint=_ribbed)


def wrap_skirt(L, S, s):
    waistband(L, "cloth", s)
    hanging(L, "cloth", s, 7)
    _legs(L, s)
    shins(S, 2.4, 4, 0.95, seed=s + 1)
    shins(S, 5.4, 3, 1.15, seed=s + 2, paint=_hem(None))
    S.cube("body", (-3.6, 10.6, -3), (1, 7, 1), "cloth", s + 3, grow=(0, 0, -0.2), pivot=(-3, 10.6, -2.6), turn=(0, 0, 6), **SOFT)
    S.cube("body", (-3, 10, -3), (2, 2, 1), "cloth", s + 4, **SOFT)


def layered_skirt(L, S, s):
    waistband(L, "cloth", s)
    hanging(L, "cloth", s, 9)
    _legs(L, s)
    flare(S, 1, 3, s + 1, h=3, g=0.95, trim="cream")
    ring(S, 10, 1, 0.6, seed=s + 5, shades=(1, 2))


def pleated_skirt(L, S, s):
    waistband(L, "cloth", s)
    hanging(L, "cloth", s, 6)
    for p in PANTS:
        _pleats(L, Box(p.u, p.v, p.w, 6, p.d))
    _legs(L, s)
    shins(S, 1.6, 4, 1.05, seed=s + 1, paint=_pleats)
    ring(S, 10, 1, 0.6, seed=s + 2, shades=(1, 2))


def fur_leggings(L, S, s):
    trousers(L, "cloth", s)
    waistband(L, "cloth", s)
    _legs(L, s)
    shins(S, 4.6, 2, 0.8, "white", s + 1, paint=shaggy)
    shins(S, 9.6, 2, 0.8, "white", s + 2, paint=shaggy)


# ---------------------------------------------------------------- feet


def slippers(L, S, s):
    boots(L, "cloth", s, height=1)
    toes(S, "cloth", s + 1, depth=2, y=10.8, h=1, g=0.5)
    soles(S, "cloth", s + 2, g=0.5)


def moccasins(L, S, s):
    boots(L, "cloth", s, height=3)
    for leg in LEGS:
        for x in (1, 2):
            L.front(leg, x, 10, "cream", 4)
    toes(S, "cloth", s + 1, depth=2, y=10.2, h=2, g=0.45, paint=lambda l, b: l.put(b.top()[0] + 1, b.top()[1], "cream", 5))
    shins(S, 8.6, 1, 0.55, seed=s + 2, shades=(3, 4), paint=_hem("cream"))


def riding_boots(L, S, s):
    boots(L, "cloth", s, height=10)
    toes(S, "cloth", s + 1, depth=2, y=9.6, h=2)
    soles(S, "dark_leather", s + 2)
    shins(S, 1.8, 2, 0.95, seed=s + 3, shades=(3, 4))
    S.pair(LEG_BONES, (-0.5, 10.4, 2.4), (1, 1, 2), mat="brass", seed=s + 4, **METAL)


def buckled_shoes(L, S, s):
    boots(L, "cloth", s, height=2)
    toes(S, "cloth", s + 1, depth=2, y=10.4, h=1)
    soles(S, "dark_leather", s + 2)
    S.pair(LEG_BONES, (-1.5, 9.4, -3.8), (3, 2, 1), mat="brass", seed=s + 3, **METAL,
           paint=lambda l, b: l.erase(b.face("front")[0] + 1, b.face("front")[1] + 1 if b.h > 1 else b.face("front")[1]))


def pointed_shoes(L, S, s):
    boots(L, "cloth", s, height=2)
    toes(S, "cloth", s + 1, depth=2, y=10.4, h=1)
    S.pair(LEG_BONES, (-1, 10.8, -6), (2, 1, 2), mat="cloth", seed=s + 2, **SOFT)
    S.pair(LEG_BONES, (-0.5, 10.4, -7.4), (1, 1, 2), mat="cloth", seed=s + 3, pivot=(0, 11, -6), turn=(-20, 0, 0), **SOFT)
    soles(S, "dark_leather", s + 4)


def ankle_boots(L, S, s):
    boots(L, "cloth", s, height=4)
    for leg in LEGS:
        for y in (8, 9, 10):
            L.front(leg, 1 + y % 2, y, "leather", 4)
    toes(S, "cloth", s + 1, depth=2, y=9.8, h=2)
    soles(S, "dark_leather", s + 2)


def wool_socks(L, S, s):
    boots(L, "cloth", s, height=7)
    for leg in LEGS:
        stripes(L, leg, "cloth", 4, every=2, rows=range(5, 12))
    shins(S, 4.6, 2, 0.55, seed=s + 1, paint=_ribbed)
    toes(S, "cloth", s + 2, depth=1, y=10.6, h=1, g=0.35)


def spats(L, S, s):
    boots(L, "dark_leather", s, height=2)
    for leg in LEGS:
        L.wrap(leg, "cloth", s + 4, rows=range(7, 11), top=False, bottom=False)
    toes(S, "dark_leather", s + 1, depth=2, y=10.4, h=1)
    soles(S, "dark_leather", s + 2)
    shins(S, 7, 3, 0.55, seed=s + 3, paint=_studs("brass", 5, 4))


def pattens(L, S, s):
    for leg in LEGS:
        L.row(leg, 9, "rope", 3)
    S.pair(LEG_BONES, (-2, 11.6, -3), (4, 1, 5), mat="brown", seed=s, grow=(0.5, 0, 0.5), shades=(2, 3, 4), weights=(1, 2, 1))
    for z in (-2.6, 0.6):
        S.pair(LEG_BONES, (-1.5, 12.6, z), (3, 1, 1), mat="brown", seed=s + 1, shades=(1, 2), weights=(1, 1))
    S.pair(LEG_BONES, (-2, 10.2, -2.6), (4, 1, 1), mat="rope", seed=s + 2, grow=(0.5, 0, 0.1), shades=(2, 3), weights=(1, 1))


def straw_sandals(L, S, s):
    for leg in LEGS:
        for x in range(4):
            L.front(leg, x, 10, "straw", 3 if x in (1, 2) else 2)
        L.row(leg, 9, "straw", 2)
    soles(S, "straw", s, g=0.4, depth=6, z=-3.4)
    shins(S, 8.8, 1, 0.5, "straw", s + 1, shades=(2, 3))


def hobnail_boots(L, S, s):
    boots(L, "cloth", s, height=5)
    toes(S, "cloth", s + 1, depth=2, y=9.6, h=2)

    def nails(L: Layer, box: Box):
        bx, by, w, d = box.bottom()
        for x in range(w):
            for y in range(d):
                if (x + y) % 2 == 0:
                    L.put(bx + x, by + y, "iron", 5)
    S.pair(LEG_BONES, (-2, 11.4, -3), (4, 1, 5), mat="dark_leather", seed=s + 2, grow=(0.6, -0.1, 0.6), shades=(1, 2), weights=(1, 1),
           lit=False, paint=nails)
    shins(S, 6.8, 1, 0.75, "dark_leather", s + 3)


def wading_boots(L, S, s):
    boots(L, "cloth", s, height=12)
    for p in PANTS:
        L.wrap(p, "cloth", s + 5, rows=range(0, 3), top=False, bottom=False)
    toes(S, "cloth", s + 1, depth=2, y=9.6, h=2)
    soles(S, "soot", s + 2)
    shins(S, 0.4, 2, 0.95, seed=s + 3, shades=(3, 4))


CHEST = {
    "sweater": ("7a6a5a", sweater), "cardigan": ("8a7a64", cardigan), "frock_coat": ("2e3448", frock_coat), "duster": ("8a6a4a", duster),
    "greatcoat": ("4a4e44", greatcoat), "fur_coat": ("6a4a34", fur_coat), "oilskin_coat": ("", oilskin_coat),
    "lab_coat": ("f0eee8", lab_coat), "gambeson": ("b0a080", gambeson), "corset": ("5a2a34", corset), "cassock": ("2a2a2e", cassock),
    "wrap_robe": ("4a5a7a", wrap_robe), "dress": ("6a7a9a", dress), "gown": ("6a2a4a", gown), "sleeveless_tunic": ("8a7050", sleeveless_tunic),
}
LEGS_ = {
    "shorts": ("8a7a5a", shorts), "overalls": ("4a5a7a", overalls), "hose": ("6a3a3a", hose), "loincloth": ("b0a080", loincloth),
    "sarong": ("3a6a6a", sarong), "chaps": ("", chaps), "patched_trousers": ("7a6a50", patched_trousers), "leggings": ("3a3a40", leggings),
    "wrap_skirt": ("8a4a3a", wrap_skirt), "layered_skirt": ("7a5a7a", layered_skirt), "pleated_skirt": ("3a4a5a", pleated_skirt),
    "fur_leggings": ("6a5a44", fur_leggings),
}
FEET = {
    "slippers": ("7a3a4a", slippers), "moccasins": ("a08060", moccasins), "riding_boots": ("3a2a20", riding_boots),
    "buckled_shoes": ("2e2a2a", buckled_shoes), "pointed_shoes": ("6a3a3a", pointed_shoes), "ankle_boots": ("6a4a30", ankle_boots),
    "wool_socks": ("9a8a7a", wool_socks), "spats": ("d8d4c8", spats), "pattens": ("", pattens), "straw_sandals": ("", straw_sandals),
    "hobnail_boots": ("5a4030", hobnail_boots), "wading_boots": ("3a4a3a", wading_boots),
}
