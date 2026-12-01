#!/usr/bin/env python3
"""Generate the magic family's data pack files (recipes, tags, loot, worldgen) from the content index.
Run: python3 -I magic_gen.py   (writes into the repository)."""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/irons_spellbooks is kept by hand now. A run on 30 Nov changed 253 files (3378+/48269- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/irons_spellbooks"), "generators/magic/magic_gen.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import json, os, copy, re

REPO = _REPO
IDX = _IDX
DP = os.path.join(REPO, "datapacks/exile-progression/data")
ISS = json.load(open(os.path.join(IDX, "irons_spellbooks-1.21.1-3.16.4.json")))
CEI = json.load(open(os.path.join(IDX, "create-enchantment-industry-2.4.2.json")))
LIB = json.load(open(os.path.join(IDX, "irons_lib-1.21.1-2.4.0.json")))
written = []
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}


def w(path, obj):
    p = os.path.join(DP, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    written.append(path)


def off(ns, rid, index):
    assert f"{ns}:{rid}" in index["recipes"], rid
    w(f"{ns}/recipe/{rid}.json", OFF)


def T(t):
    return {"tag": t}


def I(i):
    return {"item": i}


# ---------------------------------------------------------------- Iron's Spells recipes
ISS_OFF = []
for k in ISS["recipes"]:
    p = k.split(":", 1)[1]
    if re.match(r"(archevoker|cryomancer|cultist|electromancer|plagued|priest|pyromancer|shadowwalker)_(boots|chestplate|helmet|leggings)_(crafting|smithing)$", p):
        ISS_OFF.append(p)
    if re.match(r"(wizard_|wandering_magician_|pumpkin_|netherite_mage_)", p):
        ISS_OFF.append(p)
    if re.match(r"[a-z]+_upgrade_orb$", p) or re.match(r"[a-z]+_rune$", p):
        ISS_OFF.append(p)
ISS_OFF += [
    "infernal_sorcerer_chestplate", "paladin_chestplate", "speed_boots",
    "amethyst_rapier", "boreal_blade", "spellbreaker", "twilight_gale", "graybeard_staff", "artificer_cane", "ice_staff",
    "pyrium_staff", "decrepit_scythe_repair", "legionnaire_flamberge_repair", "weapon_parts", "frosted_helve",
    "copper_spell_book", "gold_spell_book", "cursed_doll_spell_book", "dragonskin_spell_book", "druidic_spell_book",
    "ice_spell_book", "lesser_spell_slot_upgrade",
    "upgrade_orb", "uninscribe_rune", "shriving_stone", "arcane_anvil",
    "affinity_ring", "cast_time_ring", "cooldown_ring", "mana_ring", "emerald_stoneplate_ring",
    "conjurers_talisman", "greater_conjurers_talisman", "heavy_chain_necklace",
    "mithril_ingot_from_scrap", "mithril_scrap_from_ingot", "mithril_scrap_from_ore", "mithril_weave",
    "arcane_ingot", "ancient_debris_from_pyrium", "wisewood_bookshelf", "chiseled_wisewood_bookshelf",
    "patchouli_book", "energized_core", "poisonous_potato",
    "alchemist_cauldron/brew_uncommon_ink", "alchemist_cauldron/brew_rare_ink", "alchemist_cauldron/brew_epic_ink",
    "alchemist_cauldron/brew_legendary_ink", "alchemist_cauldron/soak_bloody_vellum",
    "alchemist_cauldron/brew_timeless_slurry",
    # wave 2 holes: recipes that make or need a cut item
    "alchemist_cauldron/empty_timeless_slurry", "alchemist_cauldron/fill_timeless_slurry",
    "create_compat/create_empty_timeless_slurry", "create_compat/create_fill_timeless_slurry",
    "alchemist_cauldron/brew_invisibility_elixir", "hogskin_to_leather",
    # wave 3 consolidation: merged into the survivor, or dead once ice venom is cut
    "book_stack", "pedestal", "firefly_jar",
    "alchemist_cauldron/brew_ice_venom", "alchemist_cauldron/empty_ice_venom_vial", "alchemist_cauldron/fill_ice_venom_vial",
    "create_compat/create_empty_ice_venom_vial", "create_compat/create_fill_ice_venom_vial",
]
for p in sorted(set(ISS_OFF)):
    off("irons_spellbooks", p, ISS)

# rewrites: same path, same type, pack materials
def shaped(pattern, key, result, count=1):
    return {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern, "key": key,
            "result": {"id": result, "count": count}}

REW = {
    # Field tome stand-in (Act 2, Tailoring): silver clasps, leather, paper, arcane cloth
    "iron_spell_book": shaped(["CLL", "TPP", "CLL"], {"C": T("c:ingots/silver"), "L": T("c:leathers"), "P": I("minecraft:paper"), "T": I("irons_spellbooks:magic_cloth")}, "irons_spellbooks:iron_spell_book"),
    # Grimoire stand-in (Act 5): rebinds the Field tome with cobalt
    "diamond_spell_book": shaped(["DHH", "TET", "DHH"], {"D": T("c:ingots/cobalt"), "H": T("c:leathers"), "T": I("irons_spellbooks:magic_cloth"), "E": I("irons_spellbooks:iron_spell_book")}, "irons_spellbooks:diamond_spell_book"),
    # Codex stand-in (Act 8): rebinds the Grimoire with platinum
    "netherite_spell_book": shaped(["TNT", "BRB", "TLT"], {"T": I("irons_spellbooks:magic_cloth"), "N": T("c:ingots/platinum"), "B": I("irons_spellbooks:blood_vial"), "R": I("irons_spellbooks:diamond_spell_book"), "L": I("irons_spellbooks:lightning_bottle")}, "irons_spellbooks:netherite_spell_book"),
    # Act 1 Arcana stations: brass and glass, no crying obsidian or diamonds
    "inscription_table": shaped([" GB", "TTT", "L L"], {"G": T("c:ingots/brass"), "B": I("minecraft:book"), "T": T("minecraft:wooden_slabs"), "L": T("minecraft:wooden_fences")}, "irons_spellbooks:inscription_table"),
    "scroll_forge": shaped(["DDD", " G ", "OOO"], {"D": T("c:plates/brass"), "G": T("c:glass_blocks"), "O": I("minecraft:polished_deepslate")}, "irons_spellbooks:scroll_forge"),
    # verb accessories: mithril scrap becomes silver (Act 2)
    "fireward_ring": shaped([" M ", "MXM", " M "], {"M": I("minecraft:blaze_powder"), "X": T("c:ingots/silver")}, "irons_spellbooks:fireward_ring"),
    "frostward_ring": shaped(["M ", " X"], {"M": I("irons_spellbooks:permafrost_shard"), "X": T("c:ingots/silver")}, "irons_spellbooks:frostward_ring"),
    "poisonward_ring": shaped(["M ", " X"], {"M": T("irons_spellbooks:nature_focus"), "X": T("c:ingots/silver")}, "irons_spellbooks:poisonward_ring"),
    "visibility_ring": shaped(["M ", " X"], {"M": I("minecraft:spyglass"), "X": T("c:ingots/silver")}, "irons_spellbooks:visibility_ring"),
    "expulsion_ring": shaped(["M ", " X"], {"M": I("minecraft:wind_charge"), "X": T("c:ingots/silver")}, "irons_spellbooks:expulsion_ring"),
    # the Spellguard charm (Act 5, #550): a silver ward on chains, sealed with epic ink
    "concentration_amulet": shaped([" C ", "CXC", " E "], {"C": T("c:chains"), "X": T("c:ingots/silver"), "E": I("irons_spellbooks:epic_ink")}, "irons_spellbooks:concentration_amulet"),
    # arcane ingot merges into electrum; mithril into platinum (portal frames are an Act 8 ender verb)
    "chronicle": {"type": "minecraft:crafting_shapeless", "ingredients": [I("minecraft:book"), T("c:ingots/gold"), T("c:ingots/electrum")], "result": {"id": "irons_spellbooks:chronicle", "count": 1}},
    "portal_frame": shaped(["MEM", "I I", "I I"], {"E": T("c:ender_pearls"), "I": T("c:ingots/electrum"), "M": T("c:ingots/platinum")}, "irons_spellbooks:portal_frame", 2),
}
# wave 3: cinder essence merges into blaze powder (the same blaze-drop fire reagent at Act 4)
for p in ("citadel_map", "cinderous_soulcaller", "alchemist_cauldron"):
    REW[p] = json.loads(json.dumps(ISS["recipes"]["irons_spellbooks:" + p]).replace('"irons_spellbooks:cinder_essence"', '"minecraft:blaze_powder"'))
for p, r in REW.items():
    assert "irons_spellbooks:" + p in ISS["recipes"], p
    w(f"irons_spellbooks/recipe/{p}.json", r)

# ink: charged in a Create mixer (magic rooted in tech); the cauldron brews are removed above
def mix(ings, out, amount, heat=None):
    r = {"type": "create:mixing", "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "create"}],
         "ingredients": ings, "results": [{"id": out, "amount": amount}]}
    if heat:
        r["heat_requirement"] = heat
    return r

def fl(fid, amt):
    return {"type": "neoforge:single", "fluid": fid, "amount": amt}

INKS = {
    "common_ink": mix([T("c:dyes/black"), T("c:dusts/redstone"), fl("minecraft:water", 250)], "irons_spellbooks:common_ink", 250),
    "uncommon_ink": mix([T("c:ingots/silver"), fl("irons_spellbooks:common_ink", 1000)], "irons_spellbooks:uncommon_ink", 250, "heated"),
    "rare_ink": mix([T("c:gems/lapis"), fl("irons_spellbooks:uncommon_ink", 1000)], "irons_spellbooks:rare_ink", 250, "heated"),
    "epic_ink": mix([T("c:ingots/cobalt"), fl("irons_spellbooks:rare_ink", 1000)], "irons_spellbooks:epic_ink", 250, "superheated"),
    "legendary_ink": mix([T("c:gems/certus_quartz"), fl("irons_spellbooks:epic_ink", 1000)], "irons_spellbooks:legendary_ink", 250, "superheated"),
}
for p, r in INKS.items():
    w(f"irons_spellbooks/recipe/mixing/{p}.json", r)

# ---------------------------------------------------------------- Iron's Spells tags
def tag(path, values, replace=True):
    w(f"irons_spellbooks/tags/item/{path}.json", {"replace": replace, "values": values})

# school reagents by act (the scroll forge reads the focus to pick the school)
tag("evocation_focus", [{"id": "exile_frontier:bell_shard", "required": False}, {"id": "#c:plates/brass", "required": False}])
tag("lightning_focus", ["irons_spellbooks:lightning_bottle", {"id": "#c:dusts/redstone", "required": False}])
tag("nature_focus", ["minecraft:spore_blossom", "minecraft:flowering_azalea"])
tag("ender_focus", ["minecraft:popped_chorus_fruit", "minecraft:shulker_shell"])
tag("patchouli_drop", [])

# ---------------------------------------------------------------- worldgen: Iron's own ore and natural necromancers off
w("irons_spellbooks/neoforge/biome_modifier/add_mithril_ore.json", {"type": "neoforge:none"})
w("irons_spellbooks/neoforge/biome_modifier/necromancer_spawns.json", {"type": "neoforge:none"})

# ---------------------------------------------------------------- Iron's Spells loot
OPEN = {"evocation": 1, "lightning": 1, "ice": 2, "nature": 2, "holy": 2, "fire": 4, "blood": 5, "eldritch": 6, "ender": 8}
INK_ACT = {"common_ink": 1, "uncommon_ink": 2, "rare_ink": 3, "epic_ink": 5, "legendary_ink": 7}
INK_TABLE_ACT = {"poor_ink": 1, "decent_ink": 3, "good_ink": 5, "reward_ink": 5, "great_ink": 7}

def qcap(act):
    return 0.3 if act <= 1 else 0.55 if act == 2 else 0.75 if act <= 4 else 0.9 if act <= 6 else 1.0

def coin(act):
    return "exile_commons:" + ("garnet_bead" if act <= 1 else "topaz_bead" if act <= 4 else "sapphire_bead" if act <= 7 else "diamond_bead")

CUT = set()
for p in ISS["items"]:
    pp = p.split(":", 1)[1]
    if re.search(r"_(boots|chestplate|helmet|leggings)$", pp) or pp in ("wizard_hat", "gold_crown", "tarnished_helmet"):
        CUT.add(p)
CUT |= {"irons_spellbooks:" + x for x in """affinity_ring cast_time_ring cooldown_ring mana_ring emerald_stoneplate_ring
conjurers_talisman greater_conjurers_talisman heavy_chain_necklace silver_ring upgrade_orb weapon_parts blank_rune
mithril_scrap mithril_ingot raw_mithril mithril_weave arcane_ingot arcane_salvage dragonskin hogskin bloody_vellum divine_soulshard
rotten_spell_book necronomicon_spell_book blaze_spell_book evoker_spell_book dragonskin_spell_book druidic_spell_book
cursed_doll_spell_book ice_spell_book villager_spell_book wimpy_spell_book copper_spell_book gold_spell_book legendary_spell_book
autoloader_crossbow keeper_flamberge legionnaire_flamberge decrepit_scythe hellrazor blood_staff graybeard_staff artificer_cane
ice_staff lightning_rod pyrium_staff staff_of_the_nines hither_thither_wand magehunter spellbreaker amethyst_rapier claymore
misery truthseeker boreal_blade twilight_gale firebrand fiery_dagger dreadsword obsidian_katana stone_scythe
evocation_rune fire_rune ice_rune lightning_rune holy_rune ender_rune blood_rune nature_rune arcane_rune protection_rune cooldown_rune
shriving_stone timeless_slurry lesser_spell_slot_upgrade icy_fang ice_venom_vial""".split()}
MERGE = {"irons_spellbooks:cinder_essence": "minecraft:blaze_powder", "irons_spellbooks:pedestal": "supplementaries:pedestal",
         "irons_spellbooks:firefly_jar": "twilightforest:firefly_jar", "irons_spellbooks:book_stack": "minecraft:book"}
for s in ["blood", "cooldown", "ender", "evocation", "fire", "holy", "ice", "lightning", "mana", "nature", "protection"]:
    CUT.add(f"irons_spellbooks:{s}_upgrade_orb")
VANILLA_GEAR = re.compile(r"minecraft:(.*_(sword|axe|pickaxe|shovel|hoe|helmet|chestplate|leggings|boots)|bow|crossbow|trident|shield|mace|experience_bottle)$")
LEATHER_ARMOR = set()

TABLE_ACT = {}
for t in ISS["loot_tables"]:
    p = t.split(":", 1)[1]
    a = None
    if p.startswith("chests/catacombs") or p.startswith("spawners/catacombs") or p.startswith("chests/citadel"):
        a = 5
    elif p.startswith(("chests/battleground", "spawners/ancient_battleground", "chests/pyromancer_tower")):
        a = 4
    elif p.startswith(("chests/evoker_fort", "chests/ice_spider_den", "chests/impaled_icebreaker", "chests/mangrove_hut", "chests/mountain_tower")):
        a = 2
    elif p.startswith("chests/trial_chambers"):
        a = 5 if "ominous" in p else 3
    elif p in ("chests/priest_house",):
        a = 1
    elif p in ("chests/bookshelf_loot", "chests/magic_bookshelf_loot", "chests/component_storage", "chests/filler_storage_loot",
               "chests/generic_magic_treasure", "chests/sewer_loot", "chests/wheat"):
        a = 2
    elif p == "chests/additional_generic_loot":
        a = 1
    elif p == "chests/additional_good_loot":
        a = 3
    elif p == "chests/additional_treasure_loot":
        a = 5
    elif p == "chests/additional_nether_loot":
        a = 4
    elif p == "chests/additional_ancient_city_loot":
        a = 6
    elif p == "chests/additional_library_loot":
        a = 7
    elif p == "chests/additional_end_city_loot":
        a = 8
    elif p.startswith("entities/"):
        e = p.split("/", 1)[1]
        a = {"additional_blaze_loot": 4, "additional_dragon_loot": 8, "additional_evoker_loot": 2, "additional_hoglin_loot": 4,
             "additional_stray_loot": 2, "apothecarist": 2, "archevoker": 2, "citadel_keeper": 5, "cryomancer": 2, "cultist": 5,
             "ice_spider": 2, "necromancer": 5, "priest": 1, "pyromancer": 4}.get(e, 5 if e.startswith(("dead_king", "fire_boss")) else None)
    elif p.startswith("magic_items/"):
        n = p.split("/", 1)[1]
        a = INK_TABLE_ACT.get(n, {"basic_curios": 2, "all_focuses": 2, "scroll_pouch": 3}.get(n))
    TABLE_ACT[t] = a

INK_BY_ACT = sorted(((v, k) for k, v in INK_TABLE_ACT.items() if k != "reward_ink"))

def fix_entry(e, act, changes):
    """Return a list of entries replacing e (possibly empty)."""
    t = e.get("type", "")
    if t in ("minecraft:alternatives", "minecraft:group", "minecraft:sequence"):
        kids = []
        for c in e.get("children", []):
            kids += fix_entry(c, act, changes)
        if not kids:
            return []
        e = dict(e); e["children"] = kids
        return [e]
    if t == "minecraft:loot_table":
        v = e.get("value", "")
        n = v.split("/")[-1] if isinstance(v, str) else ""
        if isinstance(v, str) and v.startswith("irons_spellbooks:magic_items/") and n in INK_TABLE_ACT and INK_TABLE_ACT[n] > act:
            best = [k for a, k in INK_BY_ACT if a <= act]
            if not best:
                changes.append(f"drop {v}"); return []
            e = dict(e); e["value"] = "irons_spellbooks:magic_items/" + best[-1]; changes.append(f"{v} -> {e['value']}")
        return [e]
    if t != "minecraft:item":
        return [e]
    n = e.get("name", "")
    if n in MERGE:
        e = dict(e); e["name"] = MERGE[n]; changes.append(f"{n} -> {MERGE[n]}")
        return [e]
    if n in CUT or VANILLA_GEAR.match(n):
        changes.append(f"cut {n}"); return []
    if n == "minecraft:emerald" or (n == "minecraft:diamond" and act < 6):
        e = dict(e); e["name"] = coin(act); changes.append(f"{n} -> {e['name']}")
        e["functions"] = [f for f in e.get("functions", []) if f.get("function") not in ("minecraft:enchant_with_levels",)]
        return [e]
    if n.startswith("irons_spellbooks:") and n.split(":")[1] in INK_ACT and INK_ACT[n.split(":")[1]] > act:
        top = max((k for k, a in INK_ACT.items() if a <= act), key=lambda k: INK_ACT[k])
        e = dict(e); e["name"] = "irons_spellbooks:" + top; changes.append(f"{n} -> {e['name']}")
        return [e]
    if n == "irons_spellbooks:scroll":
        out = []
        fs = e.get("functions", [])
        rs = [f for f in fs if f.get("function") == "irons_spellbooks:randomize_spell"]
        if not rs:
            return [e]
        f = copy.deepcopy(rs[0])
        cap = qcap(act)
        q = f.get("quality", {"min": 0.0, "max": 1.0})
        if q.get("max", 1) > cap:
            q = {"min": min(q.get("min", 0), round(cap / 2, 2)), "max": cap}
            changes.append(f"scroll quality capped {cap}")
        f["quality"] = q
        sf = f.get("spell_filter", {})
        if "spells" in sf:
            f2 = copy.deepcopy(f)
            e2 = dict(e); e2["functions"] = [f2 if x.get("function") == "irons_spellbooks:randomize_spell" else x for x in fs]
            return [e2]
        if "school" in sf:
            s = sf["school"].split(":")[1]
            if OPEN.get(s, 0) > act:
                sf = dict(sf); sf["school"] = "irons_spellbooks:evocation"; changes.append(f"{s} scroll -> evocation")
            f["spell_filter"] = sf
            e2 = dict(e); e2["functions"] = [f if x.get("function") == "irons_spellbooks:randomize_spell" else x for x in fs]
            return [e2]
        schools = [s for s, a in OPEN.items() if a <= act and s != "eldritch"]
        wt = e.get("weight", 1)
        for s in schools:
            f2 = copy.deepcopy(f); f2["spell_filter"] = {"school": "irons_spellbooks:" + s}
            e2 = dict(e); e2["weight"] = wt; e2["_split"] = len(schools)
            e2["functions"] = [f2 if x.get("function") == "irons_spellbooks:randomize_spell" else x for x in fs]
            out.append(e2)
        changes.append(f"open scroll split into {len(schools)} schools")
        return out
    return [e]

LOOT_LOG = {}
BOSS_POOLS = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "boss_pools.json")))["pools"]
for b in ("pedestal", "firefly_jar", "book_stack"):
    TABLE_ACT["irons_spellbooks:blocks/" + b] = 0
for t, lt in sorted(ISS["loot_tables"].items()):
    act = TABLE_ACT.get(t)
    if act is None or t.startswith("irons_spellbooks:test/"):
        continue
    new = copy.deepcopy(lt); changes = []
    pools = []
    for pool in new.get("pools", []):
        ents = []
        for e in pool.get("entries", []):
            ents += fix_entry(e, act, changes)
        n = max([x.get("_split", 1) for x in ents] or [1])
        if n > 1:
            # keep the scroll's share of the pool: each school copy keeps the old weight, the rest scale by n
            for x in ents:
                if "_split" in x:
                    x.pop("_split")
                else:
                    x["weight"] = x.get("weight", 1) * n
        if ents:
            pool["entries"] = ents; pools.append(pool)
        else:
            changes.append("pool emptied")
    new["pools"] = pools
    if t == "irons_spellbooks:magic_items/all_focuses":
        new = {"type": "minecraft:chest", "pools": [{"rolls": 1, "entries": [
            {"type": "minecraft:item", "name": "irons_spellbooks:frozen_bone"},
            {"type": "minecraft:item", "name": "irons_spellbooks:divine_pearl"},
            {"type": "minecraft:item", "name": "irons_spellbooks:lightning_bottle"},
            {"type": "minecraft:item", "name": "minecraft:spore_blossom"}]}]}
        changes = ["only Act 1-2 school reagents"]
    if t in BOSS_POOLS:
        new["pools"] += BOSS_POOLS[t]; changes.append("bosses family pools appended")
    if changes:
        w(f"irons_spellbooks/loot_table/{t.split(':', 1)[1]}.json", new)
        LOOT_LOG[t] = (act, sorted(set(changes)))

# ---------------------------------------------------------------- Create: Enchantment Industry
CEI_OFF = """compacting/experience_block compacting/experience_cake_base compacting/infested_stone crushing/infested_cobblestone
crafting/blazes_enchanting_handbook crafting/experience_lantern crafting/super_experience_block crafting/super_experience_nugget
cutting/experience_cake_slice cutting/farmersdelight/experience_cake_slice emptying/experience_bottle filling/experience_bottle
filling/experience_cake grinding/create_sa/heap_of_experience grinding/experience_block grinding/experience_nugget
grinding/super_experience_block grinding/super_experience_nugget item_application/experience_hatch pressing/enchanting_template
pressing/super_enchanting_template smithing/classic_blaze_enchanter grinding/ars_nouveau/experience_gem
grinding/ars_nouveau/greater_experience_gem emptying/mysticalagriculture/experience_droplet""".split()
for p in CEI_OFF:
    off("create_enchantment_industry", p, CEI)
CND = [{"type": "neoforge:mod_loaded", "modid": "create"}]
w("create_enchantment_industry/recipe/filling/enchanting_template.json", {
    "type": "create:filling", "neoforge:conditions": CND,
    "ingredients": [T("c:plates/brass"), fl("create_enchantment_industry:experience", 250)],
    "results": [{"id": "create_enchantment_industry:enchanting_template"}]})
# interim Liquid Resonance source until Resonium and the Resonance machines exist (hook)
w("create_enchantment_industry/recipe/mixing/liquid_resonance.json", {
    "type": "create:mixing", "neoforge:conditions": CND, "heat_requirement": "heated",
    "ingredients": [T("c:gems/amethyst"), T("c:gems/lapis"), fl("minecraft:water", 250)],
    "results": [{"id": "create_enchantment_industry:experience", "amount": 100}]})
g = copy.deepcopy(CEI["recipes"]["create_enchantment_industry:crafting/gem_cutter"])
g["key"]["o"] = T("c:ingots/brass"); g["key"]["x"] = T("c:gems/amethyst")
w("create_enchantment_industry/recipe/crafting/gem_cutter.json", g)

# ---------------------------------------------------------------- wave 2: the Lich's scepters become Iron's scrolls
# One sub-table per spell, so a wrong spell id empties only its own table. The twilight family adds one entry
# {"type": "minecraft:loot_table", "value": "irons_spellbooks:entities/lich_scrolls"} to twilightforest:entities/lich.
LICH = {"magic_missile": "Scepter of Twilight", "ray_of_siphoning": "Scepter of Life Draining",
        "raise_dead": "Zombie Scepter", "fortify": "Scepter of Fortification"}
for sp in LICH:
    w(f"irons_spellbooks/loot_table/entities/lich/{sp}.json", {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": "irons_spellbooks:scroll", "functions": [
            {"function": "irons_spellbooks:randomize_spell", "quality": {"min": 0.3, "max": 0.75},
             "spell_filter": {"spells": ["irons_spellbooks:" + sp]}}]}]}]})
w("irons_spellbooks/loot_table/entities/lich_scrolls.json", {"type": "minecraft:entity", "pools": [{"rolls": 2, "entries": [
    {"type": "minecraft:loot_table", "value": f"irons_spellbooks:entities/lich/{sp}"} for sp in LICH]}]})

# ---------------------------------------------------------------- wave 2 R10: Liquid Resonance is the pack's experience fluid
w("c/tags/fluid/experience.json", {"replace": False, "values": [
    "create_enchantment_industry:experience", "create_enchantment_industry:flowing_experience"]})

# ---------------------------------------------------------------- Iron's Lib (Patreon cosmetics)
for p in ("player_statue", "transmog_table"):
    off("irons_lib", p, LIB)

json.dump({"written": written, "loot": LOOT_LOG}, open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "magic_gen_log.json"), "w"), indent=1)
print(len(written), "files;", len(LOOT_LOG), "loot tables changed")
