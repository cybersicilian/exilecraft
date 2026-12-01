"""Door and trapdoor joinery for the fruit woods (designs_fruitwoods.py draws them).

Each wood has its own motif, taken from the tree or the trade around it, not the redwood's panes in new colours.
Art is 16 px wide; a door is 32 rows (top half then bottom half), a trapdoor 16. Letters are pieces of wood (each
bevelled as its own piece, grain along its long side), '.' is open, 'c' a carved groove, 'h' hinge, 'k' knob or
boss, 'i' studs and bars (metal). Some motifs are hand-drawn ASCII; the geometric ones (braces, chevrons,
lozenges, arches, saltires) are computed by `paint` so their diagonals stay true.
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


# ---------------------------------------------------------------- pear: a luthier's door (f-holes, purfling, rosette)

PEAR_DOOR = [
    "TTTTTTTTTTTTTTTT",
    "TTTTTTTTTTTTTTTT",
    "hLPPPPPPPPPPPPRR",
    "hLPPP..PP..PPPRR",
    "LLPPP.PPPP.PPPRR",
    "LLPPP.PPPP.PPPRR",
    "LLPP...PP...PPRR",
    "LLPPP.PPPP.PPPRR",
    "LLPPP.PPPP.PPPRR",
    "LLPP..PPPP..PPRR",
    "LLPPPPPPPPPPPPRR",
    "LLPPPPPPPPPPPPRR",
    "MMMMMMMMMMMMMMMM",
    "MMMMMMMMMMMMMMMM",
    "LLQQQQQQQQQQQQRR",
    "LLQcccccccccQQRR",
    "LLQcQQQQQQQcQQRR",
    "LLQcQQQQQQQcQQRR",
    "LLQcQQQQQQQckkRR",
    "LLQcQQQQQQQckkRR",
    "LLQcQQQQQQQcQQRR",
    "LLQcQQQQQQQcQQRR",
    "LLQcQQQQQQQcQQRR",
    "LLQcQQQQQQQcQQRR",
    "LLQcQQQQQQQcQQRR",
    "LLQcQQQQQQQcQQRR",
    "LLQcccccccccQQRR",
    "LLQQQQQQQQQQQQRR",
    "hLQQQQQQQQQQQQRR",
    "hLQQQQQQQQQQQQRR",
    "BBBBBBBBBBBBBBBB",
    "BBBBBBBBBBBBBBBB",
]
PEAR_TRAP = [
    "TTTTTTTTTTTTTTTT",
    "TTTTTTTTTTTTTTTT",
    "LLPPPPPPPPPPPPRR",
    "LLPPPPccccPPPPRR",
    "LLPPPcPPPPcPPPRR",
    "LLPPcPP..PPcPPRR",
    "LLPPcP....PcPPRR",
    "LLPPcP....PcPPRR",
    "LLPPcP....PcPPRR",
    "LLPPcP....PcPPRR",
    "LLPPcPP..PPcPPRR",
    "LLPPPcPPPPcPPPRR",
    "LLPPPPccccPPPPRR",
    "LLPPPPPPPPPPPPRR",
    "BBBBBBBBBBBBBBBB",
    "BBBBBBBBBBBBBBBB",
]

# ---------------------------------------------------------------- peach: a blossom cut-out, twin panels, sap/heart slats

_BLOSSOM = ["PPP..PPP", "PP....PP", "P.P..P.P", "...kk...", "...kk...", "P.P..P.P", "PP....PP", "PPP..PPP"]
PEACH_DOOR = (
    ["TTTTTTTTTTTTTTTT"] * 2
    + ["hLPPPPPPPPPPPPRR", "hLPP" + _BLOSSOM[0] + "PPRR"]
    + ["LLPP" + b + "PPRR" for b in _BLOSSOM[1:]]
    + ["LLPPPPPPPPPPPPRR"]
    + ["MMMMMMMMMMMMMMMM"] * 2
    + ["LLAAAAAVVBBBBBRR"] * 4
    + ["LLAAAAAVVBBBkkRR"] * 2
    + ["LLAAAAAVVBBBBBRR"] * 4
    + ["hLAAAAAVVBBBBBRR"] * 2
    + ["LLAAAAAVVBBBBBRR"] * 4
    + ["DDDDDDDDDDDDDDDD"] * 2
)
PEACH_TRAP = (
    ["TTTTTTTTTTTTTTTT"] * 2
    + ["LLaaaaaaaaaaaaRR"] * 2 + ["LL............RR"]
    + ["LLbbbbbbbbbbbbRR"] * 2 + ["LL............RR"]
    + ["LLddddddddddddRR"] * 2 + ["LL............RR"]
    + ["LLeeeeeeeeeeeeRR"] * 2 + ["LL............RR"]
    + ["BBBBBBBBBBBBBBBB"] * 2
)
PEACH_SAP = "ad"  # pieces cut from the pale sapwood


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


LYCHEE_DOOR = _ledged(32, (3, 27), (3, 28), (7, 8), knob=(17, 18))
LYCHEE_TRAP = _ledged(16, (1, 13), (1, 14), None)


# ---------------------------------------------------------------- mango: herringbone boards under a three-light transom

def _chevron(x: int, y: int) -> str:
    k = ((x + y) if x < 8 else (15 - x + y)) // 3
    return ("ab" if x < 8 else "cd")[k % 2]


def _mango_door(x, y):
    f = frame(x, y, 32, hinges=(3, 4, 26, 27), knob=(17, 18), rails=(5,))
    if f:
        return f
    if y < 5:
        return "m" if x in (6, 9) else "."
    return _chevron(x, y)


MANGO_DOOR = paint(32, _mango_door)
MANGO_TRAP = paint(16, lambda x, y: frame(x, y, 16) or _chevron(x, y))


# ---------------------------------------------------------------- mangosteen: heavy studded planks, barred grille, straps

_BOARDS = "AAABBBCCCCDDDEEE"


def _mangosteen_door(x, y):
    if y in (6, 25) and x < 10:
        return "h"
    if y in (18, 19) and x in (11, 12):
        return "k"
    if y in (2, 15, 21, 29) and x in (1, 4, 7, 11, 14):
        return "i"
    if 8 <= y <= 13 and 4 <= x <= 11:
        if y in (8, 13) or x in (4, 11):
            return "W"
        return "i" if x in (6, 9) else "."
    return _BOARDS[x]


def _mangosteen_trap(x, y):
    if y in (3, 12):
        return "h"
    if y in (7, 8) and x in (4, 11):
        return "i"
    return _BOARDS[x]


MANGOSTEEN_DOOR = paint(32, _mangosteen_door)
MANGOSTEEN_TRAP = paint(16, _mangosteen_trap)


# ---------------------------------------------------------------- durian: a lozenge window, a raised diamond, four spikes

def _durian_door(x, y):
    f = frame(x, y, 32, hinges=(2, 3, 26, 27), knob=(18, 19), rails=(12,))
    if f:
        return f
    if y < 12:
        return "." if abs(x - 7.5) + abs(y - 6.5) <= 4 else "P"
    return "D" if abs(x - 7.5) + abs(y - 21.5) <= 5 else "Q"


def _durian_trap(x, y):
    f = frame(x, y, 16)
    if f:
        return f
    near = min(abs(x - cx) + abs(y - cy) for cx in (4.5, 10.5) for cy in (4.5, 10.5))
    return "." if near <= 2 else "P"


DURIAN_DOOR = paint(32, _durian_door)
DURIAN_TRAP = paint(16, _durian_trap)


# ---------------------------------------------------------------- bayberry: a fretwork lattice window (Chinese joinery)

_FRET_DOOR = ["............", ".mmmmmmmmmm.", ".m........m.", ".m.mmmmmm.m.", "mm.m....m.mm",
              ".mmm....mmm.", "mm.m....m.mm", ".m.mmmmmm.m.", ".m........m.", ".mmmmmmmmmm."]
_FRET_TRAP = ["............", ".mmmmmmmmmm.", ".m...mm...m.", ".m.mmmmmm.m.", ".m.m....m.m.", "mmmm.mm.mmmm",
              "mmmm.mm.mmmm", ".m.m....m.m.", ".m.mmmmmm.m.", ".m...mm...m.", ".mmmmmmmmmm.", "............"]


def _bayberry_door(x, y):
    f = frame(x, y, 32, hinges=(2, 3, 26, 27), knob=(18, 19), rails=(12, 22))
    if f:
        return f
    if y < 12:
        return _FRET_DOOR[y - 2][x - 2]
    return "Q" if y < 22 else "S"


BAYBERRY_DOOR = paint(32, _bayberry_door)
BAYBERRY_TRAP = paint(16, lambda x, y: frame(x, y, 16) or _FRET_TRAP[y - 2][x - 2])


# ---------------------------------------------------------------- fig: a round-arched light with a keystone, a blind arch

def _arch(x: float, y: float, cx: float, spring: float, half: float, sill: float) -> bool:
    if y >= spring:
        return abs(x - cx) <= half and y <= sill
    return (x - cx) ** 2 + (y - spring) ** 2 <= (half + 0.6) ** 2


def _fig_door(x, y):
    f = frame(x, y, 32, hinges=(3, 4, 25, 26), knob=(17, 18), rails=(12,))
    if f:
        return f
    if y < 12:
        if y < 4 and x in (7, 8):
            return "K"
        return "." if _arch(x, y, 7.5, 6.5, 2.5, 10) else "P"
    outer, inner = _arch(x, y, 7.5, 19.5, 3.5, 27), _arch(x, y, 7.5, 19.5, 2.5, 26)
    return "c" if outer and not inner else "Q"


def _fig_trap(x, y):
    f = frame(x, y, 16)
    if f:
        return f
    if x not in (4, 5, 7, 8, 10, 11) or not 4 <= y <= 11:
        return "P"
    return "c" if y in (4, 11) else "."  # three slots, their round ends carved


FIG_DOOR = paint(32, _fig_door)
FIG_TRAP = paint(16, _fig_trap)


# ---------------------------------------------------------------- hawthorn: a saltire over the light, battened hedge boards

def _saltire(x, y, x0, y0, w, h) -> str | None:
    u, v = (x - x0) / (w - 1), (y - y0) / (h - 1)
    if abs(u - v) * (w - 1) < 1.1:
        return "x"
    if abs(u + v - 1) * (w - 1) < 1.1:
        return "y"
    return None


def _hawthorn_door(x, y):
    if y in (26, 27) and x < 6 or (y == 26 and x == 6):
        return "h"
    f = frame(x, y, 32, hinges=(3, 4), knob=(17, 18), rails=(12, 21))
    if f:
        return f
    if y < 12:
        return _saltire(x, y, 2, 2, 12, 10) or "."
    return "abcd"[(x - 2) // 3]


HAWTHORN_DOOR = paint(32, _hawthorn_door)
HAWTHORN_TRAP = paint(16, lambda x, y: frame(x, y, 16) or _saltire(x, y, 2, 2, 12, 12) or ".")


# ---------------------------------------------------------------- the table

DOORS: dict[str, tuple[Art, Art, str]] = {  # wood -> (door, trapdoor, pieces cut from the sapwood)
    "pear": (PEAR_DOOR, PEAR_TRAP, ""),
    "peach": (PEACH_DOOR, PEACH_TRAP, PEACH_SAP),
    "lychee": (LYCHEE_DOOR, LYCHEE_TRAP, ""),
    "mango": (MANGO_DOOR, MANGO_TRAP, ""),
    "mangosteen": (MANGOSTEEN_DOOR, MANGOSTEEN_TRAP, ""),
    "durian": (DURIAN_DOOR, DURIAN_TRAP, ""),
    "bayberry": (BAYBERRY_DOOR, BAYBERRY_TRAP, ""),
    "fig": (FIG_DOOR, FIG_TRAP, ""),
    "hawthorn": (HAWTHORN_DOOR, HAWTHORN_TRAP, ""),
}

for _w, (_d, _t, _s) in DOORS.items():
    assert len(_d) == 32 and len(_t) == 16 and all(len(r) == W for r in _d + _t), _w
