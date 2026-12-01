"""The fruit woods' block and item art (pear, peach, lychee, mango, mangosteen, durian, bayberry, fig, hawthorn).

Original designs by vanilla's rules (pixel_style), the way the redwood was made, not recolours: botany drives each
wood. A trait table names each wood's bark (how the real bark breaks up), its grain (how the timber reads when
stripped or sawn), its log end (ring shape, spacing, pith, sapwood, checks), its board layout and its door metal;
shared drawing functions turn those traits into textures. Door and trapdoor motifs are in
designs_fruitwood_doors.py. Materials are `<wood>_bark` and `<wood>_wood` ramps in families.json (7 shades: 0-1
joints, 2 shadow, 3-5 faces, 6 highlight), plus peach_sap, peach_gum and mango_spalt.

Items: the door icon is the block door shrunk to an item silhouette (so it carries the wood's own motif); the sign,
hanging sign, boat and chest boat icons are the redwood item shapes in the wood's own ramps, as vanilla's are one
shape per wood. Entity sheets (boat, sign) stay recolours, being UV atlases.
"""
from __future__ import annotations

from dataclasses import dataclass
from typing import Callable

import numpy as np

from pixel_style import N, Canvas, bevel, cells, clumps, courses, edges, path, per_unit, rings, rng, stamp, streaks
from sprite_kit import dome_shade
from designs_fruitwood_doors import DOORS, Art
import designs_redwood_items as rw

ALL = np.ones((N, N), bool)
Design = Callable[[], tuple[Canvas, None]]


# ---------------------------------------------------------------- bark: how each tree's bark breaks up

def bark_plates(m: str, seed: int) -> Canvas:
    """Pear: small square plates in offset rows (alligator bark), each a lit lump between dark cracks."""
    label, joint = courses([(4, [4, 4, 4, 4], 0), (4, [4, 3, 5, 4], 2), (4, [5, 4, 4, 3], 1), (4, [3, 4, 4, 5], 3)])
    c = Canvas(m, 3)
    c.set(~joint, clumps(seed, [3, 4, 5], [2, 5, 2]))
    per_unit(c, label, seed + 1, (-1, 0, 0, 1))
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=2, hi=6)
    c.set(joint, clumps(seed + 2, [0, 1], [1, 2]))
    return c


def bark_flaking(m: str, seed: int) -> Canvas:
    """Durian: irregular plates; some have flaked off, baring pale fresh bark under the old plate's shadowed lip."""
    label, border = cells(seed, 8)
    c = Canvas(m, 3)
    c.set(ALL, clumps(seed + 1, [2, 3, 4], [2, 5, 2]))
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=1, hi=6)
    top = edges(label)[0]
    r = rng(seed + 2)
    for u in np.unique(label[label > 0]):
        if r.random() < 0.4:
            plate = label == u
            c.set(plate, clumps(seed + 3 + int(u), [4, 5, 6], [2, 4, 1]))
            c.set(plate & top, 2)
    c.set(border, clumps(seed + 4, [0, 1], [2, 1]))
    return c


def bark_segmented(m: str, seed: int, widths: list[int], seg: tuple[int, int], fissure: int, tone=(-1, 0, 1)) -> Canvas:
    """Vertical ridges (each width includes a 1 px fissure on its right) broken across into scales of seg[0]-seg[1]
    rows; each scale lit along its top and left, shadowed below, like a scale lifting off the trunk."""
    r = rng(seed)
    label = np.zeros((N, N), int)
    joint = np.zeros((N, N), bool)
    x, uid = 0, 1
    for w in widths:
        y = int(r.integers(0, N))
        for _ in range(N):
            n = int(r.integers(seg[0], seg[1] + 1))
            for dy in range(n):
                label[(y + dy) % N, x:x + w - 1] = uid
            joint[(y + n - 1) % N, x:x + w - 1] = True
            uid, y = uid + 1, y + n
            if y >= N + 16:
                break
        joint[:, x + w - 1] = True
        x += w
    label[joint] = 0
    c = Canvas(m, 3)
    c.set(~joint, streaks(seed + 1, 0, [3, 4, 5], [2, 5, 2], run=(2, 4)))
    per_unit(c, label, seed + 2, tone)
    bevel(c, label, top=+2, left=+1, bottom=-1, right=-1, lo=2, hi=6)
    c.set(joint, 1)
    c.set(joint & np.roll(joint, 1, 0) & np.roll(joint, -1, 0), fissure)
    return c


def bark_scaly(m: str, seed: int) -> Canvas:
    """Mango: three thick ridges split by long deep fissures, the ridges broken into tall scales."""
    return bark_segmented(m, seed, [5, 6, 5], (5, 7), 0, tone=(-1, 0, 0, 1))


def bark_strips(m: str, seed: int) -> Canvas:
    """Hawthorn: narrow scaly strips, and one thorn stub (a short spur casting its shadow down-right)."""
    c = bark_segmented(m, seed, [3, 4, 3, 3, 3], (4, 8), 1, tone=(-1, 0, 0, 1))
    for (x, y), s in {(10, 8): 6, (11, 8): 5, (10, 9): 4, (11, 9): 3, (12, 9): 1, (11, 10): 1, (12, 10): 1}.items():
        c.idx[y, x] = s
    return c


def lenticels(c: Canvas, spots: list[tuple[int, int, int]], dash: int, lip: int):
    """Raised breathing pores: a dash of `dash` shade with a `lip` pixel under each (their shadow)."""
    for x, y, w in spots:
        for dx in range(w):
            c.idx[y % N, (x + dx) % N] = dash
            c.idx[(y + 1) % N, (x + dx) % N] = lip


def bark_banded(m: str, seed: int) -> Canvas:
    """Peach: smooth bark with a faint horizontal sheen, lenticels in bands round the trunk, and amber gum beads."""
    c = Canvas(m, 4)
    c.set(ALL, streaks(seed, 1, [3, 4, 5], [2, 6, 2], run=(3, 8)))
    r = rng(seed + 1)
    spots = []
    for band in (1, 6, 11):
        x = int(r.integers(0, 4))
        while x < N - 1:
            w = int(r.integers(2, 5))
            spots.append((x, band + int(r.integers(0, 2)), w))
            x += w + int(r.integers(1, 3))
    lenticels(c, spots, 6, 2)
    for (x, y), s in {(11, 13): 3, (12, 13): 2, (11, 14): 2, (12, 14): 1, (3, 9): 2}.items():
        c.mat[y, x], c.idx[y, x] = "peach_gum", s
    c.idx[15, 11:13] = 2
    return c


def bark_speckled(m: str, seed: int) -> Canvas:
    """Bayberry: smooth pale bark with fine dark lenticels, each a pore under a lit rim."""
    c = Canvas(m, 4)
    c.set(ALL, clumps(seed, [3, 4, 5], [2, 6, 2]))
    r = rng(seed + 1)
    for k in range(13):
        x, y = int(r.integers(0, N)), (k * 5 + int(r.integers(0, 3))) % N
        w = 2 if k % 3 else 1
        c.idx[y, x:x + w] = 2
        c.idx[(y - 1) % N, x:x + w] = 6
    return c


def bark_mottled(m: str, seed: int) -> Canvas:
    """Lychee: smooth grey bark in soft blotches, a few short hairline seams."""
    c = Canvas(m, 4)
    c.set(ALL, clumps(seed, [2, 3, 4, 5, 6], [1, 3, 5, 3, 1], grain=3))
    for x, y, n in ((2, 3, 3), (9, 9, 2), (13, 1, 2), (5, 12, 3)):
        c.idx[y:y + n, x] = 2
        c.idx[y:y + n, (x + 1) % N] = np.maximum(c.idx[y:y + n, (x + 1) % N], 5)
    return c


def bark_sleek(m: str, seed: int) -> Canvas:
    """Mangosteen: smooth near-black bark in long low-contrast streaks, with fine horizontal checks."""
    c = Canvas(m, 4)
    c.set(ALL, streaks(seed, 0, [2, 3, 4, 5], [1, 4, 4, 1], run=(4, 10)))
    for x, y, w in ((1, 2, 3), (9, 5, 4), (4, 10, 2), (12, 13, 3), (7, 15, 2)):
        c.idx[y, x:x + w] = 0
        c.idx[(y - 1) % N, x:x + w] = 6
    return c


def bark_wrinkled(m: str, seed: int) -> Canvas:
    """Fig: elephant-skin bark, smooth and pale, folded into creases round a branch collar; each crease a dark line
    under a lit fold."""
    c = Canvas(m, 4)
    c.set(ALL, clumps(seed, [3, 4, 5], [1, 5, 3], grain=2))
    xs = np.arange(2, 14)
    for d, sign in ((2, -1), (4, -1), (3, 1), (5, 1)):  # uneven folds above and below the collar
        ys = np.round(8 + sign * (d - 0.1 * (xs - 7.5) ** 2 * (d / 4))).astype(int)
        pts = [(int(x), int(y)) for x, y in zip(xs, ys) if 0 <= y < N and abs(x - 7.5) < d + 1]
        if len(pts) > 1:
            line = path(pts)
            c.shift(np.roll(line, -1, 0) & ~line, 1, 0, 6)
            c.set(line, 3 if d > 3 else 2)
    for x, y, w in ((0, 0, 3), (12, 14, 4)):
        c.idx[y, x:x + w] = 2
        c.idx[(y - 1) % N, x:x + w] = 6
    return c


# ---------------------------------------------------------------- grain: how the timber reads, stripped or sawn

GRAIN = {  # kind -> (levels, weights, run) for streaks along the grain
    "fine": ([3, 4, 5], [1, 7, 1], (6, 14)),
    "sap": ([3, 4, 5], [2, 5, 2], (3, 8)),
    "interlocked": ([2, 3, 4, 5], [1, 4, 4, 2], (2, 5)),
    "spalted": ([3, 4, 5], [2, 5, 2], (3, 9)),
    "dense": ([2, 3, 4, 5], [2, 4, 3, 1], (2, 6)),
    "open": ([3, 4, 5], [2, 5, 3], (3, 7)),
    "figured": ([3, 4, 5], [2, 5, 2], (3, 8)),
    "soft": ([3, 4, 5], [1, 5, 3], (5, 12)),
    "even": ([3, 4, 5], [1, 6, 2], (4, 10)),
}


def grain(kind: str, seed: int, axis: int) -> np.ndarray:
    levels, weights, run = GRAIN[kind]
    f = streaks(seed, axis, levels, weights, run=run)
    if kind == "interlocked":  # bands of fibre that lean one way then the other: a ribbon stripe
        for b in range(0, N, 3):
            sl = (slice(b, b + 3), slice(None)) if axis == 0 else (slice(None), slice(b, b + 3))
            f[sl] = np.roll(f[sl], 1 if (b // 3) % 2 else -1, 1 - axis)
    return f


def marks(c: Canvas, kind: str, seed: int, axis: int, where: np.ndarray = ALL, wood: str = ""):
    """The figure each grain kind adds over its streaks."""
    r = rng(seed)
    along = (lambda a, b: (b, a)) if axis == 0 else (lambda a, b: (a, b))  # (along, across) -> (x, y)
    if kind == "spalted":  # dark zone lines wandering along the grain, a pale halo beside them
        for k in range(2 if axis == 0 else 1):
            pts, q = [], int(r.integers(2, 14))
            for a in range(0, N + 4, 4):
                pts.append(along(a, q))
                q += int(r.choice((-1, 0, 1)))
            line = path(pts) & where
            halo = (np.roll(line, 1, 1 - axis) | np.roll(line, 1, axis)) & ~line & where
            c.shift(halo, 1, 2, 6)
            c.set(line, 1 + k % 2, "mango_spalt")
    elif kind == "open":  # coarse pores: short dark dashes in lines along the grain
        for q in range(1, N, 3):
            for a in range(int(r.integers(0, 5)), N, 5):
                dash = np.zeros((N, N), bool)
                for d in range(2):
                    x, y = along((a + d) % N, q)
                    dash[y, x] = True
                c.set(dash & where, 1)
    elif kind == "even":  # quartered ray flecks: tiny pale dashes across the grain
        for _ in range(7):
            a, q = int(r.integers(0, N)), int(r.integers(0, N - 1))
            for d in range(2):
                x, y = along(a, q + d)
                if where[y, x]:
                    c.idx[y, x] = 6 if d == 0 else 5
    elif kind == "figured":  # a flat-sawn cathedral: nested arches of latewood
        for k, depth in enumerate((3, 5)):
            pts = [along(int(round(8 - depth + 0.25 * (q - 7.5) ** 2)), q) for q in range(2, 14)]
            c.set(path([p for p in pts if 0 <= min(p) and max(p) < N]) & where, 2)
    elif kind == "sap" and wood:  # short heartwood streaks showing through the pale sapwood
        for q, a0, n in ((3, 2, 6), (11, 9, 5), (7, 12, 3)):
            pts = [along((a0 + i) % N, q + (i > n // 2)) for i in range(n)]
            for x, y in pts:
                if where[y, x]:
                    c.mat[y, x], c.idx[y, x] = wood, 4


def stripped(t: "Wood", seed: int) -> Canvas:
    m = "peach_sap" if t.grain == "sap" else t.wood
    c = Canvas(m, 4)
    c.set(ALL, grain(t.grain, seed, 0))
    marks(c, t.grain, seed + 1, 0, wood=t.wood)
    if t.grain in ("fine", "interlocked", "dense", "soft"):  # a faint wandering seam or two
        r = rng(seed + 2)
        for x in ((5, 12) if t.grain != "fine" else (9,)):
            for y in range(N):
                c.idx[y, x % N] = 2 if t.grain != "fine" else 3
                if r.random() < (0.35 if t.grain == "interlocked" else 0.12):
                    x += int(r.choice((-1, 1)))
    return c


# ---------------------------------------------------------------- log ends

@dataclass(frozen=True)
class End:
    p: float = 2.5            # ring shape: 2 round, larger squarer
    spacing: float = 1.0      # ring width in px
    shades: tuple[int, int] = (3, 5)
    centre: tuple[float, float] = (7.5, 7.5)
    rim: float = 6.6          # bark (or cut edge) from this distance out
    lobes: float = 0.0        # fluted trunk: the rim wavers by this much, three times round
    sap: float = 0.0          # a pale sapwood band this wide inside the rim
    check: bool = False       # a radial drying check from the pith
    rays: bool = False        # coarse rays from the pith


def log_end(t: "Wood", seed: int, bark: bool) -> Canvas:
    e = t.end
    cx, cy = e.centre
    d = rings(cx, cy, p=e.p)
    y, x = np.mgrid[0:N, 0:N]
    rim = e.rim + e.lobes * np.cos(3 * np.arctan2(y - cy, x - cx))
    c = Canvas(t.wood, 3)
    c.set(ALL, np.where(np.floor(d / e.spacing).astype(int) % 2 == 0, e.shades[1], e.shades[0]))
    c.shift(d < 2.5, -1, 1)
    c.set(d < 0.8, 1)
    c.shift(clumps(seed, [0, 1], [7, 1]) == 1, -1, 1)
    if e.rays:
        ang = np.arctan2(y - cy, x - cx)
        for a0 in np.linspace(-np.pi, np.pi, 7)[:-1] + 0.3:
            ray = (np.abs(np.angle(np.exp(1j * (ang - a0)))) * d < 0.5) & (d > 1.5) & (d < rim - 0.5)
            c.set(ray & (clumps(seed + 5, [0, 1], [1, 2], grain=0) == 1), 2)
    if e.check:
        c.set(path([(int(cx), int(cy)), (int(cx) + 2, int(cy) - 2), (int(cx) + 5, int(cy) - 4)]) & (d < rim), 0)
    if t.grain == "spalted":
        c.set(path([(2, 5), (5, 6), (8, 9), (11, 9), (14, 12)]) & (d < rim), 1, "mango_spalt")
    if e.sap:
        band = (d >= rim - e.sap) & (d < rim)
        c.set(band, np.where(np.floor(d).astype(int) % 2 == 0, 4, 3), "peach_sap")
    outer = d >= rim
    if bark:
        c.set(outer, clumps(seed + 1, [2, 3, 4], [2, 4, 2]), t.bark)
        c.set(outer & (clumps(seed + 2, [0, 1], [6, 1], grain=0) == 1), 1)
    else:
        c.set(outer, 2, "peach_sap" if e.sap else t.wood)
    return c


# ---------------------------------------------------------------- planks

def planks(t: "Wood", seed: int) -> Canvas:
    label, joint = courses(t.boards)
    c = Canvas(t.wood, 1)
    c.set(~joint, grain(t.grain, seed, 1))
    marks(c, t.grain, seed + 1, 1, ~joint, wood=t.wood)
    per_unit(c, label, seed + 2, choices=(-1, 0, 1))
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=2, hi=6)
    if t.grain == "sap":  # some boards keep a strip of pale sapwood along their top edge
        top = edges(label)[0]
        for u in np.unique(label[label > 0])[::2]:
            c.set(top & (label == u), 4, "peach_sap")
            c.set(np.roll(top & (label == u), 1, 0) & (label == u), 3, "peach_sap")
    c.set(joint, 1)
    if t.pegs:  # treenails: a dark peg near each board's end, the wood above it catching the light
        right = edges(label)[3]
        for u in np.unique(label[label > 0]):
            ys, xs = np.nonzero(right & (label == u))
            if len(ys):
                y0 = int(np.sort(ys)[len(ys) // 2])
                x0 = int(xs[ys == y0][0]) - 1
                c.idx[y0, x0 % N] = 1
                c.idx[(y0 - 1) % N, x0 % N] = 5
    if t.knot:
        kx, ky = t.knot
        k = rings(kx, ky, p=2) < 1.6
        c.set(k, 2)
        c.set(rings(kx, ky, p=2) < 0.8, 1)
        c.shift(np.roll(k, 1, 0) & ~k & ~joint, 1, 2, 6)
    return c


# ---------------------------------------------------------------- doors, trapdoors and the door item

def joinery(art: Art, t: "Wood", seed: int, wrap: bool, sap: str) -> Canvas:
    """designs.framed generalised: any wood and metal, sapwood pieces, carved grooves ('c'), studs and bars ('i')."""
    masks = stamp(art)
    levels, weights, run = GRAIN[t.grain]
    c = Canvas(t.wood, 4)
    label = np.zeros((N, N), int)
    for i, (ch, m) in enumerate(sorted(masks.items())):
        if ch in "hkic":
            continue
        ys, xs = np.nonzero(m)
        axis = 0 if np.ptp(ys) > np.ptp(xs) else 1
        c.set(m, streaks(seed + i, axis, levels, weights, run=(run[0], min(run[1], 7))),
              "peach_sap" if ch in sap else t.wood)
        label[m] = i + 1
    bevel(c, label, top=+1, left=+1, bottom=-2, right=-1, lo=1, hi=6, wrap=wrap)
    c.clear(np.array([[ch == "." for ch in row] for row in art]))
    if "c" in masks:  # a carved line: its floor in shadow, the wall below it catching the light
        g = masks["c"]
        c.set(g, 1)
        c.shift(np.roll(g, 1, 0) & ~g & (label > 0), 1, 2, 6)
    for ch, shades in (("h", (1, 3)), ("k", (2, 4)), ("i", (2, 4))):
        if ch in masks:
            m = masks[ch]
            c.set(m, np.where(np.roll(m, 1, 0), shades[0], shades[1]), t.metal)
    return c


def door_item(t: "Wood", seed: int) -> Canvas:
    """The block door (16x32) shrunk onto a 10x16 item silhouette: each item pixel takes the most telling thing in
    its patch (metal, then an opening, then a groove, else wood), shaded as one lit slab with the openings dark."""
    art, _, sap = DOORS[t.name]
    xb = np.linspace(0, 16, 11).astype(int)
    pick = [["" for _ in range(10)] for _ in range(N)]
    for j in range(N):
        for i in range(10):
            patch = [art[2 * j + dy][x] for dy in (0, 1) for x in range(xb[i], xb[i + 1])]
            for want in ("hki", ".", "c"):
                hit = [ch for ch in patch if ch in want]
                if hit and (want != "." or len(hit) * 2 >= len(patch)):
                    pick[j][i] = hit[0]
                    break
            else:
                pick[j][i] = max(set(patch), key=patch.count)
    c = Canvas(t.wood, 0)
    c.alpha[:] = 0
    body = np.zeros((N, N), bool)
    body[:, 3:13] = True
    dome_shade(c, body, t.wood, seed, shades=(0, 6), flat=0.6)
    for j in range(N):
        for i in range(10):
            ch, x = pick[j][i], i + 3
            if ch == ".":
                c.idx[j, x] = 1
            elif ch == "c":
                c.idx[j, x] = 2
            elif ch in "hki":
                c.mat[j, x], c.idx[j, x] = t.metal, 2 if ch == "h" else 3
            elif ch in sap:
                c.mat[j, x] = "peach_sap"
    return c


def renamed(c: Canvas, t: "Wood") -> Canvas:
    """Redwood item shapes, in this wood's ramps."""
    c.mat[c.mat == "wood"] = t.wood
    c.mat[c.mat == "bark"] = t.bark
    return c


# ---------------------------------------------------------------- the woods

@dataclass(frozen=True)
class Wood:
    name: str
    seed: int
    bark_fn: Callable[[str, int], Canvas]
    grain: str
    end: End
    boards: list
    metal: str = "iron"
    pegs: bool = False
    knot: tuple[float, float] | None = None

    @property
    def bark(self) -> str:
        return f"{self.name}_bark"

    @property
    def wood(self) -> str:
        return f"{self.name}_wood"


WOODS = [
    Wood("pear", 401, bark_plates, "fine", End(p=3.2, shades=(3, 4), rim=6.9),
         [(4, [9, 7], 2), (4, [16], 10), (4, [7, 9], 5), (4, [16], 13)], metal="brass"),
    Wood("peach", 421, bark_banded, "sap", End(p=3.4, spacing=1.5, rim=7.1, sap=1.6),
         [(4, [16], 6), (4, [10, 6], 1), (4, [16], 12), (4, [6, 10], 9)], metal="copper"),
    Wood("lychee", 441, bark_mottled, "interlocked", End(p=3.0, rim=7.1),
         [(3, [16], 4), (3, [16], 12), (3, [16], 1), (3, [16], 9), (4, [16], 6)]),
    Wood("mango", 461, bark_scaly, "spalted", End(p=3.6, spacing=2.0, rim=6.3),
         [(5, [16], 3), (5, [16], 11), (6, [16], 7)]),
    Wood("mangosteen", 481, bark_sleek, "dense", End(p=3.2, shades=(2, 4), rim=7.1, check=True),
         [(4, [8, 8], 0), (4, [8, 8], 4), (4, [8, 8], 2), (4, [8, 8], 6)], pegs=True),
    Wood("durian", 501, bark_flaking, "open", End(p=3.2, spacing=2.0, rim=6.8, rays=True),
         [(4, [16], 2), (4, [16], 9), (4, [16], 14), (4, [16], 5)], metal="brass"),
    Wood("bayberry", 521, bark_speckled, "figured", End(p=4.0, rim=7.1),
         [(4, [16], 7), (4, [11, 5], 3), (4, [16], 12), (4, [5, 11], 0)], knot=(11.5, 9.5)),
    Wood("fig", 541, bark_wrinkled, "soft", End(p=2.8, spacing=2.5, shades=(3, 5), centre=(7.0, 8.5), rim=7.3),
         [(6, [16], 4), (5, [16], 11), (5, [16], 8)], metal="brass"),
    Wood("hawthorn", 561, bark_strips, "even", End(p=3.4, centre=(8.5, 7.0), rim=6.6, lobes=0.6),
         [(4, [5, 6, 5], 0), (4, [6, 5, 5], 3), (4, [5, 5, 6], 2), (4, [6, 5, 5], 5)]),
]


def designs_for(t: Wood) -> dict[str, Design]:
    door, trap, sap = DOORS[t.name]
    s = t.seed
    return {
        f"{t.name}_log": lambda: (t.bark_fn(t.bark, s), None),
        f"{t.name}_log_top": lambda: (log_end(t, s + 1, True), None),
        f"stripped_{t.name}_log": lambda: (stripped(t, s + 2), None),
        f"stripped_{t.name}_log_top": lambda: (log_end(t, s + 1, False), None),
        f"{t.name}_planks": lambda: (planks(t, s + 3), None),
        f"{t.name}_door_top": lambda: (joinery(door[:N], t, s + 4, False, sap), None),
        f"{t.name}_door_bottom": lambda: (joinery(door[N:], t, s + 5, False, sap), None),
        f"{t.name}_trapdoor": lambda: (joinery(trap, t, s + 6, True, sap), None),
        f"{t.name}_door_item": lambda: (door_item(t, s + 7), None),
        f"{t.name}_sign_item": lambda: (renamed(rw.redwood_sign_item(s + 8)[0], t), None),
        f"{t.name}_hanging_sign_item": lambda: (renamed(rw.redwood_hanging_sign_item(s + 9)[0], t), None),
        f"{t.name}_boat_item": lambda: (renamed(rw.redwood_boat_item(s + 10)[0], t), None),
        f"{t.name}_chest_boat_item": lambda: (renamed(rw.redwood_chest_boat_item(s + 11)[0], t), None),
    }


DESIGNS: dict[str, Design] = {k: v for t in WOODS for k, v in designs_for(t).items()}
