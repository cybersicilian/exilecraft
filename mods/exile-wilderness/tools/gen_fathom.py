#!/usr/bin/env python3
"""Writes what lives in the Fathom (docs/fathom.md; #3602): its three zone biomes, the floor's features, the
creatures that spawn in each zone, where its six places stand and what their chests hold.

    python3 mods/exile-wilderness/tools/gen_fathom.py          # write files
    python3 mods/exile-wilderness/tools/gen_fathom.py --check  # verify up to date

The zones are picked per column by world/sea/FathomBiomes (Zones.java): `fathom` is the midnight water over
everything (and the rock between basins), `abyssal_plain` the floor of a basin, `hadal_trench` the floor where a
trench cuts it. Needs no client jar: nothing here starts from a vanilla biome.

Floor life is the pack's own sea-floor features (the Trench's and the Vent Field's, gen_sea_biomes.py and
gen_sea_finds.py) with a few made here from vanilla blocks. Alex's Caves' Abyssal Chasm life (tube worms, mussels,
sponges, anemones, its fish, the Deep Ones and the Hullbreaker) and Alex's Mobs' deep fish come in by biome modifiers
conditioned on the mod, so a run without them still loads. Within a feature step the order here follows the Trench's
and the Vent Field's lists, which keeps the global feature order acyclic (#199).
"""
import json
import pathlib
import sys

from camp_supplies import stock
from gen_biome_landmarks import salt_for

NS = "exile_wilderness"
RES = pathlib.Path(__file__).resolve().parents[1] / "src/main/resources"
DATA = RES / f"data/{NS}"
LANG = RES / f"assets/{NS}/lang/en_us.json"
LOCAL, VEGETAL = 2, 9
STEP = {LOCAL: "local_modifications", 3: "underground_structures", VEGETAL: "vegetal_decoration"}
WATER_HERE = {"type": "minecraft:matching_fluids", "fluids": "minecraft:water"}
FLOOR = ["minecraft:gravel", "minecraft:deepslate", "minecraft:smooth_basalt", "minecraft:clay", "minecraft:mud",
         "minecraft:tuff", "minecraft:cobbled_deepslate"]

OUT: dict[pathlib.Path, dict] = {}


def i(name):
    return f"{NS}:{name}"


def mc(block):
    return block if ":" in block else f"minecraft:{block}"


def span(v):
    return v if isinstance(v, int) else {"type": "minecraft:uniform", "min_inclusive": v[0], "max_inclusive": v[1]}


def one(block):
    return {"type": "minecraft:simple_state_provider", "state": {"Name": mc(block)}}


def mix(**weights):
    return {"type": "minecraft:weighted_state_provider",
            "entries": [{"weight": v, "data": {"Name": mc(k.replace("__", ":"))}} for k, v in weights.items()]}


def on_floor(*first):
    return list(first) + [{"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"},
                          {"type": "minecraft:block_predicate_filter", "predicate": WATER_HERE}, {"type": "minecraft:biome"}]


def placed(name, configured, placement):
    OUT[DATA / f"worldgen/placed_feature/{name}.json"] = {"feature": configured, "placement": placement}
    return i(name)


def disk(name, provider, radius, count, half_height=1):
    """A patch of the sea floor swapped for `provider` (vanilla disk)."""
    OUT[DATA / f"worldgen/configured_feature/{name}.json"] = {"type": "minecraft:disk", "config": {
        "state_provider": {"fallback": provider, "rules": []},
        "target": {"type": "minecraft:matching_blocks", "blocks": FLOOR},
        "radius": span(radius), "half_height": half_height}}
    return placed(name, i(name), on_floor({"type": "minecraft:count", "count": span(count)}))


def landform(name, rarity, shape, radius, height, body, inner, inner_chance):
    """One of the pack's landforms (world/landform) standing on the sea floor, one in `rarity` chunks."""
    OUT[DATA / f"worldgen/configured_feature/{name}.json"] = {"type": f"{NS}:landform", "config": {
        "shape": shape, "radius": span(radius), "height": span(height), "body": body, "inner": inner,
        "inner_chance": inner_chance}}
    return placed(name, i(name), on_floor({"type": "minecraft:rarity_filter", "chance": rarity}))


def mob(t, weight, lo, hi):
    return {"type": t, "weight": weight, "minCount": lo, "maxCount": hi}


# ---- Floor features --------------------------------------------------------------------------------------------
PLAIN = {
    LOCAL: [
        i("trench_floor"),
        # Pale ooze: the plain's own ground, clay and mud with drifts of shell sand.
        disk("abyssal_ooze", mix(clay=3, mud=2, calcite=1), (4, 7), 3),
        # A vent now and then, far rarer than the Vent Field's: the same smokers, placed apart.
        placed("abyssal_smoker", i("vent_field_smoker"),
               on_floor({"type": "minecraft:rarity_filter", "chance": 6}, {"type": "minecraft:count", "count": span((1, 3))})),
    ],
    VEGETAL: [
        i("trench_nodules"),
        i("trench_cold_seep"),
        # Glass sponge spires: pale columns with a lit tip here and there, the plain's only landmarks from afar.
        landform("abyssal_glass_spire", 3, "column", (1, 2), (5, 12), mix(calcite=4, diorite=1),
                 one("pearlescent_froglight"), 0.06),
        # Cold-water reef: mounds of long-dead coral with a little still alive in the cracks.
        landform("abyssal_cold_reef", 4, "boulders", (2, 4), (1, 3),
                 mix(dead_brain_coral_block=2, dead_tube_coral_block=2, dead_fire_coral_block=1),
                 mix(bubble_coral_block=1, tube_coral_block=1), 0.12),
        # Sea pickles: the wild stock the lamp gardens are grown from.
        placed("abyssal_pickles", "minecraft:sea_pickle",
               on_floor({"type": "minecraft:rarity_filter", "chance": 3})),
    ],
}
TRENCH = {
    LOCAL: [
        i("trench_floor"),
        disk("hadal_basalt", mix(basalt=2, blackstone=2, smooth_basalt=1), (4, 8), 6, half_height=2),
        disk("hadal_magma", one("magma_block"), (1, 2), 1),
        placed("hadal_smoker", i("vent_field_smoker"),
               on_floor({"type": "minecraft:rarity_filter", "chance": 3}, {"type": "minecraft:count", "count": span((2, 4))})),
    ],
    VEGETAL: [
        i("trench_cold_seep"),
        i("trench_abyssal_ribs"),
        # Black spires with crying obsidian and gilded blackstone in their cracks: the trench's ore, and its teeth.
        landform("hadal_spire", 2, "column", (2, 4), (8, 20), mix(blackstone=3, basalt=2, obsidian=1),
                 mix(crying_obsidian=2, gilded_blackstone=1), 0.08),
    ],
}

# ---- Biomes ----------------------------------------------------------------------------------------------------
GLOW_SQUID = mob("minecraft:glow_squid", 10, 2, 4)


def biome(name, water, water_fog, features, spawners, particle=None):
    steps = [[] for _ in range(11)]
    for step, ids in features.items():
        steps[step] = ids
    effects = {"sky_color": 0, "fog_color": 776, "water_color": water, "water_fog_color": water_fog,
               "mood_sound": {"sound": "minecraft:ambient.underwater.loop.additions.ultra_rare", "tick_delay": 6000,
                              "block_search_extent": 8, "offset": 2.0}}
    if particle:
        effects["particle"] = {"options": {"type": particle[0]}, "probability": particle[1]}
    OUT[DATA / f"worldgen/biome/{name}.json"] = {
        "has_precipitation": False, "temperature": 0.5, "downfall": 0.5, "effects": effects, "carvers": {},
        "features": steps, "spawners": spawners, "spawn_costs": {}}


biome("fathom", 0x1E368A, 0x020618, {}, {"underground_water_creature": [GLOW_SQUID]})
# Marine snow falls on the plain; the trench has only the odd living spark.
biome("abyssal_plain", 0x1A2E78, 0x020514, PLAIN, {"underground_water_creature": [GLOW_SQUID]},
      particle=("minecraft:white_ash", 0.012))
biome("hadal_trench", 0x14204F, 0x01020A, TRENCH, {"underground_water_creature": [mob("minecraft:glow_squid", 4, 1, 2)]},
      particle=("minecraft:glow", 0.0006))

OUT[DATA / "dimension/fathom.json"] = {"type": i("fathom"), "generator": {
    "type": i("fathom"), "settings": i("fathom"),
    "biome_source": {"type": i("fathom_zones"), "midnight": i("fathom"), "plain": i("abyssal_plain"),
                     "trench": i("hadal_trench")}}}

# ---- Other mods' deep life, each file conditioned on its mod ----------------------------------------------------


def modifier(name, mod, body):
    OUT[DATA / f"neoforge/biome_modifier/{name}.json"] = {
        "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": mod}], **body}


def features_of(name, mod, biomes, step, ids):
    modifier(name, mod, {"type": "neoforge:add_features", "biomes": biomes, "step": STEP[step], "features": ids})


def spawns_of(name, mod, biomes, mobs):
    modifier(name, mod, {"type": "neoforge:add_spawns", "biomes": biomes, "spawners": mobs})


CAVES_FLORA = ["alexscaves:tube_worm", "alexscaves:mussel", "alexscaves:ping_pong_sponge", "alexscaves:dusk_anemone",
               "alexscaves:twilight_anemone", "alexscaves:midnight_anemone"]
features_of("abyssal_plain_alexscaves_flora", "alexscaves", i("abyssal_plain"), VEGETAL, CAVES_FLORA)
features_of("abyssal_plain_alexscaves_boulders", "alexscaves", i("abyssal_plain"), LOCAL, ["alexscaves:abyssal_boulder"])
features_of("hadal_trench_alexscaves_flora", "alexscaves", i("hadal_trench"), VEGETAL,
            ["alexscaves:tube_worm", "alexscaves:midnight_anemone"])
features_of("hadal_trench_alexscaves_vents", "alexscaves", i("hadal_trench"), 3, ["alexscaves:black_vent"])
spawns_of("fathom_alexscaves", "alexscaves", i("fathom"), [
    mob("alexscaves:lanternfish", 60, 8, 14), mob("alexscaves:gossamer_worm", 12, 1, 2), mob("alexscaves:hullbreaker", 1, 1, 1)])
spawns_of("abyssal_plain_alexscaves", "alexscaves", i("abyssal_plain"), [
    mob("alexscaves:lanternfish", 40, 6, 12), mob("alexscaves:tripodfish", 30, 1, 2), mob("alexscaves:sea_pig", 30, 2, 4),
    mob("alexscaves:gossamer_worm", 10, 1, 2)])
spawns_of("hadal_trench_alexscaves", "alexscaves", i("hadal_trench"), [
    mob("alexscaves:deep_one", 8, 1, 2), mob("alexscaves:deep_one_knight", 4, 1, 1), mob("alexscaves:deep_one_mage", 2, 1, 1),
    mob("alexscaves:hullbreaker", 6, 1, 1), mob("alexscaves:tripodfish", 20, 1, 2), mob("alexscaves:gossamer_worm", 12, 1, 3)])
spawns_of("fathom_alexsmobs", "alexsmobs", i("fathom"), [
    mob("alexsmobs:frilled_shark", 3, 1, 1), mob("alexsmobs:giant_squid", 1, 1, 1)])
spawns_of("abyssal_plain_alexsmobs", "alexsmobs", i("abyssal_plain"), [mob("alexsmobs:blobfish", 8, 1, 3)])

# ---- Places: (id, zone biome, spacing, separation, coins, loot) ---------------------------------------------------
PLACES = [
    ("tread_waystation", "abyssal_plain", 14, 5, False, [
        ("minecraft:dried_kelp", 8, 3, 8), (i("manganese_nodule"), 7, 2, 6), ("minecraft:sea_pickle", 6, 2, 5),
        ("minecraft:prismarine_crystals", 5, 2, 5), ("minecraft:glow_ink_sac", 4, 1, 3), ("minecraft:nautilus_shell", 3, 1, 2),
        (i("lamp_polyp"), 2, 1, 2)]),
    ("lamp_garden", "abyssal_plain", 10, 4, False, [
        ("minecraft:sea_pickle", 8, 3, 8), (i("lamp_polyp"), 6, 1, 3), ("minecraft:glow_ink_sac", 5, 1, 3),
        ("minecraft:bone_meal", 5, 2, 6), (i("hold_shell"), 4, 2, 6), (i("lamp_polyp"), 3, 1, 2)]),
    ("dead_hold", "abyssal_plain", 22, 8, False, [
        ("minecraft:prismarine_crystals", 7, 3, 8), ("minecraft:nautilus_shell", 6, 1, 3), ("minecraft:glow_ink_sac", 5, 2, 4),
        (i("manganese_nodule"), 5, 3, 8), ("minecraft:sponge", 4, 1, 2), ("minecraft:turtle_scute", 3, 1, 2),
        ("minecraft:diamond", 3, 1, 2), ("minecraft:heart_of_the_sea", 2, 1, 1)]),
    ("deep_one_warren", "hadal_trench", 16, 6, True, [
        # What fell from above: they keep it as owed to them.
        ("minecraft:iron_ingot", 6, 2, 6), ("minecraft:gold_ingot", 5, 1, 4), ("minecraft:raw_copper", 5, 2, 6),
        ("minecraft:crying_obsidian", 4, 1, 3), ("minecraft:lantern", 3, 1, 1), ("minecraft:compass", 2, 1, 1),
        ("minecraft:diamond", 2, 1, 2), ("minecraft:heart_of_the_sea", 2, 1, 1), ("minecraft:spyglass", 1, 1, 1)]),
    ("leviathan_fall", "abyssal_plain", 16, 6, False, [
        ("minecraft:bone_block", 8, 3, 8), ("minecraft:bone", 7, 4, 10), ("minecraft:ink_sac", 6, 2, 5),
        ("minecraft:prismarine_shard", 5, 2, 6), ("minecraft:iron_nugget", 4, 3, 9), ("minecraft:nautilus_shell", 4, 1, 2),
        ("minecraft:heart_of_the_sea", 1, 1, 1)]),
    ("long_fall_wreck", "abyssal_plain", 18, 6, True, [
        ("minecraft:iron_ingot", 6, 2, 5), ("minecraft:coal", 6, 3, 8), ("minecraft:paper", 5, 2, 6),
        ("minecraft:string", 5, 2, 6), ("minecraft:lantern", 4, 1, 2), ("minecraft:glass_bottle", 4, 1, 3),
        ("minecraft:compass", 2, 1, 1), ("minecraft:spyglass", 1, 1, 1)]),
]
# The dead hold's side chambers: what a hold kept in store.
STORES = ("dead_hold_stores", [
    (i("manganese_nodule"), 8, 3, 8), ("minecraft:dried_kelp_block", 6, 1, 4), ("minecraft:calcite", 6, 3, 8),
    ("minecraft:prismarine_shard", 6, 2, 6), ("minecraft:sea_pickle", 5, 2, 5), (i("urchin_roe"), 4, 1, 3)])


def loot(lid, items, coins):
    pools = [{"rolls": {"type": "minecraft:uniform", "min": 3, "max": 5}, "entries": [
        {"type": "minecraft:item", "name": item, "weight": w, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]}
        for item, w, lo, hi in items]}]
    if coins:
        pools.append({"rolls": 1, "bonus_rolls": 0.0, "entries": [
            {"type": "exile_commons:coins", "value": {"type": "minecraft:uniform", "min": 2, "max": 8}}]})
    # Site materials roll separately from the provisions, including the Dead Hold's submerged growth stock.
    special = {"deep_one_warren": ("warren_chitin", 4, 8), "dead_hold": ("hold_shell", 2, 4)}
    if lid in special:
        material, lo, hi = special[lid]
        pools.append({"rolls": 1, "entries": [{"type": "minecraft:item", "name": i(material),
            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]}]})
    stock(f"biome_{lid}", pools[0])
    OUT[DATA / f"loot_table/chests/biome_{lid}.json"] = {"type": "minecraft:chest", "pools": pools}


for lid, zone, spacing, separation, coins, items in PLACES:
    OUT[DATA / f"worldgen/structure/{lid}.json"] = {
        "type": i("landmark"), "landmark": lid, "biomes": f"#{NS}:has_structure/{lid}", "step": "surface_structures",
        "spawn_overrides": {}, "terrain_adaptation": "none"}
    OUT[DATA / f"worldgen/structure_set/{lid}.json"] = {
        "structures": [{"structure": i(lid), "weight": 1}],
        "placement": {"type": i("globe_spread"), "spacing": spacing, "separation": separation, "salt": salt_for(lid),
                      "globe": "minecraft:overworld"}}
    OUT[DATA / f"tags/worldgen/biome/has_structure/{lid}.json"] = {"replace": False, "values": [i(zone)]}
    loot(lid, items, coins)
loot(STORES[0], STORES[1], False)

LANG_ENTRIES = {
    "biome.exile_wilderness.fathom": "Midnight Water",
    "biome.exile_wilderness.abyssal_plain": "Abyssal Plain",
    "biome.exile_wilderness.hadal_trench": "Hadal Trench",
    "landmark.exile_wilderness.tread_waystation": "Tread Waystation",
    "landmark.exile_wilderness.lamp_garden": "Lamp Garden",
    "landmark.exile_wilderness.dead_hold": "Dead Hold",
    "landmark.exile_wilderness.deep_one_warren": "Deep One Warren",
    "landmark.exile_wilderness.leviathan_fall": "Leviathan Fall",
    "landmark.exile_wilderness.long_fall_wreck": "Long-Fallen Barge",
}
# The floor's ground by zone: the trench is bare basalt, the rest gravel under its ooze.
SURFACE = {"type": "minecraft:condition",
           "if_true": {"type": "minecraft:stone_depth", "offset": 0, "surface_type": "floor", "add_surface_depth": True,
                       "secondary_depth_range": 0},
           "then_run": {"type": "minecraft:condition", "if_true": {"type": "minecraft:not", "invert": {"type": "minecraft:steep"}},
                        "then_run": {"type": "minecraft:sequence", "sequence": [
                            {"type": "minecraft:condition", "if_true": {"type": "minecraft:biome", "biome_is": [i("hadal_trench")]},
                             "then_run": {"type": "minecraft:block", "result_state": {"Name": "minecraft:smooth_basalt"}}},
                            {"type": "minecraft:block", "result_state": {"Name": "minecraft:gravel"}}]}}}


def merged() -> dict[pathlib.Path, str]:
    """Every file as text; the two files this script shares (the lang file, the noise settings) with its part set."""
    texts = {p: json.dumps(v, indent=2) + "\n" for p, v in OUT.items()}
    lang = json.loads(LANG.read_text())
    lang.update(LANG_ENTRIES)
    texts[LANG] = json.dumps(lang, indent=2, ensure_ascii=False) + "\n"
    settings_path = DATA / "worldgen/noise_settings/fathom.json"
    settings = json.loads(settings_path.read_text())
    settings["surface_rule"] = SURFACE
    texts[settings_path] = json.dumps(settings, indent=2) + "\n"
    return texts


def main() -> int:
    texts = merged()
    if "--check" in sys.argv:
        stale = [p for p, t in sorted(texts.items()) if not p.exists() or p.read_text() != t]
        print(f"OUT OF DATE ({len(stale)}): {stale[:5]}" if stale else f"OK: {len(texts)} Fathom files up to date.")
        return 1 if stale else 0
    for p, t in sorted(texts.items()):
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(t)
    print(f"Wrote {len(texts)} Fathom files.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
