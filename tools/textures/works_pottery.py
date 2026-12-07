"""Act 0's fired clay moulds (#156, #1838 kit): open moulds, a slab of fired loam with the cavity of what it casts pressed
into its top, as the first smiths' stone and clay moulds were.

Each mould is a height map over its 14 x 14 texel slab (x and z 1..15), drawn below as rows of letters (north at the
top): the rim stands at 4, its edge is bevelled to 3.5, and the cavity is cut to 3, 2.5, 2 or 1.5 so it has a floor and
sloped walls rather than a flat stamp. Equal heights merge into boxes. The pick and axe moulds keep a core pin standing
in the eye, where the haft will go; the blade has a deeper fuller down its middle; the ingot is a tapered trough. Two
grip lugs on the sides are where it was lifted. Cavity floors and walls are soot-dark from the pour.

Exile Core's PotteryRenderers.Mould lays the metal over the slab's inside (x and z 2..14) at 3.6, under the rim's top, so
it shows only where the cavity is: glowing while hot, a cold casting once it sets.
"""
from __future__ import annotations

import json
import os

import numpy as np
from PIL import Image

from pixel_style import N, Canvas, clumps
from works_kit import Element, Works, box

HERE = os.path.dirname(os.path.abspath(__file__))
PALETTE: dict[str, list[str]] = json.load(open(os.path.join(HERE, "palette.json")))["ramps"]

# letter -> top of the cell in texels; the rim and its bevel take the rim's face, the rest the cavity's
HEIGHT = {"r": 4.0, "e": 3.5, "o": 3.0, "a": 3.0, "b": 2.5, "c": 2.0, "d": 1.5}
RIM = {"r", "e", "o"}
FOOT = 1.0  # the slab's underside, a full 14 x 14 board the cells stand on

SHAPES: dict[str, list[str]] = {
    # a curved pick head, its eye a boss in the middle with the core pin (r) standing in it; the points shallow out
    "pick_head_mould": [
        "oeeeeeeeeeeeeo",
        "errrrrrrrrrrre",
        "errrrrrrrrrrre",
        "errrrccccrrrre",
        "errccccccccrre",
        "erccccccccccre",
        "erccrcrrcrccre",
        "erccrcrrcrccre",
        "erbbrccccrbbre",
        "erbrrrrrrrrbre",
        "errrrrrrrrrrre",
        "errrrrrrrrrrre",
        "errrrrrrrrrrre",
        "oeeeeeeeeeeeeo",
    ],
    # an axe head: the socket to the west round its core pin, a narrow neck, the blade flaring east to a thin edge
    "axe_head_mould": [
        "oeeeeeeeeeeeeo",
        "errrrrrrrrrrre",
        "errrrrrrrrrrre",
        "errrrrrrrabrre",
        "errrrrrrccbare",
        "errbbbbrcccbre",
        "erbcrrcbccccbe",
        "erbcrrccccccbe",
        "erbcrrcbccccbe",
        "errbbbbrcccbre",
        "errrrrrrccbare",
        "errrrrrrrabrre",
        "errrrrrrrrrrre",
        "oeeeeeeeeeeeeo",
    ],
    # a blade, point to the north-east, a deep fuller (d) down its middle and a narrow tang to the south-west
    "blade_mould": [
        "oeeeeeeeeeeeeo",
        "errrrrrrrrrrre",
        "errrrrrrrrrbbe",
        "errrrrrrrrcdbe",
        "errrrrrrrcdcre",
        "errrrrrrcdcrre",
        "errrrrrcdcrrre",
        "errrrrcdcrrrre",
        "errrrcdcrrrrre",
        "errrcdcrrrrrre",
        "errbbcrrrrrrre",
        "erbbrrrrrrrrre",
        "errrrrrrrrrrre",
        "oeeeeeeeeeeeeo",
    ],
    # a tapered trough: its walls step down to a flat floor, wider at the top than the bottom like a real ingot mould
    "ingot_mould": [
        "oeeeeeeeeeeeeo",
        "errrrrrrrrrrre",
        "errrrrrrrrrrre",
        "errrrrrrrrrrre",
        "errbbbbbbbbrre",
        "errbccccccbrre",
        "errbcddddcbrre",
        "errbcddddcbrre",
        "errbccccccbrre",
        "errbbbbbbbbrre",
        "errrrrrrrrrrre",
        "errrrrrrrrrrre",
        "errrrrrrrrrrre",
        "oeeeeeeeeeeeeo",
    ],
}


def cells(rows: list[str]) -> list[tuple[int, int, int, int, str]]:
    """Greedy rectangles of equal letters: (x0, z0, x1, z1, letter) in cell units, end exclusive."""
    h, w = len(rows), len(rows[0])
    seen = [[False] * w for _ in range(h)]
    out = []
    for z in range(h):
        for x in range(w):
            if seen[z][x]:
                continue
            c = rows[z][x]
            x1 = x
            while x1 < w and rows[z][x1] == c and not seen[z][x1]:
                x1 += 1
            z1 = z + 1
            while z1 < h and all(rows[z1][i] == c and not seen[z1][i] for i in range(x, x1)):
                z1 += 1
            for zz in range(z, z1):
                for xx in range(x, x1):
                    seen[zz][xx] = True
            out.append((x, z, x1, z1, c))
    return out


def mould(rows: list[str]) -> Works:
    if len(rows) != 14 or any(len(r) != 14 for r in rows):
        raise ValueError("a mould's map is 14 x 14")
    top = [[HEIGHT[c] for c in r] for r in rows]

    def lower(x: int, z: int, than: float) -> bool:
        """The neighbour at (x, z) stands lower, so a wall facing it shows; off the slab counts as lower."""
        return not (0 <= x < 14 and 0 <= z < 14) or top[z][x] < than

    def cavity_side(x: int, z: int, than: float) -> bool:
        return 0 <= x < 14 and 0 <= z < 14 and top[z][x] < than and rows[z][x] not in RIM

    still: list[Element] = [box(1, 0, 1, 15, FOOT, 15, "mould_rim", omit="up")]
    for x0, z0, x1, z1, c in cells(rows):
        y = HEIGHT[c]
        if y <= FOOT:
            continue
        sides = {"north": [(x, z0 - 1) for x in range(x0, x1)], "south": [(x, z1) for x in range(x0, x1)],
                 "west": [(x0 - 1, z) for z in range(z0, z1)], "east": [(x1, z) for z in range(z0, z1)]}
        hidden = [f for f, ns in sides.items() if not any(lower(nx, nz, y) for nx, nz in ns)]
        own = "mould_rim" if c in RIM else "mould_cavity"
        faces = {f: "mould_cavity" for f, ns in sides.items() if f not in hidden and any(cavity_side(nx, nz, y) for nx, nz in ns)}
        still.append(box(1 + x0, FOOT, 1 + z0, 1 + x1, y, 1 + z1, own, omit=" ".join(["down", *hidden]), **faces))
    # the grip lugs, pinched out of the slab's west and east sides
    still += [box(0, 1, 6, 1, 3, 10, "mould_rim"), box(15, 1, 6, 16, 3, 10, "mould_rim")]
    return Works(still=still, particle="mould_rim", sprite=True)


def models() -> dict[str, Works]:
    return {name: mould(rows) for name, rows in SHAPES.items()}


# ---------------------------------------------------------------- faces

def rim(seed: int = 59) -> Canvas:
    """The slab's fired skin: smooth, hand-pressed clay in two warm shades, a few pits and a few bright grains."""
    c = Canvas("fired_clay")
    c.set(np.ones((N, N), bool), clumps(seed, [3, 4], [3, 2]))
    c.set(clumps(seed + 1, [0, 1], [40, 1]) == 1, 2)
    c.set(clumps(seed + 2, [0, 1], [50, 1]) == 1, 5)
    return c


def cavity(seed: int = 61) -> Canvas:
    """The cavity's skin: the same fired clay, darkened where the metal ran, with soot and a few bright grains."""
    c = Canvas("fired_clay")
    c.set(np.ones((N, N), bool), clumps(seed, [0, 1, 2], [2, 5, 2], grain=2))
    c.set(clumps(seed + 1, [0, 1], [30, 1]) == 1, 3)
    return c


def faces() -> dict[str, Image.Image]:
    return {"mould_rim": rim().render(PALETTE), "mould_cavity": cavity().render(PALETTE)}
