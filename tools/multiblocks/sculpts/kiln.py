"""The kiln, sizes 1 to 5 and mirrored (#2550), Hearth: an octagonal bottle kiln. A stone footing, timber bonts and a
sooty cornice round the brick drum; a corbelled crown closing like a dome to its stack (the bottle's shoulder); a clay
damper rocking on the stack (the signature); firemouths in the firebox, a timber lintel over the kept hatch, the plate
on its control cell. While it fires or is hot, the spy holes, the firemouths and the stack's mouth glow."""
from __future__ import annotations

import math

from _family import PX, Dressing, Part, Pattern, Sculpt, Signature, Vec3, cubes, octagon, plaque, rect_ring, replaced, sheet  # noqa: F401

FAMILY, ACT = 'kiln_', 1


def sculpt(p: Pattern) -> Sculpt:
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
