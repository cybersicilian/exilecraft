"""Wild-country designs for Exile Wilderness's Act 0 biomes, drawn with pixel_style by vanilla's rules.

Chalk downs: soft bone-white chalk with faint bedding, the same chalk with flint nodules weathering out of it,
a dressed slab and small ashlar. Wetland: a clump of soft rush. Hazel coppice: the cut-back stool (smooth grey-brown
bark, a cut top ringed with stubs), its young withies at three heights, wattle woven from them, and one withy.

Material names refer to ramps in families.json. Chalk and hazel ramps have 7 shades: 0-1 joints and grooves,
2 shadow, 3-5 faces, 6 highlights. Plants have 5-6 shades, darkest at the base.
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, bevel, cells, clumps, courses, path, per_unit, rings, stamp, streaks
from designs import masonry, polished

ALL = np.ones((N, N), bool)

# ---------------------------------------------------------------- chalk


def chalk_face(seed: int) -> Canvas:
    """Soft lumpy chalk: small lumps of three-shade clumps, each lit along its top-left and shaded beneath (no dark
    joints: chalk is one mass), two faint bedding planes with a lit lip, and a few dark specks of flint grit."""
    label, border = cells(seed + 1, 11)
    c = Canvas("chalk", 4)
    c.set(ALL, clumps(seed, [3, 4, 5], [2, 6, 3], grain=1))
    per_unit(c, label, seed + 2, choices=(0, 0, 1, -1))
    bevel(c, label, top=+1, left=0, bottom=-1, right=0, lo=2, hi=6)
    c.shift(border, -1, 2, 6)
    for y, xs in ((5, range(1, 7)), (5, range(10, 13)), (12, range(7, 15))):
        for x in xs:
            c.idx[y, x] = 2
            c.idx[(y - 1) % N, x] = max(c.idx[(y - 1) % N, x], 5)
    for x, y in ((3, 9), (12, 2), (9, 14), (14, 8)):
        c.idx[y, x] = 1
    return c


def chalk(seed=71):
    return chalk_face(seed), None


FLINT = [  # nodules weathering out: 'r' white cortex, 'f' flint, 'h' glint, 'd' deep flint
    "................",
    "..rrr...........",
    ".rhffr..........",
    ".rfffdr.........",
    "..rfddr....rrr..",
    "..rrdr....rhffr.",
    "....r.....rffddr",
    "...........rdddr",
    "............rrr.",
    "................",
    "....rrr.........",
    "...rhffrr.......",
    "..rfffffdr......",
    "..rffdddr.......",
    "...rrddr........",
    ".....rr.........",
]


def flinty_chalk(seed=71):
    """The chalk design with dark glossy flint nodules: a white cortex rim (shaded on its lower right), a glint
    top-left, deep flint lower right, and a shadow cast on the chalk below."""
    c = chalk_face(seed)
    m = stamp(FLINT)
    nod = m["r"] | m["f"] | m["h"] | m["d"]
    c.shift((np.roll(nod, 1, 0) | np.roll(np.roll(nod, 1, 0), 1, 1)) & ~nod, -2, 1)
    c.set(m["r"], 6, "flint")
    lower = m["r"] & (~np.roll(nod, -1, 0) | ~np.roll(nod, -1, 1)) & np.roll(nod, 1, 0)
    c.set(lower, 4, "chalk")
    c.set(m["f"], clumps(seed + 9, [2, 3], [3, 2]), "flint")
    c.set(m["d"], clumps(seed + 10, [0, 1], [1, 2]), "flint")
    c.set(m["h"], 5, "flint")
    return c, None


def polished_chalk(seed=91):
    return polished("chalk", seed), None


CHALK_ASHLAR = [(4, [7, 9], 0), (4, [9, 7], 4), (4, [7, 9], 9), (4, [9, 7], 13)]


def chalk_bricks(seed=74):
    return masonry("chalk", CHALK_ASHLAR, seed, faces=(3, 4, 5), weights=(2, 6, 3))[0], None


# ---------------------------------------------------------------- plants: shared drawing


def stem(c: Canvas, filled: np.ndarray, x0: int, x1: int, top: int, shades: list[int], base: int = N - 1):
    """A 1 px stem from (x0, base) up to (x1, top), shaded along its length: shades[0] at the base, shades[-1]
    at the tip."""
    line = path([(x0, base), (x1, top)])
    span = max(base - top, 1)
    for y, x in zip(*np.nonzero(line)):
        t = (base - y) / span
        c.idx[y, x] = shades[min(int(t * len(shades)), len(shades) - 1)]
    filled |= line


def blot(c: Canvas, filled: np.ndarray, x: int, y: int, art: list[str], mat: str):
    """Draw a small hand-drawn shape (digits are shades, '.' is skip) with its top-left at (x, y)."""
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            yy, xx = y + dy, x + dx
            if ch != "." and 0 <= yy < N and 0 <= xx < N:
                c.mat[yy, xx], c.idx[yy, xx] = mat, int(ch)
                filled[yy, xx] = True


# ---------------------------------------------------------------- rush


RUSH_STEMS = [  # (x at base, x at tip, tip y, shade offset): a dense tuft, fanning a little from the root
    (4, 1, 4, 0), (5, 3, 1, 1), (5, 4, 6, -1), (6, 5, 0, 0), (6, 6, 3, 1), (7, 7, 1, -1), (8, 8, 0, 1),
    (8, 9, 4, 0), (9, 10, 1, -1), (9, 11, 5, 1), (10, 12, 2, 0), (10, 13, 6, -1), (11, 14, 3, 1), (7, 2, 9, 0),
    (9, 15, 9, 0),
]
SEED_HEAD = {"r": ["32", "21", "1."], "l": ["23", "12", ".1"]}  # a lateral tuft just below a stem's tip


def rush(seed=75):
    """A clump of soft rush: many tall 1 px stems, neighbours a shade apart so each reads, dark at the root, and
    two brown seed tufts bursting from the side a little below the tip."""
    c = Canvas("rush", 0)
    filled = np.zeros((N, N), bool)
    for x0, x1, top, off in RUSH_STEMS:
        stem(c, filled, x0, x1, top, [max(0, min(5, v + off)) for v in (0, 1, 2, 3, 3, 4, 4, 4)])
    for x, y, side in ((3, 4, "l"), (10, 4, "r")):
        blot(c, filled, x + 1 if side == "r" else x - 2, y, SEED_HEAD[side], "rush_seed")
    c.clear(~filled)
    return c, None


# ---------------------------------------------------------------- hazel coppice stool


def hazel_bark(seed: int) -> Canvas:
    """Smooth hazel bark: long faint vertical streaks (no furrows), short broken darker seams, and pale horizontal
    lenticels each with a shadow pixel under it."""
    c = Canvas("hazel", 4)
    c.set(ALL, streaks(seed, 0, [3, 4, 5], [2, 7, 2], run=(3, 7)))
    for x, y0, n in ((2, 1, 5), (9, 4, 4), (13, 10, 5), (6, 11, 3), (11, 14, 3)):
        for y in range(y0, y0 + n):
            c.idx[y % N, x] = 2 if y in (y0, y0 + n - 1) else 3
    for x, y, w in ((5, 2, 2), (13, 5, 3), (7, 9, 2), (0, 12, 2), (12, 13, 2), (3, 7, 2)):
        for dx in range(w):
            c.idx[y, (x + dx) % N] = 6
            c.idx[(y + 1) % N, (x + dx) % N] = 3
    return c


def coppice_stool_side(seed=76):
    return hazel_bark(seed), None


STUBS = [(4.0, 3.5), (11.5, 3.0), (12.5, 11.5), (3.5, 11.5)]  # cut stems round the stool's edge


def coppice_stool_top(seed=77):
    """A pale cut face with rings inside a bark rim, and freshly cut stubs round the edge: each a dark bark ring,
    lit on its top-left, around a pale cut centre, casting a shadow down-right."""
    d = rings(7.5, 7.5, p=4)
    c = Canvas("hazel_wood", 4)
    c.set(ALL, np.where(np.floor(d).astype(int) % 2 == 0, 4, 3))
    c.shift(clumps(seed, [0, 1], [6, 1]) == 1, -1, 1)
    c.set(d < 2.0, 2)
    c.set(d < 0.8, 1)
    c.set(d >= 6.8, clumps(seed + 1, [2, 3, 4], [2, 4, 2]), "hazel")
    y, x = np.mgrid[0:N, 0:N]
    for cx, cy in STUBS:
        s = rings(cx, cy, p=2)
        diag = (x - cx) + (y - cy)
        stub = s < 2.7
        c.set(np.roll(np.roll(stub, 1, 0), 1, 1) & ~stub & (c.mat == "hazel_wood"), 1)
        c.set(stub, 1, "hazel")
        c.set(stub & (diag < -1.0), 4, "hazel")
        c.set(s < 1.6, 6, "hazel_wood")
        c.set((s < 1.6) & (diag > 0.5), 5, "hazel_wood")
    return c, None


# ---------------------------------------------------------------- hazel shoots (withies)


LEAF = {  # a small rounded hazel leaf with a pointed tip, lit top-left, darker below
    "r": ["34..", "4543", ".321"],
    "l": ["..43", "3454", "123."],
}


def shoots(rods: list[tuple[int, int, int]], leaves: list[tuple[int, int, str]]) -> Canvas:
    """Straight young withies from the stool (1 px, dark at the base, lighter up), with leaves set on them."""
    c = Canvas("withy", 0)
    filled = np.zeros((N, N), bool)
    for x0, x1, top in rods:
        stem(c, filled, x0, x1, top, [0, 1, 2, 2, 3, 3, 4])
    for x, y, side in leaves:
        blot(c, filled, x + 1 if side == "r" else x - 4, y, LEAF[side], "hazel_leaf")
    c.clear(~filled)
    return c


def coppice_shoots_1(seed=78):
    return shoots([(5, 4, 11), (8, 8, 10), (11, 12, 11)],
                  [(4, 11, "l"), (8, 10, "r"), (12, 12, "r")]), None


def coppice_shoots_2(seed=79):
    return shoots([(4, 2, 6), (6, 5, 5), (8, 8, 6), (10, 11, 5), (12, 14, 7)],
                  [(2, 6, "l"), (5, 9, "l"), (8, 6, "r"), (11, 9, "r"), (14, 7, "r"), (6, 12, "r")]), None


def coppice_shoots_3(seed=80):
    return shoots([(4, 1, 0), (6, 4, 1), (8, 8, 0), (9, 11, 2), (11, 14, 0)],
                  [(1, 1, "l"), (3, 5, "l"), (8, 1, "r"), (11, 4, "r"), (14, 1, "r"), (2, 9, "l"), (8, 7, "r"),
                   (5, 11, "r"), (12, 9, "r")]), None


# ---------------------------------------------------------------- wattle


def wattle(seed=81):
    """Withies (3 px, lit above, shaded below) woven horizontally between upright stakes at x 3 and 11: each withy
    passes in front of one stake and behind the next, the next withy the other way, so the weave tiles every 8 px.
    A withy bulges toward the light where it crosses in front and darkens as it bends away behind a stake."""
    label, joint = courses([(4, [16], 0)] * 4)
    c = Canvas("withy_bark", 1)
    c.set(~joint, streaks(seed, 1, [3, 4, 5], [3, 5, 2], run=(2, 6)))
    bevel(c, label, top=+1, left=0, bottom=-1, lo=2, hi=6)
    c.set(joint, clumps(seed + 1, [0, 1], [3, 2]))
    xs = np.arange(N)
    for i in range(4):
        band = np.zeros((N, N), bool)
        band[i * 4:i * 4 + 4, :] = True
        front, back = (3, 11) if i % 2 == 0 else (11, 3)
        dist = np.minimum((xs - back) % N, (back + 1 - xs) % N)  # px from the 2 px back stake
        for x in range(N):
            by = {1: -2, 2: -1}.get(int(dist[x]), 0) + (1 if x in (front, front + 1) else 0)
            c.shift(band[:, :] & (xs[None, :] == x) & ~joint, by, 1, 6)
        col = np.zeros((N, N), bool)
        col[:, back:back + 2] = True
        c.set(band & col, clumps(seed + 2 + i, [2, 3], [1, 2]), "stake")
        c.set(band & col & (xs[None, :] == back), 4, "stake")
    return c, None


# ---------------------------------------------------------------- withy (item)


def withy(seed=82):
    """One long hazel rod, drawn like vanilla's stick (a lit edge, a core, a dark edge, a dark butt) but corner to
    corner and gently bowed, with two darker nodes."""
    c = Canvas("withy", 0)
    filled = np.zeros((N, N), bool)
    bow = {y: 1 for y in range(5, 10)}
    nodes = {4, 10}
    for y in range(1, N - 2):
        cx = N - 2 - y - bow.get(y, 0)
        core = 3 if y in nodes else (5 if y % 2 == 0 else 4)
        for dx, shade in ((-1, 2), (0, core), (1, 0)):
            if 0 <= cx + dx < N:
                c.idx[y, cx + dx] = shade
                filled[y, cx + dx] = True
    filled[N - 2, 0:2] = True
    c.idx[N - 2, 0:2] = 0
    c.clear(~filled)
    return c, None


DESIGNS = {f.__name__: f for f in (
    chalk, flinty_chalk, polished_chalk, chalk_bricks, rush, coppice_stool_side, coppice_stool_top,
    coppice_shoots_1, coppice_shoots_2, coppice_shoots_3, wattle, withy)}
