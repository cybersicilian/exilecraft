"""Writes the sea and coast biomes (#1667, docs/biome-expansion.md 3c): Kelp Forest, Shoals, Ice Shelf, Trench, Vent
Field, Sargasso, Salt Marsh, Tidal Flats and Black Sand Coast.

    python3 mods/exile-wilderness/tools/gen_sea_biomes.py

Nothing at sea is gated by act, so these cross every ring. Each is palette-only (#1654) and tagged as ocean or beach,
so RingBiomeSource reads it as a passing biome and its seaShares deals it in on its `like` biome's water, one of them
an ecoregion, as the barrier reef (#1782, gen_reef.py). Their slot_sharing.like rows in rings/overworld.json are kept
by this script's LIKE table (`--like` prints them). Feature lists start from the `like` biome's own (read from the
client jar, biomegen.derive_steps), so the global feature order stays acyclic (#199); spawns start from it too.

Fish: Tide's saltwater fish bite in any #c:is_ocean or #c:is_beach biome by their temperature; the Tide tags below
put each in Tide's cold, warm, coastal and starfish waters. Each biome's own catch (the Shoals' rich table, the
Sargasso's eels, ice fishing) is #3347.

The design table's "New blocks" are the pack's own, in block/SeaBlocks.java: giant kelp (#3348), manganese nodules and
sargassum (#3349), glasswort (#3350) and black sand (#3351). The Vent Field's smokers are tuff and basalt stacks
crowned with magma, whose water boils, and the pack's own fumarole block in the floor.
"""
import json
import sys
import zipfile

from biomegen import NS, _jar, derive_steps, i, merge_lang, merge_tag, mob, w, write_biome
from ringtable import TOP, VEGETAL, ground, layer, mc, mix, one, patches, placed, span

import pathlib

TOUR = pathlib.Path(__file__).resolve().parents[2] / "exile-lens/tours/sea-biomes.json"
LOCAL, UNDERGROUND = 2, 3
WATER_HERE = {"type": "minecraft:matching_fluids", "fluids": "minecraft:water"}
FLOOR = ["minecraft:sand", "minecraft:gravel", "minecraft:dirt", "minecraft:clay", "minecraft:stone",
         "minecraft:sandstone", "minecraft:mud", "minecraft:snow_block", "minecraft:packed_ice", "minecraft:tuff"]


def vanilla(biome):
    with zipfile.ZipFile(_jar()) as z:
        return json.loads(z.read(f"data/minecraft/worldgen/biome/{biome}.json"))


def disk(name, provider, radius, count, half_height=1, target=FLOOR):
    """A patch of the sea floor (vanilla disk) under water: the floor's own blocks swapped for `provider`."""
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": "minecraft:disk", "config": {
        "state_provider": {"fallback": provider, "rules": []},
        "target": {"type": "minecraft:matching_blocks", "blocks": target},
        "radius": span(radius), "half_height": half_height}})
    return placed(name, i(name), [{"type": "minecraft:count", "count": span(count)}, {"type": "minecraft:in_square"},
                                  {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"},
                                  {"type": "minecraft:block_predicate_filter", "predicate": WATER_HERE},
                                  {"type": "minecraft:biome"}])


def underwater(name, configured, count, wet=False):
    """A vanilla water plant (kelp, seagrass) under our own placed id, `count` tries a chunk on the sea floor; `wet`
    keeps only tries that land in water."""
    return placed(name, mc(configured), [{"type": "minecraft:count", "count": span(count)}, {"type": "minecraft:in_square"},
                                         {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"}]
                  + ([{"type": "minecraft:block_predicate_filter", "predicate": WATER_HERE}] if wet else [])
                  + [{"type": "minecraft:biome"}])


def stack(name, layers, count, rarity=1):
    """Standing stacks on the sea floor (vanilla block_column through water): the Vent Field's smokers."""
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": "minecraft:block_column", "config": {
        "direction": "up", "prioritize_tip": True, "allowed_placement": WATER_HERE,
        "layers": [{"height": span(h), "provider": p if isinstance(p, dict) else one(p)} for h, p in layers]}})
    return placed(name, i(name), [{"type": "minecraft:rarity_filter", "chance": rarity},
                                  {"type": "minecraft:count", "count": span(count)}, {"type": "minecraft:in_square"},
                                  {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"},
                                  {"type": "minecraft:block_predicate_filter", "predicate": WATER_HERE},
                                  {"type": "minecraft:biome"}])


def surface_patch(name, provider, tries, count):
    """Plants on dry or barely wet coast ground (random_patch on the surface)."""
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": "minecraft:random_patch", "config": {
        "tries": tries, "xz_spread": 7, "y_spread": 3, "feature": {
            "feature": {"type": "minecraft:simple_block", "config": {"to_place": provider}},
            "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
                {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
                {"type": "minecraft:solid", "offset": [0, -1, 0]}]}}]}}})
    return placed(name, i(name), [{"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
                                  {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING"},
                                  {"type": "minecraft:biome"}])


def water_mats(name, block, tries, count):
    """Mats lying on still water (random_patch on the surface, each in air over water where the block survives)."""
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": "minecraft:random_patch", "config": {
        "tries": tries, "xz_spread": 7, "y_spread": 1, "feature": {
            "feature": {"type": "minecraft:simple_block", "config": {"to_place": one(block)}},
            "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
                {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
                {"type": "minecraft:matching_fluids", "offset": [0, -1, 0], "fluids": "minecraft:water"},
                {"type": "minecraft:would_survive", "state": {"Name": mc(block)}}]}}]}}})
    return placed(name, i(name), [{"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
                                  {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
                                  {"type": "minecraft:biome"}])


def ice_holes(name, count):
    """Holes through the shelf ice, cut after the freeze so they stay open: where you fish in winter."""
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": "minecraft:disk", "config": {
        "state_provider": {"fallback": one("water"), "rules": []},
        "target": {"type": "minecraft:matching_blocks", "blocks": ["minecraft:ice"]},
        "radius": span((1, 2)), "half_height": 1}})  # the surface's ice, one below the heightmap or at it
    return placed(name, i(name), [{"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
                                  {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
                                  {"type": "minecraft:biome"}])


# name: title, like (the sea biome whose water it shares), temperature, downfall, effects, drop, add, extra spawns,
# biome tags, Tide tags.
S = {}
LIKE = {}


def sea(name, title, like, temperature, downfall, effects, drop=(), add=None, water=(), creatures=(), mods=None,
        tags=(), tide=(), precipitation=True):
    S[name] = dict(title=title, like=like, temperature=temperature, downfall=downfall, effects=effects, drop=drop,
                   add=add or {}, water=list(water), creatures=list(creatures), mods=mods or {}, tags=list(tags),
                   tide=list(tide), precipitation=precipitation)
    LIKE[i(name)] = f"minecraft:{like}"


OCEAN = ["minecraft:is_ocean", "c:is_ocean", "minecraft:has_structure/shipwreck"]
DEEP = ["minecraft:is_deep_ocean", "c:is_deep_ocean", "minecraft:has_structure/ocean_monument"]
BEACH = ["minecraft:is_beach", "c:is_beach"]

# ---- Sea -------------------------------------------------------------------------------------------------------
sea("kelp_forest", "Kelp Forest", "cold_ocean", 0.5, 0.5, {"water": 0x2E6B5A, "water_fog": 0x0B2A22},
    # Giant kelp standing thick over a rocky floor (#3348): each column is cut off where the water ends, so a stand
    # reaches the surface; dried, it is the dried kelp the Chemist leaches for iodine (exile_core:lab/iodine).
    add={VEGETAL: [stack("kelp_forest_kelp", [((8, 32), one("exile_wilderness:giant_kelp"))], 80),
                   underwater("kelp_forest_grass", "seagrass_tall", 8)],
         LOCAL: [disk("kelp_forest_rock", mix(gravel=3, cobblestone=1, mossy_cobblestone=1), (2, 4), 3)]},
    water=[mob("minecraft:cod", 20, 3, 6)],
    mods={"alexsmobs": [mob("alexsmobs:seal", 3, 1, 3)], "crittersandcompanions": [mob("crittersandcompanions:otter", 3, 1, 2)]},
    tags=OCEAN + ["c:is_shallow_ocean", "minecraft:has_structure/ocean_ruin_cold"], tide=["tide:is_cold"])

sea("shoals", "Shoals", "ocean", 0.6, 0.5, {"water": 0x3F8FB8, "water_fog": 0x0E3048},
    # Pale sand banks over the floor and seagrass beds: the spawning grounds, and the sea's richest fishing (#3347).
    add={LOCAL: [disk("shoals_sand", one("sand"), (4, 7), 4, half_height=2)],
         VEGETAL: [underwater("shoals_grass", "seagrass_tall", 24)]},
    water=[mob("minecraft:cod", 25, 4, 8), mob("minecraft:salmon", 10, 2, 5)],
    tags=OCEAN + ["c:is_shallow_ocean", "minecraft:has_structure/ocean_ruin_warm", f"{NS}:good_fishing"],
    tide=["tide:has_coastal_fish", "tide:can_catch_starfish"])

sea("ice_shelf", "Ice Shelf", "frozen_ocean", -0.5, 0.5, {"water": 0x3938C9, "water_fog": 0x050533},
    # Sea ice to walk on, frozen solid by the cold, with holes cut through it to fish from in deep winter.
    add={TOP: [ice_holes("ice_shelf_holes", 3)]},
    water=[mob("minecraft:salmon", 15, 1, 5)],
    creatures=[mob("minecraft:polar_bear", 2, 1, 2)],
    mods={"alexsmobs": [mob("alexsmobs:seal", 6, 2, 4)]},
    tags=OCEAN + ["c:is_snowy", "c:is_cold/overworld", "minecraft:has_structure/ocean_ruin_cold"],
    tide=["tide:is_cold", "tide:has_frozen_fish"])

sea("trench", "Trench", "deep_ocean", 0.5, 0.5, {"water": 0x1E3A8A, "water_fog": 0x020618},
    # The darkest deep: a floor of deepslate rubble and tuff dotted with manganese nodules (#3349).
    add={VEGETAL: [underwater("trench_nodules", "exile_wilderness:trench_nodules", 12, wet=True)],
         LOCAL: [disk("trench_floor", mix(cobbled_deepslate=3, tuff=2, gravel=1), (3, 6), 5, half_height=2)]},
    water=[mob("minecraft:cod", 5, 1, 3)],
    mods={"alexsmobs": [mob("alexsmobs:blobfish", 6, 1, 3), mob("alexsmobs:frilled_shark", 2, 1, 1),
                        mob("alexsmobs:giant_squid", 1, 1, 1)]},
    tags=OCEAN + DEEP, tide=["tide:is_cold"])

sea("vent_field", "Vent Field", "deep_lukewarm_ocean", 0.8, 0.5, {"water": 0x2C5E7A, "water_fog": 0x071C28},
    # Black smokers: tuff and basalt stacks crowned with magma that boils the water, in floors of tuff with the
    # fumarole; the sulphides (sulphur, copper, zinc) are the floor's to mine.
    add={LOCAL: [disk("vent_field_floor", mix(tuff=4, smooth_basalt=2, exile_wilderness__fumarole=1), (3, 5), 4),
                 stack("vent_field_smoker", [((2, 6), mix(tuff=2, basalt=2, smooth_basalt=1)), (1, "magma_block")],
                       (1, 3), 2)]},
    water=[mob("minecraft:cod", 6, 1, 3), mob("minecraft:tropical_fish", 4, 2, 4)],
    tags=OCEAN + DEEP, tide=["tide:is_warm"])

sea("sargasso", "Sargasso", "lukewarm_ocean", 0.8, 0.5, {"water": 0x3C8A6E, "water_fog": 0x0A2A22},
    # Still, warm water where weed climbs to the surface and lies there in mats (#3349); the eels' nursery (#3347).
    add={VEGETAL: [underwater("sargasso_weed", "kelp", 40), underwater("sargasso_grass", "seagrass_mid", 16),
                   water_mats("sargasso_mats", "exile_wilderness:sargassum", 48, 16)]},
    water=[mob("minecraft:tropical_fish", 15, 4, 8), mob("minecraft:pufferfish", 5, 1, 3)],
    mods={"alexsmobs": [mob("alexsmobs:flying_fish", 8, 2, 5)]},
    tags=OCEAN + ["minecraft:has_structure/ocean_ruin_warm"], tide=["tide:is_warm"])

# ---- Coast -----------------------------------------------------------------------------------------------------
sea("salt_marsh", "Salt Marsh", "beach", 0.7, 0.8,
    {"grass_color": 0x8E9A55, "foliage_color": 0x7E8C48, "water": 0x4A6B5A, "water_fog": 0x12241C},
    # Mud and cordgrass cut by creeks, with glasswort for soda ash (#3350).
    add={VEGETAL: [surface_patch("salt_marsh_grass", mix(exile_wilderness__glasswort=3, short_grass=2, tall_grass=1, exile_wilderness__rush=1), 32, 4)],
         TOP: [ground("salt_marsh_ground", "salt_marsh",
                      [layer(patches(1667, "mud", "grass_block", "mud", "coarse_dirt", "sand"), 1), layer("mud", (1, 2))])]},
    creatures=[mob("minecraft:frog", 4, 1, 3)],
    mods={"alexsmobs": [mob("alexsmobs:mudskipper", 6, 1, 3)]},
    tags=BEACH + ["c:is_wet/overworld"], tide=["tide:has_coastal_fish"])

sea("tidal_flats", "Tidal Flats", "beach", 0.6, 0.6, {"water": 0x5A7A6E, "water_fog": 0x152420},
    # Wide mud flats; clams lie beneath (#3347 for the digging).
    add={TOP: [ground("tidal_flats_ground", "tidal_flats",
                      [layer(patches(1668, "mud", "sand", "mud", "clay", "mud"), 1), layer("mud", (2, 3))])]},
    creatures=[],
    mods={"alexsmobs": [mob("alexsmobs:mudskipper", 8, 1, 3), mob("alexsmobs:lobster", 4, 1, 2)]},
    tags=BEACH, tide=["tide:has_coastal_fish", "tide:can_catch_starfish"])

sea("black_sand_coast", "Black Sand Coast", "snowy_beach", 0.05, 0.4, {"water": 0x3D57D6, "water_fog": 0x050533},
    # Volcanic shore of black sand, basalt and tuff; panned/washed for iron sand (#3351).
    add={TOP: [ground("black_sand_ground", "black_sand_coast",
                      [layer(patches(1669, "exile_wilderness:black_sand", "tuff", "smooth_basalt", "exile_wilderness:black_sand", "basalt"), 1),
                       layer("exile_wilderness:black_sand", (2, 3))])]},
    creatures=[],
    mods={"alexsmobs": [mob("alexsmobs:seal", 3, 1, 3)]},
    tags=BEACH + ["c:is_snowy", "c:is_cold/overworld"], tide=["tide:is_cold"])


if "--like" in sys.argv:
    print(json.dumps(LIKE, indent=2))
    sys.exit(0)

lang = {}
for name, s in S.items():
    base = vanilla(s["like"])
    steps = derive_steps(s["like"], s["drop"], s["add"])
    write_biome(name, s["temperature"], s["downfall"], dict(s["effects"]), steps, [], precipitation=s["precipitation"])
    # Spawns start from the shared water's own (squid, dolphins, drowned), with this biome's added first.
    path = pathlib.Path(__file__).resolve().parent.parent / f"src/main/resources/data/{NS}/worldgen/biome/{name}.json"
    data = json.loads(path.read_text())
    sp = base["spawners"]
    sp["water_ambient"] = s["water"] + [m for m in sp.get("water_ambient", []) if m["type"] not in {x["type"] for x in s["water"]}]
    sp["creature"] = s["creatures"] + sp.get("creature", [])
    data["spawners"] = sp
    data["carvers"] = base["carvers"]
    path.write_text(json.dumps(data, indent=2) + "\n")
    for modid, spawners in s["mods"].items():
        w(f"data/{NS}/neoforge/biome_modifier/{name}_{modid}.json", {
            "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": modid}],
            "type": "neoforge:add_spawns", "biomes": i(name), "spawners": spawners})
    for tag in ["minecraft:is_overworld", f"{NS}:palette_only"] + s["tags"] + s["tide"]:
        merge_tag("worldgen/biome", tag, [i(name)])
    lang[f"biome.{NS}.{name}"] = s["title"]
merge_lang(lang)

stops = []
for name in S:
    slug = name.replace("_", "-")
    stops.append({"name": f"{slug}-wide", "phases": [{"commands": [f"@biome {i(name)}"], "wait_ticks": 240},
                                                    {"commands": ["@ground 30 30 25"]}]})
    stops.append({"name": f"{slug}-low", "phases": [{"commands": ["@ground 3 200 -15"]}]})
    if name == "trench":
        stops.append({"name": "trench-dive", "phases": [{"commands": ["@structure exile_wilderness:trench_whale_cache 64"], "wait_ticks": 240},
                                                        {"commands": ["@ground -28 35 25"]}]})
    elif name == "sargasso":
        stops.append({"name": "sargasso-dive", "phases": [{"commands": ["@structure exile_wilderness:sargasso_drift_wreck 64"], "wait_ticks": 240},
                                                          {"commands": ["@ground -12 35 20"]}]})
TOUR.write_text(json.dumps({
    "_comment": "The sea and coast biomes (#1667, docs/biome-expansion.md 3c): fly to the nearest of each, a wide shot "
                "and a low one. Palette-only, so each shows only where the sea's slot sharing put it on its like "
                "biome's water. Generated by mods/exile-wilderness/tools/gen_sea_biomes.py.",
    "render_distance": 20, "wait_ticks": 240,
    "setup": ["gamemode spectator", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false",
              "gamerule doMobSpawning false", "time set 6000", "weather clear"],
    "stops": stops}, indent=2) + "\n")
import gen_sea_finds
gen_sea_finds.main()
print(f"wrote {len(S)} sea and coast biomes")
