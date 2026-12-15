"""Block models out of Blender: meshes back to Minecraft block-model JSON, the inverse of block_model.py. General.

Each loose part of a mesh is one element (box): its faces must be quads lying on the sides of one box, at most one per
side, and the box may be turned about one axis by -45, -22.5, 22.5 or 45 degrees (the game's limits); a turned box gets
its own centre as the turning origin. A face's UVs must map a rectangle of the texture onto it (any quarter turn, either
mirror), which becomes its `uv` and `rotation`. Its material names its texture (`mc:<ref>`, as block_model makes them,
or an image under one of the roots). Coordinates are block_model's: one model unit is 1/16 m about the object's parent.

`check` reads a model JSON alone (no Blender) and lists what is wrong: a face whose texels are not the box's own size
(a mixel), a texture that is missing, a UV outside the texture; `warn` adds coordinates off the quarter-texel grid.

    python3 tools/blender/block_export.py --check ns=<assets dir> ... <model.json> ...   # exit 1 on a problem
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import block_model as bm  # noqa: E402

Vec = tuple[float, float, float]
Uv = tuple[float, float]
Face = tuple[list[Vec], list[Uv], str]  # corners in texels (counter-clockwise from outside), UVs in texels, texture ref
Element = dict[str, object]
FACES = ("north", "south", "west", "east", "up", "down")
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0),
           "down": (0, -1, 0)}
EDGE = {"north": (2, 0), "south": (2, 16), "west": (0, 0), "east": (0, 16), "up": (1, 16), "down": (1, 0)}
TURNS = (-45.0, -22.5, 22.5, 45.0)
EPS = 1e-3


class NotABox(ValueError):
    pass


def _sub(a: Vec, b: Vec) -> Vec:
    return a[0] - b[0], a[1] - b[1], a[2] - b[2]


def _dot(a: Vec, b: Vec) -> float:
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def _cross(a: Vec, b: Vec) -> Vec:
    return a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]


def _unit(a: Vec) -> Vec:
    n = math.sqrt(_dot(a, a))
    return (0.0, 0.0, 0.0) if n < 1e-9 else (a[0] / n, a[1] / n, a[2] / n)


def tidy(x: float) -> float | int:
    """A coordinate as the JSON shows it: to a thousandth, whole numbers without a point."""
    r = round(x * 1000) / 1000
    return int(r) if r == int(r) else r


def turn(faces: list[Face]) -> tuple[str, float] | None:
    """The one axis and angle the faces' edges are turned by, or None when they run along the axes."""
    edges = [_unit(_sub(pts[(i + 1) % 4], pts[i])) for pts, _, _ in faces for i in range(4)]
    edges = [e for e in edges if e != (0.0, 0.0, 0.0)]
    if all(max(abs(c) for c in e) > 1 - EPS for e in edges):
        return None
    for name, k in bm.AXES.items():
        if not all(abs(_dot(e, k)) > 1 - EPS or abs(_dot(e, k)) < EPS for e in edges):
            continue
        across = [e for e in edges if abs(_dot(e, k)) < EPS and max(abs(c) for c in e) < 1 - EPS]
        e = across[0]
        for d in [a for n, a in bm.AXES.items() if n != name] + [tuple(-c for c in a) for n, a in bm.AXES.items()
                                                                if n != name]:
            angle = math.degrees(math.atan2(_dot(_cross(d, e), k), _dot(d, e)))
            if abs(angle) <= 45 + 0.5:
                snapped = min(TURNS, key=lambda t: abs(t - angle))
                if abs(snapped - angle) > 0.5:
                    raise NotABox(f"turned {angle:.1f} degrees about {name}: the game allows only {TURNS}")
                return name, snapped
    raise NotABox("turned about more than one axis")


def _on_grid(x: float, step: float = 0.25) -> bool:
    return abs(x / step - round(x / step)) * step < 1e-4  # Blender keeps a texel to about 2e-5


def pivot(pts: list[Vec], turned: tuple[str, float], centre: Vec, reach: float = 16) -> Vec:
    """A turning origin on the quarter-texel grid that puts the turned-back box on that grid too, the nearest to the
    box's centre within `reach` texels; else the centre itself. Any point on the turning axis gives the same box."""
    axis, angle = turned
    k = "xyz".index(axis)
    a, b = [i for i in range(3) if i != k]
    if not _on_grid(centre[k]):
        return centre
    steps = int(reach * 4)
    base = (round(centre[a] * 4) / 4, round(centre[b] * 4) / 4)
    offsets = sorted(((i / 4, j / 4) for i in range(-steps, steps + 1) for j in range(-steps, steps + 1)),
                     key=lambda o: o[0] ** 2 + o[1] ** 2)
    for da, db in offsets:
        o = [0.0, 0.0, 0.0]
        o[k], o[a], o[b] = centre[k], base[0] + da, base[1] + db
        back = [bm.rotated(p, {"axis": axis, "angle": -angle, "origin": o}) for p in pts]
        if all(_on_grid(p[a]) and _on_grid(p[b]) for p in back):
            return tuple(o)
    return centre


def _side(normal: Vec) -> str:
    for name, n in NORMALS.items():
        if _dot(normal, n) > 1 - EPS:
            return name
    raise NotABox(f"a face facing {tuple(round(c, 3) for c in normal)}, not along an axis")


def _rect(corners: list[Uv]) -> tuple[list[float], int]:
    """A face's UV rectangle and quarter turn from its UVs at its top-left, top-right, bottom-right, bottom-left."""
    for r in range(4):
        base = [corners[(j + r) % 4] for j in range(4)]
        (u0, v0), (u1, a), (b, v1), (c, d) = base
        if abs(a - v0) < EPS and abs(b - u1) < EPS and abs(c - u0) < EPS and abs(d - v1) < EPS:
            return [tidy(u0), tidy(v0), tidy(u1), tidy(v1)], r * 90
    raise NotABox(f"UVs {corners} are not a rectangle of the texture")


def element(faces: list[Face], keys: dict[str, str], cull: bool = False) -> Element:
    """One box from its faces; `keys` names each texture ref in the model's texture map."""
    if not faces:
        raise NotABox("no faces")
    pts = [p for f, _, _ in faces for p in f]
    turned = turn(faces)
    mean = tuple(sum(p[i] for p in pts) / len(pts) for i in range(3))
    back = (lambda p: bm.rotated(p, {"axis": turned[0], "angle": -turned[1], "origin": mean})) if turned else (lambda p: p)
    flat = [[back(p) for p in f] for f, _, _ in faces]
    lo = tuple(min(p[i] for f in flat for p in f) for i in range(3))
    hi = tuple(max(p[i] for f in flat for p in f) for i in range(3))
    out: Element = {"from": [tidy(c) for c in lo], "to": [tidy(c) for c in hi]}
    if turned:
        centre = tuple((lo[i] + hi[i]) / 2 for i in range(3))
        origin = pivot(pts, turned, bm.rotated(centre, {"axis": turned[0], "angle": turned[1], "origin": mean}))
        flat = [[bm.rotated(p, {"axis": turned[0], "angle": -turned[1], "origin": origin}) for p in f] for f, _, _ in faces]
        lo = tuple(min(p[i] for f in flat for p in f) for i in range(3))
        hi = tuple(max(p[i] for f in flat for p in f) for i in range(3))
        out = {"from": [tidy(c) for c in lo], "to": [tidy(c) for c in hi],
               "rotation": {"angle": turned[1], "axis": turned[0], "origin": [tidy(c) for c in origin]}}
    named: dict[str, dict[str, object]] = {}
    for corners3, (_, uvs, ref) in zip(flat, faces):
        normal = _unit(_cross(_sub(corners3[1], corners3[0]), _sub(corners3[2], corners3[0])))
        name = _side(normal)
        if name in named:
            raise NotABox(f"two {name} faces in one box: separate the boxes")
        want = bm.corners(list(lo), list(hi), name)
        at = []
        for w in want:
            near = min(range(4), key=lambda i: _dot(_sub(corners3[i], w), _sub(corners3[i], w)))
            if _dot(_sub(corners3[near], w), _sub(corners3[near], w)) > EPS:
                raise NotABox(f"the {name} face does not cover the box's whole {name} side")
            at.append(uvs[near])
        uv, rot = _rect(at)
        face: dict[str, object] = {"uv": uv, "texture": "#" + keys[ref]}
        if rot:
            face["rotation"] = rot
        if cull and not turned:
            axis, edge = EDGE[name]
            if abs((lo if name in ("north", "west", "down") else hi)[axis] - edge) < EPS:
                face["cullface"] = name
        named[name] = face
    out["faces"] = {n: named[n] for n in FACES if n in named}
    return out


def keys(refs: list[str]) -> dict[str, str]:
    """Texture map keys from the refs' own names, numbered where two share one."""
    out: dict[str, str] = {}
    for ref in sorted(set(refs)):
        base = ref.rsplit("/", 1)[-1].split(":")[-1]
        key, n = base, 2
        while key in out.values() or key == "particle":
            key, n = f"{base}_{n}", n + 1
        out[ref] = key
    return out


def model(boxes: list[list[Face]], particle: str, cull: bool = False, parent: str = "minecraft:block/block") -> dict:
    """A model JSON from boxes of faces, in the order given."""
    names = keys([ref for faces in boxes for _, _, ref in faces])
    elements = [element(faces, names, cull) for faces in boxes]
    return {"parent": parent, "textures": {"particle": particle, **{k: r for r, k in sorted(names.items(), key=lambda x: x[1])}},
            "elements": elements}


def compact(data: dict) -> str:
    """JSON with one line per element or blockstate variant, as the pack's generators write it."""
    rows = []
    for key, value in data.items():
        if isinstance(value, list):
            body = "[\n" + ",\n".join("    " + json.dumps(v) for v in value) + "\n  ]"
        elif isinstance(value, dict) and key == "variants":
            body = "{\n" + ",\n".join(f"    {json.dumps(k)}: {json.dumps(v)}" for k, v in value.items()) + "\n  }"
        else:
            body = json.dumps(value)
        rows.append(f"  {json.dumps(key)}: {body}")
    return "{\n" + ",\n".join(rows) + "\n}\n"


def check(path: Path, roots: bm.Roots, warn: bool = False, scale: float = 1.0) -> list[str]:
    """What is wrong with a model file: mixels, missing textures, UVs outside the texture; and, with `warn`,
    coordinates off the quarter-texel grid. A model drawn at `scale` (authored small, drawn larger) is judged at the
    size it is drawn: its faces span that many times their texels."""
    m = bm.load(path, roots)
    out = []
    for ref in sorted({r for r in m["textures"].values() if not r.startswith("#")}):
        if bm.resolve(ref, roots, "textures", ".png") is None and roots.get(bm._split(ref)[0]) is not None:
            out.append(f"texture {ref} is missing")
    for i, el in enumerate(m["elements"]):
        (x0, y0, z0), (x1, y1, z1) = el["from"], el["to"]
        size = {"north": (x1 - x0, y1 - y0), "south": (x1 - x0, y1 - y0), "west": (z1 - z0, y1 - y0),
                "east": (z1 - z0, y1 - y0), "up": (x1 - x0, z1 - z0), "down": (x1 - x0, z1 - z0)}
        for name, face in el.get("faces", {}).items():
            u0, v0, u1, v1 = face.get("uv") or bm.default_uv(el["from"], el["to"], name)
            w, h = size[name][0] * scale, size[name][1] * scale
            if face.get("rotation", 0) in (90, 270):
                w, h = h, w
            tol = EPS if scale == 1.0 else 0.005 * scale  # coordinates are kept to a thousandth of a scaled texel
            if abs(abs(u1 - u0) - w) > tol or abs(abs(v1 - v0) - h) > tol:
                out.append(f"element {i} {name}: texels {abs(u1 - u0):g}x{abs(v1 - v0):g} on a {w:g}x{h:g} face (a mixel)")
            if min(u0, v0, u1, v1) < -EPS or max(u0, v0, u1, v1) > 16 + EPS:
                out.append(f"element {i} {name}: UV {[u0, v0, u1, v1]} runs outside the texture")
        if warn:
            for c in el["from"] + el["to"]:
                if abs(c * 4 - round(c * 4)) > EPS:
                    out.append(f"warning: element {i} at {c:g}, off the quarter-texel grid")
                    break
    return out


def texture_ref(mat, roots: bm.Roots) -> tuple[str, float]:
    """A material's texture ref and its image's width over height (an animated strip shows its first square)."""
    image = next((n.image for n in mat.node_tree.nodes if n.type == "TEX_IMAGE" and n.image), None) \
        if mat and mat.node_tree else None
    squash = image.size[0] / image.size[1] if image and image.size[1] else 1.0
    if mat and mat.name.startswith("mc:"):
        return mat.name[3:], squash
    if image:
        import bpy
        path = Path(bpy.path.abspath(image.filepath)).resolve()
        for ns, root in roots.items():
            if root and path.is_relative_to((root / "textures").resolve()):
                return f"{ns}:{path.relative_to((root / 'textures').resolve()).with_suffix('').as_posix()}", squash
    raise NotABox(f"material {mat.name if mat else None} shows no texture under the roots")


def read(obj, roots: bm.Roots, frame=None) -> list[list[Face]]:
    """A mesh object's boxes, each a loose part, in texels about `frame` (an object; default the object's parent),
    with its modifiers applied."""
    import bpy
    rel = (frame or obj.parent).matrix_world.inverted() @ obj.matrix_world if (frame or obj.parent) else obj.matrix_world
    graph = bpy.context.evaluated_depsgraph_get()
    held = obj.evaluated_get(graph)
    mesh = held.to_mesh()
    try:
        root = list(range(len(mesh.vertices)))

        def find(i: int) -> int:
            while root[i] != i:
                root[i] = root[root[i]]
                i = root[i]
            return i
        for poly in mesh.polygons:
            first = find(poly.vertices[0])
            for v in poly.vertices[1:]:
                root[find(v)] = first
        uv = mesh.uv_layers.active
        if uv is None:
            raise NotABox(f"{obj.name} has no UV map")
        refs = [texture_ref(slot.material, roots) for slot in obj.material_slots] or [texture_ref(None, roots)]
        texels = [rel @ v.co for v in mesh.vertices]
        texels = [(p.x * 16 + 8, p.z * 16, 8 - p.y * 16) for p in texels]
        groups: dict[int, list[Face]] = {}
        for poly in mesh.polygons:
            if len(poly.vertices) != 4:
                raise NotABox(f"{obj.name}: a face with {len(poly.vertices)} corners; boxes have quads only")
            ref, squash = refs[min(poly.material_index, len(refs) - 1)]
            corners = [texels[v] for v in poly.vertices]
            uvs = [(uv.data[i].uv[0] * 16, (1 - uv.data[i].uv[1]) * 16 / squash) for i in poly.loop_indices]
            groups.setdefault(find(poly.vertices[0]), []).append((corners, uvs, ref))
        return list(groups.values())  # in the order of each box's first face
    finally:
        held.to_mesh_clear()


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--check", action="store_true", required=True)
    ap.add_argument("--warn", action="store_true", help="also report coordinates off the quarter-texel grid")
    ap.add_argument("items", nargs="+", help="ns=<assets dir> roots, then model files")
    a = ap.parse_args()
    roots: bm.Roots = {"minecraft": None}
    bad = 0
    for item in a.items:
        if "=" in item:
            ns, _, d = item.partition("=")
            roots[ns] = Path(d)
            continue
        problems = check(Path(item), roots, a.warn)
        for p in problems:
            print(f"{item}: {p}")
        bad += sum(not p.startswith("warning") for p in problems)
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
