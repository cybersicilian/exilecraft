#!/usr/bin/env python3
"""Weave Cultural Delights (culturaldelights 0.19.8) through the pack. Idempotent.

    python3 -I gen_culturaldelights.py WORKTREE CD_JAR_DIR   (CD_JAR_DIR: the unzipped culturaldelights jar)

Run ledger_culturaldelights.py after build_food.py: build_food.py rewrites food.csv wholesale and drops CD's rows.
The overrides of other mods' recipes CD ships (its oven copies in farmersdelight/, brewinandchewin/, create/, and the
originals it replaced) are not written here; they sit at those mods' paths in the data pack (2026-11-29 wave).

Writes only the files the food-family task owns:
  datapacks/exile-progression/data/culturaldelights/**   (recipes, worldgen off, own tags)
  datapacks/exile-progression/data/exile_core/exile/recipe_rules/progression/culturaldelights.json   (the removals, #969)
  mods/exile-core/.../exile/<dir>/culturaldelights.json    (foods, beverages, skill_xp, furniture, alchemy, garbage)
  docs/progression/ledger/food.csv                         (culturaldelights rows replaced, others untouched)
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/food.csv is kept by hand now. A run on 30 Nov changed a file (3 lines removed).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/food.csv"), "generators/food/gen_culturaldelights.py")
import csv, glob, io, json, os, sys

W, JAR = sys.argv[1], sys.argv[2]
DP = os.path.join(W, "datapacks/exile-progression/data/culturaldelights")
RULES = os.path.join(W, "datapacks/exile-progression/data/exile_core/exile/recipe_rules/progression/culturaldelights.json")
EX = os.path.join(W, "mods/exile-core/src/main/resources/data/exile_core/exile")
CD = "culturaldelights:"


def dump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(json.dumps(obj, indent=2) + "\n")


def jar_recipe(rel):
    return json.load(open(os.path.join(JAR, "data/culturaldelights/recipe", rel + ".json"), encoding="utf-8-sig"))


# ---------------------------------------------------------------- recipes
REMOVE = {
    # corn is Farm & Charm's
    "corn_cob_crate": "corn merged into farm_and_charm:corn (its corn bag is the crate)",
    "corn_kernels": "kernels merged into farm_and_charm:kernels (F&C's crafting makes them)",
    "from_crate/corn_cob": "corn cob crate merged",
    "cutting/corn_kernels": "second route to kernels",
    "cutting/wild_corn": "wild corn merged into Farm & Charm's",
    # butter, cheese, marshmallow, squid: one item each
    "butter": "butter merged into farm_and_charm:butter (crafting bowl)",
    "cheese_block": "cheese merged into Brewin' and Chewin' flaxen cheese",
    "cheese_block_alt": "cheese merged",
    "cutting/cheese_wedge": "cheese merged (B&C cuts its own wheel)",
    "cutting/cheese_wedge_block": "cheese merged",
    "marshmallow": "marshmallow merged into create_confectionery:marshmallow",
    "cooking/marshmallow": "marshmallow merged",
    "marshmallow_on_a_stick": "marshmallow on a stick merged into Confectionery's",
    "cutting/raw_calamari": "squid merged into oceansdelight:tentacles",
    "cutting/raw_calamari_from_glowsquid": "glow squid merged into oceansdelight:tentacles",
    "smelting/cooked_calamari": "calamari merged into minersdelight:tentacles / baked_tentacles",
    "smelting/cooked_calamari_from_campfire": "calamari merged",
    "smelting/cooked_calamari_from_smoking": "calamari merged",
    "smelting/cooked_squid": "cooked squid merged into minersdelight:baked_tentacles",
    "smelting/cooked_squid_from_campfire": "cooked squid merged",
    "smelting/cooked_squid_from_smoking": "cooked squid merged",
    "smelting/cooked_glowsquid": "cooked squid merged",
    "smelting/cooked_glowsquid_from_campfire": "cooked squid merged",
    "smelting/cooked_glowsquid_from_smoking": "cooked squid merged",
    "cutting/jungle_log_cinnamon": "cinnamon merged into expandeddelight:cinnamon (its tree)",
    "cutting/jungle_wood_cinnamon": "cinnamon merged",
    # the vat is cut: the Brewin' and Chewin' keg is the one fermenter
    "vat": "vat cut (the keg is the one fermenter)",
    "aging/chilling/bloody_mary": "bloody mary merged into brewinandchewin:bloody_mary",
    "aging/fermenting/acid": "acid hidden (no job)",
    "aging/fermenting/apple_cider": "cider merged into farmersdelight:apple_cider",
    "aging/fermenting/beer": "beer merged into brewinandchewin:beer",
    "aging/fermenting/cheese_wheel": "cheese merged into B&C flaxen cheese (keg)",
    "aging/fermenting/mead": "mead merged into brewinandchewin:mead",
    "aging/fermenting/wine": "wine merged into vinery:red_wine (Vinery owns wine)",
    "aging/fermenting/glow_wine": "glow wine merged into vinery:glowing_wine",
    "aging/fermenting/poisonous_potato": "second source of poisonous potatoes",
    "aging/fermenting/rotten_tomato": "second source of rotten tomatoes",
    "aging/fermenting/lemon_liqueur": "one route: lemon liqueur is vodka infused in the keg",
    "aging/distilling/vodka": "vodka merged into brewinandchewin:vodka",
    "aging/distilling/rum": "rum merged into brewinandchewin:saccharine_rum",
    "aging/distilling/gin_from_vodka": "one route to gin",
    "aging/distilling/brandy_from_vodka": "one route to brandy (wine is Vinery's aged bottle)",
    # second routes to things that already have one
    "cooking/milk_from_beans": "second source of milk",
    "cooking/raw_pasta": "second route to FD raw pasta (FD cuts it from dough)",
    "baking/eggplant_parmesan": "the plate is served from the eggplant parmesan feast",
    "butterbeer": "butterbeer moves to the keg (aging/fermenting/butterbeer)",
}
# nine tofu stand-ins (barbecue stick to stuffed potato): second recipes for dishes that already have one
REMOVE["tofu/*"] = "tofu stand-in: a second recipe for a dish that already has one"
# CD overrides farmersdelight:pie_crust to need its own (merged) butter; Farmer's Delight's own pie crust is restored at
# data/farmersdelight/recipe/pie_crust.json, so CD's second one is off.
REMOVE["pie_crust_alt"] = "Farmer's Delight's own pie crust is restored"


def ing(x):
    """'#tag', 'item' -> ingredient object."""
    return {"tag": x[1:]} if x.startswith("#") else {"item": x}


def keg(ings, out, count=1, base=None, mb=250, temp=None):
    """A Brewin' and Chewin' keg recipe in its own format: up to three items, empty slots to four. A drink (an
    exile_core fluid, #659) comes out as {mb} of fluid that the keg pours into a bottle; anything else as items.
    base is a fluid tag ('#...') or a fluid id."""
    assert 1 <= len(ings) <= 3, out
    r = {"type": "brewinandchewin:fermenting"}
    if base:
        r["base_fluid"] = {"amount": mb, "ingredient": {"tag": base} if base.startswith("#") else {"id": base},
                           "unit": "millibuckets"}
    r["experience"] = 0.0
    r["ingredients"] = [ing(i) for i in ings] + [[]] * (4 - len(ings))
    r["result"] = {"amount": mb, "id": out} if out.startswith(EX_FLUID) else {"count": count, "id": out}
    if temp is not None:
        r["temperature"] = temp
    if base:
        r["unit"] = "millibuckets"
    r["neoforge:conditions"] = [{"type": "neoforge:mod_loaded", "modid": "brewinandchewin"}]
    return r


EX_FLUID = "exile_core:"   # Exile Core's drink fluids (food/Beverages.java FLUIDS)
BOTTLE, WATER, COLD, WARM = "minecraft:glass_bottle", "#c:water", 2, 4
# CD's own drinks: each ferments, chills or distils to an Exile Core fluid of the same name, poured into a glass
# bottle by the keg (and filled by a spout, emptied by a drain: the beverage table, tools/beverages) (#659)
DRINKS = ["cola", "ginger_beer", "lemonade", "tequila", "gin", "brandy", "whiskey", "lemon_liqueur", "butterbeer",
          "mojito", "margarita"]
F = EX_FLUID
KEG = {
    # chilled at a cold keg (ice nearby) instead of ice in the vat
    "aging/chilling/cola": keg(["minecraft:sugar", "#c:dusts/cinnamon"], F + "cola", base=WATER, temp=COLD),
    "aging/chilling/ice_cream": keg(["minecraft:sugar", "minecraft:snowball", "#c:eggs"], CD + "ice_cream", 2, base="#c:milk", temp=COLD),
    "aging/chilling/margarita": keg(["#c:fruits/lemon", "#c:dusts/salt"], F + "margarita", base=F + "tequila", temp=COLD),
    "aging/chilling/mojito": keg([CD + "mint", "#c:fruits/lemon"], F + "mojito", base="#brewinandchewin:saccharine_rum", temp=COLD),
    # spirits at a warm keg (a fire under it)
    "aging/distilling/brandy": keg(["minecraft:sweet_berries", "minecraft:apple"], F + "brandy", base=WATER, temp=WARM),
    "aging/distilling/lemon_liqueur_from_vodka": keg(["#c:fruits/lemon", "minecraft:sugar"], F + "lemon_liqueur", base="#brewinandchewin:vodka", temp=WARM),
    "aging/distilling/tequila": keg([CD + "agave", CD + "agave"], F + "tequila", base=WATER, temp=WARM),
    "aging/distilling/whiskey": keg(["#c:crops/wheat", "minecraft:sugar"], F + "whiskey", base="#brewinandchewin:beer", temp=WARM),
    "aging/fermenting/gin": keg(["#c:crops/potato", "minecraft:sweet_berries"], F + "gin", base=WATER, temp=WARM),
    "aging/fermenting/butterbeer": keg(["#c:butter", "#c:dusts/cinnamon"], F + "butterbeer", base="#brewinandchewin:beer", temp=WARM),
    # plain fermenting
    "aging/fermenting/ginger_beer": keg(["#c:crops/ginger", "minecraft:sugar"], F + "ginger_beer", base=WATER),
    "aging/fermenting/vinegar": keg(["minecraft:sugar", "minecraft:brown_mushroom", BOTTLE], CD + "vinegar", base=WATER),
    "aging/fermenting/pickle": keg(["#c:crops/cucumber", "#c:crops/cucumber", CD + "vinegar"], CD + "pickle", 2),
    "aging/fermenting/pickled_egg": keg(["#c:eggs", "#c:eggs", CD + "vinegar"], CD + "pickled_egg", 2),
}
POT = {  # tofu: soy curd boiled in the pot (no keg slot for three beans and salt)
    "aging/fermenting/tofu": {
        "type": "farmersdelight:cooking", "cookingtime": 200, "experience": 0.0,
        "ingredients": [ing(CD + "beans"), ing(CD + "beans"), ing(CD + "beans"), ing("#c:dusts/salt")],
        "recipe_book_tab": "misc", "result": {"count": 1, "id": CD + "tofu"}},
}
# references inside kept recipes that move to the kept item's tag
SWAP = {
    CD + "cinnamon": {"tag": "c:dusts/cinnamon"},
    CD + "butter": {"tag": "c:butter"},
    CD + "corn_cob": {"tag": "c:crops/corn"},
    CD + "corn_kernels": {"tag": "culturaldelights:corn_kernels"},
    CD + "raw_calamari": {"tag": "c:foods/tentacles"},
    "minecraft:emerald": {"item": "minecraft:glow_berries"},   # rule 8: no emeralds (magic beans)
}


def swap(o):
    if isinstance(o, list):
        return [swap(x) for x in o]
    if isinstance(o, dict):
        if set(o) == {"item"} and isinstance(o["item"], str) and o["item"] in SWAP:
            return dict(SWAP[o["item"]])
        return {k: swap(v) for k, v in o.items()}
    return o


def recipes():
    """Removals go to Exile Core's recipe rules (docs/recipe-rules.md, #606), not one neoforge:false file each (#969)."""
    rdir = os.path.join(DP, "recipe")
    dump(RULES, {"_comment": "Generated by tools/progression/generators/food/gen_culturaldelights.py (the vat, merged "
                             "items and second routes). Edit the generator, not this file.",
                 "remove": sorted(CD + rel for rel in REMOVE)})
    written = {}
    for rel, body in {**KEG, **POT}.items():
        written[rel] = ("rewritten", "keg" if rel in KEG else "pot", body)
    for f in glob.glob(os.path.join(JAR, "data/culturaldelights/recipe/**/*.json"), recursive=True):
        rel = os.path.relpath(f, os.path.join(JAR, "data/culturaldelights/recipe"))[:-5]
        if rel in written or rel in REMOVE or rel.startswith("tofu/"):
            continue
        body = jar_recipe(rel)
        new = swap(body)
        if new != body:
            if "experience" in new:
                new["experience"] = 0.0
            written[rel] = ("retagged", "kept item's tag", new)
    for rel, (_, _, body) in written.items():
        dump(os.path.join(rdir, rel + ".json"), body)
    return written


# ---------------------------------------------------------------- worldgen, tags
def worldgen_and_tags():
    # wild corn is Farm & Charm's (its wild corn generates in plains, savanna and badlands)
    dump(os.path.join(DP, "neoforge/biome_modifier/add_wild_corn.json"), {"type": "neoforge:none"})
    T = os.path.join(DP, "tags")
    dump(os.path.join(T, "item/corn_kernels.json"),
         {"replace": False, "values": [{"id": "farm_and_charm:kernels", "required": False}]})
    # white eggplants grow on the eggplants crop; Cultural Delights has no white_eggplants block
    seasons = {  # (blocks, items)
        "spring": (["beans", "budding_beans", "rope_beans", "stick_beans", "wild_beans", "mint"],
                   ["beans", "mint"]),
        "summer": (["beans", "budding_beans", "rope_beans", "stick_beans", "wild_beans", "cucumbers",
                    "wild_cucumbers", "eggplants", "wild_eggplants", "mint", "agave",
                    "avocado_sapling", "avocado_pit", "lemon_sapling"],
                   ["beans", "cucumber_seeds", "eggplant_seeds", "mint", "agave", "avocado_pit",
                    "avocado_sapling", "lemon_sapling"]),
        "autumn": (["eggplants", "wild_eggplants", "agave"],
                   ["eggplant_seeds", "agave"]),
    }
    for s, (blocks, items) in seasons.items():
        dump(os.path.join(T, f"block/seasons/{s}_crops.json"), {"replace": False, "values": [CD + b for b in blocks]})
        dump(os.path.join(T, f"item/seasons/{s}_crops.json"), {"replace": False, "values": [CD + i for i in items]})
    produce = ["cucumber", "eggplant", "white_eggplant", "avocado", "lemon", "bean_pod", "beans"]
    meals = ["refried_beans", "tortilla", "chicken_taco", "fish_taco", "beef_burrito", "pork_wrap", "empanada",
             "elote", "creamed_corn", "hot_dog", "corn_dog", "snag", "fish_and_chips", "mutton_sandwich",
             "eggplant_burger", "poached_eggplants", "spicy_curry", "cinnamon_mint_curry", "hearty_salad",
             "rice_ball", "egg_roll", "midori_roll", "chicken_roll", "tropical_roll", "calamari_roll",
             "pufferfish_roll", "avocado_toast", "buttered_toast", "rustic_loaf", "lemon_muffin", "chocolate_muffin",
             "pickle", "pickled_egg", "popcorn_bucket"]
    dump(os.path.join(T, "item/commodities/produce.json"), {"replace": False, "values": [CD + i for i in produce]})
    dump(os.path.join(T, "item/commodities/meals.json"), {"replace": False, "values": [CD + i for i in meals]})


# ---------------------------------------------------------------- Exile Core food table
R, CF, CK, CX = "raw", "campfire", "cooked", "complex"


def row(c, cb, p, f, v, t, g, **x):
    return dict(calories=c, carbs=cb, protein=p, fat=f, vitamins=v, tier=t, group=g, **x)


FOODS = {
    # produce and cuts (raw)
    "cucumber": row(50, 2, 0, 0, 6, R, "fruit"),
    "cut_cucumber": row(25, 1, 0, 0, 3, R, "fruit"),
    "eggplant": row(80, 4, 1, 0, 6, R, "fruit"),
    "white_eggplant": row(60, 3, 1, 0, 5, R, "fruit"),
    "cut_eggplant": row(30, 1, 0, 0, 3, R, "fruit"),
    "avocado": row(250, 3, 2, 12, 8, R, "fruit"),
    "cut_avocado": row(120, 1, 1, 6, 4, R, "fruit"),
    "lemon": row(20, 2, 0, 0, 10, R, "fruit"),
    "bean_pod": row(150, 6, 6, 1, 4, R, "fruit"),
    "beans": row(60, 3, 3, 0, 2, R, "root", poison=0.1),
    "corn_dough": row(100, 6, 1, 0, 0, R, "bread", poison=0.1),
    "raw_sausage": row(150, 0, 5, 6, 0, R, "raw_meat", poison=0.2),
    # one ingredient over fire or smoke
    "smoked_eggplant": row(450, 8, 2, 1, 8, CF, "cooked"),
    "smoked_white_eggplant": row(200, 4, 1, 0, 5, CF, "cooked"),
    "smoked_cut_eggplant": row(220, 4, 1, 0, 4, CF, "cooked"),
    "smoked_tomato": row(150, 4, 1, 0, 8, CF, "cooked"),
    "cooked_sausage": row(300, 0, 8, 9, 0, CF, "cooked"),
    "popcorn": row(60, 3, 0, 0, 0, CF, "preserved"),
    "tortilla": row(250, 10, 2, 1, 0, CF, "bread"),
    "tortilla_chips": row(120, 5, 1, 1, 0, CF, "preserved"),
    # one technique at a kitchen station
    "tofu": row(400, 2, 12, 5, 2, CK, "cooked"),
    "refried_beans": row(300, 10, 6, 2, 4, CK, "cooked"),
    "fried_potato": row(150, 6, 1, 3, 2, CK, "cooked"),
    "creamed_corn": row(450, 12, 3, 4, 6, CK, "cooked"),
    "elote": row(500, 12, 3, 5, 6, CK, "cooked"),
    "poached_eggplants": row(600, 8, 6, 4, 10, CK, "cooked"),
    "lemonade": row(150, 9, 0, 0, 10, CK, "fruit"),
    "buttered_toast": row(300, 8, 1, 4, 0, CK, "bread"),
    "avocado_toast": row(300, 6, 2, 5, 4, CK, "bread"),
    "cheese_cracker": row(80, 2, 1, 1, 0, CK, "preserved", variety="cracker"),
    "cinnamon_cracker": row(80, 3, 0, 1, 0, CK, "preserved", variety="cracker"),
    "wafer": row(80, 3, 0, 1, 0, CK, "preserved"),
    "chips_with_cheese": row(450, 10, 4, 6, 1, CK, "cooked"),
    "cheesy_chip_wrap": row(600, 14, 5, 7, 2, CK, "cooked", variety="wrap"),
    "pork_wrap": row(750, 12, 10, 7, 6, CK, "cooked", variety="wrap"),
    "chicken_taco": row(750, 12, 10, 5, 6, CK, "cooked", variety="taco"),
    "fish_taco": row(750, 12, 10, 5, 6, CK, "cooked", variety="taco"),
    "empanada": row(450, 8, 6, 5, 4, CK, "cooked"),
    "hot_dog": row(750, 12, 9, 9, 2, CK, "cooked"),
    "corn_dog": row(550, 10, 6, 8, 1, CK, "cooked"),
    "snag": row(600, 10, 8, 8, 2, CK, "cooked"),
    "mutton_sandwich": row(750, 12, 11, 7, 4, CK, "cooked"),
    "eggplant_burger": row(900, 16, 6, 6, 10, CK, "cooked"),
    "hearty_salad": row(550, 8, 4, 6, 14, CK, "fruit"),
    "popcorn_bucket": row(450, 18, 1, 6, 0, CK, "preserved"),
    "rice_ball": row(220, 6, 3, 1, 1, CK, "raw_fish", variety="roll"),
    "egg_roll": row(400, 6, 6, 4, 1, CK, "cooked", variety="roll"),
    "midori_roll": row(1000, 24, 4, 10, 12, CK, "fruit", variety="roll"),
    "midori_roll_slice": row(500, 12, 2, 5, 6, CK, "fruit", variety="roll"),
    "chicken_roll": row(1200, 24, 14, 6, 6, CK, "cooked", variety="roll"),
    "chicken_roll_slice": row(600, 12, 7, 3, 3, CK, "cooked", variety="roll"),
    "tropical_roll": row(500, 8, 6, 2, 2, CK, "raw_fish", variety="roll"),
    "pufferfish_roll": row(500, 8, 6, 2, 2, CK, "raw_fish", poison=0.3, variety="roll"),
    "calamari_roll": row(500, 8, 6, 2, 2, CK, "raw_fish", poison=0.1, variety="roll"),
    "pickle": row(40, 2, 0, 0, 4, CK, "preserved"),
    "cut_pickle": row(20, 1, 0, 0, 2, CK, "preserved"),
    "pickled_egg": row(200, 0, 6, 5, 1, CK, "preserved"),
    "lemon_muffin": row(400, 12, 2, 5, 3, CK, "bread", variety="muffin"),
    "chocolate_muffin": row(400, 12, 2, 6, 1, CK, "bread", variety="muffin"),
    "rustic_loaf_slice": row(160, 7, 1, 0, 0, CK, "bread"),
    "rustic_loaf": row(1300, 56, 8, 2, 0, CK, "bread"),
    "ice_cream": row(350, 9, 3, 6, 1, CK, "cooked", variety="ice_cream"),
    # drinks (all served in a bottle; spirits keep forever)
    "ginger_beer": row(150, 8, 0, 0, 2, CK, "preserved"),
    "cola": row(150, 9, 0, 0, 0, CK, "preserved"),
    "vinegar": row(20, 1, 0, 0, 0, CK, "never"),
    "tequila": row(150, 0, 0, 0, 0, CK, "never"),
    "gin": row(150, 0, 0, 0, 0, CK, "never"),
    "brandy": row(170, 1, 0, 0, 0, CK, "never"),
    "whiskey": row(170, 0, 0, 0, 0, CK, "never"),
    "lemon_liqueur": row(200, 6, 0, 0, 2, CK, "never"),
    "butterbeer": row(300, 9, 1, 4, 1, CK, "preserved"),
    "mojito": row(200, 6, 0, 0, 4, CK, "cooked"),
    "margarita": row(200, 4, 0, 0, 4, CK, "cooked"),
    # complex: assembled from intermediates, with a table effect
    "beef_burrito": row(1100, 20, 14, 10, 8, CX, "cooked", table_effect="sure_foot"),
    "fish_and_chips": row(1200, 18, 14, 14, 4, CX, "cooked", table_effect="taut_line"),
    "spicy_curry": row(1000, 18, 12, 8, 10, CX, "cooked", table_effect="warm_belly"),
    "cinnamon_mint_curry": row(1100, 18, 14, 8, 10, CX, "cooked", table_effect="warm_belly"),
    "sausages_and_mash": row(1000, 16, 12, 12, 6, CX, "cooked", table_effect="warm_belly"),
    "eggplant_parmesan": row(1000, 18, 8, 10, 12, CX, "cooked", table_effect="steady_hands"),
    "eggplant_parmesan_block": row(4000, 72, 32, 40, 48, CX, "cooked", table_effect="steady_hands"),
    "exotic_roll_medley": row(2400, 48, 30, 8, 24, CX, "raw_fish", table_effect="taut_line"),
    "butterscotch_cinnamon_pie": row(3200, 64, 6, 32, 4, CX, "bread", table_effect="green_thumb"),
    "butterscotch_cinnamon_pie_slice": row(800, 16, 1, 8, 1, CX, "bread", table_effect="green_thumb", variety="pie_slice"),
}


def exile_core():
    dump(os.path.join(EX, "foods/culturaldelights.json"), {CD + k: v for k, v in FOODS.items()})
    # the kitchen bottle of the pack's one plant oil (Diesel's fluid), so a spout fills and a drain empties it
    bev = {CD + "cooking_oil": {"fluid": "createdieselgenerators:plant_oil", "mb": 250, "container": BOTTLE}}
    bev.update({CD + d: {"fluid": F + d, "mb": 250, "container": BOTTLE} for d in DRINKS})
    dump(os.path.join(EX, "beverages/culturaldelights.json"), bev)
    farm = {}
    for b in ["cucumbers", "eggplants", "beans", "rope_beans", "stick_beans"]:
        farm[CD + b] = {"xp": 3, "calories": 2}
    for b in ["wild_cucumbers", "wild_eggplants", "wild_beans"]:
        farm[CD + b] = {"xp": 2, "calories": 1}
    for b in ["mint", "agave"]:
        farm[CD + b] = {"xp": 1, "calories": 1}
    dump(os.path.join(EX, "skill_xp/culturaldelights.json"), {"skill": "farming", "entries": farm})
    furn = {CD + "oven": {"category": "stove", "value": 7, "room": "kitchen", "act": 1},
            CD + "beanstalk_cabinet": {"category": "storage", "value": 4, "room": "kitchen", "act": 1}}
    for c in ["brick_counter", "ash_brick_counter", "silt_brick_counter"]:
        furn[CD + c] = {"category": "counter", "value": 4, "room": "kitchen", "act": 1}
    dump(os.path.join(EX, "furniture/culturaldelights.json"), furn)
    dump(os.path.join(EX, "alchemy_ingredients/culturaldelights.json"), {
        "_comment": "Cultural Delights herbs on the Alchemy map: mint is a cooling herb (north, like frostspine), "
                    "agave a desert succulent (east and down, like cactus).",
        "ingredients": {
            "mint": {"items": [CD + "mint"], "path": [[0, 2.5], [0.5, -0.5]]},
            "agave": {"items": [CD + "agave"], "path": [[1.5, -0.5], [0, -0.5]]},
        }})
    # bowls, bottles and buckets go back to the player; stews leave scraps (as the shared table's rule)
    dump(os.path.join(EX, "garbage/culturaldelights.json"), {
        "_comment": "Cultural Delights dishes that leave scraps (bowl and plate food, the popcorn bucket's paper).",
        "sources": {CD + k: {"garbage": 1} for k in [
            "refried_beans", "creamed_corn", "poached_eggplants", "spicy_curry", "cinnamon_mint_curry",
            "sausages_and_mash", "eggplant_parmesan", "hearty_salad", "fish_and_chips", "chips_with_cheese",
            "popcorn_bucket", "elote", "corn_dog"]}})


if __name__ == "__main__":
    rec = recipes()
    worldgen_and_tags()
    exile_core()
    from collections import Counter
    print(Counter(v[0] for v in rec.values()), len(REMOVE), "removed by the recipe rules,", len(FOODS), "foods")
