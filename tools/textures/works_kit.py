"""Boxes for block models with moving parts (#1838). General: no block's name here.

A block is drawn facing north (its front at z = 0) as a `Works`: boxes that never move, and named parts, each its own
model, that a renderer turns or slides (Exile Core's part/client). Faces take the block's own texel grid (one texel a
sixteenth of a block, position by position), so nothing is stretched and no two texel sizes meet.
"""
from __future__ import annotations

import copy
import math
import sys
from pathlib import Path
from dataclasses import dataclass, field

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'model-preview'))
from coplanar import separate  # noqa: E402

Vec = tuple[float, float, float]
Uv = list[float]
Element = dict[str, object]
FACES = ("north", "south", "west", "east", "up", "down")
# the plane each face lies on when the box touches the block's edge: (axis, coordinate)
EDGE = {"north": (2, 0), "south": (2, 16), "west": (0, 0), "east": (0, 16), "up": (1, 16), "down": (1, 0)}


def span(a: float, b: float) -> tuple[float, float]:
    """a..b moved by whole textures until it starts in 0..16, then back inside if it runs past the edge."""
    width = b - a
    if width > 16:
        raise ValueError(f"a face {width} texels wide: split the box")
    a -= 16 * math.floor(a / 16)
    if a + width > 16:
        a = 16 - width
    return a, a + width


def grid_uv(frm: Vec, to: Vec, face: str) -> Uv:
    """The face's own place on the block's grid, wrapped into one texture."""
    x0, y0, z0 = frm
    x1, y1, z1 = to
    u0, v0, u1, v1 = {"up": (x0, z0, x1, z1), "down": (x0, 16 - z1, x1, 16 - z0),
                      "north": (16 - x1, 16 - y1, 16 - x0, 16 - y0), "south": (x0, 16 - y1, x1, 16 - y0),
                      "west": (z0, 16 - y1, z1, 16 - y0), "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0)}[face]
    (a0, a1), (b0, b1) = span(u0, u1), span(v0, v1)
    return [a0, b0, a1, b1]


def box(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float, tex: str, rot: tuple[str, float, Vec] | None = None,
        omit: str = "", **faces: str | tuple[str, Uv]) -> Element:
    """A box in texels. `tex` covers every face; a keyword names another texture for one face (or `sides`), alone or with
    its UV; `omit` lists faces nobody sees. `rot` is (axis, degrees, origin): the game allows 22.5 and 45."""
    if x1 <= x0 or y1 <= y0 or z1 <= z0:
        raise ValueError(f"empty box {x0, y0, z0, x1, y1, z1}")
    frm, to = (x0, y0, z0), (x1, y1, z1)
    out: dict[str, dict[str, object]] = {}
    for name in FACES:
        if name in omit.split():
            continue
        spec = faces.get(name) or (faces.get("sides") if name not in ("up", "down") else None) or tex
        key, uv = spec if isinstance(spec, tuple) else (spec, None)
        out[name] = {"uv": list(uv) if uv else grid_uv(frm, to, name), "texture": "#" + key}
    el: Element = {"from": list(frm), "to": list(to), "faces": out}
    if rot:
        el["rotation"] = {"angle": rot[1], "axis": rot[0], "origin": list(rot[2])}
    return el


def mirror(boxes: list[Element]) -> list[Element]:
    """The same boxes on the other side of the block (x turned about its middle); faces keep their own textures."""
    out = []
    for el in boxes:
        (x0, y0, z0), (x1, y1, z1) = el["from"], el["to"]
        faces = dict(el["faces"])
        swap = {"west": "east", "east": "west"}
        turned = {swap.get(f, f): dict(v) for f, v in faces.items()}
        new: Element = {"from": [16 - x1, y0, z0], "to": [16 - x0, y1, z1], "faces": turned}
        if "rotation" in el:
            r = dict(el["rotation"])
            o = r["origin"]
            r["origin"] = [16 - o[0], o[1], o[2]]
            if r["axis"] in ("y", "z"):
                r["angle"] = -r["angle"]
            new["rotation"] = r
        out.append(new)
    return out


def corners(boxes: list[Element]) -> list[Element]:
    """Boxes of one quarter of the block, repeated in the other three."""
    half = boxes + mirror(boxes)
    return half + [turn_half(el) for el in half]


def turn_half(el: Element) -> Element:
    """A box turned half round the block's upright middle."""
    (x0, y0, z0), (x1, y1, z1) = el["from"], el["to"]
    swap = {"north": "south", "south": "north", "west": "east", "east": "west"}
    new: Element = {"from": [16 - x1, y0, 16 - z1], "to": [16 - x0, y1, 16 - z0],
                    "faces": {swap.get(f, f): dict(v) for f, v in el["faces"].items()}}
    if "rotation" in el:
        r = dict(el["rotation"])
        o = r["origin"]
        r["origin"] = [16 - o[0], o[1], 16 - o[2]]
        if r["axis"] in ("x", "z"):
            r["angle"] = -r["angle"]
        new["rotation"] = r
    return new


def culled(el: Element) -> Element:
    """A still box's faces on the block's edge are hidden by a neighbour there."""
    if "rotation" in el:
        return el
    for name, face in el["faces"].items():
        axis, at = EDGE[name]
        edge = el["from"][axis] if name in ("north", "west", "down") else el["to"][axis]
        if edge == at:
            face["cullface"] = name
    return el


def used(elements: list[Element]) -> set[str]:
    return {f["texture"][1:] for el in elements for f in el["faces"].values()}


def cooled(elements: list[Element], cold: dict[str, str]) -> list[Element]:
    """The boxes gone cold: each face in `cold` drawn as its cold face, and a box that had any loses its own light."""
    out: list[Element] = []
    for el in elements:
        faces = {k: dict(f) for k, f in el["faces"].items()}
        hot = False
        for f in faces.values():
            key = f["texture"][1:]
            if key in cold:
                f["texture"], hot = "#" + cold[key], True
        out.append({k: v for k, v in {**el, "faces": faces}.items() if not (hot and k == "neoforge_data")})
    return out


def model(elements: list[Element], texture: str, particle: str) -> dict[str, object]:
    """A model JSON; `texture` is a format string from a face's key to its texture path."""
    m: dict[str, object] = {"parent": "minecraft:block/block"}
    m["textures"] = {"particle": texture.format(particle), **{k: texture.format(k) for k in sorted(used(elements))}}
    elements = copy.deepcopy(elements)
    separate(elements)  # no z-fighting faces: coplanar details lifted, boundary faces off the neighbour's
    m["elements"] = elements
    return m


@dataclass
class Works:
    """One block: its still boxes, its moving parts by name, boxes only its item shows, its particle texture, the parts
    its item leaves out (one that only shows while it moves, as a pour), whether its item keeps a sprite of its own
    instead of showing the boxes, and the faces it trades when it goes cold (a `cold` state: each face named here drawn
    as the other, its own light gone; empty, it has no such state)."""
    still: list[Element] = field(default_factory=list)
    parts: dict[str, list[Element]] = field(default_factory=dict)
    variants: dict[str, list[Element]] = field(default_factory=dict)
    particle: str = "timber"
    unshown: tuple[str, ...] = ()
    sprite: bool = False
    cold: dict[str, str] = field(default_factory=dict)
    layer: str = ""  # its render type when a face has clear texels ("cutout"), else the solid layer
    given: dict[str, str] = field(default_factory=dict)  # faces drawn with a texture that is not ours to write (a wood's own planks)
