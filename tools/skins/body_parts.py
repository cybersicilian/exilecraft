"""What some species grow, as boxes on the body (shapes.py): ears, horns, muzzles, tails and backs (#1647). Skin is
'tone' (tinted by the skin's lightest shade, or a picked colour), hair 'hair'; horn, ivory and the rest are their own.

Each is drawn by a function of a Shape and a seed; its species are listed beside it in SPECIES (empty: any).
"""
from __future__ import annotations

from typing import Callable

from hair_art import _spikes, _tuft
from shapes import ARMS, BODIES, HEADS, Shape
from skin_kit import Box, Layer

SKIN = {"mat": "tone", "shades": (2, 3, 4), "weights": (1, 4, 2)}
HORN = {"mat": "horn", "shades": (1, 2, 3), "weights": (1, 2, 1)}
IVORY = {"mat": "ivory", "shades": (1, 2, 3), "weights": (1, 2, 1)}


def _inner(L: Layer, box: Box, mat="pinkskin"):
    """The inside of an ear, on its front face."""
    x0, y0, w, h = box.face("front")
    for y in range(1, h):
        for x in range(1, w - 1):
            L.put(x0 + x, y0 + y, mat, 1)


def _rings(L: Layer, box: Box, every=2, mat="horn"):
    x0, y0, W, H = box.band()
    for y in range(0, H, every):
        for x in range(W):
            L.put(x0 + x, y0 + y, mat, 0)


def _tip(mat: str, rows=2, shade=2):
    def go(L: Layer, box: Box):
        x0, y0, W, H = box.band()
        for y in range(H - rows, H):
            for x in range(W):
                L.put(x0 + x, y0 + y, mat, shade)
    return go


def _ribs(L: Layer, box: Box):
    """Fin rays: a dark line every third column, a light one beside it."""
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(0, W, 3):
            L.put(x0 + x, y0 + y, "tone", 1)
            L.put(x0 + (x + 1) % W, y0 + y, "tone", 4)


def _vanes(L: Layer, box: Box):
    """Flight feathers: each two columns wide, its shaft light, its tip dark and a step lower than its neighbour's."""
    x0, y0, W, H = box.band()
    for x in range(W):
        for y in range(H):
            L.put(x0 + x, y0 + y, "tone", 4 if x % 2 and y < H - 2 else 1 if y >= H - 1 - x // 2 % 2 else 3 - (y < 2))


def _plates(L: Layer, box: Box):
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(W):
            if y % 4 == 3:
                L.put(x0 + x, y0 + y, "tone", 1)
            elif y % 4 == 0:
                L.put(x0 + x, y0 + y, "tone", 4)


def _membrane(L: Layer, box: Box):
    """A wing's skin between its ribs."""
    for side in ("front", "back"):
        x0, y0, w, h = box.face(side)
        for x in range(w):
            for y in range(h):
                if y >= h - (x * 3) % 4 // 1 and x % 4:
                    L.erase(x0 + x, y0 + y)
                elif x % 4 == 0:
                    L.put(x0 + x, y0 + y, "tone", 1)


# ---------------------------------------------------------------- ears

# Every ear's root is sunk half a pixel or more into the side or top of the head (x -4..4, y -8..0), so it grows from
# the head instead of hanging beside it; a pair shares one texture, so a painted shape is symmetric.

def ears_pointed(S, s): S.pair(HEADS, (-4.6, -6.2, -1.2), (1, 3, 2), seed=s, pivot=(-4, -4, 0), turn=(-14, 0, -24), **SKIN); S.pair(HEADS, (-4.5, -7.6, -0.4), (1, 2, 1), seed=s + 1, pivot=(-4, -4, 0), turn=(-14, 0, -24), **SKIN)


def ears_long(S, s):
    """An elf's ear: a root two pixels tall from the side of the head, narrowing to a one-pixel tip."""
    S.pair(HEADS, (-7.4, -6, -0.6), (4, 2, 1), seed=s, pivot=(-4, -5, 0), turn=(0, 18, 16), **SKIN)
    S.pair(HEADS, (-9.4, -6.2, -0.5), (2, 1, 1), seed=s + 1, pivot=(-4, -5, 0), turn=(0, 18, 16), **SKIN)


def ears_cat(S, s):
    S.pair(HEADS, (-4.3, -10.6, -1), (3, 3, 1), seed=s, paint=_inner, pivot=(-3, -8, 0), turn=(0, 0, -8), **SKIN)
    S.pair(HEADS, (-3.4, -11.4, -0.9), (1, 1, 1), seed=s + 1, pivot=(-3, -8, 0), turn=(0, 0, -8), **SKIN)


def ears_jackal(S, s):
    S.pair(HEADS, (-4.2, -13, -0.5), (3, 5, 1), seed=s, paint=_inner, pivot=(-3, -8, 0), turn=(6, 0, -10), **SKIN)
    S.pair(HEADS, (-3.3, -14.6, -0.4), (1, 2, 1), seed=s + 1, pivot=(-3, -8, 0), turn=(6, 0, -10), **SKIN)


def ears_round(S, s): S.pair(HEADS, (-5.2, -9.8, -0.5), (3, 3, 1), seed=s, paint=_inner, **SKIN)
def ears_floppy(S, s): S.pair(HEADS, (-4.6, -7, -2), (1, 5, 3), seed=s, pivot=(-4, -7, 0), turn=(0, 0, 14), **SKIN)
def ears_cow(S, s): S.pair(HEADS, (-7.6, -6.4, -0.5), (4, 2, 1), seed=s, paint=_inner, pivot=(-4, -5.5, 0), turn=(0, 14, -10), **SKIN)
def ears_pig(S, s): S.pair(HEADS, (-4.6, -6.6, -1), (1, 5, 4), seed=s, pivot=(-4, -6.6, 1), turn=(0, 0, 24), **SKIN)


def ears_bat(S, s):
    """Tall and pointed, standing from the top corners of the head and leaning out."""
    S.pair(HEADS, (-5.6, -13, -0.5), (4, 6, 1), seed=s, paint=_pointed_ear, pivot=(-3.6, -7.5, 0), turn=(0, 12, -20), **SKIN)


def _pointed_ear(L: Layer, box: Box):
    """A tall ear narrowing to a tip at the top middle, pink inside; symmetric, since a pair shares the texture."""
    for side in ("front", "back"):
        x0, y0, w, h = box.face(side)
        for y in range(h):
            half = (y + 1) * w / (2 * h) + 0.25
            for x in range(w):
                if abs(x + 0.5 - w / 2) > half:
                    L.erase(x0 + x, y0 + y)
                elif side == "front" and y >= 2 and 0 < x < w - 1:
                    L.put(x0 + x, y0 + y, "pinkskin", 1)
    for side in ("left", "right"):
        x0, y0, w, h = box.face(side)
        for x in range(w):
            for y in range(h - 2):
                L.erase(x0 + x, y0 + y)
    tx, ty, w, d = box.top()
    for x in range(w):
        for y in range(d):
            if abs(x + 0.5 - w / 2) > 0.75:
                L.erase(tx + x, ty + y)


def ears_fin(S, s):
    S.pair(HEADS, (-8, -8, 0), (4, 6, 1), seed=s, paint=lambda l, b: (_ribs(l, b), _tuft(l, b, 1)), pivot=(-4, -5, 0), turn=(0, 34, 0), **SKIN)


def ears_tufted(S, s):
    S.pair(HEADS, (-4.4, -11, -0.5), (2, 4, 2), seed=s, paint=lambda l, b: (_vanes(l, b), _spikes(l, b)), pivot=(-3, -8, 0), turn=(-20, 0, -16), **SKIN)


# ---------------------------------------------------------------- horns

def horns_stubs(S, s): S.pair(HEADS, (-3.5, -9.6, -3.4), (2, 2, 2), seed=s, **HORN); S.pair(HEADS, (-3, -10.6, -2.9), (1, 1, 1), seed=s + 1, **HORN)


def horns_bull(S, s):
    S.pair(HEADS, (-7, -9.6, -1), (3, 2, 2), seed=s, paint=_rings, **HORN)
    S.pair(HEADS, (-8, -11.6, -1), (2, 3, 2), seed=s + 1, **IVORY)
    S.pair(HEADS, (-7.6, -13, -0.6), (1, 2, 1), seed=s + 2, **IVORY)


def horns_ram(S, s):
    S.pair(HEADS, (-6, -8.6, -1.5), (2, 3, 4), seed=s, paint=_rings, **HORN)
    S.pair(HEADS, (-6.6, -7.6, 1.6), (2, 4, 2), seed=s + 1, paint=_rings, **HORN)
    S.pair(HEADS, (-7, -4.6, -0.8), (2, 2, 3), seed=s + 2, **HORN)
    S.pair(HEADS, (-7.2, -5.6, -2.4), (1, 2, 2), seed=s + 3, **HORN)


def horns_swept(S, s):
    S.pair(HEADS, (-3.6, -9.4, -2), (2, 2, 4), seed=s, pivot=(-3, -8, 0), turn=(24, 0, 0), paint=_rings, **HORN)
    S.pair(HEADS, (-3.1, -9, 1.6), (1, 1, 4), seed=s + 1, pivot=(-3, -8, 0), turn=(30, 0, 0), **HORN)


def horns_curved(S, s):
    S.pair(HEADS, (-3.4, -10.8, -4), (2, 3, 2), seed=s, pivot=(-2.5, -8, -3), turn=(-12, 0, -14), paint=_rings, **HORN)
    S.pair(HEADS, (-3, -13.6, -3.4), (1, 3, 1), seed=s + 1, pivot=(-2.5, -8, -3), turn=(6, 0, -14), **HORN)


def horns_antlers(S, s):
    S.pair(HEADS, (-3.5, -13, -1), (1, 5, 1), seed=s, pivot=(-3, -8, 0), turn=(0, 0, -24), **HORN)
    S.pair(HEADS, (-6.5, -12, -1), (3, 1, 1), seed=s + 1, pivot=(-3, -8, 0), turn=(0, 0, -10), **HORN)
    S.pair(HEADS, (-3.5, -14, -3), (1, 1, 3), seed=s + 2, pivot=(-3, -8, 0), turn=(0, 0, -24), **HORN)
    S.pair(HEADS, (-6.5, -14, -1), (1, 3, 1), seed=s + 3, pivot=(-3, -8, 0), turn=(0, 0, -10), **HORN)


def horns_brow_spikes(S, s):
    for i, (x, h) in enumerate(((-3.5, 2), (-1.5, 3), (0.5, 3), (2.5, 2))):
        S.cube("head", (x, -8 - h + 0.4, -3.9), (1, h, 1), seed=s + i, pivot=(x, -8, -4), turn=(18, 0, 0), **HORN)


def horns_crest(S, s):
    for i, (z, h) in enumerate(((-3, 3), (-0.5, 4), (2, 3))):
        S.cube("head", (-0.5, -8 - h + 0.3, z), (1, h, 2), seed=s + i, pivot=(0, -8, z), turn=(-14, 0, 0), **SKIN, paint=_spikes)


def horns_crystal(S, s):
    for i, (x, z, h, t) in enumerate(((-2.6, -1, 4, -16), (1, -1.6, 5, 10), (-0.6, 1.4, 3, 4), (2.2, 1.2, 2, 22))):
        S.cube("head", (x, -8 - h + 0.5, z), (2 if h > 3 else 1, h, 2 if h > 3 else 1), "tone", s + i, shades=(3, 4, 5), weights=(2, 2, 2), lit=False,
               pivot=(x + 1, -8, z + 1), turn=(0, 0, t))


def horns_antennae(S, s):
    S.pair(HEADS, (-2, -13, -4), (1, 6, 1), seed=s, pivot=(-1.5, -8, -3.5), turn=(-22, 0, -16), sway=3, **HORN)
    S.pair(HEADS, (-2, -13, -9), (1, 1, 5), seed=s + 1, pivot=(-1.5, -8, -3.5), turn=(-22, 0, -16), sway=3, **HORN)


def horns_embers(S, s):
    for i, (x, z, h) in enumerate(((-3, -3, 3), (0, -3.6, 4), (2, -2.6, 3), (-2, 0, 4), (1, 1, 3), (-1, 2.4, 2))):
        S.cube("head", (x, -8 - h + 0.6, z), (1, h, 1), "lamp", s + i, shades=(1, 2, 3, 4), weights=(1, 2, 2, 1), sway=4, pivot=(x, -8, z),
               paint=lambda l, b: _tip("red", 1, 4)(l, b))


def horns_sprouts(S, s):
    for i, (x, z, t) in enumerate(((-2.4, -1, -22), (1.4, 0.6, 18), (-0.4, 2, 4))):
        S.cube("head", (x, -11, z), (1, 3, 1), "moss", s + i, shades=(2, 3, 4), weights=(1, 2, 1), pivot=(x, -8, z), turn=(0, 0, t), sway=2)
        S.cube("head", (x - 1, -12, z), (3, 1, 2), "green", s + 9 + i, shades=(3, 4, 5), weights=(1, 2, 2), pivot=(x, -8, z), turn=(0, 0, t), sway=2)


# ---------------------------------------------------------------- muzzles: worn with a face that paints the mouth

def face_muzzle(S, s):
    S.cube("head", (-2, -3.1, -6), (4, 2, 2), seed=s, **SKIN, paint=_nose)
    S.cube("head", (-1.5, -1.2, -5.4), (3, 1, 2), seed=s + 1, **SKIN)


def _nose(L: Layer, box: Box):
    x0, y0, w, _ = box.face("front")
    for x in (1, 2):
        L.put(x0 + x, y0, "soot", 1)
    for x in range(w):
        L.put(x0 + x, y0 + 1, "tone", 2)


def face_long_muzzle(S, s):
    S.cube("head", (-2, -3.1, -8), (4, 2, 4), seed=s, **SKIN, paint=_nostrils)
    S.cube("head", (-1.5, -1.2, -7.4), (3, 1, 4), seed=s + 1, mat="tone", shades=(1, 2, 3), weights=(1, 2, 1))


def _nostrils(L: Layer, box: Box):
    x0, y0, w, _ = box.face("front")
    L.put(x0, y0, "tone", 0)
    L.put(x0 + w - 1, y0, "tone", 0)


def face_snout(S, s): S.cube("head", (-2, -3.1, -5.4), (4, 3, 2), seed=s, **SKIN, paint=_pig)


def _pig(L: Layer, box: Box):
    x0, y0, w, h = box.face("front")
    for x in (0, w - 1):
        L.put(x0 + x, y0 + 1, "tone", 0)


def face_beak(S, s):
    S.cube("head", (-1, -4.4, -6.6), (2, 2, 3), mat="ochre", seed=s, shades=(2, 3, 4), weights=(1, 2, 1))
    S.cube("head", (-0.5, -3.4, -7.2), (1, 2, 1), mat="ochre", seed=s + 1, shades=(1, 2, 2), weights=(1, 1, 1))
    S.cube("head", (-0.5, -2.2, -5.6), (1, 1, 2), mat="ochre", seed=s + 2, shades=(1, 2, 2), weights=(1, 1, 1))


def face_tusks(S, s): S.pair(HEADS, (-2.6, -3.4, -5), (1, 2, 1), seed=s, pivot=(-2, -2, -4.5), turn=(0, 0, 8), **IVORY)
def face_fangs(S, s): S.pair(HEADS, (-1.6, -1.6, -4.7), (1, 2, 1), seed=s, grow=(-0.2, 0, -0.2), **IVORY)
def face_mandibles(S, s): S.pair(HEADS, (-3, -1.8, -6), (1, 1, 3), seed=s, pivot=(-2.5, -1.5, -4), turn=(0, -24, 0), sway=3, **HORN)


def face_tendrils(S, s):
    for i, (x, h) in enumerate(((-3, 3), (-1.4, 5), (0.4, 4), (2, 3))):
        S.cube("head", (x, -1.8, -4.8), (1, h, 1), seed=s + i, pivot=(x, -1.8, -4.4), turn=(-6, 0, (x + 0.5) * 3), sway=3, **SKIN)


def face_whiskers(S, s): S.pair(HEADS, (-6, -2.8, -4.4), (3, 1, 1), mat="whisker", seed=s, shades=(1, 2), weights=(1, 1), grow=(0, -0.4, -0.4), pivot=(-3, -2, -4), turn=(0, 10, 8))


# ---------------------------------------------------------------- tails

def _tail(S, s, segments, turn0, sway, mat=SKIN, paint_last=None, start=(0, 10.5, 1.6)):
    """A tail of tapering lengths, each leaning a little further."""
    x, y, z = start
    for i, (w, length, lean) in enumerate(segments):
        paint = paint_last if i == len(segments) - 1 else None
        S.cube("body", (x - w / 2, y, z), (w, length, w), seed=s + i, pivot=(0, start[1], start[2]), turn=(turn0 + lean, 0, 0), sway=sway,
               **mat, **({"paint": paint} if paint else {}))
        y += length - 0.6


def tail_cat(S, s): _tail(S, s, ((2, 5, 0), (1, 5, 6), (1, 4, 16)), 34, 8, paint_last=_tip("tone", 2, 5))
def tail_bushy(S, s): _tail(S, s, ((2, 4, 0), (4, 6, 4), (2, 3, 8)), 40, 6, paint_last=_tip("tone", 3, 5))
def tail_lizard(S, s): _tail(S, s, ((4, 5, 0), (3, 5, 8), (2, 5, 18), (1, 3, 24)), 36, 5)
def tail_serpent(S, s): _tail(S, s, ((5, 4, 0), (4, 5, 6), (3, 6, 16), (2, 5, 28)), 30, 7, start=(0, 9.5, 0.6))
def tail_cow(S, s): _tail(S, s, ((1, 5, 0), (1, 4, 2), (2, 3, 2)), 16, 6, paint_last=lambda l, b: (_tip("soot", 3, 2)(l, b), _tuft(l, b, 1)))
def tail_imp(S, s): _tail(S, s, ((1, 6, 0), (1, 5, 14), (3, 2, 22)), 30, 9, paint_last=_tip("tone", 2, 1))
def tail_pig(S, s): _tail(S, s, ((1, 2, 0), (1, 2, 60)), 70, 4)


def tail_fish(S, s):
    _tail(S, s, ((3, 4, 0), (2, 4, 8)), 30, 6)
    S.cube("body", (-3, 15.4, 3), (6, 4, 1), seed=s + 9, pivot=(0, 10.5, 1.6), turn=(40, 0, 0), sway=6, **SKIN,
           paint=lambda l, b: (_ribs(l, b), _tuft(l, b, 0)))


def tail_feathers(S, s):
    for i, x in enumerate((-3, -1, 1)):
        S.cube("body", (x, 10, 1.6), (2, 7, 1), seed=s + i, pivot=(0, 10, 2), turn=(34, 0, (1 - i) * -9), sway=2, **SKIN, paint=_vanes)


def tail_scorpion(S, s):
    _tail(S, s, ((3, 3, 0), (2, 4, 30), (2, 4, 64)), 60, 4)


def tail_coil(S, s):
    """A Coilkin's serpent body from the waist down: it drops to the ground, curls forward and trails off behind."""
    from forms import ground
    g = ground("coilkin")
    S.cube("body", (-4, 10, -2), (8, 5, 4), seed=s, **SKIN, paint=_ribs)
    S.cube("body", (-3.5, 14.4, -2.4), (7, round(g - 16.4), 5), seed=s + 1, **SKIN, paint=_ribs)
    S.cube("body", (-3.5, g - 3, -5), (7, 3, 9), seed=s + 2, **SKIN)
    S.cube("body", (-3, g - 3, 3.4), (6, 3, 6), seed=s + 3, pivot=(0, g - 1.5, 3.4), turn=(0, 14, 0), sway=4, **SKIN)
    S.cube("body", (-2, g - 2, 8.6), (4, 2, 5), seed=s + 4, pivot=(0, g - 1, 8.6), turn=(0, 30, 0), sway=7, **SKIN)
    S.cube("body", (-1, g - 2, 12.8), (2, 2, 4), seed=s + 5, pivot=(0, g - 1, 12.8), turn=(0, 52, 0), sway=10, **SKIN)


def tail_mantle(S, s):
    """A Mantlefolk's skirt of arms from the waist to the ground, the tips curled outward. Walking, the arms step one
    after another round the skirt (stride: a sixth of a step apart, so opposite arms are half a step apart) and each
    bunches up as it lifts: a ripple that slurps along (Ian, 2026-12-07). A tip turns about its arm's pivot, so stays on."""
    from forms import ground
    g = ground("mantlefolk")
    first = tip = None
    # (x, z, lean, place round the skirt): front right to front left, then the back pair, left to right
    arms = ((-3, -1, -9, 3), (-1, -1.6, -3, 2), (1, -1.6, 3, 1), (3, -1, 9, 0), (-2.2, 1.4, -6, 4), (1.4, 1.4, 6, 5))
    for x, z, lean, ring in arms:
        step = round(ring / len(arms), 4)
        first = S.cube("body", (x - 1, 11, z - 1), (2, round(g - 12.5), 2), seed=s, like=first, pivot=(x, 11, z), turn=(0, 0, lean), sway=3,
                       stride=step, mat="tone", shades=(2, 3, 4), weights=(1, 4, 2))
        out = -1 if x < 0 else 1
        tip = S.cube("body", (x - 1 + out, g - 2, z - 1), (2, 2, 2), seed=s + 1, like=tip, pivot=(x, 11, z), sway=3, stride=step,
                     mat="tone", shades=(2, 3, 4), weights=(1, 4, 2))


# ---------------------------------------------------------------- backs

def back_wings(S, s):
    S.pair(BODIES, (-10, 0, 2), (9, 4, 1), seed=s, pivot=(-1.5, 1, 2), turn=(0, 26, 22), sway=4, **SKIN, paint=_vanes)
    S.pair(BODIES, (-10, 4, 2.1), (7, 4, 1), seed=s + 1, pivot=(-1.5, 1, 2), turn=(0, 26, 22), sway=4, **SKIN,
           paint=lambda l, b: (_vanes(l, b), _tuft(l, b, 1)))


def back_bat_wings(S, s):
    S.pair(BODIES, (-10, -1, 2), (9, 1, 1), seed=s, pivot=(-1.5, 1, 2), turn=(0, 30, 18), sway=4, **HORN)
    S.pair(BODIES, (-10, 0, 2), (9, 7, 1), seed=s + 1, pivot=(-1.5, 1, 2), turn=(0, 30, 18), sway=4, **SKIN, paint=_membrane)


def back_spines(S, s):
    for i, (y, h) in enumerate(((0.5, 2), (3, 3), (5.5, 3), (8, 2))):
        S.cube("body", (-0.5, y, 2), (1, 2, h), seed=s + i, pivot=(0, y, 2), turn=(-16, 0, 0), **HORN)


def back_fin(S, s): S.cube("body", (-0.5, 1, 2), (1, 8, 3), seed=s, **SKIN, paint=lambda l, b: (_ribs(l, b), _tuft(l, b, 1)))


def back_mushrooms(S, s):
    for i, (x, y, w) in enumerate(((-3.6, -1.2, 3), (1, 2, 4), (-2.4, 5, 2))):
        S.cube("body", (x + w / 2 - 0.5, y + 1, 2), (1, 2, 1), mat="cream", seed=s + i, shades=(2, 3), weights=(1, 1))
        S.cube("body", (x, y, 1.8), (w, 1, w), mat="madder" if i != 1 else "ochre", seed=s + 9 + i, shades=(2, 3, 4, 5), weights=(2, 3, 2, 1))


def back_moss(S, s):
    S.pair(ARMS, (-3, -2, -2), (4, 2, 4), mat="moss", seed=s, shades=(1, 2, 3, 4), weights=(1, 2, 2, 1), grow=(0.5, 0.5, 0.5),
           paint=lambda l, b: _tuft(l, b, 1))
    S.cube("body", (-4, -0.6, 1), (8, 2, 2), mat="moss", seed=s + 1, shades=(1, 2, 3, 4), weights=(1, 2, 2, 1), grow=(0.2, 0.2, 0.2))


def back_crystals(S, s):
    for i, (x, y, h, t) in enumerate(((-2.6, 1, 4, -18), (0.6, 0.4, 5, 12), (-0.8, 4, 3, 0), (2, 4.4, 3, 26))):
        S.cube("body", (x, y, 2), (2, 2, h), "tone", s + i, shades=(3, 4, 5), weights=(2, 2, 2), lit=False, pivot=(x + 1, y + 1, 2), turn=(24, t, 0))


def back_boiler(S, s):
    S.cube("body", (-2.5, 1, 2), (5, 7, 3), mat="copper", seed=s, shades=(1, 2, 3, 4), weights=(1, 3, 3, 1), paint=_bands)
    S.pair(BODIES, (-2.2, -2.6, 3), (1, 4, 1), mat="iron", seed=s + 1, shades=(2, 3), weights=(1, 1))


def _bands(L: Layer, box: Box):
    x0, y0, W, _ = box.band()
    for x in range(W):
        for y in (1, 5):
            L.put(x0 + x, y0 + y, "brass", 3 if x % 3 else 5)


def back_wrappings(S, s):
    for i, (x, h) in enumerate(((-2.5, 9), (1, 7))):
        S.cube("body", (x, 1, 2), (2, h, 1), mat="cream", seed=s + i, shades=(1, 2, 3), weights=(1, 2, 1), grow=(0, 0, -0.3), pivot=(x, 1, 2),
               turn=(10, 0, (x + 0.5) * 2), sway=4, paint=lambda l, b: _tuft(l, b, 0))


def back_shell(S, s): S.cube("body", (-4, 0.5, 2), (8, 10, 2), seed=s, grow=(0.4, 0.2, 0.3), **SKIN, paint=_plates)


def back_tentacles(S, s):
    first = None
    for x, t in ((-3, 16), (-1, 5), (1, -5), (2.6, -16)):
        first = S.cube("body", (x, 1, 2), (1, 10, 1), seed=s, like=first, pivot=(x, 1, 2), turn=(20, 0, t), sway=6, **({} if first else {}),
                       mat="tone", shades=(2, 3, 4), weights=(1, 4, 2))


TABLES = ("ears", "horns", "face", "tail", "back")
DRAWN: dict[str, dict[str, Callable[[Shape, int], None]]] = {
    t: {k.removeprefix(t + "_"): f for k, f in list(globals().items()) if k.startswith(t + "_")} for t in TABLES}

# who grows what (empty: anyone). Faces are listed with the painted ones (features.FACES).
SPECIES: dict[str, dict[str, tuple[str, ...]]] = {
    "ears": {
        "pointed": (), "long": ("starborn", "duskfolk", "illager", "kobold", "fellborn", "endling"),
        "cat": ("grimalkin",), "jackal": ("scentfolk", "kobold", "grimalkin"), "round": ("grimalkin", "scentfolk", "duskfolk", "aurochs", "ursan", "gnawling", "possumkin", "ringtail"),
        "floppy": ("scentfolk", "aurochs", "fenhulk", "torfolk", "capran"), "cow": ("aurochs", "torfolk"), "pig": ("piglin", "fenhulk"),
        "bat": ("fellborn", "kobold", "duskfolk", "gravewoken"), "fin": ("tidekin", "deep_one"),
        "tufted": ("aerieborn", "mosskin", "umvuthana"),
    },
    "horns": {
        "stubs": ("fellborn", "aurochs", "kobold", "drakekin", "cinderborn", "piglin"),
        "bull": ("aurochs", "fellborn", "barrowkin"), "ram": ("aurochs", "fellborn", "torfolk", "runehand", "capran"),
        "swept": ("drakekin", "fellborn", "kobold", "coilkin"), "curved": ("fellborn", "cinderborn", "gravewoken", "endling"),
        "antlers": ("mosskin", "torfolk", "duskfolk", "umvuthana"), "brow_spikes": ("drakekin", "kobold", "deep_one", "coilkin"),
        "crest": ("drakekin", "kobold", "marshling", "tidekin", "deep_one", "aerieborn", "coilkin"),
        "crystal": ("shardborn", "graven", "starborn"), "antennae": ("myrmid", "endling", "crustfolk"),
        "embers": ("cinderborn", "smokeborn"), "sprouts": ("mosskin", "umvuthana"),
    },
    "tail": {
        "cat": ("grimalkin",), "bushy": ("scentfolk", "grimalkin", "ringtail"), "lizard": ("drakekin", "kobold", "deep_one"),
        "serpent": ("coilkin", "drakekin", "gnawling", "possumkin"), "cow": ("aurochs",), "imp": ("fellborn", "kobold"), "pig": ("piglin",),
        "fish": ("tidekin", "deep_one", "mantlefolk"), "feathers": ("aerieborn", "floekin"), "scorpion": ("myrmid", "cinderborn"),
        "coil": ("coilkin",), "mantle": ("mantlefolk",),
    },
    "back": {
        "wings": ("aerieborn", "starborn"), "bat_wings": ("drakekin", "fellborn", "duskfolk"),
        "spines": ("drakekin", "kobold", "deep_one", "coilkin", "piglin"), "fin": ("tidekin", "deep_one", "marshling", "coilkin"),
        "mushrooms": ("mosskin", "marshling", "fenhulk", "barrowkin", "sporeling"), "moss": ("mosskin", "torfolk", "graven", "fenhulk", "barrowkin"),
        "crystals": ("shardborn", "graven", "cinderborn"), "boiler": ("wrought",), "wrappings": ("barrowkin", "gravewoken"),
        "shell": ("myrmid", "marshling", "tidekin", "shellback", "crustfolk"), "tentacles": ("mantlefolk", "endling"),
    },
}
