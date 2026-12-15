# The Castings (docs/plans/mob-rosters.md, Act 4): what the Sunken Foundry poured. wilds/CastingsFauna.java.

MODELS = {
    # A hollow iron figure, never finished: a plate bolted front and back, the pouring stub still on its head.
    "cast_husk": ([1.5, 2], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 12, 0], [box("body", [-4, 12, -2], [8, 10, 4])]),
        ("plate", "body", [0, 17, 0], [box("plate", [-5, 13, -3], [10, 8, 1]), box("plate", [-5, 13, 2], [10, 8, 1])]),
        ("head", "body", [0, 22, 0], [box("head", [-3, 22, -3], [6, 6, 6]), box("sprue", [-1, 28, -1], [2, 2, 2])]),
        ("eyes", "head", [0, 25, -3], [box("eyes", [-2, 25, -4], [1, 1, 1]), box("eyes", [1, 25, -4], [1, 1, 1])]),
        ("arms", "body", [0, 21, 0], [box("arms", [-7, 12, -2], [3, 10, 4]), box("arms", [4, 12, -2], [3, 10, 4])]),
        ("legs", "body", [0, 12, 0], [box("legs", [-4, 0, -2], [4, 12, 4]), box("legs", [0, 0, -2], [4, 12, 4])]),
    ]),
    # A squat casting whose right arm is a long ladle held out ahead, the cup brim-full and glowing.
    "pourer": ([1.5, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 9, 0], [box("body", [-4, 9, -3], [8, 9, 6])]),
        ("head", "body", [0, 18, 0], [box("head", [-3, 18, -3], [6, 5, 6])]),
        ("eyes", "head", [0, 20, -3], [box("eyes", [-2, 20, -4], [1, 1, 1]), box("eyes", [1, 20, -4], [1, 1, 1])]),
        ("ladle", "body", [5, 16, -2], [box("ladle", [4, 15, -10], [2, 2, 8]), box("ladle", [3, 14, -14], [4, 4, 4]),
                                        box("melt", [4, 18, -13], [2, 1, 2])]),
        ("ladle_stump", "body", [5, 16, -2], [box("stump", [4, 15, -3], [2, 2, 1])]),
        ("arm", "body", [-5, 17, 0], [box("arm", [-7, 9, -2], [3, 9, 4])]),
        ("legs", "body", [0, 9, 0], [box("legs", [-4, 0, -2], [3, 9, 4]), box("legs", [1, 0, -2], [3, 9, 4])]),
    ]),
    # A broad casting that carries the two-part mould it came out of against its chest.
    "mouldmaker": ([1.5, 2], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 10, 0], [box("body", [-6, 10, -3], [12, 12, 6])]),
        ("head", "body", [0, 22, 0], [box("head", [-3, 22, -3], [6, 5, 6])]),
        ("eyes", "head", [0, 24, -3], [box("eyes", [-2, 24, -4], [1, 1, 1]), box("eyes", [1, 24, -4], [1, 1, 1])]),
        ("mould", "body", [0, 15, -3], [box("mould", [-5, 11, -8], [10, 8, 5])]),
        ("mould_stump", "body", [0, 15, -3], [box("stump", [-2, 13, -4], [4, 4, 1])]),
        ("arms", "body", [0, 20, 0], [box("arms", [-9, 10, -2], [3, 11, 4]), box("arms", [6, 10, -2], [3, 11, 4])]),
        ("legs", "body", [0, 10, 0], [box("legs", [-5, 0, -2], [4, 10, 4]), box("legs", [1, 0, -2], [4, 10, 4])]),
    ]),
    # A flake of forge scale on four nubs: a flat plate with a smaller one curled on top.
    "clinker": ([1, 0.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 2, 0], [box("body", [-3, 1, -3], [6, 2, 6])]),
        ("flake", "body", [0, 3, 0], [box("flake", [-2, 3, -2], [4, 1, 4])]),
        ("eyes", "body", [0, 2, -3], [box("eyes", [-2, 2, -4], [1, 1, 1]), box("eyes", [1, 2, -4], [1, 1, 1])]),
        ("legs", "body", [0, 1, 0], [box("legs", [-3, 0, -3], [1, 1, 1]), box("legs", [2, 0, -3], [1, 1, 1]),
                                     box("legs", [-3, 0, 2], [1, 1, 1]), box("legs", [2, 0, 2], [1, 1, 1])]),
    ]),
    # Two iron posts for legs, a crossbeam, and the great block that rides on it: an anvil's worth of head.
    "drop_hammer": ([1.5, 1.5], [
        ("root", None, [0, 0, 0], []),
        ("body", "root", [0, 8, 0], [box("body", [-6, 8, -3], [12, 4, 6])]),
        ("ram", "body", [0, 12, 0], [box("ram", [-5, 12, -5], [10, 10, 10])]),
        ("ram_stump", "body", [0, 12, 0], [box("stump", [-3, 12, -3], [6, 3, 6])]),
        ("eyes", "ram", [0, 18, -5], [box("eyes", [-3, 17, -6], [2, 2, 1]), box("eyes", [1, 17, -6], [2, 2, 1])]),
        ("legs", "body", [0, 8, 0], [box("legs", [-6, 0, -2], [4, 8, 4]), box("legs", [2, 0, -2], [4, 8, 4])]),
    ]),
}

CLIPS = {
    "cast_husk": {
        "idle": loop(4.0, {"head": swing("rotation", 1, 5, 4.0)}),
        "walk": loop(1.0, {"legs": swing("rotation", 0, 14, 1.0), "arms": swing("rotation", 0, -10, 1.0)}),
        # An edge rings off it and it rocks back; the plate is struck loose and it staggers.
        "clang": once(0.3, {"body": {"rotation": key((0, [0, 0, 0]), (0.1, [-10, 0, 0]), (0.3, [0, 0, 0]))}}),
        "dent": once(0.5, {"body": {"rotation": key((0, [0, 0, 0]), (0.15, [15, 0, 0]), (0.5, [0, 0, 0]))},
                           "plate": {"position": key((0, [0, 0, 0]), (0.5, [0, -6, 0]))}}),
    },
    "pourer": {
        "idle": loop(3.0, {"ladle": swing("rotation", 0, 3, 3.0)}),
        "walk": loop(0.8, {"legs": swing("rotation", 0, 16, 0.8), "arm": swing("rotation", 0, -12, 0.8)}),
        # Lifts the ladle high and holds it; then turns it over.
        "raise": once(1.25, {"ladle": {"rotation": key((0, [0, 0, 0]), (0.5, [-50, 0, 0]), (1.25, [-50, 0, 0]))}}),
        "pour": once(0.5, {"ladle": {"rotation": key((0, [-50, 0, 0]), (0.2, [20, 0, 90]), (0.5, [0, 0, 0]))}}),
    },
    "mouldmaker": {
        "idle": loop(4.0, {"head": swing("rotation", 1, 5, 4.0)}),
        "walk": loop(1.2, {"legs": swing("rotation", 0, 12, 1.2), "arms": swing("rotation", 0, -8, 1.2)}),
        # Bends over the place with its mould to the floor and holds there; then straightens, arms up.
        "pack": once(4.0, {"body": {"rotation": key((0, [0, 0, 0]), (0.6, [35, 0, 0]), (4.0, [35, 0, 0]))},
                           "mould": {"position": key((0, [0, 0, 0]), (0.6, [0, -3, 0]), (4.0, [0, -3, 0]))}}),
        "stand": once(0.6, {"body": {"rotation": key((0, [35, 0, 0]), (0.6, [0, 0, 0]))},
                            "arms": {"rotation": key((0, [0, 0, 0]), (0.3, [-120, 0, 0]), (0.6, [0, 0, 0]))}}),
    },
    "clinker": {
        "idle": loop(1.5, {"flake": swing("rotation", 1, 8, 1.5)}),
        "walk": loop(0.4, {"body": {"position": key((0, [0, 0, 0]), (0.2, [0, 2, 0]), (0.4, [0, 0, 0]))}}),
        # Rears its flake, then flips flat onto what it hit.
        "hop": once(0.3, {"flake": {"position": key((0, [0, 0, 0]), (0.15, [0, 2, 0]), (0.3, [0, 0, 0]))}}),
        "cling": once(0.3, {"body": {"rotation": key((0, [0, 0, 0]), (0.15, [-90, 0, 0]), (0.3, [0, 0, 0]))}}),
    },
    "drop_hammer": {
        "idle": loop(3.0, {"ram": {"position": key((0, [0, 0, 0]), (1.5, [0, 1, 0]), (3.0, [0, 0, 0]))}}),
        "walk": loop(1.2, {"legs": swing("rotation", 0, 12, 1.2)}),
        # The ram goes up its posts and holds; then it drops.
        "rear": once(1.5, {"ram": {"position": key((0, [0, 0, 0]), (0.6, [0, 6, 0]), (1.5, [0, 6, 0]))}}),
        "slam": once(1.0, {"ram": {"position": key((0, [0, 6, 0]), (0.8, [0, 6, 0]), (1.0, [0, -2, 0]))}}),
    },
}

# form: (family, ground, band, {tag: colour} field marks, {tag: colour} glow).
SKINS = {
    # Cast Husk: raw grey iron, a rust-brown plate, the sprue paler where it was snapped.
    "cast_husk": ("cast_husk", (96, 96, 100), (70, 70, 76), {"plate": (124, 84, 60), "sprue": (150, 150, 154), "eyes": (24, 22, 22)}, {}),
    # Pourer: soot-dark iron; the melt in its ladle the orange of a pour.
    "pourer": ("pourer", (74, 70, 70), (54, 50, 52), {"ladle": (48, 44, 46), "melt": (240, 150, 50), "eyes": (240, 150, 50)},
               {"melt": (252, 176, 64), "eyes": (252, 176, 64)}),
    # Mouldmaker: iron under casting sand; the mould a sand-packed wooden flask.
    "mouldmaker": ("mouldmaker", (104, 98, 90), (78, 74, 68), {"mould": (176, 150, 100), "eyes": (24, 22, 22)}, {}),
    # Clinker: blue-black forge scale, its top flake still dull red.
    "clinker": ("clinker", (52, 54, 62), (36, 38, 44), {"flake": (150, 70, 48), "eyes": (236, 200, 120)}, {"eyes": (244, 210, 130)}),
    # Drop Hammer: black posts, the ram's face worn bright, eyes like a furnace door.
    "drop_hammer": ("drop_hammer", (58, 58, 64), (40, 40, 46), {"ram": (132, 132, 140), "eyes": (236, 120, 40)},
                    {"eyes": (248, 136, 48)}),
}

RENDER = {
    "cast_husk": ("cast_husk", 0.4, "1.0F", "CastHuskEntity"),
    "pourer": ("pourer", 0.4, "1.0F", "PourerEntity"),
    "mouldmaker": ("mouldmaker", 0.7, "CastingsParts.MOULDMAKER_SCALE", "MouldmakerEntity"),
    "clinker": ("clinker", 0.2, "1.0F", "ClinkerEntity"),
    "drop_hammer": ("drop_hammer", 0.9, "CastingsParts.DROP_HAMMER_SCALE", "DropHammerEntity"),
}

POSES = """
cast_husk: posed() (also dented()) means its plate has been knocked off: hide the "plate" bone.
drop_hammer: posed() (also stuck()) means it sits driven into the floor after a stamp: "root" position [0, -4, 0] and "ram" position [0, -2, 0].
pourer:
mouldmaker:
clinker:
"""

# id: name, taxon, role, acts, band, habitat, weaknesses, lore, behaviour, rare, ledger place, ledger verb
F = {
 "cast_husk": ("Cast Husk", "Fusilis vacuus", "common", [4, 5], [280, 360], "castings", ["blunt", "piercing"],
  "A hollow iron figure the Foundry poured and never finished. The pouring stub is still on its head. Nobody told it what it was for, so it does what the others do.",
  "A sword or an axe rings off its plate and does very little. A mace, a hammer, a war pick or an arrow goes through. Three such blows knock the plate off, and then anything bites.", False,
  "The Sunken Foundry (stand-in tag exile_frontier:castings_habitat until the Foundry's own rosters name it): in ones and twos, in any light",
  "Plate — a blow from a held blade (item tag exile_frontier:glances_off_plate) does a fifth of its damage, with a clang and sparks; any other blow lands whole, and three of them knock the plate off so that edges bite too. A mace or a war pick answers it."),
 "pourer": ("Pourer", "Fusilis fundens", "skirmisher", [4, 5], [280, 360], "castings", ["ice", "blunt"],
  "A squat casting with a ladle for an arm, always full. It was made to fill moulds. There are no moulds left where it walks, and it has not been told.",
  "Lifts its ladle, then tips molten metal on the floor where you stood. The puddle burns for a few seconds and sets into a lump of ore. Water quenches it at once. Break the ladle and it can pour nothing.", False,
  "The Sunken Foundry (stand-in tag exile_frontier:castings_habitat): alone, in any light",
  "Pour — lifts its ladle for a second and a quarter, then leaves a puddle three blocks square where its target stood: it burns whoever stands in it for five seconds, then sets into one raw ore. Water in or beside it, rain or a splash bottle quenches it at once; the ladle is a part that breaks."),
 "mouldmaker": ("Mouldmaker", "Fusilis formator", "bruiser", [4, 6], [280, 450], "castings", ["blunt"],
  "A broad casting that carries the mould it came out of and will not put it down. When one of the others falls it goes and sees to it. It is the only one of them that seems to mind.",
  "When a Cast Husk falls it leaves the fight, walks to the place, bends over it a long while, and a new Husk stands up. Kill it first, or break its mould.", False,
  "The Sunken Foundry (stand-in tag exile_frontier:castings_habitat): alone, in any light",
  "Recast — walks to where a Cast Husk fell in the last minute within 24 blocks, bends over the place for four seconds, and a new Husk stands up there (it drops nothing). Kill the Mouldmaker first; the mould is a part that breaks."),
 "clinker": ("Clinker", "Scoriola saliens", "swarm", [4, 5], [280, 360], "castings", ["ice", "blades"],
  "A flake of forge scale that has learned to hop. It wants to be part of something made of iron, and it is not particular about whether the iron agrees.",
  "Hops onto a dented Husk and becomes its plate again. With no Husk to mend it clings to you and slows you, more for each one. Water washes them off and hurts them. Sweep them.", False,
  "The Sunken Foundry (stand-in tag exile_frontier:castings_habitat): in fours to sixes, in any light",
  "Scale — goes first to a dented or hurt Cast Husk within eight blocks and is spent re-plating it; otherwise each one that clings adds a level of slowing, up to four. Water, rain or a splash bottle washes the slowing off and hurts the Clinker; a sweeping blow clears a swarm."),
 "drop_hammer": ("Drop Hammer", "Malleator cadens", "bruiser", [4, 6], [450, 550], "castings", ["piercing"],
  "Two posts and the block that rides between them, loose from whatever floor it was bolted to. It was built to come down on things. It is very good at it and has no other interests.",
  "Lifts its ram, goes up, and comes down like an anvil on the spot where you stood. Then it sits stuck in the floor for a few seconds, and blows tell. It needs headroom: under a low roof it cannot stamp.", True,
  "The Sunken Foundry (stand-in tag exile_frontier:castings_habitat): a rare spawn, alone",
  "Stamp — lifts its ram for a second and a half, then leaps and lands on where its target stood, a heavy blow to everyone within two and a half blocks; then it is stuck for three seconds and takes half again from every blow. It needs four clear blocks over its head and its target's. The ram is a part that breaks. The Sunken Foundry's rare spawn, banded two acts up as a not-yet."),
}

# Stand-in: the Foundry forbids world spawns and keeps its own rosters (exile/foundry_spawns/*.json); see the report.
HABITAT = {"castings": {"required": ["minecraft:basalt_deltas"], "optional": []}}

SPAWNS = {"castings_spawns": ("castings", [("cast_husk", 20, 1, 2), ("pourer", 10, 1, 1), ("mouldmaker", 5, 1, 1),
                                           ("clinker", 12, 4, 6), ("drop_hammer", 1, 1, 1)])}

TAGS = {
    "item/glances_off_plate": {"required": ["#minecraft:swords", "#minecraft:axes"], "optional": ["#exile_core:weapons/blades"]},
    "item/poured_ore": {"required": ["minecraft:raw_iron", "minecraft:raw_copper", "minecraft:raw_gold"],
                        "optional": ["create:raw_zinc", "tfmg:raw_lead"]},
}

LOOT = {
    "cast_husk": [("minecraft:iron_nugget", 1, 3)],
    "pourer": [("minecraft:raw_iron", 0, 1), ("minecraft:charcoal", 0, 2)],
    "mouldmaker": [("minecraft:sand", 1, 3), ("minecraft:clay_ball", 1, 3)],
    "clinker": [("minecraft:iron_nugget", 0, 1)],
    "drop_hammer": [("minecraft:iron_ingot", 2, 4), ("minecraft:chain", 1, 2)],
}

GENERA = [("Fusilis", "Automata", "Artificia", "Fusoriformes", "Fusilidae"),
          ("Scoriola", "Automata", "Artificia", "Fusoriformes", "Scoriolidae"),
          ("Malleator", "Automata", "Artificia", "Fusoriformes", "Malleatoridae")]

ANATOMY = [("Fusilis", "head", "Sprue", "the stub where it was poured, never filed off"),
           ("Fusilis", "belly", "Plate", "turns an edge; does not turn a hammer"),
           ("Fusilis", "arm", "Arms", "one of them, in some, is a ladle"),
           ("Scoriola", "back", "Flake", "still warm"),
           ("Scoriola", "foot", "Nubs", "four, for hopping"),
           ("Scoriola", "eye", "Eyes", "it should not have these"),
           ("Malleator", "head", "Ram", "the whole of the animal, in practice"),
           ("Malleator", "leg", "Posts", "guide the ram, and occasionally walk"),
           ("Malleator", "eye", "Eyes", "set in the ram, and looking down")]

ACCOUNTS = {
 "Fusilis vacuus": "A hollow iron figure of the Sunken Foundry, cast in one pour and abandoned at that stage. Swords ring off it to no purpose. The survey's smith dented one with a mallet in three strokes and was unbearable about it for a week.",
 "Fusilis fundens": "A casting with a ladle in place of one arm, which it empties on the floor near visitors. The metal sets in a few seconds into something worth picking up. A bucket of water hastens this. It refills by means the survey did not stay to observe.",
 "Fusilis formator": "A broad casting that carries its own mould. When a Husk falls it attends the spot, and shortly there is a Husk again. Deprived of the mould it can only stand over the place, which it does, for some time.",
 "Scoriola saliens": "A hopping flake of forge scale. It settles on damaged castings and becomes part of them. Failing that it settles on travellers, who become slower. It dislikes water more than anything the survey has catalogued, including cats.",
 "Malleator cadens": "A drop hammer that has left its foundations. It rises and descends on whatever stood beneath it a moment before, then spends a while extracting itself from the floor. It cannot operate under a low ceiling. The survey now takes its lunch in corridors.",
}

PROBLEMS = [
 {"id": "plated-husk", "act": 4, "problem": "Kill a Cast Husk whose plate turns a sword or an axe.",
  "test": "a Cast Husk with its plate on, struck with a held item in exile_frontier:glances_off_plate: the blow does a fifth of its damage",
  "roads": [
   {"lens": "gear", "how": "Carry a mace, a hammer or a war pick: a blunt or pointed blow lands whole, and three knock the plate off.", "verb": "dent the plate", "by": ["tconstruct:tools"]},
   {"lens": "fight", "how": "Shoot it: an arrow or a bolt is not an edge and goes through.", "verb": "shoot through", "by": ["tconstruct:tools"]},
   {"lens": "people", "how": "One of the party dents the plate off and the swords finish it; kill the Clinkers before they plate it again.", "verb": "open it for the blades", "by": ["tconstruct:tools"]}],
  "notes": "docs/plans/mob-rosters.md, Act 4 threat verb Plate."},
 {"id": "molten-floor", "act": 4, "problem": "Hold a Foundry hall while a Pourer keeps tipping burning puddles onto the floor you stand on.",
  "test": "a puddle three blocks square under the player for 100 ticks, hot-floor damage and fire every half second",
  "roads": [
   {"lens": "build", "how": "Carry a water bucket: water in or beside the puddle sets it at once, and a Pourer will not pour onto a wet floor.", "verb": "quench it", "by": ["minecraft:terrain"]},
   {"lens": "alchemy", "how": "Throw a splash bottle of water to set every puddle near where it breaks, or drink Fire Resistance and stand in it.", "verb": "splash it", "by": ["exile_core:alchemy"]},
   {"lens": "fight", "how": "Break the ladle arm and it can pour nothing.", "verb": "break the ladle", "by": ["tconstruct:tools"]},
   {"lens": "move", "how": "It marks where you stood when the ladle went up: step off the mark.", "verb": "step off", "by": ["minecraft:terrain"]}],
  "notes": "docs/plans/mob-rosters.md, Act 4 threat verb Pour. A cooled puddle leaves one raw ore (item tag exile_frontier:poured_ore)."},
 {"id": "recast-husks", "act": 4, "problem": "Clear a hall of Cast Husks while a Mouldmaker stands each fallen one up again.",
  "test": "a Cast Husk killed within 24 blocks of a Mouldmaker with its mould whole: a new Husk stands there 80 ticks after it arrives",
  "roads": [
   {"lens": "fight", "how": "Kill the Mouldmaker first; it is slow and leaves the fight to walk to the fallen.", "verb": "kill it first", "by": ["tconstruct:tools"]},
   {"lens": "gear", "how": "Break the mould it carries and it can stand nothing up.", "verb": "break the mould", "by": ["tconstruct:tools"]},
   {"lens": "build", "how": "Wall it off from where the Husk fell: after a minute the place is past recasting.", "verb": "wall it off", "by": ["minecraft:building"]}],
  "notes": "docs/plans/mob-rosters.md, Act 4 threat verb Recast. A recast Husk drops nothing."},
 {"id": "clinging-scale", "act": 4, "problem": "Keep moving, and keep the Husks dented, while Clinkers cling to you and re-plate them.",
  "test": "four Clinker hits on a dry player: Slowness IV; a Clinker touching a dented Husk: the plate is back",
  "roads": [
   {"lens": "build", "how": "Stand in water or pour a bucket at your feet: they cannot cling to someone wet, the slowing washes off, and water hurts them.", "verb": "wash them off", "by": ["minecraft:terrain"]},
   {"lens": "fight", "how": "Sweep them: they have almost no health and come in a bunch.", "verb": "sweep the swarm", "by": ["tconstruct:tools"]},
   {"lens": "alchemy", "how": "A splash bottle of water hurts every Clinker it wets and washes the slowing off whoever stands there.", "verb": "splash them", "by": ["exile_core:alchemy"]}],
  "notes": "docs/plans/mob-rosters.md, Act 4 threat verb Scale."},
 {"id": "falling-hammer", "act": 4, "problem": "Survive a Drop Hammer that comes down on wherever you were standing.",
  "test": "a Drop Hammer three to twelve blocks from the player with four clear blocks over both: 30 ticks later it lands on the marked spot",
  "roads": [
   {"lens": "build", "how": "Fight it under a low roof, or set blocks over your head: without four clear blocks above it and you it cannot stamp.", "verb": "roof yourself", "by": ["minecraft:building"]},
   {"lens": "move", "how": "Step off the mark when the ram goes up, then hit it while it sits stuck in the floor.", "verb": "step off and strike", "by": ["minecraft:terrain"]},
   {"lens": "gear", "how": "Break the ram and it cannot stamp at all.", "verb": "break the ram", "by": ["tconstruct:tools"]}],
  "notes": "docs/plans/mob-rosters.md, Act 4 rare spawn, threat verb Stamp."},
]
