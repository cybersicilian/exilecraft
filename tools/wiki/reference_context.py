"""Object identities the player guides and ledger know more precisely than a name search.

All values are exact registry IDs. An absent ID leaves the source text and
its original destination intact. No fuzzy matching against another mod.
"""
from __future__ import annotations

import re


# Single words used as labels, actions, qualities or perk names in the same wiki.
DESCRIPTORS = set("""active ancient basic black blue bright brown burning charred chopped clean closed cold
    common cool coppery cracked creative cut dark deep dry empty enchanted extra fast fired first fresh full
    giant gilt glazed glowing golden great green grey hard heavy high hot large last light linked little long
    loose low medium natural new normal old orange open other polished present pure purple quick raw red
    regular reinforced rich rough round sealed sharp short simple small smooth soft solid spent square
    standard steep strong stripped tall tiny true warm weak wet white wide wild wooden yellow""".split())
GENERIC = set("""atlas back bar beam block board bottle branch brick camp cap card cell cloud column container
    core counter crate crop cross cut dust eye field file gem ingot jar layer mark mould note pack panel piece
    pile pipe post record seal shell sign slab slice socket source spring stairs throne tile tip trap well
    advancement air armor arrow attack bag base basic bed blue body bone book boots bowl box break
    button cast charge chest class coating cold cooking craft crafting damage death defense door draw drop dye
    effect empty end energy equipment experience eye farm fire flow focus food form fuel gate gear glass green
    growth hand head heat helmet hit home hook iron item jump key kit lead light lock luck magic mana map master
    metal mine mod name open ore output pack page paper part path pattern place plate point power range raw red
    recipe repair research result ring room root salt sand saw scale seed set shield skill skin slot speed staff
    stand star station step stone strength string table tag target tier time tool top trade tree use village
    wall water wave white wood work world""".split())
# These short labels name several objects or actions in the pack. Even a
# number in front ("one cell", "3 plates") does not identify the mod.
CONTEXT_ONLY = frozenset("""hammer forge ingot plate shell cloud bin cell essence cask lure throne
    movement display slam track coil drain fuse sunrise gravity awakening fertility flowering""".split())
# Capitalized verbs often introduce an exact object. Other capitalized words
# can be part of a longer name, such as "Polished Gold Block".
LEAD = set("""a an the and or your in at by on for from into to through under beside above below over of with
    without before after near return get produce gain unlock select interact activate output run read a each one two three four five six eight first then next finally any all more new another every
    add apply attach bring brew break build buy carry charge collect combine connect consume cook craft create
    cut deliver drink drop earn eat equip exchange feed fill find form gather get give grow harvest have hold
    insert install keep kill light make mine mix obtain offer open pick place plant pour power prepare press
    produce put reach remove replace research reward rewards run set show smelt spend start take trade turn
    unlock use using visit wear yield needs need requires feed fed bind dig grind separate winnow leach
    inspect rub bake ripen heat try shape choose hang lay recover infuse weave fit shear nine salvage pass
    ferment melt roast wash work polish mill eats strike sow distil seat reclaim load wire throw toss
    brush roll insulate its dry blast burn coat crouch-use dyeing flees less link no pan salt thin wind storm-struck""".split())
# "Brush suspicious sand" and "bait a trap" use the name of a tool
# or ingredient as an action. Leave the action alone and inspect its object.
ACTIONS = {
    "brush": re.compile(r" (?:other|one|same|ineligible|just|the|it|a|an|suspicious|off|for|your)\b| of grass", re.I),
    "chisel": re.compile(r" (?:a|the|one|four|six)\b(?! times?\b)", re.I),
    "lead": re.compile(r" (?:a|the|your|three|five)\b", re.I),
    "saw": re.compile(r" (?:a|the|aluminium)\b", re.I),
    "string": re.compile(r" it\b", re.I),
    "photograph": re.compile(r" (?:a|the|your)\b", re.I),
    "pickle": re.compile(r" produce\b", re.I),
    "mulch": re.compile(r" farmland\b", re.I),
    "paint": re.compile(r" (?:the|one)\b", re.I),
    "stick": re.compile(r" (?:a|it|the)\b", re.I),
    "scoop": re.compile(r" (?:a|the|loose|lava)\b", re.I),
    "saddle": re.compile(r" (?:it|a|an|the)\b", re.I),
    "dress": re.compile(r" (?:a|an|the|it|any|your|hide)\b", re.I),
    "hide": re.compile(r" (?:or reveal|the)\b", re.I),
    "sling": re.compile(r" (?:a|the) ", re.I),
    "sandwich": re.compile(r" (?:an?|the|\d+) ", re.I),
    "brake": re.compile(r" a loaded\b", re.I),
    "pump": re.compile(r" (?:water|crude|until|on a|bellows|[\d,]+ mB)\b", re.I),
    "bait": re.compile(r" (?:a|an|the|your|it|each|with|jar|checks?)\b", re.I),
}


# Explicit advancement links in the guides. The displayed icon in the game
# is often a prerequisite, not the item named in the linked phrase.
GUIDED = {
    "sunwort": "exile_core:sunwort",
    "rolling mill": "createaddition:rolling_mill", "belt connector": "create:belt_connector",
    "arm": "create:mechanical_arm", "mechanism": "create:precision_mechanism",
    "mechanical crafters": "create:mechanical_crafter", "cracked tuning fork": "exile_frontier:cracked_tuning_fork",
    "natural discord hearts": "exile_frontier:discord_heart", "kindled crucible": "exile_frontier:kindled_crucible",
    "sealed gate": "exile_wilderness:sealed_gate", "starlit lens": "exile_frontier:starlit_lens",
    "cooking pot": "farmersdelight:cooking_pot", "packet": "exile_genomics:seed_packet",
    "sprinkler": "create_things_and_misc:sprinkler", "bait": "tide:bait", "fish pot": "exile_core:fish_pot",
    "apiary": "complicated_bees:apiary", "microscope": "complicated_bees:microscope",
    "keeper's seal": "exile_frontier:keeper_seal", "keeper's crucible": "exile_frontier:keepers_crucible",
    "sigil of socketing": "apotheosis:sigil_of_socketing", "sigil of withdrawal": "apotheosis:sigil_of_withdrawal",
    "scroll forge": "irons_spellbooks:scroll_forge", "ironbound tome": "irons_spellbooks:iron_spell_book",
    "mana spreader": "botania:mana_spreader", "mana pearl": "botania:mana_pearl",
    "novice spell book": "ars_nouveau:novice_spell_book", "scribe's table": "ars_nouveau:scribes_table",
    "write it on parchment": "ars_nouveau:spell_parchment", "andesite casing": "create:andesite_casing",
    "ash flatbread": "exile_core:ash_flatbread", "geode nodules": "exile_core:geode_nodule",
    "woven panel": "exile_core:woven_panel", "wooden frame": "exile_core:wooden_frame",
    "wattle door": "exile_core:wattle_door", "gravestone": "gravestone:gravestone",
    "request board": "exile_legends:notice_board", "salepoint": "numismatics:salepoint",
}

# Only apply these interpretations to the named guide. "Crown" in the
# pylon recipe refers back to Guardian Crown, not the Simple Hats cosmetic.
# Knapping consumes loose stones. The block IDs in the same definitions
# are for the preview of the outline, not the material in the player's hand.
KNAPPING = {"flint": "minecraft:flint", "fibre": "exile_tinkers:plant_fibre",
            "fibres": "exile_tinkers:plant_fibre", "plant fibres": "exile_tinkers:plant_fibre",
            **{name: "exile_tinkers:loose_" + name for name in ("andesite", "granite", "basalt")}}
DRIVE = {"shaft": "create:shaft", "shafts": "create:shaft", "cogwheel": "create:cogwheel",
         "cogwheels": "create:cogwheel", "small cogwheel": "create:cogwheel",
         "large cogwheel": "create:large_cogwheel"}
FIRE = {"campfire": "minecraft:campfire", "crucible": "exile_core:crucible"}

# When any variant works, show the family. A barrel for storage is
# different from a gun barrel, as are wire items and their placed block.
ROCKS = {"loose rock": "loose", "rock": "loose"}
GUIDE_GROUPS = {
    "guide-getting-started": {**ROCKS, "barrels": "barrel"},
    "guide-knapping": ROCKS, "guide-wand-decks": ROCKS,
    **dict.fromkeys(("skill-collector", "skill-construction", "skill-insomnia", "skill-rummaging",
                     "skill-summoning"), {"chest": "chest", "barrel": "barrel"}),
    **dict.fromkeys(("skill-alchemy", "skill-logistics", "skill-running-away"),
                    {"barrel": "barrel"}),
    **dict.fromkeys(("skill-grave-robbing", "skill-hoarding", "skill-industrialist", "skill-property",
                     "skill-tailoring", "skill-tidying", "skill-trade"), {"chest": "chest"}),
    "skill-vandalism": {"barrel": "barrel", "lantern": "lantern"},
    "skill-smuggling": {"barrel": "barrel", "lantern": "lantern"},
    "skill-watchkeeping": {"lantern": "lantern"},
    "skill-engineering": {"energy wire": "energy-wire-core"},
    **dict.fromkeys(("guide-automation", "guide-foundry", "guide-alchemy"),
                    {"chest": "chest", "chests": "chest"}),
}

# Specify the stacks a skill uses, including names shared with alchemical
# ingredients, decorative variants and non-item verbs. Other pages keep the
# normal ambiguity rules. A replaced stack links to its exact ledger entry.
def vanilla(stacks: str) -> dict[str, str]:
    return {name.replace("_", " "): "minecraft:" + name for name in stacks.split()}


# These recipes use a predicate. The similarly named decorative Clear
# Glass block is a specific stack, and is kept separate below.
_CLEAR_GLASS = re.compile(
    r"\b(?:(?:a|an) |(?P<count>\d+|six|eight) (?:blocks of )?)?clear glass(?: blocks?| panes?)?\b", re.I)
NAMED_INPUTS = {page: (_CLEAR_GLASS, tag, {"six": 6, "eight": 8}) for page, tag in {
    **dict.fromkeys(("blood-stained-glass", "daylight-detector", "glass-bottle", "logic-gate-lamp", "managlass",
                     "flask-body", "industrial-lamp", "transparent-conduit-facade", "transparent-hardened-conduit-facade",
                     "adv-exile_frontier-tolling_ring-ring_iron_pot", "adv-exile_frontier-shards_and_steam-amber_pool"),
                    "c:glass_blocks/colorless"),
    **dict.fromkeys(("field-reading-a-focus-lens", "field-log-setups", "glass-pane-vanilla", "light-bulb",
                     "power-meter", "ceiling-lamp"), "c:glass_panes/colorless"),
    "source-jar": "c:glass_blocks",
}.items()}

# Descriptions of perks or actions that coincide with the name of unrelated equipment.
# Explicit links, recipes and registered IDs retain their targets.
DESCRIPTIVE = {
    "skill-allergies": {"pollen"},
    "skill-emberskin": {"smoulder"}, "skill-improvised-weapons": {"shielded"},
    "skill-linguistics": {"speaker"}, "skill-overachiever": {"gold"},
    "skill-rotproof": {"withering"}, "skill-vandalism": {"wrecking"},
    "skill-werewolf": {"silver"}, "skill-pest-control": {"bait"},
    "skill-fishing": {"scoop"}, "field-compare-cutting-a-gem-by-hand": {"rose"},
    "wall-socket": {"terminal"}, "skill-programming": {"terminal"},
}

GUIDES = {
    # Source text from mods and the historical Field Guide can precede
    # the player terminology pass. Keep each name bound to its stack.
    "adv-exile_frontier-first_spark-mana_clock": {"mana detector": "botania:mana_detector"},
    "cc-tweaked": {"redstone relay": "computercraft:redstone_relay",
                   "signal relay": "computercraft:redstone_relay"},
    "stock-ticker": {"list filters": "create:filter"},
    **dict.fromkeys(("alllinked-all", "create-aeroworks", "create", "linked-controller", "linked-typewriter",
                     "redstone-link-wildcard", "wireless-redstone"),
                    dict.fromkeys(("signal link", "signal links", "redstone link", "redstone links",
                                   "redstone link receiver", "signal link receiver"), "create:redstone_link")),
    "clear-armor-stand": {"clear glass": "tconstruct:clear_glass"},
    "clear-item-frame": {"clear glass": "tconstruct:clear_glass", "clear glass panes": "tconstruct:clear_glass_pane"},
    "blazing-weald-walker": {"awakening": "ars_nouveau:ritual_awakening"},
    "mortar-shell": {"fuse": "superbwarfare:fusee"},
    "me-requester-mod": {"terminal": "merequester:requester_terminal"},
    "adv-exile_commons-commons-bank": {"terminal": "numismatics:bank_terminal"},
    "adv-exile_frontier-above_the_sky-wireless": {"terminal": "ae2:terminal"},
    "adv-exile_frontier-wither-catenary": {"track": "create:track"},
    "motor": {"coil": "oritech:magnetic_coil"},
    "wheel-item": {"track": "superbwarfare:track"},
    "small-caliber-rocket": {"fuse": "superbwarfare:fusee"},
    "field-generate-power-from-a-spare-cup": {"coil": "exile_core:resonance_coil"},
    "field-tapping-a-starfall-crater": {"coil": "exile_core:resonance_coil"},
    "adv-exile_frontier-tolling_ring-casting": {"drain": "tconstruct:seared_drain"},
    "guide-getting-started": {**KNAPPING, "torches": "minecraft:torch",
                              "bandages": "exile_core:bandage", "stick": "minecraft:stick"},
    "guide-knapping": {**KNAPPING, "bark strips": "exile_tinkers:bark_strip", "string": "minecraft:string",
                       "spear": "exile_tinkers:spear", "cords": "exile_tinkers:cordage"},
    "guide-shelter": {"splints": "exile_core:splint", "bandages": "exile_core:bandage",
                      "withies": "exile_wilderness:withy", "torches": "minecraft:torch"},
    "guide-fire": {**FIRE, "sticks": "minecraft:stick", "stick": "minecraft:stick", "charcoal": "minecraft:charcoal"},
    "guide-clay": FIRE,
    "guide-materials": {**FIRE, "andesite": "minecraft:andesite"},
    "guide-mill": {**DRIVE, "andesite": "minecraft:andesite"},
    "guide-automation": {**DRIVE, "torch": "minecraft:torch", "torches": "minecraft:torch", "sticks": "minecraft:stick",
                         "basin": "create:basin", "lantern": "minecraft:lantern", "chutes": "create:chute",
                         "deployers": "create:deployer", "file": "exile_tinkers:file", "coal": "minecraft:coal"},
    "guide-crafting": {"sticks": "minecraft:stick", "bucket": "minecraft:bucket", "string": "minecraft:string",
                       "tallow": "immersive_weathering:tallow", "beeswax": "complicated_bees:beeswax",
                       "honeycomb": "minecraft:honeycomb", "bowl": "minecraft:bowl", "leather": "minecraft:leather"},
    "guide-gear": {"tongs": "exile_tinkers:tongs"},
    "guide-boss-ladder": {"cogwheels": "create:cogwheel", "a shaft": "create:shaft"},
    "guide-foundry": {"torches": "minecraft:torch", "basin": "create:basin"},
    "guide-character": {"flint hand axe": "tconstruct:hand_axe", "flint sword": "tconstruct:sword",
                        "bandages": "exile_core:bandage", "cordage": "exile_tinkers:cordage"},
    "guide-towns": {"cogwheels": "create:cogwheel", "shafts": "create:shaft", "buckets": "minecraft:bucket",
                    "gunpowder": "minecraft:gunpowder", "cordage": "exile_tinkers:cordage",
                    "mortar and pestle": "exile_core:mortar_and_pestle", "feathers": "minecraft:feather"},
    "guide-spellbuilding": {"lantern": "minecraft:lantern", "candle": "minecraft:candle",
                            "leather": "minecraft:leather", "magebloom": "ars_nouveau:magebloom"},
    "guide-glyph-recipes": {"lantern": "minecraft:lantern", "sunwort": "exile_core:sunwort",
                            "torches": "minecraft:torch", "gravel": "minecraft:gravel", "sand": "minecraft:sand"},
    "guide-wand-decks": {"wheat": "minecraft:wheat", "wand": "exile_tinkers:wand", "staff": "exile_tinkers:staff",
                         "wand binding": "exile_tinkers:wand_binding", "wand shaft": "exile_tinkers:wand_shaft"},
    "guide-progression": {"flint": "minecraft:flint", "millstone": "create:millstone"},

    **dict.fromkeys(("field-controls", "field-specimen-case"),
                    {"specimen case": "exile_core:specimen_case"}),
    "field-log-screenshots": {
        "specimen case": "exile_core:specimen_case", "spinning wheel": "exile_core:spinning_wheel",
        "display case": "exile_legends:display_case", "waste drum": "hbm:waste_drum",
        "mortar and pestle": "exile_core:mortar_and_pestle",
    },
    "field-compare-which-face-will-the-chisel-finish": {
        "stone brick": "minetorio:stone_brick", "chiseled block": "minecraft:chiseled_stone_bricks",
    },
    # These are the IDs in the two multiblock palettes, including both
    # copies of the stock list in the corresponding field articles.
    "field-log-machine-stock": {"large cogwheel": "create:large_cogwheel", "lightning rod": "minecraft:lightning_rod"},
    "field-escapement-mill-works": {"large cogwheel": "create:large_cogwheel"},
    "field-storm-ground-works": {"lightning rod": "minecraft:lightning_rod"},
    "field-compare-is-the-collector-making-a-pile": {"neutron collector": "avaritia_integration:neutron_collector"},
    "field-supply-liquid-resonance": {"fluid addon": "oritech:machine_fluid_addon"},
    "adv-exile_frontier-warden-echo_shelf": {"echoing deepshelf": "apothic_enchanting:echoing_deepshelf"},
    "adv-exile_frontier-warden-monarch": {"soulshale totem": "the_sift:soulshale_totem"},
    "adv-exile_frontier-warden-sculkflower": {"sculkflower seeds": "the_sift:sculkflower_seeds"},
    "adv-exile_frontier-first_spark-drawer_keys": {"quantify key": "storagedrawers:quantify_key"},
    "adv-exile_frontier-shards_and_steam-deep_map": {"cave biome map": "alexscaves:cave_map"},
    "submarine-ballast-tank": {"engineer goggles": "create:goggles"},
    "sorting-optic": {"yield addon": "oritech:machine_yield_addon"},
    "creosote-bucket": {"coke oven": "tfmg:coke_oven"},
    **dict.fromkeys(("anchor-yoke", "phase-insulator", "tuned-phase-insulator"),
                    {"void anchor": "exile_core:void_anchor"}),
    **dict.fromkeys(("adv-exile_core-apiary-microscope", "adv-exile_core-apiary-root",
                     "lepidopterist-villager-profession"),
                    {"microscope": "complicated_bees:microscope"}),
    **dict.fromkeys(("adv-exile_core-engineering-play", "jukebox-upgrade", "minecart-with-jukebox", "parrot"),
                    {"jukebox": "minecraft:jukebox"}),
    "field-carrying-an-atlas": {"atlas": "exile_wilderness:atlas"},
    "adv-exile_core-foraging-undergarden": {"glitterkelp": "undergarden:glitterkelp"},
    "adv-exile_core-landfall-grave": {"gravestone": "gravestone:gravestone"},
    "adv-exile_core-landfall-hand_file": {"file": "exile_tinkers:file"},
    "adv-exile_core-landfall-trail_paper": {"paper": "minecraft:paper", "parchment": "exile_core:parchment"},
    "adv-exile_core-landfall-flour": {"wheat": "minecraft:wheat"},
    "adv-exile_frontier-first_spark-bronze": {"tin stone": "exile_wilderness:cassiterite_ore"},
    "tin-ore": {"tin stone": "exile_wilderness:cassiterite_ore"},
    "flowering-azalea-hedge-and-carpet": {"flowering azalea leaves": "minecraft:flowering_azalea_leaves"},
    # The pack combines Seed Delight seeds into the active Spawn item.
    "seed-delight": {"sunflower seeds": "spawn:sunflower_seeds"},
    "charred-bamboo-set": {"burnt bamboo": "burnt:burnt_bamboo_stalk"},
    "allrubyall": {"ruby chocolate": "~create_confectionery:ruby_chocolate",
                   "dragon's breath": "minecraft:dragon_breath"},
    "vector-core": {"levitite blend": "~aeronautics:levitite_blend"},
    "guide-cooking": {"basin": "create:basin", "calcite": "minecraft:calcite", "apples": "minecraft:apple",
                      "cookies": "minecraft:cookie"},
    "adv-exile_core-landfall-home_washstand": {"basin": "exile_core:plumbed_basin"},
    "field-nullium-bin": {"bin": "exile_core:nullium_bin"},
    "field-nullium-bin-bc27": {"bin": "exile_core:nullium_bin"},
    "field-feed-chute": {"cask": "exile_frontier:gorging_cask"},
    "field-falconers-post": {"lure": "exile_frontier:falconers_lure"},
    "field-a-heraldic-cloak": {"loom": "chipped:loom_table", "string": "minecraft:string"},
    "field-fusing-accessories": {"cloud": "quark:bottled_cloud"},
    "adv-exile_frontier-above_the_sky-iron_harrier": {"lure": "exile_frontier:air_lure"},
    "field-casting-stone": {"lure": "exile_frontier:starfire_lure"},
    "guide-magic": {
        "crown": "exile_core:installation_guardian_crown", "warp lens": "botania:warp_lens",
        "manasteel": "botania:manasteel_ingot", "candle": "minecraft:candle", "glass": "minecraft:glass",
        "starglass": "exile_core:starglass", "paper": "minecraft:paper", "leather": "minecraft:leather",
        "gold": "minecraft:gold_ingot", "silver": "chemlib:silver_ingot", "steel": "alloyed:steel_ingot",
        "apprentice book": "ars_nouveau:apprentice_spell_book",
    },
    "guide-fields": {"shroomlight": "minecraft:shroomlight", "carrots": "minecraft:carrot",
                     "torches": "minecraft:torch", "farmland": "minecraft:farmland", "apiary": "complicated_bees:apiary", "drone": "complicated_bees:drone",
                     "microscope": "complicated_bees:microscope", "sprinkler": "create_things_and_misc:sprinkler"},
    "guide-alchemy": {"bowl": "minecraft:bowl", "bellows": "exile_core:bellows", "dragon's breath": "minecraft:dragon_breath"},
    "strange-matter-bucket": {"strange matter": "~oritech:still_strange_matter"},
    "particle-accelerator-guide-ring": {"signal torch": "minecraft:redstone_torch"},
    **dict.fromkeys(("create-integrated-farming", "fish-slice", "field-skill-reference"),
                    {"fishing net": "create_integrated_farming:fishing_net"}),
    **dict.fromkeys(("field-textile-room", "field-log-action-sources"),
                    {"spinning wheel": "exile_core:spinning_wheel"}),
    **dict.fromkeys(("hamster", "sunflower-block"), {"sunflower seeds": "spawn:sunflower_seeds"}),
    "adv-exile_frontier-first_spark-parts_wall": {
        "oak trim": "storagedrawers:oak_trim",
        "two slot oak drawer": "storagedrawers:oak_full_drawers_2",
        "four slot oak drawer": "storagedrawers:oak_full_drawers_4",
    },
    "burnt-planks": {"burnt log": "burnt:burnt_log"},
    "field-night-lines": {"fishing rod": "tconstruct:fishing_rod"},
    "pen-float": {"oak barrel": "exile_core:oak_barrel"},
    "pig": {"carrot on a stick": "minecraft:carrot_on_a_stick"},
    "skill-afterglow": vanilla("yellow_dye"),
    "skill-agility": vanilla("white_dye"),
    "skill-alchemy": {**vanilla("white_dye"), "cauldron": "exile_core:cauldron"},
    "skill-arcana": {**vanilla("book grindstone lectern lightning_rod paper"), "coil": "exile_core:resonance_coil"},
    "skill-archery": vanilla("string"),
    "skill-architect": vanilla("scaffolding"),
    "skill-arson": vanilla("flint string"),
    "skill-bomb-squad": vanilla("flint_and_steel gunpowder"),
    "skill-burglary": vanilla("cobblestone dirt glass_pane"),
    "skill-channeling": vanilla("campfire"),
    "skill-chemistry": vanilla("gunpowder paper smooth_stone string"),
    "skill-collector": vanilla("compass"),
    "skill-construction": {**vanilla("book bookshelf clock cobblestone glass_pane gravel"),
                           "clear glass": "minecraft:glass", "clear pane": "minecraft:glass_pane",
                           "industrial lamp": "light_bulb_addon_create_crafts_and__addions:industrial_lamp"},
    "skill-cooking": {**vanilla("bone paper sugar"), "bone broth": "farmersdelight:bone_broth",
                      "apple cider": "farmersdelight:apple_cider"},
    "skill-corrosion": vanilla("paper"),
    "skill-curating": vanilla("brush paper"),
    "skill-digging": vanilla("gravel"),
    "skill-doing-time": vanilla("cake"),
    "skill-dyeing": {**vanilla("paper"), "water cauldron": "minecraft:cauldron"},
    "skill-eating": vanilla("bowl bread"),
    "skill-emberskin": vanilla("campfire"),
    "skill-engineering": {**vanilla("clock lightning_rod paper"), "map": "minecraft:map",
                          "clutch": "create_connected:freewheel_clutch"},
    "skill-exploration": {**vanilla("book clay_ball compass goat_horn paper trapped_chest"),
                          "map": "minecraft:filled_map", "filled map": "minecraft:filled_map"},
    "skill-farming": vanilla("charcoal composter shears"),
    "skill-fasting": vanilla("bread"),
    "skill-fencing": vanilla("white_dye"),
    "skill-fermentation": {"keg": "brewinandchewin:keg"},
    "skill-firemaking": vanilla("campfire charcoal stick"),
    "skill-fishing": {**vanilla("bucket string"), "fishing net": "create_integrated_farming:fishing_net"},
    "skill-foraging": {**vanilla("kelp shears"), "map": "minecraft:filled_map",
                       "specimen case": "exile_core:specimen_case"},
    "skill-forgery": {**vanilla("ink_sac paper"), "signed book": "minecraft:written_book",
                      "map": "minecraft:filled_map", "filled map": "minecraft:filled_map"},
    "skill-freeloading": vanilla("bowl sugar"),
    "skill-gemcutting": {**vanilla("bowl gravel grindstone spyglass"), "wheel": "exile_tinkers:lapidary_wheel",
                         "display case": "exile_legends:display_case"},
    "skill-getting-lost": {"map": "minecraft:filled_map"},
    "skill-gift-giving": vanilla("paper"),
    "skill-gossip": vanilla("paper"),
    "skill-grounding": vanilla("lightning_rod"),
    "skill-gunnery": {"gatling": "cgs:gatling", "launcher": "cgs:launcher", "ballistazooka": "cgs:ballistazooka",
                      "blazegun": "cgs:blazegun"},
    "skill-gunsmithing": vanilla("clock flint_and_steel gunpowder paper"),
    "skill-history": {"the chronicle": "exile_legends:chronicle"},
    "skill-hosting": vanilla("bowl"),
    "skill-hunting": {**vanilla("wheat"), "carrots": "minecraft:carrot", "map": "minecraft:filled_map",
                      "filled map": "minecraft:filled_map"},
    "skill-husbandry": vanilla("bucket cauldron honeycomb shears wheat"),
    "skill-hydrology": vanilla("clay_ball"),
    "skill-improvised-armour": vanilla("bowl brick"),
    "skill-improvised-weapons": vanilla("bowl"),
    "skill-industrialist": vanilla("bowl"),
    "skill-licking": vanilla("paper"),
    "skill-lockpicking": {"lockpick": "exile_core:lockpick"},
    "skill-logging": vanilla("honeycomb mangrove_roots string"),
    "skill-logistics": vanilla("paper"),
    "skill-middle-management": vanilla("paper"),
    "skill-mining": {**vanilla("compass lantern shears"), "map": "minecraft:filled_map"},
    "skill-musicianship": vanilla("paper"),
    "skill-naturalist": vanilla("lightning_rod sunflower"),
    "skill-photography": {"photo": "exposure:photograph", "map": "minecraft:filled_map"},
    "skill-plundering": {"chest minecart": "minecraft:chest_minecart"},
    "skill-precision": vanilla("string"),
    "skill-preserving": {**vanilla("cauldron honeycomb"), "brine bucket": "exile_core:brine_bucket"},
    "skill-pyrotechnics": {**vanilla("gunpowder"), "rocket": "minecraft:firework_rocket",
                           "fireworks": "minecraft:firework_rocket"},
    "skill-recovery": vanilla("stick string"),
    "skill-rustling": vanilla("shears sugar"),
    "skill-salvage": {"alternator": "createaddition:alternator"},
    "skill-scholar": {**vanilla("paper spyglass"), "signed book": "minecraft:written_book"},
    "skill-seed-spitting": vanilla("bamboo"),
    "skill-siegecraft": vanilla("flint_and_steel spyglass stick torch"),
    "skill-smithing": vanilla("bell grindstone shears"),
    "skill-snowball-fights": {**vanilla("snowball"), "jack o'lantern": "minecraft:jack_o_lantern"},
    "skill-socialite": vanilla("paper"),
    "skill-spelunking": vanilla("gravel string"),
    "skill-stargazing": vanilla("paper"),
    "skill-summoning": vanilla("goat_horn spyglass string"),
    "skill-survivor": vanilla("bone campfire stick"),
    "skill-tailoring": {**vanilla("bone honeycomb lead leather shears string"),
                        "water cauldron": "minecraft:cauldron", "bone needle": "minecraft:bone"},
    "skill-tax-evasion": vanilla("paper"),
    "skill-teaching": vanilla("book paper"),
    "skill-throwing": {**vanilla("flint trident"), "chakram": "exile_tinkers:chakram"},
    "skill-tidying": vanilla("brush"),
    "skill-trade": vanilla("bell lectern"),
    "skill-trapfinding": {**vanilla("trapped_chest tripwire dispenser"),
                          "dispensers": "minecraft:dispenser", "pistons": "minecraft:piston"},
    "skill-undertaking": vanilla("paper"),
    "skill-vandalism": vanilla("bookshelf egg"),
    "skill-warding": {**vanilla("white_dye"), "bandage": "exile_core:bandage", "splint": "exile_core:splint"},
    "skill-wayfarer": {**vanilla("flint"), "map": "minecraft:filled_map"},
    "supplementaries": {"wind vane": "supplementaries:wind_vane"},
    "field-batch-nickel-ingot": {"crushed raw nickel": "create:crushed_raw_nickel"},
}


def gate_item(notes: str) -> str:
    """Read the serving or base item before removing internal ledger notes."""
    match = re.search(r"\b(?:serve: shows |one job, one recipe \()([a-z0-9_.-]+:[a-z0-9_./-]+)", notes)
    return match[1] if match else ""


# The creation sheet lists items in reading order. This can differ from
# the stack order. Only recognize these aliases inside their own kit.
KIT_NAMES = {
    "minecraft:bowl": ("prison bowl",), "minecraft:oak_boat": ("boat",),
    "minecraft:amethyst_shard": ("amethysts",), "minecraft:wheat_seeds": ("wheat",),
    "camping:sleeping_bag_brown": ("sleeping bag",), "clay:soldier/clay": ("clay soldiers",),
    "exile_core:unfired_pick_head_mould": ("pick-head mould",),
    "exile_tinkers:throwing_knife": ("flint throwing knife", "throwing knives"),
    "tconstruct:hand_axe": ("flint hand axe",), "tconstruct:sword": ("flint sword",),
    "tconstruct:mattock": ("flint mattock",), "tconstruct:pickaxe": ("flint pick",),
    "tconstruct:dagger": ("flint dagger", "flint daggers"), "tconstruct:kama": ("flint kama",),
    "tconstruct:husk_head": ("husk's head",), "tconstruct:travelers_helmet": ("traveller's helmet",),
    "irons_spellbooks:scroll": ("magic missile scrolls", "firebolt scrolls", "teleport scrolls",
                                "lightning bolt scrolls", "raise dead scroll", "electrocute scrolls"),
}


def starting_supplies():
    """Return a class name (or None for an origin), caption and exact stack IDs."""
    from player_tables import CORE, read
    for path, group, key in (("backgrounds/landfall", "backgrounds", "kit"),
                             ("characters/origins", "origins", "keepsake")):
        for record in read(CORE / (path + ".json"))[group]:
            if record.get(key):
                yield (record["name"] if key == "kit" else None, record[key + "_text"],
                       [stack["id"] for stack in record[key]])


def replaced_references(removed_ids: set[str]) -> list[str]:
    """Former stacks named in text need their sprites even when no recipe still uses them."""
    return sorted({rid for scope in GUIDES.values() for rid in scope.values() if rid in removed_ids})


def guide_sources(guides):
    """Include guide-only items, including unindexed tools and collection members."""
    for guide in guides:
        name = guide["s"]
        if name == "guide-character":
            for _, _, ids in starting_supplies():
                for rid in ids:
                    yield rid, name
        if name == "guide-glyph-recipes":
            from player_tables import glyph_references
            for kind, rid in glyph_references():
                if kind == "item":
                    yield rid, name
        for key in GUIDES.get(name, {}).values():
            yield key, name
        for label in re.findall(r"""<a href=['"]#?adv-[^'"]+['"]>([^<]+)</a>""", guide.get("html", "")):
            if key := GUIDED.get(label.lower().replace("’", "'")):
                yield key, name

# Historical Field Guide seals name specific items. Preserve their displayed
# edition and well layout. Other items (including newer mod ingredients)
# with the same title must not displace the illustrated materials.
SEAL_MATERIALS = {
    "amethyst shard": "amethyst_shard", "blaze powder": "blaze_powder", "bone": "bone",
    "cinnabar dust": "redstone", "copper ingot": "copper_ingot", "dandelion": "dandelion",
    "feather": "feather", "gold ingot": "gold_ingot", "ink sac": "ink_sac", "iron ingot": "iron_ingot",
    "kelp": "kelp", "lapis lazuli": "lapis_lazuli", "snowball": "snowball", "wheat": "wheat",
}
FIELD_DRINKS = {"green tea": "herbalbrews:green_tea"}
TEA_GUIDES = ("field-log-tea-kettle", "field-compare-why-is-the-kettle-still-cold", "field-log-action-sources",
              "field-log-serving", "field-kettle", "field-green-tea", "field-tea", "field-log-gathering")

# "Tide fishing" also names a mechanic. Match the full qualified item
# before choosing the shorter phrase, including in crafting requirements.
QUALIFIED_ITEMS = {
    "tide fishing line": "tide:fishing_line",
    "tide fishing hook": "tide:fishing_hook",
    "tide fishing bobber": "tide:fishing_bobber",
    "tinkers rod": "tconstruct:fishing_rod",
    "tinkers fishing rod": "tconstruct:fishing_rod",
    "tinkers' fishing rod": "tconstruct:fishing_rod",
}


# A proper name may qualify an exact reference ("Botania mana pool").
# Keep the allowed noun with its qualifier. A mod by itself isn't evidence
# that a shorter word is an item, e.g. "Create Stone Bricks".
QUALIFIED = {
    "ae2": {"molecular assembler"}, "ars'": {"ritual brazier"}, "artifacts'": {"running shoes"},
    "botania": {"mana pool"}, "ca": {"copper wire"}, "celestech's": {"iridium alloy"},
    "cgs": {"steam engine"}, "create's": {"mechanical mixer", "mechanical crafter", "encased fan", "steam engine"},
    "leviathan's": {"yoke pin"}, "foreman's": {"slew ring"}, "harrier's": {"jess shackle"},
    "luxtructosaurus's": {"tectonic shard"}, "magnetron's": {"heart of iron"},
    "wound": {"fluix block"}, "plain": {"bound chest"}, "aether": {"berry bush"},
    "diluted": {"bone meal"}, "haunted": {"peculiar bell"}, "internal": {"crushing wheel"},
    "goety's": {"soul brazier"}, "hullbreaker's": {"immortal embryo"}, "kaplan's": {"felling axe"},
    "meadow": {"wooden bucket"}, "nature's": {"prickly pear cactus"},
    "oritech": {"magnetic coil", "machine core", "processing unit"}, "tide": {"fishing line"},
    "tinkers": {"pick head", "small blade"}, "vanilla": {"cherry planks", "iron bars", "iron door", "iron trapdoor"},
    "yard's": {"tally board"},
}
