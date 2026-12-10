"""The rare dye plants' designs (Exile Wilderness, docs/dyes.md § Rare dye plants, #1536) and cochineal (#1533),
drawn by vanilla's plant rules: 1 px stems dark at the root, small heads lit from the top-left, 3-5 shades a part,
clear background (vanilla's cross model). Each plant is told apart by its habit first and its colour second, after
the `shape` line in docs/progression/dyes.json:

- pearlrush: a sparse rush whose stems carry milky pearl beads near their tips.
- gildleaf: a low rosette of broad leaves like beaten gold, a midrib down each.
- four_oclock: a leafy bush with long-tubed trumpets, magenta and yellow on one plant (Mirabilis jalapa).
- wispbell: two arching stems hung with lavender bells, each glowing firefly-green at the mouth.
- nightsedge: black sedge blades fanning from the root, a green marsh-light orb on the tallest.
- prismheath: a heather tuft, spikes of tiny bells shading pink at the foot to violet at the tip.
- duskthorn: black briar canes arching over, every thorn tipped red.
- mirage_lily: strap leaves under a white lily with recurved petals, their edges tinged a wavering blue.
- dunebell: a wiry stem out of a sand drift, nodding a sand-rose bell.
- weepwort: fern fronds arching out and drooping, a bead of green sap at each tip.
- ochrebloom: a low dome cushion packed with rust-red florets, grey-green leaves at its rim.
- rimebloom: a pale five-petal flower and grey-green leaves, frost fur along their edges.
- brimstone_thistle: spiny leaves and a thistle head, its brush crusted sulphur-yellow.
- ghostbriar: a tangle of grey bramble loops, half clear.
- nightglory: a twining vine with heart leaves and a deep-blue trumpet face-on, a pale star and gold specks.
- ashpetal: a low charred rosette under an ember star flower (glows).
- soulwick: a candle-straight stalk burning a cold soul-blue flame at its tip, a shorter one beside it.
- starwort: a violet starburst of thin rays on a pale End stem, flecked with light.
- cochineal (item): a cluster of red scale insects, white wax dusting their backs.

Ramps (families.json): one per petal or part, darkest first; stems use `foliage` unless the plant's stem is its own
colour. Merged into build_families.py's table like the other design modules.

The five plants that give light (wispbell, nightsedge, ashpetal, soulwick, starwort) return their glowing pixels as the
glow mask, so build_families.py writes a `<id>_glow` overlay of those pixels alone (flickering a shade, as the other
drawn glows do); gen_dye_plants.py lays it over the plant on the same planes, lit full bright (#1586).
"""
from __future__ import annotations

import numpy as np

from designs_wild import blot, stem
from pixel_style import N, Canvas
from sprite_kit import ascii_canvas, dome_shade, mask_of, speckle

Legend = dict[str, tuple[str, int]]


def _shades(mat: str, chars: str, first: int = 0) -> Legend:
    """chars[k] -> (mat, first + k)."""
    return {ch: (mat, first + k) for k, ch in enumerate(chars)}


def _sprite(art: list[str], *legends: Legend) -> tuple[Canvas, None]:
    legend: Legend = {}
    for part in legends:
        legend.update(part)
    return ascii_canvas(art, legend), None


def _lit(art: list[str], glowing: str, *legends: Legend) -> tuple[Canvas, np.ndarray]:
    """A sprite whose characters in `glowing` give the plant's light: they are its emissive overlay."""
    return _sprite(art, *legends)[0], mask_of(art, glowing)


GREEN = _shades("foliage", "012345")

# ---------------------------------------------------------------- Wake (Act 0)

PEARL_STEMS = [(6, 2, 3, 0), (7, 5, 0, 1), (7, 8, 4, -1), (8, 11, 1, 0), (8, 14, 6, 1), (6, 1, 9, -1), (9, 12, 9, 0)]
PEARLS = [(3, 3), (0, 6), (5, 1), (9, 4), (12, 2), (13, 7), (11, 10)]  # top-left of each 2x2 bead
BEAD = ["43", "21"]


def pearlrush(seed=1536):
    """A sparse clump of rush (the Sedgemere's own ramp), milky pearl beads hung beside the upper stems."""
    c = Canvas("rush", 0)
    filled = np.zeros((N, N), bool)
    for x0, x1, top, off in PEARL_STEMS:
        stem(c, filled, x0, x1, top, [max(0, min(5, v + off)) for v in (0, 1, 2, 2, 3, 3, 4, 4)])
    for x, y in PEARLS:
        blot(c, filled, x, y, BEAD, "pearl")
    c.clear(~filled)
    return c, None


GILDLEAF = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    ".......45.......",
    "......4553......",
    ".45...4532...44.",
    "4553..4532..4553",
    ".4553.4432.45531",
    "..45532432.4531.",
    "...2443.2.2431..",
    "..4532.a2b.2354.",
    ".4532.2aba2.2321",
    "..21...aaa...1..",
]


def gildleaf(seed=1537):
    """A low herb: five broad leaves of beaten gold round a short green crown, each lit on its upper left."""
    return _sprite(GILDLEAF, _shades("gild", "012345"), {"a": ("foliage", 1), "b": ("foliage", 2)})


FOUR_OCLOCK = [
    "................",
    "..mMm.......yYy.",
    "..nmn.......zyz.",
    "...o...mMm...w..",
    "...o...nmn...w..",
    "...p....o....x..",
    "..34....o.y.3...",
    ".3454.4.p.Yy44..",
    ".24534543.zw453.",
    "..345345432x4532",
    ".34543245434543.",
    ".23432454324432.",
    "..232343234321..",
    "...21.2322.21...",
    ".......21.......",
    ".......10.......",
]
FOUR_KEY = {"M": ("four_magenta", 4), "m": ("four_magenta", 3), "n": ("four_magenta", 2), "o": ("four_magenta", 1),
            "p": ("four_magenta", 0), "Y": ("four_yellow", 4), "y": ("four_yellow", 3), "z": ("four_yellow", 2),
            "w": ("four_yellow", 1), "x": ("four_yellow", 0)}


def four_oclock(seed=1538):
    """A rounded leafy bush; long-tubed trumpets stand out of it, magenta and yellow on the one plant."""
    return _sprite(FOUR_OCLOCK, GREEN, FOUR_KEY)


# ---------------------------------------------------------------- Settling (Act 1)

WISPBELL = [
    "................",
    "....23344.......",
    "...3.....4......",
    "..3.......3.344.",
    "..3.......33...4",
    ".2.2......3....3",
    ".aab.....2.2..2.",
    "abbcd....aab..2.",
    "bcccd...abbcd.2.",
    "dhghd...bcccd2.2",
    "..........3.aab.",
    "....3....3.abbcd",
    ".....3...3.bcccd",
    "..34..3.3..dhghd",
    "...2332322......",
    "......211.......",
]
WISP_KEY = {"a": ("wispbell", 4), "b": ("wispbell", 3), "c": ("wispbell", 2), "d": ("wispbell", 1),
            "g": ("firefly", 4), "h": ("firefly", 2)}


def wispbell(seed=1539):
    """Two stems arching over like a fountain, lavender bells hanging at the ends and one midway, each bell's mouth
    lit firefly-green (the plant gives light 5)."""
    return _lit(WISPBELL, "gh", GREEN, WISP_KEY)


NIGHTSEDGE = [
    "......ihi.......",
    "......hgh.......",
    "......ihi.......",
    ".......4........",
    "..3....4....4...",
    "..3....3...4....",
    "...3...3...4....",
    "...3..33..3...3.",
    "...3..3...3..3..",
    "....3.3..3..3...",
    "....3.3..3.3....",
    ".3...33.3.3.....",
    "..3..3.3223..3..",
    "...2.2212.2.2...",
    "....21121121....",
    ".....110011.....",
]


def nightsedge(seed=1540):
    """Black sedge blades fanning from the root; on the tallest burns a small green marsh-light (light 3)."""
    return _lit(NIGHTSEDGE, "ghi", _shades("nightsedge", "01234"), {"g": ("marshlight", 4), "h": ("marshlight", 3),
                                                                "i": ("marshlight", 1)})


PRISMHEATH = [
    "................",
    "................",
    "....v.....v.....",
    "...wv..v..wv....",
    "....w.vw...w..v.",
    "..v.qw.w..vq.wv.",
    "..wv3q.q..w3.w..",
    "...q3.q3..q3qv..",
    ".v.p3.p3.vp3.q..",
    ".wq3.p3.wq3.p3..",
    "..p3.3..q3..p...",
    "..3.23.p3..p3...",
    "...2323.32.32...",
    "..2121212121.2..",
    "...1010101011...",
    "....0.000.00....",
]
HEATH_KEY = {"p": ("heath_pink", 3), "q": ("heath_pink", 2), "v": ("heath_violet", 4), "w": ("heath_violet", 2)}


def prismheath(seed=1541):
    """A heather tuft: wiry dark spikes set with single-pixel bells, pink low down and violet toward the tips."""
    return _sprite(PRISMHEATH, _shades("heath_leaf", "0123"), HEATH_KEY)


DUSKTHORN = [
    "................",
    "................",
    ".....r..r.......",
    "....3443443r....",
    "..r34.r3..443...",
    "..34..34.r..34r.",
    ".r3..r3.3...r3..",
    ".34..3..34...34.",
    ".3.r3.r..3.r..3.",
    "r3..3...r3....3r",
    ".3.34....3...r3.",
    ".33.3..r.43...3.",
    "..3.33..3.3..3..",
    "...3.3.3.33.3...",
    "...2.23232.2....",
    ".....21112......",
]


def duskthorn(seed=1542):
    """Black briar: canes arching over each other into a low dome, every thorn tipped red."""
    return _sprite(DUSKTHORN, _shades("duskthorn", "01234"), {"r": ("thorn_red", 3)})


# ---------------------------------------------------------------- Frontier (Act 3)

MIRAGE_LILY = [
    "................",
    "..m.........m...",
    "..4n.......n4...",
    "...43.y.y.34....",
    "...434.Y.434....",
    "....3443443.....",
    "....2344432.....",
    ".....23432......",
    "......232.......",
    ".......c........",
    "..e....c....e...",
    "...e...c...e....",
    "...de..c..ed....",
    "....de.c.ed.....",
    ".....dccd.......",
    "......bbb.......",
]
LILY_KEY = {"m": ("mirage", 2), "n": ("mirage", 1), "y": ("gild", 3), "Y": ("gild", 5),
            "b": ("foliage", 1), "c": ("foliage", 3), "d": ("foliage", 2), "e": ("foliage", 4)}


def mirage_lily(seed=1543):
    """A white trumpet lily over strap leaves; its recurved petal tips shade into a pale, wavering blue."""
    return _sprite(MIRAGE_LILY, _shades("lily", "01234"), LILY_KEY)


DUNEBELL = [
    "................",
    "................",
    ".......xw.......",
    "......x..w......",
    ".....x....w.....",
    ".....x....w.....",
    "....343...x.....",
    "...34432..x.....",
    "...44321..x.....",
    "...3.1.1..w.....",
    "..........x.....",
    ".........x......",
    "......stx.......",
    "....sttsxtt.....",
    "..sttuttuttts...",
    ".tuuvuuvuuuvut..",
]


def dunebell(seed=1544):
    """A wiry stem curling up out of a sand drift and nodding one sand-rose bell."""
    return _sprite(DUNEBELL, _shades("dunebell", "01234"), _shades("wire", "yxw", 1), _shades("sand", "vuts", 1))


WEEPWORT = [
    "................",
    "................",
    "......4.4.......",
    "....4434344.....",
    "...434.3.4344...",
    "..434.43.3.343..",
    ".434.4.3.4..343.",
    ".43.43.33.4..34.",
    "434.4..3.3.4.434",
    "43.43..3..3.4.43",
    "3..4...3...3..3.",
    "3.3....3....3.3.",
    "g.3...232...3.g.",
    "h.....232.....h.",
    ".....22322......",
    "......1211......",
]


def weepwort(seed=1545):
    """Fern fronds that arch out and droop; a bead of green sap swells at each drooping tip."""
    return _sprite(WEEPWORT, _shades("fern", "01234"), {"g": ("sap", 3), "h": ("sap", 1)})


FLORETS = [(7, 8), (4, 9), (10, 9), (13, 11), (2, 11), (6, 11), (9, 12), (4, 13), (12, 13), (7, 14)]


def ochrebloom(seed=1546):
    """A low dome cushion of grey-green leaves (lit top-left as one lump) packed with rust-red florets, each a
    four-petal cross round a dark eye, brighter on the lit side of the dome."""
    c = Canvas("cushion_leaf", 0)
    c.alpha[:] = 0
    y, x = np.mgrid[0:N, 0:N]
    dome = ((x - 7.5) / 7.5) ** 2 + ((y - 15.5) / 8.0) ** 2 <= 1.0
    dome_shade(c, dome, "cushion_leaf", seed, shades=(0, 3), noise=0.5)
    for fx, fy in FLORETS:
        lit = 1 if fx + fy < 18 else 0
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            px, py = fx + dx, fy + dy
            if 0 <= px < N and 0 <= py < N and dome[py, px]:
                c.mat[py, px] = "ochre"
                c.idx[py, px] = 1 if (dx, dy) == (0, 0) else (4 if dy < 0 or dx < 0 else 3) + lit
    return c, None


# ---------------------------------------------------------------- Hardlands (Act 5)

RIMEBLOOM = [
    "................",
    "................",
    "......ab........",
    "...ba.abb.ab....",
    "...abbabcbbc....",
    "....bbcyycb.....",
    "..abbcyyycbbc...",
    "...bccbyccbc....",
    "....cc.bc.cc....",
    ".......3........",
    "..f4...3...4f...",
    ".f443..3..344f..",
    "..f343.3.343f...",
    "...f2333332f....",
    ".....2333.......",
    "......121.......",
]
RIME_KEY = {"a": ("rimebloom", 4), "b": ("rimebloom", 3), "c": ("rimebloom", 2), "y": ("gild", 3),
            "f": ("rime", 3)}


def rimebloom(seed=1547):
    """A pale five-petal flower with a warm eye over grey-green leaves furred with frost along their edges."""
    return _sprite(RIMEBLOOM, _shades("rime_leaf", "01234"), RIME_KEY)


BRIMSTONE_THISTLE = [
    "................",
    ".....s.s.s......",
    "....sts.tst.....",
    "....tutstut.....",
    ".....uvuvu......",
    "....3.343.3.....",
    "...2.34443.2....",
    ".....23432......",
    "......232.......",
    ".......3........",
    ".4.....3.....4..",
    "3t4...434...4t3.",
    ".343.4.3.4.343..",
    "..23434.43432...",
    "...2232.2322....",
    ".....1121.......",
]


def brimstone_thistle(seed=1548):
    """Spiny leaves and a bracted thistle head whose brush, and the leaf tips, are crusted sulphur-yellow."""
    return _sprite(BRIMSTONE_THISTLE, _shades("thistle_leaf", "01234"), _shades("sulphur", "vuts", 2))


# ---------------------------------------------------------------- Outlands (Act 7)

GHOSTBRIAR = [
    "......4.........",
    ".....3.4....4...",
    ".4...3..4..3....",
    "..3..34..3.3.4..",
    "..3.3.3..33..3..",
    ".3..3..3.3..3...",
    "4.3.3..33...3...",
    "..33..3.3..3.4..",
    "...3..3..3.3....",
    ".4.3.3...33..4..",
    "..33.3...3..3...",
    "...3.3..3..3....",
    "...33..3..3.....",
    "....3.3.33......",
    "....23232.......",
    ".....211........",
]


def ghostbriar(seed=1549):
    """Straggling upright grey canes forking as they climb, side thorns pale, the whole bramble half clear like the
    petrified trunks it grows among."""
    c, _ = _sprite(GHOSTBRIAR, _shades("ghost", "01234"))
    c.alpha[c.alpha > 0] = 176
    return c, None


NIGHTGLORY = [
    "................",
    "....bcccb.......",
    "...bcdgdcb......",
    "..bcdbdbdcb.....",
    "..cdbewebdc.....",
    "..cgdwwwdgc.....",
    "..cdbewebdc.....",
    "...cdbdbdc.4....",
    "....cdgdc.454...",
    ".....ccc.4553...",
    "...34..3..432...",
    "..3453.3.3......",
    "..2453..3.......",
    "...23..3........",
    ".......3........",
    "......32........",
]
GLORY_KEY = {"w": ("nightglory", 5), "e": ("nightglory", 4), "b": ("nightglory", 3), "c": ("nightglory", 1),
             "d": ("nightglory", 2), "g": ("gild", 5)}


def nightglory(seed=1550):
    """A twining vine with heart-shaped leaves under a deep-blue trumpet seen face-on: a pale star at its throat,
    gold specks on the flare."""
    return _sprite(NIGHTGLORY, GREEN, GLORY_KEY)


# ---------------------------------------------------------------- Nether (Act 4) and End (Act 8)

ASHPETAL = [
    "................",
    "................",
    ".......e........",
    "...e...d...e....",
    "....dc.d.cd.....",
    ".....cbcbc......",
    "..edcbaabcde....",
    ".....cbabc......",
    "....dc.c.cd.....",
    "...e...3...e....",
    ".......3........",
    "..2....3....2...",
    "...32..3..23....",
    "..1.323332.1....",
    "....12333321....",
    "...0.111111.0...",
]


def ashpetal(seed=1551):
    """A low charred rosette and one stalk, crowned by an eight-rayed ember star with a white-hot heart (light 7)."""
    return _lit(ASHPETAL, "abcde", _shades("cinder_stem", "0123"), _shades("ember", "edcba", 1))


SOULWICK = [
    ".......e........",
    "......ed........",
    "......dce.......",
    ".....dcbd.......",
    ".....cbac.......",
    ".....dbad.......",
    "......cc........",
    "......43........",
    "......42...e....",
    "......32..dcd...",
    "......32..cac...",
    "......32...4....",
    "..3...32...3....",
    "...3..321.32....",
    "....3.3213......",
    ".....22111......",
]


def soulwick(seed=1552):
    """A candle-straight stalk with a cold soul-blue flame at its tip, a shorter wick lit beside it (light 6)."""
    return _lit(SOULWICK, "abcde", _shades("soulwick_stalk", "01234"), _shades("soul_flame", "edcba"))


STARWORT = [
    "................",
    "...c...b...c....",
    "....c..b..c.....",
    ".....dbcbd......",
    "..cc.bayab.cc...",
    ".bbbbaxyxabbbb..",
    "..cc.bayab.cc...",
    ".....dbcbd......",
    "....c..b..c.....",
    "...c...3...c....",
    ".......3........",
    "..2....2.....2..",
    "...21..2...12...",
    "....2112..12....",
    ".....12211......",
    "......100.......",
]
STAR_KEY = {"a": ("starwort", 5), "b": ("starwort", 4), "c": ("starwort", 3), "d": ("starwort", 2),
            "x": ("starfleck", 1), "y": ("starfleck", 0)}


def starwort(seed=1553):
    """A violet starburst of thin rays round a bright heart, on a pale End stem with small leaves (light 6); the heart
    and its flecks glow, the rays do not."""
    return _lit(STARWORT, "axy", _shades("end_stem", "0123"), STAR_KEY)


# ---------------------------------------------------------------- cochineal (item)

COCHINEAL = [
    "................",
    "................",
    "................",
    "........bbbb....",
    "...aaa.bbbbbb...",
    "..aaaaabbbbbbb..",
    "..aaaaabbbbbbb..",
    "..aaaaa.bbbbb...",
    "...aaa..........",
    "......cccc..dd..",
    ".....cccccc.ddd.",
    "....ccccccc.ddd.",
    "....cccccc...d..",
    ".....cccc.......",
    "................",
    "................",
]


def cochineal(seed=1554):
    """Four scale insects: carmine ovals lit as lumps from the top-left, ridged across their backs every other row,
    white wax dusted thick over their upper halves and thinning below."""
    c = Canvas("carmine", 0)
    c.alpha[:] = 0
    rows_of = np.arange(N)[:, None]
    for k, ch in enumerate("abcd"):
        m = mask_of(COCHINEAL, ch)
        dome_shade(c, m, "carmine", seed + k, shades=(0, 4), noise=0.25)
        rows = np.nonzero(m.any(1))[0]
        for r in rows[1:-1:2]:  # body segments: a darker ridge every other row
            c.shift(m & (rows_of == r) & (c.idx > 1), -1, 1)
        mid = (rows[0] + rows[-1]) / 2
        speckle(c, m & (rows_of <= mid), "wax", seed + 10 + k, 0.65, (1, 3))
        speckle(c, m & (rows_of > mid) & (rows_of < rows[-1]), "wax", seed + 20 + k, 0.2, (0, 1))
    return c, None


DESIGNS = {f.__name__: f for f in (
    pearlrush, gildleaf, four_oclock, wispbell, nightsedge, prismheath, duskthorn, mirage_lily, dunebell, weepwort,
    ochrebloom, rimebloom, brimstone_thistle, ghostbriar, nightglory, ashpetal, soulwick, starwort, cochineal)}
