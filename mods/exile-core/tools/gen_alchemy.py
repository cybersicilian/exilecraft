"""Generates Exile Core's alchemy data tables (maps, ingredients, effects, finishes) and lang keys.

Run from mods/exile-core: `python3 tools/gen_alchemy.py src/main/resources` (names merge into en_us.json; pass a
second path to write them to a separate file instead). tools/pack-audit/alchemy_lang.py fails on a roster entry
with no name.

Node positions come from their key ingredients' paths (chemistry is the map): a node sits where its two key
ingredients, fully ground and stirred out, take the marker. Overlaps are nudged apart.

The map has depth (#1219): herbs and creatures steer across the plan; reagents move the brew up or down. Each node sits
at the depth its reagents (its keys' and its far element's) add up to, and is keyed to them: it only catches a brew that
holds them. The plan legs in ING are what nodes were placed by, so no shipped node moves sideways; a reagent's path in
the roster is its vertical leg alone (RISE), and an element salt's plan path gains one (SALT_RISE).
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import alchemy_more  # noqa: E402  the second wave of brews and the extra bases
import alchemy_hexalia  # noqa: E402  Hexalia's herbs and its brews' effects (wave 1201-c)
import alchemy_place  # noqa: E402  3D placement and the route checks
import alchemy_reagents  # noqa: E402  a brew for every Act 0-2 reagent (#2190)
import alchemy_organs  # noqa: E402  Monster Expansion's rare organs and their remedies (#1473)

OUT = sys.argv[1]  # mods/exile-core/src/main/resources
DATA = os.path.join(OUT, "data/exile_core/exile")

# ---------------------------------------------------------------- ingredients
# id: (items, legs, element, display name); each names the pack's own item for its species or reagent (#3030; the nine
# that had none are Exile Core's AlchemyStock items, found as loot_modifiers/alchemy_stock_*.json says). A real item listed
# first may keep a later fallback where the real one arrives after the brews it keys (lava eel oil: Tide's fire fish
# are Act 8, its brews Act 4; deer sinew keeps leather, the deer's hide).
D2 = round(2 / math.sqrt(2), 3)  # a diagonal heading's legs, two units long
ING = {
    # the core ten (Ian, 1 Dec 2026): common things, each one even leg of two units, to get into the neighbourhood of
    # a brew: the eight headings across the plan, then bone ash up and magnetite down (RISE)
    "grain": (["minecraft:wheat"], [(0, 2)], None, "Grain"),
    "apple": (["minecraft:apple"], [(D2, D2)], None, "Apple"),
    "sugar": (["minecraft:sugar"], [(2, 0)], None, "Sugar"),
    "red_cap": (["minecraft:red_mushroom"], [(D2, -D2)], None, "Red cap"),
    "rotten_flesh": (["minecraft:rotten_flesh"], [(0, -2)], None, "Rotten flesh"),
    "wood_ash": (["#c:dusts/ash"], [(-D2, -D2)], None, "Wood ash"),
    "coal": (["minecraft:coal"], [(-2, 0)], None, "Coal"),
    "egg": (["minecraft:egg"], [(-D2, D2)], None, "Egg"),
    # keystone herbs
    "sunwort": (["exile_core:sunwort_bloom"], [(0, 3), (1.5, 0.5)], None, "Sunwort"),
    "nightlace": (["exile_core:nightlace_bloom"], [(2.5, 0), (0.8, 0.8), (-0.3, 1.0)], None, "Nightlace"),
    "flickerroot": (["exile_core:flickerroot_bloom"], [(1, 0.7), (1, -1.4), (1, 1.4), (1, -0.7)], None, "Flickerroot"),
    "rainleaf": (["exile_core:rainleaf_bloom"], [(0, 5)], None, "Rainleaf"),
    "frostspine": (["exile_core:frostspine_bloom"], [(0, 3), (0.7, -0.5), (0.3, -1)], None, "Frostspine"),
    "gravebell": (["exile_core:gravebell_bloom"], [(0, -2.5), (-2, 0)], None, "Gravebell"),
    "cinderbloom": (["exile_core:cinderbloom_bloom"], [(-3, 0)], None, "Cinderbloom"),
    "stormbloom": (["exile_core:stormbloom_bloom"], [(0, 4), (2, 0.5)], None, "Stormbloom"),  # the eighth, a sky herb (sky-life.md)
    "yarrow": (["exile_core:yarrow"], [(0, 2), (0.3, 0.5)], None, "Yarrow"),
    "meadowsweet": (["exile_core:meadowsweet"], [(0, 1.5), (-0.8, 0.3)], None, "Meadowsweet"),
    # movement and the body
    "rabbit_foot": (["minecraft:rabbit_foot"], [(2, 0.5)], None, "Rabbit foot"),
    "chicken_feather": (["minecraft:feather"], [(0.5, 1.5)], None, "Chicken feather"),
    "cactus": (["minecraft:cactus"], [(1, -1)], None, "Cactus"),
    "deer_sinew": (["alexsmobs:elastic_tendon", "minecraft:leather"], [(1.5, -0.5), (0.5, 0.5)], None, "Deer sinew"),
    "cogvine": (["exile_core:cogvine_sprig"], [(-1, 1), (-1, 1)], None, "Cogvine"),
    "steam_toad_oil": (["exile_core:steam_toad_oil"], [(-1.5, 1)], None, "Steam toad oil"),
    # senses and light
    "glow_berries": (["minecraft:glow_berries"], [(1, 1)], None, "Glow berries"),
    "glow_ink": (["minecraft:glow_ink_sac"], [(1.5, -1)], None, "Glow ink"),
    "starmoss": (["exile_wilderness:starmoss"], [(0.5, 2), (0.5, 0)], None, "Starmoss"),
    "blind_cave_fish_eye": (["tide:cave_crawler", "tide:dripstone_darter"], [(2, -1)], None, "Blind cave fish eye"),
    # water and air
    "kelp": (["minecraft:kelp", "minecraft:dried_kelp"], [(-1, 2)], None, "Kelp"),
    "salmon_roe": (["exile_core:salmon_roe"], [(1.5, 1.5)], None, "Salmon roe"),
    "eel_slime": (["tide:cave_eel", "spawn:mucus"], [(-1, 1.5), (-0.5, 0)], None, "Eel slime"),
    # fire and cold
    "ember_pepper": (["expandeddelight:chili_pepper"], [(2, -0.5), (-0.5, -0.5)], None, "Ember pepper"),
    "lava_eel_fire_oil": (["tide:magma_mackerel", "tide:ember_koi", "minecraft:magma_cream"], [(-2, -0.5)], None, "Lava eel fire oil"),
    "blaze_powder": (["minecraft:blaze_powder"], [(-1.5, -1.5)], None, "Blaze powder"),
    # a star shell climbs and bursts toward the fire quarter (236 degrees): four, fully ground, land on starfire, the
    # resonant map's second road into Pyrrhium's region beside the fire charge (Ian, #1415)
    "firework_star": (["minecraft:firework_star"], [(-4.06, -2.74)], None, "Firework star"),
    "polar_bear_fat": (["naturalist:fat"], [(-1.5, 1.5)], None, "Polar bear fat"),
    "lichen": (["minecraft:glow_lichen"], [(-0.5, -1.5)], None, "Lichen"),
    # poisons
    "scorpion_venom": (["naturalist:scorpion_poison_gland"], [(0, -2), (0.5, -0.5)], None, "Scorpion venom"),
    "pitcher_plant_fluid": (["minecraft:pitcher_plant"], [(-1, -1.5)], None, "Pitcher plant fluid"),
    "copperleaf": (["exile_core:copperleaf"], [(0.5, -1.5)], None, "Copperleaf"),
    "mercury": (["chemlib:mercury"], [(-2, -1)], None, "Mercury"),  # quicksilver from the lab's retort (#1127)
    "arsenic": (["chemlib:arsenic_dust"], [], None, "Arsenic"),  # white arsenic, roasted from pyrite in the retort (Act 2)
    # mind and luck
    "truffle": (["exile_wilderness:truffle", "wildernature:truffle"], [(1, 2), (0, 0.5)], None, "Truffle"),
    "pearl": (["crittersandcompanions:pearl", "alexscaves:pearl", "garnished:lustrous_pearl"], [(-0.5, 1.5), (0.5, 0.5)], None, "Pearl"),
    "chime_lily": (["exile_core:chime_lily"], [(-1.5, 2)], None, "Chime lily"),
    "sculk_bloom": (["exile_core:sculk_bloom"], [(-2, -2)], None, "Sculk bloom"),
    "coffee_beans": (["createcafe:coffee_beans", "createcafe:coffee_fruit"], [(2.5, 0)], None, "Coffee beans"),
    # earth and building
    "bone_ash": (["chemlib:hydroxylapatite"], [(-0.5, 1)], None, "Bone ash"),  # calcium's salt: restorative
    "quicklime": (["chemlib:calcium_oxide_dust"], [(0.5, -1), (0.5, 0)], None, "Quicklime"),
    "crater_beetle_shell": (["exile_core:crater_beetle_shell"], [(1, -1.5)], None, "Crater beetle shell"),
    "armadillo_scute": (["minecraft:armadillo_scute"], [(0.5, -0.5), (0, -1)], None, "Armadillo scute"),
    # others named by the roster
    "honey": (["minecraft:honey_bottle", "minecraft:honeycomb", "exile_frontier:propolis"], [(0, 1.5)], None, "Honey"),
    "goat_horn": (["minecraft:goat_horn"], [(-1, -1)], None, "Goat horn"),
    "reed": (["bloomingnature:reed"], [(-1, 0.5)], None, "Reed"),
    "bramble_berries": (["pamhc2crops:blackberryitem"], [(1, 1.5)], None, "Bramble berries"),
    "earthworm": (["fishofthieves:earthworms"], [(0.5, -0.5)], None, "Earthworm"),  # dug after rain (#2188)
    "raw_meat": (["naturalist:venison", "naturalist:bushmeat", "naturalist:mammoth_meat", "alexsmobs:kangaroo_meat", "alexsmobs:moose_ribs", "minecraft:beef", "minecraft:porkchop", "minecraft:mutton", "iceandfire:hydra_heart"], [(1, -1)], None, "Raw meat"),
    "goat_milk": (["expandeddelight:goat_milk_bottle", "meadow:wooden_goat_milk_bucket", "expandeddelight:goat_milk_bucket"], [(0, 1)], None, "Goat milk"),
    "magnetite_dust": (["chemlib:iron_oxide_dust"], [(1, 0.5)], None, "Magnetite dust"),  # black iron oxide (#1127)
    "four_leaf_clover": (["minecraft:torchflower"], [(0, 2), (1, 0)], None, "Torchflower"),
    "gold_dust": (["chemlib:gold_dust", "#c:dusts/gold"], [(1, 0)], None, "Gold dust"),
    "dyes": (["#c:dyes"], [(0.5, 0.5)], None, "Dye"),
    "shardglass_dust": (["exile_frontier:shardglass"], [(-1, -2)], None, "Shardglass dust"),
    # the Chemist's lab (#1127, docs/progression/chemistry-early.md section 4): each element isolable before Act 3
    # has its salt on the map, heading toward its property (restorative north, stimulant east, toxic south, volatile
    # west). Calcium is bone ash, iron also magnetite, silver, mercury and gold their dusts above; sodium and nitrogen
    # are the sea salt and saltpeter turns; tin has no property, so no row.
    "charcoal": (["minecraft:charcoal"], [(-1, 0.3), (-1, -0.3)], None, "Charcoal"),  # carbon: volatile
    "sulfur": (["chemlib:sulfur_dust"], [(-1.5, 0), (-1, -0.5)], None, "Sulfur"),  # volatile
    "potash": (["chemlib:potassium_carbonate_dust"], [(1.5, 0.5), (1, -0.2)], None, "Potash"),  # potassium: stimulant
    "green_vitriol": (["chemlib:iron_ii_sulfate_dust"], [(0.3, 1.5), (-0.3, 1)], None, "Green vitriol"),  # iron: restorative
    "litharge": (["chemlib:lead_oxide_dust"], [(-0.5, -1.5), (0.3, -1.2)], None, "Litharge"),  # lead: toxic
    "phosphorus": (["chemlib:phosphorus_dust"], [(-1, 0.5), (2.5, 0.5)], None, "Phosphorus"),  # volatile, then stimulant
    "verdigris": (["chemlib:copper_carbonate_dust"], [(1.5, 1.5), (-1, -1.5)], None, "Verdigris"),  # copper: catalytic doubles back
    # spellcraft
    "fallen_star": (["exile_core:fallen_star"], [(0.72, 0.48)], None, "Fallen star"),
    "iodine": (["chemlib:iodine_dust"], [], None, "Iodine"),  # from kelp ash and green vitriol in the retort (Act 2)
}

# Far regions of the resonant base's outer ring: element -> (from bearing, to bearing). Bearings clockwise from north.
FAR = {
    "resonium": (330, 30), "fulgurium": (30, 90), "tensium": (90, 150),
    "nullium": (150, 210), "pyrrhium": (210, 270), "prismium": (270, 330),
}
# All six far-element reagents now use FantasyElements' own dusts (#3225): resonium from starglass, four from the
# Act 10 Reaches (#3299-#3302), and nullium from the Hollow Star.
REAGENT_ITEMS = {
    "resonium": "exile_core:resonium_dust", "fulgurium": "exile_core:fulgurium_dust", "tensium": "exile_core:tensium_dust",
    "nullium": "exile_core:nullium_dust", "pyrrhium": "exile_core:pyrrhium_dust", "prismium": "exile_core:prismium_dust",
}


def centre_bearing(el):
    a, b = FAR[el]
    if b < a:
        b += 360
    return ((a + b) / 2) % 360


def polar(bearing, r):
    t = math.radians(bearing)
    return (r * math.sin(t), r * math.cos(t))


# Far reagents walk to the resonant base's outer ring (r = 18); the four full-grind curdle crossings flagged by
# alchemy_walks.py (resonium/fulgurium on gravewater, pyrrhium on oil, nullium near resonant (-1, -17.5)) are
# intentional — far reagents are meant to be used ground partway or on their home base (#3225).
for el in FAR:
    bx, by = polar(centre_bearing(el), 9)
    ING[el + "_reagent"] = ([REAGENT_ITEMS[el]], [(round(bx, 3), round(by, 3))] * 2, el, el.capitalize() + " reagent")


# ---------------------------------------------------------------- depth (#1219)
# Reagents walk only vertically (map units, fully ground; + rises into the steam, - sinks into the sediment). Chemical
# reagents follow density: light ash and lime lift the brew, metals and their salts sink it. Sky elements rise; binding
# and void elements sink.
RISE = {
    "resonium_reagent": 7.0, "fulgurium_reagent": 6.0, "pyrrhium_reagent": 5.0, "prismium_reagent": 4.0,
    "shardglass_dust": 3.0, "quicklime": 2.5, "bone_ash": 2.0,
    "magnetite_dust": -2.0, "iodine": -2.5, "arsenic": -3.0, "silver_dust": -3.5, "mercury": -4.5, "gold_dust": -5.0,
    "tensium_reagent": -5.0, "nullium_reagent": -7.0,
}
# The Chemist's element salts (#1127) keep their heading toward their property and take a vertical leg by the same rule
# (design-calls-sweep-1130.md): carbon, phosphorus and the light alkalis rise; iron, copper and lead salts sink.
SALT_RISE = {
    "charcoal": 2.0, "phosphorus": 3.0, "potash": 1.0, "sulfur": 1.0,
    "green_vitriol": -1.5, "verdigris": -2.0, "litharge": -4.0,
    "firework_star": 1.25,  # not a salt: the star shell keeps its heading and climbs a little with each one (#1415)
}


def roster_path(i):
    """The ingredient's path as the roster writes it: [east, north] on the plan, [east, north, up] when it rises."""
    if i in RISE and not i.endswith("_reagent"):
        return [[0, 0, RISE[i]]]
    if i in RISE:  # an element reagent walks out toward its far region as well as up or down (Ian, 1 Dec 2026)
        return [[round(a, 3), round(b, 3)] for a, b in ING[i][1]] + [[0, 0, RISE[i]]]
    legs = [[round(a, 3), round(b, 3)] for a, b in ING[i][1]]
    return legs + [[0, 0, SALT_RISE[i]]] if i in SALT_RISE else legs


def rise(i):
    return RISE.get(i, SALT_RISE.get(i, 0.0))


def end(i):
    x = y = 0.0
    for dx, dy in ING[i][1]:
        x += dx
        y += dy
    return (x, y)


# ---------------------------------------------------------------- effects
# id: dict(kind, act, keys, name, desc, spec...) ; "far": element for resonant-ring nodes; "scale": push outward
E = {}


def eff(id_, kind, act, keys, name, desc, **spec):
    E[id_] = dict(kind=kind, act=act, keys=keys, name=name, desc=desc, **spec)


# Flasks
eff("life_flask_1", "flask", 0, ["sunwort", "yarrow"], "Life flask I", "Heals over 2 seconds", heal=6, charges=3)
eff("life_flask_2", "flask", 2, ["sunwort", "yarrow"], "Life flask II", "Heals over 2 seconds", heal=10, charges=3, scale=1.45)
eff("life_flask_3", "flask", 5, ["sunwort", "yarrow"], "Life flask III", "Heals over 2 seconds", heal=16, charges=3, scale=1.9)
eff("life_flask_4", "flask", 8, ["sunwort", "yarrow"], "Life flask IV", "Heals over 2 seconds", heal=24, charges=3, far="resonium")
eff("mana_flask_1", "flask", 2, ["nightlace", "chime_lily", "fallen_star"], "Mana flask I", "Restores mana", mana=20, charges=3)
eff("mana_flask_2", "flask", 4, ["nightlace", "chime_lily"], "Mana flask II", "Restores mana", mana=35, charges=3, scale=1.5)
eff("mana_flask_3", "flask", 6, ["nightlace", "chime_lily"], "Mana flask III", "Restores mana", mana=55, charges=3, scale=2.0)
eff("mana_flask_4", "flask", 8, ["nightlace", "chime_lily"], "Mana flask IV", "Restores mana", mana=80, charges=3, far="fulgurium")
eff("twin_flask", "flask", 4, ["sunwort", "nightlace"], "Twin flask", "Heals and restores mana, less of each", heal=5, mana=15, charges=3)
eff("fury", "flask", 2, ["ember_pepper", "sunwort"], "Fury flask", "Your swings don't tire you", seconds=20, charges=3,
    custom=True)
eff("keen", "flask", 2, ["coffee_beans", "flickerroot"], "Keen flask", "+10% critical chance", seconds=20, charges=3, custom=True)
eff("iron", "flask", 1, ["armadillo_scute", "magnetite_dust"], "Iron flask", "+armour", seconds=20, charges=3,
    attribute=dict(id="minecraft:generic.armor", amount=2, operation="add_value"))
eff("steadfast", "flask", 4, ["frostspine", "deer_sinew"], "Steadfast flask", "No knockback or stagger", seconds=20, charges=3, custom=True)
eff("mending", "flask", 1, ["sunwort", "honey"], "Mending flask", "Health regenerates while active", seconds=10, charges=3,
    mob_effect="minecraft:regeneration")
eff("vigor", "flask", 5, ["truffle", "sunwort"], "Vigor flask", "+20% max health while active", seconds=30, charges=3,
    attribute=dict(id="minecraft:generic.max_health", amount=0.20, operation="add_multiplied_total"))
eff("arcane", "flask", 3, ["chime_lily", "starmoss"], "Arcane flask", "+spell power", seconds=20, charges=3, custom=True)
eff("flow", "flask", 3, ["nightlace", "starmoss"], "Flow flask", "Faster mana regeneration", seconds=20, charges=3, custom=True)
eff("fletch", "flask", 1, ["chicken_feather", "rainleaf"], "Fletch flask", "Arrows fly flat, with no drop",
    seconds=20, charges=3, custom=True)
eff("thrift", "flask", 2, ["rainleaf", "reed"], "Thrift flask", "20% chance not to use an arrow", seconds=30, charges=3, custom=True)
eff("legion", "flask", 6, ["sculk_bloom", "chime_lily"], "Legion flask", "One more summon", seconds=60, charges=3, custom=True)
eff("heft", "flask", 3, ["goat_horn", "frostspine"], "Heft flask", "Knocks foes into walls, stunning them", seconds=20, charges=3,
    custom=True, attribute=dict(id="minecraft:generic.attack_knockback", amount=0.5, operation="add_value"))
eff("bramble", "flask", 1, ["cactus", "bramble_berries"], "Bramble flask", "Attackers take damage", seconds=20, charges=3, custom=True)
eff("smolder", "flask", 5, ["cinderbloom", "lava_eel_fire_oil"], "Smolder flask", "Nearby enemies catch fire", seconds=15, charges=3, custom=True)

# Draughts (3 to 8 minutes)
D = "draught"
eff("hares_draught", D, 0, ["sunwort", "rabbit_foot"], "Hare's draught", "+25% movement speed", seconds=240,
    attribute=dict(id="minecraft:generic.movement_speed", amount=0.25, operation="add_multiplied_base"))
eff("thistledown_draught", D, 0, ["sunwort", "chicken_feather"], "Thistledown draught", "Slow fall", seconds=300, mob_effect="minecraft:slow_falling")
eff("owl_eye_draught", D, 1, ["nightlace", "glow_berries"], "Owl-eye draught", "Night vision", seconds=480, mob_effect="minecraft:night_vision")
eff("lantern_draught", D, 1, ["flickerroot", "glow_ink"], "Lantern draught", "You glow, lighting the way", seconds=480, custom=True)
eff("prospectors_draught", D, 1, ["flickerroot", "crater_beetle_shell"], "Prospector's draught", "Vein sense reaches 20 blocks and shows through stone", seconds=240, custom=True)
eff("trackers_draught", D, 2, ["nightlace", "blind_cave_fish_eye"], "Tracker's draught", "Shows creatures nearby, with their bestiary stage", seconds=240, custom=True)
eff("wary_draught", D, 2, ["gravebell", "starmoss"], "Wary draught", "Traps, gas pockets and unstable ground glow", seconds=300, custom=True)
eff("quarry_draught", D, 1, ["flickerroot", "quicklime"], "Quarry draught", "+25% digging speed", seconds=300,
    attribute=dict(id="minecraft:player.block_break_speed", amount=0.25, operation="add_multiplied_base"))
eff("masons_draught", D, 1, ["sunwort", "bone_ash"], "Mason's draught", "Longer reach and faster block placement", seconds=300,
    attribute=dict(id="minecraft:player.block_interaction_range", amount=1.0, operation="add_value"))
eff("kelp_draught", D, 0, ["rainleaf", "kelp"], "Kelp draught", "Breathe underwater", seconds=300, mob_effect="minecraft:water_breathing")
eff("otter_draught", D, 1, ["rainleaf", "salmon_roe"], "Otter draught", "Swim fast", seconds=300, mob_effect="minecraft:dolphins_grace")
eff("striders_draught", D, 2, ["rainleaf", "eel_slime"], "Strider's draught", "Walk on water", seconds=240, custom=True)
eff("ember_hide_draught", D, 4, ["cinderbloom", "steam_toad_oil"], "Ember-hide draught", "Lava and fire immunity; adds to heat resistance", seconds=240, mob_effect="minecraft:fire_resistance")
eff("hearthblood_draught", D, 1, ["frostspine", "polar_bear_fat"], "Hearthblood draught", "Resistance to cold; adds to cold resistance", seconds=480, custom=True)
eff("tensile_draught", D, 10, ["tensium_reagent", "cogvine"], "Tensile draught", "Flip your gravity at will", seconds=180, custom=True, far="tensium")
eff("veil_draught", D, 3, ["gravebell", "glow_ink"], "Veil draught", "Invisible to most creatures; armour still shows", seconds=180, mob_effect="minecraft:invisibility")
eff("anglers_draught", D, 0, ["rainleaf", "earthworm"], "Angler's draught", "+15 fishing power", seconds=480, custom=True)
eff("sounding_draught", D, 2, ["nightlace", "salmon_roe"], "Sounding draught", "See what's on the hook before you reel it in", seconds=480, custom=True)
eff("wreckers_draught", D, 3, ["rainleaf", "pearl"], "Wrecker's draught", "More crates", seconds=480, custom=True)
eff("lure_draught", D, 2, ["gravebell", "raw_meat"], "Lure draught", "More creatures spawn near you", seconds=240, custom=True)
eff("hush_draught", D, 1, ["meadowsweet", "frostspine"], "Hush draught", "Fewer creatures spawn near you", seconds=480, custom=True)
eff("magnet_draught", D, 1, ["flickerroot", "magnetite_dust"], "Magnet draught", "Pick up items from farther away", seconds=300, custom=True)
eff("fortune_draught_1", D, 3, ["pearl", "truffle"], "Fortune draught I", "Raises luck", seconds=300, mob_effect="minecraft:luck")
eff("fortune_draught_2", D, 5, ["pearl", "truffle"], "Fortune draught II", "Raises luck", seconds=300, mob_effect="minecraft:luck", amplifier_bonus=1, scale=1.5)
eff("fortune_draught_3", D, 8, ["pearl", "four_leaf_clover"], "Fortune draught III", "Raises luck", seconds=300, mob_effect="minecraft:luck", amplifier_bonus=2, far="prismium")
eff("survey_draught", D, 2, ["gravebell", "lichen"], "Survey draught", "Shows biome borders, Dissonance spread and climate", seconds=300, custom=True)
eff("homing_draught", D, 9, ["nullium_reagent", "sunwort"], "Homing draught", "Returns you to your home's bed", instant="homing", far="nullium")
eff("scatter_draught", D, 9, ["nullium_reagent", "flickerroot"], "Scatter draught", "Teleports you to a random nearby surface", instant="scatter", far="nullium")
eff("tether_draught", D, 9, ["nullium_reagent", "chime_lily"], "Tether draught", "Teleports you to a member of your group", instant="tether", far="nullium")
eff("round_trip_draught", D, 10, ["nullium_reagent", "resonium_reagent"], "Round-trip draught", "Home, then a rift back to where you drank it", instant="round_trip", far="nullium")
eff("fondness_draught", D, 1, ["meadowsweet", "honey"], "Fondness draught", "Animals nearby want to breed", instant="fondness")
eff("musk_draught", D, 2, ["pitcher_plant_fluid", "goat_milk"], "Musk draught", "Creatures target you first", seconds=180, custom=True)

# Coatings (oil base)
C = "coating"
eff("fire_oil", C, 4, ["lava_eel_fire_oil", "cinderbloom"], "Fire oil", "Hits set targets alight", hits=20, on_hit=dict(ignite=4))
eff("bane_oil", C, 1, ["scorpion_venom", "copperleaf"], "Bane oil", "Hits poison", hits=20, on_hit=dict(mob_effect="minecraft:poison", seconds=5))
eff("black_bane", C, 6, ["scorpion_venom", "mercury"], "Black bane", "Strong poison that stops regeneration", hits=20,
    on_hit=dict(mob_effect="minecraft:wither", seconds=5))
eff("dissonant_pitch", C, 5, ["gravebell", "shardglass_dust"], "Dissonant pitch", "Hits burn with sour Resonance", hits=20,
    on_hit=dict(mob_effect="minecraft:wither", seconds=3, ignite=2))
eff("rot_oil", C, 5, ["pitcher_plant_fluid", "arsenic"], "Rot oil", "Hits weaken the target (Weakness)", hits=20,
    on_hit=dict(mob_effect="minecraft:weakness", seconds=6))
eff("gilt_oil", C, 3, ["gold_dust", "pearl"], "Gilt oil", "Kills drop more beads", hits=30, on_hit=dict(custom=True))
eff("static_oil", C, 10, ["fulgurium_reagent", "copperleaf"], "Static oil", "Hits confuse", hits=15,
    on_hit=dict(mob_effect="minecraft:slowness", seconds=3), element="fulgurium")
eff("festival_oil", C, 1, ["dyes", "sugar"], "Festival oil", "Hits burst into confetti", hits=40, on_hit=dict(confetti=True))

WAVE1 = set(E)  # the first roster: its nodes stay where players learned them; only later waves are nudged
alchemy_more.add(eff, ING)
SETTLED = set(E)  # every node placed before the Hexalia wave keeps its spot; that wave settles around them
alchemy_hexalia.add(eff, ING, set(E))
HEXALIA = set(E)  # the Hexalia wave keeps its spots too; the reagent wave (#2190) settles around it
alchemy_reagents.add(eff, ING, set(E))
REAGENTS = set(E)  # the reagent wave keeps its spots too; the organ wave (#1473) settles around it
alchemy_organs.add(eff, ING, set(E))
ORGANS = set(E)  # the organ wave keeps its spots too; First Aid's medicines (#1796) settle around it
alchemy_more.medicines(eff)
alchemy_more.afflictions(eff)  # holy water (#3060) settles after the medicines
# Keep learned routes fixed. Field remedies settle around all earlier waves.
ESTABLISHED = set(E)
# Clay reach 6.5. Raw yarrow and both other herbs fully ground land within this field alone.
eff("fever_tonic", D, 0, ["yarrow", "meadowsweet", "chime_lily"], "Fever tonic",
    "Cures infection and pauses infection buildup in open wounds for 5 minutes",
    instant="cure_infection", seconds=300, custom=True, at=(-2.65, 5.65))
BASES = alchemy_more.BASES

# ---------------------------------------------------------------- positions (in 3D; alchemy_place.py)
CURDLES = {
    "water": [(-5, -5, 1.4), (-2.5, -7.5, 1.1), (-7.5, -2.5, 1.1)],
    "tincture_extra": [(-10, -10, 1.8), (-12, -4.5, 1.4), (-4.5, -12, 1.4), (-1.5, -13.5, 1.0)],
    "oil": [(-4, -6, 1.3), (-7, -3, 1.2), (3, -8, 1.0)],
    "resonant_extra": [(-17.5, -1, 1.6), (-1, -17.5, 1.6)],
}
# Rehomed by theme (Ian, 1 Dec 2026, "redistribute potions better"): the sea's brews on brine.
HOME = {"striders_draught": "brine", "sounding_draught": "brine", "wreckers_draught": "brine"}
for _i, _b in HOME.items():
    E[_i]["base"] = _b
BASE_ACT = {"water": 0, "tincture": 3, "oil": 2, "resonant": 7, **{b: v["act"] for b, v in BASES.items()}}


def map_of(i):
    e = E[i]
    if "base" in e:
        return e["base"]
    if e["kind"] == "coating":
        return "oil"
    if "far" in e:
        return "resonant"
    # a brew lives on a base open by its act: tincture opens at Act 3, so Act 0-2 draughts and flasks are water's
    if e["act"] < BASE_ACT["tincture"]:
        return "water"
    return "tincture"


def plan_end(i):
    """Where an ingredient takes the marker across the plan, fully ground (reagents walk only up or down)."""
    return (0.0, 0.0) if i in RISE and not i.endswith("_reagent") else end(i)


def ideal_xy(i):
    e = E[i]
    if "at" in e:  # placed by hand (Ruddle sits deep in the curdle field)
        return tuple(e["at"])
    herbs = [k for k in e["keys"][:2] if k not in RISE]
    x = sum(plan_end(k)[0] for k in herbs)
    y = sum(plan_end(k)[1] for k in herbs)
    if "far" in e:  # where the element's reagent carries the brew, offset by the secondary herb
        rx, ry = end(e["far"] + "_reagent")
        return (rx + x * 0.6, ry + y * 0.6)
    k = e.get("scale", BASES[e["base"]]["scale"] if e.get("base") in BASES else 1.0)
    x, y = x * k, y * k
    lim = LIMIT[map_of(i)] - 0.5 if map_of(i) in LIMIT else 99
    d = math.hypot(x, y)
    return (x * lim / d, y * lim / d) if d > lim else (x, y)


def key_reagents(i):
    e = E[i]
    out = [k for k in e["keys"] if rise(k)]
    el = e.get("far") or e.get("element")
    if el and el + "_reagent" not in out:
        out.append(el + "_reagent")
    return out


def depths(i):
    """The (z, reagents) a node may sit at: its keys' reagents if it has any; on the surface for an Act 0 brew; else one
    reagent from the palette, the brew's side first (north half rises, south sinks), deeper the further its act runs
    past its base's."""
    e = E[i]
    own = key_reagents(i)
    if own or "at" in e:
        return [(round(sum(rise(k) for k in own), 2), own)]
    if e["act"] == 0:
        return [(0.0, [])]
    tier = e["act"] - BASE_ACT[map_of(i)]
    target = min(MAP_DEPTH[map_of(i)] - 1, 1.5 + 0.75 * max(0, tier))
    sign = 1 if ideal_xy(i)[1] >= 0 else -1
    room = MAP_DEPTH[map_of(i)]
    return [(z, r) for z, r in alchemy_place.depth_choices(target, sign, PALETTE, e["act"]) if abs(z) <= room]


LIMIT = {"water": 9.0, "tincture": 14.8, "oil": 11.0, **{b: v["radius"] - 1.0 for b, v in BASES.items()}}
MAP_DEPTH = {"water": 5, "tincture": 8, "oil": 6, "resonant": 8, **{b: v["radius"] / 2 for b, v in BASES.items()}}
# Auto-assigned depth reagents: those that walk only up or down, and the act each is first made (the ledger).
REAGENT_ACT = {
    "bone_ash": 0, "quicklime": 0, "magnetite_dust": 0, "iodine": 2, "mercury": 2, "silver_dust": 2, "gold_dust": 2,
    "arsenic": 2, "shardglass_dust": 4, "prismium_reagent": 7, "pyrrhium_reagent": 7, "fulgurium_reagent": 7,
    "resonium_reagent": 7, "tensium_reagent": 7, "nullium_reagent": 7,
    "charcoal": 0, "sulfur": 0, "potash": 0, "green_vitriol": 0, "phosphorus": 2, "litharge": 2, "verdigris": 3, "firework_star": 1,
}
PALETTE = {r: (RISE[r], a) for r, a in REAGENT_ACT.items() if r in RISE and not r.endswith("_reagent")}


def fits(i, p):
    m = map_of(i)
    d = math.hypot(p[0], p[1])
    if m in LIMIT and d > LIMIT[m]:
        return False
    if "far" in E[i]:
        lo, hi = FAR[E[i]["far"]]
        b = math.degrees(math.atan2(p[0], p[1])) % 360
        if not (17.5 <= d <= 22.5) or not ((lo + 3 <= b < hi - 3) if lo < hi else (b >= lo + 3 or b < hi - 3)):
            return False
    room = 0.3 if "at" in E[i] else alchemy_place.CURDLE_ROOM
    return all(math.dist(p, (c[0], c[1], c[3] if len(c) > 3 else 0)) >= c[2] + room for c in curdles_for(m))


def curdles_for(m):
    if m in BASES:
        return BASES[m]["curdles"]
    if m == "oil":
        return CURDLES["oil"]
    return CURDLES["water"] + CURDLES["tincture_extra"] + CURDLES["resonant_extra"]


pos, chosen = {}, {}
order = sorted(E, key=lambda i: (i not in ESTABLISHED, i not in SETTLED, i not in HEXALIA, i not in REAGENTS, i not in ORGANS, E[i]["act"], list(E).index(i)))
groups = {"inner": [i for i in order if map_of(i) in ("water", "tincture", "resonant")],
          "oil": [i for i in order if map_of(i) == "oil"], **{b: [i for i in order if map_of(i) == b] for b in BASES}}
for ids in groups.values():
    placed = {}
    chosen.update(alchemy_place.settle(ids, {i: ideal_xy(i) for i in ids}, {i: depths(i) for i in ids}, fits, placed))
    pos.update(placed)


def keys_of(i):
    """The ideal recipe: the brew's keys, the depth reagent chosen for it (if its keys hold none), then any core
    ingredient that carries the brew the last step to where it settled (nudge)."""
    out = E[i]["keys"] + [r for r in chosen[i] if r not in E[i]["keys"]]
    return out + [c for c in nudge.get(i, []) if c not in out]


def depth(i):
    return round(pos[i][2], 2)


def check_depths():
    """Every node's depth fits every map it is on: the marker's depth clamps to half the inner radius (#1219)."""
    on = {"water": ("water", "tincture", "resonant"), "tincture": ("tincture", "resonant")}
    for i in E:
        m = map_of(i)
        for b in on.get(m, (m,)):
            assert abs(depth(i)) <= MAP_DEPTH[b], (i, b, depth(i), "deeper than the map's range")


check_depths()
FIELD, FAR_FIELD = 1.5, 1.8  # a node's field radius (each node keeps a core MIN_SEP / 2 wide where it brews alone)
coat_ids = [i for i in E if map_of(i) == "oil"]
extra_ids = {b: [i for i in E if map_of(i) == b] for b in BASES}


def node_json(i, radius):
    e = E[i]
    n = dict(id=i, kind=e["kind"], x=round(pos[i][0], 2), y=round(pos[i][1], 2), z=depth(i), radius=radius,
             xp=6 + 3 * e["act"])
    el = e.get("far") or e.get("element")
    if el:
        n["element"] = el
    return n


def write(path, obj):
    full = os.path.join(DATA, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def curd(lst):
    """Curdles as (x, y, radius) on the surface, or (x, y, radius, z) above or below it: spheres any brew spoils in."""
    return [dict(x=c[0], y=c[1], z=c[3] if len(c) > 3 else 0, radius=c[2]) for c in lst]


water = [i for i in E if map_of(i) == "water"]
tinct = water + [i for i in E if map_of(i) == "tincture"]
reson = tinct + [i for i in E if map_of(i) == "resonant"]
write("alchemy_maps/water.json", dict(
    _comment="Water base (Act 0): basic draughts and the first life flask. Generated by gen_alchemy.py; positions follow the key ingredients' paths.",
    base="water", act=0, inner_radius=10, outer_radius=10, fill=["minecraft:water_bucket"],
    nodes=[node_json(i, FIELD) for i in water], curdles=curd(CURDLES["water"]), far_regions=[]))
write("alchemy_maps/tincture.json", dict(
    _comment="Tincture base (Act 3, Diesel Generators' ethanol, fermented in a Create basin; the still stays cut, #762, #1082): most draughts and the flask properties.",
    base="tincture", act=3, inner_radius=16, outer_radius=16, fill=["#exile_core:alchemy_bases/tincture"],
    nodes=[node_json(i, FIELD) for i in tinct],
    curdles=curd(CURDLES["water"] + CURDLES["tincture_extra"]), far_regions=[]))
write("alchemy_maps/oil.json", dict(
    _comment="Oil base (Act 2, Diesel Generators' plant oil, pressed from seeds): coatings only.",
    base="oil", act=2, inner_radius=12, outer_radius=12, fill=["#exile_core:alchemy_bases/oil"],
    nodes=[node_json(i, FIELD) for i in coat_ids], curdles=curd(CURDLES["oil"]), far_regions=[]))
write("alchemy_maps/resonant.json", dict(
    _comment="Resonant base (Act 7, Liquid Resonance: water charged with Resonium): the outer ring opens six far regions, one per fantasy element.",
    base="resonant", act=7, inner_radius=16, outer_radius=24, fill=["#exile_core:alchemy_bases/resonant"],
    nodes=[node_json(i, FAR_FIELD if map_of(i) == "resonant" else FIELD) for i in reson],
    curdles=curd(CURDLES["water"] + CURDLES["tincture_extra"] + CURDLES["resonant_extra"]),
    far_regions=[dict(element=k, **{"from": v[0], "to": v[1]}) for k, v in FAR.items()]))
for b, v in BASES.items():
    write(f"alchemy_maps/{b}.json", dict(
        _comment=v["comment"] + " Generated by gen_alchemy.py (alchemy_more.py).",
        base=b, act=v["act"], inner_radius=v["radius"], outer_radius=v["radius"], fill=[v["fill"]],
        nodes=[node_json(i, FIELD) for i in extra_ids[b]], curdles=curd(v["curdles"]), far_regions=[]))

def written_pots():
    """The maps as written, as alchemy_place sees them."""
    pots = {}
    for b in ["water", "tincture", "oil", "resonant", *BASES]:
        with open(os.path.join(DATA, f"alchemy_maps/{b}.json")) as f:
            m = json.load(f)
        nodes = {n["id"]: ((n["x"], n["y"], n["z"]), n["radius"]) for n in m["nodes"]}
        pots[b] = alchemy_place.Pot(m["outer_radius"], m["inner_radius"] / 2, nodes,
                                    [(c["x"], c["y"], c["z"], c["radius"]) for c in m["curdles"]])
    return pots


def route_check():
    """Three roads to every node (alchemy_place.check): its ideal recipe, a creative one without its herb keys, and
    other reagents for a raised or sunk node. Run on the maps as written."""
    return alchemy_place.check(written_pots(), {i: map_of(i) for i in E}, {i: keys_of(i) for i in E}, LEGS,
                               REAGENT_ACT, {i: E[i]["act"] for i in E})


# A brew nudged off its ideal point by its neighbours may sit out of its own keys' reach: its ideal recipe then takes
# the one core ingredient (or two) that carries it the rest of the way.
CORE = ["grain", "apple", "sugar", "red_cap", "rotten_flesh", "wood_ash", "coal", "egg", "bone_ash", "magnetite_dust"]
LEGS = {i: alchemy_place.legs3(roster_path(i)) for i in ING}
nudge = {}
_pots = written_pots()
for i in E:
    pot = _pots[map_of(i)]
    if alchemy_place.route(pot, i, keys_of(i), LEGS) is not None:
        continue
    tries = [[c] for c in CORE] + [[c, d] for c in CORE for d in CORE if c < d]
    best = None
    for t in tries:
        used = alchemy_place.route(pot, i, list(dict.fromkeys(keys_of(i) + t)), LEGS)
        if used is not None and (best is None or len(used) < best[0]):
            best = (len(used), t)
    assert best, ("no core ingredient brings", i, "home")
    nudge[i] = best[1]

ings = {}
for i, (items, legs, el, name) in ING.items():
    if i in alchemy_reagents.SIDE or i in alchemy_organs.INGREDIENTS:  # defined by its own side file
        continue
    o = dict(items=items, path=roster_path(i))
    if el:
        o["element"] = el
    ings[i] = o
write("alchemy_ingredients/roster.json", dict(
    _comment="Alchemy tab ingredients. Chemical reagents are the Chemist's lab's ChemLib products (#1127; iodine and white arsenic come from the retort at Act 2); herb and critter items are the pack's own species (#3030); the few still vanilla stand-ins are listed in gen_alchemy.py. Path legs are [east, north] map units, fully ground; a third component rises (+) or sinks (-) the brew (#1219): reagents walk only vertically.",
    ingredients=ings,
    salts={
        "sea_salt": dict(items=["exile_core:sea_salt", "chemlib:sodium_chloride_dust"], degrees=15),
        "rock_salt": dict(items=["exile_core:rock_salt"], degrees=-15),
        "saltpeter": dict(items=["#c:dusts/saltpeter"], degrees=45),
        "alum": dict(items=["exile_core:alum"], degrees=-45),
    }))

write(alchemy_organs.SIDE_FILE, dict(_comment=alchemy_organs.COMMENT, ingredients={
    i: dict(items=ING[i][0], path=roster_path(i)) for i in alchemy_organs.INGREDIENTS}))

effects = {}
for i, e in E.items():
    o = {k: v for k, v in e.items() if k not in ("keys", "name", "desc", "scale", "far", "element", "act", "base", "at")}
    o["act"] = e["act"]
    o["ingredients"] = keys_of(i)
    effects[i] = o
# Every reagent the lab makes by Act 2 keys at least one brew (#2190, README rule 11: every material has its role).
_used = {k for i in E for k in keys_of(i)}
_idle = sorted(r for r, a in REAGENT_ACT.items() if a <= 2 and r not in _used)
assert not _idle, ("Act 0-2 reagents no brew uses", _idle)
effects["sludge"] = dict(kind="draught", act=0, sludge=True, ingredients=[])
write("alchemy_effects/roster.json", dict(
    _comment="Alchemy tab roster: what each brewed effect does. mob_effect and attribute effects work now; custom effects are recorded on the player for their own system to read (see AlchemyEffects.level).",
    effects=effects))

write("alchemy_finishes/roster.json", dict(
    _comment="Finishing ingredients at the Alchemy bench (finishing rack). Quick is the lab's quicksilver (#1127); the rest are placeholders until the chemistry thread adds beeswax, black powder and the rest.",
    finishes={
        "sealed": ["minecraft:honeycomb"],
        "concentrated": ["minecraft:glowstone_dust"],
        "splash": ["minecraft:gunpowder"],
        "lingering": ["minecraft:dragon_breath"],
        "stabilised": ["exile_core:alum"],
        "quick": ["chemlib:mercury"],
        "deep": ["exile_core:flask_body"],
        "tacky": ["minecraft:slime_ball"],
        "resonant": ["minecraft:amethyst_shard"],
        "gilded": ["exile_core:gilt"],
    }))

# lang
lang = {}
for i, e in E.items():
    lang["exile_core.alchemy.effect." + i] = e["name"]
    lang["exile_core.alchemy.effect." + i + ".desc"] = e["desc"]
lang["exile_core.alchemy.effect.sludge"] = "Sludge"
lang["exile_core.alchemy.effect.sludge.desc"] = "One random effect, good or bad"
for i, (_, _, _, name) in ING.items():
    lang["exile_core.alchemy.ingredient." + i] = name


def merge_lang(path, keys):
    """Writes keys into the lang file at path: existing keys change in place, new ones go after the last key of their
    family (effect or ingredient), so the file's order holds and nothing else in it moves (#1111)."""
    with open(path, encoding="utf-8") as f:
        cur = json.load(f)
    fresh = {k: v for k, v in keys.items() if k not in cur}
    cur.update({k: v for k, v in keys.items() if k in cur})
    family = lambda k: k.removesuffix(".desc").rpartition(".")[0]  # noqa: E731
    anchors = {}
    for k in cur:
        anchors[family(k)] = k
    after = {}
    for k, v in fresh.items():
        after.setdefault(anchors.get(family(k)), []).append((k, v))
    out = {}
    for k, v in cur.items():
        out[k] = v
        out.update(after.pop(k, []))
    for rest in after.values():
        out.update(rest)
    with open(path, "w", encoding="utf-8") as f:
        f.write(json.dumps(out, indent=2, ensure_ascii=False) + "\n")


# argv[2]: a separate lang file to write; omitted, the keys merge into the mod's en_us.json
if len(sys.argv) > 2:
    with open(sys.argv[2], "w") as f:
        json.dump(lang, f, indent=2)
else:
    merge_lang(os.path.join(OUT, "assets/exile_core/lang/en_us.json"), lang)

print(len(E), "effects;", len(ING), "ingredients;", len(water), "water,", len(tinct), "tincture,", len(reson), "resonant,", len(coat_ids), "oil,",
      ", ".join(f"{len(v)} {b}" for b, v in extra_ids.items()), "nodes")


fails = route_check()
for f in fails:
    print("no road:", *f)
print(len(fails), "roads missing")
