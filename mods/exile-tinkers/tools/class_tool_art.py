"""Greyscale part templates for the class tool types (#542): sling, quarterstaff, mace, throwing knife, chakram, whip,
Brass horn and Lute. Drawn by the same rules and in the same (a, p) frame as part_art.py (a along the tool's diagonal
toward the tip, p across it, negative toward the lit top-left), as our own designs:
- Sling: a braided cord with a finger loop at the hand end and a leather pouch at the far end.
- Quarterstaff: a long haft shod with a metal ferrule at each end (top and bottom, each its own binding).
- Mace: a flanged head (six ribs and a crown knob) on a short haft.
- Throwing knife: a narrow leaf blade with no guard and a wrapped grip ending in a ring pommel.
- Chakram: a sharpened ring, its two halves (each a blade) joined by a wrapped grip on the hand side.
- Whip: a stiff handle, a knot binding and a lash that snakes out to a fine tip.
- Brass horn: a curving tube from a mouthpiece (the reed) to a flared bell.
- Lute: a pear-shaped body with a rose hole and a neck to the pegbox; the strings run over both.

The sprites in the game come from ChatGPT drafts (tools/textures/tinkers_tool_drafts.py, #1794); these shapes are the
frame the drafts and the modifier overlays keep to. part_art.py draws these small only (16 px): the class tools' models are not large.
"""
from __future__ import annotations

import math

import numpy as np

Shape = "Callable[[float, float], bool]"


def _ring(a: float, p: float, r0: float, r1: float, ca: float = 0.0) -> bool:
    d = math.hypot(a - ca, p) / math.sqrt(2)
    return r0 <= d <= r1


# ---- Sling ----------------------------------------------------------------------------------------------------------
def sling_cord(a, p):
    line = -12.0 <= a <= 6.5 and abs(p) <= 0.5
    loop = _ring(a, p, 0.9, 1.7, -12.5)
    return line or loop


def sling_pouch(a, p):
    return ((a - 9.5) / 4.5) ** 2 + (p / 3.2) ** 2 <= 1.0


# ---- Quarterstaff -----------------------------------------------------------------------------------------------------
def staff_haft(a, p):
    return -14.0 <= a <= 14.0 and abs(p) <= 1.0


def staff_top(a, p):
    return 11.0 <= a <= 15.5 and abs(p) <= 2.0


def staff_bottom(a, p):
    return -15.5 <= a <= -11.0 and abs(p) <= 2.0


# ---- Mace -------------------------------------------------------------------------------------------------------------
def mace_handle(a, p):
    return -15.5 <= a <= 5.0 and abs(p) <= 1.0


def mace_head(a, p):
    core = 4.0 <= a <= 11.5 and abs(p) <= 2.2
    flange = 5.0 <= a <= 11.0 and abs(p) <= 4.2 and int(math.floor(a / 2)) % 2 == 1
    knob = 11.5 <= a <= 14.0 and abs(p) <= 1.0
    return core or flange or knob


# ---- Throwing knife ---------------------------------------------------------------------------------------------------
def knife_blade(a, p):
    if not 1.0 <= a <= 13.0:
        return False
    t = (a - 1.0) / 12.0
    return abs(p) <= 2.0 * math.sin(math.pi * t ** 0.6) + 0.5


def knife_grip(a, p):
    grip = -8.5 <= a <= 1.0 and abs(p) <= 1.0
    pommel = _ring(a, p, 0.9, 2.0, -10.5)
    return grip or pommel


# ---- Chakram ----------------------------------------------------------------------------------------------------------
def _chakram_ring(a, p):
    return _ring(a, p, 4.2, 6.6, 1.0)


def _chakram_grip_zone(a, p):
    return a < -4.0 and abs(p) <= 4.5


def chakram_front(a, p):
    return _chakram_ring(a, p) and p < 0 and not _chakram_grip_zone(a, p)


def chakram_back(a, p):
    return _chakram_ring(a, p) and p >= 0 and not _chakram_grip_zone(a, p)


def chakram_grip(a, p):
    return _chakram_ring(a, p) and _chakram_grip_zone(a, p)


# ---- Whip -------------------------------------------------------------------------------------------------------------
def whip_handle(a, p):
    return -15.5 <= a <= -6.0 and abs(p) <= 1.0


def whip_binding(a, p):
    return -6.5 <= a <= -4.5 and abs(p) <= 2.0


def whip_lash(a, p):
    if not -5.0 <= a <= 15.0:
        return False
    t = (a + 5.0) / 20.0
    centre = 3.0 * math.sin(t * 1.6 * math.pi)
    return abs(p - centre) <= 1.0 - 0.5 * t


# ---- Brass horn -------------------------------------------------------------------------------------------------------
def _horn_centre(a):
    return -2.2 * math.sin(math.pi * (a + 12.0) / 20.0)


def horn_reed(a, p):
    tube = -12.0 <= a <= 6.0 and abs(p - _horn_centre(a)) <= 1.0
    mouth = -15.0 <= a <= -12.0 and abs(p - _horn_centre(-12.0)) <= 1.5
    return tube or mouth


def horn_bell(a, p):
    if not 5.0 <= a <= 15.0:
        return False
    return abs(p - _horn_centre(min(a, 6.0))) <= 1.2 + (a - 5.0) * 0.45


# ---- Lute -------------------------------------------------------------------------------------------------------------
def lute_body(a, p):
    belly = ((a + 5.5) / 8.0) ** 2 + (p / 5.6) ** 2 <= 1.0
    neck = 0.0 <= a <= 11.5 and abs(p) <= 1.0
    pegbox = 11.0 <= a <= 15.0 and -2.0 <= p <= 1.0
    return belly or neck or pegbox


def lute_strings(a, p):
    return -11.0 <= a <= 11.5 and abs(p) <= 0.4


PARTS = {
    "sling": {"cord": sling_cord, "pouch": sling_pouch},
    "quarterstaff": {"top": staff_top, "bottom": staff_bottom, "haft": staff_haft},
    "mace": {"head": mace_head, "handle": mace_handle},
    "throwing_knife": {"blade": knife_blade, "grip": knife_grip},
    "chakram": {"front": chakram_front, "back": chakram_back, "grip": chakram_grip},
    "whip": {"lash": whip_lash, "handle": whip_handle, "binding": whip_binding},
    "brass_horn": {"bell": horn_bell, "reed": horn_reed},
    "lute": {"body": lute_body, "strings": lute_strings},
}

# Surface detail per part name: (a, p, shade inside) -> shade.
DETAIL = {
    "cord": lambda a, p, s: s - 1 if int(np.floor(a)) % 2 else s,                    # the braid
    "pouch": lambda a, p, s: s - 1 if abs(p) < 0.5 else s,                           # the fold
    "haft": lambda a, p, s: s - 1 if int(np.floor(a / 4)) % 2 else s,                # grain runs
    "grip": lambda a, p, s: s - 2 if int(np.floor(a * 1.5)) % 2 else s,              # wraps
    "front": lambda a, p, s: 6 if math.hypot(a - 1.0, p) / math.sqrt(2) > 6.0 else s,  # the honed edge
    "back": lambda a, p, s: 6 if math.hypot(a - 1.0, p) / math.sqrt(2) > 6.0 else s,
    "bell": lambda a, p, s: s - 2 if a > 13.5 else s,                                # the bell's dark mouth
    "body": lambda a, p, s: 1 if math.hypot(a + 4.0, p) <= 2.2 else (s - 1 if a < -10 else s),  # the rose
}

# Part sprite -> the stat type of the Tinkers part it draws (gen_part_sprites recolours by it).
STATS = {
    "sling/cord": "bowstring", "sling/pouch": "grip",
    "quarterstaff/top": "binding", "quarterstaff/bottom": "binding", "quarterstaff/haft": "handle",
    "mace/head": "head", "mace/handle": "handle",
    "throwing_knife/blade": "head", "throwing_knife/grip": "grip",
    "chakram/front": "head", "chakram/back": "head", "chakram/grip": "grip",
    "whip/lash": "bowstring", "whip/handle": "handle", "whip/binding": "binding",
    "brass_horn/bell": "binding", "brass_horn/reed": "binding",
    "lute/body": "head", "lute/strings": "bowstring",
}
