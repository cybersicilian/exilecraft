"""The fauna family's one table: every mob of the seven wild-and-hostile mods, and the calls on their items.

gen_fauna.py turns it into the ledger (docs/progression/ledger/fauna.csv) and every file the calls need. The mob's
scientific name lives in the Systema (tools/bestiary/species.csv), not here; its weaknesses are derived from that name.

MOBS lines: <entity path> <act> <kind> <habitat,...>. Kind: m monster, c creature, b boss. Habitat: biome tags (#...),
biomes, dimensions or structures, as a bestiary page takes them. Creeper Overhaul's and Enderman Overhaul's habitats come
from their own biome modifiers in the content index, so only their acts are here.
"""

MOBS = {
    "alexsmobs": """
grizzly_bear 1 c #c:is_taiga
roadrunner 1 c #c:is_desert
bone_serpent 5 m minecraft:the_nether
gazelle 1 c #c:is_savanna
crocodile 1 m #c:is_swamp,#c:is_desert
fly 0 c minecraft:overworld
hummingbird 0 c minecraft:flower_forest,#minecraft:is_forest
orca 3 c #c:is_ocean
sunbird 2 c #c:is_mountain
gorilla 1 c #c:is_jungle
crimson_mosquito 5 m minecraft:crimson_forest
rattlesnake 1 c #c:is_desert
endergrade 8 c minecraft:the_end
hammerhead_shark 3 m #c:is_ocean
lobster 3 c #c:is_beach
komodo_dragon 1 m #c:is_jungle
capuchin_monkey 1 c #c:is_jungle
warped_toad 5 c minecraft:warped_forest
moose 2 c #c:is_taiga
mimicube 8 m minecraft:the_end
raccoon 0 c #minecraft:is_forest
blobfish 3 c #c:is_deep_ocean
seal 2 c #c:is_snowy
cockroach 0 c minecraft:overworld
shoebill 1 c #c:is_swamp
elephant 1 c #c:is_savanna
soul_vulture 5 m minecraft:soul_sand_valley
snow_leopard 2 c #c:is_mountain
spectre 8 c minecraft:the_end
crow 0 c #c:is_plains
alligator_snapping_turtle 1 c #c:is_swamp
mungus 1 c minecraft:mushroom_fields
mantis_shrimp 3 c #c:is_ocean
guster 1 m #c:is_desert
warped_mosco 5 m minecraft:warped_forest
straddler 5 m minecraft:basalt_deltas
stradpole 5 c minecraft:basalt_deltas
emu 1 c #c:is_badlands
platypus 1 c #c:is_river
dropbear 5 m minecraft:nether_wastes
tasmanian_devil 0 c #minecraft:is_forest
kangaroo 1 c #c:is_savanna
cachalot_whale 3 c #c:is_deep_ocean
leafcutter_ant 1 c #c:is_jungle
enderiophage 8 m minecraft:the_end
bald_eagle 2 c #c:is_mountain
tiger 1 m #c:is_jungle
tarantula_hawk 1 c #c:is_desert
void_worm 8 b minecraft:the_end
frilled_shark 3 m #c:is_deep_ocean
mimic_octopus 3 c #c:is_ocean
seagull 0 c #c:is_beach
froststalker 2 m #c:is_snowy
tusklin 2 c #c:is_snowy
laviathan 5 c minecraft:the_nether
cosmaw 8 c minecraft:the_end
toucan 1 c #c:is_jungle
maned_wolf 1 c #c:is_savanna
anaconda 1 m #c:is_swamp
anteater 1 c #c:is_jungle
rocky_roller 3 m minecraft:dripstone_caves
flutter 3 c minecraft:lush_caves
gelada_monkey 2 c #c:is_mountain
jerboa 1 c #c:is_desert
terrapin 0 c #c:is_river
comb_jelly 3 c #c:is_ocean
cosmic_cod 8 c minecraft:the_end
bunfungus 1 c minecraft:mushroom_fields
bison 0 c #c:is_plains
giant_squid 3 m #c:is_deep_ocean
devils_hole_pupfish 1 c #c:is_desert
catfish 0 c #c:is_river
flying_fish 3 c #c:is_ocean
skelewag 3 m #c:is_ocean
rain_frog 1 c #c:is_desert
potoo 1 c #c:is_jungle
mudskipper 1 c minecraft:mangrove_swamp
rhinoceros 1 c #c:is_savanna
sugar_glider 0 c #minecraft:is_forest
farseer 6 m minecraft:overworld
skreecher 6 m minecraft:deep_dark
underminer 3 m #c:is_cave
murmur 3 m #c:is_cave
skunk 0 c #minecraft:is_forest
banana_slug 1 c #c:is_jungle
blue_jay 0 c #minecraft:is_forest
caiman 1 m #c:is_swamp
triops 1 c #c:is_desert
""",
    "naturalist": """
alligator 1 m #c:is_swamp
anglerfish 3 c #c:is_deep_ocean
ant 0 c #c:is_plains
bass 0 c #c:is_river
bear 1 c #minecraft:is_forest
bird 0 c #minecraft:is_forest
black_bear 1 c #minecraft:is_forest
blobfish 3 c #c:is_deep_ocean
boar 0 c #minecraft:is_forest
butterfly 0 c #c:is_plains
caterpillar 0 c #c:is_plains
capybara 1 c #c:is_jungle
catfish 0 c #c:is_river
clam 0 c #c:is_beach
crab 0 c #c:is_beach
deer 0 c #minecraft:is_forest
desert_scorpion 1 m #c:is_desert
jungle_scorpion 1 m #c:is_jungle
dragonfly 0 c #c:is_swamp
duck 0 c #c:is_river
elephant 1 c #c:is_savanna
firefly 0 c #c:is_swamp
giant_isopod 3 c #c:is_deep_ocean
giraffe 1 c #c:is_savanna
great_white_shark 3 m #c:is_ocean
hedgehog 0 c #minecraft:is_forest
hippo 1 c #c:is_savanna
jellyfish 3 c #c:is_ocean
komodo_dragon 1 m #c:is_jungle
lion 1 m #c:is_savanna
lizard 1 c #c:is_desert
mammoth 2 c #c:is_snowy
mole 0 c #c:is_plains
ostrich 1 c #c:is_savanna
piranha 1 m #c:is_jungle
rat 0 c minecraft:overworld
ray 3 c #c:is_ocean
rhino 1 c #c:is_savanna
snail 0 c #minecraft:is_forest
snake 0 c #c:is_swamp
starfish 0 c #c:is_beach
tiger 1 m #c:is_jungle
tortoise 1 c #c:is_jungle
turkey 0 c #minecraft:is_forest
vulture 1 c #c:is_badlands
whale 3 c #c:is_deep_ocean
zebra 1 c #c:is_savanna
""",
    "friendsandfoes": """
barnacle 3 m #c:is_ocean
copper_golem 1 c minecraft:overworld
crab 0 c #c:is_beach
glare 3 c minecraft:lush_caves
iceologer 2 m #c:is_snowy
illusioner 2 m #c:is_taiga
penguin 2 c #c:is_snowy
moobloom 0 c minecraft:flower_forest
rascal 1 c #c:is_cave
mauler 1 m #c:is_savanna,#c:is_badlands
tuff_golem 3 c minecraft:overworld
wildfire 5 b minecraft:the_nether
""",
    "enderzoology": """
concussion_creeper 1 m minecraft:overworld
dire_wolf 2 m #c:is_snowy
enderminy 1 m minecraft:overworld
fallen_knight 2 m minecraft:overworld
fallen_mount 2 m minecraft:overworld
infested_zombie 1 m minecraft:overworld
owl 0 c #minecraft:is_forest
wither_cat 4 m #c:is_swamp
wither_witch 4 m #c:is_swamp
""",
    "variantsandventures": """
gelid 2 m #c:is_snowy
thicket 1 m #c:is_jungle
verdant 1 m #c:is_jungle
murk 3 m #c:is_ocean
""",
}

# Acts by biome word, for the two Overhaul mods (their habitats come from the index).
OVERHAUL_ACTS = [("end", 8), ("crimson", 5), ("warped", 5), ("nether", 5), ("soulsand", 5), ("cave", 3),
                 ("dripstone", 3), ("coral", 3), ("ocean", 3), ("snowy", 2), ("ice", 2), ("spruce", 2),
                 ("hills", 2), ("windswept", 2), ("desert", 1), ("badlands", 1), ("jungle", 1), ("bamboo", 1),
                 ("swamp", 1), ("savann", 1), ("mushroom", 1), ("beach", 0), ("birch", 0), ("dark_oak", 0),
                 ("flower", 0)]
# Ring floors (#1087): creatures that roam everywhere (night hunters, ocean and cave dwellers) or whose drops open later,
# held to an act and spawning naturally only from that act's ring outward (Exile Wilderness RingFloors reads the
# exile_wilderness:ring_floor/<ring> tags gen_fauna writes from this). Danger rises with distance: a brave player meets
# them early by going out. Enderman Overhaul's are the ones whose pearls open later (summoner 4, bubble 3, icy 2).
RING_FLOORS = {"species:ghoul": 3, "species:quake": 3, "enderzoology:fallen_knight": 3, "enderzoology:fallen_mount": 3,
               "enderzoology:dire_wolf": 3, "variantsandventures:murk": 3, "variantsandventures:thicket": 3,
               "endermanoverhaul:dark_oak_enderman": 4, "endermanoverhaul:coral_enderman": 3,
               "endermanoverhaul:snowy_enderman": 2}
OVERHAUL_EXTRA = {"endermanoverhaul:scarab": (1, ["#c:is_desert"]),
                  "endermanoverhaul:spirit": (5, ["minecraft:soul_sand_valley"])}

# Mid-bosses (Ian, 2026-11-29: both come in). No ladder rung and no core: only Frontier and the ladder add rungs.
MIDBOSSES = {
    "friendsandfoes:wildfire": ("Its citadel in the Nether; it wakes when you enter. Shields of four blazes",
                                "Drops blaze rods and its crown fragments; no core, no ladder rung"),
    "alexsmobs:void_worm": ("Summoned by dropping a Mysterious Worm into the End's void",
                            "Drops its eye, mandible, beak and effigy; no core, no ladder rung"),
}

# Two mods ship the same animal: one spawn stays, the other is removed (neoforge:remove_spawns, which runs after
# every add). The kept one has the richer verb; the other mod's items stay.
DEDUPE = {
    "naturalist:blobfish": "alexsmobs:blobfish (bursts when hauled up from the deep)",
    "naturalist:catfish": "alexsmobs:catfish (three sizes, swallows items)",
    "naturalist:elephant": "alexsmobs:elephant (carries a chest, trades)",
    "naturalist:komodo_dragon": "alexsmobs:komodo_dragon (venomous spit, tameable)",
    "naturalist:rhino": "alexsmobs:rhinoceros",
    "alexsmobs:tiger": "naturalist:tiger (tiger, white tiger, leopard and black panther coats)",
    "naturalist:butterfly": "Bok's butterflies (40 species, the Bug Collector's Bible)",
    "naturalist:caterpillar": "Bok's butterflies' caterpillars",
    "naturalist:rat": "exile_legends:rat (the settlement pest)",
    "naturalist:crab": "friendsandfoes:crab (claws extend reach)",
    "naturalist:turkey": "hybrid_birds:turkey (the live bird; Autumnity's roast is the dish, #657)",
}

# Item calls: (glob or id, change, act, gate, replaced_by, notes). Later rows win.
GEAR = "Gear rule: weapons, armour and tools come from Tinkers"
VANITY = "Vanity only: worn in a vanity slot, shown over armour, gives nothing (exile_core:vanity_only)"
ITEMS = [
    # catch-alls first
    ("alexsmobs:*", "keep", 0, "Dropped by its mob, or made from those drops where the mob lives", "", "Catch-all; rows below override"),
    ("alexsmobs:spawn_egg_*", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    ("alexsmobs:*_bucket", "keep", 0, "A water bucket on the fish or critter", "", "Fish and small swimmers"),
    ("alexsmobs:*_hand", "hide", "-", "Not an item: a held-model variant", "", ""),
    ("alexsmobs:*_inventory", "hide", "-", "Not an item: an inventory-model variant", "", ""),
    ("alexsmobs:*_blocking", "hide", "-", "Not an item: a model variant", "", ""),
    ("alexsmobs:*_3d*", "hide", "-", "Not an item: a model variant", "", ""),
    ("alexsmobs:tab_icon", "hide", "-", "Not an item: creative tab icon", "", ""),
    ("alexsmobs:effect_item", "hide", "-", "Not an item: display helper", "", ""),
    ("alexsmobs:fancy_item", "hide", "-", "Not an item: display helper", "", ""),
    ("naturalist:*", "keep", 0, "Dropped by its mob, or made from those drops where the mob lives", "", "Catch-all; rows below override"),
    ("naturalist:*_spawn_egg", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    ("naturalist:*_bucket", "keep", 0, "A water bucket on the fish or critter", "", ""),
    ("naturalist:variant/*", "hide", "-", "Not an item: a bucket or critter model variant", "", ""),
    ("naturalist:snail/*", "hide", "-", "Not an item: a colour variant model", "", ""),
    ("naturalist:snail_shell/*", "hide", "-", "Not an item: a colour variant model", "", ""),
    ("naturalist:*shellstone*", "keep", 0, "Shellstone: crafted from shells on the beach", "", "Decor family stone (beach)"),
    ("naturalist:*froglass*", "keep", 1, "Froglass: froglights and glass", "", "Decor glass"),
    ("friendsandfoes:*", "keep", 0, "Dropped by its mob, or crafted as in the mod", "", "Catch-all; rows below override"),
    ("friendsandfoes:*_spawn_egg", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    ("friendsandfoes:*_beehive", "keep", 0, "Planks and honeycomb, one hive per wood", "", "Decor: beehives for every wood"),
    ("friendsandfoes:*copper_button", "keep", 1, "Copper ingot", "", "The copper golem presses these"),
    ("friendsandfoes:*lightning_rod", "keep", 1, "Copper ingots", "", "Weathering lightning rods; the copper golem polishes them"),
    ("enderzoology:*", "keep", 1, "Dropped by its mob, or crafted from those drops", "", "Catch-all; rows below override"),
    ("enderzoology:*_spawn_egg", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    ("endermanoverhaul:*", "keep", 1, "Dropped by its enderman", "", "Catch-all; rows below override"),
    ("endermanoverhaul:*_spawn_egg", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    ("creeperoverhaul:*", "keep", 1, "Dropped by its creeper", "", "Catch-all"),
    ("creeperoverhaul:*_spawn_egg", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    ("variantsandventures:*_spawn_egg", "hide", 0, "Creative only", "", "Every mob has its own mob: row"),
    # gear rule (Alex's)
    ("alexsmobs:crocodile_chestplate", "cut", "-", GEAR, "tconstruct:turtle_shell (crocodile scutes)", "Scute verb moves to the Tinkers modifier"),
    ("alexsmobs:spiked_turtle_shell", "cut", "-", GEAR, "tconstruct:thorns (spiked scutes)", ""),
    ("alexsmobs:rocky_chestplate", "cut", "-", GEAR, "tconstruct:knockback_resistance (rocky shells)", ""),
    ("alexsmobs:froststalker_helmet", "cut", "-", GEAR, "tconstruct:frost_walker (froststalker horns)", ""),
    ("alexsmobs:centipede_leggings", "cut", "-", GEAR, "", ""),
    ("alexsmobs:emu_leggings", "cut", "-", GEAR, "", ""),
    ("alexsmobs:flying_fish_boots", "cut", "-", GEAR, "", ""),
    ("alexsmobs:roadrunner_boots", "cut", "-", GEAR, "", ""),
    ("alexsmobs:moose_headgear", "hook", 1, VANITY, "exile_core vanity slot", "Antlers as a hat"),
    ("alexsmobs:tarantula_hawk_elytra*", "cut", "-", GEAR + "; wings come from the Gale Orrery", "exile_frontier Gale Orrery wings", ""),
    ("alexsmobs:fedora", "hook", 1, VANITY, "exile_core vanity slot", "Hat"),
    ("alexsmobs:sombrero", "hook", 1, VANITY, "exile_core vanity slot", "Hat"),
    ("alexsmobs:sombrero_upside_down", "hide", "-", "Not an item: a model variant", "", ""),
    ("alexsmobs:novelty_hat", "hook", 1, VANITY, "exile_core vanity slot", "Hat"),
    ("alexsmobs:frontier_cap", "hook", 1, VANITY, "exile_core vanity slot", "Hat"),
    ("alexsmobs:unsettling_kimono", "hook", 1, VANITY, "exile_core vanity slot", "Robe"),
    ("alexsmobs:shield_of_the_deep*", "cut", "-", GEAR, "Tinkers shields", ""),
    ("alexsmobs:skelewag_sword*", "cut", "-", GEAR, "Tinkers swords", ""),
    ("alexsmobs:tendon_whip*", "cut", "-", GEAR, "", ""),
    ("alexsmobs:hemolymph_blaster*", "cut", "-", GEAR, "", ""),
    ("alexsmobs:blood_sprayer*", "cut", "-", GEAR, "", ""),
    ("alexsmobs:blood_gun_empty", "cut", "-", GEAR, "", ""),
    ("alexsmobs:stink_ray*", "cut", "-", GEAR, "", ""),
    ("alexsmobs:pocket_sand", "cut", "-", GEAR, "", ""),
    ("alexsmobs:ghostly_pickaxe", "cut", "-", GEAR, "Tinkers pickaxes", ""),
    ("alexsmobs:shark_tooth_arrow", "cut", "-", GEAR, "Tinkers arrows", ""),
    ("alexsmobs:enderiophage_rocket", "cut", "-", GEAR, "", ""),
    ("alexsmobs:squid_grapple", "cut", "-", GEAR, "tconstruct:grapple (lost tentacles)", ""),
    ("alexsmobs:*dimensional_carver*", "cut", "-", "Breaks the travel rules (a portal anywhere)", "", "Its shards go too"),
    ("alexsmobs:animal_dictionary", "cut", "-", "One bestiary", "exile_core Artificer's Bestiary (#19)", ""),
    ("alexsmobs:transmutation_table", "cut", "-", "Item conversion breaks finite resources", "", ""),
    ("alexsmobs:straddleboard", "keep", 5, "Straddlite from straddlers in the basalt deltas", "", "Lava surfing: its own verb"),
    ("alexsmobs:straddle_*", "keep", 5, "Straddlite from straddlers in the basalt deltas", "", "Strider tack"),
    ("alexsmobs:echolocator", "keep", 3, "Cachalot echo from the deep ocean", "", "Design call: locator; finds caves"),
    ("alexsmobs:endolocator", "keep", 8, "Ender residue in the End", "", "Design call: locator; finds End cities"),
    ("alexsmobs:pupfish_locator*", "keep", 1, "A desert pupfish", "", "Design call: locator"),
    ("alexsmobs:void_worm_*", "keep", 8, "Void Worm drops (an End mid-boss)", "", "Decor and the Void Worm Effigy"),
    # Naturalist
    ("naturalist:capture_net", "cut", "-", "One catching verb", "supplementaries:jar and supplementaries:cage", "Critters go in jars and cages (Bug Collector's Bible)"),
    ("naturalist:knapsack*", "cut", "-", "One bag", "Sophisticated Backpacks", ""),
    ("naturalist:ant", "hide", "-", "Only the capture net made it", "a jar", "Caught in a Supplementaries jar instead"),
    ("naturalist:queen_ant", "hide", "-", "Only the capture net made it", "a jar", ""),
    ("naturalist:bee", "hide", "-", "Only the capture net made it", "a jar", ""),
    ("naturalist:butterfly", "hide", "-", "Only the capture net made it", "a jar", ""),
    ("naturalist:caterpillar", "hide", "-", "Only the capture net made it", "a jar", ""),
    ("naturalist:crab", "hide", "-", "Only the capture net made it", "a cage", ""),
    ("naturalist:dragonfly", "hide", "-", "Only the capture net made it", "a jar", ""),
    ("naturalist:endermite", "hide", "-", "Only the capture net made it", "a jar", ""),
    ("naturalist:firefly", "hide", "-", "Only the capture net made it", "a jar", ""),
    ("naturalist:hedgehog", "hide", "-", "Only the capture net made it", "a cage", ""),
    ("naturalist:rat", "hide", "-", "Only the capture net made it", "a cage", ""),
    ("naturalist:scorpion", "hide", "-", "Only the capture net made it", "a jar", ""),
    ("naturalist:silverfish", "hide", "-", "Only the capture net made it", "a jar", ""),
    ("naturalist:snail", "hide", "-", "Only the capture net made it", "a jar", ""),
    # Friends&Foes
    ("friendsandfoes:wildfire_crown", "hook", 5, VANITY, "exile_core vanity slot", "Trophy of the Wildfire mid-boss: crafted from the fragments it drops"),
    ("friendsandfoes:wildfire_crown_*_trim", "hide", "-", "Not an item: a trim model variant", "", ""),
    ("friendsandfoes:totem_of_freezing", "keep", 2, "The Iceologer drops it", "", "Charm: one verb (freezes attackers when you'd die)"),
    ("friendsandfoes:totem_of_illusion", "keep", 2, "The Illusioner drops it", "", "Charm: one verb (decoys when you'd die)"),
    # Ender Zoology
    ("enderzoology:hunting_bow*", "cut", "-", GEAR, "Tinkers bows", ""),
    # Enderman Overhaul
    ("endermanoverhaul:corrupted_blade", "cut", "-", GEAR, "Tinkers swords", ""),
    ("endermanoverhaul:corrupted_shield*", "cut", "-", GEAR, "Tinkers shields", ""),
    ("endermanoverhaul:*_hood", "hook", 2, VANITY, "exile_core vanity slot", "For looks only, so it does not calm endermen (a carved pumpkin does)"),
    ("endermanoverhaul:ancient_pearl", "cut", "-", "Summoning is Iron's Spells' job", "", ""),
    ("endermanoverhaul:crimson_pearl", "cut", "-", "Stat-only pearl (material roles rule)", "minecraft:ender_pearl", ""),
    ("endermanoverhaul:warped_pearl", "cut", "-", "Stat-only pearl (material roles rule)", "minecraft:ender_pearl", ""),
    ("endermanoverhaul:soul_pearl", "keep", 5, "Soul sand valley endermen", "", "Verb: binds a mob"),
    ("endermanoverhaul:summoner_pearl", "keep", 4, "Dark oak endermen", "", "Verb: calls a mob to you"),
    ("endermanoverhaul:bubble_pearl", "keep", 3, "Coral endermen", "", "Verb: floats you up"),
    ("endermanoverhaul:icy_pearl", "keep", 2, "Snowy and ice spikes endermen", "", "Verb: freezes where it lands"),
    ("endermanoverhaul:corrupted_pearl", "keep", 8, "End endermen", "", "Verb: random teleport"),
]

# Mob enchantments: the vanilla family's enchantment tags replace every jar's lists, and these are not in them.
ENCHANTMENTS = [
    ("enderzoology", "soulbound", "tconstruct:soulbound"), ("enderzoology", "repellent", ""),
    ("enderzoology", "decay", "tconstruct:necrotic"), ("enderzoology", "withering", ""),
    ("alexsmobs", "board_return", ""), ("alexsmobs", "lavawax", ""), ("alexsmobs", "serpentfriend", ""),
    ("alexsmobs", "straddle_jump", ""),
]

# Recipes switched off whose output stays: (namespace, recipe path, name, replaced_by, why).
RECIPES = [
    ("alexsmobs", "kangaroo_hide_to_leather", "Leather from kangaroo hide", "minecraft:leather",
     "Hides are raw hides (#exile_core:raw_hides): barked with two bark strips, dried to leather"),
]

# Food: id -> (calories, carbs, protein, fat, vitamins, tier, group, poison). Scaled to vanilla's rows.
_RAW_MEAT = lambda kcal, p, f, poison=0.1: (kcal, 0, p, f, 0, "raw", "raw_meat", poison)
_RAW_FISH = lambda kcal, p, f, v=1, poison=0.1: (kcal, 0, p, f, v, "raw", "raw_fish", poison)
_COOKED = lambda kcal, p, f, v=0, c=0: (kcal, c, p, f, v, "campfire", "cooked", 0)
_DISH = lambda kcal, c, p, f, v: (kcal, c, p, f, v, "cooked", "cooked", 0)
FOODS = {
    "naturalist": {
        "venison": _RAW_MEAT(260, 10, 2), "cooked_venison": _COOKED(360, 13, 4),
        "morsel": (60, 0, 2, 1, 0, "raw", "raw_meat", 0.2),
        "duck": _RAW_MEAT(240, 8, 6, 0.3), "cooked_duck": _COOKED(360, 11, 9),
        "drumstick": _RAW_MEAT(220, 9, 3, 0.3), "cooked_drumstick": _COOKED(320, 12, 4),
        "bushmeat": _RAW_MEAT(240, 9, 4, 0.3), "cooked_bushmeat": _COOKED(340, 12, 5),
        "mammoth_meat": _RAW_MEAT(320, 10, 9), "cooked_mammoth_meat": _COOKED(440, 13, 11),
        "lizard_tail": _RAW_MEAT(80, 4, 1, 0.3), "cooked_lizard_tail": _COOKED(140, 6, 1),
        "bass": _RAW_FISH(200, 8, 2), "cooked_bass": _COOKED(300, 12, 4, 2),
        "catfish": _RAW_FISH(200, 8, 3), "cooked_catfish": _COOKED(300, 12, 5, 2),
        "piranha": _RAW_FISH(140, 7, 1), "cooked_piranha": _COOKED(240, 10, 2, 2),
        "anglerfish": _RAW_FISH(180, 8, 2), "cooked_anglerfish": _COOKED(280, 11, 3, 2),
        "blobfish": _RAW_FISH(100, 4, 2, 0, 0.3), "cooked_blobfish": _COOKED(180, 6, 3, 1),
        "clam_meat": _RAW_FISH(90, 6, 1, 2, 0.3), "cooked_clam_meat": _COOKED(160, 8, 1, 3, 2),
        "crab_meat": _RAW_FISH(120, 8, 1, 2), "cooked_crab_meat": _COOKED(200, 10, 1, 3),
        "cooked_egg": _COOKED(160, 7, 6, 2, 1),
    },
    "alexsmobs": {
        "banana": (110, 14, 1, 0, 6, "raw", "fruit", 0),
        "gongylidia": (60, 6, 1, 0, 2, "raw", "fruit", 0),
        "raw_catfish": _RAW_FISH(200, 8, 3), "cooked_catfish": _COOKED(300, 12, 5, 2),
        "blobfish": _RAW_FISH(100, 4, 2, 0, 0.3), "flying_fish": _RAW_FISH(160, 7, 2),
        "cosmic_cod": _RAW_FISH(200, 8, 2),
        "kangaroo_meat": _RAW_MEAT(240, 11, 1), "cooked_kangaroo_meat": _COOKED(340, 14, 2),
        "moose_ribs": _RAW_MEAT(300, 10, 7), "cooked_moose_ribs": _COOKED(420, 13, 9),
        "lobster_tail": _RAW_FISH(140, 9, 1, 2), "cooked_lobster_tail": _COOKED(220, 11, 1, 3),
        "boiled_emu_egg": _COOKED(400, 16, 12, 3, 2),
        "kangaroo_burger": _DISH(700, 30, 18, 10, 4),
        "shrimp_fried_rice": _DISH(650, 40, 12, 6, 4),
        "sopa_de_macaco": _DISH(600, 14, 16, 10, 8),
        "mosquito_repellent_stew": _DISH(300, 12, 4, 2, 6),
    },
    "enderzoology": {"enderios": _DISH(250, 30, 3, 2, 4)},
}

# Raw pelts join exile_core:hides (hide sacks now; the tanning rack when Tailoring's tanning pits land).
HIDES = ["naturalist:hide", "naturalist:fur", "alexsmobs:kangaroo_hide", "alexsmobs:bison_fur", "alexsmobs:bear_fur"]

# Alchemy: roster slots the fauna thread was to fill. The real drop goes first; the vanilla placeholder stays after it.
ALCHEMY = {
    "scorpion_venom": ["naturalist:scorpion_poison_gland"],
    "polar_bear_fat": ["naturalist:fat"],
    "deer_sinew": ["alexsmobs:elastic_tendon"],
    "raw_meat": ["naturalist:venison", "naturalist:bushmeat", "naturalist:mammoth_meat",
                 "alexsmobs:kangaroo_meat", "alexsmobs:moose_ribs"],
}

# The cut armour's verbs as alternative inputs to Tinkers' own modifiers (copied from Tinkers 3.12.1's recipes).
TINKERS = {
    "turtle_shell_crocodile": {"type": "tconstruct:incremental_modifier", "allow_crystal": True, "amount_per_item": 1,
        "input": {"item": "alexsmobs:crocodile_scute"}, "needed_per_level": 5, "result": "tconstruct:turtle_shell",
        "slots": {"defense": 1}, "tools": {"tag": "tconstruct:modifiable/armor"}},
    "thorns_spiked_scute": {"type": "tconstruct:incremental_modifier", "allow_crystal": True, "amount_per_item": 5,
        "input": {"item": "alexsmobs:spiked_scute"}, "level": {"max": 3}, "needed_per_level": 25,
        "result": "tconstruct:thorns", "slots": {"upgrades": 1},
        "tools": [{"tag": "tconstruct:modifiable/armor/worn"}, {"tag": "tconstruct:modifiable/shields"}]},
    "knockback_resistance_rocky_shell": {"type": "tconstruct:modifier", "allow_crystal": True,
        "inputs": [{"item": "alexsmobs:rocky_shell"}, {"item": "alexsmobs:rocky_shell"}, {"item": "alexsmobs:rocky_shell"}],
        "level": 1, "result": "tconstruct:knockback_resistance", "slots": {"defense": 1},
        "tools": {"tag": "tconstruct:modifiable/armor"}},
    "frost_walker_froststalker": {"type": "tconstruct:modifier", "allow_crystal": True,
        "inputs": [{"item": "alexsmobs:froststalker_horn"}, {"item": "minecraft:blue_ice"}, {"item": "alexsmobs:froststalker_horn"}],
        "level": 1, "result": "tconstruct:frost_walker", "slots": {"abilities": 1},
        "tools": {"tag": "tconstruct:modifiable/armor/boots"}},
    "grapple_lost_tentacle": {"type": "tconstruct:modifier", "allow_crystal": True, "check_trait_level": True,
        "inputs": [{"item": "alexsmobs:lost_tentacle"}, {"item": "minecraft:chain"}, {"item": "alexsmobs:lost_tentacle"}],
        "level": 1, "result": "tconstruct:grapple", "slots": {"abilities": 1},
        "tools": {"tag": "tconstruct:modifiable/fishing_rods"}},
}

# Critters for Supplementaries jars and cages, added to tools/guides/critters.json (the Bug Collector's Bible).
CRITTERS = {
    "jar": ["naturalist:ant", "naturalist:firefly", "naturalist:dragonfly", "naturalist:snail", "alexsmobs:fly",
            "alexsmobs:cockroach", "alexsmobs:leafcutter_ant", "alexsmobs:triops", "alexsmobs:hummingbird",
            "alexsmobs:rain_frog", "alexsmobs:banana_slug", "alexsmobs:flutter"],
    "cage": ["naturalist:hedgehog", "naturalist:bird", "naturalist:mole", "naturalist:lizard", "naturalist:snake",
             "naturalist:duck", "naturalist:tortoise", "alexsmobs:jerboa", "alexsmobs:sugar_glider", "alexsmobs:potoo",
             "alexsmobs:blue_jay", "alexsmobs:crow", "alexsmobs:toucan", "alexsmobs:seagull", "alexsmobs:roadrunner",
             "alexsmobs:raccoon", "alexsmobs:skunk", "alexsmobs:platypus", "alexsmobs:terrapin",
             "alexsmobs:capuchin_monkey", "alexsmobs:rattlesnake", "enderzoology:owl", "friendsandfoes:penguin",
             "friendsandfoes:crab", "friendsandfoes:glare"],
    "cage_baby": ["naturalist:deer", "naturalist:boar", "naturalist:capybara", "naturalist:zebra", "naturalist:turkey",
                  "naturalist:ostrich", "alexsmobs:gazelle", "alexsmobs:kangaroo", "alexsmobs:emu", "alexsmobs:bison",
                  "alexsmobs:moose", "alexsmobs:tusklin", "friendsandfoes:moobloom"],
}

# Wave 3 (Spawn, Species): fauna_wave3.py holds their calls in these same shapes; merged here so every consumer reads
# one table. Its new blocks (RECIPE_CUTS, PLACES, OVERRIDES, LOOT_SWAP) start empty for the seven mods above.
import fauna_wave3 as _w3  # noqa: E402

for _ns, _block in _w3.MOBS.items():
    MOBS[_ns] = _block
DEDUPE.update(_w3.DEDUPE)
ITEMS += _w3.ITEMS
ENCHANTMENTS += _w3.ENCHANTMENTS
FOODS.update(_w3.FOODS)
for _slot, _items in _w3.ALCHEMY.items():
    ALCHEMY[_slot] = _items + [i for i in ALCHEMY.get(_slot, []) if i not in _items]
TINKERS.update(_w3.TINKERS)
CRITTERS_GONE = list(_w3.CRITTERS_GONE)
for _holder, _ids in _w3.CRITTERS.items():
    CRITTERS[_holder] = [e for e in CRITTERS[_holder] if e not in CRITTERS_GONE] + _ids
RECIPE_CUTS, PLACES, OVERRIDES = _w3.RECIPE_CUTS, _w3.PLACES, _w3.OVERRIDES
LOOT_SWAP, LOOT_SWAP_NAMESPACES = _w3.LOOT_SWAP, _w3.LOOT_SWAP_NAMESPACES
