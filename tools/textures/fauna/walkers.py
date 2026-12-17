"""Things on two legs: the knockers of the rock, the cairn wights, the rimekin, the Strangler and the Thorn Piper."""
from __future__ import annotations

from .kit import Look, Mob, arms2, biped_walk, both, legs2, loop, move, once, scale, turn, wave


class Knocker:
    """A mine spirit: bent double, all forearm and knuckle, with a candle stub on its cap. The Pitfiller is the bruiser,
    a gravel hump for a back and shovels for hands."""
    BOUNDS = (2, 2.2)
    FORMS = {
        "knocker": {"skin": Look("8c8494", "hewn_stone", calm=0.7), "cloth": Look("64492f", "worn_leather"), "dark": Look("3c2c22", "worn_leather"),
                    "stone": Look("64606c", "hewn_stone"), "nail": Look("cfc6b4", "claw_horn", calm=0.5), "beard": Look("c4bcac", "coarse_fur", calm=0.8),
                    "eye": Look("ffe070", glow=True), "flame": Look("ffb040", "ember", True)},
        "pitfiller": {"skin": Look("7c7060", "packed_earth", calm=0.8), "cloth": Look("4c4034", "worn_leather"), "dark": Look("2e2824", "worn_leather"),
                      "stone": Look("8c8478", "hewn_stone"), "nail": Look("a49884", "hewn_stone"), "beard": Look("5c4c38", "coarse_fur"),
                      "eye": Look("ffb838", glow=True), "flame": Look("ff8c30", "ember", True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        pit = form == "pitfiller"
        m.bone("body", "root", (0, 8, 0), "cloth")
        m.box("body", 0, 6, -2.5, 8, 5, 5)
        m.box("body", 0, 10, -4, 9, 6, 6, "skin", (16, 0, 0))
        m.box("body", 0, 9.4, -4.2, 6, 6, 1, "cloth", (16, 0, 0), (0, 10, -4))
        m.box("body", 0, 6, -2.6, 9, 1, 6, "dark")                # the belt
        m.box("body", 0, 4, -2.8, 4, 3, 1, "dark")                # an apron's end
        if pit:
            m.box("body", 0, 11, -1, 11, 6, 6, "stone", (12, 0, 0))
            for x, y, z, w in ((-4, 16, -1, 4), (2, 17, 0, 5), (-1, 16, 3, 4), (4.6, 14, 2, 3), (-5, 13, 3, 3)):
                m.box("body", x, y, z, w, 3, 3, "stone", (14 * (x > 0), 20 * x, 8 * x / 2))
        else:
            m.box("body", 0, 15, 0, 6, 2, 3, "skin", (16, 0, 0))
            m.box("body", 3.4, 6, 1.4, 3, 4, 2, "dark", (0, 0, -6))  # the pouch
            m.rod("body", (-3, 9, 3.4), (3, 13, 3.4), 1, 1, "nail")  # a pick handle through the belt
            m.box("body", 3.4, 12.6, 3, 1, 4, 1, "stone", (0, 0, 34))
        m.bone("head", "body", (0, 14, -3), "skin")
        m.box("head", 0, 11, -9, 6, 6, 6)
        m.box("head", 0, 13, -11, 2, 3, 3, "skin", (12, 0, 0))    # the nose
        m.box("head", 0, 10, -9.6, 5 if not pit else 6, 3, 3, "beard")
        m.box("head", 0, 8, -9, 3, 3, 2, "beard")
        for x in (-1, 1):
            m.box("head", 3.6 * x, 13, -6.4, 1, 4, 2, "skin", (-14, 0, -24 * x))
            m.box("head", 1.8 * x, 15.4, -9.8, 2, 1, 1, "beard", (0, 0, 12 * x))
        if pit:
            m.box("head", 0, 16.6, -9, 7, 2, 6, "stone")
        else:
            m.box("head", 0, 16.4, -9.4, 7, 1, 7, "dark")
            m.box("head", 0, 17, -8, 5, 3, 4, "dark")
        m.box("head", 0, 18.6 if pit else 20, -7.6, 2, 2, 2, "nail")   # the candle
        m.box("head", 0, 20.6 if pit else 22, -7, 1, 2, 1, "flame")
        m.bone("eyes", "head", (0, 15, -7), "eye")
        for x in (-1, 1):
            m.box("eyes", 1.8 * x, 14, -9.6, 1, 1, 1)
        m.bone("hands", "body", (0, 13, 0), "skin")
        big = 1 if pit else 0
        arms2(m, "hands", (5 + big, 14, -2), (7 + big, 8.5, -1), (7 + big, 4.5, -4), (3 + big, 3), "skin", "skin", "stone", (3 + big, 4, 4), 3, "nail", 2 + big)
        if pit:
            for s, n in ((-1, "l"), (1, "r")):
                m.box(f"arm_{n}_low", 7 * s, 0, -8, 5, 2, 4, "nail", (14, 0, 0))
        m.bone("hands_stump", "body", (0, 13, 0), "skin")
        for x in (-1, 1):
            m.box("hands_stump", (5 + big) * x, 11, -3.5, 3, 4, 3)
        m.bone("legs", "body", (0, 7, 0), "cloth")
        legs2(m, "legs", (2.6, 7, 0), (4, 3), "cloth", "cloth", "dark", (4, 2, 5), 1.0)

    CLIPS = {
        "idle": loop(3.0, head=wave(3.0, 1, 10, 0.25), arm_l=wave(3.0, 0, 4), arm_r=wave(3.0, 0, 4, 0.5), body=wave(1.5, 0, 1.5)),
        "walk": loop(0.6, **biped_walk(0.6, 30, 24, 40, 4)),
        # Knocks on the rock, three times; then lets the stone down on you.
        "knock": once(0.6, hands=turn((0, [0, 0, 0]), (0.2, [-110, 0, 0]), (0.3, [-80, 0, 0]), (0.4, [-110, 0, 0]), (0.6, [0, 0, 0]))),
        "drop": once(0.8, hands=turn((0, [-160, 0, 0]), (0.5, [-160, 0, 0]), (0.8, [0, 0, 0])), head=turn((0, [-35, 0, 0]), (0.8, [0, 0, 0]))),
    }


class Wight:
    """A drowned-looking dead of the barrows in the rags of its burial. The Thrall is bone and linen, one shoulder
    plated; the Cairn Warden wears a king's bronze, a horned crown and a mantle of stones."""
    BOUNDS = (2, 2.6)
    FORMS = {
        "barrow_thrall": {"bone": Look("a8a488", "claw_horn", calm=0.8), "flesh": Look("5c6654", "charred_skin", calm=0.7), "cloth": Look("5a5044", "felted_wool"),
                          "rag": Look("3e372f", "felted_wool"), "metal": Look("6c5c40", "riveted_iron"), "stone": Look("6c6a64", "hewn_stone"),
                          "eye": Look("a0f0c0", glow=True), "dark": Look("1c1d1a")},
        "cairn_warden": {"bone": Look("b8b4a4", "claw_horn", calm=0.8), "flesh": Look("444c50", "charred_skin", calm=0.7), "cloth": Look("3c4258", "felted_wool"),
                         "rag": Look("282c3c", "felted_wool"), "metal": Look("b0803c", "hammered_copper"), "stone": Look("7c7e84", "hewn_stone"),
                         "eye": Look("7cd8ff", glow=True), "dark": Look("15171c")}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        king = form == "cairn_warden"
        m.bone("body", "root", (0, 12, 0), "cloth")
        m.box("body", 0, 11.5, -2, 7, 4, 4)
        m.box("body", 0, 15, -2, 5, 3, 4, "flesh")                # the starved waist
        m.box("body", 0, 17, -2.5, 9, 6, 5, "cloth" if king else "flesh")
        if king:
            m.box("body", 0, 17.4, -3.2, 7, 5, 1, "metal")        # the breastplate
            m.box("body", 0, 16, -3, 3, 2, 1, "metal")
            m.box("body", 0, 3, 2.4, 9, 18, 1, "rag", (5, 0, 0), (0, 21, 2.4))  # the cloak
            for x in (-3.5, 0, 3.5):
                m.box("body", x, 1.6, 3.8, 2, 3, 1, "rag", (5, 0, 0))
        else:
            for y in (18, 20, 22):
                m.box("body", 0, y, -3, 7, 1, 1, "bone")          # its ribs
            m.box("body", 0, 17.6, -2.9, 1, 6, 1, "bone")
            m.box("body", 1.6, 13, -2.8, 3, 11, 6, "rag", (0, 0, 32), (0, 18, 0))  # the winding sheet
        m.box("body", 0, 11, -2.5, 8, 2, 5, "metal" if king else "rag")
        for x, z, h in ((-2.6, -2.8, 6), (0, -3, 8), (2.6, -2.8, 5), (-2, 2, 7), (2, 2, 6)):
            m.box("body", x, 11.5 - h, z, 2, h, 1, "rag" if x else "cloth", (3 if z > 0 else -3, 0, 0), (x, 11.5, z))
        m.bone("head", "body", (0, 23, 0), "bone")
        m.box("head", 0, 22, -1, 3, 2, 3, "flesh")
        m.box("head", 0, 25, -4, 7, 6, 7)
        m.box("head", 0, 23.4, -4, 5, 2, 4)                       # the jaw
        m.box("head", 0, 24.6, -3.8, 4, 1, 3, "dark")
        m.box("head", 0, 26.4, -4.4, 1, 1, 1, "dark")
        for x in (-1, 1):
            m.box("head", 1.8 * x, 27, -4.2, 2, 2, 1, "dark")
            m.box("head", 1.8 * x, 29, -4.7, 3, 1, 1, "bone", (0, 0, 12 * x))
        if not king:
            m.box("head", 0, 26, -0.6, 8, 5, 4, "rag")            # a hood fallen back
            m.box("head", 0, 22, 1.6, 6, 5, 2, "rag", (10, 0, 0))
        m.bone("eyes", "head", (0, 27, -4), "eye")
        for x in (-1, 1):
            m.box("eyes", 1.8 * x, 27.4, -4.6, 1, 1, 1)
        m.bone("crown", "head", (0, 31, 0), "metal" if king else "rag")
        if king:
            m.box("crown", 0, 30, -4.6, 8, 2, 8)
            for x, z, h in ((-3.4, -4.4, 3), (0, -4.6, 5), (3.4, -4.4, 3), (-3.4, 2.4, 3), (3.4, 2.4, 3), (0, 2.6, 3)):
                m.box("crown", x, 32, z, 1, h, 1)
            m.box("crown", 0, 31, -5, 2, 2, 1, "eye")             # its stone
            for s in (-1, 1):
                m.limb("crown", [(4 * s, 31, -1), (7.5 * s, 33, -1), (8 * s, 37, -2)], [2, 1], "bone")
        else:
            m.box("crown", 0, 30.4, -3.6, 7, 1, 7)
            for x, z in ((-2, -3), (1, 0), (2.4, 2)):
                m.box("crown", x, 31, z, 1, 1, 2, "flesh")
        m.bone("arms", "body", (0, 22, 0), "cloth")
        arms2(m, "arms", (5.8, 21.5, 0), (6.6, 16.5, 0.6), (6.6, 11.5, -1.4), (3, 2), "cloth" if king else "flesh", "bone", "bone", (2, 2, 3), 3, "bone", 3)
        if king:
            for s, n in ((-1, "l"), (1, "r")):
                for x, y, z, w in ((6, 21.4, -2.5, 5), (5, 23.4, -2, 4), (7.4, 22.6, 0, 3)):
                    m.box(f"arm_{n}", x * s, y, z, w, 2, w, "stone", (0, 22 * s, -14 * s))  # the mantle of stones
                m.box(f"arm_{n}_low", 6.6 * s, 12.4, -2.4, 3, 3, 3, "metal")
        else:
            m.box("arm_r", 6.2, 20.6, -2.5, 4, 3, 5, "metal", (0, 0, -14))
            m.box("arm_l", -6, 15, -1.4, 3, 4, 1, "rag")
        m.bone("legs", "body", (0, 12, 0), "cloth")
        legs2(m, "legs", (2.2, 12, 0), (3, 2), "cloth", "bone", "metal" if king else "bone", (3, 1 + king, 5))

    CLIPS = {
        "idle": loop(4.0, head=wave(4.0, 1, 6, 0.25), arm_l=wave(4.0, 0, 3, 0, -2), arm_r=wave(4.0, 0, 3, 0.5, -2), body=wave(2.0, 0, 1)),
        "walk": loop(1.0, **both(biped_walk(1.0, 24, 14, 26, 3), {"head": wave(1.0, 2, 4, 0.2)})),
        # The killing blow only fells a Thrall: it goes down on its back, and gets up once.
        "fall": once(0.5, root=turn((0, [0, 0, 0]), (0.5, [-90, 0, 0]))),
        "rise": once(1.0, root=turn((0, [-90, 0, 0]), (1.0, [0, 0, 0]))),
        # Warden: lifts its head out of the cairn.
        "wake": once(1.0, head=turn((0, [40, 0, 0]), (1.0, [0, 0, 0])), root=move((0, [0, -8, 0]), (1.0, [0, 0, 0]))),
    }


class Rimekin:
    """Frost got up and walking. The Rimeling: a snowball with stick arms and a spike of ice for a hat. The Rime Mother:
    a robed lady of drift and icicle, a rack of ice about her head."""
    BOUNDS = (2, 2)
    FORMS = {
        "rimeling": {"snow": Look("d8e8f4", "felted_wool", calm=0.7), "shade": Look("a4c4e0", "felted_wool", calm=0.8), "ice": Look("88c8f0", "storm_glass", calm=0.6),
                     "dark": Look("3c5478"), "eye": Look("1c2c4c", calm=0.3), "stick": Look("6c8cac", "storm_glass", calm=0.7)},
        "rime_mother": {"snow": Look("c4d8f0", "felted_wool", calm=0.7), "shade": Look("6c94c8", "felted_wool", calm=0.8), "ice": Look("a0e0fc", "storm_glass", calm=0.6),
                        "dark": Look("34507c"), "eye": Look("80f0ff", glow=True), "stick": Look("94b8dc", "storm_glass", calm=0.7)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        mother = form == "rime_mother"
        m.bone("body", "root", (0, 4, 0), "snow")
        if mother:
            m.box("body", 0, 7, -2, 5, 5, 4)
            m.box("body", 0, 4, -2.5, 7, 4, 5, "shade")
            m.box("body", 0, 1, -3.5, 9, 3, 7)                    # the skirt of drift
            for x, z, h in ((-4, -3, 3), (-1.5, -4, 4), (1.5, -4, 3), (4, -3, 4), (-4, 2, 4), (4, 2, 3), (0, 3, 4)):
                m.box("body", x, 0.2, z, 2, h, 1, "ice", (0, 12 * x, 0))
            m.box("body", 0, 10, -3, 7, 2, 5, "snow")             # the collar
            for x in (-1, 1):
                m.box("body", 3.4 * x, 10.6, 0, 1, 4, 2, "ice", (-18, 0, -28 * x))
        else:
            m.box("body", 0, 3, -3, 7, 7, 6)
            m.box("body", 0, 4, -3.6, 5, 5, 7, "snow")
            m.box("body", 0, 2.4, -2, 5, 1, 4, "shade")
            for y in (5, 7):
                m.box("body", 0, y, -4, 1, 1, 1, "dark")
            m.box("body", 0, 9.4, -3, 6, 1, 6, "ice")             # a scarf of ice
        m.bone("head", "body", (0, 12, 0), "snow")
        m.box("head", 0, 11 if mother else 10, -3, 5 if mother else 6, 5, 5 if mother else 6)
        if mother:
            m.box("head", 0, 12, -3.4, 3, 3, 1, "shade")          # the face in its hood
            m.box("head", 0, 10, 1, 5, 6, 2, "snow", (8, 0, 0))
            for x in (-1, 1):
                m.box("head", 2.4 * x, 8, -1.6, 1, 6, 2, "ice", (0, 0, 5 * x))  # hair hung in icicles
        else:
            m.box("head", 0, 12, -5.4, 1, 1, 3, "ice")            # an icicle of a nose
            m.box("head", 0, 10.6, -3.6, 3, 1, 1, "dark")
            for x in (-1, 1):
                m.box("head", 2 * x, 8.8, -3.4, 1, 2, 1, "ice")
        m.bone("eyes", "head", (0, 15, -3), "eye")
        for x in (-1, 1):
            m.box("eyes", (1 if mother else 1.6) * x, 13, -3.8, 1, 1 if mother else 2, 1)
        m.bone("crown", "head", (0, 18, 0), "ice")
        spikes = ((0, -2, 6, 0), (-2, -1.6, 5, 16), (2, -1.6, 5, -16), (-3, 0, 4, 34), (3, 0, 4, -34)) if mother else ((0, -0.5, 4, 0), (-1.8, 0, 2, 20), (1.8, 0, 2, -20))
        for x, z, h, rz in spikes:
            m.box("crown", x, 15.4 if mother else 14.6, z, 1 if mother or x else 2, h, 1 if mother or x else 2, None, (-8, 0, rz))
        if not mother:
            m.box("crown", 0, 18.4, 0, 1, 2, 1, None, (-8, 0, 0))
        m.bone("crown_stump", "head", (0, 18, 0), "shade")
        m.box("crown_stump", 0, 15, -1.5, 3, 1, 3)
        m.bone("arms", "body", (0, 11, 0), "snow")
        if mother:
            arms2(m, "arms", (3.2, 10.6, 0), (4.8, 7.8, 0.4), (4.8, 4.8, -1.6), (2, 3), "snow", "shade", "ice", (1, 2, 2), 3, "ice", 3)
        else:
            arms2(m, "arms", (3.4, 8.6, 0), (5.2, 6.6, 0), (5.6, 4, -1.4), (1, 1), "stick", "stick", "snow", (2, 2, 2), 0)
        m.bone("legs", "body", (0, 4, 0), "snow")
        legs2(m, "legs", (1.8, 4, 0), (2, 2), "snow" if not mother else "shade", "shade", "snow" if not mother else "ice", (3, 2, 3) if not mother else (2, 1, 3))

    CLIPS = {
        "idle": loop(3.0, head=wave(3.0, 1, 8, 0.25), arm_l=wave(3.0, 2, -5, 0, -3), arm_r=wave(3.0, 2, 5, 0, 3), body=wave(1.5, 2, 1.5)),
        "walk": loop(0.5, **biped_walk(0.5, 30, 18, 36, 5)),
        # Rimeling: shivers, then sweeps the ground to ice.
        "shiver": once(0.75, body=turn((0, [0, 0, 4]), (0.15, [0, 0, -4]), (0.3, [0, 0, 4]), (0.45, [0, 0, -4]), (0.6, [0, 0, 4]), (0.75, [0, 0, 0]))),
        "glaze": once(0.4, arms=turn((0, [-150, 0, 0]), (0.15, [20, 0, 0]), (0.4, [0, 0, 0]))),
        # Rime Mother: draws breath, then blows the storm.
        "inhale": once(1.0, head=turn((0, [0, 0, 0]), (1.0, [-30, 0, 0])), arms=turn((0, [0, 0, 0]), (1.0, [-40, 0, 0]))),
        "blow": once(4.0, head=turn((0, [-30, 0, 0]), (0.2, [20, 0, 0]), (3.7, [20, 0, 0]), (4.0, [0, 0, 0])),
                     arms=turn((0, [-40, 0, 0]), (0.2, [0, 0, 0]))),
    }


class Strangler:
    """What hangs in the canopy: a knot of root with a face in it, a rope of twisted vine and a snare at the end. The vine
    is one bone, since the clips stretch it."""
    BOUNDS = (2, 2.6)
    FORMS = {"strangler": {"bark": Look("4c4a2c", "oak_grain"), "vine": Look("5c8434", "turf", calm=0.8), "dark": Look("34502a", "turf"),
                           "leaf": Look("84b040", "turf", calm=0.7), "thorn": Look("c8b878", "claw_horn", calm=0.5), "eye": Look("d8ff60", glow=True),
                           "maw": Look("5c2430", calm=0.4)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 32, 0), "bark")
        m.box("body", 0, 26, -3, 7, 5, 6)
        m.box("body", 0, 25, -2.5, 5, 7, 5)
        m.box("body", 0, 26, -3.6, 4, 1, 1, "maw")
        for x in (-1.2, 0.2, 1.4):
            m.box("body", x, 25.6, -3.8, 1, 1, 1, "thorn")
        for x, z, rx, rz in ((-3, -2, -20, 34), (3, -2, -20, -34), (-3, 2, 24, 30), (3, 2, 24, -30)):
            m.box("body", x, 29, z, 2, 5, 2, None, (rx, 0, rz))   # roots gripping the bough
        m.box("body", 0, 24, -1.5, 3, 2, 3, "dark")
        m.bone("eyes", "body", (0, 28, -3), "eye")
        for x in (-1, 1):
            m.box("eyes", 1.6 * x, 28, -3.7, 1, 1, 1)
        m.bone("leaves", "body", (0, 30, 0), "leaf")
        for i in range(7):
            m.box("leaves", 0, 29.4 - (i % 2), -7, 3, 1, 5, "leaf" if i % 2 else "vine", (28 + 10 * (i % 2), 360 * i / 7 + 14, 0), (0, 30, 0))
        m.bone("vine", "body", (0, 26, 0), "vine")
        for i in range(7):                                        # two strands about each other
            y = 22.6 - 3 * i
            dx = 0.7 if i % 2 else -0.7
            m.box("vine", dx, y, 0 - 1, 2, 4, 2, "vine", (0, 24 * i, 5 if i % 2 else -5))
            m.box("vine", -dx, y + 0.4, -0.4, 1, 3, 1, "dark", (0, 24 * i, -12 if i % 2 else 12))
            if i in (1, 3, 5):
                m.box("vine", 2 * (1 if i % 4 == 1 else -1), y + 1, -1.4, 3, 1, 3, "leaf", (18, 40 * i, 0))
            else:
                m.box("vine", -1.6 * (1 if i % 4 else -1), y + 1, -0.5, 2, 1, 1, "thorn")
        m.bone("vine_stump", "body", (0, 26, 0), "dark")
        m.box("vine_stump", 0, 22, -1, 2, 3, 2)
        m.bone("noose", "vine", (0, 4, 0), "vine")
        for a in range(0, 360, 60):
            m.box("noose", 0, 1.4, -3.6, 4, 2, 1, "vine" if a % 120 else "dark", (10, a, 0), (0, 2, 0))
        for a in range(30, 360, 120):
            m.box("noose", 0, 2, -2.6, 1, 1, 1, "thorn", (0, a, 0), (0, 2, 0))
        m.rod("noose", (0, 4.6, 0), (0, 3, 3), 1, 1, "dark")

    CLIPS = {
        "idle": loop(3.0, vine=wave(3.0, 2, 6), noose=wave(3.0, 2, 8, 0.2), leaves=wave(3.0, 1, 5)),
        "walk": loop(3.0, vine=wave(3.0, 2, 6), noose=wave(3.0, 2, 8, 0.2)),
        "reach": once(0.75, vine=scale((0, [1, 1, 1]), (0.75, [1, 1.8, 1]))),
        "hoist": once(0.5, vine=scale((0, [1, 1.8, 1]), (0.5, [1, 0.7, 1])), noose=scale((0, [1, 1, 1]), (0.2, [0.6, 1, 0.6]), (0.5, [0.6, 1, 0.6]))),
    }


class ThornPiper:
    """A gourd that learned to walk and to blow: a round ribbed body, a reed for a mouth, quills in its hat of leaves."""
    BOUNDS = (1.5, 1.6)
    FORMS = {"thorn_piper": {"gourd": Look("c09c44", calm=1.0), "rib": Look("8c7030", calm=0.8), "reed": Look("d8c890", "oak_grain", calm=0.8),
                             "band": Look("7c5430", "worn_leather"), "leaf": Look("608c38", "turf"), "dart": Look("b84038", "claw_horn", calm=0.5),
                             "leg": Look("5c4428", "oak_grain"), "eye": Look("fff0a0", glow=True), "dark": Look("2c2014")}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 5, 0), "gourd")
        m.box("body", 0, 5, -3.5, 7, 7, 7)
        m.box("body", 0, 6, -4.5, 5, 5, 9)
        m.box("body", 0, 6, -2.5, 9, 5, 5)
        m.box("body", 0, 4, -2.5, 5, 9, 5)
        for s in (-1, 1):
            m.box("body", 2.7 * s, 5.6, -4.2, 1, 6, 8, "rib")
        m.box("body", 0, 12.4, -2, 4, 2, 4, "rib")
        for s in (-1, 1):
            m.box("body", 1.6 * s, 10, -5, 2, 2, 1, "dark")
        m.bone("eyes", "body", (0, 11, -4), "eye")
        for s in (-1, 1):
            m.box("eyes", 1.5 * s, 10.3, -5.4, 1, 1, 1)
        m.bone("pipe", "body", (0, 9, -4), "reed")
        m.box("pipe", 0, 7.4, -9, 2, 2, 5)
        m.box("pipe", 0, 7.4, -12, 2, 2, 3)
        m.box("pipe", 0, 7, -12.6, 3, 3, 1, "band")
        m.box("pipe", 0, 7, -7.6, 3, 3, 1, "band")
        m.box("pipe", 0, 7.9, -13, 1, 1, 1, "dark")
        m.bone("crest", "body", (0, 14, 0), "leaf")
        for i in range(6):
            m.box("crest", 0, 13.6, -5, 3, 1, 5, None, (20 + 8 * (i % 2), 60 * i, 0), (0, 14, 0))
        m.box("crest", 0, 14, -1, 2, 3, 2, "leg")
        for x, z, rz in ((-1.6, 0, 24), (1.6, 0, -24), (0, 1.6, 0)):
            m.box("crest", x, 14, z, 1, 5, 1, "dart", (-14 if z else 0, 0, rz))   # spare darts
        for s, n in ((-1, "l"), (1, "r")):
            leg = m.bone(f"leg_{n}", "body", (2 * s, 5, 0), "leg")
            m.limb(leg, [(2 * s, 5, 0), (2.6 * s, 3, -0.6), (2.4 * s, 1, 0)], [2, 1])
            m.box(leg, 2.4 * s, 0, -2.6, 2, 1, 4)
            for t in (-1, 1):
                m.box(leg, (2.4 + 0.9 * t) * s, 0, -3.4, 1, 1, 2, None, (0, -20 * t * s, 0))

    CLIPS = {
        "idle": loop(2.0, crest=wave(2.0, 2, 5), body=scale((0, [1, 1, 1]), (1, [1.04, 1.03, 1.04]), (2, [1, 1, 1]))),
        "walk": loop(0.5, leg_l=wave(0.5, 0, 30, 0.25), leg_r=wave(0.5, 0, 30, 0.75), body=wave(0.5, 2, 5)),
        "puff": once(1.5, body=scale((0, [1, 1, 1]), (1.5, [1.25, 1.2, 1.25])), pipe=turn((0, [0, 0, 0]), (0.5, [15, 0, 0]), (1.5, [15, 0, 0]))),
        "spit": once(0.3, body=scale((0, [1.25, 1.2, 1.25]), (0.1, [0.9, 0.9, 0.9]), (0.3, [1, 1, 1])), pipe=scale((0, [1, 1, 1.4]), (0.3, [1, 1, 1]))),
    }


FAMILIES = {"knocker": Knocker, "wight": Wight, "rimekin": Rimekin, "strangler": Strangler, "thorn_piper": ThornPiper}
