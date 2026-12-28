"""Check that consolidating a station did not remove both answers. Run with --index DIR."""
import argparse
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_duplicate_recipes as comparison
from check_foods import load_dir


def checks(index):
    recipes = {r.id: r for r in comparison.live_recipes(index)}
    extended = "pamhc2foodextended:"
    for rid in ["create:crafting/kinetics/wrench", "minecraft:iron_trapdoor", "alloyed:crafting/steel_trapdoor",
                "exile_core:dedupe/handcrafted/terracotta_thick_pot", "pamhc2foodcore:tool_bakeware",
                "pamhc2foodcore:cookiesandmilkitem", "pamhc2foodcore:glowberryjuiceitem",
                "farmersdelight:cake_from_milk_bottle", "burnt:burnt_bamboo_mosaic_craft",
                "exile_core:smelting/silver_ingot_from_raw", "exile_core:blasting/silver_ingot_from_ore",
                extended + "figpieitem", extended + "candiedpecansitem"]:
        if rid not in recipes:
            yield f"lost recipe {rid}"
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

