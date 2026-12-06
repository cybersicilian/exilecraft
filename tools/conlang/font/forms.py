"""Composed forms: the shapes of syllabaries and syllable blocks, built from the same lattice as single letters.

- **Syllabary** (as Canadian syllabics work): a consonant is a figure chosen by where the sound is made, with a small
  mark inside for how; the vowel after it turns the figure (each of the eight turns and mirrors that looks
  different is one vowel). A syllable with no consonant is a triangle, turned the same way. A consonant with no
  vowel after it (a final) is its figure drawn small and raised.
- **Blocks** (as Hangul works): one character a syllable; the first consonant at top left, the vowel at the right,
  the last consonant lying along the foot."""
from __future__ import annotations

from glyphs import Skel, fit, LX, LY

SQUARE = (0.0, 1.0, 4.0, 5.0)    # syllabary figures live in a 5 x 5 square, rows 1..5, so they can turn

FIGURES: dict[str, Skel] = {   # each has a tail at one end, so all eight turns look different
    "lab": [[(4, 1), (0, 3), (4, 5), (3, 5)]],         # a wedge with a foot
    "tip": [[(4, 2), (4, 1), (0, 1), (0, 5), (4, 5)]],  # a cup, its upper lip turned in
    "pal": [[(4, 1), (4, 5), (1, 5), (0, 4)]],         # a hook
    "back": [[(0, 5), (0, 1), (4, 1), (4, 2)]],        # an angle with a drop
    "glot": [[(0, 2), (0, 1), (4, 1), (0, 5), (4, 5)]],  # a zigzag with a drop
    "": [[(0, 5), (2, 1), (4, 5), (3, 5)]],            # a caret with a foot: the syllable with no consonant
}
INNER: list[Skel] = [[], [[(2, 3)]], [[(2, 2), (2, 4)]], [[(1.5, 3), (3, 3)]], [[(2, 2)], [(2, 4)]],
                     [[(3, 2)]], [[(3, 4)]], [[(1.5, 3), (3, 3)], [(3, 2)]], [[(2, 2), (2, 4)], [(3, 3)]]]


def turn(sk: Skel, k: int) -> Skel:
    """The k-th of the square's eight symmetries (k 0..7): four quarter turns, then the same mirrored."""
    def one(x: float, y: float) -> tuple[float, float]:
        if k >= 4:
            x = 4 - x
        for _ in range(k % 4):
            x, y = 5 - y, 1 + x      # a quarter turn about (2, 3)
        return x, y
    return [[one(x, y) for x, y in s] for s in sk]


def figure(place: str, inner: int) -> Skel:
    return FIGURES.get(place, FIGURES["glot"]) + INNER[inner % len(INNER)]


def final(sk: Skel) -> Skel:
    """A figure drawn small and raised, for a consonant that closes a syllable."""
    return fit(sk, (0, 0, 3, 3), SQUARE)


ONSETLESS: Skel = [[(2, 1), (4, 3), (2, 5), (0, 3), (2, 1)]]   # an empty ring holds the place of no consonant


def block(onset: frozenset, vowel: frozenset, coda: frozenset | None) -> frozenset:
    """One syllable in one 16 px square, from letters drawn at their own 8 px size (rows -2..6, the hat over them):
    the first consonant at top left, the vowel beside it, the last consonant turned to lie along the foot. A block
    with no last consonant sits lower, in the middle of the square."""
    dy = 2 if coda else 5
    out = {(x, y + dy) for x, y in onset}
    left = max(x for x, _ in onset) + 2
    out |= {(x + left, y + dy) for x, y in vowel}
    if coda:
        out |= {(y + 2, 14 - x) for x, y in coda}   # lying down: its head to the left, the right-hand marks up
    return frozenset(out)
