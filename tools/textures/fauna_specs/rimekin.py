# Rimekin (frost spirits), Act 3: Rimeling, Whiteout, Icebreaker and the rare Rime Mother.
MODELS = {
    # A frost spirit: a narrow upright shard of a body, a square head, a crown of three icicles. The Rimeling at
    # 0.6, the Rime Mother at 2.0.
    "rimekin": ([1.5, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 4, 0], [box("body", [-3, 4, -2], [6, 8, 4])]),
        ("head", "body", [0, 12, 0], [box("head", [-3, 12, -3], [6, 6, 6])]),
        ("eyes", "head", [0, 15, -3], [box("eyes", [-2, 14, -4], [1, 2, 1]), box("eyes", [1, 14, -4], [1, 2, 1])]),
        ("crown", "head", [0, 18, 0], [box("crown", [-1, 18, -1], [2, 4, 2]), box("crown", [-3, 18, -1], [1, 2, 1]),
                                       box("crown", [2, 18, -1], [1, 2, 1])]),
        ("crown_stump", "head", [0, 18, 0], [box("stump", [-1, 18, -1], [2, 1, 2])]),
        ("arms", "body", [0, 11, 0], [box("arms", [-5, 5, -1], [2, 7, 2]), box("arms", [3, 5, -1], [2, 7, 2])]),
        ("legs", "body", [0, 4, 0], [box("legs", [-3, 0, -1], [2, 4, 2]), box("legs", [1, 0, -1], [2, 4, 2])]),
    ]),
    # A low white hunter, long in the body, with a blunt muzzle its breath comes from.
    "whiteout": ([2, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 8, 0], [box("body", [-3, 5, -7], [6, 6, 14])]),
        ("head", "body", [0, 9, -7], [box("head", [-3, 6, -12], [6, 6, 5])]),
        ("muzzle", "head", [0, 7, -12], [box("muzzle", [-2, 6, -15], [4, 3, 3])]),
        ("eyes", "head", [0, 10, -12], [box("eyes", [-3, 10, -13], [2, 1, 1]), box("eyes", [1, 10, -13], [2, 1, 1])]),
        ("leg_fl", "body", [-2, 5, -5], [box("leg", [-3, 0, -6], [2, 5, 2])]),
        ("leg_fr", "body", [2, 5, -5], [box("leg", [1, 0, -6], [2, 5, 2])]),
        ("leg_bl", "body", [-2, 5, 5], [box("leg", [-3, 0, 4], [2, 5, 2])]),
        ("leg_br", "body", [2, 5, 5], [box("leg", [1, 0, 4], [2, 5, 2])]),
        ("tail", "body", [0, 10, 7], [box("tail", [-1, 8, 7], [2, 2, 7])]),
    ]),
    # A heavy beast of the pack ice: a hump over the shoulders, a low head, two thick horns set forward.
    "icebreaker": ([3, 2.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 14, 0], [box("body", [-6, 8, -8], [12, 12, 16])]),
        ("hump", "body", [0, 20, -4], [box("hump", [-4, 20, -8], [8, 4, 8])]),
        ("head", "body", [0, 13, -8], [box("head", [-4, 8, -16], [8, 8, 8])]),
        ("eyes", "head", [0, 13, -16], [box("eyes", [-3, 13, -17], [2, 1, 1]), box("eyes", [1, 13, -17], [2, 1, 1])]),
        ("horns", "head", [0, 14, -14], [box("horns", [-7, 13, -22], [3, 3, 8]), box("horns", [4, 13, -22], [3, 3, 8])]),
        ("horns_stump", "head", [0, 14, -14], [box("stump", [-7, 13, -16], [3, 3, 2]), box("stump", [4, 13, -16], [3, 3, 2])]),
        ("leg_fl", "body", [-4, 8, -5], [box("leg", [-6, 0, -7], [4, 8, 4])]),
        ("leg_fr", "body", [4, 8, -5], [box("leg", [2, 0, -7], [4, 8, 4])]),
        ("leg_bl", "body", [-4, 8, 5], [box("leg", [-6, 0, 3], [4, 8, 4])]),
        ("leg_br", "body", [4, 8, 5], [box("leg", [2, 0, 3], [4, 8, 4])]),
    ]),
}

CLIPS = {
    "rimekin": {
        "idle": loop(3.0, {"head": swing("rotation", 1, 8, 3.0)}),
        "walk": loop(0.5, {"legs": swing("rotation", 0, 20, 0.5), "arms": swing("rotation", 0, -14, 0.5)}),
        # Rimeling: shivers, then throws its arms down at the water.
        "shiver": once(0.75, {"body": {"rotation": key((0, [0, 0, 4]), (0.15, [0, 0, -4]), (0.3, [0, 0, 4]), (0.45, [0, 0, -4]),
                                                       (0.6, [0, 0, 4]), (0.75, [0, 0, 0]))}}),
        "glaze": once(0.4, {"arms": {"rotation": key((0, [-150, 0, 0]), (0.15, [20, 0, 0]), (0.4, [0, 0, 0]))}}),
        # Rime Mother: the head goes back as she draws breath; then forward, and held there while she blows.
        "inhale": once(1.0, {"head": {"rotation": key((0, [0, 0, 0]), (1.0, [-30, 0, 0]))},
                             "arms": {"rotation": key((0, [0, 0, 0]), (1.0, [-40, 0, 0]))}}),
        "blow": once(4.0, {"head": {"rotation": key((0, [-30, 0, 0]), (0.2, [20, 0, 0]), (3.7, [20, 0, 0]), (4.0, [0, 0, 0]))},
                           "arms": {"rotation": key((0, [-40, 0, 0]), (0.2, [0, 0, 0]))}}),
    },
    "whiteout": {
        "idle": loop(4.0, {"tail": swing("rotation", 1, 8, 4.0)}),
        "walk": loop(0.6, {"leg_fl": swing("rotation", 0, 24, 0.6), "leg_br": swing("rotation", 0, 24, 0.6),
                           "leg_fr": swing("rotation", 0, -24, 0.6), "leg_bl": swing("rotation", 0, -24, 0.6)}),
        # Lifts its muzzle and breathes out; snaps forward.
        "breathe": once(0.6, {"head": {"rotation": key((0, [0, 0, 0]), (0.2, [-15, 0, 0]), (0.6, [0, 0, 0]))}}),
        "lunge": once(0.3, {"head": {"rotation": key((0, [0, 0, 0]), (0.1, [20, 0, 0]), (0.3, [0, 0, 0]))},
                            "body": {"position": key((0, [0, 0, 0]), (0.1, [0, 0, -3]), (0.3, [0, 0, 0]))}}),
    },
    "icebreaker": {
        "idle": loop(4.0, {"head": swing("rotation", 1, 5, 4.0)}),
        "walk": loop(0.9, {"leg_fl": swing("rotation", 0, 20, 0.9), "leg_br": swing("rotation", 0, 20, 0.9),
                           "leg_fr": swing("rotation", 0, -20, 0.9), "leg_bl": swing("rotation", 0, -20, 0.9)}),
        # Lowers its head and paws the ice twice; throws the horns up where it lands.
        "paw": once(1.25, {"head": {"rotation": key((0, [0, 0, 0]), (0.4, [25, 0, 0]), (1.25, [25, 0, 0]))},
                           "leg_fl": {"rotation": key((0, [0, 0, 0]), (0.3, [-35, 0, 0]), (0.6, [10, 0, 0]),
                                                      (0.9, [-35, 0, 0]), (1.25, [0, 0, 0]))}}),
        "ram": once(0.5, {"head": {"rotation": key((0, [25, 0, 0]), (0.15, [-30, 0, 0]), (0.5, [0, 0, 0]))}}),
    },
}

# form: (family, ground, band, {tag: colour} field marks, {tag: colour} glow).
SKINS = {
    # Rimeling: pond-ice blue, icicles nearly white. Rime Mother: deeper, old blue ice, a pale crown.
    "rimeling": ("rimekin", (168, 204, 228), (132, 172, 204), {"crown": (228, 240, 248), "eyes": (36, 52, 84)}, {}),
    "rime_mother": ("rimekin", (112, 152, 204), (84, 120, 176), {"crown": (220, 236, 248), "eyes": (24, 36, 68),
                                                                 "arms": (150, 186, 224)}, {}),
    # Whiteout: snow white, a grey muzzle, dark eyes.
    "whiteout": ("whiteout", (238, 242, 246), (208, 216, 226), {"muzzle": (176, 184, 196), "eyes": (40, 44, 56)}, {}),
    # Icebreaker: slate hide, a frosted hump, horns of clear ice.
    "icebreaker": ("icebreaker", (96, 108, 124), (72, 82, 98), {"hump": (214, 226, 236), "horns": (164, 204, 232),
                                                                "eyes": (24, 28, 36)}, {}),
}

RENDER = {
    "rimeling": ("rimekin", 0.25, "RimekinParts.RIMELING_SCALE", "RimelingEntity"),
    "whiteout": ("whiteout", 0.5, "1.0F", "WhiteoutEntity"),
    "icebreaker": ("icebreaker", 0.9, "1.0F", "IcebreakerEntity"),
    "rime_mother": ("rimekin", 0.7, "RimekinParts.RIME_MOTHER_SCALE", "RimeMotherEntity"),
}

POSES = """whiteout: posed (veiled) means not drawn at all: no model, no glow layer, no shadow. The server also sets vanilla's invisible flag, so a renderer that only honours isInvisible() already hides it; its breath particles are sent by the server.
rimeling:
icebreaker:
rime_mother: """

F = {
 "rimeling": ("Rimeling", "Pruinula minor", "swarm", [3, 4], [200, 280], "rimekin", ["fire", "blunt"],
  "A knee-high thing of pond ice with three icicles on its head, found in fours at the edge of the floe. It cannot bear open water and does something about it wherever it goes.",
  "Shivers, and the water under you sets to slick ice that melts again in a few seconds. It cannot glaze lit water, and it has no use for dry ground. Carry a torch, or stand on the shore.",
  False,
  "Frozen sea, snowfield and snowy taiga (tag exile_frontier:rimekin_habitat): spawns in threes to fives in any light, on ice as well as ground",
  "Glaze — shivers for most of a second, then still water within two blocks under its target sets to frosted ice that melts as Frost Walker's does. Block light of 12 stops it and melts the ice; it adds no ice on land."),
 "whiteout": ("Whiteout", "Nivilatens caecus", "skirmisher", [3, 5], [200, 360], "rimekin", ["fire", "blades"],
  "A low white hunter the colour of the weather. Trappers on the ice do not say they saw one. They say the snow breathed.",
  "While snow falls on it you cannot see it, only its breath, a white puff every second or so. Under a roof or a clear sky it is plain to see, and firelight shows it in any weather.",
  False,
  "Frozen sea, snowfield and snowy taiga under open sky (tag exile_frontier:rimekin_habitat): spawns alone or in pairs in any light",
  "Veil — invisible while snow falls on it or it stands in powder snow; its breath shows every 30 ticks. A roof, clear weather, block light of 8 where it stands, or setting it alight reveals it."),
 "icebreaker": ("Icebreaker", "Glacifragus cornutus", "bruiser", [3, 5], [200, 360], "rimekin", ["blunt", "fire"],
  "A humped beast of the pack ice with two horns of clear ice set forward like a ship's ram. It keeps the leads open in winter. It is not particular about who is standing where the next one will be.",
  "Paws the ice, then charges where you stood, and the sea ice there breaks to water under you. It only charges someone on thin ice. Stand on stone, snow or packed ice, or break its horns.",
  False,
  "Sea and river ice (tag exile_frontier:rimekin_habitat): spawns alone in any light, only on thin ice",
  "Shatter — paws for a second and a quarter, charges the spot its target stood on, strikes everyone within two and a half blocks, and thin ice (tag exile_frontier:icebreaker_ice) with water under it within two blocks breaks to water. It charges only a target standing on thin ice; the horns are a part that breaks."),
 "rime_mother": ("Rime Mother", "Pruinula mater", "bruiser", [3, 5], [360, 450], "rimekin", ["fire", "blunt"],
  "A Rimeling that was never broken, grown to twice a man's height, with a crown of icicles as long as an arm. She walks the floe alone in the snow. Sealers leave a fire burning on the ice when they go home, and do not say who it is for.",
  "Draws breath, then blows, and everyone she can see freezes as if they stood in powder snow. One piece of leather keeps the frost off, and so does standing in firelight. A wall stops her breath. Break her crown and she has none.",
  True,
  "Frozen sea, snowfield and snowy taiga under open sky (tag exile_frontier:rimekin_habitat): a rare spawn, alone, in any light",
  "Chill — draws breath for a second, then for four seconds every player she can see within ten blocks gains freezing as in powder snow, whole in about two and a half seconds. Any leather armour piece, block light of 12, or a wall between answers it; the crown is a part that breaks. Act 3's rare spawn, banded two acts up as a not-yet."),
}

HABITAT = {
 "rimekin": {"required": ["minecraft:frozen_ocean", "minecraft:deep_frozen_ocean", "minecraft:snowy_plains", "minecraft:ice_spikes",
                          "minecraft:snowy_taiga", "minecraft:frozen_river", "minecraft:snowy_beach", "minecraft:frozen_peaks",
                          "minecraft:snowy_slopes", "minecraft:grove"],
             "optional": ["exile_wilderness:ice_shelf", "exile_wilderness:polygon_tundra", "exile_wilderness:alpine_tundra",
                          "exile_wilderness:rime_caves"]},
}

SPAWNS = {
 "rimekin_spawns": ("rimekin", [("rimeling", 24, 3, 5), ("whiteout", 10, 1, 2), ("icebreaker", 6, 1, 1), ("rime_mother", 1, 1, 1)]),
}

TAGS = {
 "block/icebreaker_ice": {"required": ["minecraft:ice", "minecraft:frosted_ice"], "optional": ["immersive_weathering:thin_ice"]},
}

LOOT = {
 "rimeling": [("minecraft:snowball", 0, 2)],
 "whiteout": [("minecraft:snowball", 1, 3), ("minecraft:bone", 0, 1)],
 "icebreaker": [("minecraft:leather", 1, 2), ("minecraft:bone", 1, 2), ("minecraft:ice", 1, 2)],
 "rime_mother": [("minecraft:packed_ice", 2, 4), ("minecraft:blue_ice", 0, 1)],
}

GENERA = [
 ("Pruinula", "Animae", "Umbrae", "Glaciales", "Pruinulidae"),
 ("Nivilatens", "Animae", "Umbrae", "Glaciales", "Nivilatentidae"),
 ("Glacifragus", "Animae", "Umbrae", "Glaciales", "Glacifragidae"),
]

ANATOMY = [
 ("Pruinula", "head", "Crown", "three icicles in the young; an armful in the mother"),
 ("Pruinula", "arm", "Arms", "point at water, disapprovingly"),
 ("Pruinula", "mouth", "Breath", "colder than the weather, which is saying something"),
 ("Nivilatens", "mouth", "Muzzle", "the only part that gives it away"),
 ("Nivilatens", "eye", "Eyes", "dark, and no help in finding it"),
 ("Nivilatens", "tail", "Tail", "sweeps its tracks, or the wind does"),
 ("Glacifragus", "head", "Horns", "clear ice, set forward like a ram"),
 ("Glacifragus", "back", "Hump", "carries the season's snow"),
 ("Glacifragus", "foot", "Hooves", "ask the ice a question before each charge"),
]

ACCOUNTS = {
 "Pruinula minor": "A small spirit of pond ice that travels in fours. It objects to open water and sets it hard wherever a visitor happens to be standing over it. The ice does not last. The survey's boat was frozen in and released eleven times in one afternoon, and made no progress.",
 "Pruinula mater": "The Rimeling at full growth, twice the height of a man. Her breath freezes whatever she is looking at. The sealers who work her floe wear one leather glove each and consider the matter closed. The survey borrowed a glove.",
 "Nivilatens caecus": "A white predator of the snowfields that cannot be seen while snow is falling on it. It can be seen at all other times and appears to know this. Its breath shows in any weather. The survey's sketch of it is a blank page with a small cloud, and is accurate.",
 "Glacifragus cornutus": "A humped beast of the pack ice with horns like a ship's ram. It breaks the sea ice under whatever it charges and then stands in the hole, looking satisfied. On rock it has nothing to break and makes do with ordinary rudeness.",
}

PROBLEMS = [
 {"id": "glazed-water", "act": 3,
  "problem": "Keep your footing and your boat when Rimelings set the water under you to slick ice that melts away again.",
  "test": "a player on or beside open water with four Rimelings in sight; frosted ice forms two blocks round them and melts within seconds",
  "roads": [
   {"lens": "build", "how": "Set a torch or a fire by the water: the glaze melts in its light and they cannot glaze lit water.", "verb": "light the water", "by": ["minecraft:building"]},
   {"lens": "move", "how": "Fight from the shore or a floe of packed ice: they freeze water, never ground.", "verb": "stand on dry ground", "by": ["minecraft:terrain"]},
   {"lens": "fight", "how": "They are a swarm of small things: a sweeping blade clears the four before the second glaze.", "verb": "sweep the swarm", "by": ["tconstruct:tools"]},
  ],
  "notes": "docs/plans/mob-rosters.md, Act 3 threat verb Glaze. Built over water only; the plan's spiked boots and salt are not built."},
 {"id": "unseen-in-snow", "act": 3,
  "problem": "Fight a Whiteout you cannot see while snow is falling on it.",
  "test": "a Whiteout in snowfall under open sky: invisible, a breath puff every 30 ticks",
  "roads": [
   {"lens": "build", "how": "Fight under a roof: with no snow falling on it, it is plain to see.", "verb": "roof the fight", "by": ["minecraft:building"]},
   {"lens": "gear", "how": "Set torches or a campfire where you stand: block light of 8 shows it.", "verb": "light it up", "by": ["minecraft:building"]},
   {"lens": "knowledge", "how": "Watch for its breath and strike at the puff; or wait for the sky to clear.", "verb": "read the breath", "by": ["minecraft:terrain"]},
   {"lens": "fight", "how": "Set it alight: a burning Whiteout cannot hide.", "verb": "burn the veil off", "by": ["tconstruct:modifiers"]},
  ],
  "notes": "docs/plans/mob-rosters.md, Act 3 threat verb Veil."},
 {"id": "broken-ice", "act": 3,
  "problem": "Cross or fight on sea ice when an Icebreaker's charge breaks it to open water under you.",
  "test": "a player on thin ice over water with an Icebreaker 4 to 14 blocks off; ice within two blocks of where they stood breaks to water",
  "roads": [
   {"lens": "move", "how": "Stand on stone, snow, packed ice or blue ice: it charges only someone on thin ice.", "verb": "fight on firm footing", "by": ["minecraft:terrain"]},
   {"lens": "fight", "how": "Break its horns and it cannot charge.", "verb": "break its horns", "by": ["tconstruct:tools"]},
   {"lens": "build", "how": "Lay a floor of planks or packed ice over the floe before the fight.", "verb": "floor the ice", "by": ["minecraft:building"]},
   {"lens": "knowledge", "how": "It runs at where you stood when it pawed: step aside and keep moving.", "verb": "sidestep the charge", "by": ["minecraft:terrain"]},
  ],
  "notes": "docs/plans/mob-rosters.md, Act 3 threat verb Shatter."},
 {"id": "freezing-breath", "act": 3,
  "problem": "Stand in sight of a Rime Mother whose breath freezes you as powder snow does.",
  "test": "a player in line of sight within ten blocks of a Rime Mother for the four seconds she blows; frozen through in about two and a half",
  "roads": [
   {"lens": "gear", "how": "Wear one piece of leather armour: vanilla's rule, a body in leather does not freeze.", "verb": "wear leather", "by": ["minecraft:building"]},
   {"lens": "build", "how": "Fight by a torch, campfire or lantern: her breath does nothing to someone in firelight.", "verb": "stand by a fire", "by": ["minecraft:building"]},
   {"lens": "move", "how": "Put a wall or a pillar between you while she blows.", "verb": "break her line of sight", "by": ["minecraft:terrain"]},
   {"lens": "fight", "how": "Break her crown of icicles and she has no breath to chill with.", "verb": "break her crown", "by": ["tconstruct:tools"]},
  ],
  "notes": "Act 3 rare spawn (Rimekin), threat verb Chill; banded 360-450 as a not-yet."},
]
