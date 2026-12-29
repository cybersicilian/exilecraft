"""Check actual ingredients, serving sizes and act gates across the café, kettle and expedition dishes."""
import argparse
from collections import Counter, defaultdict
from pathlib import Path

import build
import check_foods
import food_servings
import world

CAFE = "createcafe:"
CUP = CAFE + "boba_cup"
APPLE = "minecraft:enchanted_golden_apple"
ANCIENT = "goetydelight:ancient_enchanted_golden_apple"


def check(pack):
    foods = {i: row for i, (_, row) in check_foods.load_dir("foods").items()}
    errors = []
    live = {k: v for k, v in pack.recipes.items() if k not in pack.disabled and pack.possible(v)}

    def expect(valid, reason):
        if not valid:
            errors.append(reason)

    def present(item):
        return item in pack.items and pack.last.get(item, {}).get("change") not in build.HIDDEN

    def act(item):
        return str(pack.last.get(item, {}).get("act", ""))

    def available(recipe):
        for condition in recipe.get("neoforge:conditions", []):
            value = condition.get("value", {})
            if condition["type"] == "neoforge:not" and value.get("type") == "neoforge:tag_empty":
                if not pack.resolve(world.tag_key(value["tag"])):
                    return False
        return True

    flavors = {i for i, v in foods.items() if i.startswith(CAFE) and v.get("variety") == "milk_tea"}
    expect(len(flavors) == 36, "missing a milk tea")
    mixers = defaultdict(set)
    fills, drains, kegs = Counter(), Counter(), Counter()
    for k, r in live.items():
        kind = r.get("type")
        if kind == "create:mixing" and k.startswith(CAFE) and available(r):
            fluid = r["results"][0].get("id", "")
            if not fluid.endswith("_tea"):
                continue
            fruit = {"ingredients": [r["ingredients"][0]]}
            sources = {i for _, ids in world.recipe_io(fruit, pack)[1] for i in ids}
            kept = {i for i in sources if present(i)}
            if not kept:
                continue
            expect(not mixers[fluid].intersection(kept), "duplicate mixer " + k)
            mixers[fluid].update(kept)
            expect(r.get("heat_requirement") == "heated" and r["ingredients"][1:] == [
                {"type": "neoforge:tag", "tag": "c:milk", "amount": 250},
                {"type": "neoforge:single", "fluid": "create_confectionery:caramel", "amount": 250}]
                and r["results"] == [{"id": fluid, "amount": 500}], "mixer cost " + k)
        elif kind == "create:filling" and r.get("results"):
            item = r["results"][0].get("id")
            if item in flavors:
                fills[item] += 1
                expect(r["ingredients"] == [{"item": CUP}, {"type": "neoforge:single", "amount": 250,
                       "fluid": item.replace("_milk_tea", "_tea")}] and r["results"] == [{"id": item}], k)
        elif kind == "create:emptying" and r.get("ingredients"):
            first = r["ingredients"][0]
            item = first.get("item") if isinstance(first, dict) else None
            if item in flavors:
                drains[item] += 1
                expect(r["results"] == [{"id": CUP}, {"amount": 250, "id": item.replace("_milk_tea", "_tea")}], k)
        elif kind == "brewinandchewin:keg_pouring":
            item = r.get("output", {}).get("id")
            if item in flavors:
                kegs[item] += 1
                expect(r["container"] == {"count": 1, "id": CUP} and r["output"].get("count") == 1
                       and r["fluid"] == {"amount": 250, "id": item.replace("_milk_tea", "_tea")}, k)
    expect(set(mixers) == {k.replace("_milk_tea", "_tea") for k in flavors}, "offered and mixable teas disagree")
    expect({"herbalbrews:lavender_blossom", "minecraft:lilac"} <= mixers[CAFE + "lavender_tea"], "lavender")
    for item in flavors:
        expect(present(item) and act(item) == "3" and str(pack.last[item].get("level")) == "20", item + " gate")
        expect(foods[item] == foods[CAFE + "apple_milk_tea"], item + " food")
        expect(fills[item] == drains[item] == kegs[item] == 1, item + " serving routes")
    kettle = {k for k in live if k.startswith("herbalbrews:kettle_brewing/") and k.endswith("_tea")}
    expect(len(kettle) == 7, "hand steeping")
    expect(all(pack.last["herbalbrews:" + k]["change"] == "merge"
               for k in ("coffee", "coffee_beans", "milk_coffee")), "duplicate coffee")
    ritual = live["goetydelight:ritual/ancient_enchanted_golden_apple"]
    expect(ritual["activation_item"] == {"item": APPLE} and ritual["entity_to_sacrifice"]["tag"] == "goetydelight:villager"
           and ritual["soulCost"] >= 10 and act(ANCIENT) == act(APPLE) == "5"
           and ritual["result"] == {"count": 2, "id": ANCIENT}, "treasure apple ritual")
    expect(Counter(v["item"] for v in ritual["ingredients"]) == Counter({
        "minecraft:gold_block": 8, "goety:mystic_core": 1, "goetydelight:ruby_syrup": 1,
        "goety:quick_growing_seed": 1}), "ritual offerings")
    for dish in ("eden_apple_tart", "alchemist_cooking/eden_baked_apple"):
        recipe = live["farmers_spell:" + dish]
        items = {i for _, ids in world.recipe_io(recipe, pack)[1] for i in ids}
        expect({"minecraft:golden_apple", "farmers_spell:wsip_butter", "farmers_spell:amethyst_sugar"} <= items, dish)
    for name in ("cherry_cake", "cherry_cheese_pie", "lantern_fruit_cheesecake"):
        whole = "trailandtales_delight:" + name
        recipe = live[whole + "_from_slices"]
        expect(act(whole) == act(whole + "_slice") == act("expandeddelight:cheese_slice") == "2", name)
        expect(sum(c != " " for c in "".join(recipe["pattern"])) == food_servings.portions(whole) == 4, name)
    expect(act("goetydelight:royal_cake") == act("goetydelight:royal_cake_block") == "8", "royal cake")
    forest = "twilightdelight:twilight_cake"
    expect({"item": "twilightforest:duskberry"} in live[forest]["key"].values()
           and act(forest) == act("twilightforest:duskberry") == "4", "forest cake")
    return errors


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--index", type=Path, required=True)
    problems = check(world.load(parser.parse_args().index))
    if problems:
        raise SystemExit("\n".join(problems))
    print("Café, kettle, altar and expedition foods OK.")
