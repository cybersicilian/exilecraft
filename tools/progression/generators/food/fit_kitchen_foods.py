#!/usr/bin/env python3
"""Food-table rows for Expanded Delight and Kaleidoscope Cookery (#662). Safe to re-run.

    python3 tools/progression/generators/food/fit_kitchen_foods.py --index DIR

Writes mods/exile-core/src/main/resources/data/exile_core/exile/foods/{expandeddelight,kaleidoscope_cookery}.json:
one row per edible item the food ledger keeps. Each dish's row is read from its recipe by dish_stats.Kitchen (the sum
of its ingredients' rows, changed by its technique), so dishes differ as their ingredients do; produce and anything a
recipe can't explain (cheese aged in a cask, a crop) has a row in OVERRIDE below. The rest of the food table is
read as the ingredients' source and never written.
"""
import csv, fnmatch, glob, json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
sys.path.insert(0, HERE)
import world  # noqa: E402
from repo_paths import CONTENT_INDEX  # noqa: E402
from dish_stats import Kitchen, load_rows, row  # noqa: E402

FOODS = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/foods")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/food.csv")
ED, KC = "expandeddelight", "kaleidoscope_cookery"

# Edible items no tag marks as food (Expanded Delight tags only some of its own).
ED_FOODS = """apple_juice asparagus asparagus_and_bacon_cheesy asparagus_frittata asparagus_mushroom_pasta asparagus_soup
asparagus_soup_creamy baked_sweet_potato berry_sweet_roll cheese_sandwich cheese_slice cheese_wheel chili_pepper
chili_pepper_salmon chocolate_cookie cinnamon_apples cinnamon_rice cranberries cranberry_chicken cranberry_cobbler
cranberry_cobbler_slice cranberry_goat_cheese_toast cranberry_jelly cranberry_jelly_sandwich cranberry_juice
glow_berry_jelly glow_berry_jelly_sandwich glow_berry_juice glow_berry_sweet_roll goat_cheese_beetroot_salad
goat_cheese_slice goat_cheese_wheel goat_milk_bottle grilled_cheese honeyed_goat_cheese_tart
honeyed_goat_cheese_tart_slice mac_and_cheese peanut peanut_butter peanut_butter_honey_sandwich peanut_butter_sandwich
peanut_honey_soup peanut_salad peperonata snickerdoodle sugar_cookie sweet_berry_jelly sweet_berry_jelly_sandwich
sweet_berry_juice sweet_potato sweet_potato_casserole sweet_potato_salad""".split()
KC_DRINKS = "barley_tea biluochun butter_tea clay_pot_milk_tea flower_tea mystery_tea oolong sakura_fubuki tieguanyin".split()
KC_EXTRA = ["cold_cut_ham_slices"] + KC_DRINKS

R, CF, CK = "raw", "campfire", "cooked"
OVERRIDE = {
    # Expanded Delight produce
    f"{ED}:asparagus": row(40, 2, 1, 0, 5, R, "root"),
    f"{ED}:chili_pepper": row(30, 1, 0, 0, 6, R, "fruit"),
    f"{ED}:cranberries": row(60, 4, 0, 0, 6, R, "fruit"),
    f"{ED}:peanut": row(130, 2, 3, 5, 2, R, "preserved"),
    f"{ED}:sweet_potato": row(110, 6, 1, 0, 4, R, "root"),
    # milk aged in a cask (no recipe): a whole wheel, cut into four slices
    f"{ED}:cheese_wheel": row(1600, 8, 48, 40, 8, CK, "preserved"),
    f"{ED}:goat_cheese_wheel": row(1500, 8, 44, 40, 10, CK, "preserved"),
    f"{ED}:goat_milk_bottle": row(130, 3, 3, 4, 2, R, "raw_meat"),
    # Kaleidoscope Cookery: brewed teas are water and leaf; the milk teas carry the milk
    f"{KC}:barley_tea": row(20, 1, 0, 0, 2, CK, "fruit"),
    f"{KC}:biluochun": row(5, 0, 0, 0, 4, CK, "fruit"),
    f"{KC}:oolong": row(5, 0, 0, 0, 3, CK, "fruit"),
    f"{KC}:tieguanyin": row(5, 0, 0, 0, 3, CK, "fruit"),
    f"{KC}:sakura_fubuki": row(15, 1, 0, 0, 5, CK, "fruit"),
    f"{KC}:flower_tea": row(10, 1, 0, 0, 5, CK, "fruit"),
    f"{KC}:mystery_tea": row(10, 0, 0, 0, 1, CK, "fruit", poison=0.2),
    f"{KC}:butter_tea": row(220, 1, 2, 10, 1, CK, "cooked"),
    f"{KC}:clay_pot_milk_tea": row(160, 6, 3, 4, 2, CK, "cooked"),
    f"{KC}:cold_cut_ham_slices": row(150, 0, 6, 4, 0, CK, "preserved"),
    f"{KC}:caterpillar": row(50, 0, 4, 1, 0, R, "raw_meat", poison=0.2),
    # the wok's failures: what comes out when a stir-fry goes wrong
    f"{KC}:dark_cuisine": row(60, 1, 0, 0, 0, CK, "cooked", poison=0.4),
    f"{KC}:suspicious_stir_fry": row(250, 4, 3, 5, 1, CK, "cooked", poison=0.3),
}
# Rice bowls are assembled in the world (a stir-fry spooned onto a bowl of rice), so no recipe names them.
COMPOSED = {f"{KC}:{dish}_rice_bowl": [f"{KC}:{dish}", "farmersdelight:cooked_rice"] for dish in
            ("braised_beef", "fish_flavored_shredded_pork", "scramble_egg_with_tomatoes", "stir_fried_pork_with_peppers",
             "sweet_and_sour_pork")}


def ledger_kept(mod):
    rows = [r for r in csv.DictReader(open(LEDGER, encoding="utf-8")) if r["mod"] == mod]

    def change(i):
        c = None
        for r in rows:  # later rows win, as in build.py
            if fnmatch.fnmatchcase(i, r["item"]):
                c = r["change"]
        return c
    return lambda i: change(i) not in ("cut", "hide", "merge")


def main(argv):
    w = world.load(argv[argv.index("--index") + 1] if "--index" in argv else CONTENT_INDEX)
    mine = {os.path.join(FOODS, m + ".json") for m in (ED, KC)}
    base = load_rows(p for p in sorted(glob.glob(os.path.join(FOODS, "*.json"))) if p not in mine)
    kitchen = Kitchen(w, {**base, **OVERRIDE})
    for item, parts in COMPOSED.items():
        kitchen.compose(item, parts)
    meals = w.tags.get(f"{KC}:item/meals", set())
    edible = {ED: [f"{ED}:{n}" for n in ED_FOODS],
              KC: sorted(meals | {f"{KC}:{n}" for n in KC_EXTRA})}
    for mod, ids in edible.items():
        keep = ledger_kept(mod)
        out, missing = {}, []
        for i in sorted(ids):
            if keep(i) and i in w.items:
                try:
                    out[i] = kitchen.estimate(i)
                except KeyError:
                    missing.append(i)
        if missing:
            sys.exit(f"{mod}: no recipe and no OVERRIDE row for {', '.join(missing)}")
        with open(os.path.join(FOODS, mod + ".json"), "w", encoding="utf-8") as f:
            json.dump(out, f, indent=1)
            f.write("\n")
        print(f"{mod}: {len(out)} rows")


if __name__ == "__main__":
    main(sys.argv)
