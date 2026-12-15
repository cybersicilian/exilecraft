"""Fauna wave 3: Spawn 4.0.8 (`spawn`), Species 4.1 (`species`) and Mobs of Mythology 3.1.0 (`mobs_of_mythology`), in the same shapes as fauna_table.py.

fauna_table.py merges every block below into its own tables, so gen_fauna.py, hostile_book.py and book_lines.py treat
the two mods like the seven before them. What is new here, and general enough for any later wave:

  RECIPE_CUTS  single recipes switched off (a second recipe for an output another system owns), each a `recipe:` row
  PLACES       structures and biomes the mods add, as ledger rows (no data written)
  OVERRIDES    whole data files the family replaces (a feature, a loot table, a data-driven gameplay entry), each with
               the ledger row that explains it
  LOOT_SWAP    items swapped or removed in the loot of LOOT_SWAP_NAMESPACES (emeralds become beads by worth; vanilla
               XP bottles and gear leave), so a mod's chests and dig sites follow rules 6 and 8

Acts follow the existing table: beach, river and field critters 0, Spawn's islands and the tide pool 2, open and deep
ocean 3, the Nether 5; hostiles by danger (concussion creeper 1, dire wolf 2, murk 3, wither witch 4).
"""

MOBS = {
    "spawn": """
angler_fish 3 c minecraft:deep_cold_ocean,minecraft:deep_frozen_ocean
ant 0 c #c:is_plains,#c:is_savanna,#minecraft:is_forest,spawn:ant_gardens
barbed 3 m minecraft:warm_ocean,minecraft:lukewarm_ocean,spawn:tropical_island,spawn:volcanic_island
barracuda 3 c minecraft:deep_lukewarm_ocean,spawn:deep_warm_ocean
blenny 2 c spawn:tide_pool
bluefish 3 c minecraft:ocean,minecraft:cold_ocean,minecraft:deep_ocean,minecraft:deep_cold_ocean
booby 2 c spawn:sandy_island
clam 0 c #c:is_beach,#c:is_ocean,spawn:tide_pool
coastal_crab 0 c #c:is_beach
dodo 2 c spawn:dodo_island
firekeeper 3 m spawn:volcanic_island
flukeshroom 1 c minecraft:mushroom_fields
hamster 0 c minecraft:plains,minecraft:sunflower_plains,minecraft:meadow
herring 3 c minecraft:ocean,minecraft:lukewarm_ocean,minecraft:deep_ocean,spawn:seagrass_meadow
iguana 2 c spawn:tropical_island,spawn:volcanic_island
marine_iguana 3 c spawn:deep_warm_ocean
octopus 2 c #c:is_ocean,spawn:tide_pool
pilot_fish 3 c #c:is_ocean
sea_cow 3 c spawn:seagrass_meadow
seahorse 2 c spawn:seagrass_meadow,minecraft:warm_ocean,spawn:tide_pool
seal 2 c minecraft:frozen_ocean,minecraft:deep_frozen_ocean,spawn:cold_island
snail 0 c #minecraft:is_forest
spider_crab 3 m minecraft:cold_ocean,minecraft:frozen_ocean,spawn:cold_island,spawn:tide_pool
stickbug 0 c #c:is_beach
stranded 3 c #c:is_ocean
sunfish 3 c minecraft:cold_ocean,minecraft:lukewarm_ocean,minecraft:deep_cold_ocean,minecraft:deep_lukewarm_ocean
tuna 3 c minecraft:deep_ocean,minecraft:deep_cold_ocean
""",
    "species": """
wraptor 5 c minecraft:warped_forest,species:wraptor_coop
deepfish 3 c #c:is_cave
stackatick 1 m #c:is_badlands,#c:is_savanna
birt 0 c minecraft:birch_forest,minecraft:old_growth_birch_forest,minecraft:forest,minecraft:flower_forest
limpet 1 c #c:is_cave
treeper 1 c minecraft:old_growth_spruce_taiga,minecraft:old_growth_pine_taiga
trooper 1 c minecraft:old_growth_spruce_taiga,minecraft:old_growth_pine_taiga
goober 1 c species:paleontology_dig_site
cruncher 1 c species:paleontology_dig_site
springling 1 c species:paleontology_dig_site
mammutilation 3 m minecraft:frozen_peaks,minecraft:ice_spikes,minecraft:frozen_river,minecraft:frozen_ocean
ghoul 2 m minecraft:overworld
droul 3 m minecraft:overworld
quake 3 m minecraft:overworld
spectre 3 m species:spectralibur_chamber
fracture 2 c minecraft:overworld
wicked 2 m minecraft:overworld
bewereager 2 m minecraft:overworld
cliff_hanger 1 m minecraft:overworld
leaf_hanger 1 m minecraft:swamp,minecraft:mangrove_swamp,minecraft:lush_caves
flaminco 0 c minecraft:swamp,minecraft:mangrove_swamp,minecraft:river,minecraft:beach
""",
    "mobs_of_mythology": """
sporeling 0 c #c:is_swamp
chupacabra 1 m #c:is_temperate/overworld,#c:is_hot/overworld
kobold 1 m #c:is_wet/overworld,#c:is_swamp
kobold_warrior 2 m #c:is_wet/overworld,#c:is_swamp
pegasus 2 c #c:is_mountain
drake 3 m #c:is_badlands,#c:is_desert
basilisk 3 m #c:is_badlands
automaton 3 m mobs_of_mythology:automaton_structure
""",
}

# One animal, one mod (neoforge:remove_spawns, after every add). Spawn's is the richer animal for the first five;
# Friends&Foes keeps the crab, whose claw is the pack's reach item.
DEDUPE = {
    "naturalist:anglerfish": "spawn:angler_fish (lure, night-vision meat, olive variant)",
    "naturalist:clam": "spawn:clam (shell fragments, clam cases, chowder, pigment variants)",
    "naturalist:ant": "spawn:ant (anthills, ant mounds, pupae, rot)",
    "naturalist:snail": "spawn:snail (shell, mucus, eggs, escargot)",
    "alexsmobs:seal": "spawn:seal (carries you for fish; babies in buckets)",
    "spawn:coastal_crab": "friendsandfoes:crab (claws extend reach)",
}

GEAR = "Gear rule: weapons, armour and tools come from Tinkers"
VARIANT = "Not an item: a model or state variant"
UNUSED = "Registered, but nothing in the mod gives it"
NO_CRAB = "Needs a coastal crab, whose spawn is removed (one animal, one mod)"
ITEMS = [
    # Spawn: catch-alls first, later rows win
    ("spawn:*", "keep", 0, "Dropped by its mob, found on the coast and Spawn's islands, or crafted from those", "", "Catch-all; rows below override"),
    ("spawn:*_spawn_egg", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    ("spawn:spawn", "hide", "-", "Not an item: creative tab icon", "", ""),
    ("spawn:spawn_eggs", "hide", "-", "Not an item: creative tab icon", "", ""),
    ("spawn:block_entity_variants/*", "hide", "-", VARIANT, "", ""),
    ("spawn:*_bucket", "keep", 0, "A water bucket on the fish or critter", "", "Fish and young sea mammals"),
    ("spawn:*_bucket_*", "hide", "-", VARIANT, "", ""),
    ("spawn:octopus", "hide", "-", VARIANT, "", "The captured octopus is spawn:captured_octopus"),
    ("spawn:octopus_*", "hide", "-", VARIANT, "", "An octopus caught in a vanilla container"),
    ("spawn:clam_giant_clam", "hide", "-", VARIANT, "", ""),
    ("spawn:clam_scallop", "hide", "-", VARIANT, "", ""),
    ("spawn:clam_wedge_shell", "hide", "-", VARIANT, "", ""),
    ("spawn:dodo_translator_worn", "hide", "-", VARIANT, "", ""),
    ("spawn:suspicious_stick_baby", "hide", "-", VARIANT, "", ""),
    ("spawn:potted_sweet_berries", "hide", "-", VARIANT, "", "The block is spawn:potted_sweet_berry_bush"),
    ("spawn:blue_footed_boots", "cut", "-", GEAR, "", "Swim, jump and footprints: a Tinkers boots modifier, if the gear family wants one"),
    ("spawn:coastal_crab_claw*", "cut", "-", GEAR, "", "Bubble launcher; its crab's spawn is removed too"),
    ("spawn:casting_net*", "cut", "-", "One catching verb", "supplementaries:jar, supplementaries:cage and buckets", "Tide is the one fishing engine; jars and cages catch critters"),
    ("spawn:coastal_crab_bucket", "hide", "-", NO_CRAB, "", ""),
    ("spawn:crab_boil*", "hide", "-", NO_CRAB, "", "Feast; its recipe takes a bucket of coastal crab"),
    ("spawn:dodo_translator", "keep", 2, "Dodo islands (one per world)", "", "Worn, but no armour: a verb, not gear"),
    ("spawn:pigment_shifter", "keep", 3, "A heart of the sea, prismarine and shell fragments", "", "Recolours clams, seahorses, tropical fish and axolotls"),
    ("spawn:*reefstone*", "keep", 2, "Reefs and coastal stone", "", "Decor stone (Chipped carries variants)"),
    ("spawn:*coral*", "keep", 3, "Warm reefs (deep warm ocean)", "", "Decor coral; dies out of water"),
    ("spawn:*blasted_sand*", "keep", 3, "Black sand of the volcanic islands", "", "Decor sandstone set"),
    ("spawn:*heliostone*", "keep", 3, "Volcanic islands", "", "Volcanic decor stone; melts near heat"),
    ("spawn:unstable_heliostone", "loot", 3, "Shot out by volcano eruptions", "", "Minerals removed (finite early); drops itself"),
    ("spawn:heart_of_the_sun", "keep", 3, "The core of a volcanic island's volcano", "", "Takes sunstone offerings; its eruptions give no ore here"),
    ("spawn:sunstone", "keep", 3, "Firekeepers on volcanic islands", "", "Volcano fuel"),
    ("spawn:moonstone", "keep", 3, "A sunstone that served as a volcano offering", "", ""),
    ("spawn:magmatic_splatter", "keep", 3, "Volcano eruptions", "", "Sets what touches it on fire"),
    ("spawn:date_*", "keep", 2, "Date palms on tropical islands", "", "Wood set; Every Compat completes it"),
    ("spawn:*date_leaves", "keep", 2, "Date palms on tropical islands", "", ""),
    ("spawn:potted_date_sapling", "keep", 2, "A date seed in a pot", "", ""),
    ("spawn:dates", "keep", 2, "Date bunches on date palms", "", "Fruit"),
    ("spawn:abnww/spawn/date_leaf_pile", "keep", 2, "Date leaves (compat block)", "", "Decor"),
    ("spawn:q/spawn/date_hedge", "keep", 2, "Date leaves and a log (Quark hedge)", "", "Decor"),
    ("spawn:*rotten_*", "keep", 0, "Rotten logs in forests; anthills rot wood", "", "Wood set; Every Compat completes it"),
    ("spawn:fallen_leaves", "keep", 0, "Anthills rot leaves", "", "Decor"),
    ("spawn:rotten_boat", "keep", 0, "Rotten planks", "", "Boat"),
    ("spawn:rotten_chest_boat", "keep", 0, "Rotten boat and a chest", "", "Boat"),
    ("spawn:*_pottery_sherd", "keep", 1, "Brushed from ant mounds and sea cows' finds", "", "Archaeology"),
    ("spawn:music_disc_*", "keep", 1, "Found or earned as the mod describes", "", "Jukebox"),
    ("spawn:octoduct", "keep", 3, "Sand and a Create deployer", "", "Holds and releases octopuses"),
    ("spawn:captured_octopus", "keep", 2, "An octopus caught in a container", "", "Locks a chest"),
    ("spawn:ant_farm", "keep", 1, "Glass, coarse dirt and an ant pupa", "", "A home for ants"),
    ("spawn:*_spawn_egg", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    # Species
    ("species:*", "keep", 1, "Dropped by its mob, dug up at paleontology sites, or crafted from those", "", "Catch-all; rows below override"),
    ("species:*_egg", "keep", 1, "Paleontology dig sites (badlands): ancient eggs", "", "Hatch prehistoric mobs"),
    ("species:crankbow", "cut", "-", GEAR, "Tinkers crossbows (quick charge)", "Ramps up its fire rate"),
    ("species:harpoon", "cut", "-", GEAR, "tconstruct:grapple (coils)", "Reels you in: the coil verb moves to the Tinkers modifier"),
    ("species:ricoshield", "cut", "-", GEAR, "tconstruct:reflecting (kinetic core)", "Throws projectiles back: the kinetic core verb moves to the Tinkers modifier"),
    ("species:spectralibur", "cut", "-", GEAR + "; summoning is Iron's Spells' job", "Tinkers swords",
     "Releases spectres. The Spectralibur Chamber still hands it over in code: a core hook should swap that reward"),
    ("species:spectralibur_pedestal", "keep", 3, "The Spectralibur Chamber", "", "Structure block"),
    ("species:werefang", "keep", 2, "Bewereagers (full-moon beavers)", "", "Crafting part: cranktraps and wicked treats"),
    ("species:cranktrap", "keep", 2, "Iron and a werefang", "", "A trap block, not gear"),
    ("species:coil", "keep", 1, "Cliff and leaf hangers", "", "Their trap line; the grapple modifier's input"),
    ("species:kinetic_core", "keep", 3, "Quakes", "", "The reflecting modifier's input"),
    ("species:broken_links", "keep", 3, "Spectres", "", "Hopelights, speclights and chaindeliers"),
    ("species:*light", "keep", 3, "Broken links from spectres", "", "Lights"),
    ("species:chaindelier", "keep", 3, "Broken links, chain and a candle", "", "Light"),
    ("species:wicked_*", "keep", 2, "Wicked wax from the Wicked", "", "Wicked items: wax, candle, treat, dope, swapper"),
    ("species:wicked_mask", "keep", 2, "Wicked wax and string", "", "Worn, but no armour: a disguise verb, not gear"),
    ("species:smoke_bomb", "keep", 2, "Wicked wax and gunpowder", "", "Thrown: invisibility and a burst of speed"),
    ("species:monster_meal", "keep", 2, "Wicked wax and rotten flesh", "", "Gives a mob a random wicked effect"),
    ("species:ghoul_tongue", "keep", 2, "Ghouls", "", "Food (raw, nauseating)"),
    ("species:*_head", "keep", 2, "Its mob, as a rare head", "", "Trophy"),
    ("species:frozen_*", "keep", 3, "Mammutilation remnants under frozen peaks and seas", "", "Decor; the hair and meat of an old mammoth"),
    ("species:ichor*", "keep", 3, "The revived mammutilation", "", "Youth potions"),
    ("species:youth_potion", "keep", 3, "An ichor bottle, an egg and a phantom membrane", "", "Turns a mob into its young"),
    ("species:wraptor_egg", "keep", 5, "Wraptor coops in the warped forest", "", "Hatched with an anvil"),
    ("species:cracked_wraptor_egg", "keep", 5, "A wraptor egg broken without silk touch", "", "Food (wither resistance)"),
    ("species:*fossil*", "keep", 1, "Paleontology dig sites (badlands)", "", "Decor and fossil stands"),
    ("species:fossil_stand", "keep", 1, "Fossils", "", "Display stand"),
    ("species:birt_*", "keep", 0, "Birt dwellings in birch woods", "", ""),
    ("species:birtday_*", "keep", 0, "Birt eggs, milk and iron", "", "Cake; a slice stuns (birt'd)"),
    ("species:music_dis*", "keep", 1, "Found or earned as the mod describes", "", "Jukebox"),
    ("species:music_disc_fractured", "keep", 4, "The Fracture trades it for any music disc", "", "Jukebox"),
    ("species:*_spawn_egg", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    ("species:*_wall_*", "hide", "-", "Not an item: the wall form of a head or candle", "", ""),
    ("species:crankbow_*", "hide", "-", VARIANT, "", ""),
    ("species:spectralibur_?", "hide", "-", VARIANT, "", ""),
    ("species:harpoon_*", "hide", "-", VARIANT, "", ""),
    ("species:coil_*", "hide", "-", VARIANT, "", ""),
    ("species:ricoshield_blocking", "hide", "-", VARIANT, "", ""),
    ("species:wicked_mask_worn", "hide", "-", VARIANT, "", ""),
    ("species:large_handheld", "hide", "-", VARIANT, "", ""),
    ("species:painting/*", "hide", "-", VARIANT, "", ""),
    ("species:logo*", "hide", "-", "Not an item: creative tab icon", "", ""),
    ("species:tab", "hide", "-", "Not an item: creative tab icon", "", ""),
    ("species:v?", "hide", "-", "Not an item: advancement icon", "", ""),
    ("species:totem_of_dying", "hide", "-", UNUSED, "", "No lang, loot or recipe in 4.1"),
    ("species:*gem_apple", "hide", "-", UNUSED, "", "No lang, loot or recipe in 4.1"),
    ("species:advanced_potion", "hide", "-", UNUSED, "", "No lang, loot or recipe in 4.1"),
    ("species:tide_monk_*", "hide", "-", UNUSED, "", "Unfinished mob: no lang and no spawn"),
    ("species:fractured_spawn_egg", "hide", 0, "Creative only", "", "The Fracture has no natural spawn"),
    # Mobs of Mythology 3.1.0 (Ian, 2026-11-29; #604): catch-all first, later rows win
    ("mobs_of_mythology:*", "keep", 1, "Dropped by its mob", "", "Catch-all; rows below override"),
    ("mobs_of_mythology:*_spawn_egg", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    ("mobs_of_mythology:wendigo_spawn_egg", "hide", "-", UNUSED, "", "Unfinished mob in 3.1.0: an egg with no entity name"),
    ("mobs_of_mythology:mythical_guide_book", "hide", "-", "Guide books are hidden (rule 4)", "the Ledger's bestiary", ""),
    ("mobs_of_mythology:kobold_spear", "cut", "-", GEAR, "Tinkers spears", "Kobold Warriors' 20% drop leaves their loot"),
    ("mobs_of_mythology:bronze_ingot", "keep", 3, "Automatons drop 3-5", "",
     "Tagged c:ingots/bronze, so Almost Unified folds it into the pack's one bronze; its copper-and-iron recipe is cut"),
    ("mobs_of_mythology:bronze_block", "keep", 3, "Nine bronze ingots", "", "Tagged c:storage_blocks/bronze (Almost Unified)"),
    ("mobs_of_mythology:bronze_block_cut", "keep", 3, "A bronze block", "", "Decor"),
    ("mobs_of_mythology:cut_bronze_block", "keep", 3, "A bronze block", "", "Decor"),
    ("mobs_of_mythology:gear", "keep", 3, "Automatons drop 0-2; or four bronze ingots", "", "verb: fed: tames an automaton (code); Its one verb: tames an automaton (by chance) and mends a tame one"),
    ("mobs_of_mythology:automaton_head", "keep", 3, "Automatons, as a head", "", "Trophy"),
    ("mobs_of_mythology:basilisk_head", "keep", 3, "Basilisks, as a head", "", "Trophy"),
    ("mobs_of_mythology:drake_egg", "keep", 3, "Drakes in the badlands and deserts", "", "Hatches a tameable drake"),
    # Naturalist items left with no source by the dedupe above
    ("naturalist:anglerfish", "hide", "-", "Only Naturalist's anglerfish dropped it; Spawn's angler fish replaces it", "spawn:angler_fish", ""),
    ("naturalist:cooked_anglerfish", "hide", "-", "Only Naturalist's anglerfish dropped it; Spawn's angler fish replaces it", "spawn:angler_fish", ""),
    ("naturalist:anglerfish_bucket", "hide", "-", "Its fish no longer spawns", "spawn:angler_fish_bucket", ""),
    ("naturalist:clam_meat", "hide", "-", "Only Naturalist's clam dropped it; Spawn's clam replaces it", "spawn:clam", ""),
    ("naturalist:cooked_clam_meat", "hide", "-", "Only Naturalist's clam dropped it; Spawn's clam replaces it", "spawn:cooked_clam", ""),
    ("naturalist:snail_shell", "hide", "-", "Only Naturalist's snail dropped it; Spawn's snail replaces it", "spawn:snail_shell", ""),
    ("naturalist:snail_eggs", "hide", "-", "Its snail no longer spawns", "spawn:snail_eggs", ""),
]

# The crankbow's enchantments: the vanilla family's enchantment tags leave every jar's lists out.
ENCHANTMENTS = [("species", e, "") for e in ("capacity", "quick_crank", "scattershot", "sparing")]

# Second recipes for outputs another system owns (rule 1), or shortcuts past a pack system.
RECIPE_CUTS = [
    ("spawn:tnt_from_blasted_sand", "minecraft:tnt", "Second recipe for TNT, past the engineering bench"),
    ("spawn:hummingbird_feeder", "alexsmobs:hummingbird_feeder", "Second recipe for Alex's feeder"),
    # restored as a road (#1137): its keep row is in fauna_rows.csv
    # ("spawn:slime_ball_from_smelting_mucus", "minecraft:slime_ball", "Second slime source; snails make mucus without end"),
    ("spawn:rotten_flesh_from_zombified_flower", "minecraft:rotten_flesh", "Second recipe for rotten flesh"),
    ("spawn:bone_meal_from_dead_sea_star", "minecraft:bone_meal", "Second recipe for bone meal"),
    ("spawn:bone_meal_from_dead_sea_urchin", "minecraft:bone_meal", "Second recipe for bone meal"),
    ("spawn:bone_meal_from_shell_fragments", "minecraft:bone_meal", "Second recipe for bone meal"),
    ("spawn:bone_meal_from_snail_shell", "minecraft:bone_meal", "Second recipe for bone meal"),
    ("spawn:shell_fragments_from_casting_net", "spawn:shell_fragments (crafted from clams)", "The casting net is cut"),
    ("species:arrow_from_werefang", "Tinkers arrows", "Gear rule: arrows are Tinkers'"),
    ("species:bone_meal_from_werefang", "minecraft:bone_meal", "Second recipe for bone meal"),
    ("species:chain_from_broken_links", "minecraft:chain", "Second recipe for chain, past the forge"),
    ("species:leather_from_frozen_meat", "minecraft:leather", "Leather is tanned on the drying rack"),
    ("mobs_of_mythology:bronze_ingot", "the pack's bronze (Act 3 alloy)",
     "Shapeless four copper and four iron: a second bronze route, and the wrong alloy (rules 1 and 7)"),
    ("species:brown_wool_from_frozen_hair", "minecraft:white_wool (dyed)", "Second recipe for wool"),
]

# Structures and biomes: (ledger id, kind, act, gate, notes). Rows only; world generation places them.
PLACES = [
    ("structure:spawn:ant_mount", "structure", 0, "Ant gardens", "Brushable ant mounds; chests lose emeralds and shovels"),
    ("structure:spawn:octopolis", "structure", 3, "Ocean floor", "Octopus houses"),
    ("structure:spawn:tide_pool", "structure", 2, "Deep cold ocean islands", "Blennies, sea bunnies, red algae critters"),
    ("structure:spawn:cold_island", "structure", 2, "Deep cold ocean", "Seals"),
    ("structure:spawn:sandy_island", "structure", 2, "Deep lukewarm ocean", "Boobies"),
    ("structure:spawn:dodo_island", "structure", 2, "Deep oceans", "Dodos"),
    ("structure:spawn:tropical_island", "structure", 2, "Deep warm ocean", "Iguanas, date palms"),
    ("structure:spawn:volcanic_island", "structure", 3, "Deep warm ocean", "Firekeepers, the heart of the sun"),
    ("biome:spawn:seagrass_meadow", "biome", 3, "Ocean (Spawn's own biome)", "Sea cows, seahorses, herring"),
    ("biome:spawn:deep_warm_ocean", "biome", 3, "Ocean (Spawn's own biome)", "Reefs, marine iguanas, barracuda"),
    ("biome:spawn:rocky_shore", "biome", 0, "Coast (Spawn's own biome)", "Clams, sea stars"),
    ("biome:spawn:ant_gardens", "biome", 0, "Land (Spawn's own biome)", "Anthills and the ant mount"),
    ("structure:species:paleontology_dig_site", "structure", 1, "Badlands (mesa mineshaft biomes)", "Fossils and ancient eggs; brush suspicious red sand"),
    ("structure:species:wraptor_coop", "structure", 5, "Warped forest", "Wraptors and their eggs"),
    ("structure:species:spectralibur_chamber", "structure", 3, "Forests", "The spectre challenge; its sword is a hook row"),
    ("structure:species:libra", "structure", 1, "Taiga, mountains and dark forest", "Its chest loses the XP bottle"),
    ("structure:mobs_of_mythology:automaton_structure", "structure", 3, "Mountains (rare: spacing 50, frequency 0.1)",
     "An automaton's ruin; its guardian drops bronze and gears"),
]

# Whole files the family replaces: (ledger id, kind, act, gate, change, replaced_by, notes, {data path: body}).
_OFF_ORE = {"_comment": "Fauna family: limpet ore shells are a renewable ore source (finite early, rule 5), so every one is "
                        "off and limpets keep plain shells (#644). An item from a mod that isn't loaded makes Species "
                        "skip the entry.",
            "id": "species:off", "item": "exile_off:none", "block": "exile_off:none", "spawnWeight": 1}
_LIMPET_ORES = ["amethyst/amethyst", "coal/coal_16_30", "coal/coal_16_30_mountain", "coal/coal_30_64_mountain",
                "coal/coal_above_30", "coal/coal_above_64_mountain", "coal/coal_below_16", "diamond/diamond",
                "emerald/emerald_16_30", "emerald/emerald_16_30_mountain", "emerald/emerald_30_64_mountain",
                "emerald/emerald_above_64_mountain", "lapis/lapis_16_30", "lapis/lapis_16_30_mountain",
                "lapis/lapis_30_64_mountain", "lapis/lapis_above_30", "lapis/lapis_below_16", "uranium/uranium"]


def _island(spawns, attempts=4):
    return {"_comment": "Fauna family: the coastal crab's spawn is removed (friendsandfoes:crab stays).",
            "type": "spawn:island_mob_spawns", "config": {"attempts": attempts, "radius": 6, "spawns": spawns}}


OVERRIDES = [
    ("mechanic:species:limpet_ores", "mechanic", 1, "Limpets under the overworld", "worldgen", "",
     "Ore shells off for good: limpets keep plain shells. Act 7's renewable ores are Mystical Agriculture's crops (#644)",
     {f"species/gameplay/limpet_ores/{p}.json": _OFF_ORE for p in _LIMPET_ORES}),
    ("loot:spawn:blocks/unstable_heliostone", "loot", 3, "Volcano eruptions", "loot", "",
     "Raw ores and diamonds removed: sunstone offerings would make volcanoes an endless ore source",
     {"spawn/loot_table/blocks/unstable_heliostone.json": {
         "type": "minecraft:block", "random_sequence": "spawn:blocks/unstable_heliostone",
         "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "spawn:unstable_heliostone"}],
                    "conditions": [{"condition": "minecraft:survives_explosion"}]}]}}),
    ("mechanic:spawn:island_crab_spawns", "mechanic", 2, "Spawn's islands", "worldgen", "friendsandfoes:crab",
     "The islands' own spawn features lose the coastal crab (remove_spawns can't reach them)",
     {"spawn/worldgen/configured_feature/cold_island_mob_spawns.json":
         _island([{"entity": "spawn:seal", "min": 1, "max": 6, "weight": 10}], attempts=3),
      "spawn/worldgen/configured_feature/sandy_island_mob_spawns.json":
         _island([{"entity": "spawn:booby", "min": 1, "max": 2, "weight": 10}]),
      "spawn/worldgen/configured_feature/tropical_island_mob_spawns.json":
         _island([{"entity": "spawn:iguana", "min": 1, "max": 3, "weight": 6}])}),
    ("recipe:spawn:octoduct", "recipe", 3, "Sand and a Create deployer", "recipe", "",
     "The vanilla dispenser is cut (Create's deployer does its job), so the octoduct takes the deployer",
     {"spawn/recipe/octoduct.json": {
         "type": "minecraft:crafting_shaped", "pattern": ["#", "D"],
         "key": {"#": {"tag": "minecraft:sand"}, "D": {"item": "create:deployer"}}, "result": {"id": "spawn:octoduct"}}}),
]

# Loot of these namespaces: emeralds become beads by worth (rule 8), XP bottles and vanilla gear leave (rules 6 and 8).
# Every fauna mod's own loot (mob drops, gameplay tables, rewards), wave 1's mods too (#644); structure chests are
# structure_loot.py's.
LOOT_SWAP_NAMESPACES = ("spawn", "species", "mobs_of_mythology", "alexsmobs", "naturalist", "friendsandfoes",
                        "enderzoology", "endermanoverhaul", "creeperoverhaul", "variantsandventures")
_VANILLA_GEAR = [f"minecraft:{m}_{p}" for m in ("wooden", "stone", "iron", "golden", "diamond", "netherite")
                 for p in ("sword", "axe", "pickaxe", "shovel", "hoe")] + \
                [f"minecraft:{m}_{p}" for m in ("leather", "chainmail", "iron", "golden", "diamond", "netherite")
                 for p in ("helmet", "chestplate", "leggings", "boots")] + \
                ["minecraft:bow", "minecraft:crossbow", "minecraft:trident", "minecraft:shield", "minecraft:mace"]
LOOT_SWAP = {"minecraft:emerald": "exile_commons:garnet_bead", "minecraft:experience_bottle": None,
             **{g: None for g in _VANILLA_GEAR}}

# Food: (calories, carbs, protein, fat, vitamins, tier, group, poison), scaled to vanilla's and Farmer's Delight's rows.
_RAW_MEAT = lambda kcal, p, f, poison=0.1: (kcal, 0, p, f, 0, "raw", "raw_meat", poison)
_RAW_FISH = lambda kcal, p, f, v=1, poison=0.1: (kcal, 0, p, f, v, "raw", "raw_fish", poison)
_COOKED = lambda kcal, p, f, v=0, c=0: (kcal, c, p, f, v, "campfire", "cooked", 0)
_DISH = lambda kcal, c, p, f, v: (kcal, c, p, f, v, "cooked", "cooked", 0)
_ROLL = lambda fat: (300, 6, 5, fat, 2, "cooked", "raw_fish", 0)
FOODS = {
    "spawn": {
        "angler_fish": _RAW_FISH(180, 8, 2),
        "bluefish": _RAW_FISH(200, 8, 3), "cooked_bluefish": _COOKED(300, 12, 5, 2),
        "bluefish_slice": _RAW_FISH(100, 4, 1), "cooked_bluefish_slice": _COOKED(150, 6, 2, 1), "bluefish_roll": _ROLL(2),
        "herring": _RAW_FISH(160, 7, 4), "cooked_herring": _COOKED(240, 10, 6, 2),
        "herring_slice": _RAW_FISH(80, 3, 2), "cooked_herring_slice": _COOKED(120, 5, 3, 1), "herring_roll": _ROLL(3),
        "canned_herring": _DISH(120, 0, 5, 3, 1),
        "tuna_chunk": _RAW_FISH(350, 16, 4), "cooked_tuna_chunk": _COOKED(520, 22, 6, 2),
        "tuna_slice": _RAW_FISH(175, 8, 2), "cooked_tuna_slice": _COOKED(260, 11, 3, 1), "tuna_roll": _ROLL(2),
        "tuna_sandwich": _DISH(700, 14, 20, 6, 3),
        "cooked_clam": _COOKED(160, 8, 1, 3, 2), "steamed_clams": _DISH(650, 16, 12, 4, 8),
        "clam_chowder": _DISH(650, 10, 12, 8, 6),
        "dodo": _RAW_MEAT(260, 10, 6, 0.3), "cooked_dodo": _COOKED(380, 14, 8),
        "escargot": _DISH(300, 2, 8, 6, 2),
        "dates": (90, 8, 1, 0, 4, "raw", "fruit", 0), "date_cookie": (200, 10, 1, 4, 1, "cooked", "bread", 0),
        "roasted_sunflower_seeds": (140, 2, 4, 8, 2, "campfire", "cooked", 0),
    },
    "species": {
        "ghoul_tongue": (90, 0, 4, 1, 0, "raw", "never", 0.8),
        "cracked_wraptor_egg": (320, 2, 14, 10, 2, "raw", "raw_meat", 0.2),
        "birtday_cake_slice": (220, 5, 2, 2, 0, "complex", "bread", 0, {"variety": "cake_slice", "table_effect": "steady_hands"}),
        "monster_meal": (120, 0, 5, 3, 0, "raw", "never", 0.5),
    },
    "mobs_of_mythology": {
        "chupacabra_meat": _RAW_MEAT(240, 10, 5), "cooked_chupacabra_meat": _COOKED(360, 14, 7),
    },
}

# Alchemy: real drops in front of the roster's vanilla placeholders.
ALCHEMY = {"eel_slime": ["spawn:mucus"], "quicklime": ["spawn:shell_fragments"]}

# The cut gear's verbs as alternative inputs to Tinkers' own modifiers (recipe shapes copied from Tinkers 3.12.1).
TINKERS = {
    "reflecting_kinetic_core": {"type": "tconstruct:multilevel_modifier", "allow_crystal": True,
        "inputs": [{"item": "species:kinetic_core"}, {"item": "species:broken_links"}, {"item": "species:kinetic_core"}],
        "levels": [{"level": 1, "slots": {"abilities": 1}}, {"level": {"max": 3, "min": 2}, "slots": {"upgrades": 1}}],
        "result": "tconstruct:reflecting", "tools": {"tag": "tconstruct:modifiable/shields"}},
    "grapple_coil": {"type": "tconstruct:modifier", "allow_crystal": True, "check_trait_level": True,
        "inputs": [{"item": "species:coil"}, {"item": "minecraft:chain"}, {"item": "species:coil"}],
        "level": 1, "result": "tconstruct:grapple", "slots": {"abilities": 1},
        "tools": {"tag": "tconstruct:modifiable/fishing_rods"}},
}

# Jar and cage critters (tools/guides/critters.json, then gen_bug_bible.py).
CRITTERS = {
    "jar": ["spawn:ant", "spawn:stickbug", "spawn:snail", "spawn:blenny", "spawn:seahorse", "species:limpet",
            "species:stackatick"],
    "cage": ["spawn:hamster", "spawn:iguana", "spawn:booby", "spawn:dodo", "species:birt",
             "mobs_of_mythology:sporeling"],
    "cage_baby": ["spawn:seal", "spawn:flukeshroom", "species:flaminco", "species:goober", "species:springling",
                  "species:wraptor"],
}
# Critter rows that leave the table with their animal's spawn (the dedupe above).
CRITTERS_GONE = ["naturalist:ant", "naturalist:snail"]
