"""Inventory models drawn by a block entity renderer in the 1.21.1 client.

The particle entry on these models describes debris. It is never the
inventory face. Keep the original pixel atlases, layer colours and box
measurements and project with the same renderer as JSON block models.
"""
from __future__ import annotations

import re

import icons
import models
from inventory_art import skin_overlay

# DyeColor.getTextureDiffuseColor, used by banners and GemPowderClient.
DYES = dict(zip(
    "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split(),
    (0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
     0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21),
))


def dye(texture, color, textures):
    key = f"{texture}/tinted-{color:06x}"
    if key in textures:
        return key
    if src := textures.get(texture):
        image = icons.decode(src if isinstance(src, bytes) else src.read_bytes())
        if image:
            textures[key] = icons.encode(icons.tint(image, color))
            return key
    return None


def cube(uv, origin, size, *, expand=0, spin=None):
    part = dict(uv=uv, origin=origin, size=size)
    if expand:
        part["inflate"] = expand
    if spin:
        part["pivot"], part["rotation"] = spin
    return part


def pose(texture, parts, width=64, height=64, joints=()):
    schema = {"description": {"texture_width": width, "texture_height": height},
              "bones": [{"name": "model", "cubes": parts}, *joints]}
    return models.geo_quads({"minecraft:geometry": [schema]}, texture, depth=True)


def box(atlas, origin, size, top, front, side):
    """Three visible faces, each a (texture, u, v, width, height) crop in atlas pixels."""
    faces = {}
    for name, crop in (("up", top), ("north", front), ("east", side)):
        if not crop:
            continue
        texture, u, v, w, h = crop
        uv = [n * 16 / atlas for n in (u, v, u + w, v + h)]
        faces[name] = dict(texture=texture, uv=uv)
    return {"from": list(origin), "to": [a + b for a, b in zip(origin, size)], "faces": faces}


def bed(texture):
    # Head and foot use separate 16×16 regions of the same BedRenderer sheet.
    parts = []
    for z, v in ((16, 0), (0, 22)):
        parts.append(box(64, (0, 3, z), (16, 6, 16), (texture, 6, v + 22, 16, -16),
                         (texture, 22, 28, 16, -6) if not z else None,
                         (texture, 22, v + 6, 6, 16)))
        parts[-1]["faces"]["east"]["rotation"] = 90
    for x, z, v in ((0, 0, 12), (0, 29, 18), (13, 0, 0), (13, 29, 6)):
        parts.append(box(64, (x, 0, z), (3, 3, 3), None, (texture, 53, v + 3, 3, 3),
                         (texture, 56, v + 3, 3, 3)))
    return models.java_quads(parts, str, depth=True)


def chest(texture):
    # The lid overlaps the bottom by one pixel. Trim hidden faces so the
    # inventory projection doesn't paint the back of the hinge through it.
    return models.java_quads([
        box(64, (1, 0, 1), (14, 9, 14), None, (texture, 42, 42, 14, -9), (texture, 0, 42, 14, -9)),
        box(64, (1, 9, 1), (14, 5, 14), (texture, 28, 0, 14, 14),
            (texture, 42, 19, 14, -5), (texture, 0, 19, 14, -5)),
        box(64, (7, 7, 0), (2, 4, 1), (texture, 3, 0, 2, 1), (texture, 4, 5, 2, -4),
            (texture, 0, 5, 1, -4))], str, depth=True)


def pot(base, side):
    return models.java_quads([
        box(16, (1, 0, 1), (14, 16, 14), None, (side, 1, 0, 14, 16), (side, 1, 0, 14, 16)),
        box(32, (1, 16, 1), (14, 0, 14), (base, 0, 13, 14, 14), None, None),
        box(32, (5, 16, 5), (6, 1, 6), None, (base, 6, 11, 6, 1), (base, 0, 11, 6, 1)),
        box(32, (4, 17, 4), (8, 3, 8), (base, 8, 0, 8, 8), (base, 8, 8, 8, 3), (base, 0, 8, 8, 3)),
    ], str, depth=True)


def banner(color, textures):
    cloth = dye("minecraft:entity/banner/base", color, textures)
    base = "minecraft:entity/banner_base"
    if not cloth or base not in textures:
        return None
    return pose(skin_overlay(base, cloth, textures), [
        cube([0, 0], [-10, 2, -2], [20, 40, 1]),
        cube([44, 0], [-1, 0, -1], [2, 42, 2]),
        cube([0, 42], [-10, 42, -1], [20, 2, 2]),
    ])


def plushie(texture):
    # Goety's seated plushies share the same skin layout and outer clothing.
    parts = []
    for outer in (0, 1):
        parts.append(cube([32 * outer, 0], [-4, -1, -3], [8, 8, 8], expand=.5 * outer))
        parts.append(cube([16 * outer, 16], [-2, -6, -1], [4, 6, 4], expand=.25 * outer))
        for s in (1, -1):
            parts.append(cube([12 * outer, 26 if s == 1 else 35], [2 if s == 1 else -5, -8, -4],
                              [3, 6, 3], expand=.25 * outer, spin=([3 * s, -7, 2], [45, 0, 0])))
            parts.append(cube([12 * outer, 44 if s == 1 else 53], [1.5 * s - 1.5, -13, 0],
                              [3, 6, 3], expand=.25 * outer, spin=([1.5 * s, -7, 2], [90, -22.5 * s, 0])))
    return pose(texture, parts)


SKINS = {
    "skeleton": "skeleton/skeleton", "wither_skeleton": "skeleton/wither_skeleton",
    "creeper": "creeper/creeper", "zombie": "zombie/zombie", "player": "player/wide/steve",
    "piglin": "piglin/piglin", "dragon": "enderdragon/dragon", "piglin_brute": "piglin/piglin_brute",
    "zombified_piglin": "piglin/zombified_piglin", "cave_spider": "spider/cave_spider",
    "spider": "spider/spider", "blaze": "blaze", "enderman": "enderman/enderman",
    "stray": "skeleton/stray", "drowned": "zombie/drowned", "husk": "zombie/husk",
}
EXTRAS = {"stray": "skeleton/stray_overlay", "drowned": "zombie/drowned_outer_layer",
          "enderman": "enderman/enderman_eyes", "spider": "spider_eyes", "cave_spider": "spider_eyes"}


def candle(height):
    # A candle on a trophy skull uses the same 2 by 6 wax faces as a placed candle.
    side = {"uv": [0, height / 2], "uv_size": [8, height * 6 / 16]}
    top = {"uv": [0, height * 6 / 16], "uv_size": [8, height * 2 / 16]}
    return {**cube({"north": side, "east": side, "up": top}, [-1, 8, -1], [2, 6, 2]),
            "_atlas": "minecraft:block/candle"}


def head(name, textures, *, wax=False):
    skin = "minecraft:entity/" + SKINS[name]
    if skin not in textures:
        return None
    if name in EXTRAS:
        skin = skin_overlay(skin, "minecraft:entity/" + EXTRAS[name], textures)
    if name in {"spider", "cave_spider"}:
        return pose(skin, [cube([32, 4], [-4, 0, -4], [8, 8, 8])], 64, 32)
    if name == "dragon":
        parts = [cube([176, 44], [-6, -4, -24], [12, 5, 16]),
                 cube([112, 30], [-8, -8, -10], [16, 16, 16]),
                 cube([176, 65], [-6, -8, -24], [12, 4, 16])]
        for x in (-5, 3):
            parts.extend([cube([0, 0], [x, 8, -4], [2, 4, 6]), cube([112, 0], [x, 1, -22], [2, 2, 4])])
        return pose(skin, parts, 256, 256)
    if "piglin" in name:
        parts = [cube([0, 0], [-5, 0, -4], [10, 8, 8]), cube([31, 1], [-2, 0, -5], [4, 4, 1])]
        for s in (-1, 1):
            parts.append(cube([2, 4 if s == 1 else 0], [2 if s == 1 else -3, 0, -5], [1, 2, 1]))
            parts.append(cube([51 if s == 1 else 39, 6], [4.5 if s == 1 else -5.5, 1, -2], [1, 5, 4],
                              spin=([s * 4.5, 6, 0], [0, 0, s * 30])))
        return pose(skin, parts + ([candle(64)] if wax else []))
    parts = [cube([0, 0], [-4, 0, -4], [8, 8, 8])]
    if name in {"player", "zombie", "husk", "drowned"}:
        parts.append(cube([32, 0], [-4, 0, -4], [8, 8, 8], expand=.25))
        return pose(skin, parts + ([candle(64)] if wax else []))
    return pose(skin, parts + ([candle(32)] if wax else []), 64, 32)


PHANTOM = "twilightforest:models/armor/phantom_layer_1"


def trophy(name, textures):
    """Trophy poses from the head parts of the four Twilight Forest models without a flat item."""
    target = {"alpha_yeti": "yetialpha", "quest_ram": "questram",
              "minoshroom": "minoshroomtaur", "knight_phantom": "phantomskeleton"}.get(name)
    skin = f"twilightforest:entity/{target}"
    if not target or skin not in textures:
        return None
    joints = []

    def horn(s, base, angle, start, tip, bend, end):
        joint = f"horn{s}"
        joints.append(dict(name=joint, pivot=base, rotation=angle, cubes=[start]))
        joints.append(dict(name=joint + "_end", parent=joint, pivot=tip, rotation=bend, cubes=[end]))

    if name == "alpha_yeti":
        parts = [cube([80, 0], [-24, -30, -18], [48, 54, 36]),
                 cube([121, 50], [-17, -21, -19.5], [34, 29, 2])]
        for s in (1, -1):
            parts.append(cube([64, 0], [14 * s - 6, 8, -19.5], [12, 12, 2]))
            horn(s, [s * 24, 8, 0], [0, 30 * s, -1],
                 cube([0, 108], [28 * s - 5, 3, -5], [10, 10, 10]),
                 [s * 32, 8, 0], [0, 20 * s, -1],
                 cube([40, 108], [39 * s - 9, 4, -4], [18, 8, 8]))
        return pose(skin, parts, 256, 128, joints)
    if name == "quest_ram":
        # The installed pack ships the classic ram, with horns curling below the muzzle.
        parts = [cube([0, 70], [-6, -4, -11], [12, 9, 15]),
                 cube([54, 73], [-5.5, -2.5, -6.5], [11, 9, 12], spin=([4.5, -2, -6], [-30, 0, 0]))]
        for uv, (x, y, z), (w, h, d) in [
                ([0, 94], (5, -9, -3), (4, 4, 6)), ([20, 96], (8, -8, 2), (3, 4, 4)),
                ([34, 95], (9, -6, 4), (3, 6, 3)), ([46, 98], (10.5, -2, 2), (3, 3, 3)),
                ([58, 95], (12, 0, -3), (3, 3, 6)), ([76, 95], (13, -4, -5), (3, 6, 3)),
                ([88, 97], (14, -6, -3), (3, 3, 4))]:
            for side in (x, -x - w):
                parts.append(cube(uv, [side, -y - h, z], [w, h, d]))
        return pose(skin, parts, 128, 128)
    phantom = name == "knight_phantom"
    parts = [cube([0, 0] if phantom else [96, 16], [-4, 0, -4], [8, 8, 8])]
    if phantom:
        if PHANTOM not in textures:
            return None
        parts.append({**cube([0, 0], [-4, 0, -4], [8, 8, 8], expand=.6), "_atlas": PHANTOM})
    else:
        parts.append(cube([105, 28], [-2, 0, -5], [4, 3, 1]))
    for s in (1, -1):
        dx = (4 if phantom else 2.5) * s
        turn = 45 if phantom else 10
        first = cube([24 if phantom else 0, 0], [dx + 3 * s - 2.5, 5, -1.5], [5, 3, 3])
        bend = dx + 4.5 * s
        second = cube([54, 16] if phantom else [16, 0], [bend + 2 * s - 1.5, 5.5, -1], [3, 2, 2])
        if phantom:
            first["_atlas"] = second["_atlas"] = PHANTOM
        horn(s, [dx, 6.5, 0], [0, 25 * s, turn * s], first,
             [bend, 6.5, 0], [0, 15 * s, 45 * s], second)
    return pose(skin, parts, 64 if phantom else 128, 32, joints)


def project(ns, name, textures):
    if ns == "twilightforest":
        if name.endswith("_trophy"):
            return trophy(name.removesuffix("_trophy").removesuffix("_wall"), textures)
        if name.endswith("_skull_candle") and "minecraft:block/candle" in textures:
            key = name.removesuffix("_skull_candle").removesuffix("_wall")
            if key in SKINS:
                return head(key, textures, wax=True)
    if ns == "goety" and name == "tall_skull":
        key = "goety:entity/servants/skeleton/skeleton_villager_servant"
        if key in textures:
            return pose(key, [cube([0, 0], [-4, 0, -4], [8, 10, 8]), cube([24, 0], [-1, -1, -6], [2, 4, 2])])
    if ns == "minecraft":
        if name == "decorated_pot":
            root = "minecraft:entity/decorated_pot/decorated_pot_"
            if root + "base" in textures and root + "side" in textures:
                return pot(root + "base", root + "side")
        if name.endswith("_bed") and name[:-4] in DYES:
            key = "minecraft:entity/bed/" + name[:-4]
            return bed(key) if key in textures else None
        if name.endswith("_banner"):
            color = DYES.get(name.removesuffix("_banner").removesuffix("_wall"))
            return banner(color, textures) if color else None
        if name.endswith("shulker_box"):
            color = name.removesuffix("shulker_box").rstrip("_")
            key = "minecraft:entity/shulker/shulker" + ("_" + color if color else "")
            if key in textures:
                return pose(key, [cube([0, 0], [-8, 4, -8], [16, 12, 16]),
                                  cube([0, 28], [-8, 0, -8], [16, 8, 16])])
    if ns in {"minecraft", "supplementaries", "tconstruct"}:
        key = name.removesuffix("_head").removesuffix("_skull").removesuffix("_wall")
        if name.endswith(("_head", "_skull")) and key in SKINS:
            return head(key, textures)
    if ns == "goety" and re.fullmatch("plushie(_[0-9]+)?", name):
        key = "goety:entity/plushie/" + (name.partition("_")[2] or "0")
        return plushie(key) if key in textures else None
    if name.endswith("chest"):
        skin = {"chest": "normal", "trapped_chest": "trapped", "ender_chest": "ender"}.get(name)
        if ns == "minecraft" and skin:
            key = f"minecraft:entity/chest/{skin}"
        elif ns in {"quark", "ascended_quark"}:
            variant = name.removeprefix("trapped_").removesuffix("_chest")
            skin = "trap" if name.startswith("trapped_") else "normal"
            key = f"{ns}:quark_variant_chests/{variant}/{skin}"
        else:
            variant = name.removeprefix("trapped_").removesuffix("_chest")
            skin = "trapped" if name.startswith("trapped_") else "normal"
            key = f"{ns}:entity/chest/{variant}/{skin}"
            if key not in textures:
                key = f"{ns}:entity/chest/{name}"
        if key in textures:
            return chest(key)
    return None


def model(rid, textures, quads):
    ns, name = rid.split(":", 1)
    if not name.endswith(("_head", "_skull", "_banner", "_bed", "shulker_box", "chest",
                          "decorated_pot", "_skull_candle", "_trophy")) and not (
            ns == "goety" and name.startswith("plushie")):
        return None
    key = "display:" + rid
    if key not in quads:
        quads[key] = project(ns, name, textures)
    return {"q": key} if quads[key] else None


def chemical(name, source, textures, elements, compounds):
    """ChemLib uses the first layer for its registered colour and the rest for the vessel."""
    base, _, shape = name.rpartition("_")
    compound = compounds.get(name) or compounds.get(base)
    element = next((e for e in elements if e.get("name") == name), None)
    material = element or compound or next((e for e in elements if e.get("name") == base), {})
    raw = material.get("color")
    if not isinstance(raw, str) or not re.fullmatch("[0-9a-fA-F]{6}", raw):
        return None
    color = int(raw, 16)
    if element or not compound or compound.get("name") != name:
        # ChemicalItem.clampMinColorValue ORs each channel with 68.
        color |= 0x444444
    if source and "i" in source:
        return {**source, "tint": color}
    if source and "l" in source:
        return {**source, "tints": [color]}
    if element:
        state = element.get("matter_state") or element.get("state", "solid")
        layers = [f"chemlib:item/element_{state.lower()}_layer_{i}" for i in (0, 1)]
        if all(t in textures for t in layers):
            return {"l": layers, "tints": [color]}
    form = "chemlib:item/" + shape
    if form in textures and "chemlib:item/" + name not in textures:
        return {"i": form, "tint": color}
    return None


def mantle_color(model):
    """First-layer colours are explicit ARGB in Mantle item and connected block models."""
    if model.get("loader") not in ("mantle:item_layer", "mantle:connected"):
        return None
    colors = model.get("colors") or model.get("layers") or []
    if not isinstance(colors, list) or not colors or not isinstance(colors[0], dict):
        return None
    raw = colors[0].get("color")
    return int(raw[-6:], 16) if isinstance(raw, str) and re.fullmatch(r"[\da-fA-F]{8}", raw) else None
