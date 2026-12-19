#!/usr/bin/env python3
"""Models and skins for the sea creatures of our own (#3624), from one shape table.

    python3 tools/textures/sea_creatures.py            write the skins and client/sea/SeaShapes.java
    python3 tools/textures/sea_creatures.py --check    exit 1 if either is stale
    python3 tools/textures/sea_creatures.py --list     each creature's boxes, sheet size and length in blocks

A creature is a tree of parts; a part is a pivot, some boxes and a role, which is how the one model class
(client/sea/SeaCreatureRenderer.Model) moves it: tail (sways side to side), fluke (beats up and down), fin, leg, sway
(hanging threads), wave (a claw held up), jaw, bell (pulses), rope (a link of a hanging chain), pack (shown only when
loaded). Coordinates are Minecraft's model space: pixels, y down, the head towards -z, the feet at y 24.

The skin is drawn in vanilla's manner (tools/textures/wild_creatures.py's Sheet): each box filled face by face from a
short ramp, lighter above and darker beneath, with flecks, then eyes, stripes or spots. Boxes are packed on the sheet
here, so the model's texture offsets and the skin cannot disagree. FIRST DRAFT: boxes and ramps, not yet judged in a
client; the creature remodel pipeline (docs/creatures.md) can draw over any of them later.
"""
import math
import random
import sys
from dataclasses import dataclass, field
from pathlib import Path

from PIL import Image

REPO = Path(__file__).resolve().parents[2]
WILD = REPO / "mods/exile-wilderness/src/main"
SKINS = WILD / "resources/assets/exile_wilderness/textures/entity/sea"
JAVA = WILD / "java/com/cybersicilian/exile_wilderness/client/sea/SeaShapes.java"


@dataclass
class Box:
    x: float
    y: float
    z: float
    w: int
    h: int
    d: int
    key: str = "body"
    eye: bool = False
    u: int = 0
    v: int = 0


@dataclass
class Part:
    name: str
    pivot: tuple = (0, 0, 0)
    boxes: list = field(default_factory=list)
    role: str = ""
    phase: float = 0.0
    amp: float = 0.0
    rot: tuple = (0, 0, 0)
    kids: list = field(default_factory=list)

    def add(self, kid):
        self.kids.append(kid)
        return kid

    def walk(self, path=""):
        here = f"{path}/{self.name}" if path else self.name
        yield here, self
        for k in self.kids:
            yield from k.walk(here)


# ---- Builders ------------------------------------------------------------------------------------------------------

def swimmer(length, h, w, y, segs=1, fluke=False, tail=4, dorsal=0, pect=0, taper=0.75, sway=0.25, crest=False):
    """A fish or whale: a chain of segments from the head back, a tail fin (upright, or a whale's flat fluke)."""
    seg = max(2, round(length / segs))
    body = Part("body", (0, y, -length / 2 + seg), [Box(-w / 2, -h / 2, -seg, w, h, seg, eye=True)])
    last, hh, ww = body, h, w
    for i in range(1, segs):
        hh, ww = max(1, round(hh * taper)), max(1, round(ww * taper))
        last = last.add(Part(f"seg{i}", (0, 0, seg if i > 1 else 0), [Box(-ww / 2, -hh / 2, 0, ww, hh, seg)],
                             "fluke" if fluke else "tail", i * 0.7, sway))
    back = seg if segs > 1 else 0
    if fluke:
        last.add(Part("tailfin", (0, 0, back), [Box(-tail, 0, 0, 2 * tail, 0, max(2, tail // 2 + 1), "fin")], "fluke", segs * 0.7, 0.35))
    elif tail:
        last.add(Part("tailfin", (0, 0, back), [Box(0, -tail / 2 - 1, 0, 0, tail + 2, tail, "fin")], "tail", segs * 0.7, 0.45))
    if dorsal:
        body.boxes.append(Box(0, -h / 2 - dorsal, -seg * 0.45, 0, dorsal, max(2, dorsal), "fin"))
    if crest:
        for _, p in list(body.walk()):
            if p.name == "body" or p.name.startswith("seg"):
                b = p.boxes[0]
                p.boxes.append(Box(0, b.y - 2, b.z, 0, 2, b.d, "fin"))
    if pect:
        body.add(Part("fin_l", (w / 2, h / 4, -seg * 0.7), [Box(0, 0, 0, pect, 0, max(2, pect // 3), "fin")], "fin", 0, 0.3, (0, 0, 0.35)))
        body.add(Part("fin_r", (-w / 2, h / 4, -seg * 0.7), [Box(-pect, 0, 0, pect, 0, max(2, pect // 3), "fin")], "fin", math.pi, 0.3, (0, 0, -0.35)))
    return body


def crab(w, d, h, y, legs=4, leg=6, claw=4, arm_role="wave", splay=0.55):
    """A crab: a shell, legs out to each side (left ones reach +x), two claws forward."""
    body = Part("body", (0, y, 0), [Box(-w / 2, -h, -d / 2, w, h, d, eye=True)])
    for i in range(legs):
        z = -d / 2 + (i + 0.5) * d / legs
        body.add(Part(f"leg_l{i}", (w / 2, -1, z), [Box(0, 0, -0.5, leg, 1, 1, "limb")], "leg", i * 1.6, 0.35, (0, 0, splay)))
        body.add(Part(f"leg_r{i}", (-w / 2, -1, z), [Box(-leg, 0, -0.5, leg, 1, 1, "limb")], "leg", i * 1.6 + math.pi, 0.35, (0, 0, -splay)))
    if claw:
        body.add(Part("claw_l", (w / 3, -h / 2, -d / 2), [Box(-1, -1, -claw, 2, 2, claw, "limb")], arm_role, 0, 0.3, (0, -0.4, 0)))
        body.add(Part("claw_r", (-w / 3, -h / 2, -d / 2), [Box(-1, -1, -claw, 2, 2, claw, "limb")], arm_role, 1.6, 0.3, (0, 0.4, 0)))
    return body


def hang(part, n, length, r, key="fin", role="sway", amp=0.12, y=0):
    """n threads hanging from a part in a ring of radius r."""
    for i in range(n):
        a = 2 * math.pi * i / n
        part.add(Part(f"thread{i}", (round(r * math.cos(a), 1), y, round(r * math.sin(a), 1)),
                      [Box(-0.5, 0, 0, 1, length, 0, key)], role, i * 1.7, amp))


def shapes():
    out = {}

    b = swimmer(28, 8, 8, 16, segs=2, fluke=True, tail=6, pect=5)
    b.boxes.append(Box(0, -1, -26, 1, 1, 12, "horn"))
    out["narwhal"] = (b, 2.2, dict(body=("8d98a2", "7c8690", "d9dcd6"), fin=("6b757e",), horn=("e8e2cf",)), "spots")

    b = swimmer(26, 9, 9, 16, segs=2, fluke=True, tail=6, pect=5)
    b.boxes.append(Box(-3, -6, -12, 6, 2, 5))
    out["beluga"] = (b, 2.2, dict(body=("eef0ee", "dfe3e2", "f6f7f5"), fin=("d2d8d8",)), "")

    b = Part("body", (0, 16, 2), [Box(-5, -4, -8, 10, 8, 16)])
    head = b.add(Part("head", (0, -1, -8), [Box(-3, -3, -6, 6, 6, 6, eye=True), Box(-2.5, 3, -6, 1, 5, 1, "horn"), Box(1.5, 3, -6, 1, 5, 1, "horn")]))
    del head
    b.add(Part("flipper_l", (5, 3, -5), [Box(0, 0, -2, 5, 1, 4, "fin")], "leg", 0, 0.4, (0, 0, 0.3)))
    b.add(Part("flipper_r", (-5, 3, -5), [Box(-5, 0, -2, 5, 1, 4, "fin")], "leg", math.pi, 0.4, (0, 0, -0.3)))
    b.add(Part("hind", (0, 3, 8), [Box(-4, 0, 0, 8, 1, 4, "fin")], "fluke", 0, 0.2))
    out["walrus"] = (b, 1.8, dict(body=("8a5f45", "7a523b", "a67a5c"), fin=("5f3f2e",), horn=("efe6cf",)), "")

    b = swimmer(12, 2, 1, 20, segs=3, tail=0, sway=0.1)
    for i, (_, p) in enumerate(list(b.walk())):
        p.boxes.append(Box(0, -4, p.boxes[0].z + 1, 0, 3, 3, "fin"))
        p.boxes.append(Box(0, 1, p.boxes[0].z, 0, 3, 3, "fin"))
    b.boxes.append(Box(-0.5, -0.5, -8, 1, 1, 4))
    out["leafy_sea_dragon"] = (b, 0.9, dict(body=("b59a3c", "a3872f", "c9b257"), fin=("6f8f2f",)), "")

    b = swimmer(26, 3, 2, 21, segs=5, tail=0, taper=0.9, sway=0.3, crest=True)
    b.boxes[0] = Box(-2, -2.5, -5, 4, 5, 5, eye=True)
    out["wolf_eel"] = (b, 1.4, dict(body=("6b6f73", "5d6165", "8a8d8c"), fin=("4a4d52",)), "spots")

    b = swimmer(33, 9, 8, 14, segs=3, tail=8, dorsal=5, pect=6)
    b.add(Part("jaw", (0, 3, -11), [Box(-4, 0, 0, 8, 2, 6, "belly")], "jaw", 0, 0.55))
    out["basking_shark"] = (b, 3.0, dict(body=("5b6168", "4f555c", "c9cdcc"), fin=("464b52",), belly=("d6d8d4",)), "")

    b = swimmer(36, 11, 11, 13, segs=3, fluke=True, tail=9, dorsal=2, pect=13)
    out["humpback_whale"] = (b, 4.5, dict(body=("2f3640", "2a3038", "d5d8d6"), fin=("b9bfbf", "343b45", "d5d8d6")), "throat")

    b = Part("body", (0, 18, 0), [Box(-0.5, -0.5, -0.5, 1, 1, 1)])
    rng = random.Random("krill")
    for i in range(18):
        b.add(Part(f"speck{i}", (rng.randint(-6, 6), rng.randint(-5, 5), rng.randint(-6, 6)), [Box(-0.5, -0.5, -1, 1, 1, 2)],
                   "sway", i * 0.9, 0.5))
    out["krill_swarm"] = (b, 1.0, dict(body=("e58f86", "d77a72", "f2b2a6")), "")

    b = Part("body", (0, 21, 0), [Box(-2.5, -3, -4, 5, 3, 8), Box(0, -6, -4, 0, 3, 8, "fin")], "bell", 0, 0.04)
    hang(b, 6, 60, 2, "thread")
    out["man_o_war"] = (b, 1.3, dict(body=("7fa8e0", "6c8fd6", "b9a0e0"), fin=("d58ac0",), thread=("4a5fc0",)), "")

    b = swimmer(7, 5, 5, 21, segs=1, tail=3, pect=3)
    b.boxes += [Box(-1, -4, -5, 2, 2, 2, "fin"), Box(1.5, -4, -1, 2, 2, 2, "fin"), Box(-3.5, -3.5, 0, 2, 2, 2, "fin")]
    out["sargassum_frogfish"] = (b, 1.0, dict(body=("b08a2e", "9a7526", "cdb060"), fin=("7d6a22",)), "spots")

    b = swimmer(9, 5, 3, 20, segs=1, tail=4)
    for i in range(5):
        b.boxes.append(Box(0, -8, -8 + i * 2, 0, 6, 1, "fin"))
    b.add(Part("fin_l", (1.5, 0, -6), [Box(0, -3, 0, 6, 7, 0, "fin")], "fin", 0, 0.25, (0, -0.5, 0)))
    b.add(Part("fin_r", (-1.5, 0, -6), [Box(-6, -3, 0, 6, 7, 0, "fin")], "fin", math.pi, 0.25, (0, 0.5, 0)))
    out["lionfish"] = (b, 1.1, dict(body=("e9dcc6", "d9c9ae", "f2ead9"), fin=("b5482f",)), "stripes")

    b = swimmer(32, 4, 3, 21, segs=6, tail=0, taper=0.92, sway=0.3, crest=True)
    b.add(Part("jaw", (0, 1, -5), [Box(-1.5, 0, 0, 3, 1, 4, "belly")], "jaw", 0, 0.5))
    out["moray"] = (b, 1.6, dict(body=("7a6a2c", "6a5b24", "a39347"), fin=("5a4d1e",), belly=("b3a35a",)), "spots")

    b = Part("body", (0, 20, 2), [Box(-2.5, -1.5, -5, 5, 3, 9, eye=True)])
    b.add(Part("skirt_l", (2.5, 0, -4), [Box(0, 0, 0, 2, 0, 8, "fin")], "fin", 0, 0.35))
    b.add(Part("skirt_r", (-2.5, 0, -4), [Box(-2, 0, 0, 2, 0, 8, "fin")], "fin", math.pi, 0.35))
    for i in range(4):
        b.add(Part(f"arm{i}", (-1.5 + i, 0.5, -5), [Box(-0.5, -0.5, -4, 1, 1, 4, "fin")], "sway", i * 1.3, 0.15))
    out["cuttlefish"] = (b, 1.0, dict(body=("f1efe9", "e2dfd6", "fbfaf7"), fin=("d2cec3",)), "bands")

    b = Part("body", (0, 22, 0), [Box(-1, -2, -3, 2, 2, 6, eye=True), Box(-1.5, -1, 3, 3, 0, 3, "fin")])
    for i in range(3):
        b.add(Part(f"leg_l{i}", (1, 0, -2 + i * 2), [Box(0, 0, 0, 0, 2, 1, "limb")], "leg", i * 1.6, 0.3))
        b.add(Part(f"leg_r{i}", (-1, 0, -2 + i * 2), [Box(0, 0, 0, 0, 2, 1, "limb")], "leg", i * 1.6 + math.pi, 0.3))
    b.add(Part("feeler_l", (0.5, -2, -3), [Box(0, 0, -8, 0, 1, 8, "feeler")], "wave", 0, 0.5, (0, -0.5, 0)))
    b.add(Part("feeler_r", (-0.5, -2, -3), [Box(0, 0, -8, 0, 1, 8, "feeler")], "wave", 1.6, 0.5, (0, 0.5, 0)))
    out["cleaner_shrimp"] = (b, 0.7, dict(body=("c23a2a", "b02f22", "e9d8c4"), fin=("e9d8c4",), limb=("d8b9a0",), feeler=("f6f2ea",)), "backstripe")

    b = swimmer(36, 10, 12, 13, segs=3, tail=9, dorsal=5, pect=8)
    b.boxes[0] = Box(-7, -4, -12, 14, 8, 12, eye=True)
    out["whale_shark"] = (b, 4.0, dict(body=("3f566b", "36495c", "dfe3df"), fin=("2f4052",)), "starry")

    b = Part("body", (0, 24, 0), [Box(-4, -3, -5, 8, 3, 6, eye=True), Box(-3, -2, 1, 6, 2, 4)])
    b.add(Part("tail", (0, -1, 5), [Box(-0.5, -0.5, 0, 1, 1, 8, "limb")], "tail", 0, 0.2))
    for i in range(3):
        b.add(Part(f"leg_l{i}", (2, 0, -3 + i * 2), [Box(0, -0.5, 0, 0, 1, 1, "limb")], "leg", i * 1.6, 0.3))
        b.add(Part(f"leg_r{i}", (-2, 0, -3 + i * 2), [Box(0, -0.5, 0, 0, 1, 1, "limb")], "leg", i * 1.6 + math.pi, 0.3))
    out["horseshoe_crab"] = (b, 0.9, dict(body=("6e5a36", "5f4d2e", "8a7447"), limb=("4c3d24",)), "")

    b = crab(3, 3, 2, 24, legs=2, leg=3, claw=2, splay=0.4)
    b.boxes.append(Box(-2.5, -6, -1, 5, 5, 5, "shell"))
    out["hermit_crab"] = (b, 0.7, dict(body=("c0542f", "a94827", "dd8a63"), limb=("c0542f",), shell=("d9c9a6", "b89f77", "efe4c9")), "spiral")

    b = crab(6, 5, 3, 22, legs=3, leg=5, claw=8, splay=0.5)
    out["yeti_crab"] = (b, 0.9, dict(body=("efeee6", "dfddd2", "f8f7f1"), limb=("e3dcc0", "d6cda9", "efe9d2")), "")

    b = Part("body", (0, 8, 0), [Box(-2, -4, -2, 4, 4, 4), Box(-1, 0, -1, 2, 8, 2, "rope")], "bell", 0, 0.05)
    last = b
    for i in range(1, 20):
        last = last.add(Part(f"link{i}", (0, 8, 0), [Box(-1, 0, -1, 2, 8, 2, "rope"), Box(-3, 2, 0, 6, 4, 0, "thread")], "rope", i * 0.5, 0.05))
    out["siphonophore"] = (b, 4.0, dict(body=("bfe9f2", "9fd8e8", "e4f7fa"), rope=("8fd0e6", "76c0dc", "c3ecf4"), thread=("f0a6c8",)), "lights")

    b = Part("body", (0, 18, 0), [Box(-3, -3, -3, 6, 6, 7, eye=True)], "bell", 0, 0.05)
    b.add(Part("ear_l", (3, -2, 1), [Box(0, 0, -1, 3, 0, 3, "fin")], "fin", 0, 0.5))
    b.add(Part("ear_r", (-3, -2, 1), [Box(-3, 0, -1, 3, 0, 3, "fin")], "fin", math.pi, 0.5))
    for i in range(8):
        a = 2 * math.pi * i / 8
        b.add(Part(f"arm{i}", (round(2.5 * math.cos(a), 1), round(2.5 * math.sin(a), 1), -3),
                   [Box(-1, -1, -7, 2, 2, 7, "fin")], "sway", i * 0.8, 0.12,
                   (round(0.3 * math.sin(a), 2), round(-0.3 * math.cos(a), 2), 0)))
    out["vampire_squid"] = (b, 1.0, dict(body=("6a1f2a", "581923", "8a2f3a"), fin=("4a1520", "3d111a", "6a1f2a")), "lights")

    b = swimmer(48, 5, 1, 19, segs=8, tail=0, taper=0.95, sway=0.22, crest=True)
    b.boxes.append(Box(0, -9, -5, 0, 5, 3, "fin"))
    b.add(Part("oar_l", (0.5, 2, -4), [Box(0, 0, 0, 0, 10, 1, "fin")], "sway", 0, 0.2, (0, 0, -0.3)))
    b.add(Part("oar_r", (-0.5, 2, -4), [Box(0, 0, 0, 0, 10, 1, "fin")], "sway", 1.6, 0.2, (0, 0, 0.3)))
    out["oarfish"] = (b, 2.5, dict(body=("cfd6dc", "bcc4cb", "e6eaec"), fin=("c8323a",)), "spots")

    b = Part("body", (0, 22, 0), [Box(-2.5, -4, -4, 5, 4, 9, eye=True)])
    for i in range(5):
        b.add(Part(f"leg_l{i}", (1.5, 0, -3 + i * 2), [Box(-0.5, 0, -0.5, 1, 2, 1, "limb")], "leg", i * 1.3, 0.3))
        b.add(Part(f"leg_r{i}", (-1.5, 0, -3 + i * 2), [Box(-0.5, 0, -0.5, 1, 2, 1, "limb")], "leg", i * 1.3 + math.pi, 0.3))
    for i, (x, z) in enumerate([(-1.5, -3), (1.5, -3), (-1.5, 2), (1.5, 2)]):
        b.add(Part(f"horn{i}", (x, -4, z), [Box(-0.5, -3, -0.5, 1, 3, 1, "limb")], "sway", i * 1.4, 0.15))
    out["sea_cucumber"] = (b, 1.0, dict(body=("e6a7b0", "d9949f", "f2c9cf"), limb=("f1c2c8",)), "")

    b = crab(8, 8, 5, 14, legs=4, leg=11, claw=7, arm_role="", splay=0.5)
    for name, p in list(b.walk()):
        if p.name.startswith("leg_"):
            left = p.name.startswith("leg_l")
            p.add(Part(p.name + "_shin", (11 if left else -11, 0, 0), [Box(0 if left else -1, 0, -0.5, 1, 11, 1, "limb")], "", 0, 0,
                       (0, 0, -0.5 if left else 0.5)))
    b.add(Part("pack", (0, -5, 0), [Box(-5, -4, -4, 10, 4, 8, "pack"), Box(-4, -6, -3, 8, 2, 6, "pack")], "pack"))
    out["pack_crab"] = (b, 2.0, dict(body=("c8582e", "b24a25", "e9c9a2"), limb=("d2693a", "bd5a2f", "ecd0ac"), pack=("7a5a36", "6a4c2c", "8f6d45")), "")

    b = Part("body", (0, 19, -8), [Box(-3, -2.5, -6, 6, 3, 6, eye=True)])
    b.add(Part("jaw", (0, 0.5, 0), [Box(-3, 0, -7, 6, 4, 7, "belly")], "jaw", 0, 0.7))
    last = b
    for i in range(1, 7):
        last = last.add(Part(f"seg{i}", (0, 0, 0 if i == 1 else 5), [Box(-0.5, -0.5, 0, 1, 1, 5)], "tail", i * 0.7, 0.3))
    last.add(Part("lamp", (0, 0, 5), [Box(-0.5, -0.5, 0, 1, 1, 1, "lamp")]))
    out["gulper_eel"] = (b, 1.8, dict(body=("1b1c22", "15161b", "2a2b33"), belly=("2f2630", "251e27", "40333f"), lamp=("ff8ab0",)), "")

    b = swimmer(13, 4, 4, 21, segs=3, tail=0, taper=0.6, sway=0.3, pect=3)
    out["snailfish"] = (b, 0.8, dict(body=("f3d6d8", "ecc4c8", "fae9ea"), fin=("f7e2e4",)), "liver")
    return out


# ---- Sheet ---------------------------------------------------------------------------------------------------------

def pack(parts):
    """Gives every box its place on the sheet (a shelf pack); returns the sheet's size."""
    boxes = [b for _, p in parts.walk() for b in p.boxes]
    for size in (32, 64, 128, 256):
        x = y = shelf = 0
        ok = True
        for b in sorted(boxes, key=lambda b: -(b.d + b.h)):
            bw, bh = 2 * b.d + 2 * b.w, b.d + b.h
            bw, bh = max(bw, 1), max(bh, 1)
            if x + bw > size:
                x, y, shelf = 0, y + shelf, 0
            if bw > size or y + bh > size:
                ok = False
                break
            b.u, b.v = x, y
            x, shelf = x + bw, max(shelf, bh)
        if ok:
            return size
    raise SystemExit("a creature's boxes do not fit a 256 sheet")


def rgb(hexs, t=1.0):
    return tuple(max(0, min(255, round(int(hexs[i:i + 2], 16) * t))) for i in (0, 2, 4)) + (255,)


def faces(b):
    u, v, w, h, d = b.u, b.v, b.w, b.h, b.d
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def paint(name, parts, size, palette, pattern):
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    rng = random.Random(name)
    for _, p in parts.walk():
        for b in p.boxes:
            ramp = palette.get(b.key) or palette["body"]
            top, side, belly = ramp[0], ramp[1 if len(ramp) > 1 else 0], ramp[2 if len(ramp) > 2 else 0]
            for face, (x0, y0, fw, fh) in faces(b).items():
                for y in range(fh):
                    for x in range(fw):
                        col = top if face == "top" else belly if face == "bottom" else side
                        if face not in ("top", "bottom") and fh > 2 and y == fh - 1:
                            col = belly
                        if face not in ("top", "bottom") and fh > 3 and y == 0:
                            col = top
                        light = {"top": 1.05, "bottom": .86, "back": .95}.get(face, 1.0)
                        if rng.random() < 0.16:
                            light *= rng.choice((.9, 1.07))
                        px = rgb(col, light)
                        if b.key == "body":
                            px = mark(pattern, face, x, y, fw, fh, px, palette, rng)
                        im.putpixel((x0 + x, y0 + y), px)
            if b.eye and b.d >= 2 and b.h >= 2:
                f = faces(b)
                ey = f["right"][1] + min(1, b.h - 1)
                im.putpixel((f["right"][0] + b.d - min(2, b.d), ey), rgb("101014"))
                im.putpixel((f["left"][0] + min(1, b.d - 1), ey), rgb("101014"))
    return im


def mark(pattern, face, x, y, fw, fh, px, palette, rng):
    side = face in ("left", "right")
    if pattern == "stripes" and face != "bottom" and x % 2 == 0:
        return rgb(palette["fin"][0], 0.95)
    if pattern == "spots" and face in ("top", "left", "right") and rng.random() < 0.10:
        return tuple(min(255, c + 34) for c in px[:3]) + (255,)
    if pattern == "starry" and face in ("top", "left", "right") and (x % 3 == 1 and y % 3 == 1 or rng.random() < 0.03):
        return rgb("e9edea")
    if pattern == "throat" and (face == "bottom" and x % 2 == 0 or side and y >= fh - 2 and x % 2 == 0):
        return rgb("9aa0a2")
    if pattern == "bands" and face == "top" and y % 3 == 0:
        return tuple(round(c * 0.86) for c in px[:3]) + (255,)
    if pattern == "backstripe" and face == "top" and fw >= 2 and x == fw // 2:
        return rgb("f6f2ea")
    if pattern == "spiral" and side and (x + y) % 3 == 0:
        return tuple(round(c * 0.8) for c in px[:3]) + (255,)
    if pattern == "lights" and side and y == fh // 2 and x % 3 == 1:
        return rgb("dff7ff")
    if pattern == "liver" and side and fw > 3 and x == fw // 2 and y == fh // 2:
        return rgb("c96a6a")
    return px


# ---- Java ----------------------------------------------------------------------------------------------------------

def num(v):
    v = round(float(v), 2)
    return (f"{int(v)}" if v == int(v) else f"{v}F")


def java(all_shapes, sizes):
    cases, scales, anims = [], [], []
    for name, (root, scale, _pal, _pat) in all_shapes.items():
        lines, ids = [], {}
        for n, (path, p) in enumerate(root.walk()):
            ids[path] = f"p{n}"
            parent = ids[path.rsplit("/", 1)[0]] if "/" in path else "root"
            cubes = "CubeListBuilder.create()" + "".join(
                f".texOffs({b.u}, {b.v}).addBox({num(b.x)}, {num(b.y)}, {num(b.z)}, {b.w}, {b.h}, {b.d})" for b in p.boxes)
            pose = (f"PartPose.offset({num(p.pivot[0])}, {num(p.pivot[1])}, {num(p.pivot[2])})" if not any(p.rot) else
                    f"PartPose.offsetAndRotation({num(p.pivot[0])}, {num(p.pivot[1])}, {num(p.pivot[2])}, "
                    f"{num(p.rot[0])}, {num(p.rot[1])}, {num(p.rot[2])})")
            lines.append(f'                PartDefinition p{n} = {parent}.addOrReplaceChild("{p.name}", {cubes}, {pose});')
            if p.role:
                anims.append(f'            case "{name}/{path}" -> new Anim(Role.{p.role.upper()}, {num(p.phase)}, {num(p.amp)});')
        # A part no child hangs from needs no variable; javac would only warn, but keep the file clean.
        body = "\n".join(lines)
        for n in range(len(lines)):
            if f"p{n}.addOrReplaceChild" not in body:
                body = body.replace(f"PartDefinition p{n} = ", "", 1)
        cases.append(f'            case "{name}" -> {{\n{body}\n                yield {sizes[name]};\n            }}')
        scales.append(f'            case "{name}" -> {num(scale) if "F" in num(scale) else num(scale) + "F"};')
    return f'''package com.cybersicilian.exile_wilderness.client.sea;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * GENERATED by tools/textures/sea_creatures.py: do not edit. The sea creatures' boxes (#3624), their texture offsets
 * as that script packed them on each skin, each model's scale, and how each moving part moves.
 */
public final class SeaShapes {{
    /** How a part moves; see the script's header. */
    public enum Role {{ TAIL, FLUKE, FIN, LEG, SWAY, WAVE, JAW, BELL, ROPE, PACK }}

    public record Anim(Role role, float phase, float amp) {{
    }}

    /** A moving part, found in a baked model. */
    public record Moving(ModelPart part, Anim anim) {{
    }}

    private SeaShapes() {{
    }}

    public static LayerDefinition layer(String kind) {{
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        int sheet = switch (kind) {{
{chr(10).join(cases)}
            default -> throw new IllegalArgumentException(kind);
        }};
        return LayerDefinition.create(mesh, sheet, sheet);
    }}

    public static float scale(String kind) {{
        return switch (kind) {{
{chr(10).join(scales)}
            default -> 1F;
        }};
    }}

    /** Every moving part under {{@code part}} (a baked model's root), each with how it moves. */
    public static List<Moving> moving(String kind, ModelPart part) {{
        List<Moving> out = new ArrayList<>();
        collect(kind, part, out);
        return out;
    }}

    private static void collect(String path, ModelPart part, List<Moving> out) {{
        // ModelPart keeps its children by name but tells no names; walk the names the script wrote instead.
        for (String name : NAMES) {{
            if (!part.hasChild(name)) {{
                continue;
            }}
            ModelPart kid = part.getChild(name);
            String here = path + "/" + name;
            Anim anim = anim(here);
            if (anim != null) {{
                out.add(new Moving(kid, anim));
            }}
            collect(here, kid, out);
        }}
    }}

    private static final String[] NAMES = {{{", ".join(sorted({'"' + p.name + '"' for r, *_ in all_shapes.values() for _, p in r.walk()}))}}};

    private static Anim anim(String path) {{
        return switch (path) {{
{chr(10).join(anims)}
            default -> null;
        }};
    }}
}}
'''


def main():
    all_shapes = shapes()
    sizes = {name: pack(root) for name, (root, *_rest) in all_shapes.items()}
    if "--list" in sys.argv:
        for name, (root, scale, *_r) in all_shapes.items():
            boxes = [b for _, p in root.walk() for b in p.boxes]
            print(f"{name:20} {len(boxes):3} boxes, sheet {sizes[name]:3}, scale {scale}")
        return 0
    skins = {name: paint(name, root, sizes[name], pal, pat) for name, (root, _s, pal, pat) in all_shapes.items()}
    code = java(all_shapes, sizes)
    if "--check" in sys.argv:
        stale = [n for n, im in skins.items() if not (SKINS / f"{n}.png").exists()
                 or Image.open(SKINS / f"{n}.png").convert("RGBA").tobytes() != im.tobytes()]
        if not JAVA.exists() or JAVA.read_text() != code:
            stale.append(JAVA.name)
        print(f"OUT OF DATE: {stale}" if stale else f"OK: {len(skins)} skins and SeaShapes.java up to date.")
        return 1 if stale else 0
    SKINS.mkdir(parents=True, exist_ok=True)
    for n, im in skins.items():
        im.save(SKINS / f"{n}.png")
    JAVA.parent.mkdir(parents=True, exist_ok=True)
    JAVA.write_text(code)
    print(f"Wrote {len(skins)} skins and {JAVA.name}.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
