"""Low bodies: the wall skinks, the mirejaws (toads, all mouth), the cinder court's salamanders and the Scoria Back."""
from __future__ import annotations

from .kit import FOUR, Look, Mob, both, loop, move, once, scale, sprawl, sprawl_walk, turn, wave


class WallSkink:
    """A flat lizard with splayed sucker toes. The Canyon Leaper is all haunch, with a frill of spines; the Gloom Skink is
    long and eyeless-dark, with a lit throat and glow along its flanks."""
    BOUNDS = (2.5, 1.5)
    FORMS = {
        "wall_skink": {"scale": Look("5f8468", "scales", calm=0.7), "band": Look("3a5a48", "scales"), "belly": Look("c8ccaa", calm=0.5),
                       "toe": Look("d6dcbc", calm=0.4), "throat": Look("a8bc8c", calm=0.5), "eye": Look("e8b838", calm=0.3),
                       "pupil": Look("1c1a18"), "spine": Look("7fa27c")},
        "canyon_leaper": {"scale": Look("b08a54", "scales", calm=0.7), "band": Look("8a4a2c", "scales"), "belly": Look("dcc498", calm=0.5),
                          "toe": Look("7a5638", calm=0.4), "throat": Look("d08a4c", calm=0.5), "eye": Look("58c0a8", calm=0.3),
                          "pupil": Look("1c1a18"), "spine": Look("c4622e")},
        "gloom_skink": {"scale": Look("35323c", "scales", calm=0.8), "band": Look("1f1d26", "scales"), "belly": Look("5a4c68", calm=0.5),
                        "toe": Look("8a6ca4", calm=0.4), "throat": Look("b060f0", glow=True), "eye": Look("d8a8ff", glow=True),
                        "pupil": Look("16121c"), "spine": Look("7c48b0", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        leaper, gloom = form == "canyon_leaper", form == "gloom_skink"
        m.bone("body", "root", (0, 4, 0), "scale")
        m.box("body", 0, 2, -7, 6, 4, 5)
        m.box("body", 0, 2, -3, 7, 4, 6)
        m.box("body", 0, 2, 2, 6, 4, 5)
        m.box("body", 0, 1.5, -6, 5, 1, 12, "belly")
        for z in (-5, -1, 3):
            m.box("body", 0, 5.4, z, 6 if z != -1 else 7, 1, 2, "band")
        if leaper:
            for z, h in ((-6, 3), (-4, 4), (-2, 4), (0, 3), (2, 3), (4, 2)):
                m.box("body", 0, 5, z, 1, h, 2, "spine", (-30, 0, 0))
        elif gloom:
            for x in (-1, 1):
                for z in (-5, -2, 1, 4):
                    m.box("body", 3.5 * x, 3.5, z, 1, 1, 1, "spine")  # lights along the flank
        else:
            m.box("body", 0, 6, -6, 2, 1, 11, "spine")
        m.bone("head", "body", (0, 4, -7), "scale")
        m.box("head", 0, 2.5, -10, 6, 4, 4)
        m.box("head", 0, 2.5, -13, 5, 3, 4)
        m.box("head", 0, 1.6, -12, 4, 1, 5, "belly")              # the lower jaw
        for x in (-1, 1):
            m.box("head", 3 * x, 4.5, -10, 2, 2, 2, "eye")
            m.box("head", 3.9 * x, 5, -10.2, 1, 1, 1, "pupil")
            if leaper:
                m.box("head", 3 * x, 4, -7, 1, 3, 4, "spine", (-20, 24 * x, 0))  # the frill
        m.bone("throat", "head", (0, 2, -9), "throat")
        m.box("throat", 0, 1, -11, 4, 1, 4)
        m.bone("tail", "body", (0, 4, 7), "scale")
        m.limb("tail", [(0, 4, 6), (0, 3.5, 11)], [4])
        m.bone("tail_mid", "tail", (0, 3.5, 11), "band")
        m.limb("tail_mid", [(0, 3.5, 11), (0, 2.5, 15)], [3])
        m.bone("tail_tip", "tail_mid", (0, 2.5, 15), "scale")
        m.limb("tail_tip", [(0, 2.5, 15), (0, 1.5, 19), (0, 1.5, 22 if gloom else 20)], [2, 1])
        m.bone("legs", "body", (0, 3, 0), "scale")
        for s, n in ((-1, "l"), (1, "r")):
            sprawl(m, "legs", f"leg_{n}1", (2.5 * s, 4, -5), (5.5 * s, 4.5, -5.5), (7 * s, 0, -6.5), (2, 2), "scale", "toe")
            if leaper:
                sprawl(m, "legs", f"leg_{n}2", (3 * s, 4, 4), (5.5 * s, 7, 1), (6 * s, 0, 5), (4, 2), "scale", "toe")
            else:
                sprawl(m, "legs", f"leg_{n}2", (2.5 * s, 4, 4), (5.5 * s, 5, 3), (7 * s, 0, 4.5), (3, 2), "scale", "toe")
        m.bone("legs_stump", "body", (0, 3, 0), "band")
        for s in (-1, 1):
            m.box("legs_stump", 3.5 * s, 2.5, -6, 1, 2, 2)
            m.box("legs_stump", 3.5 * s, 2.5, 4, 1, 2, 2)

    CLIPS = {
        "idle": loop(2.0, tail=wave(2.0, 1, 7), tail_mid=wave(2.0, 1, 10, 0.12), tail_tip=wave(2.0, 1, 14, 0.24),
                     throat=scale((0, [1, 1, 1]), (0.5, [1.1, 1.6, 1.1]), (1, [1, 1, 1]), (1.5, [1.1, 1.6, 1.1]), (2, [1, 1, 1]))),
        "walk": loop(0.4, **both(sprawl_walk(0.4, 26, 16, FOUR), {
            "body": wave(0.4, 1, 5), "head": wave(0.4, 1, -6), "tail": wave(0.4, 1, 12, 0.1), "tail_mid": wave(0.4, 1, 14, 0.2),
            "tail_tip": wave(0.4, 1, 18, 0.3)})),
        # Wall Skink: it hisses on the wall, then lets go.
        "hiss": once(0.5, head=turn((0, [0, 0, 0]), (0.2, [-20, 0, 0]), (0.5, [-20, 0, 0])),
                     throat=scale((0, [1, 1, 1]), (0.2, [1.2, 2, 1.2]), (0.5, [1.2, 2, 1.2]))),
        "drop": once(0.6, leg_l1=turn((0, [0, 0, 25]), (0.6, [0, 0, 0])), leg_r1=turn((0, [0, 0, -25]), (0.6, [0, 0, 0])),
                     leg_l2=turn((0, [0, 0, 25]), (0.6, [0, 0, 0])), leg_r2=turn((0, [0, 0, -25]), (0.6, [0, 0, 0]))),
        # Canyon Leaper: braces low against the rock, then springs.
        "brace": once(1.0, body=move((0, [0, 0, 0]), (0.4, [0, -1.5, 2]), (1.0, [0, -1.5, 2])),
                      tail=turn((0, [0, 0, 0]), (1.0, [25, 0, 0])), head=turn((0, [0, 0, 0]), (0.4, [-14, 0, 0]), (1.0, [-14, 0, 0]))),
        "spring": once(1.0, legs=turn((0, [-35, 0, 0]), (1.0, [0, 0, 0])), tail=turn((0, [25, 0, 0]), (0.2, [-15, 0, 0]), (1.0, [0, 0, 0])),
                       leg_l2_low=turn((0, [0, 0, -40]), (1.0, [0, 0, 0])), leg_r2_low=turn((0, [0, 0, 40]), (1.0, [0, 0, 0]))),
        # Gloom Skink: anchors and swells its throat, then whips the tongue out.
        "anchor": once(1.25, throat=scale((0, [1, 1, 1]), (0.6, [1.6, 2.4, 1.6]), (1.25, [1.8, 3, 1.8])),
                       head=turn((0, [0, 0, 0]), (0.6, [-15, 0, 0]), (1.25, [-15, 0, 0]))),
        "snare": once(0.75, head=turn((0, [-15, 0, 0]), (0.2, [10, 0, 0]), (0.75, [0, 0, 0])),
                      throat=scale((0, [1.8, 3, 1.8]), (0.3, [1, 1, 1]), (0.75, [1, 1, 1]))),
    }


class Mirejaw:
    """A squat mire toad, all mouth. Tadshoal: a tadpole just growing legs, with a fin for a tail. Gulpjaw: warts and a
    slack pink tongue. The Sump Matron: a heap of belly hung with weed, small toads' eggs on her back."""
    BOUNDS = (2, 1.5)
    FORMS = {
        "tadshoal": {"skin": Look("5c7c4a", calm=1.2), "back": Look("3c5834", calm=1.2), "belly": Look("b4c08c", calm=0.6),
                     "mouth": Look("7c3c44", calm=0.6), "tongue": Look("c87080", calm=0.5), "eye": Look("e8d060", glow=False, calm=0.2),
                     "pupil": Look("14180f"), "wart": Look("7c9a58")},
        "gulpjaw": {"skin": Look("6e7440", calm=1.3), "back": Look("484e2c", "turf", calm=0.8), "belly": Look("c0b888", calm=0.6),
                    "mouth": Look("742f38", calm=0.6), "tongue": Look("dc7c90", calm=0.5), "eye": Look("f0c040", calm=0.2),
                    "pupil": Look("14120c"), "wart": Look("98924c")},
        "sump_matron": {"skin": Look("46543c", calm=1.3), "back": Look("2e3a2c", "turf", calm=0.9), "belly": Look("c8bf98", calm=0.7),
                        "mouth": Look("5c2430", calm=0.6), "tongue": Look("b86474", calm=0.5), "eye": Look("f4d058", glow=True),
                        "pupil": Look("14120c"), "wart": Look("d89c60", calm=0.4)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        tad, matron = form == "tadshoal", form == "sump_matron"
        m.bone("body", "root", (0, 4, 0), "skin")
        m.box("body", 0, 2, -4, 10, 6, 6)
        m.box("body", 0, 1.5, 1, 11 if matron else 9, 6, 5)
        m.box("body", 0, 7, -3, 8, 2, 7, "back", (-8, 0, 0))
        if matron:
            m.box("body", 0, 8, -2, 7, 2, 5, "back")
            for x, y, z in ((-2, 9.5, -1), (0, 10, 1), (2, 9.5, -1), (3, 8.5, 2), (-3, 8.5, 2), (0, 9.6, -3)):
                m.box("body", x, y, z, 2, 2, 2, "wart", (0, 20 * x, 0))  # her spawn
            for x, z, h in ((-5.5, 0, 5), (5.5, 2, 6), (-5, 4, 4), (5, -2, 4)):
                m.box("body", x, 7 - h, z, 1, h + 1, 2, "back", (0, 0, 5 if x < 0 else -5))
        elif not tad:
            for x, y, z in ((-3, 8, 0), (2, 8.5, 2), (3, 8, -2), (-1, 8.6, 3), (-4.6, 5, 2), (4.6, 4, 0)):
                m.box("body", x, y, z, 1, 1, 1, "wart")
        m.bone("belly", "body", (0, 2, 1), "belly")
        m.box("belly", 0, 1, -3, 10 if matron else 8, 2, 8)
        m.bone("head", "body", (0, 6, -4), "skin")
        m.box("head", 0, 5, -10, 11, 3, 7)
        m.box("head", 0, 4.4, -9.5, 9, 1, 6, "mouth")
        m.box("head", 0, 8, -8, 7, 1, 5, "back")
        for x in (-1, 1):
            m.box("head", 1.5 * x, 6.5, -10.5, 1, 1, 1, "back")   # nostrils
        m.bone("eyes", "head", (0, 8, -6), "eye")
        for x in (-1, 1):
            m.box("eyes", 4 * x, 7.5, -8, 3, 3, 3, "skin")
            m.box("eyes", 4 * x, 8, -8.6, 2, 2, 1, "eye")
            m.box("eyes", 4 * x, 8, -9.1, 1, 2, 1, "pupil")
        m.bone("jaw", "head", (0, 4, -4), "belly")
        m.box("jaw", 0, 1.6, -10, 11, 2, 7)
        m.box("jaw", 0, 3, -9.5, 9, 1, 6, "mouth")
        for x in (-1, 1):
            m.box("jaw", 4.6 * x, 3.2, -9.7, 1, 1, 1, "wart")
        m.bone("tongue", "head", (0, 4, -9), "tongue")
        m.box("tongue", 0, 3.4, -13, 3, 1, 5)
        m.box("tongue", 0, 3, -14, 4, 2, 2)
        m.bone("tongue_stump", "head", (0, 4, -9), "tongue")
        m.box("tongue_stump", 0, 3.4, -10, 3, 1, 1)
        m.bone("legs", "body", (0, 2, 3), "skin")
        for s, n in ((-1, "l"), (1, "r")):
            if not tad:
                sprawl(m, "legs", f"leg_{n}1", (4 * s, 4, -2), (7 * s, 3.5, -3), (7 * s, 0, -5), (3, 2), "skin", "belly")
                sprawl(m, "legs", f"leg_{n}2", (4 * s, 4, 4), (8 * s, 5, 0), (8 * s, 0, 5), (4, 3), "skin", "belly")
            else:
                sprawl(m, "legs", f"leg_{n}2", (3.5 * s, 3, 4), (6 * s, 3, 3), (7 * s, 0, 5), (2, 1), "skin", "belly")
        if tad:
            m.bone("tail", "body", (0, 4, 6), "skin")
            m.limb("tail", [(0, 4, 5), (0, 4, 10)], [4], flat=1.0)
            m.box("tail", 0, 1.5, 7, 1, 7, 6, "back")
            m.bone("tail_tip", "tail", (0, 4, 12), "back")
            m.box("tail_tip", 0, 2, 12, 1, 5, 6)

    CLIPS = {
        "idle": loop(2.0, belly=scale((0, [1, 1, 1]), (1.0, [1.06, 1.3, 1.06]), (2.0, [1, 1, 1])), jaw=wave(2.0, 0, 2, 0, 2),
                     tail=wave(2.0, 1, 14), tail_tip=wave(2.0, 1, 20, 0.15)),
        "walk": loop(0.5, **both(sprawl_walk(0.5, 15, 18, FOUR), {
            "body": wave(0.25, 1, 0.6, 0, 0.4, "position"), "tail": wave(0.5, 1, 24), "tail_tip": wave(0.5, 1, 32, 0.15)})),
        # Tadshoal: snaps. Gulpjaw: gapes, then the tongue goes out. Sump Matron: gapes, then gulps.
        "snap": once(0.3, jaw=turn((0, [0, 0, 0]), (0.15, [25, 0, 0]), (0.3, [0, 0, 0])),
                     head=turn((0, [0, 0, 0]), (0.15, [-14, 0, 0]), (0.3, [0, 0, 0]))),
        "gape": once(0.75, jaw=turn((0, [0, 0, 0]), (0.25, [32, 0, 0]), (0.75, [32, 0, 0])),
                     head=turn((0, [0, 0, 0]), (0.25, [-16, 0, 0]), (0.75, [-16, 0, 0]))),
        "lash": once(0.4, tongue=scale((0, [1, 1, 1]), (0.1, [1, 1, 8]), (0.4, [1, 1, 1])), jaw=turn((0, [32, 0, 0]), (0.4, [0, 0, 0])),
                     head=turn((0, [-16, 0, 0]), (0.4, [0, 0, 0]))),
        "gulp": once(0.5, jaw=turn((0, [32, 0, 0]), (0.2, [0, 0, 0])), head=turn((0, [-16, 0, 0]), (0.2, [4, 0, 0]), (0.5, [0, 0, 0])),
                     belly=scale((0, [1, 1, 1]), (0.5, [1.2, 3, 1.2]))),
    }


class Salamander:
    """The cinder court. Emberling: a coal with legs, flame for a crest. Soot Chanter: a black cantor with a red bellows
    throat and a cowl of ash. Fire Eater: a crocodile of cooled crust, its mouth a furnace door."""
    BOUNDS = (2, 1)
    FORMS = {
        "emberling": {"skin": Look("c8602c", "charred_skin", calm=0.8), "crust": Look("5c2c20", "slag_crust"), "belly": Look("f0a848", calm=0.6),
                      "fire": Look("ffc040", "ember", True), "mouth": Look("ff9030", "ember", True), "eye": Look("fff0a0", glow=True),
                      "claw": Look("3a2420", "claw_horn"), "tooth": Look("f4dca0")},
        "soot_chanter": {"skin": Look("38343a", "charred_skin", calm=0.9), "crust": Look("201e24", "lump_charcoal"), "belly": Look("6a4a44", calm=0.6),
                         "fire": Look("8c8486", "soot_wool", calm=0.7), "mouth": Look("e84824", "ember", True), "eye": Look("ffb040", glow=True),
                         "claw": Look("8a8284", "claw_horn"), "tooth": Look("c8bcae")},
        "fire_eater": {"skin": Look("742c22", "charred_skin", calm=0.9), "crust": Look("352426", "slag_crust"), "belly": Look("a85030", calm=0.6),
                       "fire": Look("f47828", "ember", True), "mouth": Look("ffa840", "ember", True), "eye": Look("ffe890", glow=True),
                       "claw": Look("1e1618", "claw_horn"), "tooth": Look("e8cfa0", "claw_horn")}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        ember, chant, eater = (form == f for f in ("emberling", "soot_chanter", "fire_eater"))
        m.bone("body", "root", (0, 4, 0), "skin")
        m.box("body", 0, 2, -6, 6, 4, 6)
        m.box("body", 0, 2, 0, 7 if eater else 6, 4, 6)
        m.box("body", 0, 1.5, -5, 4, 1, 10, "belly")
        plates = ((-4, 5), (-1, 6), (2, 5)) if not ember else ((-2, 4),)
        for z, w in plates:
            m.box("body", 0, 5.2, z, w, 1, 3, "crust")
        if eater:
            for x in (-1, 1):
                for z in (-4, -1, 2, 5):
                    m.box("body", 2.5 * x, 6, z, 1, 2, 2, "crust", (-20, 0, -14 * x))
        m.bone("head", "body", (0, 4, -6), "skin")
        m.box("head", 0, 3, -10, 7 if eater else 6, 3, 5)
        if eater:
            m.box("head", 0, 3, -14, 6, 2, 5)
            m.box("head", 0, 5, -14, 3, 1, 2, "crust")
        else:
            m.box("head", 0, 3, -11, 5, 2, 2)
        m.box("head", 0, 5.5, -9, 5, 1, 3, "crust")
        front = -14 if eater else -11
        for x in (-1, 1):
            m.box("head", (2.5 if eater else 2) * x, 2.4, front, 1, 1, 1, "tooth")
            if eater:
                m.box("head", 2.6 * x, 2.4, -12, 1, 1, 1, "tooth")
        if chant:                                                 # the cowl: a hood of ash behind the brow
            m.box("head", 0, 5, -7, 8, 4, 2, "fire", (-18, 0, 0))
            for x in (-1, 1):
                m.box("head", 4 * x, 2, -8, 1, 5, 4, "fire", (0, 14 * x, 0))
        m.bone("eyes", "head", (0, 6, -9), "eye")
        for x in (-1, 1):
            m.box("eyes", 2.5 * x, 5.5, -9.5, 2, 2, 2, "skin")
            m.box("eyes", 3 * x, 6, -10, 1, 1, 1, "eye")
        m.bone("jaw", "head", (0, 3, -6), "skin")
        m.box("jaw", 0, 1.6, front + 0.5, 5, 1, -front - 6, None)
        m.box("jaw", 0, 2.3, front + 1, 3 if eater else 4, 1, -front - 7, "mouth")
        if eater:
            for x in (-1, 1):
                for z in (-13, -11, -9):
                    m.box("jaw", 2.4 * x, 2.4, z, 1, 1, 1, "tooth")
        m.bone("jaw_stump", "head", (0, 3, -6), "mouth")
        m.box("jaw_stump", 0, 2, -8, 4, 1, 2)
        m.bone("throat", "head", (0, 2, -8), "mouth")
        m.box("throat", 0, 1, -8.6, 4, 1, 3)
        m.bone("crest", "body", (0, 6, 0), "fire")
        if ember:
            for i, (z, h) in enumerate(((-6, 3), (-4, 5), (-2, 4), (0, 5), (2, 3), (4, 2))):
                m.box("crest", 0.6 * (-1) ** i, 5.5, z, 1 + i % 2, h, 2, None, (-26, 0, 0))
        else:
            for z, h in ((-5, 2), (-2, 3), (1, 3), (4, 2)):
                m.box("crest", 0, 6, z, 1, h, 2, None, (-34, 0, 0))
        m.bone("tail", "body", (0, 4, 6), "skin")
        m.limb("tail", [(0, 4, 5), (0, 3, 10)], [4])
        m.bone("tail_tip", "tail", (0, 3, 10), "skin")
        m.limb("tail_tip", [(0, 3, 10), (0, 1.5, 14), (0, 1.5, 17)], [3, 2 if not ember else 1], "skin")
        if ember:
            m.box("tail_tip", 0, 1.5, 15, 2, 3, 3, "fire", (-20, 0, 0))
        elif eater:
            for z in (7, 10, 13):
                m.box("tail" if z < 10 else "tail_tip", 0, 4.4 - (z - 7) * 0.35, z, 1, 2, 2, "crust", (-20, 0, 0))
        m.bone("legs", "body", (0, 3, 0), "skin")
        w = (3, 3) if eater else (2, 2)
        for s, n in ((-1, "l"), (1, "r")):
            sprawl(m, "legs", f"leg_{n}1", (2.5 * s, 4, -4), (5.5 * s, 4, -4), (6 * s, 0, -5), w, "skin", "claw")
            sprawl(m, "legs", f"leg_{n}2", (2.5 * s, 4, 4), (5.5 * s, 4.5, 3), (6 * s, 0, 4), w, "skin", "claw")

    CLIPS = {
        "idle": loop(2.0, tail=wave(2.0, 1, 8), tail_tip=wave(2.0, 1, 14, 0.15), throat=scale((0, [1, 1, 1]), (1, [1.1, 1.5, 1.1]), (2, [1, 1, 1])),
                     crest=scale((0, [1, 1, 1]), (0.4, [1, 1.12, 1]), (0.8, [1, 0.95, 1]), (1.4, [1, 1.15, 1]), (2, [1, 1, 1]))),
        "walk": loop(0.4, **both(sprawl_walk(0.4, 24, 16, FOUR), {
            "body": wave(0.4, 1, 5), "head": wave(0.4, 1, -5), "tail": wave(0.4, 1, 12, 0.1), "tail_tip": wave(0.4, 1, 18, 0.22)})),
        "flare": once(0.3, crest=scale((0, [1, 1, 1]), (0.1, [1.5, 2.4, 1]), (0.3, [1, 1, 1]))),
        "pop": once(0.3, body=scale((0, [1, 1, 1]), (0.15, [1.4, 1.4, 1.1]), (0.3, [1, 1, 1]))),
        "draw": once(1.0, head=turn((0, [0, 0, 0]), (1.0, [-35, 0, 0])), throat=scale((0, [1, 1, 1]), (1.0, [1.3, 3, 1.3])),
                     jaw=turn((0, [0, 0, 0]), (1.0, [16, 0, 0]))),
        "choke": once(0.4, head=turn((0, [-35, 0, 0]), (0.1, [15, 0, 0]), (0.4, [0, 0, 0])), jaw=turn((0, [16, 0, 0]), (0.1, [0, 0, 0])),
                      throat=scale((0, [1.3, 3, 1.3]), (0.1, [1, 1, 1]))),
        "gape": once(1.0, jaw=turn((0, [0, 0, 0]), (0.3, [40, 0, 0]), (1.0, [40, 0, 0])), head=turn((0, [0, 0, 0]), (0.3, [-14, 0, 0]), (1.0, [-14, 0, 0]))),
        "gulp": once(0.4, jaw=turn((0, [40, 0, 0]), (0.1, [0, 0, 0])), head=turn((0, [-14, 0, 0]), (0.1, [0, 0, 0])),
                     throat=scale((0, [1, 1, 1]), (0.2, [1.3, 3, 1.3]), (0.4, [1, 1, 1]))),
    }


class ScoriaBack:
    """A tortoise under a hill of clinker: three chimneys still drawing, cracks of fire between the plates."""
    BOUNDS = (2, 1.5)
    FORMS = {"scoria_back": {
        "hide": Look("8c4830", "charred_skin", calm=0.8), "belly": Look("b87848", calm=0.6), "shell": Look("4a464e", "slag_crust"),
        "plate": Look("6c666c", "slag_crust", calm=0.8), "fire": Look("f88030", "ember", True), "claw": Look("2c2426", "claw_horn"),
        "eye": Look("ffd870", glow=True), "beak": Look("3a2e2e", "claw_horn")}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 5, 0), "hide")
        m.box("body", 0, 3, -7, 10, 5, 14)
        m.box("body", 0, 2.4, -6, 8, 1, 12, "belly")
        m.bone("shell", "body", (0, 8, 0), "shell")
        m.box("shell", 0, 7, -7, 14, 2, 15)                       # the rim
        m.box("shell", 0, 8.6, -6, 11, 1, 13, "fire")             # fire showing between the rim and the dome
        m.box("shell", 0, 9, -6, 12, 2, 13)
        m.box("shell", 0, 11, -4, 9, 2, 9)
        for x, y, z, w, d, rz in ((-4, 10.4, -5, 4, 5, 18), (4, 10.4, -5, 4, 5, -18), (-4.4, 10.2, 1, 4, 5, 18), (4.4, 10.2, 1, 4, 5, -18),
                                  (0, 12.4, -3, 5, 4, 0), (0, 12.2, 2, 4, 3, 0)):
            m.box("shell", x, y, z, w, 1, d, "plate", (0, 0, rz))
        for x in (-1, 1):
            for z in (-6, -2, 2, 6):
                m.box("shell", 7 * x, 6, z, 2, 2, 2, "plate", (0, 0, -20 * x))
        m.bone("vents", "shell", (0, 12, 0), "plate")
        for x, z, h in ((-3, -3, 4), (3, -2, 3), (0, 3, 5)):
            m.box("vents", x, 11.5, z, 3, h - 1, 3)
            m.box("vents", x, 11.5 + h - 1, z + 0.5, 2, 1, 2, "fire")
        m.bone("vents_stump", "shell", (0, 12, 0), "fire")
        for x, z in ((-3, -3), (3, -2), (0, 3)):
            m.box("vents_stump", x, 12, z, 2, 1, 2)
        m.bone("head", "body", (0, 6, -7), "hide")
        m.limb("head", [(0, 6, -6), (0, 6, -9)], [4])
        m.box("head", 0, 4, -13, 6, 4, 5)
        m.box("head", 0, 4, -14, 4, 3, 2, "beak")
        m.box("head", 0, 8, -12, 5, 1, 4, "plate")
        m.box("head", 0, 3.4, -12, 5, 1, 4, "belly")
        m.bone("eyes", "head", (0, 8, -10), "eye")
        for x in (-1, 1):
            m.box("eyes", 3 * x, 6, -12.4, 1, 1, 1)
        m.bone("tail", "body", (0, 5, 7), "hide")
        m.limb("tail", [(0, 5, 6), (0, 3, 11)], [3])
        m.box("tail", 0, 2, 10, 3, 3, 3, "plate")
        m.bone("legs", "body", (0, 4, 0), "hide")
        for s, n in ((-1, "l"), (1, "r")):
            sprawl(m, "legs", f"leg_{n}1", (4 * s, 5, -5), (6.5 * s, 4, -5.5), (7 * s, 0, -6), (4, 4), "hide", "claw")
            sprawl(m, "legs", f"leg_{n}2", (4 * s, 5, 5), (6.5 * s, 4, 5), (7 * s, 0, 5.5), (4, 4), "hide", "claw")

    CLIPS = {
        "idle": loop(3.0, head=wave(3.0, 1, 6), tail=wave(3.0, 1, 8)),
        "walk": loop(1.0, **both(sprawl_walk(1.0, 16, 12, FOUR), {"body": wave(1.0, 2, 2.5), "head": wave(0.5, 0, 3)})),
        "brace": once(2.0, head=move((0, [0, 0, 0]), (0.5, [0, 0, 3]), (2.0, [0, 0, 3])), shell=move((0, [0, 0, 0]), (0.5, [0, 1, 0]), (2.0, [0, 1, 0])),
                      vents=scale((0, [1, 1, 1]), (0.5, [1.05, 1.15, 1.05]), (1, [1, 1, 1]), (1.5, [1.08, 1.2, 1.08]), (2, [1.1, 1.25, 1.1]))),
        "vent": once(0.6, vents=scale((0, [1, 1, 1]), (0.1, [1.3, 1.5, 1.3]), (0.6, [1, 1, 1])), shell=move((0, [0, 1, 0]), (0.6, [0, 0, 0])),
                     head=move((0, [0, 0, 3]), (0.6, [0, 0, 0]))),
    }


FAMILIES = {"wall_skink": WallSkink, "mirejaw": Mirejaw, "cinder_salamander": Salamander, "scoria_back": ScoriaBack}
