"""Burrowers in fur and bark: the rootlings and the thornbacks."""
from __future__ import annotations

from .kit import Look, Mob, both, loop, move, once, quad_legs, quad_walk, scale, step, turn, wave


class Rootling:
    """A mole-thing on two feet with spades for hands. The Mender is pale, shaggy and daubed with resin; the Stump Brute
    wears half a tree: bark plates, a root mane, a broken bough out of one shoulder."""
    BOUNDS = (1.5, 1.5)
    FORMS = {
        "rootling": {"fur": Look("7a5836", "coarse_fur", calm=0.9), "dark": Look("503822", "coarse_fur"), "skin": Look("c8927c", calm=0.5),
                     "claw": Look("d8ccb0", "claw_horn", calm=0.6), "extra": Look("5c8038", "turf"), "eye": Look("1c1612")},
        "rootling_mender": {"fur": Look("cfc2a4", "coarse_fur", calm=0.7), "dark": Look("a08e6c", "coarse_fur"), "skin": Look("d8a488", calm=0.5),
                            "claw": Look("a8946c", "claw_horn", calm=0.6), "extra": Look("eca830", "storm_glass", calm=0.7), "eye": Look("2c2018")},
        "stump_brute": {"fur": Look("5c4630", "coarse_fur"), "dark": Look("3a2c20", "oak_grain", calm=1.2), "skin": Look("8c6450", calm=0.5),
                        "claw": Look("b8a888", "claw_horn", calm=0.7), "extra": Look("54723c", "turf"), "eye": Look("f0b040", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        brute, mender = form == "stump_brute", form == "rootling_mender"
        m.bone("body", "root", (0, 5, 0), "fur")
        m.box("body", 0, 2, -3.5, 8, 6, 7)
        m.box("body", 0, 3, -4.5, 6, 4, 2, "fur")
        m.box("body", 0, 7, -3, 7, 3, 6, None, (12, 0, 0))
        m.box("body", 0, 2, 3, 6, 4, 2, "dark")
        m.box("body", 0, 3, 4.5, 2, 2, 3, "skin", (24, 0, 0))     # a stub of a tail
        m.bone("head", "body", (0, 7, -4), "fur")
        m.box("head", 0, 4.5, -8, 6, 5, 5)
        m.box("head", 0, 8, -7.5, 5, 2, 4, "dark", (-8, 0, 0))
        for x in (-1, 1):
            m.box("head", 2.5 * x, 7.4, -8.4, 1, 1, 1, "eye")
            m.box("head", 3.4 * x, 8, -5, 2, 2, 1, "skin", (0, 0, -20 * x))
        m.bone("snout", "head", (0, 5, -8), "skin")
        m.box("snout", 0, 4.5, -10, 4, 3, 3, "fur")
        m.box("snout", 0, 5, -11.5, 2, 2, 2)
        for x in (-1, 1):
            for r in (-24, 0, 24):
                m.box("snout", 1.6 * x, 5.5, -11.5, 1, 1, 2, None, (r, 40 * x, 0))  # the feelers of a star-nose
            m.box("snout", 0.5 * x, 3.6, -10, 1, 1, 1, "claw")
        m.bone("claws", "body", (0, 3, -3), "fur")
        big = 1 if brute else 0
        for s, n in ((-1, "l"), (1, "r")):
            arm = m.bone(f"arm_{n}", "claws", (4 * s, 6, -2), "fur")
            m.limb(arm, [(3.5 * s, 7, -2), (6 * s, 4, -3)], [3 + big])
            m.box(arm, 6 * s, 1, -6, 4 + big, 3 + big, 4, "skin" if not brute else "dark")
            for t in (-1, 0, 1):
                m.box(arm, (6 + 1.4 * t) * s, 0.6, -9 - big, 1, 1 + big, 4 + big, "claw", (10, -8 * t * s, 0), (6 * s, 1, -5))
        m.bone("claws_stump", "body", (0, 3, -3), "skin")
        for s in (-1, 1):
            m.box("claws_stump", 4.5 * s, 4, -4, 2, 2, 2)
        m.bone("feet", "root", (0, 2, 3), "skin")
        for s, n in ((-1, "l"), (1, "r")):
            foot = m.bone(f"foot_{n}", "feet", (2.5 * s, 3, 1), "skin")
            m.box(foot, 2.5 * s, 1, -0.5, 3, 3, 4, "fur")
            m.box(foot, 2.5 * s, 0, -3, 3, 1, 6)
            for t in (-1, 0, 1):
                m.box(foot, (2.5 + t) * s, 0, -4, 1, 1, 1, "claw")
        m.bone("shoulders", "body", (0, 9, 0), "dark")
        if brute:
            m.box("shoulders", 0, 9, -4, 11, 2, 7)
            for x, z, rz in ((-5, -3, 26), (5, -3, -26), (-5, 1, 26), (5, 1, -26)):
                m.box("shoulders", x, 6, z, 2, 5, 4, None, (0, 0, rz / 2))
            m.rod("shoulders", (4, 10, 0), (7, 15, 2), 2, 2)      # the broken bough
            m.rod("shoulders", (6, 13, 1), (5, 16, -2), 1, 1)
            m.box("shoulders", 7, 14.5, 1, 3, 2, 3, "extra")
            for x, z, h in ((-3, -3, 4), (-1, 1, 3), (2, -2, 3), (-2, 3, 3)):
                m.box("shoulders", x, 10, z, 1, h, 1, None, (-20, 0, 12 * x))
            m.box("shoulders", -2, 11, -2, 4, 1, 4, "extra")
        elif mender:
            for x, z, h in ((-3, -3, 5), (0, -4, 3), (3, -2, 5), (-2, 2, 4), (2, 2, 4)):
                m.box("shoulders", x, 10 - h, z, 2, h, 2, None, (0, 0, -4 * x))
            for x, y, z in ((-2, 10, -1), (2, 9.6, 1), (0, 4, -5)):
                m.box("shoulders", x, y, z, 2, 2, 2, "extra")     # beads of resin
        else:
            m.box("shoulders", 0, 9.4, -3, 5, 1, 5)
            m.box("shoulders", 1, 10, -1, 1, 3, 1, "extra", (0, 0, -18))
            m.box("shoulders", 2, 12.4, -2, 3, 1, 3, "extra", (0, 0, -18))  # a sprout it never noticed

    CLIPS = {
        "idle": loop(2.0, head=wave(2.0, 1, 8), snout=wave(0.5, 0, 6), arm_l=wave(2.0, 0, 4), arm_r=wave(2.0, 0, 4, 0.5)),
        "walk": loop(0.4, **both(step(0.4, 30, 0, 0.0, "foot_l_low", "foot_l"), step(0.4, 30, 0, 0.5, "foot_r_low", "foot_r"), {
            "arm_l": wave(0.4, 0, 18, 0.25), "arm_r": wave(0.4, 0, 18, 0.75), "body": wave(0.4, 2, 5)})),
        # Rootling: chitters, head up, then rushes with the band.
        "chitter": once(0.75, head=turn((0, [0, 0, 0]), (0.15, [-18, 0, 0]), (0.3, [-8, 0, 0]), (0.45, [-18, 0, 0]), (0.75, [-18, 0, 0])),
                        claws=turn((0, [0, 0, 0]), (0.2, [-30, 0, 0]), (0.75, [-30, 0, 0]))),
        "rush": once(0.5, body=turn((0, [12, 0, 0]), (0.5, [0, 0, 0])), claws=turn((0, [-30, 0, 0]), (0.2, [20, 0, 0]), (0.5, [0, 0, 0]))),
        # Mender: stops and bends to its bandmate, then licks.
        "tend": once(0.75, body=turn((0, [0, 0, 0]), (0.4, [20, 0, 0]), (0.75, [20, 0, 0])), claws=turn((0, [0, 0, 0]), (0.4, [-28, 0, 0]), (0.75, [-28, 0, 0]))),
        "mend": once(0.5, head=turn((0, [20, 0, 0]), (0.25, [32, 0, 0]), (0.5, [20, 0, 0]))),
        # Stump Brute: digs its claws in, then heaves.
        "dig": once(1.25, claws=move((0, [0, 0, 0]), (0.5, [0, -1.5, 0]), (1.25, [0, -1.5, 0])),
                    body=turn((0, [0, 0, 0]), (0.5, [18, 0, 0]), (1.25, [18, 0, 0]))),
        "heave": once(0.75, body=turn((0, [18, 0, 0]), (0.25, [-25, 0, 0]), (0.75, [0, 0, 0])),
                      claws=turn((0, [0, 0, 0]), (0.25, [-70, 0, 0]), (0.75, [0, 0, 0]))),
    }


class Thornback:
    """A badger-built porcupine with its quills in ranks. The Quillcaster's are twice as long, banded rust and white, and
    fan up like a peacock's tail."""
    BOUNDS = (2, 2)
    FORMS = {
        "thornback": {"fur": Look("7c6c5c", "coarse_fur", calm=0.9), "dark": Look("4c4038", "coarse_fur"), "pale": Look("b8a48c", "coarse_fur", calm=0.6),
                      "quill": Look("544a44", "claw_horn"), "tip": Look("d8ccb4", calm=0.5), "nose": Look("2a2220"), "claw": Look("c0b090", "claw_horn"),
                      "eye": Look("1a1614")},
        "quillcaster": {"fur": Look("8a6448", "coarse_fur", calm=0.9), "dark": Look("55382a", "coarse_fur"), "pale": Look("d0a880", "coarse_fur", calm=0.6),
                        "quill": Look("a84a24", "claw_horn"), "tip": Look("f0dcc0", calm=0.5), "nose": Look("2a1c18"), "claw": Look("d0b48c", "claw_horn"),
                        "eye": Look("f0c040", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        cast = form == "quillcaster"
        m.bone("body", "root", (0, 7, 0), "fur")
        m.box("body", 0, 3, -7, 9, 7, 6)
        m.box("body", 0, 3, -2, 11, 8, 9)
        m.box("body", 0, 2.5, -6, 8, 1, 12, "pale")
        m.box("body", 0, 4, 6, 8, 5, 2, "dark")
        m.bone("head", "body", (0, 6, -7), "fur")
        m.box("head", 0, 3.5, -11, 7, 6, 5)
        m.box("head", 0, 3, -14, 4, 4, 4, "pale")
        m.box("head", 0, 5.4, -15, 2, 2, 2, "nose")
        m.box("head", 0, 9, -11, 3, 1, 5, "pale")                 # the badger's blaze
        for x in (-1, 1):
            m.box("head", 2.4 * x, 8.6, -11.2, 2, 1, 5, "dark")
            m.box("head", 2.6 * x, 7, -11.4, 1, 1, 1, "eye")
            m.box("head", 3.2 * x, 8, -8, 2, 2, 1, "dark", (0, 0, -14 * x))
            m.box("head", 1.5 * x, 2.4, -14, 1, 1, 1, "claw")
        m.bone("quills", "body", (0, 10, 0), "quill")
        rows = ((-6, 5, 3), (-3, 6, 4), (0, 7, 4), (3, 6, 4), (6, 5, 3))
        for i, (z, h, n) in enumerate(rows):
            h = round(h * (1.75 if cast else 1))
            lean = -38 if not cast else -16 - 12 * i
            for j in range(n):
                u = (j - (n - 1) / 2) / max(n - 1, 1) * 2
                x, y = 4.4 * u, 9.4 - 1.6 * u * u
                roll = -(34 if not cast else 44) * u
                m.box("quills", x, y, z - 0.5, 1, h, 1, None, (lean, 0, roll), (x, y, z))
                tip = h - 2
                m.box("quills", x, y + tip, z - 0.5, 1, 3 if cast else 2, 1, "tip", (lean, 0, roll), (x, y, z))
        m.box("quills", 0, 9.6, -6, 8, 1, 13, "dark")
        m.bone("quills_stump", "body", (0, 10, 0), "quill")
        m.box("quills_stump", 0, 10, -5, 8, 1, 10)
        quad_legs(m, (3.5, 5, -5), (3.5, 6, 5), (4, 3), "fur", "dark", "claw", hock=1.5, pad=(4, 1))
        m.bone("tail", "body", (0, 7, 8), "dark")
        m.box("tail", 0, 5, 7, 3, 3, 4, None, (-20, 0, 0))

    CLIPS = {
        "idle": loop(2.0, head=wave(2.0, 0, 5), quills=scale((0, [1, 1, 1]), (1, [1.03, 1.05, 1.02]), (2, [1, 1, 1]))),
        "walk": loop(0.6, **both(quad_walk(0.6, 24), {"body": wave(0.6, 2, 2.5), "tail": wave(0.6, 1, 10)})),
        # Thornback: rattles its quills, then curls with a snap and stays curled (ThornCurl.CURLED ticks).
        "rattle": once(0.5, quills=turn(*[(i / 32, [0, 0, 5 * (1 if i % 2 else -1)]) for i in range(16)], (0.5, [0, 0, 0]))),
        "curl": once(3.5, **{leg: turn((0, [0, 0, 0]), (0.15, [a, 0, 0]), (3.2, [a, 0, 0]), (3.5, [0, 0, 0]))
                             for leg, a in (("leg_fl", -62), ("leg_fr", -62), ("leg_bl", 62), ("leg_br", 62))},
                     body=both({"b": turn((0, [0, 0, 0]), (0.15, [10, 0, 0]), (3.2, [10, 0, 0]), (3.5, [0, 0, 0]))},
                                    {"b": move((0, [0, 0, 0]), (0.15, [0, 1.5, 0]), (3.2, [0, 1.5, 0]), (3.5, [0, 0, 0]))})["b"],
                     head=turn((0, [0, 0, 0]), (0.15, [38, 0, 0]), (3.2, [38, 0, 0]), (3.5, [0, 0, 0])),
                     quills=scale((0, [1, 1, 1]), (0.15, [1.3, 1.5, 1.1]), (3.2, [1.3, 1.5, 1.1]), (3.5, [1, 1, 1]))),
        # Quillcaster: turns its back and shakes, then throws.
        "turn": once(1.0, root=turn((0, [0, 0, 0]), (0.4, [0, 180, 0]), (1.0, [0, 180, 0])),
                     quills=turn((0.4, [0, 0, 5]), (0.5, [0, 0, -5]), (0.6, [0, 0, 5]), (0.7, [0, 0, -5]), (0.8, [0, 0, 5]), (0.9, [0, 0, -5]),
                                 (1.0, [0, 0, 0]))),
        "volley": once(0.75, root=turn((0, [0, 180, 0]), (0.45, [0, 180, 0]), (0.75, [0, 0, 0])),
                       quills=scale((0, [1, 1.4, 1]), (0.3, [1, 0.7, 1]), (0.75, [1, 1, 1]))),
    }


FAMILIES = {"rootling": Rootling, "thornback": Thornback}
