"""The alchemy roster's second wave (Ian, 29 Nov 2026: "I want A TON of stuff ... dozens of potions and options").

Imported by gen_alchemy.py. It adds every Terraria potion the first roster dropped (Genderchange: Turnabout; Red Potion:
Ruddle), the brews Ian picked from the first proposals, and dozens more, each with one verb no other brew has and a
system it plugs into. It also adds three bases, each its own map: brine (the sea), milk (tonics for animals) and
gravewater (thrown curses, where restorative excess curdles instead of toxic).

Effects that vanilla can already do (mob effects, attribute modifiers) work as soon as the data loads. "custom" effects
are recorded on the player for their own system to read (AlchemyEffects.level); "instant" actions the build doesn't
know yet cue a refusal. Both are tracked as issues until their systems read them.
"""

# Extra bases: id -> map settings. Nodes on these maps are only their own (unlike tincture, which holds water's too).
BASES = {
    "brine": dict(act=1, radius=10, scale=1.5, fill="#exile_core:alchemy_bases/brine",
                  comment="Brine base (Act 1, Core's brine: water and salt stirred in a Create mixer, #1246): brews for the sea, boats and fishing.",
                  curdles=[(-5, -5, 1.4), (-7.5, -2, 1.1), (2, -7.5, 1.0)]),
    "milk": dict(act=1, radius=10, scale=1.5, fill="#exile_core:alchemy_bases/milk",
                 comment="Milk base (Act 1, a bucket of milk): tonics fed or splashed on animals, for husbandry.",
                 curdles=[(-5, -5, 1.4), (-2.5, -7.5, 1.1), (-7.5, -2.5, 1.1)]),
    "gravewater": dict(act=5, radius=14, scale=1.7, fill="#exile_core:alchemy_bases/gravewater",
                       comment="Gravewater base (Act 5, Tinkers' liquid soul, the stand-in for water from the Dissonance's edge): "
                               "thrown curses and dark draughts. "
                               "Here restorative excess curdles, so the patches sit north.",
                       curdles=[(0, 8, 1.6), (4.5, 9.5, 1.3), (-4.5, 9.5, 1.3), (8, 4, 1.1)]),
}

# id: (placeholder items, legs, element, display name). Existing species or drops; none is single-use.
INGREDIENTS = {
    "nautilus_shell": (["minecraft:nautilus_shell"], [(-1, 1.5), (0.5, 1)], None, "Nautilus shell"),
    "ink_sac": (["minecraft:ink_sac"], [(-1, -1), (-0.5, -0.5)], None, "Ink sac"),
    "phantom_membrane": (["minecraft:phantom_membrane"], [(-2, 0.5), (0.5, 0.5)], None, "Phantom membrane"),
    "silver_dust": (["#c:dusts/silver", "#c:nuggets/silver"], [(0, 1.5), (1, -0.5)], None, "Silver dust"),
    "spider_silk": (["minecraft:string", "minecraft:cobweb"], [(-1, 0), (0, -0.5)], None, "Spider silk"),
    # Quark's critters (#972, Ian 30 Nov): each keys one verb no other ingredient gives. The crab walks sideways
    # (Sidestep, on brine); the wraith's soul bead sees what hunts you (Soulsight, on gravewater).
    "crab_shell": (["quark:crab_shell"], [(3, 1), (1.5, 1)], None, "Crab shell"),
    "soul_bead": (["quark:soul_bead"], [(3, 1), (2.5, 2)], None, "Soul bead"),
    # -- mob drops whose own gear or vanilla potion the pack cut (#1133, purpose audit group 1). Each is a real drop, not
    # a placeholder, with a path of its own; most key one brew whose verb is the drop's (several are the very Alex's Mobs
    # effects their potions gave), the rest are roads to brews that already exist (rule 13).
    "cockroach": (["alexsmobs:cockroach_wing", "alexsmobs:cockroach_ootheca"], [(1, 1), (-0.5, 1)], None, "Cockroach"),
    "dropbear_claw": (["alexsmobs:dropbear_claw"], [(-1, 2.5)], None, "Dropbear claw"),
    "gazelle_horn": (["alexsmobs:gazelle_horn"], [(2.5, 1), (0, 1)], None, "Gazelle horn"),
    "tarantula_hawk_wing": (["alexsmobs:tarantula_hawk_wing"], [(0.5, -1.5), (1, -0.5)], None, "Tarantula hawk wing"),
    "mosquito_blood": (["alexsmobs:blood_sac"], [(-1, -1.5), (-1, 0.5)], None, "Mosquito blood"),
    "warped_muscle": (["alexsmobs:warped_muscle"], [(-2, 0), (0, -1.5)], None, "Warped muscle"),
    "bone_serpent_tooth": (["alexsmobs:bone_serpent_tooth"], [(-2, -1), (-1, 0)], None, "Bone serpent tooth"),
    "bear_dust": (["alexsmobs:bear_dust"], [(0, 1), (-1, 1)], None, "Bear dust"),
    "withering_dust": (["enderzoology:withering_dust"], [(0, -2), (-1.5, -0.5)], None, "Withering dust"),
    "enderman_tooth": (["endermanoverhaul:enderman_tooth"], [(0, -1.5), (1.5, -1.5)], None, "Enderman tooth"),
    # roads only: each reaches brews that exist, on a path no other ingredient takes
    "crab_claw": (["friendsandfoes:crab_claw"], [(1.5, 0), (0, 1)], None, "Crab claw"),  # reach: Lunge, Mason's
    "barnacle_tooth": (["friendsandfoes:barnacle_tooth"], [(-1.5, 2), (0.5, 0.5)], None, "Barnacle tooth"),  # the sea: Kelp, Diver's
    "penguin_feather": (["friendsandfoes:penguin_feather"], [(-1, 1), (-1, 1), (0.5, 0)], None, "Penguin feather"),  # cold: Hearthblood
    "exanimate_essence": (["twilightforest:exanimate_essence"], [(-1, 2), (-1, 2), (0, 1)], None, "Exanimate essence"),  # Arcana
    # -- the afflictions' own things (#3060): Vampirism's and Werewolves' reagents brew our draughts instead of theirs.
    # Wolfsbane ends where gravebell does and the fang where raw meat does, so the draughts keep their spots.
    "wolfsbane": (["werewolves:wolfsbane"], [(-1.5, -1), (-0.5, -1.5)], None, "Wolfsbane"),
    "vampire_fang": (["vampirism:vampire_fang"], [(0.5, -1.5), (0.5, 0.5)], None, "Vampire fang"),
    "blessed_salt": (["vampirism:holy_salt"], [(-1, 1.5), (-0.5, 1.5)], None, "Blessed salt"),
}

D, F, C = "draught", "flask", "coating"
def att(id_, amount, op="add_value"):
    return dict(id=id_, amount=amount, operation=op)


def add(eff, ing):
    ing.update(INGREDIENTS)
    flask = dict(seconds=20, charges=3)

    # -- completing Terraria
    eff("turnabout_draught", D, 2, ["meadowsweet", "chime_lily"], "Turnabout tonic",
        "Splashed on a resting animal: ready to breed again",
        instant="turnabout", base="milk")
    eff("ruddle", D, 3, ["gravebell", "cinderbloom"], "Ruddle",
        "Three random draughts outside tolerance, and three banes",
        instant="ruddle", at=(-7.2, -7.2))

    # -- the body and its needs (water, tincture)
    eff("purging_draught", D, 1, ["yarrow", "bone_ash"], "Purging draught", "Cures food poisoning and clears Poison and Wither", instant="purge")
    eff("vigil_draught", D, 1, ["coffee_beans", "nightlace"], "Vigil draught",
        "Holds off the need to sleep through one night; you sleep longer the next", seconds=600, custom=True)
    eff("clearbreath_draught", D, 3, ["kelp", "lichen"], "Clearbreath draught",
        "Polluted air builds no lung sickness", seconds=480, custom=True)
    eff("earthing_draught", D, 3, ["quicklime", "chime_lily"], "Earthing draught",
        "Working Resonance machines builds no Resonance sickness", seconds=480, custom=True)
    eff("springheel_draught", D, 1, ["rabbit_foot", "deer_sinew"], "Springheel draught", "Jump higher",
        seconds=300, attribute=att("minecraft:generic.jump_strength", 0.1))
    eff("goatstep_draught", D, 1, ["goat_horn", "deer_sinew"], "Goatstep draught", "Step up full blocks without jumping",
        seconds=300, attribute=att("minecraft:generic.step_height", 0.6))
    eff("surefoot_draught", D, 1, ["deer_sinew", "bone_ash"], "Surefoot draught",
        "Full speed through mud, snow, soul sand and bushes", seconds=300, attribute=att("minecraft:generic.movement_efficiency", 1.0))
    eff("prowlers_draught", D, 2, ["nightlace", "deer_sinew"], "Prowler's draught", "Sneak at nearly walking speed",
        seconds=300, attribute=att("minecraft:player.sneaking_speed", 0.4))
    eff("moonstep_draught", D, 4, ["starmoss", "chicken_feather"], "Moonstep draught", "Half gravity: long, floating jumps",
        seconds=180, attribute=att("minecraft:generic.gravity", -0.04))
    eff("soaring_draught", D, 4, ["stormbloom", "sugar"], "Soaring draught",
        "Under open sky an updraft rises under your paraglider", seconds=180, custom=True)  # #2704
    eff("shrinking_draught", D, 3, ["truffle", "eel_slime"], "Shrinking draught", "Shrink to half size, to fit through one-block gaps",
        seconds=180, attribute=att("minecraft:generic.scale", -0.5, "add_multiplied_base"))
    eff("growing_draught", D, 5, ["truffle", "goat_milk"], "Growing draught", "Grow half again: longer reach and stride, a bigger target",
        seconds=180, attribute=att("minecraft:generic.scale", 0.5, "add_multiplied_base"))

    # -- senses and the world
    eff("stillwing_draught", D, 1, ["meadowsweet", "glow_berries"], "Stillwing draught",
        "Critters and bugs don't flee from you, so you can catch them by hand or net", seconds=300, custom=True)
    eff("dowsing_draught", D, 1, ["rainleaf", "copperleaf"], "Dowsing draught",
        "Groundwater and springs show through the ground within 32 blocks", seconds=300, custom=True)
    eff("weatherglass_draught", D, 1, ["rainleaf", "starmoss"], "Weatherglass draught",
        "Shows the weather to come around you",
        seconds=180, custom=True)
    eff("lodestar_draught", D, 2, ["magnetite_dust", "sunwort"], "Lodestar draught",
        "Your bed and the place you last died show as stars on the horizon", seconds=480, custom=True)
    eff("mothlight_draught", D, 2, ["glow_berries", "honey"], "Mothlight draught",
        "At night, moths, fireflies and bats gather to you", seconds=240, custom=True)
    eff("hive_draught", D, 1, ["honey", "bramble_berries"], "Hive draught",
        "Bees follow you and pollinate what you walk past", seconds=300, custom=True, base="milk")
    eff("quench", D, 1, ["kelp", "frostspine"], "Quench", "Puts out fire on you and every fire around you", instant="quench")
    eff("bats_draught", D, 4, ["sculk_bloom", "glow_berries"], "Bat's draught",
        "Darkness can't take your sight", seconds=300, custom=True)
    eff("empath_draught", D, 2, ["chime_lily", "honey"], "Empath draught",
        "Read a townsperson's mood and wants at a glance", seconds=300, custom=True)
    eff("starwatch_draught", D, 2, ["starmoss", "fallen_star"], "Starwatch draught",
        "Shows where tonight's fallen stars will land", seconds=480, custom=True)
    eff("bloodhound_draught", D, 2, ["raw_meat", "nightlace"], "Bloodhound draught",
        "Creatures you've hit leave a trail you can follow", seconds=300, custom=True)
    eff("coaxing_draught", D, 2, ["rainleaf", "bone_ash"], "Coaxing draught",
        "Splashed on a keystone herb: it blooms now, whatever the hour or weather", instant="coax")
    eff("silvertongue_draught", D, 2, ["gold_dust", "chime_lily"], "Silvertongue draught",
        "Merchants offer you better prices", seconds=300, custom=True)
    eff("scholars_draught", D, 3, ["starmoss", "coffee_beans"], "Scholar's draught",
        "Skills train a quarter faster", seconds=480, custom=True)
    eff("stainwash_draught", D, 4, ["yarrow", "pearl"], "Stainwash draught", "Clears your spell stains", instant="stain_wash")

    # -- flask properties
    eff("quickhand", F, 2, ["coffee_beans", "rabbit_foot"], "Quickhand flask", "Swing faster",
        attribute=att("minecraft:generic.attack_speed", 0.15, "add_multiplied_total"), **flask)
    eff("lunge", F, 3, ["deer_sinew", "cogvine"], "Lunge flask", "Reach a block farther in melee",
        attribute=att("minecraft:player.entity_interaction_range", 1.0), **flask)
    eff("bulwark", F, 3, ["armadillo_scute", "goat_horn"], "Bulwark flask", "Your shield can't be knocked down: axes and shatter oil don't stop your guard", custom=True, **flask)
    eff("draw", F, 3, ["chicken_feather", "deer_sinew"], "Draw flask", "Bows and crossbows draw twice as fast", custom=True, **flask)
    eff("second_wind", F, 2, ["rabbit_foot", "honey"], "Second-wind flask", "Each kill refills your stamina", custom=True, **flask)
    eff("adrenal", F, 4, ["coffee_beans", "ember_pepper"], "Adrenal flask", "Adrenaline builds twice as fast", custom=True, **flask)
    eff("bloodrage", F, 5, ["ember_pepper", "raw_meat"], "Bloodrage flask", "The lower your health, the faster you swing",
        custom=True, **flask)
    eff("bark", F, 3, ["armadillo_scute", "frostspine"], "Bark flask", "Take a fifth less damage",
        mob_effect="minecraft:resistance", **flask)
    eff("ward", F, 2, ["quicklime", "honey"], "Ward flask", "Two hearts of shielding", mob_effect="minecraft:absorption", **flask)
    eff("focus", F, 3, ["chime_lily", "frostspine"], "Focus flask", "Hits don't break your concentration", custom=True, **flask)

    # -- brine: the sea
    B = dict(base="brine")
    eff("saltblood_draught", D, 1, ["kelp", "salmon_roe"], "Saltblood draught",
        "In salt water you breathe, and slowly mend (oceans only)",
        seconds=600, custom=True, **B)
    eff("chum", D, 1, ["raw_meat", "salmon_roe"], "Chum",
        "Thrown into water: fish gather there and bite fast for three minutes", instant="chum", **B)
    eff("tailwind_draught", D, 3, ["chicken_feather", "nautilus_shell"], "Tailwind draught",
        "Boats and gliders go faster, with the wind at your back", seconds=300, custom=True, **B)
    eff("coral_bloom", D, 2, ["bone_ash", "nautilus_shell"], "Coral bloom", "Splash: dead coral nearby comes back to life",
        instant="coral_bloom", **B)
    eff("inkcloud", D, 2, ["ink_sac", "kelp"], "Inkcloud", "Thrown: blinds everything in the cloud",
        seconds=8, mob_effect="minecraft:blindness", **B)
    eff("sidestep_draught", D, 1, ["crab_shell", "kelp"], "Sidestep draught",
        "Sideways like a crab: you strafe half again as fast", seconds=300, custom=True, **B)
    eff("divers_draught", D, 4, ["nautilus_shell", "kelp"], "Diver's draught",
        "See clearly, breathe and mine at full speed underwater", seconds=300, mob_effect="minecraft:conduit_power", **B)

    # -- milk: tonics for animals
    M = dict(base="milk")
    eff("broody_tonic", D, 1, ["chicken_feather", "sunwort"], "Broody tonic",
        "Splashed on hens and ducks: they lay every few minutes for a day", instant="broody", **M)
    eff("fattening_tonic", D, 1, ["earthworm", "goat_milk"], "Fattening tonic", "Splash: young animals nearby grow up at once",
        instant="grow_up", **M)
    eff("placid_tonic", D, 2, ["meadowsweet", "frostspine"], "Placid tonic", "Splash: angry animals nearby forget you",
        instant="placid", **M)
    eff("molting_tonic", D, 2, ["bone_ash", "rabbit_foot"], "Molting tonic",
        "Splash: animals nearby shed a drop now (wool, feathers, scutes, horn), unharmed", instant="molt", **M)
    eff("bellwether_tonic", D, 2, ["goat_horn", "honey"], "Bellwether tonic",
        "Fed to one animal: its herd follows it, so one lead moves them all", instant="bellwether", **M)

    # -- gravewater: thrown curses and dark draughts (mob effects land on every creature a thrown brew hits)
    G = dict(base="gravewater")
    eff("mire_curse", D, 5, ["lichen", "eel_slime"], "Mire curse", "Thrown: everything in the cloud wades as if through mud",
        seconds=10, mob_effect="minecraft:slowness", **G)
    eff("gloom_curse", D, 5, ["ink_sac", "sculk_bloom"], "Gloom curse", "Thrown: darkness closes over everything in the cloud",
        seconds=12, mob_effect="minecraft:darkness", **G)
    eff("ooze_curse", D, 5, ["eel_slime", "pitcher_plant_fluid"], "Ooze curse", "Thrown: struck creatures burst into slimes when they die",
        seconds=30, mob_effect="minecraft:oozing", **G)
    eff("web_curse", D, 5, ["spider_silk", "gravebell"], "Web curse", "Thrown: struck creatures leave cobwebs where they die",
        seconds=30, mob_effect="minecraft:weaving", **G)
    eff("swarm_curse", D, 5, ["lichen", "scorpion_venom"], "Swarm curse", "Thrown: struck creatures spill silverfish when hit",
        seconds=30, mob_effect="minecraft:infested", **G)
    eff("gust_curse", D, 5, ["chicken_feather", "gravebell"], "Gust curse", "Thrown: struck creatures burst into a blast of wind when they die",
        seconds=30, mob_effect="minecraft:wind_charged", **G)
    eff("levity_curse", D, 6, ["phantom_membrane", "gravebell"], "Levity curse", "Thrown: lifts everything in the cloud off the ground",
        seconds=4, mob_effect="minecraft:levitation", **G)
    eff("binding_curse", D, 6, ["goat_horn", "shardglass_dust"], "Binding curse",
        "Thrown: struck creatures can't teleport (Endermen, rift-walkers)", seconds=30, custom=True, **G)
    eff("lichs_draught", D, 6, ["gravebell", "bone_ash"], "Lich's draught", "The undead take you for one of their own",
        seconds=180, custom=True, **G)
    eff("soulsight_draught", D, 5, ["soul_bead", "sculk_bloom"], "Soulsight draught",
        "A minute: hostiles glow through walls, your last death smokes",
        seconds=60, custom=True, **G)

    # -- coatings (oil)
    eff("rime_oil", C, 2, ["frostspine", "polar_bear_fat"], "Rime oil", "Hits chill: the target slows and loses body heat",
        hits=20, on_hit=dict(mob_effect="minecraft:slowness", seconds=4))
    eff("numbing_oil", C, 3, ["copperleaf", "eel_slime"], "Numbing oil", "Hits numb the struck limb, so its next attack lands weak",
        hits=20, on_hit=dict(custom=True))
    eff("sapping_oil", C, 4, ["nightlace", "mercury"], "Sapping oil", "Hits drain a caster's mana", hits=20, on_hit=dict(custom=True))
    eff("hooked_oil", C, 3, ["goat_horn", "cogvine"], "Hooked oil", "Hits pull the target toward you", hits=20, on_hit=dict(custom=True))
    eff("shatter_oil", C, 2, ["quicklime", "crater_beetle_shell"], "Shatter oil", "Hits knock a shield down for three seconds",
        hits=20, on_hit=dict(custom=True))
    eff("tracer_oil", C, 1, ["glow_ink", "glow_berries"], "Tracer oil", "Hits make the target glow through walls",
        hits=30, on_hit=dict(mob_effect="minecraft:glowing", seconds=30))
    eff("silver_oil", C, 2, ["silver_dust", "frostspine"], "Silver oil", "Hits bite the undead harder (silver's bane)",
        hits=20, on_hit=dict(custom=True))
    eff("sleep_oil", C, 3, ["phantom_membrane", "meadowsweet"], "Sleep oil",
        "Three hits put a beast to sleep, for taming or penning", hits=12, on_hit=dict(custom=True))

    # -- the far regions
    eff("rainmaker", D, 8, ["fulgurium_reagent", "rainleaf"], "Rainmaker",
        "Rain over the land for three minutes, so Rainleaf blooms and fields drink", instant="rainmaker", far="fulgurium")
    eff("stormproof_draught", D, 9, ["fulgurium_reagent", "magnetite_dust"], "Stormproof draught",
        "Lightning can't hurt you, and a strike charges your gear", seconds=300, custom=True, far="fulgurium")
    eff("clearsight_draught", D, 8, ["prismium_reagent", "blind_cave_fish_eye"], "Clearsight draught",
        "See invisible and veiled creatures, and through illusions", seconds=240, custom=True, far="prismium")
    eff("mirage_draught", D, 8, ["prismium_reagent", "glow_ink"], "Mirage draught",
        "Leaves a double made of light where you stood; creatures chase it for ten seconds", instant="mirage", far="prismium")
    eff("kindle_draught", D, 8, ["pyrrhium_reagent", "ember_pepper"], "Kindle draught",
        "You heat kegs, cauldrons, kilns and frosted crops near you", seconds=480, custom=True,
        far="pyrrhium")
    eff("ashen", F, 9, ["pyrrhium_reagent", "cinderbloom"], "Ashen flask",
        "Once, a killing blow sets you alight instead and leaves you standing at one heart", seconds=60, charges=3, custom=True,
        far="pyrrhium")
    eff("starfire", F, 9, ["pyrrhium_reagent", "blaze_powder"], "Starfire flask", "Your hits leave starfire that water can't put out",
        custom=True, far="pyrrhium", **flask)
    eff("recoil", F, 9, ["tensium_reagent", "goat_horn"], "Recoil flask",
        "Knockback you take is stored, and released into your next hit", custom=True, far="tensium", **flask)
    eff("stride_draught", D, 8, ["tensium_reagent", "rabbit_foot"], "Stride draught", "Double-tap a direction to dash",
        seconds=240, custom=True, far="tensium")
    eff("anchor_draught", D, 8, ["nullium_reagent", "quicklime"], "Anchor draught",
        "Nothing can teleport you: not Endermen, rifts or a Scatter draught", seconds=300, custom=True, far="nullium")
    eff("attune_draught", D, 8, ["resonium_reagent", "chime_lily"], "Attune draught",
        "Every school of spell counts as your strongest", seconds=240, custom=True, far="resonium")
    eff("overflow", F, 9, ["resonium_reagent", "starmoss"], "Overflow flask", "Mana past your maximum is kept, up to half again",
        custom=True, far="resonium", **flask)

    # -- radiation (#1037, Ian 30 Nov: its own brew, not the town healer). Iodine is the sea's: kelp over bone ash, on brine
    eff("iodine_draught", D, 8, ["kelp", "iodine"], "Iodine draught", "Purges radiation sickness",
        instant="purge_radiation", base="brine")

    # -- tree tonics (#809): Dynamic Trees' agents leave the brewing stand for the cauldron map (one brewing method).
    # Thrown, a tonic runs down the trunk to the roots; drunk, it reaches every tree rooted near you (TreeTonics).
    eff("burgeoning_tonic", D, 2, ["earthworm", "bone_ash"], "Burgeoning tonic",
        "Splash a tree, or drink beside one: it grows quickly for a while", instant="tree_burgeon")
    eff("gigas_tonic", D, 2, ["truffle", "rainleaf"], "Gigas tonic",
        "Splash a tree: it may grow into a giant with a two-by-two trunk", instant="tree_mega")
    eff("depletion_tonic", D, 2, ["eel_slime", "gravebell"], "Depletion tonic",
        "Splash a tree: its soil is spent, so it grows no further", instant="tree_deplete")
    eff("harvest_tonic", D, 2, ["honey", "sunwort"], "Harvest tonic",
        "Splash a tree: it drops more fruit and seed for a while", instant="tree_harvest")
    # Dynamic Trees 1.7 has no agent for these four, so Core works them itself (compat/TreeWork, Ian 30 Nov, #1128)
    eff("dwarfing_tonic", D, 2, ["frostspine", "bone_ash"], "Dwarfing tonic",
        "Splash a tree: it comes down a size, every branch thinner and its tips gone", instant="tree_shrink")
    eff("grafting_tonic", D, 2, ["meadowsweet", "earthworm"], "Grafting tonic",
        "Splash a tree holding a seed of its family in your off hand: it becomes that kind", instant="tree_species")
    eff("stunting_tonic", D, 2, ["lichen", "quicklime"], "Stunting tonic",
        "Splash a tree: it stops growing for good, just as it stands", instant="tree_stop")
    eff("debarking_tonic", D, 2, ["cactus", "pitcher_plant_fluid"], "Debarking tonic",
        "Splash a tree: the bark comes off its trunk and branches", instant="tree_strip")

    # -- transformations (forms/Forms.java, exile/forms/*.json; Ian 30 Nov 2026). The instants are the forms' own:
    # a form's "brew" is only ever taken by drinking it (a thrown Sanguine draught turns nobody), its "cure" either way.
    # Werewolves' wolfsbane and Vampirism's fang key them (#3060): their own injections and potions are cut.
    eff("wolfsbane_draught", D, 2, ["wolfsbane", "silver_dust"], "Wolfsbane draught",
        "Lifts the werewolf's curse", instant="cure_lycanthropy")
    eff("sanguine_draught", D, 5, ["vampire_fang", "cinderbloom"], "Sanguine draught",
        "You become a vampire: no needs, but the sun burns and you must feed",
        instant="turn_vampire", **G)
    eff("dawn_draught", D, 5, ["sunwort", "silver_dust"], "Dawn draught", "Lifts vampirism: your heart beats again",
        instant="cure_vampirism")

    # -- mob drops whose gear or vanilla potion was cut (#1133). Alex's Mobs' own effects come back through the cauldron.
    eff("pheromone_draught", D, 2, ["cockroach", "meadowsweet"], "Pheromone draught",
        "Bugs and spiders take you for one of their own and leave you be", seconds=300, mob_effect="alexsmobs:bug_pheromones")
    eff("pronking_draught", D, 2, ["gazelle_horn", "rabbit_foot"], "Pronking draught", "Fall up to twelve blocks and land unhurt",
        seconds=300, attribute=att("minecraft:generic.safe_fall_distance", 9.0))
    eff("clinging_draught", D, 2, ["dropbear_claw", "cogvine"], "Clinging draught",
        "Walk on ceilings, upside down, and drop on what passes below", seconds=180, mob_effect="alexsmobs:clinging")
    eff("blink_draught", D, 3, ["enderman_tooth", "rabbit_foot"], "Blink draught",
        "Steps you up to eight blocks the way you look, as an Enderman does", instant="blink")
    eff("lavasight_draught", D, 4, ["bone_serpent_tooth", "blind_cave_fish_eye"], "Lavasight draught",
        "See clearly through lava", seconds=300, mob_effect="alexsmobs:lava_vision")
    eff("leech", F, 3, ["mosquito_blood", "raw_meat"], "Leech flask", "Your hits heal you", mob_effect="alexsmobs:soulsteal", **flask)
    eff("brawn", F, 4, ["warped_muscle", "ember_pepper"], "Brawn flask", "Hit harder (Strength)", mob_effect="minecraft:strength",
        **flask)
    eff("dread_curse", D, 5, ["bear_dust", "gravebell"], "Dread curse", "Thrown: struck creatures freeze in fear",
        seconds=8, mob_effect="alexsmobs:fear", **G)
    eff("wither_curse", D, 5, ["withering_dust", "gravebell"], "Wither curse", "Thrown: struck creatures wither",
        seconds=8, mob_effect="minecraft:wither", **G)
    eff("sting_oil", C, 2, ["tarantula_hawk_wing", "scorpion_venom"], "Sting oil",
        "Hits paralyse bugs and spiders; one that dies of it hatches a tarantula hawk", hits=20,
        on_hit=dict(mob_effect="alexsmobs:debilitating_sting", seconds=6))


def afflictions(eff):
    """Holy water as one of our brews (#3060), a wave of its own placed after every shipped node. Vampirism's holy
    water bottles and splash bottles merge into it: blessed salt (pure salt blessed at the Altar of Cleansing) and
    silver, on water. Thrown or drunk, it burns vampires (Vampirism's and ours), liches and the undead in the splash."""
    eff("holy_water", D, 5, ["blessed_salt", "silver_dust"], "Holy water",
        "Thrown: burns vampires and the undead it splashes", instant="holy_water", base="water")


def medicines(eff):
    """First Aid's medicines as Core brews (#1796), a wave of their own placed after every shipped node."""
    # First Aid's medicines become Core brews (#1796, one body system): its painkillers, morphine and injectors are
    # cut. Meadowsweet is the plant aspirin was named for, with nightlace for sleep; a grade III brew numbs like First
    # Aid's morphine. The stimulant flask is the adrenaline injector, on the belt for a fight (coffee and sugar).
    eff("painkilling_draught", D, 1, ["meadowsweet", "nightlace"], "Painkilling draught",
        "Dulls pain after a short wait; a grade III brew numbs it fully", instant="dull_pain")
    eff("stimulant", F, 2, ["coffee_beans", "sugar", "magnetite_dust"], "Stimulant flask",
        "Absorption, regeneration and pain held off for a short while", instant="stimulant", charges=3)
