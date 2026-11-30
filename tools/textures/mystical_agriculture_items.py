"""Mystical Agriculture item sprites, our own designs (see mystical_agriculture.py for the build).

Grist (MA's essences): a heap of granular grist, lit from the top-left, with grains of a second material. Per-crop
grist is a smaller heap carrying a small emblem of the material's kind (ingot, gem, rod...). Seeds: a large and a
small husked seed with the material at the tip. Compounds (agglomeratios): a pressed puck with flecks. Plus the
star grit, seed blank, star fertilizer pouch, steel watering can and the altar striker.

Material names refer to ramps in mystical_agriculture.json; per-crop ramps are named "crop:<name>". Shades: 0-1
rims and grooves, 2 shadow, 3-4 faces, 5-6 highlights.
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, path
from sprite_kit import Mask, ascii_canvas, dome_shade, mask_of, sparkle, speckle

Design = tuple[Canvas, Mask | None]

# ---------------------------------------------------------------- grist heaps

HEAP = {
    "smooth": [
        "................",
        "................",
        "................",
        "................",
        ".......##.......",
        "......#####.....",
        ".....#######....",
        "....#########...",
        "....##########..",
        "...###########..",
        "..#############.",
        "..#############.",
        ".##############.",
        "..############..",
        "................",
        "................",
    ],
    "lumpy": [
        "................",
        "................",
        "................",
        "................",
        "......##........",
        ".....####.##....",
        "....#########...",
        "....#########...",
        "...###########..",
        "...############.",
        "..#############.",
        ".##############.",
        ".###############",
        "..#############.",
        "...........#....",
        "................",
    ],
}
SMALL_HEAP = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "......####......",
    "....########....",
    "...##########...",
    "..############..",
    ".##############.",
    "................",
    "................",
]
LOOSE = [(1, 14), (14, 14), (0, 12)]


def heap(c: Canvas, art: list[str], mat: str, seed: int, shades: tuple[int, int] = (1, 6)) -> Mask:
    m = mask_of(art, "#")
    dome_shade(c, m, mat, seed, shades, grain=0.0, noise=0.9, height=0.6)
    return m


def grist(base: str, grain: str, seed: int, lumpy: bool = False, share: float = 0.22,
          glints: tuple[tuple[int, int], ...] = (), grain_shades: tuple[int, int] = (1, 3)) -> Design:
    """A tier of grist: the heap in `base`, grains of `grain` (lit grains bright, shaded ones dull), optional
    Resonance glints."""
    c = Canvas(base, 0)
    c.alpha[:] = 0
    m = heap(c, HEAP["lumpy" if lumpy else "smooth"], base, seed)
    speckle(c, m & (c.idx > 1), grain, seed + 3, share, grain_shades)
    for x, y in glints:
        sparkle(c, x, y, "resonance", 4)
    return c, None


# ---------------------------------------------------------------- per-crop grist: small heap + kind emblem

EMBLEMS: dict[str, tuple[list[str], int, int]] = {  # art (shade digits), x, y of its top-left
    "ingot": (["..666665.",
               ".65555543",
               "544444432",
               "433333321",
               ".2222221."], 3, 6),
    "gem": (["..565..",
             ".56654.",
             "5665543",
             "4554432",
             ".43321.",
             "..321.."], 4, 4),
    "diamond": ([".566665.",
                 "56655543",
                 "45544332",
                 ".433322.",
                 "..3321..",
                 "...21..."], 4, 4),
    "tall_gem": (["..5..",
                  ".565.",
                  ".654.",
                  "56543",
                  "56543",
                  "56443",
                  "45432",
                  ".432.",
                  "..2.."], 5, 2),
    "quartz": (["....5..",
                "...563.",
                ".5.653.",
                "565643.",
                "565542.",
                "465432.",
                ".4532..",
                "..32..."], 4, 3),
    "rock": (["..5665..",
              ".566544.",
              "56554433",
              "45443332",
              ".433322.",
              "..2221.."], 4, 5),
    "rod": ([".....56",
             "....564",
             "...563.",
             "..563..",
             ".563...",
             "542....",
             "32....."], 5, 3),
    "flame": (["...5...",
               "..56...",
               "..654..",
               ".56543.",
               ".665432",
               "5654432",
               "4543321",
               ".33221."], 4, 3),
    "dust": (["...5....",
              "........",
              ".5...6..",
              "........",
              "...6..5.",
              "..5565..",
              ".566554.",
              "56655443"], 4, 3),
}


def emblem(c: Canvas, kind: str, mat: str) -> Mask:
    art, ox, oy = EMBLEMS[kind]
    m = np.zeros((N, N), bool)
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            if ch.isdigit():
                c.mat[oy + dy, ox + dx], c.idx[oy + dy, ox + dx], c.alpha[oy + dy, ox + dx] = mat, int(ch), 255
                m[oy + dy, ox + dx] = True
    return m


def crop_grist(kind: str, mat: str, seed: int) -> Design:
    """Per-crop grist: an emblem of the material's kind (shades 1-6) half buried in a low heap of its grist
    (shades 0-4, a step darker so the emblem reads)."""
    c = Canvas(mat, 0)
    c.alpha[:] = 0
    emblem(c, kind, mat)
    m = heap(c, SMALL_HEAP, mat, seed, (0, 4))
    speckle(c, m & (c.idx >= 2), mat, seed + 3, 0.12, (1, 4))
    return c, None


# ---------------------------------------------------------------- seeds

def teardrop(base: tuple[float, float], tip: tuple[float, float], width: float) -> np.ndarray:
    """Distance along a teardrop from `base` (round end, 0) to `tip` (point, 1); -1 outside it."""
    y, x = np.mgrid[0:N, 0:N] + 0.5
    (bx, by), (tx, ty) = base, tip
    ln = np.hypot(tx - bx, ty - by)
    ux, uy = (tx - bx) / ln, (ty - by) / ln
    t = ((x - bx) * ux + (y - by) * uy) / ln
    v = np.abs(-(x - bx) * uy + (y - by) * ux)
    w = width * 1.9 * np.sqrt(np.clip(t, 0, 1)) * np.clip(1 - t, 0, 1) ** 0.9
    return np.where((t >= 0) & (t <= 1) & (v <= w), t, -1.0)


SEED_SHAPES = (((4.0, 12.6), (12.4, 4.0), 3.5), ((10.4, 15.2), (14.8, 10.9), 1.9))
TIP_FROM = 0.42


def seed_masks() -> list[tuple[Mask, Mask]]:
    out = []
    for base, tip, w in SEED_SHAPES:
        t = teardrop(base, tip, w)
        out.append((t >= 0, t >= TIP_FROM))
    return out




def seeds(tip: str, seed: int, husk: str = "husk", tip_shades: tuple[int, int] = (1, 6)) -> Design:
    """Two plump teardrop seeds lying diagonally, lit from the top-left, the material showing at their pointed
    tips, a lighter ridge along the big one."""
    c = Canvas(husk, 0)
    c.alpha[:] = 0
    for k, (whole, tipm) in enumerate(seed_masks()):
        dome_shade(c, whole, husk, seed + k, (0, 5), grain=1, noise=0.3, height=0.9)
        keep = c.idx.copy()
        dome_shade(c, tipm, tip, seed + 9 + k, tip_shades, grain=1, noise=0.2, height=0.9)
        c.idx[tipm] = np.clip(keep[tipm] + 1, tip_shades[0], tip_shades[1])
    ridge = path([(6, 9), (8, 7)])
    c.shift(ridge & (c.mat == husk) & (c.alpha > 0), 1, 0, 5)
    return c, None


def seed_blank(seed: int = 71) -> Design:
    """An empty seed husk, split open along its seam."""
    c = Canvas("pale_husk", 0)
    c.alpha[:] = 0
    whole = np.zeros((N, N), bool)
    for k, (m, _) in enumerate(seed_masks()):
        dome_shade(c, m, "pale_husk", seed + k, (0, 5), grain=1, noise=0.3, height=0.9)
        whole |= m
    split = (path([(5, 10), (10, 5)]) | path([(11, 14), (12, 13)])) & whole
    lip = np.roll(split, -1, 0) & whole & ~split
    c.set(split, 0)
    c.set(lip, 5)
    return c, None


# ---------------------------------------------------------------- compounds (agglomeratios)

COMPOUND = [
    "................",
    "................",
    "................",
    "......TTT.......",
    "....TTTTTTTT....",
    "...TTTTTTTTTTT..",
    "..TTTTTTTTTTTT..",
    "..TTTTTTTTTTTTT.",
    "..STTTTTTTTTTTS.",
    "..SSSTTTTTTTSSS.",
    "..SSSSSSSSSSSSS.",
    "..SSSSSSSSSSSSS.",
    "...SSSSSSSSSSS..",
    ".....SSSSSSSS...",
    "................",
    "................",
]


def compound(mat: str, fleck: str, seed: int) -> Design:
    """A pressed compound puck: a flat lit top with the press's ring mark, a shaded side, flecks of the
    ingredients pressed into it."""
    c = Canvas(mat, 0)
    c.alpha[:] = 0
    top, side = mask_of(COMPOUND, "T"), mask_of(COMPOUND, "S")
    dome_shade(c, top | side, mat, seed, (0, 6), grain=1, noise=0.5, height=0.3)
    c.shift(top, +1, 1, 6)
    c.shift(side, -1, 0, 4)
    ring = path([(5, 5), (10, 5)]) | path([(4, 6), (4, 7)]) | path([(11, 6), (11, 7)]) | path([(5, 8), (10, 8)])
    c.set(ring & top, 3)
    c.set(np.roll(ring, 1, 0) & top & ~ring, 5)
    speckle(c, (top | side) & ~ring, fleck, seed + 5, 0.13, (2, 4))
    return c, None


# ---------------------------------------------------------------- misc items

STAR_GRIT = [
    "................",
    "................",
    "................",
    ".......aa.......",
    "......aaaa......",
    "......aaaa......",
    ".....aaaaa..bb..",
    "......aaa..bbbb.",
    "...........bbb..",
    "..cc....dd......",
    ".cccc..dddd.....",
    ".ccc..dddddd....",
    "......ddddd.....",
    ".......ddd......",
    "................",
    "................",
]


def star_grit(seed: int = 81) -> Design:
    """Crushed Nether Star with certus: white-gold chips, one with a pale blue cast, cut into two facets each."""
    c = Canvas("white_gold", 0)
    c.alpha[:] = 0
    for k, (ch, mat) in enumerate((("a", "white_gold"), ("b", "certus"), ("c", "white_gold"), ("d", "white_gold"))):
        m = mask_of(STAR_GRIT, ch)
        dome_shade(c, m, mat, seed + k, (1, 6), grain=0, noise=0.15, height=0.2)
        ys, xs = np.nonzero(m)
        y, x = np.mgrid[0:N, 0:N]
        c.shift(m & ((x - xs.mean()) + (y - ys.mean()) < 0), +1, 1, 6)
    sparkle(c, 7, 4, "white_gold", 6)
    return c, None


POUCH = [
    "................",
    "................",
    "......k..k......",
    ".......kk.......",
    "......rrrr......",
    ".....ssssss.....",
    "....ssssssss....",
    "...ssssssssss...",
    "..ssssssssssss..",
    "..ssssssssssss..",
    "..ssssssssssss..",
    "..ssssssssssss..",
    "...ssssssssss...",
    "....ssssssss....",
    "................",
    "................",
]
STAR = [(7, 7), (7, 8), (7, 9), (7, 10), (7, 11), (5, 9), (6, 9), (8, 9), (9, 9)]


def fertilizer_pouch(seed: int = 91) -> Design:
    """Star fertilizer: a tied cloth pouch printed with a white-gold star, a pinch of grist spilling at the neck."""
    c = Canvas("cloth", 0)
    c.alpha[:] = 0
    dome_shade(c, mask_of(POUCH, "s"), "cloth", seed, (0, 5), grain=1, noise=0.4, height=0.8)
    dome_shade(c, mask_of(POUCH, "k"), "cloth", seed + 1, (1, 4), noise=0.0)
    cord = mask_of(POUCH, "r")
    c.mat[cord], c.idx[cord], c.alpha[cord] = "twine", np.array([3, 3, 2, 1]), 255
    for x, y in STAR:
        c.mat[y, x], c.idx[y, x] = "white_gold", 4 if (x, y) != (7, 9) else 6
    c.idx[8, 7] = c.idx[9, 6] = 5
    for x, y in ((5, 3), (10, 2), (11, 4)):
        sparkle(c, x, y, "white_gold", 5)
    return c, None


def fertile_grist(seed: int = 101) -> Design:
    """Fertile grist: a low heap of loamy grist with white-gold grains and a sprout coming up."""
    c = Canvas("loam", 0)
    c.alpha[:] = 0
    m = heap(c, SMALL_HEAP, "loam", seed, (0, 5))
    speckle(c, m & (c.idx > 1), "white_gold", seed + 2, 0.12, (2, 4))
    sprout = {(7, 8): 3, (7, 7): 4, (7, 6): 4, (6, 5): 4, (5, 4): 5, (4, 4): 4, (8, 5): 3, (9, 4): 4,
              (10, 3): 5, (11, 3): 3, (5, 5): 3, (9, 5): 2}
    for (x, y), s in sprout.items():
        c.mat[y, x], c.idx[y, x], c.alpha[y, x] = "stem", s, 255
    return c, None


def watering_can(seed: int = 111) -> Design:
    """A plain steel can: riveted body with two hoops, a long spout with a rose, a carrying handle."""
    c = Canvas("steel", 0)
    c.alpha[:] = 0
    body = np.zeros((N, N), bool)
    body[6:14, 6:14] = True
    body[6, 6] = body[6, 13] = body[13, 6] = body[13, 13] = False
    dome_shade(c, body, "steel", seed, (1, 6), grain=1, noise=0.25, height=0.4)
    for y in (8, 11):
        c.set(body & (np.arange(N)[:, None] == y), np.where(np.arange(N) < 9, 3, 2)[None, :].repeat(N, 0))
    spout = path([(6, 11), (2, 7)]) | path([(6, 12), (3, 8)])
    spout &= ~body
    c.mat[spout], c.alpha[spout] = "steel", 255
    c.idx[spout] = 3
    c.idx[path([(6, 11), (2, 7)]) & spout] = 4
    rose = np.zeros((N, N), bool)
    rose[5:8, 0:3] = True
    rose[5, 0] = rose[7, 2] = False
    dome_shade(c, rose, "steel", seed + 1, (1, 5), noise=0.0)
    handle = path([(7, 6), (7, 4), (8, 3), (11, 3), (12, 4), (12, 6)]) & ~body
    c.mat[handle], c.alpha[handle] = "steel", 255
    c.idx[handle] = np.where(np.arange(N)[None, :] < 10, 5, 2).repeat(N, 0)[handle]
    c.idx[3, 8:11] = 6
    for x, y in ((7, 7), (12, 7)):
        c.idx[y, x] = 6
    return c, None


STRIKER = [
    "................",
    "................",
    "............gg..",
    "...........gGGg.",
    "..........gGGgg.",
    "..........4gg...",
    ".........453....",
    "........453.....",
    ".......453......",
    "......453.......",
    ".....wW3........",
    "....wWw.........",
    "...wWw..........",
    "..23w...........",
    "..21............",
    "................",
]


def altar_striker(seed: int = 121) -> Design:
    """The altar striker: a short polished-steel rod, a corded grip, a white-gold striking tip."""
    legend = {str(d): ("steel", d) for d in range(7)} | {"g": ("white_gold", 3), "G": ("white_gold", 5),
                                                         "w": ("cord", 1), "W": ("cord", 3)}
    c = ascii_canvas(STRIKER, legend)
    c.idx[3, 12] = 6
    return c, None
