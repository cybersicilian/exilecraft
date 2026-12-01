"""Block preview: a textured three-quarter view of a block model, for review sheets without a game client.

General, no pack names here. Unlike model_view's flat elevations, this draws every element in 3D with its
rotation (origin, axis, angle as the game applies them), its faces' UVs (explicit or the game's defaults) and
texture alpha, lit the way the game shades faces (up 1.0, north/south 0.8, east/west 0.6, down 0.5). Opaque pixels
are depth-tested; partly transparent ones are blended back to front over them, as the translucent layer does.
A review aid, not the game's renderer: no ambient occlusion, no face rotation, no tint, no item transforms.

    img = view(model_json, {"#side": side_png, ...}, yaw=-135, pitch=30, px=16)
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

Vec = np.ndarray
FACES = ("north", "south", "west", "east", "up", "down")
LIGHT = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "west": 0.6, "east": 0.6}
AXES = {"x": np.array([1.0, 0, 0]), "y": np.array([0, 1.0, 0]), "z": np.array([0, 0, 1.0])}


def default_uv(frm: list[float], to: list[float], face: str) -> list[float]:
    x0, y0, z0 = frm
    x1, y1, z1 = to
    return {"up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0],
            "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
            "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}[face]


def corners(frm: list[float], to: list[float], face: str) -> list[tuple[float, float, float]]:
    """A face's corners as the viewer outside it sees them: top-left, top-right, bottom-right, bottom-left."""
    x0, y0, z0 = frm
    x1, y1, z1 = to
    return {"north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
            "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
            "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
            "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)]}[face]


def _rotate(p: Vec, rot: dict | None) -> Vec:
    if not rot:
        return p
    k = AXES[rot["axis"]]
    a = math.radians(rot["angle"])
    o = np.array(rot["origin"], float)
    v = p - o
    # Rodrigues: right-handed rotation about k, as the game's axis-angle quaternion
    v = v * math.cos(a) + np.cross(k, v) * math.sin(a) + k * (k @ v) * (1 - math.cos(a))
    return v + o


def view(model: dict, textures: dict[str, Image.Image], yaw: float = -135, pitch: float = 30, px: float = 16,
         size: int | None = None, background: tuple[int, int, int, int] = (0, 0, 0, 0)) -> Image.Image:
    """`textures` maps '#name' to images. yaw is the eye's bearing from the block's centre in degrees (0 = south,
    -90 = west, -135 = north-west, so the north and west faces show); pitch is the eye's height in degrees."""
    size = size or int(px * 28)
    yr, pr = math.radians(yaw), math.radians(pitch)
    eye = np.array([math.sin(yr) * math.cos(pr), math.sin(pr), math.cos(yr) * math.cos(pr)])
    fwd = -eye
    right = np.cross(fwd, [0, 1.0, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    centre = np.array([8.0, 8.0, 8.0])

    def project(p: Vec) -> tuple[float, float, float]:
        q = p - centre
        return size / 2 + (q @ right) * px, size * 0.55 - (q @ up) * px, q @ fwd

    rgb = np.zeros((size, size, 3))
    rgb[:] = background[:3]
    alpha = np.full((size, size), background[3] / 255)
    depth = np.full((size, size), np.inf)
    glass: list[tuple[float, np.ndarray, np.ndarray, np.ndarray, np.ndarray, np.ndarray]] = []
    for el in model.get("elements", []):
        for name, face in el["faces"].items():
            tex = textures.get(face["texture"])
            if tex is None:
                continue
            t = np.asarray(tex.convert("RGBA").crop((0, 0, tex.width, tex.width)), float)
            ts = t.shape[0] / 16
            pts = [_rotate(np.array(c, float), el.get("rotation")) for c in corners(el["from"], el["to"], name)]
            normal = np.cross(pts[3] - pts[0], pts[1] - pts[0])  # outward, for the corner order above
            if np.linalg.norm(normal) == 0 or normal @ eye <= 0:
                continue
            u0, v0, u1, v1 = face.get("uv") or default_uv(el["from"], el["to"], name)
            uvs = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            scr = [project(p) for p in pts]
            shade = LIGHT[name] if not el.get("rotation") else 0.8
            for tri in ((0, 1, 2), (0, 2, 3)):
                _raster(tri, scr, uvs, t, ts, shade, rgb, alpha, depth, glass, size)
    for _, ys, xs, col, a, dd in sorted(glass, key=lambda g: -g[0]):
        a = np.where(dd < depth[ys, xs], a, 0)  # glass behind an opaque pixel is hidden
        rgb[ys, xs] = rgb[ys, xs] * (1 - a[:, None]) + col * a[:, None]
        alpha[ys, xs] = alpha[ys, xs] + a * (1 - alpha[ys, xs])
    out = np.dstack([rgb, alpha * 255]).clip(0, 255).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def _raster(tri, scr, uvs, t, ts, shade, rgb, alpha, depth, glass, size) -> None:
    X = np.array([scr[i][0] for i in tri])
    Y = np.array([scr[i][1] for i in tri])
    D = np.array([scr[i][2] for i in tri])
    U = np.array([uvs[i][0] for i in tri]) * ts
    V = np.array([uvs[i][1] for i in tri]) * ts
    x0, x1 = int(max(0, X.min())), int(min(size - 1, X.max() + 1))
    y0, y1 = int(max(0, Y.min())), int(min(size - 1, Y.max() + 1))
    den = (Y[1] - Y[2]) * (X[0] - X[2]) + (X[2] - X[1]) * (Y[0] - Y[2])
    if x1 < x0 or y1 < y0 or abs(den) < 1e-9:
        return
    gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
    l0 = ((Y[1] - Y[2]) * (gx - X[2]) + (X[2] - X[1]) * (gy - Y[2])) / den
    l1 = ((Y[2] - Y[0]) * (gx - X[2]) + (X[0] - X[2]) * (gy - Y[2])) / den
    l2 = 1 - l0 - l1
    m = (l0 >= -1e-6) & (l1 >= -1e-6) & (l2 >= -1e-6)
    dd = l0 * D[0] + l1 * D[1] + l2 * D[2]
    uu = np.clip(np.floor(l0 * U[0] + l1 * U[1] + l2 * U[2]), 0, t.shape[1] - 1).astype(int)
    vv = np.clip(np.floor(l0 * V[0] + l1 * V[1] + l2 * V[2]), 0, t.shape[0] - 1).astype(int)
    col = t[vv, uu]
    a = col[..., 3] / 255
    sub = depth[y0:y1 + 1, x0:x1 + 1]
    solid = m & (a >= 0.999) & (dd < sub)
    sub[solid] = dd[solid]
    rgb[y0:y1 + 1, x0:x1 + 1][solid] = col[..., :3][solid] * shade
    alpha[y0:y1 + 1, x0:x1 + 1][solid] = 1
    part = m & (a > 0) & (a < 0.999)
    if part.any():
        ys, xs = np.nonzero(part)
        glass.append((float(dd[part].mean()), ys + y0, xs + x0, col[..., :3][part] * shade, a[part], dd[part]))

