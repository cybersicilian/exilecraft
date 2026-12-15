#!/usr/bin/env python3
"""Stand-in model, clips and skins for the Artificer automata (#3486): Winder, Watchlamp, Usher, Doorward.

    python3 tools/textures/artificer_wardens.py [--check]

The four wardens Exile Frontier's ``wardens`` package builds (genus Vigilator) have no drawn model yet. Until they
do, this writes stand-ins by rule, with ``wild_fauna.py``'s own packing and file writers: one box model for the
family (``geo/entity/vigilator.geo.json``), its clips (``animations/entity/vigilator.animation.json``: idle, walk,
cold, wake, and each form's tell and act, named as ``WardenEntity`` plays them), and one skin a form
(``textures/entity/<form>.png``) with an empty ``_cracks`` map and a ``_glowmask`` for what glows (the Watchlamp's
lamp, the Doorward's cell).

One model carries every form's part (key, lamp, arms, bell, plates, cell); a form's skin leaves the parts it does
not carry clear, so the Winder shows no plates and the Doorward no key. Every zone ``WardenParts`` breaks has a bone
of its name and a ``<zone>_stump`` that shows once it is broken (``BossWear``). The forms are drawn at their own
scales (``WardenParts``): the Winder knee high, the Watchlamp tall, the Doorward broad.

These are placeholders, not art: the family model, its clips and four skins are owed (see the issue). ``--check``
writes nothing and exits 1 when a file on disk differs.
"""
from __future__ import annotations

import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wild_fauna as wf  # noqa: E402

box, key, loop, once, swing = wf.box, wf.key, wf.loop, wf.once, wf.swing

# z is negative ahead, 16 units a block, as wild_fauna.py's models. The back (key, cell) is at positive z.
MODELS = {
    "vigilator": ([2.5, 2.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 12, 0], [box("body", [-4, 8, -3], [8, 10, 6])]),
        ("head", "body", [0, 18, 0], [box("head", [-3, 18, -3], [6, 5, 6])]),
        ("lamp", "head", [0, 20, -3], [box("lamp", [-2, 19, -5], [4, 3, 2])]),
        ("lamp_stump", "head", [0, 20, -3], [box("stump", [-1, 20, -4], [2, 1, 1])]),
        ("arm", "body", [0, 17, 0], [box("arm", [-7, 8, -1], [3, 10, 3]), box("arm", [4, 8, -1], [3, 10, 3])]),
        ("arm_stump", "body", [0, 17, 0], [box("stump", [-6, 16, -1], [2, 2, 2]), box("stump", [4, 16, -1], [2, 2, 2])]),
        ("key", "body", [0, 15, 3], [box("key", [-1, 12, 3], [2, 6, 4])]),
        ("key_stump", "body", [0, 15, 3], [box("stump", [-1, 14, 3], [2, 2, 1])]),
        ("cell", "body", [0, 11, 3], [box("cell", [-2, 9, 3], [4, 5, 3])]),
        ("cell_stump", "body", [0, 11, 3], [box("stump", [-1, 10, 3], [2, 2, 1])]),
        ("plate", "body", [0, 13, -3], [box("plate", [-6, 6, -5], [12, 14, 2])]),
        ("bell", "body", [0, 15, -3], [box("bell", [-1, 13, -4], [2, 3, 1])]),
        ("legs", "root", [0, 8, 0], [box("legs", [-4, 0, -3], [2, 8, 2]), box("legs", [2, 0, -3], [2, 8, 2]),
                                     box("legs", [-1, 0, 2], [2, 8, 2])]),
    ]),
}

CLIPS = {
    "vigilator": {
        "idle": loop(2.0, {"head": swing("rotation", 1, 6, 2.0), "key": swing("rotation", 2, 180, 2.0)}),
        "walk": loop(0.6, {"legs": swing("rotation", 0, 14, 0.6), "arm": swing("rotation", 0, -8, 0.6),
                           "key": swing("rotation", 2, 180, 0.6)}),
        # Cold: slumped where it was left, head down, arms hanging, nothing turning.
        "cold": loop(2.0, {"head": {"rotation": key((0, [28, 0, 0]), (2.0, [28, 0, 0]))},
                           "body": {"rotation": key((0, [6, 0, 0]), (2.0, [6, 0, 0]))}}),
        # Waking: two seconds of shudder as the spring takes up, the head coming level (WardenEntity.WAKE_TICKS).
        "wake": once(2.0, {"head": {"rotation": key((0, [28, 0, 0]), (1.2, [20, 0, 0]), (2.0, [0, 0, 0]))},
                           "body": {"rotation": key((0, [6, 0, 3]), (0.25, [6, 0, -3]), (0.5, [5, 0, 3]), (0.75, [5, 0, -3]),
                                                    (1.0, [4, 0, 3]), (1.25, [3, 0, -3]), (1.5, [2, 0, 2]), (1.75, [1, 0, -2]),
                                                    (2.0, [0, 0, 0]))}}),
        # Winder: sets its key to the sleeper and turns it (WinderWind.WIND), then springs back.
        "tick": once(1.5, {"body": {"rotation": key((0, [0, 0, 0]), (0.3, [14, 0, 0]), (1.5, [14, 0, 0]))},
                           "key": {"rotation": key((0, [0, 0, 0]), (0.5, [0, 0, 360]), (1.0, [0, 0, 720]), (1.5, [0, 0, 1080]))}}),
        "wind": once(0.4, {"body": {"rotation": key((0, [14, 0, 0]), (0.15, [-8, 0, 0]), (0.4, [0, 0, 0]))}}),
        # Watchlamp: its eye narrows on its mark for the whole count (WatchlampFix.FIX), then flares.
        "fix": once(2.0, {"head": {"rotation": key((0, [0, 0, 0]), (0.3, [6, 0, 0]), (2.0, [6, 0, 0]))},
                          "lamp": {"scale": key((0, [1, 1, 1]), (2.0, [0.6, 0.6, 1.6]))}}),
        "burn": once(0.5, {"lamp": {"scale": key((0, [0.6, 0.6, 1.6]), (0.1, [1.6, 1.6, 1]), (0.5, [1, 1, 1]))},
                           "head": {"rotation": key((0, [6, 0, 0]), (0.1, [-6, 0, 0]), (0.5, [0, 0, 0]))}}),
        # Usher: rings its bell once (UsherEject.RING), then its arms come forward and stay there.
        "ring": once(1.0, {"bell": {"rotation": key((0, [0, 0, 0]), (0.15, [0, 0, 30]), (0.35, [0, 0, -30]), (0.55, [0, 0, 15]),
                                                    (1.0, [0, 0, 0]))}}),
        "carry": once(1.0, {"arm": {"rotation": key((0, [0, 0, 0]), (0.25, [-80, 0, 0]), (1.0, [-80, 0, 0]))}}),
        # Doorward: its plates grind shut (DoorwardBar.GRIND), then it slams forward.
        "grind": once(1.25, {"plate": {"scale": key((0, [1, 1, 1]), (1.25, [1.15, 1.1, 1]))},
                             "body": {"rotation": key((0, [0, 0, 0]), (1.25, [-8, 0, 0]))}}),
        "slam": once(0.6, {"body": {"rotation": key((0, [-8, 0, 0]), (0.15, [24, 0, 0]), (0.6, [0, 0, 0]))},
                           "plate": {"position": key((0, [0, 0, 0]), (0.15, [0, 0, -4]), (0.6, [0, 0, 0]))}}),
    },
}

BRASS, BRASS_BAND = (176, 136, 62), (140, 104, 44)
VERDIGRIS, VERDIGRIS_BAND = (96, 140, 118), (72, 110, 92)
# form: (family, ground, band, {tag: colour} field marks, {tag: colour} glow, tags left clear).
SKINS = {
    # Winder: bright brass, a steel key. Watchlamp: dull brass, one pale glass eye that glows.
    "winder": ("vigilator", BRASS, BRASS_BAND, {"key": (188, 192, 198), "stump": (96, 80, 44)}, {},
               ("lamp", "arm", "cell", "plate", "bell")),
    "watchlamp": ("vigilator", (150, 118, 60), (118, 90, 44), {"lamp": (232, 240, 220), "stump": (96, 80, 44)},
                  {"lamp": (232, 240, 220)}, ("key", "arm", "cell", "plate", "bell")),
    # Usher: verdigris with brass arms and a brass bell. Doorward: dark plates, a Resonance-blue cell that glows.
    "usher": ("vigilator", VERDIGRIS, VERDIGRIS_BAND, {"arm": BRASS, "bell": (214, 176, 84), "stump": (60, 88, 74)}, {},
              ("lamp", "key", "cell", "plate")),
    "doorward": ("vigilator", (108, 92, 60), (84, 70, 44), {"plate": (70, 62, 52), "cell": (120, 200, 236),
                                                             "stump": (60, 52, 40)},
                 {"cell": (120, 200, 236)}, ("lamp", "key", "bell")),
}

wf.MODELS, wf.CLIPS = MODELS, CLIPS
wf.SKINS = {form: row[:5] for form, row in SKINS.items()}


def skin(form: str, glow: bool = False) -> bytes:
    """wild_fauna.py's skin, with the cubes of the parts this form does not carry left clear."""
    import io
    image = Image.open(io.BytesIO(_skin(form, glow))).convert("RGBA")
    px = image.load()
    rects = wf.packed("vigilator")[1]
    for tag in SKINS[form][5]:
        for x0, y0, w, h in rects[tag]:
            for yy in range(y0, y0 + h):
                for xx in range(x0, x0 + w):
                    px[xx, yy] = (0, 0, 0, 0)
    return wf.png(image)


_skin = wf.skin
wf.skin = skin

if __name__ == "__main__":
    sys.exit(wf.main())
