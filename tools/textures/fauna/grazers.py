"""Hoofed beasts: the Reedmare (a kelpie), the Dronehorn (a Dissonance stag), the Icebreaker and the Moon's rams."""
from __future__ import annotations

import math

from .kit import Look, Mob, both, loop, move, once, quad_legs, quad_walk, scale, turn, wave


class Reedmare:
    """A river horse that looks calm until you see the weed is growing from it: wet slate hide, a mane of dripping
    reeds, white eyes, ribs like a sunk boat."""
    BOUNDS = (2.5, 3)
    FORMS = {"reedmare": {
        "hide": Look("6c7c78", "worn_leather", calm=0.7), "wet": Look("44534f", "worn_leather", calm=0.7),
        "weed": Look("4c7a3e", "turf", calm=1.2), "reed": Look("8c9a4c", calm=0.8), "hoof": Look("2f3a36", "claw_horn"),
        "eye": Look("d8ecd8", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 16, 0), "hide")
        m.box("body", 0, 12, -9, 9, 10, 8)
        m.box("body", 0, 13, -2, 10, 9, 7)
        m.box("body", 0, 13, 4, 9, 9, 6)
        m.box("body", 0, 11, -6, 7, 2, 12, "wet")
        for z in (-3, -1, 1, 3):
            m.box("body", 0, 14, z, 10.0, 6, 1, "wet")            # ribs under the wet hide
        for x, z, h in ((-3, -2, 6), (3, 1, 7), (-4, 4, 5), (2, 7, 6), (4, -5, 5)):
            m.box("body", x, 22 - h + 0.5, z, 2, h, 2, "weed", (0, 0, -6 if x > 0 else 6))  # weed laid over its back
        m.box("body", 0, 21.5, -5, 4, 1, 13, "weed")
        m.bone("neck", "body", (0, 19, -8), "hide")
        m.limb("neck", [(0, 17, -7), (0, 24, -11), (0, 28, -12)], [6, 5], flat=1.2)
        m.bone("head", "neck", (0, 27, -12), "hide")
        m.box("head", 0, 24, -17, 6, 6, 6)
        m.box("head", 0, 23, -22, 4, 5, 6, None, (8, 0, 0))
        m.box("head", 0, 22.5, -24, 4, 4, 3, "wet", (8, 0, 0))    # the soft of the nose
        for x in (-1, 1):
            m.box("head", 2 * x, 30, -13, 1, 4, 2, None, (0, 0, 10 * x))
            m.box("head", 1.3 * x, 25, -24.5, 1, 1, 1, "hoof")
        m.bone("jaw", "head", (0, 24, -14), "wet")
        m.box("jaw", 0, 22, -21, 3, 2, 8)
        m.bone("eyes", "head", (0, 27, -16), "eye")
        for x in (-1, 1):
            m.box("eyes", 3 * x, 27, -16, 1, 2, 2)
        m.bone("mane", "neck", (0, 24, -8), "weed")
        for i, (y, z) in enumerate(((31, -13), (29, -10), (27, -9), (24, -7), (21, -5))):
            m.box("mane", 0, y - 2, z, 3, 4, 3, None, (20, 0, 0))
            side = 1 if i % 2 else -1
            m.box("mane", 3 * side, y - 8 + i, z, 1, 8 - i // 2, 3, None, (0, 0, 5 * side))
            m.box("mane", -2.5 * side, y - 5, z + 1, 1, 5, 2, "reed", (0, 0, -8 * side))
        m.box("mane", 0, 28, -19, 2, 1, 6, "weed", (18, 0, 0))    # the forelock
        m.bone("mane_stump", "neck", (0, 24, -8), "wet")
        m.box("mane_stump", 0, 19, -7, 2, 2, 2)
        quad_legs(m, (3, 13, -6), (3, 14, 7), (4, 3), "hide", "hoof", hock=3, pad=(4, 3), low="wet")
        for leg, s, z in (("leg_fl_low", -1, -5), ("leg_fr_low", 1, -5), ("leg_bl_low", -1, 10), ("leg_br_low", 1, 10)):
            m.box(leg, 3 * s, 2, z - 1, 4, 3, 3, "weed")          # weed caught round the fetlocks
        m.bone("tail", "body", (0, 20, 9), "weed")
        m.limb("tail", [(0, 21, 9), (0, 16, 13), (0, 8, 14)], [3, 4])
        m.box("tail", 1.5, 5, 13, 1, 6, 2, "reed")
        m.box("tail", -1.5, 4, 14, 1, 7, 1, "reed")

    CLIPS = {
        "idle": loop(4.0, neck=wave(4.0, 0, 3), tail=wave(4.0, 2, 8), mane=wave(4.0, 2, 2, 0.2), jaw=wave(2.0, 0, 3, 0, 2)),
        "walk": loop(0.8, **both(quad_walk(0.8, 26), {"neck": wave(0.4, 0, 4), "tail": wave(0.8, 2, 8)})),
        # Dips its head to be touched; then the neck goes back and it bolts.
        "bow": once(1.0, neck=turn((0, [0, 0, 0]), (0.5, [34, 0, 0]), (1.0, [0, 0, 0])),
                    head=turn((0, [0, 0, 0]), (0.5, [12, 0, 0]), (1.0, [0, 0, 0]))),
        "bolt": once(0.5, neck=turn((0, [0, 0, 0]), (0.2, [-25, 0, 0]), (0.5, [0, 0, 0])),
                     jaw=turn((0, [0, 0, 0]), (0.2, [28, 0, 0]), (0.5, [0, 0, 0])),
                     body=turn((0, [0, 0, 0]), (0.2, [-10, 0, 0]), (0.5, [0, 0, 0]))),
    }


class Dronehorn:
    """A stag gone to slate and shardglass: legs like drawn wire, plate antlers that ring, glass through the shoulder."""
    BOUNDS = (2.5, 3)
    FORMS = {"dronehorn": {
        "hide": Look("5a5872", "felted_wool", calm=0.8), "pale": Look("8a88a2", "felted_wool", calm=0.6),
        "dark": Look("35334a", "felted_wool"), "shard": Look("b070e8", glow=True), "vein": Look("7c4cc0", glow=True),
        "eye": Look("f0d8ff", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 15, 0), "hide")
        m.box("body", 0, 12, -8, 8, 9, 7)
        m.box("body", 0, 13, -2, 7, 7, 6)
        m.box("body", 0, 13, 3, 7, 8, 5)
        m.box("body", 0, 12, -5, 6, 1, 11, "pale")
        m.box("body", 0, 20.5, -7, 4, 1, 14, "dark")
        for x, y, z, h, rx, rz in ((-3, 19, -5, 5, -20, 24), (2, 20, -3, 4, -30, -10), (-1, 20, 0, 3, -36, 8), (3, 18, -6, 3, -10, -32)):
            m.box("body", x, y, z, 2, h, 2, "shard", (rx, 0, rz))  # glass grown out of the withers
        for x in (-1, 1):
            m.box("body", 4 * x, 14, -5, 1, 4, 1, "vein", (0, 0, 18 * x))
            m.box("body", 3.5 * x, 15, 0, 1, 1, 4, "vein", (20, 0, 0))
        m.bone("neck", "body", (0, 19, -7), "hide")
        m.limb("neck", [(0, 17, -6), (0, 23, -10)], [5], flat=1.2)
        m.box("neck", 0, 15, -10, 4, 6, 3, "pale", (-28, 0, 0))   # the throat's beard
        m.bone("head", "neck", (0, 22, -10), "hide")
        m.box("head", 0, 21, -14, 5, 5, 5)
        m.box("head", 0, 20, -18, 3, 4, 5, None, (8, 0, 0))
        m.box("head", 0, 20, -19, 3, 2, 1, "dark")
        for x in (-1, 1):
            m.box("head", 3.5 * x, 23, -11, 3, 1, 2, "pale", (0, 18 * x, -18 * x))
        m.bone("eyes", "head", (0, 23, -13), "eye")
        for x in (-1, 1):
            m.box("eyes", 2.5 * x, 23, -13.5, 1, 1, 1)
        m.bone("antlers", "head", (0, 25, -11), "shard")
        for x in (-1, 1):
            m.rod("antlers", (1.5 * x, 25, -11), (5 * x, 28, -10), 2, 2, "dark", 0.5)
            m.box("antlers", 7.5 * x, 27, -11, 6, 4, 1, None, (0, 12 * x, -24 * x))  # the plate
            for i, (dx, h) in enumerate(((5, 5), (7.5, 7), (10, 6), (12, 4))):
                m.box("antlers", dx * x, 30 - i * 0.2 + i, -11, 1, h, 1, None, (-8, 0, -(6 + 8 * i) * x))
            m.rod("antlers", (3 * x, 26, -11), (4 * x, 28, -16), 1, 1, None, 0.5)
        m.bone("antlers_stump", "head", (0, 25, -11), "dark")
        for x in (-1, 1):
            m.box("antlers_stump", 2 * x, 25, -12, 2, 2, 2)
        quad_legs(m, (2.5, 14, -6), (2.5, 15, 6), (3, 2), "hide", "dark", hock=3.5, pad=(3, 2), low="dark")
        m.bone("tail", "body", (0, 19, 8), "pale")
        m.box("tail", 0, 16, 7.5, 3, 4, 2, None, (-20, 0, 0))

    CLIPS = {
        "idle": loop(4.0, tail=wave(4.0, 1, 14), neck=wave(4.0, 0, 2.5), head=wave(4.0, 1, 5, 0.2)),
        "walk": loop(0.8, **both(quad_walk(0.8, 24), {"neck": wave(0.4, 0, 3)})),
        # Lowers its head and the antlers shake faster and faster; then they ring.
        "hum": once(3.0, neck=turn((0, [0, 0, 0]), (0.5, [24, 0, 0]), (3.0, [24, 0, 0])),
                    antlers=turn(*[(t / 10, [0, 0, (1 + t / 12) * (1 if t % 2 else -1)]) for t in range(31)])),
        "ring": once(0.5, antlers=scale((0, [1, 1, 1]), (0.1, [1.25, 1.25, 1]), (0.5, [1, 1, 1])),
                     neck=turn((0, [24, 0, 0]), (0.1, [-14, 0, 0]), (0.5, [0, 0, 0]))),
    }


class Icebreaker:
    """A musk ox built like a ship's prow: a frozen hump, a skirt of rimed wool to the knees, horns of blue ice."""
    BOUNDS = (3, 2.5)
    FORMS = {"icebreaker": {
        "wool": Look("566070", "coarse_fur", calm=1.0), "dark": Look("38404e", "coarse_fur"),
        "rime": Look("d8e6f0", "coarse_fur", calm=0.5), "ice": Look("8fc4ea", "storm_glass", calm=0.7),
        "skin": Look("454a56", "worn_leather"), "hoof": Look("22262e", "claw_horn"), "eye": Look("c8ecff", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        m.bone("body", "root", (0, 14, 0), "wool")
        m.box("body", 0, 9, -8, 13, 12, 9)
        m.box("body", 0, 9, 0, 12, 10, 8)
        for x in (-1, 1):                                         # the skirt, in uneven locks
            for z, low, d in ((-8, 5, 4), (-4, 4, 4), (0, 6, 4), (4, 5, 4)):
                m.box("body", 6.5 * x, low, z, 2, 15 - low, d, "dark" if z % 8 else "wool", (0, 0, 3 * x))
        m.box("body", 0, 5, -8, 8, 5, 2, "dark")                  # the breast
        m.box("body", 0, 7, 7, 10, 9, 2, "dark", (-6, 0, 0))
        m.bone("hump", "body", (0, 20, -4), "rime")
        m.box("hump", 0, 20, -8, 10, 3, 9)
        m.box("hump", 0, 22, -7, 7, 3, 6)
        for x, z, h, rx, rz in ((-3, -6, 5, -14, 18), (2, -5, 6, -20, -12), (0, -2, 5, -34, 4), (-2, 1, 4, -40, 10), (3, 0, 4, -30, -22)):
            m.box("hump", x, 23, z, 2, h, 2, "ice", (rx, 0, rz))
        m.box("hump", 0, 18.6, 0, 9, 1, 7, None)
        m.bone("head", "body", (0, 13, -8), "wool")
        m.box("head", 0, 9, -14, 9, 8, 7)
        m.box("head", 0, 8, -18, 6, 6, 5, "skin", (8, 0, 0))
        m.box("head", 0, 8, -19, 5, 3, 2, "dark", (8, 0, 0))
        m.box("head", 0, 5, -13, 5, 5, 4, "dark", (14, 0, 0))     # the beard
        m.box("head", 0, 16, -15, 8, 3, 6, "rime")                # the boss between the horns
        for x in (-1, 1):
            m.box("head", 5.5 * x, 13, -10, 4, 2, 2, "dark", (0, 16 * x, 24 * x))
        m.bone("eyes", "head", (0, 13, -14), "eye")
        for x in (-1, 1):
            m.box("eyes", 3.5 * x, 13, -14.5, 2, 1, 1)
        m.bone("horns", "head", (0, 15, -14), "ice")
        for x in (-1, 1):
            m.limb("horns", [(3 * x, 17, -13), (8 * x, 15, -13), (9 * x, 11, -17), (8 * x, 12, -22), (7 * x, 15, -25)],
                   [4, 4, 3, 2])
        m.bone("horns_stump", "head", (0, 15, -14), "ice")
        for x in (-1, 1):
            m.box("horns_stump", 5 * x, 14, -15, 3, 3, 3)
        quad_legs(m, (4, 10, -5), (4, 10, 5), (5, 4), "dark", "hoof", hock=1.5, pad=(5, 2), low="skin")

    CLIPS = {
        "idle": loop(4.0, head=wave(4.0, 1, 5), hump=wave(4.0, 0, 0.6)),
        "walk": loop(0.9, **both(quad_walk(0.9, 20, lift=22), {"head": wave(0.45, 0, 3), "body": wave(0.9, 2, 1.5)})),
        "paw": once(1.25, head=turn((0, [0, 0, 0]), (0.4, [25, 0, 0]), (1.25, [25, 0, 0])),
                    leg_fl=turn((0, [0, 0, 0]), (0.3, [-35, 0, 0]), (0.6, [10, 0, 0]), (0.9, [-35, 0, 0]), (1.25, [0, 0, 0])),
                    leg_fl_low=turn((0, [0, 0, 0]), (0.2, [40, 0, 0]), (0.6, [0, 0, 0]), (0.8, [40, 0, 0]), (1.25, [0, 0, 0]))),
        "ram": once(0.5, head=turn((0, [25, 0, 0]), (0.15, [-30, 0, 0]), (0.5, [0, 0, 0])),
                    body=turn((0, [4, 0, 0]), (0.15, [-8, 0, 0]), (0.5, [0, 0, 0]))),
    }


class MoonRam:
    """A ram of the airless flats: pitted bone-grey fleece like cratered ground, slate legs, spiral horns. The Ringhorn's
    horns close into full rings, banded with glass, and the fleece hangs in plates."""
    BOUNDS = (2.5, 2.5)
    FORMS = {
        "moonram": {"fleece": Look("b4b2ae", "hewn_stone", calm=0.8), "pit": Look("7e7c7c", "hewn_stone"),
                    "hide": Look("56545c", "felted_wool"), "horn": Look("cfc4a8", "claw_horn", calm=0.8),
                    "band": Look("8f866f", "claw_horn"), "hoof": Look("2b2a30", "claw_horn"), "eye": Look("f0c860", glow=True)},
        "ringhorn": {"fleece": Look("8c8f9c", "hewn_stone", calm=0.9), "pit": Look("565a68", "hewn_stone"),
                     "hide": Look("3a3b48", "felted_wool"), "horn": Look("dad3c0", "claw_horn", calm=0.8),
                     "band": Look("6cc0e0", glow=True), "hoof": Look("20202a", "claw_horn"), "eye": Look("8ce4ff", glow=True)}}

    @staticmethod
    def build(m: Mob, form: str) -> None:
        ring = form == "ringhorn"
        m.bone("body", "root", (0, 12, 0), "fleece")
        m.box("body", 0, 10, -9, 12, 10, 9)
        m.box("body", 0, 10, -1, 11, 9, 10)
        m.box("body", 0, 9, -6, 9, 1, 12, "pit")
        for x, y, z, w, h, d in ((-5, 13, -7, 3, 5, 5), (5, 14, -2, 3, 5, 5), (-5, 12, 1, 3, 5, 5), (5, 11, 4, 3, 5, 4),
                                 (-2, 18, -6, 5, 3, 5), (3, 18, -1, 5, 3, 5), (-3, 17, 3, 5, 3, 5), (0, 12, 7, 7, 6, 3)):
            m.box("body", x, y, z, w, h, d)                       # the fleece stands in clumps
        for x, y, z in ((-6.2, 15, -5), (6.2, 16, 0), (-6.2, 14, 3)):
            m.box("body", x, y, z, 1, 2, 2, "pit")                # craters in it
        m.box("body", 1, 20.6, -3, 3, 1, 3, "pit")
        if ring:
            for x in (-1, 1):
                for z in (-8, -3, 2):
                    m.box("body", 6.5 * x, 8, z, 2, 9, 5, "fleece", (0, 0, 7 * x))
            for z in (-5, -1, 3):
                m.box("body", 0, 20, z, 3, 4, 2, "band", (-30, 0, 0))
        m.bone("head", "body", (0, 16, -9), "hide")
        m.box("head", 0, 13, -14, 7, 7, 6)
        m.box("head", 0, 12, -18, 5, 5, 5, None, (10, 0, 0))
        m.box("head", 0, 12, -19, 4, 2, 1, "hoof")
        m.box("head", 0, 19, -14, 6, 2, 5, "fleece")
        for x in (-1, 1):
            m.box("head", 4.5 * x, 15, -11, 3, 1, 2, None, (0, 14 * x, 28 * x))
        m.bone("eyes", "head", (0, 16, -14), "eye")
        for x in (-1, 1):
            m.box("eyes", 3 * x, 16, -14.5, 2, 1, 1)
        m.bone("horns", "head", (0, 19, -12), "horn")
        for x in (-1, 1):
            turns, r0 = (1.15, 5.0) if ring else (0.85, 4.4)
            pts = []
            n = 9 if ring else 7
            for i in range(n + 1):                                # a spiral in the side plane, drifting outward
                a = math.radians(100) + 2 * math.pi * turns * i / n
                r = r0 * (1 - 0.35 * i / n)
                pts.append(((3.5 + 3.5 * i / n) * x, 16.5 + r * math.sin(a), -9.5 - r * math.cos(a) * -1))
            for i, (a, b) in enumerate(zip(pts, pts[1:])):
                w = max(1, round((4 if ring else 4) * (1 - 0.65 * i / n)))
                m.rod("horns", a, b, w, w, "band" if i % 3 == 2 else None, 0.5)
        m.bone("horns_stump", "head", (0, 19, -12), "band")
        for x in (-1, 1):
            m.box("horns_stump", 3.5 * x, 18, -13, 2, 2, 2)
        quad_legs(m, (3.5, 11, -6), (3.5, 12, 6), (4, 3), "hide", "hoof", hock=2, pad=(4, 2))
        m.bone("tail", "body", (0, 17, 9), "fleece")
        m.box("tail", 0, 14, 9, 3, 4, 2, None, (-14, 0, 0))

    CLIPS = {
        "idle": loop(3.0, head=wave(3.0, 0, 4, 0, 2), tail=wave(1.5, 2, 8)),
        "walk": loop(0.8, **both(quad_walk(0.8, 22), {"head": wave(0.4, 0, 3)})),
        "lower": once(1.0, head=turn((0, [0, 0, 0]), (0.3, [35, 0, 0]), (1.0, [35, 0, 0])),
                      leg_fl=turn((0, [0, 0, 0]), (0.25, [-30, 0, 0]), (0.5, [0, 0, 0]), (0.75, [-30, 0, 0]), (1.0, [0, 0, 0])),
                      leg_fl_low=turn((0, [0, 0, 0]), (0.2, [40, 0, 0]), (0.5, [0, 0, 0]), (0.7, [40, 0, 0]), (1.0, [0, 0, 0]))),
        "charge": once(0.6, head=turn((0, [35, 0, 0]), (0.6, [35, 0, 0]))),
        "rear": once(1.25, body={**turn((0, [0, 0, 0]), (0.5, [-35, 0, 0]), (1.25, [-35, 0, 0])), **move((0, [0, 0, 0]), (0.5, [0, 3.2, 0]), (1.25, [0, 3.2, 0]))},
                     leg_bl=turn((0, [0, 0, 0]), (0.5, [35, 0, 0]), (1.25, [35, 0, 0])),
                     leg_br=turn((0, [0, 0, 0]), (0.5, [35, 0, 0]), (1.25, [35, 0, 0])),
                     leg_fl_low=turn((0, [0, 0, 0]), (0.5, [50, 0, 0]), (1.25, [50, 0, 0])),
                     leg_fr_low=turn((0, [0, 0, 0]), (0.5, [60, 0, 0]), (1.25, [60, 0, 0]))),
        "stamp": once(0.5, body={**turn((0, [-35, 0, 0]), (0.15, [5, 0, 0]), (0.5, [0, 0, 0])), **move((0, [0, 3.2, 0]), (0.15, [0, 0, 0]), (0.5, [0, 0, 0]))},
                      leg_bl=turn((0, [35, 0, 0]), (0.15, [0, 0, 0])), leg_br=turn((0, [35, 0, 0]), (0.15, [0, 0, 0])),
                      leg_fl_low=turn((0, [50, 0, 0]), (0.15, [0, 0, 0])), leg_fr_low=turn((0, [60, 0, 0]), (0.15, [0, 0, 0]))),
    }


FAMILIES = {"reedmare": Reedmare, "dronehorn": Dronehorn, "icebreaker": Icebreaker, "moon_ram": MoonRam}
