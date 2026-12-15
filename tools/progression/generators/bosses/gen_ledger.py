#!/usr/bin/env python3
# RETIRED (2026-11-29): L_Ender's Cataclysm left the pack and this generator still emits its rows.
# docs/progression/ledger/bosses.csv is the source now and is edited by hand; the Frontier bosses' rows
# (#181) are added there as their items land. Kept for reference only.
"""Bosses family ledger: docs/progression/ledger/bosses.csv (globs first, specific rows after: later rows win)."""
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
import csv, json, os, sys
if __name__ == "__main__" and "--force" not in sys.argv:
    sys.exit("gen_ledger.py is retired: edit docs/progression/ledger/bosses.csv directly (see the note at the top).")
REPO = _REPO
OUT = os.path.join(REPO, "docs/progression/ledger/bosses.csv")
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75, 11: 85}
BAND = {0: "1-50", 1: "50-120", 2: "120-200", 3: "200-280", 4: "280-360", 5: "360-450", 6: "450-550", 7: "550-650", 8: "650-750", 9: "750-850", 10: "850-950"}
rows = []
GEAR = "Tinkers + Apotheosis (gear family)"
def R(mod, item, name, kind, act, gate, change, mech="none", station="", skill="", level="", rb="", notes=""):
    if skill and not level and str(act).isdigit():
        level = LV[int(act)]
    rows.append(dict(mod=mod, item=item, name=name, kind=kind, act=act, gate=gate, station=station, skill=skill,
                     level=level, change=change, mechanism=mech, replaced_by=rb, notes=notes))

C = "cataclysm"
def c(i): return "cataclysm:" + i
# ---------------- Cataclysm: globs first
R(C, c("*"), "Cataclysm (anything not listed below)", "item", 5, "Act 5 boss structures", "keep", notes="catch-all; specific rows below win")
R(C, c("*_spawn_egg"), "Cataclysm spawn eggs", "item", 0, "creative only", "hide", "datapack", notes="no recipe; hidden from EMI")
R(C, c("music_disc_*"), "Cataclysm boss discs", "item", 5, "each boss's drop, its act", "keep", notes="trophies; the boss rows give the act")
R(C, c("*_blocking"), "shield blocking models", "item", 0, "technical", "hide", rb="")
R(C, c("*_throwing"), "thrown weapon models", "item", 0, "technical", "hide")
R(C, c("*_using"), "in-use weapon models", "item", 0, "technical", "hide")
R(C, c("*wall_head"), "wall heads", "block", 5, "placed form of a mob head", "keep")
R(C, c("*wall_skull"), "wall skulls", "block", 5, "placed form of a mob skull", "keep")
R(C, c("*azure_seastone*"), "Azure Seastone family (murals, curved, tiles, pillars)", "block", 6, "Lacrima from Scylla's sea (Act 6) and stone, at the Masonry table", "keep",
  station="exile:masonry_table", skill="construction", notes="decor family; stonecutter recipes stay (Masonry table later, #20)")
R(C, c("*frosted_stone_brick*"), "Frosted Stone Bricks family", "block", 0, "snow and stone bricks at the Masonry table", "keep", station="exile:masonry_table", skill="construction")
R(C, c("*obsidian*"), "Obsidian bricks, polished obsidian, pillars, fence", "block", 4, "obsidian (Act 4) at the Masonry table", "keep", station="exile:masonry_table", skill="construction")
R(C, c("*end_stone*"), "End stone pillar, polished and chiseled end stone", "block", 8, "End stone (Act 8) at the Masonry table", "keep", station="exile:masonry_table", skill="construction")
R(C, c("*purpur*"), "Purpur tiles, walls, pillars", "block", 8, "purpur (Act 8) at the Masonry table", "keep", station="exile:masonry_table", skill="construction")
R(C, c("chorus_*"), "Chorus wood (stem, planks, slab, stairs, fence, trapdoor)", "block", 8, "chorus fruit (Act 8) at the Carpentry bench", "keep", station="exile:carpentry_bench", skill="construction",
  notes="incomplete wood set (no door, sign, boat): logical completion gap for the decor family (#88)")
R(C, c("chiseled_stone_brick_pillar"), "Chiseled Stone Brick Pillar", "block", 0, "stone at the Masonry table", "keep", station="exile:masonry_table", skill="construction", notes="no twin: Chipped has no stone-brick pillar")
R(C, c("prismarine_brick_*"), "Prismarine brick fence and wall", "block", 3, "prismarine (Act 3) at the Masonry table", "keep", station="exile:masonry_table", skill="construction")
R(C, c("quartz_brick_wall"), "Quartz Brick Wall", "block", 4, "Nether quartz (Act 4) at the Masonry table", "keep", station="exile:masonry_table", skill="construction")
R(C, c("void_*"), "Void stone, void lantern, void crystal, void-infused bricks", "block", 8, "End structures (ruined citadel)", "keep", station="exile:masonry_table", skill="construction")
# Wave 3 consolidation: lone Cataclysm decor blocks merge into the fuller family elsewhere (block drops give the survivor)
for i, n, rb, why in [("blackstone_pillar", "Blackstone Pillar", "chipped:blackstone_pillar", "Chipped's pillar set (pillar, top, curly, fine, ornate)"),
                      ("end_stone_pillar", "End Stone Pillar", "chipped:end_stone_pillar", "Chipped's pillar set"),
                      ("obsidian_pillar", "Obsidian Pillar", "chipped:obsidian_pillar", "Chipped's pillar set"),
                      ("stone_pillar", "Stone Pillar", "chipped:stone_pillar", "Chipped's pillar set"),
                      ("polished_sandstone", "Polished Sandstone", "chipped:polished_sandstone", "Chipped's sandstone variants; structure-only here"),
                      ("stone_tiles", "Stone Tiles", "supplementaries:stone_tile", "same four-block set; Supplementaries' is in more recipes (bricks to tiles)"),
                      ("stone_tile_slab", "Stone Tile Slab", "supplementaries:stone_tile_slab", "as above"),
                      ("stone_tile_stairs", "Stone Tile Stairs", "supplementaries:stone_tile_stairs", "as above"),
                      ("stone_tile_wall", "Stone Tile Wall", "supplementaries:stone_tile_wall", "as above")]:
    R(C, c(i), n, "block", 0, "merged (wave 3)", "merge", "datapack", rb=rb, notes=why + "; recipes off; block drops give the survivor")
# structure-only blocks: exist for the structures, never offered
for i, n in [("altar_of_abyss", "Altar of Abyss"), ("altar_of_amethyst", "Altar of Amethyst"), ("altar_of_fire", "Altar of Fire"), ("altar_of_void", "Altar of Void"),
             ("cursed_tombstone", "Cursed Tombstone"), ("door_of_seal", "Door of Seal"), ("door_of_seal_part", "Door of Seal Part"), ("dungeon_block", "Dungeon Block"),
             ("goddess_statue", "Goddess Statue"), ("boss_respawner", "Boss Respawner"), ("spear_block", "spear block"), ("melting_netherrack", "melting netherrack"),
             ("sandstone_falling_trap", "Sandstone Falling Trap"), ("sandstone_ignite_trap", "Sandstone Ignite Trap"), ("sandstone_poison_dart_trap", "Sandstone Poison Dart Trap"),
             ("sandstone_spear_trap", "sandstone spear trap"), ("end_stone_teleport_trap_bricks", "End Stone Trap Block"), ("obsidian_explosion_trap_bricks", "Obsidian Trap Block"),
             ("purpur_void_rune_trap_block", "Purpur Trap Block"), ("pointed_icicle", "Pointed Icicle"), ("abyssal_egg", "Abyssal Egg")][:-1]:
    R(C, c(i), n, "block", 5, "found in its boss structure only", "hide", "datapack", notes="structure piece: altar, seal or trap; no recipe offered")
# ---------------- Cataclysm: gear (rule 6), one row each
GEARS = {
 "ancient_spear": "Ancient Spear", "astrape": "Astrape", "athame": "Athame", "azure_sea_shield": "Azure Sea Shield", "black_steel_axe": "Black Steel Axe",
 "black_steel_hoe": "Black Steel Hoe", "black_steel_pickaxe": "Black Steel Pickaxe", "black_steel_shovel": "Black Steel Shovel", "black_steel_sword": "Black Steel Sword",
 "black_steel_targe": "Black Steel Targe", "bloom_stone_pauldrons": "Bloom Stone Pauldrons", "bone_reptile_chestplate": "Bone Reptile Chestplate",
 "bone_reptile_helmet": "Bone Reptile Helmet", "brontes": "Brontes", "bulwark_of_the_flame": "Bulwark of the Flame", "ceraunus": "Ceraunus",
 "coral_bardiche": "Coral Bardiche", "coral_spear": "Coral Spear", "cursed_bow": "Cursed Bow", "cursium_boots": "Cursium Boots", "cursium_chestplate": "Cursium Chestplate",
 "cursium_helmet": "Cursium Helmet", "cursium_leggings": "Cursium Leggings", "emp": "EMP", "final_fractal": "Final Fractal", "gauntlet_of_bulwark": "Gauntlet of Bulwark",
 "gauntlet_of_guard": "Gauntlet of Guard", "gauntlet_of_maelstrom": "Gauntlet of Maelstrom", "ignitium_boots": "Ignitium Boots", "ignitium_chestplate": "Ignitium Chestplate",
 "ignitium_elytra_chestplate": "Ignitium Elytra Chestplate", "ignitium_helmet": "Ignitium Helmet", "ignitium_leggings": "Ignitium Leggings", "infernal_forge": "Infernal Forge",
 "khopesh": "Khopesh", "laser_gatling": "Laser Gatling", "meat_shredder": "Meat Shredder", "monstrous_helm": "Monstrous Helm", "soul_render": "Soul Render",
 "sturdy_boots": "Sturdy Boots", "the_annihilator": "The Annihilator", "the_immolator": "The Immolator", "the_incinerator": "The Incinerator", "tidal_claws": "Tidal Claws",
 "void_assault_shoulder_weapon": "Void Assault Shoulder Weapon", "void_core": "Void Core", "void_forge": "Void Forge", "wither_assault_shoulder_weapon": "Wither Assault Shoulder Weapon",
 "wrath_of_the_desert": "Wrath of the Desert", "zweiender": "Zweiender", "lionfish_spike": "Lionfish's Spike"}
IDEA = {"infernal_forge": "Tinkers modifier: Forgeblast (Netherite Monstrosity)", "gauntlet_of_guard": "Tinkers modifier: Gravity Punch (Ender Guardian)",
        "void_core": "Tinkers modifier: Void Rune (Ender Golem)", "tidal_claws": "Tinkers modifier: Tidal Hook (Leviathan)", "the_incinerator": "Tinkers material: Ignitium (Ignis)",
        "cursium_chestplate": "Tinkers material: Cursium (Maledictus)", "wither_assault_shoulder_weapon": "Tinkers material: Witherite (Harbinger)",
        "ceraunus": "Tinkers modifier: Stormcall (Scylla, Essence of the Storm)", "monstrous_helm": "Tinkers modifier: Horned (Monstrous Horn)"}
for i, n in GEARS.items():
    R(C, c(i), n, "item", "-", "removed: all gear is Tinkers", "cut", "datapack", rb=GEAR, notes=(IDEA.get(i, "") + "; recipe off, out of every loot table").lstrip("; "))
for i, n in [("cursium_upgrade_smithing_template", "Cursium Upgrade Smithing Template"), ("ignitium_upgrade_smithing_template", "Ignitium Upgrade Smithing Template")]:
    R(C, c(i), n, "item", "-", "removed: no smithing-table upgrades", "cut", "datapack", rb="Tinkers modifiers at the Forge (gear family)")
R(C, c("mechanical_fusion_anvil"), "Mechanical Fusion Anvil", "block", "-", "removed: it only fuses Cataclysm weapons", "cut", "datapack", rb="exile:forge (Tinkers stations)")
# ---------------- Cataclysm: materials and cores
MAT = [
 ("black_steel_ingot", "Black Steel Ingot", 5, "merge", "#c:ingots/steel", "draugr drops now give steel; materials family adds it to c:ingots/steel for Almost Unified"),
 ("black_steel_nugget", "Black Steel Nugget", 5, "merge", "#c:nuggets/steel", "as above"),
 ("black_steel_block", "Black Steel Block", 5, "merge", "#c:storage_blocks/steel", "as above"),
 ("ancient_metal_ingot", "Ancient Metal Ingot", 4, "merge", "#c:ingots/bronze", "koboleton and wadjet drops give bronze; materials family tags it"),
 ("ancient_metal_nugget", "Ancient Metal Nugget", 4, "merge", "#c:nuggets/bronze", "as above"),
 ("ancient_metal_block", "Block of Ancient Metal", 4, "merge", "#c:storage_blocks/bronze", "as above"),
]
for i, n, a, ch, rb, note in MAT:
    R(C, c(i), n, "item", a, "Cataclysm mob drop", ch, "datapack", rb=rb, notes=note)
R(C, c("black_steel_fence"), "Black Steel Fence", "block", 4, "steel (Act 4) at the Forge", "recipe", "datapack", station="exile:forge", skill="smithing", notes="now from c:ingots/steel and c:storage_blocks/steel")
R(C, c("black_steel_wall"), "Black Steel Wall", "block", 4, "steel blocks (Act 4) at the Forge", "recipe", "datapack", station="exile:forge", skill="smithing")
CORES = [
 ("monstrous_horn", "Monstrous Horn", 5, "Netherite Monstrosity's core (Soul Black Smith, Nether)", "opens the Act 5 Nether alloys: gear family makes it the Horned modifier and the manyullyn/hepatizon alloying catalyst"),
 ("lava_power_cell", "Lava Power Cell", 5, "Netherite Monstrosity drop", "Blazing heat without a blaze for one burner (request: fuel table)"),
 ("cursium_ingot", "Cursium Ingot", 5, "Maledictus's core (Frosted Prison, Hardlands)", "gear's Cursed modifier on existing metals"),
 ("cursium_block", "Block of Cursium", 5, "9 Cursium", ""),
 ("sandstorm_in_a_bottle", "Sandstorm in a Bottle", 5, "Ancient Remnant's core (Cursed Pyramid, Hardlands deserts)", "accessory (Curios); not gear"),
 ("remnant_skull", "Remnant's Skull", 5, "Ancient Remnant trophy", "decor trophy"),
 ("ignitium_ingot", "Ignitium Ingot", 6, "Ignis's core (Burning Arena, Nether)", "Tinkers material Ignitium; the Wither altar's summon needs it (request)"),
 ("ignitium_block", "Block of Ignitium", 6, "9 Ignitium", ""),
 ("essence_of_the_storm", "Essence of the Storm", 6, "Scylla's core (Acropolis, warm ocean)", "Stormcall modifier (gear) or the lightning school focus (magic)"),
 ("lacrima", "Lacrima", 6, "sea mobs around the Acropolis; Scylla", "Azure Seastone decor; Leviathan's summon"),
 ("witherite_ingot", "Witherite Ingot", 7, "The Harbinger's core (Ancient Factory, Reaches ring)", "gear's Withering modifier (R3: the AE2 controller keeps the Nether Star); the Eye of Abyss and the Abyssal Sacrifice"),
 ("witherite_block", "Block of Witherite", 7, "Harbinger drop", ""),
 ("abyssal_egg", "Abyssal Egg", 8, "The Leviathan's drop (Sunken City)", "hatches a baby Leviathan companion"),
 ("enderite_ingot", "Enderite Ingot", 8, "Ender Guardian's core (Ruined Citadel, outer End)", "Tinkers material Enderite (gear family)"),
 ("enderite_block", "Block of Enderite", 8, "9 Enderite", ""),
 ("void_shard", "Void Shard", 8, "Ender Golem and Ender Guardian drop", "Void Rune modifier ingredient (gear family)"),
 ("void_jaw", "Void Jaw", 8, "Endermaptera drop", "Void Scatter Arrow"),
 ("void_scatter_arrow", "Void Scatter Arrow", 8, "Void Jaw and spectral arrows", "ammunition, not a weapon"),
 ("chitin_claw", "Chitin Claw", 6, "Clawdian drop", ""),
 ("coral_chunk", "Coral Chunk", 6, "Coralssus drop; Coral Golem 1 in 4", "Leviathan's summon (the one coral route)"),
 ("dying_ember", "Dying Ember", 5, "Ignited Berserker drop (Nether)", "four make Burning Ashes"),
 ("burning_ashes", "Burning Ashes", 5, "four Dying Embers", "Ignis's summon at the Altar of Fire"),
 ("koboleton_bone", "Koboleton Bone", 1, "Koboleton drop (savanna, desert, badlands)", "bone meal"),
 ("kobolediator_skull", "Kobolediator Skull", 5, "Kobolediator drop", "decor trophy"),
 ("strange_key", "Strange Key", 5, "Aptrgangr drop", "opens the Frosted Prison's vault"),
 ("monstrous_eye", "Eye of Monstrous", 5, "ender eye, blackstone, lava and Scorchsteel (Act 4 core material)", "locator for the Soul Black Smith"),
 ("desert_eye", "Eye of Desert", 5, "ender eye, desert bits, gold and steel", "locator for the Cursed Pyramid"),
 ("cursed_eye", "Eye of Curse", 5, "ender eye, bone, phantom membrane and steel", "locator for the Frosted Prison"),
 ("flame_eye", "Eye of Flame", 6, "ender eye, blaze powder, netherite scrap, soul sand (Act 5)", "locator for the Burning Arena"),
 ("storm_eye", "Eye of Storm", 6, "ender eye, prismarine, lightning rod and cobalt (Act 5)", "locator for the Acropolis"),
 ("mech_eye", "Eye of Mech", 7, "ender eye, redstone blocks and echo shards (the Warden's act)", "locator for the Ancient Factory"),
 ("abyss_eye", "Eye of Abyss", 8, "ender eye, obsidian and Witherite (the Harbinger's core)", "locator for the Sunken City"),
 ("void_eye", "Eye of Void", 8, "ender eye and End blocks", "locator for the Ruined Citadel"),
 ("abyssal_sacrifice", "Abyssal Sacrifice", 8, "Lacrima, coral, platinum, Witherite, diamond and gold blocks", "the Leviathan's summon"),
 ("netherite_effigy", "Netherite Effigy", 5, "Netherite Ministrosity drop or crafted (netherite, totem)", "the Ministrosity companion"),
 ("netherite_ministrosity_bucket", "Bucket of Netherite Ministrosity", 5, "captured companion", ""),
 ("the_baby_leviathan_bucket", "Bucket of the Baby Leviathan", 8, "captured companion", ""),
 ("modern_remnant_bucket", "Bucket of Modern Remnant", 5, "captured companion", ""),
 ("amethyst_crab_meat", "Amethyst Crab Meat", 2, "Amethyst Crab (lush caves)", "food: food family gives it a row in the food table"),
 ("blessed_amethyst_crab_meat", "Blessed Amethyst Crab Meat", 2, "crab meat blessed at the Altar of Amethyst", "food"),
 ("amethyst_crab_shell", "Amethyst Crab Shell", 2, "Amethyst Crab drop", "its armor recipe is cut; no Tinkers material (gear: amethyst bronze covers it); an alchemy ingredient"),
 ("lionfish", "Lionfish", 3, "Lionfish (warm ocean)", "fish: food and fishing families"),
]
for i, n, a, gate, note in CORES:
    ch = "recipe" if i in ("monstrous_eye", "desert_eye", "cursed_eye", "storm_eye", "mech_eye", "abyss_eye", "abyssal_sacrifice", "netherite_effigy") else "keep"
    R(C, c(i), n, "item", a, gate, ch, "datapack" if ch != "keep" else "none", notes=note)
# Wave 3 coral fold: one route to the Leviathan's summon (abyssal_sacrifice2, Coral Chunk); the crystallized route is off
R(C, c("crystallized_coral"), "Crystallized Coral", "item", 6, "merged (wave 3)", "merge", "datapack", rb="cataclysm:coral_chunk",
  notes="its 4-fragment recipe now makes a Coral Chunk; old Crystallized Coral converts 1:1")
R(C, c("crystallized_coral_fragments"), "Crystallized Coral Fragments", "item", 6, "merged (wave 3)", "merge", "datapack", rb="cataclysm:coral_chunk",
  notes="Coral Golem now drops a Coral Chunk 1 time in 4 (looting raises it); old fragments: 4 make a chunk")
ACCS = [("belt_of_beginner", "Belt of Beginner", 1, "iron and leather at the Loom", "recipe"), ("sticky_gloves", "Sticky Gloves", 1, "leather, hide, slime, string at the Loom", "keep"),
        ("blazing_grips", "Blazing Grips", 6, "Ignitium at the Forge", "keep"), ("berserker_soul_amulet", "Berserker Soul Amulet", 5, "Frosted Prison loot", "keep"),
        ("ring_of_grudged", "Ring of Grudged", 5, "Frosted Prison loot", "keep"), ("chain_of_soul_binding", "Chain of Soul Binding", 5, "Cataclysm structure loot", "keep"),
        ("vitality_ankh", "Vitality Ankh", 5, "Cursed Pyramid loot", "keep"), ("necklace_of_the_desert", "Necklace of the desert", 5, "Cursed Pyramid archaeology", "keep"),
        ("unbreakable_skull", "Unbreakable Skull", 5, "Cursed Pyramid loot", "keep"), ("belt_of_monstrosity", "belt of monstrosity", 5, "unused in 3.33", "hide")]
for i, n, a, gate, ch in ACCS:
    R(C, c(i), n, "item", a, gate, ch, "datapack" if ch != "keep" else "none", station="exile:loom" if a == 1 else "", skill="tailoring" if a == 1 else "",
      notes="accessory in a Curios slot (allowed by the gear rule); Exile Core counts it against the act's slot limit (#19)")
for i in ("aptrgangr_head", "draugr_head"):
    R(C, c(i), i.replace("_", " ").title(), "block", 5, "Frosted Prison mob trophy", "keep")
R(C, c("music_disc_the_cataclysmfarer"), "Music Disc (The Cataclysmfarer)", "item", 5, "Cataclysm loot", "keep")
# ---------------- Cataclysm: bosses and mobs
CB = [
 ("netherite_monstrosity", "Netherite Monstrosity", "boss", 5, "Soul Black Smith (Nether)", "Eye of Monstrous finds it; it wakes when approached",
  "Monstrous Horn, Lava Power Cell, netherite scrap: the Act 5 Nether alloys"),
 ("ancient_remnant", "Ancient Remnant", "boss", 5, "Cursed Pyramid (Hardlands deserts)", "Eye of Desert finds it; wakes in its tomb",
  "Sandstorm in a Bottle, cobalt: Act 5 accessory and Tinkers tier"),
 ("maledictus", "Maledictus", "boss", 5, "Frosted Prison (Hardlands snow)", "Eye of Curse finds it; Cursed Tombstone calls it",
  "Cursium: the Cursed modifier (gear)"),
 ("ignis", "Ignis", "boss", 6, "Burning Arena (Nether)", "Eye of Flame finds it; Burning Ashes on the Altar of Fire",
  "Ignitium: the Wither altar's summon (Act 7) and a Tinkers material"),
 ("scylla", "Scylla", "boss", 6, "Acropolis (warm ocean, Hardlands ring once structures follow rings)", "Eye of Storm finds it",
  "Essence of the Storm: Stormcall modifier / lightning focus"),
 ("the_harbinger", "The Harbinger", "boss", 7, "Ancient Factory (under the Reaches ring)", "Eye of Mech finds it; wake it at its dais (verify on the tour)",
  "Witherite: the Withering modifier (gear) and the Leviathan's eye and summon (Act 8)"),
 ("the_leviathan", "The Leviathan", "boss", 8, "Sunken City (deep ocean, needs the ring rule for structures)", "Eye of Abyss finds it; Abyssal Sacrifice on the Altar of Abyss",
  "Abyssal Egg, Lacrima: Hardmode sea tier"),
 ("ender_guardian", "Ender Guardian", "boss", 8, "Ruined Citadel (outer End)", "Eye of Void finds it",
  "Enderite: Tinkers material, Hardmode"),
 ("ender_golem", "Ender Golem", "miniboss", 8, "Ruined Citadel", "guards the citadel", "Void Shards"),
 ("netherite_ministrosity", "Netherite Ministrosity", "mob", 5, "companion", "from a Netherite Effigy", "companion"),
 ("kobolediator", "Kobolediator", "miniboss", 5, "Cursed Pyramid surroundings", "desert camps", "bronze (merged ancient metal), skull"),
 ("wadjet", "Wadjet", "miniboss", 5, "Cursed Pyramid", "pyramid guard", "bronze"),
 ("aptrgangr", "Aptrgangr", "miniboss", 5, "Frosted Prison", "prison warden", "Strange Key, steel"),
 ("coralssus", "Coralssus", "miniboss", 6, "Acropolis", "sea guard", "Coral Chunk"),
 ("the_prowler", "The Prowler", "miniboss", 7, "Ancient Factory", "factory guard", "redstone, iron"),
 ("the_watcher", "The Watcher", "mob", 7, "Ancient Factory", "factory drones", "redstone, iron"),
 ("ignited_revenant", "Ignited Revenant", "mob", 5, "Nether (Burning Arena)", "", "Burning Ashes"),
 ("ignited_berserker", "Ignited Berserker", "mob", 5, "Nether wastes", "", "Dying Ember"),
 ("draugr", "Draugr", "mob", 5, "Frosted Prison set", "", "steel nuggets"), ("elite_draugr", "Elite Draugr", "mob", 5, "Frosted Prison set", "", "steel"),
 ("royal_draugr", "Royal Draugr", "mob", 5, "Frosted Prison set", "", "steel"),
 ("koboleton", "Koboleton", "mob", 1, "savanna, desert, badlands spawns", "", "Koboleton Bone, beads from the kill hook (ancient metal removed: too early)"),
 ("deepling", "Deepling", "mob", 3, "deep ocean (ring-agnostic)", "", "nautilus shell"), ("deepling_angler", "Deepling Angler", "mob", 3, "deep ocean", "", "nautilus shell"),
 ("deepling_brute", "Deepling Brute", "mob", 3, "deep ocean", "", "nautilus shell"), ("deepling_priest", "Deepling Priest", "mob", 3, "deep ocean", "", "Lacrima (was the Athame)"),
 ("deepling_warlock", "Deepling Warlock", "mob", 3, "deep ocean", "", "Lacrima (was the Athame)"),
 ("coral_golem", "Coral Golem", "mob", 6, "deep ocean", "", "coral fragments"), ("amethyst_crab", "Amethyst Crab", "mob", 2, "lush caves", "", "crab meat and shell"),
 ("lionfish", "Lionfish", "mob", 3, "warm ocean", "", "lionfish"), ("cindaria", "Cindaria", "mob", 6, "Acropolis", "", "Lacrima"),
 ("clawdian", "Clawdian", "mob", 6, "Acropolis", "", "Chitin Claw"), ("hippocamtus", "Hippocamtus", "mob", 6, "Acropolis", "", "Lacrima"),
 ("symbiocto", "Symbiocto", "mob", 6, "Acropolis", "", "Lacrima"), ("urchinkin", "Urchinkin", "mob", 6, "Acropolis", "", "Lacrima"),
 ("drowned_host", "Drowned Host", "mob", 6, "Acropolis", "", "Lacrima"), ("endermaptera", "Endermaptera", "mob", 8, "End", "", "Void Jaw"),
 ("modern_remnant", "Modern Remnant", "mob", 5, "companion", "", "skull"), ("the_baby_leviathan", "The Baby Leviathan", "mob", 8, "companion from the Abyssal Egg", "", ""),
 ("nameless_sorcerer", "Nameless Sorcerer", "mob", 5, "Cataclysm structures", "", ""), ("onyx", "Onyx", "mob", 5, "Cataclysm structures", "", ""),
]
for i, n, k, a, where, gate, drop in CB:
    R(C, "mob:" + c(i), n, k, a, (gate + "; " if gate else "") + where + "; level band " + BAND[a], "loot" if k in ("boss", "miniboss") or i.startswith(("deepling_p", "deepling_w", "kobol", "draugr", "elite", "royal")) else "keep",
      "datapack", notes="drops: " + drop if drop else "")
STRUCT = [("ruined_citadel", 8, "outer End (Nullscape)"), ("soul_black_smith", 5, "Nether"), ("burning_arena", 6, "Nether"), ("ancient_factory", 7, "Reaches ring (biome tag rewritten)"),
          ("sunken_city", 8, "deep ocean: ring-agnostic until the ring rule covers structures"), ("cursed_pyramid", 5, "Hardlands deserts (biome tag rewritten)"),
          ("desert_occupied_village", 5, "with the Cursed Pyramid"), ("desert_site", 5, "with the Cursed Pyramid"), ("desert_temple", 5, "with the Cursed Pyramid"),
          ("frosted_prison", 5, "Hardlands snow"), ("abandoned_spire", 5, "Hardlands snow"), ("abandoned_temple", 5, "Hardlands snow"), ("abandoned_village", 5, "Hardlands snow"),
          ("acropolis", 6, "warm ocean: ring-agnostic until the ring rule covers structures"), ("amethyst_nest", 2, "lush caves (ring-agnostic)")]
for i, a, where in STRUCT:
    R(C, "structure:" + c(i), i.replace("_", " ").title(), "structure", a, where, "worldgen" if "rewritten" in where else "keep", "datapack" if "rewritten" in where else "none")
R(C, "loot:" + c("chests/*"), "Cataclysm chests", "loot", 5, "per structure: Act 5 (prison, pyramid), 6 (acropolis), 2 (amethyst nest)", "loot", "datapack",
  notes="no vanilla or Cataclysm gear, emeralds to coins, out-of-act items to the act's materials")
R(C, "loot:" + c("entities/*"), "Cataclysm mob and boss drops", "loot", 5, "per mob (rows above)", "loot", "datapack", notes="bosses drop their core and coins; gear removed")
R(C, "loot:" + c("archaeology/*"), "Cursed Pyramid archaeology", "loot", 5, "Hardlands deserts", "loot", "datapack")
R(C, "mechanic:cataclysm_weapon_fusion", "Weapon fusion at the Mechanical Fusion Anvil", "mechanic", "-", "removed with the gear", "cut", "datapack", rb="Tinkers modifiers (gear family)")

# ---------------- Mowzie's Mobs
M = "mowziesmobs"
def m(i): return "mowziesmobs:" + i
R(M, m("*"), "Mowzie's Mobs (anything not listed)", "item", 5, "Act 5 boss structures", "keep", notes="catch-all")
R(M, m("*_spawn_egg"), "Mowzie's spawn eggs", "item", 0, "creative only", "hide", "datapack")
R(M, m("*_in_hand"), "in-hand models", "item", 0, "technical", "hide")
R(M, m("*_frame"), "mask display frames", "item", 0, "technical", "hide")
for i, n in [("logo", "logo"), ("mob_remover", "Mob Remover"), ("grant_suns_blessing", "Receive Sun's Blessing"), ("sunblock_staff", "sunblock staff"), ("frostmaw_plushie", "frostmaw plushie"),
             ("elokosa_paw", "elokosa paw"), ("elokosa_paw_closed", "elokosa paw closed"), ("elokosa_paw_new_closed", "elokosa paw"), ("blowgun_using", "blowgun model"), ("gong_part", "gong part"), ("umvuthana_mask", "umvuthana mask base")]:
    R(M, m(i), n, "item", 0, "technical or creative", "hide", "datapack")
MG = {"blowgun": "Blowgun", "dart": "Dart", "spear": "Spear", "naga_fang_dagger": "Naga Fang Dagger", "wrought_axe": "Axe of a Thousand Metals", "wrought_helmet": "Wrought Helm",
      "sol_visage": "Sol Visage", "earthrend_gauntlet": "Earthrend Gauntlet", "sculptor_staff": "Geomancer Staff", "geomancer_beads": "Geomancer Beads", "geomancer_belt": "Geomancer Belt",
      "geomancer_robe": "Geomancer Robe", "geomancer_sandals": "Geomancer Sandals", "ice_crystal": "Ice Crystal", "sand_rake": "Sand Rake",
      "umvuthana_mask_bliss": "Mask of Bliss", "umvuthana_mask_faith": "Mask of Faith", "umvuthana_mask_fear": "Mask of Fear", "umvuthana_mask_fury": "Mask of Fury",
      "umvuthana_mask_misery": "Mask of Misery", "umvuthana_mask_rage": "Mask of Rage"}
MIDEA = {"wrought_axe": "Tinkers modifier: Thousand Metals (sweeping slam)", "sol_visage": "Tinkers modifier: Solar Flare; Sun's Blessing stays as Umvuthi's coin trade",
         "earthrend_gauntlet": "Tinkers modifier: Earthrend (pull)", "sculptor_staff": "Iron's Spells earth focus (magic family)", "ice_crystal": "Tinkers modifier: Frostbreath",
         "naga_fang_dagger": "Tinkers modifier: Venom (Naga Fang)", "umvuthana_mask_fury": "Tinkers armor modifier: Rallying (followers)", "sand_rake": "Chipped sand variants (decor family)"}
for i, n in MG.items():
    R(M, m(i), n, "item", "-", "removed: all gear is Tinkers", "cut", "datapack", rb=GEAR if i != "sand_rake" else "Chipped sand variants (decor family)",
      notes=(MIDEA.get(i, "") + "; recipe off, out of every loot table").lstrip("; "))
MI = [("naga_fang", "Naga Fang", 3, "Naga (coastal cliffs)", "keep", "Venom modifier ingredient (gear family)"),
      ("bluff_rod", "Bluff Rod", 5, "Bluff (around the Monastery)", "keep", "the Sculptor's trade"),
      ("captured_grottol", "Captured Grottol", 1, "a Grottol caught in a minecart", "keep", "its smelt-to-diamond recipes are off (diamond is Act 6)"),
      ("foliaath_seed", "Foliaath Seed", 3, "Foliaath (jungle)", "keep", "plants a Foliaath guard"),
      ("glowing_jelly", "Luminous Jelly", 1, "Lantern (dark forest)", "keep", "food: food family row"),
      ("elokosa_paw_new", "Paw of the New Moon", 3, "Elokosa (jungle)", "keep", "accessory charm, moon phases"),
      ("elokosa_paw_crescent", "Paw of the Crescent Moon", 3, "Elokosa", "keep", "accessory"), ("elokosa_paw_half", "Paw of the Half Moon", 3, "Elokosa", "keep", "accessory"),
      ("elokosa_paw_gibbous", "Paw of the Gibbous Moon", 3, "Elokosa", "keep", "accessory"), ("elokosa_paw_full", "Paw of the Full Moon", 3, "Elokosa", "keep", "accessory"),
      ("music_disc_petiole", "Music Disc (Petiole)", 5, "Frostmaw drop", "keep", ""),
      ("clawed_log", "Clawed Log", 3, "Umvuthana groves", "keep", "jungle planks, charcoal"),
      ("painted_acacia", "Painted Acacia Wood", 0, "acacia planks and dyes at the Carpentry bench", "keep", ""),
      ("painted_acacia_slab", "Painted Acacia Wood Slab", 0, "Painted Acacia", "keep", ""),
      ("thatch_block", "Thatch", 0, "Umvuthana groves only", "merge", "one thatch: Quark's; recipe off, the block drops quark:thatch"),
      ("raked_sand", "Raked Sand", 5, "found in Monasteries; the Sand Rake is cut", "hide", "structure decor"),
      ("red_raked_sand", "Red Raked Sand", 5, "found in Monasteries", "hide", "structure decor"),
      ("gong", "Gong", 5, "Umvuthana groves", "hide", "structure piece (calls the grove)"),
      ("grottol", "Grottol", 1, "creative", "hide", "")]
for i, n, a, gate, ch, note in MI:
    R(M, m(i), n, "item", a, gate, ch, "datapack" if ch != "keep" else "none", rb="quark:thatch" if ch == "merge" else "",
      station="exile:carpentry_bench" if i in ("painted_acacia", "painted_acacia_slab", "thatch_block") else "", skill="construction" if i in ("painted_acacia", "painted_acacia_slab", "thatch_block") else "", notes=note)
MB = [("ferrous_wroughtnaut", "Ferrous Wroughtnaut", "miniboss", 4, "Wrought Chamber, under the Frontier and Hardlands rings", "wakes when its chamber is entered", "steel and iron, 6-10 topaz beads (core: hook)"),
      ("frostmaw", "Frostmaw", "boss", 5, "sleeps in the Hardlands ring's open snow", "wake it", "cobalt, blue ice, 8-14 sapphire beads, disc (core: hook)"),
      ("umvuthi", "Umvuthi, the Sunbird", "boss", 5, "Umvuthana Grove, Hardlands savannas", "enter the grove; or trade 7 sapphire beads for the Sun's Blessing", "gold, cobalt, 8-14 sapphire beads (core: hook)"),
      ("sculptor", "Tongbi, the Sculptor", "boss", 5, "Monastery on the Hardlands peaks", "bring a Bluff Rod and climb his trial", "cobalt, amethyst, 8-14 sapphire beads (core: hook)"),
      ("naga", "Naga", "miniboss", 3, "coastal cliffs (ring-agnostic)", "", "Naga Fang"), ("foliaath", "Foliaath", "mob", 3, "jungle", "", "seed"),
      ("grottol", "Grottol", "mob", 1, "caves", "", "raw iron (was a diamond)"), ("lantern", "Lantern", "mob", 1, "dark forest", "", "Luminous Jelly"),
      ("umvuthana", "Umvuthana", "mob", 5, "Umvuthana Grove", "", "feathers, beads from the kill hook (CoinDrops, #3487) (masks cut)"), ("umvuthana_raptor", "Umvuthana Raptor", "mob", 5, "grove", "", ""),
      ("umvuthana_crane", "Umvuthana Crane", "mob", 5, "grove", "", ""), ("bluff", "Bluff", "mob", 5, "Monastery", "", "Bluff Rod"),
      ("elokosa", "Elokosa", "mob", 3, "jungle", "", "moon paws"), ("elokosa_howler", "Elokosa Howler", "mob", 3, "jungle", "", "")]
for i, n, k, a, where, gate, drop in MB:
    R(M, "mob:" + m(i), n, k, a, (gate + "; " if gate else "") + where + "; level band " + BAND[a], "loot" if k != "mob" or i in ("grottol", "umvuthana") else "keep", "datapack",
      notes="drops: " + drop)
for i, a, where in [("wrought_chamber", 4, "Frontier and Hardlands rings (config whitelist)"), ("frostmaw_spawn", 5, "Hardlands snow"), ("umvuthana_grove", 5, "Hardlands savannas"),
                    ("monastery", 5, "Hardlands peaks")]:
    R(M, "structure:" + m(i), i.replace("_", " ").title(), "structure", a, where, "worldgen", "config")
R(M, "loot:" + m("*"), "Mowzie's chests and drops", "loot", 5, "per boss and mob", "loot", "datapack", notes="gear and masks removed; bosses drop act materials and coins")
R(M, "mechanic:suns_blessing", "The Sun's Blessing (Umvuthi's trade)", "mechanic", 5, "7 sapphire beads to Umvuthi", "config", "config", notes="a verb (solar beam), not gear: it stays")

# ---------------- the world mods (no items): structures, loot and mechanics
W = [
 ("incendium", "dimension:minecraft:the_nether", "The reworked Nether (Incendium biomes)", "dimension", 4, "the Descent under the Sunken Foundry (Act 4); Nether portals off", "keep", "none", "", "world generation owns terrain (#41)"),
 ("incendium", "structure:incendium:piglin_village", "Piglin village (crimson village)", "structure", 4, "Nether", "keep", "none", "", ""),
 ("incendium", "structure:incendium:pipeline", "Pipeline", "structure", 4, "Nether", "keep", "none", "", ""),
 ("incendium", "structure:incendium:quartz_kitchen", "Quartz Kitchen", "structure", 4, "Nether, quartz flats", "keep", "none", "", ""),
 ("incendium", "structure:incendium:abandoned_tower", "Abandoned tower", "structure", 4, "Nether", "keep", "none", "", ""),
 ("incendium", "structure:incendium:ruined_lab", "Ruined Lab", "structure", 5, "Nether", "keep", "none", "", ""),
 ("incendium", "structure:incendium:nether_reactor", "Nether Reactor", "structure", 5, "Nether", "keep", "none", "", ""),
 ("incendium", "structure:incendium:sanctum", "Sanctum", "structure", 5, "Nether", "keep", "none", "", ""),
 ("incendium", "structure:incendium:infernal_altar", "Infernal Altar", "structure", 5, "Nether", "keep", "none", "", ""),
 ("incendium", "structure:incendium:forbidden_castle", "Forbidden Castle", "structure", 6, "Nether; the Hovering Inferno's keep", "keep", "none", "", "check against the lore on the Nether tour (#41)"),
 ("incendium", "mob:incendium:hovering_inferno", "The Hovering Inferno", "miniboss", 6, "Forbidden Castle; level band 450-550", "loot", "datapack", "", "its artifact drops (named vanilla gear) become Act 5 materials"),
 ("incendium", "loot:incendium:artifact/*", "Incendium artifacts", "loot", 5, "named vanilla weapons, tools, armor, elytra", "loot", "datapack", "", "every gear artifact replaced by cobalt, netherite scrap or steel; potions, banners and the scroll stay"),
 ("incendium", "loot:incendium:*", "Incendium chests, barrels and mob drops", "loot", 4, "Act 4 (villages, pipeline, kitchens), Act 5 (labs, reactor, sanctum, castle, treasure)", "loot", "datapack", "", "armor-stand tables emptied"),
 ("incendium", "recipe:incendium:upgrade_elytra", "Elytra upgrade", "recipe", "-", "removed", "cut", "datapack", "Exile Tinkers wings (gear family)", ""),
 ("incendium", "mechanic:incendium_vanilla_overrides", "Incendium's minecraft: overrides (Wither, ghast and log loot; redstone recipes)", "mechanic", 4, "vanilla family's files", "hook", "datapack", "vanilla family overrides", "the Wither's loot drops a named netherite sword: the vanilla family's minecraft:entities/wither must replace it"),
 ("incendium", "incendium:biome/*", "Incendium biome names (lang ids)", "mechanic", 4, "the reworked Nether", "keep", "none", "", "names only; not items"),
 ("create_ltab", "create_ltab:*_map", "LTAB treasure maps (named vanilla maps)", "item", 1, "LTAB loot", "keep", "none", "", "names only: they point to LTAB structures; the Ledger map takes over later (#51)"),
 ("create_ltab", "create_ltab:potion_of_luck*", "LTAB Luck IV potion names", "item", 2, "the LTAB mixing recipe", "hook", "datapack", "alchemy flasks (magic/vanilla family)", "goes with recipe:create:potion_of_luck1"),
 ("amplified_nether", "dimension:amplified_nether", "A 256-high Nether", "dimension", 4, "with Incendium", "keep", "none", "", "world generation (#41)"),
 ("nullscape", "dimension:minecraft:the_end", "The outer End (Nullscape)", "dimension", 8, "the Ender Dragon (Act 8)", "keep", "none", "", "world generation"),
 ("nullscape", "structure:nullscape:dragon_skeleton", "Dragon skeleton", "structure", 8, "outer End", "keep", "none", "", "no loot"),
 ("nullscape", "structure:nullscape:rift", "Rift", "structure", 8, "outer End", "keep", "none", "", "no loot"),
 ("terralith", "mechanic:terralith_biomes", "Terralith biomes", "mechanic", 0, "the act rings (world generation)", "keep", "none", "", "ring review in families/bosses.md"),
 ("terralith", "structure:terralith:*", "Terralith structures (mage towers, fortified villages, spires, outposts...)", "structure", "-", "off by config", "cut", "config", "artificer ruins and Commons villages (world generation, #43, #44)", "#40: they clash with the lore"),
 ("terralith", "loot:terralith:*", "Terralith structure loot", "loot", "-", "unused with its structures off", "cut", "config", "the act loot of the structures that replace them", ""),
 ("terralith", "recipe:terralith:*", "Terralith's alternate redstone recipes", "recipe", "-", "removed", "cut", "datapack", "wiring (#22) and vanilla's recipes", ""),
 ("tectonic", "mechanic:tectonic_terrain", "Tectonic terrain", "mechanic", 0, "world generation", "keep", "none", "", "no content; world generation owns its config"),
 ("lithostitched", "mechanic:lithostitched", "Lithostitched worldgen library", "mechanic", 0, "library", "keep", "none", "", "no content"),
 ("create_ltab", "structure:create_ltab:*", "Let The Adventure Begin structures", "structure", 0, "Create ruins in the Wake to Frontier rings", "keep", "none", "", "world generation picks which stay (#40)"),
 ("create_ltab", "loot:create_ltab:*", "LTAB loot", "loot", 0, "Act 0 (basic), 1 (rare, snow, water), 2 (legend, pillage), 3 (desert), 4 (Nether)", "loot", "datapack", "", "trims, enchanted books and emeralds gone; Create parts stay"),
 ("create_ltab", "recipe:create:potion_of_luck1", "LTAB Luck IV potion (create:mixing)", "recipe", 2, "in create's namespace", "hook", "datapack", "alchemy flasks (magic/vanilla family)", "request: create-core family removes it (Luck IV inflates loot)"),
 ("lootr", "lootr:*", "Lootr chests, barrels, shulkers, pots, suspicious blocks", "block", 0, "replace generated containers", "hide", "datapack", "", "per-player loot: friends never race for a chest; not craftable"),
 ("lootr", "lootr:trophy", "Lootr trophy", "item", 0, "opening many Lootr chests", "keep", "none", "", ""),
 ("lootr", "mechanic:lootr_per_player_loot", "Per-player loot", "mechanic", 0, "every loot chest", "keep", "none", "", "team_loot off: each player rolls their own"),
 ("lootr", "loot:lootr:chests/elytra", "End-ship elytra frame", "loot", 8, "End city ships", "loot", "datapack", "", "elytra cut: platinum, shulker shell, membranes; wing membrane hook (Exile Tinkers)"),
 ("immersive_portals_core", "immersive_portals:*", "Immersive Portals items (wand, command stick, helper)", "item", "-", "creative and admin tools", "cut", "config", "the Descent doorway only (#48)", "portal wand off in survival"),
 ("immersive_portals_core", "immersive_portals:nether_portal_block", "Immersive nether portal block", "block", "-", "Nether portals are off", "cut", "config", "the Descent (Frontier)", ""),
 ("immersive_portals_core", "mechanic:descent_doorway", "See-through Descent doorway", "mechanic", 4, "the Keeper falls (Act 4)", "hook", "fork", "", "#48 (Frontier); config keeps vanilla portal modes, no mirrors, no datapack portals; boot conflict with Sable #107"),
]
for mod, item, n, k, a, gate, ch, mech, rb, note in W:
    R(mod, item, n, k, a, gate, ch, mech, rb=rb, notes=note)
YUNG = [
 ("betterdungeons", 1, "Dungeons (skeleton, zombie, spider, small) under every ring", "loot capped at Act 1; spawners stay (Core: unattended kills drop basic loot only)"),
 ("bettermineshafts", 1, "Mineshafts under every ring", "uses vanilla's mineshaft table (vanilla family); ore deposits off by config"),
 ("betterstrongholds", 4, "Strongholds, the way to the End", "Act 4 like vanilla's stronghold tables in the same structure (vanilla design call 7); armour stands empty, frames hold no weapons"),
 ("betterdeserttemples", 3, "Desert temples, Frontier ring", "armour stands empty"),
 ("betterjungletemples", 3, "Jungle temples, Frontier ring", ""),
 ("betterwitchhuts", 1, "Witch huts, Settling ring swamps", ""),
 ("betteroceanmonuments", 5, "Ocean monuments, deep ocean (min ring Hardlands, ring edit)", "the Elder Guardian is an Act 5 Overworld boss (vehicles' turret capacitors), guardians its adds; chest loot stays prismarine (Act 3)"),
 ("betterfortresses", 4, "Nether fortresses", "Act 4 like vanilla's nether_bridge table; the Wither altar sits in one (Act 7); frames hold no weapons"),
 ("betterendisland", 8, "The End's main island and the Dragon's tower", "no loot of its own"),
 ("yungsextras", 3, "Desert wells, swamp and desert decorations", "emeralds to coins"),
]
for mod, a, where, note in YUNG:
    R(mod, "structure:" + mod + ":*", where.split(",")[0], "structure", a, where, "keep" if mod in ("yungsbridges", "betterendisland") else "loot",
      "datapack" if mod not in ("yungsbridges", "betterendisland") else "none", notes=note)
    if mod not in ("yungsbridges", "betterendisland", "bettermineshafts"):
        R(mod, "loot:" + mod + ":*", where.split(",")[0] + " loot", "loot", a, where, "loot", "datapack", notes="no vanilla gear, emeralds to coins, out-of-act items to the act's materials, enchantments stripped")
# Abridged replaced YUNG's Bridges (Ian, 2026-11-29). Two of its eleven bridges keep a chest (#596).
R("abridged", "structure:abridged:*", "Bridges over creeks, rivers and canyons", "structure", 0, "Bridges over creeks, rivers and canyons", "keep", "none", notes="replaces YUNG's Bridges; placement on Tectonic terrain to check (#596)")
R("abridged", "loot:abridged:chests/pillager_bridge", "Pillager bridge chest", "loot", 1, "Pillager-held canyon bridges", "loot", "datapack", notes="rewritten by tools/progression/rewrite_loot.py: crossbow and trim template to act-1 ingots, emeralds to beads by worth, book unenchanted (#596)")
R("abridged", "loot:abridged:chests/badlands_mining", "Badlands mining bridge chest", "loot", 3, "Badlands canyons, Frontier ring", "loot", "datapack", notes="rewritten by tools/progression/rewrite_loot.py: iron pickaxe and trim template to act-3 materials, book unenchanted (#596)")
IR = [("dead_king", "The Dead King", "Catacombs throne room (min ring Hardlands)", "the phylactery re-summons him",
       "necrotic bone (Tinkers material) 4-8, sapphire beads 8-14, arcane essence; core and trophy part are hooks"),
      ("fire_boss", "Echo of Tyros", "the Citadel, Nether (bastion biomes)", "the Cinderous Soulcaller",
       "blazing bone (Tinkers material) 4-8, pyrium (trophy metal) 2-4, cinder essence (interim core), sapphire beads 8-14, Signet of the Betrayer")]
for i, n, where, gate, drop in IR:
    R("irons_spellbooks", "mob:irons_spellbooks:" + i, n, "boss", 5, gate + "; " + where + "; level band 360-450", "hook", "datapack",
      rb="", notes="drops: " + drop + ". The loot file is magic's (irons_spellbooks namespace): pools to paste are in families/bosses.md")
R("bettermineshafts", "config:bettermineshafts:ore_deposits", "Mineshaft ore deposits", "config", "-", "off", "cut", "config", rb="datapacks/exile-ores (the one ore distribution)")

with open(OUT, "w", newline="", encoding="utf-8") as f:
    w = csv.DictWriter(f, fieldnames=COLS); w.writeheader()
    for r in rows: w.writerow(r)
print(len(rows), "rows")
