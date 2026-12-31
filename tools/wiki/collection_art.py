"""Inventory variants whose models are assembled at runtime or registered under a family name."""
from __future__ import annotations

import models
import re
from special_models import DYES


def variant(rid: str, textures: dict) -> dict | None:
    """Look up a sprite only through its own provider and naming scheme."""
    namespace, _, name = rid.partition(":")
    key = ""
    if rid == "werewolves:silver_oil":
        # SilverOil is a component in Vampirism's bottle. ModOils sets the
        # first strength to 0x999999 and ModItemsRender tints layer one.
        bottle = ["vampirism:item/oil_bottle", "vampirism:item/oil_bottle_overlay"]
        if all(part in textures for part in bottle):
            return {"l": bottle, "tints": [None, 0x999999]}
    if namespace == "butterflies" and name.endswith("_caterpillar"):
        key = "butterflies:item/caterpillar/caterpillar_" + name.removesuffix("_caterpillar")
    elif namespace == "garnished" and name.endswith("_hatchet_head"):
        key = "garnished:item/integration/hatchet/" + name.removesuffix("_hatchet_head") + "_head"
    elif namespace == "minecraft" and (name.startswith("pottery_shard_") or name.endswith("_pottery_shard")):
        # The two pre-release spellings refer to the same pattern.
        pattern = name.removeprefix("pottery_shard_").removesuffix("_pottery_shard")
        key = "minecraft:item/" + pattern + "_pottery_sherd"
    elif namespace == "quark" and name.endswith("_corundum_lamp"):
        tile = "quark:block/" + name.removesuffix("_corundum_lamp") + "_crystal_lamp"
        if tile in textures:
            return {"b": [tile, tile]}
    elif namespace == "spawn" and name in {"date_wood", "stripped_date_wood"}:
        bark = "spawn:block/" + name.removesuffix("_wood") + "_log"
        if bark in textures:
            return {"b": [bark, bark]}
    elif rid == "butterflies:butterfly_net_fireproof":
        key = "butterflies:item/butterfly_net/fireproof_butterfly_net"
    elif namespace == "quark" and (frame := re.fullmatch(r"(\w+)_frame_(?:empty|map)", name)):
        layers = ["quark:item/dyed_item_frame", "quark:item/dyed_item_frame_overlay"]
        if frame[1] in DYES and all(layer in textures for layer in layers):
            return {"l": layers, "tints": [DYES[frame[1]], None]}
    elif rid == "dndecor:boiler_structure" and "dndecor:block/boiler" in textures:
        return {"b": ["dndecor:block/boiler"] * 2}
    elif rid.startswith("exile_compat:snuffed/") and name.endswith(("wall_lantern", "wall_soul_lantern")):
        key = "minecraft:item/" + name.rpartition("/")[2].removeprefix("wall_")
    elif rid == "extendedae:infinity_cell_name":
        key = "extendedae:item/infinity_cell"
    elif rid == "twilightforest:twilight_oak_wall_sign":
        key = "twilightforest:item/twilight_oak_sign"
    elif rid == "supplementaries:way_sign_wall":
        key = "supplementaries:block/way_signs/way_sign_oak"
    if key and key in textures:
        return {"i": key}
    return None


def floating_flower(model: dict, elements, layers, textures: dict) -> list | None:
    """Compose Botania's default floating island and the flower named by its loader.

    Bake both in the same coordinate space. Keep the supplied UVs as the
    flower is reduced and placed at the top surface of the mini island.
    """
    flower = model.get("flower", {}).get("parent")
    island = "botania:block/islands/grass"
    ground = elements(island)
    petals = elements(flower) if flower else None
    if not ground or not petals:
        return None
    palette = {**layers(island), **layers(flower)}
    if palette.get("cross") not in textures or palette.get("top") not in textures:
        return None
    top = max(part["to"][1] for part in ground)
    combined = list(ground)

    def lift(p):
        return [4 + p[0] / 2, top + p[1] / 2, 4 + p[2] / 2]

    for part in petals:
        head = {**part, "from": lift(part["from"]), "to": lift(part["to"])}
        if turning := part.get("rotation"):
            head["rotation"] = {**turning, "origin": lift(turning.get("origin", [8, 8, 8]))}
        combined.append(head)

    def texture(value):
        name = palette.get(value[1:]) if value.startswith("#") else value
        if name and ":" not in name:
            name = "minecraft:" + name
        return name if name in textures else None

    return models.java_quads(combined, texture, depth=True)


def custom_model(rid, world, elements, render):
    """A placed lantern has a separate bracket model, even for modded lights."""
    base = rid.removeprefix("exile_compat:snuffed/").replace("/", ":", 1) if rid.startswith("exile_compat:snuffed/") else rid
    if base.startswith("amendments:"):
        key = base.replace(":", ":block/", 1)
        data = world.models.get(key, {})
        if data.get("loader") == "amendments:wall_lantern":
            support = data.get("support", {})
            if isinstance(support, str):
                parent = support
                override = {}
            elif isinstance(support, dict):
                parent = support.get("parent")
                override = support.get("textures", {})
            else:
                return None
            if parent and (parts := elements(parent)):
                tiles = {**world.models.get(parent, {}).get("textures", {}), **override}
                if image := render(key + "/bracket", parts, tiles):
                    world.drawn_as[rid] = "Lantern bracket"
                    return image
    return None


# Some registry entries describe a configurable item, a component or a model
# pose. The label always identifies the specific in-game sample being shown.
SAMPLES = {
    "supplementaries:flint_shard": "minecraft:flint",
    "amendments:liquid_cauldron": "minecraft:water_cauldron",
    "amendments:dye_cauldron": "minecraft:cauldron",
    "amendments:ceiling_banner": "minecraft:white_banner",
    "amendments:sign_oak": "minecraft:oak_sign",
    "amendments:sign_oak_wall": "minecraft:oak_sign",
    "amendments:water_lily_pad": "minecraft:lily_pad",
    "amendments:hanging_pot": "minecraft:flower_pot",
    "amendments:candle_skull": "minecraft:skeleton_skull",
    "supplementaries:hanging_sign_oak": "minecraft:oak_hanging_sign",
    "supplementaries:skull_candle": "minecraft:skeleton_skull",
    "supplementaries:quiver_dyed": "supplementaries:quiver",
    "supplementaries:planter_rich_soul": "supplementaries:planter",
    "railways:copycat_headstock_bars": "railways:copycat_headstock",
    "tide:fishing_bobber": "tide:red_bobber",
    "tide:ender_bobber": "tide:chorus_bobber",
    "supplementaries:planter_rich": "supplementaries:planter",
    "dynamictrees:rooty_supplementaries_planter_rich": "supplementaries:planter",
    "quark:oak_bookshelf": "minecraft:bookshelf",
    "quark:oak_ladder": "minecraft:ladder",
    "quark:iron_chain": "minecraft:chain",
    "quark:colored_frame_empty": "quark:dyed_item_frame",
    "quark:colored_frame_map": "quark:dyed_item_frame",
    "iceandfire:tide_trident_throwing": "iceandfire:tide_trident",
    "createbigcannons:screw_lock": "createbigcannons:steel_screw_lock",
    "createbigcannons:sliding_breechblock": "createbigcannons:steel_sliding_breechblock",
    "tconstruct:gold_frame": "tconstruct:gold_item_frame",
    "tconstruct:manyullyn_frame": "tconstruct:manyullyn_item_frame",
    "railways:conductor_cap": "railways:blue_conductor_cap",
    "railways:incomplete_conductor_cap": "railways:blue_incomplete_conductor_cap",
    "vampirism:diagonal_cursed_bark": "vampirism:cursed_bark",
    "chiselsandbits:block_bit": "minecraft:stone",
}
# A chiseled block has no fixed appearance. Its actual bits supply its surface.
MATERIALS = {
    "_block": "stone", "rock": "stone", "wood": "oak_planks", "nether_wood": "crimson_planks",
    "leaves": "oak_leaves", "clay": "clay", "cloth": "white_wool", "wool": "white_wool", "ice": "ice",
    "froglight": "ochre_froglight", "snow": "snow_block", "ground": "dirt", "glass": "glass",
    "grass": "grass_block", "iron": "iron_block", "sand": "sand", "packed_ice": "packed_ice",
    "amethyst": "amethyst_block", "fluid": "water_bucket", "plant": "moss_block",
}


def sample(rid, models):
    mod, _, key = rid.partition(":")
    if rid in SAMPLES:
        return SAMPLES[rid]
    if mod == "chiselsandbits" and key.startswith("chiseled") and key[8:] in MATERIALS:
        return "minecraft:" + MATERIALS[key[8:]]
    if mod == "tconstruct" and key.startswith(("tool/", "armor/")):
        parent = models.get("tconstruct:item/" + key, {}).get("parent", "")
        if parent.startswith("tconstruct:item/"):
            return parent.replace(":item/", ":", 1)
        if key.startswith("tool/") and key.count("/") == 2:
            return "tconstruct:" + key.split("/")[1]
    if mod in {"the_sift", "create_ltab", "alexscaves"} and key.endswith("_map"):
        return "minecraft:filled_map"
    if mod == "mcwwindows" and key.startswith("stripped_") and key.endswith("_window"):
        return "mcwwindows:" + key.removesuffix("_window") + "_log_window"
    if mod == "offroad" and key.endswith("tire/block"):
        return "offroad:" + key.removesuffix("/block")
    if mod == "immersive_weathering" and key.startswith("rooted_"):
        return "immersive_weathering:" + key.removeprefix("rooted_")
    if mod in {"monsterexpansion", "artifacts"}:
        for ending in ("_rotated", "_blocking", "_idle"):
            if key.endswith(ending):
                return mod + ":" + key.removesuffix(ending)
    return None


def example(rid, world, sprite):
    if rid == "create_submarine:rockcutting_wheel" and "create_submarine:block/rockcutting_base" in world.tex:
        world.drawn_as[rid] = "Rockcutting Wheel base"
        return {"i": "create_submarine:block/rockcutting_base"}
    component = sample(rid, world.models)
    if component and component != rid and (image := sprite(component)):
        world.drawn_as[rid] = world.name(component) + " (example)"
        return image
    return None


# Only explicitly identified compatibility packs have known prerequisites.
OPTIONAL_PACKS = {"deep_aether_compatibility_client": ("deep_aether", "Deep Aether")}


def index_optional(path: str, index: dict[str, tuple[str, str]]) -> None:
    """Record an inactive pack's item names without importing its resources."""
    match = re.fullmatch(r"packs/([^/]+)/assets/([\w.-]+)/models/item/([\w./-]+)\.json", path)
    if match and (dependency := OPTIONAL_PACKS.get(match[1])):
        index[f"{match[2]}:{match[3]}"] = dependency


def record(rid: str, world) -> str:
    """Distinguish a technical ledger key from an object with an inventory slot."""
    mod, _, key = rid.partition(":")
    if mod == "incendium" and key.startswith("biome/"):
        return "Biome"
    if mod == "tconstruct" and key.startswith(("tool/", "base/", "armor/")):
        return "Model Part"
    if any(f"{kind}.{mod}.{key}" in world.lang for kind in ("block", "item", "entity")):
        if rid not in world.blockstates and f"{mod}:item/{key}" not in world.models:
            if dependency := world.optional_models.get(rid):
                required, title = dependency
                if required not in world.jar_mods and required not in world.local_mods:
                    return "Requires " + title
            return "Name Only"
    if rid in world.blockstates:
        return "Block State"
    if f"{mod}:item/{key}" in world.models:
        return "Model Key"
    return "Registry Key"
