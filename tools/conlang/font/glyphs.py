"""The glyph model: sound features -> strokes on a small lattice -> pixels at a cell size, in a style.

Every glyph is first a *skeleton*: polylines on a lattice where x runs 0..4 and y 0..6 (row 6 on the baseline; y < 0
is the hat over a glyph, where accents and vowel marks ride). The skeleton says what the glyph is; `Grid` draws it
at a cell size (8 to 16 px), a stroke weight and a style:

- angular: straight strokes and diagonal ticks, as a chisel cuts (the Urun runes' look);
- round: corners smoothed into curves (Chaikin), as a brush or stylus writes;
- square: diagonals turned into right-angled steps, as a stamp or a loom makes.

The featural design follows tools/urun/script/glyphs.py, generalised: a consonant is a stem with a mark in the band
for where the sound is made and a shape for how; voicing mirrors the mark. A vowel is a short body whose mark says
its height and backness. Which band is which place and which shape is which manner is the script's own choice,
drawn from the spec's seed unless `# script.places:` / `# script.marks:` say."""
from __future__ import annotations

import hashlib
import math
from dataclasses import dataclass, field

Px = tuple[int, int]
Pt = tuple[float, float]
Skel = list[list[Pt]]
LX, LY = 4, 6            # lattice extents
HAT = -2                 # the lattice row of a mark over a glyph

STYLES = ("angular", "round", "square")
PLACES = ("lab", "tip", "back")                       # the three bands, top to foot; pal and glot borrow one
SHAPES = ("tick", "pocket", "hook", "bar", "fall")
MANNERS = ("stop", "nasal", "fric", "sib", "liquid")


def mirror(sk: Skel, w: float = LX) -> Skel:
    return [[(w - x, y) for x, y in s] for s in sk]


def shift(sk: Skel, dx: float = 0, dy: float = 0) -> Skel:
    return [[(x + dx, y + dy) for x, y in s] for s in sk]


def fit(sk: Skel, box: tuple[float, float, float, float], src: tuple[float, float, float, float]) -> Skel:
    """Scale a skeleton from the src box (x0, y0, x1, y1) into box."""
    (a0, b0, a1, b1), (c0, d0, c1, d1) = src, box
    fx, fy = (c1 - c0) / ((a1 - a0) or 1), (d1 - d0) / ((b1 - b0) or 1)
    return [[(c0 + (x - a0) * fx, d0 + (y - b0) * fy) for x, y in s] for s in sk]


def width(sk: Skel) -> float:
    return max((x for s in sk for x, _ in s), default=0)


# ---------------------------------------------------------------- the featural design

def shape(name: str, a: int) -> Skel:
    """A mark on the right of a stem at x=2, in the band whose top row is a."""
    return {
        "tick": [[(2, a + 2), (4, a)]],                                   # a rising tick
        "fall": [[(2, a), (4, a + 2)]],                                   # a falling tick
        "bar": [[(2, a + 1), (4, a + 1)]],                                # a flat bar
        "hook": [[(2, a), (4, a), (4, a + 2)]],                           # a bar turned down
        "pocket": [[(2, a), (3, a), (4, a + 1), (3, a + 2), (2, a + 2)]],  # a pocket closed by the stem
    }[name]


@dataclass
class Design:
    """The script's own choices: which band is which place, which shape is which manner, how vowels stand."""
    bands: dict[str, int]
    marks: dict[str, str]
    vowel: str             # stem | ring | box
    free: bool = False     # letters of arbitrary shape (like Latin's) instead of featural ones
    seed: str = ""
    acro: dict = field(default_factory=dict)   # acrophonic letters: grapheme -> the picture of a word it begins

    @classmethod
    def make(cls, seed: str, style: str, opts: dict) -> "Design":
        h = hashlib.sha256(seed.encode()).digest()
        places = opts.get("places", "").split() or _perm(PLACES, h[0])
        marks = dict(zip(MANNERS, _perm(SHAPES, h[1])))
        for kv in opts.get("marks", "").split():          # "stop=tick nasal=pocket"
            k, _, v = kv.partition("=")
            marks[k] = v
        vowel = opts.get("vowels") or {"angular": "stem", "round": "ring", "square": "box"}[style]
        return cls({p: 2 * i for i, p in enumerate(places)}, marks, vowel, opts.get("design") == "free", seed)


def _perm(items: tuple, byte: int) -> list:
    rest, out = list(items), []
    while rest:
        out.append(rest.pop(byte % len(rest)))
        byte //= max(1, len(rest) + 1)
    return out


def consonant(place: str, manner: str, voiced: bool, d: Design) -> Skel:
    if manner == "glide":
        if place == "lab":   # w: a fork opening down
            return [[(2, 0), (2, 4)], [(0, 6), (2, 4), (4, 6)]]
        return [[(0, 0), (2, 2), (4, 0)], [(2, 2), (2, 6)]]   # y: a fork opening up
    band = d.bands.get({"pal": "tip", "glot": "back"}.get(place, place), 2)
    body = [[(2, 0), (2, 5), (3, 6)]] if place == "pal" else [[(2, 0), (2, 6)]]   # palatals stand on a crook
    mk = shape(d.marks.get(manner, "bar"), band)
    return body + mk + (mirror(mk) if voiced else [])


def vowel(height: str, back: str, d: Design) -> Skel:
    """A vowel is three columns wide (x 0..2)."""
    if d.vowel == "ring":
        a = {"close": 0, "mid": 2, "open": 4}[height]
        ring = [[(1, a), (2, a + 1), (1, a + 2), (0, a + 1), (1, a)]]
        tail = {"front": [[(0, a + 1), (0, 6)]], "back": [[(2, a + 1), (2, 6)]]}.get(back, [])
        return ring + (tail if a + 2 < 6 or back != "central" else [])
    if d.vowel == "box":
        a = {"close": 0, "mid": 2, "open": 4}[height]
        lo = a + 2
        if back == "front":
            return [[(2, a), (0, a), (0, lo), (2, lo)]]
        if back == "back":
            return [[(0, a), (2, a), (2, lo), (0, lo)]]
        return [[(0, a), (2, a), (2, lo), (0, lo), (0, a)]]
    stem = [[(1, 2), (1, 6)]]
    if height == "open":
        return stem + [{"front": [(0, 6), (1, 6)], "back": [(1, 6), (2, 6)]}.get(back, [(0, 6), (2, 6)])]
    r = 2 if height == "close" else 4
    return stem + {"front": [[(1, r), (0, r)]], "back": [[(1, r), (2, r)]]}.get(back, [[(0, r), (2, r)]])


def free_letter(key: str, tall: bool, seed: str, attempt: int = 0) -> Skel:
    """An arbitrary letter: two or three strokes between anchor points, chosen by hash (Latin-like scripts)."""
    h = hashlib.sha256(f"{seed}/{key}/{attempt}".encode()).digest()
    xs, ys = (0, 2, 4), ((0, 3, 6) if tall else (2, 4, 6))
    anchors = [(x, y) for y in ys for x in xs]
    strokes, i = [], 0
    for n in range(2 + h[0] % 2):
        pts = [anchors[h[1 + i] % 9], anchors[h[2 + i] % 9], anchors[h[3 + i] % 9]][: 2 + (h[4 + i] % 2)]
        i += 4
        pts = [p for j, p in enumerate(pts) if j == 0 or p != pts[j - 1]]
        strokes.append(pts if len(pts) > 1 else pts + [(pts[0][0], 6)])
    return strokes


def hat_mark(pos: str, length: int, w: float) -> Skel:
    """A mark over a glyph of lattice width w: pos left | centre | right | ends, length 1 (a dot) to 3 (the width)."""
    if pos == "ends":
        return [[(0, HAT)], [(w, HAT)]]
    if length >= 3:
        return [[(0, HAT), (w, HAT)]]
    x = {"left": 0, "right": w - (length - 1), "centre": round(w / 2 - (length - 1) / 2)}[pos]
    return [[(x, HAT), (x + length - 1, HAT)]] if length > 1 else [[(x, HAT)]]


ACCENT_MARKS = {"acute": ("right", 1), "grave": ("left", 1), "circumflex": ("centre", 1), "diaeresis": ("ends", 1),
                "macron": ("centre", 3), "tilde": ("left", 2), "ring": ("centre", 2), "caron": ("right", 2),
                "breve": ("ends", 1), "cedilla": ("centre", 2)}


def vowel_hat(height: str, back: str, w: float) -> Skel:
    """A vowel as a mark over a consonant (abugidas, pointed abjads, Urun's bound syllables): front marks at the
    left and back ones at the right, a close vowel a dot and a mid one a short bar; an open vowel spans the glyph."""
    if height == "open" and back == "central":
        return hat_mark("centre", 3, w)
    return hat_mark({"front": "left", "back": "right"}.get(back, "centre"), 1 if height == "close" else 2, w)


LADDER: list[Skel] = [
    [[(0, HAT), (LX, HAT)]], [[(0, 0), (LX, 0)]], [[(0, 6), (LX, 6)]], [[(2, HAT)]], [[(0, HAT)], [(LX, HAT)]],
    [[(0, HAT)]], [[(LX, HAT)]], [[(0, HAT), (1, HAT)]], [[(3, HAT), (LX, HAT)]], [[(0, 0), (LX, 0)], [(2, HAT)]],
    [[(0, 6), (LX, 6)], [(2, HAT)]], [[(0, HAT), (LX, HAT)], [(0, 6), (LX, 6)]],
]


# ---------------------------------------------------------------- figures, signs and punctuation

def tally(n: int) -> Skel:
    """A figure as hanging tallies under a top line: each four a bar below, each one a stroke from the line;
    zero is the line with a dot under it. Bases up to twelve."""
    sk: Skel = [[(0, 0), (LX, 0)]]
    fours, ones = divmod(n, 4)
    if n == 0:
        return sk + [[(2, 4)]]
    for i in range(fours):
        sk.append([(0, 6 - 2 * i), (LX, 6 - 2 * i)])
    for i in range(ones):
        sk.append([(2 * i, 1), (2 * i, 2)])
    return sk


def fives_and_ones(n: int) -> Skel:
    """A figure for bases thirteen to twenty, the tallies doubled: between a top line and a foot line, each one a
    stroke hanging from the top, each five a stroke standing on the foot (19 is four hanging, three standing);
    zero the two lines bare. Wider than a letter (x 0..6)."""
    fives, ones = divmod(n, 5)
    sk: Skel = [[(0, 0), (6, 0)], [(0, 6), (6, 6)]]
    sk += [[(2 * i, 1), (2 * i, 2)] for i in range(ones)]
    return sk + [[(2 * i, 4), (2 * i, 5)] for i in range(fives)]


def figure(n: int, base: int) -> Skel:
    """The figure for n in a base: hanging tallies up to twelve, tallies of fives and ones up to twenty."""
    return tally(n) if base <= 12 else fives_and_ones(n)


PUNCT: dict[str, Skel] = {
    ".": [[(0, 5), (0, 6)]], ",": [[(1, 4), (0, 6)]], ":": [[(0, 1), (0, 2)], [(0, 5), (0, 6)]],
    ";": [[(1, 1), (1, 2)], [(1, 4), (0, 6)]],
    "!": [[(0, 0), (0, 3)], [(0, 6)]], "?": [[(0, 1), (1, 0), (2, 1), (1, 3), (1, 4)], [(1, 6)]],
    "-": [[(0, 3), (2, 3)]], "'": [[(1, 0), (0, 1)]], "\"": [[(1, 0), (0, 1)], [(3, 0), (2, 1)]],
    "(": [[(1, 0), (0, 2), (0, 4), (1, 6)]], ")": [[(0, 0), (1, 2), (1, 4), (0, 6)]],
}

FRAMES = {   # a grammatical sign's frame says its kind; its inside says which one
    "case": [[(0, 0), (LX, 0), (LX, 6), (0, 6), (0, 0)]],
    "tense": [[(0, 6), (0, 0), (LX, 0), (LX, 6)]],
    "number": [[(0, 0), (0, 6), (LX, 6), (LX, 0)]],
    "degree": [[(LX, 0), (0, 0), (0, 6), (LX, 6)]],
    "person": [[(0, 0), (LX, 0), (LX, 6), (0, 6)]],
    "other": [[(2, 0), (LX, 3), (2, 6), (0, 3), (2, 0)]],
}
INSIDES: list[Skel] = [[[(2, 3)]], [[(1, 3), (3, 3)]], [[(2, 2), (2, 4)]], [[(2, 2)], [(2, 4)]],
                       [[(1, 2), (3, 2)], [(1, 4), (3, 4)]], [[(2, 2)]], [[(2, 4)]], [[(1, 2), (3, 4)]],
                       [[(3, 2), (1, 4)]], [[(1, 3), (3, 3)], [(2, 1)]], [[(1, 3), (3, 3)], [(2, 5)]],
                       [[(2, 1)], [(2, 3)], [(2, 5)]]]


def sign(category: str, index: int) -> Skel:
    return FRAMES.get(category, FRAMES["other"]) + INSIDES[index % len(INSIDES)]


# ---------------------------------------------------------------- drawing

@dataclass(frozen=True)
class Grid:
    cell: int = 8
    weight: int = 1
    style: str = "angular"
    slant: float = 0.0

    @property
    def body(self) -> int:
        """Rows from the top of a letter to the baseline row, inclusive."""
        return self.cell - 1

    @property
    def sy(self) -> float:
        return (self.body - self.weight) / LY

    @property
    def sx(self) -> float:
        lw = 2 * round(((self.body - self.weight) * LX / LY) / 2)   # an even lattice width keeps the stem centred
        return lw / LX

    @property
    def hat(self) -> int:
        """Pixel rows above a letter for marks: the mark and a free row."""
        return -round(HAT * self.sy)

    def at(self, x: float, y: float) -> Pt:
        return x * self.sx + self.slant * (LY - y) * self.sy, y * self.sy

    def draw(self, sk: Skel) -> frozenset[Px]:
        px: set[Px] = set()
        for stroke in sk:
            px |= self._stroke(stroke)
        px = _unfuse(px)
        if self.weight > 1:
            px = {(x + i, y + j) for x, y in px for i in range(self.weight) for j in range(self.weight)}
        return frozenset(px)

    def _stroke(self, s: list[Pt]) -> set[Px]:
        if len(s) == 1:
            x, y = self.at(*s[0])
            n = max(1, round(min(self.sx, self.sy) * 0.6))
            x0, y0 = _r(x - (n - 1) / 2), _r(y - (n - 1) / 2)
            return {(x0 + i, y0 + j) for i in range(n) for j in range(n)}
        pts = s
        if self.style == "square":
            pts = _orthogonal(pts)
        elif self.style == "round" and len(pts) >= 3 and self.cell >= 12:
            pts = _chaikin(pts, 3)
        pts = [self.at(*p) for p in pts]
        out: set[Px] = set()
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            n = max(1, math.ceil(max(abs(x1 - x0), abs(y1 - y0)) * 3))
            out |= {(_r(x0 + (x1 - x0) * t / n), _r(y0 + (y1 - y0) * t / n)) for t in range(n + 1)}
        keep = {(_r(x), _r(y)) for x, y in (pts if self.style != "round" else [pts[0], pts[-1]])}
        return out if self.style == "square" else _thin(out, keep)


def _r(v: float) -> int:
    return math.floor(v + 0.5)


def _orthogonal(pts: list[Pt]) -> list[Pt]:
    out = [pts[0]]
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        if x0 != x1 and y0 != y1:
            out.append((x1, y0))
        out.append((x1, y1))
    return out


def _chaikin(pts: list[Pt], n: int) -> list[Pt]:
    closed = pts[0] == pts[-1]
    for _ in range(n):
        q = [] if closed else [pts[0]]
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            q += [(0.75 * x0 + 0.25 * x1, 0.75 * y0 + 0.25 * y1), (0.25 * x0 + 0.75 * x1, 0.25 * y0 + 0.75 * y1)]
        pts = q + ([q[0]] if closed else [pts[-1]])
    return pts


def _thin(px: set[Px], keep: set[Px]) -> set[Px]:
    """Drop the elbow of each staircase step, so a slanted stroke is one clean pixel line."""
    for p in sorted(px):
        if p in keep:
            continue
        x, y = p
        n8 = [(x + i, y + j) for i in (-1, 0, 1) for j in (-1, 0, 1) if (i or j) and (x + i, y + j) in px]
        if len(n8) == 2:
            (ax, ay), (bx, by) = n8
            if abs(ax - bx) == 1 and abs(ay - by) == 1 and (ax == x or bx == x):
                px.discard(p)
    return px


RING = [(-1, -1), (0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0)]


def _simple(px: set[Px], p: Px) -> bool:
    """Removing p keeps its neighbours joined and p is no stroke end."""
    x, y = p
    ring = [(x + i, y + j) in px for i, j in RING]
    if sum(ring) < 3:
        return False
    runs = sum(1 for k in range(8) if ring[k] and not ring[k - 1])
    return runs == 1


def _unfuse(px: set[Px]) -> set[Px]:
    """Where strokes meet in a solid 2 x 2, take out a pixel that leaves them joined."""
    changed = True
    while changed:
        changed = False
        for x, y in sorted(px):
            block = [(x, y), (x + 1, y), (x, y + 1), (x + 1, y + 1)]
            if all(b in px for b in block):
                for b in block:
                    if _simple(px, b):
                        px.discard(b)
                        changed = True
                        break
    return px


def flush(px: frozenset[Px]) -> frozenset[Px]:
    """Moved to the left edge: Minecraft spaces a glyph by its rightmost pixel only."""
    if not px:
        return px
    m = min(x for x, _ in px)
    return frozenset((x - m, y) for x, y in px)


def fused(px: frozenset[Px], weight: int) -> bool:
    """Strokes run together: at stroke 1 any solid 2 x 2; at heavier strokes, where a junction is naturally a knot,
    two strokes merged into one band (a solid square twice the stroke)."""
    n = 2 if weight == 1 else 2 * weight
    return any(all((x + i, y + j) in px for i in range(n) for j in range(n)) for x, y in px)


def distance(a: frozenset[Px], b: frozenset[Px]) -> int:
    return len(a ^ b)


@dataclass
class Atlas:
    """Glyphs as they are accepted, keeping every pair apart by `gap` pixels and every glyph unfused."""
    grid: Grid
    gap: int = 2
    seen: dict[frozenset, str] = field(default_factory=dict)
    why: str = ""

    def clash(self, px: frozenset[Px]) -> str:
        if not px:
            return "empty"
        if fused(px, self.grid.weight):
            return "fused"
        for other, key in self.seen.items():
            if distance(px, other) < self.gap:
                return key
        return ""

    def accept_px(self, key: str, px: frozenset[Px]) -> frozenset[Px]:
        px = flush(px)
        why = self.clash(px)
        if why:
            raise ValueError(f"{key!r} is not distinct at cell {self.grid.cell} (closest: {why!r})")
        self.seen[px] = key
        return px

    def accept(self, key: str, sk: Skel, ladder: bool = True) -> tuple[Skel, frozenset[Px]]:
        """The glyph as drawn, or with the first mark from the ladder that sets it apart."""
        w = max(width(sk), 2)
        tries = [sk] + ([sk + [[(x * w / LX, y) for x, y in st] for st in m] for m in LADDER] if ladder else [])
        last = ""
        for t in tries:
            px = flush(self.grid.draw(t))
            last = self.clash(px)
            if not last:
                self.seen[px] = key
                return t, px
        raise ValueError(f"no distinct glyph for {key!r} at cell {self.grid.cell} (closest: {last!r})")
