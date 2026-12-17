"""Ways a people writes its figures, as skeletons on the glyph lattice (glyphs.py): the header's `# script.figures:`.

`tally` (glyphs.figure) is the default and the only one for bases over twelve. The others each take bases to ten or
twelve; like the letters, every two figures of a set differ by at least two pixels (check.py)."""
from __future__ import annotations

from glyphs import LX, Skel, figure


def dots(n: int) -> Skel:
    """A peck for each one, a bar under them for five; zero an open shell."""
    if n == 0:
        return [[(0, 3), (1, 2), (3, 2), (4, 3), (3, 4), (1, 4), (0, 3)]]
    fives, ones = divmod(n, 5)
    at = [(0, 2), (2, 2), (4, 2), (2, 0)] if ones != 1 else [(2, 2)]
    return [[(x, y), (x, y + 1)] for x, y in at[:ones]] + [[(0, 5), (LX, 5)]] * fives


def staff(n: int) -> Skel:
    """A staff with arms: right, left or both, at the head for one to three, the waist for four to six, the foot for
    seven to nine; ten and eleven take the head's and the foot's together. Zero is a ring on the staff's head."""
    stem: Skel = [[(2, 0), (2, 6)]]
    if n == 0:
        return [[(2, 2), (2, 6)], [(1, 0), (3, 0), (3, 2), (1, 2), (1, 0)]]
    if n > 9:
        return stem + [[(0, 0), (LX, 0)], [(0, 6), (LX, 6)]] + ([[(0, 3), (LX, 3)]] if n == 11 else [])
    row, side = divmod(n - 1, 3)
    y = 3 * row
    return stem + [[(2, y), (LX, y)] if side == 0 else [(0, y), (2, y)] if side == 1 else [(0, y), (LX, y)]]


def claws(n: int) -> Skel:
    """Slanting scratches for ones, a long one drawn across for each four; zero a single short scratch lying flat."""
    if n == 0:
        return [[(1, 6), (3, 6)]]
    fours, ones = divmod(n, 4)
    return [[(2 * i, 6), (2 * i + 1, 0)] for i in range(ones)] + [[(0, 2 + 2 * i), (5, 2 + 2 * i)] for i in range(fours)]


def arms(n: int) -> Skel:
    """A ring with an arm for each one, set round it in turn from the top; zero the bare ring. Bases to eight."""
    ring: Skel = [[(2, 2), (3, 3), (2, 4), (1, 3), (2, 2)]]
    out = [[(2, 2), (2, 0)], [(3, 3), (4, 1)], [(3, 3), (4, 5)], [(2, 4), (2, 6)], [(1, 3), (0, 5)], [(1, 3), (0, 1)],
           [(2, 2), (2, 4)]]
    return ring + out[:n]


def reed(n: int) -> Skel:
    """A reed with a leaf for each one, right and left in turn from the top; zero a cut stump. Bases to six."""
    if n == 0:
        return [[(2, 4), (2, 6)], [(1, 6), (3, 6)]]
    return [[(2, 0), (2, 6)]] + [[(2, r), (LX, r)] if r % 2 else [(0, r), (2, r)] for r in range(1, n + 1)]


SETS = {"dots": (dots, 10), "staff": (staff, 12), "claws": (claws, 12), "arms": (arms, 8), "reed": (reed, 6)}


def numeral(n: int, base: int, kind: str = "") -> Skel:
    """The figure for n in a base, in one of the SETS, or in tallies."""
    if kind in ("", "tally"):
        return figure(n, base)
    if kind not in SETS:
        raise ValueError(f"script.figures: {kind!r} is not tally, {', '.join(SETS)}")
    draw, most = SETS[kind]
    if base > most:
        raise ValueError(f"script.figures: {kind} writes bases to {most}, not {base}")
    return draw(n)
