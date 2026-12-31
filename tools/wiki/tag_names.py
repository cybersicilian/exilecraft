"""One plain-language name for each registry tag in articles, grids and graphs.

Treat material paths as qualified nouns. Preserve full IDs separately for
searching and for disambiguating two mods with the same ingredient family.
"""
from __future__ import annotations

from functools import lru_cache
from pathlib import Path
import re
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "lang"))
from power_terms import display  # noqa: E402

# Terms which aren't literal translations of the registry path.
NAMES = {
    "experience": "Liquid Resonance", "ageable_cheese": "Cheese for Aging",
    "accessories": "Accessory", "crops/sky": "Sky Crop", "drops_hooves": "Animal That Drops Hooves",
    "drops_rawhide": "Animal That Drops Rawhide", "gildable": "Creature That Can Be Gilded",
    "pelted": "Fur-Bearing Animal", "machine_hum": "Humming Machine", "mobile_storage": "Storage Vehicle",
    "toll_posts": "Toll Post", "needs_tier_8_tool": "Block Requiring a Tier 8 Tool",
    "tier_8_heads": "Tier 8 Tool Head Material", "weathering/axes": "Axe for Weathering",
    "acquirable_job_site": "Villager Job Site", "worldgen/world_preset/normal": "Standard World Preset",
    "has_structure/bell_tower": "Bell Tower Biome",
    "obsidians/normal": "Obsidian Block", "pumpkins/normal": "Pumpkin",
    "tools/saws": "Saw", "foods/milk": "Milk", "leathers": "Leather",
    "planks": "Wood Plank", "logs": "Wood Log", "logs_that_burn": "Burnable Log",
    "stripped_woods": "Stripped Wood Block", "leaves": "Leaf Block",
    "stone_tool_materials": "Stone Tool Material", "smelts_to_glass": "Material That Smelts into Glass",
    "convertable_to_mud": "Block That Turns into Mud", "soul_fire_base_blocks": "Soul Fire Base",
    "creeper_drop_music_discs": "Creeper Music Disc", "decorated_pot_sherds": "Pottery Sherd",
    "coals": "Coal or Coal Substitute", "non_flammable_wood": "Fireproof Wood", "glass_blocks": "Glass Block",
    "trim_templates": "Armor Trim Template", "chest_boats": "Boat with Chest",
    "fox_food": "Fox Food", "stripped_logs": "Stripped Log", "tools/shear": "Shearing Tool",
    "tools/wire_cutters": "Pair of Wire Cutters", "tools/fishing_rod": "Fishing Rod",
    "tool_bakeware": "Bakeware", "tool_mixingbowl": "Mixing Bowl", "tool_roller": "Rolling Pin",
    "carbon_fibre": "Carbon Fiber", "firmtofu": "Firm Tofu", "rawchicken": "Raw Chicken",
    "rawpork": "Raw Pork", "rawmutton": "Raw Mutton", "rawrabbit": "Raw Rabbit",
    "normal_stone": "Stone or Cobblestone", "slime_balls": "Slimeball", "slimeballs": "Slimeball",
    "cactus_plants": "Cactus", "foods/safe_raw_fish": "Seafood Safe to Eat Raw",
    "brewing_fungi": "Brewing Fungus", "luminants": "Glowing Ingredient",
    "glass_blocks/colorless": "Clear Glass Block", "glass_panes/colorless": "Clear Glass Pane",
    "sands/colorless": "Light Sand", "sandstone/blocks": "Sandstone Block",
    "sandstone/red_blocks": "Red Sandstone Block", "cobblestones/deepslate": "Cobbled Deepslate",
    "tea_ingredients/sweet/weak": "Mild Tea Sweetener", "condiments/soysauce": "Soy Sauce",
    "foods/dough/wheat": "Wheat Dough", "logs/archwood_stripped": "Stripped Archwood Log",
    "all_certus_quartz": "Certus Quartz Crystal", "all_fluix": "Fluix Crystal",
    "bolt_fletching": "Bolt Fletching", "can_remove_color": "Dye Remover",
    "indented_golds": "Indented Gold Block", "cursed_ingot_craft": "Cursed Ingot Ingredient",
    "seed_apothecary_reagent": "Petal Apothecary Seed",
    "mana_pool_dye_remover": "Mana Pool Dye Remover", "mana_powder_source_dusts": "Dust for Mana Powder",
    "can_be_nitrated": "Material for Nitration", "dusts_redstone": "Redstone Dust",
    "gems_quartz": "Quartz Gem", "can_eat_seed": "Edible Seed", "cant_eat_seed": "Inedible Seed",
    "materiales/silicio": "Silicon", "infusing/ingredients": "Infusion Ingredient",
    "fan_processing_catalysts/ending": "End Fan Catalyst", "patterns/default": "Blank Pattern",
    "casts/gold": "Gold Cast", "fence_gates/wooden": "Wooden Fence Gate",
    "skulls": "Skull", "water": "Water", "lava": "Lava", "water_bottles": "Water Bucket",
    "rods/wooden": "Wooden Stick", "crops/chilipepper": "Chili Pepper", "plantoil": "Plant Oil",
    "storage_blocks/source": "Source Gem Block", "ores/netherite_scrap": "Ancient Debris",
    "slimeball/sky": "Skyslime Ball", "slimeball/ender": "Enderslime Ball", "slimeball/ichor": "Ichor Ball",
    "slimeball/earth": "Slimeball", "sky_slime": "Skyslime", "ender_slime": "Enderslime",
    "cooked_beef": "Cooked Meat",
    "smoked_all_eggplants": "Smoked Eggplant", "full_meats": "Whole Cut of Raw Meat",
    "raw_cooked_eggs": "Raw or Cooked Egg", "dragon_food_meat": "Meat for Dragon Food",
    "crafts_skyroot_planks": "Wood for Skyroot Planks", "planks_crafting": "Skyroot Plank",
    "skyroot_stick_crafting": "Plank for Skyroot Sticks", "scales/sea_serpent": "Sea Serpent Scale",
    "acceptable_nopalito_meat_ingredients": "Meat for Nopalitos", "shark_teeth": "Shark Tooth",
    "dark_metal_block_decor": "Dark Metal Block", "dark_metal_plating_decor": "Dark Metal Plating",
    "non_solid_containers_decor": "Decorative Container", "burner_fire": "Burner Fuel",
    "pulpifiable": "Material for Pulp", "fermentable": "Fermentable Ingredient",
    "all_effects": "Wine", "white_effect": "White Wine", "red_effect": "Red Wine",
    "larvikite_lights": "Larvikite Light Source", "forming_hammers": "Hammer or Hammer Stone",
    "kitchen_tools/mortar": "Mortar and Pestle", "seals": "Sealant", "anvil_metal": "Metal Block for an Anvil",
    "crown_lenses": "Lens for a Crown", "sealed_air": "Sealed Oxygen Container",
    "photo_agers": "Photo Aging Agent", "charred_blocks": "Charred Block",
    "pattern_schematic_paper_substitutes": "Paper for a Pattern Schematic",
    "schematic_paper_substitutes": "Paper for a Schematic",
}

# A path can denote a different item in another mod or in the fluid registry.
SPECIFIC = {
    "exile_core:rune/bases": "Rune Base", "exile_core:rune/lenses": "Rune Lens",
    "exile_legends:memorial/stone": "Memorial Brick Block", "exile_legends:memorial/tablet": "Memorial Slab",
    "create:storage_interfaces": "Portable Storage Interface", "create:sleepers": "Slab for Railway Sleepers",
    "c:cobblestones/normal": "Plain Cobblestone", "c:crops/maple": "Maple Syrup",
    "c:plates/obsidian": "Sturdy Obsidian Sheet", "c:dusts/fluorite": "Fluorspar",
    "c:raw_materials/aluminum": "Raw Bauxite", "c:raw_materials/knightmetal": "Armor Shard Cluster",
    "c:raw_materials/thorium": "Raw Thorianite", "c:raw_materials/tin": "Raw Cassiterite",
    "aether:processed/gravitite": "Enchanted Gravitite", "neovitae:vitae_stone": "Stone for Vitae",
    "exile_core:metal_stock/rods": "Metal Rod", "exile_core:chemistry/limestone": "Calcium-Rich Stone",
    "exile_core:explosives/rubber": "Rubber Sheet", "exile_core:nacre": "Source of Nacre",
    # Tide's path names the cooked result. The members are uncooked fish.
    "tide:cookable/cooked_fish": "Fish for Cooking", "tide:cookable/grilled_tuna": "Tuna for Grilling",
    "tide:cookable/large_cooked_fish": "Large Fish for Cooking",
    "tide:cookable/small_cooked_fish": "Small Fish for Cooking",
    "exile_core:ethanol": "Ethanol Bucket", "exile_core:pigments/ultramarine": "Ultramarine Pigment",
    "ars_nouveau:magic_shards": "Familiar Token", "alexscaves:storage_blocks/redstone": "Cinnabar Block",
    "immersiveengineering:treated_wood": "Treated Wood Plank", "c:ender": "Molten Ender",
}
GEMS = {
    "jade": "Jade", "ambrosium": "Ambrosium Shard", "amethyst": "Amethyst Shard", "carminite": "Carminite",
    "certus_quartz": "Certus Quartz Crystal", "diamond": "Diamond", "emerald": "Emerald",
    "entro": "Entro Crystal", "fluix": "Fluix Crystal", "lapis": "Lapis Lazuli",
    "mana_diamond": "Mana Diamond", "mana_pearl": "Mana Pearl", "mana_quartz": "Mana Quartz",
    "prismarine": "Prismarine Crystal", "quartz": "Nether Quartz", "starglass": "Starglass Shard",
}

# The last path element qualifies the family, e.g. c:plates/brass.
FORMS = {
    "screws": "Screw", "finishes": "Pigment",
    "ingots": "Ingot", "nuggets": "Nugget", "plates": "Plate", "gears": "Gear",
    "dusts": "Dust", "wires": "Wire", "rods": "Rod", "storage_blocks": "Block",
    "glass_blocks": "Glass Block", "glass_panes": "Glass Pane", "glass": "Glass",
    "clumps": "Clump", "dyes": "Dye", "bones": "Bone", "bricks": "Brick",
    "bottles": "Bottle", "buckets": "Bucket", "flowers": "Flower", "petals": "Petal",
    "ores": "Ore", "gems": "Gem", "gens": "Gem", "logs": "Log", "jams": "Jam",
    "foils": "Foil", "seeds": "Seed", "barrels": "Barrel", "chests": "Chest",
    "fences": "Fence", "sands": "Sand", "flours": "Flour", "slimeball": "Slimeball",
    "sheetmetals": "Sheet Metal", "springs": "Spring", "planks": "Wood Plank",
    "scaffoldings": "Scaffolding", "scaffolding_slabs": "Scaffolding Slab",
    "statues": "Statue", "raw_nuggets": "Raw Nugget", "slabs": "Slab",
    "geore_blocks": "Geore Block", "geore_clusters": "Geore Cluster", "geore_shards": "Geore Shard",
    "geore_small_buds": "Small Geore Bud", "geore_medium_buds": "Medium Geore Bud",
    "geore_large_buds": "Large Geore Bud", "tea_ingredients": "Tea Ingredient",
}
IRREGULAR = {
    "grasses": "grass",
    "axes": "axe", "bookshelves": "bookshelf", "shelves": "shelf", "leaves": "leaf block",
    "fishes": "fish", "knives": "knife", "gearboxes": "gearbox", "lenses": "lens",
    "clutches": "clutch", "presses": "press", "bushes": "bush", "torches": "torch",
    "potatoes": "potato", "tomatoes": "tomato", "dyes": "dye", "slimeballs": "slimeball",
    "cacti": "cactus", "indices": "index", "fungi": "fungus", "wolves": "wolf",
}
KEEP = set("""asparagus brass cactus colorless debris focus gas glass goddess grass lapis lemongrass lens
    moss phosphorus quartz shears stairs starglass verdigris wiresaw wirecutters trousers scissors
    apparatus chorus chorusfruit cosmos explosives pliers toolshed tongs genus coral crystal glassless""".split())
WORDS = {"soysauce": "Soy Sauce", "guncotton": "Guncotton", "xp": "XP", "tnt": "TNT", "tfmg": "TFMG",
         "ae2": "AE2", "dna": "DNA", "uv": "UV", "netherrack": "Netherrack", "rf": "RF", "vension": "Venison"}


def noun(phrase: str, *, singular=True) -> str:
    parts = re.sub(r"(?<=[a-z])(?=[A-Z])", " ", phrase).lower()
    words = [w for w in re.split(r"[_./\s-]+", parts) if w]
    if not words:
        return "Ingredient"
    end = words[-1]
    if singular and end not in KEEP:
        if end in IRREGULAR:
            words[-1] = IRREGULAR[end]
        elif end.endswith("ies") and len(end) > 3:
            words[-1] = end[:-3] + "y"
        elif end.endswith("s") and not end.endswith(("ss", "us", "is", "ous")) and len(end) > 3:
            words[-1] = end[:-1]
    title = " ".join(WORDS.get(w, w.title()) for w in words)
    return title.replace("Draconium Awakened", "Awakened Draconium").replace("Queens Slime", "Queen’s Slime")


def family(namespace: str, path: str) -> str:
    if name := SPECIFIC.get(f"{namespace}:{path}"):
        return name
    if namespace == "irons_spellbooks" and path.endswith("_focus"):
        return noun(path) + " Ingredient"
    if namespace == "garnished" and path.startswith("crushable/"):
        return "Crushable " + noun(path.split("/")[-1])
    if namespace == "create" and path in ("saws", "drills", "mixers", "presses", "harvesters", "ploughs", "rollers"):
        return "Mechanical " + noun(path)
    if name := NAMES.get(path):
        return name
    group, _, tail = path.partition("/")
    value = tail.split("/")[-1]
    if namespace == "exile_core" and group == "petal_sources" and value:
        return "Flower for " + noun(value) + " Petals"
    if group in ("gems", "gens") and value in GEMS:
        return GEMS[value]
    if tail.startswith("scales/dragon/"):
        return noun(value) + " Dragon Scale Block"
    if tail.startswith("zultanite/"):
        color = "Plain" if value == "basic" else noun(value)
        return color + " Zultanite Block"
    if group == "raw_materials" and tail.startswith("dyes/"):
        return noun(value) + " Dye Ingredient"
    if group == "clumps" and value:
        return "Crushed " + noun(value, singular=False)
    if value and group in FORMS:
        material = noun(value, singular=False)
        return f"{material} {FORMS[group]}"
    if group == "raw_materials" and value:
        return "Raw " + noun(value, singular=False)
    if group == "shard_bath":
        return noun(value) + " Source"
    if group == "casts" and value:
        kind = "Reusable" if tail.startswith("multi_use/") else "Single-Use" if tail.startswith("single_use/") else ""
        return f"{kind} {noun(value)} Cast".strip()
    if match := re.fullmatch(r"melting/([^/]+)/tools_costing_(\d+)", path):
        material = noun(match[1], singular=False)
        units = {"knightmetal": "Knightmetal Ingot", "steeleaf": "Steeleaf"}.get(match[1], material)
        plural = "s" if match[2] != "1" and match[1] != "steeleaf" else ""
        return f"Gear Made with {match[2]} {units}{plural}"
    if group == "stone_types":
        return noun(value) + " Block"
    if group == "ore_rates":
        return noun(value) + " Ore"
    if group in ("crushable", "recyclable"):
        product = re.sub(r"_\d+$", "", value)
        return ("Item Recyclable into " if group == "recyclable" else "Item Crushable into ") + noun(product)
    if group in ("dyed", "dyeable"):
        return noun(path)
    if namespace == "createframed" and value:
        return noun(group) + " " + noun(value)
    if match := re.fullmatch(r"(full|slab)_(.+)_craft", path):
        return noun(match[2]) + (" Slab" if match[1] == "slab" else " Block")
    if match := re.fullmatch(r"(.+)_iron_smelting", path):
        return noun(match[1]) + " Iron Item"
    if path.endswith(("_cooked", "_raw")):
        food, kind = path.rsplit("_", 1)
        return noun(kind) + " " + noun(food)
    if value:
        return noun(value)
    return noun(path.removeprefix("all_").removeprefix("tool_"))


BIOMES = {
    "dye_plant/four_oclock": "Four O’Clock Habitat",
    "has_mana_crystal": "Biome with Mana Crystals", "has_life_crystal": "Biome with Life Crystals",
    "has_closer_water_fog": "Biome with Dense Underwater Fog", "is_temperate/overworld": "Temperate Overworld Biome",
    "amp_eel_habitat": "Amp Eel Habitat", "where_creepers_spawn": "Creeper Habitat",
    "is_tree/coniferous": "Biome with Conifers",
    "sky_isles": "Sky Island Biome", "ultracold": "Extremely Cold Biome",
    "has_structure/kaplans_keep": "Biome with Kaplan’s Keep", "has_structure/stellar_cannon": "Stellar Cannon Biome",
}


def biome_name(path: str) -> str:
    if path in BIOMES:
        return BIOMES[path]
    if path.startswith(("spawns/", "dye_plant/", "entity_gen/")):
        return noun(path.partition("/")[2], singular=False) + " Habitat"
    name = path.removeprefix("is_").removeprefix("has_").removeprefix("structure/").removesuffix("_spawns")
    return noun(name, singular=False) + " Biome"


@lru_cache(maxsize=None)
def tag_label(tag: str, kind: str = "") -> str:
    """Concise display label. A namespace is never a substitute for a noun."""
    namespace, _, path = tag.lstrip("#~").rpartition(":")
    if kind == "biome":
        name = biome_name(path)
    elif kind == "function":
        name = "Function Run on Load" if path == "load" else noun(path) + " Function"
    elif kind == "structure":
        name = noun(path) if path != "artificer_halls" else "Artificer Hall"
    else:
        name = family(namespace, path)
    return "Any " + display(name)
