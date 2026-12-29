"""The curing chamber (#2550), Hearth."""
from __future__ import annotations

from _family import PX, Dressing, Part, Pattern, Sculpt, Signature, Vec3, cubes, octagon, plaque, rect_ring, replaced, sheet  # noqa: F401

FAMILY, ACT = 'curing_chamber', 2


def sculpt(p: Pattern) -> Sculpt:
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
        plaque(body, c, p.plate_face, t("face_curing_chamber"), timber)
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
