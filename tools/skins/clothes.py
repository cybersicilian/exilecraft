"""The clothes worn in vanity slots (docs/characters.md, The Clothes page): for each, its worn texture and boxes, its item
icon, its model and its row in the table Exile Core registers it from, with the tags and recipes that name them.

A garment is drawn (clothes_art.py) in two kinds of material: 'cloth', grey, which the game tints (by its dye, or its
natural colour), and any other ramp, its trim, drawn as it is.
"""
from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

import clothes_art as A
import clothes_icons as I
from bake import CORE, CORE_DATA, SEED, nice, only, png
from clothes_icons import INK
from garments import RAMPS
from shapes import FREE, Shape
from skin_kit import PANTS, Layer, build, figure
from sleepers import shape_json, shapes_file

CLOTH = {"cloth": ["868686", "a0a0a0", "b8b8b8", "cecece", "e2e2e2", "f6f6f6"]}
PAINTS = dict(RAMPS, **CLOTH)
PLACES = ("head", "chest", "legs", "feet")


@dataclass(frozen=True)
class Piece:
    place: str
    natural: str  # the colour its cloth is undyed; "" when it has none
    draw: Callable[[Layer, Shape, int], None]
    icon: tuple[str, ...] = ()  # rows of a 16-wide icon, where the worn texture makes a poor one


BARE_CROWN = ("headband", "circlet", "spectacles", "eyepatch", "face_scarf")  # worn with the hair standing as it does

CLOTHES: dict[str, Piece] = {
    "cap": Piece("head", "8a7a64", A.cap, I.I_CAP),
    "wide_brim": Piece("head", "8a6440", A.wide_brim, I.I_WIDE),
    "tricorn": Piece("head", "4a4244", A.tricorn, I.I_TRICORN),
    "tall_hat": Piece("head", "3e3c42", A.tall_hat, I.I_TALL),
    "beret": Piece("head", "5a3440", A.beret, I.I_BERET),
    "kerchief": Piece("head", "a84a3c", A.kerchief, I.I_KERCHIEF),
    "headscarf": Piece("head", "d8c8a4", A.headscarf, I.I_HEADSCARF),
    "hood": Piece("head", "6a6a52", A.hood, I.I_HOOD),
    "skullcap": Piece("head", "5c4668", A.skullcap, I.I_SKULLCAP),
    "wool_hat": Piece("head", "7a8a94", A.wool_hat, I.I_WOOL),
    "headband": Piece("head", "b85a3a", A.headband, I.I_HEADBAND),
    "circlet": Piece("head", "", A.circlet, I.I_CIRCLET),
    "spectacles": Piece("head", "", A.spectacles_, I.I_SPECTACLES),
    "eyepatch": Piece("head", "", A.eyepatch, I.I_EYEPATCH),
    "face_scarf": Piece("head", "b0a284", A.face_scarf, I.I_FACE),

    "shirt": Piece("chest", "e4dbc4", A.shirt_),
    "smock": Piece("chest", "c4b490", A.smock),
    "tunic": Piece("chest", "7a8a5a", A.tunic),
    "blouse": Piece("chest", "f0e8d8", A.blouse),
    "jerkin": Piece("chest", "a06c3c", A.jerkin),
    "waistcoat": Piece("chest", "6c5268", A.waistcoat),
    "doublet": Piece("chest", "98403a", A.doublet),
    "jacket": Piece("chest", "6a5844", A.jacket),
    "long_coat": Piece("chest", "5a5450", A.long_coat),
    "robe": Piece("chest", "74624c", A.robe),
    "apron": Piece("chest", "d8ccae", A.apron_),
    "poncho": Piece("chest", "a8603e", A.poncho),
    "shawl": Piece("chest", "8a5a6a", A.shawl),
    "scarf": Piece("chest", "b04a3c", A.scarf_),
    "bandolier": Piece("chest", "", A.bandolier),
    "tabard": Piece("chest", "5a6a90", A.tabard),
    "fur_mantle": Piece("chest", "8c7458", A.fur_mantle),

    "trousers": Piece("legs", "8a6c4a", A.trousers_),
    "work_trousers": Piece("legs", "6a7486", A.work_trousers),
    "striped_trousers": Piece("legs", "7a5a5a", A.striped_trousers),
    "breeches": Piece("legs", "6a5a44", A.breeches),
    "baggy_trousers": Piece("legs", "b09a70", A.baggy),
    "kilt": Piece("legs", "6a8a5a", A.kilt),
    "long_skirt": Piece("legs", "7a6a8a", A.long_skirt),
    "short_skirt": Piece("legs", "9a5a4a", A.short_skirt),
    "leg_wraps": Piece("legs", "c8b894", A.leg_wraps),

    "shoes": Piece("feet", "7a5234", A.shoes, I.I_SHOES),
    "boots": Piece("feet", "8a5c38", A.boots_, I.I_BOOTS),
    "tall_boots": Piece("feet", "5c4030", A.tall_boots, I.I_TALLB),
    "sandals": Piece("feet", "a0723e", A.sandals, I.I_SANDALS),
    "foot_wraps": Piece("feet", "c8b894", A.foot_wraps, I.I_WRAPS),
    "fur_boots": Piece("feet", "86643e", A.fur_boots, I.I_FURB),
    "clogs": Piece("feet", "c09a60", A.clogs, I.I_CLOGS),
}


# ---------------------------------------------------------------- output

def worn(ident: str, build_name: str) -> tuple[Layer, Shape]:
    L = Layer()
    S = Shape(L, FREE[CLOTHES[ident].place])
    with build(build_name):
        CLOTHES[ident].draw(L, S, SEED + 2000 + list(CLOTHES).index(ident) * 13)
    return L, S


def _split(L: Layer) -> tuple[Image.Image, Image.Image]:
    return only(L, lambda m: m == "cloth").render(PAINTS), only(L, lambda m: m != "cloth").render(PAINTS)


def _edges(*layers: Image.Image) -> list[Image.Image]:
    """An item's outline: the pixels at its edge a good deal darker."""
    arrays = [np.array(i) for i in layers]
    solid = np.pad(np.maximum.reduce([a[..., 3] for a in arrays]) > 0, 1)
    inner = solid[:-2, 1:-1] & solid[2:, 1:-1] & solid[1:-1, :-2] & solid[1:-1, 2:]
    for a in arrays:
        a[~inner, :3] = (a[~inner, :3] * 0.62).astype(np.uint8)
    return [Image.fromarray(a, "RGBA") for a in arrays]


def icon(ident: str) -> tuple[Image.Image, Image.Image]:
    """The cloth and the trim of a garment's icon."""
    p = CLOTHES[ident]
    if p.icon:
        cloth, trim = Image.new("RGBA", (16, 16)), Image.new("RGBA", (16, 16))
        for y, row in enumerate(p.icon):
            for x, c in enumerate(row[:16]):
                if c == " ":
                    continue
                mat, shade = INK.get(c) or ("cloth", max(0, int(c)))
                h = PAINTS[mat][shade] if c != "0" else "5a5a5a"
                (cloth if mat == "cloth" else trim).putpixel((x, y), (*(int(h[i:i + 2], 16) for i in (0, 2, 4)), 255))
        return cloth, trim
    out = []
    for img in _split(worn(ident, "wide")[0]):
        f = figure(img, "front")
        box = (0, 8, 16, 24) if p.place == "chest" else (0, 17, 16, 32)
        cell = Image.new("RGBA", (16, 16))
        cell.alpha_composite(f.crop(box), (0, 0))
        out.append(cell)
    if p.place == "legs" and not worn(ident, "wide")[0].alpha[PANTS[0].band()[1], PANTS[0].face("front")[0]]:  # trousers, not a skirt
        for cell in out:
            cell.paste((0, 0, 0, 0), (7, 7, 9, 16))
    cloth, trim = out
    over = np.array(trim)[..., 3] > 0  # the trim is drawn over the cloth, so the cloth under it is not there
    a = np.array(cloth)
    a[over] = 0
    return tuple(_edges(Image.fromarray(a, "RGBA"), trim))


def clothes() -> dict[Path, bytes]:
    out: dict[Path, bytes] = {}

    def js(path: Path, data: dict):
        out[path] = (json.dumps(data, indent=2) + "\n").encode()

    table, shapes = [], {}
    for ident, p in CLOTHES.items():
        tex = CORE / "textures/entity/clothes"
        suffixes = [("wide", "")] + ([("slim", "_slim")] if p.place == "chest" else [])
        has, drawn = {}, {b: worn(ident, b) for b, _ in suffixes}
        shapes[ident] = shape_json(drawn["wide"][1], drawn.get("slim", drawn["wide"])[1])
        for b, suffix in suffixes:
            for kind, img in zip(("", "_trim"), _split(drawn[b][0])):
                if img.getbbox():
                    out[tex / f"{ident}{kind}{suffix}.png"] = png(img)
                    has[kind] = True
        textures = {}
        for kind, img in zip(("", "_trim"), icon(ident)):
            if img.getbbox():
                out[CORE / f"textures/item/clothes/{ident}{kind}.png"] = png(img)
                textures[f"layer{len(textures)}"] = f"exile_core:item/clothes/{ident}{kind}"
        js(CORE / f"models/item/clothes/{ident}.json", {"parent": "minecraft:item/generated", "textures": textures})
        table.append({"id": ident, "place": p.place, **({"natural": "#" + p.natural} if p.natural else {}),
                      "cloth": "" in has, "trim": "_trim" in has,
                      **({"covers": True} if p.place == "head" and ident not in BARE_CROWN else {})})
    js(CORE.parents[1] / "exile_core/clothes.json", {
        "_comment": "Exile Core's clothes, in the order they are offered (tools/skins/clothes.py; vanity/Clothes.java).",
        "clothes": table})

    out[CORE / "exile_shapes/clothes.json"] = shapes_file({f"clothes/{i}": sh for i, sh in shapes.items()})

    tags = CORE_DATA / "exile_core/tags/item"
    for place in PLACES:
        js(tags / f"clothes/{place}.json", {"values": [f"exile_core:clothes/{i}" for i, p in CLOTHES.items() if p.place == place]})
        js(tags / f"starting_clothes/{place}.json", {"values": [f"#exile_core:clothes/{place}"]})
    js(tags / "starting_clothes/cape.json", {"values": ["exile_core:cloak"]})
    js(tags / "clothes.json", {"values": [f"#exile_core:clothes/{p}" for p in PLACES]})

    recipes = CORE_DATA / "exile_core/recipe/clothes"
    wool, cord, leather = {"tag": "minecraft:wool"}, {"tag": "exile_core:cordage"}, {"item": "minecraft:leather"}
    for ident, rows, key in (("cap", ["WWW", "WCW"], {"W": wool, "C": cord}), ("shirt", ["WCW", "WWW", "WWW"], {"W": wool, "C": cord}),
                             ("trousers", ["WCW", "W W", "W W"], {"W": wool, "C": cord}),
                             ("shoes", ["LCL", "L L"], {"L": leather, "C": cord})):
        js(recipes / f"{ident}.json", {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": rows, "key": key,
                                       "result": {"id": f"exile_core:clothes/{ident}", "count": 1}})
    js(recipes / "restyle.json", {
        "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "chipped"}], "type": "chipped:workbench",
        "ingredients": [{"tag": f"exile_core:clothes/{p}"} for p in PLACES]})
    js(recipes / "dye.json", {"type": "exile_core:dye_clothes", "category": "equipment"})
    return out


def names() -> dict[str, str]:
    return {f"item.exile_core.clothes.{i}": "Wide-brimmed hat" if i == "wide_brim" else nice(i) for i in CLOTHES}
