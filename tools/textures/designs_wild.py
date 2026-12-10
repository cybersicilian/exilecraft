"""Wild-country designs for Exile Wilderness's Act 0 biomes, drawn with pixel_style by vanilla's rules.

Chalk downs: soft bone-white chalk with faint bedding, the same chalk with flint nodules weathering out of it,
a dressed slab and small ashlar. Wetland: a clump of soft rush. Hazel coppice: the cut-back stool (smooth grey-brown
bark, a cut top ringed with stubs), its young withies at three heights, wattle woven from them, and one withy.

Material names refer to ramps in families.json. Chalk and hazel ramps have 7 shades: 0-1 joints and grooves,
2 shadow, 3-5 faces, 6 highlights. Plants have 5-6 shades, darkest at the base.
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, bevel, cells, clumps, courses, crack, path, per_unit, rings, stamp, streaks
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


# ---------------------------------------------------------------- ores


CASSITERITE = [  # stubby tin-stone crystals in stone: 'c' crystal, 'h' resinous glint, 'd' deep face, 'k' twin seam
    "................",
    "..hc............",
    ".hccd.......hc..",
    ".cckd......hccd.",
    "..cdd......cckd.",
    "...d........cd..",
    "................",
    "......hc........",
    ".....hccd.......",
    ".....cckdd......",
    "......cdd.......",
    "................",
    "..........hcc...",
    ".hc......hcckd..",
    ".cd.......cdd...",
    "................",
]


def stone_face(seed: int) -> Canvas:
    """Plain stone as vanilla draws it: clumps of three middle shades, a few lit and dark specks, no joints."""
    c = Canvas("stone", 3)
    c.set(ALL, clumps(seed, [2, 3, 4], [3, 7, 1], grain=1))
    for x, y in ((4, 6), (13, 10), (8, 1), (1, 12)):
        c.idx[y, x] = 4
    for x, y in ((6, 13), (11, 4), (2, 3)):
        c.idx[y, x] = 1
    return c


def cassiterite_ore(seed=113):
    """Tin stone (cassiterite, SnO2) in stone: stubby brown-black crystals with a resinous amber glint on their
    top-left, a darker twin seam, and a shadow cast on the stone below and to the right."""
    c = stone_face(seed)
    m = stamp(CASSITERITE)
    xl = m["c"] | m["h"] | m["d"] | m["k"]
    c.shift((np.roll(xl, 1, 0) | np.roll(xl, 1, 1)) & ~xl, -1, 1)
    c.set(m["c"], clumps(seed + 3, [2, 3], [2, 3]), "cassiterite")
    c.set(m["d"], 1, "cassiterite")
    c.set(m["k"], 0, "cassiterite")
    c.set(m["h"], 5, "cassiterite")
    return c, None


def rushlight(seed=131):
    """A rushlight on vanilla's torch layout (template_torch reads x 7-8, y 6-15): a peeled rush stem coated in
    tallow, lit on its left and shaded on its right, two drips of tallow run down it, and a small flame on top."""
    c = Canvas("tallow", 3)
    c.clear(ALL)
    stem = np.zeros((N, N), bool)
    stem[8:16, 7:9] = True
    c.alpha[stem] = 255
    c.set(stem, 3)
    c.idx[8:16, 7] = [4, 4, 3, 4, 4, 3, 4, 3]
    c.idx[8:16, 8] = [2, 2, 1, 2, 2, 1, 1, 0]
    c.idx[9, 8] = 4  # drips
    c.idx[12, 7] = 5
    flame = np.zeros((N, N), bool)
    flame[6:8, 7:9] = True
    c.alpha[flame] = 255
    c.set(flame, 3, "ember")
    c.idx[6, 7], c.idx[6, 8], c.idx[7, 7], c.idx[7, 8] = 4, 2, 6, 4
    return c, None


ECHO = [  # echo crystal in deepslate: 'c' crystal, 'h' bone-white glint, 'd' deep face, 's' sculk vein
    "................",
    "...hc.......ss..",
    "..hccd.....s....",
    "..ccdd....s.....",
    "...dd.....s.....",
    ".........hc.....",
    "........hccd....",
    ".ss.....ccdd....",
    "...s.....dd.....",
    "....s...........",
    "....s.hc.....hc.",
    ".....hccd...hccd",
    ".....ccdd...cdd.",
    "......dd....s...",
    "...........s....",
    "................",
]


def deepslate_face(seed: int) -> Canvas:
    """Deepslate as vanilla draws it: dark grey in short horizontal streaks (its bedding), a few lit specks."""
    c = Canvas("deepslate", 2)
    c.set(ALL, streaks(seed, 1, [1, 2, 3], [3, 6, 2], run=(2, 5)))
    for x, y in ((3, 6), (12, 13), (9, 3)):
        c.idx[y, x] = 4
    return c


def echo_ore(seed=131):
    """Echo-bearing deepslate (Act 6): sculk-teal echo crystals with a bone-white glint on their top-left, threaded
    by thin sculk veins, each crystal casting a shadow down and to the right on the deepslate."""
    c = deepslate_face(seed)
    m = stamp(ECHO)
    xl = m["c"] | m["h"] | m["d"]
    c.shift((np.roll(xl, 1, 0) | np.roll(xl, 1, 1)) & ~xl & ~m["s"], -1, 0)
    c.set(m["s"], 1, "echo")
    c.set(m["c"], clumps(seed + 3, [3, 4], [3, 2]), "echo")
    c.set(m["d"], 2, "echo")
    c.set(m["h"], 5, "echo")
    return c, None


ENDERITE = [  # enderite nuggets in end stone: 'c' metal, 'h' glint, 'l' lit edge, 'd' shadowed face, 'k' rim
    "................",
    "................",
    "...hl...........",
    "..hccd......hl..",
    "..lccdk....hccd.",
    "...cddk....lcdk.",
    "....kk......kk..",
    "................",
    ".......hl.......",
    "......hccd......",
    "......lcccd.....",
    ".......cddk.....",
    "........kk......",
    ".hl.........hl..",
    ".cdk.......lccd.",
    "..k.........dkk.",
]
END_PITS = ((5, 9), (13, 2), (10, 6), (2, 12), (14, 11), (8, 14))


def end_stone_face(seed: int) -> Canvas:
    """End stone as vanilla draws it: pale and fine-grained, small clumps in four close shades, pitted by a few
    holes whose top-left lip is in shadow and whose bottom-right lip catches the light."""
    c = Canvas("end_stone", 3)
    c.set(ALL, clumps(seed, [1, 2, 3, 4], [2, 5, 5, 3], grain=1))
    for x, y in END_PITS:
        c.idx[y, x] = 0
        c.idx[(y + 1) % N, (x + 1) % N] = 5
    return c


def enderite_ore(seed=149):
    """Enderite-bearing end stone (Act 8, #1073): angular nuggets of indigo-violet metal, lit along their top-left
    with a pale glint, shadowed on their lower-right rim, each casting a shadow down and to the right on the stone."""
    c = end_stone_face(seed)
    m = stamp(ENDERITE)
    xl = m["c"] | m["h"] | m["l"] | m["d"] | m["k"]
    c.shift((np.roll(xl, 1, 0) | np.roll(xl, 1, 1)) & ~xl, -2, 0)
    c.set(m["c"], clumps(seed + 3, [2, 3], [3, 2]), "enderite")
    c.set(m["d"], 1, "enderite")
    c.set(m["k"], 0, "enderite")
    c.set(m["l"], 5, "enderite")
    c.set(m["h"], 6, "enderite")
    return c, None


# ---------------------------------------------------------------- layer seams (#1574, #1592)

MANTLE_BANDS = ((0, 1), (4, -1), (7, 0), (12, -1))  # (top row, shade step) of each pressure band, before folding
MANTLE_GRAINS = ((2, 2), (9, 5), (13, 9), (5, 14))  # (x, y) of the pale olivine grains drawn out along the bands


def mantle_seam(seed=1574):
    """The mantle seam (between the Undergarden and the Nether): dense dark olive rock squeezed into four gently folded
    bands, each band a step lighter or darker, split by dark pressure seams lit on their lower lip and shaded above,
    the rock streaked along the bands, with a few pale olivine grains drawn out two pixels long. Unlike bedrock's
    grey mottle it reads as rock with a grain, a floor that can be dug."""
    c = Canvas("mantle_rock", 3)
    c.set(ALL, streaks(seed, 1, [2, 3, 4], [3, 5, 2], run=(2, 6)))
    xs = np.arange(N)
    fold = np.round(1.2 * np.sin(2 * np.pi * xs / N + 0.7)).astype(int)  # period 16, so the fold tiles
    row = (np.arange(N)[:, None] - fold[None, :]) % N  # each pixel's row in the unfolded bands
    tops = [t for t, _ in MANTLE_BANDS]
    for i, (top, step) in enumerate(MANTLE_BANDS):
        end = tops[i + 1] if i + 1 < len(tops) else N
        c.shift((row >= top) & (row < end), step, 1, 5)
    seam = np.isin(row, tops)
    c.shift(np.roll(seam, 1, 0) & ~seam, +2, 1, 6)
    c.shift(np.roll(seam, -1, 0) & ~seam, -1, 1)
    c.set(seam, clumps(seed + 2, [0, 1], [2, 3], grain=1))
    for x, y in MANTLE_GRAINS:
        c.idx[(y + fold[x]) % N, x] = 6
        c.idx[(y + fold[(x + 1) % N]) % N, (x + 1) % N] = 5
    return c, None


def core_seam(seed=1575):
    """The core seam (between the Nether and the Core, and under the Core's floor): hotter and denser, small tight
    plates of near-black rock with a red cast, each lit on its top-left and shaded beneath, the seams between them
    black, with under half of the seam length smouldering dull red ember (a faint glow overlay, not magma's bright
    pools) and the rock just above each glowing pixel warmed a shade."""
    label, border = cells(seed, 9)
    c = Canvas("core_rock", 2)
    c.set(ALL, clumps(seed + 1, [1, 2, 3], [2, 6, 2], grain=1))
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=1, hi=5)
    c.set(border, 0)
    glow = border & (clumps(seed + 2, [0, 1], [0.55, 0.45], grain=2) == 1)
    c.set(glow, clumps(seed + 3, [0, 1], [3, 1]), "ember")
    c.shift(np.roll(glow, -1, 0) & ~glow & (c.mat == "core_rock"), 1, 1, 5)
    return c, glow


FUMAROLE = [  # a vent's top: 'v' the dark throat, 'w' its wet lip, 'y' sulphur crust, 'b' bright crystals, 'r' crust shadow
    "................",
    "........b.......",
    "......yyyy......",
    "....byyyyyyy....",
    "....yyrrrryy.b..",
    "...yyrwwwwryy...",
    "...yrwvvvvwry...",
    "..byrwvvvvwryb..",
    "...yrwvvvvwry...",
    "...yyrwvvwrryy..",
    "....yyrrrryyy...",
    ".....yyyyyyb....",
    "......byyy......",
    "................",
    "..b.............",
    "................",
]


def fumarole(seed=149):
    """A fumarole's top: tuff round a dark steaming throat with a wet lip, crusted with sulphur that thins outward,
    a few bright crystals at the crust's edge."""
    c = Canvas("tuff", 3)
    c.set(ALL, clumps(seed, [2, 3, 4], [3, 6, 2], grain=1))
    m = stamp(FUMAROLE)
    c.set(m["y"], clumps(seed + 5, [2, 3], [2, 3]), "sulphur")
    c.set(m["b"], 5, "sulphur")
    c.set(m["r"], 1, "sulphur")
    c.set(m["w"], 1, "tuff")
    c.set(m["v"], 0, "tuff")
    return c, None


GEO_VENT = [  # a geothermal vent's top (#1118): 'e' ember throat, 'h' its white-hot heart, 'l' the throat's lit lip,
    # 'r' the dark rim, 'c' glowing cracks running out through the crust
    "........c.......",
    "........c.......",
    ".......cc.......",
    "......rrrr......",
    "....rrllllrr....",
    "...rlleeeeerr...",
    "c..rleeheeeer..c",
    ".ccrleehheeerccc",
    "...rleeehheer...",
    "...rleeeeeerr...",
    "....rrlleerr....",
    "......rrrrc.....",
    "..........cc....",
    "...........c....",
    "...........c....",
    "................",
]


def vent_crust(seed: int) -> Canvas:
    """Dark vent crust: deepslate-dark plates (Voronoi), each lit on its top-left and shaded beneath, seamed in black."""
    label, border = cells(seed, 9)
    c = Canvas("deepslate", 2)
    c.set(ALL, clumps(seed + 1, [1, 2, 3], [2, 6, 2], grain=1))
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=1, hi=4)
    c.set(border, 0)
    return c


def geothermal_vent(seed=1181):
    """A geothermal vent's top (#1118): dark crust round a round throat that glows ember to white at its heart, a
    lit lip inside a black rim, and glowing cracks running out through the crust to the block's edges (they meet
    their neighbours, so a run of vents reads as one fissure)."""
    c = vent_crust(seed)
    m = stamp(GEO_VENT)
    c.set(m["r"], 0, "deepslate")
    c.set(m["l"], 1, "ember")
    c.set(m["e"], clumps(seed + 3, [2, 3], [2, 3]), "ember")
    c.set(m["h"], 5, "ember")
    c.set(m["c"], 2, "ember")
    return c, None


def geothermal_vent_side(seed=1187):
    """A geothermal vent's side: the same crust, split by two ember cracks rising from below and dying out."""
    c = vent_crust(seed)
    crack(c, [(4, 15), (4, 12), (5, 10), (5, 7), (6, 5)], groove=0)
    crack(c, [(11, 15), (12, 12), (11, 9)], groove=0)
    glow = path([(4, 15), (4, 12), (5, 10)]) | path([(11, 15), (12, 12)])
    c.set(glow, 2, "ember")
    c.set(path([(4, 15), (4, 14)]) | path([(11, 15), (11, 14)]), 3, "ember")
    return c, None


# ---------------------------------------------------------------- rubber tree (#7)


def rubber_bark(seed: int, weeping: bool) -> Canvas:
    """Smooth grey rubber-tree bark in faint vertical streaks, with a tapping scar: a diagonal groove cut down to the
    pale wood, lit on its upper lip. Weeping, a white bead of latex runs down from the scar's low end."""
    c = Canvas("rubber_bark", 3)
    c.set(ALL, streaks(seed, 0, [2, 3, 4], [2, 7, 2], run=(3, 7)))
    for i in range(9):
        x, y = 3 + i, 4 + i // 2
        c.idx[y, x] = 0
        c.idx[y - 1, x] = 5
        c.idx[y + 1, x] = 1
    if weeping:
        bead = np.zeros((N, N), bool)
        bead[9:13, 11] = True
        c.set(bead, 4, "latex")
        bead[:] = False
        bead[13, 11] = True
        c.set(bead, 2, "latex")
    return c


def rubber_log(seed=161):
    return rubber_bark(seed, False), None


def rubber_log_weeping(seed=161):
    return rubber_bark(seed, True), None


def rubber_log_top(seed=162):
    """The cut end: pale latex-stained rings inside a grey bark rim."""
    d = rings(7.5, 7.5, p=3.5)
    c = Canvas("rubber_wood", 4)
    c.set(ALL, np.where(np.floor(d).astype(int) % 2 == 0, 4, 3))
    c.set(d < 1.2, 2)
    c.set(d >= 6.8, clumps(seed, [2, 3, 4], [2, 4, 2]), "rubber_bark")
    return c, None


LATEX_BOWL = [  # a bowl of latex: 'r' bowl rim, 'b' bowl body, 'd' bowl shadow, 'l' latex, 'h' latex highlight
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "..rrrrrrrrrrrr..",
    ".rhhllllllllllr.",
    ".rllllllllllllr.",
    "..bbbbbbbbbbbb..",
    "..bbbbbbbbbbbd..",
    "...bbbbbbbbbd...",
    "....bbbbbbdd....",
    ".....dddddd.....",
    "................",
    "................",
]


def latex(seed=163):
    """A wooden bowl brimming with white latex, lit from the top-left."""
    c = Canvas("hazel_wood", 0)
    m = stamp(LATEX_BOWL)
    c.clear(~(m["r"] | m["b"] | m["d"] | m["l"] | m["h"]))
    c.set(m["r"], 2, "hazel_wood")
    c.set(m["b"], clumps(seed, [3, 4], [3, 2]), "hazel_wood")
    c.set(m["d"], 1, "hazel_wood")
    c.set(m["l"], 4, "latex")
    c.set(m["h"], 5, "latex")
    return c, None


def salt_crust(seed=1710):
    """Flat, pale salt plates separated by narrow, irregular cracks."""
    labels, border = cells(seed, 8)
    c = Canvas("salt", 4)
    c.set(ALL, clumps(seed + 1, [3, 4, 5], [1, 6, 3]))
    per_unit(c, labels, seed + 2, choices=(0, 0, 0, 1))
    c.set(border, 2)
    return c, None


DESIGNS = {f.__name__: f for f in (
    salt_crust, chalk, flinty_chalk, polished_chalk, chalk_bricks, rush, coppice_stool_side, coppice_stool_top,
    coppice_shoots_1, coppice_shoots_2, coppice_shoots_3, wattle, withy, cassiterite_ore, rushlight, echo_ore, enderite_ore, mantle_seam, core_seam,
    fumarole,
    geothermal_vent, geothermal_vent_side,
    rubber_log, rubber_log_weeping, rubber_log_top, latex)}
