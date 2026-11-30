"""Model view: an orthographic front or top elevation of a cuboid block model, for review sheets.

General, no pack names here. Reads a block model's elements (explicit or default UVs), crops each face from its
texture and paints the faces back to front, so a texture drawn as a UV atlas (legs, rims, shelves) can be judged
as the block it makes rather than as a flat swatch. Rotated faces and element rotations are ignored (a review aid,
not a renderer).

    img = elevation(model_json, {"#side": side_png, ...}, view="south", scale=8)
"""
from __future__ import annotations

from typing import Literal

from PIL import Image

View = Literal["south", "up"]
Element = dict[str, object]


def _default_uv(frm: list[float], to: list[float], face: str) -> list[float]:
    x0, y0, z0 = frm
    x1, y1, z1 = to
    return {"up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0],
            "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
            "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}[face]


def _crop(tex: Image.Image, uv: list[float], w: int, h: int, scale: int) -> Image.Image:
    big = tex.resize((16 * scale, 16 * scale), Image.NEAREST)
    u0, v0, u1, v1 = (round(c * scale) for c in uv)
    part = big.crop((min(u0, u1), min(v0, v1), max(u0, u1), max(v0, v1)))
    if u0 > u1:
        part = part.transpose(Image.FLIP_LEFT_RIGHT)
    if v0 > v1:
        part = part.transpose(Image.FLIP_TOP_BOTTOM)
    return part.resize((max(w, 1), max(h, 1)), Image.NEAREST)


def elevation(model: dict, textures: dict[str, Image.Image], view: View = "south", scale: int = 8) -> Image.Image:
    """`textures` maps '#name' (the model's face references) to images (first animation frame is used)."""
    out = Image.new("RGBA", (16 * scale, 16 * scale), (0, 0, 0, 0))
    elements: list[dict] = list(model.get("elements", []))
    depth = (lambda e: e["to"][2]) if view == "south" else (lambda e: e["to"][1])
    for el in sorted(elements, key=depth):
        face = el["faces"].get(view)
        if not face:
            continue
        tex = textures.get(face["texture"])
        if tex is None:
            continue
        tex = tex.crop((0, 0, tex.width, tex.width))
        frm, to = el["from"], el["to"]
        uv = face.get("uv") or _default_uv(frm, to, view)
        if view == "south":
            x, y, w, h = frm[0], 16 - to[1], to[0] - frm[0], to[1] - frm[1]
        else:
            x, y, w, h = frm[0], frm[2], to[0] - frm[0], to[2] - frm[2]
        part = _crop(tex, uv, round(w * scale), round(h * scale), scale)
        out.alpha_composite(part.convert("RGBA"), (round(x * scale), round(y * scale)))
    return out


def tiled(img: Image.Image, n: int = 3) -> Image.Image:
    """The first frame repeated n x n (seams show up here, not in a single tile)."""
    f = img.crop((0, 0, img.width, img.width))
    out = Image.new("RGBA", (f.width * n, f.height * n))
    for i in range(n):
        for j in range(n):
            out.alpha_composite(f.convert("RGBA"), (i * f.width, j * f.height))
    return out
