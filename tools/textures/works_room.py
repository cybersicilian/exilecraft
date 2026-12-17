"""The furniture of the workshops (#3558), drawn facing north (see works_models.py): the five grid benches, the racks, the
specimen case, the pickling crock, the rod holder, the scrubber and the storehouse rack.

What is drawn on them keeps its place: a bench's grid lies at 14 and its shelf boards at 4 and 6 (StationKind.BENCH_SHELF),
a weapon rack's four pieces hang in front of z 8 at x 2, 6, 10 and 14 (GearRackRenderer), a case's board is at 1.25
(SpecimenCaseRenderer), a crock's brine at 11 (PicklingCrockRenderer). Faces: block_drafts/works_room.png (ChatGPT).
"""
from __future__ import annotations

import json
import os
from pathlib import Path

from PIL import Image, ImageDraw

from block_fit import WHOLE, face, sheet
from sprite_fit import cells, keyed, ramp
from works_kit import Element, Works, box, corners, mirror

HERE = os.path.dirname(os.path.abspath(__file__))
PALETTE: dict[str, list[str]] = json.load(open(os.path.join(HERE, "palette.json")))["ramps"]
# face -> cell of the sheet, its ramps
TILES: dict[str, tuple[int, list[str]]] = {
    "joiner_top": (0, ["wood"]), "surface_plate": (1, ["steel", "brass"]), "master_top": (2, ["deepslate", "brass"]),
    "study_top": (3, ["night", "silver"]), 
    "copper_panel": (6, ["copper", "verdigris"]), "iron_panel": (7, ["cast_iron"]), "walnut_panel": (8, ["walnut"]),
    "pinboard": (9, ["parchment"]), "brine": (10, ["olive", "cast_iron"]), "stoneware": (11, ["salt_glaze", "cobalt"]),
    "louvre": (12, ["iron"]), "filter": (13, ["linen"]), "racking": (14, ["wood", "rope"]), "felt": (15, ["felt"]),
}
# ramps the palette has no plain name for
OWN: dict[str, list[str]] = {
    "salt_glaze": ["4f463c", "655a4d", "7d7060", "968875", "b0a28c", "c8bca6"],
    "night": ["151b2b", "1d2740", "273555", "334568", "43587e"], "walnut": ["22160f", "332117", "472f20", "5c3e2a", "735038", "8b6548"],
    "felt": ["1d2c22", "263a2d", "314a39", "3e5b47", "4f6f58"], "cobalt": ["1f2f55", "2b4274", "3b5893"],
    "verdigris": ["3f6b5c", "568672"], "silver": ["7d8592", "a3abb6", "c8ced6"], "olive": ["4a4a22", "636330", "7f7d40", "9a9753", "b5b06c"],
}


def colours(name: str) -> list[str]:
    return OWN.get(name) or PALETTE[name]


def faces() -> dict[str, Image.Image]:
    drafts = list(cells(keyed(Path(HERE) / "block_drafts" / "works_room.png"), 4, 4))
    out = {name: sheet(face(drafts[cell], [ramp(colours(r)) for r in ramps], (16, 16), WHOLE)) for name, (cell, ramps) in TILES.items()}
    pane = Image.new("RGBA", (16, 16), (0, 0, 0, 0))  # a pane: clear, with two streaks of light
    for x, y, w in ((3, 5, 1), (4, 4, 1), (5, 3, 1), (4, 5, 1), (11, 12, 1), (12, 11, 1)):
        pane.paste((214, 228, 232, 255), (x, y, x + w, y + 1))
    out["pane"] = pane
    draw = ImageDraw.Draw(out["study_top"])  # the inlaid circle is thinner than the fit keeps
    draw.ellipse((1, 1, 14, 14), outline="#" + OWN["silver"][1])
    draw.point([(5, 1), (6, 1), (1, 5), (1, 6)], "#" + OWN["silver"][2])
    return out


def shelf(board: str, front: str) -> list[Element]:
    """The shelf under a bench's top: the bottom board, the step behind it and its two feet-high lip."""
    return [box(2, 3, 2, 14, 4, 14, board), box(2, 4, 8, 14, 6, 14, board), box(2, 2.25, 2, 14, 3, 2.75, front)]


def hanger(tex: str) -> list[Element]:
    """The board on the east flank its slate hangs on (StationPanel.SLATE draws the slate, 6 texels square)."""
    return [box(15, 3.5, 4.5, 15.9, 10.5, 11.5, tex)]


def workbench() -> Works:
    """A joiner's bench: thick planks, splayed posts, a wooden vise on the front and a mallet hung at the side."""
    legs = corners([box(1, 0, 1, 3.5, 12, 3.5, "post", up="end", down="end")])
    vise = [box(1, 9.5, -2, 6, 13.5, -1, "timber"), box(1, 9.5, -0.5, 6, 12, 0, "timber"), box(3, 11, -3.5, 4, 12, 0, "bar", omit="south"), box(1.5, 11.25, -3.25, 5.5, 11.75, -2.75, "board")]
    mallet = [box(0, 8.5, 6, 1, 10.5, 10, "end"), box(0.25, 4, 7.5, 0.75, 8.5, 8.5, "grip")]
    return Works(
        still=[box(0, 12, 0, 16, 14, 16, "board", up="joiner_top"), *legs, box(1.5, 10.5, 3.5, 2.5, 12, 12.5, "timber"),
               box(13.5, 10.5, 3.5, 14.5, 12, 12.5, "timber"), box(3.5, 10, 13.5, 12.5, 12, 14.5, "timber"), *shelf("board", "timber"), *vise, *mallet, *hanger("post")],
        particle="board")


def engineering_bench() -> Works:
    """An engineer's bench: a steel surface plate on a riveted copper carcase, cast legs, and a pressure gauge."""
    legs = corners([box(0.5, 0, 0.5, 2.5, 12, 2.5, "plate"), box(0, 0, 0, 3, 1, 3, "bar")])
    return Works(
        still=[box(0, 12.5, 0, 16, 14, 16, "plate", up="surface_plate"), box(0.5, 11, 0.5, 15.5, 12.5, 15.5, "copper_panel", sides=("copper_panel", [0, 0, 16, 2])),
               *legs, box(1, 2, 13.5, 15, 11, 14.5, "copper_panel"), box(0.75, 4, 2.5, 1.5, 11, 13.5, "copper_panel"), *shelf("plate", "bar"),
               box(0, 4.5, 5, 0.75, 10.5, 11, "brass", west=("gauge", [0, 0, 6, 6])), box(0, 1, 7.5, 0.75, 4.5, 8.5, "copper"),
               box(2.75, 10.5, -0.75, 7.25, 12, 0, "bar"), box(3.25, 10, -1.25, 4, 11.25, -0.25, "brass"), box(6, 10, -1.25, 6.75, 11.25, -0.25, "brass"), *hanger("bar")],
        particle="copper_panel")


def grand_assembly_table() -> Works:
    """The master's table: a brass-inlaid slab on a cast iron frame, drawers under it, a lamp bracket at each back corner."""
    legs = corners([box(0.25, 0, 0.25, 3, 11, 3, "iron_panel"), box(0, 0, 0, 3.5, 1.5, 3.5, "brass")])
    drawers = [box(3, 8.5, 0.25, 13, 11, 0.75, "timber", north=("drawer", [0, 1, 10, 3.5]))]
    stays = [box(0.5, 1.5, 3, 1.25, 11, 13, "iron_panel"), box(3, 1.5, 14, 13, 11, 14.75, "iron_panel")]
    return Works(
        still=[box(0, 12, 0, 16, 14, 16, "plate", up="master_top", sides=("master_top", [0, 0, 16, 2])), box(0.5, 11, 0.5, 15.5, 12, 15.5, "brass"),
               *legs, *drawers, *stays, *shelf("iron_panel", "brass"), *hanger("bar")],
        particle="iron_panel")


def arcana_bench() -> Works:
    """The study's table: silver-inlaid night wood on carved walnut legs, a shelf of books and a stub of candle by it."""
    legs = corners([box(1, 0, 1, 3, 2, 3, "walnut_panel"), box(1.25, 2, 1.25, 2.75, 10, 2.75, "walnut_panel"), box(0.75, 10, 0.75, 3.25, 12, 3.25, "walnut_panel")])
    candle = [box(16, 9, 2, 17.5, 9.5, 3.5, "brass"), box(15, 9.1, 2.5, 16, 9.4, 3, "brass"), box(16.25, 9.5, 2.25, 17.25, 12, 3.25, "parchment"),
              box(16.6, 12, 2.6, 16.9, 12.75, 2.9, "kerf")]
    return Works(
        still=[box(0, 12.5, 0, 16, 14, 16, "walnut_panel", up="study_top", sides=("walnut_panel", [0, 0, 16, 1.5])), box(0.5, 12, 0.5, 15.5, 12.5, 15.5, "brass"),
               *legs, box(3.25, 9.5, 1.25, 12.75, 12, 1.75, "walnut_panel"),
               box(3, 2, 13.5, 13, 12, 14.25, "walnut_panel"), *shelf("walnut_panel", "brass"), *hanger("walnut_panel"), *candle],
        particle="walnut_panel")


def sewing_table() -> Works:
    """The tailor's table in its own cloth-covered top: three spools on pegs, a pincushion, and a measure over the edge."""
    legs = corners([box(1, 0, 1, 3, 12, 3, "sewing_leg")])
    spools = [el for z, thread in ((3, "crimson"), (6.5, "felt"), (10, "linen")) for el in (
        box(-1.5, 9, z, 0, 9.5, z + 2, "board"), box(-1.25, 9.5, z + 0.25, -0.25, 11.5, z + 1.75, thread), box(-1.5, 11.5, z, 0, 12, z + 2, "board"))]
    return Works(
        still=[box(0, 12, 0, 16, 14, 16, "sewing_side", up="sewing_top", sides=("sewing_side", [0, 2, 16, 4])), *legs, *shelf("sewing_side", "sewing_leg"),
               *spools, box(-1.5, 8.5, 2, 1, 9, 13, "post"), box(6, 10, 0.5, 13, 12, 1, "post", north=("drawer", [1.5, 1.5, 8.5, 3.5])),
               box(4, 9, -0.2, 5, 14.1, 0, "parchment"), box(4, 14, 0, 5, 14.1, 3, "parchment"), *hanger("sewing_leg")],
        given={f"sewing_{k}": f"exile_core:block/sewing_table_{k}" for k in ("top", "side", "leg")}, particle="sewing_top")


def weapon_rack() -> Works:
    """A planked board between two posts; felted pegs either side of each place keep the steel off the wood."""
    post = [box(0, 0, 8, 1.5, 16, 12, "post", up="end"), box(0, 0, 4, 1.5, 1.25, 13, "timber"), box(0, 14.5, 7.75, 1.75, 15.25, 12.25, "bar")]
    pegs = [box(x - 0.5, y, 6, x + 0.5, y + 1, 9, "felt", north="end") for x in (4, 8, 12) for y in (4.5, 11.5)]
    return Works(still=[*post, *mirror(post), box(1.5, 2.5, 10, 14.5, 14, 11, "board"), box(1.5, 14, 9, 14.5, 15.5, 11.5, "timber"),
                        box(1.5, 1.5, 8, 14.5, 2.5, 11.5, "timber", up="felt"), *pegs,
                        box(1.5, 5, 9, 14.5, 6, 10, "felt"), box(1.5, 11, 9, 14.5, 12, 10, "felt")], particle="board")


def armour_rack() -> Works:
    """An armourer's form: a turned post on a cross foot, a stuffed linen body and shoulders, a knob for the helm."""
    strap = [box(5, 7, 6.9, 11, 7.75, 9.6, "grip"), box(4.4, 11.75, 6.9, 11.6, 12.25, 9.6, "grip")]
    return Works(still=[box(2, 0, 7, 14, 1.25, 9, "timber"), box(7, 0, 2, 9, 1.25, 14, "timber"), box(6.5, 1.25, 6.5, 9.5, 2.5, 9.5, "bar"),
                        box(7.25, 2.5, 7.25, 8.75, 16, 8.75, "post"), box(5.25, 6.5, 7, 10.75, 9.5, 9.5, "linen"), box(4.5, 9.5, 7, 11.5, 12.5, 9.5, "linen"),
                        box(2.5, 11.5, 7.25, 13.5, 13, 9.25, "linen"), *strap, box(6.5, 14, 7, 9.5, 16, 9.5, "end"), box(5, 4, 7.4, 11, 4.75, 8.6, "post")],
                 particle="timber")


def specimen_case() -> Works:
    """A shallow case in any wood (each wood's model is this one with its own frame) with brass corners and a hook, the insects pinned on paper under glass."""
    return Works(still=[box(1, 0, 1, 15, 1, 15, "frame"), box(1, 1, 1, 15, 4, 2, "frame", sides=("frame", [0, 0, 16, 3])),
                        box(1, 1, 14, 15, 4, 15, "frame", sides=("frame", [0, 0, 16, 3])), box(1, 1, 2, 2, 4, 14, "frame", sides=("frame", [0, 0, 16, 3])),
                        box(14, 1, 2, 15, 4, 14, "frame", sides=("frame", [0, 0, 16, 3])), box(2, 1, 2, 14, 1.25, 14, "pinboard"),
                        *corners([box(0.75, 3, 0.75, 2.25, 4.1, 2.25, "brass")]), box(7, 1.5, 0.6, 9, 3, 1, "brass"),
                        box(2, 3.5, 2, 14, 3.6, 14, "pane", omit="north south east west down")],
                 particle="frame", layer="minecraft:cutout", given={"frame": "minecraft:block/oak_planks"})


def pickling_crock() -> Works:
    """A salt-glazed crock with a blue band and two lugs, the brine at its mouth. The lid, a board
    under a stone, comes down on it when it is sealed (PicklingCrockRenderer)."""
    lug = [box(1.75, 6.5, 6.5, 3, 8.5, 9.5, "stoneware")]
    mouth = [box(5, 10, 5, 11, 12, 6, "stoneware", sides=("stoneware", [5, 8, 11, 10])), box(5, 10, 10, 11, 12, 11, "stoneware", sides=("stoneware", [5, 8, 11, 10])), box(5, 10, 6, 6, 12, 10, "stoneware", sides=("stoneware", [5, 8, 11, 10])), box(10, 10, 6, 11, 12, 10, "stoneware", sides=("stoneware", [5, 8, 11, 10]))]
    crock = [box(4, 0, 4, 12, 1, 12, "stoneware"), box(3, 1, 3, 13, 9, 13, "stoneware", sides=("stoneware", [3, 1, 13, 9])),
                        box(4, 9, 4, 12, 10, 12, "stoneware"), *lug, *mirror(lug), *mouth]
    open_crock = [*crock, box(6, 10, 6, 10, 11, 10, "brine")]
    lid = [box(4.25, 12, 4.25, 11.75, 12.75, 11.75, "linen"), box(4.5, 12.75, 4.5, 11.5, 13.5, 11.5, "board"),
           box(6, 13.5, 6, 10, 15, 10, "stone"), box(4, 11, 4, 12, 11.5, 12, "grip", omit="up down")]
    return Works(variants={"open": open_crock, "sealed": open_crock}, parts={"lid": lid}, sprite=True, particle="stoneware")


def rod_holder() -> Works:
    """A forked stick lashed to a peg. The rod set in it has a cork butt, a reel and a brass bell at its tip; it nods, and
    the bell with it, while a catch waits (RodHolderBlockEntity)."""
    up = ("x", 22.5, (8.0, 11.0, 8.0))
    return Works(still=[box(7, 0, 7, 9, 10, 9, "post"), box(6, 9, 7.25, 7, 12.5, 8.75, "post", ("z", 22.5, (7, 9, 8))), box(9, 9, 7.25, 10, 12.5, 8.75, "post", ("z", -22.5, (9, 9, 8))),
                        box(6.75, 8, 6.75, 9.25, 9.25, 9.25, "linen"), box(6.5, 0, 6.5, 9.5, 1, 9.5, "split")],
                 parts={"rod": [box(7.4, 10.4, 5, 8.6, 11.6, 14, "grip", up), box(7.6, 10.6, -4, 8.4, 11.4, 5, "timber", up), box(7.75, 10.75, -12, 8.25, 11.25, -4, "bar", up),
                                box(7.25, 9, 8.5, 8.75, 10.4, 10.5, "brass", up), box(7.6, 9.4, -11.75, 8.4, 10.6, -11, "brass", up),
                                box(7.95, 4, -10.5, 8.05, 18.5, -10.4, "linen"), box(7.95, -11, -10.5, 8.05, 4, -10.4, "linen")]},
                 variants={"set": [box(6.75, 10, 7, 9.25, 10.6, 9, "linen")]}, unshown=("rod",), particle="post")


def scrubber() -> Works:
    """An air scrubber: louvred iron sides, limed filter cloth behind them, a fan turning under its grille, and a sight
    tube that fills with the acid it catches."""
    frame = corners([box(0, 0, 0, 2, 16, 2, "plate")])
    sides = [box(*at, "louvre", sides=("louvre", [2, 3, 14, 9])) for at in (
        (2, 6, 0.75, 14, 12, 1.5), (2, 6, 14.5, 14, 12, 15.25), (0.75, 6, 2, 1.5, 12, 14), (14.5, 6, 2, 15.25, 12, 14))]
    ring = [box(2, 12, 0.5, 14, 16, 2, "copper_panel"), box(2, 12, 14, 14, 16, 15.5, "copper_panel"), box(0.5, 12, 2, 2, 16, 14, "copper_panel"), box(14, 12, 2, 15.5, 16, 14, "copper_panel")]
    grille = [box(2, 15.25, 5, 14, 15.75, 5.5, "bar"), box(2, 15.25, 10.5, 14, 15.75, 11, "bar"), box(5, 15.25, 2, 5.5, 15.75, 14, "bar"), box(10.5, 15.25, 2, 11, 15.75, 14, "bar")]
    tube = [box(3, 3.5, 0, 5, 4.25, 0.75, "brass"), box(3, 10.75, 0, 5, 11.5, 0.75, "brass"), box(3.1, 4.25, 0, 3.3, 10.75, 0.7, "brass"), box(4.7, 4.25, 0, 4.9, 10.75, 0.7, "brass")]
    return Works(still=[*frame, box(0.5, 0, 0.5, 15.5, 3, 15.5, "plate"), box(2, 3, 2, 14, 12, 14, "filter", sides=("filter", [2, 5, 14, 14]), up="kerf"), *sides, *ring, *grille, *tube],
                 parts={"fan": [box(7, 12.25, 7, 9, 14.75, 9, "brass"), box(2.75, 13.25, 7, 7, 13.75, 9, "plate"), box(9, 13.25, 7, 13.25, 13.75, 9, "plate"),
                                box(7, 13.25, 2.75, 9, 13.75, 7, "plate"), box(7, 13.25, 9, 9, 13.75, 13.25, "plate")],
                        "acid": [box(3.3, 4.25, 0.1, 4.7, 10.75, 0.6, "brine")]},
                 unshown=("acid",), particle="plate")


def storehouse_rack() -> Works:
    return Works(still=[box(0, 0, 0, 16, 16, 16, "racking", up="board", down="board")], particle="racking")


def models() -> dict[str, Works]:
    return {f.__name__: f() for f in (workbench, engineering_bench, grand_assembly_table, arcana_bench, sewing_table, weapon_rack, armour_rack,
                                      specimen_case, pickling_crock, rod_holder, scrubber, storehouse_rack)}
