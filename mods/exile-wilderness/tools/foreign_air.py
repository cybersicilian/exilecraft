#!/usr/bin/env python3
"""Air and set pieces for the biomes we don't own: Terralith's, the vanilla overworld biomes Terralith rewrites
(#3403), and Vampirism's vampire forest (the home of cursed grass; touched up 2026-12-17). The full biome audit (docs/biome-audit.md, "Full audit", 2026-12-12) found 86 of Terralith's 95 biomes and 40
of vanilla's 45 with no particles, and Terralith's showpiece landforms (volcanic peaks, caldera, yellowstone, granite
cliffs) with nothing on them. Two tables, kept like atmosphere.py and setpieces.py are for our own biomes:

- AIR: biome id -> its particle (and, for the volcanic ground, land sound). As subtle as atmosphere.py's: most rows
  0.001-0.006. Oceans and rivers keep none unless the air over them would really carry something (snow over the frozen
  water). A biome whose original already has a particle or sound keeps its own: the writer only fills what is missing.
- SETPIECES: biome id -> [(step, placed feature)], built from LandformConfig's shapes as setpieces.py's are, for the
  weakest showpieces. Each piece has an id of its own under exile_wilderness:foreign/ and stands in one biome only, so
  the audit counts it as that biome's own and no biome gains a cycle in the global feature order (#199).

Two routes, because a biome's air can only be set by replacing its whole file, and its features need not be:

    python3 foreign_air.py --features
        Writes the set pieces' configured and placed features and one NeoForge biome modifier
        (neoforge:add_features) each into the mod's resources (data/exile_wilderness/.../foreign/), so they ship with
        exile_wilderness and land at the end of their step in Terralith's own biome, with Terralith's features kept and
        no biome file replaced. Terralith's and Vampirism's are guarded by mod_loaded. Needs nothing but this checkout.

    python3 foreign_air.py --from DIR [--out DATAPACK] [--dry-run]
        Writes the air: for every AIR row whose original is at DIR/data/<ns>/worldgen/biome/<path>.json, a copy of that
        original with only the missing particle/sound keys added to its effects, into
        DATAPACK/data/<ns>/worldgen/biome/<path>.json (default datapacks/exile-world). A data pack's biome file
        replaces the whole biome, so the writer only ever starts from the full original and never writes a partial
        file; a row with no original is reported and skipped. The set pieces are NOT inlined into these files: they
        come from the biome modifiers above, and inlining them as well would place each twice.

Getting the originals (they are not in this repository). Terralith ships its own biomes and rewrites the vanilla
overworld ones (the booted scan reads 35 of minecraft's from the Terralith jar), so unpack the vanilla client jar
first and the Terralith jar over it, keeping only the biome files:

    mkdir -p build/biome-originals && cd build/biome-originals
    unzip -o ~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar 'data/minecraft/worldgen/biome/*'
    unzip -o <pack>/mods/Terralith_1.21.1_v2.6.2_Neoforge.jar 'data/*/worldgen/biome/*'
    cd - && python3 mods/exile-wilderness/tools/foreign_air.py --from build/biome-originals

(The client jar can also be ~/.minecraft/versions/1.21.1/1.21.1.jar; biomegen.JARS lists where it is looked for.)
Vampirism's one biome comes from its own jar, unpacked into a folder of its own (`--from` only writes the rows whose
original it finds, and says "no original" for the rest):

    unzip -o <pack>/mods/Vampirism-1.21-1.10.13.jar 'data/vampirism/worldgen/biome/*' -d build/vampirism-originals
    python3 mods/exile-wilderness/tools/foreign_air.py --from build/vampirism-originals

The overrides are pinned to that Terralith version (and that Vampirism version): when Terralith is updated, unpack it again and rerun, or its new
features will be hidden behind our old copies. Then boot (through the game slot) and check the log for biome codec
errors, and re-score with tools/worldgen/biome_content.
"""
from __future__ import annotations

import argparse
import json
import pathlib
import shutil
import sys

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from atmosphere import dust, plain, sound  # noqa: E402
from biomegen import NS, ROOT, i, w  # noqa: E402
from ringtable import GRANITE_FINDS, LOCAL, TOP, VEGETAL, WATER, flowers, landform, mix, one, placed, span  # noqa: E402

REPO = HERE.parents[2]
OUT = REPO / "datapacks" / "exile-world"
UNDERGROUND = 7
STEPS = ["raw_generation", "lakes", "local_modifications", "underground_structures", "surface_structures",
         "strongholds", "underground_ores", "underground_decoration", "fluid_springs", "vegetal_decoration",
         "top_layer_modification"]
DIR = "foreign"  # our ids for these: exile_wilderness:foreign/<name>

DELTAS = sound("minecraft:ambient.basalt_deltas.loop", "minecraft:ambient.basalt_deltas.additions")
FUMES = sound(None, "minecraft:ambient.basalt_deltas.additions", 0.006)  # the hiss without the deltas' roar
SNOW = lambda p: plain("snowflake", p)  # noqa: E731
ASH = lambda p: plain("white_ash", p)  # noqa: E731
SPORE = lambda p: plain("spore_blossom_air", p)  # noqa: E731
PETALS = lambda p: plain("cherry_leaves", p)  # noqa: E731

T = "terralith:"
M = "minecraft:"
V = "vampirism:"
#: The mod a foreign biome needs, by its namespace: its modifiers load only with that mod (vanilla needs none).
GUARDS = {T: "terralith", V: "vampirism"}

AIR: dict[str, dict] = {
    # ---- Terralith: volcanic and geothermal ground -------------------------------------------------------------
    T + "volcanic_peaks": {**plain("ash", 0.012), **DELTAS},       # ash off the cones; the mountain grumbles
    T + "volcanic_crater": DELTAS,                                 # keeps its own particle; gains the sound
    T + "caldera": {**ASH(0.004), **FUMES},                        # fumarole steam drifting over the old crater
    T + "yellowstone": {**dust(0xF0EEE6, 1.2, 0.004), **FUMES},    # steam off the springs and vents
    T + "ashen_savanna": ASH(0.005),                               # old ash still lifting off the grass
    T + "basalt_cliffs": dust(0x4A4A50, 0.5, 0.002),               # basalt grit
    # ---- Terralith: mountains and cliffs ------------------------------------------------------------------------
    T + "alpine_grove": SNOW(0.003),
    T + "alpine_highlands": SNOW(0.003),
    T + "emerald_peaks": SNOW(0.005),
    T + "frozen_cliffs": SNOW(0.006),
    T + "glacial_chasm": SNOW(0.005),                              # spindrift down into the chasm
    T + "granite_cliffs": dust(0xB07560, 0.5, 0.002),              # pink granite grit off the faces
    T + "highlands": dust(0xE8E0A0, 0.4, 0.001),                   # pollen on the upland wind
    T + "jungle_mountains": SPORE(0.002),
    T + "painted_mountains": dust(0xC88A5A, 0.5, 0.002),           # ochre dust off the bands
    T + "rocky_mountains": SNOW(0.003),
    T + "scarlet_mountains": dust(0xB8322A, 0.5, 0.002),           # red leaf flecks on the wind
    T + "stony_spires": dust(0x9A9A9A, 0.5, 0.0015),               # stone dust
    T + "white_cliffs": ASH(0.002),                                # chalk dust off the faces
    T + "windswept_spires": SNOW(0.004),
    T + "yosemite_cliffs": dust(0xE8E0A0, 0.4, 0.001),             # pollen in the valley light
    T + "yosemite_lowlands": dust(0xE8E0A0, 0.4, 0.0015),
    T + "forested_highlands": dust(0xE6CF5A, 0.4, 0.0015),         # conifer pollen
    T + "temperate_highlands": dust(0xE8E0A0, 0.4, 0.001),
    T + "cloud_forest": dust(0xDDE3E6, 1.2, 0.004),                # cloud drifting through the trees
    T + "haze_mountain": FUMES,                                    # keeps its haze; gains a far hiss
    # ---- Terralith: dry country ---------------------------------------------------------------------------------
    T + "arid_highlands": dust(0xCDB585, 0.5, 0.002),              # dust
    T + "bryce_canyon": dust(0xD07A45, 0.5, 0.002),                # orange grit off the hoodoos
    T + "desert_canyon": dust(0xD8C9A0, 0.5, 0.002),
    T + "desert_oasis": dust(0xE8E0A0, 0.4, 0.0015),               # palm pollen by the water
    T + "desert_spires": dust(0xD8C9A0, 0.6, 0.003),               # sand on the wind
    T + "gravel_desert": dust(0x8C8C88, 0.6, 0.003),               # grey grit blown off the gravel
    T + "lush_desert": dust(0xE8E0A0, 0.4, 0.0015),                # flower pollen in the bloom
    T + "red_oasis": dust(0xC8693C, 0.5, 0.002),
    T + "sandstone_valley": dust(0xD8C9A0, 0.5, 0.002),
    T + "savanna_badlands": dust(0xB0704A, 0.5, 0.002),            # red earth
    T + "savanna_slopes": dust(0xE8E0B8, 0.4, 0.0015),             # dry grass seed
    T + "fractured_savanna": dust(0xE8E0B8, 0.4, 0.0015),
    T + "hot_shrubland": dust(0xD8C9A0, 0.5, 0.0015),
    T + "warped_mesa": plain("warped_spore", 0.004),               # the mesa's own spores
    T + "white_mesa": ASH(0.002),                                  # pale dust
    T + "brushland": dust(0xE8E0B8, 0.4, 0.0015),
    T + "steppe": dust(0xE8E0B8, 0.5, 0.003),                      # dry grass seed on the steppe wind
    T + "shrubland": dust(0xE8E0B8, 0.4, 0.001),
    T + "rocky_shrubland": dust(0x9A9A9A, 0.4, 0.001),
    T + "cold_shrubland": SNOW(0.002),
    # ---- Terralith: flowers, groves, forests --------------------------------------------------------------------
    T + "blooming_plateau": dust(0xF2E6A0, 0.4, 0.002),            # pollen over the flowers
    T + "blooming_valley": dust(0xF2E6A0, 0.4, 0.002),
    T + "lavender_forest": dust(0xA88CD8, 0.4, 0.002),             # lavender pollen
    T + "lavender_valley": dust(0xA88CD8, 0.4, 0.003),
    T + "moonlight_grove": plain("end_rod", 0.0008),               # moonlit motes
    T + "moonlight_valley": plain("end_rod", 0.0008),
    T + "sakura_grove": PETALS(0.004),
    T + "sakura_valley": PETALS(0.004),
    T + "snowy_cherry_grove": PETALS(0.002),
    T + "snowy_maple_forest": dust(0xC8501E, 0.5, 0.002),          # maple leaf flecks
    T + "birch_taiga": dust(0xE6CF5A, 0.4, 0.001),
    T + "siberian_grove": SNOW(0.002),
    T + "siberian_taiga": SNOW(0.002),
    T + "shield": dust(0xE6CF5A, 0.4, 0.001),                      # pine pollen
    T + "shield_clearing": dust(0xE6CF5A, 0.4, 0.0015),
    T + "snowy_shield": SNOW(0.003),
    T + "lush_valley": dust(0xF0E6B0, 0.4, 0.002),                 # motes in the valley light
    T + "valley_clearing": dust(0xF0E6B0, 0.4, 0.0015),
    T + "amethyst_canyon": dust(0xB48CE0, 0.4, 0.0015),            # amethyst glints
    T + "amethyst_rainforest": dust(0xB48CE0, 0.4, 0.0015),
    T + "tropical_jungle": SPORE(0.003),
    T + "rocky_jungle": SPORE(0.002),
    T + "orchid_swamp": SPORE(0.003),
    T + "ice_marsh": SNOW(0.003),
    T + "gravel_beach": dust(0xF4F1E6, 0.5, 0.001),                # salt spray
    # ---- Terralith: the sky islands -----------------------------------------------------------------------------
    T + "alpha_islands": dust(0xFFFFFF, 1.4, 0.002),               # cloud wisps
    T + "alpha_islands_winter": SNOW(0.004),
    T + "skylands_spring": PETALS(0.002),
    T + "skylands_summer": dust(0xFFFFFF, 1.4, 0.002),
    T + "skylands_autumn": dust(0xC8642A, 0.5, 0.002),             # leaf flecks
    T + "skylands_winter": SNOW(0.005),
    T + "snowy_badlands": SNOW(0.002),
    # ---- Terralith: caves -----------------------------------------------------------------------------------------
    T + "cave/andesite_caves": dust(0x8A8A8C, 0.5, 0.002),         # rock dust in the dark
    T + "cave/diorite_caves": dust(0xD8D8D4, 0.5, 0.002),
    T + "cave/granite_caves": dust(0xA8705C, 0.5, 0.002),
    T + "cave/tuff_caves": dust(0x6C6C64, 0.5, 0.002),
    T + "cave/deep_caves": dust(0x3C3C44, 0.6, 0.002),
    T + "cave/fungal_caves": plain("mycelium", 0.006),             # spores off the fungus
    T + "cave/infested_caves": plain("mycelium", 0.003),           # grit stirred by the silverfish
    T + "cave/thermal_caves": {**ASH(0.004), **FUMES},             # steam off the hot rock
    # ---- Vanilla (Terralith's copies) ---------------------------------------------------------------------------
    M + "frozen_peaks": SNOW(0.008),                               # spindrift off the ice
    M + "jagged_peaks": SNOW(0.008),
    M + "snowy_slopes": SNOW(0.005),
    M + "stony_peaks": dust(0x9A9A9A, 0.5, 0.0015),                # stone dust
    M + "grove": SNOW(0.003),
    M + "snowy_plains": SNOW(0.003),
    M + "ice_spikes": SNOW(0.005),
    M + "snowy_taiga": SNOW(0.003),
    M + "frozen_ocean": SNOW(0.002),                               # snow over the floes
    M + "deep_frozen_ocean": SNOW(0.002),
    M + "frozen_river": SNOW(0.002),
    M + "meadow": dust(0xF2E6A0, 0.4, 0.002),                      # meadow pollen
    M + "plains": dust(0xE8E0A0, 0.4, 0.001),
    M + "sunflower_plains": dust(0xF2D23C, 0.4, 0.0015),           # sunflower pollen
    M + "flower_forest": dust(0xF2E6A0, 0.4, 0.002),
    M + "forest": dust(0xE8E0A0, 0.4, 0.001),
    M + "birch_forest": dust(0xE8E0A0, 0.4, 0.001),
    M + "old_growth_birch_forest": dust(0xF0E6B0, 0.4, 0.0015),
    M + "dark_forest": SPORE(0.002),                               # spores under the canopy
    M + "taiga": dust(0xE6CF5A, 0.4, 0.001),                       # pine pollen
    M + "old_growth_pine_taiga": dust(0xE6CF5A, 0.4, 0.002),
    M + "old_growth_spruce_taiga": dust(0xE6CF5A, 0.4, 0.002),
    M + "cherry_grove": PETALS(0.003),
    M + "jungle": SPORE(0.003),
    M + "swamp": SPORE(0.002),
    M + "mushroom_fields": plain("mycelium", 0.008),               # vanilla's own mycelium spores, in the air
    M + "savanna": dust(0xE8E0B8, 0.4, 0.0015),                    # dry grass seed
    M + "savanna_plateau": dust(0xE8E0B8, 0.4, 0.002),
    M + "desert": dust(0xD8C9A0, 0.5, 0.002),                      # sand on the wind
    M + "badlands": dust(0xB0704A, 0.5, 0.002),                    # red earth
    M + "eroded_badlands": dust(0xC8693C, 0.5, 0.003),
    M + "wooded_badlands": dust(0xB0704A, 0.5, 0.0015),
    M + "stony_shore": dust(0xF4F1E6, 0.5, 0.001),                 # salt spray
    M + "dripstone_caves": dust(0xA0826A, 0.5, 0.002),             # dripstone grit
    M + "lush_caves": SPORE(0.004),
    # ---- Vampirism -----------------------------------------------------------------------------------------------
    V + "vampire_forest": plain("crimson_spore", 0.006),           # red motes against the black wood; it keeps its
                                                                   # own crimson-forest sounds and music
}


# ---- Set pieces ---------------------------------------------------------------------------------------------------
def cave(name: str, tries: int, rarity: int, **config) -> str:
    """Flowstone (the one shape built in a cave, not on the surface) on cave floors between y 8 above the bottom and
    y 64, as gen_microbiomes.py places its own."""
    for k in ("radius", "height"):
        config[k] = span(config[k])
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": f"{NS}:landform",
                                                               "config": {"shape": "flowstone", **config}})
    return placed(name, i(name), [
        {"type": "minecraft:rarity_filter", "chance": rarity}, {"type": "minecraft:count", "count": tries},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
                                                      "min_inclusive": {"above_bottom": 8},
                                                      "max_inclusive": {"absolute": 64}}},
        {"type": "minecraft:environment_scan", "direction_of_search": "down", "max_steps": 12,
         "target_condition": {"type": "minecraft:solid"},
         "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}},
        {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": 1}, {"type": "minecraft:biome"}])


def f(name: str) -> str:
    return f"{DIR}/{name}"


FUMAROLE = one(f"{NS}:fumarole")
SCREE = dict(shape="boulders", radius=(1, 2), height=(1, 2), inner=one("cobblestone"), inner_chance=0.05)


def pieces() -> dict[str, list[tuple[int, str]]]:
    """biome -> [(step, placed feature id)]; calling it writes the features' files."""
    return {
        # Vents through a tuff crust, small cinder cones, and lava bombs of blackstone with magma at the heart.
        T + "volcanic_peaks": [
            (LOCAL, landform(f("peaks_fumaroles"), 5, shape="vents", radius=(5, 9), height=1,
                             body=mix(tuff=3, smooth_basalt=2, basalt=1), inner=FUMAROLE, inner_chance=0.08)),
            (LOCAL, landform(f("peaks_cinder_cone"), 14, shape="cone", radius=(5, 8), height=(6, 11),
                             body=mix(basalt=3, blackstone=2, tuff=2), inner=one("magma_block"))),
            (VEGETAL, landform(f("peaks_lava_bombs"), 4, shape="boulders", radius=(1, 2), height=1,
                               body=mix(blackstone=2, basalt=2, smooth_basalt=1), inner=one("magma_block"),
                               inner_chance=0.12))],
        # Fumaroles on the crater floor and hot pools in pale rims.
        T + "caldera": [
            (LOCAL, landform(f("caldera_fumaroles"), 6, shape="vents", radius=(5, 8), height=1,
                             body=mix(tuff=3, calcite=1, smooth_basalt=1), inner=FUMAROLE, inner_chance=0.07)),
            (TOP, landform(f("caldera_hot_pool"), 7, shape="bowl", radius=(3, 5), height=(2, 3), rim=1,
                           body=mix(calcite=2, tuff=1), inner=one("calcite"), fluid=WATER, thaw=True))],
        # Scoria blocks thrown out of the crater, cooled black round a magma heart.
        T + "volcanic_crater": [
            (VEGETAL, landform(f("crater_scoria"), 4, shape="boulders", radius=(1, 3), height=(1, 2),
                               body=mix(blackstone=3, basalt=1), inner=one("magma_block"), inner_chance=0.1))],
        # Geyser cones that spill, and sinter terraces stained yellow and orange.
        T + "yellowstone": [
            (TOP, landform(f("yellowstone_geyser"), 9, shape="cone", radius=(3, 5), height=(3, 6),
                           body=mix(calcite=5, dripstone_block=1), inner=one("calcite"), fluid=WATER)),
            (TOP, landform(f("yellowstone_sinter"), 12, shape="terraces", radius=(7, 11), height=(3, 5),
                           body=mix(calcite=5, yellow_terracotta=1, orange_terracotta=1), inner=one("calcite"),
                           fluid=WATER))],
        # Boulders fallen from the faces (with granite specimens), a stand of jointed columns, an arch.
        T + "granite_cliffs": [
            (VEGETAL, landform(f("cliffs_boulders"), 4, shape="boulders", radius=(2, 4), height=(1, 3),
                               body=mix(granite=3, diorite=1), inner=one("mossy_cobblestone"), inner_chance=0.06,
                               dressing=mix(short_grass=3, fern=1), dressing_chance=0.3, **GRANITE_FINDS)),
            (LOCAL, landform(f("cliffs_columns"), 10, shape="column", radius=(3, 5), height=(5, 10),
                             body=one("granite"), inner=one("grass_block"), inner_chance=0.3)),
            (LOCAL, landform(f("cliffs_arch"), 30, shape="arch", radius=(5, 8), height=(6, 10),
                             body=mix(granite=4, andesite=1), inner=one("mossy_cobblestone"), inner_chance=0.06))],
        # Red granite tors among the maples, and the maples' own fallen trunks.
        T + "scarlet_mountains": [
            (VEGETAL, landform(f("scarlet_tors"), 6, shape="boulders", radius=(2, 4), height=(2, 3),
                               body=mix(granite=3, andesite=1), inner=one("mossy_cobblestone"), inner_chance=0.06,
                               **GRANITE_FINDS)),
            (VEGETAL, landform(f("scarlet_deadfall"), 8, shape="log", radius=(3, 5), height=1,
                               body=mix(spruce_log=2, oak_log=1), inner=one("moss_block"), inner_chance=0.15,
                               dressing=mix(moss_carpet=3, red_mushroom=1), dressing_chance=0.4))],
        # Wind-cut stones, a dry clay pan, and boulders lagged on the gravel.
        T + "gravel_desert": [
            (LOCAL, landform(f("gravel_ventifacts"), 6, shape="column", radius=(2, 4), height=(2, 5),
                             body=mix(andesite=2, stone=1, tuff=1), inner=one("cobblestone"), inner_chance=0.2)),
            (LOCAL, landform(f("gravel_pan"), 9, shape="bowl", radius=(6, 10), height=1,
                             body=mix(gravel=2, coarse_dirt=1), inner=mix(packed_mud=2, clay=1),
                             dressing=one("dead_bush"), dressing_chance=0.1)),
            (VEGETAL, landform(f("gravel_lag_boulders"), 5, body=mix(andesite=2, granite=1, diorite=1), **SCREE))],
        # A reedy pond, a mossy birch deadfall and a fairy ring in the valley grass.
        T + "lush_valley": [
            (LOCAL, landform(f("valley_pond"), 8, shape="bowl", radius=(3, 6), height=(2, 3),
                             body=mix(clay=1, mud=1), inner=mix(clay=2, mud=1), fluid=WATER,
                             dressing=one(f"{NS}:rush"), dressing_chance=0.5)),
            (VEGETAL, landform(f("valley_deadfall"), 7, shape="log", radius=(3, 6), height=1,
                               body=mix(birch_log=2, spruce_log=1), inner=one("moss_block"), inner_chance=0.15,
                               dressing=mix(moss_carpet=4, brown_mushroom=1), dressing_chance=0.45)),
            (VEGETAL, landform(f("valley_fairy_ring"), 14, shape="ring", radius=(3, 5), height=1,
                               body=one("grass_block"), inner=one("podzol"), inner_chance=0.3,
                               dressing=mix(brown_mushroom=3, red_mushroom=1), dressing_chance=0.7))],
        # Each stone cave hung with its own speleothems: calcite curtains streaked with the cave's rock.
        T + "cave/andesite_caves": [(UNDERGROUND, cave(f("andesite_flowstone"), 20, 5, radius=(4, 6), height=(6, 9),
                                                       body=mix(calcite=3, dripstone_block=2, andesite=1),
                                                       inner=one("dripstone_block"), inner_chance=0.06))],
        T + "cave/diorite_caves": [(UNDERGROUND, cave(f("diorite_flowstone"), 20, 5, radius=(4, 6), height=(6, 9),
                                                      body=mix(calcite=4, diorite=1), inner=one("calcite"),
                                                      inner_chance=0.06))],
        T + "cave/granite_caves": [(UNDERGROUND, cave(f("granite_flowstone"), 20, 5, radius=(4, 6), height=(6, 9),
                                                      body=mix(calcite=3, dripstone_block=1, granite=1),
                                                      inner=one("dripstone_block"), inner_chance=0.06))],
        T + "cave/tuff_caves": [(UNDERGROUND, cave(f("tuff_flowstone"), 20, 5, radius=(4, 6), height=(6, 9),
                                                   body=mix(dripstone_block=3, tuff=1, calcite=1),
                                                   inner=one("dripstone_block"), inner_chance=0.06))],
        # Frost-split needles, ice seracs and scree on the frozen peaks.
        M + "frozen_peaks": [
            (LOCAL, landform(f("frozen_needles"), 6, shape="column", radius=(2, 3), height=(6, 13),
                             body=mix(stone=3, packed_ice=1), inner=one("snow_block"), inner_chance=0.5)),
            (LOCAL, landform(f("frozen_seracs"), 9, shape="cone", radius=(3, 5), height=(5, 9),
                             body=mix(packed_ice=3, snow_block=1), inner=one("packed_ice"))),
            (VEGETAL, landform(f("frozen_scree"), 5, body=mix(stone=2, andesite=1, packed_ice=1), **SCREE))],
        # Rock needles, scree, a window arch through a rib, and a moulin dropping into the ice.
        M + "jagged_peaks": [
            (LOCAL, landform(f("jagged_needles"), 5, shape="column", radius=(2, 3), height=(7, 15),
                             body=mix(stone=3, andesite=1, tuff=1), inner=one("snow_block"), inner_chance=0.5)),
            (VEGETAL, landform(f("jagged_scree"), 4, body=mix(stone=3, andesite=1), **SCREE)),
            (LOCAL, landform(f("jagged_window"), 28, shape="arch", radius=(4, 7), height=(5, 9),
                             body=mix(stone=3, andesite=1), inner=one("snow_block"), inner_chance=0.1)),
            (LOCAL, landform(f("jagged_moulin"), 40, shape="shaft", radius=(2, 3), height=(8, 14),
                             body=mix(packed_ice=3, snow_block=1), inner=one("packed_ice")))],
        # Erratics on the slope, a half-buried spruce deadfall, and short snow-capped tors.
        M + "snowy_slopes": [
            (VEGETAL, landform(f("slopes_erratic"), 6, shape="boulders", radius=(2, 3), height=(1, 2),
                               body=mix(granite=2, diorite=1, andesite=1), inner=one("cobblestone"),
                               inner_chance=0.05, **GRANITE_FINDS)),
            (VEGETAL, landform(f("slopes_deadfall"), 9, shape="log", radius=(3, 5), height=1, body=one("spruce_log"),
                               inner=one("stripped_spruce_log"), inner_chance=0.2, dressing=one("snow"),
                               dressing_chance=0.6)),
            (LOCAL, landform(f("slopes_tors"), 10, shape="column", radius=(2, 3), height=(3, 6),
                             body=mix(stone=2, andesite=1), inner=one("snow_block"), inner_chance=0.6))],
        # The vampire forest's floor was one flat black: cursed grass under two spruces of one shape. Needle litter in
        # patches, fallen dark spruce, outcrops of its own dark stone, and dead brush and mushrooms under the canopy.
        # The cursed spruce's log is left out (it is the live, bark-spreading one); nothing here is cursed earth, so
        # the grass does not creep back over the litter.
        V + "vampire_forest": [
            (LOCAL, landform(f("vampire_litter"), 3, shape="vents", radius=(3, 6), height=1, body=one("podzol"),
                             inner=one("podzol"), inner_chance=0.0)),
            (VEGETAL, landform(f("vampire_deadfall"), 4, shape="log", radius=(3, 6), height=1,
                               body=one(V + "dark_spruce_log"), inner=one(V + "stripped_dark_spruce_log"),
                               inner_chance=0.2, dressing=mix(brown_mushroom=3, red_mushroom=1),
                               dressing_chance=0.3)),
            (VEGETAL, landform(f("vampire_tors"), 7, shape="boulders", radius=(2, 3), height=(1, 2),
                               body=mix(vampirism__dark_stone=3, vampirism__cobbled_dark_stone=1),
                               inner=one(V + "cobbled_dark_stone"), inner_chance=0.08)),
            (VEGETAL, flowers(f("vampire_brush"), mix(dead_bush=4, brown_mushroom=2, red_mushroom=1), 10, 1,
                              heightmap="WORLD_SURFACE_WG"))],
    }


#: Mods whose set pieces are built of the mod's own blocks, and whose biome file names its own features and creatures:
#: their features and their biome override carry the mod_loaded guard as well as the modifier. Terralith adds no
#: blocks, so its pieces are vanilla and ours and load anywhere.
OWN_BLOCKS = {V}


def write_features() -> None:
    """The set pieces' configured and placed features, and a biome modifier adding each to its biome."""
    for kind in ("worldgen/configured_feature", "worldgen/placed_feature", "neoforge/biome_modifier"):
        shutil.rmtree(ROOT / f"data/{NS}/{kind}/{DIR}", ignore_errors=True)
    table = pieces()
    for biome, rows in table.items():
        for step, fid in rows:
            mod = GUARDS.get(biome.split(":", 1)[0] + ":")
            cond = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": mod}]} if mod else {}
            w(f"data/{NS}/neoforge/biome_modifier/{fid.split(':', 1)[1]}.json",
              {**cond, "type": "neoforge:add_features", "biomes": biome, "features": fid, "step": STEPS[step]})
            if biome.split(":", 1)[0] + ":" in OWN_BLOCKS:
                # The features too: a state provider naming a block of a mod that is absent stops the registries
                # loading (the GameTest server, 2026-12-17), whatever guards the modifier. Both files or neither, as
                # a placed feature cannot load without its configured one.
                for kind in ("configured_feature", "placed_feature"):
                    at = ROOT / f"data/{NS}/worldgen/{kind}/{fid.split(':', 1)[1]}.json"
                    at.write_text(json.dumps({**cond, **json.loads(at.read_text())}, indent=2) + "\n")
    print(sum(len(v) for v in table.values()), "set pieces in", len(table), "biomes")


# ---- The air writer ----------------------------------------------------------------------------------------------
def apply(effects: dict, air: dict) -> tuple[dict, list[str]]:
    """The biome's effects with the air's keys it lacks added, in vanilla's key order (mood last); what was added."""
    added = [k for k in air if k not in effects]
    if not added:
        return effects, []
    mood = effects.pop("mood_sound", None)
    for k in added:
        effects[k] = json.loads(json.dumps(air[k]))
    if mood is not None:
        effects["mood_sound"] = mood
    return effects, added


def write_air(src: pathlib.Path, out: pathlib.Path, dry: bool) -> None:
    done = missing = kept = 0
    for biome, air in AIR.items():
        ns, path = biome.split(":", 1)
        original = src / f"data/{ns}/worldgen/biome/{path}.json"
        if not original.exists():
            print("no original", biome)
            missing += 1
            continue
        data = json.loads(original.read_text())
        if "effects" not in data or "features" not in data:
            sys.exit(f"{original} is not a whole biome file; refusing to write a partial override")
        data["effects"], added = apply(data["effects"], air)
        if not added:
            print("has its own air", biome)
            kept += 1
            continue
        if ns + ":" in OWN_BLOCKS:
            data = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": GUARDS[ns + ":"]}], **data}
        target = out / f"data/{ns}/worldgen/biome/{path}.json"
        if not dry:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(json.dumps(data, indent=2) + "\n")
        done += 1
    print(f"{done} biomes given air{' (dry run)' if dry else ''}, {kept} kept their own, {missing} without an original")


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--features", action="store_true", help="write the set pieces' features and biome modifiers")
    ap.add_argument("--from", dest="src", type=pathlib.Path, help="folder of extracted original biome files")
    ap.add_argument("--out", type=pathlib.Path, default=OUT, help="the data pack to write overrides into")
    ap.add_argument("--dry-run", action="store_true")
    a = ap.parse_args()
    if not a.features and not a.src:
        ap.print_help()
        return
    if a.features:
        write_features()
    if a.src:
        write_air(a.src, a.out, a.dry_run)


if __name__ == "__main__":
    main()
