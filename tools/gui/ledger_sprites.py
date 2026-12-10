#!/usr/bin/env python3
"""The Ledger's and the nearby-storage sheet's GUI sprites (#218), in the UI kit: leather, brass, parchment.

Drawn from tools/textures/palette.json's ramps by the pack's pixel rules (lit from the top-left, rims in the
material's darkest shade, clumpy grain, no gradients). Scalable pieces are small nine-slice sprites with a
.png.mcmeta, so they hold their pixel size at any GUI scale:
- ledger/cover: saddle-stitched leather with brass corner caps (LedgerBook draws the open book on it).
- ledger/page_left, page_right: parchment, foxed and deckled, the stacked page edges outside and the gutter's shade
  inside; ledger/plate: the same paper as one fold-out sheet (the bestiary).
- ledger/tab: a cloth index tab, grey, tinted with its chapter's cloth; ledger/slip, slip_on: the paper tabs along the top.
- ledger/note, note_on: a paper slip pasted to the page; ledger/photo: a paper mount with its four corners.
- ledger/flourish: the pen stroke under a heading; ledger/hatch: the pen's hatching in a bar; ledger/ribbon: the marker.
- ledger/book: the Ledger shut, on the inventory's button; ledger/chapter/<id>: each chapter's icon; ledger/mark/<kind>: the margin marks of the Diary.
- ledger/pick: the empty mount a Growth card is pasted in. (The Body page's figures are body_plates.py's.)
- ledger/stain/<id>: what a book picks up (a cup's ring, a blot, a smudge, a pressed fern), faint, at page corners.
- ledger/star_taken, star_open, star_locked: the pack's diamond star in gold, Resonance and faded parchment.
- nearby/sheet, slot, slot_hover, button, button_hover: the pinned parchment sheet, its recessed cells and the
  brass stacking button (NearbyPanel).

    python3 tools/gui/ledger_sprites.py [--check]
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/textures"))
from modifier_icons import draw as icon  # noqa: E402
from pixel_style import clumps  # noqa: E402

OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites"
RAMPS: dict[str, list[str]] = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]


class Sheet:
    """A w x h picture painted in (material, shade) pairs."""

    def __init__(self, w: int, h: int, material: str, shade: int):
        self.w, self.h = w, h
        self.mat = np.full((h, w), material, dtype=object)
        self.idx = np.full((h, w), shade, dtype=float)   # a fraction lies between two shades
        self.alpha = np.full((h, w), 255, dtype=int)
        self.y, self.x = np.mgrid[0:h, 0:w]

    def paint(self, mask: np.ndarray, shade, material: str | None = None) -> None:
        self.idx[mask] = shade[mask] if isinstance(shade, np.ndarray) else shade
        if material:
            self.mat[mask] = material

    def grain(self, seed: int, levels: list[int], weights: list[float], grain: float = 1.0) -> None:
        g = clumps(seed, levels, weights, grain=grain, shape=(self.h, self.w))
        self.paint(np.ones_like(self.alpha, bool), g)

    def bevel(self, inset: int, lit: int, shade: int, rim: int | None = None) -> None:
        """A raised frame: top and left rows lit, bottom and right in shadow, optional rim outside them."""
        x, y, w, h, i = self.x, self.y, self.w, self.h, inset
        inside = (x >= i) & (x < w - i) & (y >= i) & (y < h - i)
        self.paint(inside & ((y == i) | (x == i)), lit)
        self.paint(inside & ((y == h - 1 - i) | (x == w - 1 - i)), shade)
        if rim is not None:
            self.paint((x == i - 1) | (y == i - 1) | (x == w - i) | (y == h - i), rim)

    def image(self) -> Image.Image:
        out = np.zeros((self.h, self.w, 4), np.uint8)
        for (y, x), m in np.ndenumerate(self.mat):
            at = float(np.clip(self.idx[y, x], 0, len(RAMPS[m]) - 1))
            lo, hi = (np.frombuffer(bytes.fromhex(RAMPS[m][int(i)]), np.uint8) for i in (np.floor(at), np.ceil(at)))
            out[y, x] = [*(np.round(lo + (hi.astype(float) - lo) * (at % 1)).astype(int)), self.alpha[y, x]]
        return Image.fromarray(out, "RGBA")


def nine(border: int | dict[str, int], w: int, h: int) -> dict:
    return {"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": border}}}


# ---------------------------------------------------------------- the Ledger

def cover() -> Sheet:
    s = Sheet(64, 64, "leather", 3)
    s.grain(9101, [2, 3, 4], [2, 5, 3])
    x, y = s.x, s.y
    s.bevel(1, 5, 1, rim=0)
    edge = np.minimum(np.minimum(x, 63 - x), np.minimum(y, 63 - y))
    along = np.where(np.minimum(y, 63 - y) <= np.minimum(x, 63 - x), x, y)
    seam = edge == 4
    s.paint(seam, 1)                                                   # the pricked seam
    s.paint(seam & (along % 4 < 3), 5, "parchment")                    # and its saddle stitches
    s.paint(seam & (along % 4 == 2), 3, "parchment")
    for fx, fy in ((False, False), (True, False), (False, True), (True, True)):
        cx = np.where(fx, 63 - x, x)
        cy = np.where(fy, 63 - y, y)
        cap = (cx + cy <= 13) & (cx >= 1) & (cy >= 1)
        s.paint(cap, 4, "brass")
        s.paint(cap & ((cx == 1) | (cy == 1)), 5 if not (fx or fy) else 3)
        s.paint(cap & (cx + cy == 13), 1)
        s.paint(cap & (cx + cy == 12), 3)
        s.paint(cap & (cx == 4) & (cy == 4), 6)                       # the rivet
        s.paint(cap & (cx == 5) & (cy == 5), 2)
    return s


PAGE, EDGE = 128, 16   # a page sprite and its nine-slice border; the middle (96) tiles


def paper(seed: int) -> Sheet:
    """Parchment whose 96 px middle tiles: broad mottling, fibres, and the odd foxed speck."""
    s = Sheet(PAGE, PAGE, "parchment", 6)
    n = PAGE - 2 * EDGE
    mottle = clumps(seed, [0, 1, 2], [2, 5, 13], grain=6.0, shape=(n, n)).astype(float)
    mottle = np.choose(mottle.astype(int), [5.62, 5.82, 6.0])          # faint: ink must read on it
    rng = np.random.default_rng(seed)
    for _ in range(16):                                                # fibres: short strokes, half a shade down
        fx, fy, long, slope = rng.integers(n), rng.integers(n), rng.integers(3, 7), rng.integers(-1, 2)
        for i in range(long):
            mottle[(fy + slope * (i // 3)) % n, (fx + i) % n] = 5.4
    s.paint(np.ones_like(s.alpha, bool), np.tile(mottle, (2, 2))[(s.y - EDGE) % n, (s.x - EDGE) % n])
    return s


def deckle(seed: int, rows: int) -> np.ndarray:
    """How far in an uneven paper edge starts, per pixel along it: 0 or 1, in runs; it repeats every 96."""
    rng, out = np.random.default_rng(seed), []
    while len(out) < PAGE - 2 * EDGE:
        out += [int(rng.integers(0, 2))] * int(rng.integers(3, 9))
    return np.array(out[:PAGE - 2 * EDGE])[(np.arange(rows) - EDGE) % (PAGE - 2 * EDGE)]


def page(right: bool) -> Sheet:
    s = paper(9201 + right)
    last = PAGE - 1
    x, y = (last - s.x) if right else s.x, s.y
    top = deckle(9211 + right, PAGE)[s.x]
    foot = deckle(9221 + right, PAGE)[s.x]
    fore = deckle(9231 + right, PAGE)[s.y]
    s.paint(x == 0, 2)                                                 # the stacked page edges, outside
    s.paint((x >= 1) & (x <= 4), np.where(x % 2 == 1, 4, 6))
    s.paint((x >= 5) & (x <= 6 + fore), 5)                             # the top sheet's worn edge
    s.paint(x == 5, 4)
    s.paint(y == last, 2)
    s.paint((y >= last - 3) & (y < last) & (x > 0), np.where(y % 2 == 0, 4, 6))
    s.paint((y >= last - 5 - foot) & (y < last - 3) & (x > 5), 5)
    s.paint((y == last - 4) & (x > 5), 4)
    s.paint(y <= top, 5)
    s.paint(y == 0, 4)
    for col, shade in ((0, 2), (1, 3), (2, 3), (3, 4), (4, 4), (5, 4), (6, 5), (7, 5), (8, 5), (9, 5), (10, 5)):
        s.paint((x == last - col) & (y < last - 3), shade)             # the gutter's shade, in steps
    s.paint((x == last - 11) & (s.y % 3 == 0) & (y < last - 3), 5)
    return s


def plate() -> Sheet:
    s = paper(9241)
    last = PAGE - 1
    x, y = s.x, s.y
    s.paint((x <= 1 + deckle(9251, PAGE)[y]) | (x >= last - 1 - deckle(9252, PAGE)[y]), 5)
    s.paint((y <= 1 + deckle(9253, PAGE)[x]) | (y >= last - 1 - deckle(9254, PAGE)[x]), 5)
    s.paint((x == 0) | (y == 0), 4)
    s.paint((x == last) | (y == last), 2)
    return s


def tab() -> Sheet:
    """A cloth index tab, square at the page and rounded outside; silver greys, tinted in game."""
    s = Sheet(24, 24, "silver", 4)
    s.grain(9261, [4, 5], [3, 2])
    x, y = s.x, s.y
    s.paint(y == 0, 6)
    s.paint((y == 23) | (x == 23), 2)
    s.paint((y == 22) | (x == 22), 3)
    s.paint((x == 20) & (y % 3 != 0) & (y > 2) & (y < 21), 6)          # its stitches
    for cy in (0, 23):
        s.alpha[cy, 23] = s.alpha[cy, 22] = 0
        s.alpha[1 if cy == 0 else 22, 23] = 0
    return s


def slip(on: bool) -> Sheet:
    """A paper tab along the top: the open page's is the page's own paper, the rest lie a shade behind."""
    s = Sheet(16, 16, "parchment", 6 if on else 4)
    s.grain(9271, [5, 6] if on else [4, 5], [1, 9] if on else [4, 2], grain=2.5)
    x, y = s.x, s.y
    s.paint((y == 0) | (x == 0), 5 if on else 3)
    s.paint(x == 15, 3 if on else 2)
    if not on:
        s.paint(y == 15, 2)
    for cx in (0, 15):
        s.alpha[0, cx] = 0
    return s


def note(on: bool) -> Sheet:
    """A slip of paper pasted to the page, its shadow under it."""
    s = Sheet(24, 24, "parchment", 6)
    x, y = s.x, s.y
    face = (x < 23) & (y < 23)
    s.paint(face & ((x == 0) | (y == 0)), 5 if on else 4, "gold" if on else None)
    s.paint(face & ((x == 22) | (y == 22)), 2 if on else 3, "gold" if on else None)
    s.paint((x == 23) | (y == 23), 2)
    s.alpha[(x == 23) | (y == 23)] = 150
    s.alpha[0, 23] = s.alpha[23, 0] = 0
    return s


def photo() -> Sheet:
    """A picture's mount: a pale sheet with four dark paper corners."""
    s = Sheet(48, 48, "parchment", 6)
    x, y = s.x, s.y
    s.paint((x == 0) | (y == 0), 5)
    s.paint((x == 47) | (y == 47), 2)
    s.paint((x == 46) | (y == 46), 4)
    inner = (x >= 4) & (x <= 43) & (y >= 4) & (y <= 43)
    s.paint(inner, 5.4)
    s.paint(inner & ((x == 4) | (y == 4)), 2)
    cx, cy = np.minimum(x, 47 - x), np.minimum(y, 47 - y)
    s.paint(cx + cy <= 9, 1)
    s.paint(cx + cy == 9, 2)
    s.paint((cx + cy <= 8) & ((cx == 0) | (cy == 0)), 0)
    return s


def drawn(rows: str, shades: dict[str, tuple[str, int, int]]) -> Sheet:
    """A small picture from ASCII: each letter a (ramp, shade, alpha); anything else is clear."""
    lines = rows.strip("\n").split("\n")
    s = Sheet(max(map(len, lines)), len(lines), "parchment", 6)
    s.alpha[:] = 0
    for j, line in enumerate(lines):
        for i, ch in enumerate(line):
            if ch in shades:
                s.mat[j, i], s.idx[j, i], s.alpha[j, i] = shades[ch]
    return s


PEN = {"#": ("leather", 0, 235), "+": ("leather", 2, 190), "-": ("leather", 3, 120), "x": ("garnet", 2, 235), "g": ("foliage", 2, 235)}

# a swelling stroke: a curl, the long line (tiled), and the pen lifting off in two dots
FLOURISH = """
..##......................................................
.#..#.....................................................
.#..####++++++++++++++++++++++++++++++++++++###++-........
.##....#++++++++++++++++++++++++++++++++++++----.....-..-.
...####...................................................
"""


def hatch() -> Sheet:
    s = Sheet(4, 4, "ink", 1)
    s.alpha[:] = np.where((s.x + s.y) % 4 == 0, 70, 0)
    return s


def ribbon() -> Sheet:
    """The marker's tail: garnet cloth with a swallow cut and a brass eyelet."""
    s = Sheet(9, 26, "garnet", 3)
    s.grain(9291, [2, 3], [2, 5])
    x, y = s.x, s.y
    s.paint(x == 0, 4)
    s.paint(x == 8, 1)
    s.alpha[y - 21 > np.abs(x - 4)] = 0
    s.alpha[y > 25 - np.where(np.abs(x - 4) <= 4, 4 - np.abs(x - 4), 0)] = 0
    eye = np.abs(x - 4) + np.abs(y - 15) <= 2
    s.paint(eye, 4, "brass")
    s.paint((x == 4) & (y == 15), 0, "ink")
    return s


MARKS = {
    "note": """
.....##
....#+#
...#+#.
..#+#..
.##....
#......
""",
    "gain": """
...g...
..ggg..
.g.g.g.
...g...
...g...
...g...
""",
    "price": """
...x...
...x...
...x...
.x.x.x.
..xxx..
...x...
""",
    "place": """
#xxxx..
#xxxxx.
#xxx...
#......
#......
#......
""",
}


def blob(w: int, h: int, seed: int, field, alpha: int) -> Sheet:
    """A stain: where a wobbling field is positive, in old tea, faint."""
    s = Sheet(w, h, "parchment", 2)
    rng = np.random.default_rng(seed)
    a = np.arctan2(s.y - h / 2 + 0.5, s.x - w / 2 + 0.5)
    r = np.hypot((s.x - w / 2 + 0.5) / (w / 2), (s.y - h / 2 + 0.5) / (h / 2))
    wobble = sum(rng.uniform(0.004, 0.014) * np.sin(k * a + rng.uniform(0, 6.3)) for k in range(1, 6))
    f = field(r + wobble)
    speck = clumps(seed, [0, 1], [1, 6], shape=(max(w, h), max(w, h)))[:h, :w]
    s.alpha[:] = np.where(f > 0, np.where(speck > 0, alpha, alpha // 2), 0)
    s.paint(f > 0.5, 1)
    return s


FERN = """
..............+.......
............+++++.....
.......+..+++#+.......
.....++++..#+++++.....
...+++#+..#.+++#......
....+++#.#+++++.......
..+....##..+..........
.+++++#+#..+++++......
+++##++#+++##+++++....
..++++#+++#+++++......
.......#.++++.........
..+++.##...+..........
.+++##+#..++++........
+++++..##++##++.......
..+....#+++++.........
......#...............
.....##...............
....#.................
...#..................
"""

STAINS = {
    "ring": lambda: blob(44, 44, 9301, lambda r: np.where((r > 0.80) & (r < 0.93), 1.0, 0) - np.where((r > 0.83) & (r < 0.90), 0.6, 0), 60),
    "blot": lambda: drawn("""
....##........
..######...#..
.########.....
.########.....
##########....
.########..#..
.#########....
...#####......
....##........
..........#...
""", {"#": ("ink", 1, 60)}),
    "smudge": lambda: blob(34, 14, 9311, lambda r: np.where(r < 0.8, 0.3, 0), 34),
    "fern": lambda: drawn(FERN, {"#": ("foliage", 1, 66), "+": ("foliage", 2, 50)}),
}

# The chapters' icons, drawn by modifier_icons.py's rules (one letter per material, at most 14x14).
CHAPTERS = {
    "diary": """
..........nn
........nnNn
......nnNNn.
.....nNNNnn.
....nNNnnn..
...nNNnnn...
...nNnn.....
..nNnn......
..wnn.......
.ww.........
##..........
""",
    "self": ("""
....nnnn....
...nNNnnn...
...nNnnnn...
...nnnnnn...
....nnnn....
.....nn.....
..llllllll..
.lLLlllllll.
.lLllllllll.
llLlllllllll
llllllllllll
""", {}),
    "home": """
.....zz.....
....zZzz....
...zZzzzz...
..zZzzzzzz..
.zZzzzzzzzz.
zzzzzzzzzzzz
.nnnnnnnnnn.
.nNnnnnwwnn.
.nnnnnnwwnn.
.nnnnnnwwnn.
.nnnnnnwwnn.
""",
    "skills": """
..iiiiii....
.iIIiiiiii..
.ii...iiwii.
......wwwii.
.....wWw.ii.
....wWw..ii.
...wWw...i..
..wWw.......
.wWw........
wWw.........
ww..........
""",
    "world": ("""
....gggg....
..ggGGgggg..
.gGoooooogg.
.gooooxxogg.
gGoooxxooogg
gGoo#xoooogg
ggooo#i#oogg
ggooii#ooogg
.goiioooogg.
.ggooooooog.
..gggggggg..
....gggg....
""", {"o": "parchment"}),
    "nature": """
.........fff
......ffffFf
....fffFFFff
...ffFFffff.
..ffFffFFff.
..fFfFFffff.
.ffFFfffff..
.fFFffffff..
.ffffffff...
.wffffff....
ww..........
w...........
""",
    "craft": ("""
....llll....
....qqqq....
.....qq.....
.....qq.....
....qqqq....
...qqqqqq...
..qqQqqqqq..
.qQxxxxxxqq.
.qxXxxxxxxq.
.qxxxxxxxxq.
..qxxxxxxq..
...qqqqqq...
""", {}),
    "settings": """
.....ii.....
..ii.ii.ii..
..iIIIIiii..
...IiiiiI...
.iIii##iiii.
iiIi#..#iiii
iiIi#..#iiii
.iiii##iiii.
...iiiiii...
..iiiiiiii..
..ii.ii.ii..
.....ii.....
""",
}


# The book itself, shut: what opens it from the inventory.
BOOK = """
.llllllxxl..
lLLLLLLxXln.
lLlllllxxln.
lLllgllxxln.
lLlgGglxxln.
lLllgllxxln.
lLlllllxxln.
lLLLLLLxxln.
llllllllll..
.nnnnnnxxn..
.......xx...
"""


class Drawn:
    """An icon already drawn elsewhere, as a Sheet's image."""

    def __init__(self, im: Image.Image):
        self.im = im

    def image(self) -> Image.Image:
        return self.im


def pick() -> Sheet:
    """An empty mount: a dotted square with the paper rubbed darker inside."""
    s = Sheet(20, 20, "parchment", 4)
    edge = np.minimum(np.minimum(s.x, 19 - s.x), np.minimum(s.y, 19 - s.y))
    s.alpha[:] = np.where(edge == 0, 0, 90)
    dots = (edge == 0) & ((s.x + s.y) % 3 != 0)
    s.paint(dots, 1, "leather")
    s.alpha[dots] = 200
    return s


STAR = {"star_taken": ("gold", (1, 3, 4, 6)), "star_open": ("resonance", (1, 2, 4, 6)),
        "star_locked": ("parchment", (2, 3, 4, 5))}


def star(material: str, shades: tuple[int, int, int, int]) -> Sheet:
    rim, dark, mid, glint = shades
    s = Sheet(12, 12, material, mid)
    d = np.abs(s.x - 5.5) + np.abs(s.y - 5.5)
    s.alpha[d > 6] = 0
    s.paint(s.x + s.y > 11, dark)                                       # lower-right facets in shadow
    s.paint((d > 5) & (d <= 6), rim)
    s.paint((s.x == 4) & (s.y == 3), glint)
    return s


# ---------------------------------------------------------------- the nearby sheet

def sheet() -> Sheet:
    s = Sheet(24, 24, "parchment", 6)
    s.grain(9301, [5, 6], [2, 8], grain=2.5)
    s.bevel(1, 6, 4, rim=2)
    return s


def slot(hover: bool) -> Sheet:
    s = Sheet(17, 17, "parchment", 4 if hover else 3)
    s.grain(9401, [3, 4] if hover else [3, 3], [7, 3])
    s.paint((s.y == 0) | (s.x == 0), 1)                                # recessed: shadow on the top-left
    s.paint((s.y == 16) | (s.x == 16), 5)
    return s


def button(hover: bool) -> Sheet:
    s = Sheet(24, 13, "brass", 5 if hover else 4)
    s.bevel(1, 6 if hover else 5, 2, rim=1)
    return s


SPRITES = {
    "ledger/cover": (cover, nine(14, 64, 64)), "ledger/page_left": (lambda: page(False), nine(EDGE, PAGE, PAGE)),
    "ledger/page_right": (lambda: page(True), nine(EDGE, PAGE, PAGE)), "ledger/plate": (plate, nine(EDGE, PAGE, PAGE)),
    "ledger/tab": (tab, nine(4, 24, 24)), "ledger/slip": (lambda: slip(False), nine(3, 16, 16)),
    "ledger/slip_on": (lambda: slip(True), nine(3, 16, 16)), "ledger/note": (lambda: note(False), nine(3, 24, 24)),
    "ledger/note_on": (lambda: note(True), nine(3, 24, 24)), "ledger/photo": (photo, nine(11, 48, 48)),
    "ledger/flourish": (lambda: drawn(FLOURISH, PEN), nine({"left": 8, "right": 14, "top": 0, "bottom": 0}, 58, 5)),
    "ledger/hatch": (hatch, {"gui": {"scaling": {"type": "tile", "width": 4, "height": 4}}}),
    "ledger/ribbon": (ribbon, None), "ledger/pick": (pick, None),
    "ledger/book": (lambda: Drawn(icon(BOOK)), None),
    **{f"ledger/chapter/{k}": ((lambda a=a: Drawn(icon(a))), None) for k, a in CHAPTERS.items()},
    **{f"ledger/mark/{k}": ((lambda a=a: drawn(a, PEN)), None) for k, a in MARKS.items()},
    **{f"ledger/stain/{k}": (fn, None) for k, fn in STAINS.items()},
    **{f"ledger/{k}": ((lambda m=m, sh=sh: star(m, sh)), None) for k, (m, sh) in STAR.items()},
    "nearby/sheet": (sheet, nine(4, 24, 24)), "nearby/slot": (lambda: slot(False), nine(1, 17, 17)),
    "nearby/slot_hover": (lambda: slot(True), None), "nearby/button": (lambda: button(False), nine(3, 24, 13)),
    "nearby/button_hover": (lambda: button(True), nine(3, 24, 13)),
}


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for name, (draw, meta) in SPRITES.items():
        path = OUT / f"{name}.png"
        img = draw().image()
        meta_text = json.dumps(meta, indent=2) + "\n" if meta else None
        if check:
            mp = path.with_suffix(".png.mcmeta")
            if (not path.exists() or ImageChops.difference(Image.open(path).convert("RGBA"), img).getbbox()
                    or (meta_text and (not mp.exists() or mp.read_text() != meta_text))):
                stale.append(name)
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
        if meta_text:
            path.with_suffix(".png.mcmeta").write_text(meta_text)
    if stale:
        print("stale:", ", ".join(stale))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
