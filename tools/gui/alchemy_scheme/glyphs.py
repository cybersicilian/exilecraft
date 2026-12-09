"""The brews' symbols (each set in its kind's medallion on the scheme): one picture per effect, tiers share theirs.
Each sheet is one ChatGPT draft of twenty, 5 x 4, prompted by `prompt(n)`; `fit.py` fits them at GLYPH px.
Entries: (symbol file, ramps from tools/textures/palette.json, what to draw)."""
from __future__ import annotations

SHEETS: list[list[tuple[str, list[str], str]]] = [
    [  # effects_01 (drafted 2026-12-03)
        ("heart", ["blood", "garnet"], "a plump red heart"),
        ("droplet", ["sapphire", "glass"], "a blue water droplet with a white star glint"),
        ("flame", ["ember", "topaz"], "an orange and yellow flame"),
        ("arrowhead", ["steel", "silver"], "a steel arrowhead with a white glint on its edge"),
        ("shield", ["iron", "steel"], "a grey iron heater shield"),
        ("leaf", ["foliage", "linen"], "a green leaf with a white stitched seam down its middle"),
        ("arrow", ["wood", "steel", "linen"], "a straight arrow lying on the diagonal, white fletching"),
        ("bramble", ["foliage", "wood"], "a looped green-brown bramble stem with sharp thorns"),
        ("wind", ["glass", "sapphire"], "a pale blue swirl of wind, three curling strokes"),
        ("hare", ["leather", "linen"], "a brown hare's head in profile with long upright ears"),
        ("thistledown", ["linen", "foliage"], "a white thistledown seed puff on a short stalk"),
        ("owl_eye", ["gold", "ink"], "a large round yellow owl's eye with a black pupil"),
        ("lantern", ["brass", "topaz"], "a small brass lantern glowing warm yellow"),
        ("nugget", ["gold", "stone"], "a gold nugget set in grey stone"),
        ("kelp", ["foliage", "glass"], "a green kelp frond with one white bubble"),
        ("otter", ["leather", "linen"], "a brown otter's head, front view, whiskers"),
        ("blood_flame", ["blood", "ember"], "a red drop of blood with a small orange flame inside it"),
        ("hook", ["steel", "linen"], "a steel fishing hook on a short line"),
        ("pickaxe", ["iron", "wood"], "an iron pickaxe head on the diagonal"),
        ("trap", ["iron", "steel"], "an open toothed iron trap jaw"),
    ],
    [  # effects_02: body and blade
        ("pulse", ["blood", "silver"], "a red heart with a jagged white pulse line across it"),
        ("anchor", ["iron", "blackened_iron"], "a dark iron ship's anchor"),
        ("rod", ["wood", "glass"], "a wooden fishing rod bent over, its line ending in a small silver fish"),
        ("arcane_star", ["ultramarine", "resonance"], "a violet four-point magic star with two small sparkles"),
        ("phoenix_feather", ["ember", "ash"], "a feather burning orange at its tip and ashen grey at its quill"),
        ("tuning_fork", ["brass", "bellbronze"], "a brass tuning fork"),
        ("poison_drop", ["verdigris", "bone"], "a green droplet of poison with a small white skull on it"),
        ("bark_plate", ["wood", "foliage"], "a square of rough brown tree bark with deep ridges and a little moss"),
        ("bat", ["blackened_iron", "garnet"], "a black bat with spread wings and red eyes"),
        ("bell_collar", ["brass", "leather"], "a brass bell hanging from a leather collar"),
        ("chains", ["iron", "steel"], "two iron chain links locked together"),
        ("black_drop", ["blackened_iron", "void_violet"], "a black droplet of poison with a dark purple skull on it"),
        ("hound", ["leather", "linen"], "a brown hound's head in profile, nose down, sniffing"),
        ("egg_nest", ["linen", "rope"], "a white egg in a straw nest"),
        ("tower_shield", ["wood", "iron"], "a tall wooden tower shield with iron bands"),
        ("bitten_fish", ["silver", "blood"], "a small silver fish with a red bite out of its tail"),
        ("lungs", ["garnet", "linen"], "a pair of pink lungs"),
        ("clear_eye", ["glass", "sapphire"], "a wide-open pale blue eye with a white star glint"),
        ("bud", ["garnet", "foliage"], "a pink flower bud bursting open on a green stem"),
        ("coral", ["halite", "garnet"], "a pink branching coral"),
    ],
    [  # effects_03: craft and field
        ("broken_wave", ["void_violet", "resonance"], "a jagged broken purple sound wave"),
        ("diving_helmet", ["brass", "glass"], "a round brass diving helmet with a glass window"),
        ("dowsing_rod", ["wood", "glass"], "a forked hazel dowsing rod with one blue drop under it"),
        ("drawn_bow", ["wood", "linen"], "a wooden bow with its string pulled back"),
        ("earth_rod", ["copper", "peat"], "a copper rod driven into a brown mound of earth"),
        ("salamander", ["ember", "cinderite"], "an orange salamander curled into a C"),
        ("speech_heart", ["linen", "garnet"], "a white speech bubble with a small red heart in it"),
        ("confetti", ["garnet", "sapphire", "gold"], "a burst of red, blue and yellow confetti squares"),
        ("bullseye", ["garnet", "linen"], "a red and white bullseye target"),
        ("two_hearts", ["garnet", "halite"], "two small pink hearts overlapping"),
        ("clover", ["foliage", "verdigris"], "a green four-leaf clover"),
        ("fist", ["blood", "leather"], "a red clenched fist"),
        ("beads", ["gold", "rope"], "three gold beads on a short string"),
        ("black_cloud", ["blackened_iron", "void_violet"], "a black cloud with purple shadow"),
        ("goat", ["linen", "horn"], "a white goat's head with curled horns"),
        ("toadstool", ["garnet", "linen"], "a tall red-capped toadstool with white spots"),
        ("tornado", ["ash", "steam"], "a grey tornado funnel"),
        ("hearth", ["stone", "ember"], "a small stone hearth with a fire in it"),
        ("war_hammer", ["iron", "wood"], "a heavy iron war hammer"),
        ("skep", ["rope", "gold"], "a straw beehive skep with one bee beside it"),
    ],
    [  # effects_04: home, night and the hunt
        ("house", ["wood", "garnet"], "a small house with a red roof"),
        ("muffled_bell", ["brass", "linen"], "a brass bell wrapped in a white cloth"),
        ("ink_cloud", ["ink", "storm_cloud"], "a black cloud of squid ink"),
        ("flint_spark", ["stone", "ember"], "a flint and steel striking an orange spark"),
        ("helmets", ["iron", "steel"], "three small grey helmets in a row"),
        ("floating_stone", ["stone", "steam"], "a grey stone floating above a small white puff"),
        ("crowned_skull", ["bone", "gold"], "a pale skull wearing a gold crown"),
        ("star_needle", ["garnet", "gold"], "a red compass needle under a bright yellow star"),
        ("rapier", ["steel", "brass"], "a thin rapier pointing up and right, brass guard"),
        ("bait", ["blood", "bone"], "a raw red steak on a bone"),
        ("magnet", ["garnet", "silver"], "a red horseshoe magnet with silver tips"),
        ("trowel", ["steel", "wood"], "a mason's trowel"),
        ("phantom", ["glass", "resonance"], "a pale blue see-through silhouette of a person"),
        ("mud", ["peat", "raw_clay"], "a brown mud puddle with two bubbles"),
        ("feather", ["linen", "ash"], "a white goose feather"),
        ("crescent", ["gold", "silver"], "a pale yellow crescent moon"),
        ("moth", ["linen", "topaz"], "a pale glowing moth with spread wings"),
        ("stink", ["foliage", "verdigris"], "a wavy green stink cloud"),
        ("jellyfish", ["void_violet", "halite"], "a purple jellyfish with trailing tentacles"),
        ("slime", ["sky_slime", "foliage"], "a green slime blob with two eyes"),
    ],
    [  # effects_05: water, wits and the road
        ("goblet", ["sapphire", "silver"], "a silver goblet overflowing with blue"),
        ("dove", ["linen", "ash"], "a white dove in flight"),
        ("panther", ["blackened_iron", "gold"], "a black panther's head with yellow eyes"),
        ("garlic", ["linen", "foliage"], "a bulb of white garlic"),
        ("bucket", ["iron", "sapphire"], "an iron bucket full of water"),
        ("swift_sword", ["steel", "linen"], "a sword swinging with white speed lines behind it"),
        ("rain_cloud", ["storm_cloud", "sapphire"], "a grey rain cloud with blue drops falling"),
        ("bounce_arrow", ["garnet", "stone"], "a red arrow bending back on itself off a grey wall"),
        ("snowflake", ["glass", "salt"], "a pale blue six-point snowflake"),
        ("rotten_apple", ["raw_clay", "foliage"], "a brown rotten apple with a green spot"),
        ("round_arrows", ["sapphire", "linen"], "two curved arrows chasing each other in a circle"),
        ("ochre_swirl", ["fired_clay", "spice"], "a red-brown swirl of muddy colours"),
        ("salt_wave", ["salt", "sapphire"], "a white salt crystal cube on a blue wave"),
        ("leech", ["verdigris", "blood"], "a dark green leech"),
        ("burst", ["void_violet", "ender"], "five purple dots bursting outward from a centre"),
        ("open_book", ["leather", "parchment"], "an open book with a brown cover"),
        ("sunrise", ["gold", "foliage"], "a golden sun rising over a green hill"),
        ("cracked_shield", ["wood", "iron"], "a cracked wooden round shield"),
        ("mouse", ["leather", "halite"], "a small brown mouse"),
        ("crab", ["fired_clay", "garnet"], "a red crab with raised claws"),
    ],
    [  # effects_06: the last of them
        ("silver_dagger", ["silver", "leather"], "a silver dagger with a leather grip"),
        ("coin", ["silver", "steel"], "a silver coin"),
        ("sleep_eye", ["sapphire", "gold"], "a closed eye with a small yellow crescent moon above it"),
        ("sludge", ["peat", "raw_clay"], "a brown bubbling blob"),
        ("coal", ["ember", "slag"], "a glowing red coal with a curl of smoke"),
        ("soul_flame", ["glass", "diamond"], "a pale cyan soul flame"),
        ("bobber", ["garnet", "linen"], "a red and white fishing bobber"),
        ("spring_boot", ["leather", "iron"], "a brown boot on a coiled iron spring"),
        ("soap", ["linen", "glass"], "a bar of white soap with three bubbles"),
        ("shooting_star", ["glass", "ember"], "a white-blue star with a flaming tail"),
        ("telescope", ["brass", "leather"], "a brass telescope"),
        ("spark", ["resonance", "glass"], "a blue-white electric spark crackle"),
        ("mountain", ["stone", "salt"], "a grey mountain peak with a white snowcap"),
        ("butterfly", ["topaz", "ink"], "an orange butterfly with black wing edges"),
        ("lightning_rod", ["copper", "gold"], "a copper lightning rod struck by a yellow bolt"),
        ("winged_boot", ["leather", "linen"], "a brown boot with a small white wing"),
        ("water_strider", ["leather", "glass"], "a water strider insect standing on blue ripples"),
        ("horseshoe", ["iron", "steel"], "an iron horseshoe"),
        ("scroll_map", ["parchment", "leather"], "a rolled parchment map tied with a cord"),
        ("silverfish", ["silver", "stone"], "a grey silverfish"),
    ],
    [  # effects_07: odd ends
        ("flip_arrows", ["void_violet", "linen"], "two purple arrows, one pointing up and one pointing down"),
        ("rope_knots", ["rope", "wood"], "a short rope with a knot at each end"),
        ("quiver", ["leather", "linen"], "a leather quiver full of white-fletched arrows"),
        ("glow_ring", ["topaz", "gold"], "a bright yellow glowing ring with sparkles"),
        ("paw_prints", ["leather", "peat"], "three brown paw prints in a line"),
        ("heart_turn", ["garnet", "linen"], "a pink heart with a white curved arrow around it"),
        ("twin_drops", ["blood", "sapphire"], "a red drop and a blue drop side by side"),
        ("cloak", ["ash", "storm_cloud"], "an empty grey hooded cloak"),
        ("candle", ["linen", "topaz"], "a lit white candle"),
        ("arm", ["leather", "garnet"], "a strong flexed arm"),
        ("ward_circle", ["resonance", "glass"], "a blue glowing magic circle"),
        ("storm_bottle", ["glass", "storm_cloud"], "a glass bottle with a small storm cloud inside"),
        ("cobweb", ["salt", "ash"], "a white cobweb"),
        ("crate", ["wood", "iron"], "a wooden crate with iron corners"),
        ("piglet", ["halite", "garnet"], "a plump piglet, side view"),
        ("mana_stream", ["sapphire", "resonance"], "a flowing blue stream curling into a spiral"),
        ("iodine", ["void_violet", "uranium"], "a purple-brown iodine crystal beside a small green glowing pebble"),
        ("sapling", ["foliage", "wood"], "a young sapling with two bright green leaves"),
        ("giant_tree", ["foliage", "wood"], "a huge round-crowned tree with a thick trunk"),
        ("spent_soil", ["raw_clay", "ash"], "a cracked dry clod of grey-brown soil"),
    ],
    [  # effects_08: trees, curses and the odd body
        ("fruit_branch", ["foliage", "garnet"], "a green branch hanging with two red fruits"),
        ("bonsai", ["foliage", "fired_clay"], "a tiny bonsai tree in a clay pot"),
        ("graft", ["wood", "foliage"], "two twigs bound together with a twist of twine, a leaf sprouting"),
        ("stump", ["wood", "foliage"], "a cut tree stump with rings on its top"),
        ("peeled_log", ["wood", "linen"], "a log with its bark peeled back, pale wood showing"),
        ("wolfsbane", ["ultramarine", "foliage"], "a stem of blue-purple wolfsbane flowers"),
        ("fangs", ["bone", "blood"], "two white fangs with a drop of red blood"),
        ("dawn_sun", ["gold", "garnet"], "a half sun rising with short golden rays"),
        ("spider", ["blackened_iron", "garnet"], "a black spider with red eyes"),
        ("leaping_deer", ["leather", "linen"], "a small brown deer leaping"),
        ("bat_hang", ["blackened_iron", "stone"], "a gecko clinging upside down, seen from above"),
        ("ender_eye", ["ender", "foliage"], "a green-black ender eye"),
        ("lava_eye", ["ember", "cinderite"], "an orange eye with a molten lava iris"),
        ("leech_fang", ["garnet", "bone"], "a red drop on a white fang"),
        ("brawn", ["iron", "garnet"], "an iron gauntlet with a red gem"),
        ("fear_face", ["bone", "ink"], "a pale screaming face"),
        ("wither_rose", ["blackened_iron", "ash"], "a black wither rose"),
        ("stinger", ["topaz", "blackened_iron"], "a yellow and black wasp stinger"),
        ("sun_runner", ["gold", "foliage"], "a yellow sun over a green running leaf"),
        ("grave_moss", ["foliage", "stone"], "a grey gravestone with green moss and a flower"),
    ],
    [  # effects_09: the last of the roster
        ("sculk_ear", ["cobalt", "resonance"], "a dark teal sculk sensor with a glowing blue tendril, crossed by a grey line"),
        ("slime_boot", ["sky_slime", "leather"], "a brown boot sitting in a green bouncy slime block"),
        ("briar_ward", ["foliage", "resonance"], "a thorny vine wrapped around a small blue shield"),
        ("siren", ["sapphire", "halite"], "a blue mermaid's tail curling out of a wave"),
        ("brace", ["iron", "wood"], "a wooden beam braced with an iron bracket"),
        ("scythe", ["steel", "wood"], "a reaper's scythe"),
        ("witch_lantern", ["void_violet", "topaz"], "a purple witch-light wisp"),
        ("thorn_drop", ["garnet", "foliage"], "a red drop on a sharp green thorn"),
        ("beetle", ["verdigris", "blackened_iron"], "a shiny green beetle seen from above"),
    ],
    [  # effects_10: redraws (later sheets win): the ward drew a hexagram, the rope a bone, the dread face a film mask
        ("ward_circle", ["resonance", "glass"], "a round ring of pale blue light with four small glowing dots on it, "
                                                 "empty in the middle, no star, no shapes inside"),
        ("rope_knots", ["rope", "wood"], "a short length of twisted brown rope with a thick knot tied at each end"),
        ("fear_face", ["storm_cloud", "void_violet"], "a black shadow hand with long thin fingers reaching up"),
    ],
    [  # effects_11: a brew for every Act 0-2 reagent (#2190)
        ("smoke_pot", ["topaz", "ash"], "a small clay pot puffing a curl of yellow smoke"),
        ("doused_plank", ["wood", "glass"], "a wooden plank beaded with pale blue water drops"),
        ("charcoal_lump", ["blackened_iron", "ash"], "a black lump of charcoal with grey ashy edges"),
        ("acid_drop", ["verdigris", "stone"], "a green acid drop eating a round hole into a grey stone block"),
        ("glowing_steps", ["sky_slime", "stone"], "three glowing pale green footprints on dark stone"),
        ("corroded_plate", ["verdigris", "copper"], "a copper breastplate spotted with blue-green verdigris"),
        ("dizzy_stars", ["iron", "gold"], "a grey lead weight with three small yellow stars circling above it"),
        ("flare_burst", ["garnet", "ember"], "a red star-shaped flare bursting over a short stick"),
        ("salt_crystal", ["halite", "sapphire"], "a white salt crystal cube with blue water splashing round it"),
        ("crocus", ["void_violet", "foliage"], "a pale purple crocus flower with orange stamens on a green stem"),
        ("crab_claw", ["garnet", "bone"], "a red crab claw pinching a small gold coin"),
        ("penguin", ["blackened_iron", "linen"], "a black and white penguin sliding on its belly"),
        ("mint_leaf", ["foliage", "glass"], "a green mint sprig with a pale blue frost glint"),
        ("sinking_boot", ["leather", "stone"], "a brown boot half sunk into a grey stone block"),
    ],
]

# effect id -> symbol; tiered effects (life_flask_1..4) look up their stem
EFFECT_GLYPH = {
    "life_flask": "heart", "mana_flask": "droplet", "fire_oil": "flame", "keen": "arrowhead", "iron": "shield",
    "mending": "leaf", "fletch": "arrow", "bramble": "bramble", "tailwind_draught": "wind", "hares_draught": "hare",
    "thistledown_draught": "thistledown", "owl_eye_draught": "owl_eye", "lantern_draught": "lantern",
    "prospectors_draught": "nugget", "kelp_draught": "kelp", "otter_draught": "otter", "bloodrage": "blood_flame",
    "hooked_oil": "hook", "quarry_draught": "pickaxe", "wary_draught": "trap",
    "adrenal": "pulse", "anchor_draught": "anchor", "anglers_draught": "rod", "arcane": "arcane_star",
    "ashen": "phoenix_feather", "attune_draught": "tuning_fork", "bane_oil": "poison_drop", "bark": "bark_plate",
    "bats_draught": "bat", "bellwether_tonic": "bell_collar", "binding_curse": "chains", "black_bane": "black_drop",
    "bloodhound_draught": "hound", "broody_tonic": "egg_nest", "bulwark": "tower_shield", "chum": "bitten_fish",
    "clearbreath_draught": "lungs", "clearsight_draught": "clear_eye", "coaxing_draught": "bud",
    "coral_bloom": "coral",
    "dissonant_pitch": "broken_wave", "divers_draught": "diving_helmet", "dowsing_draught": "dowsing_rod",
    "draw": "drawn_bow", "earthing_draught": "earth_rod", "ember_hide_draught": "salamander",
    "empath_draught": "speech_heart", "festival_oil": "confetti", "focus": "bullseye", "fondness_draught": "two_hearts",
    "fortune_draught": "clover", "fury": "fist", "gilt_oil": "beads", "gloom_curse": "black_cloud",
    "goatstep_draught": "goat", "growing_draught": "toadstool", "gust_curse": "tornado",
    "hearthblood_draught": "hearth", "heft": "war_hammer", "hive_draught": "skep",
    "homing_draught": "house", "hush_draught": "muffled_bell", "inkcloud": "ink_cloud", "kindle_draught": "flint_spark",
    "legion": "helmets", "levity_curse": "floating_stone", "lichs_draught": "crowned_skull",
    "lodestar_draught": "star_needle", "lunge": "rapier", "lure_draught": "bait", "magnet_draught": "magnet",
    "masons_draught": "trowel", "mirage_draught": "phantom", "mire_curse": "mud", "molting_tonic": "feather",
    "moonstep_draught": "crescent", "mothlight_draught": "moth", "musk_draught": "stink", "numbing_oil": "jellyfish",
    "ooze_curse": "slime",
    "overflow": "goblet", "placid_tonic": "dove", "prowlers_draught": "panther", "purging_draught": "garlic",
    "quench": "bucket", "quickhand": "swift_sword", "rainmaker": "rain_cloud", "recoil": "bounce_arrow",
    "rime_oil": "snowflake", "rot_oil": "rotten_apple", "round_trip_draught": "round_arrows", "ruddle": "ochre_swirl",
    "saltblood_draught": "salt_wave", "sapping_oil": "leech", "scatter_draught": "burst",
    "scholars_draught": "open_book", "second_wind": "sunrise", "shatter_oil": "cracked_shield",
    "shrinking_draught": "mouse", "sidestep_draught": "crab",
    "silver_oil": "silver_dagger", "silvertongue_draught": "coin", "sleep_oil": "sleep_eye", "sludge": "sludge",
    "smolder": "coal", "soulsight_draught": "soul_flame", "sounding_draught": "bobber",
    "springheel_draught": "spring_boot", "stainwash_draught": "soap", "starfire": "shooting_star",
    "starwatch_draught": "telescope", "static_oil": "spark", "steadfast": "mountain", "stillwing_draught": "butterfly",
    "stormproof_draught": "lightning_rod", "stride_draught": "winged_boot", "striders_draught": "water_strider",
    "surefoot_draught": "horseshoe", "survey_draught": "scroll_map", "swarm_curse": "silverfish",
    "tensile_draught": "flip_arrows", "tether_draught": "rope_knots", "thrift": "quiver", "tracer_oil": "glow_ring",
    "trackers_draught": "paw_prints", "turnabout_draught": "heart_turn", "twin_flask": "twin_drops",
    "veil_draught": "cloak", "vigil_draught": "candle", "vigor": "arm", "ward": "ward_circle",
    "weatherglass_draught": "storm_bottle", "web_curse": "cobweb", "wreckers_draught": "crate",
    "fattening_tonic": "piglet", "flow": "mana_stream",
    "iodine_draught": "iodine", "burgeoning_tonic": "sapling", "gigas_tonic": "giant_tree", "depletion_tonic": "spent_soil",
    "harvest_tonic": "fruit_branch", "dwarfing_tonic": "bonsai", "grafting_tonic": "graft", "stunting_tonic": "stump",
    "debarking_tonic": "peeled_log", "wolfsbane_draught": "wolfsbane", "sanguine_draught": "fangs",
    "dawn_draught": "dawn_sun", "pheromone_draught": "beetle", "pronking_draught": "leaping_deer",
    "clinging_draught": "bat_hang", "blink_draught": "ender_eye", "lavasight_draught": "lava_eye", "leech": "leech_fang",
    "brawn": "brawn", "dread_curse": "fear_face", "wither_curse": "wither_rose", "sting_oil": "stinger",
    "arachnid_draught": "spider", "daybloom_draught": "sun_runner", "gravebloom_draught": "grave_moss",
    "hollow_silence_draught": "sculk_ear", "slimewalker_draught": "slime_boot", "briarward": "briar_ward",
    "siren_draught": "siren", "bracing_draught": "brace", "reaper": "scythe", "witchlight_curse": "witch_lantern",
    "thorn_oil": "thorn_drop",
    "brimstone_fumigant": "smoke_pot", "potash_wash": "doused_plank", "charcoal_draught": "charcoal_lump",
    "vitriol_flask": "acid_drop", "phosphor_draught": "glowing_steps", "verdigris_oil": "corroded_plate",
    "leaden_oil": "dizzy_stars", "flare": "flare_burst", "salt_wash": "salt_crystal", "crocus_tonic": "crocus",
    "pinch_oil": "crab_claw", "slide_draught": "penguin", "cool_draught": "mint_leaf", "sinking_draught": "sinking_boot",
}

PROMPT = """Use your built-in image generation tool (image_gen) once to make ONE square 1024x1024 PNG, then copy the \
generated file to ./{name}.png in the current directory and stop. Do not write code to draw it.

The image: a sprite sheet of Minecraft-style pixel-art SYMBOLS for an alchemist's brews, as if each were a 12x12 pixel \
icon drawn by Mojang and enlarged with hard square pixels. Flat pure magenta #FF00FF background everywhere, no grid \
lines, no labels, no letters, no numbers, no text, no frames, no circles or badges behind them, no drop shadows. \
5 columns by 4 rows, every symbol centred in its own equal cell and filling about 70% of it, none touching a neighbour. \
Each symbol is one bold, simple, readable object with a strong silhouette that reads at 12 pixels, a one-pixel dark \
outline in the darkest shade of its own colour (never pure black), light from the top left, 3 or 4 clear shades per \
colour, at most three colours, one bright accent. No gradients, no dithering, no noise, no blur. No magenta or pink in \
any symbol (use rose or coral red for anything pink).
Symbols, left to right, top to bottom:
{items}"""


def prompt(n: int) -> str:
    items = "\n".join(f"{i + 1} {what};" for i, (_, _, what) in enumerate(SHEETS[n]))
    return PROMPT.format(name=f"effects_{n + 1:02d}", items=items)


def glyph_for(effect: str) -> str | None:
    stem = effect.rstrip("0123456789").rstrip("_")
    return EFFECT_GLYPH.get(effect) or EFFECT_GLYPH.get(stem)


if __name__ == "__main__":
    import sys
    from pathlib import Path
    here = Path(__file__).parent
    for n in range(1, len(SHEETS)):
        (here / f"effects_{n + 1:02d}_prompt.txt").write_text(prompt(n) + "\n")
    import json
    roster = here.parents[2] / "mods/exile-core/src/main/resources/data/exile_core/exile/alchemy_effects/roster.json"
    effects = sorted(json.loads(roster.read_text())["effects"])
    names = {g for sheet in SHEETS for g, _, _ in sheet}
    missing = [e for e in effects if glyph_for(e) is None]
    unknown = sorted({g for g in EFFECT_GLYPH.values()} - names)
    print(f"{len(effects)} effects, {len(names)} symbols; no symbol: {missing}; symbol not drafted: {unknown}")
    sys.exit(1 if missing or unknown else 0)
