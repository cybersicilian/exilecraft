"""The Let's Do family's calls, as data (gen_letsdo.py applies them). Ian, 2026-11-29: "pull in all the Let's Do
mods", then "aggressively apply our content design principles" (docs/progression/README.md, rules 1-11).

A rule is (namespace or "*", id globs, call). The first rule that matches an id wins; NS_DEFAULTS covers the rest.
A call names: change (README change words), act (int, "auto" from the recipe's materials, or "-" for cut), gate,
station, skill, replaced_by and notes. Rulings by Ian (question cards, 2026-11-29) are marked "Ian".
"""

SERVING_NAMES = {"brewery:beer_mug": "Flower Mug", "brewery:beer_wheat": "Hopped Wheat Beer"}
KEG_DRINKS = {
    "brewery:beer_barley": (1, "Ferment water with hops, dried barley and yeast in the keg, Cooking 5", "Pour 250 mB into a tankard."),
    "brewery:beer_haley": (8, "Ferment water with hops, popped chorus fruit and yeast in the keg, Cooking 55", "Pour 250 mB into a tankard."),
    "brewery:beer_hops": (1, "Ferment water with two portions of hops and yeast in the keg, Cooking 5", "Pour 250 mB into a tankard."),
    "brewery:beer_nettle": (1, "Ferment water with hops, wild nettle and yeast in the keg, Cooking 5", "Pour 250 mB into a tankard."),
    "brewery:beer_oat": (1, "Ferment water with hops, dried oat and yeast in the keg, Cooking 5", "Pour 250 mB into a tankard."),
    "brewery:beer_wheat": (1, "Ferment plain beer with hops and dried wheat in the keg, Cooking 5", "Pour 250 mB into a tankard."),
    "brewery:dark_brew": (1, "Ferment water with JoJannik, Lilitu and MaggoAllan whiskeys in the keg, Cooking 5", "Pour 250 mB into a glass bottle."),
    "brewery:whiskey_ak": (1, "Ferment water with dried oat, dried corn and yeast in the keg, Cooking 5", "Pour 250 mB into a glass bottle."),
    "brewery:whiskey_carrasconlabel": (1, "Ferment water with dried wheat, dried corn and yeast in the keg, Cooking 5", "Pour 250 mB into a glass bottle."),
    "brewery:whiskey_cristelwalker": (1, "Ferment water with two portions of dried corn and yeast in the keg, Cooking 5", "Pour 250 mB into a glass bottle."),
    "brewery:whiskey_highland_hearth": (1, "Ferment water with dried wheat, dried oat and yeast in the keg, Cooking 5", "Pour 250 mB into a glass bottle."),
    "brewery:whiskey_jamesons_malt": (1, "Ferment water with dried barley, dried oat and yeast in the keg, Cooking 5", "Pour 250 mB into a glass bottle."),
    "brewery:whiskey_jojannik": (1, "Ferment water with two portions of dried barley and yeast in the keg, Cooking 5", "Pour 250 mB into a glass bottle."),
    "brewery:whiskey_lilitusinglemalt": (1, "Ferment water with dried wheat, dried barley and yeast in the keg, Cooking 5", "Pour 250 mB into a glass bottle."),
    "brewery:whiskey_maggoallan": (1, "Ferment water with two portions of dried wheat and yeast in the keg, Cooking 5", "Pour 250 mB into a glass bottle."),
    "brewery:whiskey_smokey_reverie": (1, "Ferment water with two portions of dried oat and yeast in the keg, Cooking 5", "Pour 250 mB into a glass bottle."),
}

LEVEL = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75}

NAMESPACES = ["farm_and_charm", "bakery", "candlelight", "brewery", "herbalbrews", "smoker", "wok_and_bowl", "meadow",
              "bloomingnature", "alpinewhispers", "wildernature", "beachparty", "camping", "lilis_lucky_lures",
              "furniture", "hearth_and_timber", "lilis_pottery", "vinery"]
# Mods outside the family whose ids Ian's rulings change (their own family owns every other id).
RULED = ["crabbersdelight"]

KITCHEN = {"station": "exile:kitchen", "skill": "cooking"}
FIELD = {"station": "", "skill": "farming"}
BUILD = {"station": "exile:carpentry_bench", "skill": "construction"}
STONE = {"station": "exile:masonry_table", "skill": "construction"}
LOOM = {"station": "exile:loom", "skill": "tailoring"}

# Merged items: the id stays for compatibility, recipes and loot that name it take the replacement instead.
MERGES = {
    "farm_and_charm:tomato": "farmersdelight:tomato", "farm_and_charm:tomato_seeds": "farmersdelight:tomato_seeds",
    "farm_and_charm:wild_tomatoes": "farmersdelight:wild_tomatoes", "farm_and_charm:rotten_tomato": "farmersdelight:rotten_tomato",
    "farm_and_charm:onion": "farmersdelight:onion", "farm_and_charm:wild_onions": "farmersdelight:wild_onions",
    "farm_and_charm:tomato_bag": "farmersdelight:tomato_crate", "farm_and_charm:onion_bag": "farmersdelight:onion_crate",
    "farm_and_charm:carrot_bag": "farmersdelight:carrot_crate", "farm_and_charm:potato_bag": "farmersdelight:potato_crate",
    "farm_and_charm:beetroot_bag": "farmersdelight:beetroot_crate",
    "farm_and_charm:flour": "create:wheat_flour", "farm_and_charm:dough": "create:dough",
    "farm_and_charm:raw_pasta": "farmersdelight:raw_pasta", "farm_and_charm:rope": "supplementaries:rope",
    "farm_and_charm:compost": "farmersdelight:organic_compost", "farm_and_charm:fertilized_soil": "farmersdelight:rich_soil",
    "farm_and_charm:fertilized_farmland": "farmersdelight:rich_soil_farmland",
    "farm_and_charm:bacon": "farmersdelight:bacon", "farm_and_charm:cooked_bacon": "farmersdelight:cooked_bacon",
    "farm_and_charm:chicken_parts": "farmersdelight:chicken_cuts",
    "farm_and_charm:cooked_chicken_parts": "farmersdelight:cooked_chicken_cuts",
    "farm_and_charm:minced_beef": "farmersdelight:minced_beef", "farm_and_charm:cooked_minced_beef": "farmersdelight:beef_patty",
    "wok_and_bowl:rice": "farmersdelight:rice", "wok_and_bowl:wild_rice": "farmersdelight:wild_rice",
    "wok_and_bowl:rice_bag": "farmersdelight:rice_bag", "wok_and_bowl:rice_bundle": "farmersdelight:rice_bale",
    "herbalbrews:coffee_beans": "createcafe:coffee_beans",
    "meadow:alpine_salt": "chemlib:sodium_chloride_dust",
    "wildernature:thick_leather": "minecraft:leather",
    # One pancake (#657, the default owner): Supplementaries' stackable pancake, which takes Autumnity's syrup.
    "bakery:pancake": "supplementaries:pancake", "farm_and_charm:oat_pancake": "supplementaries:pancake",
    "farm_and_charm:oat_pancake_block": "supplementaries:pancake",
}
# Crabber's Delight's palm set merges into Beachparty's (Ian: "Beachparty's" palm), suffix for suffix.
PALM = ["boat", "button", "chest_boat", "door", "fence", "fence_gate", "hanging_sign", "leaves", "log", "planks",
        "pressure_plate", "sign", "slab", "stairs", "wood", "stripped_palm_log", "stripped_palm_wood"]
for s in PALM:
    a = s if s.startswith("stripped") else "palm_" + s
    MERGES["crabbersdelight:" + a] = "beachparty:" + a
# One cheese, Expanded Delight's casks (Ian, 2026-11-29): Meadow's wheels and slices become the cask's. Its milks
# without a cask of their own (buffalo, sheep, grain, amethyst, warped) give the plain cheese.
for milk in ("", "buffalo_", "sheep_", "grain_", "amethyst_", "warped_"):
    for cut in ("wheel", "slice"):
        MERGES[f"meadow:{milk}cheese_{cut}"] = f"expandeddelight:cheese_{cut}"
MERGES["meadow:goat_cheese_wheel"] = "expandeddelight:goat_cheese_wheel"
MERGES["meadow:goat_cheese_slice"] = "expandeddelight:goat_cheese_slice"
MERGES["meadow:cheese_sandwich"] = "expandeddelight:cheese_sandwich"

# Recipe types moved onto the pack's one station for the job (rule 1); the originals are switched off.
CONVERT = {
    "farm_and_charm:pot_cooking": "fd_cooking", "farm_and_charm:roaster": "fd_cooking", "meadow:cooking": "fd_cooking",
    "farm_and_charm:cutting_board": "fd_cutting", "farm_and_charm:cutting_board_assembly": "shapeless",
    "brewery:brewing": "keg",
    # Ian, 2026-11-29: Kaleidoscope's wok stays (DESIGN-CALLS, food item 3); Wok & Bowl's dishes fold into it
    "wok_and_bowl:wok": "kc_wok", "wok_and_bowl:steaming": "kc_steamer",
}
# Recipe types switched off with nothing to convert to (their job is done elsewhere).
DROP_TYPES = {"meadow:woodcutting", "beachparty:mini_fridge_freezing", "lilis_lucky_lures:fish_trap",
              "herbalbrews:cauldron_brewing", "camping:backpack_upgrade",
              "meadow:cheese"}  # Ian, 2026-11-29: Expanded Delight's casks are the one cheese

WEAR = ["*dungarees", "*_hat", "*brewfest_*", "*bikini", "*trunks", "*crocs", "*sunglasses",
        "*fur_cloak", "*swim_wings"]

RULES = [
    # ---- across the family ----
    ("*", ["*_spawn_egg"], dict(change="hide", act=0, gate="Creative only", notes="Spawn eggs are not offered")),
    ("*", ["*_banner", "*_wall_banner"], dict(change="cut", act="-", gate="Cut",
        replaced_by="the Ledger", notes="Completionist banners reward collecting; the Ledger tracks that (rule 4). WilderNature's bounty banners go with its bounties")),
    ("*", WEAR, dict(change="cut", act="-", gate="Cut", replaced_by="Tinkers armor; Simple Hats for looks",
        notes="Rule 6: no other mod's armor or wear in the armor slots")),
    # Crop blocks whose seeds merged into Farmer's Delight's: nothing plants them any more (their wild patches are off).
    ("*", ["farm_and_charm:tomato_crop", "farm_and_charm:tomato_crop_body", "farm_and_charm:onion_crop",
           "wok_and_bowl:rice_crop"], dict(change="hide", act=0, gate="Merged crop",
        replaced_by="Farmer's Delight's crop", notes="Its seed merged into Farmer's Delight's, so the block is never planted")),
    # ---- Farm & Charm: husbandry and the farmhouse kitchen ----
    ("farm_and_charm", ["farm_and_charm:cooking_pot", "farm_and_charm:cooking_saucepan", "farm_and_charm:roaster"],
     dict(change="cut", act="-", gate="Cut", replaced_by="farmersdelight:cooking_pot",
          notes="One cooking pot (rule 1). Every pot and roaster recipe of the Let's Do set is now a Farmer's Delight cooking recipe")),
    ("farm_and_charm", ["farm_and_charm:cutting_board"], dict(change="cut", act="-", gate="Cut",
        replaced_by="farmersdelight:cutting_board", notes="One cutting board. Cuts are Farmer's Delight cutting recipes with a knife; plated assemblies are shapeless crafting at the kitchen")),
    ("farm_and_charm", ["farm_and_charm:stove"], dict(change="keep", act=1, gate="Act 1 kitchen: iron and bricks, Cooking 5",
        **KITCHEN, notes="Verb: baking. The oven of the set: Bakery's breads and cakes, Candlelight's roasts")),
    ("farm_and_charm", ["farm_and_charm:crafting_bowl"], dict(change="keep", act=0, gate="Act 0 kitchen, Cooking 1",
        **KITCHEN, notes="Verb: mixing batters and doughs (cake, sweet and pie doughs)")),
    ("farm_and_charm", ["farm_and_charm:mincer"], dict(change="keep", act=1, gate="Act 1 kitchen: iron, Cooking 5",
        **KITCHEN, notes="Verb: mincing meat and grinding grain; husbandry set (#21)")),
    ("farm_and_charm", ["farm_and_charm:*silo*"], dict(change="keep", act="auto", gate="Drying rack at the farm, Farming",
        station="", skill="farming", notes="Verb: drying (grain and meat); dried grain feeds the keg's beers")),
    ("farm_and_charm", ["farm_and_charm:feeding_trough"], dict(change="cut", act="-", gate="Cut",
        replaced_by="animal_feeding_trough:feeding_trough", notes="One trough (Ian, 2026-11-29; food family row wins)")),
    ("farm_and_charm", ["farm_and_charm:*cleaver", "farm_and_charm:pitchfork"], dict(change="cut", act="-", gate="Cut",
        replaced_by="tconstruct:cleaver", notes="Rule 6: tools and weapons are Tinkers")),
    ("farm_and_charm", ["farm_and_charm:plow", "farm_and_charm:seeder", "farm_and_charm:supply_cart"], dict(
        change="cut", act="-", gate="Cut", replaced_by="AstikorCarts Redux plows, seed drills and supply carts",
        notes="One cart system (#335)")),
    ("farm_and_charm", ["farm_and_charm:fertilizer"], dict(change="cut", act="-", gate="Cut",
        replaced_by="farmersdelight:organic_compost", notes="One soil improver: Farmer's Delight's compost and rich soil")),
    ("farm_and_charm", ["farm_and_charm:water_sprinkler"], dict(change="gate", act=3, gate="Act 3: brass and a water supply, Farming 15",
        station="", skill="farming", notes="Irrigation (#475) arrives by act; the sprinkler is its powered tier")),
    ("farm_and_charm", ["farm_and_charm:recipe_unlocker"], dict(change="hide", act=0, gate="Not offered",
        notes="Recipe book helper; EMI and the Ledger show recipes")),
    ("farm_and_charm", ["farm_and_charm:*_seeds", "farm_and_charm:wild_*", "farm_and_charm:barley", "farm_and_charm:oat",
                        "farm_and_charm:corn", "farm_and_charm:lettuce", "farm_and_charm:strawberry",                         "farm_and_charm:*_bag", "farm_and_charm:kernels", "farm_and_charm:yeast"],
     dict(change="keep", act=0, gate="Act 0 fields, Farming 1", **FIELD,
          notes="Crops: barley, oat, corn, lettuce, strawberry, emmer, nettle and ribwort are new to the pack")),
    ("farm_and_charm", ["farm_and_charm:*feed*", "farm_and_charm:*food*", "farm_and_charm:horse_fodder", "farm_and_charm:pet_bowl",
                        "farm_and_charm:chicken_*", "farm_and_charm:water_trough", "farm_and_charm:*stable*",
                        "farm_and_charm:cattlegrid", "farm_and_charm:scarecrow"],
     dict(change="keep", act=0, gate="Act 0 farm, Farming 1", **FIELD, notes="Husbandry (#21): feeding, coops, stables")),
    ("smoker", ["smoker:smoking_station"], dict(change="recipe", act=1, gate="Planks around a campfire with iron bars above and stone bricks below, Cooking 5",
        station="exile:workbench", skill="cooking", mechanism="datapack", notes="Build a hearth behind the station. The wood affects the batch. Smoking keeps perishable food four times as long.")),
    # ---- Brewery: beers and whiskeys now ferment in the keg (Ian: "Convert to keg recipes") ----
    ("brewery", ["brewery:*brewingstation*", "brewery:*brewing_station*", "brewery:*keg*"], dict(change="cut", act="-", gate="Cut",
        replaced_by="brewinandchewin:keg", notes="Ian: beers convert to keg recipes. The three stations were stat tiers (rule 2)")),
    ("brewery", ["brewery:breathalyzer*"], dict(change="cut", act="-", gate="Cut", replaced_by="none needed",
        notes="A gauge for the drunkenness of the cut brewing events")),
    ("brewery", ["brewery:beer_mug"], dict(change="keep", act=1, gate="Craft with seven planks, Cooking 5",
        station="exile:kitchen", skill="cooking", notes="Place on a table and add a small flower.")),
    *(("brewery", [drink], dict(change="recipe", act=act, gate=gate, station="brewinandchewin:keg",
        skill="cooking", mechanism="datapack", notes=note)) for drink, (act, gate, note) in KEG_DRINKS.items()),
    ("brewery", ["brewery:hops", "brewery:wild_hops", "brewery:dried_*"], dict(change="keep", act=0,
        gate="Act 0 fields, Farming 1; drying at the silo", **FIELD, notes="Keg ingredients")),
    # ---- HerbalBrews: steeping, a verb of its own ----
    ("herbalbrews", ["herbalbrews:tea_kettle", "herbalbrews:copper_tea_kettle"], dict(change="keep", act=1,
        gate="Act 1 kitchen: copper and iron, Cooking 5", **KITCHEN,
        notes="Verb: steeping (the keg ferments, the kettle steeps). The two kettles are the same job: copper kept for its look")),
    ("herbalbrews", ["herbalbrews:cauldron", "herbalbrews:flask*"], dict(change="cut", act="-", gate="Cut",
        replaced_by="exile:alchemy_bench", notes="Potion flasks belong to Alchemy (#63)")),
    ("herbalbrews", ["herbalbrews:wild_coffee_plant", "herbalbrews:potted_wild_coffee", "herbalbrews:coffee_plant"], dict(change="cut", act="-", gate="Cut", replaced_by="createcafe:coffee_seeds",
        notes="One coffee: Create Cafe's crop")),
    ("herbalbrews", ["herbalbrews:stove"], dict(change="hide", act=1, gate="Hidden: Farmer's Delight's stove heats the kettles",
        replaced_by="farmersdelight:stove", notes="One stove (#716): HerbalBrews' kettles read #farmersdelight:heat_sources "
        "(HerbalBrews itself puts its stove there), so any pack heat source heats them. In-game look: #632")),
    # ---- Wok & Bowl: its dishes fold into Kaleidoscope's wok and steamer (Ian, 2026-11-29) ----
    ("wok_and_bowl", ["wok_and_bowl:wok"], dict(change="cut", act="-", gate="Cut", replaced_by="kaleidoscope_cookery:pot",
        notes="Ian: Kaleidoscope's in-world wok is the one wok; Wok & Bowl's stir-fries are Kaleidoscope wok recipes now")),
    ("wok_and_bowl", ["wok_and_bowl:bamboo_steamer"], dict(change="cut", act="-", gate="Cut",
        replaced_by="kaleidoscope_cookery:steamer", notes="One steamer: its dumplings, buns and rice steam in Kaleidoscope's")),
    # ---- Meadow ----
    ("meadow", ["meadow:woodcutter"], dict(change="cut", act="-", gate="Cut",
        replaced_by="chipped:carpenters_table", notes="A wood stonecutter: Chipped's benches and the carpentry bench do it")),
    ("meadow", ["meadow:cookpot"], dict(change="cut", act="-", gate="Cut",
        replaced_by="farmersdelight:cooking_pot", notes="One pot; its recipes are Farmer's Delight cooking recipes")),
    ("meadow", ["meadow:cheese_form", "meadow:rennet"], dict(change="cut", act="-", gate="Cut",
        replaced_by="expandeddelight:cheese_cask", notes="Ian, 2026-11-29: Expanded Delight's casks are the one cheese (milk ages in a cask)")),
    ("meadow", ["meadow:pine_cheese_rack"], dict(change="keep", act=1, gate="Act 1: a shelf for cheese wheels, Construction",
        **BUILD, notes="Decor: displays the cask's wheels")),
    ("meadow", ["meadow:*cheese*"], dict(change="keep", act=1, gate="Act 1 kitchen: cask cheese, Cooking 5", **KITCHEN,
        notes="Dishes made with the cask's cheese (Meadow's cheeses merged into it)")),
    ("meadow", ["meadow:*bucket*"], dict(change="keep", act=0, gate="Act 0: planks, Construction 1", **BUILD,
        notes="Wooden buckets carry water and milk before iron (finite early: they break on lava)")),
    # ---- WilderNature ----
    ("wildernature", ["wildernature:blunderbuss", "wildernature:*_ammunition"], dict(change="cut", act="-", gate="Cut",
        replaced_by="the guns family (docs/guns-and-brewing.md)", notes="Rule 6")),
    ("wildernature", ["wildernature:bounty_board", "wildernature:*bounty*", "wildernature:guild_commission",
                      "wildernature:provision_request", "wildernature:tracking_order", "wildernature:pathfinders_call",
                      "wildernature:loot_bag", "wildernature:*_banner", "wildernature:burst_of_experience",
                      "wildernature:*_trophy"],
     dict(change="cut", act="-", gate="Cut", replaced_by="Exile Commons bounties; Just Mob Heads trophies (#299)",
          notes="Rule 8: its rewards are XP; one bounty and one trophy system")),
    ("wildernature", ["wildernature:field_guide", "wildernature:field_notes"], dict(change="hide", act=0,
        gate="Not offered", notes="Rule 4: the Ledger's bestiary is the guide")),
    # ---- Camping, Beachparty, Lili's Lucky Lures ----
    ("camping", ["camping:sleeping_bag_*"], dict(change="keep", act=0, gate="Act 0 loom: wool and leather, Tailoring 1",
        **LOOM, notes="Verb: sleeping out without setting the spawn")),
    ("camping", ["camping:tent_*"], dict(change="keep", act=0, gate="Act 0 loom: wool and sticks, Tailoring 1", **LOOM)),
    ("camping", ["camping:*backpack*", "camping:*bag", "camping:enderpack", "camping:*_bag"], dict(change="cut", act="-",
        gate="Cut", replaced_by="sophisticatedbackpacks:backpack", notes="One backpack (rule 1); the back slot is Curios'")),
    ("camping", ["camping:grill"], dict(change="cut", act="-", gate="Cut", replaced_by="barbequesdelight:grill",
        notes="One grill")),
    ("camping", ["camping:multitool", "camping:walking_stick"], dict(change="cut", act="-", gate="Cut",
        replaced_by="Tinkers tools", notes="Rule 6")),
    ("beachparty", ["beachparty:floaty_*", "beachparty:*rubber_ring*", "beachparty:pool_noodle"], dict(change="cut", act="-",
        gate="Cut", replaced_by="minecraft:oak_boat", notes="Pool toys that are boats or float aids: boats do the job")),
    ("beachparty", ["beachparty:mini_fridge"], dict(change="cut", act="-", gate="Cut", replaced_by="crafting packed and blue ice",
        notes="Freezing ice 1:1 cheapens vanilla's 9:1 (rule 5)")),
    ("beachparty", ["beachparty:palm_bar", "beachparty:*cocktail"], dict(change="keep", act=1,
        gate="Act 1 kitchen, Cooking 5", **KITCHEN, notes="Verb: mixing cocktails; drinks served as items")),
    ("lilis_lucky_lures", ["lilis_lucky_lures:salmon_rolls"], dict(change="cut", act="-", gate="Cut",
        replaced_by="farmersdelight:salmon_roll", notes="Roll sliced salmon with cooked rice.")),
    ("lilis_lucky_lures", ["lilis_lucky_lures:uncooked_cod_meal"], dict(change="cut", act="-", gate="Cut",
        replaced_by="oceansdelight:stuffed_cod", notes="Stuff a cod with vegetables and kelp.")),
    ("lilis_lucky_lures", ["lilis_lucky_lures:cooked_cod_meal"], dict(change="cut", act="-", gate="Cut",
        replaced_by="oceansdelight:cooked_stuffed_cod", notes="Serve the cooked stuffed cod.")),
    ("lilis_lucky_lures", ["lilis_lucky_lures:uncooked_puffer_plater"], dict(change="cut", act="-", gate="Cut",
        replaced_by="oceansdelight:fugu_slice", notes="Prepare pufferfish at the cutting board.")),
    ("lilis_lucky_lures", ["lilis_lucky_lures:puffer_plater"], dict(change="cut", act="-", gate="Cut",
        replaced_by="oceansdelight:fugu_roll", notes="Wrap fugu slices around cooked rice.")),
    ("lilis_lucky_lures", ["lilis_lucky_lures:uncooked_tropical_fish"], dict(change="cut", act="-", gate="Cut",
        replaced_by="minecraft:tropical_fish", notes="Cook the catch directly on a campfire.")),
    ("lilis_lucky_lures", ["lilis_lucky_lures:grilled_tropical_fish"], dict(change="cut", act="-", gate="Cut",
        replaced_by="crabbersdelight:cooked_tropical_fish", notes="Roast tropical fish at the fire.")),
    ("lilis_lucky_lures", ["lilis_lucky_lures:*fishing_rod*", "lilis_lucky_lures:spear", "lilis_lucky_lures:dynamite",
                           "lilis_lucky_lures:fish_trap", "lilis_lucky_lures:fishing_net*", "lilis_lucky_lures:fish_net"],
     dict(change="cut", act="-", gate="Cut", replaced_by="Tide (#322); Create Integrated Farming's fishing net",
          notes="One fishing engine; spear and dynamite are rule 6")),
]

NS_DEFAULTS = {
    "farm_and_charm": dict(change="keep", act="auto", gate="Kitchen, Cooking", **KITCHEN),
    "bakery": dict(change="keep", act="auto", gate="Kitchen (the stove bakes), Cooking", **KITCHEN),
    "candlelight": dict(change="keep", act="auto", gate="Kitchen, Cooking", **KITCHEN),
    "brewery": dict(change="keep", act="auto", gate="Carpentry, Construction", **BUILD),
    "herbalbrews": dict(change="keep", act="auto", gate="Kitchen, Cooking", **KITCHEN),
    "smoker": dict(change="keep", act=1, gate="Act 1 kitchen, Cooking 5", **KITCHEN,
                   notes="Verb: smoking with a chosen wood, which flavours the food's effect"),
    "wok_and_bowl": dict(change="keep", act="auto", gate="Kitchen, Cooking", **KITCHEN),
    "meadow": dict(change="keep", act="auto", gate="Building, Construction", **BUILD),
    "bloomingnature": dict(change="keep", act="auto", gate="Building, Construction", **BUILD),
    "alpinewhispers": dict(change="keep", act="auto", gate="Building, Construction", **BUILD),
    "wildernature": dict(change="keep", act=0, gate="Act 0 wilds", station="", skill="exploration"),
    "beachparty": dict(change="keep", act="auto", gate="Building, Construction", **BUILD),
    "camping": dict(change="keep", act="auto", gate="Camp, Cooking", **KITCHEN),
    "lilis_lucky_lures": dict(change="keep", act="auto", gate="Kitchen and decor", **KITCHEN),
    "furniture": dict(change="keep", act="auto", gate="Furniture, Construction", **BUILD),
    "hearth_and_timber": dict(change="keep", act="auto", gate="Building, Construction", **BUILD),
    "lilis_pottery": dict(change="keep", act="auto", gate="Pottery wheel and kiln, Construction", **STONE,
                          notes="Glazed decor pottery; Lili's kiln against Exile Core's kiln is a call in #583"),
    "vinery": None,  # the brewing family owns Vinery (#572)
    "kaleidoscope_cookery": None,  # the food family owns it; only the ruled ids above are ours
    "crabbersdelight": None,
}

# Mobs: (entity, call). Duplicates of an animal another mod owns stop spawning (one animal, one mod).
MOBS = {
    "wildernature:deer": ("worldgen", "naturalist:deer"), "wildernature:hedgehog": ("worldgen", "naturalist:hedgehog"),
    "wildernature:elephant": ("worldgen", "naturalist:elephant"), "wildernature:giraffe": ("worldgen", "naturalist:giraffe"),
    "wildernature:hippo": ("worldgen", "naturalist:hippo"), "wildernature:lion": ("worldgen", "naturalist:lion"),
    "wildernature:lioness": ("worldgen", "naturalist:lion"), "wildernature:turkey": ("worldgen", "hybrid_birds:turkey"),
    "wildernature:bison": ("worldgen", "alexsmobs:bison"), "wildernature:raccoon": ("worldgen", "alexsmobs:raccoon"),
    "brewery:beer_elemental": ("cut", "none: brewing events are off"),
    "bloomingnature:wandering_gardener": ("cut", "Exile Commons merchants (they replace wandering traders)", "core-hook",
                                          "No config for it: #exile_core:never_spawns (Exile Core NeverSpawns, #716)"),
}
# Systema names for the mobs that stay (tools/bestiary/species.csv).
TAXA = {
    "wildernature:beaver": "Castor fiber", "wildernature:boar": "Sus scrofa silvestris",
    "wildernature:cassowary": "Casuarius casuarius", "wildernature:dog": "Canis familiaris",
    "wildernature:minisheep": "Ovis aries nana", "wildernature:scorpion": "Buthus occitanus",
    "wildernature:squirrel": "Sciurus vulgaris", "wildernature:swift_fox": "Vulpes velox",
    "wildernature:termite": "Macrotermes bellicosus", "meadow:water_buffalo": "Bubalus bubalis",
    "meadow:wooly_cow": "Bos taurus lanatus", "meadow:umbra_cow": "Bos taurus umbrosus",
    "meadow:warped_cow": "Bos taurus distortus", "alpinewhispers:alpine_sheep": "Ovis aries alpina",
    "alpinewhispers:reindeer": "Rangifer tarandus", "camping:mosquito_swarm": "Culex pipiens examen",
}
NEW_GENERA = {"Casuarius": ("Animalia", "Aves", "Casuariiformes", "Casuariidae"),
              "Buthus": ("Animalia", "Arachnida", "Scorpiones", "Buthidae"),
              "Macrotermes": ("Animalia", "Insecta", "Blattodea", "Termitidae"),
              "Bubalus": ("Animalia", "Mammalia", "Artiodactyla", "Bovidae"),
              "Rangifer": ("Animalia", "Mammalia", "Artiodactyla", "Cervidae")}

# Worldgen switched off: biome modifiers replaced by neoforge:none.
WORLDGEN_OFF = {
    "farm_and_charm": ["add_wild_tomatoes", "add_wild_onions"],
    "wok_and_bowl": ["add_wild_rice", "add_wild_rice_river"],
    "crabbersdelight": ["add_tree_palm"],
}

# Serene Seasons: the seasons each kept crop grows in (temperate defaults by crop, rule 10). Blocks, then their seeds.
SEASONS = {
    "farm_and_charm:barley_crop": (("spring", "summer", "autumn"), "farm_and_charm:barley_seeds"),
    "farm_and_charm:oat_crop": (("spring", "summer", "autumn"), "farm_and_charm:oat_seeds"),
    "farm_and_charm:corn_crop": (("summer",), "farm_and_charm:kernels"),
    "farm_and_charm:lettuce_crop": (("spring", "autumn"), "farm_and_charm:lettuce_seeds"),
    "farm_and_charm:strawberry_crop": (("spring", "summer"), "farm_and_charm:strawberry_seeds"),
    "brewery:hops_crop": (("spring", "summer"), None),
    "brewery:hops_crop_body": (("spring", "summer"), None),
    "wok_and_bowl:sticky_rice_crop": (("summer",), None),
    "herbalbrews:tea_plant": (("spring", "summer"), None),
    "herbalbrews:rooibos_plant": (("spring", "summer"), None),
    "herbalbrews:yerba_mate_plant": (("spring", "summer"), None),
    "wildernature:hazelnut_bush": (("summer", "autumn"), None),
}
