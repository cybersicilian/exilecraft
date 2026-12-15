"""The fruit woods' block and item art (pear, peach, lychee, mango, mangosteen, durian, bayberry, fig, hawthorn, and
HarvestCraft 2's olive, pawpaw, guava and star fruit, #2770).

Original designs drawn by vanilla's rules, not recolours, in the style Ian picked on 2026-12-01 ("B": vanilla's
layouts, each wood marked by its bark). Every wood shares vanilla's structure: bark as vertical ridges lit on the
left, a log top of bark round alternating rings and a dark pith, planks as four boards with long grain and one
staggered butt joint each, a plainly joined door. What sets a wood apart is its colours and one botanical trait per
part: how its bark breaks up (pear's checked plates, peach's lenticel bands, fig's smooth creased skin...), its ring
spacing, its grain figure on the stripped log, its door's build (designs_fruitwood_doors.py). No bricks, cobbles,
emblems or cracks across the boards. Materials are `<wood>_bark` and `<wood>_wood` ramps in families.json (7 shades:
0-1 fissures and joints, 2 shadow, 3-5 faces, 6 highlight), plus peach_sap and peach_gum.

Items: the door icon is the block door shrunk to an item silhouette; the sign, hanging sign, boat and chest boat
icons are the redwood item shapes in the wood's own ramps, as vanilla's are one shape per wood. Entity sheets (boat,
sign) stay recolours, being UV atlases.
"""
from __future__ import annotations

from dataclasses import dataclass
from typing import Callable

import numpy as np

from pixel_style import N, Canvas, bevel, clumps, path, rng, stamp, streaks
from sprite_kit import dome_shade
from designs_fruitwood_doors import DOORS, Art
import designs_redwood_items as rw

ALL = np.ones((N, N), bool)
Design = Callable[[], tuple[Canvas, None]]


# ---------------------------------------------------------------- bark: ridges, and how each tree's ridges break up

def ridges(m: str, seed: int, widths: list[int], plates: tuple[int, int] | None, fissure: int, relief: int = 1) -> Canvas:
    """Vertical ridges split by fissures that lean a pixel over part of their height (so the bark tiles), each ridge
    lit on its left and shadowed on its right. plates: a ridge cracks across every plates[0]-plates[1] rows, the
    crack dark and the plate edge above it catching the light. fissure: the fissure's shade (0 deep, 3 barely)."""
    assert sum(widths) == N
    r = rng(seed)
    starts = np.cumsum([0] + widths[:-1])
    lean = np.zeros((len(widths), N), int)
    for i in range(len(widths)):
        a, b = sorted(int(v) for v in r.choice(np.arange(1, 15), 2, replace=False))
        lean[i, a:b] = int(r.choice((-1, 1)))
    body = streaks(seed + 1, 0, [3, 4, 5], [2, 6, 1], run=(3, 8))
    c = Canvas(m, 4)
    label = np.zeros((N, N), int)
    for y in range(N):
        fx = sorted(((int(starts[i]) + int(lean[i, y])) % N, i) for i in range(len(widths)))
        for j, (f, i) in enumerate(fx):
            w = (fx[(j + 1) % len(fx)][0] - f) % N or N
            for k in range(w):
                x = (f + k) % N
                label[y, x] = 0 if k == 0 else i + 1
                c.idx[y, x] = (fissure if k == 0 else 4 + relief if k == 1 else
                               4 - relief if k == w - 1 and w > 2 else body[y, x])
    if plates:
        for i in range(len(widths)):
            y = int(r.integers(0, N))
            stop = y + N
            while True:
                y += int(r.integers(plates[0], plates[1] + 1))
                if y >= stop:
                    break
                yy = y % N
                xs = sorted(np.nonzero(label[yy] == i + 1)[0], key=lambda x: (x - starts[i]) % N)
                for n, x in enumerate(xs):
                    c.idx[yy, x] = 2 if n < len(xs) - 1 else 3
                    if n == 0:
                        c.idx[(yy - 1) % N, x] = 5
    return c


def lenticels(c: Canvas, spots: list[tuple[int, int, int]], dash: int, lip: int):
    """Raised breathing pores: a dash of `dash` shade with a `lip` pixel under each (their shadow)."""
    for x, y, w in spots:
        for dx in range(w):
            c.idx[y % N, (x + dx) % N] = dash
            c.idx[(y + 1) % N, (x + dx) % N] = lip


def bark_pear(m: str, seed: int) -> Canvas:
    """Pear: ridges cracked across into small blocky plates (the tree's checked, alligator bark)."""
    return ridges(m, seed, [4, 3, 4, 5], (4, 6), 0)


def bark_peach(m: str, seed: int) -> Canvas:
    """Peach: smooth, shallow-ridged bark ringed with bands of lenticels, an amber gum bead weeping from one."""
    c = ridges(m, seed, [5, 6, 5], None, 2)
    r = rng(seed + 1)
    spots = []
    for band in (1, 6, 11):
        x = int(r.integers(0, 4))
        while x < N - 1:
            w = int(r.integers(1, 3))
            spots.append((x, band + int(r.integers(0, 2)), w))
            x += w + int(r.integers(3, 6))
    lenticels(c, spots, 5, 3)
    for (x, y), s in {(11, 13): 3, (12, 13): 2, (11, 14): 2, (12, 14): 1}.items():
        c.mat[y, x], c.idx[y, x] = "peach_gum", s
    return c


def bark_lychee(m: str, seed: int) -> Canvas:
    """Lychee: smooth grey bark in broad soft blotches over faint ridges."""
    c = ridges(m, seed, [6, 5, 5], None, 3, relief=0)
    blot = clumps(seed + 2, [-1, 0, 1], [2, 5, 2], grain=3)
    c.idx = np.clip(c.idx + blot, 2, 6)
    return c


def bark_mango(m: str, seed: int) -> Canvas:
    """Mango: three thick ridges between deep fissures, broken into tall scales."""
    return ridges(m, seed, [5, 6, 5], (5, 8), 0, relief=2)


def bark_mangosteen(m: str, seed: int) -> Canvas:
    """Mangosteen: near-black, fine and tight: narrow ridges with frequent shallow checks."""
    return ridges(m, seed, [3, 3, 4, 3, 3], (3, 5), 1)


def bark_durian(m: str, seed: int) -> Canvas:
    """Durian: irregular plates; a few have flaked away, baring paler fresh bark under the old plate's shadow."""
    c = ridges(m, seed, [4, 5, 4, 3], (3, 6), 0)
    for x, y in ((2, 3), (9, 9), (13, 14)):
        c.idx[y, x:x + 2] = 2
        c.idx[y + 1:y + 3, x:x + 2] = 6
        c.idx[y + 1, x] = 5
    return c


def bark_bayberry(m: str, seed: int) -> Canvas:
    """Bayberry: smooth pale bark, fine dark pores under lit rims."""
    c = ridges(m, seed, [6, 5, 5], None, 3, relief=0)
    r = rng(seed + 1)
    for k in range(12):
        x, y = int(r.integers(0, N)), (k * 4 + int(r.integers(0, 3))) % N
        c.idx[y, x] = 2
        c.idx[(y - 1) % N, x] = 6
    return c


def bark_fig(m: str, seed: int) -> Canvas:
    """Fig: smooth pale elephant-skin with a few horizontal creases, each a dark fold under a lit one."""
    c = ridges(m, seed, [8, 8], None, 3, relief=0)
    for x, y, w in ((1, 3, 5), (9, 6, 4), (4, 11, 4), (11, 13, 4)):
        for dx in range(w):
            c.idx[y, (x + dx) % N] = 3
            c.idx[y - 1, (x + dx) % N] = 5
    return c


def bark_hawthorn(m: str, seed: int) -> Canvas:
    """Hawthorn: narrow scaly strips, and one thorn stub (a short spur casting its shadow down-right)."""
    c = ridges(m, seed, [3, 3, 4, 3, 3], (4, 8), 1)
    for (x, y), s in {(10, 8): 6, (11, 8): 5, (10, 9): 4, (11, 9): 3, (12, 9): 1, (11, 10): 1, (12, 10): 1}.items():
        c.idx[y, x] = s
    return c


def bark_olive(m: str, seed: int) -> Canvas:
    """Olive: grey, gnarled and twisted: ridges that lean far, deep fissures, and a burl knot swelling from one."""
    c = ridges(m, seed, [5, 4, 7], (6, 10), 0, relief=2)
    for (x, y), v in {(10, 7): 5, (11, 7): 5, (9, 8): 5, (10, 8): 3, (11, 8): 2, (12, 8): 4, (10, 9): 2, (11, 9): 1,
                      (12, 9): 3, (11, 10): 3}.items():
        c.idx[y, x] = v
    return c


def bark_pawpaw(m: str, seed: int) -> Canvas:
    """Pawpaw: thin smooth brown-grey bark speckled with raised warty lenticels."""
    c = ridges(m, seed, [6, 5, 5], None, 3, relief=0)
    r = rng(seed + 1)
    lenticels(c, [(int(r.integers(0, N)), int(r.integers(0, N)), 1) for _ in range(14)], 6, 2)
    return c


def bark_guava(m: str, seed: int) -> Canvas:
    """Guava: smooth coppery bark peeling away in thin flakes, bare green-tan patches where it has gone."""
    c = ridges(m, seed, [8, 8], None, 3, relief=0)
    for x, y, w, h in ((2, 2, 4, 3), (10, 6, 3, 4), (4, 11, 5, 3)):
        c.idx[y - 1, x:x + w] = 2
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                c.mat[yy % N, xx % N], c.idx[yy % N, xx % N] = "guava_wood", 4 if (xx + yy) % 3 else 5
    return c


def bark_starfruit(m: str, seed: int) -> Canvas:
    """Star fruit: dark, fine and close: many narrow shallow ridges with long thin fissures."""
    return ridges(m, seed, [2, 3, 2, 3, 3, 3], None, 1)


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
        for k in range(1):
            pts, q = [], int(r.integers(2, 14))
            for a in range(0, N + 4, 4):
                pts.append(along(a, q))
                q += int(r.choice((-1, 0, 1)))
            line = path(pts) & where
            halo = (np.roll(line, 1, 1 - axis) | np.roll(line, 1, axis)) & ~line & where
            c.shift(halo, 1, 2, 6)
            c.set(line, 1)  # in the wood's own darkest brown, not black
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
    rings: tuple[int, ...] = (1, 0, 0, 1, 0, 0)   # ring 0 (pith) outward: 1 a dark latewood ring, 0 a light one
    centre: tuple[float, float] = (7.5, 7.5)
    roundness: float = 0.4    # 0 vanilla's square rings, 1 circles
    sap: bool = False         # the outer wood ring is pale sapwood
    check: bool = False       # a radial drying check from the rim toward the pith
    rays: bool = False        # coarse rays from the pith


def log_end(t: "Wood", seed: int, bark: bool) -> Canvas:
    """Vanilla's log top: bark round the edge, rings inside alternating light and dark, a dark pith."""
    e = t.end
    cx, cy = e.centre
    y, x = np.mgrid[0:N, 0:N]
    dx, dy = np.abs(x - cx), np.abs(y - cy)
    d = np.maximum(dx, dy) * (1 - e.roundness) + np.hypot(dx, dy) * e.roundness
    ring = np.floor(d).astype(int)
    edge = np.maximum(np.abs(x - 7.5), np.abs(y - 7.5)) >= 7  # the outermost pixel ring is always bark
    c = Canvas(t.wood, 4)
    dark = np.array(e.rings)[np.clip(ring, 0, len(e.rings) - 1)] == 1
    c.set(ALL, np.where(dark, 2, np.where(clumps(seed, [0, 1], [3, 1]) == 1, 5, 4)))
    c.set(ring == 0, 2)
    if e.sap:
        c.set(ring == len(e.rings) - 1, np.where(dark, 3, 4), "peach_sap")
    if e.rays:
        ang = np.arctan2(y - cy, x - cx)
        for a0 in np.linspace(-np.pi, np.pi, 7)[:-1] + 0.3:
            ray = (np.abs(np.angle(np.exp(1j * (ang - a0)))) * d < 0.5) & (d > 1.5) & (ring < len(e.rings))
            c.set(ray & (clumps(seed + 5, [0, 1], [1, 2], grain=0) == 1), 3)
    if e.check:
        c.set(path([(int(cx) + 2, 1), (int(cx) + 2, 3), (int(cx) + 1, 5)]), 0)
    outer = edge | (ring >= len(e.rings))
    if bark:
        c.set(outer, clumps(seed + 1, [2, 3, 4], [2, 4, 2]), t.bark)
        c.set(outer & ~edge, 4, t.bark)  # the inner bark lip, lit
    else:
        c.set(outer, np.where(edge, 3, 4), "peach_sap" if e.sap else t.wood)
    return c


# ---------------------------------------------------------------- planks

def planks(t: "Wood", seed: int) -> Canvas:
    """Vanilla's planks: four boards of three rows over a seam row, the top row lit, long grain along each, one butt
    joint per board at a staggered x; each wood's figure (marks) over the faces."""
    r = rng(seed)
    c = Canvas(t.wood, 4)
    faces = np.ones((N, N), bool)
    for b, j in enumerate(t.joints):
        y0 = 4 * b
        base = 4 - int(b % 2 == 1 and r.random() < 0.6)
        c.idx[y0:y0 + 3] = base
        c.idx[y0] = base + 1
        for _ in range(6):
            y, x, n = y0 + int(r.integers(1, 3)), int(r.integers(0, N)), int(r.integers(5, 11))
            c.idx[y, [(x + k) % N for k in range(n)]] = base - 1
        if t.grain == "sap" and b % 2 == 0:
            c.set(np.isin(np.arange(N), [y0])[:, None] & ALL, 4, "peach_sap")
        c.idx[y0 + 3] = 3
        c.idx[y0 + 3, j % N] = 1  # the gap where the butt joint meets the seam: a fifth shade, which Every Compat's
        faces[y0 + 3] = False      # drawer trim needs from the planks (#3043)
        c.idx[y0:y0 + 3, j % N] = 3
        c.idx[y0:y0 + 3, (j + 1) % N] = base + 1
        faces[y0:y0 + 3, j % N] = False
        if t.pegs:  # a treenail beside the joint
            c.idx[y0 + 1, (j - 2) % N] = 1
    if t.grain not in ("spalted", "open"):  # zone lines and pores stay on the stripped log
        marks(c, t.grain, seed + 1, 1, faces, wood=t.wood)
    if t.knot:
        kx, ky = t.knot
        c.idx[ky, kx - 1:kx + 2] = (3, 1, 2)
        c.idx[ky - 1, kx] = 5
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
                pick[j][i] = max(sorted(set(patch)), key=patch.count)  # sorted: ties break the same every run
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
    joints: tuple[int, int, int, int]   # each board's butt joint, top board first
    metal: str = "iron"
    pegs: bool = False
    knot: tuple[int, int] | None = None

    @property
    def bark(self) -> str:
        return f"{self.name}_bark"

    @property
    def wood(self) -> str:
        return f"{self.name}_wood"


WOODS = [
    Wood("pear", 401, bark_pear, "fine", End(check=True), (9, 3, 12, 6), metal="brass"),
    Wood("peach", 421, bark_peach, "sap", End(rings=(1, 0, 1, 0, 0, 0), sap=True, roundness=0.5), (11, 4, 14, 8),
         metal="copper"),
    Wood("lychee", 441, bark_lychee, "interlocked", End(rings=(1, 0, 1, 0, 1, 0)), (6, 13, 2, 10)),
    Wood("mango", 461, bark_mango, "spalted", End(rings=(1, 0, 0, 0, 1, 0), roundness=0.2), (12, 5, 14, 2)),
    Wood("mangosteen", 481, bark_mangosteen, "dense", End(rings=(1, 0, 1, 0, 1, 0), check=True), (8, 1, 11, 5),
         pegs=True),
    Wood("durian", 501, bark_durian, "open", End(rings=(1, 0, 0, 1, 0, 0), rays=True), (3, 10, 6, 13), metal="brass"),
    Wood("bayberry", 521, bark_bayberry, "figured", End(rings=(1, 0, 1, 0, 0, 1), roundness=0.1), (13, 6, 10, 2),
         knot=(5, 9)),
    Wood("fig", 541, bark_fig, "soft", End(rings=(1, 0, 0, 0, 1, 0), centre=(7.0, 8.0), roundness=0.7), (4, 11, 7, 14),
         metal="brass"),
    Wood("hawthorn", 561, bark_hawthorn, "even", End(rings=(1, 0, 1, 0, 1, 0), centre=(8.0, 7.0), roundness=0.6),
         (10, 2, 7, 13)),
    Wood("olive", 581, bark_olive, "figured", End(rings=(1, 0, 0, 1, 0, 1), centre=(9.0, 7.0), roundness=0.3),
         (7, 12, 3, 9), metal="brass", knot=(10, 4)),
    Wood("pawpaw", 601, bark_pawpaw, "soft", End(rings=(1, 0, 0, 0, 0, 0), roundness=0.6), (2, 9, 13, 6)),
    Wood("guava", 621, bark_guava, "dense", End(rings=(1, 0, 1, 0, 0, 0), centre=(8.0, 9.0), roundness=0.4),
         (11, 3, 8, 14), metal="copper"),
    Wood("starfruit", 641, bark_starfruit, "fine", End(rings=(1, 0, 1, 0, 1, 0), check=True), (5, 14, 1, 10)),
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
