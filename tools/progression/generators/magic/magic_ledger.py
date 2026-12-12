#!/usr/bin/env python3
"""Write docs/progression/ledger/magic.csv.

    python3 -I tools/progression/generators/magic/magic_ledger.py [--check]

This file is the source of magic.csv: edit a row here and regenerate, never the CSV alone. --check writes nothing and
fails when the CSV has drifted from it (#1293).
"""
# RETIRED (2026-12-11, #1293, #3390): docs/progression/ledger/magic.csv is kept by hand now. Lanes edited it directly (verb notes, act audits,
# Rule 1 merges) without folding the edit back here, so check_folded.sh failed. Kept as a record of how the rows were
# first made; --force-overwrite runs it anyway (read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/magic.csv"), "generators/magic/magic_ledger.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
from ledger_rows import emit, render  # noqa: E402
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), ".."))
import hook_issues  # noqa: E402

OUT = _REPO + "/docs/progression/ledger/magic.csv"  # run with python3 -I
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
rows = []
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75, 11: 85}
ISS = "irons_spellbooks"
CEI = "create_enchantment_industry"
TOME = "Exile Tinkers tomes (Field tome / Grimoire / Codex, Magic tab, #89)"
FOCI = "Exile Tinkers foci (wand/staff = focus head + shaft + binding, Magic tab, #89)"
TARM = "Tinkers armor (tconstruct) + modifiers (gear family)"
TWEP = "Tinkers weapons (tconstruct) + modifiers (gear family)"


def r(mod, item, name, kind, act, gate, change, station="", skill="", level="", mech="", rep="", notes=""):
    gate = gate or "removed"
    if act == "-" or change == "cut":
        act_s, lv = "-", ""
    else:
        act_s = str(act)
        lv = str(level) if level != "" else (str(LV[act]) if skill else "")
    rows.append(dict(mod=mod, item=item, name=name, kind=kind, act=act_s, gate=gate, station=station, skill=skill,
                     level=lv, change=change, mechanism=mech, replaced_by=rep, notes=notes))


def cut(mod, item, name, kind, rep, notes="", mech="datapack"):
    r(mod, item, name, kind, "-", "removed", "cut", mech=mech, rep=rep, notes=notes)


def i(p):
    return f"{ISS}:{p}"


# ======================================================================= Iron's Spells: engine and mechanics
r(ISS, "mechanic:spell_engine", "Spells, schools, mana bar, cast bar", "mechanic", 1, "first scroll or tome; Act 1", "keep",
  skill="channeling", mech="none", notes="Iron's is the one magic engine (#89). Casting should train Channeling (#99)")
r(ISS, "mechanic:mana_from_resonance", "Mana pool from gear, implants, Resonant Soul", "mechanic", 1, "Exile Core stats", "hook",
  skill="channeling", mech="core-hook", rep="Exile Core stats drive Iron's max_mana and mana_regen attributes (#81)",
  notes="Until then Iron's base mana stands; no mana ring or orb raises it")
r(ISS, "mechanic:spell_selection_screen", "Spell wheel and spellbook menu", "mechanic", 1, "always", "hook", mech="core-hook",
  rep="Tome pages turned with the scroll wheel; a wand casts its focus's spell (#89, #38)", notes="Iron's wheel stays until tomes exist")
r(ISS, "mechanic:schools_by_act", "Schools open by act", "mechanic", 1,
  "evocation and lightning 1; ice, nature, holy 2; fire 4; blood 5; eldritch 6; ender 8", "retag", mech="datapack",
  notes="Gate = the school focus tag the scroll forge reads (irons_spellbooks:*_focus) plus loot split by open school; Exile Core refuses binding a school before the player's act "
        "(CircleGate.mayBind, #121)")
r(ISS, "mechanic:spell_levels_and_rarity", "Spell levels by ink rarity", "mechanic", 1,
  "ink tier: common 1, uncommon 2, rare 3, epic 5, legendary 7", "gate", station="create:mechanical_mixer", skill="arcana", mech="datapack",
  notes="Design call: flatten levels (one level per spell) vs keep Iron's levels. Default kept; scrollMerging off")
r(ISS, "mechanic:spell_damage_scaling", "Spell damage by act band", "mechanic", 1, "Core act bands + Channeling flat bonus", "hook",
  skill="channeling", mech="core-hook", rep="Exile Core act scaling reads Iron's spell_power (#19, #89)")
r(ISS, "mechanic:imbue_weapons", "Imbuing spells into weapons (arcane anvil)", "mechanic", "-", "removed", "cut", mech="datapack",
  rep=FOCI, notes="Arcane anvil cut; foci carry one spell each")
r(ISS, "mechanic:upgrade_orbs", "Item upgrades (+school power, +mana, +cooldown)", "mechanic", "-", "removed", "cut",
  mech="datapack", rep="Channeling flat bonus and verb accessories (Magic tab)", notes="Pure numbers (rule 2)")
r(ISS, "mechanic:scroll_merging", "Merging scrolls to raise level", "mechanic", "-", "removed", "cut", mech="config",
  rep="Higher ink in the Create mixer", notes="scrollMerging = false")
r(ISS, "mechanic:cauldron_potion_brewing", "Vanilla potions in the alchemist cauldron", "mechanic", "-", "removed", "cut",
  mech="config", rep="exile_core:cauldron (cauldron map, #63)", notes="allowCauldronBrewing = false")
r(ISS, "mechanic:scroll_recycling", "Scroll recycling in the alchemist cauldron", "mechanic", 1, "Act 1", "hook", mech="core-hook",
  rep="exile_core:cauldron (plain water washes a scroll to its rarity's ink)",
  notes="Iron's cauldron is hidden (Ian 29 Nov: one cauldron); the wash keeps Iron's scrollRecycleChance (#216, compat/irons/ScrollWash)")
r(ISS, "mechanic:wandering_trader_trades", "Wandering trader scroll and ink trades", "mechanic", "-", "removed", "cut",
  mech="config", rep="Exile Commons Scribe trades in coins (#26)", notes="additionalWanderingTraderTrades = false; emeralds (rule 8)")
r(ISS, "mechanic:spell_griefing", "Spells break terrain", "mechanic", "-", "removed", "cut", mech="config",
  rep="Grounding band accessory (Magic tab)", notes="spellGriefing = false")
r(ISS, "mechanic:ice_spider_patrols", "Ice spider patrols in snowfall", "mechanic", 2, "snowy biomes (Act 2 ring)", "keep", mech="none")
r(ISS, "mechanic:irons_spellbooks:spell_entities", "Spell projectiles and summons (summoned_* entities)", "mechanic", 1, "the spell that makes them", "keep", mech="none",
  notes="Summoned vex/zombie/skeleton/polar bear/steed are spells, not constructs; Summoning XP for constructs only")
r(ISS, "config:irons_spellbooks_spell_config", "Per-spell config", "config", 1, "-", "hook", mech="config",
  rep="Per-spell school/min_rarity/enabled data under data/irons_spellbooks/irons_spellbooks_spell_config once the spell id list is dumped",
  notes="No spell ids in the content index; run /ironsSpellbooks config list in a dev instance (#3)")
r(ISS, "dimension:irons_spellbooks:pocket_dimension", "Pocket dimension", "dimension", 8, "portal frames, ender", "keep",
  mech="none", notes="Reached by portal frames (Act 8, platinum)")

# ======================================================================= stations
r(ISS, i("inscription_table"), "Inscription Table", "block", 1, "brass from Act 1; Arcana 5", "recipe", station="exile:arcana_bench",
  skill="arcana", mech="datapack", notes="The lectern piece of the Arcana bench: writes pages into tomes. One way to inscribe")
r(ISS, i("inscription_table_placeholder"), "Inscription table (technical)", "block", 1, "-", "hide", mech="datapack", notes="multiblock half")
r(ISS, i("scroll_forge"), "Scroll Forge", "block", 1, "brass sheet and glass lens; Arcana 5", "recipe", station="exile:arcana_bench",
  skill="arcana", mech="datapack", notes="Writes pages (scrolls): ink + paper + school reagent. Crying obsidian (Act 4) out")
r(ISS, i("arcane_anvil"), "Arcane Anvil", "block", "-", "", "cut", mech="datapack",
  rep="tconstruct:modifier_worktable (combining) and the inscription table (spells)", notes="Upgrades, imbuing and merging are numbers or foci")
r(ISS, i("alchemist_cauldron"), "Alchemist Cauldron", "block", 1, "Not offered: the pack has one cauldron", "hide", mech="datapack",
  rep="exile_core:cauldron", notes="Ian 29 Nov: one cauldron, no duplicates. Recipe off; ink is the Create mixer's, elixirs stay loot, "
                                   "scroll recycling is a plain-water wash in exile_core:cauldron (#216)")
r(ISS, i("blood_cauldron"), "Blood Cauldron", "block", 5, "catacombs; blood school", "hook", mech="core-hook",
  rep="exile_core:cauldron (#63)", notes="Fills blood vials from mobs killed beside it; blood focus Act 5")
r(ISS, i("pedestal"), "Pedestal", "block", 0, "merged", "merge", mech="datapack", rep="supplementaries:pedestal",
  notes="Wave 3: same display pedestal from stone bricks; recipe off, the block drops Supplementaries' pedestal")

# ======================================================================= spellbooks
r(ISS, i("iron_spell_book"), "Ironbound Tome (Field tome stand-in)", "item", 2,
  "gold, leather, arcane cloth, uncommon ink; Tailoring 10 (tier from the ink, C10c #404)",
  "hook", station="exile:loom", skill="tailoring", mech="datapack", rep=TOME, notes="Recipe rewritten to silver; the Act 2 tome")
r(ISS, i("diamond_spell_book"), "Enchanted Spell Book (Grimoire stand-in)", "item", 6,
  "gold, epic ink + the Ironbound Tome; Tailoring 30 (C10c, #404)", "hook", station="exile:loom", skill="tailoring", mech="datapack",
  rep=TOME, notes="Recipe rewritten: rebinds the Act 2 tome; paced: epic-ink")
r(ISS, i("netherite_spell_book"), "Ancient Codex (Codex stand-in)", "item", 8, "gold, legendary ink + the Grimoire; Tailoring 55 (C10c, #404)",
  "hook", station="exile:loom", skill="tailoring", mech="datapack", rep=TOME, notes="Recipe rewritten: rebinds the Act 5 tome")
for p, n, why in [("copper_spell_book", "Flimsy Journal", "slot tier"), ("gold_spell_book", "Apprentice's Spell Book", "slot tier"),
                  ("wimpy_spell_book", "Wimpy Spell Book", "slot tier"), ("rotten_spell_book", "Rotten Spell Book", "loot slot tier"),
                  ("blaze_spell_book", "Blaze Instruction Manual", "fire power numbers; blaze drop"),
                  ("dragonskin_spell_book", "Dragonskin Spell Book", "numbers"), ("druidic_spell_book", "Druidic Tome", "nature numbers"),
                  ("evoker_spell_book", "Grimoire of Evokation", "evocation numbers; evoker drop"),
                  ("ice_spell_book", "Frostbranded Book", "ice numbers"), ("necronomicon_spell_book", "Necronomicon", "blood numbers; Dead King drop"),
                  ("villager_spell_book", "Villager Bible", "holy numbers"), ("cursed_doll_spell_book", "Vampiric Spell Book", "blood numbers"),
                  ("legendary_spell_book", "Legendary spell book", "creative/loot")]:
    cut(ISS, i(p), n, "item", "Ironbound Tome / Enchanted Spell Book / Ancient Codex (tome ladder)", why + " (rule 2)")
cut(ISS, i("spell_book"), "Spell Book (generic)", "item", "Ironbound Tome / Enchanted Spell Book / Ancient Codex (tome ladder)", "uncraftable base book; not in loot")
cut(ISS, i("pyrium_staff_haft"), "pyrium staff model", "item", FOCI, "model of a cut staff")
cut(ISS, i("lesser_spell_slot_upgrade"), "Lesser Spell Slot Improvement", "item", "the next tome on the ladder", "slot count is a number")
r(ISS, i("*_spell_book_model*"), "spell book models", "item", 1, "-", "hide", mech="datapack", notes="model ids, not items")

# ======================================================================= scrolls, ink, reagents
r(ISS, i("scroll"), "Scroll (a page)", "item", 1, "scroll forge: ink + paper + school reagent; Arcana 5", "gate",
  station="irons_spellbooks:scroll_forge", skill="arcana", mech="datapack", notes="Loot scrolls split by the schools open at the table's act")
for sc in ["blood", "eldritch", "ender", "evocation", "fire", "holy", "ice", "lightning", "nature"]:
    r(ISS, i("scroll_" + sc), "scroll school model", "item", 1, "-", "hide", mech="datapack", notes="model id")
r(ISS, i("example_regular_scroll"), "example scroll model", "item", 1, "-", "hide", mech="datapack", notes="model id")
r(ISS, i("scroll_pouch"), "Scroll pouch (loot table name)", "loot", 3, "loot", "hide", mech="none",
  notes="lang string; Loot-table or translation key, not a registered item in this version. (#312)")
r(ISS, i("common_ink"), "Common Ink", "item", 1, "Chemist's bench (leaching tub): tannin + green vitriol + vermilion (redstone), "
  "bottled; the Create mixer repeats it with water; Arcana 5", "recipe", station="exile_core:chemists_bench", skill="arcana",
  mech="datapack", notes="Iron-gall ink, no black dye (#1124). Charged in a machine (Ink Charging); bottled by a spout. Cauldron brew removed")
for p, a, n, mat, heat in [("uncommon_ink", 2, "Uncommon Ink", "common ink + silver", "heated"),
                           ("rare_ink", 3, "Rare Ink", "uncommon ink + lapis or ultramarine (exile_core:pigments/ultramarine, #1527)", "heated"),
                           ("epic_ink", 6, "Epic Ink", "rare ink + a blood vial", "superheated"),
                           ("legendary_ink", 7, "Legendary Ink", "epic ink + certus quartz", "superheated")]:
    r(ISS, i(p), n, "item", a, f"Create mixer ({heat}): {mat}; Arcana {LV[a]}", "recipe", station="create:mechanical_mixer", skill="arcana",
      mech="datapack", notes="Charged in a machine (Ink Charging); bottled by a spout. Cauldron brew removed"
                             + ("; paced: epic-ink" if p == "epic_ink" else ""))
r(ISS, i("arcane_essence"), "Arcane Essence", "item", 1, "loot and mage drops", "hook", mech="core-hook",
  rep="Resonium salts / Resonance (Exile Core, Act 3, #81)", notes="The one Iron's reagent kept; becomes Resonance once Resonium exists")
r(ISS, i("magic_cloth"), "Arcane Cloth", "item", 1, "wool + arcane essence; Tailoring 5", "gate", station="exile:loom", skill="tailoring", mech="none")
r(ISS, i("cinder_essence"), "Cinder Essence", "item", 4, "merged", "merge", mech="datapack", rep="minecraft:blaze_powder",
  notes="Wave 3: the same blaze-drop fire reagent; recipes and loot now use blaze powder")
r(ISS, i("lightning_bottle"), "Bottle o' Lightning", "item", 1, "lightning; lightning focus", "keep", mech="none")
r(ISS, i("frozen_bone"), "Frozen Bone", "item", 2, "strays, ice spider dens", "keep", mech="none", notes="ice focus")
r(ISS, i("permafrost_shard"), "Permafrost Shard", "item", 2, "impaled icebreaker", "keep", mech="none")
cut(ISS, i("icy_fang"), "Icy Fang", "item", "Exile Core coatings (#63)", "Wave 3: only brewed ice venom, which fed cut items")
cut(ISS, i("ice_venom_vial"), "Ice Venom Vial", "item", "Exile Core coatings (#63)", "Wave 3: a dead end once the boreal blade and ice book are cut")
r(ISS, i("ice_spider_pheromones"), "Ice Spider Pheromones", "item", 2, "Not an item in Iron's Spells 3.16.4", "hide", mech="none",
  notes="Not a registered item in Iron's Spells 3.16.4: a model and lang key only (purpose audit, #1135)")
r(ISS, i("divine_pearl"), "Divine Pearl", "item", 2, "gold + amethyst; holy focus", "keep", mech="none")
r(ISS, i("blood_vial"), "Blood Vial", "item", 5, "blood cauldron; blood focus", "keep", mech="none")
r(ISS, i("energized_core"), "Energized Core", "item", 1, "-", "hide", mech="datapack", notes="No use left once the staffs are cut")
r(ISS, i("ancient_knowledge_fragment"), "Ancient Knowledge Fragment", "item", 6, "ancient city, library, end city", "keep", mech="none",
  notes="Teaches eldritch spells; eldritch school Act 6")
r(ISS, i("eldritch_manuscript"), "Eldritch Manuscript", "item", 6, "echo shard + fragment", "keep", mech="none")
r(ISS, i("pyrium_ingot"), "Pyrium Ingot", "item", 5, "Tyros' citadel vault", "keep", mech="none",
  notes="Trophy metal for the Tyros statue and disc only; its blasting into ancient debris is cut (second netherite source)")
r(ISS, i("arcane_ingot"), "Arcane Ingot", "item", "-", "", "cut", mech="datapack", rep="#c:ingots/electrum",
  notes="Chronicle and portal frame rewritten to electrum (one alloy per job)")
for p, n in [("mithril_ore", "Mithril Ore"), ("deepslate_mithril_ore", "Deepslate Mithril Ore"), ("raw_mithril", "Raw Mithril"),
             ("mithril_ingot", "Mithril Ingot"), ("mithril_scrap", "Mithril Scrap"), ("mithril_weave", "Mithril Weave")]:
    cut(ISS, i(p), n, "item", "#c:ingots/silver (accessories), #c:ingots/platinum (portal frames); Resonium later",
        "No materials-table row; Iron's ore feature off (the ore data pack places nothing)", "datapack")
r(ISS, "mechanic:mithril_ore_feature", "Mithril ore feature", "mechanic", "-", "removed", "cut", mech="datapack",
  rep="datapacks/exile-ores (one ore table)", notes="biome_modifier/add_mithril_ore = neoforge:none")
cut(ISS, i("arcane_salvage"), "Arcane Salvage", "item", "#c:ingots/silver", "only fed the upgrade orb")
r(ISS, i("arcane_debris"), "Arcane Debris", "block", 5, "structure block", "hide", mech="datapack", notes="structure-only")
cut(ISS, i("upgrade_orb"), "Empty Upgrade Orb", "item", "Channeling flat bonus; verb accessories", "numbers (rule 2)")
cut(ISS, i("*_upgrade_orb"), "School/mana/cooldown/protection upgrade orbs", "item", "Channeling flat bonus; verb accessories", "numbers (rule 2)")
cut(ISS, i("blank_rune"), "Blank Runestone", "item", "school reagents (irons_spellbooks:*_focus tags)", "runes only fed orbs and armor")
cut(ISS, i("*_rune"), "School runes", "item", "school reagents (irons_spellbooks:*_focus tags)", "runes only fed orbs, armor and rings")
r(ISS, i("cinderous_soul_rune"), "Cinderous Soul Rune", "block", 5, "citadel structure", "hide", mech="datapack", notes="structure block (overrides the *_rune glob)")
cut(ISS, i("shriving_stone"), "Shriving Stone", "item", "none needed: runes are cut", "uninscribes runes")
cut(ISS, i("timeless_slurry"), "Timeless Slurry", "item", "Tinkers repair", "repaired the cut flamberge and scythe")
cut(ISS, i("dragonskin"), "Dragonskin", "item", "Ancient Codex recipe (platinum)", "only made the cut dragonskin book")
cut(ISS, i("hogskin"), "Hogskin", "item", "#c:leathers", "hoglin drop removed")
cut(ISS, i("bloody_vellum"), "Bloody Vellum", "item", "#c:leathers", "fed cut books and talismans")
cut(ISS, i("divine_soulshard"), "Divine Soulshard", "item", "Tyros core (bosses family)", "fed cut armor")
cut(ISS, i("weapon_parts"), "Weapon Parts", "item", TWEP, "fed cut weapons")
r(ISS, i("weapon_schematics"), "weapon schematics model", "item", 1, "-", "hide", mech="datapack", notes="model id")

# ======================================================================= armor (rule 6)
for s in ["wizard", "wandering_magician", "pumpkin", "pyromancer", "electromancer", "archevoker", "cultist", "cryomancer",
          "shadowwalker", "priest", "plagued", "netherite_mage"]:
    cut(ISS, i(f"{s}_*"), f"{s.replace('_', ' ').title()} armor set", "item", TARM,
        "Rule 6; mana and school power become Tinkers armor traits (ask gear)")
for p, n in [("infernal_sorcerer_chestplate", "Infernal Sorcerer Chestplate"), ("paladin_chestplate", "Lightbringer Chestplate"),
             ("speed_boots", "Boots of Speed"), ("tarnished_helmet", "Tarnished Crown"), ("gold_crown", "Iron's Crown"),
             ("wizard_hat", "Wizard Hat"), ("wizard_helmet_hat", "wizard hat model")]:
    cut(ISS, i(p), n, "item", TARM, "Rule 6")

# ======================================================================= staffs and weapons (rule 6)
for p, n, focus in [("graybeard_staff", "Graybeard Staff", "Gale staff (Act 1, evocation)"),
                    ("artificer_cane", "Artificer's Cane", "Spark wand (Act 1, lightning)"),
                    ("ice_staff", "Ice Staff", "Frost needle / Rainleaf staff (Act 2, ice)"),
                    ("lightning_rod", "Rod o' Lightning", "Stormwire rod (Act 3, lightning)"),
                    ("pyrium_staff", "Pyrium Staff", "Ember brazier (Act 4, fire)"),
                    ("blood_staff", "The Blood Staff", "any Tinkers staff with a blood crystal (Act 5, the Grave lantern; #1831)"),
                    ("staff_of_the_nines", "Staff of the Nines", "Lodestone staff (Act 6, eldritch)"),
                    ("hither_thither_wand", "Hither-Thither Wand", "Void staff (Act 8, ender)"),
                    ("dev_staff", "Staff of Testing", "none (debug)")]:
    cut(ISS, i(p), n, "item", FOCI + "; " + focus, "Rule 6; spellbooks cast until foci exist; ask gear for the focus tool")
for p, n in [("magehunter", "Magehunter"), ("keeper_flamberge", "Decrepit Flamberge"), ("legionnaire_flamberge", "Legionnaire Flamberge"),
             ("spellbreaker", "Spellbreaker"), ("amethyst_rapier", "Amethyst Rapier"), ("claymore", "Claymore"), ("misery", "Misery"),
             ("hellrazor", "Hellrazor"), ("decrepit_scythe", "Decrepit Scythe"), ("boreal_blade", "Boreal Blade"),
             ("twilight_gale", "Twilight Gale"), ("twilight_gale_*", "twilight gale models"), ("truthseeker", "Truthseeker"),
             ("firebrand*", "Firebrand"), ("dreadsword", "Dreadsword"), ("obsidian_katana", "Obsidian Katana"),
             ("fiery_dagger", "Fiery Dagger"), ("stone_scythe", "Stone Scythe"), ("frosted_helve", "Frosted Helve"),
             ("template_large_sword", "sword model"), ("template_verylarge_sword", "sword model")]:
    cut(ISS, i(p), n, "item", TWEP, "Rule 6; spell-on-hit becomes a Tinkers modifier (ask gear)")
cut(ISS, i("autoloader_crossbow*"), "Autoloader Crossbow", "item", "tconstruct crossbow + modifier (gear)", "Rule 6")
cut(ISS, i("improved_blood_staff"), "Improved Blood Staff (lang)", "item", FOCI, "lang string of a cut staff")

# ======================================================================= accessories (curios)
for p, n, a, why in [("fireward_ring", "Fireward Ring", 4, "fire ward verb; cinder essence + silver"),
                     ("frostward_ring", "Frostward Ring", 2, "no freezing; permafrost + silver"),
                     ("poisonward_ring", "Poisonward Ring", 2, "poison ward; nature reagent + silver"),
                     ("visibility_ring", "Ring of Visibility", 2, "see the invisible; spyglass + silver"),
                     ("expulsion_ring", "Ring of Expulsion", 3, "knock back attackers; wind charge + silver")]:
    r(ISS, i(p), n, "item", a, why, "recipe", station="exile:arcana_bench", skill="arcana", mech="datapack",
      notes="Verb accessory kept; mithril scrap -> silver")
for p, n, a, why in [("invisibility_ring", "Ring of Invisibility", 3, "loot only"), ("teleportation_amulet", "Amulet of Teleportation", 6, "loot only"),
                     ("enchanted_ward_amulet", "Amulet of Warding", 5, "loot only"), ("amethyst_resonance_charm", "Amethyst Resonance Charm", 2, "amethyst + leather"),
                     ("lurker_ring", "Ring of the Lurker", 5, "loot only"), ("betrayer_signet", "Signet of the Betrayer", 5, "Tyros drop"),
                     ("wicked_bone_ring", "Wicked Bone Ring", 5, "ominous Dead King drop")]:
    r(ISS, i(p), n, "item", a, why, "keep", mech="none", notes="Verb accessory kept as loot; verify its effect is a verb, not a number (#89)")
for p, n in [("affinity_ring*", "Ring of Affinity (+1 level)"), ("mana_ring", "Ring of Mana"), ("cooldown_ring", "Ring of Recovery"),
             ("cast_time_ring", "Ring of Expediency"), ("silver_ring", "Silver Ring"), ("emerald_stoneplate_ring", "Emerald Stoneplate Ring"),
             ("conjurers_talisman", "Conjurer's Talisman"), ("greater_conjurers_talisman", "Greater Conjurer's Talisman"),
             ("heavy_chain_necklace", "Heavy Chain"), ("ring", "ring model")]:
    cut(ISS, i(p), n, "item", "Channeling flat bonus; Magic tab verb accessories", "+X% mana/cooldown/level/summon damage (rule 2)")
    if p == "greater_conjurers_talisman":
        r(ISS, i("concentration_amulet"), "Spellguard Charm (Amulet of Concentration)", "item", 6, "silver, chains and epic ink; Arcana 38",
          "recipe", station="exile:arcana_bench", skill="arcana", mech="datapack",
          notes="The Spellguard charm (#550): a hit never breaks a held spell (Exile Core Concentrating, #exile_core:spellguard) "
                "and long casts are not interrupted (Iron's own). Renamed in Core's one_resonance pack; paced: epic-ink")

# ======================================================================= consumables
for p, n in [("evasion_elixir", "Evasion Elixir"), ("greater_evasion_elixir", "Greater Evasion Elixir"), ("invisibility_elixir", "Invisibility Elixir"),
             ("greater_invisibility_elixir", "Greater Invisibility Elixir"), ("oakskin_elixir", "Oakskin Elixir"),
             ("greater_oakskin_elixir", "Greater Oakskin Elixir"), ("greater_healing_potion", "Greater Potion of Healing"),
             ("fire_ale", "Fire Ale"), ("casters_tea", "Caster's Tea")]:
    r(ISS, i(p), n, "item", 2, "loot and the Iron's cauldron", "hook", mech="core-hook", rep="exile_core:draught (#63, PR #87)",
      notes="Second potion system; stays as loot until draughts land")
r(ISS, i("netherward_tincture"), "Netherward Tincture", "item", 4, "mangrove hut loot", "keep", mech="none", notes="keeps hoglins from zombifying (verb)")
r(ISS, i("tincture_of_forgetfulness"), "Tincture of Forgetfulness", "item", 5, "boss reward", "keep", mech="none", notes="unlearns spells (verb)")
r(ISS, i("ice_spider_egg"), "Ice Spider Egg", "block", 2, "ice spider den", "keep", mech="none")
r(ISS, i("prepared_ice_spider_egg"), "Prepared Ice Spider Egg", "item", 2, "egg + honey + berries", "keep", station="exile:kitchen", skill="cooking", mech="none")
r(ISS, i("cooked_ice_spider_egg"), "Cooked Ice Spider Egg", "item", 2, "cooked", "keep", station="exile:kitchen", skill="cooking", mech="none",
  notes="foods/irons_spellbooks.json")

# ======================================================================= maps, lore, keys, discs
for p, n, a in [("furled_map", "Furled Map", 2), ("furled_map_ancient", "Ancient Furled Map", 6), ("furled_map_citadel", "Citadel map", 5),
                ("furled_map_ice_spider_den", "Ice spider den map", 2), ("wayward_compass", "Wayward Compass", 5)]:
    r(ISS, i(p), n, "item", a, "loot or crafted; points at an Iron's structure", "keep", skill="exploration", mech="none")
r(ISS, i("compass/*"), "compass models", "item", 5, "-", "hide", mech="datapack", notes="model ids")
for p, n, a in [("chronicle", "The Chronicle", 2), ("ruined_book", "Ruined Book", 5), ("unchained_book", "Unchained Book", 5),
                ("chained_book", "Chained Book", 5), ("archevoker_logbook_*", "Archevoker's Logbook", 2)]:
    r(ISS, i(p), n, "item", a, "loot (chronicle: gold + electrum)", "hook" if p != "chronicle" else "recipe",
      mech="core-hook" if p != "chronicle" else "datapack", rep="Ledger lore pages (#45)" if p != "chronicle" else "",
      notes="Lore book: logged in the Ledger")
# Exile Core's own lore book rides in this family's file (the row was added to the CSV by hand, #45)
r("exile_core", "exile_core:lore_book", "Lore Book", "item", 0,
  "Structure loot (survey posts, cold camps, elder redwood cellars and the rest)", "keep", mech="none",
  notes="verb: tells and teaches: data-pack journals, letters, field notes and treatises (exile/books); read once, kept "
        "in the Ledger's library; a treatise raises its skill (#45)")
for p, n, a in [("dead_king_phylactery", "Dead King Phylactery", 5), ("dead_king_phylactery_shard", "Phylactery Shard", 5),
                ("bone_key", "Bone Key", 5), ("decrepit_key", "Decrepit Key", 5), ("cinderous_soulcaller", "Cinderous Soulcaller", 5)]:
    r(ISS, i(p), n, "item", a, "Act 5 boss loot or summon", "keep", mech="none", notes="Boss summons and vault keys")
for p, a in [("music_disc_dead_king_lullaby", 5), ("music_disc_flame_still_burns", 5), ("music_disc_whispers_of_ice", 2),
             ("disc_fragment_flame_still_burns", 5)]:
    r(ISS, i(p), "Music disc", "item", a, "structure loot", "keep", mech="none")
r(ISS, i("bone_vault"), "Bone Vault", "block", 5, "catacombs (bone key)", "hide", mech="datapack", notes="structure block")
r(ISS, i("cinderous_vault"), "Cinderous Vault", "block", 5, "citadel (decrepit key)", "hide", mech="datapack", notes="structure block")

# ======================================================================= decor blocks
r(ISS, i("book_stack"), "Book Stack", "block", 0, "merged", "merge", mech="datapack", rep="supplementaries:book_pile",
  notes="Wave 3: placed books do the job; recipe off, the block drops books")
r(ISS, i("brazier"), "Brazier", "block", 1, "campfire + iron nuggets", "keep", notes="Kept: the craftable brazier; Twilight's is a structure-only block (Act 7)", station="exile:workbench", skill="construction", mech="none")
r(ISS, i("brazier_soul"), "Soul Brazier", "block", 4, "soul campfire", "keep", station="exile:workbench", skill="construction", mech="none")
r(ISS, i("firefly_jar"), "Firefly Jar", "block", 1, "merged", "merge", mech="datapack", rep="twilightforest:firefly_jar",
  notes="Wave 3: Twilight owns fireflies (a caught firefly in a jar); recipe off, the block drops Twilight's jar")
r(ISS, i("nether_brick_pillar"), "Nether Brick Pillar", "block", 4, "stonecutter", "keep", station="exile:masonry_table", skill="construction", mech="none")
r(ISS, i("tyros_statue"), "Tyros Statue", "block", 5, "pyrium trophy", "keep", mech="none", notes="trophy furniture")
r(ISS, i("portal_frame"), "Portal Frame", "block", 9, "Prometheum (non-locality, Act 9) + electrum + ender pearls; Arcana 55 (C10d, #404)", "recipe", station="exile:arcana_bench",
  skill="arcana", level=55, mech="datapack", notes="Ender school verb; mithril/arcane ingot out")
r(ISS, i("pocket_dimension_portal_frame"), "Pocket dimension frame", "block", 8, "-", "hide", mech="datapack", notes="dimension block")
for p, n in [("wisewood_bookshelf", "Wisewood Bookshelf"), ("wisewood_chiseled_bookshelf", "Wisewood Chiseled Bookshelf")]:
    cut(ISS, i(p), n, "block", "Apothic Enchanting shelves and create_enchantment_industry:brass_bookshelf", "second enchanting-power shelf (rule 1)")
r(ISS, i("wisewood_planks"), "Wisewood Planks", "block", 5, "structure block", "hide", mech="datapack", notes="structure-only")
for p in ["armor_pile", "grimy_tiles", "voidstone"]:
    r(ISS, i(p), p.replace("_", " ").title(), "block", 5, "structure block", "hide", mech="datapack", notes="structure-only")
cut(ISS, i("patchouli_book"), "Iron's guide book recipe", "item", "The Ledger (#51)", "Rule 4: guide books hidden")
r(ISS, i("dead_king.geo"), "model", "item", 5, "-", "hide", mech="datapack", notes="model id")
r(ISS, i("cloth"), "model", "item", 1, "-", "hide", mech="datapack", notes="model id")
r(ISS, i("fire_cloth"), "model", "item", 1, "-", "hide", mech="datapack", notes="model id")
r(ISS, i("chronicle_open"), "model", "item", 2, "-", "hide", mech="datapack", notes="model id")
r(ISS, i("template_spell_book_model*"), "model", "item", 1, "-", "hide", mech="datapack", notes="model id")

# lang strings that the index reads as ids (descriptions, map names)
for p in ["alchemical_trade_route", "ancient_battleground_map", "antiquated_compass", "antiquated_compass_desc", "arcane_salvage_desc",
          "archevoker_log", "citadel_map", "crypt_skull", "eldritch_manuscript_desc", "enchanted_ward_amulet_desc",
          "evoker_fort_battle_plans", "failed_arctic_voyage_map", "furled_map_descriptor_framing", "handwritten_invoice",
          "ice_spider_den_map", "illusioner_spell_book", "shriving_stone_desc", "spell_slot_upgrade_desc", "tarnished_crown",
          "translated_archevoker_log", "wayward_compass_desc"]:
    if p in ("furled_map_descriptor_framing", "tarnished_crown"):
        r(ISS, i(p), "lang string", "item", 1, "-", "keep", mech="none", notes="tooltip or map name, not an item")
    else:
        r(ISS, i(p), "lang string", "item", 1, "-", "hide", mech="none",
          notes="tooltip or map name, not an item; Loot-table or translation key, not a registered item in this version. (#312)")

# ======================================================================= spawn eggs and mobs
r(ISS, i("*_spawn_egg"), "Iron's spawn eggs", "item", 0, "creative", "hide", mech="datapack", notes="creative only")
MOBS = [
    # The Dead King and the Echo of Tyros are bosses: their one row each is in bosses.csv (level band, drops, the rung),
    # with this family's loot note folded in (two families' rows for one id disagreed on its change, #1403).
    ("citadel_keeper", "Ancient Knight", "mob", 5, "Citadel (Nether)", "fire"),
    ("cursed_armor_stand", "Cursed Armor Stand", "mob", 5, "Citadel", "fire"),
    ("necromancer", "Necromancer", "mob", 5, "Catacombs only (natural overworld spawns switched off)", "blood"),
    ("catacombs_zombie", "Catacombs Zombie", "mob", 5, "Catacombs spawners", "blood"),
    ("cultist", "Cultist", "mob", 5, "Catacombs and dark structures", "blood"),
    ("archevoker", "Archevoker", "mob", 2, "Evoker fort (hills, forests, plains, savanna)", "evocation"),
    ("magehunter_vindicator", "Magehunter Vindicator", "mob", 2, "Evoker fort", "evocation"),
    ("cryomancer", "Cryomancer", "mob", 2, "Mountain tower (mountains, snowy plains, groves)", "ice"),
    ("ice_spider", "Ice Spider", "mob", 2, "Ice spider den and snowfall patrols (snowy biomes)", "ice"),
    ("apothecarist", "Apothecarist", "mob", 2, "Mangrove hut (swamps)", "nature"),
    ("pyromancer", "Pyromancer", "mob", 4, "Pyromancer tower (hills, forests, plains, swamps)", "fire"),
    ("dead_king_corpse", "Dead King corpse", "mob", 5, "Catacombs throne", "blood"),
    ("dead_king_soul", "Dead King soul", "mob", 5, "Dead King phase", "blood"),
]
MOB_VERB = {  # purpose audit verbs (#1237)
    "catacombs_zombie": "drops Goety's grave dust (#1237), for Goety's foci and the shade gravestone",
    "dead_king_soul": "not a mob: a plain Entity the Dead King leaves as he dies (DeadKingSoulEntity), so it can't drop; the Dead "
                      "King's tables pay (#1237)"}
for e, n, kind, a, where, school in MOBS:
    r(ISS, f"mob:{ISS}:{e}", n, kind, a, where, "loot", skill="", mech="datapack",
      notes=(f"verb: {MOB_VERB[e]}; " if e in MOB_VERB else "") + f"{school} school; loot: no gear, inks and scrolls capped to Act {a}" + ("; core/trophy owed (bosses family)" if kind == "boss" else ""))
r(ISS, f"mob:{ISS}:priest", "Priest", "mob", "-", "", "cut", mech="config", rep="Exile Commons townsperson (Scribe trades, #25)",
  notes="priestHouseWeight = 0; emerald trades (rule 8)")
r(ISS, f"mob:{ISS}:debug_wizard", "Debug Wizard", "mob", "-", "", "cut", mech="none", rep="none (debug entity)", notes="no spawn")
STRUCT = [("catacombs", 5, "overworld, spacing 72"), ("citadel", 5, "Nether bastion biomes"), ("ancient_battleground", 4, "Nether bastion biomes"),
          ("evoker_fort", 2, "overworld hills/forest/plains"), ("ice_spider_den", 2, "snowy and icy biomes"),
          ("impaled_icebreaker", 2, "frozen ocean, ice spikes, frozen peaks"), ("mangrove_hut", 2, "swamps"),
          ("mountain_tower", 2, "mountains and snowy biomes"), ("pyromancer_tower", 4, "hills, forests, plains, swamps")]
for s, a, where in STRUCT:
    r(ISS, f"structure:{ISS}:{s}", s.replace("_", " ").title(), "structure", a, where, "loot", mech="datapack",
      notes=f"loot rewritten to Act {a}; world gen should keep it in the Act {a} ring (#106)")
r(ISS, f"structure:{ISS}:priest_house", "Priest house (village piece)", "structure", "-", "", "cut", mech="config",
  rep="Exile Commons village pools (#44)", notes="priestHouseWeight = 0")
r(ISS, f"loot:{ISS}:chests/additional_*", "Loot injected into vanilla chests", "loot", 1,
  "generic 1, good 3, nether 4, treasure 5, ancient city 6, library 7, end city 8", "loot", mech="datapack",
  notes="scrolls split by open school, quality capped by act, runes and rotten books out")
r(ISS, f"loot:{ISS}:entities/additional_*", "Loot injected into vanilla mobs", "loot", 2,
  "blaze book, dragonskin, hogskin, evoker book removed; stray frozen bone kept", "loot", mech="datapack")
r(ISS, f"loot:{ISS}:magic_items/*", "Ink, curio and focus sub-tables", "loot", 1,
  "poor ink 1, decent 3, good 5, reward 5, great 7; curios lose number rings; foci only Act 1-2 reagents", "loot", mech="datapack")
r(ISS, f"loot:{ISS}:chests/trial_chambers/*", "Trial chamber additions", "loot", 3, "regular 3, ominous 5", "loot", mech="datapack",
  notes="autoloader, upgrade orb, weapon parts out")
r(ISS, f"loot:{ISS}:test/*", "Test loot tables", "loot", 1, "unused in the world", "keep", mech="none")

r(ISS, f"loot:{ISS}:entities/lich_scrolls", "Lich scrolls (the four scepters' spells)", "loot", 4,
  "Twilight Lich drop: Magic Missile, Ray of Siphoning, Raise Dead, Fortify scrolls", "loot", mech="datapack",
  notes="Replaces twilightforest scepters (twilight cut them). One sub-table per spell; twilight adds the reference to its Lich table")

# ======================================================================= Iron's Lib
for ns in ("irons_lib", "irons_patreon_lib"):
    cut(ns, f"{ns}:player_statue", "Patreon Statue", "block", "none needed (Patreon cosmetic)", "Patreon reward block")
    cut(ns, f"{ns}:transmog_table", "Patreon Transmog Table", "block", "none needed (Patreon cosmetic menu)", "a menu with no pack job (rule 4)")
r("irons_lib", "mechanic:irons_lib", "Iron's Lib (library)", "mechanic", 0, "-", "keep", mech="none", notes="library for Iron's Spells")

# ======================================================================= Create: Enchantment Industry
def c(p):
    return f"{CEI}:{p}"

r(CEI, c("experience"), "Liquid experience -> Liquid Resonance", "fluid", 3,
  "Create mixer (heated): amethyst + lapis + water (interim), or 4 Resonance Berries; harvested by the Experience Lantern",
  "hook", station="create:mechanical_mixer", skill="arcana", mech="datapack",
  rep="Liquid Resonance from Resonance machines and Resonium (#81); rename and retexture in the resource pack (#32)",
  notes="Same fluid id; players never gain vanilla XP, but what an orb carried fills a lantern. Harvestable and "
        "producible, the one infinite source before Act 7 besides cobblestone (Ian, 2026-12-05; README rule 5; #2387)")
r(CEI, "fluid:c:experience", "c:experience fluid tag", "fluid", 3, "Liquid Resonance", "retag", mech="datapack",
  notes="Ruling R10: CEI's fluid in #c:experience and placeable (experienceVaporizeOnPlacement = false) for AE2's transforms")
r(CEI, c("experience_bucket"), "Bucket o' Enchanting (Liquid Resonance bucket)", "item", 3, "bucket of the fluid", "hook", mech="core-hook",
  rep="rename/retexture as Liquid Resonance (#32)", notes="Fills the alchemy cauldron's resonant base (#1082)")
r(CEI, c("experience_lantern"), "Experience Lantern", "block", 3, "resonium dust, glass, copper casing; Engineering 15", "hook",
  skill="engineering", level=15, mech="core-hook",
  notes="verb: harvests liquid XP. Exile Core pours the XP an orb would have carried (a kill, an ore, a smelt, breeding) "
        "into the nearest lantern within 8 blocks as Liquid Resonance, 1 mB a point (compat/resonance/ExperienceLanterns); "
        "pipes drain it. Back from cut (Ian, 2026-12-05; #2387)")
cut(CEI, c("experience_hatch"), "Experience Hatch", "block", "Liquid Resonance from the Create mixer (#81)",
    "drained player XP, which no longer exists")
for p, n in [("experience_cake", "Cake o' Enchanting"), ("experience_cake_base", "Cake Base o' Enchanting"), ("experience_cake_slice", "Cake Slice o' Enchanting")]:
    cut(CEI, c(p), n, "item", "Exile Core skill XP (no XP items)", "gave vanilla XP when eaten")
for p, n in [("super_experience_block", "Block of Super Experience"), ("super_experience_nugget", "Nugget of Super Experience"),
             ("super_enchanting_template", "Super Enchanting Template")]:
    cut(CEI, c(p), n, "item", "create_enchantment_industry:enchanting_template (no over-cap levels)",
        "super enchanting is a number tier (rule 2); enchantmentMaxLevelExtension = 0")
r(CEI, c("enchanting_template"), "Enchanting Template", "item", 4, "spout: brass sheet + 250 mB Liquid Resonance", "recipe",
  station="create:spout", skill="arcana", mech="datapack",
  notes="verb: the blank the Blaze Enchanter writes enchantments onto; the Blaze Forger applies it to an item, merges two or strips "
        "one back to a blank (machine use, no recipe takes it: CEI's ponder and advancement text, 2.4.2 jar); was pressed from an experience block (cut)")
r(CEI, c("blaze_enchanter"), "Blaze Enchanter", "block", 4, "a blaze burner (Act 4), enchanting table; Engineering 22", "hook",
  station="exile:workbench", skill="engineering", mech="core-hook",
  rep="Apothic enchantments become Tinkers modifiers through the bridge (Exile Tinkers, #81)", notes="The automated way to enchant; by hand is the Apothic table")
r(CEI, c("blaze_forger"), "Blaze Forger", "block", 5, "a blaze burner and anvil; Engineering 30", "hook", station="exile:engineering_bench",
  skill="engineering", mech="core-hook", rep="Tinkers modifier worktable through the bridge (#81)",
  notes="Automates the worktable's combining (same job, faster)")
for p, n in [("classic_blaze_enchanter", "Classic Blaze Enchanter"), ("blazes_enchanting_handbook", "Blaze's Enchanting Handbook")]:
    cut(CEI, c(p), n, "item", "create_enchantment_industry:blaze_enchanter", "second enchanting machine (rule 1); off by config")
r(CEI, c("printer"), "Printer", "block", 3, "brass sheet, spout, iron block", "config", skill="engineering", mech="config",
  notes="Copies books, schematics, addresses, names; enchanted-book copying off (duplicator, rule 5)")
r(CEI, c("mechanical_grindstone"), "Mechanical Grindstone", "block", 4, "andesite alloy + shaft; Engineering 22", "gate", skill="engineering",
  mech="none", notes="Disenchants into Liquid Resonance (a finite loop). Design call: it also grinds mobs")
r(CEI, c("grindstone_drain"), "Grindstone Drain", "block", 4, "with the grindstone", "gate", skill="engineering", mech="none")
r(CEI, c("brass_bookshelf"), "Brass Bookshelf", "block", 8, "sequenced assembly on a pearl endshelf, brass, Liquid Resonance", "keep",
  skill="arcana", mech="none", notes="Top Apothic shelf: Create brass tier on the End shelf")
r(CEI, c("incomplete_brass_bookshelf"), "Incomplete Brass Bookshelf", "item", 8, "assembly step", "keep", mech="none")
cut(CEI, c("creative_bookshelf"), "Creative Bookshelf", "block", "none (creative)", "creative only")
r(CEI, c("gem_cutter"), "Gem Cutter", "block", 5, "brass, amethyst, gem dust; Engineering 30", "recipe", skill="engineering", mech="datapack",
  notes="Automates Apotheosis gem cutting (same job, faster); tags instead of Create's item")
r(CEI, c("affix_augmentor"), "Affix Augmentor", "block", 7, "Nether Star; Engineering 46", "keep", skill="engineering", mech="none",
  notes="Automates Apotheosis augmenting with Apotheotic Essence instead of XP")
for p, n, a in [("crystal_essence", "Crystal Essence", 5), ("crystal_essence_bucket", "Crystal Essence Bucket", 5),
                ("apotheotic_essence", "Apotheotic Essence", 5), ("apotheotic_essence_bucket", "Apotheotic Essence Bucket", 5),
                ("brass_affix_template", "Brass Affix Template", 5), ("crystal_affix_template", "Crystal Affix Template", 5),
                ("apotheotic_affix_template", "Apotheotic Affix Template", 7)]:
    r(CEI, c(p), n, "item", a, "dissolved Apotheosis materials", "keep", mech="none", notes="Apotheosis automation (gear family owns Apotheosis)")
r(CEI, c("infuser"), "Infuser", "block", 8, "brass, spout, nixie tubes", "keep", skill="engineering", mech="none",
  notes="Infused dragon's breath (End) and bookshelf assembly")
for p, n in [("infused_dragon_breath", "Infused Dragon's Breath"), ("infused_dragon_breath_bucket", "Infused Dragon's Breath Bucket")]:
    r(CEI, c(p), n, "fluid", 8, "dragon's breath", "keep", mech="none",
      notes="bulk salvaging fan catalyst. The fluid form of Apothic's bottled infused breath (apothic_enchanting:infused_breath, gear), "
            "not a second one: a spout bottles 250 mB and an item drain empties a bottle, and the Infuser makes 750 mB from 250 mB of "
            "dragon's breath at the shelf stats the table's three-from-one asks (#1403)")
r(CEI, c("ender_woven_bag"), "Ender Woven Bag", "block", 8, "ender lead, precision mechanism", "keep", mech="none", notes="carries up to 6 mobs")
r(CEI, "mechanic:deployer_xp", "Deployer and crushing-wheel XP", "mechanic", "-", "", "cut", mech="config",
  rep="Liquid Resonance from machines", notes="deployerKillDropXp/MineDropXp/CollectXp/MendItem and crushingWheelKillDropXp false")
r(CEI, "mechanic:bulk_salvaging", "Bulk salvaging (fan through infused dragon's breath)", "mechanic", 8, "dragon's breath", "keep", mech="none")
r(CEI, "recipe:create_enchantment_industry:grinding/*", "Grinding XP items into fluid", "recipe", "-", "", "cut", mech="datapack",
  rep="create_enchantment_industry:experience (the interim mixing/liquid_resonance recipe)", notes="experience nuggets and blocks are cut (create-core asked)")

# ======================================================================= Patchouli, GuideME
r("patchouli", "patchouli:*", "Patchouli guide books", "item", 0, "-", "hide", mech="datapack", rep="The Ledger (#51)",
  notes="Rule 4: guide books hidden; Iron's patchouli_drop tag emptied")
r("patchouli", "mechanic:patchouli", "Patchouli (book library)", "mechanic", 0, "-", "keep", mech="none", notes="library other mods need")
r("guideme", "guideme:*", "GuideME guide", "item", 0, "-", "hide", mech="datapack", rep="The Ledger (#51)", notes="AE2's in-game guide")
for p, n in (("pamphlet", "Pamphlet"), ("test_completion", "Test Completion")):
    r("patchouli", f"patchouli:{p}", n, "item", 0, "Dev or test item a jar ships; never offered", "hide", mech="datapack",
      notes="Purpose audit group 4 (#1135): no source, no use")

def _guests(own):
    """Rows other tools upsert into magic.csv under mods this generator does not write (Hexalia's wave script,
    _waves/fit_wave_1201_c_hexalia.py, #1497): kept after its own rows, byte for byte, so the generator stays the
    source of its mods' rows without dropping theirs (#1403)."""
    import csv, os
    if not os.path.exists(OUT):
        return ""
    keep = []
    for line in open(OUT, newline="", encoding="utf-8").read().splitlines(keepends=True)[1:]:
        try:
            mod = next(csv.reader([line.rstrip("\r\n")]))[0]
        except (csv.Error, StopIteration, IndexError):
            continue
        if mod not in own:
            keep.append(line)
    return "".join(keep)


if __name__ == "__main__":
    _sys.exit(emit(OUT, hook_issues.tag_text(render(COLS, rows) + _guests({r["mod"] for r in rows}), OUT), f"magic_ledger.py ({len(rows)} rows)"))
