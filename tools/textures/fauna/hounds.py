"""Four-legged hunters: the Gloamhound (Black Shuck) and the Whiteout (a hound of falling snow)."""
from __future__ import annotations

from .kit import Look, Mob, both, loop, move, once, quad_legs, quad_walk, turn, wave

class Gloamhound:
    """A black dog the size of a calf: all shoulder, a wedge of a head carried low, coals for eyes, ribs showing."""
    BOUNDS = (2.5, 2.5)
    FORMS = {"gloamhound": {
        "coat": Look("2b2830", "coarse_fur", calm=0.9), "ruff": Look("1a181f", "coarse_fur"),
        "skin": Look("3c3540", calm=0.6), "bone": Look("c9bfa6", "claw_horn", calm=0.5),
        "gum": Look("6e2a2c", calm=0.4), "coal": Look("f4702c", "ember", True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 14, 0), "coat")
        m.box("body", 0, 11, -9, 10, 10, 9)                       # the chest, deep and high
        m.box("body", 0, 9, -7, 7, 2, 6)                          # the keel of the breast
        m.box("body", 0, 12, 0, 8, 7, 6)                          # the waist, tucked up
        m.box("body", 0, 12, 5, 9, 8, 6)                          # the haunch
        for z in (1, 3):
            m.box("body", 0, 12.5, z, 9, 5, 1, "skin")            # ribs, where the coat is worn through
        m.box("body", 0, 19, -8, 8, 4, 7, "ruff", (8, 0, 0))      # the hackles over the shoulders
        for i, (z, h) in enumerate(((-7, 4), (-4, 5), (-1, 4), (2, 3), (5, 2))):
            m.box("body", (i % 2) - 0.5, 19, z, 2, h, 2, "ruff", (-28, 0, 0))
        m.bone("neck", "body", (0, 17, -8), "ruff")
        m.box("neck", 0, 13, -13, 8, 8, 6, None, (14, 0, 0))
        m.bone("head", "neck", (0, 17, -12), "coat")
        m.box("head", 0, 13, -19, 8, 7, 7)
        m.box("head", 0, 19, -18, 6, 1, 5, "ruff")                # the brow
        for x in (-1, 1):
            m.box("head", 2.5 * x, 18, -20, 3, 2, 2, "coat", (0, 0, -14 * x))
            m.box("head", 4 * x, 12, -17, 2, 5, 5, "ruff", (0, 8 * x, 0))  # the jowls
        m.bone("muzzle", "head", (0, 15, -19), "skin")
        m.box("muzzle", 0, 14, -24, 5, 3, 5)
        m.box("muzzle", 0, 16, -25, 3, 2, 2, "ruff")              # the nose
        for x in (-1, 1):
            m.box("muzzle", 1.5 * x, 12, -24, 1, 2, 1, "bone")
            m.box("muzzle", 2 * x, 13, -21, 1, 1, 1, "bone")
        m.bone("jaw", "head", (0, 14, -18), "skin")
        m.box("jaw", 0, 11, -23, 4, 2, 6, None, (10, 0, 0))
        m.box("jaw", 0, 12.5, -22, 3, 1, 4, "gum", (10, 0, 0))
        m.bone("eyes", "head", (0, 17, -19), "coal")
        for x in (-1, 1):
            m.box("eyes", 2.5 * x, 17, -19.5, 2, 1, 1)
        m.bone("ears", "head", (0, 20, -14), "ruff")
        for x in (-1, 1):
            m.box("ears", 3 * x, 19, -15, 2, 5, 2, None, (-24, 0, 16 * x), (3 * x, 19, -14))
        quad_legs(m, (4.5, 15, -6), (3.5, 16, 8), (4, 3), "coat", "ruff", "bone")
        m.bone("tail", "body", (0, 18, 11), "ruff")
        m.limb("tail", [(0, 18, 10), (0, 15, 15)], [3])
        m.bone("tail_tip", "tail", (0, 15, 15), "ruff")
        m.limb("tail_tip", [(0, 15, 15), (0, 11, 19), (0, 9, 22)], [3, 2])

    CLIPS = {
        "idle": loop(4.0, neck=wave(4.0, 0, 2.5), tail=wave(4.0, 1, 8), tail_tip=wave(4.0, 1, 12, 0.15),
                     jaw=wave(2.0, 0, 3, 0, 3), ears=wave(4.0, 0, 4, 0.3)),
        "walk": loop(0.8, **both(quad_walk(0.8, 24), {"neck": wave(0.4, 0, 3), "body": wave(0.4, 1, 0.5, channel="position"),
                                                    "tail": wave(0.8, 1, 10), "tail_tip": wave(0.8, 1, 14, 0.15)})),
        # Lowers its head and growls; then the charge, head down.
        "growl": once(1.25, neck=turn((0, [0, 0, 0]), (0.5, [26, 0, 0]), (1.25, [26, 0, 0])),
                      head=turn((0, [0, 0, 0]), (0.5, [-8, 0, 0]), (1.25, [-8, 0, 0])),
                      jaw=turn((0, [0, 0, 0]), (0.5, [12, 0, 0]), (0.7, [8, 0, 0]), (0.9, [14, 0, 0]), (1.25, [10, 0, 0])),
                      ears=turn((0, [0, 0, 0]), (0.5, [-40, 0, 0]), (1.25, [-40, 0, 0])),
                      body=move((0, [0, 0, 0]), (0.5, [0, -1, 0]), (1.25, [0, -1, 0]))),
        "charge": once(0.6, neck=turn((0, [26, 0, 0]), (0.6, [10, 0, 0])), body=turn((0, [8, 0, 0]), (0.6, [0, 0, 0])),
                       jaw=turn((0, [10, 0, 0]), (0.3, [30, 0, 0]), (0.6, [0, 0, 0])),
                       tail=turn((0, [35, 0, 0]), (0.6, [0, 0, 0]))),
    }


class Whiteout:
    """A hound made of falling snow: long and lean, fur blown back into icicles, a breath that gives it away."""
    BOUNDS = (2, 1.5)
    FORMS = {"whiteout": {
        "snow": Look("dfe8f0", "coarse_fur", calm=0.5), "drift": Look("f4f8fb", "coarse_fur", calm=0.35),
        "ice": Look("9cc8e6", "storm_glass", calm=0.6), "nose": Look("5d6c82", calm=0.4),
        "eye": Look("2c3a58", calm=0.2)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 8, 0), "snow")
        m.box("body", 0, 5, -7, 6, 7, 7)                          # a sighthound's deep chest
        m.box("body", 0, 7, -1, 5, 4, 5)                          # and no belly at all
        m.box("body", 0, 6, 3, 6, 5, 4)
        m.box("body", 0, 10, -7, 5, 3, 5, "drift", (-12, 0, 0))   # the mantle
        for z, h in ((-5, 4), (-2, 4), (1, 3), (4, 3)):
            m.box("body", 0, 11, z, 1, h, 2, "ice", (-42, 0, 0))  # icicles down the spine, blown back
        for x in (-1, 1):
            m.box("body", 3 * x, 8, -5, 1, 4, 5, "drift", (-16, 0, -8 * x))
            m.box("body", 2.5 * x, 3, -6, 1, 3, 2, "ice", (12, 0, 0))
        m.bone("neck", "body", (0, 10, -6), "drift")
        m.box("neck", 0, 8, -9, 5, 5, 5, None, (28, 0, 0))
        m.bone("head", "neck", (0, 11, -8), "snow")
        m.box("head", 0, 9, -13, 5, 5, 5)
        m.box("head", 0, 13, -12, 4, 1, 4, "drift")
        for x in (-1, 1):
            m.box("head", 2 * x, 12, -9, 2, 2, 6, "drift", (-18, 12 * x, 0))  # ears laid flat along the wind
            m.box("head", 2.5 * x, 8, -11, 1, 3, 3, "drift", (0, 10 * x, 0))
        m.bone("muzzle", "head", (0, 10, -13), "snow")
        m.box("muzzle", 0, 9, -17, 3, 3, 4)
        m.box("muzzle", 0, 11, -18, 2, 1, 2, "nose")
        for x in (-1, 1):
            m.box("muzzle", x, 8, -17, 1, 1, 1, "ice")
        m.bone("eyes", "head", (0, 12, -13), "eye")
        for x in (-1, 1):
            m.box("eyes", 2 * x, 12, -13.5, 1, 1, 1)
        quad_legs(m, (2.5, 8, -5), (2, 9, 5), (3, 2), "snow", "drift", "ice", hock=2.5, pad=(3, 1))
        m.bone("tail", "body", (0, 10, 7), "drift")
        m.limb("tail", [(0, 10, 6), (0, 9, 11)], [3])
        m.bone("tail_tip", "tail", (0, 9, 11), "drift")
        m.limb("tail_tip", [(0, 9, 11), (0, 11, 15)], [2])
        m.box("tail_tip", 0, 11, 14, 1, 1, 3, "ice", (-35, 0, 0))

    CLIPS = {
        "idle": loop(4.0, tail=wave(4.0, 1, 8), tail_tip=wave(4.0, 1, 14, 0.15), neck=wave(4.0, 0, 3, 0.2)),
        "walk": loop(0.6, **both(quad_walk(0.6, 26), {"neck": wave(0.3, 0, 3), "tail": wave(0.6, 1, 8),
                                                      "tail_tip": wave(0.6, 1, 12, 0.15)})),
        "breathe": once(0.6, neck=turn((0, [0, 0, 0]), (0.2, [-18, 0, 0]), (0.6, [0, 0, 0]))),
        "lunge": once(0.3, neck=turn((0, [0, 0, 0]), (0.1, [22, 0, 0]), (0.3, [0, 0, 0])),
                      body=move((0, [0, 0, 0]), (0.1, [0, 0, -3]), (0.3, [0, 0, 0])),
                      tail=turn((0, [0, 0, 0]), (0.1, [30, 0, 0]), (0.3, [0, 0, 0]))),
    }


FAMILIES = {"gloamhound": Gloamhound, "whiteout": Whiteout}
