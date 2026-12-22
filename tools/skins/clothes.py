"""The clothes worn in vanity slots (docs/characters.md, The Clothes page): for each, its worn texture and boxes, its item
icon, its model and its row in the table Exile Core registers it from, with the tags and recipes that name them.

A garment is drawn (clothes_art.py) in three kinds of material: 'cloth', grey, which the game tints (by its dye, or its
natural colour); 'second', grey too, a second cloth a second dye tints (a pointed hat's stars: SECONDS); and any other
ramp, its trim, drawn as it is. Its icon is a ChatGPT draft fitted to 16 pixels (clothes_fit.py).
"""
from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path
from typing import Callable

from PIL import Image

import clothes_art as A
import clothes_fit
from clothes_afflicted import GARMENTS
from clothes_art_body import CHEST, FEET, LEGS_
from clothes_art_face import FACE, NECK
from clothes_art_hands import HANDS, WAIST
from clothes_art_head import BARE as BARE_HEAD
from clothes_art_head import HEAD
from bake import CORE, CORE_DATA, SEED, nice, only, png
from garments import RAMPS
from shapes import FREE, Shape
from skin_kit import Layer, build
from sleepers import shape_json, shapes_file

CLOTH = {"cloth": ["868686", "a0a0a0", "b8b8b8", "cecece", "e2e2e2", "f6f6f6"]}
CLOTH["second"] = CLOTH["cloth"]
KINDS = ("", "_second", "_trim")  # the textures a piece's layer splits into: cloth, second cloth, trim
PAINTS = dict(RAMPS, **CLOTH)
PLACES = ("head", "face", "neck", "chest", "hands", "waist", "legs", "feet")
SLIM = ("chest", "hands")  # places drawn on the arms: a texture for each build


@dataclass(frozen=True)
class Piece:
    place: str
    natural: str  # the colour its cloth is undyed; "" when it has none
    draw: Callable[[Layer, Shape, int], None]


# worn with the hair standing as it does (townsfolk still wear the face pieces in their head slot: folk.py)
BARE_CROWN = ("headband", "circlet", "spectacles", "eyepatch", "face_scarf", *BARE_HEAD)

CLOTHES: dict[str, Piece] = {
    "cap": Piece("head", "8a7a64", A.cap),
    "wide_brim": Piece("head", "8a6440", A.wide_brim),
    "tricorn": Piece("head", "4a4244", A.tricorn),
    "tall_hat": Piece("head", "3e3c42", A.tall_hat),
    "beret": Piece("head", "5a3440", A.beret),
    "kerchief": Piece("head", "a84a3c", A.kerchief),
    "headscarf": Piece("head", "d8c8a4", A.headscarf),
    "hood": Piece("head", "6a6a52", A.hood),
    "skullcap": Piece("head", "5c4668", A.skullcap),
    "wool_hat": Piece("head", "7a8a94", A.wool_hat),
    "headband": Piece("head", "b85a3a", A.headband),
    "circlet": Piece("head", "", A.circlet),
    "spectacles": Piece("face", "", A.spectacles_),
    "eyepatch": Piece("face", "", A.eyepatch),
    "face_scarf": Piece("face", "b0a284", A.face_scarf),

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
    "scarf": Piece("neck", "b04a3c", A.scarf_),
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

    "shoes": Piece("feet", "7a5234", A.shoes),
    "boots": Piece("feet", "8a5c38", A.boots_),
    "tall_boots": Piece("feet", "5c4030", A.tall_boots),
    "sandals": Piece("feet", "a0723e", A.sandals),
    "foot_wraps": Piece("feet", "c8b894", A.foot_wraps),
    "fur_boots": Piece("feet", "86643e", A.fur_boots),
    "clogs": Piece("feet", "c09a60", A.clogs),
}
# the second set (2026-12-03), after the first so the first keep their seeds
for _place, _table in (("head", HEAD), ("face", FACE), ("neck", NECK), ("chest", CHEST), ("hands", HANDS), ("waist", WAIST),
                       ("legs", LEGS_), ("feet", FEET)):
    for _ident, (_natural, _draw) in _table.items():
        assert _ident not in CLOTHES, _ident
        CLOTHES[_ident] = Piece(_place, _natural, _draw)


# The pieces with a second cloth: its colour undyed, what is drawn in 'second' (clothes_art), and the ramp of the icon's
# trim that is it (clothes_fit.split; "" when the icon doesn't show it), which a second dye tints. Hats whose trim is
# a band, stars or a tassel, not a buckle.
SECONDS = {"pointed_hat": ("d6b25e", "brass"), "fez": ("403a3a", ""), "straw_hat": ("a43c2c", ""),
           "bowler": ("583c30", "leather"), "tall_hat": ("583c30", "leather"), "wide_brim": ("583c30", "leather")}

# ---------------------------------------------------------------- output

def worn(ident: str, build_name: str) -> tuple[Layer, Shape]:
    L = Layer()
    S = Shape(L, FREE[CLOTHES[ident].place])
    with build(build_name):
        CLOTHES[ident].draw(L, S, SEED + 2000 + list(CLOTHES).index(ident) * 13)
    return L, S


def _split(L: Layer) -> tuple[Image.Image, Image.Image, Image.Image]:
    return (only(L, lambda m: m == "cloth").render(PAINTS), only(L, lambda m: m == "second").render(PAINTS),
            only(L, lambda m: m not in ("cloth", "second")).render(PAINTS))


def clothes() -> dict[Path, bytes]:
    out: dict[Path, bytes] = {}

    def js(path: Path, data: dict):
        out[path] = (json.dumps(data, indent=2) + "\n").encode()

    table, shapes = [], {}
    for ident, p in CLOTHES.items():
        tex = CORE / "textures/entity/clothes"
        suffixes = [("wide", "")] + ([("slim", "_slim")] if p.place in SLIM else [])
        has, drawn = {}, {b: worn(ident, b) for b, _ in suffixes}
        shapes[ident] = shape_json(drawn["wide"][1], drawn.get("slim", drawn["wide"])[1])
        for b, suffix in suffixes:
            for kind, img in zip(KINDS, _split(drawn[b][0])):
                if img.getbbox():
                    out[tex / f"{ident}{kind}{suffix}.png"] = png(img)
                    has[kind] = True
        textures, icon = {}, set()
        for kind, img in zip(KINDS, clothes_fit.split(ident, SECONDS.get(ident, ("", ""))[1], clothes_fit.CLOTH_ICON.get(ident, ""))):
            if img.getbbox():
                out[CORE / f"textures/item/clothes/{ident}{kind}.png"] = png(img)
                textures[f"layer{len(textures)}"] = f"exile_core:item/clothes/{ident}{kind}"
                icon.add(kind)
        js(CORE / f"models/item/clothes/{ident}.json", {"parent": "minecraft:item/generated", "textures": textures})
        table.append({"id": ident, "place": p.place, **({"natural": "#" + p.natural} if p.natural else {}),
                      "cloth": "" in has, "trim": "_trim" in has, **({"second": "#" + SECONDS[ident][0], "second_icon": "_second" in icon} if "_second" in has else {}),
                      **({"covers": True} if p.place == "head" and ident not in BARE_CROWN else {})})
    js(CORE.parents[1] / "exile_core/clothes.json", {
        "_comment": "Exile Core's clothes, in the order they are offered (tools/skins/clothes.py; vanity/Clothes.java).",
        "clothes": table})

    # Folk-only garments have no inventory icon or recipe; they still use the same shape and texture pipeline.
    for ident, (place, draw) in GARMENTS.items():
        layer, shape = Layer(), None
        shape = Shape(layer, FREE[place])
        draw(layer, shape, SEED + 9000)
        shapes[ident] = shape_json(shape, shape)
        for kind, img in zip(KINDS, _split(layer)):
            if img.getbbox():
                out[CORE / f"textures/entity/clothes/{ident}{kind}.png"] = png(img)

    out[CORE / "exile_shapes/clothes.json"] = shapes_file({f"clothes/{i}": sh for i, sh in shapes.items()})

    tags = CORE_DATA / "exile_core/tags/item"
    for place in PLACES:
        js(tags / f"clothes/{place}.json", {"values": [f"exile_core:clothes/{i}" for i, p in CLOTHES.items() if p.place == place]})
        js(tags / f"starting_clothes/{place}.json", {"values": [f"#exile_core:clothes/{place}"]})
    js(tags / "starting_clothes/cape.json", {"values": ["exile_core:cloak"]})
    js(tags / "clothes.json", {"values": [f"#exile_core:clothes/{p}" for p in PLACES]})

    recipes = CORE_DATA / "exile_core/recipe/clothes"
    wool, cord, leather = {"tag": "minecraft:wool"}, {"tag": "exile_core:cordage"}, {"item": "minecraft:leather"}
    # one plain piece a place is made by hand; the rest of its place come from it at Chipped's workbench
    for ident, rows, key in (("cap", ["WWW", "WCW"], {"W": wool, "C": cord}), ("shirt", ["WCW", "WWW", "WWW"], {"W": wool, "C": cord}),
                             ("trousers", ["WCW", "W W", "W W"], {"W": wool, "C": cord}),
                             ("shoes", ["LCL", "L L"], {"L": leather, "C": cord}),
                             ("blindfold", ["CWC"], {"W": wool, "C": cord}), ("neckerchief", ["W W", " C "], {"W": wool, "C": cord}),
                             ("gloves", ["L L", "C C"], {"L": leather, "C": cord}), ("belt", ["LCL"], {"L": leather, "C": cord})):
        # leather pieces take the dyed leather's colour (exile_core:shaped_colour, #2787)
        kind = "exile_core:shaped_colour" if leather in key.values() else "minecraft:crafting_shaped"
        js(recipes / f"{ident}.json", {"type": kind, "category": "equipment", "pattern": rows, "key": key,
                                       "result": {"id": f"exile_core:clothes/{ident}", "count": 1}})
    js(recipes / "restyle.json", {
        "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "chipped"}], "type": "chipped:workbench",
        "ingredients": [{"tag": f"exile_core:clothes/{p}"} for p in PLACES]})
    js(recipes / "dye.json", {"type": "exile_core:dye_clothes", "category": "equipment"})
    return out


NAMES = {"wide_brim": "Wide-brimmed hat", "archers_glove": "Archer's glove", "toque": "Chef's toque",
         "pointed_hat": "Pointed hat", "fur_hat": "Fur hat with flaps", "round_shades": "Round dark glasses"}


def names() -> dict[str, str]:
    return {f"item.exile_core.clothes.{i}": NAMES.get(i, nice(i)) for i in CLOTHES}
