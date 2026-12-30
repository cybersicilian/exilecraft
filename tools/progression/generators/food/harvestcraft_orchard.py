"""HarvestCraft 2's own fruit plants grown the pack's way (#2521; DESIGN-CALLS "HC2 fruit trees"). Data only, no I/O:
fit_harvestcraft.py writes what these functions return.

- Every kept HC2 tree (harvestcraft_table.GRAFTED) is a Dynamic Trees species with its own leaves: a plain leaves block
  of Exile Wilderness (exile_wilderness:<stem>_leaves, registered in block/orchard/OrchardBlocks.java) is the primitive,
  so a leaf cut with shears is that tree's scion. It grows on its stock's family (its wood), hangs HC2's fruit, and
  drops its stock's seed, not its own: a grafted tree doesn't come true from seed. Its seed (exile_core:<stem>_seed) is
  grafted at the workbench from the scion, the stock's seed and straw (pamhc2trees:graft/*, Farming 10), as Fruits
  Delight's are (fruitsdelight:graft/*).
- The vines (pepper, vanilla, passion fruit) are trellis crops (Exile Wilderness's TrellisCropBlock), planted from a
  cutting found in rich tropical wild gardens; picked by hand, they fruit again.
- The dragon fruit is a cactus of Dynamic Trees Plus's cactus family, a climbing pillar that bears HC2's fruit on top
  as the saguaro does; it comes true from its own seed (cactus cuttings root true), which its fruit sometimes holds.
"""
from harvestcraft_table import (TREES, TREE_KEEP, HABIT, VINE_ID, GRAFTED, STOCK, STOCK_SPECIES, NEW_WOODS,
                                CLIMATE_BIOMES)

WILD, CORE = "exile_wilderness", "exile_core"
GRAFT_LEVEL, GRAFT_ACT = 10, 2   # Fruits Delight's grafting gate (fit_fruits_delight.GRAFT_LEVEL, GRAFT_ACT)
NICE = {"vanillabean": "Vanilla", "dragonfruit": "Dragon Fruit", "passionfruit": "Passion Fruit", "starfruit": "Star Fruit",
        "peppercorn": "Pepper"}
DTP = "dynamictreesplus"
SAGUARO_SHAPES = [(8, 3, 13), (8, 4, 12), (9, 6, 10), (10, 7, 9)]   # DT+'s saguaro fruit: width, height, stem per age
CACTUS_MODELS = ["age0", "age1", "age2", "age3_a", "age3_b", "age3_c"]
PLACEHOLDER = "Art drawn by tools/textures/block_faces.py (block_drafts/orchard_vines, #2770)"


def nice(stem: str, names: dict) -> str:
    return NICE.get(stem) or names[f"{stem}item"].strip()


def fruit_item(stem: str) -> str:
    return f"{TREES}:{stem}item"


def stock_species(stock: str) -> str:
    return STOCK_SPECIES.get(stock, f"{CORE}:{stock}")


def stock_seed(stock: str, stocks: dict) -> str:
    """Use the stock’s harvestable seed. Wild-only rubber drops jungle seed even though a rubber seed ID exists."""
    seed = stocks.get(stock, {}).get("seed_drop", stock_species(stock) + "_seed")
    if not isinstance(seed, str) or not seed:
        raise ValueError(f"{stock} drops no seed for grafting")
    return seed


def leaves_block(stem: str) -> str:
    return f"{WILD}:{stem}_leaves"


def vine_block(stem: str) -> str:
    return f"{WILD}:{VINE_ID[stem]}_vine"


def cutting(stem: str) -> str:
    return f"{WILD}:{VINE_ID[stem]}_cutting"


def graft_id(stem: str) -> str:
    return f"{TREES}:graft/{stem}_sapling"


TREE_EXTRA = {"tapering": 0.4, "signal_energy": 10.0, "up_probability": 1, "lowest_branch_height": 3,
              "growth_rate": 0.7, "climate_tolerance": 0.4}


# ---- Dynamic Trees declaration (dt_woods/pamhc2trees.json) ---------------------------------------------------------
def dt_woods(names: dict, stocks: dict) -> dict:
    leaves, species, fruits, files = {}, {}, {}, {}
    for stem in sorted(GRAFTED):
        stock, season, _, climate = TREE_KEEP[stem]
        name = nice(stem, names)
        leaves[stem] = {"primitive": leaves_block(stem), "model": f"{WILD}:block/{stem}_leaves", "mod": WILD}
        species[stem] = {"family": STOCK[stock], "mod": TREES, "leaves": stem, "sapling": f"{TREES}:{stem}_sapling",
                         "name": name + " Tree", "seed_name": name + " Graft", "fruit": stem, "season": season,
                         "seed_drop": stock_seed(stock, stocks), "extra": {**TREE_EXTRA, "preferred_climate": climate}}
        fruits[stem] = {"item": fruit_item(stem), "mod": TREES}
    cactus, files = dragonfruit()
    species.update(cactus["species"])
    fruits.update(cactus["fruits"])
    return {"_comment": "HarvestCraft 2's own fruit plants as Dynamic Trees (#2494, #2521; Ian, 30 Nov 2026: all dynamic, "
                        "orchards too). Written by tools/progression/generators/food/fit_harvestcraft.py from "
                        "harvestcraft_table.TREE_KEEP through harvestcraft_orchard.py: each tree has its own leaves (Exile "
                        "Wilderness's <stem>_leaves, its scion), grows on its stock's wood, hangs HC2's fruit and drops "
                        "its stock's seed; it is grafted at the workbench (pamhc2trees:graft/*). The dragon fruit is a "
                        "Dynamic Trees Plus cactus with its fruit on top; the vines are trellis crops, not trees.",
            "leaves": leaves, "species": species, "fruits": fruits, "files": files}


def dragonfruit() -> tuple[dict, dict]:
    """The dragon fruit as a pillar cactus of DT+'s cactus family, its fruit set on top as the saguaro's."""
    stem, (_, _, _, climate) = "dragonfruit", TREE_KEEP["dragonfruit"]
    species = {stem: {
        "family": f"{DTP}:cactus", "log": "minecraft:cactus", "mod": TREES, "leaves": "dynamictrees:bare",
        "sapling": f"{TREES}:{stem}_sapling", "name": "Dragon Fruit Cactus", "seed_name": "Dragon Fruit Cutting",
        "fruit": stem, "fruit_feature": f"{DTP}:cactus_fruit", "jo_codes": f"{DTP}:pillar_cactus",
        "sapling_model": f"{DTP}:block/smart_model/pillar_cactus",
        "sapling_textures": {"bottom": "minecraft:block/cactus_bottom", "side": "minecraft:block/cactus_side",
                             "top": "minecraft:block/cactus_top"},
        "extra": {"type": f"{DTP}:cactus", "always_show_on_waila": True, "sapling_shape": f"{DTP}:tall_cactus",
                  "signal_energy": 8, "growth_rate": 1, "soil_longevity": 1, "preferred_climate": climate,
                  "climate_tolerance": 0.4, "cactus_thickness_logic": f"{DTP}:pillar",
                  "acceptable_soils": ["sand_like", "dirt_like"],
                  "seasonal_offsets": {"fruiting": {"arid": 0.0, "temperate": 0.0, "cold": 0.0}}}}}
    fruits = {stem: {"item": fruit_item(stem), "mod": TREES, "sprite": f"{WILD}:block/dragonfruit_fruit",
                     "extra": {"type": f"{DTP}:cactus_fruit", "block_shapes": [
                         {"function": "fruit", "parameters": {"width": w, "height": h, "stem_length": s}}
                         for w, h, s in SAGUARO_SHAPES]}}}
    block, tex = f"{stem}_fruit", f"{WILD}:block/dragonfruit_fruit"
    files = {f"assets/{CORE}/blockstates/{block}.json": {"_comment": PLACEHOLDER, "multipart": [
        {"when": {"age": age, "is_offset": off}, "apply": [
            {"model": f"{CORE}:block/fruit/{stem}_{'offset_' if off else ''}{m}", **({"y": y} if y else {})}
            for m in (CACTUS_MODELS[3:] if age == 3 else [CACTUS_MODELS[age]]) for y in (0, 90, 180, 270)]}
        for off in (False, True) for age in range(4)]}}
    for off in ("", "offset_"):
        for m in CACTUS_MODELS:
            files[f"assets/{CORE}/models/block/fruit/{stem}_{off}{m}.json"] = {
                "parent": f"{DTP}:block/fruit/saguaro_{off}{m}", "textures": {"fruit": tex, "particle": tex}}
    files[f"data/{CORE}/loot_table/blocks/{block}.json"] = {
        "type": "minecraft:block", "random_sequence": f"{CORE}:blocks/{block}", "pools": [
            ripe_pool(block, {"type": "minecraft:item", "name": fruit_item(stem),
                              "functions": [{"function": "minecraft:explosion_decay"}]}),
            ripe_pool(block, {"type": "minecraft:item", "name": f"{CORE}:{stem}_seed",
                              "conditions": [{"condition": "minecraft:random_chance", "chance": 0.25}]})]}
    return {"species": species, "fruits": fruits}, files


def ripe_pool(block: str, entry: dict) -> dict:
    return {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [entry], "conditions": [
        {"condition": "minecraft:block_state_property", "block": f"{CORE}:{block}", "properties": {"age": "3"}}]}


def wild_placement() -> dict:
    """Biome tag -> species placed wild there (by the plant's climate): the grafted trees and the dragon fruit."""
    out = {}
    for stem in sorted(GRAFTED) + ["dragonfruit"]:
        out.setdefault(CLIMATE_BIOMES[TREE_KEEP[stem][3]], []).append(stem)
    return out


# ---- grafting -----------------------------------------------------------------------------------------------------
def grafts(stocks: dict) -> dict:
    """Recipe id -> recipe: scion leaves + the stock's seed + straw -> the species' seed (Fruits Delight's shape)."""
    return {graft_id(stem): {
        "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": TREES}],
        "type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": [{"item": leaves_block(stem)}, {"item": stock_seed(TREE_KEEP[stem][0], stocks)},
                        {"item": "farmersdelight:straw"}],
        "result": {"id": f"{CORE}:{stem}_seed", "count": 1}} for stem in sorted(GRAFTED)}


def recipe_skills() -> dict:
    return {"_comment": "HC2's fruit trees are grafted like Fruits Delight's (#2521): Farming 10, and grafting trains it.",
            "skill": "farming", "level": GRAFT_LEVEL, "xp": 4, "recipes": [f"{TREES}:graft/*"]}


def skill_xp() -> dict:
    """Picking a ripe HC2 fruit pays Farming XP, as Fruits Delight's (exile/skill_xp/fruitsdelight.json)."""
    entries = {f"{CORE}:{s}_fruit": {"xp": 2, "calories": 1, "use": {"age": "3"}} for s in sorted(GRAFTED)}
    entries[f"{CORE}:dragonfruit_fruit"] = {"xp": 2, "calories": 1, "use": {"age": "3"}}
    for stem in sorted(VINE_ID):
        entries[vine_block(stem)] = {"xp": 2, "calories": 1, "use": {"age": "7"}}
    return {"skill": "farming", "entries": entries}


# ---- Exile Wilderness's blocks: the leaves and the trellis vines ----------------------------------------------------
SHEARS_OR_SILK = {"condition": "minecraft:any_of", "terms": [
    {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}},
    {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
        {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]}
STICKS = {"type": "minecraft:item", "name": "minecraft:stick", "conditions": [
    {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [0.02, 0.022222223, 0.025, 0.033333335, 0.1]}],
    "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}},
                  {"function": "minecraft:explosion_decay"}]}
VINE_STAGE = [0, 0, 1, 1, 2, 2, 2, 3]   # vine age -> the stage texture it shows (3: in fruit)


def wild_files() -> dict:
    """Exile Wilderness resource path -> object, for the orchard's leaves and vines."""
    out = {}
    for stem in sorted(GRAFTED):
        b = f"{stem}_leaves"
        out[f"assets/{WILD}/blockstates/{b}.json"] = {"variants": {"": {"model": f"{WILD}:block/{b}"}}}
        out[f"assets/{WILD}/models/block/{b}.json"] = {"parent": "minecraft:block/leaves", "render_type": "minecraft:cutout_mipped",
                                                       "textures": {"all": f"{WILD}:block/{b}"}}
        out[f"assets/{WILD}/models/item/{b}.json"] = {"parent": f"{WILD}:block/{b}"}
        out[f"data/{WILD}/loot_table/blocks/{b}.json"] = {
            "type": "minecraft:block", "random_sequence": f"{WILD}:blocks/{b}", "pools": [
                {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [
                    {"type": "minecraft:item", "name": leaves_block(stem), "conditions": [SHEARS_OR_SILK]}]},
                {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [STICKS],
                 "conditions": [{"condition": "minecraft:inverted", "term": SHEARS_OR_SILK}]}]}
    for stem in sorted(VINE_ID):
        v, c = VINE_ID[stem] + "_vine", VINE_ID[stem] + "_cutting"
        out[f"assets/{WILD}/blockstates/{v}.json"] = {"variants": {
            f"age={a}": {"model": f"{WILD}:block/{v}_stage{VINE_STAGE[a]}"} for a in range(8)}}
        for st in range(4):
            out[f"assets/{WILD}/models/block/{v}_stage{st}.json"] = {
                "parent": "minecraft:block/crop", "render_type": "minecraft:cutout", "textures": {"crop": f"{WILD}:block/{v}_stage{st}"}}
        out[f"assets/{WILD}/models/item/{c}.json"] = {"parent": "minecraft:item/generated", "textures": {"layer0": f"{WILD}:item/{c}"}}
        ripe = {"condition": "minecraft:block_state_property", "block": vine_block(stem), "properties": {"age": "7"}}
        out[f"data/{WILD}/loot_table/blocks/{v}.json"] = {
            "type": "minecraft:block", "random_sequence": f"{WILD}:blocks/{v}", "pools": [
                {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": cutting(stem)}],
                 "conditions": [{"condition": "minecraft:survives_explosion"}]},
                {"rolls": 1.0, "bonus_rolls": 0.0, "conditions": [ripe], "entries": [
                    {"type": "minecraft:item", "name": fruit_item(stem), "functions": [
                        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}},
                        {"function": "minecraft:explosion_decay"}]}]}]}
        # picked by hand (TrellisCropBlock): what one ripe vine gives; it drops back to age 5 and fruits again
        out[f"data/{WILD}/loot_table/harvest/{v}.json"] = {
            "type": "minecraft:block", "random_sequence": f"{WILD}:harvest/{v}", "pools": [
                {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": fruit_item(stem), "functions": [
                    {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 3.0}}]}]}]}
    return out


def wild_tags() -> dict:
    """Exile Wilderness tag path -> ids to add (merge_tag)."""
    leaves = [leaves_block(s) for s in sorted(GRAFTED)]
    vines = [vine_block(s) for s in sorted(VINE_ID)]
    return {"minecraft/tags/block/leaves.json": leaves, "minecraft/tags/item/leaves.json": leaves,
            "minecraft/tags/block/mineable/hoe.json": leaves, "minecraft/tags/block/crops.json": vines,
            "minecraft/tags/item/villager_plantable_seeds.json": [cutting(s) for s in sorted(VINE_ID)]}


TRELLISES = {"_comment": "What a trellis vine climbs (#2521, TrellisCropBlock): planted beside one of these, or under "
                         "it, a pepper, vanilla or passion fruit vine grows past its fourth stage and fruits.",
             "replace": False, "values": ["#minecraft:fences", "#minecraft:walls", "minecraft:scaffolding",
                                          "minecraft:chain", "minecraft:iron_bars",
                                          {"id": "farmersdelight:rope", "required": False},
                                          {"id": "supplementaries:rope", "required": False}]}


# ---- the check ----------------------------------------------------------------------------------------------------
def problems(woods: dict, all_woods: dict, wild_java: str, gen_woods: dict, recipes: dict) -> list[str]:
    """Why the orchard is not whole (README rule 3: a family is whole or cut): every kept tree has its own leaves (a
    block in the Java), a graft, a stock seed drop on a stock that exists, and every new wood is a full wood.
    all_woods: every dt_woods file's sections merged (families, species)."""
    out = []
    fam = all_woods.get("families", {})
    sp_all = {**all_woods.get("species", {}), **woods.get("species", {})}
    for stock in {TREE_KEEP[s][0] for s in GRAFTED}:
        if stock not in STOCK_SPECIES and stock not in sp_all:
            out.append(f"stock {stock}: no such Dynamic Trees species in dt_woods")
    for stem in GRAFTED:
        stock = TREE_KEEP[stem][0]
        s = woods["species"].get(stem)
        if not s or s.get("leaves") != stem or stem not in woods["leaves"]:
            out.append(f"{stem}: no leaves of its own")
            continue
        seed = stock_seed(stock, sp_all)
        if s.get("seed_drop") != seed:
            out.append(f"{stem}: drops {s.get('seed_drop')}, expected its stock’s seed {seed}")
        recipe = recipes.get(graft_id(stem))
        if recipe and {"item": seed} not in recipe.get("ingredients", []):
            out.append(f"{stem}: graft does not use {seed}")
        if f'"{stem}_leaves"' not in wild_java:
            out.append(f"{stem}: {leaves_block(stem)} is not registered in OrchardBlocks.java")
        if graft_id(stem) not in recipes:
            out.append(f"{stem}: no graft recipe")
        if ":" not in STOCK[stock] and STOCK[stock] not in fam:
            out.append(f"{stem}: its stock's family {STOCK[stock]} is declared nowhere")
        elif stock in sp_all and sp_all[stock].get("family") != STOCK[stock]:
            out.append(f"{stem}: stock {stock} grows on {sp_all[stock].get('family')}, not {STOCK[stock]}")
    for wood in NEW_WOODS:
        if wood not in fam or fam[wood].get("common") != f"wild_{wood}" or f"wild_{wood}" not in sp_all:
            out.append(f"wood {wood}: no family with its wild stock in fruit_woods.json")
        if wood not in gen_woods:
            out.append(f"wood {wood}: not in tools/wood/gen_woods.py WOODS")
    for stem in VINE_ID:
        if f'"{VINE_ID[stem]}_vine"' not in wild_java:
            out.append(f"{stem}: {vine_block(stem)} is not registered in OrchardBlocks.java")
    return out
