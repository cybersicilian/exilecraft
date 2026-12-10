"""Meshes in: Wavefront OBJ (with its MTL) and binary glTF (GLB), as triangles with a way to colour any point on them.

General, no pack names. Image-to-3D services (Tripo, Hunyuan3D, Rodin) hand back GLB with one baked texture; Blender
exports either. Needs numpy and Pillow.

A `Part` is one material's triangles: `tris` (n, 3, 3) positions, `uvs` (n, 3, 2) or None, and a flat `rgb` or a
texture `image`. `colours(part, tri_index, bary)` gives sRGB 0-255 for points given as barycentric weights.
Positions come out Y-up (glTF's own frame; OBJ is read as Y-up unless `up="z"`).
"""
from __future__ import annotations

import io
import json
import struct
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image

GREY = (180, 180, 180)


@dataclass
class Part:
    name: str
    tris: np.ndarray  # (n, 3, 3) float64
    uvs: np.ndarray | None  # (n, 3, 2)
    rgb: tuple[int, int, int]
    image: np.ndarray | None  # (h, w, 3) uint8


def colours(part: Part, tri: np.ndarray, bary: np.ndarray) -> np.ndarray:
    """(k, 3) uint8 colours at k points: triangle indices and (k, 3) barycentric weights."""
    if part.image is None or part.uvs is None:
        return np.tile(np.array(part.rgb, np.uint8), (len(tri), 1))
    uv = np.einsum("kj,kjc->kc", bary, part.uvs[tri])
    h, w = part.image.shape[:2]
    u = np.mod(uv[:, 0], 1.0)
    v = np.mod(uv[:, 1], 1.0)
    x = np.clip((u * w).astype(int), 0, w - 1)
    y = np.clip(((1.0 - v) * h).astype(int), 0, h - 1)  # glTF and OBJ both put v = 0 at the image's bottom
    return part.image[y, x]


def _image(data: bytes | Path) -> np.ndarray:
    img = Image.open(io.BytesIO(data) if isinstance(data, bytes) else data).convert("RGB")
    return np.asarray(img, np.uint8)


# ---- OBJ -------------------------------------------------------------------------------------------------------

def _mtl(path: Path) -> dict[str, tuple[tuple[int, int, int], np.ndarray | None]]:
    mats: dict[str, tuple[tuple[int, int, int], np.ndarray | None]] = {}
    name, rgb, image = None, GREY, None
    for line in path.read_text(errors="replace").splitlines():
        bits = line.split()
        if not bits:
            continue
        if bits[0] == "newmtl":
            if name:
                mats[name] = (rgb, image)
            name, rgb, image = bits[1], GREY, None
        elif bits[0] == "Kd":
            rgb = tuple(int(round(float(c) ** (1 / 2.2) * 255)) for c in bits[1:4])  # type: ignore[assignment]
        elif bits[0] == "map_Kd":
            tex = path.parent / bits[-1]
            image = _image(tex) if tex.exists() else None
    if name:
        mats[name] = (rgb, image)
    return mats


def load_obj(path: Path, up: str = "y") -> list[Part]:
    verts: list[list[float]] = []
    tex: list[list[float]] = []
    mats: dict[str, tuple[tuple[int, int, int], np.ndarray | None]] = {}
    faces: dict[str, list[tuple[list[int], list[int]]]] = {}
    current = "default"
    for line in path.read_text(errors="replace").splitlines():
        bits = line.split()
        if not bits:
            continue
        if bits[0] == "v":
            verts.append([float(c) for c in bits[1:4]])
        elif bits[0] == "vt":
            tex.append([float(c) for c in bits[1:3]])
        elif bits[0] == "mtllib":
            lib = path.parent / " ".join(bits[1:])
            if lib.exists():
                mats.update(_mtl(lib))
        elif bits[0] == "usemtl":
            current = bits[1] if len(bits) > 1 else "default"
        elif bits[0] == "f":
            vi, ti = [], []
            for ref in bits[1:]:
                parts = ref.split("/")
                vi.append(int(parts[0]) - 1 if int(parts[0]) > 0 else len(verts) + int(parts[0]))
                t = parts[1] if len(parts) > 1 and parts[1] else ""
                ti.append((int(t) - 1 if int(t) > 0 else len(tex) + int(t)) if t else -1)
            for k in range(1, len(vi) - 1):  # fan a polygon into triangles
                faces.setdefault(current, []).append(([vi[0], vi[k], vi[k + 1]], [ti[0], ti[k], ti[k + 1]]))
    v = np.array(verts, float)
    if up == "z":
        v = v[:, [0, 2, 1]] * np.array([1.0, 1.0, -1.0])
    t = np.array(tex, float) if tex else None
    out = []
    for name, fs in faces.items():
        idx = np.array([f[0] for f in fs])
        tidx = np.array([f[1] for f in fs])
        uvs = t[tidx] if t is not None and (tidx >= 0).all() else None
        rgb, image = mats.get(name, (GREY, None))
        out.append(Part(name, v[idx], uvs, rgb, image))
    return out


# ---- GLB -------------------------------------------------------------------------------------------------------

_COMPONENTS = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}
_WIDTH = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}


def _matrix(node: dict) -> np.ndarray:
    if "matrix" in node:
        return np.array(node["matrix"], float).reshape(4, 4).T
    m = np.eye(4)
    x, y, z, w = node.get("rotation", [0, 0, 0, 1])
    m[:3, :3] = [[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                 [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                 [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]]
    m[:3, :3] = m[:3, :3] * np.array(node.get("scale", [1, 1, 1]))
    m[:3, 3] = node.get("translation", [0, 0, 0])
    return m


def load_glb(path: Path) -> list[Part]:
    raw = path.read_bytes()
    if raw[:4] != b"glTF":
        raise ValueError(f"{path} is not a binary glTF")
    length, kind = struct.unpack("<I4s", raw[12:20])
    doc = json.loads(raw[20:20 + length])
    blob = raw[28 + length:] if len(raw) > 28 + length else b""

    def view(i: int) -> bytes:
        bv = doc["bufferViews"][i]
        start = bv.get("byteOffset", 0)
        return blob[start:start + bv["byteLength"]]

    def accessor(i: int) -> np.ndarray:
        acc = doc["accessors"][i]
        bv = doc["bufferViews"][acc["bufferView"]]
        dtype = np.dtype(_COMPONENTS[acc["componentType"]])
        width = _WIDTH[acc["type"]]
        stride = bv.get("byteStride") or dtype.itemsize * width
        start = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
        rows = np.lib.stride_tricks.as_strided(
            np.frombuffer(blob, np.uint8, offset=start, count=stride * (acc["count"] - 1) + dtype.itemsize * width),
            shape=(acc["count"], dtype.itemsize * width), strides=(stride, 1))
        return np.frombuffer(rows.copy().tobytes(), dtype).reshape(acc["count"], width).astype(float)

    images: dict[int, np.ndarray] = {}

    def material(i: int | None) -> tuple[str, tuple[int, int, int], np.ndarray | None]:
        if i is None:
            return "default", GREY, None
        mat = doc["materials"][i]
        pbr = mat.get("pbrMetallicRoughness", {})
        factor = pbr.get("baseColorFactor", [1, 1, 1, 1])
        rgb = tuple(int(round(min(1.0, c) ** (1 / 2.2) * 255)) for c in factor[:3])
        tex = pbr.get("baseColorTexture")
        image = None
        if tex is not None:
            src = doc["textures"][tex["index"]]["source"]
            if src not in images:
                images[src] = _image(view(doc["images"][src]["bufferView"]))
            image = images[src]
        return mat.get("name", f"material{i}"), rgb, image  # type: ignore[return-value]

    parts: list[Part] = []

    def walk(n: int, parent: np.ndarray) -> None:
        node = doc["nodes"][n]
        world = parent @ _matrix(node)
        for prim in doc["meshes"][node["mesh"]]["primitives"] if "mesh" in node else []:
            if prim.get("mode", 4) != 4:
                continue
            pos = accessor(prim["attributes"]["POSITION"])
            pos = (np.c_[pos, np.ones(len(pos))] @ world.T)[:, :3]
            idx = accessor(prim["indices"]).astype(int).reshape(-1, 3) if "indices" in prim else \
                np.arange(len(pos)).reshape(-1, 3)
            uv = accessor(prim["attributes"]["TEXCOORD_0"]) if "TEXCOORD_0" in prim["attributes"] else None
            name, rgb, image = material(prim.get("material"))
            # glTF's uv origin is the image's top-left; colours() flips v as for OBJ, so flip it back here
            uvs = None if uv is None else (uv * [1.0, -1.0] + [0.0, 1.0])[idx]
            parts.append(Part(name, pos[idx], uvs, rgb, image))
        for child in node.get("children", []):
            walk(child, world)

    scene = doc["scenes"][doc.get("scene", 0)]
    for root in scene["nodes"]:
        walk(root, np.eye(4))
    return parts


def load(path: Path, up: str = "y") -> list[Part]:
    suffix = path.suffix.lower()
    if suffix == ".obj":
        return load_obj(path, up)
    if suffix == ".glb":
        return load_glb(path)
    raise ValueError(f"unsupported mesh {path.suffix}: export OBJ or GLB")
