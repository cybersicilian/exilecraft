"""Palm frond designs (#1313): the four Dynamic Trees palms' frond sprites, drawn by vanilla's rules.

Dynamic Trees' palm leaves read one 16x16 sprite two ways (dynamictrees:large_palm_fronds and
dynamictrees:block/smartmodel/palm/core_top):
- rows 0-3, columns 0-14: one frond, laid along its length from the trunk (column 0) to the tip (column 14), bent
  into eight sweeping fronds around the crown (LargePalmLeavesBakedModel: u 0-0.9375, v 0-0.25);
- rows 4-15: the crown's upright tuft seen from the side, stretched over four crossed planes three blocks wide
  (core_top: uv [0, 4, 16, 16]), its base at the bottom centre.
Column 15 of the frond rows is unused.

Each palm is its own drawing, not a recolour: the beach palm (Beachparty) a lush drooping pinnate frond with a pale
midrib; the coconut palm (Fish of Thieves) heavier and lower, with a straw rachis and yellowing old leaflets; the date
palm (Spawn) stiff, upright and spined at the base, in greys because Spawn tints its leaves with the grass colour
(Dynamic Trees passes that tint to the fronds); the fan palm (Blooming Nature) a petiole ending in a pleated fan.
Leaflets are 1 px strokes with gaps (cutout), lit from the top-left: the upper side and upper arches brightest, the
lower side and the hanging leaflets a shade or two down.

Materials are ramps in families.json: "foliage" and "rope" (palette.json), "leaves" (the grey tint ramp the redwood
leaves use), "biomass" (palette.json, Blooming Nature's olive fan).
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, stamp


def paint(art: list[str], key: dict[str, tuple[str, int]]) -> Canvas:
    """A hand-drawn sprite: each character names (material, shade); '.' is open (transparent)."""
    masks = stamp(art)
    c = Canvas(next(iter(key.values()))[0])
    drawn = np.zeros((N, N), bool)
    for ch, m in masks.items():
        mat, shade = key[ch]
        c.set(m, shade, mat)
        drawn |= m
    c.clear(~drawn)
    return c


def shades(material: str, digits: str = "0123456") -> dict[str, tuple[str, int]]:
    return {d: (material, int(d)) for d in digits}


# Beach palm: combs of leaflets either side of a lit midrib (r); the tuft a spear leaf between arching fronds.
BEACH = [
    "..4.5.4.5.4.4...",
    ".344343443433...",
    "2rrrrrrrrrrrrrr.",
    "...2.1.2.1.2.1..",
    ".......54.......",
    "..rrr..54..rrr..",
    ".r.4.r.54.r.4.r.",
    "r3.4.3r54r3.4.3r",
    "32.3.2.54.2.3.23",
    "2..2...43...2..2",
    "....qqq43qqq....",
    "...q.3.32.3.q...",
    "..q3.2.32.2.3q..",
    ".q.2...21...2.q.",
    "q2.....21.....2q",
    ".1.....11.....1.",
]


def palm_frond(seed=0):
    return paint(BEACH, {**shades("foliage", "012345"), "r": ("foliage", 5), "q": ("foliage", 4)}), None


# Coconut palm: a straw rachis (a-e: rope shades), long hanging leaflets, old leaflets yellowing at the base (y, Y).
COCONUT = [
    ".Y.4.4.5.4.4.3..",
    "yY343443434332..",
    "bccdddddddddddd.",
    "..Y.2.1.2.1.2.1.",
    "................",
    ".......54.......",
    "...ddd.54.ddd...",
    "..d.4.d54d.4.d..",
    ".d4.4..54..4.4d.",
    "d.3.3..43..3.3.d",
    "4.2....43....2.4",
    "3....bbcbbb....3",
    "....bY.cb.Yb....",
    "...b.y.ba.y.b...",
    "..bY...ba...Yb..",
    ".b.y...a....y.b.",
]


def coconut_palm_frond(seed=0):
    key = {**shades("foliage", "012345"), **{ch: ("rope", i) for i, ch in enumerate("abcde")},
           "y": ("rope", 4), "Y": ("rope", 3)}
    return paint(COCONUT, key), None


# Date palm (greys for the grass tint): stiff leaflets close along the rib, dark spines at the base (s), the tuft a
# stiff upright V of straight fronds.
DATE = [
    ".s.4.5.4.5.4.4..",
    "s.s55444554443..",
    "1223444444444443",
    ".s.2.1.2.1.2.1..",
    "..5....5.....4..",
    "...5...54...4...",
    "....5..54..4....",
    "4...5..54..4...3",
    ".4...5.54.4...3.",
    "..4..5.43.4..3..",
    "...4..5434..3...",
    "2...4.5434.3...2",
    ".22..4.43.3..22.",
    "...222.21.222...",
    "......1211......",
    ".......21.......",
]


def date_palm_frond(seed=0):
    return paint(DATE, {**shades("leaves", "012345"), "s": ("leaves", 0)}), None


# Fan palm: a petiole (p) ending in a fan whose pleats run out from the petiole's end, split at the rim; the tuft three
# fans on stalks.
FAN = [
    ".........555554.",
    ".......4333332..",
    "ppppppp44444444.",
    ".........22222..",
    ".......5.4......",
    ".....53524......",
    ".....5352424....",
    "....35352424....",
    "...535352424....",
    "...4242413131...",
    "4.4....pp....3.3",
    "4242...pp...2323",
    "4242...pp...2323",
    "....pp.pp.pp....",
    "......pppp......",
    ".......pp.......",
]


def fan_palm_frond(seed=0):
    return paint(FAN, {**shades("biomass", "012345"), "p": ("biomass", 2)}), None


DESIGNS = {f.__name__: f for f in (palm_frond, coconut_palm_frond, date_palm_frond, fan_palm_frond)}
