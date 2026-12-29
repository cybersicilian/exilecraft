"""The bloomery, 3 to 8 high (#2550), Hearth: a battered octagonal clay shaft, sooty toward its flared throat, lashed
with rope hoops on a stone footing; a charging ladder up the back to a plank ledge; a wedge bellows lying out from
each flank (a block past the frame, to be seen), whose top boards pump (the signature); the throat glows while it
works or is hot. The sinking charge stays BloomeryShaftDressing (Java)."""
from __future__ import annotations

from _family import PX, Dressing, Part, Pattern, Sculpt, Signature, Vec3, cubes, octagon, plaque, rect_ring, replaced, sheet  # noqa: F401

FAMILY, ACT = 'bloomery_', 1


def sculpt(p: Pattern) -> Sculpt:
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
            plaque(body, c, p.plate_face, t("face_bloomery"), t("timber_frame"))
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
