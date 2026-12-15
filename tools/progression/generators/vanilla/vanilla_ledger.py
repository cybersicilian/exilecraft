#!/usr/bin/env python3
"""Vanilla family: writes docs/progression/ledger/vanilla.csv. Rows in order: globs first, single ids after (later
rows win). Never writes a row that touches vanilla gear (the gear family's). Run from the repo root."""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/vanilla.csv is kept by hand now. A run rewrote about 860 of its lines and undid later edits.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
_retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/vanilla.csv"), "generators/vanilla/vanilla_ledger.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import csv, re, sys
sys.path.insert(0, "tools/progression")
import build

OUT = "docs/progression/ledger/vanilla.csv"
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75, 11: 85}
rows = []


def R(item, name, kind, act, gate, station="", skill="", change="keep", mech="none", rep="", notes=""):
    level = LV[act] if (skill and isinstance(act, int)) else ""
    rows.append({"mod": "minecraft", "item": item if ":" in item else "minecraft:" + item, "name": name, "kind": kind,
                 "act": act, "gate": gate, "station": station, "skill": skill, "level": level, "change": change,
                 "mechanism": mech, "replaced_by": rep, "notes": notes})


CARP, MASON, LOOM, KITCH, FORGE, WORK, ENG, ARC, ALCH, SURV = (
    "exile:carpentry_bench", "exile:masonry_table", "exile:loom", "exile:kitchen", "exile:forge", "exile:workbench",
    "exile:engineering_bench", "exile:arcana_bench", "exile:alchemy_bench", "exile:survey_desk")


def title(g):
    return g.replace("*", "").replace("_", " ").strip().title()


# ---------------------------------------------------------------- woods
R("potted_*", "Potted plant", "block", 0, "A plant placed in a flower pot", notes="technical block")
for w, act, where in [("oak", 0, "Wake ring forests"), ("birch", 0, "Wake ring birch forests"), ("spruce", 1, "Settling ring taiga"),
                      ("dark_oak", 1, "Settling ring dark forest"), ("acacia", 1, "Settling ring savanna"),
                      ("jungle", 1, "Frontier ring jungles"), ("mangrove", 1, "Frontier ring mangroves"),
                      ("cherry", 1, "cherry groves on high ground"), ("bamboo", 1, "jungles and bamboo forests")]:
    R(f"{w}_*", f"{title(w)} wood set", "block", act, f"Felled from {where}; the set at the carpentry bench", CARP, "construction",
      notes="Logs, planks, stairs, slabs, fences, gates, doors, trapdoors, signs, buttons, plates, boats, saplings, leaves; the tech is Act 0, the act is where the tree grows")
    R(f"stripped_{w}_*", f"Stripped {w.replace('_', ' ')}", "block", act, "Strip a log with any axe", "", "logging")
    R(f"potted_{w}_*", f"Potted {w.replace('_', ' ')}", "block", act, "Place a sapling in a flower pot", notes="technical block")
for w in ("crimson", "warped"):
    R(f"{w}_*", f"{w.title()} wood set", "block", 4, "Nether wood, through the Descent (Act 4); the set at the carpentry bench", CARP, "construction",
      notes="Fireproof (congruency exception in exile/congruency/pack.json)")
    R(f"stripped_{w}_*", f"Stripped {w}", "block", 4, "Strip a stem with any axe", "", "logging")
    R(f"potted_{w}_*", f"Potted {w}", "block", 4, "Pot a Nether fungus or roots", notes="technical block")
R("warped_fungus_on_a_stick", "Warped Fungus on a Stick", "item", 4, "A rod from #c:tools/fishing_rod (Tinkers' rod) and warped fungus; steers a strider", WORK, "construction", change="recipe", mech="datapack")
R("warped_wart_block", "Warped Wart Block", "block", 4, "Nether wart blocks of warped forests", "", "farming")
R("bamboo", "Bamboo", "item", 1, "Grows in jungles and bamboo forests", "", "farming")
R("bamboo_sapling", "Bamboo Shoot", "block", 1, "technical block")
R("bamboo_block", "Block of Bamboo", "block", 1, "Carpentry bench", CARP, "construction")
R("stripped_bamboo_block", "Block of Stripped Bamboo", "block", 1, "Strip with an axe", "", "logging")
R("bamboo_mosaic*", "Bamboo mosaic", "block", 1, "Carpentry bench", CARP, "construction")
R("bamboo_raft", "Bamboo Raft", "item", 1, "Carpentry bench", CARP, "construction")
R("bamboo_chest_raft", "Bamboo Raft with Chest", "item", 1, "Carpentry bench", CARP, "construction")
R("azalea", "Azalea", "block", 1, "Lush caves and above them", "", "farming")
R("flowering_azalea", "Flowering Azalea", "block", 1, "Lush caves", "", "farming")
R("*azalea_leaves", "Azalea leaves", "block", 1, "Lush caves", "", "farming")
R("potted_*azalea_bush", "Potted azalea", "block", 1, "technical block")
R("mangrove_propagule", "Mangrove Propagule", "block", 1, "Mangrove swamps", "", "farming")
R("*mangrove_roots", "Mangrove roots", "block", 1, "Mangrove swamps", "", "logging")

# ---------------------------------------------------------------- stone families (masonry table)
STONE0 = ["stone", "stone_slab", "stone_stairs", "stone_button", "stone_pressure_plate", "cobblestone*", "mossy_cobblestone*",
          "stone_brick*", "mossy_stone_brick*", "cracked_stone_bricks", "chiseled_stone_bricks", "smooth_stone*",
          "andesite*", "polished_andesite*", "granite*", "polished_granite*", "diorite*", "polished_diorite*", "tuff*",
          "polished_tuff*", "chiseled_tuff*", "calcite", "dripstone_block", "pointed_dripstone", "sandstone*",
          "smooth_sandstone*", "cut_sandstone*", "chiseled_sandstone", "bricks", "brick_*", "cobbled_deepslate*",
          "polished_deepslate*", "deepslate_brick*", "deepslate_tile*", "cracked_deepslate_*", "chiseled_deepslate", "deepslate"]
for g in STONE0:
    R(g, title(g), "block", 0, "Quarried stone; cut forms at the masonry table (Act 0)", MASON, "construction",
      notes="Stone family: raw, polished, bricks, cracked, mossy, tiles, chiseled, with stairs, slab and wall")
R("brick", "Brick", "item", 0, "A clay ball fired in a furnace", "minecraft:furnace", "construction")
for g in ["red_sand", "red_sandstone*", "smooth_red_sandstone*", "cut_red_sandstone*", "chiseled_red_sandstone"]:
    R(g, title(g), "block", 1, "Badlands (Frontier ring); masonry table", MASON, "construction")
for g in ["mud", "packed_mud", "mud_brick*", "muddy_mangrove_roots"]:
    R(g, title(g), "block", 1, "Mud from swamps and mangroves, or water on dirt; masonry table", MASON, "construction")
for g in ["prismarine*", "dark_prismarine*", "sea_lantern"]:
    R(g, title(g), "block", 3, "Ocean monuments (Act 3): guardians drop shards and crystals; masonry table", MASON, "construction")
R("prismarine_shard", "Prismarine Shard", "item", 3, "Guardians, in ocean monuments")
R("prismarine_crystals", "Prismarine Crystals", "item", 3, "Guardians, in ocean monuments")
for g in ["terracotta", "*_terracotta", "*_glazed_terracotta"]:
    R(g, "Terracotta", "block", 0, "Clay fired in a furnace, dyed at the masonry table; glazed by a second firing; natural in badlands", MASON, "construction")
R("*_concrete", "Concrete", "block", 0, "Concrete powder set by water", MASON, "construction")
R("*_concrete_powder", "Concrete powder", "block", 0, "Sand, gravel and a dye at the masonry table", MASON, "construction")
for g in ["netherrack", "nether_brick*", "red_nether_brick*", "cracked_nether_bricks", "chiseled_nether_bricks",
          "blackstone*", "polished_blackstone*", "chiseled_polished_blackstone", "cracked_polished_blackstone_bricks",
          "gilded_blackstone", "basalt", "polished_basalt", "soul_sand", "soul_soil", "quartz_*", "smooth_quartz*",
          "chiseled_quartz_block", "nether_sprouts", "weeping_vines*", "twisting_vines*", "shroomlight", "glowstone",
          "nether_wart_block"]:
    R(g, title(g), "block", 4, "The Nether, through the Descent (Act 4); masonry table for cut forms", MASON, "construction")
R("nether_brick", "Nether Brick", "item", 4, "Netherrack fired in a furnace", "minecraft:furnace", "construction")
R("smooth_basalt", "Smooth Basalt", "block", 2, "Amethyst geode crust (Act 2), or basalt fired", MASON, "construction")
R("quartz", "Nether Quartz", "item", 4, "Nether quartz ore", "", "mining")
R("glowstone_dust", "Glowstone Dust", "item", 4, "Glowstone, in the Nether", "", "mining")
R("obsidian", "Obsidian", "block", 4, "Lava meeting water (lava is finite); an Act 4 Tinkers pick", "", "mining",
  notes="Act 4 material (materials.md); frames never light (Frontier NetherPortalLockout)")
R("crying_obsidian", "Crying Obsidian", "block", 4, "Ruined portals and bastions; piglin barter", "", "mining")
for g in ["end_stone*", "end_stone_brick*", "purpur_*", "chorus_flower", "chorus_plant", "chorus_fruit", "popped_chorus_fruit", "end_rod"]:
    R(g, title(g), "block", 8, "The End (Act 8, Hardmode); masonry table for cut forms", MASON, "construction")

# ---------------------------------------------------------------- copper family (Act 0, forge)
for g in ["copper_block", "cut_copper*", "chiseled_copper", "copper_grate", "copper_door", "copper_trapdoor", "copper_bulb",
          "exposed_*", "weathered_*", "oxidized_*", "waxed_*"]:
    R(g, "Copper block family", "block", 0, "Copper ingots at the forge; ages exposed, weathered, oxidized; honeycomb waxes", FORGE, "smithing",
      notes="Copper bulbs are lamps that toggle on a signal (a wiring actuator, #22)")
R("lightning_rod", "Lightning Rod", "block", 0, "Copper ingots at the forge", FORGE, "smithing", notes="In-world recipe: a struck copper frame (design: Crafting)")

# ---------------------------------------------------------------- glass, wool, dyes, candles, shulker boxes
R("glass", "Glass", "block", 0, "Sand fired in a furnace", "minecraft:furnace", "construction")
R("glass_pane", "Glass Pane", "block", 0, "Glass at the workbench", WORK, "construction")
R("*_stained_glass", "Stained glass", "block", 0, "Glass and a dye at the workbench", WORK, "construction")
R("*_stained_glass_pane", "Stained glass pane", "block", 0, "Stained glass at the workbench", WORK, "construction")
R("tinted_glass", "Tinted Glass", "block", 2, "Glass and amethyst (Act 2)", WORK, "construction")
R("glass_bottle", "Glass Bottle", "item", 0, "Glass at the workbench; flask bodies are Exile Core's", WORK, "construction")
R("*_wool", "Wool", "block", 0, "Sheared from sheep; dyed at the loom", LOOM, "tailoring")
R("*_carpet", "Carpet", "block", 0, "Wool at the loom", LOOM, "tailoring")
R("*_bed", "Bed", "block", 0, "Wool and planks at the loom", LOOM, "tailoring",
  notes="A bed makes a room a bedroom (room scanner) and sets a respawn point; the world spawn is your cryopod (Frontier CryoWake)")
R("*_banner", "Banner", "block", 0, "Wool and a stick at the loom; patterns on the vanilla loom", LOOM, "tailoring")
R("*_dye", "Dye", "item", 0, "From flowers and minerals; one ingredient, so your own 1x1 grid", "", "farming")
R("candle", "Candle", "block", 0, "String and wax (#c:wax: honeycomb or Complicated Bees' beeswax)", WORK, "construction", change="recipe", mech="datapack")
R("*_candle", "Coloured candle", "block", 0, "A candle and a dye", WORK, "construction")
R("*candle_cake", "Candle cake", "block", 0, "technical block: a candle on a cake")
R("*_shulker_box", "Shulker box (coloured)", "block", 8, "Shulker shells from End cities (Act 8); dyed", WORK, "construction",
  notes="Holds only items you can't place (chest rule, #16)")
R("shulker_box", "Shulker Box", "block", 8, "Two shulker shells and a chest (Act 8)", WORK, "construction", notes="Holds only items you can't place (#16)")
R("shulker_shell", "Shulker Shell", "item", 8, "Shulkers in End cities")

# ---------------------------------------------------------------- ground, plants, flowers, water life
for g in ["dirt", "coarse_dirt", "grass_block", "dirt_path", "farmland", "gravel", "sand", "clay", "snow", "snow_block", "ice",
          "short_grass", "tall_grass", "grass", "fern", "large_fern", "dead_bush", "vine", "glow_lichen", "lily_pad", "seagrass",
          "tall_seagrass", "kelp", "kelp_plant", "dried_kelp", "dried_kelp_block", "sugar_cane", "pumpkin", "carved_pumpkin",
          "jack_o_lantern", "pumpkin_stem", "attached_pumpkin_stem", "pumpkin_seeds", "wheat", "wheat_seeds", "carrots", "potatoes",
          "beetroots", "beetroot_seeds", "hay_block", "brown_mushroom", "red_mushroom", "brown_mushroom_block",
          "red_mushroom_block", "mushroom_stem", "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip",
          "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "sunflower", "lilac",
          "rose_bush", "peony", "moss_block", "moss_carpet", "cactus", "frosted_ice", "powder_snow", "cobweb", "bone_block"]:
    R(g, title(g), "block", 0, "Overworld surface (Act 0); crops grow by climate and soil (#21)", "", "farming")
for g in ["podzol", "rooted_dirt", "hanging_roots", "big_dripleaf", "big_dripleaf_stem", "small_dripleaf", "spore_blossom",
          "cave_vines", "cave_vines_plant", "glow_berries", "sweet_berries", "sweet_berry_bush", "cocoa", "cocoa_beans", "melon",
          "melon_slice", "melon_seeds", "melon_stem", "attached_melon_stem", "pink_petals", "packed_ice", "blue_ice", "sea_pickle",
          "*coral*", "torchflower*", "pitcher_*", "sniffer_egg", "frogspawn", "turtle_egg"]:
    R(g, title(g), "block", 1, "Settling and Frontier rings, lush caves, warm oceans, sniffers (Act 1)", "", "farming")
R("mycelium", "Mycelium", "block", 7, "Mushroom fields (Reaches ring)", "", "farming")
R("wither_rose", "Wither Rose", "block", 7, "A mob slain by the Wither (Act 7)", "", "farming")
R("potted_wither_rose", "Potted Wither Rose", "block", 7, "technical block")
for f in ["ochre_froglight", "pearlescent_froglight", "verdant_froglight"]:
    R(f, title(f), "block", 4, "A frog eats a magma cube (Nether, Act 4)")

# ---------------------------------------------------------------- ores and raw materials (datapacks/exile-ores places them)
ORES = [("coal", 0, ["coal_ore", "deepslate_coal_ore"], ["coal", "coal_block"]),
        ("copper", 0, ["copper_ore", "deepslate_copper_ore"], ["raw_copper", "raw_copper_block", "copper_ingot"]),
        ("iron", 1, ["iron_ore", "deepslate_iron_ore"], ["raw_iron", "raw_iron_block", "iron_ingot", "iron_nugget", "iron_block"]),
        ("redstone", 1, ["redstone_ore", "deepslate_redstone_ore"], []),
        ("gold", 2, ["gold_ore", "deepslate_gold_ore"], ["raw_gold", "raw_gold_block", "gold_ingot", "gold_nugget", "gold_block"]),
        ("lapis", 3, ["lapis_ore", "deepslate_lapis_ore"], ["lapis_lazuli", "lapis_block"]),
        ("diamond", 6, ["deepslate_diamond_ore"], ["diamond", "diamond_block"])]
for name, act, ores, mats in ORES:
    for o in ores:
        R(o, title(o), "block", act, f"Placed only by datapacks/exile-ores (its Act {act} row); mined with an Act {act} Tinkers tool",
          "", "mining", change="worldgen", mech="datapack", notes="Recorded, not redone: world generation owns ore placement")
    for m in mats:
        R(m, title(m), "item", act, f"{name.title()} ore (Act {act}); smelted in a furnace" + (" (iron needs Hot heat: coke, #52)" if name == "iron" else ""),
          "minecraft:furnace", "smithing")
R("charcoal", "Charcoal", "item", 0, "Wood burnt in a furnace (fuel table: Fire)", "minecraft:furnace")
R("diamond_ore", "Diamond Ore", "block", 6, "Not placed: exile-ores puts diamonds in deepslate only", "", "mining", change="worldgen", mech="datapack")
R("nether_gold_ore", "Nether Gold Ore", "block", 4, "The Nether (Act 4); Nether ores are the Nether rework's (#41)", "", "mining")
R("nether_quartz_ore", "Nether Quartz Ore", "block", 4, "The Nether (Act 4)", "", "mining")
R("ancient_debris", "Ancient Debris", "block", 5, "Deep Nether (Act 5); an Act 5 Tinkers pick", "", "mining")
R("netherite_scrap", "Netherite Scrap", "item", 5, "Ancient debris smelted (Blazing heat)", "minecraft:blast_furnace", "smithing")
R("netherite_ingot", "Netherite Ingot", "item", 5, "Four scrap and four gold: the one alloy recipe (Tinkers alloying is its faster tier)", FORGE, "smithing")
R("netherite_block", "Block of Netherite", "block", 5, "Nine ingots", FORGE, "smithing")
R("amethyst_*", "Amethyst", "block", 2, "Amethyst geodes (Act 2)", "", "mining")
R("*_amethyst_bud", "Amethyst bud", "block", 2, "Grows on budding amethyst", "", "mining")
R("budding_amethyst", "Budding Amethyst", "block", 2, "Geodes only; can't be moved", "", "mining")
R("amethyst_cluster", "Amethyst Cluster", "block", 1, "Geodes under every ring; the shard's source, Act 1 for the tuning fork (#470)", "", "mining")
R("amethyst_shard", "Amethyst Shard", "item", 1, "Amethyst clusters in geodes under every ring (Act 1, the Tolling Ring's tuning fork, #470)", "", "mining")
# Emerald: a gem, never money (Ian, 2026-11-29; README rule 8). The rows are edited in docs/progression/ledger/vanilla.csv.

# ---------------------------------------------------------------- redstone and wiring
for i, n in [("redstone", "Redstone Dust"), ("redstone_wire", "Redstone Wire"), ("repeater", "Redstone Repeater"),
             ("comparator", "Redstone Comparator"), ("observer", "Observer"), ("redstone_torch", "Redstone Torch"),
             ("redstone_wall_torch", "Redstone Wall Torch")]:
    R(i, n, "item" if i == "redstone" else "block", 1, "Redstone ore (Act 1); stays craftable until wiring lands", ENG, "engineering",
      change="hook", mech="core-hook", rep="exile_core wiring (#22)",
      notes="Removed in favour of Terraria-style wiring; the dust stays as the wire and electronics material. Not cut until #22 ships")
R("redstone_block", "Block of Redstone", "block", 1, "Nine dust", FORGE, "smithing")
R("redstone_lamp", "Redstone Lamp", "block", 1, "Actuator: a lamp wired to a trigger", ENG, "engineering")
R("lever", "Lever", "block", 0, "Trigger (wiring, #22)", WORK, "engineering")
R("light_weighted_pressure_plate", "Light Weighted Pressure Plate", "block", 2, "Gold (Act 2); a trigger", FORGE, "engineering")
R("heavy_weighted_pressure_plate", "Heavy Weighted Pressure Plate", "block", 1, "Iron (Act 1); a trigger", FORGE, "engineering")
R("target", "Target", "block", 1, "Hay and redstone; a trigger", WORK, "engineering")
R("tripwire_hook", "Tripwire Hook", "block", 1, "Iron and planks; a trigger", WORK, "engineering")
R("tripwire", "Tripwire", "block", 1, "technical block: string between hooks")
R("daylight_detector", "Daylight Detector", "block", 4, "Quartz (Act 4); a sensor trigger", ENG, "engineering")
R("piston", "Piston", "block", 1, "Iron and redstone; an actuator", ENG, "engineering")
R("sticky_piston", "Sticky Piston", "block", 1, "A piston and slime", ENG, "engineering")
R("piston_head", "Piston Head", "block", 1, "technical block")
R("moving_piston", "Moving Piston", "block", 1, "technical block")
R("note_block", "Note Block", "block", 1, "Planks and redstone", CARP, "construction")
R("dispenser", "Dispenser", "block", 1, "Cobblestone, string and redstone (recipe rewritten: the bow is cut)", ENG, "engineering",
  change="recipe", mech="datapack", notes="Also overrides Incendium's minecraft:dispenser")
R("dropper", "Dropper", "block", 1, "Cobblestone and redstone", ENG, "engineering")
R("hopper", "Hopper", "block", 1, "Iron and a chest; still an ingredient in 21 recipes", ENG, "engineering",
  notes="An ingredient only: placed, it moves nothing (Exile Core's RetiredHopperMixin, #959); create:chute and create:andesite_funnel move items")
R("hopper_minecart", "Minecart with Hopper", "item", "-", "Cut: a hopper that moves nothing", change="cut", mech="datapack",
  rep="create:chute and create:andesite_funnel", notes="Recipe removed (#959); structure loot rolls the act's materials instead")
R("crafter", "Crafter", "block", "-", "Cut: Create's crafters do this job", change="cut", mech="datapack",
  rep="create:mechanical_crafter", notes="Automation is one pattern system (Create's crafters); recipe removed (#959), no recipe takes it")
R("tnt", "TNT", "block", 1, "Gunpowder and sand", ENG, "engineering")
R("tnt_minecart", "Minecart with TNT", "item", 1, "TNT on a minecart", ENG, "engineering")
R("sculk_sensor", "Sculk Sensor", "block", 6, "The Deep Dark (Act 6); a vibration trigger")
R("calibrated_sculk_sensor", "Calibrated Sculk Sensor", "block", 6, "A sculk sensor and amethyst", ENG, "engineering")
for i, n, act, gate in [("rail", "Rail", 1, "Iron and sticks"), ("powered_rail", "Powered Rail", 2, "Gold (Act 2)"),
                        ("detector_rail", "Detector Rail", 1, "Iron and a pressure plate"), ("activator_rail", "Activator Rail", 1, "Iron and a redstone torch"),
                        ("minecart", "Minecart", 1, "Five iron"), ("chest_minecart", "Minecart with Chest", 1, "A minecart and a chest"),
                        ("furnace_minecart", "Minecart with Furnace", 1, "A minecart and a furnace")]:
    R(i, n, "item" if "minecart" in i else "block", act, gate, ENG, "engineering",
      notes="Rails carry Create's cart contraptions; trains take bulk haulage at Act 5 (design call: rails)")

# ---------------------------------------------------------------- stations and utility blocks
R("crafting_table", "Crafting Table", "block", 0, "Planks; the vanilla grid", WORK, "construction", change="hook", mech="core-hook",
  rep="exile:workbench and the crafting stump (#20)", notes="The grid stays but stations take over; an ingredient in 23 recipes")
R("furnace", "Furnace", "block", 0, "Cobblestone; reads the heat ladder (Fire; Hot with coke)", MASON, "construction")
R("blast_furnace", "Blast Furnace", "block", 1, "Iron, a furnace and smooth stone; the same ore recipes, faster", MASON, "smithing")
R("smoker", "Smoker", "block", 0, "Logs and a furnace; the same food recipes, faster", KITCH, "cooking")
R("campfire", "Campfire", "block", 0, "Sticks, logs and coal; campfire cooking", "", "cooking")
R("soul_campfire", "Soul Campfire", "block", 4, "Soul soil (Nether)", "", "cooking")
R("torch", "Torch", "block", 0, "A stick and coal")
R("wall_torch", "Wall Torch", "block", 0, "technical block")
R("soul_torch", "Soul Torch", "block", 4, "Soul soil (Nether)")
R("soul_wall_torch", "Soul Wall Torch", "block", 4, "technical block")
R("lantern", "Lantern", "block", 1, "Iron nuggets and a torch", FORGE, "smithing")
R("soul_lantern", "Soul Lantern", "block", 4, "Iron nuggets and a soul torch", FORGE, "smithing")
R("chain", "Chain", "block", 1, "Iron", FORGE, "smithing")
R("iron_bars", "Iron Bars", "block", 1, "Iron", FORGE, "smithing")
R("iron_door", "Iron Door", "block", 1, "Iron; an actuator", FORGE, "smithing")
R("iron_trapdoor", "Iron Trapdoor", "block", 1, "Iron; an actuator", FORGE, "smithing")
R("ladder", "Ladder", "block", 0, "Sticks", CARP, "construction")
R("scaffolding", "Scaffolding", "block", 1, "Bamboo and string", CARP, "construction")
R("chest", "Chest", "block", 0, "Planks; holds items you can't place", CARP, "construction", change="hook", mech="core-hook",
  rep="exile_core stockpiles for blocks (#16)", notes="Chests stay; they refuse placeable blocks once the hook lands")
R("trapped_chest", "Trapped Chest", "block", 1, "A chest and a tripwire hook", CARP, "construction", change="hook", mech="core-hook", rep="exile_core stockpiles for blocks (#16)")
R("barrel", "Barrel", "block", 0, "Planks and slabs; items only", CARP, "construction", change="hook", mech="core-hook", rep="exile_core stockpiles for blocks (#16)")
R("ender_chest", "Ender Chest", "block", 8, "Obsidian, an eye of ender and a shulker shell (recipe rewritten)", ARC, "arcana", change="recipe", mech="datapack",
  notes="Personal dimensional storage waits for the End; items only (#16)")
R("bundle", "Bundle", "item", 1, "Experimental in 1.21.1: no recipe in the game", change="hide", rep="sophisticatedbackpacks:backpack",
  notes="Not offered; backpacks are the carrying path (#95)")
R("bookshelf", "Bookshelf", "block", 0, "Planks and books", CARP, "construction")
R("chiseled_bookshelf", "Chiseled Bookshelf", "block", 0, "Planks and slabs", CARP, "construction")
R("lectern", "Lectern", "block", 0, "Slabs and a bookshelf", CARP, "construction")
R("loom", "Loom", "block", 0, "Planks and string; banner patterns", LOOM, "tailoring", change="hook", mech="core-hook", rep="exile:loom (#20)",
  notes="Wave 3: two looms for one job; banner patterns fold into the exile:loom station, then the vanilla loom is hidden")
R("cartography_table", "Cartography Table", "block", 0, "Paper and planks", SURV, "exploration", change="hook", mech="core-hook",
  rep="exile:survey_desk and the Ledger map (#51)")
R("fletching_table", "Fletching Table", "block", 0, "Flint and planks; the fletcher's work block", CARP, "construction")
R("smithing_table", "Smithing Table", "block", 1, "Iron and planks; trims only", FORGE, "smithing", notes="Netherite upgrades removed by the gear family")
R("grindstone", "Grindstone", "block", 0, "Sticks, a slab and planks; pays no XP (orbs never spawn)", WORK, "smithing")
R("stonecutter", "Stonecutter", "block", 0, "Iron and stone", MASON, "construction", change="hook", mech="core-hook",
  rep="exile:masonry_table (#20)", notes="The stonecutting recipes become the masonry table's")
R("composter", "Composter", "block", 0, "Slabs; compost feeds soil nitrogen (#21)", CARP, "farming")
R("cauldron", "Cauldron", "block", 1, "Iron; the alchemy bench's cauldron", FORGE, "alchemy")
for c in ("water_cauldron", "lava_cauldron", "powder_snow_cauldron"):
    R(c, title(c), "block", 1, "technical block: a filled cauldron")
R("brewing_stand", "Brewing Stand", "block", "-", "Recipe already disabled in Exile Core's data", change="cut", mech="datapack",
  rep="exile_core:alchemy_bench and the alchemist cauldron (flasks)", notes="mods/exile-core/.../data/minecraft/recipe/brewing_stand.json; not duplicated here")
R("enchanting_table", "Enchanting Table", "block", 6, "Obsidian, diamonds and a book (Act 6); its screen becomes the Apothic-Tinkers bridge", ARC, "arcana",
  change="hook", mech="core-hook", rep="Apothic Enchanting through Exile Tinkers' bridge, paid in Resonance (#6)", notes="The gear family owns Apothic Enchanting and may move its act")
R("anvil", "Anvil", "block", 1, "Iron blocks; XP costs become Resonance, repair is Tinkers repair", FORGE, "smithing", change="hook", mech="core-hook",
  rep="Resonance costs through XpBridge; Tinkers repair (#6, #37)")
R("chipped_anvil", "Chipped Anvil", "block", 1, "A worn anvil", FORGE, "smithing")
R("damaged_anvil", "Damaged Anvil", "block", 1, "A worn anvil", FORGE, "smithing")
R("bell", "Bell", "block", 2, "Gold (Act 2); hangs in villages", FORGE, "smithing")
R("jukebox", "Jukebox", "block", 2, "Planks and amethyst (recipe rewritten from diamond)", CARP, "construction", change="recipe", mech="datapack")
R("flower_pot", "Flower Pot", "block", 0, "Bricks", MASON, "construction")
R("decorated_pot", "Decorated Pot", "block", 0, "Bricks or pottery sherds", MASON, "construction")
R("painting", "Painting", "item", 0, "Sticks and wool", CARP, "construction")
R("item_frame", "Item Frame", "item", 0, "Sticks and leather", CARP, "construction")
R("glow_item_frame", "Glow Item Frame", "item", 1, "An item frame and glow ink", CARP, "construction")
R("armor_stand", "Armor Stand", "item", 0, "Sticks and a slab; displays Tinkers armor", CARP, "construction")
R("beehive", "Beehive", "block", 1, "Planks and honeycomb: the Act 1 skep before the apiary (Act 2)", CARP, "farming", change="gate", mech="none", notes="Nature's mechanic:vanilla_bees row; wild nests stay Act 0")
R("bee_nest", "Bee Nest", "block", 0, "Wild, in birch and flower forests", "", "farming")
R("honeycomb", "Honeycomb", "item", 0, "Sheared from hives", "", "farming")
R("honeycomb_block", "Honeycomb Block", "block", 0, "Four honeycomb", WORK, "construction")
R("honey_block", "Honey Block", "block", 0, "Honey bottles", WORK, "construction")
R("slime_block", "Slime Block", "block", 1, "Slime balls", WORK, "construction")
R("sponge", "Sponge", "block", 3, "Elder guardians (ocean monuments)")
R("wet_sponge", "Wet Sponge", "block", 3, "Ocean monuments")
R("beacon", "Beacon", "block", 7, "A Nether Star (Act 7) on obsidian; a built pyramid tunes its effect", ARC, "arcana",
  notes="Area effects as a verb on a built pyramid (design: in-world recipes)")
R("conduit", "Conduit", "block", 2, "A heart of the sea (buried treasure, Act 2) and nautilus shells", ARC, "arcana")
R("end_crystal", "End Crystal", "item", 8, "Glass, an eye and a ghast tear; respawns the dragon", ARC, "arcana")
R("respawn_anchor", "Respawn Anchor", "block", 5, "Crying obsidian and glowstone; a Nether respawn point", ARC, "arcana",
  notes="Design call: kept (Frontier's CryoWake honours anchors); also an ingredient in Power Loader chunk loaders and Oritech's spawner")
R("lodestone", "Lodestone", "block", 5, "Netherite (Act 5)", MASON, "exploration", change="hook", mech="core-hook", rep="the Ledger map (#51)")
R("spawner", "Monster Spawner", "block", 1, "Dungeons only; can't be picked up", change="hide", rep="fauna rules (#21)",
  notes="Hook: dungeon spawners burn out after a set number of spawns (nothing infinite before Act 7)")
R("trial_spawner", "Trial Spawner", "block", 3, "Trial chambers only", change="hide", rep="fauna rules (#21)", notes="Hook: finite waves")
R("vault", "Vault", "block", 3, "Trial chambers only; opened with a trial key", change="hide", rep="its loot table (Act 3, ominous Act 5)")

# ---------------------------------------------------------------- items the gear family does not own
R("bucket", "Bucket", "item", 1, "Iron (Act 1)", FORGE, "smithing")
for b in ("water_bucket", "lava_bucket", "milk_bucket", "powder_snow_bucket", "cod_bucket", "salmon_bucket", "pufferfish_bucket",
          "tropical_fish_bucket", "axolotl_bucket", "tadpole_bucket"):
    R(b, title(b), "item", 1, "A filled bucket; water and lava sources are finite (game rules, exile-world)")
R("brush", "Brush", "item", 0, "Copper, a feather and a stick; archaeology", WORK, "exploration")
R("spyglass", "Spyglass", "item", 2, "Copper and amethyst (Act 2)", WORK, "exploration")
R("clock", "Clock", "item", 2, "Gold (Act 2)", FORGE, "engineering")
R("compass", "Compass", "item", 1, "Iron and redstone; also a Create and Tinkers ingredient", SURV, "exploration", change="hook", mech="core-hook", rep="the Ledger map (#51)")
R("recovery_compass", "Recovery Compass", "item", 6, "Echo shards (Act 6)", SURV, "exploration", change="hook", mech="core-hook", rep="the Ledger map (#51)")
R("lodestone_compass", "Lodestone Compass", "item", 5, "A compass used on a lodestone", SURV, "exploration", change="hook", mech="core-hook", rep="the Ledger map (#51)")
R("map", "Empty Map", "item", 1, "Paper and a compass", SURV, "exploration", change="hook", mech="core-hook", rep="the Ledger map (#51)",
  notes="Explorer maps from loot stay until the Ledger draws them")
R("filled_map", "Map", "item", 1, "A used map", SURV, "exploration", change="hook", mech="core-hook", rep="the Ledger map (#51)")
R("lead", "Lead", "item", 0, "String and a slime ball", WORK, "farming")
R("name_tag", "Name Tag", "item", 0, "Loot only")
R("saddle", "Saddle", "item", 0, "Loot only; riding is the Act 0-1 vehicle")
R("carrot_on_a_stick", "Carrot on a Stick", "item", 0, "A rod from #c:tools/fishing_rod (Tinkers' rod) and a carrot", WORK, "farming", change="recipe", mech="datapack", notes="The vanilla rod is cut (gear)")
R("stick", "Stick", "item", 0, "Planks")
R("bowl", "Bowl", "item", 0, "Planks", CARP, "construction")
R("paper", "Paper", "item", 0, "Sugar cane", WORK, "construction")
R("book", "Book", "item", 0, "Paper and leather", WORK, "construction")
R("writable_book", "Book and Quill", "item", 0, "A book, ink and a feather", WORK, "construction")
R("written_book", "Written Book", "item", 0, "A signed book; lore books are logged in the Ledger (#45)")
R("enchanted_book", "Enchanted Book", "item", 6, "Only from the bridged table; vanilla enchantments don't go on Tinkers gear", change="hook", mech="core-hook",
  rep="Tinkers modifier crystals (gear, #6)", notes="Removed from every vanilla loot table (plain books instead)")
R("experience_bottle", "Bottle o' Enchanting", "item", "-", "No vanilla XP", change="cut", mech="datapack", rep="exile_core skill XP; Resonance",
  notes="Removed from loot (coins instead); other mods' recipes that use it are their families'")
R("knowledge_book", "Knowledge Book", "item", 0, "Creative only", change="hide", notes="Recipe cards replace it (#20)")
R("firework_rocket", "Firework Rocket", "item", 1, "Paper and gunpowder", ALCH, "alchemy")
R("firework_star", "Firework Star", "item", 1, "Gunpowder and a dye", ALCH, "alchemy")
R("fire_charge", "Fire Charge", "item", 4, "Blaze powder, coal and gunpowder", ALCH, "alchemy")
R("snowball", "Snowball", "item", 0, "Snow")
R("egg", "Egg", "item", 0, "Chickens", "", "farming")
R("bone_meal", "Bone Meal", "item", 0, "Bones; phosphorus for the soil (#21)", "", "farming")
R("sugar", "Sugar", "item", 0, "Sugar cane", KITCH, "cooking")
R("potion", "Potion (water bottle)", "item", 0, "A glass bottle of water; brewed potions are not made",
  notes="Kept for the water bottle (mud, concrete); brewed effects are Exile Core flasks")
R("splash_potion", "Splash Potion", "item", 0, "Not brewed (no brewing stand)", change="hide", rep="exile_core:flask (Splash finish)")
R("lingering_potion", "Lingering Potion", "item", 0, "Not brewed (no brewing stand)", change="hide", rep="exile_core:flask (Lingering finish)")
R("ominous_bottle", "Ominous Bottle", "item", 2, "Raid captains and vaults; drunk for a raid or trial omen",
  notes="Kept as the deliberate raid call; Core's congruency treats it as a raid trigger, not food")
R("totem_of_undying", "Totem of Undying", "item", 2, "Evokers (mansions, raids)")
R("heart_of_the_sea", "Heart of the Sea", "item", 2, "Buried treasure (Act 2)", "", "exploration")
R("nautilus_shell", "Nautilus Shell", "item", 1, "Fishing treasure and drowned", "", "fishing")
R("turtle_scute", "Turtle Scute", "item", 1, "Baby turtles growing up, on beaches", "", "farming")
R("scute", "Scute", "item", 1, "Legacy id of the turtle scute")
R("armadillo_scute", "Armadillo Scute", "item", 1, "Armadillos, savanna and badlands", "", "farming", notes="Wolf armor is the gear family's row")
R("goat_horn", "Goat Horn", "item", 3, "Goats on the peaks")
R("breeze_rod", "Breeze Rod", "item", 3, "Breezes in trial chambers")
R("wind_charge", "Wind Charge", "item", 3, "Breeze rods", ALCH, "alchemy")
R("heavy_core", "Heavy Core", "block", 5, "Ominous vaults (Act 5)", notes="Exile Tinkers' hammer (mace) head material: the gear family's call")
R("trial_key", "Trial Key", "item", 3, "Trial spawners")
R("ominous_trial_key", "Ominous Trial Key", "item", 5, "Ominous trial spawners")
R("echo_shard", "Echo Shard", "item", 6, "Ancient cities (Act 6)")
R("disc_fragment_5", "Disc Fragment", "item", 6, "Ancient cities")
R("nether_star", "Nether Star", "item", 7, "The Wither (Act 7)", notes="The first infinite sources (Act 7)")
R("dragon_egg", "Dragon Egg", "block", 8, "The Ender Dragon (Act 8): a trophy")
R("dragon_breath", "Dragon's Breath", "item", 8, "Bottled from the dragon", "", "alchemy")
R("ender_pearl", "Ender Pearl", "item", 1, "Endermen")
R("ender_eye", "Eye of Ender", "item", 4, "A pearl and blaze powder (Act 4); flies toward the nearest Sealed Gate; the End portal waits for Act 8 (hook)", ALCH, "alchemy")
R("blaze_rod", "Blaze Rod", "item", 4, "Blazes (Nether fortresses)")
R("blaze_powder", "Blaze Powder", "item", 4, "Blaze rods; Blazing heat", "", "alchemy")
R("ghast_tear", "Ghast Tear", "item", 4, "Ghasts")
R("magma_cream", "Magma Cream", "item", 4, "Magma cubes", "", "alchemy")
R("magma_block", "Magma Block", "block", 1, "Ocean floors and ravines; magma cream")
R("nether_wart", "Nether Wart", "item", 4, "Fortress gardens", "", "farming")
R("fermented_spider_eye", "Fermented Spider Eye", "item", 0, "A spider eye, sugar and a mushroom", ALCH, "alchemy")
R("glistering_melon_slice", "Glistering Melon Slice", "item", 2, "Gold nuggets and a melon slice", ALCH, "alchemy")
R("golden_carrot", "Golden Carrot", "item", 2, "Gold nuggets and a carrot", KITCH, "cooking")
R("golden_apple", "Golden Apple", "item", 2, "Gold ingots and an apple", KITCH, "cooking")
R("enchanted_golden_apple", "Enchanted Golden Apple", "item", 5, "Loot only (bastions, Act 5)")
for m in ("rotten_flesh", "bone", "string", "spider_eye", "gunpowder", "feather", "leather", "rabbit_hide", "rabbit_foot", "ink_sac",
          "phantom_membrane", "flint", "clay_ball"):
    R(m, title(m), "item", 0, "A mob drop or gathered (Act 0)")
R("slime_ball", "Slime Ball", "item", 1, "Slimes in swamps and slime chunks")
R("glow_ink_sac", "Glow Ink Sac", "item", 1, "Glow squids")
for f in ("apple", "baked_potato", "beef", "beetroot", "beetroot_soup", "bread", "cake", "carrot", "chicken", "cod", "cooked_beef",
          "cooked_chicken", "cooked_cod", "cooked_mutton", "cooked_porkchop", "cooked_rabbit", "cooked_salmon", "cookie",
          "honey_bottle", "mushroom_stew", "mutton", "poisonous_potato", "porkchop", "potato", "pufferfish", "pumpkin_pie",
          "rabbit", "rabbit_stew", "salmon", "suspicious_stew", "tropical_fish"):
    R(f, title(f), "item", 0, "Food: raw from the world, cooked at the kitchen (Exile Core food table: foods/vanilla.json)", KITCH, "cooking")
R("pumpkin_pie", "Pumpkin Pie", "item", 0, "Farmer's Delight's pie on a crust (or four slices); vanilla's crust-less recipe removed", KITCH, "cooking",
  change="recipe", mech="datapack", notes="Food family's request")
for i in ("music_disc_13", "music_disc_cat", "music_disc_blocks", "music_disc_chirp", "music_disc_far", "music_disc_mall",
          "music_disc_mellohi", "music_disc_stal", "music_disc_strad", "music_disc_wait", "music_disc_ward", "music_disc_11"):
    R(i, "Music disc", "item", 1, "Dungeons; creepers slain by skeletons")
for i, a in (("music_disc_otherside", 3), ("music_disc_relic", 3), ("music_disc_creator", 3), ("music_disc_creator_music_box", 3),
             ("music_disc_precipice", 3), ("music_disc_pigstep", 5), ("music_disc_5", 6)):
    R(i, "Music disc", "item", a, "Rare loot of its structure")
R("*pottery_sherd", "Pottery sherd", "item", 1, "Archaeology: brush suspicious sand and gravel", "", "exploration")
R("*pottery_shard", "Pottery sherd (legacy id)", "item", 1, "Legacy id")
R("pottery_shard_*", "Pottery sherd (legacy id)", "item", 1, "Legacy id")
R("suspicious_sand", "Suspicious Sand", "block", 1, "Desert temples and wells, ocean ruins", "", "exploration")
R("suspicious_gravel", "Suspicious Gravel", "block", 1, "Trail ruins and cold ocean ruins", "", "exploration")
for i, a in (("creeper_banner_pattern", 0), ("skull_banner_pattern", 4), ("flower_banner_pattern", 0), ("globe_banner_pattern", 1),
             ("mojang_banner_pattern", 5), ("piglin_banner_pattern", 5), ("flow_banner_pattern", 3), ("guster_banner_pattern", 3)):
    R(i, "Banner pattern", "item", a, "A loom pattern", LOOM, "tailoring")
R("ominous_banner", "Ominous Banner", "block", 1, "Raid captains")
for i, a in (("skeleton_skull", 0), ("skeleton_wall_skull", 0), ("zombie_head", 0), ("zombie_wall_head", 0), ("creeper_head", 0),
             ("creeper_wall_head", 0), ("player_head", 0), ("player_wall_head", 0), ("piglin_head", 4), ("piglin_wall_head", 4),
             ("wither_skeleton_skull", 4), ("wither_skeleton_wall_skull", 4), ("dragon_head", 8), ("dragon_wall_head", 8)):
    R(i, "Mob head", "block", a, "A charged creeper's kill, or the mob's own rare drop; a trophy (furniture)")
for g in ("sculk", "sculk_vein", "sculk_catalyst", "sculk_shrieker"):
    R(g, title(g), "block", 6, "The Deep Dark (Act 6)", "", "mining")
R("reinforced_deepslate", "Reinforced Deepslate", "block", 6, "Ancient city frames; unbreakable", change="hide", notes="Creative only")
R("end_portal_frame", "End Portal Frame", "block", 8, "The Sealed Gates (Hardlands); eyes light it only from Act 8 (hook)", change="hook", mech="core-hook",
  rep="Frontier: the End opens after the Wither (Act 8)")
for t in ("end_portal", "end_gateway"):
    R(t, title(t), "block", 8, "technical block")
R("nether_portal", "Nether Portal", "block", "-", "Frames never light (Frontier NetherPortalLockout)", change="cut", mech="core-hook", rep="the Descent under the Sunken Foundry")
R("fire", "Fire", "block", 0, "technical block")
R("soul_fire", "Soul Fire", "block", 4, "technical block")
for t in ("air", "cave_air", "void_air", "water", "lava", "bubble_column"):
    R(t, title(t), "block", 0, "technical block")
R("infested_*", "Infested block", "block", 1, "Strongholds and mountains; hides a silverfish", change="hide", notes="Worldgen only")
R("petrified_oak_slab", "Petrified Oak Slab", "block", 0, "Legacy block", change="hide", rep="minecraft:oak_slab")
for t in ("bedrock", "barrier", "light", "structure_void", "structure_block", "jigsaw", "command_block", "chain_command_block",
          "repeating_command_block", "command_block_minecart", "debug_stick"):
    R(t, title(t), "block", 0, "Creative or admin only", change="hide")
R("*_spawn_egg", "Spawn egg", "item", 0, "Creative only", change="hide", notes="Every mob has its own mob: row")
for e in ("absorption", "bad_omen", "blindness", "darkness", "fire_resistance", "glowing", "harming", "haste", "hunger", "instant_damage",
          "invisibility", "levitation", "mining_fatigue", "nausea", "poison", "regeneration", "resistance", "slowness", "strength",
          "strong_harming", "strong_healing", "unluck", "weakness", "wither", "potion_lingering", "potion_splash"):
    R(e, title(e), "effect", 0, "Not an item: an effect or potion id named in other mods' loot (harvested by build.py)",
      notes="Brewed effects come from Exile Core flasks")
R("antique_map", "Antique map", "item", 1, "Not a vanilla item: named by another mod's loot")
R("crossbow_rope_arrow", "Rope arrow", "item", 1, "Not a vanilla item: named by another mod's data under a minecraft id")
R("set_spawn", "Respawn point set", "effect", 0, "Not an item: a lang key (the 'respawn point set' message)")
R("sign", "Sign", "block", 0, "Not an item: a legacy lang key for signs")
R("smithing_template", "Smithing Template", "item", 1, "Not an item: the lang label shared by every smithing template", notes="The templates themselves are the gear family's")
R("written_book_tattered", "Tattered book", "item", 0, "Not a vanilla item: named by another mod's loot")

# ---------------------------------------------------------------- mobs
LOOTED = ("zombie", "zombie_villager", "husk", "pig", "polar_bear", "witch", "vindicator", "evoker")
MOBS = [
 ("pig", 0, "Wake ring grasslands", "Livestock: feed, space and shelter (#21); pork, and lard (naturalist:fat, loot)"), ("cow", 0, "grasslands", "Livestock; milk, beef, hide"),
 ("sheep", 0, "grasslands", "Livestock; wool, mutton"), ("chicken", 0, "grasslands", "Livestock; eggs, feathers"), ("rabbit", 0, "plains, deserts, snow", ""),
 ("horse", 0, "plains, savanna", "The Act 0-1 mount and cart puller"), ("donkey", 0, "plains, savanna", "Pack animal"), ("mule", 0, "bred", ""),
 ("cat", 0, "villages, swamp huts", "Morning gifts"), ("wolf", 0, "forests, taiga", "Tamed companion"), ("bat", 0, "caves", "Cave life; drops nothing"),
 ("squid", 0, "oceans and rivers", ""), ("cod", 0, "oceans", "Fish follow water temperature (#21)"), ("salmon", 0, "rivers, cold oceans", ""),
 ("bee", 0, "flower and birch forests", "Genetics may move to Complicated Bees"), ("snow_golem", 0, "player-built", ""),
 ("fox", 1, "taiga (Settling ring)", ""), ("glow_squid", 1, "underwater caves", ""), ("tropical_fish", 1, "warm oceans", ""),
 ("pufferfish", 1, "warm oceans", ""), ("dolphin", 1, "oceans", ""), ("turtle", 1, "beaches", "Scutes"), ("axolotl", 1, "lush caves", ""),
 ("frog", 1, "swamps (Settling ring)", "Froglights from magma cubes"), ("tadpole", 1, "frogspawn", ""), ("llama", 1, "savanna, windswept hills", "Pack animal"),
 ("sniffer", 1, "hatched from a sniffer egg (ocean ruins)", "Digs ancient seeds"), ("armadillo", 1, "savanna and badlands", "Scutes"),
 ("allay", 1, "pillager outposts and mansions (caged)", "Item fetcher"), ("skeleton_horse", 1, "lightning traps", ""), ("zombie_horse", 1, "unused in survival", ""),
 ("goat", 3, "peaks (Frontier ring)", "Horns"), ("parrot", 3, "jungles", ""), ("ocelot", 3, "jungles", ""), ("camel", 3, "deserts and their villages", "Two-seat mount"),
 ("panda", 5, "bamboo forests (Hardlands ring)", ""), ("polar_bear", 5, "snow and ice (Hardlands ring)", "Fat for the Hearthblood draught, and fur (loot)"), ("mooshroom", 7, "mushroom fields (Reaches ring)", ""),
 ("zombie", 0, "everywhere at night; level by ring (Exile Core)", "Rare drop is copper, not iron (loot)"),
 ("skeleton", 0, "everywhere at night", "Its bow is the gear family's spawn equipment"), ("spider", 0, "everywhere at night", ""), ("creeper", 0, "everywhere at night", ""),
 ("drowned", 0, "oceans and rivers", "Tridents become Exile Tinkers spear parts (gear hook)"),
 ("zombie_villager", 0, "everywhere at night", "Rare drop copper; Weakness (a rot oil coating) and a golden apple cure it; curing gives no discounts (Commons)"),
 ("phantom", 0, "the sky, after nights without sleep", "Fatigue folds into the home multiplier (#16)"),
 ("slime", 1, "swamps and slime chunks", ""), ("witch", 1, "swamp huts and at night", "Drops redstone, not glowstone (loot)"), ("enderman", 1, "everywhere at night", "Pearls"),
 ("endermite", 1, "thrown pearls", ""), ("cave_spider", 1, "mineshafts", ""), ("silverfish", 1, "strongholds, infested stone", ""),
 ("pillager", 1, "outposts and patrols", "Raids become pollution raids (hook)"), ("vindicator", 2, "woodland mansions, raids", "Coins, not emeralds"),
 ("evoker", 2, "woodland mansions, raids", "Totem; coins, not emeralds"), ("vex", 2, "summoned by evokers", ""), ("ravager", 2, "raids", ""),
 ("illusioner", 2, "unused in survival", ""), ("giant", 0, "unused in survival", ""),
 ("husk", 3, "deserts (Frontier ring)", "Rare drop is copper, as the zombie's (loot)"), ("guardian", 3, "ocean monuments", ""), ("bogged", 3, "swamps and trial chambers", ""),
 ("breeze", 3, "trial chambers", "Wind charges"), ("stray", 5, "snow and ice (Hardlands ring)", ""),
 ("blaze", 4, "Nether fortresses", "Blazing heat"), ("ghast", 4, "the Nether", ""), ("magma_cube", 4, "the Nether", ""), ("piglin", 4, "the Nether", "Barters (loot act 5)"),
 ("zombified_piglin", 4, "the Nether", ""), ("hoglin", 4, "crimson forests", ""), ("zoglin", 4, "zombified hoglins", ""), ("strider", 4, "lava seas", "Mount"),
 ("wither_skeleton", 4, "Nether fortresses", "Skulls summon the Wither"), ("piglin_brute", 5, "bastions", ""),
 ("shulker", 8, "End cities", ""), ("trader_llama", 1, "with the wandering trader", "Joins the Commons caravan (hook)"),
]
for m, act, where, notes in MOBS:
    R(f"mob:minecraft:{m}", title(m), "mob", act, f"Spawns: {where}", notes=notes,
      change="loot" if m in LOOTED else "keep", mech="datapack" if m in LOOTED else "none")
R("mob:minecraft:villager", "Villager", "mob", 0, "Villages; becomes Commons' townsperson", change="hook", mech="core-hook",
  rep="exile_commons townsperson (#25); trading over shop counters (#26)", notes="Vanilla trade tables, cure discounts and bread-breeding go")
R("mob:minecraft:wandering_trader", "Wandering Trader", "mob", 1, "Wanders in near players", change="hook", mech="core-hook",
  rep="Commons caravan merchant between settlements (#29)")
R("mob:minecraft:iron_golem", "Iron Golem", "mob", 1, "Villages", change="hook", mech="core-hook", rep="Commons town guards; no villager-summoned golems (#25)",
  notes="Golem farms would be infinite iron before Act 7")
R("mob:minecraft:elder_guardian", "Elder Guardian", "boss", 3, "Ocean monuments (three each)", notes="The monument's mini-boss; wet sponges and the tide trim")
R("mob:minecraft:warden", "The Warden", "boss", 6, "Ancient cities, called by a Sculk Tuning Bell", change="hook", mech="core-hook",
  rep="Frontier boss fight: fixed arena, boss bar, guaranteed core", notes="The Act 6 boss")
R("mob:minecraft:wither", "The Wither", "boss", 7, "The Nether fortress altar", change="hook", mech="core-hook", rep="Frontier boss fight: fixed arena, guaranteed Nether Star", notes="The Act 7 boss")
R("mob:minecraft:ender_dragon", "The Ender Dragon", "boss", 8, "The End", change="hook", mech="core-hook", rep="Frontier boss fight; its death starts Hardmode (the Second Starfall)", notes="The Act 8 boss")

# ---------------------------------------------------------------- structures and dimensions
STRUCT = [("village_plains", 0, "Generation off (#2698); Commons settlements replace villages", "worldgen"),
          ("village_desert", 1, "Generation off (#2698); Commons settlements replace villages", "worldgen"), ("village_savanna", 1, "Generation off (#2698); Commons settlements replace villages", "worldgen"),
          ("village_snowy", 1, "Generation off (#2698); Commons settlements replace villages", "worldgen"), ("village_taiga", 1, "Generation off (#2698); Commons settlements replace villages", "worldgen"),
          ("pillager_outpost", 1, "Loot act 1: crossbows become bow-limb casts", "loot"),
          ("ruined_portal", 1, "Loot act 1: gold gear becomes casts, gold becomes iron; frames can't be lit", "loot"),
          ("ruined_portal_desert", 1, "As ruined portals", "loot"), ("ruined_portal_jungle", 1, "As ruined portals", "loot"),
          ("ruined_portal_mountain", 1, "As ruined portals", "loot"), ("ruined_portal_ocean", 1, "As ruined portals", "loot"),
          ("ruined_portal_swamp", 1, "As ruined portals", "loot"), ("ruined_portal_nether", 4, "As ruined portals", "loot"),
          ("mineshaft", 1, "Loot act 1 (YUNG's Better Mineshafts rebuilds it)", "loot"), ("mineshaft_mesa", 1, "Loot act 1", "loot"),
          ("shipwreck", 1, "Loot act 1; treasure maps lead to buried treasure", "loot"), ("shipwreck_beached", 1, "Loot act 1", "loot"),
          ("ocean_ruin_cold", 1, "Loot and archaeology act 1", "loot"), ("ocean_ruin_warm", 1, "Loot and archaeology act 1", "loot"),
          ("buried_treasure", 2, "Loot act 2: the heart of the sea", "loot"), ("swamp_hut", 1, "A witch and a cat; no chest", "keep"),
          ("mansion", 2, "Loot act 2; evokers and vindicators", "loot"), ("desert_pyramid", 3, "Loot act 3 (Frontier-ring deserts)", "loot"),
          ("jungle_pyramid", 3, "Loot act 3", "loot"), ("trail_ruins", 3, "Archaeology act 3", "loot"), ("igloo", 5, "Loot act 5 (Hardlands snow)", "loot"),
          ("monument", 3, "Guardians and three elder guardians; gold blocks inside", "keep"),
          ("trial_chambers", 3, "Loot act 3, ominous vaults act 5; vaults give mace parts (the heavy core)", "loot"),
          ("stronghold", 4, "Loot act 4; the End portal waits for Act 8", "loot"), ("ancient_city", 6, "Loot act 6; the Warden's arena", "loot"),
          ("fortress", 4, "Loot act 4; the Wither's altar (Act 7)", "loot"), ("nether_fossil", 4, "Bone blocks", "keep"),
          ("bastion_remnant", 5, "Loot act 5; piglin brutes", "loot"), ("end_city", 8, "Loot act 8; elytra item frames become wing membranes (hook)", "loot")]
for s, act, gate, ch in STRUCT:
    R(f"structure:minecraft:{s}", title(s), "structure", act, gate, change=ch, mech="datapack" if ch in ("loot", "worldgen") else "none",
      notes="Loot tables in datapacks/exile-progression/data/minecraft/loot_table" if ch == "loot" else ("World generation's datapack" if ch == "worldgen" else ""))
R("structure:minecraft:end_city_elytra", "End ship elytra", "structure", 8, "The End ship's item frame holds an elytra", change="hook", mech="core-hook",
  rep="Exile Tinkers wing membrane (gear)", notes="An item frame in the structure NBT, not loot: needs a structure processor or a spawn hook")
R("dimension:minecraft:overworld", "The Overworld", "dimension", 0, "The start; act rings around the Foundry (#106)")
R("dimension:minecraft:the_nether", "The Nether", "dimension", 4, "Only through the Descent under the Sunken Foundry", change="hook", mech="core-hook",
  rep="the Descent (Frontier)", notes="Portal lockout is done in Frontier; the rework is #41 (bosses family's row too)")
R("dimension:minecraft:the_end", "The End", "dimension", 8, "After the Wither; Hardmode", change="hook", mech="core-hook", rep="Frontier's gate on the End portal")

# ---------------------------------------------------------------- loot tables
LOOT = [("chests/*", "Structure chests", "Act of where each is found; gear becomes Tinkers casts, emeralds coins, diamonds and gold the act's material; coin pools added"),
        ("entities/*", "Mob drops", "Zombie and husk iron becomes copper, witch glowstone goes, a mob's emeralds go with its money; every hostile mob a player kills drops beads from Commons' one hook (CoinDrops, #3487)"),
        ("gameplay/*", "Gameplay loot", "Fishing, bartering and hero gifts lose gear, enchanted books and brewed potions"),
        ("archaeology/*", "Archaeology", "Emeralds become coins; diamonds become lapis (deserts, act 3); hoes and axes become casts"),
        ("equipment/*", "Trial chamber equipment", "Emptied: no vanilla armor or weapons; the gear family's bridge equips Tinkers builds"),
        ("spawners/*", "Trial spawner drops", "Brewed potions removed"), ("dispensers/*", "Trial dispensers", "Brewed potions removed"),
        ("pots/*", "Trial pots", "Emeralds and diamonds become coins and act 3 materials"), ("shearing/*", "Shearing", "Unchanged"),
        ("blocks/*", "Block drops", "Unchanged; NeoForge's shears checks accept the Tinkers kama; emerald ore is never placed")]
for p, n, gate in LOOT:
    unchanged = p.startswith(("blocks", "shearing"))
    R(f"loot:minecraft:{p}", n, "loot", 0, gate, change="keep" if unchanged else "loot", mech="none" if unchanged else "datapack")
R("loot:minecraft:entities/wither", "Wither drops", "loot", 6, "Emptied over Incendium's table (a named netherite sword); the nether star comes from code",
  change="loot", mech="datapack", notes="Bosses family's request")
R("loot:minecraft:blocks/jungle_leaves", "Jungle leaves", "loot", 1, "NeoForge's table (shears_dig ability) plus Oritech's banana pool",
  change="merge", mech="datapack", rep="minecraft:blocks/jungle_leaves (one table)", notes="Oritech's override tested for minecraft:shears, which gear cuts")
R("loot:minecraft:entities/ghast", "Ghast drops", "loot", 4, "Incendium's table: tears and gunpowder, as vanilla", notes="Checked, kept")
R("loot:minecraft:entities/silverfish", "Silverfish drops", "loot", 1, "Incendium's table: gravel in the Nether", notes="Checked, kept")

# ---------------------------------------------------------------- mechanics
MECH = [
 ("vanilla_xp", "-", "Orbs never spawn, levels never move", "cut", "core-hook", "exile_core skill XP and player level", "Done: VanillaXpRemoval (Exile Core)"),
 ("xp_costs", 1, "Enchanting and anvil level costs", "hook", "core-hook", "Resonance through Exile Tinkers' XpBridge (#6)", "Core side done; bridge TODO"),
 ("grindstone_xp", "-", "The grindstone still disenchants but pays nothing", "cut", "core-hook", "exile_core skill XP", "Orbs never spawn"),
 ("vanilla_enchanting", 6, "The enchanting table's screen", "hook", "core-hook", "Apothic Enchanting through the Tinkers bridge (#6)", "The gear family's"),
 ("brewing", "-", "No brewing stand", "cut", "datapack", "exile_core alchemy: cauldron, alchemy bench, flasks", "Recipe disabled in Exile Core"),
 ("villager_trading", 0, "Vanilla trade tables and the merchant screen", "hook", "core-hook", "Commons' market over shop counters (#26)", "Emeralds are gone from loot already"),
 ("villager_breeding", 0, "Bread-breeding", "hook", "core-hook", "Commons growth and migration (#29)", ""),
 ("raids", 1, "Bad Omen raids", "hook", "core-hook", "pollution raids (Frontier spawns, Core trigger, #59)", "The ominous bottle stays the deliberate call"),
 ("patrols", 1, "Pillager patrols", "keep", "none", "", "Raiders at their act"),
 ("nether_portal", "-", "Obsidian frames never light", "cut", "core-hook", "the Descent", "Done: Frontier NetherPortalLockout"),
 ("end_portal", 8, "Eyes in the frame", "hook", "core-hook", "Frontier: frames take eyes only after the Wither", ""),
 ("infinite_water", "-", "Water source conversion off", "cut", "datapack", "finite fluids, wells and pumps", "Done: exile-world load function (world generation owns game rules)"),
 ("infinite_lava", "-", "Lava source conversion off", "cut", "datapack", "finite fluids", "Done: exile-world"),
 ("chest_blocks", 0, "Chests, barrels, shulker boxes and ender chests refuse placeable blocks", "hook", "core-hook", "stockpiles and storehouses (#16)", ""),
 ("crafting_grid", 0, "The inventory grid becomes 1x1; stations own the grids", "hook", "core-hook", "exile stations and CraftGrid (#20)", ""),
 ("redstone", 1, "Dust, repeaters, comparators, observers", "hook", "core-hook", "Terraria-style wiring (#22)", "Not cut until wiring lands"),
 ("hoppers", "-", "Hopper item transfer off", "cut", "core-hook", "Create funnels and chutes", "Done: Exile Core's RetiredHopperMixin (#959)"),
 ("bed_respawn", 0, "Beds set a respawn point; the world spawn is your cryopod", "keep", "none", "", "Frontier CryoWake"),
 ("respawn_anchor", 5, "A Nether respawn point", "keep", "none", "", "Design call"),
 ("maps", 1, "Vanilla maps and compasses", "hook", "core-hook", "the Ledger map (#51)", ""),
 ("spawners", 1, "Dungeon spawners spawn forever", "hook", "core-hook", "finite spawners under the fauna rules (#21)", "No mob farm in a box before Act 7"),
 ("trial_spawners", 3, "Trial spawners reset after their cooldown", "hook", "core-hook", "finite waves (#21)", ""),
 ("mob_spawning", 0, "Natural spawning", "hook", "core-hook", "regional populations (#21); mob levels by ring (#106)", ""),
 ("animal_breeding", 0, "Breeding", "hook", "core-hook", "feed, space and shelter (#21)", ""),
 ("crop_growth", 0, "Random ticks", "hook", "core-hook", "climate and soil nutrients (#21, #101)", ""),
 ("composting", 0, "The composter", "keep", "none", "", "Feeds soil nitrogen once #21 lands"),
 ("copper_oxidation", 0, "Copper ages and waxes", "keep", "none", "", ""),
 ("iron_smelting_heat", 1, "Iron needs Hot heat (coke)", "hook", "core-hook", "the heat ladder (#52)", ""),
 ("ore_generation", 0, "Vanilla ore features off; one ore table", "worldgen", "datapack", "", "Done: datapacks/exile-ores"),
 ("cobblestone_generator", 0, "Flowing lava meets water", "keep", "none", "", "Allowed like Create's cobblestone generator; lava itself is finite"),
 ("fishing", 0, "Fishing loot", "loot", "datapack", "", "Treasure act 1; rods are the gear family's (Tinkers rod)"),
 ("archaeology", 1, "Brushing suspicious blocks", "loot", "datapack", "", ""),
 ("piglin_bartering", 5, "Gold for Nether goods", "loot", "datapack", "", "No gear, no enchanted books, no brewed potions"),
 ("elytra_flight", 8, "Gliding", "hook", "core-hook", "Exile Tinkers wings (gear)", ""),
 ("totem", 2, "Cheats death once", "keep", "none", "", "Stays (twilight's question); the charms of life were cut for it"),
 ("wither_summon", 6, "Soul sand and three wither skulls", "hook", "core-hook", "Exile Core: the summoning frame also needs Ignitium (Ignis, Act 6)", "Bosses family's request: Act 6 hands on to Act 7; issue to open"),
 ("beacon_effects", 7, "Beacon pyramids", "keep", "none", "", ""),
 ("food_cooking_routes", 0, "Furnace, smoker and campfire all cook the same raw foods", "hook", "core-hook", "the exile:kitchen food table (food family)", "Wave 3: one way per job per act; when the kitchen lands, the furnace food recipes go, the campfire stays the camp route and the smoker is the kitchen's oven"),
 ("sleep", 0, "Sleeping skips the night", "keep", "none", "", "Fatigue folds into the home multiplier (#16)"),
 ("villages", 0, "Vanilla villages off (#2698)", "worldgen", "datapack", "exile_command settlements (#131)", "Commons settlements replace vanilla villages"),
 ("iron_golem_farms", "-", "Villagers summon golems", "hook", "core-hook", "Commons guards only (#25)", ""),
]
for m, act, gate, ch, mech, rep, notes in MECH:
    if ch == "hook" and act == "-":
        act = 0
    R(f"mechanic:{m}", m.replace("_", " ").capitalize(), "mechanic", act, gate, change=ch, mech=mech, rep=rep, notes=notes)

R("mechanic:tag_logs_that_burn", "Darkwood burns", "mechanic", 4, "#minecraft:logs_that_burn (block and item) gains #twilightforest:darkwood_logs",
  change="retag", mech="datapack", notes="Twilight family's request: congruency with every other overworld-style log")
R("mechanic:tag_acquirable_job_site", "Job sites", "mechanic", 0, "#minecraft:acquirable_job_site replaced with vanilla's 13",
  change="retag", mech="datapack", notes="Drops AE2's fluix researcher (emerald trades for Act 7 certus and fluix; storage family's request); Commons owns professions")

# ---------------------------------------------------------------- recipe files
R("recipe:minecraft:*", "Every other vanilla recipe", "recipe", 0, "Unchanged; each output's row gives its station and act",
  notes="Tool, weapon, armor, netherite-upgrade and trim recipes are the gear family's")
# recipe:minecraft:emerald* is kept (emerald block and ore smelting): see vanilla.csv.
R("recipe:minecraft:dispenser", "Dispenser", "recipe", 1, "String for the bow", ENG, "engineering", change="recipe", mech="datapack")
R("recipe:minecraft:ender_chest", "Ender chest", "recipe", 8, "Adds a shulker shell", ARC, "arcana", change="recipe", mech="datapack")
R("recipe:minecraft:jukebox", "Jukebox", "recipe", 2, "Amethyst for the diamond", CARP, "construction", change="recipe", mech="datapack")
for r, n, a, gate, ch, rp in (
        ("gold_nugget_from_smelting", "Gold nuggets from smelting", 1, "Golden horse armor only (vanilla gear is cut)", "recipe", ""),
        ("gold_nugget_from_blasting", "Gold nuggets from blasting", 1, "Golden horse armor only", "recipe", ""),
        ("iron_nugget_from_smelting", "Iron nuggets from smelting", 1, "Iron horse armor only (vanilla gear is cut)", "recipe", ""),
        ("iron_nugget_from_blasting", "Iron nuggets from blasting", 1, "Iron horse armor only", "recipe", ""),
        ("candle", "Candle", 0, "#c:wax for honeycomb", "recipe", ""),
        ("carrot_on_a_stick", "Carrot on a stick", 0, "#c:tools/fishing_rod", "recipe", ""),
        ("warped_fungus_on_a_stick", "Warped fungus on a stick", 4, "#c:tools/fishing_rod", "recipe", ""),
        ("pumpkin_pie", "Crust-less pumpkin pie", "-", "Removed", "cut", "farmersdelight:pumpkin_pie_from_pie_crust"),
        ("brewing_stand", "Brewing stand", "-", "Removed here as well as in Exile Core", "cut", "exile:alchemy_bench flasks"),
        ("gyrofuge_panel", "Gyrofuge panel (Complicated Bees)", "-", "Removed: nature cuts the panel", "cut", "nature family's row"),
        ("netherite_drill_smithing", "Netherite drill (Ore Excavation)", "-", "Removed: materials cuts the drills", "cut", "materials family's row")):
    R(f"recipe:minecraft:{r}", n, "recipe", a, gate, change=ch, mech="datapack", rep=rp)
R("mechanic:tag_no_mending", "No Mending", "mechanic", "-", "minecraft:enchantment/{non_treasure,treasure,on_random_loot,tradeable,in_enchanting_table,on_traded_equipment,on_mob_spawn_equipment} replaced without Mending, Life Mending and Capturing",
  change="cut", mech="datapack", rep="Tinkers repair and modifiers", notes="Gear family's request")
R("mechanic:tag_world_preset_normal", "World presets", "mechanic", 0, "#minecraft:worldgen/world_preset/normal replaced with vanilla's five",
  change="retag", mech="datapack", notes="Drops Create Aeronautics' airship_ready and end_sea test presets and Bits 'n' Bobs' ponderous_planes (vehicles family)")

# ---------------------------------------------------------------- check and write
GEAR = re.compile(r"minecraft:(.*_(sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots|horse_armor|armor_trim_smithing_template)|"
                  r"bow|crossbow|shield|trident|mace|elytra|wolf_armor|fishing_rod|shears|flint_and_steel|turtle_helmet|arrow|"
                  r"spectral_arrow|tipped_arrow|netherite_upgrade_smithing_template)$")
idx = build.load_index(_IDX)
bad = [(r["item"], i) for r in rows for i in build.expand(r["item"], idx) if GEAR.match(i)]
if bad:
    sys.exit("GEAR COLLISIONS " + repr(bad))
with open(OUT, "w", newline="", encoding="utf-8") as f:
    w = csv.DictWriter(f, COLS)
    w.writeheader()
    w.writerows(rows)
print(len(rows), "rows ->", OUT)
