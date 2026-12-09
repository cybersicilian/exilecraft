"""How each of the clothes is drawn: painted on the player layout in 'cloth' (grey, tinted in game) and trims, with boxes
for what stands clear of the body (brims, collars, cuffs, skirts' hems, pouches). A head garment paints the head's boxes
and one below the neck the rest, so its own boxes use the other part of its texture (shapes.FREE).

Below the neck the painted base is a shell 0.36 to 0.5 px off the body and on it 0.78 (preview.INFLATE), and the overlay a
layer 0.55 px thick over that, so a box over the overlay grows by about 1.
"""
from __future__ import annotations

from garments import apron, belt, boots, coat, hat, quilt, scarf, shirt, strap, stripes, trousers, vest
from hair_art import _tuft
from shapes import HEADS, LEG_BONES, ARMS, BODIES, Cube, Shape, arm_at, drape
from skin_kit import BODY, HAT, JACKET, LEGS, PANTS, R_LEG, Box, Layer, arms, clumps, sleeves

SOFT = {"shades": (2, 2, 3), "weights": (3, 3, 1)}
METAL = {"shades": (2, 3, 4), "weights": (1, 2, 1)}

# ---------------------------------------------------------------- helpers


def crown_of(L: Layer, mat: str, seed: int, rows: int, band: str | None = None):
    L.wrap(HAT, mat, seed, rows=range(rows), bottom=False)
    drape(L, seed, (HAT,), (mat,))
    L.row(HAT, rows - 1, band or mat, 2 if band else 1)


def waistband(L: Layer, mat: str, seed: int):
    L.wrap(BODY, mat, seed + 90, rows=range(10, 12), top=False, bottom=False)


def hanging(L: Layer, mat: str, seed: int, rows: int, trim: str | None = None, front=True):
    """Cloth hanging over the legs, on their overlay."""
    for i, p in enumerate(PANTS):
        cols = [c for c in range(p.around) if front or p.side_of(c) != "front"]
        L.wrap(p, mat, seed + 60 + i, rows=range(rows), cols=cols, bottom=False)
        if trim:
            L.row(p, rows - 1, trim, 3, cols=cols)


def fur(L: Layer, box: Box, seed: int, rows, mat: str = "white"):
    x0, y0, W, _ = box.band()
    n = clumps(seed, [2, 3, 4, 5], [2, 3, 3, 1], 0, shape=(12, W))
    for y in rows:
        for x in range(W):
            L.put(x0 + x, y0 + y, mat, int(n[y, x]) - (y == rows[-1] and x % 2))


def shaggy(L: Layer, box: Box):
    """Fur: tufts of light and dark, its lower edge ragged."""
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(W):
            L.put(x0 + x, y0 + y, L.mat[y0 + y, x0 + x], (2, 4, 3, 5, 3)[(x * 2 + y * 3) % 5])
    _tuft(L, box, 1)


def plain(mat: str, shade: int):
    """Everything on a box in one shade, with a darker foot."""
    def go(L: Layer, box: Box):
        x0, y0, W, H = box.band()
        for y in range(H):
            for x in range(W):
                L.put(x0 + x, y0 + y, mat, shade - (y == H - 1 and H > 1))
    return go


def ring(S: Shape, y, h, g, mat="cloth", seed=1, **kw) -> Cube:
    return S.cube("body", (-4, y, -2), (8, h, 4), mat, seed, grow=(g, 0.05, g), **{**SOFT, **kw})


def cuffs(S: Shape, y, h, g, mat="cloth", seed=1, **kw) -> Cube:
    at, w = arm_at(y)
    return S.pair(ARMS, at, (w, h, 4), mat=mat, seed=seed, grow=(g, 0.05, g), **{**SOFT, **kw})


def shins(S: Shape, y, h, g, mat="cloth", seed=1, **kw) -> Cube:
    return S.pair(LEG_BONES, (-2, y, -2), (4, h, 4), mat=mat, seed=seed, grow=(g, 0.05, g), **{**SOFT, **kw})


def flare(S: Shape, y: int, tiers: int, seed: int, h: int = 3, g: float = 0.95, mat="cloth", trim: str | None = None, **kw):
    """A skirt's lower half, each tier standing further out than the one above."""
    for i in range(tiers):
        last = i == tiers - 1
        shins(S, y + i * h, h, g + i * 0.3, mat, seed + i, paint=_hem(trim) if last else None, **kw)


def _hem(trim: str | None):
    def go(L: Layer, box: Box):
        x0, y0, W, H = box.band()
        for x in range(W):
            L.put(x0 + x, y0 + H - 1, trim or "cloth", 3 if trim else 1)
        bx, by, w, d = box.bottom()
        for x in range(w):
            for y in range(d):
                L.put(bx + x, by + y, trim or "cloth", 0)
    return go


def buckle(S: Shape, at, size=(2, 2, 1), bone="body", mat="brass", seed=1, **kw):
    return S.cube(bone, at, size, mat, seed, **{**METAL, **kw})


def toes(S: Shape, mat: str, seed: int, depth=2, g=0.4, y=10, h=2, **kw):
    return S.pair(LEG_BONES, (-2, y, -2 - depth), (4, h, depth), mat=mat, seed=seed, grow=(g - 0.05, g * 0.5, g), **{**SOFT, **kw})


def soles(S: Shape, mat: str, seed: int, g=0.6, depth=5, z=-3):
    return S.pair(LEG_BONES, (-2, 11.4, z), (4, 1, depth), mat=mat, seed=seed, grow=(g, -0.1, g), shades=(1, 2), weights=(1, 1), lit=False)


# ---------------------------------------------------------------- head

def brim(S: Shape, y, size: int, mat: str, seed: int, keep=None, edge: str | None = None, **kw):
    """A flat brim, cut to shape: `keep(x, y)` over its cells, the front at the bottom."""
    def cut(L: Layer, box: Box):
        (tx, ty, w, d), (bx, by, _, _) = box.top(), box.bottom()
        for j in range(d):
            for i in range(w):
                rim = i in (0, w - 1) or j in (0, d - 1) or keep and not all(keep(i + a, j + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                if keep and not keep(i, j):
                    L.erase(tx + i, ty + j)
                    L.erase(bx + i, by + j)
                elif rim:
                    L.put(tx + i, ty + j, edge or mat, 4 if not edge else 3)
        if keep:
            x0, y0, W, H = box.band()
            for i in range(W):
                for j in range(H):
                    L.erase(x0 + i, y0 + j)
    return S.cube("head", (-size / 2, y, -size / 2), (size, 1, size), mat, seed, paint=cut, **{**SOFT, **kw})


def cap(L, S, s):
    crown_of(L, "cloth", s, 3)
    S.cube("head", (-4, -9.4, -3.6), (8, 2, 8), "cloth", s, grow=(0.7, 0, 0.5), pivot=(0, -8, 4), turn=(4, 0, 0), **SOFT)
    S.cube("head", (-3.5, -5.9, -7.6), (7, 1, 4), "cloth", s + 1, grow=(0.2, -0.2, 0), pivot=(0, -5.5, -4.5), turn=(10, 0, 0),
           shades=(1, 2), weights=(1, 2))
    S.cube("head", (-0.5, -10, -0.2), (1, 1, 1), "cloth", s + 2, shades=(4,), weights=(1,))


def wide_brim(L, S, s):
    crown_of(L, "cloth", s, 3, band="second")
    S.cube("head", (-4, -10.6, -4), (8, 3, 8), "cloth", s, grow=(0.3, 0, 0.3), **SOFT, paint=lambda l, b: _dent(l, b))
    brim(S, -6.2, 14, "cloth", s + 1, lambda x, y: 0 <= x < 14 and 0 <= y < 14 and x + y >= 2 and (13 - x) + y >= 2
         and x + (13 - y) >= 2 and (13 - x) + (13 - y) >= 2)
    S.cube("head", (4.4, -10.4, -0.5), (1, 5, 2), "cream", s + 2, pivot=(4.4, -6, 0), turn=(-24, 0, 10), shades=(2, 3, 4), weights=(1, 2, 1))


def _dent(L: Layer, box: Box):
    x0, y0, w, d = box.top()
    for y in range(1, d - 1):
        for x in (3, 4):
            L.put(x0 + x, y0 + y, "cloth", 1)


def tricorn(L, S, s):
    crown_of(L, "cloth", s, 3)
    inside = lambda x, y: 0 <= x < 14 and 0 <= y < 14 and abs(x - 6.5) <= 1 + (13 - y) * 0.5  # noqa: E731
    brim(S, -6.9, 14, "cloth", s + 1, inside)
    S.cube("head", (-3.5, -9.6, -3), (7, 3, 7), "cloth", s, grow=(0.4, 0, 0.4), **SOFT)
    S.cube("head", (-7, -9.8, 6), (14, 4, 1), "cloth", s + 2, grow=(0, 0, -0.2), pivot=(0, -6, 6.5), turn=(10, 0, 0), **SOFT, paint=_piped)
    S.pair(HEADS, (-4.9, -9.8, -7), (1, 4, 14), mat="cloth", seed=s + 3, grow=(-0.2, 0, 0.2), pivot=(-4.4, -6, 0), turn=(0, -26, 0),
           **SOFT, paint=_piped)


def _piped(L: Layer, box: Box):
    """A braid along the top edge."""
    x0, y0, W, _ = box.band()
    for x in range(W):
        L.put(x0 + x, y0, "brass", 3 if x % 3 else 5)
    tx, ty, w, d = box.top()
    for x in range(w):
        for y in range(d):
            L.put(tx + x, ty + y, "brass", 3)


def tall_hat(L, S, s):
    crown_of(L, "cloth", s, 3)
    S.cube("head", (-4, -14, -4), (8, 7, 8), "cloth", s, grow=(0.2, 0, 0.2), **SOFT, paint=_hatband)
    brim(S, -7.2, 12, "cloth", s + 1)


def _hatband(L: Layer, box: Box):
    x0, y0, W, H = box.band()
    for x in range(W):
        for y in (H - 3, H - 2):
            L.put(x0 + x, y0 + y, "second", 2 + (y == H - 3))
        L.shift(x0 + x, y0, 1)
    fx, fy, _, _ = box.face("left")
    L.put(fx + 1, fy + H - 3, "brass", 4)
    L.put(fx + 1, fy + H - 2, "brass", 3)


def beret(L, S, s):
    L.wrap(HAT, "cloth", s, rows=range(2), bottom=False)
    L.row(HAT, 1, "cloth", 0)
    S.cube("head", (-4.4, -9.8, -4.6), (10, 2, 10), "cloth", s, pivot=(0, -8, 0), turn=(0, 0, 8), **SOFT)
    S.cube("head", (0, -10.8, 0), (1, 1, 1), "cloth", s + 1, pivot=(0, -8, 0), turn=(0, 0, 8))


def kerchief(L, S, s):
    hat(L, "kerchief", "cloth", s)
    drape(L, s, (HAT,))
    for x in range(0, HAT.around, 3):
        L.put(HAT.u + x, HAT.v + 8, "cream", 4)
        L.put(HAT.u + (x + 1) % HAT.around, HAT.v + 9, "cream", 3)
    S.cube("head", (-1, -5.8, 4.2), (2, 2, 1), "cloth", s + 1, **SOFT)
    S.pair(HEADS, (-1.6, -4.4, 4.5), (2, 4, 1), mat="cloth", seed=s + 2, grow=(0, 0, -0.3), pivot=(0, -4.6, 5), turn=(12, 0, 18), sway=5, **SOFT,
           paint=lambda l, b: _tuft(l, b, 1))


def headscarf(L, S, s):
    hat(L, "hood", "cloth", s)
    drape(L, s, (HAT,))
    for x in range(8):
        L.front(HAT, x, 0, "cloth", 3)
        L.front(HAT, x, 1, "cloth", 4)
    S.cube("head", (-4, -1, 2), (8, 3, 3), "cloth", s + 1, grow=(0.5, 0, 0.2), pivot=(0, -1, 4), turn=(10, 0, 0), sway=1.5, **SOFT, paint=_hem(None))
    S.cube("head", (-1, 0, -4.8), (2, 1, 1), "cloth", s + 2, shades=(3,), weights=(1,))
    S.pair(HEADS, (-1.4, 0.8, -4.8), (1, 3, 1), mat="cloth", seed=s + 3, grow=(0, 0, -0.2), pivot=(0, 0.6, -4.4), turn=(0, 0, 14), sway=3, **SOFT)


def hood(L, S, s):
    hat(L, "hood", "cloth", s)
    drape(L, s, (HAT,))
    S.cube("head", (-2.5, -7.4, 4.4), (5, 4, 3), "cloth", s + 1, pivot=(0, -7, 4), turn=(-28, 0, 0), **SOFT)
    S.cube("body", (-4, -0.4, -2), (8, 2, 4), "cloth", s + 2, grow=(0.9, 0.1, 0.9), **SOFT)
    S.cube("head", (-4, -9, -4.9), (8, 1, 2), "cloth", s + 3, grow=(0.6, 0, 0), shades=(3, 4), weights=(2, 1))


def skullcap(L, S, s):
    hat(L, "skullcap", "cloth", s)
    L.row(HAT, 1, "brass", 3)
    S.cube("head", (-3, -9.4, -3), (6, 1, 6), "cloth", s, grow=(0.2, 0, 0.2), **SOFT)
    S.cube("head", (-0.5, -10.2, -0.5), (1, 1, 1), "brass", s + 1, **METAL)
    S.cube("head", (4.3, -9, -0.5), (1, 4, 1), "brass", s + 2, pivot=(4.6, -9, 0), turn=(0, 0, -6), sway=6, **METAL)


def wool_hat(L, S, s):
    L.wrap(HAT, "cloth", s, rows=range(4), bottom=False)
    x0, y0, W, _ = HAT.band()
    for x in range(W):
        for y in range(4):
            L.put(x0 + x, y0 + y, "cloth", (3 if x % 2 else 1) + (y % 2 and x % 4 == 1))
    S.cube("head", (-4, -6.4, -4), (8, 2, 8), "cloth", s + 1, grow=(0.9, 0, 0.9), paint=_ribbed)
    S.cube("head", (-3, -10, -3), (6, 2, 6), "cloth", s + 2, grow=(0.4, 0, 0.4), paint=_ribbed)
    S.cube("head", (-1.5, -12.6, -1.5), (3, 3, 3), "white", s + 3, shades=(2, 3, 4, 5), weights=(1, 2, 2, 1), lit=False)


def _ribbed(L: Layer, box: Box):
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(W):
            L.put(x0 + x, y0 + y, "cloth", 4 if x % 2 else 2)


def headband(L, S, s):
    L.row(HAT, 2, "cloth", 2)
    L.row(HAT, 1, "cloth", 3)
    S.cube("head", (-1, -7, 4.2), (2, 2, 1), "cloth", s, **SOFT)
    S.cube("head", (-1, -5.6, 4.6), (1, 7, 1), "cloth", s + 1, grow=(0, 0, -0.3), pivot=(0, -6, 5), turn=(14, 0, 12), sway=6, **SOFT)
    S.cube("head", (0, -5.6, 4.6), (1, 5, 1), "cloth", s + 2, grow=(0, 0, -0.3), pivot=(0, -6, 5), turn=(10, 0, -16), sway=6, **SOFT)


def circlet(L, S, s):
    L.row(HAT, 2, "brass", 3)
    x0, y0, W, _ = HAT.band()
    for x in range(0, W, 3):
        L.put(x0 + x, y0 + 2, "brass", 5)
    S.cube("head", (-1, -8.2, -5.4), (2, 3, 1), "brass", s, **METAL, paint=_gem)
    S.pair(HEADS, (-3.6, -7.4, -5.2), (1, 2, 1), mat="brass", seed=s + 1, **METAL)


def _gem(L: Layer, box: Box):
    fx, fy, w, h = box.face("front")
    for x, y, sh in ((0, 1, 5), (1, 1, 4), (0, 2, 3), (1, 2, 2)):
        L.put(fx + x, fy + y, "glass", sh)


def head_strap(S: Shape, row: int, mat: str, seed: int, front=False, temples=False, rows=1, **kw):
    """A strap `rows` tall round the head from its `row` (0 the crown's, 7 the chin's), as thin boxes just over the skin's overlay:
    the sides and the back (and the front, `front`), or only the temples (`temples`, a pair of spectacles' arms). It hugs
    any head, bald, narrow or wide, where a row painted on a face piece's shell (WornMesh.Fit.FACE) stands clear of it to
    pass over a hat; like any box it is cut round ears and horns."""
    y, look = -8 + row, kw or {"shades": (1, 2), "weights": (1, 2)}
    across, along = (-0.2, -0.25, -0.35), (-0.35, -0.25, -0.2)   # 0.3 thick and 0.5 tall, 4.75 to 5.05 out
    side = S.cube("head", (-5.4, y, -5), (1, rows, 6 if temples else 10), mat, seed, grow=along, **look)
    S.cube("head", (4.4, y, -5), (1, rows, 6 if temples else 10), mat, seed, like=side, grow=along)
    if temples:
        return
    back = S.cube("head", (-5, y, 4.4), (10, rows, 1), mat, seed + 1, grow=across, **look)
    if front:
        S.cube("head", (-5, y, -5.4), (10, rows, 1), mat, seed + 1, like=back, grow=across)


def spectacles_(L, S, s):
    head_strap(S, 3, "brass", s + 1, temples=True, **METAL)
    S.pair(HEADS, (-4, -5, -5.5), (4, 3, 1), mat="brass", seed=s, grow=(-0.1, 0, -0.2), **METAL, paint=_rim)


def _rim(L: Layer, box: Box):
    for side in ("front", "back"):
        x0, y0, w, h = box.face(side)
        for x in range(1, w - 1):
            for y in range(1, h - 1):
                L.erase(x0 + x, y0 + y)


def eyepatch(L, S, s):
    head_strap(S, 3, "soot", s + 1, front=True)
    S.cube("head", (1, -5.2, -5.1), (2, 3, 1), "soot", s, grow=(0.3, 0, -0.1), shades=(1, 2), weights=(1, 2))


def face_scarf(L, S, s):
    L.wrap(HAT, "cloth", s, rows=range(5, 8), top=False, bottom=False)
    drape(L, s, (HAT,))
    L.row(HAT, 5, "cloth", 4)
    S.cube("head", (-4, -0.8, -4), (8, 2, 8), "cloth", s + 1, grow=(0.8, 0, 0.8), **SOFT)
    S.cube("head", (-3, -3, -5.6), (6, 3, 1), "cloth", s + 2, pivot=(0, -3, -5), turn=(-8, 0, 0), **SOFT)
    S.cube("head", (1.5, 0.8, 4.4), (2, 5, 1), "cloth", s + 3, pivot=(2, 0.8, 5), turn=(12, 0, -8), sway=5, **SOFT, paint=lambda l, b: _tuft(l, b, 1))


# ---------------------------------------------------------------- chest

def _torso(L: Layer, s: int):
    drape(L, s, (BODY, JACKET, *arms(), *sleeves()))


def collar(S: Shape, s: int, h=1, g=0.75, mat="cloth", **kw):
    """A collar standing round the neck, open in front."""
    def opened(L: Layer, box: Box):
        x0, y0, w, hh = box.face("front")
        for y in range(hh):
            for x in (3, 4):
                L.erase(x0 + x, y0 + y)
        for face in (box.top(), box.bottom()):
            for x in range(face[2]):
                for y in range(face[3]):
                    L.erase(face[0] + x, face[1] + y)
    return S.cube("body", (-4, 0.2 - h, -2), (8, h, 4), mat, s, grow=(g, 0.2, g), paint=opened, **{**SOFT, "shades": (3, 3, 4), **kw})


def lapels(S: Shape, s: int, mat="cloth", length=5):
    S.pair(BODIES, (-3, 0, -3.5), (2, length, 1), mat=mat, seed=s, grow=(0, 0, -0.2), pivot=(-1.5, 0, -3), turn=(0, 0, 8), shades=(3, 4), weights=(2, 1),
           paint=lambda l, b: _tuft(l, b, 2))


def shirt_(L, S, s):
    shirt(L, "cloth", s, collar="open", buttons="dark_leather")
    _torso(L, s)
    for y in (3, 5, 7):
        L.front(BODY, 4, y, "dark_leather", 1)
    S.pair(BODIES, (-3.4, -0.3, -2.9), (2, 2, 1), mat="cloth", seed=s + 1, pivot=(-2, 0, -2.5), turn=(0, 0, 14), shades=(3, 4), weights=(1, 1))
    cuffs(S, 8.2, 1, 0.7, seed=s + 2, shades=(3, 4))


def smock(L, S, s):
    shirt(L, "cloth", s, sleeves="rolled", collar="v")
    _torso(L, s)
    hanging(L, "cloth", s, 4)
    drape(L, s + 1, PANTS)
    flare(S, 3, 1, s + 3, h=3)
    cuffs(S, 3, 2, 0.85, seed=s + 2, shades=(3, 4))
    collar(S, s + 5)
    for x in range(1, 7):
        L.front(BODY, x, 3, "cloth", 4 if x % 2 else 1)


def tunic(L, S, s):
    shirt(L, "cloth", s, collar="round")
    _torso(L, s)
    hanging(L, "cloth", s, 3)
    flare(S, 2, 1, s + 3, h=3, trim="cream")
    ring(S, 8.4, 1, 0.75, "leather", s + 1)
    buckle(S, (-1, 8.1, -3.5), (2, 2, 1))
    cuffs(S, 8, 1, 0.65, "cream", s + 2)
    for x in range(8):
        L.front(BODY, x, 0, "cream", 3)


def blouse(L, S, s):
    shirt(L, "cloth", s, collar="v")
    _torso(L, s)
    cuffs(S, -2, 4, 0.95, seed=s + 1)
    cuffs(S, 1, 1, 0.7, seed=s + 4, shades=(1, 2))
    cuffs(S, 8.6, 1, 1.0, "cream", s + 2, shades=(3, 4))
    ring(S, 10, 1, 0.75, seed=s + 5, shades=(1, 2))
    S.pair(BODIES, (-3.6, 0, -3), (3, 2, 1), mat="cream", seed=s + 3, grow=(0, 0, -0.1), pivot=(0, 0, -2.5), turn=(0, 0, 10), shades=(3, 4), weights=(1, 1),
           paint=lambda l, b: _tuft(l, b, 1))


def jerkin(L, S, s):
    vest(L, "cloth", s, to=10, closed=False)
    _torso(L, s)
    for y in (1, 3, 5):
        L.front(JACKET, 3, y, "rope", 3)
        L.front(JACKET, 4, y, "rope", 2)
    cuffs(S, -2.3, 2, 0.9, seed=s + 1)
    ring(S, 8.6, 1, 1.15, "dark_leather", s + 2)
    buckle(S, (-1, 8.2, -3.9))
    collar(S, s + 3, g=1.1)


def waistcoat(L, S, s):
    vest(L, "cloth", s, to=9, closed=True)
    for y in (0, 1):
        for x in (3, 4):
            L.erase(JACKET.face("front")[0] + x, JACKET.face("front")[1] + y)
    _torso(L, s)
    for y in (3, 5, 7):
        L.front(JACKET, 4, y, "brass", 4)
    lapels(S, s + 1, length=4)
    for x, y in ((-3, 7.4), (-2.2, 7.9), (-1.2, 8.1), (-0.2, 7.9)):  # a watch chain
        S.cube("body", (x, y, -3.4), (1, 1, 1), "brass", s + 2, grow=(-0.2, -0.3, -0.3), **METAL, like=S.cubes[-1] if x > -3 else None)


def doublet(L, S, s):
    shirt(L, "cloth", s, collar="round")
    _torso(L, s)
    for b in (BODY, *arms()):
        quilt(L, b)
    for y in range(1, 11, 2):
        L.front(BODY, 4, y, "brass", 4)
    cuffs(S, -2, 4, 1.0, seed=s + 1, paint=_slashed)
    collar(S, s + 2, h=2, g=0.6)
    flare(S, 0, 1, s + 3, h=3, g=0.8, trim="brass")
    ring(S, 9.6, 1, 0.75, "dark_leather", s + 4)
    cuffs(S, 8.4, 1, 0.7, "cream", s + 5, shades=(3, 4))


def _slashed(L: Layer, box: Box):
    """Slits in a puffed sleeve showing the lining."""
    x0, y0, W, H = box.band()
    for x in range(0, W, 2):
        for y in range(1, H - 1):
            L.put(x0 + x, y0 + y, "cream", 4 - (y == H - 2))


def jacket(L, S, s):
    coat(L, "cloth", s, skirts=0)
    _torso(L, s)
    for y in (3, 6, 9):
        L.front(JACKET, 5, y, "brass", 4)
    lapels(S, s + 1)
    collar(S, s + 2, h=1, g=1.1)
    cuffs(S, 7.4, 2, 1.15, seed=s + 3, shades=(1, 2))
    S.pair(BODIES, (-3.8, 8, -3.6), (3, 2, 1), mat="cloth", seed=s + 4, grow=(0, 0, -0.2), shades=(1, 2), weights=(1, 2))


def long_coat(L, S, s):
    coat(L, "cloth", s, skirts=7)
    _torso(L, s)
    drape(L, s + 1, PANTS)
    for y in (2, 5, 8):
        L.front(JACKET, 2, y, "brass", 4)
        L.front(JACKET, 5, y, "brass", 3)
    lapels(S, s + 1)
    collar(S, s + 2, h=2, g=1.1)
    cuffs(S, 6.6, 3, 1.15, seed=s + 3, paint=_piped)
    flare(S, 5, 1, s + 5, h=4, g=1.0)
    ring(S, 9.6, 1, 1.1, "dark_leather", s + 4)


def robe(L, S, s):
    shirt(L, "cloth", s, collar="v")
    _torso(L, s)
    hanging(L, "cloth", s, 10)
    drape(L, s + 1, PANTS)
    cuffs(S, 5, 4, 1.1, seed=s + 2, paint=_hem(None))
    flare(S, 7, 1, s + 4, h=4, g=1.05)
    ring(S, 8.4, 1, 0.75, "rope", s + 3, shades=(2, 3))
    S.cube("body", (1, 9, -3.2), (1, 7, 1), "rope", s + 5, pivot=(1.5, 9, -2.8), turn=(-4, 0, -4), sway=4, shades=(2, 3), weights=(1, 1))


def apron_(L, S, s):
    apron(L, "cloth", s, to=6)
    _torso(L, s)
    S.cube("body", (-2, 8, -3.6), (4, 3, 1), "cloth", s + 1, grow=(0, 0, -0.2), shades=(1, 2), weights=(1, 2), paint=_hemmed_top)
    S.pair(BODIES, (-3, 6.4, 2.6), (3, 2, 1), mat="cloth", seed=s + 2, pivot=(0, 7, 3), turn=(0, 0, 16), **SOFT)
    S.pair(BODIES, (-1.4, 8, 2.6), (1, 5, 1), mat="cloth", seed=s + 3, grow=(0, 0, -0.3), pivot=(0, 8, 3), turn=(8, 0, 10), sway=4, **SOFT)


def _hemmed_top(L: Layer, box: Box):
    x0, y0, W, _ = box.band()
    for x in range(W):
        L.put(x0 + x, y0, "cloth", 4)


def poncho(L, S, s):
    L.wrap(JACKET, "cloth", s, rows=range(10), bottom=False)
    for i, a in enumerate(sleeves()):
        L.wrap(a, "cloth", s + 20 + i, rows=range(7), bottom=False)
    _torso(L, s)
    for a in sleeves():
        stripes(L, a, "cream", 3, every=4, rows=range(2, 7))
        L.row(a, 5, "ochre", 3)
    for y, m in ((2, "cream"), (4, "ochre"), (6, "cream")):
        L.row(JACKET, y, m, 3)
    ring(S, 8.4, 4, 1.35, seed=s + 1, paint=_fringed)
    cuffs(S, 4.2, 3, 1.3, seed=s + 2, paint=_fringed)
    ring(S, -0.6, 1, 0.9, "ochre", s + 3, shades=(2, 3))


def _fringed(L: Layer, box: Box):
    """A band and a fringe at a cloth's edge."""
    x0, y0, W, H = box.band()
    for x in range(W):
        L.put(x0 + x, y0, "cream", 3)
        L.put(x0 + x, y0 + H - 1, "cream", 3 if x % 2 else 4)
        if x % 2:
            L.erase(x0 + x, y0 + H - 1)
    for rect in (box.top(), box.bottom()):
        for x in range(rect[2]):
            for y in range(rect[3]):
                L.erase(rect[0] + x, rect[1] + y)


def shawl(L, S, s):
    L.wrap(JACKET, "cloth", s, rows=range(5), bottom=False)
    for i, a in enumerate(sleeves()):
        L.wrap(a, "cloth", s + 20 + i, rows=range(4), bottom=False)
    _torso(L, s)
    for y in range(3):
        for x in (3, 4):
            L.erase(JACKET.face("front")[0] + x, JACKET.face("front")[1] + y)
    ring(S, 4, 3, 1.1, seed=s + 1, paint=_fringed)
    cuffs(S, 1.2, 2, 1.15, seed=s + 2, paint=_fringed)
    S.cube("body", (-1, 2.2, -3.9), (2, 2, 1), "cloth", s + 3, shades=(3, 4), weights=(1, 1))
    S.pair(BODIES, (-1.4, 4, -3.7), (2, 5, 1), mat="cloth", seed=s + 4, grow=(0, 0, -0.2), pivot=(0, 4, -3.2), turn=(0, 0, 12), sway=2, **SOFT,
           paint=lambda l, b: _tuft(l, b, 0))


def scarf_(L, S, s):
    scarf(L, "cloth", s, tail=0)
    S.cube("body", (-4, -0.9, -2.5), (8, 2, 5), "cloth", s + 1, grow=(0.5, 0.1, 0.6), paint=_ribbed)
    S.cube("body", (-3, 0.8, -3.7), (2, 8, 1), "cloth", s + 2, pivot=(-2, 1, -3.2), turn=(-3, 0, 4), sway=3, paint=_tasselled)
    S.cube("body", (1, 0.8, 3), (2, 6, 1), "cloth", s + 3, pivot=(2, 1, 3.5), turn=(5, 0, -5), sway=4, paint=_tasselled)


def _tasselled(L: Layer, box: Box):
    _ribbed(L, box)
    x0, y0, W, H = box.band()
    for x in range(W):
        for y in (H - 4, H - 2):
            L.put(x0 + x, y0 + y, "cream", 3)
    _tuft(L, box, 1)


def bandolier(L, S, s):
    strap(L, "leather")
    L.row(BODY, 9, "dark_leather", 2)
    first = None
    for i, y in enumerate((1.4, 3.6, 5.8)):
        first = S.cube("body", (-3.4 + i * 1.7, y, -3.8), (2, 2, 1), "dark_leather", s, like=first, shades=(2, 3), weights=(1, 1),
                       paint=None if first else _flap)
    ring(S, 9.4, 1, 0.75, "dark_leather", s + 1)
    buckle(S, (-1, 9, -3.4))
    S.cube("body", (4, 8.6, -1.5), (1, 3, 3), "leather", s + 2, grow=(0.2, 0, 0), shades=(2, 3), weights=(1, 1), paint=_flap)


def _flap(L: Layer, box: Box):
    x0, y0, W, _ = box.band()
    for x in range(W):
        L.put(x0 + x, y0, "leather", 4)
    fx, fy, w, _ = box.face("front")
    L.put(fx + w // 2, fy + 1, "brass", 4)


def tabard(L, S, s):
    for side in ("front", "back"):
        x0, y0, w, h = JACKET.face(side)
        for y in range(h):
            for x in range(1, 7):
                L.put(x0 + x, y0 + y, "ochre" if x in (1, 6) else "cloth", 3 if x in (1, 6) else 2)
    drape(L, s, (JACKET,))
    for x, y in ((3, 3), (4, 3), (2, 4), (5, 4), (3, 5), (4, 5), (3, 4), (4, 4)):
        L.front(JACKET, x, y, "ochre", 4 if y != 5 else 3)
    for z, back in ((-3.4, 1), (2.4, -1)):
        S.cube("body", (-3, 11, z), (6, 7, 1), "cloth", s + 1 + back, grow=(0, 0, -0.25), pivot=(0, 11, z + 0.5), turn=(-4 * back, 0, 0), sway=2,
               paint=_bordered, **SOFT)
    S.pair(ARMS, (arm_at(0)[0][0], -2.3, -2), (arm_at(0)[1], 2, 4), mat="cloth", seed=s + 4, grow=(0.8, 0.05, 0.8), **SOFT, paint=_hem("ochre"))
    ring(S, 9, 1, 1.15, "leather", s + 5)
    buckle(S, (-1, 8.7, -3.9))


def _bordered(L: Layer, box: Box):
    for side in ("front", "back"):
        x0, y0, w, h = box.face(side)
        for y in range(h):
            for x in (0, w - 1):
                L.put(x0 + x, y0 + y, "ochre", 3)
        for x in range(w):
            L.put(x0 + x, y0 + h - 1, "ochre", 3)


def fur_mantle(L, S, s):
    L.wrap(JACKET, "cloth", s, rows=range(7), bottom=False)
    for i, a in enumerate(sleeves()):
        L.wrap(a, "cloth", s + 20 + i, rows=range(4), bottom=False)
    _torso(L, s)
    cuffs(S, -2.6, 4, 1.3, seed=s + 1, paint=shaggy)
    ring(S, -0.8, 3, 1.3, seed=s + 2, paint=shaggy)
    buckle(S, (-1, 1, -4), mat="brass")


# ---------------------------------------------------------------- legs

def _legs(L: Layer, s: int):
    drape(L, s, (*LEGS, *PANTS, BODY))


def trousers_(L, S, s):
    trousers(L, "cloth", s)
    waistband(L, "cloth", s)
    _legs(L, s)
    ring(S, 10.2, 1, 0.5, "leather", s + 1)
    buckle(S, (-1, 9.9, -3.2))
    shins(S, 10.4, 1, 0.6, seed=s + 2, shades=(3, 4))


def work_trousers(L, S, s):
    trousers(L, "cloth", s)
    waistband(L, "cloth", s)
    _legs(L, s)
    for y in (9, 10, 11):
        for x in (1, 6):
            L.front(BODY, x, y, "cloth", 1)
    S.pair(LEG_BONES, (-1.5, 4.6, -2.8), (3, 4, 1), mat="leather", seed=s + 1, grow=(0.2, 0, -0.1), shades=(2, 3), weights=(1, 1), paint=_stitched)
    ring(S, 10.2, 1, 0.5, "dark_leather", s + 2)
    buckle(S, (-1, 9.9, -3.2), mat="iron")
    S.cube("body", (3.6, 9.6, -1.5), (1, 3, 2), "leather", s + 3, shades=(2, 3), weights=(1, 1), paint=_flap)


def _stitched(L: Layer, box: Box):
    x0, y0, w, h = box.face("front")
    for x in range(w):
        for y in (0, h - 1):
            L.put(x0 + x, y0 + y, "leather", 4 if x % 2 else 1)


def striped_trousers(L, S, s):
    trousers(L, "cloth", s)
    waistband(L, "cloth", s)
    _legs(L, s)
    for leg in LEGS:
        x0, y0, W, H = leg.band()
        for x in range(0, W, 2):
            for y in range(H):
                L.put(x0 + x, y0 + y, "cream", 3)
    shins(S, 10.6, 1, 0.75, seed=s + 1, shades=(1, 2))
    ring(S, 10.2, 1, 0.5, "dark_leather", s + 2)


def breeches(L, S, s):
    trousers(L, "cloth", s, to=6)
    waistband(L, "cloth", s)
    _legs(L, s)
    for leg in LEGS:
        L.wrap(leg, "cream", s + 8, rows=range(7, 12), top=False)
    shins(S, 1, 5, 0.6, seed=s + 1)
    shins(S, 5.8, 1, 0.8, seed=s + 2, shades=(3, 4))
    S.pair(LEG_BONES, (-2.9, 5.6, -0.5), (1, 2, 1), mat="brass", seed=s + 3, **METAL)
    ring(S, 10.2, 1, 0.5, "dark_leather", s + 4)
    buckle(S, (-1, 9.9, -3.2))


def baggy(L, S, s):
    trousers(L, "cloth", s)
    waistband(L, "cloth", s)
    _legs(L, s)
    shins(S, 2, 4, 0.75, seed=s + 1)
    shins(S, 5.4, 4, 1.1, seed=s + 2)
    shins(S, 10.4, 1, 0.5, seed=s + 3, shades=(1, 2))
    ring(S, 9.6, 2, 0.75, seed=s + 4, shades=(4, 5))
    S.cube("body", (2, 11, -3), (2, 5, 1), "cloth", s + 5, pivot=(3, 11, -2.5), turn=(0, 0, -6), sway=4, shades=(4, 5), weights=(1, 1),
           paint=lambda l, b: _tuft(l, b, 1))


def kilt(L, S, s):
    waistband(L, "cloth", s)
    hanging(L, "cloth", s, 4)
    for p in PANTS:
        _plaid(L, p, 4)
    flare(S, 3, 1, s + 1, h=4, g=0.95)
    for c in S.cubes[:1]:
        _plaid(L, Box(*c.uv, *c.size), 4)
    ring(S, 10, 1, 0.6, "leather", s + 2)
    buckle(S, (-1, 9.7, -3.2))
    S.cube("body", (-1.5, 12, -4), (3, 3, 1), "leather", s + 3, shades=(2, 3), weights=(1, 1), paint=_sporran)


def _plaid(L: Layer, box: Box, rows: int):
    x0, y0, W, _ = box.band()
    for y in range(rows):
        for x in range(W):
            L.put(x0 + x, y0 + y, "cream" if x % 4 == 3 and y % 4 == 2 else "cloth", 3 - (x % 4 == 1) - (y % 4 == 1))


def _sporran(L: Layer, box: Box):
    _flap(L, box)
    _tuft(L, box, 2)


def long_skirt(L, S, s):
    waistband(L, "cloth", s)
    hanging(L, "cloth", s, 6)
    _legs(L, s)
    shins(S, 3, 4, 0.95, seed=s + 1)
    shins(S, 6.6, 4, 1.25, seed=s + 2, paint=_hem("cream"))
    ring(S, 10, 1, 0.6, seed=s + 3, shades=(1, 2))


def short_skirt(L, S, s):
    waistband(L, "cloth", s)
    hanging(L, "cloth", s, 3)
    _legs(L, s)
    shins(S, 1, 2, 0.95, seed=s + 1, paint=_hem(None))
    shins(S, 2.8, 2, 1.25, seed=s + 2, paint=_hem("cream"))
    ring(S, 10, 1, 0.6, seed=s + 3, shades=(3, 4))


def leg_wraps(L, S, s):
    for i, leg in enumerate(LEGS):
        L.wrap(leg, "cloth", s + i, rows=range(4, 12), top=False)
        _wound(L, leg, range(4, 12))
    for i, y in enumerate((4, 6.6, 9.2)):
        shins(S, y, 1, 0.65, seed=s + i + 1, turn=(0, 0, 5 if i % 2 else -5), pivot=(0, y, 0), shades=(3, 4))
    shins(S, 4, 1, 0.6, "rope", s + 5)


def _wound(L: Layer, box: Box, rows):
    x0, y0, W, _ = box.band()
    for y in rows:
        for x in range(W):
            L.put(x0 + x, y0 + y, "cloth", (1, 3, 3, 2)[(y * 2 + x // 3) % 4])


# ---------------------------------------------------------------- feet

def shoes(L, S, s):
    boots(L, "cloth", s, height=2)
    toes(S, "cloth", s + 1, depth=2, y=10.4, h=1)
    soles(S, "dark_leather", s + 2)
    S.pair(LEG_BONES, (-1, 9.4, -3.6), (2, 1, 1), mat="brass", seed=s + 3, **METAL)


def boots_(L, S, s):
    boots(L, "cloth", s, height=5)
    toes(S, "cloth", s + 1, depth=2, y=9.6, h=2)
    soles(S, "dark_leather", s + 2)
    shins(S, 6.8, 1, 0.75, "dark_leather", s + 3)
    shins(S, 8.6, 1, 0.55, "dark_leather", s + 4)


def tall_boots(L, S, s):
    boots(L, "cloth", s, height=8)
    toes(S, "cloth", s + 1, depth=2, y=9.6, h=2)
    soles(S, "dark_leather", s + 2)
    shins(S, 3.4, 2, 0.95, seed=s + 3, shades=(3, 4))
    shins(S, 8.2, 1, 0.55, "dark_leather", s + 4)
    S.pair(LEG_BONES, (-2.9, 7.9, -0.5), (1, 2, 1), mat="brass", seed=s + 5, **METAL)


def sandals(L, S, s):
    for leg in LEGS:
        for x in range(4):
            L.front(leg, x, 10, "cloth", 3 if x in (1, 2) else 1)
        L.row(leg, 8, "cloth", 2)
        L.front(leg, 1, 9, "cloth", 2)
        L.front(leg, 2, 9, "cloth", 2)
    soles(S, "cloth", s, g=0.4, depth=6, z=-3.4)
    shins(S, 7.6, 1, 0.5, seed=s + 1, shades=(1, 2))


def foot_wraps(L, S, s):
    for i, leg in enumerate(LEGS):
        L.wrap(leg, "cloth", s + i, rows=range(7, 12), top=False)
        _wound(L, leg, range(7, 12))
    shins(S, 7, 1, 0.6, seed=s + 1, turn=(0, 0, 6), pivot=(0, 7, 0), shades=(3, 4))
    shins(S, 9, 1, 0.6, seed=s + 2, turn=(0, 0, -6), pivot=(0, 9, 0), shades=(3, 4))
    toes(S, "cloth", s + 3, depth=1, y=10.2, h=2)


def fur_boots(L, S, s):
    boots(L, "cloth", s, height=6)
    toes(S, "cloth", s + 1, depth=2, y=9.6, h=2)
    soles(S, "dark_leather", s + 2)
    shins(S, 5, 3, 0.95, "white", s + 3, paint=shaggy)


def clogs(L, S, s):
    boots(L, "cloth", s, height=2)
    toes(S, "cloth", s + 1, depth=3, y=9.8, h=2, g=0.5, shades=(3, 4))
    S.pair(LEG_BONES, (-1, 9, -5.6), (2, 2, 1), mat="cloth", seed=s + 2, shades=(4, 5), weights=(1, 1))
    soles(S, "cloth", s + 3, g=0.6, depth=6, z=-4)
