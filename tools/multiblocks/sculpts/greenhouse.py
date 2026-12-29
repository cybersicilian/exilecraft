"""The greenhouse, 5x5, 7x7 and 9x9 (#2550), Mill."""
from __future__ import annotations

from _family import PX, Dressing, Part, Pattern, Sculpt, Signature, Vec3, cubes, octagon, plaque, rect_ring, replaced, sheet  # noqa: F401

FAMILY, ACT = 'greenhouse_', None


def sculpt(p: Pattern) -> Sculpt:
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
        plaque(body, p.ctrl, p.plate_face, t("face_greenhouse"), t("brass_fitting"))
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
