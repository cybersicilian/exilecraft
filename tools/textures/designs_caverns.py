"""Larvikite ("Blue Pearl Granite") and Marble, the stones of the Larvikite Caverns and Marble Galleries.

Drawn with pixel_style by vanilla's construction rules (no recolours of vanilla textures):
- Larvikite: a coarse midnight-blue plutonic granitoid of interlocking tabular feldspar phenocrysts (`cells` + `clumps`)
  whose cleavage planes catch the top-left light and flash electric cyan-blue labradorescence (`schiller`). Its rich
  vein stone (`schiller_larvikite`) carries an animated emissive glow mask where schiller laths breach the matrix.
- Marble: warm classical Pentelic/Carrara marble crossed by seamless wandering mineral veins (`marble_vein`), dressed
  into isodomic ashlar, coffered chequer tiles, imbrex-and-tegula roof tiles, fluted Doric columns with gilded necking,
  and a gilded Greek meander relief.

Ramps (families.json & palette.json):
  larvikite (7), schiller (6), marble (7), marble_vein (5), gild (6), brass (7), moss (5).
"""
from __future__ import annotations

import numpy as np

from designs import masonry, slab_frame
from pixel_style import N, Canvas, bevel, cells, clumps, courses, crack, grid, path, per_unit, rings, rng, stamp, streaks

ALL = np.ones((N, N), bool)


# ================================================================ LARVIKITE

def _larvikite_matrix(seed: int, schiller_share: int = 16) -> Canvas:
    """Coarse interlocking plutonic feldspar phenocrysts in midnight blue, with occasional angled cyan schiller glints."""
    label, border = cells(seed, 14)
    c = Canvas("larvikite", 3)
    c.set(ALL, clumps(seed + 1, [2, 3, 4, 5], [2, 5, 4, 1]))
    per_unit(c, label, seed + 2)
    # Dark augite/biotite interstitial pockets along crystal junctions
    dark = border & (clumps(seed + 3, [0, 1], [3, 2]) == 1)
    c.set(dark, clumps(seed + 4, [1, 2], [2, 3]))
    # Cleavage glints on select feldspar crystals facing the top-left light
    r = rng(seed + 5)
    for u in np.unique(label):
        if int(r.integers(0, schiller_share)) == 0:
            m = (label == u) & ~dark
            ys, xs = np.nonzero(m)
            if len(ys) >= 2:
                k = int(np.argmin(ys + xs))
                y0, x0 = int(ys[k]), int(xs[k])
                c.mat[y0, x0], c.idx[y0, x0] = "schiller", 4
                if x0 + 1 < N and m[y0, x0 + 1]:
                    c.mat[y0, x0 + 1], c.idx[y0, x0 + 1] = "schiller", 2
    return c


def larvikite(seed=4101):
    return _larvikite_matrix(seed, schiller_share=5), None


def schiller_larvikite(seed=4102):
    """Rich schiller-veined larvikite: bright labradorescent feldspar laths that shimmer in the dark."""
    c = _larvikite_matrix(seed, schiller_share=4)
    laths = (
        path([(2, 3), (4, 4), (5, 6)])
        | path([(10, 2), (12, 3), (13, 5)])
        | path([(4, 11), (6, 12), (8, 13)])
        | path([(11, 10), (13, 12)])
    )
    c.set(laths, clumps(seed + 9, [2, 3, 4], [2, 3, 2]), "schiller")
    cores = np.zeros((N, N), bool)
    for x, y in ((3, 3), (11, 2), (6, 12), (12, 11)):
        cores[y, x] = True
    c.set(cores, 4, "schiller")
    glow = c.mat == "schiller"
    # Rim the dark stone just above/left of the laths so they sit inside crystal sockets
    rim = (np.roll(laths, -1, 0) | np.roll(laths, -1, 1)) & ~glow
    c.set(rim, 1, "larvikite")
    return c, glow


def cobbled_larvikite(seed=4110):
    label, border = cells(seed, 10)
    c = Canvas("larvikite", 3)
    c.set(ALL, clumps(seed + 1, [3, 4, 5], [3, 5, 2]))
    per_unit(c, label, seed + 7)
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=2, hi=6)
    c.set(border, clumps(seed + 3, [0, 1], [3, 4]))
    return c, None


def polished_larvikite(seed=4120):
    """Dressed Blue Pearl slab: smooth dark stone with tabular crystal sheen and subtle schiller eyes."""
    c = _larvikite_matrix(seed, schiller_share=5)
    c.idx = np.where(c.mat == "larvikite", np.clip(c.idx + 1, 3, 5), c.idx)
    slab_frame(c)
    c.mat[0, :], c.mat[:, 0], c.mat[N - 1, :], c.mat[:, N - 1] = "larvikite", "larvikite", "larvikite", "larvikite"
    return c, None


LARVIKITE_BRICKS = [(4, [8, 8], 0), (4, [8, 8], 4), (4, [8, 8], 0), (4, [8, 8], 4)]


def _larvikite_bricks_base(seed: int) -> Canvas:
    c, label, joint = masonry("larvikite", LARVIKITE_BRICKS, seed)
    # Subtle schiller mineral fleck in two bricks so the masonry still reads as Blue Pearl granite
    for x, y in ((3, 2), (11, 10)):
        if not joint[y, x]:
            c.mat[y, x], c.idx[y, x] = "schiller", 3
    return c


def larvikite_bricks(seed=4130):
    return _larvikite_bricks_base(seed), None


def cracked_larvikite_bricks(seed=4130):
    c = _larvikite_bricks_base(seed)
    crack(c, [(2, 0), (3, 2), (5, 3)], groove=0)
    crack(c, [(11, 8), (12, 10), (14, 11)], groove=0)
    crack(c, [(5, 12), (4, 14)], groove=0)
    return c, None


def mossy_larvikite_bricks(seed=4130):
    c = _larvikite_bricks_base(seed)
    _, joint = courses(LARVIKITE_BRICKS)
    near = joint | np.roll(joint, 1, 0) | np.roll(joint, -1, 1)
    grow = (clumps(seed + 11, [0, 1], [3, 2], grain=2) == 1) & near
    c.set(grow, clumps(seed + 12, [1, 2, 3, 4], [2, 3, 3, 1]), "moss")
    c.set(grow & joint & ~np.roll(grow, 1, 0), 0, "moss")
    return c, None


def larvikite_tiles(seed=4140):
    """Bevelled 8x8 dark stone tiles pinned at their four-way crossings with schiller studs."""
    label, joint = grid(8)
    c = Canvas("larvikite", 3)
    c.set(~joint, clumps(seed, [3, 4, 5], [2, 6, 2]))
    per_unit(c, label, seed + 5)
    bevel(c, label, lo=2, hi=6)
    c.set(joint, clumps(seed + 2, [0, 1], [3, 4]))
    for x, y in ((0, 0), (8, 8)):
        c.mat[y, x], c.idx[y, x] = "schiller", 3
    return c, None


LARVIKITE_SLATES = [(4, [5, 6, 5], 0), (4, [6, 5, 5], 3), (4, [5, 5, 6], 1), (4, [5, 6, 5], 4)]


def larvikite_shingles(seed=4150):
    c, _, joint = masonry("larvikite", LARVIKITE_SLATES, seed, faces=(3, 4, 5), weights=(3, 5, 2))
    under = np.roll(joint, -1, 0) & ~joint
    c.shift(under, -1, 2)
    return c, None


def larvikite_pillar(seed=4160):
    """Monolithic dark stone shaft with deep twin channels and a schiller-set collar band."""
    c = Canvas("larvikite", 4)
    c.set(ALL, streaks(seed, 0, [3, 4, 5], [2, 5, 2], run=(4, 9)))
    for x in (3, 7, 11, 15):
        c.idx[2:14, x] = 1
        c.idx[2:14, (x - 1) % N] = 5
        c.idx[2:14, (x + 1) % N] = 2
    c.idx[0, :] = 6
    c.idx[1, :] = 2
    c.idx[14, :] = 5
    c.idx[15, :] = 0
    # Narrow schiller inlay points on the upper and lower necking
    for x in (1, 5, 9, 13):
        c.mat[1, x], c.idx[1, x] = "schiller", 3
        c.mat[14, x], c.idx[14, x] = "schiller", 2
    return c, None


def larvikite_pillar_top(seed=4161):
    c = Canvas("larvikite", 4)
    c.set(ALL, clumps(seed, [3, 4, 5], [2, 5, 2]))
    slab_frame(c)
    c.idx[2, 2:14] = 2
    c.idx[2:14, 2] = 2
    c.idx[13, 2:14] = 5
    c.idx[2:14, 13] = 5
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        c.mat[y, x], c.idx[y, x] = "schiller", 3
    return c, None


GOLEM_EYE = [
    "................",
    "................",
    "..bbbbbbbbbbbb..",
    "..b..........b..",
    "..b...rrrr...b..",
    "..b..r....r..b..",
    "..b.r..ss..r.b..",
    "..b.r.sSSs.r.b..",
    "..b.r.sSSs.r.b..",
    "..b.r..ss..r.b..",
    "..b..r....r..b..",
    "..b...rrrr...b..",
    "..b..........b..",
    "..bbbbbbbbbbbb..",
    "................",
    "................",
]


def chiseled_larvikite(seed=4170):
    """Carved golem-core relief: a sunk panel framing a bevelled stone diamond around a schiller eye."""
    c, _ = polished_larvikite(seed)
    m = stamp(GOLEM_EYE)
    field = np.zeros((N, N), bool)
    field[3:13, 3:13] = True
    c.set(field, clumps(seed + 1, [2, 3], [3, 2]), "larvikite")
    c.set(m["b"], 1, "larvikite")
    c.idx[13, 2:14] = 5
    c.idx[2:14, 13] = 5
    c.set(m["r"], 5, "larvikite")
    c.set(m["r"] & ~np.roll(m["r"], 1, 1), 6, "larvikite")
    c.set(m["s"], 2, "schiller")
    c.set(m["S"], 4, "schiller")
    return c, None


def cut_larvikite(seed=4180):
    c, _, _ = masonry("larvikite", [(8, [16], 0), (8, [16], 8)], seed, faces=(3, 4, 5), weights=(2, 5, 3))
    return c, None


# ================================================================ MARBLE

def _marble_vein_mask(seed: int, phase_x: int = 0, phase_y: int = 0) -> tuple[np.ndarray, np.ndarray]:
    """Seamless periodic diagonal mineral veins (primary and fine secondary) across a 16x16 marble tile."""
    y, x = np.mgrid[0:N, 0:N]
    xx = (x + phase_x) % N
    yy = (y + phase_y) % N
    # Periodic wave (2*pi/N harmonics) so opposite edges match pixel for pixel
    w1 = np.sin(2 * np.pi * (xx + yy) / N + 0.4) + 0.45 * np.sin(2 * np.pi * (2 * xx - yy) / N + 1.1)
    noise = (clumps(seed, [0, 1, 2], [1, 2, 1]) - 1) * 0.22
    v = w1 + noise
    main = np.abs(v - 0.55) < 0.22
    wisps = (np.abs(v + 0.65) < 0.18) & (clumps(seed + 3, [0, 1], [2, 3]) == 1)
    return main, wisps


def _veined_marble(seed: int, base_faces=(3, 4, 5), weights=(1, 5, 3)) -> Canvas:
    c = Canvas("marble", 4)
    c.set(ALL, clumps(seed, list(base_faces), list(weights), grain=2))
    main, wisps = _marble_vein_mask(seed + 1)
    c.set(wisps, clumps(seed + 4, [2, 3], [2, 3]), "marble_vein")
    c.set(main, clumps(seed + 5, [1, 2], [2, 3]), "marble_vein")
    return c


def marble(seed=4201):
    return _veined_marble(seed), None


def cobbled_marble(seed=4210):
    label, border = cells(seed, 9)
    c = Canvas("marble", 4)
    c.set(ALL, clumps(seed + 1, [3, 4, 5], [2, 5, 3]))
    r = rng(seed + 2)
    for u in np.unique(label):
        m = label == u
        main, _ = _marble_vein_mask(seed + int(u), int(r.integers(0, N)), int(r.integers(0, N)))
        c.set(m & main, 2, "marble_vein")
    per_unit(c, label, seed + 7)
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=2, hi=6)
    c.set(border, clumps(seed + 3, [0, 1], [3, 4]), "marble")
    return c, None


def polished_marble(seed=4220):
    c = _veined_marble(seed, base_faces=(4, 5, 6), weights=(2, 6, 2))
    slab_frame(c)
    c.mat[0, :], c.mat[:, 0], c.mat[N - 1, :], c.mat[:, N - 1] = "marble", "marble", "marble", "marble"
    return c, None


MARBLE_ASHLAR = [(5, [8, 8], 0), (6, [8, 8], 4), (5, [8, 8], 0)]


def _marble_bricks_base(seed: int) -> Canvas:
    c, label, joint = masonry("marble", MARBLE_ASHLAR, seed, faces=(3, 4, 5), weights=(1, 6, 3))
    main, _ = _marble_vein_mask(seed + 9)
    vein = main & ~joint & (c.idx >= 3) & (c.idx <= 5)
    c.set(vein, 3, "marble_vein")
    return c


def marble_bricks(seed=4230):
    return _marble_bricks_base(seed), None


def cracked_marble_bricks(seed=4230):
    c = _marble_bricks_base(seed)
    crack(c, [(3, 0), (4, 2), (5, 4)], groove=1)
    crack(c, [(11, 5), (10, 8), (12, 10)], groove=1)
    crack(c, [(6, 11), (5, 14)], groove=1)
    return c, None


def mossy_marble_bricks(seed=4230):
    c = _marble_bricks_base(seed)
    _, joint = courses(MARBLE_ASHLAR)
    near = joint | np.roll(joint, 1, 0) | np.roll(joint, -1, 1)
    grow = (clumps(seed + 11, [0, 1], [3, 2], grain=2) == 1) & near
    c.set(grow, clumps(seed + 12, [1, 2, 3, 4], [2, 3, 3, 1]), "moss")
    c.set(grow & joint & ~np.roll(grow, 1, 0), 0, "moss")
    return c, None


def marble_tiles(seed=4240):
    """Classical coffered pavement: alternating bright ivory and veined dove-marble squares."""
    label, joint = grid(8)
    c = Canvas("marble", 4)
    main, _ = _marble_vein_mask(seed + 6)
    for u in np.unique(label[label > 0]):
        m = label == u
        if int(u) in (1, 4):
            c.set(m, clumps(seed + int(u), [4, 5], [3, 4]))
        else:
            c.set(m, clumps(seed + int(u), [3, 4], [4, 3]))
            c.set(m & main, 2, "marble_vein")
    bevel(c, label, lo=2, hi=6)
    c.set(joint, clumps(seed + 3, [0, 1], [2, 5]), "marble")
    return c, None


def marble_shingles(seed=4250):
    """Classical Greco-Roman imbrex-and-tegula roof tiles: broad pan courses under narrow vertical ridge rolls."""
    c = Canvas("marble", 4)
    c.set(ALL, clumps(seed, [3, 4, 5], [2, 5, 2]))
    # Horizontal tegula courses every 8 rows
    for y in (7, 15):
        c.idx[y, :] = 1
        c.idx[(y + 1) % N, :] = 6
    # Vertical imbrex cover-tile ridges at x = 3..4 and x = 11..12
    for rx in (3, 11):
        c.idx[:, (rx - 1) % N] = np.minimum(c.idx[:, (rx - 1) % N], 2)
        c.idx[:, rx] = 6
        c.idx[:, (rx + 1) % N] = 4
        c.idx[:, (rx + 2) % N] = 1
        for y in (7, 15):
            c.idx[y, rx:(rx + 2)] = 2
    return c, None


def marble_pillar(seed=4260):
    """Classical fluted Doric/Ionic marble shaft with gilded astragal necking rings at head and foot."""
    c = Canvas("marble", 4)
    c.set(ALL, streaks(seed, 0, [4, 5], [3, 4], run=(4, 10)))
    # Four concave vertical flutes: left edge in shadow (concave!), right edge catching top-left light, crisp arris between
    for x0 in (1, 5, 9, 13):
        c.idx[2:14, x0] = 2
        c.idx[2:14, x0 + 1] = 4
        c.idx[2:14, x0 + 2] = 5
        c.idx[2:14, (x0 + 3) % N] = 6
    # Abacus/base fillets and gilded astragal bead-and-reel band
    c.idx[0, :] = 6
    c.set(path([(0, 1), (15, 1)]), clumps(seed + 2, [2, 3, 4], [2, 4, 2]), "gild")
    c.set(path([(0, 14), (15, 14)]), clumps(seed + 3, [1, 2, 3], [2, 4, 2]), "gild")
    c.idx[15, :] = 1
    return c, None


def marble_pillar_top(seed=4261):
    """Fluted column drum inscribed inside a square marble abacus with a gilded inner ring."""
    c = Canvas("marble", 4)
    c.set(ALL, clumps(seed, [4, 5], [3, 3]))
    d = rings(7.5, 7.5, p=2)
    c.set((d >= 5.2) & (d < 6.4), clumps(seed + 2, [2, 3, 4], [2, 4, 2]), "gild")
    c.set(d < 5.2, clumps(seed + 3, [4, 5], [2, 4]), "marble")
    c.set(d < 1.3, 2, "marble")
    slab_frame(c)
    c.mat[0, :], c.mat[:, 0], c.mat[N - 1, :], c.mat[:, N - 1] = "marble", "marble", "marble", "marble"
    return c, None


GREEK_MEANDER = [
    "................",
    ".gggggggggggggg.",
    ".g............g.",
    ".g.mmmm..mmmm.g.",
    ".g.m..m..m..m.g.",
    ".g.m.mm..m.mm.g.",
    ".g.m.....m....g.",
    ".g.mmmmmmm.mm.g.",
    ".g..gg....gg..g.",
    ".g.mmmm..mmmm.g.",
    ".g.m..m..m..m.g.",
    ".g.m.mm..m.mm.g.",
    ".g.m.....m....g.",
    ".g............g.",
    ".gggggggggggggg.",
    "................",
]


def chiseled_marble(seed=4270):
    """Classical carved marble panel with a gilded border and raised Greek-key meander frieze."""
    c, _ = polished_marble(seed)
    m = stamp(GREEK_MEANDER)
    field = np.zeros((N, N), bool)
    field[2:14, 2:14] = True
    c.set(field, clumps(seed + 2, [2, 3], [3, 2]), "marble")
    c.set(m["g"], clumps(seed + 3, [2, 3, 4], [2, 4, 2]), "gild")
    c.set(m["m"], 5, "marble")
    c.set(m["m"] & ~np.roll(m["m"], 1, 1), 6, "marble")
    shadow = np.roll(np.roll(m["m"], 1, 0), 1, 1) & field & ~m["m"] & ~m["g"]
    c.set(shadow, 1, "marble")
    return c, None


def cut_marble(seed=4280):
    c, _, joint = masonry("marble", [(8, [16], 0), (8, [16], 8)], seed, faces=(4, 5), weights=(3, 4))
    main, _ = _marble_vein_mask(seed + 4)
    c.set(main & ~joint, 3, "marble_vein")
    return c, None


DESIGNS = {f.__name__: f for f in (
    larvikite, schiller_larvikite, cobbled_larvikite, polished_larvikite, larvikite_bricks,
    cracked_larvikite_bricks, mossy_larvikite_bricks, larvikite_tiles, larvikite_shingles,
    larvikite_pillar, larvikite_pillar_top, chiseled_larvikite, cut_larvikite,
    marble, cobbled_marble, polished_marble, marble_bricks,
    cracked_marble_bricks, mossy_marble_bricks, marble_tiles, marble_shingles,
    marble_pillar, marble_pillar_top, chiseled_marble, cut_marble,
)}
