#!/usr/bin/env python3
"""Stand-in models, clips and skins for the Landfall fauna (docs/plans/mob-rosters.md, wave 1).

    python3 tools/textures/landfall_fauna.py [--check]

The seven Act 0 forms Exile Frontier's ``wilds`` package builds as ``LandfallFauna`` (tide scuttlers, ember moths,
the Knocker, the Gleaner, the Gloamhound) have no drawn models yet. This writes stand-ins by the wild fauna's rule
(``wild_fauna.py``, whose packing and painting it reuses): one box model a family, its clips (idle, walk, and each
form's tell and act, named as ``WildBeast`` plays them) and one skin a form with its ``_cracks`` and ``_glowmask``.
Every zone ``LandfallParts`` breaks has a bone of its name and a ``<zone>_stump``.

These are placeholders, not art: five family models and seven skins are owed to the PixelLab pass, held to
docs/sprite-style.md. ``--check`` writes nothing and exits 1 when a file on disk differs.
"""
from __future__ import annotations

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wild_fauna as wf  # noqa: E402

box, key, loop, once, swing = wf.box, wf.key, wf.loop, wf.once, wf.swing

MODELS = {
    # A wide, flat shore crab: claws held high ahead, eyes on stalks.
    "tide_scuttler": ([2, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 4, 0], [box("body", [-6, 2, -4], [12, 4, 8])]),
        ("eyes", "body", [0, 6, -4], [box("eyes", [-3, 6, -4], [1, 2, 1]), box("eyes", [2, 6, -4], [1, 2, 1])]),
        ("claws", "body", [0, 4, -4], [box("claws", [-9, 3, -9], [3, 3, 6]), box("claws", [6, 3, -9], [3, 3, 6])]),
        ("claws_stump", "body", [0, 4, -4], [box("stump", [-7, 3, -5], [1, 2, 2]), box("stump", [6, 3, -5], [1, 2, 2])]),
        ("legs", "body", [0, 2, 0], [box("legs", [-10, 0, -2], [4, 2, 1]), box("legs", [6, 0, -2], [4, 2, 1]),
                                     box("legs", [-10, 0, 0], [4, 2, 1]), box("legs", [6, 0, 0], [4, 2, 1]),
                                     box("legs", [-10, 0, 2], [4, 2, 1]), box("legs", [6, 0, 2], [4, 2, 1])]),
    ]),
    # A thick-bodied night moth: two broad flat wings, feathered antennae.
    "ember_moth": ([3, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 6, 0], [box("body", [-2, 4, -5], [4, 4, 10])]),
        ("head", "body", [0, 6, -5], [box("head", [-2, 5, -8], [4, 3, 3])]),
        ("antennae", "head", [0, 8, -8], [box("antennae", [-3, 8, -10], [1, 1, 3]), box("antennae", [2, 8, -10], [1, 1, 3])]),
        ("wings", "body", [0, 8, 0], [box("wings", [-14, 7, -5], [12, 1, 10]), box("wings", [2, 7, -5], [12, 1, 10])]),
        ("wings_stump", "body", [0, 8, 0], [box("stump", [-5, 7, -2], [3, 1, 4]), box("stump", [2, 7, -2], [3, 1, 4])]),
    ]),
    # A stooped cave dweller: long arms that end in knuckled hands, a lamp-eyed head carried low.
    "knocker": ([1.5, 2], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 8, 0], [box("body", [-4, 7, -2], [8, 9, 5])]),
        ("head", "body", [0, 14, -2], [box("head", [-3, 12, -7], [6, 6, 6])]),
        ("eyes", "head", [0, 15, -7], [box("eyes", [-2, 14, -8], [4, 2, 1])]),
        ("hands", "body", [0, 13, 0], [box("hands", [-7, 2, -3], [3, 12, 3]), box("hands", [4, 2, -3], [3, 12, 3])]),
        ("hands_stump", "body", [0, 13, 0], [box("stump", [-6, 11, -2], [2, 3, 2]), box("stump", [4, 11, -2], [2, 3, 2])]),
        ("legs", "body", [0, 7, 0], [box("legs", [-4, 0, -1], [3, 7, 3]), box("legs", [1, 0, -1], [3, 7, 3])]),
    ]),
    # A dun field bird, crow-built.
    "gleaner": ([1.5, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 5, 0], [box("body", [-2, 3, -3], [4, 4, 7])]),
        ("head", "body", [0, 7, -3], [box("head", [-2, 6, -6], [4, 4, 3])]),
        ("beak", "head", [0, 7, -6], [box("beak", [-1, 6, -8], [2, 2, 2])]),
        ("wings", "body", [0, 7, 0], [box("wings", [-9, 6, -2], [7, 1, 5]), box("wings", [2, 6, -2], [7, 1, 5])]),
        ("tail", "body", [0, 6, 4], [box("tail", [-2, 6, 4], [4, 1, 4])]),
        ("feet", "body", [0, 3, 0], [box("feet", [-2, 0, -1], [1, 3, 1]), box("feet", [1, 0, -1], [1, 3, 1])]),
    ]),
    # A black dog the size of a calf: deep chest, heavy head, eyes that carry their own light.
    "gloamhound": ([2.5, 2.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 14, 0], [box("body", [-5, 9, -9], [10, 10, 18])]),
        ("head", "body", [0, 17, -9], [box("head", [-4, 13, -17], [8, 8, 8])]),
        ("muzzle", "head", [0, 15, -17], [box("muzzle", [-2, 13, -21], [4, 4, 4])]),
        ("eyes", "head", [0, 18, -17], [box("eyes", [-3, 17, -18], [2, 2, 1]), box("eyes", [1, 17, -18], [2, 2, 1])]),
        ("ears", "head", [0, 21, -13], [box("ears", [-4, 21, -13], [2, 3, 2]), box("ears", [2, 21, -13], [2, 3, 2])]),
        ("leg_fl", "body", [-3, 9, -6], [box("leg", [-5, 0, -8], [3, 9, 3])]),
        ("leg_fr", "body", [3, 9, -6], [box("leg", [2, 0, -8], [3, 9, 3])]),
        ("leg_bl", "body", [-3, 9, 6], [box("leg", [-5, 0, 5], [3, 9, 3])]),
        ("leg_br", "body", [3, 9, 6], [box("leg", [2, 0, 5], [3, 9, 3])]),
        ("tail", "body", [0, 17, 9], [box("tail", [-1, 15, 9], [2, 2, 9])]),
    ]),
}

# family: its clips. Each form's tell and act are the clips its class names (wilds/*Entity.java).
CLIPS = {
    "tide_scuttler": {
        "idle": loop(2.0, {"eyes": swing("rotation", 2, 6, 2.0)}),
        "walk": loop(0.3, {"legs": swing("rotation", 1, 12, 0.3)}),
        # Shellpicker: clicks its claws twice over a stack, then lifts it overhead.
        "click": once(0.8, {"claws": {"rotation": key((0, [0, 0, 0]), (0.15, [-25, 0, 0]), (0.3, [0, 0, 0]),
                                                      (0.55, [-25, 0, 0]), (0.8, [0, 0, 0]))}}),
        "lift": once(0.5, {"claws": {"rotation": key((0, [0, 0, 0]), (0.5, [-70, 0, 0]))}}),
        # Mudback: the mound shivers, then it heaves up out of the sand.
        "shiver": once(0.6, {"body": {"rotation": key((0, [0, 0, 3]), (0.1, [0, 0, -3]), (0.2, [0, 0, 3]), (0.3, [0, 0, -3]),
                                                      (0.4, [0, 0, 3]), (0.5, [0, 0, -3]), (0.6, [0, 0, 0]))}}),
        "heave": once(0.6, {"root": {"position": key((0, [0, -6, 0]), (0.2, [0, 3, 0]), (0.6, [0, 0, 0]))},
                            "claws": {"rotation": key((0, [-60, 0, 0]), (0.6, [0, 0, 0]))}}),
    },
    "ember_moth": {
        "idle": loop(0.3, {"wings": swing("rotation", 2, 25, 0.3)}),
        "walk": loop(0.2, {"wings": swing("rotation", 2, 35, 0.2)}),
        # Cindermoth: rattles its wings against the flame, then folds over it.
        "rattle": once(3.0, {"wings": {"rotation": key(*[(t / 10, [0, 0, 40 if t % 2 else -40]) for t in range(31)])}}),
        "smother": once(0.5, {"wings": {"rotation": key((0, [0, 0, 0]), (0.5, [0, 0, -60]))}}),
        # Duskwing: hangs and shrieks, then folds its wings and drops.
        "shriek": once(1.0, {"head": {"rotation": key((0, [0, 0, 0]), (0.3, [-30, 0, 0]), (1.0, [-30, 0, 0]))},
                             "wings": {"scale": key((0, [1, 1, 1]), (1.0, [1.2, 1, 1.2]))}}),
        "dive": once(0.6, {"wings": {"scale": key((0, [1.2, 1, 1.2]), (0.15, [0.4, 1, 1]), (0.6, [1, 1, 1]))},
                           "body": {"rotation": key((0, [0, 0, 0]), (0.15, [40, 0, 0]), (0.6, [0, 0, 0]))}}),
    },
    "knocker": {
        "idle": loop(3.0, {"head": swing("rotation", 1, 10, 3.0)}),
        "walk": loop(0.6, {"legs": swing("rotation", 0, 16, 0.6), "hands": swing("rotation", 0, -10, 0.6)}),
        # Raps on the rock with a raised hand, then points at the roof as the stone lets go.
        "knock": once(0.6, {"hands": {"rotation": key((0, [0, 0, 0]), (0.2, [-110, 0, 0]), (0.3, [-80, 0, 0]),
                                                      (0.4, [-110, 0, 0]), (0.6, [0, 0, 0]))}}),
        "drop": once(0.8, {"hands": {"rotation": key((0, [-160, 0, 0]), (0.5, [-160, 0, 0]), (0.8, [0, 0, 0]))},
                           "head": {"rotation": key((0, [-35, 0, 0]), (0.8, [0, 0, 0]))}}),
    },
    "gleaner": {
        "idle": loop(0.4, {"wings": swing("rotation", 2, 20, 0.4)}),
        "walk": loop(0.25, {"wings": swing("rotation", 2, 35, 0.25)}),
        # Pecks at the crop under it; goes up all at once.
        "peck": once(0.75, {"head": {"rotation": key((0, [0, 0, 0]), (0.15, [45, 0, 0]), (0.3, [0, 0, 0]),
                                                     (0.45, [45, 0, 0]), (0.75, [0, 0, 0]))}}),
        "flush": once(0.5, {"wings": {"rotation": key((0, [0, 0, 50]), (0.125, [0, 0, -50]), (0.25, [0, 0, 50]),
                                                      (0.375, [0, 0, -50]), (0.5, [0, 0, 0]))}}),
    },
    "gloamhound": {
        "idle": loop(4.0, {"tail": swing("rotation", 1, 4, 4.0)}),
        "walk": loop(0.8, {"leg_fl": swing("rotation", 0, 22, 0.8), "leg_br": swing("rotation", 0, 22, 0.8),
                           "leg_fr": swing("rotation", 0, -22, 0.8), "leg_bl": swing("rotation", 0, -22, 0.8)}),
        # Lowers its head and growls; then the charge, head down.
        "growl": once(1.25, {"head": {"rotation": key((0, [0, 0, 0]), (0.5, [25, 0, 0]), (1.25, [25, 0, 0]))},
                             "ears": {"rotation": key((0, [0, 0, 0]), (0.5, [-30, 0, 0]), (1.25, [-30, 0, 0]))}}),
        "charge": once(0.6, {"head": {"rotation": key((0, [25, 0, 0]), (0.6, [10, 0, 0]))},
                             "body": {"rotation": key((0, [8, 0, 0]), (0.6, [0, 0, 0]))}}),
    },
}

# form: (family, ground, band, {tag: colour} field marks, {tag: colour} glow).
SKINS = {
    # Tide scuttlers: wet-sand tan with pale claws; mud-grey, its shell the colour of the flat.
    "shellpicker": ("tide_scuttler", (196, 168, 124), (160, 132, 94), {"claws": (232, 214, 186), "eyes": (36, 30, 28)}, {}),
    "mudback": ("tide_scuttler", (118, 110, 96), (90, 84, 74), {"claws": (150, 138, 118), "eyes": (30, 28, 26),
                                                               "legs": (96, 88, 76)}, {}),
    # Ember moths: soot-grey, singed at the wing; pale underneath with a dark head.
    "cindermoth": ("ember_moth", (92, 88, 86), (64, 60, 60), {"wings": (120, 112, 106), "antennae": (176, 96, 48)}, {}),
    "duskwing": ("ember_moth", (70, 66, 74), (48, 44, 54), {"wings": (196, 190, 184), "head": (36, 32, 40),
                                                             "antennae": (36, 32, 40)}, {}),
    # Knocker: stone-grey, knuckles rubbed pale, lamp eyes.
    "knocker": ("knocker", (112, 110, 108), (84, 82, 82), {"hands": (150, 146, 140), "eyes": (232, 196, 96)},
                {"eyes": (240, 204, 104)}),
    # Gleaner: stubble-dun with a dark cap and beak.
    "gleaner": ("gleaner", (148, 124, 84), (112, 92, 62), {"head": (60, 50, 40), "beak": (40, 36, 32), "feet": (60, 50, 40)}, {}),
    # Gloamhound: black, with eyes like coals.
    "gloamhound": ("gloamhound", (26, 24, 28), (16, 14, 18), {"muzzle": (38, 34, 38), "eyes": (228, 92, 40)},
                   {"eyes": (244, 110, 48)}),
}


def main() -> int:
    # wild_fauna's packing, painting and writing, over these tables.
    wf.MODELS, wf.CLIPS, wf.SKINS = MODELS, CLIPS, SKINS
    return wf.main()


if __name__ == "__main__":
    sys.exit(main())
