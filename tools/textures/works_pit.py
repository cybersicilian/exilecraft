"""The open-air fire and refuse works (#3558): the pit kiln by stage, the smouldering charcoal pit, and the landfills.

What is drawn in them keeps its place: a pit kiln's pieces lie at 1.3 before it is packed and at 3.2 once fired
(PotteryRenderers.Kiln), and its stages stand as high as PitKilnBlock's shapes. A landfill is an open pit whose heap is as
high as it is full (LandfillBlockEntity.FILL). Faces: block_drafts/works_pit.png (ChatGPT).
"""
from __future__ import annotations

import json
import os
from pathlib import Path

from PIL import Image

from block_fit import WHOLE, face, sheet
from sprite_fit import cells, keyed, ramp
from works_foundry import GLOW
from works_kit import Element, Works, box

HERE = os.path.dirname(os.path.abspath(__file__))
PALETTE: dict[str, list[str]] = json.load(open(os.path.join(HERE, "palette.json")))["ramps"]
OWN: dict[str, list[str]] = {
    "straw": ["6b4f1e", "8f6d2a", "b08a38", "cfa94d", "e3c46c"], "bark": ["2b2018", "3d2e21", "52402e", "69533c", "80684d"],
    "soil": ["3a2a1d", "4d3927", "624a33", "785c41", "8d7052"], "pitch": ["131316", "1d1d22", "2a2a31", "3a3a43"],
    "char": ["120f0e", "1f1a18", "302824"],
}
# face -> cell of the sheet, its ramps
TILES: dict[str, tuple[int, list[str]]] = {
    "straw": (0, ["straw"]), "bark": (1, ["bark"]), "log_end": (2, ["wood", "bark"]), "charred": (3, ["char", "ember"]),
    "embers": (4, ["char", "ember"]), "ash": (5, ["ash", "char"]), "refuse": (6, ["soil", "linen", "rusted_iron"]),
    "earth_wall": (7, ["soil", "stone"]), "tarred": (8, ["pitch", "iron"]), "nullium_wall": (8, ["nullium"]), "void": (5, ["nullium_inner"]),
}


def faces() -> dict[str, Image.Image]:
    drafts = list(cells(keyed(Path(HERE) / "block_drafts" / "works_pit.png"), 3, 3))
    return {name: sheet(face(drafts[cell], [ramp(OWN.get(r) or PALETTE[r]) for r in ramps], (16, 16), WHOLE))
            for name, (cell, ramps) in TILES.items()}


def log(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float, side: str = "bark", end: str = "log_end") -> Element:
    """A log along its longer level side, its cut ends showing."""
    ends = {"west": end, "east": end} if x1 - x0 > z1 - z0 else {"north": end, "south": end}
    return box(x0, y0, z0, x1, y1, z1, side, **ends)


def embers(*at: float) -> Element:
    """A bed of embers, lit by itself."""
    return {**box(*at, "embers"), "neoforge_data": dict(GLOW)}


def straw() -> list[Element]:
    """Straw packed round the pieces, a few ends sticking out."""
    tufts = [box(x, 5, z, x + 3, 6, z + 1, "straw") for x, z in ((1, 3), (9, 1), (5, 8), (11, 12), (2, 13))]
    return [box(0, 0, 0, 16, 5, 16, "straw"), *tufts]


def sticks(side: str = "bark") -> list[Element]:
    """Kindling laid both ways over the straw."""
    return [*(log(0.5, 6, z, 15.5, 7.5, z + 1.5, side) for z in (1.5, 5.5, 9.5, 13)), *(log(x, 7.5, 0.5, x + 1.5, 9, 15.5, side) for x in (2, 6, 9.5, 13))]


def logs(side: str = "bark", end: str = "log_end") -> list[Element]:
    """Three logs across the kindling."""
    return [log(0, 9, z, 16, 13 + up, z + 4.5, side, end) for z, up in ((0.5, 0), (5.75, 1), (11, 0))]


def pit_kiln() -> Works:
    """A pit kiln as it is packed, burns and cools: straw, kindling, logs; charred over a bed of embers; the pieces in ash."""
    ash = [box(0, 0, 0, 16, 2, 16, "ash"), box(1, 2, 1, 5, 2.75, 4, "ash"), box(10, 2, 11, 15, 2.75, 15, "ash"), log(11, 2, 1.5, 15, 3, 3, "charred", "charred")]
    return Works(variants={
        "pieces": [box(0, 0, 0, 16, 0.5, 16, "earth_wall", up="straw")], "grass": straw(), "sticks": [*straw(), *sticks()],
        "fuelled": [*straw(), *sticks(), *logs()], "burning": [embers(0, 0, 0, 16, 7, 16), *sticks("charred"), *logs("charred", "embers")],
        "fired": ash}, sprite=True, particle="straw")


def charcoal_pit() -> Works:
    """The vent of a charcoal pile: burnt logs stacked crosswise round a glowing hole."""
    return Works(still=[embers(4, 0, 4, 12, 1.5, 12), log(2, 0, 2, 14, 2.5, 4.5, "charred", "embers"), log(2, 0, 11.5, 14, 2.5, 14, "charred", "embers"),
                        log(2.5, 2.5, 2.5, 5, 5, 13.5, "charred", "embers"), log(11, 2.5, 2.5, 13.5, 5, 13.5, "charred", "embers")],
                 sprite=True, particle="charred")


def pit(wall: str, rim: str, bar: str) -> list[Element]:
    """An open pit: four walls, a floor, a rim, and two bars over the mouth to stand on."""
    walls = [box(0, 0, 0, 16, 15, 1.5, wall), box(0, 0, 14.5, 16, 15, 16, wall), box(0, 0, 1.5, 1.5, 15, 14.5, wall), box(14.5, 0, 1.5, 16, 15, 14.5, wall)]
    rims = [box(0, 15, 0, 16, 16, 2, rim), box(0, 15, 14, 16, 16, 16, rim), box(0, 15, 2, 2, 16, 14, rim), box(14, 15, 2, 16, 16, 14, rim)]
    return [*walls, box(1.5, 0, 1.5, 14.5, 2, 14.5, wall), *rims, box(5, 15, 2, 6, 15.75, 14, bar), box(10, 15, 2, 11, 15.75, 14, bar)]


def heap() -> list[Element]:
    """What is buried, full to the bars: a heap with a crate end, a rag and a broken pot on it."""
    return [box(1.5, 2, 1.5, 14.5, 13, 14.5, "refuse", omit="down"), box(3, 13, 3, 9, 14, 8, "refuse", omit="down"), box(8, 13, 9, 13, 14, 13, "refuse", omit="down"),
            box(10.5, 13, 3, 13, 14.5, 5.5, "board"), box(3, 13, 10, 6, 13.5, 13, "linen"), box(6.5, 14, 4, 8.5, 14.75, 6, "ceramic")]


def landfill() -> Works:
    return Works(still=pit("earth_wall", "timber", "post"), parts={"heap": heap()}, unshown=("heap",), particle="earth_wall")


def lined_landfill() -> Works:
    return Works(still=pit("tarred", "plate", "bar"), parts={"heap": heap()}, unshown=("heap",), particle="tarred")


def nullium_bin() -> Works:
    """The bin that unmakes: nothing gathers in it; a dark slab turns where the heap would be."""
    return Works(still=pit("nullium_wall", "nullium_wall", "bar"), parts={"void": [{**box(4, 12, 4, 12, 13, 12, "void"), "neoforge_data": dict(GLOW)}, {**box(6, 11, 6, 10, 14, 10, "void"), "neoforge_data": dict(GLOW)}]}, particle="nullium_wall")


def models() -> dict[str, Works]:
    return {f.__name__: f() for f in (pit_kiln, charcoal_pit, landfill, lined_landfill, nullium_bin)}
