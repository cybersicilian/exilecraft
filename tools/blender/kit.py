"""An architectural kit for Blender: walls, gables, lean-tos, columns, drums, domes, arches, cones, as plain meshes.

General, no pack names. Runs inside Blender (bpy). One Blender unit is one block, Z up; a model built from it is
exported to GLB (`export`) and turned into blocks by tools/structures/mesh_to_blocks.py (glTF's Y up and +Z south:
Blender's -Y is the model's south). Every part takes a material made by `mat(name, "#rrggbb")`, whose colour picks
the palette family when converted, so name materials by what they stand for (white, gilt, glass).

    import kit
    k = kit.Kit("basilica")                       # parts go into a fresh collection of that name
    white = k.mat("white", "#ebe5de")
    k.box((-12, -40, 4), (12, 6, 30), white)
    k.gable((-12, -40), (12, 6), 30, 40, "y", white)
    k.export(Path(".../basilica.glb"))
"""
from __future__ import annotations

import math
from pathlib import Path

import bmesh
import bpy

Vec2 = tuple[float, float]
Vec3 = tuple[float, float, float]


class Kit:
    def __init__(self, name: str) -> None:
        old = bpy.data.collections.get(name)
        if old:
            for obj in list(old.objects):
                mesh = obj.data
                bpy.data.objects.remove(obj, do_unlink=True)
                if mesh is not None and mesh.users == 0:
                    bpy.data.meshes.remove(mesh)
            bpy.data.collections.remove(old)
        self.coll = bpy.data.collections.new(name)
        bpy.context.scene.collection.children.link(self.coll)
        self.count = 0

    # ---- materials -------------------------------------------------------------------------------------------
    def mat(self, name: str, hexcol: str) -> bpy.types.Material:
        m = bpy.data.materials.get(name) or bpy.data.materials.new(name)
        m.use_nodes = True
        rgb = [int(hexcol.lstrip("#")[i:i + 2], 16) / 255 for i in (0, 2, 4)]
        lin = [c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in rgb]
        bsdf = next(n for n in m.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
        bsdf.inputs["Base Color"].default_value = (*lin, 1.0)
        m.diffuse_color = (*lin, 1.0)
        return m

    # ---- core ------------------------------------------------------------------------------------------------
    def _obj(self, bm: bmesh.types.BMesh, material: bpy.types.Material, name: str) -> bpy.types.Object:
        self.count += 1
        mesh = bpy.data.meshes.new(f"{name}{self.count}")
        bm.to_mesh(mesh)
        bm.free()
        mesh.materials.append(material)
        obj = bpy.data.objects.new(mesh.name, mesh)
        self.coll.objects.link(obj)
        return obj

    def poly(self, rings: list[list[Vec3]], material, name: str = "part", cap: bool = True):
        """A solid from stacked rings of equal length (a loft), capped at both ends."""
        bm = bmesh.new()
        vs = [[bm.verts.new(p) for p in ring] for ring in rings]
        n = len(rings[0])
        for a, b in zip(vs, vs[1:]):
            for i in range(n):
                j = (i + 1) % n
                bm.faces.new((a[i], a[j], b[j], b[i]))
        if cap:
            bm.faces.new(list(reversed(vs[0])))
            bm.faces.new(vs[-1])
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        return self._obj(bm, material, name)

    # ---- parts -----------------------------------------------------------------------------------------------
    def box(self, lo: Vec3, hi: Vec3, material, name: str = "box"):
        (x0, y0, z0), (x1, y1, z1) = lo, hi
        ring = lambda z: [(x0, y0, z), (x1, y0, z), (x1, y1, z), (x0, y1, z)]  # noqa: E731
        return self.poly([ring(z0), ring(z1)], material, name)

    def gable(self, lo: Vec2, hi: Vec2, eave: float, ridge: float, along: str, material, overhang: float = 0.0):
        """A pitched roof over the rectangle lo..hi, its ridge running along x or y."""
        (x0, y0), (x1, y1) = lo, hi
        if along == "y":
            x0, x1 = x0 - overhang, x1 + overhang
            tri = lambda y: [(x0, y, eave), (x1, y, eave), ((x0 + x1) / 2, y, ridge)]  # noqa: E731
            return self.poly([tri(y0), tri(y1)], material, "gable")
        y0, y1 = y0 - overhang, y1 + overhang
        tri = lambda x: [(x, y0, eave), (x, (y0 + y1) / 2, ridge), (x, y1, eave)]  # noqa: E731
        return self.poly([tri(x0), tri(x1)], material, "gable")

    def lean_to(self, lo: Vec2, hi: Vec2, low: float, high: float, high_side: str, material):
        """A single-pitch roof over lo..hi, rising to `high` on one side (west, east, south or north)."""
        (x0, y0), (x1, y1) = lo, hi
        zs = {"west": (high, low, low, high), "east": (low, high, high, low),
              "south": (high, high, low, low), "north": (low, low, high, high)}[high_side]
        top = [(x0, y0, zs[0]), (x1, y0, zs[1]), (x1, y1, zs[2]), (x0, y1, zs[3])]
        base = [(x, y, min(low, high) - 1) for x, y, _ in top]
        return self.poly([base, top], material, "leanto")

    def cylinder(self, centre: Vec2, z0: float, z1: float, r: float, material, seg: int = 24, name: str = "cyl"):
        cx, cy = centre
        ring = lambda z: [(cx + r * math.cos(2 * math.pi * i / seg), cy + r * math.sin(2 * math.pi * i / seg), z)  # noqa: E731
                          for i in range(seg)]
        return self.poly([ring(z0), ring(z1)], material, name)

    def cone(self, centre: Vec2, z0: float, z1: float, r: float, material, seg: int = 16):
        cx, cy = centre
        rings = [[(cx + rr * math.cos(2 * math.pi * i / seg), cy + rr * math.sin(2 * math.pi * i / seg), z)
                  for i in range(seg)] for rr, z in ((r, z0), (r * 0.02, z1))]
        return self.poly(rings, material, "cone")

    def dome(self, centre: Vec2, z0: float, r: float, material, rise: float | None = None, seg: int = 32,
             half: str | None = None):
        """A dome on a circle of radius r (rise defaults to r: a hemisphere). `half` ("north", "south") keeps half
        of it, for an apse."""
        cx, cy = centre
        rise = r if rise is None else rise
        start, span = (0.0, 2 * math.pi) if half is None else ((0.0, math.pi) if half == "north" else
                                                               (math.pi, math.pi))
        n = seg if half is None else seg // 2 + 1
        rings = []
        for k in range(seg // 2 + 1):
            a = (math.pi / 2) * k / (seg // 2)
            rr, z = r * math.cos(a), z0 + rise * math.sin(a)
            rr = max(rr, r * 0.01)
            pts = [(cx + rr * math.cos(start + span * i / (n - (0 if half is None else 1))),
                    cy + rr * math.sin(start + span * i / (n - (0 if half is None else 1))), z) for i in range(n)]
            if half is not None:
                pts.append((cx, cy, z))  # close the half against its flat back
            rings.append(pts)
        return self.poly(rings, material, "dome")

    def half_cylinder(self, centre: Vec2, z0: float, z1: float, r: float, side: str, material, seg: int = 24):
        """An apse wall: half a cylinder bulging north or south from its centre line."""
        cx, cy = centre
        start = 0.0 if side == "north" else math.pi
        ring = lambda z: [(cx + r * math.cos(start + math.pi * i / seg), cy + r * math.sin(start + math.pi * i / seg), z)  # noqa: E731
                          for i in range(seg + 1)]
        return self.poly([ring(z0), ring(z1)], material, "apse")

    def torus(self, centre: Vec3, r: float, tube: float, material, axis: str = "x", seg: int = 24, tseg: int = 8):
        bm = bmesh.new()
        cx, cy, cz = centre
        grid = []
        for i in range(seg):
            a = 2 * math.pi * i / seg
            row = []
            for j in range(tseg):
                b = 2 * math.pi * j / tseg
                u, w = (r + tube * math.cos(b)) * math.cos(a), (r + tube * math.cos(b)) * math.sin(a)
                v = tube * math.sin(b)
                p = {"x": (cx + v, cy + u, cz + w), "y": (cx + u, cy + v, cz + w), "z": (cx + u, cy + w, cz + v)}[axis]
                row.append(bm.verts.new(p))
            grid.append(row)
        for i in range(seg):
            for j in range(tseg):
                a, b = grid[i], grid[(i + 1) % seg]
                bm.faces.new((a[j], b[j], b[(j + 1) % tseg], a[(j + 1) % tseg]))
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        return self._obj(bm, material, "torus")

    def disc(self, centre: Vec3, r: float, thick: float, material, axis: str = "x", seg: int = 24,
             tilt: float = 0.0):
        """A flat disc facing along `axis`, turned `tilt` degrees about the x axis (a lens tipped to the sky)."""
        cx, cy, cz = centre
        c, s = math.cos(math.radians(tilt)), math.sin(math.radians(tilt))
        def ring(t: float) -> list[Vec3]:
            out = []
            for i in range(seg):
                u, w = r * math.cos(2 * math.pi * i / seg), r * math.sin(2 * math.pi * i / seg)
                x, y, z = {"x": (t, u, w), "y": (u, t, w), "z": (u, w, t)}[axis]
                out.append((cx + x, cy + y * c - z * s, cz + y * s + z * c))
            return out
        return self.poly([ring(-thick / 2), ring(thick / 2)], material, "disc")

    def arch_panel(self, x: float, y: float, z0: float, width: float, height: float, face: str, material,
                   depth: float = 0.1, seg: int = 8):
        """A round-headed window or door panel laid on a wall face, `depth` proud. Thin, in a material the converter
        is told to `--paint` with, it colours the wall's blocks (glass in the wall) instead of standing out of it."""
        r = width / 2
        outline = [(-r, 0.0), (r, 0.0), (r, height - r)]
        outline += [(r * math.cos(math.pi * k / seg), height - r + r * math.sin(math.pi * k / seg))
                    for k in range(1, seg)]
        outline += [(-r, height - r)]
        def place(u: float, v: float, d: float) -> Vec3:
            return {"south": (x + u, y - d, z0 + v), "north": (x - u, y + d, z0 + v),
                    "west": (x - d, y - u, z0 + v), "east": (x + d, y + u, z0 + v)}[face]
        return self.poly([[place(u, v, 0.0) for u, v in outline], [place(u, v, depth) for u, v in outline]],
                         material, "arch")

    def columns(self, points: list[Vec2], z0: float, z1: float, r: float, material, cap=None, seg: int = 12):
        """A row of columns, each with a square base and capital block (in `cap`'s material if given)."""
        for x, y in points:
            self.cylinder((x, y), z0 + 1, z1 - 1, r, material, seg, "column")
            self.box((x - r - 0.4, y - r - 0.4, z0), (x + r + 0.4, y + r + 0.4, z0 + 1), material, "base")
            self.box((x - r - 0.4, y - r - 0.4, z1 - 1), (x + r + 0.4, y + r + 0.4, z1), cap or material, "capital")

    # ---- out -------------------------------------------------------------------------------------------------
    def export(self, path: Path) -> None:
        """The collection alone as GLB, Y up (Blender's default glTF conversion)."""
        bpy.ops.object.select_all(action="DESELECT")
        for obj in self.coll.objects:
            obj.select_set(True)
        path.parent.mkdir(parents=True, exist_ok=True)
        bpy.ops.export_scene.gltf(filepath=str(path), export_format="GLB", use_selection=True, export_yup=True,
                                  export_apply=True)
