"""Block models in Blender: a Minecraft block-model JSON (elements, faces, UVs, rotations, parents) as a textured mesh.

General, no pack names here. Runs inside Blender (bpy); the JSON half (`load`, `quads`) needs no Blender and can be
tested alone. One model unit is 1/16 m, so a block is a 1 m cube: Minecraft x (east) is Blender x, y (up) is z, and
z (south) is -y, which keeps the handedness. A model's x and z are centred on its object's origin and y = 0 sits on it.

Textures are drawn nearest-pixel (Closest), with their alpha; an animated strip shows its first frame. Not drawn:
tint, `shade`, `rescale`, item display transforms, ambient occlusion.

    import block_model as bm
    roots = {"mymod": Path(".../assets/mymod"), "minecraft": None}   # None: a namespace with no files here
    obj = bm.build("crate", bm.load("mymod:block/crate", roots), roots, collection)
"""
from __future__ import annotations

import json
import math
from pathlib import Path

Roots = dict[str, Path | None]
Quad = tuple[list[tuple[float, float, float]], list[tuple[float, float]], str]  # corners, uvs, texture ref
AXES = {"x": (1.0, 0.0, 0.0), "y": (0.0, 1.0, 0.0), "z": (0.0, 0.0, 1.0)}


def _split(ref: str) -> tuple[str, str]:
    space, _, path = ref.partition(":") if ":" in ref else ("minecraft", "", ref)
    return space, path


def resolve(ref: str, roots: Roots, kind: str, suffix: str) -> Path | None:
    """`ns:path` as a file under that namespace's assets folder (kind is models or textures), or None."""
    space, path = _split(ref)
    root = roots.get(space)
    found = root / kind / f"{path}{suffix}" if root else None
    return found if found and found.exists() else None


def load(ref: str | Path, roots: Roots) -> dict:
    """A model with its parents folded in: textures merged child-first, elements from the nearest that has them."""
    path = Path(ref) if isinstance(ref, Path) else resolve(ref, roots, "models", ".json")
    if path is None:
        return {"textures": {}, "elements": []}
    data = json.loads(path.read_text())
    parent = load(data["parent"], roots) if "parent" in data else {"textures": {}, "elements": []}
    return {"textures": {**parent["textures"], **data.get("textures", {})},
            "elements": data.get("elements", parent["elements"])}


def texture(name: str, textures: dict[str, str]) -> str | None:
    """A face's '#key' followed through the model's texture map to a texture ref."""
    seen = set()
    while name.startswith("#"):
        if name in seen:
            return None
        seen.add(name)
        name = textures.get(name[1:], "")
    return name or None


def default_uv(frm: list[float], to: list[float], face: str) -> list[float]:
    x0, y0, z0 = frm
    x1, y1, z1 = to
    return {"up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0],
            "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
            "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}[face]


def corners(frm: list[float], to: list[float], face: str) -> list[tuple[float, float, float]]:
    """A face's corners as seen from outside it: top-left, top-right, bottom-right, bottom-left."""
    x0, y0, z0 = frm
    x1, y1, z1 = to
    return {"north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
            "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
            "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
            "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)]}[face]


def rotated(p: tuple[float, float, float], rot: dict | None) -> tuple[float, float, float]:
    """A point turned by an element's rotation (right-handed about its axis, as the game does)."""
    if not rot:
        return p
    k, a, o = AXES[rot["axis"]], math.radians(rot["angle"]), rot["origin"]
    v = [p[i] - o[i] for i in range(3)]
    kv = sum(k[i] * v[i] for i in range(3))
    cross = (k[1] * v[2] - k[2] * v[1], k[2] * v[0] - k[0] * v[2], k[0] * v[1] - k[1] * v[0])
    c, s = math.cos(a), math.sin(a)
    return tuple(v[i] * c + cross[i] * s + k[i] * kv * (1 - c) + o[i] for i in range(3))


def quads(model: dict) -> list[Quad]:
    """Every face of the model: corners in Blender metres (counter-clockwise from outside), UVs in 0-16 texture
    pixels (top-left origin) and the texture ref it shows."""
    return [q for box in boxes(model) for q in box]


def boxes(model: dict) -> list[list[Quad]]:
    """The faces of each element, element by element (as `quads`)."""
    out: list[list[Quad]] = []
    for el in model["elements"]:
        out.append([])
        for name, face in el.get("faces", {}).items():
            ref = texture(face.get("texture", ""), model["textures"])
            if ref is None:
                continue
            pts = [rotated(c, el.get("rotation")) for c in corners(el["from"], el["to"], name)]
            u0, v0, u1, v1 = face.get("uv") or default_uv(el["from"], el["to"], name)
            uvs = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            turn = int(face.get("rotation", 0)) // 90 % 4  # the texture turned clockwise on the face
            uvs = [uvs[(i - turn) % 4] for i in range(4)]
            blender = [((x - 8) / 16, -(z - 8) / 16, y / 16) for x, y, z in pts]
            out[-1].append((blender[::-1], uvs[::-1], ref))
    return [box for box in out if box]


def material(ref: str, roots: Roots):
    """One material per texture, nearest-pixel with alpha; reused across models."""
    import bpy
    name = f"mc:{ref}"
    if name in bpy.data.materials:
        return bpy.data.materials[name]
    mat = bpy.data.materials.new(name)
    try:
        mat.use_nodes = True
    except AttributeError:  # node materials are the only kind in newer Blender
        pass
    nodes = mat.node_tree.nodes
    bsdf = next(n for n in nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Roughness"].default_value = 0.85
    path = resolve(ref, roots, "textures", ".png")
    if path is None:
        bsdf.inputs["Base Color"].default_value = (1.0, 0.0, 1.0, 1.0)  # missing: the game's magenta
        return mat
    tex = nodes.new("ShaderNodeTexImage")
    tex.image = bpy.data.images.load(str(path), check_existing=True)
    tex.interpolation = "Closest"
    tex.location = (bsdf.location.x - 320, bsdf.location.y)
    links = mat.node_tree.links
    links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    links.new(tex.outputs["Alpha"], bsdf.inputs["Alpha"])
    return mat


def build(name: str, model: dict, roots: Roots, collection):
    """The model as one mesh object in the collection, a material slot per texture. Each element is one loose part
    (its faces share their corners), which is how block_export reads it back."""
    import bpy
    faces, verts, polys = [], [], []
    for box in boxes(model):
        seen: dict[tuple[float, float, float], int] = {}
        for quad in box:
            faces.append(quad)
            ring = []
            for p in quad[0]:
                key = tuple(round(c, 6) for c in p)
                if key not in seen:
                    seen[key] = len(verts)
                    verts.append(p)
                ring.append(seen[key])
            polys.append(tuple(ring))
    refs = sorted({ref for _, _, ref in faces})
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], polys)
    uv = mesh.uv_layers.new(name="UVMap")
    squash = []  # an animated strip shows its first square only
    for ref in refs:
        mat = material(ref, roots)
        mesh.materials.append(mat)
        image = next((n.image for n in mat.node_tree.nodes if n.type == "TEX_IMAGE" and n.image), None)
        squash.append(image.size[0] / image.size[1] if image and image.size[1] else 1.0)
    for i, (_, uvs, ref) in enumerate(faces):
        poly = mesh.polygons[i]
        poly.material_index = refs.index(ref)
        for j, loop in enumerate(poly.loop_indices):
            u, v = uvs[j]
            uv.data[loop].uv = (u / 16, 1 - v / 16 * squash[poly.material_index])
    mesh.validate()
    mesh.update()
    obj = bpy.data.objects.new(name, mesh)
    particle = texture("#particle", model["textures"])
    if particle:
        obj["mc_particle"] = particle  # block_export writes it back
    collection.objects.link(obj)
    return obj
