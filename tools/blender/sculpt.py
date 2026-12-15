"""Sculpting block models from boxes, with no mixels. General, no pack names; needs no Blender.

A sculpt is a list of boxes in model texels (one block is 16), each with its tile per face and, if turned, one turn
about one axis (the game's -45, -22.5, 22.5 or 45 degrees). `box` cuts a box at the block edges, so every face
spans at most one block and takes the tile at one texel a texel: what the game would draw for a real block there
(the grain of the sheet runs on across the model). Faces inside a cut are left out. A small detail that should show
the middle of its tile instead (a dial, a port) takes `uv="centre"`.

`model` gathers boxes into a block-model JSON. The scene half (building the boxes in Blender, reading them back,
looking at them) is block_model.py, block_export.py and model_look.py; block_export.py's `check` proves the result.

    import sculpt as s
    plate = "mymod:block/steel_plate"
    parts = s.box((-16, -16, 0), (32, -14, 16), plate)                 # three blocks long: cut into three
    parts += s.box((4, 4, 15), (12, 12, 16), {"south": dial, "*": plate}, uv="centre")
    parts += s.box((-15, -14, 7), (-13, 12, 11), plate, s.Turn("x", -22.5, (-14, -1, 9)))
    data = s.model(parts, particle=plate)
"""
from __future__ import annotations

import math
from dataclasses import dataclass

Vec = tuple[float, float, float]
Element = dict[str, object]
Tiles = str | dict[str, str | None]  # one tile, or per face: a face name, "side", "top", "bottom" or "*"
FACES = ("north", "south", "west", "east", "up", "down")
SIDES = ("north", "south", "west", "east")
TURNS = (-45.0, -22.5, 22.5, 45.0)
BLOCK = 16


@dataclass(frozen=True)
class Turn:
    """One turn of a box about an axis through `origin` (texels), as the game draws an element's rotation."""
    axis: str
    angle: float
    origin: Vec

    def __post_init__(self) -> None:
        if self.axis not in "xyz" or len(self.axis) != 1:
            raise ValueError(f"axis {self.axis!r}: x, y or z")
        if self.angle not in TURNS:
            raise ValueError(f"angle {self.angle}: the game allows only {TURNS}")


def tile(tiles: Tiles, face: str) -> str | None:
    """The tile a face shows: its own name first, then side, top or bottom, then "*"; None leaves it out."""
    if isinstance(tiles, str):
        return tiles
    group = "side" if face in SIDES else "top" if face == "up" else "bottom"
    for key in (face, group, "*"):
        if key in tiles:
            return tiles[key]
    return None


def _cuts(lo: float, hi: float) -> list[tuple[float, float]]:
    """A span cut at every block edge strictly inside it."""
    edges = [lo] + [k * BLOCK for k in range(math.floor(lo / BLOCK) + 1, math.ceil(hi / BLOCK))] + [hi]
    return [(a, b) for a, b in zip(edges, edges[1:]) if b - a > 1e-9]


def _grid_uv(frm: Vec, to: Vec, face: str) -> list[float]:
    """A face's UV at one texel a texel, from where it stands in its block (the game's own default UV there)."""
    cell = [math.floor(min(frm[i], to[i] - 1e-9) / BLOCK) * BLOCK for i in range(3)]
    (x0, y0, z0), (x1, y1, z1) = [[c - cell[i] for i, c in enumerate(p)] for p in (frm, to)]
    uv = {"up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0],
          "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
          "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}[face]
    return [_tidy(c) for c in uv]


def _size(frm: Vec, to: Vec, face: str) -> tuple[float, float]:
    w = {"north": 0, "south": 0, "up": 0, "down": 0, "west": 2, "east": 2}[face]
    h = {"north": 1, "south": 1, "west": 1, "east": 1, "up": 2, "down": 2}[face]
    return to[w] - frm[w], to[h] - frm[h]


def _centre_uv(frm: Vec, to: Vec, face: str) -> list[float]:
    w, h = _size(frm, to, face)
    if w > BLOCK or h > BLOCK:
        raise ValueError(f"a centred {face} face of {w}x{h} texels is larger than its tile")
    return [_tidy(8 - w / 2), _tidy(8 - h / 2), _tidy(8 + w / 2), _tidy(8 + h / 2)]


def _tidy(x: float) -> float | int:
    r = round(x * 1000) / 1000
    return int(r) if r == int(r) else r


def box(frm: Vec, to: Vec, tiles: Tiles, turn: Turn | None = None, uv: str = "grid") -> list[Element]:
    """A box as elements, cut at the block edges (`uv="grid"`) or whole with each face's middle of its tile
    (`uv="centre"`). Faces inside the cuts and faces whose tile is None are left out."""
    lo = tuple(min(a, b) for a, b in zip(frm, to))
    hi = tuple(max(a, b) for a, b in zip(frm, to))
    if any(h - l <= 0 for l, h in zip(lo, hi)):
        raise ValueError(f"box {frm}..{to} is flat")
    spans = [[(lo[i], hi[i])] if uv == "centre" else _cuts(lo[i], hi[i]) for i in range(3)]
    out: list[Element] = []
    for xs in spans[0]:
        for ys in spans[1]:
            for zs in spans[2]:
                f = (xs[0], ys[0], zs[0])
                t = (xs[1], ys[1], zs[1])
                faces: dict[str, dict[str, object]] = {}
                outer = {"west": f[0] == lo[0], "east": t[0] == hi[0], "down": f[1] == lo[1], "up": t[1] == hi[1],
                         "north": f[2] == lo[2], "south": t[2] == hi[2]}
                for face in FACES:
                    ref = tile(tiles, face)
                    if ref is None or not outer[face]:
                        continue
                    faces[face] = {"uv": _centre_uv(f, t, face) if uv == "centre" else _grid_uv(f, t, face),
                                   "texture": ref}
                if not faces:
                    continue
                el: Element = {"from": [_tidy(c) for c in f], "to": [_tidy(c) for c in t]}
                if uv == "centre":
                    el["_uv"] = "centre"  # how mirror_x redraws it; model() drops it
                if turn:
                    el["rotation"] = {"angle": turn.angle, "axis": turn.axis, "origin": [_tidy(c) for c in turn.origin]}
                el["faces"] = faces
                out.append(el)
    return out


def mirror_x(elements: list[Element], about: float) -> list[Element]:
    """The elements mirrored east to west about x = `about`: west and east faces swap, turns about y and z reverse.
    The tiles are not flipped (a mirrored face shows its tile the same way round)."""
    out = []
    for el in elements:
        f, t = el["from"], el["to"]
        m: Element = {k: v for k, v in el.items() if k not in ("from", "to", "faces", "rotation")}
        m["from"] = [_tidy(2 * about - t[0]), f[1], f[2]]
        m["to"] = [_tidy(2 * about - f[0]), t[1], t[2]]
        rot = el.get("rotation")
        if rot:
            o = rot["origin"]
            m["rotation"] = {"angle": rot["angle"] if rot["axis"] == "x" else -rot["angle"], "axis": rot["axis"],
                             "origin": [_tidy(2 * about - o[0]), o[1], o[2]]}
        swap = {"west": "east", "east": "west"}
        faces = {}
        for face, spec in el["faces"].items():
            to_face = swap.get(face, face)
            frm3 = tuple(m["from"])
            to3 = tuple(m["to"])
            centred = el.get("_uv") == "centre"
            faces[to_face] = {**spec, "uv": _centre_uv(frm3, to3, to_face) if centred else _grid_uv(frm3, to3, to_face)}
        m["faces"] = {k: faces[k] for k in FACES if k in faces}
        out.append(m)
    return out


def _key(ref: str) -> str:
    return ref.rsplit("/", 1)[-1].rsplit(":", 1)[-1]


def model(elements: list[Element], particle: str, comment: str = "", render_type: str = "minecraft:cutout") -> dict:
    """A block-model JSON: the elements with their tile refs named in the texture map by their own short names."""
    refs = sorted({face["texture"] for el in elements for face in el["faces"].values()} | {particle})
    keys: dict[str, str] = {}
    for ref in refs:
        k = _key(ref)
        while k in keys.values():
            k += "_"
        keys[ref] = k
    data: dict[str, object] = {}
    if comment:
        data["__comment"] = comment
    data["render_type"] = render_type
    data["ambientocclusion"] = False
    data["textures"] = {"particle": "#" + keys[particle], **{keys[r]: r for r in refs}}
    data["elements"] = [{**{k: v for k, v in el.items() if not k.startswith("_")}, "faces": {f: {**spec, "texture": "#" + keys[spec["texture"]]}
                                         for f, spec in el["faces"].items()}} for el in elements]
    return data


def bounds(elements: list[Element]) -> tuple[Vec, Vec]:
    """The corners of everything the elements cover, before their turns."""
    lo = tuple(min(min(el["from"][i], el["to"][i]) for el in elements) for i in range(3))
    hi = tuple(max(max(el["from"][i], el["to"][i]) for el in elements) for i in range(3))
    return lo, hi
