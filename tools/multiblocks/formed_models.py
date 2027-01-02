#!/usr/bin/env python3
"""Writes every formed machine's model, its signature part and its state dressings (#2550 and the per-machine issues
after it: #2596, #2628, #2634, #2693, #2727, #3118, #3210, #2632, #2773), and names them in each definition's form block.

    python3 tools/multiblocks/formed_models.py           # write the models and the definitions' look keys
    python3 tools/multiblocks/formed_models.py --check   # exit 1 if a model or a definition is out of date
    python3 tools/multiblocks/formed_models.py --preview DIR   # a rough picture of each body, to judge its shape

The look kit (docs/multiblock-look-and-panels.md § Part 1) asks each formed machine for its own model in its era's
sheet (textures/formed/<era>/), a signature moving part, its state on the body and a plate face. These are cuboid
models built from the definition's own pattern, so a model always fits its frame:

- **Body** (`models/formed/<id>.json`): each replaced cell drawn in its part's shape (a wall, a post, glazing as
  mullions, a fence, a rail), with the control part's face in the era's plate tile. Kept cells are real blocks and are
  left out. A model's elements must lie within -16..32 pixels, so a frame wider than three blocks is authored small,
  about its own centre, and the definition's `"body": {"scale", "at"}` (FormLook.Body) draws it at size. Every element
  is cut at block edges and takes the texture at 16 pixels a block, so a scaled model keeps the sheet's grain.
- **Signature** (`<id>_<part>.json`): the moving part, authored about its pin (FormLook.Signature with a scale).
- **Dressings** (`<id>_<what>.json`): state on the body, in the body's space, drawn by FormLook.Dress: by state
  (`working`, `hot`), by a key of the machine's data, as a level, or moved along a rail.

Axes are the pattern's: x is the column, y the layer (bottom first), z the row, and the front faces south (+z).

The kiln, bloomery, curing chamber and greenhouse left this tool when they were sculpted in Blender
(tools/multiblocks/sculpts/, built by sculpts/run.py; Ian, 2026-12-13): their look keys are kept in
sculpts/forms.json and re-applied here, so a generator that rewrites their definitions keeps their look. A machine
that is sculpted next leaves MACHINES the same way.

The definitions' look keys (`model`, `body`, `signature`, `dress`, and `act` where a definition had none) are written
into the file as it stands, one key a line at the head of the form block; the generators that write definitions
(gen_kiln_bloomery.py, greenhouse.py, grain_silo.py, field_gantry.py, evaporation_tower.py, rbmk.py) call `apply()`
after writing, so a regenerated definition keeps its look. `tools/multiblocks/look_check.py --check` judges the result.
"""
from __future__ import annotations

import argparse
from copy import copy
import json
import math
import re
import sys
from pathlib import Path
from typing import NamedTuple

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main/resources"
HBM = ROOT / "mods/hbm-ntm/src/main/resources"
WORKING_PARTS = json.loads(Path(__file__).with_name("working_parts.json").read_text())
PANELS = json.loads(Path(__file__).with_name("working_panels.json").read_text())
ERAS = (("hearth", range(0, 3)), ("mill", range(3, 6)), ("foundry", range(6, 8)), ("star", range(8, 11)))
FACES = ("north", "south", "west", "east", "down", "up")
STEP = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "down": (0, -1, 0), "up": (0, 1, 0)}
OWNED = ("model", "body", "signature", "dress")
EPS = 1e-6


# Keep pictorial tiles on deliberate faces only. Common frame members read by
# material and section, even where a sheet used to repeat a full door every metre.
STOCK = {
    "hearth": {"timber_frame":"F", "rope_lashing":"T", "stone_footing":"B"},
    "mill": {"copper_pipe":"P", "copper_corner":"J", "oak_frame_with_iron_strap":"F",
             "brass_fitting":"T", "iron_strap_grid":"G", "banded_hoop":"B"},
    "foundry": {"bolted_flange":"J", "cast_iron_panel":"B", "steel_plate":"F", "pipe_run":"P"},
    "star": {"dark_ceramic":"B", "white_ceramic_panel":"F", "gilt_conduit":"T", "gilt_corner":"J"},
}


def era_of(act: int) -> str:
    return next(name for name, acts in ERAS if act in acts)


def find_act(node):
    if isinstance(node, dict):
        if isinstance(node.get("act"), int):
            return node["act"]
        kids = list(node.values())
    elif isinstance(node, list):
        kids = node
    else:
        return None
    for k in kids:
        a = find_act(k)
        if a is not None:
            return a
    return None


class Pattern:
    """A definition's pattern: cells by key, the controller, what is kept."""

    def __init__(self, name: str, data: dict, namespace: str = "exile_core"):
        self.name, self.data, self.namespace = name, data, namespace
        self.layers = data["layers"]
        self.h, self.d, self.w = len(self.layers), len(self.layers[0]), len(self.layers[0][0])
        self.form = data.get("form", {})
        self.keep = set(self.form.get("keep", []))
        self.at: dict[tuple[int, int, int], str] = {}
        for y, layer in enumerate(self.layers):
            for z, row in enumerate(layer):
                for x, ch in enumerate(row):
                    if ch != " ":
                        self.at[(x, y, z)] = ch
        # A socket can use a different block while retaining the original shape
        # and machine role, e.g. the stator bearings in an iron frame.
        aliases = data.get("properties", {}).get("plan", {}).get("shape_keys", {})
        self.at = {c: aliases.get(key, key) for c, key in self.at.items()}
        self.ctrl = next(c for c, ch in sorted(self.at.items()) if ch == data["controller"])
        control = self.form.get("control") or {}
        part = control.get("part")
        self.plate_keys = {k for k, v in self.form.get("parts", {}).items() if v == part} if part else set()
        self.plate_face = control.get("face", "south")

    def cells(self, keys: str) -> list[tuple[int, int, int]]:
        return sorted(c for c, ch in self.at.items() if ch in keys)

    def key(self, c) -> str:
        return self.at.get(tuple(c), " ")

    def span(self, keys: str):
        cs = self.cells(keys)
        lo = tuple(min(c[i] for c in cs) for i in range(3))
        hi = tuple(max(c[i] for c in cs) + 1 for i in range(3))
        return lo, hi


class Shape:
    """Boxes in block units in the pattern's frame; `tex` is one tile name or a face -> tile map ("side" for the four)."""

    def __init__(self):
        self.boxes: list[tuple] = []
        self.tile = True  # Continuous materials may stretch across a long face without extra block seams.
        self.cubes: dict[tuple[int, int, int], dict] = {}

    def box(self, x0, y0, z0, x1, y1, z1, tex, rot=None, skip=()):
        if x1 - x0 < EPS or y1 - y0 < EPS or z1 - z0 < EPS:
            raise ValueError(f"empty box {(x0, y0, z0, x1, y1, z1)}")
        self.boxes.append((x0, y0, z0, x1, y1, z1, tex, rot, tuple(skip)))

    def px(self, c, x0, y0, z0, x1, y1, z1, tex, rot=None, skip=()):
        """A box in a cell, in pixels from the cell's corner."""
        self.box(c[0] + x0 / 16, c[1] + y0 / 16, c[2] + z0 / 16, c[0] + x1 / 16, c[1] + y1 / 16, c[2] + z1 / 16, tex, rot, skip)

    def cube(self, c, side, **faces):
        """A whole cell; faces against another whole cell are left out when the model is written."""
        self.cubes[tuple(c)] = {"side": side, **faces}

    def post(self, c, tex, w=8, y0=0, y1=16):
        a, b = 8 - w / 2, 8 + w / 2
        self.px(c, a, y0, a, b, y1, b, tex)

    def fence(self, c, tex, group, w=4):
        self.post(c, tex, w)
        for dx, dz in ((1, 0), (0, 1)):
            if (c[0] + dx, c[1], c[2] + dz) in group:
                for y in (6, 12):
                    if dx:
                        self.px(c, 8 + w / 2, y, 7, 24 - w / 2, y + 3, 9, tex)
                    else:
                        self.px(c, 7, y, 8 + w / 2, 9, y + 3, 24 - w / 2, tex)

    def bars(self, c, tex, group):
        """Open wrought railings. Keep the sightline through the pen and the gantry."""
        self.post(c, tex, 2)
        ends = [(dx,dz) for dx,dz in ((1,0),(-1,0),(0,1),(0,-1))
                if (c[0]+dx,c[1],c[2]+dz) in group]
        for dx,dz in ends or [(1,0),(-1,0)]:
            for y in (2,12):
                if dx:
                    self.px(c, 9 if dx>0 else 0, y, 7, 16 if dx>0 else 7, y+2, 9, tex)
                else:
                    self.px(c, 7, y, 9 if dz>0 else 0, 9, y+2, 16 if dz>0 else 7, tex)

    def glaze(self, c, tex, filled, t=2):
        """Glazing as mullions (the sheets have no glass): bars along the cell's low edges in the wall's plane."""
        x, y, z = c
        thin = None
        for axis, (a, b) in (("y", ((x, y - 1, z), (x, y + 1, z))), ("x", ((x - 1, y, z), (x + 1, y, z))), ("z", ((x, y, z - 1), (x, y, z + 1)))):
            if a not in filled and b not in filled:
                thin = axis
                break
        if thin is None:   # an edge where two walls meet: a post
            for axis, (a, b) in (("y", ((x, y - 1, z), (x, y + 1, z))), ("x", ((x - 1, y, z), (x + 1, y, z))), ("z", ((x, y, z - 1), (x, y, z + 1)))):
                if a not in filled or b not in filled:
                    thin = axis
                    break
        m0, m1 = 8 - t / 2, 8 + t / 2
        if thin == "y":
            self.px(c, 0, m0, 0, 16, m1, t, tex)
            self.px(c, 0, m0, t, t, m1, 16, tex)
        elif thin == "x":
            self.px(c, m0, 0, 0, m1, t, 16, tex)
            self.px(c, m0, t, 0, m1, 16, t, tex)
        else:
            self.px(c, 0, 0, m0, 16, t, m1, tex)
            self.px(c, 0, t, m0, t, 16, m1, tex)

    def cage(self, lo, hi, tex, t=2):
        """The twelve edges of a box as bars: a glass tank's frame."""
        (x0, y0, z0), (x1, y1, z1), e = lo, hi, t / 16
        for x in (x0, x1 - e):
            for z in (z0, z1 - e):
                self.box(x, y0, z, x + e, y1, z + e, tex)
        for y in (y0, y1 - e):
            for z in (z0, z1 - e):
                self.box(x0 + e, y, z, x1 - e, y + e, z + e, tex)
            for x in (x0, x1 - e):
                self.box(x, y, z0 + e, x + e, y + e, z1 - e, tex)

    def table(self, c, top, legs, h=12):
        self.px(c, 0, h - 3, 0, 16, h, 16, top)
        for lx in (1, 12):
            for lz in (1, 12):
                self.px(c, lx, 0, lz, lx + 3, h - 3, lz + 3, legs)

    def empty(self) -> bool:
        return not self.boxes and not self.cubes

    def all_boxes(self):
        out = list(self.boxes)
        for c, tex in self.cubes.items():
            skip = tuple(f for f in FACES if (c[0] + STEP[f][0], c[1] + STEP[f][1], c[2] + STEP[f][2]) in self.cubes)
            if len(skip) < 6:
                out.append((c[0], c[1], c[2], c[0] + 1, c[1] + 1, c[2] + 1, tex, None, skip))
        return out

    def bounds(self):
        bs = self.all_boxes()
        return tuple(min(b[i] for b in bs) for i in range(3)), tuple(max(b[i + 3] for b in bs) for i in range(3))


class Space:
    """Where a model's (8, 8, 8) stands in the pattern's frame, and its scale."""

    def __init__(self, centre, scale):
        self.c, self.s = centre, scale

    def m(self, w, i):
        return round(8 + 16 * (w - self.c[i]) / self.s, 4)


class Inlay(NamedTuple):
    """A stamp and its backing, kept hashable while the mesh is cut into visible rectangles."""

    tile: str
    backing: str


def tex_of(tex, face):
    if isinstance(tex, Inlay):
        return tex.tile if face == "south" else tex.backing
    if isinstance(tex, str):
        return tex
    if face in tex:
        return tex[face]
    if face in ("north", "south", "east", "west") and "side" in tex:
        return tex["side"]
    return tex.get("side") or next(iter(tex.values()))


def cuts(a0, a1):
    out, a = [], a0
    while a < a1 - EPS:
        b = min(a1, math.floor(a + EPS) + 1)
        out.append((a, b))
        a = b
    return out


def uv(face, t):
    def f(a0, a1):
        base = math.floor(a0 + EPS)
        lo, hi = (a0 - base) * 16, (a1 - base) * 16
        return (lo, hi) if hi <= 16 + EPS else (0, min(16, hi - lo))   # an uncut (turned) element longer than its tile's rest
    x0, y0, z0, x1, y1, z1 = t
    if face in ("north", "south"):
        (u0, u1), (v0, v1) = f(x0, x1), f(y0, y1)
        return [u0, 16 - v1, u1, 16 - v0]
    if face in ("east", "west"):
        (u0, u1), (v0, v1) = f(z0, z1), f(y0, y1)
        return [u0, 16 - v1, u1, 16 - v0]
    (u0, u1), (v0, v1) = f(x0, x1), f(z0, z1)
    return [u0, v0, u1, v1]


def compact_model(text):
    """Keep exported elements grouped. The editable source is the drawing."""
    lines = text.splitlines()
    faces = lines[6:-2]
    stride = max(1, (len(faces) + 579) // 580)
    return '\n'.join(lines[:6] + [''.join(faces[i:i+stride]) for i in range(0,len(faces),stride)] + lines[-2:]) + '\n'


def model_json(shape: Shape, space: Space, era: str, comment: str, sheet: str = "exile_core:formed/") -> str:
    names: dict[str, str] = {}

    def ref(tile):
        if tile not in names:
            names[tile] = f"t{len(names)}"
        return "#" + names[tile]

    elements = []
    for x0, y0, z0, x1, y1, z1, tex, rot, skip in shape.all_boxes():
        # Spans shorter than a block can use a shifted UV window. Never split
        # the thin back of an exposed quad, or add a seam to a rotated part.
        def spans(lo, hi):
            if rot is not None or not shape.tile or isinstance(tex, Inlay) or hi - lo <= 1 + EPS:
                return [(lo,hi)]
            return cuts(lo,hi)
        xs, ys, zs = spans(x0,x1), spans(y0,y1), spans(z0,z1)
        for ax, bx in xs:
            for ay, by in ys:
                for az, bz in zs:
                    faces = {}
                    edge = {"west": ax == x0, "east": bx == x1, "down": ay == y0, "up": by == y1, "north": az == z0, "south": bz == z1}
                    for face in FACES:
                        if not edge[face] or face in skip:
                            continue
                        surface = tex_of(tex, face)
                        coords = [0, 0, 16, 16] if isinstance(tex, Inlay) and face == "south" else uv(face, (ax, ay, az, bx, by, bz))
                        faces[face] = {"uv": [round(v, 3) for v in coords], "texture": ref(surface)}
                    if not faces:
                        continue
                    el = {"from": [space.m(ax, 0), space.m(ay, 1), space.m(az, 2)], "to": [space.m(bx, 0), space.m(by, 1), space.m(bz, 2)]}
                    for v in el["from"] + el["to"]:
                        if v < -16 - 1e-3 or v > 32 + 1e-3:
                            raise ValueError(f"element outside a model's bounds: {el}")
                    if rot:
                        axis, angle, origin = rot
                        el["rotation"] = {"origin": [space.m(origin[i], i) for i in range(3)], "axis": axis, "angle": angle}
                    el["faces"] = faces
                    elements.append(el)
    first = next(iter(names))
    textures = {"particle": f"{sheet}{era}/{first}", **{key: f"{sheet}{era}/{tile}" for tile, key in names.items()}}
    lines = ["{", f'  "__comment": {json.dumps(comment)},', '  "render_type": "minecraft:cutout",', '  "ambientocclusion": false,',
             f'  "textures": {json.dumps(textures)},', '  "elements": [']
    lines += ["    " + json.dumps(el) + ("," if i < len(elements) - 1 else "") for i, el in enumerate(elements)]
    lines += ["  ]", "}", ""]
    return "\n".join(lines)


class Look:
    """One machine's look: its body, an optional signature and its dressings."""

    def __init__(self, p: Pattern, era: str):
        self.p, self.era = p, era
        self.body = Shape()
        self.sig = None      # (part, Shape, pivot, axis, motion, swing, cycle)
        self.dress = []      # (suffix, Shape, keys)
        self.architecture = False
        self.keep_signature = False   # the definition's own signature stands (the windmill's sails)

    def signature(self, part, pivot, axis, motion, swing=0, cycle=None) -> Shape:
        shape = Shape()
        self.sig = (part, shape, pivot, axis, motion, swing, cycle)
        return shape

    def dressing(self, suffix, **keys) -> Shape:
        """keys: when (list), level, of, base (blocks above the pattern's foot), slide, axis, step (pixels), lit."""
        shape = Shape()
        self.dress.append((suffix, shape, keys))
        return shape

    def also(self, of, **keys):
        """The same dressing model under another condition."""
        shape = next(s for n, s, _ in self.dress if n == of)
        self.dress.append((of, shape, keys))


# ---------------------------------------------------------------------------------------------------------------------
# The machines. Each takes the pattern and returns its Look.

HEARTH_PLATE, MILL_PLATE, FOUNDRY_PLATE, STAR_PLATE = "clay_hatch", "brass_gauge", "pressure_dial", "star_port"
PLATE = {"hearth": HEARTH_PLATE, "mill": MILL_PLATE, "foundry": FOUNDRY_PLATE, "star": STAR_PLATE}


def cubes(look: Look, keys: str, side, **faces):
    """Whole cells for every replaced cell of these keys; the control part's cell gets the era's plate on its face."""
    p = look.p
    for c in p.cells(keys):
        key = p.key(c)
        if key in p.keep:
            continue
        tex = {"side": side, **faces}
        if key in p.plate_keys:
            tex[p.plate_face] = PLATE[look.era]
        look.body.cube(c, **tex)


def grain_silo(p: Pattern) -> Look:
    k = Look(p, "hearth")
    cubes(k, "F", "stone_footing")
    cubes(k, "WP", "plank_deck")
    cubes(k, "R", "thatch", down="plank_deck")
    cubes(k, "H", "thatch", up="clay_hatch", down="plank_deck")
    cubes(k, "C", "timber_frame")
    walls = p.cells("W")
    top = max(c[1] for c in walls) + 1
    for y in range(1, top):   # a lashing round the staves at every course
        (x0, _, z0), (x1, _, z1) = p.span("W")
        k.body.box(x0 + 1, y + 0.4375, z1, x1 - 1, y + 0.5625, z1 + 0.03, "rope_lashing")
        k.body.box(x0 + 1, y + 0.4375, z0 - 0.03, x1 - 1, y + 0.5625, z0, "rope_lashing")
    cx, cy, cz = p.ctrl
    gate = k.signature("gate", (cx + 0.5, cy + 0.5, cz + 1.03), "y", "slide", 5)
    gate.box(cx + 0.1875, cy + 0.125, cz + 1, cx + 0.8125, cy + 0.625, cz + 1.06, "clay_hatch")
    sx = cx - 1   # the sight slit in the front wall, beside the chute: grain stands in it as high as the silo is full
    k.body.box(sx + 0.25, 1, cz + 1, sx + 0.3125, top, cz + 1.05, "timber_frame")
    k.body.box(sx + 0.6875, 1, cz + 1, sx + 0.75, top, cz + 1.05, "timber_frame")
    grain = k.dressing("grain", level="silo.count", of=len(p.cells("I")) * 512, base=1)
    grain.box(sx + 0.3125, 1, cz + 1, sx + 0.6875, top, cz + 1.04, "thatch")
    return k


def fish_weir(p: Pattern) -> Look:
    k = Look(p, "hearth")
    stakes = set(p.cells("SP"))
    for c in p.cells("S"):
        k.body.post(c, "timber_frame", 4)
        for dx, dz in ((1, 1), (1, -1)):   # wattle between the stakes of each wing
            n = (c[0] + dx, c[1], c[2] + dz)
            if n in stakes and c[1] == 0:
                k.body.px(c, 10, 2, 7 if dz > 0 else 5, 16, 14, 9 if dz > 0 else 7, "wattle_and_daub_panel")
    for c in p.cells("P"):
        k.body.post(c, "timber_frame", 4)
        k.body.px(c, 3, 4, 15, 13, 14, 16, HEARTH_PLATE)   # the plate's board, held off the post on a strut
        k.body.px(c, 7, 8, 10, 9, 10, 15, "timber_frame")
        k.body.px(c, 7, 13, 2, 9, 15, 14, "timber_frame")   # the arm the basket hangs from
    bx, by, bz = p.ctrl
    basket = k.signature("basket", (bx + 0.5, by + 0.5, bz + 0.5), "y", "slide", 9)
    b = (bx, by, bz)
    basket.px(b, 2, 1, 2, 14, 2, 14, "wattle_and_daub_panel")
    basket.px(b, 2, 2, 2, 14, 10, 3, "wattle_and_daub_panel")
    basket.px(b, 2, 2, 13, 14, 10, 14, "wattle_and_daub_panel")
    basket.px(b, 2, 2, 3, 3, 10, 13, "wattle_and_daub_panel")
    basket.px(b, 13, 2, 3, 14, 10, 13, "wattle_and_daub_panel")
    basket.px(b, 7.5, 10, 7.5, 8.5, 16, 8.5, "rope_lashing")
    fish = k.dressing("catch", when=["key:basket"])   # the catch lying in the basket
    fish.px(b, 4, 2, 4, 12, 4, 7, "rawhide_panel")
    fish.px(b, 5, 2, 8, 12, 5, 11, "rawhide_panel")
    return k


def milking_parlour(p: Pattern) -> Look:
    k = Look(p, "mill")
    cubes(k, "L", "oak_floor", south="oak_frame_with_iron_strap", north="oak_frame_with_iron_strap",
          east="oak_frame_with_iron_strap", west="oak_frame_with_iron_strap")
    cubes(k, "W", "painted_plank", up="oak_floor")
    rails = set(p.cells("FCG"))
    for c in p.cells("F"):
        k.body.fence(c, "oak_frame_with_iron_strap", rails)
    for c in p.cells("CP"):
        k.body.post(c, "oak_frame_with_iron_strap", 6)
    k.body.px(p.ctrl, 3, 3, 15, 13, 13, 16, MILL_PLATE)   # the plate's board, held off the post on a strut
    k.body.px(p.ctrl, 7, 7, 11, 9, 9, 15, "oak_frame_with_iron_strap")
    rack = p.cells("B")[0]
    trough = p.cells("T")
    k.body.box(rack[0], rack[1] + 1.5, rack[2] + 1, trough[-1][0] + 1, rack[1] + 1.625, rack[2] + 1.125, "banded_hoop")   # the pail rail
    pail = k.signature("pail", (rack[0] + 0.5, rack[1] + 1.5, rack[2] + 1.0625), "z", "rock", 10)
    pail.box(rack[0] + 0.25, rack[1] + 1, rack[2] + 1.0, rack[0] + 0.75, rack[1] + 1.375, rack[2] + 1.375, "banded_hoop")
    pail.box(rack[0] + 0.46875, rack[1] + 1.375, rack[2] + 1.03, rack[0] + 0.53125, rack[1] + 1.5, rack[2] + 1.09, "iron_strap_grid")
    fed = k.dressing("fodder", when=["key:fed"])   # fodder heaped in the troughs while the herd is fed
    for t in trough:
        fed.px(t, 2, 14, 3, 14, 17, 13, "oak_floor")
    full = k.dressing("pails", when=["working"])   # full pails on the rail while it milks
    for i, t in enumerate(trough):
        full.box(t[0] + 0.3125, t[1] + 1.0625, t[2] + 1.0, t[0] + 0.6875, t[1] + 1.375, t[2] + 1.3125, "banded_hoop")
        full.box(t[0] + 0.46875, t[1] + 1.375, t[2] + 1.03, t[0] + 0.53125, t[1] + 1.5, t[2] + 1.09, "iron_strap_grid")
    k.also("pails", when=["blocked"])
    return k


def abattoir(p: Pattern) -> Look:
    k = Look(p, "mill")
    cubes(k, "S", "oak_frame_with_iron_strap", up="iron_strap_grid")
    pen = set(p.cells("XCG"))
    for c in p.cells("X"):
        k.body.bars(c, "iron_strap_grid", pen)
    for c in p.cells("T"):
        k.body.table(c, "oak_floor", "oak_frame_with_iron_strap")
    cubes(k, "C", "iron_hatch", up="brass_fitting")
    (x0, y0, z0), (x1, _, _) = p.span("H")
    k.body.box(x0, y0 + 0.75, z0 + 0.4375, x1, y0 + 0.875, z0 + 0.5625, "banded_hoop")   # the hook rail
    for x in range(x0, x1):
        k.body.box(x + 0.46875, y0 + 0.375, z0 + 0.46875, x + 0.53125, y0 + 0.75, z0 + 0.53125, "iron_strap_grid")
    trolley = k.signature("trolley", (x0 + 0.5, y0 + 0.8125, z0 + 0.5), "x", "slide", 16 * (x1 - x0 - 1))
    trolley.box(x0 + 0.375, y0 + 0.6875, z0 + 0.375, x0 + 0.625, y0 + 0.9375, z0 + 0.625, "brass_fitting")
    hung = k.dressing("carcasses", when=["working"])   # carcasses on the hooks after a kill, and while the bin is full
    for x in range(x0, x1):
        hung.box(x + 0.3125, y0 - 0.25, z0 + 0.375, x + 0.6875, y0 + 0.375, z0 + 0.625, "riveted_copper_panel")
    k.also("carcasses", when=["blocked"])
    return k


def saw_line(p: Pattern, bed_keys: str, power_keys: str, stock_tile: str) -> Look:
    """The stoneworks yard and the lumber factory: a bed, a saw and two tables in a row on a frame."""
    k = Look(p, "mill")
    cubes(k, "FP", "oak_frame_with_iron_strap", up="oak_floor")
    cubes(k, power_keys, "riveted_copper_panel", up="copper_corner")
    for c in p.cells(bed_keys):
        k.body.px(c, 0, 0, 0, 16, 10, 16, {"side": "oak_frame_with_iron_strap", "up": "iron_strap_grid"})
        k.body.px(c, 0, 10, 2, 16, 12, 4, "banded_hoop")   # rollers
        k.body.px(c, 0, 10, 12, 16, 12, 14, "banded_hoop")
    for c in p.cells("T"):
        k.body.table(c, "painted_plank", "oak_frame_with_iron_strap")
    sx, sy, sz = p.ctrl
    k.body.px(p.ctrl, 0, 0, 0, 16, 9, 16, {"side": "oak_frame_with_iron_strap", "up": "oak_floor"})
    k.body.px(p.ctrl, 6, 9, 1, 7, 13, 15, "iron_hatch")
    k.body.px(p.ctrl, 9, 9, 1, 10, 13, 15, "iron_hatch")
    blade = k.signature("blade", (sx + 0.5, sy + 0.75, sz + 0.5), "x", "spin")
    blade.px(p.ctrl, 7.5, 5, 1, 8.5, 19, 15, "gear_window")
    bed = p.cells(bed_keys)[-1]
    stock = k.dressing("stock", when=["working"])   # the piece on the bed, going to the blade
    stock.px(bed, 3, 12, 4, 16, 17, 12, stock_tile)
    return k


def machine_shop(p: Pattern) -> Look:
    """The machine shop (#2337): a bar rack, a lathe and two parts bins in a row on a frame, the chuck turning."""
    k = Look(p, "mill")
    cubes(k, "FP", "iron_hatch", up="iron_strap_grid")
    cubes(k, "E", "riveted_copper_panel", up="copper_corner")
    for c in p.cells("B"):   # the rack: a bench with two cradles for bar
        k.body.px(c, 0, 0, 0, 16, 9, 16, {"side": "oak_frame_with_iron_strap", "up": "iron_strap_grid"})
        k.body.px(c, 2, 9, 3, 4, 13, 13, "banded_hoop")
        k.body.px(c, 12, 9, 3, 14, 13, 13, "banded_hoop")
    for c in p.cells("T"):   # the bins: open boxes
        k.body.px(c, 0, 0, 0, 16, 2, 16, "oak_floor")
        k.body.px(c, 0, 2, 0, 16, 11, 2, "painted_plank")
        k.body.px(c, 0, 2, 14, 16, 11, 16, "painted_plank")
        k.body.px(c, 0, 2, 2, 2, 11, 14, "painted_plank")
        k.body.px(c, 14, 2, 2, 16, 11, 14, "painted_plank")
    sx, sy, sz = p.ctrl
    k.body.px(p.ctrl, 0, 0, 0, 16, 8, 16, {"side": "iron_hatch", "up": "iron_strap_grid"})   # the lathe bed
    k.body.px(p.ctrl, 0, 8, 4, 5, 16, 12, "riveted_copper_panel")   # the headstock
    k.body.px(p.ctrl, 13, 8, 6, 16, 13, 10, "iron_hatch")   # the tailstock
    k.body.px(p.ctrl, 8, 8, 2, 11, 10, 14, "brass_fitting")   # the tool carriage
    chuck = k.signature("chuck", (sx + 0.375, sy + 0.75, sz + 0.5), "x", "spin")
    chuck.px(p.ctrl, 5, 9, 5, 7, 15, 11, "gear_window")
    chuck.px(p.ctrl, 5.5, 11, 3.5, 6.5, 13, 12.5, "brass_fitting")
    bar = k.dressing("stock", when=["working"])   # the bar in the chuck, under the tool
    bar.px(p.ctrl, 7, 11, 7, 13, 13, 9, "iron_strap_grid")
    rack = p.cells("B")[-1]
    bar.px(rack, 1, 13, 5, 15, 15, 8, "iron_strap_grid")   # and bars waiting on the rack
    bar.px(rack, 1, 13, 9, 15, 15, 12, "iron_strap_grid")
    return k


def biogas_digester(p: Pattern) -> Look:
    k = Look(p, "mill")
    for c in p.cells("CV"):
        tex = {"side": "banded_hoop" if c[1] in (0, 2) else "riveted_copper_panel", "up": "copper_corner"}
        if p.key(c) in p.plate_keys:
            tex["south"] = MILL_PLATE
        k.body.cube(c, **tex)
    crank = k.signature("crank", (-0.0625, 1.5, 1.5), "x", "spin")
    crank.box(-0.125, 1.4375, 1.1875, -0.0625, 1.5625, 1.8125, "brass_fitting")
    crank.box(-0.125, 1.1875, 1.4375, -0.0625, 1.8125, 1.5625, "brass_fitting")
    crank.box(-0.3125, 1.75, 1.46875, -0.125, 1.8125, 1.53125, "copper_pipe")
    k.body.box(-0.0625, 1.4375, 1.4375, 0, 1.5625, 1.5625, "copper_pipe")
    k.body.box(3, 0.5, 1.375, 3.0625, 3.5, 1.4375, "copper_pipe")   # the sight tube up the east side
    k.body.box(3, 0.5, 1.5625, 3.0625, 3.5, 1.625, "copper_pipe")
    load = k.dressing("load", level="load", of=64, base=0.5)
    load.box(3, 0.5, 1.4375, 3.05, 3.5, 1.5625, "oak_floor")
    return k


def field_gantry(p: Pattern) -> Look:
    k = Look(p, "foundry")
    cubes(k, "S", "cast_iron_panel", up="chequer_plate")
    for c in p.cells("R"):   # a girder rail down each side
        k.body.px(c, 4, 0, 0, 12, 3, 16, "steel_plate")
        k.body.px(c, 7, 3, 0, 9, 13, 16, "rust_weld")
        k.body.px(c, 4, 13, 0, 12, 16, 16, "steel_plate")
    fence = set(p.cells("FRKCB"))
    for c in p.cells("F"):
        k.body.bars(c, "steel_grille", fence)
    cubes(k, "C", "steel_hatch", up="chequer_plate")
    cx, cy, cz = p.ctrl
    k.body.px((cx, cy + 1, cz), 2, 0, 5, 4, 8, 11, "steel_plate")   # the winch's cheeks on the head
    k.body.px((cx, cy + 1, cz), 12, 0, 5, 14, 8, 11, "steel_plate")
    winch = k.signature("winch", (cx + 0.5, cy + 1.3125, cz + 0.5), "x", "spin")
    winch.px((cx, cy + 1, cz), 4, 2, 5, 12, 8, 11, "pipe_run")
    winch.px((cx, cy + 1, cz), 3.5, 1, 4, 4.5, 9, 12, "bolted_flange")
    winch.px((cx, cy + 1, cz), 11.5, 1, 4, 12.5, 9, 12, "bolted_flange")
    z = p.d - 2   # the carriage stands over the row nearest the head and runs back, one row a step
    carriage = k.dressing("carriage", slide="row", axis="z", step=-16)
    carriage.box(0.125, 2, z + 0.1875, p.w - 0.125, 2.25, z + 0.8125, {"side": "hazard_stripe", "up": "chequer_plate", "down": "steel_plate"})
    for x in (0, p.w - 1):
        carriage.box(x + 0.25, 2, z + 0.0625, x + 0.75, 2.375, z + 0.9375, "steel_plate")
    mid = p.w / 2
    carriage.box(mid - 0.25, 1.5, z + 0.25, mid + 0.25, 2, z + 0.75, "steel_hatch")
    carriage.box(mid - 0.125, 1.125, z + 0.375, mid + 0.125, 1.5, z + 0.625, "pipe_run")
    return k


def reclaimer(p: Pattern) -> Look:
    k = Look(p, "star")
    cubes(k, "S", "dark_ceramic", up="ceramic_tile")
    k.body.cage(*p.span("T"), "crystal_lattice")   # the settling tank: a lattice frame, the sludge standing in it
    cubes(k, "D", "dark_ceramic", up="gilt_conduit")
    cubes(k, "FV", "white_ceramic_panel", up="ceramic_tile")
    m = p.cells("M")[0]
    k.body.px(m, 1, 12, 1, 15, 16, 15, {"side": "white_ceramic_panel", "up": "ceramic_tile", "down": "dark_ceramic"})
    k.body.px(m, 1, 0, 1, 3, 12, 3, "gilt_conduit")
    k.body.px(m, 13, 0, 13, 15, 12, 15, "gilt_conduit")
    ram = k.signature("ram", (m[0] + 0.5, m[1] + 0.5, m[2] + 0.5), "y", "slide", -5)
    ram.px(m, 6, 6, 6, 10, 12, 10, "gilt_conduit")
    ram.px(m, 3, 4, 3, 13, 6, 13, "dark_ceramic")
    (x0, y0, z0), (x1, y1, z1) = p.span("T")
    sludge = k.dressing("sludge", level="sludge", of=64, base=y0)
    sludge.box(x0 + 0.125, y0, z0 + 0.125, x1 - 0.125, y1 - 0.125, z1 - 0.125, "dark_ceramic")
    return k


def evaporation_tower(p: Pattern) -> Look:
    k = Look(p, "mill")
    filled = set(p.at) - set(p.cells("A"))
    cubes(k, "B", "iron_strap_grid", up="oak_floor")
    cubes(k, "I", "riveted_copper_panel", south="copper_corner")
    for c in p.cells("G"):
        k.body.glaze(c, "copper_pipe", filled)
    cubes(k, "P", "riveted_copper_panel")
    for c in p.cells("CO"):
        tex = {"side": "riveted_copper_panel", "up": "banded_hoop"}
        if p.key(c) == "O":
            tex["south"] = "copper_corner"
        k.body.cube(c, **tex)
    top = p.h
    k.body.box(1.25, top, 1.25, 1.75, top + 0.25, 1.75, "copper_pipe")   # the steam stack on the cap
    cowl = k.signature("cowl", (1.5, top + 0.375, 1.5), "y", "spin")
    cowl.box(1.0625, top + 0.25, 1.4375, 1.9375, top + 0.5, 1.5625, "brass_fitting")
    cowl.box(1.4375, top + 0.25, 1.0625, 1.5625, top + 0.5, 1.9375, "brass_fitting")
    stages = top - 2
    brine = k.dressing("brine", level="brine.amount", of=16000, base=1)   # the brine standing in the glass stages, lower as it boils
    brine.box(0.1875, 1, 0.1875, 2.8125, 1 + stages, 2.8125, "brass_gauge", skip=("down",))
    return k


def latex_works(p: Pattern) -> Look:
    k = Look(p, "foundry")
    cubes(k, "FV", "cast_iron_panel", up="chequer_plate")
    cubes(k, "E", "cast_iron_panel", south="glass_gauge", up="bolted_flange")
    c = p.ctrl   # the coagulation tank: an open steel trough
    k.body.px(c, 0, 0, 0, 16, 2, 16, "steel_plate")
    k.body.px(c, 0, 2, 0, 16, 14, 2, "steel_plate")
    k.body.px(c, 0, 2, 14, 16, 14, 16, "steel_plate")
    k.body.px(c, 0, 2, 2, 2, 14, 14, "steel_plate")
    k.body.px(c, 14, 2, 2, 16, 14, 14, "steel_plate")
    k.body.px(c, 2, 2, 2, 14, 11, 14, {"up": "steel_grille", "side": "steel_plate"}, skip=("down", "north", "south", "east", "west"))
    (x0, y0, z0), (x1, y1, z1) = p.span("R")
    for x in (x0, x1):   # the drying racks: posts and three rails, two cells high
        for z in (z0, z1):
            k.body.box(x - 0.0625 if x == x1 else x, y0, z - 0.0625 if z == z1 else z, x if x == x1 else x + 0.0625, y1, z if z == z1 else z + 0.0625, "pipe_run")
    for i in range(3):
        zr = z0 + 0.1875 + i * (z1 - z0 - 0.375) / 2
        k.body.box(x0, y1 - 0.125, zr - 0.03125, x1, y1 - 0.0625, zr + 0.03125, "pipe_run")
    d = p.cells("D")[0]
    k.body.px(d, 1, 0, 1, 15, 11, 15, {"side": "cast_iron_panel", "up": "chequer_plate"})
    pr = p.cells("P")[0]
    k.body.px(pr, 0, 10, 0, 16, 16, 16, {"side": "steel_hatch", "up": "bolted_flange", "down": "steel_plate"})
    k.body.px(pr, 0, 0, 0, 2, 10, 2, "pipe_run")
    k.body.px(pr, 14, 0, 0, 16, 10, 2, "pipe_run")
    ram = k.signature("press", (pr[0] + 0.5, pr[1] + 0.5, pr[2] + 0.5), "y", "slide", -6)
    ram.px(pr, 6, 3, 6, 10, 10, 10, "pipe_run")
    ram.px(pr, 2, 1, 2, 14, 3, 14, "steel_plate")
    for suffix, tile, when in (("wet", "steel_plate", ["key:hanging", "until:dry_at"]), ("dry", "rust_weld", ["key:hanging", "!until:dry_at"])):
        sheets = k.dressing(suffix, when=when)   # the batches on the racks: pale while they dry, amber once dry
        for i in range(3):
            zr = z0 + 0.1875 + i * (z1 - z0 - 0.375) / 2
            sheets.box(x0 + 0.125, y0 + 0.25, zr - 0.02, x1 - 0.125, y1 - 0.125, zr + 0.02, tile)
    return k


def teleporter_pad(p: Pattern) -> Look:
    k = Look(p, "star")
    for c in p.cells("F"):
        low = c[1] == 0
        tex = {"side": "dark_ceramic" if low else "gilt_conduit", "up": "ceramic_tile" if low else "dark_ceramic", "down": "dark_ceramic" if low else "glowing_seam"}
        k.body.cube(c, **tex)
    mid = (p.w // 2, 0, p.d // 2)
    for c in p.cells("P"):
        k.body.cube(c, side="white_ceramic_panel", up="crystal_inlay" if c == mid else "ceramic_tile")
    cubes(k, "T", "gilt_conduit", north="ceramic_vent", up="dark_ceramic", down="star_port")
    for c in p.cells("G"):   # a coil pillar: a crystal core in gilt rings
        k.body.post(c, "crystal_lattice", 6)
        for y in (2, 9):
            k.body.px(c, 3, y, 3, 13, y + 2, 13, "gilt_conduit")
    cubes(k, "V", "white_ceramic_panel", up="gilt_corner")
    for c in p.cells("K"):
        k.body.cube(c, side="white_ceramic_panel", up="gilt_corner", south="gold_filigree")
    cx, cz = p.w / 2, p.d / 2
    ring = k.signature("ring", (cx, p.h - 1.125, cz), "y", "spin", cycle=None)
    r = 1.3
    ring.box(cx - r, p.h - 1.1875, cz - r, cx + r, p.h - 1.0625, cz - r + 0.125, "light_panel")
    ring.box(cx - r, p.h - 1.1875, cz + r - 0.125, cx + r, p.h - 1.0625, cz + r, "light_panel")
    ring.box(cx - r, p.h - 1.1875, cz - r + 0.125, cx - r + 0.125, p.h - 1.0625, cz + r - 0.125, "light_panel")
    ring.box(cx + r - 0.125, p.h - 1.1875, cz - r + 0.125, cx + r, p.h - 1.0625, cz + r - 0.125, "light_panel")
    kc = p.cells("K")[0]
    key = k.dressing("key", when=["key:key"], lit=True)   # the key set in the socket
    key.px(kc, 5, 5, 16, 11, 11, 17.5, "crystal_inlay")
    pulse = k.dressing("pulse", when=["working"], lit=True)   # the coils alight on a send
    for c in p.cells("G"):
        pulse.px(c, 4.5, 4, 4.5, 11.5, 9, 11.5, "glowing_seam")
        pulse.px(c, 4.5, 11, 4.5, 11.5, 16, 11.5, "glowing_seam")
    return k


def power_loom(p: Pattern) -> Look:
    k = Look(p, "foundry")
    cubes(k, "H", "cast_iron_panel", south="steel_hatch", up="chequer_plate")
    for c in p.cells("WC"):   # a beam in its cradle: the warp beam west, the cloth beam east
        k.body.px(c, 2, 0, 0, 14, 5, 2, "cast_iron_panel")
        k.body.px(c, 2, 0, 14, 14, 5, 16, "cast_iron_panel")
        k.body.px(c, 4, 5, 0, 12, 13, 16, {"side": "pipe_run", "north": "bolted_flange", "south": "bolted_flange", "up": "pipe_run", "down": "pipe_run"})
    (x0, y0, z0), (x1, y1, z1) = p.span("F")
    k.body.box(x0, y0, z0 + 0.375, x0 + 0.125, y1, z0 + 0.625, "steel_plate")
    k.body.box(x1 - 0.125, y0, z0 + 0.375, x1, y1, z0 + 0.625, "steel_plate")
    k.body.box(x0, y1 - 0.125, z0 + 0.375, x1, y1, z0 + 0.625, "steel_plate", skip=("west", "east"))
    frame = k.signature("heddles", ((x0 + x1) / 2, y0 + 0.5, z0 + 0.5), "y", "slide", -3)
    frame.box(x0 + 0.125, y0 + 0.125, z0 + 0.4375, x1 - 0.125, y1 - 0.1875, z0 + 0.5, "steel_grille")
    frame.box(x0 + 0.125, y0 + 0.0625, z0 + 0.5, x1 - 0.125, y1 - 0.25, z0 + 0.5625, "steel_grille")
    warp = k.dressing("warp", when=["key:loom.count"])   # the warp stretched from beam to beam while yarn is on
    warp.box(x0 + 0.5, y0 - 0.1875, z0 + 0.125, x1 - 0.5, y0 - 0.1575, z0 + 0.875, "steel_grille")
    return k


def great_cauldron(p: Pattern) -> Look:
    k = Look(p, "foundry")
    for c in p.cells("BC"):
        k.body.cube(c, side="cast_iron_panel", up="chequer_plate", south="steel_grille" if c[1] == 0 else "cast_iron_panel")
    g = p.cells("G")
    for c in g:   # the ladle gantry: a post over each wall and a beam across
        k.body.post(c, "pipe_run", 4, 0, 14)
    (x0, y0, z0), (x1, y1, z1) = p.span("GL")
    k.body.box(x0, y0 + 0.875, z0 + 0.375, x1, y1, z0 + 0.625, "steel_plate")
    l = p.cells("L")[0]
    ladle = k.signature("ladle", (l[0] + 0.5, l[1] + 0.875, l[2] + 0.5), "z", "rock", 12)
    ladle.px(l, 7.5, 3, 7.5, 8.5, 14, 8.5, "rust_weld")
    ladle.px(l, 5, 0, 5, 11, 1, 11, "steel_plate")
    ladle.px(l, 5, 1, 5, 11, 4, 6, "steel_plate")
    ladle.px(l, 5, 1, 10, 11, 4, 11, "steel_plate")
    ladle.px(l, 5, 1, 6, 6, 4, 10, "steel_plate")
    ladle.px(l, 10, 1, 6, 11, 4, 10, "steel_plate")
    fire = k.dressing("fire", when=["working"], lit=True)
    for c in p.cells("B"):
        if c[1] == 0:
            fire.px(c, 3, 3, 16, 13, 12, 16.4, "furnace_port")
    k.also("fire", when=["hot"], lit=True)
    return k


def heartblood_circle(p: Pattern) -> Look:
    from heartblood import sculpt
    return sculpt(p, Look(p, "hearth"))


def observatory(p: Pattern) -> Look:
    k = Look(p, "foundry")
    cubes(k, "P", "cast_iron_panel", up="chequer_plate")
    cubes(k, "C", "cast_iron_panel", up="bolted_flange", south="steel_hatch")
    t = p.cells("T")[0]
    k.body.post(t, "pipe_run", 4, 0, 8)   # the telescope's pier
    k.body.px(t, 5, 8, 5, 11, 10, 11, "bolted_flange")
    scope = k.signature("telescope", (t[0] + 0.5, t[1] + 0.6875, t[2] + 0.5), "y", "rock", 25)
    origin = (t[0] + 0.5, t[1] + 0.6875, t[2] + 0.5)
    scope.px(t, 6, 9, -3, 10, 13, 19, {"side": "steel_plate", "north": "glass_gauge", "south": "bolted_flange", "up": "steel_plate", "down": "steel_plate"}, rot=("x", 45, origin))
    o = p.cells("O")[0]   # the orrery: a pin, an arm and two worlds
    k.body.post(o, "pipe_run", 2, 0, 9)
    k.body.px(o, 2, 8, 7.5, 14, 9, 8.5, "rust_weld")
    k.body.px(o, 1, 7, 6.5, 4, 10, 9.5, "bolted_flange")
    k.body.px(o, 12, 7.5, 7, 14, 9.5, 9, "steel_plate")
    k.body.px(o, 6, 9, 6, 10, 13, 10, "hazard_stripe")
    eye = k.dressing("eye", when=["working"], lit=True)   # the eyepiece alight while a working is under way
    eye.px(t, 6.5, 2, 13, 9.5, 5, 15, "glass_gauge")
    return k


def catalytic_plant(p: Pattern) -> Look:
    k = Look(p, "foundry")
    cubes(k, "T", "pipe_run", south="glass_gauge", west="bolted_flange")
    cubes(k, "E", "cast_iron_panel", up="bolted_flange")
    cubes(k, "S", "steel_plate", south="furnace_port")
    cubes(k, "O", "chequer_plate", south="steel_hatch", east="bolted_flange")
    cubes(k, "C", "cast_iron_panel", south="glass_gauge")
    f = p.cells("F")[0]
    k.body.px(f, 0, 0, 0, 16, 9, 16, {"side": "steel_plate", "up": "steel_grille"})
    k.body.px(f, 6, 9, 6, 10, 14, 10, "pipe_run")
    rotor = k.signature("rotor", (f[0] + 0.5, f[1] + 0.75, f[2] + 0.5), "y", "spin")
    rotor.px(f, 1, 11, 7, 15, 13, 9, "hazard_stripe")
    rotor.px(f, 7, 11, 1, 9, 13, 15, "hazard_stripe")
    t = p.cells("T")[0]
    level = k.dressing("carrier", level="carrier.amount", of=16000, base=t[1] + 0.125)
    level.px(t, 6, 2, 16, 10, 14, 16.4, "glass_gauge")
    return k


def dissolving_plant(p: Pattern) -> Look:
    k = Look(p, "star")
    cubes(k, "T", "white_ceramic_panel", up="gilt_conduit")
    cubes(k, "E", "dark_ceramic", south="light_panel", up="gilt_corner")
    cubes(k, "W", "ceramic_tile", south="star_port", up="ceramic_vent")
    k.body.cage(*p.span("C"), "crystal_lattice")   # the crystallizer: a lattice column round a crystal core
    for c in p.cells("C"):
        k.body.post(c, "crystal_inlay", 6)
    w = p.ctrl
    k.body.px((w[0], w[1] + 1, w[2]), 7, 0, 7, 9, 10, 9, "gilt_conduit")
    paddle = k.signature("agitator", (w[0] + 0.5, w[1] + 1.5, w[2] + 0.5), "y", "spin")
    paddle.px((w[0], w[1] + 1, w[2]), 1, 10, 7, 15, 12, 9, "gilt_conduit")
    paddle.px((w[0], w[1] + 1, w[2]), 7, 10, 1, 9, 12, 15, "gilt_conduit")
    t = p.cells("T")[0]
    k.body.px(t, 5, 2, 16, 6, 14, 16.5, "gilt_conduit")
    k.body.px(t, 10, 2, 16, 11, 14, 16.5, "gilt_conduit")
    acid = k.dressing("acid", level="acid.amount", of=8000, base=t[1] + 0.125)
    acid.px(t, 6, 2, 16, 10, 14, 16.4, "glowing_seam")
    glow = k.dressing("glow", when=["working"], lit=True)
    for c in p.cells("C"):
        glow.px(c, 4.5, 1, 4.5, 11.5, 15, 11.5, "crystal_inlay")
    return k


def gas_wash_plant(p: Pattern) -> Look:
    k = Look(p, "foundry")
    cubes(k, "M", "pipe_run", west="bolted_flange", up="steel_plate")
    cubes(k, "E", "cast_iron_panel", south="glass_gauge", up="bolted_flange")
    cubes(k, "D", "cast_iron_panel", south="steel_hatch")
    cubes(k, "X", "cast_iron_panel", up="steel_plate")
    c = p.cells("C")[0]   # the chute: a hopper mouth over a spout
    k.body.px(c, 0, 10, 0, 16, 16, 16, {"side": "steel_plate", "up": "steel_grille", "down": "steel_plate"})
    k.body.px(c, 4, 4, 4, 12, 10, 12, "steel_plate")
    k.body.px(c, 6, 0, 6, 10, 4, 10, "pipe_run")
    x = p.cells("X")[0]
    wheel = k.signature("wheel", (x[0] + 0.5, x[1] + 1.125, x[2] + 0.5), "y", "spin")
    wheel.px((x[0], x[1] + 1, x[2]), 2, 1, 2, 14, 3, 14, {"side": "steel_plate", "up": "bolted_flange", "down": "steel_plate"})
    k.body.px((x[0], x[1] + 1, x[2]), 7, 0, 7, 9, 1, 9, "pipe_run")
    d = p.ctrl
    k.body.px((d[0], d[1] + 1, d[2]), 5, 2, 16, 6, 14, 16.5, "pipe_run")
    k.body.px((d[0], d[1] + 1, d[2]), 10, 2, 16, 11, 14, 16.5, "pipe_run")
    gas = k.dressing("gas", level="gas.amount", of=8000, base=d[1] + 1.125)
    gas.px((d[0], d[1] + 1, d[2]), 6, 2, 16, 10, 14, 16.4, "glass_gauge")
    return k


def bank(p: Pattern) -> Look:
    era = era_of(p.data["upgrades"]["act"])
    k = Look(p, era)
    shell, trim, core = {
        "hearth": ("hb_iron", "hb_bronze", "hb_basalt"),
        "mill": ("iron_strap_grid", "brass_fitting", "riveted_copper_panel"),
        "foundry": ("steel_plate", "bolted_flange", "glass_gauge"),
    }[era]
    for c in p.cells("F"):
        k.body.post(c, shell, 10)
        for y in (0, 13):
            k.body.px(c, 1, y, 1, 15, y+3, 15, trim)
    cubes(k, "C", shell, up=trim)
    if era != "hearth":
        cubes(k, "O", shell, north=core, up=trim)
    for c in p.cells("B"):
        k.body.px(c, 1, 1, 1, 15, 15, 15, core)
        for y in (0, 13):
            k.body.px(c, 0, y, 0, 16, y+3, 16, trim)
    if era == "hearth":
        wheel = k.signature("wheel", (1.5, 1.5, 1.5), "z", "spin")
        for i in range(8):
            angle = math.pi*i/4
            for r in (.32, .64, .96):
                x, y = 1.5+r*math.cos(angle), 1.5+r*math.sin(angle)
                wheel.box(x-.16, y-.16, 1.94, x+.16, y+.16, 2.08, trim)
    else:
        light = k.dressing("charge", when=["key:bank.work"], lit=True)
        for c in p.cells("B"):
            light.px(c, 3, 5, 15, 13, 11, 15.2, "brass_gauge" if era=="mill" else "glass_gauge")
    return k



def fusion_reactor(p: Pattern) -> Look:
    k = Look(p, "star")
    cubes(k, "F", "dark_ceramic", up="gilt_conduit")
    cubes(k, "L", "dark_ceramic", south="star_port", up="gilt_conduit", north="ceramic_vent")
    cubes(k, "T", "white_ceramic_panel", west="ceramic_vent", up="gilt_conduit")
    cubes(k, "O", "white_ceramic_panel", east="light_panel", up="gilt_conduit")
    cx, cz = p.w / 2, p.d / 2
    coil = k.signature("coil", (cx, 0.875, cz), "y", "spin")
    coil.box(cx - 1.4, 0.8125, cz - 0.0625, cx + 1.4, 0.9375, cz + 0.0625, "gilt_conduit")
    coil.box(cx - 0.0625, 0.8125, cz - 1.4, cx + 0.0625, 0.9375, cz + 1.4, "gilt_conduit")
    plasma = k.dressing("plasma", when=["key:lit"], lit=True)   # the plasma ring, while it is lit
    a, b = 0.55, 1.2
    plasma.box(cx - b, 0.3125, cz - b, cx + b, 0.6875, cz - a, "light_panel")
    plasma.box(cx - b, 0.3125, cz + a, cx + b, 0.6875, cz + b, "light_panel")
    plasma.box(cx - b, 0.3125, cz - a, cx - a, 0.6875, cz + a, "light_panel")
    plasma.box(cx + a, 0.3125, cz - a, cx + b, 0.6875, cz + a, "light_panel")
    return k


def daylight_breeder(p: Pattern) -> Look:
    k = Look(p, "star")
    cubes(k, "F", "dark_ceramic", up="gilt_conduit")
    cubes(k, "B", "white_ceramic_panel", south="crystal_inlay", up="ceramic_vent")
    (x0, y0, z0), (x1, y1, z1) = p.span("G")
    for x in (x0, x1 - 0.125):   # the collectors' frame; the slats in it are the signature
        k.body.box(x, y0, z0 + 0.375, x + 0.125, y0 + 0.75, z0 + 0.625, "gilt_conduit")
    slats = k.signature("collectors", ((x0 + x1) / 2, y0 + 0.625, z0 + 0.5), "x", "rock", 18)
    slats.box(x0 + 0.125, y0 + 0.5625, z0, x1 - 0.125, y0 + 0.6875, z1, {"up": "light_panel", "down": "dark_ceramic", "side": "gilt_conduit"})
    b = p.ctrl
    bred = k.dressing("tritium", when=["key:tritium"], lit=True)   # tritium waiting in the blanket
    bred.px(b, 6, 4, 16, 10, 12, 16.5, "glowing_seam")
    return k


def cloning_vat(p: Pattern) -> Look:
    k = Look(p, "star")
    corners = {(x, z) for x in (0, p.w - 1) for z in (0, p.d - 1)}
    for c in p.cells("FPL"):
        tex = {"side": "gilt_corner" if (c[0], c[2]) in corners else "white_ceramic_panel", "up": "ceramic_tile", "down": "ceramic_tile"}
        if p.key(c) in p.plate_keys:
            tex["south"] = STAR_PLATE
        if p.key(c) == "L":
            tex["up"] = "ceramic_vent"
        k.body.cube(c, **tex)
    cubes(k, "R", "white_ceramic_panel", west="crystal_inlay", up="ceramic_tile")
    filled = set(p.at) - set(p.cells("I"))
    for c in p.cells("G"):
        k.body.glaze(c, "crystal_lattice", filled)
    hoop = k.signature("incubator", (1.5, 0.75, 1.5), "y", "slide", 14)
    hoop.box(1.0625, 0.6875, 1.0625, 1.9375, 0.8125, 1.125, "light_panel")
    hoop.box(1.0625, 0.6875, 1.875, 1.9375, 0.8125, 1.9375, "light_panel")
    hoop.box(1.0625, 0.6875, 1.125, 1.125, 0.8125, 1.875, "light_panel")
    hoop.box(1.875, 0.6875, 1.125, 1.9375, 0.8125, 1.875, "light_panel")
    r = p.cells("R")[0]
    sample = k.dressing("sample", when=["key:sample"], lit=True)   # a sample on the gene reader
    sample.px(r, -0.5, 5, 5, 0, 11, 11, "crystal_inlay")
    grown = k.dressing("clone", level="grown", of=12, base=0.125)   # the clone, as tall as it is grown
    grown.box(1.25, 0.125, 1.25, 1.75, 1.75, 1.75, "crystal_inlay")
    return k


def deep_bore(p: Pattern) -> Look:
    k = Look(p, "foundry")
    for c in p.cells("P"):
        k.body.post(c, "steel_plate", 8)
        k.body.px(c, 3, 6, 3, 13, 9, 13, "rust_weld")
    for c in p.cells("C"):
        if c[1] == 0:
            k.body.cube(c, side="cast_iron_panel", up="chequer_plate")
        else:
            k.body.cube(c, side="steel_plate", up="chequer_plate", down="hazard_stripe")
    cubes(k, "T", "steel_plate", up="bolted_flange", down="glass_gauge")
    cubes(k, "V", "steel_hatch")
    h = p.cells("H")[0]
    k.body.px(h, 2, 13, 2, 14, 16, 14, "bolted_flange")   # the head's collar
    head = k.signature("head", (h[0] + 0.5, h[1] + 0.5, h[2] + 0.5), "y", "spin")
    head.px(h, 3, 9, 3, 13, 13, 13, "steel_grille")
    head.px(h, 4.5, 5, 4.5, 11.5, 9, 11.5, "pipe_run")
    head.px(h, 6, 1, 6, 10, 5, 10, "steel_plate")
    head.px(h, 7, -3, 7, 9, 1, 9, "rust_weld")
    l = p.cells("L")[0]
    k.body.px(l, 5, 6, 5, 11, 7, 11, "bolted_flange")
    k.body.px(l, 5, 12, 5, 11, 13, 11, "bolted_flange")
    lens = k.dressing("lens", when=["key:lens"])   # the focusing lens in its ring
    lens.px(l, 5.5, 7, 5.5, 10.5, 12, 10.5, "glass_gauge")
    beam = k.dressing("beam", when=["working"], lit=True)   # the beam down the frame while it bores
    beam.box(l[0] + 0.4375, h[1] + 1, l[2] + 0.4375, l[0] + 0.5625, p.h - 1, l[2] + 0.5625, "hazard_stripe")
    return k


def grand_assembly(p: Pattern) -> Look:
    k = Look(p, "foundry")
    cubes(k, "CE", "steel_plate", up="chequer_plate", south="steel_hatch")
    pr = p.cells("P")[0]
    k.body.px(pr, 0, 11, 2, 16, 16, 14, {"side": "steel_hatch", "up": "bolted_flange", "down": "steel_plate"})
    k.body.px(pr, 0, 0, 6, 2, 11, 10, "pipe_run")
    k.body.px(pr, 14, 0, 6, 16, 11, 10, "pipe_run")
    ram = k.signature("press", (pr[0] + 0.5, pr[1] + 0.5, pr[2] + 0.5), "y", "slide", -5)
    ram.px(pr, 6, 4, 6, 10, 11, 10, "pipe_run")
    ram.px(pr, 3, 2, 3, 13, 4, 13, "steel_plate")
    a = p.cells("A")[0]   # the arm: a pier, a boom toward the table and a grip
    k.body.post(a, "pipe_run", 4, 0, 12)
    k.body.px(a, -4, 12, 6, 10, 15, 10, "steel_plate")
    k.body.px(a, -4, 8, 7, -2, 12, 9, "rust_weld")
    lamp = k.dressing("lamp", when=["working"], lit=True)
    lamp.px(a, 6, 15, 6, 10, 17, 10, "glass_gauge")
    return k


def sintering_furnace(p: Pattern) -> Look:
    k = Look(p, "star")
    cubes(k, "B", "dark_ceramic")
    cubes(k, "H", "dark_ceramic", up="ceramic_vent")
    cubes(k, "F", "white_ceramic_panel", up="ceramic_tile")
    cubes(k, "C", "white_ceramic_panel", south="star_port")
    cubes(k, "G", "white_ceramic_panel", west="ceramic_vent")
    cubes(k, "E", "dark_ceramic", west="light_panel")
    cubes(k, "O", "white_ceramic_panel", east="gold_filigree")
    cubes(k, "A", "gilt_conduit", up="gilt_corner", down="glowing_seam")
    filled = set(p.at)
    for c in p.cells("V"):
        k.body.glaze(c, "crystal_lattice", filled)
    r = p.cells("P")[0]
    ram = k.signature("ram", (r[0] + 0.5, r[1] + 0.5, r[2] + 0.5), "y", "slide", -10)
    ram.px(r, 5, 4, 5, 11, 16, 11, "dark_ceramic")
    ram.px(r, 2, 1, 2, 14, 4, 14, "gilt_conduit")
    (x0, y0, z0), (x1, y1, z1) = p.span("H")
    glow = k.dressing("hearth", when=["working"], lit=True)   # the hearth alight under the press
    glow.box(x0, y1, z0, x1, y1 + 0.04, z1, "light_panel")
    return k


def spring_house(p: Pattern) -> Look:
    k = Look(p, "hearth")
    cubes(k, "W", "stone_footing")
    cubes(k, "S", "stone_footing")
    c = p.ctrl   # the basin: a stone trough, open at the top
    k.body.px(c, 0, 0, 0, 16, 3, 16, "stone_footing", skip=("north", "south", "east", "west"))
    k.body.px(c, 2, 3, 2, 14, 12, 14, {"up": "rawhide_panel"}, skip=("down", "north", "south", "east", "west"))
    s = p.cells("S")[0]
    k.body.px(s, 6, 9, 16, 10, 12, 19, "timber_frame")   # the spout
    for q in p.cells("P"):
        k.body.post(q, "timber_frame", 4)
    for q in p.cells("R"):
        k.body.px(q, 0, 0, 0, 16, 8, 16, {"side": "thatch", "up": "thatch", "down": "plank_deck"})
    top = p.cells("R")[0][1]
    dipper = k.signature("dipper", (c[0] + 0.5, top, c[2] + 0.5), "x", "rock", 10)
    dipper.box(c[0] + 0.46875, top - 0.75, c[2] + 0.46875, c[0] + 0.53125, top, c[2] + 0.53125, "rope_lashing")
    dipper.box(c[0] + 0.3125, top - 1.0625, c[2] + 0.3125, c[0] + 0.6875, top - 0.75, c[2] + 0.6875, "plank_deck")
    ice = k.dressing("ice", when=["key:frozen"])   # the basin iced over in a frost
    ice.px(c, 2, 12, 2, 14, 13, 14, "wattle_and_daub_panel")
    return k


def windmill(p: Pattern) -> Look:
    k = Look(p, "hearth")
    cubes(k, "WP", "stone_footing")
    cubes(k, "CK", "plank_deck", up="thatch")
    for c in p.cells("R"):
        k.body.px(c, 0, 0, 0, 16, 8, 16, "thatch")
        k.body.px(c, 0, 8, 4, 16, 13, 12, "thatch")
    k.keep_signature = True   # the sails are the mill's own model (docs/windmills.md)
    return k


def rbmk(p: Pattern) -> Look:
    """The pit's biological shield: a ceramic curb with a gilt coping and a seam, the console's face in it (#2773)."""
    k = Look(p, "star")
    for c in p.cells("SC"):
        low = c[1] == 0
        tex = {"side": "dark_ceramic" if low else "white_ceramic_panel", "up": "gilt_conduit", "down": "dark_ceramic"}
        if p.key(c) == "C":
            tex["south"] = STAR_PLATE
        k.body.cube(c, **tex)
    cx, cy, cz = p.ctrl
    hot = k.dressing("scram", when=["hot"], lit=True)   # the coping alight when the pit runs hot
    hot.box(0, 2, p.d - 0.125, p.w, 2.03, p.d, "glowing_seam")
    hot.box(0, 2, 0, p.w, 2.03, 0.125, "glowing_seam")
    lamp = k.dressing("lamp", when=["working"], lit=True)   # the console's lamp while the reactor runs
    lamp.px((cx, cy + 1, cz), 6, 4, 16, 10, 8, 16.4, "light_panel")
    return k


# The kiln, bloomery, curing chamber and greenhouse are sculpted in Blender (tools/multiblocks/sculpts/, #2550): this
# tool no longer writes their models, and re-applies their look keys from sculpts/forms.json (SCULPTED) instead.
MACHINES = {
    "grain_silo_": (grain_silo, None), "fish_weir": (fish_weir, None), "milking_parlour": (milking_parlour, None),
    "abattoir": (abattoir, None), "stoneworks_yard": (lambda p: saw_line(p, "B", "", "iron_hatch"), None),
    "lumber_factory": (lambda p: saw_line(p, "D", "E", "oak_frame_with_iron_strap"), None),
    "machine_shop": (machine_shop, None),
    "biogas_digester": (biogas_digester, None), "field_gantry_": (field_gantry, None), "reclaimer": (reclaimer, None),
    "evaporation_tower_": (evaporation_tower, None), "latex_works": (latex_works, None), "teleporter_pad": (teleporter_pad, None),
    "power_loom": (power_loom, None), "great_cauldron": (great_cauldron, None), "observatory": (observatory, None),
    "heartblood_circle": (heartblood_circle, None),
    "catalytic_plant": (catalytic_plant, None),
    "dissolving_plant": (dissolving_plant, None), "gas_wash_plant": (gas_wash_plant, None), "fusion_reactor": (fusion_reactor, None),
    "flywheel_bank": (bank, None), "accumulator_bank": (bank, None), "optical_reservoir": (bank, None),
    "daylight_breeder": (daylight_breeder, None), "cloning_vat": (cloning_vat, None), "deep_bore": (deep_bore, None),
    "grand_assembly": (grand_assembly, None), "sintering_furnace": (sintering_furnace, None), "spring_house": (spring_house, 1),
    "windmill": (windmill, None), "rbmk_": (rbmk, None),
}


def maker(name: str):
    for prefix, entry in MACHINES.items():
        if name == prefix or (prefix.endswith("_") and name.startswith(prefix)):
            return entry
    return None


# ---------------------------------------------------------------------------------------------------------------------

def num(v):
    v = round(v, 4)
    return int(v) if v == int(v) else v


def with_panel(p: Pattern, look: Look):
    """A square on an exposed south face. Coordinates are pixels from the
    controller so each size uses the same drawing. Leave moving groups, active
    overlays, geometry used by the clearance test and the original scale intact.
    """
    family = p.form.get("group", p.name)
    if family not in PANELS:
        return look.body
    tile = WORKING_PARTS.get(family, {}).get("id", "face_" + family)
    x, y, z, width = PANELS[family]
    cx, cy, cz = p.ctrl
    # Plates must touch the actual frame. Fail if a redraw leaves one floating.
    a, b, front = cx + x / 16, cy + y / 16, cz + z / 16
    if width <= 0 or not any(
            abs(box[5] - front) < .0001 and box[0] <= a + .0001 and box[1] <= b + .0001
            and box[3] >= a + width / 16 - .0001 and box[4] >= b + width / 16 - .0001
            and "south" not in box[8] for box in look.body.all_boxes()):
        raise ValueError("check front panel support on " + p.name)
    body = copy(look.body)
    body.boxes = list(look.body.boxes)
    body.px(p.ctrl, x, y, z, x + width, y + width, z + .16, Inlay(tile, tile), skip=("north",))
    return body


def build(p: Pattern, look: Look, res: Path):
    """The model files (path -> text) and the form block's look keys for one machine."""
    import architecture
    look = architecture.detailed(p, look)
    ns, name = p.namespace, p.name
    files: dict[Path, str] = {}
    folder = res / f"assets/{ns}/models/formed"
    shapes = [look.body] + [s for _, s, _ in look.dress]
    lo = tuple(min(s.bounds()[0][i] for s in shapes) for i in range(3))
    hi = tuple(max(s.bounds()[1][i] for s in shapes) for i in range(3))
    centre = tuple((lo[i] + hi[i]) / 2 for i in range(3))
    scale = max(1.0, math.ceil(max(hi[i] - lo[i] for i in range(3)) / 3 * 10000) / 10000)
    if getattr(look, 'keep_transform', False):
        frame = p.form["body"]
        scale = frame["scale"]
        centre = tuple(v + d / 16 for v, d in zip(p.ctrl, frame["at"], strict=True))
    space = Space(centre, scale)
    what = name.replace("_", " ")
    files[folder / f"{name}.json"] = model_json(with_panel(p, look), space, look.era,
        f"The formed {what}'s still body, in the {look.era} sheet. Written by tools/multiblocks/formed_models.py from the definition's "
        f"pattern; authored about its own centre and drawn at scale {num(scale)} (FormLook.Body). Do not edit by hand.")
    cx, cy, cz = p.ctrl
    keys: dict[str, object] = {"model": f"{ns}:formed/{name}",
                               "body": {"scale": num(scale), "at": [num((centre[0] - cx) * 16), num((centre[1] - cy) * 16), num((centre[2] - cz) * 16)]}}
    if look.sig:
        part, shape, pivot, axis, motion, swing, cycle = look.sig
        slo, shi = shape.bounds()
        reach = max(max(pivot[i] - slo[i], shi[i] - pivot[i]) for i in range(3))
        ss = max(1.0, math.ceil(reach * 2 / 3 * 10000) / 10000)
        files[folder / f"{name}_{part}.json"] = model_json(shape, Space(pivot, ss), look.era,
            f"The formed {what}'s {part}, its signature part: authored about its pin and drawn at scale {num(ss)} "
            f"(FormLook.Signature). Written by tools/multiblocks/formed_models.py. Do not edit by hand.")
        sig = {"part": part, "model": f"{ns}:formed/{name}_{part}",
               "pivot": [num((pivot[0] - cx) * 16), num((pivot[1] - cy) * 16), num((pivot[2] - cz) * 16)], "axis": axis, "motion": motion}
        if swing:
            sig["swing"] = swing
        if cycle:
            sig["cycle"] = cycle
        sig["scale"] = num(ss)
        keys["signature"] = sig
    dress = []
    for suffix, shape, opts in look.dress:
        path = folder / f"{name}_{suffix}.json"
        if path not in files:
            files[path] = model_json(shape, space, look.era,
                f"The formed {what}'s {suffix}: state on its body, in the body's space (FormLook.Dress). "
                f"Written by tools/multiblocks/formed_models.py. Do not edit by hand.")
        entry: dict[str, object] = {"model": f"{ns}:formed/{name}_{suffix}"}
        if opts.get("when"):
            entry["when"] = opts["when"]
        if "level" in opts:
            entry.update(level=opts["level"], of=opts["of"], base=num((opts["base"] - cy) * 16))
        if "slide" in opts:
            entry.update(slide=opts["slide"], axis=opts["axis"], step=opts["step"])
        if opts.get("lit"):
            entry["lit"] = True
        dress.append(entry)
    if dress:
        keys["dress"] = dress
    if look.body.tile or look.architecture:
        from stock_materials import stock, swatch
        colours = stock(look.era)
        for path, text in files.items():
            for source, code in STOCK[look.era].items():
                text = text.replace(f'/{source}"', f'/{swatch(code, colours[code])}"')
            files[path] = compact_model(text) if look.architecture else text
    return files, keys


def rewrite(text: str, keys: dict, act) -> str:
    """The definition's text with the look keys at the head of its form block (and a top-level act where it had none)."""
    lines = text.split("\n")
    at = next(i for i, l in enumerate(lines) if re.match(r'\s*"form": \{', l))
    indent = re.match(r"\s*", lines[at]).group(0) + "  "
    head, tail = lines[at].split('"form": {', 1)
    out = lines[:at] + [head + '"form": {']
    rest = ([indent + tail.strip()] if tail.strip() else []) + lines[at + 1:]
    kept, depth, i = [], 0, 0
    while i < len(rest):   # drop the look keys already there (ours, one a line or one a block)
        m = re.match(r'\s*"(\w+)":', rest[i])
        if depth == 0 and m and m.group(1) in keys:
            opens = rest[i].count("{") + rest[i].count("[") - rest[i].count("}") - rest[i].count("]")
            while opens > 0:
                i += 1
                opens += rest[i].count("{") + rest[i].count("[") - rest[i].count("}") - rest[i].count("]")
            i += 1
            continue
        kept.append(rest[i])
        if rest[i].strip().startswith("}") and depth == 0:
            kept += rest[i + 1:]
            break
        i += 1
    for key, value in keys.items():
        out.append(f'{indent}"{key}": {json.dumps(value)},')
    out += kept
    text = "\n".join(out)
    if act is not None and find_act(json.loads(text)) is None:
        text = re.sub(r'(\n\s*)("controller":)', lambda m: f'{m.group(1)}"act": {act},{m.group(1)}{m.group(2)}', text, count=1)
    json.loads(text)
    return text


def targets():
    for res, ns in ((CORE, "exile_core"), (HBM, "hbm")):
        for path in sorted((res / f"data/{ns}/exile/multiblocks").glob("*.json")):
            data = json.loads(path.read_text())
            entry = maker(path.stem)
            if entry and "form" in data:
                yield res, ns, path, data, entry


SCULPTED = Path(__file__).resolve().parent / "sculpts/forms.json"


def plan():
    """Every file this tool owns, as path -> text (and the sculpted machines' definitions, their keys re-applied)."""
    out: dict[Path, str] = {}
    looks = json.loads(SCULPTED.read_text()) if SCULPTED.exists() else {}
    for name, look in looks.items():
        path = CORE / f"data/exile_core/exile/multiblocks/{name}.json"
        if path.exists():
            out[path] = rewrite(path.read_text(), look["keys"], look["act"])
    for res, ns, path, data, (make, act) in targets():
        p = Pattern(path.stem, data, ns)
        look = make(p)
        import architecture
        architecture.apply(p, look)
        files, keys = build(p, look, res)
        if look.keep_signature:
            keys.pop("signature", None)
        out.update(files)
        out[path] = rewrite(path.read_text(), keys, act)
    return out


def apply() -> int:
    changed = 0
    for path, text in plan().items():
        if not path.exists() or path.read_text() != text:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text)
            changed += 1
    return changed


def preview(folder: Path) -> None:
    """A rough three-quarter picture of each body and its parts, flat colour by tile: enough to judge a shape."""
    from PIL import Image, ImageDraw
    folder.mkdir(parents=True, exist_ok=True)
    tint: dict[str, tuple] = {}

    def colour(era, tile):
        key = f"{era}/{tile}"
        if key not in tint:
            im = Image.open(CORE / f"assets/exile_core/textures/formed/{key}.png").convert("RGB").resize((1, 1), Image.BOX)
            tint[key] = im.getpixel((0, 0))
        return tint[key]

    for res, ns, path, data, (make, _) in targets():
        p = Pattern(path.stem, data, ns)
        look = make(p)
        import architecture
        architecture.apply(p, look)
        boxes = [(b, 0) for b in look.body.all_boxes()]
        if look.sig:
            boxes += [(b, 1) for b in look.sig[1].all_boxes()]
        for _, shape, _ in look.dress:
            boxes += [(b, 2) for b in shape.all_boxes()]
        u = 22

        def pt(x, y, z):
            return ((x - z) * u * 0.87 + 420, (x + z) * u * 0.5 - y * u + 60 + p.h * u)

        im = Image.new("RGB", (900, 760), (30, 32, 36))
        d = ImageDraw.Draw(im)
        for (x0, y0, z0, x1, y1, z1, tex, rot, skip), kind in sorted(boxes, key=lambda b: (b[0][0] + b[0][3]) / 2 + (b[0][2] + b[0][5]) / 2 + (b[0][1] + b[0][4]) / 2 * 1.01):
            top, south, east = (colour(look.era, tex_of(tex, f)) for f in ("up", "south", "east"))
            edge = (255, 80, 80) if kind == 1 else (255, 220, 60) if kind == 2 else None
            d.polygon([pt(x0, y1, z0), pt(x1, y1, z0), pt(x1, y1, z1), pt(x0, y1, z1)], fill=top, outline=edge)
            d.polygon([pt(x0, y0, z1), pt(x1, y0, z1), pt(x1, y1, z1), pt(x0, y1, z1)], fill=tuple(int(v * 0.8) for v in south), outline=edge)
            d.polygon([pt(x1, y0, z0), pt(x1, y0, z1), pt(x1, y1, z1), pt(x1, y1, z0)], fill=tuple(int(v * 0.62) for v in east), outline=edge)
        d.text((8, 8), f"{path.stem} ({look.era}); red: signature, yellow: dressings", fill="white")
        im.save(folder / f"{path.stem}.png")


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--preview", type=Path)
    args = ap.parse_args()
    if args.preview:
        preview(args.preview)
        return
    if args.check:
        import construction
        files = plan()
        # The shipped bindings must agree with hand-built and sculpted models too.
        files[construction.TARGET] = construction.plan()
        stale = [p for p, text in files.items() if not p.exists() or p.read_text() != text]
        for p in stale:
            print(f"out of date: {p.relative_to(ROOT)}")
        sys.exit(1 if stale else 0)
    print(f"formed models: {apply()} files written")


if __name__ == "__main__":
    main()
