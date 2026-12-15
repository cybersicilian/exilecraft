# Canopy fauna (docs/plans/mob-rosters.md, wave 3, Act 3): Strangler, Thorn Piper, Coppermite.
# Java: wilds/CanopyFauna.java, CanopyParts.java, StranglerEntity.java, ThornPiperEntity.java, CoppermiteEntity.java.
MODELS = {
    # A vine that is not one, built hanging: a knot at the bough (the top of its box), a rope, a noose at the end.
    "strangler": ([1.5, 2.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 32, 0], [box("body", [-3, 26, -3], [6, 6, 6])]),
        ("eyes", "body", [0, 28, -3], [box("eyes", [-2, 28, -4], [1, 1, 1]), box("eyes", [1, 28, -4], [1, 1, 1])]),
        ("leaves", "body", [0, 30, 0], [box("leaves", [-5, 29, -1], [2, 3, 2]), box("leaves", [3, 29, -1], [2, 3, 2])]),
        ("vine", "body", [0, 26, 0], [box("vine", [-1, 4, -1], [2, 22, 2])]),
        ("vine_stump", "body", [0, 26, 0], [box("stump", [-1, 23, -1], [2, 3, 2])]),
        ("noose", "vine", [0, 4, 0], [box("noose", [-2, 0, -2], [4, 4, 4])]),
    ]),
    # The Strangler's walking pod: a seed case on two root feet, a hollow stem for a snout, a leaf tuft on top.
    "thorn_piper": ([1.5, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 5, 0], [box("body", [-4, 5, -4], [8, 9, 8])]),
        ("eyes", "body", [0, 11, -4], [box("eyes", [-3, 11, -5], [1, 2, 1]), box("eyes", [2, 11, -5], [1, 2, 1])]),
        ("pipe", "body", [0, 9, -4], [box("pipe", [-1, 8, -11], [2, 2, 7])]),
        ("crest", "body", [0, 14, 0], [box("crest", [-1, 14, -1], [2, 4, 2]), box("crest", [-3, 18, -1], [6, 2, 2])]),
        ("leg_l", "body", [-2, 5, 0], [box("leg", [-3, 0, -1], [2, 5, 2])]),
        ("leg_r", "body", [2, 5, 0], [box("leg", [1, 0, -1], [2, 5, 2])]),
    ]),
    # A wire louse: a flat copper back, six legs, two feelers gone green.
    "coppermite": ([1, 0.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 2, 0], [box("body", [-3, 1, -4], [6, 3, 8])]),
        ("head", "body", [0, 2, -4], [box("head", [-2, 1, -6], [4, 2, 2])]),
        ("eyes", "head", [0, 3, -5], [box("eyes", [-2, 3, -6], [1, 1, 1]), box("eyes", [1, 3, -6], [1, 1, 1])]),
        ("feelers", "head", [0, 2, -6], [box("feelers", [-2, 2, -9], [1, 1, 3]), box("feelers", [1, 2, -9], [1, 1, 3])]),
        ("legs", "body", [0, 1, 0], [box("legs", [-5, 0, -3], [2, 1, 1]), box("legs", [3, 0, -3], [2, 1, 1]),
                                     box("legs", [-5, 0, 0], [2, 1, 1]), box("legs", [3, 0, 0], [2, 1, 1]),
                                     box("legs", [-5, 0, 2], [2, 1, 1]), box("legs", [3, 0, 2], [2, 1, 1])]),
    ]),
}

CLIPS = {
    "strangler": {
        # The sway with no wind is the tell that it is there at all.
        "idle": loop(3.0, {"vine": swing("rotation", 2, 6, 3.0)}),
        "walk": loop(3.0, {"vine": swing("rotation", 2, 6, 3.0)}),
        # Reach: the rope lets itself down. Hoist: it shortens, and the noose shuts.
        "reach": once(0.75, {"vine": {"scale": key((0, [1, 1, 1]), (0.75, [1, 1.8, 1]))}}),
        "hoist": once(0.5, {"vine": {"scale": key((0, [1, 1.8, 1]), (0.5, [1, 0.7, 1]))},
                            "noose": {"scale": key((0, [1, 1, 1]), (0.2, [0.6, 1, 0.6]), (0.5, [0.6, 1, 0.6]))}}),
    },
    "thorn_piper": {
        "idle": loop(2.0, {"crest": swing("rotation", 2, 5, 2.0)}),
        "walk": loop(0.5, {"leg_l": swing("rotation", 0, 30, 0.5), "leg_r": swing("rotation", 0, -30, 0.5)}),
        # Puff: the pod swells and the snout comes up. Spit: it flattens at once.
        "puff": once(1.5, {"body": {"scale": key((0, [1, 1, 1]), (1.5, [1.25, 1.2, 1.25]))},
                           "pipe": {"rotation": key((0, [0, 0, 0]), (0.5, [15, 0, 0]), (1.5, [15, 0, 0]))}}),
        "spit": once(0.3, {"body": {"scale": key((0, [1.25, 1.2, 1.25]), (0.1, [0.9, 0.9, 0.9]), (0.3, [1, 1, 1]))},
                           "pipe": {"scale": key((0, [1, 1, 1.4]), (0.3, [1, 1, 1]))}}),
    },
    "coppermite": {
        "idle": loop(1.0, {"feelers": swing("rotation", 1, 10, 1.0)}),
        "walk": loop(0.3, {"legs": swing("rotation", 1, 20, 0.3)}),
        # Sniff: feelers at the wire, then the head works at it for the three seconds of the chew. Gnaw: the bite.
        "sniff": once(3.0, {"feelers": {"rotation": key((0, [0, 0, 0]), (0.25, [25, 0, 0]), (3.0, [25, 0, 0]))},
                            "head": {"rotation": key((0, [0, 0, 0]), (0.5, [15, 0, 0]), (1.0, [0, 0, 0]), (1.5, [15, 0, 0]),
                                                     (2.0, [0, 0, 0]), (2.5, [15, 0, 0]), (3.0, [0, 0, 0]))}}),
        "gnaw": once(0.3, {"head": {"rotation": key((0, [0, 0, 0]), (0.1, [30, 0, 0]), (0.3, [0, 0, 0]))},
                           "body": {"scale": key((0, [1, 1, 1]), (0.15, [1.2, 1.3, 1.2]), (0.3, [1, 1, 1]))}}),
    },
}

# form: (family, ground, band, {tag: colour} field marks, {tag: colour} glow).
SKINS = {
    # Strangler: jungle-vine green, brighter leaves, a noose the brown of old rope.
    "strangler": ("strangler", (72, 104, 48), (52, 78, 36), {"leaves": (96, 140, 56), "noose": (120, 96, 56), "eyes": (20, 24, 16)}, {}),
    # Thorn Piper: a dry seed-pod tan, a pale reed snout, a green tuft.
    "thorn_piper": ("thorn_piper", (126, 112, 58), (94, 82, 42), {"pipe": (188, 172, 108), "crest": (84, 128, 52),
                                                                 "eyes": (24, 20, 16), "leg": (92, 70, 44)}, {}),
    # Coppermite: new-coin copper, legs darker, feelers gone verdigris.
    "coppermite": ("coppermite", (196, 112, 72), (150, 82, 52), {"feelers": (88, 170, 140), "eyes": (24, 20, 18),
                                                               "legs": (112, 62, 44)}, {}),
}

RENDER = {
    "strangler": ("strangler", 0.0, "1.0F", "StranglerEntity"),
    "thorn_piper": ("thorn_piper", 0.4, "1.0F", "ThornPiperEntity"),
    "coppermite": ("coppermite", 0.2, "CanopyParts.COPPERMITE_SCALE", "CoppermiteEntity"),
}

POSES = """strangler: posed() is hanging from a bough, and the model is built that way (the knot at the top of its 2-block box), so posed needs no change; NOT posed (fallen, nothing to hang from) should lie in a heap: turn the model 90 degrees on x about the body bone or squash root to scale y 0.25 on the ground.
thorn_piper:
coppermite: """

# id: name, taxon, role, acts, band, habitat, weaknesses, lore, behaviour, rare, ledger place, ledger verb
F = {
    "strangler": ("Strangler", "Laqueovitis suspensa", "common", [3, 4], [200, 280], "strangler", ["blades", "fire"],
        "A vine that is not one. It hangs among the real ones with a loop at its end and waits for the path to bring it something. The only honest thing about it is that it moves when the air does not.",
        "Hangs still from leaves or a roof. Walk beneath and it lets itself down, takes you up off the ground and squeezes. Cut the vine and it drops you for good. Look up first: it sways with no wind.", False,
        "Jungle (tag exile_frontier:strangler_habitat): spawns in any light under leaves or a roof four to twelve blocks overhead, and hangs there",
        "Hoist — hangs posed as a vine; reaches for three quarters of a second at a player within a block and a quarter of the line under it, then lifts them up to three blocks and holds them four seconds, squeezing each second. The vine is a part that breaks and frees them; breaking the block it hangs from drops it."),
    "thorn_piper": ("Thorn Piper", "Laqueovitis fistulans", "skirmisher", [3, 4], [200, 280], "strangler", ["blunt", "fire"],
        "The Strangler's seed, which walks. It is a pod on two root feet with a hollow stem for a nose, and it has one note and one use for it. Where it has been busy, a vine will be along.",
        "Puffs up, then spits a thorn in a straight line. Each thorn that lands slows you more, and at the third you drop what you hold. A wall or a raised shield stops a thorn. Run at it: it cannot spit up close.", False,
        "Jungle (tag exile_frontier:strangler_habitat): spawns in ones and twos in any light",
        "Dart — puffs for a second and a half, then a thorn flies straight up to fourteen blocks. Each that lands deepens Slowness by a level for eight seconds; at the third the main-hand stack drops at the target's feet. Cover or a raised shield blocks it, milk clears the count, and it cannot spit within five blocks."),
    "coppermite": ("Coppermite", "Cuprophaga filaria", "swarm", [3, 5], [200, 360], "coppermite", ["blunt", "lightning"],
        "A wire louse the colour of a new coin. It has no quarrel with anyone. It wants what runs in the wire, gets it all at once, and is not improved by it.",
        "Goes for live wire, not for you. It chews for three seconds, the wire pops loose and the mite dies of the spark. It needs an open side to stand at and the dark to work in. Bury the run, light it, or keep a cat.", False,
        "Anywhere wired (tag exile_frontier:coppermite_habitat): spawns in threes and fours in the dark within eight blocks of redstone dust or pack wire",
        "Gnaw — walks to the nearest powered wire block (tag exile_frontier:coppermite_gnaws) with an open side and block light under 8, chews three seconds, then the wire drops as an item (mob griefing permitting) and the mite dies. Flees cats; one blow kills it."),
}

HABITAT = {
    "strangler": {"required": ["minecraft:jungle", "minecraft:sparse_jungle", "minecraft:bamboo_jungle"],
                  "optional": ["exile_wilderness:tepui"]},
    "coppermite": {"required": ["minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:forest",
                                "minecraft:birch_forest", "minecraft:dark_forest", "minecraft:taiga", "minecraft:savanna",
                                "minecraft:desert", "minecraft:swamp", "minecraft:jungle", "minecraft:snowy_plains",
                                "minecraft:windswept_hills", "minecraft:badlands", "minecraft:river", "minecraft:beach",
                                "minecraft:dripstone_caves", "minecraft:lush_caves"],
                   "optional": ["exile_wilderness:hedgerow_country", "exile_wilderness:hay_meads", "exile_wilderness:orchard_vale",
                                "exile_wilderness:chalk_downs", "exile_wilderness:heathmoor"]},
}

SPAWNS = {
    "strangler_spawns": ("strangler", [("strangler", 12, 1, 2), ("thorn_piper", 8, 1, 2)]),
    "coppermite_spawns": ("coppermite", [("coppermite", 4, 3, 4)]),
}

TAGS = {
    "block/coppermite_gnaws": {"required": ["minecraft:redstone_wire"],
                               "optional": ["exile_core:wire_bundle", "exile_core:signal_bundle"]},
}

LOOT = {
    "strangler": [("minecraft:vine", 1, 2), ("minecraft:string", 0, 2)],
    "thorn_piper": [("minecraft:bamboo", 1, 2), ("minecraft:stick", 0, 2)],
    "coppermite": [("minecraft:raw_copper", 0, 1)],
}

GENERA = [
    ("Laqueovitis", "Plantae", "Magnoliopsida", "Vitales", "Laqueovitaceae"),
    ("Cuprophaga", "Animalia", "Insecta", "Psocodea", "Cuprophagidae"),
]

ANATOMY = [
    ("Laqueovitis", "arm", "Noose", "a loop at the end, the right size"),
    ("Laqueovitis", "mouth", "Pipe", "the seed's hollow stem; one note"),
    ("Laqueovitis", "foot", "Root feet", "two, on the seed; the vine needs none"),
    ("Cuprophaga", "head", "Feelers", "gone green; point at whatever is live"),
    ("Cuprophaga", "mouth", "Jaws", "for copper, and nothing softer"),
    ("Cuprophaga", "leg", "Legs", "six, all in a hurry"),
]

ACCOUNTS = {
    "Laqueovitis suspensa": "A climbing plant of the jungle canopy that hangs a single looped stem over paths. It lifts what walks beneath it a short way off the ground and holds it there, to no purpose the survey could establish. Cut, it lets go at once. It can be told from a true vine by its swaying on a still day, which the survey's botanist noted from the air.",
    "Laqueovitis fistulans": "The seed of the strangling vine, which has feet and does not wait to fall. It blows thorns through a hollow stem with fair aim and great patience. A person stuck with three puts down whatever they were carrying, and the seed appears to consider this the point.",
    "Cuprophaga filaria": "A louse of wired places, copper-coloured, the length of a finger joint. It ignores people entirely and makes for the nearest live wire, which it bites through. The current then passes through the louse. The colony has not learned from this, there being no one left to tell it.",
}

PROBLEMS = [
    {"id": "canopy-noose", "act": 3,
     "problem": "Walk a jungle path where a Strangler hangs among the vines and hoists whoever passes beneath it.",
     "test": "a Strangler posed under leaves five blocks up; the player walks within a block and a quarter of the line under it",
     "roads": [
         {"lens": "fight", "how": "Cut the vine while it holds you: it is in reach, and once it breaks it drops you and can lift no one.", "verb": "cut the vine", "by": ["tconstruct:tools"]},
         {"lens": "knowledge", "how": "Look up. A real vine hangs still; this one sways with no wind. Walk round it or shoot it down.", "verb": "spot the sway", "by": ["minecraft:terrain"]},
         {"lens": "build", "how": "Break the leaves or the block it hangs from and it falls, harmless until it finds another bough.", "verb": "fell its bough", "by": ["minecraft:terrain"]},
     ],
     "notes": "docs/plans/mob-rosters.md, Act 3 threat verb Hoist."},
    {"id": "thorn-darts", "act": 3,
     "problem": "Keep hold of your tool while a Thorn Piper spits thorns from range: each slows more, and the third makes you drop what you hold.",
     "test": "a Thorn Piper with a clear line to the player between five and fourteen blocks; the player holds an item in the main hand",
     "roads": [
         {"lens": "gear", "how": "Raise a shield when it puffs up: the thorn is a plain blow and the shield takes it.", "verb": "block the thorn", "by": ["tconstruct:tools"]},
         {"lens": "build", "how": "Step behind a block or a trunk for the second and a half it puffs: the thorn flies straight and stops at cover.", "verb": "take cover", "by": ["minecraft:building"]},
         {"lens": "move", "how": "Run at it. Within five blocks it cannot spit and only backs away.", "verb": "close in", "by": ["minecraft:terrain"]},
         {"lens": "alchemy", "how": "Drink milk: the count is the Slowness itself, and it starts again from nothing.", "verb": "clear the slowing", "by": ["minecraft:terrain"]},
     ],
     "notes": "docs/plans/mob-rosters.md, Act 3 threat verb Dart. The dropped stack lies at the player's feet and can be picked up after two seconds."},
    {"id": "gnawed-wire", "act": 3,
     "problem": "Keep a powered line running where Coppermites come in the dark to chew live wire loose.",
     "test": "powered redstone dust on open ground in block light under 8, a Coppermite within eight blocks, mob griefing on",
     "roads": [
         {"lens": "build", "how": "Run the wire behind or inside blocks: a mite needs an open side to stand at.", "verb": "bury the run", "by": ["minecraft:building"]},
         {"lens": "tech", "how": "Light the line. They will not chew wire in block light of 8 or more.", "verb": "light the run", "by": ["minecraft:building"]},
         {"lens": "husbandry", "how": "Keep a cat by the works: mites will not come within eight blocks of one.", "verb": "keep a cat", "by": ["minecraft:terrain"]},
         {"lens": "fight", "how": "Step on them. One blow each, and each mite that does bite dies of it and leaves the wire lying to lay again.", "verb": "squash them", "by": ["tconstruct:tools"]},
     ],
     "notes": "docs/plans/mob-rosters.md, Act 3 threat verb Gnaw. The plan's answers (insulated or bronze-cased wire, a Spark post) wait on those blocks; the wire tiles exile_core:wire_bundle and signal_bundle are in the tag exile_frontier:coppermite_gnaws."},
]
