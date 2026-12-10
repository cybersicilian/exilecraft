#!/usr/bin/env python3
"""The Ledger's anatomical plates: the Body page's figure, one per species (Ian, 2 Dec 2026: the body changes with the
species), drawn from behind, as the HUD's figure is.

A plate is a row of seven cells: each part's watercolour wash in BodyPart order (the page tints it by the part's
health), then the pen's drawing over them all. A body is a build (how tall, how broad, how thick the limbs) and what
stands on it (ears, horns, a back, a tail), each belonging to the part it would be hurt with. What stands on it is the
species' form in the look kit (Ian, 4 Dec 2026: the figure must match the species), the same one its body in the world
wears, so a new species needs only its form; the PLANS are the bodies a build can't describe. Parts are painted front
to back, so a tail covers the legs and wings the arms.

    python3 tools/gui/body_plates.py [--check | --sheet out.png]

Writes textures/ledger/body/<species>.png and body_plates.json (each part's box and the point its label points at),
and hud_figures.json: the same body shrunk to the HUD's 16 x 27 figure (#1759), one row string per line, each pixel
the BodyPart index it shows (0 to 5) or '.', so the HUD draws each species in its own shape from the one drawing.
--check exits 1 if any is stale or a species has no HUD figure; a species with no form, or a part with no drawing,
stops it.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image, ImageChops, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main/resources"
ASSETS = CORE / "assets/exile_core"
OUT = ASSETS / "textures/ledger/body"
TABLE = ASSETS / "body_plates.json"
HUD_TABLE = ASSETS / "hud_figures.json"
SPECIES = CORE / "data/exile_core/exile/characters/species.json"
LOOKS = ASSETS / "exile_appearance/sleepers.json"

W, H, FEET, NECK = 112, 192, 185, 41
HUD_W, HUD_H, HUD_FILL = 16, 27, 0.3   # the HUD figure's pixels, and how much of one a body must cover to show
PARTS = ["head", "torso", "left_arm", "right_arm", "left_leg", "right_leg"]
WASH, PEN = (246, 243, 232), (58, 36, 20)
Y, X = np.mgrid[0:H, 0:W]
Point = tuple[float, float, float]


def tube(*chain: Point) -> np.ndarray:
    """A limb that swells from point to point; x is measured from the spine, left negative."""
    inside = np.zeros((H, W), bool)
    for (x0, y0, r0), (x1, y1, r1) in zip(chain, chain[1:]):
        dx, dy = x1 - x0, y1 - y0
        t = np.clip(((X - W / 2 + 0.5 - x0) * dx + (Y - y0) * dy) / max(1e-6, dx * dx + dy * dy), 0, 1)
        inside |= np.hypot(X - W / 2 + 0.5 - x0 - t * dx, Y - y0 - t * dy) <= r0 + (r1 - r0) * t + 0.3
    return inside


def poly(*points: tuple[float, float]) -> np.ndarray:
    im = Image.new("1", (W, H))
    ImageDraw.Draw(im).polygon([(W / 2 + x, y) for x, y in points], fill=1)
    return np.array(im)


class Body:
    """One species' figure: shapes front to back, and the pen's marks."""

    def __init__(self, tall=1.0, wide=1.0, thick=1.0, head=1.0, shoulder=23, chest=16, waist=13, hips=14, arm=1.0,
                 leg=1.0, reach=1.0, legs=True, arms=True, skull: list[Point] | None = None):
        self.tall, self.wide, self.thick, self.head = tall, wide, thick, head
        self.shapes: list[tuple[str, np.ndarray]] = []
        self.marks: list[tuple[tuple[float, float], tuple[float, float], int]] = []
        self.dots: list[tuple[float, float, int]] = []
        self.hair = True
        self.owned: set[str] = set()   # what the plan draws itself, so dress() leaves it
        base: list[tuple[str, np.ndarray]] = []
        skull = skull or [(0, 20, 11), (0, 27, 10), (0, 33, 6)]
        base.append(("head", self.limb(*[self.at("head", x, y, r) for x, y, r in skull])))
        s = shoulder
        torso = self.limb((0, 41, 6), (0, 54, chest), (0, 72, waist), (0, 90, hips), (0, 95, hips))
        torso |= self.limb((7 - s, 49, 7), (0, 45, 8), (s - 7, 49, 7))
        base.append(("torso", torso & (Y < self.y(104) - np.abs(X - W / 2 + 0.5) * 0.25)))
        if arms:
            base += self.pair("arm", lambda m: self.limb(*[(m * (4 - s - x), 51 + (y - 51) * reach, r * arm) for x, y, r in (
                (0, 51, 7), (7, 68, 6), (12, 86, 5), (15, 100, 4), (18, 104, 4), (17, 113, 3))]))
        if legs:
            base += self.pair("leg", lambda m: self.limb(*[(m * x, y, r * leg) for x, y, r in (
                (-9, 103, 10), (-12, 126, 9), (-13, 146, 7), (-13, 158, 7), (-14, 174, 5), (-14, 180, 4), (-20, 182, 3))]))
        self.base = base

    def y(self, y: float) -> float:
        return FEET - (FEET - y) * self.tall

    def at(self, part: str, x: float, y: float, r: float = 0.0) -> Point:
        """A point drawn for a human's head, on this one: the head grows from the neck, and what stands on it with it."""
        if part != "head":
            return x, y, r
        return x * self.head, NECK - (NECK - y) * self.head, r * self.head

    def limb(self, *chain: Point) -> np.ndarray:
        return tube(*[(x * self.wide, self.y(y), r * self.thick) for x, y, r in chain])

    @staticmethod
    def pair(kind: str, shape) -> list[tuple[str, np.ndarray]]:
        return [(f"left_{kind}", shape(1)), (f"right_{kind}", shape(-1))]

    def on(self, part: str, *chain: Point, both: bool = False) -> "Body":
        """A swelling shape on a part; both: and its mirror image (an arm's or leg's goes to the other one)."""
        for m in (1, -1) if both else (1,):
            p = part if m == 1 else part.replace("left", "right")
            self.shapes.append((p, self.limb(*[self.at(p, m * x, y, r) for x, y, r in chain])))
        return self

    def flat(self, part: str, *points: tuple[float, float], both: bool = False) -> "Body":
        """A pointed shape on a part."""
        for m in (1, -1) if both else (1,):
            p = part if m == 1 else part.replace("left", "right")
            at = [self.at(p, m * x, y)[:2] for x, y in points]
            self.shapes.append((p, poly(*[(x * self.wide, self.y(y)) for x, y in at])))
        return self

    def line(self, *points: tuple[float, float], a: int = 100, both: bool = False) -> "Body":
        for m in (1, -1) if both else (1,):
            self.marks += [((m * x0, y0), (m * x1, y1), a) for (x0, y0), (x1, y1) in zip(points, points[1:])]
        return self

    def dot(self, *points: tuple[float, float], a: int = 170, both: bool = False) -> "Body":
        for m in (1, -1) if both else (1,):
            self.dots += [(m * x, y, a) for x, y in points]
        return self

    def bald(self) -> "Body":
        self.hair = False
        return self.own("hair")

    def own(self, *slots: str) -> "Body":
        self.owned.update(slots)
        return self

    # ---- drawing -----------------------------------------------------------------------------------------------

    def masks(self) -> dict[str, np.ndarray]:
        out = {p: np.zeros((H, W), bool) for p in PARTS}
        taken = np.zeros((H, W), bool)
        for part, m in self.shapes + self.base:
            out[part] |= m & ~taken
            taken |= m
        return out

    def edges(self) -> np.ndarray:
        """The outline of every shape where it shows, so a wing's edge is drawn over the back it lies on."""
        edge = np.zeros((H, W), bool)
        taken = np.zeros((H, W), bool)
        for _, m in self.shapes + self.base:
            show = m & ~taken
            edge |= show & ~(np.roll(m, 1, 0) & np.roll(m, -1, 0) & np.roll(m, 1, 1) & np.roll(m, -1, 1))
            edge |= show & (np.roll(taken, 1, 0) | np.roll(taken, -1, 0) | np.roll(taken, 1, 1) | np.roll(taken, -1, 1))
            taken |= m
        return edge

    def image(self) -> Image.Image:
        masks = self.masks()
        out = np.zeros((H, W * (len(PARTS) + 1), 4), np.uint8)
        for i, p in enumerate(PARTS):   # the wash: pooled to the lower right, left light down its lit side
            m = masks[p]
            lit, pool = m & ~np.roll(m, 3, 1), m & ~np.roll(np.roll(m, -3, 1), -2, 0)
            cell = out[:, i * W:(i + 1) * W]
            cell[..., :3][m] = WASH
            cell[..., 3] = np.where(m, np.where(pool, 225, np.where(lit, 110, 175)), 0)
        ink = np.zeros((H, W), int)
        whole = np.zeros((H, W), bool)
        for m in masks.values():
            whole |= m
            ink = np.maximum(ink, np.where(m & ~np.roll(m, -5, 1) & ((X + Y) % 3 == 0), 70, 0))
        if self.hair:
            brow = self.y(41 - 21) + 1
            ink = np.maximum(ink, np.where(masks["head"] & (Y <= brow) & ((X + Y * 2) % 4 == 0), 150, 0))
        layer = Image.new("L", (W, H))
        pen = ImageDraw.Draw(layer)
        for (x0, y0), (x1, y1), a in self.marks:
            pen.line([(W / 2 + x0 * self.wide, self.y(y0)), (W / 2 + x1 * self.wide, self.y(y1))], fill=a)
        for x, y, a in self.dots:
            pen.rectangle([W / 2 + x * self.wide, self.y(y), W / 2 + x * self.wide + 1, self.y(y) + 1], fill=a)
        ink = np.maximum(ink, np.where(whole, np.array(layer), 0))
        ink = np.maximum(ink, np.where(self.edges(), 215, 0))
        cell = out[:, len(PARTS) * W:]
        cell[..., :3] = PEN
        cell[..., 3] = ink
        return Image.fromarray(out, "RGBA")

    def hud(self) -> list[str]:
        """The HUD's figure: each pixel the part covering most of it, the limbs laid over what stands on them so a
        wing or a back never hides an arm's health; '.' where the body covers less than HUD_FILL."""
        masks = {p: np.zeros((H, W), bool) for p in PARTS}
        taken = np.zeros((H, W), bool)
        for part, m in self.base + self.shapes:
            masks[part] |= m & ~taken
            taken |= m
        cover = np.stack([np.asarray(Image.fromarray(masks[p].astype(np.uint8) * 255).resize((HUD_W, HUD_H), Image.BOX),
                                     float) / 255 for p in PARTS])
        shown = np.where(cover.sum(0) >= HUD_FILL, cover.argmax(0), -1)
        return ["".join("." if v < 0 else str(v) for v in row) for row in shown]

    def table(self) -> dict[str, list[int]]:
        """Each part's box (x, y, w, h) and the point in it its label points at."""
        out = {}
        for p, m in self.masks().items():
            ys, xs = np.nonzero(m)
            # the label points into the part itself, not at an ear or a wing that hangs off it
            core = m & next((s for q, s in self.base if q == p), m)
            cy, cx = np.nonzero(core if core.any() else m)
            ty, tx = np.quantile(cy, 0.3 if p == "torso" else 0.5), cx.mean()
            i = int(np.argmin((cy - ty) ** 2 + (cx - tx) ** 2))
            out[p] = [int(v) for v in (xs.min(), ys.min(), np.ptp(xs) + 1, np.ptp(ys) + 1, cx[i], cy[i])]
        return out


# ---------------------------------------------------------------- what stands on a body
# Each drawer is named as the look kit's forms name the part (exile_appearance/sleepers.json, "forms"; written by
# tools/skins/forms.py), so a plate wears what the species' body in the world wears.

def spine(b: Body) -> Body:
    return (b.line((0, 50), (0, 88), a=90).line((-9, 56), (-8, 63), (-6, 65), a=80, both=True)
            .line((-3, 93), (3, 93), a=80).line((-16, 148), (-10, 148), a=90, both=True))


def spikes(b: Body, size: float = 5) -> Body:
    for y in range(44, 96, 9):
        b.flat("torso", (-3, y + 6), (0, y - size), (3, y + 6))
    return b


Drawer = Callable[[Body], Body]

EARS: dict[str, Drawer] = {
    "cat": lambda b: b.flat("head", (-10, 20), (-10, 6), (-2, 13), both=True),
    "floppy": lambda b: b.on("head", (-9, 15, 4), (-14, 22, 4), (-14, 31, 3), both=True),
    "long": lambda b: b.flat("head", (-9, 23), (-27, 15), (-10, 29), both=True),
    "cow": lambda b: b.flat("head", (-8, 22), (-30, 22), (-24, 30), (-9, 30), both=True),
    "pig": lambda b: b.on("head", (-11, 20, 3), (-18, 24, 5), (-20, 33, 4), both=True),
    "fin": lambda b: b.flat("head", (-9, 20), (-19, 14), (-16, 21), (-21, 24), (-15, 28), (-9, 32), both=True),
    "tufted": lambda b: b.flat("head", (-9, 19), (-15, 9), (-13, 19), (-17, 21), (-9, 26), both=True),
    "round": lambda b: b.on("head", (-10, 15, 4), (-12, 14, 4), both=True),
    "bat": lambda b: b.flat("head", (-8, 18), (-23, 3), (-19, 15), (-13, 28), both=True).line((-10, 22), (-19, 9), a=110, both=True),
    "jackal": lambda b: b.flat("head", (-10, 19), (-14, 0), (-3, 12), both=True).line((-10, 16), (-12, 5), a=90, both=True),
}

HORNS: dict[str, Drawer] = {
    "bull": lambda b: b.on("head", (-9, 17, 4), (-19, 16, 4), (-25, 9, 2), (-24, 3, 1), both=True),
    "stubs": lambda b: b.on("head", (-6, 12, 3), (-9, 7, 2), (-8, 2, 1), both=True),
    "swept": lambda b: b.on("head", (-7, 14, 3), (-13, 8, 3), (-15, 0, 1), both=True),
    "curved": lambda b: b.on("head", (-6, 13, 3), (-14, 9, 3), (-19, 3, 2), (-16, 0, 1), both=True),
    "ram": lambda b: b.on("head", (-6, 12, 3), (-13, 7, 3), (-20, 9, 3), (-22, 16, 2), (-18, 21, 2), (-15, 18, 1), both=True),
    "antennae": lambda b: b.on("head", (-4, 11, 1), (-9, 3, 1), (-18, 2, 1), both=True),
    "sprouts": lambda b: b.on("head", (0, 11, 1), (0, 4, 1)).flat("head", (0, 7), (-8, 2), (-7, 8)).flat("head", (0, 5), (8, 0), (6, 7)),
    "crystal": lambda b: (b.flat("head", (-3, 12), (-1, 0), (3, 12)).flat("head", (-9, 15), (-11, 4), (-3, 11))
                          .flat("head", (9, 15), (11, 6), (4, 11))),
    "antlers": lambda b: b.on("head", (-6, 13, 2), (-12, 6, 2), (-18, 3, 1), both=True).on("head", (-12, 6, 2), (-11, 0, 1), both=True),
    "embers": lambda b: b.on("head", (-5, 14, 4), (-9, 7, 3), (-4, 1, 1)).on("head", (4, 13, 5), (8, 5, 3), (13, 2, 1)),
}

TAILS: dict[str, Drawer] = {
    "cat": lambda b: b.on("torso", (0, 96, 3), (4, 118, 3), (16, 138, 3), (32, 138, 3), (38, 124, 3), (34, 112, 2)),
    "bushy": lambda b: b.on("torso", (0, 97, 3), (6, 112, 6), (14, 130, 8), (24, 144, 4), (30, 148, 1)),
    "lizard": lambda b: b.on("torso", (0, 96, 8), (3, 122, 7), (12, 148, 5), (28, 166, 4), (44, 170, 1)),
    "serpent": lambda b: b.on("torso", (0, 96, 3), (5, 122, 3), (16, 148, 2), (32, 166, 2), (48, 170, 1)),
    "imp": lambda b: b.on("torso", (0, 97, 2), (8, 120, 2), (26, 132, 2), (38, 122, 1)).flat("torso", (34, 122), (46, 112), (44, 126)),
    "cow": lambda b: b.on("torso", (0, 96, 2), (2, 124, 2), (5, 140, 1)).on("torso", (5, 140, 2), (7, 148, 4), (8, 156, 1)),
    "pig": lambda b: b.on("torso", (0, 96, 2), (5, 100, 2), (3, 105, 2), (-3, 102, 1)),
    "feathers": lambda b: b.flat("torso", (-5, 94), (-12, 124), (-5, 119), (0, 130), (5, 119), (12, 124), (5, 94)),
}


def _wings(b: Body) -> Body:
    b.flat("torso", (-4, 52), (-22, 38), (-50, 18), (-54, 34), (-51, 50), (-46, 62), (-38, 72), (-28, 80), (-16, 88), (-6, 90), both=True)
    for i, (x, y) in enumerate(((-51, 50), (-46, 62), (-38, 72), (-28, 80), (-16, 88))):
        b.line((-14 + i, 50 + i * 4), (x, y), a=110, both=True)
    return b


def _shell(b: Body) -> Body:
    """A tortoise's dome over the back, in scutes."""
    b.on("torso", (0, 47, 22), (0, 68, 27), (0, 90, 22), (0, 96, 12))
    for y0, y1 in ((48, 61), (61, 75), (75, 89)):
        b.line((-9, y0), (9, y0), a=130).line((-9, y0), (-10, y1), a=130, both=True)
    b.line((-9, 89), (9, 89), a=130)
    return b.line((-9, 55), (-23, 50), a=110, both=True).line((-10, 68), (-26, 68), a=110, both=True).line((-10, 82), (-23, 88), a=110, both=True)


def _mushrooms(b: Body) -> Body:
    for x, y, r in ((-16, 44, 8), (13, 48, 7), (-5, 68, 5), (19, 64, 5)):
        b.flat("torso", (x - r, y), (x - r * 0.7, y - r * 0.8), (x, y - r), (x + r * 0.7, y - r * 0.8), (x + r, y))
        b.on("torso", (x, y, 1.5), (x, y + 4, 1.5)).dot((x - r * 0.4, y - r * 0.5), (x + r * 0.3, y - r * 0.6), a=150)
    return b


def _moss(b: Body) -> Body:
    for part, x, y, m in (("torso", -21, 44, 1), ("torso", -14, 41, 1), ("torso", 18, 42, -1), ("torso", 24, 47, -1),
                          ("left_arm", -33, 86, 1), ("right_leg", 20, 122, -1), ("torso", -13, 96, 1), ("torso", 12, 97, -1)):
        b.on(part, (x, y, 1), (x - 4 * m, y - 4, 3), (x - 8 * m, y - 10, 1))
    return b


def _crystals(b: Body) -> Body:
    b.flat("torso", (-20, 48), (-30, 28), (-12, 44)).flat("torso", (20, 48), (27, 33), (12, 44))
    b.flat("torso", (-6, 70), (0, 46), (7, 70), (1, 80)).line((0, 46), (1, 80), a=120)
    return b.flat("left_arm", (-31, 84), (-42, 76), (-32, 94)).flat("right_leg", (18, 120), (30, 112), (20, 132))


def _wrappings(b: Body) -> Body:
    for y in range(12, 182, 7):
        b.line((-40, y + 5), (40, y - 4), a=95)
    return (b.flat("left_arm", (-33, 98), (-44, 112), (-38, 128), (-40, 112), (-31, 104))
            .flat("torso", (9, 92), (20, 108), (15, 126), (16, 108), (6, 98)))


BACKS: dict[str, Drawer] = {
    "wings": _wings, "spines": lambda b: spikes(b, 6), "shell": _shell, "mushrooms": _mushrooms, "moss": _moss,
    "crystals": _crystals, "wrappings": _wrappings, "fin": lambda b: b.flat("torso", (-2, 52), (0, 44), (5, 60), (2, 84)),
    "boiler": lambda b: (b.on("torso", (0, 56, 9), (0, 80, 9)).on("torso", (6, 44, 2), (6, 34, 2))
                         .line((-8, 62), (8, 62), a=150).line((-8, 74), (8, 74), a=150)),
}


def _tufts(b: Body) -> Body:
    for x, y in ((-14, 50), (-6, 64), (-13, 80), (-29, 72), (-33, 92), (-12, 118), (-14, 142), (-13, 162)):
        b.line((x - 2, y), (x, y + 3), (x + 2, y), a=110, both=True)
    return b


# a hide seen from behind; a plate that has a plan of its own draws its hide itself, and a face's marks don't show
HIDES: dict[str, Drawer] = {
    "tufts": _tufts,
    "dapples": lambda b: b.dot((-12, 54), (8, 58), (-4, 74), (13, 84), (-29, 76), (31, 90), (-12, 124), (13, 136), (-13, 156), a=140),
    "plates": lambda b: (b.line((-30, 70), (-24, 69), a=130, both=True).line((-33, 88), (-27, 88), a=130, both=True)
                         .line((-18, 124), (-7, 124), a=130, both=True).line((-19, 148), (-8, 148), a=130, both=True)),
}

FEATURES: tuple[tuple[str, dict[str, Drawer]], ...] = (("back", BACKS), ("tail", TAILS), ("ears", EARS), ("horns", HORNS))
HUMAN = {"build": {k: [1, 1, 1] for k in ("head", "body", "arms", "legs")}, "features": {}, "bare": []}
FORMS: dict[str, dict] = {f["species"]: f for f in json.loads(LOOKS.read_text(encoding="utf-8"))["forms"]}


def form(species: str) -> dict:
    return FORMS.get(species, HUMAN) if species == "human" else FORMS[species]


def built(species: str) -> Body:
    """A body as broad as the look kit's build: across, its torso, arms, legs and head are as many times a human's."""
    b = form(species)["build"]
    body = b["body"][0]
    return Body(head=b["head"][0], shoulder=23 * body, chest=16 * body, waist=13 * body, hips=14 * body,
                arm=b["arms"][0], leg=b["legs"][0])


def plain(species: str, spined: bool = True) -> Body:
    """The plate of a species with no plan of its own: its build, its spine, and its hide where a back shows it."""
    b = built(species)
    return HIDES.get(form(species)["features"].get("hide", ""), lambda x: x)(spine(b) if spined else b)


def dress(species: str, b: Body) -> Body:
    """Puts on what the species' body in the world wears (its form), where the plan has not drawn that part itself."""
    f = form(species)
    if "hair" not in b.owned:
        b.hair = "hair" not in f["bare"]
    for slot, drawers in FEATURES:
        kind = f["features"].get(slot)
        if kind and slot not in b.owned:
            if kind not in drawers:
                raise SystemExit(f"body_plates.py: no drawing for {species}'s {slot} '{kind}'; add it to {slot.upper()}")
            drawers[kind](b)
    return b


# ---------------------------------------------------------------- the species with a body of their own

def _coilkin() -> Body:
    b = Body(legs=False, hips=15, skull=[(0, 20, 11), (0, 27, 11), (0, 33, 7)]).own("tail")   # its coils are its tail
    b.base += [("left_leg", tube((0, 98, 15), (-8, 118, 15), (-16, 138, 14), (-4, 152, 12))),
               ("right_leg", tube((-4, 152, 12), (20, 156, 12), (30, 168, 10), (8, 176, 8), (-20, 177, 6), (-42, 168, 3), (-48, 158, 1)))]
    for y in range(106, 150, 6):
        b.line((-2 - (y - 100) * 0.35 - 10, y), (-2 - (y - 100) * 0.35 + 10, y + 2), a=90)
    for x in range(0, 34, 7):
        b.line((x, 150), (x - 3, 164), a=90)
    for y in range(46, 90, 10):   # the diamonds down its back
        b.line((0, y), (-4, y + 5), (0, y + 10), (4, y + 5), (0, y), a=110)
    return b


def _mantlefolk() -> Body:
    b = Body(legs=False, arms=False, shoulder=20, hips=16, skull=[(0, 13, 11), (0, 22, 14), (0, 34, 9)]).own("back", "tail")
    arms = [(4 - 20, 51, 7), (-26, 66, 6), (-34, 78, 5), (-46, 84, 4), (-51, 76, 2)], \
           [(-16, 62, 6), (-26, 84, 5), (-32, 102, 4), (-44, 110, 3), (-50, 104, 2)]
    legs = [(-11, 96, 8), (-18, 124, 7), (-30, 146, 6), (-44, 156, 4), (-50, 148, 2)], \
           [(-5, 98, 8), (-8, 130, 7), (-12, 156, 6), (-22, 176, 5), (-34, 178, 2)]
    for kind, chains in (("arm", arms), ("leg", legs)):   # its tentacles are its limbs
        for c in chains:
            b.base += Body.pair(kind, lambda m, c=c: b.limb(*[(m * x, y, r) for x, y, r in c]))
            b.dot(*[(x, y) for x, y, _ in c[1:4]], a=120, both=True)
    return b


def _myrmid() -> Body:
    b = Body(shoulder=22, chest=14, waist=8, hips=9, arm=0.8, leg=0.8, skull=[(0, 22, 12), (0, 30, 9), (0, 35, 4)]).own("back")
    b.on("torso", (0, 92, 9), (0, 108, 13), (0, 124, 9), (0, 134, 2))                       # the abdomen behind the legs' tops
    b.base += Body.pair("arm", lambda m: b.limb(*[(m * x, y, r) for x, y, r in ((-12, 68, 4), (-26, 78, 4), (-30, 96, 3), (-26, 108, 2))]))
    for y in (104, 112, 120, 127):
        b.line((-10, y), (0, y + 2), (10, y), a=120)
    b.line((-12, 58), (12, 58), a=120).line((-9, 70), (9, 70), a=120)
    return b.on("head", (-7, 36, 2), (-9, 41, 2), (-4, 44, 1), both=True)


def _smokeborn() -> Body:
    b = Body(legs=False, hips=12, skull=[(0, 20, 11), (0, 27, 10), (0, 33, 6)])
    b.base += Body.pair("leg", lambda m: b.limb(*[(m * x, y, r) for x, y, r in (
        (-8, 103, 9), (-13, 122, 10), (-8, 140, 8), (-14, 156, 6), (-8, 168, 4), (-13, 178, 1))]))
    for x, y in ((-12, 60), (9, 66), (-8, 78), (10, 84), (-12, 124), (12, 128), (-9, 144), (9, 146)):
        b.line((x - 4, y), (x - 2, y - 3), (x + 2, y - 2), (x + 4, y - 5), a=100)
    return b.dot((-1, 62), (1, 62), (-1, 64), (1, 64), (0, 60), a=230)


def _wrought() -> Body:
    b = Body(shoulder=24, chest=17, waist=15, hips=15, arm=1.05, leg=1.05, skull=[(0, 20, 11), (0, 30, 11), (0, 34, 8)])
    b.dot((-17, 52), (-14, 92), (-10, 16), (-10, 28), (-12, 112), (-13, 140), (-13, 162), (-28, 70), (-33, 90), (-6, 59), (-6, 77), both=True)
    return (b.line((-20, 126), (-4, 126), a=130, both=True).line((-21, 150), (-6, 150), a=130, both=True)
            .line((-33, 72), (-21, 70), a=130, both=True).line((-36, 90), (-26, 90), a=130, both=True).line((-9, 24), (9, 24), a=130))


def _umvuthana() -> Body:
    b = spine(Body(tall=0.8, wide=0.95, thick=0.9, head=1.1)).bald().own("ears")   # the mask's feathers stand for its tufts
    b.on("head", (0, 22, 16), (0, 28, 16))                                                  # the mask's rim, seen past the head
    for x, y in ((-18, 2), (-9, -6), (0, -9), (9, -6), (18, 2)):
        b.flat("head", (x * 0.45 - 3, 11), (x, y), (x * 0.45 + 3, 11))
    return b.flat("torso", (-15, 94), (-19, 114), (-12, 110), (-7, 118), (0, 111), (7, 118), (12, 110), (19, 114), (15, 94))


def _graven() -> Body:
    b = Body(wide=1.08, thick=1.12, shoulder=25, chest=17, waist=16, hips=15, head=0.95)
    return (b.line((-12, 48), (-6, 60), (-10, 70), (-3, 84), a=140).line((8, 52), (12, 66), (6, 76), a=140)
            .line((-30, 64), (-26, 72), (-31, 80), a=140).line((10, 112), (15, 124), (9, 136), a=140)
            .line((-15, 130), (-10, 142), (-15, 152), a=140).line((-6, 14), (-2, 22), (-6, 30), a=140))


def _gravewoken() -> Body:
    b = Body(thick=0.82, waist=11)
    for y in (54, 60, 66, 72):
        b.line((-12, y + 2), (-3, y), a=130, both=True)
    return (b.line((0, 46), (0, 90), a=150).dot(*[(-1, y) for y in range(48, 90, 6)], a=150)
            .line((-12, 112), (-14, 140), a=100, both=True).line((-27, 64), (-32, 86), a=100, both=True))


def _starborn() -> Body:
    b = spine(Body(thick=0.88, shoulder=21))
    for x, y in ((-12, 54), (7, 60), (-4, 74), (11, 82), (-13, 118), (12, 136), (-12, 160), (-30, 80), (31, 92)):
        b.line((x - 2, y), (x + 2, y), a=170).line((x, y - 2), (x, y + 2), a=170)
    return b.line((-12, 54), (7, 60), (-4, 74), (11, 82), a=70)


def _runehand() -> Body:
    b = spine(Body(tall=0.72, wide=1.0, thick=0.98, head=1.18, shoulder=25, chest=18, waist=17, hips=16, arm=1.1, leg=1.05))
    b.on("head", (-8, 34, 4), (-12, 46, 3), (-11, 58, 2), both=True).line((-14, 42), (-9, 44), a=140, both=True).line((-14, 50), (-9, 52), a=140, both=True)
    return b.line((35, 98), (35, 108), a=220).line((35, 100), (38, 103), (35, 105), a=220)


def _marshling() -> Body:
    b = Body(shoulder=22, chest=18, waist=19, hips=17, arm=0.8, leg=0.85, skull=[(-9, 26, 9), (0, 27, 10), (9, 26, 9)])
    b.on("head", (-11, 16, 5), (-11, 17, 5), both=True)
    b.flat("left_leg", (-14, 176), (-32, 185), (-24, 186), (-8, 186), both=True)
    b.flat("left_arm", (-34, 104), (-47, 118), (-36, 116), (-30, 122), (-32, 106), both=True)
    return spine(b).dot((-9, 60), (-5, 72), (-11, 82), a=110).dot((9, 56), (6, 80), (12, 70), a=110)


def _deep_one() -> Body:
    b = Body(shoulder=25, chest=17, skull=[(0, 18, 11), (0, 27, 12), (0, 35, 9)])
    b.flat("left_arm", (-34, 104), (-46, 118), (-36, 116), (-30, 121), (-32, 106), both=True)
    b.flat("left_leg", (-14, 176), (-31, 185), (-8, 186), both=True)
    for y in range(56, 94, 5):
        b.line((-13, y), (-9, y + 2), a=90, both=True)
    return b


def _tidekin() -> Body:
    b = spine(Body())
    b.flat("left_arm", (-31, 78), (-45, 92), (-33, 100), both=True).flat("left_leg", (-19, 146), (-31, 162), (-17, 168), both=True)
    return b.line((-11, 58), (-6, 61), a=110, both=True).line((-11, 63), (-6, 66), a=110, both=True)


def _cinderborn() -> Body:
    return (Body().line((-6, 48), (-2, 60), (-8, 72), (-4, 88), a=150).line((6, 50), (10, 62), (5, 74), a=150)
            .line((-12, 110), (-9, 128), (-14, 146), a=150).line((11, 116), (14, 136), a=150)
            .line((-26, 60), (-31, 78), a=150).dot((-2, 60), (5, 74), (-8, 72), (-9, 128), a=220))


def _ringtail() -> Body:
    b = plain("ringtail")
    for x, y, r in ((4, 107, 5), (8, 117, 7), (12, 126, 8), (17, 135, 6), (22, 141, 4)):   # the rings round its tail
        b.line((x - r * 0.92, y + r * 0.4), (x + r * 0.92, y - r * 0.4), a=150)
    return b


# A species with no plan here is plain(): its look kit build, its spine and its hide. Plans keep a hand-tuned build
# (the Smallfolk's and Torfolk's scale, too) or a body no build describes; dress() adds their form's parts either way.
PLANS: dict[str, Callable[[], Body]] = {
    "smallfolk": lambda: spine(Body(tall=0.62, wide=0.74, thick=0.74, head=1.25)),
    "torfolk": lambda: spine(Body(tall=1.02, wide=1.12, thick=1.16, head=0.86, shoulder=26, chest=18)),
    "duskfolk": lambda: spine(Body(thick=0.94)), "grimalkin": lambda: spine(Body(thick=0.94)),
    "kobold": lambda: spine(Body(tall=0.7, wide=0.8, thick=0.76, head=1.2)),
    "piglin": lambda: spine(Body(wide=1.04, thick=1.08, shoulder=24, waist=16, hips=15)),
    "endling": lambda: spine(Body(tall=1.02, wide=0.82, thick=0.66, head=1.1, reach=1.25)),
    "illager": lambda: spine(Body(skull=[(0, 12, 10), (0, 24, 10), (0, 34, 8)])),
    "aurochs": lambda: spine(Body(wide=1.08, thick=1.12, shoulder=26, chest=18)),
    "aerieborn": lambda: Body(shoulder=22, thick=0.95),
    "drakekin": lambda: Body(shoulder=25, chest=17, skull=[(0, 20, 11), (0, 28, 11), (0, 34, 8)]),
    "fenhulk": lambda: spine(Body(wide=1.18, thick=1.28, head=0.82, shoulder=27, chest=18, waist=16, hips=15, arm=1.05))
                       .dot((-12, 60), (8, 78), (-6, 88), (14, 56), a=110),
    "mosskin": lambda: spine(Body()).line((-8, 110), (-13, 130), (-10, 150), (-15, 172), a=80, both=True),
    "barrowkin": lambda: Body(thick=0.92),
    "shellback": lambda: plain("shellback", spined=False),
    "coilkin": _coilkin, "mantlefolk": _mantlefolk, "myrmid": _myrmid, "smokeborn": _smokeborn, "wrought": _wrought,
    "umvuthana": _umvuthana, "graven": _graven, "gravewoken": _gravewoken, "starborn": _starborn, "runehand": _runehand,
    "marshling": _marshling, "deep_one": _deep_one, "tidekin": _tidekin, "cinderborn": _cinderborn, "ringtail": _ringtail,
}


def species() -> list[str]:
    return [s["id"] for s in json.loads(SPECIES.read_text(encoding="utf-8"))["species"]]


def outputs() -> tuple[dict[Path, Image.Image], str, str]:
    images, table, hud = {}, {}, {}
    for k in species():
        if k != "human" and k not in FORMS:
            raise SystemExit(f"body_plates.py: {k} has no form in the look kit (tools/skins/forms.py, then sleepers.py)")
        b = dress(k, PLANS[k]() if k in PLANS else plain(k))
        images[OUT / f"{k}.png"] = b.image()
        table[k] = b.table()
        hud[k] = b.hud()
    rows = ",\n".join(f'  "{k}": {json.dumps(v)}' for k, v in table.items())
    figures = ",\n".join(f'  "{k}": [\n' + ",\n".join(f'    "{r}"' for r in v) + "\n  ]" for k, v in hud.items())
    return images, "{\n" + rows + "\n}\n", "{\n" + figures + "\n}\n"


def sheet(path: str) -> None:
    images, _, _ = outputs()
    cols = 8
    out = Image.new("RGBA", (cols * W, -(-len(images) // cols) * (H + 10)), (234, 220, 184, 255))
    pen = ImageDraw.Draw(out)
    tints = [(122, 154, 90)] * 2 + [(200, 154, 58), (122, 154, 90), (176, 58, 42), (150, 160, 80)]
    for i, (p, im) in enumerate(images.items()):
        ox, oy = i % cols * W, i // cols * (H + 10)
        for j in range(len(PARTS) + 1):
            cell = im.crop((j * W, 0, (j + 1) * W, H))
            if j < len(PARTS):
                cell = ImageChops.multiply(cell, Image.new("RGBA", (W, H), (*tints[j], 255)))
            out.alpha_composite(cell, (ox, oy))
        pen.text((ox + 4, oy + H - 4), p.stem, fill=(58, 36, 20, 255))
    out.save(path)


def main() -> int:
    if "--sheet" in sys.argv:
        sheet(sys.argv[sys.argv.index("--sheet") + 1])
        return 0
    images, table, hud = outputs()
    bad = [f"{s}: a plan, but no such species" for s in sorted(set(PLANS) - set(species()))]
    if "--check" in sys.argv:
        for p, im in images.items():
            if not p.exists() or ImageChops.difference(Image.open(p).convert("RGBA"), im).getbbox(alpha_only=False):
                bad.append(f"{p.name}: stale")
        if not TABLE.exists() or TABLE.read_text() != table:
            bad.append(f"{TABLE.name}: stale")
        drawn = json.loads(HUD_TABLE.read_text()) if HUD_TABLE.exists() else {}
        bad += [f"{k}: no HUD figure ({HUD_TABLE.name})" for k in species() if k not in drawn]
        if HUD_TABLE.exists() and HUD_TABLE.read_text() != hud:
            bad.append(f"{HUD_TABLE.name}: stale")
        bad += [f"{p.name}: nothing draws it" for p in sorted(OUT.glob("*.png")) if p not in images]
    else:
        OUT.mkdir(parents=True, exist_ok=True)
        for p, im in images.items():
            im.save(p, optimize=True)
        TABLE.write_text(table)
        HUD_TABLE.write_text(hud)
    print("\n".join(bad) or f"{len(images)} body plates")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
