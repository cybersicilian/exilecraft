"""Writes the ten drafted ring biomes (#1659, docs/biomes.md "Thirteen of our own") from one table: Blackmoss Fen,
Heathmoor and Fogwood (Settling); Banded Scarps, Saltcrust Flats, Sinkwater Karst and Stormglass Erg (Frontier);
Smokewater Hollows and Tusk Steppe (Hardlands); Stonewood Barrens (Outlands). Also the three altitude bands (#1668):
Krummholz, Alpine Tundra and Summit Scree, which the ring layer gives by height (AltitudeBands), not by slot sharing.

    python3 mods/exile-wilderness/tools/gen_ring_biomes.py

Each is palette-only (#1654): tagged #exile_wilderness:palette_only, it has no climate slot of its own and appears only
where the rings' slot sharing puts it, on the ground of its `like` biome (rings/overworld.json slot_sharing.like). Its
feature lists start from one vanilla biome's (`base`, read from the client jar), drop what does not belong and append
our own, so the global feature order stays acyclic (#199). Its ground comes from an exile_wilderness:ground_cover feature
in the last step, not a surface rule. Landforms reuse the microbiomes' feature (#503). Trees are Dynamic Trees'
(exile-core trees/exile_core/world_gen/default.json). Writes biomes, features, tags, spawn modifiers, lang and the Lens
tour `ring-biomes`. Also writes the ring biomes' own blocks' resources (RingBlocks): Blackmoss Fen peat (#1708), its
model, loot, tags, lang and slow-fuel burn time; its texture is tools/textures/designs_rings.py's. Stonewood Barrens
petrified trunks (#1711): the family is tools/textures/blockdata.py's, the trunks and the heart's specimen are here.
"""
import json
import pathlib

from biomegen import NS, ROOT, derive_steps, i, merge_lang, merge_tag, mob, spawns_modifier, w, write_biome

TOUR = pathlib.Path(__file__).resolve().parents[2] / "exile-lens/tours/ring-biomes.json"


def mc(block):
    return block if ":" in block else f"minecraft:{block}"


def one(block):
    return {"type": "minecraft:simple_state_provider", "state": {"Name": mc(block)}}


def mix(**weights):
    """A weighted provider: mix(granite=2, quark__jasper=1); a __ in a key becomes the colon."""
    ids = {mc(k.replace("__", ":")): v for k, v in weights.items()}
    if len(ids) == 1:
        return one(next(iter(ids)))
    return {"type": "minecraft:weighted_state_provider",
            "entries": [{"weight": v, "data": {"Name": k}} for k, v in ids.items()]}


def patches(seed, *blocks, scale=0.035):
    """Blocks in broad patches by noise, not speckled: the list runs from low noise to high."""
    return {"type": "minecraft:noise_provider", "seed": seed, "noise": {"firstOctave": 0, "amplitudes": [1.0]},
            "scale": scale, "states": [{"Name": mc(b)} for b in blocks]}


def span(v):
    return v if isinstance(v, int) else {"type": "minecraft:uniform", "min_inclusive": v[0], "max_inclusive": v[1]}


def layer(state, depth):
    return {"state": state if isinstance(state, dict) else one(state), "depth": span(depth)}


def placed(name, feature_id, placement):
    w(f"data/{NS}/worldgen/placed_feature/{name}.json", {"feature": feature_id, "placement": placement})
    return i(name)


def landform(name, rarity, site=None, **config):
    """A landform (LandformConfig) placed one in `rarity` chunks of its biome; a `site` names it as a place."""
    for k in ("radius", "height", "rim"):
        if k in config:
            config[k] = span(config[k])
    if site:
        config["site"] = site
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": f"{NS}:landform", "config": config})
    placement = [{"type": "minecraft:rarity_filter", "chance": rarity}]
    if site:
        placement.append({"type": f"{NS}:globe_density"})
    placement += [{"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
                  {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0}, {"type": "minecraft:biome"}]
    return placed(name, i(name), placement)


def ground(name, biome_id, layers=(), strata=None, dunes=0, clear=False):
    """The biome's own ground (GroundCoverConfig), run once per chunk in the last step."""
    config = {"biome": i(biome_id), "layers": list(layers)}
    if strata:
        depth, dip, bands = strata
        config["strata"] = {"depth": depth, "dip": dip,
                            "bands": [{"state": s if isinstance(s, dict) else one(s), "thickness": t} for s, t in bands]}
    if dunes:
        config["dunes"] = dunes
    if clear:
        config["clear"] = True
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": f"{NS}:ground_cover", "config": config})
    return placed(name, i(name), [])


def scatter(name, configured, count, heightmap="MOTION_BLOCKING"):
    """A vanilla configured patch under our own placed id, so its place in the feature order is ours alone."""
    return placed(name, mc(configured), [{"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
                                         {"type": "minecraft:heightmap", "heightmap": heightmap},
                                         {"type": "minecraft:biome"}])


def trees(name, configured, sapling, rarity):
    """A vanilla tree, sparse; Dynamic Trees cancels it and grows its own where the pack has Dynamic Trees."""
    return placed(name, mc(configured), [
        {"type": "minecraft:rarity_filter", "chance": rarity}, {"type": "minecraft:in_square"},
        {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"},
        {"type": "minecraft:block_predicate_filter", "predicate": {
            "type": "minecraft:would_survive", "state": {"Name": mc(sapling), "Properties": {"stage": "0"}}}},
        {"type": "minecraft:biome"}])


def column(name, layers, count):
    """Standing columns (vanilla block_column) of (height, block) layers from the ground up, `count` per chunk where
    the ground is solid: the Barrens' petrified trunks. A column cut short by something overhead loses its top."""
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": "minecraft:block_column", "config": {
        "direction": "up", "prioritize_tip": False,
        "allowed_placement": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
        "layers": [{"height": span(h), "provider": one(b)} for h, b in layers]}})
    return placed(name, i(name), [
        {"type": "minecraft:count", "count": span(count)}, {"type": "minecraft:in_square"},
        {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"},
        {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
            {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
            {"type": "minecraft:solid", "offset": [0, -1, 0]}]}},
        {"type": "minecraft:biome"}])


def flowers(name, provider, tries, count):
    feature = {"feature": {"type": "minecraft:simple_block", "config": {"to_place": provider}},
               "placement": [{"type": "minecraft:block_predicate_filter",
                              "predicate": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}}]}
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": "minecraft:random_patch", "config": {
        "tries": tries, "xz_spread": 7, "y_spread": 3, "feature": feature}})
    return scatter(name, i(name), count)


WATER = {"Name": "minecraft:water", "Properties": {"level": "0"}}
LAKES, LOCAL, VEGETAL, TOP = 1, 2, 9, 10
GRANITE_FINDS = {"specimens": {"minecraft:granite": ["exile_core:quartz_point", "exile_core:beryl_crystal"]},
                 "specimen_chance": 0.05}

# ---- The ten ---------------------------------------------------------------------------------------------------
# name: title, ring, like (slot_sharing), base (vanilla feature lists), temperature, downfall, precipitation, effects,
# drop (base features left out), add (step -> our features), creatures, mods' spawns, biome tags.
B = {}


def biome(name, title, ring, like, base, temperature, downfall, effects, drop=(), add=None, creatures=(),
          mods=None, tags=(), precipitation=True, water=None):
    B[name] = dict(title=title, ring=ring, like=like, base=base, temperature=temperature, downfall=downfall,
                   effects=effects, drop=drop, add=add or {}, creatures=list(creatures), mods=mods or {},
                   tags=list(tags), precipitation=precipitation, water=water)


biome("blackmoss_fen", "Blackmoss Fen", "settling", "swamp", "swamp", 0.35, 0.95,
      {"water": 0x3A3424, "water_fog": 0x16140C, "grass_color": 0x8A8746, "foliage_color": 0x7A6B3A},
      drop=["trees_swamp", "flower_swamp", "patch_dead_bush", "patch_sugar_cane_swamp", "patch_pumpkin",
            "seagrass_swamp"],
      add={LOCAL: [landform("fen_pool", 3, site="kettle_pond", shape="bowl", radius=(3, 6), height=(2, 3),
                            body=mix(mud=3, coarse_dirt=1), inner=one("mud"), fluid=WATER,
                            dressing=mix(moss_carpet=3, exile_wilderness__rush=1), dressing_chance=0.4)],
           VEGETAL: [trees("fen_spruce", "spruce", "spruce_sapling", 6), trees("fen_birch", "birch", "birch_sapling", 9),
                     scatter("fen_grass", "patch_grass", 4)],
           TOP: [ground("fen_ground", "blackmoss_fen",
                        [layer(patches(1659, "grass_block", "moss_block", "podzol", "moss_block", "grass_block"), 1),
                         layer(i("peat"), (2, 4))])]},
      creatures=[mob("minecraft:frog", 10, 2, 5), mob("minecraft:rabbit", 3, 1, 2)],
      mods={"alexsmobs": [mob("alexsmobs:moose", 5, 1, 2), mob("alexsmobs:crow", 6, 2, 4)],
            "crittersandcompanions": [mob("crittersandcompanions:dragonfly", 6, 1, 3)]},
      tags=["c:is_swamp", "c:is_wet/overworld", "minecraft:has_structure/mineshaft"],
      water=[mob("minecraft:salmon", 2, 1, 2)])

biome("heathmoor", "Heathmoor", "settling", "windswept_hills", "windswept_hills", 0.3, 0.5,
      {"grass_color": 0x8C8752, "foliage_color": 0x7E6E44, "sky": 0x86A3CC},
      drop=["trees_windswept_hills", "flower_default", "patch_sugar_cane", "patch_pumpkin"],
      add={LOCAL: [landform("heathmoor_tor", 4, site="tor", shape="boulders", radius=(3, 5), height=(3, 6),
                            body=mix(granite=5, andesite=1), inner=one("mossy_cobblestone"), inner_chance=0.08,
                            **GRANITE_FINDS)],
           VEGETAL: [scatter("heathmoor_bracken", "patch_large_fern", 3),
                     flowers("heathmoor_bloom", mix(allium=3, lilac=1), 48, 2),
                     trees("heathmoor_spruce", "spruce", "spruce_sapling", 40)]},
      creatures=[mob("minecraft:sheep", 8, 2, 4), mob("minecraft:rabbit", 6, 2, 3)],
      mods={"alexsmobs": [mob("alexsmobs:crow", 6, 2, 4), mob("alexsmobs:bald_eagle", 2, 1, 1)]},
      tags=["minecraft:is_hill", "c:is_hill", "c:is_windswept", "minecraft:has_structure/mineshaft"])

biome("fogwood", "Fogwood", "settling", "taiga", "taiga", 0.3, 0.9,
      {"fog": 0xB4BEC2, "sky": 0x9AABB5, "water": 0x3D5A5E, "water_fog": 0x14262A, "grass_color": 0x5E8A4E,
       "foliage_color": 0x4E7A44},
      drop=["flower_default", "patch_sugar_cane", "patch_pumpkin"],
      add={VEGETAL: [landform("fogwood_deadfall", 6, shape="log", radius=(4, 7), height=(1, 2),
                              body=mix(spruce_log=4, dark_oak_log=1), inner=one("moss_block"), inner_chance=0.2,
                              dressing=mix(moss_carpet=5, brown_mushroom=1, fern=1, exile_wilderness__sulphur_shelf=2),
                              dressing_chance=0.5,
                              critters=["alexsmobs:banana_slug", "spawn:snail"], critter_chance=0.35)],
           TOP: [ground("fogwood_ground", "fogwood",
                        [layer(patches(1660, "podzol", "grass_block", "moss_block", "grass_block", "podzol"), 1)])]},
      creatures=[mob("minecraft:wolf", 4, 2, 3), mob("minecraft:fox", 4, 2, 3), mob("minecraft:rabbit", 4, 2, 3)],
      mods={"alexsmobs": [mob("alexsmobs:banana_slug", 6, 1, 2)], "spawn": [mob("spawn:snail", 4, 1, 2)]},
      tags=["minecraft:is_taiga", "c:is_taiga", "c:is_tree/coniferous", "c:is_wet/overworld",
            "minecraft:has_structure/mineshaft", f"{NS}:dense_fog"])

biome("banded_scarps", "Banded Scarps", "frontier", "savanna_plateau", "badlands", 1.4, 0.1,
      {"grass_color": 0xA8A060, "foliage_color": 0x9E9A5A, "sky": 0x8AB4E6},
      drop=["patch_sugar_cane_badlands", "patch_pumpkin", "patch_cactus_decorated"],
      add={TOP: [ground("scarps_ground", "banded_scarps", [layer(patches(1661, "coarse_dirt", "gravel", "coarse_dirt"), 1)],
                        strata=(48, 3, [("quark:shale", 3), ("create:limestone", 2), ("quark:jasper", 2),
                                        ("quark:shale", 2), (mix(deepslate=3, tuff=1), 1), ("create:limestone", 3),
                                        ("quark:jasper", 1)]))]},
      creatures=[mob("minecraft:armadillo", 6, 1, 2), mob("minecraft:rabbit", 3, 1, 2)],
      mods={"alexsmobs": [mob("alexsmobs:roadrunner", 6, 1, 2), mob("alexsmobs:rattlesnake", 4, 1, 1)],
            "naturalist": [mob("naturalist:lizard", 6, 1, 2), mob("naturalist:vulture", 3, 1, 2)]},
      tags=["c:is_badlands", "minecraft:is_badlands", "c:is_dry/overworld", "c:is_hot/overworld"],
      precipitation=False)

biome("saltcrust_flats", "Saltcrust Flats", "frontier", "terralith:steppe", "desert", 0.8, 0.0,
      {"water": 0xC9A3A0, "water_fog": 0x7A5A58, "grass_color": 0xA9AE8A, "foliage_color": 0x9CA38A, "sky": 0x9EC4EA},
      drop=["desert_well", "flower_default", "patch_grass_badlands", "patch_sugar_cane_desert", "patch_pumpkin",
            "patch_cactus_desert", "fossil_upper"],
      add={LOCAL: [landform("brine_pool", 3, shape="bowl", radius=(3, 7), height=(1, 2), body=one("exile_wilderness:salt_crust"),
                            inner=mix(exile_wilderness__salt_crust=3, expandeddelight__salt_ore=1), fluid=WATER)],
           TOP: [ground("saltcrust_ground", "saltcrust_flats",
                        [layer("exile_wilderness:salt_crust", 1), layer("expandeddelight:salt_ore", (1, 3)), layer("sand", 2),
                         layer("sandstone", 3)], clear=True)]},
      creatures=[mob("minecraft:rabbit", 4, 1, 2)],
      mods={"alexsmobs": [mob("alexsmobs:jerboa", 8, 1, 3)],
            "naturalist": [mob("naturalist:desert_scorpion", 4, 1, 1)]},
      tags=["c:is_desert", "c:is_dry/overworld", "c:is_temperate/overworld"], precipitation=False)

biome("sinkwater_karst", "Sinkwater Karst", "frontier", "jungle", "jungle", 0.9, 0.9,
      {"water": 0x2FC2B8, "water_fog": 0x0E4E4A, "grass_color": 0x59B04A, "foliage_color": 0x3EA035},
      drop=["bamboo_light", "patch_sugar_cane", "patch_pumpkin"],
      add={LOCAL: [landform("karst_sinkhole", 4, site="sinkhole", shape="shaft", radius=(3, 6), height=(18, 30),
                            body=mix(create__limestone=5, mossy_cobblestone=1), inner=mix(gravel=2, clay=1),
                            fluid=WATER, dressing=mix(moss_carpet=2, fern=1), dressing_chance=0.4)],
           TOP: [ground("karst_ground", "sinkwater_karst", [layer("grass_block", 1), layer("dirt", (2, 3))],
                        strata=(30, 2, [("create:limestone", 1)]))]},
      creatures=[mob("minecraft:parrot", 10, 1, 2), mob("minecraft:ocelot", 2, 1, 2), mob("minecraft:chicken", 4, 2, 3)],
      mods={"alexsmobs": [mob("alexsmobs:capuchin_monkey", 8, 2, 4), mob("alexsmobs:toucan", 6, 1, 2)]},
      tags=["minecraft:is_jungle", "c:is_jungle", "c:is_wet/overworld", "c:is_hot/overworld",
            "minecraft:has_structure/mineshaft"],
      water=[mob("minecraft:tropical_fish", 6, 2, 4)])

biome("stormglass_erg", "Stormglass Erg", "frontier", "savanna_plateau", "desert", 1.2, 0.0,
      {"sky": 0x7F8C9B, "fog": 0xA8A49A, "grass_color": 0xBFB78A, "foliage_color": 0xAEA77A},
      drop=["desert_well", "flower_default", "patch_grass_badlands", "patch_sugar_cane_desert", "patch_pumpkin",
            "patch_cactus_desert", "brown_mushroom_normal", "red_mushroom_normal"],
      add={TOP: [ground("erg_ground", "stormglass_erg", [layer("sand", 4), layer("sandstone", 4)], dunes=10,
                        clear=True)]},
      creatures=[mob("minecraft:rabbit", 3, 1, 2)],
      mods={"alexsmobs": [mob("alexsmobs:roadrunner", 6, 1, 2), mob("alexsmobs:emu", 6, 2, 4)]},
      tags=["c:is_desert", "c:is_sandy", "c:is_dry/overworld", "c:is_hot/overworld",
            "exile_wilderness:lightning_prone"], precipitation=False)

biome("smokewater_hollows", "Smokewater Hollows", "hardlands", "taiga", "snowy_plains", 0.2, 0.6,
      {"water": 0x3FA3A0, "water_fog": 0x103838, "grass_color": 0x6FA35A, "foliage_color": 0x5E9A4E, "fog": 0xD6DEE2},
      drop=["trees_snowy", "flower_default", "patch_sugar_cane", "patch_pumpkin"],
      # After the freeze pass, so the springs' thaw and open water last (as the warm spring microbiome).
      add={TOP: [landform("smokewater_spring", 3, site="warm_spring", shape="bowl", radius=(3, 7), height=(2, 3),
                          rim=(1, 2), body=mix(calcite=4, tuff=2), inner=one("calcite"), fluid=WATER,
                          dressing=mix(short_grass=4, fern=1), dressing_chance=0.6, thaw=True)]},
      creatures=[mob("minecraft:rabbit", 6, 2, 3), mob("minecraft:fox", 4, 2, 3)],
      mods={"alexsmobs": [mob("alexsmobs:snow_leopard", 3, 1, 1)]},
      tags=["c:is_snowy", "c:is_cold/overworld", "minecraft:spawns_snow_foxes", "minecraft:spawns_white_rabbits",
            "minecraft:has_structure/mineshaft"],
      water=[mob("minecraft:salmon", 4, 1, 3)])

biome("tusk_steppe", "Tusk Steppe", "hardlands", "terralith:steppe", "snowy_plains", 0.2, 0.2,
      {"grass_color": 0xB8B072, "foliage_color": 0xA8A068, "sky": 0x84ACE4},
      drop=["trees_snowy", "flower_default", "patch_sugar_cane", "patch_pumpkin"],
      add={VEGETAL: [scatter("steppe_grass", "patch_grass", 12), scatter("steppe_tall_grass", "patch_tall_grass", 3)]},
      creatures=[mob("minecraft:wolf", 6, 2, 4), mob("minecraft:rabbit", 4, 2, 3), mob("minecraft:horse", 3, 2, 4)],
      mods={"naturalist": [mob("naturalist:mammoth", 6, 2, 4)], "alexsmobs": [mob("alexsmobs:bison", 8, 3, 6)]},
      tags=["c:is_plains", "c:is_cold/overworld", "c:is_dry/overworld", "minecraft:has_structure/mineshaft"])

biome("stonewood_barrens", "Stonewood Barrens", "outlands", "wooded_badlands", "wooded_badlands", 1.6, 0.0,
      {"grass_color": 0xA89060, "foliage_color": 0x9E8458, "sky": 0x9AAFD2},
      drop=["trees_badlands", "patch_sugar_cane_badlands", "patch_pumpkin", "patch_cactus_decorated"],
      # After the ground, so the trunks stand on it (#1711): standing trunks with a heart a block or two up, and
      # fallen ones broken into rounds, a heart now and then where the stone shows opal.
      add={TOP: [ground("barrens_ground", "stonewood_barrens",
                        [layer(patches(1662, "coarse_dirt", "red_sand", "coarse_dirt"), 1), layer("red_sandstone", 2)],
                        strata=(40, 3, [("orange_terracotta", 3), ("white_terracotta", 1), ("terracotta", 2),
                                        ("red_terracotta", 2), ("light_gray_terracotta", 1), ("yellow_terracotta", 1)])),
                 column("petrified_trunk", [((0, 1), i("petrified_log")), (1, i("petrified_heart")),
                                            ((1, 4), i("petrified_log"))], (0, 2)),
                 landform("petrified_deadfall", 4, shape="log", radius=(3, 6), height=(1, 2),
                          body=one(i("petrified_log")), inner=one(i("petrified_heart")), inner_chance=0.04)]},
      creatures=[mob("minecraft:armadillo", 4, 1, 2)],
      mods={"naturalist": [mob("naturalist:vulture", 4, 1, 2), mob("naturalist:lizard", 6, 1, 2)]},
      tags=["c:is_badlands", "minecraft:is_badlands", "c:is_plateau", "c:is_dry/overworld", "c:is_hot/overworld"],
      precipitation=False)

# ---- The altitude bands (#1668, docs/biome-expansion.md 3d) -------------------------------------------------------
# Not shared into any slot: the ring layer gives a land or mountain column its band by height over a treeline that falls
# with the climate (rings/overworld.json altitude_bands, AltitudeBands). Palette-only, so they are possible biomes, and
# own_slot, so slot sharing never deals them out. Mountain-tagged, so the frost wild garden grows in each.
BAND_TAGS = ["minecraft:is_mountain", "c:is_mountain", "c:is_cold/overworld", f"{NS}:own_slot", f"{NS}:altitude_band"]

biome("krummholz", "Krummholz", None, None, "grove", 0.2, 0.6,
      {"grass_color": 0x6E8A5A, "foliage_color": 0x4F6E45, "sky": 0x8AA8D6},
      drop=["trees_grove", "patch_sugar_cane", "patch_pumpkin"],
      # The treeline: wind-dwarfed spruce (Dynamic Trees, sparse) over juniper ground, the frost wild garden (where
      # juniper berries are foraged) thicker here than anywhere.
      add={VEGETAL: [scatter("krummholz_juniper", f"{NS}:wild_garden/frost", 1), scatter("krummholz_grass", "patch_grass", 3)],
           TOP: [ground("krummholz_ground", "krummholz",
                        [layer(patches(1668, "grass_block", "podzol", "coarse_dirt", "grass_block"), 1)])]},
      creatures=[mob("minecraft:rabbit", 4, 1, 2), mob("minecraft:fox", 3, 1, 2)],
      tags=BAND_TAGS + ["c:is_coniferous"])

biome("alpine_tundra", "Alpine Tundra", None, None, "snowy_slopes", 0.0, 0.5,
      {"grass_color": 0x8A9A6A, "foliage_color": 0x7A8A5C, "sky": 0x86A8DE},
      drop=["patch_sugar_cane", "patch_pumpkin"],
      # Above the trees: cushion plants and the alpine herbs, snow gentian and the Christmas rose, in short turf.
      add={VEGETAL: [flowers("alpine_herbs", mix(alpinewhispers__snow_gentian=3, alpinewhispers__christmas_rose=1), 24, 3),
                     flowers("alpine_cushion", mix(alpinewhispers__hoarfrost_grass=3, short_grass=1), 32, 4)],
           TOP: [ground("alpine_tundra_ground", "alpine_tundra",
                        [layer(patches(1669, "grass_block", "coarse_dirt", "grass_block", "stone"), 1)])]},
      creatures=[mob("minecraft:goat", 4, 1, 3), mob("minecraft:rabbit", 3, 1, 2)],
      tags=BAND_TAGS + ["c:is_snowy"])

biome("summit_scree", "Summit Scree", None, None, "jagged_peaks", -0.4, 0.4,
      {"sky": 0x7FA4E4},
      # The tops: loose scree of gravel and broken stone, and snowfields.
      add={TOP: [ground("summit_scree_ground", "summit_scree",
                        [layer(patches(1670, "gravel", "andesite", "snow_block", "gravel", "tuff", "snow_block"), (1, 3))])]},
      creatures=[mob("minecraft:goat", 5, 1, 3)],
      tags=BAND_TAGS + ["c:is_snowy", "c:is_peak"])

# ---- Writing ---------------------------------------------------------------------------------------------------
w(f"data/{NS}/tags/block/ground_cover_replaceable.json", {"_comment": (
    "Natural ground an exile_wilderness:ground_cover feature may replace (#1659): soil, sand, gravel, clay, snow and "
    "the overworld's stones, never a built block."), "values": [
    "#minecraft:dirt", "#minecraft:sand", "#minecraft:base_stone_overworld", "minecraft:gravel", "minecraft:sandstone",
    "minecraft:red_sandstone", "minecraft:clay", "minecraft:snow_block"]})

# ---- The ring biomes' own blocks (RingBlocks) --------------------------------------------------------------------
# Peat (#1708): a plain cube dug with a shovel; drops itself. A slow fuel: 2400 ticks (12 items), coal's is 1600.
PEAT_BURN = 2400
w(f"assets/{NS}/models/block/peat.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/peat"}})
w(f"assets/{NS}/blockstates/peat.json", {"variants": {"": {"model": f"{NS}:block/peat"}}})
w(f"assets/{NS}/models/item/peat.json", {"parent": f"{NS}:block/peat"})
w(f"data/{NS}/loot_table/blocks/peat.json", {"type": "minecraft:block", "random_sequence": f"{NS}:blocks/peat", "pools": [
    {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": i("peat")}],
     "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
merge_tag("block", "minecraft:mineable/shovel", [i("peat")])
FUELS = ROOT / "data/neoforge/data_maps/item/furnace_fuels.json"
fuels = json.loads(FUELS.read_text()) if FUELS.exists() else {"replace": False, "values": {}}
fuels["values"][i("peat")] = {"burn_time": PEAT_BURN}
w("data/neoforge/data_maps/item/furnace_fuels.json", fuels)

# Peat's follow-ups (#1806). Cold-smoking: peat in a smoking station's wood slot (Let's Do Smoker's own modifier
# recipe, the table its woods are in, not a second fuel table) smokes slowest of all and leaves the food the most
# nourishing: the longest time and the highest saturation and nutrition of any smoking material.
w(f"data/{NS}/recipe/smoking/peat.json", {
    "type": "smoker:smoker_modifier", "material": i("peat"),
    "modifiers": {"saturation": 0.1, "nutrition": 0.08}, "crafting_time": 2400,
    "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "smoker"}]})
# Jet in the peat face: a peat block dug by hand with a shovel can give a rough jet (Exile Core rockhounding, the
# table's "dig" field), jet's rough stone (docs/progression/gems.json). Placed peat rolls again, as placed stone does
# for the other specimens; the find's XP pays once.
merge_tag("block", f"{NS}:peat_faces", [i("peat")])
w(f"data/{NS}/exile/specimens/blackmoss.json", {
    "_note": "Blackmoss Fen (#1806, Exile Core rockhound/SpecimenTable): peat dug by hand with a shovel can give jet. "
             "Generated by tools/gen_ring_biomes.py.",
    "exile_core:rough_jet": {"in": f"#{NS}:peat_faces", "biome": "#c:is_swamp", "dig": "shovel_dig",
                             "chance": 0.01, "xp": 40}})

# Petrified wood (#1711): the family's blocks and recipes are tools/textures/blockdata.py's (families.json
# "petrified_wood"). Here: the heart's specimen. Breaking a trunk's heart with a pick can give agate's rough stone,
# the geode nodule (Exile Core rockhounding, #315; docs/progression/gems.json), or opal's, the rough opal (#2063): the
# 0.5 chance split, opal the rarer. Each row rolls on its own, so now and then a heart gives both.
merge_tag("block", f"{NS}:petrified_hearts", [i("petrified_heart")])
w(f"data/{NS}/exile/specimens/stonewood.json", {
    "_note": "Stonewood Barrens (#1711, Exile Core rockhound/SpecimenTable): the heart of a petrified trunk, broken "
             "with a pick, can give a specimen. Only worldgen places a heart, and Silk Touch gives the plain log, so "
             "each heart rolls once. Generated by tools/gen_ring_biomes.py.",
    "exile_core:geode_nodule": {"in": f"#{NS}:petrified_hearts", "chance": 0.35, "xp": 30},
    "exile_core:rough_opal": {"in": f"#{NS}:petrified_hearts", "chance": 0.15, "xp": 60}})

w(f"data/{NS}/tags/worldgen/biome/dense_fog.json", {"_comment": (
    "Biomes whose fog closes in (#1713, docs/biomes.md: the Fogwood's fog is its colour and distance, nothing else): "
    "while the camera stands in one, client/sky/DenseFog eases the render fog in to start at a third of the view "
    "distance and be solid by three quarters of it. Client only, no gameplay effect. Generated by tools/gen_ring_biomes.py."), "replace": False, "values": []})

LANG = {f"block.{NS}.peat": "Peat"}
for name, b in B.items():
    steps = derive_steps(b["base"], b["drop"], b["add"])
    write_biome(name, b["temperature"], b["downfall"], dict(b["effects"]), steps, b["creatures"], b["water"],
                b["precipitation"])
    for modid, spawners in b["mods"].items():
        spawns_modifier(f"{name}_{modid}", modid, i(name), spawners)
    for tag in ["minecraft:is_overworld", "minecraft:stronghold_biased_to", f"{NS}:palette_only"] + b["tags"]:
        merge_tag("worldgen/biome", tag, [i(name)])
    LANG[f"biome.{NS}.{name}"] = b["title"]
merge_lang(LANG)

# One Lens stop pair per biome, as the Wake's: fly to the nearest, a wide shot, then one at eye level.
stops = []
for name in B:
    slug = name.replace("_", "-")
    stops.append({"name": f"{slug}-wide", "phases": [{"commands": [f"@biome {i(name)}"], "wait_ticks": 240},
                                                    {"commands": ["@ground 30 30 25"]}]})
    stops.append({"name": f"{slug}-low", "phases": [{"commands": ["@ground 3 200 -15"]}]})
TOUR.write_text(json.dumps({
    "_comment": "The ten ring biomes (#1659, Exile Wilderness, docs/biomes.md) and the three altitude bands (#1668): fly "
                "to the nearest of each, a wide shot and an eye-level shot. They are palette-only, so a seed shows a ring "
                "biome only where slot sharing put it on its like biome's ground, and a band only over the treeline. "
                "Generated by mods/exile-wilderness/tools/gen_ring_biomes.py.",
    "render_distance": 20, "wait_ticks": 240,
    "setup": ["gamemode spectator", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false",
              "gamerule doMobSpawning false", "time set 6000", "weather clear"],
    "stops": stops}, indent=2) + "\n")
print(f"wrote {len(B)} biomes")
