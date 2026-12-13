#!/usr/bin/env python3
"""Writes Exile Wilderness's microbiomes (#503, docs/biomes.md "Microbiomes") from one table.

Each is a configured feature of exile_wilderness:landform (LandformConfig), a placed feature (rarity, thinned on the
ball when it is a named place, surface, not in water, its biome, its ring; the pools in PLAN instead stand where the
drainage plan has water for them, #1580), a biome tag exile_wilderness:has_microbiome/<name> naming the biome kinds it suits (so new
biomes join by tag), and a NeoForge biome modifier adding it to that tag. Also the fumarole vent's block files and the
Lens tour that places one of each. Run from anywhere: python3 gen_microbiomes.py
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "src", "main", "resources")
NS = "exile_wilderness"
TOUR = os.path.join(HERE, "..", "..", "exile-lens", "tours", "microbiomes.json")


def w(path, obj):
    p = os.path.join(RES, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def one(block):
    return {"type": "minecraft:simple_state_provider", "state": {"Name": block}}


def mix(**weights):
    """A weighted provider: mix(basalt=4, tuff=3); a key without a colon is minecraft's, a __ becomes the colon."""
    ids = {k.replace("__", ":") if "__" in k else f"minecraft:{k}": v for k, v in weights.items()}
    if len(ids) == 1:
        return one(next(iter(ids)))
    return {"type": "minecraft:weighted_state_provider",
            "entries": [{"weight": v, "data": {"Name": k}} for k, v in ids.items()]}


def span(lo, hi):
    return lo if lo == hi else {"type": "minecraft:uniform", "min_inclusive": lo, "max_inclusive": hi}


WATER = {"Name": "minecraft:water", "Properties": {"level": "0"}}
CRUDE_OIL = {"Name": "oritech:still_oil_block", "Properties": {"level": "0"}}

# The warm spring runs in top_layer_modification, after vanilla's snow and ice pass, so its thaw and open water last.
# name: (shape, radius, height, rim, body, inner, fluid, dressing, dressing_chance, inner_chance, thaw,
#        one in N chunks (None: only where PLAN puts it), ring from (None = every ring), step, biome tag values,
#        what it gives)
MICRO = {
    "cinder_cone": ("cone", (9, 14), (16, 26), 0, mix(basalt=4, tuff=3, blackstone=2, smooth_basalt=1),
                    one("minecraft:magma_block"), None, None, 0, 0, False, 160, "settling", "local_modifications",
                    ["#c:is_badlands", "#c:is_savanna", "#c:is_windswept"],
                    "basalt, tuff and magma above ground; heat from the throat for a forge or kiln built on it"),
    "crater_lake": ("bowl", (11, 16), (8, 12), (1, 3), mix(tuff=3, stone=1), mix(tuff=2, gravel=1), WATER, None, 0, 0,
                    False, None, "frontier", "local_modifications",
                    ["#c:is_mountain", "#c:is_plateau", "#c:is_hill"], "clear deep water with its own fish table"),
    "kettle_pond": ("bowl", (5, 8), (3, 4), 0, mix(clay=2, mud=1), mix(clay=2, mud=2, gravel=1), WATER,
                    one(f"{NS}:rush"), 0.5, 0, False, None, None, "local_modifications",
                    ["#c:is_plains", "#c:is_forest", f"{NS}:sedgemere", f"{NS}:chalk_downs", f"{NS}:hazel_coppice"],
                    "clay and still water where there is no river"),
    "dry_basin": ("bowl", (8, 12), (2, 3), 0, mix(coarse_dirt=2, packed_mud=1), mix(packed_mud=3, mud=1), None,
                  one("minecraft:dead_bush"), 0.15, 0, False, 80, None, "local_modifications",
                  ["#c:is_desert", "#c:is_savanna", "#c:is_badlands"], "dig the low point for water in dry country"),
    "warm_spring": ("bowl", (3, 5), (2, 3), 1, one("minecraft:calcite"), one("minecraft:calcite"), WATER,
                    one("minecraft:short_grass"), 0.6, 0, True, 6, "settling", "top_layer_modification",
                    ["#c:is_snowy", "#c:is_cold"], "a warm spot in the snow: green grass round a steaming pool"),
    "spring_head": ("cone", (4, 6), (5, 8), 0, mix(mossy_cobblestone=3, stone=2, cobblestone=1), one("minecraft:stone"),
                    WATER, mix(moss_carpet=3, fern=1), 0.4, 0, False, None, None, "local_modifications",
                    ["#minecraft:is_overworld"],
                    "the source of a stream, spilling from a mossy rock"),
    "sinkhole": ("shaft", (4, 6), (18, 28), 0, mix(stone=3, mossy_cobblestone=2, calcite=1), mix(gravel=2, clay=1),
                 WATER, mix(moss_carpet=2, fern=1), 0.35, 0, False, 150, "frontier", "local_modifications",
                 ["#c:is_jungle", "#c:is_lush"], "a way down into the caves without digging"),
    "tor": ("boulders", (3, 4), (3, 5), 0, mix(granite=2, andesite=2), one("minecraft:mossy_cobblestone"), None, None, 0,
            0.08, False, 90, None, "local_modifications",
            ["#c:is_windswept", "#c:is_hill", f"{NS}:chalk_downs"], "a lookout, a quarry and specimens in its cracks"),
    "erratic": ("boulders", (4, 6), 1, 0, mix(granite=1, diorite=1, andesite=1, tuff=1, deepslate=1),
                one("minecraft:mossy_cobblestone"), None, None, 0, 0.02, False, 100, None, "local_modifications",
                ["#c:is_plains", "#c:is_snowy_plains", "#c:is_taiga"], "a stone from far off, with specimens of it in its cracks"),
    "salt_lick": ("bowl", (4, 6), 1, 0, one("minecraft:mud"), mix(mud=3, calcite=1), None, None, 0, 0, False, 80, None,
                  "local_modifications", ["#c:is_plains", "#c:is_savanna"],
                  "a little salt: its pale calcite grinds to rock salt"),
    "deadfall": ("log", (4, 7), (1, 2), 0, mix(oak_log=2, spruce_log=2, dark_oak_log=1, birch_log=1),
                 one("minecraft:moss_block"), None, mix(moss_carpet=4, brown_mushroom=1, red_mushroom=1), 0.45, 0.15,
                 False, 40, None, "vegetal_decoration",
                 ["#c:is_old_growth", "#c:is_dark_forest", "#c:is_taiga", "#c:is_forest"],
                 "forage on a fallen trunk, and stag beetles for a terrarium"),
    "redwood_deadfall": ("log", (7, 10), 2, 0, one(f"{NS}:redwood_log"), one("minecraft:moss_block"), None,
                         mix(moss_carpet=4, brown_mushroom=1, red_mushroom=1), 0.45, 0.15, False, 30, None,
                         "vegetal_decoration", [f"{NS}:redwood_grove"], "the deadfall of the redwood grove, with banana slugs and stag beetles"),
    "fumarole_field": ("vents", (6, 10), 1, 0, mix(tuff=4, smooth_basalt=2, calcite=1), one(f"{NS}:fumarole"), None,
                       None, 0, 0.06, False, 60, "hardlands", "local_modifications",
                       ["#c:is_badlands", "terralith:volcanic_peaks", "terralith:volcanic_crater", "terralith:caldera"],
                       "a scalding hazard and a sulphur source"),
    # Rock landforms (#1783). The column shape is #1671's too. Terraces run last, like the warm spring, so their pools
    # stay open; calcite is the pools' bed, which Core reads as warm (#exile_core:warm_spring_bed).
    "travertine_terraces": ("terraces", (10, 15), (4, 6), 0, mix(calcite=6, dripstone_block=1),
                            one("minecraft:calcite"), WATER, None, 0, 0, True, 170, "settling", "top_layer_modification",
                            ["#c:is_hill", "#c:is_mountain_slope", f"{NS}:sinkwater_karst", "terralith:yellowstone"],
                            "stepped warm pools in a pale rim, built up by a spring"),
    "basalt_causeway": ("column", (11, 17), (7, 12), 0, one("minecraft:basalt"), one("minecraft:smooth_basalt"), None,
                        None, 0, 0.2, False, 90, None, "local_modifications",
                        ["#c:is_beach", "#c:is_stony_shores", "minecraft:stony_shore"],
                        "a coast of stepped basalt columns, walked out into the sea"),
    "flowstone": ("flowstone", (5, 7), (8, 10), 0, mix(calcite=5, dripstone_block=2), one("minecraft:dripstone_block"),
                  WATER, None, 0, 0.06, False, 6, None, "underground_decoration", ["#minecraft:is_overworld"],
                  "curtains, columns and pearl pools in limestone caves"),
    # Act 7 crude oil seeps by the Obsidian Flows (#3273): a dark blackstone/basalt bowl filled with Oritech's crude oil
    # (the canonical #c:crude_oil Act 7 refines), scattered bones caught along the rim.
    "tar_pit": ("bowl", (6, 10), (3, 5), (1, 2), mix(blackstone=4, basalt=3, smooth_basalt=2, soul_soil=1),
                mix(blackstone=3, mud=2, soul_soil=1), CRUDE_OIL, one("minecraft:bone_block"), 0.06, 0, False, 36,
                "outlands", "local_modifications",
                [f"{NS}:obsidian_flows", "terralith:volcanic_crater", "terralith:volcanic_peaks",
                 "terralith:ashen_savanna", "#c:is_badlands"],
                "a dark crude-oil seep (Oritech crude oil) by the Obsidian Flows and Outlands volcanic edges"),
    # The second wave (#1671, docs/biome-expansion.md 3g): the rows the existing shapes can make, then the arch, ring
    # and wet cone, then the cliff faces, then the stream works, the bee tree and the quicksand flat (its caches are the
    # loot thread's).
    "pingo": ("cone", (6, 9), (6, 10), 0, mix(coarse_dirt=3, dirt=2, gravel=1), one("minecraft:packed_ice"), None,
              one("minecraft:snow"), 0.5, 0, False, 120, "hardlands", "local_modifications",
              ["#c:is_snowy_plains", f"{NS}:polygon_tundra", f"{NS}:lichen_woodland", f"{NS}:outwash_plain"],
              "a frost mound with an ice core to dig out in summer for cold storage"),
    "hoodoos": ("column", (5, 8), (6, 12), 0, mix(red_sandstone=3, terracotta=2, orange_terracotta=1),
                one("minecraft:sandstone"), None, None, 0, 0.25, False, 110, "frontier", "local_modifications",
                ["#c:is_badlands", "#c:is_desert", f"{NS}:banded_scarps", f"{NS}:stormglass_erg"],
                "stone spires capped with harder rock, specimens in the caps"),
    "mud_pots": ("vents", (5, 8), 1, 0, mix(mud=3, packed_mud=1, clay=1), mix(clay=2, mud=1), None, None, 0, 0.15,
                 False, 70, "settling", "local_modifications",
                 ["terralith:yellowstone", "terralith:volcanic_crater", f"{NS}:smokewater_hollows", "#c:is_swamp"],
                 "bubbling mud over fine clay slip for the potter"),
    "tufa_towers": ("column", (5, 8), (4, 9), 0, mix(calcite=4, dripstone_block=2, diorite=1), one("minecraft:calcite"),
                    None, None, 0, 0.2, False, 100, "frontier", "local_modifications",
                    [f"{NS}:saltcrust_flats", "terralith:salt_flats", "#c:is_desert"],
                    "towers of tufa, a light porous stone for masonry, risen from old salt lakes"),
    "whale_fall": ("log", (5, 8), 2, 0, one("minecraft:bone_block"), one("minecraft:bone_block"), None, None, 0, 0,
                   False, 220, None, "local_modifications", ["#c:is_beach", "minecraft:stony_shore"],
                   "the bones of a whale washed up: bone for meal and carving"),
    "driftwood_strand": ("log", (3, 6), 1, 0, mix(stripped_oak_log=3, stripped_spruce_log=2, stripped_birch_log=1),
                         mix(stripped_oak_log=1), None, one("minecraft:dead_bush"), 0.1, 0, False, 14, None,
                         "vegetal_decoration", ["#c:is_beach"], "pale driftwood to build with on the first day"),
    # Shapes added for the second wave: the arch, the ring, and a cone stood in shallow sea (WET).
    "natural_arch": ("arch", (7, 11), (8, 14), 0, mix(sandstone=3, red_sandstone=2, smooth_sandstone=1),
                     mix(terracotta=1, orange_terracotta=1), None, None, 0, 0.08, False, 140, "settling",
                     "local_modifications", ["#c:is_badlands", "#c:is_desert", "#c:is_beach", f"{NS}:banded_scarps"],
                     "a stone arch to name, climb and look out from"),
    "fairy_ring": ("ring", (3, 6), 1, 0, one("minecraft:grass_block"), one("minecraft:podzol"), None,
                   mix(brown_mushroom=3, red_mushroom=1), 0.7, 0.3, False, 60, None, "vegetal_decoration",
                   ["#c:is_old_growth", "#c:is_dark_forest", "minecraft:meadow", "#c:is_forest",
                    f"{NS}:hazel_coppice"], "mushrooms standing in a ring, gathered for the kitchen and the still"),
    "sea_stack": ("cone", (3, 5), (14, 22), 0, mix(stone=4, andesite=2, mossy_cobblestone=1), one("minecraft:stone"),
                  None, None, 0, 0, False, 50, None, "local_modifications",
                  ["#c:is_beach", "minecraft:ocean", "minecraft:cold_ocean", "minecraft:lukewarm_ocean",
                   "minecraft:warm_ocean", f"{NS}:shoals", f"{NS}:kelp_forest"],
                  "a lone pillar of rock standing in the shallows, where seabirds nest"),
    # Set into a cliff face (#1671): CliffShapes finds the steepest face near the chunk's centre that falls `height`,
    # and places nothing without one. An alcove hollows its foot; a curtain hangs down it (with rim: ledges).
    "sea_cave": ("alcove", (4, 7), (6, 12), 0, mix(gravel=3, sand=1), one("minecraft:gravel"), WATER, None, 0, 0,
                 False, 40, None, "local_modifications",
                 ["minecraft:stony_shore", "#c:is_stony_shores", "#c:is_beach", f"{NS}:black_sand_coast"],
                 "a cave the sea cut into the cliff's foot, where wreck goods wash in"),
    "painted_shelter": ("alcove", (3, 5), (6, 12), 0, one("minecraft:coarse_dirt"),
                        mix(red_terracotta=2, yellow_terracotta=1, white_terracotta=1), None, None, 0, 0.3, False, 150,
                        None, "local_modifications",
                        ["#c:is_badlands", "#c:is_mountain_slope", "#c:is_hill", "#c:is_windswept", "#c:is_savanna",
                         f"{NS}:banded_scarps", f"{NS}:loess_bluffs"],
                        "an overhang with old ochre paintings on its walls: a line for the Chronicle"),
    "frozen_waterfall": ("curtain", (2, 4), (10, 20), 0, mix(packed_ice=3, blue_ice=1, ice=1), one("minecraft:packed_ice"),
                         None, None, 0, 0, False, 60, "hardlands", "local_modifications",
                         ["minecraft:frozen_peaks", "minecraft:jagged_peaks", "minecraft:snowy_slopes", "#c:is_snowy",
                          f"{NS}:ice_shelf"],
                         "a waterfall frozen down a cliff: clear ice to cut for building and cold storage"),
    "bird_cliff": ("curtain", (4, 7), (12, 24), 3, mix(stone=2, calcite=1), one("alexscaves:guano_block"), None,
                   one("alexscaves:guano_layer"), 0.5, 0.15, False, 40, None, "local_modifications",
                   ["minecraft:stony_shore", "#c:is_stony_shores", f"{NS}:black_sand_coast"],
                   "a sea cliff of nesting ledges white with guano, for saltpetre"),
    # The last of the second wave (#1671). The beaver dam and the cut bank stand on the drainage plan's own streams and
    # are built by the drainage pass (StreamWorks, after the carve), one in `rarity` of the straight runs or hard bends;
    # their rows write the configured feature (blocks, `one_in`) and the biome tag, and no placed feature.
    "beaver_dam": ("dam", (8, 12), (1, 2), 0, mix(mangrove_roots=3, mud=2, stripped_spruce_log=1),
                   mix(mud=2, packed_mud=1), None, mix(stripped_birch_log=2, stripped_oak_log=1), 0.5, 0, False, 5,
                   None, None, ["#c:is_forest", "#c:is_taiga", "#c:is_swamp", "#c:is_old_growth", "minecraft:meadow",
                                f"{NS}:sedgemere", f"{NS}:hazel_coppice", f"{NS}:lichen_woodland"],
                   "a stream ponded behind a beavers' dam: still water, a lodge, and gnawed wood on the banks"),
    "cut_bank": ("cut_bank", (6, 10), (4, 7), 0, mix(dirt=3, coarse_dirt=2, gravel=1, clay=1),
                 mix(sand=2, gravel=1), None, one("minecraft:hanging_roots"), 0.5, 0.03, False, 3, None, None,
                 ["#minecraft:is_overworld"],
                 "a sheer earth bank on a stream's bend, its layers bare: clay and gravel to dig, burrows in its face"),
    "bee_tree": ("snag", (3, 4), (7, 11), (2, 3), mix(oak_log=3, birch_log=1), one("minecraft:bee_nest"), None,
                 mix(dandelion=2, poppy=1, cornflower=1, oxeye_daisy=1), 0.35, 0, False, 70, None, "vegetal_decoration",
                 ["minecraft:flower_forest", "minecraft:meadow", "minecraft:birch_forest", "#c:is_plains",
                  "#c:is_forest", f"{NS}:hazel_coppice"],
                 "a dead tree with a wild hive in it: honey, comb and a swarm to take home for the apiary"),
    "quicksand_flat": ("vents", (6, 10), 1, 0, mix(sand=5, smooth_sandstone=1), one("bloomingnature:quicksand"), None,
                       None, 0, 0.3, False, 90, "frontier", "local_modifications",
                       ["#c:is_desert", f"{NS}:stormglass_erg", f"{NS}:saltcrust_flats"],
                       "a sand flat hiding quicksand: a hazard to read the ground for"),
}
# Built by the drainage pass on the plan's streams (StreamWorks), not placed: shape -> which reaches it takes.
STREAM = {"beaver_dam", "cut_bank"}
# Microbiomes that stand in water up to this deep (the rest only on dry ground).
WET = {"sea_stack": 10, "sea_cave": 4}
# Microbiomes whose fluid or block comes from an optional mod: guard their features and biome modifiers with mod_loaded.
MODS = {"tar_pit": "oritech", "bird_cliff": "alexscaves", "quicksand_flat": "bloomingnature"}
# Pools placed from the drainage plan (#1580, #1582; Ian's rule that every water joins the Boundary Seas), not by chance:
# exile_wilderness:plan_water gives each headwater's spring a few blocks up the slope from where its stream rises (a
# spring head at every named stream's source; in cold country past the Settling a warm pool on it, one source in the
# rarity), or the middle of each small named lake (a kettle pond's clay bed, a crater lake's tuff rim). Their landforms
# are anchored there rather than at the chunk's centre.
PLAN = {"spring_head": {"site": "spring"}, "warm_spring": {"site": "spring"},
        "kettle_pond": {"site": "lake", "max_cells": 4}, "crater_lake": {"site": "lake", "max_cells": 9}}
# Landforms the realm history reads at seed time (#1674): tried where the seed's plan says (exile_wilderness:ore_plan,
# the same one-in-N odds, thinned on the ball from the seed), not by a rarity roll nothing outside chunk generation
# can know, so the land survey lists each as a cave mouth or as volcanic ground where the game then builds it.
LORE = {"sinkhole": "cave", "sea_cave": "cave", "painted_shelter": "cave",
        "cinder_cone": "volcanic", "fumarole_field": "volcanic", "mud_pots": "volcanic"}
# In a cave, under a ceiling of this rock, between these heights; tries per chunk that passes the rarity.
CAVE = {"flowstone": ("limestone_cave", 8, 90, 24)}

# What a player takes from a microbiome besides its blocks (LandformFinds), by plain id so another mod's may be named.
# Specimens (#788, Core's rockhounding #315): a boulder's stone -> the specimens its top cracks can hold.
CORE = "exile_core"
EXTRA = {
    "tor": {"specimens": {"minecraft:granite": [f"{CORE}:quartz_point", f"{CORE}:beryl_crystal"],
                          "minecraft:andesite": [f"{CORE}:pyrite_cube"]}, "specimen_chance": 0.03},
    "erratic": {"specimens": {"minecraft:granite": [f"{CORE}:quartz_point", f"{CORE}:beryl_crystal"],
                              "minecraft:diorite": [f"{CORE}:quartz_point"],
                              "minecraft:andesite": [f"{CORE}:pyrite_cube"],
                              "minecraft:tuff": [f"{CORE}:geode_nodule"],
                              "minecraft:deepslate": [f"{CORE}:pyrite_cube"]}, "specimen_chance": 0.03},
    # Critters for a terrarium (#791, #314) in the litter beside a fallen trunk: each of four tries rolls the chance.
    # Stag beetles (Act 0) in every deadfall; banana slugs (Act 1), redwood-forest natives, by the redwood's.
    "deadfall": {"critters": ["crittersandcompanions:stag_beetle"], "critter_chance": 0.3},
    "redwood_deadfall": {"critters": ["alexsmobs:banana_slug", "crittersandcompanions:stag_beetle"],
                         "critter_chance": 0.35},
    # Hoodoo caps hold what the badlands' rockhound finds (#1671).
    "hoodoos": {"specimens": {"minecraft:sandstone": [f"{CORE}:geode_nodule"]}, "specimen_chance": 0.04},
}


# Each microbiome but these is a named place (#1038): the configured feature records its site, and a player who walks
# onto it finds it by the name voices.json gives its kind ("Hazelwynd Tor"). A fallen log is not a place.
UNNAMED = {"deadfall", "redwood_deadfall", "driftwood_strand"}


LIMESTONES = [{"id": b, "required": False} for b in (
    "create:limestone", "quark:limestone", "alexscaves:limestone", "bloomingnature:travertin",
    "bloomingnature:marlstone", f"{NS}:chalk")]


def tag_value(v):
    return {"id": v, "required": False}


for name, (shape, radius, height, rim, body, inner, fluid, dressing, dchance, ichance, thaw, rarity, ring, step,
           biomes, _gives) in MICRO.items():
    config = {"shape": shape, "radius": span(*radius) if isinstance(radius, tuple) else radius,
              "height": span(*height) if isinstance(height, tuple) else height, "body": body, "inner": inner}
    if rim:
        config["rim"] = span(*rim) if isinstance(rim, tuple) else rim
    if fluid:
        config["fluid"] = fluid
    if dressing:
        config["dressing"] = dressing
        config["dressing_chance"] = dchance
    if ichance:
        config["inner_chance"] = ichance
    if thaw:
        config["thaw"] = True
    if name in CAVE:
        config["host"] = f"#{NS}:{CAVE[name][0]}"
    config.update(EXTRA.get(name, {}))
    if name not in UNNAMED:
        config["site"] = name
    if name in PLAN:
        config["anchored"] = True
    if name in STREAM:
        config["one_in"] = rarity
    cond = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": MODS[name]}]} if name in MODS else {}
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {**cond, "type": f"{NS}:landform", "config": config})
    if name in STREAM:
        w(f"data/{NS}/tags/worldgen/biome/has_microbiome/{name}.json", {"values": [tag_value(b) for b in biomes]})
        continue
    placement = [{"type": "minecraft:rarity_filter", "chance": rarity}] if rarity else []
    if name in CAVE:
        _, lo, hi, tries = CAVE[name]
        w(f"data/{NS}/tags/block/{CAVE[name][0]}.json", {"values": LIMESTONES})
        placement += [{"type": "minecraft:count", "count": tries}, {"type": "minecraft:in_square"},
                      {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
                          "min_inclusive": {"absolute": lo}, "max_inclusive": {"absolute": hi}}},
                      {"type": "minecraft:environment_scan", "direction_of_search": "down", "max_steps": 12,
                       "target_condition": {"type": "minecraft:solid"},
                       "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}},
                      {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": 1}, {"type": "minecraft:biome"}]
        w(f"data/{NS}/worldgen/configured_feature/{name}.json", {**cond, "type": f"{NS}:landform", "config": config})
        w(f"data/{NS}/worldgen/placed_feature/{name}.json", {**cond, "feature": f"{NS}:{name}", "placement": placement})
        w(f"data/{NS}/tags/worldgen/biome/has_microbiome/{name}.json", {"values": [tag_value(b) for b in biomes]})
        w(f"data/{NS}/neoforge/biome_modifier/microbiome_{name}.json", {
            **cond, "type": "neoforge:add_features", "biomes": f"#{NS}:has_microbiome/{name}",
            "features": f"{NS}:{name}", "step": step})
        continue
    planned = name in LORE and rarity and name not in PLAN
    if planned:
        placement = [{"type": f"{NS}:ore_plan", "ore": name, "chance": rarity, "reads_as": LORE[name], "globe": True}]
    elif name in PLAN:
        # The plan's own sites, one per spring or lake (the plan is read on the ball, so no thinning either).
        placement.append({"type": f"{NS}:plan_water", **PLAN[name]})
    elif name not in UNNAMED:
        # A named place is a counted find: kept with probability k, so it stands as thick per area of ball from the
        # Wake to the Outlands (#1617). A fallen log is decoration, per column like trees.
        placement.append({"type": f"{NS}:globe_density"})
    if name not in PLAN and not planned:
        placement.append({"type": "minecraft:in_square"})
    placement += [{"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
                  {"type": "minecraft:surface_water_depth_filter", "max_water_depth": WET.get(name, 0)},
                  {"type": "minecraft:biome"}]
    if ring:
        placement.append({"type": f"{NS}:ring", "from": ring})
    w(f"data/{NS}/worldgen/placed_feature/{name}.json", {**cond, "feature": f"{NS}:{name}", "placement": placement})
    w(f"data/{NS}/tags/worldgen/biome/has_microbiome/{name}.json", {"values": [tag_value(b) for b in biomes]})
    w(f"data/{NS}/neoforge/biome_modifier/microbiome_{name}.json", {
        **cond, "type": "neoforge:add_features", "biomes": f"#{NS}:has_microbiome/{name}",
        "features": f"{NS}:{name}", "step": step})

# The fumarole vent: a block of its own (FumaroleBlock), cut with a pickaxe; its crust breaks into sulphur.
w(f"assets/{NS}/blockstates/fumarole.json", {"variants": {"": {"model": f"{NS}:block/fumarole"}}})
w(f"assets/{NS}/models/block/fumarole.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/fumarole", "side": "minecraft:block/tuff", "bottom": "minecraft:block/tuff"}})
w(f"assets/{NS}/models/item/fumarole.json", {"parent": f"{NS}:block/fumarole"})
w(f"data/{NS}/loot_table/blocks/fumarole.json", {
    "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "chemlib"}],
    "type": "minecraft:block", "random_sequence": f"{NS}:blocks/fumarole",
    "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:alternatives", "children": [
        {"type": "minecraft:item", "name": f"{NS}:fumarole", "conditions": [{"condition": "minecraft:match_tool",
            "predicate": {"predicates": {"minecraft:enchantments": [
                {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]},
        {"type": "minecraft:item", "name": "chemlib:sulfur_dust", "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}},
            {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune",
             "formula": "minecraft:uniform_bonus_count", "parameters": {"bonusMultiplier": 1}},
            {"function": "minecraft:explosion_decay"}]}]}]}]})

# One Lens stop per microbiome: place one well apart from the others, then look at it from up and across.
stops = []
for i, name in enumerate(MICRO):
    x, z = 1800 + 160 * i, 1800
    if name in STREAM:  # built on the plan's streams, not placeable: go to the nearest one the drainage pass built (#3428)
        stops.append({"name": name.replace("_", "-"), "phases": [
            {"commands": [f"tp @s {x} 200 {z}"], "wait_ticks": 200},
            {"commands": [f"exile_wilderness drainage nearest {name} tp"], "wait_ticks": 200},
            {"commands": ["tp @s ~-12 ~8 ~-12 facing ~ ~-2 ~"]}]})
        continue
    if name in CAVE:  # a limestone chamber hollowed 60 blocks up, the feature placed in it, looked at from inside
        stops.append({"name": name.replace("_", "-"), "phases": [
            {"commands": [f"tp @s {x} 200 {z}"], "wait_ticks": 200},
            {"commands": [f"fill {x - 12} 180 {z - 12} {x + 12} 194 {z + 12} create:limestone",
                          f"fill {x - 9} 183 {z - 9} {x + 9} 190 {z + 9} air",
                          f"execute positioned {x} 184 {z} run place feature {NS}:{name}",
                          f"setblock {x} 190 {z} minecraft:light[level=15]"], "wait_ticks": 40},
            {"commands": [f"tp @s {x + 8} 186 {z + 8} 135 5"]}]})
        continue
    stops.append({"name": name.replace("_", "-"), "phases": [
        {"commands": [f"tp @s {x} 200 {z}"], "wait_ticks": 200},
        {"commands": [f"execute positioned {x} 100 {z} run place feature {NS}:{name}"], "wait_ticks": 40},
        {"commands": [f"tp @s {x + 24} 200 {z + 24}", "@ground 18 135 30"]}]})
os.makedirs(os.path.dirname(TOUR), exist_ok=True)
with open(TOUR, "w") as f:
    json.dump({"_comment": "The microbiomes (#503, docs/biomes.md): each placed at a fixed spot in the Settling ring, "
                           "then a shot from up and across. Generated by mods/exile-wilderness/tools/gen_microbiomes.py.",
               "render_distance": 12, "wait_ticks": 120,
               "setup": ["gamemode spectator", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false",
                         "gamerule doMobSpawning false", "time set 6000", "weather clear"],
               "stops": stops}, f, indent=2)
    f.write("\n")
print(f"wrote {len(MICRO)} microbiomes")
