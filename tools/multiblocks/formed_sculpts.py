"""The formed machines sculpted in Blender (#2550; Ian, 2026-12-13: "redo the formed machines now in Blender").

Each machine here is a design, not a re-skin of its frame: a silhouette and joinery of its own, its signature part and
its state on the body, in its era's sheet (docs/multiblock-look-and-panels.md § Part 1), modelled as boxes at true size
by tools/blender/sculpt.py. The sizes of one machine are one design read off the definition's pattern, so every size
fits its frame. tools/multiblocks/formed_sculpt_run.py builds them in Blender, renders them to judge and exports the
model files; a machine here is no longer written by formed_models.py.

Axes are the pattern's: x the column, y the layer (bottom first), z the row; the front faces south (+z). Kept cells
are real blocks (the kiln's hatch, the bloomery's taphole, the greenhouse's door, vent and cistern, the curing
chamber's door): nothing is drawn over them.

    Kiln (1 to 5, mirrored)   Hearth  an octagonal bottle kiln: stone footing, rope bonts, a corbelled crown and its
                                      stack; the damper rocks on the stack; spy holes, firemouths and the stack's mouth
                                      glow while it fires or is hot
    Bloomery (3 to 8)         Hearth  a battered clay shaft, lashed, with a flared throat, a charging ladder and
                                      ledge; two wedge bellows in its flanks whose boards pump; the throat glows
    Greenhouse (5, 7, 9)      Mill    see greenhouse()
    Curing chamber            Hearth  see curing_chamber()
"""
from __future__ import annotations

import math
import sys
from dataclasses import dataclass, field
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "blender"))
from sculpt import Part, octagon  # noqa: E402
from formed_models import Pattern  # noqa: E402

Vec3 = tuple[float, float, float]
PX = 1 / 16


def sheet(era: str):
    """Tile name -> texture ref in the era's formed sheet."""
    return lambda tile: f"exile_core:formed/{era}/{tile}"


@dataclass
class Signature:
    part: str
    shape: Part
    pivot: Vec3              # blocks, pattern frame
    axis: str
    motion: str
    swing: float = 0
    cycle: str | None = None


@dataclass
class Dressing:
    suffix: str
    shape: Part
    opts: dict               # when, level/of/base (base in blocks), slide/axis/step, lit


@dataclass
class Sculpt:
    era: str
    body: Part
    signature: Signature | None = None
    dress: list[Dressing] = field(default_factory=list)


def plaque(part: Part, cell: Vec3, face: str, plate: str, rim: str) -> None:
    """The control plate: the era's plate tile on the cell's face, in a rim a texel proud."""
    x, y, z = cell
    out = {"south": (0, 0, 1), "north": (0, 0, -1), "east": (1, 0, 0), "west": (-1, 0, 0)}[face]
    d = PX
    if out[2]:
        zf = z + 1 if out[2] > 0 else z
        part.box((x + 1 * PX, y + 2 * PX, zf), (x + 15 * PX, y + 14 * PX, zf + out[2] * d * 0.5), plate)
        for (a, b, c, e) in ((0, 2, 1, 14), (15, 2, 16, 14), (0, 14, 16, 16), (0, 1, 16, 2)):
            part.box((x + a * PX, y + b * PX, zf), (x + c * PX, y + e * PX, zf + out[2] * d), rim)
    else:
        xf = x + 1 if out[0] > 0 else x
        part.box((xf, y + 2 * PX, z + 1 * PX), (xf + out[0] * d * 0.5, y + 14 * PX, z + 15 * PX), plate)
        for (a, b, c, e) in ((0, 2, 1, 14), (15, 2, 16, 14), (0, 14, 16, 16), (0, 1, 16, 2)):
            part.box((xf, y + b * PX, z + a * PX), (xf + out[0] * d, y + e * PX, z + c * PX), rim)


def cubes(part: Part, p: Pattern, cells: list, tex: dict, solid: set) -> None:
    """Whole cells, leaving out the faces against another cell of `solid`."""
    steps = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "down": (0, -1, 0), "up": (0, 1, 0)}
    for c in cells:
        skip = tuple(f for f, s in steps.items() if (c[0] + s[0], c[1] + s[1], c[2] + s[2]) in solid)
        if len(skip) < 6:
            part.box(c, (c[0] + 1, c[1] + 1, c[2] + 1), tex, skip=skip)


def replaced(p: Pattern, keys: str) -> list:
    return [c for c in p.cells(keys) if p.key(c) not in p.keep]


# ---- Kiln ------------------------------------------------------------------------------------------------------------

def kiln(p: Pattern) -> Sculpt:
    t = sheet("hearth")
    n, w, top = p.w - 2, p.w, p.h - 1                  # chamber n x n x n; the flue layer is `top`
    cx = cz = w / 2
    body = Part("body")
    brick = {"side": t("fired_brick_wall"), "up": t("sooty_brick"), "down": t("sooty_brick")}
    walls = replaced(p, "WP")
    kept = set(p.cells("".join(p.keep)))
    cubes(body, p, walls, brick, set(walls) | kept)
    octagon_corners(body, cx, cz, w / 2, 1.0, 1, top, brick)   # the drum's cut corners
    plinth = {"side": t("stone_footing"), "up": t("stone_footing"), "down": None}
    octagon(body, cx, cz, w / 2 + 2 * PX, w / 2 + 2 * PX, 1 + PX * 0.83, 1, 1 + 4 * PX, plinth, hole=(w / 2 - PX, w / 2 - PX), inside=False)
    hoop = {"side": t("timber_frame"), "up": t("rope_lashing"), "down": None}
    for y in range(2, top - 1, 2):                      # timber bonts round the drum
        octagon(body, cx, cz, w / 2 + PX, w / 2 + PX, 1 + PX * 0.41, y + 6 * PX, y + 9 * PX, hoop, hole=(w / 2 - PX, w / 2 - PX), inside=False)
    cornice = {"side": t("sooty_brick"), "up": t("sooty_brick"), "down": t("sooty_brick")}
    octagon(body, cx, cz, w / 2 + PX, w / 2 + PX, 1 + PX * 0.41, top - 3 * PX, top, cornice, hole=(w / 2 - PX, w / 2 - PX), inside=False)
    # the crown: corbelled courses closing in like a dome to the stack (the bottle's shoulder)
    stack = 0.3125 + 0.125 * (n - 1)
    a0, a1, courses, y = w / 2 - PX, stack + 0.1875, 2 + n, float(top)
    sizes = [a1 + (a0 - a1) * math.cos(k / courses * math.pi / 2) for k in range(courses)]
    course = {"side": t("sooty_brick"), "up": t("sooty_brick"), "down": None}
    cut = lambda a: min(1.0, a * 0.42)
    for k, a in enumerate(sizes):                       # each a ring round the next, which hides its middle
        inner = min(sizes[k + 1] - cut(sizes[k + 1]) / 2, a - cut(a) - 0.25) if k + 1 < courses else 0
        octagon(body, cx, cz, a, a, cut(a), y, y + 5 * PX, course, hole=(inner, inner) if inner > 0.1 else None, inside=False)
        y += 5 * PX
    tall = 1 + 0.4 * n
    body.box((cx - stack, y, cz - stack), (cx + stack, y + tall, cz + stack), {"side": t("sooty_brick"), "up": t("ember_grate"), "down": None})
    cap = y + tall
    lip = stack + PX
    for s in (-1, 1):                                   # the stack's brick cap, a ring round the mouth
        body.box((cx - lip, cap - 2 * PX, cz + s * lip), (cx + lip, cap + PX, cz + s * (stack - PX)), t("fired_brick_wall"))
        body.box((cx + s * lip, cap - 2 * PX, cz - stack + PX), (cx + s * (stack - PX), cap + PX, cz + stack - PX), t("fired_brick_wall"))
    # the firebox under the chamber, with a firemouth on each open side
    fire_cells = replaced(p, "F")
    cubes(body, p, fire_cells, {"side": t("sooty_brick"), "up": t("sooty_brick"), "down": t("stone_footing")}, set(fire_cells) | set(walls))
    (fx0, fy, fz0), (fx1, _, fz1) = p.span("F")
    glow = Part("fire")
    plate_cells = [c for c in p.cells("".join(p.plate_keys))]
    for side, (out, mid) in {"south": ((0, 1), (fx0 + fx1) / 2), "north": ((0, -1), (fx0 + fx1) / 2),
                             "west": ((-1, 0), (fz0 + fz1) / 2), "east": ((1, 0), (fz0 + fz1) / 2)}.items():
        if any(c[1] == fy and side == p.plate_face for c in plate_cells):
            continue
        firemouth(body, glow, t, side, out, mid, (fx0, fy, fz0, fx1, fz1))
    for c in plate_cells:
        plaque(body, c, p.plate_face, t("clay_hatch"), t("timber_frame"))
    for c in p.cells("H"):                              # a timber lintel over the hatch
        body.box((c[0] - PX, c[1] + 1, c[2] + 1 - PX), (c[0] + 1 + PX, c[1] + 1 + 2 * PX, c[2] + 1 + PX), t("timber_frame"))
    # spy holes: the chamber's glow through the drum, one on each side, mid-height
    ym = 1 + n / 2
    for sx, sz in ((0, -1), (-1, 0), (1, 0)):          # not the front: the hatch and plate are there
        x, z = cx + sx * (w / 2 + 0.01), cz + sz * (w / 2 + 0.01)
        if sx:
            glow.box((x - 0.005, ym - 1.5 * PX, z - 1.5 * PX), (x + 0.005, ym + 1.5 * PX, z + 1.5 * PX), t("ember_grate"))
        else:
            glow.box((x - 1.5 * PX, ym - 1.5 * PX, z - 0.005), (x + 1.5 * PX, ym + 1.5 * PX, z + 0.005), t("ember_grate"))
    glow.box((cx - stack + PX, cap - 3 * PX, cz - stack + PX), (cx + stack - PX, cap - 2.5 * PX, cz + stack - PX), t("ember_grate"))
    damper = Part("damper")
    damper.box((cx - lip, cap + PX, cz - lip), (cx + lip, cap + 2 * PX, cz + lip), t("clay_hatch"))
    damper.box((cx - PX / 2, cap + 2 * PX, cz - lip + PX), (cx + PX / 2, cap + 4 * PX, cz + lip - PX), t("timber_frame"))
    return Sculpt("hearth", body, Signature("damper", damper, (cx, cap + 1.5 * PX, cz - lip), "x", "rock", 18),
                  [Dressing("fire", glow, {"when": ["working"], "lit": True}), Dressing("fire", glow, {"when": ["hot"], "lit": True})])


def octagon_corners(part: Part, cx: float, cz: float, a: float, c: float, y0: float, y1: float, tex) -> None:
    """Only the cut corners of an octagon whose sides are whole cells: each fills the corner to the cell inside it."""
    probe = Part("probe")
    octagon(probe, cx, cz, a, a, c, y0, y1, tex)
    part.boxes += [b for b in probe.boxes if b.turn]


def firemouth(body: Part, glow: Part, t, side: str, out: tuple, mid: float, span: tuple) -> None:
    """An arched stoke hole in the firebox's side: a stone surround a texel proud, its throat dark, its fire a dressing."""
    x0, y, z0, x1, z1 = span
    half = 3 * PX
    if out[1]:
        z = z1 if out[1] > 0 else z0
        f = lambda a0, b0, a1, b1, d: ((mid + a0, y + b0, z), (mid + a1, y + b1, z + out[1] * d))
        for lo, hi in (f(-half - 2 * PX, 2 * PX, -half, 11 * PX, PX), f(half, 2 * PX, half + 2 * PX, 11 * PX, PX),
                       f(-half - 2 * PX, 11 * PX, half + 2 * PX, 13 * PX, PX)):
            body.box(lo, hi, t("stone_footing"))
        body.box(*f(-half, 2 * PX, half, 11 * PX, 0.3 * PX), t("sooty_brick"))
        glow.box(*f(-half + PX, 3 * PX, half - PX, 9 * PX, 0.5 * PX), t("ember_grate"))
    else:
        x = x1 if out[0] > 0 else x0
        f = lambda a0, b0, a1, b1, d: ((x, y + b0, mid + a0), (x + out[0] * d, y + b1, mid + a1))
        for lo, hi in (f(-half - 2 * PX, 2 * PX, -half, 11 * PX, PX), f(half, 2 * PX, half + 2 * PX, 11 * PX, PX),
                       f(-half - 2 * PX, 11 * PX, half + 2 * PX, 13 * PX, PX)):
            body.box(lo, hi, t("stone_footing"))
        body.box(*f(-half, 2 * PX, half, 11 * PX, 0.3 * PX), t("sooty_brick"))
        glow.box(*f(-half + PX, 3 * PX, half - PX, 9 * PX, 0.5 * PX), t("ember_grate"))


# ---- Bloomery --------------------------------------------------------------------------------------------------------

def bloomery(p: Pattern) -> Sculpt:
    t = sheet("hearth")
    body = Part("body")
    cx = cz = 1.5
    footing = {"side": t("stone_footing"), "up": t("stone_footing"), "down": t("stone_footing")}
    throat = p.h - 2                                    # the R ring; M (air) over it
    brick = {"side": t("fired_brick_wall"), "up": t("sooty_brick"), "down": t("sooty_brick")}
    soot = {"side": t("sooty_brick"), "up": t("sooty_brick"), "down": t("sooty_brick")}
    # the base ring on a stone footing: the blowing side (north) and the plate (south) in brick, the bellows' tuyere
    # housings in the flanks with the bellows lying out from them
    octagon(body, cx, cz, 1.5 + PX, 1.5 + PX, 1 + PX * 0.41, p.cells("C")[0][1], p.cells("C")[0][1] + 4 * PX, footing, hole=(0.5, 0.5), inside=False)
    for c in replaced(p, "CP"):
        body.box(c, (c[0] + 1, c[1] + 1, c[2] + 1), brick, skip=("down",))
    for c in p.cells("P"):
        if p.key(c) in p.plate_keys:
            plaque(body, c, p.plate_face, t("clay_hatch"), t("timber_frame"))
    boards = Part("bellows")
    y1 = p.cells("B")[0][1]
    for c in replaced(p, "B"):
        bellows(body, boards, t, c, -1 if c[0] < cx else 1, cx)
    # the shaft: lashed courses battered in a texel a course, sooty toward the throat
    levels = list(range(y1 + 1, throat))
    a = 1.5
    for i, y in enumerate(levels):
        a = max(1.25, 1.5 - i * PX)
        octagon(body, cx, cz, a, a, a - 0.5, y, y + 1, brick if i < len(levels) / 2 else soot, hole=(0.5, 0.5))
        if i % 2 == 0:
            octagon(body, cx, cz, a + 1.5 * PX, a + 1.5 * PX, a - 0.5 + 0.6 * PX, y + 6 * PX, y + 10 * PX,
                    {"side": t("rope_lashing"), "up": t("timber_frame"), "down": None}, hole=(a - PX, a - PX), inside=False)
    lip = a + PX
    octagon(body, cx, cz, lip, lip, lip - 0.5, throat, throat + 0.75, soot, hole=(0.5, 0.5))
    octagon(body, cx, cz, lip + PX, lip + PX, lip - 0.5, throat + 0.75, throat + 1, soot, hole=(0.5, 0.5))
    # the charging ladder up the north face, and its ledge at the throat
    face = cz - 1.5 - 2 * PX
    for x in (cx - 5 * PX, cx + 3 * PX):
        body.box((x, y1 + 1, face), (x + 2 * PX, throat + 0.5, face + 1.5 * PX), t("timber_frame"))
    for i in range(int((throat - y1 - 1) * 4)):
        y = y1 + 1 + (i + 0.5) / 4
        body.box((cx - 3 * PX, y, face + 0.25 * PX), (cx + 3 * PX, y + PX, face + 1.25 * PX), t("timber_frame"))
    body.box((cx - 0.75, throat - 2 * PX, face - 7 * PX), (cx + 0.75, throat, cz - lip + PX), t("plank_deck"))
    for x in (cx - 0.75, cx + 0.75 - 2 * PX):          # its brackets, pegged into the stack
        body.box((x, throat - 8 * PX, face - 6 * PX), (x + 2 * PX, throat - 2 * PX, face), t("timber_frame"))
    glow = Part("glow")
    for s in (-1, 1):
        glow.box((cx - 0.5, throat, cz + s * 0.49), (cx + 0.5, throat + 0.9, cz + s * 0.48), t("ember_grate"))
        glow.box((cx + s * 0.49, throat, cz - 0.48), (cx + s * 0.48, throat + 0.9, cz + 0.48), t("ember_grate"))
    return Sculpt("hearth", body, Signature("bellows", boards, (cx, y1 + 0.75, cz), "y", "slide", -4),
                  [Dressing("glow", glow, {"when": ["working"], "lit": True}), Dressing("glow", glow, {"when": ["hot"], "lit": True})])


def bellows(body: Part, boards: Part, t, c: Vec3, side: int, cx: float) -> None:
    """A wedge bellows lying out from a flank cell, its nozzle in the cell's tuyere housing: a fixed board, the hide
    bag, and the top board that pumps (on `boards`, the signature). It reaches a block past the frame, to be seen."""
    x, y, z = c
    inner = x + 1 if side < 0 else x                    # the face toward the shaft
    X = lambda a: inner + side * a                      # a blocks out from the shaft
    span = lambda a, b: (min(X(a), X(b)), max(X(a), X(b)))
    z0, z1 = z + 2 * PX, z + 14 * PX
    lo, hi = span(0, 8 * PX)                            # the tuyere housing that closes the shaft here
    body.box((lo, y, z), (hi, y + 1, z + 1), {"side": t("fired_brick_wall"), "up": t("sooty_brick"), "down": None})
    lo, hi = span(8 * PX, 30 * PX)
    body.box((lo, y, z0), (hi, y + 2 * PX, z1), t("timber_frame"))
    for (a, b, top) in ((10 * PX, 16 * PX, 5 * PX), (16 * PX, 22 * PX, 8 * PX), (22 * PX, 29 * PX, 10 * PX)):
        l, h = span(a, b)
        body.box((l, y + 2 * PX, z0 + PX), (h, y + 2 * PX + top, z1 - PX), t("rawhide_panel"))
    l, h = span(8 * PX, 10 * PX)
    body.box((l, y + 3 * PX, z + 6 * PX), (h, y + 6 * PX, z + 10 * PX), t("sooty_brick"))      # the nozzle
    for a in (16 * PX, 22 * PX):                        # lashings round the bag's folds
        l, h = span(a - 0.5 * PX, a + 0.5 * PX)
        body.box((l, y + 2 * PX, z0 + 0.5 * PX), (h, y + 11 * PX, z1 - 0.5 * PX), t("rope_lashing"))
    l, h = span(9 * PX, 30 * PX)
    boards.box((l, y + 12 * PX, z0), (h, y + 13.5 * PX, z1), t("timber_frame"))
    l, h = span(30 * PX, 36 * PX)
    boards.box((l, y + 12 * PX, z + 7 * PX), (h, y + 13.5 * PX, z + 9 * PX), t("timber_frame"))  # the handle


# ---- Greenhouse ------------------------------------------------------------------------------------------------------

def greenhouse(p: Pattern) -> Sculpt:
    """A Mill glasshouse: an oak dwarf wall with a sill, oak-and-strap glazing bars in every pane cell (the sheets have
    no glass), copper-capped corner posts, a pitched roof of rafters and purlins at 22.5 degrees over the roof layer
    with copper gutters, painted barge boards and brass finials; the copper stove in the front wall with its flue up
    through the roof. The ridge lantern's louvres rock over the kept vent; the stove's door and flue cap glow while
    it burns."""
    t = sheet("mill")
    w, d, roof = p.w, p.d, p.h - 1
    body = Part("body")
    oak = {"side": t("oak_frame_with_iron_strap"), "up": t("oak_floor"), "down": t("oak_floor")}
    base = replaced(p, "F")
    cubes(body, p, base, oak, set(base))
    for lo, hi in rect_ring(-PX, -PX, w + PX, d + PX, 3 * PX):        # the sill cap on the dwarf wall
        body.box((lo[0], 1 - 2 * PX, lo[1]), (hi[0], 1, hi[1]), t("oak_floor"))
    perimeter = lambda c: c[0] in (0, w - 1) or c[2] in (0, d - 1)
    panes = [c for c in p.at if p.key(c) in "GP" or (p.key(c) == "R" and perimeter(c))]
    pane_set = set(panes)
    for c in panes:
        glaze(body, t, c, w, d, pane_set)
    eave = roof + 1
    for x in (0, w - 1):                                # corner posts, copper-capped at the eaves
        for z in (0, d - 1):
            body.box((x + 5 * PX, 1, z + 5 * PX), (x + 11 * PX, eave, z + 11 * PX), oak)
            body.box((x + 4 * PX, eave - 2 * PX, z + 4 * PX), (x + 12 * PX, eave + PX, z + 12 * PX), t("copper_corner"))
    for x in range(2, w - 1, 2):                        # iron tie rods across the span at the eaves
        body.box((x + 7.5 * PX, eave - 2 * PX, 0.5), (x + 8.5 * PX, eave - PX, d - 0.5), t("banded_hoop"))
    # the roof: rafters every block, two purlins a side, the ridge, gutters, gables of bars and painted barge boards
    o, slope = 0.25, 22.5
    half = w / 2 - o
    rise = half * 0.41421356
    ridge = eave + rise
    run = half / 0.92387953 + PX
    rafter = t("oak_frame_with_iron_strap")
    zs = [o + k for k in range(d) if o + k <= d - o]
    for side, x0 in ((1, o), (-1, w - o)):
        turn = ("z", slope * side, (x0, eave, o))
        lo_x, hi_x = (x0, x0 + run) if side > 0 else (x0 - run, x0)
        for z in zs + [d - o]:
            body.box((lo_x, eave, z - PX), (hi_x, eave + 2 * PX, z + PX), rafter, turn=("z", slope * side, (x0, eave, z)))
        for f in (0.35, 0.7):
            a = x0 + side * run * f
            body.box((a - PX, eave + 2 * PX, o), (a + PX, eave + 3.5 * PX, d - o), rafter, turn=turn)
        body.box((min(x0, x0 - side * 3 * PX), eave - 2 * PX, 0), (max(x0, x0 - side * 3 * PX), eave + PX, d), t("copper_pipe"))
        for z in (o - 2 * PX, d - o):                   # barge boards
            body.box((lo_x, eave + 2 * PX, z), (hi_x, eave + 5 * PX, z + 2 * PX), t("painted_plank"), turn=("z", slope * side, (x0, eave, z)))
    body.box((w / 2 - 1.5 * PX, ridge, o - 2 * PX), (w / 2 + 1.5 * PX, ridge + 3 * PX, d - o + 2 * PX), t("copper_pipe"))
    for z in (0.5, d - 0.5):                            # the gable ends: bars up to the slope, a finial at the peak
        k = 0
        while 0.5 + k * 0.5 < w - 0.5 + 1e-6:
            x = 0.5 + k * 0.5
            h = rise * (1 - abs(x - w / 2) / half)
            if h > 2 * PX:
                body.box((x - PX / 2 - PX / 4, eave, z - PX / 2), (x + PX / 2 + PX / 4, eave + h, z + PX / 2), rafter)
            k += 1
        body.box((w / 2 - 1.5 * PX, ridge + 3 * PX, z - 1.5 * PX), (w / 2 + 1.5 * PX, ridge + 9 * PX, z + 1.5 * PX), t("brass_fitting"))
    # the stove in the front wall: copper, its door inside, its plate outside, its flue up through the roof
    sx, sy, sz = p.ctrl
    body.box((sx + PX, sy, sz + 2 * PX), (sx + 15 * PX, sy + 13 * PX, sz + 1),
             {"side": t("riveted_copper_panel"), "north": t("iron_hatch"), "up": t("copper_corner"), "down": None})
    if p.key(p.ctrl) in p.plate_keys:
        plaque(body, p.ctrl, p.plate_face, t("brass_gauge"), t("brass_fitting"))
    top = ridge * 0.5 + eave * 0.5 + 1.25
    fx0, fz0 = sx + 6 * PX, sz + 3 * PX
    body.box((fx0, sy + 13 * PX, fz0), (fx0 + 4 * PX, top, fz0 + 4 * PX), t("copper_pipe"))
    body.box((fx0 - PX, top, fz0 - PX), (fx0 + 5 * PX, top + 2 * PX, fz0 + 5 * PX), t("brass_fitting"))
    body.box((fx0 - 2 * PX, top + 3 * PX, fz0 - 2 * PX), (fx0 + 6 * PX, top + 4 * PX, fz0 + 6 * PX), t("copper_corner"))
    for (a, b) in ((fx0 - PX, top + 2 * PX), (fx0 + 4 * PX, top + 2 * PX)):
        body.box((a, b, fz0 + 1.5 * PX), (a + PX, b + PX, fz0 + 2.5 * PX), t("brass_fitting"))
    fire = Part("fire")
    fire.box((sx + 4 * PX, sy + 3 * PX, sz + 2 * PX - 0.02), (sx + 12 * PX, sy + 9 * PX, sz + 2 * PX - 0.01), t("brass_fitting"))
    fire.box((fx0 + 0.5 * PX, top + 2 * PX + 0.01, fz0 + 0.5 * PX), (fx0 + 3.5 * PX, top + 2 * PX + 0.02, fz0 + 3.5 * PX), t("brass_fitting"))
    # the ridge lantern over the kept vent, and its louvres (the signature)
    vx, vy, vz = p.cells("V")[0]
    for x in (w / 2 - 6 * PX, w / 2 + 4 * PX):
        for z in (vz + PX, vz + 13 * PX):
            body.box((x, ridge - 3 * PX, z), (x + 2 * PX, ridge + 9 * PX, z + 2 * PX), rafter)
    body.box((w / 2 - 8 * PX, ridge + 9 * PX, vz - PX), (w / 2 + 8 * PX, ridge + 11 * PX, vz + 1 + PX), t("copper_corner"))
    louvre = Part("louvre")
    for s in (-1, 1):
        x = w / 2 + s * 6.5 * PX
        louvre.box((x - PX / 2, ridge + PX, vz + 2.5 * PX), (x + PX / 2, ridge + 8 * PX, vz + 13.5 * PX), t("painted_plank"))
    return Sculpt("mill", body, Signature("louvre", louvre, (w / 2, ridge + 4.5 * PX, vz + 0.5), "z", "rock", 22),
                  [Dressing("fire", fire, {"when": ["until:burns_until"], "lit": True})])


def rect_ring(x0: float, z0: float, x1: float, z1: float, t: float):
    """The four sides of a rectangle as (lo, hi) footprints `t` deep, corners once."""
    return [((x0, z0), (x1, z0 + t)), ((x0, z1 - t), (x1, z1)), ((x0, z0 + t), (x0 + t, z1 - t)), ((x1 - t, z0 + t), (x1, z1 - t))]


def glaze(body: Part, t, c: Vec3, w: int, d: int, panes: set) -> None:
    """One pane cell of a wall: a mullion at its near edge and its middle, a rail at its foot (a sill at the bottom
    row), the far mullion and the head rail where the pane ends. The bars stand in the cell's middle plane."""
    x, y, z = c
    corner = x in (0, w - 1) and z in (0, d - 1)
    rail, bar = t("oak_frame_with_iron_strap"), t("oak_floor")
    walls = [("x", z + 0.5, -1 if z == 0 else 1)] if z in (0, d - 1) else []
    walls += [("z", x + 0.5, -1 if x == 0 else 1)] if x in (0, w - 1) else []
    for along, plane, out in walls:
        u = x if along == "x" else z
        nxt = (x + 1, y, z) if along == "x" else (x, y, z + 1)

        def box(u0, u1, y0, y1, depth, tex, ends=False, caps=True):
            """A bar along the wall; its ends (along the wall) and caps (top and bottom) only where they show."""
            faces = {f: tex for f in (("north", "south") if along == "x" else ("west", "east"))}
            if ends:
                faces.update({f: tex for f in (("west", "east") if along == "x" else ("north", "south"))})
            if caps:
                faces.update(up=tex, down=tex)
            if along == "x":
                body.box((u0, y0, plane - depth), (u1, y1, plane + depth), faces)
            else:
                body.box((plane - depth, y0, u0), (plane + depth, y1, u1), faces)
        foot = 2 * PX if y == 1 else 1.5 * PX
        box(u, u + 1, y, y + foot, 1.5 * PX if y == 1 else PX, rail)
        if (x, y + 1, z) not in panes:
            box(u, u + 1, y + 1 - 2 * PX, y + 1, PX, rail)
        if corner:
            continue
        box(u, u + 2 * PX, y + foot, y + 1, PX * 0.75, bar, ends=True, caps=False)
        if nxt not in panes:
            box(u + 1 - 2 * PX, u + 1, y + foot, y + 1, PX * 0.75, bar, ends=True, caps=False)


# ---- Curing chamber --------------------------------------------------------------------------------------------------

def curing_chamber(p: Pattern) -> Sculpt:
    """A Hearth smokehouse: wattle-and-daub walls on a stone footing, half-timbered (corner posts, studs, sill, mid
    rail and wall plate a texel proud, braces in the corner bays), under a steep thatched gable with a lashed ridge
    and stepped daub gable ends; inside, a plank ceiling, the tie beam and the hook ropes the cuts hang from. The smoke
    cowl on the ridge turns."""
    t = sheet("hearth")
    w, d, roof = p.w, p.d, p.h - 1
    body = Part("body")
    walls = replaced(p, "WP")
    kept = set(p.cells("".join(p.keep)))
    cubes(body, p, walls, {"side": t("wattle_and_daub_panel"), "up": t("timber_frame"), "down": t("stone_footing")}, set(walls) | kept)
    timber = t("timber_frame")
    doors = [c for c in kept if c[1] == 0]
    gap = lambda lo, hi: [(lo, hi)] if not doors or not (lo[1] > d - 0.5) else \
        [(lo, (doors[0][0], hi[1])), ((doors[0][0] + 1, lo[1]), hi)]
    for y0, y1, tex in ((0, 3 * PX, t("stone_footing")), (3 * PX, 6 * PX, timber), (1.5 - PX, 1.5 + PX, timber), (roof - 3 * PX, roof, timber)):
        for lo, hi in rect_ring(-PX, -PX, w + PX, d + PX, PX):
            against = ("south",) if hi[1] < 0.5 else ("north",) if lo[1] > d - 0.5 else ("east",) if hi[0] < 0.5 else ("west",)
            for a, b in (gap(lo, hi) if y0 < 2 else [(lo, hi)]):
                body.box((a[0], y0, a[1]), (b[0], y1, b[1]), tex, skip=against + (("down",) if y0 == 0 else ()))
    for x in (0, w):                                    # corner posts
        for z in (0, d):
            body.box((x - 1.5 * PX, 0, z - 1.5 * PX), (x + 1.5 * PX, roof, z + 1.5 * PX), timber)
    for u in (1, w - 1):                                # studs
        for z, back in ((-PX, "south"), (d, "north")):
            body.box((u - PX, 0, z), (u + PX, roof, z + PX), timber, skip=(back, "down"))
        for x, back in ((-PX, "east"), (w, "west")):
            body.box((x, 0, u - PX), (x + PX, roof, u + PX), timber, skip=(back, "down"))
    for dc in doors:                                    # the door's jambs and lintel
        for x in (dc[0] - 2 * PX, dc[0] + 1):
            body.box((x, 0, d), (x + 2 * PX, 2 + 2 * PX, d + 1.5 * PX), timber)
        body.box((dc[0] - 2 * PX, 2, d), (dc[0] + 1 + 2 * PX, 2 + 2 * PX, d + 1.5 * PX), timber)
    for (x, z, sx, along) in ((0, -PX, 1, "x"), (w, -PX, -1, "x"), (0, d, 1, "x"), (w, d, -1, "x"),
                              (-PX, 0, 1, "z"), (-PX, d, -1, "z"), (w, 0, 1, "z"), (w, d, -1, "z")):
        brace(body, timber, x, z, sx, along, 6 * PX, 6 * PX + 1 - 2.5 * PX)
    # the thatch: two slabs at 45 degrees from the eaves to the ridge, overhanging every wall
    eaves, over, gable = roof + 2 * PX, 0.375, 0.25
    rise = d / 2 + over
    ridge = eaves + rise
    run = rise * 1.41421356 + 3 * PX
    thatch = t("thatch")
    for z0, angle in ((-over, -45.0), (d + over, 45.0)):
        lo, hi = (z0, z0 + run) if angle < 0 else (z0 - run, z0)
        body.box((-gable, eaves, lo), (w + gable, eaves + 4 * PX, hi), {"side": thatch, "up": thatch, "down": t("plank_deck")},
                 turn=("x", angle, (0, eaves, z0)))
    body.box((-gable - PX, ridge - PX, d / 2 - 4 * PX), (w + gable + PX, ridge + 5 * PX, d / 2 + 4 * PX), thatch)
    for x in (0.75, w / 2 - 1.5 * PX, w - 0.75 - 3 * PX):
        body.box((x, ridge - 1.5 * PX, d / 2 - 5 * PX), (x + 3 * PX, ridge + 5.5 * PX, d / 2 + 5 * PX), t("rope_lashing"))
    for x0, x1 in ((0, 3 * PX), (w - 3 * PX, w)):      # the gables: daub in half-block courses under the slope
        y = float(roof)
        while y < ridge - 0.25:
            inset = max(0.0, y + 0.5 - eaves - over)
            if inset < d / 2:
                body.box((x0, y, inset), (x1, y + 0.5, d - inset), t("wattle_and_daub_panel"))
            y += 0.5
        body.box((x0 - PX, roof, d / 2 - 1.5 * PX), (x1 + PX, ridge - 2 * PX, d / 2 + 1.5 * PX), timber)
    body.box((1, roof, 1), (w - 1, roof + 2 * PX, d - 1), {"side": t("plank_deck"), "up": None, "down": t("plank_deck")})
    body.box((0, roof - 4 * PX, d / 2 - 2 * PX), (w, roof, d / 2 + 2 * PX), timber)
    for c in p.cells("H"):                              # the hook ropes the cuts hang from
        x, z = c[0] + 0.5, c[2] + 0.5
        body.box((x - 0.5 * PX, c[1] + 6 * PX, z - 0.5 * PX), (x + 0.5 * PX, roof, z + 0.5 * PX), t("rope_lashing"))
        body.box((x - 2.5 * PX, c[1] + 5 * PX, z - 0.5 * PX), (x + 2.5 * PX, c[1] + 6 * PX, z + 0.5 * PX), timber)
    for c in p.cells("".join(p.plate_keys)):
        plaque(body, c, p.plate_face, t("clay_hatch"), timber)
    # the smoke cowl on the ridge: a seat on the body, the hood and its vane turning on it
    cx, cz = w / 2, d / 2
    seat = ridge + 5 * PX
    body.box((cx - 3 * PX, seat, cz - 3 * PX), (cx + 3 * PX, seat + 3 * PX, cz + 3 * PX), timber)
    cowl = Part("cowl")
    h0 = seat + 3 * PX
    cowl.box((cx - 4 * PX, h0, cz + 3 * PX), (cx + 4 * PX, h0 + 7 * PX, cz + 4 * PX), t("plank_deck"))
    for s in (-1, 1):
        cowl.box((cx + s * 3 * PX, h0, cz - 3 * PX), (cx + s * 4 * PX, h0 + 7 * PX, cz + 3 * PX), t("plank_deck"))
    cowl.box((cx - 5 * PX, h0 + 7 * PX, cz - 5 * PX), (cx + 5 * PX, h0 + 9 * PX, cz + 5 * PX), thatch)
    cowl.box((cx - 0.5 * PX, h0 + 2 * PX, cz + 4 * PX), (cx + 0.5 * PX, h0 + 7 * PX, cz + 10 * PX), timber)
    return Sculpt("hearth", body, Signature("cowl", cowl, (cx, h0, cz), "y", "spin"))


def brace(body: Part, tex: str, x: float, z: float, sx: int, along: str, y0: float, y1: float) -> None:
    """A brace a texel proud of a wall, at 45 degrees from the foot of a corner post up into its bay."""
    run = (y1 - y0) * 1.41421356
    if along == "x":
        x0 = x + sx * 1.5 * PX
        lo, hi = (x0, x0 + run) if sx > 0 else (x0 - run, x0)
        body.box((lo, y0, z), (hi, y0 + 2 * PX, z + PX), tex, turn=("z", 45.0 * sx, (x0, y0, z)))
    else:
        z0 = z + sx * 1.5 * PX
        lo, hi = (z0, z0 + run) if sx > 0 else (z0 - run, z0)
        body.box((x, y0, lo), (x + PX, y0 + 2 * PX, hi), tex, turn=("x", -45.0 * sx, (x, y0, z0)))


MACHINES = {"kiln_": (kiln, 1), "bloomery_": (bloomery, 1), "curing_chamber": (curing_chamber, 2), "greenhouse_": (greenhouse, None)}


def maker(name: str):
    for prefix, entry in MACHINES.items():
        if name == prefix or (prefix.endswith("_") and name.startswith(prefix)):
            return entry
    return None
