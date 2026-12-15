# Cinder court (docs/plans/mob-rosters.md, Act 5, wave 4): CinderFauna / CinderParts. Literals only.
MODELS = {
    # A low fire salamander: flat head, a hinged jaw, a red throat, a glowing ridge down the back.
    "cinder_salamander": ([2, 1], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 4, 0], [box("body", [-3, 2, -6], [6, 4, 12])]),
        ("head", "body", [0, 4, -6], [box("head", [-3, 3, -11], [6, 3, 5])]),
        ("jaw", "head", [0, 3, -6], [box("jaw", [-3, 2, -11], [6, 1, 5])]),
        ("jaw_stump", "head", [0, 3, -6], [box("stump", [-2, 2, -7], [4, 1, 1])]),
        ("eyes", "head", [0, 6, -9], [box("eyes", [-3, 6, -9], [1, 1, 1]), box("eyes", [2, 6, -9], [1, 1, 1])]),
        ("throat", "head", [0, 2, -8], [box("throat", [-2, 1, -10], [4, 1, 3])]),
        ("crest", "body", [0, 6, 0], [box("crest", [-1, 6, -5], [2, 1, 10])]),
        ("tail", "body", [0, 4, 6], [box("tail", [-1, 2, 6], [2, 3, 8])]),
        ("legs", "body", [0, 3, 0], [box("legs", [-6, 0, -5], [3, 3, 2]), box("legs", [3, 0, -5], [3, 3, 2]),
                                     box("legs", [-6, 0, 3], [3, 3, 2]), box("legs", [3, 0, 3], [3, 3, 2])]),
    ]),
    # A salamander under a basalt shell with three chimneys on it.
    "scoria_back": ([2, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 5, 0], [box("body", [-5, 3, -7], [10, 5, 14])]),
        ("shell", "body", [0, 8, 0], [box("shell", [-6, 8, -6], [12, 4, 13])]),
        ("vents", "shell", [0, 12, 0], [box("vents", [-4, 12, -3], [2, 3, 2]), box("vents", [2, 12, -3], [2, 3, 2]),
                                        box("vents", [-1, 12, 3], [2, 4, 2])]),
        ("vents_stump", "shell", [0, 12, 0], [box("stump", [-4, 12, -3], [2, 1, 2]), box("stump", [2, 12, -3], [2, 1, 2]),
                                              box("stump", [-1, 12, 3], [2, 1, 2])]),
        ("head", "body", [0, 6, -7], [box("head", [-3, 4, -12], [6, 4, 5])]),
        ("eyes", "head", [0, 8, -10], [box("eyes", [-3, 8, -11], [1, 1, 1]), box("eyes", [2, 8, -11], [1, 1, 1])]),
        ("tail", "body", [0, 5, 7], [box("tail", [-2, 4, 7], [4, 3, 5])]),
        ("legs", "body", [0, 4, 0], [box("legs", [-8, 0, -6], [3, 4, 3]), box("legs", [5, 0, -6], [3, 4, 3]),
                                     box("legs", [-8, 0, 3], [3, 4, 3]), box("legs", [5, 0, 3], [3, 4, 3])]),
    ]),
}

CLIPS = {
    "cinder_salamander": {
        "idle": loop(2.0, {"tail": swing("rotation", 1, 8, 2.0)}),
        "walk": loop(0.4, {"legs": swing("rotation", 1, 12, 0.4), "tail": swing("rotation", 1, 14, 0.4)}),
        # Emberling: the ridge flares when it is hurt; it pops as it dies.
        "flare": once(0.3, {"crest": {"scale": key((0, [1, 1, 1]), (0.1, [1.5, 3, 1]), (0.3, [1, 1, 1]))}}),
        "pop": once(0.3, {"body": {"scale": key((0, [1, 1, 1]), (0.15, [1.4, 1.4, 1.1]), (0.3, [1, 1, 1]))}}),
        # Soot Chanter: rears and fills its throat; a blow snaps its head down.
        "draw": once(1.0, {"head": {"rotation": key((0, [0, 0, 0]), (1.0, [-35, 0, 0]))},
                           "throat": {"scale": key((0, [1, 1, 1]), (1.0, [1.3, 3, 1.3]))}}),
        "choke": once(0.4, {"head": {"rotation": key((0, [-35, 0, 0]), (0.1, [15, 0, 0]), (0.4, [0, 0, 0]))},
                            "throat": {"scale": key((0, [1.3, 3, 1.3]), (0.1, [1, 1, 1]))}}),
        # Fire Eater: the jaw drops over the fire, then shuts on it.
        "gape": once(1.0, {"jaw": {"rotation": key((0, [0, 0, 0]), (0.3, [40, 0, 0]), (1.0, [40, 0, 0]))}}),
        "gulp": once(0.4, {"jaw": {"rotation": key((0, [40, 0, 0]), (0.1, [0, 0, 0]))},
                           "throat": {"scale": key((0, [1, 1, 1]), (0.2, [1.3, 3, 1.3]), (0.4, [1, 1, 1]))}}),
    },
    "scoria_back": {
        "idle": loop(3.0, {"head": swing("rotation", 1, 6, 3.0)}),
        "walk": loop(1.0, {"legs": swing("rotation", 1, 10, 1.0)}),
        # Pulls its head in and sets its feet while it turns; then the chimneys kick.
        "brace": once(2.0, {"head": {"position": key((0, [0, 0, 0]), (0.5, [0, 0, 3]), (2.0, [0, 0, 3]))},
                            "shell": {"position": key((0, [0, 0, 0]), (0.5, [0, 1, 0]), (2.0, [0, 1, 0]))}}),
        "vent": once(0.6, {"vents": {"scale": key((0, [1, 1, 1]), (0.1, [1.3, 1.6, 1.3]), (0.6, [1, 1, 1]))},
                           "shell": {"position": key((0, [0, 1, 0]), (0.6, [0, 0, 0]))},
                           "head": {"position": key((0, [0, 0, 3]), (0.6, [0, 0, 0]))}}),
    },
}

# form: (family, ground, band, {tag: colour} field marks, {tag: colour} glow).
SKINS = {
    # Emberling: coal-orange, the ridge and throat bright.
    "emberling": ("cinder_salamander", (196, 92, 36), (150, 62, 26), {"crest": (250, 196, 72), "throat": (250, 196, 72),
                                                                      "eyes": (30, 20, 16)}, {"crest": (255, 206, 84)}),
    # Soot Chanter: soot-black, a red throat, ember eyes.
    "soot_chanter": ("cinder_salamander", (44, 40, 40), (28, 26, 28), {"throat": (206, 60, 36), "crest": (84, 76, 74),
                                                                       "eyes": (240, 150, 60)}, {"throat": (226, 72, 40), "eyes": (244, 160, 64)}),
    # Fire Eater: dark brick red, the jaw and throat lit from inside.
    "fire_eater": ("cinder_salamander", (122, 40, 30), (88, 28, 24), {"jaw": (236, 140, 48), "throat": (236, 140, 48),
                                                                      "crest": (60, 30, 28), "eyes": (250, 220, 120)},
                   {"jaw": (246, 150, 56), "eyes": (252, 226, 130)}),
    # Scoria Back: basalt-grey shell on a rust body, the chimneys glowing.
    "scoria_back": ("scoria_back", (132, 66, 44), (98, 48, 34), {"shell": (72, 70, 76), "vents": (236, 120, 44),
                                                                 "eyes": (250, 210, 110)}, {"vents": (246, 132, 52)}),
}

RENDER = {
    "emberling": ("cinder_salamander", 0.2, "CinderParts.EMBERLING_SCALE", "EmberlingEntity"),
    "soot_chanter": ("cinder_salamander", 0.4, "1.0F", "SootChanterEntity"),
    "scoria_back": ("scoria_back", 0.9, "CinderParts.SCORIA_BACK_SCALE", "ScoriaBackEntity"),
    "fire_eater": ("cinder_salamander", 0.9, "CinderParts.FIRE_EATER_SCALE", "FireEaterEntity"),
}

POSES = """emberling: posed() is doused (also doused()): draw it dark, with no glowmask (or the skin tinted to charcoal grey); no change of shape.
soot_chanter: posed() is chanting (also chanting()): hold the end of the 'draw' clip: head bone pitched up 35 degrees, throat bone scaled [1.3, 3, 1.3].
scoria_back: posed() is stunned (also stunned()): root sunk 2 units so it lies on its belly, legs bone rotated flat outward, head pulled in 3 units; no glowmask.
fire_eater: """

F = {
    "emberling": ("Emberling", "Pyrosaura scintilla", "swarm", [5, 6], [360, 450], "cinder", ["ice", "blunt"],
        "A salamander the length of a hand, lit from inside, that runs in fives across the netherrack. It is not much of a fighter. It does not need to be: the trouble starts when it stops.",
        "Where it dies, fire starts, if the ground under it can burn. Kill it over stone, or put it out first: water, a snowball or a knock into a pool leaves it dark and harmless.", False,
        "The Nether (tag exile_frontier:cinder_habitat): spawns in threes to fives in any light",
        "Kindle — fire starts in the block it dies in when the block under it is flammable or kindling ground (block tag exile_frontier:emberling_kindling: netherrack, magma, soul sand). Water, a splash water bottle or a snowball douses it first; over stone nothing lights."),
    "soot_chanter": ("Soot Chanter", "Pyrosaura cantrix", "skirmisher", [5, 7], [360, 550], "cinder", ["ice", "piercing"],
        "A black salamander with a red throat that keeps to the back of things and sings. The song is one note. Everything else in the cave seems to find it very encouraging.",
        "Stands off and chants, and while it chants the monsters near it are faster and stronger. It needs no sight of you. Any blow chokes the chant for a while; or find it and kill it first.", False,
        "The Nether (tag exile_frontier:cinder_habitat): spawns alone in any light",
        "Stoke — rears and chants; each second every other monster within ten blocks gets Speed and Strength for two seconds. No line of sight needed. Any blow (a snowball will do) chokes the chant for five seconds; it backs off from a player within six blocks."),
    "scoria_back": ("Scoria Back", "Fumichelys spirans", "bruiser", [5, 7], [360, 550], "cinder", ["ice", "blunt"],
        "A heavy salamander under a shell of basalt with three chimneys on it. It turns its back on whatever troubles it, which looks like indifference and is not.",
        "Turns its shell to you, slowly, and vents a cone of heat that hangs in the air for some seconds. Step round to its flank. Water on the chimneys breaks them and leaves it stunned: a splash bottle or a snowball does it.", False,
        "The Nether (tag exile_frontier:cinder_habitat): spawns alone in any light",
        "Vent — turns its back to its target at six degrees a tick for two seconds, then vents a six-block cone of heat that lingers four seconds: fire damage and ignition, no blocks changed. The vents are a part that breaks, at once under a splash water bottle, a snowball, water or rain; the break stuns it five seconds and ends the verb."),
    "fire_eater": ("Fire Eater", "Pyrosaura vorax", "bruiser", [5, 7], [550, 650], "cinder", ["ice", "blades"],
        "The court's salamander grown as long as a cart, brick red, with a jaw that glows. It has no interest in the fight it is losing. It has an interest in the nearest fire.",
        "Hurt, it walks to the nearest fire, gapes over it and swallows it, and is healed. On burning netherrack it cannot be worn down. Put the fires out first, fight it where nothing burns, or break its jaw.", True,
        "The Nether (tag exile_frontier:cinder_habitat): a rare spawn, alone, in any light",
        "Feed — below full health it walks to a fire block within ten blocks, gapes a second and eats it: the fire is removed and it heals 15% of its health. Put fires out or fight on ground with none; the jaw is a part that breaks. The Nether's rare spawn, banded two acts up as a not-yet."),
}

HABITAT = {
    "cinder": {"required": ["minecraft:nether_wastes", "minecraft:basalt_deltas", "minecraft:crimson_forest",
                            "minecraft:soul_sand_valley"], "optional": []},
}

SPAWNS = {
    "cinder_court_spawns": ("cinder", [("emberling", 30, 3, 5), ("soot_chanter", 8, 1, 1), ("scoria_back", 6, 1, 1),
                                       ("fire_eater", 1, 1, 1)]),
}

TAGS = {
    "block/emberling_kindling": {"required": ["#minecraft:infiniburn_nether", "#minecraft:soul_fire_base_blocks",
                                              "minecraft:nether_quartz_ore", "minecraft:nether_gold_ore"], "optional": []},
}

LOOT = {
    "emberling": [("minecraft:coal", 0, 1)],
    "soot_chanter": [("minecraft:charcoal", 1, 2), ("minecraft:gunpowder", 0, 1)],
    "scoria_back": [("minecraft:basalt", 2, 4), ("minecraft:magma_cream", 0, 1)],
    "fire_eater": [("minecraft:magma_cream", 1, 3), ("minecraft:leather", 2, 3)],
}

GENERA = [
    ("Pyrosaura", "Animalia", "Amphibia", "Urodela", "Pyrosauridae"),
    ("Fumichelys", "Animalia", "Amphibia", "Urodela", "Fumichelyidae"),
]

ANATOMY = [
    ("Pyrosaura", "back", "Ridge", "glows; goes dark when wet"),
    ("Pyrosaura", "mouth", "Jaw", "hinged wide, for fire in the largest"),
    ("Pyrosaura", "neck", "Throat", "red, and where the one note comes from"),
    ("Fumichelys", "back", "Chimneys", "three; hot until watered"),
    ("Fumichelys", "head", "Head", "drawn in before anything unpleasant"),
    ("Fumichelys", "foot", "Feet", "set wide, in no hurry to turn"),
]

ACCOUNTS = {
    "Pyrosaura scintilla": "The least of the fire salamanders, a hand long and alight. It bites to little purpose. Killed on netherrack it leaves a fire where it lay, and the survey's first camp was lost to eleven of them. Wetted, it goes grey and sulks.",
    "Pyrosaura cantrix": "A black salamander with a red throat. It takes no part in a fight beyond singing at it, on one note, from somewhere behind a wall. The other animals fight noticeably better for it. Struck, it forgets the tune for a few breaths.",
    "Fumichelys spirans": "A shelled salamander with three chimneys on its back. It answers a threat by turning round, at its own pace, and breathing out through the shell. The air behind it stays unfit to stand in for some seconds. A cup of water in the chimneys ends the matter and its composure.",
    "Pyrosaura vorax": "The largest of the fire salamanders. It eats fire, as a plain meal, and is visibly better for it. Hunters report that it cannot be killed beside a burning ground and is quite ordinary beside a cold one. It will leave a fight to dine.",
}

PROBLEMS = [
    {"id": "kindled-ground", "act": 5,
     "problem": "Kill a pack of Emberlings without setting the ground you stand on alight.",
     "test": "five Emberlings on netherrack by the player; each that dies lit leaves a fire block where it fell",
     "roads": [
         {"lens": "build", "how": "Fight them over stone, basalt or a floor you laid: fire starts only on ground that burns or on netherrack, magma and soul sand.", "verb": "choose the floor", "by": "minecraft:building"},
         {"lens": "alchemy", "how": "Throw a splash bottle of water, or snowballs: a doused Emberling is dark, harmless and dies cold.", "verb": "douse them", "by": "exile_core:alchemy"},
         {"lens": "fight", "how": "Knock them into water with a blunt blow before the kill.", "verb": "knock into water", "by": "tconstruct:tools"},
     ],
     "notes": "docs/plans/mob-rosters.md, Act 5 threat verb Kindle."},
    {"id": "stoked-pack", "act": 5,
     "problem": "Fight a Nether pack while a Soot Chanter you cannot see keeps it fast and strong.",
     "test": "three monsters within ten blocks of a chanting Soot Chanter behind a wall; they hold Speed and Strength while the chant lasts",
     "roads": [
         {"lens": "fight", "how": "Reach it and strike it: any blow chokes the chant for five seconds, and it has little health.", "verb": "interrupt", "by": "tconstruct:tools"},
         {"lens": "gear", "how": "A thrown snowball or an arrow is a blow too: choke it from range.", "verb": "choke it from range", "by": "minecraft:terrain"},
         {"lens": "move", "how": "Pull the pack more than ten blocks from it; the stoking fades two seconds after.", "verb": "draw them off", "by": "minecraft:terrain"},
     ],
     "notes": "docs/plans/mob-rosters.md, Act 5 threat verb Stoke."},
    {"id": "heat-cone", "act": 5,
     "problem": "Get past a Scoria Back whose vented heat lingers across the passage.",
     "test": "a six-block cone of heat behind the Scoria Back that burns whoever stands in it for four seconds",
     "roads": [
         {"lens": "alchemy", "how": "A splash bottle of water on the shell breaks the vents at once and stuns it.", "verb": "cool the vents", "by": "exile_core:alchemy"},
         {"lens": "move", "how": "Keep to its flank while it turns: it turns slowly and the cone is narrow.", "verb": "flank it", "by": "minecraft:terrain"},
         {"lens": "fight", "how": "Break the vents with blows; it never vents again.", "verb": "break the vents", "by": "tconstruct:tools"},
         {"lens": "gear", "how": "Snowballs cool the vents as water does.", "verb": "throw snow", "by": "minecraft:terrain"},
     ],
     "notes": "docs/plans/mob-rosters.md, Act 5 threat verb Vent."},
    {"id": "fed-by-fire", "act": 5,
     "problem": "Wear down a Fire Eater that heals by eating the fires around it.",
     "test": "a hurt Fire Eater with fire blocks within ten blocks: each one it reaches is eaten and heals 15% of its health",
     "roads": [
         {"lens": "build", "how": "Put the fires out first, or cover them, and fight it on ground that holds none.", "verb": "starve it", "by": "minecraft:building"},
         {"lens": "fight", "how": "Break its jaw and it cannot eat.", "verb": "break its jaw", "by": "tconstruct:tools"},
         {"lens": "knowledge", "how": "Kill the Emberlings well away from it, or douse them: each fire they leave is a meal.", "verb": "clear the Emberlings first", "by": "minecraft:terrain"},
     ],
     "notes": "Cinder court rare spawn (Act 5, banded 550-650), threat verb Feed."},
]
