"""Check effective kitchen recipes, dish families and serving sizes against --index DIR."""
import argparse
import json
from pathlib import Path

import check_foods
import world


def check(pack, foods):
    problems = []
    live = {k: v for k, v in pack.recipes.items()
            if k not in pack.disabled and k.startswith(("wok_and_bowl:", "seeddelight:", "create:",
                "exile_core:", "culturaldelights:", "beachparty:", "crabbersdelight:", "garnished:",
                "farmersdelight:", "farm_and_charm:")) and pack.possible(v)}

    def expect(ok, message):
        if not ok:
            problems.append(message)

    def route(key, output):
        r = live.get(key, {})
        outputs, inputs = world.recipe_io(r, pack) if r else ([], [])
        expect(output in outputs, f"{key} must yield {output}")
        return [set(ids) for _, ids in inputs]

    def family(key, *items):
        for item in items:
            expect(foods.get(item, {}).get("variety") == key, f"{item} needs family {key}")

    for plant, source in [("rice", "farmersdelight:rice"), ("garlic", "ubesdelight:garlic"),
                          ("ginger", "ubesdelight:ginger")]:
        for name in [plant + "item", plant + "seeditem", "pam" + plant + "crop"]:
            old = "pamhc2crops:" + name
            row = pack.last.get(old, {})
            expect(row.get("change") == "merge" and row.get("replaced_by") == source, old)
    for item in ["ubesdelight:ube", "culturaldelights:agave", "expandeddelight:asparagus",
                 "rusticdelight:bell_pepper_red", "wok_and_bowl:sticky_rice"]:
        expect(pack.last.get(item, {}).get("change") == "keep", item)

    salt = "chemlib:sodium_chloride_dust"
    for key, yields in [("culturaldelights:salt", [(4, 1)]), ("create:milling/salt_spike", [(4, 1)]),
                        ("create:crushing/salt_spike", [(7, 1), (1, .5)])]:
        r = live.get(key, {})
        stacks = r.get("results") or [r.get("result", {})]
        expect([(s.get("id"), s.get("count", 1), s.get("chance", 1)) for s in stacks] ==
               [(salt, count, chance) for count, chance in yields], key + " salt yield")
    for kind in "almond cashew chestnut hazelnut macadamia peanut pecan pistachio walnut".split():
        cracked = "garnished:cracked_" + kind
        whole = "garnished:ungarnished_" + kind
        for method in ("crushing", "milling"):
            key = f"garnished:{method}/cracked_{kind}"
            expect(any(whole in ids for ids in route(key, cracked)), key)
        family("raw_nuts", cracked, whole)
        for prefix, group in [("", "garnished"), ("honeyed_", "honeyed"),
                              ("chocolate_glazed_", "chocolate"), ("cinder_", "cinder")]:
            family(group + "_nuts", "garnished:" + prefix + kind)
    for path, source, output in [
            ("cutting/pinecone", "minecraft:spruce_sapling", "seeddelight:pinecone"),
            ("m_pine_nut_kernel", "seeddelight:pinecone", "alexscaves:pine_nuts"),
            ("cutting/cherry", "minecraft:cherry_leaves", "vinery:cherry"),
            ("cooking/cherry_jam_jar", "vinery:cherry", "seeddelight:cherry_jam_jar"),
            ("m_sunflower_seed_toast", "spawn:sunflower_seeds", "seeddelight:sunflower_seed_toast"),
            ("cooking/rosehip_tea", "seeddelight:rosehip", "seeddelight:rosehip_tea")]:
        expect({source} in route("seeddelight:" + path, output), path)
    for fruit in ("cherry", "rosehip"):
        family("fruit_jelly", f"seeddelight:{fruit}_jam_jar")
        family("jelly_sandwich", f"seeddelight:{fruit}_jam_sandwich")
    family("dried_seed", "seeddelight:dried_watermelon_seed", "seeddelight:dried_pumpkin_seed")

    fruit = "crabbersdelight:coconut"
    palms = {fruit, "fishofthieves:coconut"}
    milk, bottle = fruit + "_milk", "minecraft:glass_bottle"
    press = "crabbersdelight:integration/create/compacting/coconut_milk"
    fill = "crabbersdelight:integration/create/filling/coconut_milk"
    drain = "exile_core:beverage/emptying/crabbersdelight/coconut_milk"
    pour = "exile_core:beverage/pouring/crabbersdelight/coconut_milk"
    ingredients = route(milk, milk)
    expect(len(ingredients) == 2 and {bottle} in ingredients and palms in ingredients, "hand coconut milk")
    expect(route(press, milk) == [palms, palms], "press both palms")
    serving = {"id": milk, "amount": 250}
    expect(live.get(press, {}).get("results") == [dict(serving, amount=500)], "press volume")
    expect(serving in live.get(drain, {}).get("results", []) and route(drain, bottle) == [{milk}], drain)
    expect(any(i.get("fluid") == milk and i.get("amount") == 250
               for i in live.get(fill, {}).get("ingredients", [])) and {bottle} in route(fill, milk), fill)
    expect(live.get(pour, {}).get("fluid") == serving and live[pour]["output"]["id"] == milk, pour)
    half = fruit + "_halve"
    expect(route("crabbersdelight:cutting/coconut", half) == [{fruit}], "species-specific halves")
    expect(route("exile_core:pressing/crabbersdelight/coconut_crate", fruit + "_crate") == [{fruit}] * 9,
           "crate must preserve species")
    for name in ("cocoa", "coconut", "honey", "pumpkin", "sweetberries", "melon"):
        item = name + "_cocktail"
        family("palm_cocktail", "beachparty:" + item)
        inputs = route("beachparty:palm_bar_mixing/" + item, "beachparty:" + item)
        if name == "coconut":
            expect({half} in inputs, "palm bar needs the split fruit")

    for block, path, station, count in [("wok", "wok", "pot", 8), ("bamboo_steamer", "steaming", "steamer", 6)]:
        old, new = "wok_and_bowl:" + block, "kaleidoscope_cookery:" + station
        row = pack.last.get(old, {})
        expect(row.get("change") == "cut" and row.get("replaced_by") == new, old)
        recipes = [r for k, r in live.items() if k.startswith(f"wok_and_bowl:exile/{path}/")]
        expect(len(recipes) == count and all(r["type"] == new for r in recipes), path + " station")
    steam = "wok_and_bowl:exile/steaming/"
    for flavour in ("pork", "vegetable"):
        dish = flavour + "_dumplings"
        expect(route(steam + dish, "farmersdelight:dumplings") == [{"wok_and_bowl:raw_" + dish}], dish)
    loose, bowl = "wok_and_bowl:steamed_rice", "farmersdelight:cooked_rice"
    family("plain_rice", loose, bowl)
    expect(foods.get(loose) == foods.get(bowl) and foods.get(bowl, {}).get("calories") == 300, "rice portion")
    for key, item in [(steam + "rice", loose), ("farmersdelight:cooking/cooked_rice", bowl)]:
        inputs = route(key, item)
        expect(len(inputs) == 1 and "farmersdelight:rice" in inputs[0]
               and live[key]["result"].get("count", 1) == 1, key)
    for item in ["wok_and_bowl:steamed_sticky_rice", "wok_and_bowl:vegetable_fried_rice"]:
        expect(item in foods and foods[item].get("variety") != "plain_rice", item)
    rolls = "farm_and_charm:exile/cutting_board_assembly/seaweed_salmon_rolls"
    expect({loose} in route(rolls, "wok_and_bowl:seaweed_salmon_rolls"), rolls)
    return problems


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--index", type=Path, required=True)
    problems = check(world.load(parser.parse_args().index),
                     {k: v for k, (_, v) in check_foods.load_dir("foods").items()})
    if problems:
        raise SystemExit("\n".join(problems))
    print("Regional kitchens OK. Staples, salt, nuts, seeds, milk, cocktails, wok and steamer checked.")
