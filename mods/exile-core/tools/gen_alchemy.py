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

OUT = sys.argv[1]  # mods/exile-core/src/main/resources
DATA = os.path.join(OUT, "data/exile_core/exile")

# ---------------------------------------------------------------- ingredients
# id: (items, legs, element, display name); items are vanilla placeholders unless the pack has its own
ING = {
    # keystone herbs
    "sunwort": (["exile_core:sunwort_bloom"], [(0, 3), (1.5, 0.5)], None, "Sunwort"),
    "nightlace": (["exile_core:nightlace_bloom"], [(2.5, 0), (0.8, 0.8), (-0.3, 1.0)], None, "Nightlace"),
    "flickerroot": (["exile_core:flickerroot_bloom"], [(1, 0.7), (1, -1.4), (1, 1.4), (1, -0.7)], None, "Flickerroot"),
    "rainleaf": (["exile_core:rainleaf_bloom"], [(0, 5)], None, "Rainleaf"),
    "frostspine": (["exile_core:frostspine_bloom"], [(0, 3), (0.7, -0.5), (0.3, -1)], None, "Frostspine"),
    "gravebell": (["exile_core:gravebell_bloom"], [(0, -2.5), (-2, 0)], None, "Gravebell"),
    "cinderbloom": (["exile_core:cinderbloom_bloom"], [(-3, 0)], None, "Cinderbloom"),
    "yarrow": (["minecraft:oxeye_daisy"], [(0, 2), (0.3, 0.5)], None, "Yarrow"),
    "meadowsweet": (["minecraft:lily_of_the_valley"], [(0, 1.5), (-0.8, 0.3)], None, "Meadowsweet"),
    # movement and the body
    "rabbit_foot": (["minecraft:rabbit_foot"], [(2, 0.5)], None, "Rabbit foot"),
    "chicken_feather": (["minecraft:feather"], [(0.5, 1.5)], None, "Chicken feather"),
    "cactus": (["minecraft:cactus"], [(1, -1)], None, "Cactus"),
    "deer_sinew": (["alexsmobs:elastic_tendon", "minecraft:leather"], [(1.5, -0.5), (0.5, 0.5)], None, "Deer sinew"),
    "cogvine": (["minecraft:twisting_vines"], [(-1, 1), (-1, 1)], None, "Cogvine"),
    "steam_toad_oil": (["minecraft:pearlescent_froglight"], [(-1.5, 1)], None, "Steam toad oil"),
    # senses and light
    "glow_berries": (["minecraft:glow_berries"], [(1, 1)], None, "Glow berries"),
    "glow_ink": (["minecraft:glow_ink_sac"], [(1.5, -1)], None, "Glow ink"),
    "starmoss": (["minecraft:moss_carpet"], [(0.5, 2), (0.5, 0)], None, "Starmoss"),
    "blind_cave_fish_eye": (["minecraft:tropical_fish"], [(2, -1)], None, "Blind cave fish eye"),
    # water and air
    "kelp": (["minecraft:kelp", "minecraft:dried_kelp"], [(-1, 2)], None, "Kelp"),
    "salmon_roe": (["minecraft:salmon"], [(1.5, 1.5)], None, "Salmon roe"),
    "eel_slime": (["spawn:mucus", "minecraft:slime_ball"], [(-1, 1.5), (-0.5, 0)], None, "Eel slime"),
    # fire and cold
    "ember_pepper": (["minecraft:nether_wart"], [(2, -0.5), (-0.5, -0.5)], None, "Ember pepper"),
    "lava_eel_fire_oil": (["minecraft:magma_cream"], [(-2, -0.5)], None, "Lava eel fire oil"),
    "blaze_powder": (["minecraft:blaze_powder"], [(-1.5, -1.5)], None, "Blaze powder"),
    "polar_bear_fat": (["naturalist:fat", "minecraft:snowball"], [(-1.5, 1.5)], None, "Polar bear fat"),
    "lichen": (["minecraft:hanging_roots"], [(-0.5, -1.5)], None, "Lichen"),
    # poisons
    "scorpion_venom": (["naturalist:scorpion_poison_gland", "minecraft:spider_eye"], [(0, -2), (0.5, -0.5)], None, "Scorpion venom"),
    "pitcher_plant_fluid": (["minecraft:pitcher_plant"], [(-1, -1.5)], None, "Pitcher plant fluid"),
    "copperleaf": (["minecraft:small_dripleaf"], [(0.5, -1.5)], None, "Copperleaf"),
    "mercury": (["chemlib:mercury"], [(-2, -1)], None, "Mercury"),  # quicksilver from the lab's retort (#1127)
    "arsenic": (["minecraft:poisonous_potato"], [(0, -2.5)], None, "Arsenic"),  # stand-in until its Act 5 ore
    # mind and luck
    "truffle": (["minecraft:brown_mushroom"], [(1, 2), (0, 0.5)], None, "Truffle"),
    "pearl": (["minecraft:prismarine_crystals"], [(-0.5, 1.5), (0.5, 0.5)], None, "Pearl"),
    "chime_lily": (["minecraft:allium"], [(-1.5, 2)], None, "Chime lily"),
    "sculk_bloom": (["minecraft:sculk"], [(-2, -2)], None, "Sculk bloom"),
    "coffee_beans": (["minecraft:cocoa_beans"], [(2.5, 0)], None, "Coffee beans"),
    # earth and building
    "bone_ash": (["chemlib:hydroxylapatite"], [(-0.5, 1)], None, "Bone ash"),  # calcium's salt: restorative
    "quicklime": (["chemlib:calcium_oxide_dust"], [(0.5, -1), (0.5, 0)], None, "Quicklime"),
    "crater_beetle_shell": (["minecraft:flint"], [(1, -1.5)], None, "Crater beetle shell"),
    "armadillo_scute": (["minecraft:armadillo_scute"], [(0.5, -0.5), (0, -1)], None, "Armadillo scute"),
    # others named by the roster
    "honey": (["minecraft:honey_bottle", "minecraft:honeycomb"], [(0, 1.5)], None, "Honey"),
    "goat_horn": (["minecraft:goat_horn"], [(-1, -1)], None, "Goat horn"),
    "reed": (["minecraft:sugar_cane"], [(-1, 0.5)], None, "Reed"),
    "bramble_berries": (["minecraft:sweet_berries"], [(1, 1.5)], None, "Bramble berries"),
    "earthworm": (["minecraft:wheat_seeds"], [(0.5, -0.5)], None, "Earthworm"),
    "raw_meat": (["naturalist:venison", "naturalist:bushmeat", "naturalist:mammoth_meat", "alexsmobs:kangaroo_meat", "alexsmobs:moose_ribs", "minecraft:beef", "minecraft:porkchop", "minecraft:mutton"], [(1, -1)], None, "Raw meat"),
    "goat_milk": (["minecraft:milk_bucket"], [(0, 1)], None, "Goat milk"),
    "magnetite_dust": (["chemlib:iron_oxide_dust"], [(1, 0.5)], None, "Magnetite dust"),  # black iron oxide (#1127)
    "four_leaf_clover": (["minecraft:torchflower"], [(0, 2), (1, 0)], None, "Four-leaf clover"),
    "gold_dust": (["minecraft:gold_nugget"], [(1, 0)], None, "Gold dust"),
    "dyes": (["#c:dyes"], [(0.5, 0.5)], None, "Dye"),
    "sugar": (["minecraft:sugar"], [(1.5, 0)], None, "Sugar"),
    "shardglass_dust": (["minecraft:echo_shard"], [(-1, -2)], None, "Shardglass dust"),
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
}

# Far regions of the resonant base's outer ring: element -> (from bearing, to bearing). Bearings clockwise from north.
FAR = {
    "resonium": (330, 30), "fulgurium": (30, 90), "tensium": (90, 150),
    "nullium": (150, 210), "pyrrhium": (210, 270), "prismium": (270, 330),
}
REAGENT_ITEMS = {
    "resonium": "minecraft:amethyst_shard", "fulgurium": "minecraft:lightning_rod", "tensium": "minecraft:breeze_rod",
    "nullium": "minecraft:ender_pearl", "pyrrhium": "minecraft:fire_charge", "prismium": "minecraft:prismarine_shard",
}


def centre_bearing(el):
    a, b = FAR[el]
    if b < a:
        b += 360
    return ((a + b) / 2) % 360


def polar(bearing, r):
    t = math.radians(bearing)
    return (r * math.sin(t), r * math.cos(t))


for el in FAR:
    bx, by = polar(centre_bearing(el), 9)
    ING[el + "_reagent"] = ([REAGENT_ITEMS[el]], [(round(bx, 3), round(by, 3))] * 2, el, el.capitalize() + " reagent")

ING["prismium_dust"] = (["minecraft:prismarine_shard"], [(-0.5, 1.0)], None, "Prismium dust")
# prismium dust shares the prismium reagent's placeholder item; keep it data-only until the chemistry thread lands
del ING["prismium_dust"]


# ---------------------------------------------------------------- depth (#1219)
# Reagents walk only vertically (map units, fully ground; + rises into the steam, - sinks into the sediment). Chemical
# reagents follow density: light ash and lime lift the brew, metals and their salts sink it. Sky elements rise; binding
# and void elements sink.
RISE = {
    "resonium_reagent": 7.0, "fulgurium_reagent": 6.0, "pyrrhium_reagent": 5.0, "prismium_reagent": 4.0,
    "shardglass_dust": 3.0, "quicklime": 2.5, "bone_ash": 1.5,
    "magnetite_dust": -2.5, "arsenic": -3.0, "silver_dust": -3.5, "mercury": -4.5, "gold_dust": -5.0,
    "tensium_reagent": -5.0, "nullium_reagent": -7.0,
}
# The Chemist's element salts (#1127) keep their heading toward their property and take a vertical leg by the same rule
# (design-calls-sweep-1130.md): carbon, phosphorus and the light alkalis rise; iron, copper and lead salts sink.
SALT_RISE = {
    "charcoal": 2.0, "phosphorus": 3.0, "potash": 1.0, "sulfur": 1.0,
    "green_vitriol": -1.5, "verdigris": -2.0, "litharge": -4.0,
}


def roster_path(i):
    """The ingredient's path as the roster writes it: [east, north] on the plan, [east, north, up] when it rises."""
    if i in RISE:
        return [[0, 0, RISE[i]]]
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
eff("iron", "flask", 1, ["quicklime", "armadillo_scute"], "Iron flask", "+armour", seconds=20, charges=3,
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
eff("gilt_oil", C, 3, ["gold_dust", "pearl"], "Gilt oil", "Kills drop more coin", hits=30, on_hit=dict(custom=True))
eff("static_oil", C, 10, ["fulgurium_reagent", "copperleaf"], "Static oil", "Hits confuse", hits=15,
    on_hit=dict(mob_effect="minecraft:slowness", seconds=3), element="fulgurium")
eff("festival_oil", C, 1, ["dyes", "sugar"], "Festival oil", "Hits burst into confetti", hits=40, on_hit=dict(confetti=True))

WAVE1 = set(E)  # the first roster: its nodes stay where players learned them; only later waves are nudged
alchemy_more.add(eff, ING)
BASES = alchemy_more.BASES

# ---------------------------------------------------------------- positions
pos = {}
for i, e in E.items():
    a, b = e["keys"][:2]  # position from the first two keys; a third (fallen star) only joins the recipe
    ax, ay = end(a)
    bx, by = end(b)
    x, y = ax + bx, ay + by
    if "far" in e:
        # Out in the element's far region, offset by the secondary ingredient.
        rx, ry = polar(centre_bearing(e["far"]), 19.5)
        x, y = rx + bx * 0.6, ry + by * 0.6
    k = e.get("scale", BASES[e["base"]]["scale"] if "base" in e else 1.0)
    if "at" in e:  # placed by hand (Ruddle sits deep in the curdle field)
        x, y, k = e["at"][0], e["at"][1], 1.0
    pos[i] = [x * k, y * k]

CURDLES = {
    "water": [(-5, -5, 1.4), (-2.5, -7.5, 1.1), (-7.5, -2.5, 1.1)],
    "tincture_extra": [(-10, -10, 1.8), (-12, -4.5, 1.4), (-4.5, -12, 1.4), (-1.5, -13.5, 1.0)],
    "oil": [(-4, -6, 1.3), (-7, -3, 1.2), (3, -8, 1.0)],
    "resonant_extra": [(-17.5, -1, 1.6), (-1, -17.5, 1.6)],
}


def map_of(i):
    e = E[i]
    if "base" in e:
        return e["base"]
    if e["kind"] == "coating":
        return "oil"
    if "far" in e:
        return "resonant"
    if e["kind"] == "draught" and e["act"] <= 1 or i == "life_flask_1":
        return "water"
    return "tincture"


def reagents(i):
    """The ingredients a brew must hold for node i to catch it: its keys that rise or sink, and its far element's."""
    e = E[i]
    out = {k for k in e["keys"] if rise(k)}
    el = e.get("far") or e.get("element")
    if el:
        out.add(el + "_reagent")
    return sorted(out)


def depth(i):
    """Node i's depth: what its reagents add up to, fully ground."""
    return round(sum(rise(k) for k in reagents(i)), 2)


LIMIT = {"water": 9.0, "tincture": 14.8, "oil": 11.0, **{b: v["radius"] - 1.0 for b, v in BASES.items()}}


def relax(ids, curdles, min_sep=2.1):
    for _ in range(400):
        moved = False
        for a in ids:
            for b in ids:
                if a >= b:
                    continue
                pa, pb = pos[a], pos[b]
                dx, dy = pb[0] - pa[0], pb[1] - pa[1]
                d = math.hypot(dx, dy)
                if d < min_sep:
                    if d < 1e-6:
                        dx, dy, d = 1.0, 0.3, math.hypot(1.0, 0.3)
                    push = (min_sep - d) / 2 + 0.01
                    ux, uy = dx / d, dy / d
                    pa[0] -= ux * push
                    pa[1] -= uy * push
                    pb[0] += ux * push
                    pb[1] += uy * push
                    moved = True
        for a in ids:
            p = pos[a]
            for c in curdles:  # wave 1 settles as it shipped: on the plan
                cx, cy, r = c[:3]
                dx, dy = p[0] - cx, p[1] - cy
                d = math.hypot(dx, dy) or 1e-6
                need = r + 1.3
                if d < need:
                    p[0] = cx + dx / d * need
                    p[1] = cy + dy / d * need
                    moved = True
            m = map_of(a)
            if m in LIMIT:
                d = math.hypot(*p)
                if d > LIMIT[m]:
                    p[0] *= LIMIT[m] / d
                    p[1] *= LIMIT[m] / d
                    moved = True
            else:  # far nodes stay in the outer ring, inside their sector
                d = math.hypot(*p)
                r = min(22.5, max(17.5, d))
                p[0] *= r / d
                p[1] *= r / d
        if not moved:
            break


def fits(i, p, others, curdles, min_sep=2.1, deep=False):
    d = math.hypot(*p)
    m = map_of(i)
    if m in LIMIT and d > LIMIT[m]:
        return False
    if "far" in E[i]:
        lo, hi = FAR[E[i]["far"]]
        b = math.degrees(math.atan2(p[0], p[1])) % 360
        if not (17.5 <= d <= 22.5) or not ((lo + 3 <= b < hi - 3) if lo < hi else (b >= lo + 3 or b < hi - 3)):
            return False
    if not deep:  # as the maps shipped before depth: room from every node and patch on the plan
        if any(math.hypot(p[0] - c[0], p[1] - c[1]) < c[2] + 1.3 for c in curdles):
            return False
        return all(math.hypot(p[0] - pos[j][0], p[1] - pos[j][1]) >= min_sep for j in others)
    # in 3D (#1219): a curdle is a sphere at its own depth, and only nodes keyed to the same reagents need room apart;
    # spheres with different reagents may overlap, since the brew's reagents say which one it is in
    z, keys = depth(i), reagents(i)
    if any(math.dist((p[0], p[1], z), (c[0], c[1], c[3] if len(c) > 3 else 0)) < c[2] + 1.3 for c in curdles):
        return False
    return all(math.hypot(p[0] - pos[j][0], p[1] - pos[j][1]) >= min_sep for j in others if reagents(j) == keys)


def place_new(ids, curdles, pinned=None, deep=False):
    """Later waves: each new node takes the free spot nearest where its ingredients lead, around the pinned ones (wave 1
    by default). Deep (brews added after the map took depth, alchemy_more.DEEP): room is kept only from nodes keyed to
    the same reagents, and from curdles in 3D (#1219); every node placed before keeps its spot."""
    pinned = WAVE1 if pinned is None else pinned
    placed = [i for i in ids if i in pinned]
    for i in ids:
        if i in pinned:
            continue
        x0, y0 = pos[i]
        best = None
        for ring in range(0, 120):
            r = ring * 0.15
            for step in range(max(1, ring * 6)):
                t = 2 * math.pi * step / max(1, ring * 6)
                p = [x0 + r * math.sin(t), y0 + r * math.cos(t)]
                if fits(i, p, placed, curdles, deep=deep):
                    best = p
                    break
            if best:
                break
        assert best, ("no room on the map for", i)
        pos[i] = best
        placed.append(i)


inner_ids = [i for i in E if map_of(i) not in ("oil", *BASES)]
coat_ids = [i for i in E if map_of(i) == "oil"]
# wave 1 settles alone first (so its positions match what shipped), then later waves settle around it, pinned
relax([i for i in inner_ids if i in WAVE1], CURDLES["water"] + CURDLES["tincture_extra"] + CURDLES["resonant_extra"])
relax([i for i in coat_ids if i in WAVE1], CURDLES["oil"])
DEEP = alchemy_more.DEEP


def shallow(ids):
    return [i for i in ids if i not in DEEP]


INNER_CURDLES = CURDLES["water"] + CURDLES["tincture_extra"] + CURDLES["resonant_extra"]
place_new(shallow(inner_ids), INNER_CURDLES)
place_new(shallow(coat_ids), CURDLES["oil"])
extra_ids = {b: [i for i in E if map_of(i) == b] for b in BASES}
for b, ids in extra_ids.items():
    # the base's first roster settles alone; brews added later (alchemy_more.LATE) take free spots around it, pinned
    first = [i for i in ids if i not in alchemy_more.LATE and i not in DEEP]
    relax(first, BASES[b]["curdles"])
    place_new(shallow(ids), BASES[b]["curdles"], pinned=set(first))
# brews added since the map took depth settle last, in 3D, around everything placed before (#1219)
place_new(inner_ids, INNER_CURDLES, pinned=set(shallow(inner_ids)), deep=True)
place_new(coat_ids, CURDLES["oil"], pinned=set(shallow(coat_ids)), deep=True)
for b, ids in extra_ids.items():
    place_new(ids, BASES[b]["curdles"], pinned=set(shallow(ids)), deep=True)

# far nodes must sit in their own sector
for i, e in E.items():
    if "far" in e:
        x, y = pos[i]
        b = math.degrees(math.atan2(x, y)) % 360
        lo, hi = FAR[e["far"]]
        ok = (lo <= b < hi) if lo < hi else (b >= lo or b < hi)
        assert ok, (i, b)


def check_depths():
    """Every node's depth fits every map it is on: the marker's depth clamps to half the inner radius (#1219)."""
    inner = {"water": 10, "tincture": 16, "oil": 12, "resonant": 16, **{b: v["radius"] for b, v in BASES.items()}}
    on = {"water": ("water", "tincture", "resonant"), "tincture": ("tincture", "resonant")}
    for i in E:
        m = map_of(i)
        for b in on.get(m, (m,)):
            assert abs(depth(i)) <= inner[b] / 2, (i, b, depth(i), "deeper than the map's range")


check_depths()


def node_json(i, radius):
    e = E[i]
    n = dict(id=i, kind=e["kind"], x=round(pos[i][0], 2), y=round(pos[i][1], 2), z=depth(i), radius=radius,
             xp=6 + 3 * e["act"])
    el = e.get("far") or e.get("element")
    if el:
        n["element"] = el
    if reagents(i):
        n["reagents"] = reagents(i)
    return n


def write(path, obj):
    full = os.path.join(DATA, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def curd(lst):
    """Curdles as (x, y, radius) on the surface, or (x, y, radius, z, [reagents]) for a deep or keyed one."""
    out = []
    for c in lst:
        x, y, r = c[:3]
        o = dict(x=x, y=y, z=c[3] if len(c) > 3 else 0, radius=r)
        if len(c) > 4 and c[4]:
            o["reagents"] = sorted(c[4])
        out.append(o)
    return out


water = [i for i in E if map_of(i) == "water"]
tinct = water + [i for i in E if map_of(i) == "tincture"]
reson = tinct + [i for i in E if map_of(i) == "resonant"]
write("alchemy_maps/water.json", dict(
    _comment="Water base (Act 0): basic draughts and the first life flask. Generated by gen_alchemy.py; positions follow the key ingredients' paths.",
    base="water", act=0, inner_radius=10, outer_radius=10, fill=["minecraft:water_bucket"],
    nodes=[node_json(i, 1.0) for i in water], curdles=curd(CURDLES["water"]), far_regions=[]))
write("alchemy_maps/tincture.json", dict(
    _comment="Tincture base (Act 3, Diesel Generators' ethanol, fermented in a Create basin; the still stays cut, #762, #1082): most draughts and the flask properties.",
    base="tincture", act=3, inner_radius=16, outer_radius=16, fill=["#exile_core:alchemy_bases/tincture"],
    nodes=[node_json(i, 1.0 if i in water else 0.9) for i in tinct],
    curdles=curd(CURDLES["water"] + CURDLES["tincture_extra"]), far_regions=[]))
write("alchemy_maps/oil.json", dict(
    _comment="Oil base (Act 2, Diesel Generators' plant oil, pressed from seeds): coatings only.",
    base="oil", act=2, inner_radius=12, outer_radius=12, fill=["#exile_core:alchemy_bases/oil"],
    nodes=[node_json(i, 1.0) for i in coat_ids], curdles=curd(CURDLES["oil"]), far_regions=[]))
write("alchemy_maps/resonant.json", dict(
    _comment="Resonant base (Act 7, Liquid Resonance: water charged with Resonium): the outer ring opens six far regions, one per fantasy element.",
    base="resonant", act=7, inner_radius=16, outer_radius=24, fill=["#exile_core:alchemy_bases/resonant"],
    nodes=[node_json(i, 1.0 if i in water else (1.2 if map_of(i) == "resonant" else 0.9)) for i in reson],
    curdles=curd(CURDLES["water"] + CURDLES["tincture_extra"] + CURDLES["resonant_extra"]),
    far_regions=[dict(element=k, **{"from": v[0], "to": v[1]}) for k, v in FAR.items()]))
for b, v in BASES.items():
    write(f"alchemy_maps/{b}.json", dict(
        _comment=v["comment"] + " Generated by gen_alchemy.py (alchemy_more.py).",
        base=b, act=v["act"], inner_radius=v["radius"], outer_radius=v["radius"], fill=[v["fill"]],
        nodes=[node_json(i, 1.0) for i in extra_ids[b]], curdles=curd(v["curdles"]), far_regions=[]))

ings = {}
for i, (items, legs, el, name) in ING.items():
    o = dict(items=items, path=roster_path(i))
    if el:
        o["element"] = el
    ings[i] = o
write("alchemy_ingredients/roster.json", dict(
    _comment="Alchemy tab ingredients. Chemical reagents are the Chemist's lab's ChemLib products (#1127; arsenic waits for its Act 5 ore); herb and critter items are vanilla placeholders until the flora and fauna threads add the real species (#58). Path legs are [east, north] map units, fully ground; a third component rises (+) or sinks (-) the brew (#1219): reagents walk only vertically.",
    ingredients=ings,
    salts={
        "sea_salt": dict(items=["exile_core:sea_salt", "chemlib:sodium_chloride_dust"], degrees=15),
        "rock_salt": dict(items=["exile_core:rock_salt"], degrees=-15),
        "saltpeter": dict(items=["exile_core:saltpeter"], degrees=45),
        "alum": dict(items=["exile_core:alum"], degrees=-45),
    }))

effects = {}
for i, e in E.items():
    o = {k: v for k, v in e.items() if k not in ("keys", "name", "desc", "scale", "far", "element", "act", "base", "at")}
    o["act"] = e["act"]
    o["ingredients"] = e["keys"]
    effects[i] = o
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
