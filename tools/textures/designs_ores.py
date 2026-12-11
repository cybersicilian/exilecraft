"""Ores drawn as their minerals, and the five metal geodes (Ian, 2026-12-09: "let's have ore geodes and make ores look
nicer; to help make things more aesthetic"). Merged into the design table by build_families.py.

**Ore overlays.** Every placed ore is one overlay: the mineral alone on a clear ground, laid over whatever rock holds it.
Seamless Ores already draws each ore as host rock plus `seamlessores:block/<ore>_overlay` (docs/worldgen.md § Ores), so
one overlay restyles an ore in stone, deepslate, granite and every other country rock at once. Exile Core's `ore_look`
top pack ships the overlays over Seamless's own and draws the base ore blocks the same way (tools/textures/ore_models.py). Each ore is its
real mineral's habit, so ores tell apart by shape before colour:

- coal: glossy bedded lenses; iron: rusty hematite nodules in an ochre stain; copper: native copper twigs with
  malachite spots; gold: flakes in a milky quartz stringer; redstone: sharp rhomb crystals; lapis: mottled lazurite
  with pyrite and calcite flecks; diamond: octahedra in a dark kimberlite rind; emerald: hexagonal prisms in white
  calcite; zinc: amber sphalerite tetrahedra; nickel: dull bronze pentlandite grains; Nether quartz: white prisms;
  Nether gold: loose grains.

Shapes are hand-drawn ASCII ('#' the mineral, '*' a glint on it, '+' and '-' its companion minerals); `mineral` lights
each grain by vanilla's rule (top-left edge bright, bottom-right edge dark, a clumpy face) and casts a one-pixel shadow
below and right of it onto the rock, so the grain reads as set into the stone on any host.

**Geodes** (datapacks/tools/gen_ores.py § GEODES): each metal's vug is lined with its own druse and grows its own
crystals. The druse is a building stone; the crystals are what the metal comes from.
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, bevel, cells, clumps, rings, stamp

ALL = np.ones((N, N), bool)


def _down(m, n=1):
    return np.roll(m, n, 0)


def _right(m, n=1):
    return np.roll(m, n, 1)


def mineral(c: Canvas, m: np.ndarray, ramp: str, seed: int, glint: np.ndarray | None = None, shadow: bool = True):
    """Draw grains of one mineral: face clumps 2-3, top-left edge 4, bottom-right edge 1, glints 5, and a shadow (0)
    below and right of each grain where nothing else is drawn yet. Ramps have 6 shades, darkest first."""
    drawn = c.alpha > 0
    if shadow:
        sh = (_down(m) | _right(m)) & ~m & ~drawn
        c.alpha[sh] = 255
        c.set(sh, 0, ramp)
    c.alpha[m] = 255
    c.set(m, clumps(seed, [2, 3], [1, 2]), ramp)
    lit = m & (~_down(m) | ~_right(m))          # upper or left neighbour is not this mineral
    dark = m & (~np.roll(m, -1, 0) | ~np.roll(m, -1, 1)) & ~lit
    c.set(dark, 1)
    c.set(lit, 4)
    if glint is not None:
        c.set(glint & m, 5)


def overlay(art: list[str], seed: int, main: str, plus: str | None = None, minus: str | None = None) -> Canvas:
    """An ore overlay from a stamp: companions ('+', '-') first so the main mineral's shadow falls on bare rock only."""
    c = Canvas(main, 0)
    c.clear(ALL)
    s = stamp(art)
    none = np.zeros((N, N), bool)
    if plus:
        mineral(c, s.get("+", none), plus, seed + 1)
    if minus:
        mineral(c, s.get("-", none), minus, seed + 2, shadow=False)
    grain = s.get("#", none) | s.get("*", none)
    mineral(c, grain, main, seed, glint=s.get("*", none))
    return c


COAL = [
    "................",
    "................",
    "..####..........",
    ".#######*.......",
    "...#####........",
    "................",
    "..........###...",
    ".........######.",
    "........#*####..",
    "..........##....",
    "................",
    "...##...........",
    "..#####.........",
    ".####*##........",
    "...###..........",
    "................",
]
IRON = [
    "................",
    "..+.............",
    ".####...........",
    "######*.........",
    ".#####......+...",
    "..###......###..",
    "..+.......####*.",
    "..........#####.",
    "...........###..",
    "....+...........",
    "...####.........",
    "..######*.......",
    "..#######...+...",
    "...#####....##..",
    "....##.....###*.",
    "............##..",
]
COPPER = [
    "................",
    ".....#..........",
    "..#.#...........",
    "...##.#.....++..",
    "....###....+++..",
    ".....#*.....+...",
    "......##........",
    "......#.#.......",
    ".....#...#......",
    "...........#.#..",
    "..++........##..",
    ".+++.......#*...",
    "..+.......#.##..",
    "............#...",
    "................",
    "................",
]
GOLD = [
    "................",
    "..........+.....",
    ".........++#....",
    "........+++*....",
    ".......+#+......",
    "......+++.......",
    "................",
    "..##............",
    ".#*#............",
    "..#.......+.....",
    "..........++....",
    "...........+#...",
    "..........+#*+..",
    "...........+++..",
    "............+...",
    "................",
]
REDSTONE = [
    "................",
    "....#...........",
    "...###..........",
    "..##*##.........",
    "...###......#...",
    "....#......###..",
    "...........#*#..",
    "............#...",
    "................",
    "..#.............",
    ".###.....#......",
    "..#.....###.....",
    ".......##*##....",
    "........###.....",
    ".........#......",
    "................",
]
LAPIS = [
    "................",
    "..###...........",
    ".######.........",
    ".####-##........",
    "..#####......##.",
    "...####.....####",
    "....##.....##-##",
    "............###.",
    "...+............",
    "..###...........",
    ".#####-.........",
    ".######...####..",
    "..####...######.",
    "...##+...##-###.",
    "..........####..",
    "................",
]
DIAMOND = [
    "................",
    "...+#+..........",
    "..+###+.........",
    "..#*###.........",
    "..+###+.........",
    "...+#+......+#+.",
    "...........+###+",
    "...........#*##+",
    "...........+###+",
    "............+#+.",
    "................",
    "......+#+.......",
    ".....+#*#+......",
    ".....+###+......",
    "......+#+.......",
    "................",
]
EMERALD = [
    "................",
    "....#...........",
    "...###..........",
    "...#*#..........",
    "...###..........",
    "...###......#...",
    "...###.....###..",
    "..+###+....#*#..",
    ".++++++....###..",
    "...........###..",
    "..........+###+.",
    "..........+++++.",
    "................",
    "......#.........",
    ".....#*#........",
    "....++#++.......",
]
ZINC = [
    "................",
    "....#...........",
    "...##...........",
    "..#*#...........",
    ".####......#....",
    "..........##....",
    ".........#*#....",
    "........#####...",
    "................",
    "...#............",
    "..##.........#..",
    ".#*#........##..",
    "####.......#*#..",
    "..........#####.",
    "................",
    "................",
]
NICKEL = [
    "................",
    "..#.#...........",
    ".##+##..........",
    "..#+#*.....#.#..",
    "...##.....##+#..",
    "..........#+##..",
    "...........#*...",
    "................",
    "....#.#.........",
    "...##+##........",
    "....#+#*........",
    "...##.#.....#.#.",
    "...........##+..",
    "............#*#.",
    "................",
    "................",
]
NETHER_QUARTZ = [
    "................",
    "..##............",
    "..*##...........",
    "...###......##..",
    "....###.....*#..",
    ".....##....###..",
    "...........##...",
    "..........##....",
    "................",
    "....##..........",
    "....*##.....##..",
    ".....###....*##.",
    "......##.....##.",
    "................",
    "................",
    "................",
]
NETHER_GOLD = [
    "................",
    "...##...........",
    "...#*.......#...",
    "...........#*...",
    "......#.........",
    ".....##.........",
    "..........##....",
    ".#........*#....",
    "................",
    "....##..........",
    "....*#......#...",
    "............##..",
    "........#.......",
    ".......#*.......",
    "..#.............",
    "................",
]

# name -> (stamp, seed, mineral ramp, '+' ramp, '-' ramp)
TIN = [
    "................",
    "...#............",
    "..###.......#...",
    ".##*##.....###..",
    "..###.....##*#..",
    "...#.......###..",
    "............#...",
    ".....#..........",
    "....###.........",
    "...##*##........",
    "....###.....#...",
    ".....#.....###..",
    "..........##*##.",
    "..#........###..",
    ".###........#...",
    "..#.............",
]
OVERLAYS = {
    "coal": (COAL, 401, "coal", None, None),
    "iron": (IRON, 403, "limonite", "ochre_stain", None),
    "copper": (COPPER, 405, "native_copper", "malachite", None),
    "gold": (GOLD, 407, "gild", "milky_quartz", None),
    "redstone": (REDSTONE, 409, "cinnabar", None, None),
    "lapis": (LAPIS, 411, "lazurite", "milky_quartz", "gild"),
    "diamond": (DIAMOND, 413, "diamond", "kimberlite", None),
    "emerald": (EMERALD, 415, "beryl", "milky_quartz", None),
    "zinc": (ZINC, 417, "sphalerite", None, None),
    "nickel": (NICKEL, 419, "pentlandite", "pyrrhotite", None),
    "nether_quartz": (NETHER_QUARTZ, 421, "milky_quartz", None, None),
    "nether_gold": (NETHER_GOLD, 423, "gild", None, None),
    "tin": (TIN, 425, "cassiterite", None, None),   # #3129: tin stone's dark resinous grains, in every host rock
}


def ore_overlay(name: str):
    art, seed, main, plus, minus = OVERLAYS[name]
    return lambda: (overlay(art, seed, main, plus, minus), None)


# ---------------------------------------------------------------- geode druses (6-shade ramps: 0 seam .. 5 glint)

def _druse_cells(ramp: str, seed: int, count: int, glints: int) -> tuple[Canvas, np.ndarray]:
    """A crust of small crystals or bubbles: Voronoi units lit by vanilla's bevel, one glint on a few."""
    c = Canvas(ramp, 2)
    label, seams = cells(seed, count)
    c.set(label > 0, clumps(seed + 1, [2, 3], [2, 3]))
    c.set(seams, 0)
    bevel(c, label, top=+2, left=+1, bottom=-1, lo=1, hi=5)
    r = np.random.default_rng(seed + 2)
    for u in r.choice(np.unique(label[label > 0]), glints, replace=False):
        ys, xs = np.nonzero(label == u)
        k = np.argmin(xs + ys)  # the unit's top-left corner catches the light
        c.idx[ys[k], xs[k]] = 5
    return c, label


def hematite_druse(seed=431):
    """Kidney ore: botryoidal hematite, round steel-dark bubbles with a red-brown cast, each lit on its shoulder."""
    c, _ = _druse_cells("hematite", seed, 11, 6)
    return c, None


def smithsonite_druse(seed=433):
    """Smithsonite: pale blue-green botryoidal crust, the zinc geode's lining."""
    c, _ = _druse_cells("smithsonite", seed, 12, 5)
    return c, None


def cassiterite_druse(seed=435):
    """Tin geode lining: a close crust of small dark cassiterite crystals with resin glints."""
    c, _ = _druse_cells("cassiterite", seed, 20, 8)
    return c, None


def gold_quartz_druse(seed=437):
    """Gold geode lining: milky quartz points with a few gold flecks caught between them."""
    c, label = _druse_cells("milky_quartz", seed, 18, 6)
    r = np.random.default_rng(seed + 9)
    seams = label == 0
    ys, xs = np.nonzero(seams)
    for i in r.choice(len(ys), 6, replace=False):
        c.idx[ys[i], xs[i]], c.mat[ys[i], xs[i]] = int(r.choice([3, 4, 5])), "gild"
    return c, None


def malachite_druse(seed=439):
    """Malachite: green bands round two growth centres, light and dark in turn, as a polished nodule shows them."""
    c = Canvas("malachite", 2)
    d = np.minimum(rings(4.5, 5.5, 2.0), rings(12.5, 12.0, 2.0))
    d = np.minimum(d, rings(12.5 - 16, 12.0, 2.0))
    d = np.minimum(d, rings(4.5 + 16, 5.5 + 16, 2.0))
    wobble = clumps(seed, [0, 1, 2], [1, 2, 1], grain=2)  # bands wander as a real nodule's do
    band = (d * 0.8 + wobble * 0.7).astype(int) % 4
    c.set(ALL, np.array([1, 3, 2, 4])[band])
    c.set((band == 3) & (clumps(seed + 1, [0, 1], [4, 1], grain=1) == 1), 5)
    return c, None


# ---------------------------------------------------------------- geode crystals (cross model, foot on row 15)
# 'k' rim on the shadow side, 'd' shadowed face, 'c' mid face, 'h' lit face, 'g' glint.

HEMATITE_ROSE = [  # an iron rose: thin steel blades fanned from one foot
    "................",
    "................",
    "................",
    "................",
    "......hk........",
    "...hk.hck..hk...",
    "...hck.hck.hck..",
    "....hckhcdhcd...",
    "..hk.hchcdcd.hk.",
    "..hcd.hhgdcd.hc.",
    "...hcdhhccdcdcd.",
    "....hchhcdccdd..",
    ".....hhhcdcdd...",
    "......hhccdd....",
    "......khcddk....",
    ".......kddk.....",
]
NATIVE_COPPER = [  # dendritic copper: branching twigs, each lit on its left
    "................",
    "................",
    "......h.........",
    ".....hk...h.....",
    "..h...hk.hk.....",
    "..hk..hc.h...h..",
    "...hk.hchk..hk..",
    "....hkhck..hk...",
    ".h...hhc..hck...",
    ".hk...hck.hc....",
    "..hk..hcghk..h..",
    "...hc.hcdk..hk..",
    "....hchcd..hk...",
    ".....hhcdkhck...",
    "......hcdhck....",
    "......kddkk.....",
]
WIRE_GOLD = [  # crystalline gold: bent wires and a few flat leaves on a quartz foot
    "................",
    "................",
    "........h.......",
    "....h...hc......",
    "....hc...hc..h..",
    ".....hc..hc.hc..",
    "..hg..hc.hc.hc..",
    "..hcc.hc.hchc...",
    "...hcd.hchcc....",
    "....hc.hcgc..h..",
    ".....hchcc..hc..",
    "..h...hhc..hc...",
    "..hc..hcd.hc....",
    "...hchqqqqhc....",
    "....qqQQqqqq....",
    "...qqQqqqqqqq...",
]
CASSITERITE_CLUSTER = [  # stubby tetragonal prisms with pyramid tips, one knee twin
    "................",
    "................",
    "................",
    "................",
    "................",
    ".........hk.....",
    "....hk..hcdk....",
    "...hcdk.hcdk....",
    "...hgdk.hgdk.hk.",
    "...hcdk.hcdkhcdk",
    "...hcdkhcdk.hcdk",
    "....hcdhcdk.hcdk",
    ".....hchcdkhcdk.",
    "......hhcdkhcdk.",
    ".....khhcddcdk..",
    "......kkdddkk...",
]
SPHALERITE_CLUSTER = [  # resin-amber tetrahedra: triangles, each lit on its left face
    "................",
    "................",
    "................",
    "................",
    "................",
    "........h.......",
    ".......hck......",
    "......hgcdk.....",
    "..h..hcccddk.h..",
    ".hck.hhcccdkhck.",
    "hgcdkhccccddcdk.",
    "hccddk.hk.hccdk.",
    ".hcdkhck..hgcddk",
    "..hkhgcdk.hccdk.",
    "...hcccddkhcdk..",
    "....kkddddkkk...",
]


def _cluster(art: list[str], ramp: str, foot_ramp: str | None = None) -> Canvas:
    c = Canvas(ramp, 0)
    m = stamp(art)
    keys = ("k", "d", "c", "h", "g", "q", "Q")
    drawn = np.zeros((N, N), bool)
    for k in keys:
        drawn |= m.get(k, drawn & False)
    c.clear(~drawn)
    for k, shade in (("k", 0), ("d", 1), ("c", 3), ("h", 4), ("g", 5)):
        if k in m:
            c.set(m[k], shade)
    for k, shade in (("q", 2), ("Q", 4)):
        if k in m:
            c.set(m[k], shade, foot_ramp)
    return c


DESIGNS = {f"{name}_overlay": ore_overlay(name) for name in OVERLAYS}
DESIGNS.update({
    "hematite_druse": hematite_druse,
    "malachite_druse": malachite_druse,
    "gold_quartz_druse": gold_quartz_druse,
    "cassiterite_druse": cassiterite_druse,
    "smithsonite_druse": smithsonite_druse,
    "hematite_rose": lambda: (_cluster(HEMATITE_ROSE, "hematite"), None),
    "native_copper": lambda: (_cluster(NATIVE_COPPER, "native_copper"), None),
    "wire_gold": lambda: (_cluster(WIRE_GOLD, "gild", "milky_quartz"), None),
    "cassiterite_cluster": lambda: (_cluster(CASSITERITE_CLUSTER, "cassiterite"), None),
    "sphalerite_cluster": lambda: (_cluster(SPHALERITE_CLUSTER, "sphalerite"), None),
})
