"""Door and trapdoor joinery for the fruit woods (designs_fruitwoods.py draws them).

Plain joinery a carpenter would make, one build per wood, the way vanilla's doors differ (oak's four lights, spruce's
boards, birch's grid): frame-and-panel, ledged boards, studded boards, horizontal boards, a braced lower half. No
emblems cut into the wood. Art is 16 px wide; a door is 32 rows (top half then bottom half), a trapdoor 16. Letters
are pieces of wood (each bevelled as its own piece, grain along its long side), '.' is open, 'c' a sunk panel's
groove, 'h' hinge, 'k' knob, 'i' studs, straps and bars (metal).
"""
from __future__ import annotations

from typing import Callable

Art = list[str]
W = 16


def paint(rows: int, at: Callable[[int, int], str]) -> Art:
    return ["".join(at(x, y) for x in range(W)) for y in range(rows)]


def frame(x: int, y: int, rows: int, hinges=(), knob=(), rails=()) -> str | None:
    """A door or trapdoor frame: top rail (rows 0-1), stiles (cols 0-1, 14-15), the bottom rail, extra rails
    (row pairs), hinge rows on the left stile and a 2x2 knob at cols 12-13. None means 'inside the frame'."""
    if x == 0 and y in hinges:
        return "h"
    if y in knob and x in (12, 13):
        return "k"
    if y < 2:
        return "T"
    if y >= rows - 2:
        return "B"
    for r in rails:
        if y in (r, r + 1):
            return "M"
    if x < 2:
        return "L"
    if x > 13:
        return "R"
    return None


def box(x: int, y: int, x0: int, y0: int, w: int, h: int) -> bool:
    return x0 <= x < x0 + w and y0 <= y < y0 + h


def outline(x: int, y: int, x0: int, y0: int, w: int, h: int) -> bool:
    return box(x, y, x0, y0, w, h) and not box(x, y, x0 + 1, y0 + 1, w - 2, h - 2)


def _saltire(x, y, x0, y0, w, h) -> str | None:
    u, v = (x - x0) / (w - 1), (y - y0) / (h - 1)
    if abs(u - v) * (w - 1) < 1.1:
        return "x"
    if abs(u + v - 1) * (w - 1) < 1.1:
        return "y"
    return None


BOARDS = "abdefgjlnopq"  # piece letters for runs of boards (h, i, k and c are taken)


# ---------------------------------------------------------------- pear: frame and panel, four lights over a sunk panel

def _pear_door(x, y):
    f = frame(x, y, 32, hinges=(3, 4, 27, 28), knob=(18, 19), rails=(14,))
    if f:
        return f
    if y < 14:
        return "." if any(box(x, y, x0, y0, 3, 3) for x0 in (4, 9) for y0 in (4, 9)) else "P"
    return "c" if outline(x, y, 4, 18, 8, 10) else "Q"


def _pear_trap(x, y):
    f = frame(x, y, 16)
    if f:
        return f
    if box(x, y, 6, 3, 4, 2) or box(x, y, 6, 11, 4, 2):
        return "."
    return _saltire(x, y, 2, 2, 12, 12) or "P"


# ---------------------------------------------------------------- peach: sap and heart boards on ledges, a transom light

def _peach_door(x, y):
    if x == 0 and y in (10, 11, 24, 25):
        return "h"
    if y in (17, 18) and x in (12, 13):
        return "k"
    if y in (10, 11):
        return "M"
    if y in (24, 25):
        return "N"
    if outline(x, y, 2, 2, 12, 7) or (x in (7, 8) and 2 <= y < 9):
        return "m"
    if box(x, y, 3, 3, 10, 5):
        return "."
    return "abde"[x // 4]


def _peach_trap(x, y):
    if y in (2, 3):
        return "M"
    if y in (12, 13):
        return "N"
    if outline(x, y, 2, 5, 12, 5) or (x in (7, 8) and 5 <= y < 10):
        return "m"
    if box(x, y, 3, 6, 10, 3):
        return "."
    return "abde"[x // 4]


PEACH_SAP = "bd"  # every other board cut from the pale sapwood


# ---------------------------------------------------------------- lychee: ledged and braced boards, a ringed peephole

def _ledged(rows: int, ledges: tuple[int, int], hinge_rows, peep: tuple[int, int] | None, knob=()) -> Art:
    top, bottom = ledges
    span = bottom - top - 2

    def at(x, y):
        if y in knob and x in (12, 13):
            return "k"
        if y in (top, top + 1, bottom, bottom + 1):
            return "h" if (y in hinge_rows and x < 5) else ("Z" if y < bottom else "Y")
        if peep:
            px, py = peep
            if px <= x <= px + 1 and py <= y <= py + 1:
                return "."
            if (px <= x <= px + 1 and y in (py - 1, py + 2)) or (py <= y <= py + 1 and x in (px - 1, px + 2)):
                return "i"
        if top + 1 < y < bottom:
            bx = 1 + (bottom - 1 - y) * 12 / span
            if 0 <= x - bx < 2.2:
                return "X"
        return "ABCD"[x // 4]
    return paint(rows, at)


# ---------------------------------------------------------------- mango: two tall lights over two sunk panels

def _mango_door(x, y):
    f = frame(x, y, 32, hinges=(3, 4, 27, 28), knob=(18, 19), rails=(14,))
    if f:
        return f
    if y < 14:
        return "." if box(x, y, 4, 3, 3, 9) or box(x, y, 9, 3, 3, 9) else "P"
    return "c" if outline(x, y, 3, 17, 4, 11) or outline(x, y, 9, 17, 4, 11) else "Q"


def _mango_trap(x, y):
    return frame(x, y, 16) or ("." if box(x, y, 4, 3, 3, 10) or box(x, y, 9, 3, 3, 10) else "P")


# ---------------------------------------------------------------- mangosteen: narrow studded boards, a barred grille

def _grille(x, y, y0, h) -> str | None:
    if box(x, y, 5, y0, 7, h):
        return "." if (x - 5) % 2 == 0 else "i"
    return None


def _mangosteen_door(x, y):
    if x == 0 and y in (3, 4, 27, 28):
        return "h"
    if y in (18, 19) and x in (12, 13):
        return "k"
    if y in (4, 16, 27) and x % 3 == 1:
        return "i"
    return _grille(x, y, 7, 4) or BOARDS[x // 2]


def _mangosteen_trap(x, y):
    if y in (2, 13) and x % 3 == 1:
        return "i"
    return _grille(x, y, 6, 4) or BOARDS[x // 2]


# ---------------------------------------------------------------- durian: framed horizontal boards under three lights

def _durian_door(x, y):
    f = frame(x, y, 32, hinges=(3, 4, 27, 28), knob=(18, 19))
    if f:
        return f
    if any(box(x, y, x0, 4, 2, 3) for x0 in (3, 7, 11)):
        return "."
    return BOARDS[(y - 2) // 3 % len(BOARDS)]


def _durian_trap(x, y):
    f = frame(x, y, 16)
    if f:
        return f
    if any(box(x, y, x0, 7, 2, 2) for x0 in (3, 7, 11)):
        return "."
    return BOARDS[(y - 2) // 3]


# ---------------------------------------------------------------- bayberry: six small lights over one sunk panel

def _six(x, y, y0s) -> bool:
    return any(box(x, y, x0, y0, 2, 3) for x0 in (3, 7, 11) for y0 in y0s)


def _bayberry_door(x, y):
    f = frame(x, y, 32, hinges=(3, 4, 27, 28), knob=(19, 20), rails=(16,))
    if f:
        return f
    if y < 16:
        return "." if _six(x, y, (4, 9)) else "P"
    return "c" if outline(x, y, 3, 19, 10, 9) else "Q"


def _bayberry_trap(x, y):
    return frame(x, y, 16) or ("." if _six(x, y, (3, 9)) else "P")


# ---------------------------------------------------------------- fig: cottage boards, strap hinges, one framed light

def _fig_door(x, y):
    if y < 2:
        return "T"
    if y >= 30:
        return "B"
    if y in (5, 25) and x < 7:
        return "i"
    if y in (17, 18) and x in (12, 13):
        return "k"
    if outline(x, y, 5, 7, 6, 6):
        return "m"
    if box(x, y, 6, 8, 4, 4):
        return "."
    return BOARDS[x // 3]


def _fig_trap(x, y):
    if y in (3, 12) and x < 7:
        return "i"
    if outline(x, y, 5, 5, 6, 6):
        return "m"
    if box(x, y, 6, 6, 4, 4):
        return "."
    return BOARDS[x // 3]


# ---------------------------------------------------------------- hawthorn: a wide light over a braced lower half

def _hawthorn_door(x, y):
    f = frame(x, y, 32, hinges=(3, 4, 27, 28), knob=(18, 19), rails=(14,))
    if f:
        return f
    if y < 14:
        if x in (7, 8) and 3 <= y < 12:
            return "m"
        return "." if box(x, y, 3, 3, 10, 9) else "P"
    return _saltire(x, y, 2, 16, 12, 14) or "abde"[(x - 2) // 3]


def _hawthorn_trap(x, y):
    f = frame(x, y, 16)
    if f:
        return f
    if box(x, y, 3, 7, 2, 2) or box(x, y, 11, 7, 2, 2):
        return "."
    return _saltire(x, y, 2, 2, 12, 12) or "abde"[(x - 2) // 3]


# ---------------------------------------------------------------- olive: horizontal boards, three iron straps

def _olive_door(x, y):
    if x == 0 and y in (4, 5, 26, 27):
        return "h"
    if y in (17, 18) and x in (12, 13):
        return "k"
    if y in (4, 15, 26) and x < 11:
        return "i"
    if box(x, y, 6, 7, 4, 3):
        return "."
    return BOARDS[(y // 3) % len(BOARDS)]


def _olive_trap(x, y):
    if y in (3, 12) and x < 11:
        return "i"
    return BOARDS[(y // 3) % len(BOARDS)]


# ---------------------------------------------------------------- pawpaw: frame, two narrow lights, three flat panels

def _pawpaw_door(x, y):
    f = frame(x, y, 32, hinges=(3, 4, 27, 28), knob=(17, 18), rails=(13, 21))
    if f:
        return f
    if y < 13:
        if x in (7, 8):
            return "m"
        return "." if box(x, y, 3, 3, 10, 8) else "P"
    if y < 21:
        return "c" if outline(x, y, 3, 15, 10, 6) else "Q"
    return "c" if outline(x, y, 3, 23, 10, 7) else "S"


def _pawpaw_trap(x, y):
    f = frame(x, y, 16, rails=(7,))
    if f:
        return f
    return "c" if outline(x, y, 3, 2, 10, 5) or outline(x, y, 3, 9, 10, 5) else ("P" if y < 7 else "Q")


# ---------------------------------------------------------------- guava: studded vertical boards, a small grille

def _guava_door(x, y):
    if x == 0 and y in (5, 6, 25, 26):
        return "h"
    if y in (17, 18) and x in (12, 13):
        return "k"
    if x % 4 == 1 and y % 6 == 2:
        return "i"
    if box(x, y, 5, 5, 6, 5):
        return "i" if (x - 5) % 2 == 1 else "."
    return BOARDS[x // 4]


def _guava_trap(x, y):
    if x % 4 == 1 and y % 6 == 2:
        return "i"
    if box(x, y, 5, 5, 6, 6):
        return "i" if (x - 5) % 2 == 1 else "."
    return BOARDS[x // 4]


# ---------------------------------------------------------------- starfruit: frame with a five-pointed light, braced below

STAR = {(7, 3), (8, 3), (6, 5), (7, 4), (8, 4), (9, 5), (3, 6), (4, 6), (5, 6), (6, 6), (7, 6), (8, 6), (9, 6), (10, 6),
        (11, 6), (12, 6), (5, 7), (6, 7), (7, 7), (8, 7), (9, 7), (10, 7), (6, 8), (7, 8), (8, 8), (9, 8), (5, 9),
        (6, 9), (9, 9), (10, 9), (4, 10), (5, 10), (10, 10), (11, 10), (7, 5), (8, 5)}


def _starfruit_door(x, y):
    f = frame(x, y, 32, hinges=(3, 4, 27, 28), knob=(18, 19), rails=(14,))
    if f:
        return f
    if y < 14:
        return "." if (x, y) in STAR else "P"
    return _saltire(x, y, 2, 16, 12, 14) or "abde"[(x - 2) // 3]


def _starfruit_trap(x, y):
    f = frame(x, y, 16)
    if f:
        return f
    return "." if (x, y - 1) in STAR else "P"


# ---------------------------------------------------------------- the table

DOORS: dict[str, tuple[Art, Art, str]] = {  # wood -> (door, trapdoor, pieces cut from the sapwood)
    "pear": (paint(32, _pear_door), paint(16, _pear_trap), ""),
    "peach": (paint(32, _peach_door), paint(16, _peach_trap), PEACH_SAP),
    "lychee": (_ledged(32, (3, 27), (3, 28), (7, 8), knob=(17, 18)), _ledged(16, (1, 13), (1, 14), None), ""),
    "mango": (paint(32, _mango_door), paint(16, _mango_trap), ""),
    "mangosteen": (paint(32, _mangosteen_door), paint(16, _mangosteen_trap), ""),
    "durian": (paint(32, _durian_door), paint(16, _durian_trap), ""),
    "bayberry": (paint(32, _bayberry_door), paint(16, _bayberry_trap), ""),
    "fig": (paint(32, _fig_door), paint(16, _fig_trap), ""),
    "hawthorn": (paint(32, _hawthorn_door), paint(16, _hawthorn_trap), ""),
    "olive": (paint(32, _olive_door), paint(16, _olive_trap), ""),
    "pawpaw": (paint(32, _pawpaw_door), paint(16, _pawpaw_trap), ""),
    "guava": (paint(32, _guava_door), paint(16, _guava_trap), ""),
    "starfruit": (paint(32, _starfruit_door), paint(16, _starfruit_trap), ""),
}

for _w, (_d, _t, _s) in DOORS.items():
    assert len(_d) == 32 and len(_t) == 16 and all(len(r) == W for r in _d + _t), _w
