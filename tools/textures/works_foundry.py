"""The Sunken Foundry's working pieces (#1838 kit; DESIGN-CALLS § The Foundry, vibrant at every level), drawn facing
north (front at z = 0): a bell mould on the pouring floor, a casting ladle hung on a chain, a bronze spout in a wall, and
a bell jack, the order's clock figure that strikes the hours. The ladle and the jack are the Foundry's automata: their
bowl, stream, arm and bell are moving parts (Exile Frontier's FoundryWorksClient drives them).

The faces are drawn here from palette.json ramps, not fitted: bell-bronze, the mould's fired loam and molten metal (the
ember ramp, so the glow means heat). Molten boxes carry NeoForge's full-bright element data, as the kiln hatch's glow
does. Cast iron reuses the kit's own `plate` and `bar` faces. When the Keeper falls the mould and the ladle go cold
(#1893): their `cold` state draws the metal as set bell-bronze, unlit (COLD).
"""
from __future__ import annotations

import json
import os

import numpy as np
from PIL import Image

from pixel_style import N, Canvas, clumps, streaks
from works_kit import Element, Works, box

HERE = os.path.dirname(os.path.abspath(__file__))
PALETTE: dict[str, list[str]] = json.load(open(os.path.join(HERE, "palette.json")))["ramps"]
GLOW = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}
COLD = {"molten": "bronze"}  # gone cold, molten bell-metal sets as bell-bronze


def molten(*at: float) -> Element:
    """A box of molten bell-metal, lit by itself."""
    el = box(*at, "molten")
    el["neoforge_data"] = dict(GLOW)
    return el


def ring(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float, t: float, tex: str) -> list[Element]:
    """Four walls of a square ring, `t` thick, open top and bottom."""
    return [box(x0, y0, z0, x1, y1, z0 + t, tex), box(x0, y0, z1 - t, x1, y1, z1, tex),
            box(x0, y0, z0 + t, x0 + t, y1, z1 - t, tex), box(x1 - t, y0, z0 + t, x1, y1, z1 - t, tex)]


def bell_mould() -> Works:
    """A loam cope over a bell's core, bound in iron, its pouring cup brimming: freshly cast and still hot."""
    return Works(still=[
        box(1, 0, 1, 15, 1, 15, "plate"),  # the iron base ring the cope stands on
        # a bell's outline: the flared lip, the waist, the shoulder and the crown
        box(2, 1, 2, 14, 3, 14, "loam"), box(2.5, 3, 2.5, 13.5, 6, 13.5, "loam"), box(3.5, 6, 3.5, 12.5, 10, 12.5, "loam"),
        box(4, 10, 4, 12, 12.5, 12, "loam"), box(5, 12.5, 5, 11, 13.5, 11, "loam"),
        box(1.75, 1.5, 1.75, 14.25, 2.5, 14.25, "bar"), box(3.25, 7.5, 3.25, 12.75, 8.5, 12.75, "bar"),  # binding bands
        box(6, 13.5, 6, 10, 14, 10, "loam"), *ring(6, 14, 6, 10, 15.5, 10, 1, "loam"),  # the pouring cup
        molten(7, 14, 7, 9, 15, 9),
        box(11, 12, 7.5, 12, 14.5, 8.5, "loam"),  # the riser, where air left as the metal went in
    ], particle="loam", cold=COLD)


def casting_ladle() -> Works:
    """An iron ladle on a bail, full of molten bell-metal, its lip to the front and its shank to the back. The bail hangs
    still; the bowl tips forward on the bail's pins (y 7.5) to pour, and the stream runs from its tipped lip (8, 4, 3.5)
    down into the pit below, stretched there by its mover."""
    return Works(still=[
        box(2, 6, 7, 3, 14, 9, "bar"), box(13, 6, 7, 14, 14, 9, "bar"), box(2, 14, 7, 14, 15, 9, "bar"),  # the bail
        box(7.5, 15, 7.5, 8.5, 16, 8.5, "bar"),  # the eye the chain takes
    ], parts={
        "bowl": [box(4, 2, 4, 12, 3, 12, "plate"), *ring(3, 3, 3, 13, 9, 13, 1, "plate"),
                 box(6, 7, 1.5, 10, 8.5, 3, "plate"),  # the pouring lip
                 box(7, 6, 13, 9, 7, 16, "bar")],  # the shank, for the men who tipped it
        "metal": [box(4, 3, 4, 12, 8, 12, "molten")],
        "stream": [box(7.25, -12, 2.75, 8.75, 4, 4.25, "molten")],
    }, particle="plate", unshown=("stream",), cold=COLD)


def bell_spout() -> Works:
    """A bronze spout set in a wall, its mouth flared like a bell's: fill it and it pours."""
    return Works(still=[
        box(3, 3, 14, 13, 13, 16, "bronze"),  # the plate it is bedded in
        box(6.5, 8, 3, 9.5, 11, 14, "bronze"),  # the pipe
        box(5, 6, 0.5, 11, 11.5, 3, "bronze", down="throat"),  # the mouth, its throat open below
        box(5.5, 11.5, 1, 10.5, 12.25, 2.5, "bronze"),  # the lip's roll
    ], particle="bronze")


def bell_jack() -> Works:
    """A jack, as on the old church clocks: a cast-bronze founder in a hood on an iron bracket, who swings his hammer
    against the bell beside him once for each hour. His hammer arm turns at the shoulder (7.5, 10.5, 12); the bell
    swings on its hanger (12.75, 11.5, 12.75)."""
    return Works(still=[
        box(2, 2, 15, 14, 14, 16, "plate"),  # the bracket's plate on the wall
        box(2, 2, 9.5, 9, 3.5, 15, "plate"),  # the ledge he stands on
        box(9, 13, 11.75, 14, 14, 15, "bar"), box(12.25, 11.5, 12.25, 13.25, 13, 13.25, "bar"),  # the bell's arm, its hanger
        box(3.5, 3.5, 10.5, 7.5, 6, 13.5, "bronze"), box(4, 6, 11, 7, 10, 13, "bronze"),  # robe
        box(3.5, 10, 10.75, 7.5, 11.5, 13.25, "bronze"),  # shoulders
        box(4.5, 11.5, 11, 6.5, 13.5, 13, "throat"),  # the face, in the hood's shadow
        box(4.25, 12.5, 11.5, 6.75, 14, 13.25, "bronze"),  # hood
        box(3, 7, 11.5, 4, 10.5, 12.5, "bronze"),  # the other arm, at his side
    ], parts={
        "arm": [box(7, 9, 11.5, 9.5, 10.25, 12.5, "bronze"), box(9.5, 9.25, 12, 10, 9.75, 12.5, "bar"),
                box(9.75, 8, 11.75, 10.75, 10.75, 13.25, "plate")],  # arm, haft, the hammer's head on the bell
        "bell": [box(11.75, 10.5, 11.75, 13.75, 11.5, 13.75, "bronze"),
                 box(11.25, 8.5, 11.25, 14.25, 10.5, 14.25, "bronze"),
                 box(10.75, 7.75, 10.75, 14.75, 8.5, 14.75, "bronze", down="throat")],
    }, particle="bronze")


def models() -> dict[str, Works]:
    return {"bell_mould": bell_mould(), "casting_ladle": casting_ladle(), "bell_spout": bell_spout(),
            "bell_jack": bell_jack()}


# ---------------------------------------------------------------- faces

def bronze(seed: int = 41) -> Canvas:
    """Cast bell-bronze: a warm mottle with a few bright pits where the casting skin wore."""
    c = Canvas("bellbronze")
    c.set(np.ones((N, N), bool), clumps(seed, [1, 2, 3, 4], [1, 5, 4, 1], grain=2))
    c.set(clumps(seed + 1, [0, 1], [40, 1]) == 1, 5)
    return c


def throat(seed: int = 43) -> Canvas:
    c = Canvas("bellbronze")
    c.set(np.ones((N, N), bool), clumps(seed, [0, 1], [3, 1]))
    return c


def loam(seed: int = 47) -> Canvas:
    """The mould's fired loam: straw-flecked, with drag marks round it from the strickle board."""
    c = Canvas("fired_clay")
    c.set(np.ones((N, N), bool), streaks(seed, 1, [1, 2, 2, 3], [2, 5, 2, 2]))
    c.set(clumps(seed + 2, [0, 1], [48, 1]) == 1, 3, "raw_clay")
    return c


def metal(seed: int = 53) -> Canvas:
    """Molten bell-metal: bright ember with a darker skin forming."""
    c = Canvas("ember")
    c.set(np.ones((N, N), bool), clumps(seed, [3, 4, 5], [2, 4, 3]))
    c.set(clumps(seed + 1, [0, 1], [10, 1]) == 1, 2)
    return c


def faces() -> dict[str, Image.Image]:
    drawn = {"bronze": bronze(), "throat": throat(), "loam": loam(), "molten": metal()}
    return {name: c.render(PALETTE) for name, c in drawn.items()}
