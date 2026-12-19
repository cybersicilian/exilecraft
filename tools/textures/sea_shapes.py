"""The twenty-five sea creatures' shapes and skins (#3624), one function each: what tools/textures/sea_creatures.py
packs, paints and writes out as client/sea/SeaShapes.java.

Each is built to be told by its outline: a whale's fluke and long flippers, a shark's fin and tail, a moray's ribbon,
a lionfish's spines. Bodies are stepped slabs (nose to tail), so a back curves; fins are planes with their outline cut
out (sea_paint.Masks). Sizes are in model pixels and each creature's ``scale`` keeps its texels near vanilla's: the
giants are drawn at 1.5 to 2, everything else near 1. Part names and roles are what the game's model class moves
(SeaCreatureRenderer.Model): tail, fluke, fin, leg, sway, wave, jaw, bell, rope, pack.
"""
from __future__ import annotations

import math
from dataclasses import dataclass

from sea_kit import Box, Mask, Part, Texel
from sea_paint import RGB, Eye, Marks, Masks as M, Skin, blotch, lit, mix, noise, rgb

Slab = tuple  # (length, width, height[, how far its middle sits below the spine[, material]])


@dataclass
class Creature:
    root: Part
    scale: float
    skin: Skin


@dataclass
class Fish:
    """A chain of segments, head first: ``parts[0]`` is the head and trunk, the rest sway behind it."""
    parts: list[Part]
    nose: float       # the nose's z on the creature
    y: float          # the spine's height
    end: float        # the last segment's length: where a tail fin hangs

    @property
    def body(self) -> Part:
        return self.parts[0]

    @property
    def last(self) -> Part:
        return self.parts[-1]


def slab(z: float, s: Slab) -> Box:
    d, w, h = s[0], s[1], s[2]
    dy = s[3] if len(s) > 3 else 0
    return Box(-w / 2, dy - h / 2, z, w, h, d, s[4] if len(s) > 4 else "body")


def fish(y: float, head: list[Slab], tails: list[list[Slab]], role: str = "tail", sway: float = 0.25) -> Fish:
    total = sum(s[0] for s in head) + sum(s[0] for seg in tails for s in seg)
    front = sum(s[0] for s in head)
    body = Part("body", (0, y, -total / 2 + front))
    z = -front
    for s in head:
        body.boxes.append(slab(z, s))
        z += s[0]
    parts, last, off = [body], body, 0.0
    for i, seg in enumerate(tails, 1):
        last = last.add(Part(f"seg{i}", (0, 0, off), [], role, i * 0.7, sway))
        z = 0.0
        for s in seg:
            last.boxes.append(slab(z, s))
            z += s[0]
        off = z
        parts.append(last)
    return Fish(parts, -total / 2, y, off)


def upright(part: Part, z: float, top: float, h: int, d: int, mask: Mask | None, key: str = "fin") -> None:
    """A fin standing on a back whose top is at ``top``."""
    part.boxes.append(Box(0, top - h, z, 0, h, d, key, mask))


def hanging(part: Part, z: float, bottom: float, h: int, d: int, mask: Mask | None, key: str = "fin") -> None:
    part.boxes.append(Box(0, bottom, z, 0, h, d, key, M.upside(mask) if mask else None))


def pair(part: Part, name: str, x: float, y: float, z: float, w: int, d: int, mask: Mask | None, role: str = "fin",
         amp: float = 0.3, droop: float = 0.35, key: str = "fin", sweep: float = 0.0) -> None:
    """Two flat fins, one a side, rooted at the body."""
    part.add(Part(f"{name}_l", (x, y, z), [Box(0, 0, 0, w, 0, d, key, mask)], role, 0, amp, (0, -sweep, droop)))
    part.add(Part(f"{name}_r", (-x, y, z), [Box(-w, 0, 0, w, 0, d, key, M.flip(mask) if mask else None)], role, math.pi, amp, (0, sweep, -droop)))


def tail_fin(f: Fish, h: int, d: int, mask: Mask, amp: float = 0.45) -> None:
    f.last.add(Part("tailfin", (0, 0, f.end), [Box(0, -h / 2, 0, 0, h, d, "fin", mask)], "tail", len(f.parts) * 0.7, amp))


def flukes(f: Fish, w: int, d: int) -> None:
    f.last.add(Part("tailfin", (0, 0, f.end), [Box(-w / 2, 0, 0, w, 0, d, "fin", M.fluke)], "fluke", len(f.parts) * 0.7, 0.35))


def upper(t: Texel) -> bool:
    """On the back or flank, not the belly."""
    return t.face == "top" or (t.face != "bottom" and (t.j + 0.5) / t.fh <= 0.72)


def mottle(cell: float, radius: float, k: float, seed: int = 1, chance: float = 0.7, keys: tuple[str, ...] = ("body",),
           everywhere: bool = False) -> Marks:
    """Blotches a shade darker (k under 1) or paler, on the back and flanks."""
    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key in keys and not t.box.plane and (everywhere or upper(t)) and blotch(t, cell, radius, seed, chance) >= 0:
            return lit(c, k)
        return None
    return marks


def both(*fs: Marks) -> Marks:
    def marks(t: Texel, c: RGB):
        alpha = None
        for f in fs:
            m = f(t, c)
            if m is not None:
                c = m[:3]
                alpha = m[3] if len(m) == 4 else alpha
        return (*c, alpha) if alpha is not None else c
    return marks


def crab(w: int, d: int, h: int, y: float, legs: int, leg: int, shin: int, splay: float = 0.45) -> Part:
    """A crab's shell and its walking legs, each a thigh out to the side and a shin down to the floor."""
    body = Part("body", (0, y, 0), [Box(-w / 2, -h, -d / 2, w, h, d)])
    for i in range(legs):
        z = -d / 2 + (i + 0.5) * d / legs
        for side, sx in (("l", 1), ("r", -1)):
            thigh = body.add(Part(f"leg_{side}{i}", (sx * w / 2, -1, z), [Box(0 if sx > 0 else -leg, -0.5, -0.5, leg, 1, 1, "limb")],
                                  "leg", i * 1.6 + (0 if sx > 0 else math.pi), 0.3, (0, sx * (i - (legs - 1) / 2) * -0.25, sx * -splay)))
            thigh.add(Part(f"leg_{side}{i}_shin", (sx * leg, 0, 0), [Box(-0.5, 0, -0.5, 1, shin, 1, "limb")], "", 0, 0, (0, 0, sx * (splay - 0.25))))
    return body


# ---- Whales and the walrus -------------------------------------------------------------------------------------------

def narwhal() -> Creature:
    f = fish(15, [(4, 8, 8, 1), (5, 12, 11, 0.5), (9, 14, 13), (8, 14, 13)], [[(8, 12, 11), (6, 9, 8)], [(6, 6, 6), (4, 4, 4)]], "fluke")
    f.body.boxes.append(Box(1, 0, -26 - 22, 1, 1, 22, "horn"))
    flukes(f, 20, 8)
    pair(f.body, "fin", 6.5, 4, -15, 7, 5, M.flipper)

    def tusk(t: Texel, c: RGB) -> RGB | None:
        return lit(c, 0.8) if t.box.key == "horn" and int(t.P[2] + t.i + t.j) % 3 == 0 else None
    skin = Skin(dict(body=("6f7b86", "a9b2b8", "e9ebe6"), fin=("5d6872",), horn=("efe8d2",)),
                both(mottle(4, 1.9, 0.66, 1, 0.75), mottle(3, 1.1, 0.8, 2, 0.5, everywhere=True), tusk),
                (Eye(f.nose + 7, 16, 1),), line=(0.35, 0.8))
    return Creature(f.body, 1.25, skin)


def beluga() -> Creature:
    f = fish(15, [(3, 6, 5, 2.5), (5, 11, 11, -0.5), (8, 13, 12), (8, 14, 13)], [[(8, 12, 11), (6, 9, 8)], [(5, 6, 6), (3, 4, 4)]], "fluke")
    flukes(f, 18, 7)
    pair(f.body, "fin", 6.5, 4, -14, 6, 6, M.rounded)

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "body" and abs(t.n[0]) > 0.7 and 0 <= t.P[2] - (f.nose + 1) < 6 and abs(t.P[1] - 18.5) < 0.6:
            return lit(c, 0.78)  # the smile
        if t.box.key == "body" and abs(t.P[2] - (f.nose + 16)) < 0.6 and t.face != "bottom":
            return lit(c, 0.93)  # the neck's crease
        return None
    skin = Skin(dict(body=("f4f5f2", "e6eae9", "d3dbdc"), fin=("d5dcdd",)), marks, (Eye(f.nose + 8, 16, 1),), grain=0.6)
    return Creature(f.body, 1.25, skin)


def humpback_whale() -> Creature:
    f = fish(13, [(6, 12, 8, 1.5), (10, 18, 14, 0.5), (12, 22, 18), (10, 22, 19)], [[(10, 19, 16), (8, 14, 12)], [(8, 10, 9), (8, 6, 6), (6, 4, 4)]], "fluke", 0.2)
    flukes(f, 34, 12)
    pair(f.body, "fin", 10.5, 6, -20, 26, 8, M.knobbed, amp=0.25, droop=0.45, key="flipper", sweep=0.5)
    upright(f.parts[1], 6, -8, 4, 7, M.hump)

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key != "body":
            return None
        z = t.P[2] - f.nose
        low = t.face == "bottom" or (abs(t.n[0]) > 0.7 and (t.j + 0.5) / t.fh > 0.6)
        if z < 36 and low and int(t.P[0] if t.face == "bottom" else t.P[1]) % 2 == 0:
            return lit(c, 0.74)                      # the throat's pleats
        if z < 16 and t.face == "top" and noise(t.P[0] / 2, t.P[2] / 2, 5) < 0.3 and int(t.P[0]) % 2 == 0 and int(t.P[2]) % 2 == 0:
            return lit(c, 1.5)                       # the knobs on its head
        if upper(t) and blotch(t, 9, 1.6, 4, 0.35) >= 0:
            return rgb("d9dcd4")                     # barnacles
        return None
    skin = Skin(dict(body=("2b323c", "343c47", "dfe2de"), fin=("272e37",), flipper=("c9cfce",)), marks,
                (Eye(f.nose + 15, 17, 2),), line=(0.4, 0.74), rays={"fin": "a"})
    return Creature(f.body, 2.0, skin)


def walrus() -> Creature:
    b = Part("body", (0, 17, 0), [Box(-7, -6, -13, 14, 12, 13), Box(-8, -5, 0, 16, 11, 11), Box(-5, -1, 11, 10, 7, 6)])
    b.add(Part("head", (0, -3, -13), [Box(-4.5, -4.5, -8, 9, 9, 8, "head"), Box(-4.5, 0.5, -10, 9, 5, 2, "pad"),
                                     Box(-3.5, 4.5, -9, 2, 8, 2, "horn"), Box(1.5, 4.5, -9, 2, 8, 2, "horn")], "wave", 0, 0.08))
    for side, sx in (("l", 1), ("r", -1)):
        b.add(Part(f"flipper_{side}", (sx * 7, 5, -9), [Box(0 if sx > 0 else -8, 0, -3, 8, 2, 6, "fin")], "leg", 0 if sx > 0 else math.pi, 0.4, (0, sx * 0.3, sx * 0.25)))
        b.add(Part(f"hind_{side}", (sx * 3, 4.5, 16), [Box(-3, 0, 0, 6, 2, 8, "fin")], "leg", math.pi if sx > 0 else 0, 0.3, (0, sx * 0.35, 0)))

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "pad" and t.face == "north" and t.i % 2 == 1 and t.j % 2 == 1:
            return rgb("f3ead6")                     # whiskers
        if t.box.key == "body" and abs(t.n[0]) > 0.7 and noise(t.P[2] / 3, 9) < 0.4 and int(t.P[2]) % 3 == 0 and t.j % 4 != 0:
            return lit(c, 0.86)                      # folds of hide
        return None
    skin = Skin(dict(body=("8f6248", "9d6e52", "b98a6c"), head=("9a6a4e", "a87659", "b98a6c"), pad=("c79a80",), fin=("6b4633", "5f3f2e", "7a5340"), horn=("f1e9d3",)),
                both(mottle(5, 1.6, 0.88, 3, 0.5, ("body", "head")), marks), (Eye(-18.5, 12, 1, keys=("head",)),))
    return Creature(b, 1.1, skin)


# ---- Sharks ----------------------------------------------------------------------------------------------------------

def basking_shark() -> Creature:
    f = fish(13, [(5, 6, 5, -3), (8, 14, 14), (10, 16, 15), (10, 14, 13)], [[(10, 11, 10), (8, 8, 8)], [(8, 5, 6), (6, 3, 4)]])
    tail_fin(f, 24, 14, M.shark_tail)
    upright(f.body, -12, -7.5, 11, 10, M.dorsal)
    upright(f.parts[2], 1, -3, 4, 4, M.dorsal)
    pair(f.body, "fin", 7.5, 5, -18, 12, 7, M.flipper, droop=0.5, sweep=0.35)
    pair(f.parts[1], "pelvic", 4, 4, 9, 5, 4, M.flipper, amp=0.1, droop=0.7)
    f.body.add(Part("jaw", (0, 4, -20), [Box(-6, 0, -8, 12, 3, 8, "belly")], "jaw", 0, 0.5))

    def marks(t: Texel, c: RGB) -> RGB | None:
        z = t.P[2] - f.nose
        if t.box.key == "body" and t.face == "north" and 5 <= z < 6 and 1 < t.i < t.fw - 2 and t.j > 3:
            return rgb("2a1d22") if (t.i + t.j) % 3 else rgb("d8d2c4")     # the open mouth and its rakers
        if t.box.key == "body" and abs(t.n[0]) > 0.7 and 13 <= z < 23 and int(z) % 2 == 1 and 1 < t.j < t.fh - 1:
            return lit(c, 0.6)                                             # five gill slits, nearly round the head
        return None
    skin = Skin(dict(body=("4f5559", "62686a", "c4c6c0"), fin=("43494d",), belly=("c9cbc5", "b9bbb5", "d4d6d0")),
                both(mottle(5, 2.0, 0.85, 5, 0.6), marks), (Eye(f.nose + 7, 11, 1),), rays={"fin": "a"})
    return Creature(f.body, 1.5, skin)


def whale_shark() -> Creature:
    f = fish(13, [(6, 20, 7, 1), (10, 22, 11), (10, 20, 13), (10, 18, 13)], [[(10, 14, 11), (8, 10, 9)], [(8, 6, 7), (6, 4, 5)]], sway=0.2)
    tail_fin(f, 28, 16, M.shark_tail, 0.4)
    upright(f.parts[1], -2, -5.5, 10, 9, M.dorsal)
    upright(f.parts[2], 2, -3.5, 4, 4, M.dorsal)
    pair(f.body, "fin", 10, 4, -22, 14, 8, M.flipper, droop=0.3, sweep=0.4)

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "body" and t.face == "north" and t.P[2] < f.nose + 1 and 3 <= t.j <= 4 and 1 < t.i < t.fw - 2:
            return rgb("1f2a36")                                           # the wide mouth
        if t.box.key != "body" or not upper(t):
            return None
        su, sv = (t.P[2], abs(t.P[0])) if t.face == "top" else (t.P[2], t.P[1])
        if int(su) % 6 == 0 and int(sv) % 2 == 0:
            return rgb("b9c8d2")                                           # pale bars
        if int(su) % 3 == 1 and int(sv) % 3 == 1:
            return rgb("eef2ee")                                           # the stars between them
        return None

    def fins(t: Texel, c: RGB) -> RGB | None:
        return rgb("e3e9e6") if t.box.plane and c == rgb("31475c") and noise(t.i / 2, t.j / 2, 3) < 0.16 else None
    skin = Skin(dict(body=("31475c", "3d566c", "e4e7e2"), fin=("31475c",)), both(marks, fins), (Eye(f.nose + 5, 13, 1),), line=(0.4, 0.75), grain=0.5)
    return Creature(f.body, 2.0, skin)


# ---- Eels and ribbons ------------------------------------------------------------------------------------------------

def crests(f: Fish, top: int, bottom: int, skip_head: float = 0, key: str = "fin") -> None:
    """A ribbon of fin along the back, and one beneath, the length of the fish."""
    for n, p in enumerate(f.parts):
        z0 = min(b.z for b in p.boxes if b.key == "body") + (skip_head if n == 0 else 0)
        for b in [b for b in p.boxes if b.key == "body" and b.z >= z0]:
            if top:
                p.boxes.append(Box(0, b.y - top, b.z, 0, top, b.d, key, M.ridge))
            if bottom:
                p.boxes.append(Box(0, b.y + b.h, b.z, 0, bottom, b.d, key, M.upside(M.ridge)))


def wolf_eel() -> Creature:
    f = fish(20, [(2, 4, 4, 1), (7, 6, 7)], [[(7, 4, 6)], [(7, 4, 5)], [(7, 3, 5)], [(6, 3, 4)], [(6, 2, 3)]], sway=0.3)
    crests(f, 3, 2, skip_head=5)
    f.body.add(Part("jaw", (0, 2, -2), [Box(-3, 0, -7, 6, 2, 7, "belly")], "jaw", 0, 0.4))
    pair(f.body, "fin", 3, 1, -3, 4, 4, M.fan, droop=0.9)

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key != "body" or not upper(t):
            return None
        d = blotch(t, 5, 1.7, 6, 0.8)
        return None if d < 0 else rgb("2d3035") if d > 0.45 else rgb("a9adab")   # dark spots, each in a pale ring
    skin = Skin(dict(body=("5f6468", "70757a", "9a9d9b"), fin=("484c51",), belly=("8c8f8d", "7e8180", "a3a6a3")),
                marks, (Eye(f.nose + 3, 18, 1, ring="8a8d8c"),), rays={"fin": "b"})
    return Creature(f.body, 1.0, skin)


def moray() -> Creature:
    f = fish(20, [(3, 3, 3, 0.5), (6, 4, 5)], [[(6, 4, 6)], [(6, 4, 6)], [(6, 4, 5)], [(6, 3, 5)], [(5, 3, 4)], [(5, 2, 3)]], sway=0.32)
    crests(f, 2, 1, skip_head=5)
    f.body.add(Part("jaw", (0, 1.5, -3), [Box(-1.5, 0, -6, 3, 1, 6, "belly")], "jaw", 0, 0.5))

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.plane:
            return lit(c, 0.7) if noise(t.P[2] / 2, 4) < 0.4 else None
        if t.box.key == "body" and blotch(t, 3.6, 1.15, 8, 0.7) >= 0:
            return rgb("3a2a18")                                           # a leopard's net of dark blotches
        return None
    skin = Skin(dict(body=("c9a544", "d3b352", "e2cb78"), fin=("b9953a",), belly=("ecdba0", "e2cf8c", "f1e4b4")), marks,
                (Eye(f.nose + 3, 19, 1, colour="101014", ring="f3ead0"),))
    return Creature(f.body, 1.25, skin)


def oarfish() -> Creature:
    f = fish(18, [(3, 2, 6, 1), (7, 2, 9)], [[(10, 2, 9)], [(10, 2, 8)], [(10, 2, 7)], [(10, 2, 6)], [(10, 2, 5)], [(10, 1, 4)], [(10, 1, 3)]], sway=0.22)
    crests(f, 3, 0, skip_head=3, key="crest")
    upright(f.body, -9, -4.5, 12, 7, M.spines(4, 0.15), "crest")
    for side, sx in (("l", 1), ("r", -1)):
        f.body.add(Part(f"oar_{side}", (sx * 1, 4, -4), [Box(0, 0, -1, 0, 16, 3, "crest", M.upside(M.leaf))], "sway", 0 if sx > 0 else 1.6, 0.2, (0.5, 0, sx * -0.35)))

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key != "body":
            return None
        if abs(t.n[0]) > 0.7 and blotch(t, 5, 1.2, 9, 0.6) >= 0:
            return rgb("5d6b78")                                           # dark dashes down a silver flank
        return rgb("8fa6c0") if t.P[2] < f.nose + 6 and t.j < 3 else None   # the blue of its brow
    skin = Skin(dict(body=("c3ccd4", "dbe1e5", "eef1f2"), crest=("cf2f3a",)), marks, (Eye(f.nose + 3, 17, 2, ring="e9ecee"),), rays={"crest": "b"}, grain=0.5)
    return Creature(f.body, 1.5, skin)


def gulper_eel() -> Creature:
    f = fish(16, [(12, 7, 2, -1), (6, 5, 5)], [[(6, 4, 4)], [(6, 3, 3)], [(6, 2, 2)], [(7, 1, 1)], [(7, 1, 1)], [(7, 1, 1)], [(7, 1, 1)]], sway=0.3)
    f.body.add(Part("jaw", (0, 1, -4), [Box(-3.5, 0, -14, 7, 6, 9, "pouch"), Box(-2.5, 0, -5, 5, 3, 5, "pouch")], "jaw", 0, 0.6))
    lamp = f.last.add(Part("lamp", (0, 0, f.end), [Box(-1, -1, 0, 2, 2, 2, "lamp"), Box(0, -3, 1, 0, 6, 4, "lamp", M.rays(3, 0.2))]))
    del lamp

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "pouch":
            if t.face == "top":
                return rgb("4a1a2a") if 0 < t.i < t.fw - 1 and t.j < t.fh - 1 else rgb("d8d2c8") if (t.i + t.j) % 2 else None   # the open mouth, teeth at its rim
            if abs(t.n[0]) > 0.7 and int(t.P[2]) % 3 == 0:
                return lit(c, 1.5)                                         # the pouch's folds
        return None
    skin = Skin(dict(body=("17181d", "1e1f26", "2a2b33"), pouch=("241c26", "2b222d", "3a2e3b"), lamp=("ff8ab0",)), marks,
                (Eye(f.nose + 1, 14, 1, colour="c9e8f0", keys=("body",)),), grain=0.7)
    return Creature(f.body, 1.5, skin)


def snailfish() -> Creature:
    f = fish(20, [(2, 4, 3, 0.5), (5, 6, 5)], [[(4, 4, 4)], [(4, 3, 3)], [(4, 2, 2)], [(4, 1, 2)]], sway=0.3)
    for n, p in enumerate(f.parts[1:]):
        b = p.boxes[0]
        p.boxes += [Box(0, b.y - 2, 0, 0, 2, b.d, "fin"), Box(0, b.y + b.h, 0, 0, 2, b.d, "fin")]
    tail_fin(f, 4, 3, M.fan, 0.3)
    pair(f.body, "fin", 3, 1, -3, 4, 4, M.rays(4, 0.6), droop=0.8, sweep=0.3)

    def marks(t: Texel, c: RGB):
        if t.box.key == "body" and abs(t.n[0]) > 0.7 and 0 <= t.P[2] - (f.nose + 6.5) < 3 and 0 <= t.P[1] - 20 < 2:
            return rgb("b8505a") + (255,)                                  # its liver, seen through the skin
        return None
    skin = Skin(dict(body=("f6dcdf", "f2ccd1", "fae9ea"), fin=("f8e4e6",)), marks, (Eye(f.nose + 3, 19, 1),),
                alpha={"body": 216, "fin": 150}, rays={"fin": "b"}, grain=0.5)
    return Creature(f.body, 1.0, skin)


# ---- Reef fish -------------------------------------------------------------------------------------------------------

def lionfish() -> Creature:
    f = fish(19, [(2, 2, 3, 0.5), (3, 3, 5), (7, 4, 7)], [[(3, 2, 4)]], sway=0.2)
    tail_fin(f, 7, 5, M.fan, 0.35)
    upright(f.body, -9, -3.5, 9, 11, M.spines(7, 0.3), "spine")
    hanging(f.body, -5, 3.5, 4, 5, M.spines(3, 0.5), "spine")
    for side, sx in (("l", 1), ("r", -1)):
        f.body.add(Part(f"fin_{side}", (sx * 2, 1, -7), [Box(0 if sx > 0 else -10, -6, 0, 10, 12, 0, "spine", M.rays(7, 0.35) if sx > 0 else M.flip(M.rays(7, 0.35)))],
                        "fin", 0 if sx > 0 else math.pi, 0.2, (0, sx * -0.9, 0)))

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "body":
            band = int(t.P[2] - f.nose) % 3
            return rgb("8e2f22") if band == 0 else rgb("c45a3c") if band == 1 and int(t.P[1]) % 2 else None
        if t.box.key == "spine" and int((t.a if t.box.plane != "x" else t.b) * 9) % 3 == 0:
            return rgb("8e2f22")
        return None
    skin = Skin(dict(body=("f0e3cd", "ead9bf", "f6eedd"), fin=("e9d8c0",), spine=("f1e4cf",)), marks, (Eye(f.nose + 3, 18, 1, ring="f6eedd"),), rays={"fin": "b"})
    return Creature(f.body, 1.0, skin)


def sargassum_frogfish() -> Creature:
    f = fish(20, [(2, 5, 4, -1), (7, 7, 7)], [[(2, 4, 4)]], sway=0.15)
    tail_fin(f, 6, 4, M.fan, 0.3)
    upright(f.body, -6, -3.5, 3, 6, M.ridge, "weed")
    upright(f.body, -9, -4.5, 4, 3, M.leaf, "weed")               # the lure on its brow
    hanging(f.body, -4, 3.5, 3, 3, M.leaf, "weed")
    for i, (x, y, z) in enumerate([(3.5, -2, -3), (-3.5, 0, -5), (3.5, 2, -1), (-3.5, -3, -1)]):
        f.body.boxes.append(Box(min(x, x + (3 if x > 0 else -3)), y, z, 3, 3, 0, "weed", M.leaf if i % 2 else M.upside(M.leaf)))
    for side, sx in (("l", 1), ("r", -1)):                        # the hand-like fins it walks the weed on
        arm = f.body.add(Part(f"fin_{side}", (sx * 3.5, 2, -4), [Box(-1, 0, -1, 2, 3, 2, "limb")], "fin", 0 if sx > 0 else math.pi, 0.3, (0, 0, sx * -0.5)))
        arm.add(Part(f"hand_{side}", (0, 3, 0), [Box(-2 if sx < 0 else -1, 0, -2, 3, 0, 3, "weed", M.rays(3, 0.5) if sx > 0 else M.flip(M.rays(3, 0.5)))]))

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "body" and t.face == "north" and t.P[2] < f.nose + 1 and t.j == 1:
            return rgb("3a2a12")                                           # the upturned mouth
        if t.box.key in ("body", "limb"):
            d = blotch(t, 3.4, 1.3, 11, 0.8)
            if d >= 0:
                return rgb("f1e6c0") if d > 0.5 else rgb("5a4416")         # pale spots rimmed dark, like weed floats
            if int(t.P[1] + t.P[2] * 0.5) % 4 == 0:
                return lit(c, 0.8)
        return None
    skin = Skin(dict(body=("b8922f", "c6a23c", "dcc070"), limb=("b8922f", "a8842a", "c6a23c"), fin=("a8842a",), weed=("8a7a22",)), marks,
                (Eye(f.nose + 3, 17, 1, ring="f1e6c0"),), rays={"fin": "b"})
    return Creature(f.body, 1.0, skin)


def leafy_sea_dragon() -> Creature:
    b = Part("body", (0, 17, 0), [Box(-1, -2, -3, 2, 5, 5)])
    neck = b.add(Part("neck", (0, -2, -2), [Box(-0.5, -4, -1, 1, 4, 2)], "sway", 0, 0.05, (0.35, 0, 0)))
    head = neck.add(Part("head", (0, -4, 0), [Box(-1, -2, -3, 2, 2, 3, "head"), Box(-0.5, -1.5, -8, 1, 1, 5, "head"),
                                              Box(0, -8, -3, 0, 6, 5, "leaf", M.upside(M.leaf))], "", 0, 0, (-0.2, 0, 0)))
    del head
    last, off = b, 2
    for i, (h, d) in enumerate([(3, 4), (2, 4), (1, 4), (1, 4)], 1):
        last = last.add(Part(f"seg{i}", (0, 1 if i == 1 else 0, off), [Box(-0.5, -h / 2, 0, 1, h, d)], "tail", i * 0.7, 0.12, (0.25 if i > 1 else 0.1, 0, 0)))
        last.boxes.append(Box(0, -h / 2 - 6, 0, 0, 6, 5, "leaf", M.upside(M.leaf)))
        if i % 2:
            last.boxes.append(Box(0, h / 2, 0, 0, 6, 5, "leaf", M.leaf))
        off = d
    b.boxes += [Box(0, -9, -2, 0, 7, 5, "leaf", M.upside(M.leaf)), Box(0, 3, -3, 0, 6, 5, "leaf", M.leaf),
                Box(1, -4, 0, 5, 5, 0, "leaf", M.turn(M.leaf)), Box(-6, -1, 1, 5, 5, 0, "leaf", M.flip(M.turn(M.leaf)))]

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "leaf":
            return rgb("d9c55a") if abs(t.a - 0.5) < 0.13 and not t.box.plane == "z" else None   # each frond's yellow rib
        return rgb("f3ead0") if t.box.key in ("body", "head") and int(t.P[1] + t.P[2]) % 3 == 0 and abs(t.n[0]) > 0.7 else None
    skin = Skin(dict(body=("c2a23a", "cfb04a", "dcc46c"), head=("c9aa42",), leaf=("6b8a2c",)), marks, (Eye(-4.2, 10.2, 1, keys=("head",)),))
    return Creature(b, 1.0, skin)


# ---- Soft things -----------------------------------------------------------------------------------------------------

def cuttlefish() -> Creature:
    b = Part("body", (0, 19, 2), [Box(-3, -2, -4, 6, 4, 9), Box(-2, -1.5, 5, 4, 3, 2)])
    b.add(Part("head", (0, 0, -4), [Box(-2.5, -1.5, -3, 5, 3, 3, "head")]))
    b.add(Part("skirt_l", (3, 0.5, -4), [Box(0, 0, 0, 3, 0, 10, "fin", M.wave)], "fin", 0, 0.35))
    b.add(Part("skirt_r", (-3, 0.5, -4), [Box(-3, 0, 0, 3, 0, 10, "fin", M.flip(M.wave))], "fin", math.pi, 0.35))
    for i in range(8):
        x, y = -1.75 + (i % 4) * 1.0 + 0.25, -0.5 if i < 4 else 0.5
        long = i in (1, 2)
        b.add(Part(f"arm{i}", (x, y, -7), [Box(-0.5, -0.5, -(7 if long else 4), 1, 1, 7 if long else 4, "arm")], "sway", i * 1.3, 0.14, (0.08 * (1 if i >= 4 else -1), (x) * -0.08, 0)))

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "body" and t.face != "bottom" and int(t.P[2] + abs(t.P[0]) * 0.7 + 40) % 3 == 0:
            return lit(c, 0.78)                                            # the zebra's bands, bent back from the midline
        return None
    skin = Skin(dict(body=("efece4", "e4e0d6", "faf8f3"), head=("e9e5db",), fin=("d8d3c6",), arm=("e2ddd0", "d6d0c2", "ebe7dc")), marks,
                (Eye(-4.5, 18, 2, colour="1a1a1e", ring="c9c3b2", keys=("head",)),), rays={"fin": "b"}, grain=0.5)
    return Creature(b, 1.0, skin)


def vampire_squid() -> Creature:
    b = Part("body", (0, 17, 2), [Box(-3.5, -3.5, -3, 7, 7, 7), Box(-2.5, -2.5, 4, 5, 5, 2)], "bell", 0, 0.04)
    b.add(Part("ear_l", (3.5, -2, 2), [Box(0, 0, -2, 4, 0, 4, "fin", M.rounded)], "fin", 0, 0.5, (0, 0, -0.3)))
    b.add(Part("ear_r", (-3.5, -2, 2), [Box(-4, 0, -2, 4, 0, 4, "fin", M.rounded)], "fin", math.pi, 0.5, (0, 0, 0.3)))
    cloak = M.upside(M.spines(4, 0.8))                            # four arms a side of the web, cirri at its hem
    b.add(Part("web_top", (0, -3, -3), [Box(-4, 0, -9, 8, 0, 9, "web", M.turn(M.upside(cloak)))], "sway", 0, 0.08, (0.3, 0, 0)))
    b.add(Part("web_bottom", (0, 3, -3), [Box(-4, 0, -9, 8, 0, 9, "web", M.turn(M.upside(cloak)))], "sway", 1.6, 0.08, (-0.3, 0, 0)))
    b.add(Part("web_l", (3, 0, -3), [Box(0, -4, -9, 0, 8, 9, "web", M.turn(M.flip(M.turn(M.turn(M.upside(cloak))))))], "sway", 3.1, 0.08, (0, -0.3, 0)))
    b.add(Part("web_r", (-3, 0, -3), [Box(0, -4, -9, 0, 8, 9, "web", M.turn(M.flip(M.turn(M.turn(M.upside(cloak))))))], "sway", 4.7, 0.08, (0, 0.3, 0)))

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "web":
            along = t.b if t.box.plane == "y" else t.a
            return rgb("e9d8c8") if along < 0.12 else lit(c, 1.25) if int((t.a if t.box.plane == "y" else t.b) * 8) % 2 == 0 else None
        if t.box.key == "body" and t.face == "south" and (t.i, t.j) in ((1, 1), (t.fw - 2, 1)):
            return rgb("9fe6ff")                                           # the lights at its fin roots
        return None
    skin = Skin(dict(body=("6d1f2b", "5a1823", "852b38"), fin=("531621",), web=("3b0f18",)), marks,
                (Eye(-0.5, 15.5, 2, colour="8fd0f2", ring="2a0a10"),), grain=0.7)
    return Creature(b, 1.0, skin)


def man_o_war() -> Creature:
    b = Part("body", (0, 20, 0), [Box(-2, -3, -7, 4, 3, 3), Box(-3, -5, -4, 6, 5, 8), Box(-2, -4, 4, 4, 4, 3), Box(0, -9, -6, 0, 5, 12, "sail", M.hump),
                                   Box(-2, 0, -3, 4, 2, 6, "polyp")], "bell", 0, 0.04)
    for i, (x, z, n) in enumerate([(-1.5, -2, 44), (1.5, -1, 56), (0, 0, 30), (-1, 1.5, 50), (1, 2.5, 38), (0, -2.5, 24)]):
        flat = i % 2 == 0
        box = Box(-2, 0, 0, 4, n, 0, "thread", M.threads(2, i)) if flat else Box(0, 0, -2, 0, n, 4, "thread", M.threads(2, i))
        b.add(Part(f"thread{i}", (x, 2, z), [box], "sway", i * 1.7, 0.1))

    def marks(t: Texel, c: RGB):
        if t.box.key == "body":
            edge = t.j == 0 or (abs(t.n[0]) > 0.7 and t.i in (0, t.fw - 1))
            return (*(rgb("e6a6d8") if t.face == "top" and abs(t.P[0]) < 1 else lit(c, 1.12) if edge else c), 150 if not edge else 200)
        if t.box.key == "sail":
            return (*(rgb("f0b6dc") if t.b < 0.45 else c), 190)
        if t.box.key == "thread":
            return (*(lit(c, 1.5) if int(t.b * t.box.h) % 4 == 0 else c), 230)
        return None
    skin = Skin(dict(body=("86b4ea", "7397e0", "9a8fe0"), sail=("c99ae0",), polyp=("3f4fb4", "3646a4", "4a5cc4"), thread=("3d55c0",)), marks, rays={"sail": "b"}, grain=0.4)
    return Creature(b, 1.25, skin)


def siphonophore() -> Creature:
    b = Part("body", (0, 6, 0), [Box(-2, -5, -2, 4, 5, 4, "float"), Box(-1, 0, -1, 2, 16, 2, "rope"),
                                 Box(-5, 2, -2, 4, 5, 4, "bell"), Box(1, 8, -2, 4, 5, 4, "bell")], "bell", 0, 0.05)
    last = b
    for i in range(1, 20):
        boxes = [Box(-1, 0, -1, 2, 16, 2, "rope")]
        if i < 4:                                                  # the swimming bells, in two ranks
            boxes += [Box(-5, 1, -2, 4, 5, 4, "bell"), Box(1, 8, -2, 4, 5, 4, "bell")]
        else:                                                      # then the long curtain of feeding threads
            boxes += [Box(-6, 2, 0, 12, 14, 0, "thread", M.threads(5, i)), Box(0, 9, -5, 0, 12, 10, "thread", M.threads(4, i + 40))]
            if i % 3 == 1:
                boxes.append(Box(-2, 6, -2, 4, 3, 4, "polyp"))
        last = last.add(Part(f"link{i}", (0, 16, 0), boxes, "rope", i * 0.5, 0.05))

    def marks(t: Texel, c: RGB):
        k = t.box.key
        if k == "rope":
            return (*(rgb("f4fdff") if t.j % 4 == 1 and t.i % 2 == 0 else c), 235)       # lights down the stem
        if k in ("bell", "float"):
            rim = t.j in (0, t.fh - 1) or t.i in (0, t.fw - 1)
            return (*(lit(c, 1.1) if rim else c), 215 if rim else 130)
        if k == "thread":
            return (*(rgb("fff0b8") if noise(t.i, t.j, 3) < 0.12 else c), 225)
        return None
    skin = Skin(dict(body=("bfe9f2",), float=("f0a070", "e88f66", "f6b88c"), rope=("8fd0e6", "76c0dc", "c3ecf4"), bell=("c9f0f8", "b3e6f2", "dcf6fa"),
                     thread=("f0a6c8",), polyp=("e06a8a", "d25a7c", "ec88a2")), marks, grain=0.4)
    return Creature(b, 2.0, skin)


def sea_cucumber() -> Creature:
    b = Part("body", (0, 22.5, 0), [Box(-2, -3, -7, 4, 3, 2), Box(-3, -5, -5, 6, 5, 9), Box(-2, -4, 4, 4, 4, 2),
                                    Box(-3, 0, -5, 0, 2, 9, "feet", M.upside(M.bristles(9, 1))), Box(3, 0, -5, 0, 2, 9, "feet", M.upside(M.bristles(9, 2)))])
    for i in range(5):                                             # tube feet that walk it, hidden under the fringe
        b.add(Part(f"leg_l{i}", (1.5, -0.5, -4 + i * 2), [Box(-0.5, 0, -0.5, 1, 2, 1, "feet")], "leg", i * 1.3, 0.3))
        b.add(Part(f"leg_r{i}", (-1.5, -0.5, -4 + i * 2), [Box(-0.5, 0, -0.5, 1, 2, 1, "feet")], "leg", i * 1.3 + math.pi, 0.3))
    for i, (x, z) in enumerate([(-2, -4), (2, -3), (-2, -1), (2, 0), (-2, 2), (2, 3), (0, -2), (0, 1)]):
        b.add(Part(f"horn{i}", (x, -5, z), [Box(-0.5, -2, -0.5, 1, 2, 1, "horn")], "sway", i * 1.4, 0.15))
    b.add(Part("mouth", (0, -1.5, -7), [Box(-3.5, -3.5, -1, 7, 7, 0, "frond", M.star(8)), Box(-1, -1, -1, 2, 2, 1, "frond")], "sway", 0, 0.1))
    skin = Skin(dict(body=("d9828f", "e39aa5", "f0c0c6"), feet=("f3d2d6",), horn=("f6dfe1", "f0c9cd", "f6dfe1"), frond=("f2b84a",)),
                both(mottle(3, 1.1, 0.8, 13, 0.7), mottle(4, 0.9, 1.2, 14, 0.4)))
    return Creature(b, 1.0, skin)


def krill_swarm() -> Creature:
    b = Part("body", (0, 16, 0), [Box(-0.5, -0.5, -1.5, 1, 1, 3), Box(0, 0.5, -1.5, 0, 2, 3, "legs", M.upside(M.bristles(3, 0)))])
    for i in range(26):
        x, y, z = (round((noise(i, k) - 0.5) * s) for k, s in ((1, 16), (2, 12), (3, 16)))
        b.add(Part(f"speck{i}", (x, y, z), [Box(-0.5, -0.5, -1.5, 1, 1, 3), Box(0, 0.5, -1.5, 0, 2, 3, "legs", M.upside(M.bristles(3, i)))],
                   "sway", i * 0.9, 0.5, (0, (noise(i, 4) - 0.5) * 1.2, 0)))

    def marks(t: Texel, c: RGB):
        if t.box.key == "body":
            return (*(rgb("1a1014") if abs(t.n[0]) > 0.7 and t.p[2] < -0.5 else rgb("f6c8b8") if t.p[2] > 0.5 else c), 235)   # an eye and a pale tail
        return (*c, 200)
    skin = Skin(dict(body=("e8887a", "e07a6e", "f0a898"), legs=("f2b2a6",)), marks, grain=0.3)
    return Creature(b, 1.0, skin)


# ---- Shells and claws ------------------------------------------------------------------------------------------------

def cleaner_shrimp() -> Creature:
    b = Part("body", (0, 21, 0), [Box(-1.5, -3, -5, 3, 3, 5), Box(-0.5, -2.5, -8, 1, 1, 3, "horn")])
    tail = b.add(Part("tail", (0, -1.5, 0), [Box(-1, -1.5, 0, 2, 3, 3)], "tail", 0, 0.05, (-0.35, 0, 0)))
    tip = tail.add(Part("tail2", (0, 0, 3), [Box(-1, -1, 0, 2, 2, 3)], "", 0, 0, (-0.5, 0, 0)))
    tip.add(Part("fan", (0, 0, 3), [Box(-2.5, 0, 0, 5, 0, 3, "fan", M.turn(M.fan))], "", 0, 0, (-0.3, 0, 0)))
    for i in range(3):
        b.add(Part(f"leg_l{i}", (1.5, 0, -4 + i * 1.5), [Box(0, 0, 0, 0, 3, 1, "limb")], "leg", i * 1.6, 0.3, (0, 0, -0.3)))
        b.add(Part(f"leg_r{i}", (-1.5, 0, -4 + i * 1.5), [Box(0, 0, 0, 0, 3, 1, "limb")], "leg", i * 1.6 + math.pi, 0.3, (0, 0, 0.3)))
    for i, (x, yaw, pitch, n) in enumerate([(1, -0.5, 0.3, 12), (-1, 0.5, 0.3, 12), (0.5, -1.1, -0.2, 9), (-0.5, 1.1, -0.2, 9)]):
        b.add(Part(f"feeler{i}", (x, -2.5, -5), [Box(0, 0, -n, 0, 1, n, "feeler")], "wave", i * 1.6, 0.4, (pitch, yaw, 0)))

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "body" and t.face == "top" and t.i == t.fw // 2:
            return rgb("f8f4ec")                                           # the white stripe down a red back
        return None
    skin = Skin(dict(body=("c8322a", "d24a34", "e9c46a"), horn=("f8f4ec",), fan=("c8322a",), limb=("e6bfa6",), feeler=("f8f4ec",)), marks,
                (Eye(-4.5, 18.5, 1),), line=(0.4, 0.7))
    return Creature(b, 0.75, skin)


def horseshoe_crab() -> Creature:
    b = Part("body", (0, 24, 0), [Box(-5, -3, -6, 10, 3, 7), Box(-4, -4, -5, 8, 1, 5, "dome"), Box(-4, -2, -7, 8, 2, 1), Box(-3, -3, 1, 6, 3, 4, "rear"),
                                  Box(-5, -1, 1, 2, 0, 4, "spike", M.turn(M.upside(M.spines(3, 0.1)))), Box(3, -1, 1, 2, 0, 4, "spike", M.flip(M.turn(M.upside(M.spines(3, 0.1)))))])
    b.add(Part("tail", (0, -1.5, 5), [Box(-0.5, -0.5, 0, 1, 1, 9, "spike")], "tail", 0, 0.2))
    for i in range(3):
        b.add(Part(f"leg_l{i}", (2.5, -0.5, -3 + i * 2), [Box(0, 0, 0, 2, 1, 1, "limb")], "leg", i * 1.6, 0.3))
        b.add(Part(f"leg_r{i}", (-2.5, -0.5, -3 + i * 2), [Box(-2, 0, 0, 2, 1, 1, "limb")], "leg", i * 1.6 + math.pi, 0.3))

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key in ("body", "dome", "rear") and t.face == "top":
            if t.box.key == "dome" and t.j in (1, 3) and t.i in (0, t.fw - 1):
                return rgb("14120c")                                       # its side eyes, on the dome's ridges
            if t.i in (0, t.fw - 1) or t.i == t.fw // 2:
                return lit(c, 0.78)                                        # the three ridges of the shell
        return None
    skin = Skin(dict(body=("6f5b36", "5f4d2e", "86714a"), dome=("7b6740",), rear=("65522f", "57462a", "7a6641"), spike=("4f4026",), limb=("3f321d",)), marks)
    return Creature(b, 0.9, skin)


def hermit_crab() -> Creature:
    b = Part("body", (0, 24, -1), [Box(-1.5, -2, -2, 3, 2, 3), Box(-1, -4, -2, 1, 2, 1, "stalk"), Box(0, -4, -2, 1, 2, 1, "stalk")])
    b.add(Part("shell", (0, -2, 1), [Box(-3, -5, -1, 6, 6, 6, "shell"), Box(-2, -7, 1, 4, 2, 4, "shell"), Box(-1, -8, 2, 2, 1, 2, "shell")], "", 0, 0, (-0.25, 0, 0.12)))
    for i in range(2):
        b.add(Part(f"leg_l{i}", (1.5, -1, -1.5 + i * 1.5), [Box(0, 0, -0.5, 3, 1, 1, "limb")], "leg", i * 1.6, 0.35, (0, 0, 0.45)))
        b.add(Part(f"leg_r{i}", (-1.5, -1, -1.5 + i * 1.5), [Box(-3, 0, -0.5, 3, 1, 1, "limb")], "leg", i * 1.6 + math.pi, 0.35, (0, 0, -0.45)))
    b.add(Part("claw_l", (1.5, -1, -2), [Box(-1, -1.5, -4, 3, 3, 4, "claw")], "wave", 0, 0.3, (0, -0.35, 0)))      # the big claw that shuts its door
    b.add(Part("claw_r", (-1.5, -1, -2), [Box(-1, -1, -3, 2, 2, 3, "claw")], "wave", 1.6, 0.3, (0, 0.35, 0)))

    def marks(t: Texel, c: RGB) -> RGB | None:
        if t.box.key == "shell" and t.face != "bottom" and int(t.P[1] * 1.2 + t.P[2] * 0.6 + abs(t.P[0]) * 0.4) % 3 == 0:
            return lit(c, 0.76)                                            # the whorls of a borrowed shell
        if t.box.key == "stalk" and t.j == 0:
            return rgb("121014")
        if t.box.key == "claw" and t.face == "north" and t.j == t.fh // 2:
            return lit(c, 0.6)
        return None
    skin = Skin(dict(body=("c0542f", "a94827", "dd8a63"), stalk=("dd8a63",), limb=("c0542f", "a94827", "d2693a"), claw=("d2693a", "c0542f", "e59a72"),
                     shell=("e2d2ae", "cdb88c", "f1e6cc")), marks)
    return Creature(b, 0.8, skin)


def yeti_crab() -> Creature:
    b = crab(6, 7, 3, 21, 3, 5, 4)
    b.boxes += [Box(-2, -4, -2, 4, 1, 4), Box(-1.5, -2.5, -5, 3, 2, 2)]
    for side, sx in (("l", 1), ("r", -1)):                         # long arms, thick with the hair it farms
        arm = b.add(Part(f"claw_{side}", (sx * 2.5, -1.5, -3.5), [Box(-1, -1, -9, 2, 2, 9, "arm"), Box(-3, 0, -9, 6, 0, 9, "hair", M.turn(M.bristles(9, 3)) if sx > 0 else M.flip(M.turn(M.bristles(9, 4)))),
                                                                  Box(0, -3, -9, 0, 6, 9, "hair", M.turn(M.flip(M.turn(M.bristles(9, 5)))))], "wave", 0 if sx > 0 else 1.6, 0.25, (0.1, sx * -0.35, 0)))
        arm.add(Part(f"pincer_{side}", (0, 0, -9), [Box(-1.5, -1, -3, 3, 2, 3, "arm")]))
    for _, p in b.walk():
        if p.name.startswith("leg_") and not p.name.endswith("_shin"):
            bx = p.boxes[0]
            p.boxes.append(Box(bx.x, -2.5, 0, bx.w, 3, 0, "hair", M.bristles(5, len(p.name))))
    skin = Skin(dict(body=("f1efe6", "e3e0d4", "f8f7f1"), limb=("ebe8dc", "dcd8c8", "f3f1e8"), arm=("efece2", "dedacb", "f6f4ec"), hair=("d9c98a",)),
                mottle(3, 1.0, 0.92, 15, 0.5))
    return Creature(b, 1.0, skin)


def pack_crab() -> Creature:
    b = crab(11, 12, 6, 12, 4, 12, 13, splay=0.5)
    b.boxes[0] = Box(-5.5, -6, -5, 11, 6, 9)
    b.boxes += [Box(-3, -5, -8, 6, 4, 3), Box(-4.5, -5, 4, 9, 5, 3), Box(-3, -7, -3, 6, 1, 6, "dome"),
                Box(-2, -7, -9, 1, 2, 1, "stalk"), Box(1, -7, -9, 1, 2, 1, "stalk")]
    for i, (x, z) in enumerate([(-4, -3), (4, -3), (-4, 2), (4, 2), (0, 5)]):
        b.boxes.append(Box(x - 0.5, -8 if i < 4 else -7, z, 1, 2, 1, "thorn"))
    for side, sx in (("l", 1), ("r", -1)):
        arm = b.add(Part(f"claw_{side}", (sx * 4, -2, -7), [Box(-1, -1, -8, 2, 2, 8, "limb")], "wave", 0 if sx > 0 else 1.6, 0.15, (0.25, sx * -0.5, 0)))
        arm.add(Part(f"pincer_{side}", (0, 0, -8), [Box(-1.5, -2, -6, 3, 4, 6, "claw"), Box(-1, 2, -5, 2, 1, 4, "claw")], "", 0, 0, (-0.2, sx * 0.6, 0)))
    b.add(Part("pack", (0, -7, 0), [Box(-6, -7, -5, 12, 7, 10, "pack"), Box(-5, -10, -4, 10, 3, 8, "roll"),
                                    Box(-6.5, -5, -2, 13, 6, 1, "strap"), Box(-6.5, -5, 2, 13, 6, 1, "strap")], "pack"))

    def marks(t: Texel, c: RGB) -> RGB | None:
        k = t.box.key
        if k == "pack" and t.face not in ("top", "bottom"):
            return lit(c, 0.8) if (t.i + (t.j // 2)) % 2 == 0 and t.j % 2 == 0 else lit(c, 1.08) if t.j % 2 else None   # wicker
        if k == "roll" and abs(t.n[2]) > 0.7 and (t.i - t.fw / 2 + 0.5) ** 2 + (t.j - t.fh / 2 + 0.5) ** 2 < 2:
            return lit(c, 0.7)
        if k == "stalk" and t.j == 0:
            return rgb("121014")
        if k == "claw" and abs(t.n[0]) > 0.7 and t.j == t.fh - 2 and t.i < 4:
            return rgb("f1e3c8")                                           # pale tips to its pincers
        return None
    skin = Skin(dict(body=("c8582e", "b24a25", "e9c9a2"), dome=("d2693a",), thorn=("e59a72",), stalk=("e9c9a2",), limb=("d2693a", "bd5a2f", "ecd0ac"),
                     claw=("d8703f", "c05d30", "ecd0ac"), pack=("9a7a4a", "8a6c40", "a98a58"), roll=("7c8a5a", "6c7a4c", "8c9a68"), strap=("5a3d22",)),
                both(mottle(3, 1.1, 0.82, 16, 0.7, ("body", "dome")), marks))
    return Creature(b, 1.5, skin)


CREATURES = dict(narwhal=narwhal, beluga=beluga, walrus=walrus, leafy_sea_dragon=leafy_sea_dragon, wolf_eel=wolf_eel,
                 basking_shark=basking_shark, humpback_whale=humpback_whale, krill_swarm=krill_swarm, man_o_war=man_o_war,
                 sargassum_frogfish=sargassum_frogfish, lionfish=lionfish, moray=moray, cuttlefish=cuttlefish,
                 cleaner_shrimp=cleaner_shrimp, whale_shark=whale_shark, horseshoe_crab=horseshoe_crab, hermit_crab=hermit_crab,
                 yeti_crab=yeti_crab, siphonophore=siphonophore, vampire_squid=vampire_squid, oarfish=oarfish,
                 sea_cucumber=sea_cucumber, pack_crab=pack_crab, gulper_eel=gulper_eel, snailfish=snailfish)


def shapes() -> dict[str, Creature]:
    """Every creature, in the order SeaCreature.Kind lists them."""
    return {name: make() for name, make in CREATURES.items()}


__all__ = ["Creature", "shapes", "mix"]
