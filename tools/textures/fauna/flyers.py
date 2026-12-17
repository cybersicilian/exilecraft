"""Wings: the ember moths, the gleaners (corn bird, carrion bird, night bird), the ash kites, the flitterfang and the gale-rider."""
from __future__ import annotations

from .kit import Look, Mob, both, flap, loop, move, once, scale, turn, wave, wing, wings


class EmberMoth:
    """A thick furred moth, its wings drawn with eyes. The Cindermoth's edges are still burning; the Duskwing is pale as
    paper with long tails to its wings and a skull on its back."""
    BOUNDS = (3, 1.5)
    FORMS = {
        "cindermoth": {"fur": Look("4e484c", "coarse_fur"), "ruff": Look("8c7c74", "coarse_fur", calm=0.7), "wing": Look("6e6460", "soot_wool", calm=0.8),
                       "mark": Look("38302f", "soot_wool"), "edge": Look("ff8030", "ember", True), "eye": Look("ffc050", glow=True),
                       "leg": Look("2c2628")},
        "duskwing": {"fur": Look("5c546a", "coarse_fur"), "ruff": Look("d8d0d8", "coarse_fur", calm=0.6), "wing": Look("cfc8c4", "felted_wool", calm=0.7),
                     "mark": Look("584a68", "felted_wool"), "edge": Look("8c7c98", "felted_wool"), "eye": Look("c890ff", glow=True),
                     "leg": Look("2c2632")}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        dusk = form == "duskwing"
        m.bone("body", "root", (0, 6, 0), "fur")
        m.box("body", 0, 4, -5, 5, 5, 5)
        m.box("body", 0, 5, -5.6, 6, 4, 3, "ruff")
        m.box("body", 0, 8, -4, 4, 1, 4, "ruff" if dusk else "mark")
        for i, (z, w) in enumerate(((0, 4), (2, 4), (4, 3), (6, 2))):
            m.box("body", 0, 4 - 0.4 * i + (4 - w) / 2, z, w, w, 2, "ruff" if i % 2 else "fur")
        for x in (-1, 1):
            for z in (-4, -2, 0):
                m.box("body", 1.6 * x, 2, z, 1, 3, 1, "leg", (14, 0, 22 * x))
        m.bone("head", "body", (0, 6, -5), "fur")
        m.box("head", 0, 5, -8, 4, 3, 3)
        for x in (-1, 1):
            m.box("head", 2 * x, 5.5, -8.4, 2, 2, 2, "eye")
        m.box("head", 0, 4, -8, 1, 2, 1, "leg")
        m.bone("antennae", "head", (0, 8, -8), "ruff")
        for x in (-1, 1):
            m.rod("antennae", (1 * x, 8, -8), (3 * x, 10, -12), 1, 1, None)
            for t in (0.35, 0.65, 0.95):
                m.box("antennae", (1 + 2 * t) * x, 8 + 2 * t, -8.5 - 4 * t, 3, 1, 1, None, (0, 24 * x, 0))
        m.bone("wings", "body", (0, 8, 0), "wing")
        for s, n in ((-1, "l"), (1, "r")):
            w = m.bone(f"wing_{n}", "wings", (2 * s, 8, -2), "wing")
            turned = lambda a: (0, a * s, 0)
            m.box(w, 7.5 * s, 7.5, -6, 11, 1, 7, None, turned(16), (2 * s, 8, -2))   # the forewing
            m.box(w, 11 * s, 7.6, -6.6, 5, 1, 5, None, turned(16), (2 * s, 8, -2))
            m.box(w, 5.5 * s, 7, 0, 8, 1, 7, None, turned(-14), (2 * s, 8, 1))       # the hindwing
            m.box(w, 8 * s, 7.9, -4.5, 3, 1, 3, "mark", turned(16), (2 * s, 8, -2))  # its eye
            m.box(w, 8 * s, 8.3, -3.5, 1, 1, 1, "edge", turned(16), (2 * s, 8, -2))
            m.box(w, 4.5 * s, 7.9, -5, 1, 1, 6, "mark", turned(16), (2 * s, 8, -2))
            m.box(w, 13.4 * s, 7.4, -6.4, 1, 1, 7, "edge", turned(16), (2 * s, 8, -2))
            m.box(w, 5.5 * s, 6.9, 6.6, 8, 1, 1, "edge", turned(-14), (2 * s, 8, 1))
            m.box(w, 6 * s, 7.4, 2.5, 2, 1, 2, "mark", turned(-14), (2 * s, 8, 1))
            if dusk:
                m.box(w, 6.5 * s, 6.8, 7, 2, 1, 6, None, turned(-6), (2 * s, 8, 1))  # the long tails
                m.box(w, 7 * s, 6.7, 12, 3, 1, 2, "mark", turned(-6), (2 * s, 8, 1))
        m.bone("wings_stump", "body", (0, 8, 0), "mark")
        for x in (-1, 1):
            m.box("wings_stump", 3.5 * x, 7.5, -3, 3, 1, 4)

    CLIPS = {
        "idle": loop(0.3, wing_l=wave(0.3, 2, 28, 0, 10), wing_r=wave(0.3, 2, -28, 0, -10), antennae=wave(0.3, 0, 3)),
        "walk": loop(0.2, wing_l=wave(0.2, 2, 42, 0, 10), wing_r=wave(0.2, 2, -42, 0, -10)),
        # Cindermoth: rattles its wings against the flame, then folds over it.
        "rattle": once(3.0, wing_l=turn(*[(t / 10, [0, 0, 40 if t % 2 else -40]) for t in range(31)]),
                       wing_r=turn(*[(t / 10, [0, 0, -40 if t % 2 else 40]) for t in range(31)])),
        "smother": once(0.5, wing_l=turn((0, [0, 0, 0]), (0.5, [0, 0, -62])), wing_r=turn((0, [0, 0, 0]), (0.5, [0, 0, 62]))),
        # Duskwing: hangs and shrieks, then folds its wings and drops.
        "shriek": once(1.0, head=turn((0, [0, 0, 0]), (0.3, [-30, 0, 0]), (1.0, [-30, 0, 0])), wings=scale((0, [1, 1, 1]), (1.0, [1.2, 1, 1.2])),
                       wing_l=turn((0, [0, 0, 0]), (0.3, [0, 0, 45]), (1.0, [0, 0, 50])), wing_r=turn((0, [0, 0, 0]), (0.3, [0, 0, -45]), (1.0, [0, 0, -50]))),
        "dive": once(0.6, wing_l=turn((0, [0, 0, 50]), (0.15, [0, 34, 14]), (0.6, [0, 0, 0])), wing_r=turn((0, [0, 0, -50]), (0.15, [0, -34, -14]), (0.6, [0, 0, 0])),
                     body=turn((0, [0, 0, 0]), (0.15, [40, 0, 0]), (0.6, [0, 0, 0]))),
    }


class Gleaner:
    """A field bird with a thief's cap. The Gallows Bird: black, bald and red-necked, hung with a noose-end. The Strix:
    an owl with a pale heart of a face, ear tufts and a hooked beak."""
    BOUNDS = (1.5, 1.5)
    FORMS = {
        "gleaner": {"back": Look("9c7c4c", "feathers"), "breast": Look("d4b884", "feathers", calm=0.6), "quill": Look("5c462c", "feathers"),
                    "cap": Look("3a3028", calm=0.6), "beak": Look("3a3430", "claw_horn"), "leg": Look("a86c3c", calm=0.4), "eye": Look("f0e0a0", calm=0.2),
                    "pupil": Look("181410")},
        "gallows_bird": {"back": Look("2e2c36", "feathers"), "breast": Look("45424e", "feathers", calm=0.8), "quill": Look("1c1a22", "feathers"),
                         "cap": Look("a83c30", "charred_skin", calm=0.6), "beak": Look("d8ccac", "claw_horn", calm=0.6), "leg": Look("4c4448", calm=0.4),
                         "eye": Look("f8d050", glow=True), "pupil": Look("181410")},
        "strix": {"back": Look("6e6474", "feathers"), "breast": Look("c8bcb0", "feathers", calm=0.8), "quill": Look("443c4c", "feathers"),
                  "cap": Look("e4dccc", "feathers", calm=0.4), "beak": Look("e0a838", "claw_horn", calm=0.4), "leg": Look("d0a050", calm=0.4),
                  "eye": Look("ff9c30", glow=True), "pupil": Look("181410")}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        owl, crow = form == "strix", form == "gallows_bird"
        m.bone("body", "root", (0, 5, 0), "back")
        tilt = (-30, 0, 0) if owl else (-12, 0, 0)
        m.box("body", 0, 3, -3, 5 if owl else 4, 5 if owl else 4, 6, None, tilt, (0, 5, 0))
        m.box("body", 0, 2.6, -3.5, 4 if owl else 3, 4, 5, "breast", tilt, (0, 5, 0))
        m.bone("head", "body", (0, 7, -3), "back")
        if owl:
            m.box("head", 0, 7, -6, 6, 5, 5)
            for x in (-1, 1):
                m.box("head", 1.5 * x, 7.4, -6.6, 3, 4, 1, "cap", (0, 0, -8 * x))  # the heart of its face
                m.box("head", 1.5 * x, 9, -7.1, 2, 2, 1, "eye")
                m.box("head", 1.4 * x, 9, -7.5, 1, 1, 1, "pupil")
                m.box("head", 2.4 * x, 11, -5, 1, 3, 2, "quill", (-20, 0, 20 * x))
        elif crow:
            m.limb("head", [(0, 6, -3), (0, 10, -5)], [2], "cap")  # the bare neck
            m.box("head", 0, 9, -8, 3, 3, 4, "cap")
            m.box("head", 0, 5.6, -5, 5, 2, 4, "quill")           # a ruff of feathers at its foot
            for x in (-1, 1):
                m.box("head", 1.4 * x, 10, -7.6, 1, 1, 1, "eye")
            m.box("head", 0, 7.4, -6.4, 1, 2, 1, "beak")          # a wattle of old rope
        else:
            m.box("head", 0, 7, -6, 4, 4, 4)
            m.box("head", 0, 10, -6.4, 4, 2, 5, "cap")
            m.box("head", 0, 11.2, -3, 2, 1, 3, "cap", (26, 0, 0))  # the crest
            for x in (-1, 1):
                m.box("head", 2 * x, 8.6, -5.6, 1, 1, 1, "eye")
                m.box("head", 2.2 * x, 8.6, -5.8, 1, 1, 1, "pupil")
        m.bone("beak", "head", (0, 9, -6), "beak")
        if owl:
            m.box("beak", 0, 7.6, -8, 1, 2, 2, None, (16, 0, 0))
        elif crow:
            m.box("beak", 0, 9.4, -11, 2, 2, 4)
            m.box("beak", 0, 8.4, -11.4, 1, 2, 1)                 # the hook
        else:
            m.box("beak", 0, 8, -9, 2, 1, 3)
            m.box("beak", 0, 7.4, -8, 1, 1, 2)
        m.bone("wings", "body", (0, 7, 0), "back")
        for s, n in ((-1, "l"), (1, "r")):
            wing(m, "wings", f"wing_{n}", s, (2 * s, 6.5, -2), 5, 6, 7 if crow else 5, "back", "quill", 4, "cap" if form == "gleaner" else None)
        m.bone("tail", "body", (0, 6, 3), "quill")
        for x in (-1, 0, 1):
            m.box("tail", 0.8 * x, 4.6 + 0.2 * (x == 0), 2.5, 2, 1, 5 if not owl else 4, None if x else "back", (0, 12 * x, 0), (0, 5, 2.5))
        m.bone("feet", "body", (0, 3, 0), "leg")
        for x in (-1, 1):
            m.box("feet", 1.4 * x, 0, 0, 1, 3, 1)
            if owl:
                m.box("feet", 1.4 * x, 1.6, -0.5, 2, 2, 2, "breast")
            for t in (-1, 0, 1):
                m.box("feet", 1.4 * x, 0, -1.6, 1, 1, 2, None, (0, 34 * t, 0), (1.4 * x, 0, 0.5))

    CLIPS = {
        "idle": loop(0.4, **both(flap(0.4, 24, 6), {"tail": wave(0.4, 0, 5)})),
        "walk": loop(0.25, **both(flap(0.25, 40, 6), {"tail": wave(0.25, 0, 6)})),
        # Pecks at the crop under it; goes up all at once.
        "peck": once(0.75, **both(wings((0, 0, 0), (0.1, 0, 0), (0.75, 0, 0)), {
            "head": turn((0, [0, 0, 0]), (0.15, [55, 0, 0]), (0.3, [0, 0, 0]), (0.45, [55, 0, 0]), (0.75, [0, 0, 0]))})),
        "flush": once(0.5, **wings((0, 60, 20), (0.125, -45, -20), (0.25, 60, 20), (0.375, -45, -20), (0.5, 0, 0))),
    }


class AshKite:
    """Bald-headed kites of the burnt country. Ashpicker: ragged and grey. Pyre Kite: rust on the shoulder, coals in the
    wing's edge. Bonebreaker: a lammergeier, white-ruffed and orange-eyed, feathered to the claws."""
    BOUNDS = (4, 2)
    FORMS = {
        "ashpicker": {"back": Look("57525a", "feathers"), "breast": Look("847c80", "feathers", calm=0.7), "quill": Look("312e36", "feathers"),
                      "skin": Look("b08478", calm=0.6), "ruff": Look("9a9296", "feathers", calm=0.6), "beak": Look("3c383c", "claw_horn"),
                      "claw": Look("3a3438", "claw_horn"), "accent": Look("746a70", "feathers"), "eye": Look("f0d060", glow=True)},
        "pyre_kite": {"back": Look("6c4c40", "feathers"), "breast": Look("a87850", "feathers", calm=0.7), "quill": Look("3a2828", "feathers"),
                      "skin": Look("c4684c", calm=0.6), "ruff": Look("c07038", "feathers", calm=0.8), "beak": Look("2e2628", "claw_horn"),
                      "claw": Look("2e2628", "claw_horn"), "accent": Look("ff8c30", "ember", True), "eye": Look("ffd060", glow=True)},
        "bonebreaker": {"back": Look("4a464c", "feathers"), "breast": Look("d89c5c", "feathers", calm=0.7), "quill": Look("26242a", "feathers"),
                        "skin": Look("d0a48c", calm=0.6), "ruff": Look("eee6d4", "feathers", calm=0.5), "beak": Look("dcc078", "claw_horn", calm=0.6),
                        "claw": Look("d4b870", "claw_horn", calm=0.6), "accent": Look("b4a894", "feathers"), "eye": Look("ff5030", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        pyre, bone = form == "pyre_kite", form == "bonebreaker"
        m.bone("body", "root", (0, 8, 0), "back")
        m.box("body", 0, 6, -5, 6, 5, 6)
        m.box("body", 0, 5.5, -5, 5, 2, 8, "breast")
        m.box("body", 0, 7, 1, 5, 4, 5)
        m.box("body", 0, 10.4, -3, 4, 1, 6, "quill")
        m.bone("head", "body", (0, 10, -5), "skin")
        m.limb("head", [(0, 9, -4), (0, 11, -7)], [3])
        m.box("head", 0, 9.5, -10, 4, 4, 4)
        m.box("head", 0, 13, -9.6, 3, 1, 3, "skin" if not bone else "ruff")
        for x in (-1, 1):
            m.box("head", 2 * x, 11.4, -9.6, 1, 1, 1, "eye")
            m.box("head", 2 * x, 12.4, -9.8, 1, 1, 2, "quill", (12, 0, 14 * x))  # the scowl
        if bone:
            m.box("head", 0, 8, -10, 2, 2, 1, "quill")            # the beard
        m.bone("beak", "head", (0, 10, -10), "beak")
        m.box("beak", 0, 10.4, -13, 2, 2, 4)
        m.box("beak", 0, 8.6, -13.6, 1, 3, 1)
        m.box("beak", 0, 9.6, -12, 1, 1, 2)
        m.bone("ruff", "body", (0, 10, -5), "ruff")
        for x in (-1, 0, 1):
            m.box("ruff", 2.2 * x, 7, -6.4 + abs(x), 3, 5, 2, None, (-12, -26 * x, 0))
        m.box("ruff", 0, 10.6, -5, 6, 2, 3, None, (14, 0, 0))
        m.bone("wings", "body", (0, 10, 0), "back")
        for s, n in ((-1, "l"), (1, "r")):
            wing(m, "wings", f"wing_{n}", s, (3 * s, 9.4, -4), 8, 9, 10, "back", "quill", 5, "ruff" if pyre else None)
            w = f"wing_{n}"
            m.box(w, 5 * s, 9.8, -4.2, 4, 1, 4, "accent" if not pyre else "ruff")
            if pyre:
                for i in range(4):
                    m.box(w, (4 + 2 * i) * s, 9, 5, 1, 1, 1, "accent")
                for i in range(3):
                    m.box(w + "_tip", (13 + 3 * i) * s, 9.3, 1.5 - i, 1, 1, 1, "accent")
        m.bone("wings_stump", "body", (0, 10, 0), "quill")
        for x in (-1, 1):
            m.box("wings_stump", 4.5 * x, 9, -2, 3, 1, 4)
        m.bone("tail", "body", (0, 8, 5), "quill")
        for i, x in enumerate((-2, -1, 0, 1, 2)):
            m.box("tail", 0.7 * x, 7.6 + 0.15 * (2 - abs(x)), 5, 2, 1, 8 - abs(x) * (2 if bone else -1), None if i % 2 else "back", (0, 11 * x, 0), (0, 8, 5))
        m.bone("feet", "body", (0, 5, 1), "claw")
        for x in (-1, 1):
            m.box("feet", 1.8 * x, 3.4, 0.5, 2, 3, 2, "breast")
            m.box("feet", 1.8 * x, 2, 1, 1, 2, 1)
            for t in (-1, 0, 1):
                m.box("feet", 1.8 * x, 1.4, -1, 1, 1, 3, None, (22, 30 * t, 0), (1.8 * x, 2, 1.5))
            m.box("feet", 1.8 * x, 1.4, 2, 1, 1, 2, None, (-22, 0, 0))

    CLIPS = {
        "idle": loop(2.0, **both(flap(2.0, 6, 6), {"tail": wave(2.0, 0, 4), "head": wave(2.0, 1, 8)})),
        "walk": loop(0.8, **both(flap(0.8, 30, 4), {"tail": wave(0.8, 0, 6), "body": wave(0.8, 1, 0.8, 0.25, channel="position")})),
        # Ashpicker: tightens its circle, then stoops.
        "circle": once(1.0, **both(wings((0, 0, 0), (0.5, 12, 8), (1.0, 12, 8)), {"body": turn((0, [0, 0, 0]), (0.5, [0, 0, 25]), (1.0, [0, 0, 25]))})),
        "stoop": once(0.75, **both(wings((0, 12, 8), (0.2, 20, -20), (0.75, 0, 0), yaw=28), {"body": turn((0, [0, 0, 25]), (0.2, [50, 0, 0]), (0.75, [0, 0, 0]))})),
        # Pyre Kite: spreads its wings wide, then beats.
        "spread": once(1.0, **both(wings((0, 0, 0), (0.4, 28, 14), (1.0, 28, 14)), {"wings": scale((0, [1, 1, 1]), (0.4, [1.2, 1, 1.15]), (1.0, [1.2, 1, 1.15]))})),
        "beat": once(2.0, **both(wings((0, 50, 20), (0.25, -40, -20), (0.5, 50, 20), (0.75, -40, -20), (1.0, 50, 20), (1.25, -40, -20), (1.5, 50, 20),
                                       (1.75, -40, -20), (2.0, 0, 0)), {"wings": scale((0, [1.2, 1, 1.15]), (2.0, [1, 1, 1]))})),
        # Bonebreaker: clutches the stone and climbs, then opens its feet.
        "clutch": once(0.75, feet=scale((0, [1, 1, 1]), (0.4, [1.5, 1.25, 1.5]), (0.75, [1.5, 1.25, 1.5]))),
        "drop": once(0.5, feet={**scale((0, [1.5, 1.25, 1.5]), (0.2, [1, 1, 1])), **turn((0, [0, 0, 0]), (0.2, [-40, 0, 0]), (0.5, [0, 0, 0]))}),
    }


class Flitterfang:
    """A cave bat that is mostly ears and grin, skin stretched thin between its fingers."""
    BOUNDS = (1.5, 1)
    FORMS = {"flitterfang": {"fur": Look("6a4c3c", "coarse_fur"), "ruff": Look("a8805c", "coarse_fur", calm=0.7), "skin": Look("8c4c44", "worn_leather", calm=0.6),
                             "membrane": Look("4a2c30", "worn_leather", calm=0.8), "finger": Look("2e1e20"), "fang": Look("f4eedc", calm=0.3),
                             "mouth": Look("5c1c24", calm=0.4), "eye": Look("ffc840", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 4, 0), "fur")
        m.box("body", 0, 2, -2, 4, 5, 4)
        m.box("body", 0, 4, -2.5, 5, 3, 4, "ruff")
        for x in (-1, 1):
            m.box("body", 1 * x, 0.6, 0, 1, 2, 1, "finger")
        m.bone("head", "body", (0, 7, 0), "fur")
        m.box("head", 0, 7, -2.5, 5, 4, 4)
        m.box("head", 0, 7.2, -3, 4, 2, 1, "mouth")               # the grin
        m.box("head", 0, 9, -3.5, 2, 1, 2, "skin")                # leaf of a nose
        m.box("head", 0, 9.6, -3.6, 1, 2, 1, "skin")
        for x in (-1, 1):
            m.box("head", 1.6 * x, 9.2, -3, 1, 1, 1, "eye")
        m.bone("ears", "head", (0, 10, 0), "skin")
        for x in (-1, 1):
            m.box("ears", 2.4 * x, 10, -1, 3, 4, 1, "fur", (-8, 0, -20 * x), (1.5 * x, 10, 0))
            m.box("ears", 2.4 * x, 10.6, -1.4, 1, 3, 1, "skin", (-8, 0, -20 * x), (1.5 * x, 10, 0))
        m.bone("fangs", "head", (0, 7, -2), "fang")
        for x in (-1.6, 1.6):
            m.box("fangs", x, 6, -3.6, 1, 3, 1)
        for x in (-0.5, 0.5):
            m.box("fangs", x, 7, -3.4, 1, 1, 1)
        m.bone("wings", "body", (0, 6, 0), "membrane")
        for s, n in ((-1, "l"), (1, "r")):
            w = m.bone(f"wing_{n}", "wings", (2 * s, 6, 0.5), "membrane")
            m.box(w, 4.5 * s, 2, 0.4, 5, 5, 1)
            m.box(w, 4.5 * s, 6.6, 0, 5, 1, 1, "finger", (0, 0, -12 * s), (2 * s, 7, 0.5))
            m.box(w, 4 * s, 1, 0.4, 2, 1, 1)
            t = m.bone(f"wing_{n}_tip", w, (7 * s, 7, 0.5), "membrane")
            m.box(t, 9.5 * s, 3, 0.4, 5, 4, 1)
            m.box(t, 8 * s, 2, 0.4, 2, 1, 1)
            m.box(t, 10 * s, 7, 0, 6, 1, 1, "finger", (0, 0, 10 * s), (7 * s, 7, 0.5))
            m.box(t, 9 * s, 2.6, 0, 1, 5, 1, "finger", (0, 0, 24 * s), (8 * s, 7, 0.5))
            m.box(t, 7.2 * s, 7.6, 0, 1, 2, 1, "fang")            # the thumb claw

    CLIPS = {
        "idle": loop(0.3, wing_l=wave(0.3, 1, 30), wing_r=wave(0.3, 1, -30), wing_l_tip=wave(0.3, 1, 26, 0.18), wing_r_tip=wave(0.3, 1, -26, 0.18)),
        "walk": loop(0.2, wing_l=wave(0.2, 1, 45), wing_r=wave(0.2, 1, -45), wing_l_tip=wave(0.2, 1, 36, 0.18), wing_r_tip=wave(0.2, 1, -36, 0.18)),
        # Lets go of the roof, wings out; bites.
        "drop": once(0.4, wings=scale((0, [0.3, 1, 1]), (0.4, [1, 1, 1]))),
        "bite": once(0.3, head=turn((0, [0, 0, 0]), (0.15, [34, 0, 0]), (0.3, [0, 0, 0])), ears=turn((0, [0, 0, 0]), (0.15, [-30, 0, 0]), (0.3, [0, 0, 0]))),
    }


class GaleRider:
    """A storm falcon the colour of weather: a swept crest, lightning along the wing, a forked tail. Its clips are drawn by
    hand already (``gale_rider.animation.json``), so its bones keep their names."""
    BOUNDS = (4, 2)
    CLIPS = None
    FORMS = {"gale_rider": {"back": Look("4c5c7c", "feathers"), "breast": Look("ccd8e4", "feathers", calm=0.6), "quill": Look("2c3650", "feathers"),
                            "bolt": Look("8ce0ff", glow=True), "beak": Look("e8b038", "claw_horn", calm=0.4), "leg": Look("d0a040", calm=0.4),
                            "eye": Look("c0f4ff", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 8, 0), "back")
        m.box("body", 0, 6, -5, 6, 5, 6)
        m.box("body", 0, 5.6, -5.4, 5, 3, 7, "breast")
        m.box("body", 0, 7, 1, 4, 4, 5)
        for z in (-3, 0, 3):
            m.box("body", 0, 10.6, z, 1, 1, 2, "bolt")
        m.bone("head", "body", (0, 10, -5), "back")
        m.box("head", 0, 8.6, -9, 5, 4, 5)
        m.box("head", 0, 8.2, -9.2, 4, 2, 3, "breast")
        for x in (-1, 1):
            m.box("head", 2.2 * x, 10.6, -9, 1, 1, 1, "eye")
            m.box("head", 2.4 * x, 9.2, -8, 1, 1, 3, "quill")     # the falcon's moustache
            m.box("head", 1.4 * x, 12, -7, 1, 1, 6, "quill", (24, 10 * x, 0), (1.4 * x, 12, -7))
        m.box("head", 0, 12.4, -8, 1, 1, 8, "bolt", (28, 0, 0), (0, 12, -8))
        m.bone("beak", "head", (0, 9, -10), "beak")
        m.box("beak", 0, 9.4, -11.6, 2, 2, 3)
        m.box("beak", 0, 8.4, -12, 1, 2, 1)
        m.bone("wings", "body", (0, 10, -1))
        for s, n in ((1, "left"), (-1, "right")):
            m.bone(f"{n}_wing", "wings", (3 * s, 10, -1), "back")
            w, t = f"{n}_wing", f"{n}_tip"
            m.box(w, 8.5 * s, 10, -5, 12, 1, 4)
            m.box(w, 8.5 * s, 9.7, -2, 12, 1, 6, "quill")
            m.box(w, 8.5 * s, 10.4, -5, 12, 1, 1, "breast")
            m.box(w, 9 * s, 10.5, -2.4, 10, 1, 1, "bolt")
            m.bone(t, w, (15 * s, 10, -1), "back")
            m.box(t, 17.5 * s, 10, -4.6, 6, 1, 4)
            m.box(t, 19 * s, 10.5, -2.6, 5, 1, 1, "bolt")
            for i in range(5):
                long = 11 - i
                m.box(t, (15 + long / 2) * s, 9.6 + 0.1 * i, -4 + 1.4 * i, long, 1, 2, "quill", (0, -(4 + 9 * i) * s, 0), (15 * s, 10, -3 + 1.2 * i))
        m.bone("wings_stump", "body", (0, 10, -1), "quill")
        for x in (-1, 1):
            m.box("wings_stump", 4 * x, 9, -2, 2, 2, 2)
        m.bone("tail", "body", (0, 9, 5), "quill")
        for x in (-1, 1):
            m.box("tail", 1.2 * x, 8.6, 5, 2, 1, 9, None, (0, 14 * x, 0), (0.6 * x, 9, 5))
            m.box("tail", 0.8 * x, 8.8, 5, 2, 1, 5, "back", (0, 6 * x, 0), (0.6 * x, 9, 5))
        for s, n in ((1, "left"), (-1, "right")):
            leg = m.bone(f"{n}_leg", "body", (1.5 * s, 6, 1), "leg")
            m.box(leg, 1.5 * s, 4.4, 0, 2, 2, 2, "breast")
            m.box(leg, 1.5 * s, 3, 0.5, 1, 2, 1)
            for a in (-1, 0, 1):
                m.box(leg, 1.5 * s, 2.6, -1.4, 1, 1, 2, None, (18, 30 * a, 0), (1.5 * s, 3, 1))


FAMILIES = {"ember_moth": EmberMoth, "gleaner": Gleaner, "ash_kite": AshKite, "flitterfang": Flitterfang, "gale_rider": GaleRider}
