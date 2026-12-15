"""Town-building designs (Exile Command and the settlement blocks), drawn with pixel_style by vanilla's rules.

The Command Post is a campaign table: an oak top framed in mitred boards with a pinned map under it (sea washed
darker along the west coast, an inked shoreline, a river, a compass cross and two marker pins, copper for ours and
brass for a townsperson's post), plank aprons, square legs shod in brass, and a brass pointer rod.

The kitchen's Prep Table (#709) is a butcher's block: an end-grain top of small glued blocks, each with its own pith
laid in a staggered checker of two tones and scored by the knife; its sides are long-grain staves
glued edge to edge, with the top's end grain showing as a lip where the side meets it.

Material names refer to ramps in families.json ("oak" is palette.json's wood ramp, 7 shades: 0-1 joints, 2 shadow,
3-5 faces, 6 highlight; "parchment" 7, "ink" 3, "brass" 7, "copper" 7).
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, bevel, clumps, courses, crack, edges, path, per_unit, stamp, streaks

ALL = np.ones((N, N), bool)

# The table top: 'T', 'L', 'B', 'R' the frame's boards (mitred at the corners), '~' sea, 'c' shore ink, 'r' river,
# 'k' compass ink, 'p' copper pin, 'b' brass pin, '.' dry land.
MAP_TABLE = [
    "TTTTTTTTTTTTTTTT",
    "LTTTTTTTTTTTTTTR",
    "LL~~~c........RR",
    "LL~~c......r..RR",
    "LL~c.......r..RR",
    "LL~c......r...RR",
    "LL~~c.....r.p.RR",
    "LL~~~c...r....RR",
    "LL~~~~c..r....RR",
    "LL~~~c..r.....RR",
    "LL~~c..r....k.RR",
    "LL~c..b.r..kkkRR",
    "LL~c.....r..k.RR",
    "LL~~c....r....RR",
    "LBBBBBBBBBBBBBBR",
    "BBBBBBBBBBBBBBBB",
]


def command_post_top(seed=201):
    """The map table's top face: a 2 px mitred oak frame lit from the top-left around a 12x12 parchment map."""
    m = stamp(MAP_TABLE)
    c = Canvas("oak", 4)
    label = np.zeros((N, N), int)
    for uid, ch in enumerate("TLBR", 1):
        label[m[ch]] = uid
    wood = label > 0
    c.set(m["T"] | m["B"], streaks(seed, 1, [3, 4, 5], [2, 5, 2], run=(2, 6)))
    c.set(m["L"] | m["R"], streaks(seed + 1, 0, [3, 4, 5], [2, 5, 2], run=(2, 6)))
    bevel(c, label, top=+1, left=+1, bottom=-1, right=-1, lo=2, hi=6, wrap=False)
    c.shift(m["B"] | m["R"], -1, 2, 6)  # the far boards sit in shadow
    c.set(~wood, clumps(seed + 2, [4, 5, 6], [2, 6, 3], grain=1), "parchment")
    c.set(m["~"], clumps(seed + 3, [2, 3], [3, 5], grain=1), "parchment")
    c.set(m["c"], 1, "ink")
    c.set(m["r"], 2, "parchment")
    c.set(m["k"], 0, "ink")
    for ch, mat in (("p", "copper"), ("b", "brass")):
        c.set(m[ch], 5, mat)
        y, x = np.argwhere(m[ch])[0]
        c.set(_at(y + 1, x + 1), 2, "parchment")  # the pin's shadow on the paper
    return c, None


def _at(y: int, x: int) -> np.ndarray:
    m = np.zeros((N, N), bool)
    m[y % N, x % N] = True
    return m


def command_post_apron(seed=202):
    """Oak boards 4 px high (the model's apron samples rows 2-4, one board's lit top, face and shadow)."""
    label, joint = courses([(4, [16], 3), (4, [16], 11), (4, [16], 6), (4, [16], 14)])
    label, joint = np.roll(label, 2, 0), np.roll(joint, 2, 0)
    c = Canvas("oak", 1)
    c.set(~joint, streaks(seed, 1, [3, 4, 5], [3, 5, 2], run=(2, 7)))
    per_unit(c, label, seed + 1, choices=(-1, 0, 1))
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=2, hi=6)
    c.set(joint, 1)
    c.set(path([(6, 3), (7, 3)]), 2)  # a nail pair on the apron
    return c, None


def command_post_leg(seed=203):
    """Square oak legs 2 px wide with vertical grain, lit on the left, and a brass shoe on the last two rows."""
    c = Canvas("oak", 4)
    c.set(ALL, streaks(seed, 0, [3, 4, 5], [2, 5, 2], run=(3, 7)))
    x = np.arange(N)[None, :].repeat(N, 0)
    c.shift(x % 2 == 0, +1, 2, 6)
    c.shift(x % 2 == 1, -1, 2, 6)
    shoe = np.zeros((N, N), bool)
    shoe[14:, :] = True
    c.set(shoe & (x % 2 == 0), 5, "brass")
    c.set(shoe & (x % 2 == 1), 3, "brass")
    c.idx[14, ::2] = 6
    c.idx[5, :] = np.where(x[5] % 2 == 0, 5, 4)  # end grain where the leg meets the apron
    c.idx[:2, :] = np.where(x[:2] % 2 == 0, 5, 3)  # the leg's foot (its down face samples rows 0-1)
    return c, None


def command_post_brass(seed=204):
    """Polished brass in 2 px rods: each rod's top row and left column bright, a soft clump along its length."""
    c = Canvas("brass", 4)
    c.set(ALL, clumps(seed, [3, 4, 5], [2, 6, 2], grain=1))
    y = np.arange(N)[:, None].repeat(N, 1)
    c.shift(y % 2 == 0, +1, 2, 6)
    c.shift(y % 2 == 1, -1, 1, 6)
    c.idx[:, 0] = np.maximum(c.idx[:, 0], 5)
    c.idx[0, :6] = 6
    c.idx[1, 1] = 3
    return c, None


def butcher_block_top(seed=211):
    """End grain: 4 px blocks (joint included) in courses offset by 2, every other block a step darker, each lit
    along its top row with its pith in the middle, and two knife scores across the grain."""
    label, joint = courses([(4, [4, 4, 4, 4], 0), (4, [4, 4, 4, 4], 2)] * 2)
    row = (label - 1) // 4
    dark = (label > 0) & (((label - 1) + row) % 2 == 1)
    c = Canvas("oak", 4)
    c.set(dark, 3)  # the checker: every other block from the darker heartwood
    per_unit(c, label, seed, choices=(-1, 0, 0, 0, 1))
    for u in np.unique(label[label > 0]):
        cell = label == u
        top = cell & (np.roll(label, 1, 0) != u)
        c.shift(top, +1, 2, 6)  # lit from above
        y, x = np.argwhere(cell & ~top & (np.roll(label, 1, 1) == u) & (np.roll(label, -1, 1) == u))[0]
        c.shift(_at(y, x), -1, 2)  # the pith, the block's centre
    c.set(joint, 2)
    for pts in (((2, 3), (7, 6)), ((9, 11), (13, 13))):
        crack(c, pts, groove=2, lip_by=0)  # knife scores
    return c, None


def butcher_block_side(seed=212):
    """Long-grain staves 3-4 px wide glued edge to edge (a 1 px glue line, shade 2), vertical grain, each stave its
    own tone. The model samples rows 4-15: row 4 is the top's end grain as a bright lip, row 15 the foot's shadow."""
    label = np.zeros((N, N), int)
    glue = np.zeros((N, N), bool)
    x = 0
    for uid, w in enumerate((4, 3, 4, 5), 1):
        label[:, x:x + w - 1] = uid
        glue[:, x + w - 1] = True
        x += w
    c = Canvas("oak", 4)
    c.set(~glue, streaks(seed, 0, [3, 4, 5], [2, 5, 2], run=(3, 8)))
    per_unit(c, label, seed + 1, choices=(-1, 0, 1))
    _, left, _, right = edges(label)
    c.shift(left, +1, 2, 6)
    c.shift(right, -1, 2, 6)
    c.set(glue, 2)
    c.idx[:4, :] = c.idx[8:12, :]  # rows the model never shows repeat the stave face, so the sheet still tiles
    c.idx[4, :] = np.where(np.arange(N) % 4 == 3, 3, 6)  # the end-grain lip, its block joints marked
    c.idx[5, :] = np.maximum(c.idx[5, :] - 1, 2)
    c.idx[15, :] = np.maximum(c.idx[15, :] - 1, 2)
    return c, None


def alarm_bell_iron(seed=221):
    """The alarm bell's cast iron (#1922), one sheet the model samples in three bands: rows 0-3 the shoulder under its
    cast ridge, rows 4-11 the waist with a sheen down its lit left side, rows 12-15 the sound bow, a raised band with a
    bright rim. Soft clumps for the casting skin; no outline (a block texture)."""
    c = Canvas("cast_iron", 3)
    c.set(ALL, clumps(seed, [2, 3, 4], [1, 7, 2], grain=1))
    x = np.arange(N)[None, :].repeat(N, 0)
    c.shift((x >= 1) & (x <= 3), +1, 2, 5)  # the sheen down the lit side
    c.shift(x >= 13, -1, 1, 5)  # the far side in shadow
    c.idx[3, :] = np.maximum(c.idx[3, :] - 1, 1)  # under the shoulder's ridge
    c.idx[0, :] = np.where(x[0] <= 5, 5, 4)  # the ridge's lit top
    c.idx[11, :] = 1  # the groove above the sound bow
    c.idx[12, :] = np.where(x[12] <= 5, 5, 4)  # the bow's rim, brightest on the lit side
    c.idx[15, :] = 1  # the lip's shadow
    return c, None


# The notice board's face (Ian, 2026-12-12: "The notice board doesn't look like a notice board"). The model shows
# rows 2-13 and columns 2-13 (between its posts): 'F' the frame's lit top and left, 'G' its shadowed bottom and right, '.' cork, 'P' a
# pinned note, 'I' its inked lines, 's' a note's shadow on the cork, 'c' a copper pin, 'b' a brass pin, 'r' a red
# wax seal (the reeve's ask). The rest repeats the cork so the sheet tiles.
NOTICE_FACE = [
    "................",
    "................",
    "..FFFFFFFFFFFF..",
    "..F..........G..",
    "..FPcP.PPbPP.G..",
    "..FPIPsPIIIPsG..",
    "..FPPPsPPPPPsG..",
    "..FPIPsPIIPPsG..",
    "..FPPPsPIIIrsG..",
    "..F.sssPPPPPsG..",
    "..FPbP..sssssG..",
    "..FPIPs......G..",
    "..FPPPs......G..",
    "..GGGGGGGGGGGG..",
    "................",
    "................",
]


def notice_board_face(seed=231):
    """A cork board in a 1 px oak frame (lit top-left), three pinned notes in parchment with faded writing, each casting
    a 1 px shadow down and right on the cork, copper and brass pins, and a red wax seal on the reeve's ask."""
    m = stamp(NOTICE_FACE)
    c = Canvas("stripped_cork", 3)
    c.set(ALL, clumps(seed, [2, 3, 4], [3, 5, 2], grain=1))
    c.set(m["s"], 2)
    c.set(m["F"], streaks(seed + 1, 1, [4, 5, 6], [2, 5, 2], run=(2, 6)), "oak")
    c.set(m["G"], streaks(seed + 2, 1, [2, 3], [3, 4], run=(2, 6)), "oak")
    c.set(m["P"], clumps(seed + 3, [4, 5, 6], [2, 6, 3], grain=1), "parchment")
    c.set(m["I"], 2, "parchment")
    c.set(m["c"], 5, "copper")
    c.set(m["b"], 5, "brass")
    c.set(m["r"], 3, "copper")
    return c, None


def notice_board_back(seed=232):
    """The board's back and edges: oak boards laid across, 4 px high with 1 px joints, lit along each board's top."""
    label, joint = courses([(4, [16], 3), (4, [16], 11), (4, [16], 6), (4, [16], 14)])
    c = Canvas("oak", 1)
    c.set(~joint, streaks(seed, 1, [3, 4, 5], [3, 5, 2], run=(2, 7)))
    per_unit(c, label, seed + 1, choices=(-1, 0, 1))
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=2, hi=6)
    c.set(joint, 1)
    return c, None


DESIGNS = {f.__name__: f for f in (command_post_top, command_post_apron, command_post_leg, command_post_brass,
                                   butcher_block_top, butcher_block_side, alarm_bell_iron,
                                   notice_board_face, notice_board_back)}
