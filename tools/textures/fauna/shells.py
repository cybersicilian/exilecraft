"""Six legs and more: the stonewasps, the tide scuttlers, the coppermite, the clinker, the hookburr, and the Moon's skippers."""
from __future__ import annotations

import math

from .kit import Look, Mob, both, loop, move, once, scale, sprawl, sprawl_walk, turn, wave

SIX = [("leg_l1", 0.0), ("leg_r1", 0.5), ("leg_l2", 0.5), ("leg_r2", 0.0), ("leg_l3", 0.0), ("leg_r3", 0.5)]


class Stonewasp:
    """Wasps that build in rock. The Grub: a fat pale maggot with a chewing face. The Warder: a door that walks, its head
    one black slab. The Spitter: a wasp waist and a swollen amber sac."""
    BOUNDS = (2.5, 2)
    FORMS = {
        "stonewasp_grub": {"shell": Look("dcccac", calm=0.9), "ring": Look("b89c78", calm=0.8), "plate": Look("8c5c38", "worn_leather"),
                           "sac": Look("e8dcc0", calm=0.8), "leg": Look("9c7850", calm=0.5), "eye": Look("2a201a"), "jaw": Look("4c3424", "claw_horn")},
        "stonewasp_warder": {"shell": Look("6c625c", "hewn_stone", calm=0.8), "ring": Look("3c3738", "hewn_stone"), "plate": Look("2a2a32", "slag_crust"),
                             "sac": Look("8a7458", "hewn_stone", calm=0.7), "leg": Look("3a3434", "claw_horn"), "eye": Look("ffb040", glow=True),
                             "jaw": Look("8c8484", "claw_horn")},
        "stonewasp_spitter": {"shell": Look("5c5048", "scales", calm=0.7), "ring": Look("2e2826", "scales"), "plate": Look("7c6c5c", "scales"),
                              "sac": Look("f0a030", "storm_glass", calm=0.8), "leg": Look("3a302c", "claw_horn"), "eye": Look("ffd850", glow=True),
                              "jaw": Look("2c2220", "claw_horn")}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        grub, warder = form == "stonewasp_grub", form == "stonewasp_warder"
        m.bone("body", "root", (0, 6, 0), "shell")
        m.box("body", 0, 3, -5, 8, 6, 5)
        m.box("body", 0, 4, -4, 9, 4, 3, "shell")
        m.box("body", 0, 3.5, 0, 6 if not grub else 8, 5, 4, "ring")
        if not grub:
            m.box("body", 0, 9, -4, 4, 1, 5, "ring")
            for s in (-1, 1):                                     # stubs of wings, too heavy to fly on
                m.box("body", 3 * s, 8.6, -2, 2, 1, 8 if not warder else 5, "jaw", (14, 16 * s, 0), (2 * s, 9, -2))
        m.bone("abdomen", "body", (0, 6, 4), "shell")
        if grub:
            for i, (z, w) in enumerate(((3, 8), (6, 7), (9, 6), (12, 4))):
                m.box("abdomen", 0, 3 + i * 0.3, z, w, w - 1, 3, "shell" if i % 2 else "sac")
                m.box("abdomen", 0, 3.4 + i * 0.3, z + 2.4, w - 1, w - 2, 1, "ring")
        elif warder:
            for i, (z, w) in enumerate(((3, 8), (6, 8), (9, 6), (12, 4))):
                m.box("abdomen", 0, 2.5 + i * 0.4, z, w, w - 1, 4, "shell" if i % 2 else "ring")
                m.box("abdomen", 0, 1.5 + w + i * 0.4, z, max(w - 3, 1), 1, 3, "plate")
        else:
            m.box("abdomen", 0, 5, 3, 3, 3, 3, "ring")            # the waist
            m.box("abdomen", 0, 3, 5, 8, 7, 7, "sac")
            m.box("abdomen", 0, 4, 11, 6, 5, 3, "sac")
            for z in (6, 9):
                m.box("abdomen", 0, 2.8, z, 8.0, 8, 1, "ring")
            m.box("abdomen", 0, 5, 13.4, 2, 2, 3, "jaw", (-16, 0, 0))
        m.bone("head", "body", (0, 6, -5), "shell")
        m.box("head", 0, 3.5, -9, 6, 5, 5)
        for s in (-1, 1):
            if not warder:
                m.box("head", 2.6 * s, 5.5, -9.6, 2, 3 if not grub else 1, 2, "eye")
            m.rod("head", (1 * s, 8, -8), (3 * s, 11, -10), 1, 1, "ring", 0.5)
            m.rod("head", (3 * s, 11, -10), (5 * s, 10, -13), 1, 1, "ring", 0.5)
            m.box("head", 1.5 * s, 2.4, -11, 1, 2, 4, "jaw", (0, 18 * s, 0))
        m.bone("plate", "head", (0, 6, -9), "plate")
        if warder:
            m.box("plate", 0, 1, -11.4, 16, 9, 2)
            m.box("plate", 0, 9, -11.2, 12, 2, 2)
            m.box("plate", 0, 3, -12.2, 4, 7, 1)                  # its keel
            for s in (-1, 1):
                m.box("plate", 6.6 * s, 2, -12, 2, 7, 1, "jaw")
                m.box("plate", 3.6 * s, 6, -11.8, 2, 1, 1, "eye")  # slits to see through
        else:
            m.box("plate", 0, 5.4 if grub else 6, -10, 4 if grub else 5, 3, 1)
            m.box("plate", 0, 8, -9.6, 5, 1, 4)
        m.bone("plate_stump", "head", (0, 6, -9), "ring")
        m.box("plate_stump", 0, 3, -10, 8, 5, 1)
        m.bone("legs", "body", (0, 3, 0), "leg")
        for s, n in ((-1, "l"), (1, "r")):
            for i, (z, out) in enumerate(((-4, -2.5), (-1.5, 0.5), (1, 3.5))):
                if grub:
                    leg = m.bone(f"leg_{n}{i + 1}", "legs", (3 * s, 3, z), "leg")
                    m.box(leg, 3 * s, 0, z, 2, 3, 2)
                else:
                    sprawl(m, "legs", f"leg_{n}{i + 1}", (3.5 * s, 5, z), (7 * s, 7.5, z + out * 0.6), (9 * s, 0, z + out), (2 if warder else 1, 1), "leg", "jaw", 1)

    CLIPS = {
        "idle": loop(2.0, abdomen=wave(2.0, 0, 4), head=wave(2.0, 1, 5, 0.2)),
        "walk": loop(0.3, **both(sprawl_walk(0.3, 16, 12, SIX), {"abdomen": wave(0.3, 1, 5)})),
        # Grub: writhes, then bites.
        "writhe": once(0.5, abdomen=wave(0.5, 1, 22), body=wave(0.5, 1, -10)),
        "bite": once(0.3, head=turn((0, [0, 0, 0]), (0.1, [18, 0, 0]), (0.3, [0, 0, 0]))),
        # Warder: lowers the plate, then grinds forward.
        "lower": once(1.0, head=turn((0, [0, 0, 0]), (0.5, [14, 0, 0]), (1.0, [14, 0, 0]))),
        "grind": once(1.0, body=move((0, [0, 0, 0]), (0.5, [0, 0, -2]), (1.0, [0, 0, 0])), head=turn((0, [14, 0, 0]), (1.0, [0, 0, 0]))),
        # Spitter: rears, its abdomen pulsing twice, then spits.
        "pulse": once(1.5, body={**turn((0, [0, 0, 0]), (0.3, [-18, 0, 0]), (1.5, [-18, 0, 0])), **move((0, [0, 0, 0]), (0.3, [0, 1, 0]), (1.5, [0, 1, 0]))},
                      abdomen=scale((0, [1, 1, 1]), (0.5, [1.3, 1.3, 1.3]), (0.75, [1, 1, 1]), (1.1, [1.3, 1.3, 1.3]), (1.5, [1, 1, 1]))),
        "spit": once(0.5, body=turn((0, [-18, 0, 0]), (0.15, [10, 0, 0]), (0.5, [0, 0, 0]))),
    }


class TideScuttler:
    """Shore crabs. The Shellpicker wears a spiral shell it found and one claw bigger than the other; the Mudback is a
    broad flat carapace grown over with barnacles and weed, all crusher."""
    BOUNDS = (2, 1.5)
    FORMS = {
        "shellpicker": {"shell": Look("d48c5c", calm=1.0), "under": Look("f0d0a4", calm=0.6), "claw": Look("e8a070", calm=0.8), "tip": Look("7c3c2c", calm=0.5),
                        "grow": Look("ece0cc", "claw_horn", calm=0.7), "weed": Look("c89cac", "claw_horn", calm=0.7), "eye": Look("1c1a1e"), "leg": Look("c47848", calm=0.7)},
        "mudback": {"shell": Look("6c6450", "packed_earth", calm=0.9), "under": Look("a89c7c", calm=0.6), "claw": Look("8c7c5c", "hewn_stone", calm=0.7),
                    "tip": Look("332c26", calm=0.5), "grow": Look("c4bca4", "hewn_stone", calm=0.6), "weed": Look("5c7c3c", "turf"), "eye": Look("f0c848", glow=True),
                    "leg": Look("574e3e", "packed_earth")}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        mud = form == "mudback"
        m.bone("body", "root", (0, 4, 0), "shell")
        m.box("body", 0, 2.6, -4, 12, 3, 8)
        m.box("body", 0, 2, -3.5, 10, 1, 7, "under")
        m.box("body", 0, 5.4, -3, 9, 1, 6)
        for s in (-1, 1):
            m.box("body", 6 * s, 3.4, -3.5, 2, 2, 5, None, (0, 14 * s, 0))
            m.box("body", 3 * s, 4, -5, 2, 1, 2, "under")
        m.box("body", 0, 2.4, -4.6, 4, 2, 1, "under")             # the mouth
        if mud:
            m.box("body", 0, 6, -3.5, 10, 2, 7)
            m.box("body", 0, 8, -2, 6, 1, 4)
            for x, z, h in ((-4, -2, 2), (-2, 1, 3), (3, -1, 3), (4, 2, 2), (1, 2, 2)):
                m.box("body", x, 8 - (abs(x) > 3), z, 2, h - 1, 2, "grow")
                m.box("body", x, 7 + h - (abs(x) > 3), z + 0.5, 1, 1, 1, "tip")
            for x, z in ((-5, 0), (2, -3), (5, -2), (-1, 3)):
                m.box("body", x, 4 + 2 * (abs(x) < 4), z, 2, 4, 1, "weed", (0, 30 * x, 8 * x / 2))
        else:
            for i, (y, r) in enumerate(((5.6, 6), (7.6, 5), (9.4, 4), (11, 2))):  # a whorled shell carried askew
                m.box("body", 0.6 * i, y, -2 + 0.9 * i, r, 2, r, "grow" if i % 2 == 0 else "weed", (-16, 22 * i, 10))
            m.box("body", 2.4, 12.4, 2.4, 1, 2, 1, "grow", (-16, 0, 10))
        m.bone("eyes", "body", (0, 6, -4), "under")
        for s in (-1, 1):
            m.box("eyes", 2 * s, 5, -4.4, 1, 3, 1, None, (10, 0, 12 * s))
            m.box("eyes", 2.5 * s, 7.6, -5, 2, 2, 2, "eye")
        m.bone("claws", "body", (0, 4, -4), "claw")
        for s, n in ((-1, "l"), (1, "r")):
            big = 1 if (s > 0 or mud) else 0
            arm = m.bone(f"claw_{n}", "claws", (5 * s, 4, -4), "claw")
            m.limb(arm, [(5 * s, 4, -3), (8 * s, 4, -5)], [2])
            m.box(arm, 8 * s, 2.5, -10, 3 + big, 3 + big, 5)
            m.box(arm, (8.8 + big * 0.4) * s, 3, -13, 1 + big, 2, 4, "claw", (0, 10 * s, 0))
            m.box(arm, (8.8 + big * 0.2) * s, 3, -14, 1, 1, 2, "tip")
            nip = m.bone(f"nip_{n}", arm, (7 * s, 4, -9), "claw")
            m.box(nip, 7 * s, 3, -12.6, 1, 2, 4, None, (0, -14 * s, 0))
            m.box(nip, 7.4 * s, 3.4, -13.6, 1, 1, 2, "tip", (0, -14 * s, 0))
        m.bone("claws_stump", "body", (0, 4, -4), "under")
        for s in (-1, 1):
            m.box("claws_stump", 6.5 * s, 3, -5, 1, 2, 2)
        m.bone("legs", "body", (0, 2, 0), "leg")
        for s, n in ((-1, "l"), (1, "r")):
            for i, (z, out) in enumerate(((-2, -1.5), (0.3, 0.5), (2.6, 2.5))):
                sprawl(m, "legs", f"leg_{n}{i + 1}", (5 * s, 3.5, z), (8 * s, 5.5, z + out * 0.5), (10 * s, 0, z + out), (2 if mud else 1, 1), "leg", "tip", 1)

    CLIPS = {
        "idle": loop(2.0, eyes=wave(2.0, 2, 6), claw_l=wave(2.0, 0, 4), claw_r=wave(2.0, 0, 4, 0.4), nip_r=wave(1.0, 1, 5)),
        "walk": loop(0.3, **both(sprawl_walk(0.3, 14, 14, SIX), {"body": wave(0.3, 2, 2)})),
        # Shellpicker: clicks its claws twice over a stack, then lifts it overhead.
        "click": once(0.8, claws=turn((0, [0, 0, 0]), (0.15, [-25, 0, 0]), (0.3, [0, 0, 0]), (0.55, [-25, 0, 0]), (0.8, [0, 0, 0])),
                      nip_l=turn((0, [0, 0, 0]), (0.15, [0, 26, 0]), (0.3, [0, 0, 0]), (0.55, [0, 26, 0]), (0.8, [0, 0, 0])),
                      nip_r=turn((0, [0, 0, 0]), (0.15, [0, -26, 0]), (0.3, [0, 0, 0]), (0.55, [0, -26, 0]), (0.8, [0, 0, 0]))),
        "lift": once(0.5, claws=turn((0, [0, 0, 0]), (0.5, [-70, 0, 0]))),
        # Mudback: the mound shivers, then it heaves up out of the sand.
        "shiver": once(0.6, body=turn((0, [0, 0, 3]), (0.1, [0, 0, -3]), (0.2, [0, 0, 3]), (0.3, [0, 0, -3]), (0.4, [0, 0, 3]), (0.5, [0, 0, -3]), (0.6, [0, 0, 0]))),
        "heave": once(0.6, root=move((0, [0, -6, 0]), (0.2, [0, 3, 0]), (0.6, [0, 0, 0])), claws=turn((0, [-60, 0, 0]), (0.6, [0, 0, 0]))),
    }


class Coppermite:
    """A wire louse: overlapping copper plates gone green at the edge, cutters for a mouth, a spark between its feelers."""
    BOUNDS = (1, 0.5)
    FORMS = {"coppermite": {"plate": Look("c8784c", "hammered_copper"), "edge": Look("5cb894", "verdigris", calm=0.7), "under": Look("6c3c2c", calm=0.6),
                            "leg": Look("4c2c24", calm=0.4), "eye": Look("ffe078", glow=True), "spark": Look("a0f0ff", glow=True), "jaw": Look("b8b4b0", calm=0.4)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 2, 0), "plate")
        m.box("body", 0, 1, -4, 5, 2, 8, "under")
        for i, (z, w) in enumerate(((-4, 6), (-2, 7), (0, 7), (2, 5))):
            m.box("body", 0, 2.4 + 0.3 * (i in (1, 2)), z, w, 1, 3, None, (10, 0, 0))
            m.box("body", 0, 2.2, z + 2, w, 1, 1, "edge")
        m.box("body", 0, 3.6, -3, 2, 1, 5)
        m.bone("head", "body", (0, 2, -4), "plate")
        m.box("head", 0, 1, -6, 4, 2, 3)
        for s in (-1, 1):
            m.box("head", 1.2 * s, 0.6, -7.6, 1, 1, 2, "jaw", (0, -16 * s, 0))
        m.bone("eyes", "head", (0, 3, -5), "eye")
        for s in (-1, 1):
            m.box("eyes", 1.6 * s, 2.4, -6.2, 1, 1, 1)
        m.bone("feelers", "head", (0, 2, -6), "edge")
        for s in (-1, 1):
            m.rod("feelers", (1 * s, 3, -6), (2.5 * s, 4.5, -9), 1, 1)
            m.box("feelers", 2.6 * s, 4.4, -10, 1, 1, 1, "spark")
        m.bone("legs", "body", (0, 1, 0), "leg")
        for s, n in ((-1, "l"), (1, "r")):
            for i, z in enumerate((-3, 0, 2.6)):
                leg = m.bone(f"leg_{n}{i + 1}", "legs", (2.5 * s, 1.5, z), "leg")
                m.limb(leg, [(2.5 * s, 1.5, z), (4.5 * s, 1.5, z), (5 * s, 0.5, z + 0.4 * i)], [1, 1])
        m.box("body", 0, 2, 4.4, 3, 1, 2, "edge", (-20, 0, 0))

    CLIPS = {
        "idle": loop(1.0, feelers=wave(1.0, 1, 10)),
        "walk": loop(0.3, **both(sprawl_walk(0.3, 24, 10, SIX), {"feelers": wave(0.3, 1, 8)})),
        "sniff": once(3.0, feelers=turn((0, [0, 0, 0]), (0.25, [25, 0, 0]), (3.0, [25, 0, 0])),
                      head=turn((0, [0, 0, 0]), (0.5, [15, 0, 0]), (1.0, [0, 0, 0]), (1.5, [15, 0, 0]), (2.0, [0, 0, 0]), (2.5, [15, 0, 0]), (3.0, [0, 0, 0]))),
        "gnaw": once(0.3, head=turn((0, [0, 0, 0]), (0.1, [30, 0, 0]), (0.3, [0, 0, 0])), body=scale((0, [1, 1, 1]), (0.15, [1.2, 1.3, 1.2]), (0.3, [1, 1, 1]))),
    }


class Clinker:
    """A flake of mill scale that walks: curled plates of blue-black iron over a live coal, hopping on four nails."""
    BOUNDS = (1, 0.5)
    FORMS = {"clinker": {"scale": Look("3c4454", "slag_crust"), "rust": Look("a8502c", "riveted_iron"), "core": Look("ff8030", "ember", True),
                         "eye": Look("ffe08c", glow=True), "leg": Look("6c7078", calm=0.5)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 2, 0), "scale")
        m.box("body", 0, 1, -3, 6, 1, 6)
        m.box("body", 0, 1.6, -2, 4, 1, 4, "core")
        for s in (-1, 1):
            m.box("body", 3 * s, 1.4, -2.5, 1, 2, 5, None, (0, 0, -28 * s))
        m.box("body", 0, 1.4, 2.4, 5, 2, 1, None, (24, 0, 0))
        m.bone("flake", "body", (0, 3, 0), "rust")
        m.box("flake", 0, 2.6, -3, 5, 1, 5, None, (-9, 10, 0))
        m.box("flake", 0.6, 3.4, -1.4, 4, 1, 4, "scale", (8, -16, 5))
        m.box("flake", -0.8, 4, -0.8, 2, 1, 2, None, (-14, 30, 0))
        m.bone("eyes", "body", (0, 2, -3), "eye")
        for s in (-1, 1):
            m.box("eyes", 1.5 * s, 1.8, -3.6, 1, 1, 1)
        m.bone("legs", "body", (0, 1, 0), "leg")
        for x in (-2.4, 2.4):
            for z in (-2.6, 1.6):
                m.box("legs", x, 0, z, 1, 1, 1)

    CLIPS = {
        "idle": loop(1.5, flake=wave(1.5, 1, 8)),
        "walk": loop(0.4, body=both({"b": move((0, [0, 0, 0]), (0.2, [0, 2, 0]), (0.4, [0, 0, 0]))}, {"b": wave(0.4, 0, 8)})["b"]),
        "hop": once(0.3, flake=move((0, [0, 0, 0]), (0.15, [0, 2, 0]), (0.3, [0, 0, 0]))),
        "cling": once(0.3, body=turn((0, [0, 0, 0]), (0.15, [-90, 0, 0]), (0.3, [0, 0, 0]))),
    }


class Hookburr:
    """A burr with opinions: a dry seed head bristling with hooks every way, two eyes deep in the chaff."""
    BOUNDS = (1, 1)
    FORMS = {"hookburr": {"husk": Look("a07c40", "coarse_fur"), "chaff": Look("d4b468", "coarse_fur", calm=0.7), "hook": Look("5c3c20", "claw_horn"),
                          "barb": Look("e0c890", calm=0.4), "eye": Look("ffcf50", glow=True), "leaf": Look("6c8c3c", "turf")}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 4, 0), "husk")
        m.box("body", 0, 1.5, -2.5, 5, 5, 5)
        m.box("body", 0, 2, -3, 4, 4, 6, "chaff")
        m.box("body", 0, 2, -2, 6, 4, 4, "chaff")
        m.box("body", 0, 1, -2, 4, 6, 4)
        m.bone("hooks", "body", (0, 4, 0), "hook")
        n = 15
        for i in range(n):                                        # hooks spread evenly over a ball
            y = 1 - 2 * (i + 0.5) / n
            a = i * math.pi * (3 - math.sqrt(5))
            r = math.sqrt(1 - y * y)
            d = (r * math.cos(a), y, r * math.sin(a))
            if d[2] < -0.8 or d[1] < -0.8:
                continue
            p, q = [c * 2.6 for c in d], [c * 5.2 for c in d]
            m.rod("hooks", (p[0], 4 + p[1], p[2]), (q[0], 4 + q[1], q[2]), 1)
            m.rod("hooks", (q[0], 4 + q[1], q[2]), (q[0] * 1.05, 3.1 + q[1], q[2] * 1.05), 1, 1, "barb")
        m.bone("eyes", "body", (0, 4, -3), "eye")
        for s in (-1, 1):
            m.box("eyes", 1 * s, 3.6, -3.4, 1, 1, 1)
        for a in (0, 72, 144, 216, 288):
            m.box("body", 0, 7, -2.5, 1, 1, 3, "leaf", (18, a, 0), (0, 7, 0))

    CLIPS = {
        "idle": loop(1.5, hooks=wave(1.5, 1, 6)),
        "walk": loop(0.4, body={**move((0, [0, 0, 0]), (0.2, [0, 3, 0]), (0.4, [0, 0, 0])), **turn((0, [0, 0, 0]), (0.4, [90, 0, 0]))}),
        "bristle": once(0.4, hooks=scale((0, [1, 1, 1]), (0.2, [1.4, 1.4, 1.4]), (0.4, [1, 1, 1]))),
        "latch": once(0.3, body=turn((0, [0, 0, 0]), (0.15, [0, 90, 0]), (0.3, [0, 180, 0]))),
    }


class RegolithSkipper:
    """A jumping spider of the Moon, its knees higher than its back. The Dustskipper is the grey of the ground; the
    Shardskipper has grown impact glass through its shell."""
    BOUNDS = (2, 1.5)
    FORMS = {
        "dustskipper": {"shell": Look("a4a2a0", "packed_earth", calm=0.8), "dark": Look("605e64", "packed_earth"), "leg": Look("7c7a7e", "packed_earth"),
                        "crest": Look("c8c6c0", "hewn_stone", calm=0.6), "eye": Look("f0b850", glow=True), "fang": Look("3a383e", "claw_horn")},
        "shardskipper": {"shell": Look("6c6a84", "packed_earth", calm=0.9), "dark": Look("38364a", "packed_earth"), "leg": Look("4c4a60", "packed_earth"),
                         "crest": Look("80dcf0", glow=True), "eye": Look("c0f8ff", glow=True), "fang": Look("b0e8f0", "storm_glass", calm=0.5)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        shard = form == "shardskipper"
        m.bone("body", "root", (0, 5, 0), "shell")
        m.box("body", 0, 3, -6, 8, 4, 5)
        m.box("body", 0, 3.5, -1, 5, 3, 2, "dark")
        m.box("body", 0, 3, 0, 9, 5, 7)
        m.box("body", 0, 7.6, 1, 6, 1, 5, "dark")
        for x, z, h in ((-2, 1, 3), (1.6, 2, 4), (0, 4, 3), (-2.6, 4, 2), (2.8, 0, 2)):
            m.box("body", x, 7.4, z, 2, h if shard else 1, 2, "crest", (-22, 0, -10 * x) if shard else None)
        m.bone("head", "body", (0, 5, -6), "shell")
        m.box("head", 0, 3, -9, 6, 4, 4)
        for x, y in ((-1.2, 4.6), (1.2, 4.6)):
            m.box("head", x, y, -9.6, 2, 2, 1, "eye")
        for s in (-1, 1):
            m.box("head", 2.6 * s, 5.6, -8.6, 1, 1, 1, "eye")
            m.box("head", 1.4 * s, 1.4, -9.8, 1, 3, 1, "fang", (14, 0, -8 * s))
            m.rod("head", (2.4 * s, 3.5, -8), (3.4 * s, 1, -11), 1, 1, "leg")
        m.bone("legs", "body", (0, 3, 0), "leg")
        for s, n in ((-1, "l"), (1, "r")):
            for i, (z, out) in enumerate(((-4, -4), (0, 0.6), (3, 5))):
                sprawl(m, "legs", f"leg_{n}{i + 1}", (3.5 * s, 4, z * 0.8), (7 * s, 8.5 + (i == 2), z + out * 0.4), (9.5 * s, 0, z + out), (2, 1), "leg", "fang", 1, "shell")
        m.bone("legs_stump", "body", (0, 3, 0), "dark")
        for s in (-1, 1):
            m.box("legs_stump", 5 * s, 2, -4, 1, 2, 8)

    CLIPS = {
        "idle": loop(2.0, body=wave(2.0, 1, 0.3, channel="position"), head=wave(1.0, 1, 5)),
        "walk": loop(0.4, **sprawl_walk(0.4, 18, 14, SIX)),
        "crouch": once(0.75, body=move((0, [0, 0, 0]), (0.3, [0, -2, 0]), (0.75, [0, -2, 0])),
                       **{f"leg_{n}{i}": turn((0, [0, 0, 0]), (0.3, [0, 0, (14 if n == "l" else -14)]), (0.75, [0, 0, (14 if n == "l" else -14)])) for n in "lr" for i in (1, 2, 3)}),
        "leap": once(1.0, legs=turn((0, [-30, 0, 0]), (1.0, [0, 0, 0])), body=turn((0, [-14, 0, 0]), (0.5, [0, 0, 0]), (1.0, [0, 0, 0]))),
    }


FAMILIES = {"stonewasp": Stonewasp, "tide_scuttler": TideScuttler, "coppermite": Coppermite, "clinker": Clinker, "hookburr": Hookburr,
            "regolith_skipper": RegolithSkipper}
