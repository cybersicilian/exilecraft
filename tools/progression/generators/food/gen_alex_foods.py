#!/usr/bin/env python3
"""Food rows for Alex's Caves and the two Alex's Delight bridges (#574, #575), and the bridges' ledger rows.

    python3 -I tools/progression/generators/food/gen_alex_foods.py [--index DIR]

Writes, re-runnably:
  - mods/exile-core/.../exile/foods/{alexscaves,accdelight,amcdelight}.json   calories, tier and shelf group per food
  - a fallback ledger row per bridge (accdelight with Alex's Caves, amcdelight with Alex's Mobs), only when no ledger
    file has one yet (they now live in food.csv, with specific rows below them)
Rows follow the pack's reference foods (beef 300 raw, cooked beef 400 campfire, rabbit stew 1000 complex, apple 80
fruit); the numbers by kind are only a seed for an id the food file lacks. A row already in the file (refined from its
recipe by refine_foods.py, #747, or tuned by hand: varieties, poison, the candy-biome sweets) is kept as it is, so a
re-run changes nothing until a table names a new id. Tallow and fat are not eaten and get no row; marrow and blubber
are eaten raw or rendered. None of either bridge's 135 recipes uses an item the ledger cuts or hides (checked
2026-11-29).
"""
import csv, glob, io, json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
FOODS = os.path.join(REPO, "mods/exile-core/src/main/resources/data/exile_core/exile/foods")
LEDGER = os.path.join(REPO, "docs/progression/ledger")

KIND = {  # kind: row
    "raw_meat": {"calories": 300, "carbs": 0, "protein": 9, "fat": 6, "vitamins": 0, "tier": "raw", "group": "raw_meat",
                 "poison": 0.1},
    "raw_fish": {"calories": 200, "carbs": 0, "protein": 8, "fat": 3, "vitamins": 1, "tier": "raw", "group": "raw_fish",
                 "poison": 0.1},
    "cooked": {"calories": 400, "carbs": 0, "protein": 12, "fat": 8, "vitamins": 0, "tier": "campfire", "group": "cooked"},
    "dish": {"calories": 1000, "carbs": 10, "protein": 14, "fat": 8, "vitamins": 10, "tier": "complex", "group": "cooked"},
    "jerky": {"calories": 250, "carbs": 0, "protein": 10, "fat": 3, "vitamins": 0, "tier": "cooked", "group": "preserved"},
    "sweet": {"calories": 150, "carbs": 9, "protein": 0, "fat": 1, "vitamins": 0, "tier": "cooked", "group": "preserved"},
    "fruit": {"calories": 80, "carbs": 4, "protein": 0, "fat": 0, "vitamins": 6, "tier": "raw", "group": "fruit"},
}
ALEXSCAVES = {
    "raw_meat": "dinosaur_chop vesper_wing",
    "raw_fish": "lanternfish radgill tripodfish trilocaris_tail stinky_fish sea_pig",
    "cooked": "cooked_lanternfish cooked_radgill cooked_tripodfish cooked_trilocaris_tail cooked_mussel dinosaur_nugget "
              "cooked_dinosaur_chop slam",
    "dish": "primordial_soup seething_stew serene_salad vesper_stew deep_sea_sushi_roll green_soylent alex_meal",
    "sweet": "caramel jelly_bean sundae vanilla_ice_cream_scoop chocolate_ice_cream_scoop sweetberry_ice_cream_scoop "
             "hot_chocolate_bottle purple_soda_bottle gelatin_blue gelatin_green gelatin_pink gelatin_red "
             "gelatin_yellow sweetish_fish_blue sweetish_fish_green sweetish_fish_pink sweetish_fish_red "
             "sweetish_fish_yellow spelunkie gingerbread_crumbs peppermint_powder gumball_pile candy_cane biome_treat",
    "fruit": "caramel_apple darkened_apple pine_nuts",
}
ACCDELIGHT = {
    "raw_meat": "saurian_cutlet trilocaris_meat irradiated_cut grub_meat vesper_strips gloom_cut bone_marrow",
    "raw_fish": "abyssal_fillet radgill_fillet",
    "cooked": "cooked_saurian_cutlet cooked_trilocaris_meat cooked_abyssal_fillet cooked_radgill_fillet "
              "cooked_irradiated_cut roasted_grub_meat cooked_vesper_strips cooked_gloom_cut grub_skewer",
    "dish": "primordial_stew saurian_roast abyssal_chowder trilocaris_boil pewen_porridge mussel_soup deepsight_broth "
            "hullbreaker_platter magnetic_marrow_stew irradiated_goulash gloom_confit tremor_roast pewen_nut_loaf",
    "jerky": "radgill_jerky",
    "sweet": "candied_nut_brittle peppermint_parfait",
    "fruit": "caramel_apple_slices",
}
AMCDELIGHT = {
    "raw_meat": "kangaroo_cuts moose_cuts game_cut predator_cut fowl_cut reptile_cut small_game_cut shark_steak blubber",
    "raw_fish": "catfish_slice lobster_meat cosmic_cod_slice calamari fish_fillet",
    "cooked": "cooked_kangaroo_cuts cooked_moose_cuts cooked_catfish_slice cooked_lobster_meat cooked_game_cut "
              "cooked_predator_cut cooked_fowl_cut cooked_shark_steak fried_calamari cooked_reptile_cut "
              "cooked_small_game_cut cooked_fish_fillet bug_skewer rendered_blubber",
    "dish": "kangaroo_stew moose_roast lobster_bisque catfish_gumbo cosmic_chowder gongylidia_risotto emu_omelette "
            "flying_fish_roll void_worm_terrine soul_broth straddlite_stew orca_platter tiger_curry sunbird_roast "
            "serpent_soup farseer_confit banana_bread jungle_fruit_bowl",
    "jerky": "tendon_jerky",
    "sweet": "rainbow_jelly_parfait mimicream_trifle hemolymph_jelly",
    "fruit": "sliced_banana",
}


def foods(ns, table):
    """The mod's food file: every row it has, kept, plus a kind seed for each table id it lacks."""
    path = os.path.join(FOODS, ns + ".json")
    out = json.load(open(path, encoding="utf-8")) if os.path.exists(path) else {}
    named = {f"{ns}:{i}": k for k, ids in table.items() for i in ids.split()}
    unlisted = sorted(set(out) - set(named))
    if unlisted:
        print(f"{ns}: rows no table names (kept; add them to the table): {', '.join(unlisted)}")
    out.update({i: dict(KIND[k]) for i, k in named.items() if i not in out})
    with open(path, "w", encoding="utf-8") as f:
        json.dump(out, f, indent=2); f.write("\n")
    return out


def ledger(family, ns, parent, act, gate):
    if any(f"{ns},{ns}:*," in open(p, encoding="utf-8").read() for p in glob.glob(os.path.join(LEDGER, "*.csv"))):
        return  # the bridge's fallback row is already in the ledger (food.csv), with its specific rows
    path = os.path.join(LEDGER, family + ".csv")
    with open(path, newline="", encoding="utf-8") as f:
        rd = list(csv.DictReader(f))
    head = list(rd[0].keys())
    body = [r for r in rd if r["mod"] != ns]
    new = [{"mod": ns, "item": f"{ns}:*", "name": "", "kind": "item", "act": str(act), "gate": gate,
            "station": "exile:kitchen", "skill": "cooking", "level": "5" if act < 4 else "22", "change": "keep",
            "mechanism": "none", "replaced_by": "",
            "notes": f"Farmer's Delight cuts and dishes from {parent} foods; food rows in exile_core/exile/foods/{ns}.json"}]
    buf = io.StringIO()
    w = csv.DictWriter(buf, fieldnames=head, lineterminator="\n", extrasaction="ignore")
    w.writeheader(); w.writerows(body + [{c: r.get(c, "") for c in head} for r in new])
    open(path, "w", encoding="utf-8").write(buf.getvalue())


if __name__ == "__main__":
    n = sum(len(foods(ns, t)) for ns, t in (("alexscaves", ALEXSCAVES), ("accdelight", ACCDELIGHT),
                                              ("amcdelight", AMCDELIGHT)))
    ledger("depths", "accdelight", "Alex's Caves", 2, "Cutting board and cooking pot, from cave foods (act of the cave)")
    ledger("fauna", "amcdelight", "Alex's Mobs", 1, "Cutting board and cooking pot, from Alex's Mobs drops")
    sys.path.insert(0, HERE)
    import refine_foods  # the kind rows are a seed: each dish is then read from its recipe (#747)
    refine_foods.refine_mods(["alexscaves", "accdelight", "amcdelight"],
                             sys.argv[sys.argv.index("--index") + 1] if "--index" in sys.argv else refine_foods.CONTENT_INDEX)
    print(n, "food rows")
