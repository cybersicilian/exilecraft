"""Depths family: Alex's Caves Continued (#574), called by gen_depths.py.

Ian's plan (#574): each cave's act comes from its depth and what it pays out, like the Ice Maze; caves follow the
terrain, not the act rings. Loot is held to the cave's act materials, the gear is cut for Tinkers, the Toxic Caves'
uranium is the pack's one uranium, and the nuke breaks no blocks (pack/config/alexscaves-general.toml).

run(d, row, W, gl) writes the ledger rows (through row), the data pack files under data/alexscaves/ (through W) and
Exile Core's foods/alexscaves.json and furniture/alexscaves.json, and returns the loot report.
"""
import json, os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
from structure_tables import report, skip  # noqa: E402  (structure chests are structure_loot.py's, #726)

NS = "alexscaves"
GEAR = "Tinkers + Apotheosis (gear family)"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55}
HERE = os.path.dirname(os.path.abspath(__file__))
CORE = os.path.join(HERE, "../../../../mods/exile-core/src/main/resources/data/exile_core/exile")

# cave: (act, mob level band, where); acts by depth and payout (#574), not by ring
CAVES = {
    "primordial": (2, "12-20", "the Primordial Caves"),
    "magnetic": (3, "20-28", "the Magnetic Caves"),
    "abyssal": (4, "28-36", "the Abyssal Chasm, under deep ocean"),
    "candy": (5, "36-45", "the Candy Cavity"),
    "forlorn": (6, "45-55", "the Forlorn Hollows"),
    "toxic": (8, "65-75", "the Toxic Caves"),
}
BIOME = {"primordial": "primordial_caves", "magnetic": "magnetic_caves", "abyssal": "abyssal_chasm",
         "candy": "candy_cavity", "forlorn": "forlorn_hollows", "toxic": "toxic_caves"}
PAYS = {
    "primordial": "dinosaur meat and eggs, tough hide, heavy bone, amber, pewen wood; the volcano's Luxtructosaurus (Act 4)",
    "magnetic": "neodymium (the polarity metal), galena iron, scrap metal, telecores; the Magnetron",
    "abyssal": "pearls, sea glass, mussels, deep-sea fish, Deep One barter; the Hullbreaker (Act 5)",
    "candy": "sweets, gelatin, radiant essence, the Conversion Crucible; the Gum Worm",
    "forlorn": "guano and fertilizer, occult gems, pure darkness, thornwood; the Forsaken",
    "toxic": "uranium (the pack's one), sulfur, radon, fissile cores; Tremorzilla",
}

# Decor and terrain palettes: (glob, name, cave, station, notes). Stone to the masonry table, wood to the carpentry
# bench, at the cave's Construction level; later rows win over the catch-all.
PALETTES = [
    ("limestone*", "Limestone palette", "primordial", "exile:masonry_table", "terrain of the Primordial Caves; a second limestone beside Create's (design call)"),
    ("smooth_limestone*", "Smooth limestone palette", "primordial", "exile:masonry_table", "charcoal on it draws cave paintings"),
    ("*pewen*", "Pewen wood set", "primordial", "exile:carpentry_bench", "Every Compat completes the set"),
    ("*ancient_*", "Ancient jungle tree", "primordial", "", "tree stars feed the dinosaurs"),
    ("*amber*", "Amber and ambersol", "primordial", "", "pewen sap hardens to amber"),
    ("*archaic_vine*", "Archaic vine", "primordial", "", ""),
    ("*curly_fern", "Curly fern", "primordial", "", "lime dye"),
    ("*cycad", "Cycad", "primordial", "", ""),
    ("*fiddlehead", "Fiddlehead", "primordial", "", "serene salad"),
    ("*flytrap", "Flytrap", "primordial", "", "red dye"),
    ("tree_star", "Tree star", "primordial", "", "dinosaur food and taming"),
    ("fern_thatch", "Fern thatch", "primordial", "exile:carpentry_bench", "roofing from ferns"),
    ("flood_basalt", "Flood basalt", "primordial", "exile:masonry_table", "volcano stone"),
    ("*primal_magma", "Primal magma", "primordial", "", "volcano heat"),
    ("cave_painting*", "Cave paintings", "primordial", "", "drawn with charcoal on smooth limestone: decor 1 (furniture rows)"),
    ("*_pottery_sherd", "Pottery sherds", "abyssal", "", "dinosaur and footprint sherds are Act 2 (rows below)"),
    ("*galena*", "Galena palette", "magnetic", "exile:masonry_table", "galena is iron-bearing stone (packed galena smelts to an iron nugget)"),
    ("*neodymium_node", "Neodymium crystal nodes", "magnetic", "", "broken for raw neodymium"),
    ("*neodymium_pillar", "Neodymium crystal pillars", "magnetic", "", "broken for raw neodymium"),
    ("block_of_*_neodymium", "Neodymium blocks", "magnetic", "", "storage blocks; scarlet surfaces hold boots (walking_on_magnets)"),
    ("*metal_*", "Scrap metal, rebar, scaffolding, barrels", "magnetic", "exile:workbench", "metal swarf smelts to scrap metal"),
    ("rusty_*", "Rusty metal set", "magnetic", "exile:workbench", "ruin decor"),
    ("scrap_metal*", "Scrap metal", "magnetic", "", "smelted metal swarf"),
    ("*abyssmarine*", "Abyssmarine palette", "abyssal", "exile:masonry_table", "Deep One ruin stone"),
    ("muck", "Muck", "abyssal", "", "drops sea glass shards"),
    ("marine_snow", "Marine snow", "abyssal", "", "revives dead coral"),
    ("tube_worm", "Tube worm", "abyssal", "", ""),
    ("*_anemone", "Anemones", "abyssal", "", "Deep One barter"),
    ("ping_pong_sponge", "Ping-pong sponge", "abyssal", "", "floater part"),
    ("*bone*", "Whale-fall bone set", "abyssal", "exile:masonry_table", "carved from bone blocks"),
    ("*pearl*", "Pearl and pearl block", "abyssal", "", "c:raw_materials/pearl; mussels drop it"),
    ("depth_glass", "Depth glass", "abyssal", "", "clearer underwater: the submarine's windows"),
    ("bioluminescent_*", "Bioluminescent torches", "abyssal", "", "light that works underwater"),
    ("*guano*", "Guano and guanostone palette", "forlorn", "exile:masonry_table", ""),
    ("*coprolith*", "Coprolith palette", "forlorn", "exile:masonry_table", ""),
    ("*thornwood*", "Thornwood set", "forlorn", "exile:carpentry_bench", "Every Compat completes the set"),
    ("*underweed", "Underweed", "forlorn", "", ""),
    ("bone_worms", "Bone worms", "forlorn", "", ""),
    ("moth_ball", "Moth ball", "forlorn", "", "keeps gloomoths off lights"),
    ("*radrock*", "Radrock palette", "toxic", "exile:masonry_table", "Toxic Caves stone"),
    ("cinder_*", "Cinder bricks and blocks", "toxic", "exile:masonry_table", "industrial ruin decor"),
    ("hazmat_*block", "Hazmat blocks", "toxic", "exile:workbench", "plastic plates (Act 7) in place of polymer"),
    ("radon_lamp_*", "Radon lamps (16 colours)", "toxic", "exile:workbench", "radon gas and glowstone: lamp (furniture rows)"),
    ("sulfur*", "Sulfur crystals", "toxic", "", "clusters break to sulfur dust (merged, row below)"),
    ("geothermal_vent*", "Geothermal vents", "toxic", "", "radon bubbles over acid"),
    ("siren_light", "Siren light", "toxic", "exile:workbench", "radon in a lamp"),
    ("acid*", "Acid", "toxic", "", "c:fluid/acid; corrodes and irradiates"),
    ("*chocolate*", "Chocolate blocks", "candy", "", "terrain you can eat (Candy Cavity)"),
    ("*frosting*", "Frosting blocks", "candy", "", ""),
    ("*ice_cream*", "Ice cream blocks and scoops", "candy", "", "scoops are thrown: they clear potion effects"),
    ("*gingerbread*", "Gingerbread palette", "candy", "exile:masonry_table", ""),
    ("*candy_cane*", "Candy cane blocks", "candy", "", ""),
    ("*wafer_cookie*", "Wafer cookie palette", "candy", "exile:masonry_table", ""),
    ("cookie_block", "Cookie block", "candy", "", ""),
    ("cake_layer", "Cake layer", "candy", "", "makes a vanilla cake"),
    ("dough_block", "Dough block", "candy", "", ""),
    ("*licoroot*", "Licoroot", "candy", "", ""),
    ("lollipop_bunch", "Lollipop bunch", "candy", "", ""),
    ("rock_candy_*", "Rock candy (16 colours)", "candy", "", "colours the confection oven's army (cut) and biome treats"),
    ("gummy_ring_*", "Gummy rings", "candy", "", ""),
    ("gelatin_*", "Gelatin", "candy", "", "food row; gobthumper and sundrops"),
    ("*peppermint*", "Peppermints", "candy", "", ""),
    ("frostmint", "Frostmint", "candy", "", "explodes in purple soda"),
    ("sugar_glass", "Sugar glass", "candy", "", ""),
    ("sprinkles", "Sprinkles", "candy", "", ""),
    ("*sweetberry*", "Giant sweetberry", "candy", "", ""),
    ("sweet_puff", "Sweet puff", "candy", "", "Candicorn drop; frosting"),
    ("purple_soda*", "Purple soda", "candy", "", "c:fluid/soda; soda rockets (row below)"),
    ("*sweetish_fish*", "Sweetish fish", "candy", "", "food rows; bucketed fish"),
    ("gumball_pile", "Gumball pile", "candy", "", "Gumbeeper drop; food row; the gobthumper"),
]
# rows with their own place on the ladder: id path: (cave or act, change, gate, station, skill, notes, replaced_by)
SINGLE = {
    # Primordial Caves, Act 2
    "dinosaur_pottery_sherd": (2, "keep", "caveman houses", "", "", "pottery sherd", ""),
    "footprint_pottery_sherd": (2, "keep", "caveman houses", "", "", "pottery sherd", ""),
    "heavy_bone": (2, "keep", "large dinosaurs", "", "", "Tinkers material candidate (stun: the Primitive Club's verb); bone meal; ominous catalyst", ""),
    "tough_hide": (2, "keep", "Grottoceratops", "", "", "Tinkers binding candidate; the primordial armour it made is cut", ""),
    "pine_nuts": (2, "keep", "pewen trees", "", "", "food row", ""),
    "pewen_sap": (2, "keep", "pewen branches in a furnace", "", "", "hardens to amber", ""),
    "*_egg": (2, "keep", "dinosaurs lay them; hatch and tame (husbandry)", "", "farming", "tamed dinosaurs are mounts and herds", ""),
    "subterranodon_egg": (2, "keep", "Subterranodons", "", "farming", "a flying mount at Act 2 (design call)", ""),
    "tremorzilla_egg": (8, "keep", "a tremorsaurus egg, the Hullbreaker's immortal embryo and the Luxtructosaurus's tectonic shard; hatched by a nuclear blast", "", "summoning", "the legendary tame (Act 8)", ""),
    "atlatitan_egg": (4, "keep", "Atlatitans, which appear only after the Luxtructosaurus falls", "", "farming", "", ""),
    "ominous_catalyst": (2, "keep", "an amber curiosity and heavy bone", "", "", "thrown into a volcano it wakes the Luxtructosaurus (Act 4 boss call)", ""),
    "amber_curiosity": (2, "keep", "breaking amber", "", "", "the ominous catalyst; the monolith it made is off", ""),
    "amber_monolith": (2, "hide", "generated in the Primordial Caves only", "", "", "respawns animals: no crafted ones before Act 7 (rule 5), recipe off", ""),
    "tectonic_shard": (4, "keep", "the Luxtructosaurus", "", "", "Tinkers material candidate (Extinction: the spear's verb); the Tremorzilla egg", ""),
    "volcanic_core": (4, "hide", "the volcano's heart", "", "", "structure block", ""),
    "dinosaur_train": (2, "keep", "caveman houses", "", "", "toy: decor 1 (furniture row)", ""),
    "dinosaur_nugget_*": (0, "hide", "technical model", "", "", "", ""),
    "carmine_froglight": (2, "keep", "a frog eating a cave creature (Alex's Caves' own event)", "", "", "light", ""),
    # Magnetic Caves, Act 3
    "raw_scarlet_neodymium": (3, "keep", "scarlet neodymium crystals; Teletors", "", "mining", "neodymium's role: polarity (attract)", ""),
    "raw_azure_neodymium": (3, "keep", "azure neodymium crystals; Teletors", "", "mining", "neodymium's role: polarity (repel)", ""),
    "scarlet_neodymium_ingot": (3, "keep", "three raw scarlet neodymium and three iron", "exile:forge", "smithing", "magnets; Tinkers material candidate (Seeking)", ""),
    "azure_neodymium_ingot": (3, "keep", "three raw azure neodymium and three iron", "exile:forge", "smithing", "magnets, maglev rails; Tinkers material candidate (Repelling)", ""),
    "scarlet_magnet": (3, "keep", "scarlet neodymium and iron", "exile:engineering_bench", "engineering", "pulls up to 27 metal blocks: the polarity verb", ""),
    "azure_magnet": (3, "keep", "azure neodymium and iron", "exile:engineering_bench", "engineering", "pushes up to 27 metal blocks", ""),
    "magnetic_activator": (3, "keep", "scrap metal and redstone", "exile:engineering_bench", "engineering", "", ""),
    "magnetic_levitation_rail": (3, "keep", "azure neodymium, iron, sticks", "exile:engineering_bench", "engineering", "lifts and speeds minecarts", ""),
    "magnetic_light": (3, "keep", "a Notor gizmo and iron", "exile:engineering_bench", "engineering", "lamp (furniture row)", ""),
    "tesla_bulb": (3, "keep", "a telecore and energized galena", "exile:engineering_bench", "engineering", "zaps nearby monsters; lamp (furniture row)", ""),
    "telecore": (3, "keep", "Teletors", "", "", "tesla bulbs, holocoders", ""),
    "notor_gizmo": (3, "keep", "Notors", "", "", "holocoders, magnetic lights", ""),
    "heavyweight": (3, "keep", "Boundroids", "", "", "Wrecking: with a chain on a Tinkers melee tool, a full hit shoves harder and a wall hurts (#347); the quarry smasher is cut", ""),
    "heart_of_iron": (3, "keep", "the Magnetron", "", "", "Tinkers material candidate (Polarity pulse); the quarry and shield it made are cut", ""),
    "holocoder*": (3, "keep", "a Notor gizmo, telecore and azure neodymium", "exile:engineering_bench", "engineering", "binds an entity for the projector", ""),
    "hologram_projector": (3, "keep", "glass, iron, a Notor gizmo", "exile:engineering_bench", "engineering", "decor 2 (furniture row)", ""),
    "ferrouslime_ball": (3, "keep", "Ferrouslimes", "", "", "metal swarf; magnetizing potion", ""),
    "metal_swarf": (3, "keep", "ferrouslime, raw iron and gravel", "", "", "smelts to scrap metal", ""),
    "copper_valve": (3, "keep", "copper and scrap metal", "exile:workbench", "construction", "ruin decor", ""),
    "quarry": (-1, "cut", "removed: an area quarry", "", "", "recipe off", "create:mechanical_drill (Create's drills and contraptions)"),
    "quarry_smasher": (-1, "cut", "removed with the quarry", "", "", "recipe off", "create:mechanical_drill (Create's drills and contraptions)"),
    "block_of_pearl": (4, "keep", "nine pearls", "", "", "c:storage_blocks/pearl", ""),
    # Abyssal Chasm, Act 4
    "mussel": (4, "keep", "grows on surfaces in the chasm", "", "", "drops pearls; cooked: food row", ""),
    "cooked_mussel": (4, "keep", "cook a mussel", "exile:kitchen", "cooking", "food row", ""),
    "sea_glass_shards": (4, "keep", "breaking muck", "", "", "depth glass; glass", ""),
    "depth_charge": (4, "keep", "Mine Guardians", "", "", "thrown underwater explosive; the drain", ""),
    "drain": (4, "keep", "a bucket, a depth charge and redstone", "exile:engineering_bench", "engineering", "moves fluid from above to below", ""),
    "bioluminesscence": (4, "keep", "Gossamer Worms", "", "", "torches, floater, glowing potion", ""),
    "floater": (4, "keep", "bioluminescence and a ping-pong sponge", "exile:workbench", "agility", "rises to the surface fast", ""),
    "ink_bomb": (4, "keep", "Deep One barter", "", "", "thrown blindness", ""),
    "glow_ink_bomb": (4, "keep", "Deep One mage barter", "", "", "thrown glowing: draws the Hullbreaker", ""),
    "gazing_pearl": (4, "keep", "Deep One barter", "", "", "shows the Deep Ones' mood", ""),
    "abyssal_altar": (4, "keep", "abyssmarine and pearls", "exile:masonry_table", "trade", "the Deep Ones' offering altar: barter (Trade)", ""),
    "enigmatic_engine": (5, "keep", "the Hullbreaker; abyssal ruins", "", "", "the submarine's core", ""),
    "submarine": (4, "keep", "repaired with copper in abyssal ruins, or built round an enigmatic engine (Act 5)", "", "engineering", "the chasm's vehicle (design call with the vehicles family)", ""),
    "immortal_embryo": (5, "keep", "the Hullbreaker", "", "", "the Tremorzilla egg", ""),
    "gossamer_worm_bucket": (4, "keep", "bucket a Gossamer Worm", "", "", "", ""),
    "lanternfish_bucket": (4, "keep", "bucket a Lanternfish", "", "fishing", "Tide may add the cave fish to its catch tables (#322)", ""),
    "tripodfish_bucket": (4, "keep", "bucket a Tripodfish", "", "fishing", "", ""),
    "sea_pig_bucket": (4, "keep", "bucket a Sea Pig", "", "fishing", "", ""),
    "trilocaris_bucket": (2, "keep", "bucket a Trilocaris", "", "fishing", "", ""),
    "radgill_bucket": (8, "keep", "bucket a Radgill", "", "fishing", "", ""),
    "game_controller": (4, "keep", "abyssal ruins", "", "", "novelty", ""),
    "hero_pottery_sherd": (4, "keep", "abyssal ruins", "", "", "pottery sherd", ""),
    "guardian_pottery_sherd": (4, "keep", "abyssal ruins", "", "", "pottery sherd", ""),
    # Candy Cavity, Act 5
    "radiant_essence": (5, "keep", "Licowitches; licowitch towers", "", "", "biome treats, the crucible, sundrops", ""),
    "licowitch_radiant_essence": (5, "hide", "technical", "", "", "the Licowitch's held variant", ""),
    "conversion_crucible": (5, "keep", "gold blocks, a cauldron and radiant essence", "exile:alchemy_bench", "alchemy", "turns a small area into another biome: its own verb", ""),
    "biome_treat": (5, "keep", "candy cane, rock candy, radiant essence; bound by eating it starving in a biome", "exile:kitchen", "alchemy", "the crucible's catalyst; food row", ""),
    "gobthumper": (5, "recipe", "gelatin, gumballs and a candy cane", "exile:workbench", "", "calls Gum Worms (the Act 5 mini-boss); candy cane in place of the cut sharpened cane", ""),
    "sweet_tooth": (5, "keep", "the Gum Worm", "", "", "Tinkers material candidate (the Sack of Sating it made is cut)", ""),
    "candy_cane_hook*": (5, "recipe", "licoroot, a candy cane pole and a candy cane", "exile:workbench", "agility", "grappling hook; candy cane in place of the cut sharpened cane", ""),
    "gingerbarrel": (5, "keep", "gingerbread crumbs", "exile:carpentry_bench", "construction", "storage: Gingerbread Men stash what they find in it", ""),
    "confection_oven": (-1, "cut", "removed: makes an army of mobs from redstone (rule 5)", "", "", "recipe off", "Iron's Spells summoning (magic family)"),
    "sack_of_sating*": (-1, "cut", "removed: a second auto-feeder", "", "", "recipe off", "sophisticatedbackpacks:feeding_upgrade (the one auto-feeder)"),
    "purple_soda_bottle_rocket": (5, "keep", "purple soda and frostmint", "", "", "firework for flight", ""),
    "music_disc_tasty": (5, "keep", "disc fragments from licowitch towers", "", "", "", ""),
    "disc_fragment_tasty": (5, "keep", "licowitch towers", "", "", "", ""),
    "sundrop": (5, "keep", "caramel, gelatin and radiant essence", "", "", "", ""),
    "caramel": (5, "keep", "Caramel Cubes", "", "", "food row", ""),
    "sweetish_fish_*_bucket": (5, "keep", "bucket a Sweetish Fish", "", "fishing", "", ""),
    # Forlorn Hollows, Act 6
    "fertilizer": (6, "keep", "guano and bone meal", "", "farming", "strong bone meal; thornwood saplings", ""),
    "moth_dust": (6, "keep", "Gloomoths", "", "", "scent-marks a target for the hollows' mobs", ""),
    "occult_gem": (6, "keep", "Watchers; forlorn ruins", "", "", "totem, beholder, idol", ""),
    "totem_of_possession*": (6, "keep", "an occult gem, moth dust and thornwood", "exile:arcana_bench", "summoning", "steer a bound mob; not on players (config)", ""),
    "beholder": (6, "keep", "an occult gem and thornwood", "exile:arcana_bench", "exploration", "a remote eye to look through", ""),
    "forsaken_idol": (6, "keep", "an occult gem and thornwood", "exile:carpentry_bench", "", "decor 2 (furniture row)", ""),
    "pure_darkness": (6, "keep", "the Forsaken", "", "", "Tinkers material candidate (Shadow flight: the cloak's verb); darkened apple", ""),
    "shadow_silk": (6, "keep", "dark tatters, moth dust and pure darkness", "exile:loom", "tailoring", "Shrouded: two on Tinkers armour hide you from mobs in the dark (#347); the bow and cloak it made are cut", ""),
    "dark_tatters": (6, "keep", "Underzealots and Watchers", "", "", "black wool", ""),
    "corrodent_teeth": (6, "keep", "Corrodents", "", "", "haste potion; Burrowing: three on a Tinkers bow or crossbow, its arrows bore five blocks (#347)", ""),
    "vesper_wing": (6, "keep", "Vespers", "", "", "food row", ""),
    "peering_coprolith": (6, "keep", "porous coprolith and pure darkness", "exile:masonry_table", "construction", "", ""),
    "coprolith_coal_ore": (6, "keep", "mined in the Forlorn Hollows", "", "mining", "c:ores/coal; Forlorn-only, so exile-ores stays the one ore table", ""),
    "guanostone_redstone_ore": (6, "keep", "mined in the Forlorn Hollows", "", "mining", "c:ores/redstone; deep redstone", ""),
    "galena_iron_ore": (3, "keep", "mined in the Magnetic Caves", "", "mining", "c:ores/iron; Magnetic-only", ""),
    # Toxic Caves, Act 8
    "radrock_uranium_ore": (8, "hook", "Mining 55; Act 8 tool tier", "", "mining", "c:ores/uranium; the Toxic Caves are the pack's uranium deposit; needs the Act 8 mining tier (gear family)", "the Act 8 mining tier tag (gear family)"),
    "uranium": (8, "merge", "mined radrock uranium ore", "", "", "Almost Unified: c:raw_materials/uranium is Oritech's raw uranium (priority override); its ore-to-raw smelting is off", "oritech:raw_uranium"),
    "uranium_shard": (8, "merge", "smelted unrefined waste; Tremorzilla", "", "", "Almost Unified: c:nuggets/uranium is ChemLib's; shard-to-raw and raw-to-shard recipes off (they would dupe through crushing)", "chemlib:uranium_nugget"),
    "block_of_uranium": (8, "merge", "toxic ruins", "", "", "Almost Unified: c:storage_blocks/uranium is ChemLib's; its raw-uranium block recipes are off", "chemlib:uranium_metal_block"),
    "uranium_rod": (8, "keep", "raw uranium, iron and a blaze rod", "exile:engineering_bench", "engineering", "light; the nuclear furnace's fuel (fuel table request)", ""),
    "sulfur_dust": (8, "merge", "sulfur clusters", "", "", "Almost Unified: c:dusts/sulfur", "chemlib:sulfur_dust"),
    "toxic_paste": (8, "keep", "Gammaroaches", "", "", "radrock, unrefined waste", ""),
    "unrefined_waste": (8, "keep", "the nuclear furnace's by-product; toxic paste", "", "", "smelts to a uranium nugget", ""),
    "waste_drum": (8, "keep", "a metal barrel filled with waste", "", "", "radiation storage", ""),
    "radon_bottle": (8, "keep", "bottled over geothermal vents", "", "", "radon lamps, siren light", ""),
    "polymer_plate": (-1, "cut", "removed: a second plastic", "", "", "recipe off; hazmat blocks and the detonator take plastic plates", "#c:plates/plastic (oritech:plastic_sheet)"),
    "charred_remnant": (8, "keep", "Brainiacs", "", "", "nuclear furnace component, siren", ""),
    "fissile_core": (8, "keep", "Nucleepers", "", "", "the nuke and the remote detonator", ""),
    "nuclear_furnace*": (8, "recipe", "charred remnants, raw uranium and the pack's blast furnace", "exile:engineering_bench", "engineering", "eight make a smelter five times as fast (blasting recipes only) that burns uranium rods; waste must be drummed or it goes critical", ""),
    "nuclear_bomb": (8, "keep", "uranium block, fissile core, uranium rods, iron blocks", "exile:engineering_bench", "engineering", "breaks no blocks (config); still kills and irradiates; hatches the Tremorzilla egg", ""),
    "nuclear_siren": (8, "keep", "charred remnant, iron and raw uranium", "exile:engineering_bench", "engineering", "", ""),
    "remote_detonator*": (8, "recipe", "a fissile core, plastic plates and redstone", "exile:engineering_bench", "engineering", "plastic plates in place of polymer", ""),
    "music_disc_fusion": (8, "keep", "disc fragments", "", "", "", ""),
    "disc_fragment_fusion": (8, "keep", "toxic ruins", "", "", "", ""),
    # the cave maps: Exploration
    "cave_tablet": (2, "keep", "vanilla structures (bastion, desert, jungle temple, ocean ruins, mansion, witch hut) and cave cabins", "", "exploration", "names one cave biome: the spelunkery table reads it", ""),
    "spelunkery_table": (2, "keep", "underground cabins", "", "exploration", "decodes a tablet into a cave map (its minigame); desk (furniture row)", ""),
    "cave_map*": (2, "keep", "a tablet at the spelunkery table", "alexscaves:spelunkery_table", "exploration", "points to the nearest cave of its biome", ""),
    "cave_codex": (2, "hide", "the spelunkery table", "", "", "unlocks Compendium pages; the Ledger replaces guide books (rule 4)", ""),
    "cave_book": (2, "hide", "a book, a tablet and gold", "", "", "guide book: recipe off and out of loot (rule 4: the Ledger)", ""),
    "natures_compass_warning": (0, "hide", "technical", "", "", "", ""),
    "advancement_tab_icon": (0, "hide", "technical", "", "", "", ""),
    "icon_item": (0, "hide", "technical", "", "", "", ""),
    "effect_item": (0, "hide", "technical", "", "", "", ""),
    "spawn_egg_*": (0, "hide", "creative only", "", "", "", ""),
}
# Gear (rule 6): path glob -> the idea a Tinkers material or modifier (or another family) should carry on
GEAR_CUT = {
    "primitive_club*": "Tinkers modifier idea: Stun (heavy bone)",
    "limestone_spear*": "", "extinction_spear*": "Tinkers modifier idea: Extinction (tectonic shard: an earth wave of spirit dinosaurs)",
    "primordial_helmet": "Tinkers modifier idea: Primal (raw meat feeds more)", "primordial_tunic": "", "primordial_pants": "",
    "galena_gauntlet": "Tinkers modifier idea: Magnetic launch (throws the held tool)",
    "resistor_shield": "Tinkers modifier idea: Polarity pulse (heart of iron)",
    "seeking_arrow": "Tinkers arrow modifier idea: Seeking (scarlet neodymium)",
    "polarity_armor_trim_smithing_template": "armour trims go with vanilla armour",
    "diving_*": "Create's copper diving gear does the job (create:copper_diving_helmet)",
    "ortholance*": "Tinkers modifier idea: Wave charge", "sea_staff*": "Iron's Spells' water school (magic family)",
    "magic_conch": "Iron's Spells summoning (magic family)", "tooting_magic_conch": "",
    "sharpened_candy_cane": "", "frostmint_spear*": "Tinkers modifier idea: Frostmint burst",
    "sugar_staff*": "Iron's Spells (magic family)", "shot_gum": "the guns family (cgs): ricochet rounds",
    "rainbounce_boots": "Tinkers modifier idea: Rainbounce (bounce instead of fall damage)",
    "gingerbread_helmet": "", "gingerbread_chestplate": "", "gingerbread_leggings": "", "gingerbread_boots": "",
    "desolate_dagger": "Tinkers modifier idea: Desolate (a delayed ghost strike)",
    "dreadbow*": "Tinkers modifier idea: Dread volley (shadow silk)", "burrowing_arrow": "Tinkers arrow modifier idea: Burrowing (corrodent teeth)",
    "hood_of_darkness": "Tinkers armour modifier idea: Shadow flight (pure darkness)", "cloak_of_darkness": "",
    "hazmat_mask": "Tinkers lead lining (Exile Core radiation hazard)", "hazmat_chestplate": "", "hazmat_leggings": "", "hazmat_boots": "",
    "raygun": "the guns family (cgs): a radiation beam",
}
OFF_RECIPES = ["amber_monolith", "magnetic_quarry", "quarry_smasher", "confection_oven", "sack_of_sating", "polymer_plate",
               "cave_book", "uranium_from_shard", "uranium_shard_from_uranium", "block_of_uranium", "uranium_from_block",
               "furnace/uranium_from_radrock_ore_smelting", "furnace/uranium_from_radrock_ore_blasting",
               "peppermint_powder_from_sharpened_candy_cane", "armortrim/polarity", "polarity_armor_trim_smithing_template"]
SWAPS = {  # recipe: {ingredient item: replacement ingredient}
    "nuclear_furnace_component": {"minecraft:blast_furnace": {"item": "exile_core:blast_furnace"}},
    "hazmat_block": {"alexscaves:polymer_plate": {"tag": "c:plates/plastic"}},
    "remote_detonator": {"alexscaves:polymer_plate": {"tag": "c:plates/plastic"}},
    "candy_cane_hook": {"alexscaves:sharpened_candy_cane": {"item": "alexscaves:candy_cane"}},
    "gobthumper": {"alexscaves:sharpened_candy_cane": {"item": "alexscaves:candy_cane"}},
}
# mobs: entity -> (kind, cave, habitat, note, Systema name proposed for tools/bestiary)
MOBS = {
    "trilocaris": ("mob", "primordial", "cave water", "tail: food", "Trilocaris primordialis"),
    "subterranodon": ("mob", "primordial", "cave air", "tameable flying mount", "Subterranodon volans"),
    "vallumraptor": ("mob", "primordial", "packs", "tameable", "Vallumraptor velox"),
    "grottoceratops": ("mob", "primordial", "herds", "tough hide; tameable", "Grottoceratops speluncae"),
    "relicheirus": ("mob", "primordial", "pewen groves", "fells trees when fed soup", "Relicheirus falcatus"),
    "tremorsaurus": ("mob", "primordial", "the caves' apex predator", "tameable mount", "Tremorsaurus rex"),
    "atlatitan": ("mob", "primordial", "only after the Luxtructosaurus falls (Act 4)", "a temporary mount on serene salad", "Atlatitan aeternus"),
    "luxtructosaurus": ("boss", "primordial", "inside a volcano; an ominous catalyst thrown in wakes it", "600 HP; drops the tectonic shard", "Luxtructosaurus ignifer"),
    "teletor": ("mob", "magnetic", "magnetic caves", "drops neodymium and telecores", "Teletor magneticus"),
    "ferrouslime": ("mob", "magnetic", "magnetic caves", "ferrouslime balls", "Ferrogelus magneticus"),
    "notor": ("mob", "magnetic", "magnetic caves", "Notor gizmos", "Notor volitans"),
    "boundroid": ("mob", "magnetic", "magnetic caves", "heavyweights", "Ferrobotus catenatus"),
    "magnetron": ("miniboss", "magnetic", "builds a body from nearby metal", "30-100 HP; drops the heart of iron", "Magnetronus ferrivorus"),
    "lanternfish": ("mob", "abyssal", "chasm water", "food", "Myctophum lucernum"),
    "tripodfish": ("mob", "abyssal", "chasm floor", "food", "Bathypterois tripodis"),
    "sea_pig": ("mob", "abyssal", "chasm floor", "digests muck into pearls and marine snow", "Scotoplanes porcellus"),
    "gossamer_worm": ("mob", "abyssal", "chasm water", "bioluminescence", "Bioluminaria gossamera"),
    "mine_guardian": ("mob", "abyssal", "abyssal ruins", "explodes; depth charges", "Minaguardia abyssalis"),
    "deep_one": ("mob", "abyssal", "abyssal ruins", "barters (Trade): its table is held to Act 4", "Bathyanthropus abyssalis"),
    "deep_one_knight": ("mob", "abyssal", "abyssal ruins", "barters; gear out of its table", "Bathyanthropus eques"),
    "deep_one_mage": ("mob", "abyssal", "abyssal ruins", "barters; XP and gear out of its table", "Bathyanthropus magus"),
    "hullbreaker": ("boss", "abyssal", "the deep chasm; hunts anything glowing", "400 HP; drops the immortal embryo and enigmatic engine", "Carinifrangus abyssalis"),
    "gingerbread_man": ("mob", "candy", "gingerbread towns", "crumbs; stash items in gingerbarrels", "Zingiberanthropus glacitus"),
    "caniac": ("mob", "candy", "candy cavity", "candy canes", "Caniacus saccharinus"),
    "candicorn": ("mob", "candy", "candy cavity", "sweet puffs; rideable", "Saccharicornis candidus"),
    "caramel_cube": ("mob", "candy", "candy cavity", "caramel", "Caramellum cubicum"),
    "gumbeeper": ("mob", "candy", "candy cavity", "explodes into gumballs", "Gummicreepus displodens"),
    "gummy_bear": ("mob", "candy", "candy cavity", "gelatin", "Gummiursus gelatinus"),
    "sweetish_fish": ("mob", "candy", "soda lakes", "food", "Dulcipiscis gelatinus"),
    "licowitch": ("mob", "candy", "licowitch towers", "radiant essence", "Glycyrrhiza venefica"),
    "gum_worm": ("miniboss", "candy", "burrows through cake; a gobthumper calls it", "150 HP; drops the sweet tooth", "Gummivermis colossus"),
    "gloomoth": ("mob", "forlorn", "the hollows' lights", "moth dust; jar_catchable candidate (bug collecting)", "Tenebrolepis gloomi"),
    "vesper": ("mob", "forlorn", "the hollows' ceilings", "guano and wings", "Vespertilio umbrarum"),
    "corrodent": ("mob", "forlorn", "burrows", "corrodent teeth", "Corrodens subterraneus"),
    "underzealot": ("mob", "forlorn", "forlorn ruins", "turns Vespers into Forsaken by ritual", "Zelotes subterraneus"),
    "watcher": ("mob", "forlorn", "forlorn canyons", "takes the camera (possession); occult gems", "Spectator occultus"),
    "forsaken": ("boss", "forlorn", "made by an Underzealot ritual on a Vesper", "250 HP, a sonic blast; drops pure darkness", "Desertor tenebrarum"),
    "nucleeper": ("mob", "toxic", "toxic caves", "fissile cores; a radioactive blast (no block damage: config)", "Nucleocreeperus fissilis"),
    "raycat": ("mob", "toxic", "toxic caves", "tameable", "Felis radians"),
    "gammaroach": ("mob", "toxic", "toxic caves", "toxic paste", "Blatta gammaradians"),
    "radgill": ("mob", "toxic", "acid pools", "food", "Radiobranchus viridis"),
    "brainiac": ("mob", "toxic", "toxic ruins", "charred remnants; throws waste drums", "Encephalomys mutatus"),
    "tremorzilla": ("boss", "toxic", "hatched from its egg by a nuclear blast; tamed on waste drums", "500 HP; the beam breaks no blocks (config); a legendary tame, not a hunt", "Tremorzilla atomica"),
}
STRUCTURES = {"dino_bowl": "primordial", "volcano": "primordial", "underground_cabin": "primordial", "ferrocave": "magnetic",
              "abyssal_ruins": "abyssal", "ocean_trench": "abyssal", "cake_cave": "candy", "donut_arch": "candy",
              "gingerbread_town": "candy", "licowitch_tower": "candy", "soda_bottle": "candy", "forlorn_bridge": "forlorn",
              "forlorn_canyon": "forlorn", "acid_pit": "toxic"}
TABLE_ACT = {"chests/abyssal_ruins": 4, "chests/caveman_house": 2, "chests/forlorn_ruins": 6, "chests/gingerbread_town": 5,
             "chests/licowitch_tower": 5, "chests/licowitch_tower_secret": 5, "chests/magnetic_ruins": 3,
             "chests/toxic_ruins": 8, "chests/underground_cabin": 2, "chests/witch_hut": 2,
             "gameplay/deep_one_barter": 4, "gameplay/deep_one_knight_barter": 4, "gameplay/deep_one_mage_barter": 4,
             "gameplay/sea_pig_digestion": 4}
for _c, _b in BIOME.items():
    TABLE_ACT["chests/underground_cabin_" + _b] = CAVES[_c][0]
LOOT_MOBS = {"caniac", "licowitch", "underzealot", "deep_one", "deep_one_knight", "deep_one_mage", "sea_pig",
             "luxtructosaurus", "hullbreaker", "forsaken", "gum_worm", "magnetron"}
# boss tables: their own prize, the act's material and coins (the bosses family's drop rule, like Captain Cornelia)
BOSS_LOOT = {
    "luxtructosaurus": lambda gl: gl.boss([gl.it("alexscaves:tectonic_shard"), gl.tg("c:rods/blaze", 2, 4)], 4, 4, 8),
    "hullbreaker": lambda gl: gl.boss([gl.it("alexscaves:immortal_embryo"), gl.it("alexscaves:enigmatic_engine"),
                                       gl.tg("c:ingots/cobalt", 2, 4)], 5, 6, 10),
    "forsaken": lambda gl: gl.boss([gl.it("alexscaves:pure_darkness", 1, 3), gl.tg("c:gems/diamond", 1, 2)], 6, 6, 10),
    "gum_worm": lambda gl: gl.boss([gl.it("alexscaves:sweet_tooth")], 5, 2, 5),
    "magnetron": lambda gl: gl.boss([], 3, 2, 4),  # its heart of iron drops in code
}
MOB_ACT_OVERRIDE = {"luxtructosaurus": 4, "atlatitan": 4, "hullbreaker": 5}

# Exile Core food table (food family reviews the numbers): id -> (calories, carbs, protein, fat, vitamins, tier, group, extra)
FOODS = {
    "trilocaris_tail": (180, 0, 8, 2, 1, "raw", "raw_fish", {"poison": 0.1}),
    "cooked_trilocaris_tail": (350, 0, 12, 3, 2, "campfire", "cooked", {}),
    "pine_nuts": (120, 4, 3, 6, 2, "raw", "preserved", {}),
    "dinosaur_chop": (900, 0, 24, 18, 0, "raw", "raw_meat", {"poison": 0.1}),
    "cooked_dinosaur_chop": (1400, 0, 32, 22, 0, "campfire", "cooked", {}),
    "dinosaur_nugget": (120, 2, 3, 2, 0, "cooked", "cooked", {}),
    "serene_salad": (400, 6, 2, 3, 12, "complex", "cooked", {}),
    "seething_stew": (900, 4, 18, 10, 6, "complex", "cooked", {}),
    "primordial_soup": (800, 4, 16, 6, 8, "complex", "cooked", {}),
    "lanternfish": (150, 0, 6, 3, 1, "raw", "raw_fish", {"poison": 0.1}),
    "cooked_lanternfish": (280, 0, 10, 4, 2, "campfire", "cooked", {}),
    "tripodfish": (160, 0, 7, 2, 1, "raw", "raw_fish", {"poison": 0.1}),
    "cooked_tripodfish": (300, 0, 11, 3, 2, "campfire", "cooked", {}),
    "sea_pig": (120, 0, 4, 1, 1, "raw", "raw_fish", {"poison": 0.3}),
    "cooked_mussel": (220, 2, 9, 2, 3, "campfire", "cooked", {}),
    "deep_sea_sushi_roll": (650, 8, 14, 4, 8, "complex", "cooked", {}),
    "radgill": (150, 0, 6, 2, 0, "raw", "raw_fish", {"poison": 0.5}),
    "cooked_radgill": (300, 0, 10, 3, 1, "campfire", "cooked", {}),
    "spelunkie": (200, 12, 0, 1, 0, "cooked", "preserved", {}),
    "slam": (600, 2, 14, 12, 0, "complex", "preserved", {}),
    "green_soylent": (500, 8, 10, 4, 6, "complex", "preserved", {}),
    "stinky_fish": (100, 0, 4, 2, 0, "raw", "never", {"poison": 0.6}),
    "vesper_wing": (120, 0, 5, 2, 0, "raw", "raw_meat", {"poison": 0.2}),
    "vesper_stew": (600, 6, 10, 4, 6, "complex", "cooked", {}),
    "darkened_apple": (150, 6, 0, 0, 6, "complex", "fruit", {}),
    "sundae": (900, 30, 4, 12, 4, "complex", "cooked", {}),
    "jelly_bean": (60, 8, 0, 0, 0, "cooked", "never", {"variety": "candy"}),
    "gingerbread_crumbs": (80, 6, 1, 1, 0, "cooked", "bread", {}),
    "purple_soda_bottle": (200, 14, 0, 0, 0, "cooked", "never", {"variety": "soda"}),
    "hot_chocolate_bottle": (300, 12, 2, 6, 0, "cooked", "preserved", {}),
    "peppermint_powder": (40, 5, 0, 0, 0, "cooked", "never", {"variety": "candy"}),
    "caramel": (220, 14, 0, 4, 0, "cooked", "preserved", {"variety": "caramel"}),
    "caramel_apple": (300, 18, 0, 3, 6, "complex", "fruit", {}),
    "gumball_pile": (60, 8, 0, 0, 0, "cooked", "never", {"variety": "candy"}),
    "candy_cane": (100, 12, 0, 0, 0, "cooked", "never", {"variety": "candy"}),
    "alex_meal": (1200, 16, 18, 10, 10, "complex", "cooked", {}),
    "biome_treat": (300, 18, 0, 2, 2, "complex", "never", {}),
}
for _c in ("red", "green", "blue", "yellow", "pink"):
    FOODS["sweetish_fish_" + _c] = (120, 10, 1, 0, 0, "cooked", "never", {"variety": "candy"})
    FOODS["gelatin_" + _c] = (80, 8, 2, 0, 0, "cooked", "never", {"variety": "candy"})
FOOD_CAVE = {"trilocaris_tail": 2, "cooked_trilocaris_tail": 2, "pine_nuts": 2, "dinosaur_chop": 2, "cooked_dinosaur_chop": 2,
             "dinosaur_nugget": 2, "serene_salad": 2, "seething_stew": 2, "primordial_soup": 2, "lanternfish": 4,
             "cooked_lanternfish": 4, "tripodfish": 4, "cooked_tripodfish": 4, "sea_pig": 4, "cooked_mussel": 4,
             "deep_sea_sushi_roll": 4, "radgill": 8, "cooked_radgill": 8, "spelunkie": 8, "slam": 8, "green_soylent": 8,
             "stinky_fish": 6, "vesper_wing": 6, "vesper_stew": 6, "darkened_apple": 6}
# furniture a room scan scores: id -> (category, value, room)
FURNITURE = {"tesla_bulb": ("lamp", 2, "any"), "magnetic_light": ("lamp", 1, "any"), "hologram_projector": ("decor", 2, "any"),
             "dinosaur_train": ("decor", 1, "any"), "spelunkery_table": ("desk", 2, "study"), "forsaken_idol": ("decor", 2, "any"),
             "siren_light": ("lamp", 1, "workshop"), "gingerbarrel": ("storage", 1, "any"), "bioluminescent_torch": ("lamp", 1, "any"),
             "beholder": ("decor", 2, "study"), "abyssal_altar": ("decor", 2, "any")}


def _cave_act(c):
    return CAVES[c][0] if isinstance(c, str) else c


def run(d, row, W, gl):
    ids = sorted(set(d["items"]) | set(d["blocks"]))
    name = lambda p: d["lang"].get(f"item.{NS}.{p}") or d["lang"].get(f"block.{NS}.{p}") or ""
    kind = lambda p: "block" if f"{NS}:{p}" in d["blocks"] else "item"
    acts = {}
    row(NS, f"{NS}:*", "Alex's Caves (anything not listed)", "block", 2, "the cave biomes (#574): each cave's act below", "keep",
        mech="none", notes="catch-all; caves follow the terrain, not the act rings")
    for glob_, nm, cave, st, notes in PALETTES:
        a = CAVES[cave][0]
        sk, lv = ("construction", LV[a]) if st else ("", "")
        row(NS, f"{NS}:{glob_}", nm, "block", a, f"{CAVES[cave][2]} (Act {a})" + ("; pieces at the station" if st else ""),
            "keep", station=st, skill=sk, level=lv, mech="none", notes=notes)
    for p, (c, ch, gate, st, sk, notes, repl) in SINGLE.items():
        a = _cave_act(c)
        mech = "none" if ch == "keep" else "config" if ch == "merge" else "datapack"
        row(NS, f"{NS}:{p}", name(p) if "*" not in p else "", kind(p) if "*" not in p else "item", a, gate, ch,
            station=st, skill=sk, level=LV.get(a, "") if sk else "", mech=mech, repl=repl, notes=notes)
    for p, idea in GEAR_CUT.items():
        row(NS, f"{NS}:{p}", name(p) if "*" not in p else "", "item", "-", "removed: all gear is Tinkers", "cut", mech="datapack",
            repl=GEAR if not idea.startswith(("Create", "Iron", "the guns")) else idea, notes=(idea + "; " if idea else "") + "recipe off, out of every loot table")
    # foods: Act and Cooking row per edible
    for p in FOODS:
        if p not in SINGLE:
            a = FOOD_CAVE.get(p, 5)  # the rest are the Candy Cavity's sweets
            raw = FOODS[p][5] == "raw"
            row(NS, f"{NS}:{p}", name(p), kind(p), a, "caught or gathered in the cave" if raw else "cooked at the kitchen", "keep",
                station="" if raw else "exile:kitchen", skill="" if raw else "cooking", level="" if raw else LV[a], mech="none",
                notes="food row (exile_core foods/alexscaves.json); food family to review")
    # mobs, bosses, structures, biomes, mechanics
    for e, (k, cave, hab, note, systema) in MOBS.items():
        a = MOB_ACT_OVERRIDE.get(e, CAVES[cave][0])
        band = {2: "12-20", 3: "20-28", 4: "28-36", 5: "36-45", 6: "45-55", 8: "65-75"}[a]
        boss = k in ("boss", "miniboss")
        row(NS, f"mob:{NS}:{e}", d["lang"].get(f"entity.{NS}.{e}", e), k, a, f"{CAVES[cave][2]}: {hab}; level band {band}",
            "loot" if e in LOOT_MOBS else "keep", mech="datapack" if e in LOOT_MOBS else "none", notes=f"{note}; Systema {systema} (bestiary request)" + ("; for the bosses family (docs/bosses/): epic and fair plan wanted" if boss else ""))
    for s, cave in STRUCTURES.items():
        a = CAVES[cave][0]
        row(NS, f"structure:{NS}:{s}", s.replace("_", " ").title(), "structure", a, CAVES[cave][2], "keep", mech="none",
            notes="the Luxtructosaurus wakes here (Act 4)" if s == "volcano" else "")
    for cave, (a, band, where) in CAVES.items():
        row(NS, f"biome:{NS}:{BIOME[cave]}", where[0].upper() + where[1:], "mechanic", a, f"found by cave map; mobs {band}",
            "keep", mech="none", notes="pays " + PAYS[cave])
    row(NS, f"mechanic:{NS}:cave_biome_placement", "Cave biome placement", "mechanic", 2,
        "alexscaves_biome_generation defaults kept: under the terrain, ring-agnostic like the Ice Maze", "keep", mech="none",
        notes="check against Tectonic, Terralith and Lithostitched in a test world (#574)")
    row(NS, f"mechanic:{NS}:nuke", "Nuclear explosions", "mechanic", 8, "the nuclear bomb, Nucleepers, a critical nuclear furnace",
        "config", mech="config", notes="nuke_max_block_explosion_resistance = 0: no blocks break; damage and Irradiated stay")
    row(NS, f"mechanic:{NS}:tremorzilla_beam", "Tremorzilla's beam", "mechanic", 8, "a tamed or angered Tremorzilla", "config",
        mech="config", notes="tremorzilla_beam_breaks_blocks = false")
    row(NS, f"mechanic:{NS}:irradiated", "Irradiated", "mechanic", 8, "uranium, waste, nukes, radgill", "hook", mech="core-hook",
        repl="Exile Core radiation hazard (late-tech #?: one radiation effect)", notes="AC's Irradiated should be the effect Core's radiation hazard applies, so the pack has one radiation status")
    row(NS, f"mechanic:{NS}:edible_terrain", "Eating candy blocks", "mechanic", 5, "the Candy Cavity's blocks are eaten in place",
        "hook", mech="core-hook", repl="Exile Core food table (food family)", notes="block bites bypass the item food table; Core should read foods/alexscaves.json for them")
    row(NS, f"mechanic:{NS}:sugar_rush", "Sugar Rush", "mechanic", 5, "candy", "config", mech="config",
        notes="sugar_rush_slows_time = false: it changed the server tick rate near the player")
    row(NS, f"mechanic:{NS}:cabin_map_trades", "Cabin maps from cartographers and wandering traders", "mechanic", "-",
        "emerald trades", "cut", mech="config", repl="mineshaft chest cabin maps (kept)", notes="cartographers_sell_cabin_maps and wandering_traders_sell_cabin_maps false")
    row(NS, f"enchantment:{NS}:*", "Alex's Caves enchantments (60)", "enchantment", "-", "their gear is cut; out of loot by config",
        "cut", mech="config", repl="Tinkers modifiers (gear family)", notes="enchantments_in_loot = false; the vanilla family's replace:true enchanting tags leave them out")
    row(NS, f"loot:{NS}:*", "Alex's Caves chests, drops and barters", "loot", 2, "per table: the cave's act", "loot", mech="datapack",
        notes="gear out (act materials in its place), XP and the Compendium out, enchantments stripped")
    _datapack(d, W, gl)
    _core_files(d)
    return _loot(d, W, gl)


def _datapack(d, W, gl):
    for p in OFF_RECIPES:
        assert f"{NS}:{p}" in d["recipes"], p
        W(f"{NS}/recipe/{p}.json", OFF)
    for rid, r in d["recipes"].items():
        res = r.get("result")
        out = res.get("id", "") if isinstance(res, dict) else ""
        if gl.is_gear(out):
            W(f"{NS}/recipe/{rid.split(':')[1]}.json", OFF)
    for p, swap in SWAPS.items():
        r = json.loads(json.dumps(d["recipes"][f"{NS}:{p}"]))
        for k, v in r["key"].items():
            if v.get("item") in swap:
                r["key"][k] = swap[v["item"]]
        W(f"{NS}/recipe/{p}.json", r)


def _core_files(d):
    foods = {}
    for p, (cal, ca, pr, fa, vi, tier, group, extra) in FOODS.items():
        assert f"{NS}:{p}" in d["items"], p
        foods[f"{NS}:{p}"] = {"calories": cal, "carbs": ca, "protein": pr, "fat": fa, "vitamins": vi, "tier": tier, "group": group, **extra}
    furn = {}
    for p, (cat, val, room) in FURNITURE.items():
        a = next((r[0] for g, r in SINGLE.items() if g == p), None)
        furn[f"{NS}:{p}"] = {"category": cat, "value": val, "room": room, "act": _cave_act(a) if a is not None else _palette_act(p)}
    for i in d["blocks"]:
        p = i.split(":")[1]
        if p.startswith("radon_lamp_"):
            furn[i] = {"category": "lamp", "value": 1, "room": "any", "act": 8}
        elif p.startswith("cave_painting") and p != "cave_painting":
            furn[i] = {"category": "decor", "value": 1, "room": "any", "act": 2}
    for sub, obj in (("foods", foods), ("furniture", furn)):
        path = os.path.normpath(os.path.join(CORE, sub, NS + ".json"))
        with open(path, "w") as f:
            json.dump(obj, f, indent=2); f.write("\n")


def _palette_act(p):
    import fnmatch
    a = None
    for g, _, cave, _, _ in PALETTES:
        if fnmatch.fnmatchcase(p, g): a = CAVES[cave][0]
    return a if a is not None else 2


def _loot(d, W, gl):
    report = {}
    def strip_book(o):
        if isinstance(o, dict):
            if o.get("type") == "minecraft:item" and o.get("name") == f"{NS}:cave_book":
                return {"type": "minecraft:empty", **({"weight": o["weight"]} if "weight" in o else {})}
            return {k: strip_book(v) for k, v in o.items()}
        if isinstance(o, list): return [strip_book(v) for v in o]
        return o
    for tid, tbl in sorted(d["loot_tables"].items()):
        path = tid.split(":")[1]
        if path.startswith("blocks/") or skip(tid, tbl): continue
        mob = path.split("/")[-1] if path.startswith("entities/") else None
        act = TABLE_ACT.get(path) or (MOB_ACT_OVERRIDE.get(mob) or CAVES[MOBS[mob][1]][0] if mob in MOBS else None)
        if act is None: continue
        if mob in BOSS_LOOT:
            W(f"{NS}/loot_table/{path}.json", BOSS_LOOT[mob](gl)); report[tid] = (act, ["custom: prize, act material, coins"])
            continue
        ctx = gl.Ctx(act, tid); out = gl.rewrite_table(tbl, ctx); changes = sorted(set(ctx.changes))
        stripped = strip_book(out)
        if stripped != out: changes.append("cave book out")
        if not changes: continue
        W(f"{NS}/loot_table/{path}.json", stripped); report[tid] = (act, changes)
    return report


def item_acts(d):
    """id -> act for every Alex's Caves item, for the loot rules' late-material check (later rows win)."""
    import fnmatch
    out = {}
    for i in set(d["items"]) | set(d["blocks"]):
        p, a = i.split(":")[1], 2
        for g, _, cave, _, _ in PALETTES:
            if fnmatch.fnmatchcase(p, g): a = CAVES[cave][0]
        for g, r in SINGLE.items():
            if fnmatch.fnmatchcase(p, g) and r[0] != -1: a = _cave_act(r[0])
        if p in FOODS and p not in SINGLE: a = FOOD_CAVE.get(p, 5)
        out[i] = a
    return out


def gear_ids(d):
    import fnmatch
    return {i for i in d["items"] if any(fnmatch.fnmatchcase(i.split(":")[1], g) for g in GEAR_CUT)}
