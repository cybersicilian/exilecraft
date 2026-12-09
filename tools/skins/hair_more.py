"""The second set of hairstyles (Ian, 2026-12-04: "I want more hairstyles"). Read as hair_art.py's own: the same rows
(front, sides, back), the same keys, and boxes drawn with its helpers. They come after the first styles, so those keep
their seeds and look as they did.
"""
from __future__ import annotations

import hair_art as H

SHORT = {"short": True, "over": None}

MORE = {
    "pixie": {"front": [3, 2, 2, 2, 1, 2, 2, 3], "side": [2, 2, 3, 3, 3, 3, 3, 3], "back": [4] * 8, "over": 1, "ragged": True,
              "thin_brows": True},
    "crew_cut": {"front": [1] * 8, "side": [1, 1, 2, 2, 2, 2, 3, 3], "back": [3] * 8, **SHORT},
    "flat_top": {"front": [1] * 8, "side": [1, 1, 2, 2, 2, 2, 3, 3], "back": [3] * 8, **SHORT},
    "quiff": {"front": [2, 1, 1, 1, 1, 1, 1, 2], "side": [2, 2, 3, 3, 4, 4, 4, 4], "back": [4] * 8, "over": None, "combed": True},
    "faux_hawk": {"front": [1, 1, 1, 2, 2, 1, 1, 1], "side": [1] * 8, "back": [2, 2, 3, 5, 5, 3, 2, 2], "shaved": True,
                  "over": None},
    "liberty_spikes": {"front": [1, 1, 2, 2, 2, 2, 1, 1], "side": [1] * 8, "back": [2, 2, 3, 4, 4, 3, 2, 2], "shaved": True,
                       "over": None},
    "comb_over": {"front": [0, 0, 1, 1, 1, 1, 1, 1], "side": [1, 1, 2, 3, 4, 5, 5, 5], "back": [5] * 8, "combed": True,
                  "over": 1, "part": 2},
    "high_ponytail": {"front": [3, 2, 1, 1, 1, 1, 2, 3], "side": [2, 2, 2, 3, 3, 3, 4, 4], "back": [4] * 8, "thin_brows": True,
                      "combed": True},
    "side_ponytail": {"front": [3, 2, 1, 1, 1, 1, 2, 3], "side": [2, 2, 3, 3, 4, 4, 5, 5], "back": [5] * 8, "thin_brows": True,
                      "part": 2},
    "space_buns": {"front": [3, 2, 1, 1, 1, 1, 2, 3], "side": [2, 2, 3, 3, 4, 4, 5, 5], "back": [5] * 8, "thin_brows": True,
                   "part": 4},
    "chignon": {"front": [3, 2, 1, 1, 1, 1, 2, 3], "side": [2, 2, 3, 3, 4, 5, 6, 6], "back": [6] * 8, "thin_brows": True,
                "combed": True},
    "beehive": {"front": [3, 2, 2, 1, 1, 2, 2, 3], "side": [3, 3, 3, 4, 4, 5, 5, 5], "back": [6] * 8, "thin_brows": True,
                "over": 1},
    "bantu_knots": {"front": [2, 1, 1, 1, 1, 1, 1, 2], "side": [2] * 8, "back": [3] * 8, "rows": True, "over": None},
    "box_braids": {"front": [4, 2, 2, 2, 2, 2, 2, 4], "side": [7] * 8, "back": [8] * 8, "rows": True, "over": 0},
    "side_braid": {"front": [4, 3, 2, 1, 1, 2, 3, 4], "side": [5, 5, 6, 6, 6, 6, 6, 6], "back": [6] * 8, "thin_brows": True,
                   "part": 3},
    "warrior_braid": {"front": [2, 1, 1, 1, 1, 1, 1, 2], "side": [1] * 8, "back": [2, 2, 3, 5, 5, 3, 2, 2], "shaved": True,
                      "over": None},
    "wolf_cut": {"front": [4, 3, 3, 2, 2, 3, 3, 4], "side": [6, 6, 7, 7, 8, 8, 8, 8], "back": [8] * 8, "fall": (4, 8),
                 "over": 1, "ragged": True},
    "ringlets": {"front": [6, 3, 2, 1, 1, 2, 3, 6], "side": [8] * 8, "back": [8] * 8, "fall": (8, 8), "curls": True,
                 "over": 0, "thin_brows": True},
    "blunt_bangs": {"front": [3] * 8, "side": [5, 5, 5, 5, 8, 8, 8, 8], "back": [8] * 8, "fall": (9, 8), "over": 0,
                    "thin_brows": True},
    "shoulder_length": {"front": [6, 3, 2, 1, 1, 2, 3, 6], "side": [7] * 8, "back": [8] * 8, "fall": (3, 8), "over": 0},
}

HEADS = ("head", "head")


def _tuft(l, b):
    H._tuft(l, b, 1)


def _knot(S, at, size, seed, **kw):
    return S.cube("head", at, size, "hair", seed, shades=(2, 3, 4), weights=(1, 2, 2), paint=H._coil, **kw)


def flat_top(box, S, s):
    box((-4.2, -10.2, -4.2), (8, 2, 8), 3, grow=(0.2, 0, 0.2))


def quiff(box, S, s):
    box((-3, -10.4, -5.2), (6, 2, 4), 3, _tuft, pivot=(0, -8, -3), turn=(-14, 0, 0))
    box((-3.5, -9, -1.5), (7, 1, 5), 4)


def faux_hawk(box, S, s):
    box((-1.5, -10, -4.4), (3, 2, 8), 3, H._spikes)


def liberty_spikes(box, S, s):
    for i, (z, tilt) in enumerate(((-4, -24), (-1.5, -8), (1, 8), (3.4, 24))):
        box((-1, -13, z), (2, 5, 2), 3 + i, H._spikes, pivot=(0, -8, z + 1), turn=(tilt, 0, 0))


def high_ponytail(box, S, s):
    H._tie(S, (-1, -9.4, 1.5), (2, 2, 2))
    box((-1.5, -9.8, 3.2), (3, 3, 2), 3, pivot=(0, -9, 3), turn=(20, 0, 0))
    box((-1, -7.5, 4.4), (2, 10, 2), 4, _tuft, pivot=(0, -7.5, 4.4), turn=(12, 0, 0), sway=5)


def side_ponytail(box, S, s):
    H._tie(S, (-5.2, -4.5, 1), (2, 2, 2))
    box((-6, -3.5, 0.6), (2, 9, 2), 3, _tuft, pivot=(-5, -3.5, 1.6), turn=(0, 0, 10), sway=4)


def space_buns(box, S, s):
    S.pair(HEADS, (-4.6, -10.4, -1), (3, 3, 3), mat="hair", seed=s + 3, shades=(2, 3, 4), weights=(1, 2, 2), paint=H._coil)


def chignon(box, S, s):
    _knot(S, (-2, -3.6, 4.1), (4, 3, 2), s + 3)


def beehive(box, S, s):
    box((-3.5, -12.6, -2.6), (7, 5, 7), 3, grow=(0.3, 0, 0.3), lit=False)


def bantu_knots(box, S, s):
    for i, (x, z) in enumerate(((-3.5, -3), (1.5, -3), (-1, -0.5), (-3.5, 2), (1.5, 2))):
        _knot(S, (x, -10, z), (2, 2, 2), s + 3 + i)


def box_braids(box, S, s):
    first = None
    for x in (-4.2, -2.8, -1.4, 0, 1.4, 2.8):
        first = S.cube("head", (x, -1, 3.4), (1, 11, 1), "hair", s + 3, like=first, pivot=(x + 0.5, -1, 4), turn=(6, 0, x),
                       sway=2, paint=H._plait if first is None else None, grow=(0.1, 0, 0.1))
    S.pair(HEADS, (-4.9, -1, -2.6), (1, 9, 1), mat="hair", seed=s + 4, paint=H._plait, grow=(0.1, 0, 0.1))
    S.pair(HEADS, (-4.9, -1, 0.6), (1, 10, 1), mat="hair", seed=s + 5, paint=H._plait, grow=(0.1, 0, 0.1))


def side_braid(box, S, s):
    hang = {"pivot": (-3.8, -2, -2.4), "turn": (0, 0, 6), "sway": 1.5}
    box((-4.8, -2, -3.4), (2, 10, 2), 3, H._plait, **hang)
    H._tie(S, (-4.8, 7.6, -3.4), (2, 1, 2), **hang)


def warrior_braid(box, S, s):
    hang = {"pivot": (0, -7, 4.6), "turn": (6, 0, 0), "sway": 3}
    box((-1, -8.9, -3.5), (2, 1, 8), 3, H._plait)
    box((-1, -7, 4.1), (2, 10, 2), 4, H._plait, **hang)
    H._tie(S, (-1, 2.6, 4.1), (2, 1, 2), **hang)


MORE_BOXES = {f.__name__: f for f in (flat_top, quiff, faux_hawk, liberty_spikes, high_ponytail, side_ponytail, space_buns,
                                      chignon, beehive, bantu_knots, box_braids, side_braid, warrior_braid)}
