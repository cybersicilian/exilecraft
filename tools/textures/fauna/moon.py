"""What lives with no air: the vacuum drifters and the Mare Lurker (the rams and skippers stand with their kind)."""
from __future__ import annotations

import math

from .kit import Look, Mob, loop, move, once, scale, turn, wave


class VacuumDrifter:
    """Rays of the airless dark. The Airleech is a fat sucker of a thing with a ring of teeth; the Tidewraith is long and
    sail-finned, its ribs lit from inside."""
    BOUNDS = (3, 2.5)
    FORMS = {
        "airleech": {"skin": Look("6c6488", calm=1.0), "back": Look("403a5c", "charred_skin"), "belly": Look("b4a8c4", calm=0.6), "mouth": Look("a03c5c", calm=0.5),
                     "tooth": Look("f0e8e0", calm=0.3), "fin": Look("8c7cac", "worn_leather", calm=0.7), "glow": Look("f090b8", glow=True)},
        "tidewraith": {"skin": Look("34486c", calm=1.0), "back": Look("1c2844", "charred_skin"), "belly": Look("7ca0c0", calm=0.6), "mouth": Look("1c2c50", calm=0.5),
                       "tooth": Look("d0f0ff", calm=0.3), "fin": Look("4c74a4", "worn_leather", calm=0.7), "glow": Look("60e8ff", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        wraith = form == "tidewraith"
        m.bone("body", "root", (0, 10, 0), "skin")
        m.box("body", 0, 6, -6, 9, 8, 6)
        m.box("body", 0, 7, 0, 8, 7, 5)
        m.box("body", 0, 7.4, 4, 6, 5, 4)
        m.box("body", 0, 5.4, -5, 7, 1, 10, "belly")
        m.box("body", 0, 13.6, -5, 7, 2, 9, "back")
        for s in (-1, 1):
            for z in (-4, -1.6, 0.8, 3.2):
                m.box("body", 4.4 * s, 8 if wraith else 10, z, 1, 4 if wraith else 1, 1, "glow")  # lit ribs, or a row of lights
            m.box("body", 4 * s, 11.6, -6.4, 2, 2, 2, "back")
            m.box("body", 4.5 * s, 12, -7, 1, 1, 1, "glow")
        m.bone("mouth", "body", (0, 10, -7), "skin")
        m.box("mouth", 0, 6.6, -8.4, 7, 7, 3)
        m.box("mouth", 0, 7.6, -8.8, 5, 5, 1, "mouth")
        for i in range(10):                                       # a lamprey's ring of teeth
            a = 2 * math.pi * i / 10
            x, y = 3 * math.cos(a), 3 * math.sin(a)
            m.box("mouth", x, 9.6 + y, -10.2 if not wraith else -11, 1, 1, 2 if not wraith else 3, "tooth", (-14 * math.sin(a), -14 * math.cos(a) * -1, 0))
        if wraith:
            for s in (-1, 1):
                m.limb("mouth", [(3 * s, 7, -8), (4 * s, 4, -11), (4 * s, 0.6, -10)], [1], "fin")  # barbels
        m.bone("fins", "body", (0, 10, 0), "fin")
        for s, n in ((-1, "l"), (1, "r")):
            fin = m.bone(f"fin_{n}", "fins", (4 * s, 10, 0), "fin")
            m.box(fin, 7 * s, 9.6, -5, 6, 1, 9)
            m.box(fin, 7 * s, 10, -5.4, 6, 1, 1, "back")
            tip = m.bone(f"fin_{n}_tip", fin, (10 * s, 10, 0), "fin")
            m.box(tip, 12.5 * s, 9.6, -4, 5, 1, 7)
            m.box(tip, (16 if wraith else 15.5) * s, 9.6, -2, 3 if wraith else 2, 1, 5)
            if wraith:
                for z in (3, 5):
                    m.box(tip, (12 + z / 2) * s, 9.4, z, 1, 1, 6, "glow", (0, 10 * s, 0))
        m.box("fins", 0, 14.6, -1, 1, 6 if wraith else 3, 6, "fin", (-22, 0, 0))
        m.box("fins", 0, 14.6, -2, 1, 8 if wraith else 4, 1, "back", (-22, 0, 0))
        m.bone("fins_stump", "body", (0, 10, 0), "mouth")
        for s in (-1, 1):
            m.box("fins_stump", 5 * s, 9.4, -2, 2, 1, 5)
        m.bone("tail", "body", (0, 10, 7), "skin")
        m.limb("tail", [(0, 10, 7), (0, 10, 12)], [4], flat=0.8)
        m.bone("tail_tip", "tail", (0, 10, 12), "skin")
        m.limb("tail_tip", [(0, 10, 12), (0, 10, 18 if wraith else 15)], [2])
        m.box("tail_tip", 0, 6.5, 16 if wraith else 13, 1, 8, 4, "fin")
        if wraith:
            m.box("tail_tip", 0, 5, 19, 1, 3, 4, "fin")
            m.box("tail_tip", 0, 13, 19, 1, 3, 4, "fin")

    _beat = staticmethod(lambda length, amount: {
        "fin_l": wave(length, 2, amount), "fin_r": wave(length, 2, -amount), "fin_l_tip": wave(length, 2, amount, 0.18), "fin_r_tip": wave(length, 2, -amount, 0.18)})
    CLIPS = {
        "idle": loop(3.0, **_beat(3.0, 9), body=wave(3.0, 1, 0.5, 0.25, 0.5, "position"), tail=wave(3.0, 1, 8), tail_tip=wave(3.0, 1, 12, 0.15),
                     mouth=scale((0, [1, 1, 1]), (1.5, [1.06, 1.06, 1]), (3, [1, 1, 1]))),
        "walk": loop(1.5, **_beat(1.5, 18), tail=wave(1.5, 1, 15), tail_tip=wave(1.5, 1, 22, 0.15)),
        "lunge": once(0.75, body=scale((0, [1, 1, 1]), (0.75, [1.15, 1.15, 1.15])), mouth=scale((0, [1, 1, 1]), (0.75, [1.3, 1.3, 1.3]))),
        "latch": once(0.5, mouth=scale((0, [1.3, 1.3, 1.3]), (0.5, [1, 1, 1])), tail=turn((0, [0, 20, 0]), (0.2, [0, -20, 0]), (0.5, [0, 0, 0]))),
        "gather": once(1.5, fin_l=turn((0, [0, 0, 0]), (1.5, [0, 0, 30])), fin_r=turn((0, [0, 0, 0]), (1.5, [0, 0, -30])),
                       fin_l_tip=turn((0, [0, 0, 0]), (1.5, [0, 0, 24])), fin_r_tip=turn((0, [0, 0, 0]), (1.5, [0, 0, -24]))),
        "pull": once(2.0, body=turn((0, [0, 0, 0]), (2.0, [0, 360, 0]))),
    }


class MareLurker:
    """A pit that opens under you: a collar of moon dust over a throat, two jaws of rock set with fangs and lights to
    draw you in. The jaws swing on ``maw`` and its halves."""
    BOUNDS = (3.5, 2.5)
    FORMS = {"mare_lurker": {"dust": Look("9c9aa0", "packed_earth", calm=0.8), "rock": Look("5c5a64", "hewn_stone"), "flesh": Look("6c3450", calm=0.8),
                             "deep": Look("34182c", calm=0.5), "fang": Look("ded8cc", "claw_horn", calm=0.5), "lure": Look("ffd080", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 8, 0), "dust")
        m.box("body", 0, 0, -11, 22, 6, 22)
        m.box("body", 0, 0, -12, 16, 4, 24)
        m.box("body", 0, 0, -8, 24, 4, 16)
        m.box("body", 0, 6, -9, 18, 4, 18, "rock")
        for i in range(10):                                       # a broken rim of slabs
            a = 36 * i
            m.box("body", 0, 7 + i % 2, -10.5, 6, 4, 3, "rock" if i % 3 else "dust", (-18, a, 0), (0, 8, 0))
        m.box("body", 0, 10, -6, 12, 1, 12, "flesh")
        m.box("body", 0, 10.6, -4, 8, 1, 8, "deep")
        m.bone("maw", "body", (0, 12, 0), "rock")
        for s, n in ((-1, "front"), (1, "back")):
            jaw = m.bone(f"maw_{n}", "maw", (0, 10, 7 * s), "rock")
            m.box(jaw, 0, 9, 7 * s - 1.5, 16, 6, 3, None, (12 * s, 0, 0), (0, 10, 7 * s))
            m.box(jaw, 0, 14, 7 * s - 1.5, 12, 3, 3, "dust", (12 * s, 0, 0), (0, 10, 7 * s))
            m.box(jaw, 0, 10, 5.4 * s - 0.5, 13, 5, 1, "flesh", (12 * s, 0, 0), (0, 10, 7 * s))
            for i, x in enumerate((-6, -3.6, -1.2, 1.2, 3.6, 6)):
                m.box(jaw, x, 15.6 + (abs(x) < 4), 7 * s - 0.5, 2 if i % 2 else 1, 4, 1, "fang", (-14 * s, 0, 0), (x, 15.6, 7 * s))
        m.bone("pores", "body", (0, 12, 0), "flesh")
        for s in (-1, 1):
            m.box("pores", 9 * s, 9, -3 * s - 1.5, 4, 2, 4, "rock")
            m.box("pores", 9 * s, 11, -3 * s - 0.5, 2, 1, 2)
            m.limb("pores", [(9 * s, 11, -3 * s), (8 * s, 15, -3 * s), (5 * s, 17, -2 * s)], [1])  # lures on stalks
            m.box("pores", 4.4 * s, 15.6, -2 * s - 1, 2, 2, 2, "lure")

    CLIPS = {
        "idle": loop(2.0, maw_front=wave(2.0, 0, 5, 0, -4), maw_back=wave(2.0, 0, -5, 0, 4), pores=wave(2.0, 1, 4)),
        "walk": loop(1.0, body=wave(1.0, 1, 0.5, 0.25, 0.5, "position"), maw_front=wave(1.0, 0, 8), maw_back=wave(1.0, 0, -8)),
        "tremble": once(1.0, body={**move((0, [0, -12, 0]), (1.0, [0, -12, 0])), **turn(*[(i / 10, [0, 2 if i % 2 else -2, 0]) for i in range(10)], (1.0, [0, 0, 0]))}),
        "burst": once(0.75, body=move((0, [0, -12, 0]), (0.25, [0, 4, 0]), (0.75, [0, 0, 0])),
                      maw_front=turn((0, [-30, 0, 0]), (0.25, [-30, 0, 0]), (0.4, [22, 0, 0]), (0.75, [0, 0, 0])),
                      maw_back=turn((0, [30, 0, 0]), (0.25, [30, 0, 0]), (0.4, [-22, 0, 0]), (0.75, [0, 0, 0]))),
    }


FAMILIES = {"vacuum_drifter": VacuumDrifter, "mare_lurker": MareLurker}
