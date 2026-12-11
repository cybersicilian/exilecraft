"""Hand and waist pieces (2026-12-03). Hand pieces paint the arms and sleeves toward the hand and stand off a coat's
sleeves (WornMesh.Fit.HANDS); waist pieces paint the jacket's and trousers' rows about the hips and stand off a coat
(Fit.WAIST). Arms y -2..10 (the hand at the bottom); body x -4..4, y 0..12, z -2..2; legs y 0..12; the front toward -z.
"""
from __future__ import annotations

from clothes_art import METAL, SOFT, _hem, _wound, cuffs, ring, shaggy
from clothes_art_head import _studs, _top_inner
from garments import gloves as _gloves
from garments import strap
from hair_art import _tuft
from shapes import ARMS, BODIES, arm_at
from skin_kit import JACKET, PANTS, Box, Layer, arms, sleeves

# ---------------------------------------------------------------- hands


def _hands(L: Layer, mat: str, s: int, top: int, bottom: int = 11, shade_top: int = 3):
    """Cloth on both arms and their sleeves from row `top` to `bottom`."""
    for i, (arm, sleeve) in enumerate(zip(arms(), sleeves())):
        L.wrap(arm, mat, s + i, rows=range(top, bottom + 1), top=False, bottom=bottom == 11)
        L.wrap(sleeve, mat, s + 4 + i, rows=range(top, bottom + 1), top=False, bottom=False)
        L.row(sleeve, top, mat, shade_top)


def gloves(L, S, s):
    _gloves(L, "cloth", s, rows=3)
    _hands(L, "cloth", s, 9)
    cuffs(S, 6.8, 1, 0.75, seed=s + 1, shades=(3, 4))


def work_gloves(L, S, s):
    _hands(L, "cloth", s, 8)
    for arm in arms():
        x0, y0, w, _ = arm.face("front")
        for x in range(w):
            for y in (9, 10, 11):
                L.put(x0 + x, y0 + y, "leather", 2 + (y == 9))
    cuffs(S, 5.8, 2, 0.95, seed=s + 1, **SOFT, paint=_hem(None))


def fingerless_gloves(L, S, s):
    _hands(L, "cloth", s, 8, bottom=10)
    cuffs(S, 6, 1, 0.7, seed=s + 1, shades=(3, 4))


def long_gloves(L, S, s):
    _hands(L, "cloth", s, 3)
    cuffs(S, 0.8, 1, 0.75, seed=s + 1, shades=(3, 4))


def mittens(L, S, s):
    _hands(L, "cloth", s, 9)
    cuffs(S, 6.4, 2, 0.95, "white", s + 1, paint=shaggy)
    at, w = arm_at(8)
    S.pair(ARMS, (at[0] + w - 0.6, 8, -1), (1, 2, 2), mat="cloth", seed=s + 2, **SOFT)


def bracers(L, S, s):
    _hands(L, "leather", s, 5, bottom=8)
    cuffs(S, 3, 4, 0.75, "leather", s + 1, shades=(2, 3, 4), weights=(1, 2, 1), paint=_studs("brass", 5, 3))


def arm_wraps(L, S, s):
    for i, (arm, sleeve) in enumerate(zip(arms(), sleeves())):
        L.wrap(sleeve, "cloth", s + i, rows=range(2, 10), top=False, bottom=False)
        _wound(L, sleeve, range(2, 10))
    for i, y in enumerate((1.4, 4, 6.6)):
        cuffs(S, y, 1, 0.65, seed=s + 2 + i, turn=(0, 0, 6 if i % 2 else -6), pivot=(0, y, 0), shades=(3, 4))


def hand_wraps(L, S, s):
    for i, (arm, sleeve) in enumerate(zip(arms(), sleeves())):
        L.wrap(arm, "cloth", s + i, rows=range(8, 12), top=False)
        L.wrap(sleeve, "cloth", s + 4 + i, rows=range(8, 12), top=False, bottom=False)
        _wound(L, sleeve, range(8, 12))
    cuffs(S, 6, 1, 0.6, seed=s + 2, turn=(0, 0, 8), pivot=(0, 6, 0), shades=(3, 4))
    cuffs(S, 7.6, 1, 0.6, seed=s + 3, turn=(0, 0, -6), pivot=(0, 7.6, 0), shades=(3, 4))


def rings(L, S, s):
    for i, (arm, mat) in enumerate(zip(arms(), ("red", "glass"))):
        x0, y0, w, _ = arm.face("front")
        L.put(x0 + 1, y0 + 10, "brass", 4)
        L.put(x0 + w - 2, y0 + 10, mat, 4)
    at, w = arm_at(9.6)
    S.pair(ARMS, (at[0] + 1, 9.4, -2.5), (1, 1, 1), mat="brass", seed=s, grow=(0.1, 0.1, 0.1), **METAL)


def bangles(L, S, s):
    for i, y in enumerate((6.4, 7.2, 8)):
        cuffs(S, y, 1, 0.45 + 0.12 * (i % 2), "brass", s + i, **METAL, paint=lambda l, b: [l.erase(*p) for p in _top_inner(b)])


def lace_cuffs(L, S, s):
    def lace(L: Layer, box: Box):
        x0, y0, W, H = box.band()
        for x in range(W):
            for y in range(H):
                L.put(x0 + x, y0 + y, "cloth", 4 if (x + y) % 2 else 5)
            if x % 2:
                L.erase(x0 + x, y0 + H - 1)
        [L.erase(*p) for p in _top_inner(box)]
    cuffs(S, 7.4, 2, 1.15, seed=s, paint=lace)


def archers_glove(L, S, s):
    arm, sleeve = arms()[0], sleeves()[0]
    L.wrap(arm, "leather", s, rows=range(8, 12), top=False)
    L.wrap(sleeve, "leather", s + 1, rows=range(8, 12), top=False, bottom=False)
    L.row(sleeve, 8, "dark_leather", 2)
    at, w = arm_at(6.4)
    S.cube("right_arm", at, (w, 2, 4), "leather", s + 2, grow=(0.7, 0.05, 0.7), shades=(2, 3), weights=(1, 2), paint=_hem("dark_leather"))


# ---------------------------------------------------------------- waist


def _belt(L: Layer, mat: str, row: int = 10):
    for box in (JACKET,):
        L.row(box, row, mat, 2)
        L.row(box, row + 1, mat, 1)


def belt(L, S, s):
    # its strap is cloth, undyed leather brown, so a belt made from dyed leather shows its colour (#2792)
    _belt(L, "cloth")
    ring(S, 9.8, 1, 0.75, "cloth", s, shades=(2, 3), weights=(2, 1))
    S.cube("body", (-1, 9.4, -3.1), (2, 2, 1), "brass", s + 1, **METAL, paint=lambda l, b: l.erase(b.face("front")[0] + 1, b.face("front")[1] + 1))


def sash(L, S, s):
    for r in (9, 10, 11):
        L.row(JACKET, r, "cloth", 2 + (r == 9))
    ring(S, 9, 2, 0.85, seed=s)
    S.cube("body", (3, 9, -3), (2, 2, 1), "cloth", s + 1, **SOFT)
    S.cube("body", (3.4, 10.6, -2.8), (1, 6, 1), "cloth", s + 2, pivot=(4, 10.6, -2.4), turn=(0, 0, -8), sway=5, **SOFT, paint=_hem(None))
    S.cube("body", (4.4, 10.6, -2.6), (1, 5, 1), "cloth", s + 3, pivot=(4.6, 10.6, -2.4), turn=(0, 0, -16), sway=5, **SOFT)


def rope_belt(L, S, s):
    L.row(JACKET, 10, "rope", 3)
    ring(S, 9.8, 1, 0.7, "rope", s, shades=(2, 3), weights=(1, 1))
    S.cube("body", (-2.5, 9.6, -3), (1, 1, 1), "rope", s + 1, shades=(3, 4), weights=(1, 1))
    S.pair(BODIES, (-3, 10.6, -2.9), (1, 4, 1), mat="rope", seed=s + 2, pivot=(-2.5, 10.6, -2.6), turn=(0, 0, 6), sway=5,
           shades=(2, 3), weights=(1, 1), paint=lambda l, b: _tuft(l, b, 1))


def tool_belt(L, S, s):
    _belt(L, "leather")
    ring(S, 9.6, 2, 0.75, "leather", s, shades=(2, 3), weights=(2, 1))
    S.cube("body", (-4.6, 10.4, -3), (2, 3, 2), "leather", s + 1, shades=(1, 2), weights=(1, 1))
    S.cube("body", (2.8, 9.2, -3.2), (2, 1, 1), "iron", s + 2, **METAL)
    S.cube("body", (3.3, 10.2, -3.2), (1, 3, 1), "leather", s + 3, shades=(2, 3), weights=(1, 1))
    S.cube("body", (-0.5, 10.6, -3.1), (1, 3, 1), "iron", s + 4, pivot=(0, 10.6, -3), turn=(0, 0, 18), **METAL)


def pouch_belt(L, S, s):
    _belt(L, "leather")
    ring(S, 9.8, 1, 0.75, "leather", s, shades=(2, 3), weights=(2, 1))
    for i, (x, z) in enumerate(((-3.6, -3.4), (1.6, -3.4), (4.4, -1))):
        size = (1, 3, 2) if abs(x) > 4 else (2, 3, 1)
        S.cube("body", (x, 10.4, z), size, "leather", s + 1 + i, shades=(1, 2, 3), weights=(1, 2, 1),
               paint=lambda l, b: l.put(b.face("front")[0], b.face("front")[1], "brass", 4))


def coin_purse(L, S, s):
    L.row(JACKET, 10, "rope", 2)
    ring(S, 9.8, 1, 0.55, "rope", s, shades=(2, 3), weights=(1, 1))
    S.cube("body", (3, 10.4, -2.4), (2, 3, 2), "cloth", s + 1, pivot=(4, 10.4, -1.4), sway=4, **SOFT,
           paint=lambda l, b: [l.put(b.face("front")[0] + i, b.face("front")[1] + 2, "brass", 4 + i) for i in (0, 1)])


def chain_belt(L, S, s):
    x0, y0, W, _ = JACKET.band()
    for x in range(W):
        L.put(x0 + x, y0 + 10, "iron", 3 if x % 2 else 5)
    ring(S, 9.8, 1, 0.65, "iron", s, **METAL, paint=lambda l, b: [l.erase(*p) for p in _top_inner(b)])
    S.cube("body", (2, 10.6, -2.8), (1, 4, 1), "iron", s + 1, pivot=(2.5, 10.6, -2.6), sway=5, **METAL)


def corset_belt(L, S, s):
    for r in range(6, 12):
        L.row(JACKET, r, "cloth", 2)
    fx, fy, _, _ = JACKET.face("front")
    for r in range(6, 12):
        L.put(fx + 3 + r % 2, fy + r, "leather", 3)
    S.cube("body", (-4, 6.6, -2), (8, 4, 4), "cloth", s, grow=(0.75, 0, 0.75), **SOFT,
           paint=lambda l, b: [l.put(b.face("front")[0] + 3 + y % 2, b.face("front")[1] + y, "leather", 3) for y in range(4)])


def obi(L, S, s):
    for r in range(7, 12):
        L.row(JACKET, r, "cloth", 2 + (r == 7))
    ring(S, 7.6, 3, 0.85, seed=s)
    S.cube("body", (-2, 7.6, 2.4), (4, 3, 2), "cloth", s + 1, **SOFT)
    S.pair(BODIES, (-5, 7, 2.8), (3, 4, 1), mat="cloth", seed=s + 2, pivot=(-2, 9, 3), turn=(0, 0, -12), **SOFT, paint=_hem(None))


def hip_scarf(L, S, s):
    L.row(JACKET, 11, "cloth", 3)
    for p in PANTS:
        L.wrap(p, "cloth", s, rows=range(3), bottom=False)
        x0, y0, W, _ = p.band()
        for x in range(0, W, 2):
            L.put(x0 + x, y0 + 3, "brass", 4)
    ring(S, 10.6, 1, 0.75, seed=s + 1)
    S.cube("body", (-1, 11.2, -3), (6, 4, 1), "cloth", s + 2, pivot=(2, 11.2, -2.6), turn=(-4, 0, 10), sway=3, **SOFT,
           paint=lambda l, b: [l.put(b.face("front")[0] + x, b.face("front")[1] + 3, "brass", 4) for x in range(0, 6, 2)])


def key_ring(L, S, s):
    L.row(JACKET, 10, "leather", 2)
    ring(S, 9.8, 1, 0.55, "leather", s, shades=(2, 3), weights=(2, 1))
    S.cube("body", (-4.2, 10.4, -2.2), (1, 2, 2), "iron", s + 1, **METAL, paint=lambda l, b: [l.erase(*p) for p in _top_inner(b)])
    for i, (z, mat) in enumerate(((-2.4, "brass"), (-1.2, "iron"), (0, "brass"))):
        S.cube("body", (-4.4, 12, z), (1, 3, 1), mat, s + 2 + i, pivot=(-4.2, 11.6, z + 0.5), turn=((i - 1) * 10, 0, 0), sway=5, **METAL)


def powder_horn(L, S, s):
    strap(L, "leather")
    S.cube("body", (2.4, 9.4, -3.2), (2, 2, 5), "cream", s, pivot=(3.4, 10.4, -0.7), turn=(0, 30, -20), shades=(3, 4, 5), weights=(1, 2, 1))
    S.cube("body", (2.4, 9.4, -4.2), (2, 2, 1), "brass", s + 1, pivot=(3.4, 10.4, -0.7), turn=(0, 30, -20), **METAL)


def satchel(L, S, s):
    strap(L, "leather")
    S.cube("body", (3.6, 7.6, -2), (2, 4, 4), "cloth", s, grow=(0.2, 0, 0.2), **SOFT)
    S.cube("body", (5, 7.4, -2), (1, 2, 4), "cloth", s + 1, grow=(0.2, 0.1, 0.25), shades=(1, 2), weights=(1, 2),
           paint=lambda l, b: l.put(b.face("left")[0] + 1, b.face("left")[1] + 1, "brass", 4))


HANDS = {
    "gloves": ("5a4a3a", gloves), "work_gloves": ("b0a084", work_gloves), "fingerless_gloves": ("4a4a4e", fingerless_gloves),
    "long_gloves": ("ece6dc", long_gloves), "mittens": ("9a3a34", mittens), "bracers": ("", bracers),
    "arm_wraps": ("c8b894", arm_wraps), "hand_wraps": ("d8ccae", hand_wraps), "rings": ("", rings), "bangles": ("", bangles),
    "lace_cuffs": ("f4f0e8", lace_cuffs), "archers_glove": ("", archers_glove),
}
WAIST = {
    "belt": ("7a5234", belt), "sash": ("9a2a34", sash), "rope_belt": ("", rope_belt), "tool_belt": ("", tool_belt),
    "pouch_belt": ("", pouch_belt), "coin_purse": ("6a4a3a", coin_purse), "chain_belt": ("", chain_belt),
    "corset_belt": ("3a2a34", corset_belt), "obi": ("2e4a6a", obi), "hip_scarf": ("7a3a6a", hip_scarf), "key_ring": ("", key_ring),
    "powder_horn": ("", powder_horn), "satchel": ("8a6a48", satchel),
}
