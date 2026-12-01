#!/usr/bin/env python3
"""Fit Goety's Delight into the food family. Safe to re-run.

    python3 -I tools/progression/generators/food/fit_goetydelight.py --index DIR

DIR is a content index (tools/progression/index_pack.sh) holding goetydelight-*.json. Writes:
  - recipe removals as one hand rule file, data/exile_core/exile/recipe_rules/goetydelight.json (docs/recipe-rules.md);
  - Goety's Delight's rows in docs/progression/ledger/food.csv (every goetydelight row is replaced);
  - exile_core/exile/foods/goetydelight.json (calories by kind, gen_alex_foods.KIND);
  - fit_goetydelight.json beside this file: every file written, for staging by path.

The calls (docs/progression/DESIGN-CALLS.md, "Goety's Delight"):
  - Keep the necromancer's kitchen: its dishes cook on Farmer's Delight's pot and board from Goety's larder (ectoplasm,
    corpse maggots, spider eggs, the ectoplasmic melon), so they open with necromancy at Act 5. Ritual-made dishes and
    feasts stay at the dark altar: a sacrifice or more than eight ingredients can't go on Ars' apparatus (#646), and the
    rest keep them company, so the necromancer's feasts have one station (#927). Its farming foci stay, as Goety's do.
  - Cut, rule 6 (no stat gear): its five knives, the Marble OP Sword and False Proverbs (Tinkers + Apotheosis); its three brushes are
    the vanilla brush in metal.
  - Cut, one mod per job: the night and shade stoves (Farmer's Delight's stove) and the cursed ingot pot (the cooking
    pot); its marble family and the marble focus (Goety's marble palette); the dolls (head cosmetics: Simple Hats).
  - Cut, rules 1 and 5: smithing shortcuts to crying obsidian, dark metal and the pithos, and the echo shard rituals.
  - Cut, rule 8: its soul enchantment rituals, as Goety's enchant rituals are; its potion amplifier and its goety:brewing
    recipe go with Goety's brewing (Exile Core alchemy and the brewing family).
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/food.csv is kept by hand now. A run on 30 Nov changed 2 files (94+/101- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/food.csv"), "generators/food/fit_goetydelight.py")
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import fit_kitchen_mods as fk  # noqa: E402  (ROOT, DP, LEVEL, WRITTEN)
import fit_ube_miners_incubation as fu  # noqa: E402  (jar, row, write_ledger, FOODS)
import gen_alex_foods as af  # noqa: E402  (KIND: calories by kind)

NS, ACT = "goetydelight", 5
RULES = os.path.join(fk.DP, "exile_core/exile/recipe_rules/goetydelight.json")
REPORT = os.path.join(HERE, "fit_goetydelight.json")
GEAR = "Tinkers + Apotheosis (gear family)"
KNIVES = ("apocalyptium_knife", "cursed_ingot_knife", "dark_knife", "spectre_knife", "venomous_spider_knife")
MARBLE = ("marble", "blue_marble", "jungle_marble", "nether_marble", "dripmarble_block", "pointed_dripmarble",
          "silt_marble_heavy", "marble_button", "marble_door", "marble_fence", "marble_fence_gate",
          "marble_pressure_plate", "marble_slab", "marble_stairs", "marble_trapdoor", "marble_wall", "marble_focus")
CUT = {
    **{k: (GEAR, "rule 6: a stat-tier knife; Farmer's Delight's knife is the kitchen's") for k in KNIVES},
    "marble_op_sword": (GEAR, "rule 6: stat gear"),
    "false_proverbs": (GEAR, "rule 6: stat gear, forged at the altar from the dark knife (itself cut, #927)"),
    **{b: ("minecraft:brush", "the vanilla brush in another metal") for b in
       ("apocalyptium_ingot_brush", "cursed_metal_brush", "dark_brush")},
    "night_stove": ("farmersdelight:stove", "a second stove; pots sit on any #farmersdelight:heat_sources"),
    "shade_stove": ("farmersdelight:stove", "a second stove"),
    "cursed_ingot_pot": ("farmersdelight:cooking_pot", "a second cooking pot"),
    **{m: ("goety:marble", "rule 1: Goety owns marble (goety:*marble*)") for m in MARBLE},
}
HIDE = ("ghost_farmer_spawn_egg", "goetydelight_icon", "menu", "restaurant", "not_anything",
        "false_proverbs_inventory", "false_proverbs_model")
DOLL = "doll"  # doll_* items, custom_doll and doll/custom_doll: head cosmetics
FOCI = ("grass_cutting_focus", "hoe_focus", "laowang_focus", "love_and_fertility_focus", "rich_soil_focus")
REMOVE = [f"{NS}:crying_obsidian", f"{NS}:dark_metal_block", f"{NS}:pithos", f"{NS}:ritual/echo_shard_ritual_craft*",
          f"{NS}:ritual/soul_*", f"{NS}:brewing/*"]
REMOVE_TYPES = [f"{NS}:doll_entity_crafting", f"{NS}:potion_amplifier"]
FOOD = {
    "raw_meat": "bear_paw corpse_maggot shark_fin",
    "raw_fish": "bream",
    "fruit": "ectoplasmic_melon metamorphic_scent_fruit",
    "cooked": "braised_bear_paw cooked_bream cooked_shark_fin grill_frog_leg roast_spider_egg poached_spider_egg "
              "poached_nether_wart_egg roasted_corpse_maggots nether_wart_omelette warped_wart_omelette",
    "sweet": "ascension_mooncake baklava biscat blue_ectoplasmic_sundae candy_fish cold_leaf_candy crisp_biscuit "
             "cry_sugar_pack sugar_pack ectoplasm_jelly frenzied_fungus_pop_rocks hidden_pancake magic_quartz_cookie "
             "ominous_ice_cream promotion_hard_candy ruby_hard_candy royal_cake sundae_of_the_philosophers_potion "
             "sunshine_sugar_bun sweet_berry_pudding taiyaki quick_growing_seed_popcorn ring_packed_void_gel_jelly "
             "creamy_berry_fish_paste_dumpling_with_chocolate_sauce grape_slush pure_drink tainted_drink "
             "ominous_ramune raki spider_egg_bubble_tea spider_egg_bubble_tea_2 liquid_void_tea_drink "
             "boiling_blood_brew skull_shot",
    "dish": "bone_lord_ash_rice snap_unholy_tripe eternal_refusal_of_black_meat_soup exotic_breakfast "
            "forbidden_soup_bun frog_leg_sandwich jungle_salad ectoplasmic_melon_salad lichs_chaos_stew "
            "menemen_with_bread nether_style_fried_egg_sandwich night_heart_pea_soup obsidian_thick_soup "
            "onion_pork_chop_rice polarice rejected_dark_meat_soup rotten_corpse_maggot_feast sauce_grilled_candy_fish "
            "shawarma stuffed_tall_skull_rice toxic_meal possible_holy_representative",
}
POISON = {"toxic_meal": 0.6, "tainted_drink": 0.4, "corpse_maggot": 0.5}


APPARATUS_PEDESTALS = 8


def altar_reason(rs):
    """Why a ritual dish stays at the dark altar rather than Ars' enchanting apparatus (#646's rule, #927)."""
    if any(r.get("entity_to_sacrifice") for r in rs):
        return "a sacrifice, and the apparatus takes no living mob (#646)"
    if any(len(r.get("ingredients", [])) > APPARATUS_PEDESTALS for r in rs):
        return "more ingredients than the apparatus's eight pedestals (#927)"
    return "the altar keeps every culinary ritual, so the feasts have one station (#927)"


def rows(d):
    L, lv = d.get("lang", {}), fk.LEVEL[ACT]
    ritual = {}  # output -> its rituals
    for r in d["recipes"].values():
        if r.get("type") == "goety:ritual":
            for o in fk.outputs(r):
                ritual.setdefault(o, []).append(r)
    out = [fu.row(NS, f"{NS}:*", "", "item", ACT, f"Act {ACT} kitchen, Cooking {lv}: Goety's larder", "exile:kitchen",
                  "cooking", lv, notes="Fallback for every Goety's Delight id. Keep: the necromancer's kitchen, dishes "
                  f"from ectoplasm, corpse maggots and spider eggs on Farmer's Delight's pot and board; nutrition in "
                  f"exile/foods/{NS}.json")]
    for i in sorted(set(d["items"]) | set(d["blocks"])):
        p = i.split(":")[1]
        name = L.get(f"item.{NS}.{p}") or L.get(f"block.{NS}.{p}") or ""
        kind = "item" if i in d["items"] else "block"
        if p in CUT:
            out.append(fu.row(NS, i, name, kind, "-", "Cut", change="cut", mech="datapack", rb=CUT[p][0],
                              notes=CUT[p][1]))
        elif p in HIDE:
            out.append(fu.row(NS, i, name, kind, ACT, "Creative only", change="hide", notes="internal or a spawn egg"))
        elif p.startswith(DOLL) or p == "custom_doll":
            out.append(fu.row(NS, i, name, kind, "-", "Cut", change="cut", mech="datapack", rb="Simple Hats (cosmetics)",
                              notes="a Curios head cosmetic: hats are Simple Hats' job"))
        elif p in FOCI:
            out.append(fu.row(NS, i, name, kind, ACT, "A dark altar ritual (farming)", "goety:dark_altar", "channeling",
                              30, notes="Goety spell: a focus in the Dark Wand that works soil and crops. Trains "
                              "Channeling (hook #99)"))
        elif i in ritual:
            out.append(fu.row(NS, i, name, kind, ACT, "A dark altar ritual", "goety:dark_altar", "summoning", 30,
                              notes="A necromancer's feast, cooked at the dark altar: " + altar_reason(ritual[i])))
        elif "ectoplasmic_melon" in p and ("seeds" in p or "stem" in p):
            out.append(fu.row(NS, i, name, kind, ACT, "Ectoplasmic melon fields (structure); planted on farmland",
                              skill="farming", level=lv, notes="herbarium row #598; field placement by ring at #632"))
    return out


def write_rules(d):
    cut = [f"{NS}:{p}" for p in CUT] + [i for i in d["items"] if i.split(":")[1].startswith(DOLL) or
                                         i.endswith(":custom_doll")]
    rules = {"remove": REMOVE, "remove_types": REMOVE_TYPES, "remove_outputs": sorted(set(cut))}
    fk.write(RULES, rules)
    return sum(len(v) for v in rules.values())


def write_foods(d):
    items, out = set(d["items"]), {}
    for k, ids in FOOD.items():
        for p in ids.split():
            i = f"{NS}:{p}"
            if i not in items:
                sys.exit(f"no item {i} in the {NS} jar")
            out[i] = dict(af.KIND[k])
            if p in POISON:
                out[i]["poison"] = POISON[p]
    path = os.path.join(fu.FOODS, NS + ".json")
    with open(path, "w", encoding="utf-8") as f:
        json.dump(out, f, indent=1); f.write("\n")
    fk.WRITTEN.append(os.path.relpath(path, fk.ROOT))
    return len(out)


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[2].strip()); return 2
    d = fu.jar(argv[argv.index("--index") + 1], NS)
    n = write_rules(d)
    r = rows(d)
    fu.write_ledger(r, {NS})
    foods = write_foods(d)
    __import__("refine_foods").refine_mods([NS], argv[argv.index("--index") + 1])  # kind rows are a seed (#747)
    json.dump({"written": sorted(set(fk.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(f"{len(r)} ledger rows, {foods} food rows, {n} recipe rules; report {os.path.relpath(REPORT, fk.ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
