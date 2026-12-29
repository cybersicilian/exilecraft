"""Check that consolidating a station did not remove both answers. Run with --index DIR."""
import argparse
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_duplicate_recipes as comparison
from check_foods import load_dir


def checks(index):
    recipes = {r.id: r for r in comparison.live_recipes(index)}
    if not any(recipe.out == "create:goggles" for recipe in recipes.values()):
        yield "lost engineer's goggles for the wearable and helmet fitting"
    for rid, recipe in recipes.items():
        if recipe.out.startswith("creategoggles:"):
            yield f"obsolete goggle gear from {rid}"
    for recipe in recipes.values():
        if recipe.out.startswith("immersive_armors:"):
            yield f"raw armour competes with Tinkers looks in {recipe.id}"
    extended = "pamhc2foodextended:"
    for rid in ["create:crafting/kinetics/wrench", "minecraft:iron_trapdoor", "alloyed:crafting/steel_trapdoor",
                "exile_core:dedupe/handcrafted/terracotta_thick_pot", "pamhc2foodcore:tool_bakeware",
                "pamhc2foodcore:cookiesandmilkitem", "pamhc2foodcore:glowberryjuiceitem",
                "farmersdelight:cake_from_milk_bottle", "burnt:burnt_bamboo_mosaic_craft",
                "exile_core:smelting/silver_ingot_from_raw", "exile_core:blasting/silver_ingot_from_ore",
                extended + "figpieitem", extended + "candiedpecansitem"]:
        if rid not in recipes:
            yield f"lost recipe {rid}"
    board = recipes.get("supplementaries:blackboard")
    if (board is None or board.out != "supplementaries:blackboard" or board.count != 2
            or board.where != "exile_core:crafting_stump"
            or sum(cell == {"chalk:chalk"} for cell in board.cells) != 1):
        yield "lost the two slates made with a chalk stick"
    for rid in ("chalk:chalk", "chalk:chalk_box", "supplementaries:jar", "supplementaries:pedestal",
                "exile_legends:notice_board"):
        if rid not in recipes or recipes[rid].out != rid or recipes[rid].where != "exile_core:crafting_stump":
            yield f"missing display or marking recipe at the stump {rid}"
    for recipe in recipes.values():
        if recipe.out in ("supplementaries:notice_board", "supplementaries:item_shelf"):
            yield f"retired display from {recipe.id}"
    batch = recipes.get("quark:building/crafting/rusty_iron_plate_from_iron_plate")
    if (batch is None or batch.out != "quark:rusty_iron_plate" or batch.count != 8
            or batch.where != "exile_core:crafting_stump"
            or sum("quark:iron_plate" in cell for cell in batch.cells) != 8
            or not any("minecraft:water_bucket" in cell for cell in batch.cells)):
        yield "lost the eight-plate rust bath"
    if "quark:building/crafting/rusty_iron_plate" in recipes:
        yield "water rusts iron ingots directly into finished plates"
    for rid, recipe in recipes.items():
        if rid.startswith("burnt:") and recipe.station in {"minecraft:smoking", "minecraft:smelting"}:
            yield f"retired wood or kitchen route {rid}"
        if rid.startswith("immersive_weathering:charred_"):
            yield f"charred finish bypasses the kiln {rid}"
    for name in ("baked_apple_recipe", "cooked_red_mushroom_block_smoker", "cooked_brown_mushroom_block_smoker",
                 "cooked_mushroom_stem_smoker"):
        recipe = recipes.get("burnt:" + name)
        if recipe is None or recipe.station != "minecraft:campfire_cooking":
            yield f"lost campfire route {name}"
    mosaics = [r.id for r in recipes.values() if r.out == "burnt:burnt_bamboo_mosaic_planks"]
    if mosaics != ["burnt:burnt_bamboo_mosaic_craft"]:
        yield f"expected one burnt bamboo mosaic recipe, got {mosaics}"
    for path in ["figbaritem", "pralinesitem", "chocovoxelsitem"]:
        if extended + path in recipes:
            yield f"obsolete recipe still active {path}"
    for rid, item in [("minecraft:hopper", "minecraft:hopper"),
                      ("create:crafting/kinetics/chute", "create:chute"),
                      ("create:crafting/logistics/andesite_funnel", "create:andesite_funnel")]:
        if rid not in recipes or recipes[rid].out != item:
            yield f"lost transport part {item}"
    for rid in ["exile_core:factory_port", "exile_core:brass_yield_upgrade"]:
        if rid not in recipes or not any("minecraft:hopper" in cell for cell in recipes[rid].cells):
            yield f"lost machine-part use {rid}"
    for recipe in recipes.values():
        if recipe.out in ("minecraft:hopper_minecart", "minecraft:crafter"):
            yield f"retired machine returns via {recipe.id}"
    foods = {k: row for k, (_, row) in load_dir("foods").items()}
    for fruit, filling in [("blackberry", "twilightdelight:blackberry_jelly"), ("peach", "fruitsdelight:peach_jam")]:
        pie = extended + fruit + "pieitem"
        cobbler = extended + fruit + "cobbleritem"
        if pie not in recipes or cobbler not in recipes:
            yield f"lost {fruit} preparation"
            continue
        if not any(filling in cell for cell in recipes[cobbler].cells):
            yield f"{fruit} cobbler lacks its prepared filling"
        if foods[cobbler]["tier"] != "complex" or foods[pie]["tier"] == "complex":
            yield f"{fruit} preparations no longer distinguish the extra work"
    for group, minimum in [("iced_coffee", 7), ("milk_tea", 25)]:
        members = [i for i, row in foods.items() if i.startswith("createcafe:") and row.get("variety") == group]
        if len(members) < minimum:
            yield f"missing {group} flavours, found {len(members)}"
    print(f"{len(recipes)} station recipes and {len(foods)} food records checked")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--index", required=True)
    problems = list(checks(parser.parse_args().index))
    for p in problems:
        print(p)
    raise SystemExit(bool(problems))
