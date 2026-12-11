"""The working blocks' small faces, drawn by hand (#1838): too few texels for a draft to survive the fit.

A stamp's letters are a ramp and a shade: upper case is the lighter half of its ramp, lower case the darker, and a
second table says which. Each stamp sits at its texture's top left (works_faces.py writes them with the fitted ones).
"""
from __future__ import annotations

# letter -> (ramp, shade)
KEY: dict[str, tuple[str, int]] = {
    ".": ("blackened_iron", 0), ",": ("blackened_iron", 2), "k": ("blackened_iron", 3), "K": ("blackened_iron", 5),
    "b": ("brass", 2), "B": ("brass", 4), "Y": ("brass", 6),
    "l": ("linen", 3), "L": ("linen", 5), "m": ("linen", 2),
    "w": ("wood", 1), "W": ("wood", 2), "o": ("wood", 3), "O": ("wood", 5), "j": ("wood", 0),
    "i": ("cast_iron", 1), "I": ("cast_iron", 3), "H": ("cast_iron", 5),
    "c": ("copper", 2), "C": ("copper", 4), "D": ("copper", 5),
    "h": ("leather", 1), "q": ("leather", 2), "Q": ("leather", 4),
    "r": ("rope", 3), "R": ("rope", 5),
    "1": ("fur_tint", 0), "3": ("fur_tint", 2), "5": ("fur_tint", 4), "6": ("fur_tint", 5),
    "p": ("parchment", 3), "P": ("parchment", 5), "n": ("parchment", 1),
}

STAMPS: dict[str, list[str]] = {
    # a dial: brass ring, cream face, ticks; the needle is a moving part
    "gauge": [
        ".YBBb.",
        "YLkLlb",
        "BkLLkb",
        "BLLLLb",
        "BlLLlb",
        ".bbbb.",
    ],
    "drawer": [
        "OOOOOOOOOw",
        "OooWooWoow",
        "OoYBBBBbow",
        "OoBWWWWbow",
        "wwwwwwwwwj",
    ],
    "fuses": [
        "kkkkkkk",
        "kC.C.Ck",
        "kL.L.Lk",
        "kL.L.Lk",
        "kl.l.lk",
        "kl.l.lk",
        "kc.c.ck",
        "kkkkkkk",
    ],
    "grille": [
        "HIIIIIIIIi",
        "I........i",
        "HIIIIIIIIi",
        "I........i",
    ],
    # grey: the renderer tints it from cold copper through red heat to white
    "coil": [
        "66666663",
        "61111113",
        "61666613",
        "61611313",
        "61616313",
        "61633313",
        "61111113",
        "63333333",
    ],
    # points down for in; the board turns over for out
    "arrow": [
        "OOOOOOOw",
        "OooLloww",
        "OooLlooj",
        "OLoLlLoj",
        "OlLLlLlj",
        "OolLlloj",
        "OoolloWj",
        "wjjjjjjj",
    ],
    "keys": [
        "OkooKo",
        "WBwwBw",
        "BoBBoB",
        "oBooBo",
        "WBwwBw",
        "oBBoBB",
        "wBbwBb",
    ],
    "quiver": [
        "HIII",
        "iiii",
        "QqRq",
        "qqrh",
        "QqRh",
        "qqrh",
        "QqRh",
        "qhrh",
        "hhhh",
    ],
    "cells": [
        "OOOOOOOOOOOO",
        "OjjwOjjwOjjw",
        "OOOOOOOOOOOO",
        "OjjwOjjwOjjw",
        "OjwwOjwwOjww",
        "OOOOOOOOOOOO",
        "OjjwOjjwOjjw",
        "OOOOOOOOOOOW",
    ],
    # the tables' shelf step (#2848): three planed boards running side to side, lit along their front edges, a dark
    # gap between, a pot's ring worn into the middle one; the step's top shows rows 8-13
    "shelf": [
        "OOOOOOOOOOOOOOOO",
        "ooooWooooooooWoo",
        "oooooooWoooooooo",
        "wwwwwwwwwwwwwwww",
        "jjjjjjjjjjjjjjjj",
        "OOOOOOOOOOOOOOOO",
        "ooWoooooooWooooo",
        "oooooWwWoooooooo",
        "ooooWooOWooooWoo",
        "wwwwwWwWwwwwwwww",
        "jjjjjjjjjjjjjjjj",
        "OOOOOOOOOOOOOOOO",
        "oooooooWoooooooo",
        "ooWooooooooooWoo",
        "wwwwwwwwwwwwwwww",
        "jjjjjjjjjjjjjjjj",
    ],
    "tag": [
        "nPn",
        "PkP",
        "PPp",
        "Pkp",
        "ppn",
    ],
}
