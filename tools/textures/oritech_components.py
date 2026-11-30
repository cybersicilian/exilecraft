"""Oritech's 23 components drawn by the pack's item rules (#1065), as shape families (drawn by oritech_items.py).

Each family is one drawing routine; its members differ by material, size and one feature, so a battery reads as a
battery and a chip as a chip whatever it is made of. Materials follow the recipes (a basic battery is steel and
fluxite, the motor steel with a copper coil and a nickel shaft, the heisenberg compensator adamant around strange
matter).
- Cans (upright cylinders): basic and advanced battery, motor, polymer resin (an open tin), dubious container (a
  glass jar), weed killer (a stoppered flask), hyper-tensile filament (a spool).
- Chips (a square carrier seen from above): processing unit, unholy intelligence, advanced computing engine.
- Rounds (circles and discs): enderic lens, heisenberg compensator, silicon wafer, ion thruster.
- Tubes (`tube`, a shaded polyline): superconductor, insulated wire.
- Lumps and plates: enderic compound (the pack's dust heap), raw biopolymer, overcharged crystal, reinforced
  carbon sheet.
- Hand-drawn: banana, soul flowers (`wither_crop_block`), target designator.

Art is ASCII over up to four materials: digits are the first material's shades (0 darkest), `abcdefg` the second's,
`ABCDEFG` the third's, `pqrstuv` the fourth's. Rims are the darkest shade of the material they bound, never black.
"""
from __future__ import annotations

from typing import Callable

import numpy as np

from mystical_agriculture_items import HEAP, heap
from pixel_style import N, Canvas
from sprite_kit import dome_shade, mask_of, sparkle, speckle

SETS = ("0123456", "abcdefg", "ABCDEFG", "pqrstuv")
# Ramps whose darkest shade is near black: their rims take shade 1, so no outline reads as pure black.
DARK = {"silicon", "blackened_iron"}
Grid = list[list[str]]


def grid() -> Grid:
    return [["."] * N for _ in range(N)]


def put(g: Grid, x: int, y: int, s: int, shade: int) -> None:
    if 0 <= x < N and 0 <= y < N:
        g[y][x] = SETS[s][max(0, min(6, shade))]


def paint(g: Grid | list[str], mats: tuple[str, ...]) -> Canvas:
    """Canvas from ASCII rows (or a Grid): each char picks (material set, shade); '.' stays clear."""
    c = Canvas(mats[0], 0)
    c.alpha[:] = 0
    for y, row in enumerate(g):
        for x, ch in enumerate(row):
            for s, chars in enumerate(SETS):
                if ch in chars:
                    shade = chars.index(ch)
                    c.mat[y, x], c.idx[y, x], c.alpha[y, x] = mats[s], max(shade, mats[s] in DARK), 255
    return c


def overlay(g: Grid, art: list[str]) -> Grid:
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch != ".":
                g[y][x] = ch
    return g


# ---------------------------------------------------------------- cans

# A cylinder's shade across its width, lit from the left of centre; ends are its rim.
PROFILE = {14: [0, 4, 5, 6, 6, 5, 5, 4, 4, 3, 3, 2, 2, 0], 12: [0, 4, 5, 6, 5, 5, 4, 4, 3, 3, 2, 0], 10: [0, 4, 5, 6, 5, 4, 4, 3, 2, 0],
           8: [0, 4, 6, 5, 4, 3, 2, 0], 6: [0, 5, 6, 4, 2, 0], 4: [0, 5, 3, 0]}


def band(g: Grid, x0: int, w: int, y: int, s: int, dim: int = 0) -> None:
    """One row of a cylinder's side in material set `s`, `dim` shades darker than the profile."""
    for i, v in enumerate(PROFILE[w]):
        put(g, x0 + i, y, s, v - dim if 0 < i < w - 1 else 0)


def lid(g: Grid, x0: int, w: int, y: int, s: int, fill: int | None = None, depth: int = 2) -> None:
    """A cylinder's top ellipse on rows y..y+depth and its lip below; `fill` makes it an open can showing that
    set, its far side in the rim's shadow."""
    for i in range(1, w - 1):
        put(g, x0 + i, y, s, 0)
    for k in range(1, depth + 1):
        put(g, x0, y + k, s, 0)
        put(g, x0 + w - 1, y + k, s, 0)
        for i in range(1, w - 1):
            if fill is None:
                near = k == depth
                put(g, x0 + i, y + k, s, (5 if i < w - 4 else 4 - (i - (w - 4))) if near else (6 if 1 < i < w - 3 else 5))
            elif i in (1, w - 2):
                put(g, x0 + i, y + k, s, 4 if i == 1 else 2)
            else:
                put(g, x0 + i, y + k, fill, 2 if k == 1 else 4 if i < w - 4 else 5)
    for i, v in enumerate(PROFILE[w]):
        put(g, x0 + i, y + depth + 1, s, max(1, v - 2) if 0 < i < w - 1 else 0)


def foot(g: Grid, x0: int, w: int, y: int, s: int) -> None:
    """The bottom curve: an inset, darker row, then the rim."""
    for i, v in enumerate(PROFILE[w][1:-1], start=1):
        put(g, x0 + i, y, s, max(1, v - 2) if 1 < i < w - 2 else 0)
    for i in range(2, w - 2):
        put(g, x0 + i, y + 1, s, 0)


def can(w: int, top: int, bottom: int, rows: Callable[[int], tuple[int, int]], lid_set: int = 0,
        fill: int | None = None, depth: int = 2) -> Grid:
    """An upright can: lid at `top`, side rows from `rows(y) -> (set, dim)`, foot ending at `bottom`."""
    g = grid()
    x0 = (N - w) // 2
    lid(g, x0, w, top, lid_set, fill, depth)
    for y in range(top + depth + 2, bottom - 1):
        band(g, x0, w, y, *rows(y))
    foot(g, x0, w, bottom - 1, rows(bottom - 2)[0])
    return g


def battery(top: int, terminals: list[int], bands: set[int]) -> Grid:
    g = can(10 if len(terminals) == 1 else 12, top, 15, lambda y: (1, 0) if y in bands else (0, 0))
    for x in terminals:  # brass-capped posts
        for dx, v in ((0, 0), (1, 5), (2, 3), (3, 0)):
            put(g, x + dx, top - 1, 2, v if dx in (1, 2) else 0)
        for dx in range(1, 3):
            put(g, x + dx, top - 2, 2, 0)
    return g


def basic_battery() -> Canvas:
    return paint(battery(4, [6], {8, 9, 10, 11}), ("steel", "fluxite", "brass"))


def advanced_battery() -> Canvas:
    g = battery(3, [4, 8], {7, 8, 9, 11, 12})
    return paint(g, ("duratium", "energite", "brass"))


def motor() -> Canvas:
    g = can(12, 5, 15, lambda y: (0, 0))
    for y in range(9, 13):  # cooling slots onto the copper coil
        for x in (4, 6, 8, 10):
            put(g, x, y, 1, {4: 3, 6: 4, 8: 3, 10: 2}[x] - (y == 9))
    for y in range(1, 6):  # the nickel shaft
        put(g, 7, y, 2, 0 if y == 1 else 6)
        put(g, 8, y, 2, 0 if y == 1 else 3)
        put(g, 6, y, 2, 0)
        put(g, 9, y, 2, 0)
    return paint(g, ("steel", "copper", "nickel"))


def polymer_resin() -> Canvas:
    g = can(12, 3, 15, lambda y: (0, 1) if y in (9, 13) else (0, 0), fill=1, depth=3)
    put(g, 5, 5, 1, 6)  # a gloss on the resin
    for x, y, v in ((4, 7, 5), (5, 7, 4), (4, 8, 5), (4, 9, 4), (4, 10, 3)):
        put(g, x, y, 1, v)  # resin run over the lip
    return paint(g, ("blackened_iron", "plastic"))


def dubios_container() -> Canvas:
    g = can(10, 3, 15, lambda y: (2, 0) if y in (7, 12) else (0, 0), lid_set=2)
    for y in range(8, 12):  # strange matter seen through the glass, a swirl lit on the left
        for x in range(5, 11):
            put(g, x, y, 1, [4, 5, 3, 3, 2, 1][x - 5] + (1 if (x + y) % 5 == 0 else 0))
    return paint(g, ("glass", "strange_matter", "adamant"))


def weed_killer() -> Canvas:
    g = can(10, 6, 15, lambda y: (1, 0) if y >= 10 else (0, 0))
    for y in range(2, 7):  # neck
        band(g, 6, 4, y, 0)
    for x in range(6, 10):
        put(g, x, 6, 0, 2)
    for y in range(0, 3):  # cork
        band(g, 6, 4, y, 2)
    for x in range(6, 10):
        put(g, x, 0, 2, 0)
    return paint(g, ("glass", "biomass", "wood"))


def hyper_tensile_filament() -> Canvas:
    g = grid()
    lid(g, 1, 14, 1, 0)
    for x in (7, 8):  # the spool's bore
        put(g, x, 2, 0, 1)
    for y in range(5, 12):  # windings, a darker strand every other row
        band(g, 3, 10, y, 1, 0 if y % 2 else 1)
    for y in range(11, 13):
        band(g, 1, 14, y, 0, 1)
    foot(g, 1, 14, 13, 0)
    return paint(g, ("steel", "adamant"))


# ---------------------------------------------------------------- chips

def carrier(x0: int, y0: int, w: int, h: int, s: int, pins: int | None) -> Grid:
    """A flat square carrier seen from above: a lit top-left edge, its front face below, pins on the sides."""
    g = grid()
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            edge = x in (x0, x0 + w - 1) or y in (y0, y0 + h - 1)
            v = 0 if edge else 5 if (x == x0 + 1 or y == y0 + 1) else 2 if (x == x0 + w - 2 or y == y0 + h - 2) else 3
            put(g, x, y, s, v)
    for x in range(x0 + 1, x0 + w - 1):  # front face
        put(g, x, y0 + h, s, 1)
    for x in range(x0 + 1, x0 + w - 1):
        put(g, x, y0 + h + 1, s, 0)
    put(g, x0, y0 + h, s, 0)
    put(g, x0 + w - 1, y0 + h, s, 0)
    if pins is not None:
        for y in range(y0 + 2, y0 + h - 1, 2):
            put(g, x0 - 1, y, pins, 5)
            put(g, x0 - 2, y, pins, 3)
            put(g, x0 + w, y, pins, 3)
            put(g, x0 + w + 1, y, pins, 1)
    return g


def processing_unit() -> Canvas:
    g = carrier(3, 3, 10, 10, 0, 1)
    overlay(g, [""] * 5 + [
        ".....000000.....",
        ".....055430.....",
        ".....054320.....",
        ".....043210.....",
        ".....032110.....",
        ".....000000.....",
        "...........e....",
    ])
    put(g, 4, 4, 1, 6)  # the pin-one dot
    return paint(g, ("silicon", "electrum"))


def unholy_intelligence() -> Canvas:
    g = carrier(3, 3, 10, 10, 0, 1)
    overlay(g, [""] * 5 + [
        "......AAAA......",
        ".....AEbbbA.....",
        ".....Ebdeb0A....",
        "....AEbd0bCA....",
        ".....DCbbCA.....",
        "......AAAA......",
    ])
    return paint(g, ("silicon", "strange_matter", "bone"))


def advanced_computing_engine() -> Canvas:
    g = carrier(1, 3, 14, 10, 0, None)
    for x0, y0 in ((3, 5), (9, 5)):  # two dies on the board, electrum traces between
        for y in range(y0, y0 + 4):
            for x in range(x0, x0 + 4):
                edge = x in (x0, x0 + 3) or y in (y0, y0 + 3)
                put(g, x, y, 1, 0 if edge else (4 if (x, y) == (x0 + 1, y0 + 1) else 2))
    for x in range(7, 9):
        for y in (6, 8):
            put(g, x, y, 2, 5)
    for x in range(3, 13, 2):
        put(g, x, 10, 2, 4)
    return paint(g, ("circuit", "silicon", "electrum"))


# ---------------------------------------------------------------- rounds

YY, XX = np.mgrid[0:N, 0:N] + 0.5


def ellipse(cx: float, cy: float, rx: float, ry: float) -> np.ndarray:
    return ((XX - cx) / rx) ** 2 + ((YY - cy) / ry) ** 2 <= 1


def enderic_lens() -> Canvas:
    c = Canvas("adamant", 0)
    c.alpha[:] = 0
    outer, inner = ellipse(8, 8, 6.6, 6.6), ellipse(8, 8, 4.4, 4.4)
    dome_shade(c, outer & ~inner, "adamant", 61, (0, 6), noise=0.2)
    dome_shade(c, inner, "ender", 62, (0, 6), noise=0.25, height=-0.4)
    c.idx[inner & ellipse(8, 8, 3.4, 3.4) & ~ellipse(9, 9, 3.4, 3.4)] = 1  # the lens's inner shadow, top-left
    sparkle(c, 6, 6, "ender", 6)
    c.mat[7, 6], c.idx[7, 6] = "ender", 5
    return c


def heisenberg_compensator() -> Canvas:
    c = Canvas("adamant", 0)
    c.alpha[:] = 0
    ring = ellipse(8, 8, 7.2, 7.2) & ~ellipse(8, 8, 5.6, 5.6)
    dome_shade(c, ring, "adamant", 72, (0, 6), noise=0.2)
    gimbal = ellipse(8, 8, 3.4, 5.6) & ~ellipse(8, 8, 2.0, 4.2)
    dome_shade(c, gimbal & (XX < 8), "adamant", 73, (0, 5), noise=0.2)  # the gimbal's far half, behind the core
    dome_shade(c, ellipse(8, 8, 2.6, 2.6), "strange_matter", 71, (0, 6), noise=0.2)
    dome_shade(c, gimbal & (XX >= 8), "adamant", 74, (0, 6), noise=0.2)
    sparkle(c, 7, 7, "strange_matter", 6)
    return c


def silicon_wafer() -> Canvas:
    g = grid()
    top = ellipse(8, 8, 7.4, 5.0) & (YY < 13)
    for y in range(N):
        for x in range(N):
            if not top[y, x]:
                continue
            if not top[y - 1, x] or not top[y, x - 1] or not top[y, min(x + 1, 15)]:
                put(g, x, y, 0, 1)
            elif abs((x - 2) - (y - 4) * 1.6) < 1.6:  # a mirror sheen across the disc
                put(g, x, y, 0, 6)
            elif (x - 2) % 3 == 0 or (y - 2) % 3 == 0:  # the dicing grid
                put(g, x, y, 0, 2)
            else:
                put(g, x, y, 0, 5 if x + y < 15 else 4)
    for x in range(N):  # the wafer's edge below its face
        ys = [y for y in range(N) if top[y, x]]
        if ys:
            put(g, x, ys[-1], 0, 2)
            put(g, x, ys[-1] + 1, 0, 0)
    return paint(g, ("silicon",))


def ion_thruster() -> Canvas:
    g = grid()
    lid(g, 5, 6, 0, 0)
    band(g, 5, 6, 4, 0)
    band(g, 4, 8, 5, 2)  # a steel collar
    band(g, 4, 8, 6, 2, 1)
    for y, w in ((7, 8), (8, 8), (9, 10), (10, 10), (11, 12), (12, 14)):  # the bell flares
        band(g, (N - w) // 2, w, y, 0, 1 if y > 9 else 0)
    for x in range(2, 14):  # the mouth's lip, then the violet plume narrowing below it
        put(g, x, 13, 1, 4 if 4 <= x <= 11 else 2)
    put(g, 1, 13, 0, 0)
    put(g, 14, 13, 0, 0)
    for y, (x0, x1, v) in ((14, (4, 11, 3)), (15, (6, 9, 2))):
        for x in range(x0, x1 + 1):
            put(g, x, y, 1, v if x0 < x < x1 else v - 1)
    return paint(g, ("carbon", "fluxite", "steel"))


# ---------------------------------------------------------------- tubes

def length(pts: list[tuple[float, float]]) -> float:
    return float(sum(np.hypot(x1 - x0, y1 - y0) for (x0, y0), (x1, y1) in zip(pts, pts[1:])))


def tube(c: Canvas, pts: list[tuple[float, float]], r: float | Callable[[float], float], mat: str,
         mats_at: Callable[[float], str] | None = None, rim: int = 0) -> None:
    """A round tube along a polyline, painted over what is there: lit on the side facing the top-left light, its
    rim the darkest shade. `r` may vary with t (the distance along the tube), and `mats_at(t)` can swap the
    material in bands."""
    best = np.full((N, N), np.inf)
    side = np.zeros((N, N))
    along = np.zeros((N, N))
    run = 0.0
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        dx, dy = x1 - x0, y1 - y0
        ln = max(np.hypot(dx, dy), 1e-6)
        t = np.clip(((XX - x0) * dx + (YY - y0) * dy) / ln ** 2, 0, 1)
        px, py = XX - (x0 + t * dx), YY - (y0 + t * dy)
        d = np.hypot(px, py)
        nearer = d < best
        best = np.where(nearer, d, best)
        side = np.where(nearer, -(px + py) / np.sqrt(2), side)
        along = np.where(nearer, run + t * ln, along)
        run += ln
    rr = np.vectorize(r)(along) if callable(r) else np.full((N, N), r)
    m = best <= rr
    idx = np.clip(np.round(3.5 + side / rr * 2.6), 1, 6).astype(int)
    idx = np.where(best > rr - 0.75, rim, idx)
    for y, x in zip(*np.nonzero(m)):
        c.mat[y, x] = mats_at(along[y, x]) if mats_at else mat
        c.idx[y, x], c.alpha[y, x] = idx[y, x], 255


def superconductor() -> Canvas:
    c = Canvas("electrum", 0)
    c.alpha[:] = 0
    tube(c, [(3.0, 13.0), (13.0, 3.0)], 2.4, "electrum", lambda t: "energite" if int(t) % 4 == 2 else "electrum")
    return c


def insulated_wire() -> Canvas:
    c = Canvas("plastic", 0)
    c.alpha[:] = 0
    turn = [(8 + 5.2 * np.cos(a), 7.2 + 4.2 * np.sin(a)) for a in np.linspace(np.pi * 0.75, np.pi * 2.6, 14)]
    turn2 = [(8.8 + 5.2 * np.cos(a), 8.6 + 4.2 * np.sin(a)) for a in np.linspace(np.pi * 0.6, np.pi * 2.25, 12)]
    path = [(1.5, 14.5)] + turn + turn2 + [(14.5, 14.0)]
    total = length(path)
    tube(c, path, 1.3, "plastic", lambda t: "copper" if t < 1.6 or t > total - 1.6 else "plastic")
    return c


# ---------------------------------------------------------------- lumps and plates

def enderic_compound() -> Canvas:
    c = Canvas("ender", 0)
    c.alpha[:] = 0
    m = heap(c, HEAP["smooth"], "ender", 81, (0, 6))
    speckle(c, m & (c.idx > 1), "fluxite", 84, 0.08, (2, 5))  # violet grit, as in a ground pearl
    return c


RAW_BIOPOLYMER = [
    "................", "................", "................", "................", "......####......",
    "....#######.....", "...#########....", "..###########...", "..############..", ".#############..",
    ".##############.", ".##############.", "..############..", "...##########...", ".....######.....",
    "................"]


def raw_biopolymer() -> Canvas:
    c = Canvas("biomass", 0)
    c.alpha[:] = 0
    dome_shade(c, mask_of(RAW_BIOPOLYMER, "#"), "biomass", 91, (0, 5), grain=1.0, noise=0.5, height=0.7)
    for x, y in ((5, 7), (6, 7), (5, 8)):  # a wet gloss
        c.idx[y, x] = 5
    return c


def overcharged_crystal() -> Canvas:
    return paint([
        "................",
        "........0.......",
        ".......060......",
        ".......0650.....",
        "...0...06540....",
        "..060..06540.0..",
        "..0650.065400640",
        "..0654006540654.",
        "...06540654064..",
        "...0654065406540",
        "....064064306430",
        ".aaa0643543064a.",
        "aeffd0433330dcba",
        "adeeddc0000cbbba",
        ".aaaaaaaaaaaaaa.",
        "................",
    ], ("energite", "stone"))


def reinforced_carbon_sheet() -> Canvas:
    g = grid()
    for x0, y0 in ((5, 2), (1, 7)):  # two sheets, the front one lower-left
        for y in range(y0, y0 + 6):
            s = (y - y0) // 2
            for x in range(x0 + 2 - s, x0 + 12 - s):
                edge = y in (y0, y0 + 5) or x in (x0 + 2 - s, x0 + 11 - s)
                weave = ((x + s) // 2 + y // 2) % 2
                put(g, x, y, 0, 0 if edge else 5 if y == y0 + 1 else 4 if weave else 2)
        for x in range(x0, x0 + 10):  # the sheet's front edge
            put(g, x, y0 + 6, 0, 1 if x0 < x < x0 + 9 else 0)
            put(g, x, y0 + 7, 0, 0)
    return paint(g, ("carbon",))


# ---------------------------------------------------------------- hand-drawn

def banana() -> Canvas:
    c = Canvas("banana", 0)
    c.alpha[:] = 0
    arc = [(14 - 11 * np.cos(a), 14 - 11 * np.sin(a)) for a in np.linspace(0.1, np.pi / 2 - 0.14, 12)]
    total = length(arc)
    tube(c, arc, lambda t: 1.2 + 1.9 * np.sin(np.pi * min(max(t / total, 0), 1)), "banana",
         lambda t: "biomass" if t < 1.2 or t > total - 1.6 else "banana")  # a dark tip and a green stem
    return c


def wither_crop_block() -> Canvas:
    return paint([
        "................",
        ".....AAA........",
        "....AFFEA..AAA..",
        "...AFE5DCAAFEDA.",
        "...AE546CAAE5CA.",
        "....AD4CA.ADCA..",
        ".....AbAA..bA...",
        "..aa..b....b....",
        ".acda.b..ab.....",
        "..abcdb.bca.aa..",
        "....aabcb..acda.",
        ".......cbaadba..",
        "........cba.....",
        "........cb......",
        "........ba......",
        "................",
    ], ("ender", "blackened_iron", "bone"))


def target_designator() -> Canvas:
    return paint([
        "................",
        "................",
        "................",
        "..0000000000....",
        ".066665555550...",
        ".05AAAAAAA530aa.",
        ".05ADEFEDA530dga",
        ".05AEBdBEA420cea",
        ".04ADEFEDA320cda",
        ".04AAAAAAA320ba.",
        ".03333222221100.",
        "..000000p4320...",
        "........pt3210..",
        "........ptr210..",
        ".........pppp...",
        "................",
    ], ("steel", "prometheum", "glass", "plastic"))


COMPONENTS: dict[str, Callable[[], Canvas]] = {f.__name__: f for f in (
    basic_battery, advanced_battery, motor, polymer_resin, dubios_container, weed_killer, hyper_tensile_filament,
    processing_unit, unholy_intelligence, advanced_computing_engine,
    enderic_lens, heisenberg_compensator, silicon_wafer, ion_thruster,
    superconductor, insulated_wire,
    enderic_compound, raw_biopolymer, overcharged_crystal, reinforced_carbon_sheet,
    banana, wither_crop_block, target_designator)}
