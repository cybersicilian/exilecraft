"""Ores drawn as their minerals, and the five metal geodes (Ian, 2026-12-09: "let's have ore geodes and make ores look
nicer; to help make things more aesthetic"). Merged into the design table by build_families.py.

**Ore overlays.** Every placed ore is one overlay: the mineral alone on a clear ground, laid over whatever rock holds it.
Seamless Ores already draws each ore as host rock plus `seamlessores:block/<ore>_overlay` (docs/worldgen.md § Ores), so
one overlay restyles an ore in stone, deepslate, granite and every other country rock at once. Exile Core's `ore_look`
top pack ships the overlays over Seamless's own and draws the base ore blocks the same way (tools/textures/ore_models.py).

**Vanilla's grammar (redrawn 2026-12-10).** The first pass drew two or three big hand-stamped shapes per face with an
outline and a cast shadow, and in game they read as stickers (Ian: "oh good lord, the ores look like shit"). Each ore is
now vanilla's kind of face, drawn by `ore_grains.py`: six to nine small rounded grains spread evenly, lit inside
themselves from the top-left, sunk into the rock by their own dark lower rim, with no outline. The mineral shows in
the colour, the grain's habit (coal's bedded lenses, emerald's upright prisms, lapis's larger lumps) and a companion
speckled through it: rust on iron's siderite, malachite patina on copper, quartz in gold, pyrite in lapis,
pyrrhotite in nickel. The look was picked best of three (rough edges and shade jitter, smooth, rougher and denser),
judged beside vanilla on stone and deepslate.

**Geodes** (datapacks/tools/gen_ores.py § GEODES): each metal's vug is lined with its own druse and grows its own
crystals. The druse is a building stone; the crystals are what the metal comes from.
"""
from __future__ import annotations

import numpy as np

from ore_grains import grains, paint, speckle
from pixel_style import N, Canvas, bevel, cells, clumps, rings, stamp

ALL = np.ones((N, N), bool)

# name -> grain habit (ore_grains.grains), main ramp, paint options, companions speckled in: (ramp, share, shade)
OVERLAYS = {
    "coal": dict(seed=401, main="coal", habit=dict(radius=(1.2, 2.0), stretch=(0.8, 1.3), glint=1.0),
                 lift=1, rim=0),
    "iron": dict(seed=403, main="siderite", habit=dict(radius=(1.2, 2.0)), rim=0, companions=[("ochre_stain", 0.2, 3)]),
    "copper": dict(seed=405, main="native_copper", habit=dict(radius=(1.2, 2.0)), companions=[("malachite", 0.2, 3)]),
    "gold": dict(seed=407, main="gild", habit=dict(count=8, radius=(1.0, 1.7), glint=0.8),
                 companions=[("milky_quartz", 0.12, 4)]),
    "redstone": dict(seed=409, main="cinnabar", habit=dict(count=8, radius=(1.0, 1.8), glint=0.8)),
    "lapis": dict(seed=411, main="lazurite", habit=dict(radius=(1.3, 2.1), glint=0.3), companions=[("gild", 0.05, 4)]),
    "diamond": dict(seed=413, main="diamond", habit=dict(count=8, radius=(1.0, 1.7), glint=0.9)),
    "emerald": dict(seed=415, main="beryl", habit=dict(radius=(0.9, 1.5), stretch=(1.4, 0.8), glint=0.9)),
    "zinc": dict(seed=417, main="sphalerite", habit=dict(count=8, radius=(1.0, 1.8), glint=0.7)),
    "nickel": dict(seed=419, main="pentlandite", habit=dict(radius=(1.1, 1.9), glint=0.8), lift=-1, rim=0, companions=[("pyrrhotite", 0.25, 2)]),
    "nether_quartz": dict(seed=421, main="milky_quartz", habit=dict(count=8, radius=(0.9, 1.6), stretch=(0.8, 1.3))),
    "nether_gold": dict(seed=423, main="gild", habit=dict(count=9, radius=(0.8, 1.3), glint=0.7, spacing=4.0)),
    "tin": dict(seed=425, main="cassiterite", habit=dict(radius=(1.1, 1.9), glint=0.7), lift=1, rim=0),  # #3129: every host
}


def ore_face(name: str) -> Canvas:
    """One ore's overlay: its grains on a clear ground."""
    o = OVERLAYS[name]
    c = Canvas(o["main"], 0)
    c.clear(ALL)
    g = grains(o["seed"], **o["habit"])
    paint(c, g, o["main"], o["seed"] + 1, lift=o.get("lift", 0), rim=o.get("rim", 1))
    for i, (ramp, share, shade) in enumerate(o.get("companions", [])):
        speckle(c, g, ramp, share, shade, o["seed"] + 2 + i)
    return c


def ore_overlay(name: str):
    return lambda: (ore_face(name), None)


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
