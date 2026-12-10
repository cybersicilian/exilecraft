#!/usr/bin/env python3
"""Generate the gear family's ledger, data pack files and configs."""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. It reads a Create Stuff Additions index entry the pack no longer has.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/gear/gen_gear.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import csv, json, os, re, fnmatch

REPO = _REPO
IDX = _IDX
DP = os.path.join(REPO, "datapacks/exile-progression/data")
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75, 11: 85}
FALSE = {"neoforge:conditions": [{"type": "neoforge:false"}]}

def load(j):
    return json.load(open(os.path.join(IDX, j)))

TC = load("NeoTinkers-1.21.1-3.12.1-v1.33-dev.json")
AP = load("Apotheosis-1.21.1-8.9.0.json")
AE = load("ApothicEnchanting-1.21.1-1.6.4.json")
SA = load("create-stuff-additions1.21.1_v2.1.4b.json")
CG = load("creategoggles-1.21.1-6.1.1-_NEOFORGE_.json")
FA = load("firstaid-1.3.6+neoforge1.21.1.json")
PC = load("ParCool-1.21.1-4.0.2.0.json")
VN = load("server-1.21.1-20240808.144430-extra.json")
ALLREC = {}
for d in (TC, AP, AE, SA, CG, FA, PC, VN):
    ALLREC.update(d.get("recipes", {}))
ALLLOOT = {}
for d in (TC, AP, AE, SA, CG, FA, PC, VN):
    ALLLOOT.update(d.get("loot_tables", {}))

written = {"recipe_remove": 0, "recipe_replace": 0, "recipe_add": 0, "loot": 0, "tag": 0, "worldgen": 0, "weapon_attributes": 0, "other": 0}

def wjson(path, obj, kind):
    full = os.path.join(DP, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    written[kind] += 1

def rpath(rid):
    ns, p = rid.split(":", 1)
    return f"{ns}/recipe/{p}.json"

def remove(rid):
    assert rid in ALLREC, rid
    wjson(rpath(rid), FALSE, "recipe_remove")

def replace(rid, obj):
    assert rid in ALLREC, rid
    wjson(rpath(rid), obj, "recipe_replace")

def add(rid, obj):
    assert rid not in ALLREC, rid
    wjson(rpath(rid), obj, "recipe_add")

def sub(obj, pairs):
    s = json.dumps(obj)
    for a, b in pairs:
        s = s.replace(a, b)
    return json.loads(s)

# ---------------------------------------------------------------- Tinkers materials
KEEP_MATS = {  # material -> (act, heat, note)
    "wood": (0, "none", "handles, every species"), "rock": (0, "none", "rock heads"), "flint": (0, "none", "the first heads"),
    "bone": (0, "none", "bone heads and handles"), "leather": (0, "none", "bindings, light armor"),
    "string": (0, "none", "bindings, bowstrings"),
    "feather": (0, "none", "arrow fletching; not on the Materials tab, kept so arrows can be finished (design call)"),
    "copper": (0, "Fire", "heads and plates; hand forging is a hook (Exile Tinkers), cast from the Act 1 smeltery now"),
    "slimewood": (0, "none", "greenheart (0), skyroot (1), bloodshroom (4), enderbark (8)"),
    "earthslime": (0, "none", "earth slime island"), "slimeskin": (0, "none", "slime island skins (earth 0, sky 1, ichor 4, ender 8)"),
    "slimeball": (0, "none", "slime bindings, by slime type"),
    "iron": (1, "Hot", "the first strong heads"), "pig_iron": (1, "Fire", "stands in for cast iron: reads #c:ingots/cast_iron and c:molten_cast_iron (rename and recolor: hook)"),
    "skyslime": (1, "none", "sky slime island"), "skyslime_vine": (1, "none", "sky island bowstring"),
    "skyslimeskin": (1, "none", "sky island skin"), "slimesteel": (1, "Hot", "iron, sky slime and seared stone"),
    "rose_gold": (2, "Fire", "bindings; luck"), "electrum": (2, "Fire", "conductive parts"), "lead": (2, "Fire", "heavy, knockback"),
    "silver": (2, "Fire", "banes undead"),
    "bronze": (3, "Fire", "tough heads and armor"), "amethyst_bronze": (3, "Fire", "crystal-edged heads"),
    "steel": (4, "Blazing", "the backbone tool metal"), "obsidian": (4, "none", "plates"),
    "ichor": (4, "none", "blood slime island"), "ichorskin": (4, "none", "blood island skin"), "blood": (4, "none", "blood island slime"),
    "cobalt": (5, "Blazing", "light, fast heads"), "manyullyn": (5, "Blazing", "heavy hitters"), "hepatizon": (5, "Blazing", "defensive"),
    "queens_slime": (5, "Blazing", "cobalt, gold, magma cream"), "cinderslime": (5, "Blazing", "gold, ichor, scorched stone"),
    "ironwood": (5, "Hot", "Twilight Forest metal (whats-in-the-pack: Twilight metals become Tinkers materials)"),
    "steeleaf": (5, "Hot", "Twilight Forest metal"), "knightmetal": (5, "Blazing", "Twilight Forest metal"), "fiery": (5, "Blazing", "Twilight Forest metal"),
    "platinum": (8, "Blazing", "soft; catalysts"),
    "enderslime": (8, "none", "ender slime island"), "enderslime_vine": (8, "none", "ender island bowstring"), "enderslimeskin": (8, "none", "ender island skin"),
}
CUT_MATS = {  # material -> replacement
    "aluminum": "tconstruct:copper (aluminum is Act 9 loot only)", "amethyst": "tconstruct:amethyst_bronze", "ancient": "tconstruct:netherite modifier",
    "ancient_hide": "tconstruct:leather", "bamboo": "tconstruct:wood", "blaze": "tconstruct:fiery modifier", "blazewood": "tconstruct:slimewood",
    "blazing_bone": "tconstruct:bone", "bloodbone": "tconstruct:bone", "cactus": "tconstruct:wood", "chain": "tconstruct:maille (cast from metals)",
    "cheese": "tconstruct:wood", "chorus": "tconstruct:wood", "clay": "tconstruct:rock", "constantan": "tconstruct:copper",
    "darkthread": "tconstruct:string", "dragon_scale": "tconstruct:dragonborn modifier", "end_rod": "tconstruct:wood",
    "ender_pearl": "tconstruct:enderslime", "glass": "tconstruct:rock", "glowstone": "tconstruct:glowing modifier", "gold": "tconstruct:rose_gold",
    "gunpowder": "tconstruct:string", "honey": "tconstruct:slimeball", "horn": "tconstruct:bone", "ice": "tconstruct:rock", "invar": "tconstruct:steel",
    "jadeite": "tconstruct:rock", "jeweled_hide": "tconstruct:leather", "knightly": "tconstruct:knightmetal", "knightslime": "tconstruct:queens_slime",
    "kobold": "tconstruct:leather", "leaves": "tconstruct:feather", "magma": "tconstruct:slimeball", "magnetite": "tconstruct:iron",
    "nahuatl": "tconstruct:obsidian", "nautilus": "tconstruct:bone", "necronium": "tconstruct:bone", "necrotic_bone": "tconstruct:bone",
    "nicrosil": "tconstruct:steel", "osmium": "tconstruct:steel", "paper": "tconstruct:feather", "pewter": "tconstruct:lead",
    "phantom": "tconstruct:leather", "plated_slimewood": "tconstruct:slimewood", "prismarine": "tconstruct:rock", "quartz": "tconstruct:rock",
    "redstone": "tconstruct:string", "rotten_flesh": "tconstruct:leather", "scorched_stone": "tconstruct:rock", "seared_stone": "tconstruct:rock",
    "shulker": "tconstruct:enderslime", "treated_wood": "tconstruct:wood", "tungsten": "tconstruct:steel", "turtle": "tconstruct:bone",
    "twisting_vine": "tconstruct:string", "venom": "tconstruct:string", "venombone": "tconstruct:bone", "vine": "tconstruct:string",
    "weeping_vine": "tconstruct:string", "whitestone": "tconstruct:rock", "wool": "tconstruct:string",
}
TC_DEFS = sorted(set(re.sub(r"\.json$", "", x.split("materials/definition/")[1]) for x in TC["other_data"] if "materials/definition/" in x))
missing = set(TC_DEFS) - set(KEEP_MATS) - set(CUT_MATS)
assert not missing, missing

# recipe-name prefix -> material, for names that differ from the material id
ALIAS = {"chorus_popped": "chorus", "clay_ball": "clay", "clay_block": "clay", "endstone": "whitestone", "glass_pane": "glass",
         "obsidian_pane": "obsidian", "phantom_membrane": "phantom", "nautilus_shell": "nautilus", "turtle_scute": "turtle",
         "rabbit_hide": "leather", "venom_eye": "venom", "venom_fermented": "venom", "honey_block": "honey", "cheese_block": "cheese",
         "cheese_ingot": "cheese", "slimewood_composite": "slimewood", "copper_oxidized": "copper", "iron_oxidized": "iron",
         "whitestone_from_aluminum": "whitestone", "whitestone_from_cadmium": "whitestone", "whitestone_from_chromium": "whitestone",
         "whitestone_from_nickel": "whitestone", "whitestone_from_tin": "whitestone", "whitestone_from_zinc": "whitestone",
         "ancient_hide_cleaning": "ancient_hide", "jeweled_hide_cleaning": "jeweled_hide", "blazing_bone": "blazing_bone"}
mat_recipes_cut = []
for rid in sorted(ALLREC):
    if not rid.startswith("tconstruct:tools/materials/"):
        continue
    rest = rid.split("tools/materials/")[1].split("/")
    if rest[0] in ("casting", "melting", "composite"):
        name = rest[1]
    elif rest[0] == "wood" and len(rest) > 1 and rest[1] == "bamboo":
        name = "bamboo"
    else:
        name = rest[0]
    mat = ALIAS.get(name, name)
    if mat in CUT_MATS:
        remove(rid)
        mat_recipes_cut.append(rid)
    elif mat not in KEEP_MATS and mat not in ("wood",):
        # material recipes for metals with no material definition (compat): leave
        pass

# Cut materials' own storage items and alloys
alloy_cut = ["molten_pig_iron", "molten_netherite_cheap", "molten_knightslime", "molten_bendalloy", "molten_constantan", "molten_duralumin",
             "molten_enderium", "molten_invar", "molten_lumium", "molten_nicrosil_chromium", "molten_nicrosil_chromium_nickel",
             "molten_nicrosil_nickel", "molten_nicrosil_tin", "molten_pewter_lead", "molten_pewter_lead_tin", "molten_pewter_tin",
             "molten_refined_obsidian", "molten_signalum"]
for a in alloy_cut:
    remove("tconstruct:smeltery/alloys/" + a)
# brass at the Materials tab ratio, Cu2Zn (2:1)
b = json.loads(json.dumps(ALLREC["tconstruct:smeltery/alloys/molten_brass"]))
b["inputs"] = [{"amount": 180, "tag": "c:molten_copper"}, {"amount": 90, "tag": "c:molten_zinc"}]
b["result"] = {"amount": 270, "tag": "c:molten_brass"}
replace("tconstruct:smeltery/alloys/molten_brass", b)

# pig iron becomes cast iron
PIG = [("tconstruct:molten_pig_iron", "c:molten_cast_iron"), ("c:ingots/pig_iron", "c:ingots/cast_iron"),
       ("c:nuggets/pig_iron", "c:nuggets/cast_iron"), ("c:storage_blocks/pig_iron", "c:storage_blocks/cast_iron")]
for rid in sorted(ALLREC):
    if rid.startswith("tconstruct:") and "pig_iron" in rid:
        if rid.startswith("tconstruct:common/materials/pig_iron"):
            remove(rid)
        elif rid.startswith(("tconstruct:tools/materials/", "tconstruct:smeltery/casting/metal/pig_iron", "tconstruct:smeltery/melting/metal/pig_iron")):
            o = sub(ALLREC[rid], PIG)
            # material melting result: fluid id -> tag
            if isinstance(o.get("result"), dict) and o["result"].get("fluid") == "c:molten_cast_iron":
                o["result"] = {"amount": o["result"]["amount"], "tag": "c:molten_cast_iron"}
            replace(rid, o)
add("tconstruct:smeltery/casting/metal/cast_iron/from_coal", {
    "type": "tconstruct:casting_table",
    "cast": {"tag": "minecraft:coals"}, "cast_consumed": True, "cooling_time": 60,
    "fluid": {"amount": 90, "tag": "c:molten_iron"},
    "result": {"tag": "c:ingots/cast_iron"}})

# other Tinkers recipe cuts
TC_CUT = ["tconstruct:smeltery/casting/diamond/smithing_template",  # duplicates smithing templates
          "tconstruct:common/encyclopedia", "tconstruct:common/materials_and_you", "tconstruct:common/puny_smelting",
          "tconstruct:common/mighty_smelting", "tconstruct:common/fantastic_foundry", "tconstruct:common/tinkers_gadgetry",
          "tconstruct:tools/modifiers/upgrade/experienced",
          "tconstruct:tools/building/vein_hammer",
          "tconstruct:smeltery/casting/obsidian/nahuatl", "tconstruct:smeltery/casting/obsidian/nahuatl_fence",
          "tconstruct:smeltery/casting/obsidian/nahuatl_slab", "tconstruct:smeltery/casting/obsidian/nahuatl_stairs",
          "tconstruct:tools/modifiers/slotless/embellishment/wood/nahuatl", "tconstruct:tools/modifiers/slotless/embellishment/wood/treated",
          "tconstruct:tools/modifiers/slotless/embellishment/wood/cactus", "tconstruct:tools/modifiers/slotless/embellishment/wood/bamboo",
          "tconstruct:tools/modifiers/slotless/embellishment/wood/blazewood"]
for rid in sorted(ALLREC):
    if rid.startswith(("tconstruct:common/materials/knightslime", "tconstruct:common/materials/soulsteel", "tconstruct:common/cheese",
                       "tconstruct:smeltery/casting/cheese", "tconstruct:smeltery/casting/metal/knightslime",
                       "tconstruct:smeltery/casting/metal/soulsteel", "tconstruct:compat/necronium_bone", "tconstruct:compat/treated_wood",
                       "tconstruct:compat/refined_glowstone_ingot", "tconstruct:compat/refined_obsidian_ingot")):
        TC_CUT.append(rid)
for rid in sorted(set(TC_CUT)):
    remove(rid)
er = json.loads(json.dumps(ALLREC["tconstruct:tools/modifiers/emerald_reinforcement"]))
er["fluid"] = {"amount": 25, "fluid": "tconstruct:molten_emerald"}  # emerald's Tinkers role (2026-11-29)
replace("tconstruct:tools/modifiers/emerald_reinforcement", er)

# Tinkers' own cobalt ore is switched off (the Nether rework places cobalt; materials.md)
wjson("tconstruct/neoforge/biome_modifier/cobalt_ore.json", {"type": "neoforge:none"}, "worldgen")

# Better Combat weapon attributes for Tinkers weapons
BC = {"sword": "sword", "dagger": "dagger", "cleaver": "claymore", "broad_axe": "double_axe", "hand_axe": "axe",
      "mattock": "axe", "minotaur_axe": "double_axe", "sledge_hammer": "hammer", "kama": "sickle", "scythe": "scythe",
      "javelin": "spear", "war_pick": "mace", "battlesign": "mace", "swasher": "sword", "throwing_axe": "axe",
      "melting_pan": "mace", "sky_staff": "wand", "earth_staff": "wand", "ichor_staff": "wand", "ender_staff": "wand"}


def _swing(hitbox, angle, dmg, anim, sound, **extra):
    """One Better Combat attack, the preset's own figures with only the animation chosen (#1456: look, not verb)."""
    return {"hitbox": hitbox, "damage_multiplier": dmg, "angle": angle, "upswing": 0.5, "animation": anim,
            "swing_sound": {"id": sound}, **extra}


# Celestisynth's animations as the swings of some Tinkers weapons (#1456; docs/progression/families/celestial.md).
# Each list is the parent preset's attacks with the same hitbox, angle and damage; only the animation changes, and
# a finisher added as a last hit repeats the preset's hit. Drop a row whose swing reads badly at Better Combat's speed.
CS = "celestisynth:"
FINISHERS = {
    "sledge_hammer": [_swing("FORWARD_BOX", 0, 1, "bettercombat:two_handed_slam", "bettercombat:hammer_slam"),
                      _swing("FORWARD_BOX", 0, 1, "bettercombat:two_handed_slam", "bettercombat:hammer_slam"),
                      _swing("FORWARD_BOX", 0, 1, CS + "cs_poltergeist_smash", "bettercombat:hammer_slam")],
    "broad_axe": [_swing("HORIZONTAL_PLANE", 180, 1, "bettercombat:two_handed_slash_horizontal_right", "bettercombat:double_axe_swing"),
                  _swing("HORIZONTAL_PLANE", 360, 1, CS + "cs_solaris_spin", "bettercombat:double_axe_swing")],
    "scythe": [_swing("HORIZONTAL_PLANE", 150, 1, "bettercombat:two_handed_slash_horizontal_right", "bettercombat:scythe_slash"),
               _swing("HORIZONTAL_PLANE", 150, 1, "bettercombat:two_handed_slash_horizontal_left", "bettercombat:scythe_slash"),
               _swing("HORIZONTAL_PLANE", 150, 1, CS + "cs_frostbound_triple_slash", "bettercombat:scythe_slash")],
    "dagger": [_swing("HORIZONTAL_PLANE", 150, 0.9, CS + "cs_aquaflora_pierce_right", "bettercombat:dagger_slash"),
               _swing("HORIZONTAL_PLANE", 150, 0.9, CS + "cs_aquaflora_pierce_left", "bettercombat:dagger_slash"),
               _swing("FORWARD_BOX", 150, 1.4, "bettercombat:dual_handed_stab", "bettercombat:dagger_slash",
                      conditions=["DUAL_WIELDING_SAME_CATEGORY", "MAIN_HAND_ONLY"])],
    "sword": [_swing("HORIZONTAL_PLANE", 120, 1, CS + "cs_breezebreaker_normal_single", "bettercombat:sword_slash"),
              _swing("HORIZONTAL_PLANE", 120, 1, CS + "cs_breezebreaker_normal_double", "bettercombat:sword_slash"),
              {**_swing("FORWARD_BOX", 0, 1, "bettercombat:one_handed_stab", "bettercombat:sword_slash"),
               "swing_sound": {"id": "bettercombat:sword_slash", "pitch": 1.2}}],
}


def weapon_attributes(item, preset):
    body = {"parent": f"bettercombat:{preset}"}
    if item in FINISHERS:
        body["attributes"] = {"attacks": FINISHERS[item]}
    return body


for item, preset in BC.items():
    wjson(f"tconstruct/weapon_attributes/{item}.json", weapon_attributes(item, preset), "weapon_attributes")

# ---------------------------------------------------------------- vanilla gear recipes
VAN_CUT = []
for m in ("wooden", "stone", "iron", "golden", "diamond"):
    for t in ("sword", "pickaxe", "axe", "shovel", "hoe"):
        VAN_CUT.append(f"minecraft:{m}_{t}")
for m in ("leather", "iron", "golden", "diamond"):
    for t in ("helmet", "chestplate", "leggings", "boots"):
        VAN_CUT.append(f"minecraft:{m}_{t}")
for t in ("sword", "pickaxe", "axe", "shovel", "hoe", "helmet", "chestplate", "leggings", "boots"):
    VAN_CUT.append(f"minecraft:netherite_{t}_smithing")
VAN_CUT += ["minecraft:turtle_helmet", "minecraft:bow", "minecraft:crossbow", "minecraft:shield", "minecraft:shield_decoration",
            "minecraft:mace", "minecraft:fishing_rod", "minecraft:shears", "minecraft:flint_and_steel", "minecraft:arrow",
            "minecraft:spectral_arrow", "minecraft:tipped_arrow"]
for rid in VAN_CUT:
    remove(rid)

# ---------------------------------------------------------------- Create Stuff 'N Additions
SA_KEEP = {"create_sa:brain_tube_coral_revive", "create_sa:dead_bubble_coral_revive", "create_sa:dead_fire_coral_revive",
           "create_sa:dead_horn_coral_revive", "create_sa:dead_tube_coral_revive", "create_sa:sponge_filling", "create_sa:sponge_pressing",
           "create_sa:obsidian_haunting", "create_sa:book_and_quill_haunting"}
for rid in sorted(SA["recipes"]):
    if rid not in SA_KEEP:
        remove(rid)

# ---------------------------------------------------------------- Create Goggles
CG_KEEP = {"creategoggles:goggle_armor_trimming_c", "creategoggles:smithing_template_single"}
for rid in sorted(CG["recipes"]):
    if rid not in CG_KEEP:
        remove(rid)
t = json.loads(json.dumps(ALLREC["creategoggles:smithing_template_single"]))
t["key"] = {"C": {"tag": "c:cobblestones"}, "D": {"tag": "c:plates/brass"}, "G": {"item": "create:goggles"}}
replace("creategoggles:smithing_template_single", t)

# ---------------------------------------------------------------- Apotheosis
for rid in sorted(AP["recipes"]):
    p = rid.split(":", 1)[1]
    if (p.startswith(("smithing/upgrade_", "salvaging/other/", "spawner_modifiers/", "fallback/")) or "spawner" in p
            or p in ("potion_charm", "infusion/potion_charm", "book")
            or rid.startswith("apothic_spawners:")):
        remove(rid)
# vanilla and Twilight gear as affix loot: off until the Exile Tinkers bridge rolls Tinkers builds (#6)
for x in AP["other_data"]:
    if x.startswith("affix_loot_entries/"):
        ns, p = x.split("/", 1)[1].split(":", 1)
        wjson(f"{ns}/affix_loot_entries/{p}.json", FALSE, "other")
    if x.startswith("wanderer_trades/"):
        ns, p = x.split("/", 1)[1].split(":", 1)
        wjson(f"{ns}/wanderer_trades/{p}.json", FALSE, "other")

def table(pools):
    return {"type": "minecraft:chest", "pools": pools}

def it(i, w, lo=1, hi=1, q=0):
    e = {"type": "minecraft:item", "name": i, "weight": w}
    if q:
        e["quality"] = q
    if hi > 1 or lo > 1:
        e["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]
    return e

def book(w):
    return {"type": "minecraft:item", "name": "minecraft:book", "weight": w,
            "functions": [{"function": "minecraft:enchant_randomly", "options": "#minecraft:on_random_loot"}]}

def tag(t, w, lo=1, hi=1):
    e = {"type": "minecraft:tag", "name": t, "expand": True, "weight": w}
    if hi > 1:
        e["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]
    return e

COIN_C, COIN_S = "exile_commons:garnet_bead", "exile_commons:topaz_bead"
# Boss dungeons (Act 1 to 2 band): no gear, no diamonds or emeralds, coins instead
wjson("apotheosis/loot_table/chests/chest_valuable.json", table([
    {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
        it("minecraft:iron_ingot", 40, 2, 5), it("minecraft:gold_ingot", 20, 1, 4), it(COIN_S, 20, 1, 3), it(COIN_C, 40, 3, 9),
        it("minecraft:name_tag", 10), it("minecraft:lead", 10), it("minecraft:saddle", 10), it("minecraft:slime_ball", 15, 2, 6),
        it("minecraft:golden_apple", 5), book(20), it("apotheosis:gem_dust", 15, 1, 4), it("apotheosis:mysterious_scrap_metal", 15, 1, 3),
        it("apotheosis:timeworn_fabric", 5, 1, 2)]}]), "loot")
# Rogue spawners (Act 0 to 1 band)
for name in ("spawner_brutal", "spawner_swarm"):
    wjson(f"apotheosis/loot_table/chests/{name}.json", table([
        {"rolls": {"type": "minecraft:uniform", "min": 2, "max": 5}, "entries": [
            it("minecraft:iron_ingot", 30, 1, 4), it("minecraft:gold_ingot", 10, 1, 2), it(COIN_C, 40, 2, 8), it("minecraft:bone", 20, 2, 6),
            it("minecraft:string", 20, 2, 6), it("minecraft:name_tag", 5), it("minecraft:lead", 5), it("minecraft:saddle", 5),
            it("minecraft:slime_ball", 10, 2, 5), it("minecraft:tnt", 5), it("minecraft:skeleton_skull", 2), it("minecraft:zombie_head", 2),
            it("minecraft:creeper_head", 2), book(10), it("apotheosis:mysterious_scrap_metal", 10, 1, 2)]}]), "loot")
# Tome towers (Act 2 to 3 band): books stay (the bridge turns them into modifiers), no diamonds or emeralds
wjson("apotheosis/loot_table/chests/tome_tower.json", table([
    {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 7}, "entries": [
        book(40), it("minecraft:book", 20, 1, 3), it("minecraft:iron_ingot", 20, 2, 5), it("minecraft:gold_ingot", 20, 2, 5),
        it(COIN_S, 20, 1, 3), it("minecraft:name_tag", 10), it("minecraft:lead", 10), it("minecraft:saddle", 10),
        it("minecraft:slime_ball", 10, 3, 6), it("apotheosis:gem_dust", 15, 2, 5), it("apotheosis:timeworn_fabric", 10, 1, 2)]}]), "loot")
# Apothic Spawners: the spawner module is cut, so the unstable spawner gives nothing
wjson("apothic_spawners/loot_table/gameplay/unstable_spawner.json", {"type": "minecraft:gift", "pools": []}, "loot")

# ---------------------------------------------------------------- Apothic Enchanting
for rid in ("apothic_enchanting:inert_trident", "apothic_enchanting:infusion/trident", "apothic_enchanting:infusion/xp_bottle",
            "apothic_enchanting:infusion/xp_bottle_2", "apothic_enchanting:infusion/xp_bottle_3", "apothic_enchanting:infusion/budding_amethyst",
            "apothic_enchanting:infusion/echo_shard"):
    remove(rid)
t = json.loads(json.dumps(ALLREC["apothic_enchanting:apothic_enchanting_table"]))
t["key"] = {"D": {"tag": "c:gems/amethyst"}, "O": {"tag": "c:ingots/bronze"}, "T": {"item": "minecraft:book"}}
replace("apothic_enchanting:apothic_enchanting_table", t)
for rid in ("apothic_enchanting:sightshelf_t2", "apothic_enchanting:treasure_shelf"):
    t = json.loads(json.dumps(ALLREC[rid]))
    for k, v in t["key"].items():
        if v in ({"item": "minecraft:emerald_block"}, {"tag": "c:storage_blocks/emerald"}):
            t["key"][k] = {"tag": "c:storage_blocks/silver"}
    replace(rid, t)

# ---------------------------------------------------------------- First Aid
remove("firstaid:bandage")
remove("firstaid:plaster")
for fa in ("painkillers", "morphine", "morphine_injector", "adrenaline_injector"):
    remove("firstaid:" + fa)   # Core's painkilling draught and stimulant flask treat pain (#1796)
t = json.loads(json.dumps(ALLREC["firstaid:defibrillator"]))
t["key"] = {"C": {"tag": "c:ingots/electrum"}, "D": {"tag": "c:storage_blocks/redstone"}, "I": {"tag": "c:ingots/bronze"}, "R": {"tag": "c:dusts/redstone"}}
replace("firstaid:defibrillator", t)

# ---------------------------------------------------------------- ParCool
remove("parcool:parcool_guide")
wjson("parcool/loot_table/grant_parcool_guide.json", {"type": "minecraft:gift", "pools": []}, "loot")

# ---------------------------------------------------------------- FTB Ultimine: never on logs (Logging owns trees), never on Foundry stone (#65)
wjson("ftbultimine/tags/block/excluded_blocks.json", {"replace": False, "values": [
    "#minecraft:logs", {"id": "#exile_frontier:foundry_stone", "required": False}]}, "tag")

print(json.dumps(written))
print("tinkers material recipes cut:", len(mat_recipes_cut))
