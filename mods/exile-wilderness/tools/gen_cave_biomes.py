"""Writes the cave biomes by depth (#1669, docs/biome-expansion.md 3e): Rime Caves, Selenite Caves, Guano Caves and
Brine Caves.

    python3 mods/exile-wilderness/tools/gen_cave_biomes.py

Like the Foxfire Hollows, each takes vanilla climate points underground through TerraBlenderCompat's overlay, under the
surface climate that suits it (cold ground for the rime, hot dry ground for selenite, hot wet ground for guano, the
coast for brine), so caves still pass the rings and depth is their gate. Feature lists start from dripstone caves'
without the dripstone (biomegen.derive_steps), so the global feature order stays acyclic (#199); each cave's own
floors and ceilings are vegetation patches appended to the vegetal step, as lush caves' moss is. Blocks from another
mod (Alex's Caves' guano, Meadow's salt) join by a biome modifier guarded by mod_loaded.

What each gives: guano leaches to saltpetre in the Chemist's tub and feeds soil (#3384, Exile Core's hand_chemistry
and soil data); the brine pools count as seawater for Exile Core's salt pan (#3385). Calcite stands in for the selenite
crystal until it is drawn (#3383). Terralith's eleven cave biomes are placed beside these (#3386, TerraBlenderCompat).

Check an export with tools/worldgen/cave_volume.py.
"""
import json
import pathlib

from biomegen import NS, derive_steps, i, merge_lang, merge_tag, mob, w, write_biome
from ringtable import mc, mix, one, placed, span

VEGETAL, UNDERGROUND = 9, 7
DRIP = ["large_dripstone", "dripstone_cluster", "pointed_dripstone"]
TOUR = pathlib.Path(__file__).resolve().parents[2] / "exile-lens/tours/cave-biomes.json"


def inline(config_type, config):
    return {"feature": {"type": config_type, "config": config}, "placement": []}


NOTHING = inline("minecraft:no_op", {})


def column(block, height, direction):
    """A short column of `block` up from a floor or down from a ceiling: icicles, crystals."""
    return inline("minecraft:block_column", {
        "direction": direction, "prioritize_tip": False,
        "allowed_placement": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
        "layers": [{"height": span(height), "provider": one(block)}]})


def patch(name, ground, vegetation, chance, surface="floor", count=60, radius=(4, 7), wet=False, cond=None):
    """A cave floor or ceiling turned to `ground` with `vegetation` on it (vanilla vegetation_patch, as lush caves'
    moss); `wet` floods its hollows (waterlogged_vegetation_patch, as lush caves' clay pools)."""
    config = {"replaceable": "#minecraft:moss_replaceable", "ground_state": ground, "vegetation_feature": vegetation,
              "surface": surface, "depth": 1, "vertical_range": 5, "extra_bottom_block_chance": 0.0,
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


C = {}


def cave(name, title, temperature, downfall, add, ambient=None, extra=None, effects=None):
    C[name] = dict(title=title, temperature=temperature, downfall=downfall, add=add, ambient=ambient,
                   extra=extra or [], effects=effects or {})


def guarded(modid):
    return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": modid}]}


# ---- The four --------------------------------------------------------------------------------------------------
cave("rime_caves", "Rime Caves", 0.0, 0.5,
     # Frozen floors of packed ice and snow, icicles of ice hanging in frozen falls.
     {VEGETAL: [patch("rime_floor", mix(packed_ice=3, snow_block=2), NOTHING, 0.0),
                patch("rime_ceiling", one("minecraft:packed_ice"), column("minecraft:ice", (1, 4), "down"), 0.35,
                      surface="ceiling", count=40)]},
     effects={"fog": 0xC8D8E8})

cave("selenite_caves", "Selenite Caves", 1.2, 0.0,
     # Pale gypsum ground with standing crystal columns (calcite stands in for the selenite crystal, #3383).
     {VEGETAL: [patch("selenite_floor", mix(calcite=4, smooth_sandstone=1), column("minecraft:calcite", (2, 6), "up"),
                      0.15),
                patch("selenite_ceiling", one("minecraft:calcite"), column("minecraft:calcite", (1, 3), "down"), 0.15,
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

lang = {}
for name, c in C.items():
    steps = derive_steps("dripstone_caves", DRIP, c["add"])
    write_biome(name, c["temperature"], c["downfall"], dict(c["effects"]), steps, [])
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
