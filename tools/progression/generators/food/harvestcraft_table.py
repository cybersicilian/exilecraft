"""The calls that fit Pam's HarvestCraft 2 into the pack (#2494; DESIGN-CALLS "HarvestCraft 2, deduplicated").

Data only: fit_harvestcraft.py reads these tables and writes the pack's files. Names are HC2's own stems (the part of
the id before "item", "seeditem" or "crop"): `pamhc2crops:<stem>item`, `<stem>seeditem`, `pam<stem>crop`;
`pamhc2trees:<stem>item`, `<stem>_sapling`, `pam<stem>` (the fruit hanging from the tree).
"""
CROPS, TREES, CORE, EXT = "pamhc2crops", "pamhc2trees", "pamhc2foodcore", "pamhc2foodextended"
MODS = (CROPS, TREES, CORE, EXT)

# ---- crops -----------------------------------------------------------------------------------------------------
# Rule 1: one crop per plant. HC2 stem -> (kept crop item, its planting item). The kept crop goes into HC2's own tags
# (c:crops/<stem>, c:seeds/<stem>), so HC2's recipes take it unchanged; the HC2 item, seed and crop block are hidden.
CROP_MERGE = {  # CROP_FRUIT_TAG below names the fruit tags its recipes read as well
    "agave": ("culturaldelights:agave", "culturaldelights:agave"),
    "asparagus": ("expandeddelight:asparagus", "expandeddelight:asparagus_seeds"),
    "barley": ("farm_and_charm:barley", "farm_and_charm:barley_seeds"),
    "bean": ("culturaldelights:beans", "culturaldelights:beans"),
    "bellpepper": ("rusticdelight:bell_pepper_red", "rusticdelight:bell_pepper_seeds"),
    "blueberry": ("fruitsdelight:blueberry", "fruitsdelight:blueberry_bush"),
    "cabbage": ("farmersdelight:cabbage", "farmersdelight:cabbage_seeds"),
    "cactusfruit": ("garnished:prickly_pear", "bloomingnature:prickly_pear_cactus"),
    "cantaloupe": ("fruitsdelight:hamimelon_slice", "fruitsdelight:hamimelon_seeds"),   # one muskmelon
    "cassava": ("createcafe:cassava_root", "createcafe:cassava_seeds"),
    "chilipepper": ("expandeddelight:chili_pepper", "expandeddelight:chili_pepper_seeds"),
    "coffeebean": ("createcafe:coffee_beans", "createcafe:coffee_beans"),   # Create Cafe plants the bean; no coffee_seeds item
    "corn": ("farm_and_charm:corn", "farm_and_charm:corn"),
    "cranberry": ("expandeddelight:cranberries", "expandeddelight:cranberries"),
    "cucumber": ("culturaldelights:cucumber", "culturaldelights:cucumber_seeds"),
    "eggplant": ("culturaldelights:eggplant", "culturaldelights:eggplant_seeds"),
    "flax": ("supplementaries:flax", "supplementaries:flax_seeds"),
    "garlic": ("ubesdelight:garlic", "ubesdelight:garlic"),
    "ginger": ("ubesdelight:ginger", "ubesdelight:ginger"),
    "grape": ("vinery:red_grape", "vinery:red_grape_seeds"),
    "greengrape": ("vinery:white_grape", "vinery:white_grape_seeds"),
    "kiwi": ("fruitsdelight:kiwi", None),                       # a vine on the maple stock (Fruits Delight's tree)
    "lettuce": ("farm_and_charm:lettuce", "farm_and_charm:lettuce_seeds"),
    "oats": ("farm_and_charm:oat", "farm_and_charm:oat_seeds"),
    "onion": ("farmersdelight:onion", "farmersdelight:onion"),
    "peanut": ("expandeddelight:peanut", "expandeddelight:peanut"),
    "pineapple": ("fruitsdelight:pineapple", "fruitsdelight:pineapple_sapling"),
    "rice": ("farmersdelight:rice", "farmersdelight:rice"),
    "strawberry": ("farm_and_charm:strawberry", "farm_and_charm:strawberry_seeds"),
    "sweetpotato": ("expandeddelight:sweet_potato", "expandeddelight:sweet_potato"),
    "tealeaf": ("herbalbrews:green_tea_leaf", "herbalbrews:tea_blossom"),
    "tomato": ("farmersdelight:tomato", "farmersdelight:tomato_seeds"),
    # fibres: one fibre crop (rule 1). Cotton was cut with Rustic Delight's (DESIGN-CALLS: it only made string,
    # paper and canvas); jute, kenaf and sisal are the same job.
    "cotton": ("supplementaries:flax", "supplementaries:flax_seeds"),
    "jute": ("supplementaries:flax", "supplementaries:flax_seeds"),
    "kenaf": ("supplementaries:flax", "supplementaries:flax_seeds"),
    "sisal": ("supplementaries:flax", "supplementaries:flax_seeds"),
    # crops new in the 1.21.1 jars (#2637, agent defaults: DESIGN-CALLS "HarvestCraft 2's new crops"), one per plant or job
    "barrelcactus": ("garnished:prickly_pear", "bloomingnature:barrel_cactus"),   # one desert cactus fruit
    "bokchoy": ("garnished:bok_choy", "garnished:bok_choy_seeds"),
    "canola": ("minecraft:sunflower", "spawn:sunflower_seeds"),       # one oilseed: the sunflower is the plant oil
    "cattail": ("bloomingnature:cattail", "bloomingnature:cattail"),
    "guarana": ("createcafe:coffee_beans", "createcafe:coffee_beans"),   # one caffeine crop
    "lotus": ("hexalia:lotus_flower", "hexalia:lotus_flower"),
    "nettles": ("farm_and_charm:wild_nettle", "farm_and_charm:wild_nettle"),
    "nopales": ("garnished:prickly_pear", "bloomingnature:prickly_pear_cactus"),  # the pads of cactusfruit's plant
    "papyrus": ("minecraft:sugar_cane", "minecraft:sugar_cane"),      # one paper reed
    "truffle": ("exile_wilderness:truffle", None),                    # hunted by nose (#1776), never planted
}
# Merged crops whose HC2 recipes read a fruit tag too (the 1.21.1 jars, #2522): stem -> c:fruits/<tag>, given the kept crop
CROP_FRUIT_TAG = {"blueberry": "blueberries", "cantaloupe": "cantaloupe", "cranberry": "cranberry", "grape": "grapes",
                  "greengrape": "greengrape", "kiwi": "kiwi", "pineapple": "pineapple", "strawberry": "strawberries"}
# HC2's own crops that the pack lacks: stem -> (act, kind for the food table). Act 0 or 1 by where its garden grows
# (the wild garden's kinds below), 3 for the exotics only rich gardens (Frontier and out) hold.
CROP_KEEP = {
    "amaranth": (3, "grain"), "arrowroot": (3, "root"), "artichoke": (0, "root"), "broccoli": (1, "root"),
    "brusselsprout": (1, "root"), "candleberry": (1, "fruit"), "cauliflower": (1, "root"), "celery": (1, "root"),
    "chickpea": (1, "grain"), "elderberry": (0, "fruit"), "huckleberry": (1, "fruit"), "jicama": (3, "root"),
    "juniperberry": (1, "fruit"), "kale": (1, "root"), "kohlrabi": (1, "root"), "leek": (0, "root"),
    "lentil": (1, "grain"), "millet": (1, "grain"), "mulberry": (1, "fruit"), "mustardseeds": (0, "grain"),
    "okra": (1, "root"), "parsnip": (0, "root"), "peas": (1, "grain"), "quinoa": (3, "grain"), "radish": (0, "root"),
    "rhubarb": (0, "root"), "rutabaga": (1, "root"), "rye": (1, "grain"), "scallion": (0, "root"),
    "sesameseeds": (3, "grain"), "soybean": (3, "grain"), "spiceleaf": (0, "root"), "spinach": (1, "root"),
    "taro": (3, "root"), "tomatillo": (1, "fruit"), "turnip": (0, "root"), "waterchestnut": (3, "root"),
    "whitemushroom": (0, "root"), "wintersquash": (0, "root"), "zucchini": (0, "root"),
    "blackberry": (0, "fruit"), "raspberry": (0, "fruit"),
    # new in the 1.21.1 jars (#2637): each in the garden its 1.21.1 garden loot puts it in
    "alfalfa": (0, "root"), "sunchoke": (0, "root"), "chia": (1, "grain"), "wolfberry": (1, "fruit"),
    "yucca": (1, "root"), "cloudberry": (1, "fruit"), "aloe": (3, "root"), "calabash": (3, "fruit"),
    "sorghum": (3, "grain"),
}
# Twilight Forest's bushes give HC2's berry (rule 1, as its blueberry gives Fruits Delight's, #1403).
TWILIGHT_BERRIES = {"blackberry": "twilightforest:blackberry", "raspberry": "twilightforest:raspberry"}
# Cooked crops HC2 adds: kept, except where the pack already cooks the same thing.
CROP_DISH_MERGE = {"bakedsweetpotatoitem": "expandeddelight:baked_sweet_potato", "hotcoffeeitem": "createcafe:iced_coffee",
                   "hotnettleteaitem": "farm_and_charm:nettle_tea",
                   "roastedmushroomitem": None}   # None: keep

# ---- the wild garden -------------------------------------------------------------------------------------------
# Our block (exile_wilderness:wild_garden) in place of HC2's six gardens: kind -> (biome tags, the season its crops
# are tagged for in Serene Seasons, HC2's garden of the same climate). Each garden's crops come from HC2's own garden
# loot (1.18.2), with every merged crop given as the kept one.
GARDENS = {
    "windy": (["#c:is_plains", "#minecraft:is_savanna"], ("spring", "summer"), "windygarden"),
    "shaded": (["#minecraft:is_forest", "#minecraft:is_taiga"], ("spring", "autumn"), "shadedgarden"),
    "soggy": (["#c:is_swamp", "#minecraft:is_river"], ("summer", "autumn"), "soggygarden"),
    "frost": (["#c:is_snowy", "#minecraft:is_mountain"], ("autumn", "winter"), "frostgarden"),
    "arid": (["#c:is_desert", "#minecraft:is_badlands"], ("summer",), "aridgarden"),
    "tropical": (["#minecraft:is_jungle", "#minecraft:is_beach"], ("summer",), "tropicalgarden"),
}
GARDEN_CROPS = {
    "arid": "agave barrelcactus cactusfruit cassava chia chickpea lentil nopales papyrus wolfberry yucca",
    "frost": "broccoli cabbage cauliflower celery cloudberry huckleberry juniperberry kohlrabi oats peas quinoa raspberry rutabaga rye spinach",
    "shaded": "bean blackberry garlic leek nettles radish rhubarb scallion spiceleaf sweetpotato tealeaf tomato turnip whitemushroom zucchini",
    "soggy": "asparagus blueberry brusselsprout candleberry cattail cranberry greengrape jicama kale lotus millet mulberry okra rice tomatillo waterchestnut",
    "tropical": "aloe arrowroot bokchoy calabash cantaloupe coffeebean eggplant ginger grape guarana kiwi pineapple sesameseeds sorghum soybean taro"
                " passionfruit peppercorn vanillabean",   # the trellis vines' cuttings, rich gardens only (Act 3, #2521)
    "windy": "alfalfa amaranth artichoke barley bellpepper canola chilipepper corn cucumber elderberry lettuce mustardseeds onion parsnip peanut strawberry sunchoke wintersquash",
}
# Truffle stays out of every garden: it is found by pigs and boars (#1776), not foraged.
GARDEN_RING_RICH = "frontier"   # rich gardens (later crops) from the Frontier out (exile_wilderness:ring)

# ---- trees -----------------------------------------------------------------------------------------------------
# The one tree whose fruit is not `<stem>item`: the 1.21.1 jar registers `pamhc2trees:maplesyrupitem` (its lang file
# still names a `mapleitem` nothing registers; checked against pamhc2trees 1.0.9's ItemRegistration, #2522).
TREE_FRUIT = {"maple": "maplesyrupitem"}


def tree_fruit(stem):
    """The path of an HC2 tree's fruit item."""
    return TREE_FRUIT.get(stem, f"{stem}item")


# Rule 1, settled per fruit (Ian, 2026-12-07, reopening "fruit trees and grafting"): stem -> the one item kept.
TREE_MERGE = {
    "apple": "minecraft:apple", "avocado": "culturaldelights:avocado", "banana": "alexsmobs:banana",
    "cherry": "vinery:cherry", "lemon": "fruitsdelight:lemon", "orange": "fruitsdelight:orange",
    "peach": "fruitsdelight:peach", "pear": "fruitsdelight:pear", "durian": "fruitsdelight:durian_flesh",
    "fig": "fruitsdelight:fig", "mango": "fruitsdelight:mango", "persimmon": "fruitsdelight:persimmon",
    "lychee": "fruitsdelight:lychee", "coconut": "fishofthieves:coconut", "date": "spawn:dates",
    "pomegranate": "fishofthieves:pomegranate", "pinenut": "alexscaves:pine_nuts",
    "cinnamon": "expandeddelight:cinnamon", "maple": "autumnity:syrup_bottle",
    "almond": "garnished:ungarnished_almond", "cashew": "garnished:ungarnished_cashew",
    "chestnut": "garnished:ungarnished_chestnut", "hazelnut": "garnished:ungarnished_hazelnut",
    "pecan": "garnished:ungarnished_pecan", "pistachio": "garnished:ungarnished_pistachio",
    "walnut": "garnished:ungarnished_walnut",
    "acorn": "crittersandcompanions:acorn",   # new in 1.21.1 (#2637): the oak's acorn, weevil feed and flour
}
ROASTED_NUT = {f"roasted{n}item": f"garnished:{n}" for n in
               ("almond", "cashew", "chestnut", "hazelnut", "pecan", "pistachio", "walnut")}
# HC2 trees the pack has no fruit for: stem -> (rootstock: the Dynamic Trees species whose family (wood) it grows on
# and whose seed it is grafted on, season it sets fruit in, act, preferred climate). Each is a Dynamic Trees species
# (Ian, 30 Nov 2026: all dynamic, orchards too) with its own leaves (exile_wilderness:<stem>_leaves), grafted at the
# workbench like Fruits Delight's trees and dropping its stock's seed (#2521; harvestcraft_orchard.py). The stock is
# the nearest kin the pack grows, in the same order at least (citrus on lemon, stone fruit on peach, Moraceae on fig,
# Sapindaceae on lychee, Euphorbiaceae on rubber, Fabaceae on acacia, Magnoliales on the pawpaw); where the pack grows
# none, a wood of its own (NEW_WOODS, as #1458's fruit woods). A plant with no timber (gooseberry, a shrub; papaya, a
# soft-stemmed giant herb) stays on the wood of its climate, as Fruits Delight's kiwi on maple. HABIT names the ones
# that are no tree: the vines are trellis crops, the dragon fruit a Dynamic Trees Plus cactus; their stock is unused.
TREE_KEEP = {
    "apricot": ("wild_peach", "spring", 1, "temperate"), "plum": ("wild_peach", "spring", 0, "temperate"),
    "grapefruit": ("lemon", "winter", 3, "arid"), "lime": ("lemon", "summer", 3, "tropical"),
    "rambutan": ("wild_lychee", "summer", 3, "tropical"), "gooseberry": ("wild_hawthorn", "summer", 0, "temperate"),
    "candlenut": ("rubber", "autumn", 3, "tropical"), "nutmeg": ("wild_pawpaw", "summer", 3, "tropical"),
    "olive": ("wild_olive", "autumn", 1, "arid"), "pawpaw": ("wild_pawpaw", "autumn", 1, "temperate"),
    "soursop": ("wild_pawpaw", "summer", 3, "tropical"), "guava": ("wild_guava", "summer", 3, "tropical"),
    "papaya": ("wild_mango", "summer", 3, "tropical"), "starfruit": ("wild_starfruit", "summer", 3, "tropical"),
    "tamarind": ("acacia", "winter", 3, "arid"), "jackfruit": ("wild_fig", "summer", 3, "tropical"),
    "breadfruit": ("wild_fig", "summer", 3, "tropical"), "dragonfruit": (None, "summer", 3, "arid"),
    "passionfruit": (None, "summer", 3, "tropical"), "peppercorn": (None, "summer", 3, "tropical"),
    "vanillabean": (None, "summer", 3, "tropical"),
}
# The kept HC2 plants that are no tree (#2521): a vine is a trellis crop (exile_wilderness:<id>_vine, planted from a
# <id>_cutting foraged in the tropical wild garden), the dragon fruit a cactus of Dynamic Trees Plus's cactus family.
HABIT = {"passionfruit": "vine", "peppercorn": "vine", "vanillabean": "vine", "dragonfruit": "cactus"}
VINE_ID = {"passionfruit": "passion_fruit", "peppercorn": "pepper", "vanillabean": "vanilla"}   # stem -> block id stem
GRAFTED = tuple(s for s in TREE_KEEP if s not in HABIT)
# Rootstock species -> its Dynamic Trees family (ours in dt_woods/*.json, or another pack's). Its seed is
# exile_core:<species>_seed (ours) or <ns>:<path>_seed (another pack's species).
STOCK = {
    "wild_peach": "peach", "lemon": "lemon", "wild_lychee": "lychee", "wild_hawthorn": "hawthorn", "rubber": "rubber",
    "wild_fig": "fig", "wild_mango": "mango", "acacia": "dynamictrees:acacia",
    "wild_olive": "olive", "wild_pawpaw": "pawpaw", "wild_guava": "guava", "wild_starfruit": "starfruit",
}
STOCK_SPECIES = {"acacia": "dynamictrees:acacia"}   # stocks that are another pack's species
# Exile Wilderness woods of their own (#2521, as #1458's): wood -> (English name, the wood whose art stands in until
# its own is drawn). Each family grows its wild stock under the fruit's own leaves (dt_woods/fruit_woods.json).
NEW_WOODS = {"olive": ("Olive", "fig"), "pawpaw": ("Pawpaw", "durian"), "guava": ("Guava", "mango"),
             "starfruit": ("Star Fruit", "lychee")}
# Where the wild trees grow, by preferred climate (the Fruits Delight trees' bands).
CLIMATE_BIOMES = {"temperate": "#minecraft:is_forest", "tropical": "#minecraft:is_jungle", "arid": "#c:is_savanna"}
TREE_CUT = {"spiderweb": ("minecraft:string", "a tree that drops cobweb: string is the spiders' and flax's (rule 1)"),
            "paperbark": ("minecraft:paper", "a tree that drops paper: paper is milled from cane and pulp (rule 1)")}

# ---- kitchen ---------------------------------------------------------------------------------------------------
# HC2's utensils stay: grid tools its recipes keep (a crafting remainder), used at the prep table like the mortar.
UTENSILS = ("bakewareitem", "cuttingboarditem", "juiceritem", "grinderitem", "mixingbowlitem", "potitem",
            "rolleritem", "saucepanitem", "skilletitem")
# Recipes that are another road the pack already has (rule 1): off. Ids as AllTheMods 10 (1.21.1) names them.
RECIPES_OFF = {   # recipe -> (name, replaced_by, why)
    f"{CROPS}:bread_grain": ("Bread from grain", "bread baked from dough", "the pack's bread is baked from its dough"),
    f"{CROPS}:string_fiber": ("String from fibre crops", "string spun from flax", "flax is the fibre crop"),
    f"{CORE}:flour_x1_flour_plants": ("Flour from any plant", "flour ground under the pestle or milled",
                                      "flour is ground or milled (#169)"),
}
# HC2 dish or pantry item -> candidates for the one kept item, the first that exists and is not hidden wins. The
# HC2 item is cut (its recipes go by output) and every recipe that took it takes the kept one (ingredient swaps).
DISH = {
    # Identical prep-table inputs (#3724). Old stock remains edible and works as an ingredient.
    "chocovoxelsitem": ["pamhc2foodcore:cookiesandmilkitem"],
    "pralinesitem": ["pamhc2foodextended:candiedpecansitem"],
    "figbaritem": ["pamhc2foodextended:figpieitem"],
    "flouritem": ["create:wheat_flour"], "doughitem": ["create:dough"], "saltitem": ["chemlib:sodium_chloride_dust"],
    "butteritem": ["farm_and_charm:butter", "culturaldelights:butter"],
    "cheeseitem": ["expandeddelight:cheese_slice", "meadow:cheese_slice", "trailandtales_delight:cheese_slice"],
    "cookingoilitem": ["rusticdelight:cooking_oil", "culturaldelights:cooking_oil"], "vinegaritem": ["culturaldelights:vinegar"],
    "batteritem": ["rusticdelight:batter"], "toastitem": ["bakery:toast"], "grilledcheeseitem": ["expandeddelight:grilled_cheese"],
    "pumpkinbreaditem": ["autumnity:pumpkin_bread"], "noodlesoupitem": ["farmersdelight:noodle_soup"],
    "applepieitem": ["farmersdelight:apple_pie", "bakery:apple_pie"], "chocolatecakeitem": ["bakery:chocolate_cake"],
    "chocolatemuffinitem": ["culturaldelights:chocolate_muffin"],
    "icecreamitem": ["culturaldelights:ice_cream"], "chocolatebaritem": ["create:bar_of_chocolate"],
    "cocoapowderitem": ["create_confectionery:cocoa_powder"],
    "hotchocolateitem": ["create_confectionery:hot_chocolate_bottle", "alexscaves:hot_chocolate_bottle"],
    "friedeggitem": ["farmersdelight:fried_egg"], "scrambledeggitem": ["incubation:scrambled_eggs"],
    "friedchickenitem": ["rusticdelight:fried_chicken", "brewery:fried_chicken"], "potroastitem": ["candlelight:potroast"],
    "hotdogitem": ["culturaldelights:hot_dog"], "baconandeggsitem": ["farmersdelight:bacon_and_eggs"],
    "fishsticksitem": ["crabbersdelight:fish_stick"], "fishandchipsitem": ["culturaldelights:fish_and_chips"],
    "mashedpotatoesitem": ["brewery:mashed_potatoes"], "potatosoupitem": ["farm_and_charm:potato_soup"],
    "pumpkinsoupitem": ["farmersdelight:pumpkin_soup"], "caramelitem": ["create_confectionery:caramel", "alexscaves:caramel"],
    "caramelappleitem": ["alexscaves:caramel_apple"], "jellybeansitem": ["alexscaves:jelly_bean"],
    "fruitsaladitem": ["farmersdelight:fruit_salad"], "basichamburgeritem": ["farmersdelight:hamburger"],
    "basicchickensandwichitem": ["farmersdelight:chicken_sandwich"], "stewitem": ["farmersdelight:beef_stew"],
    "groundbeefitem": ["farmersdelight:minced_beef"], "pastaitem": ["farmersdelight:raw_pasta"],
    "softpretzelitem": ["brewery:pretzel"], "marshmellowsitem": ["create_confectionery:marshmallow", "culturaldelights:marshmallow"],
    "cheesecakeitem": ["meadow:cheesecake"], "spagettiandmeatballsitem": ["farmersdelight:pasta_with_meatballs"],
    "chickenjerkyitem": ["twilightforest:chicken_jerky"], "beefjerkyitem": ["twilightforest:beef_jerky"],
    "porkjerkyitem": ["twilightforest:pork_jerky"], "muttonjerkyitem": ["twilightforest:mutton_jerky"],
    "rabbitjerkyitem": ["twilightforest:rabbit_jerky"],
    "peanutbutteritem": ["expandeddelight:peanut_butter"], "fishtacoitem": ["culturaldelights:fish_taco"],
    "pizzasliceitem": ["brewinandchewin:pizza_slice"], "refriedbeansitem": ["culturaldelights:refried_beans"],
    "sausageitem": ["brewery:sausage"], "tortillaitem": ["culturaldelights:tortilla"], "popcornitem": ["culturaldelights:popcorn"],
    "tortillachipsitem": ["culturaldelights:tortilla_chips"],
}
# HC2's fruit forms (Food Extended's juice, jelly, pie ... of every fruit): HC2 form -> keeper patterns on the kept
# fruit's base name. A form some mod already makes for that fruit is merged into it; the rest stay.
FORMS = {
    "juice": ["fruitsdelight:{b}_juice", "expandeddelight:{b}_juice", "vinery:{b}_juice", "farmersdelight:{b}_juice"],
    "jelly": ["fruitsdelight:{b}_jam", "expandeddelight:{b}_jelly", "twilightdelight:{b}_jelly"],
    "pie": ["fruitsdelight:{b}_pie", "farmersdelight:{b}_pie", "bakery:{b}_pie"],
    "jellysandwich": ["expandeddelight:{b}_jelly_sandwich"],
}
# HC2's fruit stem -> the base name the kept fruit's mods use in their ids
FRUIT_BASE = {"cantaloupe": "hamimelon", "grape": "red_grape", "greengrape": "white_grape", "sweetberry": "sweet_berry",
              "cactusfruit": "prickly_pear"}
# Items that are not food (no food row): utensils, water, seasonings and raw intermediates.
NOT_FOOD = set(UTENSILS) | {"freshwateritem", "freshmilkitem", "blackpepperitem", "saltandpepperitem", "cornmealitem",
                            "mushroomoilitem", "sesameoilitem", "soysauceitem", "stockitem"}
