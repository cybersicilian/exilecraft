"""Sculpts: a large block model (a machine, a monument) modelled in Blender at true size, judged from a render and
exported as Minecraft block-model JSON drawn at scale. General, no pack names.

A `Part` is boxes in blocks (one block = 16 texels = 1 Blender metre), each with a texture per face and at most one
turn about one axis by the game's angles (-45, -22.5, 22.5, 45). Its elements are cut so every face takes its tile at
16 texels a block: a straight box at the block grid (so neighbours' grain lines up), a turned box into block-long
pieces along its own length, turned about the same origin. `build` makes a part a mesh in Blender (block_model's
meshes, one loose part per element) and `export` reads it back through block_export, so whatever the mesh holds,
scripted or hand-edited in Blender, is what the JSON gets. A model's elements must lie within -16..32 texels, so
`Frame` shrinks a part about a centre by a scale that the game undoes when it draws the model (a frame wider than
three blocks); UVs keep their true size, so a scaled model keeps the sheet's grain.

    import sculpt
    body = sculpt.Part("kiln")
    body.box((0, 0, 0), (3, 1, 3), {"side": "mymod:brick", "up": "mymod:soot"})
    body.box((1, 1, 1), (2, 3, 2), "mymod:brick", turn=("y", 45, (1.5, 0, 1.5)))
    frame = sculpt.Frame.fit([body])                    # centre and scale that hold the part in -16..32
    obj = sculpt.build(body, roots, collection)         # in Blender
    data = sculpt.export(obj, roots, frame)             # {"textures": ..., "elements": ...}
    sculpt.render([obj], Path("/tmp/kiln.png"))

The authoring half (Part, Frame, elements) needs no Blender and can be tested alone.
"""
from __future__ import annotations

import math
import sys
from dataclasses import dataclass, field
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import block_export as be  # noqa: E402
import block_model as bm  # noqa: E402

Vec3 = tuple[float, float, float]
Tex = str | dict[str, str]          # one texture ref, or face -> ref ("side" for the four sides)
Turn = tuple[str, float, Vec3]      # axis, angle in degrees, origin in blocks
FACES = ("north", "south", "west", "east", "up", "down")
ANGLES = (-45.0, -22.5, 22.5, 45.0)
EPS = 1e-6


def face_tex(tex: Tex, face: str) -> str | None:
    if isinstance(tex, str):
        return tex
    if face in tex:
        return tex[face]
    return tex.get("side") if face not in ("up", "down") else tex.get("side", tex.get("all"))


@dataclass
class Box:
    lo: Vec3
    hi: Vec3
    tex: Tex
    turn: Turn | None = None
    skip: tuple[str, ...] = ()


@dataclass
class Part:
    name: str
    boxes: list[Box] = field(default_factory=list)

    def box(self, lo: Vec3, hi: Vec3, tex: Tex, turn: Turn | None = None, skip: tuple[str, ...] = ()) -> Part:
        lo, hi = tuple(min(a, b) for a, b in zip(lo, hi)), tuple(max(a, b) for a, b in zip(lo, hi))
        if min(hi[i] - lo[i] for i in range(3)) < EPS:
            raise ValueError(f"{self.name}: empty box {lo} {hi}")
        if turn and (turn[0] not in "xyz" or turn[1] not in ANGLES):
            raise ValueError(f"{self.name}: the game turns an element about x, y or z by {ANGLES}, not {turn[:2]}")
        self.boxes.append(Box(lo, hi, tex, turn, tuple(skip)))
        return self

    def px(self, cell: Vec3, lo: Vec3, hi: Vec3, tex: Tex, turn: Turn | None = None, skip: tuple[str, ...] = ()) -> Part:
        """A box in a cell, in texels from the cell's corner (a turn's origin too)."""
        at = lambda p: tuple(cell[i] + p[i] / 16 for i in range(3))
        return self.box(at(lo), at(hi), tex, (turn[0], turn[1], at(turn[2])) if turn else None, skip)

    def corners(self) -> list[Vec3]:
        """Every corner of every box where it stands (turned boxes turned)."""
        out = []
        for b in self.boxes:
            for x in (b.lo[0], b.hi[0]):
                for y in (b.lo[1], b.hi[1]):
                    for z in (b.lo[2], b.hi[2]):
                        out.append(_turned((x, y, z), b.turn) if b.turn else (x, y, z))
        return out

    def elements(self) -> list[dict]:
        """Elements in texels at true size (block_model's form), each face's texture a full ref."""
        out = []
        for b in self.boxes:
            straight = b.turn is None
            spans = [_cuts(b.lo[i], b.hi[i], straight) for i in range(3)]
            for x0, x1 in spans[0]:
                for y0, y1 in spans[1]:
                    for z0, z1 in spans[2]:
                        lo, hi = (x0, y0, z0), (x1, y1, z1)
                        edge = {"west": x0 == b.lo[0], "east": x1 == b.hi[0], "down": y0 == b.lo[1],
                                "up": y1 == b.hi[1], "north": z0 == b.lo[2], "south": z1 == b.hi[2]}
                        faces = {}
                        for f in FACES:
                            ref = face_tex(b.tex, f)
                            if edge[f] and f not in b.skip and ref:
                                faces[f] = {"uv": _uv(lo, hi, straight, f), "texture": ref}
                        if not faces:
                            continue
                        el = {"from": [c * 16 for c in lo], "to": [c * 16 for c in hi], "faces": faces}
                        if b.turn:
                            el["rotation"] = {"axis": b.turn[0], "angle": b.turn[1], "origin": [c * 16 for c in b.turn[2]]}
                        out.append(el)
        return out


def octagon(part: Part, cx: float, cz: float, ax: float, az: float, c: float, y0: float, y1: float, tex: Tex,
            hole: tuple[float, float] | None = None, inside: bool = True) -> Part:
    """An upright octagonal prism about (cx, cz): half-widths ax, az, corners cut by c (as a cell's diagonal is,
    c = 1), solid or round a rectangular `hole` of half-widths (hx, hz). The cut corners are slabs turned 45 degrees,
    as deep as the corner allows, so the ring is closed seen from outside. `inside=False` leaves out the faces into the
    hole (a band round a wall, a course whose hole the next one covers)."""
    if hole is None:
        part.box((cx - ax, y0, cz - az + c), (cx + ax, y1, cz + az - c), tex)
        for s in (-1, 1):
            part.box((cx - ax + c, y0, cz + s * az), (cx + ax - c, y1, cz + s * (az - c)), tex)
        deep = c / math.sqrt(2)
    else:
        hx, hz = hole
        for s in (-1, 1):
            part.box((cx - ax + c, y0, cz + s * az), (cx + ax - c, y1, cz + s * hz), tex,
                     skip=() if inside else ("south" if s < 0 else "north",))
            part.box((cx + s * ax, y0, cz - az + c), (cx + s * hx, y1, cz + az - c), tex,
                     skip=() if inside else ("east" if s < 0 else "west",))
        deep = min(c / math.sqrt(2), (ax - hx - c + az - hz) / math.sqrt(2))
    if c <= EPS or deep <= EPS:
        return part
    for sx in (-1, 1):
        for sz in (-1, 1):
            mx, mz = cx + sx * (ax - c / 2), cz + sz * (az - c / 2)   # the cut's middle
            qx, qz = mx - sx * deep / 2 / math.sqrt(2), mz - sz * deep / 2 / math.sqrt(2)
            half = c / math.sqrt(2)
            part.box((qx - half, y0, qz - deep / 2), (qx + half, y1, qz + deep / 2), tex,
                     turn=("y", 45.0 if sx * sz > 0 else -45.0, (qx, y0, qz)))
    return part


def _cuts(a0: float, a1: float, straight: bool) -> list[tuple[float, float]]:
    """A box's span cut at the block grid (straight) or into equal pieces no longer than a block (turned)."""
    if not straight:
        n = max(1, math.ceil(a1 - a0 - EPS))
        return [(a0 + (a1 - a0) * i / n, a0 + (a1 - a0) * (i + 1) / n) for i in range(n)]
    out, a = [], a0
    while a < a1 - EPS:
        b = min(a1, math.floor(a + EPS) + 1)
        out.append((a, b))
        a = b
    return out


def _uv(lo: Vec3, hi: Vec3, straight: bool, face: str) -> list[float]:
    """The face's UV at 16 texels a block: from the block grid (straight) or the piece's own start (turned)."""
    base = [math.floor(lo[i] + EPS) if straight else lo[i] for i in range(3)]
    f = [round((lo[i] - base[i]) * 16, 4) for i in range(3)]
    t = [round((hi[i] - base[i]) * 16, 4) for i in range(3)]
    return bm.default_uv(f, t, face)


def _turned(p: Vec3, turn: Turn) -> Vec3:
    axis, angle, origin = turn
    return bm.rotated(p, {"axis": axis, "angle": angle, "origin": origin})


@dataclass(frozen=True)
class Frame:
    """Where a model's (8, 8, 8) stands, in blocks, and the scale it is drawn at."""
    centre: Vec3
    scale: float

    @staticmethod
    def fit(parts: list[Part], about: Vec3 | None = None, reach: float = 1.5) -> Frame:
        """The frame that holds these parts within -16..32 texels: about their middle (or a pin), scale >= 1."""
        pts = [p for part in parts for p in part.corners()]
        lo = tuple(min(p[i] for p in pts) for i in range(3))
        hi = tuple(max(p[i] for p in pts) for i in range(3))
        centre = about or tuple((lo[i] + hi[i]) / 2 for i in range(3))
        far = max(max(centre[i] - lo[i], hi[i] - centre[i]) for i in range(3))
        return Frame(centre, max(1.0, math.ceil(far / reach * 10000) / 10000))

    def texel(self, p: Vec3) -> Vec3:
        """A true-size point in texels as the scaled model holds it."""
        return tuple(8 + (p[i] - self.centre[i] * 16) / self.scale for i in range(3))


# ---- Blender ---------------------------------------------------------------------------------------------------------

def build(part: Part, roots: bm.Roots, collection, parent=None):
    """The part as one mesh object in the collection (one loose part per element), parented to `parent`."""
    obj = bm.build(part.name, {"textures": {}, "elements": part.elements()}, roots, collection)
    obj.parent = parent
    return obj


def export(obj, roots: bm.Roots, frame: Frame, origin=None) -> dict:
    """The object's boxes as a model, scaled into its frame: {"textures": {"particle": ..., key: ref}, "elements": [...]}.
    `origin` is the object the part's coordinates are about (default its parent, else the world)."""
    boxes = be.read(obj, roots, origin)
    scaled = [[([frame.texel(c) for c in corners], uvs, ref) for corners, uvs, ref in box] for box in boxes]
    data = be.model(scaled, particle="")
    textures = {k: v for k, v in data["textures"].items() if k != "particle"}
    data["textures"] = {"particle": next(iter(textures.values()), ""), **textures}
    for el in data["elements"]:
        for c in el["from"] + el["to"]:
            if c < -16 - 1e-3 or c > 32 + 1e-3:
                raise ValueError(f"{obj.name}: element outside a model's bounds -16..32: {el['from']} {el['to']}")
    return {"textures": data["textures"], "elements": data["elements"]}


def collection(name: str):
    """A fresh collection of that name in the scene (its old objects removed; nothing else touched)."""
    import bpy
    col = bpy.data.collections.get(name)
    if col is None:
        col = bpy.data.collections.new(name)
        bpy.context.scene.collection.children.link(col)
    for obj in list(col.objects):
        data = obj.data
        bpy.data.objects.remove(obj)
        if data is not None and data.users == 0:
            bpy.data.meshes.remove(data)
    return col


def render(objects: list, path: Path, size: int = 720, yaw: float = 35.0, pitch: float = 28.0) -> Path:
    """A three-quarter orthographic picture of the objects from the south-east (yaw turns it), textured and
    nearest-pixel, to judge a sculpt by. Hides every other mesh while it renders."""
    import bpy
    from mathutils import Euler, Vector
    scene = bpy.context.scene
    shown = {o.name for o in objects}
    hidden = [o for o in scene.objects if o.name not in shown and o.type == "MESH" and not o.hide_render]
    for o in hidden:
        o.hide_render = True
    pts = [o.matrix_world @ Vector(c) for o in objects for c in o.bound_box]
    lo = Vector(tuple(min(p[i] for p in pts) for i in range(3)))
    hi = Vector(tuple(max(p[i] for p in pts) for i in range(3)))
    mid, span = (lo + hi) / 2, max((hi - lo).length, 1.0)
    cam_data = bpy.data.cameras.get("sculpt_cam") or bpy.data.cameras.new("sculpt_cam")
    cam_data.type, cam_data.ortho_scale = "ORTHO", span * 1.05
    cam = bpy.data.objects.get("sculpt_cam") or bpy.data.objects.new("sculpt_cam", cam_data)
    if cam.name not in scene.objects:
        scene.collection.objects.link(cam)
    rot = Euler((math.radians(90 - pitch), 0, math.radians(yaw)))
    cam.rotation_euler = rot
    cam.location = mid + rot.to_matrix() @ Vector((0, 0, span * 2))
    cam_data.clip_end = span * 6
    scene.camera = cam
    try:
        scene.render.engine = "BLENDER_WORKBENCH"
        shading = scene.display.shading
        shading.light, shading.color_type = "STUDIO", "TEXTURE"
        shading.show_shadows, shading.show_cavity = True, True
    except TypeError:
        scene.render.engine = "BLENDER_EEVEE"
    scene.render.resolution_x = scene.render.resolution_y = size
    scene.render.film_transparent = False
    scene.render.filepath = str(path)
    world = scene.world or bpy.data.worlds.new("sculpt_world")
    scene.world = world
    world.color = (0.12, 0.13, 0.15)
    bpy.ops.render.render(write_still=True)
    for o in hidden:
        o.hide_render = False
    return path
