#!/usr/bin/env python3
"""Generate the food family's ledger, datapack, Exile Core data and configs.

    python3 tools/progression/generators/food/build_food.py   (reads foods.py beside it and the content index)
Rewrites docs/progression/ledger/food.csv and every food-family file it lists; safe to re-run.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/food.csv is kept by hand now. A run on 30 Nov changed 310 files (783+/5748- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/food.csv"), "generators/food/build_food.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, PACK_RUN as _PACK_RUN, REPO as _REPO  # noqa: E402  (#1042)
import csv, copy, fnmatch, json, os, re, sys
sys.path.insert(0, os.path.dirname(__file__))
import foods as F

REPO = _REPO
IDX = _IDX + "/"
DP = REPO + "/datapacks/exile-progression/data/"
CORE = REPO + "/mods/exile-core/src/main/resources/data/exile_core/exile/"
JARS = {"farmersdelight": "FarmersDelight-1.21.1-1.3.4.json", "garnished": "garnished-2.1.9.2+1.21.1-neoforged.json",
        "create_confectionery": "create-confectionery1.21.1_v1.1.3b.json", "createcafe": "createcafe-1.4.3.json"}
IX = {ns: json.load(open(IDX + j)) for ns, j in JARS.items()}
def ids(ns): return sorted(set(IX[ns]["items"]) | set(IX[ns]["blocks"]))
def name(i):
    ns = i.split(":")[0]
    if ns not in IX: return ""
    L = IX[ns].get("lang", {}); p = i.split(":")[1]
    return L.get(f"item.{ns}.{p}") or L.get(f"block.{ns}.{p}") or ""
def recipe(rid):
    ns = rid.split(":")[0]; return IX[ns]["recipes"].get(rid)

WRITTEN = []
def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f: json.dump(obj, f, indent=2); f.write("\n")
    WRITTEN.append(path)
def rpath(rid):
    ns, p = rid.split(":"); return DP + f"{ns}/recipe/{p}.json"
MISSING = []
def remove(rid):
    if recipe(rid) is None: MISSING.append(rid); return
    wj(rpath(rid), {"neoforge:conditions": [{"type": "neoforge:false"}]})
CUR = {}
def replace(rid, obj):
    if recipe(rid) is None: MISSING.append(rid); return
    CUR[rid] = obj
    wj(rpath(rid), obj)
def cur_r(rid):  # the recipe as this run leaves it so far
    return copy.deepcopy(CUR.get(rid, recipe(rid)))
def add(rid, obj):  # new recipe in our own path
    assert recipe(rid) is None, rid
    wj(rpath(rid), obj)
def sub(obj, old, new):
    return json.loads(json.dumps(obj).replace(json.dumps(old)[1:-1], json.dumps(new)[1:-1]))

LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55}
ROWS = []
def L(mod, item, act, gate, change="keep", station="", skill="", level="", mech="none", repl="", notes="", kind="item", nm=None):
    if nm is None: nm = name(item) if "*" not in item and ":" in item else ""
    if change == "merge" and act == "-": act = 1 if mod == "farmersdelight" or repl.startswith("farmersdelight:") else 3
    ROWS.append(dict(mod=mod, item=item, name=nm, kind=kind, act=str(act), gate=gate, station=station, skill=skill,
                     level=str(level), change=change, mechanism=mech, replaced_by=repl, notes=notes))

# ---------------------------------------------------------------- Farmer's Delight
FD = "farmersdelight"
KNIVES = ["flint_knife", "iron_knife", "golden_knife", "diamond_knife", "netherite_knife"]
L(FD, "farmersdelight:*", 1, "Fallback: Act 1 kitchen, Cooking 5", station="exile:kitchen", skill="cooking", level=5, kind="block",
  notes="Fallback for every Farmer's Delight id; specific rows below")
L(FD, "farmersdelight:*_cabinet", 1, "Planks at the carpentry bench, Construction 5", station="exile:carpentry_bench", skill="construction", level=5, kind="block",
  notes="Storage furniture with a furniture row (exile/furniture/farmersdelight.json); one per wood")
L(FD, "farmersdelight:*canvas_sign", 0, "Canvas and a dye at the carpentry bench", station="exile:carpentry_bench", skill="construction", level=1, kind="block",
  notes="Canvas signs are sign variants (16 colours + plain); wall/hanging ids are their placed forms")
L(FD, "farmersdelight:*canvas_wall_sign", 0, "Placed form of the canvas sign", kind="block")
L(FD, "farmersdelight:*_crate", 0, "Nine crops in a crate (storage block)", station="exile:workbench", skill="farming", level=1, kind="block",
  notes="Vanilla crop crates kept (enableVanillaCropCrates); Quark's own crop crates should go (request to quark family)")
for k in KNIVES:
    L(FD, f"farmersdelight:{k}", "-", "Cut: no vanilla-style gear", "cut", mech="datapack", repl="tconstruct:dagger",
      notes="Rule 6. Recipes and chest loot removed. tconstruct:dagger added to farmersdelight:tools/knives so the cutting board, "
            "knife drops (straw, bacon) and harvest behaviour work with a dagger; gear adds it to #c:tools/knife (ruling R12), which the cutting board's tool ingredient reads")
L(FD, "enchantment:farmersdelight:backstabbing", "-", "Cut with the knives", "cut", mech="datapack", repl="Tinkers modifier (gear family)",
  kind="enchantment", nm="Backstabbing", notes="enchantable/knife tag narrowed to the cut FD knives, so no dagger can take it; gear family to carry the idea as a modifier")
for s, nm_ in [("stove", "Stove"), ("cooking_pot", "Cooking Pot"), ("skillet", "Skillet")]:
    L(FD, f"farmersdelight:{s}", 1, "Iron and bricks at the workbench; the kitchen's heat stations", station="exile:workbench", skill="cooking", level=5, kind="block",
      notes="Kitchen stations (exile:kitchen = FD stations + Cook's Table). Removed from mineshaft chest loot (the kitchen is built, not found)" if s != "stove" else "Kitchen heat source; takes any heat block below the pot")
L(FD, "farmersdelight:skillet_cooking", 1, "Internal: skillet while cooking", "hide", repl="", notes="Technical item")
L(FD, "farmersdelight:cutting_board", 0, "Planks and sticks; any knife-tagged tool (Tinkers dagger)", station="exile:workbench", skill="cooking", level=1, kind="block",
  notes="Act 0 kitchen: cuts meat, fish, pies and crops by hand. Flower-to-dye cuts removed (vanilla crafting and Create milling make dye); salvaging cuts hook to Core teardown")
L(FD, "recipe:farmersdelight:cutting/*", 0, "Cutting board with a dagger", station="farmersdelight:cutting_board", skill="cooking", level=1, kind="recipe", nm="Cutting board recipes",
  notes="Kept except dye-from-flower cuts (removed: dye is made one way) and salvaging (hook)")
L(FD, "recipe:farmersdelight:salvaging", 0, "Cutting board turns furniture back to planks", "hook", mech="core-hook", repl="Exile Core teardown (#37)", kind="recipe",
  nm="Cutting board salvaging", notes="Stays playable until Core's teardown covers it; then remove farmersdelight:cutting/*_salvage style recipes")
L(FD, "farmersdelight:wheat_dough", "-", "Merged into Create dough", "merge", mech="datapack", repl="create:dough",
  notes="One dough. FD's dough recipes and its smelting/smoking to bread removed; FD's raw pasta cut reads #c:foods/dough so create:dough still works. Bread: Create dough or vanilla's 3-wheat recipe, both kept for now (ruling R11, a design call for Ian)")
L(FD, "farmersdelight:pie_crust", 1, "Wheat and milk at the kitchen", station="exile:kitchen", skill="cooking", level=5,
  notes="Intermediate for every pie and cheesecake; Create mixing recipe (flour) kept as its automation")
for s in ["rich_soil", "rich_soil_farmland", "organic_compost"]:
    L(FD, f"farmersdelight:{s}", 1, "Compost heap: straw, bones, rotten flesh; Farming 5", "hook", skill="farming", level=5, mech="core-hook", kind="block",
      repl="Exile Core soil nitrogen (rich soil = high-nitrogen soil)",
      notes="richSoilBoostChance set to 0 (Core's soil decides growth); rich soil stays placeable. Hook: Core reads rich soil as a fertile soil type")
for s in ["wild_beetroots", "wild_cabbages", "wild_carrots", "wild_onions", "wild_potatoes", "wild_rice", "wild_tomatoes", "sandy_shrub",
          "brown_mushroom_colony", "red_mushroom_colony"]:
    L(FD, f"farmersdelight:{s}", 0, "Found wild; forage with any tool", "keep", skill="farming", level=1, kind="block",
      notes="Wild crops are the seed source for FD crops (worldgen kept); Farming XP per harvest in exile/skill_xp/farmersdelight.json")
for s in ["cabbage_seeds", "tomato_seeds", "rice", "rice_panicle", "cabbages", "onions", "budding_tomatoes", "tomatoes", "tomatoes_on_rope", "rice_panicles"]:
    L(FD, f"farmersdelight:{s}", 0, "Planted from wild crops; Farming 1", "keep", skill="farming", level=1, kind="block",
      notes="Crop blocks are in #minecraft:crops: RightClickHarvest replants them and Core pays Farming XP (#101)")
for s, n in [("straw", "Straw: cut grass and wheat with a dagger"), ("straw_bale", "Nine straw"), ("canvas", "Straw at the loom or workbench"),
             ("canvas_rug", "Canvas"), ("rope", "Straw rope"), ("rope_fence", "Rope"), ("rope_fence_gate", "Rope"), ("safety_net", "Rope"),
             ("tatami", "Straw"), ("full_tatami_mat", "Tatami"), ("half_tatami_mat", "Tatami"), ("rice_bale", "Nine rice panicles"),
             ("rice_bag", "Nine rice"), ("tree_bark", "Stripping logs with a dagger or axe"), ("wooden_basket", "Planks"), ("bamboo_basket", "Bamboo")]:
    L(FD, f"farmersdelight:{s}", 0, n, skill="tailoring" if s in ("canvas", "canvas_rug") else "", level=1 if s in ("canvas", "canvas_rug") else "", kind="block",
      notes={"straw": "FD straw is the pack's straw: Create Crafts & Additions straw should merge into it (request to create-power)",
             "rope": "",
             "tree_bark": "Compost and organic compost input"}.get(s, ""))
L(FD, "farmersdelight:rope", 0, "Merged into Supplementaries rope (ruling R4)", "merge", mech="datapack", repl="supplementaries:rope",
  notes="One rope. FD rope recipes removed; rope fence, gate and safety net take #c:ropes; chest loot gives Supplementaries rope; broken tomato vines leave Supplementaries rope (defaultTomatoVineRope)")
L(FD, "farmersdelight:horse_feed", 1, "Hay, apples, carrots at the kitchen", station="exile:kitchen", skill="cooking", level=5,
  notes="Animal feed; food row 'never' so people get nothing from it")
L(FD, "farmersdelight:dog_food", 1, "Kitchen scraps; tames and heals wolves", station="exile:kitchen", skill="cooking", level=5)
L(FD, "farmersdelight:rotten_tomato", 0, "Overripe tomato; throwable", notes="Compost input and a throwable")
L(FD, "farmersdelight:debug_pumpkin_pie", 1, "Debug item", "hide", notes="Not obtainable")
L(FD, "farmersdelight:mug", 1, "Unused placeholder item", "hide", notes="No recipe, no use in 1.3.4")
L(FD, "farmersdelight:pumpkin_pie", 1, "Placed pumpkin pie block (sneak-place)", kind="block", notes="Pie made from pie crust; vanilla family asked to drop vanilla's crust-less pumpkin pie recipe")
L(FD, "structure:farmersdelight:village_compost_heaps", 0, "Village gardens", "keep", kind="structure", nm="Village compost heaps",
  notes="generateVillageCompostHeaps kept: early rich soil and compost found, not made")
L(FD, "loot:farmersdelight:chests/*", 0, "Injected chest loot", "loot", mech="datapack", kind="loot", nm="FD chest loot",
  notes="Knives removed from village butcher, bastion, ruined portal and end city tables; cooking pot and skillet removed from mineshafts; FD rope entries give Supplementaries rope (R4). Seeds, ham and crops kept")
L(FD, "config:farmersdelight-common", 0, "Config", "config", mech="config", kind="config", nm="Farmer's Delight common config",
  notes="Villager and wandering trader FD trades off (no emeralds); rich soil boost 0 (Core soil); cooking pot recipe book off (EMI); vanilla soup extra effects off (Comfort/Nourishment cut)")
L(FD, "effect:farmersdelight:comfort", 1, "Food buff", "hook", mech="core-hook", kind="effect", nm="Comfort",
  repl="Exile Core strips food-sourced mob effects; table effects replace them (#84)",
  notes="Design: Comfort and Nourishment cut by config. Config only covers vanilla soups (done); FD's own dishes carry them in their food component, so Core must drop them on eat")
L(FD, "effect:farmersdelight:nourishment", 1, "Food buff", "hook", mech="core-hook", kind="effect", nm="Nourishment",
  repl="Exile Core calories replace hunger; strip the effect on eat (#84)", notes="Nourishment pauses hunger loss: meaningless once Core's calories run")
L(FD, "mechanic:cooking_pot_menu", 1, "Cooking pot opens a menu", "hook", mech="core-hook", kind="mechanic", nm="Cooking pot menu",
  repl="Cook's Table drives the pot in-world (skeuomorphic)", notes="Allowed until the Cook's Table lands; then the pot accepts ingredients by right-click")

# ---------------------------------------------------------------- Garnished
G = "garnished"
L(G, "garnished:*", 3, "Fallback: Act 3 Create kitchen, Cooking 15", station="exile:kitchen", skill="cooking", level=15, kind="block",
  notes="Fallback for every Garnished id; specific rows below. Garnished is Create's kitchen: mixer, press, deployer, fans")
# decor sets
for pat, act, n in [("garnished:*zultanite*", 3, "Zultanite (17 colours): mastic resin flowing into lava, Create extruder"),
                    ("garnished:*mastic*", 3, "Mastic resin from nut sap, dyed"),
                    ("garnished:*ritualistic_stone*", 0, "Ritualistic stone: overworld stone blobs; stonecutter set"),
                    ("garnished:*carnotite*", 3, "Carnotite: haunted yellow zultanite or cider over lava"),
                    ("garnished:*abyssal_stone*", 4, "Abyssal stone: haunted purple zultanite (soul fire, Nether)"),
                    ("garnished:*unstable_stone*", 4, "Unstable stone: carnotite with volatile dust"),
                    ("garnished:*dragon_stone*", 8, "Dragon stone: unstable stone filled with dragon's breath"),
                    ("garnished:*amber_remnant*", 3, "Amber remnant: haunted amethyst"),
                    ("garnished:*solidified_garnish*", 3, "Solidified garnish bricks")]:
    L(G, pat, act, n, station="exile:masonry_table", skill="construction", level=LV[act], kind="block",
      notes="Decor stone palette; stonecutter set. Placed on the act of its base stone's ingredient")
L(G, "garnished:*nut_*", 0, "Nut wood: nut trees (worldgen)", skill="logging", level=1, kind="block",
  notes="Nut wood set; request: Every Compat completes the set (#88), nature family adds Dynamic Trees species for nut trees")
L(G, "garnished:*sepia*", 4, "Sepia fungus wood (Nether)", skill="logging", level=LV[4], kind="block", notes="Nether wood set; Every Compat completion (#88)")
L(G, "garnished:*_sapling", 0, "Nut trees; plant to grow", skill="farming", level=1, kind="block", notes="Request: nature family Dynamic Trees species so nut trees fell and fruit like other trees")
L(G, "garnished:*_leaves", 0, "Nut tree leaves; nuts drop from them", skill="logging", level=1, kind="block")
L(G, "garnished:*_sack", 0, "Nine nuts in a sack (storage block)", station="exile:workbench", level="", kind="block")
L(G, "garnished:*_bucket", 3, "Fluid buckets", kind="item")
L(G, "garnished:potted_*", 0, "Potted plants", kind="block")
L(G, "garnished:incomplete_*", 3, "Sequenced assembly intermediates", notes="Transitional items; follow their dish's act")
for n_ in F.NUTS:
    L(G, f"garnished:incomplete_*{n_}*", 3, "Sequenced assembly intermediate")
L(G, "garnished:*_hatchet", "-", "Cut: no non-Tinkers gear", "cut", mech="datapack", repl="tconstruct:hand_axe",
  notes="Rule 6. All 18 hatchets' recipes removed; their #c:mineable/hatchet blocks are axe-mineable anyway. Gear family: a Tinkers modifier for 'harvests dried kelp/bamboo fast' is not needed")
for e in ["ravaging", "salvaging", "striking", "quick_step", "rejuvenate", "leech_curse"]:
    L(G, f"enchantment:garnished:{e}", "-", "Hatchet/armour enchantment", "cut", mech="datapack", repl="Tinkers modifier (gear family)", kind="enchantment",
      nm=e.replace("_", " ").title(), notes="Leaves with the hatchets; gear family decides whether a modifier carries it (Apotheosis pool)")
L(G, "garnished:salt_compound", "-", "Merged into ChemLib salt", "merge", mech="datapack", repl="chemlib:sodium_chloride_dust",
  notes="One item per element (rule 7). Every Garnished recipe that took salt compound now takes #c:dusts/salt; the limestone salt chain now ends in chemlib:sodium_chloride_dust")
L(G, "garnished:salt_compound_block", "-", "Merged with the salt", "merge", mech="datapack", repl="chemlib:sodium_chloride_dust", kind="block", notes="Recipes removed")
L(G, "garnished:crushed_salt", 3, "Crushed limestone (Create crushing)", station="create:crushing_wheel", skill="engineering", level=15,
  notes="Iron and zinc nugget byproducts removed (no ore from generator stone, rule 5)")
L(G, "garnished:unprocessed_salt_compound", 3, "Salt assembly intermediate", notes="Sequence now yields chemlib:sodium_chloride_dust")
L(G, "garnished:sugar_cube", "-", "Merged into Supplementaries sugar cube", "merge", mech="datapack", repl="supplementaries:sugar_cube",
  notes="One sugar cube. Garnished compacting and uncrafting removed; sweet tea now takes sugar")
L(G, "garnished:apple_cider", "-", "Bottle merged into Farmer's Delight cider", "merge", mech="datapack", repl="farmersdelight:apple_cider",
  notes="The fluid garnished:apple_cider stays: the Create mixer makes it, the spout bottles it as farmersdelight:apple_cider (Create automation of the kitchen drink); bitter and cryptic ciders take FD cider")
for n_ in F.NUTS:
    L(G, f"garnished:cinder_{n_}_{F.CINDER_FX[n_]}", 3, "Potion-effect nut", "hide", mech="datapack", repl="",
      notes="Stat buffs from food break 'table effects are verbs'; effect compacting recipes removed and conditionalEffectsUponConsumption off. Alchemy flasks own buffs (#86)")
# nuts and forage
for n_ in F.NUTS:
    L(G, f"garnished:ungarnished_{n_}", 0, "Nut tree leaves drop it; forage", skill="farming", level=1)
    L(G, f"garnished:cracked_{n_}", 3, "Create crushing or millstone", station="create:millstone", skill="cooking", level=15,
      notes="Shelling by hand is a recipe gap (request a cutting-board crack recipe later)")
L(G, "garnished:bitter_almond", 0, "Bitter almond: a poisonous forage nut", skill="farming", level=1)
for s in ["cashew_fruit", "prickly_pear", "bok_choy", "bok_choy_leaf", "bok_choy_seeds", "bok_choy_plant", "dulse_kelp", "vermilion_kelp", "dulse_kelp_plant",
          "vermilion_kelp_plant", "dried_dulse_kelp", "dried_vermilion_kelp", "dried_dulse_kelp_block", "dried_vermilion_kelp_block", "raw_polar_bear_meat",
          "cooked_polar_bear_meat", "polar_bear_hide", "polar_bear_hide_block", "packed_polar_bear_hide_block", "polar_hide_scratch_paper", "meat_scraps",
          "pansophical_daisy", "pansophical_petal", "incandescent_lily", "incandescent_petal", "aureate_shrub", "barren_roots", "sorrowful_lichen",
          "voltaic_sea_grass", "mulch", "mulch_block", "garnished_nut_block", "ungarnished_nut_block", "unassigned_nut_leaves", "lustrous_pearl", "tusk", "irate_tusk",
          "senile_bone", "senile_bone_block", "senile_dust", "vex_wing", "ghast_tendril", "enflamed_mandible", "fiendish_spore", "bamboo_clod", "numbing_parchment",
          "numbing_parchment_block", "numbing_parchment_carpet", "antique_swathe", "boarded_pulp", "hardened_wrap", "coral_wrapping"]:
    nether = s in ("barren_roots", "sorrowful_lichen", "ghast_tendril", "enflamed_mandible", "fiendish_spore", "incandescent_lily", "incandescent_petal", "aureate_shrub",
                   "tusk", "irate_tusk", "senile_bone", "senile_bone_block", "senile_dust")
    act = 4 if nether else (6 if s == "vex_wing" else (3 if s in ("mulch", "mulch_block", "garnished_nut_block", "numbing_parchment", "numbing_parchment_block",
                                                                     "numbing_parchment_carpet", "antique_swathe", "boarded_pulp", "hardened_wrap", "coral_wrapping", "voltaic_sea_grass",
                                                                     "polar_hide_scratch_paper") else 0))
    ROWS_note = {"mulch": "Mulch: milled logs. Hook: Core soil reads mulch as moisture/nitrogen cover",
                 "tusk": "Hoglin and piglin drops (loot modifiers kept)", "vex_wing": "Vex drop (loot modifier); Act 6 with evokers",
                 "lustrous_pearl": "Fished/loot modifier pearl", "polar_bear_hide": "Polar bear drop; Tailoring leather-like",
                 "bok_choy_plant": "Crop: RightClickHarvest replants; Farming XP in exile/skill_xp/garnished.json"}.get(s, "")
    L(G, f"garnished:{s}", act, "Found or dropped in its biome" if act in (0, 4) else "Create processing", skill="farming" if act == 0 else "", level=LV[act] if act == 0 else "",
      kind="block" if s.endswith(("block", "plant", "daisy", "lily", "shrub", "roots", "lichen", "carpet")) else "item", notes=ROWS_note)
for s in ["garnish", "garnish_compound", "garnish_compound_block", "garnish_powder", "venerable_dough", "nut_flour", "bristled_flour", "peanut_oil",
          "cashew_mixture", "malodorous_mixture", "torrid_blend", "ethereal_compound", "ethereal_compound_block", "preliminary_nucleus", "crushed_crimson_fungus",
          "crushed_warped_fungus", "crushed_shroomlight", "crushed_sepia_fungus", "crushed_ender_pearl", "solemn_dust", "brittle_dust", "volatile_dust",
          "void_dust", "cosmic_powder", "molten_remnant", "icy_mastic_chunk", "unfinished_venerable_delicacy", "empty_crimson_tusk", "ender_jelly_block",
          "ender_egg_shell", "frail_ender_egg_shell", "dimmed_scale", "small_chorus_plant", "nuts_package", "rigging_nuts_package", "shattered_amber_remnant"]:
    act = 3
    if s in ("crushed_crimson_fungus", "crushed_warped_fungus", "crushed_shroomlight", "crushed_sepia_fungus", "torrid_blend", "brittle_dust", "volatile_dust", "molten_remnant", "empty_crimson_tusk", "malodorous_mixture"): act = 4
    if s in ("crushed_ender_pearl",): act = 5
    if s in ("void_dust", "cosmic_powder", "ethereal_compound", "ethereal_compound_block", "preliminary_nucleus", "ender_jelly_block", "ender_egg_shell", "frail_ender_egg_shell", "dimmed_scale", "small_chorus_plant"): act = 8
    nt = {"nut_flour": "Flour from nuts: materials family to tag #c:flours/nut (and wheat-free baking)",
          "peanut_oil": "Cooking oil: materials family to decide one plant oil (#c:oils/plant)",
          "ender_egg_shell": "Crushing the one dragon egg; the dragon egg re-assembly recipe is removed (no infinite eggs)",
          "nuts_package": "Create package skin", "rigging_nuts_package": "Create package skin"}.get(s, "Kitchen intermediate")
    L(G, f"garnished:{s}", act, "Create kitchen intermediate" if act == 3 else ("Nether ingredient" if act == 4 else "End ingredient"),
      station="exile:kitchen" if act == 3 else "", skill="cooking", level=LV[act], kind="block" if s.endswith("block") or s == "small_chorus_plant" else "item", notes=nt)
L(G, "garnished:dragon_breath", 8, "Dragon's breath fluid (End)", kind="block", notes="Haunting crestfallen flora into dragon's breath removed: an End item made in the Nether")
L(G, "garnished:sepia_fungus_colony", 4, "Nether forage", skill="farming", level=LV[4], kind="block")
for s, act in [("dusk_alloy", 3), ("dusk_sheet", 3), ("mortar_and_pestle", 3), ("ice_bucket", 3), ("venerable_delicacy", 3), ("nut_plant", 0)]:
    L(G, f"garnished:{s}", act, "Legacy item without a recipe", "hide", notes="No recipe or source in 2.1.9.2; hidden")
L(G, "mechanic:garnished_dye_blowing", 3, "Encased fan through dye fluid recolours blocks", "keep", station="create:encased_fan", skill="construction", level=15,
  kind="mechanic", nm="Dye blowing", notes="The one bulk dyer for every colour set (frameworks: one colour framework, hand, cauldron, fan). Dragons Plus dye-fluid contact colouring is off (create-core)")
L(G, "mechanic:garnished_freezing", 3, "Fan freezing", "merge", mech="datapack", repl="create_dragons_plus:freezing", kind="mechanic", nm="Garnished fan freezing",
  notes="One fan freezing: Garnished's 35 freezing recipes are replaced at the same paths by Create: Dragons Plus freezing recipes (garnished-unique ones) or removed (duplicates, dye and sugar loops, end stone)")
L(G, "mechanic:garnished_extruding", 3, "Mastic resin + lava in a Create extruder makes zultanite", "keep", station="create_mechanical_extruder:mechanical_extruder",
  skill="engineering", level=15, kind="mechanic", nm="Zultanite extruding",
  notes="Decor stone generator like Create's cobblestone (allowed). Removed: cashew mixture to end stone (End stone in Act 3) and every crushing that turned generated stone into ore, glowstone or metal")
L(G, "mechanic:garnished_worldgen", 0, "Nut trees, kelps, Nether and End flora, ritualistic stone blobs", "keep", kind="mechanic", nm="Garnished world generation",
  notes="Kept: forage is the Act 0 food base. Nut trees are plain features, not Dynamic Trees (request to nature family)")
L(G, "mob:minecraft:polar_bear", 0, "Polar bear drops meat and hide (loot modifier)", "keep", kind="mob", nm="Polar bear drops")
L(G, "loot:garnished:blocks/*", 0, "Block drops", "loot", mech="datapack", kind="loot", nm="Garnished block loot",
  notes="Fixed mod bugs: four decor blocks dropped a different block (polished dragon stone stairs/wall, small blue and light blue zultanite brick walls)")
L(G, "config:garnished-server", 3, "Config", "config", mech="config", kind="config", nm="Garnished server config",
  notes="conditionalEffectsUponConsumption=false: foods give no potion effects (table effects only)")

# ---------------------------------------------------------------- Create Confectionery
CC = "create_confectionery"
L(CC, "create_confectionery:*", 3, "Fallback: Act 3 Create kitchen, Cooking 15", station="exile:kitchen", skill="cooking", level=15, kind="block")
L(CC, "create_confectionery:*_bricks*", 3, "Chocolate and caramel bricks (decor)", station="exile:masonry_table", skill="construction", level=15, kind="block")
L(CC, "create_confectionery:gingerbrea*", 3, "Gingerbread blocks (decor)", station="exile:carpentry_bench", skill="construction", level=15, kind="block")
L(CC, "create_confectionery:gingerbread_*", 3, "Gingerbread blocks (decor)", station="exile:carpentry_bench", skill="construction", level=15, kind="block")
L(CC, "create_confectionery:*ruby*", 8, "Ruby chocolate needs dragon's breath", station="exile:kitchen", skill="cooking", level=55, kind="block",
  notes="End act: ruby chocolate's mixing takes dragon's breath")
L(CC, "create_confectionery:*_candy_3", 8, "Filled on a ruby chocolate bar", station="exile:kitchen", skill="cooking", level=55)
for t in ["axe", "hoe", "pickaxe", "shovel", "sword"]:
    L(CC, f"create_confectionery:candy_cane_{t}", "-", "Cut: no non-Tinkers gear", "cut", mech="datapack", repl=f"tconstruct:{'hand_axe' if t=='axe' else 'kama' if t=='hoe' else 'pickaxe' if t=='pickaxe' else 'mattock' if t=='shovel' else 'sword'}",
      notes="Rule 6; recipe removed")
L(CC, "create_confectionery:hot_chocolate_bottle", "-", "Merged into Farmer's Delight hot cocoa", "merge", mech="datapack", repl="farmersdelight:hot_cocoa",
  notes="One hot chocolate drink. The fluid stays: Create mixer makes it, the spout fills farmersdelight:hot_cocoa, soothing hot chocolate takes hot cocoa")
for s in ["black_chocolate", "white_chocolate", "caramel", "hot_chocolate"]:
    L(CC, f"create_confectionery:{s}", 3, "Fluid: Create mixer, heated", station="create:mechanical_mixer", skill="cooking", level=15, kind="block")
L(CC, "create_confectionery:*_bucket", 3, "Fluid buckets")
for s in ["cocoa_butter", "cocoa_powder", "crushed_cocoa"]:
    L(CC, f"create_confectionery:{s}", 3, "Create crushing and pressing of cocoa", station="create:crushing_wheel", skill="cooking", level=15)
L(CC, "create_confectionery:create_confectionery_icon", 3, "Creative tab icon", "hide")
L(CC, "create_confectionery:the_bright_side", 3, "Music disc", "keep", notes="Loot-only disc; kept as a find")
L(CC, "create_confectionery:little_gingerbread_man_spawn_egg", 3, "Spawn egg", "hide", notes="Creative only")
L(CC, "mob:create_confectionery:little_gingerbread_man", 3, "Gingerbread man companion", "keep", kind="mob", nm="Little gingerbread man",
  notes="Made by placing a gingerbread man; a cosmetic companion")
L(CC, "create_confectionery:candy_cane_block", 3, "Candy cane block (decor)", station="exile:masonry_table", skill="construction", level=15, kind="block")
L(CC, "effect:create_confectionery:*", 3, "Food buffs", "hook", mech="core-hook", kind="effect", nm="Confectionery effects",
  repl="Exile Core strips food-sourced mob effects (#84)", notes="Confectionery's sugar effects have no config switch")

# ---------------------------------------------------------------- Create Cafe
CF = "createcafe"
L(CF, "createcafe:*", 3, "Fallback: Act 3 Create kitchen, Cooking 15", station="exile:kitchen", skill="cooking", level=15, kind="block")
# Fruits Delight (2026-11-29) brings durian, fig, kiwi, lemon, lychee, orange, peach, persimmon and pineapple:
# fit_fruits_delight.py keeps those teas and bridges their c:fruits/<t> tags
ABSENT = {"aloe", "apricot", "avocado", "barberry", "blood", "cherry", "citron", "coconut", "dragonfruit", "gooseberry", "grape", "grapefruit",
          "guava", "jackfruit", "lavender", "lime", "mana", "mana_berry", "mandarin", "papaya", "passionfruit",
          "plum", "pomegranate", "pomelo", "redlove", "starfruit", "tamarind", "yucca", "blood_orange"}
for t in sorted(ABSENT):
    L(CF, f"createcafe:{t}_tea*", 3, "Tea of a fruit the pack lacks", "hide", mech="none",
      notes="Its fruit tag is empty in this pack, so the mod's own tag_empty conditions already skip the recipe; hidden so EMI does not list it")
    L(CF, f"createcafe:{t}_milk_tea", 3, "Milk tea of a fruit the pack lacks", "hide")
for s in ["coconut_syrup", "coconut_syrup_bucket", "coconut_iced_coffee", "mint_syrup", "mint_syrup_bucket", "mint_iced_coffee", "blood_orange", "mana_berries"]:
    L(CF, f"createcafe:{s}", 3, "Needs a fruit or herb the pack lacks", "hide",
      notes="blood_orange and mana_berries only come from Blood Magic/Botania loot (absent)" if s in ("blood_orange", "mana_berries") else "No coconut or mint in the pack")
L(CF, "createcafe:caramel_syrup", "-", "Merged into Confectionery caramel", "merge", mech="datapack", repl="create_confectionery:caramel",
  notes="One caramel. Caramel iced coffee is filled with Confectionery caramel; the syrup mixing recipe is removed", kind="block")
L(CF, "createcafe:caramel_syrup_bucket", "-", "Merged with the syrup", "merge", mech="datapack", repl="create_confectionery:caramel_bucket")
L(CF, "createcafe:black_coffee", 3, "Legacy item", "hide", notes="No recipe; createcafe:coffee fluid and iced coffee are the coffee")
for s in ["coffee_crop", "cassava_crop"]:
    L(CF, f"createcafe:{s}", 0, "Crop: plant seeds; Farming 1", skill="farming", level=1, kind="block",
      notes="RightClickHarvest replants; Farming XP in exile/skill_xp/createcafe.json. Seeds come from forage (loot modifier on grass)")
for s in ["coffee_seeds", "cassava_seeds", "coffee_fruit", "cassava_root"]:
    L(CF, f"createcafe:{s}", 0, "Grass forage and the crop", skill="farming", level=1)
for s in ["coffee_beans", "roasted_coffee_beans", "coffee_grounds", "coffee", "coffee_bucket", "tapioca_flour", "raw_boba", "melted_sugar", "melted_sugar_bucket",
          "filling", "filling_bucket", "oreo_dough", "oreo_crushed", "oreo_half_raw", "oreo_incomplete", "boba_cup", "empty_boba_cup", "iced_coffee_cup", "iced_coffee_cup_ice"]:
    L(CF, f"createcafe:{s}", 3, "Create cafe chain: mill, mixer, spout", station="exile:kitchen", skill="cooking", level=15,
      kind="block" if s in ("coffee", "melted_sugar", "filling") else "item")
L(CF, "config:createcafe-server", 3, "Config", "config", mech="config", kind="config", nm="Create Cafe server config",
  notes="effectDuration=1 (the minimum): caffeine is a one-second blip until Core strips food effects")
L(CF, "effect:createcafe:*", 3, "Caffeine and crash", "hook", mech="core-hook", kind="effect", nm="Cafe drink effects",
  repl="Exile Core strips food-sourced mob effects (#84)", notes="Caffeine could become a stamina verb later; no buff meanwhile")

# ---------------------------------------------------------------- RightClickHarvest
R = "rightclickharvest"
L(R, "mechanic:rightclickharvest", 0, "Right-click a ripe crop to harvest and replant", "config", skill="farming", level=1, mech="config", kind="mechanic",
  nm="Right-click harvest", notes="The one harvesting verb (#101). harvestInRadius off: area harvest is the Tinkers kama/scythe's job. No hoe needed; no hunger or vanilla XP cost (Core calories and Farming XP)")
L(R, "mechanic:rightclickharvest_xp_soil", 0, "Harvesting pays Farming XP and depletes soil", "hook", skill="farming", level=1, mech="core-hook", kind="mechanic",
  nm="RCH Farming XP and soil", repl="Exile Core listens to RightClickHarvest's harvest event (#101)",
  notes="Core's block-break XP already pays for mature crops broken; a right-click harvest is not a break, so Core must hook RCH's post-harvest event, pay skill_xp and draw soil nitrogen. Quark Simple Harvest off is the quark family's")
L(R, "mechanic:rightclickharvest_blacklist", 0, "Crops RCH must not touch", "retag", mech="datapack", kind="mechanic", nm="RCH blacklist",
  notes="Dynamic Trees fruit and cocoa pods (they are tree parts that drop through DT) added to rightclickharvest:blacklist; FD tomatoes stay blacklisted by the mod (FD handles them)")

# ---------------------------------------------------------------- food rows to the ledger
def food_act(i, d, mod):
    t = d["tier"]
    if mod == FD:
        return {"raw": 0, "campfire": 0, "cooked": 1, "complex": 2}[t]
    if mod == G:
        if i in F.END: return 8
        if i in F.DEEP or "tenebrous" in i: return 6
        if i in F.NETHER: return 4
        if t in ("raw",) or i in ("garnished:cooked_polar_bear_meat", "garnished:dried_dulse_kelp", "garnished:dried_vermilion_kelp"): return 0
        return 3
    if mod == CC:
        return 8 if ("ruby" in i or i.endswith("_candy_3")) else 3
    return 0 if t == "raw" and i not in ("createcafe:blood_orange", "createcafe:mana_berries") else 3
HIDE_FX = {f"garnished:cinder_{n}_{F.CINDER_FX[n]}" for n in F.NUTS}
EXIST = json.load(open(CORE + "foods/farmersdelight.json"))
FD_ALL = dict(EXIST); FD_ALL.update(F.FD)
for mod, D in [(FD, FD_ALL), (G, F.G), (CC, F.CC), (CF, F.CAFE)]:
    for i, d in D.items():
        if i in ("garnished:sugar_cube", "garnished:apple_cider", "farmersdelight:wheat_dough", "create_confectionery:hot_chocolate_bottle") or i in HIDE_FX:
            continue
        if mod == CF and any(i == f"createcafe:{t}_milk_tea" for t in ABSENT): continue
        if i in ("createcafe:coconut_iced_coffee", "createcafe:mint_iced_coffee", "createcafe:blood_orange", "createcafe:mana_berries"): continue
        if i in ("garnished:venerable_delicacy",): continue
        act = food_act(i, d, mod); t = d["tier"]
        if t == "raw": st, sk, lv = "", "farming", LV[act]
        elif t == "campfire": st, sk, lv = ("create:encased_fan" if act >= 3 else "minecraft:campfire"), "cooking", LV[act]
        elif t == "cooked": st, sk, lv = "exile:kitchen", "cooking", LV[act]
        else: st, sk, lv = "exile:kitchen", "cooking", LV[act] + (5 if act < 8 else 5)
        gate = {"raw": "Forage, hunt or cut", "campfire": "One ingredient over fire or smoke", "cooked": "One technique at a kitchen station",
                "complex": "Assembled from an intermediate"}[t]
        eff = d.get("table_effect")
        note = f"Food row: {d['calories']} kcal, tier {t}" + (f", table effect {eff}" if eff else "") + (f", variety {d['variety']}" if d.get("variety") else "")
        prior = [r for r in ROWS if r["item"] == i]
        if prior:
            prior[-1]["notes"] = (prior[-1]["notes"] + ". " if prior[-1]["notes"] else "") + note
            continue
        L(mod, i, act, gate, "keep", station=st, skill=sk, level=lv, notes=note)

# ---------------------------------------------------------------- datapack: Farmer's Delight
for r in ["diamond_knife", "flint_knife", "golden_knife", "iron_knife", "netherite_knife_smithing", "gold_nugget_from_blasting_knife",
          "gold_nugget_from_smelting_knife", "iron_nugget_from_blasting_knife", "iron_nugget_from_smelting_knife",
          "wheat_dough_from_egg", "wheat_dough_from_water", "bread_from_smelting", "bread_from_smoking"]:
    remove("farmersdelight:" + r)
for fl in ["allium", "azure_bluet", "blue_orchid", "cornflower", "dandelion", "ink_sac", "lily_of_the_valley", "orange_tulip", "oxeye_daisy", "pink_tulip",
           "poppy", "red_tulip", "torchflower", "white_tulip", "wither_rose"]:
    remove("farmersdelight:cutting/" + fl)
wj(DP + "farmersdelight/tags/item/tools/knives.json", {"replace": False, "values": [{"id": "tconstruct:dagger", "required": False}]})
wj(DP + "farmersdelight/tags/item/enchantable/knife.json", {"replace": True, "values": [f"farmersdelight:{k}" for k in KNIVES]})
DROP = {f"farmersdelight:{k}" for k in KNIVES} | {"farmersdelight:cooking_pot", "farmersdelight:skillet"}
for lt, v in IX[FD]["loot_tables"].items():
    if "chests/" not in lt: continue
    names = [e.get("name") for p in v["pools"] for e in p["entries"]]
    if not DROP & set(names): continue
    nv = copy.deepcopy(v); pools = []
    for p in nv["pools"]:
        p["entries"] = [e for e in p["entries"] if e.get("name") not in DROP]
        if any(e.get("type") != "minecraft:empty" for e in p["entries"]): pools.append(p)
    nv["pools"] = pools
    ns, p = lt.split(":"); wj(DP + f"{ns}/loot_table/{p}.json", nv)

# ---------------------------------------------------------------- datapack: Garnished
GR = IX[G]["recipes"]
for rid in GR:
    if rid.startswith(("garnished:hatchet/", "garnished:integration/hatchet/")): remove(rid)
for rid in ["garnished:integration/cutting/senile_bone_from_tusk", "garnished:integration/cutting/senile_bone_from_irate_tusk",
            "garnished:crushing/zultanite/copper_from_zultanite", "garnished:crushing/zultanite/gold_from_zultanite",
            "garnished:crushing/zultanite/iron_from_zultanite", "garnished:crushing/zultanite/zinc_from_zultanite",
            "garnished:crushing/materials_from_unstable_stone", "garnished:crushing/materials_from_carnotite",
            "garnished:sequenced_assembly/ender_dragon_egg", "garnished:haunting/dragon_breath", "garnished:mixing/chocolate_from_hazelnut",
            "garnished:sequenced_assembly/cookie_from_macadamia", "garnished:integration/mechanicalextruder/extruding/from_cashew_mixture",
            "garnished:compacting/sugar_cube", "garnished:sugar_from_sugar_cube", "garnished:salt_compound_block", "garnished:salt_compound_from_block",
            "garnished:integration/create_aquatic_ambitions/crushed_salt_crushing", "garnished:integration/create_aquatic_ambitions/crushed_salt_milling"]:
    remove(rid)
for rid in GR:
    if rid.startswith("garnished:compacting/effect/"): remove(rid)
# salt: every recipe that takes salt compound takes the one salt
SALT_SKIP = {"garnished:salt_compound_block", "garnished:salt_compound_from_block"}
for rid, r in GR.items():
    if rid in SALT_SKIP or rid.startswith("garnished:compacting/effect/"): continue
    s = json.dumps(r)
    if '"item": "garnished:salt_compound"' in s and rid != "garnished:sequenced_assembly/salt_compound":
        replace(rid, json.loads(s.replace('{"item": "garnished:salt_compound"}', '{"tag": "c:dusts/salt"}')))
sa = copy.deepcopy(GR["garnished:sequenced_assembly/salt_compound"])
sa = json.loads(json.dumps(sa).replace('"id": "garnished:salt_compound"', '"id": "chemlib:sodium_chloride_dust"'))
replace("garnished:sequenced_assembly/salt_compound", sa)
for rid in ["garnished:crushing/crushed_salt", "garnished:milling/crushed_salt"]:
    r = copy.deepcopy(GR[rid])
    r["results"] = [x for x in r["results"] if "nugget" not in json.dumps(x)]
    replace(rid, r)
# sugar cube in sweet tea
st = copy.deepcopy(GR["garnished:mixing/sweet_tea"])
st = json.loads(json.dumps(st).replace('{"item": "garnished:sugar_cube"}', '{"item": "minecraft:sugar"}'))
replace("garnished:mixing/sweet_tea", st)
# apple cider bottle is FD's
for rid in ["garnished:filling/apple_cider", "garnished:deploying/bitter_apple_cider", "garnished:deploying/cryptic_apple_cider"]:
    r = json.dumps(GR[rid]).replace('{"item": "garnished:apple_cider"}', '{"item": "farmersdelight:apple_cider"}').replace('{"id": "garnished:apple_cider"}', '{"id": "farmersdelight:apple_cider"}')
    replace(rid, json.loads(r))
em = copy.deepcopy(GR["garnished:emptying/apple_cider"]); em["ingredients"] = [{"item": "farmersdelight:apple_cider"}]
replace("garnished:emptying/apple_cider", em)
# freezing: one fan freezing (Dragons Plus)
KEEP_FREEZE = {"create/scoria_from_scorchia", "garnished/brittle_dust_from_cinder_flour", "garnished/chilled_apple_from_apple", "garnished/frost_from_sugar",
               "garnished/icy_mastic_chunk", "garnished/void_dust_from_volatile_dust", "garnished/voltaic_sea_grass_from_sea_grass",
               "minecraft/chorus_flower_from_chorus_plant", "minecraft/dried_kelp_block_from_garnished_kelp_block", "minecraft/dried_kelp_from_garnished_kelp",
               "minecraft/kelp_from_garnished_kelp", "minecraft/netherrack_from_magma_block", "minecraft/powder_snow_bucket_from_water_bucket",
               "minecraft/soul_soil_from_soul_sand"}
nfz_keep = nfz_rm = 0
for rid, r in GR.items():
    if not rid.startswith("garnished:freezing/"): continue
    p = rid.split("freezing/", 1)[1]
    if p in KEEP_FREEZE:
        res = []
        for x in r["results"]:
            o = {"id": x["item"]["id"]}
            if x.get("count", 1) != 1: o["count"] = x["count"]
            if "chance" in x: o["chance"] = x["chance"]
            res.append(o)
        replace(rid, {"type": "create_dragons_plus:freezing", "ingredients": r["ingredients"], "results": res}); nfz_keep += 1
    else:
        remove(rid); nfz_rm += 1
# loot: blocks that dropped a different block
LT = IX[G]["loot_tables"]
fixed = []
for lt, v in LT.items():
    if not lt.startswith("garnished:blocks/"): continue
    b = "garnished:" + lt.split("blocks/")[1]
    if b not in IX[G]["items"]: continue
    es = [e for p in v.get("pools", []) for e in p["entries"]]
    if len(v.get("pools", [])) == 1 and len(es) == 1 and es[0].get("type") == "minecraft:item" and es[0].get("name") != b and not es[0].get("functions") \
            and any(k in b for k in ("stone", "zultanite", "carnotite", "bricks", "remnant", "garnish")):
        nv = copy.deepcopy(v); nv["pools"][0]["entries"][0]["name"] = b
        wj(DP + f"garnished/loot_table/blocks/{lt.split('blocks/')[1]}.json", nv); fixed.append((lt, es[0]["name"]))

# ---------------------------------------------------------------- datapack: Confectionery and Cafe
for t in ["axe", "hoe", "pickaxe", "shovel", "sword"]:
    remove(f"create_confectionery:candy_cane_{t}_recipe")
CR = IX[CC]["recipes"]
for rid in ["create_confectionery:hot_chocolate_bottle_recipe", "create_confectionery:hot_chocolate_drain", "create_confectionery:soothing_hot_chocolate_recipe"]:
    replace(rid, json.loads(json.dumps(CR[rid]).replace("create_confectionery:hot_chocolate_bottle", "farmersdelight:hot_cocoa")))
AR = IX[CF]["recipes"]
replace("createcafe:filling/coffee/caramel_iced_coffee_filling",
        json.loads(json.dumps(AR["createcafe:filling/coffee/caramel_iced_coffee_filling"]).replace("createcafe:caramel_syrup", "create_confectionery:caramel")))
remove("createcafe:mixing/syrups/caramel_syrup_mixing")
# RightClickHarvest blacklist
wj(DP + "rightclickharvest/tags/block/blacklist.json", {"replace": False, "values": [{"id": x, "required": False} for x in
   ["dynamictrees:cocoa", "dynamictrees:apple", "dtquark:ancient_fruit", "dynamictreesplus:saguaro_fruit"]]})

# ---------------------------------------------------------------- wave 2
FDR = IX[FD]["recipes"]
remove("farmersdelight:rope"); remove("farmersdelight:rope_from_safety_net")
for rid in ["farmersdelight:rope_fence", "farmersdelight:rope_fence_gate", "farmersdelight:safety_net"]:
    replace(rid, json.loads(json.dumps(FDR[rid]).replace('{"item": "farmersdelight:rope"}', '{"tag": "c:ropes"}')))
cp = copy.deepcopy(FDR["farmersdelight:cooking_pot"]); cp["key"]["S"] = {"tag": "c:rods/wooden"}
cp["key"]["W"] = {"item": "exile_core:clay_cooking_pot"}   # #2910: cast around the clay pot, its Act 0 form
replace("farmersdelight:cooking_pot", cp)   # wooden shovel is cut gear
remove("farmersdelight:salvaging/leather_armor")   # leather armour is cut gear
for lt, v in IX[FD]["loot_tables"].items():
    if "chests/" not in lt or "farmersdelight:rope" not in json.dumps(v): continue
    ns, p_ = lt.split(":"); path = DP + f"{ns}/loot_table/{p_}.json"
    base = json.load(open(path)) if os.path.exists(path) and path in WRITTEN else v
    wj(path, json.loads(json.dumps(base).replace('"farmersdelight:rope"', '"supplementaries:rope"')))
# food rows other families asked for (their mods have no foods/ file yet)
OTHER = {
 "createaddition": {"createaddition:honey_cake": dict(calories=2400, carbs=60, protein=8, fat=20, vitamins=2, tier="complex", group="bread", table_effect="sure_foot", variety="cake"),
                    "createaddition:chocolate_cake": dict(calories=2600, carbs=60, protein=10, fat=26, vitamins=1, tier="complex", group="bread", table_effect="sure_foot", variety="cake")},
 "dndesires": {f"dndesires:{m}_milkshake": dict(calories=400, carbs=14, protein=4, fat=6, vitamins=3 if m in ("glowberry", "pumpkin", "strawberry") else 1,
                                                 tier="cooked", group="cooked", variety="milkshake") for m in ("chocolate", "glowberry", "pumpkin", "strawberry", "vanilla")},
 "oritech": {"oritech:banana": dict(calories=110, carbs=6, protein=1, fat=0, vitamins=7, tier="raw", group="fruit")},
}
for mod, rows_ in OTHER.items():
    path = CORE + f"foods/{mod}.json"
    cur = json.load(open(path)) if os.path.exists(path) else {}
    for k, v in rows_.items(): cur.setdefault(k, v)
    wj(path, cur)

# ---------------------------------------------------------------- wave 3: consolidation
W3 = []   # (item, act, gate, change, repl, notes)
def rw(rid, pairs):
    t = json.dumps(cur_r(rid))
    for a_, b_ in pairs: t = t.replace(a_, b_)
    replace(rid, json.loads(t))
# 1 sweetened nuts are garnished nuts (two sugar coats for one job)
for n_ in F.NUTS:
    remove(f"garnished:sweetened_{n_}"); remove(f"garnished:deploying/sweetened_{n_}_from_application")
    W3.append((f"garnished:sweetened_{n_}", 3, "merge", f"garnished:{n_}", "Sugar-coated nut; the garnish coat is already sugar. Recipes removed"))
remove("garnished:sweetened_nut_mix"); remove("garnished:sweetened_nut_mix_from_regular_nut_mix")
W3.append(("garnished:sweetened_nut_mix", 3, "merge", "garnished:nut_mix", "Recipes removed"))
wj(DP + "garnished/tags/item/sweetened_nuts.json", {"replace": True, "values": ["#garnished:garnished_nuts"]})
# 2 melted cinder nuts only fed the (removed) effect nuts
for n_ in F.NUTS:
    remove(f"garnished:mixing/melted_cinder_{n_}")
    W3.append((f"garnished:melted_cinder_{n_}", "-", "cut", f"garnished:cinder_{n_}", "Dead end once the effect nuts went; its mixing recipe removed"))
# 3 colour variants of one dish or candy
for c_ in ["blue", "green", "orange", "purple", "yellow"]:
    remove(f"garnished:sequenced_assembly/venerable_delicacy/{c_}")
    W3.append((f"garnished:venerable_delicacy_{c_}", 3, "merge", "garnished:venerable_delicacy_red", "Colour variant of one dish; the one sequence takes any coloured mastic paste"))
rw("garnished:sequenced_assembly/venerable_delicacy/red", [('{"item": "garnished:mastic_paste_red"}', '{"tag": "garnished:coloured_mastic_paste"}')])
for c_ in ["blue", "green", "orange", "purple", "red", "yellow"]:
    remove(f"garnished:deploying/slime_drops/{c_}")
    W3.append((f"garnished:slime_drop_{c_}", 3, "merge", "garnished:slime_drop", "Mastic-coated colour variant used by nothing; deploying recipe removed"))
for base in ["chocolate", "black_chocolate", "white_chocolate", "ruby_chocolate"]:
    for k_ in ("1", "2", "3"):
        remove(f"create_confectionery:{base}_candy_{k_}_recipe")
        W3.append((f"create_confectionery:{base}_candy_{k_}", 8 if base == "ruby_chocolate" else 3, "merge", f"create_confectionery:{base}_candy",
                   "Same chocolate shell on a different bar; one candy per chocolate (filled on caramel)"))
for s_ in ["dark_chocolate_candy", "dark_chocolate_glazed_berries"]:
    W3.append((f"create_confectionery:{s_}", 3, "hide", "", "Legacy 'dark' chocolate (black chocolate is the dark one); no recipe"))
# 4 one molten sugar: Cafe's melted sugar is Confectionery caramel
n_ms = 0
for rid, r in IX[CF]["recipes"].items():
    if "createcafe:melted_sugar" in json.dumps(r) and rid != "createcafe:mixing/sugar_melting" and rid != "createcafe:mixing/syrups/caramel_syrup_mixing":
        rw(rid, [("createcafe:melted_sugar", "create_confectionery:caramel")]); n_ms += 1
for fruit in ("banana", "coconut", "raspberry", "strawberry"):
    rid = f"createcafe:mixing/syrups/{fruit}_syrup_mixing"
    doc = cur_r(rid)
    doc["ingredients"][1] = {"amount": 250, "type": "neoforge:tag", "tag": "minecraft:water"}
    replace(rid, doc)
remove("createcafe:mixing/sugar_melting")
W3.append(("createcafe:melted_sugar", 3, "merge", "create_confectionery:caramel", f"Heated sugar, the same fluid; {n_ms} Cafe recipes retargeted, melting recipe removed"))
W3.append(("createcafe:melted_sugar_bucket", 3, "merge", "create_confectionery:caramel_bucket", ""))
# 5 one dragon's breath fluid, one ender dust
remove("garnished:emptying/dragon_breath"); remove("garnished:filling/dragon_breath")
W3.append(("garnished:dragon_breath", 8, "merge", "create_dragons_plus:dragon_breath", "Dragons Plus fluid fills and empties bottles; Garnished recipes read #c:dragon_breath"))
W3.append(("garnished:dragon_breath_bucket", 8, "merge", "create_dragons_plus:dragon_breath_bucket", ""))
for rid, r in GR.items():
    if '"item": "garnished:crushed_ender_pearl"' in json.dumps(cur_r(rid)):
        rw(rid, [('{"item": "garnished:crushed_ender_pearl"}', '{"tag": "c:dusts/ender_pearl"}')])
# (integration, wave 3 merge cycle: Garnished's crushed ender pearl is the survivor; storage merges AE2's ender dust into it)
L(G, "garnished:crushed_ender_pearl", 5, "Wave 3 consolidation", "keep",
  notes="Integration (wave 3 merge cycle): survivor of #c:dusts/ender_pearl; AE2's ender dust merges into it (storage). Milled from ender pearls on a Create millstone")
# 6 one route per Garnished dish: the kitchen pot, unless Create is the point
def rtype(r): return r.get("type", "").split(":")[-1]
n_pot = n_craft = 0
byout = {}
for rid, r in GR.items():
    for o in re.findall(r'"id": "([^"]+)"', json.dumps(r.get("result", r.get("results", "")))): byout.setdefault(o, []).append(rid)
for rid in sorted(GR):
    if not rid.startswith("garnished:integration/cooking/"): continue
    o = re.findall(r'"id": "([^"]+)"', json.dumps(GR[rid].get("result", GR[rid].get("results", ""))))[0]
    if rid == "garnished:integration/cooking/illuminating_cocktail":   # mod bug: the pot made grim stew
        rw(rid, [('"id": "garnished:grim_stew"', '"id": "garnished:illuminating_cocktail"')]); o = "garnished:illuminating_cocktail"
    others = [x for x in byout.get(o, []) if not x.startswith("garnished:integration/cooking/")]
    crafts = [x for x in others if rtype(GR[x]) in ("crafting_shaped", "crafting_shapeless")]
    creates = [x for x in others if x not in crafts]
    if creates:
        remove(rid); n_pot += 1
    for x in crafts:
        if x not in CUR or "neoforge:false" not in json.dumps(CUR[x]):
            remove(x); CUR[x] = {"neoforge:conditions": [{"type": "neoforge:false"}]}; n_craft += 1
L(G, "mechanic:garnished_one_route_per_dish", 3, "Each Garnished dish has one route", "recipe", station="exile:kitchen", skill="cooking", level=15,
  mech="datapack", kind="mechanic", nm="One route per Garnished dish",
  notes=f"Wave 3: {n_craft} crafting-table duplicates of cooking-pot dishes removed (the pot is the kitchen); {n_pot} pot duplicates of Create-built dishes "
        "(mechanical crafting, sequenced assembly) removed (Create is the point). The pot recipe for illuminating cocktail made grim stew (mod bug): fixed")
# integration (wave 3, quark's request): Quark framed glass is merged into Create Framed's, so its dye blowing goes
for rid in GR:
    if rid.startswith("garnished:dye_blowing/quark/"): remove(rid)
L(G, "recipe:garnished:dye_blowing/quark/*", 3, "Fan dyeing of Quark glass", "cut", mech="datapack", repl="createframed dye blowing", kind="recipe",
  nm="Quark dye blowing", notes="Integration (wave 3, quark's request): Quark's framed glass is merged into Create Framed's")
# wave 3b (frameworks): one plant oil, one dye-fluid catalyst
for rid in ["garnished:emptying/peanut_oil", "garnished:filling/peanut_oil", "garnished:integration/createaddition/liquid_burning/peanut_oil",
            "garnished:integration/mechanicalextruder/extruding/from_peanut_oil"]:
    remove(rid)
rw("garnished:mixing/peanut_oil", [('"id": "garnished:peanut_oil"', '"id": "createdieselgenerators:plant_oil"')])
rw("garnished:sequenced_assembly/peanut_oil_and_cinder_sandwich",
   [('{"amount": 250, "fluid": "garnished:peanut_oil", "type": "fluid_stack"}', '{"amount": 250, "fluid_tag": "c:plantoil", "type": "fluid_tag"}')])
W3.append(("garnished:peanut_oil", 3, "merge", "createdieselgenerators:plant_oil",
           "Wave 3b (frameworks): one plant oil. Pressing peanuts makes Diesel's plant oil; the sandwich takes #c:plantoil; Garnished's bottle, its fill/empty, "
           "its Crafts and Additions burning (fuels come from the fuel table) and its extruder dripstone recipe removed"))
W3.append(("garnished:peanut_oil_bucket", 3, "merge", "createdieselgenerators:plant_oil_bucket", "Wave 3b: one plant oil"))
COLS16 = ["black", "blue", "brown", "cyan", "gray", "green", "light_blue", "light_gray", "lime", "magenta", "orange", "pink", "purple", "red", "white", "yellow"]
for c_ in COLS16:
    wj(DP + f"garnished/tags/fluid/fan_processing_catalysts/dye/{c_}.json", {"replace": True, "values": [{"id": f"#c:dyes/{c_}", "required": False}]})
    wj(DP + f"garnished/tags/block/fan_processing_catalysts/dye/{c_}.json", {"replace": True, "values": []})
    add(f"garnished:dye_blowing/garnished/{c_}/zultanite", {
        "type": f"garnished:{c_}_dye_blowing",
        "ingredients": [[{"item": f"garnished:{x}_zultanite"} for x in COLS16 if x != c_] + [{"item": "garnished:zultanite"}]],
        "results": [{"count": 1, "item": {"id": f"garnished:{c_}_zultanite"}}]})
L(G, "mechanic:garnished_dye_catalysts", 3, "Fan through dye fluid", "retag", mech="datapack", kind="mechanic", nm="Dye catalysts",
  notes="Wave 3b (frameworks): the dye catalyst tags hold only #c:dyes/<colour> fluid (mastic resin no longer a second dye fluid); the block catalyst tags are empty "
        "(Create Connected's catalyst blocks dropped). Base zultanite dyes by fan (16 new recipes); cut and polished forms follow by stonecutting")
W3_COUNTS = dict(pot=n_pot, craft=n_craft, melted_sugar=n_ms)
for item, act, ch, repl, nt in W3:
    mod = item.split(":")[0]
    L(mod, item, act, "Wave 3 consolidation", ch, mech="datapack" if ch != "hide" else "none", repl=repl, notes="Wave 3: " + nt)

# ---------------------------------------------------------------- Exile Core: foods
def clean(d):
    o = {k: d[k] for k in ("calories", "carbs", "protein", "fat", "vitamins", "tier", "group")}
    for k in ("poison", "table_effect", "variety", "minutes", "xp"):
        if k in d: o[k] = d[k]
    return o
fdout = dict(EXIST)
for k, v in F.FD.items():
    if k not in fdout: fdout[k] = clean(v)
wj(CORE + "foods/farmersdelight.json", fdout)
wj(CORE + "foods/garnished.json", {k: clean(v) for k, v in F.G.items()})
wj(CORE + "foods/create_confectionery.json", {k: clean(v) for k, v in F.CC.items()})
wj(CORE + "foods/createcafe.json", {k: clean(v) for k, v in F.CAFE.items()})
# skill xp
sx = json.load(open(CORE + "skill_xp/farmersdelight.json"))
sx["entries"].update({"farmersdelight:sandy_shrub": {"xp": 1, "calories": 1}, "farmersdelight:rice_panicles": {"xp": 3, "calories": 2},
                      "farmersdelight:tomatoes": {"xp": 3, "calories": 2}, "farmersdelight:tomatoes_on_rope": {"xp": 3, "calories": 2}})
wj(CORE + "skill_xp/farmersdelight.json", sx)
wj(CORE + "skill_xp/garnished.json", {"skill": "farming", "entries": {
    "garnished:bok_choy_plant": {"xp": 3, "calories": 2}, "garnished:sepia_fungus_colony": {"xp": 4, "calories": 1},
    "garnished:pansophical_daisy": {"xp": 1, "calories": 1}, "garnished:incandescent_lily": {"xp": 1, "calories": 1},
    "garnished:barren_roots": {"xp": 1, "calories": 1}, "garnished:aureate_shrub": {"xp": 1, "calories": 1}}})
wj(CORE + "skill_xp/createcafe.json", {"skill": "farming", "entries": {
    "createcafe:coffee_crop": {"xp": 3, "calories": 2}, "createcafe:cassava_crop": {"xp": 3, "calories": 2}}})

# ---------------------------------------------------------------- configs
def wt(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True); open(path, "w").write(text); WRITTEN.append(path)
wt(REPO + "/pack/config/farmersdelight-common.toml", """# Farmer's Delight: only the keys the pack changes (food family, docs/progression/families/food.md)

[settings]
\t# No emerald trades in the pack (rule 8); villagers trade coins
\tenableFarmerFDTrades = false
\tenableWanderingTraderFDTrades = false

[farming]
\t# Exile Core's soil decides crop growth; rich soil is a fertile soil type there, not a random growth tick
\trichSoilBoostChance = 0.0
\t# One rope (ruling R4): broken tomato vines leave Supplementaries rope
\tdefaultTomatoVineRope = "supplementaries:rope"

[crafting]
\t# EMI is the recipe viewer; the pot's recipe book is a second menu
\tenableCookingPotRecipeBook = false

[overrides]
\t# Comfort and Nourishment are cut: foods give calories, nutrients and table effects only
\tenableVanillaSoupExtraEffects = false
""")
rch = open(_PACK_RUN + "/server/config/rightclickharvest.json5").read()
rch = rch.replace('"harvestInRadius": true', '"harvestInRadius": false')
rch = rch.replace('"hasUserBeenWarnedForNotUsingHoe": false', '"hasUserBeenWarnedForNotUsingHoe": true')
rch = "// RightClickHarvest (food family): radius harvest off (the Tinkers kama and scythe harvest areas); no hoe, no hunger or vanilla XP cost (Core calories and Farming XP, #101)\n" + rch
wt(REPO + "/pack/config/rightclickharvest.json5", rch)
wt(REPO + "/pack/config/garnished-server.toml", """# Garnished: only the keys the pack changes (food family)

[item]
\t# Foods give calories, nutrients and table effects, not potion effects (cinder nuts and dishes)
\tconditionalEffectsUponConsumption = false
""")
wt(REPO + "/pack/config/createcafe-server.toml", """# Create Cafe: only the keys the pack changes (food family)

["Server Config"]
\t# Drinks give no lasting buff; 1 is the smallest allowed value until Exile Core strips food effects
\teffectDuration = 1
""")

# ---------------------------------------------------------------- ledger
seen = set(); out = []
for r in ROWS:
    k = (r["item"])
    if k in seen and not r["item"].startswith(("recipe:",)):
        out = [x for x in out if x["item"] != k]
    seen.add(k); out.append(r)
# globs first, then specifics
def rank(r):
    i = r["item"]
    if i.endswith(":*"): return 0
    if "*" in i: return 1
    return 2
out.sort(key=rank)
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
with open(REPO + "/docs/progression/ledger/food.csv", "w", newline="") as f:
    w = csv.DictWriter(f, COLS); w.writeheader(); w.writerows(out)
print("rows", len(out), "files", len(WRITTEN), "missing recipes", MISSING)
print("w3", W3_COUNTS, len(W3)); print("freezing kept", nfz_keep, "removed", nfz_rm, "loot fixed", fixed)
