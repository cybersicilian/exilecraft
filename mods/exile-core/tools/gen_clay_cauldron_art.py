"""Paints the clay cauldron (Act 0 alchemy vessel): its block model, per-face textures, blockstate and the unfired item.

Cuboid model with explicit UVs, as in the art thread's station models (stations v4): a foot, a round-shouldered belly,
a narrow neck and a flared rim, with the liquid at 12.5/16 inside an 8x8 mouth. The side texture is one elevation of
the whole pot, and each element samples the rows of its own height, so the bands line up across elements.

    python3 mods/exile-core/tools/gen_clay_cauldron_art.py mods/exile-core/src/main/resources
"""
import json
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", "tools", "textures"))
from pixel_style import N, Canvas, clumps  # noqa: E402

R = sys.argv[1]
A = os.path.join(R, "assets/exile_core")
with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", "tools", "textures",
                       "palette.json")) as fh:
    RAMPS = json.load(fh)["ramps"]  # fired_clay is the crock's and storage jar's ramp; soot is ink

# unfired clay, the palette of the unfired_* sprites
RAW = [(71, 67, 63), (102, 97, 90), (138, 132, 123), (168, 162, 152)]


def px(img, x, y, c):
    img.putpixel((x, y), c + (255,) if len(c) == 3 else c)


def side():
    """Elevation, top row first: rows 2-4 rim, 4-6 neck, 6-15 belly, 15-16 foot (block heights 13.5..0).
    Each row has a base shade of the crock's ramp, varied by one step in clumps; soot climbs from the fire."""
    c = Canvas("fired_clay", 3)
    base = [4, 4, 5, 4, 1, 2, 4, 4, 3, 1, 4, 3, 3, 3, 3, 3]
    noise = clumps(1129, [-1, 0, 1], [1, 4, 1])
    for y, b in enumerate(base):
        c.idx[y] = np.clip(b + noise[y], max(b - 1, 1), min(b + 1, 5))
    nail = np.arange(N) % 3 == 1                 # the incised band: fingernail marks
    c.idx[9, nail], c.idx[10, nail] = 2, 3
    c.idx[2] = np.where(noise[2] < 0, 4, 5)      # the rim's lit lip
    soot = clumps(1130, [0, 1], [1, 1], grain=1)
    for y, share in ((12, 0.3), (13, 0.65)):
        m = clumps(1131 + y, [0, 1], [1 - share, share])[y] == 1
        c.mat[y, m], c.idx[y, m] = "ink", 2
    c.mat[14], c.idx[14] = "ink", 1 + soot[14]
    c.mat[15], c.idx[15] = "ink", soot[15]
    return c.render(RAMPS)


def rim_top():
    """The flared rim's top (rings 2..4 and 12..14): lit on its outer top-left lip, shaded bottom-right."""
    c = Canvas("fired_clay", 4)
    c.idx[:] = clumps(1140, [3, 4, 5], [2, 4, 0.6])
    c.idx[2, 2:14], c.idx[2:14, 2] = 5, 5
    c.idx[13, 2:14], c.idx[2:14, 13] = 3, 3
    return c.render(RAMPS)


def inner():
    """Glazed, smoke-darkened inside (also the toilet bowl): dark clay with two glints of glaze."""
    c = Canvas("fired_clay", 1)
    c.idx[:] = clumps(1150, [0, 1, 2], [2, 3, 1.5], grain=2)
    c.idx[4, 3:5], c.idx[10, 9:12] = 3, 3
    return c.render(RAMPS)


def bottom():
    """The sooted underside: ink and burnt clay in clumps."""
    c = Canvas("ink", 1)
    f = clumps(1160, [0, 1, 2, 3], [2, 3, 2, 1])
    c.idx[:] = np.minimum(f, 2)
    c.mat[f == 3], c.idx[f == 3] = "fired_clay", 1
    return c.render(RAMPS)


def unfired_item():
    """A grey, unfired pot with a flared rim, drawn like the other unfired_* sprites."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rows = {  # y: (x0, x1) of the silhouette
        3: (2, 14), 4: (2, 14), 5: (4, 12), 6: (3, 13), 7: (2, 14), 8: (2, 14), 9: (2, 14),
        10: (2, 14), 11: (3, 13), 12: (3, 13), 13: (4, 12), 14: (5, 11),
    }
    for y, (x0, x1) in rows.items():
        for x in range(x0, x1):
            light = 3 if x < x0 + 2 else 2 if x < (x0 + x1) // 2 else 1
            if y in (3, 4):
                light = 3 if y == 3 else 2
            if x == x0 or x == x1 - 1 or y == 14:
                light = 0
            px(img, x, y, RAW[light])
    for x in range(4, 12):                # the dark mouth
        px(img, x, 4, RAW[0])
    for x in range(3, 13, 2):             # the incised band
        px(img, x, 9, RAW[1])
    return img


def save(img, rel):
    path = os.path.join(A, "textures", rel + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if os.path.exists(path) and np.array_equal(np.asarray(Image.open(path).convert("RGBA")),
                                               np.asarray(img.convert("RGBA"))):
        return  # unchanged pixels: leave the file's bytes alone
    img.save(path)


def box(frm, to, faces):
    return {"from": frm, "to": to, "faces": faces}


def sides(frm, to, tex="#side"):
    """North, south, east and west faces sampling the elevation rows of this element's height."""
    v0, v1 = 16 - to[1], 16 - frm[1]
    return {
        "north": {"uv": [16 - to[0], v0, 16 - frm[0], v1], "texture": tex},
        "south": {"uv": [frm[0], v0, to[0], v1], "texture": tex},
        "west": {"uv": [frm[2], v0, to[2], v1], "texture": tex},
        "east": {"uv": [16 - to[2], v0, 16 - frm[2], v1], "texture": tex},
    }


def ring(outer, inner_, y0, y1, top=None):
    """Four walls of a square ring between outer and inner (x/z bounds), from y0 to y1."""
    o0, o1 = outer
    i0, i1 = inner_
    out = []
    for frm, to in (
        ([o0, y0, o0], [o1, y1, i0]),     # north wall
        ([o0, y0, i1], [o1, y1, o1]),     # south wall
        ([o0, y0, i0], [i0, y1, i1]),     # west wall
        ([i1, y0, i0], [o1, y1, i1]),     # east wall
    ):
        faces = sides(frm, to)
        if top:
            faces["up"] = {"uv": [frm[0], frm[2], to[0], to[2]], "texture": top}
        out.append(box(frm, to, faces))
    # the faces turned to the mouth show the glazed inside
    out[0]["faces"]["south"]["texture"] = "#inner"
    out[1]["faces"]["north"]["texture"] = "#inner"
    out[2]["faces"]["east"]["texture"] = "#inner"
    out[3]["faces"]["west"]["texture"] = "#inner"
    return out


def model():
    els = []
    foot = sides([4, 0, 4], [12, 1, 12])
    foot["down"] = {"uv": [4, 4, 12, 12], "texture": "#bottom"}
    els.append(box([4, 0, 4], [12, 1, 12], foot))
    low = sides([3, 1, 3], [13, 2.5, 13])
    low["down"] = {"uv": [3, 3, 13, 13], "texture": "#bottom"}
    els.append(box([3, 1, 3], [13, 2.5, 13], low))
    belly = sides([2, 2.5, 2], [14, 10, 14])
    belly["down"] = {"uv": [2, 2, 14, 14], "texture": "#bottom"}
    belly["up"] = {"uv": [2, 2, 14, 14], "texture": "#inner"}
    els.append(box([2, 2.5, 2], [14, 10, 14], belly))
    els += ring((3, 13), (4, 12), 10, 12)
    els += ring((2, 14), (4, 12), 12, 13.5, top="#rim")
    return {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "textures": {
            "particle": "exile_core:block/clay_cauldron_side",
            "side": "exile_core:block/clay_cauldron_side",
            "rim": "exile_core:block/clay_cauldron_rim",
            "inner": "exile_core:block/clay_cauldron_inner",
            "bottom": "exile_core:block/clay_cauldron_bottom",
        },
        "elements": els,
    }


def write(rel, obj):
    path = os.path.join(A, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


save(side(), "block/clay_cauldron_side")
save(rim_top(), "block/clay_cauldron_rim")
save(inner(), "block/clay_cauldron_inner")
save(bottom(), "block/clay_cauldron_bottom")
save(unfired_item(), "item/unfired_clay_cauldron")
write("models/block/clay_cauldron.json", model())
write("models/item/clay_cauldron.json", {"parent": "exile_core:block/clay_cauldron"})
write("models/item/unfired_clay_cauldron.json",
      {"parent": "minecraft:item/generated", "textures": {"layer0": "exile_core:item/unfired_clay_cauldron"}})
write("blockstates/clay_cauldron.json", {"variants": {"": {"model": "exile_core:block/clay_cauldron"}}})
