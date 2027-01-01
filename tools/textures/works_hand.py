"""The hand stations (#1838, #2339), drawn facing north (see works_models.py): quern, crank sawmill, crank stone saw, crank
stamp mill, drawing bench, bench vise, rocker box, sawhorse, spalling stone and spinning wheel.

On a crank station everything that moves is geared to the crank: a pitman drives the saw's sash, cams lift the stamps, the
upper stone and the rolls turn with it. What lies in the feed and the tray is the real thing, drawn by the renderer
(Exile Core's work/CrankedBlockEntity); what moves each part is in part/client/HandWorks. Faces: block_drafts/works_hand.png.
"""
from __future__ import annotations

import json
import os
from pathlib import Path

from PIL import Image

from block_fit import WHOLE, face, sheet
from sprite_fit import cells, keyed, ramp
from works_kit import Element, Works, box, corners, mirror

HERE = os.path.dirname(os.path.abspath(__file__))
PALETTE: dict[str, list[str]] = json.load(open(os.path.join(HERE, "palette.json")))["ramps"]
# face -> cell of the sheet, its ramps
TILES: dict[str, tuple[int, list[str]]] = {
    "millstone": (0, ["stone"]), "millstone_side": (1, ["stone", "cast_iron"]), "saw_steel": (2, ["steel", "ember"]),
    "stamp_shoe": (3, ["cast_iron"]), "roll": (4, ["steel"]), "draw_plate": (5, ["cast_iron"]), "serrated": (6, ["iron"]),
    "mortar": (7, ["steel"]), "bruised": (8, ["ash"]), "split": (9, ["ash"]), "mesh": (10, ["iron", "wood"]),
    "riffles": (11, ["wood", "gold", "deepslate"]), "sawdust": (12, ["wood"]), "meal": (13, ["bone"]),
    "slurry": (14, ["ash"]), "grip": (15, ["wood", "cast_iron"]),
}
PALE = {"sawdust": slice(3, None), "mortar": slice(1, 6), "bruised": slice(0, 5), "split": slice(0, 5)}


def faces() -> dict[str, Image.Image]:
    drafts = list(cells(keyed(Path(HERE) / "block_drafts" / "works_hand.png"), 4, 4))
    out = {name: sheet(face(drafts[cell], [ramp(PALETTE[r][PALE.get(name, slice(None))]) for r in ramps], (16, 16), WHOLE))
           for name, (cell, ramps) in TILES.items()}
    # the trough's water: the pack's still water blue, a lighter streak where it catches the sky
    water = Image.new("RGB", (16, 16), "#31598c")
    for x, y, w in ((1, 2, 5), (9, 4, 4), (4, 8, 6), (12, 10, 3), (0, 13, 4), (8, 14, 5)):
        for i in range(w):
            water.putpixel((x + i, y), (86, 132, 184))
            water.putpixel((x + i, (y + 1) % 16), (62, 105, 158))
    out["water"] = water
    dark = Image.new("RGB", (16, 16), "#2e2016")   # inside a cut
    for i in range(0, 16, 3):
        for j in range(16):
            dark.putpixel((j, i), (69, 48, 31))
    out["kerf"] = dark
    return out


def drum(cx: float, cz: float, r: float, y0: float, y1: float, side: str, top: str) -> list[Element]:
    """A round stone: an octagon of four crossed slabs, each a hair lower than the last so their tops never fight."""
    half = r * 0.4142
    out: list[Element] = []
    for i, (wide, deep, turn) in enumerate(((r, half, 0), (half, r, 0), (r, half, 45), (half, r, 45))):
        e = i * 0.02
        out.append(box(cx - wide, y0 + e, cz - deep, cx + wide, y1 - e, cz + deep, side, ("y", turn, (cx, y0, cz)) if turn else None,
                       up=(top, [8 - wide, 8 - deep, 8 + wide, 8 + deep]), down=top))
    return out


def crank(y: float, z: float, r: float) -> list[Element]:
    """A crank on the east side, hanging at rest: hub, arm, a counterweight, and a worn grip a hand closes on."""
    return [box(14.75, y - 1, z - 1, 16, y + 1, z + 1, "plate"), box(15, y - r, z - 0.5, 15.75, y + 2, z + 0.5, "bar"),
            box(14.9, y + 2, z - 1.25, 15.9, y + 3.5, z + 1.25, "plate"),
            box(15.5, y - r - 0.75, z - 0.75, 18.5, y - r + 0.75, z + 0.75, "grip")]


def tray(y: float) -> list[Element]:
    """An open tray at the front: its floor's top at y."""
    return [box(2, y - 1, 0, 14, y, 3, "board"), box(2, y, 0, 14, y + 2, 0.75, "timber"),
            box(2, y, 0.75, 2.75, y + 2, 3, "timber"), box(13.25, y, 0.75, 14, y + 2, 3, "timber")]


def quern() -> Works:
    legs = [box(2, 0, 4, 4, 5, 6, "post"), box(2, 0, 12, 4, 5, 14, "post")]
    return Works(
        still=[*legs, *mirror(legs), box(2, 5, 3.5, 14, 6.5, 14.5, "timber"), box(3, 2, 12.5, 13, 3, 13.5, "post"),
               *drum(8, 9, 5, 6.5, 9, "millstone_side", "millstone"),
               box(7, 5.5, 1.25, 9, 6, 4, "board"), box(6.5, 5.5, 1.25, 7, 7, 4, "post"), box(9, 5.5, 1.25, 9.5, 7, 4, "post"), *tray(1)],
        parts={"runner": [*drum(8, 9, 4.75, 9.1, 12, "millstone_side", "millstone"), box(6.5, 12, 7.5, 9.5, 12.25, 10.5, "kerf"),
                          box(11, 12, 8.25, 12.5, 16, 9.75, "grip")],
               "meal": [box(3, 1, 0.75, 13, 1.25, 3, "meal")],
               "ring": [box(2.75, 6.5, 8, 3.25, 7, 10, "meal"), box(12.75, 6.5, 8, 13.25, 7, 10, "meal"), box(7, 6.5, 3.75, 9, 7, 4.25, "meal")]},
        unshown=("meal", "ring"), particle="millstone_side")


def saw(bed: str) -> tuple[list[Element], dict[str, list[Element]]]:
    """A frame saw: sills, a carriage, guide posts, and a sash with the blade strung in it."""
    half = [box(1, 0, 0, 3, 3, 16, "post", north="end", south="end"), box(1, 3, 8.5, 3, 16, 10.5, "post", up="end"),
            box(0.9, 13, 8.4, 3.1, 14, 10.6, "bar")]
    still = [*half, *mirror(half), box(3, 1, 3, 13, 3, 4, "post"), box(3, 1, 14, 13, 3, 15, "post"), box(3, 3, 3, 13, 4, 16, bed),
             box(3, 14.5, 8.75, 7.4, 16, 10.25, "timber"), box(8.6, 14.5, 8.75, 13, 16, 10.25, "timber"), box(13, 9, 8.5, 15, 11, 10.5, "plate"), *tray(3)]
    blade = [box(7.9, 12, 3.75, 8.1, 14, 15.25, "saw_steel", west=("saw_steel", [0, 12, 11.5, 14]), east=("saw_steel", [0, 12, 11.5, 14])),
             box(7.9, 11, 3.75, 8.1, 12, 15.25, "saw_steel", west=("saw_steel", [2, 14, 13.5, 15]), east=("saw_steel", [2, 14, 13.5, 15])),
             box(7.5, 11, 2.75, 8.5, 17, 3.75, "post"), box(7.5, 11, 15.25, 8.5, 17, 16.25, "post"),
             box(7.5, 16, 3.75, 8.5, 17, 15.25, "timber"), box(7.4, 11.25, 2.65, 8.6, 12.75, 3.85, "bar"), box(7.4, 11.25, 15.15, 8.6, 12.75, 16.35, "bar")]
    kerf = [box(7.75, 4, 5.4, 8.25, 12.1, 13.6, "kerf")]
    return still, {"crank": crank(10, 9.5, 5), "blade": blade, "kerf": kerf}


def crank_sawmill() -> Works:
    still, parts = saw("board")
    parts["dust"] = [box(4, 0, 5, 12, 1, 13, "sawdust"), box(5.5, 1, 6.5, 10.5, 1.75, 11.5, "sawdust")]
    return Works(still=still, parts=parts, unshown=("kerf", "dust"), particle="timber")


def crank_stone_saw() -> Works:
    still, parts = saw("slurry")
    parts |= {"water": [box(3.5, 7, 13.75, 7, 7.5, 15.25, "water")], "grit": [box(9.5, 7, 13.75, 12.5, 7.5, 15.25, "sawdust")],
              "fence": [box(3, 4, 4.5, 3.75, 8, 13.5, "plate"), box(1.5, 5, 4.75, 3, 6, 5.75, "brass")]}

    def bin_at(x0: float, x1: float) -> list[Element]:
        return [box(x0, 4, 13.5, x1, 5.5, 15.5, "timber"), box(x0, 5.5, 13.5, x1, 8, 13.75, "timber"), box(x0, 5.5, 15.25, x1, 8, 15.5, "timber"),
                box(x0, 5.5, 13.75, x0 + 0.5, 8, 15.25, "timber"), box(x1 - 0.5, 5.5, 13.75, x1, 8, 15.25, "timber")]
    return Works(still=[*still, *bin_at(3, 7.5), *bin_at(9, 13)], parts=parts, unshown=("kerf",), particle="slurry")


def crank_stamp_mill() -> Works:
    post = [box(1, 4, 6, 3, 16, 12, "post", up="end"), box(0.9, 10.5, 9, 3.1, 13.5, 12.1, "plate")]
    walls = [box(1, 0, 3, 15, 4, 14, "mortar"), box(1, 4, 12, 15, 6.5, 14, "timber"), box(1, 4, 3, 15, 5, 4, "timber"),
             box(1, 4, 4, 2, 6.5, 6, "timber"), box(14, 4, 4, 15, 6.5, 6, "timber")]
    stamps = {f"stamp_{i}": [box(4 + 3 * i, 4.5, 7, 6 + 3 * i, 8, 9, "stamp_shoe", north=("stamp_shoe", [4 * i, 4, 4 * i + 2, 7.5])),
                             box(4.5 + 3 * i, 8, 7.5, 5.5 + 3 * i, 15.5, 8.5, "post"), box(4.25 + 3 * i, 12.5, 8.5, 5.75 + 3 * i, 13.25, 9.5, "bar")]
              for i in range(3)}
    cams = {f"cam_{i}": [box(4.5 + 3 * i, 9.75, 10, 5.5 + 3 * i, 12, 11, "plate")] for i in range(3)}
    return Works(still=[*walls, *post, *mirror(post), box(3, 14, 6.25, 13, 15, 7.25, "timber"), box(3, 14, 8.75, 13, 15, 9.75, "timber"), *tray(1)],
                 parts={"crank": crank(12, 10.5, 4), "shaft": [box(3, 11.25, 9.75, 14.75, 12.75, 11.25, "post")], **stamps, **cams},
                 particle="mortar")


def roller(y: float) -> list[Element]:
    """A roll between the stands, round enough to see it turn: two crossed squares and a keyway."""
    return [box(5, y - 1, 7, 11, y + 1, 9, "roll"), box(5, y - 0.99, 7.01, 11, y + 0.99, 8.99, "roll", ("x", 45, (8, y, 8))),
            box(4.9, y + 0.5, 7.75, 5, y + 1, 8.25, "kerf")]


def drawing_bench() -> Works:
    leg = [box(1, 0, 3, 3, 7, 5, "post"), box(1, 0, 14, 3, 7, 16, "post"), box(1.5, 2, 5, 2.5, 3.5, 14, "post")]
    stand = [box(3, 9, 6, 5, 14.5, 10, "plate"), box(3.25, 14.5, 7.25, 4.75, 15.5, 8.75, "bar")]
    return Works(
        still=[*leg, *mirror(leg), box(1, 7, 3, 15, 9, 16, "board"), *stand, *mirror(stand), box(5, 13.75, 7, 11, 14.5, 9, "bar"),
               box(6, 9, 11, 10, 10.9, 14, "timber"), box(6, 9, 3, 10, 10.9, 5, "draw_plate", north=("draw_plate", [6, 6, 10, 7.9])), *tray(3)],
        parts={"crank": crank(10.5, 8, 5), "axle": [box(13, 10, 7.5, 14.75, 11, 8.5, "bar")],
               "roll_low": roller(10.5), "roll_high": roller(12.75)},
        particle="board")


def bench_vise() -> Works:
    return Works(
        still=[box(2, 0, 3, 14, 3, 14, "split", up="bruised"), box(5, 3, 7, 11, 11, 12, "plate"), box(4.5, 3, 6.5, 11.5, 4, 12.5, "bar"),
               box(3, 11, 9, 13, 15, 12, "plate", north=("serrated", [3, 1, 13, 5])), box(6.5, 11, 5, 9.5, 12, 9, "plate"),
               box(13, 3, 4, 14.5, 14, 13, "draw_plate", east=("draw_plate", [3, 2, 12, 13]))],
        parts={"jaw": [box(3, 11.5, 5.5, 13, 15, 8.5, "plate", south=("serrated", [3, 1, 13, 4.5])), box(7.25, 12.25, 2, 8.75, 13.75, 5.5, "roll")],
               "handle": [box(3.5, 12.6, 1.5, 12.5, 13.4, 2.3, "bar"), box(3, 12.4, 1.3, 3.75, 13.6, 2.5, "plate"), box(12.25, 12.4, 1.3, 13, 13.6, 2.5, "plate")],
               "tongs": [box(14.5, 8, 8, 18, 8.75, 8.5, "bar"), box(14.5, 8, 8.75, 18, 8.75, 9.25, "bar"), box(17, 7.75, 7.9, 20, 9, 9.35, "grip")]},
        unshown=("tongs",), particle="plate")


def rocker_box() -> Works:
    side = [box(3, 3, 1, 4, 8, 15, "timber"), box(2, 8, 1, 3, 12.5, 7, "timber"), box(3, 8, 1, 4, 9, 7, "post")]
    rocker = [box(3, 1, z, 13, 3, z + 1.5, "post") for z in (2.5, 12)] + [box(5, 0.4, z, 11, 1, z + 1.5, "post") for z in (2.5, 12)]
    return Works(
        still=[box(2, 0, 2.25, 14, 0.4, 4.25, "board"), box(2, 0, 11.75, 14, 0.4, 13.75, "board")],
        parts={"cradle": [*side, *mirror(side), *rocker, box(4, 3, 1, 12, 4, 15, "riffles"), box(4, 3, 15, 12, 5, 15.75, "board"),
                          box(4, 4, 8, 12, 5, 9, "post"), box(4, 4, 12, 12, 5, 13, "post"), box(4, 4, 1, 12, 8, 2, "timber"),
                          box(3, 8, 1, 13, 12.5, 2, "timber"), box(3, 8, 6, 13, 12.5, 7, "timber"), box(3, 9, 2, 13, 9.5, 6, "mesh"),
                          box(7.25, 8, 14, 8.75, 15, 15, "grip"), box(6, 5, 14.1, 10, 8, 14.9, "post")],
               "water": [box(4, 4, 7, 12, 4.75, 15, "water")]},
        unshown=("water",), particle="timber")


def sawhorse() -> Works:
    leg = [box(2, 0, 2.5, 4, 13.5, 4.5, "post", ("x", 22.5, (3, 13, 6.5))), box(2, 0, 11.5, 4, 13.5, 13.5, "post", ("x", -22.5, (3, 13, 9.5))),
           box(2.25, 5, 4, 3.75, 6.5, 12, "post"), box(1.9, 12, 5.9, 4.1, 13, 10.1, "bar")]
    stop = [box(2.25, 16, 6, 3.75, 18, 7, "post"), box(2.25, 16, 9, 3.75, 18, 10, "post")]
    return Works(still=[*leg, *mirror(leg), *stop, *mirror(stop), box(0, 13, 6, 16, 16, 10, "board", west="end", east="end"), box(4, 5, 7.25, 12, 6.5, 8.75, "post")],
                 parts={"kerf": [box(3.9, 16, 7.75, 12.1, 24.1, 8.25, "kerf")],
                        "dust": [box(5, 0, 5, 11, 0.75, 11, "sawdust"), box(6, 0.75, 6, 10, 1.5, 10, "sawdust")]},
                 unshown=("kerf", "dust"), particle="timber")


def arrastra_sweep():
    # Split the timber at the edge of the centre block to keep the face grain at native scale.
    sweep = [box(6, 10, 6, 10, 16, 10, "post", up="end"),
             box(5.5, 10.5, 5.5, 10.5, 11.5, 10.5, "bar"),
             box(6.5, 12, 0, 9.5, 15, 6, "timber", omit="north"),
             box(6.5, 12, -13, 9.5, 15, 0, "timber", north="end", omit="south"),
             box(2, 12.75, -13.5, 14, 14.25, -12, "board", west="end", east="end"),
             box(6.5, 12, 10, 9.5, 15, 14, "timber", south="end"),
             box(5.5, 11.75, -12, 10.5, 15.25, -11, "linen"),
             box(3, .125, -12, 13, 1, -4, "bruised"),
             box(2, 1, -13, 14, 4, -3, "split", up="bruised"),
             box(3, 4, -12, 13, 5, -4, "split", up="bruised")]
    for z in (-10, -7):
        sweep.extend([box(5.75, 11.5, z, 10.25, 15.5, z+1, "linen"),
                      box(5.75, 5, z, 6.75, 11.5, z+1, "linen"),
                      box(9.25, 5, z, 10.25, 11.5, z+1, "linen"),
                      box(4, 5, z-.25, 12, 6, z+1.25, "bar")])
    return sweep


def spalling_stone() -> Works:
    return Works(still=[box(2, 0, 3, 14, 3, 13, "mortar"), box(1, 3, 2, 15, 9, 14, "split"), box(2, 9, 3, 14, 10, 13, "split", up="bruised"),
                        box(0.5, 0, 9, 2, 1.25, 11, "split"), box(13, 0, 1.5, 14.5, 1, 3, "split")],
                 parts={"chips": [box(1.25, 9, 2.25, 2, 9.75, 3.5, "bruised"), box(12, 10, 4, 13.5, 10.5, 5, "bruised"),
                                  box(3, 10, 11, 4, 10.75, 12.25, "split"), box(13, 10, 10, 13.75, 10.5, 11, "split")],
                        "sweep": arrastra_sweep()},
                 unshown=("chips", "sweep"), particle="split")


def spinning_wheel() -> Works:
    at = (8.0, 10.0, 8.0)
    rim = [box(7.5, 14, 6, 8.5, 15, 10, "timber"), box(7.5, 5, 6, 8.5, 6, 10, "timber"), box(7.5, 8, 3, 8.5, 12, 4, "timber"), box(7.5, 8, 12, 8.5, 12, 13, "timber")]
    turned = [{**el, "rotation": {"axis": "x", "angle": 45, "origin": list(at)}} for el in rim]
    spokes = [box(7.75, 6, 7.75, 8.25, 14, 8.25, "post"), box(7.75, 9.75, 4, 8.25, 10.25, 12, "post")]
    cross = [{**el, "rotation": {"axis": "x", "angle": 45, "origin": list(at)}} for el in spokes]
    legs = corners([box(3, 0, 5, 4, 2, 6, "post")])
    return Works(
        still=[box(2, 2, 4, 14, 4, 12, "timber"), *legs, box(6.5, 4, 7.5, 7.25, 10.5, 8.5, "post"), box(8.75, 4, 7.5, 9.5, 10.5, 8.5, "post"),
               box(11, 4, 9, 12, 13, 10, "post"), box(10.5, 9.5, 8.5, 12.5, 10, 10.5, "post"), box(3, 4, 7, 4, 9, 9, "post")],
        parts={"wheel": [*rim, *turned, *spokes, *cross, box(6.75, 9.5, 7.5, 9.25, 10.5, 8.5, "bar")],
               "bobbin": [box(2.5, 9, 7.5, 5, 10, 8.5, "bar")],
               "yarn": [box(2.9, 8.375, 6.875, 4.6, 10.625, 9.125, "linen")],  # full; the wool on the distaff is the real thing
               "treadle": [box(5, 0.75, 1.5, 11, 1.25, 5, "board"), box(7.6, 1, 4, 8.4, 5, 4.5, "bar")]},
        particle="timber")


def models() -> dict[str, Works]:
    return {f.__name__: f() for f in (quern, crank_sawmill, crank_stone_saw, crank_stamp_mill, drawing_bench, bench_vise,
                                      rocker_box, sawhorse, spalling_stone, spinning_wheel)}
