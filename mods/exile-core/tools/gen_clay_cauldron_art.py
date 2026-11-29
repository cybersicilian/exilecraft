"""Paints the clay cauldron (Act 0 alchemy vessel): its block model, per-face textures, blockstate and the unfired item.

Cuboid model with explicit UVs, as in the art thread's station models (stations v4): a foot, a round-shouldered belly,
a narrow neck and a flared rim, with the liquid at 12.5/16 inside an 8x8 mouth. The side texture is one elevation of
the whole pot, and each element samples the rows of its own height, so the bands line up across elements.

    python3 mods/exile-core/tools/gen_clay_cauldron_art.py mods/exile-core/src/main/resources
"""
import json
import os
import random
import sys

from PIL import Image

R = sys.argv[1]
A = os.path.join(R, "assets/exile_core")
rng = random.Random(1129)

# fired clay, the palette of fired_clay.png and the crock
CLAY = [(150, 74, 40), (178, 92, 52), (204, 120, 74), (222, 146, 98)]
SOOT = [(38, 30, 28), (58, 44, 38), (84, 58, 44)]
GLAZE = [(52, 40, 34), (70, 52, 42), (92, 66, 50)]
# unfired clay, the palette of the unfired_* sprites
RAW = [(71, 67, 63), (102, 97, 90), (138, 132, 123), (168, 162, 152)]


def px(img, x, y, c):
    img.putpixel((x, y), c + (255,) if len(c) == 3 else c)


def mottle(img, x0, y0, x1, y1, pal, weights):
    for y in range(y0, y1):
        for x in range(x0, x1):
            px(img, x, y, rng.choices(pal, weights)[0])


def side():
    """Elevation, top row first: rows 2-4 rim, 4-6 neck, 6-15 belly, 15-16 foot (block heights 13.5..0)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    mottle(img, 0, 0, 16, 16, CLAY, [1, 8, 3, 0])
    for x in range(16):
        px(img, x, 2, CLAY[3])            # the rim's lit lip
        px(img, x, 3, CLAY[2])
        px(img, x, 4, CLAY[0])            # shadow under the rim
        px(img, x, 5, CLAY[1])
        px(img, x, 6, CLAY[2])            # the shoulder catches the light
        px(img, x, 7, CLAY[2] if x % 5 else CLAY[3])
        px(img, x, 9, CLAY[0] if x % 3 != 1 else CLAY[1])  # an incised band, fingernail marks
        px(img, x, 10, CLAY[2] if x % 3 != 1 else CLAY[1])  # its lit lower lip
        for y in (12, 13):                # soot climbing up from the campfire
            if rng.random() < (0.35 if y == 12 else 0.7):
                px(img, x, y, rng.choice(SOOT[1:]))
        px(img, x, 14, rng.choice(SOOT))
        px(img, x, 15, SOOT[0])
    return img


def rim_top():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    mottle(img, 0, 0, 16, 16, CLAY, [1, 4, 5, 2])
    for i in range(16):                   # the outer edge darker, the inner edge lit
        for a, b in ((i, 0), (i, 15), (0, i), (15, i)):
            px(img, a, b, CLAY[1])
    return img


def inner():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    mottle(img, 0, 0, 16, 16, GLAZE, [3, 4, 1])
    return img


def bottom():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    mottle(img, 0, 0, 16, 16, SOOT, [4, 3, 1])
    return img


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
