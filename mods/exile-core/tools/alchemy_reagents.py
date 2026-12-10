"""Every Act 0-2 reagent gets a brew (#2190; Ian, 2026-12-04, Terraria audit wave 2 card: "all" the new brews).

Imported by gen_alchemy.py after alchemy_hexalia.py. The seven chemistry reagents the lab makes early (sulfur, potash,
green vitriol, phosphorus, verdigris, litharge, charcoal), the firework star and four critter or plant reagents each key
one brew with one verb; the salt wash takes its salt from the brine base, and the sinking draught is the third road
down to the Deep (#1170). A brew named for an element or salt holds it in its recipe (Ian, 2026-12-01). Verbs live in
ReagentBrews (thrown and drunk instants), ReagentDraughts (custom draughts) and ReagentOils (on-hit coatings).
Source rows: docs/progression/terraria/consumables-and-growing.md thin spots 4, 6, 8, 12; gear-and-worlds.md 8.
"""

# Ingredients whose roster entry lives in a side file (alchemy_ingredients/autumnity.json, culturaldelights.json):
# their plan legs are copied here so the generator can place the brews they key, and gen_alchemy.py leaves them out of
# the main roster so the side file stays their one definition.
SIDE = {
    "autumn_crocus": (["autumnity:autumn_crocus"], [(0.5, -1.0), (0.5, -2.0)], None, "Autumn crocus"),
    "mint": (["culturaldelights:mint"], [(0, 2.5), (0.5, -0.5)], None, "Mint"),
    "agave": (["culturaldelights:agave"], [(1.5, -0.5), (0, -0.5)], None, "Agave"),
}

D, C = "draught", "coating"


def add(eff_, ing, taken):
    """taken: the brews already on the roster; an id here may never reuse one."""
    for i, v in SIDE.items():
        ing.setdefault(i, v)

    def eff(id_, *a, **k):
        assert id_ not in taken, ("brew id already taken", id_)
        eff_(id_, *a, **k)

    # -- the lab's reagents (chemistry-early.md § 1): each keys one verb
    eff("brimstone_fumigant", D, 0, ["sulfur", "wood_ash"], "Brimstone fumigant",
        "Thrown: rats and other vermin leave the room it lands in (6 blocks) and keep out of it for a day",
        instant="fumigate")
    eff("potash_wash", D, 0, ["potash", "rainleaf"], "Potash wash",
        "Thrown: blocks within 2 of the splash won't catch fire or burn for seven days", instant="fireproof")
    eff("charcoal_draught", D, 0, ["charcoal", "yarrow"], "Charcoal draught",
        "For 10 minutes, turned food doesn't make you sick, metals in food pass through you, and metal poisoning lifts",
        seconds=600, custom=True)  # activated charcoal: binds the metals (#981, body/MetalLoad)
    eff("vitriol_flask", D, 1, ["green_vitriol", "pitcher_plant_fluid"], "Vitriol flask",
        "Thrown: dissolves the block of soft stone, ice or cobweb it hits", instant="dissolve")
    eff("phosphor_draught", D, 2, ["phosphorus", "glow_berries"], "Phosphor draught",
        "Your footsteps glow for 8 minutes, a trail back the way you came", seconds=480, custom=True)
    eff("verdigris_oil", C, 3, ["verdigris", "scorpion_venom"], "Verdigris oil",
        "Each hit strips 1 armour for 8 seconds (up to 10); iron golems lose 2", hits=20, on_hit=dict(custom=True))
    eff("leaden_oil", C, 2, ["litharge", "meadowsweet"], "Leaden oil",
        "Three hits muddle a beast: for 4 seconds it wanders and may strike its own kind", hits=20,
        on_hit=dict(custom=True))
    eff("flare", D, 1, ["firework_star", "ember_pepper"], "Flare",
        "Thrown: a red burst over the spot, shown on your company's compass bar for 2 minutes", instant="flare")

    # -- the salt wash: sodium from the brine base, the alchemy road against the Dissonance (#13)
    eff("salt_wash", D, 2, ["chime_lily", "yarrow"], "Salt wash",
        "Thrown: sour ground within 3 blocks turns back", instant="salt_wash", base="brine")

    # -- critter and plant reagents with no brew
    eff("crocus_tonic", D, 2, ["autumn_crocus", "honey"], "Crocus tonic",
        "Splashed on a breeding pair: their young roll one more mutation", instant="crocus", base="milk")
    eff("pinch_oil", C, 1, ["crab_claw", "spider_silk"], "Pinch oil",
        "Each hit has a 15% chance to make the foe drop what it holds", hits=20, on_hit=dict(custom=True))
    eff("slide_draught", D, 1, ["penguin_feather", "frostspine"], "Slide draught",
        "Crouch on snow or ice to belly-slide fast", seconds=300, custom=True)
    eff("cool_draught", D, 1, ["mint", "agave"], "Cool draught",
        "The sun in hot lands doesn't sap you", seconds=480, custom=True)

    # -- the third road down (#1170): Act 5, on tincture
    eff("sinking_draught", D, 5, ["earthworm", "truffle"], "Sinking draught",
        "You sink through the ground into the first open space below, up to 48 blocks; nothing breaks, and you stop "
        "above water or lava", instant="sink")
