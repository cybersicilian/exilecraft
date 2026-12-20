"""Writes the ring biomes: the ten drafted (#1659, docs/biomes.md "Thirteen of our own") from one table: Blackmoss Fen,
Heathmoor and Fogwood (Settling); Banded Scarps, Saltcrust Flats, Sinkwater Karst and Stormglass Erg (Frontier);
Smokewater Hollows and Tusk Steppe (Hardlands); Stonewood Barrens (Outlands). The three altitude bands (#1668):
Krummholz, Alpine Tundra and Summit Scree, which the ring layer gives by height (AltitudeBands), not by slot sharing. And
the Wake and Settling's eight (#1661), whose rows are ring_home.py's, and the far rings' nine (#1663), ring_far.py's.
The feature shorthands are ringtable.py's.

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
from ringtable import (B, GRANITE_FINDS, LOCAL, TOP, VEGETAL, WATER, biome, column, flowers, ground, landform, layer, mix,
                       one, patches, scatter, trees)

TOUR = pathlib.Path(__file__).resolve().parents[2] / "exile-lens/tours/ring-biomes.json"


# ---- The ten ---------------------------------------------------------------------------------------------------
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

# ---- The Wake and Settling's eight (#1661, docs/biome-expansion.md 3b): their rows are ring_home.py's ------------
import ring_home  # noqa: E402,F401  (joins B)

# ---- The Frontier, Hardlands and Outlands' nine (#1663, docs/biome-expansion.md 3b): their rows are ring_far.py's --
import ring_far  # noqa: E402,F401  (joins B)

# ---- The sub-biomes (#1670, docs/biome-expansion.md 3f), laid as blobs inside parents: ring_sub.py's -------------
import ring_sub  # noqa: E402,F401  (joins B)

# ---- Writing ---------------------------------------------------------------------------------------------------
w(f"data/{NS}/tags/block/ground_cover_replaceable.json", {"_comment": (
    "Natural ground an exile_wilderness:ground_cover feature may replace (#1659): soil, sand, gravel, clay, snow and "
    "the overworld's stones, never a built block."), "values": [
    "#minecraft:dirt", "#minecraft:sand", "#minecraft:base_stone_overworld", "minecraft:gravel", "minecraft:sandstone",
    "minecraft:red_sandstone", "minecraft:clay", "minecraft:snow_block"]})

# ---- The ring biomes' own blocks (RingBlocks) --------------------------------------------------------------------
# Peat (#1708): a plain cube dug with a shovel; drops itself. A slow fuel: 2400 ticks (12 items), coal's is 1600.
PEAT_BURN = 2400
# Gorse (#3266): fast, hot scrub fuel. Sprigs catch a kiln as kindling (50 ticks); bound into a faggot (4 sprigs) they
# burn quick and hot (240 ticks, shorter than a log's 300) and still serve as kiln kindling (exile/fuel/gorse.json
# overrides the kindling default so a faggot keeps its 240 energy while lighting a kiln at once).
GORSE_SPRIG_BURN = 50
GORSE_FAGGOT_BURN = 240
w(f"assets/{NS}/models/block/peat.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/peat"}})
w(f"assets/{NS}/blockstates/peat.json", {"variants": {"": {"model": f"{NS}:block/peat"}}})
w(f"assets/{NS}/models/item/peat.json", {"parent": f"{NS}:block/peat"})
w(f"data/{NS}/loot_table/blocks/peat.json", {"type": "minecraft:block", "random_sequence": f"{NS}:blocks/peat", "pools": [
    {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": i("peat")}],
     "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
merge_tag("block", "minecraft:mineable/shovel", [i("peat")])

# Gorse (#3266): cross-model shrub (block/gorse texture from tools/textures/designs_rings.py); item sprites for sprig
# and faggot are stand-ins awaiting ChatGPT drafts (#3315).
w(f"assets/{NS}/models/block/gorse.json", {
    "parent": "minecraft:block/cross", "textures": {"cross": f"{NS}:block/gorse"}, "render_type": "minecraft:cutout"})
w(f"assets/{NS}/blockstates/gorse.json", {"variants": {"": {"model": f"{NS}:block/gorse"}}})
w(f"assets/{NS}/models/item/gorse.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:block/gorse"}})
w(f"assets/{NS}/models/item/gorse_sprig.json", {
    "_comment": "Stand-in until ChatGPT item draft (#3315).",
    "parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:block/gorse"}})
w(f"assets/{NS}/models/item/gorse_faggot.json", {
    "_comment": "Stand-in until ChatGPT item draft (#3315).",
    "parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/wheat"}})
w(f"data/{NS}/loot_table/blocks/gorse.json", {
    "type": "minecraft:block", "random_sequence": f"{NS}:blocks/gorse",
    "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [{
        "type": "minecraft:alternatives",
        "children": [
            {"type": "minecraft:item", "name": i("gorse"), "conditions": [{
                "condition": "minecraft:match_tool", "predicate": {"predicates": {
                    "minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]},
            {"type": "minecraft:item", "name": i("gorse_sprig"),
             "conditions": [{"condition": "minecraft:any_of", "terms": [
                 {"condition": "minecraft:match_tool", "predicate": {"items": "#c:tools/shear"}},
                 {"condition": "minecraft:match_tool", "predicate": {"items": "#minecraft:axes"}}]}],
             "functions": [{"function": "minecraft:set_count",
                            "count": {"type": "minecraft:uniform", "min": 2.0, "max": 3.0}}]},
            {"type": "minecraft:item", "name": i("gorse_sprig"),
             "conditions": [{"condition": "minecraft:survives_explosion"}]}
        ]}]}]})
w(f"data/{NS}/recipe/gorse_faggot.json", {
    "type": "minecraft:crafting_shaped", "category": "misc",
    "pattern": ["GG", "GG"], "key": {"G": {"item": i("gorse_sprig")}},
    "result": {"id": i("gorse_faggot"), "count": 1}})
w(f"data/{NS}/exile/fuel/gorse.json", {
    "_comment": "Gorse faggot (#3266): counts as kiln kindling (#exile_core:pottery/kiln_kindling) while keeping its "
                "short hot burn energy (240 ticks, shorter than a log's 300) ahead of the kindling default (50).",
    "items": {i("gorse_faggot"): GORSE_FAGGOT_BURN}})
merge_tag("block", "minecraft:mineable/axe", [i("gorse")])
merge_tag("item", "exile_core:pottery/kiln_kindling", [i("gorse_sprig"), i("gorse_faggot")])

# Pinewood Barrens resin and pitch (#3267): resin tapped from Dynamic Trees exile_core:pine_resin_tap pods
# (RubberTapping, #exile_wilderness:resin_taps) and boiled to pitch at the Chemist's bench (exile_core:lab/pitch).
w(f"assets/{NS}/models/item/pine_resin.json", {
    "_comment": "Stand-in until ChatGPT item draft (#3315).",
    "parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/honeycomb"}})
w(f"assets/{NS}/models/item/pitch.json", {
    "_comment": "Stand-in until ChatGPT item draft (#3315).",
    "parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/charcoal"}})
w(f"data/{NS}/tags/block/resin_taps.json", {
    "_comment": "Dynamic Trees resin tap pods collected by hand or with a glass bottle into pine resin (#3267).",
    "replace": False, "values": [{"id": "exile_core:pine_resin_tap", "required": False}]})
merge_tag("item", "c:resins", [i("pine_resin"), {"id": "hexalia:tree_resin", "required": False}])

# Gall-Oak Pasture oak galls (#3268): drop from Dynamic Trees and vanilla oak leaves in Gall-Oak Pasture (unless
# sheared or silk-touched), leach richer tannin in the Chemist's tub, and crush into black dye.
w(f"assets/{NS}/models/item/oak_gall.json", {
    "parent": "minecraft:item/generated", "textures": {"layer0": i("item/oak_gall")}})
w(f"data/{NS}/loot_table/gameplay/oak_gall.json", {
    "type": "minecraft:block",
    "pools": [{"rolls": 1.0, "bonus_rolls": 0.0,
               "entries": [{"type": "minecraft:item", "name": i("oak_gall")}],
               "conditions": [
                   {"condition": "minecraft:survives_explosion"},
                   {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune",
                    "chances": [0.12, 0.16, 0.22, 0.3]}]}]})
w(f"data/{NS}/loot_modifiers/oak_gall.json", {
    "type": "neoforge:add_table",
    "conditions": [
        {"condition": "minecraft:any_of", "terms": [
            {"condition": "neoforge:loot_table_id", "loot_table_id": "dynamictrees:blocks/oak_leaves"},
            {"condition": "neoforge:loot_table_id", "loot_table_id": "dynamictrees:trees/leaves/oak"},
            {"condition": "neoforge:loot_table_id", "loot_table_id": "minecraft:blocks/oak_leaves"}]},
        {"condition": "minecraft:location_check", "predicate": {"biomes": i("gall_oak_pasture")}},
        {"condition": "minecraft:inverted", "term": {"condition": "minecraft:any_of", "terms": [
            {"condition": "minecraft:match_tool", "predicate": {"items": "#c:tools/shear"}},
            {"condition": "minecraft:match_tool", "predicate": {"predicates": {
                "minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]}}],
    "table": f"{NS}:gameplay/oak_gall"})

FUELS = ROOT / "data/neoforge/data_maps/item/furnace_fuels.json"
fuels = json.loads(FUELS.read_text()) if FUELS.exists() else {"replace": False, "values": {}}
fuels["values"][i("peat")] = {"burn_time": PEAT_BURN}
fuels["values"][i("gorse_sprig")] = {"burn_time": GORSE_SPRIG_BURN}
fuels["values"][i("gorse_faggot")] = {"burn_time": GORSE_FAGGOT_BURN}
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

# Outwash Plain (#1663, #3271, #3272, docs/biomes.md "One place per act", Act 6): the plain's gravel, dug with a
# shovel, yields glacial rock flour (polishing powder for gem cutting) and worn pebbles of the Hardlands mountains'
# Act 6 gems (Imperial Topaz, alexandrite and kunzite).
merge_tag("block", f"{NS}:outwash_gravel", ["minecraft:gravel"])
w(f"data/{NS}/exile/specimens/outwash.json", {
    "_note": "Outwash Plain (#1663, #3271, #3272, Exile Core rockhound/SpecimenTable and GemFinds): gravel dug with a "
             "shovel in the plain yields glacial rock flour and worn pebbles of the Hardlands Act 6 gems. Generated "
             "by tools/gen_ring_biomes.py.",
    "exile_core:rock_flour": {"in": f"#{NS}:outwash_gravel", "biome": i("outwash_plain"), "dig": "shovel_dig",
                              "chance": 0.25, "xp": 15},
    "exile_core:gem/topaz_pebble": {"in": f"#{NS}:outwash_gravel", "biome": i("outwash_plain"), "dig": "shovel_dig",
                                    "gem": "apotheosis:overworld/royalty", "min_purity": "flawed", "chance": 0.004,
                                    "xp": 50},
    "exile_core:gem/alexandrite_pebble": {"in": f"#{NS}:outwash_gravel", "biome": i("outwash_plain"),
                                          "dig": "shovel_dig", "gem": "exile_tinkers:chrysoberyl/alexandrite",
                                          "chance": 0.004, "xp": 50},
    "exile_core:gem/kunzite_pebble": {"in": f"#{NS}:outwash_gravel", "biome": i("outwash_plain"), "dig": "shovel_dig",
                                      "gem": "exile_tinkers:single/kunzite", "chance": 0.004, "xp": 50}})

# Titan's Rest opalised bone (#3272, Act 8): worldgen-only block inside the giants' femurs and ribs; breaking it
# drops a plain vanilla bone block (even with Silk Touch, so each block rolls once) and yields rough black opal to a pick.
w(f"assets/{NS}/models/block/opalised_bone.json", {
    "parent": "minecraft:block/cube_column",
    "textures": {"side": f"{NS}:block/opalised_bone", "end": f"{NS}:block/opalised_bone_top"}})
w(f"assets/{NS}/blockstates/opalised_bone.json", {"variants": {
    "axis=y": {"model": f"{NS}:block/opalised_bone"},
    "axis=z": {"model": f"{NS}:block/opalised_bone", "x": 90},
    "axis=x": {"model": f"{NS}:block/opalised_bone", "x": 90, "y": 90}}})
w(f"assets/{NS}/models/item/opalised_bone.json", {"parent": f"{NS}:block/opalised_bone"})
w(f"data/{NS}/loot_table/blocks/opalised_bone.json", {
    "type": "minecraft:block", "random_sequence": f"{NS}:blocks/opalised_bone",
    "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": "minecraft:bone_block"}],
               "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
merge_tag("block", "minecraft:mineable/pickaxe", [i("opalised_bone")])
merge_tag("block", f"{NS}:opalised_bones", [i("opalised_bone")])
w(f"data/{NS}/exile/specimens/titans_rest.json", {
    "_note": "Titan's Rest (#3272, Exile Core rockhound/SpecimenTable and GemFinds): opalised bone broken with a pick "
             "yields rough black opal; only worldgen places it and it drops plain bone blocks, so each block rolls once. "
             "Generated by tools/gen_ring_biomes.py.",
    "exile_core:gem/black_opal": {"in": f"#{NS}:opalised_bones", "biome": i("titans_rest"),
                                  "gem": "exile_tinkers:opal/black_opal", "min_purity": "flawed", "chance": 0.08,
                                  "xp": 65}})

# Reindeer lichen (#3270): pale grey-green carpet-like ground cover (block/reindeer_lichen from designs_rings.py);
# crushes/mills into purple dye (orchil, dyes.json) and feeds grazing livestock year-round as winter fodder.
w(f"assets/{NS}/models/block/reindeer_lichen.json", {
    "parent": "minecraft:block/carpet", "textures": {"wool": f"{NS}:block/reindeer_lichen"}})
w(f"assets/{NS}/blockstates/reindeer_lichen.json", {"variants": {"": {"model": f"{NS}:block/reindeer_lichen"}}})
w(f"assets/{NS}/models/item/reindeer_lichen.json", {"parent": f"{NS}:block/reindeer_lichen"})
w(f"data/{NS}/loot_table/blocks/reindeer_lichen.json", {
    "type": "minecraft:block", "random_sequence": f"{NS}:blocks/reindeer_lichen",
    "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": i("reindeer_lichen")}],
               "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
merge_tag("block", "minecraft:mineable/hoe", [i("reindeer_lichen")])
for food_tag in ("cow_food", "sheep_food", "goat_food", "horse_food", "llama_food"):
    merge_tag("item", f"minecraft:{food_tag}", [i("reindeer_lichen")])
COMPOST = ROOT / "data/neoforge/data_maps/item/compostables.json"
compost = json.loads(COMPOST.read_text()) if COMPOST.exists() else {"replace": False, "values": {}}
compost["values"][i("reindeer_lichen")] = {"chance": 0.5}
w("data/neoforge/data_maps/item/compostables.json", compost)

# Termite Savanna refractory clay (#3274): harvested from cathedral mounds (terracotta/packed mud in Termite Savanna)
# and Wilder Nature termite mounds; fires 2:1 into Tinkers seared bricks in a kiln (no grout) and yields 4 fireclay
# balls per 2 clay.
w(f"assets/{NS}/models/item/termite_clay.json", {
    "_comment": "Stand-in until ChatGPT item draft (#3315).",
    "parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/clay_ball"}})
_NO_SILK = {"condition": "minecraft:inverted", "term": {"condition": "minecraft:match_tool", "predicate": {
    "predicates": {"minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}}
w(f"data/{NS}/loot_table/gameplay/termite_clay_mound.json", {
    "type": "minecraft:block",
    "pools": [{"rolls": 1.0, "bonus_rolls": 0.0,
               "entries": [{"type": "minecraft:item", "name": i("termite_clay"),
                            "functions": [
                                {"function": "minecraft:set_count",
                                 "count": {"type": "minecraft:uniform", "min": 2.0, "max": 4.0}},
                                {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune",
                                 "formula": "minecraft:uniform_bonus_count", "parameters": {"bonusMultiplier": 1}}]}],
               "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
w(f"data/{NS}/loot_table/gameplay/termite_clay_cathedral.json", {
    "type": "minecraft:block",
    "pools": [{"rolls": 1.0, "bonus_rolls": 0.0,
               "entries": [{"type": "minecraft:item", "name": i("termite_clay"),
                            "functions": [{"function": "minecraft:set_count",
                                           "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}]}],
               "conditions": [
                   {"condition": "minecraft:survives_explosion"},
                   {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune",
                    "chances": [0.35, 0.45, 0.6, 0.75]}]}]})
w(f"data/{NS}/loot_modifiers/termite_clay_mound.json", {
    "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "wildernature"}],
    "type": "neoforge:add_table",
    "conditions": [
        {"condition": "neoforge:loot_table_id", "loot_table_id": "wildernature:blocks/termite_mound"},
        _NO_SILK],
    "table": f"{NS}:gameplay/termite_clay_mound"})
w(f"data/{NS}/loot_modifiers/termite_clay_cathedral.json", {
    "type": "neoforge:add_table",
    "conditions": [
        {"condition": "minecraft:any_of", "terms": [
            {"condition": "neoforge:loot_table_id", "loot_table_id": "minecraft:blocks/terracotta"},
            {"condition": "neoforge:loot_table_id", "loot_table_id": "minecraft:blocks/red_terracotta"},
            {"condition": "neoforge:loot_table_id", "loot_table_id": "minecraft:blocks/packed_mud"}]},
        {"condition": "minecraft:location_check", "predicate": {"biomes": i("termite_savanna")}},
        _NO_SILK],
    "table": f"{NS}:gameplay/termite_clay_cathedral"})
w(f"data/{NS}/exile/kiln_firing/termite_clay.json", {
    "_comment": "Termite clay (#3274): fires directly into 2 Tinkers seared bricks per lump in a kiln (no grout).",
    "entries": [{"input": i("termite_clay"), "result": "tconstruct:seared_brick", "count": 2,
                 "ticks": 12000, "energy": 1600}]})
merge_tag("item", "exile_core:pottery/firable", [i("termite_clay")])

# Cork Dehesa cork (#3269): stripped from living exile_core:cork_oak trunks; seals brews at the Alchemy bench
# (exile_core/exile/alchemy_finishes/cork.json) and buoys fishing nets (#exile_core:net_floats) and bobbers.
w(f"assets/{NS}/models/item/cork.json", {
    "_comment": "Stand-in until ChatGPT item draft (#3315).",
    "parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/brick"}})
w(f"data/{NS}/recipe/cork_bobber.json", {
    "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "tide"}],
    "type": "minecraft:crafting_shapeless",
    "category": "misc",
    "ingredients": [{"tag": "exile_core:net_floats"}, {"tag": "c:rods/wooden"}],
    "result": {"id": "tide:brown_bobber", "count": 1}})
merge_tag("item", "exile_core:net_floats", [i("cork")])

# Named sites of the far rings' landforms (#1663): the settler voice's forms are in geography/voices.json.
LANG = {f"block.{NS}.peat": "Peat", f"block.{NS}.gorse": "Gorse",
        f"block.{NS}.reindeer_lichen": "Reindeer Lichen",
        f"block.{NS}.opalised_bone": "Opalised Bone",
        f"item.{NS}.gorse_sprig": "Gorse Sprig", f"item.{NS}.gorse_faggot": "Gorse Faggot",
        f"item.{NS}.pine_resin": "Pine Resin", f"item.{NS}.pitch": "Pitch",
        f"item.{NS}.oak_gall": "Oak Gall", f"item.{NS}.termite_clay": "Termite Clay",
        f"item.{NS}.cork": "Cork",
        f"{NS}.site.tepui": "Tepui", f"{NS}.site.lava_skylight": "Lava skylight",
        f"{NS}.site.titan_bones": "Titan's bones"}
import sys  # noqa: E402
if "--blocks-only" in sys.argv:
    merge_lang(LANG)
    print("wrote ring block resources and features (--blocks-only)")
    sys.exit(0)
w(f"data/{NS}/tags/worldgen/biome/dense_fog.json", {"_comment": (
    "Biomes whose fog closes in (#1713, docs/biomes.md: the Fogwood's fog is its colour and distance, nothing else): "
    "while the camera stands in one, client/sky/DenseFog eases the render fog in to start at a third of the view "
    "distance and be solid by three quarters of it. Client only, no gameplay effect. Generated by tools/gen_ring_biomes.py."), "replace": False, "values": []})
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
