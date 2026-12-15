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
    # Wave 2 (Acts 1 and 2). A squat mire toad, all mouth: the tongue shows at the lip, the belly hangs.
    "mirejaw": ([2, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 4, 0], [box("body", [-5, 2, -4], [10, 6, 10])]),
        ("belly", "body", [0, 2, 1], [box("belly", [-4, 1, -2], [8, 1, 7])]),
        ("head", "body", [0, 6, -4], [box("head", [-5, 4, -9], [10, 4, 5])]),
        ("eyes", "head", [0, 8, -6], [box("eyes", [-5, 8, -7], [2, 2, 2]), box("eyes", [3, 8, -7], [2, 2, 2])]),
        ("jaw", "head", [0, 4, -4], [box("jaw", [-5, 2, -9], [10, 2, 5])]),
        ("tongue", "head", [0, 4, -9], [box("tongue", [-1, 3, -13], [2, 1, 4])]),
        ("tongue_stump", "head", [0, 4, -9], [box("stump", [-1, 3, -10], [2, 1, 1])]),
        ("legs", "body", [0, 2, 3], [box("legs", [-8, 0, 2], [3, 3, 5]), box("legs", [5, 0, 2], [3, 3, 5])]),
    ]),
    # A river horse the colour of reed and water: long neck, a mane of wet weed.
    "reedmare": ([2.5, 3], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 16, 0], [box("body", [-5, 11, -9], [10, 10, 18])]),
        ("neck", "body", [0, 19, -8], [box("neck", [-2, 17, -12], [4, 10, 5])]),
        ("head", "neck", [0, 26, -11], [box("head", [-3, 24, -19], [6, 5, 8])]),
        ("mane", "neck", [0, 24, -8], [box("mane", [-1, 17, -7], [2, 11, 2])]),
        ("mane_stump", "neck", [0, 24, -8], [box("stump", [-1, 17, -7], [2, 2, 2])]),
        ("leg_fl", "body", [-3, 11, -6], [box("leg", [-5, 0, -8], [3, 11, 3])]),
        ("leg_fr", "body", [3, 11, -6], [box("leg", [2, 0, -8], [3, 11, 3])]),
        ("leg_bl", "body", [-3, 11, 6], [box("leg", [-5, 0, 6], [3, 11, 3])]),
        ("leg_br", "body", [3, 11, 6], [box("leg", [2, 0, 6], [3, 11, 3])]),
        ("tail", "body", [0, 20, 9], [box("tail", [-1, 10, 9], [2, 10, 2])]),
    ]),
    # A seed head the size of a fist that hops: a cube with a hook on every free face.
    "hookburr": ([1, 1], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 4, 0], [box("body", [-3, 1, -3], [6, 6, 6])]),
        ("hooks", "body", [0, 4, 0], [box("hooks", [-5, 3, -1], [2, 2, 2]), box("hooks", [3, 3, -1], [2, 2, 2]),
                                      box("hooks", [-1, 3, 3], [2, 2, 2]), box("hooks", [-1, 7, -1], [2, 2, 2])]),
        ("eyes", "body", [0, 4, -3], [box("eyes", [-2, 4, -4], [1, 1, 1]), box("eyes", [1, 4, -4], [1, 1, 1])]),
    ]),
    # A mound-dweller: a tall dead man with a band on its brow, arms hanging.
    "wight": ([1.5, 2.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 12, 0], [box("body", [-4, 12, -2], [8, 11, 4])]),
        ("head", "body", [0, 23, 0], [box("head", [-4, 23, -4], [8, 8, 8])]),
        ("eyes", "head", [0, 27, -4], [box("eyes", [-3, 26, -5], [2, 1, 1]), box("eyes", [1, 26, -5], [2, 1, 1])]),
        ("crown", "head", [0, 31, 0], [box("crown", [-4, 31, -4], [8, 2, 8])]),
        ("arms", "body", [0, 22, 0], [box("arms", [-7, 13, -2], [3, 10, 4]), box("arms", [4, 13, -2], [3, 10, 4])]),
        ("legs", "body", [0, 12, 0], [box("legs", [-4, 0, -2], [4, 12, 4]), box("legs", [0, 0, -2], [4, 12, 4])]),
    ]),
    # A cave bat with a mouth too big for it.
    "flitterfang": ([1.5, 1], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 4, 0], [box("body", [-2, 2, -2], [4, 5, 4])]),
        ("head", "body", [0, 7, 0], [box("head", [-2, 7, -2], [4, 3, 4])]),
        ("ears", "head", [0, 10, 0], [box("ears", [-2, 10, -1], [1, 2, 1]), box("ears", [1, 10, -1], [1, 2, 1])]),
        ("fangs", "head", [0, 7, -2], [box("fangs", [-1, 6, -3], [2, 1, 1])]),
        ("wings", "body", [0, 6, 0], [box("wings", [-9, 3, 0], [7, 4, 1]), box("wings", [2, 3, 0], [7, 4, 1])]),
    ]),
    # A Dissonance stag: thin legs, flat plate antlers that ring.
    "dronehorn": ([2.5, 3], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 15, 0], [box("body", [-4, 12, -8], [8, 8, 16])]),
        ("head", "body", [0, 20, -8], [box("head", [-3, 18, -14], [6, 6, 7])]),
        ("antlers", "head", [0, 24, -10], [box("antlers", [-8, 24, -11], [5, 6, 1]), box("antlers", [3, 24, -11], [5, 6, 1])]),
        ("antlers_stump", "head", [0, 24, -10], [box("stump", [-3, 24, -11], [1, 2, 1]), box("stump", [2, 24, -11], [1, 2, 1])]),
        ("leg_fl", "body", [-3, 12, -6], [box("leg", [-4, 0, -7], [2, 12, 2])]),
        ("leg_fr", "body", [3, 12, -6], [box("leg", [2, 0, -7], [2, 12, 2])]),
        ("leg_bl", "body", [-3, 12, 6], [box("leg", [-4, 0, 5], [2, 12, 2])]),
        ("leg_br", "body", [3, 12, 6], [box("leg", [2, 0, 5], [2, 12, 2])]),
        ("tail", "body", [0, 19, 8], [box("tail", [-1, 17, 8], [2, 3, 2])]),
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
    "mirejaw": {
        "idle": loop(2.0, {"belly": {"scale": key((0, [1, 1, 1]), (1.0, [1.1, 1.3, 1.1]), (2.0, [1, 1, 1]))}}),
        "walk": loop(0.5, {"legs": swing("rotation", 0, 25, 0.5)}),
        # Tadshoal: snaps. Gulpjaw: gapes, then the tongue goes out. Sump Matron: gapes, then gulps.
        "snap": once(0.3, {"jaw": {"rotation": key((0, [0, 0, 0]), (0.15, [25, 0, 0]), (0.3, [0, 0, 0]))}}),
        "gape": once(0.75, {"jaw": {"rotation": key((0, [0, 0, 0]), (0.25, [35, 0, 0]), (0.75, [35, 0, 0]))}}),
        "lash": once(0.4, {"tongue": {"scale": key((0, [1, 1, 1]), (0.1, [1, 1, 8]), (0.4, [1, 1, 1]))},
                           "jaw": {"rotation": key((0, [35, 0, 0]), (0.4, [0, 0, 0]))}}),
        "gulp": once(0.5, {"jaw": {"rotation": key((0, [35, 0, 0]), (0.2, [0, 0, 0]))},
                           "belly": {"scale": key((0, [1, 1, 1]), (0.5, [1.2, 3, 1.2]))}}),
    },
    "reedmare": {
        "idle": loop(4.0, {"tail": swing("rotation", 2, 8, 4.0)}),
        "walk": loop(0.8, {"leg_fl": swing("rotation", 0, 24, 0.8), "leg_br": swing("rotation", 0, 24, 0.8),
                           "leg_fr": swing("rotation", 0, -24, 0.8), "leg_bl": swing("rotation", 0, -24, 0.8)}),
        # Dips its head to be touched; then the neck goes back and it bolts.
        "bow": once(1.0, {"neck": {"rotation": key((0, [0, 0, 0]), (0.5, [30, 0, 0]), (1.0, [0, 0, 0]))}}),
        "bolt": once(0.5, {"neck": {"rotation": key((0, [0, 0, 0]), (0.2, [-25, 0, 0]), (0.5, [0, 0, 0]))}}),
    },
    "hookburr": {
        "idle": loop(1.5, {"hooks": swing("rotation", 1, 6, 1.5)}),
        "walk": loop(0.4, {"body": {"position": key((0, [0, 0, 0]), (0.2, [0, 3, 0]), (0.4, [0, 0, 0]))}}),
        # Bristles, then latches.
        "bristle": once(0.4, {"hooks": {"scale": key((0, [1, 1, 1]), (0.2, [1.4, 1.4, 1.4]), (0.4, [1, 1, 1]))}}),
        "latch": once(0.3, {"body": {"rotation": key((0, [0, 0, 0]), (0.15, [0, 90, 0]), (0.3, [0, 180, 0]))}}),
    },
    "wight": {
        "idle": loop(4.0, {"head": swing("rotation", 1, 6, 4.0)}),
        "walk": loop(1.0, {"legs": swing("rotation", 0, 14, 1.0), "arms": swing("rotation", 0, -8, 1.0)}),
        # Barrow Thrall: falls flat, gets up once. Cairn Warden: lifts its head from its knees.
        "fall": once(0.5, {"root": {"rotation": key((0, [0, 0, 0]), (0.5, [-90, 0, 0]))}}),
        "rise": once(1.0, {"root": {"rotation": key((0, [-90, 0, 0]), (1.0, [0, 0, 0]))}}),
        "wake": once(1.0, {"head": {"rotation": key((0, [40, 0, 0]), (1.0, [0, 0, 0]))},
                           "root": {"position": key((0, [0, -8, 0]), (1.0, [0, 0, 0]))}}),
    },
    "flitterfang": {
        "idle": loop(0.3, {"wings": swing("rotation", 1, 30, 0.3)}),
        "walk": loop(0.2, {"wings": swing("rotation", 1, 45, 0.2)}),
        # Lets go of the roof, wings out; bites.
        "drop": once(0.4, {"wings": {"scale": key((0, [0.3, 1, 1]), (0.4, [1, 1, 1]))}}),
        "bite": once(0.3, {"head": {"rotation": key((0, [0, 0, 0]), (0.15, [30, 0, 0]), (0.3, [0, 0, 0]))}}),
    },
    "dronehorn": {
        "idle": loop(4.0, {"tail": swing("rotation", 1, 10, 4.0)}),
        "walk": loop(0.8, {"leg_fl": swing("rotation", 0, 22, 0.8), "leg_br": swing("rotation", 0, 22, 0.8),
                           "leg_fr": swing("rotation", 0, -22, 0.8), "leg_bl": swing("rotation", 0, -22, 0.8)}),
        # Lowers its head and the antlers shake faster and faster; then they ring.
        "hum": once(3.0, {"head": {"rotation": key((0, [0, 0, 0]), (0.5, [20, 0, 0]), (3.0, [20, 0, 0]))},
                          "antlers": {"rotation": key(*[(t / 10, [0, 0, 3 if t % 2 else -3]) for t in range(31)])}}),
        "ring": once(0.5, {"antlers": {"scale": key((0, [1, 1, 1]), (0.1, [1.3, 1.3, 1]), (0.5, [1, 1, 1]))},
                           "head": {"rotation": key((0, [20, 0, 0]), (0.5, [0, 0, 0]))}}),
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
    # Wave 2. Pitfiller: the Knocker grown, gravel-dark, its hands caked.
    "pitfiller": ("knocker", (88, 84, 82), (64, 62, 62), {"hands": (132, 124, 116), "eyes": (232, 150, 80)},
                  {"eyes": (240, 160, 88)}),
    # Gallows Bird: black with a bare red head. Strix: owl-grey, a pale face, yellow beak.
    "gallows_bird": ("gleaner", (34, 32, 36), (22, 20, 24), {"head": (150, 52, 44), "beak": (200, 190, 170), "feet": (60, 56, 52)}, {}),
    "strix": ("gleaner", (104, 98, 104), (74, 70, 78), {"head": (206, 200, 190), "beak": (214, 170, 60), "feet": (60, 56, 52)}, {}),
    # Mirejaws: pond-green fry; mud-olive with a pink tongue; the Matron dark, her belly pale.
    "tadshoal": ("mirejaw", (86, 110, 70), (62, 84, 52), {"eyes": (20, 24, 18), "tongue": (86, 110, 70)}, {}),
    "gulpjaw": ("mirejaw", (98, 104, 62), (72, 78, 46), {"tongue": (212, 118, 132), "eyes": (224, 196, 80), "belly": (160, 160, 110)}, {}),
    "sump_matron": ("mirejaw", (62, 70, 52), (44, 50, 38), {"tongue": (180, 96, 110), "eyes": (224, 196, 80), "belly": (190, 184, 150)}, {}),
    # Reedmare: water-grey with a weed-green mane and tail.
    "reedmare": ("reedmare", (126, 134, 128), (96, 104, 100), {"mane": (60, 96, 58), "tail": (60, 96, 58)}, {}),
    # Hookburr: straw-brown, hooks darker.
    "hookburr": ("hookburr", (150, 118, 66), (116, 90, 50), {"hooks": (84, 62, 36), "eyes": (24, 20, 16)}, {}),
    # Cairn wights: grave-grey, an iron band; the Warden paler, a gold band, cold eyes.
    "barrow_thrall": ("wight", (118, 124, 116), (90, 96, 90), {"crown": (84, 84, 88), "eyes": (20, 22, 22)}, {}),
    "cairn_warden": ("wight", (150, 156, 150), (116, 122, 118), {"crown": (212, 176, 72), "eyes": (140, 220, 232)},
                     {"eyes": (150, 230, 240)}),
    # Flitterfang: cave-brown, white fangs.
    "flitterfang": ("flitterfang", (74, 60, 52), (54, 44, 38), {"fangs": (236, 232, 220), "wings": (58, 46, 42)}, {}),
    # Dronehorn: slate hide, antlers the violet of shardglass.
    "dronehorn": ("dronehorn", (84, 82, 100), (62, 60, 76), {"antlers": (170, 120, 214)}, {"antlers": (184, 132, 228)}),
}


def _specs() -> None:
    """Waves 3 and 4 (Acts 3 to 5): one module a family in fauna_specs/, each defining MODELS, CLIPS and SKINS in the
    formats above (and the data tables tools/progression reads nothing of; they are kept there for the record)."""
    folder = os.path.join(os.path.dirname(os.path.abspath(__file__)), "fauna_specs")
    for name in sorted(os.listdir(folder)) if os.path.isdir(folder) else []:
        if not name.endswith(".py"):
            continue
        scope = {"box": box, "key": key, "loop": loop, "once": once, "swing": swing}
        with open(os.path.join(folder, name), encoding="utf-8") as fh:
            exec(compile(fh.read(), name, "exec"), scope)  # noqa: S102 - our own tables
        for table, into in (("MODELS", MODELS), ("CLIPS", CLIPS), ("SKINS", SKINS)):
            for k, v in scope.get(table, {}).items():
                if k in into:
                    raise SystemExit(f"{name}: {table} {k} is already defined")
                into[k] = v


_specs()


def main() -> int:
    # wild_fauna's packing, painting and writing, over these tables.
    wf.MODELS, wf.CLIPS, wf.SKINS = MODELS, CLIPS, SKINS
    return wf.main()


if __name__ == "__main__":
    sys.exit(main())
