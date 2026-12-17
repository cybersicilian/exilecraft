"""Metal that walks: what the Foundry poured (Cast Husk, Pourer, Mouldmaker, Drop Hammer) and the Artificers' automata."""
from __future__ import annotations

import math

from .kit import Look, Mob, arms2, biped_walk, both, legs2, loop, move, once, scale, step, turn, wave


class CastHusk:
    """A hollow casting, its seams never dressed: flash along the edges, sprue stubs on the crown, fire behind the eyes."""
    BOUNDS = (2, 2.3)
    FORMS = {"cast_husk": {"iron": Look("6c6e78", "riveted_iron", calm=0.8), "dark": Look("3c3e48", "slag_crust"), "plate": Look("a4623c", "riveted_iron"),
                           "flash": Look("b8bcc4", "cast_iron", calm=0.6), "fire": Look("ff8c38", "ember", True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 12, 0), "iron")
        m.box("body", 0, 11, -2, 7, 3, 4, "dark")
        m.box("body", 0, 14, -2.5, 9, 8, 5)
        m.box("body", 0, 13.6, -0.5, 10, 9, 1, "flash")           # the mould line, all round
        m.box("body", 0, 15, -2.8, 4, 4, 1, "fire")               # a cold shut: fire shows through
        m.box("body", -1, 15.6, -3, 1, 4, 1, "dark", (0, 0, 20))
        m.box("body", 1.4, 15, -3, 1, 4, 1, "dark", (0, 0, -14))
        m.bone("plate", "body", (0, 17, 0), "plate")
        for z, rx in ((-3.8, -5), (2.8, 5)):
            m.box("plate", 0, 14, z, 9, 8, 1, None, (rx, 0, 0), (0, 22, z))
            m.box("plate", 0, 12.4, z, 5, 3, 1, None, (rx, 0, 0), (0, 22, z))
            for x in (-3.5, 3.5):
                for y in (14.6, 20):
                    m.box("plate", x, y, z + (-0.6 if z < 0 else 0.6), 1, 1, 1, "flash", (rx, 0, 0), (0, 22, z))
        for x in (-1, 1):
            m.box("plate", 3.6 * x, 21.6, -3.4, 2, 1, 7)          # straps over the shoulders
        m.bone("head", "body", (0, 22, 0), "iron")
        m.box("head", 0, 22, -3, 6, 6, 6)
        m.box("head", 0, 21.6, -0.5, 7, 7, 1, "flash")
        m.box("head", 0, 22.4, -3.6, 4, 2, 1, "dark")
        for x in (-1, 0, 1):
            m.box("head", 1.3 * x, 22.4, -4, 1, 2, 1, "flash")    # a grille for a mouth
        m.box("head", 0, 26.4, -3.8, 6, 1, 2, "dark")
        m.box("head", 0, 28, -1, 2, 3, 2, "flash")                # the sprue
        m.box("head", 2, 28, 0.4, 1, 2, 1, "flash", (0, 0, -16))
        m.bone("eyes", "head", (0, 25, -3), "fire")
        for x in (-1, 1):
            m.box("eyes", 1.5 * x, 25, -3.5, 2, 1, 1)
        m.bone("arms", "body", (0, 21, 0), "iron")
        arms2(m, "arms", (6, 20.5, 0), (6.4, 16, 0.4), (6.4, 12, -1), (3, 3), "iron", "dark", "iron", (4, 4, 4), 0)
        for s, n in ((-1, "l"), (1, "r")):
            m.box(f"arm_{n}", 6.2 * s, 19.6, -2.5, 4, 3, 5, "iron", (0, 0, -10 * s))
            m.box(f"arm_{n}", 7.6 * s, 18, -0.5, 1, 4, 1, "flash")
            m.box(f"arm_{n}_low", 6.4 * s, 8.4, -2, 3, 1, 3, "dark")
        m.bone("legs", "body", (0, 12, 0), "iron")
        legs2(m, "legs", (2.4, 12, 0), (4, 3), "dark", "iron", "iron", (4, 2, 6))

    CLIPS = {
        "idle": loop(4.0, head=wave(4.0, 1, 5), arm_l=wave(4.0, 0, 2), arm_r=wave(4.0, 0, 2, 0.5)),
        "walk": loop(1.0, **biped_walk(1.0, 20, 14, 24, 3)),
        "clang": once(0.3, body=turn((0, [0, 0, 0]), (0.1, [-10, 0, 0]), (0.3, [0, 0, 0]))),
        "dent": once(0.5, body=turn((0, [0, 0, 0]), (0.15, [15, 0, 0]), (0.5, [0, 0, 0])), plate=move((0, [0, 0, 0]), (0.5, [0, -6, 0]))),
    }


class Pourer:
    """A crucible on legs, its belly white-hot under a lip of slag, one arm grown into a long ladle."""
    BOUNDS = (2.5, 1.8)
    FORMS = {"pourer": {"iron": Look("5c5658", "slag_crust"), "furnace_brick": Look("94583c", "brick", calm=0.8), "melt": Look("ffb040", "ember", True),
                        "band": Look("8c8890", "riveted_iron"), "dark": Look("342f32", "slag_crust"), "eye": Look("ffe890", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 9, 0), "furnace_brick")
        m.box("body", 0, 8, -3.5, 7, 2, 7, "iron")
        m.box("body", 0, 10, -4, 9, 6, 8)
        m.box("body", 0, 12, -4.4, 10, 1, 9, "band")
        m.box("body", 0, 16, -4.5, 10, 2, 9, "iron")              # the lip
        m.box("body", 0, 17.4, -3.5, 8, 1, 7, "melt")
        m.box("body", 0, 10.4, -4.6, 3, 1, 1, "melt")             # the tap hole, weeping
        m.box("body", 0, 8, -4.6, 1, 3, 1, "melt")
        for x, h in ((-4, 3), (3, 4)):
            m.box("body", x, 16.5 - h, -5, 2, h, 1, "dark")       # dribbles of slag
        m.bone("head", "body", (0, 18, 0), "iron")
        m.box("head", 0, 18, 0, 6, 5, 4)
        m.box("head", 0, 22.4, -1.4, 7, 1, 6, "band")             # a furnaceman's brim
        m.box("head", 0, 23, 0, 4, 2, 3, "iron")
        m.box("head", 0, 19, -0.8, 5, 2, 1, "dark")
        m.bone("eyes", "head", (0, 20, -3), "eye")
        for x in (-1, 1):
            m.box("eyes", 1.4 * x, 20.4, -0.8, 1, 1, 1)
        m.bone("ladle", "body", (5, 16, -2), "iron")
        m.box("ladle", 6, 14, -3.5, 3, 4, 4)                      # the shoulder it grew from
        m.box("ladle", 6, 15, -11, 2, 2, 8, "band")
        m.box("ladle", 6, 13.4, -16, 5, 4, 5, "dark")
        m.box("ladle", 6, 13, -15.5, 4, 1, 4, "dark")
        m.box("ladle", 6, 16.8, -15.4, 4, 1, 4, "melt")
        m.box("ladle", 3.6, 16, -14.4, 1, 1, 2, "band")           # its spout
        m.bone("ladle_stump", "body", (5, 16, -2), "melt")
        m.box("ladle_stump", 6, 14.6, -3, 2, 3, 3)
        m.bone("arm", "body", (-5, 17, 0), "iron")
        m.limb("arm", [(-5.5, 16, 0), (-7, 12.5, 0.4)], [3])
        fore = m.bone("arm_low", "arm", (-7, 12.5, 0.4), "band")
        m.limb(fore, [(-7, 12.5, 0.4), (-7, 9.5, -2)], [3])
        m.box(fore, -7, 7, -4, 4, 3, 4, "iron")
        m.bone("legs", "body", (0, 9, 0), "iron")
        legs2(m, "legs", (2.6, 9, 0), (3, 3), "dark", "iron", "band", (4, 2, 6), 0.8)

    CLIPS = {
        "idle": loop(3.0, ladle=wave(3.0, 0, 3), head=wave(3.0, 1, 6)),
        "walk": loop(0.8, **both(step(0.8, 24, 28, 0.0, "leg_l_low", "leg_l"), step(0.8, 24, 28, 0.5, "leg_r_low", "leg_r"), {
            "arm": wave(0.8, 0, 16, 0.25), "body": wave(0.8, 2, 3)})),
        "raise": once(1.25, ladle=turn((0, [0, 0, 0]), (0.5, [-50, 0, 0]), (1.25, [-50, 0, 0]))),
        "pour": once(0.5, ladle=turn((0, [-50, 0, 0]), (0.2, [20, 0, 90]), (0.5, [0, 0, 0]))),
    }


class Mouldmaker:
    """A great slab of a labourer packed in sand and clay, carrying before it the two-part flask it casts its Husks in."""
    BOUNDS = (2.5, 2.4)
    FORMS = {"mouldmaker": {"clay": Look("8c7c68", "packed_earth", calm=0.8), "dark": Look("54483e", "worn_leather"), "iron": Look("6c6a70", "riveted_iron"),
                            "sand": Look("c8a870", "packed_earth", calm=0.7), "print": Look("5c4630", "packed_earth"), "wood": Look("8c5c34", "oak_grain"),
                            "eye": Look("ffc850", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 10, 0), "clay")
        m.box("body", 0, 9, -3, 9, 4, 6, "dark")
        m.box("body", 0, 13, -3.5, 12, 8, 7)
        m.box("body", 0, 19, -2, 14, 4, 6)
        m.box("body", 0, 22, 0, 8, 2, 4)
        m.box("body", 0, 4, -3.6, 7, 6, 1, "dark", (-6, 0, 0), (0, 10, -3))  # the leather apron
        for x in (-1, 1):
            m.box("body", 4 * x, 14, 3, 2, 9, 1, "dark")          # its straps
        m.rod("body", (-4, 12, 4.4), (4.6, 20, 4.4), 1, 1, "wood")  # a rammer across the back
        m.box("body", 5, 19.6, 3.4, 3, 3, 2, "iron", (0, 0, 43))
        m.bone("head", "body", (0, 22, 0), "clay")
        m.box("head", 0, 21.6, -4.5, 6, 5, 5)
        m.box("head", 0, 25, -5, 7, 2, 5, "dark")
        m.box("head", 0, 21.4, -5, 4, 2, 1, "sand")
        for x in (-1, 1):
            m.box("head", 3.4 * x, 22.6, -3, 1, 2, 2, "iron")
        m.bone("eyes", "head", (0, 24, -3), "eye")
        for x in (-1, 1):
            m.box("eyes", 1.5 * x, 23.6, -5.1, 1, 1, 1)
        m.bone("mould", "body", (0, 15, -3), "iron")
        m.box("mould", 0, 10.5, -8, 11, 9, 1)
        m.box("mould", 0, 11.5, -8.6, 9, 7, 1, "sand")
        for x, y, w, h in ((0, 16.4, 2, 2), (0, 13.2, 3, 3), (-2.2, 14, 1, 3), (2.2, 14, 1, 3), (-0.9, 11.6, 1, 2), (0.9, 11.6, 1, 2)):
            m.box("mould", x, y, -9, w, h, 1, "print")            # the print of a Husk in the sand
        m.box("mould", 0, 11, -7.2, 10, 8, 3, "wood")
        for x in (-1, 1):
            m.box("mould", 5.8 * x, 14, -7.6, 1, 2, 3)            # trunnions
        m.box("mould", 0, 19.4, -7.6, 2, 1, 2, "sand")
        m.bone("mould_stump", "body", (0, 15, -3), "wood")
        m.box("mould_stump", 0, 13, -4.6, 4, 4, 1)
        m.bone("arms", "body", (0, 20, 0), "clay")
        arms2(m, "arms", (7.6, 20.5, 0), (8.6, 14.5, 0.6), (7.8, 12.5, -4.6), (4, 4), "clay", "clay", "dark", (3, 4, 4), 0)
        for s, n in ((-1, "l"), (1, "r")):
            m.box(f"arm_{n}", 7.8 * s, 19, -2.5, 5, 3, 5, "iron", (0, 0, -12 * s))
        m.bone("legs", "body", (0, 10, 0), "dark")
        legs2(m, "legs", (3, 10, 0), (4, 4), "dark", "clay", "iron", (5, 2, 6), 0.6)

    CLIPS = {
        "idle": loop(4.0, head=wave(4.0, 1, 5), body=wave(2.0, 0, 1)),
        "walk": loop(1.2, **{k: v for k, v in biped_walk(1.2, 20, 0, 26, 3).items() if not k.startswith("arm")}),
        "pack": once(4.0, body=turn((0, [0, 0, 0]), (0.6, [35, 0, 0]), (4.0, [35, 0, 0])), mould=move((0, [0, 0, 0]), (0.6, [0, -3, 0]), (4.0, [0, -3, 0])),
                     arm_l=turn((0.6, [0, 0, 0]), (1.1, [-18, 0, 0]), (1.6, [0, 0, 0]), (2.1, [-18, 0, 0]), (2.6, [0, 0, 0]), (3.1, [-18, 0, 0]), (3.6, [0, 0, 0])),
                     arm_r=turn((0.6, [-18, 0, 0]), (1.1, [0, 0, 0]), (1.6, [-18, 0, 0]), (2.1, [0, 0, 0]), (2.6, [-18, 0, 0]), (3.1, [0, 0, 0]), (3.6, [0, 0, 0]))),
        "stand": once(0.6, body=turn((0, [35, 0, 0]), (0.6, [0, 0, 0])), arms=turn((0, [0, 0, 0]), (0.3, [-120, 0, 0]), (0.6, [0, 0, 0]))),
    }


class DropHammer:
    """The forge's own hammer, up and walking: a tup of steel sliding between two guides on a squat four-footed bed."""
    BOUNDS = (2.2, 2.4)
    FORMS = {"drop_hammer": {"steel": Look("848893", "riveted_iron", calm=0.8), "dark": Look("3c3c46", "slag_crust"), "guide": Look("5c6070", "cast_iron", calm=0.8),
                             "face": Look("c4c8d0", "cast_iron", calm=0.6), "brass": Look("b48a44", "gilt_brass", calm=0.8), "fire": Look("ff7c2c", "ember", True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 8, 0), "dark")
        m.box("body", 0, 7, -4, 12, 3, 9)
        m.box("body", 0, 10, -3, 8, 1, 7, "guide")                # the anvil bed
        m.box("body", 0, 8, -4.6, 5, 1, 1, "fire")                # coals under it
        for x in (-1, 1):
            m.box("body", 6.5 * x, 8, 0, 2, 20, 3, "guide")       # the guides
            m.box("body", 6.5 * x, 8, -1, 3, 3, 5, "dark")
            m.box("body", 6.5 * x, 27.4, -0.5, 3, 2, 4, "brass")
        m.box("body", 0, 27, 0.4, 12, 2, 2, "dark")               # the head beam
        m.box("body", 0, 28.6, -0.4, 4, 2, 4, "brass")
        m.bone("ram", "body", (0, 12, 0), "steel")
        m.box("ram", 0, 14, -4.5, 10, 8, 10)
        m.box("ram", 0, 12, -3.5, 8, 2, 8, "face")                # the striking face
        m.box("ram", 0, 22, -2.5, 8, 2, 6, "dark")
        m.box("ram", 0, 15, -5, 11, 2, 10, "dark")                # a shrunk-on band
        m.box("ram", 0, 19.6, -5.6, 9, 1, 3, "dark", (10, 0, 0))  # a brow
        for x in (-1, 1):
            m.box("ram", 4 * x, 20.6, -5, 1, 1, 1, "face")
            m.box("ram", 5.2 * x, 17.5, 0, 1, 3, 3, "brass")      # shoes that run in the guides
        m.box("ram", 0, 24, 0, 2, 3, 2, "guide")                  # the rod
        m.bone("ram_stump", "body", (0, 12, 0), "dark")
        m.box("ram_stump", 0, 11, -3, 6, 3, 6)
        m.bone("eyes", "ram", (0, 18, -5), "fire")
        for x in (-1, 1):
            m.box("eyes", 2.5 * x, 17.6, -5.2, 3, 1, 1)
        m.bone("legs", "body", (0, 8, 0), "dark")
        for s, side in ((-1, "l"), (1, "r")):
            for z, row in ((-3, "f"), (4, "b")):
                leg = m.bone(f"leg_{row}{side}", "legs", (5 * s, 8, z), "guide")
                m.limb(leg, [(5 * s, 8, z), (7 * s, 5, z * 1.3)], [3])
                shin = m.bone(leg + "_low", leg, (7 * s, 5, z * 1.3), "dark")
                m.limb(shin, [(7 * s, 5, z * 1.3), (7 * s, 1, z * 1.3)], [3])
                m.box(shin, 7 * s, 0, z * 1.3 - 2.5, 5, 2, 5, "steel")

    CLIPS = {
        "idle": loop(3.0, ram=wave(3.0, 1, 0.5, 0.25, 0.5, "position")),
        "walk": loop(1.2, **both(*(step(1.2, 16, 22, p, leg + "_low", leg) for leg, p in (("leg_fl", 0.0), ("leg_fr", 0.5), ("leg_bl", 0.5), ("leg_br", 0.0))),
                                {"body": wave(1.2, 2, 2), "ram": wave(0.6, 1, 0.4, 0, 0.4, "position")})),
        "rear": once(1.5, ram=move((0, [0, 0, 0]), (0.6, [0, 3, 0]), (1.5, [0, 3, 0]))),
        "slam": once(1.0, ram=move((0, [0, 3, 0]), (0.8, [0, 3, 0]), (0.9, [0, -1, 0]), (1.0, [0, -1, 0])),
                     body=move((0.8, [0, 0, 0]), (0.9, [0, -1.5, 0]), (1.0, [0, 0, 0]))),
    }


def ring(m: Mob, bone: str, y: float, radius: float, size: tuple[float, float, float], n: int, role: str, spin: float = 0.0) -> None:
    """``n`` boxes stood round the body at ``y``."""
    for i in range(n):
        m.box(bone, 0, y, -radius - size[2] / 2, *size, role, (0, 360 * i / n + spin, 0), (0, y, 0))


class Vigilator:
    """The Artificers' wardens, clockwork in brass. Winder: a beetle of a thing that is mostly key. Watchlamp: a tall
    tripod under one great lens. Usher: a footman of green copper with a bell for a breastplate and padded hands. Doorward:
    two door leaves walking, with a Resonance cell on its back."""
    BOUNDS = (2.5, 2.5)
    FORMS = {
        "winder": {"brass": Look("d4a44c", "gilt_brass"), "dark": Look("7c5a2c", "gilt_brass"), "steel": Look("a8b0bc", "cast_iron", calm=0.7),
                   "trim": Look("f0cc78", "gilt_brass", calm=0.6), "eye": Look("90f0d8", glow=True), "spring": Look("5c6478", "cast_iron")},
        "watchlamp": {"brass": Look("a48040", "gilt_brass"), "dark": Look("54432c", "gilt_brass"), "steel": Look("78808c", "cast_iron", calm=0.7),
                      "trim": Look("d8b464", "gilt_brass", calm=0.6), "eye": Look("f4ffd0", glow=True), "spring": Look("3c404c", "cast_iron")},
        "usher": {"brass": Look("5c9c84", "verdigris", calm=0.8), "dark": Look("34564c", "verdigris"), "steel": Look("c09048", "gilt_brass", calm=0.8),
                  "trim": Look("e8c06c", "gilt_brass", calm=0.6), "eye": Look("ffe890", glow=True), "spring": Look("8c3c34", "felted_wool")},
        "doorward": {"brass": Look("8c744a", "gilt_brass"), "dark": Look("423c38", "riveted_iron"), "steel": Look("645c54", "riveted_iron", calm=0.8),
                     "trim": Look("c8a050", "gilt_brass", calm=0.6), "eye": Look("80d8ff", glow=True), "spring": Look("2c2c34", "cast_iron")}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        {"winder": Vigilator.winder, "watchlamp": Vigilator.watchlamp, "usher": Vigilator.usher, "doorward": Vigilator.doorward}[form](m)

    @staticmethod
    def winder(m: Mob) -> None:
        m.bone("body", "root", (0, 8, 0), "brass")
        m.box("body", 0, 6, -5, 9, 6, 10)
        m.box("body", 0, 7, -6, 7, 5, 12)
        m.box("body", 0, 12, -4, 7, 2, 8, "brass")
        m.box("body", 0, 8, -4, 10, 2, 8, "trim")
        m.box("body", 0, 5, -4, 7, 1, 8, "dark")
        for x in (-1, 1):
            for z in (-3, 2):
                m.box("body", 5 * x, 10, z, 1, 1, 1, "steel")
        m.box("body", 0, 13.6, -1, 3, 1, 3, "dark")               # the key's boss
        m.bone("head", "body", (0, 10, -6), "dark")
        m.box("head", 0, 7, -10, 6, 5, 4, "brass")
        m.box("head", 0, 12, -9, 4, 1, 3, "trim")
        for x in (-1, 1):
            m.box("head", 1.7 * x, 8.4, -10.8, 3, 3, 1, "trim")
            m.box("head", 1.7 * x, 9, -11.2, 2, 2, 1, "eye")
            m.rod("head", (2 * x, 12, -8), (3.6 * x, 15.5, -10), 1, 1, "steel")
        m.bone("key", "body", (0, 14, 0.5), "steel")
        m.box("key", 0, 14, 0, 2, 5, 2)
        m.box("key", 0, 16, 0, 4, 1, 2, "dark")
        for x in (-1, 1):                                         # a butterfly key: two round wings, pierced
            m.box("key", 2 * x, 18, 0, 2, 4, 1)
            m.box("key", 4 * x, 17, 0, 3, 2, 1)
            m.box("key", 4 * x, 21, 0, 3, 2, 1)
            m.box("key", 6 * x, 18, 0, 2, 4, 1)
        m.bone("key_stump", "body", (0, 14, 0.5), "dark")
        m.box("key_stump", 0, 14, 0, 2, 2, 2)
        m.bone("legs", "root", (0, 6, 0), "steel")
        for s, side in ((-1, "l"), (1, "r")):
            for i, z in enumerate((-4, 0, 4)):
                leg = m.bone(f"leg_{side}{i + 1}", "legs", (4 * s, 7, z), "steel")
                m.limb(leg, [(4 * s, 7, z), (7.5 * s, 8, z * 1.3), (8.5 * s, 0.6, z * 1.5)], [2, 1])
                m.box(leg, 7.5 * s, 7, z * 1.3 - 1, 2, 2, 2, "trim")

    @staticmethod
    def watchlamp(m: Mob) -> None:
        m.bone("body", "root", (0, 12, 0), "brass")
        m.box("body", 0, 8, -2.5, 5, 3, 5, "dark")
        m.box("body", 0, 11, -2, 4, 5, 4, "spring")
        for y in (11.5, 13.2, 14.9):
            m.box("body", 0, y, -2.5, 5, 1, 5, "steel")           # a coil about the column
        m.box("body", 0, 16, -2.5, 5, 2, 5)
        m.box("body", 0, 9, -3, 6, 1, 6, "trim")
        m.bone("head", "body", (0, 18, 0), "brass")
        m.box("head", 0, 18, -3.5, 8, 7, 7)
        m.box("head", 0, 19, 3, 6, 5, 2, "dark")
        m.box("head", 0, 25, -4.4, 9, 1, 9, "trim")
        m.box("head", 0, 26, -2.5, 5, 2, 5)
        m.box("head", 0, 28, -1, 2, 2, 2, "trim")
        for x in (-1, 1):
            m.box("head", 4.4 * x, 20, -1.5, 1, 3, 3, "steel")
            m.box("head", 4.6 * x, 18.4, -7, 1, 7, 4, "dark", (0, 18 * x, 0), (4 * x, 21, -3.5))  # the shutters
        m.bone("lamp", "head", (0, 21.5, -3.5), "eye")
        m.box("lamp", 0, 19, -5, 5, 5, 2)
        m.box("lamp", 0, 20, -5.6, 3, 3, 1)
        m.box("lamp", 0, 18.6, -4.4, 6, 6, 1, "trim")
        m.bone("lamp_stump", "head", (0, 21.5, -3.5), "spring")
        m.box("lamp_stump", 0, 20, -4.2, 3, 3, 1)
        m.bone("legs", "root", (0, 9, 0), "steel")
        for i, a in enumerate((0, 120, 240)):
            x, z = math.sin(math.radians(a)), math.cos(math.radians(a))
            leg = m.bone(f"leg_{i + 1}", "legs", (2 * x, 9, 2 * z), "brass")
            m.limb(leg, [(2 * x, 9, 2 * z), (5 * x, 8, 5 * z)], [2])
            m.limb(leg, [(5 * x, 8.6, 5 * z), (6.5 * x, 1, 6.5 * z)], [2], "steel")
            m.box(leg, 6.5 * x, 0, 6.5 * z - 1.5, 3, 1, 3, "dark")

    @staticmethod
    def usher(m: Mob) -> None:
        m.bone("body", "root", (0, 12, 0), "brass")
        m.box("body", 0, 8, -2, 6, 3, 4, "dark")
        m.box("body", 0, 11, -3, 8, 7, 6)
        m.box("body", 0, 10.4, -3.4, 7, 1, 7, "trim")
        m.box("body", 0, 17, -2.5, 10, 2, 5, "steel")
        for x in (-1, 1):
            m.box("body", 2.4 * x, 3, 1.6, 4, 8, 1, "brass", (10, 0, -5 * x), (0, 11, 2))  # coat tails
            m.box("body", 2.4 * x, 12, -3.5, 1, 1, 1, "trim")
            m.box("body", 2.4 * x, 15, -3.5, 1, 1, 1, "trim")
            m.box("body", 5 * x, 18.6, -2, 3, 1, 4, "trim", (0, 0, -8 * x))  # epaulettes
        m.bone("head", "body", (0, 19, 0), "steel")
        m.box("head", 0, 19, -2.5, 5, 5, 5)
        m.box("head", 0, 18.8, -1, 3, 1, 3, "dark")
        m.box("head", 0, 20, -3, 3, 1, 1, "dark")
        m.box("head", 0, 23.6, -3.4, 6, 1, 7, "brass")
        m.box("head", 0, 24.4, -2, 5, 3, 4, "brass")              # a doorman's cap
        m.box("head", 0, 24.4, -2.4, 2, 2, 1, "trim")
        for x in (-1, 1):
            m.box("head", 1.2 * x, 21.6, -3, 1, 1, 1, "eye")
        m.bone("bell", "body", (0, 16.5, -3), "trim")
        m.box("bell", 0, 14, -5.4, 3, 2, 3)
        m.box("bell", 0, 13, -6, 4, 1, 4)
        m.box("bell", 0, 16, -4.6, 1, 1, 1, "dark")
        m.box("bell", 0, 12.2, -4.6, 1, 1, 1, "dark")
        m.bone("arm", "body", (0, 17, 0), "steel")
        arms2(m, "arm", (6, 17, 0), (7, 12.6, 0.4), (6.6, 8.6, -1.4), (3, 2), "steel", "dark", "spring", (3, 4, 5), 0)
        for s, n in ((-1, "l"), (1, "r")):
            m.box(f"arm_{n}_low", 6.8 * s, 10, -1.8, 3, 1, 3, "trim")
            for z in (-3.4, -1.4, 0.6):
                m.box(f"arm_{n}_low", 6 * s, 3.6, z - 0.4, 1, 2, 1, "steel", (0, 0, 12 * s))
        m.bone("arm_stump", "body", (0, 17, 0), "dark")
        for x in (-1, 1):
            m.box("arm_stump", 5.6 * x, 16, -1, 2, 2, 2)
        m.bone("legs", "root", (0, 8, 0), "brass")
        legs2(m, "legs", (2, 9, 0), (2, 2), "dark", "steel", "brass", (3, 1, 5))

    @staticmethod
    def doorward(m: Mob) -> None:
        m.bone("body", "root", (0, 12, 0), "dark")
        m.box("body", 0, 8, -2.5, 8, 3, 6, "brass")
        m.box("body", 0, 11, -3, 9, 8, 7)
        m.box("body", 0, 18, -2.5, 12, 2, 6, "brass")
        for x in (-1, 1):
            m.box("body", 3 * x, 12, 4, 1, 6, 1, "trim")          # the cage about its cell
        m.box("body", 0, 15.6, 4, 6, 1, 1, "trim")
        m.box("body", 0, 10, 4, 6, 1, 2, "trim")
        m.bone("head", "body", (0, 19, 0), "brass")
        m.box("head", 0, 19, -3, 5, 4, 5)
        m.box("head", 0, 22.4, -3.5, 6, 1, 6, "trim")
        m.box("head", 0, 20.6, -3.6, 4, 1, 1, "eye")
        m.bone("plate", "body", (0, 13, -3), "steel")
        for s in (-1, 1):                                         # two leaves of a door, hung a little open
            m.box("plate", 3.6 * s, 5, -5.6, 7, 15, 2, None, (0, -7 * s, 0), (0, 13, -5))
            m.box("plate", 3.6 * s, 7, -6.2, 5, 5, 1, "dark", (0, -7 * s, 0), (0, 13, -5))
            m.box("plate", 3.6 * s, 13, -6.2, 5, 5, 1, "dark", (0, -7 * s, 0), (0, 13, -5))
            m.box("plate", 6.4 * s, 6, -5, 2, 2, 3, "trim")       # hinges
            m.box("plate", 6.4 * s, 16, -5, 2, 2, 3, "trim")
            m.box("plate", 1 * s, 11.4, -6.6, 1, 2, 1, "trim", (0, -7 * s, 0), (0, 13, -5))  # handles
            m.box("plate", 3.6 * s, 20, -5.4, 5, 1, 2, "brass", (0, -7 * s, 0), (0, 13, -5))
        m.bone("arm", "body", (0, 17, 0), "brass")
        arms2(m, "arm", (7, 17, 0.5), (8.6, 12, 1.4), (8.2, 10, -3), (3, 3), "brass", "dark", "steel", (3, 3, 4), 0)
        m.bone("cell", "body", (0, 11, 3), "eye")
        m.box("cell", 0, 11, 4, 3, 5, 3)
        m.box("cell", 0, 11.6, 5, 2, 3, 3)
        m.bone("cell_stump", "body", (0, 11, 3), "spring")
        m.box("cell_stump", 0, 12, 4, 2, 2, 1)
        m.bone("legs", "root", (0, 8, 0), "dark")
        legs2(m, "legs", (3, 9, 0.5), (4, 3), "brass", "dark", "steel", (4, 2, 6))

    _walk = both(step(0.6, 24, 24, 0.0, "leg_l_low", "leg_l"), step(0.6, 24, 24, 0.5, "leg_r_low", "leg_r"), {
        **{f"leg_{n}": wave(0.6, 1, 14, p) for n, p in (("l1", 0), ("r1", 0), ("l2", 0.5), ("r2", 0.5), ("l3", 0), ("r3", 0))},
        **{f"leg_{i}": wave(0.6, 0, 12, i / 3) for i in (1, 2, 3)},
        "arm_l": wave(0.6, 0, 10, 0.25), "arm_r": wave(0.6, 0, 10, 0.75), "body": wave(0.6, 2, 2)})
    CLIPS = {
        "idle": loop(2.0, head=wave(2.0, 1, 6), key=turn((0, [0, 0, 0]), (2.0, [0, 360, 0]))),
        "walk": loop(0.6, **_walk, key=turn((0, [0, 0, 0]), (0.6, [0, 360, 0]))),
        # Cold: slumped where it was left, head down, nothing turning.
        "cold": loop(2.0, head=turn((0, [28, 0, 0]), (2.0, [28, 0, 0])), body=turn((0, [6, 0, 0]), (2.0, [6, 0, 0]))),
        # Two seconds of shudder as the spring takes up (WardenEntity.WAKE_TICKS).
        "wake": once(2.0, head=turn((0, [28, 0, 0]), (1.2, [20, 0, 0]), (2.0, [0, 0, 0])),
                     body=turn((0, [6, 0, 3]), (0.25, [6, 0, -3]), (0.5, [5, 0, 3]), (0.75, [5, 0, -3]), (1.0, [4, 0, 3]), (1.25, [3, 0, -3]),
                               (1.5, [2, 0, 2]), (1.75, [1, 0, -2]), (2.0, [0, 0, 0]))),
        # Winder: bows to the sleeper and turns its key (WinderWind.WIND), then springs back.
        "tick": once(1.5, body=turn((0, [0, 0, 0]), (0.3, [14, 0, 0]), (1.5, [14, 0, 0])), key=turn((0, [0, 0, 0]), (1.5, [0, 1080, 0]))),
        "wind": once(0.4, body=turn((0, [14, 0, 0]), (0.15, [-8, 0, 0]), (0.4, [0, 0, 0]))),
        # Watchlamp: its eye narrows on its mark for the whole count (WatchlampFix.FIX), then flares.
        "fix": once(2.0, head=turn((0, [0, 0, 0]), (0.3, [6, 0, 0]), (2.0, [6, 0, 0])), lamp=scale((0, [1, 1, 1]), (2.0, [0.6, 0.6, 1.6]))),
        "burn": once(0.5, lamp=scale((0, [0.6, 0.6, 1.6]), (0.1, [1.6, 1.6, 1]), (0.5, [1, 1, 1])), head=turn((0, [6, 0, 0]), (0.1, [-6, 0, 0]), (0.5, [0, 0, 0]))),
        # Usher: rings its bell once (UsherEject.RING), then its arms come forward and stay there.
        "ring": once(1.0, bell=turn((0, [0, 0, 0]), (0.15, [0, 0, 30]), (0.35, [0, 0, -30]), (0.55, [0, 0, 15]), (1.0, [0, 0, 0]))),
        "carry": once(1.0, arm=turn((0, [0, 0, 0]), (0.25, [-80, 0, 0]), (1.0, [-80, 0, 0]))),
        # Doorward: its leaves grind shut (DoorwardBar.GRIND), then it slams forward.
        "grind": once(1.25, plate=scale((0, [1, 1, 1]), (1.25, [1.15, 1.1, 1])), body=turn((0, [0, 0, 0]), (1.25, [-8, 0, 0]))),
        "slam": once(0.6, body=turn((0, [-8, 0, 0]), (0.15, [24, 0, 0]), (0.6, [0, 0, 0])), plate=move((0, [0, 0, 0]), (0.15, [0, 0, -4]), (0.6, [0, 0, 0]))),
    }


FAMILIES = {"cast_husk": CastHusk, "pourer": Pourer, "mouldmaker": Mouldmaker, "drop_hammer": DropHammer, "vigilator": Vigilator}
