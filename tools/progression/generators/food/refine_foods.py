#!/usr/bin/env python3
"""Re-read template food rows from their recipes (#747). Safe to re-run.

    python3 tools/progression/generators/food/refine_foods.py --index DIR [--check] [MOD ...]
    python3 tools/progression/generators/food/refine_foods.py --effects   # only the table-effect pass, no index

Generators that wrote rows by kind (gen_alex_foods.KIND, letsdo/tables.food_row and those that borrow them) gave
different dishes one row: a curry, a terrine and a banana bread were the same food to the body. For each row of the
named mods' food files (default TEMPLATED), the dish is read from its recipe by dish_stats.Kitchen; a row keeps its
hand extras (variety, minutes, poison, the intermediate flag) and its own numbers when no recipe explains it (a mob drop, a crop). Rows in
FIXED are set by hand: the tier and group errors the templates made where no recipe says better.

--check writes nothing and exits 1 when a complex dish lacks a table effect or its kitchen's (CUISINE_EFFECTS, #2191),
or when a mod has a cluster of CLUSTER or more different dishes sharing identical
calories and nutrients (true variants, the same food in another colour or flavour, are VARIANTS and allowed).
"""
import collections, glob, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
sys.path.insert(0, HERE)
import world  # noqa: E402
from repo_paths import CONTENT_INDEX  # noqa: E402
from dish_stats import CUISINE_EFFECTS, NUTRIENTS, Kitchen, effect_for, load_rows, row  # noqa: E402

FOODS = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/foods")
TEMPLATED = ["goetydelight", "alexscaves", "amcdelight", "accdelight", "minersdelight", "ubesdelight", "incubation",
             "farm_and_charm", "candlelight", "wok_and_bowl", "bakery", "camping", "herbalbrews", "lilis_lucky_lures",
             "meadow", "seeddelight", "farmers_spell"]
FIX_ONLY = ["barbequesdelight", "brewinandchewin"]  # hand-tuned files: only their FIXED rows change
CLUSTER = 6
# Families of one food in many colours or flavours (#747 "not in scope"): their rows may match.
VARIANTS = re.compile(r"milk_tea|_tea$|_nut|grape|juice|wine|candy|bite|slime_drop|jerky|gelatin|sweetish_fish|ice_cream|"
                      r"_jam$|fish_fillet|_pie_slice|cake_slice|_cuts?$|_slice$")
EXTRAS = ("variety", "minutes", "poison", "intermediate")  # hand marks a recipe never sets (#3031)

R, CK, CX = "raw", "cooked", "complex"
FIXED = {  # the listed tier and group errors (#747), where a recipe can't be read
    # Cave feasts give four plates. Value the platter's ingredients once, then round per plate.
    "minersdelight:plate_of_fake_meatloaf": row(70, 4, 1, 0, 9, CX, "cooked", table_effect="stone_brow"),
    "minersdelight:plate_of_glazed_arachnid_limbs": row(570, 9, 12, 8, 4, CX, "cooked", table_effect="stone_brow"),
    # Use the ordinary filling for flexible recipes. A prepared bar may replace meat but never creates a bonus.
    "minersdelight:vegan_patty": row(80, 4, 1, 0, 11, CK, "cooked"),
    "minersdelight:crunchy_bar": row(600, 0, 18, 12, 0, CK, "cooked"),
    "minersdelight:nutritional_bar": row(710, 6, 19, 12, 0, CK, "cooked"),
    "minersdelight:golden_nutritional_bar": row(710, 6, 19, 12, 0, CK, "cooked"),
    "minersdelight:bat_cookie": row(75, 1, 2, 1, 0, CX, "bread", table_effect="stone_brow"),
    "minersdelight:insect_stew": row(1200, 0, 30, 24, 1, CX, "cooked", table_effect="stone_brow"),
    "minersdelight:insect_sandwich": row(900, 16, 16, 9, 0, CK, "bread"),
    "minersdelight:insect_wrap": row(950, 19, 16, 9, 5, CK, "bread"),
    "minersdelight:weird_caviar": row(900, 0, 27, 18, 0, CK, "cooked"),
    "minersdelight:seasoned_arthropods": row(1300, 0, 30, 26, 0, CK, "cooked"),
    "minersdelight:cave_hamburger": row(1000, 22, 19, 9, 12, CK, "bread"),
    # Same grain and cooked portion as Farmer's Delight. The steamer leaves it loose for rolls.
    "wok_and_bowl:steamed_rice": row(300, 12, 2, 0, 1, CK, "cooked", variety="plain_rice"),
    "farm_and_charm:butter": row(300, 0, 0, 12, 1, CK, "preserved"),
    "brewinandchewin:unripe_flaxen_cheese_wheel": row(1200, 6, 36, 30, 4, R, "preserved"),
    "brewinandchewin:unripe_scarlet_cheese_wheel": row(1200, 6, 36, 30, 4, R, "preserved"),
    "barbequesdelight:burnt_skewer": row(60, 0, 1, 1, 0, CK, "cooked", poison=0.2),
    "wok_and_bowl:mixed_stir_fry": row(350, 8, 4, 5, 12, CK, "cooked"),
    "wok_and_bowl:burnt_rice": row(120, 6, 1, 0, 0, CK, "cooked"),
    # Goety's Delight dishes served from a placed feast, so no recipe names the serving
    "goetydelight:bone_lord_ash_rice": row(700, 14, 10, 6, 4, CX, "cooked"),
    "goetydelight:snap_unholy_tripe": row(600, 2, 16, 10, 2, CX, "cooked"),
    "goetydelight:forbidden_soup_bun": row(650, 14, 10, 6, 6, CX, "cooked"),
    "goetydelight:ectoplasmic_melon_salad": row(350, 10, 1, 0, 16, CX, "fruit"),
    "goetydelight:lichs_chaos_stew": row(900, 8, 18, 10, 10, CX, "cooked"),
    "goetydelight:menemen_with_bread": row(800, 16, 12, 10, 10, CX, "cooked"),
    "goetydelight:night_heart_pea_soup": row(550, 10, 10, 2, 12, CX, "cooked"),
    "goetydelight:onion_pork_chop_rice": row(850, 14, 16, 10, 6, CX, "cooked"),
    "goetydelight:rotten_corpse_maggot_feast": row(1200, 4, 24, 16, 2, CX, "cooked", poison=0.3),
    "goetydelight:stuffed_tall_skull_rice": row(950, 16, 14, 8, 8, CX, "cooked"),
    # and its sweets made by ritual from reagents the recipe can't weigh
    "goetydelight:ascension_mooncake": row(450, 14, 4, 6, 1, CK, "bread"),
    "goetydelight:biscat": row(160, 8, 1, 3, 0, CK, "bread"),
    "goetydelight:boiling_blood_brew": row(120, 4, 2, 0, 1, CK, "preserved"),
    "goetydelight:ring_packed_void_gel_jelly": row(180, 10, 0, 0, 1, CK, "preserved"),
    "goetydelight:spider_egg_bubble_tea_2": row(260, 12, 3, 2, 1, CK, "preserved"),
    "goetydelight:taiyaki": row(300, 12, 4, 3, 1, CK, "bread"),
    # Farmer's Spell dishes no recipe in its jar makes (served from feasts and the school's spells)
    "farmers_spell:amethyst_tequila": row(200, 8, 0, 0, 0, CK, "preserved"),
    "farmers_spell:ink_beer": row(180, 10, 1, 0, 1, CK, "preserved"),
    "farmers_spell:original_nectar": row(160, 10, 0, 0, 6, CK, "fruit"),
    "farmers_spell:permafrost_popsicle": row(120, 8, 0, 0, 3, CK, "preserved"),
    "farmers_spell:vex_ginger": row(60, 3, 0, 0, 4, CK, "preserved"),
    "farmers_spell:tiramisu": row(420, 14, 5, 8, 1, CX, "bread"),
    "farmers_spell:icebergcream_sandwich": row(450, 14, 4, 8, 2, CK, "bread"),
    "farmers_spell:bowl_of_dragon_skin_aspic": row(700, 2, 22, 10, 4, CX, "cooked"),
    "farmers_spell:bowl_of_glutton_hotchpotch": row(1100, 18, 18, 12, 14, CX, "cooked"),
    "farmers_spell:bowl_of_pumpkin_soup": row(550, 16, 4, 4, 18, CX, "cooked"),
    "farmers_spell:bowl_of_saingezi_chicken": row(850, 10, 20, 12, 8, CX, "cooked"),
    "farmers_spell:butter_chicken": row(800, 8, 18, 16, 8, CX, "cooked"),
}
RAW_BREAD = re.compile(r"^raw_.*(dumpling|bun)|^(?!baked_).*dough")  # raw dough, buns and dumplings: tier raw, group bread


def indent_of(path):
    """The JSON indent a food file was written with, so a rewrite changes only its numbers."""
    return len(re.match(r"\{\s*\n( *)", open(path, encoding="utf-8").read()).group(1)) or 1


def clusters(rows):
    """Groups of CLUSTER or more different, non-variant dishes in one mod with identical numbers."""
    by = collections.defaultdict(list)
    for i, r in rows.items():
        if not VARIANTS.search(i.split(":", 1)[1]):
            by[tuple(r[k] for k in ("calories",) + NUTRIENTS)].append(i)
    return [ids for ids in by.values() if len(ids) >= CLUSTER]


# Same preparation in one cave band. A different biome or a different process earns its own credit.
CAVE_VARIETY = {
    "minersdelight:insect_wrap": "miners_insect_bread",
    "minersdelight:insect_sandwich": "miners_insect_bread",
    "minersdelight:nutritional_bar": "miners_trail_bar",
    "minersdelight:golden_nutritional_bar": "miners_trail_bar",
    "accdelight:cooked_vesper_strips": "forlorn_fire",
    "accdelight:cooked_gloom_cut": "forlorn_fire",
    "accdelight:saurian_roast": "primordial_roast",
    "accdelight:tremor_roast": "primordial_roast",
}


def refine(mod, kitchen, rows):
    out, read = {}, 0
    for i, old in rows.items():
        new = FIXED.get(i)
        if new is None and kitchen.recipe(i):
            new = kitchen.estimate(i, required=False)
            read += new is not None
            new = dict(new) if new else None
        new = {**(new or old), **{k: old[k] for k in EXTRAS if k in old and k not in (new or {})}}
        if RAW_BREAD.search(i.split(":", 1)[1]):
            new.update(tier="raw", group="bread")
            new.pop("table_effect", None)
        if new["tier"] == "complex" and "table_effect" not in new:
            new["table_effect"] = effect_for(i)
        if i in CAVE_VARIETY:
            new["variety"] = CAVE_VARIETY[i]
        out[i] = new
    return out, read


def wrong_effect(i, r):
    """Whether complex dish {i} lacks a table effect, or carries another than its kitchen's (#2191)."""
    if r.get("tier") != "complex":
        return False
    kitchen = CUISINE_EFFECTS.get(i.split(":", 1)[0])
    return "table_effect" not in r or kitchen is not None and r["table_effect"] != kitchen


def effects_pass():
    """Every complex dish in the whole food table carries a table effect (#747), its kitchen's where it has one (#2191);
    a missing one is named for the dish."""
    n = 0
    for p in sorted(glob.glob(os.path.join(FOODS, "*.json"))):
        rows, ind, changed = json.load(open(p, encoding="utf-8")), indent_of(p), False
        for i, r in rows.items():
            if wrong_effect(i, r):
                r["table_effect"], changed, n = effect_for(i), True, n + 1
        if changed:
            with open(p, "w", encoding="utf-8") as f:
                json.dump(rows, f, indent=ind)
                f.write("\n")
    return n


def refine_mods(mods, idx=CONTENT_INDEX, check=False):
    """Refine the named mods' food files in place (or, with check, only report). Template generators call this after
    writing their rows, so a re-run of gen_alex_foods or gen_letsdo never brings the template numbers back."""
    files = {m: os.path.join(FOODS, m + ".json") for m in mods if os.path.exists(os.path.join(FOODS, m + ".json"))}
    mods = list(files)
    current = {m: json.load(open(p, encoding="utf-8")) for m, p in files.items()}
    indent = {m: indent_of(p) for m, p in files.items()}
    bad = 0
    if not check:
        w = world.load(idx)
        mine = set(files.values())
        base = load_rows(p for p in sorted(glob.glob(os.path.join(FOODS, "*.json"))) if p not in mine)
        probe = Kitchen(w, base)
        # the templated rows are what is being replaced: only their raw parts that no recipe explains (a crop, a berry
        # unpacked from its bag) seed the kitchen
        seed = {i: r for rows in current.values() for i, r in rows.items()
                if r["tier"] == "raw" and probe.estimate(i, required=False) is None}
        kitchen = Kitchen(w, {**base, **seed, **FIXED})
        for m in FIX_ONLY:
            p = os.path.join(FOODS, m + ".json")
            rows, ind = json.load(open(p, encoding="utf-8")), indent_of(p)
            rows.update({i: {**r, **{k: rows[i][k] for k in EXTRAS if k in rows[i]}} for i, r in FIXED.items() if i in rows})
            with open(p, "w", encoding="utf-8") as f:
                json.dump(rows, f, indent=ind)
                f.write("\n")
        for m in mods:
            for i in current[m]:
                if i not in seed:
                    kitchen.rows.pop(i, None)
        for m in mods:
            current[m], read = refine(m, kitchen, current[m])
            with open(files[m], "w", encoding="utf-8") as f:
                json.dump(current[m], f, indent=indent[m])
                f.write("\n")
            print(f"{m}: {read} of {len(current[m])} rows read from recipes")
        print(f"table effects named for {effects_pass()} complex dishes that had none or not their kitchen's")
    for m in mods:
        if check:
            for item, row in current[m].items():
                if wrong_effect(item, row):
                    print(f"{item}: missing or incorrect table effect")
                    bad += 1
        for ids in clusters(current[m]):
            bad += 1
            print(f"{m}: {len(ids)} dishes share one row: {', '.join(sorted(ids)[:8])}")
    return 1 if check and bad else 0


def main(argv):
    if "--effects" in argv:
        print(f"table effects named for {effects_pass()} complex dishes that had none or not their kitchen's")
        return 0
    idx = argv[argv.index("--index") + 1] if "--index" in argv else CONTENT_INDEX
    mods = [a for a in argv[1:] if not a.startswith("--") and a != idx]
    check = "--check" in argv
    result = refine_mods(mods or TEMPLATED, idx, check)
    if check and not mods:
        # The effect pass covers every kitchen. Only generated tables have a template cluster limit.
        for path in sorted(glob.glob(os.path.join(FOODS, "*.json"))):
            if os.path.splitext(os.path.basename(path))[0] in TEMPLATED:
                continue
            with open(path, encoding="utf-8") as f:
                for item, row in json.load(f).items():
                    if wrong_effect(item, row):
                        print(f"{item}: missing or incorrect table effect")
                        result = 1
    return result


if __name__ == "__main__":
    sys.exit(main(sys.argv))
