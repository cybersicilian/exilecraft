"""Ars Nouveau 5.13.5 audit decisions, shared by ars_gen.py (data pack, configs) and ars_ledger.py (ledger rows).

Design: docs/progression/magic-roots.md ("The Resonant Art") and docs/progression/spellcraft.md (#528). Ars' job is
composed spells: forms, effects (utility and, since Spellcraft, damage under its Iron's school) and augments in the
spell book, a Source jar vessel, the enchanting apparatus (THE assembly station, Act 4), the scribe's
table, and the one ritual system (brazier and tablets, Act 5). Book tiers I, II, III sit at Acts 3, 5 and 8.
"""

AN = "ars_nouveau"
TIER_ACT = {1: 3, 2: 5, 3: 8}
# Iron's schools by act (magic-by-act.md); the scroll forge's reagent tag is irons_spellbooks:<school>_focus
SCHOOL_ACT = {"evocation": 1, "lightning": 1, "ice": 2, "nature": 2, "holy": 2, "fire": 4, "blood": 5,
              "eldritch": 6, "ender": 8}
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75, 11: 85}

FIGHT = "Iron's Spells fight spells (foci, tomes, scrolls; magic-roots Cast)"
SUMMON = "Iron's summon spells and Exile constructs (magic-roots Cast)"


def T(t):
    return {"tag": t}


def I(i):
    return {"item": i}


ESS = {k: I(f"{AN}:{k}_essence") for k in ("air", "abjuration", "conjuration", "earth", "fire", "manipulation", "water")}

# ---------------------------------------------------------------- glyphs
# name -> (tier, Iron's school or None, cut reason (None = kept), new inputs or None, extra act floor, note)
# tiers are Ars' defaults (javap of each glyph class's defaultTier, ONE when not overridden)
CUT_DMG = "damage glyph: fighting is Iron's Spells' job"
CUT_SUM = "summon glyph: Summoning is Iron's summons and our constructs"
GLYPHS = {
    # forms
    "projectile": (1, None, None, None, 0, "starter glyph"),
    "touch": (1, None, None, None, 0, "starter glyph"),
    "self": (1, None, None, [T("minecraft:wooden_pressure_plates"), I("minecraft:armor_stand")], 0,
             "starter glyph; the iron chestplate (cut gear) becomes an armor stand"),
    "underfoot": (1, None, None, [T("c:leathers"), T("minecraft:wooden_pressure_plates")], 0, "iron boots (cut gear) become leather"),
    "pantomime": (1, None, None, None, 0, ""),
    "rune": (1, None, None, None, 0, ""),
    "orbit": (3, None, None, None, 0, ""),
    "linger": (3, None, None, None, 0, "dragon's breath (Act 8)"),
    "wall": (3, None, None, None, 0, "dragon's breath (Act 8)"),
    "burst": (3, None, None, None, 0, ""),
    # utility effects
    "break": (1, None, None, [T("c:ingots/bronze"), T("c:ingots/bronze"), I("minecraft:flint")], 0,
              "starter glyph; the iron pickaxe (cut gear) becomes bronze and flint"),
    "harvest": (1, None, None, [ESS["earth"], T("c:seeds"), T("c:seeds"), T("c:seeds")], 0, "the iron hoe (cut gear) becomes seeds"),
    "place_block": (1, None, None, None, 0, ""),
    "pickup": (1, None, None, None, 0, ""),
    "interact": (1, None, None, None, 0, ""),
    "toss": (1, None, None, None, 0, ""),
    "rotate": (1, None, None, None, 0, ""),
    "name": (2, None, None, None, 0, ""),
    "redstone_signal": (1, None, None, None, 0, ""),
    "delay": (1, None, None, None, 0, ""),
    "cut": (1, None, None, [ESS["manipulation"], T("c:ingots/iron"), T("c:ingots/iron")], 0, "shears and iron sword (cut gear) become iron"),
    "evaporate": (1, None, None, None, 0, "sponges (Act 3)"),
    "exchange": (2, None, None, [ESS["manipulation"], T("c:gems/source"), T("c:gems/source"), T("c:ender_pearls"), T("c:ender_pearls")], 0,
                 "the emerald block (no emeralds) becomes two source gems"),
    "phantom_block": (1, None, None, None, 0, ""),
    "prestidigitation": (1, None, None, None, 0, ""),
    "light": (1, None, None, None, 0, ""),
    "leap": (1, None, None, None, 0, "wilden wings (Act 3 dens)"),
    "pull": (1, None, None, [I("minecraft:lead"), I("minecraft:string"), I("minecraft:string")], 0, "the fishing rod (cut gear) becomes a lead and string"),
    "slowfall": (2, None, None, None, 0, ""),
    "glide": (3, None, None, [ESS["air"], I("exile_tinkers:wing_membrane"), T("c:gems/diamond"),
                              T("c:gems/diamond"), T("c:gems/diamond")], 0, "the elytra (cut) becomes the End ships' wing membrane (Act 8, #936)"),
    "bounce": (1, None, None, None, 0, ""),
    "reset": (1, None, None, None, 0, ""),
    # school glyphs that survive: each takes its school's reagent
    "ignite": (1, "fire", None, [I("minecraft:flint"), T("minecraft:coals"), T("minecraft:coals"), T("minecraft:coals")], 0,
               "flint and steel (cut gear) becomes flint"),
    "smelt": (2, "fire", None, None, 0, ""),
    "firework": (2, "fire", None, None, 0, ""),
    "freeze": (1, "ice", None, None, 0, ""),
    "bubble": (1, "ice", None, None, 0, ""),
    "conjure_water": (2, "ice", None, [ESS["water"], I("minecraft:water_bucket"), T("c:gems/certus_quartz")], 7,
                      "places water sources: an infinite source, so it waits for Act 7 (certus)"),
    "grow": (2, "nature", None, [ESS["earth"]] + [I("minecraft:bone_block")] * 5 + [T("c:seeds")] * 2, 0, "one seed fewer to fit the reagent"),
    "snare": (1, "nature", None, None, 0, ""),
    "gust": (1, "evocation", None, None, 0, ""),
    "wind_burst": (1, "evocation", None, None, 0, "wind charges (Act 3)"),
    "launch": (1, "evocation", None, None, 0, ""),
    "gravity": (2, "evocation", None, None, 0, ""),
    "wololo": (1, "evocation", None, None, 0, "Iron's has Wololo in evocation"),
    "dispel": (1, "holy", None, None, 0, ""),
    "blink": (3, "ender", None, None, 0, ""),
    "ender_inventory": (2, "ender", None, None, 0, "ender chest (Act 8)"),
    "intangible": (3, "ender", None, None, 0, ""),
    "sense_magic": (2, "eldritch", None, [ESS["abjuration"], I("ars_nouveau:dowsing_rod"), I("minecraft:spyglass")], 0,
                    "starbuncle shards (Starbuncle cut) become a spyglass"),
    "rewind": (3, "eldritch", None, None, 0, ""),
    # augments
    "amplify": (1, None, None, [T("c:gems/source"), T("c:gems/source"), I("minecraft:redstone")], 0, "the diamond pickaxe (cut gear) becomes source gems"),
    "randomize": (1, None, None, None, 0, ""),
    "sensitive": (1, None, None, None, 0, ""),
    "aoe": (2, None, None, None, 0, ""),
    "accelerate": (2, None, None, None, 0, ""),
    "decelerate": (2, None, None, None, 0, ""),
    "dampen": (2, None, None, None, 0, ""),
    "duration_down": (2, None, None, None, 0, ""),
    "extend_time": (2, None, None, None, 0, ""),
    "extract": (2, None, None, [T("minecraft:wool"), T("c:gems/source")], 0, "the emerald (no emeralds) becomes wool"),
    "fortune": (2, None, None, None, 0, ""),
    "pierce": (2, None, None, None, 0, ""),
    "split": (3, None, None, [I("minecraft:quartz"), I("minecraft:quartz"), I("ars_nouveau:wilden_spike"), I("minecraft:stonecutter")], 0,
              "the relay splitter (relays cut) becomes quartz"),
    # cut
    # damage glyphs, back with Spellcraft (#528): each under its Iron's school
    "harm": (1, "evocation", None, [ESS["earth"], T("c:ingots/iron"), T("c:ingots/iron"), I("minecraft:flint")], 0,
             "the cantrip (starter glyph); three iron swords (cut gear) become iron and flint"),
    "flare": (2, "fire", None, [ESS["fire"], I("minecraft:flint"), I("minecraft:flint"), I("minecraft:fire_charge"),
                                I("minecraft:fire_charge"), I("minecraft:blaze_rod")], 0, "flint and steel (cut gear) becomes flint"),
    "fangs": (3, "evocation", None, None, 0, ""),
    "cold_snap": (2, "ice", None, None, 0, ""),
    "wither": (3, "blood", None, None, 0, ""),
    "hex": (3, "eldritch", None, None, 0, "a curse: eldritch, not blood (Spellcraft)"),
    "explosion": (2, "fire", None, None, 0, ""),
    "lightning": (3, "lightning", None, None, 0, ""),
    "crush": (2, "nature", None, [ESS["earth"], I("minecraft:grindstone"), I("create:mechanical_piston")], 0,
              "its 26 crush recipes stay off: crushing ore is Create's job; Create's piston replaces the cut vanilla one"),
    "wind_shear": (2, "evocation", None, [ESS["air"], T("c:ingots/iron"), T("c:ingots/iron"), I("minecraft:feather")], 0,
                   "three iron swords (cut gear) become iron and a feather"),
    "summon_wolves": (1, None, CUT_SUM, None, 0, ""),
    "summon_steed": (1, None, CUT_SUM, None, 0, ""),
    "summon_undead": (3, None, CUT_SUM, None, 0, ""),
    "summon_vex": (3, None, CUT_SUM, None, 0, ""),
    "summon_decoy": (3, None, CUT_SUM, None, 0, ""),
    "animate_block": (2, None, CUT_SUM, None, 0, "animates a block to fight for you: a summon"),
    "heal": (2, "holy", "repeats Iron's Heal (holy); healing is a fight spell", None, 0, "design call 2"),
    "invisibility": (2, "evocation", "repeats Iron's Invisibility (evocation)", None, 0, "design call 2"),
    "fell": (1, None, "repeats Dynamic Trees' whole-tree felling, the one felling system", None, 0, "design call 2"),
    "craft": (1, None, "a crafting grid anywhere skips the crafting stations (#20)", None, 0, "design call 2"),
    "infuse": (2, None, "applies brewed potions, which the pack doesn't make (Exile Core flasks, #63)", None, 0, "design call 2"),
}
GLYPH_REPLACED = {CUT_DMG: FIGHT, CUT_SUM: SUMMON}
GLYPH_REP_OTHER = {"heal": "Iron's Heal and Greater Heal (holy)", "invisibility": "Iron's Invisibility (evocation)",
                   "fell": "dynamictrees felling", "craft": "exile:workbench and the crafting stations (#20)",
                   "infuse": "Exile Core flasks (#63)"}


def glyph_item(name):
    return f"{AN}:{name}" if name in ("reset", "rewind", "wololo") else f"{AN}:glyph_{name}"


def glyph_recipe(name):
    return glyph_item(name).split(":")[1]


def glyph_act(name):
    tier, school, _, _, floor, _ = GLYPHS[name]
    return max(TIER_ACT[tier], SCHOOL_ACT.get(school, 0), floor)


# ---------------------------------------------------------------- the imbuement chamber's recipes, moved to the mana pool
# Botania's mana pool infuses one item; a catalyst block under the pool picks the element. Mana is 1/10 of the fixed
# rate (1 Source = 100 mana would make an essence 200,000 mana): design call 1.
POOL = {
    # file name: (input, catalyst block or None, mana, output id, replaces Ars recipe ids)
    "source_gem": (T("c:dusts/resonium"), None, 5000, f"{AN}:source_gem", ["imbuement_amethyst", "imbuement_lapis"]),
    "air_essence": (T("c:gems/source"), "minecraft:white_wool", 20000, f"{AN}:air_essence", ["imbuement_air_essence"]),
    "abjuration_essence": (T("c:gems/source"), "minecraft:calcite", 20000, f"{AN}:abjuration_essence", ["imbuement_abjuration_essence"]),
    "conjuration_essence": (T("c:gems/source"), "botania:conjuration_catalyst", 20000, f"{AN}:conjuration_essence", ["imbuement_conjuration_essence"]),
    "earth_essence": (T("c:gems/source"), "minecraft:rooted_dirt", 20000, f"{AN}:earth_essence", ["imbuement_earth_essence"]),
    "fire_essence": (T("c:gems/source"), "minecraft:magma_block", 20000, f"{AN}:fire_essence", ["imbuement_fire_essence"]),
    "manipulation_essence": (T("c:gems/source"), "botania:alchemy_catalyst", 20000, f"{AN}:manipulation_essence", ["imbuement_manipulation_essence"]),
    "water_essence": (T("c:gems/source"), "minecraft:packed_ice", 20000, f"{AN}:water_essence", ["imbuement_water_essence"]),
    # one item infused (was the apparatus with four source gems around seeds)
    "magebloom_crop": (I(f"{AN}:sourceberry_bush"), None, 2000, f"{AN}:magebloom_crop", ["magebloom_crop"]),
}

# ---------------------------------------------------------------- recipes switched off (Ars ids, path part)
OFF = [
    # imbuement chamber and its other recipes
    "imbuement_chamber", "imbuement_amethyst_block", "imbuement_amplify_arrow", "imbuement_pierce_arrow", "imbuement_split_arrow",
    # sourcelinks and relays
    "agronomic_sourcelink", "alchemical_sourcelink", "mycelial_sourcelink", "vitalic_sourcelink", "volcanic_sourcelink",
    "relay", "relay_collector", "relay_deposit", "relay_splitter", "relay_warp", "brazier_relay",
    # gear: robes, weapons, tools
    "arcanist_boots", "arcanist_hood", "arcanist_leggings", "arcanist_robes", "battlemage_boots", "battlemage_hood",
    "battlemage_leggings", "battlemage_robes", "sorcerer_boots", "sorcerer_hood", "sorcerer_leggings", "sorcerer_robes",
    "enchanters_fishing_rod", "enchanters_gauntlet", "enchanters_shield", "enchanters_sword", "spell_bow", "spell_crossbow",
    "wand", "first_armor_upgrade", "second_armor_upgrade", "alteration_table", "blank_thread",
    # number accessories and their bases
    "amulet_of_mana_boost", "amulet_of_mana_regen", "ring_of_greater_discount", "ring_of_lesser_discount", "dull_trinket",
    "mundane_belt", "belt_of_levitation", "belt_of_unstable_gifts", "summon_focus", "alchemists_crown", "void_jar",
    # potions (Exile Core owns alchemy)
    "potion_flask", "potion_flask_amplify", "potion_flask_extend_time", "fill_potion_flask_0", "fill_potion_flask_1",
    "fill_potion_flask_2", "potion_jar", "potion_jar_empty", "potion_melder", "potion_diffuser", "splash_flask_cannon",
    "lingering_flask_cannon",
    # workers and familiars cut
    # the Starbuncle came back as a road (#1137): its charm, the charm reset and the filter scrolls stay on
    "clear_starbuncle_shard", "starbuncle_shades", "starbuncle_plush",
    # the Wixie came back too (#1155): its charm, the charm reset and the witch's shards stay on; Exile Core stops it brewing
    "starbuncle_painting", "whirlisprig_charm", "clear_whirlisprig_charm", "wixie_hat",
    "dispel_entity/blaze_powder", "alakarkinos_charm", "clear_alakarkinos_charm",
    "clear_bookwyrm_charm", "storage_lectern", "repository", "repository_controller",
    "blue_sbed", "green_sbed", "orange_sbed", "purple_sbed", "red_sbed", "yellow_sbed",
    "alakarkinos/desert_pyramid", "alakarkinos/desert_well", "alakarkinos/ocean_ruins_cold", "alakarkinos/ocean_ruins_warm",
    "alakarkinos/trail_ruins_common", "alakarkinos/trail_ruins_rare",
    # XP, infinite and duplicate conversions
    "experience_gem", "greater_experience_gem", "budding_conversion/budding_amethyst", "reactive_1",
    "water_essence_to_bucket", "conjuration_essence_to_end_stone", "conjuration_essence_to_soul_sand",
    "fire_essence_to_magma_block", "fire_essence_to_charge", "manipulation_essence_to_andesite", "manipulation_essence_to_calcite",
    "manipulation_essence_to_deepslate", "manipulation_essence_to_diorite", "manipulation_essence_to_granite",
    "manipulation_essence_to_grass_block", "manipulation_essence_to_moss_block", "manipulation_essence_to_mycelium",
    "manipulation_essence_to_tuff",
    # warp portals and the pocket dimension
    "stable_warp_scroll", "reset_stable_warp_scroll", "planarium",
    # rituals that repeat a machine or a glyph, or break a rule
    # (burrowing and harvest came back as roads, #1137: rewritten below without vanilla tools)
    "ritual_binding", "ritual_challenge", "challenge_2", "ritual_disintegration", "ritual_flight", "ritual_overgrowth",
    # alternate recipes for the same output (rule 1)
    "novice_spellbook_alt", "moonfall_2", "sunrise_2", "wilden_summon_alt",
]
# recipes that only make or dye a cut item
OFF += [f"thread_{t}" for t in ("amethyst_golem", "chilling", "depths", "drygmy", "feather", "gliding", "heights", "high_step",
                                "immolation", "kindling", "life_drain", "magic_capacity", "repairing", "spellpower", "starbuncle",
                                "undying", "warding", "whirlisprig", "wixie")]
OFF += [f"dye_{g}_{p}" for g in ("arcanist", "battlemage", "sorcerer") for p in ("boots", "hood", "leggings", "robes")]
OFF += ["dye_enchanters_sword", "dye_spell_bow", "dye_spell_crossbow", "dye_wand"]
# recipe types switched off wholesale (every recipe of that type in the jar)
OFF_TYPES = {"ars_nouveau:enchantment": "Apothic Enchanting owns enchanting",
             "ars_nouveau:caster_tome": "caster tomes are cut (Iron's scrolls are the loot spells)",
             "ars_nouveau:crush": "crushing ore is Create's job (the Crush glyph only damages)"}

# ---------------------------------------------------------------- recipes rewritten (whole recipe)
def shaped(pattern, key, result, count=1):
    return {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern, "key": key,
            "result": {"id": result, "count": count}}


def shapeless(ings, result, count=1):
    return {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": ings,
            "result": {"id": result, "count": count}}


REWRITE = {
    # #1137: two rituals back as roads beside Create's drill and harvester; the cut vanilla tools become Tinkers parts (rule 6)
    "ritual_burrowing": shapeless([I(f"{AN}:green_archwood_log"), I("tconstruct:pick_head"), T("c:storage_blocks/coal")],
                                  f"{AN}:ritual_burrowing"),
    "ritual_harvest": shapeless([I(f"{AN}:green_archwood_log"), I(f"{AN}:earth_essence"), I("tconstruct:small_blade")],
                                f"{AN}:ritual_harvest"),
    # #1137: the Starbuncle's charm made at the apparatus (Act 4) from a source gem and gilding gold; wild spawns stay off.
    # Ars' own recipe (its shards and four gold) stays, so a fallen starbuncle's shards remake its charm.
    "starbuncle_charm_from_source": {"type": "ars_nouveau:enchanting_apparatus", "keepNbtOfReagent": False,
                                     "pedestalItems": [T("c:ingots/gold")] * 4, "reagent": T("c:gems/source"),
                                     "result": {"count": 1, "id": f"{AN}:starbuncle_charm"}, "sourceCost": 0},
    # #1155: the Wixie's charm without the emerald (rule 8) and the brewing stand (cut): it crafts, it doesn't brew
    # (Exile Core's WixieNoBrewMixin). Gold is gilding, as on the Starbuncle's charm; the crafting table is cut (#170), so
    # its pedestal takes a crafting stump.
    "wixie_charm": {"type": "ars_nouveau:enchanting_apparatus", "keepNbtOfReagent": False,
                    "pedestalItems": [T("minecraft:saplings"), T("c:ingots/gold"), T("exile_core:crafting_stumps")],
                    "reagent": I(f"{AN}:wixie_shards"), "result": {"count": 1, "id": f"{AN}:wixie_charm"}, "sourceCost": 0},
    # Act 3: the book, the scribe's table and the Source jar all need a source gem (Resonium in the pool)
    "novice_spell_book": shapeless([I("minecraft:book"), T("c:gems/source"), T("c:gems/source"), T("c:ingots/bronze"), T("c:ingots/bronze")],
                                   f"{AN}:novice_spell_book"),
    "scribes_table": shaped(["xxx", "ysy", "z z"], {"x": I(f"{AN}:archwood_slab"), "y": T("c:nuggets/gold"), "s": T("c:gems/source"),
                                                     "z": T("c:logs/archwood")}, f"{AN}:scribes_table"),
    "source_jar": shaped(["yyy", "xsx", "yyy"], {"x": T("c:glass_blocks"), "y": I(f"{AN}:archwood_slab"), "s": T("c:gems/source")},
                         f"{AN}:source_jar"),
    "amethyst_golem_charm": shaped(["ABA", "BSB", "ABA"], {"A": I("minecraft:amethyst_block"), "B": T("c:ingots/bronze"),
                                                            "S": T("c:gems/source")}, f"{AN}:amethyst_golem_charm"),
    # Act 4: the apparatus takes steel, not a diamond (Act 6)
    "enchanting_apparatus": shaped(["nsn", "gdg", "nsn"], {"d": T("c:ingots/steel"), "g": T("c:ingots/gold"), "n": T("c:nuggets/gold"),
                                                            "s": I(f"{AN}:sourcestone")}, f"{AN}:enchanting_apparatus"),
    # Act 5: the ritual brazier takes cobalt
    "ritual_brazier": shapeless([I(f"{AN}:arcane_pedestal"), T("c:storage_blocks/source"), T("c:ingots/cobalt"), T("c:ingots/cobalt"),
                                 T("c:ingots/cobalt")], f"{AN}:ritual_brazier"),
    # Act 7: a mob held in a jar is a mob farm in a box
    "mob_jar": shaped(["yyy", "xcx", "xxx"], {"x": T("c:glass_blocks"), "y": I(f"{AN}:archwood_slab"), "c": T("c:gems/certus_quartz")},
                      f"{AN}:mob_jar"),
    # Act 8: warp scrolls are an ender verb
    "warp_scroll": shapeless([T("irons_spellbooks:ender_focus"), T("c:ender_pearls"), T("c:gems/lapis"), T("c:gems/lapis"),
                              I(f"{AN}:blank_parchment")] + [T("c:gems/source")] * 4, f"{AN}:warp_scroll"),
    # Act 7: rituals that make something from nothing (animals, terrain, trees) or farm mobs
    "ritual_animal_summon": shapeless([I(f"{AN}:purple_archwood_log"), T("ars_nouveau:magic_shards"), T("ars_nouveau:magic_shards"),
                                       T("c:gems/certus_quartz"), I("minecraft:lapis_block")], f"{AN}:ritual_animal_summon"),
    "ritual_conjure_island_desert": shapeless([I(f"{AN}:red_archwood_log"), I("minecraft:sand"), ESS["earth"], T("c:gems/certus_quartz")],
                                              f"{AN}:ritual_conjure_island_desert"),
    "ritual_conjure_island_plains": shapeless([I(f"{AN}:green_archwood_log"), I("minecraft:grass_block"), ESS["earth"], T("c:gems/certus_quartz")],
                                              f"{AN}:ritual_conjure_island_plains"),
    "ritual_fertility": shapeless([I(f"{AN}:green_archwood_log"), I("minecraft:wheat"), I("minecraft:wheat"), I("minecraft:wheat"),
                                   I("minecraft:golden_apple"), T("c:gems/certus_quartz")], f"{AN}:ritual_fertility"),
    "ritual_forestation": shapeless([I(f"{AN}:green_archwood_log"), I(f"{AN}:mendosteen_pod"), ESS["earth"], T("c:gems/certus_quartz")],
                                    f"{AN}:ritual_forestation"),
    "ritual_containment": shapeless([I(f"{AN}:purple_archwood_log"), ESS["manipulation"], I("minecraft:glass_bottle"),
                                     I("minecraft:glass_bottle"), T("c:gems/certus_quartz")], f"{AN}:ritual_containment"),
}
# book upgrades (type ars_nouveau:book_upgrade): new ingredient lists, original kept otherwise
BOOK_UPGRADE = {
    "apprentice_book_upgrade": [I(f"{AN}:novice_spell_book"), T("c:obsidians"), T("c:ingots/gold"), T("c:ingots/gold"),
                                I("irons_spellbooks:rare_ink"), T("c:storage_blocks/source"), T("c:storage_blocks/source"),
                                I("minecraft:blaze_rod"), I("minecraft:blaze_rod")],
    "archmage_book_upgrade": [I(f"{AN}:apprentice_spell_book"), T("irons_spellbooks:ender_focus"), T("c:ingots/platinum"),
                              T("c:ingots/platinum"), T("c:ingots/platinum"), I("minecraft:nether_star"), I(f"{AN}:wilden_tribute"),
                              T("c:storage_blocks/source"), T("c:storage_blocks/source")],
}
# apparatus recipes edited in place: pedestal swaps, and a Source cost where the pack's differs from Ars' (pipes fill
# jars since #384, so spell writing and warp copying pay Ars' own costs again, #509)
APPARATUS_EDIT = {
    "drygmy_charm": {"swap": {"c:gems/source": T("c:gems/certus_quartz")}, "once": True},  # Act 7
}
