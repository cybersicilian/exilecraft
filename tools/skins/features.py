"""What only sleepers (players) choose on the Look page: more skin tones, eyes, hair and its colours, beards, faces, the
hides of the species, scars, make-up, face paint and tattoos (docs/characters.md, The Look page).

Three kinds of grey are tinted in game: hair and beards by a hair colour ('hair'), skin marks by the skin's lightest
shade or a picked colour ('tone', shaded as a skin ramp is against its lightest), inks by an ink ('ink', flat). Ivory,
horn and the like are drawn in their own colours. Face columns run from the viewer's left; eyes are on row 4, the nose
on row 5, the mouth on row 6.
"""
from __future__ import annotations

import numpy as np

from skin_kit import BODY, HAT, HEAD, JACKET, L_LEG, LEGS, R_LEG, Box, Layer, arms, clumps, sleeves

FEATURE_RAMPS: dict[str, list[str]] = {
    "tone": ["7a625c", "967e78", "b6a29c", "d2c6c2", "e8e4e2", "ffffff"],
    "stubble": ["949290", "a8a6a4"],
    "ink": ["8c8c8c", "b4b4b4", "dcdcdc", "ffffff"],
    "ivory": ["8a7e5e", "b4a884", "d8cea8", "eee6c8"],
    "horn": ["3a2c1c", "5a4630", "7a6246", "9a8260"],
    "pinkskin": ["a86a66", "c08680", "d4a098"],
    "whisker": ["9a9a94", "c8c8c0", "e8e8e0"],
    "white": ["ffffff"],
}

# Common skin tones beyond the townsfolk's six, worn by every species with no palette of its own. Drawn with one eye
# colour; the others are painted over it. Append, never insert: a body's noise is seeded by its place here.
SLEEPER_TONES: dict[str, list[str]] = {
    "porcelain": ["96706a", "b88e86", "d8aea4", "eecabe", "f8dcd2", "fdece4"],
    "rosy": ["86483e", "a8645a", "ca8478", "e09e90", "eeb6a8", "f8cec2"],
    "honey": ["6e4a22", "906632", "b28446", "caa05e", "dcb678", "eacc94"],
    "sienna": ["5a2c1a", "7a4028", "985638", "ae6c4a", "c0825e", "d09874"],
    "umber_brown": ["34201a", "4a2e26", "623e34", "764e42", "8a6052", "9e7464"],
    "jet": ["1c1210", "281a18", "362422", "44302c", "523c38", "604a44"],
}

# Eyes any tone may have: [painted, shown]. The species' own (ember, lamp, void, ...) stay theirs.
COMMON_IRISES: dict[str, list[str]] = {
    "hazel": ["4a3a18", "7a6430"], "ice": ["6a94b0", "a4cce0"], "black": ["0c0a0a", "201c1c"],
    "copper": ["7a3c1a", "b06434"], "teal": ["1c5c60", "2e8a8e"], "rose": ["8a3a52", "c0647e"],
    "silver": ["8a9298", "c0c8cc"], "indigo": ["2a2a6a", "4848a0"],
}
COMMON_EYES = ("brown", "blue", "green", "amber", "grey", "violet", "gold", "sea", *COMMON_IRISES)

# Mid tone each of sleepers' own hair colours lands on.
HAIR_DYES: dict[str, str] = {
    "platinum": "dcd2b4", "strawberry": "c07a4e", "mahogany": "5c2820", "silver": "aeb4ba", "ash": "7a746e",
    "rose": "b8607a", "blood": "7a1c1c", "lavender": "9078b0", "sky": "5a90b8", "leaf": "6a9a3c", "gold": "c89a28",
}

INKS: dict[str, str] = {
    "black": "1e1a1c", "soot": "4a4648", "white": "e4e0d6", "woad": "2c4a82", "sky": "5a94c4", "madder": "8a2c24",
    "blood": "6a1414", "rose": "c05a72", "ochre": "b8842c", "gold": "dcb83c", "verdigris": "3a8a74", "leaf": "5a8a34",
    "plum": "5c2e5e", "umber": "5a3a24",
}

# ---------------------------------------------------------------- faces

def _f(L: Layer, cells, mat: str = "tone", box: Box = HEAD):
    """Face cells: (column, row, shade)."""
    for x, y, s in cells:
        L.front(box, x, y, mat, s)


def face_smiling(L: Layer): _f(L, [(2, 5, 1), (5, 5, 1), (2, 6, 2), (5, 6, 2)])
def face_stern(L: Layer): _f(L, [(2, 7, 1), (5, 7, 1), (2, 3, 1), (5, 3, 1)])
def face_wide_mouth(L: Layer): _f(L, [(x, 6, 0) for x in (2, 3, 4, 5)])
def face_broad_nose(L: Layer): _f(L, [(2, 5, 2), (3, 5, 1), (4, 5, 1), (5, 5, 2)])
def face_long_nose(L: Layer): _f(L, [(3, 3, 5), (3, 4, 5), (4, 4, 3), (3, 5, 4), (4, 5, 1)])
def face_strong_jaw(L: Layer): _f(L, [(0, 6, 1), (7, 6, 1), *((x, 7, 1) for x in range(8)), (3, 7, 2), (4, 7, 2)])
def face_heavy_brow(L: Layer): _f(L, [(x, 3, 1) for x in (1, 2, 5, 6)] + [(3, 3, 2), (4, 3, 2)])
def face_hollow(L: Layer): _f(L, [(1, 5, 1), (6, 5, 1), (1, 6, 1), (6, 6, 1), (1, 3, 2), (6, 3, 2)])
def face_round(L: Layer): _f(L, [(1, 5, 5), (6, 5, 5), (1, 6, 5), (6, 6, 5)])


def face_lined(L: Layer):
    _f(L, [(x, 2, 2) for x in (2, 3, 4, 5)] + [(2, 1, 3), (5, 1, 3), (1, 5, 2), (6, 5, 2), (2, 6, 1), (5, 6, 1), (0, 4, 2), (7, 4, 2)])


def face_hooded_eyes(L: Layer): _f(L, [(x, 3, 2) for x in (1, 2, 5, 6)])


def face_tusks(L: Layer): _f(L, [(x, 6, 0) for x in (2, 3, 4, 5)])
def face_gape(L: Layer): _f(L, [(x, 6, 0) for x in range(8)] + [(x, 7, 4) for x in range(1, 7)])
def face_many_eyes(L: Layer): _f(L, [(2, 2, 0), (5, 2, 0), (1, 3, 0), (6, 3, 0)])
def face_grille(L: Layer): _f(L, [(x, y, 0 if x % 2 else 4) for y in (6, 7) for x in range(1, 7)])


# face -> species that may have it (empty: any). Muzzles, beaks, tusks and the like are boxes (body_parts.py).
FACES: dict[str, tuple[str, ...]] = {
    "smiling": (), "stern": (), "round": (), "hollow": (), "lined": (), "strong_jaw": (), "heavy_brow": (),
    "hooded_eyes": (), "broad_nose": (), "long_nose": (), "wide_mouth": (),
    "tusks": ("fenhulk", "piglin", "fellborn", "torfolk", "kobold"),
    "fangs": ("grimalkin", "drakekin", "coilkin", "fellborn", "gravewoken", "scentfolk", "kobold", "deep_one"),
    "muzzle": ("grimalkin", "scentfolk", "drakekin", "kobold", "coilkin", "capran", "ringtail"),
    "long_muzzle": ("scentfolk", "drakekin", "kobold", "coilkin", "gnawling", "possumkin"),
    "snout": ("piglin", "aurochs", "fenhulk", "ursan"), "beak": ("aerieborn", "shellback", "floekin"), "mandibles": ("myrmid", "cinderborn", "crustfolk"),
    "gape": ("marshling", "deep_one", "tidekin", "sporeling"), "whiskers": ("grimalkin", "scentfolk", "deep_one"),
    "many_eyes": ("myrmid", "endling", "mantlefolk", "shardborn"), "grille": ("wrought",),
    "tendrils": ("mantlefolk", "deep_one"),
}


# ---------------------------------------------------------------- hides: patterns over the whole skin

def skin_boxes() -> tuple[Box, ...]:
    return HEAD, BODY, *arms(), R_LEG, L_LEG


def _cells(box: Box):
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(W):
            yield x, y, x0 + x, y0 + y


def _clear_eyes(L: Layer):
    fx, fy, _, _ = HEAD.face("front")
    for x in (1, 2, 5, 6):
        L.erase(fx + x, fy + 4)


def _walk(L: Layer, box: Box, r, start: int, length: int, mat: str, shade: int, down: float = 0.6):
    x0, y0, W, H = box.band()
    x, y = start % W, int(r.integers(0, max(1, H // 3)))
    for _ in range(length):
        L.put(x0 + x, y0 + y, mat, shade)
        if r.random() < down:
            y += 1
        else:
            x = (x + int(r.choice((-1, 1)))) % W
        if y >= H:
            break


def _scatter(L: Layer, r, share: float, shade: int, boxes=None, mat: str = "tone"):
    for box in boxes or skin_boxes():
        for _, _, px, py in _cells(box):
            if r.random() < share:
                L.put(px, py, mat, shade)


def _blotch(L: Layer, seed: int, share: float, shade: int, boxes=None, grain: float = 2):
    for i, box in enumerate(boxes or skin_boxes()):
        _, _, W, H = box.band()
        n = clumps(seed + i, [0, 1], [1 - share, share], grain, shape=(H, W))
        for x, y, px, py in _cells(box):
            if n[y, x]:
                L.put(px, py, "tone", shade)


def hide_freckles(L, s):
    r = np.random.default_rng(s)
    fx, fy, _, _ = HEAD.face("front")
    for x, y in ((1, 5), (2, 5), (5, 5), (6, 5), (3, 5), (0, 5), (7, 4), (1, 6)):
        if r.random() < 0.8:
            L.put(fx + x, fy + y, "tone", 2)
    for box in arms():
        for x, y, px, py in _cells(box):
            if y < 5 and r.random() < 0.08:
                L.put(px, py, "tone", 2)


def hide_moles(L, s):
    _f(L, [(6, 6, 1), (1, 2, 1)])
    L.front(BODY, 2, 1, "tone", 1)
    L.put(arms()[0].band()[0] + 5, arms()[0].band()[1] + 4, "tone", 1)


def hide_weathered(L, s): _blotch(L, s, 0.22, 2, boxes=(HEAD, *arms()))
def hide_patches(L, s): _blotch(L, s, 0.2, 5, grain=3); _clear_eyes(L)
def hide_dapples(L, s): _blotch(L, s, 0.25, 5, grain=1); _clear_eyes(L)


def hide_spots(L, s):
    r = np.random.default_rng(s)
    for box in skin_boxes():
        x0, y0, W, H = box.band()
        for gy in range(0, H, 3):
            for gx in range(0, W, 4):
                x, y = (gx + (gy // 3 % 2) * 2 + int(r.integers(0, 2))) % W, gy + int(r.integers(0, 2))
                if y < H:
                    L.put(x0 + x, y0 + y, "tone", 1)
                    if r.random() < 0.4:
                        L.put(x0 + (x + 1) % W, y0 + y, "tone", 2)
    _clear_eyes(L)


def hide_stripes(L, s):
    r = np.random.default_rng(s)
    for box in skin_boxes():
        x0, y0, W, H = box.band()
        for y in range(1, H, 3):
            gap = int(r.integers(0, W))
            for x in range(W):
                if box is HEAD and box.side_of(x) == "front" and 2 <= y <= 6 and 2 <= x - box.d <= 5:
                    continue
                if (x - gap) % W > 2:
                    L.put(x0 + x, y0 + y, "tone", 1)
    tx, ty, _, th = HEAD.top()
    for y in range(th):
        for x in (2, 5):
            L.put(tx + x, ty + y, "tone", 1)
    _clear_eyes(L)


def hide_mask(L, s):
    _f(L, [(x, y, 1) for y in (3, 4, 5) for x in (0, 1, 2, 5, 6, 7)] + [(3, 3, 2), (4, 3, 2)])
    for side in ("right", "left"):
        x0, y0, w, _ = HEAD.face(side)
        for f in range(3):
            L.put(x0 + (w - 1 - f if side == "right" else f), y0 + 4, "tone", 1)
    _clear_eyes(L)


def hide_blaze(L, s):
    _f(L, [(x, y, 5) for y in range(8) for x in (3, 4)])
    for y in range(7):
        for x in range(3, 5):
            L.front(BODY, x, y, "tone", 5)
    for leg in LEGS:
        for y in range(9, 12):
            for x in range(leg.around):
                L.put(leg.band()[0] + x, leg.band()[1] + y, "tone", 5)


def hide_belly(L, s):
    _f(L, [(x, y, 5) for y in (6, 7) for x in range(2, 6) if not (y == 6 and x in (3, 4))])
    for y in range(12):
        for x in range(2, 6):
            L.front(BODY, x, y, "tone", 4 + (y % 3 != 2))
    for leg in LEGS:
        for y in range(5):
            for x in (1, 2):
                L.front(leg, x, y, "tone", 5)


def hide_scales(L, s):
    for box in skin_boxes():
        for x, y, px, py in _cells(box):
            face = box is HEAD and box.side_of(x) == "front" and 1 <= x - box.d <= 6 and y >= 3
            if face:
                continue
            if y % 3 == 2 and (x + (y // 3) * 2) % 4 < 3:
                L.put(px, py, "tone", 2)
            elif y % 3 == 0 and (x + (y // 3) * 2) % 4 == 1:
                L.put(px, py, "tone", 5)


def hide_diamonds(L, s):
    for box in (BODY, R_LEG, L_LEG, *arms(), HEAD):
        fx, fy, w, h = box.face("back")
        c = (w - 1) / 2
        for y in range(h):
            for x in range(w):
                d = abs(x - c) + abs(y % 6 - 2.5)
                if 1.5 <= d < 2.6:
                    L.put(fx + x, fy + y, "tone", 0)
                elif d < 1.5:
                    L.put(fx + x, fy + y, "tone", 5)
    _f(L, [(3, 1, 0), (4, 1, 0), (2, 2, 0), (5, 2, 0), (3, 3, 2), (4, 3, 2)])


def hide_plates(L, s):
    for box in skin_boxes():
        for x, y, px, py in _cells(box):
            if box is HEAD and box.side_of(x) == "front" and 3 <= y <= 6:
                continue
            if y in (3, 7, 11):
                L.put(px, py, "tone", 1)
            elif y in (4, 8, 0):
                L.put(px, py, "tone", 5)
    for y in range(12):
        L.front(BODY, 4, y, "tone", 1)


def hide_rivets(L, s):
    for box in (BODY, *arms(), R_LEG, L_LEG):
        x0, y0, W, H = box.band()
        for y in (1, H - 2):
            for x in range(1, W, 3):
                L.put(x0 + x, y0 + y, "tone", 5)
                L.put(x0 + x, y0 + y + 1, "tone", 1)
    _f(L, [(0, 1, 5), (7, 1, 5), (0, 7, 5), (7, 7, 5), (0, 2, 1), (7, 2, 1)])


def hide_filigree(L, s):
    for box in (BODY, *arms()):
        fx, fy, w, h = box.face("front")
        for y in range(1, h - 1):
            x = 1 if (y // 3) % 2 else w - 2
            L.put(fx + x, fy + y, "tone", 5)
            if y % 3 == 0:
                for k in range(1, w - 1):
                    L.put(fx + k, fy + y, "tone", 5)
    _f(L, [(0, 2, 5), (0, 3, 5), (1, 2, 5), (7, 2, 5), (7, 3, 5), (6, 2, 5), (3, 1, 5), (4, 1, 5)])


def hide_cracks(L, s):
    r = np.random.default_rng(s)
    for box in skin_boxes():
        for k in range(3):
            _walk(L, box, r, int(r.integers(0, box.around)), 9, "tone", 0)
    _clear_eyes(L)


def hide_veins(L, s):
    r = np.random.default_rng(s)
    for box in (HEAD, BODY, *arms()):
        for k in range(2 + (box is BODY)):
            _walk(L, box, r, int(r.integers(0, box.around)), 8, "tone", 2, down=0.75)
    _clear_eyes(L)


def hide_speckles(L, s): _scatter(L, np.random.default_rng(s), 0.05, 5); _clear_eyes(L)


def hide_constellation(L, s):
    r = np.random.default_rng(s)
    _scatter(L, r, 0.035, 5)
    for pts in (((1, 1), (2, 2), (4, 2), (5, 4), (6, 5)), ((1, 8), (3, 7), (4, 9), (6, 10))):
        for x, y in pts:
            L.front(BODY, x, y, "tone", 5)
            L.back(BODY, 7 - x, y, "tone", 5)
    _clear_eyes(L)


def hide_bands(L, s):
    r = np.random.default_rng(s)
    for box in skin_boxes():
        x0, y0, W, H = box.band()
        for y in range(2, H, 3):
            slip = int(r.integers(0, W))
            for x in range(W):
                if box is HEAD and box.side_of(x) == "front" and 3 <= y <= 6:
                    continue
                L.put(x0 + x, y0 + y - ((x - slip) % W > W // 2), "tone", 1)


def hide_stitches(L, s):
    for box, col in ((BODY, 2), (arms()[0], 5), (L_LEG, 6), (HEAD, 13)):
        x0, y0, W, H = box.band()
        for y in range(1, min(H, 9)):
            L.put(x0 + col % W, y0 + y, "tone", 0)
            if y % 2:
                L.put(x0 + (col + 1) % W, y0 + y, "tone", 1)
                L.put(x0 + (col - 1) % W, y0 + y, "tone", 1)
    _clear_eyes(L)


GLYPHS = (("101", "111", "100"), ("110", "011", "110"), ("010", "111", "010"), ("111", "001", "011"), ("101", "010", "101"))


def _glyph(L: Layer, x: int, y: int, i: int, mat: str = "tone", shade: int = 5):
    for dy, row in enumerate(GLYPHS[i % len(GLYPHS)]):
        for dx, c in enumerate(row):
            if c == "1":
                L.put(x + dx, y + dy, mat, shade)


def hide_runes(L, s):
    for i, arm in enumerate(arms()):
        fx, fy, w, _ = arm.face("right" if i == 0 else "left")
        for k in range(3):
            _glyph(L, fx, fy + k * 4, k + i)
    fx, fy, _, _ = BODY.face("front")
    _glyph(L, fx + 3, fy + 2, 2)
    _f(L, [(3, 1, 5), (4, 1, 5), (3, 2, 5), (4, 0, 5)])


def hide_feathers(L, s):
    for box in (*arms(), BODY, R_LEG, L_LEG):
        for x, y, px, py in _cells(box):
            front = box is BODY and box.side_of(x) == "front"
            if front and y > 3:
                continue
            if (y + (x % 4 in (0, 3))) % 3 == 0:
                L.put(px, py, "tone", 2)
            elif (y + (x % 4 in (0, 3))) % 3 == 1 and x % 4 in (1, 2):
                L.put(px, py, "tone", 5)
    tx, ty, tw, th = HEAD.top()
    for y in range(th):
        for x in range(tw):
            if (y + (x % 4 in (0, 3))) % 3 == 0:
                L.put(tx + x, ty + y, "tone", 2)


def hide_tufts(L, s):
    r = np.random.default_rng(s)
    for box in (BODY, *arms(), R_LEG, L_LEG, HEAD):
        x0, y0, W, H = box.band()
        for _ in range(5):
            x, y = int(r.integers(W)), int(r.integers(0, H - 2)) if box is not HEAD else int(r.integers(0, 3))
            for dx, dy, sh in ((0, 0, 5), (1, 0, 4), (0, 1, 3), (1, 1, 1), (2, 1, 3)):
                L.put(x0 + (x + dx) % W, y0 + y + dy, "tone", sh)
    _clear_eyes(L)


def hide_gills(L, s):
    for side in ("right", "left"):
        x0, y0, w, _ = HEAD.face(side)
        for y in (5, 6, 7):
            for f in (1, 2, 3):
                L.put(x0 + (w - 1 - f if side == "right" else f), y0 + y, "tone", 0 if f % 2 else 2)
        bx, by, w, _ = BODY.face(side)
        for y in (2, 4, 6):
            for x in range(1, w):
                L.put(bx + x, by + y, "tone", 1)


def hide_facets(L, s):
    for box in skin_boxes():
        for x, y, px, py in _cells(box):
            if box is HEAD and box.side_of(x) == "front" and 3 <= y <= 6:
                continue
            d = (x + y) % 5, (x - y) % 5
            if d[0] == 0:
                L.put(px, py, "tone", 5)
            elif d[1] == 0:
                L.put(px, py, "tone", 1)


def hide_suckers(L, s):
    for i, arm in enumerate(arms()):
        x0, y0, w, h = arm.face("left" if i == 0 else "right")
        for y in range(1, h, 2):
            for x in (1, 2):
                L.put(x0 + x, y0 + y, "tone", 5 if x == 1 else 4)
                L.put(x0 + x, y0 + y + (y + 1 < h), "tone", 1)


def hide_bristles(L, s):
    r = np.random.default_rng(s)
    for box in (BODY, *arms(), R_LEG, L_LEG):
        for x, y, px, py in _cells(box):
            if box.side_of(x) != "front" and (x * 2 + y * 3) % 7 == 0 and r.random() < 0.85:
                L.put(px, py, "tone", 1)


def hide_warts(L, s):
    r = np.random.default_rng(s)
    for box in skin_boxes():
        x0, y0, W, H = box.band()
        for _ in range(3):
            x, y = int(r.integers(W)), int(r.integers(0, H - 1))
            L.put(x0 + x, y0 + y, "tone", 5)
            L.put(x0 + x, y0 + y + 1, "tone", 1)
    _clear_eyes(L)


def hide_wisps(L, s):
    r = np.random.default_rng(s)
    for box in (*arms(), R_LEG, L_LEG, BODY):
        x0, y0, W, H = box.band()
        for x in range(0, W, 2):
            top = int(r.integers(H // 2, H - 1))
            for y in range(top, H):
                L.put(x0 + x, y0 + y, "tone", 5 if y > top + 1 else 4)


def hide_lichen(L, s):
    _blotch(L, s, 0.14, 5, boxes=(HEAD, BODY, *arms(), R_LEG, L_LEG), grain=2)
    _blotch(L, s + 40, 0.08, 1, grain=2)
    _clear_eyes(L)


# hide -> species that may have it (empty: any)
HIDES: dict[str, tuple[str, ...]] = {
    "freckles": (), "moles": (), "weathered": (), "patches": (), "veins": (), "stitches": (),
    "dapples": ("duskfolk", "marshling", "grimalkin", "aurochs", "mantlefolk", "scentfolk", "smokeborn", "sporeling"),
    "spots": ("grimalkin", "marshling", "mantlefolk", "coilkin", "tidekin", "deep_one", "scentfolk", "kobold"),
    "stripes": ("grimalkin", "scentfolk", "coilkin", "fellborn", "tidekin", "myrmid", "umvuthana", "kobold"),
    "mask": ("grimalkin", "scentfolk", "aerieborn", "duskfolk", "umvuthana", "illager", "possumkin", "ringtail"),
    "blaze": ("aurochs", "grimalkin", "scentfolk", "piglin", "aerieborn"),
    "belly": ("drakekin", "coilkin", "kobold", "marshling", "deep_one", "grimalkin", "scentfolk", "fenhulk", "tidekin", "floekin", "gnawling"),
    "scales": ("drakekin", "coilkin", "kobold", "deep_one", "tidekin", "fellborn"),
    "diamonds": ("coilkin", "drakekin", "kobold"),
    "plates": ("myrmid", "wrought", "drakekin", "graven", "cinderborn", "shellback", "crustfolk"),
    "rivets": ("wrought",), "filigree": ("wrought", "runehand", "shardborn"),
    "cracks": ("cinderborn", "graven", "torfolk", "wrought", "shardborn", "barrowkin"),
    "speckles": ("starborn", "endling", "duskfolk", "deep_one", "graven", "myrmid", "shardborn"),
    "constellation": ("starborn", "endling"),
    "bands": ("barrowkin", "myrmid", "gravewoken", "coilkin"),
    "runes": ("runehand", "fellborn", "starborn", "graven", "illager", "wrought"),
    "feathers": ("aerieborn",), "tufts": ("mosskin", "fenhulk", "torfolk", "graven", "capran", "ursan"),
    "gills": ("tidekin", "deep_one", "marshling", "mantlefolk"), "facets": ("shardborn",),
    "suckers": ("mantlefolk",), "bristles": ("piglin", "aurochs", "fenhulk", "scentfolk"),
    "warts": ("fenhulk", "marshling", "piglin", "illager"), "wisps": ("smokeborn", "endling", "cinderborn"),
    "lichen": ("mosskin", "torfolk", "graven", "barrowkin", "gravewoken"),
}


# ---------------------------------------------------------------- scars, in the skin's own colour

def scar_cheek(L): _f(L, [(6, 5, 5), (6, 6, 5), (5, 7, 5)])
def scar_brow(L): _f(L, [(5, 2, 5), (5, 3, 5), (6, 5, 5), (6, 6, 5)])
def scar_lip(L): _f(L, [(4, 5, 5), (4, 6, 5), (4, 7, 5)])
def scar_nose(L): _f(L, [(x, 5, 5) for x in (2, 3, 4, 5)])
def scar_chin(L): _f(L, [(2, 7, 5), (3, 7, 5)])
def scar_crossed(L): _f(L, [(5, 5, 5), (6, 6, 5), (7, 7, 5), (7, 5, 5), (5, 7, 5)])
def scar_claw(L): _f(L, [(c + d, 2 + r, 5) for c in (0, 2, 4) for d, r in ((0, 0), (1, 1), (1, 3), (2, 4), (2, 5)) if c + d < 8])
def scar_sewn(L): _f(L, [(x, 6, 0 if x % 2 else 5) for x in (1, 2, 5, 6)] + [(1, 5, 1), (6, 5, 1), (1, 7, 1), (6, 7, 1)])


def scar_burn(L):
    n = clumps(41, [1, 2, 4], [2, 3, 2], 1, shape=(8, 8))
    _f(L, [(x, y, int(n[y, x])) for y in range(8) for x in range(5, 8) if not (y == 4 and x < 7)])
    x0, y0, w, _ = HEAD.face("left")
    for y in range(1, 8):
        for x in range(4):
            L.put(x0 + x, y0 + y, "tone", int(n[y, x]))


def scar_throat(L):
    for x in range(1, 7):
        L.front(BODY, x, 0, "tone", 5 if x % 2 else 1)


def scar_chest(L):
    for i in range(6):
        L.front(BODY, 1 + i, 2 + i, "tone", 5)
        L.front(BODY, 1 + i, 3 + i, "tone", 2)


def scar_back(L):
    for k in (1, 4, 7):
        for x in range(1, 7):
            L.back(BODY, x, k + x // 3, "tone", 5 if x % 3 else 2)


def scar_arm(L):
    x0, y0, w, _ = arms()[1].face("front")
    for y in range(3, 9):
        L.put(x0 + (y % 2), y0 + y, "tone", 5)


SCARS = {k.removeprefix("scar_"): f for k, f in list(globals().items()) if k.startswith("scar_")}


# ---------------------------------------------------------------- make-up and paint, in an ink

def _i(L, cells): _f(L, [(x, y, 3) for x, y in cells], "ink")


def makeup_lips(L): _i(L, [(3, 6), (4, 6)])
def makeup_full_lips(L): _i(L, [(2, 6), (3, 6), (4, 6), (5, 6)])
def makeup_eye_shadow(L): _i(L, [(1, 3), (2, 3), (5, 3), (6, 3)])
def makeup_kohl(L): _i(L, [(0, 4), (7, 4), (1, 3), (6, 3)])
def makeup_smoky(L): _i(L, [(1, 3), (2, 3), (5, 3), (6, 3), (1, 5), (2, 5), (5, 5), (6, 5), (0, 4), (7, 4)])
def makeup_blush(L): _i(L, [(1, 5), (6, 5)])
def makeup_shadow_and_lips(L): makeup_eye_shadow(L); makeup_lips(L)
def makeup_tears(L): _i(L, [(1, 5), (1, 6), (6, 5), (6, 6)])


MAKEUP = {k.removeprefix("makeup_"): f for k, f in list(globals().items()) if k.startswith("makeup_")}


def paint_eye_band(L): _i(L, [(x, y) for y in (3, 4, 5) for x in range(8)]); _eyes_clear(L); _temples(L, (3, 4, 5))
def paint_brow_band(L): _i(L, [(x, 2) for x in range(8)]); _temples(L, (2,))
def paint_cheek_bars(L): _i(L, [(0, 5), (1, 5), (6, 5), (7, 5), (0, 7), (1, 7), (6, 7), (7, 7)])
def paint_chin_stripe(L): _i(L, [(3, 6), (4, 6), (3, 7), (4, 7), (3, 5), (4, 5)])
def paint_centre_line(L): _i(L, [(x, y) for y in range(8) for x in (3, 4)])
def paint_half_face(L): _i(L, [(x, y) for y in range(8) for x in range(4)]); _eyes_clear(L)
def paint_lower_face(L): _i(L, [(x, y) for y in (5, 6, 7) for x in range(8)]); _temples(L, (5, 6, 7))
def paint_dots(L): _i(L, [(1, 2), (3, 1), (4, 1), (6, 2), (0, 5), (7, 5), (1, 6), (6, 6)])
def paint_forehead_mark(L): _i(L, [(3, 1), (4, 1), (3, 2), (4, 2), (3, 0), (4, 3)])
def paint_thunderbolt(L): _i(L, [(5, 2), (6, 3), (5, 5), (6, 5), (5, 6), (6, 7)])
def paint_handprint(L): _i(L, [(2, 3), (3, 3), (4, 3), (5, 3), (1, 5), (2, 5), (3, 5), (4, 5), (5, 5), (2, 6), (3, 6), (4, 6), (6, 4 + 2), (6, 7)])
def paint_whorl(L): _i(L, [(5, 5), (6, 5), (7, 6), (7, 7), (6, 7), (5, 7), (5, 6)])


def paint_skull(L):
    _i(L, [(x, y) for y in range(8) for x in range(8)])
    for x, y in ((1, 4), (2, 4), (5, 4), (6, 4), (3, 5), (4, 5), (1, 6), (3, 6), (4, 6), (6, 6)):
        L.erase(HEAD.face("front")[0] + x, HEAD.face("front")[1] + y)


def _eyes_clear(L): _clear_eyes(L)


def _temples(L: Layer, rows):
    for side in ("right", "left"):
        x0, y0, w, _ = HEAD.face(side)
        for f in range(4):
            for y in rows:
                L.put(x0 + (w - 1 - f if side == "right" else f), y0 + y, "ink", 3)


PAINTS = {k.removeprefix("paint_"): f for k, f in list(globals().items()) if k.startswith("paint_")}


def _ring(L: Layer, box: Box, rows, dashed: bool = False):
    x0, y0, W, _ = box.band()
    for y in rows:
        for x in range(W):
            if not dashed or (x + y) % 3:
                L.put(x0 + x, y0 + y, "ink", 3)


def tattoo_arm_bands(L): [_ring(L, a, (3, 5)) for a in arms()]
def tattoo_wrist_bands(L): [_ring(L, a, (9, 10)) for a in arms()]
def tattoo_leg_bands(L): [_ring(L, g, (4, 6, 8)) for g in LEGS]


def tattoo_sleeve(L):
    x0, y0, W, _ = arms()[0].band()
    for y in range(1, 10):
        for x in range(W):
            if (x + y * 2) % 5 < 2 or (x - y) % 7 == 0:
                L.put(x0 + x, y0 + y, "ink", 3)


def tattoo_both_sleeves(L):
    tattoo_sleeve(L)
    x0, y0, W, _ = arms()[1].band()
    for y in range(1, 10):
        for x in range(W):
            if (x - y * 2) % 5 < 2 or (x + y) % 7 == 0:
                L.put(x0 + x, y0 + y, "ink", 3)


def tattoo_chest_sun(L):
    fx, fy, _, _ = BODY.face("front")
    for x, y in ((3, 3), (4, 3), (3, 4), (4, 4), (3, 1), (4, 6), (1, 3), (6, 4), (2, 2), (5, 5), (5, 2), (2, 5)):
        L.put(fx + x, fy + y, "ink", 3)


def tattoo_back_wings(L):
    fx, fy, _, _ = BODY.face("back")
    for x, y in ((3, 2), (4, 2), (2, 1), (5, 1), (1, 1), (6, 1), (0, 2), (7, 2), (1, 3), (6, 3), (2, 4), (5, 4), (0, 4),
                 (7, 4), (1, 5), (6, 5), (0, 6), (7, 6), (2, 6), (5, 6)):
        L.put(fx + x, fy + y, "ink", 3)


def tattoo_serpent(L):
    fx, fy, _, _ = BODY.face("back")
    for y, x in enumerate((4, 5, 5, 4, 3, 2, 2, 3, 4, 5, 4, 3)):
        L.put(fx + x, fy + y, "ink", 3)
        L.put(fx + x - 1, fy + y, "ink", 2)


def tattoo_ribs(L):
    for y in (4, 6, 8, 10):
        for x in (0, 1, 2, 5, 6, 7):
            L.front(BODY, x, y, "ink", 3)


def tattoo_knotwork(L):
    for box in (BODY, *arms()):
        x0, y0, W, _ = box.band()
        for x in range(W):
            for k in (0, 1):
                L.put(x0 + x, y0 + 1 + (x + k * 2) % 4, "ink", 3)


def tattoo_glyphs(L):
    for i, arm in enumerate(arms()):
        fx, fy, _, _ = arm.face("right" if i == 0 else "left")
        for k in range(3):
            _glyph(L, fx, fy + k * 4, k + i, "ink", 3)


def tattoo_warrior(L):
    tattoo_arm_bands(L)
    tattoo_leg_bands(L)
    for i in range(5):
        L.front(BODY, i, 2 + i, "ink", 3)
        L.front(BODY, 7 - i, 2 + i, "ink", 3)


TATTOOS = {k.removeprefix("tattoo_"): f for k, f in list(globals().items()) if k.startswith("tattoo_")}


# ---------------------------------------------------------------- eyes painted over a body

def iris(columns=(2, 5), L: Layer | None = None) -> Layer:
    L = L or Layer()
    for x in columns:
        L.front(HEAD, x, 4, "white", 0)
    return L


def fangs() -> Layer:
    """A vampire's fangs (#3059): one point under each end of the mouth, white for the client to tint. Drawn over a
    body by Exile Core's VampireLook (players) and Commons' FolkRenderer (an afflicted Wearer), never chosen as a part."""
    L = Layer()
    for x in (2, 5):
        L.front(HEAD, x, 7, "white", 0)
    return L
