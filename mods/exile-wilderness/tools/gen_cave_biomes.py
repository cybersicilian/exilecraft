"""Writes the cave biomes by depth (#1669, docs/biome-expansion.md 3e): Rime Caves, Selenite Caves, Guano Caves,
Brine Caves, Larvikite Caverns and Marble Galleries.

    python3 mods/exile-wilderness/tools/gen_cave_biomes.py

Like the Foxfire Hollows, each takes vanilla climate points underground through TerraBlenderCompat's overlay, under the
surface climate that suits it (cold ground for the rime, hot dry ground for selenite, hot wet ground for guano, the
coast for brine, cool mountain plutons for larvikite, warm dry hills for marble), so caves still pass the rings and
depth is their gate. Feature lists start from dripstone caves' without the dripstone (biomegen.derive_steps), so the
global feature order stays acyclic (#199); each cave's own floors, ceilings and built chambers are appended to the
vegetal step. Blocks from another mod (Alex's Caves' guano, Meadow's salt) join by a biome modifier guarded by
mod_loaded.

What each gives: guano leaches to saltpetre in the Chemist's tub and feeds soil (#3384, Exile Core's hand_chemistry
and soil data); the brine pools count as seawater for Exile Core's salt pan (#3385). The Selenite Caves grow
Exile Wilderness's selenite crystal, mined for gypsum that burns to plaster in the pit kiln (#3383). Terralith's eleven cave biomes are placed beside these (#3386, TerraBlenderCompat).

Check an export with tools/worldgen/cave_volume.py.
"""
import json
import pathlib

from biomegen import MONSTERS, NS, derive_steps, i, merge_lang, merge_tag, mob, w, write_biome
from ringtable import mc, mix, one, span

VEGETAL, UNDERGROUND = 9, 7
DRIP = ["large_dripstone", "dripstone_cluster", "pointed_dripstone"]
TOUR = pathlib.Path(__file__).resolve().parents[2] / "exile-lens/tours/cave-biomes.json"

# Fallback for headless VMs without a local 1.21.1 client jar: vanilla dripstone_caves' steps minus ores and dripstone.
DRIPSTONE_BASE_NO_DRIP = [
    [],
    ["minecraft:lake_lava_underground", "minecraft:lake_lava_surface"],
    ["minecraft:amethyst_geode"],
    ["minecraft:monster_room", "minecraft:monster_room_deep"],
    [],
    [],
    [
        "minecraft:ore_dirt", "minecraft:ore_gravel",
        "minecraft:ore_granite_upper", "minecraft:ore_granite_lower",
        "minecraft:ore_diorite_upper", "minecraft:ore_diorite_lower",
        "minecraft:ore_andesite_upper", "minecraft:ore_andesite_lower",
        "minecraft:ore_tuff", "minecraft:underwater_magma",
        "minecraft:disk_sand", "minecraft:disk_clay", "minecraft:disk_gravel",
    ],
    [],
    ["minecraft:spring_water", "minecraft:spring_lava"],
    [
        "minecraft:glow_lichen", "minecraft:patch_tall_grass_2", "minecraft:trees_plains",
        "minecraft:flower_plains", "minecraft:patch_grass_plain",
        "minecraft:brown_mushroom_normal", "minecraft:red_mushroom_normal",
        "minecraft:patch_sugar_cane", "minecraft:patch_pumpkin",
    ],
    ["minecraft:freeze_top_layer"],
]


def steps_from_dripstone(add):
    try:
        return derive_steps("dripstone_caves", DRIP, add)
    except FileNotFoundError:
        out = [list(s) for s in DRIPSTONE_BASE_NO_DRIP]
        for k, extra in (add or {}).items():
            out[k] += [f for f in extra if f not in out[k]]
        return out


def inline(config_type, config):
    return {"feature": {"type": config_type, "config": config}, "placement": []}


NOTHING = inline("minecraft:no_op", {})


def column(block, height, direction):
    """A short column of `block` up from a floor or down from a ceiling: icicles, crystals, stone ledges."""
    return inline("minecraft:block_column", {
        "direction": direction, "prioritize_tip": False,
        "allowed_placement": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
        "layers": [{"height": span(height), "provider": one(block)}]})


def patch(name, ground, vegetation, chance, surface="floor", count=60, radius=(4, 7), depth=1, wet=False, cond=None):
    """A cave floor or ceiling turned to `ground` with `vegetation` on it (vanilla vegetation_patch, as lush caves'
    moss); `wet` floods its hollows (waterlogged_vegetation_patch, as lush caves' clay pools)."""
    config = {"replaceable": "#minecraft:moss_replaceable", "ground_state": ground, "vegetation_feature": vegetation,
              "surface": surface, "depth": depth, "vertical_range": 5, "extra_bottom_block_chance": 0.0,
              "extra_edge_column_chance": 0.3, "vegetation_chance": chance, "xz_radius": span(radius)}
    kind = "minecraft:waterlogged_vegetation_patch" if wet else "minecraft:vegetation_patch"
    c = cond or {}
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {**c, "type": kind, "config": config})
    scan = "down" if surface == "floor" else "up"
    w(f"data/{NS}/worldgen/placed_feature/{name}.json", {**c, "feature": i(name), "placement": [
        {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"above_bottom": 0},
                                                       "max_inclusive": {"absolute": 80}}},
        {"type": "minecraft:environment_scan", "direction_of_search": scan, "max_steps": 12,
         "target_condition": {"type": "minecraft:solid"},
         "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}},
        {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": 1 if surface == "floor" else -1},
        {"type": "minecraft:biome"}]})
    return i(name)


def ore(name, block, size, count, cond=None):
    """Blobs of `block` in the cave's stone and deepslate."""
    c = cond or {}
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {**c, "type": "minecraft:ore", "config": {
        "size": size, "discard_chance_on_air_exposure": 0.0, "targets": [
            {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"}, "state": {"Name": mc(block)}},
            {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"}, "state": {"Name": mc(block)}}]}})
    w(f"data/{NS}/worldgen/placed_feature/{name}.json", {**c, "feature": i(name), "placement": [
        {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"above_bottom": 0},
                                                       "max_inclusive": {"absolute": 80}}},
        {"type": "minecraft:biome"}]})
    return i(name)


def chamber(name, feature_type, rarity_chunks=3, max_y=36):
    """A signature built chamber (stepped larvikite shrine or ruined classical marble gallery) on a deep cave floor."""
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": feature_type, "config": {}})
    w(f"data/{NS}/worldgen/placed_feature/{name}.json", {"feature": i(name), "placement": [
        {"type": "minecraft:rarity_filter", "chance": rarity_chunks},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
                                                       "min_inclusive": {"above_bottom": 8},
                                                       "max_inclusive": {"absolute": max_y}}},
        {"type": "minecraft:environment_scan", "direction_of_search": "down", "max_steps": 16,
         "target_condition": {"type": "minecraft:solid"},
         "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}},
        {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": 1},
        {"type": "minecraft:biome"}]})
    return i(name)


C = {}


def cave(name, title, temperature, downfall, add, ambient=None, monsters=None, extra=None, effects=None):
    C[name] = dict(title=title, temperature=temperature, downfall=downfall, add=add, ambient=ambient,
                   monsters=monsters, extra=extra or [], effects=effects or {})


def guarded(modid):
    return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": modid}]}


# ---- The cave biomes --------------------------------------------------------------------------------------------
cave("rime_caves", "Rime Caves", 0.0, 0.5,
     # Frozen floors of packed ice and snow, icicles of ice hanging in frozen falls.
     {VEGETAL: [patch("rime_floor", mix(packed_ice=3, snow_block=2), NOTHING, 0.0),
                patch("rime_ceiling", one("minecraft:packed_ice"), column("minecraft:ice", (1, 4), "down"), 0.35,
                      surface="ceiling", count=40)]},
     effects={"fog": 0xC8D8E8})

cave("selenite_caves", "Selenite Caves", 1.2, 0.0,
     # Pale gypsum ground with standing selenite crystals, mined for gypsum that burns to plaster (#3383).
     {VEGETAL: [patch("selenite_floor", mix(calcite=4, smooth_sandstone=1),
                      column("exile_wilderness:selenite_crystal", (2, 6), "up"), 0.15),
                patch("selenite_ceiling", one("minecraft:calcite"),
                      column("exile_wilderness:selenite_crystal", (1, 3), "down"), 0.15,
                      surface="ceiling", count=30)],
      UNDERGROUND: [ore("selenite_gypsum", "calcite", 33, 6)]})

cave("guano_caves", "Guano Caves", 1.0, 0.9,
     # Bat roosts: many bats, and the floors deep in their guano (Alex's Caves' guano block and layer; guano leaches
     # to saltpetre, #3384).
     {VEGETAL: [patch("guano_damp", mix(coarse_dirt=2, mud=1), NOTHING, 0.0, count=30)]},
     ambient=[mob("minecraft:bat", 60, 8, 12)],
     extra=[("guano_caves_alexscaves", "alexscaves", "vegetal_decoration",
             [patch("guano_floor", one("alexscaves:guano_block"), inline("minecraft:simple_block", {
                 "to_place": one("alexscaves:guano_layer")}), 0.6, count=70, cond=guarded("alexscaves"))])])

cave("brine_caves", "Brine Caves", 0.8, 0.8,
     # Pools of brine in calcite basins (waterlogged patches, as lush caves' clay pools); halite in the walls where
     # Meadow's alpine salt ore is; a salt pan by a pool leaves salt (#3385).
     {VEGETAL: [patch("brine_pools", mix(calcite=3, diorite=1), NOTHING, 0.0, count=50, wet=True)]},
     extra=[("brine_caves_meadow", "meadow", "underground_ores",
             [ore("brine_halite", "meadow:alpine_salt_ore", 17, 10, cond=guarded("meadow"))])])

cave("larvikite_caves", "Larvikite Caverns", 0.35, 0.3,
     # Terraria-inspired Blue Pearl granite sub-biome: midnight-blue larvikite walls, glowing schiller feldspar veins,
     # stepped monolith ledges, and built larvikite shrines guarded by Larvikite Elementals and Larvikite Golems.
     {UNDERGROUND: [ore("larvikite_body", f"{NS}:larvikite", 48, 18),
                    ore("larvikite_schiller_vein", f"{NS}:schiller_larvikite", 9, 10)],
      VEGETAL: [patch("larvikite_floor", mix(**{f"{NS}:larvikite": 5, f"{NS}:polished_larvikite": 1}),
                      column(f"{NS}:larvikite", (1, 3), "up"), 0.06, count=85, radius=(5, 8), depth=2),
                patch("larvikite_ceiling", mix(**{f"{NS}:larvikite": 6, f"{NS}:schiller_larvikite": 1}),
                      column(f"{NS}:larvikite", (1, 2), "down"), 0.08, surface="ceiling", count=65, radius=(5, 8),
                      depth=2),
                chamber("larvikite_shrine", f"{NS}:larvikite_shrine", rarity_chunks=3, max_y=28)]},
     monsters=[
         mob(f"{NS}:larvikite_elemental", 90, 1, 3),
         mob(f"{NS}:larvikite_golem", 55, 1, 2),
         mob("minecraft:spider", 45, 2, 3),
         mob("minecraft:skeleton", 45, 2, 3),
         mob("minecraft:enderman", 10, 1, 2),
     ],
     effects={"fog": 0x0E1628, "water": 0x1F3B63, "water_fog": 0x0A1526})

cave("marble_caves", "Marble Galleries", 0.9, 0.35,
     # Terraria-inspired classical marble sub-biome: veined white-and-gold marble galleries, ruined fluted colonnades
     # and symposium furnishings, guarded by javelin-hurling Hoplites and petrifying Gorgons.
     {UNDERGROUND: [ore("marble_body", f"{NS}:marble", 48, 18)],
      VEGETAL: [patch("marble_floor", mix(**{f"{NS}:marble": 5, f"{NS}:polished_marble": 1}),
                      NOTHING, 0.0, count=85, radius=(5, 8), depth=2),
                patch("marble_ceiling", one(f"{NS}:marble"),
                      column(f"{NS}:marble", (1, 2), "down"), 0.05, surface="ceiling", count=65, radius=(5, 8),
                      depth=2),
                chamber("marble_gallery", f"{NS}:marble_gallery", rarity_chunks=3, max_y=36)]},
     monsters=[
         mob(f"{NS}:hoplite", 95, 2, 4),
         mob(f"{NS}:gorgon", 40, 1, 1),
         mob("minecraft:skeleton", 50, 2, 3),
         mob("minecraft:spider", 40, 2, 3),
     ],
     effects={"fog": 0x2A2622, "water": 0x3B8E9C, "water_fog": 0x12323A})

# Loot tables for the shrines' iron-bound coffers and the galleries' sealed urns (#3322: finds, no vanilla gear).
# Optional caving rewards: cavern modifier reagents, ready-to-place Act 2 room furniture (Home Score XP multiplier),
# mineral specimens, bronze/gold salvage, and caving sustain.
w(f"data/{NS}/loot_table/chests/larvikite_shrine.json", {
    "type": "minecraft:chest",
    "random_sequence": f"{NS}:chests/larvikite_shrine",
    "pools": [
        {"rolls": {"type": "minecraft:uniform", "min": 2.0, "max": 3.0}, "entries": [
            {"type": "minecraft:item", "name": f"{NS}:larvikite_core", "weight": 4,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 3.0}}]},
            {"type": "minecraft:item", "name": f"{NS}:polished_larvikite", "weight": 5,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 6.0, "max": 12.0}}]},
            {"type": "minecraft:item", "name": f"{NS}:larvikite_couch", "weight": 3,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}]},
            {"type": "minecraft:item", "name": f"{NS}:larvikite_chandelier", "weight": 2},
            {"type": "minecraft:item", "name": f"{NS}:larvikite_vase", "weight": 3,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}]},
        ]},
        {"rolls": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}, "entries": [
            {"type": "minecraft:item", "name": "exile_core:geode_nodule", "weight": 4,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}]},
            {"type": "minecraft:item", "name": "minecraft:amethyst_shard", "weight": 4,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2.0, "max": 5.0}}]},
            {"type": "minecraft:item", "name": "minecraft:lantern", "weight": 3,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}]},
            {"type": "minecraft:item", "name": "minecraft:golden_apple", "weight": 1},
        ]},
    ],
})

w(f"data/{NS}/loot_table/chests/marble_gallery.json", {
    "type": "minecraft:chest",
    "random_sequence": f"{NS}:chests/marble_gallery",
    "pools": [
        {"rolls": {"type": "minecraft:uniform", "min": 2.0, "max": 3.0}, "entries": [
            {"type": "minecraft:item", "name": f"{NS}:polished_marble", "weight": 5,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 6.0, "max": 14.0}}]},
            {"type": "minecraft:item", "name": f"{NS}:hoplite_spearhead", "weight": 4,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 3.0}}]},
            {"type": "minecraft:item", "name": f"{NS}:gorgon_eye", "weight": 2},
            {"type": "minecraft:item", "name": f"{NS}:marble_kline", "weight": 3,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}]},
            {"type": "minecraft:item", "name": f"{NS}:marble_amphora", "weight": 3,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}]},
        ]},
        {"rolls": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}, "entries": [
            {"type": "minecraft:item", "name": "exile_core:quartz_point", "weight": 4,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 3.0}}]},
            {"type": "minecraft:item", "name": "exile_core:pyrite_cube", "weight": 3,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}]},
            {"type": "minecraft:item", "name": "minecraft:gold_ingot", "weight": 3,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 3.0}}]},
            {"type": "minecraft:item", "name": "minecraft:honey_bottle", "weight": 3,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}]},
            {"type": "minecraft:item", "name": "minecraft:golden_apple", "weight": 1},
        ]},
    ],
})

lang = {}
for name, c in C.items():
    steps = steps_from_dripstone(c["add"])
    write_biome(name, c["temperature"], c["downfall"], dict(c["effects"]), steps, [],
                monsters=c["monsters"] if c["monsters"] is not None else MONSTERS)
    if c["ambient"]:
        p = pathlib.Path(__file__).resolve().parent.parent / f"src/main/resources/data/{NS}/worldgen/biome/{name}.json"
        data = json.loads(p.read_text())
        data["spawners"]["ambient"] = c["ambient"]
        p.write_text(json.dumps(data, indent=2) + "\n")
    for modifier, modid, step, feats in c["extra"]:
        w(f"data/{NS}/neoforge/biome_modifier/{modifier}.json", {
            "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": modid}],
            "type": "neoforge:add_features", "biomes": i(name), "features": feats, "step": step})
    for tag in ["minecraft:is_overworld", "c:is_cave", "c:is_underground"]:
        merge_tag("worldgen/biome", tag, [i(name)])
    lang[f"biome.{NS}.{name}"] = c["title"]
# The Brine Caves' pools are brine: Exile Core's salt pan leaves salt from them as from seawater (#3385).
merge_tag("worldgen/biome", "exile_core:salt_water", [i("brine_caves")])
merge_lang(lang)

# The Lens can't fly to a cave biome by @biome from the air reliably, so the tour locates each and looks from inside.
stops = [{"name": name.replace("_", "-"), "phases": [
    {"commands": [f"@biome {i(name)}"], "wait_ticks": 240}, {"commands": ["@ground 2 90 0"]}]} for name in C]
TOUR.write_text(json.dumps({
    "_comment": "The cave biomes by depth (#1669): fly to the nearest of each. Generated by "
                "mods/exile-wilderness/tools/gen_cave_biomes.py.",
    "render_distance": 12, "wait_ticks": 240,
    "setup": ["gamemode spectator", "gamerule doDaylightCycle false", "gamerule doMobSpawning false",
              "time set 6000", "weather clear"],
    "stops": stops}, indent=2) + "\n")
print(f"wrote {len(C)} cave biomes")
