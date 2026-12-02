"""Trade headgear townsfolk wear that is no item of clothing: a cook's toque, a miner's lamp helmet, a guard's kettle
hat, goggles, a pith helmet. Drawn as a head garment is (clothes_art.py), in its own materials rather than cloth to dye."""
from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path
from typing import Callable

from bake import COMMONS, SEED, png
from clothes_art import METAL, SOFT, brim, crown_of, plain
from garments import RAMPS
from shapes import FREE, HEADS, Shape
from skin_kit import HAT, Box, Layer, build
from sleepers import shape_json, shapes_file


def toque(L, S, s):
    crown_of(L, "white", s, 3)
    L.row(HAT, 2, "white", 4)
    S.cube("head", (-4, -11, -4), (8, 4, 8), "white", s, grow=(0.6, 0, 0.6), paint=_pleats, shades=(3, 4), weights=(1, 2))
    S.cube("head", (-4.5, -14, -4.5), (9, 3, 9), "white", s + 1, grow=(0.7, 0.2, 0.7), paint=_pleats, pivot=(0, -11, 0), turn=(-5, 0, 6),
           shades=(3, 4), weights=(1, 2))


def _pleats(L: Layer, box: Box):
    x0, y0, W, H = box.band()
    for x in range(W):
        for y in range(H):
            L.put(x0 + x, y0 + y, "white", 4 if x % 2 else 2)


def lamp_helmet(L, S, s):
    crown_of(L, "iron", s, 3)
    S.cube("head", (-3, -10, -4), (6, 1, 8), "iron", s, grow=(0.4, 0, 0.4), **METAL)
    S.cube("head", (-1, -10.6, -4.4), (2, 1, 9), "iron", s + 1, shades=(3, 4), weights=(1, 1))
    brim(S, -6.6, 10, "iron", s + 2)
    S.cube("head", (-1.5, -9.8, -6.4), (3, 3, 2), "brass", s + 3, **METAL, paint=_lamp)
    S.cube("head", (-0.5, -10.8, -5.8), (1, 1, 1), "brass", s + 4, **METAL)


def _lamp(L: Layer, box: Box):
    fx, fy, w, h = box.face("front")
    for x in range(w):
        for y in range(h):
            if (x, y) not in ((0, 0), (2, 0), (0, 2), (2, 2)):
                L.put(fx + x, fy + y, "lamp", 5 if (x, y) == (1, 1) else 3)


def kettle(L, S, s):
    crown_of(L, "iron", s, 3)
    S.cube("head", (-4, -10, -4), (8, 2, 8), "iron", s, grow=(0.2, 0, 0.2), **METAL)
    S.cube("head", (-3, -11, -3), (6, 1, 6), "iron", s + 1, grow=(0.2, 0, 0.2), **METAL)
    S.cube("head", (-0.5, -11.4, -4.4), (1, 4, 9), "iron", s + 2, shades=(3, 4), weights=(1, 1))
    round_ = lambda x, y: 0 <= x < 14 and 0 <= y < 14 and min(x, 13 - x) + min(y, 13 - y) >= 3  # noqa: E731
    brim(S, -6.9, 14, "iron", s + 3, round_)
    S.pair(HEADS, (-4.7, -6, -1), (1, 5, 1), mat="leather", seed=s + 4, grow=(-0.2, 0, 0), shades=(2, 3), weights=(1, 1))


def goggles(L, S, s):
    L.row(HAT, 2, "dark_leather", 2)
    L.row(HAT, 1, "dark_leather", 3)
    S.pair(HEADS, (-3.8, -7.6, -6), (3, 3, 2), mat="brass", seed=s, grow=(0.1, 0.1, 0), **METAL, paint=_lens)
    S.cube("head", (-0.8, -6.8, -5.4), (2, 1, 1), "brass", s + 1, grow=(-0.2, 0, 0), **METAL)
    S.cube("head", (-1, -7.4, 4.2), (2, 2, 1), "dark_leather", s + 2, grow=(0, 0, -0.2), **SOFT)


def _lens(L: Layer, box: Box):
    fx, fy, w, h = box.face("front")
    for x in range(w):
        for y in range(h):
            L.put(fx + x, fy + y, "brass", 2 + (y == 0))
    for x, y, shade in ((1, 1, 4),):
        L.put(fx + x, fy + y, "glass", shade)


def pith_helmet(L, S, s):
    crown_of(L, "cream", s, 3, band="leather")
    S.cube("head", (-4, -10.4, -4), (8, 3, 8), "cream", s, grow=(0.3, 0, 0.3), **SOFT)
    S.cube("head", (-3, -11.2, -3), (6, 1, 6), "cream", s + 1, grow=(0.2, 0, 0.2), **SOFT)
    S.cube("head", (-0.5, -11.8, -0.5), (1, 1, 1), "leather", s + 2, shades=(3,), weights=(1,), paint=plain("leather", 3))
    S.cube("head", (-5.5, -6.6, -7), (11, 1, 14), "cream", s + 3, pivot=(0, -6, 0), turn=(-3, 0, 0), **SOFT)


@dataclass(frozen=True)
class Gear:
    draw: Callable[[Layer, Shape, int], None]
    covers: bool = True


GEAR: dict[str, Gear] = {"toque": Gear(toque), "lamp_helmet": Gear(lamp_helmet), "kettle": Gear(kettle),
                         "goggles": Gear(goggles, covers=False), "pith_helmet": Gear(pith_helmet)}


def drawn(ident: str) -> tuple[Layer, Shape]:
    L = Layer()
    S = Shape(L, FREE["head"])
    with build("wide"):
        GEAR[ident].draw(L, S, SEED + 2900 + list(GEAR).index(ident) * 13)
    return L, S


def texture(ident: str) -> str:
    return f"exile_commons:textures/entity/folk/gear/{ident}.png"


def gear() -> dict[Path, bytes]:
    out, shapes = {}, {}
    for ident in GEAR:
        L, S = drawn(ident)
        out[COMMONS / f"textures/entity/folk/gear/{ident}.png"] = png(L.render(RAMPS))
        shapes[f"gear/{ident}"] = shape_json(S, S)
    out[COMMONS / "exile_shapes/gear.json"] = shapes_file(shapes)
    return out
